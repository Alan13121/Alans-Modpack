package dev.alan.atlas.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * One finger on one key. The system keeps sending presses for as long as a key is down; here they are all one press, however
 * long it takes. Whatever gets in between, like a screen, ends the press, and the key has to be let go of before it counts again.
 */
final class HeldKey {
    /** TAPPED is a press that began and ended between two ticks, ENDED one that lasted longer. */
    enum Change { NONE, BEGAN, TAPPED, ENDED }

    private final KeyMapping key;
    /** Ticks it has been down, 0 when it is not, or -1 when it only waits to be let go of. */
    private int held;
    private int lasted;

    HeldKey(KeyMapping key) { this.key = key; }

    /** To be asked once per tick. */
    Change tick(Minecraft client) {
        int presses = 0;
        while (key.consumeClick()) presses++;
        if (client.player == null || !client.player.isAlive() || client.gui.screen() != null) {
            // Nobody let go of it, so this is not the end of a tap.
            held = touched() ? -1 : 0;
            lasted = 0;
            return Change.NONE;
        }
        if (held < 0) {
            lasted = 0;
            if (!touched()) held = 0;
            return Change.NONE;
        }
        if (key.isDown()) {
            lasted = ++held;
            return held == 1 ? Change.BEGAN : Change.NONE;
        }
        if (held > 0) {
            held = 0;
            return Change.ENDED;
        }
        if (presses == 0) {
            lasted = 0;
            return Change.NONE;
        }
        lasted = 1;
        return Change.TAPPED;
    }

    /** How many ticks the press has taken so far, or took if it has just ended; otherwise 0. */
    int ticks() { return lasted; }

    /** Whether a finger is on it. Opening a screen makes the game forget that, and the next repeat would look like a new press. */
    private boolean touched() {
        var bound = KeyMappingHelper.getBoundKeyOf(key);
        return key.isDown() || bound.getType() == InputConstants.Type.KEYBOARD && !key.isUnbound() && InputConstants.isKeyDown(bound.getValue());
    }
}
