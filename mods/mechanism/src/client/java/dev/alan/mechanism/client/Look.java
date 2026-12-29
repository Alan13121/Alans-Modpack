package dev.alan.mechanism.client;

import dev.alan.mechanism.Cells;
import dev.alan.mechanism.MovingBlocks;
import dev.alan.mechanism.SwitchBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What there is to draw of some moving blocks; worked out once. */
final class Look {
    /** A strip of runes on one side of a block, along its edge. @param edge which edge of that side */
    record Rune(Cells.Cell cell, Direction side, Direction edge) {}
    /** One with a renderer of its own, such as a chest. */
    record Inside(Cells.Cell cell, BlockEntity entity) {}

    /** One block as the game draws it, among the others. */
    static final class Piece extends MovingBlockRenderState {
        private final Cells cells;
        final Vec3i shift;
        final Cells.Cell cell;

        Piece(Cells cells, Cells.Cell cell, Vec3i shift, ClientLevel level) {
            this.cells = cells;
            this.shift = shift;
            this.cell = cell;
            randomSeedPos = cell.pos();
            blockPos = cell.pos().offset(shift);
            blockState = shown(cell);
            biome = level.getBiome(blockPos);
            cardinalLighting = level.cardinalLighting();
            lightEngine = level.getLightEngine();
        }

        @Override public BlockState getBlockState(BlockPos pos) { return cells.with(cell, pos.subtract(shift)); }
    }

    /** Forgotten together with the entity. */
    private static final Map<MovingBlocks, Look> KNOWN = new HashMap<>();

    final List<Rune> runes = new ArrayList<>();
    final List<Inside> inside = new ArrayList<>();
    private final Cells cells;
    /** Those that can be seen at all. */
    private final List<Cells.Cell> outer = new ArrayList<>();
    private List<Piece> pieces = List.of();
    private int far = Integer.MIN_VALUE;

    /** Only once it has its blocks. */
    static Look of(MovingBlocks blocks, ClientLevel level) { return KNOWN.computeIfAbsent(blocks, key -> new Look(key.cells(), level)); }
    static void forget(MovingBlocks blocks) { KNOWN.remove(blocks); }

    private Look(Cells cells, ClientLevel level) {
        this.cells = cells;
        for (Cells.Cell cell : cells.all) {
            if (cell.state().getRenderShape() == RenderShape.MODEL)
                for (Direction side : Direction.values())
                    if (!cells.covered(cell, side)) {
                        outer.add(cell);
                        break;
                    }
            if (cell.state().getBlock() instanceof EntityBlock block) {
                BlockEntity entity = cell.data() == null ? null : BlockEntity.loadStatic(cell.pos(), cell.state(), cell.data(), level.registryAccess());
                if (entity == null) entity = block.newBlockEntity(cell.pos(), cell.state());
                if (entity != null) {
                    entity.setLevel(level);
                    inside.add(new Inside(cell, entity));
                }
            }
            if (!whole(cell.state())) continue;
            for (Direction side : Direction.values()) {
                if (whole(cells.beside(cell, side))) continue;
                for (Direction edge : Direction.values())
                    if (edge.getAxis() != side.getAxis() && !whole(cells.beside(cell, edge))) runes.add(new Rune(cell, side, edge));
            }
        }
    }

    /** A switch looks like what it is disguised as. */
    private static BlockState shown(Cells.Cell cell) {
        if (!(cell.state().getBlock() instanceof SwitchBlock) || cell.data() == null) return cell.state();
        return cell.data().read("look", BlockState.CODEC).orElse(cell.state());
    }

    private static boolean whole(BlockState state) { return !state.isAir() && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO); }

    /** @param far where they are now, in whole blocks; the light there falls on them */
    List<Piece> pieces(Direction way, int far, ClientLevel level) {
        if (far != this.far) {
            this.far = far;
            var pieces = new ArrayList<Piece>(outer.size());
            for (Cells.Cell cell : outer) pieces.add(new Piece(cells, cell, way.getUnitVec3i().multiply((int) cell.reach(far)), level));
            this.pieces = pieces;
        }
        return pieces;
    }
}
