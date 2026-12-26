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

def flat(name, px, parent="generated"):
    tex("item", name, px)
    write(f"{ASSETS}/models/item/{name}.json", {"parent": f"minecraft:item/{parent}", "textures": {"layer0": f"cultivation:item/{name}"}})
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

# --- the second batch
def rows(px, colour, spans, edge=0.6):
    """Fills rows from l to r, lit from the left and darker at the rim."""
    for y, (l, r) in spans.items():
        for x in range(l, r + 1): px[y][x] = shade(colour, edge if x in (l, r) else 1.2 - 0.45 * (x - l) / max(1, r - l))

def dots(px, colour, points, f=1):
    for x, y in points: px[y][x] = shade(colour, f)

def vase():
    px, jade = empty(), (206, 236, 222)
    rows(px, jade, {4: (6, 9), 5: (7, 8), 6: (6, 9), 7: (5, 10), 8: (4, 11), 9: (4, 11), 10: (4, 11), 11: (5, 10), 12: (5, 10), 13: (6, 9), 14: (5, 10)}, 0.72)
    dots(px, (92, 176, 150), [(x, 7) for x in range(6, 10)] + [(x, 13) for x in range(6, 10)])
    # The willow twig, and a drop about to fall.
    dots(px, (86, 128, 54), [(8, 3), (9, 2), (10, 1), (11, 1), (12, 2), (13, 3), (13, 4)])
    dots(px, (128, 186, 78), [(9, 1), (11, 2), (12, 1), (14, 3), (12, 4), (14, 5), (10, 2)])
    dots(px, (96, 190, 236), [(13, 7), (13, 8), (12, 8)])
    return px
flat("jade_vase", vase())

def fan():
    px, leaf = empty(), (74, 158, 66)
    rows(px, leaf, {0: (8, 12), 1: (6, 14), 2: (5, 15), 3: (4, 15), 4: (4, 15), 5: (4, 15), 6: (4, 14), 7: (4, 13), 8: (5, 12), 9: (5, 10)}, 0.62)
    # The rib and its veins, a red cord and the handle.
    dots(px, (186, 220, 120), [(12, 2), (11, 3), (10, 4), (9, 5), (8, 6), (7, 7), (6, 8)])
    dots(px, (50, 118, 48), [(9, 2), (8, 3), (7, 4), (6, 5), (13, 5), (12, 6), (11, 7), (10, 8)])
    dots(px, (190, 44, 40), [(5, 10), (6, 10), (4, 10), (7, 11), (7, 12), (7, 13)])
    dots(px, (128, 84, 44), [(4, 11), (3, 12), (2, 13), (1, 14)]); dots(px, (128, 84, 44), [(5, 11), (4, 12), (3, 13), (2, 14)], 0.7)
    return px
flat("plantain_fan", fan(), "handheld")

def basin():
    px, gold = empty(), (226, 168, 50)
    rows(px, gold, {7: (0, 15), 8: (1, 14), 9: (1, 14), 10: (2, 13), 11: (3, 12), 12: (4, 11)})
    for x in range(1, 15): px[7][x] = shade((255, 214, 104), 1)
    dots(px, (126, 82, 26), [(4, 13), (5, 13), (10, 13), (11, 13), (4, 14), (11, 14)])
    dots(px, (178, 40, 36), [(7, 9), (8, 9), (6, 10), (9, 10), (7, 11), (8, 11)])
    # What it is heaped with.
    dots(px, (255, 226, 110), [(3, 6), (4, 6), (5, 5), (6, 5), (9, 5), (10, 5), (12, 6), (11, 6), (7, 4), (8, 3)]); dots(px, (214, 156, 44), [(5, 6), (6, 6), (9, 6), (10, 6), (13, 6), (2, 6), (8, 5)])
    dots(px, (90, 222, 206), [(7, 5), (7, 6), (8, 4)]); dots(px, (70, 200, 110), [(8, 6), (11, 5)]); dots(px, (226, 70, 70), [(4, 5), (6, 4)])
    dots(px, (255, 255, 235), [(8, 1), (3, 3), (12, 2)])
    return px
flat("treasure_basin", basin())

def circle(px, cx, cy, r, colour, thick=0.6, light=0.35):
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            if abs(math.hypot(dx, dy) - r) <= thick: px[y][x] = shade(colour, 1 - light * (dx + dy) / (2 * r))

def wheels():
    px = empty()
    for cx, cy, flame in ((5, 5, (255, 132, 32)), (10, 10, (98, 206, 240))):
        # Tongues of fire on one and of wind on the other.
        for i in range(8):
            a = i * math.pi / 4 + 0.3
            for d in (4.4, 5.2):
                x, y = round(cx + math.cos(a + d * 0.12) * d), round(cy + math.sin(a + d * 0.12) * d)
                if 0 <= x < 16 and 0 <= y < 16: px[y][x] = shade(flame, 1 if d < 5 else 0.75)
        circle(px, cx, cy, 3.2, (232, 178, 58))
        dots(px, (150, 100, 34), [(cx, cy - 2), (cx, cy - 1), (cx, cy + 1), (cx, cy + 2), (cx - 2, cy), (cx - 1, cy), (cx + 1, cy), (cx + 2, cy)])
        dots(px, (255, 236, 150), [(cx, cy)])
    return px
flat("wind_fire_wheels", wheels())

