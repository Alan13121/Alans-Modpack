package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** What a puppet is made of, and the very things that were given for each part: they are what one gets back. Nothing, if it was made in creative mode. */
public record Parts(Look look, List<ItemStack> body, List<ItemStack> craft, List<ItemStack> jade) {
    public static final Codec<Parts> CODEC = RecordCodecBuilder.create(i -> i.group(Look.CODEC.fieldOf("look").forGetter(Parts::look),
        ItemStack.CODEC.listOf().optionalFieldOf("body", List.of()).forGetter(Parts::body),
        ItemStack.CODEC.listOf().optionalFieldOf("craft", List.of()).forGetter(Parts::craft),
        ItemStack.CODEC.listOf().optionalFieldOf("jade", List.of()).forGetter(Parts::jade)).apply(i, Parts::new));

    public static Parts free(Look look) { return new Parts(look, List.of(), List.of(), List.of()); }
}
