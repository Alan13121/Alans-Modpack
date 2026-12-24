package dev.alan.cultivation.sword;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Targets;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Sword qi: a crescent that flies straight, cuts everything in its way once and ends at the first wall. */
public final class SwordQi extends Entity {
    private static final double SPEED = 1.6;
    /** About 20 blocks. */
    private static final int LIFE = 13;
    /** Half of the crescent's width. */
    private static final double REACH = 1.1;

    private @Nullable ServerPlayer owner;
    private ItemStack weapon = ItemStack.EMPTY;
    private final Set<Integer> cut = new HashSet<>();

    public SwordQi(EntityType<? extends SwordQi> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** @param alreadyHit the entity the blade itself struck in this swing, or -1; the qi passes through it */
    static void release(ServerPlayer owner, ItemStack weapon, int alreadyHit) {
        var qi = new SwordQi(CultivationMod.SWORD_QI, owner.level());
        qi.owner = owner;
        qi.weapon = weapon;
        if (alreadyHit >= 0) qi.cut.add(alreadyHit);
        Vec3 look = owner.getLookAngle(), start = owner.getEyePosition().add(0, -0.35, 0);
        qi.snapTo(start.x, start.y, start.z, owner.getYRot(), owner.getXRot());
        qi.setDeltaMovement(look.scale(SPEED));
        owner.level().addFreshEntity(qi);
        owner.level().playSound(null, start.x, start.y, start.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 1.4f);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (owner == null || owner.isRemoved() || owner.level() != level || tickCount > LIFE) {
            discard();
            return;
        }
        Vec3 from = position(), to = from.add(getDeltaMovement());
        var wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        if (blocked) to = wall.getLocation();
        var swept = getBoundingBox().minmax(getBoundingBox().move(to.subtract(from))).inflate(REACH / 2, 0.5, REACH / 2);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, swept, e -> Targets.canHit(owner, e)))
            if (cut.add(target.getId())) SwordArts.hit(owner, weapon, target, SwordArts.QI_DAMAGE, false);
        setPos(to);
        if (blocked) {
            level.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 12, 0.3, 0.2, 0.3, 0.2);
            discard();
        }
    }

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 1); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {}
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
