package dev.alan.atlas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.alan.atlas.map.Coords;
import dev.alan.atlas.map.MapStore;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.gui.render.TextureSetup;
import org.jspecify.annotations.Nullable;

/** The large map's textures, one for each region in sight. Painted in the background, and given back when they have been out of sight for long. */
final class Pages implements AutoCloseable {
    /** Asked for at the same time: few, so that what one has scrolled away from is not painted first. */
    private static final int AT_ONCE = 4;
    /** Pixels put into textures per frame, and pixels kept when out of sight. */
    private static final int PER_FRAME = 2 * Coords.REGION * Coords.REGION, KEPT = 48 * Coords.REGION * Coords.REGION;
    /** A map that is being walked on is painted again, but not all the time. */
    private static final long AGAIN = 1_000_000_000L;

    private record Key(int x, int z, int halvings) {}
    private record Painted(Key key, int generation, int version, int size, @Nullable ByteBuffer pixels) {}

    private static final class Page {
        @Nullable GpuTexture texture;
        @Nullable GpuTextureView view;
        int size, version = -1;
        long seen, asked;
        boolean waiting;
        void close() {
            if (view != null) view.close();
            if (texture != null) texture.close();
            view = null;
            texture = null;
        }
    }

    private final Map<Key, Page> pages = new HashMap<>();
    private final ConcurrentLinkedQueue<Painted> painted = new ConcurrentLinkedQueue<>();
    private volatile int generation;
    private MapWorld world;
    private int view, waiting;
    private long frame, looked;
    private Set<Long> known = Set.of();
    private boolean listing;

    /** Shows another world, or another height of it. */
    void show(MapWorld world, int view) {
        if (this.world == world && this.view == view) return;
        boolean elsewhere = this.world != world;
        this.world = world;
        this.view = view;
        generation++;
        waiting = 0;
        for (Page page : pages.values()) {
            page.waiting = false;
            page.version = -1;
            page.asked = 0;
        }
        if (!elsewhere) return;
        close();
        known = Set.of();
        looked = 0;
    }

    /** Whether everything asked for is there. */
    boolean settled() { return waiting == 0 && painted.isEmpty() && !listing && looked != 0; }

    /** Once per frame, before drawing. */
    void update() {
        frame++;
        long now = System.nanoTime();
        if (!listing && (looked == 0 || now - looked > 2 * AGAIN)) {
            listing = true;
            var asked = world;
            MapSession.ask(world, MapStore::known).thenAccept(set -> net.minecraft.client.Minecraft.getInstance().execute(() -> {
                listing = false;
                if (asked != world) return;
                known = set;
                looked = System.nanoTime();
            }));
        }
        int left = PER_FRAME;
        for (Painted next; left > 0 && (next = painted.poll()) != null; ) {
            if (next.generation != generation) continue;
            waiting--;
            Page page = pages.get(next.key);
            if (page == null) continue;
            page.waiting = false;
            page.version = next.version;
            left -= next.size * next.size;
            put(page, next);
        }
        int kept = 0;
        for (Page page : pages.values()) kept += page.size * page.size;
        if (kept <= KEPT) return;
        var old = new ArrayList<>(pages.entrySet());
        old.sort(Comparator.comparingLong(e -> e.getValue().seen));
        for (var entry : old) {
            if (kept <= KEPT || entry.getValue().seen >= frame - 1) break;
            if (entry.getValue().waiting) continue;
            kept -= entry.getValue().size * entry.getValue().size;
            entry.getValue().close();
            pages.remove(entry.getKey());
        }
    }

    record Sheet(int x, int z, TextureSetup texture) {}

    /** What there is to draw between these regions. Asks for the rest, the middle first. */
    List<Sheet> sheets(int left, int top, int right, int bottom, int halvings) {
        long now = System.nanoTime();
        var sheets = new ArrayList<Sheet>();
        var wanted = new ArrayList<Key>();
        for (long region : known) {
            int x = Coords.keyX(region), z = Coords.keyZ(region);
            if (x < left || x > right || z < top || z > bottom) continue;
            var key = new Key(x, z, halvings);
            Page page = pages.computeIfAbsent(key, k -> new Page());
            page.seen = frame;
            if (!page.waiting && page.version != world.changes.getOrDefault(region, 0) && (page.version < 0 || now - page.asked > AGAIN)) wanted.add(key);
            for (int other = halvings; page.view == null && other <= halvings + MapStore.HALVINGS; other++) page = pages.getOrDefault(new Key(x, z, other % (MapStore.HALVINGS + 1)), page);
            page.seen = frame;
            if (page.view != null) sheets.add(new Sheet(x, z, TextureSetup.singleTexture(page.view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST))));
        }
        int middleX = left + right, middleZ = top + bottom;
        wanted.sort(Comparator.comparingInt(k -> Math.abs(2 * k.x - middleX) + Math.abs(2 * k.z - middleZ)));
        for (Key key : wanted) {
            if (waiting >= AT_ONCE * (1 << halvings)) break;
            ask(key, now);
        }
        return sheets;
    }

    private void ask(Key key, long now) {
        Page page = pages.get(key);
        page.waiting = true;
        page.asked = now;
        waiting++;
        int asked = generation, height = view, version = world.changes.getOrDefault(Coords.key(key.x, key.z), 0), size = Coords.REGION >> key.halvings;
        var store = world.store;
        MapWorker.run(() -> {
            if (asked != generation) return;
            ByteBuffer pixels = null;
            try {
                int[] picture = store.picture(key.x, key.z, MapSession.PALETTE, height, key.halvings);
                if (picture != null) {
                    pixels = ByteBuffer.allocateDirect(size * size * 4).order(ByteOrder.LITTLE_ENDIAN);
                    for (int argb : picture) pixels.putInt(MiniMap.rgba(argb));
                    pixels.flip();
                }
            } finally {
                painted.add(new Painted(key, asked, version, size, pixels));
            }
        });
    }

    private static void put(Page page, Painted next) {
        if (next.pixels == null) {
            page.close();
            page.size = 0;
            return;
        }
        var device = RenderSystem.getDevice();
        if (page.texture == null) {
            page.size = next.size;
            page.texture = device.createTexture("Atlas page", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, next.size, next.size, 1, 1);
            page.view = device.createTextureView(page.texture);
        }
        device.createCommandEncoder().writeToTexture(page.texture, next.pixels, 0, 0, 0, 0, next.size, next.size);
    }

    @Override public void close() {
        pages.values().forEach(Page::close);
        pages.clear();
        generation++;
        waiting = 0;
    }
}
