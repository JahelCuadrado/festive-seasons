"""Makes the mod's background sounds from real, freely usable recordings.

Usage: python3 tools/make_sounds.py [folder with the downloads]   (needs ffmpeg)

Synthesized howls and bells were rejected twice (user, 2026-12-19 and 2026-12-22): keep recordings.
The bats are silent: vanilla's squeaks did not sound like a flock (user, 2026-12-22).

Sources:
- Wolf, Denali National Park. Credit: NPS (U.S. National Park Service, public domain).
  https://www.nps.gov/subjects/sound/sounds-wolf.htm
- Hooded crow, by straget, CC0. https://freesound.org/s/404687 (its public preview file)
- Sleigh bells, by The Midnite Wolf, CC0. https://commons.wikimedia.org/wiki/File:Sleigh_bells.wav
"""

import subprocess
import sys
import tempfile
import urllib.request
from pathlib import Path

OUT = Path(__file__).parent.parent / "src/main/resources/assets/festiveseasons/sounds/ambient"
WOLF = ("wolf.mp3", "https://www.nps.gov/nps-audiovideo/legacy/mp3/nri/avElement/nri-WolfDENA.mp3")
BELLS = ("bells.wav", "https://upload.wikimedia.org/wikipedia/commons/c/ce/Sleigh_bells.wav")
CROW = ("crow.mp3", "https://cdn.freesound.org/previews/404/404687_7707368-hq.mp3")

# Wind out of the way, the far-off dullness kept.
WOLF_TONE = "highpass=f=280,highpass=f=220,lowpass=f=3500,afftdn=nr=12"
CROW_TONE = "highpass=f=500,lowpass=f=4500:poles=1,afftdn=nr=10"
# Far away: the air takes the high ring away.
BELL_TONE = "highpass=f=900,lowpass=f=3200,lowpass=f=4500:poles=1"
# FFmpeg's Vorbis encoder only writes stereo.
STEREO = "aformat=channel_layouts=stereo"
PEAK_DB = -2.0

# name: (recording, start, seconds, filters)
CLIPS = {
    # One wolf, its whole howl; a second wolf joins the recording right after.
    "wolf_howl": (WOLF, 0.24, 4.2, f"{WOLF_TONE},afade=in:d=0.03,"
                  "afade=out:st=1.5:d=2.7:curve=hsin"),
    # Four caws in a row, and two.
    "crow_caw_1": (CROW, 4.12, 3.0, f"{CROW_TONE},afade=in:d=0.03,afade=out:st=2.8:d=0.2"),
    "crow_caw_2": (CROW, 4.88, 1.4, f"{CROW_TONE},afade=in:d=0.03,afade=out:st=1.25:d=0.15"),
    # The sleigh comes and goes.
    "sleigh_bells_1": (BELLS, 0.0, 7.2, f"{BELL_TONE},afade=in:d=2.4,afade=out:st=5.0:d=2.2"),
    "sleigh_bells_2": (BELLS, 2.3, 4.9, f"{BELL_TONE},afade=in:d=1.4,afade=out:st=3.1:d=1.8"),
}


def run(arguments):
    return subprocess.run(["ffmpeg", "-hide_banner", *arguments], capture_output=True, text=True)


def main(folder):
    OUT.mkdir(parents=True, exist_ok=True)
    for name, url in (WOLF, CROW, BELLS):
        if not (folder / name).exists():
            request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            (folder / name).write_bytes(urllib.request.urlopen(request, timeout=60).read())
    for clip, (source, start, length, filters) in CLIPS.items():
        cut = ["-ss", str(start), "-t", str(length), "-i", str(folder / source[0])]
        measured = run([*cut, "-af", f"{filters},volumedetect", "-f", "null", "-"]).stderr
        peak = float(measured.split("max_volume:")[1].split("dB")[0])
        target = OUT / f"{clip}.ogg"
        made = run(["-y", *cut, "-af", f"{filters},volume={PEAK_DB - peak}dB,{STEREO}", "-ar",
                    "44100", "-c:a", "vorbis", "-strict", "-2", "-q:a", "1", "-map_metadata", "-1",
                    str(target)])
        if made.returncode:
            sys.exit(made.stderr)
        print(f"{clip}: {target.stat().st_size // 1024} KB")


if __name__ == "__main__":
    if len(sys.argv) > 1:
        main(Path(sys.argv[1]))
    else:
        with tempfile.TemporaryDirectory() as temporary:
            main(Path(temporary))
