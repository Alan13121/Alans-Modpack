package dev.alan.atlas.client;

import dev.alan.atlas.AtlasMod;
import dev.alan.atlas.client.api.AtlasClientPlugin;
import dev.alan.atlas.client.api.Look;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/** What the other mods have said about the map, asked once. */
public final class ClientPlugins implements AtlasClientPlugin.Registry {
    private static @Nullable ClientPlugins loaded;
    private final List<AtlasClientPlugin.Judge> judges = new ArrayList<>();
    final List<AtlasClientPlugin.Source> sources = new ArrayList<>();
    private final List<AtlasClientPlugin.Offer> offers = new ArrayList<>();

    public static ClientPlugins get() {
        if (loaded != null) return loaded;
        loaded = new ClientPlugins();
        for (var container : FabricLoader.getInstance().getEntrypointContainers("atlas-client", AtlasClientPlugin.class)) {
            try {
                container.getEntrypoint().register(loaded);
            } catch (RuntimeException | LinkageError e) {
                AtlasMod.LOG.error("The map cannot draw what {} asks for", container.getProvider().getMetadata().getId(), e);
            }
        }
        return loaded;
    }

    @Override public void look(AtlasClientPlugin.Judge judge) { judges.add(judge); }
    @Override public void icons(AtlasClientPlugin.Source source) { sources.add(source); }
    @Override public void farsight(AtlasClientPlugin.Offer offer) { offers.add(offer); }

    @Nullable Component offer(Minecraft client) {
        for (var offer : offers) {
            var label = offer.label(client);
            if (label != null) return label;
        }
        return null;
    }

    @Nullable Look judge(Mob mob) {
        for (var judge : judges) {
            var look = judge.look(mob);
            if (look != null) return look;
        }
        return null;
    }
}
