package dev.alan.cultivation.beast;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.spell.Element;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

/** Spirit beasts, their spawn eggs and the cores they leave behind. */
public final class BeastContent {
    /** Not alchemy's own grade: that one goes up to nine and marks things that cannot be dissolved. */
    public static final DataComponentType<Integer> CORE_GRADE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("core_grade"),
        DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.intRange(1, BeastGrade.MAX)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final DataComponentType<Element> CORE_ELEMENT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("core_element"),
        DataComponentType.<Element>builder().persistent(Element.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(Element.CODEC)).build());

    public static final Map<BeastKind, EntityType<Beast>> TYPES = new EnumMap<>(BeastKind.class);
    public static final Map<BeastKind, Item> EGGS = new EnumMap<>(BeastKind.class);
    private static final Map<EntityType<?>, BeastKind> KINDS = new IdentityHashMap<>();

    static {
        for (BeastKind kind : BeastKind.values()) {
            var key = ResourceKey.create(Registries.ENTITY_TYPE, CultivationMod.id(kind.key()));
            var builder = EntityType.Builder.<Beast>of(Beast::new, MobCategory.MONSTER).sized(kind.width, kind.height).eyeHeight(kind.height * 0.8f).clientTrackingRange(10).noLootTable();
            if (kind.element == Element.FIRE) builder.fireImmune();
            var type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
            TYPES.put(kind, type);
            KINDS.put(type, kind);
            EGGS.put(kind, item(kind.key() + "_spawn_egg", p -> new SpawnEggItem(p.spawnEgg(type))));
        }
    }

    public static final InnerCoreItem CORE = item("inner_core", p -> new InnerCoreItem(p.rarity(Rarity.UNCOMMON).component(CORE_GRADE, 1).component(CORE_ELEMENT, Element.METAL)));

    private BeastContent() {}

    private static <T extends Item> T item(String name, java.util.function.Function<Item.Properties, T> factory) {
        var key = ResourceKey.create(Registries.ITEM, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
    }

    static BeastKind kind(EntityType<?> type) { return KINDS.get(type); }

    public static void register() {
        TYPES.forEach((kind, type) -> FabricDefaultAttributeRegistry.register(type, Beast.attributes(kind)));
        ServerTickEvents.END_SERVER_TICK.register(BeastSpawner::tick);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> EGGS.values().forEach(entries::accept));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
            for (Element element : Element.values()) for (int grade = 1; grade <= BeastGrade.MAX; grade++) entries.accept(InnerCoreItem.stack(element, grade, 1));
        });
    }
}
