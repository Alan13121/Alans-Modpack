package dev.alan.cultivation.garden;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.alchemy.CauldronSpirit;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.pet.SpiritPet;
import dev.alan.cultivation.soul.SoulEntity;
import dev.alan.cultivation.spell.TreeSpirit;
import dev.alan.cultivation.talisman.Charms;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A gourd in the hand. The red one breathes fire and the blue one water for as long as the button is held; the purple one takes in a creature and lets it out again. */
public final class GourdItem extends Item {
    /** What a gourd has inside. @param ticket its number in the {@link GourdStore}, @param name only for show */
    public record Caught(UUID ticket, Component name) {
        public static final Codec<Caught> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("ticket").forGetter(Caught::ticket), ComponentSerialization.CODEC.fieldOf("name").forGetter(Caught::name)).apply(i, Caught::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Caught> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Caught::ticket, ComponentSerialization.STREAM_CODEC, Caught::name, Caught::new);
    }

    private static final int FULL = Gourd.FULL;
    /** Ticks between two bursts, what each takes, and the ticks in which one part comes back. */
    private static final int BURST = 4, DRAIN = 3, REFILL = 4;
    public static final float FIRE = 5, WATER = 2;
    private static final int RANGE = 9;
    /** Half the width of the cone, as a cosine. */
    private static final double CONE = Math.cos(Math.toRadians(24));

    public final Gourd gourd;

    public GourdItem(Gourd gourd, Properties properties) {
        super(properties);
        this.gourd = gourd;
    }

    public static int fill(ItemStack stack) { return stack.getOrDefault(GardenContent.FILL, FULL); }
    private static @Nullable Caught caught(ItemStack stack) { return stack.get(GardenContent.CAUGHT); }

    @Override public Component getName(ItemStack stack) {
        var caught = caught(stack);
        return caught == null ? super.getName(stack) : Component.translatable("cultivation.gourd.holding", super.getName(stack), caught.name());
    }

    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("cultivation.gourd.how." + (gourd != Gourd.CATCHING ? gourd.key() : caught(stack) == null ? "catch" : "release")).withStyle(ChatFormatting.GRAY));
    }

    @Override public boolean isFoil(ItemStack stack) { return super.isFoil(stack) || caught(stack) != null; }
    @Override public boolean isBarVisible(ItemStack stack) { return fill(stack) < FULL; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * fill(stack) / FULL); }
    @Override public int getBarColor(ItemStack stack) { return gourd == Gourd.FIRE ? 0xFF7A3C : 0x5AB4FF; }
    /** It is still the same gourd when it runs low: the hand stays where it is. */
    @Override public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack before, ItemStack after) { return false; }

    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (gourd == Gourd.CATCHING || level.getGameTime() % REFILL != 0 || fill(stack) >= FULL) return;
        if (owner instanceof LivingEntity living && living.isUsingItem() && living.getUseItem() == stack) return;
        stack.set(GardenContent.FILL, fill(stack) + 1);
    }

    // --- fire and water

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (gourd == Gourd.CATCHING) return caught(player.getItemInHand(hand)) == null ? InteractionResult.PASS : release(player, hand, null);
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return gourd == Gourd.CATCHING ? 0 : 72000; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return gourd == Gourd.CATCHING ? ItemUseAnimation.NONE : ItemUseAnimation.BOW; }

    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (!(user instanceof ServerPlayer player) || gourd == Gourd.CATCHING) return;
        spray(player, (72000 - left) % BURST == 0);
        if ((72000 - left) % BURST != 0) return;
        burst(player, Gourd.power(fill(stack)));
        stack.set(GardenContent.FILL, Math.max(0, fill(stack) - DRAIN));
    }

    private void spray(ServerPlayer player, boolean loud) {
        var level = player.level();
        var random = level.getRandom();
        Vec3 look = player.getLookAngle(), from = player.getEyePosition().add(0, -0.3, 0).add(look.scale(0.8));
        ParticleOptions drop = gourd == Gourd.FIRE ? ParticleTypes.FLAME : new DustParticleOptions(0x5AB4FF, 1.3f);
        for (int i = 0; i < 9; i++) {
            Vec3 way = look.add(random.nextGaussian() * 0.16, random.nextGaussian() * 0.16, random.nextGaussian() * 0.16).normalize();
            if (gourd == Gourd.FIRE) level.sendParticles(drop, from.x, from.y, from.z, 0, way.x, way.y, way.z, 0.55 + random.nextDouble() * 0.2);
            else {
                Vec3 at = from.add(way.scale(random.nextDouble() * RANGE));
                level.sendParticles(drop, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0);
                level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 2, 0.15, 0.1, 0.15, 0.1);
            }
        }
        if (loud) level.playSound(null, player.getX(), player.getY(), player.getZ(), gourd == Gourd.FIRE ? SoundEvents.BLAZE_SHOOT : SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.35f, gourd == Gourd.FIRE ? 1.5f : 1.3f);
    }

    /** Whatever is in front of the player and in plain sight. Only creatures: nothing is set on fire that somebody has built, and nothing washed away. */
    private void burst(ServerPlayer player, float power) {
        var level = player.level();
        Vec3 eye = player.getEyePosition();
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE), e -> e != player && e.isAlive())) {
            if (!inFront(level, player, living.getBoundingBox().getCenter(), living.getBbWidth())) continue;
            if (gourd == Gourd.WATER) living.clearFire();
            if (!Targets.isEnemy(player, living)) continue;
            living.damageCooldownTime = 0;
            // Whatever burns or fears the rain gets three times as much from water.
            float damage = gourd == Gourd.FIRE ? FIRE : living.fireImmune() || living.isSensitiveToWater() ? WATER * 3 : WATER;
            living.hurtServer(level, level.damageSources().indirectMagic(player, player), damage * power);
            if (gourd == Gourd.FIRE) living.igniteForSeconds(4);
            else {
                Vec3 push = player.getLookAngle().multiply(1, 0, 1).normalize().scale(0.45 * power * (1 - living.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)));
                living.push(push.x, 0.06, push.z);
                living.syncVelocity = true;
            }
        }
        if (gourd != Gourd.WATER) return;
        player.clearFire();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(eye).offset(-RANGE, -RANGE, -RANGE), BlockPos.containing(eye).offset(RANGE, RANGE, RANGE)))
            if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock && inFront(level, player, Vec3.atCenterOf(pos), 1)) level.removeBlock(pos, false);
    }

    private static boolean inFront(ServerLevel level, ServerPlayer player, Vec3 goal, double wide) {
        Vec3 way = goal.subtract(player.getEyePosition());
        double far = way.length();
        return far <= RANGE && (far < 1 + wide || way.scale(1 / far).dot(player.getLookAngle()) >= CONE)
            && level.clip(new ClipContext(player.getEyePosition(), goal, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    // --- catching

    /** Why this creature cannot be taken in, or null. */
    public static @Nullable String refuses(LivingEntity target) {
        if (!(target instanceof Mob mob)) return "cultivation.gourd.no.other";
        if (Arrays.boss(mob) || formKing(mob)) return "cultivation.gourd.no.boss";
        if (mob instanceof SpiritPet || mob instanceof SoulEntity || mob instanceof TreeSpirit || mob instanceof CauldronSpirit || Charms.charmed(mob) || mob instanceof OwnableEntity pet && pet.getOwnerReference() != null) return "cultivation.gourd.no.owned";
        if (mob instanceof Beast) return "cultivation.gourd.no.beast";
        if (Targets.isSpared(mob)) return "cultivation.gourd.no.city";
        return mob.getType().canSerialize() ? null : "cultivation.gourd.no.other";
    }

    /** The Form King fights in the body of an ordinary creature. Only the mark that the combat mod saves with it tells; that mod need not be there. */
    private static boolean formKing(Mob mob) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        mob.saveWithoutId(output);
        return output.buildResult().getCompoundOrEmpty(AttachmentTarget.NBT_ATTACHMENT_KEY).contains("combat:boss");
    }

    @Override public InteractionResult interactLivingEntity(ItemStack held, Player player, LivingEntity target, InteractionHand hand) {
        if (gourd != Gourd.CATCHING || !target.isAlive()) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        // In creative mode the game passes a copy.
        var stack = player.getItemInHand(hand);
        String why = caught(stack) != null ? "cultivation.gourd.no.full" : refuses(target);
        if (why != null || !(target instanceof Mob mob)) {
            server.sendOverlayMessage(Component.translatable(why));
            return InteractionResult.FAIL;
        }
        var level = server.level();
        // Each of them is saved alone.
        mob.ejectPassengers();
        mob.stopRiding();
        mob.dropLeash();
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        if (!mob.save(output)) {
            server.sendOverlayMessage(Component.translatable("cultivation.gourd.no.other"));
            return InteractionResult.FAIL;
        }
        Component name = mob.getDisplayName().copy().withStyle(ChatFormatting.WHITE);
        Vec3 from = mob.getBoundingBox().getCenter(), way = server.getEyePosition().add(0, -0.4, 0).subtract(from);
        stack.set(GardenContent.CAUGHT, new Caught(GourdStore.get(level.getServer()).put(output.buildResult()), Component.literal(name.getString())));
        mob.discard();
        for (int i = 0; i < 24; i++) level.sendParticles(new DustParticleOptions(0xB26AF0, 1.5f * (1 - i / 30f)), from.x + way.x * i / 24, from.y + way.y * i / 24, from.z + way.z * i / 24, 3, 0.15, 0.15, 0.15, 0);
        level.playSound(null, server.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.6f);
        server.sendOverlayMessage(Component.translatable("cultivation.gourd.caught", name));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (gourd != Gourd.CATCHING || context.getPlayer() == null || caught(context.getItemInHand()) == null) return InteractionResult.PASS;
        return release(context.getPlayer(), context.getHand(), context.getClickedPos().relative(context.getClickedFace()));
    }

    /** @param where the block it should stand in, or null for the ground ahead */
    private static InteractionResult release(Player player, InteractionHand hand, @Nullable BlockPos where) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        var stack = player.getItemInHand(hand);
        var caught = caught(stack);
        var level = server.level();
        var store = GourdStore.get(level.getServer());
        CompoundTag creature = caught == null ? null : store.get(caught.ticket());
        if (creature == null) {
            // The creature has been let out of another copy of this gourd.
            stack.remove(GardenContent.CAUGHT);
            server.sendOverlayMessage(Component.translatable("cultivation.gourd.empty"));
            return InteractionResult.FAIL;
        }
        Vec3 spot = where != null ? Vec3.atBottomCenterOf(where) : server.position().add(server.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5));
        Entity entity = EntityType.loadEntityRecursive(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), creature), level, EntitySpawnReason.BUCKET, e -> e);
        if (entity == null) {
            server.sendOverlayMessage(Component.translatable("cultivation.gourd.empty"));
            return InteractionResult.FAIL;
        }
        entity.snapTo(spot.x, spot.y, spot.z, player.getYRot() + 180, 0);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.resetFallDistance();
        String why = level.getDifficulty() == Difficulty.PEACEFUL && !entity.getType().isAllowedInPeaceful() ? "cultivation.gourd.peaceful" : !level.noCollision(entity) ? "cultivation.gourd.no_room" : null;
        if (why == null && !level.addFreshEntity(entity)) why = "cultivation.gourd.no_room";
        if (why != null) {
            server.sendOverlayMessage(Component.translatable(why));
            return InteractionResult.FAIL;
        }
        store.remove(caught.ticket());
        stack.remove(GardenContent.CAUGHT);
        level.sendParticles(ParticleTypes.POOF, spot.x, spot.y + entity.getBbHeight() / 2, spot.z, 24, 0.4, 0.5, 0.4, 0.05);
        level.playSound(null, entity.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.4f);
        return InteractionResult.SUCCESS_SERVER;
    }
}
