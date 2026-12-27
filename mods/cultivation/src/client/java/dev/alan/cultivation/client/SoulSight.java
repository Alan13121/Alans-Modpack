package dev.alan.cultivation.client;

import dev.alan.cultivation.garden.Tea;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulEntity;
import dev.alan.cultivation.soul.SoulKind;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;

/** Soul cultivators see living things through walls. Only drawn on the own screen; nobody else sees the outlines. */
public final class SoulSight {
    private static final int HOSTILE = 0xFFFF6A5E, GREAT = 0xFFFFC94A, OTHER = 0xFF9FE4FF;
    private SoulSight() {}

    /** Outline colour of an entity, or 0 for none. */
    public static int color(Entity entity) {
        var player = Minecraft.getInstance().player;
        if (player == null || entity == player || !(entity instanceof LivingEntity living) || living instanceof SoulEntity || living instanceof ArmorStand || !living.isAlive()) return 0;
        // Detached stand-ins in screens and inside ghosts have negative ids.
        if (entity.getId() >= 0 && living instanceof Beast && Tea.SIGHT.works(player) && entity.distanceToSqr(player) <= Tea.SIGHT_RANGE * Tea.SIGHT_RANGE) return GREAT;
        if (entity.getId() < 0 || Cultivations.path(player) != CultivationMod.SOUL || !SoulArts.store(player).sight()) return 0;
        double range = SoulArts.sight(Cultivations.progress(player).realm());
        if (entity.distanceToSqr(player) > range * range) return 0;
        return living.getMaxHealth() >= SoulKind.MIGHTY ? GREAT : living instanceof Enemy ? HOSTILE : OTHER;
    }
}
