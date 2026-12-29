package dev.alan.cultivation;

import dev.alan.cultivation.alchemy.CauldronSkill;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.array.ArrayTravel;
import dev.alan.cultivation.bag.Bags;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonMove;
import dev.alan.cultivation.garden.JianmuTravel;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.sense.Foe;
import dev.alan.cultivation.sense.SpiritSenses;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.spell.SoulWalk;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.tribulation.Tribulations;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** What the client may ask for. The server decides what, if anything, happens. */
public final class CultivationPayloads {
    private CultivationPayloads() {}

    public record SelectPath(Identifier path) implements CustomPacketPayload {
        public static final Type<SelectPath> TYPE = new Type<>(CultivationMod.id("select_path"));
        static final StreamCodec<ByteBuf, SelectPath> CODEC = Identifier.STREAM_CODEC.map(SelectPath::new, SelectPath::path);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** @param held the key was down already: only moves that repeat care */
    public record UseArt(int slot, boolean held) implements CustomPacketPayload {
        public static final Type<UseArt> TYPE = new Type<>(CultivationMod.id("use_art"));
        static final StreamCodec<ByteBuf, UseArt> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, UseArt::slot, ByteBufCodecs.BOOL, UseArt::held, UseArt::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The key that steers the native sword went down or up. Where it flies is worked out from the player's view. */
    public record HoldSword(boolean down) implements CustomPacketPayload {
        public static final Type<HoldSword> TYPE = new Type<>(CultivationMod.id("hold_sword"));
        static final StreamCodec<ByteBuf, HoldSword> CODEC = ByteBufCodecs.BOOL.map(HoldSword::new, HoldSword::down);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The key for the great moves of the native sword. @param what {@link NativeSwords#BEGIN}, RELEASE or CANCEL; how long it was held is counted by the server */
    public record GreatMove(int what) implements CustomPacketPayload {
        public static final Type<GreatMove> TYPE = new Type<>(CultivationMod.id("great_move"));
        static final StreamCodec<ByteBuf, GreatMove> CODEC = ByteBufCodecs.VAR_INT.map(GreatMove::new, GreatMove::what);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The button for the screen of the native sword. */
    public record OpenSword() implements CustomPacketPayload {
        public static final Type<OpenSword> TYPE = new Type<>(CultivationMod.id("open_sword"));
        static final StreamCodec<ByteBuf, OpenSword> CODEC = StreamCodec.unit(new OpenSword());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record StartTribulation() implements CustomPacketPayload {
        public static final Type<StartTribulation> TYPE = new Type<>(CultivationMod.id("start_tribulation"));
        static final StreamCodec<ByteBuf, StartTribulation> CODEC = StreamCodec.unit(new StartTribulation());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Meditate() implements CustomPacketPayload {
        public static final Type<Meditate> TYPE = new Type<>(CultivationMod.id("meditate"));
        static final StreamCodec<ByteBuf, Meditate> CODEC = StreamCodec.unit(new Meditate());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record SelectSpell(Spell spell) implements CustomPacketPayload {
        public static final Type<SelectSpell> TYPE = new Type<>(CultivationMod.id("select_spell"));
        static final StreamCodec<ByteBuf, SelectSpell> CODEC = ByteBufCodecs.fromCodec(Spell.CODEC).map(SelectSpell::new, SelectSpell::spell);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record AirJump() implements CustomPacketPayload {
        public static final Type<AirJump> TYPE = new Type<>(CultivationMod.id("air_jump"));
        static final StreamCodec<ByteBuf, AirJump> CODEC = StreamCodec.unit(new AirJump());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record SelectSkill(CauldronSkill skill) implements CustomPacketPayload {
        public static final Type<SelectSkill> TYPE = new Type<>(CultivationMod.id("select_skill"));
        static final StreamCodec<ByteBuf, SelectSkill> CODEC = ByteBufCodecs.fromCodec(CauldronSkill.CODEC).map(SelectSkill::new, SelectSkill::skill);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record OpenStore() implements CustomPacketPayload {
        public static final Type<OpenStore> TYPE = new Type<>(CultivationMod.id("open_store"));
        static final StreamCodec<ByteBuf, OpenStore> CODEC = StreamCodec.unit(new OpenStore());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The first storage bag, wherever it is carried. */
    public record OpenBag() implements CustomPacketPayload {
        public static final Type<OpenBag> TYPE = new Type<>(CultivationMod.id("open_bag"));
        static final StreamCodec<ByteBuf, OpenBag> CODEC = StreamCodec.unit(new OpenBag());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Into the grotto, or back out. */
    public record ToggleGrotto() implements CustomPacketPayload {
        public static final Type<ToggleGrotto> TYPE = new Type<>(CultivationMod.id("toggle_grotto"));
        static final StreamCodec<ByteBuf, ToggleGrotto> CODEC = StreamCodec.unit(new ToggleGrotto());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The button of the blood altar at this place. */
    public record Rite(BlockPos altar) implements CustomPacketPayload {
        public static final Type<Rite> TYPE = new Type<>(CultivationMod.id("rite"));
        static final StreamCodec<ByteBuf, Rite> CODEC = BlockPos.STREAM_CODEC.map(Rite::new, Rite::altar);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record SwapBody() implements CustomPacketPayload {
        public static final Type<SwapBody> TYPE = new Type<>(CultivationMod.id("swap_body"));
        static final StreamCodec<ByteBuf, SwapBody> CODEC = StreamCodec.unit(new SwapBody());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record SelectMove(DemonMove move) implements CustomPacketPayload {
        public static final Type<SelectMove> TYPE = new Type<>(CultivationMod.id("select_move"));
        static final StreamCodec<ByteBuf, SelectMove> CODEC = ByteBufCodecs.fromCodec(DemonMove.CODEC).map(SelectMove::new, SelectMove::move);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** An order from the banner screen about one kind of soul. */
    public record SoulOrder(int order, Identifier kind) implements CustomPacketPayload {
        public static final Type<SoulOrder> TYPE = new Type<>(CultivationMod.id("soul_order"));
        static final StreamCodec<ByteBuf, SoulOrder> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SoulOrder::order, Identifier.STREAM_CODEC, SoulOrder::kind, SoulOrder::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The pet key, or a button of the pet screen. @param text the new name, for {@link PetOrder#RENAME} */
    public record OrderPet(int order, UUID pet, String text) implements CustomPacketPayload {
        public static final Type<OrderPet> TYPE = new Type<>(CultivationMod.id("order_pet"));
        static final StreamCodec<ByteBuf, OrderPet> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, OrderPet::order, UUIDUtil.STREAM_CODEC, OrderPet::pet, ByteBufCodecs.stringUtf8(256), OrderPet::text, OrderPet::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: where a teleport array can lead, for the open array screen. */
    public record ArrayPlaces(int menu, java.util.List<ArrayTravel.Place> places, int joined) implements CustomPacketPayload {
        public static final Type<ArrayPlaces> TYPE = new Type<>(CultivationMod.id("array_places"));
        static final StreamCodec<ByteBuf, ArrayPlaces> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ArrayPlaces::menu,
            ArrayTravel.Place.STREAM_CODEC.apply(ByteBufCodecs.list()), ArrayPlaces::places, ByteBufCodecs.VAR_INT, ArrayPlaces::joined, ArrayPlaces::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the jianmus one can go to from this one. @param top whether the player stands on top of it */
    public record JianmuPlaces(BlockPos root, boolean top, java.util.List<JianmuTravel.Place> places) implements CustomPacketPayload {
        public static final Type<JianmuPlaces> TYPE = new Type<>(CultivationMod.id("jianmu_places"));
        static final StreamCodec<ByteBuf, JianmuPlaces> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, JianmuPlaces::root, ByteBufCodecs.BOOL, JianmuPlaces::top,
            JianmuTravel.Place.STREAM_CODEC.apply(ByteBufCodecs.list()), JianmuPlaces::places, JianmuPlaces::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** From this jianmu to that one; to itself means to its other end. */
    public record JianmuGo(BlockPos root, boolean top, BlockPos to) implements CustomPacketPayload {
        public static final Type<JianmuGo> TYPE = new Type<>(CultivationMod.id("jianmu_go"));
        static final StreamCodec<ByteBuf, JianmuGo> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, JianmuGo::root, ByteBufCodecs.BOOL, JianmuGo::top, BlockPos.STREAM_CODEC, JianmuGo::to, JianmuGo::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: enemies that a listening bamboo hears right now. */
    public record Heard(java.util.List<Integer> entities) implements CustomPacketPayload {
        public static final Type<Heard> TYPE = new Type<>(CultivationMod.id("heard"));
        static final StreamCodec<ByteBuf, Heard> CODEC = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).map(Heard::new, Heard::entities);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The key of the spirit sense. @param kinds those of {@link dev.alan.cultivation.sense.SenseKind} that are wanted */
    public record Sense(int kinds) implements CustomPacketPayload {
        public static final Type<Sense> TYPE = new Type<>(CultivationMod.id("sense"));
        static final StreamCodec<ByteBuf, Sense> CODEC = ByteBufCodecs.VAR_INT.map(Sense::new, Sense::kinds);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: send out the wave. @param kinds what it finds @param range in blocks */
    public record Sensed(int kinds, int range) implements CustomPacketPayload {
        public static final Type<Sensed> TYPE = new Type<>(CultivationMod.id("sensed"));
        static final StreamCodec<ByteBuf, Sensed> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Sensed::kinds, ByteBufCodecs.VAR_INT, Sensed::range, Sensed::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: how the enemies are that the sense has reached, twice a second while they are lit. */
    public record Foes(java.util.List<Foe> all) implements CustomPacketPayload {
        public static final Type<Foes> TYPE = new Type<>(CultivationMod.id("foes"));
        static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, Foes> CODEC = Foe.CODEC.apply(ByteBufCodecs.list()).map(Foes::new, Foes::all);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void register() {
        PayloadTypeRegistry.clientboundPlay().register(Sensed.TYPE, Sensed.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Foes.TYPE, Foes.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Sense.TYPE, Sense.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Sense.TYPE, (payload, context) -> SpiritSenses.use(context.player(), payload.kinds()));
        PayloadTypeRegistry.clientboundPlay().register(JianmuPlaces.TYPE, JianmuPlaces.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Heard.TYPE, Heard.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(JianmuGo.TYPE, JianmuGo.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(JianmuGo.TYPE, (payload, context) -> JianmuTravel.choose(context.player(), payload.root(), payload.top(), payload.to()));
        PayloadTypeRegistry.clientboundPlay().register(ArrayPlaces.TYPE, ArrayPlaces.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(OpenBag.TYPE, OpenBag.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenBag.TYPE, (payload, context) -> Bags.openFirst(context.player()));
        PayloadTypeRegistry.serverboundPlay().register(ToggleGrotto.TYPE, ToggleGrotto.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ToggleGrotto.TYPE, (payload, context) -> Grottos.toggle(context.player()));
        PayloadTypeRegistry.serverboundPlay().register(Rite.TYPE, Rite.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SwapBody.TYPE, SwapBody.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SelectMove.TYPE, SelectMove.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Rite.TYPE, (payload, context) -> DemonArts.rite(context.player(), payload.altar()));
        ServerPlayNetworking.registerGlobalReceiver(SwapBody.TYPE, (payload, context) -> Avatar.swap(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(SelectMove.TYPE, (payload, context) -> DemonArts.select(context.player(), payload.move()));
        PayloadTypeRegistry.serverboundPlay().register(SoulOrder.TYPE, SoulOrder.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SoulOrder.TYPE, (payload, context) -> {
            var orders = SoulArts.Order.values();
            if (payload.order() >= 0 && payload.order() < orders.length) SoulArts.order(context.player(), orders[payload.order()], payload.kind());
        });
        PayloadTypeRegistry.serverboundPlay().register(OrderPet.TYPE, OrderPet.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OrderPet.TYPE, (payload, context) -> {
            var orders = PetOrder.values();
            if (payload.order() >= 0 && payload.order() < orders.length) Pets.order(context.player(), orders[payload.order()], payload.pet(), payload.text());
        });
        PayloadTypeRegistry.serverboundPlay().register(SelectSkill.TYPE, SelectSkill.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(OpenStore.TYPE, OpenStore.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SelectSkill.TYPE, (payload, context) -> PillArts.select(context.player(), payload.skill()));
        ServerPlayNetworking.registerGlobalReceiver(OpenStore.TYPE, (payload, context) -> {
            if (context.player().isAlive() && !context.player().isSpectator()) PillArts.openStore(context.player());
        });
        PayloadTypeRegistry.serverboundPlay().register(Meditate.TYPE, Meditate.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SelectSpell.TYPE, SelectSpell.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AirJump.TYPE, AirJump.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SelectSpell.TYPE, (payload, context) -> SpellArts.select(context.player(), payload.spell()));
        ServerPlayNetworking.registerGlobalReceiver(AirJump.TYPE, (payload, context) -> SpellArts.airJump(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(Meditate.TYPE, (payload, context) -> {
            var player = context.player();
            Path path = Cultivations.path(player);
            if (path == null) player.sendOverlayMessage(Component.translatable("cultivation.message.no_path"));
            else if (player.isAlive() && !player.isSpectator()) path.arts().meditate(player);
        });
        PayloadTypeRegistry.serverboundPlay().register(SelectPath.TYPE, SelectPath.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UseArt.TYPE, UseArt.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(OpenSword.TYPE, OpenSword.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenSword.TYPE, (payload, context) -> NativeSwords.open(context.player()));
        PayloadTypeRegistry.serverboundPlay().register(HoldSword.TYPE, HoldSword.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HoldSword.TYPE, (payload, context) -> NativeSwords.hold(context.player(), payload.down()));
        PayloadTypeRegistry.serverboundPlay().register(GreatMove.TYPE, GreatMove.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GreatMove.TYPE, (payload, context) -> NativeSwords.great(context.player(), payload.what()));
        PayloadTypeRegistry.serverboundPlay().register(StartTribulation.TYPE, StartTribulation.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SelectPath.TYPE, (payload, context) -> Cultivations.select(context.player(), payload.path()));
        ServerPlayNetworking.registerGlobalReceiver(StartTribulation.TYPE, (payload, context) -> Tribulations.start(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(UseArt.TYPE, (payload, context) -> {
            var player = context.player();
            Path path = Cultivations.path(player);
            if (path == null || !player.isAlive() || player.isSpectator() && !SoulWalk.away(player)) return;
            if (payload.held() && !path.arts().repeats(player, payload.slot())) return;
            if (ShapeshiftLink.transformed(player)) player.sendOverlayMessage(Component.translatable("cultivation.message.human_only"));
            else path.arts().use(player, payload.slot());
        });
    }
}
