package dev.alan.cultivation.soul;

import dev.alan.cultivation.pet.SpiritPet;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.alchemy.CauldronSpirit;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.spell.Meditation;
import dev.alan.cultivation.spell.StoneMeditation;
import dev.alan.cultivation.spell.Spells;
import dev.alan.cultivation.spell.TreeSpirit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The soul path: gathering and refining souls, the host of the banner, main souls, possession, the war soul and the night parade. */
public final class SoulArts implements Path.Arts {
    public static final SoulArts INSTANCE = new SoulArts();
    /** Slot 0 shows the inside of the banner, which lives on the client. */
    public static final int BANNER = 0, WAVE = 1, POSSESS = 2, WAR = 3, PARADE = 4;
    public static final int WAVE_REALM = 1, MAIN_REALM = 2, WAR_REALM = 3, PARADE_REALM = 4;
    /** Damage of everything the banner does at 100%, by realm and before the number of souls counts. */
    private static final float[] POWER = {4, 6, 10, 18, 32};
    /** Soul power refined per second, by realm. */
    private static final int[] REFINE = {25, 50, 100, 200, 400};
    /** How far souls show through walls, by realm. */
    private static final int[] SIGHT = {16, 24, 32, 48, 64};
    /** Ticks until a fallen soul has condensed again. */
    private static final int SOUL_RETURNS = 60, MAIN_RETURNS = 200;
    static final int WAR_TICKS = 600, PARADE_TICKS = 100, PER_TICK = 2;

    /** What is out of a banner right now. Never saved: it ends on logout. */
    private static final class Host {
        boolean waving;
        final Map<Integer, SoulEntity> souls = new HashMap<>();
        final Map<Identifier, SoulEntity> mains = new LinkedHashMap<>();
        /** Server tick from which a place may be filled again. */
        final Map<Object, Integer> returns = new HashMap<>();
        @Nullable SoulEntity war;
        int warEnds, parade;
    }

    private static final Map<UUID, Host> HOSTS = new HashMap<>();
    private SoulArts() {}

    public static void clear() {
        HOSTS.clear();
        Possession.clear();
    }

    private static Host host(ServerPlayer player) { return HOSTS.computeIfAbsent(player.getUUID(), id -> new Host()); }

    public static SoulStore store(Player player) { return player.getAttachedOrElse(SoulContent.SOULS, SoulStore.EMPTY); }

    static void update(ServerPlayer player, UnaryOperator<SoulStore> change) {
        var before = store(player);
        var after = change.apply(before);
        if (!after.equals(before)) player.setAttached(SoulContent.SOULS, after);
    }

