package dev.alan.mechanism.client;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.alan.mechanism.Blueprint;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Puppet;
import dev.alan.mechanism.Scroll;
import dev.alan.mechanism.Site;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What one does with a blueprint in the hand: it goes where one looks until a click fixes it, can be turned and moved, and is then given to puppets. */
public final class Drawing {
    private static final int JADE = 0xFF78ECE2, GOLD = 0xFFF2C14E, RED = 0xFFE0705A;
    /** Places compared with the world in one tick, blocked places that are marked, and ticks for which the work of a puppet is shown. */
    private static final int LOOKED = 8192, MOST_MARKED = 256, SHOWN = 200, KEPT = 4;

    /** What the server has told; null while it is on the way. */
    private static final Map<UUID, CompletableFuture<@Nullable Blueprint>> PLANS = new LinkedHashMap<>();
    private static @Nullable Site site;
    private static @Nullable ResourceKey<Level> dimension;
    private static boolean fixed, off, down;
    private static int shown;
    private static @Nullable Ghost ghost;

    private static @Nullable Site checked;
    private static int cursor, blocked = -1, counting;
    private static List<BlockPos> marked = List.of(), marking = new ArrayList<>();

    private Drawing() {}

    public static @Nullable Site site() { return site; }
    public static boolean fixed() { return fixed; }
    /** How many places are taken by something else, or -1 while it is still counting. */
    public static int blocked() { return blocked; }
    /** For tests: whether everything is drawn, and what it took. */
    public static boolean drawn() { return ghost != null && ghost.done(); }
    public static String figures() { return ghost == null ? "" : ghost.quads() + " quads, " + ghost.frames + " frames, longest " + ghost.worst / 1000 / 1000.0 + " ms" + (ghost.tooMuch() ? ", too much" : ""); }

    static @Nullable Scroll held(@Nullable Player player) { return player != null && player.getMainHandItem().is(MechanismsMod.SCROLL_ITEM) ? player.getMainHandItem().get(MechanismsMod.SCROLL) : null; }

    private static void forget() {
        site = checked = null;
        fixed = off = false;
        shown = 0;
        if (ghost != null) ghost.close();
        ghost = null;
    }

