#!/usr/bin/env python3
"""Generates spirit stones, their ores, the array plate and the gathering arrays: pictures, models, recipes, loot, tags and world generation.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them).
The mineable tag and the stones in chests are written by gen_cultivation_alchemy.py."""
import json, math, os, random, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")
MC_TAGS = os.path.join(ROOT, "data", "minecraft", "tags")

def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: f.write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

def tex(kind, name, px):
    path = os.path.join(ASSETS, "textures", kind, name + ".png")
    if os.path.exists(path) and "--force" not in sys.argv: return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def empty(n=16): return [[[0, 0, 0, 0] for _ in range(n)] for _ in range(n)]

# grade: (item, colour)
STONES = [("low_grade_spirit_stone", (190, 200, 205)), ("mid_grade_spirit_stone", (90, 210, 165)), ("high_grade_spirit_stone", (80, 150, 245)),
          ("supreme_spirit_stone", (178, 96, 240)), ("immortal_spirit_stone", (250, 200, 70))]

def crystal(color):
    """A cut crystal with three facets, leaning to the right."""
    px = empty()
    for y in range(16):
        for x in range(16):
            u, v = x - 7.5 + (y - 7.5) * 0.35, y - 7.5
            half = 4.2 if -3 <= v <= 4 else 4.2 - (abs(v + 3) if v < 0 else abs(v - 4)) * 1.15
            if abs(v) > 7 or abs(u) > half: continue
            edge = abs(u) > half - 1.1 or abs(v) > 6.4
            f = 0.5 if edge else 1.3 if u < -1.2 else 1.0 if u < 1.4 else 0.74
            if not edge and v < -3: f *= 1.15
            px[y][x] = [c * f + (28 if f > 1.2 else 0) for c in color] + [255]
    for x, y in ((6, 5), (6, 6), (5, 8)): 
        if px[y][x][3]: px[y][x] = [255, 255, 255, 255]
    return px

for key, color in STONES:
    tex("item", key, crystal(color))
    write(f"{ASSETS}/models/item/{key}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cultivation:item/{key}"}})
    write(f"{ASSETS}/items/{key}.json", {"model": {"type": "minecraft:model", "model": f"cultivation:item/{key}"}})

# --- ores: crystals drawn over the game's own stone
def veins(name, color):
    rng, px = random.Random(name), empty()
    for cx, cy in ((3, 3), (11, 2), (7, 7), (13, 9), (2, 11), (9, 13)):
        for dx, dy, f in ((0, 0, 1.25), (1, 0, 1.0), (0, 1, 0.95), (1, 1, 0.7), (0, -1, 1.1), (-1, 0, 0.8)):
            if (dx, dy) not in ((0, 0), (1, 0), (0, 1)) and rng.random() < 0.35: continue
            x, y = (cx + dx) % 16, (cy + dy) % 16
            px[y][x] = [c * f for c in color] + [255]
    return px

DEEPSLATE = ("minecraft:block/deepslate", "minecraft:block/deepslate_top")
ORES = {"low_grade_spirit_stone_ore": (0, ("minecraft:block/stone",) * 2), "mid_grade_spirit_stone_ore": (1, DEEPSLATE),
        "high_grade_spirit_stone_ore": (2, ("minecraft:block/stone",) * 2), "nether_high_grade_spirit_stone_ore": (2, ("minecraft:block/netherrack",) * 2)}
FACES = ("north", "south", "east", "west", "up", "down")
for name, (grade, (side, end)) in ORES.items():
    item, color = STONES[grade]
    tex("block", item + "_veins", veins(item, color))
    layer = lambda tex_of: {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": tex_of(f), "cullface": f} for f in FACES}}
    write(f"{ASSETS}/models/block/{name}.json", {"parent": "minecraft:block/block", "textures": {"particle": side, "side": side, "end": end, "veins": f"cultivation:block/{item}_veins"},
        "elements": [layer(lambda f: "#end" if f in ("up", "down") else "#side"), layer(lambda f: "#veins")]})
    write(f"{ASSETS}/blockstates/{name}.json", {"variants": {"": {"model": f"cultivation:block/{name}"}}})
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": f"cultivation:block/{name}"}})
    write(f"{DATA}/loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
        {"type": "minecraft:item", "condition": "minecraft:tool/can_silk_touch", "name": f"cultivation:{name}"},
        {"type": "minecraft:item", "name": f"cultivation:{item}", "modifier": [{"type": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
            {"type": "minecraft:explosion_decay"}]}]}]}]})
