package dev.alan.atlas.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.atlas.AtlasMod;
import dev.alan.atlas.map.PlaceKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.fabricmc.loader.api.FabricLoader;

/** How the player likes the map, in {@code config/atlas.json}. Set in the game, in the map's own screens. @param hidden kinds of places that are not shown */
public record AtlasConfig(boolean map, Corner corner, int size, boolean round, int blocks, boolean turning, boolean text, Caving caves, boolean markers,
                          List<String> hidden, boolean companions, boolean enemies) {
    public enum Corner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT;
        boolean left() { return this == TOP_LEFT || this == BOTTOM_LEFT; }
        boolean top() { return this == TOP_LEFT || this == TOP_RIGHT; }
    }
    /** Whether caves are shown: when the player is in one, always, or never. */
    public enum Caving { AUTO, CAVES, SURFACE }

    public static final int SMALLEST = 64, LARGEST = 160, STEP = 16;
    /** Blocks from one side to the other, before rounding to whole pixels. */
    public static final List<Integer> ZOOMS = List.of(64, 128, 256);
    public static final AtlasConfig DEFAULT = new AtlasConfig(true, Corner.TOP_LEFT, 96, false, 128, false, true, Caving.AUTO, true, List.of(), true, true);

    static final Codec<AtlasConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("map", DEFAULT.map).forGetter(AtlasConfig::map),
        name(Corner.class).optionalFieldOf("corner", DEFAULT.corner).forGetter(AtlasConfig::corner),
        Codec.INT.optionalFieldOf("size", DEFAULT.size).forGetter(AtlasConfig::size),
        Codec.BOOL.optionalFieldOf("round", DEFAULT.round).forGetter(AtlasConfig::round),
        Codec.INT.optionalFieldOf("blocks", DEFAULT.blocks).forGetter(AtlasConfig::blocks),
        Codec.BOOL.optionalFieldOf("turning", DEFAULT.turning).forGetter(AtlasConfig::turning),
        Codec.BOOL.optionalFieldOf("text", DEFAULT.text).forGetter(AtlasConfig::text),
        name(Caving.class).optionalFieldOf("caves", DEFAULT.caves).forGetter(AtlasConfig::caves),
        Codec.BOOL.optionalFieldOf("markers", DEFAULT.markers).forGetter(AtlasConfig::markers),
        Codec.STRING.listOf().optionalFieldOf("hidden_places", DEFAULT.hidden).forGetter(AtlasConfig::hidden),
        Codec.BOOL.optionalFieldOf("companions", DEFAULT.companions).forGetter(AtlasConfig::companions),
        Codec.BOOL.optionalFieldOf("enemies", DEFAULT.enemies).forGetter(AtlasConfig::enemies)).apply(i, AtlasConfig::new));

    public AtlasConfig {
        size = Math.clamp(size, SMALLEST, LARGEST);
        if (!ZOOMS.contains(blocks)) blocks = 128;
        hidden = List.copyOf(hidden);
    }

    private static <E extends Enum<E>> Codec<E> name(Class<E> type) {
        return Codec.STRING.xmap(name -> Enum.valueOf(type, name.toUpperCase(Locale.ROOT)), value -> value.name().toLowerCase(Locale.ROOT));
    }

    static <E extends Enum<E>> E next(E value) {
        E[] all = value.getDeclaringClass().getEnumConstants();
        return all[(value.ordinal() + 1) % all.length];
    }

    public AtlasConfig withMap(boolean map) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withCorner(Corner corner) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withSize(int size) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withRound(boolean round) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withBlocks(int blocks) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withTurning(boolean turning) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withText(boolean text) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withCaves(Caving caves) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withMarkers(boolean markers) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withHidden(List<String> hidden) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withCompanions(boolean companions) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public AtlasConfig withEnemies(boolean enemies) { return new AtlasConfig(map, corner, size, round, blocks, turning, text, caves, markers, hidden, companions, enemies); }
    public boolean shows(PlaceKind kind) { return kind.shown(hidden); }
    public AtlasConfig toggle(PlaceKind kind) { return withHidden(kind.toggled(hidden)); }

    public AtlasConfig nextZoom() { return withBlocks(ZOOMS.get((ZOOMS.indexOf(blocks) + 1) % ZOOMS.size())); }

    private static AtlasConfig current = read(file());
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("atlas.json"); }

    public static AtlasConfig get() { return current; }

    public static void change(UnaryOperator<AtlasConfig> change) {
        current = change.apply(current);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(CODEC.encodeStart(JsonOps.INSTANCE, current).getOrThrow()));
        } catch (IOException e) {
            AtlasMod.LOG.error("Cannot write {}", file(), e);
        }
    }

    static AtlasConfig read(Path file) {
        if (!Files.isRegularFile(file)) return DEFAULT;
        try {
            return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file))).getOrThrow();
        } catch (IOException | RuntimeException e) {
            AtlasMod.LOG.warn("Cannot read {}, using the defaults", file, e);
            return DEFAULT;
        }
    }
}
