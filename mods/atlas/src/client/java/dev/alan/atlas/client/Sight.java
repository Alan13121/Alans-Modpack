package dev.alan.atlas.client;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;

/** Whether blocks are in the way. Glass, plants and water hide nobody. */
final class Sight {
    private Sight() {}

    /** Whether any of head, chest and feet is in plain view. */
    static boolean sees(Level level, Vec3 eye, Entity target) {
        double x = target.getX(), z = target.getZ();
        return clear(level, eye, new Vec3(x, target.getEyeY(), z)) || clear(level, eye, new Vec3(x, target.getY(0.5), z)) || clear(level, eye, new Vec3(x, target.getY() + 0.1, z));
    }

    static boolean clear(Level level, Vec3 from, Vec3 to) {
        return BlockGetter.<Boolean, Level>traverseBlocks(from, to, level, (in, pos) -> {
            var state = in.getBlockState(pos);
            if (state.isAir()) return null;
            // One sinks into it, but nobody can see through it.
            if (state.is(Blocks.POWDER_SNOW)) return false;
            var shape = state.getVisualShape(in, pos, CollisionContext.empty());
            return shape.isEmpty() || shape != Shapes.block() && shape.clip(from, to, pos) == null ? null : Boolean.FALSE;
        }, in -> true);
    }
}
