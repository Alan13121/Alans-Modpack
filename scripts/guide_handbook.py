"""The handbook text (dev.alan.guide.client.HandbookScreen), imported by gen_guide_data.py.

One entry per chapter: (icon, zh title, en title, zh body, en body, quest ids). The generator appends a "Quests" section
built from the quest list itself (title, description, reward), so quest text and rewards never drift from the book.
Body markup, one paragraph per line: "# " starts a heading, "- " a bullet, anything else is plain text. The screen wraps
and scrolls, so length is free. Numbers here mirror the mods' code and docs/mods/*.md: change both together."""

# Display names for quest reward items: (zh, en).
REWARD_NAMES = {
    "minecraft:amethyst_shard": ("紫水晶碎片", "amethyst shards"),
    "minecraft:paper": ("紙", "paper"),
    "minecraft:gunpowder": ("火藥", "gunpowder"),
    "minecraft:bread": ("麵包", "bread"),
    "minecraft:torch": ("火把", "torches"),
    "minecraft:leather": ("皮革", "leather"),
    "minecraft:chest": ("箱子", "chest"),
    "minecraft:gold_ingot": ("金錠", "gold ingots"),
    "minecraft:diamond": ("鑽石", "diamonds"),
    "minecraft:iron_ingot": ("鐵錠", "iron ingots"),
    "minecraft:lapis_lazuli": ("青金石", "lapis lazuli"),
    "minecraft:iron_pickaxe": ("效率 II 鐵鎬", "Efficiency II iron pickaxe"),
    "minecraft:redstone": ("紅石", "redstone"),
    "minecraft:golden_apple": ("金蘋果", "golden apple"),
    "minecraft:emerald": ("綠寶石", "emeralds"),
    "minecraft:glow_berries": ("發光漿果", "glow berries"),
    "minecraft:golden_carrot": ("金胡蘿蔔", "golden carrots"),
    "minecraft:arrow": ("箭", "arrows"),
    "minecraft:obsidian": ("黑曜石", "obsidian"),
    "minecraft:diamond_block": ("鑽石方塊", "diamond blocks"),
    "minecraft:coal": ("煤炭", "coal"),
    "minecraft:bone": ("骨頭", "bones"),
    "minecraft:cooked_beef": ("牛排", "steak"),
    "minecraft:gold_block": ("金方塊", "gold blocks"),
    "minecraft:bone_meal": ("骨粉", "bone meal"),
    "minecraft:copper_ingot": ("銅錠", "copper ingots"),
}

