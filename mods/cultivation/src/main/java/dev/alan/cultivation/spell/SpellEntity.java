package dev.alan.cultivation.spell;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Targets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Everything a spell puts into the world that has a shape: what flies and hits, and what only stands there to be seen. */
public final class SpellEntity extends Entity {
    /**
     * @param speed blocks per tick; 0 stays in place
     * @param life  ticks before it fades
     * @param reach half of its width when it hits something
     */
    public enum Kind {
        NEEDLE(2.2, 12, 0.35), FIREBALL(1.3, 45, 0.5), ICE_LANCE(2, 25, 0.4), MOLTEN(1.1, 60, 0.4), PHOENIX(0.9, 55, 1.6), METEOR(1.4, 60, 1),
        CAULDRON(1.5, 40, 1), DRAGON(0.9, 90, 0.8),
        VINE(0, 80, 0), SPIKE(0, 26, 0), LEAF(0, 160, 0), MUD(0, 160, 0), WARD(0, 200, 0), HAND(0, 60, 0);

        public final double speed, reach;
        public final int life;

        Kind(double speed, int life, double reach) {
            this.speed = speed;
            this.life = life;
            this.reach = reach;
        }
    }

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SpellEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(SpellEntity.class, EntityDataSerializers.FLOAT);
    /** Entity id of whoever a leaf circles, and its place in the circle. */
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(SpellEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(SpellEntity.class, EntityDataSerializers.INT);

    private Spells.@Nullable Cast cast;
    private static final int RESTING_TICKS = 12;
    /** Ticks a landed cauldron has left. */
    private int resting;
    /** What was hit already, and when. */
    private final Map<Integer, Integer> hits = new HashMap<>();

    public SpellEntity(EntityType<? extends SpellEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static SpellEntity spawn(Spells.Cast cast, Kind kind, Vec3 at, Vec3 direction, float size, int index) {
        var spell = new SpellEntity(CultivationMod.SPELL_ENTITY, cast.level());
        spell.cast = cast;
        spell.entityData.set(KIND, kind.ordinal());
        spell.entityData.set(SIZE, size);
        spell.entityData.set(OWNER, cast.player().getId());
        spell.entityData.set(INDEX, index);
        double flat = direction.horizontalDistance();
        spell.snapTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-direction.x, direction.z)), (float) Math.toDegrees(Math.atan2(-direction.y, flat)));
        spell.setDeltaMovement(direction.scale(kind.speed));
        cast.level().addFreshEntity(spell);
        return spell;
    }

    public Kind kind() { return Kind.values()[Math.clamp(entityData.get(KIND), 0, Kind.values().length - 1)]; }
    public float size() { return entityData.get(SIZE); }
    public int index() { return entityData.get(INDEX); }
    public @Nullable Entity owner() { return level().getEntity(entityData.get(OWNER)); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        Kind kind = kind();
        if (cast == null || tickCount > kind.life || cast.over()) {
            discard();
            return;
        }
        if (resting > 0) {
            if (--resting == 0) discard();
            return;
        }
        if (kind == Kind.LEAF || kind == Kind.WARD) setPos(cast.player().position());
        if (kind.speed == 0) return;
        if (kind == Kind.PHOENIX || kind == Kind.DRAGON && tickCount > 6) seek(level, kind);

        Vec3 from = position(), to = from.add(getDeltaMovement());
        var wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        if (blocked) to = wall.getLocation();
        double reach = kind.reach * size();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(reach), e -> Targets.canHit(cast.player(), e))) {
            // Falling things only burst on what they were called down upon, never on a cow that happens to walk below.
            if ((kind == Kind.MOLTEN || kind == Kind.METEOR || kind == Kind.CAULDRON) && !cast.harms(target)) continue;
            Integer last = hits.get(target.getId());
            if (last != null && (kind != Kind.PHOENIX || tickCount - last < 10)) continue;
            hits.put(target.getId(), tickCount);
            if (strike(kind, target)) {
                to = target.getBoundingBox().getCenter();
                blocked = true;
                break;
            }
        }
        setPos(to);
        trail(level, kind);
        if (blocked) {
            burst(level, kind);
            if (kind == Kind.CAULDRON) land();
            else discard();
        }
    }

    /** The cauldron stays over its victims for a moment; it comes down too fast to be seen otherwise. */
    private void land() {
        resting = RESTING_TICKS;
        setDeltaMovement(Vec3.ZERO);
        setPos(Spells.floor(cast, position()));
    }

    /** @return whether the spell ends here */
    private boolean strike(Kind kind, LivingEntity target) {
        switch (kind) {
            case NEEDLE -> cast.hurt(target, 0.5f);
            case PHOENIX -> {
                cast.hurt(target, 0.8f);
                target.igniteForSeconds(6);
            }
            case ICE_LANCE -> {
                cast.hurt(target, 1.6f);
                Binding.hold(target, 80);
                target.setTicksFrozen(target.getTicksRequiredToFreeze() + 160);
                return true;
            }
            default -> { return true; }
        }
        return false;
    }

    private void burst(ServerLevel level, Kind kind) {
        double x = getX(), y = getY(), z = getZ();
        switch (kind) {
            case FIREBALL -> {
                cast.blast(position(), 3 * size(), 1.5f, 6, hits.keySet());
                puff(level, ParticleTypes.EXPLOSION, 3, 0.8);
                puff(level, ParticleTypes.FLAME, 50, 0.8);
                level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1f, 1.3f);
            }
            case METEOR -> {
                cast.blast(position(), 5.5f * cast.size(), 3, 8, hits.keySet());
                puff(level, ParticleTypes.EXPLOSION_EMITTER, 1, 0);
                puff(level, ParticleTypes.LAVA, 50, 2);
                puff(level, ParticleTypes.FLAME, 120, 2.5);
                level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3f, 0.6f);
            }
            case MOLTEN -> {
                cast.blast(position(), 1.6f * cast.size(), 0.6f, 8, hits.keySet());
                puff(level, ParticleTypes.LAVA, 5, 0.2);
                level.playSound(null, x, y, z, SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.3f, 1.2f);
            }
            case CAULDRON -> {
                cast.blast(position(), 4 * cast.size(), 2.5f, 0, hits.keySet());
                puff(level, ParticleTypes.EXPLOSION, 4, 0.4);
                puff(level, ParticleTypes.CLOUD, 40, 0.5);
                level.playSound(null, x, y, z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2f, 0.4f);
            }
            case DRAGON -> {
                cast.blast(position(), 2 * cast.size(), 1.2f, 6, hits.keySet());
                puff(level, ParticleTypes.EXPLOSION, 1, 0.2);
                puff(level, ParticleTypes.FLAME, 25, 0.5);
                level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.6f, 1.5f);
            }
            case ICE_LANCE -> {
                puff(level, ParticleTypes.SNOWFLAKE, 40, 0.5);
                level.playSound(null, x, y, z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1f, 1.2f);
            }
            case PHOENIX -> puff(level, ParticleTypes.FLAME, 60, 0.8);
            default -> {}
        }
    }

    private void trail(ServerLevel level, Kind kind) {
        switch (kind) {
            case FIREBALL -> puff(level, ParticleTypes.FLAME, 5, 0.25);
            case PHOENIX -> puff(level, ParticleTypes.FLAME, 8, 0.6);
            case DRAGON -> puff(level, ParticleTypes.FLAME, 4, 0.2);
            case ICE_LANCE -> puff(level, ParticleTypes.SNOWFLAKE, 3, 0.1);
            case METEOR -> {
                puff(level, ParticleTypes.FLAME, 14, 0.8);
                puff(level, ParticleTypes.LARGE_SMOKE, 6, 0.8);
            }
            default -> {}
        }
    }

    private void puff(ServerLevel level, ParticleOptions particle, int count, double spread) {
        double s = spread * size();
        level.sendParticles(particle, getX(), getY(), getZ(), count, s, s, s, 0.05);
    }

    /** The phoenix, or a dragon, bends towards the nearest enemy it has not burned yet, but never turns sharply. */
    private void seek(ServerLevel level, Kind kind) {
        LivingEntity nearest = null;
        for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(kind == Kind.DRAGON ? 24 : 12), e -> Targets.isEnemy(cast.player(), e) && !hits.containsKey(e.getId())))
            if (nearest == null || enemy.distanceToSqr(this) < nearest.distanceToSqr(this)) nearest = enemy;
        if (nearest == null) return;
        Vec3 wish = nearest.getBoundingBox().getCenter().subtract(position()).normalize();
        Vec3 heading = getDeltaMovement().normalize().scale(0.75).add(wish.scale(0.25)).normalize();
        setDeltaMovement(heading.scale(kind.speed));
        setYRot((float) Math.toDegrees(Math.atan2(-heading.x, heading.z)));
        setXRot((float) Math.toDegrees(Math.atan2(-heading.y, heading.horizontalDistance())));
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(KIND, 0);
        data.define(SIZE, 1f);
        data.define(OWNER, -1);
        data.define(INDEX, 0);
    }

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 1); }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
