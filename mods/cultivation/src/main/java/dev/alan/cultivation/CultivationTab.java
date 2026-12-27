package dev.alan.cultivation;

import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.bag.BagContent;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.demon.DemonContent;
import dev.alan.cultivation.pet.PetContent;
import dev.alan.cultivation.secret.SecretContent;
import dev.alan.cultivation.soul.SoulContent;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.treasure.TreasureContent;
import dev.alan.cultivation.garden.GardenContent;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** The creative tab. Every part of the mod lists its own items; the order of the parts is decided here. */
final class CultivationTab {
    private CultivationTab() {}

    static void register() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, CultivationMod.id("main"), FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.cultivation")).icon(() -> new ItemStack(ArrayContent.STONES.get(SpiritStone.IMMORTAL)))
            .displayItems((parameters, entries) -> list(entries)).build());
    }

    private static void list(CreativeModeTab.Output entries) {
        ArrayContent.list(entries);
        AlchemyContent.list(entries);
        GardenContent.list(entries);
        SoulContent.list(entries);
        DemonContent.list(entries);
        TreasureContent.list(entries);
        TalismanContent.list(entries);
        BeastContent.list(entries);
        PetContent.list(entries);
        SecretContent.list(entries);
        BagContent.list(entries);
    }
}
