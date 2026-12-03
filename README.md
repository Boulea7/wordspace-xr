# 空间单词卡 WordSpace

> 面向 PICO Space Pro（PICO OS 6 / Android 16 / Spatial SDK 6.3.4）的开源空间背词应用。
> 眼手输入（注视 + 捏合）为主，手柄与物理键盘为等价通道；默认简体中文，可实时切换 English。
> 包名 `io.github.boulea7.wordspace`，应用名「空间单词卡」。

**在空间里，把单词真正记住。** 内置可直接学习的真实词库、SM-2 间隔重复算法、双面空间卡片、
系统离线 TTS 发音、CSV/TSV/Anki 词表导入、统计页与独立的实时统计第二窗口。
全程离线、无登录、无网络权限、无广告、无数据收集。

---

## 为什么做 WordSpace

PICO 中国区商店里的同类付费应用「VR 单词斩」（买断 ¥59.9，约 10 个月停更）存在明显短板：
没有内置词库、必须手动导入且导入后可能无法游玩、没有复习算法（只有节奏砍击）、
题目闪过太快、需要手动导入音乐、眼手交互粗糙。

WordSpace 用一个真实的学习闭环逐条替代这些问题：

| 旧应用的问题 | WordSpace 的对策 |
| --- | --- |
| 无内置词库 | 随 APK 分发 3 个由 ECDICT 派生的词库共 **2100 张**字段完整的真实卡片（CET-4 1000 / CET-6 800 / 日常 300），首启选词后 30 秒内见到第一张卡 |
| 无复习算法 | 精确实现 SM-2 EF 公式（q=2/3/4/5 → EF 2.18/2.36/2.50/2.60，下限 1.3）+ Anki 式 1m/10m 学习步、毕业 1d/4d、每日新词/复习限额 |
| 判定迷、节奏被催 | 自定节奏：卡片不自动消失，翻面后才出四评级按钮，按钮上实时显示间隔预览 |
| 需手动导入音乐 | 发音用 Android 系统离线 TTS（`TextToSpeech`），零音频资源、零导入；语速 0.8/1.0/1.2× 可调 |
| 导入体验差 | SAF 选文件 → 后台解析 → 预览前 10 行与检测信息 → 一键新建词库；支持 CSV/TSV/分号/竖线与 Anki Notes in Plain Text、UTF-8/GBK 编码自动检测、表头中英别名映射、文件内去重 |
| 交互粗糙 | 原生 Spatial Compose + PICO 设计组件：注视高亮、捏合确认、60dp+ 热区、渐变反光边白色液体玻璃、提交时一次短触觉与轻音效 |
| 停更、闭源付费 | Apache-2.0 开源，数据为标准 JSON（`org.json` + 原子写 + `.bak`），可审计、可自行构建 |

## 功能一览

- **五个主窗口页面**（前导 TabBar 单一导航）：今日 / 词库 / 错词本 / 统计 / 设置。
- **首启引导**：欢迎 → 选择内置词库 → 每日新词量（10/20/30/50，默认 20）→ 直接进入第一张卡；可从引导直接导入自己的词表。
- **学习会话**：760×470dp 双面玻璃卡（单词 + IPA + 发音 / 中文释义 + 中英例句 + 发音），
  绕 Y 轴翻面（减少动效时改淡入），四评级（重来/困难/良好/简单）带实时间隔预览与无障碍语义；
  支持 `Space/Enter` 翻面、`1–4` 评级、`R` 重播、`Esc` 返回；撤销上一次评级；学习步等待倒计时；
  会话总结（评级数/新学/复习/重来/通过率/时长/连续天数/下一张到期）。
- **错词本**：一张卡累计两次「重来」自动入本，连续 3 次通过（困难/良好/简单）自动移出；
  支持练习到期错词 / 全部错词。
- **词库与卡片**：内置/导入分组、启用开关、设为当前词库、词库详情（搜索、卡片列表、重置进度、删除）、
  卡片详情（完整字段、SRS 状态、EF、间隔、到期、最近 10 条记录、单卡重置）。
