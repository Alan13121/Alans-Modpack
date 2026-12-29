package dev.alan.pack.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alchemy.AlchemyMod;
import dev.alchemy.BagMenu;
import dev.alan.mineworld.CauldronRecipe;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;

/** The quest book: every advancement loads, rewards pay out, and each hook in the mods hands out its entry. */
public final class GuideGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            TestServerContext server = world.getServer();
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {
                "gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear",
                "fill -10 119 -10 10 119 10 minecraft:stone", "fill -10 120 -10 10 130 10 minecraft:air", "tp @p 0 120 0",
            }) server.runCommand(command);
            context.waitTicks(10);

            // 1. Everything the book promises loads: 132 tasks, eight tabs, and every reward table exists. The advancements themselves pay nothing.
            check(server.computeOnServer(s -> {
                var all = s.getAdvancements().getAllAdvancements().stream().filter(h -> h.id().getNamespace().equals("guide")).toList();
                long roots = all.stream().filter(h -> h.value().parent().isEmpty()).count();
                int missingTables = 0;
                for (var quest : dev.alan.guide.quest.QuestBook.get().quests())
                    if (!quest.rewards().isEmpty() && s.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(Registries.LOOT_TABLE,
                        Identifier.fromNamespaceAndPath("guide", "rewards/" + quest.id()))) == LootTable.EMPTY) missingTables++;
                boolean paysByItself = all.stream().anyMatch(h -> h.value().rewards().experience() != 0 || !h.value().rewards().loot().equals(net.minecraft.core.HolderSet.empty()));
                System.out.println("[guide-test] advancements=" + all.size() + " roots=" + roots + " missingTables=" + missingTables);
                return all.size() == 139 && dev.alan.guide.quest.QuestBook.get().quests().size() == 132 && roots == 8 && missingTables == 0 && !paysByItself;
            }), "139 advancements (132 tasks + 7 chapter headers) in 8 chapters, and every reward table exists");

            // 1b. The handbook is no longer handed out: not on join, not by /guidebook (which opens the screen on the client).
            check(books(server) == 0, "the first join hands out no handbook");
            server.runCommand("execute as @p run guidebook");
            check(books(server) == 0, "/guidebook hands out no book");
            context.waitTicks(5);
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof dev.alan.guide.client.QuestScreen), "/guidebook opens the quest book on the client");
            context.setScreen(() -> null);
            // The inventory button opens the quest book and closing it returns to the inventory.
            context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
            context.waitTicks(3);
            context.takeScreenshot("guide-handbook-button");
            double[] button = context.computeOnClient(mc -> {
                double scale = mc.getWindow().getGuiScale();
                return new double[] {32 * scale, 14 * scale};
            });
            context.getInput().setCursorPos(button[0], button[1]);
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof dev.alan.guide.client.QuestScreen), "the inventory button opens the quest book");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen), "closing the quest book returns to the inventory");
            context.setScreen(() -> null);

            // 1c. The handbook screen: the first chapter, the last chapters (the chapter list scrolls to keep the selection
            // visible), and the end of a long chapter.
            context.setScreen(dev.alan.guide.client.HandbookScreen::new);
            context.waitTicks(5);
            context.takeScreenshot("guide-handbook-01-start");
            for (int i = 0; i < 14; i++) context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(2);
            context.takeScreenshot("guide-handbook-15-form-king");
            context.getInput().pressKey(InputConstants.KEY_END);
            context.waitTicks(2);
            context.takeScreenshot("guide-handbook-15-form-king-end");
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(2);
            context.takeScreenshot("guide-handbook-16-cultivation");
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(2);
            context.takeScreenshot("guide-handbook-17-spell");
            for (int i = 0; i < 2; i++) context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(2);
            context.takeScreenshot("guide-handbook-19-faq");
            // Back to the first chapter: the selection is remembered between openings, and HandbookClickTest expects it.
            for (int i = 0; i < 18; i++) context.getInput().pressKey(InputConstants.KEY_LEFT);
            context.waitTicks(2);
            context.setScreen(() -> null);

            // 2. Chapter 1 with vanilla triggers: pickaxe, depth, the eight ores and the leather/chest reward.
            server.runCommand("give @p minecraft:iron_pickaxe");
            context.waitTicks(3);
            check(done(server, "ch1/iron_pickaxe"), "the iron pickaxe is noticed");
            // A pocket of air, or the player suffocates in the rock down there and drops everything.
            server.runCommand("fill -2 -12 -2 2 -12 2 minecraft:stone");
            server.runCommand("fill -2 -11 -2 2 -7 2 minecraft:air");
            server.runCommand("tp @p 0 -10 0");
            context.waitTicks(40);   // the location trigger only looks once a second
            check(done(server, "ch1/deep") && count(server, Items.TORCH) == 0, "digging below Y 0 is noticed and pays nothing by itself");
            check(claim(server, "ch1/deep") && count(server, Items.TORCH) == 16, "claiming it pays 16 torches");
            server.runCommand("tp @p 0 120 0");
            for (String ore : new String[] {"coal", "raw_copper", "iron_ingot", "raw_gold", "redstone", "lapis_lazuli", "diamond", "emerald"})
                server.runCommand("give @p minecraft:" + ore);
            context.waitTicks(10);
            check(claim(server, "ch1/start") && count(server, Items.BREAD) == 8, "the welcome entry pays 8 bread");
            check(done(server, "ch1/eight_ores") && claim(server, "ch1/eight_ores") && count(server, Items.LEATHER) == 5 && count(server, Items.CHEST) == 1,
                "the eight ores (raw copper and gold count) finish the chapter step and pay leather and a chest");

            // 3. Chapter 3's harvest pays an efficiency II pickaxe.
            server.runCommand("give @p minecraft:diamond 16");
            server.runCommand("give @p minecraft:emerald 16");
            server.runCommand("give @p minecraft:redstone 64");
            context.waitTicks(3);
            check(done(server, "ch3/harvest") && claim(server, "ch3/harvest") && server.computeOnServer(s -> {
                var enchantment = s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
                var player = player(s);
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    if (stack.is(Items.IRON_PICKAXE) && stack.getEnchantments().getLevel(enchantment) == 2) return true;
                }
                return false;
            }), "the harvest step pays an efficiency II pickaxe");

            // 4. Obtaining and placing mod items.
            server.runCommand("give @p alchemy_backpack:backpack");
            server.runCommand("give @p logistics:cell_3");
            server.runCommand("give @p combat:magnet");
            server.runCommand("give @p combat:master_charm");
            context.waitTicks(3);
            check(done(server, "ch2/backpack") && done(server, "ch4/cell") && done(server, "ch6/trinket") && done(server, "ch6/master_charm"),
                "backpack, any storage cell, any trinket and the master charm are noticed");
            // The game fires this trigger whenever a block item is placed; do the same for blocks that need two or three groups.
            place(server, "logistics:controller");
            check(done(server, "ch4/controller"), "placing the controller is noticed");
            place(server, "logistics:storage_interface");
            check(!done(server, "ch4/interfaces"), "the storage interface alone does not finish the interfaces step");
            place(server, "logistics:conduit");
            check(done(server, "ch4/interfaces"), "storage interface and conduit together do");
            place(server, "logistics:coal_generator");
            check(!done(server, "ch4/power_and_teleport"), "a generator alone is not enough");
            place(server, "logistics:teleporter");
            check(done(server, "ch4/power_and_teleport"), "a generator plus the teleporter finish chapter four");
            place(server, "logistics:crafting_terminal");
            place(server, "logistics:autocrafter");
            place(server, "logistics:terminal");
            check(done(server, "ch4/automation") && done(server, "ch4/terminal"), "crafting terminal with auto crafter, and the terminal");

            // 4b. The rest of the warehouse, the trinket bag, the form seed and the treasures.
            check(!done(server, "ch4/biggest_cell"), "a cell of the third tier is not the biggest");
            for (String id : new String[] {"farm", "channel", "chunk_loader"}) {
                check(!done(server, "ch4/" + id), id + " has not been placed yet");
                place(server, "logistics:" + (id.equals("farm") ? "farm_interface" : id));
                check(done(server, "ch4/" + id), "placing it finishes " + id);
            }
            place(server, "logistics:antenna");
            check(!done(server, "ch4/remote"), "an antenna without a wireless terminal is not enough");
            check(!done(server, "ch7/refining_forge"), "no refining forge yet");
            place(server, "cultivation:refining_forge");
            for (String item : new String[] {"logistics:wireless_terminal", "logistics:cell_4", "combat:trinket_bag", "combat:form_seed", "cultivation:jade_vase"})
                server.runCommand("give @p " + item);
            context.waitTicks(3);
            check(done(server, "ch4/remote") && done(server, "ch4/biggest_cell") && done(server, "ch6/trinket_bag") && done(server, "ch6/form_seed"),
                "wireless terminal, biggest cell, trinket bag and form seed are noticed");
            check(done(server, "ch7/refining_forge") && done(server, "ch7/first_treasure") && !done(server, "ch7/nine_treasures"), "the forge and one treasure are noticed, but one is not nine");
            server.runCommand("clear @p cultivation:jade_vase");
            for (var treasure : dev.alan.cultivation.treasure.Treasure.values()) {
                String item = server.computeOnServer(s -> BuiltInRegistries.ITEM.getKey(dev.alan.cultivation.treasure.TreasureItem.stack(treasure, 1).getItem()).toString());
                if (item.equals("cultivation:jade_vase")) continue;
                server.runCommand("give @p " + item);
                context.waitTicks(2);
                server.runCommand("clear @p " + item);
            }
            check(done(server, "ch7/nine_treasures"), "holding every treasure once, one after the other, finishes the collection");
            for (String item : new String[] {"logistics:wireless_terminal", "logistics:cell_4", "combat:trinket_bag", "combat:form_seed"}) server.runCommand("clear @p " + item);

            // 5. The two vanilla bosses, one at a time.
            killed(server, true);
            check(!done(server, "ch6/vanilla_bosses"), "the wither alone does not finish the boss step");
            killed(server, false);
            check(done(server, "ch6/vanilla_bosses"), "wither and ender dragon do");

            // 6. Shapeshift: unlocking, transforming and using a skill.
            server.runCommand("execute as @p run shapeshift unlock minecraft:zombie");
            check(done(server, "ch5/first_form") && !done(server, "ch5/ten_forms"), "the first unlocked form is noticed, ten are not yet");
            server.runCommand("execute as @p run shapeshift unlockall");
            check(done(server, "ch5/ten_forms") && done(server, "ch5/thirty_forms") && done(server, "ch5/all_forms"), "10, 30 and all forms are noticed");
            server.runCommand("execute as @p run shapeshift into minecraft:skeleton");
            check(done(server, "ch5/first_transform"), "the first transformation is noticed");
            context.waitTicks(5);
            net.minecraft.client.KeyMapping skill = context.computeOnClient(mc -> net.minecraft.client.KeyMapping.get("key.shapeshift.ability"));
            context.getInput().pressKey(skill);
            context.waitTicks(3);
            check(done(server, "ch5/first_skill"), "the first skill is noticed");
            server.runCommand("execute as @p run shapeshift human");

            // 7. Anvil: one armor upgrade and one bow upgrade.
            check(server.computeOnServer(s -> {
                ServerPlayer player = player(s);
                BlockPos pos = new BlockPos(5, 120, 0);
                s.overworld().setBlockAndUpdate(pos, Blocks.ANVIL.defaultBlockState());
                var menu = new AnvilMenu(77, player.getInventory(), ContainerLevelAccess.create(s.overworld(), pos));
                menu.getSlot(0).set(new ItemStack(Items.IRON_CHESTPLATE));
                menu.getSlot(1).set(new ItemStack(Items.DIAMOND, 1));
                menu.clicked(2, 0, ContainerInput.PICKUP, player);
                menu.setCarried(ItemStack.EMPTY);
                menu.getSlot(0).set(new ItemStack(Items.BOW));
                menu.getSlot(1).set(new ItemStack(Items.BLAZE_POWDER, 1));
                menu.clicked(2, 0, ContainerInput.PICKUP, player);
                return true;
            }), "anvil upgrades ran");
            check(done(server, "ch6/armor_upgrade") && done(server, "ch6/bow_upgrade"), "armor and bow upgrades are noticed");

            // 8. Backpack: first deposit, twenty learned items, first redeem.
            check(server.computeOnServer(s -> {
                ServerPlayer player = player(s);
                player.getInventory().setItem(0, new ItemStack(AlchemyMod.BACKPACK));
                player.getInventory().setSelectedSlot(0);
                var menu = new BagMenu(78, player.getInventory(), 0);
                int deposited = 0;
                for (Item item : BuiltInRegistries.ITEM) {
                    if (menu.data().learned().size() >= 20 || deposited > 400) break;
                    deposited++;
                    menu.getSlot(0).set(new ItemStack(item));
                    menu.broadcastChanges();
                }
                boolean learned = menu.data().learned().size() >= 20;
                menu.clickMenuButton(player, 100);
                return learned;
            }), "twenty items were put into the backpack");
            check(done(server, "ch2/first_deposit") && done(server, "ch2/scholar") && done(server, "ch2/redeem"), "deposit, 20 learned and redeem are noticed");

            // 9. Mine world: the first and the second world cauldron.
            check(server.computeOnServer(s -> {
                ServerPlayer player = player(s);
                for (int index = 0; index < 2; index++) {
                    BlockPos pos = new BlockPos(-5 + index * 3, 120, 5);
                    s.overworld().setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
                    for (Item ore : new Item[] {Items.COAL, Items.RAW_COPPER, Items.RAW_IRON, Items.RAW_GOLD, Items.REDSTONE, Items.LAPIS_LAZULI, Items.DIAMOND, Items.EMERALD}) {
                        ItemEntity entity = new ItemEntity(s.overworld(), pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, new ItemStack(ore));
                        entity.setThrower(player);
                        CauldronRecipe.tryAccept(s.overworld(), entity);
                    }
                }
                return true;
            }), "two world cauldrons were made");
            check(done(server, "ch3/cauldron") && done(server, "ch3/second_world"), "first and second world are noticed");

            // 9b. Buying from a city piglin awards the first city trade.
            check(server.computeOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().get(0);
                var piglin = dev.alan.mineworld.city.City.PIGLIN.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                piglin.snapTo(player.getX() + 1, player.getY(), player.getZ(), 0, 0);
                piglin.setup(dev.alan.mineworld.city.CityPiglin.Role.CIVILIAN, dev.alan.mineworld.city.CityPiglin.Profession.FARMER);
                s.overworld().addFreshEntity(piglin);
                player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 8));
                piglin.mobInteract(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                if (!(player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu menu)) return false;
                menu.setSelectionHint(0);
                menu.tryMoveItems(0);
                boolean bought = !menu.quickMoveStack(player, 2).isEmpty();
                player.closeContainer();
                piglin.discard();
                return bought;
            }), "bought from a city piglin");
            check(done(server, "ch3/trade"), "the first city trade is noticed");

            // 9c. Holding a bounty proof (here from a killed wanted mob) completes the bounty hunter quest.
            check(server.computeOnServer(s -> {
                ServerPlayer player = s.getPlayerList().getPlayers().get(0);
                var wanted = dev.alan.mineworld.city.Wanted.spawn(s.overworld(), player.blockPosition().offset(2, 0, 0), dev.alan.mineworld.city.Wanted.Tier.C);
                wanted.kill(s.overworld());
                for (ItemEntity drop : s.overworld().getEntitiesOfClass(ItemEntity.class, wanted.getBoundingBox().inflate(3))) {
                    if (drop.getItem().is(dev.alan.mineworld.city.City.BOUNTY_PROOF)) {
                        player.getInventory().add(drop.getItem().copy());
                        drop.discard();
                        return true;
                    }
                }
                return false;
            }), "a killed wanted mob drops a bounty proof");
            context.waitTicks(3);
            check(done(server, "ch3/bounty"), "the bounty hunter quest is noticed");

            // 9d. Killing any one mine world creature (here an ore worm) completes the natives quest.
            check(!done(server, "ch3/creatures"), "the natives quest starts open");
            server.runOnServer(s -> {
                var victim = dev.alan.mineworld.mob.Mobs.ORE_WORM.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(player(s), victim, s.overworld().damageSources().playerAttack(player(s)));
            });
            check(done(server, "ch3/creatures"), "one mine world creature is enough for the natives quest");

            // 10. Beating the Form King awards its entry and pays 10 to 20 form shards (the unlockall above satisfied the altar).
            check(server.computeOnServer(s -> {
                ServerPlayer player = player(s);
                BlockPos altar = new BlockPos(8, 120, 8);
                s.overworld().setBlockAndUpdate(altar, dev.alan.combat.CombatMod.FORM_ALTAR.defaultBlockState());
                player.teleportTo(altar.getX() + 3.5, 120, altar.getZ() + 3.5);
                player.getInventory().add(new ItemStack(Items.NETHER_STAR));
                player.getInventory().add(new ItemStack(Items.DRAGON_BREATH));
                return dev.alan.combat.boss.FormKingFights.trySummon(s.overworld(), altar, player);
            }), "the altar accepts the offering in the full pack");
            context.waitTicks(5);
            check(server.computeOnServer(s -> {
                ServerPlayer player = player(s);
                var fight = dev.alan.combat.boss.FormKingFights.at(s.overworld(), new BlockPos(8, 120, 8));
                fight.setHp(10);
                var body = (net.minecraft.world.entity.Mob) s.overworld().getEntity(fight.bossId());
                body.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player), 100f);
                return true;
            }), "the last hit lands");
            context.waitTicks(5);
            check(done(server, "ch6/form_king") && server.computeOnServer(s -> {
                int shards = player(s).getInventory().countItem(dev.alan.combat.CombatMod.FORM_SHARD);
                return shards >= 10 && shards <= 20;
            }),
                "beating the Form King awards its quest book entry");

            // 11. The Form King's entry exists and is a challenge that announces itself.
            check(server.computeOnServer(s -> {
                var holder = s.getAdvancements().get(Identifier.fromNamespaceAndPath("guide", "ch6/form_king"));
                return holder != null && holder.value().display().isPresent() && holder.value().display().get().announceToChat();
            }), "the Form King entry announces itself");

            // 11b. Cultivation: choosing a path, learning a layer with a real swing, and a new realm.
            server.runCommand("fill -10 120 -10 10 126 10 minecraft:air");
            server.runCommand("tp @p 0 120 0 180 -60");
            server.runCommand("clear @p");
            server.runCommand("give @p minecraft:iron_sword");
            server.runCommand("execute as @p run cultivation path cultivation:sword");
            server.runCommand("execute as @p run cultivation mastery 199");
            context.waitTicks(30);
            check(done(server, "ch7/first_path") && !done(server, "ch7/sword_qi"), "the first path is noticed");

            // Arrays: three kinds on top of each other, one of them with five stars and a gathering array inside.
            var plates = java.util.List.of(new net.minecraft.core.BlockPos(6, 120, 6), new net.minecraft.core.BlockPos(8, 120, 6), new net.minecraft.core.BlockPos(6, 120, 8));
            server.runCommand("give @p cultivation:low_grade_spirit_stone");
            server.runOnServer(s -> {
                for (int i = 0; i < 3; i++) {
                    s.overworld().setBlockAndUpdate(plates.get(i), dev.alan.cultivation.array.ArrayContent.PLATE.defaultBlockState());
                    var array = (dev.alan.cultivation.array.ArrayBlockEntity) s.overworld().getBlockEntity(plates.get(i));
                    array.setOwner(s.getPlayerList().getPlayers().get(0).getUUID());
                    array.setType(dev.alan.cultivation.array.ArrayType.byId(i));
                }
                var first = (dev.alan.cultivation.array.ArrayBlockEntity) s.overworld().getBlockEntity(plates.get(0));
                first.setState(dev.alan.cultivation.array.ArrayState.EMPTY.absorb(1));
            });
            context.waitTicks(25);
            check(done(server, "ch7/spirit_stone") && done(server, "ch7/first_array") && !done(server, "ch7/permanent_array") && !done(server, "ch7/compound_array"), "a spirit stone and the first array are noticed");
            server.runOnServer(s -> {
                for (int i = 0; i < 3; i++) {
                    var array = (dev.alan.cultivation.array.ArrayBlockEntity) s.overworld().getBlockEntity(plates.get(i));
                    array.setState(dev.alan.cultivation.array.ArrayState.EMPTY.absorb(i == 0 ? 5 : 1));
                    if (i == 0) array.items().setItem(dev.alan.cultivation.array.ArrayBlockEntity.GATHERING, new net.minecraft.world.item.ItemStack(dev.alan.cultivation.array.ArrayContent.GATHERING.get(4)));
                }
            });
            context.waitTicks(25);
            check(done(server, "ch7/permanent_array") && done(server, "ch7/compound_array") && done(server, "ch7/five_star_array"), "permanent, compound and five-star arrays are noticed");
            check(!done(server, "ch7/storage_bag"), "nobody has a storage bag yet");
            server.runCommand("give @p cultivation:low_storage_bag");
            server.runOnServer(s -> dev.alan.cultivation.bag.Bags.openFirst(s.getPlayerList().getPlayers().get(0)));
            context.waitTicks(5);
            server.runOnServer(s -> s.getPlayerList().getPlayers().get(0).closeContainer());
            context.waitTicks(5);
            check(done(server, "ch7/storage_bag"), "opening a storage bag is noticed");
            server.runCommand("clear @p cultivation:low_storage_bag");
            check(!done(server, "ch7/core_inlaid"), "no core has been set yet");
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().get(0);
                var forge = new dev.alan.cultivation.treasure.ForgeMenu(0, player.getInventory());
                forge.getSlot(dev.alan.cultivation.treasure.ForgeMenu.MAIN).set(dev.alan.cultivation.treasure.TreasureItem.stack(dev.alan.cultivation.treasure.Treasure.WHIP, 1));
                forge.getSlot(dev.alan.cultivation.treasure.ForgeMenu.SIDE).set(dev.alan.cultivation.beast.InnerCoreItem.stack(dev.alan.cultivation.spell.Element.FIRE, 1, 1));
                forge.clickMenuButton(player, dev.alan.cultivation.treasure.ForgeMenu.START);
            });
            context.waitTicks(5);
            check(done(server, "ch7/core_inlaid"), "setting a core into a treasure is noticed");
            // Talismans: drawn, five at once, a trap, and one without a flaw.
            check(!done(server, "ch7/first_talisman"), "no talisman has been drawn yet");
            for (int quality : new int[] {1, 5}) {
                server.runOnServer(s -> {
                    var player = s.getPlayerList().getPlayers().get(0);
                    for (var item : new net.minecraft.world.item.Item[] {net.minecraft.world.item.Items.PAPER, net.minecraft.world.item.Items.CINNABAR, net.minecraft.world.item.Items.STRING})
                        player.getInventory().add(new net.minecraft.world.item.ItemStack(item, 8));
                    new dev.alan.cultivation.talisman.TalismanMenu(0, player.getInventory()).clickMenuButton(player, dev.alan.cultivation.talisman.TalismanMenu.drawn(dev.alan.cultivation.talisman.Talisman.BINDING, quality));
                });
                context.waitTicks(3);
                check(done(server, "ch7/first_talisman") && done(server, "ch7/immortal_talisman") == (quality == 5), "a drawing of quality " + quality + " is noticed");
            }
            for (int sheets : new int[] {4, 5}) {
                server.runCommand("execute at @p run summon husk ~3 ~ ~ {NoAI:1b,Tags:[\"talisman_foe\"],attributes:[{id:\"minecraft:max_health\",base:500d}],Health:500f}");
                context.waitTicks(2);
                server.runOnServer(s -> {
                    var player = s.getPlayerList().getPlayers().get(0);
                    for (var husk : player.level().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, player.getBoundingBox().inflate(8)))
                        for (int i = 0; i < sheets; i++) dev.alan.cultivation.talisman.TalismanArts.stick(player, husk, dev.alan.cultivation.talisman.Talisman.FLAME, 1);
                });
                context.waitTicks(25);
                check(done(server, "ch7/talisman_stack") == (sheets == 5), sheets + " talismans at once" + (sheets == 5 ? " are noticed" : " are not enough"));
                server.runCommand("kill @e[tag=talisman_foe]");
                context.waitTicks(3);
            }
            check(!done(server, "ch7/talisman_trap"), "no trap has gone off yet");
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().get(0);
                var at = player.position().add(4, 0, 0);
                dev.alan.cultivation.talisman.StuckTalisman.put(player.level(), player, dev.alan.cultivation.talisman.Talisman.FLAME, 5, new net.minecraft.world.phys.BlockHitResult(at, net.minecraft.core.Direction.UP, net.minecraft.core.BlockPos.containing(at).below(), false));
            });
            server.runCommand("execute at @p run summon husk ~4 ~ ~ {NoAI:1b,Tags:[\"talisman_foe\"],Health:5f}");
            context.waitTicks(5);
            check(done(server, "ch7/talisman_trap"), "killing something with a trap is noticed");
            // Combinations: the first, and all of them.
            // The one the trap killed is still falling over.
            context.waitTicks(25);
            check(!done(server, "ch7/talisman_combo"), "no combination has been set off yet");
            server.runCommand("execute at @p run summon husk ~3 ~ ~ {NoAI:1b,Tags:[\"talisman_foe\"],attributes:[{id:\"minecraft:max_health\",base:500d}],Health:500f}");
            context.waitTicks(3);
            for (var combo : dev.alan.cultivation.talisman.Combo.values()) {
                boolean last = combo.ordinal() == dev.alan.cultivation.talisman.Combo.values().length - 1;
                server.runOnServer(s -> {
                    var player = s.getPlayerList().getPlayers().get(0);
                    if (last) {
                        // The jar only works on blocks; what is missing is enough here.
                        var book = player.getAttachedOrElse(dev.alan.cultivation.talisman.TalismanContent.BOOK, dev.alan.cultivation.talisman.TalismanBook.EMPTY);
                        for (var other : dev.alan.cultivation.talisman.Combo.values()) if (other != dev.alan.cultivation.talisman.Combo.IMPLOSION) book = book.tried(other);
                        player.setAttached(dev.alan.cultivation.talisman.TalismanContent.BOOK, new dev.alan.cultivation.talisman.TalismanBook(book.best(), java.util.Set.copyOf(book.combos().stream().filter(c -> c != dev.alan.cultivation.talisman.Combo.IMPLOSION).toList())));
                    }
                    if (combo != dev.alan.cultivation.talisman.Combo.IMPLOSION && !last) return;
                    var husk = player.level().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, player.getBoundingBox().inflate(16)).getFirst();
                    dev.alan.cultivation.talisman.TalismanArts.stick(player, husk, dev.alan.cultivation.talisman.Talisman.FLAME, 1);
                    dev.alan.cultivation.talisman.TalismanArts.stick(player, husk, dev.alan.cultivation.talisman.Talisman.BINDING, 1);
                });
                context.waitTicks(3);
                if (combo == dev.alan.cultivation.talisman.Combo.IMPLOSION) check(done(server, "ch7/talisman_combo") && !done(server, "ch7/first_combo") && !done(server, "ch7/all_combos"), "the first combination is noticed");
            }
            check(done(server, "ch7/all_combos"), "and so is the last of the eight");
            server.runCommand("kill @e[tag=talisman_foe]");
            // Spirit pets: all five kinds, one after the other, then one of them grows up on cores.
            var kinds = dev.alan.cultivation.beast.BeastKind.values();
            for (int i = 0; i < kinds.length; i++) {
                check(!done(server, "ch7/five_pets"), "only " + i + " kinds are tamed");
                var kind = kinds[i];
                server.runCommand("execute as @p run cultivation beast " + kind.key() + " 1");
                context.waitTicks(2);
                server.runOnServer(s -> {
                    var player = s.getPlayerList().getPlayers().get(0);
                    var ring = new net.minecraft.world.item.ItemStack(dev.alan.cultivation.pet.PetContent.RING);
                    for (var beast : player.level().getEntitiesOfClass(dev.alan.cultivation.beast.Beast.class, player.getBoundingBox().inflate(12))) {
                        beast.setHealth(1);
                        ring.getItem().interactLivingEntity(ring, player, beast, net.minecraft.world.InteractionHand.MAIN_HAND);
                    }
                });
                context.waitTicks(2);
                check(done(server, "ch7/first_pet"), "taming a beast is noticed");
            }
            check(done(server, "ch7/five_pets") && !done(server, "ch7/pet_evolved"), "having tamed all five kinds is noticed");

            // The spirit garden.
            check(!done(server, "ch7/first_plant"), "nothing has been planted yet");
            var bed = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().blockPosition().offset(6, 30, 0));
            for (var plant : dev.alan.cultivation.garden.Plant.WILD) {
                check(!done(server, "ch7/five_plants"), "not every kind is planted before " + plant);
                server.runOnServer(s -> {
                    var player = s.getPlayerList().getPlayers().getFirst();
                    var level = player.level();
                    level.removeBlock(bed, false);
                    level.setBlockAndUpdate(bed.below(), (plant.floats() ? net.minecraft.world.level.block.Blocks.WATER : net.minecraft.world.level.block.Blocks.GRASS_BLOCK).defaultBlockState());
                    dev.alan.cultivation.garden.Garden.plant(level, bed, plant, dev.alan.cultivation.garden.SpiritTree.of(dev.alan.cultivation.garden.PlantStage.SEED, 1), player.getUUID());
                });
                context.waitTicks(5);
                check(done(server, "ch7/first_plant"), "planting is noticed");
            }
            check(done(server, "ch7/five_plants") && !done(server, "ch7/ancient_plant"), "having planted all five is noticed");
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                player.level().removeBlock(bed, false);
                dev.alan.cultivation.garden.Garden.plant(player.level(), bed, dev.alan.cultivation.garden.Plant.SWORD_BAMBOO, dev.alan.cultivation.garden.SpiritTree.of(dev.alan.cultivation.garden.PlantStage.ANCIENT, 1), player.getUUID());
            });
            context.waitTicks(160);
            check(done(server, "ch7/ancient_plant"), "a towering plant is noticed");
            for (var tea : dev.alan.cultivation.garden.Tea.values()) {
                check(!done(server, "ch7/five_teas"), "not every tea is drunk before " + tea);
                server.runOnServer(s -> dev.alan.cultivation.garden.Teas.drink(s.getPlayerList().getPlayers().getFirst(), tea));
            }
            check(done(server, "ch7/five_teas"), "having drunk all five is noticed");

            // What comes up between two plants.
            for (var crossing : dev.alan.cultivation.garden.Crossing.ALL) {
                check(!done(server, "ch7/full_almanac"), "the almanac is not full before " + crossing.result());
                server.runOnServer(s -> dev.alan.cultivation.garden.GardenRecord.bred(s.getPlayerList().getPlayers().getFirst(), crossing.result()));
                check(done(server, "ch7/first_hybrid") && done(server, "ch7/jianmu"), "a hybrid is noticed, and the jianmu is the first of them");
            }
            check(done(server, "ch7/full_almanac"), "a full almanac is noticed");
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                player.removeAllEffects();
                player.level().removeBlock(bed, false);
            });
            context.waitTicks(60);
            server.runCommand("kill @e[type=item]");
            for (int count : new int[] {5, 20}) {
                server.runOnServer(s -> {
                    var player = s.getPlayerList().getPlayers().get(0);
                    var pet = dev.alan.cultivation.pet.Pets.roster(player).favourite().orElseThrow();
                    player.getInventory().add(dev.alan.cultivation.beast.InnerCoreItem.stack(pet.kind().element, count == 5 ? 1 : 5, count));
                    dev.alan.cultivation.pet.Pets.order(player, dev.alan.cultivation.pet.PetOrder.FEED, pet.id(), pet.kind().element.getSerializedName() + (count == 5 ? ":1:all" : ":5:all"));
                });
                context.waitTicks(2);
                check(done(server, "ch7/pet_evolved") && done(server, "ch7/pet_king") == (count == 20), "a pet that evolves, and one that becomes a king, are noticed");
            }
            server.runCommand("clear @p cultivation:inner_core");
            server.runCommand("fill 6 120 6 8 120 8 minecraft:air");
            server.runCommand("clear @p cultivation:low_grade_spirit_stone");
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            check(done(server, "ch7/sword_qi"), "learning sword qi is noticed");
            server.runOnServer(s -> dev.alan.cultivation.Cultivations.breakthrough(player(s), 1));
            context.waitTicks(2);
            check(done(server, "ch7/foundation") && !done(server, "ch7/golden_core"), "reaching a realm is noticed");
            // The native sword: bound, steered through five enemies, guarding and devouring.
            check(!done(server, "ch7/native_sword"), "no native sword so far");
            server.runCommand("clear @p");
            server.runCommand("execute as @p run cultivation sword 0");
            server.runCommand("tp @p 0 120 0 180 0");
            for (int i = 1; i <= 5; i++) server.runCommand("summon minecraft:husk 0 120 " + (-2 - i) + " {NoAI:1b,Health:1f,equipment:{head:{id:\"minecraft:stone_button\"}}}");
            context.waitTicks(10);
            check(done(server, "ch7/native_sword") && !done(server, "ch7/sword_steering"), "the native sword is noticed");
            context.getInput().lookAt(180, 5);
            context.getInput().holdKeyFor(dev.alan.cultivation.client.CultivationClient.ARTS[3], 20);
            context.waitTicks(20);
            check(done(server, "ch7/sword_steering") && done(server, "ch7/five_in_a_row") && !done(server, "ch7/sword_guard"), "so is what it does when it is steered");
            server.runCommand("execute as @p run cultivation realm 2");
            server.runCommand("summon minecraft:husk 0 120 -9 {NoAI:1b,Tags:[\"shooter\"]}");
            context.waitTicks(10);
            server.runOnServer(s -> {
                var level = s.overworld();
                net.minecraft.world.entity.LivingEntity shooter = null;
                for (var entity : level.getAllEntities()) if (entity.entityTags().contains("shooter")) shooter = (net.minecraft.world.entity.LivingEntity) entity;
                var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, shooter, new ItemStack(Items.ARROW), null);
                arrow.setPos(player(s).getX(), 121.2, -8);
                arrow.setDeltaMovement(0, 0.05, 1.5);
                level.addFreshEntity(arrow);
            });
            context.waitTicks(15);
            check(done(server, "ch7/sword_guard") && !done(server, "ch7/sword_devour"), "an arrow it stops is noticed");
            server.runCommand("kill @e[tag=shooter]");
            server.runOnServer(s -> {
                dev.alan.cultivation.sword.NativeSwords.open(player(s));
                var menu = (dev.alan.cultivation.sword.NativeSwordMenu) player(s).containerMenu;
                menu.getSlot(dev.alan.cultivation.sword.NativeSwordMenu.FOOD).set(new ItemStack(Items.WOODEN_SWORD));
                menu.clickMenuButton(player(s), dev.alan.cultivation.sword.NativeSwordMenu.DEVOUR);
                player(s).closeContainer();
            });
            check(done(server, "ch7/sword_devour"), "and what it devours");
            check(server.computeOnServer(s -> {
                var raised = dev.alan.cultivation.sword.NativeSwords.sword(player(s));
                return dev.alchemy.EnergyValues.canConvert(new ItemStack(raised.getItem()), false) && !dev.alchemy.EnergyValues.canConvert(raised, false);
            }), "a raised sword cannot be turned into energy");
            // Its core, its spirit, both great moves, and intent without end.
            check(!done(server, "ch7/sword_core") && !done(server, "ch7/sword_spirit"), "neither core nor spirit so far");
            server.runOnServer(s -> {
                dev.alan.cultivation.sword.NativeSwords.open(player(s));
                player(s).containerMenu.getSlot(dev.alan.cultivation.sword.NativeSwordMenu.CORE).set(dev.alan.cultivation.beast.InnerCoreItem.stack(dev.alan.cultivation.spell.Element.WOOD, 1, 1));
                player(s).closeContainer();
            });
            check(done(server, "ch7/sword_core"), "a core in the sword is noticed");
            server.runCommand("execute as @p run cultivation realm 4");
            context.waitTicks(5);
            check(done(server, "ch7/sword_spirit") && !done(server, "ch7/sword_unity"), "so is its spirit");
            var great = dev.alan.cultivation.client.CultivationClient.ARTS[dev.alan.cultivation.sword.NativeSwords.GREAT_KEY];
            context.getInput().lookAt(180, 0);
            context.getInput().pressKey(great);
            context.waitTicks(30);
            check(done(server, "ch7/sword_unity") && !done(server, "ch7/sword_cleave"), "a dash as one with the sword is noticed");
            server.runCommand("tp @p 0 120 0 180 0");
            context.waitTicks(5);
            context.getInput().holdKeyFor(great, 40);
            context.waitTicks(40);
            check(done(server, "ch7/sword_cleave") && !done(server, "ch7/boundless_intent"), "so is the great blow");
            server.runCommand("execute as @p run cultivation mastery 24000");
            context.waitTicks(3);
            check(done(server, "ch7/boundless_intent"), "and intent without end");
            server.runCommand("tp @p 0 120 0 180 0");
            server.runOnServer(s -> player(s).removeAttached(dev.alan.cultivation.sword.NativeSwords.SWORD));
            server.runCommand("execute as @p run cultivation mastery 0");
            server.runCommand("execute as @p run cultivation realm 1");
            context.waitTicks(5);
            server.runCommand("execute as @p run cultivation path cultivation:spell");
            server.runCommand("execute as @p run cultivation energy 120");
            server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
            context.waitTicks(20);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.MEDITATE);
            context.waitTicks(5);
            check(done(server, "ch7/meditation") && !done(server, "ch7/first_spell"), "meditation is noticed");
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.MEDITATE);
            server.runCommand("execute as @p run cultivation realm 4");
            context.waitTicks(3);
            check(done(server, "ch7/first_spell") && done(server, "ch7/five_elements") && !done(server, "ch7/first_combo"), "learning spells is noticed");
            server.runOnServer(s -> dev.alan.cultivation.spell.SpellArts.select(player(s), dev.alan.cultivation.spell.Spell.HEALING_RAIN));
            context.waitTicks(2);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[1]);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[3]);
            context.waitTicks(5);
            check(done(server, "ch7/first_combo") && done(server, "ch7/giant"), "a combination and the giant form are noticed");
            // Alchemy: dissolve, forge, brew, rise, bind.
            server.runCommand("clear @p");
            server.runCommand("give @p cultivation:five_element_ding");
            server.runCommand("give @p minecraft:dirt 64");
            server.runCommand("give @p minecraft:copper_ingot 8");
            server.runCommand("give @p cultivation:spirit_grass 8");
            server.runOnServer(s -> {
                var player = player(s);
                dev.alan.cultivation.alchemy.AlchemyMenu.open(player, null, p -> true);
                for (var slot : player.containerMenu.slots) if (slot.getItem().is(net.minecraft.world.item.Items.DIRT)) player.containerMenu.quickMoveStack(player, slot.index);
            });
            context.waitTicks(2);
            check(done(server, "ch7/five_element_ding") && !done(server, "ch7/first_cauldron"), "dissolving something is noticed");
            server.runCommand("execute as @p run cultivation elements 200");
            server.runOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), dev.alan.cultivation.alchemy.AlchemyMenu.FORGE));
            context.waitTicks(2);
            check(done(server, "ch7/first_cauldron") && !done(server, "ch7/first_pill"), "forging a cauldron is noticed");
            server.runOnServer(s -> {
                var player = player(s);
                dev.alan.cultivation.alchemy.AlchemyMenu.open(player, dev.alan.cultivation.alchemy.CauldronType.COPPER, p -> true);
                player.containerMenu.clickMenuButton(player, new dev.alan.cultivation.alchemy.BrewOrder(dev.alan.cultivation.alchemy.Pill.VAJRA, dev.alan.cultivation.alchemy.Catalyst.of(dev.alan.cultivation.alchemy.Herb.SPIRIT_GRASS), 1, 1).encode());
                player.closeContainer();
            });
            context.waitTicks(2);
            check(done(server, "ch7/first_pill") && !done(server, "ch7/alchemist"), "the first pill is noticed");
            server.runCommand("execute as @p run cultivation path cultivation:pill");
            server.runCommand("execute as @p run cultivation realm 5");
            server.runCommand("item replace entity @p weapon.mainhand with cultivation:dark_ice_cauldron");
            context.waitTicks(5);
            check(done(server, "ch7/alchemist") && !done(server, "ch7/native_cauldron"), "rising a grade is noticed");
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[4]);
            context.waitTicks(5);
            check(done(server, "ch7/native_cauldron") && !done(server, "ch7/ninth_grade"), "binding a cauldron is noticed");
            server.runCommand("execute as @p run cultivation realm 8");
            context.waitTicks(2);
            check(done(server, "ch7/ninth_grade"), "the ninth grade is noticed");

            // Souls: gather, refine, call, condense, possess, fuse, march.
            server.runOnServer(s -> player(s).closeContainer());
            server.runCommand("execute as @p run cultivation path cultivation:soul");
            server.runCommand("clear @p");
            server.runCommand("give @p cultivation:soul_banner");
            server.runCommand("summon minecraft:zombie 3 120 -3 {NoAI:1b}");
            context.waitTicks(3);
            server.runOnServer(s -> {
                for (var zombie : s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.ZOMBIE, e -> true)) zombie.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 100f);
            });
            context.waitTicks(3);
            check(done(server, "ch7/first_soul") && !done(server, "ch7/refining"), "the first soul is noticed");
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.MEDITATE);
            context.waitTicks(25);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.MEDITATE);
            check(done(server, "ch7/refining") && !done(server, "ch7/soul_host"), "refining is noticed");
            server.runCommand("execute as @p run cultivation realm 4");
            server.runCommand("execute as @p run cultivation souls minecraft:zombie 20");
            context.waitTicks(3);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[1]);
            context.waitTicks(3);
            check(done(server, "ch7/soul_host") && !done(server, "ch7/main_soul"), "the soul host is noticed");
            for (var order : new dev.alan.cultivation.soul.SoulArts.Order[] {dev.alan.cultivation.soul.SoulArts.Order.MAIN, dev.alan.cultivation.soul.SoulArts.Order.VESSEL})
                server.runOnServer(s -> dev.alan.cultivation.soul.SoulArts.order(player(s), order, Identifier.withDefaultNamespace("zombie")));
            check(done(server, "ch7/main_soul") && done(server, "ch7/possession") && !done(server, "ch7/war_soul"), "a main soul and possession are noticed");
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[3]);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[4]);
            context.waitTicks(3);
            check(done(server, "ch7/war_soul") && done(server, "ch7/night_parade"), "the war soul and the night parade are noticed");

            // The body path: punch, stand, be struck, shine, be done.
            server.runCommand("kill @e[type=!minecraft:player]");
            server.runCommand("clear @p");
            server.runCommand("execute as @p run cultivation path cultivation:body");
            // A husk, since a zombie may catch fire in the sun, and the hurt cooldown of the burn would swallow the punch.
            server.runCommand("summon minecraft:husk 3 120 -3 {NoAI:1b}");
            context.waitTicks(3);
            server.runOnServer(s -> {
                for (var husk : s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.HUSK, e -> true)) husk.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1f);
            });
            server.runOnServer(s -> System.out.println("[guide-test] fists: path " + dev.alan.cultivation.Cultivations.path(player(s)).id() + ", hand " + player(s).getMainHandItem() + ", husks " + s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.HUSK, e -> true).stream().map(z -> z.position() + " " + z.getHealth() + " " + z.isAlive()).toList()));
            check(done(server, "ch7/iron_fist") && !done(server, "ch7/horse_stance"), "practice with bare hands is noticed");
            server.runCommand("kill @e[type=!minecraft:player]");
            server.runCommand("execute as @p run cultivation tempering 0");
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.MEDITATE);
            context.waitTicks(3);
            harm(server, s -> s.overworld().damageSources().cactus());
            check(done(server, "ch7/horse_stance") && !done(server, "ch7/thunder_tempering"), "being hurt in the horse stance is noticed");
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.MEDITATE);
            context.waitTicks(3);
            harm(server, s -> s.overworld().damageSources().lightningBolt());
            check(done(server, "ch7/thunder_tempering") && !done(server, "ch7/full_tempering"), "a bolt taken head on is noticed");
            server.runCommand("execute as @p run cultivation tempering 999");
            harm(server, s -> s.overworld().damageSources().cactus());
            check(done(server, "ch7/full_tempering") && !done(server, "ch7/golden_body"), "mastering an element is noticed");
            server.runCommand("execute as @p run cultivation realm 2");
            context.waitTicks(3);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[1]);
            context.waitTicks(3);
            check(done(server, "ch7/golden_body"), "the golden body is noticed");

            // The demonic path: fall, grab, ripen, sacrifice, make an avatar, descend.
            server.runCommand("kill @e[type=!minecraft:player]");
            server.runCommand("execute as @p run cultivation path cultivation:demon");
            check(done(server, "ch7/demon") && !done(server, "ch7/demon_hand"), "the fall is noticed");
            server.runCommand("execute as @p run cultivation realm 2");
            server.runCommand("execute at @p run setblock ~4 ~ ~ cultivation:blood_altar");
            server.runCommand("execute at @p run summon minecraft:chicken ~4 ~1 ~");
            context.waitTicks(60);
            check(done(server, "ch7/blood_sacrifice"), "a sacrifice is noticed");
            // Straight ahead, with nothing in between.
            server.runCommand("fill -2 120 -8 2 123 -1 minecraft:air");
            server.runCommand("summon minecraft:cow 0 120 -5 {NoAI:1b}");
            server.runCommand("tp @p 0 120 0 180 5");
            context.waitTicks(5);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[3]);
            context.waitTicks(12);
            check(done(server, "ch7/demon_hand") && !done(server, "ch7/demon_infant"), "the demon hand is noticed");
            server.runOnServer(s -> dev.alan.cultivation.Cultivations.breakthrough(player(s), 3));
            check(done(server, "ch7/demon_infant") && !done(server, "ch7/avatar"), "the demon infant is noticed");
            server.runCommand("execute as @p run cultivation avatar");
            check(done(server, "ch7/avatar") && !done(server, "ch7/heavenly_demon"), "the avatar is noticed");
            server.runOnServer(s -> dev.alan.cultivation.Cultivations.breakthrough(player(s), 4));
            context.waitTicks(20);
            context.getInput().pressKey(dev.alan.cultivation.client.CultivationClient.ARTS[4]);
            context.waitTicks(3);
            check(done(server, "ch7/heavenly_demon") && done(server, "ch7/descent"), "the heavenly demon and its descent are noticed");
            server.runCommand("execute as @p run cultivation path cultivation:soul");

            // The monster city's barrels hold loot, and with cultivation installed sometimes a herb or a cauldron.
            check(server.computeOnServer(s -> {
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(s.overworld())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO)
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                var table = s.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("mineworld", "chests/city_house")));
                int plain = 0, herbs = 0, cauldrons = 0;
                for (int i = 0; i < 400; i++) for (var stack : table.getRandomItems(params)) {
                    if (dev.alan.cultivation.alchemy.AlchemyContent.typeOf(stack) != null) cauldrons++;
                    else if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("cultivation")) herbs++;
                    else plain++;
                }
                System.out.println("[guide-test] city barrels: " + plain + " plain, " + herbs + " herbs, " + cauldrons + " cauldrons");
                return plain > 400 && herbs > 100 && cauldrons > 10;
            }), "city barrels hold loot, herbs and cauldrons");
            check(server.computeOnServer(s -> java.util.stream.Stream.of("void", "cosmos", "nine_dragons", "creation").allMatch(kind ->
                net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath("cultivation", kind + "_cauldron")))), "the cauldrons the Form King drops exist");
            server.runCommand("execute as @p run cultivation path cultivation:sword");
            check(server.computeOnServer(s -> dev.alan.mineworld.city.City.PIGLIN.builtInRegistryHolder().is(net.minecraft.tags.TagKey.create(
                Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("cultivation", "spared")))), "flying swords spare city residents");

            // 12. Last, because a respawn resets the player: dying no longer hands out a book.
            server.runOnServer(s -> {
                player(s).getInventory().clearContent();
                s.getPlayerList().respawn(player(s), false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            });
            context.waitTicks(10);
            check(books(server) == 0, "respawning does not hand out a book");
            check(!claim(server, "ch1/start") && count(server, Items.BREAD) == 0, "after dying a claimed quest still counts as claimed");
        }
    }

    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }

    /** Hurts the player a little, past any cooldown. */
    private static void harm(TestServerContext server, java.util.function.Function<MinecraftServer, net.minecraft.world.damagesource.DamageSource> source) {
        server.runOnServer(s -> {
            var player = player(s);
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            player.hurtServer(player.level(), source.apply(s), 2);
        });
    }

    private static boolean done(TestServerContext server, String path) {
        return server.computeOnServer(s -> {
            var holder = s.getAdvancements().get(Identifier.fromNamespaceAndPath("guide", path));
            return holder != null && player(s).getAdvancements().getOrStartProgress(holder).isDone();
        });
    }

    private static boolean claim(TestServerContext server, String quest) {
        return server.computeOnServer(s -> dev.alan.guide.quest.Quests.claim(player(s), quest));
    }

    private static int books(TestServerContext server) {
        return server.computeOnServer(s -> {
            int n = 0;
            var inv = player(s).getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (dev.alan.guide.Handbook.isHandbook(inv.getItem(i))) n += inv.getItem(i).getCount();
            return n;
        });
    }

    private static int count(TestServerContext server, Item item) {
        return server.computeOnServer(s -> player(s).getInventory().countItem(item));
    }

    /** Puts the block in the world and fires the same trigger a placed block item fires. */
    private static void place(TestServerContext server, String id) {
        server.runOnServer(s -> {
            var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
            BlockPos pos = new BlockPos(-8 + Math.floorMod(id.hashCode(), 16), 120, -8);
            s.overworld().setBlockAndUpdate(pos, block.defaultBlockState());
            CriteriaTriggers.PLACED_BLOCK.trigger(player(s), pos, new ItemStack(block));
        });
    }

    private static void killed(TestServerContext server, boolean wither) {
        server.runOnServer(s -> {
            var victim = (wither ? EntityTypes.WITHER : EntityTypes.ENDER_DRAGON).create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(player(s), victim, s.overworld().damageSources().playerAttack(player(s)));
        });
    }

    private static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError("FAILED: " + what);
        System.out.println("[guide-test] ok: " + what);
    }
}
