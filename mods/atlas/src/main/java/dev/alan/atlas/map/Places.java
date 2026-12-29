package dev.alan.atlas.map;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The places somebody has found in one world, oldest first. Never changes: every change makes another list. */
public record Places(List<Place> all) {
    public static final Places NONE = new Places(List.of());
    public static final Codec<Places> CODEC = Place.CODEC.listOf().xmap(Places::new, Places::all);

    public Places { all = List.copyOf(all); }

    public boolean knows(Place place) {
        for (Place known : all) if (known.same(place)) return true;
        return false;
    }

    public Places with(Place place) {
        if (knows(place)) return this;
        var next = new ArrayList<>(all);
        next.add(place);
        return new Places(next);
    }

    /** Without those that are gone. The same object if there are none. */
    public Places without(Predicate<Place> gone) {
        var left = all.stream().filter(gone.negate()).toList();
        return left.size() == all.size() ? this : new Places(left);
    }
}
