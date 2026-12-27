#!/usr/bin/env python3
"""Generates the looks of the spirit beasts (recoloured vanilla textures, glowing veins, spawn eggs) and of their cores.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them, which needs the client jar)."""
import json, math, os, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "cultivation")

def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: f.write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

def missing(path): return "--force" in sys.argv or not os.path.exists(path)

def png(path, px):
    if not missing(path): return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

# kind: (vanilla texture, vanilla egg, dark, middle, light, glow, eyes as pixels of the texture)
BEASTS = {
    "goldrend_wolf": ("wolf/wolf", "wolf", (58, 44, 22), (176, 136, 62), (250, 232, 170), (255, 220, 110), [(5, 6), (8, 6)]),
    "vine_spider": ("spider/spider", "spider", (16, 30, 18), (46, 92, 44), (150, 196, 104), (130, 255, 110), []),
    "darkwater_turtle": ("turtle/turtle", "turtle", (10, 18, 36), (30, 66, 108), (128, 190, 222), (90, 190, 255), []),
    "flame_fox": ("fox/fox", "fox", (62, 12, 8), (196, 52, 22), (255, 214, 150), (255, 140, 50), [(8, 14), (13, 14)]),
    "mountain_bear": ("bear/polarbear", "polar_bear", (34, 24, 18), (98, 72, 48), (172, 138, 96), (255, 190, 90), [(8, 10), (12, 10)]),
}

def lum(p): return (p[0] * 0.3 + p[1] * 0.59 + p[2] * 0.11) / 255

def blend(a, b, t): return [a[i] + (b[i] - a[i]) * t for i in range(3)]

