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
 */
public record Pet(UUID id, BeastKind kind, Optional<String> name, int level, int experience, float health, boolean eager, boolean compact, int recover) {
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
        Codec.INT.optionalFieldOf("recover", 0).forGetter(Pet::recover)).apply(i, Pet::new));

    /** Whatever a save says, the numbers stay within their limits. */
    public Pet {
        level = PetLevel.clamp(level);
        experience = Math.max(0, experience);
        recover = Math.clamp(recover, 0, RECOVERY);
        health = Float.isNaN(health) ? 1 : Math.clamp(health, recover > 0 ? 0 : 1, BeastGrade.health(PetLevel.grade(level)));
    }

    /** As it is when it has just been tamed. */
    public static Pet tamed(UUID id, BeastKind kind, int grade, float health) { return new Pet(id, kind, Optional.empty(), PetLevel.first(grade), 0, health, false, false, 0); }

    public int grade() { return PetLevel.grade(level); }
    public int maxHealth() { return BeastGrade.health(grade()); }
    public int attack() { return BeastGrade.attack(grade()); }
    public double size(boolean ridden) { return compact && !ridden ? BeastGrade.scale(1) : BeastGrade.scale(grade()); }
    public boolean fallen() { return recover > 0; }

    public Pet withHealth(float value) { return new Pet(id, kind, name, level, experience, value, eager, compact, recover); }
    public Pet withEager(boolean value) { return new Pet(id, kind, name, level, experience, health, value, compact, recover); }
    public Pet withCompact(boolean value) { return new Pet(id, kind, name, level, experience, health, eager, value, recover); }
    public Pet fall() { return new Pet(id, kind, name, level, experience, 0, eager, compact, RECOVERY); }

    /** An empty name gives it back the name of its kind. */
    public Pet rename(String wanted) {
        String clean = StringUtil.filterText(wanted).strip();
        if (clean.length() > NAME_LENGTH) clean = clean.substring(0, clean.offsetByCodePoints(0, clean.codePointCount(0, NAME_LENGTH))).strip();
        return new Pet(id, kind, clean.isEmpty() ? Optional.empty() : Optional.of(clean), level, experience, health, eager, compact, recover);
    }

    /** A second of rest while it is not out. */
    public Pet rest() {
        if (recover > 1) return new Pet(id, kind, name, level, experience, 0, eager, compact, recover - 1);
        if (recover == 1) return new Pet(id, kind, name, level, experience, maxHealth(), eager, compact, 0);
        return health >= maxHealth() ? this : withHealth(health + maxHealth() * RESTING);
    }

    /** Its own name, or that of its kind. */
    public Component title() { return name.<Component>map(Component::literal).orElseGet(() -> Component.translatable("entity.cultivation." + kind.key())); }
}
