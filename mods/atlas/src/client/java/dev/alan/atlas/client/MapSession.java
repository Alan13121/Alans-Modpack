package dev.alan.atlas.client;

import dev.alan.atlas.AtlasPayloads;
import dev.alan.atlas.map.CaveChunk;
import dev.alan.atlas.map.Caves;
import dev.alan.atlas.map.ChunkSample;
import dev.alan.atlas.map.Column;
import dev.alan.atlas.map.Coords;
import dev.alan.atlas.map.MapStore;
import dev.alan.atlas.map.Markers;
import dev.alan.atlas.map.Surface;
import dev.alan.atlas.map.WorldKind;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** The map of the world the player is in, from entering it to leaving it. Main thread, except where it says otherwise. */
public final class MapSession {
    /** Time per tick for reading chunks. A tick is 50 ms, so this is lost among the frames. */
    private static final long BUDGET = 500_000;
    private static final int SAVE_EVERY = 20 * 30;
    /** Ticks it takes to believe that the player has gone into a cave or come out, and how much rock has to be above. */
    private static final int GOING_IN = 20, COMING_OUT = 10, ROCK = 4;
    /** Ticks somebody has to be alive before coming back to a place counts: the first ones may still be at the old position. */
    private static final int AWAKE = 20;
    static final int[] PALETTE = new int[64];
    static { for (int i = 0; i < PALETTE.length; i++) PALETTE[i] = MapColor.byId(i).col; }

    private static @Nullable MapSession current;

    /** A chunk's finished colours, on the way to the texture. @param view what they show, see {@link #view} */
    record Tile(int x, int z, int view, int[] pixels) {}

    final ClientLevel level;
    public final MapWorld world;
    final CaveReader caves = new CaveReader(this);
    private final Surface surface = new Surface();
    /** Chunks that look different from what the map says, or may do so. */
    private final LongLinkedOpenHashSet waiting = new LongLinkedOpenHashSet();
    /** Filled by the background thread, emptied by the minimap. At most one for each place in the texture: a newer one replaces it. */
    final ConcurrentHashMap<Integer, Tile> tiles = new ConcurrentHashMap<>();
    /** The chunk in the middle of the minimap. */
    private volatile long middle = Long.MIN_VALUE;
    /** The height the minimap looks at, or {@link Caves#SURFACE}. */
    private volatile int view = Caves.SURFACE;
    private boolean inside;
    private int age, undecided, alive;
    private @Nullable BlockPos ground;

    private MapSession(Minecraft client, ClientLevel level) {
        this.level = level;
        world = MapWorld.of(client, level);
    }

    public static @Nullable MapSession current() { return current; }

    /** The session that goes with the client's level, begun if necessary. */
    static @Nullable MapSession follow(Minecraft client) {
        if (current != null && current.level != client.level) {
            current.close();
            current = null;
        }
        if (current == null && client.level != null) current = new MapSession(client, client.level);
        return current;
    }

    /** Leaves the world and waits for the files to be written: the player may delete or copy the save next. */
    static void end() {
        if (current != null) current.close();
        current = null;
        FoundPlaces.clear();
        LiveIcons.clear();
        MapWorker.finish();
    }

    private void close() { MapWorker.run(world.store::save); }

    void changed(int chunkX, int chunkZ) { if (world.kind != WorldKind.CAVES) waiting.add(Coords.key(chunkX, chunkZ)); }

    void loaded(int chunkX, int chunkZ) {
        changed(chunkX, chunkZ);
        caves.changed(chunkX, chunkZ);
    }

    /** The last chance to see what the chunk looks like. */
    void leaving(LevelChunk chunk) { if (waiting.remove(Coords.key(chunk.getPos().x(), chunk.getPos().z()))) read(chunk); }

    void tick(Minecraft client) {
        if (++age % SAVE_EVERY == 0) MapWorker.run(world.store::save);
        life(client);
        var viewer = client.getCameraEntity();
        if (viewer != null && viewer.level() == level) look(viewer.blockPosition());
        if (waiting.isEmpty()) return;
        long start = System.nanoTime();
        do {
            long key = waiting.removeFirstLong();
            if (level.getChunkSource().getChunk(Coords.keyX(key), Coords.keyZ(key), ChunkStatus.FULL, false) instanceof LevelChunk chunk && !chunk.isEmpty()) read(chunk);
        } while (!waiting.isEmpty() && System.nanoTime() - start < BUDGET);
        MapCost.reading(System.nanoTime() - start);
    }

    /** Remembers where the player dies, and forgets it when they are back. */
    private void life(Minecraft client) {
        var player = client.player;
        if (player == null || player.level() != level) return;
        if (player.isDeadOrDying()) {
            if (alive > 0) {
                // Nobody gets back to a place in the void.
                var at = player.getBlockY() < level.getMinY() && ground != null ? ground : player.blockPosition();
                world.markers(world.markers().withDeath(at.getX(), at.getY(), at.getZ()));
            }
            alive = 0;
            return;
        }
        alive++;
        if (player.onGround()) ground = player.blockPosition();
        if (alive <= AWAKE || age % 5 != 0) return;
        Markers left = world.markers().visited(player.getX(), player.getY(), player.getZ());
        if (left == world.markers()) return;
        world.markers(left);
        Deeds.done(AtlasPayloads.Deed.RETURN);
    }

