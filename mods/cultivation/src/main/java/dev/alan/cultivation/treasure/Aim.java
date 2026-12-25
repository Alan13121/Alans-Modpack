package dev.alan.cultivation.treasure;

import dev.alan.cultivation.Targets;
import dev.alan.cultivation.spell.Spells;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Who stands before a player. */
final class Aim {
    private Aim() {}

    /** Enemies in a wedge before the player, and whatever is looked at even when it is no enemy. @param width cosine of half the angle */
    static List<LivingEntity> inFront(ServerPlayer player, double reach, double width) {
        LivingEntity aimed = Spells.aim(player, 1, 1, reach).target();
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach), e -> {
            if (e == aimed) return true;
            if (!Targets.isEnemy(player, e)) return false;
            Vec3 to = e.position().subtract(player.position()).horizontal();
            double distance = to.length();
            // Whoever stands right on top of the player is hit from any side.
            return distance - e.getBbWidth() / 2 <= reach && (distance < e.getBbWidth() / 2 + 0.5 || to.dot(ahead) / distance >= width) && player.hasLineOfSight(e);
        });
    }
}
