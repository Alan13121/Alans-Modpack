package dev.alan.cultivation.secret;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The trial of one realm, as long as somebody is in there and it has not been passed. Server only. */
abstract class RealmTrial {
    final RealmLife life;
    final ServerLevel level;
    final Isle isle;
    final int grade;

    RealmTrial(RealmLife life, Isle isle) {
        this.life = life;
        this.level = life.level;
        this.isle = isle;
        this.grade = life.realm().grade();
    }

    static RealmTrial of(RealmLife life, Isle isle) {
        return switch (life.realm().trial()) {
            case GALLERY -> new Gallery(life, isle);
            case THUNDER -> new Pool(life, isle);
            case STELE -> new Guard(life, isle);
        };
    }

    /** Somebody put a hand on the stele. */
    abstract void start(ServerPlayer player);
    abstract void tick();
    /** Whether this player is in the middle of it right now. */
    boolean holds(ServerPlayer player) { return false; }
    /** Nobody is left, or the trial is over: leave nothing behind. */
    abstract void end();

    // --- places on the island, as steps away from the bridge and to the right of that

    Vec3 at(double ahead, double right, double up) {
        var middle = life.realm().world(new BlockPos(isle.x(), isle.y(), isle.z()));
        return new Vec3(middle.getX() + 0.5 + isle.dx() * ahead - isle.dz() * right, middle.getY() + 1 + up, middle.getZ() + 0.5 + isle.dz() * ahead + isle.dx() * right);
    }

    double ahead(Vec3 at) { return (at.x - at(0, 0, 0).x) * isle.dx() + (at.z - at(0, 0, 0).z) * isle.dz(); }
    double right(Vec3 at) { return (at.z - at(0, 0, 0).z) * isle.dx() - (at.x - at(0, 0, 0).x) * isle.dz(); }
    double above(Vec3 at) { return at.y - at(0, 0, 0).y; }

    float yaw() { return net.minecraft.core.Direction.getApproximateNearest(isle.dx(), 0, isle.dz()).toYRot(); }

    List<ServerPlayer> players() { return SecretRealms.inside(level.getServer(), life.index()).stream().filter(ServerPlayer::isAlive).toList(); }

    void failed(ServerPlayer player) {
        player.sendOverlayMessage(Component.translatable("cultivation.trial." + life.realm().trial().getSerializedName() + ".failed"));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1, 1);
    }
}
