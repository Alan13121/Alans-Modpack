package dev.alan.cultivation.talisman;

import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.spell.SoulWalk;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Paper likenesses that monsters take for the player, until they burst. Never saved. */
public final class StrawMen {
    public static final int TICKS = 200;
    private static final double LURE = 16;
    private static final int LOOK = 5;
    public static final String TAG = "cultivation_straw_man";

    private record Figure(Mannequin body, UUID owner, int quality, float attack, long until) {}
    private static final List<Figure> STANDING = new ArrayList<>();
    /** Whom each fooled monster is after. */
    private static final Map<Entity, Mannequin> LURED = new HashMap<>();
    private StrawMen() {}

    static void register() { ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof Mannequin) || !entity.entityTags().contains(TAG)); }

    static void clear() {
        STANDING.clear();
        LURED.clear();
    }

    /** On the ground in front of whoever wore the two talismans, on the side of the player. */
    static void stand(ServerPlayer player, Blasts.Blast blast, LivingEntity before) {
        var level = blast.level();
        Vec3 to = player.position().subtract(before.position()).multiply(1, 0, 1);
        Vec3 beside = to.lengthSqr() < 1.0e-4 ? before.position() : before.position().add(to.normalize().scale(Math.min(to.length() / 2, before.getBbWidth() / 2 + 1)));
        var size = player.getDimensions(net.minecraft.world.entity.Pose.STANDING);
        Vec3 at = level.noCollision(size.makeBoundingBox(beside.add(0, 0.01, 0)).deflate(1.0e-3)) ? beside : before.position();
        at = level.clip(new ClipContext(at.add(0, 0.5, 0), at.subtract(0, 16, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, before)).getLocation();
        Mannequin body = SoulWalk.likeness(player, level, at, player.getYRot());
        for (EquipmentSlot slot : EquipmentSlot.VALUES) body.setItemSlot(slot, player.getItemBySlot(slot).copy());
        body.addTag(TAG);
        level.addFreshEntity(body);
        STANDING.add(new Figure(body, player.getUUID(), blast.quality(), blast.attack(), level.getGameTime() + TICKS));
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 30, 0.3, 0.6, 0.3, 0.03);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1, 1.4f);
        look();
    }

    /** Whoever is fooled sees nobody else. */
    public static boolean mayAttack(Mob mob, LivingEntity target) {
        if (LURED.isEmpty() || mob.level().isClientSide()) return true;
        var figure = LURED.get(mob);
        return figure == null || figure == target;
    }

    public static boolean fooled(@Nullable Entity entity) { return entity != null && !LURED.isEmpty() && !entity.level().isClientSide() && LURED.containsKey(entity); }

    /** Without an explosion: their owner is gone. */
    static void leave(ServerPlayer player) {
        for (Figure figure : STANDING) if (figure.owner.equals(player.getUUID())) figure.body.discard();
        STANDING.removeIf(f -> f.owner.equals(player.getUUID()));
        look();
    }

    static void tick() {
        if (STANDING.isEmpty() && LURED.isEmpty()) return;
        for (Figure figure : List.copyOf(STANDING)) {
            var level = (ServerLevel) figure.body.level();
            if (figure.body.isRemoved() || Blasts.player(level, figure.owner) == null) {
                figure.body.discard();
                STANDING.remove(figure);
            } else if (level.getGameTime() >= figure.until) {
                STANDING.remove(figure);
                Vec3 at = figure.body.getBoundingBox().getCenter();
                figure.body.discard();
                look();
                level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 20, 0.3, 0.6, 0.3, 0.05);
                // Nobody can tell from it where the player is.
                Blasts.quietly(() -> Blasts.set(new Blasts.Blast(level, figure.owner, at, null, Talisman.FLAME, figure.quality, figure.attack, 1, false)));
            } else if (figure.body.tickCount % 10 == 0) {
                level.sendParticles(new DustParticleOptions(Talisman.STEALTH.color, 1), figure.body.getX(), figure.body.getY(0.5), figure.body.getZ(), 3, 0.3, 0.5, 0.3, 0);
            }
        }
        var any = STANDING.isEmpty() ? null : STANDING.getFirst();
        if (any == null || any.body.level().getGameTime() % LOOK == 0) look();
    }

    /** Who sees one now, and who no longer does. */
    private static void look() {
        var before = Map.copyOf(LURED);
        LURED.clear();
        for (Figure figure : STANDING) {
            var level = (ServerLevel) figure.body.level();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(figure.body.position(), figure.body.position()).inflate(LURE), m -> m.isAlive() && m.distanceToSqr(figure.body) <= LURE * LURE
                && !Arrays.boss(m) && !Charms.charmed(m) && (before.containsKey(m) || Blasts.enemy(level, figure.owner, m)))) {
                var other = LURED.get(mob);
                if (other == null || mob.distanceToSqr(figure.body) < mob.distanceToSqr(other)) LURED.put(mob, figure.body);
            }
        }
        LURED.forEach((mob, body) -> Charms.aim((Mob) mob, body));
        for (Entity mob : before.keySet()) if (!LURED.containsKey(mob) && !Charms.charmed(mob)) Charms.aim((Mob) mob, null);
    }
}
