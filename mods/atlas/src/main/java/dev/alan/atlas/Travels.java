package dev.alan.atlas;

import dev.alan.atlas.map.PlaceKind;
import dev.alan.atlas.map.WorldKind;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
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

    /** Into the nearest building of a kind, in the world where there are any. @return whether there is one */
    static boolean visit(ServerPlayer player, PlaceKind kind) {
        var level = switch (kind) {
            case FORTRESS, BASTION -> player.level().getServer().getLevel(Level.NETHER);
            case END_CITY -> player.level().getServer().getLevel(Level.END);
            // None of the others is in the nether or the end.
            default -> player.level().dimension() == Level.NETHER || player.level().dimension() == Level.END ? player.level().getServer().overworld() : player.level();
        };
        if (level == null || !player.isAlive()) return false;
        var wanted = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(Explorer.tag(kind));
        if (wanted.isEmpty() || wanted.get().size() == 0) return false;
        BlockPos from = level == player.level() ? player.blockPosition() : BlockPos.ZERO;
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, wanted.get(), from, 100, false);
        if (found == null) return false;
        BlockPos at = found.getFirst();
        var start = level.getChunk(at).getStartForStructure(found.getSecond().value());
        if (start == null || !start.isValid()) return false;
        for (var piece : start.getPieces()) {
            BlockPos middle = piece.getBoundingBox().getCenter();
            // On the roof of what stands in the open: the floor of a temple may be a trap, and that of a village the bottom of its well.
            boolean open = kind == PlaceKind.VILLAGE || kind == PlaceKind.TEMPLE || kind == PlaceKind.MANSION;
            level.getChunk(middle);
            var y = open ? OptionalInt.of(level.getHeight(Heightmap.Types.MOTION_BLOCKING, middle.getX(), middle.getZ())) : cave(level, middle.getX(), piece.getBoundingBox().minY(), middle.getZ());
            if (y.isEmpty() || !open && y.getAsInt() > piece.getBoundingBox().maxY() + 2) continue;
            player.stopRiding();
            player.teleportTo(level, middle.getX() + 0.5, y.getAsInt(), middle.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), false);
            player.resetFallDistance();
            return true;
        }
        return false;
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
