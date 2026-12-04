# Store materials / 提交物料

This folder holds the PICO Vibe Lab / PICO Space Program marketing assets for
**空间单词卡 / WordSpace** (Kotlin + PICO Spatial SDK 6.3.4 Spatial Compose,
white liquid-glass v1 style).

- `icon-1024.jpg`, `poster-2560x1440.jpg`, `square-poster-1024.jpg` and
  `detail-1.jpg` … `detail-8.jpg` are the exact-spec marketing bitmaps produced
  by [`../tools/make_store_assets.py`](../tools/make_store_assets.py)
  (Pillow + the vendored SIL-OFL Noto Sans SC variable font in
  `../tools/fonts/`). Since the real-screen pipeline landed, the wide poster and
  all eight detail frames composite the `screens/real-*.png` Compose renders into
  the white liquid-glass title/frame layouts (the poster keeps the original
  left-title / right-interface copy and geometry); `square-poster-1024.jpg`
  carries the vector brand lockup and `icon-1024.jpg` is the same lockup as the
  1024² upload icon. `vibelab.yaml` registers exactly seven detail images
  (`detail-1.jpg` … `detail-7.jpg`, the rule cap is 7); `detail-8.jpg` (126-cell
  calendar) is built for this README and the roadshow kit only. The script still
  draws the small vector feature icons and glass chrome; it no longer draws mock UI.
- `screens/real-*.png` are **real Compose screens rendered on the JVM** by the
  Roborazzi + Robolectric screenshot tests added with this pipeline. They need
  no headset and no `adb`; they are the reproducible, committed real-UI source
  for every poster/detail frame. The composition mapping is:

  | Output | Real screen(s) used |
  | --- | --- |
  | `poster-2560x1440.jpg` | `real-study-card-front-zh.png` (flagship study card front — the densest real hero; the earlier Today-home hero read small and empty at poster scale) |
  | `square-poster-1024.jpg` | vector brand lockup (`render_icon`) |
  | `detail-1.jpg` | `real-study-card-front-zh.png` + original TTS/flip/grade rows |
  | `detail-2.jpg` | `real-onboarding-zh.png` (rebuilt fixed-layout step-0 frame at scroll 0: fixed StepDots/language top row, scrolling deck column with the default-selected CET-4 card + bilingual descriptions, fixed 下一步/先导入我的词表 bottom bar) + `real-study-card-front-zh.png` + `real-study-card-back-zh.png` (three steps: choose deck → learn/flip → grade); bottom caption `引导三步：选词库 → 定每日量 → 开始学习` |
  | `detail-3.jpg` | `real-today-zh.png` + `real-stats-board-zh.png` (two windows) |
  | `detail-4.jpg` | `real-import-preview-zh.png` (import wizard PREVIEW at the 460dp seam: detected file/format/encoding/delimiter, override chips, 共 14 行/可导入 12 条/跳过 2 条/无效 1 条 + duplicate notes, editable deck name `wordspace-import-demo`) + accurate import bullets; the former `real-decks-top-zh.png` import-entry frame stays as an evidence screen |
  | `detail-5.jpg` | `real-stats-board-zh.png` + stats feature bullets |
  | `detail-6.jpg` | `real-today-en.png` (complete English UI) + four trust tiles |
  | `detail-7.jpg` | `real-study-card-flip-hero-zh.png` (locked 0.26 / 46.8° gentle Y-axis hero: readable `state`/`steit` + two background stack cards) + three spatial selling cards (cardflip/stack/grades) + `真实 Compose 界面 JVM 渲染 · 非 mock` pill; registered as the 7th `vibelab.yaml` detail image |
  | `detail-8.jpg` | `real-stats-calendar-zh.png` (18-week × 7-day = 126-cell heatmap at the retuned 632dp seam) + four calendar bullets; README/roadshow only — deliberately outside the vibelab `detail_images` max of 7 |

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

