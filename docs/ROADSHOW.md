# 空间单词卡 WordSpace — 3 分钟路演套件

> 面向 PICO Space Program / Vibe Lab 路演的中文演示手册。所有功能描述均与当前仓库代码一致
> （提交 `main` 分支，2026-12-04）；文件引用为仓库相对路径，可直接在代码中核对。
> 本套件包含：(1) 0:00–3:00 分镜表；(2) 头显演示操作手册与输入兜底；(3) 官方评分项 → 代码证据映射；
> (4) 8 个评委问答（含局限的诚实回答）。
>
> 一句话定位：**在空间里，把单词真正记住**——一个零权限、全离线、Apache-2.0 开源的 PICO Spatial
> 背词应用，用完整 SM-2 学习闭环替代节奏小游戏。

---

## 1. 三分钟故事板（0:00–3:00）

| 时间 | 段落 | 现场操作 | 评委应看到 | 讲解要点（口播） |
| --- | --- | --- | --- | --- |
| 0:00–0:20 | **钩子** | 头显已停在「今日」页（`TodayScreen`），主窗口 1120×680dp 白瓷玻璃面；镜头/投屏给主窗口 | 「今日」标题、连续学习面板（真机为真实天数；彩排后通常是第 1 天，满 7 天样态见截图帧）、三个计数块（到期复习/今日新词/错词，数字为真机真实数据）、陶土色「继续学习」全宽 CTA、底部「准备就绪」胶囊 | 「背单词产品很多在做砍击小游戏。我们反过来：做一张会记住你记忆节奏的空间卡。这是一个已经装好、有 2100 张真实词卡的完整应用。」 |
| 0:20–0:50 | **问题与主张** | 切到「词库」Tab（前导原生 TabBar 第二项），展示三个内置词库行 | CET-4 核心词 1000、CET-6 核心词 800、日常高频 300，共 2100；每行真实进度与启用开关 | 「调研里同类付费应用的三个缺口：没有内置词库、没有间隔复习算法、节奏被玩法催赶。WordSpace 用三件事回答：真实词库、精确 SM-2、自定节奏的空间卡台；并且零权限、离线、开源。」 |
| 0:50–1:12 | **演示节拍 1：进入学习 + 发音** | 回到「今日」，点「继续学习」（或首启引导完成后自动进入）；第一张卡是 `cet4-core:0001` **state**；按键盘 `R` 或手柄点喇叭钮 | 760dp 宽玻璃卡正面：词库 chip「CET-4 核心词」、大词 **state**、音标 `/steit/`、喇叭按钮、提示「注视卡片高亮后捏合翻面，也可以点『显示答案』」；顶部进度 `0 / 20` | 「每张卡有单词、IPA 音标、词性、中文释义，发音走 Android 系统离线 TTS，不打包音频、不联网。」 |
| 1:12–1:42 | **演示节拍 2：空间翻面** | 注视卡片至高亮后捏合（或手柄射线点卡片/「显示答案」；键盘按 `Space`） | 卡片绕 Y 轴真实 3D 透视翻面（相机距离 1200dp、320ms、中段 0.982 脉冲），卡后两张队列背景卡形成纵深；背面出现 `state /steit/`、`n.`、「州；状态；情形」与四个评级按钮，按钮上有实时间隔预览（`<1分钟`/`<1分钟`/`10分钟`/`4天`） | 「翻面不是淡入淡出，是真实透视；翻面之前评级按钮不出现，节奏由学习者掌握。四个评级直接驱动 SM-2，按钮上就能看到下次间隔。」 |
| 1:42–2:08 | **演示节拍 3：评级推进 + 音标修正** | 翻面后停顿约 0.2 秒，点「良好」（键盘 `3`）；每轮 `Space`→等 0.2 秒→`3`，推进到第 4 张 **against** | 进度变为 `1 / 20`、`2 / 20`…；第 4 张卡音标显示 `/ə'geinst/`（中央元音 `ə` U+0259，不再是西里尔字母 `ә` U+04D9） | 「词库来自 ECDICT（MIT）。我们发现早期 TSV 混入了西里尔形似音标，于是在解析层加了纯 Kotlin 规范化器，2100 张卡全量守卫，源文件不动、用户导入同样生效。」 |
| 2:08–2:32 | **演示节拍 4：双窗口同步** | 点顶部电脑图标（或学习页顶栏统计钮）打开第二窗口；再按 `Esc`→点「结束并查看总结」 | 独立 520×720dp「实时学习看板」窗口 `wordspace_stats_board`：今日已评/新词/剩余、本轮四评级分布条、连续天数、近 7 天柱；主窗口总结页显示本次评级数、通过率、时长 | 「统计看板是 PICO Spatial 的第二个 WindowContainer，和主窗口共享同一个控制器与数据仓库，评级后数字即时同步——这是空间应用才有的多窗口学习台。」 |
| 2:32–2:50 | **演示节拍 5：生态与工程** | 主窗口切「统计」Tab 下滚到 126 格日历；切「设置」展示「数据与隐私」的导出入口；必要时点一次「导出学习数据（CSV）」展示系统创建文档面板后取消 | 近 18 周 × 7 天日历网格（真机按真实学习记录着色，彩排当天只有当日格有数据；满 126 格样态是截图测试夹具，见 `real-stats-calendar-zh.png`）；设置页「导出学习数据（CSV）」深色主按钮（下载图标）与「导出进度 JSON」；「关于」内开源许可/隐私/署名面板 | 「126 格学习日历、错词本状态机、CSV/Anki 导入预览、SAF 导出、中英双语、三档字号与无障碍热区；175 个 JVM 测试、19 帧真实 Compose 截图、spatial-lint strict 全绿。」 |
| 2:50–3:00 | **收尾（开源）** | 画面停在海报/今日页或 `store/poster-2560x1440.jpg`（投屏备用） | 宽海报：真实学习卡合成的白瓷玻璃主视觉 + 产品名 | 「WordSpace 代码 Apache-2.0 开源，词库遵循 ECDICT MIT，字体 Noto Sans SC OFL。没有权限、没有网络、没有账号。空间单词卡，把单词真正记住。谢谢。」 |

