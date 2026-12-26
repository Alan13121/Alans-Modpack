package dev.alan.cultivation.demon;

import dev.alan.cultivation.Cultivation;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.AlchemyRecord;
import dev.alan.cultivation.alchemy.Brewing;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.Elements;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.soul.SoulContent;
import dev.alan.cultivation.soul.SoulStore;
import dev.alan.cultivation.spell.SeatEntity;
import dev.alan.cultivation.spell.SoulWalk;
import dev.alan.cultivation.spell.SpellBook;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** The second body of a demonic cultivator, which walks the other paths. Only one of the two is used at a time; the other sits where it was left. */
public final class Avatar {
    private static final String TAG = "cultivation_twin";
    /** What the rite takes, besides blood. */
    public static final int ELEMENTS = 100;
    /** The avatar cultivates this many times as fast. */
    public static final int SPEED = 2;
    /** The likeness of every resting body whose place is loaded. */
    private static final Map<UUID, Mannequin> FIGURES = new HashMap<>();
    private Avatar() {}

    static void register() {
        // The body left behind comes to no harm.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof Mannequin) || !entity.entityTags().contains(TAG));
    }

    public static boolean made(Player player) { return DemonContent.state(player).other().isPresent(); }
    /** Whether the avatar is the body in use. */
    public static boolean active(Player player) { return DemonContent.state(player).avatar(); }

    /** What the avatar has reached, whichever body is in use. */
    public static Cultivation cultivation(Player player) {
        var state = DemonContent.state(player);
        return state.avatar() ? Cultivations.of(player) : state.other().map(Body::cultivation).orElse(Cultivation.MORTAL);
    }

    public static boolean canShape(Player player) {
        return Brewing.count(player, Items.TOTEM_OF_UNDYING) > 0 && ElementStore.total(player).covers(Elements.each(ELEMENTS));
    }

    /** Shapes the avatar beside its maker. It starts from nothing on every path. */
    public static void shape(ServerPlayer player) {
        var state = DemonContent.state(player);
        if (state.other().isPresent() || state.avatar()) return;
        // Someone who already forged a cauldron knows how; everything else is learned anew.
        var alchemy = AlchemyContent.record(player).forged() ? AlchemyRecord.EMPTY.forge() : AlchemyRecord.EMPTY;
        var side = player.position().add(net.minecraft.world.phys.Vec3.directionFromRotation(0, player.getYRot() + 90).scale(1.5));
        var at = player.level().noCollision(player.getBoundingBox().move(side.subtract(player.position()))) ? side : player.position();
        player.setAttached(DemonContent.STATE, state.withOther(new Body(Cultivation.MORTAL, SpellBook.EMPTY, SoulStore.EMPTY, alchemy, Tempering.NONE, player.level().dimension(), at, player.getYRot(), 20, SecretRealms.age(player.level(), at))));
        figure(player);
        player.sendSystemMessage(Component.translatable("cultivation.message.avatar_made", Component.keybind("key.cultivation.swap_body")).withStyle(ChatFormatting.GOLD));
        burst(player.level(), at);
        player.level().playSound(null, at.x, at.y, at.z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 0.7f);
        Guide.grant(player, "ch7/avatar");
    }

    /** Leaves one body where it is and wakes up in the other, wherever that is. */
    public static void swap(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() && !SoulWalk.away(player)) return;
        if (!made(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_avatar"));
            return;
        }
        if (Tribulations.active(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.swap_busy"));
            return;
        }
        // Ends whatever runs, and brings a wandering soul home first.
        Cultivations.stopArts(player);
        player.stopRiding();
        settle(player);
        var state = DemonContent.state(player);
        Body next = state.other().orElseThrow();
        Body resting = new Body(Cultivations.of(player), player.getAttachedOrElse(CultivationMod.SPELL_BOOK, SpellBook.EMPTY), player.getAttachedOrElse(SoulContent.SOULS, SoulStore.EMPTY),
            AlchemyContent.record(player), BodyArts.tempering(player), player.level().dimension(), player.position(), player.getYRot(), Math.max(1, player.getHealth()), SecretRealms.age(player.level(), player.position()));
        burst(player.level(), player.position());
        discard(player);
        player.setAttached(CultivationMod.CULTIVATION, next.cultivation());
        player.setAttached(CultivationMod.SPELL_BOOK, next.spells());
        player.setAttached(SoulContent.SOULS, next.souls());
        player.setAttached(AlchemyContent.RECORD, next.alchemy());
        player.setAttached(BodyArts.TEMPERING, next.tempering());
        player.setAttached(DemonContent.STATE, state.swap(resting));
        // Without its world (a mod that is gone) the body is simply here.
        ServerLevel level = player.level().getServer().getLevel(next.dimension());
        if (level != null) player.teleportTo(level, next.position().x, next.position().y, next.position().z, Set.of(), next.yaw(), 0, true);
        SafeFall.grant(player);
        Cultivations.applyRealm(player);
        player.setHealth(Math.min(player.getMaxHealth(), next.health()));
        DemonArts.follow(player);
        figure(player);
        burst(player.level(), player.position());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 0.7f);
        player.sendOverlayMessage(Component.translatable(active(player) ? "cultivation.message.in_avatar" : "cultivation.message.in_demon").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (active(player) && Cultivations.path(player) == null)
            player.sendSystemMessage(Component.translatable("cultivation.message.avatar_choose", Component.keybind("key.cultivation.menu")).withStyle(ChatFormatting.GRAY));
    }

    private static void burst(ServerLevel level, net.minecraft.world.phys.Vec3 at) {
        level.sendParticles(new DustParticleOptions(0xA80C1C, 1.8f), at.x, at.y + 1, at.z, 50, 0.35, 0.7, 0.35, 0);
    }

    // --- the likeness of the resting body

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 == 0) for (ServerPlayer player : server.getPlayerList().getPlayers()) figure(player);
    }

    /** A body that rested in a secret realm which is gone by now sits beside its gate. */
    private static void settle(ServerPlayer player) {
        var state = DemonContent.state(player);
        var body = state.other().orElse(null);
        if (body == null) return;
        var instead = SecretRealms.refuge(player.level().getServer(), body.dimension(), body.position(), body.age());
        if (instead == null) return;
        discard(player);
        player.setAttached(DemonContent.STATE, state.withOther(body.moved(instead.level().dimension(), instead.at(), instead.yaw())));
    }

    /** Puts the likeness where the resting body is, once that place is loaded. It is never saved, so it cannot be left over. */
    private static void figure(ServerPlayer player) {
        settle(player);
        Body body = DemonContent.state(player).other().orElse(null);
        Mannequin shown = FIGURES.get(player.getUUID());
        if (body == null) {
            if (shown != null) discard(player);
            return;
        }
        if (shown != null && !shown.isRemoved()) return;
        ServerLevel level = player.level().getServer().getLevel(body.dimension());
        if (level == null || !level.isPositionEntityTicking(BlockPos.containing(body.position()))) return;
        var figure = SoulWalk.likeness(player, level, body.position(), body.yaw());
        figure.addTag(TAG);
        level.addFreshEntity(figure);
        SeatEntity.sit(figure);
        FIGURES.put(player.getUUID(), figure);
    }

    public static void discard(ServerPlayer player) {
        Mannequin shown = FIGURES.remove(player.getUUID());
        if (shown == null) return;
        Entity seat = shown.getVehicle();
        shown.discard();
        if (seat != null) seat.discard();
    }

    static void clear() { FIGURES.clear(); }
}
