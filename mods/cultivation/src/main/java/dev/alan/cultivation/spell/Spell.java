package dev.alan.cultivation.spell;

import static dev.alan.cultivation.spell.Element.*;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/** One spell per element, and one combination per pair of elements. */
public enum Spell implements StringRepresentable {
    GOLDEN_NEEDLES(METAL, null), VINES(WOOD, null), TIDE(WATER, null), FIREBALL(FIRE, null), STONE_WALL(EARTH, null),
    LEAF_BLADES(METAL, WOOD), ICE_LANCE(METAL, WATER), MOLTEN_RAIN(METAL, FIRE), EARTH_SPIKES(METAL, EARTH), HEALING_RAIN(WOOD, WATER),
    FIRE_PHOENIX(WOOD, FIRE), TREE_SPIRIT(WOOD, EARTH), STEAM_BURST(WATER, FIRE), SWAMP(WATER, EARTH), METEOR(FIRE, EARTH);

    public static final Codec<Spell> CODEC = StringRepresentable.fromEnum(Spell::values);
    /** Realm indexes on the common ladder. */
    public static final int SPELL_REALM = 2, COMBO_REALM = 3;

    public final Element first;
    public final @Nullable Element second;

    Spell(Element first, @Nullable Element second) {
        this.first = first;
        this.second = second;
    }

    /** The spell of these elements in either order; the same element twice, or null, means the single spell. */
    public static Spell of(Element a, @Nullable Element b) {
        for (Spell spell : values()) {
            if (b == null || a == b ? spell.first == a && spell.second == null
                : spell.first == a && spell.second == b || spell.first == b && spell.second == a) return spell;
        }
        throw new IllegalStateException("No spell for " + a + " and " + b);
    }

    public boolean combo() { return second != null; }

    public boolean learned(SpellBook book, int realm) {
        return book.gathered(first) && realm >= (combo() ? COMBO_REALM : SPELL_REALM) && (second == null || book.gathered(second));
    }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "cultivation.spell." + getSerializedName(); }
}
