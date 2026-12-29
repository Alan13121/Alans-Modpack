package dev.alan.atlas;

import com.mojang.serialization.Codec;
import dev.alan.atlas.map.Explored;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** What every player has found, saved with the world. */
final class PlaceStore extends SavedData {
    private static final Codec<PlaceStore> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Explored.CODEC).xmap(PlaceStore::new, s -> s.players);
    private static final SavedDataType<PlaceStore> TYPE = new SavedDataType<>(AtlasMod.id("places"), () -> new PlaceStore(Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final Map<UUID, Explored> players;

    private PlaceStore(Map<UUID, Explored> players) { this.players = new HashMap<>(players); }
    static PlaceStore get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    Explored of(UUID player) { return players.getOrDefault(player, Explored.NOTHING); }

    void change(UUID player, UnaryOperator<Explored> change) {
        Explored before = of(player), after = change.apply(before);
        if (after.equals(before)) return;
        players.put(player, after);
        setDirty();
    }
}
