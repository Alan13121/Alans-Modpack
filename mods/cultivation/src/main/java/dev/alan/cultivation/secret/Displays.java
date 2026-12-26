package dev.alan.cultivation.secret;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Swords that are only there to be seen: vanilla item displays, set up the way a command would, because they cannot be set up otherwise. */
final class Displays {
    private Displays() {}

    /**
     * @param yaw  around the vertical axis, in degrees
     * @param roll of the picture around its own middle, in degrees
     */
    static Display.ItemDisplay sword(ServerLevel level, Item item, Vec3 at, float yaw, float roll, float size, String tag) {
        var data = new CompoundTag();
        var stack = new CompoundTag();
        stack.putString("id", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString());
        stack.putInt("count", 1);
        data.put("item", stack);
        data.putString("item_display", "none");
        data.putInt("teleport_duration", 2);
        var turn = new Quaternionf().rotationZ((float) Math.toRadians(roll));
        var transformation = new CompoundTag();
        transformation.put("left_rotation", floats(turn.x, turn.y, turn.z, turn.w));
        transformation.put("right_rotation", floats(0, 0, 0, 1));
        transformation.put("translation", floats(0, 0, 0));
        transformation.put("scale", floats(size, size, size));
        data.put("transformation", transformation);
        var display = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
        display.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
        display.snapTo(at.x, at.y, at.z, yaw, 0);
        display.addTag(tag);
        level.addFreshEntity(display);
        return display;
    }

    private static ListTag floats(float... values) {
        var list = new ListTag();
        for (float value : values) list.add(FloatTag.valueOf(value));
        return list;
    }
}
