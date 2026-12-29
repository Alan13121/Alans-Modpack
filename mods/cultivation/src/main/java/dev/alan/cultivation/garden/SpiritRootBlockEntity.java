package dev.alan.cultivation.garden;

import net.minecraft.world.item.ItemStack;
import java.util.Map;
import java.util.HashMap;
import dev.alan.cultivation.alchemy.Brewing;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.grotto.Grottos;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One spirit plant: how old it is, and which blocks are its own. Block after block it turns what stands there into what should,
 * and waits where a chunk is not loaded or somebody is in the way.
 */
public final class SpiritRootBlockEntity extends BlockEntity {
    /** Ticks between two looks for missing blocks, and between two tries to grow where there is no room. */
    public static final int MEND = 12000, RETRY = 200;
    /** How near a player has to be to see the lights in the leaves, and to be told that there is no room. */
    private static final int SIGHT = 64, EARSHOT = 24;

    private Growth growth = Growth.of(0, 0, 0);
    private long seed;
    private @Nullable UUID planter;
    /** The stage that has been built, or is being built. */
    private PlantStage shown = PlantStage.SEED;
    /** The places it has put a block. A player may have taken one since: only a block that is also marked as grown still belongs to it. */
    private final IntOpenHashSet owned = new IntOpenHashSet();
    /** Whether everything of this stage has had its turn, and when that was. */
    private boolean settled = true;
    private long mended;

    /** Whether it looks as it does at night; only for those that {@linkplain Plant#turns() turn}. */
    private boolean open;
    private Harvest harvest = Harvest.NONE;
    /** When the harvest was last worked out. */
    private long tended;
    /** Fruits that hang there right now. The rest of the harvest waits for room. */
    private final IntOpenHashSet fruits = new IntOpenHashSet();
    /** Whether the planter knows that it is full-grown. */
    private boolean told;
    /** How many seconds everybody has been standing under it. */
    final Map<UUID, Integer> standing = new HashMap<>();
    /** The pairs whose time this root keeps, by the root of the other one. */
    final Map<BlockPos, Pairing> pairings = new HashMap<>();
    /** Those who have yet to hear that this plant has come up between two of theirs. */
    private final Set<UUID> news = new HashSet<>();
    /** What {@link PlantEffects} remembers from one moment to the next. */
    final PlantEffects.Memory memory = new PlantEffects.Memory();

    private boolean known, blocked;
    /** Whether it is the world itself that is not high enough. */
    private boolean low;
    private long nextTry;
    /** What a vine has found to climb, and when it looks again; null while that is not known. */
    private @Nullable IntLinkedOpenHashSet trellis;
    private long nextLook;
    /** The shape being built, the places to go through from the ground up, and those that have to wait. */
    private @Nullable TreeShape shape;
    private int @Nullable [] work;
    private int next;
    private final IntArrayList waiting = new IntArrayList();
    /** Where its leaves glow; looked up when somebody is there to see it. */
    private int @Nullable [] lights;
    private int @Nullable [] perches;
    /** Its height once somebody has asked, or -1. */
    private int tall = -1;

    public SpiritRootBlockEntity(BlockPos pos, BlockState state) { super(GardenContent.ROOT_ENTITY, pos, state); }

    public Plant plant() { return ((SpiritRootBlock) getBlockState().getBlock()).plant; }
    public @Nullable UUID planter() { return planter; }
    /** How large it stands there. */
    public PlantStage shown() { return shown; }
    public boolean blocked() { return blocked; }
    /** Whether it is a jianmu one can travel by. */
    public boolean carries() { return plant() == Plant.JIANMU && Jianmu.landing(shown) > 0; }
    /** Whether nothing is left to be built at the moment. */
    public boolean settled() { return settled && work == null && level != null && growth().stage() == shown; }
    public Growth growth() { return level == null ? growth : growth.at(level.getGameTime()); }
    /** How many places it calls its own. */
    public int size() { return owned.size(); }
    public Harvest harvest() { return harvest; }
    public boolean open() { return open; }
    private TreeShape drawing(PlantStage stage, boolean open) { return plant().shape(stage, seed, open, trellis == null ? IntList.of() : new IntArrayList(trellis)); }
    private TreeShape drawing(PlantStage stage) { return drawing(stage, open); }

