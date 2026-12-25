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
        @Override boolean use(ServerPlayer player, int quality) { return SoulBell.ring(player, quality); }
    },
    SEAL("heaven_seal", true, stack -> stack.is(Items.ANVIL), Items.OBSIDIAN, 8) {
        @Override boolean use(ServerPlayer player, int quality) { return SealEntity.strike(player, quality); }
    },
    BOAT("flying_boat", false, stack -> stack.is(ItemTags.BOATS), Items.PHANTOM_MEMBRANE, 4) {
        @Override boolean use(ServerPlayer player, int quality) { return FlyingBoat.toggle(player); }
    };

    public static final int MAX_QUALITY = 5;
    private static final double[] BELL_RANGE = {6, 8, 10, 13, 16};
    private static final int[] BELL_STUN = {20, 30, 40, 50, 60};
    private static final float[] SEAL_DAMAGE = {12, 16, 22, 30, 40}, SEAL_EYE_DAMAGE = {10, 15, 22, 32, 45};
    private static final int[] SEAL_RADIUS = {3, 3, 4, 5, 6};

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
    abstract boolean use(ServerPlayer player, int quality);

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
}
