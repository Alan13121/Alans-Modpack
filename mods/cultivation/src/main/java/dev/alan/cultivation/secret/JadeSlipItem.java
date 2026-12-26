package dev.alan.cultivation.secret;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.Grade;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.demon.Avatar;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** What an elder left in a cave: half of a realm's cultivation, and a few words. */
public final class JadeSlipItem extends Item {
    /** How many different last words there are. */
    public static final int MESSAGES = 10;

    public JadeSlipItem(Item.Properties properties) { super(properties); }

    static ItemStack stack(int message) {
        var stack = new ItemStack(SecretContent.JADE_SLIP);
        stack.set(SecretContent.MESSAGE, message);
        return stack;
    }

    @Override public InteractionResult use(Level level, Player user, InteractionHand hand) {
        if (!(user instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        var stack = player.getItemInHand(hand);
        Component learned = learn(player);
        if (learned == null) return InteractionResult.FAIL;
        player.sendSystemMessage(Component.translatable("cultivation.slip.words", Component.translatable("cultivation.slip.message." + message(stack))).withStyle(ChatFormatting.AQUA));
        player.sendSystemMessage(learned.copy().withStyle(ChatFormatting.GOLD));
        player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.5, player.getZ(), 60, 0.5, 0.6, 0.5, 0.6);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 0.8f);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    private static int message(ItemStack stack) { return Math.floorMod(stack.getOrDefault(SecretContent.MESSAGE, 0), MESSAGES); }

    /** What it did, or null when it would be wasted; the player has been told why then. */
    private static @org.jspecify.annotations.Nullable Component learn(ServerPlayer player) {
        var path = Cultivations.path(player);
        PathProgress before = Cultivations.progress(player);
        if (path == null) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_path"));
            return null;
        }
        if (path == CultivationMod.PILL) {
            int grade = before.realm() + 1;
            var record = AlchemyContent.record(player);
            var unknown = Arrays.stream(Pill.values()).filter(p -> !record.hasBrewed(p, grade)).toList();
            if (!unknown.isEmpty()) {
                var pill = unknown.get(player.getRandom().nextInt(unknown.size()));
                AlchemyContent.update(player, r -> r.brew(pill, grade));
                Cultivations.practise(player, 1, 0);
                return Component.translatable("cultivation.slip.pill", Grade.name(grade), Component.translatable(pill.translationKey()));
            }
        } else {
            // The avatar learns twice as fast by itself.
            int gain = before.realm(path.realms()).need() / (Avatar.active(player) ? 4 : 2);
            Cultivations.practise(player, gain, 0);
            int learned = Cultivations.progress(player).cultivation() - before.cultivation();
            if (learned > 0) return Component.translatable("cultivation.slip.learned", learned);
        }
        player.sendOverlayMessage(Component.translatable("cultivation.slip.nothing"));
        return null;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        lines.accept(Component.translatable("cultivation.slip.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
