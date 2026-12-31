#!/usr/bin/env python3
"""Generates textures, models, loot, recipes, tags and world generation for the alchemy part of the cultivation mod.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them)."""
import json, math, os, random, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")
MC_TAGS = os.path.join(ROOT, "data", "minecraft", "tags")

def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: f.write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

def png(path, px):
    if os.path.exists(path) and "--force" not in sys.argv: return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def tex(kind, name, px): png(os.path.join(ASSETS, "textures", kind, name + ".png"), px)
def empty(w=16, h=16): return [[[0, 0, 0, 0] for _ in range(w)] for _ in range(h)]
def shade(c, f): return [min(255, v * f) for v in c]

# --- cauldrons: base metal, accent for the emblem, glow of what is inside, emblem (6 x 6)
CAULDRONS = {
    "copper": (1, (184, 108, 70), (120, 190, 160), (255, 170, 80), ["......", ".####.", ".#..#.", ".#..#.", ".####.", "......"]),
    "iron": (2, (176, 178, 184), (90, 94, 104), (255, 170, 80), ["......", "#.##.#", "##..##", "##..##", "#.##.#", "......"]),
    "gold": (3, (232, 186, 62), (255, 244, 170), (255, 200, 90), ["..##..", ".#..#.", "#.##.#", "#.##.#", ".#..#.", "..##.."]),
    "obsidian": (4, (58, 42, 88), (190, 90, 230), (255, 120, 50), ["#....#", ".#..#.", "..##..", "..##..", ".#..#.", "#....#"]),
    "diamond": (5, (92, 208, 204), (235, 255, 255), (150, 255, 240), ["..##..", ".####.", "######", ".####.", "..##..", "......"]),
    "heaven_burning": (6, (92, 38, 34), (255, 150, 40), (255, 110, 20), ["..#...", "..##..", ".#.##.", "##..##", "##.###", ".####."]),
    "dark_ice": (6, (66, 92, 142), (190, 235, 255), (150, 215, 255), ["#.##.#", ".#..#.", "#.##.#", "#.##.#", ".#..#.", "#.##.#"]),
    "soul_shaking": (7, (18, 52, 62), (60, 220, 220), (40, 200, 210), ["#....#", "#.##.#", "#.##.#", "#.##.#", "#....#", ".#..#."]),
    "spirit_raising": (7, (92, 74, 60), (120, 230, 240), (90, 220, 240), [".####.", "#.##.#", "######", ".####.", ".#..#.", "..##.."]),
    "void": (8, (72, 40, 96), (230, 140, 255), (170, 80, 230), [".####.", "#....#", "#.##.#", "#.##.#", "#....#", ".####."]),
    "cosmos": (8, (36, 44, 92), (250, 226, 130), (120, 140, 255), ["###...", "#.###.", "#.#..#", "#..#.#", ".###.#", "...###"]),
    "nine_dragons": (9, (150, 28, 30), (255, 210, 80), (255, 140, 30), [".###..", "#...#.", "#.#.#.", "..#..#", "#..#.#", ".##.#."]),
    "creation": (9, (232, 226, 206), (90, 190, 110), (200, 255, 170), ["..##..", ".#..#.", "#.##.#", "..##..", ".#..#.", "#.##.#"]),
}

def metal(name, base, accent, emblem):
    rng = random.Random(name)
    px = empty()
    for y in range(16):
        band = 1.18 if y in (0, 4) else 0.72 if y in (3, 12, 15) else 1.0
        for x in range(16):
            light = 1.08 - abs(x - 5) * 0.022
            px[y][x] = shade(base, band * light * (1 + rng.uniform(-0.05, 0.05))) + [255]
    for y in range(6):
        for x in range(6):
            if emblem[y][x] == "#":
                px[5 + y][5 + x] = shade(accent, 1.0) + [255]
                if y == 5 or emblem[y + 1][x] != "#": px[6 + y][5 + x] = shade(base, 0.6) + [255]
    for x in (3, 12):                       # studs
        for y in (6, 9): px[y][x] = shade(accent, 0.8) + [255]
    return px

