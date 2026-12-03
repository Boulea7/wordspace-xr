# Store materials / 提交物料

This folder holds the PICO Vibe Lab / PICO Space Program marketing assets for
**空间单词卡 / WordSpace** (Kotlin + PICO Spatial SDK 6.3.4 Spatial Compose,
white liquid-glass v1 style).

- `icon-1024.jpg`, `poster-2560x1440.jpg`, `square-poster-1024.jpg` and
  `detail-1.jpg` … `detail-6.jpg` are the exact-spec marketing bitmaps produced
  by [`../tools/make_store_assets.py`](../tools/make_store_assets.py)
  (Pillow + the vendored SIL-OFL Noto Sans SC variable font in
  `../tools/fonts/`). Their feature frames are designed compositions built from
  the real bundled ECDICT deck rows, not device screenshots.
- `screens/real-*.png` are **real Compose screens rendered on the JVM** by the
  Roborazzi + Robolectric screenshot tests added with this pipeline. They need
  no headset and no `adb`; they are the reproducible, committed real-UI assets
  for store images and for future compositing into the poster/detail frames.

## Regenerate the real Compose screens

The screenshot tests live in
[`../app/src/test/kotlin/io/github/boulea7/wordspace/screenshot/`](../app/src/test/kotlin/io/github/boulea7/wordspace/screenshot/)
(`StoreScreenScreenshotTest.kt` + `StoreScreenFixtures.kt`). They render the
exact inner Compose trees of the Spatial windows with the real bundled decks
and controller/engine state, and assert the PNG dimensions straight from the
IHDR chunk.

```sh
# One-time dependency resolution needs the network (Roborazzi/Robolectric are
# testImplementation only and are already cached on machines that built the
# sibling lamp-letters-xr pilot). Use JDK 21 and the Android SDK:
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --no-daemon :app:recordStoreScreens

# Later runs can stay offline:
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline :app:recordStoreScreens
```

`:app:recordStoreScreens` runs only the `io.github.boulea7.wordspace.screenshot.*`
tests and writes the PNGs directly into `store/screens/` (this folder).

The same tests also run as part of the normal unit-test task; there the PNGs
are written under `app/build/store-screens/` so `testDebugUnitTest` never
mutates the tracked `store/screens/` assets:

```sh
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline assembleDebug testDebugUnitTest
```

## Rendered screens

Panel sizes are read from the production code/manifest, not chosen for the
tests: the main `MainPlanarWindow` is `1120×680 dp`
(`app/src/main/AndroidManifest.xml` meta-data
`pico.spatial.windowcontainer.defaultsize`), and the second stats
`WindowContainer` is `520×720 dp` (`app/src/main/kotlin/.../WordSpaceApp.kt`,
`WindowContainerSize(width = 520.dp, height = 720.dp)`). The Robolectric
qualifiers use `xhdpi` (density 2.0), so every dp dimension doubles to pixels;
the tests assert the exact IHDR size.

| File | Size (px) | Screen |
| --- | --- | --- |
| `screens/real-today-zh.png` | 2240×1360 | Today page, Chinese (framed 36dp into the scroll column so the 88dp primary CTA keeps its full rounded corners): pinned `今日` header with stats/language icon buttons; the 7-day streak panel (`连续学习 7 天`, active decks CET-4/CET-6/日常高频 300, progress bar, caps `新词 12/20 · 复习 34/200`, big `7`); the three count tiles (49 到期复习 / 8 今日新词 / 3 错词 with red `到期 3`); the full-width `继续学习（剩余 57 张）` CTA; and the bottom status capsule `准备就绪` / `English` |
| `screens/real-today-en.png` | 2240×1360 | Same Today page in English at the same scroll seam: pinned `Today` header; `7-day streak` panel (`Active deck · CET-4 Core, CET-6 Core, Daily High-Frequency 300`, `New 12/20 · Reviews 34/200`); tiles `Due reviews 49` / `New words 8` / `Mistakes 3` (`3 due`); the `Resume (57 cards left)` CTA with the `About 20 min` estimate; capsule `Ready` / `中文` |
| `screens/real-decks-zh.png` | 2240×1360 | Decks/library page scrolled 75dp to show all three bundled decks (CET-4 核心词 1000, CET-6 核心词 800, 日常高频 300 词) with real `已学 x/total · 到期 n` progress (18/1000·18, 2/800·2, 38/300·29), the black `学习中` active badge and brand-colored switches; bottom capsule `准备就绪` / `English` |
| `screens/real-study-card-front-zh.png` | 2240×1360 | Study session card front: the real CET-4 seed card `cet4-core:0001` (`state`, `/steit/`, `CET-4 核心词` chip, speaker button, `注视卡片出现高亮，捏合翻面` hint), top progress `0 / 20` with the back/info/stats/language/`结束` bar and the `显示答案` primary CTA |
| `screens/real-study-card-back-zh.png` | 2240×1360 | Same card flipped to the answer (`state /steit/`, `n.`, `州；状态；情形`) with the four grade buttons in their settled enabled brand colors (重来 red surface / 困难 amber / 良好 near-black primary / 简单 green) and real interval previews (`<1分钟`, `<1分钟`, `10分钟`, `4天`) plus key badges `1`–`4` |
| `screens/real-stats-board-zh.png` | 1040×1440 | The second 520×720dp live stats board (chart column framed 56dp): title `实时学习看板`, date `12月4日`; numbers 今日已评 15 / 今日新词 20 / 剩余可学 7; the 本轮评级 panel with progress `5 / 16`, the four-grade distribution bar and counts (重来 1 / 困难 1 / 良好 2 / 简单 1); `连续天数 7`; and the complete rounded 7-day rating bar chart with weekday labels 六日一二三四五; `关闭统计窗` button |

