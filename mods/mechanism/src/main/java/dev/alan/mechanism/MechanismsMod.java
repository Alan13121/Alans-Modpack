package dev.alan.mechanism;

import java.util.Set;
import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.material.MapColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MechanismsMod implements ModInitializer {
    public static final String MOD_ID = "mechanism";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    public static Identifier id(String name) { return Identifier.fromNamespaceAndPath(MOD_ID, name); }

    /** Blocks that stay where they are. */
    public static final TagKey<Block> FIXED = TagKey.create(Registries.BLOCK, id("fixed"));
    private static final ResourceKey<EntityType<?>> MOVING_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("moving_blocks"));
    public static final EntityType<MovingBlocks> MOVING_BLOCKS = Registry.register(BuiltInRegistries.ENTITY_TYPE, MOVING_KEY, EntityType.Builder.<MovingBlocks>of(MovingBlocks::new, MobCategory.MISC)
        .sized(1, 1).clientTrackingRange(16).updateInterval(20).noSave().noSummon().noLootTable().fireImmune().build(MOVING_KEY));
    private static final ResourceKey<EntityType<?>> PUPPET_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("puppet"));
    public static final EntityType<Puppet> PUPPET = Registry.register(BuiltInRegistries.ENTITY_TYPE, PUPPET_KEY, EntityType.Builder.<Puppet>of(Puppet::new, MobCategory.MISC)
        .sized(0.5f, 1.5f).eyeHeight(1.2f).clientTrackingRange(8).noLootTable().fireImmune().build(PUPPET_KEY));
    private static final ResourceKey<EntityType<?>> BOLT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("bolt"));
    public static final EntityType<Bolt> BOLT = Registry.register(BuiltInRegistries.ENTITY_TYPE, BOLT_KEY, EntityType.Builder.<Bolt>of(Bolt::new, MobCategory.MISC)
        .sized(0.3f, 0.3f).eyeHeight(0.13f).clientTrackingRange(4).updateInterval(20).noSave().noSummon().noLootTable().build(BOLT_KEY));
    /** Buildings that belong to somebody else, such as the monster city. */
    public static final TagKey<Structure> NOT_HERE = TagKey.create(Registries.STRUCTURE, id("not_here"));

    /** A point of light that rises from the runes. */
    public static final SimpleParticleType MOTE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("mote"), FabricParticleTypes.simple());

    private static <B extends Block> B block(String name, Function<BlockBehaviour.Properties, B> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        B block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
        Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        return block;
    }

    private static SwitchBlock hidden(SwitchBlock.Type type) {
        return block(type.id(), p -> new SwitchBlock(type, p), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f, 6).sound(SoundType.BAMBOO_WOOD));
    }

    private static <I extends Item> I item(String name, Function<Item.Properties, I> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    /** What a folded puppet is and has. */
    public static final DataComponentType<Packed> PACKED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("packed"), DataComponentType.<Packed>builder().persistent(Packed.CODEC).networkSynchronized(Packed.STREAM_CODEC).build());
    public static final PuppetItem PUPPET_ITEM = item("puppet", PuppetItem::new, new Item.Properties().stacksTo(1).fireResistant().component(PACKED, Packed.PLAIN));
    /** All it does is done on the client, see Warrant there. */
    public static final Item WARRANT = item("warrant", Item::new, new Item.Properties().stacksTo(1));
    public static final DataComponentType<Scroll> SCROLL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("scroll"), DataComponentType.<Scroll>builder().persistent(Scroll.CODEC).networkSynchronized(Scroll.STREAM_CODEC).build());
    /** A drawing of a house, see Drawing on the client. */
    public static final ScrollItem SCROLL_ITEM = item("plan_scroll", ScrollItem::new, new Item.Properties().stacksTo(1));
    public static final MenuType<PuppetMenu> PUPPET_MENU = Registry.register(BuiltInRegistries.MENU, id("puppet"), new ExtendedMenuType<>(PuppetMenu::new, PuppetMenu.Opening.CODEC));

    private static final ResourceKey<Item> RULER_KEY = ResourceKey.create(Registries.ITEM, id("ruler"));
    /** All it does is done on the client, see Ruler there. */
    public static final Item RULER = Registry.register(BuiltInRegistries.ITEM, RULER_KEY, new Item(new Item.Properties().setId(RULER_KEY).stacksTo(1)));
    public static final SwitchBlock BUTTON = hidden(SwitchBlock.Type.BUTTON), PLATE = hidden(SwitchBlock.Type.PLATE), LEVER = hidden(SwitchBlock.Type.LEVER);
    public static final FloorSignBlock FLOOR_SIGN = block("floor_sign", FloorSignBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1).sound(SoundType.BAMBOO_WOOD).noOcclusion().noCollision()
        .lightLevel(state -> state.getValue(FloorSignBlock.LIT) ? 9 : 0));
    public static final BenchBlock BENCH = block("puppet_bench", BenchBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2).sound(SoundType.WOOD).noOcclusion());
    public static final BlockEntityType<SwitchBlockEntity> SWITCH_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("switch"), new BlockEntityType<>(SwitchBlockEntity::new, Set.of(BUTTON, PLATE, LEVER)));
    public static final BlockEntityType<FloorSignBlockEntity> SIGN_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("floor_sign"), new BlockEntityType<>(FloorSignBlockEntity::new, Set.of(FLOOR_SIGN)));
    public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), FabricCreativeModeTab.builder().title(Component.translatable("itemGroup.mechanism"))
        .icon(() -> new ItemStack(RULER)).displayItems((parameters, entries) -> {
            entries.accept(RULER);
            entries.accept(BUTTON);
            entries.accept(PLATE);
            entries.accept(LEVER);
            entries.accept(FLOOR_SIGN);
            entries.accept(BENCH);
            entries.accept(WARRANT);
            for (Craft craft : Craft.values()) entries.accept(Puppets.item(Packed.fresh(Look.PLAIN.with(craft))));
        }).build());

    /** After all entities had their turn, so that whoever is taken along has not moved yet when the next tick begins. */
    private static void tick(ServerLevel level) {
        Moves.tick(level);
        Signals.tick(level);
        Switches.tick(level);
        Lifts.tick(level);
        Mechanisms.tick(level);
        Crews.tick(level);
        Requests.tick(level);
    }

    @Override public void onInitialize() {
        FabricDefaultAttributeRegistry.register(PUPPET, Puppet.attributes());
        Journal.register();
        Payloads.register();
        Puppets.register();
        Requests.register();
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Moves.started(server);
            for (ServerLevel level : server.getAllLevels()) Signals.refresh(level);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Moves.stopping();
            Blueprints.finish();
        });
        ServerTickEvents.END_SERVER_TICK.register(Blueprints::tick);
        ServerLifecycleEvents.AFTER_SAVE.register((server, flush, force) -> Moves.saved(flush));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Moves.stopped();
            Mechanisms.clear();
            Lifts.clear();
            Signals.clear();
            Requests.clear();
            Keep.clear();
            Scans.clear();
            Crews.clear();
            Buildings.clear();
            Blueprints.clear();
            Materials.clear();
        });
        ServerTickEvents.END_LEVEL_TICK.register(MechanismsMod::tick);
        ServerPlayerEvents.JOIN.register(Moves::join);
        ServerPlayerEvents.LEAVE.register(player -> {
            Moves.leave(player);
            Requests.left(player);
            Blueprints.left(player);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> Demo.register(dispatcher));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> player instanceof ServerPlayer server ? Lifts.use(server, hand, hit) : InteractionResult.PASS);
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> Mechanisms.knock(player, level, pos));
    }
}
