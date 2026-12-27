package dev.alan.cultivation.garden;

import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.Nullable;

/** A seed, or a whole tree that was dug up: with {@link GardenContent#TREE} it grows back into what it was. */
public final class PlantItem extends Item {
    public final Plant plant;

    public PlantItem(Plant plant, Properties properties) {
        super(properties);
        this.plant = plant;
    }

    public static ItemStack packed(Plant plant, SpiritTree tree) {
        var stack = new ItemStack(GardenContent.PACKED.get(plant));
        stack.set(GardenContent.TREE, tree);
        return stack;
    }

    private static @Nullable SpiritTree tree(ItemStack stack) { return stack.get(GardenContent.TREE); }

    @Override public Component getName(ItemStack stack) {
        var tree = tree(stack);
        return tree == null ? super.getName(stack) : Component.translatable("cultivation.garden.packed", Garden.name(plant, tree.days()), Component.translatable(tree.stage().translationKey()));
    }

    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        var tree = tree(stack);
        if (tree != null && tree.stage() == PlantStage.ANCIENT) lines.accept(Component.translatable("cultivation.garden.days", tree.days()).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable(plant.floats() ? "cultivation.garden.how_water" : "cultivation.garden.how").withStyle(ChatFormatting.GRAY));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        // Those that float are put on the water by use, which looks for its surface.
        if (plant.floats()) return InteractionResult.PASS;
        return place(context);
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!plant.floats()) return super.use(level, player, hand);
        var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        return hit.getType() == HitResult.Type.MISS ? InteractionResult.PASS : place(new UseOnContext(player, hand, hit.withPosition(hit.getBlockPos().above())));
    }

    private InteractionResult place(UseOnContext context) {
        var place = new BlockPlaceContext(context);
        var level = context.getLevel();
        var pos = place.getClickedPos();
        var player = context.getPlayer();
        if (!place.canPlace() || player != null && !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) return InteractionResult.FAIL;
        if (!(player instanceof ServerPlayer server)) return (plant.floats() ? Garden.water(level, pos.below()) : level.getBlockState(pos.below()).is(GardenContent.SOIL)) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        Component problem = Garden.problem(server.level(), pos, plant);
        if (problem != null) {
            server.sendOverlayMessage(problem);
            return InteractionResult.FAIL;
        }
        var stack = context.getItemInHand();
        var tree = tree(stack);
        if (!Garden.plant(server.level(), pos, plant, tree != null ? tree : SpiritTree.of(PlantStage.SEED, level.getRandom().nextLong()), server.getUUID())) return InteractionResult.FAIL;
        level.playSound(null, pos, SoundEvents.AZALEA_PLACE, SoundSource.BLOCKS, 1, 0.9f);
        stack.consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }
}
