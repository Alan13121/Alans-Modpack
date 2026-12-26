package dev.alan.cultivation.secret;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.CultivationMod;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** Every secret realm there is, saved with the world. Plots are handed out in order and never taken back. */
final class RealmStore extends SavedData {
    private static final Codec<RealmStore> CODEC = RecordCodecBuilder.create(i -> i.group(SecretRealm.CODEC.listOf().fieldOf("realms").forGetter(s -> List.copyOf(s.realms.values())),
        RealmRewards.Owed.CODEC.listOf().optionalFieldOf("owed", List.of()).forGetter(RealmStore::owed)).apply(i, RealmStore::new));
    private static final SavedDataType<RealmStore> TYPE = new SavedDataType<>(CultivationMod.id("secret_realms"), () -> new RealmStore(List.of(), List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final TreeMap<Integer, SecretRealm> realms = new TreeMap<>();

    private final List<RealmRewards.Owed> owed;

    private RealmStore(List<SecretRealm> realms, List<RealmRewards.Owed> owed) {
        for (SecretRealm realm : realms) this.realms.put(realm.index(), realm);
        this.owed = new ArrayList<>(owed);
    }

    static RealmStore get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    @Nullable SecretRealm realm(int index) { return realms.get(index); }
    List<RealmRewards.Owed> owed() { return List.copyOf(owed); }

    void owe(RealmRewards.Owed reward) {
        owed.add(reward);
        setDirty();
    }

    void settle(RealmRewards.Owed reward) {
        owed.remove(reward);
        setDirty();
    }

    int next() { return realms.isEmpty() ? 0 : realms.lastKey() + 1; }

    SecretRealm put(SecretRealm realm) {
        realms.put(realm.index(), realm);
        setDirty();
        return realm;
    }
}
