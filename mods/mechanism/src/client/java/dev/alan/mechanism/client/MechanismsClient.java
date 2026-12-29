package dev.alan.mechanism.client;

import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.MovingBlocks;
import dev.alan.mechanism.MovingHolder;
import dev.alan.mechanism.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import org.jspecify.annotations.Nullable;

public final class MechanismsClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        EntityRenderers.register(MechanismsMod.MOVING_BLOCKS, MovingBlocksRenderer::new);
        PuppetRenderer.register();
        ParticleProviderRegistry.getInstance().register(MechanismsMod.MOTE, Mote.Provider::new);
        Disguise.register();
        BlockEntityRenderers.register(MechanismsMod.SIGN_ENTITY, SignRenderer::new);
        Ruler.register();
        Warrant.register();
        Drawing.register();
        MenuScreens.register(MechanismsMod.PUPPET_MENU, PuppetScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(Payloads.OpenBench.TYPE, (what, context) -> context.client().gui.setScreen(new BenchScreen(what.pos())));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Report.TYPE, (what, context) -> {
            if (context.client().gui.screen() instanceof PuppetScreen screen) screen.report(what);
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Lacks.TYPE, (what, context) -> {
            if (context.client().gui.screen() instanceof PuppetScreen screen) screen.lacks(what);
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(Outlines::submit);
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Storeys.TYPE, (what, context) -> context.client().gui.setScreen(new StoreysScreen(what)));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.EditSign.TYPE, (what, context) -> context.client().gui.setScreen(new SignScreen(what.pos(), what.name(), what.floor())));
        // The entity comes first, its blocks right behind it.
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Begin.TYPE, (what, context) -> {
            var blocks = find(what.entity());
            if (blocks != null && blocks.cells() == null) blocks.begin(what.cells(), what.direction(), what.motion(), what.elapsed());
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Turn.TYPE, (what, context) -> {
            var blocks = find(what.entity());
            if (blocks != null) blocks.turn(what.to(), what.ticks());
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Arrive.TYPE, (what, context) -> {
            var blocks = find(what.entity());
            if (blocks != null) blocks.settle();
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (!(entity instanceof MovingBlocks blocks)) return;
            MovingHolder.of(level).remove(blocks);
            Look.forget(blocks);
        });
        // After the entities, see MovingBlocks.
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            if (!level.tickRateManager().runsNormally()) return;
            MovingBlocks.tickClient(level);
            for (MovingBlocks blocks : MovingHolder.of(level)) Mote.rise(level, blocks);
        });
    }

    private static @Nullable MovingBlocks find(int id) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null && level.getEntity(id) instanceof MovingBlocks blocks ? blocks : null;
    }
}