BOOK = [
    ("minecraft:knowledge_book", "開始之前", "Start here",
     """# 歡迎來到 Alan's Modpack
這本手冊是整合包的使用說明書：每一章講一個主題，從怎麼做、怎麼用到相關數值都寫在裡面，章末列出相關任務和獎勵。
# 怎麼看這本手冊
- 點左邊的章節切換；左右方向鍵切換上一章／下一章。
- 滑鼠在右邊時，滾輪捲動內容；上下鍵、Page Up／Page Down、Home／End 也可以。
- 滑鼠在左邊目錄上時，滾輪捲動目錄。
# 按鍵總表
- 背包左上角的「任務書」按鈕：任務書。L：原版進度畫面，也看得到同樣的任務。
- V：變身選單。R（在世界裡）：使用形態技能。
- K：飾品欄。
- `（Tab 上面）：大地圖；按住：地圖的快速選單。
- H：修仙介面。J：開始渡劫。Z／X／C／N／M：修仙招式，依路線不同。劍修是御劍、萬劍訣、劍域、御物（按住）；法修是法術輪盤（按住）、施法、元嬰出竅、法天象地、御劍；丹修是爐技輪盤（按住）、施放爐技、淬丹、丹霧、本命丹爐；煉魂是查看魂幡、揮幡、附魂、戰魂、百鬼夜行；體修是鐵山靠、金身、撼地、破空拳、收力；魔修是魔功輪盤（按住）、施展魔功、血遁、奪元魔手、天魔降世。B：打坐（法修、煉魂、魔修）或扎馬步（體修）。Y：切換本體和分身（魔修）。I：打開儲物袋。U：進出洞天（築基以後）。
- R／U（在背包、箱子等畫面裡指著物品）：看合成配方／用途。A：加入書籤。F9：作弊模式（有權限才能用）。
- F8：作弊者模式選單，直接進入想玩的玩法（有權限才能用，見「指令與問答」）。
- 所有按鍵都可以在「選項 → 控制」裡改。注音鍵盤配置下 R 會顯示成「ㄐ」，這是原版的行為。
# 任務書
- 打開背包，點左上角的「任務書」按鈕；也可以在聊天輸入 /guidebook。共有 136 個任務。
- 總覽：每個模組一列，寫著目前在哪一階段和下一步，點一下就跳到那一頁。修仙只列出已經開始的路線。
- 左邊選模組（點「修仙」展開各條路線），右邊是任務節點，由左到右是一個個階段。拖曳或滾輪可以移動。
- 節點：灰色是還沒輪到，藍框是現在可以做，金框閃爍加「!」是可以領獎，綠色打勾是領過了。標「支線」的任務不影響階段。
- 點節點看內容。「看說明」會打開這本說明書的對應章節；還沒輪到的任務會寫出前置任務，點了就跳過去。
- 要累積的任務（形態、劍意、背包學會的物品、五行法術、淬體）會在節點內容右側顯示目前數字，總覽的下一步也看得到。
- 獎勵要自己領：點「領取獎勵」，或用左下角的「全部領取」一次領完。不會過期；背包滿了會掉在腳邊。
- 任務只是引導，不會鎖住任何內容。還沒輪到的任務先做完也算數。
# 建議順序
- 起步：挖礦，湊齊八種礦。
- 煉金：做煉金背包，把多餘的東西換成能量。
- 礦世界：用八種礦開一個礦物世界，取得大量礦物。
- 物流：蓋一座倉庫，整理所有東西，再加自動化與傳送。
- 變身：一路上擊殺生物，收集形態。
- 終局：飾品、鐵砧強化，最後挑戰形態之王。
- 修仙：有一把劍或一雙拳頭就能開始，隨時可以穿插著練。
# 古鎮材質
- 模組包附一個 64×64 的資源包「古鎮材質」，預設開啟：幾乎所有原版方塊都換成厚重的古神殿風格（大石磚、厚木樑、木格窗、琉璃瓦），花草、珊瑚、作物、床、箱子、燈籠、銅、鐵軌和紅石機器，連水、岩漿和火都有新樣子；原版的工具、武器、盔甲、礦物晶體、粉末染料、瓶桶和書也換了圖示，修仙的方塊、物品、妖獸、陣法、法術與劍光，還有物流機器、機關術、礦世界的怪物與返回方塊、形態祭壇與形態材料、十三種飾品、飾品袋、煉金背包和任務書也有新樣子。
- 十三種丹爐各有紋章：赤銅爐是銅錢、玄鐵爐是雙錘、金紋爐是金花、黑曜爐是四片碎晶、金剛爐是寶石、焚天爐是火焰、玄冰爐是雪花、震魂爐是鐘、養靈爐是骷髏、虛空爐是漩渦、乾坤爐是太極、九龍爐是盤龍、造化爐是樹苗。
- 蓋屋頂用的瓦片：海磷石磚（青）、暗海磷石（綠）、深板岩瓦（黑）、青色陶瓦（藍灰，沒有樓梯和半磚）。朱漆金箍柱是剝皮紅樹林原木。
- 物流機器是青銅包邊的石殼。儲存單元看寶石：幾顆就是第幾級。導管的箭頭：青色朝內是輸入，橘色朝外是輸出。
- 機關術的拉桿往下扳、按鈕和踏板發出青光，就是啟動了。
- 紅石會自己顯示狀態：紅石粉寫出訊號強度（1～15，沒訊號不顯示），中繼器兩側的小格是延遲第幾檔，漏斗從上面看得到流向，發射器（銅箭頭）和投擲器（白色雙折線）每一面都標方向。偵測器的箭頭指向輸出端，觸發時變紅；活塞是棕色，黏性活塞是綠色加黏液邊；音階盒寫出音高編號、音名和樂器；幽匿感測器觸發時顯示訊號強度。
- 釉陶、羊毛、混凝土、床和彩色玻璃都看得出是哪一色；彩色玻璃是木框的窗，看得到外面。
- 試煉寶庫的正面是一張臉，張開嘴就是可以用鑰匙開；不祥的寶庫臉是灰的、眼睛發紅。
- 重生錨的正面是一輪月亮，越圓代表充能越多。
- 界伏盒是有回紋和銅扣的石匣，界伏蚌的殼也一樣。海靈核心刻著鸚鵡螺，附近有敵人時眼睛會變成琥珀色。
- 工具和武器看顏色分材質：石是灰、銅帶綠鏽、鐵是銀白配紅繩、金配紅柄、鑽石是青玉配白柄、獄髓是黑鐵紅刃。
- 靈石是透光的晶體，品階越高晶體越多，仙品旁邊有光點；丹藥是三顆丹丸放在白色方紙上，看顏色分種類，左上角的數字是品級（拿在手上時不顯示）。
- 盔甲每種材質是一套時裝，物品圖和穿在身上的樣子一致：皮革是斗笠布衣（可染色）、鎖鏈是夜行衣、銅是青銅武士、鐵是銀甲將軍、金是帝王袍與垂珠冠冕、鑽石是白青仙衣與花冠、獄髓是帶角魔將。盔甲紋飾照常顯示。
- 鞘翅是白色羽毛的天使翅膀，穿在背上和展開滑翔都一樣，壞掉時圖示會變灰、缺羽毛；風彈是有風眼的颱風；蜂巢是半圓形的野蜂巢，蜜會流下來；獄髓碎片是一片黑色火山玻璃；原礦裡混著石頭；線是繞在木棒上的一綑線。
- 食物照現實的樣子畫：熟食（肉、魚、麵包、烤馬鈴薯、南瓜派和四種湯）會冒熱氣，生食是鮮紅帶油花的生肉和整條的魚。
- 文具和器物是古代的樣子：書是竹簡（附魔書綁紫繩），紙是竹片，地圖是羊皮卷，畫是水墨掛軸，命名牌是長命鎖，打火石是火摺子，蛋糕拿在手上是圓的。
- 羅盤是司南，勺柄指向目的地；時鐘是太極盤，金色尖角指向時辰：午是正午，酉是日落，子是午夜，卯是日出。
- 每種木頭的船都是舢舨（竹子是竹筏），運輸船和運輸礦車載的是包銅角的深色木箱，跟箱子方塊一樣；放到世界裡的船、竹筏和礦車也換了新樣子。告示牌的圖示有飛簷，懸掛告示牌用鐵鍊吊著；立起來後是同一種木頭的厚木板，編輯文字的畫面也一樣。
- 束口袋是綁金繩的錦緞袋，坐墊是方形的繡花蒲團，鞍具是流蘇鞍毯，十六種顏色都分得出來；坐墊放在地上、鞍具穿在快樂幽靈身上也是同樣的樣子。
- 飾紋陶罐是紅陶罐，四面畫著你放進去的陶片圖案。終界水晶是銀框裡的紫色晶體；三叉戟是青銅叉頭、柄上纏紅繩，拿在手上和丟出去都一樣。
- 陶器碎片保留原本的圖案，鍛造模板是發青光的石刻牌，旗幟圖案是布卷，每種探險地圖畫著自己要去的地標。不死圖騰是戴金冠的玉雕像，望遠鏡是黃銅千里鏡，試煉鑰匙是鬼面銅鑰匙（不祥的是紅眼睛）。
- 盾牌是朱漆木盾，旗幟是朱漆旗桿的布旗，染上的圖案和旗幟圖案物品一致。動物背上的鞍、羊駝的毯子、狼和鸚鵡螺的盔甲，還有幼年生物穿的盔甲，也都換了新樣子。
- 掛在牆上的 51 幅畫都換成古絹水墨與工筆畫，大小和原本一樣，題材大多也保留，例如喝茶的骷髏書生、火焰骷髏和抱小豬的女子。
- 展示框、馬鎧、釣竿的浮標和生怪蛋維持原本的樣子。
- 想看原本的樣子：選項 → 資源包，把「古鎮材質」移到左邊。
# 怎麼打開說明書
- 在任務書右下角點「說明書」，或在任務上點「看說明」；關掉會回到任務書。
- 舊版發的手冊物品右鍵會打開任務書，但新的世界不會再發書。""",
     """# Welcome to Alan's Modpack
This handbook is the manual for the modpack: each chapter covers one topic, from how to make and use things to the numbers behind them. The quests that go with a chapter are listed at its end.
# Reading this book
- Click a chapter on the left; the left and right arrow keys go to the previous or next chapter.
- With the mouse on the right, the wheel scrolls the text; so do Up/Down, Page Up/Page Down and Home/End.
- With the mouse over the chapter list, the wheel scrolls the list.
# Keys
- The Quests button in the top-left corner of your inventory: the quest book. L: the vanilla advancements screen, which lists the same quests.
- V: shapeshift menu. R (in the world): use your form's skill.
- K: trinket slots.
- ` (above Tab): the large map; hold it for the map's quick menu.
- H: cultivation screen. J: start a tribulation. Z / X / C / N / M: cultivation arts, depending on the path. Sword: sword flight, myriad swords, sword domain, steer the native sword (hold). Spell: spell wheel (hold), cast, soul walk, giant form, sword flight. Alchemy: cauldron wheel (hold), cauldron skill, fuse pills, pill mist, bound cauldron. Soul: banner, wave, possession, war soul, night parade. Body: iron mountain charge, golden body, earthshaker, void-breaking fist, hold back. Demonic: demon wheel (hold), borrowed move, blood escape, demon hand, demon descent. B: meditate (Spell, Soul, Demonic) or horse stance (Body). Y: swap between demon and avatar. I: open your storage bag. U: enter and leave your grotto-heaven (from foundation).
- R / U (in an inventory or chest screen, pointing at an item): recipes / uses. A: bookmark. F9: cheat mode (if allowed).
- F8: cheat menu that puts you straight into any gameplay (if allowed, see Commands & FAQ).
- Every key can be changed under Options → Controls.
# The quest book
- Open your inventory and click the Quests button in the top-left corner, or type /guidebook in chat. There are 136 quests.
- Overview: one row per module with the stage you are in and what to do next; click a row to go to its page. Of Cultivation only the paths you have started are listed.
- Pick a module on the left (click Cultivation to unfold its paths). On the right are its quests as nodes, stage by stage from left to right. Drag or use the wheel to move around.
- Nodes: grey is not your turn yet, a blue border is ready to do, a flashing gold border with "!" has a reward waiting, green with a tick is claimed. Side quests do not hold a stage back.
- Click a node to read it. Read more opens the matching chapter of this handbook; a quest that is not your turn yet names the one before it, and clicking that takes you there.
- Quests that add up (forms, sword intent, items your backpack learned, the five spells, tempering) show your total on the right, and in the overview when they are next.
- Rewards are yours to collect: click Claim, or Claim all in the bottom-left corner. They never expire; what does not fit in your inventory drops at your feet.
- Quests only guide you and never lock anything. Doing one before its turn still counts.
# Suggested order
- Getting started: mine the eight ores.
- Alchemy: make the alchemy backpack and turn spare items into energy.
- Mine World: use the eight ores to open an ore world full of ores.
- Logistics: build a warehouse for everything, then add automation and teleporters.
- Shapeshift: collect forms by killing mobs along the way.
- Endgame: trinkets, anvil upgrades and finally the Form King.
- Cultivation: all it takes is a sword, so train whenever you like.
# Old Town Textures
- The modpack comes with a 64x64 resource pack, Old Town Textures, on by default: nearly every vanilla block looks like part of an ancient temple (large stone blocks, thick beams, lattice windows, glazed tiles); flowers, corals, crops, beds, chests, lanterns, copper, rails and redstone machines, even water, lava and fire, the icons of vanilla tools, weapons, armor, minerals, powders and dyes, bottles, buckets and books, the blocks, items, spirit beasts, arrays, spells and sword light of Cultivation, the machines of Logistics, the Mechanism mod, the creatures and return block of the Mine World, the form altar and form materials, the thirteen trinkets, the trinket bag, the alchemy backpack and the handbook have a new look too.
- Each of the thirteen cauldrons has its own emblem: a coin (copper), two hammers (iron), a golden flower (Gilded), four shards (obsidian), a gem (diamond), a flame (Heaven Burning), a snowflake (Dark Ice), a bell (Soul Shaking), a skull (Spirit Raising), a whirl (Void), yin and yang (Cosmos), a coiled dragon (Nine Dragons) and a sprout (Creation).
- Roof tiles: prismarine bricks (teal), dark prismarine (green), deepslate tiles (black) and cyan terracotta (blue gray, no stairs or slabs). The red pillar with gold bands is the stripped mangrove log.
- Logistics machines are stone casings with bronze edges. The gems on a storage cell show its tier: one to four. Arrows on conduits: cyan pointing in is input, amber pointing out is output.
- A hidden lever that is down, or a button or plate that shines cyan, is switched on.
- Redstone shows what it is doing: dust shows its signal strength (1 to 15, nothing without a signal), the small squares on a repeater show its delay setting, a hopper seen from above shows where items go, and dispensers (bronze arrow) and droppers (two pale chevrons) show their direction on every side. The arrow on an observer points to its output and turns red when it fires; pistons are marked brown, sticky pistons green with a slimy edge; note blocks show the number, the note and the instrument (the instrument in Chinese); a sculk sensor shows its signal strength when triggered.
- Glazed terracotta, wool, concrete, beds and stained glass clearly show their color; stained glass is a window in a wooden frame that you can see through.
- The front of a vault is a face: an open mouth means it takes your key. An ominous vault has a gray face with red eyes.
- The front of a respawn anchor is a moon: the fuller it is, the more charges it holds.
- Shulker boxes are stone caskets with a fret band and bronze studs, and so are the shells of shulkers. A conduit is carved with a nautilus; its eye turns amber when an enemy is near.
- Tools and weapons show their material by color: stone is gray, copper has green patina, iron is silver with a red cord, gold has a red handle, diamond is cyan jade with a white handle, netherite is black iron with a red edge.
- Spirit stones are clear crystals, more of them with every grade, with sparks around the immortal ones; pills are three balls on a square of white paper, the color tells the kind and the number at the upper left the grade (not shown while held).
- Each armor material is one complete costume, and the icons match what you see when it is worn: leather is a wanderer's robe with a bamboo hat (can be dyed), chainmail a night outfit, copper a bronze warrior, iron a general in silver, gold an emperor's robe with a beaded crown, diamond a white and cyan immortal's robe with a flower crown, netherite a horned demon lord. Armor trims still show.
- Elytra are white feathered angel wings, in the slot, on your back and in flight; once broken, the icon turns grey and loses feathers. Wind charges are a typhoon with an eye, honeycomb is a half-round wild comb dripping with honey, netherite scrap a flake of black volcanic glass, raw ores have stone in them, and string is wound on a stick.
- Food looks like the real thing: cooked food (meat, fish, bread, baked potatoes, pumpkin pie and the four soups) steams, raw meat is red and marbled, and fish are whole fish.
- Writing and everyday things look ancient: books are bamboo slips (enchanted ones tied with purple cord), paper is strips of bamboo, maps are parchment scrolls, paintings are ink scrolls, name tags are silver lock charms, flint and steel is a fire tube, and the cake is round in the hand.
- The compass is a spoon on a board: its handle points the way. The clock is a yin-yang dial whose gold tip points to the hour: top is noon, right is sunset, bottom is midnight, left is sunrise.
- Boats of every wood are sampans (bamboo is a lashed raft) and chest boats and chest minecarts carry a dark chest with bronze corners, like the chest block; boats, rafts and minecarts look new in the world too. Sign icons have curved eaves, and hanging signs hang from iron chains; a placed sign is a heavy board of the same wood, and so is the screen where you edit its text.
- Bundles are brocade pouches tied with gold cord, cushions are square embroidered mats and harnesses are blankets with tassels; all sixteen colors are easy to tell apart. They look the same placed in the world or worn by a happy ghast.
- Decorated pots are red clay jars painted with the motifs of the sherds you used. An end crystal is a violet gem in a silver frame, and a trident has a bronze head and a red cord on its shaft, both in the hand and when thrown.
- Pottery sherds keep their motifs, smithing templates are carved stone tablets with a cyan glow, banner patterns are rolls of cloth, and every explorer map shows the landmark it leads to. The totem of undying is a jade figure with a gold crown, the spyglass is brass, and trial keys are bronze keys with a demon face (red eyes on the ominous one).
- Shields are red lacquered wood, and banners are cloth on a red lacquered pole, with the same motifs as the banner pattern items. Saddles, llama carpets, wolf and nautilus armor, and the armor worn by baby mobs have a new look too.
- All 51 paintings are now ink and fine-brush pictures on old silk. Each keeps its size, and most keep their subject, such as a skeleton scholar drinking tea, a burning skull, and a lady hugging a piglet.
- Item frames, horse armor, the fishing float and spawn eggs keep their vanilla look.
- To go back to the original look: Options > Resource Packs, then move Old Town Textures to the left.
# Opening the handbook
- Click Handbook in the bottom-right corner of the quest book, or Read more on a quest; closing it returns to the quest book.
- Handbook items from older versions open the quest book on right-click, but new worlds no longer hand out a book.""",
     []),

    ("minecraft:iron_pickaxe", "起步", "Getting started",
     """# 第一步：挖礦
整合包的每一條路線都從礦物開始。第一章的目標是湊齊八種礦，各一個就夠。
# 八種礦
- 煤炭、銅、鐵、金、紅石、青金石、鑽石、綠寶石。
- 銅、鐵、金拿粗礦或錠都算。
- 鑽石在深層（Y 小於 0 的深板岩層）比較多；綠寶石只長在山地生態域，也可以和村民交易取得。
- 按 F3 可以看自己的座標，Y 是高度。
# 為什麼要留著
- 這八種礦剛好是礦世界的材料（第三章），丟進一個裝水的鍋釜就能開出一個礦物世界。
- 進了礦世界以後礦物多到用不完，所以前期先留一份，別拿去做別的。
- 八礦任務送的皮革 5 和箱子 1，剛好是煉金背包的材料（再加金錠 1、鑽石 2）。
# 前期小提醒
- 鐵鎬才挖得動金、紅石、鑽石、綠寶石；鑽石鎬才挖得動黑曜石。
- 下礦前帶火把和食物；煉金背包做好後，多餘的圓石、泥土都能換成能量。""",
     """# Step one: mine
Every path in the modpack starts with ores. Chapter 1 asks for one of each of the eight ores.
# The eight ores
- Coal, copper, iron, gold, redstone, lapis lazuli, diamond and emerald.
- Copper, iron and gold count as raw ore or ingots.
- Diamonds are most common deep down (the deepslate layer, below Y 0); emeralds only grow in mountain biomes, and villagers trade them.
- Press F3 to see your coordinates; Y is height.
# Why keep them
- These eight ores are the Mine World ingredients (chapter 3): drop them into a water cauldron and it opens an ore world.
- Inside a mine world ores are endless, so keep one set early and do not spend it.
- The eight-ore quest pays 5 leather and a chest: exactly the alchemy backpack ingredients (plus 1 gold ingot and 2 diamonds).
# Early tips
- An iron pickaxe mines gold, redstone, diamond and emerald; obsidian needs a diamond pickaxe.
- Bring torches and food underground. Once you have the alchemy backpack, spare cobblestone and dirt become energy.""",
     ["ch1/start", "ch1/iron_pickaxe", "ch1/deep", "ch1/eight_ores"]),

    ("alchemy_backpack:backpack", "煉金背包", "Alchemy",
     """# 煉金背包是什麼
把任何物品轉成能量（EMC）存起來，再用能量兌換出背包「學會」過的物品。能量也是物流網路（頻道、傳送）用的能量。
# 合成
- 皮革 5、金錠 1、鑽石 2、箱子 1。
- 上排：皮革、金錠、皮革。中排：鑽石、箱子、鑽石。下排：皮革 ×3。
# 存入（轉化）
- 手持背包按右鍵開啟。
- 把物品放進左上角的轉化格：物品被消耗，能量 = 單價 × 數量，立刻存進背包。
- Shift＋點物品欄裡的物品，可以把整組送進轉化格。
- 第一次轉化某種物品，背包就永久學會它。
- 帶附魔、改過名字或有其他特殊資料的物品不能轉化；煉金背包本身也不能放進去。
# 兌換
- 右邊清單列出所有學會的物品，可以搜尋、翻頁。
- 按 1 兌換一個，按 + 最多兌換一組；能量不夠或物品欄滿了會提示。
# 能量值
- 做得出來的東西，能量是用配方推算的：取最便宜的配方，材料的能量加總後除以產出數量，所以成品不會比材料便宜或貴得離譜。
- 做不出來的原料（礦石、怪物掉落、植物…）各有自己的值，沒特別設定的是 50。
- 例：泥土、圓石 1；木板 8；原木、煤炭 32；鐵錠 256；鐵磚 2304；金錠 2048；鑽石 8192；綠寶石 16384；獄髓錠 65536。
- 空氣、基岩、屏障、指令方塊、生怪磚等是 0，不能轉化。修仙的法寶、丹爐和丹藥也是，要自己煉。
- 在查詢清單裡指著物品，提示框會顯示它的能量值。
# 其他
- 每個背包各自記能量與學習清單，交給別人也會保留。
- 背包有一格頻道卡槽：放入頻道卡，背包的能量就能供給那個物流頻道（第十章）；只有你在線上、背包在你身上時才算。
- 能量不會流失；單一背包最多存 10 億，超過時拒絕存入。""",
     """# What it is
It turns any item into energy (EMC) and stores it, then turns energy back into any item the backpack has "learned". Energy is also what the logistics network uses for channels and teleporting.
# Recipe
- 5 leather, 1 gold ingot, 2 diamonds, 1 chest.
- Top: leather, gold ingot, leather. Middle: diamond, chest, diamond. Bottom: 3 leather.
# Depositing
- Hold the backpack and right-click to open it.
- Put items in the conversion slot at the top left: they are consumed and value × count is added right away.
- Shift-click an item in your inventory to send the whole stack in.
- The first time you convert an item, the backpack learns it for good.
- Enchanted, renamed or otherwise special items cannot be converted, and neither can the backpack itself.
# Redeeming
- The list on the right shows every learned item, with search and pages.
- Press 1 for one item, + for up to a stack. You get a message if energy or inventory space runs out.
# Energy values
- Anything you can craft is worth what its cheapest recipe costs: the ingredients' energy added up and divided by the number made.
- Raw materials that cannot be crafted (ores, mob drops, plants...) have values of their own, and anything unlisted is worth 50.
- Examples: dirt, cobblestone 1; planks 8; logs, coal 32; iron ingot 256; iron block 2304; gold ingot 2048; diamond 8192; emerald 16384; netherite ingot 65536.
- Air, bedrock, barriers, command blocks, spawners and the like are 0 and cannot be converted. Neither can the treasures, cauldrons and pills of the cultivation path: those you make yourself.
- Point at an item in the lookup list and its tooltip shows its energy value.
# Also
- Each backpack keeps its own energy and learned list, even when handed to someone else.
- The backpack has a channel card slot: with a card in it, its energy powers that logistics channel (chapter 10), but only while you are online and carry the backpack.
- Energy never drains; one backpack holds up to a billion, and deposits past that are refused.""",
     ["ch2/backpack", "ch2/first_deposit", "ch2/scholar", "ch2/redeem"]),

    ("mineworld:world_cauldron", "礦世界：進出", "Mine World",
     """# 礦世界是什麼
屬於你的礦物世界：幾乎全是石頭和礦物，八種礦的密度都是原版的 8 倍，不分高度。世界高度 -64～320，頂部和底部是基岩，水平方向無限。
# 做出世界鍋釜
- 放一個鍋釜並裝滿水。
- 把煤炭、銅、鐵、金（粗礦或錠）、紅石、青金石、鑽石、綠寶石各一個丟進去（直接丟在鍋釜上）。
- 物品被消耗，八種到齊時鍋釜變成世界鍋釜，水面會有發光粒子。重複的種類不會被吃掉。
- 在查詢清單裡看世界鍋釜的配方，會顯示這個流程。
# 進入與離開
- 站在世界鍋釜裡（或邊緣上）蹲下 4 秒，期間畫面會暈眩，然後傳送進去。
- 你會出現在出生小房間，裡面有發光方塊和回程方塊。
- 站在回程方塊上蹲下 4 秒就回到鍋釜上方。回程方塊打不掉。
- 鍋釜上方被擋住時，會傳送到最近的空位。
# 多個世界
- 每個世界鍋釜是一個獨立的世界，各有自己的種子，數量不限。
- 敲掉世界鍋釜會掉出帶有世界資料的物品，放回去就接回同一個世界，可以搬家。
- 用命名牌（或在鐵砧改名）可以替世界鍋釜取名，提示框會顯示名稱。
# 生存規則
- 沒有天空、全黑、時間固定，記得帶大量火把。
- 黑暗的洞室和礦道會生怪物；有光的地方就不生怪。
- 礦世界裡的床會爆炸，只有怪物城市裡的床能用（第六章）。在其他地方死亡會回主世界重生。
- 寵物不會跟著你傳送。""",
     """# What it is
Your own ore world: almost all stone and ore, with every one of the eight ores at 8 times vanilla density at every height. It spans Y -64 to 320, bedrock top and bottom, endless sideways.
# Making a world cauldron
- Place a cauldron and fill it with water.
- Drop in one each of coal, copper, iron, gold (raw or ingot), redstone, lapis, diamond and emerald (throw them onto the cauldron).
- The items are consumed; once all eight are in, it becomes a world cauldron with glowing particles on the water. Duplicates are not eaten.
- The world cauldron's recipe in the lookup list shows this process.
# Coming and going
- Sneak inside the world cauldron (or on its rim) for 4 seconds; your view swims, then you are moved in.
- You arrive in a small spawn room with a light and a return block.
- Sneak on the return block for 4 seconds to come back above the cauldron. The return block cannot be broken.
- If the space above the cauldron is blocked, you land at the nearest free spot.
# Many worlds
- Every world cauldron is its own world with its own seed; make as many as you like.
- Breaking a world cauldron drops an item that remembers its world. Place it again to reconnect, so you can move it.
- A name tag (or renaming in an anvil) names a world cauldron; the tooltip shows the name.
# Survival rules
- No sky, pitch dark, frozen time: bring lots of torches.
- Monsters spawn in dark caves and tunnels; any light keeps them away.
- Beds explode in a mine world except inside a monster city (chapter 6). Dying anywhere else sends you to the overworld.
- Pets do not follow you through.""",
     ["ch3/cauldron", "ch3/enter", "ch3/harvest", "ch3/second_world"]),

    ("mineworld:gem_slime_spawn_egg", "洞室與生物", "Caves & mobs",
     """# 洞室
礦世界大多是實心的石頭，但挖著挖著會打穿大型洞室，直線挖礦平均每 100～150 格會遇到一個。洞室有六種：
- 晶洞：紫水晶晶洞和發光地衣，有蝙蝠和螢光蝠。
- 苔蘚洞：苔蘚、會結發光漿果的洞穴藤蔓、黏土水池、杜鵑。可以補充食物，也比較亮；有美西螈和寶石史萊姆。
- 滴水石洞：大型滴水石和鐘乳石，小心頭頂掉下來的鐘乳石；有洞穴蜘蛛。
- 富礦巢：深板岩，礦物再多生成一次（等於原版的 16 倍），還有地城（生怪磚）；洞穴蜘蛛、女巫比較多，也有礦石魔像。
- 硫磺洞：硫磺與硃砂的條紋岩壁、硫磺池（池底的烈性硫磺會冒煙，泡進去會噁心）和硫磺尖錐；住著硫磺立方怪。
- 深淵：整片幽匿方塊，幾乎全黑，沒有一般怪物；有幽匿感測體、幽匿尖嘯體和幽匿催生體。**踩到尖嘯體會召喚伏守者**，聽覺極好、一擊致命等級的傷害，能躲就躲。
- 古城：深淵裡偶爾有一座巨大的洞窟，裡面是原版的遠古城市，有靈魂火、強化深板岩傳送門、戰利品箱和尖嘯體。從出生點走很遠才找得到，約 1000 格外。
# 其他地形
- 出生房間周圍 20 格內都是實心的，不會一出門就掉進洞裡。
- 世界底部附近有廢棄礦坑（鐵軌、礦車箱子、蜘蛛網和洞穴蜘蛛生怪磚）。
- 岩層裡埋著骨頭化石（部分骨頭是煤礦，深處的是鑽石礦），還有鐵和銅的巨型礦脈：整塊的粗鐵塊、粗銅塊夾在花崗岩和凝灰岩裡。
- 一般怪物和原版一樣：殭屍、骷髏、蜘蛛、苦力怕、終界使者、女巫。
# 礦世界生物
- 螢光蝠：晶洞裡 3～5 隻成群飛，翅膀會發光，全黑也看得到，無害。掉螢石粉 1～2、紫水晶碎片 0～1。
- 寶石史萊姆：苔蘚洞的黑暗處，會主動攻擊，被打會像史萊姆一樣分裂。只有最小隻會掉東西：青金石 60%、綠寶石 30%、鑽石 10%。
- 礦石魔像：富礦巢裡稀有的大塊頭，血量 100、傷害和鐵魔像一樣，但不會先動手。打倒掉 8～16 個粗礦，八種都可能。
- 礦蟲：只在礦世界、生存模式挖礦石時，約 1/30 的機率從那格鑽出來，會攻擊你。打倒掉 2 個你剛挖的那種礦（粗礦或寶石）。
- 有裝變身模組時，擊殺這四種都能解鎖對應的稀有形態（第十一章）。""",
     """# Caves
A mine world is mostly solid rock, but mining breaks into large caves now and then: about one every 100-150 blocks of straight tunnel. There are six kinds:
- Crystal cave: amethyst geodes and glow lichen, with bats and glow bats.
- Lush cave: moss, cave vines with glow berries, clay pools and azaleas. Food and some light; axolotls and gem slimes live here.
- Dripstone cave: big dripstone and stalactites; watch for falling stalactites. Cave spiders live here.
- Ore nest: deepslate with every ore generated twice (16 times vanilla) and dungeons with spawners. More cave spiders and witches, and ore golems.
- Sulfur cave: banded walls of sulfur and cinnabar, sulfur pools (the potent sulfur at the bottom smokes and makes you nauseous) and sulfur spikes; sulfur cubes live here.
- Deep dark: sculk everywhere, nearly pitch black, with no ordinary monsters; sculk sensors, shriekers and catalysts. **A shrieker can summon a warden**, which hears everything and hits extremely hard; avoid it.
- Ancient city: now and then a deep dark holds a huge cavern with the vanilla ancient city inside: soul fire, a reinforced deepslate portal, loot chests and shriekers. Expect to walk far, about 1000 blocks from the start.
# Other terrain
- The rock within 20 blocks of the spawn room is solid, so you never fall into a cave at the door.
- Abandoned mineshafts sit near the bottom of the world (rails, minecart chests, cobwebs and cave spider spawners).
- Bone fossils are buried in the rock (some bones are coal ore, deep ones are diamond ore), and giant iron and copper veins hold whole raw iron and raw copper blocks among granite and tuff.
- Ordinary monsters are as in vanilla: zombies, skeletons, spiders, creepers, endermen, witches.
# Mine world creatures
- Glow bat: flocks of 3-5 in crystal caves with glowing wings you can see in the dark. Harmless. Drops 1-2 glowstone dust and 0-1 amethyst shard.
- Gem slime: dark spots in lush caves. Hostile and splits like a slime. Only the smallest drop something: lapis 60%, emerald 30%, diamond 10%.
- Ore golem: a rare giant in ore nests with 100 health and iron golem damage, but it never strikes first. Drops 8-16 raw ores of any of the eight kinds.
- Ore worm: only in a mine world and only in survival, mining an ore block has about a 1 in 30 chance to release one. It attacks you and drops 2 of the ore you just mined.
- With the shapeshift mod, killing each of the four unlocks its rare form (chapter 11).""",
     ["ch3/creatures", "ch3/abyss"]),

    ("minecraft:lantern", "城市與交易", "Cities & trade",
     """# 怪物城市
礦世界裡的安全屋：一座位於巨大圓頂洞窟裡的城市，燈火通明，住著友善的怪物居民。
- 新的礦世界，出生房間有一條點了燈的隧道往南直通第一座城市（約 160 格）。
- 更遠的地方還有其他城市，平均大約每 700 格一座，高度在 Y 60～200 之間。
- 城牆北側是城門，城門內兩側有梯子可以上牆。
# 為什麼安全
- 城裡不會生怪物，而且整座城都很亮。
- 城牆上的骷髏守衛和豬布林守衛（近戰兵拿金劍、遠程兵拿弩）會攻擊追進城的怪物和通緝犯。
- 居民都是無敵的，不會被打死，也不會攻擊你。城市苦力怕是吉祥物，不會爆炸。
# 旅店與回程
- 旅店（城市西南側）的床可以設定重生點，死了就在城裡重生。床不能用來睡覺，時間是固定的。
- 你自己帶床放在城市範圍內也一樣有效；城外的床還是會爆炸。
- 廣場北邊有回程方塊，蹲下 4 秒直接回到世界鍋釜。
# 交易
右鍵居民打開交易畫面。次數沒有上限、價格不會變、居民也不會升等。
- 豬布林礦工（拿鐵鎬，收金錠）：鐵鎬 3、鐵鏟 2、火把 ×16 1、鐵軌 ×16 2。
- 豬布林農夫（拿鋤頭）：麵包 ×6 1、烤馬鈴薯 ×6 1、發光漿果 ×8 1、金胡蘿蔔 ×3 2。
- 豬布林鐵匠（拿鐵砧或鐵劍）：鐵劍、鐵頭盔、鐵靴各 3，鐵護腿 4，鐵胸甲 5，鑽石劍、鑽石鎬各 10，鑽石胸甲 16。
- 豬布林酒保（在旅店）：夜視、速度藥水各 2，治療、抗火、再生藥水各 3。
- 豬布林牧民（拿小麥）：牛、豬、羊、雞、兔子生怪蛋各 4，山羊 5，馬、驢各 6，哞菇 8。
- 空手的豬布林是閒人，不交易。
- 殭屍雜貨商（廣場，收礦物）：終界珍珠 4 鐵錠、火把 ×32 4 煤炭、梯子 ×16 4 銅錠、箭 ×16 3 銅錠、水桶 3 鐵錠、盾牌 4 鐵錠、營火 3 煤炭、紅石火把 ×8 4 紅石。
- 終界使者商人（廣場，收鑽石和綠寶石）：附魔書 3 鑽石；高等附魔書 4 鑽石＋2 青金石；附魔鑽石劍／鎬／斧／頭盔／靴子各 5 鑽石＋2 綠寶石；附魔鑽石護腿 6＋2；附魔鑽石胸甲 7＋2；附魔弓 3 鑽石＋1 綠寶石。
- 黑市商人（廣場南側的小攤位，豬布林外觀、手持獄髓錠，收鑽石和綠寶石）：賣很難拿到的稀有物品，價格很高。獄髓錠 24 鑽石＋8 綠寶石；遠古殘骸 12 鑽石；鞘翅 64 鑽石＋16 綠寶石；不死圖騰、附魔金蘋果各 16 鑽石＋4 綠寶石；三叉戟 24 鑽石；海洋之心 32 綠寶石；界伏殼 8 綠寶石。
- 黑市只出現在新生成的城市，舊的城市不會補。
# 鎖定附魔
- 終界使者的附魔商品每次打開都重新隨機（含經驗修補等寶藏附魔，不會有詛咒）。
- 看到喜歡的附魔，選中那筆交易後按畫面下方的「鎖定交易」，它就固定下來、排在最前面並標上星號，之後可以一直買。
- 鎖定記在你身上，所有城市的終界使者共用，數量沒有上限。再按一次解除鎖定。
- 查詢清單的「城市交易」分類列出每一筆交易，查金錠也看得到所有用途。""",
     """# Monster cities
The safe houses of a mine world: a city in a huge domed cavern, brightly lit and full of friendly monster residents.
- In a new mine world, a lit tunnel runs south from the spawn room straight to the first city (about 160 blocks).
- More cities lie farther out, about one every 700 blocks, between Y 60 and 200.
- The gate is in the north wall; ladders inside the gate lead up onto the wall.
# Why they are safe
- No monsters spawn in a city, and the whole city is lit.
- Skeleton guards and piglin guards (gold swords up close, crossbows on the wall) attack monsters and wanted mobs that follow you in.
- Residents cannot be hurt and never attack you. City creepers are mascots and never explode.
# The inn and the way home
- Beds in the inn (south-west of the city) set your respawn point, so you come back in town. You cannot sleep; time is frozen.
- A bed you bring yourself works too anywhere inside the city; outside it, beds still explode.
- North of the square is a return block: sneak on it for 4 seconds to go straight back to the world cauldron.
# Trading
Right-click a resident to trade. Trades never run out, prices never change and residents never level up.
- Piglin miner (iron pickaxe, takes gold ingots): iron pickaxe 3, iron shovel 2, 16 torches 1, 16 rails 2.
- Piglin farmer (hoe): 6 bread 1, 6 baked potatoes 1, 8 glow berries 1, 3 golden carrots 2.
- Piglin smith (anvil or iron sword): iron sword, helmet and boots 3 each, leggings 4, chestplate 5, diamond sword and pickaxe 10 each, diamond chestplate 16.
- Piglin bartender (in the inn): night vision and swiftness potions 2 each, healing, fire resistance and regeneration 3 each.
- Piglin herder (wheat): cow, pig, sheep, chicken and rabbit spawn eggs 4 each, goat 5, horse and donkey 6 each, mooshroom 8.
- Empty-handed piglins are idlers and do not trade.
- Zombie shopkeeper (the square, takes ores): ender pearl for 4 iron, 32 torches for 4 coal, 16 ladders for 4 copper, 16 arrows for 3 copper, water bucket for 3 iron, shield for 4 iron, campfire for 3 coal, 8 redstone torches for 4 redstone.
- Enderman merchant (the square, takes diamonds and emeralds): enchanted book 3 diamonds; high-level book 4 diamonds + 2 lapis; enchanted diamond sword, pickaxe, axe, helmet or boots 5 diamonds + 2 emeralds each; leggings 6 + 2; chestplate 7 + 2; enchanted bow 3 diamonds + 1 emerald.
- Black market dealer (small stall south of the square, a piglin holding a netherite ingot, takes diamonds and emeralds): rare items that are hard to get, at high prices. Netherite ingot 24 diamonds + 8 emeralds; ancient debris 12 diamonds; elytra 64 diamonds + 16 emeralds; totem of undying or enchanted golden apple 16 diamonds + 4 emeralds each; trident 24 diamonds; heart of the sea 32 emeralds; shulker shell 8 emeralds.
- The black market only appears in newly generated cities; existing cities do not get one.
# Locking an enchantment
- The enderman's enchanted offers re-roll every time you open the screen (treasure enchantments like Mending included, never curses).
- When you like one, select that trade and press "Lock offer" at the bottom: it stays fixed, moves to the top with a star, and you can buy it forever.
- Locks belong to you and work with the enderman in every city; there is no limit. Press again to unlock.
- The lookup list's "City trades" category shows every trade; looking up gold ingots shows everything they buy.""",
     ["ch3/trade"]),

    ("mineworld:bounty_proof", "通緝犯", "Wanted mobs",
     """# 通緝犯
強化過的怪物，名字是「通緝犯・某某［等級］」，打倒可以拿懸賞證明。
- 在礦世界（城市 80 格以外）大約每 3 分鐘會出現一隻，偏好洞室。
- 在主世界大約每 10 分鐘一隻，出現在夜晚的地表或地底黑暗處。
- 會出現在你 24～64 格外的黑暗處，你附近同時最多一隻。和平模式不會出現。
- 任何玩家靠近 32 格內，通緝犯會發光，隔牆也看得到。
# 等級
- C 級（70%）：殭屍或骷髏，血量 2 倍，穿鐵裝。掉 1 張懸賞證明。
- B 級（25%）：衛道士或豬布林蠻兵，血量 3 倍，穿鑽石裝，跑得比較快。掉 3 張。
- A 級（5%）：喚魔者頭目，血量 5 倍，會放尖牙和召喚惱鬼，還帶 3 隻衛道士小弟；32 格內畫面上方有血條。掉 8 張，小弟不掉。
- 喚魔者是變身的稀有形態，打倒 A 級頭目就能解鎖。
# 換獎勵
拿懸賞證明到城門東側的守衛所，找衛兵隊長（拿金斧的豬布林蠻兵）交易：
- 經驗瓶 ×8：1 張。
- 金蘋果：2 張。
- 不死圖騰：6 張。
- 附魔金蘋果：10 張。
# 打法建議
- 把通緝犯引進城市，守衛會幫你打。
- A 級的小弟會圍上來，先拉開距離再處理頭目。""",
     """# Wanted mobs
Strengthened monsters named "Wanted · <name> [tier]". Defeat them for bounty proofs.
- In a mine world (80+ blocks from any city) one appears about every 3 minutes, usually in caves.
- In the overworld about every 10 minutes, at night on the surface or in the dark underground.
- They appear 24-64 blocks away in the dark, at most one near you at a time, and never in peaceful.
- Within 32 blocks of any player a wanted mob glows, visible through walls.
# Tiers
- Tier C (70%): a zombie or skeleton with double health and iron armour. Drops 1 bounty proof.
- Tier B (25%): a vindicator or piglin brute with triple health, diamond armour and a bit more speed. Drops 3.
- Tier A (5%): an evoker boss with 5 times the health, fangs and vexes, and 3 vindicator minions; a boss bar shows within 32 blocks. Drops 8; minions drop none.
- The evoker is a rare shapeshift form, so a tier A boss unlocks it.
# Rewards
Take bounty proofs to the guard post east of the city gate and trade with the guard captain (a piglin brute with a gold axe):
- 8 bottles o' enchanting: 1 proof.
- Golden apple: 2 proofs.
- Totem of undying: 6 proofs.
- Enchanted golden apple: 10 proofs.
# Tips
- Lead a wanted mob into a city and the guards will join in.
- A tier A boss's minions crowd you; back off before you go for the boss.""",
     ["ch3/bounty"]),

    ("logistics:terminal", "物流：倉庫網路", "Warehouse",
     """# 物流是什麼
把基地所有的箱子接成一座倉庫，用一台終端機搜尋、取出、放入全部物品。
# 搭網路
- 倉庫控制器是網路核心，一個網路只能有一個。
- 控制器、物流電纜、終端機、儲存單元等物流方塊互相貼面就連成網路，六個方向都可以。
- 貼著任何網路方塊的箱子、木桶、界伏盒會自動算進倉庫。漏斗、熔爐等機器不算。
- 網路上有兩個控制器、兩個頻道方塊或兩個區塊載入器時，終端機會顯示錯誤，無法使用。
# 主要配方
- 物流電纜 ×4：銅錠、鐵錠、銅錠（橫排一列）。
- 倉庫控制器：鐵錠 4、鑽石 2、紅石 2、箱子 1。上下排：鐵錠、鑽石、鐵錠；中排：紅石、箱子、紅石。
- 倉庫終端機：鐵錠 6、玻璃片、工作台、紅石。上排：鐵、玻璃片、鐵；中排：鐵、工作台、鐵；下排：鐵、紅石、鐵。
- 合成終端機：倉庫終端機＋工作台（隨意擺）。
- 其他配方在查詢清單指著物品按 R 就看得到。
# 倉庫終端機
- 顯示倉庫裡全部物品和總數，可以依數量或名稱排序。
- 搜尋：直接打名稱，@模組名（例如 @minecraft），#標籤（例如 #logs）。
- 游標拿著物品點格子：左鍵全部放進去，右鍵放一個。
- 空手點物品：左鍵取一組，右鍵取半組，Shift＋左鍵直接放進背包。
- 終端機不耗能量。
# 合成終端機
- 多一個 3×3 合成格，材料直接從倉庫拿。
- 合成完成後自動從倉庫補滿材料，可以連續合成。
- 「存回倉庫」按鈕把合成格的東西放回倉庫；關閉畫面時也會自動存回。
- 在查詢的配方頁按 +，會直接從倉庫取材料填進合成格（Shift 盡量多）。查詢配方時，格子右下角會顯示庫存（綠色夠、紅色不夠）和可合成次數。""",
     """# What logistics does
It ties every chest in your base into one warehouse, so one terminal can search, take and store everything.
# Building a network
- The warehouse controller is the core; a network can have only one.
- Controllers, logistics cables, terminals, storage cells and other logistics blocks touching face to face form a network, in all six directions.
- Chests, barrels and shulker boxes touching any network block join the warehouse. Hoppers, furnaces and other machines do not.
- With two controllers, two channel blocks or two chunk loaders on one network the terminal shows an error and stops working.
# Main recipes
- 4 logistics cables: copper ingot, iron ingot, copper ingot in a row.
- Warehouse controller: 4 iron, 2 diamonds, 2 redstone, 1 chest. Top and bottom: iron, diamond, iron; middle: redstone, chest, redstone.
- Warehouse terminal: 6 iron, glass pane, crafting table, redstone. Top: iron, pane, iron; middle: iron, crafting table, iron; bottom: iron, redstone, iron.
- Crafting terminal: warehouse terminal + crafting table (any layout).
- For every other recipe, point at the item in the lookup list and press R.
# The warehouse terminal
- Shows every item in the warehouse with totals, sorted by count or name.
- Search: type a name, @mod (for example @minecraft), or #tag (for example #logs).
- Holding an item, click the grid: left puts it all in, right puts in one.
- Empty-handed on an item: left takes a stack, right half a stack, shift-left straight to your inventory.
- Terminals use no energy.
# The crafting terminal
- Adds a 3×3 crafting grid fed straight from the warehouse.
- After each craft it refills the grid from the warehouse, so you can keep crafting.
- "Store" puts the grid back into the warehouse; closing the screen does the same.
- Press + on a lookup recipe page to fill the grid from the warehouse (shift for as many as possible). Lookup recipes also show stock in each slot's corner (green enough, red short) and how many times you can craft.""",
     ["ch4/controller", "ch4/terminal"]),

    ("logistics:cell", "儲存與自動化", "Automation",
     """# 儲存單元
不用箱子的虛擬容量，接在網路上就能存。
- 配方：鐵錠 7、終界珍珠、木桶。上排：鐵、珍珠、鐵；中排：鐵、木桶、鐵；下排：鐵 ×3。
- I 級：64 種物品，每種最多 10,000 個。
- II 級：128 種，每種 40,000。III 級：256 種，每種 160,000。IV 級：512 種，每種 640,000。
- 升級：四個同級單元在工作台排成 2×2，合成下一級，內容會合併（放不下就不能合成）。
- 拆解：一個 II 級以上的單元單獨放進工作台，拆成四個低一級的；內容全部留在其中一個，所以內容要放得進一個低級單元。
- 單元敲掉後內容會保留在物品上。
# 儲存介面：倉庫的門
- 配方：漏斗、投擲器、物流電纜、鐵錠（隨意擺）。
- 進貨：漏斗或導管送進介面的東西，立刻存進倉庫。
- 備貨：右鍵打開，拿著物品點清單格子設定要備貨的物品（共 9 格），倉庫會把它們備在介面的備貨格裡，讓漏斗或導管取走。
- 每個清單格用滾輪設定備貨量 1～64（Shift 一次 16），0 代表備滿一組。超出清單的東西會自動退回倉庫。
- 四個升級格，每種最多放 8 個：紅石縮短補貨間隔（10 刻 → 1 刻），石英增加每次補貨數量（32 → 256）。
# 導管
- 配方：鐵錠、物流電纜、鐵錠（橫排，得 2 條）。
- 導管是搬運管，連接容器與機器，不屬於倉庫網路。
- 空手右鍵某一面的接頭，切換 關閉 → 輸入（從那個容器取出）→ 輸出（送進那個容器）。
- 拿染料右鍵設定顏色：輸入的東西只會送到同色的輸出，同一條導管可以跑好幾種顏色。
- 每個接頭可以放升級：紅石（最多 16）加快間隔，石英（最多 16）每次多搬 2 個（預設每 10 刻 4 個，最多 36 個）。Shift＋空手右鍵取回升級。
- 能接熔爐（上面放原料、側面放燃料、下面取成品）、釀造台和堆肥桶。
- 導管接上儲存介面，就是機器和倉庫之間的橋：從介面取備貨送進機器，再把成品送回介面。
# 自動合成器
- 配方：原版合成器＋儲存介面（隨意擺）。
- 在 3×3 格放好配方圖樣，它會從倉庫拿材料自動合成，成品放回倉庫。
- 「保持」數量用滾輪調整（預設 64，最多 9999）：倉庫裡少於這個數量才會合成。
- 只用完全一樣的物品當材料，不會用同標籤的替代品（例如指定橡木板就只用橡木板）。
- 升級可以增加每次合成的次數（1～8 次）。
# 農場介面
- 配方：儲存介面＋鐵鋤（隨意擺）。
- 放在農田正上方，管理下方 9×9、三層深的範圍：成熟的作物自動收割並補種，收成直接進倉庫。
- 一般作物（含地獄疣）收割後補種；甘蔗、仙人掌、竹子留底座；西瓜、南瓜只摘果實。
- 可以開啟「使用骨粉」，從倉庫拿骨粉催熟。需要接在可用的網路上才會運作。""",
     """# Storage cells
Virtual space without chests; put one on the network and it stores.
- Recipe: 7 iron, ender pearl, barrel. Top: iron, pearl, iron; middle: iron, barrel, iron; bottom: 3 iron.
- Tier I: 64 item types, up to 10,000 of each.
- Tier II: 128 types, 40,000 each. Tier III: 256 types, 160,000 each. Tier IV: 512 types, 640,000 each.
- Upgrading: four cells of one tier in a 2×2 craft the next tier and merge their contents (refused if it would not fit).
- Splitting: a tier II+ cell alone in the crafting grid splits into four of the tier below; all contents stay in one, so they must fit in one lower cell.
- A broken cell keeps its contents on the item.
# The storage interface: the warehouse's door
- Recipe: hopper, dropper, logistics cable, iron ingot (any layout).
- In: anything a hopper or conduit pushes into the interface goes straight into the warehouse.
- Stock: right-click it, then click the list slots with an item to choose what to stock (9 slots). The warehouse keeps those items in the interface's stock slots for hoppers and conduits to take.
- Scroll on a list slot to set its stock level 1-64 (shift for 16 at a time); 0 means a full stack. Anything off the list goes back to the warehouse.
- Four upgrade slots, up to 8 of each kind: redstone shortens the restock interval (10 ticks → 1), quartz raises the amount per restock (32 → 256).
# Conduits
- Recipe: iron ingot, logistics cable, iron ingot in a row (makes 2).
- Conduits carry items between containers and machines; they are not part of the warehouse network.
- Right-click a connection empty-handed to cycle off → input (take out of that container) → output (put into it).
- Right-click with a dye to set the colour: input only goes to outputs of the same colour, so one line can carry several colours.
- Each connection takes upgrades: redstone (up to 16) for speed, quartz (up to 16) for 2 more items per move (default 4 every 10 ticks, up to 36). Shift-right-click empty-handed to take them back.
- Works with furnaces (top: input, sides: fuel, bottom: output), brewing stands and composters.
- A conduit on a storage interface bridges machines and the warehouse: take stock from the interface into a machine and send the product back.
# The auto crafter
- Recipe: vanilla crafter + storage interface (any layout).
- Set a recipe pattern in its 3×3 grid; it takes ingredients from the warehouse and puts the result back.
- Scroll to set "Keep" (default 64, up to 9999): it only crafts while the warehouse has fewer than that.
- It uses exactly the items you set and never swaps tags (oak planks means only oak planks).
- Upgrades raise crafts per cycle (1-8).
# The farm interface
- Recipe: storage interface + iron hoe (any layout).
- Place it right above farmland. It looks after the 9×9 area below, three layers deep: ripe crops are harvested and replanted, and the harvest goes into the warehouse.
- Ordinary crops (nether wart too) are replanted; sugar cane, cactus and bamboo keep their base; melons and pumpkins are picked, stems stay.
- Turn on "Use bone meal" to take bone meal from the warehouse. It only works on a working network.""",
     ["ch4/cell", "ch4/interfaces", "ch4/automation", "ch4/farm", "ch4/biggest_cell"]),

    ("logistics:teleporter", "頻道與傳送", "Channels",
     """# 頻道
- 頻道方塊接在網路上，替這個網路開一個頻道。同一個頻道的所有網路會合併成同一座倉庫，在不同的基地也能共用。
- 配方：鐵錠 4、終界珍珠、金錠 2、倉庫控制器、紅石。上排：鐵、珍珠、鐵；中排：金、控制器、金；下排：鐵、紅石、鐵。
- 右鍵打開：從清單選頻道，或輸入名稱新增頻道（1～24 個字），可以設定公開或私有、改名、刪除。
- 公開頻道所有人都看得到；私有頻道只有擁有者看得到，但可以用頻道卡借給朋友。
- 每人最多建立 32 個頻道，只有擁有者或管理員能改名、刪除、改公開設定。
- 頻道的能量存在頻道方塊裡，敲掉頻道方塊，能量會留在掉落的方塊裡，放回去就能用。
# 頻道卡
- 空白頻道卡 ×4：上排鐵錠、紙、鐵錠；下排紅石、金粒、紅石。
- 在頻道方塊畫面放入空白頻道卡，按「寫入頻道卡」，卡片就記住這個頻道。
- 頻道卡用來綁定無線終端、放進煉金背包，或借給別人使用私有頻道；也可以在頻道方塊按「讀取頻道卡」切換到卡片上的頻道。
# 能量（EMC）
能量和煉金背包是同一種。傳送裝置要用能量，終端機不用。終端機、無線終端、傳送裝置上會顯示頻道目前的能量。
- 太陽能發電機：上排玻璃 ×3，中排青金石、石英、青金石，下排鐵錠、銅錠、鐵錠。白天、正上方看得到天空時每秒 1 EMC。
- 煤炭發電機：鐵錠 7、熔爐、紅石（上排鐵 ×3，中排鐵、熔爐、鐵，下排鐵、紅石、鐵）。放入煤炭或木炭，每秒 4 EMC，一個燒 200 秒（共 800 EMC）；煤炭塊 9 倍。
- 煉金背包放入頻道卡後，背包的能量也算進那個頻道（你在線上、背包在身上時）。
# 無線終端
- 配方：上排終界珍珠；中排鐵錠、倉庫終端機、鐵錠；下排鐵錠、紅石、鐵錠。
- 和寫好的頻道卡一起放進工作台合成，就綁定那個頻道。
- 站在同頻道天線的範圍內，右鍵就能遠端開啟倉庫（只有一般終端機的功能，沒有合成格）。
# 天線
- 配方：上排避雷針；中排紅石、鐵錠、紅石；下排鐵錠 ×3。
- 預設範圍 10 格；天線的格子裡每放一個紅石方塊 +5 格，最多 10 個（60 格）。
# 傳送裝置
- 配方：黑曜石 4、終界珍珠 2、鑽石 2、倉庫控制器。上下排：黑曜石、珍珠、黑曜石；中排：鑽石、控制器、鑽石。
- 接在有頻道的網路上，右鍵選擇同頻道的另一台傳送裝置當目的地。
- 三種狀態：關閉、開啟一次（傳送一次後自動關閉）、常開。開啟時頂端有光柱。
- 站到傳送裝置上方 1～3 格內就會傳送，每次消耗 10 EMC，能量不夠就不能傳。
- 目的地沒載入也能傳，抵達時會自動載入。
# 區塊載入器
- 配方：上排黑曜石、終界之眼、黑曜石；中排終界之眼、倉庫控制器、終界之眼；下排黑曜石、鑽石、黑曜石。
- 接在網路上，讓周圍 3×3 個區塊保持載入，不耗能量。每個網路最多一個。
- 用途：你離開時發電機、自動合成器、農場繼續運作，頻道能量也持續累積。""",
     """# Channels
- A channel block on a network opens a channel for it. Every network on the same channel merges into one warehouse, even across bases.
- Recipe: 4 iron, ender pearl, 2 gold, warehouse controller, redstone. Top: iron, pearl, iron; middle: gold, controller, gold; bottom: iron, redstone, iron.
- Right-click it to pick a channel from the list, or type a name (1-24 characters) to create one; you can set it public or private, rename it or delete it.
- Everyone sees a public channel; a private one only its owner sees, but you can lend it to a friend with a channel card.
- Each player can create up to 32 channels; only the owner or an operator can rename, delete or change visibility.
- A channel's energy is stored in its channel block; a broken block keeps it in the item, so place it again to use it.
# Channel cards
- 4 blank channel cards: top iron, paper, iron; bottom redstone, gold nugget, redstone.
- Put a blank card in the channel block screen and press "Write card"; the card now remembers that channel.
- Cards bind wireless terminals, go in the alchemy backpack, or lend a private channel; "Read card" in a channel block switches to the card's channel.
# Energy (EMC)
The same energy as the alchemy backpack. Teleporters use it; terminals do not. Terminals, wireless terminals and teleporters show the channel's energy.
- Solar generator: top 3 glass; middle lapis, quartz, lapis; bottom iron, copper, iron. 1 EMC per second in daylight with open sky right above it.
- Coal generator: 7 iron, furnace, redstone (top 3 iron, middle iron, furnace, iron, bottom iron, redstone, iron). Coal or charcoal gives 4 EMC per second for 200 seconds (800 EMC each); a coal block lasts 9 times as long.
- An alchemy backpack holding a channel card adds its energy to that channel (while you are online and carry it).
# Wireless terminal
- Recipe: top ender pearl; middle iron, warehouse terminal, iron; bottom iron, redstone, iron.
- Craft it together with a written channel card to bind it to that channel.
- Inside the range of an antenna on the same channel, right-click to open the warehouse from afar (plain terminal only, no crafting grid).
# Antenna
- Recipe: top lightning rod; middle redstone, iron, redstone; bottom 3 iron.
- Range 10 blocks; each redstone block in its slot adds 5, up to 10 blocks (60 range).
# Teleporter
- Recipe: 4 obsidian, 2 ender pearls, 2 diamonds, warehouse controller. Top and bottom: obsidian, pearl, obsidian; middle: diamond, controller, diamond.
- On a network with a channel, right-click it and pick another teleporter on the same channel as the destination.
- Three states: closed, open once (closes after one trip) and always open. An open teleporter shows a beam of light.
- Stand 1-3 blocks above it to teleport. Each trip costs 10 EMC; without energy it will not go.
- The destination does not need to be loaded; it loads when you arrive.
# Chunk loader
- Recipe: top obsidian, ender eye, obsidian; middle ender eye, controller, ender eye; bottom obsidian, diamond, obsidian.
- On a network it keeps the 3×3 chunks around it loaded, free of energy cost. One per network.
- Use it so generators, auto crafters and farms keep running and channel energy keeps building while you are away.""",
     ["ch4/power_and_teleport", "ch4/channel", "ch4/remote", "ch4/chunk_loader"]),

    ("minecraft:zombie_spawn_egg", "變身", "Shapeshift",
     """# 解鎖形態
- 親手擊殺一種生物，就永久解鎖牠的形態。每位玩家各自記錄，死亡不會遺失。
- 共有 60 種可收集形態：34 種一般形態，26 種稀有形態（需要特定生態域、結構或特殊條件才遇得到，例如掠奪者、喚魔者、幻翼、悅靈、駱駝、礦世界的四種生物）。
- 終界龍、凋零、監守者、遠古守衛者不能變身。
- 稀有形態也可以用形態印記解鎖（第十五章）。
# 變身選單（V）
- 按 V 打開，有 3D 預覽、搜尋、翻頁。
- 點一個形態就變身；「變回人類」按鈕回到原本的樣子。
- 變身沒有冷卻、沒有消耗，隨時可以換。
# 變身後
- 外觀、體型、碰撞箱、視角高度都變成那種生物；第三人稱的鏡頭距離會跟著體型調整。
- 繼承那種生物的血量、攻擊力、護甲和跨步高度，有些形態還會跑得更快或跳得更高（例如兔子）。
- 照樣可以使用物品、挖方塊、裝飾品；盔甲仍然有防護效果，只是看不到。
- 死亡後自動變回人類。
# 生物怎麼看你
- 同類不會攻擊你，例如變成殭屍時殭屍不理你。
- 變成任何怪物形態時，其他怪物也不會攻擊你。
- 但天敵會找上門：鐵魔像會追打怪物形態，狼會追骷髏形態，狼和狐狸會追兔子形態。
- 有些形態會嚇跑別的生物：貓形態嚇跑苦力怕，殭屍形態嚇跑村民。
- 殭屍、屍殼、溺屍、殭屍村民形態殺死村民時，村民不會死，而是變成殭屍村民（保留職業和交易），可以用虛弱藥水加金蘋果治好。和平難度除外。
- 換形態時，中立生物（例如被你惹毛的豬布林）的仇恨會清除。""",
     """# Unlocking forms
- Kill a kind of mob yourself and you unlock its form for good. Each player has their own list, and death never takes it away.
- There are 60 forms to collect: 34 common and 26 rare (found only in certain biomes, structures or situations, such as the pillager, evoker, phantom, allay, camel and the four mine world creatures).
- The Ender Dragon, the Wither, the Warden and the elder guardian cannot be taken.
- Rare forms can also be unlocked with a form mark (chapter 15).
# The shapeshift menu (V)
- Press V: a 3D preview, search and pages.
- Click a form to become it; "Human" turns you back.
- Changing has no cooldown and no cost; switch whenever you like.
# While transformed
- Your looks, size, hitbox and eye height become the mob's; the third-person camera follows your size.
- You take on its health, attack, armour and step height; some forms also run faster or jump higher (the rabbit, for one).
- You can still use items, mine and wear trinkets; armour still protects you, it just is not drawn.
- When you die you turn back into a human.
# How mobs see you
- Your own kind leaves you alone: as a zombie, zombies ignore you.
- In any monster form, other monsters ignore you too.
- Natural enemies come for you, though: iron golems chase monster forms, wolves chase skeleton forms, wolves and foxes chase rabbit forms.
- Some forms scare other mobs: a cat form scares creepers off, a zombie form scares villagers.
- When a zombie, husk, drowned or zombie villager form kills a villager, it does not die: it turns into a zombie villager that keeps its profession and trades, and a weakness potion plus a golden apple cures it. Not on Peaceful.
- Changing form clears the anger of neutral mobs (such as piglins you upset).""",
     ["ch5/first_form", "ch5/first_transform", "ch5/ten_forms", "ch5/thirty_forms", "ch5/all_forms"]),

    ("minecraft:creeper_head", "形態能力一覽", "Form abilities",
     """# 主動技能（R）
變成有技能的形態時，在世界裡按 R 使用。冷卻以秒計，換形態時冷卻重置。
- 苦力怕：自爆，半徑 3。按下後引信 1.5 秒，期間再按一次可以取消。你不會受傷，爆炸後自動變回人類。預設沒有冷卻，會破壞方塊。
- 烈焰人：小火球，冷卻 0.3 秒，會點燃目標。
- 惡魂：大火球，冷卻 1 秒，會爆炸。
- 終界使者：往視線方向傳送，最遠 32 格，冷卻 1 秒。
- 骷髏、流髑、沼骸：射出一支滿弓的箭，冷卻 0.5 秒；掠奪者的箭威力更高。箭撿不回來。
- 微風使者：風彈，冷卻 0.5 秒，會把東西吹開。
- 雪人：雪球，冷卻 0.2 秒。
- 駱馬、商人駱馬：吐口水，冷卻 0.5 秒。
- 喚魔者：一排 12 隻尖牙，冷卻 2 秒。
- 幻翼：俯衝，冷卻 3 秒；沿視線衝約 8 格，路上的生物受 6 點傷害並被撞開。
- 駱駝：衝刺，冷卻 3 秒；水平衝刺，把路上的生物推開，不傷害。
- 悅靈：治癒脈衝，冷卻 5 秒；回 2 顆心給自己和 6 格內的玩家與動物。
- 青蛙：舌頭，冷卻 2 秒；把準心上的生物或掉落物拉到面前，範圍 12 格。
- 北極熊：重擊，冷卻 4 秒；周圍 4 格的生物受 4 點傷害、被擊退並緩速。
- 海龜：縮殼，冷卻 8 秒；4 秒內幾乎不受傷，但也幾乎不能動。
- 凋零骷髏：射出凋零頭顱，冷卻 2 秒。
- 快樂惡魂：安撫，冷卻 10 秒；10 秒內 16 格內的敵對生物放掉目標，不再選你當目標（打牠們會反擊）。
- 豹貓：撲躍，冷卻 2 秒；向前低跳。
- 鸚鵡：歌唱，冷卻 10 秒；10 秒內自己和 8 格內玩家速度 II、挖掘加速 II。
- 骷髏馬：疾馳，冷卻 5 秒；5 秒內速度 III、跳躍提升 II。
- 殭屍馬：踐踏，冷卻 3 秒；前方 6 格扇形內的生物受 5 點傷害並被撞飛。
- 發光魷魚：墨雲，冷卻 6 秒；8 格內的生物失明 5 秒、發光 8 秒。
- 蝌蚪：水花，冷卻 5 秒；8 秒內 6 格內的玩家不著火、可水下呼吸，附近的火會熄滅。
- 熱帶魚：水泡，冷卻 2 秒；把視線前方 8 格內的生物推走，不傷害。
- 螢光蝠（礦世界）：閃光，冷卻 6 秒；16 格內的生物發光 10 秒，自己夜視 15 秒。
- 寶石史萊姆（礦世界）：彈跳，冷卻 3 秒；跳得很高，起跳時 3 格內的生物被擊退。
- 礦蟲（礦世界）：鑽地，冷卻 1.5 秒；沿面向挖一條 1 寬 2 高、6 格長的隧道（石頭、泥土、礦石）。
- 技能護符、終局護符、綠寶石盔甲強化會影響冷卻和威力（第十三、十四章）。
# 被動能力
- 飛行（連按兩下跳躍起飛）：蝙蝠、蜜蜂、悅靈、鸚鵡、幻翼、惱鬼、烈焰人、惡魂、快樂惡魂。
- 爬牆：蜘蛛、洞穴蜘蛛。
- 夜視：蝙蝠、貓、狐狸、蜘蛛、洞穴蜘蛛、幻翼、發光魷魚、守衛者。
- 水下呼吸：溺屍、青蛙、海龜、守衛者、骷髏馬；魚類和魷魚本來就住在水裡。
- 游得快：溺屍、青蛙、海龜、守衛者、北極熊。
- 緩降：雞。
- 不受摔落傷害：雞、貓、豹貓、兔子、青蛙、史萊姆、岩漿立方怪、微風使者，以及所有會飛的形態。
- 免疫火焰：本身就防火的生物，例如烈焰人、惡魂、岩漿立方怪、熾足獸、凋零骷髏。
# 弱點
- 白天曬到太陽會著火：殭屍、骷髏等不死生物。戴頭盔可以擋，但頭盔會耗損。
- 碰水會受傷（包括下雨）：終界使者、烈焰人、雪人、熾足獸。
- 離開水會窒息（約 15 秒）：鱈魚、鮭魚、河豚、熱帶魚、魷魚、發光魷魚、守衛者、蝌蚪。
- 血量跟著形態走：小型形態血少，大型形態血多但目標也大。""",
     """# Active skills (R)
In a form with a skill, press R in the world. Cooldowns are in seconds and reset when you change form.
- Creeper: explode, radius 3. The fuse is 1.5 seconds; press again to cancel. You take no damage and turn back into a human. No cooldown by default, and it breaks blocks.
- Blaze: small fireball, 0.3 s cooldown, sets targets on fire.
- Ghast: fireball, 1 s cooldown, explodes.
- Enderman: teleport where you look, up to 32 blocks, 1 s cooldown.
- Skeleton, stray, bogged: one fully drawn arrow, 0.5 s cooldown; the pillager's arrow hits harder. Arrows cannot be picked up.
- Breeze: wind charge, 0.5 s cooldown; knocks things back.
- Snow golem: snowball, 0.2 s cooldown.
- Llama, trader llama: spit, 0.5 s cooldown.
- Evoker: a line of 12 fangs, 2 s cooldown.
- Phantom: dive, 3 s cooldown; charges about 8 blocks along your view, hurting (6) and knocking back what it hits.
- Camel: dash, 3 s cooldown; a horizontal charge that shoves creatures aside without hurting them.
- Allay: heal pulse, 5 s cooldown; heals you and the players and animals within 6 blocks by 2 hearts.
- Frog: tongue, 2 s cooldown; pulls the creature or item under your crosshair to you, up to 12 blocks.
- Polar bear: slam, 4 s cooldown; creatures within 4 blocks take 4 damage, are knocked back and slowed.
- Turtle: shell, 8 s cooldown; for 4 seconds you are nearly invulnerable and nearly unable to move.
- Wither skeleton: wither skull, 2 s cooldown.
- Happy ghast: soothe, 10 s cooldown; for 10 seconds hostile mobs within 16 blocks drop their target and stop picking you (hit one and it fights back).
- Ocelot: pounce, 2 s cooldown; a low leap forward.
- Parrot: sing, 10 s cooldown; for 10 seconds you and players within 8 blocks get Speed II and Haste II.
- Skeleton horse: gallop, 5 s cooldown; 5 seconds of Speed III and Jump Boost II.
- Zombie horse: trample, 3 s cooldown; creatures in a 6-block cone take 5 damage and are thrown.
- Glow squid: ink cloud, 6 s cooldown; creatures within 8 blocks are blinded for 5 seconds and glow for 8.
- Tadpole: splash, 5 s cooldown; for 8 seconds players within 6 blocks are put out and can breathe underwater, and fires nearby go out.
- Tropical fish: bubbles, 2 s cooldown; pushes creatures in an 8-block line away without hurting them.
- Glow bat (mine world): flash, 6 s cooldown; creatures within 16 blocks glow for 10 seconds, and you get night vision for 15.
- Gem slime (mine world): bounce, 3 s cooldown; a high jump that knocks back creatures within 3 blocks as you leave the ground.
- Ore worm (mine world): tunnel, 1.5 s cooldown; digs a 1-wide, 2-high, 6-long tunnel in the direction you face (stone, dirt, ores).
- The skill charm, the master's charm and emerald armour upgrades change cooldown and power (chapters 13 and 14).
# Passive abilities
- Flight (double-tap jump to take off): bat, bee, allay, parrot, phantom, vex, blaze, ghast, happy ghast.
- Wall climbing: spider, cave spider.
- Night vision: bat, cat, fox, spider, cave spider, phantom, glow squid, guardian.
- Water breathing: drowned, frog, turtle, guardian, skeleton horse; fish and squid live in water anyway.
- Fast swimming: drowned, frog, turtle, guardian, polar bear.
- Slow falling: chicken.
- No fall damage: chicken, cat, ocelot, rabbit, frog, slime, magma cube, breeze, and every flying form.
- Fire immunity: every mob that is fireproof itself, such as the blaze, ghast, magma cube, strider and wither skeleton.
# Weaknesses
- Burning in daylight: zombies, skeletons and other undead. A helmet protects you but wears down.
- Hurt by water (rain too): enderman, blaze, snow golem, strider.
- Suffocating out of water (about 15 seconds): cod, salmon, pufferfish, tropical fish, squid, glow squid, guardian, tadpole.
- Health follows the form: small forms have little, big ones have lots but are easy to hit.""",
     ["ch5/first_skill"]),

    ("combat:feather_charm", "飾品", "Trinkets",
     """# 飾品欄
- 按 K 打開飾品欄，預設 3 格。
- 飾品背包放在身上任何位置（物品欄、快捷欄、副手都算），每個多 1 格，可以疊加，最多 13 格。
- 飾品背包配方：上排線、鐵錠、線；中排皮革 ×3；下排皮革 ×3。
- 同一種飾品只能裝一個。變身後也有效，死亡不會掉。
- 如果形態本身就有同樣的效果（例如蝙蝠的夜視），以形態為準，不會疊加。
# 十三種飾品
大多數是「中間一個材料、上下左右四個另一種材料」的十字形配方。
- 羽毛護符：免疫摔落傷害。羽毛 ×4＋中間金錠。
- 夜視護符：持續夜視。金錠 ×4＋中間金胡蘿蔔。
- 鰓之護符：水下呼吸。海晶碎片 ×4＋中間鸚鵡螺殼。
- 技能護符：變身技能冷卻 −30%。金錠 ×4＋中間終界之眼。
- 抗火戒指：免疫火焰與岩漿。烈焰粉 ×4＋中間熔岩膏。
- 疾行靴扣：移動速度 +15%。糖 ×4＋中間金錠。
- 彈簧鞋墊：跳躍力 +25%。黏液球 ×4＋中間活塞。
- 再生護符：每 3 秒回 1 點生命。金錠 ×4＋中間惡魂之淚。
- 磁鐵：5 格內的掉落物飛向你。上中排兩側各一個鐵錠（共 4 個，中間空），下排紅石、金錠、紅石。
- 防爆護符：爆炸傷害減半。黑曜石 ×4＋中間火藥。
- 荊棘戒指：被近戰攻擊時反彈 30% 傷害（至少 1 點）。仙人掌 ×4＋中間金錠。
- 狩獵護符：擊殺生物時 50% 機率掉落物多掉一份（對玩家無效）。骨頭 ×4＋中間兔子腳。
- 終局護符：變身技能沒有冷卻、威力 ×1.5，而且變身時生命上限不會低於人類。要打贏真・形態之王拿形態核心（第十五章）。
# 搭配建議
- 礦世界探索：夜視護符＋磁鐵＋羽毛護符。
- 打 Boss：防爆護符、抗火戒指、再生護符、疾行靴扣。
- 變身流派：技能護符，之後換成終局護符。""",
     """# Trinket slots
- Press K for your trinket slots: 3 to start.
- Each trinket bag you carry anywhere (inventory, hotbar or offhand) adds a slot; they stack, up to 13 slots.
- Trinket bag recipe: top string, iron ingot, string; middle 3 leather; bottom 3 leather.
- You can wear only one of each trinket. They work while transformed and stay with you when you die.
- If your form already has the same effect (such as a bat's night vision), the form wins and they do not stack.
# The thirteen trinkets
Most are a cross: one item in the middle with four of another above, below and to the sides.
- Feather charm: no fall damage. 4 feathers + gold ingot in the middle.
- Night vision charm: permanent night vision. 4 gold ingots + golden carrot.
- Gills charm: water breathing. 4 prismarine shards + nautilus shell.
- Skill charm: shapeshift skill cooldown -30%. 4 gold ingots + eye of ender.
- Fire ring: immune to fire and lava. 4 blaze powder + magma cream.
- Swift buckle: +15% speed. 4 sugar + gold ingot.
- Spring insole: +25% jump. 4 slimeballs + piston.
- Regeneration charm: 1 health every 3 seconds. 4 gold ingots + ghast tear.
- Magnet: drops within 5 blocks fly to you. Iron ingots on both sides of the top and middle rows (4, centre empty), bottom redstone, gold ingot, redstone.
- Blast ward: half damage from explosions. 4 obsidian + gunpowder.
- Thorns ring: reflects 30% of melee damage (at least 1). 4 cactus + gold ingot.
- Hunter charm: 50% chance of double loot from kills (not players). 4 bones + rabbit's foot.
- Master's charm: no skill cooldown, skill power ×1.5, and transforming never lowers your max health below a human's. Needs the form core from the True Form King (chapter 15).
# Suggested sets
- Mine world digging: night vision charm, magnet, feather charm.
- Boss fights: blast ward, fire ring, regeneration charm, swift buckle.
- Shapeshifting: the skill charm, later the master's charm.""",
     ["ch6/trinket", "ch6/trinket_bag"]),

    ("minecraft:anvil", "鐵砧強化", "Anvil upgrades",
     """# 盔甲強化
- 在鐵砧左欄放盔甲、右欄放礦物，每個礦物 +1 級，不花經驗。一次放多個就一次升多級，只扣實際用掉的。
- 粗礦、錠、寶石都算；煤炭只認煤，不認木炭。
- 每件盔甲最多 10 級，每種礦物最多 4 級。已經有 6 級以上時，之後每級要 2 個礦物。
- 盔甲有損壞、右欄剛好是修理材料時，會照原版修理，不會強化。
- 屬性寫在盔甲上，提示框會顯示，另有一行「礦物強化：x / 10」。
# 礦物對應的屬性（每級）
- 煤炭：擊退抗性 +0.05。
- 銅：護甲值 +0.5。
- 鐵：護甲韌性 +0.5。
- 金：幸運 +0.5。
- 紅石：移動速度 +2%。
- 青金石：水下氧氣 +0.5。
- 鑽石：最大生命 +1（半顆心）。
- 綠寶石：近戰傷害 +0.5，而且每級讓變身技能威力 +5%（四件全滿最多 +80%）。
- 技能威力影響骷髏的箭速、苦力怕爆炸半徑、惡魂火球、終界使者傳送距離、喚魔者尖牙數量。
# 弓強化
- 一樣在鐵砧：左欄弓、右欄材料，每個 +1 級，不花經驗。每把弓最多 8 級；只支援弓，不支援弩。
- 紅石（最多 3 級）：拉弓速度每級 +25%，3 級是 1.75 倍。
- 終界珍珠（1 級）：箭直線飛行不下墜，5 秒沒打中就消失。
- 烈焰粉（最多 3 級）：命中點燃 3／6／9 秒。
- 黏液球（最多 3 級）：命中給緩速 I～III，3／6／9 秒。
- 火藥（最多 3 級）：命中生物時爆炸（威力 1.5／2.0／2.5），不破壞方塊，但靠太近自己也會被炸到。
- 每支箭的命中效果只觸發一次，穿透箭只對第一個目標有效。
- 變成骷髏按 R 射的箭，會繼承手上強化弓的效果（拉弓速度除外）。""",
     """# Armour upgrades
- Put armour in the anvil's left slot and an ore in the right: each ore adds a level, with no experience cost. Put in several to gain several levels; only what is used is taken.
- Raw ore, ingots and gems all count; coal means coal, not charcoal.
- Each piece takes up to 10 levels in total and up to 4 per ore. From the 7th level on, each level needs 2 ores.
- A damaged piece with its repair material on the right is repaired the vanilla way instead.
- The stats are written on the armour and shown in the tooltip, with a "Mineral upgrades: x / 10" line.
# What each ore gives (per level)
- Coal: knockback resistance +0.05.
- Copper: armour +0.5.
- Iron: armour toughness +0.5.
- Gold: luck +0.5.
- Redstone: speed +2%.
- Lapis: oxygen bonus +0.5.
- Diamond: max health +1 (half a heart).
- Emerald: melee damage +0.5, and +5% shapeshift skill power per level (up to +80% with four full pieces).
- Skill power affects skeleton arrow speed, creeper blast radius, ghast fireballs, enderman teleport range and evoker fang count.
# Bow upgrades
- Also in the anvil: bow on the left, material on the right, one level each, no experience. Up to 8 levels per bow; bows only, not crossbows.
- Redstone (up to 3): +25% draw speed per level, 1.75 times at level 3.
- Ender pearl (1): arrows fly straight without dropping and vanish after 5 seconds without a hit.
- Blaze powder (up to 3): sets targets on fire for 3/6/9 seconds.
- Slimeball (up to 3): Slowness I-III for 3/6/9 seconds.
- Gunpowder (up to 3): explodes on hitting a mob (power 1.5/2.0/2.5). It never breaks blocks but can hit you if you are close.
- Each arrow's on-hit effect fires once; a piercing arrow only affects its first target.
- Arrows from a skeleton form's R skill take the upgrades of the bow in your hand (except draw speed).""",
     ["ch6/armor_upgrade", "ch6/bow_upgrade"]),

    ("combat:form_altar", "形態之王", "The Form King",
     """# 形態之王是什麼
整合包的最終 Boss：牠會依序變成各種形態，用那個形態的技能攻擊你。是「收集形態」的畢業考。
# 準備
- 擊殺凋零和終界龍，取得一顆下界之星和一瓶龍息（龍息要用玻璃瓶在龍的吐息裡裝）。
- 解鎖所有一般形態（34 種）。稀有形態不用收。
- 做形態祭壇：上排黑曜石、終界之眼、黑曜石；中排黑曜石、鑽石、黑曜石；下排黑曜石 ×3。
- 祭壇要放在主世界，周圍半徑 32 格是戰場，選一塊平坦開闊的地方。
# 召喚
- 背包裡帶著下界之星和龍息，右鍵祭壇。材料在 Boss 出現時才會消耗。
- 條件不足時會提示缺什麼，例如目前解鎖了幾種一般形態。
- 打贏後祭壇要冷卻 30 分鐘才能再召喚。
# 戰鬥
- 血量 600，多人時每多一位 +50%（最多算 4 人）。畫面上方的血條會顯示名稱和目前的形態。
- 只有玩家造成的傷害有效（含箭、荊棘反彈、玩家引起的爆炸）；火、岩漿、摔落和牠自己的爆炸傷不到牠。單次傷害最多扣 5%。
- 每次換形態後 3 秒內，牠受到的傷害 +25%，抓準時機輸出。
- 階段一：骷髏（射箭）、烈焰人（小火球）、微風使者（風彈），每 20 秒換一次。多移動、找掩體。
- 階段二：喚魔者（一排尖牙）、終界使者（傳送到你身後，出現前 0.5 秒有粒子預警）、蜘蛛（撲擊），每 15 秒換一次。
- 階段三：惡魂（大火球）、苦力怕、快速烈焰人，每 10 秒換一次。苦力怕形態會發出引信聲並膨脹，爆炸範圍很大；爆炸後牠虛弱 5 秒（受傷 +50%），是最大的輸出機會。
- 牠會走動：骷髏和喚魔者與你保持距離並左右橫移，蜘蛛走近再撲，苦力怕點著引信朝你衝，烈焰人、微風使者和惡魂在你頭上繞圈，會避開牆，被卡住時會重新出現在你附近。
- 階段二、三的形態還會借用另一個形態的技能（例如喚魔者會同時射箭、惡魂會同時召尖牙），不過間隔比本技能長。
- 戰鬥不會破壞方塊，爆炸不傷地形，火球不會點火。
# 輸了怎麼辦
- 戰場內玩家全部倒下超過 3 秒，或所有人離開祭壇 40 格超過 10 秒，就算失敗。
- 失敗時 Boss 消失，下界之星和龍息會掉回祭壇上，可以再試。
- 伺服器關閉時進行中的戰鬥也算失敗並退還材料。
# 獎勵
- 每位打過牠的玩家各得 10～20 個形態碎片和 500 經驗，直接放進背包。
- 形態印記：8 個碎片＋終界之眼（隨意擺）。蹲下使用切換要解鎖的稀有形態（提示框會顯示目標），直接使用就解鎖並消耗印記。
- 形態之種：9 個碎片（隨意擺），用來召喚真・形態之王。
# 真・形態之王
- 解鎖全部 60 種形態（含稀有），帶著形態之種右鍵祭壇。只消耗形態之種，不需要下界之星和龍息。
- 血量 2 倍（1200）、技能和換形態更快、箭與近戰傷害 1.5 倍、苦力怕爆炸 1.5 倍。
- 打贏後除了碎片，還會得到 1 個形態核心和 1500 經驗。
- 終局護符：上排終界之眼；中排金錠、形態核心、金錠；下排終界之眼。
# 推薦裝備
- 防爆護符（惡魂、苦力怕）、抗火戒指（烈焰人、惡魂）、荊棘戒指（終界使者突襲）。
- 疾行靴扣、彈簧鞋墊躲尖牙和火球；再生護符撐長期戰。
- 鑽石強化加生命撐過爆炸；強化弓遠距離輸出（爆裂箭也受單次傷害上限限制）。""",
     """# What it is
The modpack's final boss: it cycles through forms and attacks with each form's skill. It is the graduation exam for collecting forms.
# Getting ready
- Kill the Wither and the Ender Dragon for a nether star and a dragon's breath (bottle the dragon's breath attack with a glass bottle).
- Unlock every common form (34). Rare forms are not needed.
- Craft a form altar: top obsidian, eye of ender, obsidian; middle obsidian, diamond, obsidian; bottom 3 obsidian.
- Place the altar in the overworld; the arena is 32 blocks around it, so pick flat open ground.
# Summoning
- Carry the nether star and the dragon's breath and right-click the altar. They are only used up when the boss appears.
- If you are not ready, it tells you what is missing, such as how many common forms you have.
- After a win the altar needs 30 minutes before the next summon.
# The fight
- 600 health, +50% for each extra player (up to 4 counted). The boss bar shows its name and current form.
- Only damage from players counts (arrows, thorns and explosions you cause included); fire, lava, falling and its own explosions do nothing. One hit takes at most 5%.
- For 3 seconds after each form change it takes 25% more damage: time your attacks.
- Phase one: skeleton (arrows), blaze (small fireballs), breeze (wind charges), changing every 20 seconds. Keep moving and use cover.
- Phase two: evoker (a line of fangs), enderman (teleports behind you, with particles 0.5 seconds before), spider (pounces), every 15 seconds.
- Phase three: ghast (fireballs), creeper, fast blaze, every 10 seconds. The creeper hisses and swells and its blast is huge; afterwards the boss is weakened for 5 seconds (+50% damage taken), the best window of the fight.
- It moves: skeleton and evoker keep their distance and strafe, the spider walks in and pounces, the creeper charges you with its fuse lit, and the blaze, breeze and ghast circle above you, steering around walls; one that gets stuck appears again near you.
- In phases two and three each form also borrows another form's skill (the evoker shoots arrows too, the ghast raises fangs), on a longer interval than its own skill.
- The fight never breaks blocks: explosions spare the ground and fireballs light nothing.
# If you lose
- If every player in the arena is down for 3 seconds, or everyone is more than 40 blocks from the altar for 10 seconds, the fight is lost.
- The boss vanishes and the nether star and dragon's breath drop back on the altar, so you can try again.
- A fight running when the server shuts down also counts as lost and refunds the offering.
# Rewards
- Every player who hurt it gets 10-20 form shards and 500 experience, straight into the inventory.
- Form mark: 8 shards + an eye of ender (any layout). Sneak-use it to choose which rare form it unlocks (the tooltip shows the target); use it normally to unlock that form and use up the mark.
- Form seed: 9 shards (any layout), which summons the True Form King.
# The True Form King
- With all 60 forms unlocked (rare ones too), right-click the altar holding a form seed. Only the seed is used: no nether star or dragon's breath.
- Double health (1200), faster skills and form changes, 1.5 times arrow and melee damage, 1.5 times creeper blasts.
- Winning gives the shards plus a form core and 1500 experience.
- Master's charm: top eye of ender; middle gold ingot, form core, gold ingot; bottom eye of ender.
# Recommended gear
- Blast ward (ghast, creeper), fire ring (blaze, ghast), thorns ring (enderman ambushes).
- Swift buckle and spring insole to dodge fangs and fireballs; regeneration charm for the long fight.
- Diamond armour upgrades for health to survive blasts; an upgraded bow for range (explosive arrows are capped per hit too).""",
     ["ch6/vanilla_bosses", "ch6/form_king", "ch6/form_seed", "ch6/master_charm"]),

    ("minecraft:diamond_sword", "修仙", "Cultivation",
     """# 修仙是什麼
變身是變成別的生物，修仙是讓自己變強：修煉、渡雷劫、突破境界，再學會新招式。
# 開始
- 按 H 打開修仙介面，左邊選一條路線。目前開放法修、劍修、丹修、煉魂和體修，隨時可以轉修。魔修要靠血祭壇入魔，不能回頭。法修、丹修、煉魂、體修和魔修的玩法見後面五章。
- 每條路線的境界分開保存。
- 畫面左下角的木牌顯示目前的境界、修為條和已學會的招式，每格一個圖示，右下角是按鍵。開啟中的招式亮青光，輪盤選定的那招有金框。按下招式時，名稱會在木牌上方出現 2 秒。
- H 畫面的「招式」頁列出這條路線的全部招式：滑鼠指著圖示就能看怎麼用、效果和學會條件，還沒學會的是暗的。
# 練劍
- 拿著劍打中生物：修為和劍意各加 3＋對方最大生命÷5，越強的敵人漲越多。殭屍 7，鐵巨人 23。
- 對空揮劍也會各漲 1，在家就能練。對空揮要等攻擊蓄滿，連點沒有用。
- 飛劍和劍域自己打中敵人，漲四分之一。
- 修為滿了就停在大圓滿，要渡劫才能繼續；劍意沒有上限。
# 境界
每個境界的加成（取代前一個境界的）與所需修為：
- 練氣：生命 +2、攻擊力 +1，修為 500。
- 築基：生命 +10、攻擊力 +3，修為 1500。
- 金丹：生命 +20、攻擊力 +6，修為 4000。
- 元嬰：生命 +40、攻擊力 +12，修為 10000。
- 化神：生命 +80、攻擊力 +24，修為 25000。目前的最高境界。
- 變身時境界加成仍然有效。
# 渡劫
- 按 J 或介面上的按鈕開始，不會突然被劈。畫面上方會顯示剩餘幾道天雷。
- 劫雲聚集 3 秒後，地面出現光圈，接著天雷落在光圈裡。離開光圈就躲得掉；每三道會有一道瞄準你前進的方向。
- 任何時候都能渡劫，但修為越高天雷越弱：前期 200%、中期（三成修為）150%、後期（六成）100%、大圓滿 60%。
- 突破到築基 3 道（每道 8 傷害）、金丹 6 道（10）、元嬰 9 道（14）、化神 18 道（20），越後面落得越快。
- 揮劍劈雷：天雷落下前半秒內揮劍，就能把它劈開，完全不受傷。拿著劍就行，每條路線都能用。
- 揮拳碎雷：天雷落下前半秒內空手揮拳，傷害減半。每條路線都能用。
- 法修的石牆也能擋下一道天雷。
- 丹爐幫你承受一部分：背包裡、4 格內放著的、或本命的都算，每一品 -10%。渡劫丹再讓每道雷減弱，每一品 -8%。每條路線都能用。
- 盔甲、不死圖騰照樣有用。天雷不會破壞方塊，也不會點火。
- 被劈死照一般死亡處理，境界和修為都不會退，可以再試。
- 成功後突破到下一個境界，並補滿血。
# 劍意四層
- 劍氣（200）：蓄滿力揮劍就射出一道劍氣，飛 20 格，穿透路上的生物，傷害和這把劍一樣，附魔也算。
- 御劍（1000）：按 Z 踩著劍飛行，速度是創造模式的 2 倍，不限時間。再按一次、落地或連按兩下跳躍就結束；從高處跳下來不會受傷。飛行時自動切成第三人稱，結束後恢復；想換視角可以按 F5。
- 萬劍訣（4000）：按 X 放出 6 把飛劍（每升一個境界多 2 把），自動追擊 16 格內的怪物，每下是劍的一半傷害。再按一次收回。
- 劍域（12000）：按 C 展開半徑 8 格的領域，裡面的怪物每半秒被斬一次，每下是劍的一半傷害。再按一次收回。
# 本命飛劍
- 練氣就能煉：按 H 點「本命飛劍」，放一把劍進去就完成，附魔和名字都保留。劍收在體內，不佔物品欄、死亡不掉、不會耗損，手上可以繼續拿別的東西。
- 隨時可以取出來，養成會留在劍上，放回去接著養。轉修別的路線時不能用，但還是能取出；魔修的分身走劍修時和本尊共用同一把。
- 御物：按住 N，飛劍一直追著準星飛，沿路斬敵；放開就飛回來，回程也會傷敵。練氣時最遠 24 格，打中就彈開。
- 穿雲（築基）：最遠 64 格、速度兩倍，直接穿過整排敵人。
- 護主（金丹）：飛劍浮在背後，打掉敵人射到 3 格內的箭和火球；有敵人打傷你就飛出去刺一下。不擋近戰、爆炸、妖獸的衝撞和天雷。正在御物時沒有護主。可以在飛劍畫面關掉。
- 人劍合一（元嬰）：點一下 M，化成劍光衝到飛劍的位置；劍在身邊時往準星方向衝 24 格。沿路的敵人受 150% 傷害，途中不受傷，落地也不會摔傷，被擋住就停在路上站得下的地方。按住 N 把劍甩遠再點 M，就能一路衝過去。
- 一劍開天（化神）：按住 M，飛劍升上天空變成巨劍，準星下方有蓄力條；約 1 秒後變成金色，放開就劈出 32 格長、5 格寬的一道，造成 500% 傷害，不破壞方塊。太早放開算人劍合一；蓄力時打開畫面、死亡或變身就取消。
- 劍靈（元嬰）：飛劍有了自己的個性，要開著護主才看得到。16 格內有敵人盯上你，劍尖會指著牠，隔著牆也會；每個敵人的第一下近戰會被它擋下並震退（同時刺牠一下），牠停手 10 秒後又算第一下。爆炸、火焰和妖獸的招式不擋。閒著時會繞著你飛、擦過水面，你換上別的劍還會湊過來看。
- 內丹：飛劍畫面右上角可以嵌一顆妖獸內丹，隨時能換，換下來的退回背包。強弱和法寶嵌丹一樣（一到五階）：金 傷害 +10／15／20／30／40%、木 回復造成傷害的 5／8／12／16／20%、水 緩速 II 2～4 秒、火 點燃 3～8 秒、土 定住 0.5～1.5 秒（Boss 與妖王除外）。劍身與光尾會染上那種顏色，劍靈的性情也跟著變：金沉穩、木活潑、水慢悠悠、火急躁、土幾乎不動。
- 內丹記在劍上，取出再放回還在。吞掉嵌了內丹的劍時，那顆內丹會退回背包。
- 不會誤傷：沿路只傷敵人。要打動物或村民，準星要停在牠身上一下子。自己的寵物和靈獸永遠打不到。
- 每下傷害是（劍的攻擊力＋境界攻擊力）× 劍意倍率，再算附魔。劍意 0 是 ×1、200 是 ×1.25、1000 是 ×1.5、4000 是 ×2、12000 是 ×3，之後每多 12000 再 +0.5，沒有上限，中間照比例算。手上的劍和劍氣不吃這個倍率。
- 飛劍打死的敵人會套用飛劍上的搶奪，不看手上拿什麼。
- 吞劍：在飛劍畫面放進另一把劍，按「吞劍」。沒有的附魔學起來，等級較高的取高的，同級就升一級，最高到原版上限；鋒利、不死剋星、節肢剋星可以同時擁有，詛咒不會學。吞到攻擊力更高的劍，材質和外觀也跟著換。
- 飛劍有五種外形，看吞過幾把：凡鐵（0）、開鋒（3）、生紋（10）、通靈（25）、仙劍（50）。劍身的顏色跟著材質，光暈、拖尾和環繞的小劍影也一階一階加上去。
- 飛劍在背後時收在劍鞘裡，露出一小截劍身；飛出去或踩在腳下時，空劍鞘留在背上。收在背上時會縮小一些，免得擋住人。背包裡的圖示還是原本那把劍。
- 第一人稱時，背後的飛劍和靠近自己的光暈不會畫出來，免得擋住視野；按 F5 就看得到。
- 有本命飛劍時，御劍踩的就是它，手上不用拿劍，還可以一邊飛一邊御物。
- 有本命飛劍時，萬劍訣和劍域的劍都是它的分身：外形、附魔、內丹和劍意倍率都跟著它，每下是它的一半傷害，手上也不用拿劍。
# 神識
- 點一下左 Alt，淡青色的水波從身上散開，1.5 秒掃到最遠處，穿過牆和地面。掃到的東西隔牆發光 10 秒，只有你看得到。有山河圖時也會標在地圖上。
- 每條路線都能用，沒有冷卻和消耗，再按就重新掃。按住不放只算一次。變身時不能用。
- 練氣：32 格。敵人（紅）、其他生物（淡藍）、掉落物、寶箱和木桶（金）。隱形的敵人也看得到。
- 築基：48 格。多了靈石礦、鑽石礦、遠古遺骸（青），靈植和靈草（綠）。
- 金丹：64 格。還沒打通的洞穴會畫進洞穴地圖，之後一直留著（要有山河圖）。
- 元嬰：96 格。敵人頭上寫出生命和正在盯著誰，盯著你的是橘色。
- 化神：128 格。可以遠觀。
- 丹修看品級：一品算練氣，二、三品築基，四、五品金丹，六、七品元嬰，八、九品化神。煉魂的範圍再加一半。魔修的本尊和分身各看自己的境界。
- 遠觀（要有山河圖）：在大地圖去過的地方點右鍵選「神識探查」，那裡 5×5 個區塊會更新成現在的樣子，並標出生物，指著圖示可以看名字。大地圖開著就每秒更新，關掉就停。只能看同一個世界，不能看別人的洞天，也不能從外面看秘境。
- 沒有玩家在附近的地方，時間是停住的，所以遠觀看到的是最後有人在時的樣子。
- 按 H 點「神識」可以選要掃哪幾類，設定會記住。
- 煉魂的範圍雖然更大，但 128 格外的怪物、96 格外的掉落物掃不到。視野距離以外的地方也掃不到。
- 按住 Shift 時點左 Alt，Windows 會切換輸入法。會困擾的話，在選項的按鍵設定換一個鍵。
# 使用提醒
- 沒有本命飛劍時，發動御劍、萬劍訣和劍域手上要有劍；飛劍和劍域發動後可以換拿別的東西，例如一邊挖礦一邊讓飛劍打怪。
- 飛劍和劍域只打怪物和正在攻擊你的生物，不會主動打終界使者、殭屍豬布林、動物、寵物和城市居民。
- 劍氣會打中路上所有的生物（自己的寵物除外），在城市和牧場裡揮劍要小心。
- 變身時不能用招式，變身會收回正在用的招式。""",
     """# What it is
Shapeshifting turns you into something else; cultivation makes you stronger yourself: train, survive a lightning tribulation, break through to the next realm and learn new moves.
# Getting started
- Press H to open the cultivation screen and pick a path on the left. Spell, Sword, Alchemy, Soul and Body are open now and you can switch at any time. The demonic path starts at a blood altar and has no way back. The next five chapters cover the spell, alchemy, soul, body and demonic paths.
- Every path keeps its own realm.
- The wooden plaque at the bottom left shows your realm, a progress bar and the arts you have learned, one sign each with its key in the corner. An art that is on glows cyan, and the one picked on the wheel has a golden frame. Press an art and its name shows above the plaque for 2 seconds.
- The Arts page of the H screen lists every art of your path: point at a sign to read how to use it, what it does and what it takes to learn it. Arts you have not learned yet are dark.
# Training
- Hitting a creature with a sword gives cultivation and sword intent: 3 + its max health / 5 each, so stronger enemies teach more. A zombie gives 7, an iron golem 23.
- Swinging at air gives 1 of each, so you can train at home. Air swings only count once the attack is charged; mashing does nothing.
- Flying swords and the domain teach a quarter of that when they hit by themselves.
- Cultivation stops at the peak of a realm until you face a tribulation; sword intent has no limit.
# Realms
Each realm's bonus (it replaces the one before) and the cultivation it takes:
- Qi Condensation: health +2, attack +1; 500 cultivation.
- Foundation: health +10, attack +3; 1500 cultivation.
- Golden Core: health +20, attack +6; 4000 cultivation.
- Nascent Soul: health +40, attack +12; 10000 cultivation.
- Deity: health +80, attack +24; 25000 cultivation. The highest realm for now.
- The bonuses stay while shapeshifted.
# Tribulations
- Press J or the button on the screen to start; lightning never comes by surprise. The bar at the top shows how many strikes are left.
- After 3 seconds of gathering clouds a ring appears on the ground, then lightning strikes inside it. Step out to dodge; every third strike aims where you are heading.
- You may try at any time, but the more cultivation, the weaker the lightning: 200% early, 150% in the middle stage (30% cultivation), 100% late (60%), 60% at the peak.
- Foundation takes 3 strikes (8 damage each), Golden Core 6 (10), Nascent Soul 9 (14) and Deity 18 (20); later ones come faster.
- Cut the lightning: swing a sword within half a second before the strike and it does nothing at all. Any sword will do, on any path.
- Break the lightning: swing an empty hand within the same half second and it does half the damage, on any path.
- A stone wall from the spell path takes one strike as well.
- A cauldron takes part of every strike: carried, standing within 4 blocks, or bound; -10% per grade. A tribulation pill swallowed beforehand takes off another 8% per grade. Both work on every path.
- Armour and totems of undying work as usual. The lightning breaks no blocks and lights no fire.
- Dying is an ordinary death; you keep your realm and cultivation and can try again.
- Success takes you to the next realm and heals you fully.
# The four layers of sword intent
- Sword Qi (200): a fully charged swing sends out a crescent that flies 20 blocks and cuts through every creature in its way with the sword's own damage and enchantments.
- Sword Flight (1000): press Z to fly on your sword at twice creative speed, with no time limit. Press it again, land or double-tap jump to stop; stepping off high up does not hurt. The view switches to third person in flight and back afterwards; F5 still changes it.
- Myriad Swords (4000): press X to release 6 flying swords (2 more per realm) that chase monsters within 16 blocks, each hit doing half the sword's damage. Press again to call them back.
- Sword Domain (12000): press C to open a domain with a radius of 8 blocks; monsters inside are cut every half second for half the sword's damage. Press again to close it.
# The native sword
- Open to everyone on the sword path: press H, click Native Sword and put a sword in. It keeps its enchantments and name, stays in your body, takes no slot, is not dropped on death and never wears out. Your hands stay free for other things.
- Take it out whenever you like; what it has grown into stays on the sword. On other paths it cannot be used, only taken out. A demon's avatar on the sword path shares it with the main body.
- Steering: hold N and the sword flies wherever the crosshair points, cutting enemies on its way; let go and it returns, cutting again. In Qi Condensation it reaches 24 blocks and bounces off what it hits.
- Piercing (Foundation): 64 blocks, twice as fast, and straight through a whole row of enemies.
- Guard (Golden Core): it floats at your back, knocks down arrows and fireballs from enemies within 3 blocks, and stabs whoever hurts you once. It does not stop melee, explosions, the charges of beasts or tribulation lightning, and it cannot guard while you steer it. The sword's screen switches it off.
- One With the Sword (Nascent Soul): tap M to dash to where the sword is, or 24 blocks ahead when it is at your side. Enemies on the way take 150% damage, nothing hurts you meanwhile, landing does not either, and you stop at the last place with room for you. Hold N to throw the sword far ahead, then tap M to follow it.
- Sky-Splitting Sword (Deity): hold M and the sword rises as a giant, with a meter under the crosshair. After about a second it turns gold: let go to strike 32 blocks far and 5 wide for 500% damage. No block breaks. Let go too early and it is the dash; a screen, death or another form calls it off.
- Sword spirit (Nascent Soul): the sword has a mind of its own, as long as it guards. When an enemy within 16 blocks is after you the tip points at it, even through walls. The first melee blow of every foe is stopped, paid back with a stab and answered with a shove; after 10 quiet seconds a foe counts as new. Explosions, fire and the moves of beasts get through. When it is bored it circles you, skims over water, or has a look at another sword in your hand.
- Core: the slot at the top right of its screen takes one inner core of a beast. Swap it whenever you like; the old one comes back. It is as strong as in a treasure (grades 1 to 5): metal +10/15/20/30/40% damage, wood heals you by 5/8/12/16/20% of the damage, water Slowness II for 2 to 4 s, fire burns for 3 to 8 s, earth holds for 0.5 to 1.5 s (not bosses or beast kings). Blade and tail take its colour, and the spirit its temper: metal steady, wood lively, water unhurried, fire restless, earth hardly moves.
- The core stays in the sword when you take it out. When a sword with a core is devoured, that core comes back to you.
- No accidents: on its way it only cuts enemies. To hit an animal or a villager, rest the crosshair on it for a moment. Your own pets are never hit.
- Each hit does (sword attack + realm attack) x intent, then enchantments. Intent 0 gives x1, 200 x1.25, 1000 x1.5, 4000 x2, 12000 x3 and every further 12000 another 0.5 without limit, evenly in between. The sword in your hand and sword qi do not get this.
- Looting on the native sword counts for what it kills, whatever you hold.
- Devouring: put another sword into its screen and press Devour. New enchantments are learned, higher levels taken over, and equal levels go up by one to the usual limit. Sharpness, Smite and Bane of Arthropods can go together; curses are not learned. A stronger sword also passes on its material and look.
- It has five shapes, by the swords it has devoured: Mortal Iron (0), Edged (3), Patterned (10), Awakened (25) and Immortal (50). The blade keeps the colour of its material, and glow, tail and small circling swords are added step by step.
- At your back it rests in a scabbard with a hand of the blade showing. While it flies or carries you the empty scabbard stays on your back. There it is a little smaller, so that it does not hide you. In the inventory it still looks like the sword it was.
- In first person the sword at your back and the glow close to you are not drawn, so they cannot block the view; press F5 to see them.
- With a native sword, sword flight uses it and needs nothing in your hand, and you can steer it while you fly.
- With a native sword, myriad swords and the domain are images of it: they share its look, enchantments, core and intent, each hit does half of its damage, and your hand can be empty.
# Spirit sense
- Tap Left Alt and a pale wave spreads from you, through walls and ground, reaching its end in 1.5 seconds. Whatever it touches glows through walls for 10 seconds, for your eyes only. With the atlas it is on the map as well.
- Every path has it. No cooldown, no cost; press again to look again. Holding the key counts once. It does not work while shapeshifted.
- Qi Condensation: 32 blocks. Enemies (red), other creatures (pale blue), dropped items, chests and barrels (gold). Invisible enemies too.
- Foundation: 48 blocks. Also spirit stone ore, diamond ore and ancient debris (cyan), spirit plants and herbs (green).
- Golden Core: 64 blocks. Caves you have not reached yet are drawn on the cave map and stay there (needs the atlas).
- Nascent Soul: 96 blocks. Enemies show their health and whom they are after; those after you are orange.
- Deity: 128 blocks, and far sight.
- Alchemists go by grade: the first counts as Qi Condensation, 2 and 3 as Foundation, 4 and 5 as Golden Core, 6 and 7 as Nascent Soul, 8 and 9 as Deity. Soul cultivators reach half as far again. A demon and its avatar each go by their own realm.
- Far sight (needs the atlas): right-click a place you have been to on the large map and choose Look with the spirit sense. The 5x5 chunks there are drawn as they are now, with every creature; point at an icon for its name. It is renewed every second while the large map is open. Only in the same world, never into the grotto of somebody else, and not into a secret realm from outside.
- Where no player is near, time stands still: far sight shows such a place as it was when somebody was last there.
- Press H and click Spirit Sense to choose what to look for. This is remembered.
- Even for soul cultivators, monsters beyond 128 blocks and items beyond 96 are out of reach, and so is everything beyond your render distance.
- Tapping Left Alt while holding Shift makes Windows switch the keyboard language. If that bothers you, choose another key in the controls.
# Good to know
- Without a native sword you need a sword in hand to start sword flight, myriad swords or the domain. Once flying swords or the domain are out you can hold something else, such as a pickaxe, and mine while they fight.
- They only attack monsters and whatever is attacking you: never endermen, zombified piglins, animals, pets or city residents unprovoked.
- Sword qi cuts every creature in its way except your pets, so mind your swings in cities and pastures.
- Arts do not work while shapeshifted, and transforming ends the running ones.""",
     ["ch7/spirit_sense", "ch7/ten_enemies", "ch7/first_path", "ch7/sword_qi", "ch7/sword_flight", "ch7/sword_domain", "ch7/native_sword", "ch7/sword_steering", "ch7/sword_devour", "ch7/five_in_a_row", "ch7/sword_guard", "ch7/sword_core", "ch7/sword_spirit", "ch7/sword_unity", "ch7/sword_cleave", "ch7/boundless_intent", "ch7/foundation", "ch7/golden_core", "ch7/nascent_soul", "ch7/deity"]),

    ("minecraft:amethyst_shard", "法修", "Spell Path",
     """# 法修是什麼
吸收天地靈氣，施展五行法術。按 H 選「法修」，隨時可以和劍修互換，兩邊的境界分開保存。
# 打坐
- 按 B 坐下，再按一次或蹲下就站起來。每秒漲修為：練氣 5、築基 8、金丹 12、元嬰 20、化神 35。
- 同時每秒吸收 1 點靈氣，屬性看環境：森林是木、水裡和海邊是水、地獄是火、地底是金，平原、沙漠和其他地方是土。礦世界也算：礦洞是金，繁茂洞穴是木。
- 靈脈：雪山、石峰的山頂，以及礦世界的晶洞，修為和靈氣都雙倍。
- 某個屬性吸滿 120（打坐兩分鐘），金丹後就會該屬性的法術。
- 手上拿著靈石打坐，每 2 秒自動吸收一顆，修為多漲一截，數值見「陣法」的靈石。
# 各境界的能力
- 練氣：輕功，空中再按一次跳躍可以二段跳。
- 築基：御劍，以及靈氣護體，受到的傷害 -20%；金丹 -30%、元嬰 -40%、化神 -50%。
- 金丹：五行法術。
- 元嬰：五行組合技，以及元嬰出竅。
- 化神：法天象地。
# 御劍
- 築基後，手上拿著劍按 M 就能踩劍飛行，不需要劍意。速度是創造模式的 2 倍，不限時間；再按一次、落地或連按兩下跳躍就結束，落地不受傷。
- 起飛後可以換拿別的東西，也可以邊飛邊施法。
- 飛行時自動切成第三人稱，結束後恢復；想換視角可以按 F5。
# 選法術與施法
- 按住 Z 打開五行輪盤，滑鼠滑到一個屬性，放開就選好。
- 元嬰後，依序滑過兩個屬性就是組合技；滑回第一個就變回單招。
- 按 X 施放。沒有消耗，也沒有冷卻。
- 法術傷害：金丹 10、元嬰 18、化神 32，下面的百分比以這個為準。
# 五行法術
- 金・金針：射出七根金針，穿透敵人，每根 50%。
- 木・纏藤：纏住準星附近的敵人 4 秒，60% 傷害，並治療自己。
- 水・水浪：把前方的敵人推開，60% 傷害，並滅火。
- 火・火球：爆炸範圍 3 格，150% 傷害並點燃，不破壞方塊。
- 土・石牆：升起 5×3 的石牆，15 秒後崩解。渡劫時站在牆邊，它會替你擋下一道天雷然後碎掉。
# 組合技
- 金＋木・飛葉刃：葉刃繞著你轉 8 秒，切割靠近的敵人。
- 金＋水・寒冰槍：160% 傷害，凍住敵人 4 秒。
- 金＋火・熔金雨：燒紅的金屬落在準星周圍，持續燃燒。
- 金＋土・地刺：前方竄出一排尖刺，140% 傷害並頂飛敵人。
- 木＋水・治療雨：跟著你下 8 秒，你和身邊的夥伴都會回血。
- 木＋火・火鳳凰：追著敵人飛，沿路點燃。
- 木＋土・樹人：召喚樹人助戰一分鐘，最多三隻。
- 水＋火・蒸氣爆：把自己彈上高空並震開敵人，落地不受傷。
- 水＋土・沼澤：把準星處變成泥沼 8 秒，敵人走不動。
- 火＋土・隕石：300% 傷害，範圍 5.5 格，不留坑。
# 元嬰出竅
按 C 讓靈魂離開身體，可以穿牆飛行探路，但不能碰任何東西。再按 C 回到身體。身體留在原地，被打到時會立刻把你叫回來並受傷。登出再進來也會回到身體。御劍時出竅，身體會踩著劍停在半空中，歸位後接著飛。
# 法天象地
按 N 變成四倍高的巨人：走路是平常的 3 倍快，3 格高的地方直接走上去，跳得高、手更長，法術範圍 2 倍、傷害 1.5 倍。頭上要有足夠的空間，再按一次變回來。巨人不能御劍：按 M 會先變回正常大小再起飛，飛行中按 N 則會結束御劍再變大。
# 使用提醒
- 範圍法術只傷怪物、正在攻擊你的生物，以及準星對準的那一隻；不會波及動物、寵物和城市居民。
- 直接射出去的金針、寒冰槍和火鳳凰，會打中路上所有的生物。
- 變身時不能施法，也不能二段跳；護體減傷保留。""",
     """# What it is
Absorb the world's spirit energy and cast five-element spells. Press H and pick Spell; you can switch between Spell and Sword at any time, and each keeps its own realm.
# Meditation
- Press B to sit down; press it again or sneak to stand up. Cultivation per second: Qi Condensation 5, Foundation 8, Golden Core 12, Nascent Soul 20, Deity 35.
- You also absorb 1 spirit energy a second. The surroundings decide the element: forests give wood, water and coasts water, the Nether fire, underground metal, and plains, deserts and everywhere else earth. The mine world counts too: mines give metal, lush caves wood.
- Spirit veins, on snowy and stony peaks and in the mine world's crystal caves, double both.
- 120 energy of one element (two minutes) teaches its spell once you reach Golden Core.
- Hold spirit stones while meditating to absorb one every 2 seconds for extra cultivation; see Spirit stones under Arrays.
# What each realm brings
- Qi Condensation: light step; press jump again in the air to jump a second time.
- Foundation: sword flight, and a spirit shield, 20% less damage; 30% at Golden Core, 40% at Nascent Soul, 50% at Deity.
- Golden Core: the five spells.
- Nascent Soul: combinations and soul walk.
- Deity: giant form.
# Sword flight
- From Foundation on, press M with a sword in hand to ride it; no sword intent needed. Twice creative speed, no time limit. Press it again, land or double-tap jump to stop; the landing does not hurt.
- Once in the air you can hold something else and cast spells.
- The view switches to third person in flight and back afterwards; F5 still changes it.
# Choosing and casting
- Hold Z to open the wheel, move the mouse to an element and let go.
- From Nascent Soul on, moving over two elements in turn picks their combination; going back to the first picks the single spell again.
- Press X to cast. Spells cost nothing and have no cooldown.
- Spell damage is 10 at Golden Core, 18 at Nascent Soul and 32 at Deity; the percentages below refer to it.
# The five spells
- Metal, Golden Needles: seven needles that pierce enemies, 50% each.
- Wood, Vines: hold enemies near your crosshair for 4 seconds, 60% damage, and heal you.
- Water, Tide: pushes enemies ahead of you away, 60% damage, and puts out fire.
- Fire, Fireball: explodes over 3 blocks for 150% and sets enemies on fire. Breaks no blocks.
- Earth, Stone Wall: 5 by 3 blocks that crumble after 15 seconds. Next to you during a tribulation, it takes one strike for you and shatters.
# Combinations
- Metal + Wood, Leaf Blades: leaves circle you for 8 seconds and cut nearby enemies.
- Metal + Water, Ice Lance: 160% damage and freezes the enemy for 4 seconds.
- Metal + Fire, Molten Rain: red-hot metal falls around your crosshair and keeps burning.
- Metal + Earth, Earth Spikes: a line of spikes, 140% damage, that throws enemies up.
- Wood + Water, Healing Rain: follows you for 8 seconds and heals you and your friends nearby.
- Wood + Fire, Fire Phoenix: chases enemies and sets them on fire.
- Wood + Earth, Tree Spirit: a walking tree fights for you for a minute; up to three.
- Water + Fire, Steam Burst: throws you high up and blows enemies away; the landing is safe.
- Water + Earth, Swamp: mud at your crosshair for 8 seconds; enemies cannot walk in it.
- Fire + Earth, Meteor: 300% damage over 5.5 blocks, without a crater.
# Soul walk
Press C and your soul leaves your body: fly through walls to scout, but you cannot touch anything. Press C again to return. The body stays behind; when it is hurt you are called back at once and take the damage. Logging out returns you to the body too. Leave it in flight and it hangs in the air on its sword; you fly on when you return.
# Giant form
Press N to grow four times as tall: three times as fast, walls of 3 blocks are a mere step, higher jumps, longer reach, spells twice as large and 1.5 times as strong. You need room above your head; press again to shrink. Giants cannot ride a sword: M shrinks you before taking off, and N in flight ends the flight.
# Good to know
- Area spells only hurt monsters, whatever is attacking you, and the one creature under your crosshair; animals, pets and city residents are safe.
- Needles, ice lances and the phoenix hit every creature in their way.
- No spells or second jumps while shapeshifted; the shield stays.""",
     ["ch7/meditation", "ch7/first_spell", "ch7/five_elements", "ch7/first_combo", "ch7/giant"]),

    ("minecraft:cauldron", "丹修", "Alchemy Path",
     """# 丹修是什麼
把萬物化成五行元素，加上靈草煉成丹藥。煉得出幾品丹，就是幾品煉丹師，一品最低、九品最高。
# 五行鼎
- 合成（不限擺法）：鍋釜＋任何原木＋煤炭＋泥土＋銅錠＋水桶。每條路線都能用。
- 右鍵打開。物品放進右邊的格子，或 Shift＋點擊整疊，就轉換成元素；滑鼠指著物品會顯示能換多少。
- 金屬、寶石和礦給金；原木、樹苗、花給木；魚、冰、水桶給水；煤炭、烈焰粉、岩漿桶給火；沒特別列出的都算 1 土。
- 工具、裝備、附魔和改過名字的東西不會被 Shift＋點擊吃掉，要自己放進格子。
- 沒有容量上限。死亡時會掉落，元素留在鼎裡，撿回來就好。
# 鑄造丹爐
在五行鼎的「鑄爐」分頁鑄造，一定成功，也不需要前一品的丹爐。除了材料，每種元素都要（一到九品）：16、32、64、96、128、192、256、384、512。
- 一品赤銅爐：銅錠 8。二品玄鐵爐：鐵錠 8。三品金紋爐：金錠 8。
- 四品黑曜爐：黑曜石 8＋烈焰桿 4。五品金剛爐：鑽石 8。
- 六品焚天爐：獄髓錠 2＋岩漿球 16。玄冰爐：獄髓錠 2＋藍冰 8。
- 七品震魂爐：回聲碎片 8＋伏聆觸媒 2。養靈爐：回聲碎片 8＋靈魂砂 32。
- 八品虛空爐：界伏殼 8＋終界珍珠 16。乾坤爐：界伏殼 8＋終界箱 1。
- 九品九龍爐：地獄之星＋龍息 8＋龍首。造化爐：地獄之星＋龍息 8＋附魔金蘋果。
- 要塞、地獄要塞與堡壘、古城、終界城、怪物城市的箱子裡偶爾有現成的丹爐和靈草，越深越高品；形態之王四次會掉一次八品爐，真・形態之王兩次會掉一次九品爐。
# 靈草
- 聚靈草：森林和平原，最高煉到三品。血參：地獄，最高六品。雷紋花：高山，稀有，最高九品。
- 採下的靈草可以直接種回去，幾乎什麼地面都能種，不用光也不用水，骨粉有效。成熟時採收得 2～3 個以上，時運有效。
# 煉丹
把丹爐放在地上，右鍵打開，選丹藥、靈草和品級，靈草也能用妖獸的內丹代替。一份用 1 個靈草，加上「配方 × 倍數」的元素，倍數（一到九品）是 4、8、16、24、36、50、70、95、128。
- 聚氣丹：五行各 1。漲修為（一到九品）60、150、400、800、1500、2500、4000、7000、12000。
- 回春丹：木 2 水 1。立刻回血 6、10、16、24、34、46、60、80、200。
- 金剛丹：金 1 土 1。每一品減傷 10%，最高 90%。
- 神行丹：金 1 水 1。每一品移動 +15%、挖掘 +25%。
- 渡劫丹：金 1 火 1 土 1。下一次天劫的雷每一品 -8%。
- 金剛丹和神行丹持續 60 秒，每高一品多 30 秒。
- 不是丹修，最高只能煉到三品。
# 火候
- 丹藥不超過丹爐的品級：必定成功，可以一次煉很多，還有機會雙倍，每一品 11%。
- 超過丹爐的品級：一次煉一顆，指針來回移動，按空白鍵或按鈕停在亮區就成功。每高一品，亮區縮小一半：50%、25%、12.5%。
- 失手也不會賠掉材料，會得到丹爐同品級的丹。
# 升品
- 自己鑄造過丹爐，才能踏上丹修之路。
- 煉出比自己更高品的丹，就能按 J 渡劫升品。可以跳階，只渡一次劫。
- 天雷道數＝目標品級，每道傷害（二到九品）4、5、6、7、8、9、11、13。
- 修煉程度看煉成幾種自己品級的丹藥：1 種前期、2 種中期、4 種後期、5 種大圓滿，越高天雷越弱。吃一顆自己品級以上的聚氣丹，算多煉成一種。
- 每一品的加成（一到九品）：生命 +2、6、10、15、20、30、40、60、80；攻擊力 +1、2、3、4、6、9、12、18、24。
# 各品級的能力
- 一品・即時煉化：手上拿著丹爐或五行鼎，按住 Z 選一種屬性，按 X 用 1 個元素放出法術：金針、纏藤、水浪、火球或石牆。
- 二品・淬丹：主手拿三顆同樣的丹藥按 C，合成一顆高一品的；蹲著按會把整疊都合成。淬出來的丹不能用來升品。
- 四品・丹霧：主手拿丹藥按 N 捏碎，6 格內的隊友、動物和自己都得到完整的效果。
- 六品・本命丹爐：主手拿六品以上的丹爐按 M，與它相連。
- 八品：一份材料煉出九顆丹，還能再雙倍。
# 本命丹爐
- 不佔背包、不會掉落。五行鼎會融進去，元素都存在裡面。
- 按 M 隨時開爐煉丹。拿著別種六品以上的丹爐按 M，會吞噬它：得到它的技能，品級也跟著最高的那座。
- 轉修別條路線時，丹爐和元素都留著，從 H 介面右上角打開。
# 丹爐技能
按住 Z 選，按 X 施放，沒有消耗也沒有冷卻。傷害（一到九品）4、5、6、8、10、14、18、25、32，下面的百分比以這個為準。
- 鎮壓：巨大丹爐砸在準星處，範圍 4 格，250%。
- 收妖：把準星指著的生物吸進爐裡，變成等同最大生命的元素，有時還有靈草；生命 80 以上的怪物必定給雷紋花。太強的要先打到傷害的 10 倍以下。Boss、村民、玩家和寵物收不進去。
- 爐護：10 秒內受到的傷害 -80%，再放一次收回。
- 焚天（焚天爐）：噴火 2 秒，每四分之一秒 50% 並點燃。
- 玄冰（玄冰爐）：凍住 8 格內的敵人 5 秒，100%。
- 震魂（震魂爐）：28 格的穿牆音波，250%。
- 養靈（養靈爐）：召喚爐靈助戰，再放一次收回。
- 虛空（虛空爐）：瞬移到準星處，最遠 48 格。
- 乾坤（乾坤爐）：把 16 格內的掉落物轉成元素，工具裝備不會被吸走。
- 九龍（九龍爐）：九條火龍追擊敵人，每條 120%。
- 造化（造化爐）：60 秒內煉丹不用靈草也不用元素。""",
     """# What it is
Dissolve anything into the five elements and brew pills from them with spirit herbs. The best pill you can brew is your grade as an alchemist, from 1 up to 9.
# The Five-Element Ding
- Craft it (any layout) from a cauldron, any log, coal, dirt, a copper ingot and a water bucket. Every path can use it.
- Right-click to open. Put things into the slot on the right, or Shift-click a stack, to dissolve them; point at an item to see what it gives.
- Metals, gems and ores give metal; logs, saplings and flowers wood; fish, ice and water buckets water; coal, blaze powder and lava buckets fire; anything not listed counts as 1 earth.
- Tools, armour, enchanted and named things are never taken by a Shift-click; put them in by hand.
- It holds any amount. It drops when you die, with everything still inside.
# Forging cauldrons
Use the Forge tab of the ding. It never fails, and you do not need the grade before. Besides the materials it takes some of each element (grade 1 to 9): 16, 32, 64, 96, 128, 192, 256, 384, 512.
- Grade 1 Copper: 8 copper ingots. Grade 2 Iron: 8 iron ingots. Grade 3 Gilded: 8 gold ingots.
- Grade 4 Obsidian: 8 obsidian + 4 blaze rods. Grade 5 Diamond: 8 diamonds.
- Grade 6 Heaven-Burning: 2 netherite ingots + 16 magma cream. Dark Ice: 2 netherite ingots + 8 blue ice.
- Grade 7 Soul-Shaking: 8 echo shards + 2 sculk catalysts. Spirit-Raising: 8 echo shards + 32 soul sand.
- Grade 8 Void: 8 shulker shells + 16 ender pearls. Cosmos: 8 shulker shells + 1 ender chest.
- Grade 9 Nine Dragons: nether star + 8 dragon's breath + dragon head. Creation: nether star + 8 dragon's breath + enchanted golden apple.
- Chests in strongholds, nether fortresses, bastions, ancient cities, end cities and the monster city sometimes hold cauldrons and herbs, better ones the deeper you go. The Form King drops a grade 8 cauldron one time in four, the True Form King a grade 9 one every other time.
# Herbs
- Spirit Grass: forests and plains, up to grade 3. Blood Ginseng: the Nether, up to grade 6. Thunder Blossom: high mountains, rare, up to grade 9.
- Plant the herb itself, on nearly any ground, without light or water; bone meal works. A ripe plant drops 2-3 or more, and Fortune helps.
# Brewing
Place a cauldron, right-click it and pick a pill, a herb and a grade; the inner core of a beast can take the place of the herb. One brew takes 1 herb and the recipe times (grade 1 to 9) 4, 8, 16, 24, 36, 50, 70, 95, 128 in elements.
- Qi Gathering: 1 of each element. Cultivation (grade 1 to 9) +60, 150, 400, 800, 1500, 2500, 4000, 7000, 12000.
- Rejuvenation: 2 wood, 1 water. Heals 6, 10, 16, 24, 34, 46, 60, 80, 200 at once.
- Vajra: 1 metal, 1 earth. Damage taken -10% per grade, at most 90%.
- Swiftness: 1 metal, 1 water. Movement +15% and mining +25% per grade.
- Tribulation: 1 metal, 1 fire, 1 earth. Lightning of your next tribulation -8% per grade.
- Vajra and Swiftness last 60 seconds, plus 30 for every grade above the first.
- Without the alchemy path you can brew up to grade 3.
# The fire
- Up to the cauldron's grade a brew never fails, you can make many at once, and there is an 11% chance per grade of double the pills.
- Above it you make one at a time: a needle sweeps back and forth, and Space or the button has to stop it in the bright zone. Each grade above halves the zone: 50%, 25%, 12.5%.
- A miss wastes nothing: you get a pill of the cauldron's grade.
# Rising
- You must have forged a cauldron yourself to walk this path.
- Brew a pill of a higher grade than your own, then press J to face the tribulation. You can skip grades with a single one.
- There are as many strikes as the grade you rise to, for 4, 5, 6, 7, 8, 9, 11, 13 damage each (grade 2 to 9).
- Your stage is how many kinds of pills you have brewed at your own grade: 1 early, 2 middle, 4 late, 5 peak; the higher, the weaker the lightning. A Qi Gathering Pill of your grade or better counts as one more kind.
- Bonus per grade (1 to 9): health +2, 6, 10, 15, 20, 30, 40, 60, 80; attack +1, 2, 3, 4, 6, 9, 12, 18, 24.
# What each grade brings
- Grade 1, instant refining: with a cauldron or ding in hand, hold Z to pick an element and press X to spend 1 of it on a spell: needles, vines, tide, fireball or stone wall.
- Grade 2, Fuse Pills: hold three of the same pill and press C for one of the next grade; sneak to fuse the whole stack. Fused pills do not count for rising.
- Grade 4, Pill Mist: press N with a pill in hand to crush it; you, friends and animals within 6 blocks all get its full effect.
- Grade 6, Bound Cauldron: hold a cauldron of grade 6 or better and press M.
- Grade 8: one set of ingredients makes nine pills, and they can still double.
# The bound cauldron
- It takes no slot and never drops. Your dings melt into it, and it stores all elements.
- Press M to brew anywhere. Press M with another kind of grade 6 or better in hand to devour it: you gain its skill, and the best kind sets the grade.
- On other paths the cauldron and its elements stay yours; open them from the top right of the H screen.
# Cauldron skills
Hold Z to pick, press X to use; no cost, no cooldown. Damage (grade 1 to 9) is 4, 5, 6, 8, 10, 14, 18, 25, 32; the percentages below refer to it.
- Suppress: a giant cauldron drops where you look, radius 4, 250%.
- Capture: pulls in the creature you look at and turns it into as many elements as its max health, sometimes with a herb; monsters with 80 health or more always give a Thunder Blossom. Weaken strong ones to 10 times your damage first. Bosses, villagers, players and pets stay out.
- Ward: damage -80% for 10 seconds; use it again to end it.
- Heaven Flames (Heaven-Burning): 2 seconds of fire, 50% every quarter second, and it ignites.
- Dark Frost (Dark Ice): freezes enemies within 8 blocks for 5 seconds, 100%.
- Soul Shock (Soul-Shaking): a 28-block sonic boom through walls, 250%.
- Cauldron Spirit (Spirit-Raising): calls a spirit to fight for you; use it again to dismiss it.
- Void Step (Void): teleports you where you look, up to 48 blocks.
- Cosmos (Cosmos): dissolves dropped items within 16 blocks; gear is left alone.
- Nine Dragons (Nine Dragons): nine homing fire dragons, 120% each.
- Creation (Creation): for 60 seconds brewing uses no herbs and no elements.""",
     ["ch7/five_element_ding", "ch7/first_cauldron", "ch7/first_pill", "ch7/alchemist", "ch7/native_cauldron", "ch7/ninth_grade"]),
    ("cultivation:soul_banner", "煉魂", "Soul Path",
     """# 煉魂是什麼
收集靈魂、養出魂幡，讓你打敗過的生物為你而戰。靈魂只會越來越多，不會用掉。
# 魂幡
- 要先帶著魂幡，才能選煉魂。
- 合成（不限擺法）：任何旗幟＋4 根骨頭。
- 放在背包任何地方都有效。境界提升時，魂幡會自己升級：十魂幡、百魂幡、千魂幡、萬魂幡、尊魂幡。
- 靈魂跟著你，不在魂幡裡。死亡或弄丟魂幡，再做一面就好。
# 修煉
- 帶著魂幡擊殺任何生物，靈魂就會飛進來，並帶來待煉化的魂力。召喚出去的靈魂殺的也算。
- 魂力：怪物＝最大生命，溫和的生物＝一半，生命 80 以上的強敵 2 倍，Boss（終界龍、凋零怪、伏守者、遠古深海守衛）5 倍。
- 按 B 打坐，把魂力煉成修為。每秒煉化（練氣到化神）25、50、100、200、400。
- 手上拿著靈石打坐，每 2 秒自動用掉一顆，多煉化一批魂力，數值見「陣法」的靈石。
- 到了大圓滿，剩下的魂力會留到下個境界。
- 靈魂越多，魂幡威力越強，沒有上限：100 個 140%、625 個 200%、2500 個 300%。
# 各境界的能力
- 練氣・魂視：隔牆看見生物的輪廓，只有自己看得到。紅色是怪物、金色是強敵、藍色是其他。範圍（練氣到化神）16、24、32、48、64 格，可以在魂幡裡關掉。有山河圖時也會標在地圖上。
- 築基・揮幡：按 X 召喚靈魂助戰，再按一次收回。同時 4、6、8、12 個（築基到化神）。
- 金丹・凝主魂與附魂，見下面。
- 元嬰・戰魂：按 N，所有主魂融合成 7 格高的戰魂，持續 30 秒，每一擊都是範圍攻擊。再按一次提早解散。
- 化神・百鬼夜行：按 M，5 秒內放出兩百個靈魂橫掃周圍，只打敵人。
- 靈魂會飛、能穿牆。被打倒的普通靈魂 3 秒後回來，主魂 10 秒後回來。經驗和掉落物都算你的。
# 主魂
- 按 Z（或拿著魂幡按右鍵）打開魂幡，選一種靈魂，按「凝成主魂」。
- 要 10 個同種靈魂；Boss 和生命 80 以上的強敵只要 1 個。靈魂不會被用掉。
- 數量（金丹、元嬰、化神）：3、6、9 個，隨時可以散去再換。
- 揮幡時主魂會一起出來，帶著金色輪廓。同種靈魂越多，牠越強。
# 附魂
- 在魂幡裡選一種靈魂，按「附魂」。之後按 C 隨時附身或離體，沒有時間限制。
- 你會得到牠一半的生命，加上全部的攻擊和護甲。
- 飛行：烈焰使者、夜魅、地獄幽靈、蝙蝠、鸚鵡、凋零怪、終界龍等，跳兩下起飛。
- 爬牆：蜘蛛。跳得高又不怕摔：兔子、山羊、史萊姆、馬、貓等。移動 +50%：馬、狼、狐狸、終界使者等。
- 水中呼吸與疾游：水中的生物。夜視：蝙蝠、貓、狼、蜘蛛、伏守者等。不怕火：地獄的生物。
- 附魂時手持魂幡按右鍵，施放牠的招式，沒有冷卻。魂幡介面會寫是哪一招。
- 終界使者瞬移、伏守者音波、終界龍隕石、烈焰使者火球、苦力怕自爆（自己沒事）、骷髏連射、流髑寒冰槍、鐵魔像地刺、蜘蛛纏縛、史萊姆泥沼、沉屍水浪、悅靈治療雨；其他生物都是猛撲。""",
     """# What it is
Gather souls, raise a banner and let everything you ever beat fight for you. Souls only ever grow in number; nothing uses them up.
# The soul banner
- You have to carry one before you can choose the soul path.
- Craft it (any layout) from any banner and 4 bones.
- It works anywhere in your inventory. It rises with your realm: Ten-Soul, Hundred-Soul, Thousand-Soul, Myriad-Soul and Exalted Soul Banner.
- The souls stay with you, not with the item. If you die or lose it, just craft another.
# Training
- Slay any creature while you carry the banner and its soul flies in, along with soul power to refine. Kills by your souls count too.
- Soul power: monsters give their max health, harmless creatures half, mighty ones (80 health or more) double, bosses (dragon, wither, warden, elder guardian) five times.
- Press B to meditate and refine it into cultivation. Per second (Qi Condensation to Deity): 25, 50, 100, 200, 400.
- Hold spirit stones while meditating to use one every 2 seconds and refine more at once; see Spirit stones under Arrays.
- At the peak of a realm the rest waits for the next one.
- The more souls, the stronger the banner, without end: 100 souls 140%, 625 souls 200%, 2500 souls 300%.
# What each realm brings
- Qi Condensation, soul sight: outlines of living things through walls, for your eyes only. Red for monsters, gold for mighty ones, blue for the rest. Range (Qi Condensation to Deity) 16, 24, 32, 48, 64 blocks; you can switch it off in the banner. With the atlas they are on the map as well.
- Foundation, wave the banner: press X to call souls to your side, again to call them back. 4, 6, 8, 12 at once (Foundation to Deity).
- Golden Core: main souls and possession, see below.
- Nascent Soul, war soul: press N to fuse all main souls into a giant 7 blocks tall for 30 seconds; every blow hits an area. Press again to end it early.
- Deity, night parade: press M to let two hundred souls loose within 5 seconds. They only hit enemies.
- Souls fly and pass through walls. A fallen soul is back after 3 seconds, a main soul after 10. Experience and drops are yours.
# Main souls
- Press Z (or right-click with the banner) to open it, pick a kind and press Condense Main Soul.
- It takes 10 of a kind, but only 1 of a boss or of a creature with 80 health or more. The souls are not used up.
- You can keep 3, 6 or 9 (Golden Core, Nascent Soul, Deity) and swap them freely.
- They come along when you wave the banner, with a golden outline, and grow with every further soul of their kind.
# Possession
- Pick a kind in the banner and press Possess. From then on C lets it in or out, for as long as you like.
- You gain half its health and all of its attack and armour.
- Flight: blaze, phantom, ghast, bat, parrot, wither, dragon and others; double-tap jump.
- Climbing: spiders. High jumps without fall damage: rabbit, goat, slime, horse, cat and others. +50% speed: horse, wolf, fox, enderman and others.
- Water breathing and fast swimming: creatures of the water. Night vision: bat, cat, wolf, spider, warden and others. Fireproof: creatures of the Nether.
- While possessed, right-click with the banner uses its move, without cooldown. The banner shows which one it is.
- Enderman blinks, warden booms, dragon calls a meteor, blaze throws a fireball, creeper bursts (without harm to you), skeleton volleys, stray throws an ice lance, iron golem raises spikes, spider entangles, slime makes a mire, drowned a tide, allay a healing rain; everyone else pounces.""",
     ["ch7/first_soul", "ch7/refining", "ch7/soul_host", "ch7/main_soul", "ch7/possession", "ch7/war_soul", "ch7/night_parade"]),

    ("minecraft:golden_chestplate", "體修", "Body Path",
     """# 體修是什麼
不拿武器、不靠法術的路線：空手打人是修煉，挨打也是修煉，把肉身煉到水火不侵。
- 「空手」指主手沒拿東西。穿盔甲、戴飾品、副手拿東西都可以。
- 和法修、劍修、丹修、煉魂一樣，按 H 選了就能開始，隨時可以轉修。
# 修煉來源
- 空手打中生物：3＋對方最大生命÷5，和劍修一樣。招式打中也算。
- 受傷：原始傷害 × 境界倍率，五個境界是 1、1.5、2、3、5。算的是盔甲減傷之前的數字，所以練得再硬也不會練得比較慢。
- 掉進虛空、飢餓不算；喝了抗火藥水、根本沒受傷的時候也不算。
# 扎馬步（B）
- 站定不動，每秒回復 8% 生命。再按 B 或蹲下就收功。
- 岩漿、摔落、溺水、自己點的炸藥等環境傷害最多扣到剩半顆心，不會死，所以可以站在岩漿裡一直練。
- 怪物和玩家的攻擊不受保護，照樣會死；渡劫的天雷也是。
- 在岩漿和水裡扎馬步還是可以游動，要先離開岩漿再收功。
# 淬體
受哪種傷，就把哪一種練起來。每種最多 1000 點，效果照比例成長，死亡和轉修都不會消失（轉修後暫停，轉回來恢復）。
- 金淬：近戰和投射物，每點傷害 1 點。練滿後近戰與投射物傷害 -30%。
- 木淬：中毒、凋零、荊棘、仙人掌、甜莓、魔法，每點傷害 4 點。練滿後毒、凋零、植物傷害免疫，魔法 -50%。
- 水淬：溺水、冰凍，每點傷害 4 點。練滿後免疫。
- 火淬：火、岩漿、岩漿塊，每點傷害 1 點。練滿後免疫。
- 土淬：摔落、爆炸、窒息，每點傷害 1 點。練滿後摔落與窒息免疫，爆炸 -50%。
- 練滿後雖然不痛，仍然會漲修為，可以一直泡岩漿。
# 雷淬
- 每挨一道雷，最大生命 +1，最多 36 層。渡劫的天雷、雷雨的閃電、引雷三叉戟都算，被劈死也算。
- 躲開或完全擋掉的雷不算。只在走體修時有效，不影響洞天大小。
- 揮拳碎雷後仍然會挨一半的雷，照樣算一層。
# 境界與招式
招式沒有消耗和冷卻，主手要空著。一次只能出一招，不破壞方塊。
- 練氣・銅皮：鐵拳（空手傷害增加 4、6、8、12、18）；崩拳，蓄滿力揮拳會打出 5 格拳風，六成威力。
- 築基・鐵骨：踏空，空中可以一直跳，落地不受傷；鐵山靠（Z），向前衝撞 10 格，撞飛路上的敵人，120%。
- 金丹・金身：金身（X，開關），受到的傷害減半，不會被擊退，全身泛金光，不限時間。
- 元嬰・不滅體：血肉再生，每秒回復 4% 生命；撼地（C），躍起砸地，半徑 8 格、200%，震飛並定住 1 秒，Boss 不會被定住。
- 化神・肉身成聖：破空拳（N），隔空一拳打穿 32 格內一直線的敵人，500%。
- 100% 就是一般空手一拳的傷害，五個境界是 6、10、15、25、43，盔甲強化和飾品另外加。
# 收力（M）
- 不想一拳打死東西時用。開啟後普通空手攻擊不加鐵拳和境界攻擊力，也不出崩拳；修為照漲。
- 主動招式不受影響。收力時左下角木牌的那一格亮青光，登出和死亡後都保留。
# 使用提醒
- 招式只打怪物和正在攻擊你的生物，不會波及動物、寵物和城市居民；普通拳頭打誰就是誰。
- 變身時不能用招式，也沒有鐵拳，境界加成保留。""",
     """# What it is
The path without weapons or spells: hitting with bare hands is practice, and so is being hurt, until neither fire nor water can touch you.
- Bare hands means an empty main hand. Armour, trinkets and whatever is in the off hand are fine.
- Pick it with H like the spell, sword, alchemy and soul paths, and switch at any time.
# Where cultivation comes from
- Hitting a creature with bare hands: 3 + its max health / 5, as on the sword path. Moves count, too.
- Being hurt: the raw damage times 1, 1.5, 2, 3 or 5 by realm. That is the number before armour, so getting tougher never slows you down.
- The void and hunger teach nothing, and neither does fire that never hurt because of a potion.
# Horse stance (B)
- Stand rooted to the spot and heal 8% of your health a second. Press B again or sneak to end it.
- Lava, falls, drowning, your own explosives and other surroundings leave you at least half a heart, so you can train in lava for as long as you like.
- Monsters and players can still kill you, and so can the lightning of a tribulation.
- In lava and water you can still swim. Get out of the lava before you end the stance.
# Tempering
Whatever hurts you hardens you against it. Each kind goes up to 1000 points, works in proportion and survives death and other paths (it rests while you walk another path).
- Metal: blows and projectiles, 1 point per damage. Complete: -30% from both.
- Wood: poison, wither, thorns, cactus, sweet berries and magic, 4 points per damage. Complete: immune to poison, wither and plants, -50% magic.
- Water: drowning and freezing, 4 points per damage. Complete: immune.
- Fire: fire, lava and magma blocks, 1 point per damage. Complete: immune.
- Earth: falls, blasts and suffocation, 1 point per damage. Complete: immune to falls and suffocation, -50% from blasts.
- Complete tempering no longer hurts but goes on giving cultivation, so the lava bath never runs dry.
# Thunder tempering
- Every bolt you take gives +1 max health, up to 36. Tribulations, thunderstorms and channeling tridents all count, even a bolt that kills you.
- Dodged or fully blocked lightning does not. It only works while on this path and does not change the size of your grotto.
- Lightning broken with a fist still lands with half its strength, and still counts.
# Realms and moves
Moves cost nothing and have no cooldown, but need an empty main hand. One at a time; they break no blocks.
- Qi Condensation, Copper Skin: iron fist (punches do 4, 6, 8, 12, 18 more by realm); bursting fist, the wind of a fully charged punch, 5 blocks at 60%.
- Foundation, Iron Bones: step on thin air as often as you like and land softly; iron mountain charge (Z), 10 blocks through every enemy at 120%.
- Golden Core, Golden Body: golden body (X, on or off), half damage, no knockback and a golden shine, with no time limit.
- Nascent Soul, Undying Body: regrowth, 4% of your health every second; earthshaker (C), leap and hit everything within 8 blocks at 200%, throwing it up and holding it for a second (not bosses).
- Deity, Sainted Flesh: void-breaking fist (N), one punch through every enemy in a line of 32 blocks at 500%.
- 100% is one plain punch: 6, 10, 15, 25, 43 by realm, plus armour upgrades and trinkets.
# Holding back (M)
- For when you do not want to kill with one punch. Plain punches lose the iron fist, the realm's attack and the bursting fist; they still give cultivation.
- Moves are not affected. While you hold back, its sign on the plaque at the bottom left glows cyan; the choice survives logging out and dying.
# Good to know
- Moves only hit monsters and whatever is attacking you, never animals, pets or city residents. A plain punch hits whoever you aim at.
- While shapeshifted there are no moves and no iron fist; the realm's bonuses stay.""",
     ["ch7/iron_fist", "ch7/horse_stance", "ch7/golden_body", "ch7/thunder_tempering", "ch7/full_tempering"]),

    ("cultivation:blood_altar", "魔修", "Demonic Path",
     """# 魔修是什麼
靠掠奪修煉的路線：進步最快，什麼都會一點，但後期很難，而且沒有回頭路。
# 入魔
- 血祭壇：上排紅石磚、金錠、紅石磚，下排三個黑曜石。右鍵打開，按「獻血入魔」，扣 5 顆心，不會死。
- 入魔後不能轉修。原本所有路線的境界都會消失，也不會留給之後的分身。
- 過去的修為化成魔種的養分，每個境界自動消化，修成魔嬰前用完為止。劍意和魂幡裡的靈魂會留下。
# 修煉來源
- 殺生：靈魂價值一份。怪物＝最大生命，溫和生物一半，生命 80 以上兩倍，Boss 五倍。
- 噬魂：16 格內死掉的生物，不管誰殺的，自動再得一份。所以在身邊殺死等於兩份。
- 血祭：把生物引上血祭壇，你在 16 格內時牠會被定住、吸乾，得到四份。玩家、寵物、取過名字的生物不會被獻祭。
- 吞丹：吃任何丹藥都額外漲修為。
- 按 B 打坐只能療傷和清除負面效果，不漲修為。
- 魔嬰起，生命不到 80 又不是 Boss 的生物不再有用；天劫變成 18 道和 36 道。
# 每個境界的能力
- 魔種一轉・吸血：造成的傷害有一部分變成生命。五個境界是 15%、20%、25%、30%、40%。
- 魔種二轉・血遁：按 C 化成血霧向前瞬移，16 格起，每個境界多 4 格。會穿過生物，順便割傷敵人，摔不傷；牆擋得住。
- 魔種三轉・奪元魔手：按 N 抓住準星指著的生物（32 格內），拉到面前，搶走牠的生命和增益效果。
- 魔嬰・分身秘術：見下一段。
- 天魔・天魔降世：按 M 變成兩倍高、有角有翅膀的天魔 30 秒：攻擊 +50%、移動 +40%、吸血加倍，偷學的招式恢復全部威力。再按一次提早結束。
# 偷學的招式
- 按住 Z 在輪盤上選，按 X 施展。威力是原本的六成。
- 五種單屬性法術（三轉）、淬丹和揮幡（二轉）、御劍（劍意 1000）、萬劍訣（劍意 4000）、崩拳（一轉，空手）和鐵山靠（二轉，空手）。揮劍一樣會練劍意，滿 200 就有劍氣。
- 學不會組合技、法天象地、劍域、本命丹爐、主魂、附魂、戰魂、百鬼夜行、金身、血肉再生、撼地和破空拳，也沒有淬體；煉丹最高三品。
# 分身
- 魔嬰後，帶著一個不死圖騰和五行元素各 100（放在五行鼎裡）到血祭壇，按「煉製分身」。
- 按 Y 切換身體，視角會移到另一個身體的位置，多遠、哪個維度都行。渡劫時不能切換。
- 分身可以修煉法修、劍修、丹修、煉魂、體修，隨時轉修，每條都從頭開始，速度是別人的兩倍，淬體也是；分身不能入魔。
- 物品、裝備和經驗共用，境界、能力和生命各自獨立。
- 留在原地的身體會打坐，不會受傷，也不漲修為。
# 天魔
- 分身把兩條路線修到元嬰（丹修是六品），本體才能渡劫成為天魔。
- 天魔不靠修為成長：三條是中期、四條是後期、五條都到就是大圓滿。以前用四條路線達到大圓滿的存檔會退回後期，把體修練到元嬰就恢復。""",
     """# What it is
The path of plunder: the fastest to rise and able to do a little of everything, but hard later on, and there is no way back.
# The fall
- Blood altar: redstone block, gold ingot, redstone block above three obsidian. Right-click it and press Give Blood and Fall. It takes 5 hearts but never kills.
- Afterwards you cannot change paths. The realms of all your paths are lost and are not left to a later avatar.
- Your old cultivation feeds the demon seed, which digests it realm by realm until it becomes an infant. Sword intent and the souls in your banner stay.
# Where cultivation comes from
- Kills: one share of the soul's worth. Monsters are worth their max health, harmless creatures half, those with 80 health or more double, bosses five times.
- Devouring: whatever dies within 16 blocks gives another share, whoever killed it. A kill at your side is therefore worth two.
- Sacrifice: lure a creature onto the blood altar. With you within 16 blocks it is held and drained, for four shares. Players, pets and named creatures are spared.
- Pills: every pill you eat gives extra cultivation.
- Meditating (B) only heals and clears bad effects.
- From the Demon Infant on, creatures below 80 health that are no bosses are worth nothing, and tribulations take 18 and 36 strikes.
# What each realm brings
- First turn, lifesteal: part of the damage you deal becomes health. By realm 15%, 20%, 25%, 30%, 40%.
- Second turn, blood escape: press C to rush forward as blood mist, 16 blocks and 4 more per further realm. You pass through creatures, cut enemies on the way and take no fall damage; walls stop you.
- Third turn, demon hand: press N to grab the creature you aim at (within 32 blocks), drag it over and take its health and good effects.
- Demon Infant, the avatar: see below.
- Heavenly Demon, demon descent: press M to become a horned, winged demon twice your height for 30 seconds: +50% attack, +40% speed, double lifesteal, and borrowed moves at full power. Press again to end it early.
# Borrowed moves
- Hold Z to choose one on the wheel, press X to use it. They have 60% of their power.
- The five single spells (third turn), fusing pills and waving the banner (second turn), sword flight (1000 sword intent), myriad swords (4000), and with bare hands bursting fist (first turn) and iron mountain charge (second turn). Swinging a sword trains sword intent as usual; 200 brings sword qi.
- Out of reach: combinations, giant form, sword domain, bound cauldron, main souls, possession, war soul, night parade, golden body, regrowth, earthshaker, void-breaking fist and any tempering. Pills go up to grade 3.
# The avatar
- As a Demon Infant, bring a totem of undying and 100 of each element (in a five-element ding) to the blood altar and press Shape the Avatar.
- Press Y to swap bodies. You wake where the other body is, at any distance and in any dimension. Not during a tribulation.
- The avatar can walk the spell, sword, alchemy, soul and body paths and switch freely. Each starts from nothing but grows twice as fast, tempering included. It cannot fall.
- Items, equipment and experience are shared; realms, abilities and health are separate.
- The body left behind meditates. It cannot be hurt and gains nothing.
# Heavenly Demon
- Your avatar needs two paths at Nascent Soul (alchemy: grade 6) before you can face the last tribulation.
- The Heavenly Demon does not grow by cultivation: three paths are the middle stage, four the late one, and all five the peak. Older saves that reached the peak with four fall back to the late stage until the body path is at Nascent Soul.""",
     ["ch7/demon", "ch7/blood_sacrifice", "ch7/demon_hand", "ch7/demon_infant", "ch7/avatar", "ch7/heavenly_demon", "ch7/descent"]),

    ("cultivation:array_plate", "陣法", "Arrays",
     """# 陣法是什麼
放在地上、圍出一大片範圍的法陣。不是修煉路線，任何人都能布陣。七種陣從一星就能用，星級越高，範圍和效果越強。
# 靈石
- 下品（一星）：主世界 Y 0～96 的石頭裡，石鎬可挖。
- 中品（二星）：Y 8 以下的深板岩裡，鐵鎬可挖。靈脈（高山、冰峰和雪坡）底下更多。
- 上品（三星）：地獄和礦世界的水晶洞，鑽石鎬可挖。
- 極品（四星）：只在古城和終界城的箱子裡，大約三成的箱子有。
- 仙品（五星）：擊敗終界龍、凋零、形態之王，每次必得一顆。
- 合成：前一級四顆＋材料＝下一級一顆。中品加金錠，上品加烈焰桿，極品加回音碎片或界伏蚌殼，仙品加下界之星。
- 打坐吸收：拿在手上按 B 打坐，每 2 秒用掉一顆。法修的修為增加 50、200、800、3200（下品到極品）；煉魂多煉化同樣多的魂力，沒有魂力可煉時不會用掉。
- 仙品不會被吸收，到了大圓滿也會停止。魔修本體不能吸收，分身可以。
# 布陣
- 陣盤：上排銅錠、紅石、銅錠，下排三個石頭。放地上右鍵打開，先選一種陣。
- 靈石：放進靈石格立刻結成，靈石的星級就是陣法的星級。
- 法修：在陣盤 3 格內按 B 打坐，約 10 秒結成。練氣是一星，化神是五星。不影響自己修煉。
- 聚靈陣：放進聚靈格慢慢結成，之後永久運轉。
- 陣眼格放法寶，見「煉器與法寶」。
# 靈氣 0～100%
- 滿格可以運轉 3 小時，剩多少都不影響效果。所在區塊沒有載入時不會消耗。
- 用完只是暫停，補了靈氣就繼續，星級和設定都留著。
- 同星靈石補滿 100%，每低一星只剩四分之一（25%、6%）。靈石格裡的靈石會等有空位才用，不會浪費。
- 放進更高星的靈石，陣法立刻升星。
# 聚靈陣
- 一星：上排銅錠、聚靈草、銅錠，下面兩排的左右各放一個石頭。不需要靈石。
- 二到五星：前一星的聚靈陣＋兩顆該星的靈石。
- 直接放在地上：自己結成並永久運轉，讓打坐和作物變快。
- 放進陣盤的聚靈格：讓陣法永久運轉。星級要和陣法一樣或更高，太低放不進去。更高的會把陣法慢慢升上去。
- 一到五星結成（或補滿）需要 1、3、5、10、20 分鐘。
# 七種陣
半徑一到五星：8、16、24、32、48 格，上下也一樣遠。
- 防禦陣：擋住外面的怪物，裡面也不會自然生怪。二星擋投射物，三星擋爆炸，四星讓天雷傷害減半，五星連 Boss 都擋。
- 殺陣：每秒對敵人造成 4、8、14、24、40 傷害，一次最多打 3、5、8 個，四星起不限。擊殺算你的。
- 困陣：敵人走到邊緣會被拉回來，逃脫機率 40%、25%、10%、0、0，五星連 Boss 都困得住。
- 幻陣：敵人看不見玩家。二星起亂走，三星偶爾互打，四星不停互打，五星對 Boss 也有效。
- 聚靈陣：打坐、煉化魂力和作物生長 1.5、2、2.5、3、5 倍。作物只算上下 8 格內。
- 傳送陣：見下一段。
- 封印陣：定住 1、3、6、10、16 隻怪物，牠們不能動也不能傷人。四星能定住生命 80 以上的，五星能定住 Boss。範圍內的箱子和陣盤只有布陣的人能開、能拆；漏斗不受限制。
# 傳送陣
- 布兩座，在其中一座的介面裡選另一座，兩邊就會互通。踩上陣盤就傳送；蹲著不會傳。
- 距離：一星 500 格、二星 2000 格、三星同維度不限、四星可以跨維度。兩端星級不同時照較低的算。
- 五星：踩上去會打開清單，每次都能選要去哪一座。
# 疊陣
- 範圍重疊的陣法全部有效。困陣＋幻陣＋殺陣，敵人出不去、看不見你，還一直挨打。""",
     """# What arrays are
Patterns laid on the ground that work on everything around them. They are no path of cultivation: anyone can use them. All seven kinds work from one star; more stars mean more range and a stronger effect.
# Spirit stones
- Low-grade (one star): in overworld stone from Y 0 to 96, stone pickaxe.
- Mid-grade (two): in deepslate below Y 8, iron pickaxe. More of it under spirit veins (mountain peaks and snowy slopes).
- High-grade (three): in the Nether and in the crystal caves of the mine world, diamond pickaxe.
- Supreme (four): only in the chests of ancient cities and end cities, in about three of ten.
- Immortal (five): one for every Ender Dragon, Wither and Form King you defeat.
- Crafting: four stones and one more ingredient make one of the next grade. Mid takes a gold ingot, high a blaze rod, supreme an echo shard or shulker shell, immortal a nether star.
- Meditation: hold them and press B; one is used every 2 seconds. Spell cultivators gain 50, 200, 800, 3200 cultivation (low-grade to supreme). Soul cultivators refine that much more soul power, and use none when there is nothing to refine.
- Immortal stones are never absorbed, and it stops at the peak of a realm. A demon's own body cannot absorb them; the avatar can.
# Setting up an array
- Array plate: copper ingot, redstone, copper ingot above three stone. Place it, right-click it and choose a kind.
- Spirit stone: in the stone slot it forms the array at once, with as many stars as the stone.
- Spell cultivators: meditate (B) within 3 blocks of the plate; it takes about 10 seconds. Qi Condensation gives one star, Deity five. Your own cultivation loses nothing.
- Gathering array: in the gathering slot it forms the array slowly and then keeps it running for good.
- The eye slot is for treasures; see Refining and Treasures.
# Qi, 0 to 100%
- A full array runs for 3 hours, and works just as well with little left. Nothing is used while its chunk is not loaded.
- An empty array only rests. Refill it and it goes on, with the same stars and settings.
- A stone of the same stars fills it completely, and a quarter as much for every star less (25%, 6%). Stones in the slot wait until there is room, so nothing is wasted.
- A stone of more stars lifts the array at once.
# Gathering arrays
- One star: copper ingot, spirit grass, copper ingot on top, then a stone on the left and right of the two rows below. No spirit stone needed.
- Two to five stars: the gathering array before it and two stones of the new grade.
- Placed on the ground it forms on its own and runs for good, speeding up meditation and crops.
- In the gathering slot of a plate it keeps that array running for good. It needs at least as many stars; weaker ones do not go in. One with more stars slowly lifts the array.
- Forming or filling takes 1, 3, 5, 10 and 20 minutes from one star to five.
# The seven kinds
Radius from one star to five: 8, 16, 24, 32, 48 blocks, and as far up and down.
- Defense: keeps monsters out, and none spawn inside. Two stars stop projectiles, three explosions, four halve heavenly lightning, five keep out even bosses.
- Killing: 4, 8, 14, 24, 40 damage a second to 3, 5 or 8 enemies at once, all of them from four stars. The kills are yours.
- Trapping: enemies are pulled back at the edge. They get out 40%, 25%, 10%, 0 and 0% of the time; five stars hold even bosses.
- Illusion: enemies cannot see players. From two stars they wander, at three they sometimes fight each other, at four all the time, at five bosses too.
- Gathering: meditation, soul refining and crops go 1.5, 2, 2.5, 3, 5 times as fast. Crops only within 8 blocks up and down.
- Teleport: see below.
- Sealing: holds 1, 3, 6, 10, 16 monsters, which can neither move nor hurt anyone. Four stars hold those with 80 health or more, five hold bosses. Only you can open or break containers and plates inside; hoppers still work.
# Teleport arrays
- Set up two, open one and choose the other: both ends are joined. Step onto the plate to travel; sneak to stay.
- Reach: one star 500 blocks, two 2000, three the whole dimension, four other dimensions too. The weaker end decides.
- Five stars: stepping on opens the list, so you choose anew each time.
# Overlapping arrays
- Arrays that overlap all work. Trapping, illusion and killing together: enemies cannot leave, cannot see you and keep getting hurt.""",
     ["ch7/spirit_stone", "ch7/first_array", "ch7/permanent_array", "ch7/compound_array", "ch7/five_star_array"]),

    ("cultivation:low_storage_bag", "儲物袋", "Storage Bags",
     """# 儲物袋是什麼
帶在身上的倉庫，任何人都能用，不用先修煉。裝在裡面的東西每一種都能搜尋，手上的物品用完時還會自動補貨。
# 製作與升級
- 下品（27 格）：上排線、下品靈石、線，中排左右各一個皮革，下排三個皮革。
- 中品（54 格）：下品儲物袋＋中品靈石 ×4。
- 上品（108 格）：中品儲物袋＋上品靈石 ×4。
- 極品（216 格）：上品儲物袋＋極品靈石 ×2。
- 仙品（432 格）：極品儲物袋＋仙品靈石 ×1。
- 升級時，裡面的東西和主人都會保留。
# 怎麼用
- 拿在手上按右鍵打開；帶在身上時按 I 就能直接打開，再按一次 I 關閉。有好幾個袋子時，開物品欄裡的第一個。
- 上方可以搜尋，「整理」把同樣的東西疊在一起並排好。格子多的袋子用滾輪或右邊的捲軸捲動。
- 蹲下＋右鍵：把周圍 8 格的掉落物直接收進手上的袋子。
# 自動補貨
- 手上的東西用到最後一個時，自動從袋子補一組到同一格，主手和副手都有效。放方塊、吃東西、丟終界珍珠、餵動物都算。
- 工具或武器用壞時，換上袋子裡同一種的，附魔可以不同。
- 自己丟掉或放進箱子不會補。
- 不需要時，在袋子畫面按「補貨：開」關掉。每個袋子分開設定。
# 規則
- 第一次打開就滴血認主，之後別人打不開。
- 認主的袋子死亡不會掉落，重生時回到原本的格子。
- 丟在地上不怕火和岩漿。
- 儲物袋不能放進儲物袋，裝著東西的界伏盒和束口袋也放不進去。""",
     """# What storage bags are
A warehouse to carry with you. Anyone can use one, no cultivation needed. Everything inside can be searched, and when your hand runs out of something the bag brings more.
# Making and upgrading
- Low-grade (27 stacks): string, low-grade spirit stone, string on top, leather left and right in the middle, three leather below.
- Mid-grade (54): low-grade bag + 4 mid-grade spirit stones.
- High-grade (108): mid-grade bag + 4 high-grade spirit stones.
- Supreme (216): high-grade bag + 2 supreme spirit stones.
- Immortal (432): supreme bag + 1 immortal spirit stone.
- Upgrading keeps the contents and the owner.
# Using one
- Use it in your hand to open it. Anywhere else on you, press I to open it, and I again to close it. With several bags, the first in your inventory opens.
- Search at the top; "Sort" joins stacks and puts them in order. Large bags scroll with the wheel or the bar on the right.
- Sneak and use: draws every item within 8 blocks into the bag in your hand.
# Refilling
- When you use up the last of what you hold, another stack comes from the bag into the same slot, main hand or off hand. Placing, eating, throwing ender pearls and feeding animals all count.
- A tool or weapon that breaks is replaced by another of its kind, whatever its enchantments.
- Throwing something away or putting it in a chest brings nothing.
- Turn it off with "Refill: on" in the bag. Every bag has its own switch.
# Rules
- Opening a bag for the first time binds it to you; nobody else can open it.
- Bound bags are not dropped on death. They return to the same slot when you respawn.
- On the ground they survive fire and lava.
- Storage bags do not fit into storage bags, nor do shulker boxes and bundles with something inside.""",
     ["ch7/storage_bag"]),

    ("cultivation:refining_forge", "煉器與法寶", "Refining and Treasures",
     """# 煉器台
- 合成：銅錠、下品靈石、銅錠／銅錠、高爐、銅錠／三個深板岩碎石。
- 右鍵打開，放入主材、輔材和一顆靈石，按「開爐」。指著右上方的法寶可以看它要什麼。誰都能煉，也都能用。
# 鍛打
- 一共 8 下。器胚上出現亮點，外圈的光環往內縮，和亮點重合時點下去。每下之後亮點換位置。
- 每下：完美 3 分、良好 2 分、偏了 1 分、沒敲到 0 分，滿分 24。
- 21 分以上，品質等於靈石的品級；14～20 分低一級；13 分以下低兩級。最低是下品。
- 靈石越好，光環縮得越快。
- 不會失敗。中途關掉畫面，沒敲的算 0 分，法寶直接給你。
- 重煉：把法寶放回主材格，加一顆靈石就能再打一次；結果較差時保留原品質。
# 怎麼用
- 拿在手上按右鍵，或放進陣盤的陣眼。放在陣眼時，對整個陣的範圍有效，不影響陣的星級和靈氣。打神鞭和乾坤圈要放進殺陣才有用，其他的任何一種陣都可以。
- 沒有消耗，也沒有冷卻。
# 鎮魂鐘
- 材料：鐘、回音碎片 ×2。
- 右鍵：震退周圍 6／8／10／13／16 格的敵人（下品到仙品），並定住 1／1.5／2／2.5／3 秒。定住的敵人不能動，也傷不了人。
- 陣眼：每 8 秒定住陣內敵人，秒數相同。
- 對 Boss 沒有作用。
# 番天印
- 材料：鐵砧、黑曜石 ×8。
- 右鍵：巨印往準心的位置砸下，最遠 32 格。傷害 12／16／22／30／40，再加上境界的攻擊力；半徑 3／3／4／5／6 格。落地後才能再丟下一枚，不會破壞方塊。
- 陣眼：每 5 秒往敵人最多的地方落印，傷害 10／15／22／32／45。
- Boss 也會受傷。
# 飛舟
- 材料：任一種船、幻翼膜 ×4，加一顆下品靈石直接煉成。不用鍛打，也沒有品質。
- 右鍵放出小舟並坐上去，再按一次收回。坐著時手可以拿別的東西用。
- 方向鍵移動、跳躍上升、潛行下降，落地後潛行就下船。速度是創造模式飛行的兩倍，按衝刺更快。
- 可以再載一個人：請對方對小舟按右鍵，潛行下船。
- 上船會切到第三人稱並拉遠，下船切回來；途中可以按 F5 自己換。從高處下船不會摔傷。
- 陣眼：陣內玩家可以自由飛行（連按兩下跳躍），速度和小舟一樣，走出範圍會安全落下。
# 玉淨瓶
- 材料：惡魂之淚、綠寶石 ×8。
- 右鍵：8 格內的玩家和你的寵物、召喚物回復 4／6／9／13／20 點生命，附近的作物和靈草立刻長一截。不催樹苗，免得樹長進房子裡。
- 陣眼：陣內玩家每秒回復 1／1.5／2／3／4 點生命，並清除負面效果。
# 芭蕉扇
- 材料：旋風棒、羽毛 ×16。
- 右鍵：把前方 10 格內的敵人吹飛約 8／12／16／24／32 格。
- 陣眼：每 3 秒把陣內敵人往外吹約 3／4／6／8／10 格。
- 吹不動 Boss。
# 聚寶盆
- 材料：大釜、金錠 ×16。
- 右鍵：12／16／24／32／48 格內的掉落物和經驗都飛到你身邊，隔著牆也行。
- 陣眼：陣內怪物死後有 20／35／50／75／100% 機率多掉一份，掉落物集中到陣盤旁。Boss 的掉落和仙品靈石不會加倍，怪物撿來的裝備也不會。
# 風火輪
- 材料：兔子腳、烈焰桿 ×4。
- 右鍵開或關。開著時速度 +30／50／75／100／150%，能跳兩格高，一格高的方塊直接走上去。帶在身上就有效，手可以拿別的；離身就會關掉。
- 陣眼：陣內玩家速度提高，數值相同。
# 打神鞭
- 材料：凋零骷髏頭顱、鐵鏈 ×8。
- 近戰武器，傷害 8／10／13／16／20，速度和劍一樣。右鍵向前橫掃 5 格，傷害相同，再加上境界的攻擊力。
- 打 Boss 是 1.5 倍傷害。
- 陣眼：只對殺陣有用。殺陣傷害 +20／30／45／60／80%，對 Boss 再 1.5 倍。
# 乾坤圈
- 材料：金磚、終界珍珠 ×4。
- 右鍵丟出，最遠 24 格，在敵人之間彈跳，最多打 2／3／4／6／8 個，再飛回手上。傷害 6／8／11／14／18，再加上境界的攻擊力。飛回來才能再丟。
- 陣眼：只對殺陣有用。殺陣每次攻擊會彈到附近 1／1／2／3／4 個敵人，傷害一半。
# 嵌丹
- 番天印、打神鞭、乾坤圈可以各嵌一顆妖獸的內丹，其他法寶不行。
- 在煉器台把法寶放主材格、內丹放輔材格，按「嵌丹」。不用靈石，也不用鍛打。
- 換上新的，舊的會還給你。重煉時，嵌著的內丹會保留。
- 打中敵人就生效，放在陣眼也一樣。乾坤圈在陣眼時，彈到的敵人才算。沒有造成傷害就沒有效果。
- 強弱只看內丹的階數（一到五階），和法寶的品質無關：
- 金：傷害 +10／15／20／30／40%。
- 木：回復造成傷害的 5／8／12／16／20%。放在陣眼時回復布陣的人，人要在陣裡。
- 水：緩速 II，2／2.5／3／3.5／4 秒。
- 火：點燃 3／4／5／6／8 秒。
- 土：定住 0.5／0.75／1／1.25／1.5 秒，對 Boss 與妖王沒有作用。""",
     """# The refining forge
- Crafting: copper ingot, low-grade spirit stone, copper ingot / copper ingot, blast furnace, copper ingot / three cobbled deepslate.
- Right-click it, put in the main material, the second material and one spirit stone, and light the fire. Point at a treasure at the top right to see what it needs. Anyone can refine and use treasures.
# Hammering
- Eight blows. A bright spot appears on the blank and a ring closes in on it: click when they fit. The spot moves after every blow.
- Each blow: perfect 3 points, good 2, off 1, missed 0. 24 at most.
- From 21 points the quality is the grade of the stone; 14 to 20 is one lower; 13 and less two lower. Low-grade is the least.
- The better the stone, the faster the ring.
- It never fails. Close the screen early and the remaining blows count as missed; the treasure is yours.
- Hammer again: put the treasure back as the main material with one spirit stone. If the result is worse, the old quality stays.
# How to use them
- Right-click with one in your hand, or put it into the eye of an array plate. In the eye it works on the whole area of the array and changes neither stars nor qi. The God-Striking Whip and the Cosmos Ring only do something in a killing array; the others work in any kind.
- They cost nothing and need no rest.
# Soul-Stilling Bell
- Materials: bell, 2 echo shards.
- Right-click: throws back enemies within 6 / 8 / 10 / 13 / 16 blocks (low-grade to immortal) and holds them for 1 / 1.5 / 2 / 2.5 / 3 seconds. They can neither move nor hurt anyone.
- Array eye: every 8 seconds holds the enemies inside just as long.
- It does nothing to bosses.
# Heaven-Turning Seal
- Materials: anvil, 8 obsidian.
- Right-click: a giant seal falls where you look, up to 32 blocks away. 12 / 16 / 22 / 30 / 40 damage plus the attack of your realm, radius 3 / 3 / 4 / 5 / 6. The next one waits until it has landed. It breaks no blocks.
- Array eye: every 5 seconds a seal falls where most enemies are, for 10 / 15 / 22 / 32 / 45 damage.
- Bosses are hurt as well.
# Flying Boat
- Materials: any boat, 4 phantom membranes and one low-grade spirit stone. No hammering, and no quality.
- Right-click to put it out and board it, and again to put it away. You can use other items while seated.
- Move as usual, jump to rise, sneak to sink; sneak on the ground to get off. Twice as fast as flying in creative mode, and faster still when sprinting.
- It has room for one more player: they right-click the boat, and sneak to get off.
- Boarding switches to a distant third-person view and getting off switches back; F5 still works on the way. Getting off high up does not hurt.
- Array eye: players inside can fly (double-tap jump), as fast as the boat, and land safely when they leave.
# Jade Vase
- Materials: ghast tear, 8 emeralds.
- Right-click: players within 8 blocks and your own pets and summons are healed by 4 / 6 / 9 / 13 / 20, and crops and herbs around you grow at once. Saplings are left alone, so no tree comes up through a house.
- Array eye: heals players inside by 1 / 1.5 / 2 / 3 / 4 a second and lifts harmful effects.
# Plantain Fan
- Materials: breeze rod, 16 feathers.
- Right-click: blows enemies within 10 blocks in front about 8 / 12 / 16 / 24 / 32 blocks away.
- Array eye: every 3 seconds blows the enemies inside about 3 / 4 / 6 / 8 / 10 blocks outwards.
- It does not move bosses.
# Treasure Basin
- Materials: cauldron, 16 gold ingots.
- Right-click: items and experience within 12 / 16 / 24 / 32 / 48 blocks fly to you, even through walls.
- Array eye: creatures that die inside have a 20 / 35 / 50 / 75 / 100% chance to drop everything twice, and the drops gather beside the plate. What bosses drop, immortal-grade spirit stones and equipment a creature picked up are never doubled.
# Wind-Fire Wheels
- Materials: rabbit's foot, 4 blaze rods.
- Right-click to switch them on or off. While on you move 30 / 50 / 75 / 100 / 150% faster, jump two blocks high and walk straight up whole blocks. Carrying them is enough, so your hands are free; without them it ends.
- Array eye: players inside move faster by the same amount.
# God-Striking Whip
- Materials: wither skeleton skull, 8 iron chains.
- A melee weapon with 8 / 10 / 13 / 16 / 20 damage, as fast as a sword. Right-click sweeps 5 blocks ahead for the same damage plus the attack of your realm.
- Bosses take half as much again.
- Array eye: only for killing arrays. They deal 20 / 30 / 45 / 60 / 80% more damage, and half as much again to bosses.
# Cosmos Ring
- Materials: gold block, 4 ender pearls.
- Right-click to throw it up to 24 blocks. It leaps between enemies, strikes up to 2 / 3 / 4 / 6 / 8 of them and returns. 6 / 8 / 11 / 14 / 18 damage plus the attack of your realm. The next throw waits until it is back.
- Array eye: only for killing arrays. Each strike leaps on to 1 / 1 / 2 / 3 / 4 enemies nearby for half the damage.
# Setting a core
- The Heaven-Turning Seal, the God-Striking Whip and the Cosmos Ring each take one inner core of a beast. The others take none.
- At the forge, put the treasure in as the main material and the core as the second, and press "Set the core". No spirit stone, no hammering.
- Set another and the old core comes back to you. Hammering again keeps the core.
- It works on every enemy you hit, and in the eye of an array as well; there, the ring only counts for the enemies it leaps to. A hit that does no damage adds nothing.
- Only the grade of the core matters (1 to 5), not the quality of the treasure:
- Metal: 10 / 15 / 20 / 30 / 40% more damage.
- Wood: heals you by 5 / 8 / 12 / 16 / 20% of the damage done. In an array it heals whoever set it up, while they are inside.
- Water: Slowness II for 2 / 2.5 / 3 / 3.5 / 4 seconds.
- Fire: burns for 3 / 4 / 5 / 6 / 8 seconds.
- Earth: holds for 0.5 / 0.75 / 1 / 1.25 / 1.5 seconds; not bosses or beast kings.""",
     ["ch7/refining_forge", "ch7/first_treasure", "ch7/core_inlaid", "ch7/nine_treasures"]),

    ("cultivation:flame_talisman", "符籙", "Talismans",
     """# 符案
- 合成：紙、墨囊、紙／木板、空、木板／木板、空、木板。
- 不是修煉路線，還沒修仙也能畫、也能用。不花靈氣，也沒有冷卻。
# 描符
- 左邊選一種符，中間的符紙上有淡色的筆順。按住左鍵，從編號處照著描，放開就是一筆結束。
- 描完看兩件事：離線多遠、漏掉多少，分成下品到仙品五種品質。不限時間，方向不拘，最後一筆放開前都能按「重來」。
- 不會失敗：畫得再歪也是下品，照樣能用。
- 每種符記住你畫過最好的一次，之後按「製作」就直接做出那個品質，一次最多 64 張。想要更好的再畫一次，畫差了也不會變差。
- 每次 8 張：紙 ×8、硃砂 ×1、專屬材料 ×1（天雷符要兩種），直接從背包拿。硃砂在硫磺洞裡很多；還沒找到時可以用紅石粉 ×4 代替。
# 丟出去，碰到什麼就貼在什麼上面
- 右鍵：往準心丟，最遠 32 格。
- 蹲下＋右鍵：貼在自己身上（神行符、隱身符）。
- 空手對自己貼的符按右鍵：撕下來，拿回一張。靈獸身上的要蹲下再按。
- 貼不上去的對象會提示，符會還給你。沒丟中會變成掉落物。
- 只傷敵人，不傷玩家、寵物、召喚物和城市居民，也不破壞方塊。
# 五行符
貼在敵人身上，1 秒後發動。貼在方塊上就是陷阱，敵人走近 2 格就發動；陷阱會一直留著，不限數量。
- 傷害：下品到仙品 12／16／22／30／40，再加上境界的攻擊力。青藤符、玄冰符是六成，鎮岳符兩次各六成。
- 金芒符（鐵錠）：往四面射出 12 道金刃，飛 6 格，穿透敵人。
- 青藤符（藤蔓）：纏住 4 格內的敵人 3 秒，替你回復造成傷害的一半。纏不住 Boss 和妖王，照樣有傷害。
- 玄冰符（雪球）：4 格內的敵人受傷並緩速 5 秒。丟到水面會結出 9×9 的冰，過一陣子會融化。
- 爆炎符（火藥）：4 格內爆炸，並點燃敵人。
- 鎮岳符（磚塊）：把 4 格內的敵人震上天，落地時再受一次傷害。Boss 和妖王不會飛起來，照樣受兩次傷害。
- 疊符：第一張貼上後 1 秒內，再貼同種的符會一起發動。每多一張傷害 +50%，範圍 +0.5 格，最多 8 格。
- 連鎖：發動時，範圍內其他敵人身上的五行符也跟著發動。
- 敵人剛受傷時有短暫無敵，所以疊起來一次爆，比一張一張丟強得多。
# 萬符齊發
拿著一疊五行符按住右鍵：先丟出一張，按滿 1 秒後符開始繞著你轉，最多 32 張。放開就飛向 24 格內看得到的敵人，由近到遠平均分配。
- 符在飛出去之前都還在手上，切換物品或中途放開都不會少。附近沒有敵人時不會飛出去。
- 飛到一半目標死了會改找別的，找不到就回到你的背包。
# 組合
兩種符先後貼在同一個敵人、或同一個方塊的同一面，就變成新的效果。一共八種，符案右上角的「組合」頁會提示其中一種符，發動過就寫出名稱與效果。
- 在敵人身上湊成就立刻發動；在方塊上變成一張組合陷阱，敵人走近才發動。撕下陷阱會拿回每一張。
- 定身符、攝心符、神行符平常不能貼方塊，但方塊上已有湊得起來的符時可以丟上去。
- 巨靈符、神行符、隱身符也可以直接丟到已經貼了另一半的敵人身上。
- 先疊了好幾張同種五行符，全部一起算進組合。品質取最高的一張。
- 不是每種都能兩邊用：有兩種只能貼在敵人身上，有一種只能貼在方塊上。
- Boss 和妖王只會受傷，不會被吸走、凍住、攝心、傳送或撞飛。
# 高階符
- 天雷符（避雷針、中品靈石）：貼法和五行符一樣，也能當陷阱、疊符、連鎖。召來一道天雷，傷害 36／48／66／90／120 再加上境界攻擊力的三倍，然後彈到 6 格內最近的 4 個敵人。不會點火，也不是天劫：沒有雷淬。不能組合，也不能萬符齊發。
- 鎮妖符（任一顆內丹，從低階的開始用）：只對妖獸有用。定住 15 秒，妖王 3 秒，出招到一半也會停下來；期間受到的傷害 +30%。妖王掙脫後 15 秒內不會再被定住。品質沒有影響。
# 控制符
貼在敵人身上，下品到仙品的時間不同。對 Boss 和妖王沒有作用，會提示，符也會還給你。
- 定身符（線）：站住不動、不能傷人，4／5／6／8／10 秒。被打不會解除。
- 攝心符（靈魂沙）：替你打別的怪，20／25／30／40／60 秒。牠打倒的算你的。
# 輔助符
效果中再貼一張是重新計時，不會疊加。死亡時效果消失。
- 神行符（糖）：貼在自己、別的玩家或靈獸身上。速度 +80%、跳 3 格高、不會摔傷，60／80／100／120／180 秒。和風火輪取較高的，不相加。騎著靈獸時加的是陸上的速度。
- 隱身符（發酵蜘蛛眼）：貼在自己或別的玩家身上。怪物看不見你，60／80／100／120／180 秒；一攻擊就現形，丟符打人也算。陷阱發動不算。
- 巨靈符（骨塊）：貼在靈獸身上。體型和傷害 1.5 倍，30／40／50／60／90 秒；放不下時只加傷害。
- 傳送符（終界珍珠）：貼在方塊上。同一個維度、128 格內的兩張自動配成一對，走上去就到另一邊，可以一直用。撕掉一邊，另一邊就等下一張。靈獸會跟過去，怪物不行。品質沒有影響。
# 其他
- 封印陣裡的怪物不受符影響；被定身符或鎮魂鐘定住的照樣會受傷。
- 雷池和劍廊的試煉中，傳送符和神行符沒有作用，用傳送符做的組合陷阱也一樣。
- 拿著符對靈獸按右鍵是丟符，不會騎上去。
- 符打倒的敵人算你的，掉落物、經驗、靈魂和形態照拿。""",
     """# The talisman desk
- Recipe: paper, ink sac, paper on top; below it two planks on the left and two on the right.
- It is not a path: you can draw and use talismans without cultivating. They take no qi and have no cooldown.
# Drawing
- Pick a talisman on the left. The paper in the middle shows its strokes in a pale colour. Hold left click and trace each one from its number; letting go ends the stroke.
- What counts is how far you were off the line and how much you missed. That gives one of five qualities, from low to immortal grade. Take your time, draw in either direction, and start over as often as you like before the last stroke ends.
- It never fails: even the most crooked one is low grade and works.
- Your best drawing of each kind is remembered. After that a button makes more of that quality, up to 64 at a time. Draw again for a better one; a worse one changes nothing.
- 8 sheets take 8 paper, 1 cinnabar and 1 material of its own (Thunder takes two), straight from your inventory. Sulfur caves are full of cinnabar; until you find one, 4 redstone dust will do.
# Throw it, and it sticks to whatever it hits
- Right-click: throw it where you look, up to 32 blocks.
- Sneak and right-click: use it on yourself (Swiftness and Stealth).
- Right-click your own talisman with an empty hand: tear it off and get it back. Sneak to tear one off a spirit pet.
- When it cannot stick to something you are told so and get it back. When it hits nothing it drops as an item.
- Only enemies are hurt, never players, pets, summons or residents of a city, and no block breaks.
# Element talismans
On an enemy they go off after 1 second. On a block they are traps that go off when an enemy comes within 2 blocks. Traps stay until then, as many as you like.
- Damage from low to immortal grade: 12/16/22/30/40, plus the attack of your realm. Vines and Frost do 60% of that, Mountain 60% twice.
- Blades (iron ingot): 12 blades fly 6 blocks in all directions, through enemies.
- Vines (vine): holds enemies within 4 blocks for 3 seconds and heals you by half of the damage. Bosses and beast kings are hurt but not held.
- Frost (snowball): hurts enemies within 4 blocks and slows them for 5 seconds. Thrown at water it makes 9×9 ice that melts after a while.
- Flame (gunpowder): bursts over 4 blocks and sets enemies on fire.
- Mountain (brick): throws enemies within 4 blocks up and hurts them again when they land. Bosses and beast kings stay on the ground but are hurt twice as well.
- Stacking: more of the same kind within 1 second of the first go off together. Each one adds 50% damage and half a block of range, up to 8 blocks.
- Chains: element talismans on other enemies in range go off as well.
- An enemy that was just hurt is safe for a moment, so a stack that goes off at once does far more than one after the other.
# A volley
Hold right-click with a stack of one of these five: one flies at once, and after a second up to 32 begin to circle around you. Let go, and they spread over the enemies you can see within 24 blocks, the nearest first.
- They stay in your hand until they fly, so switching items or letting go too early costs nothing. Without an enemy they do not fly.
- When an enemy dies before they arrive they look for another one, or return to your inventory.
# Combinations
Two kinds on the same enemy, or on the same side of a block, become something new. There are eight. The Combinations page of the desk (top right) gives away one of the two; once you have set one off it shows the name and what it does.
- On an enemy they go off at once. On a block they become one trap that waits for an enemy. Tearing it off gives every sheet back.
- Binding, Charm and Swiftness do not stick to blocks, unless the other half is already there.
- Giant, Swiftness and Stealth can be thrown at an enemy that already wears the other half.
- A whole stack of one element counts. The best quality among them decides.
- Not all of them work on both: two are for enemies only, one for blocks only.
- Bosses and beast kings are only hurt, never pulled, frozen, charmed, carried off or thrown.
# High talismans
- Thunder (lightning rod, middle-grade spirit stone): sticks like the five elements and can be a trap, stacked and chained. Lightning strikes for 36/48/66/90/120 plus three times the attack of your realm, then leaps to the 4 nearest enemies within 6 blocks. It sets no fires and is no tribulation: it tempers nobody. It neither combines nor flies in a volley.
- Quelling (any inner core, the lowest grade first): only for spirit beasts. Holds them for 15 seconds and kings for 3, even in the middle of a move; they take 30% more damage meanwhile. A king that broke free cannot be held again for 15 seconds. The quality makes no difference.
# Control talismans
For enemies. The time grows from low to immortal grade. They do nothing to bosses and beast kings: you are told so and get them back.
- Binding (string): it cannot move or hurt anyone for 4/5/6/8/10 seconds, even when it is hit.
- Charm (soul sand): it fights other monsters for you for 20/25/30/40/60 seconds. What it brings down counts as yours.
# Support talismans
Another one starts the time again; they do not add up. Death ends them.
- Swiftness (sugar): for yourself, other players and spirit pets. 80% faster, jumps 3 blocks high, no fall damage, for 60/80/100/120/180 seconds. Together with the Wind Fire Wheels the better one counts. On a pet it adds to its speed on land.
- Stealth (fermented spider eye): for yourself and other players. Monsters cannot see you for 60/80/100/120/180 seconds, or until you attack; throwing a talisman at an enemy counts, a trap going off does not.
- Giant (bone block): for spirit pets. 1.5 times the size and damage for 30/40/50/60/90 seconds; without enough room only the damage.
- Passage (ender pearl): for blocks. Two within 128 blocks in one dimension become a pair: step on one to come out of the other, as often as you like. Tear one off and the other waits for the next. Spirit pets come along, monsters do not. The quality makes no difference.
# Good to know
- Monsters inside a sealing array are not affected. Those held by a binding talisman or the Soul Bell still take damage.
- During the trials of the thunder pool and the sword gallery, Passage and Swiftness do nothing, and neither does a combined trap made with Passage.
- Right-clicking a spirit pet with a talisman throws it instead of mounting.
- What talismans bring down counts as yours: drops, experience, souls and forms.""",
     ["ch7/first_talisman", "ch7/talisman_stack", "ch7/talisman_trap", "ch7/talisman_combo", "ch7/all_combos", "ch7/immortal_talisman"]),

    ("cultivation:flame_fox_spawn_egg", "妖獸與內丹", "Beasts and Cores",
     """# 妖獸
野外遊蕩的敵人，五行各一種，分一到五階。名牌寫著階數，階數越高，體型越大、身上的光紋越亮。還沒修仙也能打。
- 平均十分鐘出現一隻，在你周圍 24～48 格，日夜都有；附近同時最多一隻。洞天和礦世界裡沒有。
- 還沒修仙的人附近只有一階。
- 主世界：一階 70%、二階 25%、三階 5%。地獄：二階 50%、三階 40%、四階 10%。終界：三階 40%、四階 45%、五階 15%。
- 生命（一到五階）30、70、150、300、500；攻擊 4、8、13、20、30。
- 靠近 16 格內才會注意到你，不攻擊村民和動物，招式不破壞也不點燃方塊。
# 五種妖獸
每種都有一招，出招前會停下來準備，看到就躲開。
- 裂金狼（金）：連續撲咬，再揮出一道金色爪風。
- 纏藤蛛（木）：吐出藤蔓，纏住你 2 秒。
- 玄水龜（水）：縮進殼裡減傷 70%，再推出一道水浪。
- 赤焰狐（火）：拋出三團狐火，抗火藥水有效。
- 搬山熊（土）：站起來拍地，石刺往前方竄出。
# 內丹
打倒妖獸必定掉一顆內丹，屬性和階數跟牠一樣。同屬性同階的可以疊在一起。
# 吞服
手持按住右鍵。蹲下時連續吞，沒有用處時自己停下，不會浪費。
- 修為（一到五階）：50、150、400、1000、2500，剛好是同階境界所需的十分之一。
- 法修：多得該屬性的靈氣 20、40、60、90、120。
- 劍修：多得和修為一樣多的劍意。
- 煉魂：帶著魂幡時，多得 1～5 個該種妖獸的靈魂。
- 體修：該屬性的淬體多 20、50、100、200、400。
- 魔修：算吞丹藥；成為天魔後沒有用處。
- 丹修：不能吞，拿去煉丹。
- 分身得到兩倍的修為。
# 煉丹
- 內丹可以代替靈草。在煉丹畫面點靈草右邊的內丹格，選屬性和階數。
- 一到五階最高煉到三、五、六、八、九品。
- 內丹自己的屬性不用再付元素：用火內丹煉渡劫丹，只要付金和土。
- 不是丹修，最高還是三品。
- 放進五行鼎，換成該屬性的元素 16、48、128、320、768。內丹不能換成 EMC。
# 嵌進法寶
- 番天印、打神鞭、乾坤圈可以在煉器台嵌一顆內丹，打中敵人時多一個效果：金加傷害、木回血、水緩速、火點燃、土定身。數值見「煉器與法寶」。
# 其他
- 拿內丹對靈獸按右鍵可以餵牠升級，見「靈獸」。
- 丹修的「收妖」收進妖獸，除了元素還會留下內丹。
- 妖獸的靈魂只要一個就能凝成主魂。
- 妖獸不能變身。
- 不想殺牠，可以收服成靈獸，見「靈獸」。""",
     """# Spirit beasts
Enemies that roam the wild, one for each element, in five grades. The name tells the grade; the higher it is, the larger the beast and the brighter its markings. You can fight them without cultivating.
- One appears every ten minutes on average, 24 to 48 blocks from you, day or night, and never two near each other. There are none in the grotto or the Mine World.
- Around players who do not cultivate only grade 1 appears.
- Overworld: grade 1 70%, 2 25%, 3 5%. Nether: grade 2 50%, 3 40%, 4 10%. End: grade 3 40%, 4 45%, 5 15%.
- Health (grade 1 to 5) 30, 70, 150, 300, 500; attack 4, 8, 13, 20, 30.
- They notice you within 16 blocks, leave villagers and animals alone, and never break or burn blocks.
# The five kinds
Each has one move and stops to prepare it. That is the time to step aside.
- Goldrend Wolf (metal): pounces again and again, then sends a golden claw wind.
- Vine Spider (wood): spits a vine that holds you for 2 seconds.
- Darkwater Turtle (water): hides in its shell, taking 70% less damage, then pushes out a wave.
- Flame Fox (fire): throws three balls of fox fire; fire resistance helps.
- Mountain Bear (earth): stands up and slams the ground, and spikes run ahead of it.
# Inner cores
Every beast leaves one core of its own element and grade. Cores of the same element and grade stack.
# Swallowing
Hold right-click. Sneak to swallow one after another; it stops by itself when there is nothing left to gain.
- Cultivation (grade 1 to 5): 50, 150, 400, 1000, 2500, a tenth of what the realm of that grade needs.
- Spell path: also 20, 40, 60, 90, 120 spirit energy of the element.
- Sword path: as much sword intent as cultivation.
- Soul path: with a banner on you, 1 to 5 souls of that beast.
- Body path: 20, 50, 100, 200, 400 tempering of the element.
- Demonic path: counts as a pill; of no use to a Heavenly Demon.
- Alchemy path: cannot swallow them. Brew with them instead.
- An avatar gains twice the cultivation.
# Brewing
- A core can take the place of the herb. Click the core slot right of the herbs and pick an element and grade.
- Grades 1 to 5 reach pills of grade 3, 5, 6, 8, 9.
- The core's own element costs nothing: with a fire core a Tribulation Pill takes only metal and earth.
- Without the alchemy path grade 3 is still the limit.
- In the Five-Element Ding a core becomes 16, 48, 128, 320, 768 of its element. It cannot be turned into EMC.
# Setting them into treasures
- At the refining forge the Heaven-Turning Seal, the God-Striking Whip and the Cosmos Ring take one core, which adds to every hit: metal more damage, wood healing, water slowness, fire burning, earth a short hold. The numbers are under "Refining and Treasures".
# More
- Right-click a spirit pet with a core to feed it, see "Spirit Pets".
- An alchemist's Capture leaves the core as well as the elements.
- A single soul of a beast is enough for a main soul.
- Nobody can shapeshift into a beast.
- Instead of killing a beast you can tame it, see "Spirit Pets".""",
     ["ch7/first_beast", "ch7/core_used", "ch7/great_beast"]),
    ("cultivation:spirit_pet_ring", "靈獸", "Spirit Pets",
     """# 收服
把野外的妖獸收成靈獸，跟著你、幫你打、讓你騎。還沒修仙也可以。
- 先做一個靈獸環：拴繩＋4 個金錠，不限擺法。不會用掉。
- 把妖獸打到生命 30% 以下，拿著環對牠按右鍵，12 格內一定成功。
- 環拿在主手或副手時，你和你的召喚物打不死妖獸，最後一擊會留 1 點生命。想要內丹就把環收起來。
- 摔落、別的玩家和其他傷害照常會打死牠。
- 收服時幾階就是幾階，不掉內丹。妖王和試煉的妖獸不能收服。
- 數量不限，同種可以養很多隻。
# 按鍵
- 按一下 G：召喚或收回選定的靈獸。
- 按住 G：打開靈獸欄。還沒有靈獸時，按一下就會打開。
- 對靈獸按右鍵：騎上去。蹲下：下來。
- 拿內丹對靈獸按右鍵：餵牠。
# 靈獸欄
左邊點一隻來選定牠，右邊看牠的能力。
- 出戰／收回：一次只能帶一隻。
- 改名：輸入後按 Enter；清空就恢復原名。
- 協助：只打你在打的，和正在打你或牠的。主動：還會自己找附近的敵人。
- 身形縮小：平時變成一階的大小，方便進屋，強度不變。騎上去時恢復。
- 餵內丹：點一下餵一顆，按住 Shift 點餵到滿級。收回中也能餵，倒下休息時要等牠恢復。
- 右邊列出七項技能，暗色的是還沒學會的；游標移上去看完整說明。
- 放生：按兩次，換回一顆同屬性同階的內丹。
# 等級與進化
共 50 級，每 10 級一階。升到 11、21、31、41 級時進化，身體變大、光紋更亮，並補滿生命；50 級長成妖王型態。
- 餵內丹：一到五階給 50、150、400、1000、2500 經驗，同屬性兩倍。拿著內丹對牠按右鍵餵一顆，按住會一直餵；蹲下按右鍵把手上那疊餵到用完或滿級。
- 一起打怪：靈獸在場時，你、牠或你的召喚物打倒怪物，得到那隻怪物生命上限一半的經驗。牛羊不算。
- 每升一級需要的經驗，一到五階是 50、150、400、1000、2500。
- 每階第一級的生命是 30、70、150、300、500，攻擊是 4、8、13、20、30，中間每級平均成長。妖王型態是 1000 和 45。
- 滿級後不會再吃內丹，也不會浪費。
- 進化時旁邊放不下，會先維持原來的大小，到空曠處再變大。
# 每階的技能
收服高階的妖獸，牠一開始就會那一階以下的全部技能。
- 一階：自己的招式和騎乘特長。
- 二階（護主）：出戰時和你在同一個維度、24 格內有效，騎著也算。
- 裂金狼：你的劍、打神鞭和拳頭傷害 +15%，法術和飛劍不加。
- 纏藤蛛：你傷到的敵人緩速 2 秒。
- 玄水龜：替你承受敵人 30% 的傷害；天雷、摔落和環境傷害不分擔。
- 赤焰狐：你不怕火和岩漿。體修這時不能用火淬體。
- 搬山熊：你不會被擊退。
- 三階（強化）：狼的撲咬從三次變六次；蛛連目標旁 4 格內的敵人一起纏住；龜的水浪變成一整圈；狐火從三團變六團；熊的石刺從一排變三排。
- 四階（連發）：招式的間隔減半。
- 五階（踏空）：可以騎著飛，見「踏空飛行」。
- 50 級（妖王）：輪流使用自己和另一種靈獸的招式，在靈獸欄按按鈕換借哪一種。身上有金色光紋，名字前面加上「妖王」。
# 踏空飛行
五階以上的靈獸才會。
- 騎著時在空中連按兩下跳躍起飛，從地面連按兩下也可以。
- 按住跳躍上升，蹲下下降，往前按住衝刺快一倍，和御劍一樣快。
- 再連按兩下跳躍，或碰到地面，就結束飛行。飛行中蹲下不會下來，落地後才會。
- 飛行中照樣出招。目標離地面太高時，水浪和石刺會換成爪擊。
- 赤焰狐在空中按住跳躍仍是滑翔，纏藤蛛攀牆時按一下跳躍仍會放開，玄水龜在水中按跳躍仍是上浮。
# 跟隨與戰鬥
- 生命和攻擊由等級決定，招式和野生的妖獸相同，三階起更強。
- 離你太遠或卡住時會傳到你身邊；換維度、進出洞天和秘境都會跟來。
- 不打玩家、你的其他召喚物和城市居民。牠打倒的都算你的。
- 5 秒沒受傷後，每秒回復 2% 生命；收回時每秒 5%。
- 倒下不會死，10 秒後滿血，可以再召喚。
- 渡劫和雷池試煉時自動收回，結束後自己回來。登出時收回，登入後再按 G。
- 藤蔓纏不住 Boss 和妖王，傷害照常。
# 騎乘
往哪裡看就往哪裡走，你照樣可以攻擊和施法，靈獸也會放招式。騎著和剛下來時都不會摔傷，1 格高的方塊直接走上去。
- 裂金狼：每秒 14 格，按住衝刺再快一半。
- 赤焰狐：每秒 12 格。跳 4 格高，在空中按住跳躍會滑翔；能走在岩漿上，你不怕火。
- 纏藤蛛：每秒 10 格。面向牆壁前進就會爬上去，後退往下，停下來會攀住，跳躍離開牆面。
- 搬山熊：每秒 9 格。走得上 2 格高；衝刺時撞開並撞傷敵人。
- 玄水龜：陸上每秒 6 格，水中 16 格。水中往視線方向游，你能呼吸、看得清楚。
- 二到五階的速度是 1.1、1.2、1.3、1.5 倍。
- 御劍、坐飛舟、打坐、扎馬步、法天象地和變身前會先下來。劍廊要自己走。""",
     """# Taming
Turn wild spirit beasts into pets that follow you, fight for you and carry you. You need not cultivate.
- Craft a Spirit Pet Ring: a lead and 4 gold ingots, in any order. It is never used up.
- Bring a beast below 30% health and right-click it with the ring. Within 12 blocks it always works.
- While the ring is in either hand, neither you nor your summons can kill a beast: the last blow leaves it 1 health. Put the ring away when you want the core.
- Falls, other players and any other harm still kill it.
- It keeps its grade and leaves no core. Beast kings and the beasts of a trial cannot be tamed.
- Have as many as you like, also several of one kind.
# Keys
- Tap G: call the chosen pet or send it back.
- Hold G: open the list of pets. While you have none, a tap opens it too.
- Right-click a pet: ride it. Sneak: get off.
- Right-click a pet with an inner core: feed it.
# The list
Click a pet on the left to choose it; the right side shows what it can do.
- Call / Send back: one at a time.
- Rename: type a name and press Enter. An empty name restores the old one.
- Helping: it only fights what you fight and whoever attacks you or it. Hunting: it also looks for enemies nearby.
- Small size: as small as a first grade beast, to fit through doors, and just as strong. It grows back while you ride.
- Feed cores: click for one, Shift-click to feed until the highest level. This also works while it rests with you, but not in the seconds after it has fallen.
- The right side lists its seven skills. Dim ones are not learned yet; point at one to read all of it.
- Set free: click twice. You get a core of its element and grade.
# Levels and evolving
There are 50 levels, ten to a grade. At levels 11, 21, 31 and 41 a pet evolves: it grows, glows brighter and heals completely. At level 50 it takes the form of a king.
- Cores give 50, 150, 400, 1000 and 2500 experience for grades 1 to 5, twice that for its own element. Right-click it with a core to feed one, or hold the button to go on; sneak and right-click to feed the whole stack in your hand, as far as it is of use.
- Fighting together: while the pet is out, every monster that you, it or your summons bring down gives half that monster's full health as experience. Cows and sheep do not count.
- A level takes 50, 150, 400, 1000 or 2500 experience in grades 1 to 5.
- The first level of each grade has 30, 70, 150, 300 and 500 health and 4, 8, 13, 20 and 30 attack, and it grows evenly in between. A king has 1000 and 45.
- At the highest level it eats no more cores, so none are wasted.
- Where there is no room to grow it keeps its size until it reaches open space.
# Skills of each grade
A beast tamed at a high grade knows everything up to that grade from the start.
- Grade 1: its own move and its gift as a mount.
- Grade 2 (Guard): works while it is out, in your dimension and within 24 blocks, also while you ride.
- Goldrend Wolf: +15% damage with your sword, the God Whip and your fists, not with spells or flying swords.
- Vine Spider: whoever you hurt is slowed for 2 seconds.
- Darkwater Turtle: takes 30% of the damage enemies do to you, but not of heavenly thunder, falls or the surroundings.
- Flame Fox: neither fire nor lava hurts you. The body path cannot temper itself in fire meanwhile.
- Mountain Bear: nothing knocks you back.
- Grade 3 (Honed): the wolf pounces six times instead of three; the vines also hold enemies within 4 blocks of the target; the wave runs in a full circle; six fox fires instead of three; three rows of spikes instead of one.
- Grade 4 (Swift): its move comes twice as often.
- Grade 5 (Sky): it carries you through the air, see "Flight".
- Level 50 (King): takes turns between its own move and that of another kind, which you choose with the button in the list. It has golden lines, and "King" in front of its name.
# Flight
For pets of grade 5.
- While riding, press jump twice in mid-air to take off. Twice from the ground works as well.
- Hold jump to rise, sneak to sink, sprint to go forward twice as fast. It is as fast as sword flight.
- Press jump twice again, or touch the ground, to stop. Sneaking does not get you off until you have landed.
- It goes on fighting in the air. When the target is too far above the ground, a swipe replaces the wave and the spikes.
- Holding jump still makes the fox glide, one press still lets the spider go of its wall, and in water jump still makes the turtle rise.
# At your side
- Its level decides health and attack. Its move is that of the wild beast, and stronger from grade 3 on.
- When it is too far away or stuck it appears beside you. It follows you into other dimensions, the grotto and secret realms.
- It never attacks players, your other summons or residents of a city. What it kills counts as yours.
- After 5 seconds without harm it heals 2% a second, and 5% while it rests.
- It never dies: 10 seconds after falling it is back at full health.
- It leaves during tribulations and the thunder pool and returns by itself. It goes to rest when you log out; press G after logging in.
- Its vines do not hold bosses or beast kings, but still hurt them.
# Riding
It goes where you look. You can still attack and cast, and it uses its own move. Neither riding nor getting off causes fall damage, and it walks up single blocks.
- Goldrend Wolf: 14 blocks a second, half as fast again while sprinting.
- Flame Fox: 12 blocks a second. Jumps 4 blocks high; hold jump in the air to glide. Walks on lava, and you do not burn.
- Vine Spider: 10 blocks a second. Walk at a wall to climb it, back to climb down; it holds on when you stop, and jumping lets go.
- Mountain Bear: 9 blocks a second. Walks up 2 blocks; while sprinting it knocks enemies aside and hurts them.
- Darkwater Turtle: 6 blocks a second on land, 16 in water. Swims where you look, and you breathe and see clearly.
- Grades 2 to 5 are 1.1, 1.2, 1.3 and 1.5 times as fast.
- You get off before sword flight, the flying boat, meditation, the horse stance, the giant form and shapeshifting. The sword gallery has to be walked.""",
     ["ch7/first_pet", "ch7/ride_pet", "ch7/pet_evolved", "ch7/pet_king", "ch7/five_pets"]),
    ("cultivation:gate_core", "秘境", "Secret Realms",
     """# 石門
主世界的地面上，大約每六百格就有一座半塌的石門。晚上它會射出一道光柱，很遠就看得到：沒開過的是淡青色，開過的是秘境屬性的顏色。
- 右鍵橫樑中間的核心，選一到五階，按「開啟」。門裡出現漩渦後走進去，不限境界，不用門票。
- 核心上亮幾格就是幾階。屬性、試煉和島嶼每次隨機。
- 同一座石門永遠通往同一座秘境，拿過的東西不會再長。打開石門按「重開」就換一座全新的，也可以換階數；裡面的東西會全部消失，所以要按兩次。
- 用鎬子挖下核心，整座石門會收成一個物品，秘境跟著它走。放在地上就重新立起來，洞天裡也可以。需要寬 9、高 7、深 3 的空地。
- 有人在裡面時，不能重開，也不能挖走。
# 裡面有什麼
八到十二座浮空島，用橋連著，每座都走得到；想飛、想傳送、想挖都可以。
- 入口：回程的漩渦。掉進虛空會回到這裡，不會受傷。
- 妖獸島四到六座：每座二到四隻同階妖獸，七成是秘境的屬性。
- 藥圃一到兩座：成熟的靈草，有一隻妖獸看守。
- 試煉一座：通過後出現寶箱。
- 前輩洞府：一半的機會有，箱子裡有傳承玉簡。
- 主殿一座：妖王鎮守。
五種景觀：金是劍塚、木是古林、水是寒潭、火是熔谷、土是石林。
# 三種試煉
右鍵試煉碑開始。失敗沒有懲罰，馬上可以再試。
- 劍廊：從一頭走到另一頭，碰到飛劍就回到起點，不會受傷。兩排劍之間是安全的。
- 雷池：碰了石碑後，待在圈裡撐過 10 道天雷。每道 6／8／10／14／20 點傷害（一到五階），躲避和各種擋雷的方法都有用，體修照樣能雷淬。離開圈子或生命快歸零就算失敗，失去的生命會還給你。渡劫丹在這裡沒有作用，也不會被用掉。
- 守碑：三波妖獸（2、2、3 隻）來撞石碑，石碑的血條歸零就算失敗。牠們會打人，但不掉內丹。
# 妖王
原版動物的三倍大，會用自己的招式，還有從別種妖獸學來的一招。
- 一到五階的生命是 60／140／300／600／1000，攻擊是 6／12／20／30／45。
- 生命剩一半時狂暴，出招更密、跑得更快。
- 一次攻擊最多打掉 5% 生命。
- 每多一個人，生命多 50%，最高 1000。五階已經到頂，改成一次最多打掉 4%／3%／2.5%（兩人、三人、四人以上）。
- 所有人離開主殿，牠就回到王座，生命全滿。
- 不能收妖，困陣和幻陣對牠的效果和其他 Boss 一樣。牠的靈魂可以凝成主魂。
# 寶物
打過妖王的每個人各拿一份，直接進背包；當時死了或離線，回來就會收到。
- 同階內丹 3 顆，同階靈石 4 顆（五階是仙品靈石 1 顆）。
- 25%：一件隨機法寶，品質等於階數。
- 25%：一座隨機丹爐，一到五階是二／四／六／七／八品。
路上和試煉的寶箱有靈草、丹藥、靈石、煉器和丹爐的材料。
# 傳承玉簡
拿著按右鍵：得到目前境界所需修為的一半，還有前輩的一句話。丹修改為學會煉成一種自己品級的丹藥。
# 小事
- 在秘境裡死掉，東西留在原地，不會消失，也不怕岩漿和虛空，回去撿就好。
- 秘境裡可以按 U 回洞天，再按一次回到原來的位置。離開時秘境被重開了，就回到石門旁邊。
- 秘境裡不能渡劫，傳送陣也不通秘境。""",
     """# Gates
About every six hundred blocks a half-ruined stone gate stands on the ground of the Overworld. At night a pillar of light rises from it: pale while nobody has opened it, later in the colour of its realm.
- Right-click the core in the middle of the lintel, choose a grade from 1 to 5 and press Open. Walk into the vortex that appears. There is no required realm and no ticket.
- The core shows as many lit marks as the realm has grades. Element, trial and islands are left to chance.
- A gate always leads to the same realm, and what you took does not grow back. Open Anew replaces it with a new one, of another grade if you like. Everything inside is lost, so it takes two clicks.
- Mine the core with a pickaxe and the whole gate becomes one item that keeps its realm. Place it to raise the gate again, in your grotto as well. It needs a space 9 wide, 7 high and 3 deep.
- While someone is inside, the gate can neither be opened anew nor mined.
# What is inside
Eight to twelve floating islands joined by bridges; every one can be walked to. Flying, teleporting and digging are all allowed.
- Entrance: the vortex back. Whoever falls into the void lands here, unhurt.
- Four to six beast islands: two to four beasts of the realm's grade each, seven in ten of its element.
- One or two herb gardens: ripe herbs with a beast on guard.
- One trial: a chest appears when you pass.
- An elder's cave, half of the time: its chest holds a jade slip.
- One palace with the beast king.
Five landscapes: sword graves for metal, an ancient forest for wood, cold pools for water, a molten valley for fire and a stone forest for earth.
# Three trials
Right-click the stele to begin. Failing costs nothing and you may try again at once.
- Sword Gallery: walk from one end to the other. A sword that touches you sends you back to the start, unhurt. Between two rows you are safe.
- Thunder Pool: touch the stele and stay in the ring for 10 strikes of 6/8/10/14/20 damage (grades 1 to 5). Dodging and every kind of shelter work, and body cultivators are tempered. Leaving the ring or running out of health ends it, and the health you lost comes back. Tribulation pills do nothing here and are not used up.
- Guarding the Stele: three waves of beasts (2, 2, 3) attack the stele; when its bar is empty you have failed. They fight back but leave no cores.
# The beast king
Three times as large as the vanilla animal, with its own move and one it learned from another kind.
- Health for grades 1 to 5: 60/140/300/600/1000. Attack: 6/12/20/30/45.
- At half health it is enraged: faster, with less rest between moves.
- One hit takes 5% of its health at most.
- Every further player adds 50% health, up to 1000. Grade 5 is already there; instead one hit takes 4%/3%/2.5% at most (two, three, four or more players).
- When everybody leaves the palace it returns to its throne with full health.
- It cannot be captured, and binding and illusion arrays treat it like any other boss. Its soul can become a main soul.
# The hoard
Everyone who hit the king gets a share of their own, straight into the inventory; whoever is dead or offline receives it on their return.
- 3 cores and 4 spirit stones of its grade (1 immortal stone for grade 5).
- 25%: a random treasure whose quality equals the grade.
- 25%: a random cauldron of grade 2/4/6/7/8 for realms of grade 1 to 5.
Chests along the way and from the trial hold herbs, pills, spirit stones and materials for treasures and cauldrons.
# Jade slips
Right-click with one in your hand: half the cultivation your current realm needs, and a few words from the elder. An alchemist instead learns a kind of pill of their own grade.
# Good to know
- If you die inside, your things stay where they fell. They never vanish, and neither lava nor the void takes them.
- Press U in a realm to visit your grotto and again to return to the same spot. If the realm was opened anew meanwhile, you arrive beside its gate.
- No tribulations inside, and teleport arrays do not reach into a realm.""",
     ["ch7/secret_realm", "ch7/secret_trial", "ch7/beast_king"]),

    ("cultivation:tea_tree_seed", "靈植園", "Spirit Garden",
     """# 種子從哪裡來
- 悟道茶樹：秘境的藥圃旁有一個箱子。木屬性秘境一定有，其他屬性一成。
- 劍竹：裂金狼掉落；通過秘境劍廊的寶箱一定有。
- 月華蓮：玄水龜掉落；釣魚有 2% 機率。
- 赤霞楓：赤焰狐掉落；地獄要塞的寶箱有 15% 機率。
- 人參果樹：搬山熊掉落；五階秘境主殿的寶箱一定有。
- 妖獸掉種子的機率，一到五階是 5／8／12／20／35%。參天的靈植每天有 20% 機率自己結一顆同種的種子，最多存 3 顆。
# 種下與成長
- 種在泥土類的方塊上。月華蓮要對著水面種。秘境裡不能種。
- 五個階段：種子、幼苗（10 分鐘）、小樹（40 分鐘）、大樹（100 分鐘）、參天（180 分鐘），都從種下開始算。
- 走開也會長，回來時補上。洞天裡 3 倍快，聚靈陣再加上去。
- 只會長進空氣和草叢，絕不蓋掉你的建築。上方被擋住會停下來，清出空間就繼續長。
- 靈植少了一塊會慢慢補回來；你放進缺口的方塊會留著。
- 空手對靈根、樹幹或葉子按右鍵：有東西成熟就全部收下，沒有就顯示狀態。
# 長得更快
- 拿靈石對靈根按右鍵：下品 5 分鐘、中品 15、上品 45、極品 120 分鐘份的成長。仙石不收。
- 拿內丹對靈根按右鍵：直接升一階，同五行升兩階，不看內丹階數。
- 玉淨瓶倒一次，8 格內的靈植多長 1 分鐘。
# 搬家
連挖兩次靈根，整棵樹收成一個樹種，種類、階段和年歲都保留，種下後很快長回原樣。你蓋的樹屋會留在原地。
參天滿 100 天叫百年，1000 天叫千年。
# 雜交
- 兩棵不同的靈植都長到大樹以上，相距 12 格內，5 分鐘後會在中間長出一株幼苗。只有上面五種野生的能當親代。
- 兩種靈植配出來的結果永遠一樣，一共十種組合。配出什麼要自己試。
- 中間要有空的土地，有些品種要長在水面上。沒地方長就先等著，空手對親代按右鍵會說原因。
- 想再要一株：對其中一棵的靈根餵任何一顆靈石（仙品除外），重新等 5 分鐘。附近有好幾對時，先長圖鑑裡還沒有的。
- 新品種一樣能搬家、餵食、記年歲，參天後也會結自己的種子。
# 靈植圖鑑
蹲下、空手對任何靈根按右鍵打開。列出五種靈植和十種組合，沒試過的顯示「？」。每個人各記各的；親代是你種的，長出來的就記在你的圖鑑裡。
# 新品種的本事
- 建木：大樹以上，空手對靈根按右鍵升到樹頂，在樹頂按右鍵下來。同一個世界有別棵建木時會跳出清單，可以直接過去。大樹約 40 格高，參天約 80 格，世界高度不夠就會停住。
- 葫蘆藤：會爬架子。架子是柵欄、柵欄門、牆、鐵欄杆、鎖鏈、活板門和鷹架，要有一塊在靈根 2 格內，彼此相連，最遠爬 12 格。架子還是你的，藤只長在旁邊的空位。沒有架子就自己長成一叢。
- 紅葫蘆噴火、藍葫蘆噴水（推開敵人並滅火），按住右鍵使用。用完會慢慢回滿，沒滿時威力較低，照樣能用。不傷自己人，也不會燒掉或沖壞東西。
- 紫葫蘆收怪：對生物按右鍵收進去，再按右鍵放出來，還是同一隻。不收首領、妖王、妖獸、城市居民和有主人的。
- 聽風竹：敵人進到 32 格內就響起風鈴，並讓附近的玩家看到牠們發光，地圖上也會出現。
- 養魂蓮：你在 24 格內時，收回的靈獸恢復速度 ×3，倒下的立刻回來。
- 其他六種好看好玩，種出來就知道。
# 五種靈植的本事
小樹有三成效果，大樹六成，參天全部。同一種種很多棵，打坐和回血只算最強的一棵。
- 悟道茶樹（木）：12 格內打坐的修為與靈氣 ×2，和聚靈陣相乘。每 10 分鐘長出茶葉（參天一次 4 片，最多存 32）。
- 劍竹（金）：每秒射出一道竹葉劍氣，打 16 格內看得到的最近敵人，傷害 10。不傷寵物、靈獸、召喚物和城市居民。你不在線也照樣守家。
- 月華蓮（水）：晚上開花、白天合起來。12 格內的玩家、寵物和靈獸每秒回 2 點生命並清除負面效果。每晚凝出月露（參天 4 滴，最多存 16）。蓮葉可以站人。
- 赤霞楓（火）：24 格內不會自然生成怪物。在樹下站 5 秒得到 10 分鐘抗火。
- 人參果樹（土）：每 20 分鐘結一顆人參果，最多掛 8 顆。右鍵用手摘；打落的果子會鑽進土裡消失。吃下去補滿生命，再加 20 點護盾，持續 10 分鐘。
# 五種茶
悟道茶葉 ×2＋水瓶＋一種配料，合成 3 杯。喝了持續 10 分鐘，一次只有一種茶效，再喝就換成新的。拿著茶對別的玩家按右鍵可以請他喝。
- 清心茶（月露）：清掉並擋下所有負面效果。
- 望氣茶（聚靈草）：24 格內的寶箱、靈石礦和妖獸隔牆發光，只有你看得到，地圖上也會標出來。
- 輕身茶（羽毛）：直接走上 2 格高，還能踩在水面上。蹲下就沉下去。
- 悟道茶（任何一種靈石）：修為來源全部 ×1.5。
- 醉仙茶（蜂蜜瓶）：忽大忽小、走路搖晃、腳邊開花。純粹好玩。""",
     """# Where seeds come from
- Enlightenment tea tree: a chest beside the herb garden of a secret realm. Always in wood realms, one in ten elsewhere.
- Sword bamboo: dropped by goldrend wolves; always in the chest behind a realm's sword gallery.
- Moon lotus: dropped by darkwater turtles; 2% of what you fish.
- Ember maple: dropped by flame foxes; 15% of nether fortress chests.
- Ginseng fruit tree: dropped by mountain bears; always in the palace chest of a fifth-grade realm.
- Beasts of grades 1 to 5 drop a seed 5/8/12/20/35% of the time. A towering plant has a 20% chance every day to set a seed of its own kind and keeps up to 3.
# Planting and growing
- Plant them on soil. The moon lotus goes on the surface of water. Nothing takes root in a secret realm.
- Five stages, counted from planting: seed, seedling (10 minutes), young (40), great (100) and towering (180).
- They grow while you are away and catch up when you return. Three times as fast in the grotto, and gathering arrays add to that.
- They only grow into air and grass and never replace what you built. With no room above they wait until there is.
- Missing pieces grow back slowly; whatever you put into the gap stays.
- Right-click the root, the wood or the leaves with an empty hand to pick everything that is ripe, or to see how the plant is doing.
# Faster
- Right-click the root with a spirit stone: 5 minutes of growth for low, 15 for mid, 45 for high and 120 for supreme grade. Immortal stones are refused.
- Right-click it with an inner core: up one stage, or two if the element matches. The grade does not matter.
- Every pouring of the jade vase gives a minute of growth to plants within 8 blocks.
# Moving
Dig the root twice and the whole tree becomes one item that keeps its kind, stage and age. Planted again it soon stands as before. A tree house stays where it is.
After 100 days of towering it is called a hundred-year plant, after 1000 a thousand-year one.
# Crossing
- Two different plants, both great or larger and within 12 blocks of each other, have a seedling halfway between them after 5 minutes. Only the five wild kinds can be parents.
- The same two always bring forth the same, and there are ten pairs. What comes of them is for you to find out.
- The seedling needs free soil in the middle, some kinds free water. Without it they wait; right-click a parent with an empty hand to read why.
- For another one, feed any spirit stone but an immortal one to either root and wait 5 minutes again. With several pairs around, one that is missing in your almanac comes first.
- The new kinds can be moved, fed and grow old like all others, and set seeds of their own once they tower.
# The almanac
Sneak and right-click any root with an empty hand. It lists the five plants and the ten crossings; whatever you have not tried is a "?". Everybody has their own: what comes up between plants of yours goes into yours.
# What the new kinds do
- Jianmu: once it is great, right-click the root with an empty hand to go up to its top, and right-click up there to come down. With another jianmu in the same world a list opens and takes you there. A great one is about 40 blocks high, a towering one about 80; it stops where the world ends.
- Gourd vine: climbs trellises, which are fences, gates, walls, metal bars, chains, trapdoors and scaffolding. One piece has to be within 2 blocks of the root and the others connected to it, up to 12 blocks away. They stay yours; the vine only takes the free space beside them. Without a trellis it grows into a bush.
- The red gourd breathes fire, the blue one water, which pushes enemies back and puts out fires: hold right-click. They refill by themselves and are weaker until they are full, but always work. They spare your own side, and burn or wash away nothing.
- The purple gourd takes in a creature with a right-click and lets the very same one out with another. No bosses, kings, spirit beasts, city folk or anything with an owner.
- Wind-listening bamboo: chimes when an enemy comes within 32 blocks and makes it glow for the players nearby, on the map as well.
- Soul-nursing lotus: while you are within 24 blocks, spirit pets that are not out recover three times as fast, and the fallen come back at once.
- The other six are there to be looked at. Grow them and see.
# What the five do
A young one has three tenths of the effect, a great one six, a towering one all of it. Of several of one kind only the best counts for meditation and healing.
- Enlightenment tea tree (wood): x2 cultivation and spirit energy from meditating within 12 blocks, multiplied with gathering arrays. Tea leaves every 10 minutes (4 when towering, up to 32).
- Sword bamboo (metal): every second a blade of 10 damage flies at the nearest enemy it can see within 16 blocks. It spares pets, summons and city folk, and guards your home while you are offline.
- Moon lotus (water): opens at night and closes by day. Players, pets and spirit pets within 12 blocks regain 2 health a second and lose harmful effects. Moon dew every night (4 when towering, up to 16). Its pads carry you.
- Ember maple (fire): no monsters appear by themselves within 24 blocks. Stand under it for 5 seconds to resist fire for 10 minutes.
- Ginseng fruit tree (earth): a fruit every 20 minutes, up to 8. Pick it by hand with a right-click; knocked off, it slips into the earth and is gone. Eating one restores all health and adds 20 points of absorption for 10 minutes.
# Five teas
2 enlightenment tea leaves, a water bottle and one more ingredient make 3 cups. A tea lasts 10 minutes; drinking another replaces it. Right-click another player to serve them.
- Clear Heart Tea (moon dew): removes and keeps away everything harmful.
- Aura Sight Tea (spirit grass): chests, spirit stone ore and beasts within 24 blocks show through walls, for you alone, and on the map.
- Light Step Tea (feather): walk up two blocks at once and across water. Sneak to sink.
- Insight Tea (any spirit stone): all cultivation gained x1.5.
- Drunken Immortal Tea (honey bottle): now large, now small, never quite straight, flowers in your footsteps. Just for fun.""",
     ["ch7/first_plant", "ch7/ancient_plant", "ch7/five_plants", "ch7/five_teas", "ch7/first_hybrid", "ch7/jianmu", "ch7/full_almanac"]),

    ("minecraft:cherry_sapling", "洞天", "Grotto-Heaven",
     """# 洞天是什麼
一座只屬於你的浮空島，隨時隨地都能進去。裡面永遠是白天，不會自然生怪，可以蓋房子、種田、放箱子、布陣。
# 進出
- 任何一條路線修到築基，就能按 U 進入洞天；再按一次回到原地。沒有消耗，也不用等待。
- 進去時站在島中央。中央被蓋住時，會站到旁邊的空位。
- 渡劫時不能進出。進出時，正在使用的招式會結束。
# 島的大小
- 築基 32×32、金丹 64×64、元嬰 128×128、化神 256×256。
- 丹修三品、五品、七品、九品，和魔修二轉、三轉、魔嬰、天魔，分別等於上面四級。
- 看你修得最高的那條路線。本體和分身共用同一座洞天。
- 突破後人在洞天裡，島就會一圈一圈往外長。只會填空的地方，不會動到你蓋的東西；境界變低也不會縮小。
# 種田
- 作物、樹苗和靈草的生長速度是外面的 3 倍，還能再加上聚靈陣。
- 你離開後洞天會停下來，作物和機器都等你回來才繼續。
# 邊界
- 島外 8 格是盡頭，走過去或飛過去都會被推回來。掉進虛空會回到島中央，不會受傷。
- 沒有人能待在別人的洞天，管理員除外。
- 洞天裡的傳送陣只有你看得到、用得了。從外面傳送到洞天要四星以上。
- 在洞天裡沒有玩家定位條。""",
     """# What a grotto-heaven is
A floating island that belongs to you alone, within reach wherever you are. It is always day, no monsters appear by themselves, and you can build, farm, store things and set up arrays.
# Going in and out
- Reach foundation on any path and press U to enter. Press it again to return to where you were. It costs nothing and there is no waiting.
- You arrive in the middle of the island, or beside it when something is built there.
- There is no way in or out during a tribulation. Going in or out ends the arts you are using.
# Size of the island
- Foundation 32x32, golden core 64x64, nascent soul 128x128, deity 256x256.
- Alchemist grades 3, 5, 7 and 9 count as these four, and so do the demonic second turn, third turn, demon infant and heavenly demon.
- Your best path counts. The demon and its avatar share one grotto.
- After a breakthrough the island grows ring by ring while you are there. It only fills empty space and leaves what you built alone. It never shrinks, even if your realm does.
# Farming
- Crops, saplings and spirit herbs grow 3 times as fast as outside, and gathering arrays add to that.
- When you leave, the grotto stands still: crops and machines wait for you to come back.
# The border
- The grotto ends 8 blocks beyond the island. Walk or fly there and you are pushed back. Falling into the void brings you to the middle, unhurt.
- Nobody can stay in somebody else's grotto, except operators.
- Teleport arrays in your grotto can only be seen and used by you. Reaching them from outside takes four stars.
- There is no locator bar in the grotto.""",
     ["ch7/grotto"]),

    ("minecraft:filled_map", "山河圖", "Atlas",
     """# 山河圖是什麼
走過的地方會自動畫成地圖。不用合成、不用材料，也沒有任何限制。
# 小地圖
- 預設在左上角，北方朝上，紅箭頭是你。下面三行是座標、生態域和世界名稱。
- 按 F1 或 F3 時會隱藏。
- 位置（四個角落）、大小（64～160）、範圍（64、128、256 格）、方形或圓形、北方朝上或跟著視角轉，都能在設定裡改。
# 大地圖
- 按 `（Tab 上面那個鍵）打開，再按一次或按 Esc 關閉。
- 拖曳移動，滾輪縮放。沒去過的地方是雲霧。
- 左上角的名稱可以換成別的世界看；「回到我這裡」回到自己的位置。
- 滑鼠指到的地方，底下會寫出座標、高度和生態域。
- 有管理員權限時（單人世界要開啟作弊），在地圖上點左鍵就會傳送過去。
# 洞穴
- 走進洞穴一下子，地圖就會自動換成洞穴，只畫和你站的地方相通的部分，最遠 48 格；沒相通的要靠金丹的神識。出來後換回地表。
- 只畫和你差不多高的地面：越暗表示離你的高度越遠。
- 地獄和礦世界永遠是洞穴地圖，每個礦世界各有一張。
- 在大地圖切到「看：洞穴」，拉右邊的滑桿看別的高度，紅線是你的高度。
- 不想自動切換時，在快速選單把「洞穴」改成一直顯示或不顯示。
# 標記
- 在大地圖點右鍵插標記（化神會先問要插標記還是神識探查），可以取名、選八種顏色和八種圖示；點標記可以修改、隱藏或刪除。
- 遊戲裡會有一道光柱，朝它看會寫出名字和距離。
- 在小地圖範圍外的標記會貼在邊緣，指出方向。
- 死掉的地方會自動插上骷髏標記，記得最近五次，走到 5 格內就消掉。
# 自動記下的地點
- 走近 48 格內，地圖就會自己加上圖示，第一次會跳一行小字。
- 原版：村莊、神殿、要塞、地獄要塞、堡壘遺蹟、終界城、試煉密室、古城、海底神殿、林地府邸。礦世界：怪物城市、古城、廢棄礦坑。
- 修仙：秘境石門、傳送陣、建木、自己種的靈植。物流：自己放的控制器和傳送台。戰鬥：召喚形態之王的祭壇。
- 傳送陣、建木、石門這類方塊被拆掉後，圖示會跟著消失。人在遠處時被拆的，下次走近就會清掉。
- 每個玩家各記各的。地點圖示和你插的標記分開，互不影響。
- 圖示擠在一起時會合併成一個數字，在大地圖上指著它會列出內容，放大就會分開。
- 大地圖的「圖例」列出每一種圖示，點一下就能顯示或隱藏。
# 同伴與敵人
- 圓形圖示是同伴：自己的靈獸，以及同一個世界的其他玩家，走多遠都看得到，太遠時貼在小地圖邊緣。隱形或變身的玩家不會顯示。
- 魔修會看到留在原地打坐的那個身體。
- 紅點是敵人：64 格內、沒有被方塊擋住的才會出現，背後的也算。看不到之後 3 秒淡掉，牆後的要靠神識、魂視、望氣茶或聽風竹。
- 妖獸（獸頭）、妖王（王冠）、通緝犯（準星）、Boss（長角的骷髏）有自己的圖示。終界使者這類中立生物，生氣時才算敵人。
# 快速選單
按住 ` 打開：標記這裡、改變範圍、隱藏小地圖、洞穴、隱藏所有標記、更多設定。
# 要知道的事
- 地圖跟著存檔走，每個存檔、伺服器和世界都分開。
- 洞天會記住你的島。秘境每次都不同，只在這一趟有地圖，出來就清掉。""",
     """# What the atlas is
The places you walk through are drawn on a map by themselves. Nothing to craft, nothing to spend, no limits.
# The minimap
- It starts out in the top left corner with north at the top; the red arrow is you. Below it are your position, the biome and the world.
- F1 and F3 hide it.
- Its corner, size (64 to 160), range (64, 128 or 256 blocks), shape (square or round) and whether north or your view is up can be changed in the settings.
# The large map
- Press ` (the key above Tab) to open it. Press it again, or Esc, to close it.
- Drag to move, turn the wheel to zoom. Places you have not been to lie in the mist.
- The name in the top left corner lets you look at another world; To me brings you back to where you are.
- The line at the bottom tells the position, height and biome below the mouse.
- With operator rights (cheats on in single-player), a left click takes you there.
# Caves
- A moment after you walk into a cave the map changes to caves, and shows only what is connected with where you stand, up to 48 blocks away; the rest takes the spirit sense of a Golden Core. Outside it changes back.
- It shows the floors near your own height; the darker, the further above or below.
- The Nether and mine worlds always have a cave map, and every mine world has its own.
- On the large map, switch to Caves and pull the slider on the right to look at other heights. The red line is yours.
- If it should not change by itself, set Caves in the quick menu to always or never.
# Markers
- Right-click on the large map (a Deity is asked first whether to place a marker or to look there) to place a marker with a name, one of eight colours and one of eight signs. Click a marker to change, hide or delete it.
- A beam of light stands there in the world, and looking at it shows its name and distance.
- Markers outside the minimap stick to its edge and show the direction.
- Where you die, a skull marker appears by itself. The last five are kept, and one disappears when you come within 5 blocks.
# Places it notes by itself
- Come within 48 blocks and the map adds an icon by itself; the first time, a short line tells you.
- Vanilla: villages, temples, strongholds, nether fortresses, bastions, end cities, trial chambers, ancient cities, ocean monuments, woodland mansions. Mine worlds: monster cities, ancient cities, abandoned mineshafts.
- Cultivation: secret realm gates, teleport arrays, jianmus, your own spirit plants. Logistics: your own controllers and teleporters. Combat: the altars that call the Form King.
- When an array, a jianmu, a gate or any other such block is taken away, its icon goes too. If that happened while you were far away, it goes when you come close again.
- Every player has their own. These icons are kept apart from the markers you place.
- Icons that are too close together become a number. On the large map, point at it to see what it stands for, or zoom in.
- Legend on the large map lists every kind of icon; click one to show or hide it.
# Companions and enemies
- Round icons are companions: your pet and the other players in the same world, however far away; those too far for the minimap stick to its edge. Invisible or shapeshifted players are not shown.
- Demonic cultivators see the body that sits where they left it.
- Red dots are enemies within 64 blocks that no block hides from you, behind your back as well. They fade 3 seconds after you last saw them; those behind walls take the spirit sense, soul sight, tea or a listening bamboo.
- Beasts (a horned head), beast kings (a crown), wanted mobs (a cross-hair) and bosses (a horned skull) have icons of their own. Neutral mobs like endermen count only while they are angry.
# The quick menu
Hold ` to open it: mark this place, change the range, hide the minimap, caves, hide all markers, more settings.
# Good to know
- The map belongs to the save. Every save, server and world has its own.
- Your grotto-heaven keeps its map. A secret realm is different every time, so its map lasts for one visit only.""",
     ["ch8/open_map", "ch8/first_marker", "ch8/death_point", "ch8/five_places", "ch8/monster_city", "ch8/far_sight"]),

    ("mechanism:ruler", "機關術", "Mechanisms",
     """# 機關術是什麼
框起來的牆會變成門，地板會變成雲台（電梯）。不用拉紅石線，也沒有燃料、耐久或冷卻。
# 三步做一扇門
- 合成機關尺：木棍 1、紅石 1、銅錠 2。
- 右鍵點牆的兩個對角，框住要動的部分，再輕點框面打開畫面。
- 選「滑門」和方向，按「完成」。走近就會打開，3 秒後自己關上。
# 機關尺
- 最大 32×32×32，最多 4096 格。
- 按住右鍵拉框的一面可以調整大小；左鍵點掉不要的方塊，再點一次加回來。
- 外面的半透明影子是動完的樣子，箭頭是方向。按 Esc 回去調整框，蹲下按左鍵放棄。
- 蹲下按右鍵點現有的機關：修改、試動或取消。取消後方塊會原樣留下。
- 拿著機關尺時，附近的機關都會顯示外框、名稱和連線。
# 七種機關
- 滑門：整塊往一個方向移開。對開門：從中間分成兩半。沉門：沉進地下，或升上去。
- 雲台：在樓層之間上下的地板或整個車廂。
- 伸縮橋：先照伸出來的樣子框好，收起時會縮進牆裡。
- 暗格：敲一下就會移開的小門。
- 旋轉樓梯：平常是平地，啟動後一階一階降下去或升起來。「距離」是有幾階，「起點」可以換從哪個角開始、往哪邊轉；中間那格是柱子，不會動。框得只有 1～2 格寬就變成直的樓梯。人站在階上會跟著走。
- 開著「收進牆裡」時，可以直接滑進緊鄰的實心牆或地板，不用預留空間。
- 速度有慢、中、快，每秒 2、4、8 格。自動關上的時間可以改，也可以不關；門口有人就會等。
# 雲台與樓層牌
- 樓層牌：木板 1、木棍 1、銅錠 1，合成 2 塊。掛在每一層通道旁 5 格內，雲台會停在牌子下方的地板。
- 拿機關尺蹲下按右鍵點牌子，可以取名和調整地板高度。雲台到了，牌子會發光。
- 右鍵點牌子叫雲台過來。空手右鍵點雲台會列出樓層，點了就走。
- 站在上面跳躍上一層、蹲下下一層；可以在雲台的設定裡關掉。
- 拿機關尺先點牌子再點那一層的門，雲台到了門才開，離開就關。
# 怎麼讓它動
- 機關按鈕、踏板、拉桿：原版的按鈕、木壓力板、拉桿，各加銅錠 1、紅石 1。放好後拿方塊對它按右鍵，它就變成那個方塊的樣子，方塊不會消耗。
- 有人靠近：1～8 格（新的門預設 3 格），可以選所有玩家、只有主人，或包含生物。
- 敲方塊：左鍵敲一下或三下，可以指定敲哪一格。要挖掉機關的方塊時，蹲下再挖。
- 紅石：旁邊有訊號就打開。雲台收到訊號會到上一層，到頂後回到最底層。
- 時間：白天開，或晚上開。
- 無線連接：拿機關尺右鍵點開關，再點機關。同一個世界內不限距離和數量；再連一次就取消。
- 機關也能送出紅石：在「觸發」頁指定方塊，動作時或開啟中送出訊號。
# 順序表
- 拿機關尺蹲下按右鍵點開關，就能排順序，最多 32 步：開、關、切換、等待、送紅石、音效。
- 可以重複執行，或一直重複到再按一次。
- 再按一次開關時，可以重頭開始，或倒著跑回去。
# 傀儡：會幫忙做事的木人
傀儡不會死、不會餓、不會壞，怪物也不理它。掉進岩漿或虛空會自己回到等待的地方。數量不限。只有護院手會引來怪物。
- 機關台：工作台 1、任何原木 4、銅錠 2、紅石 1。放下來佔兩格。
- 右鍵點機關台，選骨架、工具手和玉核，按「組裝」。材料直接從背包扣。
- 零件隨時可以換：右鍵點傀儡按「零件」，換下來的原樣還給你。
# 三種零件
- 骨架決定背包：木 9 格（木板 8）、竹 18 格（竹子 16）、青銅 27 格（銅錠 8）。
- 開山手：銅錠 3、木棍 2。伐木手：銅錠 3、木棍 2。採藥手：銅錠 2、木棍 2、竹子 4。挑夫手：竹子 4、線 2。
- 營造手：銅錠 2、線 2、墨囊 1。護院手：木板 6、線 3、銅錠 2。
- 玉核決定工作速度，各 1 個：紅石 1 倍、青金石 1.5 倍、綠寶石 2 倍、鑽石 3 倍、地獄之星 4 倍。走路也會變快，但沒有這麼多。
- 鑽石以上等於鑽石鎬，挖得動黑曜石；地獄之星還附時運三。其他等於鐵鎬。
- 下品到仙品靈石也能當玉核，效果和上面五級依序相同。
# 六種工作
- 開山手：由上往下挖空範圍，或只挖礦石。遇到水和岩漿會用挖到的石頭堵住；緊貼在範圍外面的水也會堵。
- 伐木手：砍整棵樹、清掉樹葉，再種回樹苗，樹長大了會再來。只砍自然長成的樹，不會拆原木蓋的房子。整棵樹都要在範圍內；框得矮也會往上看 32 格。
- 採藥手：收成熟的作物並補種，包括小麥類、地獄疙瘩、可可、甜莓、西瓜、南瓜、甘蔗、仙人掌、竹子和三種靈草。甘蔗這類會留下最底下一格。
- 挑夫手：從取貨箱搬到交貨箱；或跟著你撿 8 格內的東西，你自己丟的不會撿。
- 營造手：從材料箱拿材料，照營造圖卷蓋房子。
- 護院手：守在範圍裡，用連弩打 16 格內的怪，靠近的用盾推開。傷害依玉核 4、6、8、12、16，每秒一次。不打玩家、村民、鐵魔像、馴服的動物、靈獸和召喚物，也不會主動惹中立生物；箭不會破壞方塊。它自己不會死，只會被推開。
- 同一個範圍可以派很多具：會自動分段，不搶同一格；有一具被收走或停工，其他的會接手。
# 機關令：派工作
- 合成：紙 1、木棍 1、紅石 1。
- 右鍵點兩個對角框範圍，每邊最多 64 格；按住右鍵拉框面可以調整。
- 右鍵點箱子設成交貨箱，蹲下右鍵點箱子設成取貨箱。
- 對傀儡按右鍵就派給它，可以連續派給好幾具。蹲下按左鍵清除。
- 沒有交貨箱時，東西會堆在範圍旁邊，不會消失。
# 營造圖卷：把房子畫下來
- 拿機關令框住建築（最大 64×64×64），蹲下按右鍵，取個名字就存成圖卷。不用材料，建築也不會變。
- 只存方塊，不存箱子裡的東西；告示牌的字和旗幟的花紋會留著，生怪磚的設定不會。
- 拿著圖卷會看到半透明的預覽跟著準星走。按右鍵定位，蹲下按右鍵旋轉，蹲下按左鍵收起預覽。
- 定位後再按右鍵打開畫面：微調位置、旋轉、改名、複製。紅色的格子是被擋住的地方。
- 對營造手按右鍵就開工。材料箱用機關令設定：右鍵點箱子，再右鍵點營造手。
- 只有營造手看得懂圖卷，也可以好幾具一起蓋同一張。
# 營造手怎麼蓋
- 由下往上蓋，火把、門這類要靠別的方塊的最後放。
- 材料照實算：門和床算一個，雙層半磚算兩個，水和岩漿要用桶，空桶會放回箱子。有名字或有內容的物品不會拿去用。
- 缺材料就先蓋別的，畫面右邊會列出還缺什麼、各缺幾個；補進箱子後會自己接著蓋。
- 只填空氣、草和雪這類可以直接取代的地方。有別的方塊擋住就留著，並寫出幾格被擋。
- 基岩、生怪磚這類只有創造模式才拿得到的方塊會列為「做不到」。別人受保護的地方和怪物城市不能蓋。
- 停工、收起來或關掉遊戲都不會少東西；再放出來會看現場接著蓋。
# 傀儡的畫面
- 空手右鍵點傀儡：看它在做什麼、背包有什麼，也可以停工或換工作方式。
- 上面那排是清單：拿物品點一下就只做這些，空的就全部做。
- 按「範圍」會在世界裡標出它的工作範圍 10 秒。
- 做不了時頭上會浮出一張小符，畫面會寫出原因，例如箱子滿了。解決後它會自己繼續。
- 蹲下按右鍵把傀儡收成物品，零件、背包和工作都會保留；再放出來就接著做。
- 走不到的地方，3 秒後會直接出現在旁邊。沒有載入的地方會停工，等你回來再做。
- 箱子等有內容的方塊和所有機關都不會被挖掉。
- 有管理員權限時，/mechanism puppet dig（或 fell、gather、carry、build、guard）會放一具正在工作的傀儡給你看。
# 要知道的事
- 箱子的內容會跟著走，火把、按鈕、地毯也不會掉。移動途中打不開箱子，熔爐和漏斗會暫停。
- 畫和物品展示框不會跟著走，會掉成物品。
- 夾到人不會受傷；推不開就退回去。被擋住時會寫出哪裡擋住。
- 移動途中關掉遊戲也不會遺失東西，重開後會直接在目的地。
- 不能移動的方塊：基岩、傳送門、物流的控制器與電纜、陣眼、秘境石門等。怪物城市的建築不能做成機關。
- 離得太遠、還沒載入的機關會記住要做的事，等你走近再動。
- 想先看看：有管理員權限時輸入 /mechanism demo，會在面前蓋一間示範屋。""",
     """# What mechanisms are
Frame a wall and it becomes a door; frame a floor and it becomes a cloud platform, which is a lift. No redstone lines, no fuel, no wear, no waiting.
# A door in three steps
- Craft an artisan's ruler: 1 stick, 1 redstone, 2 copper ingots.
- Right-click two opposite corners of the part of the wall that should move, then click the frame to open its sheet.
- Choose Sliding and a way, then Done. It opens when you come near and closes by itself after 3 seconds.
# The ruler
- A frame is at most 32x32x32, with at most 4096 blocks.
- Hold the right button on a side and pull to change its size. Left-click a block to leave it out, and again to take it back in.
- The translucent shape shows where the blocks will be, the arrow shows the way. Esc goes back to the frame; sneak and left-click to drop it.
- Sneak and right-click a mechanism to change it, try it or take it apart. The blocks stay as they are.
- With the ruler in your hand, the mechanisms nearby show their outlines, names and connections.
# Seven kinds
- Sliding: all of it one way. Double: two halves, each to its side. Sinking: into the ground, or up.
- Platform: a floor, or a whole cabin, that goes from storey to storey.
- Bridge: frame it the way it lies when it is out; it draws back into the wall.
- Secret: a small door that opens when you knock.
- Stairs: a flat floor whose blocks go down one after the other, or up. Distance is the number of steps, Start chooses the corner and the way round; the block in the middle is a pillar and stays. A frame only 1 or 2 blocks wide becomes straight stairs. Whoever stands on a step goes along.
- With Into walls on, it goes straight into the solid wall or floor next to it, and no room is needed.
- Slow, medium and fast are 2, 4 and 8 blocks a second. The time until a door closes can be changed, or it can stay open; it waits while somebody stands in the way.
# Platforms and storey plaques
- Storey plaques: 1 plank, 1 stick and 1 copper ingot make 2. Hang one on every storey, at most 5 blocks from the shaft; the platform stops at the floor beneath it.
- With the ruler, sneak and right-click a plaque to name it and to set the height of the floor. It glows when the platform is there.
- Right-click a plaque to call the platform. Right-click the platform with an empty hand for the list of storeys.
- Standing on it, jump to go up and sneak to go down one storey. That can be switched off in its sheet.
- With the ruler, click a plaque and then the door of that storey: it opens only while the platform is there.
# What sets them going
- Hidden buttons, plates and levers: the vanilla button, wooden pressure plate or lever with 1 copper ingot and 1 redstone. Right-click one with any block and it looks like that block, which is not used up.
- Coming near: 1 to 8 blocks (3 for a new door); all players, only the owner, or mobs as well.
- Knocking: left-click once or three times, on any block of it or on one you choose. Sneak to break its blocks.
- Redstone: a signal next to it opens it. A platform goes up one storey, and from the top back to the lowest.
- Time: open by day, or by night.
- Without wires: with the ruler, right-click a switch and then a mechanism. In the same world there is no limit to distance or number; doing it again disconnects them.
- Mechanisms send redstone too: under Triggers, choose the blocks that give a signal while it moves or while it is open.
# Sequences
- With the ruler, sneak and right-click a switch to write down up to 32 steps: open, close, toggle, wait, redstone, sound.
- They can be repeated, or go on until the switch is used again.
- Using the switch again can start anew, or run backwards.
# Puppets: wooden helpers
Puppets do not die, eat or wear out, and monsters leave them alone. Out of lava or the void they come back to where they wait. You can have as many as you like. Only guards draw monsters.
- Artisan's bench: 1 crafting table, 4 logs of any kind, 2 copper ingots, 1 redstone. It takes two blocks of room.
- Right-click the bench, choose a body, tools and a jade, then Assemble. The material comes out of your inventory.
- Parts can be changed at any time: right-click the puppet, then Parts. You get back exactly what the old ones were made of.
# Three parts
- The body is its pack: wood 9 places (8 planks), bamboo 18 (16 bamboo), bronze 27 (8 copper ingots).
- Digger: 3 copper ingots, 2 sticks. Feller: 3 copper ingots, 2 sticks. Gatherer: 2 copper ingots, 2 sticks, 4 bamboo. Porter: 4 bamboo, 2 string.
- Builder: 2 copper ingots, 2 string, 1 ink sac. Guard: 6 planks, 3 string, 2 copper ingots.
- The jade is how fast it works, one of each: redstone x1, lapis x1.5, emerald x2, diamond x3, nether star x4. It walks faster too, but not by as much.
- From diamond on it digs like a diamond pickaxe, obsidian too; the nether star adds Fortune III. The others dig like iron.
- Spirit stones from low grade to immortal are jades as well, the same five steps.
# Six jobs
- Digger: clears an area from the top down, or takes only the ores. It stops water and lava with the stones it has dug, also right outside the area.
- Feller: cuts whole trees, clears the leaves, plants new ones and comes back when they have grown. Only trees that grew, never a house of logs. The whole tree has to be inside; a low area still reaches 32 blocks up.
- Gatherer: harvests what is ripe and plants it again: wheat and its like, nether wart, cocoa, sweet berries, melons, pumpkins, sugar cane, cactus, bamboo and the three spirit herbs. Cane and the like keep their lowest block.
- Porter: carries from one chest to another, or follows you and picks up what lies within 8 blocks, except what you threw away yourself.
- Builder: takes material from a chest and builds after a building scroll.
- Guard: stays in its area, shoots monsters within 16 blocks with a crossbow and pushes away those that come close. Each hit does 4, 6, 8, 12 or 16 damage by its jade, once a second. It never harms players, villagers, iron golems, tamed animals, spirit beasts or what was summoned, and does not provoke neutral mobs; its bolts break nothing. It cannot die, only be pushed.
- Any number can share one area: they divide it and never go for the same block. When one is folded up or rests, the others take over.
# The warrant: giving orders
- Craft it from 1 paper, 1 stick and 1 redstone.
- Right-click two opposite corners for an area of at most 64 blocks to a side. Hold the right button on a side to pull it.
- Right-click a chest to deliver there; sneak and right-click a chest to take things from it.
- Right-click a puppet to give it all that, and then the next one. Sneak and left-click to forget it.
- Without a chest things are piled up beside the area. They do not vanish.
# Building scrolls: a house on paper
- Frame a building with the warrant (at most 64x64x64), sneak and right-click, and give it a name. It costs nothing and the building stays as it is.
- Only blocks are written down, never what is in chests. The words on signs and the patterns of banners stay, the settings of spawners do not.
- With the scroll in your hand a translucent preview follows the crosshair. Right-click puts it in place, sneak and right-click turns it, sneak and left-click puts it away.
- Right-click again for its sheet: move it by single blocks, turn, rename or copy it. Red marks what is in the way.
- Right-click a builder and it begins. Its chest is set with the warrant: right-click the chest, then the builder.
- Only builders can read scrolls. Several can build after the same one.
# How a builder works
- From the bottom up; torches, doors and whatever else needs something to hold on to come last.
- Material is counted exactly: a door or a bed is one, a double slab is two, water and lava come out of buckets, and the empty buckets go back into the chest. Things with a name or with something in them are not used.
- What is missing is skipped. The sheet lists on its right what is still needed and how many; the work goes on once it is in the chest.
- Only air, grass, snow and the like are filled in. Other blocks in the way stay, and the sheet says how many there are.
- Blocks that only creative mode has, such as bedrock and spawners, are listed as impossible. Nothing is built where the place is protected for others, or in monster cities.
- Resting, folding it up or leaving the game loses nothing; it looks at what is there and goes on.
# The sheet of a puppet
- Right-click a puppet with an empty hand: what it is doing, what it carries, and buttons to rest or work differently.
- The upper row is a list: click with an item and it only cares for those. Empty means everything.
- Show marks its area in the world for 10 seconds.
- When it cannot go on, a slip of paper floats over its head and the sheet says why, for example that the chest is full. It goes on by itself once that is solved.
- Sneak and right-click to fold it into an item. Parts, pack and order stay; put it down and it goes on.
- Where it cannot walk it appears after 3 seconds. Where nothing is loaded it waits until you come back.
- Chests and the like, and all mechanisms, are never dug up.
- With operator rights, /mechanism puppet dig (or fell, gather, carry, build, guard) shows you one at work.
# Good to know
- What is in chests goes along, and torches, buttons and carpets do not fall off. While they move, chests cannot be opened, and furnaces and hoppers pause.
- Paintings and item frames do not go along; they drop as items.
- Nobody is hurt. Whoever cannot be pushed aside makes it go back, and if something is in the way it says where.
- Nothing is lost when you leave the game on the way: it will be where it was going.
- What cannot be moved: bedrock, portals, the controllers and cables of Logistics, array cores, secret realm gates and so on. The buildings of monster cities cannot be made into mechanisms.
- Mechanisms that are too far away to be loaded remember what to do until you come close.
- To see it all first: with operator rights, /mechanism demo builds a house ahead of you.""",
     ["ch9/first_door", "ch9/ride_lift", "ch9/secret", "ch9/five_at_once", "ch9/first_puppet", "ch9/puppet_diamond", "ch9/four_jobs", "ch9/first_plan", "ch9/ten_at_once"]),

    ("minecraft:spyglass", "查詢", "Lookup",
     """# 物品清單
- 打開背包、箱子或任何容器畫面時，右側會出現物品清單，列出遊戲裡所有物品。
- 上方有搜尋框，下方可以翻頁。
# 看配方與用途
- 指著物品（清單裡或物品欄裡都可以）按 R：看它怎麼做出來。
- 按 U：看它可以拿來做什麼。
- 配方頁包含工作台、熔爐、釀造等原版配方，也有模組的特殊卡片：世界鍋釜、城市交易、通緝犯、礦世界生物、儲存單元升級／拆解、變身形態、生物與方塊的掉落物。
- 煉金背包的能量值會顯示在物品的提示框裡。
# 搜尋語法
- 直接打字：搜尋名稱。
- @模組：例如 @logistics 只看物流模組的物品。
- #標籤：例如 #logs 找所有原木。
- $說明：搜尋提示框裡的文字。
- 用空白隔開可以組合，必須全部符合，例如「@minecraft 劍」。
# 書籤
- 指著物品按 A 加入書籤，書籤會釘在清單最上面一列。再按一次移除。
# 自動填入
- 開著工作台、熔爐等畫面看配方時，配方頁右上角的 + 會把材料從背包填進格子（Shift 盡量多）。
- 在合成終端機上，會直接從倉庫取材料。
- 有開倉庫終端機時，配方格子右下角會顯示倉庫庫存（綠色夠、紅色不夠），以及可以合成幾次。
# 作弊模式
- 創造模式、單人世界的擁有者或管理員，可以按 F9（或點清單上方的「作弊：開／關」）切換。
- 作弊模式下點清單的物品直接拿：左鍵一組，右鍵一個。""",
     """# The item list
- Open your inventory, a chest or any container and an item list appears on the right with every item in the game.
- Search at the top, pages at the bottom.
# Recipes and uses
- Point at an item (in the list or your inventory) and press R to see how it is made.
- Press U to see what it is used for.
- Pages cover crafting, smelting, brewing and other vanilla recipes, plus the mods' own cards: world cauldron, city trades, wanted mobs, mine world creatures, storage cell upgrade/split, shapeshift forms, and mob and block drops.
- Alchemy backpack energy values show in item tooltips.
# Search syntax
- Plain text: names.
- @mod: for example @logistics shows only logistics items.
- #tag: for example #logs finds every log.
- $text: searches tooltip text.
- Separate terms with spaces to combine them; all must match, for example "@minecraft sword".
# Bookmarks
- Point at an item and press A to bookmark it; bookmarks are pinned to the top row of the list. Press again to remove.
# Filling recipes
- With a crafting table, furnace or similar open, the + at the top right of a recipe page fills the slots from your inventory (shift for as many as possible).
- On a crafting terminal it takes ingredients straight from the warehouse.
- With a warehouse terminal open, each recipe slot shows warehouse stock in its corner (green enough, red short) and how many times you can craft.
# Cheat mode
- In creative, as the owner of a single-player world or as an operator, press F9 (or click "Cheat: on/off" above the list).
- In cheat mode, clicking an item in the list gives it to you: left a stack, right one.""",
     []),

    ("minecraft:writable_book", "指令與問答", "Commands & FAQ",
     """# 所有人都能用的指令
- /guidebook：打開任務書。
# 作弊者模式
創造模式、單人世界的擁有者或管理員按 F8 打開選單，單人世界不用開啟作弊。
- 左邊選分頁，右邊點一下就執行，選單會關閉；按住 Shift 點擊可以連續按。再按一次 F8 或 Esc 關閉。
- 修仙：選路線和境界，修為直接滿、可以馬上渡劫；神識（法修的五個境界，按下後點左 Alt）；進出洞天；陣法、煉丹、煉器材料，丹藥、法寶、符、儲物袋；重設成凡人。
- 修仙的妖獸與秘境：召喚妖獸或妖王；取得靈獸（一到五階或 50 級的妖王型態，得到後按 G 召喚）；內丹每次 16 顆；開啟秘境會用最近的石門，附近沒有就在面前蓋一座，人在秘境裡時不能開；嵌丹套組有煉器台、三件仙品法寶和五種內丹各一顆，只補缺的。
- 有些列上方有選項（階數、試煉）：先點選項，選中的會亮起，再點按鈕執行。選項在關掉遊戲前都會記住。
- 礦世界：建立新世界，前往怪物城市、古城或指定的洞穴，在身邊生成通緝犯。
- 變身：解鎖全部形態。戰鬥：召喚形態之王、全套飾品、滿級強化裝備。
- 物流：在面前 7×2 格的空地蓋好一座能用的小倉庫。
- 山河圖：畫出附近 512×512 格的地圖（只有地表）、插上示範標記、放上每一種地點的示範圖示、前往各種建築、在前方 12 格生出敵人、清空這個世界的地圖。
- 通用：遊戲模式、無敵、補滿生命和飢餓、時間、天氣、清除附近的怪物。
- 會直接改掉你的進度，不能還原；從魔修換到別條路線還會清空全部修為。建議在測試用的世界使用。
# 管理員指令
需要遊戲管理員權限（單人世界要開啟作弊）。
- /shapeshift unlock <生物>：解鎖某個形態。
- /shapeshift unlockall：解鎖全部形態。
- /shapeshift reset：清除所有解鎖。
- /shapeshift into <生物>：直接變成某個形態。
- /shapeshift human：變回人類。
- /formking summon：直接召喚形態之王。
- /formking summon_true：直接召喚真・形態之王。
- /formking abort：中止進行中的戰鬥。
- /combat trinkets：裝上全部飾品。/combat gear：給予滿級強化的盔甲和弓。
- /cultivation path <路線>：踏上某條修煉路線。
- /cultivation realm <0～4，丹修 0～8>、progress <數字>、mastery <數字>、energy <數字>：設定境界、修為、劍意、五行靈氣。
- /cultivation sword <吞劍數> [none 或五行] [一到五階]：把手上的劍煉成本命飛劍（手上沒有就用體內那把，再沒有就用背包裡的，都沒有就給一把獄髓劍），並設定吞過幾把；後面可以再指定內丹，例如 /cultivation sword 25 fire 5。
- /cultivation elements <數字>：五行元素各加這麼多（要有五行鼎或本命丹爐）。
- /cultivation souls <生物> <數量>：加入靈魂和對應的魂力。
- /cultivation avatar：直接煉出分身（要先入魔）。用 path 指令也能入魔或離開魔修。
- /cultivation tempering <0～1000>：設定五種淬體。thunder <0～36>：設定雷淬層數。
- /cultivation beast <種類> <1～5>：在前方召喚妖獸。pet <種類> <等級 1～50>：取得靈獸，每 10 級一階，50 級是妖王型態。king <種類> <1～5> [借招的種類]：召喚妖王。secret <屬性> <1～5> <gallery／thunder／stele>：開啟附近的石門，沒有就立一座。core <屬性> <1～5> [數量]：取得內丹。talisman <種類> <1～5>：取得一疊符。
- /cultivation plant <種類> <1～5>：在前方種下指定階段的靈植。/cultivation garden grow：附近的靈植各長一階。
- /cultivation mains：把最強的靈魂凝成主魂，直到境界的上限。
- /cultivation alchemist <1～9>：設定煉丹紀錄和本命丹爐，足以渡到下一品。
- /cultivation tribulation：開始渡劫。/cultivation grotto：進出洞天。/cultivation reset：重設成凡人，本命飛劍會退回背包。
- /mineworld new：建立並進入新的礦世界。enter [編號]：進入最新或指定的世界。leave：離開。
- /mineworld city、ancient_city、biome <洞穴>：前往怪物城市、古城、指定的洞穴。wanted <c、b、a>：生成通緝犯。
- /logistics demo：在面前蓋一座小倉庫。
- /mechanism demo：在面前蓋一間機關示範屋。scroll：拿一張小屋的營造圖卷。
- /atlas reveal：畫出附近 512×512 格的地圖。markers：插上示範標記。clear：清空這個世界的地圖、標記和地點。
- /atlas places：在四周放上每一種地點的示範圖示（clear 會清掉）。visit <地點>：前往最近的村莊、神殿、要塞等建築。
- /cheat clear_monsters：清除附近的怪物。
# 設定檔
放在遊戲資料夾的 config/ 裡，改完要重新啟動遊戲。
- alchemy-backpack-energy.json：每種物品的能量值（default 是沒列出物品的預設值，0 代表不能轉化）。
- shapeshift.json：換形態冷卻、苦力怕爆炸冷卻、爆炸是否破壞方塊、怪物是否忽略怪物形態、鐵魔像是否追打怪物形態、不能變身的生物清單。
- lookup.json：作弊模式開關。
- atlas.json：小地圖的設定，在遊戲裡改就好。cultivation_sense.json：神識不掃的種類，也在遊戲裡改。
# 常見問題
- 創造模式裡找不到模組的物品？每個模組有自己的頁簽，按物品欄右上角的箭頭翻到第二頁；用搜尋頁也找得到。
- 終端機打不開或顯示錯誤？檢查網路上是不是有兩個控制器、兩個頻道方塊或兩個區塊載入器，電纜是不是有接到控制器。
- 箱子沒有算進倉庫？箱子要直接貼著電纜或其他物流方塊。
- 無線終端打不開？要先和頻道卡合成綁定，並站在同頻道天線的範圍內。
- 傳送裝置不動？確認目的地已選、狀態不是關閉，而且頻道有至少 10 EMC。
- 在礦世界死掉回到主世界？先到城市旅店的床設定重生點。
- 物品放不進煉金背包？帶附魔、改過名字的物品不能轉化。
- 召喚不了形態之王？右鍵祭壇看缺什麼：一般形態、下界之星、龍息，或者祭壇還在冷卻。
- 多人遊戲：伺服器和所有玩家必須使用相同版本的模組。""",
     """# Commands for everyone
- /guidebook: open the quest book.
# Cheat menu
In creative, as the owner of a single-player world or as an operator, press F8. A single-player world does not need cheats on.
- Pick a tab on the left and click an entry on the right to run it; the menu closes. Shift-click keeps it open. F8 again or Esc closes it.
- Cultivation: pick a path and a realm, with full cultivation so that a tribulation can start at once; the spirit sense of each realm (as a spell cultivator, then tap Left Alt); enter or leave the grotto; supplies for arrays, alchemy and refining; pills, treasures, talismans and storage bags; back to a mortal.
- Beasts and secret realms, also under Cultivation: summon a spirit beast or a beast king; get a spirit pet (grade 1 to 5, or a king of level 50; then press G to call it); 16 inner cores at a time; opening a secret realm uses the nearest gate, or raises one ahead of you, and does not work from inside a realm; the core inlay kit is a refining forge, three immortal-grade treasures and one core of each element, and only adds what you lack.
- Spirit garden, also under Cultivation: a towering plant of the kind you choose ahead of you.
- Some rows have options above their buttons (grade, trial): click an option to light it up, then click a button. Options are remembered until you quit the game.
- Mine World: make a new world, go to the monster city, the ancient city or a cave of your choice, spawn a wanted mob beside you.
- Shapeshift: unlock every form. Combat: summon the Form King, every trinket, fully upgraded gear.
- Logistics: a small working warehouse on the free 7x2 blocks ahead of you.
- Atlas: draw the 512x512 blocks around you (the surface only), place demo markers, show one icon of every kind of place, go to the nearest building of each kind, spawn an enemy 12 blocks ahead, clear this world's map.
- General: game mode, invulnerability, health and hunger, time, weather, removing nearby monsters.
- It changes your progress for good, and going from the demonic path to another wipes all cultivation. Best used in a world made for testing.
# Operator commands
These need operator rights (cheats on in single-player).
- /shapeshift unlock <mob>: unlock a form.
- /shapeshift unlockall: unlock every form.
- /shapeshift reset: clear all unlocks.
- /shapeshift into <mob>: become a form right away.
- /shapeshift human: turn back into a human.
- /formking summon: summon the Form King right away.
- /formking summon_true: summon the True Form King right away.
- /formking abort: stop a running fight.
- /combat trinkets: wear every trinket. /combat gear: fully upgraded armor and bow.
- /cultivation path <path>: walk a cultivation path.
- /cultivation realm <0-4, alchemy 0-8>, progress <number>, mastery <number>, energy <number>: set your realm, cultivation, sword intent or spirit energy.
- /cultivation sword <number> [none or an element] [grade 1-5]: make the sword in your hand your native sword (or else the one in your body, one from your inventory, or a new netherite sword) and set how many it has devoured. A core can follow, such as /cultivation sword 25 fire 5.
- /cultivation elements <number>: add this many of each element (needs a ding or a bound cauldron).
- /cultivation souls <creature> <number>: add souls and their power.
- /cultivation avatar: make the avatar at once (demonic path only). The path command can also make you fall or leave the demonic path.
- /cultivation tempering <0-1000>: set all five temperings. thunder <0-36>: set the thunder tempering.
- /cultivation beast <kind> <1-5>: summon a spirit beast ahead of you. pet <kind> <level 1-50>: get a spirit pet, ten levels to a grade; level 50 is a king. king <kind> <1-5> [kind it borrows from]: summon a beast king. secret <element> <1-5> <gallery|thunder|stele>: open the gate nearby, or raise one. core <element> <1-5> [number]: get inner cores. talisman <kind> <1-5>: get a stack of talismans.
- /cultivation plant <kind> <1-5>: plant a spirit plant of that stage ahead of you. /cultivation garden grow: every plant nearby grows one stage.
- /cultivation mains: condense the strongest souls into main souls, up to what your realm allows.
- /cultivation alchemist <1-9>: set your alchemy record and bound cauldron, enough for the next grade's tribulation.
- /cultivation tribulation: start a tribulation. /cultivation grotto: enter or leave the grotto. /cultivation reset: back to a mortal; the native sword is handed back.
- /mineworld new: make and enter a new mine world. enter [id]: enter the newest or the given one. leave: go back.
- /mineworld city, ancient_city, biome <cave>: go to the monster city, the ancient city or a cave. wanted <c, b, a>: spawn a wanted mob.
- /logistics demo: build a small warehouse ahead of you.
- /mechanism demo: build a house full of mechanisms ahead of you. scroll: get the building scroll of a hut.
- /atlas reveal: draw the 512x512 blocks around you. markers: place demo markers. clear: clear this world's map, markers and places.
- /atlas places: put one demo icon of every kind of place around you (clear removes them). visit <place>: go to the nearest village, temple, stronghold and so on.
- /cheat clear_monsters: remove nearby monsters.
# Config files
In the game folder's config/ directory; restart the game after editing.
- alchemy-backpack-energy.json: every item's energy value ("default" covers unlisted items; 0 means it cannot be converted).
- shapeshift.json: form change cooldown, creeper blast cooldown, whether blasts break blocks, whether monsters ignore monster forms, whether iron golems hunt monster forms, and mobs you cannot become.
- lookup.json: cheat mode on or off.
- atlas.json: the minimap's settings; easier to change in the game. cultivation_sense.json: what the spirit sense leaves out; the same.
# FAQ
- Cannot find the mods' items in creative? Each mod has a tab of its own: turn to the second page with the arrows at the top right of the inventory. The search tab finds them too.
- The terminal will not open or shows an error? Look for two controllers, two channel blocks or two chunk loaders on the network, and make sure the cables reach the controller.
- A chest is not in the warehouse? It must touch a cable or another logistics block directly.
- The wireless terminal will not open? Bind it by crafting it with a channel card, and stand within range of an antenna on the same channel.
- The teleporter does nothing? Check that a destination is picked, it is not closed, and the channel has at least 10 EMC.
- Dying in a mine world sends you to the overworld? Set your respawn point on a bed in a city inn first.
- An item will not go into the alchemy backpack? Enchanted or renamed items cannot be converted.
- The Form King will not come? Right-click the altar to see what is missing: common forms, the nether star, the dragon's breath, or the altar's cooldown.
- Multiplayer: the server and every player need the same mod versions.""",
     []),
]
