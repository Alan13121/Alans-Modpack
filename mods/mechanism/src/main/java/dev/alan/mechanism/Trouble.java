package dev.alan.mechanism;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Why a puppet cannot do what it was told. */
enum Trouble {
    NONE, FULL, NO_DEPOT, NO_FROM, NO_WAY, PACK_FULL, UNLOADED, ELSEWHERE, NO_STONE, TOO_HARD, NO_TREE, NO_OWNER, NO_PLAN, MISSING, BLOCKED, NO_HOLD;

    /** @param count of what is left, where that says something */
    Component text(int count) { return Component.translatable("mechanism.trouble." + name().toLowerCase(Locale.ROOT), count); }
}
