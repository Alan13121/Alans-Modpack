package dev.alan.cultivation.spell;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.Targets;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A walking tree that fights for its caster for a minute. Built on the golem for its body and its swing. */
public class TreeSpirit extends IronGolem {
    private static final int MAX = 3;
    protected @Nullable ServerPlayer master;

    public TreeSpirit(EntityType<? extends IronGolem> type, Level level) { super(type, level); }

    /** Ticks it stays. */
    protected int life() { return 1200; }
    /** It leaves when its master walks another path. */
    protected Path path() { return CultivationMod.SPELL; }

    static void summon(ServerPlayer master, Vec3 at, float power) {
        var level = master.level();
        // One more than the limit sends the oldest home.
        var mine = new java.util.ArrayList<>(level.getEntities(CultivationMod.TREE_SPIRIT, e -> e.servesPlayer(master)));
        mine.sort(java.util.Comparator.comparingInt(e -> -e.tickCount));
        for (int i = 0; i <= mine.size() - MAX; i++) mine.get(i).leave();
        var spirit = new TreeSpirit(CultivationMod.TREE_SPIRIT, level);
        spirit.master = master;
        spirit.snapTo(at.x, at.y, at.z, master.getYRot(), 0);
        spirit.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(power);
        if (GiantForm.active(master)) spirit.getAttribute(Attributes.SCALE).setBaseValue(1.6);
        level.addFreshEntity(spirit);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 1.5, at.z, 40, 0.8, 1.2, 0.8, 0);
    }

    public boolean servesPlayer(ServerPlayer player) { return master == player; }
    public @Nullable ServerPlayer master() { return master; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 5, false, false,
            (target, level) -> master != null && Targets.isEnemy(master, target)));
    }

    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (master == null || master.isRemoved() || master.level() != level || tickCount > life() || Cultivations.path(master) != path()) {
            leave();
            return;
        }
        if (distanceToSqr(master) > 24 * 24) teleportTo(master.getX(), master.getY(), master.getZ());
        else if (getTarget() == null && tickCount % 10 == 0 && distanceToSqr(master) > 25) getNavigation().moveTo(master, 1.2);
    }

    @Override public boolean canAttack(LivingEntity target) { return target != master && super.canAttack(target); }

    public void leave() {
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.2, getZ(), 25, 0.6, 1, 0.6, 0.02);
        discard();
    }
}
