package dev.alan.oldtown.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Brings the resource pack in {@code resourcepacks/old_town}. It is on from the start, also in worlds from before, and can be switched off like any other. */
public final class OldTownClient implements ClientModInitializer {
    public static final Identifier PACK = Identifier.fromNamespaceAndPath("old_town", "old_town");

    @Override public void onInitializeClient() {
        ResourceLoader.registerBuiltinPack(PACK, FabricLoader.getInstance().getModContainer("old_town").orElseThrow(), Component.translatable("old_town.pack.name"), PackActivationType.DEFAULT_ENABLED);
    }
}
