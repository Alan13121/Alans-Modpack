package dev.alan.cultivation.secret;

import dev.alan.cultivation.Realm;
import dev.alan.cultivation.tribulation.Tribulation;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Ten strikes for one player who has to stay in the ring. It is no tribulation: no realm is won, no pill is used up, and nobody dies of it. */
public final class ThunderPool extends Tribulation {
    static final int STRIKES = 10;
    private static final int[] DAMAGE = {6, 8, 10, 14, 20}, WARNING = {30, 27, 24, 21, 18}, REST = {14, 12, 11, 10, 8};
    /** Time to walk into the ring: as long as the clouds take to gather. */
    private static final int COME = 60;

    private static final Set<UUID> UNDER = new HashSet<>();
    /** Who is being struck right now. */
    private static @Nullable ThunderPool striking;

    private final Predicate<Vec3> ring;
    private final float health;
    private int age;
    private boolean spent;

    ThunderPool(ServerPlayer player, int grade, Predicate<Vec3> ring) {
        super(player, new Realm.Trial(STRIKES, damage(grade), WARNING[grade - 1], REST[grade - 1]));
        this.ring = ring;
        health = player.getHealth();
    }

    public static int damage(int grade) { return DAMAGE[grade - 1]; }

    @Override protected Component title() { return Component.translatable("cultivation.trial.thunder"); }
    /** Whether someone is standing the trial. */
    public static boolean active(ServerPlayer player) { return UNDER.contains(player.getUUID()); }
    static void clear() { UNDER.clear(); }

    @Override protected void begin() {
        UNDER.add(player.getUUID());
        super.begin();
    }

    @Override protected boolean finished() { return super.finished(); }

    /** @return false when it is lost */
    @Override protected boolean tick() { return player.isAlive() && (++age <= COME || ring.test(player.position())) && super.tick() && !spent; }

    @Override protected void smite(float damage) {
        striking = this;
        try {
            super.smite(damage);
        } finally {
            striking = null;
        }
    }

    /** What a hit may leave of someone's health: the pool stops short of the last breath. */
    public static float floor(Player hurt, float health) {
        if (striking == null || striking.player != hurt || health >= 1) return health;
        striking.spent = true;
        return Math.min(1, hurt.getHealth());
    }

    /** Whoever lost gets back what the lightning took. */
    void lose() {
        end();
        if (player.isAlive()) player.setHealth(Math.max(player.getHealth(), Math.min(health, player.getMaxHealth())));
    }

    @Override protected void end() {
        UNDER.remove(player.getUUID());
        super.end();
    }
}
