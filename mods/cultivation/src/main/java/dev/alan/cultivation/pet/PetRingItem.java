package dev.alan.cultivation.pet;

import dev.alan.cultivation.beast.Beast;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tames weakened beasts from a distance, and holds back the last blow of whoever carries it in a hand. */
public final class PetRingItem extends Item {
    public PetRingItem(Properties properties) { super(properties); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(Pets.REACH));
        Vec3 wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        var seen = ProjectileUtil.getEntityHitResult(player, eye, wall, new AABB(eye, wall).inflate(1), e -> e instanceof Beast && e.isAlive(), eye.distanceToSqr(wall));
        if (seen != null && seen.getEntity() instanceof Beast beast) return Pets.tame(server, beast) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        server.sendOverlayMessage(Component.translatable("cultivation.pet.no_beast", Math.round(Pets.WEAK * 100)));
        return InteractionResult.FAIL;
    }

    /** Right in front the game asks for the creature first. */
    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Beast beast)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) Pets.tame(server, beast);
        return InteractionResult.SUCCESS;
    }
}
