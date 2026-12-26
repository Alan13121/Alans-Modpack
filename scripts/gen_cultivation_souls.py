#!/usr/bin/env python3
"""Generates the soul banner (pictures, model, recipe) and the entity tags of the soul path.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them)."""
import json, os, random, struct, sys, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mods", "cultivation", "src", "main", "resources")
ASSETS, DATA = os.path.join(ROOT, "assets", "cultivation"), os.path.join(ROOT, "data", "cultivation")

def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: f.write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")

def png(path, px):
    if os.path.exists(path) and "--force" not in sys.argv: return
    raw = b"".join(b"\x00" + b"".join(bytes(max(0, min(255, int(v))) for v in p) for p in row) for row in px)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

# --- the banner: a pole from bottom left, cloth hanging from a cross bar, a skull on it. One picture per realm.
SHAPE = [
    "......o.........",
    ".....opo........",
    "...bbbbbbbbbbb..",
    "...tcccccccccT..",
    "....pcccccccc...",
    "....pccssscc....",
    "....pcsssssc....",
    "....pcsesesc....",
    "....pcsssssc....",
    "....pccsescc....",
    "....pcccccccc...",
    "....pcgcccgc....",
    "....pccgcgcc....",
    "....p.cc.ccc....",
    "....p..c..c.....",
    "....p...........",
]
#        cloth            trim (bar, tassels)  skull            glow
RANKS = [((72, 74, 84), (120, 96, 66), (206, 204, 190), (110, 200, 210)),
         ((44, 72, 92), (150, 116, 70), (214, 222, 214), (100, 220, 235)),
         ((38, 52, 104), (196, 160, 70), (220, 236, 240), (110, 235, 255)),
         ((74, 34, 104), (226, 186, 74), (236, 232, 255), (200, 130, 255)),
         ((112, 20, 32), (255, 214, 96), (255, 246, 220), (255, 120, 90))]

for rank, (cloth, trim, skull, glow) in enumerate(RANKS):
    rng = random.Random(rank)
    px = [[[0, 0, 0, 0] for _ in range(16)] for _ in range(16)]
    for y, row in enumerate(SHAPE):
        for x, c in enumerate(row):
            color = {"p": (104, 76, 46), "b": trim, "o": glow, "t": trim, "T": trim, "c": cloth, "s": skull, "e": glow, "g": glow}.get(c)
            if not color: continue
            f = 1 + rng.uniform(-0.05, 0.05)
            if c == "c": f *= 1.18 - (y - 3) * 0.035 - (0.12 if x % 3 == 0 else 0)
            if c == "p" and y % 4 == 3: f *= 0.8
            px[y][x] = [v * f for v in color] + [255]
    png(os.path.join(ASSETS, "textures", "item", f"soul_banner_{rank}.png"), px)
    write(os.path.join(ASSETS, "models", "item", f"soul_banner_{rank}.json"), {"parent": "minecraft:item/handheld", "textures": {"layer0": f"cultivation:item/soul_banner_{rank}"}})

model = lambda rank: {"type": "minecraft:model", "model": f"cultivation:item/soul_banner_{rank}"}
write(os.path.join(ASSETS, "items", "soul_banner.json"), {"model": {"type": "minecraft:select", "property": "minecraft:component", "component": "cultivation:soul_rank",
    "cases": [{"when": rank, "model": model(rank)} for rank in range(1, 5)], "fallback": model(0)}})
write(os.path.join(DATA, "recipe", "soul_banner.json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": ["#minecraft:banners"] + ["minecraft:bone"] * 4, "result": {"id": "cultivation:soul_banner"}})

# --- what the souls of different creatures can do. Names without a namespace are vanilla; everything else is optional.
TAGS = {
    "soul_boss": "#c:bosses ender_dragon wither warden elder_guardian",
    "vessel/flies": "allay bat bee blaze ender_dragon ghast happy_ghast parrot phantom vex wither mineworld:glow_bat",
    "vessel/climbs": "spider cave_spider cultivation:vine_spider",
    "vessel/leaps": "rabbit goat frog slime magma_cube horse donkey mule skeleton_horse zombie_horse camel camel_husk llama trader_llama breeze cat ocelot fox chicken armadillo mineworld:gem_slime cultivation:goldrend_wolf cultivation:flame_fox",
    "vessel/swift": "horse donkey mule skeleton_horse zombie_horse camel wolf fox ocelot cat rabbit dolphin ravager enderman piglin_brute hoglin zoglin cultivation:goldrend_wolf cultivation:flame_fox",
    "vessel/swims": "#minecraft:aquatic drowned turtle frog axolotl dolphin guardian elder_guardian squid glow_squid cod salmon pufferfish tropical_fish tadpole nautilus zombie_nautilus cultivation:darkwater_turtle",
    "vessel/sees": "bat cat ocelot fox wolf phantom enderman spider cave_spider warden silverfish endermite creaking glow_squid mineworld:glow_bat mineworld:ore_worm cultivation:goldrend_wolf cultivation:flame_fox cultivation:vine_spider",
    "soul_skill/blink": "enderman endermite shulker mineworld:city_enderman",
    "soul_skill/sonic": "warden guardian elder_guardian bat mineworld:glow_bat",
    "soul_skill/meteor": "ender_dragon wither",
    "soul_skill/fireball": "blaze ghast magma_cube strider happy_ghast cultivation:flame_fox",
    "soul_skill/burst": "creeper breeze mineworld:city_creeper",
    "soul_skill/volley": "skeleton bogged parched wither_skeleton pillager llama trader_llama bee pufferfish piglin mineworld:city_skeleton",
    "soul_skill/frost": "stray snow_golem polar_bear",
    "soul_skill/spikes": "iron_golem ravager evoker vex vindicator creaking goat silverfish mineworld:ore_golem mineworld:ore_worm cultivation:mountain_bear",
    "soul_skill/web": "spider cave_spider mooshroom cultivation:vine_spider",
    "soul_skill/mire": "slime witch frog sulfur_cube mineworld:gem_slime",
    "soul_skill/wave": "drowned dolphin squid glow_squid turtle cod salmon tropical_fish tadpole axolotl nautilus zombie_nautilus cultivation:darkwater_turtle",
    "soul_skill/blessing": "allay cow sheep villager wandering_trader sniffer",
}
for name, members in TAGS.items():
    values = [{"id": m if ":" in m else "minecraft:" + m, "required": False} for m in members.split()]
    write(os.path.join(DATA, "tags", "entity_type", name + ".json"), {"values": values})
print(len(RANKS), "banners,", len(TAGS), "tags")
