"""Where every quest sits in the quest book screen (dev.alan.guide.client.QuestScreen).
One entry per page: (id, icon, group, zh name, en name, stages); a stage is (zh name, en name, quest ids) and its quests are
listed from top to bottom. "~" marks a side quest: it does not count towards finishing the stage. Pages with a group are
folded under that heading in the list on the left. The generator checks that every quest appears exactly once."""

GROUPS = {"cultivation": ("minecraft:diamond_sword", "修仙", "Cultivation")}

PAGES = [
    ("start", "minecraft:iron_pickaxe", None, "起步", "Beginnings", [
        ("入門", "First steps", ["ch1/start", "ch1/iron_pickaxe"]),
        ("下礦", "Into the mine", ["ch1/deep", "ch1/eight_ores"]),
    ]),
    ("alchemy", "alchemy_backpack:backpack", None, "煉金", "Alchemy", [
        ("開始轉換", "Conversion", ["ch2/backpack", "ch2/first_deposit"]),
        ("活用能量", "Using energy", ["ch2/scholar", "ch2/redeem"]),
    ]),
    ("mineworld", "mineworld:world_cauldron", None, "礦世界", "Mine World", [
        ("開門", "The way in", ["ch3/cauldron", "ch3/enter"]),
        ("探索", "Exploring", ["ch3/harvest", "ch3/trade", "ch3/creatures"]),
        ("深入", "Going deeper", ["ch3/second_world", "ch3/bounty", "ch3/abyss"]),
    ]),
    ("logistics", "logistics:controller", None, "物流", "Logistics", [
        ("開張", "Opening", ["ch4/controller", "ch4/terminal"]),
        ("儲存", "Storage", ["ch4/cell", "ch4/interfaces"]),
        ("自動化", "Automation", ["ch4/automation", "~ch4/farm"]),
        ("連線", "Connected", ["ch4/power_and_teleport", "ch4/channel", "ch4/remote", "~ch4/chunk_loader", "~ch4/biggest_cell"]),
    ]),
    ("shapeshift", "minecraft:zombie_spawn_egg", None, "變身", "Shapeshift", [
        ("初次變身", "First change", ["ch5/first_form", "ch5/first_transform"]),
        ("技能", "Skills", ["ch5/first_skill", "ch5/ten_forms"]),
        ("收集", "Collecting", ["ch5/thirty_forms"]),
        ("圓滿", "Complete", ["ch5/all_forms"]),
    ]),
    ("combat", "combat:feather_charm", None, "戰鬥", "Combat", [
        ("裝備", "Gear", ["ch6/trinket", "~ch6/trinket_bag"]),
        ("強化", "Upgrades", ["ch6/armor_upgrade", "ch6/bow_upgrade"]),
        ("原版 Boss", "The two bosses", ["ch6/vanilla_bosses"]),
        ("形態之王", "The Form King", ["ch6/form_king", "ch6/form_seed", "ch6/master_charm"]),
    ]),
    ("atlas", "minecraft:filled_map", None, "山河圖", "Atlas", [
        ("看地圖", "Reading it", ["ch8/open_map"]),
        ("做記號", "Marking", ["ch8/first_marker", "~ch8/death_point"]),
        ("找地方", "Finding places", ["ch8/five_places", "ch8/monster_city", "~ch8/far_sight"]),
    ]),
    ("mechanism", "mechanism:ruler", None, "機關術", "Mechanisms", [
        ("動起來", "Moving", ["ch9/first_door"]),
        ("機關屋", "The house", ["ch9/ride_lift", "ch9/secret"]),
        ("連動", "Connected", ["ch9/five_at_once"]),
        ("傀儡", "Puppets", ["ch9/first_puppet", "ch9/puppet_diamond", "ch9/first_plan", "ch9/four_jobs", "ch9/ten_at_once"]),
    ]),
    ("realm", "minecraft:diamond_sword", "cultivation", "境界與劍修", "Realms", [
        ("練氣", "Qi", ["ch7/first_path", "~ch7/sword_qi", "~ch7/spirit_sense", "~ch7/ten_enemies", "~ch7/native_sword", "~ch7/sword_steering", "~ch7/sword_devour", "~ch7/sword_core"]),
        ("築基", "Foundation", ["ch7/foundation", "~ch7/sword_flight", "~ch7/five_in_a_row"]),
        ("金丹", "Golden Core", ["ch7/golden_core", "~ch7/sword_guard"]),
        ("元嬰以上", "Beyond", ["ch7/nascent_soul", "ch7/deity", "~ch7/sword_spirit", "~ch7/sword_unity", "~ch7/sword_cleave", "~ch7/sword_domain", "~ch7/boundless_intent"]),
    ]),
    ("spell", "minecraft:amethyst_shard", "cultivation", "法修", "Spells", [
        ("吐納", "Breathing", ["ch7/meditation"]),
        ("初學", "Learning", ["ch7/first_spell"]),
        ("五行", "Elements", ["ch7/five_elements", "ch7/first_combo"]),
        ("法相", "Giant", ["ch7/giant"]),
    ]),
    ("pill", "minecraft:cauldron", "cultivation", "丹修", "Pills", [
        ("備料", "Preparing", ["ch7/five_element_ding", "ch7/first_cauldron"]),
        ("煉丹", "Brewing", ["ch7/first_pill", "ch7/alchemist"]),
        ("本命", "Bound", ["ch7/native_cauldron"]),
        ("宗師", "Master", ["ch7/ninth_grade"]),
    ]),
    ("soul", "cultivation:soul_banner", "cultivation", "煉魂", "Souls", [
        ("收魂", "Gathering", ["ch7/first_soul", "ch7/refining"]),
        ("御魂", "Commanding", ["ch7/soul_host", "ch7/main_soul", "ch7/possession"]),
        ("戰魂", "War soul", ["ch7/war_soul"]),
        ("鬼王", "Ghost king", ["ch7/night_parade"]),
    ]),
    ("body", "minecraft:golden_chestplate", "cultivation", "體修", "Body", [
        ("打底", "Basics", ["ch7/iron_fist", "ch7/horse_stance"]),
        ("淬體", "Tempering", ["ch7/thunder_tempering"]),
        ("大成", "Mastery", ["ch7/full_tempering", "ch7/golden_body"]),
    ]),
    ("demon", "cultivation:blood_altar", "cultivation", "魔修", "Demonic", [
        ("入魔", "The fall", ["ch7/demon", "ch7/blood_sacrifice"]),
        ("魔種", "Demon seed", ["ch7/demon_hand"]),
        ("魔嬰", "Infant", ["ch7/demon_infant", "ch7/avatar"]),
        ("天魔", "Heavenly", ["ch7/heavenly_demon", "ch7/descent"]),
    ]),
    ("array", "cultivation:array_plate", "cultivation", "陣法與儲物", "Arrays", [
        ("靈石", "Spirit stones", ["ch7/spirit_stone", "~ch7/storage_bag"]),
        ("布陣", "Setting up", ["ch7/first_array"]),
        ("永久陣", "Everlasting", ["ch7/permanent_array", "ch7/compound_array"]),
        ("仙陣", "Immortal", ["ch7/five_star_array"]),
    ]),
    ("treasure", "cultivation:refining_forge", "cultivation", "法寶與洞天", "Treasures", [
        ("煉器", "Refining", ["ch7/refining_forge"]),
        ("法寶", "Treasures", ["ch7/first_treasure", "ch7/grotto", "~ch7/core_inlaid"]),
        ("齊聚", "All nine", ["ch7/nine_treasures"]),
    ]),
    ("talisman", "cultivation:flame_talisman", "cultivation", "符籙", "Talismans", [
        ("畫符", "Drawing", ["ch7/first_talisman"]),
        ("用符", "Using them", ["ch7/talisman_stack", "ch7/talisman_trap"]),
        ("組合", "Combining", ["ch7/talisman_combo", "ch7/all_combos"]),
        ("仙品", "Immortal", ["ch7/immortal_talisman"]),
    ]),
    ("beast", "cultivation:flame_fox_spawn_egg", "cultivation", "妖獸與秘境", "Beasts", [
        ("獵妖", "Hunting", ["ch7/first_beast", "ch7/core_used"]),
        ("秘境", "Secret realm", ["ch7/secret_realm", "ch7/secret_trial"]),
        ("強敵", "Great foes", ["ch7/great_beast", "ch7/beast_king"]),
    ]),
    ("garden", "cultivation:tea_tree_seed", "cultivation", "靈植園", "Spirit Garden", [
        ("種植", "Planting", ["ch7/first_plant"]),
        ("成長", "Growing", ["ch7/ancient_plant", "ch7/five_plants"]),
        ("品茶", "Tea", ["ch7/five_teas"]),
        ("雜交", "Crossing", ["ch7/first_hybrid", "ch7/jianmu", "ch7/full_almanac"]),
    ]),
    ("pet", "cultivation:spirit_pet_ring", "cultivation", "靈獸", "Spirit Pets", [
        ("收服", "Taming", ["ch7/first_pet", "ch7/ride_pet"]),
        ("進化", "Evolving", ["ch7/pet_evolved"]),
        ("大成", "Mastery", ["ch7/pet_king", "ch7/five_pets"]),
    ]),
]

