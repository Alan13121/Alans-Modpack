package dev.alan.cultivation.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;

/**
 * Closes a screen with the key that opened it. A key that is held keeps sending presses, so only a press that began
 * on the screen counts, and it closes on letting go: closing at once would let the next repeat open it again.
 */
final class CloseKey {
    private final KeyMapping key;
    /** Whether the key is down, which it still is when it has just opened the screen. */
    private boolean down;
    private boolean closing;

    CloseKey(KeyMapping key) {
        this.key = key;
        down = key.isDown();
    }

    /** Whether the press belongs to this key and is dealt with. */
    boolean pressed(KeyEvent event) {
        if (!key.matches(event)) return false;
        if (!down) closing = true;
        down = true;
        return true;
    }

    /** Whether the screen should close now. */
    boolean released(KeyEvent event) {
        if (!key.matches(event)) return false;
        down = false;
        return closing;
    }
}
