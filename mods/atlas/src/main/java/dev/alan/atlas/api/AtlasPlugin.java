package dev.alan.atlas.api;

import dev.alan.atlas.map.PlaceKind;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * How another mod puts its places on the map, and those who belong to a player. Implement it in a class of its own, name that class in fabric.mod.json
 * under the entrypoint {@code "atlas"}, and depend on this mod at compile time only: without the map nobody loads the class. Server side.
 */
public interface AtlasPlugin {
    void register(Registry registry);

    interface Registry {
        /** Blocks of this type are places. The map looks for them near players, in chunks that are loaded anyway, and forgets those that are gone. */
        <T extends BlockEntity> void place(BlockEntityType<T> type, Judge<T> judge);
        /** Those who belong to a player, wherever they are. */
        void companions(Company company);
        /** Where other players are shown, if at all. */
        void players(Whereabouts whereabouts);
    }

    /** What a block is to a player. */
    @FunctionalInterface interface Judge<T extends BlockEntity> {
        /** @return null when it is nothing to them (any more) */
        @Nullable PlaceKind kind(ServerPlayer player, T block);
    }

    /** Asked twice a second. Whoever is in another world than the player is not to be mentioned. */
    @FunctionalInterface interface Company { void list(ServerPlayer player, Consumer<Companion> out); }

    @FunctionalInterface interface Whereabouts {
        /** @param at where the map would show the player, null for not at all @return the same, or something else */
        @Nullable Vec3 shown(ServerPlayer player, @Nullable Vec3 at);
    }
}
