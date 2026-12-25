"""Writes a data pack that turns a normal (cheats on) world into a Festive Seasons test world.

Usage: python3 tools/make_test_world.py <world folder>

On the first load of the world it builds every zone next to spawn by itself (a scoreboard flag
keeps it from building twice); on every load it posts a clickable menu in chat (/function
fiestas:menu shows it again): a guided tour, dates, and teleports to each zone. Dates use the mod's
test command (/festive day, TestDayCommand: needs -Dfestiveseasons.testCommands=true) and only
change the holiday while the mod's "Holiday" setting is "By date".

The layout copies the showcase GameTest (ShowcaseClientGameTest, superflat ground y -60), moved by
OFFSET onto a flattened strip of the real world. Dev tool only: never shipped in the jar.
"""

import json
import pathlib
import sys

NAMESPACE = "fiestas"
DATA_PACK_FORMAT = 129  # Minecraft 26.4 (version.json pack_version.data_major)

SHOWCASE_GROUND = -60
GROUND = 80  # standing level in the real world; the grass floor is one block lower
OFFSET = (0, GROUND - SHOWCASE_GROUND, 60)  # z +60 keeps the world spawn (-16, 79, 16) untouched

# Flattened strip, in showcase coordinates (x -40..200, z -12..42), filled in 16-wide slices.
STRIP_X = (-40, 200)
STRIP_Z = (-12, 42)
STRIP_DEPTH = 6  # dirt under the grass, covering caves and water at the edges
STRIP_HEIGHT = 36  # air above the floor, clearing hills and trees
SLICE = 16
# Climate comparison zone (showcase coordinates): a plains half and a desert half side by side,
# the same things on each. The halves meet on a biome cell edge (multiples of 4).
CLIMATE_X = (208, 239)
CLIMATE_SPLIT = 224
CLIMATE_Z = (-8, 23)
CLIMATE_SIDES = [(208, "minecraft:plains"), (224, "minecraft:desert")]

# This week's fixes, side by side (showcase coordinates), one row per rule; built once like the
# climate zone.
NEWS_X = (248, 287)
NEWS_Z = (-8, 23)
ROOF = (276, 4, 284, 10)  # x1, z1, x2, z2 of the plants a glass roof is put over and taken from
ROOF_HEIGHT = 4

# SantaFlight: day 8 is a Santa night with a full moon; the crossing starts at 16380 and lasts
# 240 ticks. The scripts set the time 3 s before it and let time run, so the whole crossing shows.
SANTA_LEAD_IN = 8 * 24_000 + 16_380 - 60
FLIGHT = ["gamerule advance_time true", f"time set {SANTA_LEAD_IN}"]


def at(x, y, z):
    ox, oy, oz = OFFSET
    return f"{fmt(x + ox)} {fmt(y + oy)} {fmt(z + oz)}"


def fmt(value):
    return str(int(value)) if float(value).is_integer() else str(value)


def view(x, y, z, yaw, pitch):
    return f"tp @s {at(x, y, z)} {fmt(yaw)} {fmt(pitch)}"


G = SHOWCASE_GROUND


