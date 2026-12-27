package dev.alan.cultivation.garden;

import dev.alan.cultivation.CultivationMod;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What the teas do. */
public final class Teas {
    /** A size of its own, on top of whatever other arts have made of somebody. */
    private static final Identifier SIZE = CultivationMod.id("drunken_tea");
    private static final double[] SIZES = {0.45, 0.6, 0.75, 1.3, 1.6, 1.9};
    /** Ticks between two sizes, and how long a flower stays. */
    private static final int CHANGE = 200, BLOOM = 200;
    private static final Block[] FLOWERS = {Blocks.DANDELION, Blocks.POPPY, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.PINK_TULIP, Blocks.ORANGE_TULIP, Blocks.LILY_OF_THE_VALLEY, Blocks.ALLIUM};

    private record Flower(BlockState state, long until) {}

    /** Flowers in somebody's footsteps. They were never really there. */
    private static final Map<GlobalPos, Flower> BLOOMING = new HashMap<>();
    private static final Map<UUID, Long> NEXT = new HashMap<>();
    private Teas() {}

    static void register() {
        ServerMobEffectEvents.ALLOW_ADD.register((effect, entity, context) -> effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL || !Tea.CLEAR.works(entity));
    }

    public static void drink(LivingEntity entity, Tea tea) {
        for (Tea other : Tea.values()) if (other != tea) entity.removeEffect(other.effect);
        if (tea == Tea.CLEAR) for (MobEffectInstance effect : List.copyOf(entity.getActiveEffects()))
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) entity.removeEffect(effect.getEffect());
        entity.addEffect(new MobEffectInstance(tea.effect, Tea.DURATION, 0, false, false, true));
        if (entity instanceof ServerPlayer player) {
            GardenRecord.drunk(player, tea);
            NEXT.remove(player.getUUID());
        }
    }

    /** Cultivation with the insight tea; halves are left to chance, so that small amounts gain as well. */
    public static int insight(LivingEntity entity, int amount, RandomSource random) {
        if (amount <= 0 || !Tea.INSIGHT.works(entity)) return amount;
        double more = amount * Tea.INSIGHT_FACTOR;
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(more) + (random.nextDouble() < more % 1 ? 1 : 0));
    }

    /** Whether water carries somebody. Whoever sneaks wants to dive, and whoever falls would rather have it soft. */
    public static boolean walksOnWater(LivingEntity entity) { return Tea.LIGHT.works(entity) && !entity.isShiftKeyDown() && entity.fallDistance <= 3; }

    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) stagger(player);
        if (!BLOOMING.isEmpty()) BLOOMING.entrySet().removeIf(e -> wither(server, e.getKey(), e.getValue(), false));
    }

    private static void stagger(ServerPlayer player) {
        var scale = player.getAttribute(Attributes.SCALE);
        if (scale == null) return;
        if (!Tea.DRUNKEN.works(player) || !player.isAlive()) {
            if (scale.hasModifier(SIZE)) scale.removeModifier(SIZE);
            NEXT.remove(player.getUUID());
            return;
        }
        long now = player.level().getGameTime();
        if (now >= NEXT.getOrDefault(player.getUUID(), 0L)) {
            double size = SIZES[player.getRandom().nextInt(SIZES.length)];
            var has = scale.getModifier(SIZE);
            double before = has == null ? 1 : has.amount() + 1;
            boolean room = size <= before || player.level().noBlockCollision(player, player.getDimensions(player.getPose()).scale((float) (size / before)).makeBoundingBox(player.position()).deflate(0.01));
            // Without room to grow it tries again in a second.
            NEXT.put(player.getUUID(), now + (room ? CHANGE : 20));
            if (room) {
                scale.addOrUpdateTransientModifier(new AttributeModifier(SIZE, size - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                player.level().sendParticles(ParticleTypes.CHERRY_LEAVES, player.getX(), player.getY() + 1, player.getZ(), 24, 0.6, 0.8, 0.6, 0);
            }
        }
        if (now % 8 == 0 && player.onGround() && !player.isSpectator()) bloom(player.level(), player.blockPosition(), player.getRandom());
    }

    private static void bloom(ServerLevel level, BlockPos feet, RandomSource random) {
        BlockPos pos = feet.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
        var flower = FLOWERS[random.nextInt(FLOWERS.length)].defaultBlockState();
        if (!level.getBlockState(pos).isAir() || !flower.canSurvive(level, pos)) return;
        level.setBlock(pos, flower, Block.UPDATE_ALL);
        BLOOMING.put(GlobalPos.of(level.dimension(), pos), new Flower(flower, level.getGameTime() + BLOOM));
    }

    /** @return whether there is nothing left to do about it */
    private static boolean wither(MinecraftServer server, GlobalPos place, Flower flower, boolean now) {
        var level = server.getLevel(place.dimension());
        if (level == null) return true;
        if (!now && level.getGameTime() < flower.until) return false;
        if (!now && !level.isLoaded(place.pos())) return false;
        if (level.getBlockState(place.pos()) == flower.state) level.removeBlock(place.pos(), false);
        return true;
    }

    /** Before the world is saved for the last time. */
    public static void stop(MinecraftServer server) {
        BLOOMING.forEach((place, flower) -> wither(server, place, flower, true));
        BLOOMING.clear();
        NEXT.clear();
    }
}
