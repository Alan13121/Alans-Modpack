package dev.alan.cultivation.array;

import dev.alan.cultivation.Guide;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One array: what it is, its energy, and the three things that can lie in it. */
public final class ArrayBlockEntity extends BlockEntity {
    public static final int EYE = 0, STONES = 1, GATHERING = 2, SLOTS = 3;

    private ArrayType type = ArrayType.DEFENSE;
    private ArrayState state = ArrayState.EMPTY;
    private @Nullable UUID owner;
    /** Where a teleport array leads. */
    private @Nullable GlobalPos target;
    private final SimpleContainer items = new SimpleContainer(SLOTS) {
        @Override public void setChanged() {
            super.setChanged();
            ArrayBlockEntity.this.setChanged();
        }
    };
    /** Stars of whoever is feeding the array right now; it wears off unless they go on. */
    private int caster;
    private long casterUntil;
    private int sent = -1;

    /** Players on the plate as of the last look; only those who just stepped on are sent. */
    final Set<UUID> standing = new HashSet<>();
    /** Trapped creatures: when they may try the edge again, and who got through. */
    final Map<UUID, Long> tries = new HashMap<>();
    final Set<UUID> escaped = new HashSet<>();
    /** Sealed creatures and where they are held. */
    final Map<UUID, Vec3> held = new HashMap<>();

    public ArrayBlockEntity(BlockPos pos, BlockState state) {
        super(ArrayContent.ENTITY, pos, state);
        if (builtin() > 0) type = ArrayType.GATHERING;
    }

    /** Stars of the gathering array this block is, or 0 for a plate. */
    public int builtin() { return getBlockState().getBlock() instanceof ArrayBlock block ? block.star : 0; }
    public ArrayType type() { return type; }
    public ArrayState state() { return state; }
    public int star() { return state.star(); }
    public int radius() { return ArrayType.radius(star()); }
    public SimpleContainer items() { return items; }
    public ItemStack eye() { return items.getItem(EYE); }
    public @Nullable UUID owner() { return owner; }
    public @Nullable GlobalPos target() { return target; }
    public boolean running(ArrayType wanted) { return type == wanted && state.running() && !isRemoved(); }
    /** Stars of the gathering array that feeds this one. */
    public int gathering() { return builtin() > 0 ? builtin() : ArrayBlock.gatheringStar(items.getItem(GATHERING)); }
    /** Never runs out as things are. */
    public boolean permanent() { return state.formed() && gathering() >= star(); }

    /** The player who set the array up, when they are in this world. */
    public @Nullable ServerPlayer master() { return owner != null && level instanceof ServerLevel server && server.getPlayerByUUID(owner) instanceof ServerPlayer player ? player : null; }

    /** The same, but only while they are inside. */
    public @Nullable ServerPlayer masterInside() { return master() instanceof ServerPlayer player && covers(player.position()) ? player : null; }

    public void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    public void setType(ArrayType next) {
        if (builtin() > 0 || next == type) return;
        forget();
        type = next;
        sent = -1;
        setChanged();
        // Fresh arrays announce themselves, and so does an old one that turns into something else.
        if (state.running() && level instanceof ServerLevel server) chime(server);
    }

    public void setTarget(GlobalPos next) {
        target = next;
        setChanged();
    }

    public void setState(ArrayState next) {
        state = next;
        setChanged();
    }

    /** A cylinder: everything within the radius, as far up and down as sideways. */
    public boolean covers(double x, double y, double z) {
        double dx = x - worldPosition.getX() - 0.5, dz = z - worldPosition.getZ() - 0.5, r = radius();
        return dx * dx + dz * dz <= r * r && Math.abs(y - worldPosition.getY()) <= r;
    }

    public boolean covers(Vec3 at) { return covers(at.x, at.y, at.z); }

    public AABB box() { return new AABB(worldPosition).inflate(radius()); }

    /** Someone of {@code realm} stars meditates next to the array. @return whether there is anything to give */
    public boolean feed(int stars) {
        if (level == null || state.qi() >= ArrayState.FULL - 40 && stars <= star()) return false;
        caster = stars;
        // Players tick after the blocks: this has to last until the block has ticked once more after the next second.
        casterUntil = level.getGameTime() + 21;
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState block, ArrayBlockEntity self) { self.tick((ServerLevel) level); }

