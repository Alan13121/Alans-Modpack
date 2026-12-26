package dev.alan.cultivation.beast;

import dev.alan.cultivation.Cultivations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Wild beasts: now and then one turns up near a player, by day and by night. */
public final class BeastSpawner {
    /** One roll per player every this many ticks, with a chance of one in CHANCE. */
    public static final int ROLL_TICKS = 1200, CHANCE = 10;
    public static final int MIN_DISTANCE = 24, MAX_DISTANCE = 48;
    /** No second one within this distance of the player. */
    public static final int ALONE = 128;
    /** Someone who has not begun to cultivate keeps the strong ones away over this distance. */
    private static final int MORTAL_RADIUS = 64;
    private static final int TRIES = 32;
    private BeastSpawner() {}

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % ROLL_TICKS != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers())
            if (player.level().getRandom().nextInt(CHANCE) == 0) spawnNear(player);
    }

    /** The lands with wild beasts, or null: grottoes and mine worlds have none. */
    static BeastGrade.@Nullable Land land(Level level) {
        return level.dimension() == Level.OVERWORLD ? BeastGrade.Land.OVERWORLD : level.dimension() == Level.NETHER ? BeastGrade.Land.NETHER
            : level.dimension() == Level.END ? BeastGrade.Land.END : null;
    }

    /** Lets a beast appear around a player if one may, whatever the roll says. @return the beast, or null */
    public static @Nullable Beast spawnNear(ServerPlayer player) {
        var level = player.level();
        var land = land(level);
        if (land == null || player.isSpectator() || !level.isSpawningMonsters()) return null;
        if (!level.getEntitiesOfClass(Beast.class, new AABB(player.blockPosition()).inflate(ALONE), Beast::isAlive).isEmpty()) return null;
        var random = level.getRandom();
        var kind = BeastKind.values()[random.nextInt(BeastKind.values().length)];
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY(), player.getZ() + Math.sin(angle) * distance);
            if (!level.isLoaded(column)) continue;
            boolean mortal = level.players().stream().anyMatch(p -> !p.isSpectator() && Cultivations.path(p) == null && p.blockPosition().closerThan(column, MORTAL_RADIUS));
            int grade = BeastGrade.wild(land, random.nextInt(100), mortal);
            // Under a roof there is no surface to look for, and underground the surface is of no use to the player.
            int y = !level.dimensionType().hasCeiling() && random.nextBoolean() ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ())
                : player.getBlockY() + random.nextInt(25) - 12;
            for (int down = 0; down < 12; down++) {
                var pos = column.atY(y - down);
                // Nobody should see one pop up right next to them, nor one that is out of reach far below.
                if (!fits(level, pos, kind, grade) || Math.abs(pos.getY() - player.getBlockY()) > MAX_DISTANCE || level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), MIN_DISTANCE - 1, false) != null) continue;
                return spawn(level, Vec3.atBottomCenterOf(pos), kind, grade, EntitySpawnReason.EVENT);
            }
        }
        return null;
    }

    /** Dry, on solid ground and with room for a beast of this size. */
    static boolean fits(ServerLevel level, BlockPos pos, BeastKind kind, int grade) {
        if (level.isOutsideBuildHeight(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) || !level.getFluidState(pos).isEmpty()) return false;
        double half = kind.width * BeastGrade.scale(grade) / 2, height = kind.height * BeastGrade.scale(grade);
        var box = new AABB(pos.getX() + 0.5 - half, pos.getY(), pos.getZ() + 0.5 - half, pos.getX() + 0.5 + half, pos.getY() + height, pos.getZ() + 0.5 + half);
        return level.noCollision(box) && !level.containsAnyLiquid(box);
    }

    public static Beast spawn(ServerLevel level, Vec3 at, BeastKind kind, int grade, EntitySpawnReason reason) {
        var beast = new Beast(BeastContent.TYPES.get(kind), level);
        beast.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
        beast.setGrade(grade);
        beast.setHealth(beast.getMaxHealth());
        beast.finalizeSpawn(level, level.getCurrentDifficultyAt(beast.blockPosition()), reason, null);
        level.addFreshEntity(beast);
        return beast;
    }
}
