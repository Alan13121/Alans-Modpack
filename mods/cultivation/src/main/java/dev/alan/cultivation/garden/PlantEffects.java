package dev.alan.cultivation.garden;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.array.Arrays;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What those plants do that are bred: chimes that warn, a tune for a guest, fireworks at nightfall, petals and fireflies. */
public final class PlantEffects {
    /** How far the bamboo hears, and how much further off its warning is seen; ticks between two chimes. */
    public static final int HEARS = 32, SEES = 16, QUIET = 200;
    /** A guest is greeted this close to the bamboo, and again only after going this far away. */
    private static final int GUEST = 10, GONE = 18;
    /** Ticks between two rockets, and between two notes. */
    private static final int ROCKETS = 14, BEAT = 4;
    /** On a rocket that is only there to be looked at. */
    private static final String HARMLESS = CultivationMod.MOD_ID + ".harmless";
    /** Semitones above the lowest note of a note block; -1 is a rest. */
    private static final int[] TUNE = {12, 14, 16, 19, 16, 14, 12, -1, 9, 12, 14, 16, 14, -1, 12, 9, 7, 9, 12, -1, 14, 12, 9, 12, 7}, CHIME = {19, 24, 21, 16, 19};
    private static final int[] COLORS = {0xF0503A, 0xFFC94A, 0xFFF3B0, 0xE84A8A, 0x7CE0C0, 0x8AA8FF};
    private PlantEffects() {}