    private void tick(ServerLevel level) {
        int before = star();
        state = state.tick(gathering(), level.getGameTime() < casterUntil ? caster : 0);
        SpiritStone stone = ArrayContent.stone(items.getItem(STONES));
        if (stone != null && state.wants(stone.star())) {
            state = state.absorb(stone.star());
            items.removeItem(STONES, 1);
        }
        if (star() > before) formed(level);
        boolean running = state.running();
        if (getBlockState().getValue(ArrayBlock.ACTIVE) != running) level.setBlock(worldPosition, getBlockState().setValue(ArrayBlock.ACTIVE, running), 3);
        if (running) Arrays.add(level, this);
        else forget();
        long time = level.getGameTime() + worldPosition.hashCode();
        if (time % 20 == 0) {
            setChanged();
            int look = java.util.Objects.hash(type, star(), running, state.qi() * 20L / ArrayState.FULL, state.riseStar(), state.rise() * 20L / ArrayState.FULL);
            if (look != sent) {
                sent = look;
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
            quests(level, running);
        }
        if (!running) return;
        ArrayEffects.tick(level, this, time);
        ArrayEye eye = ArrayEye.of(eye());
        if (eye != null) eye.tick(this, eye());
    }

    private void formed(ServerLevel level) {
        sent = -1;
        chime(level);
        ServerPlayer player = master();
        if (player == null) return;
        player.sendOverlayMessage(Component.translatable("cultivation.array.formed", Component.translatable("cultivation.array.star", star()), Component.translatable(type.translationKey())).withStyle(ChatFormatting.AQUA));
    }

    private void chime(ServerLevel level) {
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.3, z = worldPosition.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.3f);
        level.sendParticles(ParticleTypes.END_ROD, x, y, z, 40, 0.8, 0.3, 0.8, 0.08);
    }

    private void quests(ServerLevel level, boolean running) {
        ServerPlayer player = running ? master() : null;
        if (player == null) return;
        Guide.grant(player, "ch7/first_array");
        if (builtin() > 0) return;
        if (permanent()) Guide.grant(player, "ch7/permanent_array");
        if (star() == SpiritStone.MAX) Guide.grant(player, "ch7/five_star_array");
        if (Arrays.at(level, Vec3.atCenterOf(worldPosition)).stream().map(ArrayBlockEntity::type).distinct().count() >= 3) Guide.grant(player, "ch7/compound_array");
    }

    /** Lets go of everything the array was holding on to. */
    private void forget() {
        if (!(level instanceof ServerLevel server)) return;
        Arrays.remove(server, this);
        if (type == ArrayType.TELEPORT) ArrayTravel.Places.get(server.getServer()).remove(GlobalPos.of(server.dimension(), worldPosition));
        tries.clear();
        escaped.clear();
        held.clear();
    }

    /** The edge glitters where the ground is. */
    public static void clientTick(Level level, BlockPos pos, BlockState block, ArrayBlockEntity self) {
        if (!self.state.running()) return;
        var random = level.getRandom();
        int r = self.radius();
        var dust = new DustParticleOptions(self.type.color, 1.2f);
        for (int i = 0; i < r / 4; i++) {
            double angle = random.nextDouble() * Math.PI * 2, x = pos.getX() + 0.5 + Math.cos(angle) * r, z = pos.getZ() + 0.5 + Math.sin(angle) * r;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
            level.addParticle(dust, x, (Math.abs(ground - pos.getY()) <= 8 ? ground : pos.getY()) + 0.1 + random.nextDouble() * 0.6, z, 0, 0.02, 0);
        }
    }

    @Override public void setRemoved() {
        if (level instanceof ServerLevel server) Arrays.remove(server, this);
        super.setRemoved();
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        forget();
        if (level != null) Containers.dropContents(level, pos, items);
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("type", type.key);
        output.store("state", ArrayState.CODEC, state);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.storeNullable("target", GlobalPos.CODEC, target);
        output.store("items", ItemStack.OPTIONAL_CODEC.listOf(), items.getItems());
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String key = input.getStringOr("type", "");
        for (ArrayType kind : ArrayType.values()) if (kind.key.equals(key)) type = kind;
        state = input.read("state", ArrayState.CODEC).orElse(ArrayState.EMPTY);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        target = input.read("target", GlobalPos.CODEC).orElse(null);
        List<ItemStack> saved = input.read("items", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < SLOTS; i++) items.setItem(i, i < saved.size() ? saved.get(i) : ItemStack.EMPTY);
    }
}