for tag, ores in {"needs_stone_tool": ["low_grade_spirit_stone_ore"], "needs_iron_tool": ["mid_grade_spirit_stone_ore"],
                  "needs_diamond_tool": ["high_grade_spirit_stone_ore", "nether_high_grade_spirit_stone_ore"]}.items():
    write(f"{MC_TAGS}/block/{tag}.json", {"values": [f"cultivation:{o}" for o in ores]})

# --- plates: carved stone with a ring and an eye; gathering arrays wear the colour of their stars
def plate(name, color, lit):
    rng, px = random.Random("plate"), empty()
    for y in range(16):
        for x in range(16):
            d, a = math.hypot(x - 7.5, y - 7.5), math.atan2(y - 7.5, x - 7.5)
            f = 1 + rng.uniform(-0.1, 0.1)
            p = [c * f * (1.25 if min(x, y, 15 - x, 15 - y) <= 1 else 0.95) for c in (92, 96, 108)]
            carved = 5.3 <= d < 6.4 or d < 1.6 or (d < 5.3 and abs(math.sin(a * 2)) < 0.16)
            if carved: p = [c * (1.25 if lit else 0.62) + (20 if lit else 0) for c in color]
            px[y][x] = p + [255]
    return px

def side_picture():
    rng, px = random.Random("side"), empty()
    for y in range(16):
        for x in range(16): px[y][x] = [c * (1 + rng.uniform(-0.1, 0.1)) * (1.2 if y % 2 == 0 else 0.8) for c in (92, 96, 108)] + [255]
    return px

tex("block", "array_plate_side", side_picture())
PLATES = {"array_plate": (222, 178, 90)}
PLATES.update({f"gathering_array_{i + 1}": color for i, (_, color) in enumerate(STONES)})
for name, color in PLATES.items():
    for lit, suffix in ((False, ""), (True, "_active")):
        tex("block", name + suffix, plate(name, color, lit))
        write(f"{ASSETS}/models/block/{name}{suffix}.json", {"parent": "minecraft:block/block",
            "textures": {"particle": "#side", "top": f"cultivation:block/{name}{suffix}", "side": "cultivation:block/array_plate_side"},
            "elements": [{"from": [1, 0, 1], "to": [15, 2, 15], "faces": {"up": {"texture": "#top", "uv": [0, 0, 16, 16]}, "down": {"texture": "#side", "uv": [1, 1, 15, 15], "cullface": "down"},
                **{f: {"texture": "#side", "uv": [1, 14, 15, 16]} for f in FACES[:4]}}}]})
    write(f"{ASSETS}/blockstates/{name}.json", {"variants": {"active=false": {"model": f"cultivation:block/{name}"}, "active=true": {"model": f"cultivation:block/{name}_active"}}})
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": f"cultivation:block/{name}{'' if name == 'array_plate' else '_active'}"}})
    write(f"{DATA}/loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "condition": {"type": "minecraft:survives_explosion"},
        "entries": [{"type": "minecraft:item", "name": f"cultivation:{name}"}]}]})

# --- the pattern on the ground, white so that the renderer can colour it: rings, a star polygon and marks between the rings
def pattern(points, step, n=128):
    c, px = (n - 1) / 2, [[[255, 255, 255, 0] for _ in range(n)] for _ in range(n)]
    corners = [(c + 44 * math.sin(2 * math.pi * i / points), c - 44 * math.cos(2 * math.pi * i / points)) for i in range(points)]
    lines = [(corners[i], corners[(i + step) % points]) for i in range(points)]
    def near(x, y, a, b):
        dx, dy = b[0] - a[0], b[1] - a[1]
        t = max(0, min(1, ((x - a[0]) * dx + (y - a[1]) * dy) / (dx * dx + dy * dy)))
        return math.hypot(x - a[0] - t * dx, y - a[1] - t * dy)
    for y in range(n):
        for x in range(n):
            d, a = math.hypot(x - c, y - c), math.atan2(y - c, x - c)
            best = min(min(abs(d - r) / w for r, w in ((61, 1.5), (47, 1.0), (12, 1.2))), min(near(x, y, *l) for l in lines))
            # eight trigrams between the outer rings
            k = (a / (math.pi / 4)) % 1
            if 50 <= d <= 58 and 0.32 < k < 0.68 and int(d - 50) % 3 != 2 and not (int(a / (math.pi / 4) + 8 + int((d - 50) / 3)) % 2 and 0.46 < k < 0.54): best = 0
            alpha = 235 if best < 0.9 else max(0, 235 - (best - 0.9) * 105)
            px[y][x] = [255, 255, 255, alpha]
    return px