**时间控制**：每个节拍预留 5–10 秒缓冲；若现场超时，优先保留 1:12–2:32 的核心三连（翻面 → 评级 → 双窗口），
2:32 的工程快切可压缩为口播 + 一张截图（`store/screens/real-stats-calendar-zh.png`、
`store/screens/real-settings-export-zh.png`）。

---

## 2. 头显演示运行手册（按顺序操作）

### 2.1 演示前准备（彩排时完成，不上台操作）

1. 在 PICO Space Pro 上安装当前构建的 WordSpace（`app/build/outputs/apk/debug/app-debug.apk`
   或云端签名 release），确认应用列表出现「空间单词卡」。
2. 首次启动完成首启引导（重构后的实际三屏路径，顶行步骤点 + 中间滚动区 + 固定底部操作条）：
   第 1 屏「第一步 · 选择词库」默认已选中「CET-4 核心词」（陶土对勾徽标），三个词库卡带
   双语简介，直接点底部主钮「下一步」即可（也可点次钮「先导入我的词表」走导入闭环）；
   第 2 屏「第二步 · 每日新词」默认选中「20 个 · 推荐」，下方按 0.35 分钟/词动态估算显示
   「预计约 7 分钟」，点「下一步」；第 3 屏「第三步 · 开始学习」摘要卡列出当前词库与
   「每日新词上限：20 个/天」、四档评级完整说明与离线信任行，点「开始今日学习」。
   引导完成后应用会直接进入第一张卡 `state`（`StudyController.completeOnboarding`
   → `startTodaySession`）。
3. 彩排会产生真实学习记录；正式演示前建议在「设置 → 数据与隐私 → 清空全部数据」重置一次
   （确认对话框选「全部清空」），应用会原子重建并重新种子 2100 张内置卡、回到首启引导；
   再按第 2 步完成引导，使演示从干净的第一张卡开始。注意：连续天数与 126 格热力图的饱满
   样态需要多天真实记录，现场只展示真实数据与网格结构；饱满画面用 `store/screens/` 截图帧补充。
4. 进「设置」→「发音」点「测试发音」，确认系统 TTS 能读英文（离线引擎；若无声，检查头显系统
   文字转语音引擎与媒体音量）。
5. 「设置」中保持：语言「简体中文」、字号「标准（1.0×）」、「减少动效」**关闭**（以展示 320ms
   透视翻面动画；开启后翻面退化为 150ms 淡入）。
6. 彩排完整走一遍第 2.2 节；用蓝牙键盘配对头显作为兜底（PICO 设置 → 蓝牙 → 键盘）。
7. 投屏/录屏链路提前验证；笔记本打开仓库 `store/` 目录作为画面兜底（`poster-2560x1440.jpg` 与
   `store/screens/real-*.png` 是 JVM 渲染的真实界面帧，不是手绘 mock）。
8. （可选，丰富错词本画面）彩排时在学习会话里对同一张卡两次按「重来」（键 `1` 或红色按钮），
   使其进入错词本（规则：一张卡累计两次 AGAIN 自动入本，连续三次通过移出，见
   `core/Mistakes.kt`）；重置数据后该预置会消失，需在重置后重新彩排。

### 2.2 正式演示步骤（主路径：凝视 + 捏合 / 手柄射线）

