package dev.alan.cultivation.talisman;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.secret.SecretRealms;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Passage talismans by twos: which belongs to which, and the step from one to the other. */
public final class Passages {
    public static final double RANGE = 128;

    /** @param id the entity on the wall */
    record End(UUID id, ResourceKey<Level> level, Vec3 at, BlockPos block, Direction face, UUID owner, Optional<UUID> other) {
        static final Codec<End> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("id").forGetter(End::id), ResourceKey.codec(Registries.DIMENSION).fieldOf("level").forGetter(End::level),
            Vec3.CODEC.fieldOf("at").forGetter(End::at), BlockPos.CODEC.fieldOf("block").forGetter(End::block), Direction.CODEC.fieldOf("face").forGetter(End::face),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(End::owner), UUIDUtil.CODEC.optionalFieldOf("other").forGetter(End::other)).apply(i, End::new));

        End with(@Nullable UUID other) { return new End(id, level, at, block, face, owner, Optional.ofNullable(other)); }
    }

    /** Saved with the world: the other end may be where nothing is loaded. */
    static final class Ends extends SavedData {
        private static final Codec<Ends> CODEC = End.CODEC.listOf().xmap(Ends::new, e -> List.copyOf(e.all.values()));
        private static final SavedDataType<Ends> TYPE = new SavedDataType<>(CultivationMod.id("passage_talismans"), () -> new Ends(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        private final Map<UUID, End> all = new LinkedHashMap<>();

        private Ends(List<End> ends) { for (End end : ends) all.put(end.id, end); }
        static Ends get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

        void put(End end) {
            all.put(end.id, end);
            setDirty();
        }
    }

    private Passages() {}

    /** The nearest one of the same player that still waits becomes the other end. */
    static void opened(ServerLevel level, ServerPlayer owner, StuckTalisman sheet) {
        var ends = Ends.get(level.getServer());
        End end = new End(sheet.getUUID(), level.dimension(), sheet.position(), sheet.block(), sheet.face(), owner.getUUID(), Optional.empty()), best = null;
        for (End other : ends.all.values())
            if (other.other.isEmpty() && other.owner.equals(end.owner) && other.level == end.level && other.at.distanceTo(end.at) <= RANGE && (best == null || other.at.distanceToSqr(end.at) < best.at.distanceToSqr(end.at))) best = other;
        ends.put(end.with(best == null ? null : best.id));
        if (best != null) ends.put(best.with(end.id));
        // It may have been a jar all along that led nowhere.
        if (best != null && level.getEntity(best.id) instanceof StuckTalisman there && there.waits()) Traps.wake(there, level);
        // Whoever stands there already has to step off first.
        if (sheet.getBoundingBox().inflate(0.06).intersects(Pets.space(owner))) sheet.standing.add(owner.getUUID());
        owner.sendOverlayMessage(best == null ? Component.translatable("cultivation.talisman.passage.waiting", (int) RANGE) : Component.translatable("cultivation.talisman.passage.open", (int) Math.round(best.at.distanceTo(end.at))));
        level.playSound(null, end.at.x, end.at.y, end.at.z, best == null ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1.3f);
    }

    /** The other end waits for the next one. */
    static void closed(ServerLevel level, UUID id) {
        var ends = Ends.get(level.getServer());
        End end = ends.all.remove(id);
        if (end == null) return;
        ends.setDirty();
        end.other.map(ends.all::get).ifPresent(other -> ends.put(other.with(null)));
    }

    /** Where the way from this one leads, or null while it waits. */
    static @Nullable Vec3 leads(MinecraftServer server, UUID id) {
        var ends = Ends.get(server).all;
        End end = ends.get(id), other = end == null ? null : end.other.map(ends::get).orElse(null);
        return other == null ? null : other.at;
    }

    static void travel(ServerLevel level, ServerPlayer player, StuckTalisman sheet) {
        var ends = Ends.get(level.getServer());
        End end = ends.all.get(sheet.getUUID()), other = end == null ? null : end.other.map(ends.all::get).orElse(null);
        if (other == null) return;
        if (SecretRealms.trying(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.talisman.trial", Component.translatable(Talisman.PASSAGE.translationKey())));
            return;
        }
        // Its chunk is loaded by this. The block it was on may have gone in the meantime.
        if (level.getBlockState(other.block).getCollisionShape(level, other.block).isEmpty()) {
            closed(level, other.id);
            return;
        }
        Vec3 to = room(level, player.getDimensions(net.minecraft.world.entity.Pose.STANDING), other);
        if (to == null) {
            player.sendOverlayMessage(Component.translatable("cultivation.talisman.passage.blocked"));
            return;
        }
        boolean riding = player.isPassenger();
        puff(player);
        player.teleport(new TeleportTransition(level, to, Vec3.ZERO, other.face.getAxis().isHorizontal() ? other.face.toYRot() : player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
        if (level.getEntity(other.id) instanceof StuckTalisman there) there.standing.add(player.getUUID());
        SafeFall.grant(player);
        if (!riding) Pets.bring(player);
        puff(player);
    }

    /** Carries off an enemy that did not want to go. @return whether it went */
    static boolean send(ServerLevel level, Mob mob, StuckTalisman sheet) {
        var ends = Ends.get(level.getServer());
        End end = ends.all.get(sheet.getUUID()), other = end == null ? null : end.other.map(ends.all::get).orElse(null);
        if (other == null) return false;
        if (level.getBlockState(other.block).getCollisionShape(level, other.block).isEmpty()) {
            closed(level, other.id);
            return false;
        }
        Vec3 to = room(level, mob.getDimensions(mob.getPose()), other);
        if (to == null) return false;
        puff(mob);
        mob.stopRiding();
        mob.ejectPassengers();
        mob.teleportTo(to.x, to.y, to.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.resetFallDistance();
        Traps.arrived(mob, other.id);
        puff(mob);
        return true;
    }

    /** Room for someone of this size in front of that end, as low as possible. */
    private static @Nullable Vec3 room(ServerLevel level, EntityDimensions size, End end) {
        Vec3 out = end.at.add(end.face.getUnitVec3().multiply(size.width() / 2 + 0.25, 0, size.width() / 2 + 0.25));
        double low = end.face == Direction.UP ? 0 : end.face == Direction.DOWN ? -size.height() - 0.3 : -1.3, high = end.face == Direction.DOWN ? -size.height() - 0.05 : 0.6;
        for (double dy = low; dy <= high; dy += 0.1) {
            Vec3 at = out.add(0, dy, 0);
            if (level.noCollision(size.makeBoundingBox(at).deflate(1.0e-3))) return at;
        }
        return null;
    }

    private static void puff(LivingEntity player) {
        ((ServerLevel) player.level()).sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1, player.getZ(), 50, 0.4, 0.8, 0.4, 0.4);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1.2f);
    }
}