def glow(name, color):
    rng = random.Random(name + "glow")
    px = empty()
    for y in range(16):
        for x in range(16):
            v = 0.72 + 0.28 * math.sin(x * 0.9 + math.sin(y * 0.8) * 1.6) * math.cos(y * 0.7) + rng.uniform(-0.08, 0.08)
            px[y][x] = [min(255, c * v + 60 * max(0, v - 0.8)) for c in color] + [255]
    return px

def box(a, b, texture="#metal", faces="north south east west up down", emission=0):
    x0, y0, z0 = a; x1, y1, z1 = b
    uv = {"north": [16 - x1, 16 - y1, 16 - x0, 16 - y0], "south": [x0, 16 - y1, x1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0],
          "west": [z0, 16 - y1, z1, 16 - y0], "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}
    e = {"from": a, "to": b, "faces": {f: {"uv": [max(0, min(16, v)) for v in uv[f]], "texture": texture} for f in faces.split()}}
    if emission: e["light_emission"] = emission
    return e

elements = [box([x, 0, z], [x + 2, 4, z + 2]) for x in (3, 11) for z in (3, 11)]                      # legs
elements += [box([2, 3, 2], [14, 5, 14])]                                                             # floor
elements += [box([2, 5, 2], [14, 12, 4]), box([2, 5, 12], [14, 12, 14]), box([2, 5, 4], [4, 12, 12]), box([12, 5, 4], [14, 12, 12])]
elements += [box([1, 12, 1], [15, 13, 4]), box([1, 12, 12], [15, 13, 15]), box([1, 12, 4], [4, 13, 12]), box([12, 12, 4], [15, 13, 12])]  # rim
for x in (1, 13):                                                                                      # ears
    elements += [box([x, 13, 5], [x + 2, 16, 6.5]), box([x, 13, 9.5], [x + 2, 16, 11]), box([x, 14.5, 6.5], [x + 2, 16, 9.5])]
elements += [box([4, 9.5, 4], [12, 9.6, 12], "#glow", "up", 12)]
write(f"{ASSETS}/models/block/cauldron.json", {"parent": "minecraft:block/block", "textures": {"particle": "#metal"}, "elements": elements})

def item_model(name, model):
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": model}})
def flat(name, *layers):
    write(f"{ASSETS}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {f"layer{i}": f"cultivation:item/{l}" for i, l in enumerate(layers)}})

for name, (grade, base, accent, light, emblem) in CAULDRONS.items():
    block = name + "_cauldron"
    tex("block", block, metal(name, base, accent, emblem))
    tex("block", block + "_glow", glow(name, light))
    write(f"{ASSETS}/models/block/{block}.json", {"parent": "cultivation:block/cauldron", "textures": {"metal": f"cultivation:block/{block}", "glow": f"cultivation:block/{block}_glow"}})
    write(f"{ASSETS}/blockstates/{block}.json", {"variants": {"": {"model": f"cultivation:block/{block}"}}})
    item_model(block, f"cultivation:block/{block}")
    write(f"{DATA}/loot_table/blocks/{block}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "condition": {"type": "minecraft:survives_explosion"},
        "entries": [{"type": "minecraft:item", "name": f"cultivation:{block}"}]}]})

# --- herbs
def line(px, x0, y0, x1, y1, color):
    n = max(1, int(max(abs(x1 - x0), abs(y1 - y0)) * 2))
    for i in range(n + 1):
        x, y = round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n)
        if 0 <= x < 16 and 0 <= y < 16: px[y][x] = list(color) + [255]
def dot(px, x, y, color):
    if 0 <= x < 16 and 0 <= y < 16: px[y][x] = list(color) + [255]

