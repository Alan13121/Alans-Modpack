package dev.alan.cultivation.treasure;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The treasures, what they are forged from and how strong they are at each quality. */
public enum Treasure {
    BELL("soul_bell", true, stack -> stack.is(Items.BELL), Items.ECHO_SHARD, 2) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return SoulBell.ring(player, quality); }
    },
    SEAL("heaven_seal", true, stack -> stack.is(Items.ANVIL), Items.OBSIDIAN, 8) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return SealEntity.strike(player, quality, inlay); }
    },
    BOAT("flying_boat", false, stack -> stack.is(ItemTags.BOATS), Items.PHANTOM_MEMBRANE, 4) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return FlyingBoat.toggle(player); }
    },
    VASE("jade_vase", true, stack -> stack.is(Items.GHAST_TEAR), Items.EMERALD, 8) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return JadeVase.pour(player, quality); }
    },
    FAN("plantain_fan", true, stack -> stack.is(Items.BREEZE_ROD), Items.FEATHER, 16) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return PlantainFan.wave(player, quality); }
    },
    BASIN("treasure_basin", true, stack -> stack.is(Items.CAULDRON), Items.GOLD_INGOT, 16) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return TreasureBasin.draw(player, quality); }
    },
    WHEELS("wind_fire_wheels", true, stack -> stack.is(Items.RABBIT_FOOT), Items.BLAZE_ROD, 4) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return Wheels.toggle(player); }
    },
    WHIP("god_whip", true, stack -> stack.is(Items.WITHER_SKELETON_SKULL), Items.IRON_CHAIN, 8) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return GodWhip.sweep(player, quality, inlay); }
    },
    RING("cosmos_ring", true, stack -> stack.is(Items.GOLD_BLOCK), Items.ENDER_PEARL, 4) {
        @Override boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay) { return RingEntity.cast(player, quality, inlay); }
    };

    public static final int MAX_QUALITY = 5;
    private static final double[] BELL_RANGE = {6, 8, 10, 13, 16};
    private static final int[] BELL_STUN = {20, 30, 40, 50, 60};
    private static final float[] SEAL_DAMAGE = {12, 16, 22, 30, 40}, SEAL_EYE_DAMAGE = {10, 15, 22, 32, 45};
    private static final int[] SEAL_RADIUS = {3, 3, 4, 5, 6};

    private static final float[] VASE_HEAL = {4, 6, 9, 13, 20}, VASE_EYE_HEAL = {1, 1.5f, 2, 3, 4};
    private static final double[] FAN_DISTANCE = {8, 12, 16, 24, 32}, FAN_EYE_DISTANCE = {3, 4, 6, 8, 10};
    private static final double[] BASIN_RANGE = {12, 16, 24, 32, 48}, BASIN_CHANCE = {0.2, 0.35, 0.5, 0.75, 1};
    private static final double[] WHEEL_SPEED = {0.3, 0.5, 0.75, 1, 1.5};
    private static final float[] WHIP_DAMAGE = {8, 10, 13, 16, 20}, WHIP_EYE_BONUS = {0.2f, 0.3f, 0.45f, 0.6f, 0.8f};
    private static final float[] RING_DAMAGE = {6, 8, 11, 14, 18};
    private static final int[] RING_TARGETS = {2, 3, 4, 6, 8}, RING_EYE_TARGETS = {1, 1, 2, 3, 4};

    public final String key;
    /** Whether it is hammered and comes in five qualities. */
    public final boolean graded;
    private final Predicate<ItemStack> main;
    public final Item side;
    public final int sideCount;

    Treasure(String key, boolean graded, Predicate<ItemStack> main, Item side, int sideCount) {
        this.key = key;
        this.graded = graded;
        this.main = main;
        this.side = side;
        this.sideCount = sideCount;
    }

    /** What a right-click does. @return whether anything happened */
    abstract boolean use(ServerPlayer player, int quality, @Nullable Inlay inlay);

    /** Whether an inner core can be set into it: only what strikes enemies has a use for one. */
    public boolean inlayable() { return this == SEAL || this == WHIP || this == RING; }

    public boolean isMain(ItemStack stack) { return main.test(stack); }

    /** Everything that can be the main material, for cards and tooltips. */
    public List<ItemStack> mains() { return BuiltInRegistries.ITEM.stream().map(Item::getDefaultInstance).filter(main).toList(); }

    public static @Nullable Treasure byMain(ItemStack stack) {
        for (Treasure treasure : values()) if (treasure.isMain(stack)) return treasure;
        return null;
    }

    /** What these two materials make, or null. */
    public static @Nullable Treasure of(ItemStack main, ItemStack side) {
        for (Treasure treasure : values()) if (treasure.isMain(main) && side.is(treasure.side) && side.getCount() >= treasure.sideCount) return treasure;
        return null;
    }

    private static int at(int quality) { return Math.clamp(quality, 1, MAX_QUALITY) - 1; }

    public static double bellRange(int quality) { return BELL_RANGE[at(quality)]; }
    /** Ticks. */
    public static int bellStun(int quality) { return BELL_STUN[at(quality)]; }
    public static float sealDamage(int quality) { return SEAL_DAMAGE[at(quality)]; }
    public static float sealEyeDamage(int quality) { return SEAL_EYE_DAMAGE[at(quality)]; }
    public static int sealRadius(int quality) { return SEAL_RADIUS[at(quality)]; }
    public static float vaseHeal(int quality) { return VASE_HEAL[at(quality)]; }
    /** Per second. */
    public static float vaseEyeHeal(int quality) { return VASE_EYE_HEAL[at(quality)]; }
    public static double fanDistance(int quality) { return FAN_DISTANCE[at(quality)]; }
    public static double fanEyeDistance(int quality) { return FAN_EYE_DISTANCE[at(quality)]; }
    public static double basinRange(int quality) { return BASIN_RANGE[at(quality)]; }
    /** That a creature leaves everything twice. */
    public static double basinChance(int quality) { return BASIN_CHANCE[at(quality)]; }
    /** Added to the normal speed, which is 1. */
    public static double wheelSpeed(int quality) { return WHEEL_SPEED[at(quality)]; }
    public static float whipDamage(int quality) { return WHIP_DAMAGE[at(quality)]; }
    /** Added to the damage of a killing array, which is 1. */
    public static float whipEyeBonus(int quality) { return WHIP_EYE_BONUS[at(quality)]; }
    public static float ringDamage(int quality) { return RING_DAMAGE[at(quality)]; }
    public static int ringTargets(int quality) { return RING_TARGETS[at(quality)]; }
    public static int ringEyeTargets(int quality) { return RING_EYE_TARGETS[at(quality)]; }
}
