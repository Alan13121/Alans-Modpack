package dev.alan.cultivation.beast;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;

/** The sounds of the animal each kind looks like. */
public final class BeastVoice {
    private BeastVoice() {}

    private static WolfSoundVariant.WolfSoundSet wolf() { return SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC).adultSounds(); }

    public static SoundEvent ambient(BeastKind kind) {
        return switch (kind) {
            case GOLDREND_WOLF -> wolf().growlSound().value();
            case VINE_SPIDER -> SoundEvents.SPIDER_AMBIENT;
            case DARKWATER_TURTLE -> SoundEvents.TURTLE_AMBIENT_LAND;
            case FLAME_FOX -> SoundEvents.FOX_AMBIENT;
            case MOUNTAIN_BEAR -> SoundEvents.POLAR_BEAR_AMBIENT;
        };
    }

    public static SoundEvent hurt(BeastKind kind) {
        return switch (kind) {
            case GOLDREND_WOLF -> wolf().hurtSound().value();
            case VINE_SPIDER -> SoundEvents.SPIDER_HURT;
            case DARKWATER_TURTLE -> SoundEvents.TURTLE_HURT;
            case FLAME_FOX -> SoundEvents.FOX_HURT;
            case MOUNTAIN_BEAR -> SoundEvents.POLAR_BEAR_HURT;
        };
    }

    public static SoundEvent death(BeastKind kind) {
        return switch (kind) {
            case GOLDREND_WOLF -> wolf().deathSound().value();
            case VINE_SPIDER -> SoundEvents.SPIDER_DEATH;
            case DARKWATER_TURTLE -> SoundEvents.TURTLE_DEATH;
            case FLAME_FOX -> SoundEvents.FOX_DEATH;
            case MOUNTAIN_BEAR -> SoundEvents.POLAR_BEAR_DEATH;
        };
    }

    static SoundEvent warning(BeastKind kind) {
        return switch (kind) {
            case GOLDREND_WOLF -> wolf().growlSound().value();
            case VINE_SPIDER -> SoundEvents.SPIDER_AMBIENT;
            case DARKWATER_TURTLE -> SoundEvents.SHULKER_CLOSE;
            case FLAME_FOX -> SoundEvents.FOX_AGGRO;
            case MOUNTAIN_BEAR -> SoundEvents.POLAR_BEAR_WARNING;
        };
    }

    /** The bigger, the deeper. */
    public static float depth(int grade) { return 1.1f - 0.12f * grade; }
}
