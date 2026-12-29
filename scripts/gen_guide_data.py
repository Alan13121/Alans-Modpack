#!/usr/bin/env python3
"""Generates the quest book (guide mod): advancements, reward loot tables, the quest screen's layout and language files.
The task list lives in docs/mods/guide.md; this script is its machine-readable twin.
Always rewrites everything under the guide mod's data and lang files."""
import json, os, re

ROOT = os.path.join(os.path.dirname(__file__), "..", "mods", "guide", "src", "main", "resources")
DATA = os.path.join(ROOT, "data", "guide")
LANG = os.path.join(ROOT, "assets", "guide", "lang")
BG = "minecraft:gui/advancements/backgrounds/"

TRINKETS = ["feather_charm", "night_vision_charm", "gills_charm", "skill_charm", "fire_ring", "speed_buckle",
            "spring_insole", "regen_charm", "magnet", "blast_ward", "thorns_ring", "hunter_charm", "master_charm"]

def mc(name): return "minecraft:" + name

# --- trigger builders: each returns (criteria dict, requirements list or None)
def tick():
    return {"start": {"trigger": "minecraft:tick"}}, None

def impossible():
    return {"done": {"trigger": "minecraft:impossible"}}, None

def has(*stacks):
    """Obtain every given (item or list of alternatives, count)."""
    criteria = {}
    for i, (item, count) in enumerate(stacks):
        predicate = {"items": item}
        if count > 1: predicate["count"] = {"min": count}
        criteria["has_%d" % i] = {"trigger": "minecraft:inventory_changed", "conditions": {"items": [predicate]}}
    return criteria, None

def placed(*groups):
    """Place a block from every group (a group is a list of alternatives)."""
    criteria, requirements = {}, []
    for gi, group in enumerate(groups):
        names = []
        for bi, block in enumerate(group):
            name = "placed_%d_%d" % (gi, bi)
            criteria[name] = {"trigger": "minecraft:placed_block",
                              "conditions": {"location": {"type": "minecraft:match_block", "blocks": block}}}
            names.append(name)
        requirements.append(names)
    return criteria, requirements

def below_zero():
    return {"deep": {"trigger": "minecraft:location", "conditions": {"player": {
        "type": "minecraft:entity_properties", "entity": "this",
        "predicate": {"minecraft:location": {"position": {"y": {"max": -0.5}}}}}}}}, None

def in_dimension(dimension):
    return {"enter": {"trigger": "minecraft:location", "conditions": {"player": {
        "type": "minecraft:entity_properties", "entity": "this",
        "predicate": {"minecraft:location": {"dimension": dimension}}}}}}, None

def both(first, second):
    """Everything two triggers ask for."""
    assert not first[0].keys() & second[0].keys()
    groups = lambda t: t[1] if t[1] is not None else [[name] for name in t[0]]
    return {**first[0], **second[0]}, groups(first) + groups(second)

# Every biome of a mine world: the old single biome and the six cave ecosystems.
MINE_WORLD_BIOMES = ["mineworld:mine", "mineworld:crystal_cave", "mineworld:lush_cave", "mineworld:dripstone_cave", "mineworld:ore_nest", "mineworld:sulfur_cave", "mineworld:deep_dark"]


def in_biome(biome):
    return {"enter": {"trigger": "minecraft:location", "conditions": {"player": {
        "type": "minecraft:entity_properties", "entity": "this",
        "predicate": {"minecraft:location": {"biomes": biome}}}}}}, None

def killed(*types, any_of=False):
    # By default every type must be killed; any_of=True is satisfied by any one of them.
    criteria = {}
    for t in types:
        criteria["killed_" + t.split(":")[1]] = {"trigger": "minecraft:player_killed_entity", "conditions": {"entity": {
            "type": "minecraft:entity_properties", "entity": "this", "predicate": {"minecraft:entity_type": t}}}}
    return criteria, [list(criteria)] if any_of else None

# --- the task list. (id, parent, frame, icon, trigger, exp, rewards, announce, zh title, zh desc, en title, en desc)
# rewards: list of (item, count) or (item, count, enchantments dict)
BACKGROUND = {"ch1": "stone", "ch2": "husbandry", "ch3": "adventure", "ch4": "nether", "ch5": "husbandry", "ch6": "end", "ch7": "adventure", "ch8": "stone", "ch9": "adventure"}
# The mod each chapter is about. Without it the whole chapter stays out of the game and out of the quest book: its advancements
# name items only that mod has, and a single unknown item keeps every world from loading.
CHAPTER_MODS = {"ch2": "alchemy_backpack", "ch3": "mineworld", "ch4": "logistics", "ch5": "shapeshift", "ch6": "combat", "ch7": "cultivation", "ch8": "atlas", "ch9": "mechanism"}
EIGHT_ORES = [mc("coal"), [mc("copper_ingot"), mc("raw_copper")], [mc("iron_ingot"), mc("raw_iron")], [mc("gold_ingot"), mc("raw_gold")],
              mc("redstone"), mc("lapis_lazuli"), mc("diamond"), mc("emerald")]
TREASURES = ["cultivation:" + t for t in ("soul_bell", "heaven_seal", "flying_boat", "jade_vase", "plantain_fan", "treasure_basin", "wind_fire_wheels",
                                          "god_whip", "cosmos_ring")]
CELLS = ["logistics:cell", "logistics:cell_2", "logistics:cell_3", "logistics:cell_4"]

