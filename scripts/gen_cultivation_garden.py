#!/usr/bin/env python3
"""Generates the spirit plants: pictures, models, loot and tags.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them).
The tag for axes is written by gen_cultivation_talismans.py, those against the dragon and the wither by gen_cultivation_secret.py."""
import colorsys, json, math, os, random, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")
MC_TAGS = os.path.join(ROOT, "data", "minecraft", "tags")
FACES = ("north", "south", "east", "west", "up", "down")

def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f: f.write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

def tex(kind, name, px):
    path = os.path.join(ASSETS, "textures", kind, name + ".png")
    if os.path.exists(path) and "--force" not in sys.argv: return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

HUES = 8
def turning(kind, name, draw):
    """One picture for each hue, which the game fades into each other. @param draw makes the picture from a function that dyes a color"""
    def dye(hue):
        def dyed(color):
            value, grey = max(color) / 255, 1 - min(color) / max(color)
            return [255 * c for c in colorsys.hsv_to_rgb(hue, min(1, 0.5 + 0.35 * grey), min(1, value))]
        return dyed
    tex(kind, name, [row for i in range(HUES) for row in draw(dye(i / HUES))])
    write(os.path.join(ASSETS, "textures", kind, name + ".png.mcmeta"), {"animation": {"interpolate": True, "frametime": 50}})

def empty(n=16): return [[[0, 0, 0, 0] for _ in range(n)] for _ in range(n)]
def item(name, model): write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": model}})

# --- pictures of blocks

def bark(name, base, moss):
    """Deep furrows that wander from side to side, with moss in some of them. Repeats in both directions."""
    rng, px = random.Random(name), empty()
    shift = [round(1.4 * math.sin(y / 16 * math.tau) + 0.8 * math.sin(y / 8 * math.tau + 1)) for y in range(16)]
    ridge = [0.62, 1.0, 1.2, 1.05, 0.7, 0.95, 1.22, 1.1, 0.86, 0.58, 1.02, 1.25, 1.0, 0.72, 1.12, 0.96]
    for y in range(16):
        for x in range(16):
            f = ridge[(x + shift[y]) % 16] * rng.uniform(0.92, 1.08)
            px[y][x] = [c * f for c in base] + [255]
    for _ in range(9):
        x, y = rng.randrange(16), rng.randrange(16)
        for step in range(rng.randrange(2, 5)):
            a, b = (x - shift[y]) % 16, (y + step) % 16
            px[b][a] = [c * rng.uniform(0.75, 1.05) for c in moss] + [255]
    # Knots and cracks across the grain.
    for _ in range(4):
        x, y = rng.randrange(16), rng.randrange(16)
        for step in range(3): px[y][(x + step) % 16] = [c * 0.5 for c in base] + [255]
    return px

def stalk(name, base, node):
    """Smooth and round, with a ring twice in every block. Only the middle half shows."""
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            u = (x % 8 - 3.5) / 4
            f = (1.12 - 0.42 * u * u - 0.1 * u) * rng.uniform(0.97, 1.03)
            ring = y % 8
            color = node if ring in (0, 7) else base
            px[y][x] = [c * f * (1.16 if ring == 0 else 0.62 if ring == 7 else 1.07 if ring == 1 else 1) for c in color] + [255]
    return px

def stem(name, base, light):
    """Fresh and smooth, with fine ribs from bottom to top."""
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            f = (0.86, 1.0, 1.12, 1.0)[x % 4] * rng.uniform(0.97, 1.03)
            px[y][x] = [c * f for c in (light if x % 4 == 2 and rng.random() < 0.7 else base)] + [255]
    for _ in range(5): px[rng.randrange(16)][rng.randrange(16)] = [c * 0.7 for c in base] + [255]
    return px

def blades(name, dark, light, edge, count):
    """Leaves like drawn swords: a bright edge, a dark spine, a sharp point."""
    rng, px = random.Random(name), empty()
    for i in range(count):
        x, y = 8 + rng.uniform(-2, 2), 15 - rng.uniform(0, 5)
        lean, length = (-1 if i % 2 else 1) * rng.uniform(0.25, 1.05), rng.uniform(8, 13)
        for step in range(int(length * 2)):
            t = step / (length * 2)
            a, b = x + lean * step / 2, y - step / 2 + 5 * t * t * abs(lean)
            wide = 2 if 0.15 < t < 0.7 else 1
            for w in range(wide):
                cx, cy = int(a) + w, int(b)
                if 0 <= cx < 16 and 0 <= cy < 16: px[cy][cx] = [c * (1.1 - 0.25 * t) for c in (edge if w or t > 0.85 else light if i % 3 else dark)] + [255]
    return px

def pad(name, dark, light):
    """The upper side of a lotus leaf: fine veins, a waxy sheen. Repeats, since a leaf is many blocks wide."""
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            t = 0.35 + 0.18 * math.sin((x + y) / 16 * math.tau) + 0.14 * math.sin((x - 2 * y) / 16 * math.tau) + rng.uniform(-0.06, 0.06)
            if (x + y) % 16 == 0 or (x - y) % 16 == 0 or x == 8 and rng.random() < 0.8: t += 0.42
            px[y][x] = [a + (b - a) * min(1, max(0, t)) for a, b in zip(dark, light)] + [255]
    return px

def petal(name, tip, heart):
    """Silk: fine lines from the heart to the tip, paler above."""
    rng, px = random.Random(name), empty()
    line = [rng.uniform(-0.06, 0.06) for _ in range(16)]
    for y in range(16):
        for x in range(16):
            t = 0.18 + 0.12 * math.sin(y / 16 * math.tau) + 0.1 * math.sin(x / 8 * math.tau) + line[x] + rng.uniform(-0.03, 0.03)
            px[y][x] = [a + (b - a) * min(1, max(0, t)) for a, b in zip(tip, heart)] + [255]
    return px

def stars(name, dark, light, holes):
    """Leaves of a maple: five points around a middle."""
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            if rng.random() > holes: px[y][x] = [c * rng.uniform(0.72, 0.92) for c in dark] + [255]
    for _ in range(13):
        x, y, t = rng.randrange(16), rng.randrange(16), rng.random()
        color = [a + (b - a) * t for a, b in zip(dark, light)]
        for dx, dy, f in ((0, 0, 0.94), (0, -1, 1.12), (0, -2, 1.2), (-1, 0, 1.06), (1, 0, 1.06), (-2, 0, 1.14), (2, 0, 1.14), (-1, 1, 1.0), (1, 1, 1.0), (0, 1, 0.8)):
            px[(y + dy) % 16][(x + dx) % 16] = [c * f for c in color] + [255]
    return px

