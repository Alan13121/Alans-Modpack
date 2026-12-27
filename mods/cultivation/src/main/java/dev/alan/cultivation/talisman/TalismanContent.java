package dev.alan.cultivation.talisman;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.treasure.TreasureContent;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Everything talismans put into the registries. */
public final class TalismanContent {
    public static final Map<Talisman, TalismanItem> ITEMS = new EnumMap<>(Talisman.class);
    public static final TalismanDeskBlock DESK;

    static {
        for (Talisman talisman : Talisman.values()) {
            var key = ResourceKey.create(Registries.ITEM, CultivationMod.id(talisman.key + "_talisman"));
            ITEMS.put(talisman, Registry.register(BuiltInRegistries.ITEM, key, new TalismanItem(talisman, new Item.Properties().setId(key).component(TreasureContent.QUALITY, 1).component(DataComponents.USE_EFFECTS, new UseEffects(true, false, 1)))));
        }
        var block = ResourceKey.create(Registries.BLOCK, CultivationMod.id("talisman_desk"));
        DESK = Registry.register(BuiltInRegistries.BLOCK, block, new TalismanDeskBlock(BlockBehaviour.Properties.of().setId(block).mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava()));
        var item = ResourceKey.create(Registries.ITEM, CultivationMod.id("talisman_desk"));
        Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(DESK, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
    }

    public static final MenuType<TalismanMenu> MENU = Registry.register(BuiltInRegistries.MENU, CultivationMod.id("talisman_desk"), new MenuType<>(TalismanMenu::new, FeatureFlagSet.of()));
    /** Survives death; only the owner needs it. */
    public static final AttachmentType<TalismanBook> BOOK = AttachmentRegistry.create(CultivationMod.id("talismans"), b -> b
        .persistent(TalismanBook.CODEC)
        .copyOnDeath()
        .syncWith(ByteBufCodecs.fromCodec(TalismanBook.CODEC), AttachmentSyncPredicate.targetOnly()));

    /** What is stuck on a creature right now, for everybody to see. Never saved. */
    public static final AttachmentType<List<Sheet>> WORN = AttachmentRegistry.create(CultivationMod.id("worn_talismans"), b -> b.syncWith(Sheet.LIST_CODEC, AttachmentSyncPredicate.all()));

    public static final EntityType<ThrownTalisman> THROWN = entity("thrown_talisman", EntityType.Builder.<ThrownTalisman>of(ThrownTalisman::new, MobCategory.MISC)
        .sized(0.3f, 0.3f).clientTrackingRange(6).updateInterval(1).noSave().noSummon().noLootTable().fireImmune());
    public static final EntityType<Volley> VOLLEY = entity("talisman_volley", EntityType.Builder.<Volley>of(Volley::new, MobCategory.MISC)
        .sized(3, 2).clientTrackingRange(6).updateInterval(1).noSave().noSummon().noLootTable().fireImmune());
    /** Never moves, so nobody has to be told anything after the first time. */
    public static final EntityType<StuckTalisman> STUCK = entity("stuck_talisman", EntityType.Builder.<StuckTalisman>of(StuckTalisman::new, MobCategory.MISC)
        .sized(0.5f, 0.5f).clientTrackingRange(6).updateInterval(Integer.MAX_VALUE).noSummon().noLootTable().fireImmune());

    public static final Holder<MobEffect> DIVINE_SPEED = effect("divine_speed", Talisman.SWIFT), CONCEALED = effect("concealed", Talisman.STEALTH), GIANT = effect("giant", Talisman.GIANT);

    private TalismanContent() {}

    private static final class Blessing extends MobEffect {
        Blessing(int color) { super(MobEffectCategory.BENEFICIAL, color); }
    }

    private static Holder<MobEffect> effect(String name, Talisman talisman) { return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, CultivationMod.id(name), new Blessing(talisman.color)); }

    private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, CultivationMod.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    /** Whoever strikes someone is no longer hidden. What a trap does nobody can trace. */
    private static void struck(LivingEntity victim, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer player && player != victim && !Blasts.unseen()) Support.reveal(player);
    }

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register(Traps::loaded);
        ServerEntityEvents.ENTITY_UNLOAD.register(Traps::unloaded);
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> ThrownTalisman.loaded(entity));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> ThrownTalisman.unloaded(entity));
        StrawMen.register();
        // Before the player is saved. Not DISCONNECT: that one may come from the network thread, where no entity may be touched.
        ServerPlayerEvents.LEAVE.register(player -> {
            ThrownTalisman.recall(player);
            StrawMen.leave(player);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            TalismanArts.tick();
            Blasts.tick();
            Charms.tick();
            StrawMen.tick();
            Quell.tick();
            Support.tick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            TalismanArts.clear();
            Blasts.clear();
            Charms.clear();
            StrawMen.clear();
            Quell.clear();
            Volley.clear();
            ThrownTalisman.clear();
            Traps.clear();
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> struck(entity, source));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            struck(entity, source);
            var master = source.getEntity() == null ? null : Charms.master(source.getEntity());
            if (master != null) ShapeshiftLink.slain(master, entity);
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer server && entity instanceof LivingEntity) Support.reveal(server);
            return InteractionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !TalismanArts.tearable(player, entity)) return InteractionResult.PASS;
            if (player instanceof ServerPlayer server) TalismanArts.tear(server, (LivingEntity) entity);
            return InteractionResult.SUCCESS;
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(DESK));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            for (Talisman talisman : Talisman.values())
                for (int quality = 1; quality <= Tracing.MAX_QUALITY; quality++) entries.accept(TalismanItem.stack(talisman, quality, 1));
        });
    }
}