Every main-window and stats-board capture is hosted over a real room photo
(`app/src/test/resources/store-backdrop/room.jpg`, 1920×1200 JPEG copied from
the glass design lab; test-source-set only, never packaged into the APK and no
network/permission change). `StoreScreenScreenshotTest.StoreRoomBackdrop()`
decodes it with `BitmapFactory` and crops it to the 1120×680 / 520×720 host;
if decoding or the classpath resource ever fails it falls back to the previous
warm gradient brush, so screenshot runs stay green. The photo gives the
86%-alpha warm glass window its light edge, reflection ring and translucent
color a real background to read against (P1-3). Per SPEC 13.4 the window
surface alone carries the reflection ring; the five inner-card types
(Today `CountTile`, Stats `StatTile`, `StatsBoardWindow.BoardNumber`,
`DecksScreen.DeckRow`, `MistakesScreen.MistakeRow`) use
`Modifier.wsFlatCard(hairline = true)` — `GlassSurface` fill plus a 1dp
`WordSpaceTokens.Hairline` border — so row/tile boundaries stay legible over
the photo without turning inner cards into second windows (P2-9). A
`storeBackdropAssetExists()` test guards the resource presence, size and JPEG
magic.

| File | Size (px) | Screen |
| --- | --- | --- |
| `screens/real-today-zh.png` | 2240×1360 | Today page, Chinese (36dp seam chosen for the taller CJK line metrics: the 88dp primary CTA keeps its full rounded corners and the `预计约 57 分钟` estimate stays clipped below the 428dp scroll viewport, so the frame ends on the CTA): pinned `今日` header with stats/language icon buttons; the 7-day streak panel (`连续学习 7 天`, active decks CET-4/CET-6/日常高频 300, progress bar, caps `新词 12/20 · 复习 34/200`, big `7`); three equal-height count tiles (49 到期复习 / 8 今日新词 / 3 错词 with red `到期 3`; the 34sp tile numbers and the streak `7` use `TextStyle(fontFeatureSettings = "tnum")` tabular figures per glass P2-10), the full-width `继续学习（剩余 57 张）` CTA; bottom status capsule `准备就绪` with the ghost globe + `English` language action |
| `screens/real-today-en.png` | 2240×1360 | Same Today page in English at a 20dp seam (the English column sits ~27.5dp higher above the CTA than Chinese at the same offset; the per-locale seam compensates so both paired frames share the same editing boundary — full `Resume (57 cards left)` CTA as the last visible element and the `About 20 min` estimate clipped in both languages): pinned `Today` header; `7-day streak` panel (`Active deck · CET-4 Core, CET-6 Core, Daily High-Frequency 300`, `New 12/20 · Reviews 34/200`); equal-height tiles `Due reviews 49` / `New words 8` / `Mistakes 3` (`3 due`) with tabular-nums big digits; capsule `Ready` with ghost globe + `中文` |
| `screens/real-decks-zh.png` | 2240×1360 | Decks/library page at the `DECKS_ALL_ROWS_SEAM_DP = 115dp` bottom seam (retuned from 75dp after the glass P2-5 `deckEnableHint` line grew the top block; calibrated from the rendered PNG with ~10px clearance at both folds): the new switch-vs-active-badge hint (`右侧开关决定哪些词库进入今日学习（可同时开多个）；点词库行进入详情，可把某个词库设为当前聚焦词库。`) is the first complete line at the top fold, followed by the `内置词库` title and all three bundled decks — CET-4 核心词 1000, CET-6 核心词 800, 日常高频 300 词 — with real `已学 x/total · 到期 n` progress (18/1000·18, 2/800·2, 38/300·29), the Clay terracotta `学习中` active badge (WsTone.ACCENT, ClayStrong surface + ClayInk text, 5.3:1) and brand-colored switches; the third row's full card bottom stays above the 428dp fold; bottom capsule `准备就绪` / ghost `English` |
| `screens/real-decks-top-zh.png` | 2240×1360 | Decks/library page at the named `DECKS_TOP_SEAM_DP = 0dp` top-story seam: the primary full-width `导入词表` (Import list) CTA with FolderPlus icon, the `支持 CSV、TSV、Anki 纯文本；自动识别编码与分隔符` hint, the new P2-5 `deckEnableHint` line distinguishing the multi-select today-queue switches from the single focused `学习中` badge, the `内置词库` section title, and the complete CET-4 row (Clay `学习中` badge + switch) and CET-6 row. After the hint reflow the 428dp fold lands in the clean gap between the CET-6 and 日常高频 rows, so the old defect — the third row reduced to a blank rounded strip at the fold — is gone; the third row's full title/card is carried by the 115dp all-rows frame. A positive top seam (the brief's 30–48dp starting range) was rendered and rejected: with the added hint the CTA-to-third-title span (~965px) exceeds the 856px viewport, so any offset that reveals the third title slices the import CTA at the top fold or the third card at the bottom fold; the 0dp top frame keeps every visible control uncut and the two decks frames divide the top-action story and the full-list story |
| `screens/real-study-card-front-zh.png` | 2240×1360 | Study session card front (the 760dp-max white glass card via the corrected widthIn/fillMaxWidth modifier order): the real CET-4 seed card `cet4-core:0001` (`state`, `/steit/`, `CET-4 核心词` chip, the self-drawn 1.9dp linear `WsIcons.Speaker` button replacing the heavy solid PICO `VolumeLoud` per glass P2-8, `注视卡片高亮后捏合翻面，也可以点「显示答案」` hint) with vertically centered content; top progress `0 / 20` with the disabled Undo (visible Ink3 glyph on its glass tile), outlined Info, stats/language/`结束` bar and the `显示答案` primary CTA |
| `screens/real-study-card-back-zh.png` | 2240×1360 | Same card flipped to the answer (`state /steit/`, `n.`) with the meaning `州；状态；情形` now laid out as three Clay-dot sense rows by the pure `splitMeaningSenses` (splits only on `；;`/CR/LF, never on 顿号; 28sp SemiBold, 1.5× line height, automatic 24sp downgrade for long meanings; the outer card scrolls so long senses never clip — glass P2-15), content vertically centered like the front; the four grade buttons in their settled enabled brand colors (重来 red surface / 困难 amber / 良好 near-black primary / 简单 green) and real interval previews (`<1分钟`, `<1分钟`, `10分钟`, `4天`) plus key badges `1`–`4`; top bar uses the outlined Info icon matching Undo/Computer/Globe/linear Speaker line icons. The bundled `state` card has no example sentence, so the back's example-speaker site (same `WsIcons.Speaker`) is not in this frame |
| `screens/real-stats-board-zh.png` | 1040×1440 | The second 520×720dp live stats board (chart column framed 56dp): title `实时学习看板`, date `12月4日`; numbers 今日已评 15 / 今日新词 20 / 剩余可学 7 (all big numbers use `fontFeatureSettings = "tnum"` tabular figures, glass P2-10); the 本轮评级 panel with progress `5 / 16`, the four-grade distribution bar (1:1:2:1 proportional segments) and the legend columns using the same proportional weights and 2dp gaps so each number/label column center coincides with its segment center (重来 1 / 困难 1 / 良好 2 / 简单 1); `连续天数 7` (also tabular); and the complete rounded 7-day rating bar chart with weekday labels 六日一二三四五 — the bar area carries a 1dp `WordSpaceTokens.Hairline` baseline and the last bar (周五, today) is highlighted in `ClayStrong` terracotta via `MiniBarChart(highlightIndex = lastIndex)` (glass P2-11); `关闭统计窗` button |
| `screens/real-settings-export-zh.png` | 2240×1360 | Settings page scrolled to the `数据与隐私` card at the 1116dp seam (`SETTINGS_EXPORT_SEAM_DP` in the test, recalibrated after the glass P2-14 / onboarding 问题 15 regroup): pinned `设置` title with stats/language icon buttons; the card now reads as two attributed groups — the import group carries the new `settingsImportHint` line (`支持 CSV、TSV 与 Anki 纯文本词表，自动识别编码和分隔符；导入的词库会出现在「词库」页。`) directly above the rimmed `导入词表` secondary button (1dp `RimHairline` warm hairline + `GlassSurface` fill); the export group carries the rewritten plain-language `exportHint` (`导出文件通过系统文件选择器保存到你指定的位置，无需存储权限。CSV 含单词、音标、词性、释义、词库、进度与到期时间；JSON 含完整卡片、复习日志与设置。`) directly above the dark primary `导出学习数据（CSV）` button with the self-drawn Download icon and the rimmed secondary `导出进度 JSON` button with the same icon. The previous hint that exposed the nine raw CSV column names (`word, phonetic, pos, meaning, deck, interval, ease, due, reviews`) no longer appears in the UI; the nine-column contract is still enforced by `app/src/test/.../core/DataExportTest.kt` and documented in `vibelab.yaml`. The added import line makes the card ~418dp tall against the 428dp scroll viewport, so this one dense card uses `WsPanel(contentPadding = WordSpaceTokens.Space12)` plus 20sp hint line heights (the default 20dp panel padding and 16dp child gaps are unchanged for every other panel); the whole card including both rounded edges is inside the viewport with ~5dp clearance, the separate `数据管理` card (`重新查看首次引导` / `清空全部数据`) stays below the fold, and the bottom status capsule (`准备就绪` / ghost `English`) does not overlap. This frame guards the SAF export entry added with `core.DataExport`; it is an extra evidence frame and is not composited into the poster/detail JPGs (it is not in `tools/make_store_assets.py` `SCREEN_FILES`) |
| `screens/real-import-preview-zh.png` | 2240×1360 | Import wizard PREVIEW frame used by `detail-4.jpg` (test seam `IMPORT_PREVIEW_SEAM_DP = 460dp`, tuned so the 428dp SubRoute scroll viewport ends in the gap after the deck-name card): pinned back + `导入词表` header; the count panel driven by a deterministic UTF-8 CSV fixture (`wordspace-import-demo.csv`, header `word,phonetic,pos,meaning,example`, parsed by the production `DeckParser`/`ImportPlanner`) shows `共 14 行` / `可导入 12 条` / `跳过 2 条` / `无效 1 条` (red `1`), `文件内重复 1 条（仅保留第一条）` and `与已有词库重复 1 个（仍会导入到新词库）` — the single existing duplicate is the bundled `state` row and `lantern` is the in-file repeat; the `词库名称` field shows `wordspace-import-demo`. The same PREVIEW state at scroll 0 also carries the detected rows (`wordspace-import-demo.csv` / `表格（CSV/TSV）` / `UTF-8` / `逗号 ,`) and the encoding (`自动`/`UTF-8`/`GBK`) + delimiter (`自动`/`Tab`/`,`/`;`/`\|`) override chips |
| `screens/real-mistakes-zh.png` | 2240×1360 | Mistake book frame (`MISTAKES_SEAM_DP = 12dp`, a small seam that clears the second row's bottom corner at the 428dp fold): pinned `错词本` header with stats/language icon buttons and the bottom status capsule `准备就绪` + ghost globe `English`; the rule line (`规则：一张卡累计被评「重来」2 次进入错词本；进入后连续 3 次评为困难/良好/简单即移出。`), `3 张错词` count, the dark primary `练习到期错词（3）` and rimmed secondary `练习全部错词（3）`; two complete `MistakeRow` cards — `ask` (`ɑ:sk · 问；要求；邀请`, `日常高频 300 词`) and `need` (`ni:d · 需要；必须；缺乏`, `日常高频 300 词`) — with the third seeded due card `too` just below the fold. `StoreScreenFixtures.todayController` seeds exactly three due mistake cards (daily-300 rows 121–123 with `inMistakeBook=true`, `againCount=2`, due 30 minutes before the pinned clock) |
| `screens/real-legal-index-zh.png` | 2240×1360 | In-app legal panel index (`LegalDocs.INDEX`, no seam): pinned back + `开源许可与法律信息` header; the WsPanel now lists the four documents as left-aligned navigation rows (`LegalIndexRow`, 72dp min height, whole-row `clickable(role=Role.Button)` with the repo's `spatialHoverEffect`): `Apache License 2.0 · 应用代码`, `ECDICT 词库数据 · MIT`, `Noto Sans SC 字体 · SIL OFL 1.1`, `隐私政策` in 17sp SemiBold `TextPrimary` with a 22dp muted `ArrowRight` chevron at the right and 1dp `WordSpaceTokens.Hairline` separators between rows (no divider after the last); the dark full-width `在 GitHub 查看源代码` primary button stays below the panel. This replaces the old four centered SECONDARY buttons (glass review P2-6: list navigation language + 60dp+ hit target + spatial-lint clean) |
| `screens/real-legal-apache-zh.png` | 2240×1360 | Apache-2.0 document frame (`LegalDocs.APACHE` with `FileLegalTextLoader` reading `assets/legal/apache-2.0.txt`, `LEGAL_APACHE_SEAM_DP = 0dp` after geometry calibration): the raw ~77-column hard-wrapped asset is passed through `LegalTextReflow.reflow` (paragraph blocks split on blank lines, each block's trimmed lines joined with single spaces, blank paragraph gaps preserved) and rendered in a centered `widthIn(max = 680.dp)` reading column at `MetaSize` 15sp with `lineHeight = 24.sp` and `TextSecondary`; the frame shows the merged `Apache License Version 2.0, January 2004 http://www.apache.org/licenses/` block, the `TERMS AND CONDITIONS…` heading, `1. Definitions.` and the complete `License` / `Licensor` / `Legal Entity` definition paragraphs — the scroll fold lands in the paragraph gap after `ownership of such entity.` with no half-cut glyph (glass P1-2; the pre-reflow seam-0 frame sliced the same paragraph's last line). `legal/privacy.md` is rendered raw (Markdown rendering is a separate follow-up). The ECDICT/Noto `.txt` docs use the same reflow path; the legal frames are evidence screens indexed in `docs/ROADSHOW.md` and are not composited into the poster/detail JPGs |
| `screens/real-onboarding-zh.png` | 2240×1360 | First-run onboarding step 0 / deck-pick frame after the fixed-layout rebuild (`OnboardingScreen(..., initialScrollDp = 0.dp)`; the root is a fixed top row + weight(1f) middle scroll column + fixed bottom action bar, root horizontal padding `Space40` only because the host already supplies 24dp inner padding): fixed top row shows the three StepDots with `第一步 · 选择词库` highlighted and the top-right `English` language button (the duplicate capsule language action is hidden while `onboardingVisible`); the middle column shows centered app name `空间单词卡`, the retained tagline `在空间里，把单词真正记住`, the new 2,100-card intro (`2100 张词卡已经随应用装好——四级核心 1000 张、六级核心 800 张、日常高频 300 张。不用注册账号，应用不联网；你的学习记录只存在这台头显里。`), the step title and the three bundled deck cards — `CET-4 核心词` is default-selected via the fixture mirroring `StudyController.load` (Clay check badge + 1.5dp EdgeLight), each card carries `1000 张卡片 · 内置词库` plus the new bilingual description (`四级高频核心，适合从零打基础` etc. from `index.json` `desc_zh`), and the new deck hint; the fixed bottom bar renders the full-width primary `下一步` (shared with step 2, renamed from the ambiguous `开始`) and secondary `先导入我的词表` stacked vertically, so the main CTA is fully visible on the 1120×680dp first frame at scroll 0. This frame is the `detail-2.jpg` first shot |
| `screens/real-onboarding-en.png` | 2240×1360 | Same rebuilt step-0 frame in English (`onboardingController(AppLanguage.EN)`): tagline `Words that stick — in your own spatial study room.`, the 2,100-card English intro, the deck hint with the default CET-4 selection narrative and the English `desc_en` lines (`High-frequency CET-4 words, ideal for building a foundation` …); the fixed bottom bar shows `Continue` (primary) and `Import my own list first` (secondary) complete with no truncation; long English sentences wrap inside the middle column |
| `screens/real-onboarding-ready-zh.png` | 2240×1360 | Onboarding step 2 / Ready frame (`onboardingController(ZH)` advanced with two production `onboardingNext()` calls; middle-column seam `ONBOARDING_READY_SEAM_DP = 210dp` so the whole summary card clears the scroll fold while the fixed top/bottom bars stay put): the summary card lists `当前词库：CET-4 核心词` and the new `每日新词上限：20 个/天` via `labelValue(newLimit, limitUnit(...))`, the rewritten flip hint `注视卡片高亮后捏合翻面，也可以点「显示答案」`, the full four-grade explanation `obReadyBody` (Again 1 / Hard 2 / Good 3 / Easy 4 with the 1-minute / soon / 10-minute / 4-day timing and the two-Again-to-Mistake-book / three-consecutive-passes exit rule, 17sp with 26sp line height), the new key hints `键盘快捷键：空格翻面 · 1–4 评级 · R 重播 · Esc 返回`, and the centered muted trust line `全程离线 · 无登录 · 无广告 · 开源（Apache-2.0）`; the fixed bottom bar is the equal-width `上一步` + `开始今日学习` Row |
| `screens/real-study-summary-zh.png` | 2240×1360 | Session summary frame from `StoreScreenFixtures.summaryController`: six NEW cards (`sum-1..6`, focus/memory/review/habit/learn/recall) driven through the production `startNewWordsSession()` → six `flipCard()` + injected-clock +200ms + `grade(Grade.EASY)` cycles until the queue drains; pinned study top bar reads `学习` with `6 / 6` and a full progress bar plus Undo/Info/stats/language/`结束`; the centered glass summary card `本次学习总结` has six metric tiles — `6 评级卡片` / `6 新学单词` / `0 复习卡片`, `0 重来次数` (red) / `100% 通过比例` (green) / `0:01 学习时长`; the line `连续学习 1 天 · 下一张到期：4 天后`; and exactly two buttons `返回今日` (dark primary) / `查看统计` (rimmed secondary) because `summary.mistakeCount == 0` (no third practice-mistakes button) |
| `screens/real-study-card-flip-hero-zh.png` | 2240×1360 | Flagship spatial hero composited into `detail-7.jpg` (`FLIP_HERO_PROGRESS = 0.26f` → outer Y rotation 46.8°, locked after comparing 0.24/0.26 within the prescribed 0.22–0.26 tuning range): the real CET-4 seed card `state` (`/steit/`, `CET-4 核心词` chip, the linear `WsIcons.Speaker`, `注视卡片高亮后捏合翻面，也可以点「显示答案」` hint) stays large and readable under the gentle perspective, while the two blank glass queue background cards show stack depth behind the main card; the pinned study top bar (`学习 0 / 20`, Undo/Info/stats/language/`结束`) and the full-width dark `显示答案` CTA are complete. The stronger 0.38 / 68.4° mid-flip frame `real-study-card-flip-zh.png` (`FLIP_PERSPECTIVE_PROGRESS`) remains the ROADSHOW hook original: at 68.4° the word is perspective-compressed into a narrow glyph and it is deliberately not used as the store hero or a `SCREEN_FILES` role |
| `screens/real-stats-calendar-zh.png` | 2240×1360 | Stats-page 18-week heatmap composited into `detail-8.jpg` (`CALENDAR_SEAM_DP` retuned 670 → 632 after the detail-8 visual QA: the 670 seam left the following `未来 7 天到期预测` panel's title clipped at the 428dp scroll fold and visible as a sliver inside the composite): pinned `统计` header with stats/language icons; the `近 18 周学习日历` panel with month labels (8月–11月), the 18×7 = 126 cells produced by `calendarController`'s deterministic 126-day `StudyEngine` history (all five color levels present): zero-count cells and the legend's first swatch use the deepened warm-gray `WordSpaceTokens.HeatEmpty = #E2DCD0` (glass P2-12, more distinguishable than the old `ChartTrack #E6E1D8`), while buckets 1–4 are terracotta alpha scales; weekday labels 一/三/五 and the `少` → `多` five-swatch legend; the calendar card's bottom rounded edge sits ~20px above the fold and the forecast panel stays below it |

> **Frame scope.** These PNGs render the exact inner Compose content trees of the Spatial windows at the fixed panel sizes above. The native leading 5-item `TabBar` (今日/词库/错词/统计/设置) and the Spatial `Augment` host that positions the bottom capsule are provided by the PICO Spatial host and are not part of the JVM tree; the Today/Decks frames do render the extracted `StatusCapsuleContent` as a bottom overlay. The two study frames omit the capsule because the production capsule hides its language action during a session (the status capsule itself remains hosted). Store submission notes should describe these as inner content frames of the real headset UI.

The sample state is built by `StoreScreenFixtures` from the shipped
`app/src/main/assets/decks/index.json` + `cet4-core.tsv` / `cet6-core.tsv` /
`daily-300.tsv` through the production `BundledDecks` / `DeckParser` path
(2100 real cards), plus review history and a scripted live session driven by
the production `StudyEngine` and `StudyController` (no Android container, so
persistence is a safe no-op). Action callbacks are empty lambdas; the Spatial
haptic/audio ports are no-op implementations. The fixture clock is pinned to
`2026-12-04 09:00` (local) and injected into every controller via a test
`Clock`, with scripted history dates derived from the same fixed day, so the
rendered counts and pixels are reproducible across re-runs and times of day
(the earlier wall-clock fixture drifted the Today `到期复习` count 49→54 on an
afternoon re-record once the scripted 10:30 history cards came due).

Each screenshot test builds its **own independent scripted controller**
(`todayController` for the Today/Decks frames, `studyController` for the card
frames, `statsBoardController` for the board), so numbers are illustrative
sample states and are not expected to agree across frames (e.g. the Today
frame's `新词 12/20 · 复习 34/200` caps and the board frame's `今日已评 15 /
今日新词 20 / 剩余可学 7` come from different fixtures). In the real app the
stats board is the second window of the same `StudyController.shared` and
always shows the Today page's live numbers; the independent fixtures only let
each store frame present a complete, rich scenario deterministically.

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
  `TodayScreen(initialScrollDp = 36.dp)` for Chinese and `20.dp` for English
  (the per-locale seam compensates the ~27.5dp CJK line-metric accumulation so
  the paired frames share the full-CTA / estimate-clipped boundary),
  `DecksScreen(initialScrollDp = DECKS_ALL_ROWS_SEAM_DP = 115.dp)` for the
  all-three-rows overview (retuned from 75dp after the P2-5 `deckEnableHint`
  line) and `DecksScreen(initialScrollDp = DECKS_TOP_SEAM_DP = 0.dp)` for the
  top import-CTA/enable-hint frame (a positive seam cannot reveal the third row
  without slicing the CTA or a card in the 428dp viewport; see the table row),
  and `StatsBoardContent(initialChartScrollDp = 56.dp)`. The rebuilt
  `OnboardingScreen` keeps its seam on the **middle scroll column only** (the
  fixed top StepDots/language row and fixed bottom CTA bar never move); the
  step-0 frames use `0.dp` and the Ready frame uses `ONBOARDING_READY_SEAM_DP =
  210.dp` so the whole summary card (including `obReadyBody` and the offline
  helper) clears the fold. `LegalScreen`'s Apache frame uses
  `LEGAL_APACHE_SEAM_DP = 0.dp`: after `LegalTextReflow` merges the asset's
  hard wraps and the text is set in a centered 680dp / 24sp reading column, the
  first frame's fold already falls in a paragraph gap; a 120dp candidate was
  rejected because it scrolled the title block away. The offsets only choose
  the same scroll position a user could reach; no layout or content is changed.
- The study card's SPEC 7.4 anti-mis-tap grade lock (buttons unlock ~160ms
  after flip via a `LaunchedEffect` delay) is exposed as
  `StudyScreen(gradeReadyLockMs = WordSpaceTokens.GRADE_READY_LOCK_MS)`; the
  back-card test passes `0L`, so the PNG is the deterministic settled frame
  with all four grade buttons enabled in their brand colors instead of relying
  on Robolectric virtual-clock pumping of Compose coroutine delays.
- `WordSpaceCopy` (the 286-key bilingual copy table) is a Kotlin `interface`
  with the ZH/EN tables as anonymous implementations. It used to be a
  263-parameter data class whose constructor exceeds the HotSpot 255
  parameter-slot limit and failed with `ClassFormatError: Too many arguments in
  method signature`, which made any JVM test touching `controller.copy`
  impossible (Android ART/D8 is unaffected). The refactor preserves every key
  and string and lets the JVM screenshots render the real Chinese/English copy.

## Regenerate the marketing JPGs

The poster/detail JPGs are rebuilt with Pillow (the repository uses an
ephemeral uv environment). Run the screenshot task first if the
`store/screens/real-*.png` renders are not current, then run the composition
pipeline:

```sh
# 1) Real Compose screens (offline once dependencies are cached):
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline :app:recordStoreScreens

# 2) Composite the store JPGs:
uv run --no-project --with pillow python3 tools/make_store_assets.py
# or: python3 -m venv .venv && .venv/bin/pip install pillow && .venv/bin/python tools/make_store_assets.py
# or any Python with Pillow, e.g. the lamp-letters pilot venv:
#   /tmp/lamp-assets-venv/bin/python -I tools/make_store_assets.py
```

`tools/make_store_assets.py` loads exactly the roles in its `SCREEN_FILES`
map — fifteen `store/screens/real-*.png` roles after the closed-loop,
spatial-hero and onboarding-rebuild passes (`today_zh`, `today_en`, `decks_all`,
`decks_top`, `card_front`, `card_back`, `stats_board`, `import_preview`,
`mistakes`, `onboarding`, `onboarding_en`, `onboarding_ready`, `summary`,
`card_flip_hero`, `stats_calendar`) — directly
(override the directory with `--screens-dir`) and verifies every output's exact
pixel size, JPEG format and byte limit. The other committed evidence frames
(`real-study-card-flip-zh.png` at 0.38/68.4°, the legal-index/apache and
settings-export frames) are rendered by the same screenshot test class and
indexed in `docs/ROADSHOW.md`, but are not composited into the poster/detail
JPGs. The composition pattern mirrors the sibling pilot
`../lamp-letters-xr/tools/make_poster.py`
(title-left / real-screen-right glass frame). If a future PICO Space Pro
headset capture replaces one of the JVM renders, drop it into
`store/screens/` under the same role name (or point `--screens-dir` at a
capture folder) and rerun the script; no layout code change is needed as long
as the landscape frames stay 2240×1360 and the board stays 1040×1440.

## Store-image polish rules (2026-12-04)

The composition script follows the white liquid-glass v1 rules in
`~/Developer/Personal/pico-design-lab/glass/v1/README.md` and the review
findings from the first real-screen pass:

- **No black/dark-gray solid strokes.** Glass card edges are a semi-transparent
  white highlight rim plus a very light warm alpha hairline
  (`rgba(94,82,64,~.13)`, `paint_glass_rims`); screenshot frames use a white
  outer rim plus a white inner specular line (`paint_screen_rims`) so the edge
  stays light even where the real screen carries a dark CTA; the detail header
  rule is a faded warm hairline (`paint_hairline`). All such strokes are drawn
  on a separate RGBA layer and `alpha_composite`d: drawing an RGBA outline
  directly with `ImageDraw` writes the raw RGB and the final `convert("RGB")`
  drops alpha, which is exactly how the intended hairline became an opaque
  dark-gray line sampled at RGB(91,83,72). Soft warm shadows are painted the
  same layer way.
- **Word-aware CJK wrapping.** `wrap_cjk` segments CJK runs with forward
  maximum matching against `CJK_WORDS` (common words plus every domain term in
  the copy), so breaks never split a common two-character word (the old
  per-character greedy wrap produced 日常高/频 and 自/动 in detail-2).
- **Card content is vertically centered** in the fixed-height detail-1 feature
  cards and detail-2 step cards (the old fixed offsets left ~95–100px blank at
  the bottom).
- **Badge contrast.** White text on the clay contest badge / step numbers /
  icon seal uses the deepened gradient `CLAY_BADGE_TOP (181,87,53)` →
  `CLAY_STRONG (168,78,46)` (≥4.8:1 for white after JPEG); solid clay
  white-text pills use `CLAY_DEEP (176,82,48)` (~5.1:1). The base
  `CLAY #C05F3C` is kept for large display wordmarks and accents.