> 应用内所有可点元素都是标准 Compose `clickable` / `WsButton`（`ui/components/UiKit.kt`），
> 在 PICO Spatial 宿主中由凝视高亮 + 捏合或手柄射线 + 扳机触发；提交动作带刻意触觉
> （`spatial/SpatialHapticFeedback.kt`：翻面 18ms 轻脉冲、评级 14ms、重来/清空 28ms 强脉冲），
> 且 hover/press 震动被显式关闭（`ZeroHoverBuzzHapticConfiguration`），不会有射线扫过的马达噪音。

| # | 头显上的操作（按顺序） | 评委应看到的画面 | 代码依据 |
| --- | --- | --- | --- |
| 1 | 应用库启动「空间单词卡」 | 主窗口 `MainPlanarWindow`（Manifest 元数据 1120×680dp）出现今日页；冷启动有短暂「加载中…」后进入 | `platform/WordSpaceApplication.kt`、`WordSpaceApp.kt`、`AndroidManifest.xml` |
| 2 | 今日页停留 2 秒，让投屏拍到连续天数面板与 CTA | streak 面板、新词/复习限额计数（真机为真实数据；`新词 12/20 · 复习 34/200` 是截图夹具的样例值）、「继续学习（剩余 N 张）」 | `ui/TodayScreen.kt`、`core/Stats.kt` |
| 3 | 用手柄射线指向「继续学习」CTA，扣扳机（或凝视后捏合） | 进入学习会话，顶部 `学习 0 / 20`、撤销（禁用态）、详情、统计窗、语言、「结束」 | `state/StudyController.kt#startTodaySession`、`ui/StudyScreen.kt` |
| 4 | 看第一张卡：**state** | 正面：CET-4 词库 chip、`state`、`/steit/`、喇叭钮、翻面提示 | `assets/decks/cet4-core.tsv` 第 1 行；`core/DeckParser.kt`、`core/BundledDecks` |
| 5 | 射线点喇叭钮（或键盘 `R`） | 系统 TTS 朗读 "state"；自动朗读默认开启时进卡也会读一次 | `speech/SpeechPlayer.kt`、`StudyController.speakCurrentWord` |
| 6 | 凝视卡片直到出现高亮，捏合（或射线点整张卡 / 底部「显示答案」） | 卡片 Y 轴透视翻面：320ms 动画、中段 0.982 脉冲；卡后两张空白玻璃背景卡（队列预览，不显示下一张文字） | `ui/StudyScreen.kt#StudyCardArea`、`ui/CardFlip.kt`、`ui/StudyCardStack.kt` |
| 7 | 看背面与评级行 | `state /steit/`、`n.`、「州；状态；情形」；四按钮：重来（红）/困难（琥珀）/良好（近黑主按钮）/简单（绿），各带间隔预览与键位角标 `1`–`4` | `ui/StudyScreen.kt#CardBack`、`core/Scheduler.kt` |
| 8 | 翻面后停顿约 0.2 秒，点「良好」（或按 `3`） | 评级提交：触觉 + 轻音效；卡片切到下一张 **might** `/mait/`，进度 `1 / 20`；被评卡按 SM-2 更新 EF/间隔/到期并落盘 | `StudyController.grade`、`core/StudyEngine.kt`、`core/Store.kt` |
| 9 | 重复「翻面 → 良好」3 次，到第 4 张 **against** | 音标显示 `/ə'geinst/`：`ə` 为 U+0259 正确 IPA；解析层已把源文件里的西里尔 `ә` U+04D9 规范化 | `core/IpaNormalizer.kt`（映射表 + 全词库测试） |
| 10 | 点顶部电脑图标（或学习页顶栏统计钮） | 系统打开第二个空间窗口 `wordspace_stats_board`（520×720dp 竖版看板）：今日三数、本轮评级分布、连续天数、近 7 天柱；与主窗口数字同源 | `WordSpaceRoot.kt#WordSpaceActions.openStatsBoard`、`WordSpaceApp.kt`、`ui/StatsBoardWindow.kt` |
| 11 | 点顶部「结束」→ 确认框点「结束并查看总结」 | 确认对话框（返回键/Esc 可关闭）；随后总结页：已评级数、新学/复习、重来、通过率、时长、连续天数、下一张到期 | `StudyController.requestEndSession/finishSession`、`ui/components/UiKit.kt#ConfirmOverlay` |
| 12 | 主窗口切到「统计」Tab，射线在页面内上下拖动滚动 | 连续天数、保持率、评级分布、近 7 天柱、未来 7 天预测、词库进度；滚到「近 18 周学习日历」126 格热力图与图例（格子按真实日志着色；演示当天主要看到当日格） | `ui/StatsScreen.kt`、`ui/components/StudyCalendarHeatmap.kt`、`core/Stats.kt` |
| 13 | 切「词库」Tab | 三个内置词库分组、启用开关、「学习中」徽标与真实进度；顶部「导入词表」CTA 与 CSV/TSV/Anki 提示 | `ui/DecksScreen.kt` |
| 14 | 切「设置」Tab，滚到「数据与隐私」 | 语言中英分段、发音、节奏、显示无障碍、数据与隐私面板；可见「导出学习数据（CSV）」深色主按钮（下载图标）与「导出进度 JSON」次按钮 | `ui/SettingsScreen.kt`、`i18n/WordSpaceStrings.kt` |
| 15 | （可选现场演示）点「导出学习数据（CSV）」 | 拉起系统 SAF「创建文档」面板（MIME `text/csv`，建议文件名 `wordspace-words-yyyyMMdd.csv`）；选位置保存后回到应用，底部胶囊显示「学习数据 CSV 已导出」。JSON 按钮同理（`wordspace-progress-yyyyMMdd.json`） | `platform/LaunchActivity.kt`（`CreateDocument` launcher）、`export/ExportService.kt`、`core/DataExport.kt` |
| 16 | 设置 →「关于」→「开源许可 · 隐私 · 署名」 | 应用内只读法律面板索引；可进入 Apache-2.0、ECDICT MIT、Noto OFL、隐私政策四份文本与 GitHub 源码入口 | `ui/LegalScreen.kt`（含 `LegalDocs` 注册表）、`app/src/main/assets/legal/` |
| 17 | 收尾回到今日页或展示仓库海报 | 投屏切到笔记本 `store/poster-2560x1440.jpg` 或 `store/detail-1.jpg` | `tools/make_store_assets.py` 产物 |

