package dev.alan.mechanism;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Blocks on their way, solid to everything around. The entity itself stays where it started; only {@link #offset} changes, the distance from home.
 * They move after everything else has had its tick, and take along whoever stands on them in the same moment, so nobody ever sinks in or floats.
 * Each player is moved by their own client, all others by the server.
 */
public final class MovingBlocks extends Entity {
    /** They rest this long at first, until the client has got rid of the real blocks. */
    static final int HOLD = 2;
    /** How far below their feet somebody who jumps still rides along. */
    private static final double JUMP = 3;
    /** How far a player may be behind the platform on the server when they leave. */
    private static final double LATE = 4;
    private static final double TINY = 1e-5;
    /** Whoever is being taken along does not bump into what takes them. */
    private static final ThreadLocal<Boolean> CARRYING = ThreadLocal.withInitial(() -> false);

    private @Nullable Cells cells;
    private Direction direction = Direction.UP;
    private Motion motion = new Motion(0, 0, 1);
    private int elapsed = -HOLD;
    private double offset, before;
    private VoxelShape[] shapes = {};
    private final IntSet riders = new IntOpenHashSet();
    /** Whether they are going back because somebody was in the way. Whoever is still in them is then let out where they came in. */
    private boolean turned;
    /** Ticks since they arrived, on the client, or -1. */
    private int settled = -1;
    /** Ticks since they arrived, on the server. */
    int linger;

    public MovingBlocks(EntityType<? extends MovingBlocks> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public void begin(Cells cells, Direction direction, Motion motion, int elapsed) {
        this.cells = cells;
        this.direction = direction;
        this.motion = motion;
        this.elapsed = elapsed;
        offset = before = motion.at(elapsed);
        shapes = new VoxelShape[cells.all.size()];
        for (int i = 0; i < shapes.length; i++) shapes[i] = cells.all.get(i).state().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
        MovingHolder.of(level()).add(this);
    }

    /** Goes somewhere else from wherever it is. */
    public void turn(double to, int ticks) {
        motion = new Motion(offset, to, ticks);
        elapsed = 0;
        turned = true;
    }

    public @Nullable Cells cells() { return cells; }
    public Direction direction() { return direction; }
    public Motion motion() { return motion; }
    public int elapsed() { return elapsed; }
    public double offset() { return offset; }
    public double offset(float partialTicks) { return Mth.lerp(partialTicks, before, offset); }
    public double previousOffset() { return before; }
    /** The server waits a little, so that the client is there as well. */
    boolean done() { return elapsed >= motion.ticks() + HOLD; }

    private Vec3 along(double distance) { return new Vec3(direction.getStepX() * distance, direction.getStepY() * distance, direction.getStepZ() * distance); }
    public AABB bounds() { return cells == null ? getBoundingBox() : cells.bounds(direction, offset); }

    // --- what is solid

    /** All shapes that touch the area while the blocks are that far on their way. */
    private void shapes(AABB area, double offset, List<VoxelShape> into) { solids(area, offset, (shape, most) -> into.add(shape)); }

    private interface Solids { void add(VoxelShape shape, int most); }

    private void solids(AABB area, double offset, Solids into) {
        if (cells == null || !area.intersects(cells.bounds(direction, offset).expandTowards(0, 0.5, 0))) return;
        // Stairs go up or down, so their columns stay where they are.
        Vec3 all = cells.stepped() ? Vec3.ZERO : along(offset);
        AABB flat = area.move(-all.x, 0, -all.z);
        var at = new BlockPos.MutableBlockPos();
        // Fences reach half a block above themselves.
        for (int x = Mth.floor(flat.minX); x <= Mth.floor(flat.maxX); x++)
            for (int z = Mth.floor(flat.minZ); z <= Mth.floor(flat.maxZ); z++)
                for (int most : cells.steps(x, z)) {
                    Vec3 by = along(reach(offset, most));
                    for (int y = Mth.floor(area.minY - by.y) - 1; y <= Mth.floor(area.maxY - by.y); y++) {
                        int i = cells.indexOf(at.set(x, y, z).asLong());
                        if (i < 0 || shapes[i].isEmpty() || cells.all.get(i).most() != most || cells.all.get(i).hidden(offset)) continue;
                        VoxelShape shape = shapes[i].move(x + by.x, y + by.y, z + by.z);
                        if (shape.bounds().intersects(area)) into.add(shape, most);
                    }
                }
    }

    private static double reach(double offset, int most) { return most > 0 ? Math.min(offset, most) : offset; }

    private List<AABB> boxes(AABB area, double offset) {
        var shapes = new ArrayList<VoxelShape>();
        shapes(area, offset, shapes);
        var boxes = new ArrayList<AABB>();
        for (VoxelShape shape : shapes) for (AABB box : shape.toAabbs()) if (box.intersects(area)) boxes.add(box);
        return boxes;
    }

    /** Adds what somebody bumps into. Players on the server do not: their client has already done it, and is a little behind. */
    public static void collide(Level level, @Nullable Entity who, AABB area, List<VoxelShape> into) {
        if (who instanceof ServerPlayer || CARRYING.get()) return;
        for (MovingBlocks blocks : MovingHolder.of(level)) if (!blocks.isRemoved()) blocks.shapes(area, blocks.offset, into);
    }

    /** Whether moving blocks are what somebody hangs in the air on. */
    public static boolean near(Entity who) {
        for (MovingBlocks blocks : MovingHolder.of(who.level())) if (!blocks.isRemoved() && blocks.bounds().inflate(4).intersects(who.getBoundingBox())) return true;
        return false;
    }

    // --- moving

    /** Everything that moves in a level, one tick further. Runs after all entities had their turn. */
    public static void tickClient(Level level) {
        var all = MovingHolder.of(level);
        if (all.isEmpty()) return;
        for (MovingBlocks blocks : List.copyOf(all)) {
            if (blocks.isRemoved()) all.remove(blocks);
            else {
                if (blocks.settled >= 0) blocks.settled++;
                blocks.advance();
            }
        }
    }

    /** One tick further. @return whether somebody is stuck between the blocks and something else */
    boolean advance() {
        elapsed++;
        return moveTo(motion.at(elapsed));
    }

    /** The client is told that the blocks are in place. */
    public void settle() {
        if (settled >= 0) return;
        settled = 0;
        double was = before;
        moveTo(motion.to());
        before = was;
        elapsed = Math.max(elapsed, motion.ticks());
    }

    private boolean moveTo(double next) {
        before = offset;
        double step = next - offset;
        if (cells == null || step == 0 && !level().isClientSide()) return false;
        Direction way = step > 0 ? direction : direction.getOpposite();
        AABB area = bounds().minmax(cells.bounds.move(along(next))).inflate(1.5).expandTowards(0, JUMP, 0);
        var around = level().getEntities(this, area, e -> !e.isSpectator() && !e.isPassenger() && !(e instanceof MovingBlocks) && !(e instanceof Projectile) && !e.noPhysics
            && e.getPistonPushReaction() != PushReaction.IGNORE_ENTITY);
        boolean stuck = false;
        CARRYING.set(true);
        try {
            for (Entity e : around) {
                if (step == 0) {
                    if (!e.isLocalInstanceAuthoritative()) show(e, next, Vec3.ZERO);
                } else if (e.isLocalInstanceAuthoritative()) stuck |= take(e, next, way);
                else if (level().isClientSide()) show(e, next, step(e, next, 1.3, 1.3));
                else if (e instanceof ServerPlayer player) stuck |= squeezed(player, next, way);
            }
        } finally {
            CARRYING.set(false);
        }
        offset = next;
        riders.removeIf(id -> level().getEntity(id) == null);
        return stuck;
    }

    /** The height of what is below somebody's feet, or NaN. */
    private double surface(AABB body, double offset, double below, double above) {
        double feet = body.minY, best = Double.NaN;
        var area = new AABB(body.minX + TINY, feet - below, body.minZ + TINY, body.maxX - TINY, feet + above, body.maxZ - TINY);
        for (AABB box : boxes(area, offset)) if (box.maxY <= feet + above && !(box.maxY <= best)) best = box.maxY;
        return best;
    }

    /** How far whoever stands there is taken along. On stairs the highest step carries them: one that stops holds them, whatever the one next to it does. */
    private Vec3 step(Entity e, double next, double below, double above) {
        if (!cells.stepped()) return along(next - offset);
        AABB body = e.getBoundingBox();
        double feet = body.minY;
        double[] top = {Double.NaN, Double.NaN};
        var area = new AABB(body.minX + TINY, feet - below, body.minZ + TINY, body.maxX - TINY, feet + above, body.maxZ - TINY);
        solids(area, offset, (shape, most) -> {
            double now = shape.max(Direction.Axis.Y);
            if (!shape.bounds().intersects(area) || now > feet + above) return;
            double then = now + direction.getStepY() * (reach(next, most) - reach(offset, most));
            if (!(now <= top[0])) top[0] = now;
            if (!(then <= top[1])) top[1] = then;
        });
        return Double.isNaN(top[0]) ? Vec3.ZERO : new Vec3(0, top[1] - top[0], 0);
    }

    private boolean take(Entity e, double next, Direction way) {
        boolean flying = e instanceof Player player && player.getAbilities().flying || e instanceof LivingEntity living && living.isFallFlying();
        double ground = flying ? Double.NaN : surface(e.getBoundingBox(), offset, 0.02, 0.02);
        // Things that lie on the floor still bounce a little, so their speed alone does not say that they jump.
        boolean stands = !Double.isNaN(ground) && (e.onGround() || e.getDeltaMovement().y <= 0.01), stuck = false;
        // Whoever jumps does so relative to the floor, like in a real lift.
        boolean rides = stands || !flying && riders.contains(e.getId()) && !Double.isNaN(surface(e.getBoundingBox(), offset, JUMP, 0.02));
        if (rides) {
            riders.add(e.getId());
            Vec3 step = step(e, next, stands ? 0.02 : JUMP, 0.02);
            Vec3 room = Entity.collideBoundingBox(e, step, e.getBoundingBox(), level(), List.of());
            boolean whole = room.distanceToSqr(step) < 1e-12;
            e.setPos(e.getX() + room.x, stands && whole ? ground + step.y : e.getY() + room.y, e.getZ() + room.z);
            if (stands) e.resetFallDistance();
        } else riders.remove(e.getId());
        Direction free = turned ? way.getOpposite() : way;
        double depth = depth(e.getBoundingBox(), next, free);
        // Going back they may also meet somebody new.
        if (turned && depth > 1) depth = depth(e.getBoundingBox(), next, free = way);
        if (depth > 0) {
            Vec3 out = new Vec3(free.getStepX(), free.getStepY(), free.getStepZ()).scale(depth + TINY);
            Vec3 room = Entity.collideBoundingBox(e, out, e.getBoundingBox(), level(), List.of());
            e.setPos(e.position().add(room));
            stuck = e instanceof LivingEntity && room.distanceToSqr(out) > 1e-6;
            if (free == Direction.UP) e.resetFallDistance();
        }
        return stuck;
    }

    /** How deep somebody is in the blocks, against the way they go. */
    private double depth(AABB body, double offset, Direction way) {
        double depth = 0;
        for (AABB box : boxes(body.deflate(TINY), offset)) depth = Math.max(depth, switch (way) {
            case UP -> box.maxY - body.minY;
            case DOWN -> body.maxY - box.minY;
            case EAST -> box.maxX - body.minX;
            case WEST -> body.maxX - box.minX;
            case SOUTH -> box.maxZ - body.minZ;
            case NORTH -> body.maxZ - box.minZ;
        });
        return depth;
    }

    /** Players move themselves and are a little behind; what counts is whether there is room where they are about to be. */
    private boolean squeezed(ServerPlayer player, double next, Direction way) {
        AABB body = player.getBoundingBox();
        double depth = depth(body, next, way);
        if (depth <= 0) return false;
        AABB there = body.move(new Vec3(way.getStepX(), way.getStepY(), way.getStepZ()).scale(depth)).deflate(0.01);
        return !level().noBlockCollision(player, there);
    }

    /** Somebody else on the client: the server moves them, but what it says arrives late. On the platform they are where the platform is. */
    private void show(Entity e, double next, Vec3 step) {
        if (direction.getAxis() != Direction.Axis.Y) return;
        double now = surface(e.getBoundingBox(), offset, 1.3, 1.3);
        // Whoever has jumped is above it. Those who ride may seem to be for a moment, when the server is a tick ahead.
        if (Double.isNaN(now) || !e.onGround() && e.getY() > now + (riders.contains(e.getId()) ? 0.25 : 0.02)) {
            riders.remove(e.getId());
            return;
        }
        riders.add(e.getId());
        e.setPos(e.getX(), now + step.y, e.getZ());
        e.yo = e.yOld = now;
    }

    /** Puts a player who leaves where they would have got to. */
    void bring(ServerPlayer player) {
        // The client stops at once, the platform goes on for some ticks before the server hears of it.
        double ground = surface(player.getBoundingBox(), offset, LATE, LATE);
        if (Double.isNaN(ground) || player.isSpectator() || player.getAbilities().flying) return;
        Vec3 rest = step(player, motion.to(), LATE, LATE);
        player.setPos(player.getX() + rest.x, ground + rest.y, player.getZ() + rest.z);
        player.resetFallDistance();
    }

    // --- being an entity

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (cells != null) ServerPlayNetworking.send(player, new Payloads.Begin(getId(), Cells.visible(cells, level().registryAccess()), direction, motion, elapsed));
    }

    @Override public void tick() {}
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {}
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 256 * 256; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE_ENTITY; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
