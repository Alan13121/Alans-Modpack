package dev.alan.cultivation.soul;

import dev.alan.cultivation.CultivationMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Everything the soul path puts into the registries. */
public final class SoulContent {
    /** The realm of the banner's owner, 0 to 4; decides name and looks. */
    public static final DataComponentType<Integer> RANK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("soul_rank"),
        DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.intRange(0, 4)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** The souls of a player. Survives death; only the owner needs it. */
    public static final AttachmentType<SoulStore> SOULS = AttachmentRegistry.create(CultivationMod.id("souls"), b -> b
        .persistent(SoulStore.CODEC).copyOnDeath().syncWith(SoulStore.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    private static final ResourceKey<Item> BANNER_KEY = ResourceKey.create(Registries.ITEM, CultivationMod.id("soul_banner"));
    public static final SoulBannerItem BANNER = Registry.register(BuiltInRegistries.ITEM, BANNER_KEY,
        new SoulBannerItem(new Item.Properties().setId(BANNER_KEY).stacksTo(1).rarity(Rarity.UNCOMMON).component(RANK, 0)));

    private static final ResourceKey<EntityType<?>> SOUL_KEY = ResourceKey.create(Registries.ENTITY_TYPE, CultivationMod.id("soul"));
    public static final EntityType<SoulEntity> SOUL = Registry.register(BuiltInRegistries.ENTITY_TYPE, SOUL_KEY,
        EntityType.Builder.<SoulEntity>of(SoulEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).updateInterval(2)
            .noSave().noSummon().noLootTable().fireImmune().build(SOUL_KEY));

    private SoulContent() {}

    public static void register() {
        FabricDefaultAttributeRegistry.register(SOUL, SoulEntity.createAttributes());
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> SoulArts.gather(entity));
    }

    /** What this part of the mod shows in the creative tab, see {@link dev.alan.cultivation.CultivationTab}. */
    public static void list(CreativeModeTab.Output entries) { entries.accept(BANNER); }
}