### 2.3 输入兜底（已在代码中确认的真实路径）

**首选失败场景：凝视 + 捏合不稳定（眼动/手势在现场光照或固件下不可用）。**

- **手柄路径（主兜底）**：PICO 手柄射线指向任意控件，扳机/捏合等价于 Compose 点击。
  本应用没有自定义手势拦截，所有动作都挂在标准 `clickable` / `WsButton(onClick=…)` 上，
  与凝视捏合走同一个回调；手柄的系统返回键（B/Y）经 Android 13+ `OnBackInvokedCallback`
  统一进入 `StudyController.handleBack()`（`platform/LaunchActivity.kt`），与屏幕返回、
  键盘 `Esc` 同一条优先级链：确认框 → 单词详情窗 → 导入向导 → 引导 → 总结/空态 → 会话结束确认
  → 子路由 → 非今日 Tab → 根（退出）。
- **蓝牙键盘路径（学习会话最稳兜底）**：`ui/StudyScreen.kt#Modifier.onStudyKeyEvent`
  在学习页根节点注册 `onPreviewKeyEvent`，卡片持有焦点锚点（切卡后自动 `requestFocus`），
  键位如下（仅响应 ACTION_DOWN 且忽略长按重复）：

  | 按键 | 行为 | 代码位置 |
  | --- | --- | --- |
  | `Space` | 翻面（与点卡片同一 `flipCard`，带捏合触觉） | `StudyScreen.kt` `KEYCODE_SPACE` |
  | `Enter` | 激活当前聚焦的卡片/按钮（卡片自身 `clickable(Role.Button)`；焦点在评级/CTA 上时激活对应按钮） | `clickableFlip` 与 PICO Button 默认焦点行为 |
  | `1` / `2` / `3` / `4` | 评级：重来 / 困难 / 良好 / 简单（须已翻面且过 160ms 解锁锁；`gradeReadyAtMs` 权威校验） | `KEYCODE_1..4` → `gradeKey` |
  | `R` | 重播当前单词 TTS | `KEYCODE_R` |
  | `Esc` | 统一返回：会话中弹出结束确认；确认框打开时 `Esc` 关闭确认框（确认请用 `Tab` 移到按钮后 `Enter`，或手柄点击） | `KEYCODE_ESCAPE` → `handleBack` |
  | `S` | 打开/关闭实时统计窗（会话外五个 Tab 页生效，兑现 SPEC 7.5 的 `S` 映射；仅响应首次按下、忽略长按重复） | `ScreenScaffold.kt` `TabScreenScaffold` `KEYCODE_S` |
  | `Tab` / `Enter` | 标准 Compose 焦点遍历与激活：设置分段、开关、导入词库名输入框（`TextField`）、确认按钮均可键盘操作；禁用图标钮已移出焦点环（`focusProperties { canFocus = false }`） | Compose 焦点系统；`ui/ImportScreen.kt`、`ui/components/UiKit.kt` |

  演示提示：键盘评级时 `Space` 后留约 0.2 秒再按 `1–4`（翻面后约 160ms 评级锁，
  「减少动效」开启时为 150ms）；若第一次评级被锁忽略，再按一次数字键即可。