- **导入向导**：`Intent.ACTION_OPEN_DOCUMENT`（`text/csv`、`text/tab-separated-values`、`text/plain`、`*/*`），
  `ContentResolver` 读取；单文件 ≤ 5 MB、≤ 20,000 行；解析在单线程 Executor 上进行、主线程回调；
  预览前 10 行、检测格式/编码/分隔符、总行数/可导入/无效/文件内重复/与已有词库重复计数；
  预览屏提供编码（自动/UTF-8/GBK）与分隔符（自动/Tab/逗号/分号/竖线）手动分段，切换后用新选项重新解析，
  零有效行 / 编码异常留在预览屏显示内联错误并就地调整（不跳错误屏）；
  词库名默认取文件名且可编辑；确认后新建 `imp-*` 词库并原子落盘（提交幂等，防连点产生重复词库）；取消即丢弃；
  权限/IO/超限均有清晰中文（及英文）错误提示。
  **v1.0 导入 MVP 裁剪（对照 SPEC 11）**：表头中英别名与按列位置的自动映射已实现并用于预览渲染，
  但 SPEC 11.4 的六列手动映射下拉、11.1/11.6 的「导入到已有词库」目标选择、11.6 的重复三策略
  （跳过 / 覆盖并保留 SRS / 全部导入）尚未提供；当前重复处理为文件内去重（保留第一条）+
  与已有词库同键仅计数提示，确认后一律写入新建词库。这些能力列入赛后路线图。
- **第二窗口（赛事多窗口要求）**：固定 id `wordspace_stats_board` 的 520×720 Planar 竖版
  「实时学习看板」`WindowContainer`，与主窗口共享同一 `StateFlow`/Compose 状态仓库，
  评级后今日数字、本轮进度、四评级分布、近 7 天柱即时刷新；可移动/缩放/关闭，反复开关不泄漏。
- **统计**：连续天数、今日/累计、近 30 天保持率（样本 <20 显示不足）、评级分布、
  近 7/30 天柱状、未来 7 天到期预测、近 18 周学习日历、词库进度。
- **双语与无障碍**：全部用户可见文案走 `WordSpaceCopy` 中英键表，切换即时重组生效；
  减少透明度（所有玻璃面切实底 + 浅发丝边）、三档字号（1.0/1.15/1.3，经 `LocalDensity.fontScale`）、
  减少动效、TTS 语速与自动发音开关；所有可点元素 ≥60dp 热区并带 `contentDescription`。
- **数据与稳定性**：`filesDir/wordspace/wordspace.json` 单文件，tmp+fsync+原子 rename、
  `.bak` 备份、损坏隔离与备份恢复、`schemaVersion` 迁移框架；Application `onStop` 强制落盘；
  TTS 为 applicationContext 级单例，不在 Activity `onDestroy` 反复 shutdown/重建（SPEC 16.1，进程退出由系统回收）；
  控制器只持有 Application Context，不泄漏 Activity；
  核心调度/错词/队列/统计/解析/存储/导入规划均为纯 Kotlin 并配 JVM 单测（当前 **98 个测试全绿**）。

## 截图 / Screenshots

截图将在 PICO Space Pro 真机验收后补充到 `docs/screenshots/`。本仓库**不包含任何伪造或占位图片**；
计划补充的画面包括：

- `docs/screenshots/zh-today.png` — 中文今日页（计数、主 CTA、完成态下一张到期 + 学新词）
- `docs/screenshots/zh-study-card-front.png` / `zh-study-card-back.png` — 双面学习卡与四评级
- `docs/screenshots/zh-import-preview.png` — 导入预览（前 10 行、检测信息、计数、词库名）
- `docs/screenshots/zh-mistakes.png` / `zh-stats.png` — 错词本与统计页
- `docs/screenshots/en-settings.png` — English 设置页（含实底/大字号降级）
- `docs/screenshots/stats-board-window.png` — 第二窗口实时看板与主窗口并排

## 构建与测试

环境：JDK 21（开发使用 Eclipse Temurin 21）、Android SDK 35（`compileSdk/minSdk/targetSdk = 35`）、
Gradle 8.13 wrapper、Kotlin 2.1.20、PICO Spatial SDK BOM 6.3.4；仅 `arm64-v8a`。

标准构建：

```sh
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

运行 JVM 单元测试（SM-2 表行、错词状态机、队列限额、解析器、存储恢复、导入规划、双语键对齐）：

```sh
./gradlew testDebugUnitTest
```

本开发机在离线 Gradle 缓存下使用的完整命令（缓存已含 AGP 8.13.2 / Kotlin 2.1.20 / PICO BOM 6.3.4 /
junit 4.13.2 / org.json，未新增任何缓存外依赖）：

```sh
cd /Users/ln/Developer/Personal/wordspace-xr
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleDebug testDebugUnitTest
```

静态门禁（PICO Spatial lint，strict）：

```sh
node /Users/ln/Developer/Personal/pico-space-pro-kit/tools/spatial-lint/cli.mjs --strict \
  /Users/ln/Developer/Personal/wordspace-xr
