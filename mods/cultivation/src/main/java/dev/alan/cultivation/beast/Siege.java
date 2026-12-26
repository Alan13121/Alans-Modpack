package dev.alan.cultivation.beast;

import java.util.EnumSet;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Walks up to a block and bites it once a second, as long as there is nobody to fight. */
final class Siege extends Goal {
    private static final int EVERY = 20;
    private static final double REACH = 1.6;

    private final Beast beast;
    private final BlockPos what;
    private final Consumer<Beast> bite;
    private int rest;

    Siege(Beast beast, BlockPos what, Consumer<Beast> bite) {
        this.beast = beast;
        this.what = what;
        this.bite = bite;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() { return beast.getTarget() == null; }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void stop() { beast.getNavigation().stop(); }

    @Override public void tick() {
        Vec3 middle = Vec3.atCenterOf(what);
        beast.getLookControl().setLookAt(middle);
        if (rest > 0) rest--;
        if (!beast.getBoundingBox().inflate(REACH).intersects(new AABB(what))) {
            if (beast.getNavigation().isDone()) beast.getNavigation().moveTo(middle.x, what.getY(), middle.z, 1, 1.1);
            return;
        }
        beast.getNavigation().stop();
        if (rest > 0) return;
        rest = EVERY;
        beast.swingForAttack(InteractionHand.MAIN_HAND);
        bite.accept(beast);
    }
}
