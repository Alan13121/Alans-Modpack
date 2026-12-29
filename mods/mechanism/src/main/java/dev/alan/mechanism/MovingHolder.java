package dev.alan.mechanism;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import net.minecraft.world.level.Level;

/** Every level knows the blocks that move in it, on both sides, and the blocks that mechanisms give a signal at. */
public interface MovingHolder {
    List<MovingBlocks> mechanism$moving();
    LongSet mechanism$powered();

    static List<MovingBlocks> of(Level level) { return ((MovingHolder) level).mechanism$moving(); }
    static LongSet powered(Level level) { return ((MovingHolder) level).mechanism$powered(); }
}
