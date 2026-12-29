package dev.alan.cultivation;

import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.CauldronSkills;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.ArrayShelter;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.bag.BagContent;
import dev.alan.cultivation.bag.Bags;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonContent;
import dev.alan.cultivation.garden.Garden;
import dev.alan.cultivation.garden.GardenContent;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.pet.PetContent;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.secret.SecretContent;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.soul.Possession;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulContent;
import dev.alan.cultivation.spell.ConjuredStone;
import dev.alan.cultivation.spell.SeatEntity;
import dev.alan.cultivation.spell.SoulAnchor;
import dev.alan.cultivation.spell.SoulWalk;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.spell.SpellBook;
import dev.alan.cultivation.spell.SpellEntity;
import dev.alan.cultivation.spell.TreeSpirit;
import dev.alan.cultivation.sword.SwordArts;
import dev.alan.cultivation.sword.SwordEntity;
import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.cultivation.sword.SwordQi;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.treasure.TreasureContent;
import dev.alan.cultivation.tribulation.CauldronShelter;
import dev.alan.cultivation.tribulation.FistParry;
import dev.alan.cultivation.tribulation.PillShelter;
import dev.alan.cultivation.tribulation.SwordParry;
import dev.alan.cultivation.tribulation.TribulationDefense;
import dev.alan.cultivation.tribulation.Tribulations;
import dev.alan.cultivation.tribulation.WallShelter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CultivationMod implements ModInitializer {
    public static final String MOD_ID = "cultivation";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    public static Identifier id(String name) { return Identifier.fromNamespaceAndPath(MOD_ID, name); }

    /** Path, realm and progress. Survives death; only the owner needs it. */
    public static final AttachmentType<Cultivation> CULTIVATION = AttachmentRegistry.create(id("cultivation"), b -> b
        .persistent(Cultivation.CODEC)
        .copyOnDeath()
        .syncWith(Cultivation.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    /** Bit per art slot that is currently switched on, for the HUD. Never saved: arts end on logout. */
    public static final AttachmentType<Integer> ACTIVE_ARTS = AttachmentRegistry.create(id("active_arts"), b -> b
        .syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

    /** Spirit energy per element and the chosen spell. Survives death; only the owner needs it. */
    public static final AttachmentType<SpellBook> SPELL_BOOK = AttachmentRegistry.create(id("spell_book"), b -> b
        .persistent(SpellBook.CODEC)
        .copyOnDeath()
        .syncWith(SpellBook.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    /** Set while the soul is out of the body. */
    public static final AttachmentType<SoulAnchor> SOUL_ANCHOR = AttachmentRegistry.create(id("soul_anchor"), b -> b.persistent(SoulAnchor.CODEC));

    public static final EntityType<SwordEntity> FLYING_SWORD = entity("flying_sword", EntityType.Builder.<SwordEntity>of(SwordEntity::new, MobCategory.MISC)
        .sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable().fireImmune());
    public static final EntityType<SwordQi> SWORD_QI = entity("sword_qi", EntityType.Builder.<SwordQi>of(SwordQi::new, MobCategory.MISC)
        .sized(1f, 0.3f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable().fireImmune());

    public static final EntityType<SpellEntity> SPELL_ENTITY = entity("spell", EntityType.Builder.<SpellEntity>of(SpellEntity::new, MobCategory.MISC)
        .sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(1).noSave().noSummon().noLootTable().fireImmune());
    public static final EntityType<SeatEntity> SEAT = entity("seat", EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
        // Not noSave(): players refuse to ride what cannot be saved. The entity itself declines to be saved.
        .sized(0.1f, 0.1f).clientTrackingRange(8).noSummon().noLootTable().fireImmune());
    public static final EntityType<TreeSpirit> TREE_SPIRIT = entity("tree_spirit", EntityType.Builder.<TreeSpirit>of(TreeSpirit::new, MobCategory.MISC)
        .sized(1.4f, 2.7f).clientTrackingRange(10).noSave().noSummon().noLootTable());

    private static final ResourceKey<Block> STONE_KEY = ResourceKey.create(Registries.BLOCK, id("conjured_stone"));
    /** Has no item: it only exists while a wall stands. */
    public static final ConjuredStone CONJURED_STONE = Registry.register(BuiltInRegistries.BLOCK, STONE_KEY, new ConjuredStone(
        BlockBehaviour.Properties.of().setId(STONE_KEY).mapColor(MapColor.STONE).sound(SoundType.STONE).strength(3, 1200).noLootTable()
            // Lets light through, or the grass underneath would turn to dirt.
            .noOcclusion()
            .pushReaction(PushReaction.IMMOVEABLE).isValidSpawn((state, level, pos, type) -> false)));

    public static final Path SPELL = Path.register(new Path(id("spell"), Realm.COMMON, true, SpellArts.INSTANCE));
    public static final Path SWORD = Path.register(new Path(id("sword"), Realm.COMMON, true, SwordArts.INSTANCE));
    public static final Path PILL = Path.register(new Path(id("pill"), Realm.ALCHEMIST, true, PillArts.INSTANCE));
    public static final Path SOUL = Path.register(new Path(id("soul"), Realm.COMMON, true, SoulArts.INSTANCE));
    public static final Path BODY = Path.register(new Path(id("body"), Realm.COMMON, true, BodyArts.INSTANCE));
    public static final Path DEMON = Path.register(new Path(id("demon"), Realm.DEMON, true, DemonArts.INSTANCE));

    private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    @Override public void onInitialize() {
        // For other mods that have to tell friend from enemy, such as the guards of Mechanisms.
        net.fabricmc.loader.api.FabricLoader.getInstance().getObjectShare().put("cultivation:serves", (java.util.function.Predicate<Entity>) who -> who instanceof dev.alan.cultivation.pet.SpiritPet || who instanceof dev.alan.cultivation.soul.SoulEntity || who instanceof TreeSpirit || dev.alan.cultivation.talisman.Charms.charmed(who));
        CultivationPayloads.register();
        TribulationDefense.register(id("sword_parry"), new SwordParry());
        TribulationDefense.register(id("wall_shelter"), new WallShelter());
        TribulationDefense.register(id("cauldron_shelter"), new CauldronShelter());
        TribulationDefense.register(id("pill_shelter"), new PillShelter());
        TribulationDefense.register(id("array_shelter"), new ArrayShelter());
        TribulationDefense.register(id("fist_parry"), new FistParry());
        AlchemyContent.register();
        SoulContent.register();
        BeastContent.register();
        PetContent.register();
        DemonContent.register();
        ArrayContent.register();
        BagContent.register();
        TreasureContent.register();
        TalismanContent.register();
        Grottos.register();
        GardenContent.register();
        SecretContent.register();
        CultivationTab.register();
        FabricDefaultAttributeRegistry.register(TREE_SPIRIT, IronGolem.createAttributes());
        SwordArts.register();
        SpellArts.register();
        BodyArts.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> CultivationCommand.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                SafeFall.tick(player);
                Path path = Cultivations.path(player);
                if (path != null) path.arts().tick(player);
            }
            SpellArts.tickWorld();
            dev.alan.cultivation.sense.SpiritSenses.tick(server);
            DemonArts.tickWorld(server);
            Tribulations.tick(server);
            Grottos.tick(server);
            SecretRealms.tick(server);
            Garden.tick(server);
            // After everything that takes players elsewhere.
            Pets.tick(server);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            // Someone who left as a wandering soul wakes up in their body.
            SoulWalk.comeBack(handler.player);
            SecretRealms.joined(handler.player);
            SwordFlight.clearSaved(handler.player);
            Possession.clearSaved(handler.player);
            // Whoever left in mid-air, flying or as a soul, falls from there without harm.
            if (Cultivations.path(handler.player) != null) SafeFall.grant(handler.player);
            Cultivations.applyRealm(handler.player);
            // What counts as complete may have changed since the save was made.
            DemonArts.follow(handler.player);
        });
        // Before the player is saved. Not DISCONNECT: that one may come from the network thread, where no entity may be touched.
        ServerPlayerEvents.LEAVE.register(player -> {
            SoulWalk.discardBody(player);
            Avatar.discard(player);
            Pets.stow(player);
            Cultivations.stopArts(player);
            Tribulations.abandon(player);
            BodyArts.forget(player);
        });
        // A respawned player is a new entity: put the realm's health back and start with it full.
        // Attachments are copied by Fabric's own listener of this very event, so ours has to run in a later phase.
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, id("late"));
        ServerPlayerEvents.AFTER_RESPAWN.register(id("late"), (old, player, alive) -> {
            Cultivations.applyRealm(player);
            Bags.giveBack(player);
            if (!alive) player.setHealth(player.getMaxHealth());
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer player)) return;
            Cultivations.stopArts(player);
            Tribulations.onDeath(player);
            Pets.stow(player);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(dev.alan.cultivation.garden.Teas::stop);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SwordArts.clear();
            SpellArts.clear();
            CauldronSkills.clear();
            SoulArts.clear();
            dev.alan.cultivation.sense.SpiritSenses.clear();
            DemonArts.clear();
            BodyArts.clear();
            Arrays.clear();
            SafeFall.clear();
            Tribulations.clear();
            SecretRealms.clear();
            Garden.clear();
            PetContent.clear();
        });
    }
}
