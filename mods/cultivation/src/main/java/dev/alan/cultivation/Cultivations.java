package dev.alan.cultivation;

import dev.alan.cultivation.garden.Teas;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonContent;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Reads and changes a player's cultivation. Everything that changes state runs on the server. */
public final class Cultivations {
    private static final Identifier MODIFIER = CultivationMod.id("realm"), THUNDER = CultivationMod.id("thunder");
    private Cultivations() {}

    public static Cultivation of(Player player) { return player.getAttachedOrElse(CultivationMod.CULTIVATION, Cultivation.MORTAL); }

    /** The path being walked, or null for a mortal (or when the path's mod is gone). */
    public static @Nullable Path path(Player player) { return of(player).path().map(Path::get).orElse(null); }

    public static PathProgress progress(Player player) {
        var state = of(player);
        return state.path().map(state::on).orElse(PathProgress.START);
    }

    /** Extra attack damage from the current realm. */
    public static double attackBonus(Player player) {
        Path path = path(player);
        return path == null ? 0 : progress(player).realm(path.realms()).attack();
    }

    /** Starts walking a path, or switches to it. Free and allowed at any time except during a tribulation. */
    public static boolean select(ServerPlayer player, Identifier id) {
        Path wanted = Path.get(id);
        // Nobody drifts onto the demonic path, and nobody leaves it: that is what the altar and the avatar are for.
        if (wanted == CultivationMod.DEMON || DemonArts.is(player)) {
            player.sendOverlayMessage(Component.translatable(DemonArts.is(player) ? "cultivation.message.no_return" : Avatar.active(player) ? "cultivation.message.avatar_pure" : "cultivation.message.need_altar"));
            return false;
        }
        Component barred = wanted == null || !wanted.open() ? null : wanted.arts().barred(player);
        if (barred != null) {
            player.sendOverlayMessage(barred);
            return false;
        }
        return walk(player, id);
    }

    /** {@link #select} without asking whether the path wants something first. */
    static boolean walk(ServerPlayer player, Identifier id) {
        Path next = Path.get(id);
        if (next == null || !next.open() || next == path(player)) return false;
        if (Tribulations.active(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.busy"));
            return false;
        }
        if (next == CultivationMod.DEMON) {
            DemonArts.fall(player);
            return DemonArts.is(player);
        }
        stopArts(player);
        // Only the command can do this: out of the demonic path, which leaves nothing behind.
        if (DemonArts.is(player)) {
            Avatar.discard(player);
            player.removeAttached(DemonContent.STATE);
            player.setAttached(CultivationMod.CULTIVATION, Cultivation.MORTAL);
        }
        player.setAttached(CultivationMod.CULTIVATION, of(player).walk(id));
        applyRealm(player);
        player.sendSystemMessage(Component.translatable("cultivation.message.path", Component.translatable(next.translationKey())).withStyle(ChatFormatting.AQUA));
        Guide.grant(player, "ch7/first_path");
        grantRealm(player);
        next.arts().brokeThrough(player);
        return true;
    }

    public static void stopArts(ServerPlayer player) {
        Path path = path(player);
        if (path != null) path.arts().stop(player);
    }

    /** Adds practice on the current path and tells the player when a stage is reached. */
    public static void practise(ServerPlayer player, int cultivation, int mastery) {
        Path path = path(player);
        if (path == null) return;
        boolean avatar = Avatar.active(player);
        // The heavenly demon grows with its avatar's paths and nothing else.
        int gain = path == CultivationMod.DEMON && progress(player).atLastRealm(path.realms()) ? 0 : Teas.insight(player, avatar ? faster(cultivation) : cultivation, player.getRandom());
        int insight = avatar ? faster(mastery) : mastery;
        Stage before = progress(player).stage(path.realms());
        update(player, p -> p.practise(path.realms(), gain, insight));
        Stage after = progress(player).stage(path.realms());
        if (after != before) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.stage", title(player)).withStyle(ChatFormatting.AQUA));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.2f);
        }
    }

    private static int faster(int amount) { return (int) Math.min(Integer.MAX_VALUE, (long) amount * Avatar.SPEED); }

    /** Moves up to a realm and heals to full. */
    public static void breakthrough(ServerPlayer player, int realm) {
        Path path = path(player);
        if (path == null) return;
        update(player, p -> p.breakthrough(path.realms(), realm));
        applyRealm(player);
        player.setHealth(player.getMaxHealth());
        grantRealm(player);
        path.arts().brokeThrough(player);
        Grottos.tell(player);
    }

    /** Replaces the progress on the current path. */
    public static void update(ServerPlayer player, UnaryOperator<PathProgress> change) {
        var state = of(player);
        state.path().ifPresent(id -> {
            var next = change.apply(state.on(id));
            if (!next.equals(state.on(id))) player.setAttached(CultivationMod.CULTIVATION, state.with(id, next));
        });
    }

    /** The realm the next tribulation leads to, or -1. */
    public static int nextRealm(Player player) {
        Path path = path(player);
        return path == null ? -1 : path.arts().nextRealm(player, progress(player), path.realms());
    }

    /** "Foundation, middle stage" for the current path. */
    public static Component title(Player player) {
        Path path = path(player);
        if (path == null) return Component.translatable("cultivation.mortal");
        var progress = progress(player);
        return Component.translatable("cultivation.title", Component.translatable(progress.realm(path.realms()).translationKey()),
            Component.translatable(progress.stage(path.realms()).translationKey()));
    }

    /** Puts the realm's max health and attack on the player; shapeshifting leaves them alone. */
    public static void applyRealm(ServerPlayer player) {
        Path path = path(player);
        Realm realm = path == null ? null : progress(player).realm(path.realms());
        modifier(player, Attributes.MAX_HEALTH, MODIFIER, realm == null ? 0 : realm.health());
        modifier(player, Attributes.ATTACK_DAMAGE, MODIFIER, realm == null ? 0 : realm.attack());
        modifier(player, Attributes.MAX_HEALTH, THUNDER, path == CultivationMod.BODY ? BodyArts.tempering(player).thunder() : 0);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void modifier(ServerPlayer player, Holder<Attribute> attribute, Identifier id, double amount) {
        var instance = player.getAttribute(attribute);
        if (instance == null) return;
        if (amount == 0) instance.removeModifier(id);
        else instance.addOrReplacePermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void grantRealm(ServerPlayer player) {
        Path path = path(player);
        if (path == null || path.realms() != Realm.COMMON) return;
        int realm = progress(player).realm();
        for (int i = 1; i <= realm && i < Realm.COMMON.size(); i++) Guide.grant(player, "ch7/" + Realm.COMMON.get(i).key());
    }
}
