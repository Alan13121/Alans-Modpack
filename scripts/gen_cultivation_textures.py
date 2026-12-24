#!/usr/bin/env python3
"""Generates the sword qi crescent for the cultivation mod (no image libraries needed).
Only writes files that do not exist yet; use --force to regenerate."""
import math, os, struct, sys, zlib

OUT = os.path.join(os.path.dirname(__file__), "..", "mods", "cultivation", "src", "main", "resources", "assets", "cultivation", "textures", "entity")
W, H = 32, 16

def png(path, px):
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in px)
    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 6, 0, 0, 0))
                           + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def sword_qi():
    """The top edge of the image is the front of the crescent; bright rim, fading tail."""
    px = [[[0, 0, 0, 0] for _ in range(W)] for _ in range(H)]
    for x in range(W):
        side = (x + 0.5 - W / 2) / (W / 2)
        front = 1 + 11 * side * side
        thick = 5.5 * math.sqrt(max(0, 1 - side * side)) + 0.8
        for y in range(H):
            depth = y + 0.5 - front
            if 0 <= depth <= thick:
                fade = 1 - depth / thick
                px[y][x] = [int(120 + 135 * fade), int(200 + 55 * fade), 255, int(70 + 185 * fade)]
    return px

for name, make in {"sword_qi": sword_qi}.items():
    path = os.path.join(OUT, name + ".png")
    if os.path.exists(path) and "--force" not in sys.argv: print("kept", name)
    else: png(path, make()); print("wrote", name)
