package dev.alan.cultivation.secret;

import dev.alan.cultivation.pet.Pets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A corridor with swords sweeping across. Whoever is touched, or did not walk all of it, stands at its beginning again. */
final class Gallery extends RealmTrial {
    private static final String TAG = "cultivation_gallery";
    private static final Item[] SWORDS = {Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD, Items.NETHERITE_SWORD};
    /** Nobody moves further than this in one tick by walking or flying. */
    private static final double LEAP = 3;

    private final List<Display.ItemDisplay> swords = new ArrayList<>();
    /** How far everybody in the corridor has come. */
    private final Map<UUID, Double> running = new HashMap<>();

    Gallery(RealmLife life, Isle isle) { super(life, isle); }

    @Override void start(ServerPlayer player) { player.sendOverlayMessage(Component.translatable("cultivation.trial.gallery.rules")); }

    private void show() {
        sweep();
        for (int row = 0; row < GalleryRules.ROWS; row++) for (int sword = 0; sword < GalleryRules.swords(row, grade); sword++)
            swords.add(Displays.sword(level, SWORDS[grade - 1], sword(row, sword), yaw(), -45, 2, TAG));
    }

    private Vec3 sword(int row, int sword) { return at(GalleryRules.row(row), GalleryRules.across(row, sword, grade, level.getGameTime()), 1); }

    /** Also what a crash may have left behind. */
    private void sweep() {
        swords.clear();
        for (var display : level.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(at(0, 0, 0), at(0, 0, 0)).inflate(24, 8, 24), d -> d.entityTags().contains(TAG))) display.discard();
    }

    @Override void tick() {
        if (swords.isEmpty() || swords.getFirst().isRemoved()) {
            if (!level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(at(0, 0, 0)))) return;
            show();
        }
        int next = 0;
        for (int row = 0; row < GalleryRules.ROWS; row++) for (int sword = 0; sword < GalleryRules.swords(row, grade); sword++) {
            Vec3 at = sword(row, sword);
            swords.get(next++).setPos(at.x, at.y, at.z);
        }
        var gone = new HashSet<>(running.keySet());
        for (ServerPlayer player : players()) {
            gone.remove(player.getUUID());
            if (step(player)) return;
        }
        gone.forEach(running::remove);
    }

    private static boolean inside(double ahead, double right, double up) { return Math.abs(ahead) <= Isle.GALLERY_HALF + 0.5 && Math.abs(right) <= RealmTerrain.GALLERY_WIDTH + 0.6 && up > -1 && up < RealmTerrain.GALLERY_ROOF - 1; }
    @Override boolean holds(ServerPlayer player) { return player.level() == level && inside(ahead(player.position()), right(player.position()), above(player.position())); }

    /** @return whether the trial has been passed */
    private boolean step(ServerPlayer player) {
        double ahead = ahead(player.position()), right = right(player.position()), up = above(player.position());
        boolean inside = inside(ahead, right, up);
        Double last = running.get(player.getUUID());
        if (!inside) {
            running.remove(player.getUUID());
            if (last == null || last < Isle.GALLERY_HALF - 1 || ahead <= Isle.GALLERY_HALF) return false;
            life.passed(player);
            return true;
        }
        Pets.dismount(player);
        boolean entered = last == null && ahead < -Isle.GALLERY_HALF + 1.5;
        if (!entered && (last == null || ahead - last > LEAP)) {
            back(player, "cultivation.trial.gallery.skipped");
            return false;
        }
        running.put(player.getUUID(), ahead);
        if (GalleryRules.hit(ahead, right, grade, level.getGameTime())) back(player, "cultivation.trial.gallery.failed");
        return false;
    }

    private void back(ServerPlayer player, String why) {
        running.remove(player.getUUID());
        // For good: the corridor has to be walked.
        Pets.dismount(player);
        player.stopRiding();
        Vec3 door = at(-Isle.GALLERY_HALF - 2, 0, 0);
        player.teleportTo(level, door.x, door.y, door.z, java.util.Set.of(), yaw(), 0, true);
        player.setDeltaMovement(Vec3.ZERO);
        player.sendOverlayMessage(Component.translatable(why));
        level.playSound(null, door.x, door.y, door.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1, 0.8f);
    }

    @Override void end() {
        sweep();
        running.clear();
    }
}