def build_commands():
    commands = []
    add = commands.append

    def setblock(x, y, z, block):
        add(f"setblock {at(x, y, z)} minecraft:{block}")

    def fill(x1, y1, z1, x2, y2, z2, block):
        add(f"fill {at(x1, y1, z1)} {at(x2, y2, z2)} minecraft:{block}")

    def summon(kind, x, z, extra=""):
        add(f"summon minecraft:{kind} {at(x, G, z)} {{NoAI:1b,PersistenceRequired:1b,"
            f"Rotation:[180f,0f]{extra}}}")

    def villager(profession, biome, level=2):
        return (f',VillagerData:{{profession:"minecraft:{profession}",'
                f'type:"minecraft:{biome}",level:{level}}}')

    # Flatten the strip.
    for x in range(STRIP_X[0], STRIP_X[1] + 1, SLICE):
        x2 = min(x + SLICE - 1, STRIP_X[1])
        fill(x, G - 1 - STRIP_DEPTH, STRIP_Z[0], x2, G - 2, STRIP_Z[1], "dirt")
        fill(x, G - 1, STRIP_Z[0], x2, G - 1, STRIP_Z[1], "grass_block")
        fill(x, G, STRIP_Z[0], x2, G + STRIP_HEIGHT, STRIP_Z[1], "air")

    # Trees (decorated at Christmas, cobwebs at Halloween).
    for feature, x, z in [("spruce", -9, 10), ("oak", -2, 14), ("birch", 5, 11),
                          ("fancy_oak", 12, 16), ("dark_oak", -16, 18), ("cherry", 19, 12),
                          ("pine", -4, 24), ("acacia", 8, 26)]:
        add(f"place feature minecraft:{feature} {at(x, G, z)}")

    # Doors (wreaths) and chests (wrappings).
    for x, door, hinge, open_ in [(-7, "oak_door", "left", "false"),
                                  (-5, "spruce_door", "left", "false"),
                                  (-3, "birch_door", "right", "true"),
                                  (-1, "dark_oak_door", "left", "false")]:
        state = f"[facing=north,hinge={hinge},open={open_},half="
        setblock(x, G, 1, f"{door}{state}lower]")
        setblock(x, G + 1, 1, f"{door}{state}upper]")
    setblock(1, G, 1, "chest[facing=north,type=single]")
    setblock(3, G, 1, "chest[facing=north,type=left]")
    setblock(4, G, 1, "chest[facing=north,type=right]")
    setblock(6, G, 1, "trapped_chest[facing=north,type=single]")
    setblock(1, G, 3, "chest[facing=north,type=single]")
    spots = [2, 8, -7, 8, -8, 7, -12, 8, -2, 7, -9, 7, -9, 8, -12, 7, -8, 8, -1, 8, 4, 8,
             -11, 8, -10, 7]
    for index in range(0, len(spots), 2):
        setblock(spots[index], G, spots[index + 1], "chest[facing=north,type=single]")

    # Pets with scarves (tamed by whoever runs the function).
    summon("iron_golem", 9, 3)
    summon("wolf", 6.5, 3)
    summon("cat", 7.5, 0, ',variant:"red"')
    pets = f"x={fmt(OFFSET[0])},y={fmt(G + OFFSET[1])},z={fmt(OFFSET[2] - 1)},dx=12,dy=3,dz=6"
    for kind in ("wolf", "cat"):
        add(f"execute as @e[type={kind},{pets}] run "
            "data modify entity @s Owner set from entity @p UUID")

    # Winter street: glass, panes, fences, walls, stairs, slabs, lights, townsfolk, reindeer.
    fill(16, G, 0, 18, G + 2, 0, "glass")
    fill(19, G, 0, 19, G + 2, 0, "red_stained_glass")
    fill(20, G, 0, 21, G + 2, 0, "light_blue_stained_glass")
    panes = ["glass_pane[east=true]", "red_stained_glass_pane[east=true,west=true]",
             "glass_pane[east=true,west=true]", "lime_stained_glass_pane[east=true,west=true]",
             "glass_pane[west=true,south=true]"]
    for index, pane in enumerate(panes):
        for y in (G, G + 1):
            setblock(23 + index, y, 0, pane)
            if index == len(panes) - 1:
                setblock(27, y, 1, "glass_pane[north=true]")
    setblock(29, G, 0, "glass_pane")
    for x in range(16, 21):
        sides = "[east=true]" if x == 16 else "[west=true]" if x == 20 else "[east=true,west=true]"
        setblock(x, G, 4, "oak_fence" + sides)
        wall = ("[up=true,east=low]" if x == 16 else "[up=true,west=low]" if x == 20
                else "[up=false,east=low,west=low]")
        setblock(x, G, 6, "cobblestone_wall" + wall)
    setblock(16, G, 8, "oak_stairs[facing=south]")
    setblock(17, G, 8, "oak_stairs[facing=south]")
    setblock(18, G, 8, "stone_brick_stairs[facing=east]")
    setblock(19, G, 8, "oak_stairs[facing=north,half=top]")
    setblock(20, G, 8, "stone_slab[type=bottom]")
    setblock(21, G, 8, "spruce_slab[type=top]")
    setblock(18, G, 2, "torch")
    setblock(22, G, 5, "lantern")
    setblock(26, G, 2, "lantern")
    setblock(31, G, 2, "torch")
    summon("snow_golem", 24.5, 5.5)
    summon("villager", 27.5, 5.5, villager("farmer", "plains"))
    summon("villager", 26, 7.5, villager("librarian", "snow", 3))
    setblock(30, G + 3, 5, "stone_slab[type=bottom]")
    summon("zombie_villager", 30.5, 5.5, villager("fisherman", "taiga", 1))
    summon("villager", 29, 9.5, villager("fisherman", "plains", 1))
    summon("wandering_trader", 32.5, 6.5)
    summon("trader_llama", 35.5, 6.5)
    summon("trader_llama", 38, 6.5)

    # Hut: snow outside only.
    roof = G + 4
    fill(-31, G, -1, -25, roof - 1, 5, "oak_planks")
    fill(-30, G, 0, -26, roof - 1, 4, "air")
    fill(-31, roof, -1, -25, roof, 5, "oak_planks")
    fill(-29, G, -1, -27, G + 2, -1, "air")
    for z in (2, -5):
        setblock(-30, G, z, "oak_stairs[facing=east]")
        setblock(-29, G, z, "oak_fence")
        setblock(-28, G, z, "oak_slab[type=bottom]")
        setblock(-27, G, z, "cobblestone_wall")
        setblock(-26, G, z, "oak_leaves[persistent=true]")

    # Yard: garlands on fences and eaves, lanterns, a bell.
    for x in range(44, 51):
        sides = ("[east=true]" if x == 44 else "[west=true,south=true]" if x == 50
                 else "[east=true,west=true]")
        setblock(x, G, 2, "oak_fence" + sides)
    setblock(50, G, 3, "oak_fence[north=true]")
    fill(45, G, 6, 51, G + 2, 6, "spruce_planks")
    fill(45, G + 3, 6, 51, G + 3, 6, "spruce_stairs[facing=north]")
    fill(45, G + 2, 7, 51, G + 2, 7, "spruce_stairs[facing=north]")
    fill(53, G + 2, 6, 55, G + 2, 6, "stone_brick_stairs[facing=north,half=top]")
    setblock(44, G + 1, 2, "lantern")
    setblock(48, G + 1, 7, "lantern[hanging=true]")
    setblock(46, G, 4, "soul_lantern")
    setblock(48, G, 4, "bell[attachment=floor,facing=north]")

    # Menagerie: goats, sheep, villagers, creepers, hatted monsters, horses.
    summon("goat", 61.5, 5.5)
    summon("goat", 64.5, 5.5, ",HasLeftHorn:0b")
    summon("sheep", 68.5, 5.5, ",Color:0b")
    summon("sheep", 70.5, 5.5, ",Color:14b")
    summon("sheep", 72.5, 5.5, ",Color:0b,Sheared:1b")
    summon("villager", 75.5, 5.5, villager("farmer", "plains"))
    summon("villager", 77.5, 5.5, villager("librarian", "snow"))
    summon("villager", 79.5, 5.5, villager("nitwit", "desert"))
    summon("creeper", 82.5, 5.5)
    summon("creeper", 84.5, 5.5, ",powered:1b")
    for index, monster in enumerate(["zombie", "husk", "drowned", "skeleton", "stray",
                                     "wither_skeleton"]):
        x = 61.5 + index * 1.5
        setblock(int(x // 1), G + 4, 12, "stone_slab[type=bottom]")
        summon(monster, x, 12.5)
    setblock(71, G + 4, 12, "stone_slab[type=bottom]")
    summon("zombie", 71.5, 12.5, ',equipment:{head:{id:"minecraft:iron_helmet",count:1}}')
    summon("horse", 75.5, 12.5, ",Tame:1b,Variant:2")
    summon("horse", 78.5, 12.5, ',Tame:1b,Variant:0,equipment:{saddle:{id:"minecraft:saddle",'
           'count:1},body:{id:"minecraft:diamond_horse_armor",count:1}}')
    summon("donkey", 81.5, 12.5, ",Tame:1b")
    summon("mule", 84.5, 12.5, ",Tame:1b")

    # Pantry: cakes, poppies, item frames with festive food, a golem.
    fill(92, G, 4, 99, G + 2, 4, "spruce_planks")
    commands.extend(pantry_frames())
    setblock(93, G, 1, "cake")
    setblock(95, G, 1, "cake[bites=3]")
    setblock(97, G, 1, "poppy")
    setblock(99, G, 1, "potted_poppy")
    summon("iron_golem", 102.5, 3.5)

    # Northern lights only show over snow: a snowy patch.
    add(f"fillbiome {at(112, G - 4, -8)} {at(127, G + 11, 7)} minecraft:snowy_plains")

    # Halloween: pumpkin wall (every face), fences with webs, one villager per costume.
    fill(137, G, 6, 146, G, 6, "carved_pumpkin[facing=north]")
    fill(137, G + 1, 6, 146, G + 1, 6, "jack_o_lantern[facing=north]")
    fill(150, G, 6, 159, G, 6, "oak_fence")
    fill(159, G, 7, 159, G, 10, "oak_fence")
    fill(150, G, 7, 150, G, 10, "spruce_fence")
    professions = ["librarian", "cartographer", "cleric", "farmer", "shepherd", "butcher",
                   "armorer", "weaponsmith", "toolsmith", "mason", "fisherman", "fletcher",
                   "leatherworker", "nitwit"]
    for index, profession in enumerate(professions):
        summon("villager", 162.5 + index * 2.0, 5.5, villager(profession, "plains"))
    return commands


def climate_commands():
    """Plains (cold enough for the mod's snow) next to desert (warm: no snow, no frost), the same
    trees, grass, plants, glass, fences and roof on both halves."""
    commands = []
    add = commands.append

    def setblock(x, y, z, block):
        add(f"setblock {at(x, y, z)} minecraft:{block}")

    def fill(x1, y1, z1, x2, y2, z2, block):
        add(f"fill {at(x1, y1, z1)} {at(x2, y2, z2)} minecraft:{block}")

    (x1, x2), (z1, z2) = CLIMATE_X, CLIMATE_Z
    fill(x1, G - 1 - STRIP_DEPTH, z1, x2, G - 2, z2, "dirt")
    fill(x1, G - 1, z1, x2, G - 1, z2, "grass_block")
    for x0, _ in CLIMATE_SIDES:  # one half per fill: /fill stops at 32768 blocks
        fill(x0, G, z1, x0 + 15, G + STRIP_HEIGHT, z2, "air")
    for x0, biome in CLIMATE_SIDES:
        add(f"fillbiome {at(x0, G - 8, z1)} {at(x0 + 15, G + STRIP_HEIGHT, z2)} {biome}")
        add(f"place feature minecraft:oak {at(x0 + 4, G, 15)}")
        add(f"place feature minecraft:spruce {at(x0 + 11, G, 17)}")
        fill(x0 + 3, G, 5, x0 + 6, G + 2, 5, "glass")
        fill(x0 + 9, G, 5, x0 + 12, G + 1, 5, "glass_pane")
        fill(x0 + 3, G, 9, x0 + 6, G, 9, "oak_planks")
        fill(x0 + 3, G + 1, 9, x0 + 6, G + 1, 9, "oak_stairs[facing=south]")
        fill(x0 + 9, G, 9, x0 + 12, G, 9, "oak_fence")
        setblock(x0 + 14, G, 9, "stone_slab[type=bottom]")
        for x in range(x0 + 2, x0 + 14):
            plant = ["short_grass", "fern", "short_grass", "tall_grass"][x % 4]
            if plant == "tall_grass":
                setblock(x, G, 1, "tall_grass[half=lower]")
                setblock(x, G + 1, 1, "tall_grass[half=upper]")
            else:
                setblock(x, G, 1, plant)
    return commands


def news_commands():
    """Rows, north to south: blocks lying on their side, blocks that stay bare, rims and carpets;
    to the east, plants for the glass roof and a pond."""
    commands = []
    add = commands.append

    def fill(x1, y1, z1, x2, y2, z2, block):
        add(f"fill {at(x1, y1, z1)} {at(x2, y2, z2)} minecraft:{block}")

    def row(z, blocks):
        for index, block in enumerate(blocks):
            add(f"setblock {at(249 + index * 2, G, z)} minecraft:{block}")

    (x1, x2), (z1, z2) = NEWS_X, NEWS_Z
    for x in range(x1, x2 + 1, SLICE):
        end = min(x + SLICE - 1, x2)
        fill(x, G - 1 - STRIP_DEPTH, z1, end, G - 2, z2, "dirt")
        fill(x, G - 1, z1, end, G - 1, z2, "grass_block")
        fill(x, G, z1, end, G + STRIP_HEIGHT, z2, "air")
    row(2, ["hay_block[axis=y]", "hay_block[axis=x]", "hay_block[axis=z]", "oak_log[axis=y]",
            "oak_log[axis=x]", "oak_log[axis=z]", "birch_log[axis=x]", "barrel[facing=up]",
            "barrel[facing=north]", "piston[facing=west]", "basalt[axis=x]", "deepslate[axis=x]"])
    row(12, ["redstone_lamp", "daylight_detector", "repeater", "comparator", "rail",
             "redstone_wire", "sculk_sensor", "copper_bulb", "lectern", "glowstone",
             "sea_lantern", "sticky_piston[facing=up]"])
    row(19, ["hopper", "composter", "cauldron", "water_cauldron[level=3]", "oak_fence_gate",
             "oak_fence", "red_carpet", "blue_carpet", "oak_trapdoor", "stone_slab[type=bottom]",
             "carved_pumpkin[facing=north]", "glass"])
    rx1, rz1, rx2, rz2 = ROOF
    for x in range(rx1, rx2 + 1):
        for z in range(rz1, rz2 + 1, 2):
            add(f"setblock {at(x, G, z)} minecraft:{'fern' if (x + z) % 3 else 'short_grass'}")
    fill(rx1, G - 4, 14, rx2, G - 4, 20, "sand")
    fill(rx1, G - 3, 14, rx2, G - 1, 20, "water")
    return commands


def roof(block):
    x1, z1, x2, z2 = ROOF
    y = G + ROOF_HEIGHT
    return [f"fill {at(x1, y, z1)} {at(x2, y, z2)} minecraft:{block}"]


# Evening of a full moon that BloodMoonNights makes red (HalloweenHomesClientGameTest finds it the
# same way: the first multiple of 8 nights that is).
BLOOD_MOON_TIME = 15_000


# Mobs of the costume parade: MobCostumes picks by unique id, and these two ids hash to a pumpkin
# and to the knife (CloseUpsClientGameTest finds them the same way).
KNIFED = ["zombie", "skeleton", "drowned", "husk", "stray", "wither_skeleton"]
PUMPKINED = KNIFED + ["piglin", "enderman", "creeper"]
PUMPKIN_HASH = 0
KNIFE_HASH = 4


def creature_commands():
    """Run on every visit, once the player's chunks are there. The fixed ids make the game refuse a
    second copy of a mob that is still there. The first line clears the parade of an older pack."""
    commands = ["kill @e[tag=fiestas_disfraz]"]

    def summon(mob, x, z, number, costume):
        commands.append(
            f"summon minecraft:{mob} {at(x, G, z)} "
            f"{{NoAI:1b,Silent:1b,PersistenceRequired:1b,IsImmuneToZombification:1b,"
            f"Rotation:[180f,0f],Tags:[\"fiestas_desfile\"],"
            f"UUID:[I;{number},{number},0,{costume}]}}")

    for index, mob in enumerate(PUMPKINED):
        summon(mob, 163.5 + index * 3, 28.5, 101 + index, PUMPKIN_HASH)
    for index, mob in enumerate(KNIFED):
        summon(mob, 163.5 + index * 3, 33.5, 121 + index, KNIFE_HASH)
    summon("iron_golem", 191.5, 28.5, 141, PUMPKIN_HASH)
    return commands


def home_commands():
    """Halloween round the house: chests, doors and tamed pets (fixed ids, as the
    parade: a second copy is refused while the first is there)."""
    commands = []

    def block(x, y, z, name):
        commands.append(f"setblock {at(x, y, z)} minecraft:{name}")

    block(162, G, 40, "chest[facing=north]")
    block(164, G, 40, "chest[facing=north,type=left]")
    block(165, G, 40, "chest[facing=north,type=right]")
    block(167, G, 40, "trapped_chest[facing=north]")
    for x, wood in ((170, "oak"), (171, "spruce")):
        block(x, G, 40, f"{wood}_door[half=lower]")
        block(x, G + 1, 40, f"{wood}_door[half=upper]")
    for index, (x, pet, sitting) in enumerate(
            ((179, "wolf", 0), (181, "wolf", 1), (185, "cat", 0), (187, "cat", 1))):
        commands.append(
            f"summon minecraft:{pet} {at(x, G, 39.5)} {{NoAI:1b,Silent:1b,PersistenceRequired:1b,"
            f"Rotation:[45f,0f],Owner:[I;1,2,3,4],Sitting:{sitting}b,"
            f"UUID:[I;{171 + index},2,3,4]}}")
    # An eave for the paper garland and a hedge for the eyes.
    commands.append(f"fill {at(190, G + 3, 40)} {at(197, G + 3, 40)} minecraft:spruce_stairs[facing=south]")
    commands.append(f"fill {at(190, G, 41)} {at(197, G + 3, 41)} minecraft:spruce_planks")
    commands.append(f"fill {at(189, G, 12)} {at(199, G + 4, 12)} minecraft:oak_leaves[persistent=true]")
    return commands


def fence_commands():
    """A row of fences that others join from the sides, with a gate to open and close."""
    def fill(x1, z1, x2, z2, block):
        return f"fill {at(x1, G, z1)} {at(x2, G, z2)} minecraft:{block}"
    return [fill(144, 28, 156, 28, "oak_fence"), fill(147, 26, 147, 30, "oak_fence"),
            fill(150, 26, 150, 28, "oak_fence"),
            f"setblock {at(153, G, 28)} minecraft:oak_fence_gate[facing=south]"]


def pantry_frames():
    """Item frames on the pantry wall. 26.3 reads the frame's own block from block_pos
    (BlockAttachedEntity#readAdditionalSaveData); without it the frame logs an invalid position."""
    frames = []
    for index, item in enumerate(["cookie", "pumpkin_pie", "cake", "poppy"]):
        x, y, z = (int(value) for value in at(93 + index * 2, G + 1, 3).split())
        frames.append(f"summon minecraft:item_frame {x} {y} {z} {{Facing:2b,Fixed:1b,"
                      f"block_pos:[I;{x},{y},{z}],Item:{{id:\"minecraft:{item}\",count:1}}}}")
    return frames


# Teleports: (function path, label, command list). Views come from the showcase shots.
ZONES = {
    "navidad": [
        ("vista", "Vista general", [view(0, G + 6, -14, 0, 22)]),
        ("arboles", "Árboles decorados", [view(0, G + 8, -2, 0, 15)]),
        ("abeto", "Abeto de cerca", [view(-9, G + 5, 4, 0, 20)]),
        ("puertas", "Coronas en puertas y cofres", [view(-4, G + 1.5, -4, 0, 10)]),
        ("cristal", "Cristal escarchado", [view(20, G + 1.5, -4, 0, 12)]),
        ("tejados", "Nieve en tejados y vallas", [view(19, G + 4, 1, 0, 40)]),
        ("gente", "Gorros, muñeco de nieve y jerséis", [view(28, G + 2, 0, 0, 12)]),
        ("renos", "Renos del vendedor", [view(36.75, G + 0.8, 2, 0, 8)]),
        ("patio", "Guirnaldas, faroles y campana", [view(49, G + 2.5, 13, 180, 15)]),
        ("animales", "Cabras-reno, ovejas, monstruos, caballos",
         [view(72, G + 3, -4, 0, 10)]),
        ("comida", "Comida y flores de Navidad", [view(97, G + 1.5, -3, 0, 10)]),
        ("cabana", "Cabaña: nieve solo fuera", [view(-28, G + 2.5, -10, 0, 20)]),
        ("clima", "Clima: llanura (izquierda) junto a desierto (derecha)",
         [view(CLIMATE_SPLIT, G + 6, -10, 0, 22)]),
        ("clima_cerca", "Clima: cristal y vallas de cerca",
         [view(CLIMATE_SPLIT, G + 2, 0, 0, 12)]),
        ("aurora", "Aurora boreal (de noche)",
         ["time set 18000", view(120, G + 2, 0, 180, -25)]),
        ("santa", "Trineo de Papá Noel cruzando la luna (empieza en 3 s, dura 12 s)",
         FLIGHT + [view(50, G + 2, 0, -90, -67.5)]),
    ],
    "halloween": [
        ("vista", "Vista general", [view(0, G + 6, -14, 0, 22)]),
        ("arboles", "Árboles con telarañas", [view(0, G + 8, -2, 0, 15)]),
        ("calabazas", "Calabazas talladas", [view(141.5, G + 0.6, -2, 0, 8)]),
        ("vallas", "Telarañas en vallas", [view(154.5, G + 1, 1, 0, 15)]),
        ("disfraces", "Aldeanos disfrazados (delante)", [view(175.5, G + 1, -8, 0, 5)]),
        ("disfraces_detras", "Aldeanos disfrazados (detrás)",
         [view(175.5, G + 2, 19, 180, 8)]),
        ("criaturas", "Monstruos disfrazados y gólem con calabaza (al anochecer)",
         ["time set 13200", view(177, G + 2.5, 19, 0, 10),
          f"schedule function {NAMESPACE}:criaturas 40t"]),
        ("cofres", "Cofres ataúd y coronas",
         [view(168.5, G + 1.5, 35.5, 0, 18), f"schedule function {NAMESPACE}:hogar 40t"]),
        ("mascotas", "Perros esqueleto y gatos murciélago",
         [view(183, G + 1, 35.8, 0, 18), f"schedule function {NAMESPACE}:hogar 40t"]),
        ("vendedor", "El vendedor, de Parca, y sus llamas",
         ["time set 6000", view(36.75, G + 0.8, 2, 0, 8)]),
        ("aleros", "Guirnalda de papel en un alero",
         ["time set 6000", view(194, G + 1, 35, 0, -14),
          f"schedule function {NAMESPACE}:hogar 40t"]),
        ("ojos", "Ojos entre las hojas (de noche)",
         ["time set 18000", view(194.5, G + 0.5, -1, 0, -4),
          f"schedule function {NAMESPACE}:hogar 40t"]),
        ("luna", "Luna de sangre", [f"time set {BLOOD_MOON_TIME}", view(50, G + 2, 0, -90, -40)]),
        ("bruja", "Bruja cruzando la luna (empieza en 3 s, dura 12 s)",
         FLIGHT + [view(50, G + 2, 0, -90, -67.5)]),
        ("noche", "Noche: murciélagos y fantasma con los botones",
         ["time set 18000", view(141.5, G + 0.6, -2, 0, 8)]),
    ],
}

ZONES["novedades"] = [
    ("tumbados", "Bloques tumbados", [view(260, G + 2, -4, 0, 18)]),
    ("tecnicos", "Bloques que no se tapan", [view(260, G + 4, 6, 0, 32)]),
    ("bordes", "Tolvas, calderos y alfombras", [view(260, G + 4, 14, 0, 36)]),
    ("techo", "Techo de cristal", [view(280, G + 3, -2, 0, 22)]),
    ("estanque", "Fondo del agua", [view(280, G + 4, 11, 0, 45)]),
    ("vallas", "Vallas unidas y puerta de valla",
     [view(150, G + 1.5, 23, 0, 20), f"schedule function {NAMESPACE}:vallas 40t"]),
]

# Holiday whose date each zone's buttons set before the teleport: (title, colour, month, day).
ZONE_DATES = {
    "navidad": ("Navidad", "red", 12, 24),
    "halloween": ("Halloween", "gold", 10, 31),
    "novedades": ("Arreglos nuevos", "green", 12, 24),
}

# Dates offered on their own: (month, day, label, what the mod should detect).
DATES = [
    (10, 14, "14 oct", "Nada: falta un día para Halloween"),
    (10, 31, "31 oct", "Halloween"),
    (11, 20, "20 nov", "Nada: Minecraft normal"),
    (12, 1, "1 dic", "Navidad, primeros copos"),
    (12, 5, "5 dic", "Navidad, un tercio de la nieve"),
    (12, 10, "10 dic", "Navidad, dos tercios de la nieve"),
    (12, 24, "24 dic", "Navidad, toda la nieve"),
    (1, 7, "7 ene", "Nada: la Navidad acabó ayer"),
]

# Guided tour: (month, day, zone, view name, what to look at).
TOUR = [
    (10, 31, "halloween", "arboles", "31 de octubre. Algunos árboles llevan telarañas; no hay "
     "nieve ni luces."),
    (10, 31, "halloween", "calabazas", "Cada calabaza tiene su cara, y ninguna está nevada."),
    (10, 31, "halloween", "disfraces", "Cada oficio lleva su disfraz. Mira la cara del "
     "gato negro y el parche del pirata."),
    (10, 31, "halloween", "cofres", "Cofres ataúd y coronas de hojas en las puertas. El "
     "cofre trampa no cambia."),
    (10, 31, "halloween", "mascotas", "Perros con traje de esqueleto y gatos con alas de murciélago."),
    (10, 31, "halloween", "vendedor", "El vendedor ambulante va disfrazado de Parca, y sus "
     "llamas, de negro."),
    (10, 31, "halloween", "aleros", "Murciélagos y calabazas de papel en el alero."),
    (10, 31, "halloween", "ojos", "Pulsa el botón varias veces y espera: se abren ojos entre las "
     "hojas."),
    (10, 31, "halloween", "luna", "Luna de sangre."),
    (10, 31, "halloween", "vallas", "Telarañas viejas colgando de los listones, no redondas."),
    (10, 31, "halloween", "criaturas", "Detrás, el cuchillo sin cinta, solo en zombis y "
     "esqueletos; delante, la calabaza. A la izquierda, el gólem con calabaza."),
    (10, 31, "halloween", "noche", "Pulsa los botones: los murciélagos pasan y se alejan; el "
     "fantasma sale delante de ti."),
    (10, 31, "halloween", "bruja", "En 3 segundos la bruja cruza la luna."),
    (11, 20, "navidad", "vista", "20 de noviembre: no es fiesta. Todo tiene que verse como el "
     "Minecraft normal."),
    (12, 1, "navidad", "vista", "1 de diciembre: ya es Navidad, con la nieve apenas marcada."),
    (12, 5, "novedades", "tumbados", "5 de diciembre: el blanco sube poco a poco, sin píxeles "
     "sueltos."),
    (12, 10, "navidad", "tejados", "10 de diciembre: tejados y vallas igual de blancos que el "
     "suelo."),
    (12, 24, "novedades", "tumbados", "24 de diciembre: toda la nieve. En paja, troncos y "
     "barriles tumbados, el borde de nieve va siempre arriba."),
    (12, 24, "novedades", "tecnicos", "Lámparas, raíles, redstone y sensores siguen sin nieve, "
     "para poder leerlos."),
    (12, 24, "novedades", "bordes", "Tolva, compostador y calderos: nieve solo en el borde, no "
     "dentro. Las alfombras sí se nievan."),
    (12, 24, "novedades", "vallas", "Las vallas que se unen siguen con luces. Abre y cierra la "
     "puerta: la nieve no desaparece."),
    (12, 24, "navidad", "cristal", "La escarcha está en el propio cristal, no flota delante."),
    (12, 24, "novedades", "techo", "Pulsa los botones del techo: al ponerlo, el suelo y las "
     "plantas de debajo pierden la nieve al cabo de un rato; al quitarlo, vuelve igual de despacio."),
    (12, 24, "novedades", "estanque", "El fondo del agua no está nevado."),
    (12, 24, "navidad", "renos", "Mira los cuernos: suben en curva y vuelven hacia dentro."),
    (12, 24, "navidad", "animales", "Los mismos cuernos en las cabras; jerséis y gorros."),
    (12, 24, "navidad", "arboles", "Luces, adornos y nieve en los árboles."),
    (12, 24, "navidad", "santa", "En 3 segundos el trineo cruza la luna."),
    (1, 7, "navidad", "vista", "7 de enero: se acabó la Navidad. Todo normal otra vez."),
]


# What the player has not seen yet, shown first when the world opens: the same shape as TOUR plus a
# short name. Rewrite it for every round of changes.
NEWS = [
    (12, 24, "navidad", "aurora", "La aurora se mueve despacio, sin cortes ni parpadeos.", "Aurora"),
    (12, 24, "navidad", "santa", "En 3 segundos el trineo cruza la luna, con la nariz roja delante.",
     "Trineo"),
    (10, 31, "halloween", "luna", "La luna es roja y su brillo también.", "Luna de sangre"),
    (10, 31, "halloween", "bruja", "En 3 segundos la bruja cruza la luna.", "Bruja"),
    (12, 24, "navidad", "puertas", "Coronas en las puertas, cofres como regalos y bufandas en el gólem, el "
     "lobo y el gato.", "Puertas, cofres y bufandas"),
    (12, 24, "navidad", "animales", "Jerséis en ovejas y creepers, cabras con cuernos y caballos con "
     "cascabeles.", "Animales"),
    (12, 24, "novedades", "vallas", "Nieve y luces en las vallas; abre y cierra la puerta.", "Vallas"),
    (10, 31, "halloween", "disfraces", "Un disfraz por profesión, sin texturas rosas y negras.",
     "Disfraces"),
]


def text(value, colour="white", command=None, hover=None):
    part = {"text": value, "color": colour}
    if command:
        part["click_event"] = {"action": "run_command", "command": command}
    if hover:
        part["hover_event"] = {"action": "show_text", "value": hover}
    return part


def tellraw(parts):
    return "tellraw @s " + json.dumps(parts, ensure_ascii=False)


def day_command(month, day, function=None):
    """The mod's test command: sets the date, then runs a function of this pack."""
    command = f"/festive day {month} {day}"
    return f"{command} {NAMESPACE}:{function}" if function else command


def roof_buttons():
    return [text("[Poner techo]", "aqua", f"/function {NAMESPACE}:techo_poner"), text(" "),
            text("[Quitar techo]", "aqua", f"/function {NAMESPACE}:techo_quitar")]


def eyes_buttons():
    return [text("[Unos ojos ahora]", "aqua", "/festive eyes")]


def night_buttons():
    return [text("[Unos murciélagos]", "aqua", "/festive bats"), text(" "),
            text("[Una bandada]", "aqua", "/festive flock"), text(" "),
            text("[Un aullido]", "aqua", "/festive howl"), text(" "),
            text("[Un cuervo]", "aqua", "/festive crow"), text(" "),
            text("[Un fantasma]", "aqua", "/festive spirit")]


def bells_buttons():
    return [text("[Cascabeles ahora]", "aqua", "/festive bells")]


# Extra buttons under the title of some views.
VIEW_BUTTONS = {"techo": roof_buttons, "noche": night_buttons, "ojos": eyes_buttons,
                "santa": bells_buttons}


def tour_step(tour, path, index):
    """One stop of a tour, with buttons to the ones before and after it."""
    month, day, zone, name, what = tour[index][:5]
    commands = next(entry[2] for entry in ZONES[zone] if entry[0] == name)
    lines = ["gamerule advance_time false", "time set 6000"] + commands
    lines.append(tellraw([text(f"{index + 1}/{len(tour)} ", "gold"), text(what)]))
    if name in VIEW_BUTTONS:
        lines.append(tellraw(VIEW_BUTTONS[name]()))
    buttons = []
    if index:
        before = tour[index - 1]
        buttons += [text("[◀ Anterior]", "gray",
                         day_command(before[0], before[1], f"{path}/{index}")), text("  ")]
    if index + 1 < len(tour):
        after = tour[index + 1]
        buttons.append(text("[Siguiente ▶]", "green",
                            day_command(after[0], after[1], f"{path}/{index + 2}")))
    else:
        buttons.append(text("[Terminar: fecha real y menú]", "green",
                            f"/festive day today {NAMESPACE}:menu"))
    lines.append(tellraw(buttons))
    return lines


def news():
    """Shown when the world opens: each new thing, clickable, before the full menu."""
    lines = [tellraw([text("— Lo nuevo que tienes que mirar —", "gold")])]
    for index, (month, day, _, _, what, name) in enumerate(NEWS):
        lines.append(tellraw([text(f"{index + 1}. ", "gold"),
                              text(f"[{name}]", "aqua",
                                   day_command(month, day, f"nuevo/{index + 1}"), what)]))
    lines.append(tellraw([
        text("[▶ Verlo paso a paso]", "green",
             day_command(NEWS[0][0], NEWS[0][1], "nuevo/1")), text("  "),
        text("[Menú completo]", "gray", f"/function {NAMESPACE}:menu")]))
    return lines


def menu():
    lines = [tellraw([text("— Festive Seasons: zonas de prueba —", "gold")])]
    lines.append(tellraw([text("[★ Solo lo nuevo]", "yellow", f"/function {NAMESPACE}:nuevo",
                               "La lista de cambios que faltan por mirar"), text("  "),
                          text("[▶ Empezar el recorrido guiado]", "green",
                               day_command(TOUR[0][0], TOUR[0][1], "recorrido/1"),
                               "Cambia la fecha, te lleva a cada sitio y dice qué mirar")]))
    parts = [text("Fecha: ", "white")]
    for month, day, label, expected in DATES:
        parts += [text(f"[{label}]", "aqua", day_command(month, day), expected), text(" ")]
    parts.append(text("[Fecha real]", "yellow", "/festive day today",
                      "Vuelve a la fecha del ordenador"))
    lines.append(tellraw(parts))
    for zone, entries in ZONES.items():
        title, colour, month, day = ZONE_DATES[zone]
        parts = [text(f"{title}: ", colour)]
        for index, (name, label, _) in enumerate(entries):
            if index:
                parts.append(text(" · ", "dark_gray"))
            parts.append(text(f"[{label}]", "aqua", day_command(month, day, f"{zone}/{name}"),
                              label))
        lines.append(tellraw(parts))
    lines.append(tellraw([
        text("Hora: ", "gray"),
        text("[Día]", "yellow", f"/function {NAMESPACE}:dia"), text(" "),
        text("[Noche]", "yellow", f"/function {NAMESPACE}:noche"), text(" "),
        text("[Que pase el tiempo]", "yellow", "/gamerule advance_time true"), text(" "),
        text("[Parar el tiempo]", "yellow", "/gamerule advance_time false"),
    ]))
    lines.append(tellraw([text("Las fechas solo mandan si en los ajustes del mod la fiesta está "
                               "en automático (pestaña General).", "gray")]))
    return lines


def write(root, path, lines):
    target = root / "data" / NAMESPACE / "function" / f"{path}.mcfunction"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main():
    world = pathlib.Path(sys.argv[1])
    if not (world / "level.dat").is_file():
        sys.exit(f"{world} is not a world folder (no level.dat)")
    root = world / "datapacks" / "festive_seasons_pruebas"
    root.mkdir(parents=True, exist_ok=True)
    (root / "pack.mcmeta").write_text(json.dumps({"pack": {
        "description": "Festive Seasons: zonas de prueba",
        "min_format": DATA_PACK_FORMAT, "max_format": DATA_PACK_FORMAT}}, indent=2) + "\n",
        encoding="utf-8")

    x1, x2 = STRIP_X
    z1, z2 = STRIP_Z
    write(root, "preparar", [
        "gamemode creative @a",
        "gamerule advance_time false",
        "gamerule advance_weather false",
        "gamerule spawn_monsters false",
        "weather clear",
        "time set 6000",
        f"forceload add {at(x1, G, z1).split()[0]} {at(x1, G, z1).split()[2]} "
        f"{at(x2, G, z2).split()[0]} {at(x2, G, z2).split()[2]}",
        f'tellraw @a {json.dumps(text("Construyendo las zonas (unos segundos)…", "gold"), ensure_ascii=False)}',
        f"schedule function {NAMESPACE}:construir 60t",
    ])
    write(root, "construir", build_commands() + [
        f"forceload remove {at(x1, G, z1).split()[0]} {at(x1, G, z1).split()[2]} "
        f"{at(x2, G, z2).split()[0]} {at(x2, G, z2).split()[2]}",
        f"scoreboard players set #built {NAMESPACE} 1",
        # The climate zone lies outside the strip: it loads and builds its own area next.
        f"schedule function {NAMESPACE}:clima_preparar 20t",
    ])
    # Load functions run before the player joins: wait 10 s, then build once or show the menu.
    write(root, "load", [
        f"scoreboard objectives add {NAMESPACE} dummy",
        f"execute unless score #built {NAMESPACE} matches 1 run "
        f"schedule function {NAMESPACE}:preparar 200t",
        f"execute if score #built {NAMESPACE} matches 1 run "
        f"schedule function {NAMESPACE}:welcome 200t",
        # Worlds built before the climate zone get it once, on their next load.
        f"execute if score #built {NAMESPACE} matches 1 unless score #clima {NAMESPACE} matches 1 "
        f"run schedule function {NAMESPACE}:clima_preparar 220t",
        # The same for the zone of new fixes (after the climate one, which starts it when built).
        f"execute if score #clima {NAMESPACE} matches 1 unless score #novedades {NAMESPACE} "
        f"matches 1 run schedule function {NAMESPACE}:novedades_preparar 220t",
    ])
    cx1, cz1 = at(CLIMATE_X[0], G, CLIMATE_Z[0]).split()[0::2]
    cx2, cz2 = at(CLIMATE_X[1], G, CLIMATE_Z[1]).split()[0::2]
    write(root, "clima_preparar", [
        f"forceload add {cx1} {cz1} {cx2} {cz2}",
        f'tellraw @a {json.dumps(text("Construyendo la zona de clima…", "gold"), ensure_ascii=False)}',
        f"schedule function {NAMESPACE}:clima_construir 60t",
    ])
    write(root, "clima_construir", climate_commands() + [
        f"forceload remove {cx1} {cz1} {cx2} {cz2}",
        f"scoreboard players set #clima {NAMESPACE} 1",
        f"schedule function {NAMESPACE}:novedades_preparar 20t",
    ])
    nx1, nz1 = at(NEWS_X[0], G, NEWS_Z[0]).split()[0::2]
    nx2, nz2 = at(NEWS_X[1], G, NEWS_Z[1]).split()[0::2]
    write(root, "novedades_preparar", [
        f"forceload add {nx1} {nz1} {nx2} {nz2}",
        f'tellraw @a {json.dumps(text("Construyendo la zona de arreglos nuevos…", "gold"), ensure_ascii=False)}',
        f"schedule function {NAMESPACE}:novedades_construir 60t",
    ])
    write(root, "novedades_construir", news_commands() + [
        f"forceload remove {nx1} {nz1} {nx2} {nz2}",
        f"scoreboard players set #novedades {NAMESPACE} 1",
        f"execute as @a run function {NAMESPACE}:menu",
    ])
    write(root, "criaturas", creature_commands())
    write(root, "hogar", home_commands())
    write(root, "vallas", fence_commands())
    write(root, "techo_poner", roof("glass"))
    write(root, "techo_quitar", roof("air"))
    for index in range(len(TOUR)):
        write(root, f"recorrido/{index + 1}", tour_step(TOUR, "recorrido", index))
    for index in range(len(NEWS)):
        write(root, f"nuevo/{index + 1}", tour_step(NEWS, "nuevo", index))
    write(root, "nuevo", news())
    write(root, "welcome", [f"execute as @a run function {NAMESPACE}:nuevo"])
    tags = root / "data" / "minecraft" / "tags" / "function"
    tags.mkdir(parents=True, exist_ok=True)
    (tags / "load.json").write_text(
        json.dumps({"values": [f"{NAMESPACE}:load"]}, indent=2) + "\n", encoding="utf-8")
    # Puts the pantry frames back (worlds built before block_pos was added lost them).
    write(root, "marcos", [
        f"kill @e[type=item_frame,x={fmt(92 + OFFSET[0])},y={fmt(G + OFFSET[1])},"
        f"z={fmt(OFFSET[2])},dx=8,dy=3,dz=4]",
        f"kill @e[type=item,x={fmt(92 + OFFSET[0])},y={fmt(G + OFFSET[1] - 1)},"
        f"z={fmt(OFFSET[2])},dx=8,dy=4,dz=4]",
    ] + pantry_frames())
    write(root, "menu", menu())
    write(root, "dia", ["time set 6000"])
    write(root, "noche", ["time set 18000"])
    for zone, entries in ZONES.items():
        for name, label, commands in entries:
            extra = [tellraw(VIEW_BUTTONS[name]())] if name in VIEW_BUTTONS else []
            write(root, f"{zone}/{name}", commands + [tellraw([text(label, "gold")])] + extra)
    print(f"Wrote {root}")


if __name__ == "__main__":
    main()
