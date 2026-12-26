#!/usr/bin/env python3
"""Draws the light that flows over a golden body. The picture is only made when it does not exist yet (--force redraws it)."""
import math, os, struct, sys, zlib

PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources",
    "assets", "cultivation", "textures", "entity", "golden_body.png")
SIZE = 64

def png(path, px):
    if os.path.exists(path) and "--force" not in sys.argv: return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def light():
    """Added on top of the skin, so dark means nothing. Every wave has a whole number of periods: the edges have to meet."""
    turn = math.pi * 2 / SIZE
    def glow(x, y):
        wave = math.sin((x + y * 2) * turn * 2 + math.sin(y * turn * 3) * 1.2) * 0.5 + math.sin((x * 3 - y) * turn + math.sin(x * turn * 2)) * 0.5
        return 0.22 + 0.55 * max(0, wave) ** 2
    return [[[255 * glow(x, y), 176 * glow(x, y), 48 * glow(x, y), 255] for x in range(SIZE)] for y in range(SIZE)]

png(PATH, light())
print("body data written")
