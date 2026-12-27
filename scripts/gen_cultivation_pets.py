#!/usr/bin/env python3
"""Generates the ring that tames spirit pets: picture, model and recipe.
Data files are always rewritten; the picture only when it does not exist yet (--force redraws it)."""
import json, math, os, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")
NAME = "spirit_pet_ring"
# Metal, wood, water, fire, earth: one bead for each kind of beast.
BEADS = [(226, 226, 236), (92, 190, 84), (70, 130, 224), (232, 92, 48), (176, 128, 70)]

def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f: f.write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

def tex(px):
    path = os.path.join(ASSETS, "textures", "item", NAME + ".png")
    if os.path.exists(path) and "--force" not in sys.argv: return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def ring():
    px = [[[0, 0, 0, 0] for _ in range(16)] for _ in range(16)]
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            if not 4.4 <= r <= 7.1: continue
            # A golden band lit from the upper left, dark at both edges.
            light = 1.05 - 0.035 * (dx + dy)
            if r < 5.1 or r > 6.5: light *= 0.62
            px[y][x] = [246 * light, 198 * light, 72 * light, 255]
    for i, colour in enumerate(BEADS):
        angle = -math.pi / 2 + i * math.pi * 2 / 5
        cx, cy = 7.5 + math.cos(angle) * 5.8, 7.5 + math.sin(angle) * 5.8
        x0, y0 = min(14, max(0, round(cx - 0.5))), min(14, max(0, round(cy - 0.5)))
        for x, y, light in ((x0, y0, 1.2), (x0 + 1, y0, 1), (x0, y0 + 1, 0.95), (x0 + 1, y0 + 1, 0.7)): px[y][x] = [c * light for c in colour] + [255]
    return px

tex(ring())
write(f"{ASSETS}/models/item/{NAME}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cultivation:item/{NAME}"}})
write(f"{ASSETS}/items/{NAME}.json", {"model": {"type": "minecraft:model", "model": f"cultivation:item/{NAME}"}})
write(f"{DATA}/recipe/{NAME}.json", {"type": "minecraft:crafting_shapeless", "category": "equipment",
    "ingredients": ["minecraft:lead"] + ["minecraft:gold_ingot"] * 4, "result": {"id": f"cultivation:{NAME}"}})
print("spirit pet data written")
