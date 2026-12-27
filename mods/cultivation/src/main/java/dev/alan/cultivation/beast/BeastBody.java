package dev.alan.cultivation.beast;

import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.spell.Element;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What wild beasts and spirit pets have in common: a kind, a grade, the look of both and the special move ({@link BeastMove}). Only mobs implement it. */
public interface BeastBody {
    default Mob self() { return (Mob) this; }

    BeastKind kind();
    int grade();

    /** Whether it gets ready for its move: the wolf crouches, the bear stands up, the turtle is in its shell. */
    boolean readying();
    void ready(boolean on);
    /** 0 to 1: how far it is into the pose of its move. Client only. */
    float pose(float partial);

    /** Whose move it is making: its own kind, or the one it borrowed from. */
    BeastKind casting();
    void cast(BeastKind kind);
    /** The kind whose move takes turns with its own, or null. */
    default @Nullable BeastKind borrowed() { return null; }
    /** Ticks until the next move. */
    int rest();
    /** How much further than usual its moves reach. */
    default double farther() { return 0; }
    /** Whether it has to stay where it is, because someone else decides where it goes. Moves that would carry it away are made on the spot. */
    default boolean planted() { return false; }

    /** Whether its move has become stronger with age. Only pets do that. */
    default boolean honed() { return false; }
    /** Whether it treads on air, with the ground somewhere below. */
    default boolean aloft() { return false; }
    /** Whether it looks like a king: with golden lines. */
    default boolean regal() { return false; }

    /** Whom the move may hurt. */
    boolean mayHit(Entity entity);
    /** Does the damage of a move. */
    default boolean harm(ServerLevel level, LivingEntity target, DamageSource source, float amount) { return target.hurtServer(level, source, amount); }
    /** Ties someone down. */
    void bind(LivingEntity target, int ticks);

    FoxFire flames();

    default List<LivingEntity> victims(AABB box) { return self().level().getEntitiesOfClass(LivingEntity.class, box, this::mayHit); }

    /** Hurts someone for a share of its attack. */
    default boolean strike(ServerLevel level, LivingEntity target, float share) { return strike(level, target, share, casting().element == Element.FIRE); }

    default boolean strike(ServerLevel level, LivingEntity target, float share, boolean fire) {
        var types = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        var source = fire ? new DamageSource(types.getOrThrow(DamageTypes.FIREBALL), self(), self()) : self().damageSources().mobAttack(self());
        return harm(level, target, source, (float) self().getAttributeValue(Attributes.ATTACK_DAMAGE) * share);
    }

    static void push(LivingEntity target, Vec3 motion) {
        if (target instanceof ServerPlayer player && Pets.guards(player, BeastKind.MOUNTAIN_BEAR)) return;
        target.setDeltaMovement(target.getDeltaMovement().add(motion));
        target.syncVelocity = true;
    }

    default DustParticleOptions dust(float size) { return new DustParticleOptions(casting().element.color, size); }

    default void warn() { self().playSound(BeastVoice.warning(kind()), 1.5f, self().getVoicePitch()); }
}
