package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.sense.Foe;
import dev.alan.cultivation.sense.SenseKind;
import dev.alan.cultivation.sense.Senses;
import dev.alan.cultivation.sense.Sensing;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The wave of the spirit sense and what it has touched, on the own screen only. The server says how far it goes; everything it finds is what the client
 * already knows of, so nothing is ever loaded for it.
 */
public final class SpiritSense {
    /** @param at the tick it was touched in */
    public record Touched(Entity entity, SenseKind kind, long at) {}
    /** @param at the tick the wave gets there */
    public record Block(BlockPos pos, SenseKind kind, long at) {}

    /** One press of the key. The sections are sorted, the closest first. */
    private record Wave(Vec3 from, int range, int kinds, long start, long[] sections, long[] chunks) {}
    /** A section taken out of the world, to be gone through in the background. */
    private record Copy(int x, int y, int z, PalettedContainer<BlockState> states) {}
    private record Found(Wave wave, List<Block> blocks) {}

    /** More outlines of one kind than this at once would only be a tangle. The closest are found first. */
    private static final int MOST = 256, RECHECK = 10;
    /** Enemies with their life written above them: the closest, so that one can read it. */
    private static final int LINES = 40;
    private static final Map<BlockState, SenseKind> KINDS = new ConcurrentHashMap<>();
    private static final Set<BlockState> NOTHING = ConcurrentHashMap.newKeySet();
    /** Leaving the window this soon after the key means that it was not meant for the game, but to switch to another window. */
    private static final int SWITCHING = 20;

    private static final Int2ObjectOpenHashMap<Touched> ENTITIES = new Int2ObjectOpenHashMap<>();
    private static final Map<BlockPos, Block> BLOCKS = new HashMap<>();
    private static @Nullable ClientLevel level;
    private static @Nullable Wave wave;
    private static final int[] COUNTS = new int[SenseKind.values().length];
    /** Filled in the background, one task after the other, so that the closest stay first. */
    private static final ConcurrentLinkedQueue<Found> FOUND = new ConcurrentLinkedQueue<>();
    private static CompletableFuture<?> looking = CompletableFuture.completedFuture(null);
    private static volatile long background;
    private static Int2ObjectOpenHashMap<Foe> foes = new Int2ObjectOpenHashMap<>();
    private static int scanned, mapped;
    private static long now, started = -1;
    private static boolean inWindow;
    private static long costAll, costWorst;
    private SpiritSense() {}

    static void clear() {
        ENTITIES.clear();
        BLOCKS.clear();
        FOUND.clear();
        foes.clear();
        wave = null;
        level = null;
    }