def rings(name, base, wood):
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5)) * 0.55 + math.hypot(x - 7.5, y - 7.5) * 0.45
            color, f = (base, 0.95) if d > 6.6 else (wood, 0.78 if int(d * 1.15) % 2 else 1.06)
            px[y][x] = [c * f * rng.uniform(0.95, 1.05) for c in color] + [255]
    return px

def foliage(name, dark, light, holes):
    """Small pointed leaves in tufts, light above and dark below."""
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            if rng.random() > holes: px[y][x] = [c * rng.uniform(0.74, 0.92) for c in dark] + [255]
    for _ in range(26):
        x, y, t, way = rng.randrange(16), rng.randrange(16), rng.random(), rng.choice((-1, 1))
        color = [a + (b - a) * t for a, b in zip(dark, light)]
        for dx, dy, f in ((0, 0, 1.14), (way, 0, 1.0), (0, 1, 0.96), (way, 1, 0.88), (-way, 1, 0.84)):
            px[(y + dy) % 16][(x + dx) % 16] = [c * f for c in color] + [255]
    return px

def tips(name, color, gold, count):
    """Only the points of light; everything else is clear."""
    rng, px, taken = random.Random(name), empty(), []
    while len(taken) < count:
        x, y = rng.randrange(16), rng.randrange(16)
        if any(min(abs(x - a), 16 - abs(x - a)) + min(abs(y - b), 16 - abs(y - b)) < 4 for a, b in taken): continue
        taken.append((x, y))
        c = gold if len(taken) % 3 == 0 else color
        px[y][x] = [v * 1.1 for v in c] + [255]
        px[(y + 1) % 16][x] = [v * 0.8 for v in c] + [255]
        if len(taken) % 2: px[y][(x + 1) % 16] = [v * 0.72 for v in c] + [255]
    return px

def rope(name, base, moss):
    """Three cords twisted around each other. Repeats in both directions."""
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            u = (x + y) % 16 / 16 * 3 % 1
            color = moss if rng.random() < 0.12 else base
            px[y][x] = [c * (0.62 + 0.72 * math.sin(u * math.pi)) * rng.uniform(0.94, 1.06) for c in color] + [255]
    return px

def hearts(name, dark, light, holes, count):
    """Broad leaves shaped like hearts, each with a pale rib."""
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            if rng.random() > holes: px[y][x] = [c * rng.uniform(0.74, 0.92) for c in dark] + [255]
    rows = ((-2, -1, 1, 2), (-3, -2, -1, 0, 1, 2, 3), (-3, -2, -1, 0, 1, 2, 3), (-2, -1, 0, 1, 2), (-1, 0, 1), (0,))
    for _ in range(count):
        cx, cy, t = rng.randrange(16), rng.randrange(16), rng.uniform(0.15, 1)
        for dy, row in enumerate(rows):
            for dx in row:
                edge = dx in (row[0], row[-1])
                f = 0.8 if edge else 1.22 if dx == 0 else 1.0
                px[(cy + dy) % 16][(cx + dx) % 16] = [(a + (b - a) * t) * f * rng.uniform(0.97, 1.03) for a, b in zip(dark, light)] + [255]
    return px

def blossoms(name, petal, heart, count):
    """Small flowers with five petals; everything else is clear."""
    rng, px, taken = random.Random(name), empty(), []
    while len(taken) < count:
        x, y = rng.randrange(2, 14), rng.randrange(2, 14)
        if any(abs(x - a) + abs(y - b) < 6 for a, b in taken): continue
        taken.append((x, y))
        for dx, dy, f in ((0, -1, 1), (-1, 0, 0.94), (1, 0, 0.94), (-1, 1, 0.82), (1, 1, 0.82)): px[y + dy][x + dx] = [c * f for c in petal] + [255]
        px[y][x] = [*heart, 255]
    return px

def blooming(name, dark, light, petals, count, leaves=True):
    """Leaves that all but vanish under small clusters of flowers, or only the flowers, in the same places."""
    rng, px = random.Random(name + "bloom"), foliage(name, dark, light, 0.14) if leaves else empty()
    for _ in range(count):
        x, y, color = rng.randrange(16), rng.randrange(16), rng.choice(petals)
        for dx, dy, f in ((0, 0, 1.0), (1, 0, 0.94), (0, 1, 0.9), (-1, 0, 0.96), (0, -1, 1.03)):
            if rng.random() < 0.86: px[(y + dy) % 16][(x + dx) % 16] = [min(255, c * f) for c in color] + [255]
    return px

def veins(name, color):
    """Light that runs up through the cracks of a root."""
    rng, px = random.Random(name), empty()
    for start in (3, 8, 13):
        x = start
        for y in range(15, -1, -1):
            if rng.random() < 0.16: continue
            px[y][x % 16] = [c * rng.uniform(0.75, 1.1) for c in color] + [255]
            if rng.random() < 0.45: x += rng.choice((-1, 1))
    return px

# --- pictures of items: letters of a palette
def drawn(rows, palette):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), rows
    return [[[0, 0, 0, 0] if c == "." else list(palette[c]) + [255] for c in row] for row in rows]

SEED = ["................", "................", ".........gG.....", "........gGL.....", ".......sgG......", "......ss........", ".....dbbbd......", "....dbBBbbd.....",
        "...dbBWBbbbd....", "...dbBBbbbbd....", "...dbbbblbbd....", "...ddbblbbdd....", "....ddbbbdd.....", ".....ddddd......", "................", "................"]
PACKED = ["......gGg.......", "....gGLGGgg.....", "...gGGGGLGGg....", "..gGLGGgGGGGg...", "...ggGgssgGg....", ".gGg..gss.gGGg..", "gGLGg.ss.gGLGGg.", ".gggGgss.sgggg..",
          "....gsssss......", "......sSs.......", ".....sSssS......", "....eEsEeEe.....", "...eEEeEEeEe....", "...eEleEElEe....", "....eeEEeee.....", "......eee......."]

def cube(textures, **more): return {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"uv": [0, 0, 16, 16], "texture": textures, "cullface": f} for f in FACES}, **more}
def planes(texture, low, high, **more):
    """Two upright pictures that cross; a little larger than a block they break up its outline."""
    faces = lambda a, b: {f: {"uv": [0, 0, 16, 16], "texture": texture} for f in (a, b)}
    turn = {"origin": [8, 8, 8], "axis": "y", "angle": 45}
    return [{"from": [low, low, 8], "to": [high, high, 8], "rotation": turn, "shade": False, "faces": faces("north", "south"), **more},
            {"from": [8, low, low], "to": [8, high, high], "rotation": turn, "shade": False, "faces": faces("east", "west"), **more}]
