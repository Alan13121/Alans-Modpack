package dev.alan.cultivation.array;

import dev.alan.cultivation.CultivationMod;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** Everything arrays put into the registries, and where spirit stones come from. */
public final class ArrayContent {
    public static final Map<SpiritStone, Item> STONES = new EnumMap<>(SpiritStone.class);
    /** Gathering arrays by stars, from one to five. */
    public static final List<ArrayBlock> GATHERING = new ArrayList<>();
    public static final List<Block> ORES = new ArrayList<>();

    static {
        for (SpiritStone stone : SpiritStone.values()) {
            var rarity = stone.star() >= 5 ? Rarity.EPIC : stone.star() == 4 ? Rarity.RARE : stone.star() == 3 ? Rarity.UNCOMMON : Rarity.COMMON;
            STONES.put(stone, item(stone.key, p -> new Item(stone == SpiritStone.IMMORTAL ? p.rarity(rarity).component(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true) : p.rarity(rarity))));
        }
        ore("low_grade_spirit_stone_ore", MapColor.STONE, 3, SoundType.STONE, 3);
        ore("mid_grade_spirit_stone_ore", MapColor.DEEPSLATE, 4.5f, SoundType.DEEPSLATE, 5);
        ore("high_grade_spirit_stone_ore", MapColor.STONE, 4.5f, SoundType.STONE, 7);
        ore("nether_high_grade_spirit_stone_ore", MapColor.NETHER, 3, SoundType.NETHER_ORE, 7);
    }

    public static final ArrayBlock PLATE = array("array_plate", 0);
    static { for (int star = 1; star <= SpiritStone.MAX; star++) GATHERING.add(array("gathering_array_" + star, star)); }

    public static final BlockEntityType<ArrayBlockEntity> ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, CultivationMod.id("array"), new BlockEntityType<>(ArrayBlockEntity::new, blocks()));
    public static final MenuType<ArrayMenu> MENU = Registry.register(BuiltInRegistries.MENU, CultivationMod.id("array"), new MenuType<>(ArrayMenu::new, FeatureFlagSet.of()));

    private ArrayContent() {}

    private static Set<Block> blocks() {
        var all = new HashSet<Block>(GATHERING);
        all.add(PLATE);
        return all;
    }

    private static Item item(String name, Function<Item.Properties, Item> factory) {
        var key = ResourceKey.create(Registries.ITEM, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
    }

    private static <T extends Block> T block(String name, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties) {
        var key = ResourceKey.create(Registries.BLOCK, CultivationMod.id(name));
        T block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        item(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()));
        return block;
    }

    private static void ore(String name, MapColor color, float hardness, SoundType sound, int experience) {
        ORES.add(block(name, p -> new DropExperienceBlock(UniformInt.of(experience / 2, experience), p),
            BlockBehaviour.Properties.of().mapColor(color).requiresCorrectToolForDrops().strength(hardness, 3).sound(sound).lightLevel(s -> 3)));
    }

    private static ArrayBlock array(String name, int star) {
        return block(name, p -> new ArrayBlock(star, p), BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2, 1200).sound(SoundType.STONE).noOcclusion()
            .lightLevel(s -> s.getValue(ArrayBlock.ACTIVE) ? 10 : 0));
    }

    /** The grade of a spirit stone, or null when it is something else. */
    public static @Nullable SpiritStone stone(ItemStack stack) {
        for (var entry : STONES.entrySet()) if (stack.is(entry.getValue())) return entry.getKey();
        return null;
    }

    private static void generate(Predicate<BiomeSelectionContext> where, String name) {
        BiomeModifications.addFeature(where, GenerationStep.Decoration.UNDERGROUND_ORES, ResourceKey.create(Registries.PLACED_FEATURE, CultivationMod.id(name)));
    }

    public static void register() {
        generate(BiomeSelectors.foundInOverworld(), "low_grade_spirit_stone_ore");
        generate(BiomeSelectors.foundInOverworld(), "mid_grade_spirit_stone_ore");
        generate(BiomeSelectors.tag(TagKey.create(Registries.BIOME, CultivationMod.id("spirit_vein"))).and(BiomeSelectors.foundInOverworld()), "mid_grade_spirit_stone_ore_vein");
        generate(BiomeSelectors.foundInTheNether(), "nether_high_grade_spirit_stone_ore");
        generate(BiomeSelectors.includeByKey(ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("mineworld", "crystal_cave"))), "high_grade_spirit_stone_ore");

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity.level() instanceof ServerLevel level && (entity.getType() == EntityTypes.ENDER_DRAGON || entity.getType() == EntityTypes.WITHER)) immortalStone(level, entity);
        });
        // A seal keeps strangers away from containers and from the arrays themselves.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() || !barred(player, level, hit.getBlockPos())) return InteractionResult.PASS;
            if (player instanceof ServerPlayer server) server.sendOverlayMessage(Component.translatable("cultivation.array.locked"));
            return InteractionResult.FAIL;
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> !barred(player, level, pos));

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
            entries.accept(PLATE);
            GATHERING.forEach(entries::accept);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries -> ORES.forEach(entries::accept));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> STONES.values().forEach(entries::accept));
    }

    private static boolean barred(Player player, Level level, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        return (entity instanceof Container || entity instanceof ArrayBlockEntity) && Arrays.locked(player, level, pos);
    }

    /** Falls at the feet of the nearest player: what a dragon drops over the void would be gone. */
    private static void immortalStone(ServerLevel level, Entity boss) {
        Player nearest = level.getNearestPlayer(boss, 160);
        Entity at = nearest == null ? boss : nearest;
        var drop = new ItemEntity(level, at.getX(), at.getY() + 0.5, at.getZ(), new ItemStack(STONES.get(SpiritStone.IMMORTAL)));
        drop.setExtendedLifetime();
        level.addFreshEntity(drop);
    }
}