- **完全无设备的降级**：使用仓库内已提交的真实 Compose JVM 渲染帧（`store/screens/real-*.png`，
  由 Roborazzi + Robolectric 渲染生产界面树与真实词库）与合成的 `store/detail-1..8.jpg`
  （detail-1..7 登记 Vibe Lab，detail-8 日历仅供路演）、
  `store/poster-2560x1440.jpg` 讲解；这些不是真机截图，问答中应如实说明（见 Q1/Q6）。
  学习闭环四个界面各有专用兜底帧：导入向导 PREVIEW 用 `real-import-preview-zh.png`
  （即 `store/detail-4.jpg` 主帧：真实 CSV 解析出的共 14 行 / 可导入 12 条 / 无效 1 /
  文件内重复 1 / 已有词库重复 1 与词库名）；错词本节拍用 `real-mistakes-zh.png`
  （规则文案、`3 张错词` 计数、`练习到期错词（3）` 主钮与 `练习全部错词（3）` 次钮、
  ask/need 错词行）；首启引导节拍用 `real-onboarding-zh.png`（重构后固定底栏首帧：应用名、
  新 tagline、2100 卡简介、`第一步 · 选择词库` 与默认选中的 CET-4 1000 / CET-6 800 /
  日常高频 300 三个内置词库行（含双语简介），底部「下一步 / 先导入我的词表」完整可见），
  英文首帧 `real-onboarding-en.png` 与第三步摘要帧 `real-onboarding-ready-zh.png`
  （四档评级说明 + 键位提示 + 离线行）同目录备查；
  会话总结节拍用 `real-study-summary-zh.png`（6 张 EASY 后的 `6 / 6`、六指标砖
  （已评 6 / 新词 6 / 复习 0、重来 0 / 通过率 100% / 0:01）、连续 1 天 · 4 天后到期、
  返回今日 / 查看统计两钮）。空间翻面钩子的无设备兜底用
  `real-study-card-flip-hero-zh.png`（0.26/46.8° 缓角英雄帧，单词可读且卡栈纵深同框）
  与合成的 `store/detail-7.jpg`（空间翻面主视觉 + 三条卖点）；更戏剧化的 0.38/68.4°
  原始钩子帧 `real-study-card-flip-zh.png` 可作备选。126 格日历节拍用
  `real-stats-calendar-zh.png` 与 `store/detail-8.jpg`。

---

## 3. 官方评分项 → 代码证据映射

评分口径（任务给定）：创新 25 / 界面视觉 15 / 交互体验 15（含多窗口）/ 功能设计 25 / 完成度 10 / 路演 10。