def dyed(px, dark, middle, light):
    """The picture in three shades, stretched so that every beast uses the whole range."""
    shades = sorted(lum(p) for row in px for p in row if p[3])
    low, high = shades[len(shades) // 50], shades[-len(shades) // 50 - 1]
    def shade(p):
        t = max(0, min(1, (lum(p) - low) / max(0.01, high - low)))
        return blend(dark, middle, t * 2) if t < 0.5 else blend(middle, light, t * 2 - 1)
    return [[shade(p) + [p[3]] if p[3] else [0, 0, 0, 0] for p in row] for row in px]

def vein(x, y): return (x * 2 + round(2.2 * math.sin(y * 0.8))) % 13 < 2 and (y * 5 + x) % 11 > 3

def glow(px, color, eyes):
    # Laid over the body, not added to it: everything that does not glow has to be clear.
    out = [[[0, 0, 0, 0] for _ in row] for row in px]
    for y, row in enumerate(px):
        for x, p in enumerate(row):
            if p[3] and vein(x, y): out[y][x] = [v * (0.55 + 0.45 * ((x * 7 + y * 3) % 5) / 4) for v in color] + [255]
    for x, y in eyes: out[y][x] = [255, 255, 235, 255]
    return out

def gilded(x, y): return (x + round(1.6 * math.sin(y * 0.55))) % 9 == 3

def regal(px, color, eyes):
    """The look of a pet that has become a king: thin golden lines that run between the glowing veins."""
    out = glow(px, color, eyes)
    for y, row in enumerate(px):
        for x, p in enumerate(row):
            if p[3] and not out[y][x][3] and gilded(x, y): out[y][x] = [255, 205 + (x * 5 + y * 3) % 4 * 14, 80, 255]
    return out

wanted = [os.path.join(ASSETS, "textures", *p) for k in BEASTS for p in (("entity", "beast", k + ".png"), ("entity", "beast", k + "_glow.png"), ("entity", "beast", k + "_king_glow.png"), ("item", k + "_spawn_egg.png"))]
if any(missing(p) for p in wanted):
    import zipfile
    from gen_mineworld_data import read_png
    jar = os.environ.get("MC_CLIENT_JAR", os.path.expanduser("~/.gradle/caches/fabric-loom/26.3/minecraft-client.jar"))
    with zipfile.ZipFile(jar) as z:
        vanilla = lambda path: read_png(z.read(f"assets/minecraft/textures/{path}.png"))
        for name, (look, egg, dark, middle, light, color, eyes) in BEASTS.items():
            px = vanilla("entity/" + look)
            png(os.path.join(ASSETS, "textures", "entity", "beast", name + ".png"), dyed(px, dark, middle, light))
            shine = glow(px, color, eyes)
            if name == "vine_spider":
                for y, row in enumerate(vanilla("entity/spider/spider_eyes")):
                    for x, p in enumerate(row):
                        if p[3] and max(p[:3]) > 20: shine[y][x] = [150, 255, 120, 255]
            png(os.path.join(ASSETS, "textures", "entity", "beast", name + "_glow.png"), shine)
            crowned = regal(px, color, eyes)
            if name == "vine_spider":
                for y in range(len(px)):
                    for x in range(len(px[0])):
                        if shine[y][x][3]: crowned[y][x] = shine[y][x]
            png(os.path.join(ASSETS, "textures", "entity", "beast", name + "_king_glow.png"), crowned)
            shell = dyed(vanilla(f"item/{egg}_spawn_egg"), dark, middle, light)
            for y in range(16):
                for x in range(16):
                    if shell[y][x][3] and 3 < y < 13 and (x * 3 + y * 5) % 13 == 0: shell[y][x] = list(color) + [255]
            png(os.path.join(ASSETS, "textures", "item", name + "_spawn_egg.png"), shell)
for name in BEASTS:
    write(os.path.join(ASSETS, "models", "item", name + "_spawn_egg.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"cultivation:item/{name}_spawn_egg"}})
    write(os.path.join(ASSETS, "items", name + "_spawn_egg.json"), {"model": {"type": "minecraft:model", "model": f"cultivation:item/{name}_spawn_egg"}})

# Nobody turns into a spirit beast or a tamed one: they would raise what the True Form King asks for.
write(os.path.join(ROOT, "data", "shapeshift", "tags", "entity_type", "no_form.json"), {"values": ["cultivation:" + tame + name for tame in ("", "pet_") for name in BEASTS]})

# --- cores: a glowing pearl of the element's colour; the higher the grade, the larger, with a ring from the third and sparks from the fifth.
ELEMENTS = {"wood": (111, 208, 106), "fire": (255, 122, 60), "earth": (201, 160, 90), "metal": (242, 224, 138), "water": (90, 180, 255)}

def core(color, grade):
    px = [[[0, 0, 0, 0] for _ in range(16)] for _ in range(16)]
    radius = 3.1 + grade * 0.55
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            d = math.hypot(dx, dy) / radius
            if d <= 1:
                light = max(0, 1 - math.hypot(dx + radius * 0.35, dy + radius * 0.4) / (radius * 1.3))
                swirl = 0.16 if math.sin(math.atan2(dy, dx) * 2 + d * 6) > 0.35 else 0
                base = blend([v * 0.38 for v in color], color, min(1, 0.35 + light * 0.8 + swirl))
                px[y][x] = blend(base, (255, 255, 255), max(0, light - 0.55) * 1.7) + [255]
            elif d <= 1 + 1.1 / radius:
                px[y][x] = [v * 0.24 for v in color] + [255]
    if grade >= 3:
        for step in range(120):
            a = step * math.pi / 60
            u, v = math.cos(a) * 7.3, math.sin(a) * 2.3
            x, y = round(7.5 + u * 0.92 + v * 0.38), round(7.5 - u * 0.38 + v * 0.92)
            if 0 <= x < 16 and 0 <= y < 16 and (v > 0 or not px[y][x][3]): px[y][x] = blend(color, (255, 255, 255), 0.55 if grade >= 4 else 0.25) + [255]
    if grade == 5:
        for x, y in [(2, 2), (13, 13), (3, 13), (12, 1)]: px[y][x] = [255, 250, 220, 255]
    return px

cases = []
for element, color in ELEMENTS.items():
    grades = []
    for grade in range(1, 6):
        name = f"inner_core_{element}_{grade}"
        png(os.path.join(ASSETS, "textures", "item", name + ".png"), core(color, grade))
        write(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "cultivation:item/" + name}})
        grades.append({"when": grade, "model": {"type": "minecraft:model", "model": "cultivation:item/" + name}})
    cases.append({"when": element, "model": {"type": "minecraft:select", "property": "minecraft:component", "component": "cultivation:core_grade", "cases": grades, "fallback": grades[0]["model"]}})
write(os.path.join(ASSETS, "items", "inner_core.json"), {"model": {"type": "minecraft:select", "property": "minecraft:component", "component": "cultivation:core_element",
    "cases": cases, "fallback": cases[3]["model"]}})
print(len(BEASTS), "beasts,", len(ELEMENTS) * 5, "cores")
