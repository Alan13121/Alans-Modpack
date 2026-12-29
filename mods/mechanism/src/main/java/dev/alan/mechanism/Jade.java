package dev.alan.mechanism;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** What shines in the chest of a puppet and makes it move. Spirit stones do as well, in worlds that have them. */
public enum Jade {
    REDSTONE("minecraft:redstone", 0, 0xFF5A48), LAPIS("minecraft:lapis_lazuli", 1, 0x5C86FF), EMERALD("minecraft:emerald", 2, 0x46E87A), DIAMOND("minecraft:diamond", 3, 0x78F2F0), STAR("minecraft:nether_star", 4, 0xFFF6D0),
    LOW("cultivation:low_grade_spirit_stone", 0, 0xB8D8C0), MID("cultivation:mid_grade_spirit_stone", 1, 0x78E0C0), HIGH("cultivation:high_grade_spirit_stone", 2, 0x70C0FF), SUPREME("cultivation:supreme_spirit_stone", 3, 0xC890FF), IMMORTAL("cultivation:immortal_spirit_stone", 4, 0xFFD870);

    private static final float[] SPEEDS = {1, 1.5f, 2, 3, 4};

    private final Identifier item;
    /** From 0 to 4. */
    public final int grade;
    public final int colour;

    Jade(String item, int grade, int colour) {
        this.item = Identifier.parse(item);
        this.grade = grade;
        this.colour = colour;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    /** How much faster it works than with redstone. */
    public float speed() { return SPEEDS[grade]; }
    /** On foot it gains less, or one could not follow it with the eyes. */
    double pace() { return Math.sqrt(speed()); }
    /** Whether it digs what takes a pickaxe of diamond. */
    boolean hard() { return grade >= 3; }
    int fortune() { return grade == 4 ? 3 : 0; }

    /** Whether there is such a thing in this game. */
    public boolean known() { return BuiltInRegistries.ITEM.containsKey(item); }
    public Item item() { return BuiltInRegistries.ITEM.getValue(item); }
    public List<Need> needs() { return List.of(Need.of(item(), 1)); }
    public static List<Jade> all() { return Arrays.stream(values()).filter(Jade::known).toList(); }
}
