package dev.alan.cultivation.secret;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** In which realm a player was last seen, and which of the realms that gate has had. Tells someone who comes back after a while whether it is still the same. Immutable. */
record Visit(int realm, int age) {
    static final Codec<Visit> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("realm").forGetter(Visit::realm), Codec.INT.fieldOf("age").forGetter(Visit::age)).apply(i, Visit::new));
}
