package dev.alan.cultivation.grotto;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.CultivationMod;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** Who owns which plot, saved with the world. Plots are handed out in order and never taken back. */
public final class GrottoStore extends SavedData {
    private record Entry(UUID owner, Plot plot) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("owner").forGetter(Entry::owner),
            Plot.CODEC.fieldOf("plot").forGetter(Entry::plot)).apply(i, Entry::new));
    }

    private static final Codec<GrottoStore> CODEC = Entry.CODEC.listOf().xmap(GrottoStore::new, s -> s.plots.entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue())).toList());
    private static final SavedDataType<GrottoStore> TYPE = new SavedDataType<>(CultivationMod.id("grottos"), () -> new GrottoStore(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<UUID, Plot> plots = new LinkedHashMap<>();

    private GrottoStore(List<Entry> entries) { for (Entry entry : entries) plots.put(entry.owner, entry.plot); }

    static GrottoStore get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    @Nullable Plot plot(UUID owner) { return plots.get(owner); }

    /** The plot with this number, or null when nobody has it. */
    @Nullable Plot plot(int index) {
        for (Plot plot : plots.values()) if (plot.index() == index) return plot;
        return null;
    }

    Plot claim(UUID owner) {
        Plot plot = plots.get(owner);
        if (plot != null) return plot;
        int next = plots.values().stream().mapToInt(Plot::index).max().orElse(-1) + 1;
        return put(owner, new Plot(next, 0));
    }

    Plot put(UUID owner, Plot plot) {
        plots.put(owner, plot);
        setDirty();
        return plot;
    }
}
