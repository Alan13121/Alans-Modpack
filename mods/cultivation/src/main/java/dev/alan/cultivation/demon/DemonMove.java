package dev.alan.cultivation.demon;

import com.mojang.serialization.Codec;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.sword.SwordIntent;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/** What a demonic cultivator has picked up from the other paths. The wheel chooses one, the cast key does it. */
public enum DemonMove implements StringRepresentable {
    GOLDEN_NEEDLES(Spell.GOLDEN_NEEDLES), VINES(Spell.VINES), TIDE(Spell.TIDE), FIREBALL(Spell.FIREBALL), STONE_WALL(Spell.STONE_WALL),
    SWORD_FLIGHT(SwordIntent.SWORD_FLIGHT, 0xD6E4F0), MYRIAD_SWORDS(SwordIntent.MYRIAD_SWORDS, 0xD6E4F0),
    FUSE("cultivation.art.fuse", 1, 0xE8C04A), WAVE("cultivation.art.wave", 1, 0x7FE8F0),
    BURST("cultivation.art.burst", 0, 0xE09A5A), CHARGE("cultivation.art.iron_charge", BodyArts.CHARGE_REALM, 0xE09A5A);

    public static final Codec<DemonMove> CODEC = StringRepresentable.fromEnum(DemonMove::values);

    public final @Nullable Spell spell;
    public final @Nullable SwordIntent layer;
    /** Realm index it takes; sword moves ask for sword intent instead. */
    public final int realm;
    public final int color;
    private final String key;

    DemonMove(Spell spell) { this(spell, null, spell.translationKey(), Spell.SPELL_REALM, spell.first.color); }
    DemonMove(SwordIntent layer, int color) { this(null, layer, layer.translationKey(), 0, color); }
    DemonMove(String key, int realm, int color) { this(null, null, key, realm, color); }
    DemonMove(@Nullable Spell spell, @Nullable SwordIntent layer, String key, int realm, int color) {
        this.spell = spell;
        this.layer = layer;
        this.key = key;
        this.realm = realm;
        this.color = color;
    }

    public boolean learned(PathProgress progress) { return progress.realm() >= realm && (layer == null || layer.learned(progress.mastery())); }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return key; }
    public String descriptionKey() { return "cultivation.demon_move." + getSerializedName() + ".desc"; }
}
