package dev.alan.cultivation.pet;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** Walks after its owner, the faster the further behind it is. When that does not work out, {@link Pets} brings it along. */
final class PetFollow extends Goal {
    private static final double START = 6, STOP = 3.5, HURRY = 12;
    private final SpiritPet pet;

    PetFollow(SpiritPet pet) {
        this.pet = pet;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private double far() {
        LivingEntity owner = pet.getOwner();
        return owner == null || owner.isSpectator() || pet.getTarget() != null ? 0 : pet.distanceTo(owner) - pet.getBbWidth() / 2;
    }

    @Override public boolean canUse() { return far() > START; }
    @Override public boolean canContinueToUse() { return far() > STOP; }
    @Override public void stop() { pet.getNavigation().stop(); }

    @Override public void tick() {
        LivingEntity owner = pet.getOwner();
        if (owner == null) return;
        pet.getLookControl().setLookAt(owner, 10, pet.getMaxHeadXRot());
        if (pet.tickCount % 5 == 0) pet.getNavigation().moveTo(owner, pet.distanceTo(owner) > HURRY ? 1.9 : 1.3);
    }
}
