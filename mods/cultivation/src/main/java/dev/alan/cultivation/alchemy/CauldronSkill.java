package dev.alan.cultivation.alchemy;

import com.mojang.serialization.Codec;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Spell;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/** What an alchemist can release with the cast key, in wheel order. */
public enum CauldronSkill implements StringRepresentable {
    // Instant refining: one element, let go at once. Open to every alchemist with a cauldron at hand.
    REFINE_WOOD(Element.WOOD, null), REFINE_FIRE(Element.FIRE, null), REFINE_EARTH(Element.EARTH, null), REFINE_METAL(Element.METAL, null), REFINE_WATER(Element.WATER, null),
    // Every bound cauldron can do these.
    SUPPRESS(null, null), CAPTURE(null, null), WARD(null, null),
    // One per kind of cauldron.
    FLAMES(null, CauldronType.HEAVEN_BURNING), FROST(null, CauldronType.DARK_ICE), SONIC(null, CauldronType.SOUL_SHAKING), SPIRIT(null, CauldronType.SPIRIT_RAISING),
    BLINK(null, CauldronType.VOID), GATHER(null, CauldronType.COSMOS), DRAGONS(null, CauldronType.NINE_DRAGONS), CREATION(null, CauldronType.CREATION);

    public static final Codec<CauldronSkill> CODEC = StringRepresentable.fromEnum(CauldronSkill::values);

    /** The element an instant refinement burns; null for cauldron skills. */
    public final @Nullable Element element;
    /** The kind of cauldron that brings the skill; null when any will do. */
    public final @Nullable CauldronType source;

    CauldronSkill(@Nullable Element element, @Nullable CauldronType source) {
        this.element = element;
        this.source = source;
    }

    public boolean known(NativeCauldron cauldron) { return element != null || (source == null ? cauldron.bound() : cauldron.kinds().contains(source)); }

    /** Everything a player with this cauldron can use. */
    public static List<CauldronSkill> all(NativeCauldron cauldron) {
        var skills = new ArrayList<CauldronSkill>();
        for (CauldronSkill skill : values()) if (skill.known(cauldron)) skills.add(skill);
        return skills;
    }

    /** The spell an instant refinement lets go. */
    public Spell spell() { return Spell.of(element, null); }

    public int color() { return element != null ? element.color : 0xFFD890; }
    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "cultivation.cauldron_skill." + getSerializedName(); }
}
