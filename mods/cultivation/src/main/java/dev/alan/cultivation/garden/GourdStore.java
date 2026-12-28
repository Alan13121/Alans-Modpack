package dev.alan.cultivation.garden;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.CultivationMod;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** The creatures inside of all gourds, saved with the world. A gourd itself only has the number of its creature: however often it is copied, there is one creature behind it, and it comes out once. */
final class GourdStore extends SavedData {
    private record Entry(UUID ticket, CompoundTag creature) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("ticket").forGetter(Entry::ticket), CompoundTag.CODEC.fieldOf("creature").forGetter(Entry::creature)).apply(i, Entry::new));
    }

    private static final Codec<GourdStore> CODEC = Entry.CODEC.listOf().xmap(GourdStore::new, s -> s.creatures.entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue())).toList());
    private static final SavedDataType<GourdStore> TYPE = new SavedDataType<>(CultivationMod.id("gourds"), () -> new GourdStore(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final Map<UUID, CompoundTag> creatures = new LinkedHashMap<>();

    private GourdStore(List<Entry> entries) { for (Entry entry : entries) creatures.put(entry.ticket, entry.creature); }
    static GourdStore get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    UUID put(CompoundTag creature) {
        UUID ticket = UUID.randomUUID();
        creatures.put(ticket, creature);
        setDirty();
        return ticket;
    }

    @Nullable CompoundTag get(UUID ticket) { return creatures.get(ticket); }
    void remove(UUID ticket) { if (creatures.remove(ticket) != null) setDirty(); }
}
