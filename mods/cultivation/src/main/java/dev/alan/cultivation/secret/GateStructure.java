package dev.alan.cultivation.secret;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Old gates standing on dry, fairly level ground in the overworld, not yet opened. */
public final class GateStructure extends Structure {
    public static final MapCodec<GateStructure> CODEC = simpleCodec(GateStructure::new);
    /** How much the ground may rise and fall under the steps. */
    private static final int UNEVEN = 5;
    private static final int HALF = 6;

    public GateStructure(StructureSettings settings) { super(settings); }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ(), low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        var generator = context.chunkGenerator();
        for (int dx = -5; dx <= 5; dx += 5) for (int dz = -5; dz <= 5; dz += 5) {
            int ground = generator.getFirstFreeHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
            if (generator.getFirstFreeHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()) != ground) return Optional.empty();
            low = Math.min(low, ground);
            high = Math.max(high, ground);
        }
        if (high - low > UNEVEN) return Optional.empty();
        var base = new BlockPos(x, (low + high) / 2, z);
        var facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        return Optional.of(new GenerationStub(base, builder -> builder.addPiece(new Piece(base, facing))));
    }

    @Override public StructureType<?> type() { return SecretContent.STRUCTURE; }

    public static final class Piece extends StructurePiece {
        private final BlockPos base;
        private final Direction facing;

        Piece(BlockPos base, Direction facing) {
            super(SecretContent.PIECE, 0, new BoundingBox(base.getX() - HALF, base.getY(), base.getZ() - HALF, base.getX() + HALF, base.getY() + GateShape.HEIGHT, base.getZ() + HALF));
            this.base = base;
            this.facing = facing;
        }

        public Piece(CompoundTag tag) {
            super(SecretContent.PIECE, tag);
            base = tag.read("Base", BlockPos.CODEC).orElseThrow();
            facing = tag.read("Facing", Direction.CODEC).orElseThrow();
        }

        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.store("Base", BlockPos.CODEC, base);
            tag.store("Facing", Direction.CODEC, facing);
        }

        /** Called once per chunk the gate reaches into, each time with that chunk's box. */
        @Override public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos reference) {
            GateShape.build(level, base, facing, box::isInside);
            for (BlockPos pos : GateShape.doorway(base, facing)) if (box.isInside(pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), GateShape.FLAGS);
            for (int right = -4; right <= 4; right++) for (int ahead = -1; ahead <= 1; ahead++) {
                var pos = base.relative(facing.getClockWise(), right).relative(facing, ahead).mutable();
                for (int down = 1; down <= UNEVEN + 1 && box.isInside(pos.move(0, -1, 0)); down++) {
                    if (level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP)) break;
                    level.setBlock(pos, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), GateShape.FLAGS);
                }
            }
            if (box.isInside(GateShape.core(base))) level.setBlock(GateShape.core(base), SecretContent.GATE_CORE.defaultBlockState().setValue(GateCoreBlock.FACING, facing), GateShape.FLAGS);
        }
    }
}
