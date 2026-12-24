package dev.alan.cultivation.tribulation;

import dev.alan.cultivation.sword.SwordArts;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Swinging any sword just before the strike lands cuts the lightning in two. Open to every path. */
public final class SwordParry implements TribulationDefense {
    /** How long after a swing the blade still cuts lightning. */
    public static final int WINDOW = 10;

    @Override public float modifyDamage(Tribulation tribulation, float damage) {
        var player = tribulation.player();
        if (damage <= 0 || !SwordArts.swungWithin(player, WINDOW)) return damage;
        var level = player.level();
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX(), player.getY() + 1.8, player.getZ(), 3, 0.5, 0.3, 0.5, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.8, player.getZ(), 40, 0.6, 0.6, 0.6, 0.4);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 1.7f);
        player.sendOverlayMessage(Component.translatable("cultivation.message.parry"));
        return 0;
    }
}
