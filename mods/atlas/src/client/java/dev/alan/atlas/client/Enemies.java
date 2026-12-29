package dev.alan.atlas.client;

import dev.alan.atlas.client.api.Look;
import dev.alan.atlas.client.api.MapIcon;
import dev.alan.atlas.map.Fade;
import dev.alan.atlas.map.Sign;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;

/**
 * The enemies nothing hides. An icon is only ever where its enemy was when it was last seen: what happens behind a wall is not on the map.
 * All of this is up to the client, so it works on every server.
 */
public final class Enemies {
    public static final int RANGE = 64;
    /** How many are looked for in one tick. With more of them around, each has its turn less often. */
    static final int TURNS = 32;
    private static final Set<EntityType<?>> BOSSES = Set.of(EntityTypes.ENDER_DRAGON, EntityTypes.WITHER, EntityTypes.WARDEN, EntityTypes.ELDER_GUARDIAN);
    private static final Look BOSS = new Look(Sign.BOSS, 0x6B1010);

    private static final class Seen {
        final Mob mob;
        Look look = Look.ENEMY;
        double x, z, oldX, oldZ;
        long at;
        Seen(Mob mob) { this.mob = mob; }
    }

    private static final Int2ObjectLinkedOpenHashMap<Seen> SEEN = new Int2ObjectLinkedOpenHashMap<>();
    private static List<Mob> around = List.of();
    private static int next;
    private static long now;
    private static @Nullable ClientLevel level;

    private Enemies() {}

    static void clear() {
        SEEN.clear();
        around = List.of();
        next = 0;
        level = null;
    }

    static void tick(ClientLevel in, Entity viewer) {
        if (level != in) clear();
        level = in;
        now++;
        long start = System.nanoTime();
        var eye = viewer.getEyePosition();
        if (next >= around.size()) {
            around = new ArrayList<>();
            next = 0;
            for (Entity entity : in.entitiesForRendering()) if (entity instanceof Mob mob && mob != viewer && mob.distanceToSqr(eye) <= RANGE * RANGE && look(mob) != null) around.add(mob);
        }
        for (Seen seen : SEEN.values()) {
            seen.oldX = seen.x;
            seen.oldZ = seen.z;
        }
        for (int end = Math.min(around.size(), next + TURNS); next < end; next++) {
            Mob mob = around.get(next);
            Look look = mob.isRemoved() ? null : look(mob);
            if (look == null || mob.distanceToSqr(eye) > RANGE * RANGE || !Sight.sees(in, eye, mob)) continue;
            var seen = SEEN.get(mob.getId());
            if (seen == null || seen.mob != mob) {
                SEEN.put(mob.getId(), seen = new Seen(mob));
                seen.oldX = mob.getX();
                seen.oldZ = mob.getZ();
            }
            seen.look = look;
            seen.x = mob.getX();
            seen.z = mob.getZ();
            seen.at = now;
        }
        SEEN.values().removeIf(seen -> now - seen.at >= Fade.GONE || done(seen));
        MapCost.looking(System.nanoTime() - start);
    }

    /** Dead, vanished in plain view, or nobody to be shown any longer: there is nothing to remember. */
    private static boolean done(Seen seen) { return seen.mob.isRemoved() ? now - seen.at <= Fade.STAYS : look(seen.mob) == null; }

    /** What this is on the map if it can be seen, or null. */
    private static @Nullable Look look(Mob mob) {
        return mob.isDeadOrDying() || mob.isInvisible() ? null : kind(mob);
    }

    public static @Nullable Look kind(Mob mob) {
        var look = ClientPlugins.get().judge(mob);
        if (look != null) return look == Look.HARMLESS ? null : look;
        if (BOSSES.contains(mob.getType())) return BOSS;
        if (!(mob instanceof Enemy) || mob instanceof OwnableEntity pet && pet.getOwnerReference() != null) return null;
        // Endermen and the like are nobody's enemies until they are angry.
        return mob instanceof NeutralMob && !mob.isAggressive() ? null : Look.ENEMY;
    }

    static void collect(Consumer<MapIcon> out) {
        for (Seen seen : SEEN.values())
            out.accept(MapIcon.at(seen.x, seen.z, seen.look.sign(), seen.look.color(), seen.mob.getDisplayName()).from(seen.oldX, seen.oldZ).alpha(Fade.alpha(now - seen.at)).who(seen.mob.getId()));
    }

    /** For the game tests: how strongly somebody is drawn, 0 for not at all. */
    public static float shown(Entity entity) {
        var seen = SEEN.get(entity.getId());
        return seen == null ? 0 : Fade.alpha(now - seen.at);
    }

    public static int count() { return SEEN.size(); }
}
