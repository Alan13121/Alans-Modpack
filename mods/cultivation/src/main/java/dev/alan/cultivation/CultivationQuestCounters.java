package dev.alan.cultivation;

import dev.alan.cultivation.garden.GardenContent;
import dev.alan.cultivation.garden.GardenRecord;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.SwordArts;
import dev.alan.cultivation.sword.SwordIntent;
import dev.alan.cultivation.talisman.Combo;
import dev.alan.cultivation.talisman.TalismanBook;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.guide.api.QuestCounterPlugin;
import net.minecraft.server.level.ServerPlayer;

/** Running totals for the quest book; only loaded when it is installed. */
public final class CultivationQuestCounters implements QuestCounterPlugin {
    @Override public void register(Registry registry) {
        registry.add("ch7/sword_qi", player -> new Count(intent(player), SwordIntent.SWORD_QI.need));
        registry.add("ch7/sword_flight", player -> new Count(intent(player), SwordIntent.SWORD_FLIGHT.need));
        registry.add("ch7/sword_domain", player -> new Count(Cultivations.of(player).on(CultivationMod.SWORD.id()).mastery(), SwordIntent.SWORD_DOMAIN.need));
        registry.add("ch7/boundless_intent", player -> new Count(Cultivations.of(player).on(CultivationMod.SWORD.id()).mastery(), SwordArts.BOUNDLESS));
        registry.add("ch7/five_elements", player -> new Count(spells(player), Element.values().length));
        registry.add("ch7/full_tempering", player -> new Count(tempering(player), Tempering.FULL));
        registry.add("ch7/all_combos", player -> new Count(player.getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY).combos().size(), Combo.values().length));
        registry.add("ch7/full_almanac", player -> new Count(player.getAttachedOrElse(GardenContent.RECORD, GardenRecord.NONE).entries(), GardenRecord.ENTRIES));
        registry.add("ch7/five_pets", player -> new Count(Pets.kindsTamed(player), BeastKind.values().length));
    }

    /** Kept when the player walks another path. A demon's sword intent lives on its own path, and never opens the sword domain. */
    private static int intent(ServerPlayer player) {
        Path path = Cultivations.path(player) == CultivationMod.DEMON ? CultivationMod.DEMON : CultivationMod.SWORD;
        return Cultivations.of(player).on(path.id()).mastery();
    }

    private static int spells(ServerPlayer player) {
        int realm = Cultivations.of(player).on(CultivationMod.SPELL.id()).realm(), count = 0;
        for (Element element : Element.values()) if (Spell.of(element, null).learned(SpellArts.book(player), realm)) count++;
        return count;
    }

    private static int tempering(ServerPlayer player) {
        int best = 0;
        for (Element element : Element.values()) best = Math.max(best, BodyArts.tempering(player).points(element));
        return best;
    }
}