    boolean owns(BlockPos pos) {
        int x = pos.getX() - worldPosition.getX(), y = pos.getY() - worldPosition.getY(), z = pos.getZ() - worldPosition.getZ();
        return Math.abs(x) <= plant().reach() && Math.abs(z) <= plant().reach() && y >= 0 && y < plant().top() && owned.contains(TreeShape.pack(x, y, z));
    }

    private BlockPos at(int place) { return worldPosition.offset(TreeShape.x(place), TreeShape.y(place), TreeShape.z(place)); }

    /** Called once, right after it was planted. */
    void settle(ServerLevel level, SpiritTree tree, @Nullable UUID planter) {
        growth = Growth.of(tree.grown(), tree.mature(), level.getGameTime()).paced(level.getGameTime(), Garden.speed(level, worldPosition));
        seed = tree.seed();
        tended = level.getGameTime();
        this.planter = planter;
        setChanged();
    }

    void announceTo(UUID who) {
        news.add(who);
        setChanged();
    }

    private boolean tell(ServerLevel level, UUID who) {
        if (!(level.getServer().getPlayerList().getPlayer(who) instanceof ServerPlayer player)) return false;
        boolean first = !player.getAttachedOrElse(GardenContent.RECORD, GardenRecord.NONE).knows(plant());
        GardenRecord.bred(player, plant());
        player.sendSystemMessage(Component.translatable(first ? "cultivation.garden.cross.first" : "cultivation.garden.cross.born", Component.translatable(plant().translationKey())).withStyle(ChatFormatting.GREEN));
        setChanged();
        return true;
    }

    /** Makes it at least this large, as soon as there is room. */
    public void reach(PlantStage stage) {
        if (level == null) return;
        growth = growth.reach(level.getGameTime(), stage);
        nextTry = 0;
        setChanged();
    }

    /** Growth on top of what time gives. */
    void give(long ticks) {
        if (level == null) return;
        growth = growth.add(level.getGameTime(), ticks);
        nextTry = 0;
        setChanged();
    }

    /** As if this much time had passed for its harvest. */
    public void ripen(long ticks) {
        tended -= ticks;
        setChanged();
    }

    /** Looks for missing blocks now instead of waiting for the next time. */
    public void mend() { settled = false; }

    // --- time

    static void serverTick(Level level, BlockPos pos, BlockState state, SpiritRootBlockEntity self) {
        var server = (ServerLevel) level;
        if (!self.known) {
            self.known = true;
            Garden.add(server, self);
        }
        if (self.work != null) self.build(server);
        if ((level.getGameTime() + pos.hashCode()) % 20 == 0) self.second(server);
        PlantEffects.tick(server, self, level.getGameTime());
    }

    private void second(ServerLevel level) {
        long now = level.getGameTime();
        double speed = Garden.speed(level, worldPosition);
        // The plant keeps the speed it had last for the time nobody is there.
        if (speed != growth.speed()) {
            growth = growth.paced(now, speed);
            setChanged();
        }
        tend(level, now);
        if (work == null && explore(level, now)) {
            var stage = growth.at(now).stage();
            if (stage.ordinal() > shown.ordinal()) {
                if (now >= nextTry) rise(level, stage, now);
            } else blocked = false;
            if (work == null) {
                if (!waiting.isEmpty()) resume();
                else if ((!settled || now - mended >= MEND) && Garden.draw()) start(drawing(shown));
            }
            if (work == null && plant().turns() && open != night(level) && shown.ordinal() >= PlantStage.SAPLING.ordinal() && Garden.draw()) {
                open = !open;
                start(drawing(shown));
            }
        }
        PlantArts.tick(level, this);
        PlantEffects.second(level, this, now);
        if (plant().wild()) Breeding.tick(level, this, now);
        if (plant() == Plant.JIANMU) JianmuTravel.note(level, worldPosition, shown);
        if (!news.isEmpty()) news.removeIf(who -> tell(level, who));
        shimmer(level, now);
    }

