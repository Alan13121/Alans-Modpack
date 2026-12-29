package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.Block;

/** Blocks that go the same way together. A double door has two of these. */
record Group(Direction way, Cells cells) {
    BlockPos shift(int offset) { return BlockPos.ZERO.relative(way, offset); }

    static CompoundTag save(List<Group> groups) {
        var list = new ListTag();
        for (Group group : groups) {
            var tag = group.cells.save();
            tag.putString("way", group.way.getSerializedName());
            list.add(tag);
        }
        var all = new CompoundTag();
        all.put("groups", list);
        return all;
    }

    static List<Group> load(CompoundTag tag, HolderGetter<Block> blocks) {
        var groups = new ArrayList<Group>();
        var list = tag.getListOrEmpty("groups");
        for (int i = 0; i < list.size(); i++) {
            var group = list.getCompoundOrEmpty(i);
            groups.add(new Group(Direction.byName(group.getStringOr("way", "")), Cells.load(group, blocks)));
        }
        return groups;
    }

    /** Only those that are inside walls at this distance from home, or only those that are not. */
    static List<Group> hidden(List<Group> groups, int offset, boolean hidden) {
        var some = new ArrayList<Group>();
        for (Group group : groups) {
            var cells = group.cells.hidden(offset, hidden);
            if (!cells.isEmpty()) some.add(new Group(group.way, new Cells(cells)));
        }
        return some;
    }
}
