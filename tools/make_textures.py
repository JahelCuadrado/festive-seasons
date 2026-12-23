"""Draws every Festive Seasons texture: original pixel art in a vanilla style (short hue-shifted
ramps, light from the top left). Deterministic: the same script always writes the same PNGs.

Usage: python3 tools/make_textures.py [MINECRAFT_CLIENT_JAR]   (from the mod folder)

The Santa trader skin is vanilla's wandering trader with recoloured clothes, so it reads
wandering_trader.png from the Minecraft 26.3 client jar (default: Loom's cache,
~/.gradle/caches/fabric-loom/26.3/minecraft-client.jar; run ./gradlew build once to fill it).
The snowy-leaves sprites follow the cut-out pattern of vanilla's leaf textures, read from the same jar.
"""

import colorsys
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

ASSETS = Path("src/main/resources/assets/festiveseasons")
BLOCK = ASSETS / "textures/block"
CHEST = ASSETS / "textures/entity/chest"
SCARF = ASSETS / "textures/entity/scarf"
ENTITY = ASSETS / "textures/entity"
PARTICLE = ASSETS / "textures/particle"  # vanilla's particle atlas stitches every namespace's particle/
COSTUME_SHAPES_JAVA = Path(
    "src/client/java/com/einsteinmods/festiveseasons/client/entity/CostumeShapes.java"
)
CLEAR = (0, 0, 0, 0)

SNOW = [(255, 255, 255, 255), (247, 254, 254, 255), (232, 246, 248, 255), (210, 232, 238, 255)]


def new(width, height):
    return Image.new("RGBA", (width, height), CLEAR)


def save(image, folder, name):
    folder.mkdir(parents=True, exist_ok=True)
    image.save(folder / f"{name}.png")


# --- Snow ---------------------------------------------------------------------------------------


VANILLA_SNOW = "assets/minecraft/textures/block/snow.png"
VANILLA_SNOWY_GRASS_SIDE = "assets/minecraft/textures/block/grass_block_snow.png"
SNOW_SIDE_ROWS = 8  # the snowy grass side's snow never reaches below this row


def snow_cap_top(minecraft_jar):
    """Vanilla's snow block, pixel for pixel (pixel-art skill, rule 12; it replaced random noise).
    Solid cover: holes read as a torn blanket once the cap overhangs the block edge."""
    return read_vanilla(minecraft_jar, VANILLA_SNOW)


def snow_cap_side(minecraft_jar):
    """The snow overhang of vanilla's snowy grass side, with its drips: its snow pixels (pale and
    unsaturated) are kept, the dirt below becomes clear."""
    side = read_vanilla(minecraft_jar, VANILLA_SNOWY_GRASS_SIDE)
    image = new(16, 16)
    for y in range(SNOW_SIDE_ROWS):
        for x in range(16):
            pixel = side.getpixel((x, y))
            _, saturation, value = colorsys.rgb_to_hsv(*(c / 255 for c in pixel[:3]))
            if saturation < 0.15 and value > 0.6:
                image.putpixel((x, y), pixel)
    return image


# --- Lights -------------------------------------------------------------------------------------

BULB_COLOURS = [  # (lit, off): warm white and three classic colours; off is dark glass
    ((255, 236, 186), (38, 36, 30)),  # warm white
    ((236, 58, 52), (44, 20, 20)),  # red
    ((255, 186, 60), (44, 34, 18)),  # gold
    ((84, 140, 246), (20, 26, 46)),  # blue
]
# Dark leaf green: barely shows against the leaves by day and stays dim at night, when the whole
# light quad is emissive.
WIRE = (20, 36, 22, 255)
FRAMES = 8
FRAME_TIME = 5  # ticks per frame: the whole cycle lasts two seconds
HALF_CYCLE = FRAMES // 2  # even bulbs for one second, then odd bulbs for one second
# Wire height on every face, below the snow cap's drips (up to 5 rows). The same on every face and
# at both edges of it (wire_y), so a lit row's string runs on unbroken round the tree.
LIGHT_STRING_BASE = 6
LIGHT_LAYOUTS = 2  # TreeDecorations.LIGHT_LAYOUTS: neighbouring blocks swap each pair's colours
BULB_XS = range(1, 16, 4)  # four 2x2 bulbs, 4 px apart also across the face edge (13 -> 17)
BULB_HIGHLIGHT = 50
# Even/odd stays unbroken across neighbouring faces only with an even number of bulbs per face,
# evenly spaced also across the edge.
assert len(BULB_XS) % 2 == 0 and BULB_XS[0] + 16 - BULB_XS[-1] == BULB_XS.step


def wire_y(base, x):
    """A string sagging two pixels in the middle of the face."""
    return base + round(2 * (1 - ((x - 7.5) / 7.5) ** 2))


