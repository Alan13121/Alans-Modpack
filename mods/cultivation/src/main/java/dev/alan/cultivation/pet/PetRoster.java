package dev.alan.cultivation.pet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.UUIDUtil;

/** Every spirit pet someone has, and which of them the key calls. */
public record PetRoster(List<Pet> pets, Optional<UUID> chosen) {
    public static final PetRoster EMPTY = new PetRoster(List.of(), Optional.empty());
    public static final Codec<PetRoster> CODEC = RecordCodecBuilder.create(i -> i.group(
        Pet.CODEC.listOf().fieldOf("pets").forGetter(PetRoster::pets),
        UUIDUtil.CODEC.optionalFieldOf("chosen").forGetter(PetRoster::chosen)).apply(i, PetRoster::new));

    public PetRoster { pets = List.copyOf(pets); }

    public Optional<Pet> get(UUID id) { return pets.stream().filter(p -> p.id().equals(id)).findFirst(); }
    public Optional<Pet> favourite() { return chosen.flatMap(this::get); }

    /** A new one at the end of the list. The first one is chosen right away. */
    public PetRoster add(Pet pet) {
        var all = new ArrayList<>(pets);
        all.add(pet);
        return new PetRoster(all, favourite().isPresent() ? chosen : Optional.of(pet.id()));
    }

    /** Without this one. When it was the chosen one, the first of the others takes its place. */
    public PetRoster remove(UUID id) {
        var rest = pets.stream().filter(p -> !p.id().equals(id)).toList();
        return new PetRoster(rest, chosen.filter(c -> !c.equals(id)).or(() -> rest.stream().findFirst().map(Pet::id)));
    }

    public PetRoster choose(UUID id) { return get(id).isPresent() ? new PetRoster(pets, Optional.of(id)) : this; }

    /** The same object when nothing changes, so that nothing has to be saved or sent. */
    public PetRoster map(UnaryOperator<Pet> change) {
        var changed = pets.stream().map(change).toList();
        return changed.equals(pets) ? this : new PetRoster(changed, chosen);
    }

    public PetRoster update(UUID id, UnaryOperator<Pet> change) { return map(p -> p.id().equals(id) ? change.apply(p) : p); }
}
