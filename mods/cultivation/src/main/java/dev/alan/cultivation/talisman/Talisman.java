package dev.alan.cultivation.talisman;

import com.mojang.serialization.Codec;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.beast.BeastContent;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The kinds of talismans: what each takes besides paper and cinnabar, how it is drawn, where it sticks and how strong it is. */
public enum Talisman implements StringRepresentable {
    /** Hard edges, a sword between them, and sparks to both sides. */
    BLADES("blades", Group.ELEMENT, 0xFFE27A, () -> List.of(Items.IRON_INGOT),
        Stroke.line(16, 24, 94, 24, 24, 62, 86, 62, 16, 100, 94, 100),
        Stroke.line(55, 106, 42, 124, 55, 174, 68, 124, 55, 106),
        Stroke.line(14, 110, 34, 128, 14, 148, 34, 170),
        Stroke.line(96, 110, 76, 128, 96, 148, 76, 170)),
    /** A stem that winds upwards, with two rolled leaves, and roots below. */
    VINE("vine", Group.ELEMENT, 0x6CC24A, () -> List.of(Items.VINE),
        Stroke.curve(55, 170, 32, 158, 27, 140, 52, 128, 82, 116, 84, 94, 56, 82, 28, 70, 28, 46, 56, 38, 78, 32, 72, 22),
        Stroke.curve(14, 112, 22, 97, 38, 98, 43, 111, 33, 120, 24, 113, 32, 107),
        Stroke.curve(96, 62, 87, 47, 72, 51, 68, 64, 78, 72, 87, 64, 79, 59),
        Stroke.curve(14, 148, 24, 164, 40, 170, 55, 162, 70, 170, 88, 164, 96, 148)),
    /** A crystal with a star in it, and icicles. */
    FROST("frost", Group.ELEMENT, 0x8CD8FF, () -> List.of(Items.SNOWBALL),
        Stroke.line(55, 20, 90, 39, 90, 77, 55, 96, 20, 77, 20, 39, 55, 20),
        Stroke.line(55, 30, 74, 78, 28, 47, 82, 47, 36, 78, 55, 30),
        Stroke.line(14, 106, 26, 138, 38, 106, 50, 152, 62, 106, 74, 138, 86, 106, 96, 130),
        Stroke.line(16, 152, 34, 168, 50, 158, 62, 172, 78, 156, 94, 168)),
    /** A bolt that strikes a fire, with flames licking inwards and an ember in the middle. */
    FLAME("flame", Group.ELEMENT, 0xFF7A2E, () -> List.of(Items.GUNPOWDER),
        Stroke.line(82, 22, 30, 36, 76, 50, 34, 64, 74, 78, 40, 90),
        Stroke.curve(55, 172, 26, 164, 14, 138, 22, 114, 29, 99, 36, 114, 30, 130, 38, 144),
        Stroke.curve(55, 172, 84, 164, 96, 138, 88, 112, 80, 95, 74, 112, 81, 130, 72, 144),
        Stroke.curve(55, 98, 45, 114, 45, 132, 55, 141, 65, 132, 63, 118, 55, 114, 53, 124, 57, 130),
        Stroke.curve(36, 157, 45, 151, 55, 159, 65, 151, 74, 157)),
    /** Peaks on a foundation that folds back on itself, and the ground breaking. */
    MOUNTAIN("mountain", Group.ELEMENT, 0xC8925A, () -> List.of(Items.BRICK),
        Stroke.line(12, 90, 32, 48, 44, 68, 62, 22, 78, 62, 86, 48, 98, 90, 12, 90),
        Stroke.line(34, 82, 50, 56, 58, 76, 66, 58, 78, 82),
        Stroke.line(22, 102, 88, 102, 88, 124, 22, 124, 22, 146, 88, 146),
        Stroke.line(12, 156, 30, 172, 46, 156, 60, 174, 78, 158, 98, 172)),
    /** A maze that shuts itself, under a roof and bolted below: corners and straight lines only. */
    BINDING("binding", Group.CONTROL, 0xD8D8E8, () -> List.of(Items.STRING),
        Stroke.line(20, 44, 20, 28, 90, 28, 90, 44),
        Stroke.line(20, 56, 90, 56, 90, 116, 32, 116, 32, 70, 78, 70, 78, 102, 45, 102, 45, 84, 66, 84),
        Stroke.line(16, 128, 40, 128, 40, 144, 26, 144, 26, 160, 84, 160, 84, 144, 70, 144, 70, 128, 94, 128),
        Stroke.line(55, 124, 55, 174)),
    /** A heart with a whirl in it, and an eye that stares. */
    CHARM("charm", Group.CONTROL, 0xE070C8, () -> List.of(Items.SOUL_SAND),
        Stroke.curve(55, 102, 26, 76, 16, 46, 31, 27, 50, 32, 55, 48, 60, 32, 79, 27, 94, 46, 84, 76, 55, 102),
        Stroke.spiral(55, 70, 3, 14, 2),
        Stroke.curve(14, 134, 34, 117, 55, 111, 76, 117, 96, 134, 76, 149, 55, 155, 34, 149, 14, 134),
        Stroke.curve(55, 122, 65, 133, 55, 144, 45, 133, 55, 122),
        Stroke.curve(18, 160, 36, 171, 55, 162, 74, 171, 92, 160)),
    /** A whirl, and below it gusts that curl up and turn over. */
    SWIFT("swift", Group.SUPPORT, 0x9CF0C8, () -> List.of(Items.SUGAR),
        Stroke.spiral(55, 56, 4, 34, 3),
        Stroke.curve(14, 104, 30, 97, 46, 106, 64, 114, 82, 110, 92, 100, 84, 94, 78, 101),
        Stroke.curve(96, 124, 80, 117, 62, 126, 44, 134, 26, 130, 17, 120, 25, 114, 32, 121),
        Stroke.curve(14, 150, 30, 141, 45, 150, 51, 161, 43, 167, 37, 158, 50, 145, 68, 145, 84, 154, 96, 146),
        Stroke.curve(96, 162, 82, 171, 68, 163, 56, 174, 34, 175, 16, 166)),
    /** A thin moon behind clouds, and mist. */
    STEALTH("stealth", Group.SUPPORT, 0x9A8CD0, () -> List.of(Items.FERMENTED_SPIDER_EYE),
        Stroke.curve(68, 21, 42, 28, 30, 51, 42, 74, 70, 82, 55, 68, 49, 50, 54, 33, 68, 21),
        Stroke.curve(14, 114, 16, 100, 30, 98, 38, 88, 54, 92, 66, 87, 78, 95, 92, 98, 96, 112, 78, 117, 55, 113, 34, 118, 14, 114),
        Stroke.curve(96, 130, 78, 123, 60, 133, 42, 141, 24, 133, 14, 142, 25, 151, 34, 145),
        Stroke.curve(14, 164, 32, 157, 50, 165, 68, 172, 88, 164, 95, 152, 84, 146, 76, 153)),
    /** The sign for "huge", standing with its legs apart. */
    GIANT("giant", Group.SUPPORT, 0xE8B060, () -> List.of(Items.BONE_BLOCK),
        Stroke.line(90, 24, 20, 24, 20, 96, 90, 96),
        Stroke.line(30, 42, 78, 42, 78, 78, 30, 78),
        Stroke.line(12, 108, 38, 108, 38, 130, 72, 130, 72, 108, 98, 108),
        Stroke.line(55, 102, 55, 142, 18, 156, 32, 174),
        Stroke.line(55, 142, 92, 156, 78, 174)),
    /** Two whirls, and the ways between them. */
    PASSAGE("passage", Group.SUPPORT, 0x8A5CF0, () -> List.of(Items.ENDER_PEARL),
        Stroke.spiral(55, 50, 5, 29, 2.5),
        Stroke.spiral(55, 143, 5, 29, 2.5),
        Stroke.curve(14, 62, 21, 84, 52, 96, 88, 106, 96, 130),
        Stroke.curve(96, 62, 89, 84, 58, 96, 22, 106, 14, 130)),
    /** A cloud with a bolt out of it, the drum of the thunder god beside it, and sparks. */
    THUNDER("thunder", Group.ELEMENT, 0xB49CFF, () -> List.of(Items.LIGHTNING_ROD.weathering().unaffected(), ArrayContent.STONES.get(SpiritStone.MID)),
        Stroke.curve(16, 46, 18, 30, 34, 30, 44, 21, 60, 27, 76, 21, 94, 32, 94, 48, 78, 54, 60, 48, 42, 55, 24, 53, 16, 46),
        Stroke.line(64, 60, 30, 94, 58, 94, 26, 132, 56, 132, 34, 174),
        Stroke.spiral(82, 94, 3, 14, 2),
        Stroke.line(66, 124, 94, 132, 72, 146, 96, 156, 70, 172)),
    /** A tower on the back of a beast, chained down and nailed through. */
    QUELL("quell", Group.CONTROL, 0xE8503A, () -> List.of(BeastContent.CORE),
        Stroke.line(55, 20, 14, 48, 96, 48, 55, 20),
        Stroke.line(26, 56, 26, 88, 84, 88, 84, 56, 42, 56, 42, 74, 68, 74),
        Stroke.line(12, 98, 28, 112, 42, 98, 55, 112, 68, 98, 82, 112, 98, 98),
        Stroke.curve(55, 120, 30, 124, 16, 142, 26, 160, 46, 158, 55, 146, 64, 158, 84, 160, 94, 142, 80, 124, 55, 120),
        Stroke.line(40, 134, 70, 134, 55, 134, 55, 174));

