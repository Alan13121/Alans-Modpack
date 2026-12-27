package dev.alan.cultivation.garden;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.Guide;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Which plants somebody has planted, and which teas they have drunk. Immutable; only the quest book asks for it. */
public record GardenRecord(List<Plant> plants, List<Tea> teas) {
    public static final GardenRecord NONE = new GardenRecord(List.of(), List.of());
    public static final Codec<GardenRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
        Plant.CODEC.listOf().optionalFieldOf("plants", List.of()).forGetter(GardenRecord::plants),
        Tea.CODEC.listOf().optionalFieldOf("teas", List.of()).forGetter(GardenRecord::teas)).apply(i, GardenRecord::new));

    public GardenRecord with(Plant plant) { return new GardenRecord(with(plants, plant), teas); }
    public GardenRecord with(Tea tea) { return new GardenRecord(plants, with(teas, tea)); }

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
        if (after.plants.size() == Plant.values().length) Guide.grant(player, "ch7/five_plants");
    }

    static void drunk(ServerPlayer player, Tea tea) {
        var after = player.getAttachedOrElse(GardenContent.RECORD, NONE).with(tea);
        player.setAttached(GardenContent.RECORD, after);
        if (after.teas.size() == Tea.values().length) Guide.grant(player, "ch7/five_teas");
    }
}