    static void begin(Minecraft client, CultivationPayloads.Sensed sensed) {
        var viewer = client.getCameraEntity();
        if (client.level == null || viewer == null) return;
        if (level != client.level) clear();
        level = client.level;
        costAll = costWorst = 0;
        long begin = System.nanoTime();
        // What an earlier wave has found stays lit until its time is over, or until this one renews it.
        var from = viewer.getEyePosition();
        wave = new Wave(from, sensed.range(), sensed.kinds(), now, wants(sensed.kinds()) ? sections(level, from, sensed.range()) : new long[0],
            SenseKind.CAVE.in(sensed.kinds()) && AtlasLink.LOADED ? chunks(from, sensed.range()) : new long[0]);
        scanned = mapped = 0;
        background = 0;
        started = now;
        inWindow = client.isWindowActive();
        cost(begin);
        client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7f, 0.6f));
    }

    static void tick(Minecraft client) {
        if (level == null) return;
        if (client.level != level || client.player == null || !client.player.isAlive()) {
            clear();
            return;
        }
        if (wave != null && inWindow && now - wave.start < SWITCHING && !client.isWindowActive()) {
            clear();
            return;
        }
        if (client.isPaused()) return;
        now++;
        if (wave != null) {
            long begin = System.nanoTime();
            int age = (int) (now - wave.start);
            var copies = new ArrayList<Copy>();
            for (int due = Senses.due(age, wave.sections.length); scanned < due; scanned++) copy(level, wave, wave.sections[scanned], copies);
            if (!copies.isEmpty()) {
                var asked = wave;
                looking = looking.thenRunAsync(() -> look(asked, copies), Util.backgroundExecutor()).exceptionally(e -> {
                    CultivationMod.LOG.error("The spirit sense has lost its way", e);
                    return null;
                });
            }
            for (int due = Senses.due(age, wave.chunks.length); mapped < due; mapped++) {
                var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(wave.chunks[mapped]), ChunkPos.getZ(wave.chunks[mapped]));
                if (chunk != null) AtlasLink.caves(level, chunk, wave.from, wave.range);
            }
            touch(client, wave, age);
            cost(begin);
            if (age >= Senses.WAVE) wave = null;
        }
        take();
        ENTITIES.values().removeIf(t -> now - t.at >= Senses.STAYS || t.entity.isRemoved() || kind(client, t.entity) == null);
        boolean check = now % RECHECK == 0;
        BLOCKS.values().removeIf(b -> now - b.at >= Senses.STAYS || check && kind(level.getBlockState(b.pos)) != b.kind);
        try (var ignored = client.collectPerTickGizmos()) {
            for (Block block : BLOCKS.values()) if (block.at <= now) Gizmos.cuboid(block.pos, GizmoStyle.stroke(block.kind.color, 3)).setAlwaysOnTop();
            lines(client);
        }
    }

    private static void cost(long begin) {
        long took = System.nanoTime() - begin;
        costAll += took;
        costWorst = Math.max(costWorst, took);
    }

    /** Whatever the front of the wave has passed since the last tick, wherever it is by now. */
    private static void touch(Minecraft client, Wave wave, int age) {
        double front = Senses.front(age, wave.range), behind = Senses.front(age - 1, wave.range) - 2;
        for (Entity entity : level.entitiesForRendering()) {
            double distance = Math.sqrt(entity.distanceToSqr(wave.from));
            if (distance > front || distance < behind) continue;
            SenseKind kind = kind(client, entity);
            if (kind != null && kind.in(wave.kinds)) ENTITIES.put(entity.getId(), new Touched(entity, kind, now));
        }
    }

    /** What this is to the spirit sense, or null when it says nothing about it. */
    private static @Nullable SenseKind kind(Minecraft client, Entity entity) {
        if (entity.getId() < 0 || entity == client.player || entity == client.getCameraEntity() || client.player.isPassenger() && entity == client.player.getRootVehicle()) return null;
        return Sensing.of(entity);
    }

    // --- what the server knows of enemies

    static void foes(List<Foe> all) {
        var next = new Int2ObjectOpenHashMap<Foe>();
        for (Foe foe : all) next.put(foe.id(), foe);
        foes = next;
    }

    /** The life of an enemy and whom it is after, if the player's realm is high enough to know. */
    public static @Nullable Foe foe(Entity entity) {
        var touched = foes.isEmpty() ? null : ENTITIES.get(entity.getId());
        return touched != null && touched.entity == entity && touched.kind == SenseKind.ENEMY ? foes.get(entity.getId()) : null;
    }

    private static void lines(Minecraft client) {
        if (foes.isEmpty()) return;
        var eye = client.getCameraEntity().getEyePosition();
        ENTITIES.values().stream().filter(t -> foe(t.entity) != null).sorted(Comparator.comparingDouble(t -> t.entity.distanceToSqr(eye))).limit(LINES).forEach(t -> {
            var foe = foe(t.entity);
            // As large from far away as from near by, or nobody could read it.
            float scale = (float) Math.max(0.4, Math.sqrt(t.entity.distanceToSqr(eye)) * 0.05);
            Gizmos.billboardText(foe.line().getString(), t.entity.position().add(0, t.entity.getBbHeight() + 0.25 + scale, 0), TextGizmo.Style.forColorAndCentered(foe.you() ? 0xFFFFB03A : 0xFFFFE4DE).withScale(scale)).setAlwaysOnTop();
        });
    }

    // --- blocks

    /** Every section in reach, as its distance above its place among those in reach. */
    private static long[] sections(ClientLevel level, Vec3 from, int range) {
        int cx = SectionPos.blockToSectionCoord(from.x), cy = SectionPos.blockToSectionCoord(from.y), cz = SectionPos.blockToSectionCoord(from.z), reach = (range >> 4) + 1;
        long[] out = new long[(2 * reach + 1) * (2 * reach + 1) * level.getSectionsCount()];
        int count = 0;
        for (int x = cx - reach; x <= cx + reach; x++) for (int z = cz - reach; z <= cz + reach; z++) {
            double flat = square(from.x, x) + square(from.z, z);
            if (flat > (double) range * range) continue;
            for (int y = Math.max(level.getMinSectionY(), cy - reach); y <= Math.min(level.getMaxSectionY(), cy + reach); y++) {
                double distance = flat + square(from.y, y);
                if (distance <= (double) range * range) out[count++] = (long) distance << 32 | (x - cx + 128) << 16 | (y - cy + 128) << 8 | z - cz + 128;
            }
        }
        out = Arrays.copyOf(out, count);
        Arrays.sort(out);
        return out;
    }

    private static boolean wants(int kinds) { return SenseKind.CHEST.in(kinds) || SenseKind.ORE.in(kinds) || SenseKind.PLANT.in(kinds); }

    /** Every chunk in reach, the closest first. */
    private static long[] chunks(Vec3 from, int range) {
        int cx = SectionPos.blockToSectionCoord(from.x), cz = SectionPos.blockToSectionCoord(from.z), reach = (range >> 4) + 1;
        return ChunkPos.rangeClosed(new ChunkPos(cx, cz), reach).filter(c -> square(from.x, c.x()) + square(from.z, c.z()) <= (double) range * range)
            .sorted(Comparator.comparingDouble(c -> square(from.x, c.x()) + square(from.z, c.z()))).mapToLong(ChunkPos::pack).toArray();
    }

    /** How far it is, along one axis, from a point to the closest side of a section, squared. */
    private static double square(double from, int section) {
        double low = section << 4, off = Math.max(0, Math.max(low - from, from - low - 16));
        return off * off;
    }

    /** Null for what is of no interest. Tags take long to ask, so each state is asked for once. */
    private static @Nullable SenseKind kind(BlockState state) {
        var known = KINDS.get(state);
        if (known != null || NOTHING.contains(state)) return known;
        var kind = Sensing.of(state);
        if (kind == null) NOTHING.add(state);
        else KINDS.put(state, kind);
        return kind;
    }

    /** Tags may be others in the next world. */
    static void forget() {
        KINDS.clear();
        NOTHING.clear();
    }

    private static void copy(ClientLevel level, Wave wave, long packed, List<Copy> out) {
        int x = SectionPos.blockToSectionCoord(wave.from.x) + (int) (packed >> 16 & 255) - 128, y = SectionPos.blockToSectionCoord(wave.from.y) + (int) (packed >> 8 & 255) - 128,
            z = SectionPos.blockToSectionCoord(wave.from.z) + (int) (packed & 255) - 128;
        var chunk = level.getChunkSource().getChunkNow(x, z);
        if (chunk == null) return;
        var section = chunk.getSections()[level.getSectionIndexFromSectionY(y)];
        // Most sections hold nothing of interest, and say so without being gone through.
        if (section.hasOnlyAir() || !section.maybeHas(state -> wanted(wave, state) != null)) return;
        out.add(new Copy(x, y, z, section.getStates().copy()));
    }

    private static @Nullable SenseKind wanted(Wave wave, BlockState state) {
        var kind = kind(state);
        return kind != null && kind.in(wave.kinds) ? kind : null;
    }

    /** In the background. */
    private static void look(Wave wave, List<Copy> copies) {
        long begin = System.nanoTime();
        var blocks = new ArrayList<Block>();
        for (Copy copy : copies) for (int dy = 0; dy < 16; dy++) for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
            var kind = wanted(wave, copy.states.get(dx, dy, dz));
            if (kind == null) continue;
            var pos = new BlockPos((copy.x << 4) + dx, (copy.y << 4) + dy, (copy.z << 4) + dz);
            double distance = Math.sqrt(pos.distToCenterSqr(wave.from));
            if (distance <= wave.range) blocks.add(new Block(pos, kind, wave.start + Senses.arrival(distance, wave.range)));
        }
        if (!blocks.isEmpty()) FOUND.add(new Found(wave, blocks));
        background += System.nanoTime() - begin;
    }

    private static void take() {
        if (FOUND.isEmpty()) return;
        Arrays.fill(COUNTS, 0);
        for (Block block : BLOCKS.values()) COUNTS[block.kind.ordinal()]++;
        int cleared = 0;
        for (Found next; (next = FOUND.poll()) != null; ) {
            var found = next;
            for (Block block : found.blocks) cleared = take(found.wave, block, cleared);
        }
    }

    /** @param cleared the kinds that have made room already, as bits */
    private static int take(Wave wave, Block block, int cleared) {
        var old = BLOCKS.get(block.pos);
        int kind = block.kind.ordinal();
        if (old == null && COUNTS[kind] >= MOST && (cleared >> kind & 1) == 0) {
            // What was found from somewhere else makes room for what is close by now.
            cleared |= 1 << kind;
            BLOCKS.values().removeIf(b -> b.kind == block.kind && b.at < wave.start);
            COUNTS[kind] = (int) BLOCKS.values().stream().filter(b -> b.kind == block.kind).count();
        }
        if (old == null && COUNTS[kind] >= MOST) return cleared;
        if (old == null) COUNTS[kind]++;
        // Already lit by the wave before: it stays so, only for longer.
        BLOCKS.put(block.pos, new Block(block.pos, block.kind, old != null && old.at <= now ? now : Math.max(now, block.at)));
        return cleared;
    }

    // --- for those who draw

    /** Outline colour of an entity, or 0 for none. */
    public static int color(Entity entity) {
        var touched = ENTITIES.isEmpty() ? null : ENTITIES.get(entity.getId());
        return touched != null && touched.entity == entity ? touched.kind.color : 0;
    }

    public static Collection<Touched> entities() { return ENTITIES.values(); }
    public static List<Block> blocks() {
        var out = new ArrayList<Block>();
        for (Block block : BLOCKS.values()) if (block.at <= now) out.add(block);
        return out;
    }

    static boolean waving() { return wave != null; }
    static Vec3 middle() { return wave.from; }
    static int range() { return wave.range; }
    /** Ticks since the key was pressed. */
    static float age(float partial) { return now - wave.start + partial; }

    /** For the game tests: the tick the last wave began in. */
    public static long started() { return started; }

    /** For the game tests: nanoseconds the last wave took in all and in its worst tick, and how many sections it went through. */
    public static long[] cost() { return new long[] {costAll, costWorst, scanned, background}; }
}