def box(x0, y0, z0, x1, y1, z1, texture, **more):
    def uv(face):
        a, b, c, d = (x0, z0, x1, z1) if face in ("up", "down") else (x0, -y1, x1, -y0) if face in ("north", "south") else (z0, -y1, z1, -y0)
        # Anywhere on the picture, but never across its edge.
        def fit(low, high):
            size = min(16, high - low)
            low = min(low % 16, 16 - size)
            return low, low + size
        (a, c), (b, d) = fit(a, c), fit(b, d)
        return [round(v, 2) for v in (a, b, c, d)]
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {f: {"uv": uv(f), "texture": texture} for f in FACES}, **more}
def tufts(low, high, across):
    """Two pictures that cross at a right angle to those of planes: along the axes, so that rows of them do not line up."""
    faces = lambda a, b: {f: {"uv": [0, 0, 16, 16], "texture": across} for f in (a, b)}
    return [{"from": [low, 0, 8], "to": [high, 16, 8], "shade": False, "faces": faces("north", "south")}, {"from": [8, 0, low], "to": [8, 16, high], "shade": False, "faces": faces("east", "west")}]
def lit(element): return {**element, "light_emission": 15, "shade": False}

SEEDS = {"tea_tree": SEED,
    "sword_bamboo": ["................", ".............L..", "............LG..", "...........LGg..", "..........LGg...", ".........LGg....", "........LGg.....", ".......LGg......",
        "......bBg.......", ".....bBBb.......", "....bBWBbd......", "....bBBbbd......", "....dbbbd.......", ".....ddd........", "................", "................"],
    "moon_lotus": ["................", "................", ".......LL.......", "......LGGL......", "......LGGL......", ".......dd.......", ".....dbbbbd.....", "....dbBBbbbd....",
        "...dbBWWBbbbd...", "...dbBWBbbbbd...", "...dbBBbblbbd...", "...ddbbblbbdd...", "....ddbbbbdd....", ".....dddddd.....", "................", "................"],
    "ember_maple": ["................", "................", ".............Gg.", "...........GGGg.", ".........GGLLG..", "........GLLGG...", ".......GLGGg....", ".....ddGGgg.....",
        "....dbBdg.......", "...dbBWBd.......", "...dbBBbbd......", "...dbblbbd......", "....dbbbd.......", ".....ddd........", "................", "................"],
    "jianmu": ["................", ".......LL.......", "......LGGL......", ".....LG..GL.....", ".......ss.......", "......dssd......", ".....dbLbbd.....", "....dbBbLbbd....",
        "....dBWbbLbd....", "....dbBbLbbd....", "....dbbLbbbd....", ".....dbbLbd.....", ".....ddbbdd.....", "......dddd......", ".......dd.......", "................"],
    "gourd_vine": ["................", "..........s.....", ".........s......", "........ss......", ".......dbbd.....", "......dbWBbd....", "......dbBBbd....", ".......dbbd.....",
        "......dbbbbd....", ".....dbWBBbbd...", "....dbWBBBbbbd..", "....dbBBBBbbbd..", "....dbbBBbbbdd..", ".....ddbbbbdd...", "......dddddd....", "................"],
    "ginseng_tree": ["................", ".......gG.......", "......gGLg......", ".......ss.......", "......dbbd......", ".....dbBBbd.....", ".....dbWBbd.....", "......dbbd......",
        ".....dbBbbd.....", "....dbBWBbbd....", "...dbBBbbbbbd...", "...dbBbblbbbd...", "...ddbblbbbdd...", "....ddbbbbdd....", ".....dddddd.....", "................"]}
PACKS = {"jianmu": [".....gGLLGg.....", "...gGG....GGg...", "..gGLgGssGgLGg..", ".gg...gsSg...gg.", "...gGGgssgGGg...", "..gGLg.sL.gLGg..", ".gg....Ls....gg.", ".......sS.......",
        ".......sL.......", ".......Ls.......", "......ssSs......", "....eEsEeEe.....", "...eEEeEEeEe....", "...eEleEElEe....", "....eeEEeee.....", "......eee......."],
    "gourd_vine": ["....gGGgg.......", "..gGLGgGGGg.....", ".gGGsgsssgGGg...", ".gGg.gG.s.gLGg..", "..g.s.gg..sgGg..", "...bBb...s..g...", "...bBb..bBb.....", "..bBWBb.bBb.....",
        "..bBBBb.bWBb....", "...bbb..bBBb....", "....s....bb.....", "....eEsEeEe.....", "...eEEeEEeEe....", "...eEleEElEe....", "....eeEEeee.....", "......eee......."],
    "tea_tree": PACKED, "ember_maple": PACKED, "ginseng_tree": PACKED,
    "sword_bamboo": ["....L......L....", "....G..LG..G....", "..L.bG.GG.gb.L..", "..G.B.GbG..B.G..", "..gGb..B..Gb.b..", "...bBG.b.gGBgB..", "...Bb.gBG..b.b..", "..Gbb..b..gb.B..",
        "...bB.gB...Bbb..", "...Bb..b...bB...", "....b.bB..bb....", "....eEsEeEe.....", "...eEEeEEeEe....", "...eEleEElEe....", "....eeEEeee.....", "......eee......."],
    "moon_lotus": [".......L........", "......LWL.......", "...L..WPW..L....", "...WL.WPW.LW....", "...WPLPPPLPW....", "....WPPlPPW.....", ".....WPlPW......", "......WWW.......",
        ".......s........", "..gGG..s..GGg...", ".gGLGGgsgGGLGg..", "..gGGggsggGGg...", "....eEsEeEe.....", "...eEEeEEeEe....", "....eeEEeee.....", "......eee......."]}

# Those that look like one of their parents, in other colors.
FAMILY = {"listening_bamboo": "sword_bamboo", "jade_flute_bamboo": "sword_bamboo", "firecracker_bamboo": "sword_bamboo", "rainbow_bamboo": "sword_bamboo", "soul_lotus": "moon_lotus",
    "falling_pear": "tea_tree", "dusk_osmanthus": "ember_maple", "firefly_locust": "ginseng_tree"}
