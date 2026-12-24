package dev.alan.cultivation.spell;

import dev.alan.cultivation.CultivationMod;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The invisible cushion of someone meditating: riding it gives the sitting pose and holds them in place. */
public final class SeatEntity extends Entity {
    /** Hips are this far above the feet; the sitter hovers just over the floor. */
    private static final double HEIGHT = 0.3;
    private Vec3 origin = Vec3.ZERO;

    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static boolean sit(ServerPlayer player) {
        var seat = new SeatEntity(CultivationMod.SEAT, player.level());
        seat.origin = player.position();
        seat.snapTo(player.getX(), player.getY() + HEIGHT, player.getZ(), player.getYRot(), 0);
        player.level().addFreshEntity(seat);
        return player.startRiding(seat, true, true);
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide() && getPassengers().isEmpty()) discard();
    }

    @Override protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dimensions, float scale) { return Vec3.ZERO; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) { return origin; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {}
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
