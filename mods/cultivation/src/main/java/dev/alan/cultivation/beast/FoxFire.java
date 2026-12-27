package dev.alan.cultivation.beast;

import dev.alan.cultivation.spell.Element;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The balls of fox fire someone has thrown. They drift after the target, are drawn with particles and leave blocks alone. */
public final class FoxFire {
    private static final class Flame {
        Vec3 at, motion;
        int life = 50;

        Flame(Vec3 at, Vec3 motion) {
            this.at = at;
            this.motion = motion;
        }
    }

    private final List<Flame> flames = new ArrayList<>();

    void add(Vec3 at, Vec3 motion) { flames.add(new Flame(at, motion)); }

    public void tick(ServerLevel level, BeastBody beast) {
        var self = beast.self();
        flames.removeIf(flame -> {
            var target = self.getTarget();
            double speed = flame.motion.length();
            if (target != null) flame.motion = flame.motion.normalize().scale(0.9).add(target.getBoundingBox().getCenter().subtract(flame.at).normalize().scale(0.1)).normalize().scale(speed);
            Vec3 next = flame.at.add(flame.motion);
            boolean wall = level.clip(new ClipContext(flame.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self)).getType() != HitResult.Type.MISS;
            boolean hit = false;
            if (!wall) for (var victim : beast.victims(new AABB(flame.at, next).inflate(0.4))) {
                beast.strike(level, victim, 1, true);
                hit = true;
                break;
            }
            flame.at = next;
            level.sendParticles(ParticleTypes.FLAME, next.x, next.y, next.z, 5, 0.12, 0.12, 0.12, 0.01);
            level.sendParticles(new DustParticleOptions(Element.FIRE.color, 1.4f), next.x, next.y, next.z, 2, 0.1, 0.1, 0.1, 0);
            if (!wall && !hit && --flame.life > 0) return false;
            level.sendParticles(ParticleTypes.LAVA, next.x, next.y, next.z, 6, 0.2, 0.2, 0.2, 0);
            level.playSound(null, next.x, next.y, next.z, SoundEvents.FIRECHARGE_USE, self.getSoundSource(), 0.6f, 1.4f);
            return true;
        });
    }
}
