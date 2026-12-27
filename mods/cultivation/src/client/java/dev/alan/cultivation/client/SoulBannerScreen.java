package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.soul.Possession;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulKind;
import dev.alan.cultivation.soul.SoulSkill;
import dev.alan.cultivation.soul.SoulStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** The inside of the soul banner: every kind of soul on the left, what can be done with the chosen one on the right. */
public final class SoulBannerScreen extends Screen {
    private static final int WIDTH = 372, HEIGHT = 214, COLS = 5, ROWS = 3, CELL_W = 42, CELL_H = 52, SIDE = 228;
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFFA0A0A0, GOLD = 0xFFE6C66B, SOUL = 0xFF7FE8F0, GREEN = 0xFF7CFFB2;
    private final List<EntityType<?>> kinds = new ArrayList<>();
    private final Map<EntityType<?>, LivingEntity> previews = new HashMap<>();
    private Button main, vessel, sight, previous, next;
    private @Nullable EntityType<?> chosen;
    private int page, left, top;

    private final CloseKey closeKey = new CloseKey(CultivationClient.ARTS[SoulArts.BANNER]);

    public SoulBannerScreen() { super(Component.translatable("cultivation.banner.title")); }

    private SoulStore store() { return SoulArts.store(minecraft.player); }
    private int realm() { return Cultivations.progress(minecraft.player).realm(); }
    private int pages() { return Math.max(1, (kinds.size() + COLS * ROWS - 1) / (COLS * ROWS)); }

