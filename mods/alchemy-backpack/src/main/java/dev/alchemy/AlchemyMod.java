package dev.alchemy;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class AlchemyMod implements ModInitializer {
    public static Identifier id(String name) { return Identifier.fromNamespaceAndPath("alchemy_backpack", name); }
    public static final DataComponentType<BagData> DATA = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("contents"),
        DataComponentType.<BagData>builder().persistent(BagData.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(BagData.CODEC)).build());
    public static final Item BACKPACK = Registry.register(BuiltInRegistries.ITEM, id("backpack"),
        new BackpackItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id("backpack"))).stacksTo(1).component(DATA, BagData.EMPTY)));
    public static final MenuType<BagMenu> MENU = Registry.register(BuiltInRegistries.MENU, id("backpack"),
        new MenuType<>(BagMenu::new, FeatureFlagSet.of()));
    @Override public void onInitialize() {
        EnergyValues.load();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.alchemy_backpack")).icon(() -> new ItemStack(BACKPACK))
            .displayItems((parameters, entries) -> entries.accept(BACKPACK)).build());
        PayloadTypeRegistry.clientboundPlay().register(EnergySync.TYPE, EnergySync.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.getPlayer()));
        ServerLifecycleEvents.SERVER_STARTED.register(EnergyValues::recompute);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            EnergyValues.recompute(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) sync(player);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> EmcCommand.register(dispatcher));
    }
    private static void sync(ServerPlayer player) {
        ServerPlayNetworking.send(player, new EnergySync(EnergyValues.defaultValue(), EnergyValues.values()));
    }
}