TASKS = [
    # Chapter 1: start
    ("ch1/start", None, "task", mc("grass_block"), tick(), 5, [(mc("bread"), 8)], False,
     "歡迎來到 Alan's Modpack", "這是一份整合包任務書，隨時可以回來看。先挖礦吧。",
     "Welcome to Alan's Modpack", "This book guides you through the modpack. Start by mining."),
    ("ch1/iron_pickaxe", "ch1/start", "task", mc("iron_pickaxe"), has((mc("iron_pickaxe"), 1)), 20, [], False,
     "第一把鐵鎬", "做一把鐵鎬。", "First Iron Pickaxe", "Craft an iron pickaxe."),
    ("ch1/deep", "ch1/iron_pickaxe", "task", mc("deepslate"), below_zero(), 30, [(mc("torch"), 16)], False,
     "深入地底", "挖到 Y 小於 0 的深度。", "Into the Deep", "Dig below Y 0."),
    ("ch1/eight_ores", "ch1/deep", "goal", mc("diamond"), has(*[(o, 1) for o in EIGHT_ORES]), 100,
     [(mc("leather"), 5), (mc("chest"), 1)], False,
     "八礦齊備", "收集煤炭、銅、鐵、金、紅石、青金石、鑽石、綠寶石各一個，這剛好是礦世界的材料。",
     "All Eight Ores", "Collect coal, copper, iron, gold, redstone, lapis, diamond and emerald. They are what a mine world is made of."),

    # Chapter 2: alchemy
    ("ch2/backpack", None, "task", "alchemy_backpack:backpack", has(("alchemy_backpack:backpack", 1)), 50, [(mc("gold_ingot"), 4)], False,
     "煉金背包", "做出煉金背包。把物品放進去，會轉成能量。", "Alchemy Backpack", "Craft the alchemy backpack. Items put into it become energy."),
    ("ch2/first_deposit", "ch2/backpack", "task", mc("iron_ingot"), impossible(), 30, [], False,
     "第一次存入", "把一個物品放進背包轉成能量。", "First Deposit", "Put an item into the backpack to turn it into energy."),
    ("ch2/scholar", "ch2/first_deposit", "goal", mc("enchanted_book"), impossible(), 80, [(mc("diamond"), 2)], False,
     "博學", "讓背包學會 20 種物品。", "Scholar", "Let the backpack learn 20 different items."),
    ("ch2/redeem", "ch2/scholar", "task", mc("emerald"), impossible(), 50, [(mc("iron_ingot"), 16)], False,
     "兌換", "用能量從背包兌換出物品。", "Redeem", "Take an item out of the backpack with its energy."),

    # Chapter 3: mine world
    ("ch3/cauldron", None, "task", "mineworld:world_cauldron", impossible(), 100, [(mc("lapis_lazuli"), 16)], False,
     "世界鍋釜", "把八種礦物各一個丟進裝水的鍋釜，做出世界鍋釜。", "World Cauldron",
     "Throw one of each of the eight ores into a water cauldron to make a world cauldron."),
    ("ch3/enter", "ch3/cauldron", "task", mc("deepslate_diamond_ore"), in_biome(MINE_WORLD_BIOMES), 50, [(mc("torch"), 32)], False,
     "踏入礦世界", "站在世界鍋釜上蹲下，進入你的礦世界。", "Into the Mine World", "Stand on a world cauldron and sneak to enter your mine world."),
    ("ch3/harvest", "ch3/enter", "goal", mc("diamond_block"), has((mc("diamond"), 16), (mc("emerald"), 16), (mc("redstone"), 64)), 150,
     [(mc("iron_pickaxe"), 1, {"minecraft:efficiency": 2})], False,
     "豐收", "同時持有鑽石 16、綠寶石 16、紅石 64。", "Bumper Harvest", "Hold 16 diamonds, 16 emeralds and 64 redstone at once."),
    ("ch3/second_world", "ch3/harvest", "task", "mineworld:world_cauldron", impossible(), 100, [], False,
     "第二個世界", "做出第二個世界鍋釜，每一個都是不同的世界。", "A Second World", "Make a second world cauldron. Every one is a different world."),
    ("ch3/trade", "ch3/enter", "task", mc("gold_ingot"), impossible(), 50, [(mc("gold_ingot"), 8)], False,
     "第一筆城市交易", "在怪物城市和居民交易一次。", "First City Trade", "Trade once with a resident of a monster city."),
    ("ch3/bounty", "ch3/enter", "task", "mineworld:bounty_proof", has(("mineworld:bounty_proof", 1)), 100, [(mc("golden_apple"), 1)], False,
     "賞金獵人", "打倒通緝犯，取得第一張懸賞證明。", "Bounty Hunter", "Defeat a wanted mob and get your first bounty proof."),
    ("ch3/creatures", "ch3/enter", "task", "mineworld:gem_slime_spawn_egg",
     killed("mineworld:glow_bat", "mineworld:gem_slime", "mineworld:ore_golem", "mineworld:ore_worm", any_of=True), 80, [(mc("emerald"), 4)], False,
     "礦世界的住民", "打倒任一種礦世界生物：螢光蝠、寶石史萊姆、礦石魔像或礦蟲。",
     "Mine World Natives", "Defeat any mine world creature: a glow bat, gem slime, ore golem or ore worm."),
    ("ch3/abyss", "ch3/enter", "task", mc("sculk"), in_biome("mineworld:deep_dark"), 150, [(mc("torch"), 32)], False,
     "深淵", "在礦世界裡找到深淵，走進去。", "The Deep Dark", "Find the deep dark of a mine world and walk in."),

    # Chapter 4: logistics
    ("ch4/controller", None, "task", "logistics:controller", placed(["logistics:controller"]), 50, [(mc("redstone"), 16)], False,
     "倉庫的心臟", "放下倉庫控制器，一個網路只能有一個。", "The Heart of the Warehouse", "Place a warehouse controller. A network has exactly one."),
    ("ch4/terminal", "ch4/controller", "task", "logistics:terminal", placed(["logistics:terminal"]), 50, [(mc("iron_ingot"), 16)], False,
     "看見倉庫", "放下倉庫終端機，用物流電纜接到控制器。", "See the Warehouse", "Place a terminal and connect it to the controller with cable."),
    ("ch4/cell", "ch4/terminal", "task", "logistics:cell", has((CELLS, 1)), 80, [(mc("gold_ingot"), 8)], False,
     "第一個儲存單元", "取得儲存單元，它是倉庫的虛擬容量。", "First Storage Cell", "Get a storage cell. It holds the warehouse's virtual stock."),
    ("ch4/interfaces", "ch4/cell", "task", "logistics:storage_interface", placed(["logistics:storage_interface"], ["logistics:conduit"]), 100,
     [(mc("redstone"), 32)], False,
     "進出口", "放下儲存介面與導管，讓物品自動進出倉庫。", "In and Out", "Place a storage interface and a conduit to move items in and out automatically."),
    ("ch4/automation", "ch4/interfaces", "task", "logistics:autocrafter", placed(["logistics:crafting_terminal"], ["logistics:autocrafter"]), 150,
     [(mc("diamond"), 4)], False,
     "自動化", "放下合成終端機與自動合成器。", "Automation", "Place a crafting terminal and an auto crafter."),
    ("ch4/power_and_teleport", "ch4/automation", "goal", "logistics:teleporter",
     placed(["logistics:solar_generator", "logistics:coal_generator"], ["logistics:teleporter"]), 200, [(mc("coal"), 32)], False,
     "能源與傳送", "放下一台發電機，並放下傳送裝置。", "Power and Teleport", "Place a generator and a teleporter."),
    ("ch4/farm", "ch4/interfaces", "task", "logistics:farm_interface", placed(["logistics:farm_interface"]), 100, [(mc("bone_meal"), 32)], False,
     "農場", "放下農場介面，讓倉庫自動收割與補種。", "Farmhand", "Place a farm interface and let the warehouse harvest and replant."),
    ("ch4/channel", "ch4/automation", "task", "logistics:channel", placed(["logistics:channel"]), 100, [(mc("redstone"), 32)], False,
     "頻道", "放下頻道方塊，替這個網路開一個頻道。", "On the Air", "Place a channel block and open a channel for the network."),
    ("ch4/remote", "ch4/channel", "task", "logistics:wireless_terminal", both(placed(["logistics:antenna"]), has(("logistics:wireless_terminal", 1))), 150,
     [(mc("iron_ingot"), 16)], False,
     "遠端倉庫", "放下天線，並取得無線終端。", "Remote Access", "Place an antenna and get a wireless terminal."),
    ("ch4/chunk_loader", "ch4/automation", "task", "logistics:chunk_loader", placed(["logistics:chunk_loader"]), 150, [(mc("obsidian"), 8)], False,
     "常駐運轉", "放下區塊載入器，離開後倉庫也繼續運作。", "Always Running", "Place a chunk loader so the warehouse keeps working while you are away."),
    ("ch4/biggest_cell", "ch4/automation", "goal", "logistics:cell_4", has(("logistics:cell_4", 1)), 300, [(mc("diamond"), 4)], False,
     "最大單元", "取得第四級儲存單元。", "Biggest Cell", "Get a storage cell of the fourth tier."),

    # Chapter 5: shapeshift
    ("ch5/first_form", None, "task", mc("zombie_spawn_egg"), impossible(), 30, [], False,
     "第一個形態", "擊殺一隻生物，解鎖牠的形態。", "First Form", "Kill a mob to unlock its form."),
    ("ch5/first_transform", "ch5/first_form", "task", mc("pig_spawn_egg"), impossible(), 50, [(mc("golden_carrot"), 8)], False,
     "第一次變身", "按 V 打開變身選單，變成一種生物。", "First Transformation", "Press V to open the form menu and become a mob."),
    ("ch5/first_skill", "ch5/first_transform", "task", mc("fire_charge"), impossible(), 50, [], False,
     "技能", "變成有技能的形態，按 R 使用。", "Skill", "Become a form with a skill and press R to use it."),
    ("ch5/ten_forms", "ch5/first_skill", "task", mc("sculk_catalyst"), impossible(), 150, [(mc("diamond"), 2)], False,
     "收集家", "解鎖 10 種形態。", "Collector", "Unlock 10 forms."),
    ("ch5/thirty_forms", "ch5/ten_forms", "goal", mc("lectern"), impossible(), 400, [(mc("emerald"), 16)], False,
     "博物館", "解鎖 30 種形態。", "Museum", "Unlock 30 forms."),
    ("ch5/all_forms", "ch5/thirty_forms", "challenge", mc("dragon_head"), impossible(), 1000, [(mc("diamond"), 8)], True,
     "集齊所有形態", "解鎖全部可收集的形態。", "Every Form", "Unlock every collectable form."),

    # Chapter 6: the endgame
    ("ch6/trinket", None, "task", "combat:feather_charm", has((["combat:" + t for t in TRINKETS], 1)), 80, [(mc("leather"), 4)], False,
     "第一個飾品", "取得任一種飾品，按 K 打開飾品欄裝上。", "First Trinket", "Get any trinket and press K to wear it."),
    ("ch6/trinket_bag", "ch6/trinket", "task", "combat:trinket_bag", has(("combat:trinket_bag", 1)), 80, [(mc("leather"), 8)], False,
     "飾品袋", "取得飾品袋，把用不到的飾品收在一起。", "Trinket Bag", "Get a trinket bag to keep your spare trinkets together."),
    ("ch6/armor_upgrade", "ch6/trinket", "task", mc("iron_chestplate"), impossible(), 100, [], False,
     "鐵砧淬煉", "在鐵砧用礦物強化一件盔甲。", "Anvil Tempering", "Strengthen a piece of armor with an ore at an anvil."),
    ("ch6/bow_upgrade", "ch6/armor_upgrade", "task", mc("bow"), impossible(), 100, [(mc("arrow"), 64)], False,
     "弓手的手藝", "在鐵砧強化一把弓。", "Bowyer's Craft", "Upgrade a bow at an anvil."),
    ("ch6/vanilla_bosses", "ch6/bow_upgrade", "challenge", mc("nether_star"), killed(mc("wither"), mc("ender_dragon")), 500,
     [(mc("obsidian"), 16)], True,
     "兩大原版 Boss", "擊殺凋零與終界龍。形態祭壇需要一顆下界之星與一瓶龍息。",
     "The Two Bosses", "Defeat the Wither and the Ender Dragon. The form altar asks for a nether star and a dragon's breath."),
    ("ch6/form_king", "ch6/vanilla_bosses", "challenge", "combat:form_core", impossible(), 2000, [(mc("diamond_block"), 3)], True,
     "形態之王", "集齊所有一般形態，在形態祭壇擊敗形態之王，拿到形態碎片。", "The Form King", "Collect every common form (rare ones are not needed) and defeat the Form King at the form altar for form shards."),
    ("ch6/form_seed", "ch6/form_king", "goal", "combat:form_seed", has(("combat:form_seed", 1)), 300, [(mc("golden_apple"), 2)], False,
     "形態之種", "用形態碎片做出形態之種，它能召喚真・形態之王。", "Form Seed", "Craft a form seed from form shards. It calls the True Form King."),
    ("ch6/master_charm", "ch6/form_seed", "challenge", "combat:master_charm", has(("combat:master_charm", 1)), 500, [], True,
     "終局護符", "用形態之種召喚並擊敗真・形態之王，再用形態核心做出終局護符。", "Master's Charm", "Call the True Form King with a form seed, defeat it, and craft the master's charm from its form core."),

    # Chapter 7: cultivation
    ("ch7/first_path", None, "task", mc("iron_sword"), impossible(), 30, [], False,
     "踏上仙途", "按 H 打開修仙介面，選一條修煉路線。", "The First Step", "Press H to open the cultivation screen and choose a path."),
    ("ch7/sword_qi", "ch7/first_path", "task", mc("diamond_sword"), impossible(), 80, [(mc("iron_ingot"), 8)], False,
     "劍氣", "練劍累積 200 劍意，領悟劍氣。", "Sword Qi", "Train to 200 sword intent and learn sword qi."),
    ("ch7/sword_flight", "ch7/sword_qi", "task", mc("feather"), impossible(), 150, [(mc("gold_ingot"), 8)], False,
     "御劍", "累積 1000 劍意，學會踩著劍飛行。", "Sword Flight", "Reach 1000 sword intent and learn to fly on a sword."),
    ("ch7/sword_domain", "ch7/sword_flight", "goal", mc("netherite_sword"), impossible(), 800, [(mc("diamond"), 4)], False,
     "劍域", "累積 12000 劍意，領悟最後一層。", "Sword Domain", "Reach 12000 sword intent and learn the last layer."),
    ("ch7/native_sword", "ch7/first_path", "task", mc("golden_sword"), impossible(), 80, [(mc("iron_ingot"), 8)], False,
     "本命飛劍", "走劍修之路，在 H 介面打開飛劍畫面，放一把劍進去煉成本命。", "Native Sword", "Walk the sword path, open the native sword from the H screen and put a sword in."),
    ("ch7/sword_steering", "ch7/native_sword", "task", mc("ender_eye"), impossible(), 100, [(mc("gold_ingot"), 8)], False,
     "御物", "按住 N 操控飛劍，打倒一個敵人。", "Sword Steering", "Hold N to steer the sword and defeat an enemy with it."),
    ("ch7/sword_devour", "ch7/native_sword", "task", mc("anvil"), impossible(), 100, [(mc("lapis_lazuli"), 16)], False,
     "吞劍", "讓本命飛劍吞掉另一把劍，學走它的附魔。", "Devourer", "Let your native sword devour another one and take over its enchantments."),
    ("ch7/five_in_a_row", "ch7/sword_steering", "challenge", mc("spectral_arrow"), impossible(), 400, [(mc("diamond"), 2)], False,
     "一劍穿雲", "築基以後，讓飛劍一次穿過五個敵人。", "Through the Clouds", "From Foundation on, send the sword through five enemies in one go."),
    ("ch7/sword_guard", "ch7/sword_steering", "task", mc("shield"), impossible(), 300, [(mc("arrow"), 32)], False,
     "飛劍護主", "金丹以後，讓飛劍替你擋下敵人射來的箭。", "Guardian Sword", "From Golden Core on, let the sword knock down what an enemy shoots at you."),
    ("ch7/sword_core", "ch7/native_sword", "task", "cultivation:inner_core", impossible(), 200, [(mc("gold_ingot"), 8)], False,
     "劍中藏丹", "在飛劍畫面把一顆內丹嵌進本命飛劍。", "Heart of the Sword", "Set an inner core into your native sword, on its screen."),
    ("ch7/sword_spirit", "ch7/sword_guard", "task", mc("bell"), impossible(), 400, [(mc("amethyst_shard"), 16)], False,
     "劍靈甦醒", "帶著本命飛劍突破到元嬰，喚醒劍靈。", "The Spirit Wakes", "Reach Nascent Soul with a native sword and wake its spirit."),
    ("ch7/sword_unity", "ch7/sword_steering", "task", mc("wind_charge"), impossible(), 400, [(mc("lapis_lazuli"), 16)], False,
     "人劍合一", "元嬰以後，點一下 M，化成劍光衝出去。", "One With the Sword", "From Nascent Soul on, tap M and dash as a streak of light."),
    ("ch7/sword_cleave", "ch7/sword_unity", "goal", mc("mace"), impossible(), 800, [(mc("diamond"), 4)], False,
     "一劍開天", "化神以後，按住 M 蓄力，放開劈下。", "Splitting the Sky", "As a Deity, hold M until the sword is ready and let go."),
    ("ch7/boundless_intent", "ch7/sword_domain", "challenge", mc("netherite_sword"), impossible(), 1500, [(mc("diamond"), 8)], False,
     "劍意無邊", "走劍修之路，累積 24000 劍意。", "Boundless Intent", "Reach 24000 sword intent on the sword path."),
    ("ch7/meditation", "ch7/first_path", "task", mc("lily_pad"), impossible(), 50, [(mc("glow_berries"), 8)], False,
     "靜坐吐納", "走法修之路，按 B 打坐吸收靈氣。", "Breathe In", "Walk the spell path and press B to meditate."),
    ("ch7/first_spell", "ch7/meditation", "task", mc("fire_charge"), impossible(), 200, [(mc("lapis_lazuli"), 16)], False,
     "初窺法術", "金丹後，吸滿一種屬性的靈氣，學會第一個法術。", "First Spell", "At Golden Core, gather enough energy of one element to learn its spell."),
    ("ch7/five_elements", "ch7/first_spell", "goal", mc("nether_star"), impossible(), 500, [(mc("diamond"), 4)], False,
     "五行俱全", "學會金、木、水、火、土五種法術。", "Five Elements", "Learn the spells of all five elements."),
    ("ch7/first_combo", "ch7/first_spell", "task", mc("blaze_powder"), impossible(), 400, [(mc("gold_ingot"), 16)], False,
     "五行相生", "到了元嬰，在輪盤上滑過兩個屬性，放出一招組合技。", "In Combination", "At Nascent Soul, move over two elements on the wheel and cast their combination."),
    ("ch7/giant", "ch7/first_combo", "goal", mc("iron_block"), impossible(), 800, [(mc("diamond_block"), 1)], False,
     "法天象地", "到了化神，按 N 變成巨人。", "Heaven and Earth", "At Deity, press N to become a giant."),
    ("ch7/five_element_ding", "ch7/first_path", "task", "cultivation:five_element_ding", impossible(), 50, [(mc("copper_ingot"), 16)], False,
     "萬物皆五行", "做一個五行鼎，把任何東西轉換成元素。", "All Things Are Five", "Craft a Five-Element Ding and dissolve anything into elements."),
    ("ch7/first_cauldron", "ch7/five_element_ding", "task", "cultivation:copper_cauldron", impossible(), 100, [(mc("coal"), 16)], False,
     "開爐", "在五行鼎的「鑄爐」分頁鑄造一座丹爐，丹修之路就此打開。", "Light the Cauldron", "Forge a cauldron on the ding's Forge tab; that opens the alchemy path."),
    ("ch7/first_pill", "ch7/first_cauldron", "task", "cultivation:rejuvenation_pill", impossible(), 100, [(mc("gold_ingot"), 8)], False,
     "第一爐丹", "放下丹爐，用靈草和元素煉出一顆丹藥。", "First Batch", "Place the cauldron and brew a pill from a herb and elements."),
    ("ch7/alchemist", "ch7/first_pill", "task", "cultivation:qi_gathering_pill", impossible(), 200, [(mc("lapis_lazuli"), 16)], False,
     "升品", "走丹修之路，煉出更高品的丹藥，渡劫升品。", "Rising Grade", "On the alchemy path, brew a better pill and survive the tribulation to rise a grade."),
    ("ch7/native_cauldron", "ch7/alchemist", "goal", "cultivation:heaven_burning_cauldron", impossible(), 600, [(mc("diamond"), 4)], False,
     "本命丹爐", "成為六品煉丹師，手持六品以上的丹爐按 M，與它相連。", "Bound for Life", "As a Grade 6 Alchemist, hold a cauldron of Grade 6 or better and press M to bind it."),
    ("ch7/ninth_grade", "ch7/native_cauldron", "challenge", "cultivation:nine_dragons_cauldron", impossible(), 1500, [(mc("diamond_block"), 2)], True,
     "九品煉丹師", "撐過九道天雷，成為九品煉丹師。", "Grade 9 Alchemist", "Survive nine lightning strikes and become a Grade 9 Alchemist."),
    ("ch7/first_soul", "ch7/first_path", "task", "cultivation:soul_banner", impossible(), 50, [(mc("bone"), 16)], False,
     "收魂入幡", "走煉魂之路，帶著魂幡擊殺生物，收下第一個靈魂。", "Into the Banner", "On the soul path, slay a creature while carrying a soul banner."),
    ("ch7/refining", "ch7/first_soul", "task", "minecraft:soul_lantern", impossible(), 80, [(mc("iron_ingot"), 8)], False,
     "煉化魂力", "按 B 打坐，把收來的靈魂煉成魂力。", "Refining Souls", "Press B to meditate and refine what you gathered into soul power."),
    ("ch7/soul_host", "ch7/refining", "task", "cultivation:soul_banner", impossible(), 150, [(mc("gold_ingot"), 8)], False,
     "揮幡招魂", "築基後按 X 揮動魂幡，召出靈魂助戰。", "Wave the Banner", "From Foundation on, press X to call souls to your side."),
    ("ch7/main_soul", "ch7/soul_host", "task", "minecraft:soul_campfire", impossible(), 300, [(mc("golden_carrot"), 16)], False,
     "凝聚主魂", "結成金丹後打開魂幡（Z），把同種靈魂凝成主魂。", "A Main Soul", "With a Golden Core, open the banner (Z) and condense a main soul."),
    ("ch7/possession", "ch7/soul_host", "task", "minecraft:sculk_shrieker", impossible(), 300, [(mc("lapis_lazuli"), 16)], False,
     "靈魂附身", "讓一個靈魂附在自己身上，借用牠的能力。", "Possessed", "Let a soul into your own body and borrow its gifts."),
    ("ch7/war_soul", "ch7/main_soul", "goal", "minecraft:wither_skeleton_skull", impossible(), 600, [(mc("diamond"), 4)], False,
     "戰魂降世", "元嬰後按 N，把所有主魂融合成巨大的戰魂。", "The War Soul", "With a Nascent Soul, press N to fuse all main souls into a giant."),
    ("ch7/night_parade", "ch7/war_soul", "challenge", "minecraft:soul_torch", impossible(), 1000, [(mc("diamond_block"), 1)], False,
     "百鬼夜行", "化神後按 M，放出所有靈魂橫掃四方。", "Night Parade", "As a Deity, press M and let every soul loose at once."),
    ("ch7/iron_fist", "ch7/first_path", "task", mc("leather"), impossible(), 50, [(mc("cooked_beef"), 16)], False,
     "鐵拳", "走體修，空手打中一隻生物。", "Iron Fist", "Walk the body path and hit a creature with your bare hands."),
    ("ch7/horse_stance", "ch7/iron_fist", "task", mc("magma_block"), impossible(), 100, [(mc("iron_ingot"), 8)], False,
     "扎馬步", "按 B 扎馬步，在岩漿、仙人掌或水裡讓身體受傷。", "Horse Stance", "Press B for the horse stance and let lava, cactus or water harden you."),
    ("ch7/thunder_tempering", "ch7/iron_fist", "task", mc("lightning_rod"), impossible(), 150, [(mc("copper_ingot"), 32)], False,
     "雷淬", "走體修，硬扛一道天雷或閃電。", "Thunder Tempering", "On the body path, take a bolt of lightning head on."),
    ("ch7/full_tempering", "ch7/horse_stance", "goal", mc("netherite_scrap"), impossible(), 400, [(mc("diamond"), 4)], False,
     "百煉成鋼", "把任何一種淬體練到 1000 點。", "Forged by Harm", "Bring any one tempering to 1000 points."),
    ("ch7/golden_body", "ch7/horse_stance", "goal", mc("golden_chestplate"), impossible(), 400, [(mc("gold_block"), 2)], False,
     "金身", "修到金丹後按 X，讓全身泛起金光。", "Golden Body", "At Golden Core, press X and let your body shine."),
    ("ch7/demon", "ch7/first_path", "task", "cultivation:blood_altar", impossible(), 150, [(mc("redstone"), 32)], False,
     "一念入魔", "做一座血祭壇，獻上自己的血，種下魔種。入魔後不能轉修。", "The Fall", "Build a blood altar, give your own blood and plant a demon seed. There is no changing paths afterwards."),
    ("ch7/blood_sacrifice", "ch7/demon", "task", "minecraft:redstone_block", impossible(), 150, [(mc("leather"), 16)], False,
     "血祭", "把一隻生物引上血祭壇，讓祭壇吸乾牠。", "Blood Sacrifice", "Lure a creature onto the blood altar and let it be drained."),
    ("ch7/demon_hand", "ch7/demon", "task", "minecraft:nether_wart_block", impossible(), 300, [(mc("golden_carrot"), 16)], False,
     "奪元魔手", "魔種三轉後按 N，用魔手抓來一隻生物。", "The Demon Hand", "From the third turn on, press N and drag a creature over."),
    ("ch7/demon_infant", "ch7/demon_hand", "goal", "minecraft:crying_obsidian", impossible(), 600, [(mc("diamond"), 4)], False,
     "魔種成熟", "撐過十八道天雷，修成魔嬰。", "The Demon Infant", "Survive eighteen lightning strikes and become a Demon Infant."),
    ("ch7/avatar", "ch7/demon_infant", "goal", "minecraft:armor_stand", impossible(), 600, [(mc("golden_apple"), 4)], False,
     "身外化身", "在血祭壇用不死圖騰和五行元素煉出分身，按 Y 切換身體。", "A Second Body", "Shape an avatar on the blood altar from a totem of undying and the five elements; press Y to swap bodies."),
    ("ch7/heavenly_demon", "ch7/avatar", "challenge", "minecraft:wither_rose", impossible(), 1500, [(mc("diamond_block"), 2)], True,
     "天魔", "分身把兩條路線修到元嬰後，撐過三十六道天雷。", "Heavenly Demon", "Bring two of the avatar's paths to Nascent Soul, then survive thirty-six lightning strikes."),
    ("ch7/descent", "ch7/heavenly_demon", "goal", "minecraft:netherrack", impossible(), 600, [(mc("diamond"), 8)], False,
     "天魔降世", "按 M 變成天魔。", "Demon Descent", "Press M and become the heavenly demon."),
    ("ch7/spirit_stone", "ch7/first_path", "task", "cultivation:low_grade_spirit_stone", has(("cultivation:low_grade_spirit_stone", 1)), 50, [(mc("copper_ingot"), 16)], False,
     "靈石", "用石鎬以上在主世界挖到下品靈石。", "Spirit Stones", "Mine a low-grade spirit stone in the overworld with a stone pickaxe or better."),
    ("ch7/first_array", "ch7/spirit_stone", "task", "cultivation:array_plate", impossible(), 100, [(mc("redstone"), 16)], False,
     "初布陣法", "讓一座自己放的陣法運轉起來。", "First Array", "Get an array you placed running."),
    ("ch7/permanent_array", "ch7/first_array", "task", "cultivation:gathering_array_1", impossible(), 150, [(mc("gold_ingot"), 8)], False,
     "生生不息", "在陣盤裡放一座同星以上的聚靈陣，讓陣法永久運轉。", "Everlasting", "Put a gathering array of the same stars or more into a plate, so the array runs for good."),
    ("ch7/compound_array", "ch7/permanent_array", "goal", "cultivation:gathering_array_3", impossible(), 400, [(mc("diamond"), 4)], False,
     "複合大陣", "讓三種不同的陣法同時籠罩一座陣盤。", "Compound Array", "Have three different arrays cover the same plate."),
    ("ch7/five_star_array", "ch7/permanent_array", "challenge", "cultivation:immortal_spirit_stone", impossible(), 1500, [(mc("diamond_block"), 2)], True,
     "仙陣", "用陣盤布成一座五星陣法。", "Immortal Array", "Set up a five-star array on a plate."),
    ("ch7/storage_bag", "ch7/spirit_stone", "task", "cultivation:low_storage_bag", impossible(), 100, [(mc("leather"), 16)], False,
     "袖裡乾坤", "打開儲物袋，讓它認你為主。", "A World Up Your Sleeve", "Open a storage bag and make it yours."),
    ("ch7/first_beast", "ch7/first_path", "task", "cultivation:inner_core", has(("cultivation:inner_core", 1)), 80, [(mc("cooked_beef"), 16)], False,
     "斬妖取丹", "打倒野外的妖獸，撿起牠的內丹。", "Core of a Beast", "Bring down a spirit beast in the wild and pick up its inner core."),
    ("ch7/core_used", "ch7/first_beast", "task", "cultivation:flame_fox_spawn_egg", impossible(), 150, [(mc("gold_ingot"), 8)], False,
     "以丹養道", "吞下一顆內丹，或用內丹煉一次丹。", "Food for the Way", "Swallow an inner core, or brew with one."),
    ("ch7/great_beast", "ch7/first_beast", "goal", "cultivation:mountain_bear_spawn_egg", impossible(), 600, [(mc("diamond"), 4)], False,
     "大妖伏誅", "打倒一隻四階以上的妖獸。", "Great Beast Slain", "Defeat a spirit beast of grade 4 or higher."),
    ("ch7/first_pet", "ch7/first_beast", "task", "cultivation:spirit_pet_ring", impossible(), 200, [(mc("cooked_beef"), 16)], False,
     "第一隻靈獸", "把妖獸打到生命 30% 以下，用靈獸環收服牠。", "First Spirit Pet", "Bring a spirit beast below 30% health and tame it with a Spirit Pet Ring."),
    ("ch7/ride_pet", "ch7/first_pet", "task", "cultivation:goldrend_wolf_spawn_egg", impossible(), 200, [(mc("golden_carrot"), 16)], False,
     "騎上靈獸", "按 G 召喚靈獸，對牠按右鍵騎上去。", "In the Saddle", "Call your spirit pet with G and right-click it to ride."),
    ("ch7/pet_evolved", "ch7/first_pet", "goal", "cultivation:vine_spider_spawn_egg", impossible(), 400, [(mc("diamond"), 2)], False,
     "破繭化形", "餵內丹或一起打怪，讓靈獸升到下一階。", "Growing Up", "Feed a spirit pet cores or fight beside it until it evolves."),
    ("ch7/pet_king", "ch7/pet_evolved", "challenge", "cultivation:mountain_bear_spawn_egg", impossible(), 1500, [(mc("diamond_block"), 2)], False,
     "吾家有王", "把一隻靈獸養到 50 級，長成妖王型態。", "A King of Your Own", "Raise a spirit pet to level 50, where it takes the form of a king."),
    ("ch7/five_pets", "ch7/first_pet", "challenge", "cultivation:darkwater_turtle_spawn_egg", impossible(), 1000, [(mc("diamond"), 8)], False,
     "五行齊聚", "五種靈獸都收服過一次，不用同時擁有。", "All Five Elements", "Have tamed each of the five kinds once. You need not keep them all."),
    ("ch7/refining_forge", "ch7/first_path", "task", "cultivation:refining_forge", placed(["cultivation:refining_forge"]), 100, [(mc("copper_ingot"), 16)], False,
     "煉器台", "放下煉器台，在上面鍛打法寶。", "The Refining Forge", "Place a refining forge, where treasures are hammered out."),
    ("ch7/first_treasure", "ch7/refining_forge", "task", "cultivation:heaven_seal", has((TREASURES, 1)), 200, [(mc("gold_ingot"), 8)], False,
     "第一件法寶", "取得任一件法寶。", "First Treasure", "Get any one of the nine treasures."),
    ("ch7/grotto", "ch7/foundation", "task", mc("cherry_sapling"), in_dimension("cultivation:grotto"), 200, [(mc("bone_meal"), 32)], False,
     "洞天", "築基後按 U，走進只屬於你的浮空島。", "Grotto-Heaven", "From Foundation on, press U and step onto an island of your own."),
    ("ch7/nine_treasures", "ch7/first_treasure", "challenge", "cultivation:cosmos_ring", has(*[(t, 1) for t in TREASURES]), 1500, [(mc("diamond_block"), 2)], True,
     "九寶齊聚", "九件法寶都拿到過一次。", "All Nine", "Have held each of the nine treasures."),
    ("ch7/core_inlaid", "ch7/first_treasure", "task", "cultivation:god_whip", impossible(), 200, [(mc("gold_ingot"), 8)], False,
     "寶中藏丹", "在煉器台把一顆內丹嵌進法寶。", "A Core Within", "Set an inner core into a treasure at the refining forge."),
    ("ch7/secret_realm", "ch7/first_beast", "task", "cultivation:gate_core", impossible(), 200, [(mc("torch"), 32)], False,
     "別有洞天", "在野外找到一座石門，開啟它，走進秘境。", "Another World", "Find a stone gate in the wild, open it and walk into the secret realm."),
    ("ch7/secret_trial", "ch7/secret_realm", "task", mc("lightning_rod"), impossible(), 300, [(mc("golden_apple"), 2)], False,
     "通過試煉", "通過秘境裡的一座試煉：劍廊、雷池或守碑。", "Put to the Test", "Pass the trial of a secret realm: the sword gallery, the thunder pool or the stele."),
    ("ch7/beast_king", "ch7/secret_realm", "goal", mc("golden_helmet"), impossible(), 800, [(mc("diamond"), 6)], False,
     "妖王授首", "打倒鎮守秘境主殿的妖王。", "The King Is Dead", "Defeat the beast king that guards the palace of a secret realm."),
    ("ch7/first_plant", None, "task", "cultivation:tea_tree_seed", impossible(), 100, [(mc("bone_meal"), 32)], False,
     "種下仙緣", "種下第一棵靈植。種子來自秘境藥圃、妖獸、釣魚和地獄要塞。", "A Seed of Fate", "Plant your first spirit plant. Seeds come from secret realms, beasts, fishing and nether fortresses."),
    ("ch7/ancient_plant", "ch7/first_plant", "goal", "cultivation:tea_tree_log", impossible(), 400, [(mc("golden_apple"), 2)], False,
     "參天", "把一棵靈植養到參天。用靈石、內丹餵它會快很多。", "Touching the Sky", "Raise a spirit plant until it towers. Feeding it spirit stones and inner cores speeds it up a lot."),
    ("ch7/five_plants", "ch7/first_plant", "goal", "cultivation:moon_lotus_seed", impossible(), 600, [(mc("diamond"), 4)], False,
     "五行俱全", "五種靈植都種過一次。", "All Five Elements", "Have planted each of the five spirit plants."),
    ("ch7/five_teas", "ch7/first_plant", "challenge", "cultivation:insight_tea", impossible(), 800, [(mc("diamond"), 6)], False,
     "品茗五味", "五種茶都喝過一次。別人請的也算。", "A Taste of Everything", "Have drunk each of the five teas. Being served counts."),
    ("ch7/first_hybrid", "ch7/ancient_plant", "task", "cultivation:tea_tree_glowing_leaves", impossible(), 300, [(mc("emerald"), 8)], False,
     "天作之合", "讓兩棵不同的靈植在中間長出一株新品種。兩棵都要大樹以上，相距 12 格內。", "Made for Each Other", "Let two different spirit plants have a seedling of a new kind between them. Both have to be great, and within 12 blocks."),
    ("ch7/jianmu", "ch7/first_hybrid", "goal", "cultivation:jianmu_seed", impossible(), 600, [(mc("diamond"), 4)], False,
     "建木通天", "種出建木。哪兩種靈植能生出它，要自己試。", "The Tree That Reaches Heaven", "Grow a jianmu. Which two plants bring it forth is for you to find out."),
    ("ch7/full_almanac", "ch7/first_hybrid", "challenge", "cultivation:gourd_vine_seed", impossible(), 1000, [(mc("diamond"), 8)], False,
     "靈植圖鑑", "填滿靈植圖鑑：五種靈植都種過，十種組合都試過。蹲下、空手對靈根按右鍵可以打開圖鑑。", "The Whole Almanac", "Fill the almanac: plant all five kinds and try all ten crossings. Sneak and right-click a root with an empty hand to open it."),
    ("ch7/first_talisman", None, "task", "cultivation:binding_talisman", impossible(), 100, [(mc("paper"), 32)], False,
     "第一張符", "做一張符案，在上面描出一張符。畫得再歪也能用。", "First Talisman", "Make a talisman desk and trace a talisman on it. Even a crooked one works."),
    ("ch7/talisman_stack", "ch7/first_talisman", "task", "cultivation:flame_talisman", impossible(), 200, [(mc("gunpowder"), 16)], False,
     "五張一起爆", "1 秒內把五張同種的五行符貼在同一個敵人身上，讓它們一起發動。", "Five at Once", "Stick five element talismans of one kind on the same enemy within a second, so that they go off together."),
    ("ch7/talisman_trap", "ch7/first_talisman", "task", "cultivation:mountain_talisman", impossible(), 200, [(mc("paper"), 64)], False,
     "請君入伏", "把五行符貼在方塊上當陷阱，用它打倒一個敵人。", "Watch Your Step", "Stick an element talisman on a block as a trap, and bring down an enemy with it."),
    ("ch7/talisman_combo", "ch7/talisman_stack", "task", "cultivation:charm_talisman", impossible(), 200, [(mc("paper"), 64)], False,
     "二符合一", "把兩種湊得起來的符貼在同一個敵人或同一個方塊上。試過的組合會記在符案的「組合」頁。", "Two Make One", "Stick two talismans that go together on the same enemy or the same block. The desk remembers the combinations you have tried."),
    ("ch7/all_combos", "ch7/talisman_combo", "challenge", "cultivation:passage_talisman", impossible(), 1000, [(mc("diamond"), 8)], False,
     "符道大成", "八種符籙組合都發動過一次。", "Master of Talismans", "Set off each of the eight combinations once."),
    ("ch7/immortal_talisman", "ch7/first_talisman", "challenge", "cultivation:blades_talisman", impossible(), 800, [(mc("diamond"), 6)], False,
     "一筆不差", "畫出一張仙品的符。", "Not a Hair Off", "Draw a talisman of immortal grade."),
    ("ch7/spirit_sense", "ch7/first_path", "task", mc("ender_eye"), impossible(), 100, [(mc("golden_carrot"), 8)], False,
     "神識初開", "點一下左 Alt，用神識看看四周。走任何一條修仙路線都可以。", "The Inner Eye Opens", "Tap Left Alt and look around with your spirit sense. Any path will do."),
    ("ch7/ten_enemies", "ch7/spirit_sense", "task", mc("spyglass"), impossible(), 200, [(mc("emerald"), 4)], False,
     "十面埋伏", "用神識一次掃到十個敵人。", "Surrounded", "Find ten enemies with a single wave of the spirit sense."),
    ("ch7/foundation", "ch7/first_path", "task", mc("lightning_rod"), impossible(), 150, [(mc("golden_apple"), 1)], False,
     "渡劫築基", "撐過三道天雷，突破到築基。", "Foundation", "Survive three lightning strikes and reach Foundation."),
    ("ch7/golden_core", "ch7/foundation", "task", mc("gold_block"), impossible(), 300, [(mc("golden_carrot"), 16)], False,
     "結成金丹", "撐過六道天雷，突破到金丹。", "Golden Core", "Survive six lightning strikes and reach Golden Core."),
    ("ch7/nascent_soul", "ch7/golden_core", "goal", mc("amethyst_shard"), impossible(), 600, [(mc("diamond"), 4)], False,
     "破丹成嬰", "撐過九道天雷，突破到元嬰。", "Nascent Soul", "Survive nine lightning strikes and reach Nascent Soul."),
    ("ch7/deity", "ch7/nascent_soul", "challenge", mc("beacon"), impossible(), 1500, [(mc("diamond_block"), 2)], True,
     "化神", "撐過十八道天雷，突破到化神。", "Deity", "Survive eighteen lightning strikes and reach Deity."),
    ("ch8/open_map", None, "task", mc("filled_map"), impossible(), 50, [(mc("bread"), 8)], False,
     "山河在握", "按 ` 打開大地圖（Tab 上面那個鍵）。", "The Land in Hand", "Press ` (the key above Tab) to open the large map."),
    ("ch8/first_marker", "ch8/open_map", "task", mc("red_banner"), impossible(), 80, [(mc("torch"), 16)], False,
     "到此一遊", "在地圖上插一個標記：在大地圖點右鍵，或按住 ` 選「標記這裡」。", "I Was Here", "Place a marker: right-click on the large map, or hold ` and choose Mark this place."),
    ("ch8/death_point", "ch8/first_marker", "task", mc("skeleton_skull"), impossible(), 100, [(mc("cooked_beef"), 16)], False,
     "失而復得", "跟著骷髏標記，回到自己死掉的地方。", "Lost and Found", "Follow the skull marker back to the place where you died."),
    ("ch8/five_places", "ch8/open_map", "task", mc("compass"), impossible(), 150, [(mc("golden_carrot"), 16)], False,
     "行萬里路", "讓地圖記下五種不同的地點：走近村莊、神殿、秘境石門之類的地方就會記下。", "Well Travelled", "Have the map note five kinds of places: just come close to a village, a temple, a gate and so on."),
    ("ch8/monster_city", "ch8/five_places", "goal", mc("lantern"), impossible(), 200, [(mc("diamond"), 2)], False,
     "別有洞天", "在礦世界發現一座怪物城市。", "A City Down There", "Find a monster city in a mine world."),
    ("ch8/far_sight", "ch8/open_map", "challenge", mc("ender_pearl"), impossible(), 500, [(mc("diamond"), 4)], False,
     "神遊千里", "修到化神，在大地圖去過的地方點右鍵選「神識探查」。", "A Thousand Miles Away", "Reach Deity, right-click a place you know on the large map and choose Look with the spirit sense."),
    # Chapter 9: mechanisms
    ("ch9/first_door", None, "task", "mechanism:ruler", impossible(), 80, [(mc("redstone"), 16)], False,
     "第一扇機關門", "用機關尺框住一面牆，把它做成會動的門。", "The First Door", "Frame part of a wall with the artisan's ruler and make it a door."),
    ("ch9/ride_lift", "ch9/first_door", "task", mc("bamboo_mosaic"), impossible(), 120, [(mc("golden_carrot"), 16)], False,
     "搭上雲台", "站在雲台上到另一層：框一塊地板，在每一層掛樓層牌，再跳一下。", "Going Up", "Ride a cloud platform to another storey: frame a floor, hang a storey plaque on every storey and jump."),
    ("ch9/secret", "ch9/first_door", "task", mc("bookshelf"), impossible(), 120, [(mc("emerald"), 4)], False,
     "書中自有暗室", "把書櫃做成暗格，敲一下打開它。", "Behind the Books", "Make a secret door of a bookshelf and knock to open it."),
    ("ch9/five_at_once", "ch9/first_door", "challenge", "mechanism:hidden_button", impossible(), 300, [(mc("diamond"), 4)], False,
     "牽一髮而動全身", "用一個開關啟動五個機關。", "All at Once", "Set five mechanisms going with a single switch."),
    ("ch9/first_puppet", "ch9/first_door", "task", "mechanism:puppet_bench", impossible(), 120, [(mc("copper_ingot"), 16)], False,
     "木人初醒", "在機關台組裝第一具傀儡。", "It Moves!", "Put your first puppet together at an artisan's bench."),
    ("ch9/puppet_diamond", "ch9/first_puppet", "goal", mc("diamond_ore"), impossible(), 200, [(mc("emerald"), 8)], False,
     "代勞有道", "讓開山手傀儡替你挖到一顆鑽石。", "Somebody Else's Pickaxe", "Have a puppet dig up a diamond for you."),
    ("ch9/four_jobs", "ch9/first_puppet", "challenge", "mechanism:warrant", impossible(), 300, [(mc("diamond"), 4)], False,
     "各司其職", "派出四種工作：開山手、伐木手、採藥手、挑夫手。", "Everyone Has a Job", "Give out all four jobs: digger, feller, gatherer and porter."),
    ("ch9/first_plan", "ch9/first_puppet", "goal", "mechanism:plan_scroll", impossible(), 300, [(mc("emerald"), 16)], False,
     "按圖施工", "讓營造手照營造圖卷蓋完一棟房子。", "According to Plan", "Have a builder finish a house after a building scroll."),
    ("ch9/ten_at_once", "ch9/four_jobs", "challenge", mc("carved_pumpkin"), impossible(), 500, [(mc("diamond"), 8)], False,
     "十方齊動", "讓十具傀儡同時工作。", "Ten Pairs of Hands", "Keep ten puppets at work at the same time."),
]

