package dev.alan.cultivation.tribulation;

import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One running tribulation: clouds gather, then a ring marks the ground and lightning follows, again and again. */
public class Tribulation {
    static final int GATHER = 60;
    /** Anyone further than this from the middle of the ring is safe. */
    public static final double RADIUS = 2.5;
    /** Every third strike aims where the player is heading instead of where they stand. */
    private static final int LEAD_EVERY = 3;
    private static final DustParticleOptions RING = new DustParticleOptions(0x9FD8FF, 1.6f);
    private static final DustParticleOptions RING_HOT = new DustParticleOptions(0xFFF2A0, 1.8f);

    protected final ServerPlayer player;
    protected final ServerLevel level;
    private final int targetIndex;
    /** Null when nothing is to be won but the lightning itself. */
    private final @Nullable Realm target;
    private final Realm.Trial trial;
    private final ServerBossEvent bar;
    /** Total strikes; a defence may change it in {@code onStart}. */
    public int strikes;
    /** Multiplier on every strike, set from the stage; a defence may change it in {@code onStart}. */
    public float damageFactor;
    private boolean cancelled;
    private int struck;
    private int clock = -GATHER;
    private Vec3 ring;
    private Vec3 lastPosition;
    private Vec3 movement = Vec3.ZERO;

    Tribulation(ServerPlayer player, int targetIndex, Realm target, Stage stage) { this(player, targetIndex, target, target.trial(), stage.lightning); }

    /** Lightning without a realm behind it: it follows the same rules, but the caller has to run it, and decides what comes of it. */
    protected Tribulation(ServerPlayer player, Realm.Trial trial) { this(player, -1, null, trial, 1); }

    private Tribulation(ServerPlayer player, int targetIndex, @Nullable Realm target, Realm.Trial trial, float factor) {
        this.targetIndex = targetIndex;
        this.player = player;
        this.level = player.level();
        this.target = target;
        this.trial = trial;
        this.strikes = trial.strikes();
        this.damageFactor = factor;
        this.lastPosition = player.position();
        this.bar = new ServerBossEvent(java.util.UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    }

    public ServerPlayer player() { return player; }
    /** Strikes that have already landed. */
    public int struck() { return struck; }
    /** Calls the whole thing off; only useful in {@code onStart}. */
    public void cancel() { cancelled = true; }
    boolean cancelled() { return cancelled; }
    protected boolean finished() { return struck >= strikes; }

    protected void begin() {
        updateBar();
        bar.addPlayer(player);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.WEATHER, 2f, 0.5f);
    }

    /** @return false once the tribulation can no longer go on (the player left the world it started in) */
    protected boolean tick() {
        if (player.level() != level || player.isRemoved()) return false;
        movement = player.position().subtract(lastPosition);
        lastPosition = player.position();
        clouds();
        if (clock < 0) {
            clock++;
            return true;
        }
        if (clock == 0) placeRing();
        if (clock < trial.warning()) {
            if (clock % 2 == 0) drawRing(clock > trial.warning() / 2 ? RING_HOT : RING);
        } else if (clock == trial.warning()) {
            strike();
        } else if (clock >= trial.warning() + trial.interval()) {
            clock = -1;
        }
        clock++;
        return true;
    }

    private void placeRing() {
        Vec3 aim = player.position();
        if (struck % LEAD_EVERY == LEAD_EVERY - 1) aim = aim.add(movement.x * trial.warning(), 0, movement.z * trial.warning());
        for (var defense : TribulationDefense.all()) aim = defense.chooseTarget(this, aim);
        ring = ground(aim);
        level.playSound(null, ring.x, ring.y, ring.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.WEATHER, 2f, 0.6f);
    }

    /** Drops the ring to the floor, unless the player is flying high above it. */
    private Vec3 ground(Vec3 aim) {
        var pos = BlockPos.containing(aim.x, aim.y + 0.5, aim.z).mutable();
        for (int i = 0; i < 5; i++, pos.move(0, -1, 0)) {
            var below = pos.below();
            double top = level.getBlockState(below).getCollisionShape(level, below).max(net.minecraft.core.Direction.Axis.Y);
            if (top > 0) return new Vec3(aim.x, below.getY() + top, aim.z);
        }
        return aim;
    }

    private void drawRing(ParticleOptions particle) {
        for (int i = 0; i < 32; i++) {
            double angle = Math.PI * 2 * i / 32;
            level.sendParticles(player, particle, true, true, ring.x + Math.cos(angle) * RADIUS, ring.y + 0.15, ring.z + Math.sin(angle) * RADIUS, 1, 0, 0, 0, 0);
        }
    }

    private void strike() {
        struck++;
        updateBar();
        var bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            // Visual only: no fire, no vanilla lightning damage.
            bolt.setVisualOnly(true);
            bolt.snapTo(ring.x, ring.y, ring.z);
            level.addFreshEntity(bolt);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, ring.x, ring.y + 0.3, ring.z, 60, RADIUS / 2, 0.3, RADIUS / 2, 0.5);
        if (!hits(player.position(), ring)) return;
        float damage = trial.damage() * damageFactor;
        for (var defense : TribulationDefense.all()) damage = defense.modifyDamage(this, damage);
        if (damage <= 0) return;
        // A mob's hit a moment ago must not shield the player from heaven.
        player.damageCooldownTime = 0;
        smite(damage);
    }

    /** The strike itself. */
    protected void smite(float damage) { Tribulations.strike(player, damage); }

    protected Component title() { return Component.translatable(target.translationKey()); }

    /** Lightning is a pillar: only the horizontal distance counts. */
    public static boolean hits(Vec3 position, Vec3 ring) {
        double dx = position.x - ring.x, dz = position.z - ring.z;
        return dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    private void clouds() {
        int age = clock + GATHER;
        // The sky darkens for this player alone; the real weather does not change.
        if (clock < 0 && age % 5 == 0) sky(age / (float) GATHER, age / (float) GATHER);
        else if (clock == 1) sky(1, 1);
        if (level.getGameTime() % 2 == 0) {
            double height = player.getY() + 14;
            level.sendParticles(player, ParticleTypes.LARGE_SMOKE, true, true, player.getX(), height, player.getZ(), 30, 6, 0.6, 6, 0.01);
            level.sendParticles(player, ParticleTypes.ELECTRIC_SPARK, true, true, player.getX(), height, player.getZ(), 6, 5, 0.4, 5, 0.2);
        }
    }

    private void sky(float rain, float thunder) {
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, rain));
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, thunder));
    }

    private void updateBar() {
        bar.setName(Component.translatable("cultivation.tribulation.bar", title(), strikes - struck));
        bar.setProgress(strikes == 0 ? 0 : Math.clamp((strikes - struck) / (float) strikes, 0f, 1f));
    }

    boolean judge(boolean success) {
        for (var defense : TribulationDefense.all()) success = defense.judge(this, success);
        return success;
    }

    protected void end() {
        bar.removeAllPlayers();
        // Give the player the weather of wherever they are now.
        sky(player.level().getRainLevel(1), player.level().getThunderLevel(1));
    }

    void celebrate() {
        Cultivations.breakthrough(player, targetIndex);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 120, 0.6, 1, 0.6, 0.4);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
    }
}
