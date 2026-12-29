package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** All mechanisms of a world and the sequences that are running. */
public final class MechanismStore extends SavedData {
    /** @param key the switch it belongs to */
    record Running(UUID key, ResourceKey<Level> dimension, Sequence.Run run) {
        static final Codec<Running> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("key").forGetter(Running::key),
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Running::dimension), Sequence.Run.CODEC.fieldOf("run").forGetter(Running::run)).apply(i, Running::new));
    }

    private static final Codec<MechanismStore> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.optionalFieldOf("next", 1).forGetter(store -> store.next),
        Mechanism.CODEC.listOf().optionalFieldOf("mechanisms", List.of()).forGetter(store -> new ArrayList<>(store.all.values())),
        Running.CODEC.listOf().optionalFieldOf("running", List.of()).forGetter(store -> new ArrayList<>(store.running.values()))
    ).apply(i, MechanismStore::new));
    private static final SavedDataType<MechanismStore> TYPE = new SavedDataType<>(MechanismsMod.id("mechanisms"), () -> new MechanismStore(1, List.of(), List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private int next;
    private final Map<Integer, Mechanism> all = new LinkedHashMap<>();
    private final Map<UUID, Running> running = new LinkedHashMap<>();

    private MechanismStore(int next, List<Mechanism> all, List<Running> running) {
        this.next = next;
        for (Mechanism mechanism : all) this.all.put(mechanism.id(), mechanism);
        for (Running one : running) this.running.put(one.key, one);
    }

    public static MechanismStore get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    public Collection<Mechanism> all() { return all.values(); }
    public List<Mechanism> in(ResourceKey<Level> dimension) {
        var some = new ArrayList<Mechanism>();
        for (Mechanism mechanism : all.values()) if (mechanism.dimension() == dimension) some.add(mechanism);
        return some;
    }
    public @Nullable Mechanism get(int id) { return all.get(id); }

    int nextId() { return next; }
    void put(Mechanism mechanism) {
        next = Math.max(next, mechanism.id() + 1);
        all.put(mechanism.id(), mechanism);
        setDirty();
    }
    void remove(int id) { if (all.remove(id) != null) setDirty(); }

    List<Running> running() { return List.copyOf(running.values()); }
    @Nullable Running running(UUID key) { return running.get(key); }
    void run(Running one) {
        running.put(one.key, one);
        setDirty();
    }
    void stop(UUID key) { if (running.remove(key) != null) setDirty(); }
}
