package dev.alan.cultivation.soul;

import dev.alan.cultivation.alchemy.CauldronSkills;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.Spells;
import dev.alan.cultivation.spell.Spells.Cast;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** What a soul lets its host do. The tag {@code cultivation:soul_skill/<name>} decides who has which; everyone else pounces. */
public enum SoulSkill {
    BLINK, SONIC, METEOR, FIREBALL, BURST, VOLLEY, FROST, SPIKES, WEB, MIRE, WAVE, BLESSING, POUNCE;

    private final TagKey<EntityType<?>> tag = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("cultivation", "soul_skill/" + name().toLowerCase(Locale.ROOT)));

    public static SoulSkill of(EntityType<?> type) {
        for (SoulSkill skill : values()) if (SoulKind.is(type, skill.tag)) return skill;
        return POUNCE;
    }

    public String translationKey() { return "cultivation.soul_skill." + name().toLowerCase(Locale.ROOT); }

    void use(Cast cast) {
        switch (this) {
            case BLINK -> CauldronSkills.blink(cast);
            case SONIC -> CauldronSkills.sonic(cast);
            case METEOR -> Spells.cast(cast, Spell.METEOR);
            case FIREBALL -> Spells.cast(cast, Spell.FIREBALL);
            case BURST -> burst(cast);
            case VOLLEY -> Spells.cast(cast, Spell.GOLDEN_NEEDLES);
            case FROST -> Spells.cast(cast, Spell.ICE_LANCE);
            case SPIKES -> Spells.cast(cast, Spell.EARTH_SPIKES);
            case WEB -> Spells.cast(cast, Spell.VINES);
            case MIRE -> Spells.cast(cast, Spell.SWAMP);
            case WAVE -> Spells.cast(cast, Spell.TIDE);
            case BLESSING -> Spells.cast(cast, Spell.HEALING_RAIN);
            case POUNCE -> pounce(cast);
        }
    }

    /** The creeper's trick, without losing the creeper. Leaves blocks alone. */
    private static void burst(Cast cast) {
        var at = cast.player().position().add(0, 0.5, 0);
        cast.blast(at, 5, 2, 0, Set.of());
        cast.particles(ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0, 0);
        cast.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 1f);
    }

    /** A leap that hits everyone on the way once. */
    private static void pounce(Cast cast) {
        var player = cast.player();
        var way = cast.look().scale(1.7);
        player.setDeltaMovement(way.x, Math.max(0.35, way.y), way.z);
        player.syncVelocity = true;
        dev.alan.cultivation.SafeFall.grant(player);
        cast.sound(SoundEvents.RAVAGER_ATTACK, 1f, 1.2f);
        var hit = new java.util.HashSet<Integer>();
        Spells.run(cast, null, age -> {
            for (LivingEntity victim : cast.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(1.2), cast::harms)) {
                if (!hit.add(victim.getId())) continue;
                cast.hurt(victim, 1.5f);
                victim.push(cast.look().x, 0.35, cast.look().z);
                victim.syncVelocity = true;
            }
            cast.particles(ParticleTypes.SOUL, player.position().add(0, 0.8, 0), 3, 0.3, 0.4, 0.01);
            return age < 12 && player.isAlive();
        });
    }
}
