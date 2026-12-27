package dev.alan.cultivation.talisman;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;

/** Lightning to look at and listen to. The vanilla one would also set fires, wake lightning rods, clean copper and change creatures, even when it is only for show. */
final class Bolt extends LightningBolt {
    private static final int TICKS = 12;

    private Bolt(ServerLevel level) {
        super(EntityTypes.LIGHTNING_BOLT, level);
        setVisualOnly(true);
    }

    static void strike(ServerLevel level, Vec3 at) {
        var bolt = new Bolt(level);
        bolt.snapTo(at.x, at.y, at.z);
        level.addFreshEntity(bolt);
    }

    /** Clients draw it by themselves. */
    @Override public void tick() { if (tickCount > TICKS) discard(); }
    @Override public boolean shouldBeSaved() { return false; }
}
