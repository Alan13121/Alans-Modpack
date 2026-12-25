#!/usr/bin/env python3
"""Generates the refining forge and the treasures: pictures, models, recipe and loot.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them).
The mineable tag is written by gen_cultivation_alchemy.py."""
import json, math, os, random, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")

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
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def empty(): return [[[0, 0, 0, 0] for _ in range(16)] for _ in range(16)]
def shade(c, f): return [v * f for v in c] + [255]

def item(name, model): write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": model}})

def flat(name, px):
    tex("item", name, px)
    write(f"{ASSETS}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cultivation:item/{name}"}})
    item(name, f"cultivation:item/{name}")

FACES = ("north", "south", "east", "west", "up", "down")
def box(x0, y0, z0, x1, y1, z1, side, end=None):
    """A box whose pictures are cut out where it stands, so nothing is stretched. Larger ones start over at the edge."""
    def uv(a0, b0, a1, b1):
        w, h = min(16, a1 - a0), min(16, b1 - b0)
        a, b = max(0, min(16 - w, a0)), max(0, min(16 - h, b0))
        return [a, b, a + w, b + h]
    faces = {}
    for f in FACES:
        across = (x0, z0, x1, z1) if f in ("up", "down") else (x0, 16 - y1, x1, 16 - y0) if f in ("north", "south") else (z0, 16 - y1, z1, 16 - y0)
        faces[f] = {"uv": uv(*across), "texture": "#" + (end if end and f in ("up", "down") else side)}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}

# --- the bell
def bell():
    px, bronze = empty(), (214, 160, 62)
    shape = {2: (7, 8), 3: (6, 9), 4: (5, 10), 5: (4, 11), 6: (4, 11), 7: (4, 11), 8: (4, 11), 9: (3, 12), 10: (3, 12), 11: (2, 13), 12: (1, 14)}
    for y, (l, r) in shape.items():
        for x in range(l, r + 1):
            f = 0.55 if x in (l, r) or y == 12 else 1.35 - 0.7 * (x - l) / (r - l)
            px[y][x] = shade(bronze, f)
    for x, y in ((7, 0), (8, 0), (6, 1), (9, 1)): px[y][x] = shade((150, 40, 36), 1)
    # A band, and a soul in the middle.
    for x in range(5, 11): px[10][x] = shade((120, 78, 30), 1)
    for x, y in ((7, 5), (8, 5), (6, 6), (9, 6), (6, 7), (9, 7), (7, 8), (8, 8), (7, 6), (8, 7)): px[y][x] = shade((110, 235, 225), 1)
    for x in (7, 8): px[13][x] = shade((92, 60, 26), 1); px[14][x] = shade((92, 60, 26), 0.7)
    return px
flat("soul_bell", bell())

# --- the boat in the hand
def boat():
    px = empty()
    wood, sail = (150, 98, 56), (226, 240, 246)
    for y, (l, r) in {10: (1, 14), 11: (2, 13), 12: (3, 12), 13: (5, 10)}.items():
        for x in range(l, r + 1): px[y][x] = shade(wood, 0.6 if x in (l, r) or y == 13 else 1.2 if y == 10 else 0.95)
    px[9][0] = shade(wood, 1.1); px[9][15] = shade(wood, 1.1); px[9][1] = shade(wood, 0.8); px[9][14] = shade(wood, 0.8)
    for y in range(1, 10): px[y][7] = shade((96, 62, 36), 1)
    for y in range(2, 9):
        for x in range(8, 8 + min(6, y)): px[y][x] = shade(sail, 0.8 if y % 2 else 1)
    for x, y in ((2, 14), (3, 14), (4, 14), (6, 15), (7, 15), (8, 15), (9, 14), (11, 14), (12, 14), (13, 14)): px[y][x] = [200, 236, 255, 190]
    return px
flat("flying_boat", boat())