    @Override protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        int side = left + SIDE, inner = WIDTH - SIDE - 8;
        main = addRenderableWidget(Button.builder(Component.translatable("cultivation.banner.condense"), b -> send(SoulArts.Order.MAIN)).bounds(side, top + HEIGHT - 50, inner, 20).build());
        vessel = addRenderableWidget(Button.builder(Component.translatable("cultivation.banner.possess"), b -> send(SoulArts.Order.VESSEL)).bounds(side, top + HEIGHT - 27, inner, 20).build());
        sight = addRenderableWidget(Button.builder(Component.translatable("cultivation.banner.sight_on"), b -> send(SoulArts.Order.SIGHT)).bounds(left + 58, top + HEIGHT - 24, 106, 17).build());
        previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> page--).bounds(left + 8, top + HEIGHT - 24, 20, 17).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), b -> page++).bounds(left + SIDE - 32, top + HEIGHT - 24, 20, 17).build());
        tick();
    }

    private void send(SoulArts.Order order) {
        ClientPlayNetworking.send(new CultivationPayloads.SoulOrder(order.ordinal(), chosen == null ? Identifier.withDefaultNamespace("pig") : SoulKind.id(chosen)));
    }

    /** The server answers a moment later, so everything follows the synced store instead of the clicks. */
    @Override public void tick() {
        var store = store();
        kinds.clear();
        store.souls().entrySet().stream().sorted((a, b) -> {
            // Main souls first, then by number.
            int byMain = Boolean.compare(store.mains().contains(b.getKey()), store.mains().contains(a.getKey()));
            int byCount = byMain != 0 ? byMain : Integer.compare(b.getValue(), a.getValue());
            return byCount != 0 ? byCount : a.getKey().compareTo(b.getKey());
        }).forEach(e -> SoulKind.type(e.getKey()).ifPresent(kinds::add));
        if (chosen == null && !kinds.isEmpty()) chosen = store.vessel().flatMap(SoulKind::type).orElse(kinds.getFirst());
        page = Math.clamp(page, 0, pages() - 1);
        previous.active = page > 0;
        next.active = page < pages() - 1;
        sight.setMessage(Component.translatable(store.sight() ? "cultivation.banner.sight_on" : "cultivation.banner.sight_off"));
        main.visible = vessel.visible = chosen != null && realm() >= SoulArts.MAIN_REALM;
        if (chosen == null) return;
        var id = SoulKind.id(chosen);
        boolean isMain = store.mains().contains(id);
        main.setMessage(Component.translatable(isMain ? "cultivation.banner.release" : "cultivation.banner.condense"));
        main.active = isMain || store.canCondense(id, SoulKind.great(chosen)) && store.mains().size() < SoulStore.maxMains(realm());
        vessel.setMessage(Component.translatable(inside(id) ? "cultivation.banner.leave" : "cultivation.banner.possess"));
    }

    private boolean inside(Identifier id) { return SoulArts.on(minecraft.player, SoulArts.POSSESS) && store().vessel().filter(id::equals).isPresent(); }

    private int cellX(int slot) { return left + 8 + slot % COLS * CELL_W; }
    private int cellY(int slot) { return top + 30 + slot / COLS * CELL_H; }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        for (int slot = 0; slot < COLS * ROWS; slot++) {
            int at = page * COLS * ROWS + slot, x = cellX(slot), y = cellY(slot);
            if (at >= kinds.size() || event.x() < x || event.x() >= x + CELL_W - 2 || event.y() < y || event.y() >= y + CELL_H - 2) continue;
            chosen = kinds.get(at);
            tick();
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        page = Math.clamp(page - (int) Math.signum(dy), 0, pages() - 1);
        tick();
        return true;
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(left, top, left + WIDTH, top + HEIGHT, 0xD8101420);
        g.outline(left, top, WIDTH, HEIGHT, 0xFF3F6E78);
        g.fill(left + SIDE - 7, top + 20, left + SIDE - 6, top + HEIGHT - 6, 0xFF3F6E78);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        var store = store();
        g.text(font, Component.translatable("item.cultivation.soul_banner." + Math.clamp(realm(), 0, 4)), left + 8, top + 7, GOLD, true);
        fitted(g, Component.translatable("cultivation.banner.total", store.total(), Math.round(store.strength() * 100)), left + 8, top + 19, SIDE - 24, SOUL);
        fitted(g, Component.translatable("cultivation.banner.pending", store.pending()), left + SIDE, top + 7, WIDTH - SIDE - 8, store.pending() > 0 ? GREEN : GREY);
        if (kinds.isEmpty()) {
            int y = top + 70;
            for (var line : font.split(Component.translatable("cultivation.banner.empty"), SIDE - 30)) g.text(font, line, left + 12, y += 11, GREY, false);
            return;
        }
        for (int slot = 0; slot < COLS * ROWS && page * COLS * ROWS + slot < kinds.size(); slot++) {
            EntityType<?> type = kinds.get(page * COLS * ROWS + slot);
            var id = SoulKind.id(type);
            int x = cellX(slot), y = cellY(slot);
            g.fill(x, y, x + CELL_W - 2, y + CELL_H - 2, type == chosen ? 0x60407080 : 0x40000000);
            g.outline(x, y, CELL_W - 2, CELL_H - 2, type == chosen ? WHITE : store.mains().contains(id) ? GOLD : 0xFF2E4A54);
            preview(g, type, x + 1, y + 1, x + CELL_W - 3, y + CELL_H - 12, 26, mouseX, mouseY);
            var count = Component.literal("×" + store.count(id));
            g.text(font, count, x + CELL_W - 4 - font.width(count), y + CELL_H - 11, WHITE, true);
        }
        if (chosen != null) details(g, chosen, store, left + SIDE, top + 20, mouseX, mouseY);
    }

    private void details(GuiGraphicsExtractor g, EntityType<?> type, SoulStore store, int x, int y, int mouseX, int mouseY) {
        int inner = WIDTH - SIDE - 8;
        var id = SoulKind.id(type);
        fitted(g, type.getDescription(), x, y, inner, WHITE);
        preview(g, type, x + inner - 44, y + 10, x + inner, y + 56, 34, mouseX, mouseY);
        y += 12;
        fitted(g, Component.translatable("cultivation.banner.count", store.count(id)), x, y, inner - 46, GREY);
        if (realm() < SoulArts.MAIN_REALM) {
            y += 48;
            for (var line : font.split(Component.translatable("cultivation.banner.later"), inner)) g.text(font, line, x, y += 10, GREY, false);
            return;
        }
        float power = SoulArts.power(minecraft.player);
        fitted(g, Component.translatable("cultivation.banner.mains", store.mains().size(), SoulStore.maxMains(realm())), x, y + 11, inner - 46, GOLD);
        fitted(g, Component.translatable("cultivation.banner.main_health", Math.round(SoulArts.mainHealth(store, type, power))), x, y + 22, inner - 46, GREY);
        fitted(g, Component.translatable("cultivation.banner.main_damage", Math.round(SoulArts.mainDamage(store, type, power))), x, y + 33, inner - 46, GREY);
        if (!store.mains().contains(id) && !store.canCondense(id, SoulKind.great(type)))
            fitted(g, Component.translatable("cultivation.banner.needs", SoulStore.CONDENSE), x, y + 45, inner, 0xFFFFA070);
        y += 58;
        g.text(font, Component.translatable("cultivation.banner.gifts"), x, y, SOUL, true);
        fitted(g, Component.translatable("cultivation.banner.body", "+" + number(Possession.health(type)), "+" + number(Possession.attack(type)), "+" + number(Possession.armor(type))), x, y + 11, inner, GREY);
        var gifts = Component.empty();
        for (String gift : gifts(type)) {
            if (!gifts.getSiblings().isEmpty()) gifts.append(Component.translatable("cultivation.banner.and"));
            gifts.append(Component.translatable("cultivation.gift." + gift));
        }
        if (!gifts.getSiblings().isEmpty()) fitted(g, gifts, x, y + 22, inner, GREEN);
        fitted(g, Component.translatable("cultivation.banner.skill", Component.translatable(SoulSkill.of(type).translationKey())), x, y + 33, inner, GOLD);
    }

    private static List<String> gifts(EntityType<?> type) {
        var gifts = new ArrayList<String>();
        if (SoulKind.is(type, SoulKind.FLIES)) gifts.add("flies");
        if (SoulKind.is(type, SoulKind.CLIMBS)) gifts.add("climbs");
        if (SoulKind.is(type, SoulKind.LEAPS)) gifts.add("leaps");
        if (SoulKind.is(type, SoulKind.SWIFT)) gifts.add("swift");
        if (SoulKind.is(type, SoulKind.SWIMS)) gifts.add("swims");
        if (SoulKind.is(type, SoulKind.SEES)) gifts.add("sees");
        if (type.fireImmune()) gifts.add("fireproof");
        return gifts;
    }

    private static String number(double value) { return value == Math.rint(value) ? String.valueOf((long) value) : String.format(java.util.Locale.ROOT, "%.1f", value); }

    /** Shrinks a line that would run out of its column. */
    private void fitted(GuiGraphicsExtractor g, Component text, int x, int y, int room, int color) {
        float scale = Math.min(1, room / (float) Math.max(1, font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(x, y + (1 - scale) * 4);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private void preview(GuiGraphicsExtractor g, EntityType<?> type, int x0, int y0, int x1, int y1, int room, int mouseX, int mouseY) {
        LivingEntity entity = previews.computeIfAbsent(type, t -> SoulRenderer.detached(t, minecraft.level) instanceof LivingEntity living ? living : null);
        if (entity == null) return;
        var size = type.getDimensions();
        try {
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, (int) Math.clamp(room / Math.max(size.height(), size.width() * 0.9f), 2, 30), 0.0625f, mouseX, mouseY, entity);
        } catch (RuntimeException e) {
            previews.put(type, null);
        }
    }

    @Override public boolean keyPressed(KeyEvent event) {
        return closeKey.pressed(event) || super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) {
        if (!closeKey.released(event)) return super.keyReleased(event);
        onClose();
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
