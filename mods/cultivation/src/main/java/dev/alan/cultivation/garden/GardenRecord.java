package dev.alan.cultivation.garden;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.Guide;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/**
 * What somebody has done in the garden. Immutable; the quest book and the almanac read it.
 * @param plants kinds they have planted
 * @param bred   kinds that have come up between two plants of theirs
 */
public record GardenRecord(List<Plant> plants, List<Tea> teas, List<Plant> bred) {
    public static final GardenRecord NONE = new GardenRecord(List.of(), List.of(), List.of());
    /** Entries of the almanac: the five that grow wild, and what comes of every two of them. */
    public static final int ENTRIES = Plant.WILD.size() + Crossing.ALL.size();
    public static final Codec<GardenRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
        Plant.CODEC.listOf().optionalFieldOf("plants", List.of()).forGetter(GardenRecord::plants),
        Codec.lazyInitialized(() -> Tea.CODEC).listOf().optionalFieldOf("teas", List.of()).forGetter(GardenRecord::teas),
        Plant.CODEC.listOf().optionalFieldOf("bred", List.of()).forGetter(GardenRecord::bred)).apply(i, GardenRecord::new));

    public GardenRecord with(Plant plant) { return new GardenRecord(with(plants, plant), teas, bred); }
    public GardenRecord with(Tea tea) { return new GardenRecord(plants, with(teas, tea), bred); }
    public GardenRecord withBred(Plant plant) { return new GardenRecord(plants, teas, with(bred, plant)); }

    /** Whether the almanac shows this plant. */
    public boolean knows(Plant plant) { return (plant.wild() ? plants : bred).contains(plant); }
    /** How many entries of the almanac are filled in. */
    public int entries() { return (int) (Plant.WILD.stream().filter(this::knows).count() + Crossing.ALL.stream().filter(c -> knows(c.result())).count()); }

    private static <T> List<T> with(List<T> list, T one) {
        if (list.contains(one)) return list;
        var more = new ArrayList<>(list);
        more.add(one);
        return List.copyOf(more);
    }

    static void planted(ServerPlayer player, Plant plant) {
        var after = player.getAttachedOrElse(GardenContent.RECORD, NONE).with(plant);
        player.setAttached(GardenContent.RECORD, after);
        Guide.grant(player, "ch7/first_plant");
        if (after.plants.containsAll(Plant.WILD)) Guide.grant(player, "ch7/five_plants");
        if (plant == Plant.JIANMU) Guide.grant(player, "ch7/jianmu");
        full(player, after);
    }

    public static void bred(ServerPlayer player, Plant plant) {
        var after = player.getAttachedOrElse(GardenContent.RECORD, NONE).withBred(plant);
        player.setAttached(GardenContent.RECORD, after);
        Guide.grant(player, "ch7/first_hybrid");
        if (plant == Plant.JIANMU) Guide.grant(player, "ch7/jianmu");
        full(player, after);
    }

    private static void full(ServerPlayer player, GardenRecord record) { if (record.entries() == ENTRIES) Guide.grant(player, "ch7/full_almanac"); }

    static void drunk(ServerPlayer player, Tea tea) {
        var after = player.getAttachedOrElse(GardenContent.RECORD, NONE).with(tea);
        player.setAttached(GardenContent.RECORD, after);
        if (after.teas.size() == Tea.values().length) Guide.grant(player, "ch7/five_teas");
    }
}