def lit_bulb(frame, bulb):
    """Like a real Christmas tree: the even bulbs light, then the odd ones. Every face and
    tree runs in the same phase (no offsets), and the parity is the bulb's place along the string,
    so it carries on across neighbouring faces: an even number of evenly spaced bulbs per face
    (BULB_XS) keeps it unbroken sideways and round corners."""
    return (frame // HALF_CYCLE + bulb) % 2 == 0


def bulb(image, x, y, colours, lit):
    """A 2x2 bulb hanging from the wire, a highlight in its top left corner, when lit; an unlit bulb
    is a single pixel of dark glass under the wire, so only the lit half of the string reads."""
    bright, dark = colours
    if not lit:
        image.putpixel((x, y), dark + (255,))
        return
    for dx in range(2):
        for dy in range(2):
            colour = bright
            if dx == 0 and dy == 0:
                colour = tuple(min(255, c + BULB_HIGHLIGHT) for c in colour)
            image.putpixel((x + dx, y + dy), colour + (255,))


def light_string(image, top, base, frame, layout):
    """One face's stretch of the string: four bulbs, one of each colour. Layout 1 swaps the colours
    of each pair (red, white, blue, gold): neighbouring blocks alternate layouts, so the even bulbs
    of the string are white and gold on one block and red and blue on the next, and every half of
    the blink shows all four colours."""
    for x in range(16):
        image.putpixel((x, top + wire_y(base, x)), WIRE)
    for index, x in enumerate(BULB_XS):
        colours = BULB_COLOURS[(index ^ layout) % len(BULB_COLOURS)]
        bulb(image, x, top + wire_y(base, x) + 1, colours, lit_bulb(frame, index))


def lights(layout):
    """One sagging string of four bulbs (warm white, red, gold, blue) blinking even/odd
    (lit_bulb), on every open side of a lit leaf row (TreeDecorations#hasLights)."""
    image = new(16, 16 * FRAMES)
    for frame in range(FRAMES):
        light_string(image, frame * 16, LIGHT_STRING_BASE, frame, layout)
    return image


def lights_meta():
    return {"animation": {"frametime": FRAME_TIME, "interpolate": False}}


# --- Tinsel (FestiveLeavesModel swags; one PNG per TinselColour and sparkle layout) -------------

TINSEL_RAMPS = {  # dark, mid, light, high: hue-shifted metallic ramps, light from the top
    "gold": [(132, 84, 22), (196, 142, 38), (236, 194, 70), (255, 236, 150)],
    "silver": [(112, 122, 140), (168, 178, 194), (210, 218, 230), (244, 247, 252)],
    "red": [(104, 16, 30), (168, 30, 44), (218, 58, 66), (255, 140, 136)],
    "blue": [(24, 48, 116), (44, 92, 186), (88, 146, 232), (176, 212, 255)],
}
TINSEL_GLINT = (255, 255, 255)
TINSEL_FRAMES = 16
TINSEL_FRAME_TIME = 4  # ticks per frame: one slow glint cycle every 3.2 seconds
TINSEL_LAYOUTS = 2  # TreeDecorations.TINSEL_LAYOUTS
TINSEL_TOP = 2.0  # strand centre at both face edges, so every face joins its neighbours
TINSEL_SAG = 6.0  # how far the middle of the swag droops below its ends
TINSEL_ROUNDNESS = 3.0  # above 2: a round, wide bottom, so swags read as drapes, not zigzags
TINSEL_GLINTS = [  # (x along the strand, frame of the brightest glint) per sparkle layout
    [(3, 0), (11, 6), (7, 11)],
    [(13, 3), (5, 8), (9, 14)],
]


def tinsel_centre(x):
    """Centre of the drooping strand at column x (float): a round-bottomed U with equal ends."""
    return TINSEL_TOP + TINSEL_SAG * (1 - abs((x - 7.5) / 8) ** TINSEL_ROUNDNESS)


def tinsel_strand():
    """Shade index (0 dark .. 3 high) per pixel of the fuzzy strand, the same for every colour and
    layout so neighbouring faces always join; also the centre row of each column."""
    rng = random.Random(41)
    pixels = {}
    centres = []
    for x in range(16):
        ends = [tinsel_centre(x - 0.5), tinsel_centre(x), tinsel_centre(x + 0.5)]
        low, high = round(min(ends)), round(max(ends))
        centres.append(round(tinsel_centre(x)))
        for y in range(low, high + 1):
            pixels[(x, y)] = 3 if rng.random() < 0.18 else 2 if (x + y) % 2 == 0 else 1
        if rng.random() < 0.7:
            pixels[(x, low - 1)] = 3 if rng.random() < 0.35 else 2
        if rng.random() < 0.75:
            pixels[(x, high + 1)] = 1 if rng.random() < 0.5 else 0
        if rng.random() < 0.12:
            pixels[(x, high + 2)] = 0
    return pixels, centres


def tinsel(colour_index, ramp, layout):
    """A swag of fuzzy metallic tinsel drooping across the face; a few strand pixels glint white
    in turn (a small cross at the peak), each colour and layout out of step with the others."""
    pixels, centres = tinsel_strand()
    image = new(16, 16 * TINSEL_FRAMES)
    shift = colour_index * TINSEL_FRAMES // (len(TINSEL_RAMPS) * TINSEL_LAYOUTS) * TINSEL_LAYOUTS
    for frame in range(TINSEL_FRAMES):
        top = frame * 16
        for (x, y), shade in pixels.items():
            image.putpixel((x, top + y), ramp[shade] + (255,))
        for x, peak in TINSEL_GLINTS[layout]:
            y = centres[x]
            distance = min((frame - peak - shift) % TINSEL_FRAMES, (peak + shift - frame) % TINSEL_FRAMES)
            if distance == 0:
                image.putpixel((x, top + y), TINSEL_GLINT + (255,))
                for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                    if 0 <= x + dx < 16:
                        image.putpixel((x + dx, top + y + dy), ramp[3] + (255,))
            elif distance == 1:
                image.putpixel((x, top + y), ramp[3] + (255,))
    return image


def tinsel_meta():
    return {"animation": {"frametime": TINSEL_FRAME_TIME, "interpolate": False}}


# --- Door wreath --------------------------------------------------------------------------------

WREATH_GREENS = [(28, 84, 40, 255), (44, 112, 52, 255), (70, 142, 66, 255)]
BERRY = (196, 32, 40, 255)
BOW = [(214, 40, 48, 255), (150, 24, 32, 255)]


def door_wreath():
    rng = random.Random(21)
    image = new(16, 16)
    centre_x, centre_y = 7.5, 7.0
    for y in range(16):
        for x in range(16):
            distance = ((x - centre_x) ** 2 + (y - centre_y) ** 2) ** 0.5
            if 2.6 <= distance <= 4.9:
                light = (x - centre_x) + (y - centre_y) < 0
                index = 2 if light and rng.random() < 0.6 else 1 if rng.random() < 0.65 else 0
                image.putpixel((x, y), WREATH_GREENS[index])
    for x, y in [(5, 3), (10, 4), (4, 8), (11, 9), (8, 2)]:
        image.putpixel((x, y), BERRY)
    # Bow at the bottom, two loops and tails.
    for x, y, shade in [
        (6, 11, 0), (9, 11, 0), (5, 11, 1), (10, 11, 1), (7, 11, 0), (8, 11, 0),
        (7, 12, 1), (8, 12, 1), (6, 13, 0), (9, 13, 0), (6, 14, 1), (9, 14, 1),
    ]:
        image.putpixel((x, y), BOW[shade])
    return image


# --- Chests -------------------------------------------------------------------------------------


def box_faces(u, v, width, height, depth):
    """Vanilla box UV (ModelPart.Cube): face -> (x, y, w, h) on the sheet."""
    return {
        "top": (u + depth, v, width, depth),
        "bottom": (u + depth + width, v, width, depth),
        "west": (u, v + depth, depth, height),
        "north": (u + depth, v + depth, width, height),
        "east": (u + depth + width, v + depth, depth, height),
        "south": (u + 2 * depth + width, v + depth, width, height),
    }


# Wrapped-present chests: vanilla's own Christmas chest (entity/chest/christmas*.png), recoloured
# per wrapping (pixel-art skill, rule 12). Each vanilla pixel is classed as paper, ribbon, knot
# (the double chest's bow knot) or accent (the latch) by its colour in that sheet, then its brightness rank
# inside its class is mapped onto the wrapping's ramp for that class. Mojang's grain, the dark
# Christmas-tree print on the body, the coloured inside and the ribbon's light and shade are kept
# pixel for pixel; only the colours change. The single chest is red paper with a gold ribbon; the
# double halves are green paper with a cream ribbon and a red knot where the halves meet.
VANILLA_CHRISTMAS_CHESTS = {
    "": "assets/minecraft/textures/entity/chest/christmas.png",
    "_left": "assets/minecraft/textures/entity/chest/christmas_left.png",
    "_right": "assets/minecraft/textures/entity/chest/christmas_right.png",
}
CHEST_LATCH = (0, 0, 6, 5)  # the latch's box UVs (ChestModel lock: 2x4x1 at 0,0), single chest
PAPER, RIBBON, KNOT, ACCENT = "paper", "ribbon", "knot", "accent"
# Brightness rank (0 darkest, 1 lightest) inside a class -> ramp position. Paper: deep, shadow,
# base, light; ribbon, knot and accent: shade, base, light.
PAPER_ANCHORS = (0.05, 0.4, 0.7, 0.95)
TRIM_ANCHORS = (0.1, 0.5, 0.9)


def classify_chest(vanilla):
    """class -> {(x, y): luminance} for every opaque pixel of a vanilla Christmas chest sheet."""
    red_paper = vanilla.getpixel((20, 33))[0] > vanilla.getpixel((20, 33))[1] * 2
    classes = {PAPER: {}, RIBBON: {}, KNOT: {}, ACCENT: {}}
    for y in range(vanilla.height):
        for x in range(vanilla.width):
            pixel = vanilla.getpixel((x, y))
            if pixel[3] == 0:
                continue
            r, g, b, _ = pixel
            if (r, g, b) == (0, 0, 0):
                continue
            if x < CHEST_LATCH[2] and y < CHEST_LATCH[3]:
                kind = ACCENT
            elif r > 180 and g > 160:
                kind = RIBBON
            elif red_paper:
                kind = PAPER
            else:
                # Green paper: the red knot; the olive tree trunks stay paper, as in vanilla.
                kind = KNOT if r > 1.5 * g else PAPER
            classes[kind][(x, y)] = 0.299 * r + 0.587 * g + 0.114 * b
    return classes


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def rank_to_ramp(rank, anchors, ramp):
    """Piecewise-linear: rank at anchors[i] gives ramp[i]; beyond the ends the end tone is kept."""
    if rank <= anchors[0]:
        return ramp[0]
    for i in range(1, len(anchors)):
        if rank <= anchors[i]:
            return mix(ramp[i - 1], ramp[i], (rank - anchors[i - 1]) / (anchors[i] - anchors[i - 1]))
    return ramp[-1]


def ranks(luminances):
    """Each distinct luminance -> its share of the class's pixels that are darker (0..1)."""
    ordered = sorted(luminances.values())
    total = len(ordered)
    return {lum: (ordered.index(lum) + ordered.count(lum) / 2) / total for lum in set(ordered)}


def lighten(colour, t):
    return mix(colour, (255, 255, 255), t)


def chest_ramps(wrapping):
    base, light, shadow = wrapping["paper"]
    # Deep shadow: darker and a little bluer than the shadow tone (hue shift towards blue).
    deep = (round(shadow[0] * 0.62), round(shadow[1] * 0.64), min(255, round(shadow[2] * 0.74 + 8)),
            255)
    ribbon_base, ribbon_shade = wrapping["ribbon"]
    accent = wrapping["accent"]
    accent_shade = (round(accent[0] * 0.7), round(accent[1] * 0.7), round(accent[2] * 0.75), 255)
    return {PAPER: (PAPER_ANCHORS, (deep, shadow, base, light)),
            RIBBON: (TRIM_ANCHORS, (ribbon_shade, ribbon_base, lighten(ribbon_base, 0.35))),
            # The knot is the ribbon gathered tight: its own colour, one step darker.
            KNOT: (TRIM_ANCHORS, (mix(ribbon_shade, (0, 0, 24), 0.3), ribbon_shade, ribbon_base)),
            ACCENT: (TRIM_ANCHORS, (accent_shade, accent, lighten(accent, 0.3)))}


def chest(wrapping, vanilla):
    """vanilla: one of vanilla's Christmas chest sheets; returns it in this wrapping's colours."""
    image = vanilla.copy()
    ramps = chest_ramps(wrapping)
    for kind, pixels in classify_chest(vanilla).items():
        if not pixels:
            continue
        anchors, ramp = ramps[kind]
        rank_of = ranks(pixels)
        for (x, y), lum in pixels.items():
            image.putpixel((x, y), rank_to_ramp(rank_of[lum], anchors, ramp))
    return image


WRAPPINGS = {
    "festive_green": {
        "paper": [(30, 96, 52, 255), (40, 118, 62, 255), (22, 74, 40, 255)],
        "accent": (236, 240, 232, 255),
        "ribbon": [(212, 40, 46, 255), (160, 26, 34, 255)],
    },
    "festive_blue": {
        "paper": [(34, 56, 120, 255), (46, 72, 146, 255), (24, 40, 92, 255)],
        "accent": (226, 238, 252, 255),
        "ribbon": [(214, 220, 228, 255), (160, 168, 182, 255)],
    },
    "festive_red": {
        "paper": [(176, 28, 36, 255), (196, 40, 46, 255), (128, 18, 26, 255)],
        "accent": (246, 204, 84, 255),
        "ribbon": [(236, 238, 242, 255), (184, 190, 204, 255)],
    },
    "festive_gold": {
        "paper": [(214, 168, 56, 255), (232, 192, 84, 255), (160, 118, 34, 255)],
        "accent": (252, 236, 170, 255),
        "ribbon": [(190, 30, 40, 255), (136, 20, 28, 255)],
    },
    "festive_purple": {
        "paper": [(92, 40, 132, 255), (112, 54, 156, 255), (64, 26, 96, 255)],
        "accent": (220, 214, 236, 255),
        "ribbon": [(214, 220, 228, 255), (160, 168, 182, 255)],
    },
    "festive_snow": {
        "paper": [(236, 242, 248, 255), (248, 250, 252, 255), (196, 208, 222, 255)],
        "accent": (70, 120, 200, 255),
        "ribbon": [(52, 96, 176, 255), (34, 64, 128, 255)],
    },
    "festive_pink": {
        "paper": [(226, 98, 160, 255), (238, 120, 178, 255), (176, 64, 120, 255)],
        "accent": (252, 226, 240, 255),
        "ribbon": [(214, 220, 228, 255), (160, 168, 182, 255)],
    },
    "festive_teal": {
        "paper": [(30, 140, 140, 255), (44, 162, 158, 255), (20, 100, 104, 255)],
        "accent": (226, 248, 244, 255),
        "ribbon": [(236, 192, 70, 255), (178, 132, 38, 255)],
    },
    "festive_silver": {
        "paper": [(184, 190, 200, 255), (206, 212, 220, 255), (136, 142, 154, 255)],
        "accent": (244, 248, 252, 255),
        "ribbon": [(52, 96, 176, 255), (34, 64, 128, 255)],
    },
    "festive_orange": {
        "paper": [(226, 116, 34, 255), (240, 138, 52, 255), (170, 80, 20, 255)],
        "accent": (252, 222, 150, 255),
        "ribbon": [(92, 40, 132, 255), (64, 26, 96, 255)],
    },
    "festive_navy": {
        "paper": [(26, 32, 78, 255), (36, 44, 98, 255), (16, 20, 54, 255)],
        "accent": (246, 204, 84, 255),
        "ribbon": [(236, 192, 70, 255), (178, 132, 38, 255)],
    },
    "festive_lime": {
        "paper": [(126, 196, 52, 255), (146, 214, 70, 255), (90, 150, 34, 255)],
        "accent": (244, 252, 228, 255),
        "ribbon": [(226, 98, 160, 255), (176, 64, 120, 255)],
    },
}


# --- Scarves ------------------------------------------------------------------------------------

KNIT = [(255, 255, 255, 255), (222, 222, 222, 255), (176, 176, 176, 255)]
GOLEM_RED = [(200, 40, 44, 255), (160, 28, 34, 255), (120, 20, 26, 255)]
GOLEM_STRIPE = (236, 236, 228, 255)


# Knitted wool (pixel-art skill, rule 12): pieces are painted flat (design only), then each
# texel moves along its colour's ramp by the brightness of vanilla wool or cloth: the sheep's
# wool (SheepFurModel UVs, or its body side tiled for other boxes) or the plains villager's
# clothes (same VillagerModel UVs). Fixed steps, no random grain.
WOOL_SWATCH_SHEET = "assets/minecraft/textures/entity/sheep/sheep_wool.png"
WOOL_SWATCH_FACE = (34, 14, 8, 16)  # sheep wool body box (28,8; 8x16x6), north face
SHEEP_WOOL_BOXES = ((28, 8, 8, 16, 6), (0, 16, 4, 6, 4), (0, 0, 6, 6, 6))
VILLAGER_CLOTH_SHEET = "assets/minecraft/textures/entity/villager/type/plains.png"
VILLAGER_CLOTH_BOXES = ((0, 38, 8, 20, 6), (44, 22, 4, 8, 4), (40, 38, 8, 4, 4))
KNIT_STEP = 0.08  # brightness ratio per ramp step
KNIT_STEPS = (-2, 1)  # darkest and lightest step


def box_rects(*boxes):
    return [rect for box in boxes for rect in box_faces(*box).values()]


def face_steps(sheet, rects):
    """(x, y) -> ramp step: each texel's brightness over its face's mean, in KNIT_STEPs."""
    steps = {}
    for x0, y0, w, h in rects:
        lums = {}
        for y in range(h):
            for x in range(w):
                pixel = sheet.getpixel((x0 + x, y0 + y))
                if pixel[3]:
                    lums[(x0 + x, y0 + y)] = luminance(pixel[:3])
        if not lums:
            continue
        mean = sum(lums.values()) / len(lums)
        for texel, lum in lums.items():
            steps[texel] = max(KNIT_STEPS[0], min(KNIT_STEPS[1], round((lum / mean - 1) / KNIT_STEP)))
    return steps


def wool_swatch_steps(minecraft_jar, size):
    """Steps for a whole sheet of the given size, tiling the sheep's wool body side."""
    x0, y0, w, h = WOOL_SWATCH_FACE
    swatch = face_steps(read_vanilla(minecraft_jar, WOOL_SWATCH_SHEET), [WOOL_SWATCH_FACE])
    return {(x, y): swatch.get((x0 + x % w, y0 + y % h), 0)
            for y in range(size[1]) for x in range(size[0])}


def villager_cloth_steps(minecraft_jar):
    return face_steps(read_vanilla(minecraft_jar, VILLAGER_CLOTH_SHEET), box_rects(*VILLAGER_CLOTH_BOXES))


def knitted(image, steps):
    """Shades every opaque texel of image by its step (see face_steps); returns image."""
    for (x, y), step in steps.items():
        if step and x < image.width and y < image.height:
            pixel = image.getpixel((x, y))
            if pixel[3]:
                image.putpixel((x, y), ramp(pixel, step))
    return image


def knit(x, y, palette):
    """Knitted look: rows of 'V' stitches, darker between them."""
    return palette[2] if (x + y) % 4 == 3 else palette[1] if (x + y) % 2 else palette[0]


def wolf_scarf():
    image = new(64, 32)
    # Band round the front of the upper body (box at 21,0; 8x6x7, side rows start at y 7).
    for y in range(7, 10):
        for x in range(21, 51):
            image.putpixel((x, y), KNIT[0])
    # Ring on the end cap, two pixels wide.
    for y in range(0, 7):
        for x in range(28, 36):
            if x < 30 or x > 33 or y < 2 or y > 4:
                image.putpixel((x, y), KNIT[0])
    return image


def cat_scarf():
    image = new(64, 32)
    # Band round the neck end of the body (box at 20,0; 4x16x6, side rows start at y 6).
    for y in range(6, 9):
        for x in range(20, 40):
            image.putpixel((x, y), KNIT[0])
    return image


def golem_scarf():
    image = new(128, 128)
    faces = box_faces(0, 40, 18, 12, 11)
    stripe_rows = {1}
    for name in ("west", "north", "east", "south"):
        x0, y0, w, _ = faces[name]
        for y in range(3):
            for x in range(w):
                colour = GOLEM_STRIPE if y in stripe_rows else GOLEM_RED[0]
                image.putpixel((x0 + x, y0 + y), colour)
    # Draped over the shoulders: a frame on the top face around the neck.
    x0, y0, w, h = faces["top"]
    for y in range(h):
        for x in range(w):
            if x < 4 or x >= w - 4 or y < 2 or y >= h - 2:
                image.putpixel((x0 + x, y0 + y), GOLEM_RED[0])
    # Tail hanging down the chest, fringed.
    x0, y0, w, _ = faces["north"]
    for y in range(3, 9):
        for x in range(12, 15):
            colour = GOLEM_STRIPE if y in (5, 7) else GOLEM_RED[0]
            image.putpixel((x0 + x, y0 + y), colour)
    for x in (12, 14):
        image.putpixel((x0 + x, y0 + 9), GOLEM_RED[1])
    return image


# --- Frost (glass) ------------------------------------------------------------------------------

FROST = [(255, 255, 255, 255), (236, 246, 252, 255), (212, 232, 246, 255)]


def frost_edge():
    """Frost along the bottom edge only, taller towards both ends. The glass model lays one copy
    along each window edge (rotated), so two strips overlap into a thicker patch at the corners."""
    rng = random.Random(31)
    image = new(16, 16)
    for x in range(16):
        reach = abs(x - 7.5) / 7.5
        height = 1 + round(4 * reach**3) + (1 if rng.random() < 0.35 else 0)
        for depth in range(height):
            y = 15 - depth
            shade = FROST[2] if depth == 0 else FROST[1] if depth < height - 1 else FROST[0]
            image.putpixel((x, y), shade)
        # Feathery crystals: a loose pixel just above the solid frost now and then.
        if rng.random() < 0.3 and height < 6:
            image.putpixel((x, 15 - height - 1), FROST[0])
    return image


# --- Snow golem: face, carrot nose, woolly hat and scarf (SnowGolemDressLayer) ------------------

COAL = [(28, 28, 32, 255), (58, 58, 66, 255)]
CARROT = [(246, 142, 40, 255), (222, 112, 26, 255), (184, 84, 18, 255)]
WOOL_RED = [(206, 42, 46, 255), (170, 30, 36, 255), (130, 20, 28, 255)]
WOOL_WHITE = [(250, 250, 250, 255), (226, 230, 234, 255), (196, 202, 210, 255)]
WOOL_GREEN = [(44, 128, 64, 255), (32, 100, 50, 255), (22, 74, 38, 255)]


def fill_box(image, faces, pixel):
    for name, (x0, y0, w, h) in faces.items():
        for y in range(h):
            for x in range(w):
                image.putpixel((x0 + x, y0 + y), pixel(name, x, y, w, h))


def snow_golem_dress():
    image = new(64, 64)
    # Head copy (texOffs 0,0; 8x8x8): only the front face, snow with a coal face.
    x0, y0, w, h = box_faces(0, 0, 8, 8, 8)["north"]
    face = {(2, 2): 0, (2, 3): 1, (5, 2): 0, (5, 3): 1,
            (1, 5): 0, (2, 6): 0, (3, 6): 1, (4, 6): 1, (5, 6): 0, (6, 5): 0}
    for y in range(h):
        for x in range(w):
            colour = SNOW[1] if (x * 3 + y) % 4 else SNOW[0]
            if (x, y) in face:
                colour = COAL[face[(x, y)]]
            image.putpixel((x0 + x, y0 + y), colour)
    # Carrot nose (texOffs 32,0; 1x1x4): darker towards the tip (north), rings every other pixel.
    def carrot(name, x, y, w, h):
        if name in ("north", "south"):
            return CARROT[2] if name == "north" else CARROT[1]
        along = x if name in ("west", "east") else y
        if name == "east":
            along = w - 1 - x
        ramp = CARROT[0] if along >= 2 else CARROT[1]
        return CARROT[2] if along == 1 and name in ("west", "east") else ramp
    fill_box(image, box_faces(32, 0, 1, 1, 4), carrot)
    # Pompom (texOffs 44,0; 3x3x3): white wool.
    fill_box(image, box_faces(44, 0, 3, 3, 3), lambda n, x, y, w, h: knit(x, y, WOOL_WHITE))
    # Beanie (texOffs 0,16; 8x3x8): red knit with a white turned-up band at the bottom.
    fill_box(image, box_faces(0, 16, 8, 3, 8),
             lambda n, x, y, w, h: knit(x, y, WOOL_WHITE) if n in ("west", "north", "east", "south") and y == h - 1
             else knit(x, y, WOOL_RED))
    # Scarf ring (texOffs 0,36; 10x2x10) and tail (texOffs 44,24; 2x5x1): green with red stripes.
    fill_box(image, box_faces(0, 36, 10, 2, 10),
             lambda n, x, y, w, h: knit(x, y, WOOL_RED) if (x // 2) % 3 == 0 else knit(x, y, WOOL_GREEN))
    fill_box(image, box_faces(44, 24, 2, 5, 1),
             lambda n, x, y, w, h: knit(x, y, WOOL_RED) if y in (1, 3) else knit(x, y, WOOL_GREEN))
    return image


# --- Santa hat (SantaHatLayer) ------------------------------------------------------------------

VELVET = [(214, 34, 40, 255), (184, 24, 32, 255), (146, 16, 24, 255)]
FUR = [(255, 255, 255, 255), (238, 240, 242, 255), (214, 218, 224, 255)]


# Painted flat, light from the top front (top lit, sides base, underside shadow), then shaded:
# velvet by the folds of the plains villager's jacket front, fur by the sheep's wool, both tiled
# (knitted()). No formula speckle.
VILLAGER_JACKET_FRONT = (6, 44, 8, 20)


def velvet(name, x, y, w, h):
    return VELVET[2] if name == "bottom" else ramp(VELVET[0], 1) if name == "top" else VELVET[0]


def fur(name, x, y, w, h):
    return FUR[2] if name == "bottom" else FUR[0]


def beard_fur(name, x, y, w, h):
    """The Santa trader's beard and hair (santa_trader): the older speckled fur, kept as it was."""
    return FUR[2] if (x * 5 + y * 3) % 7 == 0 else FUR[1] if (x + y) % 3 == 0 else FUR[0]


def tiled_steps(minecraft_jar, path, face, size):
    """Steps for a whole sheet of the given size, tiling one face of a vanilla texture."""
    x0, y0, w, h = face
    swatch = face_steps(read_vanilla(minecraft_jar, path), [face])
    return {(x, y): swatch.get((x0 + x % w, y0 + y % h), 0)
            for y in range(size[1]) for x in range(size[0])}


def santa_hat(minecraft_jar):
    velvet_hat = new(64, 64)
    fur_hat = new(64, 64)
    # Cap (8x4x8): velvet, the two bottom rows of the sides are the white fur band.
    for n, rect in box_faces(0, 0, 8, 4, 8).items():
        x0, y0, w, h = rect
        for y in range(h):
            for x in range(w):
                if n in SIDES and y >= h - 2:
                    fur_hat.putpixel((x0 + x, y0 + y), fur(n, x, y, w, h))
                else:
                    velvet_hat.putpixel((x0 + x, y0 + y), velvet(n, x, y, w, h))
    fill_box(velvet_hat, box_faces(0, 16, 4, 4, 4), velvet)  # tip
    fill_box(fur_hat, box_faces(32, 0, 3, 3, 3), fur)  # pompom
    knitted(velvet_hat, tiled_steps(minecraft_jar, VILLAGER_CLOTH_SHEET, VILLAGER_JACKET_FRONT, (64, 64)))
    knitted(fur_hat, wool_swatch_steps(minecraft_jar, (64, 64)))
    velvet_hat.alpha_composite(fur_hat)
    return velvet_hat


# --- Santa trader (WanderingTraderRendererMixin) -----------------------------------------------
# The wandering trader himself dressed up as Santa: vanilla's wandering_trader.png (read from the
# Minecraft client jar at generation time, never shipped as is) with its clothes recoloured. Box
# UVs of VillagerModel (64x64): head 0,0 (8x10x8), nose 24,0 (2x4x2), hat shell 32,0 (8x10x8,
# inflated 0.51), body 16,20 (8x12x6), jacket 0,38 (8x20x6, inflated 0.5, open at the front),
# sleeves 44,22 (4x8x4), folded forearms 40,38 (8x4x4), legs 0,22 (4x12x4). The face (skin, eyes,
# unibrow) and the nose keep vanilla's pixels; the blue hood goes (the Santa hat replaces it) and
# the hat shell carries only a fake beard below the nose.

VANILLA_TRADER = "assets/minecraft/textures/entity/wandering_trader/wandering_trader.png"
DEFAULT_MINECRAFT_JAR = Path.home() / ".gradle/caches/fabric-loom/26.3/minecraft-client.jar"

BELT = [(46, 40, 42, 255), (30, 26, 28, 255)]
GOLD = [(252, 220, 96, 255), (226, 176, 52, 255), (170, 122, 32, 255)]
SIDES = ("west", "north", "east", "south")
TRADER_FOREHEAD = (189, 139, 114, 255)  # vanilla's own skin tones (bd8b72, b07a68)
TRADER_SKIN_EDGE = (176, 122, 104, 255)


def put(image, faces, name, x, y, colour):
    x0, y0, _, _ = faces[name]
    image.putpixel((x0 + x, y0 + y), colour)


# Vanilla trader colour -> Santa colour. Robe blues become red velvet, tunic greens a darker red,
# gold trims white fur, dark belt leather black; the pouches, buckle and skin keep their colours.
ROBE_RED = {
    "435f91": (222, 44, 48, 255),
    "3f5172": (204, 32, 40, 255),
    "375482": (204, 32, 40, 255),
    "2c456c": (184, 26, 34, 255),
    "24395e": (160, 20, 28, 255),
    "24324a": (132, 14, 22, 255),
    "811200": (160, 20, 28, 255),
    "851300": (160, 20, 28, 255),
    "620e00": (132, 14, 22, 255),
}
TUNIC_RED = {
    "3d4f33": (178, 26, 34, 255),
    "313d29": (156, 20, 28, 255),
    "313e29": (156, 20, 28, 255),
    "283420": (140, 16, 24, 255),
    "262f20": (120, 12, 20, 255),
}
TRIM_FUR = {"f2c039": FUR[0], "cc8e29": FUR[1], "a45f1e": FUR[2]}
HEM_FUR = {"620e00": FUR[1], "811200": FUR[0]}
BELT_BLACK = {"3c2a23": BELT[0], "382721": BELT[1]}


def read_vanilla_trader(minecraft_jar):
    import io
    import zipfile

    with zipfile.ZipFile(minecraft_jar) as jar:
        return Image.open(io.BytesIO(jar.read(VANILLA_TRADER))).convert("RGBA")


def recolour_region(image, x0, y0, width, height, *tables):
    for y in range(y0, y0 + height):
        for x in range(x0, x0 + width):
            pixel = image.getpixel((x, y))
            if pixel[3] == 0:
                continue
            key = "%02x%02x%02x" % pixel[:3]
            for table in tables:
                if key in table:
                    image.putpixel((x, y), table[key])
                    break


def santa_trader(minecraft_jar):
    image = read_vanilla_trader(minecraft_jar)
    head = box_faces(0, 0, 8, 10, 8)
    # Head: the hood's blue and red lining become white hair; the face keeps its skin, eyes and
    # unibrow (rows 5-7); forehead and lining round the face become the trader's own skin, and the
    # two rows below the nose are beard.
    fill_box(image, {name: head[name] for name in ("top", "west", "east", "south")},
             hair_pixel)
    x0, y0, _, _ = head["north"]
    for y in range(10):
        for x in range(8):
            edge = x in (0, 7)
            if y <= 4:
                image.putpixel((x0 + x, y0 + y), TRADER_SKIN_EDGE if edge else TRADER_FOREHEAD)
            elif y == 7 and edge:
                image.putpixel((x0 + x, y0 + y), TRADER_SKIN_EDGE)
            elif y >= 8:
                image.putpixel((x0 + x, y0 + y), beard_fur("north", x, y, 8, 10))
    # Hat shell (vanilla's hood): cleared, then a fake beard below the nose, round the jaw and under
    # the chin. The nose (in front of the shell) stays vanilla.
    shell = box_faces(32, 0, 8, 10, 8)

    def beard(name, x, y, w, h):
        if name == "north":
            return beard_fur(name, x, y, w, h) if y >= 8 else CLEAR
        if name == "west":
            return beard_fur(name, x, y, w, h) if y >= 8 and x >= w - 3 else CLEAR
        if name == "east":
            return beard_fur(name, x, y, w, h) if y >= 8 and x <= 2 else CLEAR
        if name == "bottom":
            return beard_fur(name, x, y, w, h)  # only its front shows below the jaw
        return CLEAR
    fill_box(image, shell, beard)
    # The beard's tip falls on the tunic, in the opening of the robe.
    body = box_faces(16, 20, 8, 12, 6)
    bx, by, _, _ = body["north"]
    for x, y in ((2, 0), (3, 0), (4, 0), (5, 0), (2, 1), (3, 1), (4, 1), (5, 1), (3, 2), (4, 2)):
        image.putpixel((bx + x, by + y), beard_fur("north", x, y, 8, 12))
    # Clothes: robe and sleeves red velvet, tunic darker red, gold trims white fur, belts black.
    # Robe: fur along the opening (top and front faces) and a two-row fur hem; the gold chain on
    # its side and back stays gold.
    recolour_region(image, 6, 38, 8, 21, TRIM_FUR)  # top face and front opening
    recolour_region(image, 0, 59, 28, 3, TRIM_FUR, HEM_FUR)  # hem
    recolour_region(image, 0, 38, 28, 24, BELT_BLACK, ROBE_RED)
    recolour_region(image, 16, 20, 28, 18, BELT_BLACK, TUNIC_RED)  # tunic (buckle stays gold)
    recolour_region(image, 44, 22, 16, 12, ROBE_RED)  # sleeves
    recolour_region(image, 40, 38, 24, 8, TRIM_FUR, ROBE_RED)  # forearms: cuffs, hands stay
    # Legs: black boots (only their lower part shows under the robe).
    fill_box(image, box_faces(0, 22, 4, 12, 4), lambda n, x, y, w, h: BELT[(x + y) % 2])
    return image


def hair_pixel(name, x, y, w, h):
    """Head sides, back and top: white hair; the side column next to the face shows the cheek."""
    front = x == w - 1 if name == "west" else x == 0 if name == "east" else False
    if front and 5 <= y <= 7:
        return TRADER_SKIN_EDGE
    return beard_fur(name, x, y, w, h)


# --- Reindeer (LlamaRendererMixin, LlamaDecorLayerMixin, ReindeerLayer) -------------------------
# Box UVs of LlamaModel (128x64): snout 0,0 (4x4x9), neck 0,14 (8x18x6), ears 17,0 (3x3x2), body
# 29,0 (12x18x10, turned 90 degrees: its north face is the belly, south the back, top the chest,
# bottom the rump; on the west face column 0 meets the back, on the east face column 9), legs
# 29,29 (4x14x4), chests 45,28 and 45,41 (8x8x3).

DEER = [(150, 104, 66, 255), (128, 86, 54, 255), (104, 68, 42, 255), (80, 52, 34, 255)]
CREAM = [(240, 228, 204, 255), (222, 206, 178, 255), (196, 178, 150, 255)]
HOOF = [(52, 44, 40, 255), (34, 28, 26, 255)]
MUZZLE = [(70, 50, 40, 255), (40, 30, 26, 255)]
ANTLER = [(222, 200, 160, 255), (196, 170, 128, 255), (160, 134, 98, 255)]
WOOD = [(150, 110, 62, 255), (118, 84, 46, 255), (86, 60, 34, 255)]


def deer(name, x, y, w, h):
    shade = (x * 3 + y * 5) % 9
    base = DEER[0] if name == "top" else DEER[1]
    return DEER[2] if shade == 0 else base


VANILLA_LLAMA = "assets/minecraft/textures/entity/llama/llama_brown.png"
REINDEER_BROWN = (118, 86, 62, 255)  # greyer and darker than the llama's orange brown
REINDEER_MANE = (88, 64, 48, 255)
REINDEER_CREAM = (226, 214, 192, 255)
REINDEER_HOOF = (52, 44, 40, 255)
REINDEER_FUR_STEP = 0.08  # one ramp step per 8 % of brightness away from the face's mean
REINDEER_STEPS = 2  # tones per material: base +-2 steps, five in all (pixel-art skill)
REINDEER_EYE_LUMINANCE = 60  # darker vanilla pixels on the face are the llama's eyes: kept


def reindeer(minecraft_jar):
    """Fur from vanilla's brown llama (pixel-art skill, rule 12): each texel's brightness against
    its face's mean, in whole steps of a fixed reindeer ramp. Materials by region: brown coat,
    darker mane down the back of the neck and the spine, cream bib, belly, inner ears and rump
    patch, dark hooves and muzzle; the llama's eyes are kept. The chests keep vanilla's pixels."""
    llama = read_vanilla(minecraft_jar, VANILLA_LLAMA)

    def material(part, name, x, y, w, h):
        if part == "snout":
            return MUZZLE[0] if name == "north" else REINDEER_CREAM if name == "bottom" \
                else REINDEER_BROWN
        if part == "neck":
            if name == "north" and y >= 8:
                return REINDEER_CREAM
            return REINDEER_MANE if name == "south" else REINDEER_BROWN
        if part == "ears":
            return REINDEER_CREAM if name == "north" else REINDEER_BROWN
        if part == "body":
            if name == "north":
                return REINDEER_CREAM
            if name == "bottom" and 2 <= x <= w - 3 and y >= 2:
                return REINDEER_CREAM
            return REINDEER_MANE if name == "south" else REINDEER_BROWN
        if part == "legs":
            return REINDEER_HOOF if name == "bottom" or y >= h - 2 else REINDEER_BROWN
        return None

    return repaint_llama(llama, material, MUZZLE[1])


def repaint_llama(llama, material, eye):
    """Vanilla's llama pixels as brightness steps of the ramp of each spot's material."""
    image = new(128, 64)
    parts = {"snout": box_faces(0, 0, 4, 4, 9), "neck": box_faces(0, 14, 8, 18, 6),
             "ears": box_faces(17, 0, 3, 3, 2), "body": box_faces(29, 0, 12, 18, 10),
             "legs": box_faces(29, 29, 4, 14, 4)}
    for part, faces in parts.items():
        for name, (x0, y0, w, h) in faces.items():
            lums = [luminance(llama.getpixel((x0 + x, y0 + y))[:3])
                    for y in range(h) for x in range(w) if llama.getpixel((x0 + x, y0 + y))[3]]
            mean = sum(lums) / len(lums) if lums else 1.0
            for y in range(h):
                for x in range(w):
                    pixel = llama.getpixel((x0 + x, y0 + y))
                    lum = luminance(pixel[:3])
                    if part == "neck" and name == "north" and y < 8 and \
                            lum < REINDEER_EYE_LUMINANCE:
                        image.putpixel((x0 + x, y0 + y), eye)
                        continue
                    step = round((lum / mean - 1) / REINDEER_FUR_STEP)
                    step = max(-REINDEER_STEPS, min(REINDEER_STEPS, step))
                    colour = material(part, name, x, y, w, h)
                    image.putpixel((x0 + x, y0 + y), ramp(colour, step))
    for v in (28, 41):  # pack chests, never shown on trader llamas: vanilla's
        for x0, y0, w, h in box_faces(45, v, 8, 8, 3).values():
            image.paste(llama.crop((x0, y0, x0 + w, y0 + h)), (x0, y0))
    return image


def reindeer_harness():
    """Drawn on vanilla's llama decor model (the trader carpet's shell): a red collar with gold
    bells and a red saddle cloth with gold edges over the back."""
    image = new(128, 64)
    # No halter on the snout: the decor shell is inflated 0.5, so straps on its sides showed edge-on
    # as a red line across the face when seen from the front (user, 2026-12-21).
    # Collar low on the neck, gold bells along its middle.
    neck = box_faces(0, 14, 8, 18, 6)

    def collar(name, x, y, w, h):
        if name not in SIDES or y not in (13, 14, 15):
            return CLEAR
        if y == 14 and x % 3 == 1:
            return GOLD[0]
        return VELVET[0] if y == 13 else VELVET[1]
    fill_box(image, neck, collar)
    # Saddle cloth on the back, draped four pixels down each side, gold edge all round.
    body = box_faces(29, 0, 12, 18, 10)

    # Velvet saddle cloth (pixel-art skill): the back, facing up, in the lit tone with two short
    # crease strokes; the drapes down each side one step darker with one hanging fold, wavy at its
    # foot. Gold edge: lit top row, shaded bottom row and drape edge. Vanilla's carpets are wool
    # grain (lone pixels), so their pixels are not borrowed here.
    back_creases = {(3, 6), (4, 6), (5, 6), (8, 11), (8, 12)}

    def cloth(name, x, y, w, h):
        if not 3 <= y <= h - 4:
            return CLEAR
        edge = GOLD[1] if y == 3 else GOLD[2] if y == h - 4 else None
        if name == "south":
            return edge or (VELVET[1] if (x, y) in back_creases else VELVET[0])
        side = x if name == "west" else w - 1 - x if name == "east" else None
        if side is None or side > 3:
            return CLEAR
        fold = side == 1 and 5 <= y <= h - 6 - (y // 4) % 2
        return edge or (GOLD[2] if side == 3 else VELVET[2] if fold else VELVET[1])
    fill_box(image, body, cloth)
    return image



# Flat antler (ReindeerLayer#addAntler): one plane 12 wide, 16 tall, column 0 at the head's
# middle side, row 0 at the top. Like a real reindeer's (user's reference photos, 2026-12-22): a
# 2-pixel beam leaves the head, sweeps outwards, rises and curves back inwards at the top (a C),
# with two tines standing straight up from it. Painted at 0,0 for the llama and at
# GOAT_ANTLER_UV for the goat (its collar takes the top left of the goat texture).
ANTLER_SHAPE = [
    "......#.....",
    ".......##...",
    "........##..",
    ".........##.",
    "..........##",
    ".......#..##",
    ".......#..##",
    "....#..#..##",
    "....#..#.##.",
    "....#..###..",
    "....####....",
    "...###......",
    "..##........",
    ".##.........",
    "##..........",
    "##..........",
]
ANTLER_WIDTH = 12
ANTLER_HEIGHT = 16
GOAT_ANTLER_UV = (32, 16)


def antler_tone(x, y):
    """Light from the top front: the top pixel of each run light, the outer pixel of the beam
    in shadow, the rest the base tone (the ANTLER ramp from the bone block)."""
    def on(px, py):
        return 0 <= py < ANTLER_HEIGHT and 0 <= px < ANTLER_WIDTH and ANTLER_SHAPE[py][px] == "#"
    if not on(x, y - 1):
        return ANTLER[0]
    if not on(x + 1, y) and on(x - 1, y):
        return ANTLER[2]
    return ANTLER[1]


def paint_antler(image, u, v):
    """The antler plane's two faces (a box ANTLER_WIDTH x ANTLER_HEIGHT x 0 at u,v): front, and the back mirrored so the
    shape matches seen from behind."""
    faces = box_faces(u, v, ANTLER_WIDTH, ANTLER_HEIGHT, 0)
    for name, mirrored in (("north", False), ("south", True)):
        x0, y0, w, h = faces[name]
        for y in range(h):
            for x in range(w):
                sx = w - 1 - x if mirrored else x
                if ANTLER_SHAPE[y][sx] == "#":
                    image.putpixel((x0 + x, y0 + y), antler_tone(sx, y))


def reindeer_antlers(minecraft_jar):
    """ReindeerLayer: flat antler plane (12x16x0 box) at 0,0; bell box 2x2x2 at 0,16; nose box
    2x2x2 at 16,16."""
    image = new(32, 32)
    paint_antler(image, 0, 0)
    fill_box(image, box_faces(0, 16, 2, 2, 2),
             lambda n, x, y, w, h: GOLD[2] if n == "bottom" else GOLD[0] if y == 0 and x == 0 else GOLD[1])
    fill_box(image, box_faces(16, 16, 2, 2, 2),
             lambda n, x, y, w, h: (255, 120, 110, 255) if n == "north" and x == 0 and y == 0 else (236, 40, 40, 255))
    return image


# --- Lote 4: garlands --------------------------------------------------------------------------

GARLAND_ROWS = 6  # GarlandModel shows the top 6 rows of each frame


def garland(layout):
    """One sagging string of four bulbs along the top rows, for fences and stair eaves. Same
    bulbs, colours, timing and even/odd blinking as the tree lights (light_string), all in one
    phase; four evenly spaced bulbs per block, so the alternation carries on across neighbouring
    blocks; the wire meets the next block's at the same height. Layouts as for the trees."""
    image = new(16, 16 * FRAMES)
    for frame in range(FRAMES):
        light_string(image, frame * 16, 0, frame, layout)
    return image


# --- Lote 5: goat reindeer, Christmas sweaters, horse bells ----------------------------------------

LEATHER = [(170, 46, 40, 255), (138, 32, 32, 255), (98, 22, 24, 255)]  # red-dyed leather
NOSE_RED = (236, 40, 40, 255)
NOSE_SHINE = (255, 120, 110, 255)
NOSE_SIDE = (212, 32, 34, 255)
NOSE_DARK = (176, 24, 28, 255)


def gold_bell(name, x, y, w, h):
    return GOLD[2] if name == "bottom" else GOLD[0] if y == 0 and x == 0 else GOLD[1]


# The goat nose's head-on face (its box "top" after GoatModel's tilt), lit from the top left:
# shine, light, base, side shade and dark, like a ball.
GOAT_NOSE_FRONT = ((NOSE_SHINE, NOSE_RED, NOSE_RED),
                   (NOSE_RED, NOSE_RED, NOSE_SIDE),
                   (NOSE_RED, NOSE_SIDE, NOSE_DARK))


def goat_reindeer(minecraft_jar):
    """GoatReindeerLayer (64x32): flat antler plane (12x16x0 box) at GOAT_ANTLER_UV, bell
    2x2x1.5 at 0,16, nose 3x3x3 at 16,16, collar ring (11x2x11 box round the front of the body)
    at 16,0."""
    image = new(64, 32)
    # Antler plane: the llama reindeer's own (see paint_antler).
    paint_antler(image, *GOAT_ANTLER_UV)
    fill_box(image, box_faces(0, 16, 2, 2, 2), gold_bell)
    # Nose: shaded like a ball on the head-on face; sides a shade darker, the hidden bottom darkest.
    fill_box(image, box_faces(16, 16, 3, 3, 3),
             lambda n, x, y, w, h: GOAT_NOSE_FRONT[y][x] if n == "top"
             else NOSE_SIDE if n in ("west", "east") else NOSE_DARK if n == "bottom" else NOSE_RED)
    # Collar: red velvet with the folds of vanilla cloth, a gold stud every fourth pixel along
    # its sides.
    collar = new(64, 32)
    fill_box(collar, box_faces(16, 0, 11, 2, 11),
             lambda n, x, y, w, h: VELVET[2] if n == "bottom" else VELVET[0])
    knitted(collar, tiled_steps(minecraft_jar, VILLAGER_CLOTH_SHEET, VILLAGER_JACKET_FRONT, (64, 32)))
    image.alpha_composite(collar)
    for n, (x0, y0, w, h) in box_faces(16, 0, 11, 2, 11).items():
        if n in SIDES:
            for x in range(2, w, 4):
                image.putpixel((x0 + x, y0 + 1), GOLD[1])
    return image


def horse_bells():
    """HorseBellsLayer: leather strap round the neck (4x2x7 box at 0,0), bells sample the gold
    patch at 0,16."""
    image = new(32, 32)

    def strap(name, x, y, w, h):
        if name in ("top", "bottom"):
            return LEATHER[2]
        if y == 0:
            return LEATHER[0]
        return LEATHER[1] if (x + y) % 4 else LEATHER[2]
    fill_box(image, box_faces(0, 0, 4, 2, 7), strap)
    for y in range(16, 24):
        for x in range(0, 8):
            image.putpixel((x, y), GOLD[0] if (x + y) % 4 == 0 else GOLD[1] if y < 21 else GOLD[2])
    return image


# Ugly Christmas sweater: knitted bands read from the neck down.
SWEATER_RED = [(196, 36, 42, 255), (166, 26, 34, 255), (128, 18, 26, 255)]
SWEATER_GREEN = [(40, 130, 62, 255), (30, 104, 50, 255), (20, 78, 38, 255)]
SWEATER_WHITE = [(250, 250, 246, 255), (228, 230, 230, 255), (200, 204, 206, 255)]
TRUNK = (104, 64, 36, 255)
SNOWFLAKE = ("x.x", ".x.", "x.x")
TREE = (".g.", "ggg", ".t.")
# Row kinds: rib (edge stitches), line (plain contrast row), plain (base colour), motif
# (snowflakes and trees, three rows).
# No zig/zag rows: one-pixel peaks next to the motifs read as a checkerboard (pixel-art skill,
# "larger patterns").
CREEPER_ROWS = ["rib", "line", "plain", "plain", "plain", "motif0", "motif1", "motif2", "plain",
                "plain", "line", "rib"]
# The body's 16 rows run neck to tail: ribbed collar, two motif bands, ribbed hem at the tail.
SHEEP_ROWS = ["rib", "line", "plain", "plain", "motif0", "motif1", "motif2", "plain", "plain",
              "motif0", "motif1", "motif2", "plain", "plain", "line", "rib"]


def sweater_pixel(kind, x, y, base, accent, contrast):
    """One stitch, unshaded: base wool, accent (second colour) and contrast (white) motifs. x runs
    round the body; the knit texture comes later from vanilla wool (knitted())."""
    if kind == "rib":
        return accent[0]
    if kind == "line":
        return contrast[0]
    if kind.startswith("motif"):
        row = int(kind[-1])
        column = x % 8
        if column in (3, 7):
            return base[0]
        if column < 3:
            return contrast[0] if SNOWFLAKE[row][column] == "x" else base[0]
        key = TREE[row][column - 4]
        return accent[0] if key == "g" else TRUNK if key == "t" else base[0]
    return base[0]


def sweater_face(image, faces, rows, base, accent, contrast, skip=()):
    """Paints the four sides of a box with the sweater bands (row 0 at the face's top) and its
    top and bottom with the base knit; x keeps counting round the box so motifs wrap."""
    around = 0
    for name in SIDES:
        x0, y0, w, h = faces[name]
        if name not in skip:
            for y in range(min(h, len(rows))):
                for x in range(w):
                    image.putpixel((x0 + x, y0 + y), sweater_pixel(rows[y], around + x, y, base, accent, contrast))
        around += w
    for name in ("top", "bottom"):
        if name in skip:
            continue
        x0, y0, w, h = faces[name]
        for y in range(h):
            for x in range(w):
                image.putpixel((x0 + x, y0 + y), base[0])


# Villager sweaters (generic and per profession): wool with collar, cuffs and hem in the trim and
# one tidy band of small diamonds in a colour only a little off the wool, painted flat; the folds
# and knit texture come from vanilla's plains villager clothes at the same UVs (knitted()).
CREAM = (240, 230, 204)
MOTIF_MIX = 0.38  # how far the band colour moves from the wool towards cream or the trim
LIGHT_BASE = 150  # wool luminance above which the band goes darker (towards the trim)
DIAMOND = (".x.", "x.x", ".x.")
DIAMOND_PERIOD = 4


def mix(rgb, other, amount):
    return tuple(round(a + (b - a) * amount) for a, b in zip(rgb, other))


def luminance(rgb):
    return 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2]


def calm_palette(base_rgb, trim_rgb):
    """Wool, trim (collar, cuffs, hem) and band colour, all opaque and unshaded."""
    target = trim_rgb if luminance(base_rgb) > LIGHT_BASE else CREAM
    return {
        "base": tuple(base_rgb) + (255,),
        "trim": tuple(trim_rgb) + (255,),
        "motif": mix(base_rgb, target, MOTIF_MIX) + (255,),
    }


def calm_knit(x, palette):
    return palette["base"]


def ribbing(x, palette):
    return palette["trim"]


def diamond_band(top):
    """Band rows from its top row: a line, three rows of diamonds, a line."""
    return {top: "line", top + 1: "diamond0", top + 2: "diamond1", top + 3: "diamond2", top + 4: "line"}


def calm_pixel(kind, x, width, palette):
    """x is the column on its own face; the diamonds mirror round the face centre so every face
    is symmetric."""
    if kind == "trim":
        return ribbing(x, palette)
    if kind == "line":
        return palette["motif"]
    if kind and kind.startswith("diamond"):
        mirrored = x if x < width / 2 else width - 1 - x
        column = mirrored % DIAMOND_PERIOD
        if column < 3 and DIAMOND[int(kind[-1])][column] == "x":
            return palette["motif"]
    return calm_knit(x, palette)


def calm_jacket(image, rows, band_top, palette):
    """Jacket shell (0,38; 8x20x6): ribbed collar (row 0) and hem (last row), one diamond band."""
    jacket = box_faces(0, 38, 8, 20, 6)
    kinds = diamond_band(band_top)
    kinds[0] = kinds[rows - 1] = "trim"
    for name in SIDES:
        x0, y0, w, h = jacket[name]
        for y in range(rows):
            for x in range(w):
                image.putpixel((x0 + x, y0 + y), calm_pixel(kinds.get(y), x, w, palette))
    x0, y0, w, h = jacket["top"]
    for y in range(h):
        for x in range(w):
            image.putpixel((x0 + x, y0 + y), calm_knit(x, palette))


SLEEVE_STRIPES = {}  # plain sleeves: straight stripes read as a candy cane (user, 2026-12-18)


def calm_arms(image, palette):
    """Sleeves (44,22; 4x8x4): plain wool and a cuff on the last two rows.
    Crossed forearms (40,38; 8x4x4): ribbed cuffs next to the bare hands."""
    def sleeve(name, x, y, w, h):
        if name in ("top", "bottom"):
            return calm_knit(x, palette)
        if y >= h - 2:
            return ribbing(x, palette)
        return calm_pixel(SLEEVE_STRIPES.get(y), x, w, palette)
    fill_box(image, box_faces(44, 22, 4, 8, 4), sleeve)

    def forearms(name, x, y, w, h):
        if name in ("west", "east"):
            return calm_knit(x, palette)
        if x in (3, 4):
            return CLEAR
        if x in (2, 5):
            return ribbing(y, palette)
        return calm_knit(x, palette)
    fill_box(image, box_faces(40, 38, 8, 4, 4), forearms)


VILLAGER_WOOL_RED = (184, 38, 44)
VILLAGER_WOOL_GREEN = (40, 112, 60)
VILLAGER_JACKET_ROWS = 12
VILLAGER_BAND_TOP = 3


def villager_sweater(minecraft_jar):
    """Drawn over the villager's biome clothes for unemployed villagers (VillagerModel UVs, see
    santa_trader): the jacket shell (0,38; 8x20x6) down to the waist and the arms (sleeves 44,22
    4x8x4, crossed forearms 40,38 8x4x4) with green ribbed cuffs; the hands stay bare."""
    image = new(64, 64)
    palette = calm_palette(VILLAGER_WOOL_RED, VILLAGER_WOOL_GREEN)
    calm_jacket(image, VILLAGER_JACKET_ROWS, VILLAGER_BAND_TOP, palette)
    calm_arms(image, palette)
    return knitted(image, villager_cloth_steps(minecraft_jar))


# --- Villager sweaters per profession -------------------------------------------------------------
# Drawn in place of the profession clothes (VillagerProfessionLayerMixin swaps the texture of that
# draw): a knee-length sweater with vanilla's profession outfit (aprons, straps, robes, pouches,
# gloves and the hat) composited on top, read from the client jar at generation time, so each
# profession keeps its own details. The diamond band sits low (rows 13-17), where the front shows
# it below the crossed arms (they hide rows up to ~9) whenever the outfit leaves it bare.
PROFESSION_JACKET_ROWS = 20
PROFESSION_BAND_TOP = 13

# profession -> (wool, trim): red and green alternate along a row of workstations; the trim is
# cream, or a colour of that profession's outfit where cream would vanish into it.
PROFESSIONS = {
    "armorer": (VILLAGER_WOOL_RED, CREAM),
    "butcher": (VILLAGER_WOOL_GREEN, VILLAGER_WOOL_RED),
    "cartographer": (VILLAGER_WOOL_GREEN, CREAM),
    "cleric": (VILLAGER_WOOL_GREEN, (210, 170, 60)),
    "farmer": (VILLAGER_WOOL_RED, CREAM),
    "fisherman": (VILLAGER_WOOL_RED, CREAM),
    "fletcher": (VILLAGER_WOOL_GREEN, CREAM),
    "leatherworker": (VILLAGER_WOOL_GREEN, CREAM),
    "librarian": (VILLAGER_WOOL_RED, CREAM),
    "mason": (VILLAGER_WOOL_GREEN, CREAM),
    "shepherd": (VILLAGER_WOOL_RED, CREAM),
    "toolsmith": (VILLAGER_WOOL_GREEN, CREAM),
    "weaponsmith": (VILLAGER_WOOL_RED, CREAM),
}

VANILLA_PROFESSION = "assets/minecraft/textures/entity/villager/profession/{}.png"


def read_vanilla(minecraft_jar, path):
    import io
    import zipfile

    with zipfile.ZipFile(minecraft_jar) as jar:
        return Image.open(io.BytesIO(jar.read(path))).convert("RGBA")


def profession_sweater(profession, minecraft_jar):
    wool, trim = PROFESSIONS[profession]
    palette = calm_palette(wool, trim)
    image = new(64, 64)
    calm_jacket(image, PROFESSION_JACKET_ROWS, PROFESSION_BAND_TOP, palette)
    calm_arms(image, palette)
    knitted(image, villager_cloth_steps(minecraft_jar))
    image.alpha_composite(read_vanilla(minecraft_jar, VANILLA_PROFESSION.format(profession)))
    return image


def creeper_sweater(minecraft_jar):
    """Over the creeper's body only (CreeperModel body 16,16; 8x12x4): green knit with red and
    white bands. The head and its face stay vanilla."""
    image = new(64, 32)
    sweater_face(image, box_faces(16, 16, 8, 12, 4), CREEPER_ROWS, SWEATER_GREEN, SWEATER_RED, SWEATER_WHITE)
    return knitted(image, wool_swatch_steps(minecraft_jar, image.size))


def sheep_sweater(minecraft_jar):
    """Replaces the white sheep's wool (SheepFurModel UVs, 64x32): a sweater round the body 28,8
    (8x16x6, turned 90 degrees so its rows run from the neck to the tail; the box's top face is
    the chest, its bottom face the rump), red legs (0,16; 4x6x4) with white cuffs and a white
    woolly head (0,0; 6x6x6). The rump keeps vanilla's wool (the user: not over the back)."""
    image = new(64, 32)
    sweater_face(image, box_faces(28, 8, 8, 16, 6), SHEEP_ROWS, SWEATER_RED, SWEATER_GREEN, SWEATER_WHITE,
                 skip=("bottom",))
    fill_box(image, box_faces(0, 16, 4, 6, 4),
             lambda n, x, y, w, h: SWEATER_WHITE[0] if n in SIDES and y == h - 1 else SWEATER_RED[0])
    fill_box(image, box_faces(0, 0, 6, 6, 6), lambda n, x, y, w, h: WOOL_WHITE[0])
    wool = read_vanilla(minecraft_jar, WOOL_SWATCH_SHEET)
    knitted(image, face_steps(wool, box_rects(*SHEEP_WOOL_BOXES)))
    for y in range(image.height):
        for x in range(image.width):
            if image.getpixel((x, y))[3] == 0 and wool.getpixel((x, y))[3]:
                image.putpixel((x, y), wool.getpixel((x, y)))
    return image


# --- Christmas food and poinsettias (Lote 6) ----------------------------------------------------

ITEM = ASSETS / "textures/item"

GINGERBREAD = [(222, 150, 84, 255), (194, 120, 60, 255), (164, 94, 44, 255), (104, 56, 28, 255)]
PUDDING = [(124, 70, 44, 255), (98, 52, 34, 255), (74, 38, 26, 255), (44, 22, 16, 255)]
CHOCOLATE = [(132, 84, 54, 255), (104, 62, 40, 255), (80, 46, 30, 255), (54, 30, 20, 255)]
SPONGE = [(246, 230, 196, 255), (226, 204, 160, 255)]
ICING = [(255, 255, 255, 255), (240, 246, 248, 255), (214, 226, 232, 255)]
HOLLY = [(70, 150, 62, 255), (40, 108, 44, 255), (24, 72, 32, 255)]
HOLLY_BERRY = [(236, 52, 52, 255), (170, 24, 32, 255)]
BRACT = [(244, 70, 64, 255), (214, 36, 44, 255), (168, 22, 34, 255), (112, 14, 24, 255)]
LEAF = [(92, 158, 60, 255), (60, 122, 44, 255), (38, 86, 34, 255)]
FLOWER_CENTRE = [(250, 226, 80, 255), (196, 168, 40, 255)]


def mask_pixels(rows):
    """The '#' cells of an ASCII mask, as a set of (x, y)."""
    return {(x, y) for y, row in enumerate(rows) for x, cell in enumerate(row) if cell == "#"}


def paint_shaded(image, cells, ramp, rng, speckle=0.0):
    """Vanilla item shading: dark rim on the bottom and right, light rim on the top and left,
    a lighter upper-left interior and a few speckles."""
    for x, y in cells:
        below = (x, y + 1) not in cells or (x + 1, y) not in cells
        above = (x, y - 1) not in cells or (x - 1, y) not in cells
        if below:
            shade = 3
        elif above:
            shade = 0
        else:
            shade = 1 if x + y < 15 else 2
            if rng.random() < speckle:
                shade = min(3, shade + 1)
        image.putpixel((x, y), ramp[shade])


GINGERBREAD_MAN = [
    "................",
    "......####......",
    ".....######.....",
    ".....######.....",
    ".....######.....",
    "......####......",
    "..############..",
    ".##############.",
    ".##############.",
    "..############..",
    "....########....",
    "....########....",
    "....###..###....",
    "...####..####...",
    "...###....###...",
    "................",
]


def gingerbread_man():
    """Cookie -> a gingerbread man with white icing at the wrists and ankles, a smile, dark eyes
    and two sweet buttons."""
    rng = random.Random(61)
    image = new(16, 16)
    paint_shaded(image, mask_pixels(GINGERBREAD_MAN), GINGERBREAD, rng, 0.15)
    for x, y in [(6, 3), (9, 3)]:
        image.putpixel((x, y), (46, 24, 14, 255))
    for x, y in [(6, 4), (7, 5), (8, 5), (9, 4)]:
        image.putpixel((x, y), ICING[0])
    for x, y in [(2, 7), (3, 8), (2, 8), (13, 7), (12, 8), (13, 8)]:
        image.putpixel((x, y), ICING[0 if y == 7 else 1])
    for x, y in [(4, 13), (5, 13), (6, 12), (10, 12), (11, 13), (12, 13)]:
        image.putpixel((x, y), ICING[1])
    for x, y, colour in [(7, 7, HOLLY_BERRY[0]), (8, 7, HOLLY_BERRY[1]),
                         (7, 9, HOLLY[0]), (8, 9, HOLLY[1])]:
        image.putpixel((x, y), colour)
    return image


def holly_sprig(image, cx, top):
    """Two holly leaves and three berries; (cx, top) is the berries' top-left pixel."""
    for x, y, shade in [(cx - 3, top + 1, 0), (cx - 2, top + 1, 0), (cx - 1, top + 2, 1),
                        (cx - 3, top + 2, 1), (cx - 2, top + 2, 1),
                        (cx + 2, top + 1, 0), (cx + 3, top + 1, 0), (cx + 2, top + 2, 1),
                        (cx + 4, top + 2, 2), (cx + 3, top + 2, 1)]:
        image.putpixel((x, y), HOLLY[shade])
    for x, y, shade in [(cx, top, 0), (cx + 1, top, 1), (cx, top + 1, 1), (cx + 1, top + 1, 0)]:
        image.putpixel((x, y), HOLLY_BERRY[shade])


PUDDING_ROWS = [  # (row, first column, last column) of the dome
    (4, 5, 10), (5, 3, 12), (6, 2, 13), (7, 2, 13), (8, 1, 14), (9, 1, 14), (10, 1, 14),
    (11, 2, 13), (12, 2, 13), (13, 3, 12), (14, 5, 10),
]


def christmas_pudding():
    """Pumpkin pie -> a round Christmas pudding: dark fruity cake with raisins, white icing
    running down from the top and a holly sprig."""
    rng = random.Random(62)
    image = new(16, 16)
    cells = {(x, y) for y, first, last in PUDDING_ROWS for x in range(first, last + 1)}
    paint_shaded(image, cells, PUDDING, rng, 0.0)
    for x, y in cells:
        if PUDDING[1] == image.getpixel((x, y)) and rng.random() < 0.22:
            image.putpixel((x, y), (60, 28, 22, 255) if rng.random() < 0.6 else (150, 52, 40, 255))
    # Icing: the top of the dome plus drips of different lengths.
    drips = {2: 7, 3: 8, 4: 7, 5: 9, 6: 7, 7: 8, 8: 7, 9: 9, 10: 8, 11: 7, 12: 8, 13: 7}
    for x, y in cells:
        bottom = drips.get(x, 6)
        if y <= bottom:
            edge = y == bottom
            image.putpixel((x, y), ICING[2] if edge or x >= 12 else ICING[1] if x + y > 12 else ICING[0])
    holly_sprig(image, 7, 2)
    return image


def yule_log_item():
    """Cake -> a chocolate yule log lying on its side: bark ridges, the rolled sponge spiral at
    the cut end, snow icing along the top and a holly sprig."""
    rng = random.Random(63)
    image = new(16, 16)
    for y in range(6, 14):
        for x in range(1, 15):
            groove = (y + (x // 3)) % 3 == 0
            shade = 3 if y == 13 else 2 if groove else 1 if rng.random() < 0.7 else 0
            image.putpixel((x, y), CHOCOLATE[shade])
    # Cut end on the left: a spiral of sponge and chocolate cream inside the bark.
    end = [
        "..####..",
        ".#ssss#.",
        "#sccccs#",
        "#scsscs#",
        "#scsccs#",
        "#scccss#",
        ".#ssss#.",
        "..####..",
    ]
    for row, line in enumerate(end):
        for column, cell in enumerate(line):
            x, y = column, 6 + row
            if cell == "#":
                image.putpixel((x, y), CHOCOLATE[3 if row > 3 else 2])
            elif cell == "s":
                image.putpixel((x, y), SPONGE[0 if row < 4 else 1])
            elif cell == "c":
                image.putpixel((x, y), CHOCOLATE[1])
    # Snow icing along the top with short drips.
    for x in range(2, 15):
        image.putpixel((x, 5), ICING[0])
        image.putpixel((x, 6), ICING[1] if x % 4 else ICING[2])
        if x % 3 == 1 and x > 7:
            image.putpixel((x, 7), ICING[2])
    for x in range(3, 15):
        image.putpixel((x, 4), ICING[1]) if 4 < x < 14 else None
    holly_sprig(image, 10, 1)
    return image


def yule_bark_pixel(rng, x, y):
    groove = (y * 3 + x // 4) % 4 == 0 or (x + 2 * y) % 11 == 0
    return CHOCOLATE[2 if groove else 1 if rng.random() < 0.75 else 0]


def yule_log_side():
    """North and south faces of the placed yule log (the cake box, rows 8-15 used): bark with
    snow icing and drips along the top, like vanilla's cake frosting."""
    rng = random.Random(64)
    image = new(16, 16)
    for y in range(8, 16):
        for x in range(16):
            image.putpixel((x, y), CHOCOLATE[3] if y == 15 else yule_bark_pixel(rng, x, y))
    for x in range(16):
        image.putpixel((x, 8), ICING[0])
        depth = 1 + (1 if rng.random() < 0.45 else 0) + (1 if rng.random() < 0.15 else 0)
        for y in range(9, 9 + depth):
            image.putpixel((x, y), ICING[1] if y < 8 + depth else ICING[2])
    return image


def yule_log_end():
    """East and west faces and the cut face: the rolled sponge spiral inside the bark, icing on
    top (rows 8-15 used; the box spans columns 1-14)."""
    import math

    image = new(16, 16)
    cx, cy = 7.5, 11.8
    for y in range(8, 16):
        for x in range(16):
            u, v = (x + 0.5 - cx) / 7.6, (y + 0.5 - cy) / 4.4
            radius = math.hypot(u, v)
            if y == 8:
                colour = ICING[0]
            elif y == 9 and x % 5 == 2:
                colour = ICING[2]
            elif radius > 0.86 or x in (0, 15):
                colour = CHOCOLATE[3 if y > 12 else 2]
            else:
                turn = (math.atan2(v, u) / (2 * math.pi)) % 1.0
                cream = (radius * 2.6 + turn) % 1.0 < 0.5
                colour = SPONGE[0 if y < 12 else 1] if cream else CHOCOLATE[1 if y < 12 else 2]
            image.putpixel((x, y), colour)
    return image


def yule_log_top():
    """Top of the placed yule log: snow icing, bark showing along the north and south edges and
    a holly sprig in the middle (the box spans 1-15)."""
    rng = random.Random(65)
    image = new(16, 16)
    for y in range(16):
        for x in range(16):
            if y <= 1 or y >= 14:
                image.putpixel((x, y), yule_bark_pixel(rng, x, y))
            elif y == 2 or y == 13:
                image.putpixel((x, y), ICING[2] if rng.random() < 0.5 else CHOCOLATE[1])
            else:
                image.putpixel((x, y), ICING[0] if rng.random() < 0.7 else ICING[1])
    holly_sprig(image, 7, 6)
    return image


def yule_log_bottom():
    rng = random.Random(66)
    image = new(16, 16)
    for y in range(16):
        for x in range(16):
            image.putpixel((x, y), CHOCOLATE[2 if rng.random() < 0.6 else 3])
    return image


def poinsettia():
    """Poppy -> a red poinsettia (cross plant): a star of pointed red bracts with darker veins,
    a yellow-green flower cluster in the middle, green leaves and stem below."""
    import math

    image = new(16, 16)
    cx, cy = 7.5, 5.5
    # Back ring of bracts (darker, turned half a step), then the front ring.
    for ring, (outer, inner, turn, shift) in enumerate([(6.4, 2.2, math.pi / 6, 1), (5.6, 2.0, 0.0, 0)]):
        for y in range(16):
            for x in range(16):
                px, py = x + 0.5 - cx - 0.5, y + 0.5 - cy - 0.5
                angle = math.atan2(py, px) + math.pi / 2 - turn
                sector = (angle % (math.pi / 3)) - math.pi / 6
                radius = math.hypot(px, py)
                # A bract narrows from its base to a point at the outer radius.
                half_width = (1.0 - radius / outer) * 0.62 + (inner / max(radius, 0.1)) * 0.18
                if radius <= outer and abs(sector) <= half_width:
                    vein = abs(sector) < 0.08 and radius > 1.5
                    shade = 3 if vein else min(3, (1 if px + py < 0 else 2) + shift)
                    if ring == 1 and not vein and radius < 2.2:
                        shade = 0
                    image.putpixel((x, y), BRACT[shade])
    for x, y, shade in [(7, 5, 0), (8, 5, 0), (7, 6, 1), (8, 6, 0), (6, 5, 1), (8, 4, 1)]:
        image.putpixel((x, y), FLOWER_CENTRE[shade])
    image.putpixel((7, 4), (120, 170, 60, 255))
    # Stem and two leaves below the bracts.
    for y in range(11, 16):
        image.putpixel((7 if y < 14 else 8, y), LEAF[1])
    for x, y, shade in [(4, 11, 0), (5, 11, 0), (5, 12, 1), (6, 12, 1), (3, 12, 1),
                        (10, 12, 0), (11, 12, 0), (9, 13, 1), (10, 13, 1), (12, 13, 2)]:
        image.putpixel((x, y), LEAF[shade])
    return image


# --- Santa's sleigh in the night sky -----------------------------------------------------------
# A black silhouette crossing the moon: Santa and his sack in the sleigh, four reindeer in a
# climbing line, the lead reindeer's nose glowing red. Frames stacked top to bottom only move the
# legs (a three-step gallop, each reindeer one step apart); `SantaSleigh` picks a frame by UVs.

SKY_SLEIGH_SILHOUETTE = (0, 0, 0, 255)  # vanilla's night sky is about (3, 3, 5)
SKY_SLEIGH_NOSE = (255, 46, 40, 255)
SKY_SLEIGH_NOSE_GLOW = (255, 70, 56, 120)
SKY_SLEIGH_FRAME_WIDTH = 90
SKY_SLEIGH_FRAME_HEIGHT = 20
SKY_SLEIGH_LEG_FRAMES = 3
SKY_SLEIGH_TOP = 2

# Facing right: the sack behind, Santa (hat drooping back) holding the reins, the curled front.
SKY_SLEIGH_BODY = [
    "..............###.............",
    ".............#..###...........",
    "....#.#......#...###..........",
    ".....#..........#####.........",
    "....###.........######........",
    "...#####........#####.........",
    "..#######......#######........",
    "..#######.....###########.....",
    "#.#######.....#########.......",
    "##########################...#",
    ".#########################..#.",
    ".##########################...",
    "..########################....",
    "...######################.....",
    ".....#..............#.........",
    ".....#..............#......#..",
    "###########################...",
]
SKY_SLEIGH_HAND = (25, 7)

# Facing right: antlers swept back, head and snout at the front.
SKY_REINDEER_UPPER = [
    ".....#.#......",
    "....#.#.#.....",
    ".....####.....",
    ".......####...",
    "........######",
    "........####..",
    ".......###....",
    "##.######.....",
    ".#########....",
    "..########....",
    "...######.....",
]
SKY_REINDEER_NOSE = (13, 4)
SKY_REINDEER_CHEST = (10, 8)
SKY_REINDEER_RUMP = (1, 7)
SKY_REINDEER_LEFTS = [33, 46, 59, 72]

# Gallop: stretched out, gathered under, in between.
SKY_REINDEER_LEGS = [
    [
        "..##....##....",
        ".#.......#....",
        "#.........#...",
    ],
    [
        "...##..##.....",
        "....#..#......",
        "...#....#.....",
    ],
    [
        "..#.#..#.#....",
        "..#.#..#.#....",
        ".#..#..#..#...",
    ],
]


def sky_stamp(image, rows, left, top, colour):
    for y, row in enumerate(rows):
        for x, cell in enumerate(row):
            if cell == "#":
                image.putpixel((left + x, top + y), colour)


def sky_line(image, start, end, colour):
    (x0, y0), (x1, y1) = start, end
    steps = max(abs(x1 - x0), abs(y1 - y0))
    for step in range(steps + 1):
        x = x0 + round((x1 - x0) * step / steps)
        y = y0 + round((y1 - y0) * step / steps)
        image.putpixel((x, y), colour)


def sky_sleigh():
    image = new(SKY_SLEIGH_FRAME_WIDTH, SKY_SLEIGH_FRAME_HEIGHT * SKY_SLEIGH_LEG_FRAMES)
    for frame in range(SKY_SLEIGH_LEG_FRAMES):
        top = frame * SKY_SLEIGH_FRAME_HEIGHT + SKY_SLEIGH_TOP
        sky_stamp(image, SKY_SLEIGH_BODY, 0, top, SKY_SLEIGH_SILHOUETTE)
        # The team climbs: each reindeer one pixel higher than the one behind it.
        tops = [top + 1 - index for index in range(len(SKY_REINDEER_LEFTS))]
        for index, (left, deer_top) in enumerate(zip(SKY_REINDEER_LEFTS, tops)):
            sky_stamp(image, SKY_REINDEER_UPPER, left, deer_top, SKY_SLEIGH_SILHOUETTE)
            legs = SKY_REINDEER_LEGS[(frame + index) % SKY_SLEIGH_LEG_FRAMES]
            sky_stamp(image, legs, left, deer_top + len(SKY_REINDEER_UPPER), SKY_SLEIGH_SILHOUETTE)
        rump_x, rump_y = SKY_REINDEER_RUMP
        chest_x, chest_y = SKY_REINDEER_CHEST
        hand = (SKY_SLEIGH_HAND[0], top + SKY_SLEIGH_HAND[1])
        sky_line(image, hand, (SKY_REINDEER_LEFTS[0] + rump_x, tops[0] + rump_y),
                 SKY_SLEIGH_SILHOUETTE)
        for index in range(len(SKY_REINDEER_LEFTS) - 1):
            sky_line(image, (SKY_REINDEER_LEFTS[index] + chest_x, tops[index] + chest_y),
                     (SKY_REINDEER_LEFTS[index + 1] + rump_x, tops[index + 1] + rump_y),
                     SKY_SLEIGH_SILHOUETTE)
        nose_x, nose_y = SKY_REINDEER_NOSE
        nose = (SKY_REINDEER_LEFTS[-1] + nose_x, tops[-1] + nose_y)
        for dx, dy in ((1, 0), (0, -1), (0, 1)):
            image.putpixel((nose[0] + dx, nose[1] + dy), SKY_SLEIGH_NOSE_GLOW)
        image.putpixel(nose, SKY_SLEIGH_NOSE)
    return image


# --- Halloween pumpkins -------------------------------------------------------------------------

# Vanilla's carved_pumpkin.png / jack_o_lantern.png palette: hole border (top and left edges, in
# shadow), hole interior, the lit interior's brightest core, and the cut flesh just under a hole.
PUMPKIN_CARVED_EDGE = (0x2D, 0x00, 0x03, 255)
PUMPKIN_CARVED_INSIDE = (0x44, 0x13, 0x00, 255)
PUMPKIN_LIT_EDGE = (0xFF, 0xC2, 0x64, 255)
PUMPKIN_LIT_INSIDE = (0xFF, 0xE1, 0x56, 255)
PUMPKIN_LIT_CORE = (0xFE, 0xFF, 0xA1, 255)
PUMPKIN_CUT_FLESH = (0xE3, 0xA6, 0x4B, 255)
PUMPKIN_VANILLA_FACE = {PUMPKIN_CARVED_EDGE, PUMPKIN_CARVED_INSIDE, PUMPKIN_CUT_FLESH}
PUMPKIN_FACE_ROWS = range(2, 14)
VANILLA_CARVED_PUMPKIN = "assets/minecraft/textures/block/carved_pumpkin.png"

# 16 columns each; '#' is carved out. Rows start at PUMPKIN_FACE_ROWS[0]. Must match
# PumpkinFaces.OWN_FACES (face n is carved_pumpkin_<n> / jack_o_lantern_<n>).
PUMPKIN_FACES = [
    [  # surprised
        "................",
        "..###......###..",
        ".#####....#####.",
        ".#####....#####.",
        "..###......###..",
        "................",
        "................",
        "......####......",
        ".....######.....",
        ".....######.....",
        "......####......",
        "................",
    ],
    [  # angry
        "................",
        ".##..........##.",
        ".####......####.",
        "..####....####..",
        "...###....###...",
        "................",
        "................",
        ".##############.",
        ".##.###..###.##.",
        "..#..#....#..#..",
        "................",
        "................",
    ],
    [  # toothy grin
        "................",
        "....#......#....",
        "...###....###...",
        "..#####..#####..",
        "................",
        ".......##.......",
        "......####......",
        ".#............#.",
        ".##..........##.",
        ".##############.",
        "..###.####.###..",
        "....##....##....",
    ],
    [  # wink
        "................",
        "..###...........",
        ".#####..........",
        ".#####..#....#..",
        "..###....####...",
        "................",
        "................",
        ".##..........##.",
        "..##........##..",
        "...##########...",
        ".....######.....",
        "................",
    ],
    [  # scream: tall eyes, long open mouth
        "...##......##...",
        "..####....####..",
        "..####....####..",
        "..####....####..",
        "...##......##...",
        "................",
        ".......##.......",
        "......####......",
        "......####......",
        "......####......",
        "......####......",
        ".......##.......",
    ],
]


def pumpkin_blank_front(vanilla):
    """Vanilla's carved front with the face filled by each column's usual ridge colour."""
    blank = vanilla.copy()
    for x in range(16):
        counts = {}
        for y in PUMPKIN_FACE_ROWS:
            pixel = vanilla.getpixel((x, y))
            if pixel not in PUMPKIN_VANILLA_FACE:
                counts[pixel] = counts.get(pixel, 0) + 1
        ridge = max(sorted(counts), key=counts.get)
        for y in PUMPKIN_FACE_ROWS:
            if vanilla.getpixel((x, y)) in PUMPKIN_VANILLA_FACE:
                blank.putpixel((x, y), ridge)
    return blank


def pumpkin_face(blank, rows, lit):
    image = blank.copy()
    top = PUMPKIN_FACE_ROWS[0]

    def carved(x, y):
        return 0 <= y < len(rows) and 0 <= x < 16 and rows[y][x] == "#"

    for y, row in enumerate(rows):
        for x, cell in enumerate(row):
            if cell != "#":
                if carved(x, y - 1):
                    image.putpixel((x, top + y), PUMPKIN_CUT_FLESH)
                continue
            edge = not carved(x, y - 1) or not carved(x - 1, y)
            if not lit:
                colour = PUMPKIN_CARVED_EDGE if edge else PUMPKIN_CARVED_INSIDE
            elif edge and carved(x, y + 1):
                # The pale rim only on holes at least two pixels tall: a one-pixel stroke drawn
                # all in rim colour fades into the flesh around it.
                colour = PUMPKIN_LIT_EDGE
            else:
                deep = carved(x, y - 2) and carved(x - 2, y) and carved(x - 1, y - 1)
                colour = PUMPKIN_LIT_CORE if deep else PUMPKIN_LIT_INSIDE
            image.putpixel((x, top + y), colour)
    return image


# --- Halloween cobwebs on fences ----------------------------------------------------------------

# Silk greys close to vanilla's cobweb, two shades so the threads read against light and dark wood.
COBWEB_SILK = (0xEE, 0xEE, 0xEE, 255)
COBWEB_SHADE = (0xC6, 0xC6, 0xC6, 255)

# The leaf web (spooky trees) hangs in one corner of a leaf face, smaller and without the fence
# web's straight anchor threads, which on a leaf read as a window frame.
LEAF_COBWEB_SPOKES = 4
LEAF_COBWEB_RINGS = (4.0, 8.0)
LEAF_COBWEB_REACH = 9.5


def corner_cobweb(mirror, spokes, rings, reach, top, anchored):
    """Radial threads fanning out from the top left corner (top right if mirrored) and silk rings
    crossing them, from row top; anchored adds threads along the top row and the left column."""
    import math

    image = new(16, 16)
    for y in range(top, 16):
        for x in range(16):
            dx, dy = x + 0.5, y - top + 0.5
            radius = math.hypot(dx, dy)
            if radius > reach:
                continue
            angle = math.atan2(dy, dx) / (math.pi / 2) * (spokes - 1)
            spoke = abs(angle - round(angle)) * radius * (math.pi / 2) / (spokes - 1) < 0.5
            ring = any(abs(radius - ring) < 0.5 for ring in rings)
            border = anchored and (y == top or x == 0)
            if spoke or border:
                colour = COBWEB_SILK
            elif ring:
                colour = COBWEB_SHADE
            else:
                continue
            image.putpixel((15 - x if mirror else x, y), colour)
    return image


# The fence web hangs in front of the rails, so all of it shows but the post ends (u 0-1 and
# 14-15, hidden by the 6-10/16 posts). Old silk left on a fence, not a spider's round web (user,
# 2026-12-22): webs fan out of the corners between a post and a rail, threads sag from post to
# post and loose ends hang from the rails. The rails are rows 1-3 and 7-9.
# "s" silk, "d" silk in shade; two layouts.
FENCE_WEBS = (
    (
        "................",
        "..sss.dss.d.....",
        "..ss..d...d..d..",
        "..s.sd...d.dd...",
        "....ds..d..d....",
        "..dd..s.d..d....",
        "..s....sd.......",
        "..s..ddds.......",
        "....d....s......",
        "..dd............",
        "...d.....dd..s..",
        "....d..dd.d.ss..",
        ".....dd....s....",
        ".....d....s.dd..",
        ".....d..........",
        "................",
    ),
    (
        "................",
        ".......d.sdsss..",
        "..d....d..d.ss..",
        "...d..d.d..s.s..",
        "....dd..d.s.dd..",
        "....d....s...s..",
        "....d...s.dd.s..",
        "....d.......dd..",
        "................",
        ".............d..",
        "..ss..d.....d...",
        "..ss..dd...d....",
        "..s.sd..ddd.....",
        "....ds...d......",
        "..dd..s..d......",
        ".........d......",
    ),
)


def fence_cobweb(layout):
    """Rows 1-15, the rows the fence quad shows."""
    image = new(16, 16)
    paint_table(image, (0, 0, 16, 16), FENCE_WEBS[layout], {"s": COBWEB_SILK, "d": COBWEB_SHADE, ".": CLEAR})
    return image


def leaf_cobweb(mirror):
    return corner_cobweb(
        mirror, LEAF_COBWEB_SPOKES, LEAF_COBWEB_RINGS, LEAF_COBWEB_REACH, 0, False)


# --- Halloween costumes for villagers ------------------------------------------------------------
# Drawn in place of the profession clothes at Halloween (VillagerProfessionLayerMixin swaps that
# texture), on VillagerModel UVs: hat shell (32,0; 8x10x8), hat rim (30,47; 16x16x1, lies flat
# round the head), jacket (0,38; 8x20x6), sleeves (44,22; 4x8x4), crossed forearms (40,38; 8x4x4).
# Pixels left clear show the villager underneath. The level badge is its own draw and stays.
COSTUME_PARTS = {
    "jacket": box_faces(0, 38, 8, 20, 6),
    "sleeves": box_faces(44, 22, 4, 8, 4),
    "forearms": box_faces(40, 38, 8, 4, 4),
}

# Costumes (HalloweenCostumes): each one is the clothes texture (costume/<name>.png, on vanilla's
# VillagerModel UVs, drawn in place of the profession clothes) plus pieces with volume
# (costume/<name>_extras.png) on the head or the body (CostumeLayer). The piece table below is
# the only source of the pieces' geometry: main() writes it to CostumeShapes.java, so the boxes
# and the UVs painted here can never drift apart. Positions are in pixels, villager head space
# for "head" pieces (head -4..4 x, -10..0 y, -4..4 z, the face at z -4) and model root space for
# "body" pieces (jacket -4.5..4.5 x, -0.5..20.5 y, -3.5..3.5 z, inflated 0.5). Vanilla's villager
# hat shell is hidden while a costume is worn (VillagerModelMixin). The "mask" is a shell over the
# whole head, inflated 0.6 (over the 0.51 of the hidden hat, never coplanar with the head); the
# "snout" covers vanilla's nose (inflated 0.3) for costumes that recolour it. Touching boxes
# overlap by 0.1 instead of sharing a plane.

SHEET = (238, 240, 247, 255)
HOLE = (20, 18, 22, 255)
CAPE = (30, 26, 36, 255)
CAPE_LINING = (150, 22, 34, 255)
SHIRT = (232, 228, 218, 255)
WIZARD_ROBE = (44, 56, 138, 255)
WIZARD_ROBE_FRONT = (32, 40, 104, 255)  # placeholder for the opening; wizard_skin picks the tones
WIZARD_ROBE_STEPS = 3  # robe tones: base +-3 ramp steps, seven in all (vanilla cloth uses 5-7)
WIZARD_HAT_STROKE = 2  # fabric strokes on the hat: one step is invisible on so dark a blue
WIZARD_BEARD_RAMP = ((178, 180, 194, 255), (212, 214, 224, 255), (238, 238, 242, 255))
VANILLA_WITCH = "assets/minecraft/textures/entity/witch/witch.png"
WITCH_HAT_V = 64  # the witch hat's boxes sit 64 rows lower in witch.png than in the extras sheet
WIZARD_STAR = (250, 218, 90, 255)
WIZARD_BEARD = (226, 226, 232, 255)
WIZARD_BEARD_STRAND = (196, 198, 208, 255)
BONE = (228, 224, 208, 255)
SUIT = (28, 28, 32, 255)
PUMPKIN_SKIN = (226, 124, 26, 255)  # placeholder: the pumpkin head wears vanilla's pumpkin pixels
VINE = (74, 112, 42, 255)
WITCH_ROBE = (54, 42, 70, 255)
WITCH_BELT = (96, 134, 58, 255)
WITCH_HAT = (26, 22, 32, 255)
WITCH_BAND = (124, 62, 156, 255)

CS_BLACK = (24, 22, 24, 255)
CS_GOLD = (232, 184, 60, 255)

CS_WIZARD_HAT = (40, 50, 128, 255)

CS_PIRATE_HAT = (30, 26, 28, 255)
CS_PIRATE_COAT = (152, 30, 36, 255)
CS_PIRATE_COAT_DARK = (118, 20, 26, 255)
CS_PIRATE_BELT = (54, 36, 24, 255)
CS_SKULL = (240, 236, 224, 255)
CS_STRAP = (58, 34, 24, 255)
CS_STRAP_BUCKLE = (196, 158, 72, 255)
CS_PIRATE_BEARD = (44, 30, 24, 255)

CS_CARVED = (52, 22, 6, 255)
CS_CARVED_GLOW = (255, 170, 40, 255)
CS_DENIM = (60, 88, 150, 255)
CS_PLAID = (170, 54, 40, 255)
CS_PLAID_LINE = (138, 42, 32, 255)  # one flannel thread colour; darker where two cross
CS_PLAID_DARK = (112, 32, 26, 255)
CS_STRAW = (228, 198, 92, 255)
CS_PATCH = (156, 124, 72, 255)

CS_FUR = (112, 104, 98, 255)
CS_FUR_DARK = (80, 74, 70, 255)
CS_FUR_LIGHT = (150, 142, 134, 255)
CS_WOLF_EYE = (250, 206, 40, 255)
CS_CLAW = (238, 234, 222, 255)
CS_RAGS = (122, 86, 54, 255)

VANILLA_VILLAGER = "assets/minecraft/textures/entity/villager/villager.png"
VAMPIRE_PALE = (238, 228, 232)  # what the villager's skin is mixed towards
VAMPIRE_PALING = 0.55
VAMPIRE_DARK_PALING = 0.15  # brows and eye shadows keep most of their darkness
VAMPIRE_UNDER_EYE = (176, 150, 168, 255)
VAMPIRE_IRISES = ((2, 6), (5, 6))
VAMPIRE_UNDER_EYES = ((1, 7), (2, 7), (5, 7), (6, 7))
CS_RED_EYE = (204, 22, 32, 255)
CS_VEST = (122, 16, 26, 255)

CS_BONE_SHADE = (194, 188, 168, 255)

VANILLA_CREEPER = "assets/minecraft/textures/entity/creeper/creeper.png"
CS_CREEPER = (94, 196, 72, 255)  # placeholder: the creeper costume wears vanilla's creeper pixels
CREEPER_HEAD = box_faces(0, 0, 8, 8, 8)  # CreeperModel boxes on creeper.png (64x32)
CREEPER_BODY = box_faces(16, 16, 8, 12, 4)
# mask row -> creeper head row: the creeper's eyes land on the villager's eye row (6), where the
# mask is cut open (EYES), so the villager looks out through it like a mask; the plain rows above
# are stretched and the mouth's last row (its legs' tips) is dropped at the chin
CREEPER_MASK_ROWS = (0, 0, 0, 1, 1, 2, 3, 4, 5, 6)
VANILLA_PUMPKIN_SIDE = "assets/minecraft/textures/block/pumpkin_side.png"
VANILLA_PUMPKIN_TOP = "assets/minecraft/textures/block/pumpkin_top.png"

CS_ZOMBIE = (96, 142, 74, 255)
CS_ZOMBIE_DARK = (68, 106, 52, 255)
CS_ZOMBIE_SHIRT = (42, 150, 156, 255)
CS_ZOMBIE_PANTS = (72, 62, 150, 255)

CS_BANDAGE = (224, 214, 184, 255)
CS_BANDAGE_SHADE = (192, 180, 148, 255)
CS_BANDAGE_DARK = (150, 138, 108, 255)

CS_WITCH_SKIN = (122, 172, 82, 255)
CS_WITCH_SKIN_DARK = (92, 138, 60, 255)
CS_WART = (70, 100, 44, 255)
CS_WITCH_HAIR = (62, 60, 68, 255)

CS_BAT = (58, 44, 40, 255)
CS_BAT_DARK = (38, 28, 26, 255)
CS_BAT_WING = (78, 58, 52, 255)
CS_BAT_WING_LIGHT = (98, 74, 64, 255)
CS_BAT_BONE = (40, 29, 28, 255)  # not CS_BAT_DARK: that one is shaded cloth elsewhere
CS_BAT_BELLY = (112, 88, 72, 255)
CS_EAR_INNER = (156, 98, 100, 255)

CS_FRANK = (118, 160, 96, 255)
CS_FRANK_DARK = (88, 124, 70, 255)
CS_BOLT = (152, 154, 160, 255)
CS_BOLT_DARK = (102, 104, 110, 255)
CS_FRANK_COAT = (56, 52, 50, 255)

CS_CAT = (30, 28, 34, 255)
CS_CAT_SHADE = (46, 44, 52, 255)
CS_PINK = (232, 150, 170, 255)
CS_WHISKER = (232, 232, 232, 255)
CS_CAT_BELLY = (230, 230, 226, 255)


def piece(anchor, name, uv, pos, size, inflate=0.0, pivot=(0.0, 0.0, 0.0), rot=(0.0, 0.0, 0.0)):
    """One box of a costume: anchor "head" or "body", texture offset uv, box corner pos and size
    (whole pixels, as vanilla box UVs need), relative to pivot, which is rotated by rot (radians)."""
    return {
        "anchor": anchor,
        "name": name,
        "uv": uv,
        "pos": pos,
        "size": size,
        "inflate": inflate,
        "pivot": pivot,
        "rot": rot,
    }


def mask(uv=(0, 0)):
    return piece("head", "mask", uv, (-4.0, -10.0, -4.0), (8, 10, 8), 0.6)


def snout(uv=(32, 0)):
    return piece("head", "snout", uv, (-1.0, -3.0, -6.0), (2, 4, 2), 0.3)


def pointed_hat(brim, brim_uv, tiers_uv):
    """A brim of width brim and a cone of four tiers bending back, the witch's and the wizard's."""
    (u1, v1), (u2, v2), (u3, v3), (u4, v4) = tiers_uv
    return [
        piece("head", "brim", brim_uv, (-brim / 2, -11.1, -brim / 2), (brim, 1, brim)),
        piece("head", "tier1", (u1, v1), (-4.0, -14.0, -4.0), (8, 3, 8)),
        piece("head", "tier2", (u2, v2), (-3.0, -16.9, -2.5), (6, 3, 6)),
        piece("head", "tier3", (u3, v3), (-2.0, -19.8, -1.0), (4, 3, 4)),
        piece("head", "tier4", (u4, v4), (-1.0, -22.7, 0.6), (2, 3, 2)),
    ]


def rotation_zyx(rx, ry, rz):
    """ModelPart's rotation (rotationZYX: Rz * Ry * Rx) as a 3x3 matrix."""
    cx, sx, cy, sy, cz, sz = (f(a) for a in (rx, ry, rz) for f in (math.cos, math.sin))
    return [
        [cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx],
        [sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx],
        [-sy, cy * sx, cy * cx],
    ]


def matmul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def matvec(a, v):
    return [sum(a[i][k] * v[k] for k in range(3)) for i in range(3)]


def euler_zyx(m):
    """The (rx, ry, rz) whose rotation_zyx is m."""
    return (math.atan2(m[2][1], m[2][2]), math.asin(-m[2][0]), math.atan2(m[1][0], m[0][0]))


# Vanilla's witch hat (WitchModel#createBodyLayer): each tier is a child of the one below, offset
# and turned a little more back and to the side, so the tip bends. Entries: name, uv, size,
# inflate, offset from the parent's pivot, rotation.
WITCH_HAT_TIERS = [
    ("brim", (0, 0), (10, 2, 10), 0.0, (-5.0, -10.03125, -5.0), (0.0, 0.0, 0.0)),
    ("tier1", (0, 12), (7, 4, 7), 0.0, (1.75, -4.0, 2.0), (-0.05235988, 0.0, 0.02617994)),
    ("tier2", (0, 23), (4, 4, 4), 0.0, (1.75, -4.0, 2.0), (-0.10471976, 0.0, 0.05235988)),
    ("tier3", (0, 31), (1, 2, 1), 0.25, (1.75, -2.0, 2.0), (-math.pi / 15, 0.0, 0.10471976)),
]


def witch_hat():
    """WITCH_HAT_TIERS flattened into head-space pieces (CostumeLayer has no nesting)."""
    pieces = []
    pivot, frame = [0.0, 0.0, 0.0], rotation_zyx(0.0, 0.0, 0.0)
    for name, uv, size, inflate, offset, rot in WITCH_HAT_TIERS:
        pivot = [p + o for p, o in zip(pivot, matvec(frame, offset))]
        frame = matmul(frame, rotation_zyx(*rot))
        pieces.append(
            piece("head", name, uv, (0.0, 0.0, 0.0), size, inflate, tuple(pivot), euler_zyx(frame))
        )
    return pieces


def ears(base_uv, tip_uv, inner_x, tall):
    """Two pointed ears on top of the head: a 2-wide base and a 1-wide tip, set apart by inner_x."""
    pieces = []
    for side, sign in (("left", -1), ("right", 1)):
        base_x = inner_x if sign > 0 else -inner_x - 2
        tip_x = base_x + (0.9 if sign > 0 else 0.1)  # never in the base's side planes
        pieces.append(
            piece("head", f"{side}_ear", base_uv, (base_x, -10.4 - tall, -1.0), (2, tall, 1))
        )
        pieces.append(
            piece("head", f"{side}_ear_tip", tip_uv, (tip_x, -11.3 - tall, -1.1), (1, 1, 1))
        )
    return pieces


def cape(uv):
    return piece("body", "cape", uv, (-5.5, -0.4, 3.6), (11, 21, 1))


# --- Clothes painters: (part, face, x, y, w, h) on COSTUME_PARTS -> colour or None (clear) ----


def cs_hash(*values):
    """A deterministic 0..255 hash of integers: the costumes' grain, with no shared RNG state."""
    value = 2166136261
    for item in values:
        value = ((value ^ (item & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    value ^= value >> 13
    value = (value * 0x5BD1E995) & 0xFFFFFFFF
    value ^= value >> 15
    return value & 0xFF


def wander(t, seed):
    """An offset that drifts by at most one pixel every two steps of t, so folds bend."""
    offset = 0
    for step in range(t // 2):
        roll = cs_hash(seed, step) % 4
        offset += -1 if roll == 0 else 1 if roll == 1 else 0
    return offset


def speckle(x, y, seed, one_in):
    return cs_hash(seed, x, y) % one_in == 0


def torn(x, y, h, seed, deepest=2):
    """An irregular torn hem: each column loses 0..deepest rows at the bottom."""
    return y >= h - cs_hash(seed, x) % (deepest + 1)


def ragged(part, face, x, y, h, seed=0):
    return part == "jacket" and face in SIDES and torn(x + 8 * SIDES.index(face), y, h, seed)


def wizard(part, face, x, y, w, h):
    """A plain robe with gold trim: hem, cuffs and the front's opening. No scattered stars (the
    user, 2026-12-17: loose pixels read as noise, not as a pattern)."""
    if part == "forearms" and face in ("west", "east"):
        return WIZARD_STAR  # gold cuffs
    if part in ("jacket", "sleeves") and face in SIDES and y == h - 1:
        return WIZARD_STAR  # gold hem
    if part == "jacket" and face == "north" and x in (3, 4):
        return WIZARD_STAR if y in (1, 4) else WIZARD_ROBE_FRONT  # the robe's opening, two gold clasps
    return WIZARD_ROBE


def pirate(part, face, x, y, w, h):
    if part == "jacket":
        if face in SIDES and y in (10, 11):
            return CS_GOLD if face == "north" and x in (3, 4) else CS_PIRATE_BELT
        if face == "north" and y < 10 and x in (3, 4):
            return CS_SKULL  # the shirt between the coat's lapels
        if face == "north" and y < 10 and x in (2, 5):
            return CS_GOLD if y % 3 == 1 else CS_PIRATE_COAT_DARK  # buttons
    if part == "forearms" and face in ("west", "east"):
        return CS_SKULL  # lace cuffs
    return CS_PIRATE_COAT


def ghost(part, face, x, y, w, h):
    if ragged(part, face, x, y, h, 3):
        return None
    return SHEET


def scarecrow(part, face, x, y, w, h):
    lines = (x % 4 == 0) + (y % 4 == 0)
    plaid = (CS_PLAID, CS_PLAID_LINE, CS_PLAID_DARK)[lines]
    if part in ("sleeves", "forearms"):
        if part == "sleeves" and face in SIDES and y == h - 1:
            return CS_STRAW  # straw out of the cuffs
        if part == "forearms" and face in ("west", "east"):
            return CS_STRAW
        return plaid
    if part == "jacket":
        if face in SIDES and y >= 6:
            if face == "north" and 12 <= y <= 14 and 1 <= x <= 3:
                return CS_PATCH
            if face in SIDES and torn(x, y, h, 5) and y >= h - 2:
                return CS_STRAW
            return CS_DENIM
        if face == "north" and x in (1, 6):
            return CS_DENIM  # bib straps
        return plaid
    return None


def fur_of(x, y, seed):
    """Shaggy fur: dark and light tufts scattered, never in rows."""
    roll = cs_hash(seed, x, y) % 6
    return CS_FUR_DARK if roll == 0 else CS_FUR_LIGHT if roll == 1 else CS_FUR


def werewolf(part, face, x, y, w, h):
    fur = fur_of(x, y, 6)
    if part == "forearms":
        if face == "north" and y == h - 1 and x in (2, 3, 4, 5):
            return CS_CLAW
        return fur
    if part == "sleeves":
        return fur if y >= 5 else CS_RAGS  # torn short sleeves
    if part == "jacket":
        if face == "north" and y < 9 and abs(x - 3.5) < (9 - y) / 2:
            return CS_FUR if speckle(x, y, 7, 3) else CS_FUR_LIGHT  # chest fur, torn shirt
        if ragged(part, face, x, y, h, 8):
            return None  # ripped hem
        return CS_RAGS
    return None


def vampire(part, face, x, y, w, h):
    if part == "jacket" and face == "north":
        if y < 10 and x in (3, 4):
            return CS_GOLD if y == 4 else SHIRT
        if y < 10 and x in (2, 5):
            return CS_VEST
    if part == "jacket" and face == "top":
        return CAPE_LINING
    return CAPE


def skeleton(part, face, x, y, w, h):
    if part == "jacket":
        if face == "north":
            spine = x in (3, 4) and y < 12
            ribs = y in (1, 3, 5, 7) and 1 <= x <= 6 and x not in (3, 4)
            pelvis = 11 <= y <= 13 and 1 <= x <= 6
            if spine or ribs or pelvis:
                return CS_BONE_SHADE if y in (7, 13) else BONE
        if face == "south" and x in (3, 4) and y < 12:
            return BONE
        return SUIT
    if part == "forearms" and face == "north":
        return BONE if x in (1, 3, 4, 6) else SUIT  # bony fingers over the crossed arms
    return SUIT


def creeper(part, face, x, y, w, h):
    return CS_CREEPER  # every texel: creeper_skin paints vanilla's pixels over it


def zombie(part, face, x, y, w, h):
    if part == "forearms":
        return CS_ZOMBIE_DARK if speckle(x, y, 12, 5) else CS_ZOMBIE
    if part == "sleeves":
        if torn(x + 4 * SIDES.index(face) if face in SIDES else x, y, h, 13, 3):
            return CS_ZOMBIE  # torn sleeve ends show the skin
        return CS_ZOMBIE_SHIRT
    if part == "jacket":
        if ragged(part, face, x, y, h, 15):
            return None
        if face == "north" and (x, y) in ((1, 4), (2, 4), (2, 5), (5, 14), (6, 15)):
            return CS_ZOMBIE  # rips
        if y >= 12 or face == "bottom":
            return CS_ZOMBIE_PANTS
        return CS_ZOMBIE_SHIRT
    return None


def bandage(x, y):
    """Wraps: bands that wind up and down across the cloth, with a dark seam between them."""
    band = (y + wander(x, 17)) % 3
    return CS_BANDAGE_DARK if band == 2 else CS_BANDAGE_SHADE if band == 1 else CS_BANDAGE


def mummy(part, face, x, y, w, h):
    if ragged(part, face, x, y, h, 18):
        return None
    return bandage(x, y)


def witch(part, face, x, y, w, h):
    if part == "jacket":
        if face in SIDES and y == 8:
            return CS_GOLD if face == "north" and x in (3, 4) else WITCH_BELT
        if ragged(part, face, x, y, h, 19):
            return None
    if part == "forearms" and face in ("west", "east"):
        return CS_WITCH_SKIN
    return WITCH_ROBE


def bat(part, face, x, y, w, h):
    if part == "jacket" and face == "north" and 2 <= x <= 5 and y < 14:
        return CS_BAT_BELLY
    return CS_BAT


def frankenstein(part, face, x, y, w, h):
    if part == "forearms":
        return CS_FRANK
    if part == "sleeves" and y >= h - 3:
        return CS_FRANK  # sleeves too short
    if part == "jacket":
        if face == "north" and (x, y) in ((5, 3), (6, 3), (5, 4), (6, 4)):
            return CS_PATCH
        if face == "north" and x == 4 and y % 2 == 0 and y < 14:
            return CS_BLACK  # stitched seam
        if face in SIDES and y == h - 1:
            return None  # too short
    return CS_FRANK_COAT


def black_cat(part, face, x, y, w, h):
    if part == "jacket" and face == "north" and 2 <= x <= 5 and y < 12:
        return CS_CAT_BELLY
    return CS_CAT_SHADE if speckle(x, y, 23, 4) else CS_CAT


# --- Piece painters: (piece, face, x, y, w, h) on the extras sheet -> colour or None -----------
# On a mask's north face, (x, y) is the face pixel (x, y) of vanilla's villager.png head front:
# brow row 5, eye row 6 (whites at x 1 and 6, irises at 2 and 5), nose at x 3-4 from row 7.

EYES = ((1, 6), (2, 6), (5, 6), (6, 6))


def face_hood(face, x, y, w, h, colour, front_rows=3):
    """A hood: the whole top, sides and back, and a frame round the face."""
    if face in ("top", "west", "east", "south"):
        return colour
    if face == "north" and (y < front_rows or x in (0, 7)):
        return colour
    return None


WIZARD_STAR_MOTIF = ((1, 0), (0, 1), (1, 1), (2, 1), (1, 2))  # one plus-shaped star on the hat's front


def wizard_pieces(name, face, x, y, w, h):
    if name == "beard":
        return wizard_beard(face, x, y, w, h)
    if name == "tier1" and face in SIDES and y == h - 1:
        return CS_GOLD  # a band round the hat, where vanilla's witch has hers
    if name == "tier1" and face == "north" and (x - 2, y) in WIZARD_STAR_MOTIF:
        return WIZARD_STAR
    return CS_WIZARD_HAT


BEARD_ROWS = [  # the beard's front, top row beside the nose; "." clear
    "##....##",
    "###..###",
    "########",
    "########",
    ".######.",
    "..####..",
    "...##...",
]


def wizard_skin(witch_png, folds):
    """The wizard's cloth on fixed hue-shifted ramps (pixel-art skill: texture without noise).
    Robe and arms take vanilla's plains villager cloth texel by texel (its folds and short fabric
    strokes, the look the user praised), each brightness ratio rounded to a whole ramp step, never
    jittered. Hat tiers take the big shapes of vanilla's witch hat (WITCH_HAT_TIERS uvs, 64 rows
    down in witch.png) plus the plains cloth's fabric strokes (up to WIZARD_HAT_STROKE steps). Gold stays
    flat; the beard has its own three tones."""
    hat_uvs = {name: (uv, size) for name, uv, size, *_ in WITCH_HAT_TIERS}
    jacket = COSTUME_PARTS["jacket"]

    def fold_step(fold, limit):
        return max(-limit, min(limit, round((fold - 1) / FOLD_STEP)))

    def skin(part, face, x, y, w, h, colour):
        if colour in (WIZARD_STAR, CS_GOLD):
            return colour  # trim, clasps, band and star: flat, sewn-on gold
        if part in COSTUME_PARTS and colour in (WIZARD_ROBE, WIZARD_ROBE_FRONT):
            x0, y0, _, _ = COSTUME_PARTS[part][face]
            step = fold_step(folds[(x0 + x, y0 + y)], WIZARD_ROBE_STEPS)
            if colour == WIZARD_ROBE_FRONT:
                step = max(-WIZARD_ROBE_STEPS, step - 1)  # the opening sits a step deeper
            return ramp(WIZARD_ROBE, step)
        if part in hat_uvs and colour == CS_WIZARD_HAT:
            uv, size = hat_uvs[part]
            x0, y0, _, _ = box_faces(*uv, *size)[face]
            lum = luminance(witch_png.getpixel((x0 + x, y0 + y + WITCH_HAT_V))[:3])
            shape = -2 if lum < 14 else -1 if lum < 24 else 0 if lum < 45 else 1
            jx, jy, jw, jh = jacket[FOLD_FACES[face]]
            stroke = fold_step(folds[(jx + (x + x0) % jw, jy + (y + y0) % jh)], WIZARD_HAT_STROKE)
            return ramp(CS_WIZARD_HAT, max(-3, min(2, shape + stroke)))
        if part == "beard" and colour in (WIZARD_BEARD, WIZARD_BEARD_STRAND):
            return WIZARD_BEARD_RAMP[0 if colour == WIZARD_BEARD_STRAND else 2 if y < 2 else 1]
        return None

    return skin


def wizard_beard(face, x, y, w, h):
    """A long white beard; the nose hangs over the middle of its top rows."""
    if face in ("north", "south"):
        if BEARD_ROWS[y][x] != "#":
            return None
        tip = y == len(BEARD_ROWS) - 1 or BEARD_ROWS[y + 1][x] != "#"
        strand = x in (2, 5) and y >= 2
        return WIZARD_BEARD_STRAND if tip or strand else WIZARD_BEARD
    if face in ("west", "east"):
        return WIZARD_BEARD if y < 4 else None
    return WIZARD_BEARD if face == "top" else None


def weaponsmith_patch(extras, weaponsmith):
    """Vanilla's own eye patch: the weaponsmith's, strap and all, on the same 8x10x8 head box as the
    mask (user, 2026-12-22: it looks better than one drawn for the costume)."""
    extras.alpha_composite(weaponsmith.crop((0, 0, 32, 18)))


def pirate_pieces(name, face, x, y, w, h):
    if name == "earring":
        return CS_GOLD
    if name == "mask":
        if face == "north" and (y == 9 or (y == 8 and x in (0, 1, 6, 7))):
            return CS_PIRATE_BEARD  # a short black beard round the nose
        if face in ("west", "east") and y >= 7:
            from_front = x if face == "east" else w - 1 - x
            if from_front <= 3:
                return CS_PIRATE_BEARD  # the beard round the jaw
        if face == "bottom" and y <= 2:
            return CS_PIRATE_BEARD  # under the chin
        return None
    if name == "crown" and face == "north" and 0 <= y <= 2 and 3 <= x <= 4:
        return CS_SKULL
    if name == "crown" and face == "north" and y == 1 and x in (2, 5):
        return CS_SKULL
    if name != "crown" and face in SIDES and y == 0:
        return CS_GOLD  # gold-edged brim
    return CS_PIRATE_HAT


GHOST_FACE = [
    "........",
    "........",
    "........",
    "........",
    ".##..##.",
    ".##..##.",
    ".##..##.",
    "........",
    "...##...",
    "...##...",
]


def ghost_pieces(name, face, x, y, w, h):
    if name == "mask":
        if face == "north" and GHOST_FACE[y][x] == "#":
            return HOLE  # tall hollow eyes and an "O" mouth
        return SHEET
    if face == "bottom":
        return None  # open underneath: a closed bottom showed as a flat tray below the ragged hem
    if face in SIDES and torn(x + 17 * SIDES.index(face), y, h, 26, 3):
        return None  # ragged hem
    return SHEET


PUMPKIN_HEAD_FACE = [
    "..........",
    "..........",
    "..........",
    ".##....##.",
    ".###..###.",
    "..........",
    "....##....",
    "..........",
    ".########.",
    "..#.##.#..",
    "..........",
]


def pumpkin_pieces(name, face, x, y, w, h):
    if name == "stem":
        return VINE
    if name == "leaf":
        return VINE if (x + y) % 2 else (96, 140, 52, 255)
    if face == "north" and PUMPKIN_HEAD_FACE[y][x] == "#":
        above = y > 0 and PUMPKIN_HEAD_FACE[y - 1][x] == "#"
        return CS_CARVED if above else CS_CARVED_GLOW
    return PUMPKIN_SKIN


def werewolf_pieces(name, face, x, y, w, h):
    fur = fur_of(x, y, 27)
    if name == "mask":
        if face == "north":
            if (x, y) in ((2, 6), (5, 6)):
                return CS_BLACK
            if (x, y) in ((1, 6), (6, 6)):
                return CS_WOLF_EYE
            if y == 5 and 1 <= x <= 6:
                return CS_FUR_DARK  # heavy brow
            if y >= 8 and x in (0, 1, 6, 7):
                return CS_FUR_LIGHT  # cheek tufts
        return face_hood(face, x, y, w, h, fur, 4)
    if name == "snout":
        if face == "north" and y <= 1:
            return CS_BLACK  # the wet nose
        return CS_FUR_LIGHT if face == "bottom" else fur
    if name.endswith("ear") and face == "north":
        return CS_EAR_INNER
    if name == "tail" and face in SIDES and y >= h - 2:
        return CS_FUR_LIGHT
    return fur


def vampire_pieces(name, face, x, y, w, h):
    if name == "mask":
        if face == "north":
            if y < 2 and not (y == 1 and x in (3, 4)):
                return CAPE  # slicked hair with a widow's peak
            return None  # the villager's face, paled (pale_villager_face)
        return CAPE if face == "top" or face == "south" or (face != "bottom" and y < 4) else None
    if name == "snout":
        return None
    if name.startswith("collar") or name == "cape":
        inside = face == "north"
        if name == "cape" and inside:
            return CAPE_LINING
        if name == "collar" and inside:
            return CAPE_LINING
        return CAPE
    return CAPE


def pale_villager_face(extras, villager, mask_uv=(0, 0), snout_uv=(32, 0)):
    """Fills the vampire's mask and snout texels left clear with vanilla's villager head and nose,
    paled, with red irises and shadowed eyes: still the villager, but bloodless. The mask has the
    head's box size, so its texels line up with vanilla's head (0,0) and the snout's with the
    nose (24,0)."""
    regions = [(box_faces(*mask_uv, 8, 10, 8), 0), (box_faces(*snout_uv, 2, 4, 2), 24 - snout_uv[0])]
    for faces, dx in regions:
        for name, (x0, y0, w, h) in faces.items():
            for y in range(y0, y0 + h):
                for x in range(x0, x0 + w):
                    if extras.getpixel((x, y))[3]:
                        continue
                    pixel = villager.getpixel((x + dx, y))
                    dark = luminance(pixel[:3]) < 80
                    paled = mix(pixel[:3], VAMPIRE_PALE, VAMPIRE_DARK_PALING if dark else VAMPIRE_PALING)
                    colour = (*paled, 255)
                    if name == "north" and dx == 0:
                        if (x - x0, y - y0) in VAMPIRE_IRISES:
                            colour = CS_RED_EYE
                        elif (x - x0, y - y0) in VAMPIRE_UNDER_EYES:
                            colour = VAMPIRE_UNDER_EYE
                    extras.putpixel((x, y), colour)


def skeleton_pieces(name, face, x, y, w, h):
    """A skull mask over the face only, held by a strap round the villager's own head."""
    if face == "top":
        return CS_BONE_SHADE if y == h - 1 else None  # the mask's edge, a little round the front
    if face in ("west", "east"):
        front = x == (w - 1 if face == "west" else 0)
        if front:
            return CS_BONE_SHADE
        return CS_STRAP if y == 5 else None
    if face == "south":
        if y == 5:
            return CS_STRAP_BUCKLE if x in (3, 4) else CS_STRAP
        return None
    if face == "bottom":
        return None
    if 5 <= y <= 7 and x in (1, 2, 5, 6):
        return CS_BLACK  # sockets
    if (x, y) in ((3, 8), (4, 8)):
        return CS_BLACK  # nose hole
    if y == 9:
        return CS_BLACK if x % 2 == 0 else BONE  # teeth
    return CS_BONE_SHADE if x in (0, 7) else BONE


def creeper_pieces(name, face, x, y, w, h):
    if face == "north" and (x, y) in EYES:
        return None  # eye holes: the villager's eyes show through
    return CS_CREEPER


def creeper_skin(creeper_png):
    """Vanilla's creeper pixels for the creeper costume, unshaded (Mojang's own noise): the head
    on the mask (rows doubled by CREEPER_MASK_ROWS), the body tiled on jacket, sleeves and
    forearms (not a leg: its dark foot rows would read as black cuffs)."""
    def skin(part, face, x, y, w, h, colour):
        if part == "mask":
            u, v, fw, fh = CREEPER_HEAD[face]
            row = CREEPER_MASK_ROWS[y] if face in SIDES else y
            return creeper_png.getpixel((u + x, v + row))
        u, v, fw, fh = CREEPER_BODY[face]
        return creeper_png.getpixel((u + x % fw, v + y % fh))
    return skin


def pumpkin_skin(side, top):
    """Vanilla's pumpkin pixels for the pumpkin head, scaled down to its 10-texel faces: soft
    ribs on the sides, the top's stem scar on top and bottom."""
    def skin(part, face, x, y, w, h, colour):
        if part != "pumpkin" or colour in CS_FEATURES:
            return None  # stem, leaf and the carved face keep their own colours
        source = top if face in ("top", "bottom") else side
        return source.getpixel((x * 16 // w, y * 16 // h))
    return skin


def zombie_pieces(name, face, x, y, w, h):
    skin = CS_ZOMBIE_DARK if speckle(x, y, 28, 6) else CS_ZOMBIE
    if name == "snout":
        return CS_ZOMBIE_DARK if face == "bottom" else CS_ZOMBIE
    if face == "north":
        if (x, y) in EYES:
            return None  # the villager's own eyes
        if y < 2:
            return CS_ZOMBIE_DARK
        if y == 9 and 2 <= x <= 5:
            return CS_ZOMBIE_DARK  # mouth
        return skin
    if face == "top" or y < 2:
        return CS_ZOMBIE_DARK
    return skin


def mummy_pieces(name, face, x, y, w, h):
    if name == "mask" and face == "north" and y == 6 and 1 <= x <= 6:
        return None  # the eye slit shows the villager's eyes
    if name == "mask" and face == "north" and y == 5 and 1 <= x <= 6:
        return CS_BANDAGE_DARK
    if name == "strip" and face in SIDES and y == h - 1 and x == 0:
        return None
    return bandage(x, y)


def witch_pieces(name, face, x, y, w, h):
    if name == "mask":
        if face == "north":
            if (x, y) in EYES:
                return None  # the villager's own eyes
            if y < 2 or x in (0, 7):
                return CS_WITCH_HAIR
            return CS_WITCH_SKIN_DARK if y == 5 else CS_WITCH_SKIN
        if face == "south" or face == "top":
            return CS_WITCH_HAIR
        return CS_WITCH_HAIR if y < 9 or x % 2 == 0 else None  # stringy hair
    if name == "snout":
        if face == "north" and (x, y) == (1, 2):
            return CS_WART
        return CS_WITCH_SKIN_DARK if face == "bottom" else CS_WITCH_SKIN
    if name == "tier1" and face in SIDES and y == h - 1:
        return CS_GOLD if face == "north" and x in (3, 4) else WITCH_BAND
    return WITCH_HAT


# A bat wing seen from the front, root (the back) at column 0: the arm bone along the top to the
# wrist (column 3), three finger bones fanning out from it (the last one is the leading edge up to
# the tip), the membrane scalloped up between the finger tips. "#" bone, "l" membrane in the light
# (upper), "m" membrane, "." clear. Exact colours (CS_FEATURES): a drawn shape, no fold shading.
BAT_WING = [
    "#####....",
    "#ll#l##..",
    "#ll#lll##",
    "#ll##llll",
    "#mm##mmm.",
    "#m#m#mmm.",
    "#m#m#mm..",
    "#m#mm#m..",
    ".m#.m#...",
    "..#..#...",
]
BAT_WING_SPREAD = (0.0, 0.5, 0.35)  # left wing: tip swept back (y) and raised (z); right mirrored
BAT_WING_TONES = {"#": CS_BAT_BONE, "l": CS_BAT_WING_LIGHT, "m": CS_BAT_WING}


def bat_pieces(name, face, x, y, w, h):
    if name == "mask":
        return face_hood(face, x, y, w, h, CS_BAT)
    if name.endswith("ear") and face == "north":
        return CS_EAR_INNER
    if name.endswith("wing"):
        if face in ("north", "south"):
            from_root = x if (name == "right_wing") == (face == "north") else w - 1 - x
            mark = BAT_WING[y][from_root]
            return None if mark == "." else BAT_WING_TONES[mark]
        if face == "top":
            from_root = x if name == "right_wing" else w - 1 - x
            return CS_BAT_BONE if BAT_WING[0][from_root] == "#" else None
        return None
    return CS_BAT


def frankenstein_pieces(name, face, x, y, w, h):
    if name == "flat_top":
        return CS_BLACK
    if name.endswith("bolt"):
        return CS_BOLT_DARK if face in ("west", "east") else CS_BOLT
    if name == "snout":
        return CS_FRANK_DARK if face == "bottom" else CS_FRANK
    if face == "north":
        if (x, y) in EYES:
            return None
        if y < 2 and not (y == 1 and x % 2 == 1):
            return CS_BLACK  # jagged fringe
        if y == 3 and 2 <= x <= 5:
            return CS_BLACK  # scar
        if y in (2, 4) and x in (2, 4):
            return CS_BLACK  # its stitches
        return CS_FRANK_DARK if y == 5 else CS_FRANK
    if face == "top" or y < 2 or (face == "south" and y < 3):
        return CS_BLACK
    return CS_FRANK


def black_cat_pieces(name, face, x, y, w, h):
    if name == "mask":
        if face == "north":
            # The mask is open round the eyes: they are the villager's own (user, 2026-12-22: no
            # drawn eyes on top of them).
            if y == 8 and x in (0, 1, 6, 7):
                return CS_WHISKER
            if y == 7 and x in (3, 4):
                return CS_PINK  # the cat nose, over the hidden villager nose
            if (x, y) in ((2, 8), (3, 9), (4, 9), (5, 8)):
                return CS_BLACK  # the mouth
            if 7 <= y <= 9 and 2 <= x <= 5:
                return CS_CAT_BELLY  # white muzzle
            if y == h - 1:
                return CS_CAT  # the chin, beside the muzzle: no villager skin under the whiskers
        return face_hood(face, x, y, w, h, CS_CAT_SHADE if speckle(x, y, 30, 5) else CS_CAT)
    if name.endswith("ear") and face == "north":
        return CS_PINK
    if name == "tail" and face in SIDES and y >= h - 2:
        return CS_CAT_SHADE
    return CS_CAT


# costume -> the profession wearing it (HalloweenCostumes): its vanilla outfit is laid over the
# clothes. The nitwit has no trade to show, so its black cat stays whole.
COSTUME_PROFESSIONS = {
    "wizard": "librarian",
    "pirate": "cartographer",
    "ghost": None,  # the sheet hides the cleric's outfit; through its ragged hem it only showed as specks
    "pumpkin": "farmer",
    "werewolf": "shepherd",
    "vampire": "butcher",
    "skeleton": "armorer",
    "creeper": "weaponsmith",
    "zombie": "toolsmith",
    "mummy": "mason",
    "witch": "fisherman",
    "bat": "fletcher",
    "frankenstein": "leatherworker",
    "black_cat": None,
}

# name -> (Java constant, clothes painter, pieces painter, vanilla nose hidden, pieces)
COSTUMES = {
    "wizard": (
        "WIZARD",
        wizard,
        wizard_pieces,
        False,
        witch_hat() + [piece("head", "beard", (32, 12), (-4.0, -2.0, -4.7), (8, 7, 1), 0.05)],
    ),
    "pirate": (
        "PIRATE",
        pirate,
        pirate_pieces,
        False,
        [
            mask(),
            piece("head", "brim", (0, 18), (-6.0, -11.1, -6.0), (12, 1, 12)),
            piece("head", "crown", (0, 31), (-4.0, -14.0, -4.0), (8, 3, 8)),
            piece("head", "back_wall", (32, 31), (-5.5, -13.0, 4.9), (11, 2, 1)),
            piece("head", "left_wall", (0, 42), (-5.9, -13.0, -5.0), (1, 2, 10)),
            piece("head", "right_wall", (0, 42), (4.9, -13.0, -5.0), (1, 2, 10)),
            piece("head", "earring", (32, 36), (4.7, -3.5, -0.5), (1, 2, 1)),
        ],
    ),
    "ghost": (
        "GHOST",
        ghost,
        ghost_pieces,
        True,
        [
            mask(),
            piece("body", "drape", (0, 18), (-8.5, -0.4, -7.0), (17, 21, 11)),
        ],
    ),
    "pumpkin": (
        "PUMPKIN",
        scarecrow,
        pumpkin_pieces,
        True,
        [
            piece("head", "pumpkin", (0, 0), (-5.0, -10.6, -5.0), (10, 11, 10)),
            piece("head", "stem", (40, 0), (-1.0, -12.5, -1.0), (2, 2, 2)),
            piece("head", "leaf", (48, 0), (0.9, -11.5, -0.9), (3, 1, 2)),
        ],
    ),
    "werewolf": (
        "WEREWOLF",
        werewolf,
        werewolf_pieces,
        False,
        [mask(), snout()]
        + ears((40, 0), (48, 0), 1.5, 2)
        + [
            piece(
                "body",
                "tail",
                (0, 18),
                (-1.5, 0.0, -1.5),
                (3, 9, 3),
                pivot=(0.0, 11.0, 4.0),
                rot=(1.0, 0.0, 0.0),
            )
        ],
    ),
    "vampire": (
        "VAMPIRE",
        vampire,
        vampire_pieces,
        False,
        [
            mask(),
            snout(),
            cape((0, 18)),
            piece("body", "collar", (24, 18), (-5.5, -7.0, 4.8), (11, 8, 1)),
            piece("body", "collar_left", (0, 40), (-6.4, -7.0, 1.5), (1, 8, 3)),
            piece("body", "collar_right", (0, 40), (5.4, -7.0, 1.5), (1, 8, 3)),
        ],
    ),
    "skeleton": ("SKELETON", skeleton, skeleton_pieces, True, [mask()]),
    "creeper": ("CREEPER", creeper, creeper_pieces, True, [mask()]),
    "zombie": ("ZOMBIE", zombie, zombie_pieces, False, [mask(), snout()]),
    "mummy": (
        "MUMMY",
        mummy,
        mummy_pieces,
        False,
        [mask(), snout(), piece("body", "strip", (0, 18), (1.0, 11.0, -4.7), (2, 8, 1))],
    ),
    "witch": (
        "WITCH",
        witch,
        witch_pieces,
        False,
        [mask(), snout()] + pointed_hat(14, (0, 18), ((0, 33), (32, 33), (0, 44), (16, 44))),
    ),
    "bat": (
        "BAT",
        bat,
        bat_pieces,
        False,
        [mask()]
        + ears((40, 0), (48, 0), 1.0, 3)
        + [
            piece(
                "body",
                "left_wing",
                (0, 18),
                (-9.0, 0.0, 0.0),
                (9, 10, 1),
                pivot=(-4.4, 0.5, 4.0),
                rot=BAT_WING_SPREAD,
            ),
            piece(
                "body",
                "right_wing",
                (20, 18),
                (0.0, 0.0, 0.0),
                (9, 10, 1),
                pivot=(4.4, 0.5, 4.0),
                rot=(BAT_WING_SPREAD[0], -BAT_WING_SPREAD[1], -BAT_WING_SPREAD[2]),
            ),
        ],
    ),
    "frankenstein": (
        "FRANKENSTEIN",
        frankenstein,
        frankenstein_pieces,
        False,
        [
            mask(),
            snout(),
            piece("head", "flat_top", (0, 18), (-4.5, -12.4, -4.5), (9, 2, 9)),
            piece("head", "left_bolt", (36, 18), (-6.4, -1.6, -0.5), (2, 1, 1)),
            piece("head", "right_bolt", (36, 18), (4.4, -1.6, -0.5), (2, 1, 1)),
        ],
    ),
    "black_cat": (
        "BLACK_CAT",
        black_cat,
        black_cat_pieces,
        True,
        [mask()]
        + ears((40, 0), (48, 0), 1.5, 2)
        + [
            piece(
                "body",
                "tail",
                (0, 18),
                (-1.0, 0.0, -1.0),
                (2, 10, 2),
                pivot=(0.0, 14.0, 3.8),
                rot=(2.0, 0.0, 0.0),
            )
        ],
    ),
}


# Small details keep their exact colour: eyes, holes, carved faces and the like.
CS_FEATURES = {
    HOLE, CS_BLACK, CS_WOLF_EYE, CS_RED_EYE, CS_CARVED, CS_CARVED_GLOW, CS_PINK,
    CS_STRAP, CS_STRAP_BUCKLE, CS_WHISKER, CS_BAT_WING, CS_BAT_WING_LIGHT, CS_BAT_BONE,
}
CS_PALE_LUMINANCE = 190
# Cloth folds are borrowed from Mojang: the brightness of vanilla's plains villager jacket (its
# diagonal, hand-drawn folds) over each face's mean, turned into steps of a colour ramp. Skin,
# fur and bone get soft blotches (2x2 clusters plus a little per-pixel grain) instead.
VANILLA_FOLDS = "assets/minecraft/textures/entity/villager/type/plains.png"
FOLD_LIMITS = (0.72, 1.28)  # vanilla brightness ratios past these are features, not folds
FOLD_STEP = 0.08  # brightness ratio per ramp step
RAMP_LIGHT = 0.085  # value change per ramp step
RAMP_PALE_LIGHT = 0.045  # near-white cloth: full steps read as grey stone
RAMP_SATURATION = 0.06  # shadows a little richer, lights a little paler
RAMP_HUE = 0.006  # and their hue drifts, as hand-made ramps do
RAMP_DARK_LIGHT = 0.03  # least value change per step, so black cloth still shows its folds
RAMP_LOWEST, RAMP_HIGHEST = -3, 2
UNDERSIDE_STEPS = 1.5
HEM_STEPS = 1.0  # the last row of a tall cloth face, in shadow
GRAIN_STEPS = 0.8  # per-pixel jitter, in ramp steps
CLOTH_PIECES = ("cape", "drape", "collar", "brim", "tier", "crown", "wall", "strip", "band")
# piece face -> the plains jacket face whose folds it borrows (tiled): front, back, sides, ends
FOLD_FACES = {
    "north": "north", "south": "south", "west": "west", "east": "east",
    "top": "north", "bottom": "south",
}


def fold_ratios(sheet):
    """Per texel of the clothes faces: vanilla's brightness over its face's mean (1 = flat)."""
    ratios = {}
    for faces in COSTUME_PARTS.values():
        for x0, y0, w, h in faces.values():
            lums = {}
            for y in range(h):
                for x in range(w):
                    pixel = sheet.getpixel((x0 + x, y0 + y))
                    if pixel[3]:
                        lums[(x, y)] = luminance(pixel[:3])
            mean = sum(lums.values()) / len(lums) if lums else 1.0
            for y in range(h):
                for x in range(w):
                    ratio = lums.get((x, y), mean) / mean
                    ratios[(x0 + x, y0 + y)] = max(FOLD_LIMITS[0], min(FOLD_LIMITS[1], ratio))
    return ratios


def ramp(colour, step):
    """colour moved step shades along a hand-made style ramp (value, saturation and hue)."""
    if step == 0:
        return colour
    pale = luminance(colour[:3]) > CS_PALE_LUMINANCE
    h, s, v = colorsys.rgb_to_hsv(*(c / 255 for c in colour[:3]))
    v += step * max(v * (RAMP_PALE_LIGHT if pale else RAMP_LIGHT), RAMP_DARK_LIGHT)
    s *= 1 - step * RAMP_SATURATION
    h = (h - step * RAMP_HUE) % 1.0
    if v > 1:  # never clip: spend the extra light on less saturation
        s, v = s - (v - 1), 1.0
    rgb = colorsys.hsv_to_rgb(h, max(0.0, min(1.0, s)), max(0.0, v))
    return (*(round(c * 255) for c in rgb), colour[3])


def shade_step(fold, face, x, y, last_row, seed):
    """The ramp step of one texel: its fold, a little grain, undersides and hems darker."""
    step = (fold - 1) / FOLD_STEP + (cs_hash(seed, x, y) / 255 - 0.5) * GRAIN_STEPS
    if face == "bottom":
        step -= UNDERSIDE_STEPS
    elif face in SIDES and last_row:
        step -= HEM_STEPS
    return max(RAMP_LOWEST, min(RAMP_HIGHEST, round(step)))


def blotch(x, y, seed):
    """Soft 2x2 blotches for skin, fur and bone, in place of cloth folds: about one step either way."""
    return 1 + (cs_hash(seed, x // 2, y // 2) - 128) / 128 * FOLD_STEP


def costume(painter, seed, folds, outfit=None, skin=None):
    """The clothes; outfit, if given, is vanilla's profession texture, laid over them like the
    Christmas sweaters so the profession still shows (aprons, belts, tools, baskets)."""
    image = new(64, 64)
    for part, faces in COSTUME_PARTS.items():
        for name, (x0, y0, w, h) in faces.items():
            for y in range(h):
                for x in range(w):
                    colour = painter(part, name, x, y, w, h)
                    if not colour:
                        continue
                    own = skin(part, name, x, y, w, h, colour) if skin is not None else None
                    if own is not None:
                        colour = own
                    elif colour not in CS_FEATURES:
                        fold = folds[(x0 + x, y0 + y)]
                        last = h > 4 and y == h - 1
                        colour = ramp(colour, shade_step(fold, name, x0 + x, y0 + y, last, seed))
                    image.putpixel((x0 + x, y0 + y), colour)
            if outfit is not None:
                box = (x0, y0, x0 + w, y0 + h)
                layer = new(64, 64)
                layer.paste(outfit.crop(box), box)
                image.alpha_composite(layer)
    return image


def costume_extras(pieces, painter, seed, folds, skin=None):
    """The extras sheet: every piece's box faces painted by painter. Pieces sharing a uv (left and
    right ears, both bolts) are painted once and must look alike. Cloth pieces borrow the
    jacket's folds (tiled, shifted per piece), the rest gets blotches."""
    jacket = COSTUME_PARTS["jacket"]
    image = new(64, 64)
    painted = set()
    for item in pieces:
        if item["uv"] in painted:
            continue
        painted.add(item["uv"])
        cloth = any(word in item["name"] for word in CLOTH_PIECES)
        shift = cs_hash(seed, *item["uv"])
        w, h, d = (int(n) for n in item["size"])
        for face, (x0, y0, fw, fh) in box_faces(*item["uv"], w, h, d).items():
            jx, jy, jw, jh = jacket[FOLD_FACES[face]]
            for y in range(fh):
                for x in range(fw):
                    assert 0 <= x0 + x < 64 and 0 <= y0 + y < 64, (item["name"], face)
                    colour = painter(item["name"], face, x, y, fw, fh)
                    if not colour:
                        continue
                    own = skin(item["name"], face, x, y, fw, fh, colour) if skin is not None else None
                    if own is not None:
                        colour = own
                    elif colour not in CS_FEATURES:
                        if cloth:
                            fold = folds[(jx + (x + shift) % jw, jy + (y + shift // 8) % jh)]
                        else:
                            fold = blotch(x0 + x, y0 + y, seed)
                        last = cloth and fh > 4 and y == fh - 1
                        colour = ramp(colour, shade_step(fold, face, x0 + x, y0 + y, last, seed))
                    image.putpixel((x0 + x, y0 + y), colour)
    return image


def check_extras_layout(name, pieces):
    """No two pieces with different uvs share a texel (a piece painted over another's)."""
    owner = {}
    for item in pieces:
        w, h, d = (int(n) for n in item["size"])
        for x0, y0, fw, fh in box_faces(*item["uv"], w, h, d).values():
            for y in range(y0, y0 + fh):
                for x in range(x0, x0 + fw):
                    other = owner.setdefault((x, y), item["uv"])
                    assert other == item["uv"], f"{name}: {item['name']} overlaps uv {other}"


def java_float(value):
    text = repr(float(value))
    return f"{text}F"


def costume_shapes_java():
    """CostumeShapes.java: the piece table above as Java, one method per anchor."""
    lines = [
        "package com.einsteinmods.festiveseasons.client.entity;",
        "",
        "import net.minecraft.client.model.geom.builders.PartDefinition;",
        "",
        "/**",
        " * The pieces of every {@link Costume}, generated by {@code tools/make_textures.py}",
        " * ({@code COSTUMES}) together with the textures they are painted on: edit the table there and",
        " * rerun the script, never this file.",
        " */",
        "final class CostumeShapes {",
        "  private CostumeShapes() {}",
    ]
    for anchor in ("head", "body"):
        lines += [
            "",
            f"  /** Adds the {anchor} pieces of {{@code costume}} to {{@code root}}. */",
            f"  static void {anchor}(Costume costume, PartDefinition root) {{",
            "    switch (costume) {",
        ]
        for _, (constant, _, _, _, pieces) in COSTUMES.items():
            own = [item for item in pieces if item["anchor"] == anchor]
            if not own:
                continue
            lines.append(f"      case {constant} -> {{")
            for item in own:
                args = [f'"{item["name"]}"', str(item["uv"][0]), str(item["uv"][1])]
                args += [java_float(n) for n in item["pos"]]
                args += [java_float(n) for n in item["size"]]
                args.append(java_float(item["inflate"]))
                args += [java_float(n) for n in item["pivot"]]
                args += [java_float(n) for n in item["rot"]]
                lines.append(f"        CostumeModels.box(root, {', '.join(args)});")
            lines.append("      }")
        lines += ["      default -> {}", "    }", "  }"]
    hidden = [constant for constant, _, _, hides, _ in COSTUMES.values() if hides]
    lines += [
        "",
        "  /** True when {@code costume} covers the whole face, so vanilla's nose is hidden. */",
        "  static boolean hidesNose(Costume costume) {",
        f"    return {' || '.join(f'costume == Costume.{c}' for c in hidden)};",
        "  }",
        "}",
    ]
    return "\n".join(lines) + "\n"


# --- Halloween costumes for monsters and iron golems ---------------------------------
# Two sheets for MobCostumeLayer (box UVs there and here go together).

KNIFE_STEEL = [(232, 236, 240, 255), (196, 203, 212, 255), (152, 160, 174, 255), (112, 118, 134, 255)]
KNIFE_WOOD = [(150, 106, 62, 255), (118, 78, 44, 255), (84, 53, 31, 255)]
KNIFE_BLOOD = [(178, 24, 28, 255), (126, 12, 20, 255)]


def paint_table(image, box, rows, colours):
    x0, y0, w, h = box
    assert len(rows) == h and all(len(row) == w for row in rows), rows
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            image.putpixel((x0 + x, y0 + y), colours[key])


def mob_pumpkin(minecraft_jar, face):
    """Vanilla's carved pumpkin as a 16x16x16 box, with one of our faces cut in it."""
    side = read_vanilla(minecraft_jar, VANILLA_PUMPKIN_SIDE)
    top = read_vanilla(minecraft_jar, VANILLA_PUMPKIN_TOP)
    image = new(64, 32)
    for name, (x0, y0, _, _) in box_faces(0, 0, 16, 16, 16).items():
        source = face if name == "north" else top if name in ("top", "bottom") else side
        image.paste(source, (x0, y0))
    return image


def joke_knife():
    """The joke knife: the blade's end (7x3x1 at 0,0), its start (3x3x1 at 16,0), the guard (1x4x2
    at 24,0) and the handle (5x2x2 at 32,0)."""
    image = new(64, 32)
    for uv, size in (((0, 0), (7, 3, 1)), ((16, 0), (3, 3, 1))):
        long_blade = size[0] == 7
        for name, (x0, y0, w, h) in box_faces(*uv, *size).items():
            for y in range(h):
                for x in range(w):
                    # The tip is at the end away from the head: left of the front, right of the back.
                    out = x if name == "north" else w - 1 - x
                    if name in ("north", "south"):
                        if long_blade and (out, y) in ((0, 0), (0, 1), (1, 0)):
                            continue
                        colour = KNIFE_STEEL[y]
                        if long_blade and (out, y) in ((5, 0), (5, 1), (4, 1), (5, 2), (4, 2)):
                            colour = KNIFE_BLOOD[1 if y == 2 else 0]
                    elif name in ("top", "bottom"):
                        if long_blade and name == "top" and x < 2:
                            continue
                        colour = KNIFE_STEEL[1 if name == "top" else 3]
                    else:
                        if long_blade:
                            continue
                        colour = KNIFE_STEEL[2]
                    image.putpixel((x0 + x, y0 + y), colour)
    for name, (x0, y0, w, h) in box_faces(24, 0, 1, 4, 2).items():
        for y in range(h):
            for x in range(w):
                image.putpixel((x0 + x, y0 + y), KNIFE_STEEL[1 if name == "top" else min(3, 1 + y // 2 + (name == "east"))])
    for name, (x0, y0, w, h) in box_faces(32, 0, 5, 2, 2).items():
        for y in range(h):
            for x in range(w):
                tone = 0 if name == "top" else 2 if name == "bottom" else y + (x == 2)
                image.putpixel((x0 + x, y0 + y), KNIFE_WOOD[min(2, tone)])
    x0, y0, _, _ = box_faces(32, 0, 5, 2, 2)["north"]
    for x in (1, 3):  # rivets
        image.putpixel((x0 + x, y0), KNIFE_STEEL[2])
    return image


CAT_WING = [  # the right wing seen from below: its root on the right; "." clear
    ".bbbbbbbb",
    "bbmmbmmmb",
    "bmmmbmmlb",
    "bmmmbmllb",
    "bm.mbmmlb",
    "b...bmmmb",
    "....b.mmb",
    "......mb.",
]
CAT_WING_COLOURS = {"b": (40, 24, 52, 255), "m": (78, 46, 96, 255), "l": (102, 64, 122, 255), ".": CLEAR}


def cat_wings():
    """One flat bat wing at 0,0 and its other face beside it (CostumePieceLayer mirrors it for the
    left side)."""
    image = new(32, 16)
    paint_table(image, (0, 0, 9, 8), CAT_WING, CAT_WING_COLOURS)
    paint_table(image, (9, 0, 9, 8), [row[::-1] for row in CAT_WING], CAT_WING_COLOURS)
    return image


# The skeleton suit of tamed wolves (WolfSkeletonLayer; the user's choice, 2026-12-23).
VANILLA_WOLF = "assets/minecraft/textures/entity/wolf/wolf.png"
SUIT_BLACK = ((0.1, 0.5, 0.9), ((20, 18, 25, 255), (30, 28, 36, 255), (42, 39, 50, 255)))
BONE_COLOURS = {"#": (226, 220, 202, 255), "+": (182, 173, 154, 255), ".": None}
# AdultWolfModel boxes: (uv and size, {face: bones}). In both body boxes rows run from the neck to
# the tail; a flank's back edge is its left column on the west face, its right one on the east.
WOLF_RIBS = [".......", "#####+.", ".......", "#####+.", ".......", "####+.."]
WOLF_HIPS = ["......", "###+..", "......", "......", "......", "+##...", "####+.", "+###+.", ".+#+.."]
WOLF_SKELETON = [
    ((21, 0, 8, 6, 7), {
        "south": ["...##...", "########", "...++...", "########", "...##...", "########"],
        "west": WOLF_RIBS, "east": [row[::-1] for row in WOLF_RIBS],
        "top": ["........", "...##...", "..+##+..", "...##...", "..+##+..", "...##...", "........"],
    }),
    ((18, 14, 6, 9, 6), {
        "south": ["..++..", "######", "..##..", "..++..", "..##..", "+####+", "######", "##++##", "+#..#+"],
        "west": WOLF_HIPS, "east": [row[::-1] for row in WOLF_HIPS],
    }),
    ((0, 18, 2, 8, 2), {face: ["##", "#+", "#.", "#+", "##", "#.", "#+", "##"] for face in SIDES}),
    ((9, 18, 2, 8, 2), {face: ["##", "++", "##", "..", "##", "++", "#+", ".."] for face in SIDES}),
]


def wolf_skeleton(vanilla):
    """A skeleton suit on AdultWolfModel's own boxes: vanilla's fur pixels in black, bones painted
    over; the head stays bare."""
    image = new(64, 32)
    for (u, v, w, h, d), bones in WOLF_SKELETON:
        faces = box_faces(u, v, w, h, d)
        fur = {}
        for x0, y0, fw, fh in faces.values():
            for y in range(y0, y0 + fh):
                for x in range(x0, x0 + fw):
                    red, green, blue, alpha = vanilla.getpixel((x, y))
                    if alpha:
                        fur[(x, y)] = 0.299 * red + 0.587 * green + 0.114 * blue
        rank_of = ranks(fur)
        for spot, lum in fur.items():
            image.putpixel(spot, rank_to_ramp(rank_of[lum], *SUIT_BLACK))
        for face, rows in bones.items():
            x0, y0, _, _ = faces[face]
            for y, row in enumerate(rows):
                for x, key in enumerate(row):
                    if BONE_COLOURS[key]:
                        image.putpixel((x0 + x, y0 + y), BONE_COLOURS[key])
    return image


# --- Halloween: the reaper trader (ReaperTrader, CostumePieceLayer) ---------------------------------

REAPER_CLOTH = (52, 48, 60, 255)
REAPER_TUNIC = (38, 34, 44, 255)
REAPER_LINING = (78, 44, 104, 255)
REAPER_BONE = (214, 206, 184, 255)
REAPER_LEATHER = (58, 48, 46, 255)
REAPER_TRIM = (126, 118, 132, 255)  # tarnished silver
REAPER_HOLE = (16, 12, 18, 255)
REAPER_STEP = 0.16  # one ramp step per this much brightness away from the cloth's mean

def reaper_material(rgb):
    """The reaper's material for a colour of vanilla's trader, told apart by hue."""
    r, g, b = rgb
    if b > r and b >= g:
        return REAPER_CLOTH  # blue robe and hood
    if g > r and g > b:
        return REAPER_TUNIC
    if r > 90 and g < 30:
        return REAPER_LINING  # red lining and hem
    if r > 150 and b < 60:
        return REAPER_TRIM  # gold
    if r > 100 and g > 60:
        return REAPER_BONE  # skin
    return REAPER_LEATHER


def reaper_trader(minecraft_jar):
    """Vanilla's trader, fold by fold, in black cloth with a purple lining, tarnished trims, bone
    hands and his own face in the hood: a man in a costume (user, 2026-12-23)."""
    trader = read_vanilla_trader(minecraft_jar)
    image = new(64, 64)
    lums = {}
    for y in range(64):
        for x in range(64):
            r, g, b, alpha = trader.getpixel((x, y))
            if alpha:
                lums.setdefault(reaper_material((r, g, b)), {})[(x, y)] = luminance((r, g, b))
    for colour, pixels in lums.items():
        mean = sum(pixels.values()) / len(pixels)
        for spot, lum in pixels.items():
            image.putpixel(spot, ramp(colour, max(-2, min(2, round((lum / mean - 1) / REAPER_STEP)))))
    for x in range(40, 64):  # two bones a forearm: a dark gap along the crossed arms' middle box
        if (x, 44) in lums[REAPER_BONE]:
            image.putpixel((x, 44), ramp(REAPER_BONE, -4))
    for box in (box_faces(0, 0, 8, 10, 8), box_faces(24, 0, 2, 4, 2)):  # head and nose
        for x0, y0, w, h in box.values():
            for spot in ((x, y) for y in range(y0, y0 + h) for x in range(x0, x0 + w)):
                if spot in lums[REAPER_BONE]:
                    image.putpixel(spot, trader.getpixel(spot))
    x0, y0, w, _ = box_faces(0, 0, 8, 10, 8)["north"]
    for y in range(y0 + 3, y0 + 10):  # eyes and brow too; the red scarf round them stays black cloth
        for x in range(x0, x0 + w):
            pixel = trader.getpixel((x, y))
            red = pixel[0] > 2 * max(pixel[1], pixel[2])
            image.putpixel((x, y), ramp(REAPER_CLOTH, -2) if red else pixel)
    return image


REAPER_LLAMA_FUR = (50, 45, 54, 255)
REAPER_LLAMA_MANE = (36, 32, 42, 255)


def reaper_llama(minecraft_jar):
    """A llama in a black suit with a hood: its own face shows (user, 2026-12-23)."""
    llama = read_vanilla(minecraft_jar, VANILLA_LLAMA)

    def material(part, name, x, y, w, h):
        if part == "neck":
            return REAPER_LLAMA_MANE if name == "south" else REAPER_LLAMA_FUR
        if part == "legs" and y >= h - 2:
            return REAPER_BONE
        return REAPER_LLAMA_MANE if part == "body" and name == "south" else REAPER_LLAMA_FUR

    image = repaint_llama(llama, material, REAPER_HOLE)
    snout = box_faces(0, 0, 4, 4, 9).values()
    x0, y0, w, _ = box_faces(0, 14, 8, 18, 6)["north"]
    for left, top, width, height in (*snout, (x0 + 1, y0 + 1, w - 2, 6)):  # a hood's edge round it
        image.paste(llama.crop((left, top, left + width, top + height)), (left, top))
    return image


REAPER_BLANKET = [(84, 50, 110, 255), (64, 38, 86, 255), (46, 27, 63, 255)]
REAPER_RAGS = (6, 4, 7, 5, 3, 6, 7, 4, 5)  # how far down the side each row of the blanket hangs

REAPER_FOLDS = [  # creases across the back: 0 light, 1 base, 2 the bottom of a fold
    "001100000110",
    "011000001100",
    "112000001000",
    "110000011000",
    "000001121100",
    "000011100000",
    "000110000001",
    "100100000011",
    "110000110012",
    "010001100011",
    "000011000001",
]


def reaper_blanket():
    """Torn purple cloth on vanilla's llama decor model: a ragged scarf low on the neck and a
    blanket with a torn hem and a line of bone stitches."""
    image = new(128, 64)

    def scarf(name, x, y, w, h):
        if name not in SIDES or not 12 <= y <= 15 + (x * 5 + len(name)) % 3:
            return CLEAR
        return REAPER_BLANKET[0 if y == 12 else 2 if (x + y // 2) % 4 == 0 else 1]
    fill_box(image, box_faces(0, 14, 8, 18, 6), scarf)

    def cloth(name, x, y, w, h):
        if not 2 <= y <= h - 3:
            return CLEAR
        rag = REAPER_RAGS[y % len(REAPER_RAGS)]
        if name == "south":
            if y in (2, h - 3):
                return REAPER_BONE if x % 3 == 1 else REAPER_BLANKET[2]
            return REAPER_BLANKET[int(REAPER_FOLDS[y % len(REAPER_FOLDS)][x % 12])]
        side = x if name == "west" else w - 1 - x if name == "east" else None
        if side is None or side > rag:
            return CLEAR
        if side == 1 and y % 3 == 1:
            return REAPER_BONE
        return REAPER_BLANKET[2 if side >= rag - 1 or (side + y // 2) % 4 == 0 else 1]
    fill_box(image, box_faces(29, 0, 12, 18, 10), cloth)
    return image


SCYTHE_BLADE = [  # from the handle outwards: "e" the bright edge below, "b" steel, "d" its dark back
    "ddddddddd......",
    "dbbbbbbbbdd....",
    "dbbbbbbbbbbdd..",
    "eeeeebbbbbbbbd.",
    ".....eeebbbbbbd",
    "........eebbbbd",
    "..........eebbd",
    "............eed",
]
SCYTHE_COLOURS = {"d": (62, 64, 74, 255), "b": (120, 124, 136, 255), "e": (206, 212, 222, 255), ".": CLEAR}
LITTLE_SKULL = ["bbb", "kbk", "bsb"]


def reaper_pieces():
    """CostumePieceLayer (64x64): the handle (1x38x1 at 0,0), the flat blade (15x8 at 8,0) and the
    llama's skull (3x3x2 at 8,16)."""
    image = new(64, 64)
    fill_box(image, box_faces(0, 0, 1, 38, 1), lambda n, x, y, w, h: WOOD[2 if y % 7 == 0 else 1 + (y // 2) % 2])
    paint_table(image, (8, 0, 15, 8), SCYTHE_BLADE, SCYTHE_COLOURS)
    paint_table(image, (23, 0, 15, 8), [row[::-1] for row in SCYTHE_BLADE], SCYTHE_COLOURS)
    tones = {"b": REAPER_BONE, "s": ramp(REAPER_BONE, -2), "k": REAPER_HOLE}
    fill_box(image, box_faces(8, 16, 3, 3, 2),
             lambda n, x, y, w, h: tones[LITTLE_SKULL[y][x]] if n == "north" else ramp(REAPER_BONE, -1))
    return image


# --- Halloween: paper garlands (PaperGarlandModel) and eyes among the leaves (EyesParticle) ---------

PAPER_BAT = [
    ".#..#..#..#.",
    "###.####.###",
    "############",
    "##.######.##",
    "#...####...#",
    ".....##.....",
]
PAPER_PUMPKIN = ["..g...", ".oooo.", "okookd", "oooood", "okkkkd", ".oddd."]
PAPER_COLOURS = {
    "#": (84, 58, 112, 255), "g": (92, 116, 46, 255), "o": (232, 132, 34, 255), "d": (186, 94, 22, 255),
    "k": (255, 226, 110, 255), ".": None,
}
PAPER_STRING = (168, 146, 110, 255)
PAPER_STRING_ROWS = (0,) * 3 + (1,) * 10 + (0,) * 3  # sags once a block, level at both edges


def paper_garland(rows):
    """One paper shape in the middle of the block, hanging from the string."""
    image = new(16, 16)
    for x, y in enumerate(PAPER_STRING_ROWS):
        image.putpixel((x, y), PAPER_STRING)
    left = (16 - len(rows[0])) // 2
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            if PAPER_COLOURS[key]:
                image.putpixel((left + x, 2 + y), PAPER_COLOURS[key])
    return image


EYES_OPEN = [".yy.........yy.", ".yyyy.....yyyy.", ".lykyy...yykyl.", "..yky.....yky..", "...yy.....yy..."]
EYES_HALF = ["...............", "...............", ".yyyyy...yyyyy.", "..yyy.....yyy..", "..............."]
EYES_COLOURS = {"y": (255, 196, 44, 255), "l": (255, 236, 140, 255), "k": (52, 24, 8, 255), ".": None}


def night_eyes(rows):
    image = new(16, 16)
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            if EYES_COLOURS[key]:
                image.putpixel((x, 5 + y), EYES_COLOURS[key])
    return image


# --- Halloween coffins and door wreath -------------------------------------------------------

VANILLA_CHESTS = {
    "": "assets/minecraft/textures/entity/chest/normal.png",
    "_left": "assets/minecraft/textures/entity/chest/normal_left.png",
    "_right": "assets/minecraft/textures/entity/chest/normal_right.png",
}
COFFIN_WOOD = ((0.05, 0.4, 0.7, 0.95), ((24, 17, 24, 255), (44, 31, 36, 255), (62, 45, 46, 255), (80, 60, 58, 255)))
COFFIN_VELVET = ((0.1, 0.5, 0.9), ((84, 14, 26, 255), (112, 20, 34, 255), (138, 32, 44, 255)))
COFFIN_IRON = ((0.1, 0.5, 0.9), ((74, 76, 84, 255), (112, 114, 124, 255), (156, 158, 168, 255)))
COFFIN_CROSS = [  # iron cross in the middle of the lid, seen from the front: light, base, shade
    ".lb.",
    ".lb.",
    "lllb",
    "bbbs",
    ".lb.",
    ".lb.",
    ".lb.",
    ".bs.",
]
COFFIN_HANDLE = [  # iron carrying handle, seen upright
    "lb..lb",
    "b....s",
    "lbbbbs",
]
COFFIN_IRON_COLOURS = {"l": (156, 158, 168, 255), "b": (112, 114, 124, 255), "s": (74, 76, 84, 255)}


def coffin(suffix, vanilla):
    """Vanilla's chest, plank by plank, in black wood with iron fittings: a small cross and
    nails on the lid, carrying handles on the ends (and the long front of a double), red velvet
    inside and showing along the joint."""
    image = vanilla.copy()
    width = 14 if suffix == "" else 15
    lid_x = 14 + width  # the lid's outside; its inside is at (14, 0)
    groups = {"wood": {}, "velvet": {}, "iron": {}}
    for y in range(vanilla.height):
        for x in range(vanilla.width):
            r, g, b, alpha = vanilla.getpixel((x, y))
            if alpha == 0 or (r, g, b) == (0, 0, 0):
                continue
            kind = "wood"
            if x < CHEST_LATCH[2] and y < CHEST_LATCH[3]:
                kind = "iron"
            elif 14 <= x < lid_x and 0 < y < 13 and max(r, g, b) < 90 and b < 20:
                kind = "velvet"  # the dark panel vanilla paints inside the lid
            groups[kind][(x, y)] = 0.299 * r + 0.587 * g + 0.114 * b
    ramps = {"wood": COFFIN_WOOD, "velvet": COFFIN_VELVET, "iron": COFFIN_IRON}
    for kind, pixels in groups.items():
        rank_of = ranks(pixels) if pixels else {}
        for spot, lum in pixels.items():
            image.putpixel(spot, rank_to_ramp(rank_of[lum], *ramps[kind]))
    # Side by side the halves read right sheet, left sheet, and the sheet has the front row first.
    left = {"": 5, "_right": 13, "_left": -2}[suffix]
    for row, keys in enumerate(COFFIN_CROSS):
        for column, key in enumerate(keys):
            if key != "." and 0 <= left + column < width:
                image.putpixel((lid_x + left + column, 10 - row), COFFIN_IRON_COLOURS[key])
    outer = {"": (1, width - 2), "_right": (1,), "_left": (width - 2,)}[suffix]
    for column in outer:
        for row in (1, 12):
            image.putpixel((lid_x + column, row), COFFIN_IRON_COLOURS["l"])
    # Side faces, left to right: one end, back, other end, front; their rows run upwards.
    ends, front = (0, 14 + width), 28 + width
    for x in range(front + width):
        face = next(start for start in (front, 14 + width, 14, 0) if x >= start)
        size = 14 if face in ends else width
        if 0 < x - face < size - 1:
            image.putpixel((x, 14), COFFIN_VELVET[1][1 if (x // 3) % 2 else 2])
    # Vanilla's lid (y 9 to 14) and box (0 to 10) overlap by one pixel in the same planes: the lid's
    # lowest row (14) and the box's highest (42) must be equal, or the joint flickers.
    image.paste(image.crop((0, 14, front + width, 15)), (0, 42))
    handles = [end + 4 for end in ends]
    if suffix:
        handles.append(front + 4)
    for start in handles:
        for row, keys in enumerate(COFFIN_HANDLE):
            for column, key in enumerate(keys):
                if key != ".":
                    image.putpixel((start + column, 39 - row), COFFIN_IRON_COLOURS[key])
    return image


LEAF_RAMPS = [  # dry leaves: shade, base, light
    [(120, 44, 22, 255), (170, 66, 28, 255), (206, 96, 40, 255)],
    [(146, 88, 24, 255), (200, 130, 36, 255), (232, 172, 66, 255)],
    [(82, 48, 28, 255), (118, 72, 40, 255), (150, 98, 56, 255)],
]
LITTLE_PUMPKIN = [  # over the foot of the wreath, top left at (5, 10)
    "..gG..",
    ".olro.",
    "olrold",
    "oorord",
    ".drdd.",
]
LITTLE_PUMPKIN_COLOURS = {"g": (92, 116, 46, 255), "G": (64, 84, 34, 255), "l": (246, 178, 66, 255),
                          "o": (226, 138, 34, 255), "r": (178, 98, 22, 255), "d": (140, 72, 18, 255), ".": CLEAR}


def leaf_wreath():
    """The Christmas wreath's ring in dry leaves: clumps of red, gold and brown, each leaf two or
    three pixels, some sticking out, and a little pumpkin where the bow goes."""
    rng = random.Random(33)
    image = new(16, 16)
    centre_x, centre_y = 7.5, 7.0
    for y in range(16):
        for x in range(16):
            dx, dy = x - centre_x, y - centre_y
            distance = (dx * dx + dy * dy) ** 0.5
            clump = int((math.atan2(dy, dx) + math.pi) / (2 * math.pi) * 14) % 14
            reach = 5.7 if clump % 3 == 1 else 5.0
            if 2.6 <= distance <= reach:
                ramp = LEAF_RAMPS[(clump * 5 + (distance > 3.9)) % 3]
                light = dx + dy < 0
                tone = (2 if light else 1) if distance > 3.6 else (1 if light else 0)
                image.putpixel((x, y), ramp[max(0, tone - 1) if rng.random() < 0.2 else tone])
    for y, row in enumerate(LITTLE_PUMPKIN):
        for x, key in enumerate(row):
            if key != ".":
                image.putpixel((5 + x, 10 + y), LITTLE_PUMPKIN_COLOURS[key])
    return image


# --- Halloween witch crossing the moon -----------------------------------------------------------
# Same frames as the sleigh (SKY_SLEIGH_FRAME_*: SantaSleigh draws either texture with one mesh):
# a black silhouette of a witch on a broom flying right (towards u = 1, like the lead reindeer),
# her cloak and the broom's bristles rippling, and three bats flapping out of step ahead of her.
SKY_WITCH = [
    "......................#..........",
    ".......................#.........",
    ".......................##........",
    "......................###........",
    ".....................####........",
    "...................#########.....",
    "......................###........",
    "......................####.......",
    ".....................#####.......",
    ".....................######......",
    "....................#######......",
    "...................#######.##....",
    "..................########..#....",
    "......##################################",
    "...........................##....",
    "............................#....",
]
SKY_WITCH_LEFT = 14
SKY_WITCH_CAPE = [  # per frame: (row, first column) of the cloak tail behind her back
    [(9, 15), (10, 13), (11, 12)],
    [(9, 16), (10, 14), (11, 11)],
    [(9, 17), (10, 13), (11, 12)],
]
SKY_WITCH_BRISTLES = [  # per frame: bristle rows behind the broom (row, from column, to column)
    [(12, 2, 6), (13, 0, 6), (14, 1, 6), (15, 3, 5)],
    [(12, 3, 6), (13, 0, 6), (14, 0, 6), (15, 2, 5)],
    [(12, 1, 6), (13, 1, 6), (14, 2, 6), (15, 3, 6)],
]
SKY_BAT = [
    ["#...#", "##.##", ".###.", "..#.."],
    [".....", "#####", ".###.", "..#.."],
    [".....", "..#..", "#####", "#.#.#"],
]
SKY_BATS = [(64, 5), (74, 10), (82, 3)]  # (left, top) inside a frame


def sky_witch():
    image = new(SKY_SLEIGH_FRAME_WIDTH, SKY_SLEIGH_FRAME_HEIGHT * SKY_SLEIGH_LEG_FRAMES)
    for frame in range(SKY_SLEIGH_LEG_FRAMES):
        top = frame * SKY_SLEIGH_FRAME_HEIGHT + SKY_SLEIGH_TOP
        sky_stamp(image, SKY_WITCH, SKY_WITCH_LEFT, top, SKY_SLEIGH_SILHOUETTE)
        for row, first in SKY_WITCH_CAPE[frame]:
            for x in range(SKY_WITCH_LEFT + first, SKY_WITCH_LEFT + 21):
                image.putpixel((x, top + row), SKY_SLEIGH_SILHOUETTE)
        for row, start, end in SKY_WITCH_BRISTLES[frame]:
            for x in range(SKY_WITCH_LEFT + start, SKY_WITCH_LEFT + end + 1):
                image.putpixel((x, top + row), SKY_SLEIGH_SILHOUETTE)
        for index, (left, bat_top) in enumerate(SKY_BATS):
            rows = SKY_BAT[(frame + index) % SKY_SLEIGH_LEG_FRAMES]
            sky_stamp(image, rows, left, frame * SKY_SLEIGH_FRAME_HEIGHT + bat_top,
                      SKY_SLEIGH_SILHOUETTE)
    return image



# --- Halloween night visitors (client/night/: particles, NightVisitors) --------------------------
# Fixed tones (pixel-art skill). The bats need no texture: they are vanilla's own model.
SPIRIT_SIZE = 24
# Spirit tones, core to rim: the particle's own alpha (SpiritParticle.MAX_ALPHA) multiplies these.
SPIRIT_CORE = (236, 250, 255, 255)
SPIRIT_BODY = (196, 236, 255, 220)
SPIRIT_RIM = (150, 210, 250, 140)
SPIRIT_HALO = (120, 190, 240, 60)
SPIRIT_HOLLOW = (40, 64, 104, 230)
SPIRIT_HEAD = (12, 7, 5.5)  # centre x, centre y, radius
SPIRIT_EYES = ((9, 7), (10, 7), (9, 8), (10, 8), (14, 7), (15, 7), (14, 8), (15, 8))
SPIRIT_MOUTH = ((12, 11), (12, 12))


def spirit_half_width(y):
    """Half width of the spirit's outline at row y: round head, a body widening a little, then a
    tail narrowing to a point."""
    cx, cy, r = SPIRIT_HEAD
    if y <= cy:
        dy = cy - y
        return math.sqrt(max(0.0, r * r - dy * dy))
    if y <= 14:
        return r + (y - cy) * 0.15
    return max(0.0, (r + 1.05) * (1 - (y - 14) / 9.5))


def spirit_centre(y):
    """The tail sways: below the body its centre line curves to one side and back."""
    return SPIRIT_HEAD[0] + (2.2 * math.sin((y - 14) / 3.0) if y > 14 else 0.0)


def spirit():
    """A glowing spirit: bright core, see-through body and rim, a faint halo, hollow eyes and a
    small round mouth. Tones by distance from the outline, so the glow clusters (no noise)."""
    image = new(SPIRIT_SIZE, SPIRIT_SIZE)
    for y in range(SPIRIT_SIZE):
        half = spirit_half_width(y + 0.5)
        centre = spirit_centre(y + 0.5)
        for x in range(SPIRIT_SIZE):
            inside = half - abs(x + 0.5 - centre)
            if inside > 2.5:
                tone = SPIRIT_CORE
            elif inside > 1.2:
                tone = SPIRIT_BODY
            elif inside > 0.0:
                tone = SPIRIT_RIM
            elif inside > -1.0 and half > 0:
                tone = SPIRIT_HALO
            else:
                continue
            image.putpixel((x, y), tone)
    for x, y in SPIRIT_EYES + SPIRIT_MOUTH:
        image.putpixel((x, y), SPIRIT_HOLLOW)
    return image


def spirit_wisp():
    """A speck of the spirit's trail: bright 2x2 centre, soft ring."""
    image = new(8, 8)
    for y in range(8):
        for x in range(8):
            d = math.hypot(x + 0.5 - 4, y + 0.5 - 4)
            tone = SPIRIT_CORE if d < 1.2 else SPIRIT_BODY if d < 2.2 else SPIRIT_HALO if d < 3.2 else None
            if tone:
                image.putpixel((x, y), tone)
    return image


def main():
    minecraft_jar = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_MINECRAFT_JAR
    save(snow_cap_top(minecraft_jar), BLOCK, "snow_cap_top")
    save(snow_cap_side(minecraft_jar), BLOCK, "snow_cap_side")
    for layout in range(LIGHT_LAYOUTS):
        file_name = f"lights_{layout + 1}"
        save(lights(layout), BLOCK, file_name)
        (BLOCK / f"{file_name}.png.mcmeta").write_text(json.dumps(lights_meta(), indent=2) + "\n")
    for colour_index, (colour, ramp) in enumerate(TINSEL_RAMPS.items()):
        for layout in range(TINSEL_LAYOUTS):
            file_name = f"tinsel_{colour}_{layout + 1}"
            save(tinsel(colour_index, ramp, layout), BLOCK, file_name)
            meta = json.dumps(tinsel_meta(), indent=2) + "\n"
            (BLOCK / f"{file_name}.png.mcmeta").write_text(meta)
    save(door_wreath(), BLOCK, "door_wreath")
    christmas_chests = {suffix: read_vanilla(minecraft_jar, path)
                        for suffix, path in VANILLA_CHRISTMAS_CHESTS.items()}
    for name, wrapping in WRAPPINGS.items():
        for suffix, vanilla in christmas_chests.items():
            save(chest(wrapping, vanilla), CHEST, name + suffix)
    save(knitted(wolf_scarf(), wool_swatch_steps(minecraft_jar, (64, 32))), SCARF, "wolf")
    save(knitted(cat_scarf(), wool_swatch_steps(minecraft_jar, (64, 32))), SCARF, "cat")
    save(knitted(golem_scarf(), wool_swatch_steps(minecraft_jar, (128, 128))), SCARF, "iron_golem")
    save(frost_edge(), BLOCK, "frost_edge")
    for layout in range(LIGHT_LAYOUTS):
        file_name = f"garland_{layout + 1}"
        save(garland(layout), BLOCK, file_name)
        (BLOCK / f"{file_name}.png.mcmeta").write_text(json.dumps(lights_meta(), indent=2) + "\n")
    save(snow_golem_dress(), ENTITY / "snow_golem", "christmas")
    save(santa_hat(minecraft_jar), ENTITY, "santa_hat")
    save(santa_trader(minecraft_jar), ENTITY / "santa", "santa_trader")
    save(reindeer(minecraft_jar), ENTITY / "santa", "reindeer")
    save(reindeer_antlers(minecraft_jar), ENTITY / "santa", "reindeer_antlers")
    save(reindeer_harness(), ENTITY / "equipment/llama_body", "reindeer_harness")
    save(goat_reindeer(minecraft_jar), ENTITY / "santa", "goat_reindeer")
    save(horse_bells(), ENTITY, "horse_bells")
    save(villager_sweater(minecraft_jar), ENTITY / "sweater", "villager")
    for profession in PROFESSIONS:
        save(profession_sweater(profession, minecraft_jar), ENTITY / "sweater/villager", profession)
    save(creeper_sweater(minecraft_jar), ENTITY / "sweater", "creeper")
    save(sheep_sweater(minecraft_jar), ENTITY / "sweater", "sheep")
    save(gingerbread_man(), ITEM, "gingerbread_man")
    save(christmas_pudding(), ITEM, "christmas_pudding")
    save(yule_log_item(), ITEM, "yule_log")
    save(yule_log_side(), BLOCK, "yule_log_side")
    save(yule_log_end(), BLOCK, "yule_log_end")
    save(yule_log_top(), BLOCK, "yule_log_top")
    save(yule_log_bottom(), BLOCK, "yule_log_bottom")
    save(poinsettia(), BLOCK, "poinsettia")
    save(sky_sleigh(), ASSETS / "textures/environment", "santa_sleigh")
    blank = pumpkin_blank_front(read_vanilla(minecraft_jar, VANILLA_CARVED_PUMPKIN))
    for number, rows in enumerate(PUMPKIN_FACES, start=1):
        assert len(rows) == len(PUMPKIN_FACE_ROWS) and all(len(row) == 16 for row in rows)
        save(pumpkin_face(blank, rows, False), BLOCK, f"carved_pumpkin_{number}")
        save(pumpkin_face(blank, rows, True), BLOCK, f"jack_o_lantern_{number}")
    mob = ENTITY / "mob_costume"
    save(mob_pumpkin(minecraft_jar, pumpkin_face(blank, PUMPKIN_FACES[0], False)), mob, "pumpkin")
    save(joke_knife(), mob, "knife")
    save(cat_wings(), mob, "cat_wings")
    save(wolf_skeleton(read_vanilla(minecraft_jar, VANILLA_WOLF)), mob, "wolf_skeleton")
    for suffix, path in VANILLA_CHESTS.items():
        save(coffin(suffix, read_vanilla(minecraft_jar, path)), CHEST, "halloween_coffin" + suffix)
    save(leaf_wreath(), BLOCK, "leaf_wreath")
    reaper = ENTITY / "reaper"
    save(reaper_trader(minecraft_jar), reaper, "trader")
    save(reaper_llama(minecraft_jar), reaper, "llama")
    save(reaper_pieces(), reaper, "pieces")
    save(reaper_blanket(), ENTITY / "equipment/llama_body", "reaper_blanket")
    save(paper_garland(PAPER_BAT), BLOCK, "paper_garland_1")
    save(paper_garland(PAPER_PUMPKIN), BLOCK, "paper_garland_2")
    save(night_eyes(EYES_OPEN), PARTICLE, "eyes_open")
    save(night_eyes(EYES_HALF), PARTICLE, "eyes_half")
    save(fence_cobweb(0), BLOCK, "fence_cobweb_1")
    save(fence_cobweb(1), BLOCK, "fence_cobweb_2")
    save(leaf_cobweb(False), BLOCK, "leaf_cobweb_1")
    save(leaf_cobweb(True), BLOCK, "leaf_cobweb_2")
    save(sky_witch(), ASSETS / "textures/environment", "halloween_witch")
    save(spirit(), PARTICLE, "spirit")
    save(spirit_wisp(), PARTICLE, "spirit_wisp")
    for stale in (ENTITY / "costume").glob("*.png"):
        stale.unlink()  # a renamed or dropped costume leaves no PNG behind
    folds = fold_ratios(read_vanilla(minecraft_jar, VANILLA_FOLDS))
    creeper_png = read_vanilla(minecraft_jar, VANILLA_CREEPER)
    skins = {
        "wizard": wizard_skin(read_vanilla(minecraft_jar, VANILLA_WITCH), folds),
        "creeper": creeper_skin(creeper_png),
        "pumpkin": pumpkin_skin(
            read_vanilla(minecraft_jar, VANILLA_PUMPKIN_SIDE), read_vanilla(minecraft_jar, VANILLA_PUMPKIN_TOP)
        ),
    }
    for seed, (name, (_, clothes, pieces_painter, _, pieces)) in enumerate(COSTUMES.items()):
        check_extras_layout(name, pieces)
        profession = COSTUME_PROFESSIONS[name]
        outfit = None
        if profession is not None:
            outfit = read_vanilla(minecraft_jar, VANILLA_PROFESSION.format(profession))
        clothes_skin = skins.get(name) if name in ("creeper", "wizard") else None
        save(costume(clothes, 100 + seed, folds, outfit, clothes_skin), ENTITY / "costume", name)
        extras = costume_extras(pieces, pieces_painter, 200 + seed, folds, skins.get(name))
        if name == "vampire":
            pale_villager_face(extras, read_vanilla(minecraft_jar, VANILLA_VILLAGER))
        if name == "pirate":
            weaponsmith_patch(extras, read_vanilla(minecraft_jar, VANILLA_PROFESSION.format("weaponsmith")))
        save(extras, ENTITY / "costume", f"{name}_extras")
    COSTUME_SHAPES_JAVA.write_text(costume_shapes_java())


if __name__ == "__main__":
    main()
