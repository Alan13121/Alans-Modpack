package dev.alan.mechanism;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** A splinter of bamboo from the crossbow of a guard. It flies through everybody but its enemies, does nothing to blocks, and nobody can pick it up. */
public final class Bolt extends AbstractArrow {
    private static final int LIFE = 60;
    private float damage;

    public Bolt(EntityType<? extends Bolt> type, Level level) { super(type, level); }

    static void shoot(ServerLevel level, Puppet guard, LivingEntity foe, float damage) {
        var bolt = new Bolt(MechanismsMod.BOLT, level);
        bolt.setOwner(guard);
        bolt.damage = damage;
        bolt.setPos(guard.getX(), guard.getY() + 0.95, guard.getZ());
        Vec3 way = foe.getBoundingBox().getCenter().subtract(bolt.position());
        bolt.shoot(way.x, way.y + way.horizontalDistance() * 0.012, way.z, 3, 0);
        level.addFreshEntity(bolt);
    }

    @Override protected double getDefaultGravity() { return 0.02; }
    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(Items.ARROW); }
    @Override protected boolean canHitEntity(Entity entity) { return entity instanceof LivingEntity living && Guard.foe(living) && super.canHitEntity(entity); }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > LIFE) discard();
    }

    @Override protected void onHitEntity(EntityHitResult hit) {
        if (!(level() instanceof ServerLevel level) || !(hit.getEntity() instanceof LivingEntity foe)) return;
        foe.hurtServer(level, damageSources().arrow(this, getOwner() == null ? this : getOwner()), damage);
        discard();
    }

    /** Not what an arrow does: no pot breaks, no bell rings, no button is pressed. */
    @Override protected void onHitBlock(BlockHitResult hit) { if (!level().isClientSide()) discard(); }
}
