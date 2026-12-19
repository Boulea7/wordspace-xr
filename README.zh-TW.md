# WordSpace 空間單字卡
[简体中文](README.md) · [繁體中文](README.zh-TW.md) · [English](README.en.md) · [日本語](README.ja.md) · [Русский](README.ru.md)

用 **PICO Space Pro** 離線背英文單字。聽完發音，先回想中文意思，再依自己的步調翻面。WordSpace 結合 SM-2 演算法和短間隔練習，依照評分安排下次複習。

![雙面單字卡與評分按鈕](store/poster-2560x1440.jpg)

## 試著複習一張卡

1. 開啟「空间单词卡」，選擇四級核心單字（1,000 張）、六級核心單字（800 張）或日常常用字（300 張）。每天預設學 20 個新單字。介面提供簡體中文和英文。
2. 用系統離線語音聽發音，選「显示答案」或按 `Space`、`Enter` 翻面。先看各按鈕顯示的複習間隔，再按 `1` 重來、`2` 困難、`3` 良好或 `4` 簡單。按 `R` 重播，`Esc` 返回。選錯可以復原上一次評分。
3. 開啟獨立統計視窗，再評一張卡，核對兩個視窗的計數與 18 週學習日曆。同一張卡累計兩次「重來」會加入錯題簿，連續三次通過後移除。

## 匯入含例句的單字表

內建 2,100 張卡都沒有例句。將下列內容存成 UTF-8 CSV，在初始設定時選擇匯入。預覽會列出前 10 列。確認有一筆有效資料後建立詞庫，翻到背面查看例句。

```csv
word,meaning,example
harbor,港口,The ship entered the harbor.
```

也可匯入 TSV、以分號或直線分隔的文字檔及 Anki Notes 純文字檔。尚未支援 APKG 或媒體檔。單檔上限為 5 MB、20,000 行。若有亂碼或欄位錯置，可改選 UTF-8、GBK 或其他分隔符號。檔案內重複的項目只保留第一筆，與現有詞庫重複的項目只會提示。每次匯入都會建立新詞庫。

進度保存在應用程式的私有空間，無須登入或連網。可在「設定 → 資料與隱私」選擇儲存位置，匯出學習資料 CSV 或進度 JSON。詳見[隱私權政策](PRIVACY.md)。

## 建置與驗證

適用於 PICO OS 6 / Android 16、PICO Spatial SDK 6.3.4、`arm64-v8a`。準備 JDK 21（Vibe Lab 使用 17）、Android SDK 35 和平台工具。執行第二行前請連接已授權的頭戴裝置。

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

套件名稱為 `io.github.boulea7.wordspace`。正式版 APK 未簽署。海報及[圖集](store/README.md)使用 JVM 算繪的 Compose 畫面。凝視與捏合、控制器、鍵盤、離線語音和 [30 分鐘穩定性測試](docs/SOAK_CHECKLIST.md)仍待實機驗證。

[參與開發與 CI](CONTRIBUTING.md) · [設計與驗收紀錄](docs/WORDSPACE.md) · [規格](docs/SPEC.md) · [三分鐘示範](docs/ROADSHOW.md) · [回報問題](https://github.com/Boulea7/wordspace-xr/issues)

## 程式碼、詞庫與商店字型

[Apache-2.0](LICENSE) · [ECDICT](https://github.com/skywind3000/ECDICT) (skywind3000 / Linwei, [MIT](third_party/ECDICT/LICENSE)) · [Noto Sans SC (OFL 1.1)](tools/fonts/NotoSansSC-OFL.txt)

[詞庫來源](third_party/README.md) · [應用程式內的授權聲明](app/src/main/assets/legal/README.md)
