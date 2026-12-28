#!/usr/bin/env python3
"""Generates the talisman desk and the talismans: pictures, models, recipe, loot and the axe tag.
Data files are always rewritten; pictures only when they do not exist yet (--force redraws them)."""
import json, os, struct, sys, zlib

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
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(px[0]), len(px), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def item(name, model): write(f"{ASSETS}/items/{name}.json", {"model": {"type": "minecraft:model", "model": model}})

SHEET, EDGE, INK = (242, 215, 124), (201, 158, 70), (180, 32, 26)

# Eight by twelve, set in the middle of a sheet ten wide and sixteen high.
SIGNS = {
    "binding": ["...##...", "########", "...##...", "########", "#..##..#", "#..##..#", "#..##..#", "#..##..#", "########", "...##...", "...##...", "...##..."],
    "flame": [".....##.", "...##...", ".##.....", "...###..", ".....##.", "...##...", "#..##..#", "#.####.#", "#.#..#.#", "#.####.#", ".#.##.#.", "..####.."],
    "swift": [".#####..", "#.....#.", "#.###..#", "#.#.#..#", "#.##..#.", "#....#..", ".####...", "........", "##..##..", "..##..##", "##..##..", "..##..##"],
    "blades": ["######..", "...##...", ".##.....", "######..", "........", "...##...", "#.####.#", ".#.##.#.", "...##...", "#..##..#", ".#.##.#.", "...##..."],
    "vine": ["...##...", "..#..#..", ".....#.#", "...##.##", "..#.....", ".#...#..", "##..#.#.", "#.#..##.", "..#.....", "...##...", "#..##..#", ".##..##."],
    "frost": ["...##...", ".#.##.#.", "..####..", "##.##.##", "##.##.##", "..####..", ".#.##.#.", "...##...", "........", "#.#..#.#", "#.#..#.#", "..#..#.."],
    "mountain": ["...##...", "...##...", "#..##..#", "#..##..#", "#..##..#", "########", "........", "########", "#......#", "########", ".#.##.#.", "#.#..#.#"],
    "charm": [".##..##.", "########", "#.####.#", ".#.##.#.", "..####..", "...##...", "........", "..####..", ".#.##.#.", "#..##..#", ".#....#.", "..####.."],
    "stealth": ["..####..", ".##.....", ".#......", ".##.....", "..####..", "........", ".##.##..", "#..#..#.", "########", "........", "##..##..", "..##..##"],
    "giant": ["#######.", "#.......", "#.####..", "#.#..#..", "#.####..", "#.......", "#######.", "...##...", "########", "...##...", "..#..#..", ".#....#."],
    "passage": [".####...", "#....#..", "#.##.#..", "#..#.#..", ".##.#...", "...#....", "....#...", "...#.##.", "..#.#..#", "..#.##.#", "..#....#", "...####."],
    "thunder": [".######.", "#......#", "########", "....##..", "...##...", "..#####.", "....##..", "...##...", "..##....", "#..##..#", ".#.#..#.", "..#....."],
    "quell": ["...##...", "..####..", ".######.", "########", "..#..#..", ".######.", "........", "#.#.#.#.", ".#.#.#.#", "..####..", ".#.##.#.", "#..##..#"],
}
for name, rows in SIGNS.items():
    assert len(rows) == 12 and all(len(r) == 8 for r in rows), name
    px = [[[0, 0, 0, 0] for _ in range(16)] for _ in range(16)]
    for y in range(16):
        for x in range(3, 13): px[y][x] = list(EDGE if x in (3, 12) or y in (0, 15) else SHEET) + [255]
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "#": px[y + 2][x + 4] = list(INK) + [255]
    tex("item", f"{name}_talisman", px)
    # Blocks cannot use the pictures of items.
    if name == "binding": tex("block", "talisman_sheet", px)
    write(f"{ASSETS}/models/item/{name}_talisman.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cultivation:item/{name}_talisman"}})
    item(f"{name}_talisman", f"cultivation:item/{name}_talisman")