# The one people sit in: two blocks long, bow to the south, a lantern at the prow and cloud-white fins.
write(f"{ASSETS}/models/item/flying_boat_vessel.json", {"textures": {"particle": "minecraft:block/spruce_planks", "wood": "minecraft:block/spruce_planks", "dark": "minecraft:block/dark_oak_planks",
        "gold": "minecraft:block/gold_block", "fin": "minecraft:block/white_wool", "light": "minecraft:block/sea_lantern"},
    "elements": [
        box(1, 0, -6, 15, 2, 22, "dark"),
        box(-1, 2, -6, 1, 7, 22, "wood"), box(15, 2, -6, 17, 7, 22, "wood"),
        box(1, 2, -8, 15, 8, -6, "wood"), box(1, 2, 22, 15, 7, 24, "wood"),
        # Prow and stern sweep up.
        box(4, 3, 24, 12, 9, 27, "wood"), box(6, 7, 27, 10, 13, 29, "dark"), box(5, 5, -11, 11, 12, -8, "wood"),
        box(6.5, 13, 26.5, 9.5, 16, 29.5, "light"),
        box(-1.5, 7, -7, 1, 8, 23, "gold"), box(15, 7, -7, 17.5, 8, 23, "gold"),
        box(-10, 4, -2, -1, 5, 10, "fin"), box(17, 4, -2, 26, 5, 10, "fin"),
        box(-14, 5, -4, -10, 6, 5, "fin"), box(26, 5, -4, 30, 6, 5, "fin")]})
item("flying_boat_vessel", "cultivation:item/flying_boat_vessel")

# --- the seal: jade below, a gold rim and a crouching beast on top. Falls as large as the ground it hits.
def jade():
    rng, px = random.Random("jade"), empty()
    for y in range(16):
        for x in range(16):
            v = 1 + rng.uniform(-0.05, 0.05) + 0.1 * math.sin((x + y * 0.6) * 0.9)
            px[y][x] = shade((58, 128, 104), v)
    return px
def face():
    """The side that hits: red paste and seal script."""
    px = [[shade((176, 34, 30), 1) for _ in range(16)] for _ in range(16)]
    for y, row in enumerate(["", "", "  ####  ######  ", "  #  #  #    #  ", "  ####  # ## #  ", "  #     # #  #  ", "  ####  ######  ", "                ", "  ######  #  #  ", "  #    #  ####  ", "  # ## #     #  ", "  # #  #  ####  ", "  ######  #     ", "          ####  "]):
        for x, c in enumerate(row):
            if c == "#": px[y][x] = shade((246, 214, 160), 1)
    return px
tex("block", "heaven_seal_jade", jade()); tex("block", "heaven_seal_face", face())
seal = [box(0, 0, 0, 16, 9, 16, "jade"), box(1, 9, 1, 15, 10, 15, "gold"), box(4, 10, 3, 12, 14, 12, "jade"), box(5, 11, 11, 11, 16, 15, "jade"), box(5, 14, 4, 7, 15, 10, "gold"), box(9, 14, 4, 11, 15, 10, "gold")]
seal[0]["faces"]["down"] = {"uv": [0, 0, 16, 16], "texture": "#face"}
write(f"{ASSETS}/models/item/heaven_seal.json", {"parent": "minecraft:block/block", "textures": {"particle": "#jade", "jade": "cultivation:block/heaven_seal_jade", "face": "cultivation:block/heaven_seal_face", "gold": "minecraft:block/gold_block"}, "elements": seal})
item("heaven_seal", "cultivation:item/heaven_seal")

# --- the forge
write(f"{ASSETS}/models/block/refining_forge.json", {"parent": "minecraft:block/block", "textures": {"particle": "#stone", "stone": "minecraft:block/polished_deepslate", "copper": "minecraft:block/cut_copper",
        "iron": "minecraft:block/anvil", "fire": "minecraft:block/magma"},
    "elements": [box(1, 0, 1, 15, 3, 15, "stone"), box(3, 3, 3, 13, 8, 13, "copper"), box(0, 8, 0, 16, 12, 16, "stone"),
        box(3, 12, 3, 13, 12.5, 13, "fire"),
        box(0, 12, 0, 16, 14, 3, "copper"), box(0, 12, 13, 16, 14, 16, "copper"), box(0, 12, 3, 3, 14, 13, "copper"), box(13, 12, 3, 16, 14, 13, "copper"),
        box(5, 12.5, 6, 11, 14, 10, "iron")]})
write(f"{ASSETS}/blockstates/refining_forge.json", {"variants": {"": {"model": "cultivation:block/refining_forge"}}})
item("refining_forge", "cultivation:block/refining_forge")
write(f"{DATA}/loot_table/blocks/refining_forge.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "condition": {"type": "minecraft:survives_explosion"},
    "entries": [{"type": "minecraft:item", "name": "cultivation:refining_forge"}]}]})
write(f"{DATA}/recipe/refining_forge.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["CSC", "CFC", "DDD"],
    "key": {"C": "minecraft:copper_ingot", "S": "cultivation:low_grade_spirit_stone", "F": "minecraft:blast_furnace", "D": "minecraft:cobbled_deepslate"}, "result": {"id": "cultivation:refining_forge"}})
print("treasure data written")
