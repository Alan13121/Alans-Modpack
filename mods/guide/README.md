# 任務書 Guide

Minecraft Java 26.3／Fabric，屬於本模組包的一部分。節點式任務書：119 個任務（外加 6 個章首進度，共 125 個），分模組、分階段，完成後手動領獎；另附一本說明書。

## 修改任務

進度、獎勵、版面與文字全部由腳本產生，不要手改 JSON：

```sh
python3 scripts/gen_guide_data.py
```

- 任務本身（條件、獎勵、文字）：`scripts/gen_guide_data.py` 的 `TASKS`。
- 任務放在哪一頁、哪個階段，以及畫面文字：`scripts/guide_quest_map.py`。每個任務都要剛好出現一次，漏了腳本會報錯。
- 說明書內文：`scripts/guide_handbook.py`。

腳本會整份重寫 `src/main/resources/data/guide` 與 `assets/guide` 的 `lang`、`quests.json`、`handbook.json`。

## 運作方式

- 完成與否由原版進度 `guide:<id>` 決定；進度本身不發獎勵。
- 領獎在伺服器：`quest/Quests` 檢查任務完成且沒領過，才發經驗與獎勵表 `guide:rewards/<id>`。已領紀錄是玩家附件 `guide:claimed_quests`。
- 原版不會把還看不到的進度傳給客戶端，所以另外同步整份進度（`QuestSync`，有變才送）。
- 累積數字（形態 23／60 之類）由其他模組透過選用的 `guide` entrypoint 提供，介面是 `api/QuestCounterPlugin`；標籤在 `scripts/guide_quest_map.py` 的 `COUNTERS`。
- 規則（節點狀態、目前階段、下一步）都在 `quest/QuestProgress`，是純函式。
- 畫面：`src/client` 的 `QuestScreen`（任務書）與 `HandbookScreen`（說明書）。打開方式：背包左上角按鈕、`/guidebook`、舊版的手冊物品。

## 沒裝其他模組時

第 2～7 章各屬於一個模組（`scripts/gen_guide_data.py` 的 `CHAPTER_MODS`）。沒裝那個模組時，該章的進度不載入，任務書也不顯示那幾頁，所以任務書可以單獨安裝。

## 注意

- 這個遊戲版本的進度與戰利品表格式與舊版不同：觸發條件用單一物件加 `type`，戰利品用 `modifier`（不是 `functions`）。舊寫法不會報錯，只會被默默忽略。
- 需要程式授予的進度（觸發器為 `impossible`，條件名稱為 `done`）由各模組的 `Guide`／`QuestBook` 小工具授予，找不到進度時什麼都不做。
- 測試：`./gradlew :mods:guide:test`、`./gradlew :mods:guide:runClientGameTest`（只裝任務書），以及 `pack/src/gametest` 的 `GuideGameTest`、`QuestScreenGameTest`、`HandbookClickTest`（`./gradlew :pack:runClientGameTest`）。
