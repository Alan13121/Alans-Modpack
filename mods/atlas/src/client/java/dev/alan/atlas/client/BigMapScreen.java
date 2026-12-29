package dev.alan.atlas.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.atlas.AtlasPayloads;
import dev.alan.atlas.map.Caves;
import dev.alan.atlas.map.Clusters.Cluster;
import dev.alan.atlas.map.Coords;
import dev.alan.atlas.map.MapStore;
import dev.alan.atlas.map.Marker;
import dev.alan.atlas.map.PlaceKind;
import dev.alan.atlas.map.Shade;
import dev.alan.atlas.map.Sign;
import dev.alan.atlas.map.WorldKind;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;

/** The whole map on a scroll of silk, with mist where nobody has been. Drag to move it, turn the wheel to come closer. */
public final class BigMapScreen extends Screen {
    /** The scale is two to the power of this, in pixels of the screen per block. */
    private static final int FARTHEST = -MapStore.HALVINGS, CLOSEST = 3;
    private static final int ROLLER = 10, BAR = 18, ROW = 18;
    /** Pixels the mouse may move for it still to be a click. */
    private static final double CLICK = 3;

    private final CloseKey close = new CloseKey(MapKey.KEY);
    private final Pages pages = new Pages();
    private final PlaceLayer places = new PlaceLayer();
    private final List<MapWorld> worlds;
    private MapWorld world;
    private double centerX, centerZ;
    private int zoom;
    private boolean caves, opened, choosing;
    private int floorY, firstWorld;
    private boolean dragging;
    private double dragged;
    /** What is below the mouse, as far as the background thread has answered. */
    private long asked = Long.MIN_VALUE, answered = Long.MIN_VALUE;
    private int askedView;
    private MapStore.@Nullable Spot spot;
    private boolean asking;
    /** Where one has to choose what to do, in units of the screen, and what is below it. */
    private @Nullable Choice choice;
    private record Choice(double x, double y, Marker marker, Component look) {}

    BigMapScreen() {
        super(Component.translatable("atlas.map.title"));
        var session = MapSession.current();
        worlds = MapWorld.all(Minecraft.getInstance(), session.world);
        world = session.world;
        zoom = Minecraft.getInstance().getWindow().getGuiScale() >= 3 ? 1 : 0;
        home();
    }

    /** Back to the world and the place where the player is. */
    private void home() {
        var session = MapSession.current();
        world = worlds.getFirst();
        var viewer = Minecraft.getInstance().getCameraEntity();
        centerX = viewer.getX();
        centerZ = viewer.getZ();
        caves = session.view() != Caves.SURFACE;
        floorY = Caves.step(viewer.getBlockY() - 1);
    }

    private int view() { return caves ? floorY : Caves.SURFACE; }

    @Override protected void init() {
        clearWidgets();
        if (!opened) Deeds.done(AtlasPayloads.Deed.OPEN_MAP);
        opened = true;
        int room = width - 2 * (ROLLER + 4), small = Math.min(76, (room - 16) / 6), first = room - 4 * (small + 4), y = 6;
        first = Math.min(first, 140);
        int x = ROLLER + 4;
        addRenderableWidget(new Plaque(x, y, first, BAR, () -> Component.translatable("atlas.map.world", world.name()), () -> {
            choosing = !choosing;
            rebuildWidgets();
        }));
        x += first + 4;
        addRenderableWidget(new Plaque(x, y, small, BAR, "atlas.map.home", () -> {
            home();
            choosing = false;
            rebuildWidgets();
        }));
        x += small + 4;
        // Where there is nothing but rock from above, there is nothing to choose.
        var layer = addRenderableWidget(new Plaque(x, y, small, BAR, () -> Component.translatable(caves ? "atlas.map.layer.caves" : "atlas.map.layer.surface"), () -> {
            caves = !caves;
            rebuildWidgets();
        }));
        layer.active = world.kind != WorldKind.CAVES;
        x += small + 4;
        addRenderableWidget(new Plaque(x, y, small, BAR, "atlas.map.legend", () -> minecraft.gui.setScreen(new LegendScreen(this))));
        addRenderableWidget(new Plaque(x + small + 4, y, small, BAR, "atlas.map.settings", () -> minecraft.gui.setScreen(new SettingsScreen(this))));
        if (caves) addRenderableWidget(new Heights());
        if (choice != null) choices(choice);
        if (!choosing) return;
        int rows = rows();
        firstWorld = Math.clamp(firstWorld, 0, Math.max(0, worlds.size() - rows));
        for (int i = 0; i < Math.min(rows, worlds.size()); i++) {
            var next = worlds.get(firstWorld + i);
            addRenderableWidget(new Plaque(ROLLER + 4, y + BAR + 2 + i * ROW, first, ROW - 1, next::name, () -> go(next)));
        }
    }

