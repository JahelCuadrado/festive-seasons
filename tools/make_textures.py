"""Draws every Festive Seasons texture: original pixel art in a vanilla style (short hue-shifted
ramps, light from the top left). Deterministic: the same script always writes the same PNGs.

Usage: python3 tools/make_textures.py [MINECRAFT_CLIENT_JAR]   (from the mod folder)

The Santa trader skin is vanilla's wandering trader with recoloured clothes, so it reads
wandering_trader.png from the Minecraft 26.3 client jar (default: Loom's cache,
~/.gradle/caches/fabric-loom/26.3/minecraft-client.jar; run ./gradlew build once to fill it).
The snowy-leaves sprites follow the cut-out pattern of vanilla's leaf textures, read from the same jar.
"""

import json
import random
import sys
from pathlib import Path

from PIL import Image

ASSETS = Path("src/main/resources/assets/festiveseasons")
BLOCK = ASSETS / "textures/block"
CHEST = ASSETS / "textures/entity/chest"
SCARF = ASSETS / "textures/entity/scarf"
ENTITY = ASSETS / "textures/entity"
CLEAR = (0, 0, 0, 0)

SNOW = [(255, 255, 255, 255), (247, 254, 254, 255), (232, 246, 248, 255), (210, 232, 238, 255)]


def new(width, height):
    return Image.new("RGBA", (width, height), CLEAR)


def save(image, folder, name):
    folder.mkdir(parents=True, exist_ok=True)
    image.save(folder / f"{name}.png")


# --- Snow ---------------------------------------------------------------------------------------


def snow_cap_top():
    rng = random.Random(11)
    image = new(16, 16)
    for y in range(16):
        for x in range(16):
            # Solid cover: holes read as a torn blanket once the cap overhangs the block edge.
            shade = SNOW[0] if (x + y) % 5 == 0 else SNOW[1] if rng.random() < 0.6 else SNOW[2]
            image.putpixel((x, y), shade)
    return image


def snow_cap_side():
    rng = random.Random(12)
    image = new(16, 16)
    for x in range(16):
        depth = 2 + (1 if rng.random() < 0.5 else 0) + (2 if rng.random() < 0.18 else 0)
        for y in range(depth):
            shade = SNOW[0] if y == 0 else SNOW[1] if y < depth - 1 else SNOW[3]
            image.putpixel((x, y), shade)
    return image


# --- Snowy leaves (snow style "snowy leaves", FestiveLeavesModel; one pair per vanilla leaves) ----

LEAF_SPECIES = [  # FestiveSprites.SNOWY_LEAF_SPECIES
    "oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves", "acacia_leaves",
    "cherry_leaves", "dark_oak_leaves", "pale_oak_leaves", "mangrove_leaves", "red_poplar_leaves",
    "orange_poplar_leaves", "yellow_poplar_leaves", "azalea_leaves", "flowering_azalea_leaves",
]
VANILLA_LEAVES = "assets/minecraft/textures/block/{}.png"
SNOWY_LEAF = [(255, 255, 255, 255), (241, 247, 251, 255), (222, 234, 242, 255), (198, 214, 228, 255)]
FRINGE_ROWS = (2, 4)  # the white fringe hangs this many rows down a side, varying per column


def leaf_shade(pixel, low, high):
    """Snow shade for a vanilla leaf pixel: its brightness ranked within the leaf, so the white
    copy keeps the leaf's own light and dark spots."""
    value = (luminance(pixel[:3]) - low) / max(1.0, high - low)
    return SNOWY_LEAF[0 if value > 0.66 else 1 if value > 0.4 else 2 if value > 0.18 else 3]


def leaf_range(leaf):
    values = [luminance(leaf.getpixel((x, y))[:3]) for y in range(leaf.height)
              for x in range(leaf.width) if leaf.getpixel((x, y))[3] > 0]
    return min(values), max(values)