    /** A vine looks for a trellis now and then, and grows over to it. Whether it knows by now what there is to climb; everything else never has to. */
    private boolean explore(ServerLevel level, long now) {
        if (plant() != Plant.GOURD_VINE) return true;
        if (trellis != null && now < nextLook) return true;
        var found = Trellis.find(level, worldPosition);
        if (found == null) return trellis != null;
        nextLook = now + RETRY;
        if (trellis != null && !trellis.equals(found)) {
            settled = false;
            waiting.clear();
            // What they hang from may be gone.
            dropFruits(level);
        }
        if (!found.equals(trellis)) lights = perches = null;
        trellis = found;
        return true;
    }

    /** The largest stage there is room for, up to the one the plant is old enough for. */
    private void rise(ServerLevel level, PlantStage stage, long now) {
        if (!Garden.draw()) return;
        var border = Grottos.border(level, worldPosition);
        for (int i = stage.ordinal(); i > shown.ordinal(); i--) {
            var wanted = PlantStage.values()[i];
            var drawing = drawing(wanted, true);
            boolean fits = worldPosition.getY() + drawing.height() - 1 <= level.getMaxY();
            if (i == stage.ordinal()) low = !fits;
            if (!fits) continue;
            Boolean room = room(level, drawing, border);
            // Part of the trunk's chunk is not there yet.
            if (room == null) return;
            if (!room) continue;
            shown = wanted;
            blocked = shown != stage;
            nextTry = now + RETRY;
            level.setBlock(worldPosition, getBlockState().setValue(SpiritRootBlock.STAGE, shown), Block.UPDATE_ALL);
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 0.7f);
            waiting.clear();
            dropFruits(level);
            start(open || !plant().turns() ? drawing : drawing(shown));
            return;
        }
        nextTry = now + RETRY;
        if (blocked) return;
        blocked = true;
        for (ServerPlayer player : level.players())
            if (player.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= EARSHOT * EARSHOT) player.sendOverlayMessage(Component.translatable(low ? "cultivation.garden.too_high" : "cultivation.garden.no_room", name()));
    }

    /** Whether the trunk has a clear way and most of the rest as well; null when that cannot be told yet. */
    private @Nullable Boolean room(ServerLevel level, TreeShape drawing, @Nullable AABB border) {
        // A thick trunk grows past what somebody has built against it, as long as some of it gets through at every height.
        boolean thick = plant() == Plant.JIANMU;
        var open = new IntOpenHashSet();
        for (int place : drawing.trunk) {
            BlockPos pos = at(place);
            var chunk = Garden.chunk(level, pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) return null;
            if (inside(level, pos, border) && free(level, pos, place, chunk.getBlockState(pos))) open.add(TreeShape.y(place));
            else if (!thick) return false;
        }
        if (thick) for (int place : drawing.trunk) if (!open.contains(TreeShape.y(place))) return false;
        int seen = 0, free = 0;
        for (int place : drawing.parts.keySet()) {
            BlockPos pos = at(place);
            var chunk = Garden.chunk(level, pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) continue;
            seen++;
            if (inside(level, pos, border) && free(level, pos, place, chunk.getBlockState(pos))) free++;
        }
        return free >= seen * plant().share();
    }

    private static boolean inside(ServerLevel level, BlockPos pos, @Nullable AABB border) {
        return level.isInWorldBounds(pos) && (border == null || border.contains(pos.getX() + 0.5, border.minY, pos.getZ() + 0.5));
    }

    private boolean free(ServerLevel level, BlockPos pos, int place, BlockState state) {
        return Garden.yields(state) || SpiritLogBlock.grown(state) && (owned.contains(place) || FallenTrees.get(level).has(pos));
    }

    // --- blocks

    /** Goes through everything that belongs to the plant, or should. */
    private void start(TreeShape drawing) {
        shape = drawing;
        var places = new IntOpenHashSet(drawing.parts.keySet());
        places.addAll(owned);
        work = places.toIntArray();
        java.util.Arrays.sort(work);
        next = 0;
        lights = perches = null;
        waiting.clear();
        settled = false;
        setChanged();
    }

    /** Has another go at the places that had to wait. */
    private void resume() {
        if (shape == null) {
            waiting.clear();
            return;
        }
        work = waiting.toIntArray();
        next = 0;
        waiting.clear();
    }

    private void build(ServerLevel level) {
        if (work == null || shape == null || !Garden.rested()) return;
        var border = Grottos.border(level, worldPosition);
        List<LivingEntity> near = null;
        int changed = 0;
        while (next < work.length && changed < plant().pace() && Garden.spend(1)) {
            int place = work[next++];
            BlockPos pos = at(place);
            var chunk = Garden.chunk(level, pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) {
                waiting.add(place);
                continue;
            }
            BlockState is = chunk.getBlockState(pos), wanted = state(shape.parts.get(place));
            boolean mine = owned.contains(place) && SpiritLogBlock.grown(is);
            if (!mine && owned.remove(place)) setChanged();
            if (wanted == null) {
                if (!mine) continue;
                owned.remove(place);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            } else {
                if (mine && is == wanted || !inside(level, pos, border) || !mine && !free(level, pos, place, is)) continue;
                if (near == null) near = level.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(plant().reach(), 0, plant().reach()).expandTowards(0, plant().top(), 0), e -> e.isAlive() && !e.isSpectator());
                if (!mine && occupied(level, near, pos, shape.parts.get(place).wood())) {
                    waiting.add(place);
                    continue;
                }
                FallenTrees.get(level).forget(pos);
                // Grass may have an upper half that has to go as well.
                level.setBlock(pos, wanted, is.isAir() || mine ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_ALL);
                owned.add(place);
            }
            changed++;
            Garden.spend(Garden.CHANGE);
            tall = -1;
            setChanged();
            if (changed % 6 == 1) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.5, 0.5, 0.5, 0);
        }
        if (changed > 0 && level.getGameTime() % 6 == 0) {
            BlockPos pos = at(work[next - 1]);
            level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 0.7f, 0.8f + level.getRandom().nextFloat() * 0.3f);
        }
        if (next < work.length) return;
        work = null;
        if (!waiting.isEmpty()) return;
        shape = null;
        settled = true;
        mended = level.getGameTime();
        setChanged();
    }

    private @Nullable BlockState state(TreeShape.@Nullable Part part) {
        if (part == null) return null;
        var parts = GardenContent.PARTS.get(plant());
        BlockState state = switch (part) {
            case LEAVES -> parts.leaves().defaultBlockState();
            case GLOW -> parts.glow().defaultBlockState();
            case LOG_X -> parts.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.X);
            case LOG_Y -> parts.log().defaultBlockState();
            case PETAL -> (parts.petals() == null ? parts.leaves() : parts.petals()).defaultBlockState();
            case LOG_Z -> parts.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Z);
        };
        return state.setValue(SpiritLogBlock.GROWN, true);
    }

    /** Leaves wait until whoever is there has gone; wood moves them aside, and waits only when there is no room for them. */
    private boolean occupied(ServerLevel level, List<LivingEntity> near, BlockPos pos, boolean wood) {
        var block = new AABB(pos);
        for (LivingEntity entity : near) if (entity.getBoundingBox().intersects(block) && !(wood && aside(level, entity))) return true;
        return false;
    }

    private boolean aside(ServerLevel level, LivingEntity entity) {
        if (entity.isPassenger() || entity.isVehicle()) return false;
        Vec3 best = null;
        BlockPos feet = entity.blockPosition();
        // Out of the middle of a trunk as thick as that of the jianmu it is a long way.
        int far = plant() == Plant.JIANMU ? 10 : 5;
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-far, -1, -far), feet.offset(far, 1, far))) {
            Vec3 spot = Vec3.atBottomCenterOf(pos);
            if (best != null && spot.distanceToSqr(entity.position()) >= best.distanceToSqr(entity.position())) continue;
            var box = entity.getDimensions(entity.getPose()).makeBoundingBox(spot);
            // Not over a drop, and not where the next piece of the tree goes.
            if (!level.isLoaded(pos) || !level.noCollision(entity, box) || level.noCollision(entity, box.move(0, -1.1, 0)) || planned(box)) continue;
            best = spot;
        }
        if (best == null) return false;
        entity.teleportTo(best.x, best.y, best.z);
        return true;
    }

    private boolean planned(AABB box) {
        if (shape == null) return false;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            var away = pos.subtract(worldPosition);
            if (away.getY() >= 0 && (away.equals(BlockPos.ZERO) || shape.parts.containsKey(TreeShape.pack(away.getX(), away.getY(), away.getZ())))) return true;
        }
        return false;
    }

    // --- what it gives

    /** Where there is no day, a flower has no reason to close. */
    static boolean night(ServerLevel level) { return level.dimensionType().hasFixedTime() || level.isDarkOutside(); }

    private void tend(ServerLevel level, long now) {
        if (!told && shown == PlantStage.ANCIENT && planter != null && level.getServer().getPlayerList().getPlayer(planter) instanceof ServerPlayer player) {
            told = true;
            Guide.grant(player, "ch7/ancient_plant");
        }
        if (!fruits.isEmpty()) for (int place : fruits.toIntArray()) {
            BlockPos pos = at(place);
            var chunk = Garden.chunk(level, pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null || GardenContent.isFruit(chunk.getBlockState(pos))) continue;
            fruits.remove(place);
            harvest = harvest.withStock(Math.max(0, harvest.stock() - 1));
            setChanged();
        }
        // The dew falls at night.
        var before = harvest;
        harvest = harvest.after(Math.max(0, now - tended), plant(), shown, plant() != Plant.MOON_LOTUS || night(level), level.getRandom()::nextDouble);
        tended = now;
        // Between two harvests what was saved last still holds: the rest follows from the time.
        if (harvest.stock() != before.stock() || harvest.seeds() != before.seeds()) setChanged();
        if (plant().fruits() && (plant() != Plant.GOURD_VINE || trellis != null) && work == null && fruits.size() < harvest.stock()) hang(level);
    }

    /** One more fruit where there is a free place for it. */
    private void hang(ServerLevel level) {
        if (perches == null) {
            if (!Garden.draw()) return;
            perches = drawing(shown).fruit.toIntArray();
        }
        if (perches.length == 0) return;
        int first = level.getRandom().nextInt(perches.length);
        var border = Grottos.border(level, worldPosition);
        for (int i = 0; i < perches.length; i++) {
            int place = perches[(first + i) % perches.length];
            BlockPos pos = at(place);
            var chunk = Garden.chunk(level, pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null || !chunk.getBlockState(pos).isAir() || !holds(chunk.getBlockState(pos.above())) || !inside(level, pos, border)) continue;
            FallenTrees.get(level).forget(pos);
            level.setBlock(pos, plant() == Plant.GOURD_VINE ? GardenContent.GOURDS.get(scarcest(level)).defaultBlockState() : GardenContent.FRUIT_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            fruits.add(place);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
            return;
        }
    }

    /** The kind of gourd of which the fewest hang from this vine, so that all three can be had. */
    private Gourd scarcest(ServerLevel level) {
        var count = new int[Gourd.values().length];
        for (int place : fruits) if (level.isLoaded(at(place)) && level.getBlockState(at(place)).getBlock() instanceof GourdBlock hanging) count[hanging.gourd.ordinal()]++;
        int first = level.getRandom().nextInt(count.length), best = first;
        for (int i = 1; i < count.length; i++) if (count[(first + i) % count.length] < count[best]) best = (first + i) % count.length;
        return Gourd.values()[best];
    }

    private boolean holds(BlockState above) { return SpiritLogBlock.grown(above) || plant() == Plant.GOURD_VINE && above.is(Trellis.BLOCKS); }

    /** Before the crown changes. They are not lost: as many hang themselves up again afterwards. */
    private void dropFruits(ServerLevel level) {
        for (int place : fruits.toIntArray()) {
            BlockPos pos = at(place);
            var chunk = Garden.chunk(level, pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) continue;
            if (GardenContent.isFruit(chunk.getBlockState(pos))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            fruits.remove(place);
        }
    }

    /** Everything ripe that is not a fruit on its stem. */
    private List<ItemStack> ripe() {
        var all = new ArrayList<ItemStack>();
        var item = GardenContent.yield(plant());
        if (item != null && harvest.stock() > 0) all.add(new ItemStack(item, harvest.stock()));
        if (harvest.seeds() > 0) all.add(new ItemStack(GardenContent.SEEDS.get(plant()), harvest.seeds()));
        return all;
    }

    private void picked() {
        harvest = GardenContent.yield(plant()) == null ? new Harvest(harvest.toward(), harvest.stock(), harvest.aged(), 0) : harvest.picked();
        setChanged();
    }

    /** An empty hand picks what is ripe, or asks how the plant is doing. The jianmu takes its guest along. */
    void touch(ServerPlayer player, BlockPos at) {
        var all = ripe();
        if (all.isEmpty()) {
            if (plant() == Plant.JIANMU && JianmuTravel.use(player, this, at)) return;
            player.sendOverlayMessage(status());
            return;
        }
        var line = Component.translatable("cultivation.garden.picked");
        for (int i = 0; i < all.size(); i++) line.append(Component.literal(i == 0 ? "" : ", ")).append(Component.translatable("cultivation.garden.amount", all.get(i).getHoverName(), all.get(i).getCount()));
        picked();
        for (ItemStack stack : all) Brewing.give(player, stack);
        player.sendOverlayMessage(line);
        player.level().playSound(null, player.blockPosition(), SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1, 1.1f);
    }

    /** Steps from the root to its highest block. */
    int height() {
        if (tall < 0) {
            tall = 0;
            for (int place : owned) tall = Math.max(tall, TreeShape.y(place));
        }
        return tall;
    }

    /** Whether somebody is close enough to see it. */
    boolean watched(ServerLevel level) { return level.players().stream().anyMatch(p -> p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= SIGHT * SIGHT); }

    /** Some leaf of it, to start from. */
    @Nullable Vec3 leaf(net.minecraft.util.RandomSource random) {
        if (lights == null || lights.length == 0) return null;
        return Vec3.atCenterOf(at(lights[random.nextInt(lights.length)]));
    }

    void showGrowth() { if (level instanceof ServerLevel server) second(server); }

    // --- what it looks like

    /** Motes of light drift down from the glowing leaves, more of them the older the tree is. */
    private void shimmer(ServerLevel level, long now) {
        if (shown.ordinal() < PlantStage.SAPLING.ordinal() || work != null) return;
        // The bamboo aims from them, whether anybody watches or not.
        if (plant() != Plant.SWORD_BAMBOO && level.players().stream().noneMatch(p -> p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= (SIGHT + plant().top()) * (SIGHT + plant().top()))) return;
        if (lights == null) {
            if (!Garden.draw()) return;
            var drawing = drawing(shown);
            lights = drawing.parts.int2ObjectEntrySet().stream().filter(e -> e.getValue() == TreeShape.Part.GLOW).mapToInt(e -> e.getIntKey()).toArray();
        }
        if (lights.length == 0) return;
        int days = growth.at(now).days(), count = shown != PlantStage.ANCIENT ? 1 : days >= Growth.MILLENNIUM ? 16 : days >= Growth.CENTURY ? 8 : 3;
        if (plant() == Plant.JIANMU) count *= 4;
        for (int i = 0; i < count; i++) {
            int place = lights[level.getRandom().nextInt(lights.length)];
            if (!owned.contains(place)) continue;
            BlockPos pos = at(place);
            // Sparks that burn nothing.
            if (plant() == Plant.EMBER_MAPLE) level.sendParticles(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() - 0.3, pos.getZ() + 0.5, 1, 0.6, 0.3, 0.6, 0.005);
            else level.sendParticles(ParticleTypes.FIREFLY, pos.getX() + 0.5, pos.getY() - 0.2, pos.getZ() + 0.5, 1, 0.6, 0.3, 0.6, 0);
            if (i == 0) level.sendParticles(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, plant().leaf), pos.getX() + 0.5, pos.getY() - 0.1, pos.getZ() + 0.5, 1, 0.3, 0, 0.3, 0);
        }
    }

    Component name() { return Garden.name(plant(), growth().days()); }

    /** Name, stage, how long until the next one, and what helps: one line for whoever asks. */
    public Component status() {
        var now = growth();
        var line = Component.translatable("cultivation.garden.status", name(), Component.translatable(shown.translationKey()));
        var parts = new ArrayList<Component>();
        if (blocked) parts.add(Component.translatable(low ? "cultivation.garden.low" : "cultivation.garden.blocked").withStyle(ChatFormatting.YELLOW));
        else if (now.stage() == PlantStage.ANCIENT) parts.add(Component.translatable("cultivation.garden.days", now.days()));
        else parts.add(Component.translatable("cultivation.garden.next", (now.untilNext() + 1199) / 1200, Component.translatable(now.stage().next().translationKey())));
        int most = Harvest.share(plant().period == 0 ? 0 : plant().most, shown);
        if (plant().period > 0 && most > 0) {
            var fruit = Component.translatable("cultivation.garden.yield." + plant().getSerializedName());
            if (harvest.stock() > 0) parts.add(Component.translatable("cultivation.garden.ripe", fruit, harvest.stock(), most));
            else parts.add(Component.translatable("cultivation.garden.ripens", fruit, Math.max(1, (plant().period - harvest.toward() + 1199) / 1200)));
        }
        if (level instanceof ServerLevel server && now.stage() != PlantStage.ANCIENT) {
            if (Grottos.in(server)) parts.add(Component.translatable("cultivation.garden.in_grotto", Grottos.GROWTH));
            int star = Garden.star(server, worldPosition);
            if (star > 0) parts.add(Component.translatable("cultivation.garden.in_array", star));
        }
        if (level instanceof ServerLevel server) {
            var cross = Breeding.status(server, this);
            if (cross != null) parts.add(cross);
        }
        for (Component part : parts) line.append(Component.translatable("cultivation.garden.separator")).append(part);
        return line;
    }

    // --- coming and going

    /** However the root goes, the tree goes with it, into one item that remembers it. */
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel server)) return;
        var now = growth();
        for (ItemStack stack : ripe()) Block.popResource(server, pos, stack);
        if (plant() == Plant.GOURD_VINE) for (int place : fruits) if (server.isLoaded(at(place)) && server.getBlockState(at(place)).getBlock() instanceof GourdBlock hanging) Block.popResource(server, pos, new ItemStack(GardenContent.GOURD_ITEMS.get(hanging.gourd)));
        fall(server);
        if (((SpiritRootBlock) state.getBlock()).plant == Plant.JIANMU) JianmuTravel.forget(server, pos);
        var drop = new ItemEntity(server, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, PlantItem.packed(((SpiritRootBlock) state.getBlock()).plant, new SpiritTree(now.grown(), now.mature(), seed)));
        drop.setDefaultPickUpDelay();
        drop.setUnlimitedLifetime();
        drop.setPermanentlyInvulnerable(true);
        server.addFreshEntity(drop);
        server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 0.5f);
    }

    /** Gives up everything it has grown, from the top down. */
    private void fall(ServerLevel level) {
        var fallen = FallenTrees.get(level);
        int[] places = owned.toIntArray();
        java.util.Arrays.sort(places);
        for (int i = places.length - 1; i >= 0; i--) fallen.add(at(places[i]));
        for (int place : fruits) fallen.add(at(place));
        fruits.clear();
        owned.clear();
        work = null;
        waiting.clear();
    }

    @Override public void setRemoved() {
        if (level instanceof ServerLevel server) {
            Garden.remove(server, this);
            // Commands take blocks away without a word. In a chunk that is merely unloaded the root is still there.
            var chunk = server.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
            if (!owned.isEmpty() && chunk != null && !(chunk.getBlockState(worldPosition).getBlock() instanceof SpiritRootBlock)) {
                fall(server);
                JianmuTravel.forget(server, worldPosition);
            }
        }
        known = false;
        super.setRemoved();
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("grown", growth.grown());
        output.putLong("mature", growth.mature());
        output.putLong("seen", growth.seen());
        output.putDouble("speed", growth.speed());
        output.putLong("seed", seed);
        output.storeNullable("planter", UUIDUtil.CODEC, planter);
        output.store("shown", PlantStage.CODEC, shown);
        output.putBoolean("settled", settled);
        output.putLong("mended", mended);
        output.putIntArray("owned", owned.toIntArray());
        output.putBoolean("open", open);
        output.putBoolean("told", told);
        output.putLong("toward", harvest.toward());
        output.putInt("stock", harvest.stock());
        output.putLong("aged", harvest.aged());
        output.putInt("seeds", harvest.seeds());
        output.putLong("tended", tended);
        output.putIntArray("fruits", fruits.toIntArray());
        output.store("pairings", Pairing.CODEC.listOf(), List.copyOf(pairings.values()));
        output.store("news", UUIDUtil.CODEC.listOf(), List.copyOf(news));
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        growth = new Growth(input.getLongOr("grown", 0), input.getLongOr("mature", 0), input.getLongOr("seen", 0), Math.max(1, input.getDoubleOr("speed", 1)));
        seed = input.getLongOr("seed", 0);
        planter = input.read("planter", UUIDUtil.CODEC).orElse(null);
        shown = input.read("shown", PlantStage.CODEC).orElse(PlantStage.SEED);
        settled = input.getBooleanOr("settled", false);
        mended = input.getLongOr("mended", 0);
        owned.clear();
        for (int place : input.getIntArray("owned").orElse(new int[0])) owned.add(place);
        open = input.getBooleanOr("open", false);
        told = input.getBooleanOr("told", false);
        harvest = new Harvest(input.getLongOr("toward", 0), input.getIntOr("stock", 0), input.getLongOr("aged", 0), input.getIntOr("seeds", 0));
        tended = input.getLongOr("tended", growth.seen());
        fruits.clear();
        for (int place : input.getIntArray("fruits").orElse(new int[0])) fruits.add(place);
        pairings.clear();
        for (Pairing pairing : input.read("pairings", Pairing.CODEC.listOf()).orElse(List.of())) pairings.put(pairing.where(), pairing);
        news.clear();
        news.addAll(input.read("news", UUIDUtil.CODEC.listOf()).orElse(List.of()));
    }
}