# A tab only shows once its root is done (or an ancestor within two steps is), and the real first task of
# chapters 2-9 needs the player to actually do something. So each of those chapters gets a header that
# completes on the first tick, silently, and the old first task hangs under it.
HEADERS = {
    "ch2": ("alchemy_backpack:backpack", "第二章：煉金", "煉金背包與物品兌換。", "Chapter 2: Alchemy", "The alchemy backpack and item redemption."),
    "ch3": ("mineworld:world_cauldron", "第三章：礦世界", "用鍋釜開出專屬礦物維度。", "Chapter 3: Mine World", "Open ore dimensions with the cauldron."),
    "ch4": ("logistics:controller", "第四章：物流", "倉庫、終端與自動化。", "Chapter 4: Logistics", "Warehouses, terminals and automation."),
    "ch5": (mc("zombie_spawn_egg"), "第五章：變身", "收集形態並變身。", "Chapter 5: Shapeshift", "Collect forms and transform."),
    "ch6": ("combat:feather_charm", "第六章：終局", "飾品、鐵砧強化與 Boss。", "Chapter 6: Endgame", "Trinkets, anvil upgrades and bosses."),
    "ch7": (mc("iron_sword"), "第七章：修仙", "修煉、渡劫、劍意、法術、煉丹、煉魂、煉體與入魔。", "Chapter 7: Cultivation", "Training, tribulations, sword intent, spells, alchemy, souls, bare fists and the demonic path."),
    "ch8": (mc("filled_map"), "第八章：山河圖", "地圖、標記、地點與回家的路。", "Chapter 8: Atlas", "Maps, markers, places and the way home."),
    "ch9": ("mechanism:ruler", "第九章：機關術", "會動的牆、雲台與暗格。", "Chapter 9: Mechanisms", "Walls that move, cloud platforms and secret doors."),
}
HEADER_IDS = {c + "/intro" for c in HEADERS}
TASKS = [t for c, h in sorted(HEADERS.items()) for t in [(c + "/intro", None, "goal", h[0], tick(), 0, [], False, h[1], h[2], h[3], h[4])]] + [
    (t[0], c + "/intro", *t[2:]) if t[1] is None and (c := t[0].split("/")[0]) in HEADERS else t for t in TASKS]