    /** Kept only while the plant is loaded. */
    static final class Memory {
        private final Set<UUID> heard = new HashSet<>(), guests = new HashSet<>();
        private long chimed = Long.MIN_VALUE / 2;
        private int @Nullable [] tune;
        private int note, rockets;
        /** Whether it was dark a second ago; unknown at first, so that no evening is celebrated twice. */
        private @Nullable Boolean dark;
        private boolean watched;
    }

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> source.getDirectEntity() == null || !source.getDirectEntity().entityTags().contains(HARMLESS));
    }

    static void second(ServerLevel level, SpiritRootBlockEntity root, long now) {
        var memory = root.memory;
        double strength = Harvest.strength(root.shown());
        if (strength == 0) return;
        memory.watched = root.watched(level);
        switch (root.plant()) {
            case LISTENING_BAMBOO -> listen(level, root, now, HEARS * strength);
            case JADE_FLUTE_BAMBOO -> greet(level, root);
            case FIRECRACKER_BAMBOO -> {
                // Where the sky never changes, the evening of the overworld counts.
                boolean dark = (level.dimensionType().hasFixedTime() ? level.getServer().overworld() : level).isDarkOutside();
                if (dark && Boolean.FALSE.equals(memory.dark)) memory.rockets = (int) Math.ceil(12 * strength);
                memory.dark = dark;
            }
            default -> {}
        }
    }

    static void tick(ServerLevel level, SpiritRootBlockEntity root, long now) {
        var memory = root.memory;
        if (memory.tune != null && now % BEAT == 0) play(level, root);
        if (memory.rockets > 0 && now % ROCKETS == 0) {
            memory.rockets--;
            rocket(level, root);
        }
        if (!memory.watched || now % 4 != 0 || Harvest.strength(root.shown()) == 0) return;
        if (root.plant() == Plant.FALLING_PEAR) petals(level, root, 0xFFFFFFFF, root.shown() == PlantStage.ANCIENT ? 14 : root.shown() == PlantStage.GREAT ? 7 : 2);
        else if (root.plant() == Plant.DUSK_OSMANTHUS) petals(level, root, 0xFFFFC94A, root.shown() == PlantStage.ANCIENT ? 3 : 1);
        else if (root.plant() == Plant.FIREFLY_LOCUST && SpiritRootBlockEntity.night(level)) fireflies(level, root, now);
    }

    // --- the bamboo that listens

    private static void listen(ServerLevel level, SpiritRootBlockEntity root, long now, double range) {
        var memory = root.memory;
        List<Mob> enemies = level.getEntitiesOfClass(Mob.class, PlantArts.around(root, range), m -> Arrays.hostile(m) && PlantArts.near(root, m.position(), range));
        boolean strangers = false;
        var here = new HashSet<UUID>();
        for (Mob enemy : enemies) {
            here.add(enemy.getUUID());
            strangers |= !memory.heard.contains(enemy.getUUID());
        }
        memory.heard.clear();
        memory.heard.addAll(here);
        if (enemies.isEmpty()) return;
        // Only for somebody who has just come, and never one peal after the other.
        if (strangers && now - memory.chimed >= QUIET) {
            memory.chimed = now;
            begin(root, CHIME);
        }
        var ids = new CultivationPayloads.Heard(enemies.stream().map(Mob::getId).toList());
        for (ServerPlayer player : level.players()) if (PlantArts.near(root, player.position(), range + SEES)) ServerPlayNetworking.send(player, ids);
    }

    // --- music

    private static void greet(ServerLevel level, SpiritRootBlockEntity root) {
        var guests = root.memory.guests;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            if (PlantArts.near(root, player.position(), GUEST)) {
                if (guests.add(player.getUUID()) && root.memory.tune == null) begin(root, TUNE);
            } else if (!PlantArts.near(root, player.position(), GONE)) guests.remove(player.getUUID());
        }
        guests.removeIf(who -> level.getPlayerByUUID(who) == null);
    }

    private static void begin(SpiritRootBlockEntity root, int[] tune) {
        root.memory.tune = tune;
        root.memory.note = 0;
    }

    private static void play(ServerLevel level, SpiritRootBlockEntity root) {
        var memory = root.memory;
        if (memory.tune == null) return;
        int note = memory.tune[memory.note++];
        boolean flute = memory.tune == TUNE;
        if (memory.note >= memory.tune.length) memory.tune = null;
        if (note < 0) return;
        BlockPos pos = root.getBlockPos();
        Holder<SoundEvent> sound = flute ? SoundEvents.NOTE_BLOCK_FLUTE : SoundEvents.NOTE_BLOCK_CHIME;
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5, sound, SoundSource.BLOCKS, flute ? 1.4f : 2.4f, (float) Math.pow(2, (note - 12) / 12.0));
        Vec3 leaf = root.leaf(level.getRandom());
        if (leaf != null) level.sendParticles(ParticleTypes.NOTE, leaf.x, leaf.y, leaf.z, 0, note / 24.0, 0, 0, 1);
    }

    // --- fireworks

    private static void rocket(ServerLevel level, SpiritRootBlockEntity root) {
        RandomSource random = level.getRandom();
        var shapes = FireworkExplosion.Shape.values();
        var blast = new FireworkExplosion(shapes[random.nextInt(shapes.length)], IntList.of(COLORS[random.nextInt(COLORS.length)], COLORS[random.nextInt(COLORS.length)]), IntList.of(COLORS[random.nextInt(COLORS.length)]), random.nextBoolean(), random.nextBoolean());
        var stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(blast)));
        BlockPos pos = root.getBlockPos();
        double turn = random.nextDouble() * Math.PI * 2, out = random.nextDouble() * 5;
        var rocket = new FireworkRocketEntity(level, pos.getX() + 0.5 + Math.cos(turn) * out, pos.getY() + root.height() + 1, pos.getZ() + 0.5 + Math.sin(turn) * out, stack);
        rocket.addTag(HARMLESS);
        level.addFreshEntity(rocket);
    }

    // --- petals and lights

    private static void petals(ServerLevel level, SpiritRootBlockEntity root, int color, int count) {
        for (int i = 0; i < count; i++) {
            Vec3 leaf = root.leaf(level.getRandom());
            if (leaf != null) level.sendParticles(ColorParticleOption.create(GardenContent.PETAL, color), true, false, leaf.x, leaf.y - 0.7, leaf.z, 1, 0.9, 0.1, 0.9, 0);
        }
    }

    /** Each keeps to its own way around the tree, so that it can be followed with the eyes. */
    private static void fireflies(ServerLevel level, SpiritRootBlockEntity root, long now) {
        int count = root.shown() == PlantStage.ANCIENT ? 40 : root.shown() == PlantStage.GREAT ? 20 : 6;
        for (int i = 0; i < count; i++) {
            Vec3 from = orbit(root, i, now), to = orbit(root, i, now + 10);
            level.sendParticles(new TrailParticleOption(to, i % 3 == 0 ? 0xFFE88A : 0xC8FF6A, 10), true, false, from.x, from.y, from.z, 1, 0, 0, 0, 0);
        }
    }

    private static Vec3 orbit(SpiritRootBlockEntity root, int index, long time) {
        double high = root.height(), wide = Math.min(15, high * 0.65) * (0.5 + 0.5 * Math.abs(Math.sin(index * 2.4)));
        double angle = index * 2.4 + time * (0.02 + 0.012 * Math.sin(index * 1.7)) * (index % 2 == 0 ? 1 : -1);
        double y = high * (0.15 + 0.8 * (index * 0.382 % 1)) + Math.sin(time * 0.05 + index) * 1.6;
        return Vec3.atBottomCenterOf(root.getBlockPos()).add(Math.cos(angle) * wide, y, Math.sin(angle) * wide);
    }
}
