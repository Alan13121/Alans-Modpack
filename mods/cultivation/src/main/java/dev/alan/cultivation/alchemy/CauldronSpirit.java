package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.spell.TreeSpirit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The spirit of a cauldron. One at a time, and it stays until it falls or its master changes paths. */
public final class CauldronSpirit extends TreeSpirit {
    public CauldronSpirit(EntityType<? extends IronGolem> type, Level level) { super(type, level); }

    @Override protected int life() { return Integer.MAX_VALUE; }
    @Override protected Path path() { return CultivationMod.PILL; }

    /** Calls the spirit, or sends it back when it is already there. */
    static void toggle(ServerPlayer master, Vec3 at, float power) {
        var level = master.level();
        var mine = level.getEntities(AlchemyContent.CAULDRON_SPIRIT, e -> e.servesPlayer(master));
        if (!mine.isEmpty()) {
            for (var spirit : mine) spirit.leave();
            return;
        }
        var spirit = new CauldronSpirit(AlchemyContent.CAULDRON_SPIRIT, level);
        spirit.master = master;
        spirit.snapTo(at.x, at.y, at.z, master.getYRot(), 0);
        spirit.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(power);
        spirit.getAttribute(Attributes.MAX_HEALTH).setBaseValue(power * 10);
        spirit.setHealth(spirit.getMaxHealth());
        spirit.getAttribute(Attributes.SCALE).setBaseValue(0.75);
        level.addFreshEntity(spirit);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 1, at.z, 50, 0.5, 0.9, 0.5, 0.03);
    }
}
