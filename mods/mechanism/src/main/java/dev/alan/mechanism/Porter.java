package dev.alan.mechanism;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Carries things from one chest to another, or walks behind its owner and picks up what lies about. */
final class Porter extends Work {
    /** How far from its owner it looks for things, how near it has to be to take one, and when it no longer walks after them. */
    private static final double SEES = 8, TAKES = 2.2, LOST = 20;
    private static final int LOOK = 10;

    private enum Doing { FETCH, CARRY, WAIT, FOLLOW }

    private Doing doing;
    private @Nullable ItemEntity wanted;
    private int look;

    Porter(Puppet puppet) {
        super(puppet);
        doing = order.follow() ? Doing.FOLLOW : Doing.FETCH;
    }

    @Override Component doing() {
        return Component.translatable(switch (doing) {
            case FETCH -> "mechanism.doing.fetch";
            case CARRY -> "mechanism.doing.carry";
            case WAIT -> "mechanism.doing.wait_goods";
            case FOLLOW -> "mechanism.doing.follow";
        });
    }

    @Override Object about() { return order.follow() ? puppet.owner() == null ? puppet.getUUID() : puppet.owner() : List.of(order.from().orElseThrow(), order.depot().orElseThrow()); }

    private boolean fetching() { return doing == Doing.FETCH || doing == Doing.WAIT; }

    /** How many of those that carry the same would like to have some now. */
    private int hands() {
        int hands = 0;
        for (Puppet member : crew().members()) if (member == puppet || member.work() instanceof Porter other && other.fetching()) hands++;
        return hands;
    }

    private boolean wants(ItemStack stack) { return order.wants(stack.getItem()) && puppet.pack().canPlaceItem(0, stack); }

    @Override void tick(ServerLevel level) {
        switch (doing) {
            case FETCH, WAIT -> {
                if (waits()) return;
                var box = open(level, order.from().orElseThrow(), Trouble.NO_FROM);
                if (box == null) return;
                trouble(Trouble.NONE);
                boolean any = Boxes.fill(box, puppet, this::wants, hands());
                if (any || loaded()) doing = Doing.CARRY;
                else {
                    doing = Doing.WAIT;
                    wait(Trouble.NONE);
                }
            }
            case CARRY -> { if (deliver(level)) doing = order.follow() ? Doing.FOLLOW : Doing.FETCH; }
            case FOLLOW -> follow(level);
        }
    }

    private void follow(ServerLevel level) {
        ServerPlayer owner = puppet.owner() == null ? null : level.getServer().getPlayerList().getPlayer(puppet.owner());
        if (owner == null || owner.level() != level || owner.isSpectator()) {
            trouble(Trouble.NO_OWNER);
            return;
        }
        if (puppet.distanceToSqr(owner) > LOST * LOST && owner.onGround()) {
            var place = Footing.best(level, owner.blockPosition().offset(-3, -2, -3), owner.blockPosition().offset(3, 2, 3), pos -> Math.abs(pos.distToCenterSqr(owner.position()) - 4));
            if (place != null) puppet.appear(level, place);
            return;
        }
        if (--look > 0) return;
        look = LOOK;
        if (wanted == null || !wanted.isAlive() || !wants(wanted.getItem()) || puppet.room(wanted.getItem()) == 0) {
            wanted = nearest(level, owner);
            claim(level, wanted == null ? List.of() : List.of(wanted.getUUID()));
        }
        if (wanted != null) {
            if (puppet.distanceToSqr(wanted) < TAKES * TAKES) {
                puppet.swing(level);
                // Whatever else lies here is taken along.
                for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, puppet.getBoundingBox().inflate(TAKES))) if (free(item, owner)) pick(item);
                puppet.playSound(SoundEvents.ITEM_PICKUP, 0.3f, 1.2f);
                wanted = null;
                look = 1;
            } else if (!puppet.getNavigation().moveTo(wanted, 1.2) || puppet.getNavigation().isStuck()) {
                // Out of reach on foot, so it is where the thing is.
                var place = Footing.best(level, wanted.blockPosition().offset(-1, -2, -1), wanted.blockPosition().offset(1, 1, 1), pos -> pos.distToCenterSqr(wanted.position()));
                if (place != null) puppet.appear(level, place);
                else wanted = null;
            }
            return;
        }
        if (puppet.distanceToSqr(owner) > 16) puppet.getNavigation().moveTo(owner, 1.2);
        else puppet.getNavigation().stop();
    }

    /** What somebody has just put down, or what its owner has thrown away, stays there. */
    private boolean free(ItemEntity item, ServerPlayer owner) { return item.isAlive() && !item.hasPickUpDelay() && item.getOwner() != owner && wants(item.getItem()); }

    private @Nullable ItemEntity nearest(ServerLevel level, ServerPlayer owner) {
        ItemEntity best = null;
        boolean full = false;
        double least = Double.POSITIVE_INFINITY;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(SEES))) {
            if (!free(item, owner) || taken(level, item.getUUID())) continue;
            if (puppet.room(item.getItem()) == 0) {
                full = true;
                continue;
            }
            double far = item.distanceToSqr(puppet);
            if (far >= least) continue;
            least = far;
            best = item;
        }
        trouble(Trouble.NONE);
        if (best == null && full) {
            if (order.depot().isPresent()) doing = Doing.CARRY;
            else trouble(Trouble.PACK_FULL);
        }
        return best;
    }
}
