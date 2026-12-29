package dev.alan.combat.boss;

import dev.alan.combat.CombatMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds nothing: it only lets others find the altars of a chunk without looking at every block. */
public final class FormAltarBlockEntity extends BlockEntity {
    public FormAltarBlockEntity(BlockPos pos, BlockState state) { super(CombatMod.FORM_ALTAR_ENTITY, pos, state); }
}
