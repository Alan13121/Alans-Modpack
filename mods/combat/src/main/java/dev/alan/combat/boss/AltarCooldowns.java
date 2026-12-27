package dev.alan.combat.boss;

import com.mojang.serialization.Codec;
import dev.alan.combat.CombatMod;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Until which game time each form altar rests after a win; saved with the world. */
final class AltarCooldowns extends SavedData {
    private static final Codec<AltarCooldowns> CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG).xmap(AltarCooldowns::new, d -> d.until);
    private static final SavedDataType<AltarCooldowns> TYPE = new SavedDataType<>(
        CombatMod.id("altar_cooldowns"), () -> new AltarCooldowns(Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<String, Long> until;

    private AltarCooldowns(Map<String, Long> until) { this.until = new HashMap<>(until); }

    static AltarCooldowns get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    long until(String altar) { return until.getOrDefault(altar, 0L); }

    void rest(String altar, long now, long ticks) {
        until.values().removeIf(end -> end <= now);
        until.put(altar, now + ticks);
        setDirty();
    }

    void clear(String altar) {
        if (until.remove(altar) != null) setDirty();
    }
}