def spirit_grass(age):
    px, tall = empty(), 4 + age * 3
    for i, lean in enumerate((-4, -2, 0, 2, 4)):
        top = 15 - tall + abs(lean) * (age + 1) // 4
        line(px, 7.5 + lean * 0.4, 15, 7.5 + lean, top, (44, 128, 88) if i % 2 else (70, 172, 112))
        if age >= 2: dot(px, round(7.5 + lean), top, (190, 255, 230))
        if age == 3: dot(px, round(7.5 + lean), top - 1, (235, 255, 250))
    return px
def blood_ginseng(age):
    px, tall = empty(), 3 + age * 3
    line(px, 7, 15, 7, 15 - tall, (120, 40, 40)); line(px, 8, 15, 8, 15 - tall, (92, 28, 32))
    for i in range(age + 1):
        y = 14 - i * 3
        for side in (-1, 1):
            line(px, 7.5 + side, y, 7.5 + side * 5, y - 2, (176, 36, 44)); line(px, 7.5 + side * 2, y, 7.5 + side * 4, y, (120, 22, 34))
    if age >= 2:
        for x, y in ((6, 0), (8, 0), (7, 1), (9, 1), (7, -1)): dot(px, x, 15 - tall - y, (255, 70, 70) if age == 3 else (190, 60, 50))
    return px
def thunder_blossom(age):
    px, tall = empty(), 3 + age * 3
    line(px, 7, 15, 8, 15 - tall, (70, 96, 86))
    for side in (-1, 1): line(px, 7.5, 14, 7.5 + side * (2 + age), 11, (92, 128, 112))
    if age >= 1:
        cy, r = 15 - tall, 1 + age
        for y in range(16):
            for x in range(16):
                d, a = math.hypot(x - 7.5, y - cy), math.atan2(y - cy, x - 7.5)
                if d <= r * (0.72 + 0.28 * math.cos(a * 5 + 1.57)) + 0.35: px[y][x] = ([150, 110, 240] if d > r * 0.55 else [205, 180, 255]) + [255]
        dot(px, 7, cy, (255, 240, 120)); dot(px, 8, cy, (255, 240, 120))
        if age == 3:
            for x, y in ((2, 1), (3, 2), (2, 3), (3, 4), (13, 5), (12, 6), (13, 7)): dot(px, x, y, (255, 244, 140))
    return px
