package dev.alan.atlas;

import dev.alan.atlas.map.WorldKind;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;

/** Going where one clicks on the large map. For operators only, and that is decided here, not by the client. */
final class Travels {
    /** How far up and down to look for a floor in a cave. */
    private static final int SEARCH = 64;
    private Travels() {}

    static void go(ServerPlayer player, AtlasPayloads.Travel to) {
        if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            player.sendOverlayMessage(Component.translatable("atlas.message.not_allowed"));
            return;
        }
        ServerLevel level = player.level().getServer().getLevel(to.dimension());
        if (level == null || !player.isAlive()) return;
        var id = to.dimension().identifier();
        var kind = WorldKind.of(id.getNamespace(), id.getPath(), level.dimensionType().hasCeiling());
        // A secret realm has a gate that keeps count of who is inside.
        if (kind == WorldKind.PASSING && level != player.level() || !level.getWorldBorder().isWithinBounds(new BlockPos(to.x(), 0, to.z()))) {
            player.sendOverlayMessage(Component.translatable("atlas.message.no_place"));
            return;
        }
        var y = kind == WorldKind.CAVES || to.y().isPresent() ? cave(level, to.x(), to.y().orElse(player.getBlockY()), to.z()) : surface(level, to.x(), to.z());
        if (y.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("atlas.message.no_place"));
            return;
        }
        player.stopRiding();
        player.teleportTo(level, to.x() + 0.5, y.getAsInt(), to.z() + 0.5, Set.of(), player.getYRot(), player.getXRot(), false);
        player.resetFallDistance();
    }

    private static OptionalInt surface(ServerLevel level, int x, int z) {
        int y = level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1;
        return y <= level.getMinY() || level.getFluidState(new BlockPos(x, y - 1, z)).is(FluidTags.LAVA) ? OptionalInt.empty() : OptionalInt.of(y);
    }

    private static OptionalInt cave(ServerLevel level, int x, int near, int z) {
        // The floor itself was clicked on, one stands on top of it.
        for (int i = 0; i <= 2 * SEARCH; i++) {
            int y = near + 1 + (i % 2 == 0 ? i / 2 : -(i + 1) / 2);
            if (y > level.getMinY() && y < level.getMaxY() && room(level, new BlockPos(x, y, z))) return OptionalInt.of(y);
        }
        return OptionalInt.empty();
    }

    private static boolean room(ServerLevel level, BlockPos feet) {
        for (BlockPos pos : new BlockPos[] {feet, feet.above()})
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() || level.getFluidState(pos).is(FluidTags.LAVA)) return false;
        var ground = level.getBlockState(feet.below());
        return !ground.getCollisionShape(level, feet.below()).isEmpty() || ground.getFluidState().is(FluidTags.WATER);
    }
}
