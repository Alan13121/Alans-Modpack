package dev.alan.cultivation.beast;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.Stage;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Meditation;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.SwordArts;
import dev.alan.cultivation.sword.SwordIntent;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** What swallowing a core does. Each path takes something of its own out of it. */
public final class CoreEffects {
    /** A tenth of what the realm of the same grade needs. */
    private static final int[] CULTIVATION = {50, 150, 400, 1000, 2500};
    private static final int[] ENERGY = {20, 40, 60, 90, 120}, TEMPERING = {20, 50, 100, 200, 400};
    /** Elements in a core, by grade. */
    private static final int[] ELEMENTS = {16, 48, 128, 320, 768};
    private CoreEffects() {}

    private static int of(int[] table, int grade) { return table[BeastGrade.clamp(grade) - 1]; }

    public static int cultivation(int grade) { return of(CULTIVATION, grade); }
    /** For the spell path: energy of the core's element. */
    public static int energy(int grade) { return of(ENERGY, grade); }
    /** For the sword path. */
    public static int intent(int grade) { return of(CULTIVATION, grade); }
    /** For the body path: hardness against the core's element. */
    public static int tempering(int grade) { return of(TEMPERING, grade); }
    /** For the soul path: souls of the beast it came from. */
    public static int souls(int grade) { return BeastGrade.clamp(grade); }
    /** What it dissolves into, all of its own element. */
    public static int elements(int grade) { return of(ELEMENTS, grade); }

    /** Why swallowing it would be a waste, or null when it is not. Both sides ask. */
    static @Nullable Component useless(Player player, Element element) {
        Path path = Cultivations.path(player);
        if (path == null) return Component.translatable("cultivation.message.no_path");
        if (path == CultivationMod.PILL) return Component.translatable("cultivation.message.core_for_brewing");
        var progress = Cultivations.progress(player);
        if (path == CultivationMod.DEMON && progress.atLastRealm(path.realms())) return Component.translatable("cultivation.message.only_avatar");
        if (progress.stage(path.realms()) != Stage.PEAK || extra(player, path, element)) return null;
        return Component.translatable("cultivation.message.at_peak");
    }

    /** Whether the path still gains something besides cultivation. */
    private static boolean extra(Player player, Path path, Element element) {
        if (path == CultivationMod.SPELL) return !SpellArts.book(player).gathered(element);
        if (path == CultivationMod.SWORD) return Cultivations.progress(player).mastery() < SwordIntent.SWORD_DOMAIN.need;
        if (path == CultivationMod.SOUL) return SoulArts.hasBanner(player);
        return path == CultivationMod.BODY && !BodyArts.tempering(player).full(element);
    }

    /** Swallows one core. @return false, with nothing done, when it is of no use */
    static boolean swallow(ServerPlayer player, Element element, int grade) {
        if (useless(player, element) != null) return false;
        Path path = Cultivations.path(player);
        int cultivation = cultivation(grade);
        if (path == CultivationMod.SWORD) SwordArts.learn(player, cultivation, intent(grade));
        // For a demon this is the same as swallowing a pill: cultivation, and nothing for a heavenly demon.
        else Cultivations.practise(player, cultivation, 0);
        if (path == CultivationMod.SPELL) Meditation.absorb(player, element, energy(grade));
        if (path == CultivationMod.BODY) {
            int points = tempering(grade) * (Avatar.active(player) ? Avatar.SPEED : 1);
            BodyArts.update(player, t -> t.temper(element, points));
        }
        // No soul power comes with them: what there was to refine is the cultivation above.
        if (path == CultivationMod.SOUL && SoulArts.hasBanner(player)) SoulArts.add(player, BeastContent.TYPES.get(BeastKind.of(element)), souls(grade), 0);
        player.level().sendParticles(new DustParticleOptions(element.color, 1.2f), player.getX(), player.getY(0.6), player.getZ(), 16, 0.4, 0.5, 0.4, 0);
        Guide.grant(player, "ch7/core_used");
        return true;
    }

    /** What the path gets besides cultivation, for the tooltip; null when nothing. */
    public static @Nullable Component extraLine(Player player, Element element, int grade) {
        Path path = Cultivations.path(player);
        var name = Component.translatable(element.translationKey());
        if (path == CultivationMod.SPELL) return Component.translatable("cultivation.core.spell", name, energy(grade));
        if (path == CultivationMod.SWORD) return Component.translatable("cultivation.core.sword", intent(grade));
        if (path == CultivationMod.SOUL) return Component.translatable("cultivation.core.soul", BeastContent.TYPES.get(BeastKind.of(element)).getDescription(), souls(grade));
        if (path == CultivationMod.BODY) return Component.translatable("cultivation.core.body", name, tempering(grade), Tempering.FULL);
        return null;
    }
}
