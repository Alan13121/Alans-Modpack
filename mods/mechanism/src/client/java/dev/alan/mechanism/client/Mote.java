package dev.alan.mechanism.client;

import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.MovingBlocks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** A point of light that comes off the runes and drifts away. */
final class Mote extends SimpleAnimatedParticle {
    private Mote(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, sprites, -0.004f);
        xd = dx;
        yd = dy;
        zd = dz;
        hasPhysics = false;
        quadSize *= 0.55f + random.nextFloat() * 0.5f;
        lifetime = 24 + random.nextInt(18);
        setColor(0xD8FFF6);
        setFadeColor(0x6FE8E0);
        setSpriteFromAge(sprites);
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz, RandomSource random) {
            return new Mote(level, x, y, z, dx, dy, dz, sprites);
        }
    }

    static void rise(ClientLevel level, MovingBlocks blocks) {
        if (blocks.cells() == null || blocks.elapsed() > blocks.motion().ticks()) return;
        var runes = Look.of(blocks, level).runes;
        if (runes.isEmpty()) return;
        var random = level.getRandom();
        Vec3 way = blocks.direction().getUnitVec3(), speed = way.scale((blocks.offset() - blocks.previousOffset()) * 0.4);
        for (int i = Math.clamp(runes.size() / 16, 1, 8); i > 0; i--) {
            var rune = runes.get(random.nextInt(runes.size()));
            if (rune.cell().hidden(blocks.offset())) continue;
            Vec3 side = rune.side().getUnitVec3(), edge = rune.edge().getUnitVec3();
            Vec3 at = Vec3.atCenterOf(rune.cell().pos()).add(way.scale(rune.cell().reach(blocks.offset()))).add(side.scale(0.55)).add(edge.scale(0.4)).add(side.cross(edge).scale(random.nextDouble() - 0.5));
            Vec3 drift = speed.add(side.scale(0.015 + random.nextDouble() * 0.02)).add((random.nextDouble() - 0.5) * 0.02, 0.01, (random.nextDouble() - 0.5) * 0.02);
            level.addParticle(MechanismsMod.MOTE, at.x, at.y, at.z, drift.x, drift.y, drift.z);
        }
    }
}
