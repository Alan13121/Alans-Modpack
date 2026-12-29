package dev.alan.atlas.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.atlas.AtlasMod;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** One key for two things: a tap opens the large map, holding it the quick menu. */
public final class MapKey {
    /** Ticks after which it is no tap any more. */
    private static final int HOLD = 8;
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(AtlasMod.id("main"));
    public static final KeyMapping KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.atlas.map", InputConstants.Type.KEYBOARD, InputConstants.KEY_GRAVE, CATEGORY));
    private static final HeldKey HELD = new HeldKey(KEY);
    private MapKey() {}

    /** Has to be called once, so that the key is there before the options are read. */
    static void register() {}

    static void tick(Minecraft client) {
        var change = HELD.tick(client);
        if (client.gui.screen() != null || MapSession.current() == null) return;
        if (change == HeldKey.Change.TAPPED || change == HeldKey.Change.ENDED && HELD.ticks() < HOLD) client.gui.setScreen(new BigMapScreen());
        else if (change == HeldKey.Change.NONE && HELD.ticks() == HOLD) client.gui.setScreen(new QuickMenuScreen());
    }
}
