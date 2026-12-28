package dev.alan.cultivation.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;

/**
 * One spirit pet as its owner keeps it. What walks around in the world ({@link SpiritPet}) only shows it.
 * @param eager   whether it looks for enemies by itself instead of only helping
 * @param compact whether it keeps the size of the first grade while nobody rides it
 * @param recover seconds until it is back on its feet after it fell, or 0
 * @param borrowed whose move it uses in turns with its own once it is a king; the next one in the order of the kinds unless its owner chose another
 */
public record Pet(UUID id, BeastKind kind, Optional<String> name, int level, int experience, float health, boolean eager, boolean compact, int recover, Optional<BeastKind> borrowed) {
    public static final int RECOVERY = 10, NAME_LENGTH = 24;
    /** Healed each second, as shares of the full health. */
    public static final float RESTING = 0.05f, OUTSIDE = 0.02f;

    public static final Codec<Pet> CODEC = RecordCodecBuilder.create(i -> i.group(
        UUIDUtil.CODEC.fieldOf("id").forGetter(Pet::id),
        BeastKind.CODEC.fieldOf("kind").forGetter(Pet::kind),
        Codec.STRING.optionalFieldOf("name").forGetter(Pet::name),
        Codec.INT.fieldOf("level").forGetter(Pet::level),
        Codec.INT.optionalFieldOf("experience", 0).forGetter(Pet::experience),
        Codec.FLOAT.fieldOf("health").forGetter(Pet::health),
        Codec.BOOL.optionalFieldOf("eager", false).forGetter(Pet::eager),
        Codec.BOOL.optionalFieldOf("compact", false).forGetter(Pet::compact),
        Codec.INT.optionalFieldOf("recover", 0).forGetter(Pet::recover),
        BeastKind.CODEC.optionalFieldOf("borrowed").forGetter(Pet::borrowed)).apply(i, Pet::new));

    /** Whatever a save says, the numbers stay within their limits. */
    public Pet {
        level = PetLevel.clamp(level);
        experience = Math.clamp(experience, 0, Math.max(0, PetLevel.need(level) - 1));
        recover = Math.clamp(recover, 0, RECOVERY);
        health = Float.isNaN(health) ? 1 : Math.clamp(health, recover > 0 ? 0 : 1, PetLevel.health(level));
        BeastKind own = kind;
        borrowed = borrowed.filter(b -> b != own);
    }

    /** As it is when it has just been tamed. */
    public static Pet tamed(UUID id, BeastKind kind, int grade, float health) { return of(id, kind, PetLevel.first(grade), health); }
    static Pet of(UUID id, BeastKind kind, int level, float health) { return new Pet(id, kind, Optional.empty(), level, 0, health, false, false, 0, Optional.empty()); }

    public int grade() { return PetLevel.grade(level); }
    public int maxHealth() { return PetLevel.health(level); }
    public double attack() { return PetLevel.attack(level); }
    public double size(boolean ridden) { return compact && !ridden ? PetLevel.scale(1) : PetLevel.scale(level); }
    public boolean king() { return PetLevel.king(level); }
    public boolean fallen() { return recover > 0; }

    public Pet withHealth(float value) { return new Pet(id, kind, name, level, experience, value, eager, compact, recover, borrowed); }
    public Pet withEager(boolean value) { return new Pet(id, kind, name, level, experience, health, value, compact, recover, borrowed); }
    public Pet withCompact(boolean value) { return new Pet(id, kind, name, level, experience, health, eager, value, recover, borrowed); }
    public Pet fall() { return new Pet(id, kind, name, level, experience, 0, eager, compact, RECOVERY, borrowed); }

    /** An empty name gives it back the name of its kind. */
    public Pet rename(String wanted) {
        String clean = StringUtil.filterText(wanted).strip();
        if (clean.length() > NAME_LENGTH) clean = clean.substring(0, clean.offsetByCodePoints(0, clean.codePointCount(0, NAME_LENGTH))).strip();
        return new Pet(id, kind, clean.isEmpty() ? Optional.empty() : Optional.of(clean), level, experience, health, eager, compact, recover, borrowed);
    }

    /** A second of rest while it is not out. */
    public Pet rest() { return rest(1); }

    /** Back on its feet at once, as good as new. */
    public Pet risen() { return new Pet(id, kind, name, level, experience, maxHealth(), eager, compact, 0, borrowed); }

    /** @param speed how many times as fast it recovers */
    public Pet rest(double speed) {
        if (recover > 1) return new Pet(id, kind, name, level, experience, 0, eager, compact, recover - 1, borrowed);
        if (recover == 1) return new Pet(id, kind, name, level, experience, maxHealth(), eager, compact, 0, borrowed);
        return health >= maxHealth() ? this : withHealth(health + (float) (maxHealth() * RESTING * speed));
    }

    public BeastKind borrowing() { return borrowed.orElse(next(kind)); }
    /** The next kind to borrow from, round and round. */
    public Pet borrowNext() {
        BeastKind wanted = next(borrowing());
        return new Pet(id, kind, name, level, experience, health, eager, compact, recover, Optional.of(wanted == kind ? next(wanted) : wanted));
    }
    private static BeastKind next(BeastKind kind) { return BeastKind.values()[(kind.ordinal() + 1) % BeastKind.values().length]; }

    /** With this much more experience. A new level adds the health it brings, a new grade heals completely. What is too much at the last level is lost. */
    public Pet gain(int amount) {
        if (fallen() || amount <= 0 || level >= PetLevel.MAX) return this;
        int reached = level;
        long have = (long) experience + amount;
        while (reached < PetLevel.MAX && have >= PetLevel.need(reached)) have -= PetLevel.need(reached++);
        boolean evolved = evolves(level, reached);
        float now = evolved ? PetLevel.health(reached) : health + PetLevel.health(reached) - maxHealth();
        return new Pet(id, kind, name, reached, reached == PetLevel.MAX ? 0 : (int) have, now, eager, compact, recover, borrowed);
    }

    /** Whether a new grade, or becoming a king, lies between two levels. */
    static boolean evolves(int from, int to) { return PetLevel.grade(from) != PetLevel.grade(to) || PetLevel.king(from) != PetLevel.king(to); }

    /** What it is: a grade and a kind, or a king of its kind. */
    public Component rank() {
        var kindName = Component.translatable("entity.cultivation." + kind.key());
        return king() ? Component.translatable("cultivation.pet.king_name", kindName) : Component.translatable("cultivation.beast.name", BeastGrade.name(grade()), kindName);
    }

    /** Its own name, or that of its kind. */
    public Component title() { return name.<Component>map(Component::literal).orElseGet(() -> Component.translatable("entity.cultivation." + kind.key())); }
}