# --- the handbook (dev.alan.guide.client.HandbookScreen): the chapter text lives in guide_handbook.py; each chapter ends
# with a quest section generated from TASKS, so titles, descriptions and rewards always match the quest book.
import guide_handbook
from guide_handbook import REWARD_NAMES

TASK_BY_ID = {t[0]: t for t in TASKS}

def quest_section(ids):
    if not ids: return "", ""
    zh_lines, en_lines = ["# 相關任務"], ["# Quests"]
    for tid in ids:
        _, _, _, _, _, exp, items, _, zt, zd, et, ed = TASK_BY_ID[tid]
        zr, er = ["經驗 %d" % exp], ["%d XP" % exp]
        for entry in items:
            zn, enn = REWARD_NAMES[entry[0]]
            zr.append(zn if entry[1] == 1 else "%s ×%d" % (zn, entry[1]))
            er.append(enn if entry[1] == 1 else "%d %s" % (entry[1], enn))
        zh_lines.append("- %s：%s獎勵：%s。" % (zt, zd, "、".join(zr)))
        en_lines.append("- %s: %s Reward: %s." % (et, ed, ", ".join(er)))
    return "\n" + "\n".join(zh_lines), "\n" + "\n".join(en_lines)

BOOK = [(icon, zt, et, zb + quest_section(ids)[0], eb + quest_section(ids)[1]) for icon, zt, et, zb, eb, ids in guide_handbook.BOOK]
assert sorted(tid for entry in guide_handbook.BOOK for tid in entry[5]) == sorted(
    t[0] for t in TASKS if t[0] not in HEADER_IDS), "every quest appears in exactly one handbook chapter"
