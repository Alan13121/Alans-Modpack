package dev.alan.atlas.client.api;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/**
 * How another mod draws on the map. Name the class in fabric.mod.json under the entrypoint {@code "atlas-client"} and depend on this mod at compile time
 * only: without the map nobody loads the class. Works on servers without the map as well.
 */
public interface AtlasClientPlugin {
    void register(Registry registry);

    interface Registry {
        /** What certain enemies look like. They are still shown only while nothing hides them. */
        void look(Judge judge);
        /** Icons that come and go: asked for in every tick, and whatever is not mentioned is gone. Any fading is up to the source. */
        void icons(Source source);
    }

    @FunctionalInterface interface Judge {
        /** @return null for no opinion */
        @Nullable Look look(Mob mob);
    }

    @FunctionalInterface interface Source { void collect(Minecraft client, Consumer<MapIcon> out); }
}
