package dev.alan.cultivation.bag;

import dev.alan.cultivation.CultivationMod;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Everything storage bags put into the registries. */
public final class BagContent {
    public static final DataComponentType<BagMark> MARK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("storage_bag"),
        DataComponentType.<BagMark>builder().persistent(BagMark.CODEC).networkSynchronized(BagMark.STREAM_CODEC).build());
    /** Bags of someone who has died, until they are back. */
    public static final AttachmentType<List<ItemStackWithSlot>> KEPT = AttachmentRegistry.create(CultivationMod.id("kept_bags"), b -> b.persistent(ItemStackWithSlot.CODEC.listOf()).copyOnDeath());

    public static final Map<BagTier, StorageBagItem> BAGS = new EnumMap<>(BagTier.class);
    /** One for each grade, so that both sides agree on the number of slots. */
    public static final Map<BagTier, MenuType<BagMenu>> MENUS = new EnumMap<>(BagTier.class);

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (BagTier tier : BagTier.values()) {
            var key = ResourceKey.create(Registries.ITEM, CultivationMod.id(tier.key()));
            BAGS.put(tier, Registry.register(BuiltInRegistries.ITEM, key, new StorageBagItem(tier, new Item.Properties().setId(key).stacksTo(1).fireResistant().rarity(rarity[tier.ordinal()]))));
            MENUS.put(tier, Registry.register(BuiltInRegistries.MENU, CultivationMod.id(tier.key()), new MenuType<>((id, inventory) -> new BagMenu(tier, id, inventory), FeatureFlagSet.of())));
        }
    }

    private BagContent() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> Refill.tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Refill.clear());
    }

    /** What this part of the mod shows in the creative tab, see {@link dev.alan.cultivation.CultivationTab}. */
    public static void list(CreativeModeTab.Output entries) { BAGS.values().forEach(entries::accept); }
}