HERBS = {"spirit_grass": spirit_grass, "blood_ginseng": blood_ginseng, "thunder_blossom": thunder_blossom}
for name, draw in HERBS.items():
    for age in range(4):
        tex("block", f"{name}_stage{age}", draw(age))
        write(f"{ASSETS}/models/block/{name}_stage{age}.json", {"parent": "minecraft:block/crop", "textures": {"crop": f"cultivation:block/{name}_stage{age}"}})
    write(f"{ASSETS}/blockstates/{name}.json", {"variants": {f"age={a}": {"model": f"cultivation:block/{name}_stage{a}"} for a in range(4)}})
    tex("item", name, draw(3))
    flat(name, name); item_model(name, f"cultivation:item/{name}")
    drop = lambda extra: {"type": "minecraft:item", "name": f"cultivation:{name}", **extra}
    ripe = {"type": "minecraft:match_block", "blocks": f"cultivation:{name}", "state": {"age": "3"}}
    write(f"{DATA}/loot_table/blocks/{name}.json", {"type": "minecraft:block", "modifier": {"type": "minecraft:explosion_decay"}, "pools": [
        {"rolls": 1, "entries": [drop({})]},
        {"rolls": 1, "condition": ripe, "entries": [drop({"modifier": [
            {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}},
            {"type": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:uniform_bonus_count", "parameters": {"bonusMultiplier": 1}}]})]}]})

# --- pills: one picture per kind, a small number in the corner for the grade
PILLS = {"qi_gathering": (150, 215, 255), "rejuvenation": (232, 80, 90), "vajra": (232, 192, 74), "swiftness": (124, 232, 192), "tribulation": (180, 140, 255)}
DIGITS = {1: "010110010010111", 2: "110001010100111", 3: "110001010001110", 4: "101101111001001", 5: "111100110001110", 6: "011100111101111", 7: "111001010010010", 8: "111101111101111", 9: "111101111001110"}
GRADES = [(200, 200, 200), (170, 230, 170), (110, 220, 130), (110, 200, 255), (90, 140, 255), (190, 120, 255), (255, 120, 220), (255, 160, 60), (255, 220, 70)]
def pill(color):
    px = empty()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 8.5, y - 9)
            if d > 5.6: continue
            light = 1.25 - 0.5 * math.hypot(x - 6.2, y - 6.4) / 8
            px[y][x] = shade(color, 0.42 if d > 4.8 else light) + [255]
    for x, y in ((6, 6), (7, 6), (6, 7)): px[y][x] = [255, 255, 255, 255]
    for a in range(18):                      # a swirl, so it is no snowball
        t = a / 17 * 4.2
        dot(px, round(8.8 + math.cos(t + 0.6) * (0.6 + t * 0.62)), round(9.4 + math.sin(t + 0.6) * (0.6 + t * 0.62)), shade(color, 0.62))
    return px
def badge(grade):
    px, bits = empty(), DIGITS[grade]
    on = [(1 + i % 3, 1 + i // 3) for i, b in enumerate(bits) if b == "1"]
    for x, y in on:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1): px[y + dy][x + dx] = [16, 12, 20, 255]
    for x, y in on: px[y][x] = list(GRADES[grade - 1]) + [255]
    return px
for g in range(1, 10): tex("item", f"grade_{g}", badge(g))
for name, color in PILLS.items():
    name += "_pill"
    tex("item", name, pill(color))
    flat(name, name)
    for g in range(1, 10): flat(f"{name}_{g}", name, f"grade_{g}")
    graded = {"type": "minecraft:select", "property": "minecraft:component", "component": "cultivation:grade",
        "cases": [{"when": g, "model": {"type": "minecraft:model", "model": f"cultivation:item/{name}_{g}"}} for g in range(1, 10)],
        "fallback": {"type": "minecraft:model", "model": f"cultivation:item/{name}_1"}}
    # In the hand the number would be a big black block in front of the pills, so it only shows in slots, frames and on the ground.
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": [f"{v}person_{h}hand" for v in ("first", "third") for h in ("right", "left")], "model": {"type": "minecraft:model", "model": f"cultivation:item/{name}"}}],
        "fallback": graded}})

def ding():
    px, bronze = empty(), (150, 112, 62)
    for y in range(16):
        for x in range(16):
            body = 5 <= y <= 11 and 2 <= x <= 13 and not (y == 11 and x in (2, 13))
            rim, leg, ear = y == 4 and 1 <= x <= 14, 12 <= y <= 14 and x in (3, 4, 11, 12), 1 <= y <= 3 and x in (3, 5, 10, 12) or y == 1 and x in (4, 11)
            if body or rim or leg or ear: px[y][x] = shade(bronze, (1.35 if rim else 1.1 - abs(x - 5) * 0.05) * (0.7 if y in (11, 14) else 1)) + [255]
    for i, c in enumerate(((95, 190, 80), (240, 90, 50), (190, 140, 80), (240, 220, 120), (80, 150, 240))):
        dot(px, 3 + i * 2 + (i > 2), 7 + i % 2, c); dot(px, 4 + i * 2 + (i > 2), 7 + i % 2, shade(c, 0.75))
    return px
tex("item", "five_element_ding", ding()); flat("five_element_ding", "five_element_ding"); item_model("five_element_ding", "cultivation:item/five_element_ding")

def icon(rows, color):
    px = empty(18, 18)
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": px[y + 1][x + 1] = shade(color, {"#": 1.0, "+": 0.6, "*": 1.4}[c]) + [255]
    return px
tex("mob_effect", "vajra", icon(["................", "...++++++++++...", "..+##########+..", "..+#********#+..", "..+#*######*#+..", "..+#*#****#*#+..", "..+#*#*##*#*#+..", "..+#*#*##*#*#+..",
    "..+#*#****#*#+..", "...+#*####*#+...", "...+##****##+...", "....+######+....", ".....+####+.....", "......+##+......", ".......++.......", "................"], (232, 192, 74)))
tex("mob_effect", "swiftness", icon(["................", "........++++....", ".......+###+....", "......+##*+.....", ".....+##*+......", "....+##*+++++...", "...+##******#+..", "..+########*#+..",
    "..++++++##*#+...", "......+##*#+....", ".....+##*#+.....", "....+##*#+......", "...+##*#+.......", "...+###+........", "...++++.........", "................"], (124, 232, 192)))

def spirit():
    """The iron golem's layout in dark bronze, with blue fire in the cracks and the eyes."""
    rng = random.Random(9)
    px = [[None] * 128 for _ in range(128)]
    for y in range(128):
        for x in range(128):
            v = 1 + rng.uniform(-0.07, 0.07) - (0.3 if y % 8 == 7 else 0) + (0.18 if y % 8 == 0 else 0)
            crack = (x * 5 + int(3 * math.sin(y * 0.6)) * 3 + y) % 29 == 0
            px[y][x] = [90, 225, 245, 255] if crack else shade((98, 78, 58), v) + [255]
    for x in (9, 10, 13, 14):
        for y in (12, 13): px[y][x] = [170, 250, 255, 255]
    return px
tex("entity", "cauldron_spirit", spirit())

# --- data
write(f"{DATA}/recipe/five_element_ding.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": ["minecraft:cauldron", "#minecraft:logs", "minecraft:coal", "minecraft:dirt", "minecraft:copper_ingot", "minecraft:water_bucket"], "result": {"id": "cultivation:five_element_ding"}})
write(f"{MC_TAGS}/block/mineable/pickaxe.json", {"values": ["cultivation:conjured_stone", "cultivation:blood_altar", "cultivation:refining_forge", "cultivation:gate_core", "cultivation:array_plate"] + [f"cultivation:gathering_array_{i}" for i in range(1, 6)]
    + [f"cultivation:{o}_spirit_stone_ore" for o in ("low_grade", "mid_grade", "high_grade", "nether_high_grade")] + [f"cultivation:{c}_cauldron" for c in CAULDRONS]})
write(f"{DATA}/tags/block/herb_soil.json", {"values": ["#minecraft:supports_vegetation", "#minecraft:supports_crops", "minecraft:netherrack", "minecraft:crimson_nylium", "minecraft:warped_nylium", "minecraft:soul_sand",
    "minecraft:soul_soil", "minecraft:snow_block", "minecraft:stone", "minecraft:gravel", "minecraft:sand", "minecraft:red_sand", "minecraft:end_stone"]})
write(f"{DATA}/tags/entity_type/uncapturable.json", {"values": ["minecraft:armor_stand", "minecraft:iron_golem", "minecraft:snow_golem", "minecraft:copper_golem", "minecraft:ender_dragon", "minecraft:wither", "minecraft:warden", "minecraft:elder_guardian",
    "cultivation:tree_spirit", "cultivation:cauldron_spirit", "cultivation:soul"] + [{"id": f"mineworld:city_{n}", "required": False} for n in ("zombie", "skeleton", "piglin", "captain", "creeper", "enderman")]})
write(f"{DATA}/tags/worldgen/biome/grows/spirit_grass.json", {"values": ["#minecraft:is_forest", "minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow"]})
write(f"{DATA}/tags/worldgen/biome/grows/blood_ginseng.json", {"values": ["#minecraft:is_nether"]})
write(f"{DATA}/tags/worldgen/biome/grows/thunder_blossom.json", {"values": ["#minecraft:is_mountain", "#minecraft:is_hill"]})

def spread(xz, y):
    t = lambda n: {"type": "minecraft:trapezoid", "min": -n, "max": n, "plateau": 0}
    return {"type": "minecraft:offset", "x": t(xz), "y": t(y), "z": t(xz)}
GROUND = {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
    {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}, {"type": "minecraft:matching_block_tag", "tag": "cultivation:herb_soil", "offset": [0, -1, 0]}]}}
SURFACE = [{"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"}, {"type": "minecraft:biome"}]
CAVERN = [{"type": "minecraft:in_square"}, {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"above_bottom": 0}, "max_inclusive": {"below_top": 0}}}, {"type": "minecraft:biome"}]
rarity, count = lambda n: {"type": "minecraft:rarity_filter", "chance": n}, lambda n: {"type": "minecraft:count", "count": n}
for name, placement in {"spirit_grass": [rarity(4)] + SURFACE + [count(16), spread(4, 2), GROUND], "blood_ginseng": [count(3)] + CAVERN + [count(14), spread(4, 3), GROUND],
                        "thunder_blossom": [rarity(7)] + SURFACE + [count(12), spread(4, 3), GROUND]}.items():
    write(f"{DATA}/worldgen/feature/{name}.json", {"type": "minecraft:simple_block", "to_place": {"id": f"cultivation:{name}", "properties": {"age": "3"}}})
    write(f"{DATA}/worldgen/placed_feature/{name}.json", {"feature": f"cultivation:{name}", "placement": placement})

