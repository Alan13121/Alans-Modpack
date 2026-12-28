package dev.alan.cultivation.garden;

import org.jspecify.annotations.Nullable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import java.util.List;
import dev.alan.cultivation.CultivationMod;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Everything the garden puts into the registries. */
public final class GardenContent {
    /** What a plant is made of. Petals are whatever only some have: those of a lotus, the tendrils of a vine. */
    public record Parts(SpiritLogBlock log, SpiritLeavesBlock leaves, SpiritLeavesBlock glow, @Nullable SpiritLeavesBlock petals) {}

    /** What seeds take root in, and what a growing plant may take the place of. */
    public static final TagKey<Block> SOIL = TagKey.create(Registries.BLOCK, CultivationMod.id("spirit_plant_soil")), YIELDS = TagKey.create(Registries.BLOCK, CultivationMod.id("yields_to_spirit_plants"));

    public static final DataComponentType<SpiritTree> TREE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("spirit_tree"),
        DataComponentType.<SpiritTree>builder().persistent(SpiritTree.CODEC).networkSynchronized(SpiritTree.STREAM_CODEC).build());

    /** What somebody has planted and drunk. Survives death. */
    public static final AttachmentType<GardenRecord> RECORD = AttachmentRegistry.create(CultivationMod.id("garden"), b -> b.persistent(GardenRecord.CODEC).copyOnDeath()
        .syncWith(net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(GardenRecord.CODEC), net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate.targetOnly()));

    public static final Map<Plant, SpiritRootBlock> ROOTS = new EnumMap<>(Plant.class);
    public static final Map<Plant, Parts> PARTS = new EnumMap<>(Plant.class);
    public static final Map<Plant, PlantItem> SEEDS = new EnumMap<>(Plant.class), PACKED = new EnumMap<>(Plant.class);

    static {
        for (Plant plant : Plant.values()) {
            String name = plant.getSerializedName();
            // Nothing but a hand may remove a root: no blast, no water, no piston.
            ROOTS.put(plant, block(name + "_root", p -> new SpiritRootBlock(plant, p), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.2f, 3600000).sound(SoundType.WOOD)
                .noOcclusion().forceSolidOn().noLootTable().pushReaction(PushReaction.IMMOVEABLE).isSuffocating((s, l, p) -> false).lightLevel(s -> 6)));
            PARTS.put(plant, new Parts(
                withItem(name + "_log", block(name + "_log", p -> new SpiritLogBlock(plant.family() == Plant.SWORD_BAMBOO ? 8 : plant == Plant.GOURD_VINE ? 12 : 16, p), wood(plant))),
                withItem(name + "_leaves", block(name + "_leaves", p -> new SpiritLeavesBlock(plant.floats() ? 2 : 16, p), leaves(plant))),
                withItem(name + "_glowing_leaves", block(name + "_glowing_leaves", SpiritLeavesBlock::new, leaves(plant).lightLevel(s -> plant == Plant.EMBER_MAPLE || plant == Plant.DUSK_OSMANTHUS ? 13 : 9))),
                plant.floats() ? withItem(name + "_petals", block(name + "_petals", SpiritLeavesBlock::new, leaves(plant).lightLevel(s -> 10)))
                    : plant == Plant.GOURD_VINE ? withItem(name + "_tendrils", block(name + "_tendrils", SpiritLeavesBlock::new, leaves(plant))) : null));
            SEEDS.put(plant, item(name + "_seed", p -> new PlantItem(plant, p.rarity(Rarity.UNCOMMON))));
            PACKED.put(plant, item("packed_" + name, p -> new PlantItem(plant, p.rarity(Rarity.RARE).stacksTo(1).component(TREE, new SpiritTree(0, 0, 0)))));
        }
    }

    public static final FruitBlock FRUIT_BLOCK = block("ginseng_fruit_block", FruitBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).instabreak().noCollision().noOcclusion()
        .noLootTable().sound(SoundType.CROP).pushReaction(PushReaction.POPPED).lightLevel(s -> 5));
    /** Gourds on their stems, one block for each kind. */
    public static final Map<Gourd, GourdBlock> GOURDS = new EnumMap<>(Gourd.class);

    static {
        for (Gourd gourd : Gourd.values()) GOURDS.put(gourd, block(gourd.key() + "_block", p -> new GourdBlock(gourd, p), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.2f).noCollision().noOcclusion()
            .sound(SoundType.WOOD).pushReaction(PushReaction.POPPED).lightLevel(s -> 7)));
    }

    /** A petal in the air, in the color of its flower. */
    public static final net.minecraft.core.particles.ParticleType<net.minecraft.core.particles.ColorParticleOption> PETAL = Registry.register(BuiltInRegistries.PARTICLE_TYPE, CultivationMod.id("petal"),
        net.fabricmc.fabric.api.particle.v1.FabricParticleTypes.complex(net.minecraft.core.particles.ColorParticleOption::codec, net.minecraft.core.particles.ColorParticleOption::streamCodec));

    /** How much a gourd of fire or water has left; full when it does not say. */
    public static final DataComponentType<Integer> FILL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("gourd_fill"),
        DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.intRange(0, Gourd.FULL)).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());
    public static final DataComponentType<GourdItem.Caught> CAUGHT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("gourd_caught"),
        DataComponentType.<GourdItem.Caught>builder().persistent(GourdItem.Caught.CODEC).networkSynchronized(GourdItem.Caught.STREAM_CODEC).build());
    public static final Map<Gourd, GourdItem> GOURD_ITEMS = new EnumMap<>(Gourd.class);

    static { for (Gourd gourd : Gourd.values()) GOURD_ITEMS.put(gourd, item(gourd.key(), p -> new GourdItem(gourd, p.stacksTo(1).rarity(Rarity.RARE)))); }

    static boolean isFruit(BlockState state) { return state.getBlock() instanceof FruitBlock || state.getBlock() instanceof GourdBlock; }

    public static final Item FRUIT = item("ginseng_fruit", p -> new Item(p.rarity(Rarity.RARE).food(new FoodProperties.Builder().nutrition(8).saturationModifier(1.2f).alwaysEdible().build(),
        Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(List.of(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 9), new MobEffectInstance(MobEffects.ABSORPTION, 12000, 4)))).build())));
    public static final Item TEA_LEAF = item("spirit_tea_leaf", Item::new), DEW = item("moon_dew", Item::new);
    public static final Map<Tea, TeaItem> TEAS = new EnumMap<>(Tea.class);

    static { for (Tea tea : Tea.values()) TEAS.put(tea, item(tea.key(), p -> new TeaItem(tea, p.stacksTo(16)))); }

    /** What can be picked from a plant by hand; fruits on their stems are not among it. */
    static @Nullable Item yield(Plant plant) { return plant == Plant.TEA_TREE ? TEA_LEAF : plant == Plant.MOON_LOTUS ? DEW : null; }

    public static final BlockEntityType<SpiritRootBlockEntity> ROOT_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, CultivationMod.id("spirit_root"),
        new BlockEntityType<>(SpiritRootBlockEntity::new, new HashSet<Block>(ROOTS.values())));

    private GardenContent() {}

    private static BlockBehaviour.Properties wood(Plant plant) {
        // A piston would carry a block away from its root.
        var wood = BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2).sound(plant.family() == Plant.SWORD_BAMBOO ? SoundType.BAMBOO_WOOD : SoundType.WOOD).pushReaction(PushReaction.IMMOVEABLE);
        return plant.family() == Plant.SWORD_BAMBOO || plant == Plant.GOURD_VINE ? wood.noOcclusion() : wood;
    }

    private static BlockBehaviour.Properties leaves(Plant plant) {
        // One walks through blades of bamboo, and through a vine: it must not close the way under somebody's trellis.
        return (plant.family() == Plant.SWORD_BAMBOO || plant == Plant.GOURD_VINE ? some().noCollision() : some());
    }

    private static BlockBehaviour.Properties some() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.2f).sound(SoundType.AZALEA_LEAVES).noOcclusion().isValidSpawn((s, l, p, t) -> false)
            .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p, b) -> false).isRedstoneConductor((s, l, p) -> false).pushReaction(PushReaction.POPPED);
    }

    private static <T extends Item> T item(String name, Function<Item.Properties, T> factory) {
        var key = ResourceKey.create(Registries.ITEM, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
    }

    private static <T extends Block> T block(String name, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties) {
        var key = ResourceKey.create(Registries.BLOCK, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
    }

    private static <T extends Block> T withItem(String name, T block) {
        item(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()));
        return block;
    }

    public static void register() {
        Garden.register();
        Teas.register();
        SeedSources.register();
        PlantEffects.register();
    }

    /** What this part of the mod shows in the creative tab, see {@link dev.alan.cultivation.CultivationTab}. */
    public static void list(CreativeModeTab.Output entries) {
        for (Plant plant : Plant.values()) {
            entries.accept(SEEDS.get(plant));
            entries.accept(PlantItem.packed(plant, SpiritTree.of(PlantStage.ANCIENT, plant.ordinal())));
            var parts = PARTS.get(plant);
            entries.accept(parts.log());
            entries.accept(parts.leaves());
            entries.accept(parts.glow());
            if (parts.petals() != null) entries.accept(parts.petals());
        }
        entries.accept(TEA_LEAF);
        entries.accept(DEW);
        entries.accept(FRUIT);
        GOURD_ITEMS.values().forEach(entries::accept);
        TEAS.values().forEach(entries::accept);
    }
}
