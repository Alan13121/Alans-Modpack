package dev.alan.guide.client;

import dev.alan.guide.quest.QuestBook;
import dev.alan.guide.quest.QuestProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** The player's quest progress as the server last told it. */
public final class ClientQuests {
    private static final SystemToast.SystemToastId STAGE = new SystemToast.SystemToastId();
    private static QuestProgress progress = QuestProgress.EMPTY;
    private static boolean known;

    private ClientQuests() {}

    public static QuestProgress progress() { return progress; }

    static void reset() {
        progress = QuestProgress.EMPTY;
        known = false;
    }

    static void receive(QuestProgress now) {
        QuestProgress before = progress;
        boolean announce = known;   // the first message after joining is not news
        progress = now;
        known = true;
        if (!announce) return;
        for (QuestBook.Page page : QuestBook.get().pages()) {
            int stage = now.stage(page);
            if (stage <= before.stage(page)) continue;
            Component message = stage == page.stages() ? Component.translatable("quest.guide.page_toast")
                : Component.translatable("quest.guide.stage_toast", Component.translatable(page.stageKey(stage)));
            SystemToast.add(Minecraft.getInstance().gui.toastManager(), STAGE, Component.translatable(page.nameKey()), message);
        }
    }
}