# Colors of flowers, and how many clusters of them a block of leaves has.
BLOOMS = {"falling_pear": (((255, 255, 255), (248, 250, 246), (255, 244, 246)), 34), "dusk_osmanthus": (((255, 196, 62), (255, 224, 120), (250, 168, 44)), 26), "firefly_locust": (((248, 246, 214), (236, 236, 184)), 9)}
# plant: bark, moss, wood, dark leaf, light leaf, light, gold
PLANTS = {"tea_tree": ((104, 82, 62), (92, 122, 66), (186, 148, 104), (44, 100, 50), (112, 168, 78), (196, 255, 176), (255, 232, 140)),
    "sword_bamboo": ((118, 160, 150), (198, 214, 206), (206, 222, 208), (70, 122, 118), (164, 208, 202), (226, 250, 255), (255, 244, 196)),
    "moon_lotus": ((78, 128, 94), (120, 168, 112), (164, 198, 140), (34, 92, 78), (98, 164, 118), (226, 238, 255), (255, 224, 130)),
    "ember_maple": ((92, 66, 58), (124, 70, 54), (196, 128, 92), (150, 28, 22), (238, 96, 40), (255, 190, 90), (255, 236, 150)),
    "ginseng_tree": ((122, 100, 68), (112, 116, 62), (208, 172, 112), (70, 88, 38), (162, 166, 72), (255, 236, 150), (255, 206, 96)),
    "jianmu": ((98, 74, 104), (170, 138, 72), (186, 150, 168), (26, 96, 88), (104, 188, 152), (255, 226, 128), (255, 246, 200)),
    "gourd_vine": ((122, 112, 62), (98, 134, 58), (196, 178, 116), (58, 114, 38), (158, 204, 86), (255, 250, 232), (255, 196, 84)),
    "listening_bamboo": ((74, 112, 88), (178, 160, 96), (182, 200, 158), (30, 84, 72), (112, 190, 150), (182, 255, 230), (255, 222, 132)),
    "soul_lotus": ((80, 70, 128), (132, 116, 184), (170, 160, 214), (36, 42, 98), (102, 112, 194), (206, 246, 255), (142, 255, 232)),
    "falling_pear": ((96, 86, 80), (140, 136, 124), (206, 184, 156), (110, 142, 96), (196, 214, 178), (255, 255, 255), (255, 232, 196)),
    "dusk_osmanthus": ((106, 84, 68), (128, 118, 74), (200, 162, 112), (34, 76, 40), (96, 142, 62), (255, 206, 84), (255, 240, 170)),
    "jade_flute_bamboo": ((172, 212, 184), (242, 250, 238), (226, 240, 222), (84, 150, 112), (196, 234, 202), (242, 255, 246), (214, 236, 160)),
    "firecracker_bamboo": ((188, 38, 30), (250, 202, 88), (232, 176, 120), (118, 24, 18), (234, 86, 42), (255, 214, 116), (255, 244, 190)),
    "rainbow_bamboo": ((196, 150, 150), (255, 226, 226), (240, 214, 200), (170, 84, 84), (250, 170, 170), (255, 214, 214), (255, 240, 200)),
    "firefly_locust": ((86, 72, 56), (104, 108, 62), (190, 160, 110), (34, 70, 42), (118, 156, 82), (222, 255, 108), (255, 244, 140))}
