package dev.alan.cultivation.soul;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.demon.DemonArts;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The tool of a soul cultivator. It takes on the rank of whoever carries it; the souls live in the player. */
public final class SoulBannerItem extends Item {
    /** Set by the client: shows what is in the banner. */
    public static Runnable open = () -> {};

    public SoulBannerItem(Properties properties) { super(properties); }

    public static int rank(ItemStack stack) { return stack.getOrDefault(SoulContent.RANK, 0); }

    @Override public Component getName(ItemStack stack) { return Component.translatable("item.cultivation.soul_banner." + rank(stack)); }

    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof ServerPlayer player) || Cultivations.path(player) != CultivationMod.SOUL && !DemonArts.is(player)) return;
        int realm = Cultivations.progress(player).realm();
        if (rank(stack) != realm) stack.set(SoulContent.RANK, Math.clamp(realm, 0, 4));
    }

    /** With a soul in the body: its skill. Otherwise a look inside. */
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (DemonArts.is(player)) {
            if (player instanceof ServerPlayer server && !ShapeshiftLink.transformed(server)) SoulArts.INSTANCE.use(server, SoulArts.WAVE);
            return InteractionResult.SUCCESS;
        }
        if (Cultivations.path(player) != CultivationMod.SOUL) {
            if (player instanceof ServerPlayer server) server.sendOverlayMessage(Component.translatable("cultivation.message.not_soul"));
            return InteractionResult.FAIL;
        }
        if (SoulArts.on(player, SoulArts.POSSESS) && !ShapeshiftLink.transformed(player)) {
            if (player instanceof ServerPlayer server) SoulArts.hostSkill(server);
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) open.run();
        return InteractionResult.SUCCESS;
    }
}