BOOK_ENTRIES = len(BOOK)
assert len({t[0] for t in TASKS}) == len(TASKS), "no two quests share an id: the later one would silently replace the other"

def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "w", encoding="utf-8").write(text)

def reward_loot(items):
    pools = []
    for entry in items:
        item, count = entry[0], entry[1]
        # One modifier per entry: a count for stacks, or the enchantments (never both in the current task list).
        modifier = None
        if len(entry) > 2:
            modifier = {"type": "minecraft:set_enchantments", "enchantments": entry[2]}
        elif count > 1:
            modifier = {"type": "minecraft:set_count", "count": count}
        element = {"type": "minecraft:item", "name": item}
        if modifier: element["modifier"] = modifier
        pools.append({"rolls": 1, "entries": [element]})
    return {"type": "minecraft:advancement_reward", "pools": pools}

zh, en = {}, {}
for (tid, parent, frame, icon, trigger, exp, items, announce, zt, zd, et, ed) in TASKS:
    criteria, requirements = trigger
    key = "advancement.guide." + tid.replace("/", ".")
    chapter = tid.split("/")[0]
    display = {"icon": {"id": icon}, "title": {"translate": key + ".title"}, "description": {"translate": key + ".desc"},
               "frame": frame, "show_toast": tid not in HEADER_IDS, "announce_to_chat": announce, "hidden": False}
    if parent is None: display["background"] = BG + BACKGROUND[chapter]
    advancement = {"display": display, "criteria": criteria}
    if parent is not None: advancement["parent"] = "guide:" + parent
    if requirements is not None: advancement["requirements"] = requirements
    assert parent is None or parent.split("/")[0] == chapter, "%s follows a quest of another chapter, which may not be there" % tid
    mod = CHAPTER_MODS.get(chapter)
    strangers = set(re.findall(r'"([a-z0-9_]+):', json.dumps([icon, criteria]))) - {"minecraft", mod}
    assert not strangers, "%s needs %s, but its chapter only asks for %s" % (tid, strangers, mod)
    assert all(entry[0].startswith("minecraft:") for entry in items), "reward tables always load, so %s may only pay vanilla items" % tid
    if mod: advancement = {"fabric:load_conditions": [{"condition": "fabric:all_mods_loaded", "values": [mod]}], **advancement}
    if items:   # paid by dev.alan.guide.quest.Quests when the player claims it, not by the advancement
        write(os.path.join(DATA, "loot_table", "rewards", tid + ".json"), json.dumps(reward_loot(items)) + "\n")
    write(os.path.join(DATA, "advancement", tid + ".json"), json.dumps(advancement) + "\n")
    zh[key + ".title"], zh[key + ".desc"] = zt, zd
    en[key + ".title"], en[key + ".desc"] = et, ed