PETALS = {"moon_lotus": ((240, 243, 255), (208, 158, 220)), "soul_lotus": ((206, 198, 255), (84, 206, 214))}
# A stalk is half as wide as a block; its nodes go all around.
STALK = {"from": [4, 0, 4], "to": [12, 16, 12], "faces": {**{f: {"uv": [0, 0, 8, 16], "texture": "#side"} for f in FACES[:4]}, **{f: {"uv": [4, 4, 12, 12], "texture": "#end", "cullface": f} for f in ("up", "down")}}}
# The cord of a vine is a little thinner than a block.
CORD = {"from": [2, 0, 2], "to": [14, 16, 14], "faces": {**{f: {"uv": [2, 0, 14, 16], "texture": "#side"} for f in FACES[:4]}, **{f: {"uv": [2, 2, 14, 14], "texture": "#end", "cullface": f} for f in ("up", "down")}}}
for name, (wood, moss, core, dark, light, shine, gold) in PLANTS.items():
    family = FAMILY.get(name, name)
    bamboo, lotus, vine = family == "sword_bamboo", family == "moon_lotus", family == "gourd_vine"
    if name == "rainbow_bamboo":
        # Drawn first: what has been drawn is left alone below.
        for part, draw in {"log": lambda dye: stalk(name, dye(wood), dye(moss)), "log_top": lambda dye: rings(name, dye(wood), dye(core)), "leaves": lambda dye: blades(name, dye(dark), dye(light), dye(shine), 7),
                "sprays": lambda dye: blades(name + "sprays", dye(dark), dye(light), dye(shine), 6), "tips": lambda dye: tips(name, dye(shine), dye(gold), 9), "veins": lambda dye: veins(name, dye(shine))}.items():
            turning("block", f"{name}_{part}", draw)
    if name in BLOOMS: tex("block", f"{name}_leaves", blooming(name, dark, light, *BLOOMS[name]))
    # In the evening it is the flowers that shine.
    if name == "dusk_osmanthus": tex("block", f"{name}_tips", blooming(name, dark, light, *BLOOMS[name], leaves=False))
    tex("block", f"{name}_log", stalk(name, wood, moss) if bamboo else stem(name, wood, moss) if lotus else rope(name, wood, moss) if vine else bark(name, wood, moss))
    tex("block", f"{name}_log_top", rings(name, wood, core))
    tex("block", f"{name}_leaves", blades(name, dark, light, shine, 7) if bamboo else pad(name, dark, light) if lotus else stars(name, dark, light, 0.2) if name == "ember_maple" else hearts(name, dark, light, 0.5, 6) if vine else foliage(name, dark, light, 0.14))
    tex("block", f"{name}_sprays", blades(name + "sprays", dark, light, shine, 6) if bamboo else hearts(name + "sprays", dark, light, 1, 3) if vine else foliage(name + "sprays", dark, [c * 1.08 for c in light], 0.8))
    tex("block", f"{name}_tips", blossoms(name, shine, gold, 3) if vine else tips(name, shine, gold, 9))
    tex("block", f"{name}_veins", veins(name, shine))
    palette = {"g": [c * 0.8 for c in dark], "G": light, "L": shine, "s": [c * 0.75 for c in wood], "S": [c * 1.25 for c in wood], "d": [c * 0.5 for c in wood], "b": [c * 0.95 for c in wood],
               "B": [c * 1.35 for c in wood], "W": (246, 226, 190), "l": shine, "e": (74, 52, 36), "E": (116, 84, 56), "P": PETALS.get(name, PETALS["moon_lotus"])[1]}
    if name in BLOOMS: palette["G"] = BLOOMS[name][0][0]
    for i, rows in ((f"{name}_seed", SEEDS[family]), (f"packed_{name}", PACKS[family])):
        px = drawn(rows, palette)
        # Every color at once.
        if name == "rainbow_bamboo": px = [[[255 * c for c in colorsys.hsv_to_rgb((x + y) / 24 % 1, 0.6, max(p[:3]) / 255)] + [255] if p[3] and rows[y][x] not in "eE" else p for x, p in enumerate(row)] for y, row in enumerate(px)]
        tex("item", i, px)
    for i in (f"{name}_seed", f"packed_{name}"):
        write(f"{ASSETS}/models/item/{i}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cultivation:item/{i}"}})
        item(i, f"cultivation:item/{i}")
    block = lambda t: f"cultivation:block/{name}_{t}"

    # Wood: cut ends show rings, a grown branch is bark all around.
    log = f"{name}_log"
    for suffix, end in (("", "log_top"), ("_grown", "log_top" if bamboo else "log")):
        write(f"{ASSETS}/models/block/{log}{suffix}.json", {"parent": "minecraft:block/block", "textures": {"particle": "#side", "end": block(end), "side": block("log")}, "elements": [CORD if vine else STALK]} if bamboo or vine
            else {"parent": "minecraft:block/cube_column", "textures": {"end": block(end), "side": block("log")}})
    turned = {"x": {"x": 90, "y": 90}, "y": {}, "z": {"x": 90}}
    write(f"{ASSETS}/blockstates/{log}.json", {"variants": {f"axis={axis},grown={grown}": {"model": f"cultivation:block/{log}{'_grown' if grown == 'true' else ''}", **turn}
        for axis, turn in turned.items() for grown in ("false", "true")}})
    item(log, f"cultivation:block/{log}")

    # Leaves, turned at random so that no pattern shows.
    if bamboo: shapes = [[*planes("#all", -2, 18), *tufts(-2, 18, "#sprays")], [*planes("#all", -2, 18), *tufts(-2, 18, "#sprays"), *[lit(p) for p in planes("#tips", -3, 19)]]]
    # Its glowing part is the heart of the flower, full of stamens.
    elif lotus: shapes = [[{**box(0, 0, 0, 16, 2, 16, "#all")}], [cube("#heart"), lit(cube("#tips")), *[lit(p) for p in planes("#tips", -3, 19)]]]
    # Loose, so that a trellis shows through.
    elif vine: shapes = [[cube("#all"), *planes("#sprays", -3, 19)], [cube("#all"), *planes("#sprays", -3, 19), lit(cube("#tips"))]]
    else: shapes = None
    if shapes:
        for leaves, elements in zip((f"{name}_leaves", f"{name}_glowing_leaves"), shapes):
            write(f"{ASSETS}/models/block/{leaves}.json", {"parent": "minecraft:block/block", "textures": {"particle": "#all", "all": block("leaves"), "sprays": block("sprays"), "tips": block("tips"),
                **({"heart": block("heart")} if lotus else {})}, "elements": elements})
            write(f"{ASSETS}/blockstates/{leaves}.json", {"variants": {"": [{"model": f"cultivation:block/{leaves}", **({"y": y} if y else {})} for y in (0, 90, 180, 270)]}})
            item(leaves, f"cultivation:block/{leaves}")
    else:
      for leaves, elements in ((f"{name}_leaves", [cube("#all")]),
                             (f"{name}_glowing_leaves", [cube("#all"), lit(cube("#tips")), *planes("#sprays", -4, 20), *[lit(p) for p in planes("#tips", -4, 20)]])):
          write(f"{ASSETS}/models/block/{leaves}.json", {"parent": "minecraft:block/block", "textures": {"particle": "#all", "all": block("leaves"),
            **({"tips": block("tips"), "sprays": block("sprays")} if len(elements) > 1 else {})}, "elements": elements})
          write(f"{ASSETS}/blockstates/{leaves}.json", {"variants": {"": [{"model": f"cultivation:block/{leaves}", **({"y": y} if y else {})} for y in (0, 90, 180, 270)]}})
          item(leaves, f"cultivation:block/{leaves}")
    if vine:
        # A cord with leaves to both sides: up a post, or down from a beam.
        tendrils = f"{name}_tendrils"
        px = hearts(tendrils, dark, light, 1, 3)
        for y in range(16):
            for x in (7, 8): px[y][x] = [c * (0.8 if (x + y) % 3 else 1.15) for c in moss] + [255]
        tex("block", tendrils, px)
        write(f"{ASSETS}/models/block/{tendrils}.json", {"parent": "minecraft:block/block", "textures": {"particle": "#all", "all": f"cultivation:block/{tendrils}"},
            "elements": [{**p, "from": [p["from"][0], 0, p["from"][2]], "to": [p["to"][0], 16, p["to"][2]]} for p in planes("#all", -1, 17)]})
        write(f"{ASSETS}/blockstates/{tendrils}.json", {"variants": {"": [{"model": f"cultivation:block/{tendrils}", **({"y": y} if y else {})} for y in (0, 90, 180, 270)]}})
        item(tendrils, f"cultivation:block/{tendrils}")
    if lotus:
        petals = f"{name}_petals"
        tex("block", petals, petal(petals, *PETALS[name]))
        tex("block", f"{name}_heart", petal(f"{name}_heart", gold, (60, 150, 190) if name == "soul_lotus" else (226, 150, 52)))
        write(f"{ASSETS}/models/block/{petals}.json", {"parent": "minecraft:block/block", "textures": {"particle": "#all", "all": f"cultivation:block/{petals}"},
            # Moonlight of its own.
            "elements": [{**cube("#all"), "light_emission": 11}]})
        write(f"{ASSETS}/blockstates/{petals}.json", {"variants": {"": {"model": f"cultivation:block/{petals}"}}})
        item(petals, f"cultivation:block/{petals}")

    # The root: a mound with a sprout, a little tree of two blocks, and wood with light in its cracks.
    soil = {"particle": "#soil", "soil": "minecraft:block/coarse_dirt", "bark": block("log"), "all": block("leaves"), "sprays": block("sprays"), "tips": block("tips")}
    write(f"{ASSETS}/models/block/{name}_root_seed.json", {"parent": "minecraft:block/block", "textures": soil, "elements": [
        box(2, 0, 2, 14, 1, 14, "#soil"), box(4, 1, 4, 12, 3, 12, "#soil"), box(6, 3, 6, 10, 4, 10, "#soil"),
        box(7.5, 4, 7.5, 8.5, 8, 8.5, "#bark"), box(4.5, 7, 7, 7.5, 8, 9, "#all"), box(8.5, 8, 7, 11.5, 9, 9, "#all"), lit(box(4, 7.5, 7.5, 5, 8.5, 8.5, "#tips"))]})
    puff = lambda x0, y0, z0, x1, y1, z1: box(x0, y0, z0, x1, y1, z1, "#all")
    write(f"{ASSETS}/models/block/{name}_root_seedling.json", {"parent": "minecraft:block/block", "textures": soil, "elements": [
        box(3, 0, 3, 13, 1, 13, "#soil"), box(6, 0, 6, 10, 4, 10, "#bark"), box(6.5, 4, 6.5, 9.5, 11, 9.5, "#bark"), box(7.5, 11, 6.5, 10.5, 17, 9.5, "#bark"), box(8, 17, 7, 10, 23, 9, "#bark"),
        box(3, 10, 7, 7, 12, 9, "#bark"), box(10, 15, 8, 13, 17, 10, "#bark"),
        puff(0, 12, 3, 8, 15, 12), puff(1.5, 15, 4.5, 7, 17, 10.5), puff(8, 17, 4, 16, 20, 13), puff(9.5, 20, 5.5, 15, 22, 11.5),
        puff(3, 23, 2, 15, 27, 14), puff(5, 27, 4, 13, 30, 12), puff(7, 30, 6, 11, 31, 10),
        *[lit(box(*b, "#tips")) for b in ((-0.1, 11.9, 2.9, 8.1, 15.1, 12.1), (7.9, 16.9, 3.9, 16.1, 20.1, 13.1), (2.9, 22.9, 1.9, 15.1, 27.1, 14.1), (4.9, 26.9, 3.9, 13.1, 30.1, 12.1))]]})
    if bamboo:
        # Three shoots.
        write(f"{ASSETS}/models/block/{name}_root_seedling.json", {"parent": "minecraft:block/block", "textures": soil, "elements": [
            box(3, 0, 3, 13, 1, 13, "#soil"), box(6, 0, 6, 9, 24, 9, "#bark"), box(10, 0, 8, 12, 17, 10, "#bark"), box(5, 0, 11, 7, 12, 13, "#bark"),
            *[{**p, "from": [a, b + up, c], "to": [d, e + up, f]} for up in (6, 15) for p in planes("#all", 0, 16) for (a, b, c), (d, e, f) in ((p["from"], p["to"]),)]]})
    if lotus:
        # One round leaf on the water, and a bud beside it.
        soil = {**soil, "soil": block("leaves"), "petals": f"cultivation:block/{name}_petals"}
        write(f"{ASSETS}/models/block/{name}_root_seed.json", {"parent": "minecraft:block/block", "textures": soil, "elements": [
            box(4, 0, 4, 12, 0.6, 12, "#all"), box(6, 0.6, 6, 10, 3, 10, "#bark"), box(7.5, 3, 7.5, 8.5, 6, 8.5, "#all"), lit(box(7, 5.5, 7, 9, 7.5, 9, "#tips"))]})
        write(f"{ASSETS}/models/block/{name}_root_seedling.json", {"parent": "minecraft:block/block", "textures": soil, "elements": [
            box(1, 0, 3, 15, 1, 13, "#all"), box(3, 0, 1, 13, 1, 15, "#all"), box(7, 0, 7, 9, 17, 9, "#bark"), box(-1, 10, 6, 6, 11, 13, "#all"), box(4, 7, 8, 7, 8, 9, "#bark"), box(2.5, 7, 8, 4, 10, 9.5, "#bark"),
            box(5.5, 17, 5.5, 10.5, 22, 10.5, "#petals"), box(6.5, 22, 6.5, 9.5, 25, 9.5, "#petals"), lit(box(7.3, 25, 7.3, 8.7, 26.4, 8.7, "#petals"))]})
    write(f"{ASSETS}/models/block/{name}_root.json", {"parent": "minecraft:block/block", "textures": {"particle": "#bark", "bark": block("log"), "veins": block("veins")},
        "elements": [cube("#bark"), lit(cube("#veins"))]})
    write(f"{ASSETS}/blockstates/{name}_root.json", {"variants": {f"stage={s}": {"model": f"cultivation:block/{name}_root{'_' + s if s in ('seed', 'seedling') else ''}"}
        for s in ("seed", "seedling", "sapling", "great", "ancient")}})

    # What breaks can be built with.
    for b in (log, f"{name}_leaves", f"{name}_glowing_leaves", *([f"{name}_petals"] if lotus else [f"{name}_tendrils"] if vine else [])):
        write(f"{DATA}/loot_table/blocks/{b}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "condition": {"type": "minecraft:survives_explosion"}, "entries": [{"type": "minecraft:item", "name": f"cultivation:{b}"}]}]})

# --- the fruit: a little child asleep on its stem
def skin():
    rng, px = random.Random("fruit"), empty()
    for y in range(16):
        for x in range(16): px[y][x] = [c * rng.uniform(0.94, 1.06) for c in (244, 204, 128)] + [255]
    for x in range(16):
        for y in range(12, 16): px[y][x] = [c * rng.uniform(0.9, 1.05) for c in (128, 116, 56)] + [255]
    # Closed eyes, cheeks and a mouth, on the first five by five.
    for x, y, c in ((1, 2, (92, 54, 34)), (3, 2, (92, 54, 34)), (0, 3, (240, 150, 110)), (4, 3, (240, 150, 110)), (2, 3, (190, 104, 72))): px[y][x] = [*c, 255]
    return px
tex("block", "ginseng_fruit", skin())
def part(x0, y0, z0, x1, y1, z1, front=(6, 0)):
    """@param front corner of the picture's part that the sides show"""
    u, v = front
    faces = {f: {"uv": [6, 0, 6 + (x1 - x0 if f in ("north", "south") else z1 - z0), y1 - y0], "texture": "#skin"} for f in FACES[:4]}
    for f in ("up", "down"): faces[f] = {"uv": [6, 6, 6 + x1 - x0, 6 + z1 - z0], "texture": "#skin"}
    if front != (6, 0):
        for f in FACES[:4]: faces[f] = {"uv": [u, v, u + (x1 - x0 if f in ("north", "south") else z1 - z0), v + min(4, y1 - y0)], "texture": "#skin"}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}
