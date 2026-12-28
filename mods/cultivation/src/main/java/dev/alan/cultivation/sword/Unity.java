package dev.alan.cultivation.sword;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One with the sword: a streak of light to where the native sword is, or ahead when it is at one's side. Enemies on the way are cut. */
final class Unity {
    static final double DAMAGE = 1.5, DASH = 24;
    /** Closer than this the sword counts as being at one's side. */
    private static final double BESIDE = 3;
    /** Ticks from the start on in which nothing hurts. */
    private static final int SAFE = 10;
    /** How far from the line it cuts. */
    private static final double REACH = 1;
    /** How far below the line the feet may be. All of them keep the line inside the body, so there is never a wall in between. */
    private static final double[] BELOW = {Double.NaN, 1.3, 1, 0.7, 0.4, 0.1, 0};

    /** Until when, in game time. */
    private static final Map<UUID, Long> SAFE_UNTIL = new HashMap<>();
    private Unity() {}

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer player)
            // Heaven strikes whom it means.
            || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || Tribulations.striking()
            || SAFE_UNTIL.getOrDefault(player.getUUID(), Long.MIN_VALUE) <= player.level().getGameTime());
    }

    static void clear() { SAFE_UNTIL.clear(); }

    /** @param place where the sword is, or null when it is at the player's side */
    static void go(ServerPlayer player, @Nullable Vec3 place) {
        var level = player.level();
        Vec3 eye = player.getEyePosition(), way = player.getViewVector(1);
        double far;
        if (place != null && place.distanceTo(eye) > BESIDE) {
            far = place.distanceTo(eye);
            way = place.subtract(eye).normalize();
        } else far = NativeSwords.loaded(level, eye, way, DASH);
        Vec3 spot = landing(player, eye, way, far);
        if (spot == null) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_landing"));
            return;
        }
        SAFE_UNTIL.put(player.getUUID(), level.getGameTime() + SAFE);
        Vec3 half = new Vec3(0, player.getBbHeight() / 2, 0), from = player.position().add(half), to = spot.add(half);
        // A boat is folded up, a pet comes after its rider: the same as with every other move that takes someone elsewhere.
        player.stopRiding();
        player.teleportTo(spot.x, spot.y, spot.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.syncVelocity = true;
        SafeFall.grant(player);
        show(level, from, to, NativeSwords.light(player));
        Guide.grant(player, "ch7/sword_unity");
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(REACH + 1), e -> Targets.isEnemy(player, e))) {
            AABB box = victim.getBoundingBox().inflate(REACH);
            if (box.contains(from) || box.clip(from, to).isPresent()) NativeSwords.strike(player, victim, DAMAGE, false);
        }
    }

    /** The last place on the way with room for the player, or null. Never behind a wall, beyond the border, or where there is nothing below but the void. */
    private static @Nullable Vec3 landing(ServerPlayer player, Vec3 eye, Vec3 way, double far) {
        var level = player.level();
        var wall = level.clip(new ClipContext(eye, eye.add(way.scale(far)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) far = eye.distanceTo(wall.getLocation()) - 0.1;
        // Whoever flies cannot fall, and whoever is over the void already has nothing to lose. A boat or a pet does not come along at once.
        boolean fearless = !player.isPassenger() && (player.getAbilities().flying || !ground(level, player, player.position()));
        for (double d = far; d >= 1; d -= 0.5) {
            Vec3 line = eye.add(way.scale(d));
            for (double below : BELOW) {
                Vec3 spot = line.add(0, Double.isNaN(below) ? player.getY() - eye.y : -below, 0);
                AABB room = player.getBoundingBox().move(spot.subtract(player.position()));
                if (spot.y >= level.getMinY() && level.getWorldBorder().isWithinBounds(room) && level.noBlockCollision(player, room) && (fearless || ground(level, player, spot))) return spot;
            }
        }
        return null;
    }

    private static boolean ground(ServerLevel level, ServerPlayer player, Vec3 at) {
        return level.clip(new ClipContext(at.add(0, 0.1, 0), new Vec3(at.x, level.getMinY() - 1, at.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player)).getType() != HitResult.Type.MISS;
    }

    private static void show(ServerLevel level, Vec3 from, Vec3 to, DustParticleOptions light) {
        int steps = (int) Math.ceil(from.distanceTo(to) * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            level.sendParticles(light, true, true, at.x, at.y, at.z, 2, 0.12, 0.25, 0.12, 0);
            if (i % 2 == 0) level.sendParticles(ParticleTypes.END_ROD, true, true, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.01);
        }
        for (Vec3 end : new Vec3[] {from, to}) {
            level.playSound(null, end.x, end.y, end.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1f, 1.3f);
            level.playSound(null, end.x, end.y, end.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1.6f);
        }
    }
}
