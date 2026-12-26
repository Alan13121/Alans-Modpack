package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.spell.Element;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What a brew is built on: one of the herbs, or the core of a beast, which spares the alchemist its own element.
 * @param herb    null for a core
 * @param element that of a core, null for a herb
 * @param grade   that of a core, 0 for a herb
 */
public record Catalyst(@Nullable Herb herb, @Nullable Element element, int grade) {
    private static final int[] CORE_LIMIT = {3, 5, 6, 8, 9};
    /** Herbs first, then the cores by element and grade. The place in this list is what button numbers carry. */
    public static final List<Catalyst> ALL;

    static {
        var all = new ArrayList<Catalyst>();
        for (Herb herb : Herb.values()) all.add(new Catalyst(herb, null, 0));
        for (Element element : Element.values()) for (int grade = 1; grade <= BeastGrade.MAX; grade++) all.add(new Catalyst(null, element, grade));
        ALL = List.copyOf(all);
    }

    public static Catalyst of(Herb herb) { return ALL.get(herb.ordinal()); }
    public static Catalyst core(Element element, int grade) { return ALL.get(Herb.values().length + element.ordinal() * BeastGrade.MAX + BeastGrade.clamp(grade) - 1); }

    int index() { return herb != null ? herb.ordinal() : Herb.values().length + element.ordinal() * BeastGrade.MAX + grade - 1; }

    /** The best pill it can become. */
    public int limit() { return herb != null ? herb.limit : CORE_LIMIT[grade - 1]; }

    /** Elements for one brew on it. */
    public Elements cost(Pill pill, int pillGrade) {
        Elements cost = pill.cost(pillGrade);
        return element == null ? cost : cost.minus(Elements.of(element, cost.get(element)));
    }

    public boolean matches(ItemStack stack) {
        return herb != null ? stack.is(AlchemyContent.HERBS.get(herb).asItem())
            : stack.is(BeastContent.CORE) && InnerCoreItem.element(stack) == element && InnerCoreItem.grade(stack) == grade;
    }

    public ItemStack stack() { return herb != null ? new ItemStack(AlchemyContent.HERBS.get(herb)) : InnerCoreItem.stack(element, grade, 1); }
}