| 评分项（分值） | 评委关注点 | WordSpace 的具体实现与证据（文件 / 测试 / 物料） | 路演展示点 |
| --- | --- | --- | --- |
| **创新（25）** | 空间原生性、学习闭环差异化、技术亮点 | ① 以 SM-2 完整学习闭环替代节奏玩法：`core/StudyEngine.kt`、`core/Scheduler.kt`（EF 初值 2.5、下限 1.3，q=2/3/4/5）、`core/Queue.kt`（含 `QueueBuilder` 与 `SessionReadyQueue`：到期优先级桶 + 学习步重入）。② 真实 3D 空间卡台：`ui/StudyScreen.kt`（`FLIP_CAMERA_DISTANCE_DP=1200`、`FLIP_PULSE_AMPLITUDE=0.018`、320ms tween）、`ui/CardFlip.kt`、`ui/StudyCardStack.kt`（两张队列预览背景卡 0.96/0.92 缩放、10/20dp 位移、0.90/0.70 透明）。③ 双 WindowContainer 多窗口：`WordSpaceApp.kt`（主 1120×680 + `wordspace_stats_board` 520×720）、`ui/StatsBoardWindow.kt`、`data/AppContainer.kt`（单一仓库 + `StudyController.shared` 进程级状态）。④ 126 格学习日历：`ui/components/StudyCalendarHeatmap.kt`、`core/Stats.kt`、`core/Time.kt`（04:00 学习日分界）。⑤ 音标码点治理：`core/IpaNormalizer.kt` + 全词库守卫测试。⑥ 零权限离线开源：`AndroidManifest.xml`（无 `<uses-permission>`）、`PRIVACY.md`、`LICENSE`（Apache-2.0） | 节拍 1–4 全程；尤其翻面透视、卡栈纵深、第二看板即时同步、against 的 `/ə'geinst/` |
| **界面视觉（15）** | 美术完成度、品牌一致性、排版与材质 | 白瓷液态玻璃 v1 令牌体系：`tokens/WordSpaceTokens.kt`（暖纸 `#FFFDF8/#FAF8F3/#F4F1EA`、暖墨 `#23201A`、陶土 `#C05F3C/#A84E2E`、`wsGlassSurface` 反光边/暖阴影，全工程禁止黑色实描边）；统一 `WsButton/WsIconButton/WsPanel/MetaText/Badge`（`ui/components/UiKit.kt`）与自绘 `WsIcons.Globe/Close/Download`（`ui/components/WsIcons.kt`）；CJK 排版与长词降字号（`CardFront` heroSize 三档）；随仓 SIL-OFL Noto Sans SC 可变字体（`tools/fonts/`）；商店物料管线 `tools/make_store_assets.py` 把 19 帧真实 Compose 渲染合成海报/8 张详情图（detail-1..7 登记 Vibe Lab，detail-8 日历仅供 README/路演），精确像素与体积校验（`store/README.md`） | 投屏主窗口玻璃质感；收尾海报；`store/detail-1.jpg`（学习卡英雄帧）与 `store/detail-7.jpg`（空间翻面英雄帧） |
| **交互体验（15，含多窗口）** | 输入模态、反馈、无障碍、多窗口协作 | ① 多窗口：统计看板可移动/缩放/窗内关闭、反复开关状态恢复（`StatsBoardWindowContent`、`WordSpaceRoot` Subwindow/navigator 调用）。② 三输入路径：凝视+捏合设计（卡片 `Role.Button` + `contentDescription`、提示文案 `cardHintFlip`）、手柄射线标准点击 + 分级触觉/音效（`spatial/SpatialHapticFeedback.kt`、`spatial/SpatialAudioCuePlayer.kt`）、物理键盘全键位（`StudyScreen.onStudyKeyEvent`）。③ 人体工学：所有按钮 `wsHitTarget()` 最小 60dp；语义节点与 a11y 文案（`WordSpaceCopy.a11yCardFront/Back` 等）；三档字号经 `WordSpaceTextDensity` 的 `LocalDensity.fontScale` 全局生效；减少透明度（玻璃切实底）、减少动效（320ms→150ms 淡入）。④ 防误触：翻面后 160ms 评级锁、切卡重置翻面、导入提交幂等。⑤ 返回优先级统一（`StudyController.handleBack` + `LaunchActivity` OnBackInvoked） | 节拍 6–8 的翻面/评级手感与触觉；节拍 10 双窗口；2.3 键盘兜底现场可演示 |
| **功能设计（25）** | 功能完整度、数据闭环、导入导出、统计、本地化 | ① 2100 张三库真实卡片 + `index.json` 清单与稳定卡片 id（`assets/decks/`、`core/DeckParser.kt#BundledDecks`、`tools/build_decks.py` 行数校验进 CI）。② SRS 全链路：四评级、学习步等待倒计时、撤销快照、错词本状态机（`core/Mistakes.kt`）、会话总结。③ 统计：连续天数、累计卡片/评级、30 天保持率（样本 <20 提示）、评级分布堆叠条、近 7 天柱、18 周热力图、未来 7 天预测、词库进度（`core/Stats.kt` + `app/src/test/.../core/StatsTest.kt` 等）。④ 导入：RFC4180 子集解析、BOM/UTF-8/GBK 回退、Tab/逗号/分号/竖线自动检测、中英表头别名、Anki 指令/HTML 剥离、前 10 行预览、编码/分隔符手动重解析、去重与计数、≤5MB/≤20000 行（`core/DeckParser.kt`、`core/ImportPlanner.kt`、`import/ImportService.kt`）。⑤ 导出：9 列 CSV + 进度 JSON（`core/DataExport.kt`、`export/ExportService.kt`、SAF CreateDocument）。⑥ 双语全键表（`i18n/WordSpaceStrings.kt`，源码级键对齐测试 `i18n/WordSpaceStringsTest.kt`）。⑦ 法律面板四份随包文本 + 资产守卫（`ui/LegalScreen.kt`、`test/.../legal/LegalAssetsTest.kt`）。⑧ 持久化：`core/Store.kt` JSON 原子写 + `.bak`/损坏恢复/ schema 版本只读态、`data/SerializedSaveQueue.kt` 合并写、Application onStop 强制落盘 | 节拍 2、4、9、12–16；评委可在问答中要求看代码与测试 |
| **完成度（10）** | 可构建、可测试、质量门禁、物料齐全、诚实边界 | `./gradlew --offline testDebugUnitTest assembleDebug` 全绿：**175 个 JVM 测试 0 失败/0 错误/0 跳过**（25 个测试类 XML，含 19 个 Roborazzi 截图测试）；`:app:recordStoreScreens` 产出 `store/screens/real-*.png` 并断言 IHDR 尺寸；`tools/spatial-lint/cli.mjs --strict` 扫描 71 文件 **0 error / 0 warning**；`.github/workflows/ci.yml` 运行单测 + `assembleRelease` + lint + 词库行数（1000/800/300）检查；`vibelab_check.py` 结论 **PASS（0 FAIL）**；商店 icon/海报/8 张详情图尺寸体积全部过检（vibelab 清单登记 7 张）；README 与 `vibelab.yaml` 如实记录未完成的真机验收项 | 路演中可主动展示测试数与 CI；不夸大真机验证状态 |
| **路演（10）** | 叙事、演示稳定性、问答 | 本文件：3 分钟分镜（第 1 节）、逐步运行手册与输入兜底（第 2 节）、评分映射（本节）、8 问 8 答（第 4 节）；仓库 README 顶部与「构建与测试」节链接本文件；演示画面全部来自真实代码路径或真实界面渲染帧 | 演讲者按表走场；兜底路径提前彩排 |

