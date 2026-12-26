package dev.alan.cultivation.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.spell.Element;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a body has been hardened against, and how its fists are held. Immutable.
 * @param points     0 to {@link #FULL} per element
 * @param thunder    strikes of lightning taken head on, up to {@link #MAX_THUNDER}
 * @param restrained whether plain punches hold back
 */
public record Tempering(Map<Element, Integer> points, int thunder, boolean restrained) {
    /** Points at which an element is mastered. */
    public static final int FULL = 1000;
    /** As many as there are strikes on the way to the last realm (3 + 6 + 9 + 18). */
    public static final int MAX_THUNDER = 36;
    public static final Tempering NONE = new Tempering(Map.of(), 0, false);
    public static final Codec<Tempering> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.unboundedMap(Element.CODEC, Codec.INT).optionalFieldOf("points", Map.of()).forGetter(Tempering::points),
        Codec.INT.optionalFieldOf("thunder", 0).forGetter(Tempering::thunder),
        Codec.BOOL.optionalFieldOf("restrained", false).forGetter(Tempering::restrained)).apply(i, Tempering::new));
    public static final StreamCodec<ByteBuf, Tempering> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** Cultivation per point of damage taken, by realm. */
    private static final float[] LESSON = {1, 1.5f, 2, 3, 5};
    /** Most of what metal takes off, and most of what is taken off magic and blasts. */
    private static final float METAL = 0.3f, HALF = 0.5f;

    public Tempering {
        points = Map.copyOf(points);
        thunder = Math.clamp(thunder, 0, MAX_THUNDER);
    }

    public int points(Element element) { return Math.clamp(points.getOrDefault(element, 0), 0, FULL); }
    public boolean full(Element element) { return points(element) >= FULL; }

    public Tempering temper(Element element, int amount) { return set(element, (int) Math.min(FULL, (long) points(element) + amount)); }

    public Tempering set(Element element, int value) {
        var next = new HashMap<>(points);
        next.put(element, Math.clamp(value, 0, FULL));
        return new Tempering(next, thunder, restrained);
    }

    public Tempering withThunder(int layers) { return new Tempering(points, layers, restrained); }
    public Tempering restrain(boolean on) { return new Tempering(points, thunder, on); }

    /** Share of a hit that glances off. {@code stubborn} harm (magic for wood, blasts for earth) is never taken off by more than half. */
    public float resistance(Element element, boolean stubborn) { return points(element) / (float) FULL * (element == Element.METAL ? METAL : stubborn ? HALF : 1); }

    /** Points for damage taken. Wood and water harm comes in small doses, so it counts four times. */
    public static int lesson(Element element, float damage) {
        return damage <= 0 ? 0 : Math.max(1, Math.round(damage * (element == Element.WOOD || element == Element.WATER ? 4 : 1)));
    }

    /** Cultivation for damage taken. */
    public static int cultivation(int realm, float damage) { return damage <= 0 ? 0 : Math.max(1, Math.round(damage * LESSON[Math.clamp(realm, 0, LESSON.length - 1)])); }

    /**
     * How much of a hit counts while the last one still protects: only what it is stronger by.
     * @param passed what the hit does after everything that weakened it
     * @param last   the same of the hit before; 0 when it protects no longer
     */
    public static float counted(float raw, float passed, float last) { return passed <= 0 || passed <= last ? 0 : raw * (passed - last) / passed; }
}