    public enum Group { ELEMENT, CONTROL, SUPPORT }

    public static final Codec<Talisman> CODEC = StringRepresentable.fromEnum(Talisman::values);
    /** Sheets one batch makes, and what that takes. Redstone stands in for cinnabar until someone finds a sulfur cave. */
    public static final int SHEETS = 8, PAPER = 8, REDSTONE = 4;
    /** At most a full stack at once. */
    public static final int MAX_BATCHES = 8;

    // --- by quality, from the first to the fifth
    private static final int[] DAMAGE = {12, 16, 22, 30, 40}, BINDS = {4, 5, 6, 8, 10}, CHARMS = {20, 25, 30, 40, 60}, SUPPORTS = {60, 80, 100, 120, 180}, SWELLS = {30, 40, 50, 60, 90};
    /** What every further sheet on the same enemy adds to the damage and to the reach, and how far that goes. */
    private static final float MORE = 0.5f;
    private static final double WIDER = 0.5, WIDEST = 8;

    public final String key;
    public final Group group;
    public final int color;
    private final Supplier<List<Item>> materials;
    public final List<Stroke> strokes;

    Talisman(String key, Group group, int color, Supplier<List<Item>> materials, Stroke... strokes) {
        this.key = key;
        this.group = group;
        this.color = color;
        this.materials = materials;
        this.strokes = List.of(strokes);
    }