---

## 4. 八个可能的评委问题与诚实回答

**Q1：这些截图/视频是真机录的吗？应用真的能在头显上跑吗？**
能跑：这是完整的 Kotlin + PICO Spatial SDK 6.3.4 工程，`assembleDebug`/`assembleRelease`
均可构建，175 个 JVM 测试全绿，CI 跑测试、release 构建和 spatial-lint。商店里的
`store/screens/real-*.png` 是 Roborazzi + Robolectric 在 JVM 上渲染的**真实 Compose 界面树**
（喂的是随包真实词库和生产控制器状态），不是手绘 mock；但它们不是 PICO Space Pro 真机截图。
真机凝视/捏合、SAF 与 30 分钟 soak 验收已在 README「真机验收状态」和 `docs/SPEC.md` 16.3
列为提交前人工任务，本次路演以手柄/键盘路径为主演示。

**Q2：2100 张词卡的数据从哪来？版权怎么处理？**
来自开源词典数据库 ECDICT（作者 skywind3000 / Linwei，MIT License）的 `ecdict.csv`，
由仓库自带 `tools/build_decks.py` 按考试标签（CET-4/CET-6）与词频筛选、清洗生成
CET-4 核心 1000、CET-6 核心 800、日常高频 300；MIT 许可证全文在 `third_party/ECDICT/LICENSE`，
每个 `assets/decks/index.json` 条目标注 `ECDICT (MIT)`。应用代码以 Apache-2.0 发布，
界面字体 Noto Sans SC 为 SIL OFL 1.1，四份法律文本在应用内「关于」面板可查。

**Q3：应用要联网吗？发音和数据怎么处理？**
刻意零权限、零网络：`AndroidManifest.xml` 没有任何 `<uses-permission>`，合并 APK 无 `INTERNET`
（只有 AndroidX 自动生成的组件权限），源码无网络请求/统计/登录。发音用 Android 系统离线
`TextToSpeech`（英文 `en-US`，语速 0.8/1.0/1.2 可调、可自动朗读），不随包音频；若设备没有
英文 TTS 引擎，界面会给出「系统语音不可用」状态提示而不是崩溃。学习数据只在应用私有目录
`filesDir/wordspace/wordspace.json`，tmp + fsync + 原子 rename + `.bak` 备份。

**Q4：间隔重复算法和 Anki 比怎么样？**
调度是精确实现的 SM-2：四评级 q=2/3/4/5 对应 EF 2.18/2.36/2.50/2.60，EF 下限 1.3；
新卡走 Anki 式 1 分钟/10 分钟学习步，毕业后按 1 天/4 天起步并随 EF 增长；有每日新词/复习
限额、学习步等待倒计时、撤销最近评级、错词本（两次 AGAIN 入本、连续三次通过移出）。
诚实的边界：它不是完整 Anki——没有 FSRS、没有自定义学习步长 UI、不支持 APKG 二进制与媒体
导入，六列手动映射/导入到已有词库/重复三策略也在 v1.0 裁剪清单里（README 路线图）。

**Q5：多窗口是怎么做的？两个窗口数据会不一致吗？**
用 PICO Spatial SDK 的两个 `WindowContainer`：主窗口 `MainPlanarWindow`（Manifest 元数据
1120×680dp Planar）承载五个 Tab、学习会话、引导与单词详情 Subwindow；第二个固定 id
`wordspace_stats_board`（520×720dp）是实时看板。两者共享进程级单例 `StudyController.shared`
和唯一 `AppContainer`（同一数据仓库、同一 IO 串行队列），Compose 状态变更驱动所有已组合窗口
重组，所以评级后看板的今日三数、四评级分布、7 天柱即时同步；看板可移动/缩放/窗内关闭，
反复开关不会泄漏或状态错乱（截图测试 `real-stats-board-zh.png` 渲染的就是该内容树）。

