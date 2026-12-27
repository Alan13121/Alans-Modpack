package dev.alan.cultivation.secret;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.BeastSpawner;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What goes on in a realm while somebody is in it: the king on its throne and the trial. Nothing of this is saved except how it ended. */
final class RealmLife {
    final ServerLevel level;
    private final int index;
    private final CompletableFuture<RealmTerrain> terrain;
    private @Nullable RealmTrial trial;
    private @Nullable Beast king;

    RealmLife(ServerLevel level, int index) {
        this.level = level;
        this.index = index;
        var realm = realm();
        terrain = CompletableFuture.supplyAsync(() -> realm.terrain(), Util.backgroundExecutor());
    }

    int index() { return index; }
    SecretRealm realm() { return SecretRealms.realm(level.getServer(), index); }
    RealmTerrain terrain() { return terrain.join(); }
    @Nullable RealmTrial trial() { return trial; }
    @Nullable Beast king() { return king; }

    void tick() {
        if (!terrain.isDone()) return;
        var realm = realm();
        if (!realm.kingDead()) enthrone(realm);
        if (realm.passed()) return;
        if (trial == null) trial = RealmTrial.of(this, realm.layout().isles().stream().filter(i -> i.kind() == Isle.Kind.of(realm.trial())).findFirst().orElseThrow());
        trial.tick();
    }

    /** The king is never saved: whoever comes back finds it on its throne, rested. */
    private void enthrone(SecretRealm realm) {
        if (king != null && !king.isRemoved()) {
            if (!level.isPositionEntityTicking(king.blockPosition())) king.king().abandoned(level);
            return;
        }
        var throne = realm.world(terrain().throne);
        if (!level.isPositionEntityTicking(throne)) return;
        king = BeastSpawner.spawn(level, Vec3.atBottomCenterOf(throne), BeastKind.of(realm.element()), realm.grade(), EntitySpawnReason.STRUCTURE);
        king.conjure();
        king.setHomeTo(throne, RealmTerrain.ARENA);
        king.crown(RealmPopulation.borrowed(realm));
    }

    void useStele(ServerPlayer player) {
        if (realm().passed()) player.sendOverlayMessage(Component.translatable("cultivation.trial.done"));
        else if (trial != null) trial.start(player);
    }

    /** The trial is won: its reward appears, for whoever is there. */
    void passed(@Nullable ServerPlayer winner) {
        if (trial != null) trial.end();
        trial = null;
        var realm = RealmStore.get(level.getServer()).put(realm().withPassed());
        var pos = realm.world(terrain().reward);
        var things = RealmLoot.trial(level.getRandom(), realm.element(), realm.grade());
        if (realm.trial() == Trial.GALLERY) things.add(dev.alan.cultivation.garden.SeedSources.gallery());
        RealmPopulation.chest(level, pos, things);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 80, 0.5, 0.8, 0.5, 0.3);
        level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1, 1);
        for (ServerPlayer player : SecretRealms.inside(level.getServer(), index))
            player.sendSystemMessage(Component.translatable("cultivation.trial.passed", Component.translatable(realm.trial().translationKey())).withStyle(ChatFormatting.GOLD));
        if (winner != null) Guide.grant(winner, "ch7/secret_trial");
    }

    void end() {
        if (trial != null) trial.end();
        trial = null;
        if (king != null) king.discard();
        king = null;
    }
}
