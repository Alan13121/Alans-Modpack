package dev.alan.cultivation.garden;

import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.InnerCoreItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** What makes a plant grow faster than time does. */
public final class Feeding {
    private static final int MINUTE = 1200;
    /** Growth one pouring of the jade vase gives. */
    public static final long VASE = MINUTE;
    private Feeding() {}

    /** Growth a stone is worth, in ticks. Immortal stones are too rare to be buried by accident: none. */
    public static long worth(SpiritStone stone) {
        return MINUTE * switch (stone) {
            case LOW -> 5L;
            case MID -> 15L;
            case HIGH -> 45L;
            case SUPREME -> 120L;
            case IMMORTAL -> 0L;
        };
    }

    /** Stages a core lifts a plant: two when they share their element, whatever its grade. */
    public static int stages(boolean same) { return same ? 2 : 1; }

    static boolean isFood(ItemStack stack) { return stack.is(BeastContent.CORE) || ArrayContent.stone(stack) != null; }

    static void feed(ServerPlayer player, SpiritRootBlockEntity root, ItemStack stack) {
        var stone = ArrayContent.stone(stack);
        if (root.growth().stage() == PlantStage.ANCIENT) {
            player.sendOverlayMessage(Component.translatable("cultivation.garden.fed_enough", root.name()));
            return;
        }
        if (stone == SpiritStone.IMMORTAL) {
            player.sendOverlayMessage(Component.translatable("cultivation.garden.too_precious"));
            return;
        }
        if (stone != null) root.give(worth(stone));
        else {
            var stage = root.growth().stage();
            for (int i = stages(InnerCoreItem.element(stack) == root.plant().element); i > 0; i--) stage = stage.next();
            root.reach(stage);
        }
        stack.consume(1, player);
        root.showGrowth();
        var pos = root.getBlockPos();
        player.level().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 1.3f);
        player.level().sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 30, 0.4, 0.4, 0.4, 0.5);
        player.sendOverlayMessage(root.status());
    }
}
