#!/usr/bin/env python3
"""Generates the secret realms: their dimension and biomes, the gate that leads there and everything found inside.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them)."""
import json, math, os, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")
MC_TAGS = os.path.join(ROOT, "data", "minecraft", "tags")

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

def empty(w=16, h=16): return [[[0, 0, 0, 0] for _ in range(w)] for _ in range(h)]

# --- the dimension: nothing but air, always the same hour

music = {"max_delay": 24000, "min_delay": 12000}
write(f"{DATA}/dimension_type/secret_realm.json", {
    "ambient_light": 0.1,
    "attributes": {
        "minecraft:audio/background_music": {"creative": {**music, "sound": "minecraft:music.creative"}, "default": {**music, "sound": "minecraft:music.game"}},
        "minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never"},
        "minecraft:gameplay/can_start_raid": False,
        "minecraft:gameplay/respawn_anchor_works": False,
        "minecraft:visual/ambient_light_color": "#1a1a1a",
        "minecraft:visual/cloud_color": "#ccffffff",
        "minecraft:visual/cloud_height": 40.0,
        "minecraft:visual/fog_color": "#c0d8ff",
        "minecraft:visual/sky_color": "#78a7ff",
    },
    "coordinate_scale": 1.0, "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True, "has_skylight": True,
    "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
    "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0,
})
write(f"{DATA}/dimension/secret_realm.json", {"type": "cultivation:secret_realm", "generator": {"type": "minecraft:flat",
    "settings": {"biome": "minecraft:the_void", "features": False, "lakes": False, "layers": [], "structure_overrides": []}}})

# element: (sky, fog, clouds, water)
SKIES = {
    "metal": ("#c9b878", "#f0e2b4", "#ccfff2cc", "#8f9a8a"),
    "wood": ("#6fb89a", "#bfe6c4", "#ccd8ffe0", "#3fae8c"),
    "water": ("#6f9fd8", "#cfe6fa", "#cce8f6ff", "#3a86d8"),
    "fire": ("#5a1c12", "#a8482a", "#aa3a2622", "#8a3a22"),
    "earth": ("#c08a4a", "#e6c48c", "#ccffe2b0", "#8a7a4a"),
}
for element, (sky, fog, cloud, water) in SKIES.items():
    write(f"{DATA}/worldgen/biome/secret_realm_{element}.json", {
        "attributes": {"minecraft:visual/sky_color": sky, "minecraft:visual/fog_color": fog, "minecraft:visual/cloud_color": cloud},
        # Between freezing and thawing: ice stays ice and water stays water.
        "carvers": [], "downfall": 0.0, "effects": {"water_color": water}, "features": [], "has_precipitation": False, "temperature": 0.5})
    # Earth is what a biome counts as without a tag.
    if element == "earth": continue
    path = f"{DATA}/tags/worldgen/biome/element/{element}.json"
    with open(path, encoding="utf-8") as f: tag = json.load(f)
    if f"cultivation:secret_realm_{element}" not in tag["values"]:
        tag["values"].append(f"cultivation:secret_realm_{element}")
        write(path, tag)

# --- the gate

COLORS = {"metal": (244, 206, 96), "wood": (88, 208, 120), "water": (64, 150, 250), "fire": (246, 84, 52), "earth": (206, 154, 84)}
PALE = (150, 220, 226)
TURN = {"north": 0, "east": 90, "south": 180, "west": 270}
model = lambda name, y=0: {"model": f"cultivation:block/{name}", **({"y": y} if y else {})}
item = lambda name, of: write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": f"cultivation:{of}"}})

def core(color, runes, lit):
    """An eye within a ring, and below it five notches of which as many shine as the realm has grades."""
    px = empty()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 6)
            if 4.4 <= d < 5.5: f = 1.05 if lit else 0.55
            elif d < 1.2: f = 1.7 if lit else 0.95
            elif d < 2.6: f = 1.25 if lit else 0.7
            elif lit and d < 4.4 and (x + y) % 2 == 0: f = 0.55
            else: continue
            px[y][x] = [c * f + (60 if f > 1.5 else 0) for c in color] + [255 if d < 2.6 or lit else 210]
    for i in range(5):
        for y in (13, 14): px[y][2 + i * 3 - i // 3] = [c * 1.2 + 30 for c in color] + [255] if i < runes else [24, 26, 32, 255]
    return px

FACES = ("north", "south", "east", "west", "up", "down")
def core_model(name):
    glow = {f: {"texture": "#glow", "cullface": f} for f in ("north", "south")}
    write(f"{ASSETS}/models/block/{name}.json", {"parent": "minecraft:block/block",
        "textures": {"particle": "#stone", "stone": "minecraft:block/deepslate_tiles", "front": "minecraft:block/polished_deepslate", "glow": f"cultivation:block/{name}"}, "elements": [
        {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": "#front" if f in ("north", "south") else "#stone", "cullface": f} for f in FACES}},
        {"from": [0, 0, 0], "to": [16, 16, 16], "light_emission": 13, "faces": glow}]})

tex("block", "gate_core", core(PALE, 0, False))
core_model("gate_core")
variants = {f"facing={side},open=false": model("gate_core", y) for side, y in TURN.items()}
for element, color in COLORS.items():
    for grade in range(1, 6):
        name = f"gate_core_{element}_{grade}"
        tex("block", name, core(color, grade, True))
        core_model(name)
        for side, y in TURN.items(): variants[f"element={element},facing={side},grade={grade},open=true"] = model(name, y)
write(f"{ASSETS}/blockstates/gate_core.json", {"variants": variants})
item("gate_core", "block/gate_core")

def vortex(color, frames=16):
    """Bands of light that wind around each other; the picture fits to itself on all sides and in time."""
    px, turn = empty(16, 16 * frames), math.pi * 2
    for t in range(frames):
        for y in range(16):
            for x in range(16):
                u, v, w = turn * x / 16, turn * y / 16, turn * t / frames
                a = math.sin(u + 1.4 * math.sin(v + w) + w) + math.sin(2 * v - 1.1 * math.cos(u - w) + w)
                f = 0.75 + 0.3 * a
                bright = max(0, a - 1.2) * 130
                px[t * 16 + y][x] = [c * f + bright for c in color] + [190 + 32 * a]
    return px

variants = {}
for element, color in COLORS.items():
    tex("block", f"vortex_{element}", vortex(color))
    write(os.path.join(ASSETS, "textures", "block", f"vortex_{element}.png.mcmeta"), {"animation": {"frametime": 3, "interpolate": True}})
    write(f"{ASSETS}/models/block/vortex_{element}.json", {"textures": {"particle": "#vortex", "vortex": {"sprite": f"cultivation:block/vortex_{element}", "force_translucent": True}}, "elements": [
        {"from": [0, 0, 6], "to": [16, 16, 10], "light_emission": 12, "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#vortex"} for f in ("north", "south")}}]})
    variants[f"axis=x,element={element}"] = model(f"vortex_{element}")
    variants[f"axis=z,element={element}"] = model(f"vortex_{element}", 90)
