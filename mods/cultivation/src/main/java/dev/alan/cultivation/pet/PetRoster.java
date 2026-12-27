package dev.alan.cultivation.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.beast.BeastKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.UUIDUtil;

/**
 * Every spirit pet someone has, and which of them the key calls.
 * @param tamed every kind they have ever tamed, whether they still have it or not
 */
public record PetRoster(List<Pet> pets, Optional<UUID> chosen, List<BeastKind> tamed) {
    public static final PetRoster EMPTY = new PetRoster(List.of(), Optional.empty(), List.of());
    public static final Codec<PetRoster> CODEC = RecordCodecBuilder.create(i -> i.group(
        Pet.CODEC.listOf().fieldOf("pets").forGetter(PetRoster::pets),
        UUIDUtil.CODEC.optionalFieldOf("chosen").forGetter(PetRoster::chosen),
        BeastKind.CODEC.listOf().optionalFieldOf("tamed", List.of()).forGetter(PetRoster::tamed)).apply(i, PetRoster::new));

    public PetRoster {
        pets = List.copyOf(pets);
        tamed = tamed.stream().distinct().toList();
    }

    public Optional<Pet> get(UUID id) { return pets.stream().filter(p -> p.id().equals(id)).findFirst(); }
    public Optional<Pet> favourite() { return chosen.flatMap(this::get); }

    /** A new one at the end of the list. The first one is chosen right away. */
    public PetRoster add(Pet pet) {
        var all = new ArrayList<>(pets);
        all.add(pet);
        return new PetRoster(all, favourite().isPresent() ? chosen : Optional.of(pet.id()), tamed);
    }

    public PetRoster remember(BeastKind kind) {
        if (tamed.contains(kind)) return this;
        var all = new ArrayList<>(tamed);
        all.add(kind);
        return new PetRoster(pets, chosen, all);
    }

    /** Without this one. When it was the chosen one, the first of the others takes its place. */
    public PetRoster remove(UUID id) {
        var rest = pets.stream().filter(p -> !p.id().equals(id)).toList();
        return new PetRoster(rest, chosen.filter(c -> !c.equals(id)).or(() -> rest.stream().findFirst().map(Pet::id)), tamed);
    }

    public PetRoster choose(UUID id) { return get(id).isPresent() ? new PetRoster(pets, Optional.of(id), tamed) : this; }

    /** The same object when nothing changes, so that nothing has to be saved or sent. */
    public PetRoster map(UnaryOperator<Pet> change) {
        var changed = pets.stream().map(change).toList();
        return changed.equals(pets) ? this : new PetRoster(changed, chosen, tamed);
    }

    public PetRoster update(UUID id, UnaryOperator<Pet> change) { return map(p -> p.id().equals(id) ? change.apply(p) : p); }
}
