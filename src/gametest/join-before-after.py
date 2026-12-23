"""Dev only: joins each before-*/after-* pair of DemoGifsClientGameTest side by side, with labels.

Usage: join-before-after.py <frames dir>/before-after <output dir>. Needs Pillow.
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

GAP = 8
MARGIN = 14
QUALITY = 88

frames, output = Path(sys.argv[1]), Path(sys.argv[2])
output.mkdir(parents=True, exist_ok=True)
font = ImageFont.load_default(28)
for before in sorted(frames.glob("before-*.png")):
    name = before.stem.removeprefix("before-")
    pair = [Image.open(before).convert("RGB"), Image.open(frames / f"after-{name}.png").convert("RGB")]
    width, height = pair[0].size
    joined = Image.new("RGB", (width * 2 + GAP, height), "white")
    for index, (image, label) in enumerate(zip(pair, ("Before", "After"))):
        left = index * (width + GAP)
        joined.paste(image, (left, 0))
        draw = ImageDraw.Draw(joined)
        box = draw.textbbox((left + MARGIN, MARGIN), label, font=font)
        draw.rectangle((box[0] - 8, box[1] - 6, box[2] + 8, box[3] + 6), fill=(0, 0, 0))
        draw.text((left + MARGIN, MARGIN), label, font=font, fill="white")
    target = output / f"before-after-{name}.webp"
    joined.save(target, quality=QUALITY)
    print(target)
