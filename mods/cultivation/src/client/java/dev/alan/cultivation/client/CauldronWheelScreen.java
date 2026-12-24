package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.alchemy.CauldronSkill;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.PillArts;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Instant refinements and cauldron skills of the pill path. */
public final class CauldronWheelScreen extends ListWheelScreen<CauldronSkill> {
    public CauldronWheelScreen(Player player) { super(CauldronSkill.all(ElementStore.nativeCauldron(player))); }

    @Override Component name(CauldronSkill skill) { return Component.translatable(skill.translationKey()); }
    @Override Component description(CauldronSkill skill) { return Component.translatable(skill.translationKey() + ".desc"); }
    @Override int color(CauldronSkill skill) { return skill.color(); }
    @Override boolean usable(CauldronSkill skill) { return true; }
    @Override CauldronSkill current() { return PillArts.selected(minecraft.player); }
    @Override void choose(CauldronSkill skill) { ClientPlayNetworking.send(new CultivationPayloads.SelectSkill(skill)); }
}
