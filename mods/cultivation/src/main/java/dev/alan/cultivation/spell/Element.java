package dev.alan.cultivation.spell;

import com.mojang.serialization.Codec;
import dev.alan.cultivation.CultivationMod;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.biome.Biome;

/** The five elements, in the order in which each feeds the next; the wheel lists them the same way. */
public enum Element implements StringRepresentable {
    WOOD(0x6FD06A), FIRE(0xFF7A3C), EARTH(0xC9A05A), METAL(0xF2E08A), WATER(0x5AB4FF);

    public static final Codec<Element> CODEC = StringRepresentable.fromEnum(Element::values);
    /** Spirit energy of one element needed to learn its spell: two minutes of meditation. */
    public static final int LEARN = 120;
    private static final TagKey<Biome> LUSH = biomes("lush_cave"), VEIN = biomes("spirit_vein");

    public final int color;
    private final TagKey<Biome> biomes = biomes("element/" + getSerializedName());

    Element(int color) { this.color = color; }

    private static TagKey<Biome> biomes(String name) { return TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(CultivationMod.MOD_ID, name)); }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "cultivation.element." + getSerializedName(); }

    /** Earth has no tag of its own: it is whatever is left. What the surroundings give: fire in the Nether, water in water, metal underground, otherwise what the biome says. */
    static Element around(ServerPlayer player) {
        var level = player.level();
        BlockPos pos = player.blockPosition();
        var biome = level.getBiome(pos);
        if (biome.is(FIRE.biomes)) return FIRE;
        if (player.isInWater()) return WATER;
        // Lush caves are the one place underground where wood prevails.
        if (biome.is(LUSH)) return WOOD;
        if (biome.is(METAL.biomes) || pos.getY() < level.getSeaLevel() - 8 && !level.canSeeSky(pos)) return METAL;
        if (biome.is(WATER.biomes)) return WATER;
        return biome.is(WOOD.biomes) ? WOOD : EARTH;
    }

    /** High mountains and crystal caves: energy gathers twice as fast. */
    static boolean onVein(ServerPlayer player) { return player.level().getBiome(player.blockPosition()).is(VEIN); }
}