def snowy_leaves_top(leaf):
    """The leaf's own cut-out pattern, every opaque pixel turned to snow."""
    low, high = leaf_range(leaf)
    image = new(leaf.width, leaf.height)
    for y in range(leaf.height):
        for x in range(leaf.width):
            pixel = leaf.getpixel((x, y))
            if pixel[3] > 0:
                image.putpixel((x, y), leaf_shade(pixel, low, high))
    return image


def snowy_leaves_side(leaf, seed):
    """A white fringe over the top rows of a side, ragged at the bottom like a snowy grass side,
    only where the leaf itself is opaque; the rest stays clear (vanilla's leaf shows)."""
    rng = random.Random(seed)
    low, high = leaf_range(leaf)
    image = new(leaf.width, leaf.height)
    for x in range(leaf.width):
        depth = rng.randint(*FRINGE_ROWS)
        for y in range(depth):
            pixel = leaf.getpixel((x, y))
            if pixel[3] > 0:
                shade = leaf_shade(pixel, low, high) if y < depth - 1 else SNOWY_LEAF[3]
                image.putpixel((x, y), shade)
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


def chest_faces(u, v, width, height, depth):
    """Box UV for the 26.3 chest model, which is built Y-up (ChestModel: lid offset +9 above the
    body, no flip in ChestRenderer): the face seen from above is ModelPart's UP face, textured from
    the second square, so "top" and "bottom" swap compared with Y-down entity models."""
    faces = box_faces(u, v, width, height, depth)
    faces["top"], faces["bottom"] = faces["bottom"], faces["top"]
    return faces


WRAPPINGS = {
    "festive_green": {
        "paper": [(30, 96, 52, 255), (40, 118, 62, 255), (22, 74, 40, 255)],
        "dot": (236, 240, 232, 255),
        "ribbon": [(212, 40, 46, 255), (160, 26, 34, 255)],
        "pattern": "dots",
    },
    "festive_blue": {
        "paper": [(34, 56, 120, 255), (46, 72, 146, 255), (24, 40, 92, 255)],
        "dot": (226, 238, 252, 255),
        "ribbon": [(214, 220, 228, 255), (160, 168, 182, 255)],
        "pattern": "flakes",
    },
    "festive_red": {
        "paper": [(176, 28, 36, 255), (196, 40, 46, 255), (128, 18, 26, 255)],
        "dot": (246, 204, 84, 255),
        "ribbon": [(236, 192, 70, 255), (178, 132, 38, 255)],
        "pattern": "stars",
    },
    "festive_gold": {
        "paper": [(214, 168, 56, 255), (232, 192, 84, 255), (160, 118, 34, 255)],
        "dot": (252, 236, 170, 255),
        "ribbon": [(190, 30, 40, 255), (136, 20, 28, 255)],
        "pattern": "sheen",
    },
    "festive_purple": {
        "paper": [(92, 40, 132, 255), (112, 54, 156, 255), (64, 26, 96, 255)],
        "dot": (220, 214, 236, 255),
        "ribbon": [(214, 220, 228, 255), (160, 168, 182, 255)],
        "pattern": "dots",
    },
    "festive_snow": {
        "paper": [(236, 242, 248, 255), (248, 250, 252, 255), (196, 208, 222, 255)],
        "dot": (70, 120, 200, 255),
        "ribbon": [(52, 96, 176, 255), (34, 64, 128, 255)],
        "pattern": "flakes",
    },
    "festive_pink": {
        "paper": [(226, 98, 160, 255), (238, 120, 178, 255), (176, 64, 120, 255)],
        "dot": (252, 226, 240, 255),
        "ribbon": [(214, 220, 228, 255), (160, 168, 182, 255)],
        "pattern": "dots",
    },
    "festive_teal": {
        "paper": [(30, 140, 140, 255), (44, 162, 158, 255), (20, 100, 104, 255)],
        "dot": (226, 248, 244, 255),
        "ribbon": [(236, 192, 70, 255), (178, 132, 38, 255)],
        "pattern": "flakes",
    },
    "festive_silver": {
        "paper": [(184, 190, 200, 255), (206, 212, 220, 255), (136, 142, 154, 255)],
        "dot": (244, 248, 252, 255),
        "ribbon": [(52, 96, 176, 255), (34, 64, 128, 255)],
        "pattern": "sheen",
    },
    "festive_orange": {
        "paper": [(226, 116, 34, 255), (240, 138, 52, 255), (170, 80, 20, 255)],
        "dot": (252, 222, 150, 255),
        "ribbon": [(92, 40, 132, 255), (64, 26, 96, 255)],
        "pattern": "stars",
    },
    "festive_navy": {
        "paper": [(26, 32, 78, 255), (36, 44, 98, 255), (16, 20, 54, 255)],
        "dot": (246, 204, 84, 255),
        "ribbon": [(236, 192, 70, 255), (178, 132, 38, 255)],
        "pattern": "stars",
    },
    "festive_lime": {
        "paper": [(126, 196, 52, 255), (146, 214, 70, 255), (90, 150, 34, 255)],
        "dot": (244, 252, 228, 255),
        "ribbon": [(226, 98, 160, 255), (176, 64, 120, 255)],
        "pattern": "dots",
    },
}
INSIDE = [(92, 64, 40, 255), (70, 48, 30, 255)]
CLASP = [(240, 200, 80, 255), (170, 126, 40, 255)]


