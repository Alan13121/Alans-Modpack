#!/usr/bin/env python3
"""Draws the pictures of the mechanisms mod: runes, the array beneath platforms, the points of light, switches, plaques and the ruler.
Pictures are only drawn when they do not exist yet (--force redraws them), because they may have been replaced by hand."""
import math, os, struct, sys, zlib

TEXTURES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "mechanism", "src", "main", "resources", "assets", "mechanism", "textures")
GLOW, PALE = (120, 236, 226), (226, 255, 249)
# The eight trigrams from below, 1 for a whole line.
TRIGRAMS = [(1, 1, 1), (1, 1, 0), (1, 0, 1), (1, 0, 0), (0, 1, 1), (0, 1, 0), (0, 0, 1), (0, 0, 0)]

def png(name, px):
    path = os.path.join(TEXTURES, name + ".png")
    if os.path.exists(path) and "--force" not in sys.argv: return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def empty(w, h): return [[(*GLOW, 0) for _ in range(w)] for _ in range(h)]

def runes():
    """Four strips for one block each: a thin line at the edge, and four signs beneath it."""
    px = empty(32, 32)
    # Seal-like signs, 5 wide and 5 high.
    signs = ["#.#.# ##### ..#.. ##### #...#", "##### #.... ###.# #...# #####", "..#.. ##### #.#.# ..#.. .###.", "#...# .#.#. ##### ..#.. #####"]
    order = [(0, "s0", 5, "s2"), ("s1", 3, "s3", 6), (7, "s2", 1, "s0"), ("s3", 4, "s1", 2)]
    for row, kinds in enumerate(order):
        for x in range(32): px[row * 8][x] = (*GLOW, 210)
        for i, kind in enumerate(kinds):
            left, top = i * 8 + 1, row * 8 + 2
            for y in range(5):
                for x in range(5):
                    if isinstance(kind, str): on = signs[int(kind[1])].split()[y][x] == "#"
                    else: on = y % 2 == 0 and (TRIGRAMS[kind][2 - y // 2] or x != 2)
                    if on: px[top + y][left + x] = (*PALE, 235)
    png("entity/runes", px)

def array(n=128, fine=3):
    """Rings, the eight trigrams between them and a star of two squares."""
    def shine(x, y):
        r, angle = math.hypot(x, y), math.atan2(y, x)
        for ring, width in ((0.96, 0.014), (0.90, 0.007), (0.66, 0.010), (0.30, 0.010), (0.26, 0.005)):
            if abs(r - ring) < width: return 1
        for turn in (0, math.pi / 4):
            a, b = x * math.cos(turn) - y * math.sin(turn), x * math.sin(turn) + y * math.cos(turn)
            if abs(max(abs(a), abs(b)) - 0.465) < 0.007: return 0.75
        sector = round(angle / (math.pi / 4))
        side, out = r * math.sin(angle - sector * math.pi / 4), r * math.cos(angle - sector * math.pi / 4)
        for line in range(3):
            if abs(out - (0.72 + line * 0.06)) < 0.016 and abs(side) < 0.12 and (TRIGRAMS[sector % 8][line] or abs(side) > 0.025): return 1
        if 0.90 < r < 0.96 and abs(math.remainder(angle, math.pi / 24)) * r < 0.006: return 0.6
        return 0
    px = []
    for j in range(n):
        row = []
        for i in range(n):
            light = sum(shine(((i + (a + 0.5) / fine) / n * 2 - 1), ((j + (b + 0.5) / fine) / n * 2 - 1)) for a in range(fine) for b in range(fine)) / fine ** 2
            row.append((*(GLOW[k] + (PALE[k] - GLOW[k]) * light * 0.6 for k in range(3)), 225 * min(1, light * 1.4)))
        px.append(row)
    png("entity/array", px)

def mote(n=8):
    px = empty(n, n)
    for y in range(n):
        for x in range(n):
            d = math.hypot(x - (n - 1) / 2, y - (n - 1) / 2) / (n / 2)
            px[y][x] = (255, 255, 255, 255 if d < 0.3 else max(0, 1 - d) ** 1.6 * 230)
    png("particle/mote", px)

# --- blocks and items

WOOD, BRONZE, JADE = (124, 82, 48), (176, 126, 66), (96, 196, 178)

def shade(c, f): return tuple(v * f for v in c)
def noise(x, y, k): return ((x * 7349 + y * 9151 + k * 3571) * 2654435761 >> 13) % 1000 / 1000

def panel():
    """Planks in a frame, joined without a nail."""
    px = []
    for y in range(16):
        row = []
        for x in range(16):
            rim = min(x, y, 15 - x, 15 - y)
            grain = 0.9 + 0.16 * noise(x // 5 if rim else x, y, 1) + 0.05 * noise(x, y, 2)
            c = shade(WOOD, grain * (0.68 if rim == 0 else 0.86 if rim == 1 else 0.6 if y in (5, 10) else 1.06))
            # Mortises where the frame meets.
            if rim < 2 and x in (0, 1, 14, 15) and y in (0, 1, 14, 15) and (x in (1, 14)) == (y in (1, 14)): c = shade(WOOD, 0.5)
            row.append((*c, 255))
        px.append(row)
    return px

SIGNS = {
    # A ring, the four corners of a tile, and an axis: press, step, turn.
    "hidden_button": ["..####..", ".#....#.", "#..##..#", "#.####.#", "#.####.#", "#..##..#", ".#....#.", "..####.."],
    "hidden_plate": ["###..###", "#......#", "#.####.#", "..#..#..", "..#..#..", "#.####.#", "#......#", "###..###"],
    "hidden_lever": ["...##...", "..####..", "...##...", "...##...", "...##...", "#..##..#", "########", ".######."],
}

def switches():
    png("block/panel", panel())
    for name, sign in SIGNS.items():
        for on in (False, True):
            px = panel()
            for y in range(8):
                for x in range(8):
                    if sign[y][x] != "#": continue
                    c = shade(PALE if (x + y) % 3 == 0 else GLOW, 1) if on else shade(BRONZE, 0.85 + 0.35 * (7 - y) / 7 + 0.1 * noise(x, y, 3))
                    px[y + 4][x + 4] = (*c, 255)
            png("block/" + name + ("_on" if on else ""), px)

def floor_sign():
    """Seen through the middle: 12 wide and 10 high, with room for a name."""
    for on in (False, True):
        px = [[(*shade(WOOD, 0.8 + 0.1 * noise(x, y, 4)), 255) for x in range(16)] for y in range(16)]
        for y in range(3, 13):
            for x in range(2, 14):
                rim = min(x - 2, y - 3, 13 - x, 12 - y)
                if rim == 0: c = shade(BRONZE, 0.75 + 0.3 * noise(x, y, 5))
                elif rim == 1: c = GLOW if on else shade(WOOD, 0.55)
                else: c = shade((226, 208, 164), (1.05 if on else 0.94) + 0.05 * noise(x // 4, y, 6))
                px[y][x] = (*c, 255)
        png("block/floor_sign" + ("_on" if on else ""), px)

def ruler():
    """An old carpenter's ruler of bronze, with lucky and unlucky lengths marked in jade, and a ring at its end."""
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    def dot(x, y, c):
        if 0 <= x < 16 and 0 <= y < 16: px[y][x] = (*c, 255)
    for i in range(12):
        x, y = 3 + i, 12 - i
        for dx, dy, light in ((0, 0, 1.0), (1, 0, 0.92), (-1, 0, 1.28), (0, -1, 1.28), (1, 1, 0.6), (0, 1, 0.75)): dot(x + dx, y + dy, shade(BRONZE, light))
    for i in range(1, 11):
        x, y = 3 + i, 12 - i
        if i % 3 == 1: dot(x, y, GLOW), dot(x + 1, y, JADE)
        elif i % 3 == 2: dot(x, y, shade(BRONZE, 0.5))
    for x, y in ((1, 12), (0, 13), (0, 14), (1, 15), (2, 15), (3, 14)): dot(x, y, shade(JADE, 0.8 if y > 13 else 1.1))
    png("item/ruler", px)

runes()
array()
mote()
switches()
floor_sign()
ruler()
