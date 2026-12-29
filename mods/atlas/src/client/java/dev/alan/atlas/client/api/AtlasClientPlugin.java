package dev.alan.atlas.client.api;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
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
        /** Something to choose with a right click on the large map: to look at the place as it is now. Whether that is allowed is up to the server, see {@code AtlasPlugin}. */
        void farsight(Offer offer);
    }

    @FunctionalInterface interface Judge {
        /** @return null for no opinion */
        @Nullable Look look(Mob mob);
    }

    @FunctionalInterface interface Offer {
        /** What to call it, or null when this player cannot do it now. Only asked for places the map knows, in the world the player is in. */
        @Nullable Component label(Minecraft client);
    }

    @FunctionalInterface interface Source { void collect(Minecraft client, Consumer<MapIcon> out); }
}
