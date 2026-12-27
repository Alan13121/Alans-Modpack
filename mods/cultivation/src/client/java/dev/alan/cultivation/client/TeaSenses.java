package dev.alan.cultivation.client;

import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.garden.Tea;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.state.BlockState;

/** What teas change for the one who drank them, on their own screen only: outlines through walls, and a gait that wanders. */
public final class TeaSenses {
    private static final int CHEST = 0xFFFFC94A, ORE = 0xFF8FE8FF, RESCAN = 10, MOST = 256;
    private static final Predicate<BlockState> CHESTS = s -> s.is(ConventionalBlockTags.CHESTS) || s.is(ConventionalBlockTags.BARRELS), ORES = s -> ArrayContent.ORES.contains(s.getBlock());
    private static final List<BlockPos> chests = new ArrayList<>(), ores = new ArrayList<>();
    private static int age;
    private TeaSenses() {}

    /** What the last look around has found. */
    public static List<BlockPos> chests() { return chests; }
    public static List<BlockPos> ores() { return ores; }

    static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.level == null || !Tea.SIGHT.works(player)) {
            chests.clear();
            ores.clear();
        } else {
            if (age++ % RESCAN == 0) look(client.level, player.blockPosition());
            try (var ignored = client.collectPerTickGizmos()) {
                for (BlockPos pos : chests) Gizmos.cuboid(pos, GizmoStyle.stroke(CHEST, 3)).setAlwaysOnTop();
                for (BlockPos pos : ores) Gizmos.cuboid(pos, GizmoStyle.stroke(ORE, 3)).setAlwaysOnTop();
            }
        }
        if (player != null && !client.isPaused() && Tea.DRUNKEN.works(player)) sway(player);
    }

    private static void look(ClientLevel level, BlockPos middle) {
        chests.clear();
        ores.clear();
        int range = Tea.SIGHT_RANGE;
        BlockPos low = middle.offset(-range, -range, -range), high = middle.offset(range, range, range);
        for (int cx = low.getX() >> 4; cx <= high.getX() >> 4; cx++) for (int cz = low.getZ() >> 4; cz <= high.getZ() >> 4; cz++) {
            var chunk = level.getChunk(cx, cz);
            var sections = chunk.getSections();
            for (int i = 0; i < sections.length; i++) {
                int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
                // Most sections hold neither, and say so without being gone through.
                if (bottom > high.getY() || bottom + 15 < low.getY() || sections[i].hasOnlyAir() || !sections[i].maybeHas(CHESTS.or(ORES))) continue;
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                    var state = sections[i].getBlockState(x, y, z);
                    boolean ore = ORES.test(state);
                    if (!ore && !CHESTS.test(state)) continue;
                    var pos = new BlockPos((cx << 4) + x, bottom + y, (cz << 4) + z);
                    var list = ore ? ores : chests;
                    if (pos.distSqr(middle) <= range * range && list.size() < MOST) list.add(pos);
                }
            }
        }
    }

    /** Pushes to the side of where the player is going, now left, now right. */
    private static void sway(LocalPlayer player) {
        var motion = player.getDeltaMovement();
        if (!player.onGround() || motion.horizontalDistanceSqr() < 0.002 || player.isPassenger()) return;
        double push = Math.sin(player.tickCount * 0.13) * 0.045, length = motion.horizontalDistance();
        player.setDeltaMovement(motion.add(-motion.z / length * push, 0, motion.x / length * push));
    }
}