write(f"{ASSETS}/models/block/ginseng_fruit_block.json", {"parent": "minecraft:block/block", "textures": {"particle": "#skin", "skin": "cultivation:block/ginseng_fruit"}, "elements": [
    part(7.5, 13, 7.5, 8.5, 16, 8.5, (0, 12)), part(5, 12, 7, 11, 12.5, 9, (0, 12)), part(7, 12, 5, 9, 12.6, 11, (0, 12)), part(5.5, 7, 5.5, 10.5, 12, 10.5, (0, 0)), part(6, 3, 6, 10, 7, 10),
    part(4.5, 4.5, 7, 6, 6, 9), part(10, 4.5, 7, 11.5, 6, 9), part(5.5, 1.5, 5, 7.5, 3.5, 8.5), part(8.5, 1.5, 5, 10.5, 3.5, 8.5)]})
write(f"{ASSETS}/blockstates/ginseng_fruit_block.json", {"variants": {"": [{"model": "cultivation:block/ginseng_fruit_block", **({"y": y} if y else {})} for y in (0, 90, 180, 270)]}})

# --- gourds: two round bellies on a stem, with a band around the waist
def shell(name, base, band):
    rng, px = random.Random(name), empty()
    for y in range(16):
        for x in range(16):
            f = 1.16 - 0.3 * (y / 15) + 0.1 * math.sin(x / 16 * math.tau * 2) + rng.uniform(-0.04, 0.04)
            px[y][x] = [c * f for c in base] + [255]
    # A gleam near the shoulder, and pale specks.
    for x, y in ((3, 2), (3, 3), (4, 2), (11, 3), (11, 4)): px[y][x] = [min(255, c * 1.3 + 70) for c in base] + [255]
    for _ in range(7): px[rng.randrange(5, 14)][rng.randrange(16)] = [min(255, c * 1.2 + 26) for c in base] + [255]
    for x in range(16): px[15][x] = [c * (1.1 if x % 3 else 0.8) for c in band] + [255]
    for x in range(16): px[14][x] = [c * (0.9 if x % 3 else 1.1) for c in (98, 132, 58)] + [255]
    return px
