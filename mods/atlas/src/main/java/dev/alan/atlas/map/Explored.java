package dev.alan.atlas.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Everything one player has found. @param kinds what they have ever found, even if it is gone by now @param worlds the places by dimension */
public record Explored(Set<PlaceKind> kinds, Map<String, Places> worlds) {
    public static final Explored NOTHING = new Explored(Set.of(), Map.of());
    public static final Codec<Explored> CODEC = RecordCodecBuilder.create(i -> i.group(
        PlaceKind.CODEC.listOf().<Set<PlaceKind>>xmap(Set::copyOf, kinds -> List.copyOf(new java.util.TreeSet<>(kinds))).fieldOf("kinds").forGetter(Explored::kinds),
        Codec.unboundedMap(Codec.STRING, Places.CODEC).fieldOf("worlds").forGetter(Explored::worlds)).apply(i, Explored::new));

    public Explored {
        kinds = Set.copyOf(kinds);
        worlds = Map.copyOf(worlds);
    }

    public Places in(String world) { return worlds.getOrDefault(world, Places.NONE); }

    public Explored with(String world, Places places) {
        var next = new TreeMap<>(worlds);
        if (places.all().isEmpty()) next.remove(world);
        else next.put(world, places);
        return new Explored(kinds, next);
    }

    public Explored learn(Iterable<Place> places) {
        var next = EnumSet.noneOf(PlaceKind.class);
        next.addAll(kinds);
        for (Place place : places) next.add(place.kind());
        return next.size() == kinds.size() ? this : new Explored(next, worlds);
    }
}