write(f"{ASSETS}/blockstates/vortex.json", {"variants": variants})

# Old gates in the overworld. Their own code looks for dry and level ground, which rules out seas and cliffs; so there are more places to try than gates.
write(f"{DATA}/worldgen/structure/secret_gate.json", {"type": "cultivation:gate", "biomes": "#minecraft:is_overworld", "spawn_overrides": {}, "step": "surface_structures", "terrain_adaptation": "beard_thin"})
write(f"{DATA}/worldgen/structure_set/secret_gate.json", {"placement": {"type": "minecraft:random_spread", "salt": 730184265, "separation": 10, "spacing": 20},
    "structures": [{"structure": "cultivation:secret_gate", "weight": 1}]})
for tag in ("dragon_immune", "wither_immune"): write(f"{MC_TAGS}/block/{tag}.json", {"values": [f"cultivation:{b}" for b in ("gate_core", "vortex", "trial_stele", "tea_tree_root", "sword_bamboo_root", "moon_lotus_root", "ember_maple_root", "ginseng_tree_root", "jianmu_root", "gourd_vine_root", "listening_bamboo_root", "soul_lotus_root", "falling_pear_root", "dusk_osmanthus_root", "jade_flute_bamboo_root", "firecracker_bamboo_root", "rainbow_bamboo_root", "firefly_locust_root")]})

# --- the stele of a trial

def runes():
    px = empty()
    for row, (y, marks) in enumerate(((1, (3, 4, 6, 9, 11, 12)), (3, (4, 7, 8, 11)), (5, (3, 5, 6, 10, 12)), (8, (4, 5, 8, 9, 11)), (10, (3, 7, 10, 12)), (12, (5, 6, 8, 11)))):
        for x in marks:
            px[y][x] = [c * 1.1 for c in PALE] + [255]
            if (x + row) % 3 == 0: px[y + 1][x] = [c * 0.8 for c in PALE] + [255]
    return px

tex("block", "trial_stele", runes())
faces = lambda t, of: {f: {"texture": t} for f in of}
write(f"{ASSETS}/models/block/trial_stele.json", {"parent": "minecraft:block/block",
    "textures": {"particle": "#stone", "stone": "minecraft:block/polished_deepslate", "foot": "minecraft:block/deepslate_tiles", "runes": "cultivation:block/trial_stele"}, "elements": [
    {"from": [0, 0, 0], "to": [16, 3, 16], "faces": {f: {"texture": "#foot"} for f in FACES}},
    {"from": [3, 3, 3], "to": [13, 24, 13], "faces": {f: {"texture": "#stone", "uv": [3, 0, 13, 16]} for f in FACES}},
    {"from": [2.95, 5, 2.95], "to": [13.05, 22, 13.05], "light_emission": 12, "faces": {f: {"texture": "#runes", "uv": [3, 0, 13, 16]} for f in FACES[:4]}}]})
write(f"{ASSETS}/blockstates/trial_stele.json", {"variants": {"": model("trial_stele")}})

# --- the elder's jade slip

def slip():
    px, jade = empty(), (120, 214, 170)
    for y in range(16):
        for x in range(16):
            u, v = (x - 7.5) * 0.8 + (y - 7.5) * 0.6, (y - 7.5) * 0.8 - (x - 7.5) * 0.6
            if abs(u) > 2.7 or abs(v) > 6.8: continue
            edge = abs(u) > 1.9 or abs(v) > 6
            f = 0.62 if edge and u > 0 else 0.85 if edge else 1.12 if u < 0 else 1
            if not edge and round(v) % 2 == 0 and abs(v) < 4.6: f *= 0.62
            px[y][x] = [c * f for c in jade] + [255]
    # The cord it hung from.
    for x, y in ((12, 2), (13, 1), (13, 3), (14, 2)): px[y][x] = [206, 60, 52, 255]
    return px

tex("item", "jade_slip", slip())
write(f"{ASSETS}/models/item/jade_slip.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "cultivation:item/jade_slip"}})
item("jade_slip", "item/jade_slip")
