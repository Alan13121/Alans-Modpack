package dev.alan.cultivation.pet;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.spell.Element;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Everything spirit pets put into the registries. */
public final class PetContent {
    public static final Map<BeastKind, EntityType<SpiritPet>> TYPES = new EnumMap<>(BeastKind.class);
    private static final Map<EntityType<?>, BeastKind> KINDS = new IdentityHashMap<>();

    static {
        for (BeastKind kind : BeastKind.values()) {
            var key = ResourceKey.create(Registries.ENTITY_TYPE, CultivationMod.id("pet_" + kind.key()));
            // Not noSave(): players refuse to ride what cannot be saved. The entity itself declines to be saved.
            var builder = EntityType.Builder.<SpiritPet>of(SpiritPet::new, MobCategory.MISC).sized(kind.width, kind.height).eyeHeight(kind.height * 0.8f)
                .passengerAttachments(saddle(kind)).clientTrackingRange(10).noSummon().noLootTable();
            if (kind.element == Element.FIRE) builder.fireImmune();
            var type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
            TYPES.put(kind, type);
            KINDS.put(type, kind);
        }
    }

    private PetContent() {}

    /** How high its back is, measured on the model; the hit boxes of flat animals say little about that. */
    private static float saddle(BeastKind kind) {
        return kind.build * switch (kind) {
            case GOLDREND_WOLF -> 0.82f;
            case VINE_SPIDER -> 0.78f;
            case DARKWATER_TURTLE -> 0.55f;
            case FLAME_FOX -> 0.65f;
            case MOUNTAIN_BEAR -> 1.38f;
        };
    }

    /** Survives death; only the owner needs it. */
    public static final AttachmentType<PetRoster> ROSTER = AttachmentRegistry.create(CultivationMod.id("pets"), b -> b
        .persistent(PetRoster.CODEC)
        .copyOnDeath()
        .syncWith(ByteBufCodecs.fromCodecWithRegistries(PetRoster.CODEC), AttachmentSyncPredicate.targetOnly()));
    /** Which one is out, for the owner's screen. Never saved: they go to rest on logout. */
    public static final AttachmentType<UUID> OUT = AttachmentRegistry.create(CultivationMod.id("pet_out"), b -> b.syncWith(UUIDUtil.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    private static final ResourceKey<Item> RING_KEY = ResourceKey.create(Registries.ITEM, CultivationMod.id("spirit_pet_ring"));
    public static final PetRingItem RING = Registry.register(BuiltInRegistries.ITEM, RING_KEY, new PetRingItem(new Item.Properties().setId(RING_KEY).stacksTo(1).fireResistant().rarity(Rarity.UNCOMMON)));

    static BeastKind kind(EntityType<?> type) { return KINDS.get(type); }

    public static void register() {
        TYPES.forEach((kind, type) -> FabricDefaultAttributeRegistry.register(type, SpiritPet.attributes(kind)));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer player && player.getVehicle() instanceof SpiritPet pet && shelters(pet, source)));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer player && source.is(DamageTypeTags.IS_FIRE) && Pets.guards(player, BeastKind.FLAME_FOX)));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> Pets.slow(entity, source, taken));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            Pets.slain(entity, source);
            if (source.getEntity() instanceof SpiritPet pet && pet.master() != null) ShapeshiftLink.slain(pet.master(), entity);
        });
    }

    /** What this part of the mod shows in the creative tab, see {@link dev.alan.cultivation.CultivationTab}. */
    public static void list(CreativeModeTab.Output entries) { entries.accept(RING); }

    /** What does not reach whoever sits on a pet: falls, the ceilings it does not fit under, and fire on a fox. */
    private static boolean shelters(SpiritPet pet, DamageSource source) {
        return source.is(DamageTypes.FALL) || source.is(DamageTypes.IN_WALL) || pet.kind() == BeastKind.FLAME_FOX && source.is(DamageTypeTags.IS_FIRE);
    }

    public static void clear() { Pets.clear(); }
}
