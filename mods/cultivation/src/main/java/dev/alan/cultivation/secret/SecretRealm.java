package dev.alan.cultivation.secret;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.grotto.Plot;
import dev.alan.cultivation.spell.Element;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;

/**
 * One secret realm as it is saved. Immutable.
 * @param index    which plot of the dimension it lies on; also its number
 * @param age      counts up whenever the gate is opened anew: whoever remembers a lower number remembers a place that is gone
 * @param built    whether every block is there; false while it is being built, and after the game was closed in the middle of that
 * @param kingDead whether its king has been defeated
 * @param passed   whether its trial has been passed
 * @param gate     where its gate stands, or last stood
 * @param standing whether the gate is still there
 */
public record SecretRealm(int index, int age, long seed, Element element, int grade, Trial trial, boolean built, boolean kingDead, boolean passed, Optional<Gate> gate, boolean standing) {
    /** The lowest block in the middle of the doorway, and the way someone looks who walks in. */
    public record Gate(GlobalPos pos, Direction facing) {
        static final Codec<Gate> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.fieldOf("pos").forGetter(Gate::pos),
            Direction.CODEC.fieldOf("facing").forGetter(Gate::facing)).apply(i, Gate::new));
    }

    static final Codec<SecretRealm> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.fieldOf("index").forGetter(SecretRealm::index), Codec.INT.fieldOf("age").forGetter(SecretRealm::age), Codec.LONG.fieldOf("seed").forGetter(SecretRealm::seed),
        Element.CODEC.fieldOf("element").forGetter(SecretRealm::element), Codec.intRange(1, 5).fieldOf("grade").forGetter(SecretRealm::grade), Trial.CODEC.fieldOf("trial").forGetter(SecretRealm::trial),
        Codec.BOOL.fieldOf("built").forGetter(SecretRealm::built), Codec.BOOL.fieldOf("king_dead").forGetter(SecretRealm::kingDead), Codec.BOOL.fieldOf("passed").forGetter(SecretRealm::passed),
        Gate.CODEC.optionalFieldOf("gate").forGetter(SecretRealm::gate), Codec.BOOL.fieldOf("standing").forGetter(SecretRealm::standing)).apply(i, SecretRealm::new));

    public Plot plot() { return new Plot(index, RealmLayout.HALF); }

    public RealmLayout layout() { return RealmLayout.of(seed, trial); }
    public RealmTerrain terrain() { return RealmTerrain.of(layout(), element, seed); }

    /** From the numbers of the pure terrain to those of the world. */
    public BlockPos world(BlockPos local) { return local.offset(plot().x(), 0, plot().z()); }

    /** The same gate, another realm behind it. */
    SecretRealm anew(long seed, Element element, int grade, Trial trial) { return new SecretRealm(index, age + 1, seed, element, grade, trial, false, false, false, gate, standing); }
    SecretRealm finished() { return new SecretRealm(index, age, seed, element, grade, trial, true, kingDead, passed, gate, standing); }
    SecretRealm withKingDead() { return new SecretRealm(index, age, seed, element, grade, trial, built, true, passed, gate, standing); }
    SecretRealm withPassed() { return new SecretRealm(index, age, seed, element, grade, trial, built, kingDead, true, gate, standing); }
    SecretRealm withGate(Gate at) { return new SecretRealm(index, age, seed, element, grade, trial, built, kingDead, passed, Optional.of(at), true); }
    SecretRealm withoutGate() { return new SecretRealm(index, age, seed, element, grade, trial, built, kingDead, passed, gate, false); }
}
