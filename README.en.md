# WordSpace
[简体中文](README.md) · [繁體中文](README.zh-TW.md) · [English](README.en.md) · [日本語](README.ja.md) · [Русский](README.ru.md)

Practise English vocabulary offline on **PICO Space Pro**. Listen to a word, recall its Chinese meaning and flip the card at your own pace. WordSpace uses SM-2 with short learning steps to schedule reviews.

![WordSpace flashcards and review controls](store/poster-2560x1440.jpg)

## Try a review

1. Open 空间单词卡. Choose CET-4 (1,000 cards), CET-6 (800) or everyday English (300). The default is 20 new words a day. The interface supports English and Simplified Chinese.
2. Listen with the system’s offline voice. Select **Show answer** or press `Space` or `Enter`. Check the interval under each grade before choosing `1` Again, `2` Hard, `3` Good or `4` Easy. Press `R` to replay or `Esc` to go back. You can undo the last grade.
3. Open the separate stats board and grade another card. Check the counters and the 18-week calendar in both windows. Two Again ratings put a card in the mistake book. Three consecutive passes remove it.

## Add a sentence

The 2,100 bundled cards have no examples. Save this as a UTF-8 CSV and import it during setup. The preview shows the first ten rows. Check for one valid card, create the deck and flip the card to see the sentence.

```csv
word,meaning,example
harbor,港口,The ship entered the harbor.
```

You can also use TSV, semicolon- or pipe-delimited text and Anki Notes plain text. APKG and media are unsupported. Files are limited to 5 MB and 20,000 lines. If the preview looks wrong, select UTF-8 or GBK and check the delimiter. Only the first duplicate within a file survives. Matches in existing decks are counted separately. Each import creates a new deck.

Progress stays in private app storage. No account or network access is required. Under **Settings → Data & privacy**, export study data as CSV or progress as JSON to a file you choose. See the [privacy policy](PRIVACY.md).

## Build and verify

WordSpace targets PICO OS 6 / Android 16 with PICO Spatial SDK 6.3.4 on `arm64-v8a`. Use JDK 21 (17 on Vibe Lab), Android SDK 35 and platform tools. Connect an authorized headset for the second command.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The package is `io.github.boulea7.wordspace`. Release builds are unsigned. The poster and [gallery](store/README.md) use Compose screens rendered on the JVM. Gaze and pinch, controller input, keyboard shortcuts, offline speech and a [30-minute stability check](docs/SOAK_CHECKLIST.md) still need headset verification.

[Contributing and CI](CONTRIBUTING.md) · [Design and test notes in Chinese](docs/WORDSPACE.md) · [Specification](docs/SPEC.md) · [Three-minute demo](docs/ROADSHOW.md) · [Issues](https://github.com/Boulea7/wordspace-xr/issues)

## Code, decks and store font

[Apache-2.0](LICENSE) · [ECDICT](https://github.com/skywind3000/ECDICT) (skywind3000 / Linwei, [MIT](third_party/ECDICT/LICENSE)) · [Noto Sans SC (OFL 1.1)](tools/fonts/NotoSansSC-OFL.txt)

[Deck provenance](third_party/README.md) · [In-app notices](app/src/main/assets/legal/README.md)
