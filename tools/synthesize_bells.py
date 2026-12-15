"""Synthesises the far-off sleigh bell clips: original audio, no samples.

Sleigh bells are small crotal bells: they sound bright and dry, not like church bells or chains.
- a bell is tiny: its few modes sit high (4.5-7 kHz) and die within tens of milliseconds;
- most of the character is the pellet rattle: a burst of bright noise each time it hits;
- a strap carries many bells, so one shake is a dense, sparkling "tsh-ching";
- a moving sleigh jingles fast and continuously (a shake every ~0.14 s, accented by the trot);
- distance: quiet, a little duller at the top, a short light echo (open snowy land absorbs sound;
  a long dark reverb is what made the first versions sound like chains), and a slow pass.

Rendered at 44.1 kHz so every mode stays below the Nyquist limit.
Needs numpy and ffmpeg (its built-in Vorbis encoder, which only writes stereo).
Usage: python3 tools/synthesize_bells.py   (from the mod folder)
"""

import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

RATE = 44100
OUT = Path("src/main/resources/assets/festiveseasons/sounds/ambient")

# Mode ratios of a tiny crotal bell and how much each one rings.
MODES = ((1.0, 1.0), (1.47, 0.6), (1.93, 0.35))
BELLS_ON_STRAP = 20
REVERB_SECONDS = 0.5
CLIP_PEAK = 0.12  # about -18 dBFS: heard at the edge of hearing, never in the foreground
DRY_SHARE = 0.7  # open snowy land: a short, light echo only


def bell_strike(rng, base, length):
    """One pellet hit on one bell: a bright noise burst plus short high modes."""
    t = np.arange(int(RATE * length)) / RATE
    sound = np.zeros_like(t)
    for ratio, level in MODES:
        frequency = base * ratio * rng.uniform(0.99, 1.01)
        if frequency > RATE * 0.45:
            continue
        decay = rng.uniform(28.0, 55.0) * ratio
        sound += level * np.sin(2 * np.pi * frequency * t + rng.uniform(0, 2 * np.pi)) * np.exp(-decay * t)
    rattle = highpass(rng.normal(0.0, 1.0, t.size), 3500.0) * np.exp(-rng.uniform(70.0, 120.0) * t)
    return 0.55 * sound + 0.75 * rattle


def shake(rng, strength, length=0.16):
    """Every bell on the strap rattles: one to three pellet hits each, a little out of step."""
    out = np.zeros(int(RATE * length))
    for _ in range(BELLS_ON_STRAP):
        base = rng.uniform(4500.0, 7000.0)
        moment = rng.uniform(0.0, 0.035)
        hit = rng.uniform(0.5, 1.0) * strength
        for _ in range(rng.integers(1, 4)):
            start = int(moment * RATE)
            if start >= out.size:
                break
            piece = bell_strike(rng, base, length) * hit
            out[start:] += piece[: out.size - start]
            moment += rng.uniform(0.01, 0.025)
            hit *= rng.uniform(0.3, 0.55)
    return out


def hoof(rng, length=0.18):
    """A muffled thud on packed snow."""
    t = np.arange(int(RATE * length)) / RATE
    thud = np.sin(2 * np.pi * rng.uniform(70.0, 95.0) * t) * np.exp(-35.0 * t)
    crunch = lowpass(rng.normal(0.0, 1.0, t.size), 900.0) * np.exp(-28.0 * t) * 0.6
    return (thud + crunch) * 0.5


def onepole(signal, cutoff):
    """First-order low-pass."""
    alpha = 1.0 - np.exp(-2.0 * np.pi * cutoff / RATE)
    out = np.empty_like(signal)
    level = 0.0
    for index, value in enumerate(signal):
        level += alpha * (value - level)
        out[index] = level
    return out


def lowpass(signal, cutoff):
    """Second-order low-pass (two one-pole stages): air absorption over distance."""
    return onepole(onepole(signal, cutoff), cutoff)


def highpass(signal, cutoff):
    return signal - onepole(signal, cutoff)


