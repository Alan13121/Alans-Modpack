package dev.alan.cultivation.client;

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
    private int lasted, repeats;
    private boolean cut;

    HeldKey(KeyMapping key) { this.key = key; }

    /** To be asked once per tick. */
    Change tick(Minecraft client) {
        int presses = 0;
        while (key.consumeClick()) presses++;
        repeats = 0;
        cut = false;
        if (client.player == null || !client.player.isAlive() || client.gui.screen() != null) {
            cut = held > 0;
            held = touched() ? -1 : 0;
            lasted = 0;
            return cut ? Change.ENDED : Change.NONE;
        }
        if (held < 0) {
            lasted = 0;
            if (!touched()) held = 0;
            return Change.NONE;
        }
        if (key.isDown()) {
            lasted = ++held;
            repeats = held == 1 ? Math.max(0, presses - 1) : presses;
            return held == 1 ? Change.BEGAN : Change.NONE;
        }
        if (held > 0) {
            held = 0;
            repeats = presses;
            return Change.ENDED;
        }
        if (presses == 0) {
            lasted = 0;
            return Change.NONE;
        }
        lasted = 1;
        repeats = presses - 1;
        return Change.TAPPED;
    }

    /** For keys that do one thing per press. */
    boolean pressed(Minecraft client) {
        Change change = tick(client);
        return change == Change.BEGAN || change == Change.TAPPED;
    }

    /** Presses since the last tick that did not begin anything: for moves that go on while the key is held. */
    int repeats() { return repeats; }

    /** How many ticks the press has taken so far, or took if it has just ended; otherwise 0. */
    int ticks() { return lasted; }

    /** Whether the press that has just ended was cut short by a screen or by death, and not let go of. */
    boolean cut() { return cut; }

    /** Whether a finger is on it. Opening a screen makes the game forget that, and the next repeat would look like a new press. */
    private boolean touched() {
        var bound = KeyMappingHelper.getBoundKeyOf(key);
        return key.isDown() || bound.getType() == InputConstants.Type.KEYBOARD && !key.isUnbound() && InputConstants.isKeyDown(bound.getValue());
    }
}
