package dev.alan.cultivation.demon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.Cultivation;
import dev.alan.cultivation.alchemy.AlchemyRecord;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.soul.SoulStore;
import dev.alan.cultivation.spell.SpellBook;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The one of two bodies that is not being used: what it has reached, and where it sits. Inventory, experience and the bound cauldron are shared,
 * so they are not in here. Immutable.
 */
public record Body(Cultivation cultivation, SpellBook spells, SoulStore souls, AlchemyRecord alchemy, Tempering tempering, ResourceKey<Level> dimension, Vec3 position, float yaw, float health, int age) {
    public static final Codec<Body> CODEC = RecordCodecBuilder.create(i -> i.group(
        Cultivation.CODEC.optionalFieldOf("cultivation", Cultivation.MORTAL).forGetter(Body::cultivation),
        SpellBook.CODEC.optionalFieldOf("spells", SpellBook.EMPTY).forGetter(Body::spells),
        SoulStore.CODEC.optionalFieldOf("souls", SoulStore.EMPTY).forGetter(Body::souls),
        AlchemyRecord.CODEC.optionalFieldOf("alchemy", AlchemyRecord.EMPTY).forGetter(Body::alchemy),
        Tempering.CODEC.optionalFieldOf("tempering", Tempering.NONE).forGetter(Body::tempering),
        ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Body::dimension),
        Vec3.CODEC.fieldOf("position").forGetter(Body::position),
        Codec.FLOAT.optionalFieldOf("yaw", 0f).forGetter(Body::yaw),
        Codec.FLOAT.optionalFieldOf("health", 20f).forGetter(Body::health),
        // Which of the realms of a gate it sits in, when it is in a secret realm.
        Codec.INT.optionalFieldOf("age", 0).forGetter(Body::age)).apply(i, Body::new));

    Body moved(ResourceKey<Level> dimension, Vec3 position, float yaw) { return new Body(cultivation, spells, souls, alchemy, tempering, dimension, position, yaw, health, 0); }
}