# Quests that show a running total: quest id -> what is counted (zh, en). The numbers come from the mods themselves, through the
# "guide" entrypoint (dev.alan.guide.api.QuestCounterPlugin); without them the quest just shows no total.
COUNTERS = {
    "ch2/scholar": ("背包學會", "Learned"),
    "ch5/ten_forms": ("形態", "Forms"),
    "ch5/thirty_forms": ("形態", "Forms"),
    "ch5/all_forms": ("形態", "Forms"),
    "ch7/sword_qi": ("劍意", "Sword intent"),
    "ch7/sword_flight": ("劍意", "Sword intent"),
    "ch7/sword_domain": ("劍意", "Sword intent"),
    "ch7/five_elements": ("法術", "Spells"),
    "ch7/all_combos": ("試過", "Tried"),
    "ch7/five_pets": ("收服過", "Tamed"),
    "ch7/full_almanac": ("圖鑑", "Almanac"),
    "ch7/full_tempering": ("最高的淬體", "Best tempering"),
    "ch8/five_places": ("發現過", "Found"),
}

# Text of the screen itself: key -> (zh, en).
UI = {
    "title": ("任務書", "Quest Book"),
    "overview": ("總覽", "Overview"),
    "claim": ("領取獎勵", "Claim"),
    "claim_all": ("全部領取", "Claim all"),
    "manual": ("說明書", "Handbook"),
    "read_more": ("看說明", "Read more"),
    "close": ("關閉", "Close"),
    "stage_now": ("目前：%s", "Now: %s"),
    "page_done": ("全部完成", "All done"),
    "next": ("下一步：%s", "Next: %s"),
    "state.locked": ("還沒輪到", "Not yet"),
    "state.open": ("可以做", "Ready to do"),
    "state.claimable": ("可領獎", "Reward waiting"),
    "state.done": ("完成", "Done"),
    "side": ("支線", "Side quest"),
    "parent": ("前置：%s", "After: %s"),
    "parent_elsewhere": ("前置：%s（%s）", "After: %s (%s)"),
    "progress": ("進度 %s／%s", "Progress %s/%s"),
    "xp": ("經驗 %s", "%s XP"),
    "pick": ("點一個節點看內容。拖曳或滾輪可以移動。", "Click a quest to read it. Drag or use the wheel to move around."),
    "other_paths": ("其他修仙路線在左邊「修仙」底下，開始後會出現在這裡。", "Other cultivation paths are under Cultivation on the left and show up here once started."),
    "stage_toast": ("進入新階段：%s", "New stage: %s"),
    "page_toast": ("全部階段完成", "Every stage finished"),
}