# Extra contents of chests: weight, name, min, max. "None" is an empty roll.
def pool(*entries):
    out = []
    for weight, name, low, high in entries:
        if name is None: out.append({"type": "minecraft:empty", "weight": weight}); continue
        e = {"type": "minecraft:item", "name": f"cultivation:{name}", "weight": weight}
        if high > 1: e["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}
        out.append(e)
    return {"rolls": 1, "entries": out}
c = lambda weight, name: (weight, name + "_cauldron", 1, 1)
for name, pools in {
    "stronghold": [pool((4, "spirit_grass", 3, 8), (3, "blood_ginseng", 1, 4), (3, None, 0, 0)), pool(c(3, "iron"), c(3, "gold"), c(2, "obsidian"), (22, None, 0, 0))],
    "nether": [pool((5, "blood_ginseng", 2, 6), (5, None, 0, 0)), pool(c(3, "obsidian"), c(2, "diamond"), c(1, "heaven_burning"), (24, None, 0, 0))],
    "mine_city": [pool((4, "spirit_grass", 2, 6), (3, "blood_ginseng", 2, 4), (1, "thunder_blossom", 1, 2), (4, None, 0, 0)), pool(c(3, "diamond"), c(1, "dark_ice"), c(1, "heaven_burning"), (35, None, 0, 0))],
    "ancient_city": [pool((4, "thunder_blossom", 1, 3), (3, "blood_ginseng", 2, 5), (3, None, 0, 0)), pool(c(2, "dark_ice"), c(2, "soul_shaking"), c(2, "spirit_raising"), (24, None, 0, 0)), pool((3, "supreme_spirit_stone", 1, 2), (7, None, 0, 0))],
    "end_city": [pool((5, "thunder_blossom", 2, 5), (5, None, 0, 0)), pool(c(3, "void"), c(3, "cosmos"), c(1, "nine_dragons"), c(1, "creation"), (32, None, 0, 0)), pool((3, "supreme_spirit_stone", 1, 2), (7, None, 0, 0))],
}.items(): write(f"{DATA}/loot_table/inject/{name}.json", {"type": "minecraft:chest", "pools": pools})
print("alchemy data written")
