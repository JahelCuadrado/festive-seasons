"""Synthesises the far-off music box clips: original audio, no samples. The tunes are public
domain carols ("Silent Night", Gruber 1818; "Jingle Bells", Pierpont 1857), arranged here.

A music box is a steel comb plucked by the pins of a turning cylinder:
- each tine rings a clean, bright tone that dies away within a second or two (higher tines die
  faster); a little octave and twelfth give it its glassy sparkle;
- the pin release makes a tiny click at the start of every note;
- a small box plays high (melody around C6) with a few soft bass notes under it;
- far away: quiet (peak about -20 dBFS), the very top rolled off by the air, and only a short,
  light echo (the sleigh bells taught us that long dark reverb sounds creepy).

Rendered at 44.1 kHz. Needs numpy and ffmpeg (its built-in Vorbis encoder, which only writes
stereo; the box plays non-positional, so the slight stereo spread is kept).
Usage: python3 tools/synthesize_music_box.py   (from the mod folder)
"""

import subprocess
import tempfile
import wave
from pathlib import Path

import numpy as np

RATE = 44100
OUT = Path("src/main/resources/assets/festiveseasons/sounds/ambient")
CLIP_PEAK = 0.1  # -20 dBFS: at the edge of hearing, like the sleigh bells
AIR_CUTOFF = 5500.0  # distance: the top octave fades first
TAIL_SECONDS = 1.6

# Partials of a tine as (frequency ratio, level, decay speed relative to the fundamental).
PARTIALS = ((1.0, 1.0, 1.0), (2.0, 0.32, 2.6), (3.0, 0.12, 4.5))

NOTE_INDEX = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def frequency(note):
    """'E5' -> Hz, equal temperament, A4 = 440 Hz."""
    name, octave = note[0], int(note[1:])
    semitones = NOTE_INDEX[name] + 12 * (octave + 1) - 69
    return 440.0 * 2.0 ** (semitones / 12.0)


def tine(rng, note, level):
    """One plucked tine: clean partials with a fast decay and a soft pin click."""
    base = frequency(note)
    # Higher tines are shorter and stiffer: they ring for less time.
    ring = float(np.clip(1.5 * (523.0 / base) ** 0.6, 0.35, 2.4))
    length = int(RATE * ring * 3.5)
    t = np.arange(length) / RATE
    sound = np.zeros(length)
    for ratio, partial_level, decay in PARTIALS:
        if base * ratio > RATE * 0.45:
            continue
        phase = rng.uniform(0.0, 2.0 * np.pi)
        sound += partial_level * np.sin(2.0 * np.pi * base * ratio * t + phase) * np.exp(-t * decay / ring)
    attack = int(RATE * 0.002)
    sound[:attack] *= np.linspace(0.0, 1.0, attack)
    click_length = int(RATE * 0.006)
    click = highpass(rng.normal(0.0, 1.0, click_length), 2500.0)
    sound[:click_length] += 0.05 * click * np.exp(-np.arange(click_length) / (RATE * 0.0012))
    return sound * level


def onepole(signal, cutoff):
    alpha = 1.0 - np.exp(-2.0 * np.pi * cutoff / RATE)
    out = np.empty_like(signal)
    state = 0.0
    for index, sample in enumerate(signal):
        state += alpha * (sample - state)
        out[index] = state
    return out


def lowpass(signal, cutoff):
    return onepole(onepole(signal, cutoff), cutoff)


def highpass(signal, cutoff):
    return signal - onepole(signal, cutoff)


def light_echo(signal):
    """Two soft, slightly duller reflections (snowy open land): no reverb tail."""
    out = signal.copy()
    for delay, gain in ((0.11, 0.16), (0.23, 0.07)):
        offset = int(RATE * delay)
        out[offset:] += gain * lowpass(signal[:-offset], 3500.0)
    return out


def play(score, beat, seed, bass_level=0.22):
    """score: list of (melody note or None, beats, bass note or None)."""
    rng = np.random.default_rng(seed)
    total = sum(beats for _, beats, _ in score) * beat + TAIL_SECONDS
    mix = np.zeros(int(RATE * total) + RATE * 4)
    moment = 0.25
    for melody, beats, bass in score:
        # A turning cylinder is not a metronome: tiny timing and loudness differences.
        when = int(RATE * (moment + rng.normal(0.0, 0.004)))
        if melody:
            note = tine(rng, melody, rng.uniform(0.85, 1.0))
            mix[when:when + note.size] += note[: mix.size - when]
        if bass:
            note = tine(rng, bass, bass_level * rng.uniform(0.9, 1.0))
            mix[when:when + note.size] += note[: mix.size - when]
        moment += beats * beat
    mix = mix[: int(RATE * (moment + TAIL_SECONDS))]
    mix = light_echo(lowpass(mix, AIR_CUTOFF))
    fade_in, fade_out = int(RATE * 0.01), int(RATE * 0.8)
    mix[:fade_in] *= np.linspace(0.0, 1.0, fade_in)
    mix[-fade_out:] *= np.linspace(1.0, 0.0, fade_out) ** 2
    return mix / (np.max(np.abs(mix)) + 1e-9) * CLIP_PEAK


def silent_night():
    """First line, in C, 6/8 (a beat is an eighth note): Silent night, holy night, all is calm,
    all is bright."""
    phrase = [
        ("G5", 1.5, "C4"), ("A5", 0.5, None), ("G5", 1, None), ("E5", 3, "G4"),
        ("G5", 1.5, "C4"), ("A5", 0.5, None), ("G5", 1, None), ("E5", 3, "G4"),
        ("D6", 2, "G3"), ("D6", 1, None), ("B5", 3, "D4"),
        ("C6", 2, "C4"), ("C6", 1, None), ("G5", 3, "E4"),
    ]
    return play(phrase, 0.34, 31)


def jingle_bells():
    """Chorus, in C, quarter-note beats: Jingle bells, jingle bells, jingle all the way, oh what
    fun it is to ride in a one-horse open sleigh."""
    phrase = [
        ("E6", 1, "C4"), ("E6", 1, None), ("E6", 2, "G4"),
        ("E6", 1, "C4"), ("E6", 1, None), ("E6", 2, "G4"),
        ("E6", 1, "C4"), ("G6", 1, None), ("C6", 1.5, "E4"), ("D6", 0.5, None),
        ("E6", 4, "C4"),
        ("F6", 1, "F4"), ("F6", 1, None), ("F6", 1.5, "A4"), ("F6", 0.5, None),
        ("F6", 1, "C4"), ("E6", 1, None), ("E6", 1, "G4"), ("E6", 0.5, None), ("E6", 0.5, None),
        ("E6", 1, "C4"), ("D6", 1, None), ("D6", 1, "G4"), ("E6", 1, None),
        ("D6", 2, "G3"), ("G6", 2, "B3"),
    ]
    return play(phrase, 0.3, 32)


def spread(signal):
    """A slightly wide stereo image: the right channel a few samples late and a touch duller."""
    delay = int(RATE * 0.0006)
    right = np.concatenate([np.zeros(delay), lowpass(signal, 9000.0)[:-delay]])
    return np.stack([signal, right], axis=1)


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
    write_ogg(spread(silent_night()), OUT / "music_box_1.ogg")
    write_ogg(spread(jingle_bells()), OUT / "music_box_2.ogg")


if __name__ == "__main__":
    main()