def whip():
    """A ridged rod, as the god-striking whip has always been."""
    px = empty()
    for i in range(10):
        x, y = 5 + i, 10 - i
        c, f = ((236, 184, 70), 1) if i % 3 == 0 else ((96, 92, 116), 1.1)
        px[y][x] = shade(c, f)
        if y + 1 < 16 and x < 15: px[y + 1][x] = shade(c, f * 0.62)
        if i < 9: px[y - 1][x] = shade(c, f * 1.3)
    dots(px, (236, 184, 70), [(3, 10), (4, 10), (4, 11), (5, 12), (5, 11), (3, 9), (6, 12)]); dots(px, (236, 184, 70), [(6, 13), (2, 9)], 0.65)
    dots(px, (120, 34, 34), [(3, 12), (2, 13), (4, 12)]); dots(px, (120, 34, 34), [(3, 13), (2, 14)], 0.65); dots(px, (236, 184, 70), [(1, 14), (1, 15), (0, 14)])
    dots(px, (180, 120, 255), [(15, 0), (13, 0), (15, 2)])
    return px
flat("god_whip", whip(), "handheld")

def ring():
    px = empty()
    circle(px, 7.5, 7.5, 5.8, (244, 190, 62), 0.95)
    circle(px, 7.5, 7.5, 5.8, (255, 226, 130), 0.35, 0.2)
    dots(px, (190, 44, 40), [(7, 1), (8, 1), (7, 14), (8, 14), (1, 7), (1, 8), (14, 7), (14, 8)])
    dots(px, (255, 255, 235), [(3, 3), (4, 3), (3, 4)])
    return px
flat("cosmos_ring", ring())

# In flight it lies flat and spins.
write(f"{ASSETS}/models/item/cosmos_ring_thrown.json", {"textures": {"particle": "minecraft:block/gold_block", "gold": "minecraft:block/gold_block", "red": "minecraft:block/red_concrete"},
    "elements": [box(4, 1, 0, 12, 4, 2, "gold"), box(4, 1, 14, 12, 4, 16, "gold"), box(0, 1, 4, 2, 4, 12, "gold"), box(14, 1, 4, 16, 4, 12, "gold"),
        box(2, 1, 2, 4, 4, 4, "gold"), box(12, 1, 2, 14, 4, 4, "gold"), box(2, 1, 12, 4, 4, 14, "gold"), box(12, 1, 12, 14, 4, 14, "gold"),
        box(7, 0.5, -0.5, 9, 4.5, 2.5, "red"), box(7, 0.5, 13.5, 9, 4.5, 16.5, "red"), box(-0.5, 0.5, 7, 2.5, 4.5, 9, "red"), box(13.5, 0.5, 7, 16.5, 4.5, 9, "red")]})
item("cosmos_ring_thrown", "cultivation:item/cosmos_ring_thrown")

# --- a core set into a treasure: glowing dots in the colour of its element, on the item and on what is thrown.
ELEMENTS = {"wood": (111, 208, 106), "fire": (255, 122, 60), "earth": (201, 160, 90), "metal": (242, 224, 138), "water": (90, 180, 255)}
# A dot is a bright pixel with a rim of the full colour.
DOTS = {"god_whip": [(8, 7), (12, 3)], "cosmos_ring": [(7, 2), (12, 8), (7, 13), (2, 8)]}

def overlay(color, dots):
    px = empty()
    for cx, cy in dots:
        for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)): px[cy + dy][cx + dx] = list(color) + [255]
    for cx, cy in dots: px[cy][cx] = [v + (255 - v) * 0.75 for v in color] + [255]
    return px

def orb(color):
    return [[[v + (255 - v) * max(0, 0.8 - math.hypot(x - 7.5, y - 7.5) / 9) for v in color] + [255] for x in range(16)] for y in range(16)]

def glowing(x0, y0, z0, x1, y1, z1):
    cube = {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#core"} for f in FACES}, "light_emission": 15}
    return cube

def inlaid(name, model):
    """The plain model, or one of five when there is a core. All grades look the same."""
    cases = [{"when": [{"element": e, "grade": g} for g in range(1, 6)], "model": {"type": "minecraft:model", "model": f"{model}_{e}"}} for e in ELEMENTS]
    write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:select", "property": "minecraft:component", "component": "cultivation:inlay", "cases": cases, "fallback": {"type": "minecraft:model", "model": model}}})

def with_boxes(name, boxes):
    with open(f"{ASSETS}/models/item/{name}.json", encoding="utf-8") as f: plain = json.load(f)
    for e in ELEMENTS:
        write(f"{ASSETS}/models/item/{name}_{e}.json", {**plain, "textures": {**plain["textures"], "core": f"cultivation:block/inlay_{e}"}, "elements": plain["elements"] + boxes})
    inlaid(name, f"cultivation:item/{name}")

for e, color in ELEMENTS.items():
    tex("block", f"inlay_{e}", orb(color))
    for name, parent in (("god_whip", "handheld"), ("cosmos_ring", "generated")):
        tex("item", f"{name}_{e}", overlay(color, DOTS[name]))
        write(f"{ASSETS}/models/item/{name}_{e}.json", {"parent": f"minecraft:item/{parent}", "textures": {"layer0": f"cultivation:item/{name}", "layer1": f"cultivation:item/{name}_{e}"}})
for name in DOTS: inlaid(name, f"cultivation:item/{name}")
# One pearl in the middle of each side of the seal, and one between the paws of the beast.
with_boxes("heaven_seal", [glowing(6, 3, -0.6, 10, 7, 0.4), glowing(6, 3, 15.6, 10, 7, 16.6), glowing(-0.6, 3, 6, 0.4, 7, 10), glowing(15.6, 3, 6, 16.6, 7, 10), glowing(6.5, 14, 5, 9.5, 17, 8)])
with_boxes("cosmos_ring_thrown", [glowing(2, 3, 2, 5, 5.5, 5), glowing(11, 3, 2, 14, 5.5, 5), glowing(2, 3, 11, 5, 5.5, 14), glowing(11, 3, 11, 14, 5.5, 14)])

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
