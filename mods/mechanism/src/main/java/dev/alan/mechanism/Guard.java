package dev.alan.mechanism;

import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Stands in an area and shoots at the monsters that come near. */
final class Guard extends Work {
    /** Monsters that are nobody's enemy as long as they leave people alone, such as those who live in a city. */
    private static final TagKey<EntityType<?>> PEACEFUL = TagKey.create(Registries.ENTITY_TYPE, MechanismsMod.id("peaceful"));
    /** What other mods say about creatures that fight for a player, a Predicate of an entity. */
    private static final String SERVES = "cultivation:serves";

    private static final float[] DAMAGE = {4, 6, 8, 12, 16};
    /** Ticks between two bolts, and between two looks around. */
    private static final int RELOAD = 20, LOOK = 10;
    /** How far around its area it cares for, how far it shoots, and how near something has to be for the shield. */
    private static final double AROUND = 8, RANGE = 16, SHIELD = 2.2, EYES = 1.2;

    private enum Doing { WATCH, FIGHT }

    private final Frame area;
    private Doing doing = Doing.WATCH;
    private @Nullable LivingEntity foe;
    private @Nullable BlockPos spot, post;
    private int look, reload, seat = -1, changes = -1;

    Guard(Puppet puppet) {
        super(puppet);
        area = order.area().orElseThrow();
        look = puppet.getId() % LOOK;
    }

    @Override Object about() { return area; }
    @Override Component doing() { return Component.translatable(doing == Doing.FIGHT ? "mechanism.doing.fight" : "mechanism.doing.guard"); }

    static float damage(Jade jade) { return DAMAGE[jade.grade]; }

    /** Whom a guard fights: monsters, but none that belongs to somebody, and those that may be peaceful only when they are after a player. */
    @SuppressWarnings("unchecked") static boolean foe(LivingEntity who) {
        if (!(who instanceof Enemy) || !who.isAlive() || who instanceof Player || who instanceof Puppet) return false;
        if (who instanceof OwnableEntity pet && pet.getOwnerReference() != null) return false;
        if (FabricLoader.getInstance().getObjectShare().get(SERVES) instanceof Predicate<?> serves && ((Predicate<Entity>) serves).test(who)) return false;
        return !(who instanceof NeutralMob) && !who.is(PEACEFUL) || who instanceof Mob mob && mob.getTarget() instanceof Player;
    }

    private AABB watched() { return AABB.encapsulatingFullBlocks(area.min(), area.max()).inflate(AROUND); }

    @Override void tick(ServerLevel level) {
        if (reload > 0) reload--;
        if (foe != null && (!foe(foe) || foe.level() != level || !watched().intersects(foe.getBoundingBox()))) foe = null;
        if (--look <= 0) {
            look = LOOK;
            LivingEntity next = nearest(level);
            if (next != foe) {
                foe = next;
                claim(level, foe == null ? List.of() : List.of(foe.getUUID()));
            }
        }
        doing = foe == null ? Doing.WATCH : Doing.FIGHT;
        if (foe == null) watch(level);
        else fight(level);
    }

    /** One that nobody else has chosen, if there is any. */
    private @Nullable LivingEntity nearest(ServerLevel level) {
        LivingEntity best = null;
        double least = Double.POSITIVE_INFINITY;
        for (LivingEntity each : level.getEntitiesOfClass(LivingEntity.class, watched(), Guard::foe)) {
            double far = each.distanceTo(puppet) + (taken(level, each.getUUID()) ? 12 : 0) + (each == foe ? -3 : 0);
            // What it has no way to hit comes after everything else.
            if (!puppet.hasLineOfSight(each)) far += 64;
            if (far >= least) continue;
            least = far;
            best = each;
        }
        return best;
    }

    // --- waiting

    /** Goes back to the middle of its share. */
    private void watch(ServerLevel level) {
        spot = null;
        if (post == null || changes != crew().changes() || seat != crew().seat(puppet) || !Footing.stands(level, post)) {
            if (!Scans.maySearch(level)) return;
            changes = crew().changes();
            seat = crew().seat(puppet);
            Vec3 middle = middle();
            BlockPos at = BlockPos.containing(middle);
            post = Footing.best(level, at.offset(-4, -6, -4), at.offset(4, 6, 4), pos -> pos.distToCenterSqr(middle) + (inside(pos) ? 0 : 64));
            if (post == null) post = puppet.home();
        }
        puppet.reach(level, post);
    }