# --- effects on the HUD
ICONS = {
    "divine_speed": ((156, 240, 200), ["................", "......++++++....", ".....+*####+....", "....+*###++.....", "...+*###+.......", "..+*####++++....", "..++++*####+....", ".....+*##++.....",
        "....+*##+.......", "...+*#++..++++..", "..+*++...+*##+..", "..++....+*##+...", ".......+*##+....", "......+*#++.....", "......+++.......", "................"]),
    "concealed": ((168, 152, 226), ["................", "......++++......", "....++*##+......", "...+*###+.......", "..+*###+........", "..+*##+.........", "..+*##+.........", "..+*##+.....++..",
        "..+*###++.++*+..", "...+*####*##+...", "....++*###++....", "......++++......", "..++++++++++++..", "..+*########*+..", "..++++++++++++..", "................"]),
    "giant": ((232, 176, 96), ["................", ".......++.......", "......+**+......", ".....+*##*+.....", "....+*####*+....", "...+*######*+...", "..+++*####*+++..", "....+*####*+....",
        "....+*####*+....", "....+*####*+....", "....+*####*+....", "....++++++++....", "...+*######*+...", "...+########+...", "...++++++++++...", "................"]),
}
def shade(c, f): return [v * f for v in c]
for name, (color, rows) in ICONS.items():
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
    px = [[[0, 0, 0, 0] for _ in range(18)] for _ in range(18)]
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": px[y + 1][x + 1] = shade(color, {"#": 1.0, "+": 0.55, "*": 1.35}[c]) + [255]
    tex("mob_effect", name, px)

# --- the desk
def box(x0, y0, z0, x1, y1, z1, texture, top=None):
    def uv(face):
        a, b, c, d = (x0, z0, x1, z1) if face in ("up", "down") else (x0, 16 - y1, x1, 16 - y0) if face in ("north", "south") else (z0, 16 - y1, z1, 16 - y0)
        return [a, b, c, d]
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {f: {"uv": uv(f), "texture": "#" + (top if top and f == "up" else texture)} for f in ("north", "south", "east", "west", "up", "down")}}

sheet = box(4.5, 13, 3, 11.5, 13.2, 13, "paper", "sign")
# The sheet on the desk is the picture of a talisman without its empty sides.
sheet["faces"]["up"]["uv"] = [3, 0, 13, 16]
write(f"{ASSETS}/models/block/talisman_desk.json", {"parent": "minecraft:block/block", "textures": {"particle": "#wood", "wood": "minecraft:block/dark_oak_planks", "leg": "minecraft:block/stripped_dark_oak_log",
        "paper": "minecraft:block/yellow_terracotta", "sign": "cultivation:block/talisman_sheet", "ink": "minecraft:block/cinnabar", "stone": "minecraft:block/polished_deepslate"},
    "elements": [box(0, 11, 0, 16, 13, 16, "wood"), box(1, 0, 1, 3, 11, 3, "leg"), box(13, 0, 1, 15, 11, 3, "leg"), box(1, 0, 13, 3, 11, 15, "leg"), box(13, 0, 13, 15, 11, 15, "leg"),
        box(2, 8, 1.5, 14, 11, 2.5, "wood"), box(2, 8, 13.5, 14, 11, 14.5, "wood"),
        sheet, box(12.5, 13, 3, 15, 14, 6.5, "stone"), box(13, 14, 3.5, 14.5, 14.1, 6, "ink"), box(13, 13, 8, 13.6, 13.6, 14, "leg"), box(12.9, 12.95, 7, 13.7, 13.7, 8, "ink")]})
write(f"{ASSETS}/blockstates/talisman_desk.json", {"variants": {"": {"model": "cultivation:block/talisman_desk"}}})
item("talisman_desk", "cultivation:block/talisman_desk")
write(f"{DATA}/loot_table/blocks/talisman_desk.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "condition": {"type": "minecraft:survives_explosion"},
    "entries": [{"type": "minecraft:item", "name": "cultivation:talisman_desk"}]}]})
write(f"{DATA}/recipe/talisman_desk.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["PIP", "W W", "W W"],
    "key": {"P": "minecraft:paper", "I": "minecraft:ink_sac", "W": "#minecraft:planks"}, "result": {"id": "cultivation:talisman_desk"}})
write(os.path.join(ROOT, "data", "minecraft", "tags", "block", "mineable", "axe.json"), {"values": ["cultivation:talisman_desk", *[f"cultivation:{p}_log" for p in ("tea_tree", "sword_bamboo", "moon_lotus", "ember_maple", "ginseng_tree", "jianmu", "gourd_vine", "listening_bamboo", "soul_lotus", "falling_pear", "dusk_osmanthus", "jade_flute_bamboo", "firecracker_bamboo", "rainbow_bamboo", "firefly_locust")]]})
print("talisman data written")