for i, (icon, zt, et, zb, eb) in enumerate(BOOK, 1):
    zh["handbook.guide.entry.%d.title" % i], en["handbook.guide.entry.%d.title" % i] = zt, et
    zh["handbook.guide.entry.%d.body" % i], en["handbook.guide.entry.%d.body" % i] = zb, eb
# --- the quest book screen: pages, stages and the node positions (scripts/guide_quest_map.py)
import guide_quest_map

CHAPTER_OF = {tid: i for i, entry in enumerate(guide_handbook.BOOK) for tid in entry[5]}
quests, pages = [], []
for page_id, icon, group, zt, et, stages in guide_quest_map.PAGES:
    assert group is None or group in guide_quest_map.GROUPS, group
    chapters = {tid.lstrip("~").split("/")[0] for _, _, ids in stages for tid in ids}
    assert len(chapters) == 1, "page %s mixes chapters %s" % (page_id, chapters)
    pages.append({"id": page_id, "icon": icon, "group": group or "", "stages": len(stages), "mod": CHAPTER_MODS.get(chapters.pop(), "")})
    zh["quest.guide.page." + page_id], en["quest.guide.page." + page_id] = zt, et
    for column, (sz, se, ids) in enumerate(stages):
        assert any(not tid.startswith("~") for tid in ids), "%s stage %d has a main quest" % (page_id, column + 1)
        key = "quest.guide.stage.%s.%d" % (page_id, column + 1)
        zh[key], en[key] = sz, se
        for row, tid in enumerate(ids):
            side, tid = tid.startswith("~"), tid.lstrip("~")
            _, parent, frame, quest_icon, (criteria, requirements), exp, items = TASK_BY_ID[tid][:7]
            quests.append({"id": tid, "page": page_id, "stage": column, "row": row, "side": side,
                           "parent": "" if parent is None or parent in HEADER_IDS else parent, "frame": frame, "icon": quest_icon,
                           "steps": len(requirements) if requirements is not None else len(criteria), "counted": tid in guide_quest_map.COUNTERS, "chapter": CHAPTER_OF[tid], "exp": exp,
                           "rewards": [{"item": entry[0], "count": entry[1], "label": "quest.guide.reward." + tid.replace("/", ".") if len(entry) > 2 else ""}
                                       for entry in items]})
            for entry in items:   # an enchanted reward is not described by its item name
                if len(entry) > 2:
                    zh["quest.guide.reward." + tid.replace("/", ".")], en["quest.guide.reward." + tid.replace("/", ".")] = REWARD_NAMES[entry[0]]
