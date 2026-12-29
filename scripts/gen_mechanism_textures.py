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

# --- puppets. The places on the picture are those in PuppetModel.

PALE_WOOD, HAIR, CLOTH, HEM, SASH = (206, 164, 112), (58, 40, 34), (62, 84, 112), (206, 196, 168), (150, 58, 48)
PAPER, INK, CINNABAR = (232, 206, 120), (70, 58, 50), (186, 44, 32)

def boxed(px, u, v, w, h, d, paint):
    """Paints the six sides of a box where the game looks for them. @param paint gets the side, the place on it and its size, and returns a colour or None"""
    for side, left, top, wide, high in (("top", d, 0, w, d), ("bottom", d + w, 0, w, d), ("right", 0, d, d, h), ("front", d, d, w, h), ("left", d + w, d, d, h), ("back", 2 * d + w, d, w, h)):
        for y in range(high):
            for x in range(wide):
                c = paint(side, x, y, wide, high)
                if c is not None: px[v + top + y][u + left + x] = (*c[:3], c[3] if len(c) > 3 else 255)

LIGHT = {"top": 1.1, "bottom": 0.72, "front": 1.0, "back": 0.94, "right": 0.9, "left": 0.9}

def wood(base, k=0, ends=True):
    """Carved wood: the grain runs down, and the ends are darker where they meet a joint."""
    def paint(side, x, y, w, h):
        f = LIGHT[side] * (0.93 + 0.12 * noise(x, y // 3 + k, 11 + k) + 0.04 * noise(x, y, 12 + k))
        if ends and side not in ("top", "bottom") and y in (0, h - 1): f *= 0.82
        return shade(base, f)
    return paint

def cloth(base, k=0, hem=True):
    def paint(side, x, y, w, h):
        f = LIGHT[side] * (0.94 + 0.08 * noise(x, y, 20 + k) + (0.05 if (x + y) % 2 else 0))
        if hem and side not in ("top", "bottom") and y == h - 1: return shade(HEM, 0.92 * f)
        return shade(base, f)
    return paint

def head(side, x, y, w, h):
    plain = grain(1, False)
    c = plain(side, x, y, w, h)
    line = {"front": 1, "right": 2 if x > 3 else 4, "left": 2 if x < 3 else 4, "back": 5}.get(side, 0)
    if side == "top" or side in ("front", "right", "left", "back") and y < line: return shade(HAIR, LIGHT[side] * (0.95 + 0.25 * noise(x, y // 2, 31)))
    if side == "front":
        # Quiet eyes, a little red on the cheeks, and the jaw of a puppet that can open.
        if y == 2 and x in (1, 5): return shade(HAIR, 1.2)
        if y == 3 and x in (1, 5): return (34, 26, 24)
        if y == 4 and x in (0, 6): return (214, 138, 104)
        if y >= 5 and x in (1, 5): return shade(SKIN, 0.84)
        if y == 5 and x in (2, 3, 4): return (150, 74, 60)
    if side in ("right", "left") and y in (3, 4) and x == 3: return shade(SKIN, 0.74)
    return c

def robe(side, x, y, w, h):
    c = cloth(COAT, 2, False)(side, x, y, w, h)
    if side == "bottom": return None
    if side == "top": return shade(HEM, 0.9) if 1 < x < 4 else c
    if side == "front":
        # Crossed over the chest, open where the jade is.
        if 2 <= x <= 3 and y < 5: return None
        if x in (1, 4) and y < 5 or y == 5 and x in (2, 3): return shade(HEM, 0.95)
    return c

SEAL = [".#..#.", "######", "..##..", ".####.", "#.##.#"]

# What the puppet that is being drawn is made of, and its coat.
SKIN, COAT, MADE_OF = PALE_WOOD, CLOTH, "wood"
BODIES = {"wood": (PALE_WOOD, CLOTH), "bamboo": ((176, 190, 98), (56, 104, 84)), "bronze": ((190, 128, 72), (112, 48, 52))}

def grain(k=0, ends=True):
    """The wood of the body; bamboo has knots, and bronze has gone green in places."""
    plain = wood(SKIN, k, ends)
    def paint(side, x, y, w, h):
        c = plain(side, x, y, w, h)
        if MADE_OF == "bamboo" and side not in ("top", "bottom"): return shade(c, 0.74 if y % 4 == 3 else 1.12 if y % 4 == 0 else 1.0)
        if MADE_OF == "bronze": return shade((96, 158, 132), LIGHT[side]) if noise(x // 2, y // 2, 80 + k) > 0.8 else shade(SKIN, LIGHT[side] * (0.95 + 0.12 * noise(x, y, 81 + k)))
        return c
    return paint

def weave(k):
    """A basket of split bamboo."""
    return lambda side, x, y, w, h: shade((110, 78, 40), 0.7) if side == "top" else shade((198, 164, 92), LIGHT[side] * (1.12 if y == 0 else 0.98 if (x + y) % 2 else 0.78))

def puppet(made_of):
    global SKIN, COAT, MADE_OF
    MADE_OF, (SKIN, COAT) = made_of, BODIES[made_of]
    px = [[(0, 0, 0, 0)] * 64 for _ in range(64)]
    boxed(px, 0, 0, 7, 7, 7, head)
    boxed(px, 28, 0, 3, 2, 3, wood(HAIR, 3, False))
    boxed(px, 28, 5, 6, 1, 1, lambda side, x, y, w, h: shade(JADE, 1.15) if side in ("right", "left") or x in (0, 5) else shade(BRONZE, LIGHT[side] * 1.15))
    def talisman(side, x, y, w, h):
        if side not in ("front", "back"): return None
        if (x if side == "front" else w - 1 - x, y) in ((1, 0), (0, 1), (1, 2), (2, 3), (1, 4)): return CINNABAR
        return shade(PAPER, 0.96 + 0.08 * noise(x, y, 41))
    boxed(px, 42, 0, 3, 5, 0, talisman)
    boxed(px, 28, 8, 2, 1, 2, grain(4))
    boxed(px, 0, 14, 6, 7, 4, grain(5))
    boxed(px, 20, 14, 6, 7, 4, robe)
    boxed(px, 40, 14, 2, 2, 1, lambda side, x, y, w, h: (235, 235, 235))
    boxed(px, 0, 25, 6, 2, 4, lambda side, x, y, w, h: shade(BRONZE, 1.15) if side == "front" and x in (2, 3) else shade(SASH, LIGHT[side] * (1.08 if y == 0 else 0.86)))
    for u, w, h, d in ((20, 6, 4, 0), (32, 6, 5, 0), (44, 0, 4, 4)): boxed(px, u, 25, w, h, d, cloth(COAT, u))
    boxed(px, 0, 31, 2, 4, 2, grain(6))
    boxed(px, 8, 31, 2, 4, 2, grain(7))
    boxed(px, 16, 31, 2, 2, 3, lambda side, x, y, w, h: shade(HEM, 0.9) if y == h - 1 and side not in ("top", "bottom") else shade((52, 46, 50), LIGHT[side] * 1.05))
    boxed(px, 26, 31, 3, 1, 1, lambda side, x, y, w, h: shade(BRONZE, LIGHT[side] * (1.2 if side in ("right", "left") else 0.95)))
    boxed(px, 0, 37, 2, 4, 2, grain(8))
    boxed(px, 8, 37, 2, 4, 2, cloth(COAT, 9))
    boxed(px, 16, 37, 2, 5, 2, grain(10))
    boxed(px, 0, 44, 1, 1, 12, lambda side, x, y, w, h: shade(WOOD, LIGHT[side] * (1.05 + 0.2 * noise(x, y, 51))))
    boxed(px, 26, 37, 1, 8, 1, lambda side, x, y, w, h: shade(BRONZE, LIGHT[side] * (1.25 if y in (0, 7) else 1.0)))
    boxed(px, 30, 37, 1, 1, 1, lambda side, x, y, w, h: shade(BRONZE, 1.4))
    boxed(px, 34, 37, 2, 2, 2, lambda side, x, y, w, h: shade(JADE, LIGHT[side]) if side in ("right", "left") and x != y else shade(BRONZE, LIGHT[side] * 0.85))
    # The axe, the sickle with its short handle, the basket on the back, the pole and what hangs on it.
    boxed(px, 30, 44, 1, 5, 4, lambda side, x, y, w, h: shade(BRONZE, LIGHT[side] * (1.45 if y == h - 1 and side != "top" else 1.0)))
    boxed(px, 0, 57, 1, 1, 5, wood(WOOD, 52))
    boxed(px, 30, 53, 1, 1, 5, lambda side, x, y, w, h: shade(BRONZE, LIGHT[side] * 1.2))
    boxed(px, 42, 53, 1, 3, 1, lambda side, x, y, w, h: shade(BRONZE, LIGHT[side] * 1.4))
    boxed(px, 42, 44, 5, 6, 3, weave(53))
    boxed(px, 46, 53, 4, 4, 4, weave(54))
    boxed(px, 26, 62, 18, 1, 1, lambda side, x, y, w, h: shade((176, 176, 92), LIGHT[side] * (0.75 if x % 5 == 4 else 1.05)))
    boxed(px, 58, 44, 1, 5, 1, lambda side, x, y, w, h: (222, 208, 170))
    # The slip that floats over its head when it needs help.
    call = ["..#..", "..#..", "..#..", "..#..", ".....", "..#..", "....."]
    boxed(px, 48, 0, 5, 7, 0, lambda side, x, y, w, h: None if side not in ("front", "back") else CINNABAR if call[y][x] == "#" else shade(PAPER, 0.8 if x in (0, w - 1) or y in (0, h - 1) else 1.05))
    png("entity/puppet/" + made_of, px)
    # What shines, in white: it takes its colour from the jade.
    px = [[(255, 255, 255, 0)] * 64 for _ in range(64)]
    boxed(px, 40, 14, 2, 2, 1, lambda side, x, y, w, h: (255, 255, 255, 255 if side == "front" else 215))
    boxed(px, 20, 14, 6, 7, 4, lambda side, x, y, w, h: (255, 255, 255, 150) if side == "back" and 1 <= y <= 5 and SEAL[y - 1][x] == "#" else (255, 255, 255, 40) if side == "front" and y < 5 and x in (1, 4) else None)
    png("entity/puppet/glow", px)

def gear():
    """What the builder and the guard hold: a trowel and the box of an ink line, a repeating crossbow and a shield of wood."""
    px = [[(0, 0, 0, 0)] * 64 for _ in range(32)]
    boxed(px, 0, 0, 1, 4, 1, wood(WOOD, 71))
    boxed(px, 8, 0, 3, 5, 1, lambda side, x, y, w, h: None if side in ("front", "back") and y == h - 1 and x != 1 else shade(BRONZE, LIGHT[side] * (1.4 if x == 0 else 1.2)))
    boxed(px, 16, 0, 3, 3, 4, lambda side, x, y, w, h: shade((46, 38, 40), 1.1) if side == "top" and 0 < x < w - 1 and 0 < y < h - 1 else wood((110, 58, 40), 72)(side, x, y, w, h))
    boxed(px, 32, 0, 1, 2, 2, lambda side, x, y, w, h: shade(BRONZE, LIGHT[side] * 1.2))
    def shield(side, x, y, w, h):
        if side not in ("top", "bottom"): return shade(BRONZE, LIGHT[side])
        if x in (0, w - 1) or y in (0, h - 1): return shade(BRONZE, 0.95 + 0.2 * noise(x, y, 73))
        # A ring of cinnabar on boards.
        if round(math.hypot(x - 3.5, y - 4)) == 3: return shade(CINNABAR, 1.0)
        return shade(WOOD, (1.15 if x % 2 else 1.0) * (0.95 + 0.15 * noise(x, y, 74)))
    boxed(px, 0, 8, 8, 1, 9, shield)
    boxed(px, 36, 8, 2, 1, 2, lambda side, x, y, w, h: shade(JADE, LIGHT[side] * 1.1))
    boxed(px, 0, 20, 1, 10, 1, wood(WOOD, 75))
    boxed(px, 8, 20, 2, 4, 3, wood((110, 58, 40), 76))
    boxed(px, 20, 20, 9, 1, 1, lambda side, x, y, w, h: shade((176, 176, 92), LIGHT[side] * (0.8 if x % 3 == 1 else 1.05)))
    boxed(px, 20, 24, 1, 1, 1, lambda side, x, y, w, h: shade(BRONZE, 1.2))
    png("entity/puppet/gear", px)
    px = [[(0, 0, 0, 0)] * 32 for _ in range(32)]
    for x in range(16):
        for y in (1, 2): px[y][x] = (*shade((176, 176, 92), 1.05 if y == 1 else 0.85), 255)
        if x < 5:
            for y in (0, 3): px[y][x] = (*shade(JADE, 1.1 if y == 0 else 0.85), 255)
        if x > 12: px[1][x] = px[2][x] = (*shade(BRONZE, 1.4), 255)
    px[0][13] = px[3][13] = (*shade(BRONZE, 1.1), 255)
    for i in range(5):
        for u in (0, 5): px[5 + i][u + i] = px[9 - i][u + i] = (*shade(JADE, 1.0), 255)
    png("entity/puppet/bolt", px)

def scroll():
    """A drawing of a house, half rolled up between two rods."""
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(3, 13):
        for x in range(3, 13): px[y][x] = (*shade((230, 214, 172), 0.95 + 0.07 * noise(x, y, 81)), 255)
    for y, row in enumerate(["....#.....", "...###....", "..#####...", ".#######..", "..#...#...", "..#.#.#...", "..#.#.#...", ".#######.."]):
        for x, dot in enumerate(row):
            if dot == "#": px[4 + y][3 + x] = (*(shade(CINNABAR, 1.0) if y < 4 else shade((44, 74, 112), 1.0)), 255)
    for x in (1, 2, 13, 14):
        for y in range(1, 15): px[y][x] = (*(shade(JADE, 1.0) if y in (1, 14) else shade(WOOD, 1.2 if x in (1, 13) else 0.85)), 255)
    png("item/plan_scroll", px)

def puppet_items():
    """A puppet folded up, with the tool it holds, and the warrant: a wooden tag on a cord."""
    face = ["................", "....hhhhh.......", "...hhhhhhh......", "...hwwpwwh......", "...wewpwew......", "...wwwwwww......", "....wwmww.......", "...cchhhcc......", "..cccjJjccc.....", "..cwcjJjcwc.....", "..cwccccccw.....", "..wcsssssw......", "....ccccc.......", "....ww.ww.......", "....bb.bb.......", "................"]
    colours = {"h": HAIR, "w": PALE_WOOD, "p": PAPER, "e": (34, 26, 24), "m": (150, 74, 60), "c": CLOTH, "j": (255, 120, 90), "J": (255, 190, 160), "s": SASH, "b": (52, 46, 50)}
    tools = {
        "dig": {(11, 5): 1, (12, 4): 1, (13, 5): 1, (14, 6): 1, (12, 5): 0, (12, 6): 0, (11, 7): 0, (11, 8): 0, (11, 9): 0, (10, 3): 1},
        "fell": {(12, 3): 1, (13, 3): 1, (14, 4): 1, (13, 4): 1, (14, 5): 1, (13, 5): 1, (12, 4): 0, (12, 5): 0, (12, 6): 0, (11, 7): 0, (11, 8): 0, (11, 9): 0},
        "gather": {(12, 3): 1, (13, 3): 1, (14, 4): 1, (14, 5): 1, (14, 6): 1, (13, 7): 1, (11, 4): 1, (11, 7): 0, (12, 7): 0, (11, 8): 0, (11, 9): 0},
        "carry": {**{(x, 7): 2 for x in range(0, 16) if x < 3 or x > 9}, **{(x, y): 3 for x in (13, 14, 15) for y in (10, 11, 12)}, (14, 8): 4, (14, 9): 4, (0, 8): 4, (0, 9): 4, (0, 10): 3, (1, 10): 3, (0, 11): 3, (1, 11): 3, (0, 12): 3, (1, 12): 3}}
    tools["build"] = {(12, 3): 1, (11, 4): 1, (12, 4): 1, (13, 4): 1, (11, 5): 1, (12, 5): 1, (13, 5): 1, (12, 6): 0, (12, 7): 0, (11, 8): 0, (2, 8): 5, (3, 8): 5, (2, 9): 5, (3, 9): 6, (1, 9): 1, (4, 8): 4, (5, 7): 4}
    tools["guard"] = {**{(x, y): 0 for x in range(0, 5) for y in range(8, 14)}, **{(x, y): 1 for x in range(0, 5) for y in (7, 13)}, (2, 10): 7, (2, 9): 7, (1, 10): 7, (3, 10): 7, (2, 11): 7, (11, 9): 0, (12, 8): 0, (13, 7): 0, (14, 6): 0, (11, 5): 2, (12, 5): 2, (13, 5): 2, (15, 7): 2, (15, 8): 2, (15, 9): 2, (12, 7): 5, (13, 6): 5}
    shades = [WOOD, BRONZE, (176, 176, 92), (198, 164, 92), (222, 208, 170), (110, 58, 40), (46, 38, 40), CINNABAR]
    for name, tool in tools.items():
        px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
        for y in range(16):
            for x in range(16):
                key = face[y][x]
                if key != ".": px[y][x] = (*shade(colours[key], 0.92 + 0.14 * noise(x, y, 91)), 255)
        for (x, y), kind in tool.items(): px[y][x] = (*shade(shades[kind], 1.25 if kind == 1 else 1.0), 255)
        png("item/puppet_" + name, px)
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(4, 15):
        for x in range(4, 12):
            edge = x in (4, 11) or y in (4, 14)
            if edge and x in (4, 11) and y in (4, 14): continue
            px[y][x] = (*shade(BRONZE if edge else PALE_WOOD, 0.95 + 0.12 * noise(x, y, 92)), 255)
    for x, y in ((7, 6), (8, 6), (6, 7), (9, 7), (7, 8), (8, 8), (7, 9), (8, 9), (6, 10), (7, 10), (8, 10), (9, 10), (7, 11), (8, 11), (6, 12), (9, 12)): px[y][x] = (*CINNABAR, 255)
    for x, y in ((7, 3), (8, 3), (6, 2), (9, 2), (7, 1), (8, 1)): px[y][x] = (*SASH, 255)
    px[4][7] = px[4][8] = (*JADE, 255)
    png("item/warrant", px)

def bench():
    """The long table where puppets are made, with an open scroll on it."""
    def planks(k, dark=1.0):
        return [[(*shade(WOOD, dark * (0.72 if y % 5 == 4 else 1.0) * (0.92 + 0.16 * noise(x // 4 + y // 5, y, k) + 0.05 * noise(x, y, k + 1))), 255) for x in range(16)] for y in range(16)]
    png("block/bench_top", planks(61, 1.12))
    px = planks(63, 0.8)
    # The lower right quarter is bronze, the lower left one jade.
    for y in range(8, 16):
        for x in range(16): px[y][x] = (*(shade(JADE, 0.9 + 0.25 * noise(x, y, 65)) if x < 8 else shade(BRONZE, 0.85 + 0.3 * noise(x, y, 66))), 255)
    png("block/bench_side", px)
    # A drawing of a puppet with its measures, 16 wide and 10 high; below it the back of the paper and carved pale wood.
    figure = ["................", "......###.......", "..#...#.#...#...", "..#...###...###.", "..#..#####..#...", ".###.#.#.#..###.", "..#....#....#...", "..#...#.#...###.", "......#.#.......", "................"]
    px = []
    for y in range(16):
        row = []
        for x in range(16):
            c = shade((230, 214, 172), 0.95 + 0.07 * noise(x, y, 71))
            if y < 10 and figure[y][x] == "#": c = shade(INK, 1.1) if 4 < x < 10 else shade(CINNABAR, 0.95)
            if y >= 10: c = shade((206, 184, 136), 0.92 + 0.08 * noise(x, y, 72)) if x < 6 else wood(PALE_WOOD, 13, False)("front", x, y, 16, 16)
            # A face for the head that is not finished yet.
            if (x, y) in ((8, 12), (10, 12)): c = (60, 44, 38)
            if (x, y) == (9, 14): c = (150, 74, 60)
            row.append((*c, 255))
        px.append(row)
    png("block/bench_scroll", px)

runes()
array()
mote()
switches()
floor_sign()
ruler()
for made_of in BODIES: puppet(made_of)
gear()
scroll()
puppet_items()
bench()
