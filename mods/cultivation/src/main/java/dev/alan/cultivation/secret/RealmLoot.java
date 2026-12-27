package dev.alan.cultivation.secret;

import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.CauldronType;
import dev.alan.cultivation.alchemy.Herb;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.alchemy.PillItem;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.treasure.Treasure;
import dev.alan.cultivation.treasure.TreasureItem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** What there is to be found, by the grade of the realm. */
public final class RealmLoot {
    /** Chances of a king's rarer gifts, in percent. */
    public static final int TREASURE = 25, CAULDRON = 25;
    private static final int[] CAULDRONS = {2, 4, 6, 7, 8};
    public static final int CORES = 3;
    /** The grade from which on there is a chest next to the throne. */
    static final int PALACE = 5;
    private RealmLoot() {}

    /** The grade of cauldrons and pills that goes with a realm. The ninth is not to be had here. */
    public static int alchemy(int grade) { return CAULDRONS[grade - 1]; }

    /** What one player gets for a king. */
    public static List<ItemStack> king(RandomSource random, Element element, int grade) {
        var all = new ArrayList<ItemStack>();
        all.add(InnerCoreItem.stack(element, grade, CORES));
        all.add(crown(grade));
        if (random.nextInt(100) < TREASURE) all.add(TreasureItem.stack(any(random, Treasure.values()), grade));
        if (random.nextInt(100) < CAULDRON) all.add(new ItemStack(AlchemyContent.CAULDRONS.get(cauldron(random, grade))));
        return all;
    }

    /** The spirit stones every king gives. */
    public static ItemStack crown(int grade) { return new ItemStack(ArrayContent.STONES.get(SpiritStone.ofStar(grade)), grade == 5 ? 1 : 4); }

    /** The cauldrons a king may give. */
    public static List<CauldronType> cauldrons(int grade) { return Arrays.stream(CauldronType.values()).filter(t -> t.grade == alchemy(grade)).toList(); }

    private static CauldronType cauldron(RandomSource random, int grade) { return any(random, cauldrons(grade).toArray(CauldronType[]::new)); }

    /** A chest by the wayside. */
    public static List<ItemStack> wayside(RandomSource random, Element element, int grade) { return things(random, element, grade, 3 + random.nextInt(3)); }

    /** The chest for passing the trial: more of everything, and at least one of each important thing. */
    public static List<ItemStack> trial(RandomSource random, Element element, int grade) {
        var all = things(random, element, grade, 5);
        all.add(pill(random, grade));
        all.add(stones(grade, 3));
        all.add(forging(random));
        return all;
    }

    private static List<ItemStack> things(RandomSource random, Element element, int grade, int count) {
        var all = new ArrayList<ItemStack>();
        for (int i = 0; i < count; i++) all.add(switch (random.nextInt(5)) {
            case 0 -> new ItemStack(AlchemyContent.HERBS.get(herb(random, grade)), 2 + random.nextInt(4));
            case 1 -> pill(random, grade);
            case 2 -> stones(grade, 1 + random.nextInt(3));
            case 3 -> forging(random);
            default -> part(random, grade);
        });
        return all;
    }

    /** The better the realm, the better what grows there. */
    public static Herb herb(RandomSource random, int grade) { return Herb.values()[Math.min(random.nextInt(1 + grade), Herb.values().length - 1)]; }
    public static List<Herb> herbs(int grade) { return List.of(Herb.values()).subList(0, Math.min(1 + grade, Herb.values().length)); }

    private static ItemStack pill(RandomSource random, int grade) { return PillItem.stack(any(random, Pill.values()), Math.max(1, alchemy(grade) - random.nextInt(2)), 1 + random.nextInt(2)); }

    /** Immortal stones come from the king alone. */
    public static ItemStack stones(int grade, int count) { return new ItemStack(ArrayContent.STONES.get(SpiritStone.ofStar(Math.min(4, grade))), count); }

    /** Half of what forging a treasure takes besides its main piece. */
    private static ItemStack forging(RandomSource random) {
        var treasure = any(random, Treasure.values());
        return new ItemStack(treasure.side, Math.max(1, treasure.sideCount / 2));
    }

    /** Part of the material for a cauldron. */
    private static ItemStack part(RandomSource random, int grade) {
        var material = any(random, cauldron(random, grade).materials().toArray(CauldronType.Material[]::new));
        return new ItemStack(material.item(), Math.max(1, material.count() / 4 + random.nextInt(Math.max(1, material.count() / 4))));
    }

    private static <T> T any(RandomSource random, T[] values) { return values[random.nextInt(values.length)]; }
}