assert sorted(q["id"] for q in quests) == sorted(t[0] for t in TASKS if t[0] not in HEADER_IDS), "every quest sits in exactly one stage"
assert guide_quest_map.COUNTERS.keys() <= TASK_BY_ID.keys()
for tid, (zt, et) in guide_quest_map.COUNTERS.items():
    zh["quest.guide.count." + tid.replace("/", ".")], en["quest.guide.count." + tid.replace("/", ".")] = zt + " %s／%s", et + " %s/%s"
for gid, (icon, zt, et) in guide_quest_map.GROUPS.items():
    zh["quest.guide.group." + gid], en["quest.guide.group." + gid] = zt, et
for key, (zt, et) in guide_quest_map.UI.items():
    zh["quest.guide." + key], en["quest.guide." + key] = zt, et
write(os.path.join(ROOT, "assets", "guide", "quests.json"), json.dumps({
    "groups": [{"id": gid, "icon": g[0]} for gid, g in guide_quest_map.GROUPS.items()], "pages": pages, "quests": quests}, indent=1) + "\n")

zh["item.guide.handbook"], en["item.guide.handbook"] = "Alan's Modpack 手冊", "Alan's Modpack Handbook"
zh["itemGroup.guide"], en["itemGroup.guide"] = "任務書", "Guide"
zh["handbook.guide.close"], en["handbook.guide.close"] = "關閉", "Close"
zh["guide.handbook.button"], en["guide.handbook.button"] = "任務書", "Quests"
zh["guide.handbook.hint"], en["guide.handbook.hint"] = "按背包左上角的「任務書」按鈕看現在可以做什麼、領取獎勵（也可以輸入 /guidebook）。", "Open your inventory and click the Quests button in the top-left corner to see what to do next and to claim rewards (or type /guidebook)."
write(os.path.join(ROOT, "assets", "guide", "handbook.json"), json.dumps([{"icon": e[0]} for e in BOOK]) + "\n")
write(os.path.join(ROOT, "assets", "guide", "items", "handbook.json"), json.dumps({"model": {"type": "minecraft:model", "model": "guide:item/handbook"}}) + "\n")
write(os.path.join(ROOT, "assets", "guide", "models", "item", "handbook.json"),
      json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": "guide:item/handbook"}}) + "\n")  # art/guide/item/handbook.png
write(os.path.join(LANG, "zh_tw.json"), json.dumps(zh, ensure_ascii=False, indent=2) + "\n")
write(os.path.join(LANG, "en_us.json"), json.dumps(en, ensure_ascii=False, indent=2) + "\n")
print(len(TASKS), "advancements,", BOOK_ENTRIES, "handbook entries")
