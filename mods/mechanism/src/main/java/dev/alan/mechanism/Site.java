package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Rotation;

/** Where a blueprint is to be built. @param at the corner with the smallest numbers @param turn quarters clockwise @param size of the blueprint before it is turned */
public record Site(UUID plan, BlockPos at, int turn, Vec3i size) {
    public static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("plan").forGetter(Site::plan), BlockPos.CODEC.fieldOf("at").forGetter(Site::at),
        Codec.INT.optionalFieldOf("turn", 0).forGetter(Site::turn), Vec3i.CODEC.fieldOf("size").forGetter(Site::size)).apply(i, Site::new));

    public Site {
        at = at.immutable();
        turn &= 3;
    }

    public Rotation rotation() { return Rotation.values()[turn]; }
    public int wide() { return turn % 2 == 0 ? size.getX() : size.getZ(); }
    public int high() { return size.getY(); }
    public int deep() { return turn % 2 == 0 ? size.getZ() : size.getX(); }
    public Frame frame() { return Frame.of(at, at.offset(wide() - 1, high() - 1, deep() - 1)); }

    /** Where a place in the blueprint is in the world. */
    public BlockPos place(int x, int y, int z) {
        return switch (turn) {
            case 1 -> at.offset(size.getZ() - 1 - z, y, x);
            case 2 -> at.offset(size.getX() - 1 - x, y, size.getZ() - 1 - z);
            case 3 -> at.offset(z, y, size.getX() - 1 - x);
            default -> at.offset(x, y, z);
        };
    }

    /** The place in the blueprint that belongs to one in the world; the number of it, see {@link Blueprint#index}, or -1 outside. */
    public int index(int worldX, int worldY, int worldZ) {
        int i = worldX - at.getX(), y = worldY - at.getY(), k = worldZ - at.getZ();
        if (i < 0 || y < 0 || k < 0 || i >= wide() || y >= high() || k >= deep()) return -1;
        int x = switch (turn) { case 1 -> k; case 2 -> size.getX() - 1 - i; case 3 -> size.getX() - 1 - k; default -> i; };
        int z = switch (turn) { case 1 -> size.getZ() - 1 - i; case 2 -> size.getZ() - 1 - k; case 3 -> i; default -> k; };
        return (y * size.getZ() + z) * size.getX() + x;
    }

    /** Turned by a quarter, with its middle where it was. */
    public Site turned() {
        var next = new Site(plan, at, turn + 1, size);
        return new Site(plan, at.offset((wide() - next.wide()) / 2, 0, (deep() - next.deep()) / 2), next.turn, size);
    }
    public Site moved(BlockPos at) { return new Site(plan, at, turn, size); }
}