    private boolean inside(BlockPos pos) { return pos.getX() >= area.min().getX() && pos.getX() <= area.max().getX() && pos.getZ() >= area.min().getZ() && pos.getZ() <= area.max().getZ(); }

    /** The middle of what it watches when several share the area, on the floor of it. */
    private Vec3 middle() {
        var shares = new Shares(area, crew().size());
        double x = 0, z = 0;
        int count = 0;
        for (int i = area.min().getX(); i <= area.max().getX(); i++) for (int k = area.min().getZ(); k <= area.max().getZ(); k++)
            if (shares.of(new BlockPos(i, area.min().getY(), k)) == seat) {
                x += i + 0.5;
                z += k + 0.5;
                count++;
            }
        return count == 0 ? Vec3.atBottomCenterOf(new BlockPos((area.min().getX() + area.max().getX()) / 2, area.min().getY(), (area.min().getZ() + area.max().getZ()) / 2)) : new Vec3(x / count, area.min().getY() + 0.5, z / count);
    }

    // --- fighting

    private void fight(ServerLevel level) {
        // It has no fear, but it does not want a hole in the yard either.
        if (foe instanceof Creeper creeper && creeper.getTarget() == puppet) creeper.setTarget(null);
        double far = puppet.distanceTo(foe);
        puppet.face(foe.blockPosition());
        if (far < SHIELD + foe.getBbWidth() / 2) {
            if (reload > 0) return;
            reload = RELOAD;
            puppet.swing(level);
            foe.hurtServer(level, puppet.damageSources().mobAttack(puppet), damage(puppet.look().jade()));
            foe.knockback(0.8, puppet.getX() - foe.getX(), puppet.getZ() - foe.getZ(), puppet.damageSources().mobAttack(puppet), 0);
            level.playSound(null, puppet.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 0.7f, 1.1f);
            return;
        }
        if (far <= RANGE && puppet.hasLineOfSight(foe)) {
            puppet.getNavigation().stop();
            spot = null;
            trouble(Trouble.NONE);
            if (reload > 0) return;
            reload = RELOAD;
            puppet.swing(level);
            Bolt.shoot(level, puppet, foe, damage(puppet.look().jade()));
            level.playSound(null, puppet.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.NEUTRAL, 0.6f, 1.5f);
            return;
        }
        if (spot == null || !Footing.stands(level, spot) || puppet.at(spot)) {
            if (!Scans.maySearch(level)) return;
            spot = aim(level);
        }
        // Behind a wall, for example. It stays where it is needed.
        if (spot == null) watch(level);
        else puppet.reach(level, spot);
    }

    /** Somewhere in its area from where it sees the enemy. */
    private @Nullable BlockPos aim(ServerLevel level) {
        BlockPos at = foe.blockPosition();
        Vec3 mark = foe.getBoundingBox().getCenter(), now = puppet.position();
        BlockPos from = BlockPos.max(at.offset(-8, -4, -8), area.min().offset(-1, -4, -1)), to = BlockPos.min(at.offset(8, 4, 8), area.max().offset(1, 8, 1));
        for (var axis : Direction.Axis.VALUES) if (from.get(axis) > to.get(axis)) return null;
        // Every other place will do, and the nearest that has a free line is taken.
        return Footing.best(level, from, to, pos -> {
            if ((pos.getX() + pos.getZ()) % 2 != 0) return Double.POSITIVE_INFINITY;
            Vec3 feet = Vec3.atBottomCenterOf(pos);
            double far = feet.distanceTo(mark);
            return far < 3 || far > RANGE - 2 ? Double.POSITIVE_INFINITY : now.distanceTo(feet) + Math.abs(far - 7) * 0.3;
        }) instanceof BlockPos pos && clear(level, pos, mark) ? pos : null;
    }

    private boolean clear(ServerLevel level, BlockPos pos, Vec3 mark) {
        return level.clip(new net.minecraft.world.level.ClipContext(Vec3.atBottomCenterOf(pos).add(0, EYES, 0), mark, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, puppet)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }
}
