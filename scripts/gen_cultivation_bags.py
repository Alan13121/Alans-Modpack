#!/usr/bin/env python3
"""Generates the storage bags: pictures, models and recipes.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them)."""
import json, os, random, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")

def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: f.write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

def tex(name, px):
    path = os.path.join(ASSETS, "textures", "item", name + ".png")
    if os.path.exists(path) and "--force" not in sys.argv: return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

# grade: (cloth, cord and seal in the colour of its spirit stone, material besides the bag, how many)
BAGS = [("low", (134, 98, 62), (205, 214, 218)), ("mid", (66, 110, 92), (120, 235, 190)), ("high", (54, 82, 140), (120, 185, 255)),
        ("supreme", (92, 56, 132), (215, 145, 255)), ("immortal", (150, 44, 44), (255, 212, 90))]
NEEDED = [0, 4, 4, 2, 1]
STONES = ["low_grade", "mid_grade", "high_grade", "supreme", "immortal"]

# From top to bottom: first and last column of cloth in each row. The cord runs across row 5.
SHAPE = {1: (5, 10), 2: (4, 11), 3: (5, 10), 4: (6, 9), 5: (5, 10), 6: (4, 11), 7: (3, 12), 8: (2, 13), 9: (2, 13), 10: (1, 14), 11: (1, 14), 12: (1, 14), 13: (2, 13), 14: (3, 12)}
SEAL = {(7, 8), (8, 8), (6, 9), (9, 9), (5, 10), (7, 10), (8, 10), (10, 10), (5, 11), (7, 11), (8, 11), (10, 11), (6, 12), (9, 12), (7, 13), (8, 13)}

def bag(name, cloth, cord):
    rng, px = random.Random(name), [[[0, 0, 0, 0] for _ in range(16)] for _ in range(16)]
    for y, (left, right) in SHAPE.items():
        for x in range(left, right + 1):
            edge = x in (left, right) or y in (1, 14)
            f = 0.55 if edge else 1.25 - 0.55 * (x - left) / (right - left)
            px[y][x] = [c * f * rng.uniform(0.94, 1.06) for c in cloth] + [255]
            if y == 5: px[y][x] = [c * (0.7 if edge else 1) for c in cord] + [255]
            elif (x, y) in SEAL: px[y][x] = [c * 0.95 for c in cord] + [255]
    for x, y in ((11, 5), (12, 6), (12, 7)): px[y][x] = [c * 0.85 for c in cord] + [255]
    return px

for i, (grade, cloth, cord) in enumerate(BAGS):
    name = f"{grade}_storage_bag"
    stone = f"cultivation:{STONES[i]}_spirit_stone"
    tex(name, bag(name, cloth, cord))
    write(f"{ASSETS}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cultivation:item/{name}"}})
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": f"cultivation:item/{name}"}})
    if i == 0:
        write(f"{DATA}/recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["TST", "L L", "LLL"],
            "key": {"T": "minecraft:string", "S": stone, "L": "minecraft:leather"}, "result": {"id": f"cultivation:{name}"}})
    else:
        # Keeps what the old bag remembers, so the contents and the owner stay.
        write(f"{DATA}/recipe/{name}.json", {"type": "minecraft:crafting_transmute", "category": "misc", "input": f"cultivation:{BAGS[i - 1][0]}_storage_bag",
            "material": stone, "material_count": {"min": NEEDED[i], "max": NEEDED[i]}, "result": {"id": f"cultivation:{name}"}})
print("storage bag data written")
