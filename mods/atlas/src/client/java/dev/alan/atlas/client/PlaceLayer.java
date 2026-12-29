package dev.alan.atlas.client;

import dev.alan.atlas.map.Clusters;
import dev.alan.atlas.map.Clusters.Cluster;
import dev.alan.atlas.map.Place;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** The places of a world as they are drawn at a certain scale. Worked out again only when something about it changes. */
final class PlaceLayer {
    private ResourceKey<Level> world;
    private List<String> hidden;
    private int version = -1;
    private double radius;
    private List<Place> places = List.of();
    private List<Cluster> clusters = List.of();

    /** @param radius in blocks */
    List<Cluster> clusters(ResourceKey<Level> world, double radius) {
        var hidden = AtlasConfig.get().hidden();
        if (world == this.world && version == FoundPlaces.version() && hidden == this.hidden && radius == this.radius) return clusters;
        this.world = world;
        this.hidden = hidden;
        this.radius = radius;
        version = FoundPlaces.version();
        places = FoundPlaces.in(world).stream().filter(p -> AtlasConfig.get().shows(p.kind())).toList();
        clusters = Clusters.of(places.stream().mapToDouble(p -> p.x() + 0.5).toArray(), places.stream().mapToDouble(p -> p.z() + 0.5).toArray(), new int[places.size()], radius, 2);
        return clusters;
    }

    /** One of those the clusters were made of. */
    Place place(int index) { return places.get(index); }
}