    /** Whether an art is switched on; both sides know. */
    public static boolean on(Player player, int slot) { return (player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0) >> slot & 1) != 0; }

    public static int sight(int realm) { return SIGHT[Math.clamp(realm, 0, SIGHT.length - 1)]; }
    public static int refining(int realm) { return REFINE[Math.clamp(realm, 0, REFINE.length - 1)]; }

    public static float power(Player player) {
        return (float) (POWER[Math.clamp(Cultivations.progress(player).realm(), 0, POWER.length - 1)] * store(player).strength()) * (player instanceof ServerPlayer server ? DemonArts.share(server) : 1);
    }

    public static double mainHealth(SoulStore store, EntityType<?> type, float power) { return Math.min(1024, (SoulKind.health(type) + power * 5) * store.growth(SoulKind.id(type))); }
    public static float mainDamage(SoulStore store, EntityType<?> type, float power) { return (float) ((power * 0.8 + Possession.attack(type) * 0.5) * store.growth(SoulKind.id(type))); }

    public static boolean hasBanner(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(SoulContent.BANNER)) return true;
        return false;
    }

    @Override public @Nullable Component barred(ServerPlayer player) { return hasBanner(player) ? null : Component.translatable("cultivation.message.need_banner"); }

    // --- gathering

    /** Players keep theirs, and conjured or lifeless things have none. */
    public static boolean hasSoul(LivingEntity entity) {
        return !(entity instanceof Player || entity instanceof SoulEntity || entity instanceof SpiritPet || entity instanceof TreeSpirit || entity instanceof CauldronSpirit || entity instanceof ArmorStand || entity instanceof Mannequin);
    }

    /** Something died: when a soul cultivator with a banner did it, the soul flies into the banner. */
    static void gather(LivingEntity dead) {
        if (!hasSoul(dead) || !(dead.getKillCredit() instanceof ServerPlayer player)) return;
        // A demon eats what the soul is worth; the banner keeps the empty shape.
        if (DemonArts.is(player) && hasBanner(player)) add(player, dead.getType(), 1, 0);
        if (Cultivations.path(player) != CultivationMod.SOUL) return;
        if (!hasBanner(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_banner"));
            return;
        }
        EntityType<?> type = dead.getType();
        int worth = SoulStore.worth(dead.getMaxHealth(), !(dead instanceof Enemy), dead.getMaxHealth() >= SoulKind.MIGHTY, SoulKind.boss(dead));
        add(player, type, 1, worth);
        player.sendOverlayMessage(Component.translatable("cultivation.message.gathered_soul", type.getDescription(), worth, store(player).pending()).withStyle(ChatFormatting.DARK_AQUA));
        Guide.grant(player, "ch7/first_soul");
        var level = player.level();
        // A trail from the body to the banner.
        Vec3 from = dead.getBoundingBox().getCenter(), to = player.position().add(0, 1.2, 0);
        int steps = (int) Math.clamp(from.distanceTo(to) * 1.5, 4, 40);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps).add(0, Math.sin(i * Math.PI / steps), 0);
            level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, 1f);
    }

    /** Puts souls into the store; also for the command. */
    public static void add(ServerPlayer player, EntityType<?> type, int count, int power) { update(player, s -> s.gather(SoulKind.id(type), count, power)); }

    /** For the command: souls with the power their kind usually has. */
    public static void addUsual(ServerPlayer player, EntityType<?> type, int count) {
        int worth = SoulStore.worth(SoulKind.health(type), type.getCategory().isFriendly(), SoulKind.health(type) >= SoulKind.MIGHTY, SoulKind.is(type, SoulKind.BOSS));
        add(player, type, count, (int) Math.min(Integer.MAX_VALUE, (long) worth * count));
    }

    // --- refining

    @Override public void meditate(ServerPlayer player) { Meditation.toggle(player); }

    private static void refine(ServerPlayer player) {
        if (!Meditation.active(player)) return;
        var store = store(player);
        var level = player.level();
        if (player.tickCount % 3 == 0) {
            double angle = player.tickCount * 0.3, radius = 1.5 - player.tickCount % 24 / 24.0;
            if (store.pending() > 0) for (int i = 0; i < 2; i++) level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX() + Math.cos(angle + i * Math.PI) * radius,
                player.getY() + 0.3 + player.tickCount % 24 / 18.0, player.getZ() + Math.sin(angle + i * Math.PI) * radius, 1, 0, 0, 0, 0);
        }
        if (player.tickCount % 20 != 0) return;
        Path path = CultivationMod.SOUL;
        PathProgress progress = Cultivations.progress(player);
        // What the realm cannot hold any more waits for the next one.
        int room = progress.realm(path.realms()).need() - progress.cultivation();
        int amount = Math.min((int) Math.round(refining(progress.realm()) * dev.alan.cultivation.array.Arrays.meditation(player) * dev.alan.cultivation.garden.PlantArts.meditation(player)), Math.min(room, store.pending()));
        if (amount <= 0) {
            player.sendOverlayMessage(Component.translatable(room <= 0 ? "cultivation.message.refine_peak" : "cultivation.message.refine_empty"));
            return;
        }
        update(player, s -> s.refine(amount));
        player.sendOverlayMessage(Component.translatable("cultivation.message.refining", amount, store(player).pending()));
        Cultivations.practise(player, amount, 0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.5f, 0.6f);
        Guide.grant(player, "ch7/refining");
        refineWithStone(player);
    }

    /** A stone in hand refines more soul power at once. It adds none of its own, so it is kept when there is nothing left to refine. */
    private static void refineWithStone(ServerPlayer player) {
        var stack = StoneMeditation.ready(player);
        PathProgress progress = Cultivations.progress(player);
        int room = progress.realm(CultivationMod.SOUL.realms()).need() - progress.cultivation();
        int amount = Math.min(StoneMeditation.worth(stack), Math.min(room, store(player).pending()));
        if (amount <= 0) return;
        update(player, s -> s.refine(amount));
        Cultivations.practise(player, amount, 0);
        player.sendOverlayMessage(Component.translatable("cultivation.message.stone_refined", StoneMeditation.consume(player, stack), amount, store(player).pending()));
    }

    // --- arts

    @Override public void use(ServerPlayer player, int slot) {
        int realm = Cultivations.progress(player).realm();
        if (Meditation.active(player)) player.stopRiding();
        var store = store(player);
        switch (slot) {
            case WAVE -> { if (ready(player, realm, WAVE_REALM, "cultivation.art.wave", store)) wave(player); }
            case POSSESS -> { if (ready(player, realm, MAIN_REALM, "cultivation.art.possess", store)) possess(player); }
            case WAR -> { if (ready(player, realm, WAR_REALM, "cultivation.art.war_soul", store)) war(player); }
            case PARADE -> { if (ready(player, realm, PARADE_REALM, "cultivation.art.parade", store)) parade(player); }
            default -> {}
        }
        sync(player);
    }

    private static boolean ready(ServerPlayer player, int realm, int needed, String art, SoulStore store) {
        Component problem = realm < needed ? Component.translatable("cultivation.message.needs_realm", Component.translatable(art), Component.translatable(Cultivations.path(player).realms().get(needed).translationKey()))
            : !hasBanner(player) ? Component.translatable("cultivation.message.no_banner")
            : store.souls().isEmpty() ? Component.translatable("cultivation.message.no_souls") : null;
        if (problem == null) return true;
        player.sendOverlayMessage(problem);
        return false;
    }

    private static void wave(ServerPlayer player) {
        var host = host(player);
        host.waving = !host.waving;
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        if (host.waving) {
            host.returns.clear();
            sound(player, SoundEvents.RAID_HORN.value(), 0.4f, 1.6f);
            sound(player, SoundEvents.SOUL_ESCAPE.value(), 1.5f, 0.8f);
            muster(player, host);
            Guide.grant(player, "ch7/soul_host");
        } else {
            recall(host);
            sound(player, SoundEvents.SOUL_ESCAPE.value(), 1.5f, 0.5f);
        }
    }

    private static void recall(Host host) {
        host.souls.values().forEach(SoulEntity::leave);
        host.mains.values().forEach(SoulEntity::leave);
        host.souls.clear();
        host.mains.clear();
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Fills every place that is empty and may be filled. */
    private static void muster(ServerPlayer player, Host host) {
        int now = player.level().getServer().getTickCount();
        var store = store(player);
        int realm = Cultivations.progress(player).realm();
        float power = power(player);
        sweep(host.souls, host, now, SOUL_RETURNS);
        sweep(host.mains, host, now, MAIN_RETURNS);
        if (!host.waving) return;
        Vec3 chest = player.position().add(0, 1, 0);
        for (int i = 0; i < SoulStore.host(realm); i++) {
            if (host.souls.containsKey(i) || host.returns.getOrDefault(i, 0) > now) continue;
            EntityType<?> type = random(store, player.getRandom());
            if (type == null) break;
            host.souls.put(i, SoulEntity.spawn(player, type, SoulEntity.Role.SOUL, i, chest, SoulKind.fit(type, 1.6), Math.min(40, SoulKind.health(type)) + power, power * 0.5f));
        }
        // While the giant walks, the main souls are inside it.
        if (host.war != null || realm < MAIN_REALM || DemonArts.is(player)) return;
        for (Identifier id : store.mains()) {
            if (host.mains.containsKey(id) || host.returns.getOrDefault(id, 0) > now) continue;
            SoulKind.type(id).ifPresent(type -> host.mains.put(id, SoulEntity.spawn(player, type, SoulEntity.Role.MAIN, store.mains().indexOf(id), chest,
                SoulKind.fit(type, 2.6), mainHealth(store, type, power), mainDamage(store, type, power))));
        }
    }

    private static <K> void sweep(Map<K, SoulEntity> places, Host host, int now, int delay) {
        places.entrySet().removeIf(e -> {
            if (!e.getValue().isRemoved()) return false;
            // Only the fallen need time; one that was left behind in another world is back at once.
            if (e.getValue().getRemovalReason() == Entity.RemovalReason.KILLED) host.returns.put(e.getKey(), now + delay);
            return true;
        });
    }

    /** Kinds with many souls turn up more often. */
    private static @Nullable EntityType<?> random(SoulStore store, RandomSource random) {
        var types = new ArrayList<EntityType<?>>();
        var weights = new ArrayList<Integer>();
        long sum = 0;
        for (var entry : store.souls().entrySet()) {
            var type = SoulKind.type(entry.getKey()).orElse(null);
            if (type == null) continue;
            types.add(type);
            weights.add(entry.getValue());
            sum += entry.getValue();
        }
        if (sum <= 0) return null;
        long pick = (long) (random.nextDouble() * sum);
        for (int i = 0; i < types.size(); i++) if ((pick -= weights.get(i)) < 0) return types.get(i);
        return types.getLast();
    }

    private static void possess(ServerPlayer player) {
        if (Possession.of(player).isPresent()) {
            Possession.end(player);
            sound(player, SoundEvents.SOUL_ESCAPE.value(), 1.5f, 1.4f);
            return;
        }
        EntityType<?> type = store(player).vessel().flatMap(SoulKind::type).orElse(null);
        if (type == null) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_vessel", Component.keybind("key.cultivation.art_1")));
            return;
        }
        Possession.start(player, type);
        player.sendOverlayMessage(Component.translatable("cultivation.message.possessed", type.getDescription(), Component.translatable(SoulSkill.of(type).translationKey())).withStyle(ChatFormatting.AQUA));
        Guide.grant(player, "ch7/possession");
    }

    /** Right-click with the banner while a soul is in the body. */
    static void hostSkill(ServerPlayer player) {
        Possession.of(player).ifPresent(type -> {
            var skill = SoulSkill.of(type);
            skill.use(Spells.aim(player, power(player), 1, skill == SoulSkill.BLINK ? 48 : Spells.RANGE));
        });
    }

    private static void war(ServerPlayer player) {
        var host = host(player);
        if (host.war != null) {
            endWar(player, host);
            return;
        }
        var store = store(player);
        var mains = new ArrayList<EntityType<?>>();
        for (Identifier id : store.mains()) SoulKind.type(id).ifPresent(mains::add);
        if (mains.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_mains"));
            return;
        }
        float power = power(player), damage = power * 1.5f;
        double health = 0;
        EntityType<?> face = mains.getFirst();
        for (EntityType<?> type : mains) {
            damage += mainDamage(store, type, power) * 0.5f;
            health += mainHealth(store, type, power) * 2;
            // The mightiest of them lends its shape.
            if (SoulKind.health(type) > SoulKind.health(face)) face = type;
        }
        host.mains.values().forEach(SoulEntity::leave);
        host.mains.clear();
        double scale = Math.min(16, 7 / Math.max(face.getDimensions().height(), face.getDimensions().width() * 0.8));
        Vec3 at = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(-3));
        host.war = SoulEntity.spawn(player, face, SoulEntity.Role.WAR, 0, at, scale, Math.min(1024, health), damage);
        host.warEnds = player.level().getServer().getTickCount() + WAR_TICKS;
        player.level().sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 3, at.z, 150, 1.5, 3, 1.5, 0.08);
        sound(player, SoundEvents.WITHER_SPAWN, 0.7f, 0.7f);
        Guide.grant(player, "ch7/war_soul");
    }

    private static void endWar(ServerPlayer player, Host host) {
        if (host.war != null && !host.war.isRemoved()) host.war.leave();
        host.war = null;
        // They were not beaten one by one, so they are back at once.
        muster(player, host);
    }

    private static void parade(ServerPlayer player) {
        var host = host(player);
        if (host.parade > 0) {
            host.parade = 0;
            return;
        }
        host.parade = PARADE_TICKS;
        player.level().sendParticles(ParticleTypes.SCULK_SOUL, player.getX(), player.getY() + 1, player.getZ(), 200, 3, 1.5, 3, 0.1);
        sound(player, SoundEvents.WARDEN_ROAR, 1.5f, 0.7f);
        sound(player, SoundEvents.RAID_HORN.value(), 0.6f, 0.7f);
        Guide.grant(player, "ch7/night_parade");
    }

    private static void march(ServerPlayer player, Host host) {
        var random = player.getRandom();
        var store = store(player);
        for (int i = 0; i < PER_TICK; i++) {
            EntityType<?> type = random(store, random);
            if (type == null) return;
            double angle = (PARADE_TICKS - host.parade) * 0.35 + i * Math.PI * 2 / PER_TICK;
            Vec3 out = new Vec3(Math.cos(angle), 0.05 + random.nextDouble() * 0.15, Math.sin(angle)).normalize();
            SoulEntity.spawn(player, type, SoulEntity.Role.PARADE, i, player.position().add(out.x * 1.5, 0.3 + random.nextDouble(), out.z * 1.5), SoulKind.fit(type, 2.2), 20, power(player) * 0.8f).march(out);
        }
    }

    // --- orders from the banner screen

    public enum Order { MAIN, VESSEL, SIGHT }

    public static void order(ServerPlayer player, Order order, Identifier id) {
        if (Cultivations.path(player) != CultivationMod.SOUL) return;
        if (order == Order.SIGHT) {
            update(player, SoulStore::toggleSight);
            return;
        }
        EntityType<?> type = SoulKind.type(id).orElse(null);
        int realm = Cultivations.progress(player).realm();
        if (type == null || store(player).count(id) == 0 || realm < MAIN_REALM) return;
        if (order == Order.VESSEL) {
            boolean inside = Possession.of(player).filter(t -> t == type).isPresent();
            update(player, s -> s.withVessel(id));
            if (inside) Possession.end(player);
            else if (!ShapeshiftLink.transformed(player) && player.isAlive() && !player.isSpectator()) {
                Possession.end(player);
                possess(player);
            }
            sync(player);
            return;
        }
        var store = store(player);
        if (!store.mains().contains(id)) {
            if (!store.canCondense(id, SoulKind.great(type)) || store.mains().size() >= SoulStore.maxMains(realm)) return;
            player.sendSystemMessage(Component.translatable("cultivation.message.condensed", type.getDescription()).withStyle(ChatFormatting.GOLD));
            sound(player, SoundEvents.BEACON_ACTIVATE, 1f, 0.7f);
            Guide.grant(player, "ch7/main_soul");
        }
        update(player, s -> s.toggleMain(id));
        var out = host(player).mains.remove(id);
        if (out != null) out.leave();
    }

    /** For the command: condenses the strongest kinds in the banner until the realm allows no more. @return how many main souls there are now */
    public static int condenseStrongest(ServerPlayer player) {
        store(player).souls().keySet().stream().sorted(java.util.Comparator.comparingDouble((Identifier id) -> SoulKind.type(id).map(SoulKind::health).orElse(0.0)).reversed())
            .filter(id -> !store(player).mains().contains(id)).forEach(id -> order(player, Order.MAIN, id));
        return store(player).mains().size();
    }

    // --- running

    @Override public void tick(ServerPlayer player) {
        if (Cultivations.path(player) == CultivationMod.SOUL) refine(player);
        if (ShapeshiftLink.transformed(player) && Possession.of(player).isPresent()) {
            Possession.end(player);
            sync(player);
        }
        Possession.tick(player);
        Host host = HOSTS.get(player.getUUID());
        if (host == null) return;
        if (host.parade > 0) {
            march(player, host);
            if (--host.parade == 0) sync(player);
        }
        if (host.war != null && (host.war.isRemoved() || player.level().getServer().getTickCount() >= host.warEnds)) {
            endWar(player, host);
            sync(player);
        }
        if (player.tickCount % 5 != 0 || !host.waving) return;
        if (hasBanner(player)) muster(player, host);
        else {
            host.waving = false;
            recall(host);
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_banner"));
            sync(player);
        }
    }

    @Override public void stop(ServerPlayer player) {
        if (Meditation.active(player)) player.stopRiding();
        Host host = HOSTS.remove(player.getUUID());
        if (host != null) {
            recall(host);
            if (host.war != null) host.war.leave();
        }
        Possession.end(player);
        sync(player);
    }

    @Override public void brokeThrough(ServerPlayer player) {
        // Set back by a command, or simply grown: only keep what the realm allows.
        int realm = Cultivations.progress(player).realm();
        if (realm < MAIN_REALM) Possession.end(player);
        if (!hasBanner(player)) player.sendSystemMessage(Component.translatable("cultivation.message.make_banner").withStyle(ChatFormatting.GRAY));
        sync(player);
    }

    /** Whether the ordinary souls are out. */
    public static boolean waving(ServerPlayer player) {
        Host host = HOSTS.get(player.getUUID());
        return host != null && host.waving;
    }

    private static void sync(ServerPlayer player) {
        if (DemonArts.is(player)) {
            DemonArts.sync(player);
            return;
        }
        Host host = HOSTS.get(player.getUUID());
        int bits = Possession.of(player).isPresent() ? 1 << POSSESS : 0;
        if (host != null) bits |= (host.waving ? 1 << WAVE : 0) | (host.war != null ? 1 << WAR : 0) | (host.parade > 0 ? 1 << PARADE : 0);
        player.setAttached(CultivationMod.ACTIVE_ARTS, bits);
    }

    /** Everything a player has out, for tests. */
    public static List<SoulEntity> out(ServerPlayer player) {
        return new ArrayList<>(player.level().getEntities(SoulContent.SOUL, e -> !e.isRemoved() && e.servesPlayer(player)));
    }
}
