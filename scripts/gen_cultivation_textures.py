#!/usr/bin/env python3
"""Generates the entity textures of the cultivation mod (no image libraries needed).
Only writes files that do not exist yet; use --force to regenerate."""
import math, os, random, struct, sys, zlib

OUT = os.path.join(os.path.dirname(__file__), "..", "mods", "cultivation", "src", "main", "resources", "assets", "cultivation", "textures", "entity")
W, H = 32, 16

def png(path, px):
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in px)
    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0))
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

def empty(w, h): return [[[0, 0, 0, 0] for _ in range(w)] for _ in range(h)]

def leaf_blade():
    """A long pointed leaf with a bright edge; tip at the top."""
    px = empty(8, 16)
    for y in range(16):
        half = 3.6 * math.sin(math.pi * min(1, (y + 0.7) / 16)) ** 0.8
        for x in range(8):
            d = abs(x + 0.5 - 4)
            if d > half: continue
            px[y][x] = [200, 245, 150, 255] if d > half - 1 else [70, 130, 50, 255] if d < 0.6 else [105, 180, 70, 255]
    return px

def fire(t):
    """0 is the white-hot middle, 1 the dark red rim."""
    stops = [(255, 250, 200), (255, 205, 70), (255, 120, 25), (200, 40, 15)]
    t = max(0, min(0.999, t)) * 3
    a, b, f = stops[int(t)], stops[int(t) + 1], t - int(t)
    return [int(a[i] + (b[i] - a[i]) * f) for i in range(3)]

def phoenix_wing():
    """Shoulder at the left edge, leading edge at the top, feathers hanging down in points."""
    px = empty(32, 24)
    for x in range(32):
        u = x / 31
        top = 7 - 6 * math.sin(math.pi * min(1, u * 1.15) * 0.75) + 5 * u * u
        feather = 1 - abs((x % 5) - 2) / 3
        depth = (9 + 7 * math.sin(math.pi * (0.15 + 0.6 * u))) * (0.65 + 0.35 * feather) * (1 - 0.45 * u)
        for y in range(24):
            d = (y + 0.5 - top) / depth
            if 0 <= d <= 1: px[y][x] = fire(d * 0.8 + u * 0.25) + [int(245 - 95 * d)]
    return px

def phoenix_body():
    """Head at the top, a slim body and three long tail feathers."""
    px = empty(16, 40)
    for y in range(40):
        for x in range(16):
            d = abs(x + 0.5 - 8)
            if y < 6: half = 2.2 * math.sqrt(max(0, 1 - ((y - 3.5) / 3.6) ** 2)) + (0.6 if y < 2 else 0)
            elif y < 18: half = 1.5 + 2 * math.sin(math.pi * (y - 5) / 14)
            else:
                spread = (y - 18) / 22
                near = min(abs(x + 0.5 - 8 - side * 6 * spread) for side in (-1, 0, 1))
                if near <= 1.7 * (1 - spread * 0.55): px[y][x] = fire(0.35 + near * 0.2 + spread * 0.4) + [int(240 - 120 * spread)]
                continue
            if d <= half: px[y][x] = fire(d / max(half, 0.1) * 0.55) + [250]
    px[3][6] = px[3][9] = [60, 10, 10, 255]
    return px

def mud():
    """A puddle with an uneven rim, darker and wetter towards the middle."""
    rng = random.Random(7)
    waves = [(rng.uniform(0, 6.3), k, rng.uniform(0.01, 0.035)) for k in range(3, 9)]
    px = empty(64, 64)
    for y in range(64):
        for x in range(64):
            dx, dy = (x + 0.5 - 32) / 32, (y + 0.5 - 32) / 32
            r, a = math.hypot(dx, dy), math.atan2(dy, dx)
            rim = 0.93 + sum(s * math.sin(a * k + p) for p, k, s in waves)
            if r > rim: continue
            n = rng.randint(-9, 9) + int(8 * math.sin(r * 21 + math.sin(a * 3)))
            shade = 0.8 + 0.35 * r
            px[y][x] = [max(0, min(255, int(c * shade) + n)) for c in (84, 64, 44)] + [int(235 * min(1, (rim - r) * 9))]
    return px

def tree_spirit():
    """The iron golem's layout: bark everywhere, leaves on the head and the shoulders, two glowing eyes."""
    rng = random.Random(3)
    px = [[None] * 128 for _ in range(128)]
    streak = [rng.randint(-14, 14) for _ in range(128)]
    for y in range(128):
        for x in range(128):
            v = streak[x] + rng.randint(-7, 7) - (22 if (x * 7 + y // 9 * 5) % 13 == 0 else 0)
            px[y][x] = [max(0, min(255, c + v)) for c in (108, 82, 52)] + [255]
    def leaves(x0, y0, x1, y1, ragged=0):
        for x in range(x0, x1):
            end = y1 + (rng.randint(-ragged, ragged) if ragged else 0)
            for y in range(y0, end):
                v = rng.choice((-26, -10, 0, 12, 28))
                px[y][x] = [max(0, 66 + v // 2), max(0, min(255, 122 + v)), max(0, 44 + v // 2), 255]
    leaves(0, 0, 32, 11, 2)          # head: top and the upper part of every side
    leaves(0, 40, 58, 54, 2)         # chest: top and shoulders
    leaves(60, 21, 80, 31, 2)        # arms: shoulder ends
    leaves(60, 58, 80, 68, 2)
    for x in (9, 10, 13, 14):        # eyes on the front of the head (8..16, 8..18)
        for y in (12, 13): px[y][x] = [190, 255, 120, 255]
    return px

def sword_aura():
    """Soft light around a blade, brightest in the middle."""
    px = empty(16, 48)
    for y in range(48):
        for x in range(16):
            d = math.hypot((x + 0.5 - 8) / 8, (y + 0.5 - 24) / 24)
            fade = max(0, 1 - d) ** 1.4
            px[y][x] = [int(150 + 90 * fade), int(215 + 40 * fade), 255, int(230 * fade)]
    return px

def sword_tail():
    """The light a fine sword draws behind it: full at the top, thinning out towards the bottom."""
    px = empty(16, 64)
    for y in range(64):
        rest = 1 - (y + 0.5) / 64
        for x in range(16):
            fade = max(0, 1 - abs(x + 0.5 - 8) / (8 * (0.25 + 0.75 * rest))) * rest
            px[y][x] = [int(130 + 110 * fade), int(205 + 50 * fade), 255, int(220 * fade)]
    return px

def pale(px):
    """The same without a colour of its own, for the cores to dye."""
    return [[[255, 255, 255, a] for _, _, _, a in row] for row in px]

for name, make in {"sword_qi": sword_qi, "sword_aura": sword_aura, "sword_tail": sword_tail, "sword_aura_pale": lambda: pale(sword_aura()), "sword_tail_pale": lambda: pale(sword_tail()), "leaf_blade": leaf_blade, "phoenix_wing": phoenix_wing, "phoenix_body": phoenix_body, "mud": mud, "tree_spirit": tree_spirit}.items():
    path = os.path.join(OUT, name + ".png")
    if os.path.exists(path) and "--force" not in sys.argv: print("kept", name)
    else: png(path, make()); print("wrote", name)
