# 作弊者模式 Cheat

Minecraft Java 26.3／Fabric，屬於本模組包的一部分。按 F8 打開選單，點一下就直接進入想測試的玩法。

## 新增一個玩法

在 `src/main/resources/data/cheat/cheats/<分頁>.json` 加一列，再補 `en_us`、`zh_tw` 的 `cheat.row.<分頁>.<id>`。

- `items`：`/give` 寫法的物品，可以加數量；只補玩家缺的部分，在指令之前給。
- `commands`：依序執行的伺服器指令。失敗就停下來並顯示原因；開頭加 `?` 表示失敗也沒關係。
- `choices`：同一列的多個按鈕。`values` 會填進 `${名稱}`，按鈕自己也能再加 `items` 和 `commands`。
- `options`：按鈕上方的選項，可以有好幾組，每組單選、預設第一個。選中的 `values` 一樣填進 `${名稱}`。

## 程式入口

- `Cheats`：讀取清單。`CheatRunner`：權限檢查與執行。`Payloads`：封包，客戶端只送項目編號。
- `CheatClient`、`CheatScreen`：按鍵與選單。

```sh
./gradlew :mods:cheat:build
```