for name, (points, step) in {"defense": (6, 2), "killing": (5, 2), "trapping": (4, 1), "illusion": (7, 3), "gathering": (5, 1), "teleport": (8, 3), "sealing": (3, 1)}.items():
    tex("entity/array", name, pattern(points, step))

# --- recipes
def shaped(name, rows, key, result, count=1):
    write(f"{DATA}/recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": rows, "key": key, "result": {"id": f"cultivation:{result}", **({"count": count} if count > 1 else {})}})
def shapeless(name, ingredients, result):
    write(f"{DATA}/recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ingredients, "result": {"id": f"cultivation:{result}"}})
stone = lambda grade: f"cultivation:{STONES[grade][0]}"
shaped("array_plate", ["CRC", "SSS"], {"C": "minecraft:copper_ingot", "R": "minecraft:redstone", "S": "minecraft:stone"}, "array_plate")
shaped("gathering_array_1", ["CGC", "S S", "S S"], {"C": "minecraft:copper_ingot", "G": "cultivation:spirit_grass", "S": "minecraft:stone"}, "gathering_array_1")
for grade, extra in enumerate(["minecraft:gold_ingot", "minecraft:blaze_rod", ["minecraft:echo_shard", "minecraft:shulker_shell"], "minecraft:nether_star"]):
    shapeless(STONES[grade + 1][0], [stone(grade)] * 4 + [extra], STONES[grade + 1][0])
for star in range(2, 6): shapeless(f"gathering_array_{star}", [f"cultivation:gathering_array_{star - 1}", stone(star - 1), stone(star - 1)], f"gathering_array_{star}")

# --- what grows faster, and where the ores lie
write(f"{DATA}/tags/block/grows_in_array.json", {"values": ["#minecraft:crops", "#minecraft:saplings", "minecraft:sugar_cane", "minecraft:cactus", "minecraft:nether_wart", "minecraft:cocoa", "minecraft:bamboo",
    "minecraft:bamboo_sapling", "minecraft:sweet_berry_bush", "minecraft:kelp", "minecraft:cave_vines", "minecraft:chorus_flower", "cultivation:spirit_grass", "cultivation:blood_ginseng", "cultivation:thunder_blossom"]})
tag_rule = lambda tag: {"predicate_type": "minecraft:tag_match", "tag": f"minecraft:{tag}"}
def ore(name, block, target, size, count, low, high):
    targets = [{"state": f"cultivation:{block}", "target": t} for t in (target if isinstance(target, list) else [target])]
    write(f"{DATA}/worldgen/feature/{name}.json", {"type": "minecraft:ore", "discard_chance_on_air_exposure": 0.0, "size": size, "targets": targets})
    write(f"{DATA}/worldgen/placed_feature/{name}.json", {"feature": f"cultivation:{name}", "placement": [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": low, "max_inclusive": high}}, {"type": "minecraft:biome"}]})
at = lambda y: {"absolute": y}
STONE, DEEP = tag_rule("stone_ore_replaceables"), tag_rule("deepslate_ore_replaceables")
ore("low_grade_spirit_stone_ore", "low_grade_spirit_stone_ore", STONE, 7, 18, at(0), at(96))
ore("mid_grade_spirit_stone_ore", "mid_grade_spirit_stone_ore", DEEP, 5, 5, at(-64), at(8))
ore("mid_grade_spirit_stone_ore_vein", "mid_grade_spirit_stone_ore", DEEP, 5, 8, at(-64), at(8))
ore("nether_high_grade_spirit_stone_ore", "nether_high_grade_spirit_stone_ore", {"predicate_type": "minecraft:block_match", "block": "minecraft:netherrack"}, 4, 6, {"above_bottom": 8}, {"below_top": 8})
ore("high_grade_spirit_stone_ore", "high_grade_spirit_stone_ore", [STONE, DEEP], 4, 12, at(-64), at(319))
print("array data written")