def paper_pixel(wrapping, x, y):
    paper = wrapping["paper"]
    pattern = wrapping["pattern"]
    if pattern == "dots" and (x % 4, y % 4) in ((1, 1), (3, 3)):
        return wrapping["dot"]
    if pattern == "flakes":
        cx, cy = x % 6, y % 6
        if (cx, cy) in ((2, 1), (1, 2), (2, 2), (3, 2), (2, 3)):
            return wrapping["dot"]
    if pattern == "stars":
        cx, cy = x % 7, (y + 3 * (x // 7)) % 7
        if (cx, cy) in ((3, 2), (2, 3), (3, 3), (4, 3), (3, 4)):
            return wrapping["dot"]
    if pattern == "sheen" and (x - y) % 8 == 0:
        return wrapping["dot"]
    return paper[0] if (x * 7 + y * 3) % 5 else paper[1]


def paint_face(image, wrapping, face, rect, ribbon_columns, ribbon_rows, edge):
    left, top, width, height = rect
    for y in range(height):
        for x in range(width):
            colour = paper_pixel(wrapping, left + x, top + y)
            if edge == "inside":
                colour = INSIDE[0] if (x + y) % 3 else INSIDE[1]
            elif x in ribbon_columns or y in ribbon_rows:
                ribbon = wrapping["ribbon"]
                colour = ribbon[1] if (x in ribbon_columns and x == max(ribbon_columns)) else ribbon[0]
            elif edge == "frame" and (y == 0 or y == height - 1 or x == 0 or x == width - 1):
                colour = wrapping["paper"][2]
            image.putpixel((left + x, top + y), colour)


def centre_band(size):
    middle = size // 2
    return {middle - 1, middle}


def chest(wrapping, width):
    """width 14: single chest; 15: one half of a double chest."""
    image = new(64, 64)
    lid = chest_faces(0, 0, width, 5, 14)
    body = chest_faces(0, 19, width, 10, 14)
    for name, rect in lid.items():
        _, _, w, h = rect
        columns = centre_band(w) if name in ("top", "north", "south") else set()
        rows = centre_band(h) if name == "top" else set()
        if name in ("west", "east"):
            columns = centre_band(w)
        edge = "inside" if name == "bottom" else "frame"
        paint_face(image, wrapping, name, rect, columns, rows, edge)
    for name, rect in body.items():
        _, _, w, h = rect
        columns = centre_band(w) if name in ("north", "south", "west", "east", "bottom") else set()
        edge = "inside" if name == "top" else "frame"
        paint_face(image, wrapping, name, rect, columns, set(), edge)
    lock_width = 2 if width == 14 else 1
    for name, (x0, y0, w, h) in box_faces(0, 0, lock_width, 4, 1).items():
        for y in range(h):
            for x in range(w):
                image.putpixel((x0 + x, y0 + y), CLASP[0] if (x + y) % 2 == 0 else CLASP[1])
    return image


# --- Scarves ------------------------------------------------------------------------------------

KNIT = [(255, 255, 255, 255), (222, 222, 222, 255), (176, 176, 176, 255)]
GOLEM_RED = [(200, 40, 44, 255), (160, 28, 34, 255), (120, 20, 26, 255)]
GOLEM_STRIPE = (236, 236, 228, 255)


def knit(x, y, palette):
    """Knitted look: rows of 'V' stitches, darker between them."""
    return palette[2] if (x + y) % 4 == 3 else palette[1] if (x + y) % 2 else palette[0]


def wolf_scarf():
    image = new(64, 32)
    # Band round the front of the upper body (box at 21,0; 8x6x7, side rows start at y 7).
    for y in range(7, 10):
        for x in range(21, 51):
            image.putpixel((x, y), knit(x, y, KNIT))
    # Ring on the end cap, two pixels wide.
    for y in range(0, 7):
        for x in range(28, 36):
            if x < 30 or x > 33 or y < 2 or y > 4:
                image.putpixel((x, y), knit(x, y, KNIT))
    return image


def cat_scarf():
    image = new(64, 32)
    # Band round the neck end of the body (box at 20,0; 4x16x6, side rows start at y 6).
    for y in range(6, 9):
        for x in range(20, 40):
            image.putpixel((x, y), knit(x, y, KNIT))
    return image


def golem_scarf():
    image = new(128, 128)
    faces = box_faces(0, 40, 18, 12, 11)
    stripe_rows = {1}
    for name in ("west", "north", "east", "south"):
        x0, y0, w, _ = faces[name]
        for y in range(3):
            for x in range(w):
                colour = GOLEM_STRIPE if y in stripe_rows else knit(x0 + x, y, GOLEM_RED)
                image.putpixel((x0 + x, y0 + y), colour)
    # Draped over the shoulders: a frame on the top face around the neck.
    x0, y0, w, h = faces["top"]
    for y in range(h):
        for x in range(w):
            if x < 4 or x >= w - 4 or y < 2 or y >= h - 2:
                image.putpixel((x0 + x, y0 + y), knit(x0 + x, y0 + y, GOLEM_RED))
    # Tail hanging down the chest, fringed.
    x0, y0, w, _ = faces["north"]
    for y in range(3, 9):
        for x in range(12, 15):
            colour = GOLEM_STRIPE if y in (5, 7) else knit(x0 + x, y, GOLEM_RED)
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


def velvet(name, x, y, w, h):
    if name == "top":
        return VELVET[0]
    if name == "bottom":
        return VELVET[2]
    return VELVET[1] if (x + 2 * y) % 5 == 0 else VELVET[0] if y < h - 1 else VELVET[1]


def fur(name, x, y, w, h):
    return FUR[2] if (x * 5 + y * 3) % 7 == 0 else FUR[1] if (x + y) % 3 == 0 else FUR[0]


def santa_hat():
    image = new(64, 64)
    # Cap (8x4x8): velvet, the two bottom rows of the sides are the white fur band.
    fill_box(image, box_faces(0, 0, 8, 4, 8),
             lambda n, x, y, w, h: fur(n, x, y, w, h) if n in ("west", "north", "east", "south") and y >= h - 2
             else velvet(n, x, y, w, h))
    fill_box(image, box_faces(0, 16, 4, 4, 4), velvet)  # tip
    fill_box(image, box_faces(32, 0, 3, 3, 3), fur)  # pompom
    return image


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
                image.putpixel((x0 + x, y0 + y), fur("north", x, y, 8, 10))
    # Hat shell (vanilla's hood): cleared, then a fake beard below the nose, round the jaw and under
    # the chin. The nose (in front of the shell) stays vanilla.
    shell = box_faces(32, 0, 8, 10, 8)

    def beard(name, x, y, w, h):
        if name == "north":
            return fur(name, x, y, w, h) if y >= 8 else CLEAR
        if name == "west":
            return fur(name, x, y, w, h) if y >= 8 and x >= w - 3 else CLEAR
        if name == "east":
            return fur(name, x, y, w, h) if y >= 8 and x <= 2 else CLEAR
        if name == "bottom":
            return fur(name, x, y, w, h)  # only its front shows below the jaw
        return CLEAR
    fill_box(image, shell, beard)
    # The beard's tip falls on the tunic, in the opening of the robe.
    body = box_faces(16, 20, 8, 12, 6)
    bx, by, _, _ = body["north"]
    for x, y in ((2, 0), (3, 0), (4, 0), (5, 0), (2, 1), (3, 1), (4, 1), (5, 1), (3, 2), (4, 2)):
        image.putpixel((bx + x, by + y), fur("north", x, y, 8, 12))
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
    return fur(name, x, y, w, h)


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


def reindeer():
    image = new(128, 64)
    # Snout: brown, a lighter muzzle and a dark nose at the front.
    fill_box(image, box_faces(0, 0, 4, 4, 9),
             lambda n, x, y, w, h: MUZZLE[0] if n == "north" else CREAM[1] if n == "bottom" else deer(n, x, y, w, h))
    put(image, box_faces(0, 0, 4, 4, 9), "north", 1, 0, MUZZLE[1])
    put(image, box_faces(0, 0, 4, 4, 9), "north", 2, 0, MUZZLE[1])
    # Neck and face: brown, darker mane at the back, a white bib down the front.
    neck = box_faces(0, 14, 8, 18, 6)

    def neck_pixel(name, x, y, w, h):
        if name == "north" and y >= 7:
            return CREAM[0] if (x + y) % 4 else CREAM[1]
        if name == "south":
            return DEER[3] if (x + y) % 3 == 0 else DEER[2]
        return deer(name, x, y, w, h)
    fill_box(image, neck, neck_pixel)
    for x in (1, 6):
        put(image, neck, "north", x, 2, HOOF[1])
    put(image, neck, "north", 1, 1, DEER[3])
    put(image, neck, "north", 6, 1, DEER[3])
    # Ears: brown outside, pale inside.
    fill_box(image, box_faces(17, 0, 3, 3, 2),
             lambda n, x, y, w, h: CREAM[2] if n == "north" else deer(n, x, y, w, h))
    # Body: brown, darker along the back, cream belly, white rump patch.
    body = box_faces(29, 0, 12, 18, 10)

    def body_pixel(name, x, y, w, h):
        if name == "north":
            return CREAM[1] if (x + y) % 5 else CREAM[2]
        if name == "bottom":
            return CREAM[0] if 2 <= x <= 9 and y >= 2 else deer(name, x, y, w, h)
        if name == "south":
            return DEER[2] if (x + y) % 4 else DEER[3]
        if name == "west" and x <= 1 or name == "east" and x >= w - 2:
            return DEER[2]
        if name == "west" and x >= w - 2 or name == "east" and x <= 1:
            return CREAM[2]
        return deer(name, x, y, w, h)
    fill_box(image, body, body_pixel)
    # Legs: brown, darker towards the dark hooves.
    fill_box(image, box_faces(29, 29, 4, 14, 4),
             lambda n, x, y, w, h: HOOF[0] if n == "bottom" or y >= h - 2 else DEER[2] if y >= h - 5 else deer(n, x, y, w, h))
    # Chests (never shown on trader llamas, kept for completeness): plain wood.
    for v in (28, 41):
        fill_box(image, box_faces(45, v, 8, 8, 3), lambda n, x, y, w, h: WOOD[(x + y) % 3])
    return image


def reindeer_harness():
    """Drawn on vanilla's llama decor model (the trader carpet's shell): a red halter, a red
    collar with gold bells and a red saddle cloth with gold edges over the back."""
    image = new(128, 64)
    # Halter strap round the snout, halfway along it.
    snout = box_faces(0, 0, 4, 4, 9)

    def halter(name, x, y, w, h):
        if name in ("west", "east"):
            return VELVET[1] if x in (4, 5) else CLEAR
        if name in ("top", "bottom"):
            return VELVET[0] if y in (3, 4) else CLEAR
        return CLEAR
    fill_box(image, snout, halter)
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

    def cloth(name, x, y, w, h):
        if not 3 <= y <= h - 4:
            return CLEAR
        edge = y in (3, h - 4)
        if name == "south":
            return GOLD[1] if edge else VELVET[0] if (x + y) % 6 else VELVET[1]
        side = x if name == "west" else w - 1 - x if name == "east" else None
        if side is None or side > 3:
            return CLEAR
        return GOLD[1] if edge or side == 3 else VELVET[0] if (x + y) % 6 else VELVET[1]
    fill_box(image, body, cloth)
    return image


def reindeer_antlers():
    """ReindeerLayer: every antler box samples the antler patch at 0,0; bell box 2x2x2 at 0,16;
    nose box 2x2x2 at 16,16."""
    image = new(32, 32)
    for y in range(16):
        for x in range(16):
            image.putpixel((x, y), ANTLER[2] if (x * 5 + y * 3) % 7 == 0 else ANTLER[1] if (x + y) % 3 == 0 else ANTLER[0])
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


def goat_reindeer():
    """GoatReindeerLayer (64x32): antler patch at 0,0 (every antler box samples it), bell
    2x2x1.5 at 0,16, nose 3x3x3 at 16,16, collar ring (11x2x11 box round the front of the body)
    at 16,0."""
    image = new(64, 32)
    for y in range(16):
        for x in range(16):
            image.putpixel((x, y), ANTLER[2] if (x * 5 + y * 3) % 7 == 0 else ANTLER[1] if (x + y) % 3 == 0 else ANTLER[0])
    fill_box(image, box_faces(0, 16, 2, 2, 2), gold_bell)
    # Nose: red on every face. Its "top" (the face box's front after GoatModel's tilt) is the face
    # seen head-on and carries the shine; sides a shade darker, the hidden bottom darkest.
    fill_box(image, box_faces(16, 16, 3, 3, 3),
             lambda n, x, y, w, h: NOSE_SHINE if n == "top" and x == 0 and y == 0
             else NOSE_SIDE if n in ("west", "east") else NOSE_DARK if n == "bottom" else NOSE_RED)
    # Collar: red velvet, a gold stud every fourth pixel along its sides.
    fill_box(image, box_faces(16, 0, 11, 2, 11),
             lambda n, x, y, w, h: GOLD[1] if n in SIDES and y == 1 and x % 4 == 2
             else VELVET[1] if n in SIDES and y == 0 else VELVET[0])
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
# Row kinds: rib (edge stitches), line (plain contrast row), zig/zag (two rows of little peaks),
# plain (base colour), motif (snowflakes and trees, three rows).
VILLAGER_ROWS = ["rib", "line", "zig", "zag", "plain", "motif0", "motif1", "motif2", "plain",
                 "zag", "zig", "rib"]
CREEPER_ROWS = VILLAGER_ROWS
SHEEP_ROWS = ["rib", "line", "plain", "plain", "zig", "zag", "plain", "motif0", "motif1", "motif2",
              "plain", "zag", "zig", "plain", "line", "rib"]


def sweater_pixel(kind, x, y, base, accent, contrast):
    """One stitch: base knit, accent (second colour) and contrast (white) motifs. x runs round
    the body, y down it (only used for the knit shading)."""
    if kind == "rib":
        return accent[1] if x % 2 else accent[0]
    if kind == "line":
        return contrast[0] if x % 2 else contrast[1]
    if kind == "zig":
        return contrast[0] if x % 4 == 1 else knit(x, y, base)
    if kind == "zag":
        return contrast[0] if x % 4 != 3 and x % 2 == 0 else knit(x, y, base)
    if kind.startswith("motif"):
        row = int(kind[-1])
        column = x % 8
        if column in (3, 7):
            return knit(x, y, base)
        if column < 3:
            return contrast[0] if SNOWFLAKE[row][column] == "x" else knit(x, y, base)
        key = TREE[row][column - 4]
        return accent[0] if key == "g" else TRUNK if key == "t" else knit(x, y, base)
    return knit(x, y, base)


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
                image.putpixel((x0 + x, y0 + y), knit(x0 + x, y0 + y, base))


# Villager sweaters (generic and per profession): flat wool with a faint knit rib, ribbed collar,
# cuffs and hem, one tidy band of small diamonds in a colour only a little off the wool, and two
# thin stripes round each sleeve (the sleeves are what the crossed arms show from the front).
CREAM = (240, 230, 204)
KNIT_RIB = 0.94  # every other column a shade darker: reads as knitting up close, flat from afar
TRIM_RIB = 0.86  # ribbed collar, cuffs and hem: every other column of the trim this much darker
MOTIF_MIX = 0.38  # how far the band colour moves from the wool towards cream or the trim
LIGHT_BASE = 150  # wool luminance above which the band goes darker (towards the trim)
DIAMOND = (".x.", "x.x", ".x.")
DIAMOND_PERIOD = 4


def mix(rgb, other, amount):
    return tuple(round(a + (b - a) * amount) for a, b in zip(rgb, other))


def luminance(rgb):
    return 0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2]


def calm_palette(base_rgb, trim_rgb):
    """Wool, its rib shade, trim and trim rib (collar, cuffs, hem) and band colour, all opaque."""
    target = trim_rgb if luminance(base_rgb) > LIGHT_BASE else CREAM
    return {
        "base": tuple(base_rgb) + (255,),
        "rib": mix(base_rgb, (0, 0, 0), 1 - KNIT_RIB) + (255,),
        "trim": tuple(trim_rgb) + (255,),
        "trim_rib": mix(trim_rgb, (0, 0, 0), 1 - TRIM_RIB) + (255,),
        "motif": mix(base_rgb, target, MOTIF_MIX) + (255,),
    }


def calm_knit(x, palette):
    return palette["rib"] if x % 2 else palette["base"]


def ribbing(x, palette):
    return palette["trim_rib"] if x % 2 else palette["trim"]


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


SLEEVE_STRIPES = {2: "line", 4: "line"}  # diamonds this small read as a checkerboard


def calm_arms(image, palette):
    """Sleeves (44,22; 4x8x4): two thin stripes and a ribbed cuff on the last two rows.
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


def villager_sweater():
    """Drawn over the villager's biome clothes for unemployed villagers (VillagerModel UVs, see
    santa_trader): the jacket shell (0,38; 8x20x6) down to the waist and the arms (sleeves 44,22
    4x8x4, crossed forearms 40,38 8x4x4) with green ribbed cuffs; the hands stay bare."""
    image = new(64, 64)
    palette = calm_palette(VILLAGER_WOOL_RED, VILLAGER_WOOL_GREEN)
    calm_jacket(image, VILLAGER_JACKET_ROWS, VILLAGER_BAND_TOP, palette)
    calm_arms(image, palette)
    return image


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
    image.alpha_composite(read_vanilla(minecraft_jar, VANILLA_PROFESSION.format(profession)))
    return image


def creeper_sweater():
    """Over the creeper's body only (CreeperModel body 16,16; 8x12x4): green knit with red and
    white bands. The head and its face stay vanilla."""
    image = new(64, 32)
    sweater_face(image, box_faces(16, 16, 8, 12, 4), CREEPER_ROWS, SWEATER_GREEN, SWEATER_RED, SWEATER_WHITE)
    return image


def sheep_sweater():
    """Replaces the white sheep's wool (SheepFurModel UVs, 64x32): body 28,8 (8x16x6, turned 90
    degrees so its rows run from the neck to the tail) knitted in rings round the body, red legs
    (0,16; 4x6x4) with white cuffs, and a white woolly head (0,0; 6x6x6)."""
    image = new(64, 32)
    sweater_face(image, box_faces(28, 8, 8, 16, 6), SHEEP_ROWS, SWEATER_RED, SWEATER_GREEN, SWEATER_WHITE)
    fill_box(image, box_faces(0, 16, 4, 6, 4),
             lambda n, x, y, w, h: (SWEATER_WHITE[0] if (x + y) % 2 else SWEATER_WHITE[1])
             if n in SIDES and y == h - 1 else knit(x, y, SWEATER_RED))
    fill_box(image, box_faces(0, 0, 6, 6, 6), lambda n, x, y, w, h: knit(x, y, WOOL_WHITE))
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


def main():
    minecraft_jar = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_MINECRAFT_JAR
    save(snow_cap_top(), BLOCK, "snow_cap_top")
    save(snow_cap_side(), BLOCK, "snow_cap_side")
    for seed, species in enumerate(LEAF_SPECIES):
        leaf = read_vanilla(minecraft_jar, VANILLA_LEAVES.format(species))
        save(snowy_leaves_top(leaf), BLOCK, f"snowy_{species}")
        save(snowy_leaves_side(leaf, 100 + seed), BLOCK, f"snowy_{species}_side")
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
    for name, wrapping in WRAPPINGS.items():
        save(chest(wrapping, 14), CHEST, name)
        save(chest(wrapping, 15), CHEST, f"{name}_left")
        save(chest(wrapping, 15), CHEST, f"{name}_right")
    save(wolf_scarf(), SCARF, "wolf")
    save(cat_scarf(), SCARF, "cat")
    save(golem_scarf(), SCARF, "iron_golem")
    save(frost_edge(), BLOCK, "frost_edge")
    for layout in range(LIGHT_LAYOUTS):
        file_name = f"garland_{layout + 1}"
        save(garland(layout), BLOCK, file_name)
        (BLOCK / f"{file_name}.png.mcmeta").write_text(json.dumps(lights_meta(), indent=2) + "\n")
    save(snow_golem_dress(), ENTITY / "snow_golem", "christmas")
    save(santa_hat(), ENTITY, "santa_hat")
    save(santa_trader(minecraft_jar), ENTITY / "santa", "santa_trader")
    save(reindeer(), ENTITY / "santa", "reindeer")
    save(reindeer_antlers(), ENTITY / "santa", "reindeer_antlers")
    save(reindeer_harness(), ENTITY / "equipment/llama_body", "reindeer_harness")
    save(goat_reindeer(), ENTITY / "santa", "goat_reindeer")
    save(horse_bells(), ENTITY, "horse_bells")
    save(villager_sweater(), ENTITY / "sweater", "villager")
    for profession in PROFESSIONS:
        save(profession_sweater(profession, minecraft_jar), ENTITY / "sweater/villager", profession)
    save(creeper_sweater(), ENTITY / "sweater", "creeper")
    save(sheep_sweater(), ENTITY / "sweater", "sheep")
    save(gingerbread_man(), ITEM, "gingerbread_man")
    save(christmas_pudding(), ITEM, "christmas_pudding")
    save(yule_log_item(), ITEM, "yule_log")
    save(yule_log_side(), BLOCK, "yule_log_side")
    save(yule_log_end(), BLOCK, "yule_log_end")
    save(yule_log_top(), BLOCK, "yule_log_top")
    save(yule_log_bottom(), BLOCK, "yule_log_bottom")
    save(poinsettia(), BLOCK, "poinsettia")
    save(sky_sleigh(), ASSETS / "textures/environment", "santa_sleigh")


if __name__ == "__main__":
    main()