    /** Next to the mouse: a marker as always, or a look at the place as it is now. */
    private void choices(Choice at) {
        var mark = Component.translatable("atlas.map.mark");
        int wide = Math.max(font.width(mark), font.width(at.look)) + 16, x = Math.clamp((int) at.x, ROLLER + 2, width - ROLLER - 2 - wide), y = Math.clamp((int) at.y, BAR + 10, height - 18 - 2 * ROW);
        addRenderableWidget(new Plaque(x, y, wide, ROW, () -> mark, () -> {
            choice = null;
            edit(at.marker, true);
        }));
        addRenderableWidget(new Plaque(x, y + ROW, wide, ROW, () -> at.look, () -> {
            choice = null;
            FarView.begin(world.dimension, new ChunkPos(at.marker.x() >> 4, at.marker.z() >> 4));
            rebuildWidgets();
        }));
    }

    private void rightClick(double x, double y, Marker draft) {
        var look = world == worlds.getFirst() ? ClientPlugins.get().offer(minecraft) : null;
        if (look == null) {
            edit(draft, true);
            return;
        }
        MapSession.ask(world, store -> store.known(draft.x() >> 4, draft.z() >> 4)).whenComplete((known, failed) -> minecraft.execute(() -> {
            if (minecraft.gui.screen() != this) return;
            if (known == null || !known) edit(draft, true);
            else {
                choice = new Choice(x, y, draft, look);
                rebuildWidgets();
            }
        }));
    }

    private int rows() { return Math.max(1, (height - BAR - 40) / ROW); }

    private void go(MapWorld next) {
        choosing = false;
        if (next != worlds.getFirst()) FarView.end();
        if (next == worlds.getFirst()) home();
        else {
            world = next;
            caves = next.kind == WorldKind.CAVES;
            centerX = centerZ = floorY = 0;
            MapSession.ask(next, store -> java.util.Optional.ofNullable(store.start())).thenAccept(found -> minecraft.execute(() -> {
                if (world != next || found.isEmpty()) return;
                centerX = found.get().x();
                centerZ = found.get().z();
                floorY = Caves.step(found.get().y());
            }));
        }
        rebuildWidgets();
    }

