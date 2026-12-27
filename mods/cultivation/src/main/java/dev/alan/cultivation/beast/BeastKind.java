package dev.alan.cultivation.beast;

import com.mojang.serialization.Codec;
import dev.alan.cultivation.spell.Element;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** The five spirit beasts, one per element. Sizes are those of the vanilla mob each is drawn as, times {@link #build}. */
public enum BeastKind implements StringRepresentable {
    GOLDREND_WOLF(Element.METAL, 1.4f, 0.6f, 0.85f, 0.33, 10),
    VINE_SPIDER(Element.WOOD, 1, 1.4f, 0.9f, 0.3, 12),
    DARKWATER_TURTLE(Element.WATER, 1.3f, 1.2f, 0.4f, 0.22, 8),
    FLAME_FOX(Element.FIRE, 1.4f, 0.6f, 0.7f, 0.33, 14),
    MOUNTAIN_BEAR(Element.EARTH, 1, 1.4f, 1.4f, 0.27, 9);

    public static final Codec<BeastKind> CODEC = StringRepresentable.fromEnum(BeastKind::values);
    public final Element element;
    /** How much larger than the vanilla mob it is drawn, before its grade. */
    public final float build;
    public final float width, height;
    public final double speed;
    /** Distance from which it uses its move. */
    final double reach;

    BeastKind(Element element, float build, float width, float height, double speed, double reach) {
        this.element = element;
        this.build = build;
        this.width = width * build;
        this.height = height * build;
        this.speed = speed;
        this.reach = reach;
    }

    @Override public String getSerializedName() { return key(); }
    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static BeastKind of(Element element) {
        for (BeastKind kind : values()) if (kind.element == element) return kind;
        throw new IllegalArgumentException(element.toString());
    }
}
