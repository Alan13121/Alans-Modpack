package dev.alan.atlas.client.api;

import dev.alan.atlas.map.Sign;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Something on the map for this tick only.
 *
 * @param oldX  where it was a tick ago, so that it moves smoothly
 * @param color without alpha
 * @param alpha from 0 to 1
 * @param far   whether it sticks to the edge of the minimap when it is too far away for it
 * @param who   id of the entity it stands for, or -1: of several icons for the same one only one is drawn
 * @param note  what the large map says when one points at it, or null for no more than the sign
 */
public record MapIcon(double x, double z, double oldX, double oldZ, Sign sign, int color, float alpha, boolean far, Component name, int who, @Nullable Component note) {
    public static MapIcon at(double x, double z, Sign sign, int color, Component name) { return new MapIcon(x, z, x, z, sign, color, 1, false, name, -1, null); }
    public static MapIcon of(Entity entity, Sign sign, int color) { return at(entity.getX(), entity.getZ(), sign, color, entity.getDisplayName()).from(entity.xOld, entity.zOld).who(entity.getId()); }

    public MapIcon from(double oldX, double oldZ) { return new MapIcon(x, z, oldX, oldZ, sign, color, alpha, far, name, who, note); }
    public MapIcon who(int who) { return new MapIcon(x, z, oldX, oldZ, sign, color, alpha, far, name, who, note); }
    public MapIcon alpha(float alpha) { return new MapIcon(x, z, oldX, oldZ, sign, color, alpha, far, name, who, note); }
    public MapIcon name(Component name) { return new MapIcon(x, z, oldX, oldZ, sign, color, alpha, far, name, who, note); }
    public MapIcon note(@Nullable Component note) { return new MapIcon(x, z, oldX, oldZ, sign, color, alpha, far, name, who, note); }
    public MapIcon always() { return new MapIcon(x, z, oldX, oldZ, sign, color, alpha, true, name, who, note); }

    public double x(float partial) { return oldX + (x - oldX) * partial; }
    public double z(float partial) { return oldZ + (z - oldZ) * partial; }
}
