package dev.alan.cultivation.beast;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.secret.RealmRewards;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** What makes one beast a king: a hall it guards, a bar over its head, a second move and a limit to what one hit can do. Server only. */
public final class King {
    /** How far around its throne it fights, and how far up. */
    public static final double HALL = 30, ABOVE = 60;
    /** Ticks the hall has to be empty until it goes back to its place. */
    private static final int DESERTED = 40;

    private final Beast beast;
    final BeastKind borrowed;
    final Vec3 throne;
    private final Set<UUID> fighters = new HashSet<>();
    private final ServerBossEvent bar;
    /** The most players that were in the hall at once during this fight. */
    private int players = 1;
    private int deserted;
    private boolean enraged;

    King(Beast beast, BeastKind borrowed, Vec3 throne) {
        this.beast = beast;
        this.borrowed = borrowed;
        this.throne = throne;
        bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20);
    }

    public BeastKind borrowed() { return borrowed; }
    public Vec3 throne() { return throne; }
    public boolean enraged() { return enraged; }
    public Set<UUID> fighters() { return Set.copyOf(fighters); }

    boolean inHall(Vec3 at) {
        double dx = at.x - throne.x, dz = at.z - throne.z;
        return dx * dx + dz * dz <= HALL * HALL && Math.abs(at.y - throne.y) <= ABOVE;
    }

    /** Sets everything that depends on the grade and on the number of players. */
    void measure() {
        beast.getAttribute(Attributes.MAX_HEALTH).setBaseValue(KingRules.health(beast.grade(), players));
        beast.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(KingRules.attack(beast.grade()));
        // The renderer already draws some kinds larger than the vanilla mob.
        beast.getAttribute(Attributes.SCALE).setBaseValue(KingRules.SIZE / beast.kind().build);
        beast.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.6);
        beast.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        beast.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(beast.kind().speed * (enraged ? 1.3 : 1.1));
    }

    float limit(float damage) { return Math.min(damage, beast.getMaxHealth() * KingRules.cap(beast.grade(), players)); }

    void hurtBy(ServerPlayer player) { fighters.add(player.getUUID()); }

    void tick(ServerLevel level) {
        List<ServerPlayer> here = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && inHall(p.position()));
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) if (!here.contains(player)) bar.removePlayer(player);
        for (ServerPlayer player : here) bar.addPlayer(player);
        if (here.isEmpty()) {
            if (++deserted == DESERTED) rest(level);
        } else deserted = 0;
        if (here.size() > players) {
            // Whoever joins in later makes it stronger, but does not heal it.
            float share = beast.getHealth() / beast.getMaxHealth();
            players = here.size();
            measure();
            beast.setHealth(beast.getMaxHealth() * share);
        }
        // Lured or pushed out of its hall.
        if (!inHall(beast.position())) home(level);
        if (!enraged && beast.getHealth() <= beast.getMaxHealth() / 2) enrage(level);
        if (enraged && beast.tickCount % 4 == 0) level.sendParticles(ParticleTypes.ANGRY_VILLAGER, beast.getRandomX(0.6), beast.getRandomY(), beast.getRandomZ(0.6), 1, 0, 0, 0, 0);
        bar.setProgress(Math.clamp(beast.getHealth() / beast.getMaxHealth(), 0f, 1f));
        bar.setName(enraged ? Component.translatable("cultivation.beast.enraged", beast.getDisplayName()) : beast.getDisplayName());
        bar.setColor(enraged ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
    }

    private void enrage(ServerLevel level) {
        enraged = true;
        measure();
        level.playSound(null, beast.getX(), beast.getY(), beast.getZ(), SoundEvents.RAVAGER_ROAR, beast.getSoundSource(), 2, 0.7f);
        level.sendParticles(beast.dust(2.5f), beast.getX(), beast.getY(0.5), beast.getZ(), 80, 1.5, 1.2, 1.5, 0);
    }

    private void home(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 40, 1, 1, 1, 0.05);
        beast.getNavigation().stop();
        beast.setDeltaMovement(Vec3.ZERO);
        beast.resetFallDistance();
        beast.teleportTo(throne.x, throne.y, throne.z);
    }

    /** Everybody is so far away that it is not even ticking any more. */
    public void abandoned(ServerLevel level) {
        bar.removeAllPlayers();
        if (!fighters.isEmpty() || players > 1 || beast.getHealth() < beast.getMaxHealth()) rest(level);
    }

    /** Everybody is gone: back to the throne, as if nothing had happened. */
    private void rest(ServerLevel level) {
        home(level);
        fighters.clear();
        players = 1;
        enraged = false;
        measure();
        beast.setTarget(null);
        beast.setHealth(beast.getMaxHealth());
    }

    void die(ServerLevel level) {
        bar.removeAllPlayers();
        for (UUID id : fighters) {
            RealmRewards.owe(level.getServer(), id, beast.kind().element, beast.grade());
            var player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null) Guide.grant(player, "ch7/beast_king");
        }
    }

    void removed() { bar.removeAllPlayers(); }

}
