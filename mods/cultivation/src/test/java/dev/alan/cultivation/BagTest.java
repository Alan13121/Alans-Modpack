package dev.alan.cultivation;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.bag.BagMenu;
import dev.alan.cultivation.bag.BagTier;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class BagTest {
    @Test void everyGradeHoldsMoreInWholeRows() {
        int before = 0;
        for (BagTier tier : BagTier.values()) {
            assertTrue(tier.size > before && tier.size % BagMenu.COLUMNS == 0);
            // The smallest window the game scales for is 240 high.
            assertTrue(BagMenu.height(tier) <= 240);
            before = tier.size;
        }
        assertEquals(BagTier.MAX_SIZE, before);
    }

    @Test void upgradesKeepTheBagAndUseItsSpiritStone() throws Exception {
        for (int i = 1; i < BagTier.values().length; i++) {
            BagTier tier = BagTier.values()[i];
            try (var in = new InputStreamReader(getClass().getResourceAsStream("/data/cultivation/recipe/" + tier.key() + ".json"), StandardCharsets.UTF_8)) {
                var recipe = JsonParser.parseReader(in).getAsJsonObject();
                assertEquals("minecraft:crafting_transmute", recipe.get("type").getAsString());
                assertEquals("cultivation:" + BagTier.values()[i - 1].key(), recipe.get("input").getAsString());
                assertEquals("cultivation:" + SpiritStone.values()[i].key, recipe.get("material").getAsString());
            }
        }
    }
}