GOURDS = {"fire_gourd": (206, 52, 34), "water_gourd": (48, 108, 206), "catching_gourd": (136, 62, 182)}
for name, color in GOURDS.items():
    tex("block", name, shell(name, color, (246, 200, 92)))
    skin = lambda x0, y0, z0, x1, y1, z1, row=None: {"from": [x0, y0, z0], "to": [x1, y1, z1], "light_emission": 5, "faces": {f:
        {"uv": [8 - (x1 - x0) / 2, 1 if row is None else row, 8 + (x1 - x0) / 2, min(14, 1 + y1 - y0) if row is None else row + 1] if f in FACES[:4] else [2, 5, 2 + min(12, x1 - x0), 5 + min(8, z1 - z0)], "texture": "#skin"} for f in FACES}}
    write(f"{ASSETS}/models/block/{name}_block.json", {"parent": "minecraft:block/block", "textures": {"particle": "#skin", "skin": f"cultivation:block/{name}"}, "elements": [
        skin(7.25, 13.5, 7.25, 8.75, 16, 8.75, 14), skin(6.5, 12.5, 6.5, 9.5, 13.5, 9.5),
        skin(5, 8.5, 5, 11, 12.5, 11), skin(4.5, 9.3, 5.8, 11.5, 11.7, 10.2), skin(5.8, 9.3, 4.5, 10.2, 11.7, 11.5), skin(5.7, 7.4, 5.7, 10.3, 8.5, 10.3, 15),
        skin(3.5, 0.8, 3.5, 12.5, 7.4, 12.5), skin(2.5, 1.8, 4.6, 13.5, 6.2, 11.4), skin(4.6, 1.8, 2.5, 11.4, 6.2, 13.5), skin(5, 0, 5, 11, 0.8, 11)]})
    write(f"{ASSETS}/blockstates/{name}_block.json", {"variants": {"": [{"model": f"cultivation:block/{name}_block", **({"y": y} if y else {})} for y in (0, 90, 180, 270)]}})
    item(name, f"cultivation:block/{name}_block")
    write(f"{DATA}/loot_table/blocks/{name}_block.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "condition": {"type": "minecraft:survives_explosion"}, "entries": [{"type": "minecraft:item", "name": f"cultivation:{name}"}]}]})

# --- petals in the air, white so that the plant can color them

PETAL_SHAPES = ("..... .##.. ####. .###. .....", "..... ..##. .###. .##.. .....", ".##.. .###. .###. ..#.. .....", "..... .#... ####. .##.. .....", "..... ..... .###. ####. .....", "..#.. .##.. .##.. .#... .....")
for i, shape in enumerate(PETAL_SHAPES):
    rows = shape.split()
    tex("particle", f"petal_{i}", [[[255 - 14 * ((x + y) % 2) - 5 * y] * 3 + [255] if c == "#" else [0, 0, 0, 0] for x, c in enumerate(row)] for y, row in enumerate(rows)])
write(f"{ASSETS}/particles/petal.json", {"textures": [f"cultivation:petal_{i}" for i in range(len(PETAL_SHAPES))]})

# --- what is picked, and what is brewed from it
def plain(name, rows, palette):
    tex("item", name, drawn(rows, palette))
    write(f"{ASSETS}/models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cultivation:item/{name}"}})
    item(name, f"cultivation:item/{name}")
plain("ginseng_fruit", ["......gGg.......", "....gGGsGGg.....", "......gsg.......", ".....bBBBb......", "....bBWWBBb.....", "....bkBBkBb.....", "....brBmBrb.....", ".....bBBBb......",
    "...bbbBBBbbb....", "..bBBbBWBbBBb...", "...bbbBBBbbb....", ".....bBBBb......", "....bBBbBBb.....", "....bBb.bBb.....", ".....b...b......", "................"],
    {"g": (88, 104, 46), "G": (150, 164, 74), "s": (110, 82, 48), "b": (196, 142, 74), "B": (246, 208, 134), "W": (255, 238, 188), "k": (92, 54, 34), "r": (240, 150, 110), "m": (190, 104, 72)})
