package dev.alan.cultivation.sword;

import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.treasure.Inlay;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The character of a sword spirit. The core in the sword decides; without one it is as steady as metal. */
public enum Temper {
    STEADY(400, 1, 0.25f, 0), LIVELY(120, 1.5f, 0.35f, 0), SLOW(300, 0.45f, 0.08f, 0), RESTLESS(160, 1.7f, 0.5f, 0.035f), STILL(Integer.MAX_VALUE, 0.5f, 0.06f, 0);

    /** Ticks between two whims, at least. */
    public final int rest;
    /** How fast it goes about them, and how much of a turn it makes in one tick. */
    public final float speed, turn;
    /** How far it trembles all the time, in blocks. */
    public final float shiver;

    Temper(int rest, float speed, float turn, float shiver) {
        this.rest = rest;
        this.speed = speed;
        this.turn = turn;
        this.shiver = shiver;
    }

    /** Whether it ever leaves its place for fun. */
    public boolean playful() { return this != STILL; }

    public static Temper of(@Nullable Element element) {
        return switch (element) {
            case WOOD -> LIVELY;
            case WATER -> SLOW;
            case FIRE -> RESTLESS;
            case EARTH -> STILL;
            case METAL -> STEADY;
            case null -> STEADY;
        };
    }

    public static Temper of(ItemStack sword) {
        Inlay inlay = Inlay.of(sword);
        return of(inlay == null ? null : inlay.element());
    }

    public String translationKey() { return "cultivation.temper." + name().toLowerCase(java.util.Locale.ROOT); }
}
