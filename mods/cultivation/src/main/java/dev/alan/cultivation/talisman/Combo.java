package dev.alan.cultivation.talisman;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/** Two kinds of talismans that become something new when they are stuck on the same enemy or on the same side of a block. */
public enum Combo implements StringRepresentable {
    IMPLOSION("implosion", Talisman.FLAME, Talisman.BINDING, Place.BOTH),
    ICE_TOMB("ice_tomb", Talisman.FROST, Talisman.BINDING, Place.BOTH),
    HEART_SEED("heart_seed", Talisman.VINE, Talisman.CHARM, Place.BOTH),
    SOUL_CHASE("soul_chase", Talisman.BLADES, Talisman.SWIFT, Place.BOTH),
    FLYING_STONE("flying_stone", Talisman.MOUNTAIN, Talisman.SWIFT, Place.BOTH),
    THRALL_KING("thrall_king", Talisman.GIANT, Talisman.CHARM, Place.ENEMY),
    STRAW_MAN("straw_man", Talisman.STEALTH, Talisman.CHARM, Place.ENEMY),
    INTO_THE_JAR("into_the_jar", Talisman.PASSAGE, Talisman.BINDING, Place.BLOCK);

    public enum Place { ENEMY, BLOCK, BOTH }

    public static final Codec<Combo> CODEC = StringRepresentable.fromEnum(Combo::values);

    public final String key;
    /** The first is the one that stands on blocks by itself, if any does. */
    public final Talisman first, second;
    public final Place place;

    Combo(String key, Talisman first, Talisman second, Place place) {
        this.key = key;
        this.first = first;
        this.second = second;
        this.place = place;
    }

    @Override public String getSerializedName() { return key; }
    public String translationKey() { return "cultivation.combo." + key; }

    public boolean uses(Talisman talisman) { return talisman == first || talisman == second; }
    public boolean on(boolean block) { return place == Place.BOTH || (place == Place.BLOCK) == block; }
    /** Whether it can do anything at all to bosses: some only charm or carry off. */
    public boolean harms() { return this != HEART_SEED && this != INTO_THE_JAR; }

    /** What these two become, whichever came first, or null. */
    public static @Nullable Combo of(Talisman one, Talisman other, boolean block) {
        for (Combo combo : values()) if (one != other && combo.uses(one) && combo.uses(other) && combo.on(block)) return combo;
        return null;
    }

    /** What a new one becomes together with the latest of those already there that fits. @param there from the oldest to the latest */
    public static @Nullable Combo find(List<Talisman> there, Talisman added, boolean block) {
        for (int i = there.size() - 1; i >= 0; i--) {
            Combo combo = of(there.get(i), added, block);
            if (combo != null) return combo;
        }
        return null;
    }
}
