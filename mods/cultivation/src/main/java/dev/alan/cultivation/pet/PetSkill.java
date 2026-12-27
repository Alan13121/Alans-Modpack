package dev.alan.cultivation.pet;

import dev.alan.cultivation.beast.BeastKind;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** What a pet can do, in the order in which it learns it. */
public enum PetSkill {
    MOVE(1, true), RIDE(1, true), GUARD(11, true), HONED(21, true), SWIFT(31, false), FLIGHT(41, false), KING(PetLevel.MAX, false);

    /** The level from which a pet has it. */
    public final int level;
    /** Whether it is something else for each kind. */
    private final boolean own;

    PetSkill(int level, boolean own) {
        this.level = level;
        this.own = own;
    }

    public boolean known(int level) { return level >= this.level; }
    public Component title() { return Component.translatable("cultivation.pet.skill." + name().toLowerCase(Locale.ROOT)); }
    public String textKey(BeastKind kind) { return "cultivation.pet." + name().toLowerCase(Locale.ROOT) + (own ? "." + kind.key() : ".text"); }
    public Component text(BeastKind kind) { return Component.translatable(textKey(kind)); }
}
