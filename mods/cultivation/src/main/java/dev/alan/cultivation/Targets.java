package dev.alan.cultivation;

import dev.alan.cultivation.soul.SoulEntity;
import dev.alan.cultivation.spell.TreeSpirit;
import dev.alan.cultivation.talisman.Charms;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;

/** Who arts may touch. Shared by every path. */
public final class Targets {
    /** Mobs that arts attacking on their own leave alone unless they attack first (city residents, for instance). */
    private static final TagKey<EntityType<?>> SPARED = TagKey.create(Registries.ENTITY_TYPE, CultivationMod.id("spared"));
    private Targets() {}

    /** What an aimed move may hit: anything living but the player, their pets and summons, and lifeless figures. */
    public static boolean canHit(ServerPlayer player, Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && living != player && !(living instanceof ArmorStand) && !(living instanceof Mannequin)
            && !living.isSpectator() && !isOwn(player, living);
    }

    /** Whom healing reaches: every player, and what serves this one. */
    public static boolean isFriend(ServerPlayer player, LivingEntity living) { return living instanceof net.minecraft.world.entity.player.Player && !living.isSpectator() || isOwn(player, living); }

    private static boolean isOwn(ServerPlayer player, LivingEntity living) {
        return living instanceof OwnableEntity pet && pet.getOwner() == player
            || living instanceof TreeSpirit spirit && spirit.servesPlayer(player)
            || living instanceof SoulEntity soul && soul.servesPlayer(player);
    }

    /** The player behind a hit: whoever struck, or the master of what did. Null for falls, fire and the like. */
    public static @Nullable ServerPlayer behind(DamageSource source) {
        return switch (source.getEntity()) {
            case ServerPlayer player -> player;
            case OwnableEntity pet when pet.getOwner() instanceof ServerPlayer player -> player;
            case Mob mob when Charms.master(mob) != null -> Charms.master(mob);
            case TreeSpirit spirit -> spirit.master();
            case SoulEntity soul -> soul.master();
            case null, default -> null;
        };
    }

    /** Residents of cities and the like. */
    public static boolean isSpared(Entity entity) { return entity.is(SPARED); }

    /** What moves attack on their own: monsters, and whatever is fighting the player. */
    public static boolean isEnemy(ServerPlayer player, Entity entity) {
        if (!canHit(player, entity)) return false;
        if (entity instanceof Mob mob && mob.getTarget() == player) return true;
        return isMonster(entity);
    }

    private static boolean isMonster(Entity entity) { return entity instanceof Enemy && !entity.is(SPARED) && !(entity instanceof NeutralMob) && !Charms.charmed(entity); }

    /** The same for things that serve everyone, like arrays: monsters, and whatever is after a player. */
    public static boolean isHostile(Mob mob) { return isMonster(mob) || !Charms.charmed(mob) && mob.getTargetUnchecked() instanceof net.minecraft.world.entity.player.Player; }
}
