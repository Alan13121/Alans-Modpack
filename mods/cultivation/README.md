# 修仙 Cultivation

Minecraft Java 26.3／Fabric，屬於本模組包的一部分。設計與數值見 `docs/mods/cultivation.md`。

## 內容

- **境界與天劫**：選一條路線修煉，按鍵渡劫突破；目前開放劍修、法修、丹修與煉魂。
- **劍意四層**：劍氣、御劍、萬劍訣、劍域。
- **法修**：打坐吸收五行靈氣，五種法術、十招組合技、御劍、元嬰出竅、法天象地。
- **丹修**：五行鼎、靈草、十三座丹爐、五種丹藥各九品、本命丹爐與爐技。
- **煉魂**：魂幡收魂、打坐煉化，召喚靈魂助戰、主魂、附魂、戰魂與百鬼夜行。
- **擴充點**：`Path.register` 新增路線，`TribulationDefense.register` 新增渡劫方法。

## 開發

```sh
./gradlew :mods:cultivation:build       # 只建置這個模組
./gradlew :mods:cultivation:runClient   # 只載入這個模組的開發遊戲
./gradlew :mods:cultivation:runClientGameTest   # 遊戲內測試與截圖
```

## 程式入口

- `CultivationMod`：伺服器／共用註冊。
- `CultivationClient`：客戶端畫面、渲染、提示文字。
- `mixin/`、`client/mixin/`：修改原版行為（登記在 `cultivation.mixins.json`、`cultivation.client.mixins.json`）。