The sample state is built by `StoreScreenFixtures` from the shipped
`app/src/main/assets/decks/index.json` + `cet4-core.tsv` / `cet6-core.tsv` /
`daily-300.tsv` through the production `BundledDecks` / `DeckParser` path
(2100 real cards), plus review history and a scripted live session driven by
the production `StudyEngine` and `StudyController` (no Android container, so
persistence is a safe no-op). Action callbacks are empty lambdas; the Spatial
haptic/audio ports are no-op implementations.

## How the JVM rendering works

- **Dependencies are `testImplementation` only and never reach the APK:**
  Roborazzi `1.49.0` + `roborazzi-compose` `1.49.0`, Robolectric `4.18.1`,
  `androidx.test:core` `1.6.1` (see `gradle/libs.versions.toml` and
  `app/build.gradle.kts`). Roborazzi 1.8x was rejected because its Kotlin 2.3
  metadata is incompatible with this repository's Kotlin 2.1.20 compiler;
  1.49.0 is the newest 1.4x line with compatible metadata and the
  `captureRoboImage { Compose }` API.
- `app/src/test/resources/robolectric.properties` sets `graphicsMode=NATIVE`,
  so Roborazzi rasterizes the real Skia-backed Compose UI instead of emitting
  its silent hierarchy-dump visualization.
- The Test JVM gets `--add-opens java.base/java.io|java.lang|java.util=ALL-UNNAMED`
  for Robolectric's JDK 21 interception, and
  `testOptions.unitTests.isIncludeAndroidResources = true` gives Robolectric the
  merged manifest/resources/assets.
- PNG dimensions are read from the IHDR chunk with `DataInputStream`;
  `BitmapFactory.decodeFile` trips Robolectric's `FileDescriptor` interceptor on
  JDK 21 module access.
- The PICO Spatial panel/scene hosts and their CompositionLocals
  (`DefaultWindowContainer` / `WindowContainer`, native `TabBar`, `Augment`,
  `Subwindow`, navigator / hand-haptic / audio locals) do not exist on the JVM.
  The tests therefore render the exact inner content trees: `TodayScreen`,
  `DecksScreen`, `StudyScreen` and the extracted `internal StatsBoardContent` /
  `StatusCapsuleContent`. `WordSpaceActions` now depends on the
  `WsHapticPort` / `WsCuePort` interfaces implemented by the real
  `SpatialHapticFeedback` / `SpatialAudioCuePlayer` and stubbed in tests.
- Long pages are framed at their real panel size through deterministic
  initial-scroll seams that default to the production first frame (`0`):
  `TodayScreen(initialScrollDp = 36.dp)`, `DecksScreen(initialScrollDp = 75.dp)`
  (forwarded to `TabScreenScaffold`'s `rememberScrollState(initial = …)`), and
  `StatsBoardContent(initialChartScrollDp = 56.dp)`. The offsets only choose
  the same scroll position a user could reach; no layout or content is changed.
- The study card's SPEC 7.4 anti-mis-tap grade lock (buttons unlock ~160ms
  after flip via a `LaunchedEffect` delay) is exposed as
  `StudyScreen(gradeReadyLockMs = WordSpaceTokens.GRADE_READY_LOCK_MS)`; the
  back-card test passes `0L`, so the PNG is the deterministic settled frame
  with all four grade buttons enabled in their brand colors instead of relying
  on Robolectric virtual-clock pumping of Compose coroutine delays.
- `WordSpaceCopy` (the 263-key bilingual copy table) is a Kotlin `interface`
  with the ZH/EN tables as anonymous implementations. It used to be a
  263-parameter data class whose constructor exceeds the HotSpot 255
  parameter-slot limit and failed with `ClassFormatError: Too many arguments in
  method signature`, which made any JVM test touching `controller.copy`
  impossible (Android ART/D8 is unaffected). The refactor preserves every key
  and string and lets the JVM screenshots render the real Chinese/English copy.

## Regenerate the marketing JPGs (optional)

The existing poster/detail JPGs are rebuilt with Pillow (the repository uses an
ephemeral uv environment):

```sh
uv run --no-project --with pillow python3 tools/make_store_assets.py
# or: python3 -m venv .venv && .venv/bin/pip install pillow && .venv/bin/python tools/make_store_assets.py
```

The `store/screens/real-*.png` renders are the source of truth for the real UI;
they can be composited into `poster-2560x1440.jpg` / `detail-*.jpg` layouts
(the sibling `lamp-letters-xr` `tools/make_poster.py` shows the
title-left / real-screen-right composition pattern).
