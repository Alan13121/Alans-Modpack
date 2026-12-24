package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.Stage;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** What each pill does, by grade. */
public final class PillEffects {
    private static final int[] CULTIVATION = {60, 150, 400, 800, 1500, 2500, 4000, 7000, 12000};
    private static final int[] HEALING = {6, 10, 16, 24, 34, 46, 60, 80, 200};
    public static final double SPEED = 0.15, MINING = 0.25;
    private PillEffects() {}

    public static int cultivation(int grade) { return CULTIVATION[grade - 1]; }
    public static int healing(int grade) { return HEALING[grade - 1]; }
    public static int seconds(int grade) { return 60 + 30 * (grade - 1); }
    /** Share of damage a vajra pill takes off. */
    public static float hardness(int grade) { return Math.min(0.9f, 0.1f * grade); }
    /** Share of tribulation lightning a tribulation pill takes off. */
    public static float calming(int grade) { return 0.08f * grade; }

    /** Why swallowing the pill would be a waste, or null when it is not. Both sides ask. */
    static @Nullable Component useless(Player player, Pill pill, int grade) {
        if (pill == Pill.TRIBULATION && AlchemyContent.record(player).warded() >= grade) return Component.translatable("cultivation.message.already_warded");
        if (pill != Pill.QI_GATHERING) return null;
        var path = Cultivations.path(player);
        if (path == null) return Component.translatable("cultivation.message.no_path");
        PathProgress progress = Cultivations.progress(player);
        if (path == CultivationMod.DEMON && progress.atLastRealm(path.realms())) return Component.translatable("cultivation.message.only_avatar");
        if (path == CultivationMod.PILL && grade <= progress.realm()) return Component.translatable("cultivation.message.pill_too_low", Grade.name(progress.realm() + 1));
        return progress.stage(path.realms()) == Stage.PEAK ? Component.translatable("cultivation.message.at_peak") : null;
    }

    static void apply(LivingEntity target, Pill pill, int grade) {
        switch (pill) {
            case QI_GATHERING -> {
                if (!(target instanceof ServerPlayer player) || useless(player, pill, grade) != null) return;
                // Alchemists do not grow by practice: the pill stands for one more kind they have mastered.
                Cultivations.practise(player, Cultivations.path(player) == CultivationMod.PILL ? 1 : cultivation(grade), 0);
            }
            case REJUVENATION -> target.heal(healing(grade));
            case VAJRA -> target.addEffect(new MobEffectInstance(AlchemyContent.VAJRA, seconds(grade) * 20, grade - 1));
            case SWIFTNESS -> target.addEffect(new MobEffectInstance(AlchemyContent.SWIFTNESS, seconds(grade) * 20, grade - 1));
            case TRIBULATION -> {
                if (target instanceof ServerPlayer player && AlchemyContent.record(player).warded() < grade) AlchemyContent.update(player, r -> r.ward(grade));
            }
        }
        if (target instanceof ServerPlayer player) dev.alan.cultivation.demon.DemonArts.swallow(player, grade);
        if (target.level() instanceof net.minecraft.server.level.ServerLevel level)
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY(0.6), target.getZ(), 8, 0.4, 0.5, 0.4, 0);
    }

    /** What is left of a hit after a vajra pill. */
    public static float hardened(LivingEntity target, DamageSource source, float damage) {
        var effect = target.getEffect(AlchemyContent.VAJRA);
        return effect == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? damage : damage * (1 - hardness(effect.getAmplifier() + 1));
    }
}
