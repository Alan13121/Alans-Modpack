package dev.alan.cultivation.treasure;

import dev.alan.cultivation.garden.Garden;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.array.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;

/** The vase of purity: its dew heals friends, ripens crops and makes spirit plants grow. */
final class JadeVase {
    static final int RANGE = 8;
    private static final int CROP_HEIGHT = 4;
    /** What cannot be fertilised, like nether wart, gets as many random ticks instead. */
    private static final int TICKS = 8;
    private JadeVase() {}

    static boolean pour(ServerPlayer player, int quality) {
        ServerLevel level = player.level();
        for (LivingEntity friend : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE), e -> e.isAlive() && e.distanceToSqr(player) <= RANGE * RANGE && Targets.isFriend(player, e))) {
            if (friend.getHealth() >= friend.getMaxHealth()) continue;
            friend.heal(Treasure.vaseHeal(quality));
            level.sendParticles(ParticleTypes.HEART, friend.getX(), friend.getY() + friend.getBbHeight() + 0.2, friend.getZ(), 3, 0.3, 0.1, 0.3, 0);
        }
        ripen(level, player.blockPosition());
        Garden.water(level, player.blockPosition(), RANGE);
        level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 0.3, player.getZ(), 60, RANGE / 3.0, 0.2, RANGE / 3.0, 0.1);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1f, 1.2f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
        return true;
    }

    /** Saplings are left alone: a tree could come up through somebody's house. */
    private static void ripen(ServerLevel level, BlockPos middle) {
        var random = level.getRandom();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-RANGE, -CROP_HEIGHT, -RANGE), middle.offset(RANGE, CROP_HEIGHT, RANGE))) {
            var state = level.getBlockState(pos);
            if (!state.is(Arrays.GROWS) || state.is(BlockTags.SAPLINGS)) continue;
            BlockPos at = pos.immutable();
            if (state.getBlock() instanceof BonemealableBlock plant) {
                if (!plant.isValidBonemealTarget(level, at, state, BonemealSource.INTERACTION)) continue;
                plant.performBonemeal(level, random, at, state, BonemealSource.INTERACTION);
            } else for (int i = 0; i < TICKS && level.getBlockState(at).is(state.getBlock()) && level.getBlockState(at).isRandomlyTicking(); i++) level.getBlockState(at).randomTick(level, at, random);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
        }
    }

    static final ArrayEye EYE = new ArrayEye() {
        @Override public void tick(ArrayBlockEntity array, ItemStack eye) {
            if (!(array.getLevel() instanceof ServerLevel level) || (level.getGameTime() + array.getBlockPos().hashCode()) % 20 != 0) return;
            for (ServerPlayer player : level.players()) {
                if (!player.isAlive() || player.isSpectator() || !array.covers(player.position())) continue;
                if (player.getHealth() < player.getMaxHealth()) {
                    player.heal(Treasure.vaseEyeHeal(TreasureItem.quality(eye)));
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1, player.getZ(), 4, 0.4, 0.6, 0.4, 0);
                }
                for (MobEffectInstance effect : List.copyOf(player.getActiveEffects()))
                    if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) player.removeEffect(effect.getEffect());
            }
        }
    };
}
