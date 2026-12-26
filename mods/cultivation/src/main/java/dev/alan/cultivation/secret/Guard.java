package dev.alan.cultivation.secret;

import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastSpawner;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Three waves of beasts want to break the stele. They leave the players alone unless they come too close or start it. */
final class Guard extends RealmTrial {
    private static final int[] WAVES = {2, 2, 3};
    /** How many bites of a beast of the same grade the stele stands. */
    private static final int BITES = 25;
    private static final int PAUSE = 60, DESERTED = 60;
    /** From how far the beasts come, and how far away defenders may be. */
    private static final double FROM = 13, NEAR = 32;

    private final BlockPos stele;
    private final List<Beast> beasts = new ArrayList<>();
    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
    private boolean running;
    private int wave, pause, deserted;
    private float health;
    /** Who touched the stele, or whoever is still there. */
    private UUID leader;

    Guard(RealmLife life, Isle isle) {
        super(life, isle);
        stele = life.realm().world(life.terrain().stele);
    }

    private float full() { return BITES * BeastGrade.attack(grade); }

    @Override void start(ServerPlayer player) {
        if (running) return;
        running = true;
        leader = player.getUUID();
        wave = 0;
        pause = PAUSE;
        deserted = 0;
        health = full();
        player.sendSystemMessage(Component.translatable("cultivation.trial.stele.rules", WAVES.length));
        level.playSound(null, stele, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 0.8f);
    }

    @Override void tick() {
        if (!running) return;
        var here = players().stream().filter(p -> p.distanceToSqr(at(0, 0, 0)) < NEAR * NEAR).toList();
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) if (!here.contains(player)) bar.removePlayer(player);
        here.forEach(bar::addPlayer);
        deserted = here.isEmpty() ? deserted + 1 : 0;
        if (deserted >= DESERTED) {
            end();
            return;
        }
        beasts.removeIf(b -> b.isRemoved() || b.isDeadOrDying());
        if (beasts.isEmpty() && pause-- <= 0) {
            if (wave == WAVES.length) {
                end();
                life.passed(here.stream().filter(p -> p.getUUID().equals(leader)).findFirst().orElse(here.isEmpty() ? null : here.getFirst()));
                return;
            }
            spawn(WAVES[wave++]);
            pause = PAUSE;
        }
        bar.setName(Component.translatable("cultivation.trial.stele.bar", Math.max(1, wave), WAVES.length, beasts.size()));
        bar.setProgress(Math.clamp(health / full(), 0f, 1f));
    }

    private void spawn(int count) {
        var random = level.getRandom();
        double turn = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double angle = turn + Math.PI * 2 * i / count;
            Vec3 at = at(Math.cos(angle) * FROM, Math.sin(angle) * FROM, 0);
            var ground = RealmPopulation.dry(level, BlockPos.containing(at), stele);
            var beast = BeastSpawner.spawn(level, Vec3.atBottomCenterOf(ground), RealmPopulation.kind(random, life.realm().element()), grade, EntitySpawnReason.TRIGGERED);
            beast.conjure();
            beast.besiege(stele, this::bite);
            beasts.add(beast);
            level.sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 30, 0.6, 0.6, 0.6, 0.05);
        }
        level.playSound(null, stele, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 8, 1);
    }

    private void bite(Beast beast) {
        if (!running) return;
        health -= BeastGrade.attack(grade);
        level.playSound(null, stele, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.BLOCKS, 1.5f, 0.7f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CHISELED_DEEPSLATE.defaultBlockState()), stele.getX() + 0.5, stele.getY() + 0.8, stele.getZ() + 0.5, 20, 0.4, 0.5, 0.4, 0);
        if (health > 0) return;
        var here = List.copyOf(bar.getPlayers());
        end();
        here.forEach(this::failed);
    }

    @Override void end() {
        running = false;
        bar.removeAllPlayers();
        for (Beast beast : beasts) {
            if (beast.isRemoved()) continue;
            level.sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
            beast.discard();
        }
        beasts.clear();
    }
}
