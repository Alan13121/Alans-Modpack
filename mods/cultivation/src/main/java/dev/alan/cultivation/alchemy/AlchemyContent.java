package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.CultivationMod;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

/** Everything alchemy puts into the registries, and where it can be found in the world. */
public final class AlchemyContent {
    public static final DataComponentType<Integer> GRADE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("grade"),
        DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.intRange(1, Grade.MAX)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final DataComponentType<Elements> ELEMENTS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("elements"),
        DataComponentType.<Elements>builder().persistent(Elements.CODEC).networkSynchronized(Elements.STREAM_CODEC).build());

    /** The bound cauldron and the elements inside. Survives death. */
    public static final AttachmentType<NativeCauldron> NATIVE = AttachmentRegistry.create(CultivationMod.id("native_cauldron"), b -> b
        .persistent(NativeCauldron.CODEC).copyOnDeath().syncWith(NativeCauldron.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    public static final AttachmentType<AlchemyRecord> RECORD = AttachmentRegistry.create(CultivationMod.id("alchemy"), b -> b
        .persistent(AlchemyRecord.CODEC).copyOnDeath().syncWith(AlchemyRecord.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    public static final Map<Herb, HerbBlock> HERBS = new EnumMap<>(Herb.class);
    public static final Map<CauldronType, CauldronBlock> CAULDRONS = new EnumMap<>(CauldronType.class);
    public static final Map<Pill, PillItem> PILLS = new EnumMap<>(Pill.class);

    static {
        for (Herb herb : Herb.values()) HERBS.put(herb, block(herb.key(), HerbBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision()
            .randomTicks().instabreak().sound(SoundType.CROP).pushReaction(PushReaction.POPPED).lightLevel(s -> herb == Herb.THUNDER_BLOSSOM ? 7 : 0)));
        for (CauldronType type : CauldronType.values()) CAULDRONS.put(type, block(type.key(), p -> new CauldronBlock(type, p), BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(2, 1200).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7)));
        for (Pill pill : Pill.values()) PILLS.put(pill, item(pill.key() + "_pill", p -> new PillItem(pill, p.component(GRADE, 1))));
    }

    public static final ElementDingItem DING = item("five_element_ding", p -> new ElementDingItem(p.stacksTo(1).rarity(Rarity.UNCOMMON).component(ELEMENTS, Elements.NONE)));

    public static final Holder<MobEffect> VAJRA = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, CultivationMod.id("vajra"), new PillEffect(0xE8C04A));
    public static final Holder<MobEffect> SWIFTNESS = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, CultivationMod.id("swiftness"), new PillEffect(0x7CE8C0)
        .addAttributeModifier(Attributes.MOVEMENT_SPEED, CultivationMod.id("effect.swiftness"), PillEffects.SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
        .addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, CultivationMod.id("effect.swiftness"), PillEffects.MINING, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    public static final MenuType<AlchemyMenu> MENU = Registry.register(BuiltInRegistries.MENU, CultivationMod.id("alchemy"), new MenuType<>(AlchemyMenu::new, FeatureFlagSet.of()));

    private static final ResourceKey<EntityType<?>> SPIRIT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CultivationMod.id("cauldron_spirit"));
    public static final EntityType<CauldronSpirit> CAULDRON_SPIRIT = Registry.register(BuiltInRegistries.ENTITY_TYPE, SPIRIT_KEY,
        EntityType.Builder.<CauldronSpirit>of(CauldronSpirit::new, MobCategory.MISC).sized(1.1f, 2.1f).clientTrackingRange(10).noSave().noSummon().noLootTable().fireImmune().build(SPIRIT_KEY));

    /** Chests that may hold herbs and cauldrons; the deeper the place, the better the grade. The contents are loot tables of their own. */
    private static final Map<Identifier, String> CHESTS = Map.of(
        Identifier.withDefaultNamespace("chests/stronghold_corridor"), "stronghold",
        Identifier.withDefaultNamespace("chests/stronghold_library"), "stronghold",
        Identifier.withDefaultNamespace("chests/nether_bridge"), "nether",
        Identifier.withDefaultNamespace("chests/bastion_treasure"), "nether",
        Identifier.withDefaultNamespace("chests/ancient_city"), "ancient_city",
        Identifier.withDefaultNamespace("chests/end_city_treasure"), "end_city",
        Identifier.fromNamespaceAndPath("mineworld", "chests/city_house"), "mine_city");

    private AlchemyContent() {}

    private static final class PillEffect extends MobEffect {
        PillEffect(int color) { super(MobEffectCategory.BENEFICIAL, color); }
    }

    private static <T extends Item> T item(String name, Function<Item.Properties, T> factory) {
        var key = ResourceKey.create(Registries.ITEM, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
    }

    private static <T extends Block> T block(String name, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties) {
        var key = ResourceKey.create(Registries.BLOCK, CultivationMod.id(name));
        T block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        item(name, p -> new BlockItem(block, p.useBlockDescriptionPrefix()));
        return block;
    }

    /** The cauldron an item places, or null when it is none. */
    public static @Nullable CauldronType typeOf(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CauldronBlock cauldron ? cauldron.type : null;
    }

    public static AlchemyRecord record(Player player) { return player.getAttachedOrElse(RECORD, AlchemyRecord.EMPTY); }

    public static void update(ServerPlayer player, UnaryOperator<AlchemyRecord> change) {
        var before = record(player);
        var after = change.apply(before);
        if (!after.equals(before)) player.setAttached(RECORD, after);
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(CAULDRON_SPIRIT, IronGolem.createAttributes());
        for (Herb herb : Herb.values()) BiomeModifications.addFeature(BiomeSelectors.tag(TagKey.create(Registries.BIOME, CultivationMod.id("grows/" + herb.key()))),
            GenerationStep.Decoration.VEGETAL_DECORATION, ResourceKey.create(Registries.PLACED_FEATURE, CultivationMod.id(herb.key())));
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            String extra = table.unwrapKey().map(key -> CHESTS.get(key.identifier())).orElse(null);
            if (extra == null) return;
            context.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, CultivationMod.id("inject/" + extra)))
                .getRandomItems(context, drops::add);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
            entries.accept(DING);
            CAULDRONS.values().forEach(entries::accept);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries -> HERBS.values().forEach(entries::accept));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
            for (Pill pill : Pill.values()) for (int grade = 1; grade <= Grade.MAX; grade++) entries.accept(PillItem.stack(pill, grade, 1));
        });
    }
}
