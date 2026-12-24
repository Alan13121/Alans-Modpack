package dev.alan.cultivation.spell;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.mixin.MannequinAccessor;
import dev.alan.cultivation.sword.SwordFlight;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Nascent soul: the player scouts as a spectator while a likeness of the body stays behind. Hurting the body calls the soul back. */
public final class SoulWalk {
    private static final String TAG = "cultivation_body";
    /** Soul's player to the entity id of the body. */
    private static final Map<UUID, UUID> BODIES = new HashMap<>();
    private SoulWalk() {}

    public static boolean away(ServerPlayer player) { return BODIES.containsKey(player.getUUID()); }

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof Mannequin) || !entity.entityTags().contains(TAG)) return true;
            var level = (ServerLevel) entity.level();
            for (var entry : BODIES.entrySet()) {
                if (!entry.getValue().equals(entity.getUUID())) continue;
                var player = level.getServer().getPlayerList().getPlayer(entry.getKey());
                if (player == null) break;
                comeBack(player);
                player.sendOverlayMessage(Component.translatable("cultivation.message.body_hurt"));
                player.hurtServer(player.level(), source, amount);
                break;
            }
            return false;
        });
    }

    /** A figure that looks like the player and does nothing. The caller puts it into the level. */
    public static Mannequin likeness(ServerPlayer player, ServerLevel level, Vec3 at, float yaw) {
        var body = new Mannequin(EntityTypes.MANNEQUIN, level) {
            /** A likeness must never outlive its reason, whatever happens to the server. */
            @Override public boolean shouldBeSaved() { return false; }
        };
        var figure = (MannequinAccessor) body;
        figure.cultivation$setProfile(ResolvableProfile.createResolved(player.getGameProfile()));
        figure.cultivation$setImmovable(true);
        figure.cultivation$setHideDescription(true);
        body.snapTo(at.x, at.y, at.z, yaw, 0);
        body.setYBodyRot(yaw);
        body.setYHeadRot(yaw);
        return body;
    }

    static void leave(ServerPlayer player) {
        var level = player.level();
        var body = likeness(player, level, player.position(), player.getYRot());
        body.setXRot(player.getXRot());
        body.setYBodyRot(player.yBodyRot);
        body.setYHeadRot(player.getYHeadRot());
        for (EquipmentSlot slot : EquipmentSlot.VALUES) body.setItemSlot(slot, player.getItemBySlot(slot).copy());
        body.addTag(TAG);
        BODIES.put(player.getUUID(), body.getUUID());
        level.addFreshEntity(body);
        player.setAttached(CultivationMod.SOUL_ANCHOR, new SoulAnchor(level.dimension(), player.position(), player.getYRot(), player.getXRot(), player.gameMode()));
        player.setGameMode(GameType.SPECTATOR);
        SwordFlight.hover(player, body);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 40, 0.3, 0.6, 0.3, 0.08);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 1.2f);
        player.sendOverlayMessage(Component.translatable("cultivation.message.soul_out"));
    }

    /** Back into the body, wherever the soul is. Also repairs a player who logged out as a soul. */
    public static void comeBack(ServerPlayer player) {
        discardBody(player);
        SoulAnchor anchor = player.removeAttached(CultivationMod.SOUL_ANCHOR);
        if (anchor == null) return;
        player.setCamera(player);
        player.setGameMode(anchor.mode());
        if (player.isDeadOrDying()) return;
        var level = player.level().getServer().getLevel(anchor.dimension());
        if (level != null) {
            var at = anchor.position();
            player.teleportTo(level, at.x, at.y, at.z, Set.of(), anchor.yaw(), anchor.pitch(), true);
        }
        player.resetFallDistance();
        SwordFlight.resume(player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 0.8f);
    }

    /** Logging out keeps the anchor; joining again comes back to it. */
    public static void discardBody(ServerPlayer player) {
        UUID id = BODIES.remove(player.getUUID());
        if (id == null) return;
        SoulAnchor anchor = player.getAttached(CultivationMod.SOUL_ANCHOR);
        var level = anchor == null ? null : player.level().getServer().getLevel(anchor.dimension());
        Entity body = level == null ? null : level.getEntity(id);
        if (body != null) body.discard();
    }

    public static void clear() { BODIES.clear(); }
}
