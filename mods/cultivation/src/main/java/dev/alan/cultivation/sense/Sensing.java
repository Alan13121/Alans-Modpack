package dev.alan.cultivation.sense;

import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.alchemy.CauldronSpirit;
import dev.alan.cultivation.alchemy.HerbBlock;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.garden.SpiritRootBlock;
import dev.alan.cultivation.soul.SoulEntity;
import dev.alan.cultivation.spell.TreeSpirit;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** What things are to the spirit sense. The same for both sides. */
public final class Sensing {
    private Sensing() {}

    /** Null for what it says nothing about: lifeless figures, everybody's summons, and players who hide. */
    public static @Nullable SenseKind of(Entity entity) {
        if (entity instanceof ItemEntity) return SenseKind.ITEM;
        if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isSpectator() || living instanceof ArmorStand || living instanceof Mannequin
            || living instanceof SoulEntity || living instanceof TreeSpirit || living instanceof CauldronSpirit) return null;
        if (living instanceof Player player) {
            // Who hides from sight stays hidden, and who looks like something else is taken for it: to say nothing would give them away.
            if (player.isInvisible()) return null;
            var form = ShapeshiftLink.form(player);
            return form != null && form.getCategory() == MobCategory.MONSTER ? SenseKind.ENEMY : SenseKind.CREATURE;
        }
        boolean calm = living instanceof NeutralMob && !(living instanceof Mob mob && mob.isAggressive());
        return living instanceof Enemy && !calm && !Targets.isSpared(living) && !(living instanceof OwnableEntity pet && pet.getOwnerReference() != null) ? SenseKind.ENEMY : SenseKind.CREATURE;
    }

    /** The name everybody sees: that of the form for somebody who has taken one. */
    public static Component name(Entity entity) {
        var form = entity instanceof Player player ? ShapeshiftLink.form(player) : null;
        return form == null ? entity.getDisplayName() : form.getDescription();
    }

    public static @Nullable SenseKind of(BlockState state) {
        if (state.is(ConventionalBlockTags.CHESTS) || state.is(ConventionalBlockTags.BARRELS)) return SenseKind.CHEST;
        if (state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE) || state.is(Blocks.ANCIENT_DEBRIS) || ArrayContent.ORES.contains(state.getBlock())) return SenseKind.ORE;
        return state.getBlock() instanceof SpiritRootBlock || state.getBlock() instanceof HerbBlock ? SenseKind.PLANT : null;
    }
}
