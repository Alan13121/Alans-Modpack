package dev.alan.mechanism.client;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Need;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Puppet;
import dev.alan.mechanism.Puppets;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Puts a puppet together from three parts, or changes those of one that is there. */
public final class BenchScreen extends ScrollScreen {
    private static final int WIDE = 280, PICTURE = 54, RED = 0xFFB03A28, GREEN = 0xFF3E7A4A;
    /** What was chosen last stays chosen while the game runs. */
    private static Look last = Look.PLAIN;

    private final @Nullable BlockPos bench;
    private final @Nullable Puppet puppet;
    private Look look;
    private @Nullable Puppet picture;

    BenchScreen(BlockPos bench) {
        super(Component.translatable("mechanism.bench.title"));
        this.bench = bench;
        puppet = null;
        look = last;
    }

    BenchScreen(Puppet puppet) {
        super(Component.translatable("mechanism.bench.title_change"));
        bench = null;
        this.puppet = puppet;
        look = puppet.look();
    }

    public Look look() { return look; }
    /** For tests, which do not hit every button. */
    public void choose(Look look) {
        change(() -> {
            this.look = look;
            if (puppet == null) last = look;
        });
    }

    /** Two parts may need the same thing; it counts once then. */
    private List<Need> needs() {
        var all = new ArrayList<Need>();
        for (Need need : Puppets.needs(puppet == null ? null : puppet.look(), look)) {
            int same = 0;
            while (same < all.size() && (all.get(same).tag() != need.tag() || all.get(same).item() != need.item())) same++;
            if (same == all.size()) all.add(need);
            else all.set(same, new Need(need.tag(), need.item(), all.get(same).count() + need.count()));
        }
        return all;
    }

    private boolean enough() { return minecraft.player.hasInfiniteMaterials() || needs().stream().allMatch(need -> need.in(minecraft.player.getInventory()) >= need.count()); }

    private int column(int i, int of) { return PICTURE + 4 + i * (inner() - PICTURE - 4) / of; }
    private int width(int of) { return (inner() - PICTURE - 4) / of - 2; }

    static Component hint(Jade jade) { return Component.translatable("mechanism.jade.hint." + (jade.grade == 4 ? "star" : jade.grade == 3 ? "hard" : "plain"), Puppets.name(jade), Float.toString(jade.speed()).replace(".0", "")); }

    @Override protected void init() {
        boolean stones = Jade.LOW.known();
        sheet((width - WIDE) / 2, WIDE, stones ? 10 : 9);
        for (Body body : Body.values()) button(column(body.ordinal(), 3), 0, width(3), Puppets.name(body), () -> choose(look.with(body))).chosen(look.body() == body).setTooltip(Tooltip.create(Component.translatable("mechanism.body.hint", body.pack)));
        for (Craft craft : Craft.values()) button(column(craft.ordinal() % 3, 3), 1 + craft.ordinal() / 3, width(3), Puppets.name(craft), () -> choose(look.with(craft))).chosen(look.craft() == craft).setTooltip(Tooltip.create(Component.translatable("mechanism.craft." + craft.id() + ".hint")));
        for (Jade jade : Jade.all()) {
            var button = button(column(jade.grade, 5), 3 + jade.ordinal() / 5, width(5), Component.empty(), () -> choose(look.with(jade))).chosen(look.jade() == jade);
            button.setTooltip(Tooltip.create(hint(jade)));
        }
        int bottom = stones ? 9 : 8;
        button(0, bottom, inner() / 2 - 1, Component.translatable(puppet == null ? "mechanism.bench.make" : "mechanism.bench.change"), this::make).active = enough() && (puppet == null || !look.equals(puppet.look()));
        button(inner() / 2 + 1, bottom, inner() / 2 - 1, Component.translatable("gui.cancel"), this::onClose);
    }

    private void make() {
        if (puppet != null) ClientPlayNetworking.send(new Payloads.Change(puppet.getId(), look));
        else ClientPlayNetworking.send(new Payloads.Assemble(bench, look));
        onClose();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        for (Jade jade : Jade.all()) g.item(new ItemStack(jade.item()), left + EDGE + column(jade.grade, 5) + (width(5) - 16) / 2, row(3 + jade.ordinal() / 5) + 1);
        if (picture == null) picture = MechanismsMod.PUPPET.create(minecraft.level, EntitySpawnReason.LOAD);
        if (picture != null) {
            // Never in the world, but drawing asks for a number.
            picture.setId(-1);
            picture.look(look);
            picture.tickCount = minecraft.player.tickCount;
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, left + EDGE, row(0), left + EDGE + PICTURE, row(5), 42, 0.1f, mouseX, mouseY, picture);
        }
        int row = Jade.LOW.known() ? 5 : 4, x = left + EDGE + PICTURE + 4;
        g.text(font, Component.translatable("mechanism.bench.sum", look.body().pack, Float.toString(look.jade().speed()).replace(".0", "")), x, row(row) + 5, INK, false);
        var needs = needs();
        if (needs.isEmpty()) g.text(font, Component.translatable("mechanism.bench.same"), x, row(row + 1) + 5, FAINT, false);
        for (int i = 0; i < needs.size(); i++) {
            Need need = needs.get(i);
            var shown = need.shown();
            if (shown.isEmpty()) continue;
            int at = x + i % 3 * 66, y = row(row + 1 + i / 3), have = need.in(minecraft.player.getInventory());
            ItemStack stack = shown.get((int) (Util.getMillis() / 1000 % shown.size()));
            g.item(stack, at, y);
            boolean free = minecraft.player.hasInfiniteMaterials();
            g.text(font, free ? "×" + need.count() : have + "/" + need.count(), at + 19, y + 5, free || have >= need.count() ? GREEN : RED, false);
            if (mouseX >= at && mouseX < at + 60 && mouseY >= y && mouseY < y + 16) g.setTooltipForNextFrame(font, need.tag() == null ? stack.getHoverName() : Component.translatable("mechanism.bench.any_planks"), mouseX, mouseY);
        }
    }
}