    static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> {
            forget();
            PLANS.clear();
        }));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Plan.TYPE, (what, context) -> {
            var waiting = PLANS.get(what.plan());
            if (waiting == null || waiting.isDone()) return;
            CompletableFuture.supplyAsync(() -> what.blocks().length == 0 ? null : Blueprint.unpack(what.blocks()), Util.backgroundExecutor()).whenComplete((plan, problem) -> {
                if (problem != null) MechanismsMod.LOG.warn("Could not read a blueprint", problem);
                waiting.complete(problem == null ? plan : null);
            });
        });
        // Failing on the client keeps the click from being sent.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player, null));
        UseItemCallback.EVENT.register((player, level, hand) -> use(player, null));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> use(player, entity));
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            if (held(player) == null) return false;
            if (clicks > 0 && player.isSecondaryUseActive()) cancel();
            return true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Drawing::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(Drawing::prepare);
    }

    // --- by hand

    private static InteractionResult use(Player who, @Nullable Entity entity) {
        if (!who.level().isClientSide() || held(who) == null || !(who instanceof LocalPlayer player)) return InteractionResult.PASS;
        if (down) return InteractionResult.FAIL;
        down = true;
        if (off || site == null) off = false;
        else if (entity instanceof Puppet puppet) give(puppet);
        else if (player.isSecondaryUseActive()) turn();
        else if (!fixed) {
            fixed = true;
            Ruler.say("mechanism.scroll.fixed");
        } else Minecraft.getInstance().gui.setScreen(new PlanScreen(held(player)));
        return InteractionResult.FAIL;
    }

    private static void give(Puppet puppet) {
        if (!fixed) Ruler.say("mechanism.scroll.fix_first");
        else ClientPlayNetworking.send(new Payloads.Build(puppet.getId(), site.at(), site.turn()));
    }

    /** For tests, which put it where they want it. */
    public static void fix(Site where) {
        site = where;
        fixed = true;
        off = false;
        if (Minecraft.getInstance().level != null) dimension = Minecraft.getInstance().level.dimension();
    }

    static void turn() { if (site != null) site = site.turned(); }
    static void move(Direction way) { if (site != null) site = site.moved(site.at().relative(way)); }
    static void pickUp() { fixed = false; }
    static void cancel() {
        forget();
        off = true;
        Ruler.say("mechanism.scroll.off");
    }

    /** Shows what a puppet is building. */
    static void show(Site what) {
        fix(what);
        shown = SHOWN;
    }

    private static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (!client.options.keyUse.isDown()) down = false;
        if (player == null) return;
        if (dimension != player.level().dimension()) {
            forget();
            dimension = player.level().dimension();
        }
        if (shown > 0) shown--;
        var scroll = held(player);
        if (scroll != null) {
            if (site == null || !site.plan().equals(scroll.plan())) {
                boolean stay = off && site == null;
                if (site != null) forget();
                off = stay;
                if (!off) site = new Site(scroll.plan(), player.blockPosition(), 0, scroll.size());
            }
            if (site != null && !fixed && client.gui.screen() == null) follow(player);
        }
        if (!visible(player)) return;
        plan(site.plan());
        compare(player.level());
        outline(client);
    }

    private static boolean visible(@Nullable Player player) {
        var scroll = held(player);
        return site != null && (scroll != null && scroll.plan().equals(site.plan()) || shown > 0);
    }

    /** Its middle goes where one looks, on top of what is there. */
    private static void follow(LocalPlayer player) {
        BlockPos at;
        if (player.pick(Ruler.RANGE, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) at = player.level().getBlockState(hit.getBlockPos()).canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        else at = BlockPos.containing(player.getEyePosition().add(player.getViewVector(1).scale(8 + Math.max(site.wide(), site.deep()) / 2.0)));
        site = site.moved(at.offset(-site.wide() / 2, 0, -site.deep() / 2));
    }

    /** What is on it, asked for the first time that it is needed. */
    private static @Nullable Blueprint plan(UUID id) {
        var plan = PLANS.get(id);
        if (plan == null) {
            if (PLANS.size() >= KEPT) PLANS.remove(PLANS.keySet().iterator().next());
            PLANS.put(id, plan = new CompletableFuture<>());
            ClientPlayNetworking.send(new Payloads.AskPlan(id));
        }
        return plan.getNow(null);
    }

    // --- what is in the way

    private static void compare(Level level) {
        var plan = plan(site.plan());
        if (plan == null || !plan.size.equals(site.size())) return;
        if (!site.equals(checked)) {
            checked = site;
            cursor = counting = 0;
            blocked = -1;
            marked = List.of();
            marking = new ArrayList<>();
        }
        int x = plan.size.getX(), z = plan.size.getZ();
        for (int i = 0; i < LOOKED && cursor < plan.cells(); i++, cursor++) {
            if (plan.kind(cursor) == 0) continue;
            BlockPos pos = site.place(cursor % x, cursor / x / z, cursor / x % z);
            BlockState there = level.getBlockState(pos);
            if (!Blueprint.blocked(plan.state(cursor), there)) continue;
            counting++;
            if (marking.size() < MOST_MARKED) marking.add(pos);
        }
        if (cursor < plan.cells()) return;
        blocked = counting;
        marked = marking;
        cursor = counting = 0;
        marking = new ArrayList<>();
    }

    private static void outline(Minecraft client) {
        try (var ignored = client.collectPerTickGizmos()) {
            AABB box = Ruler.box(site.frame());
            Gizmos.cuboid(box.inflate(0.02), GizmoStyle.stroke(fixed ? GOLD : JADE, 2.5f)).setAlwaysOnTop();
            for (BlockPos pos : marked) Gizmos.cuboid(pos, 0.01f, GizmoStyle.strokeAndFill(RED, 1.5f, 0x38E0705A)).setAlwaysOnTop();
            Component text = ghost != null && ghost.tooMuch() ? Component.translatable("mechanism.scroll.too_much") : blocked > 0 ? Component.translatable("mechanism.scroll.blocked", blocked)
                : Component.literal(site.wide() + "×" + site.high() + "×" + site.deep());
            Gizmos.billboardText(text.getString(), box.getCenter().with(Direction.Axis.Y, box.maxY + 0.5), TextGizmo.Style.forColorAndCentered(blocked > 0 ? RED : fixed ? GOLD : JADE).withScale(0.6f)).setAlwaysOnTop();
        }
    }

    // --- drawing it

    private static void prepare(LevelRenderContext context) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !visible(mc.player)) return;
        var plan = plan(site.plan());
        if (plan == null || !plan.size.equals(site.size())) return;
        if (ghost == null || ghost.plan != plan || ghost.turn != site.turn()) {
            if (ghost != null) ghost.close();
            ghost = new Ghost(plan, site);
        }
        Vec3 eye = context.levelState().cameraRenderState.pos;
        ghost.prepare(site.at(), eye);
    }

    /** @param pass what is being drawn into; null if there is none and it needs its own */
    public static void render(@Nullable RenderPass pass) { if (ghost != null) ghost.render(pass); }
}
