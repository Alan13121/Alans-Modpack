# 機關術 Mechanisms

Minecraft Java 26.3／Fabric，屬於本模組包的一部分。

## 開發

```sh
./gradlew :mods:mechanism:build       # 只建置這個模組
./gradlew :mods:mechanism:runClient   # 只載入這個模組的開發遊戲
```

## 程式入口

- `MechanismsMod`：伺服器／共用註冊。
- `MechanismsClient`：客戶端畫面、渲染、提示文字。
- `mixin/`、`client/mixin/`：修改原版行為（登記在 `mechanism.mixins.json`、`mechanism.client.mixins.json`）。
