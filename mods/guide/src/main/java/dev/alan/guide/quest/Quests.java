package dev.alan.guide.quest;

import com.mojang.serialization.Codec;
import dev.alan.guide.GuideMod;
import dev.alan.guide.quest.QuestBook.Quest;
import dev.alan.guide.quest.QuestProgress.Entry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootTable;

/** The server side of the quest book. Advancements decide what is done; this keeps what was claimed, pays it and tells the client. */
public final class Quests {
    /** Ids of the quests whose reward was paid out. */
    public static final AttachmentType<List<String>> CLAIMED = AttachmentRegistry.create(GuideMod.id("claimed_quests"),
        b -> b.persistent(Codec.STRING.listOf()).copyOnDeath());
    private static final int SYNC_TICKS = 5;
    /** What each player's client was last told. */
    private static final Map<UUID, QuestProgress> SENT = new HashMap<>();

    private Quests() {}

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(QuestSync.TYPE, QuestSync.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ClaimReward.TYPE, ClaimReward.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ClaimReward.TYPE, (payload, context) -> {
            if (payload.quest().isEmpty()) claimAll(context.player());
            else claim(context.player(), payload.quest());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENT.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SENT.clear());
        // Looking a few times a second covers every way progress can change: triggers, other mods, commands and /reload.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % SYNC_TICKS == 0) server.getPlayerList().getPlayers().forEach(Quests::sync);
        });
    }

    private static void sync(ServerPlayer player) {
        QuestProgress progress = progress(player);
        if (progress.equals(SENT.get(player.getUUID())) || !ServerPlayNetworking.canSend(player, QuestSync.TYPE)) return;
        SENT.put(player.getUUID(), progress);
        ServerPlayNetworking.send(player, new QuestSync(progress));
    }

    public static QuestProgress progress(ServerPlayer player) {
        List<String> claimed = player.getAttachedOrElse(CLAIMED, List.of());
        List<Entry> entries = new ArrayList<>();
        for (Quest quest : QuestBook.get().quests()) {
            AdvancementHolder holder = holder(player, quest);
            if (holder == null) {   // its mod is not installed, or a data pack removed it
                entries.add(Entry.NONE);
                continue;
            }
            AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
            int steps = 0;
            for (List<String> anyOf : holder.value().requirements().requirements())
                if (anyOf.stream().anyMatch(name -> met(progress.getCriterion(name)))) steps++;
            var count = progress.isDone() ? null : QuestCounters.count(player, quest.id());
            entries.add(new Entry(progress.isDone(), claimed.contains(quest.id()), steps, count == null ? 0 : count.value(), count == null ? 0 : count.goal()));
        }
        return new QuestProgress(entries);
    }

    private static boolean met(CriterionProgress criterion) { return criterion != null && criterion.isDone(); }

    private static AdvancementHolder holder(ServerPlayer player, Quest quest) {
        return player.level().getServer().getAdvancements().get(GuideMod.id(quest.id()));
    }

    /** Pays one quest. Returns false, and pays nothing, unless it is done and was not paid before. */
    public static boolean claim(ServerPlayer player, String id) {
        boolean paid = pay(player, id);
        if (paid) sync(player);
        return paid;
    }

    private static boolean pay(ServerPlayer player, String id) {
        Quest quest = QuestBook.get().quest(id);
        if (quest == null || !player.isAlive()) return false;
        AdvancementHolder holder = holder(player, quest);
        if (holder == null || !player.getAdvancements().getOrStartProgress(holder).isDone()) return false;
        List<String> claimed = player.getAttachedOrElse(CLAIMED, List.of());
        if (claimed.contains(id)) return false;
        List<String> now = new ArrayList<>(claimed);
        now.add(id);
        player.setAttached(CLAIMED, List.copyOf(now));
        rewards(player, quest).grant(player);   // drops what does not fit at the player's feet
        return true;
    }

    /** Pays everything that is waiting and returns how many quests that were. */
    public static int claimAll(ServerPlayer player) {
        int paid = 0;
        for (Quest quest : QuestBook.get().quests()) if (pay(player, quest.id())) paid++;
        if (paid > 0) sync(player);
        return paid;
    }

    private static AdvancementRewards rewards(ServerPlayer player, Quest quest) {
        HolderSet<LootTable> loot = HolderSet.empty();
        if (!quest.rewards().isEmpty()) {
            var key = ResourceKey.create(Registries.LOOT_TABLE, GuideMod.id("rewards/" + quest.id()));
            var table = player.level().getServer().reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE).get(key);
            if (table.isPresent()) loot = HolderSet.direct(table.get());
            else GuideMod.LOG.error("Quest {} has no reward table", quest.id());
        }
        return new AdvancementRewards(quest.exp(), loot, List.of(), Optional.empty());
    }
}
