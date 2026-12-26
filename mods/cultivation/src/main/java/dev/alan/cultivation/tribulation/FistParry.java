package dev.alan.cultivation.tribulation;

import dev.alan.cultivation.body.BodyArts;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** A bare fist swung just before the strike lands breaks half of the lightning; the rest still has to be taken. Open to every path. */
public final class FistParry implements TribulationDefense {
    @Override public float modifyDamage(Tribulation tribulation, float damage) {
        var player = tribulation.player();
        if (damage <= 0 || !BodyArts.punchedWithin(player, SwordParry.WINDOW)) return damage;
        var level = player.level();
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 2, player.getZ(), 12, 0.3, 0.2, 0.3, 0.1);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 2, player.getZ(), 40, 0.6, 0.6, 0.6, 0.4);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 1f, 1.2f);
        player.sendOverlayMessage(Component.translatable("cultivation.message.fist_parry"));
        return damage / 2;
    }
}