plain("spirit_tea_leaf", ["................", ".........gG.....", "........gGLG....", "........gGLGg...", "...gg...gLGGg...", "..gGGg..gLGg....", ".gGLGGg.gLg.....", ".gGGLGGgsg..gg..",
    "..ggGLGgs.ggGGg.", "....ggLss.gGLLGg", "......gsssLLGGg.", ".......ssgGGgg..", ".......s..gg....", "......ss........", "......s.........", "................"],
    {"g": (44, 100, 50), "G": (104, 164, 78), "L": (190, 240, 160), "s": (112, 88, 60)})
plain("moon_dew", ["................", ".......w........", ".......w........", "......bWb.......", "......bWb.......", ".....bBWBb......", ".....bWBBb......", "....bBWBBBb.....",
    "....bWWBBBb.....", "...bBWBBBBBb....", "...bBWBBBBbb....", "...bBBBBBBLb....", "....bBBBBLb.....", ".....bbbbb......", "................", "................"],
    {"w": (240, 248, 255), "W": (250, 253, 255), "B": (176, 206, 250), "b": (108, 138, 206), "L": (222, 236, 255)})
CUP = ["................", ".....+...+......", "......+...+.....", ".....+...+......", "................", "..cccccccccc....", ".cCttttttttCc...", ".cttTTttttttcc..",
    ".cCttttttttCc.c.", ".cCCCCCCCCCWc.c.", "..cCCCCCCCWcc...", "..cCddddddWc....", "...cCCCCCWc.....", "....cccccc......", "..ssssssssss....", "................"]
TEAS = {"clear_tea": (120, 214, 204), "sight_tea": (168, 140, 236), "light_tea": (206, 226, 246), "insight_tea": (128, 190, 82), "drunken_tea": (236, 160, 84)}
for name, color in TEAS.items():
    plain(name, CUP, {"+": [min(255, c * 0.4 + 150) for c in color], "c": (138, 146, 150), "C": (226, 232, 230), "W": (250, 252, 250), "t": color, "T": [min(255, c * 1.25) for c in color], "d": [c * 0.7 for c in color], "s": (122, 92, 62)})
def icon(name, rows, color):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
    px = [[[0, 0, 0, 0] for _ in range(18)] for _ in range(18)]
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": px[y + 1][x + 1] = [min(255, v * {"#": 1.0, "+": 0.55, "*": 1.35}[c]) for v in color] + [255]
    tex("mob_effect", name, px)
icon("clear_tea", ["................", ".......++.......", "......+##+......", "......+**+......", ".....+#**#+.....", ".....+*##*+.....", "....+#*##*#+....", "...+##*##*##+...",
    "...+#*####*#+...", "..+##*####*##+..", "..+##*####*##+..", "..+###*##*###+..", "...+###**###+...", "....+######+....", ".....++++++.....", "................"], TEAS["clear_tea"])
icon("sight_tea", ["................", "................", "................", ".....++++++.....", "...++######++...", "..+###****###+..", ".+###*+**+*###+.", "+###*++**++*###+",
    "+###*+****+*###+", ".+###*++++*###+.", "..+###****###+..", "...++######++...", ".....++++++.....", "................", "................", "................"], TEAS["sight_tea"])
icon("light_tea", ["................", "...........+++..", ".........++**#+.", "........+**##+..", ".......+*###+...", "......+*##*#+...", ".....+*##*#+....", ".....+##*##+....",
    "....+##*##+.....", "....+#*##+......", "...+#*#++.......", "...+*#+.........", "..+*+...........", ".+*+............", ".++.............", "................"], TEAS["light_tea"])
icon("insight_tea", ["................", ".......++.......", "......+**+......", "......+**+......", "..++..+**+..++..", "..+#+.+##+.+#+..", "...+##+##+##+...", "....+######+....",
    ".+++##****##+++.", "+**###*##*###**+", ".+++##****##+++.", "....+######+....", "...+##+##+##+...", "..+#+.+##+.+#+..", "..++..+**+..++..", ".......++......."], TEAS["insight_tea"])
icon("drunken_tea", ["................", "......++++......", ".....+*##*+.....", "..++++#**#++++..", ".+*##+*##*+##*+.", ".+#**#+##+#**#+.", ".+#***####***#+.", "..+##*#++#*##+..",
    "..+##*#++#*##+..", ".+#***####***#+.", ".+#**#+##+#**#+.", ".+*##+*##*+##*+.", "..++++#**#++++..", ".....+*##*+.....", "......++++......", "................"], TEAS["drunken_tea"])

WATER = {"fabric:type": "fabric:components", "base": "minecraft:potion", "components": {"minecraft:potion_contents": {"potion": "minecraft:water"}}}
STONES = [f"cultivation:{g}_spirit_stone" for g in ("low_grade", "mid_grade", "high_grade", "supreme", "immortal")]
for name, extra in {"clear_tea": "cultivation:moon_dew", "sight_tea": "cultivation:spirit_grass", "light_tea": "minecraft:feather", "insight_tea": STONES, "drunken_tea": "minecraft:honey_bottle"}.items():
    write(f"{DATA}/recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ["cultivation:spirit_tea_leaf", "cultivation:spirit_tea_leaf", WATER, extra], "result": {"id": f"cultivation:{name}", "count": 3}})

# --- tags
LEAVES = [f"cultivation:{n}_{l}" for n in PLANTS for l in ("leaves", "glowing_leaves")] + [f"cultivation:{n}_petals" for n in PETALS] + ["cultivation:gourd_vine_tendrils"]
LOGS = [f"cultivation:{n}_log" for n in PLANTS]
write(f"{DATA}/tags/block/spirit_plant_soil.json", {"values": ["#minecraft:supports_vegetation", "#minecraft:dirt"]})
write(f"{DATA}/tags/block/yields_to_spirit_plants.json", {"values": [f"minecraft:{g}" for g in ("short_grass", "tall_grass", "fern", "large_fern", "bush", "dead_bush", "short_dry_grass", "tall_dry_grass", "leaf_litter")]})
write(f"{DATA}/tags/block/gourd_trellis.json", {"values": ["#minecraft:fences", "#minecraft:fence_gates", "#minecraft:walls", "#minecraft:bars", "#minecraft:chains", "#minecraft:trapdoors", "minecraft:scaffolding"]})
write(f"{MC_TAGS}/block/mineable/shovel.json", {"values": [f"cultivation:{n}_root" for n in PLANTS]})
write(f"{MC_TAGS}/block/mineable/hoe.json", {"values": LEAVES})
for kind in ("block", "item"):
    write(f"{MC_TAGS}/{kind}/leaves.json", {"values": LEAVES})
    write(f"{MC_TAGS}/{kind}/logs_that_burn.json", {"values": LOGS})
print("garden data written")
