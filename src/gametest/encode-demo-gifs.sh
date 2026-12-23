#!/bin/sh
# Dev only: turns each frame folder written by DemoGifsClientGameTest into a looping animated WebP.
# Usage: encode-demo-gifs.sh <frames dir> <output dir>. Needs img2webp (libwebp) on PATH.
set -eu

FRAMES_DIR="$1"
OUTPUT_DIR="$2"
FRAME_MILLIS=100

mkdir -p "$OUTPUT_DIR"
for dir in "$FRAMES_DIR"/*/; do
	[ -f "${dir}0000.png" ] || continue
	name=$(basename "$dir")
	if [ -f "${dir}0001.png" ]; then
		# Lossy frames break the moon's glow up into blocks; the sky clips are small without loss.
		case "$name" in
			*-in-the-sky) quality="-lossless -q 80" ;;
			*) quality="-lossy -q 84" ;;
		esac
		# shellcheck disable=SC2086
		img2webp -loop 0 $quality -m 4 -d "$FRAME_MILLIS" "$dir"*.png -o "$OUTPUT_DIR/$name.webp" > /dev/null
	else
		# A single frame is a still picture: no loss.
		cwebp -quiet -lossless "${dir}0000.png" -o "$OUTPUT_DIR/$name.webp"
	fi
	echo "$OUTPUT_DIR/$name.webp"
done

if [ -d "$FRAMES_DIR/before-after" ]; then
	/usr/bin/python3 "$(dirname "$0")/join-before-after.py" "$FRAMES_DIR/before-after" "$OUTPUT_DIR"
fi
