#!/usr/bin/env python3
"""Generates the blood altar (pictures, model, recipe, loot) and the horns and wings of the heavenly demon.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them).
The mineable tag is written by gen_cultivation_alchemy.py."""
import json, math, os, random, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")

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

STONE, GOLD, BLOOD = (44, 38, 50), (214, 168, 70), (168, 14, 26)
def stone(rng, x, y, f=1.0): return [v * f * (1 + rng.uniform(-0.12, 0.12)) for v in STONE] + [255]

def top():
    rng, px = random.Random("top"), []
    for y in range(16):
        row = []
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            edge = min(x, y, 15 - x, 15 - y)
            p = stone(rng, x, y, 1.35 if edge == 0 else 1.0)
            if 5.0 <= d < 6.1: p = [v * (1 + rng.uniform(-0.1, 0.1)) for v in GOLD] + [255]
            if d < 5.0:
                wave = 0.85 + 0.25 * math.sin(x * 1.1 + math.sin(y * 0.9) * 2)
                p = [v * wave for v in BLOOD] + [255]
            row.append(p)
        px.append(row)
    # channels that lead the blood in from the corners
    for i in range(1, 4):
        for a, b in ((i, i), (15 - i, i), (i, 15 - i), (15 - i, 15 - i)): px[b][a] = [v * 0.9 for v in BLOOD] + [255]
    return px

def side():
    rng, px = random.Random("side"), []
    for y in range(16):
        row = []
        for x in range(16):
            p = stone(rng, x, y, 1.35 if y == 8 else 0.7 if y in (11, 15) else 1.0)
            if y == 10 and x % 4 in (1, 2): p = list(GOLD) + [255]
            row.append(p)
        px.append(row)
    for x, length in ((2, 3), (6, 5), (7, 3), (11, 6), (13, 2)):   # what ran over
        for y in range(8, 8 + length): px[y][x] = [v * (1.1 - (y - 8) * 0.06) for v in BLOOD] + [255]
    return px

png(os.path.join(ASSETS, "textures", "block", "blood_altar_top.png"), top())
png(os.path.join(ASSETS, "textures", "block", "blood_altar_side.png"), side())
write(f"{ASSETS}/models/block/blood_altar.json", {"parent": "minecraft:block/block",
    "textures": {"particle": "#side", "side": "cultivation:block/blood_altar_side", "top": "cultivation:block/blood_altar_top", "bottom": "minecraft:block/polished_blackstone"},
    "elements": [{"from": [0, 0, 0], "to": [16, 8, 16], "faces": {
        "up": {"texture": "#top", "uv": [0, 0, 16, 16]}, "down": {"texture": "#bottom", "uv": [0, 0, 16, 16], "cullface": "down"},
        **{f: {"texture": "#side", "uv": [0, 8, 16, 16]} for f in ("north", "south", "east", "west")}}}]})
write(f"{ASSETS}/blockstates/blood_altar.json", {"variants": {"": {"model": "cultivation:block/blood_altar"}}})
write(f"{ASSETS}/items/blood_altar.json", {"model": {"type": "minecraft:model", "model": "cultivation:block/blood_altar"}})
write(f"{DATA}/loot_table/blocks/blood_altar.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "condition": {"type": "minecraft:survives_explosion"},
    "entries": [{"type": "minecraft:item", "name": "cultivation:blood_altar"}]}]})
write(f"{DATA}/recipe/blood_altar.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["RGR", "OOO"],
    "key": {"R": "minecraft:redstone_block", "G": "minecraft:gold_ingot", "O": "minecraft:obsidian"}, "result": {"id": "cultivation:blood_altar"}})

def demon():
    """64 x 64: horns in the first rows, one wing (22 x 24) from (0, 16) on, its front with the root on the right."""
    rng = random.Random("demon")
    px = [[[0, 0, 0, 0] for _ in range(64)] for _ in range(64)]
    for y in range(8):
        for x in range(64):
            f = (1.3 - (y % 7) * 0.09) * (1 + rng.uniform(-0.08, 0.08))
            px[y][x] = [v * f for v in ((58, 14, 20) if x < 20 else (40, 12, 20))] + [255]
    w, h = 22, 24
    # Bones fan out from the root; the skin between them ends in arcs.
    root, tips = (21, 9), [(1, 1), (0, 13), (6, 21), (14, 23)]
    def skin(x, y):
        a = math.atan2(y - root[1], root[0] - x)
        angles = [math.atan2(ty - root[1], root[0] - tx) for tx, ty in tips]
        reach = [math.hypot(root[0] - tx, ty - root[1]) for tx, ty in tips]
        if a < angles[0] or a > angles[-1]: return False
        for i in range(3):
            if angles[i] <= a <= angles[i + 1]:
                t = (a - angles[i]) / (angles[i + 1] - angles[i])
                return math.hypot(root[0] - x, y - root[1]) <= (reach[i] * (1 - t) + reach[i + 1] * t) * (1 - 0.26 * math.sin(math.pi * t))
        return False
    face = [[None] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            if skin(x, y):
                f = 0.75 + 0.5 * (x / w) + rng.uniform(-0.08, 0.08)
                face[y][x] = [v * f for v in (134, 14, 26)] + [255]
    for tx, ty in tips:
        n = 48
        for i in range(n + 1):
            x, y = round(root[0] + (tx - root[0]) * i / n), round(root[1] + (ty - root[1]) * i / n)
            face[y][x] = [v * (1 + rng.uniform(-0.1, 0.1)) for v in (46, 14, 22)] + [255]
    for y in range(h):
        for x in range(w):
            if face[y][x]:
                px[16 + y][x] = face[y][x]                 # front of a box without depth
                px[16 + y][w + (w - 1 - x)] = face[y][x]   # back, mirrored so both sides agree
    return px
png(os.path.join(ASSETS, "textures", "entity", "heavenly_demon.png"), demon())
print("demon data written")
