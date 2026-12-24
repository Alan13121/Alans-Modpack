package dev.alan.cultivation.alchemy;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Every cauldron. Up to grade 5 there is one per grade; from grade 6 on there are two, each with a skill of its own. */
public enum CauldronType implements StringRepresentable {
    COPPER(1), IRON(2), GOLD(3), OBSIDIAN(4), DIAMOND(5),
    HEAVEN_BURNING(6), DARK_ICE(6), SOUL_SHAKING(7), SPIRIT_RAISING(7), VOID(8), COSMOS(8), NINE_DRAGONS(9), CREATION(9);

    public static final Codec<CauldronType> CODEC = StringRepresentable.fromEnum(CauldronType::values);
    /** From this grade on a cauldron can be bound to its owner. */
    public static final int BINDABLE = 6;
    private static final int[] ELEMENTS = {16, 32, 64, 96, 128, 192, 256, 384, 512};

    public record Material(Item item, int count) {}

    public final int grade;

    CauldronType(int grade) { this.grade = grade; }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String key() { return getSerializedName() + "_cauldron"; }
    public boolean bindable() { return grade >= BINDABLE; }
    public Elements elements() { return Elements.each(ELEMENTS[grade - 1]); }

    /** Looked up on use: the enum must not touch the item registry while it loads. */
    public List<Material> materials() {
        return switch (this) {
            case COPPER -> List.of(new Material(Items.COPPER_INGOT, 8));
            case IRON -> List.of(new Material(Items.IRON_INGOT, 8));
            case GOLD -> List.of(new Material(Items.GOLD_INGOT, 8));
            case OBSIDIAN -> List.of(new Material(Items.OBSIDIAN, 8), new Material(Items.BLAZE_ROD, 4));
            case DIAMOND -> List.of(new Material(Items.DIAMOND, 8));
            case HEAVEN_BURNING -> List.of(new Material(Items.NETHERITE_INGOT, 2), new Material(Items.MAGMA_CREAM, 16));
            case DARK_ICE -> List.of(new Material(Items.NETHERITE_INGOT, 2), new Material(Items.BLUE_ICE, 8));
            case SOUL_SHAKING -> List.of(new Material(Items.ECHO_SHARD, 8), new Material(Items.SCULK_CATALYST, 2));
            case SPIRIT_RAISING -> List.of(new Material(Items.ECHO_SHARD, 8), new Material(Items.SOUL_SAND, 32));
            case VOID -> List.of(new Material(Items.SHULKER_SHELL, 8), new Material(Items.ENDER_PEARL, 16));
            case COSMOS -> List.of(new Material(Items.SHULKER_SHELL, 8), new Material(Items.ENDER_CHEST, 1));
            case NINE_DRAGONS -> List.of(new Material(Items.NETHER_STAR, 1), new Material(Items.DRAGON_BREATH, 8), new Material(Items.DRAGON_HEAD, 1));
            case CREATION -> List.of(new Material(Items.NETHER_STAR, 1), new Material(Items.DRAGON_BREATH, 8), new Material(Items.ENCHANTED_GOLDEN_APPLE, 1));
        };
    }

    /** By number as sent over the menu; null for "no cauldron". */
    public static @Nullable CauldronType byId(int id) { return id >= 0 && id < values().length ? values()[id] : null; }
}
