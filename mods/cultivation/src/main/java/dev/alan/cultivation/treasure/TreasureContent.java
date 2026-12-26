package dev.alan.cultivation.treasure;

import com.mojang.serialization.Codec;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.array.ArrayEye;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Everything treasures put into the registries. */
public final class TreasureContent {
    /** From 1 to 5. */
    public static final DataComponentType<Integer> QUALITY = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("quality"),
        DataComponentType.<Integer>builder().persistent(Codec.intRange(1, Treasure.MAX_QUALITY)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final DataComponentType<Inlay> INLAY = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("inlay"),
        DataComponentType.<Inlay>builder().persistent(Inlay.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(Inlay.CODEC)).build());
    public static final Map<Treasure, TreasureItem> ITEMS = new EnumMap<>(Treasure.class);
    public static final ForgeBlock FORGE;

    static {
        for (Treasure treasure : Treasure.values()) {
            var key = ResourceKey.create(Registries.ITEM, CultivationMod.id(treasure.key));
            var properties = new Item.Properties().setId(key).stacksTo(1).fireResistant();
            if (treasure.graded) properties.component(QUALITY, 1);
            if (treasure == Treasure.WHIP) properties.attributes(GodWhip.attributes(1));
            ITEMS.put(treasure, Registry.register(BuiltInRegistries.ITEM, key, new TreasureItem(treasure, properties)));
        }
        var block = ResourceKey.create(Registries.BLOCK, CultivationMod.id("refining_forge"));
        FORGE = Registry.register(BuiltInRegistries.BLOCK, block, new ForgeBlock(BlockBehaviour.Properties.of().setId(block).mapColor(MapColor.DEEPSLATE).strength(3, 1200)
            .requiresCorrectToolForDrops().sound(SoundType.ANVIL).noOcclusion().lightLevel(s -> 9)));
        var item = ResourceKey.create(Registries.ITEM, CultivationMod.id("refining_forge"));
        Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(FORGE, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
    }

    public static final MenuType<ForgeMenu> MENU = Registry.register(BuiltInRegistries.MENU, CultivationMod.id("refining_forge"), new MenuType<>(ForgeMenu::new, FeatureFlagSet.of()));
    public static final EntityType<SealEntity> SEAL_ENTITY = entity("heaven_seal", EntityType.Builder.<SealEntity>of(SealEntity::new, MobCategory.MISC)
        .sized(1, 1).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable().fireImmune());
    /** Not noSave(): players refuse to ride what cannot be saved. The entity itself declines to be saved. */
    public static final EntityType<FlyingBoat> BOAT_ENTITY = entity("flying_boat", EntityType.Builder.<FlyingBoat>of(FlyingBoat::new, MobCategory.MISC)
        .sized(1.4f, 0.6f).clientTrackingRange(10).updateInterval(1).noSummon().noLootTable().fireImmune());
    public static final EntityType<RingEntity> RING_ENTITY = entity("cosmos_ring", EntityType.Builder.<RingEntity>of(RingEntity::new, MobCategory.MISC)
        .sized(0.6f, 0.3f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable().fireImmune());

    private TreasureContent() {}

    private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void register() {
        ArrayEye.register(ITEMS.get(Treasure.BELL), SoulBell.EYE);
        ArrayEye.register(ITEMS.get(Treasure.SEAL), SealEntity.EYE);
        ArrayEye.register(ITEMS.get(Treasure.BOAT), ArrayFlight.EYE);
        ArrayEye.register(ITEMS.get(Treasure.VASE), JadeVase.EYE);
        ArrayEye.register(ITEMS.get(Treasure.FAN), PlantainFan.EYE);
        ArrayEye.register(ITEMS.get(Treasure.BASIN), TreasureBasin.EYE);
        ArrayEye.register(ITEMS.get(Treasure.WHEELS), Wheels.EYE);
        ArrayEye.register(ITEMS.get(Treasure.WHIP), GodWhip.EYE);
        ArrayEye.register(ITEMS.get(Treasure.RING), RingEntity.EYE);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Stun.tick();
            ArrayFlight.tick(server);
            Wheels.tick(server);
            TreasureBasin.tick();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Stun.clear();
            ArrayFlight.clear();
            SealEntity.clear();
            HeldButton.clear();
            Wheels.clear();
            TreasureBasin.clear();
            RingEntity.clear();
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(FORGE));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            for (Treasure treasure : Treasure.values())
                for (int quality = 1; quality <= (treasure.graded ? Treasure.MAX_QUALITY : 1); quality++) entries.accept(TreasureItem.stack(treasure, quality));
        });
    }
}