    /** Decides between caves and the surface, and at which height. */
    private void look(BlockPos at) {
        var wanted = AtlasConfig.get().caves();
        boolean now = world.kind == WorldKind.CAVES || switch (wanted) {
            case CAVES -> true;
            case SURFACE -> false;
            case AUTO -> covered(at);
        };
        if (now == inside) undecided = 0;
        else if (world.kind == WorldKind.CAVES || wanted != AtlasConfig.Caving.AUTO || ++undecided >= (now ? GOING_IN : COMING_OUT)) {
            inside = now;
            undecided = 0;
        }
        view = inside ? Caves.view(view, at.getY() - 1) : Caves.SURFACE;
        if (inside) caves.tick(level, at);
    }

    private boolean covered(BlockPos at) {
        if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - at.getY() < 2 + ROCK) return false;
        return !level.dimensionType().hasSkyLight() || level.getBrightness(LightLayer.SKY, at.above()) == 0;
    }

    /** What the minimap shows. */
    public int view() { return view; }

    private void read(LevelChunk chunk) { take(surface.sample(chunk)); }

    /** Puts a chunk on the map. */
    void take(ChunkSample sample) {
        MapWorker.run(() -> { if (world.store.apply(sample)) painted(Coords.key(sample.x(), sample.z()), false); });
    }

    /** Background thread: a chunk has changed. The shade and the outlines at the edges of the next ones depend on it. */
    void painted(long chunk, boolean underground) {
        int x = Coords.keyX(chunk), z = Coords.keyZ(chunk);
        world.changes.merge(Coords.key(Coords.regionOfChunk(x), Coords.regionOfChunk(z)), 1, Integer::sum);
        if (underground != (view != Caves.SURFACE)) return;
        paint(x, z);
        paint(x + 1, z);
        paint(x, z + 1);
        if (!underground) return;
        paint(x - 1, z);
        paint(x, z - 1);
    }

    public boolean shows(ClientLevel in) { return level == in; }
    /** Whether there is a sky that ends the caves. */
    public boolean underSky() { return world.kind != WorldKind.CAVES; }

    /** Puts caves on the map that the player need not have a way to. */
    public void write(CaveChunk.Copy copy, CaveChunk.Within within) {
        MapWorker.run(() -> {
            var chunk = copy.reduce();
            var before = world.store.floors(chunk.x(), chunk.z());
            var now = chunk.over(before, within);
            if ((now.length > 0 || before != Caves.NONE) && world.store.apply(chunk.x(), chunk.z(), now)) painted(Coords.key(chunk.x(), chunk.z()), true);
        });
    }

    /** All caves of a chunk as the server sees them now. */
    void take(AtlasPayloads.Floors floors) {
        MapWorker.run(() -> { if (world.store.apply(floors.x(), floors.z(), floors.floors())) painted(Coords.key(floors.x(), floors.z()), true); });
    }

    void center(int chunkX, int chunkZ) { middle = Coords.key(chunkX, chunkZ); }

    /** Asks for a chunk that has come into the minimap's reach. */
    void request(int chunkX, int chunkZ) { MapWorker.run(() -> paint(chunkX, chunkZ)); }

    /** Background thread. What is out of reach is asked for again when it comes closer. */
    private void paint(int x, int z) {
        long at = middle;
        int height = view;
        if (at == Long.MIN_VALUE || Math.abs(x - Coords.keyX(at)) > MiniMap.REACH || Math.abs(z - Coords.keyZ(at)) > MiniMap.REACH) return;
        tiles.put(Coords.cell(x, z), new Tile(x, z, height, world.store.paint(x, z, PALETTE, height)));
    }

    /** Forgets everything about this world, and begins again with what is around the player. */
    void clear(Minecraft client) {
        world.markers(Markers.NONE);
        MapWorker.run(() -> {
            world.store.clear();
            tiles.clear();
        });
        world.changes.replaceAll((region, count) -> count + 1);
        int reach = client.options.getEffectiveRenderDistance() + 1;
        var at = client.player.chunkPosition();
        for (int z = at.z() - reach; z <= at.z() + reach; z++) for (int x = at.x() - reach; x <= at.x() + reach; x++) {
            loaded(x, z);
        }
        MiniMap.again();
    }

    /** Asks the background thread, once everything seen so far has been drawn. */
    <T> CompletableFuture<T> ask(Function<MapStore, T> question) { return ask(world, question); }

    static <T> CompletableFuture<T> ask(MapWorld world, Function<MapStore, T> question) {
        var answer = new CompletableFuture<T>();
        MapWorker.run(() -> {
            try {
                answer.complete(question.apply(world.store));
            } catch (RuntimeException e) {
                answer.completeExceptionally(e);
            }
        });
        return answer;
    }

    /** What the map says about a place from above. */
    public CompletableFuture<Byte> look(int x, int z) { return ask(store -> store.column(x, z)); }

    /** The heights of the cave floors known there. */
    public CompletableFuture<int[]> floors(int x, int z) {
        return ask(store -> java.util.Arrays.stream(store.floors(x >> 4, z >> 4)).filter(f -> Caves.column(f) == ChunkSample.index(x, z)).map(Caves::y).toArray());
    }

    /** Whether everything around has been read. */
    public boolean settled() { return waiting.isEmpty() && (!inside || caves.settled()); }

    public CompletableFuture<Integer> regionsInMemory() { return ask(MapStore::loaded); }

    /** Whether somebody has been there. */
    public static boolean known(byte column) { return column != Column.UNKNOWN; }
}
