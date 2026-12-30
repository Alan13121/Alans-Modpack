package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.client.mixin.ItemStackRenderStateAccessor;
import dev.alan.cultivation.sword.Growth;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The shapes of the native sword, one for each stage, and its scabbard. Their pictures have two layers: the first is grey and takes the colour of the material, the second keeps its own.
 * Without the pictures, or for a sword of an unknown material, the sword looks like the item it is.
 */
final class SwordLook {
    private static final Identifier SCABBARD = CultivationMod.id("native_sword_scabbard"), NOWHERE = CultivationMod.id("no_such_model");
    private static final Identifier[] SHAPES = new Identifier[Growth.LAST_STAGE + 1];
    private static final Map<Item, Integer> COLORS = Map.of(Items.WOODEN_SWORD, 0xFFC09A72, Items.STONE_SWORD, 0xFF929CA0, Items.COPPER_SWORD, 0xFFC08A5C, Items.IRON_SWORD, 0xFFDCE4EA,
        Items.GOLDEN_SWORD, 0xFFE0BC6C, Items.DIAMOND_SWORD, 0xFF98DEDC, Items.NETHERITE_SWORD, 0xFF6E6674);
    static { for (int i = 0; i < SHAPES.length; i++) SHAPES[i] = CultivationMod.id("native_sword_" + i); }
    private SwordLook() {}

    private static boolean drawn(Identifier model) {
        var models = Minecraft.getInstance().getModelManager();
        return models.getItemModel(model) != models.getItemModel(NOWHERE);
    }

    /** @return whether there is a shape for it; otherwise nothing has changed */
    static boolean shape(ItemModelResolver items, ItemStackRenderState state, ItemStack sword, int stage, int core, Entity holder) { return draw(items, state, SHAPES[stage], sword, core, holder, sword.hasFoil()); }

    /** The scabbard of this sword. The mouth lies where the guard of the sword is. */
    static boolean scabbard(ItemModelResolver items, ItemStackRenderState state, ItemStack sword, Entity holder) { return draw(items, state, SCABBARD, sword, 0xFFFFFFFF, holder, false); }

    private static boolean draw(ItemModelResolver items, ItemStackRenderState state, Identifier model, ItemStack sword, int core, Entity holder, boolean foil) {
        Integer color = COLORS.get(sword.getItem());
        if (color == null || !drawn(model)) return false;
        var picture = new ItemStack(sword.getItem());
        picture.set(DataComponents.ITEM_MODEL, model);
        if (foil) picture.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        // NONE keeps the plain sprite: hilt at the lower left, tip at the upper right.
        items.updateForNonLiving(state, picture, ItemDisplayContext.NONE, holder);
        tint(state, ARGB.multiply(color, core), core);
        return true;
    }

    /** Pictures of items ask for the colour with the number of their layer. */
    static void tint(ItemStackRenderState item, int first, int second) {
        var layers = (ItemStackRenderStateAccessor) item;
        for (int i = 0; i < layers.cultivation$count(); i++) {
            var tints = layers.cultivation$layers()[i].tintLayers();
            if (tints.isEmpty()) tints.add(first);
            if (tints.size() < 2) tints.add(second);
        }
    }
}
