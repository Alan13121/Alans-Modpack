package dev.alan.cultivation.secret;

import dev.alan.cultivation.CultivationMod;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Everything the secret realms add to the registries. */
public final class SecretContent {
    /** Keeps a plot loaded while it is being built; gone by itself soon after. */
    static final TicketType TICKET = Registry.register(BuiltInRegistries.TICKET_TYPE, CultivationMod.id("secret_realm"), new TicketType(60, TicketType.FLAG_LOADING | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

    public static final DataComponentType<GateBond> BOND = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("gate_bond"),
        DataComponentType.<GateBond>builder().persistent(GateBond.CODEC).networkSynchronized(GateBond.STREAM_CODEC).build());

    /** Nothing but a pickaxe takes it away, and no explosion. */
    public static final GateCoreBlock GATE_CORE = block("gate_core", GateCoreBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(4, 3600000)
        .sound(SoundType.DEEPSLATE_BRICKS).pushReaction(PushReaction.IMMOVEABLE).lightLevel(s -> s.getValue(GateCoreBlock.OPEN) ? 12 : 7));
    public static final VortexBlock VORTEX = block("vortex", VortexBlock::new, BlockBehaviour.Properties.of().noCollision().strength(-1, 3600000).noLootTable().noOcclusion()
        .sound(SoundType.GLASS).pushReaction(PushReaction.IMMOVEABLE).lightLevel(s -> 11));

    /** Begins the trial of a realm; it cannot be taken away. */
    public static final SteleBlock STELE = block("trial_stele", SteleBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(-1, 3600000).noLootTable().noOcclusion()
        .sound(SoundType.DEEPSLATE_BRICKS).pushReaction(PushReaction.IMMOVEABLE).lightLevel(s -> 9));

    /** Which of the elders' last words is on a jade slip. */
    static final DataComponentType<Integer> MESSAGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("slip_message"),
        DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());
    public static final Item JADE_SLIP = item("jade_slip", p -> new JadeSlipItem(p.rarity(Rarity.RARE)));
    public static final Item CORE_ITEM = item("gate_core", p -> new GateCoreItem(GATE_CORE, p.useBlockDescriptionPrefix().stacksTo(1).rarity(Rarity.RARE).fireResistant()));

    public static final BlockEntityType<GateCoreBlockEntity> CORE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, CultivationMod.id("gate_core"), new BlockEntityType<>(GateCoreBlockEntity::new, Set.of(GATE_CORE)));
    public static final MenuType<GateMenu> MENU = Registry.register(BuiltInRegistries.MENU, CultivationMod.id("gate"), new MenuType<>(GateMenu::new, FeatureFlagSet.of()));

    public static final StructureType<GateStructure> STRUCTURE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, CultivationMod.id("gate"), () -> GateStructure.CODEC);
    static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, CultivationMod.id("gate"), (StructurePieceType.ContextlessType) GateStructure.Piece::new);

    private SecretContent() {}

    private static <T extends Block> T block(String name, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties) {
        var key = ResourceKey.create(Registries.BLOCK, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
    }

    private static Item item(String name, Function<Item.Properties, Item> factory) {
        var key = ResourceKey.create(Registries.ITEM, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
    }

    public static void register() {
        SecretRealms.register();
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> entries.accept(JADE_SLIP));
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) ->
            !(entity instanceof GateCoreBlockEntity core) || !(player instanceof ServerPlayer server) || !SecretRealms.occupied(server, core.realm(), "cultivation.gate.no_mining"));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(CORE_ITEM));
    }
}