# 期望：PASS 0 errors, 0 warnings
```

安装到已授权的头显（本任务开发期间头显由用户使用，未执行任何设备命令）：

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

真机上需人工验收眼手注视/捏合、手柄射线/扳机、蓝牙键盘、TTS 离线语音与 30 分钟稳定性
（见 `docs/SPEC.md` 第 16–17 节的 soak 与验收清单）。

## 数据来源与许可

- **应用代码**：Apache License 2.0，见 [LICENSE](LICENSE)。
- **内置词库数据**：由开源词典数据库 [ECDICT](https://github.com/skywind3000/ECDICT)
  （作者 skywind3000 / Linwei，**MIT License**）的 `ecdict.csv` 经 `tools/build_decks.py`
  按考试标签与词频筛选、清洗生成 `app/src/main/assets/decks/*.tsv`。
  ECDICT 的 MIT 许可证全文保留在 [`third_party/ECDICT/LICENSE`](third_party/ECDICT/LICENSE)，
  来源、版本、SHA-256 与选取规则见 [`third_party/README.md`](third_party/README.md)；
  `assets/decks/index.json` 每个词库的 `source` 字段均标注 `ECDICT (MIT)`。
  词库数据的版权与许可归 ECDICT 作者所有，应用代码以 Apache-2.0 发布。
- 导入功能只读取用户通过系统文件选择器显式授予的文件，不申请存储权限。

## 隐私

WordSpace 完全离线：

- `app/src/main/AndroidManifest.xml` 不声明任何 `<uses-permission>`；合并后的 Manifest
  也没有 `INTERNET` 权限（已用构建产物核验）。
- 不包含网络请求、统计 SDK、登录或账号体系；TTS 使用系统引擎，发音数据由系统提供。
- 学习数据只写入应用私有目录 `filesDir/wordspace/`（卸载即删，`allowBackup="false"`），
  采用临时文件 + 原子 rename 与 `.bak` 备份；用户可在设置中「清空全部数据」。
- SAF 导入仅获得所选单个文件的临时读取授权。

## 路线图

当前 v1.0（PICO Space Program 参赛版）已交付完整学习闭环、导入、双窗口、双语与无障碍基线。
后续候选（不在当前版本承诺内）：

- APKG / Anki 牌组二进制与媒体导入、CSV/JSON 导出；
- 更多内置词库（考研/托福/雅思等）与词库内容市场之外的社区分享；
- 25 分钟长会话休息提示、更多无障碍与对比度降级；
- 可选的端侧数据备份/导出与多设备迁移（仍不做云账号）；
- 赛后基于错词本的低门槛复习小游戏皮肤（不替代 SM-2 调度）。

设计与交互的完整规格见 [`docs/SPEC.md`](docs/SPEC.md)，PICO Spatial SDK 6.3.4 落地笔记见
[`docs/dev/SPATIAL_API_NOTES.md`](docs/dev/SPATIAL_API_NOTES.md)。

---

# WordSpace (English)

WordSpace is an open-source (Apache-2.0) spatial vocabulary trainer for the **PICO Space Pro**
(PICO OS 6, Android 16, Spatial SDK 6.3.4). It is built around a real learning loop rather than a
rhythm mini-game: bundled word decks, new/review/mistake paths, an exact SM-2 scheduler with
Anki-style learning steps, two-sided spatial cards (word + IPA / Chinese meaning + example),
offline system TTS, CSV/TSV/Anki plain-text import with preview, statistics, and a second
live-stats spatial window. The UI defaults to Simplified Chinese and switches to English instantly.
Eye-gaze highlight plus pinch is the primary input; controllers and physical keyboards are
equivalent paths. Package id: `io.github.boulea7.wordspace`.

**Why:** the stale paid store app it replaces had no bundled lists, a broken manual import flow,
no spaced-repetition algorithm, and rough interaction. WordSpace ships 2100 real ECDICT-derived
cards (CET-4 1000, CET-6 800, daily 300), a tested SM-2 core (98 JVM unit tests), SAF-based import
with encoding/delimiter detection and a 10-row preview, and a shared-state stats board window that
updates on every grade.

**Build:** JDK 21 + Android SDK 35 + Gradle 8.13 wrapper:

```sh
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
node <pico-space-pro-kit>/tools/spatial-lint/cli.mjs --strict .
```

**Data & license:** application code is Apache-2.0 (see [LICENSE](LICENSE)). Bundled deck content
is derived from [ECDICT](https://github.com/skywind3000/ECDICT) (MIT; full text in
`third_party/ECDICT/LICENSE`, attribution in `third_party/README.md`).

**Privacy:** fully offline. The manifest declares no permissions and the merged manifest contains
no `INTERNET`; there is no network code, analytics, or login. All progress lives in the app-private
`filesDir/wordspace/wordspace.json` with atomic writes and a `.bak` backup; SAF import accesses
only the file the user picks.

Screenshots will be added from real-device verification under `docs/screenshots/`; no placeholder
images are shipped. See [`docs/SPEC.md`](docs/SPEC.md) for the full product and acceptance spec.