def reverb(rng, signal):
    """Convolution with decaying, darkening noise: a wide snowy valley."""
    length = int(RATE * REVERB_SECONDS)
    t = np.arange(length) / RATE
    impulse = rng.normal(0.0, 1.0, length) * np.exp(-12.0 * t)
    impulse = lowpass(impulse, 6000.0)
    impulse[: int(RATE * 0.02)] = 0.0  # first reflections arrive late from far away
    size = signal.size + length
    wet = np.fft.irfft(np.fft.rfft(signal, size) * np.fft.rfft(impulse, size), size)[: signal.size]
    return wet / (np.max(np.abs(wet)) + 1e-9)


def sleigh(seed, seconds, stride, cutoff):
    rng = np.random.default_rng(seed)
    tail = REVERB_SECONDS
    bells = np.zeros(int(RATE * (seconds + tail)))
    hooves = np.zeros_like(bells)
    moment = 0.15
    while moment < seconds:
        # Four quick shakes per stride, the first one accented by the hoof landing.
        for offset, strength in ((0.0, 1.0), (stride * 0.25, 0.5), (stride * 0.5, 0.8), (stride * 0.75, 0.5)):
            when = moment + offset + rng.normal(0.0, 0.008)
            start = int(when * RATE)
            piece = shake(rng, strength)
            end = min(bells.size, start + piece.size)
            if start < bells.size:
                bells[start:end] += piece[: end - start]
            if strength < 1.0:
                continue
            thud = hoof(rng)
            end = min(hooves.size, start + thud.size)
            if start < hooves.size:
                hooves[start:end] += thud[: end - start]
        moment += stride * rng.uniform(0.97, 1.03)
    # Approach and pass: the swell peaks a little after the middle.
    t = np.arange(bells.size) / (RATE * seconds)
    envelope = np.clip(np.sin(np.pi * np.clip(t, 0.0, 1.0)) ** 2.2, 0.0, 1.0)
    dry = lowpass(bells * envelope, cutoff) + lowpass(hooves * envelope, 400.0) * 0.08
    dry /= np.max(np.abs(dry)) + 1e-9
    mixed = DRY_SHARE * dry + (1.0 - DRY_SHARE) * reverb(rng, dry)
    fade = np.ones_like(mixed)
    fade_out = int(RATE * 0.3)
    fade[-fade_out:] = np.linspace(1.0, 0.0, fade_out)
    mixed *= fade
    # Quiet on purpose: a far-off sleigh at the edge of hearing, not a foreground effect.
    return mixed / (np.max(np.abs(mixed)) + 1e-9) * CLIP_PEAK


def pan_across(signal, seed):
    """Stereo: the sleigh drifts from one side to the other while it passes (played
    non-positional, so the stereo image is kept)."""
    rng = np.random.default_rng(seed)
    start, end = (0.3, 0.7) if rng.random() < 0.5 else (0.7, 0.3)
    position = np.linspace(start, end, signal.size)
    return np.stack([signal * np.sqrt(1.0 - position), signal * np.sqrt(position)], axis=1)


def write_ogg(signal, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as folder:
        wav_path = Path(folder) / "clip.wav"
        with wave.open(str(wav_path), "wb") as wav:
            wav.setnchannels(2)
            wav.setsampwidth(2)
            wav.setframerate(RATE)
            wav.writeframes((signal * 32767).astype("<i2").tobytes())
        subprocess.run(
            ["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav_path),
             "-c:a", "vorbis", "-strict", "-2", "-q:a", "2", str(path)],
            check=True,
        )


def main():
    # (seed, seconds, stride, air cut-off): farther sleighs lose more of the top.
    clips = [(21, 7.0, 0.56, 8000.0), (22, 8.5, 0.52, 7000.0), (23, 6.0, 0.6, 9000.0)]
    for index, (seed, seconds, stride, cutoff) in enumerate(clips, start=1):
        write_ogg(pan_across(sleigh(seed, seconds, stride, cutoff), seed), OUT / f"sleigh_bells_{index}.ogg")


if __name__ == "__main__":
    main()
