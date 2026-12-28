package dev.alan.cultivation.garden;

import dev.alan.cultivation.grotto.Grottos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/** Two great plants of different kinds, side by side: after a while a seedling comes up between them. */
public final class Breeding {
    /** Blocks between the two roots at most, and the ticks it takes. */
    public static final int RANGE = 12, TIME = 6000;
    /** How far from the middle a seedling may come up, to the side and up or down. */
    private static final int ASIDE = 3, STEPS = 5;
    private Breeding() {}

    /** One of the two, as the other sees it. */
    private record Match(SpiritRootBlockEntity keeper, SpiritRootBlockEntity partner, Pairing pairing) {}

    private static boolean ready(SpiritRootBlockEntity root) { return root.plant().wild() && root.shown().ordinal() >= PlantStage.GREAT.ordinal(); }

    private static boolean pair(SpiritRootBlockEntity one, SpiritRootBlockEntity other) {
        return one != other && one.plant() != other.plant() && ready(one) && ready(other) && one.getBlockPos().distSqr(other.getBlockPos()) <= RANGE * RANGE;
    }

    // --- every second

    /** Of two roots the one with the lower position keeps their time. */
    static void tick(ServerLevel level, SpiritRootBlockEntity root, long now) {
        root.pairings.values().removeIf(p -> {
            boolean gone = level.isLoaded(p.where()) && !(level.getBlockEntity(p.where()) instanceof SpiritRootBlockEntity other && other.plant() == p.plant());
            if (gone) root.setChanged();
            return gone;
        });
        if (!ready(root)) return;
        for (var other : List.copyOf(Garden.roots(level))) {
            if (!pair(root, other) || root.getBlockPos().compareTo(other.getBlockPos()) > 0) continue;
            var pairing = root.pairings.get(other.getBlockPos());
            if (pairing == null) keep(root, new Pairing(other.getBlockPos(), other.plant(), now, false));
            else if (pairing.due(now) && (now + root.getBlockPos().hashCode()) / 20 % 5 == 0) bear(level, root, other, pairing);
        }
    }

    private static void keep(SpiritRootBlockEntity root, Pairing pairing) {
        root.pairings.put(pairing.where(), pairing);
        root.setChanged();
    }

    private static void bear(ServerLevel level, SpiritRootBlockEntity root, SpiritRootBlockEntity other, Pairing pairing) {
        Plant result = Crossing.of(root.plant(), other.plant());
        BlockPos spot = result == null ? null : spot(level, root.getBlockPos(), other.getBlockPos(), result);
        if (spot == null) return;
        UUID planter = root.planter() != null ? root.planter() : other.planter();
        if (!Garden.plant(level, spot, result, SpiritTree.of(PlantStage.SEEDLING, level.getRandom().nextLong()), planter)) return;
        keep(root, pairing.finished());
        // Whoever planted the parents hears of it, now or when they are back.
        if (level.getBlockEntity(spot) instanceof SpiritRootBlockEntity seedling) for (UUID who : new UUID[] {root.planter(), other.planter()}) if (who != null) seedling.announceTo(who);
        for (var parent : new SpiritRootBlockEntity[] {root, other}) {
            BlockPos from = parent.getBlockPos();
            for (int i = 0; i <= 12; i++) {
                double t = i / 12.0;
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, from.getX() + 0.5 + (spot.getX() - from.getX()) * t, from.getY() + 1 + (spot.getY() - from.getY()) * t + Math.sin(t * Math.PI) * 2, from.getZ() + 0.5 + (spot.getZ() - from.getZ()) * t, 2, 0.1, 0.1, 0.1, 0);
            }
        }
        level.playSound(null, spot, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5f, 1.2f);
    }

    /** Free ground, or free water, as close to the middle as can be; null when there is none. */
    static @Nullable BlockPos spot(ServerLevel level, BlockPos one, BlockPos other, Plant plant) {
        var middle = new BlockPos(Math.floorDiv(one.getX() + other.getX(), 2), Math.floorDiv(one.getY() + other.getY(), 2), Math.floorDiv(one.getZ() + other.getZ(), 2));
        var border = Grottos.border(level, one);
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-ASIDE, -STEPS, -ASIDE), middle.offset(ASIDE, STEPS, ASIDE))) {
            if (best != null && pos.distSqr(middle) >= best.distSqr(middle)) continue;
            // Not right beside a root: both have to be reachable.
            if (!level.isLoaded(pos) || near(pos, one) || near(pos, other) || border != null && !border.contains(pos.getX() + 0.5, border.minY, pos.getZ() + 0.5)) continue;
            if (Garden.yields(level.getBlockState(pos)) && level.getFluidState(pos).isEmpty() && Garden.problem(level, pos, plant) == null) best = pos.immutable();
        }
        return best;
    }

    private static boolean near(BlockPos pos, BlockPos root) { return Math.max(Math.abs(pos.getX() - root.getX()), Math.abs(pos.getZ() - root.getZ())) < 2; }

    // --- what the player sees and asks for

    private static List<Match> matches(SpiritRootBlockEntity root) {
        var out = new ArrayList<Match>();
        if (root.getLevel() == null || !ready(root)) return out;
        for (var other : Garden.roots(root.getLevel())) {
            if (!pair(root, other)) continue;
            boolean mine = root.getBlockPos().compareTo(other.getBlockPos()) <= 0;
            var keeper = mine ? root : other;
            var pairing = keeper.pairings.get((mine ? other : root).getBlockPos());
            if (pairing != null) out.add(new Match(keeper, other, pairing));
        }
        out.sort(Comparator.comparingDouble(m -> m.partner.getBlockPos().distSqr(root.getBlockPos())));
        return out;
    }

    /** What is to be said about the pairs of this plant: first of all what is in the way, then the seedling that is due next. Null when nothing is going on. */
    static @Nullable Component status(ServerLevel level, SpiritRootBlockEntity root) {
        long now = level.getGameTime();
        Match soonest = null;
        for (Match match : matches(root)) {
            if (match.pairing.done()) continue;
            Plant result = Crossing.of(root.plant(), match.partner.plant());
            if (match.pairing.due(now) && result != null && spot(level, root.getBlockPos(), match.partner.getBlockPos(), result) == null)
                return Component.translatable(result.floats() ? "cultivation.garden.cross.no_water" : "cultivation.garden.cross.no_room", match.partner.name()).withStyle(ChatFormatting.YELLOW);
            if (soonest == null || match.pairing.since() < soonest.pairing.since()) soonest = match;
        }
        return soonest == null ? null : Component.translatable("cultivation.garden.cross.waiting", soonest.partner.name(), Math.max(1, (TIME - now + soonest.pairing.since() + 1199) / 1200));
    }

    /** Whether something is on its way already. */
    static boolean expecting(SpiritRootBlockEntity root) { return matches(root).stream().anyMatch(m -> !m.pairing.done()); }

    /** Another seedling: of the pairs that have had one, first those whose seedling the player does not know, then the closest. @return the other plant, or null when there is no such pair */
    static @Nullable SpiritRootBlockEntity again(ServerPlayer player, SpiritRootBlockEntity root) {
        var known = player.getAttachedOrElse(GardenContent.RECORD, GardenRecord.NONE).bred();
        Match best = null;
        for (Match match : matches(root)) {
            if (!match.pairing.done()) continue;
            if (best == null) best = match;
            if (!known.contains(Crossing.of(root.plant(), match.partner.plant()))) {
                best = match;
                break;
            }
        }
        if (best == null) return null;
        keep(best.keeper, best.pairing.again(player.level().getGameTime()));
        return best.partner;
    }
}