    /** What a batch takes besides, one of each. Of inner cores any will do. */
    public List<Item> materials() { return materials.get(); }
    public String translationKey() { return "item.cultivation." + key + "_talisman"; }
    @Override public String getSerializedName() { return key; }

    public boolean element() { return group == Group.ELEMENT; }
    /** Whether it is one of the five that combine with others and fly by the dozen. */
    public boolean five() { return element() && this != THUNDER; }
    /** Whether it is thrown at enemies, and not at friends or the ground. */
    public boolean hostile() { return group != Group.SUPPORT; }
    /** Whether someone may stick it on themselves. */
    public boolean self() { return this == SWIFT || this == STEALTH; }
    /** Whether spirit pets can wear it. */
    public boolean pets() { return this == SWIFT || this == GIANT; }

    /** How many batches these supplies are enough for. @param materials how many there are of each */
    public static int batches(int paper, int cinnabar, int redstone, int... materials) {
        int most = Math.min(MAX_BATCHES, Math.min(paper / PAPER, cinnabar + redstone / REDSTONE));
        for (int material : materials) most = Math.min(most, material);
        return most;
    }

    /** Which target each sheet goes to: one each, from the nearest, and around again while there are any left. */
    public static int[] share(int sheets, int targets) {
        int[] to = new int[sheets];
        for (int i = 0; i < sheets; i++) to[i] = i % targets;
        return to;
    }

    /**
     * How many to take out of each stack: from the least precious one first, and among equals from the first.
     * @param counts how many are in each stack @param worth how precious each stack is
     */
    public static int[] take(int[] counts, int[] worth, int wanted) {
        int[] taken = new int[counts.length];
        for (int left = wanted; left > 0; ) {
            int next = -1;
            for (int i = 0; i < counts.length; i++) if (counts[i] > taken[i] && (next < 0 || worth[i] < worth[next])) next = i;
            if (next < 0) break;
            taken[next] = Math.min(left, counts[next]);
            left -= taken[next];
        }
        return taken;
    }

    private static int of(int[] table, int quality) { return table[Math.clamp(quality, 1, table.length) - 1]; }

    /** How much of the damage it does with one hit: some do something else besides, or hit twice. */
    private float share() { return this == VINE || this == FROST || this == MOUNTAIN ? 0.6f : this == THUNDER ? 3 : 1; }

    /** What one hit takes. @param attack what the thrower's realm adds. @param sheets how many go off together */
    public float damage(int quality, float attack, int sheets) { return element() ? (of(DAMAGE, quality) + attack) * share() * (1 + (Math.max(1, sheets) - 1) * MORE) : 0; }

    /** How far it reaches in blocks. Blades fly and thunder leaps a little further than the others burst. */
    public double reach(int sheets) { return Math.min(WIDEST, (this == BLADES || this == THUNDER ? 6 : 4) + (Math.max(1, sheets) - 1) * WIDER); }

    /** How long it lasts, or 0 for what goes off or stays. */
    public int seconds(int quality) {
        return switch (this) {
            case BINDING -> of(BINDS, quality);
            case CHARM -> of(CHARMS, quality);
            case SWIFT, STEALTH -> of(SUPPORTS, quality);
            case GIANT -> of(SWELLS, quality);
            case QUELL -> Quell.BEAST / 20;
            default -> 0;
        };
    }
}