**Q6：凝视 + 捏合现在能用吗？为什么演示还准备键盘？**
界面按 Spatial 交互规范实现：卡片是带 `Role.Button` 和完整 `contentDescription` 的焦点目标，
正面有「注视卡片高亮后捏合翻面，也可以点『显示答案』」提示，提交动作接了 PICO 触觉端口（并关闭 hover/press
震动避免疲劳）；凝视高亮与捏合识别由 PICO 系统运行时提供，应用侧的点击/翻面逻辑与手柄、
键盘完全同入口。但眼动/手势的真机验收尚待在 Space Pro 上完成（README 如实标注，不虚标
eye_tracking/hand_tracking 特性，`vibelab.yaml` 的 features 只声明 `controller_support`）。
所以路演准备了已在代码中确认的手柄射线路径和蓝牙键盘全键位（Space/1–4/R/Esc）作为兜底。

**Q7：导入和导出支持什么格式？会不会要存储权限？**
导入走 SAF `ACTION_OPEN_DOCUMENT`：CSV/TSV/分号/竖线与 Anki 纯文本，自动检测 UTF-8/GBK
（BOM 优先、严格 UTF-8 失败回退 GBK）与分隔符，支持中英表头别名、引号内换行、`""` 转义、
Anki 指令与 HTML 剥离；预览前 10 行和格式/计数，可手动改编码/分隔符重解析，单文件 ≤5MB、
≤20000 行。导出走 SAF `ACTION_CREATE_DOCUMENT`：9 列 CSV
（word,phonetic,pos,meaning,deck,interval,ease,due,reviews，RFC4180 转义）和完整进度 JSON。
两条 SAF 路径都只获得用户所选单个 Uri 的授权，**不申请任何存储权限**，Manifest 权限数为零。

**Q8：测试和工程质量如何保证？有什么已知不足？**
核心调度/解析/规范化/序列化/统计都是不依赖 Android 的纯 Kotlin，配 175 个 JVM 测试
（含每个映射逐条断言、全 2100 卡无西里尔码点守卫、CSV 往返与转义、SM-2/错词/队列/日历等），
另有 19 个 Roborazzi + Robolectric 真实 Compose 截图测试并断言 PNG 尺寸（StoreScreenScreenshotTest 另含 1 个房间背景资源守卫）；vendored
spatial-lint strict 对 69 个文件 0 error/0 warning；CI 跑测试、release 构建、lint 与词库行数
校验；提交前 `vibelab_check.py` 0 FAIL。已知不足同样如实列出：缺真机 Instrumented/ soak 证据、
商店图是 JVM 渲染帧而非设备截图、release APK 由云端签名、内置 ECDICT 词库不含例句（未编造
例句）、无云同步与账号体系——这些都写在 README「真机验收状态」与路线图中。

---

## 5. 演示物料索引（仓库内路径）

- 本套件：`docs/ROADSHOW.md`
- 项目说明与中英功能清单：`README.md`
- 提交清单与审核测试路径：`vibelab.yaml`（`review_notes` 含 7 步审核员路径）
- 规格与真机验收计划：`docs/SPEC.md`（§16–17）、`docs/dev/SPATIAL_API_NOTES.md`
- 真实界面帧：`store/screens/real-today-zh.png`、`real-today-en.png`、`real-decks-zh.png`、
  `real-decks-top-zh.png`、`real-study-card-front-zh.png`、`real-study-card-back-zh.png`、
  `real-study-card-flip-zh.png`、`real-stats-board-zh.png`、`real-stats-calendar-zh.png`、
  `real-legal-index-zh.png`、`real-legal-apache-zh.png`、`real-settings-export-zh.png`、
  `real-import-preview-zh.png`（导入向导 PREVIEW，detail-4 主帧）、`real-mistakes-zh.png`
  （错词本 + 3 张到期错词种子）、`real-onboarding-zh.png`（首启选词第 0 步固定底栏新帧 +
  三个内置词库与双语简介）、`real-onboarding-en.png`（同帧英文）、
  `real-onboarding-ready-zh.png`（第三步 Ready 摘要 + 四档评级说明）、
  `real-study-summary-zh.png`（6 张 EASY 后的六指标总结）、
  `real-study-card-flip-hero-zh.png`（0.26/46.8° 缓角空间翻面英雄帧，detail-7 主帧；
  0.38/68.4° 的 `real-study-card-flip-zh.png` 仍是路演钩子原始帧）
- 营销位图：`store/poster-2560x1440.jpg`、`store/detail-1.jpg` … `detail-8.jpg`
  （detail-7 空间翻面英雄帧已登记为 vibelab 第 7 张详情图；detail-8 126 格日历仅供
  README/路演，不占 vibelab 七张名额）、
  `store/square-poster-1024.jpg`、`store/icon-1024.jpg`（再生方法见 `store/README.md`）
