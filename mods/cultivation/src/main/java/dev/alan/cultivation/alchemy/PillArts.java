package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.Targets;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The pill path. Its realms are the nine grades of alchemist, and only better pills lead to the next one. */
public final class PillArts implements Path.Arts {
    public static final PillArts INSTANCE = new PillArts();
    /** Slot 0 is the wheel, which lives on the client. */
    public static final int WHEEL = 0, CAST = 1, FUSE = 2, MIST = 3, OPEN = 4;
    public static final int FUSE_REALM = 1, MIST_REALM = 3, NATIVE_REALM = 5;
    private static final double MIST_RADIUS = 6;
    private PillArts() {}

    @Override public @Nullable Component barred(ServerPlayer player) {
        return AlchemyContent.record(player).forged() ? null : Component.translatable("cultivation.message.need_cauldron");
    }

    @Override public int nextRealm(Player player, PathProgress progress, List<Realm> ladder) {
        int best = AlchemyContent.record(player).best() - 1;
        return best > progress.realm() && best < ladder.size() ? best : -1;
    }

    /** The sixth grade. */
    @Override public int nascentRealm() { return NATIVE_REALM; }

    /** What was brewed at the new grade before the tribulation counts right away. */
    @Override public void brokeThrough(ServerPlayer player) {
        int realm = Cultivations.progress(player).realm(), kinds = AlchemyContent.record(player).kinds(realm + 1);
        Cultivations.update(player, p -> new PathProgress(p.realm(), Math.max(p.cultivation(), kinds), p.mastery()));
        Guide.grant(player, "ch7/alchemist");
        if (realm == Grade.MAX - 1) Guide.grant(player, "ch7/ninth_grade");
        if (realm >= NATIVE_REALM && !ElementStore.nativeCauldron(player).bound())
            player.sendSystemMessage(Component.translatable("cultivation.message.may_bind", Component.keybind("key.cultivation.art_5")).withStyle(ChatFormatting.GOLD));
    }

    /** All skills but the spirit, which is called and sent away. */
    @Override public boolean repeats(ServerPlayer player, int slot) { return slot == CAST && selected(player) != CauldronSkill.SPIRIT; }

    @Override public void use(ServerPlayer player, int slot) {
        int realm = Cultivations.progress(player).realm();
        switch (slot) {
            case CAST -> CauldronSkills.use(player);
            case FUSE -> { if (reached(player, realm, FUSE_REALM, "cultivation.art.fuse")) fuse(player); }
            case MIST -> { if (reached(player, realm, MIST_REALM, "cultivation.art.mist")) mist(player); }
            case OPEN -> { if (reached(player, realm, NATIVE_REALM, "cultivation.alchemy.native")) open(player); }
            default -> {}
        }
    }

    private static boolean reached(ServerPlayer player, int realm, int needed, String art) {
        if (realm >= needed) return true;
        player.sendOverlayMessage(Component.translatable("cultivation.message.needs_realm", Component.translatable(art), Component.translatable(Realm.ALCHEMIST.get(needed).translationKey())));
        return false;
    }

    /** Three pills in hand become one of the next grade; sneaking does it with the whole stack. */
    public static void fuse(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        int grade = PillItem.grade(held);
        if (!(held.getItem() instanceof PillItem item) || held.getCount() < 3 || grade >= Brewing.limit(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.fuse_hint"));
            return;
        }
        int times = player.isShiftKeyDown() ? held.getCount() / 3 : 1;
        held.shrink(times * 3);
        ItemStack better = PillItem.stack(item.pill, grade + 1, times);
        player.sendOverlayMessage(Component.translatable("cultivation.message.fused", better.getHoverName(), times));
        Brewing.give(player, better);
        player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.4, player.getZ(), 40, 0.4, 0.4, 0.4, 0.5);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.5f);
    }

    /** Crushes one pill: everyone around who is no enemy gets its whole effect. */
    private static void mist(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof PillItem item)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.mist_hint"));
            return;
        }
        int grade = PillItem.grade(held);
        held.consume(1, player);
        var level = player.level();
        for (LivingEntity friend : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(MIST_RADIUS),
            e -> e.isAlive() && !e.isSpectator() && !Targets.isEnemy(player, e))) PillEffects.apply(friend, item.pill, grade);
        level.sendParticles(new DustParticleOptions(item.pill.color, 2.5f), player.getX(), player.getY() + 1, player.getZ(), 220, MIST_RADIUS / 2, 0.7, MIST_RADIUS / 2, 0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 0.8f);
    }

    /** With a new kind of cauldron in hand: bind or devour it. Otherwise light the bound one, wherever the player is. */
    private static void open(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        CauldronType type = AlchemyContent.typeOf(held);
        NativeCauldron cauldron = ElementStore.nativeCauldron(player);
        if (type != null && type.bindable() && !cauldron.kinds().contains(type)) {
            boolean first = !cauldron.bound();
            held.shrink(1);
            player.setAttached(AlchemyContent.NATIVE, cauldron.devour(type));
            if (first) ElementStore.meld(player, true);
            player.sendSystemMessage(Component.translatable(first ? "cultivation.message.bound" : "cultivation.message.devoured",
                Component.translatable("block.cultivation." + type.key())).withStyle(ChatFormatting.GOLD));
            player.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 80, 0.5, 0.8, 0.5, 0.3);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 0.7f);
            Guide.grant(player, "ch7/native_cauldron");
        } else if (!cauldron.bound()) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.bind_hint"));
        } else {
            AlchemyMenu.open(player, cauldron.best().orElseThrow(), p -> ElementStore.nativeCauldron(p).bound() && Brewing.alchemist(p));
        }
    }

    /** From the cultivation screen, on any path: the store inside the bound cauldron. */
    public static void openStore(ServerPlayer player) {
        if (ElementStore.nativeCauldron(player).bound()) AlchemyMenu.open(player, null, ElementStore::exists);
    }

    @Override public void stop(ServerPlayer player) { CauldronSkills.end(player); }

    public static void select(ServerPlayer player, CauldronSkill skill) {
        if (Cultivations.path(player) == CultivationMod.PILL && skill.known(ElementStore.nativeCauldron(player))) AlchemyContent.update(player, r -> r.select(skill));
    }

    /** What the cast key does now; wood refining until something else is picked. */
    public static CauldronSkill selected(Player player) {
        return AlchemyContent.record(player).selected().filter(s -> s.known(ElementStore.nativeCauldron(player))).orElse(CauldronSkill.REFINE_WOOD);
    }
}
