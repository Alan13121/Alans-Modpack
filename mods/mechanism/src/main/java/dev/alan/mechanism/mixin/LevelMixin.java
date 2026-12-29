package dev.alan.mechanism.mixin;

import dev.alan.mechanism.MovingBlocks;
import dev.alan.mechanism.MovingHolder;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Moving blocks have the shape of all their blocks; an ordinary entity is only one box. And mechanisms can give a signal at any block. */
@Mixin(Level.class)
abstract class LevelMixin implements LevelAccessor, MovingHolder {
    @Unique private final List<MovingBlocks> mechanism$moving = new ArrayList<>();

    @Unique private final LongSet mechanism$powered = new LongOpenHashSet();

    @Override public List<MovingBlocks> mechanism$moving() { return mechanism$moving; }
    @Override public LongSet mechanism$powered() { return mechanism$powered; }

    @Override public int getSignal(BlockPos pos, Direction direction) { return mechanism$powered.contains(pos.asLong()) ? 15 : LevelAccessor.super.getSignal(pos, direction); }
    @Override public boolean hasNeighborSignal(BlockPos pos) { return mechanism$powered.contains(pos.asLong()) || LevelAccessor.super.hasNeighborSignal(pos); }
    @Override public int getBestNeighborSignal(BlockPos pos) { return mechanism$powered.contains(pos.asLong()) ? 15 : LevelAccessor.super.getBestNeighborSignal(pos); }

    @Override public List<VoxelShape> getEntityCollisions(@Nullable Entity source, AABB area) {
        List<VoxelShape> others = LevelAccessor.super.getEntityCollisions(source, area);
        if (mechanism$moving.isEmpty()) return others;
        var all = new ArrayList<>(others);
        MovingBlocks.collide((Level) (Object) this, source, area, all);
        return all;
    }
}
