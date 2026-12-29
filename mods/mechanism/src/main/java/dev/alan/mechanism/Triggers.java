package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;

/**
 * What sets a mechanism going besides switches.
 * @param near how close somebody has to come, or 0
 * @param knock how many knocks it takes, or 0
 * @param knockAt the block to knock on; without it, any block of the mechanism
 * @param signals where it gives a signal
 */
public record Triggers(int near, Who who, int knock, Optional<BlockPos> knockAt, boolean redstone, Clock clock, List<Signal> signals) {
    public static final int MOST_NEAR = 8, MOST_SIGNALS = 8;
    public static final Triggers PLAIN = new Triggers(0, Who.PLAYERS, 0, Optional.empty(), true, Clock.NONE, List.of());

    /** What a new mechanism starts with: doors open for whoever comes, a secret one when it is knocked on. */
    public static Triggers usual(Kind kind) {
        return switch (kind) {
            case SLIDE, SPLIT, SINK -> PLAIN.withNear(3);
            case SECRET -> PLAIN.withKnock(1);
            case LIFT, BRIDGE, STAIRS -> PLAIN;
        };
    }

    public enum Who implements StringRepresentable {
        PLAYERS, OWNER, ALL;
        static final Codec<Who> CODEC = StringRepresentable.fromEnum(Who::values);
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        public String key() { return "mechanism.who." + getSerializedName(); }
    }

    public enum Clock implements StringRepresentable {
        NONE, DAY, NIGHT;
        static final Codec<Clock> CODEC = StringRepresentable.fromEnum(Clock::values);
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        public String key() { return "mechanism.clock." + getSerializedName(); }
    }

    /** @param open whether the block gives a signal while the mechanism is open; otherwise while it moves */
    public record Signal(BlockPos pos, boolean open) {
        static final Codec<Signal> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Signal::pos), Codec.BOOL.fieldOf("open").forGetter(Signal::open)).apply(i, Signal::new));
    }

    public static final Codec<Triggers> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.intRange(0, MOST_NEAR).optionalFieldOf("near", 0).forGetter(Triggers::near),
        Who.CODEC.optionalFieldOf("who", Who.PLAYERS).forGetter(Triggers::who),
        Codec.intRange(0, 3).optionalFieldOf("knock", 0).forGetter(Triggers::knock),
        BlockPos.CODEC.optionalFieldOf("knock_at").forGetter(Triggers::knockAt),
        Codec.BOOL.optionalFieldOf("redstone", true).forGetter(Triggers::redstone),
        Clock.CODEC.optionalFieldOf("clock", Clock.NONE).forGetter(Triggers::clock),
        Signal.CODEC.listOf(0, MOST_SIGNALS).optionalFieldOf("signals", List.of()).forGetter(Triggers::signals)
    ).apply(i, Triggers::new));

    public Triggers withNear(int near) { return new Triggers(near, who, knock, knockAt, redstone, clock, signals); }
    public Triggers withWho(Who who) { return new Triggers(near, who, knock, knockAt, redstone, clock, signals); }
    public Triggers withKnock(int knock) { return new Triggers(near, who, knock, knockAt, redstone, clock, signals); }
    public Triggers withKnockAt(Optional<BlockPos> knockAt) { return new Triggers(near, who, knock, knockAt, redstone, clock, signals); }
    public Triggers withRedstone(boolean redstone) { return new Triggers(near, who, knock, knockAt, redstone, clock, signals); }
    public Triggers withClock(Clock clock) { return new Triggers(near, who, knock, knockAt, redstone, clock, signals); }
    public Triggers withSignals(List<Signal> signals) { return new Triggers(near, who, knock, knockAt, redstone, clock, List.copyOf(signals)); }
}