    private int gui() { return minecraft.getWindow().getGuiScale(); }
    /** Pixels per block. */
    private double scale() { return Math.scalb(1.0, zoom); }
    /** Where block 0 is, in whole pixels, so that the picture does not shimmer. */
    private double originX() { return Math.floor(width * gui() / 2.0 - centerX * scale()); }
    private double originZ() { return Math.floor(height * gui() / 2.0 - centerZ * scale()); }
    private float screenX(double x) { return (float) ((originX() + x * scale()) / gui()); }
    private float screenY(double z) { return (float) ((originZ() + z * scale()) / gui()); }
    private int blockX(double x) { return (int) Math.floor((x * gui() - originX()) / scale()); }
    private int blockZ(double y) { return (int) Math.floor((y * gui() - originZ()) / scale()); }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, width, height, caves ? Shade.ROCK : Shade.SILK);
        g.nextStratum();
        Mist.draw(g, width, height, centerX * scale() / gui(), centerZ * scale() / gui(), caves ? 0x28A08A6A : 0xA0FBF6E8);
        pages.show(world, view());
        pages.update();
        int halvings = Math.max(0, -zoom);
        for (var sheet : pages.sheets(Coords.regionOfBlock(blockX(0)), Coords.regionOfBlock(blockZ(0)), Coords.regionOfBlock(blockX(width)), Coords.regionOfBlock(blockZ(height)), halvings)) {
            float x0 = screenX((double) sheet.x() * Coords.REGION), x1 = screenX((sheet.x() + 1.0) * Coords.REGION);
            float y0 = screenY((double) sheet.z() * Coords.REGION), y1 = screenY((sheet.z() + 1.0) * Coords.REGION);
            Quads.textured(g, sheet.texture(), x0, y0, 0, 0, x0, y1, 0, 1, x1, y1, 1, 1, x1, y0, 1, 0);
        }
        g.nextStratum();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Marker pointed = widgetAt(mouseX, mouseY) ? null : markerAt(mouseX, mouseY);
        Cluster found = pointed != null || widgetAt(mouseX, mouseY) ? null : placeAt(mouseX, mouseY);
        for (var cluster : clusters()) {
            float x = screenX(cluster.x()), y = screenY(cluster.z());
            if (x < -20 || y < -20 || x > width + 20 || y > height + 20) continue;
            Icons.place(g, x, y, cluster == found ? 1.3f : 1, places, cluster);
        }
        g.nextStratum();
        names(g, found);
        g.nextStratum();
        if (AtlasConfig.get().markers()) for (Marker marker : world.markers().all()) {
            float x = screenX(marker.x() + 0.5), y = screenY(marker.z() + 0.5);
            if (x < -20 || y < -20 || x > width + 20 || y > height + 20) continue;
            Seals.draw(g, x, y, marker == pointed ? 1.3f : 1, marker);
            if (marker != pointed && zoom < 0) continue;
            label(g, Seals.name(marker), Math.round(x), Math.round(y) + 8);
        }
        g.nextStratum();
        if (world == worlds.getFirst()) live(g, mouseX, mouseY, a);
        g.nextStratum();
        if (found != null && found.size() > 1) contents(g, found);
        var viewer = minecraft.getCameraEntity();
        if (world == worlds.getFirst() && viewer != null) {
            var at = viewer.getPosition(a);
            MiniMapHud.arrow(g, screenX(at.x), screenY(at.z), viewer.getViewYRot(a) + 180, 1.2f);
            g.nextStratum();
        }
        // The rollers of the scroll.
        for (int x : new int[] {0, width - ROLLER}) {
            g.fill(x, 0, x + ROLLER, height, Plaque.WOOD);
            g.fill(x + 2, 0, x + 5, height, Plaque.LIGHT);
            for (int y : new int[] {0, height - 6}) g.fill(x, y, x + ROLLER, y + 6, 0xFFB08D3C);
        }
        foot(g, mouseX, mouseY);
        g.nextStratum();
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private List<Cluster> clusters() { return places.clusters(world.dimension, Icons.CLOSE * 1.4 * gui() / scale()); }

    private @Nullable Cluster placeAt(double x, double y) {
        for (var cluster : clusters().reversed()) if (Math.abs(screenX(cluster.x()) - x) <= Icons.SIZE / 2.0 && Math.abs(screenY(cluster.z()) - y) <= Icons.SIZE / 2.0) return cluster;
        return null;
    }

    /** The names of places, as far as there is room: none is written over another one, over an icon or over the name of a marker. */
    private void names(GuiGraphicsExtractor g, @Nullable Cluster found) {
        var taken = new java.util.ArrayList<ScreenRectangle>();
        if (AtlasConfig.get().markers()) for (Marker marker : world.markers().all()) taken.add(room(Seals.name(marker), screenX(marker.x() + 0.5), screenY(marker.z() + 0.5)));
        for (var cluster : clusters()) taken.add(new ScreenRectangle(Math.round(screenX(cluster.x())) - 5, Math.round(screenY(cluster.z())) - 5, 10, 10));
        if (found != null) {
            int x = Math.round(screenX(found.x())), y = Math.round(screenY(found.z()));
            if (found.size() == 1) label(g, name(found), x, y + 8);
            taken.add(found.size() == 1 ? room(name(found), x, y) : new ScreenRectangle(x - 60, y + 7, 120, 62));
        }
        if (zoom >= 0) for (var cluster : clusters()) {
            float x = screenX(cluster.x()), y = screenY(cluster.z());
            if (cluster == found || cluster.size() > 1 || x < -20 || y < -20 || x > width + 20 || y > height + 20) continue;
            var room = room(name(cluster), x, y);
            if (taken.stream().anyMatch(room::overlaps)) continue;
            taken.add(room);
            label(g, name(cluster), Math.round(x), Math.round(y) + 8);
        }
    }

    private Component name(Cluster cluster) { return Component.translatable(places.place(cluster.first()).kind().translationKey()); }

    private ScreenRectangle room(Component text, float x, float y) {
        int half = font.width(text) / 2 + 2;
        return new ScreenRectangle(Math.round(x) - half, Math.round(y) + 7, half * 2, 10);
    }

    /** What a number stands for, the most frequent kinds first. */
    private void contents(GuiGraphicsExtractor g, Cluster cluster) {
        var counts = new java.util.EnumMap<PlaceKind, Integer>(PlaceKind.class);
        for (int i : cluster.members()) counts.merge(places.place(i).kind(), 1, Integer::sum);
        int x = Math.round(screenX(cluster.x())), y = Math.round(screenY(cluster.z())) + 8;
        for (var entry : counts.entrySet().stream().sorted(java.util.Map.Entry.<PlaceKind, Integer>comparingByValue().reversed()).limit(6).toList()) {
            var name = Component.translatable(entry.getKey().translationKey());
            label(g, entry.getValue() == 1 ? name : Component.translatable("atlas.map.several", name, entry.getValue()), x, y);
            y += 10;
        }
    }

    private void live(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        if (FarView.open()) {
            int[] at = FarView.frame();
            int x0 = Math.round(screenX(at[0])), y0 = Math.round(screenY(at[1])), x1 = Math.round(screenX(at[2])), y1 = Math.round(screenY(at[3]));
            g.outline(x0 - 1, y0 - 1, x1 - x0 + 2, y1 - y0 + 2, 0xFF1E5A54);
            g.outline(x0, y0, x1 - x0, y1 - y0, 0xFF8FF2E4);
        }
        var icons = FarView.with(minecraft.level, LiveIcons.all());
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Icons.live(g, icons, partial, Icons.CROWD_LARGE * gui() / scale(), 1, (x, z, far) -> {
            float sx = screenX(x), sy = screenY(z);
            return sx < -20 || sy < -20 || sx > width + 20 || sy > height + 20 ? null : new float[] {sx, sy};
        });
        g.nextStratum();
        int notes = 0;
        for (var icon : icons) {
            float x = screenX(icon.x(partial)), y = screenY(icon.z(partial));
            // Several of them close together are listed below each other.
            if (icon.note() != null && !icon.far() && Math.abs(x - mouseX) <= 5 && Math.abs(y - mouseY) <= 5) {
                if (notes++ < 6) label(g, icon.note(), mouseX, mouseY + 1 + 10 * notes);
                continue;
            }
            if (icon.sign() != Sign.DOT && (icon.far() && zoom >= 0 || Math.abs(x - mouseX) <= Icons.SIZE / 2.0 && Math.abs(y - mouseY) <= Icons.SIZE / 2.0))
                label(g, icon.name(), Math.round(x), Math.round(y) + 9);
        }
    }

    private void label(GuiGraphicsExtractor g, Component text, int x, int y) {
        int half = font.width(text) / 2 + 2;
        g.fill(x - half, y - 1, x + half, y + 9, 0xB0F4EAD2);
        g.text(font, text, x - half + 2, y, Plaque.DARK, false);
    }

    /** The line at the bottom: what is below the mouse, and what one can do there. */
    private void foot(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int y = height - 16;
        g.fill(ROLLER, y, width - ROLLER, height, 0xD0E4D8BC);
        g.fill(ROLLER, y, width - ROLLER, y + 1, Plaque.WOOD);
        int x = blockX(mouseX), z = blockZ(mouseY);
        ask(x, z);
        Component where = Component.literal(x + ", " + z);
        if (spot != null && answered == Coords.key(x, z)) {
            where = Component.translatable("atlas.map.spot", x, spot.y(), z);
            var biome = MiniMapHud.biome(spot.biome());
            if (!biome.getString().isEmpty()) where = Component.translatable("atlas.map.spot_biome", where, biome);
        }
        g.text(font, where, ROLLER + 6, y + 5, Plaque.DARK, false);
        var hint = Component.translatable(MapActions.mayTravel(minecraft) ? "atlas.map.hint_travel" : "atlas.map.hint");
        int left = width - ROLLER - 6 - font.width(hint);
        if (left > ROLLER + 14 + font.width(where)) g.text(font, hint, left, y + 5, 0xFF7A6242, false);
    }

    /** One question at a time: the background thread has pages to paint. */
    private void ask(int x, int z) {
        long at = Coords.key(x, z);
        if (asking || asked == at && askedView == view()) return;
        asking = true;
        asked = at;
        askedView = view();
        int height = askedView;
        MapSession.ask(world, store -> java.util.Optional.ofNullable(store.spot(x, z, height))).whenComplete((found, failed) -> minecraft.execute(() -> {
            asking = false;
            answered = at;
            spot = found == null ? null : found.orElse(null);
        }));
    }

    private boolean widgetAt(double x, double y) { return getChildAt(x, y).isPresent() || y > height - 16; }

    private @Nullable Marker markerAt(double x, double y) {
        if (!AtlasConfig.get().markers()) return null;
        for (Marker marker : world.markers().all().reversed())
            if (Math.abs(screenX(marker.x() + 0.5) - x) <= Seals.SIZE / 2.0 && Math.abs(screenY(marker.z() + 0.5) - y) <= Seals.SIZE / 2.0) return marker;
        return null;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (widgetAt(event.x(), event.y())) return false;
        setFocused(null);
        if (choosing || choice != null) {
            choosing = false;
            choice = null;
            rebuildWidgets();
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            Marker marker = markerAt(event.x(), event.y());
            if (marker != null) edit(marker, false);
            else {
                int x = blockX(event.x()), z = blockZ(event.y());
                rightClick(event.x(), event.y(), MapActions.draft(world, x, floor(x, z).orElse(minecraft.player.getBlockY() - 1) + 1, z));
            }
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        dragging = true;
        dragged = 0;
        return true;
    }

    private void edit(Marker marker, boolean fresh) { minecraft.gui.setScreen(new MarkerScreen(this, world, marker, fresh)); }

    /** The height of a place, if it is known by now. */
    private OptionalInt floor(int x, int z) { return spot != null && answered == Coords.key(x, z) && askedView == view() ? OptionalInt.of(spot.y()) : OptionalInt.empty(); }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        dragged += Math.abs(dx) + Math.abs(dy);
        centerX -= dx * gui() / scale();
        centerZ -= dy * gui() / scale();
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (!dragging) return super.mouseReleased(event);
        dragging = false;
        if (dragged > CLICK) return true;
        Marker marker = markerAt(event.x(), event.y());
        if (marker != null) edit(marker, false);
        else if (MapActions.mayTravel(minecraft)) {
            int x = blockX(event.x()), z = blockZ(event.y());
            MapActions.travel(world, view(), x, z, floor(x, z));
            onClose();
        }
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (choosing && x < ROLLER + 150) {
            firstWorld -= (int) Math.signum(scrollY);
            rebuildWidgets();
            return true;
        }
        int next = Math.clamp(zoom + (int) Math.signum(scrollY), FARTHEST, CLOSEST);
        if (next == zoom) return true;
        if (choice != null) {
            choice = null;
            rebuildWidgets();
        }
        // The place below the mouse stays there.
        double px = x * gui() - width * gui() / 2.0, py = y * gui() - height * gui() / 2.0;
        centerX += px / scale() - px / Math.scalb(1.0, next);
        centerZ += py / scale() - py / Math.scalb(1.0, next);
        zoom = next;
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) { return close.pressed(event) || super.keyPressed(event); }

    @Override public boolean keyReleased(KeyEvent event) {
        if (!close.released(event)) return super.keyReleased(event);
        onClose();
        return true;
    }

    @Override public void removed() {
        pages.close();
        choice = null;
        FarView.end();
    }
    @Override public boolean isPauseScreen() { return false; }

    /** Which height of the caves is shown: the top of the slider is the top of the world. */
    private final class Heights extends AbstractWidget {
        private final int lowest, highest;

        Heights() {
            super(BigMapScreen.this.width - ROLLER - 24, 34, 18, BigMapScreen.this.height - 70, Component.translatable("atlas.map.height"));
            boolean here = world == worlds.getFirst();
            var level = minecraft.level;
            lowest = here ? level.getMinY() : world.dimension.identifier().getNamespace().equals("minecraft") && world.kind == WorldKind.CAVES ? 0 : -64;
            highest = here ? level.getMaxY() : world.kind == WorldKind.CAVES ? 128 : 320;
        }

        private int y(int height) { return getY() + 4 + Math.round((float) (highest - height) / (highest - lowest) * (this.height - 8)); }

        private void set(double y) {
            floorY = Caves.step((int) Math.round(Math.clamp(highest - (y - getY() - 4) / (this.height - 8) * (highest - lowest), lowest, highest)));
        }

        @Override public void onClick(MouseButtonEvent event, boolean doubleClick) { set(event.y()); }
        @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) { set(event.y()); }

        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            int middle = getX() + width / 2;
            g.fill(middle - 2, getY(), middle + 2, getY() + this.height, Plaque.DARK);
            g.fill(middle - 1, getY() + 1, middle + 1, getY() + this.height - 1, Plaque.LIGHT);
            if (world == worlds.getFirst()) {
                int self = y(minecraft.getCameraEntity().getBlockY() - 1);
                g.fill(middle - 5, self, middle + 5, self + 1, 0xFFE23B2E);
            }
            int at = y(floorY);
            g.fill(middle - 7, at - 4, middle + 7, at + 4, Plaque.DARK);
            g.fill(middle - 6, at - 3, middle + 6, at + 3, isHovered() ? Plaque.LIT : 0xFFB3352B);
            var text = Component.literal("Y " + floorY);
            g.fill(getX() - font.width(text) - 6, at - 6, getX(), at + 5, 0xD0E4D8BC);
            g.text(font, text, getX() - font.width(text) - 3, at - 4, Plaque.DARK, false);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    /** For the game tests: whether everything in sight has been painted. */
    public boolean settled() { return pages.settled(); }
    public List<MapWorld> worlds() { return worlds; }
    public MapWorld world() { return world; }
    public void select(MapWorld next) { go(next); }
    public int look() { return view(); }
    public void look(int height) {
        floorY = Caves.step(height);
        caves = true;
        rebuildWidgets();
    }
    /** Where a block is on the screen. */
    public double[] at(int x, int z) { return new double[] {screenX(x + 0.5), screenY(z + 0.5)}; }
}
