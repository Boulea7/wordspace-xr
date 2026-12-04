# 空间单词卡 WordSpace — 产品与交互规格（SPEC）

> 版本：v1.0（2026-12-04）
> 状态：实现基线。本文是 WordSpace 唯一的产品、交互、数据与验收依据；代码实现与本文冲突时，先改本文再改代码。
> 目标平台：PICO Space Pro（B3110 / PICO OS 6 / Android 16），PICO Spatial SDK 6.3.4（Kotlin Spatial Compose），眼手输入（注视 + 捏合）为主，手柄与物理键盘为等价通道。
> 包名：`io.github.boulea7.wordspace`；应用名（桌面标签）：**空间单词卡**；开源许可：Apache-2.0；仓库：`https://github.com/Boulea7/wordspace-xr`。
> 参赛节点：PICO Space Program 中国区提交截止 **2026-12-19 09:00（UTC+8）**。本规格的 MVP 范围按 15 天可交付划定。
> 模板基线：当前仓库是 Spatial Compose  starter（包名 `com.example.spacepro`），已验证 `SpatialTokens`、`TabBar`、`Augment`、`Subwindow`、独立 `WindowContainer`、触觉/音效、`OnBackInvokedCallback` 与持久化模式。WordSpace 在其上替换业务，不重造空间壳。

---

## 1. 产品定义

### 1.1 一句话

空间单词卡是一个**离线可用、带真实间隔重复算法的空间背词应用**：内置可直接学习的词库，提供新词 / 到期复习 / 错词本三条学习路径，双面空间卡片承载单词、音标、中文释义与例句，系统 TTS 离线发音，支持 CSV/TSV/Anki 纯文本词表导入，主窗口学习、第二窗口实时统计。

### 1.2 它替换什么

对标 PICO 中国区商店的「VR 单词斩」（清辉软件工作室，买断 ¥59.9，41 个评分 78%，最后更新 2025-02-23，约 10 个月停更）。调研（`pico-space-pro-kit-claude/docs/research/claude-sweep/pico-store-clones.md` 候选 2）记录的用户差评与我们的逐条对策：

| VR 单词斩的问题（商店评论归纳） | WordSpace 的硬性对策 |
| --- | --- |
| 无内置词库，必须手动导入，导入后也可能玩不了 | 首次启动即有 3 个内置词库、520 张字段完整的真实卡片，选完词库 30 秒内开始第一张 |
| 无复习算法，只有节奏砍击 | SM-2 内核 + Anki 式学习步（1m/10m）、毕业间隔 1d/4d、EF 调度、ReviewLog 全量记录 |
| 题目闪过太快、选项没看完就判错、判定迷 | 自定节奏：卡片不自动消失，翻面后才出评级按钮，间隔预览写在按钮上；无时间压力 |
| 需手动导入音乐、曲库少 | 不做音乐导入；发音用 Android 系统离线 TTS，零音频资源、零导入 |
| 光剑砍中常 miss、交互粗糙 | 眼手原生交互：注视高亮 + 捏合确认，60dp+ 热区，所有操作有按钮与键盘等价路径 |
| 停更、换头显后旧系统无法运行 | 面向 PICO OS 6 / Android 16 / Spatial SDK 6.3.4 原生 Kotlin；Apache-2.0 开源，数据为标准 JSON |
| ¥59.9 付费且口碑停滞 | 完全免费开源，无登录、无内购、无网络权限、无广告、无数据收集 |

节奏砍击小游戏**不进入 MVP**。学习闭环本身就是产品；若赛后做小游戏，只能作为错词的低门槛复习皮肤，不得替代调度。

### 1.3 设计基调

- 白色 / 柔白「液体玻璃」：对齐 visionOS HIG 与 `avp-design-porting.md` 的 WhiteGlass 规范，同时直接复用模板 `SpatialTokens` 的 Cloud Crystal 暖白体系与 1dp 渐变反光边。
- 像 Apple / OpenAI / Anthropic 的产品质量：少按钮、清晰层级、大留白、克制动效；不做 AI 感渐变堆砌，不用 emoji 当图标，不做玩具感。
- 玻璃没有黑色描边：全应用禁止 `#000`/深灰实色边框，边缘用渐变反光边 + 高光 + 浅投影表达。
- 所有反馈可感知但不扰民：hover 零震动（沿用 `ZeroHoverBuzzHapticConfiguration`），只在捏合提交时给一次短触觉与轻音效。
- 无 Demo 模式、无假数据：内置词库是真实可学内容；没有网络也能完成全部核心流程。

---

## 2. 目标用户与场景

**主要用户**

1. 准备英语考试（高考、四级、六级、考研）的中国学生，已有手机背词习惯（墨墨背单词 / 百词斩 / 不背单词 / Anki），愿意在 PICO Space Pro 上用更舒适、更有空间感的方式每天学 10–20 分钟。
2. PICO Space Pro 早期用户与 Space Program 评委：在 Shared Space 中并排使用多个空间窗口，看重原生 Spatial Compose、眼手交互与完成度。
3. 想把自己的 CSV / Anki 词表搬进头显的进阶用户（开发者、语言学习者），需要离线、可导入、数据可自持。
4. 无障碍与长时间佩戴敏感用户：需要大字号、实底高对比、可调语速、纯眼手或纯手柄/键盘路径。

**核心场景**

- 坐姿在书桌前，头显佩戴，主窗口停在正前方约 1.5–2m，每天一次 10–20 分钟会话：今日 20 个新词 + 到期复习。
- 学习时在右侧打开第二窗口「实时统计看板」，每评一张卡，看板计数与分布即时变化（多窗口协同是赛事评分项）。
- 周末用导入功能把自己的 Anki 词表（Notes in Plain Text）或 CSV 词表导入，预览后学习。
- 错词集中攻克：错词本自动收集两次「重来」的卡，连续通过三次后移出。
- 无网络环境（宿舍、飞机、离线测试）：内置词库与系统 TTS 全部可用。

**非目标（MVP 不服务）**：多人共学、云同步、账号体系、APKG 二进制牌组、AI 生成词表、节奏游戏、全沉浸 Full Space 独占场景、非英语语种的内置内容（数据模型预留 `ttsLang`）。

---

## 3. 调研依据与关键决策

### 3.1 赛事硬约束（来自 `pico-contests.md` 与规则 PDF）

- 六条准入门槛中与本产品直接相关：可安装/启动/退出/恢复；核心功能真实可用、能完成主要流程；**连续运行 30 分钟无崩溃、卡死、数据丢失**（短时体验可重复完整流程验证）；无阻断主流程问题；无侵权/隐私风险；材料齐全。
- 评分六维：创新 25、功能设计 25、界面视觉 15、交互体验 15（原文明确「**多窗口是基本要求**」，并考察空间特性与手柄/手势自然度）、完成度 10（**开源、可二次开发额外加分**）、路演 10。
- 提交须关联 GitHub 仓库并填写**参赛版本 Commit ID**；素材规格：图标 JPG 1024×1024 ≤4MB、16:9 海报 2560×1440 与 1:1 海报 1024×1024（JPG ≤5MB）、详情图至少 1 张 2560×1440 ≤5MB。商店包另需 PXRC-R1001 三层 1024 图标与 16KB 对齐（模板已具备）。
- 中国区截止 2026-12-19 09:00；本规格按此倒排。

### 3.2 间隔重复算法核验（一手来源）

- SM-2 原始公式（SuperMemo SM-2 描述，经 Wikipedia/SuperMemo 条目核对）：质量分 `q ∈ [0,5]`；初始难度系数 `EF = 2.5`；更新公式 `EF ← EF + (0.1 − (5−q) × (0.08 + (5−q) × 0.02))`，更新后 `EF < 1.3` 则取 `1.3`；`q < 3` 为失败；成功时 `I(1)=1` 天、`I(2)=6` 天、`I(n)=round(I(n−1)×EF)`；失败时重复计数归零、间隔重置。
- Anki 调度语义（`docs.ankiweb.net/deck-options.html` 核对）：学习步常用预设 `1m 10m`；Good 在最后一步毕业并使用 Graduating Interval；Easy 从任意学习步直接毕业并使用 Easy Interval；复习卡 Good 按 ease（初始 2.50）乘间隔，Hard 默认 ×1.2、Easy 默认 ×1.3；新卡/复习每日上限为可配置限额，未用额度不累积。
- **WordSpace 的取舍**：采用「SM-2 的 EF 数学 + Anki 式学习步配置」。学习态用固定步骤 `1m → 10m`，毕业 Good/Hard 间隔 **1 天**、Easy **4 天**（题目指定常量）；毕业进入 Review 后，间隔递推使用 SM-2 规则 `I' = round(I × EF')`，四个等级映射到 `q = 2/3/4/5` 并据此更新 EF（不引入 Anki 的 Hard×1.2/Easy×1.3 额外倍率，保证「SM-2 精确公式」是唯一调度数学；按钮间差异通过 EF 轨迹、错词计数与预览体现）。完整状态机见第 9 节，调度器必须是纯函数并配 JVM 单测。

### 3.3 头部背词 App 的首启经验（产品通识，用于首启设计）

- 墨墨背单词：先选词书（考试/教材），再设每日学习量，立即进入学习；核心是遗忘曲线调度、助记与例句、签到连续。首启不要求登录即可开始。
- 百词斩：选考试词书 → 选每日量 → 第一张图文卡立刻出现；强视觉、强音频、低门槛；风险是「记住图片而非词义」，所以我们的卡片以文字/音标/例句为主体，不依赖图片联想。
- 不背单词：选词书 → 每日量 → 真实语境例句与原声发音、干净无干扰；印证「例句 + 发音」是学习卡的核心字段。
- Anki：默认牌组 + 新卡 20/复习 200 的经典限额，几乎无引导，靠算法本身留存；印证默认值 20/200。
- Quizlet：选学习集后直接进入卡片/学习模式，引导极短。
- 归纳为本产品首启三原则：**30 秒内见到第一张真实卡片；先选词库再定每日量；不强制登录、不强制权限；所有设置事后可改**。

### 3.4 visionOS / 空间卡片交互经验（来自 `avp-design-porting.md` 与 HIG 数值）

- 默认窗口 1280×720pt、首开距人约 2m；按钮热区 60×60pt；相邻按钮中心 ≥60pt 或四周 ≥16pt 边距；一行最多 3 个图标钮或 2 个文字钮（学习评级行是唯一例外，见 7.4 的宽度与换行规则）；正文 17pt Medium 起、最小 12pt，避免细字重。
- 注视交互由系统施加 hover 高亮，App 在捏合前拿不到注视位置；交互组必须提供整体可高亮的包含形状；优先圆角；视距 ≥1m。
- 玻璃只用于功能层，内容层用标准表面；避免 glass-on-glass；必须提供 Reduce Transparency / Increase Contrast / Reduce Motion 降级；白色透明规范要在最亮/最暗背景与真机 30 分钟佩戴下验证可读性与视疲劳。
- 空间背词类应用的通行空间化做法：大尺寸双面卡悬浮正前方、注视翻面、评级大按钮、发音按钮常驻、词库列表与学习卡/统计分窗并排、进度以 ornament 或第二窗口常驻。本规格据此设计。

---

## 4. 范围：MVP（v1.0 参赛版）与后续

### 4.1 MVP 必须交付（12-19 提交锁定）

1. 原生 Kotlin Spatial Compose 工程，包名 `io.github.boulea7.wordspace`，在 Space Pro（PICO OS 6）可安装、启动、退出、恢复。
2. 5 个主窗口页面：今日 / 词库 / 错词本 / 统计 / 设置，前导 `TabBar` 导航（沿用模板）。
3. 首次启动引导：欢迎 → 选内置词库 → 选每日新词量（默认 20）→ 开始；无登录、无网络。
4. 完整学习会话：双面卡片、注视高亮、捏合/点击/空格翻面、自动 TTS（可关）、四评级（重来/困难/良好/简单）+ 实时间隔预览、手柄与键盘等价操作、会话总结。
5. SM-2 调度 + 学习步 1m/10m + 毕业 1d/4d；每日限额新词 20 / 复习 200（可改）。
6. 错词本自动规则：两次「重来」进入，连续 3 次通过移出；错词练习会话。
7. 3 个内置词库共 520 张完整卡片（字段无空），随 APK assets 分发，首启写入本地库。
8. 导入：CSV/TSV（表头检测、分隔符自动、UTF-8/GBK 检测、列映射、预览、重复策略）与 Anki「Notes in Plain Text」；导入结果报告。
9. 第二窗口：独立「实时统计看板」`WindowContainer`，与主窗口共享同一数据仓库，评级即时刷新；满足多窗口要求。
10. 统计：连续天数、今日/累计、近 30 天保持率、评级分布、近 7/30 天柱状、近 18 周日历、词库进度。
11. 全 UI 简中（默认）/ English 双语，字符串全部走第 12 节键表；应用名随资源限定。
12. WhiteGlass/Cloud Crystal 视觉落地：`SpatialTokens` 扩展、无黑边、对比 ≥4.5:1、热区 ≥60dp、间距令牌。
13. 无障碍：减少透明度（实底）、三档大字号、TTS 语速、减少动效、语义描述、多输入通道。
14. 持久化：`org.json` 单文件、原子写 + `.bak`、`schemaVersion` 与迁移链、损坏恢复。
15. 30 分钟 soak 证据（脚本化重复完整流程 + 内存/崩溃/数据一致性记录）、调度器与解析器 JVM 单测、`spatial-lint --strict` 通过、Apache-2.0 LICENSE 与 README。

### 4.2 明确不做（v1.1+，不得在参赛版留半成品入口）

- 账号、云同步、多设备、排行榜、社交。
- APKG/APKG 二进制、Anki 牌组媒体、图片/音频卡片内容。
- 节奏砍击小游戏、MR 空间锚定卡片阵列、Full Space 独占模式。
- 数据导出为 CSV/JSON 文件（v1.0 只有应用内私有 JSON 与自动备份；设置页不放入口，避免承诺未实现功能）。
- 语音识别、AI 生成词表、在线 TTS。
- 词库内容市场 / 付费。

---

## 5. 信息架构与窗口

### 5.1 主窗口（`MainPlanarWindow`，Planar，默认 1120×680 dp）

沿用模板 Manifest 的 `pico.spatial.windowcontainer.defaultsize=1120x680`、`materialbackground=1`。主窗口是唯一的导航权威，前导垂直 `TabBar` 固定 5 项（图标 + 文字标签，选中态用系统样式）：

| 顺序 | 路由键 | 中文标签 | English | 内容 |
| --- | --- | --- | --- | --- |
| 1 | `today` | 今日 | Today | 日期、连续天数、今日三类计数、进度条、主 CTA「开始今日学习」、错词练习入口、打开统计窗按钮、完成态 |
| 2 | `decks` | 词库 | Decks | 内置/导入分组的词库卡片列表（进度、到期数、当前词库徽标）、导入入口；进入词库详情（卡片懒加载列表 + 搜索）；卡片详情（完整字段 + SRS 状态 + 最近记录 + 重置） |
| 3 | `mistakes` | 错词本 | Mistakes | 规则说明、错词数、到期/全部练习入口、错词卡片列表（词/音标/释义/所在词库）、空态 |
| 4 | `stats` | 统计 | Stats | 完整统计页（见 5.2 与 9.5），含「在独立窗口打开看板」按钮 |
| 5 | `settings` | 设置 | Settings | 语言、TTS、学习限额、显示与无障碍、数据与隐私、关于 |

导航规则：

- `TabBar` 切换是主路由；词库详情、卡片详情、导入向导、会话页是主窗口内的**子路由**，不新增窗口。
- 返回优先级（接入模板已有的 `OnBackInvokedCallback`）：对话框/导入向导 → 子路由（卡片详情→词库详情→词库列表）→ 学习会话退出确认 → 回到 `today` → 再返回由系统关闭应用。手柄 B/Y 与系统返回键走同一逻辑。
- 底部 `Augment` 玻璃胶囊保留为全局状态条：显示最近一条状态（保存提示、语言切换、TTS 错误等）+ 语言快捷切换按钮；学习页内容底部预留 88dp 安全区，评级栏不被胶囊遮挡。
- 每个页面顶部标题行右侧放两个 60dp 图标按钮：**打开/关闭统计窗**、**语言切换**（与底部胶囊的语言按钮等价，学习页只保留顶部这一组）。

### 5.2 第二窗口决策：独立「实时统计看板」（已选定）

**决策：第二窗口做学习统计看板（`StatsBoardWindow`），不做单词详情窗。**

窗口规格：独立 `WindowContainer`，id `wordspace_stats_board`，`Form.Planar`，默认尺寸 **520×720 dp**（竖版看板），`WorldScale.Fixed`，启用系统材质背景；可被用户移动、缩放、关闭；从「今日」「统计」页的按钮打开，也可在首次会话总结页「查看统计」打开。窗口内容直接收集同一个 `WordSpaceRepository.state`（StateFlow），不持有独立数据、不触发写库。

看板内容（从上到下，全部 bounded）：

1. 标题「实时学习看板 / Live study board」+ 今日日期。
2. 今日三个大数字：已评级 `gradedToday`、新学 `newToday`、剩余可学 `remainingToday`（到期复习 + 未达限额新词）。
3. 本轮会话：进度 `done/total` 与进度条；四评级分布的四段水平条（重来/困难/良好/简单，用语义色 + 文字计数，不仅靠颜色）。
4. 连续学习天数 `streak`；近 7 天迷你柱状（7 根固定柱，按当日评级数，最高柱归一化）。
5. 一行小字：近 30 天保持率。

每次评级落库后，看板在同一帧周期内刷新（Compose 状态收集），评审在主窗口点一次评级即可看到副窗数字与分布变化——这是多窗口协同最可验证的演示。

**为什么不选「单词详情 + 发音 + 例句」第二窗口**：

- 单词详情在产品内已有两处完整承载：学习卡翻面后的背面（释义 + 例句 + 发音）与「词库 → 卡片详情」页（含 SRS 状态与历史）。再开一个详情窗与学习卡内容重复，用户视线要在两个窗口间来回，增加认知负荷。
- 学习时主卡就是绝对焦点，第二窗口若放详情会与主卡竞争注视；统计看板是**瞥视型**信息，不干扰卡片阅读，符合 Ornament/伴随窗「平行、略靠前、随主窗、不抢焦点」的定位。
- 赛事交互评分明确把多窗口作为基本要求并考察空间特性；「主窗口操作 → 第二窗口实时数据变化」是评委无需解释即可验证的多窗口价值，且天然服务 30 分钟 soak 的可观测性。
- 若赛后验证用户需要，可在 v1.1 把第二窗口做成可切换的「看板 / 卡片详情」双模式（同一窗口 id 内切换），但 MVP 只做看板，避免双窗口状态矩阵膨胀。

---

## 6. 首次启动流程（无登录、全离线）

启动顺序（`LaunchActivity` → `SpatialApplication` 初始化仓库 → `mainApp`）：

1. 初始化 `WordSpaceRepository`：读取 `filesDir/wordspace/wordspace.json`（不存在则用 assets 内置词库种子生成首版库）；初始化 `TtsManager`（懒初始化引擎，不阻塞首帧）。
2. 读取 `settings.onboardingCompleted`。为 `false` 时，主窗口进入**全屏引导路由 `onboarding`**（不是系统弹窗，是主窗口内的连续三屏，顶部有步骤指示 `ob_step_deck / ob_step_count / ob_step_ready`）。

**屏 1 — 欢迎与选词库**

- 品牌区：应用名「空间单词卡」+ 一句话 `app_tagline`；不放夸张插画，可用一个简洁的双面卡线性图形（PICO 图标体系或自绘矢量，单色）。
- 主按钮 `ob_start`（开始）进入下一步；次按钮 `ob_import_first`（先导入我的词表）直接进入导入向导（导入完成后回到引导屏 2，词库选择列表中出现导入的词库并自动选中）。
- 词库选择：3 张词库卡片（单选，整卡 60dp+ 可点，选中态用 Accent 填充徽标 + EdgeLight 高亮 rim），每张显示词库名、简介、`{n} 张卡片`、词类标签（如「考试」「日常」）。默认选中第一个 `cet4-core`。

**屏 2 — 每日新词量**

- 说明文案 `ob_new_hint`；4 个分段大按钮（芯片，每个 ≥60dp 高、等宽）：`ob_limit_light` 10、`ob_limit_recommended` 20（默认选中，带「推荐」）、`ob_limit_standard` 30、`ob_limit_intensive` 50。
- 下方实时估算：`today_estimate`（按 20 词约 5–8 分钟，线性估算 `minutes ≈ newCount × 0.35` 取整区间）。
- 复习上限不在首启询问，使用默认 200，在设置中可改。

**屏 3 — 准备开始**

- 摘要：已选词库名 + 每日新词量；一行操作提示 `card_hint_flip`（注视高亮、捏合翻面）与评级键位提示（1–4）。
- 主按钮 `ob_begin`（开始今日学习）：写入 `settings.activeDeckId`、`settings.dailyNewLimit`、`onboardingCompleted=true`，持久化；进入 `today` 页并自动拉起第一个会话（也可只停在今日页让用户点 CTA——**决策：点击后直接进入会话**，保证「30 秒见到第一张真实卡片」）。
- 每屏有 `ob_back`（上一步）；引导过程中随时可通过返回键退出？不允许在未完成时停在半引导：返回键在屏 1 退出应用，屏 2/3 回上一屏。

**首启不请求任何运行时权限**：TTS 与文件读写（应用私有目录 + SAF）不需要权限；不声明 `INTERNET`。眼手 hover 由系统输入链路提供，不申请眼动/手势敏感权限（MVP 不使用 `SPATIAL_DATA`/`EYE_TRACKING`）。

---

## 7. 学习会话：逐步流程与眼手交互

### 7.1 进入会话

入口：今日页主 CTA（`today_start` / 有剩余时 `today_resume`）、错词本的练习按钮、统计/词库页的辅助入口（词库详情可「学习本词库」——MVP 词库详情只展示与重置，学习统一走今日/错词入口，避免队列口径分叉）。

会话构建（`SessionPlanner` 纯逻辑 + 仓库快照）：

- 模式 `today`：队列 = ① 已到期的 Review/Relearning 卡（`dueEpochMs ≤ now`，受复习上限剩余额度约束）；② 处于 LEARNING/RELEARNING 且到期的步骤卡；③ 当前激活词库中状态 NEW 的卡，按词库顺序取至新词上限剩余额度。队列项带 `availableAt`。
- 模式 `mistakes`：队列 = `inMistakeBook=true` 的卡；「练习到期错词」只取 `due ≤ now`；「练习全部错词」取全部（忽略到期）。评级仍走同一调度与错词状态机。
- 会话对象 `StudySession(id, mode, startedAt, items, gradedLogs, newIntroduced, reviewGraded)` 保存在内存控制器；每评级立即写 `ReviewLog` 与卡片状态并持久化，因此**中途退出不丢进度**，下次「继续学习」按最新 due 重建队列。

### 7.2 会话页布局（主窗口内）

```
┌──────────────────────────────────────────────────────────┐
│ 学习  12 / 40  ▓▓▓▓▓░░░░░░░░            [统计窗] [语言] [结束] │  顶部行（标题34? 不，会话标题用 Title 22 + 进度）
│                                                          │
│            ┌──────────────────────────────┐             │
│            │  四级核心 · 精选240            │             │
│            │                              │             │
│            │        abandon                │  44sp Semi  │
│            │      /əˈbændən/               │  22sp       │
│            │              [ 🔊 ] 64dp       │             │
│            │  注视高亮 · 捏合翻面            │  提示(仅前3张)│
│            └──────────────────────────────┘             │
│                                                          │
│   正面：单词+IPA+发音        背面：释义+例句+发音（翻面后）  │
│                                                          │
│  [ 重来 1分钟 ] [ 困难 1分钟 ] [ 良好 10分钟 ] [ 简单 4天 ] │  评级行（翻面后出现）
│  或翻面之前：[            显示答案（翻面）            ]     │
│                                                          │
│  底部 Augment 状态胶囊（避让 88dp）                        │
└──────────────────────────────────────────────────────────┘
```

- 学习卡尺寸 **760×470 dp**（宽×高），圆角 `RadiusWindow=32`，使用 `GlassElevated` 面 + `spatialGlassSurface` 渐变反光边 + 浮影；窗口宽度被用户缩到 <1040dp 时卡片宽度改为 `fillMaxWidth − 48dp`，高度按内容自适应（最小 420dp）。
- 卡片是**一个整体可交互包含形状**：整张卡可注视/聚焦，hover 时 rim 高亮增强（`EdgeLight` 亮度提升 + 1dp→1.5dp 高光感）、卡片轻微抬升（阴影加深，位移 ≤2dp，不做缩放弹跳以免眩晕）；系统 gaze hover 高亮与自定义状态叠加，不依赖 hover 才能发现功能。
- 翻面动效：绕 Y 轴 180° 翻转，时长 320ms，使用 `contentSpring()`（NoBouncy / MediumLow）或线性插值 + 半程换面；`reduceMotion` 开启时改为 150ms 淡入淡出。翻转期间锁定评级输入（约 160ms 后背面可点），防止连点误评。
- 卡片内容切换用 `AnimatedContent` + 淡入滑动（与模板路由过渡同一 spring）。

### 7.3 卡片两面内容

**正面（回忆面）**

- 顶部小芯片：当前词库名（`MetaSize=15`，`TextMuted`）。
- 主词 `word`：`WordHeroSize=44sp`、`SemiBold`、`TextPrimary`，居中；长单词（>14 字符）自动降到 36sp，再长则 30sp（不截断、不省略）。
- 音标 `ipa`：22sp Medium、`TextSecondary`，格式 `/.../`（键 `card_ipa_format`）；无音标字段时整行隐藏（内置词库要求必有）。
- 发音按钮：64×64dp 圆形/胶囊玻璃按钮，扬声器矢量图标 + `contentDescription=card_speak_word`；点击调用 `TtsManager.speak(card.word, card.ttsLang)`。
- 底部提示 `card_hint_flip`（15sp `TextMuted`）：仅每个会话的前 3 张卡显示，之后隐藏（设置里不另设开关）。

**背面（答案面）**

- 顶部保留小号单词 + 音标（17sp Medium `TextSecondary`），保证翻面后知道在答哪个词。
- 中文释义 `meaningZh`：`HeroMeaningSize=28sp`、`SemiBold`、`TextPrimary`，左对齐或居中（短释义居中，多词性用换行列表）。
- 例句区：英文例句 `exampleEn` 19sp Medium、行高 1.45、`TextBody`；其下中文译文 `exampleZh` 17sp Medium、`TextSecondary`；例句右侧或末尾放 60dp 发音按钮（`card_speak_example`，朗读 `exampleEn`）。
- 内容超长时卡片内部滚动（`verticalScroll`），但评级栏固定在卡片外、始终可见可达；大字号模式下卡片高度自适应并允许内部滚动。

**自动发音**：设置 `settings.autoTts`（默认开）。每张卡**正面出现时**自动朗读主词一次（`QUEUE_FLUSH`，语速取设置）；翻到背面**不自动**朗读例句（避免与用户阅读/评级抢注意力），例句由喇叭按钮手动播放。自动朗读只在会话页卡片真正进入组合时触发（`LaunchedEffect(card.id, side)`），快速切卡时取消上一句（`TtsManager.stop()` 后再播），不堆积语音。TTS 不可用时不阻断学习，底部状态条显示 `tts_unavailable`，喇叭按钮仍可点击（点击再次尝试并给出同一状态）。

### 7.4 翻面与四评级

- 翻面触发：注视卡片后**捏合**（整卡点击）；手柄射线指向卡片按**扳机**；物理键盘 `Space`/`Enter`；或点击卡片下方常驻的「显示答案」大按钮（翻面后该按钮区域替换为评级行）。
- 翻面后，评级行以淡入 + 上移 8dp 出现，四个按钮等宽排列，每个：
  - 最小尺寸 **宽 168dp × 高 76dp**（满足 ≥60dp 热区，两行文字），圆角 `RadiusControl=16`；
  - 第一行评级名 19sp SemiBold；第二行间隔预览 15sp Medium（语义色加深或 `TextSecondary`）；
  - 配色与语义（见 13.3）：重来 = Danger 面/字；困难 = Warn 面/字；良好 = `AccentSurface #303C37` 实底 + `AccentInk`（唯一 prominent，对应推荐动作）；简单 = Ok 面/字；
  - 每个按钮有 `contentDescription = a11y_grade_button`（评级名 + 间隔 + 快捷键）；
  - hover/聚焦时 rim 与亮度反馈同卡片规则；捏合/点击后：触觉（重来用 `destructiveConfirm` 强脉冲，其余 `confirmSelection`）+ 轻音效（沿用 `SpatialAudioCuePlayer` 的系统成功/选择音），然后执行评级。
- 窗口宽度 <960dp 或大字号 1.3× 导致一行放不下时，评级行变为 **2×2 网格**（每格 `weight(1f)`，间距 16dp），顺序不变。
- 评级后：写入日志与调度 → 看板/今日计数刷新 → 卡片以过渡动画切到下一张；顶部进度 `done/total` 更新（`done` = 本会话已评级数，`total` = 初始队列长度 + 动态重入项？**口径**：进度分母用「本次会话计划处理的评级次数」动态维护——初始 `total = 队列长度`；学习步卡重入时 `total += 1`；进度文本始终 `graded / total`，进度条按 `graded/total`，允许超过初始长度，不回退）。
- 防误触：评级按钮在翻面动画完成前不可点；「结束」按钮与评级行间距 ≥16dp，结束确认对话框的破坏性/确认按钮间距遵循 24dp。

### 7.5 输入等价映射（必须三条通道都可用）

| 操作 | 裸手眼手 | PICO 手柄 | 物理键盘（蓝牙/USB） |
| --- | --- | --- | --- |
| 指向/悬停 | 视线停留 → 系统 hover 高亮 | 射线指向 → hover 高亮 | `Tab` 移动焦点 / 鼠标悬停 |
| 翻面（正面↔背面） | 注视卡片 + 捏合 | 指向卡片 + 扳机 | `Space` 或 `Enter` |
| 评级：重来 | 注视「重来」+ 捏合 | 射线 + 扳机 | `1` |
| 评级：困难 | 同上 | 同上 | `2` |
| 评级：良好 | 同上 | 同上 | `3` |
| 评级：简单 | 同上 | 同上 | `4` |
| 重播发音 | 注视喇叭 + 捏合 | 扳机 | `R` |
| 返回/关闭/退出确认 | 系统手势（若可用） | 手柄 B/Y 或系统返回 | `Esc` |
| 打开/关闭统计窗 | 顶部图标按钮捏合 | 扳机 | `S`（会话外页面） |

键盘实现要点：会话根节点用 `onPreviewKeyEvent` 统一消费 `1..4` 与 `Space`（`Space` 触发翻面并消费，避免焦点按钮重复点击）；评级后把焦点请求回卡片容器（`FocusRequester`）；对话框打开时数字键与空格不触发评级；`Esc` 走与 `OnBackInvokedCallback` 相同的返回处理器。所有键盘操作在无键盘时不影响眼手/手柄路径。

### 7.6 队列交错与学习步等待

- 调度器给每张卡算出 `dueEpochMs`。会话循环每次取 `availableAt ≤ now` 中优先级最高者（到期复习优先于新卡？**顺序规则**：每轮先取 1 张到期复习/重学，再取新卡/学习步，保证复习不被新卡挤占；队列构建时已按限额截断）。
- 一张卡被评为 1m/10m 学习步后，以新的 `dueEpochMs` 重新进入会话优先队列（`total += 1`）。
- 当所有可立即学习的卡都处理完、但存在未来 1m/10m 到期的学习卡时，显示**学习间歇等待卡**：`session_wait_title` + 倒计时 `session_wait_body`（秒），并提供 `session_wait_continue`（立即结束等待语义：把该卡的步骤间隔视为已满足？**不允许**——「立即继续」只在有其他到期卡时出现并跳到下一张；若无其他卡，按钮为「结束本次」）。倒计时结束自动取出该卡继续。默认 20 新词 + 200 复习的队列量下，10 分钟步通常被其他卡片填满，等待态是边界情况。
- 用户在等待态或任何时刻点「结束」→ 7.7 确认 → 总结。

### 7.7 会话结束与总结

触发：队列全部完成（含学习步）自动进入；或用户主动结束并在确认框 `session_end_confirm_*` 确认。

总结页（主窗口内路由 `summary`，玻璃大面板居中，宽度 ≤720dp）：

- 标题 `session_summary_title`；
- 网格指标（2×3 或自适应）：`summary_graded` 评级卡片数、`summary_new` 新学单词数、`summary_review` 复习卡片数、`summary_again` 重来次数、`summary_pass_rate` 通过比例（Hard+Good+Easy / 总评级，百分比整数）、`summary_duration` 学习时长（`mm:ss` 或 `X 分钟`，来自 SessionRecord）；
- 一行 `summary_streak`（连续天数，今日有评级则 +1 后的最新值）与 `summary_next_due`（下一张卡到期的相对时间，如「10 分钟后」「明天」）；
- 按钮层级（每屏 1–2 个 prominent）：主按钮 `summary_back_today`（返回今日，今日页计数已刷新）；次按钮 `summary_view_stats`（切到统计页并确保统计窗打开）；若有错词，第三按钮 `summary_practice_mistakes`（进入错词练习）。
- 总结数据全部来自本次 `SessionRecord` 与日志，不做夸大文案、不发奖励动画/彩带。

---

## 8. 错词本规则（精确状态机）

错词本是卡片上的派生标记 + 独立练习队列，不是独立词库。每张卡维护：

- `againCount: Int`：自上次移出错词本以来累计的「重来」评级次数（每次 AGAIN +1）。
- `goodStreak: Int`：进入错词本后连续通过次数（HARD/GOOD/EASY 各 +1；AGAIN 归零）。
- `inMistakeBook: Boolean`。

规则（与任务口径一致，可单测）：

1. 任何评级为 **重来（AGAIN）**：`againCount += 1`；`goodStreak = 0`；若 `againCount >= 2`，置 `inMistakeBook = true`。即**一张卡累计两次「重来」即进入错词本**（可跨会话、跨天，以 ReviewLog 为准）。
2. 当 `inMistakeBook == true` 时，任何 **困难/良好/简单** 评级：`goodStreak += 1`；当 `goodStreak >= 3`，置 `inMistakeBook = false`、`goodStreak = 0`、`againCount = 0`（清零，重新计数），并在状态条显示 `mistakes_removed_toast`。即**连续 3 次通过（非重来）后移出**；其中某次再评重来则连续计数归零且继续留在本中。
3. 未在错词本中的卡，通过评级不维护 `goodStreak`（字段保持 0）。
4. 错词练习会话中的评级走同一调度器与同一状态机；练习结束后错词本列表、今日计数、统计窗即时一致。
5. MVP 不提供手动加入/移出按钮（规则自动、可解释）；卡片详情页展示 `card_detail_mistake` 状态与 `card_detail_lapses`。后续版本可加手动开关。
6. 「错词本」页列表按 `lastReviewedAt` 倒序，显示词、IPA、中文释义、所属词库名；点击行进入卡片详情；列表用 `LazyColumn` 懒加载。

---

## 9. 间隔重复算法（SM-2 精确公式与调度表）

### 9.1 等级映射与 EF 更新（唯一数学实现）

四个按钮映射到 SM-2 质量分 `q`：

| 按钮 | grade 枚举 | q | 含义 | EF 增量（EF=2.5 时） | 更新后 EF |
| --- | --- | --- | --- | --- | --- |
| 重来 | `AGAIN` | 2 | 回忆失败（q<3） | `0.1 − 3×(0.08+3×0.02) = −0.32` | 2.18 |
| 困难 | `HARD` | 3 | 正确但严重吃力 | `0.1 − 2×(0.08+2×0.02) = −0.14` | 2.36 |
| 良好 | `GOOD` | 4 | 正确，略有迟疑 | `0.1 − 1×(0.08+1×0.02) = 0.00` | 2.50 |
| 简单 | `EASY` | 5 | 完美/轻松 | `+0.10` | 2.60 |

公式（逐字实现，`Double` 计算后 EF 保留两位小数存储）：

```
EF_new = max(1.3, EF_old + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)))
EF_initial = 2.5
EF_min = 1.3
```

每次评级（含学习态）都用该公式更新 `card.ef` 并把 `efBefore/efAfter` 写入 ReviewLog；学习态的间隔由步骤表决定，EF 仍累积，毕业进入 Review 时使用当前 EF。

### 9.2 调度状态机（WordSpace 配置）

卡片状态 `CardState { NEW, LEARNING, REVIEW, RELEARNING }`；学习步 `stepIndex`：`0` = 1 分钟步，`1` = 10 分钟步。时间常量：`STEP_1 = 1 分钟`、`STEP_2 = 10 分钟`、`GRADUATE_GOOD_DAYS = 1`、`GRADUATE_EASY_DAYS = 4`。

| 当前状态 | 评级 | 下一状态 | 新间隔 / 到期 | 按钮预览文案键 |
| --- | --- | --- | --- | --- |
| NEW | AGAIN | LEARNING, step=0 | now + 1m | `grade_preview_1m` |
| NEW | HARD | LEARNING, step=0 | now + 1m | `grade_preview_1m` |
| NEW | GOOD | LEARNING, step=1 | now + 10m | `grade_preview_10m` |
| NEW | EASY | REVIEW | interval=4d | now + 4d | `grade_preview_4d` |
| LEARNING step=0 | AGAIN | LEARNING, step=0 | now + 1m | `grade_preview_1m` |
| LEARNING step=0 | HARD | LEARNING, step=1 | now + 10m | `grade_preview_10m` |
| LEARNING step=0 | GOOD | LEARNING, step=1 | now + 10m | `grade_preview_10m` |
| LEARNING step=0 | EASY | REVIEW | interval=4d | now + 4d | `grade_preview_4d` |
| LEARNING step=1 | AGAIN | LEARNING, step=0 | now + 1m | `grade_preview_1m` |
| LEARNING step=1 | HARD | REVIEW | interval=1d | now + 1d | `grade_preview_1d` |
| LEARNING step=1 | GOOD | REVIEW | interval=1d | now + 1d | `grade_preview_1d` |
| LEARNING step=1 | EASY | REVIEW | interval=4d | now + 4d | `grade_preview_4d` |
| RELEARNING（ lapse 后，step 从 0 开始） | 同 LEARNING 两行阶梯 | 同左 | 同左；毕业时 HARD/GOOD→1d、EASY→4d | 同左 |
| REVIEW（当前间隔 I 天，EF=e） | AGAIN | RELEARNING, step=0 | now + 1m；`intervalDays=0`，`lapses += 1` | `grade_preview_1m` |
| REVIEW | HARD | REVIEW | `I' = max(1, round(I × EF(q=3)'))` 天 | `grade_preview_day` |
| REVIEW | GOOD | REVIEW | `I' = max(1, round(I × EF(q=4)'))` 天（q=4 时 EF 不变，即 `round(I×e)`） | `grade_preview_day` |
| REVIEW | EASY | REVIEW | `I' = max(1, round(I × EF(q=5)'))` 天 | `grade_preview_day` |

 rounding：Kotlin `kotlin.math.roundToInt()`（正数四舍五入，`.5` 入）；天间隔最小 1。分钟步用 `System.currentTimeMillis() + minutes*60_000`。

与经典 SM-2 的关系（写进代码注释与单测）：经典 SM-2 对成功重复规定 `I(1)=1、I(2)=6、I(n)=round(I(n−1)×EF)`；WordSpace 按 Anki 式配置用 1m/10m 学习步承载新卡前两次接触，毕业种子间隔为 1d（Good/Hard）与 4d（Easy），毕业后的增长统一走 `round(I×EF')` 递推。EF 公式与 1.3 下限与 SM-2 完全一致。

### 9.3 按钮间隔预览

- 四个按钮的第二行文案由纯函数 `Scheduler.preview(card, grade): DurationLabel` 计算，与实际评级调度调用同一函数（`schedule(card, grade, now)`），保证「所见即所排」。
- 动态文案：分钟用 `grade_preview_min {n}`，天用 `grade_preview_day {n}`；固定常量用专用键。
- 参考值（REVIEW 卡、当前 EF=2.5、I=1）：HARD → EF′=2.36 → `round(2.36)=2` 天；GOOD → `round(2.5)=3` 天；EASY → EF′=2.6 → `round(2.6)=3` 天。I=6 时：HARD `round(14.16)=14`、GOOD `round(15.0)=15`、EASY `round(15.6)=16`。极少数边界两个等级算出相同天数时文案相同，但 EF 变化与错词计数不同，行为仍可区分；验收以调度单测为准，不要求四个预览永远不同。

### 9.4 每日限额与计数

- 设置默认 `dailyNewLimit = 20`（可选 10/20/30/50），`dailyReviewLimit = 200`（可选 50/100/200/500）。
- 计数按**本地自然日**（设备时区）存 `dailyCounters[yyyy-MM-dd] = { new: Int, review: Int }`：
  - `new`：当天首次进入 NEW→LEARNING/REVIEW 的卡数（每张卡每天最多计一次新词；跨天未学完的学习步卡不再计新词）。
  - `review`：当天对 REVIEW/RELEARNING 状态卡的评级次数（含 lapse 重学评级）；LEARNING 步骤卡（1m/10m）的重复评级不计入 review 上限。
- 建队列时：新词只取 `new < dailyNewLimit` 的差额；复习只取 `review < dailyReviewLimit` 的差额。限额是上限不是目标，未用额度不累积到次日（与 Anki 一致）。
- 用户在设置改限额即时生效；已在会话中的队列不重建（当前会话走完），下一次进入按新限额。

### 9.5 统计口径

- `streak`：从 ReviewLog 的评级日期集合计算；今天有评级则连续到今天，否则若昨天有评级则连续到昨天，再往前断档为 0。
- `totalStudied`：状态曾离开 NEW 的去重卡数；`totalReviews`：ReviewLog 行数。
- `retention30`：近 30 天内 `stateBefore=REVIEW` 的日志中 `grade != AGAIN` 的比例（百分比，整数）；样本 <20 时显示「样本不足」而非百分比。
- 评级分布：全部日志按 grade 计数（看板本轮分布只算当前 SessionRecord）。
- 近 7 天柱状：按本地日聚合评级数；近 30 天列表同口径；学习日历：近 18 周（126 天）格子，颜色深浅按当日评级数分 5 档（用语义中性的 Accent 透明度阶梯，不用彩虹色）。
- 词库进度：每 deck `learned = cards.count { state != NEW }`、`total`、`due = count { dueEpochMs ≤ now && state in REVIEW/RELEARNING/LEARNING }`。

---

## 10. 数据模型与持久化

### 10.1 存储位置与文件

- 目录：`context.filesDir/wordspace/`（应用私有，无需权限，卸载即删；`android:allowBackup="false"` 与模板一致，不依赖云备份）。
- 主文件：`wordspace.json`（`org.json.JSONObject` 序列化，UTF-8，缩进 2 空格便于调试）。
- 临时文件：`wordspace.json.tmp`；备份：`wordspace.json.bak`（上一次成功落盘的主文件）；损坏隔离：`wordspace.corrupt-<epochMs>.json`。
- 不使用 Room/SQLite/DataStore：任务指定 org.json 文件方案；数据量 MVP（≤数千卡、数万日志）下 JSON 全量读写足够，且便于开源审计与手工修复。

### 10.2 顶层 JSON 结构

```json
{
  "schemaVersion": 1,
  "appVersion": "1.0.0",
  "updatedAtEpochMs": 1733300000000,
  "settings": { "Settings": "见 10.3" },
  "dailyCounters": { "2026-12-04": { "new": 12, "review": 34 } },
  "decks": [ { "Deck": "见 10.4" } ],
  "cards": [ { "Card": "见 10.5" } ],
  "reviewLogs": [ { "ReviewLog": "见 10.6" } ],
  "sessions": [ { "SessionRecord": "见 10.7" } ]
}
```

### 10.3 Settings

| 字段 | 类型 | 默认 | 说明 |
| --- | --- | --- | --- |
| `locale` | string `zh-CN`/`en-US` | `zh-CN` | 应用内语言（自定义键表切换，不依赖系统 locale） |
| `onboardingCompleted` | boolean | false | 首启引导完成 |
| `activeDeckId` | string? | 首个内置 deck id | 当前学习词库 |
| `autoTts` | boolean | true | 卡片出现自动朗读单词 |
| `ttsRate` | double | 1.0 | 语速倍率，可选 0.8/1.0/1.2（映射 `TextToSpeech.setSpeechRate`） |
| `ttsVoiceLang` | string | `en-US` | 目标发音语言（卡片可覆盖） |
| `reduceTransparency` | boolean | false | true 时所有玻璃面实底（沿用模板 `opaqueSurfaces` 语义并持久化到本文件；不再只用 SharedPreferences） |
| `textScale` | double | 1.0 | 1.0 / 1.15 / 1.3 三档 |
| `reduceMotion` | boolean | false | 减少动效 |
| `dailyNewLimit` | int | 20 | 10/20/30/50 |
| `dailyReviewLimit` | int | 200 | 50/100/200/500 |
| `statsWindowOpen` | boolean | false | 统计窗上次是否打开（仅用于下次启动默认布局，不强制） |
| `lastStudyDate` | string? | null | `yyyy-MM-dd`，连续天数缓存（以日志为准重算） |
| `streak` | int | 0 | 缓存连续天数 |

### 10.4 Deck

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | string | 内置：`bundled-cet4` / `bundled-gaokao` / `bundled-daily`；导入：`imp-<uuid 前 12 位>` |
| `nameZh` / `nameEn` | string | 词库名双语（导入词库名称取文件名，两语同值） |
| `descZh` / `descEn` | string | 简介（内置有；导入可空） |
| `source` | enum `bundled`/`imported` | 来源 |
| `format` | string? | 导入格式 `csv`/`tsv`/`anki-text` |
| `license` | string? | 内容许可标识（内置 `Apache-2.0` 或 `CC-BY-...`，见 assets LICENSES） |
| `createdAtEpochMs` / `updatedAtEpochMs` | long | 时间戳 |
| `cardCount` | int | 冗余计数，导入/重置时维护 |

内置词库在首启与迁移时由 `assets/decks/<id>.json` 种子化：按 id upsert **内容**，但不覆盖已有卡片的 SRS 字段（用户进度保留）。

### 10.5 Card（内容 + SRS 状态一体）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | string | 稳定 id：内置 `<deckId>:<序号>`（如 `bundled-cet4:0001`）；导入 `<deckId>:<内容哈希前 10 位>`，覆盖更新时按 `normalizedWord` 匹配保持 id |
| `deckId` | string | 所属词库 |
| `word` | string | 正面主词（必填，非空） |
| `ipa` | string | 音标（可空但内置必填），不含外层斜杠 |
| `pos` | string? | 词性（可选，如 `v.`/`n.`，MVP 内置可并入释义文本） |
| `meaningZh` | string | 中文释义（必填，非空） |
| `exampleEn` | string? | 英文例句 |
| `exampleZh` | string? | 例句译文 |
| `ttsLang` | string | 默认 `en-US` |
| `tags` | string[] | 标签（Anki tags 列 / CSV tags 列） |
| `state` | enum `NEW`/`LEARNING`/`REVIEW`/`RELEARNING` | 调度状态 |
| `stepIndex` | int | 学习步 0/1 |
| `ef` | double | 难度系数，初始 2.5，下限 1.3 |
| `intervalDays` | double | 当前毕业间隔（天）；学习态为 0 |
| `dueEpochMs` | long | 下次到期时间；NEW 卡为种子时间（不参与到期排序，按新词队列取） |
| `reps` | int | 连续成功次数（统计/兼容经典 SM-2 用） |
| `lapses` | int | REVIEW 态被 AGAIN 的次数 |
| `againCount` | int | 错词规则计数（见第 8 节） |
| `goodStreak` | int | 错词移出连续通过计数 |
| `inMistakeBook` | boolean | 错词本标记 |
| `introducedAtEpochMs` | long? | 首次进入学习的时间 |
| `lastReviewedAtEpochMs` | long? | 最近评级时间 |
| `createdAtEpochMs` | long | 入库时间 |

### 10.6 ReviewLog（只追加）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | string | `log-<uuid>` |
| `sessionId` | string | 所属会话 |
| `cardId` / `deckId` | string | 冗余便于聚合 |
| `gradedAtEpochMs` | long | 评级时间 |
| `grade` | enum `AGAIN`/`HARD`/`GOOD`/`EASY` | |
| `q` | int | 2/3/4/5 |
| `efBefore` / `efAfter` | double | |
| `stateBefore` / `stateAfter` | string | |
| `intervalBeforeDays` / `intervalAfterMinutes`? | double/long | 间隔前后；统一存 `intervalBeforeMs`、`intervalAfterMs`（分钟步与天步都用毫秒） |
| `scheduledDueEpochMs` | long | 调度后的到期时间 |
| `mode` | enum `today`/`mistakes` | 会话模式 |

日志只追加、不修改、不删除（「重置本词库进度」时：删除该 deck 下所有 Card 的 SRS 字段并把状态回 NEW，同时**保留** ReviewLog 但在统计中按卡片重置后的新历史计算？——决策：重置进度同时删除该 deck 的 ReviewLog 与 SessionRecord 关联记录，保证统计与进度一致；「清空全部数据」删除整个文件重建。重置操作需确认对话框）。

### 10.7 SessionRecord

`id, mode, startedAtEpochMs, endedAtEpochMs?, gradedCount, newIntroduced, againCount, passCount`。会话开始时插入，结束/退出确认时补 `endedAt` 与计数；进程被杀时残留的未结束会话在下次启动时标记 `endedAt = lastLogAt`（用于时长统计，不影响调度）。

### 10.8 原子写、备份与恢复

写入流程（`JsonStore`，单线程 IO 执行器串行化）：

1. 在内存状态变更后，把根对象序列化到 `wordspace.json.tmp`（`FileOutputStream` + `writer.flush()` + `fd.sync()`）。
2. 若主文件存在，复制为 `wordspace.json.bak`（原子覆盖）。
3. `tmp.renameTo(wordspace.json)`（同目录同文件系统，Android/Linux 上为原子 rename；失败则用 `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)`，再失败退回复制）。
4. 每次评级触发一次保存请求；执行器合并 300ms 内的连续请求为一次落盘（会话中快速连评时写放大可控）；以下节点强制 flush 并等待完成：会话结束、导入完成、设置变更、`Application` 收到 `onStop`（用 `ProcessLifecycleOwner` 或注册 `ActivityLifecycleCallbacks.onActivityStopped`）、重置数据。

启动加载：

1. 尝试解析主文件；成功且 `schemaVersion ≤ 当前` → 迁移 → 载入。
2. 主文件不存在但 `.bak` 存在 → 用备份（首次安装无文件时走种子）。
3. 主文件解析失败/IO 错误 → 尝试 `.bak`；备份有效则把备份复制回主文件并置状态 `error_data_restored`；备份也失败 → 把损坏主文件改名隔离为 `wordspace.corrupt-<ts>.json`（若存在），以空库 + 内置种子启动，置状态 `error_data_reset`，今日页显示可关闭的错误条与「重新导入词表」入口。
4. 任何写入失败捕获异常并通过状态条报 `error_storage_write`，内存继续可用，不崩溃。

### 10.9 Schema 版本与迁移

- 顶层 `schemaVersion: Int`，当前 `1`。
- `MIGRATIONS: List<Migration>`，每个 `Migration(fromVersion, block: (JSONObject) -> Unit)`；加载时若 `version < CURRENT`，按版本号顺序执行，每步后更新 `schemaVersion`，全部成功后立即原子落盘。
- 迁移必须有单测（构造 v1 样例 JSON → 迁移 → 断言）。
- 读到 `schemaVersion > CURRENT`（新版本数据回装）时不覆盖写、进入只读错误态 `error_unknown` 并提示升级，避免旧版本破坏新数据。
- 字段新增一律给默认值，不做破坏性重命名；包名从 `com.example.spacepro` 改为 `io.github.boulea7.wordspace` 不影响数据文件（文件在应用私有目录，全新包名视为新安装；参赛设备上以新包名安装即可，不需要迁移 starter 数据）。

---

## 11. 词表导入（CSV / TSV / Anki 纯文本）

### 11.1 入口与流程

入口：词库页 `decks_import`、首启屏 1 次按钮、设置页 `settings_import`。

流程（导入向导为 4 个子路由屏，主窗口内完成）：

1. **选文件**：`ACTION_OPEN_DOCUMENT`（`type="*/*"`，`EXTRA_MIME_TYPES` 含 `text/csv`、`text/tab-separated-values`、`text/plain`），拿到 `Uri` 后在 IO 线程读取字节（上限 5 MB；超过报 `import_error_too_large`）。不申请存储权限（SAF）。
2. **检测与解析**：自动识别编码、分隔符、格式、表头/指令行，产出 `ImportParseResult(rows, mapping, detected...)`；进入预览屏。
3. **预览与映射**：显示文件名、识别格式、编码（可手动改 UTF-8/GBK）、分隔符（可手动改）、词库名称输入（默认文件名去扩展名）、目标（默认「新建词库」；可选已有词库）、前 5 行卡片预览（按当前映射渲染成迷你卡）、行数统计（总数/可导入/无效）、列映射下拉（单词/释义必填；音标/例句/例句译文/标签可选，自动预选）。
4. **重复策略与导入**：检测重复后弹出重复选择（见 11.5）；点 `import_confirm` 在 IO 线程执行去重/写入/持久化；结果屏显示 `import_result_imported/skipped/invalid` 与 `import_result_open`（跳到新词库详情）。

### 11.2 编码检测

- 先看 BOM：`EF BB BF` → UTF-8；`FF FE`/`FE FF` → UTF-16LE/BE（MVP 解析器支持 UTF-16 解码但不重点测试）。
- 无 BOM：用 `Charset("UTF-8")` 的 `CharsetDecoder` 以 `CodingErrorAction.REPORT` 严格解码；成功即 UTF-8。
- 失败则用 `Charset.forName("GBK")` 解码（Android 内置 GBK 字符集）；再失败回退 UTF-8 替换解码并在预览屏提示手动选择编码（`import_error_encoding` 仅在用户未确认时阻断导入）。
- 预览屏提供编码切换（自动/UTF-8/GBK），切换后重新解析。

### 11.3 分隔符与格式自动检测

- 候选分隔符：Tab、逗号 `,`、分号 `;`、竖线 `|`。
- 取前 20 个非空、非 `#` 开头行，用简易状态机统计**引号外**的候选符出现次数（支持双引号包裹与 `""` 转义的 RFC4180 子集）；对每个候选计算「每行计数的最小值与一致性」得分，选得分最高且至少出现 1 次者。
- 扩展名先验：`.tsv` 默认 Tab，`.csv` 默认逗号，`.txt` 走检测（Anki 纯文本通常是 Tab）。用户可手动覆盖，覆盖后重新解析。
- 解析器为自研小函数（约 100 行 Kotlin，带单测）：处理引号、转义、字段内换行（引号内 `\n`）、`\r\n`；不引入第三方 CSV 库。

### 11.4 表头检测与列映射

首行（跳过 BOM 与空行）若每个单元格命中下表别名（归一化：去空格、小写、去括号说明），判定为表头并按别名自动映射；否则按位置映射并在预览屏让用户确认。

| 目标字段 | 表头别名（不区分大小写、含中英文） |
| --- | --- |
| `word`（必填） | `word`, `term`, `front`, `english`, `spelling`, `vocabulary`, `单词`, `英文`, `词汇`, `生词`, `正面` |
| `meaningZh`（必填） | `meaning`, `definition`, `back`, `translation`, `chinese`, `meaning_zh`, `释义`, `中文`, `意思`, `词义`, `翻译`, `背面`, `解释` |
| `ipa`（可选） | `ipa`, `phonetic`, `phonetics`, `phonetic symbol`, `音标`, `国际音标`, `发音` |
| `exampleEn`（可选） | `example`, `sentence`, `example_en`, `例句`, `英文例句`, `示例` |
| `exampleZh`（可选） | `example_translation`, `example_zh`, `sentence_translation`, `例句翻译`, `例句中文`, 例句译文 |
| `tags`（可选） | `tags`, `tag`, `标签` |

无表头时的位置默认：2 列 → `[word, meaningZh]`；3 列 → `[word, ipa, meaningZh]`；4 列 → `[word, ipa, meaningZh, exampleEn]`；更多列时前 4 列按此映射、其余忽略并提示。映射不允许两个字段选同一列；单词列与释义列未映射时「确认导入」禁用并提示。

### 11.5 Anki「Notes in Plain Text」

- 识别：`.txt` 且解析到 `#separator:` / `#html:` / `#tags column:` 指令行，或首行字段数为 2–6 且分隔符为 Tab 的无表头文本。
- 指令处理：`#separator:tab|comma|semicolon|pipe|space` 设置分隔符；`#html:true` 时对所有字段做 HTML 剥离（去标签、`&nbsp;`→空格、`&amp;` 等实体反转义）；`#tags column:N`（1 基）指定标签列，该列按空格拆分写入 `tags`，不进入卡片内容映射。
- 每条非指令、非空行是一张笔记；默认字段 1 → `word`、字段 2 → `meaningZh`，其余字段按 11.4 别名/位置尽量映射（Anki 导出通常无表头，映射在预览屏可改）。
- Anki 导出中的媒体引用（`[sound:...]`、`<img>`）在 `#html` 剥离后丢弃媒体标记本身，不尝试导入媒体（MVP 无媒体）。

### 11.6 预览、校验与重复处理

- 预览渲染前 5 行（按映射生成卡片正反面样式的迷你预览），并显示 `import_rows_total / import_rows_valid / import_rows_invalid`。
- 行校验：`word` 与 `meaningZh` trim 后非空；否则记为无效行，结果屏报跳过数；无效行不导入、不阻断其余行。单行错误在预览中可展开查看行号与原因（`import_error_no_word` 带 `{row}`）。
- 重复判定键：`normalizedWord = word.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")`。
  - **文件内重复**：同键多行，保留第一条，其余计入 `import_result_skipped`。
  - **目标词库内重复**：导入前统计目标 deck 中同键卡片数 `n`，弹出 `import_dup_title/body` 与三选一：
    1. `import_dup_skip` 跳过重复（默认推荐）；
    2. `import_dup_update` 覆盖内容：按匹配卡 id 更新内容字段（word/ipa/meaning/example/tags），**保留 SRS 进度**（state/ef/interval/due/错词标记）；
    3. `import_dup_keep` 全部导入：生成新 id，允许同词多张卡。
  - 新建词库目标时库内重复为 0，仍处理文件内重复。
- 限制：单文件 ≤ 5 MB、≤ 20,000 数据行；超过报 `import_error_too_large`。导入在 IO 线程分批写入仓库，完成后一次原子落盘；导入期间显示 `common_loading` 与进度（按行），可取消（取消则不写入任何卡片——先在内存构建结果，确认后才提交）。
- 导入成功后：若来自首启引导，返回引导屏 2 并选中新库；否则跳新词库详情，状态条显示结果摘要。

---

## 12. 双语字符串表（完整键表）

所有用户可见文案必须使用下表键（Kotlin 侧 `WordSpaceStrings` 数据类 + `WordSpaceStringsZh/En`，或等价的 `Map<String, String>`；Android 资源 `strings.xml` 只放 `app_name` 等系统必需项）。带 `{n}`/`{days}` 等占位符使用 `String.format` 或 Kotlin 模板，占位符顺序两语一致。默认语言 `zh-CN`；切换即时生效（控制器 `locale` 状态驱动重组，与模板 `StarterStrings` 同模式）。

### 12.1 全局与导航

| Key | 简体中文 | English |
| --- | --- | --- |
| `app_name` | 空间单词卡 | WordSpace |
| `app_tagline` | 在空间里，把单词真正记住 | Words that stick — in your own spatial study room. |
| `common_confirm` | 确认 | Confirm |
| `common_cancel` | 取消 | Cancel |
| `common_close` | 关闭 | Close |
| `common_back` | 返回 | Back |
| `common_retry` | 重试 | Retry |
| `common_done` | 完成 | Done |
| `common_skip` | 跳过 | Skip |
| `common_delete` | 删除 | Delete |
| `common_save` | 保存 | Save |
| `common_loading` | 加载中… | Loading… |
| `common_on` | 开 | On |
| `common_off` | 关 | Off |
| `common_optional` | 可选 | Optional |
| `common_seconds` | {n} 秒 | {n}s |
| `common_minutes` | {n} 分钟 | {n} min |
| `common_days` | {n} 天 | {n} d |
| `nav_today` | 今日 | Today |
| `nav_decks` | 词库 | Decks |
| `nav_mistakes` | 错词本 | Mistakes |
| `nav_stats` | 统计 | Stats |
| `nav_settings` | 设置 | Settings |
| `action_open_stats_window` | 打开统计窗 | Open stats window |
| `action_close_stats_window` | 关闭统计窗 | Close stats window |
| `action_toggle_language` | 切换语言 | Switch language |
| `status_ready` | 准备就绪 | Ready |
| `status_saved` | 进度已自动保存 | Progress saved automatically |
| `status_locale_zh` | 已切换为简体中文 | Switched to Simplified Chinese |
| `status_locale_en` | 已切换为 English | Switched to English |

### 12.2 首次引导

| Key | 简体中文 | English |
| --- | --- | --- |
| `ob_welcome_body` | 2100 张词卡已经随应用装好——四级核心 1000 张、六级核心 800 张、日常高频 300 张。不用注册账号，应用不联网；你的学习记录只存在这台头显里。 | 2,100 word cards come built in — 1,000 CET-4 core words, 800 CET-6 core words and 300 everyday words. No account and no internet connection; your progress stays on this headset. |
| `ob_start` | 下一步 | Continue |
| `ob_import_first` | 先导入我的词表 | Import my own list first |
| `ob_step_deck` | 第一步 · 选择词库 | Step 1 · Choose a deck |
| `ob_step_count` | 第二步 · 每日新词 | Step 2 · New words per day |
| `ob_step_ready` | 第三步 · 开始学习 | Step 3 · Start studying |
| `ob_deck_hint` | 三个词库都按考试频率和日常使用筛选。默认选中「CET-4 核心词」，适合系统打基础；以后随时能在「词库」里切换、同时启用多个词库。你也可以现在导入自己的 CSV / TSV 词表。 | The three decks are built from exam frequency and everyday usage. CET-4 Core is selected by default — a good place to start. You can switch decks or enable several at any time in Decks. You can also import your own CSV / TSV list right now. |
| `ob_new_hint` | 选一个你能坚持的量。新词和到期复习排在一起：每张卡都会按你回忆的程度，在合适的时间自动回来——记得越牢，间隔越久。 | Choose a pace you can keep. New words and due reviews are scheduled together: each card comes back at the right moment based on how well you remembered it — the stronger the memory, the longer the gap. |
| `ob_limit_light` | 10 个 · 轻松 | 10 · Light |
| `ob_limit_recommended` | 20 个 · 推荐 | 20 · Recommended |
| `ob_limit_standard` | 30 个 · 标准 | 30 · Standard |
| `ob_limit_intensive` | 50 个 · 冲刺 | 50 · Intensive |
| `ob_begin` | 开始今日学习 | Start today's session |
| `ob_back` | 上一步 | Back |
| `ob_ready_body` | 翻面后按记住的程度选一档：重来（1）完全没记住，1 分钟后再练；困难（2）想了很久才想起，很快会再出现；良好（3）正常回忆，10 分钟后进入下一步；简单（4）一眼认出，4 天后再见。一张卡累计两次「重来」会自动进入错词本，连续三次通过就自动移出。 | After flipping, rate how well you remembered: Again (1) — you did not remember it, back in under a minute; Hard (2) — you struggled, it returns soon; Good (3) — you recalled it normally, next step in 10 minutes; Easy (4) — you knew it instantly, back in 4 days. Two Again grades send a card to your Mistake book; three consecutive passes move it out. |
| `ob_offline_helper` | 全程离线 · 无登录 · 无广告 · 开源（Apache-2.0） | Fully offline · No sign-in · No ads · Open source (Apache-2.0) |
| `ob_language_label` | 界面语言 | Interface language |

> 注：死键 `ob_welcome_title`（旧「欢迎使用空间单词卡 / Welcome to WordSpace」）已在 uiux_r3 问题 12 中从 `WordSpaceCopy` 接口与 ZH/EN 实现删除；引导首屏品牌区使用 `app_name` + `app_tagline`。

### 12.3 今日页

| Key | 简体中文 | English |
| --- | --- | --- |
| `today_title` | 今日 | Today |
| `today_streak` | 连续学习 {days} 天 | {days}-day streak |
| `today_streak_zero` | 今天开始第一天 | Start your first day today |
| `today_due_review` | 到期复习 | Due reviews |
| `today_new_words` | 今日新词 | New words |
| `today_mistake_cards` | 错词 | Mistakes |
| `today_progress_label` | 今日进度 | Today's progress |
| `today_deck_label` | 当前词库 | Active deck |
| `today_daily_caps` | 新词 {new}/{newCap} · 复习 {review}/{reviewCap} | New {new}/{newCap} · Reviews {review}/{reviewCap} |
| `today_start` | 开始今日学习 | Start today's session |
| `today_resume` | 继续学习（剩余 {n} 张） | Resume ({n} cards left) |
| `today_practice_mistakes` | 练习错词（{n}） | Practice mistakes ({n}) |
| `today_open_stats` | 打开实时统计窗 | Open live stats window |
| `today_estimate` | 预计约 {minutes} 分钟 | About {minutes} min |
| `today_all_done_title` | 今日任务已完成 | Today's goals complete |
| `today_all_done_body` | 新词和到期复习都已完成。下一张卡片会按记忆节奏到期，也可以现在练习错词。 | All new words and due reviews are done. The next card returns on its schedule, or practice mistakes now. |
| `today_all_done_mistakes` | 去错词本看看 | Open mistake book |

### 12.4 学习会话

| Key | 简体中文 | English |
| --- | --- | --- |
| `session_title` | 学习 | Study |
| `session_progress` | {done} / {total} | {done} / {total} |
| `session_end` | 结束 | End |
| `session_end_confirm_title` | 结束本次学习？ | End this session? |
| `session_end_confirm_body` | 本次已评级 {graded} 张，所有进度已保存。 | {graded} cards graded this session; all progress is saved. |
| `session_end_confirm_end` | 结束并查看总结 | End and see summary |
| `session_end_confirm_continue` | 继续学习 | Keep studying |
| `card_hint_flip` | 注视卡片高亮后捏合翻面，也可以点「显示答案」 | Look at the card until it highlights, then pinch — or tap Show answer |
| `card_hint_grade` | 翻面后选择记忆程度 | Rate your recall after flipping |
| `card_ipa_format` | /{ipa}/ | /{ipa}/ |
| `card_speak_word` | 朗读单词 | Pronounce word |
| `card_speak_example` | 朗读例句 | Read example sentence |
| `card_meaning_label` | 释义 | Meaning |
| `card_example_label` | 例句 | Example |
| `card_front_badge` | 单词 | Word |
| `card_back_badge` | 释义与例句 | Meaning & example |
| `grade_again` | 重来 | Again |
| `grade_hard` | 困难 | Hard |
| `grade_good` | 良好 | Good |
| `grade_easy` | 简单 | Easy |
| `grade_preview_1m` | 1 分钟后 | 1 min |
| `grade_preview_10m` | 10 分钟后 | 10 min |
| `grade_preview_1d` | 1 天后 | 1 day |
| `grade_preview_4d` | 4 天后 | 4 days |
| `grade_preview_min` | {n} 分钟后 | {n} min |
| `grade_preview_day` | {n} 天后 | {n} days |
| `grade_desc_again` | 没记住，1 分钟后重学，并计入错词 | Forgot; relearn in 1 minute; counts toward mistakes |
| `grade_desc_hard` | 记住了，但很吃力 | Correct with difficulty |
| `grade_desc_good` | 正常回忆起来 | Recalled normally |
| `grade_desc_easy` | 轻松记住 | Perfect recall |
| `session_wait_title` | 学习步等待 | Learning-step wait |
| `session_wait_body` | 这张卡进入短复习步，{seconds} 秒后自动回来。 | This card is in a short learning step and returns in {seconds} seconds. |
| `session_wait_continue` | 结束本次 | End session |
| `tts_unavailable` | 系统语音不可用：请在系统设置中安装离线语音数据。 | System TTS unavailable: install offline voice data in system settings. |
| `tts_speaking` | 正在朗读… | Speaking… |
| `session_summary_title` | 本次学习总结 | Session summary |
| `summary_graded` | 评级卡片 | Cards graded |
| `summary_new` | 新学单词 | New words |
| `summary_review` | 复习卡片 | Reviews |
| `summary_again` | 重来次数 | Again count |
| `summary_pass_rate` | 通过比例 | Pass rate |
| `summary_duration` | 学习时长 | Study time |
| `summary_streak` | 连续学习 | Streak |
| `summary_next_due` | 下一张到期 | Next due |
| `summary_back_today` | 返回今日 | Back to Today |
| `summary_view_stats` | 查看统计 | View statistics |
| `summary_practice_mistakes` | 练习错词（{n}） | Practice mistakes ({n}) |
| `summary_empty_title` | 没有可学习的卡片 | No cards to study |
| `summary_empty_body` | 当前没有到期卡片。可以导入新词表，或稍后再来。 | No cards are due. Import a list or come back later. |

### 12.5 词库与卡片详情

| Key | 简体中文 | English |
| --- | --- | --- |
| `decks_title` | 词库 | Decks |
| `decks_section_bundled` | 内置词库 | Bundled decks |
| `decks_section_imported` | 我导入的词库 | Imported decks |
| `decks_active_badge` | 学习中 | Active |
| `decks_use` | 使用此词库 | Use this deck |
| `decks_progress_line` | 已学 {learned}/{total} · 到期 {due} | {learned}/{total} learned · {due} due |
| `decks_import` | 导入词表 | Import list |
| `decks_import_hint` | 支持 CSV、TSV、Anki 纯文本；自动识别编码与分隔符 | CSV, TSV and Anki plain text; encoding and delimiter auto-detected |
| `decks_back` | 返回词库 | Back to decks |
| `deck_detail_cards` | {n} 张卡片 | {n} cards |
| `deck_detail_search` | 搜索单词或释义 | Search word or meaning |
| `deck_detail_empty_search` | 没有匹配的卡片 | No matching cards |
| `deck_detail_reset` | 重置本词库进度 | Reset deck progress |
| `deck_detail_reset_confirm` | 重置「{name}」的全部学习进度？卡片内容保留，相关统计记录会清除。 | Reset all progress for "{name}"? Card content is kept; related history is cleared. |
| `deck_detail_delete` | 删除词库 | Delete deck |
| `deck_detail_delete_confirm` | 删除「{name}」及其学习记录？此操作不可撤销。 | Delete "{name}" and its progress? This cannot be undone. |
| `card_detail_title` | 卡片详情 | Card detail |
| `card_detail_state` | 学习状态 | Status |
| `state_new` | 未学习 | New |
| `state_learning` | 学习中（1/10 分钟步） | Learning (1/10 min steps) |
| `state_review` | 复习中 | Review |
| `state_relearning` | 重学中 | Relearning |
| `card_detail_ef` | 难度系数 EF | Ease factor |
| `card_detail_interval` | 当前间隔 | Current interval |
| `card_detail_due` | 下次到期 | Next due |
| `card_detail_lapses` | 重来次数 | Again count |
| `card_detail_mistake` | 错词本状态 | Mistake book |
| `card_detail_in_book` | 在错词本中 | In mistake book |
| `card_detail_not_in_book` | 不在错词本 | Not in mistake book |
| `card_detail_recent_logs` | 最近评级 | Recent reviews |
| `card_detail_reset_card` | 重置此卡进度 | Reset card progress |
| `card_detail_no_logs` | 还没有评级记录 | No reviews yet |

### 12.6 错词本

| Key | 简体中文 | English |
| --- | --- | --- |
| `mistakes_title` | 错词本 | Mistake book |
| `mistakes_rule` | 规则：一张卡累计被评「重来」2 次进入错词本；进入后连续 3 次评为困难/良好/简单即移出。 | Rule: a card enters after 2 Again grades; it leaves after 3 consecutive passes (Hard/Good/Easy). |
| `mistakes_count` | {n} 张错词 | {n} mistake cards |
| `mistakes_practice_due` | 练习到期错词（{n}） | Practice due mistakes ({n}) |
| `mistakes_practice_all` | 练习全部错词（{n}） | Practice all mistakes ({n}) |
| `mistakes_empty_title` | 错词本是空的 | Mistake book is empty |
| `mistakes_empty_body` | 学习时被评「重来」两次的卡片会自动进入这里，方便集中攻克。 | Cards graded Again twice appear here automatically for focused review. |
| `mistakes_due_empty_title` | 今天没有到期错词 | No mistake cards due today |
| `mistakes_due_empty_body` | 可以练习全部错词，或继续今日学习。 | Practice all mistakes, or continue today's session. |
| `mistakes_removed_toast` | 连续通过 3 次，已移出错词本 | Removed after 3 consecutive passes |
| `mistakes_row_meta` | {ipa} · {meaning} | {ipa} · {meaning} |

### 12.7 统计与第二窗口

| Key | 简体中文 | English |
| --- | --- | --- |
| `stats_title` | 统计 | Statistics |
| `stats_window_title` | 实时学习看板 | Live study board |
| `stats_window_today` | 今日 | Today |
| `stats_window_remaining` | 剩余可学 | Remaining |
| `stats_window_grades` | 本轮评级 | Session grades |
| `stats_window_streak` | 连续天数 | Streak |
| `stats_streak` | 连续学习（天） | Day streak |
| `stats_total_studied` | 累计学习卡片 | Total cards studied |
| `stats_total_reviews` | 累计评级 | Total reviews |
| `stats_retention` | 近 30 天保持率 | Retention (30 days) |
| `stats_retention_hint` | 近 30 天复习中未评「重来」的比例 | Share of reviews in last 30 days not graded Again |
| `stats_retention_sample_low` | 样本不足（少于 20 次） | Not enough samples (fewer than 20) |
| `stats_grade_distribution` | 评级分布 | Grade distribution |
| `stats_last7` | 近 7 天评级 | Last 7 days |
| `stats_last30` | 近 30 天 | Last 30 days |
| `stats_calendar` | 学习日历（近 18 周） | Study calendar (last 18 weeks) |
| `stats_deck_progress` | 词库进度 | Deck progress |
| `stats_empty_title` | 还没有统计数据 | No statistics yet |
| `stats_empty_body` | 完成第一次学习后，这里会出现你的复习记录。 | Your review history will appear after your first session. |
| `weekday_1` | 一 | Mon |
| `weekday_2` | 二 | Tue |
| `weekday_3` | 三 | Wed |
| `weekday_4` | 四 | Thu |
| `weekday_5` | 五 | Fri |
| `weekday_6` | 六 | Sat |
| `weekday_7` | 日 | Sun |

### 12.8 设置

| Key | 简体中文 | English |
| --- | --- | --- |
| `settings_title` | 设置 | Settings |
| `settings_section_language` | 语言 | Language |
| `settings_lang_zh` | 简体中文 | 简体中文 |
| `settings_lang_en` | English | English |
| `settings_section_tts` | 发音 | Pronunciation |
| `settings_auto_tts` | 卡片出现时自动朗读单词 | Auto-speak word when a card appears |
| `settings_tts_rate` | 朗读语速 | Speech rate |
| `settings_rate_slow` | 慢（0.8×） | Slow (0.8×) |
| `settings_rate_normal` | 标准（1.0×） | Normal (1.0×) |
| `settings_rate_fast` | 快（1.2×） | Fast (1.2×) |
| `settings_tts_test` | 试听发音 | Test pronunciation |
| `settings_section_study` | 学习节奏 | Study pace |
| `settings_new_limit` | 每日新词上限 | Daily new-word limit |
| `settings_review_limit` | 每日复习上限 | Daily review limit |
| `settings_limit_unit` | {n} 个/天 | {n}/day |
| `settings_section_display` | 显示与无障碍 | Display & accessibility |
| `settings_reduce_transparency` | 减少透明度（实底界面） | Reduce transparency (opaque surfaces) |
| `settings_larger_text` | 更大文字 | Larger text |
| `settings_text_standard` | 标准（1.0×） | Standard (1.0×) |
| `settings_text_large` | 较大（1.15×） | Large (1.15×) |
| `settings_text_xlarge` | 特大（1.3×） | Extra large (1.3×) |
| `settings_reduce_motion` | 减少动效 | Reduce motion |
| `settings_section_data` | 数据与隐私 | Data & privacy |
| `settings_offline_note` | 所有数据只保存在本设备；应用不联网、不登录、不收集数据。 | All data stays on this device. The app is offline, has no login and collects no data. |
| `settings_import` | 导入词表 | Import a list |
| `settings_reset_all` | 清空全部数据 | Erase all data |
| `settings_reset_confirm_title` | 清空全部数据？ | Erase all data? |
| `settings_reset_confirm_body` | 将删除全部学习记录、设置和导入的词库；内置词库恢复为初始状态。此操作不可撤销。 | All progress, settings and imported decks will be deleted; bundled decks reset. This cannot be undone. |
| `settings_reset_confirm_button` | 全部清空 | Erase everything |
| `settings_replay_onboarding` | 重新查看首次引导 | Replay first-run guide |
| `settings_about` | 关于 | About |
| `settings_version` | 版本 {version} | Version {version} |
| `settings_license` | 开源许可：Apache License 2.0 | Open source: Apache License 2.0 |
| `settings_repo` | 源代码仓库 | Source repository |
| `settings_privacy` | 隐私说明 | Privacy |

### 12.9 导入向导与错误

| Key | 简体中文 | English |
| --- | --- | --- |
| `import_title` | 导入词表 | Import deck |
| `import_choose_file` | 选择 CSV / TSV / TXT 文件 | Choose a CSV / TSV / TXT file |
| `import_file_label` | 文件 | File |
| `import_encoding` | 编码 | Encoding |
| `import_encoding_auto` | 自动检测 | Auto-detect |
| `import_encoding_utf8` | UTF-8 | UTF-8 |
| `import_encoding_gbk` | GBK | GBK |
| `import_delimiter` | 分隔符 | Delimiter |
| `import_delimiter_auto` | 自动检测 | Auto |
| `import_delimiter_comma` | 逗号（,） | Comma (,) |
| `import_delimiter_tab` | 制表符（Tab） | Tab |
| `import_delimiter_semicolon` | 分号（;） | Semicolon (;) |
| `import_delimiter_pipe` | 竖线（\|） | Pipe (\|) |
| `import_format` | 识别格式 | Detected format |
| `import_format_table` | 表格（CSV/TSV） | Table (CSV/TSV) |
| `import_format_anki` | Anki 纯文本 | Anki plain text |
| `import_dest` | 导入到 | Import to |
| `import_dest_new` | 新建词库 | New deck |
| `import_deck_name` | 词库名称 | Deck name |
| `import_preview` | 预览（前 5 行） | Preview (first 5 rows) |
| `import_rows_total` | 共 {n} 行 | {n} rows total |
| `import_rows_valid` | 可导入 {n} 条 | {n} valid |
| `import_rows_invalid` | 无效 {n} 条 | {n} invalid |
| `import_mapping` | 列映射 | Column mapping |
| `import_map_word` | 单词列 | Word column |
| `import_map_ipa` | 音标列（可选） | IPA column (optional) |
| `import_map_meaning` | 释义列 | Meaning column |
| `import_map_example` | 例句列（可选） | Example column (optional) |
| `import_map_example_zh` | 例句译文列（可选） | Example translation column (optional) |
| `import_dup_title` | 发现重复单词 | Duplicate words |
| `import_dup_body` | 目标词库中已有 {n} 个相同单词；文件内重复另行计数。 | {n} duplicate words exist in the destination deck; in-file duplicates are counted separately. |
| `import_dup_skip` | 跳过重复（推荐） | Skip duplicates (recommended) |
| `import_dup_update` | 覆盖内容，保留进度 | Update content, keep progress |
| `import_dup_keep` | 全部导入 | Import all |
| `import_confirm` | 确认导入 | Import |
| `import_result_title` | 导入完成 | Import complete |
| `import_result_imported` | 已导入 {n} 张卡片 | Imported {n} cards |
| `import_result_skipped` | 跳过重复 {n} 条 | Skipped {n} duplicates |
| `import_result_invalid` | 跳过无效行 {n} 条 | Skipped {n} invalid rows |
| `import_result_open` | 查看词库 | View deck |
| `import_error_unreadable` | 文件无法读取，请重新选择。 | Cannot read the file. Please choose it again. |
| `import_error_empty` | 没有解析到有效卡片，请检查文件格式与列映射。 | No valid cards parsed. Check the format and column mapping. |
| `import_error_encoding` | 编码无法自动识别，请手动选择 UTF-8 或 GBK。 | Encoding could not be detected; choose UTF-8 or GBK manually. |
| `import_error_too_large` | 文件过大：上限 5 MB、20,000 行。 | File too large: limit 5 MB / 20,000 rows. |
| `import_error_no_word` | 第 {row} 行缺少单词或释义，已跳过。 | Row {row} missing word or meaning; skipped. |
| `error_storage_write` | 数据保存失败，已保留上一份备份。 | Failed to save data; the previous backup was kept. |
| `error_data_restored` | 主数据文件损坏，已从备份恢复。 | Main data file was corrupted; restored from backup. |
| `error_data_reset` | 数据无法读取，已创建新的空库；损坏文件已留存。 | Data unreadable; a fresh library was created and the corrupt file kept. |
| `error_unknown` | 出现未知问题，请重试或重启应用。 | Something went wrong; retry or restart the app. |

### 12.10 无障碍语义

| Key | 简体中文 | English |
| --- | --- | --- |
| `a11y_tab` | {label} 标签页 | {label} tab |
| `a11y_card_front` | 单词卡片：{word}，音标 {ipa}。注视或聚焦后捏合翻面。 | Word card: {word}, {ipa}. Look or focus, then pinch to flip. |
| `a11y_card_back` | 释义卡片：{meaning}。 | Meaning card: {meaning}. |
| `a11y_grade_button` | {grade}，{interval}，快捷键 {key} | {grade}, {interval}, shortcut {key} |
| `a11y_progress` | 学习进度 {done}，共 {total} | Study progress {done} of {total} |
| `a11y_stats_chart` | 近七天学习柱状图，最高 {max} 张 | Last 7 days study bar chart, max {max} cards |

资源文件：`app/src/main/res/values/strings.xml` 与 `values-zh-rCN/strings.xml` 的 `app_name` = `空间单词卡`；`values-en/strings.xml` 的 `app_name` = `WordSpace`。其余文案不进 Android 资源，统一由键表驱动（便于双语完整对齐与单测校验键齐全）。

---

## 13. 视觉规范

### 13.1 窗口与尺寸（dp，与模板 Manifest/Token 对齐）

| 项 | 值 | 依据 |
| --- | --- | --- |
| 主窗口默认尺寸 | 1120 × 680 dp（Planar，`worldscaletype=1`，`materialbackground=1`） | 模板 Manifest 已配置；约 16:9，接近 HIG 1280×720pt 画布 |
| 主窗口建议最小尺寸 | 960 × 600 dp（布局在更小宽度降级为 2×2 评级网格） | 保证四按钮与卡片可读 |
| 第二统计窗默认尺寸 | 520 × 720 dp（Planar 竖版） | 看板内容密度 |
| 学习主卡 | 760 × 470 dp（宽×高），最小高 420；窄窗 `fillMaxWidth−48` | 正前方 1.5–2m 视距下主词约占视野舒适比例 |
| 卡片圆角 | 32 dp（`RadiusWindow`） | 同心圆角体系（glass v1 `--r-window`） |
| 内卡/分组面板 | 24 dp（`RadiusPanel`） | glass v1 `--r-panel`（旧模板值 22 已对齐 v1） |
| 列表行 | 18 dp（`RadiusRow`） | glass v1 `--r-row` |
| 按钮/输入控件圆角 | 16 dp（`RadiusControl`） | 模板 Token / v1 `--r-control` |
| 图标钮/小磁贴 | 14 dp（`RadiusIcon`） | glass v1 `--r-icon` |
| 胶囊/Ornament/芯片 | 999 dp（`RadiusPill`） | 模板 Token |
| 反光边宽度 | 1.5 dp（`RimWidth` + `EdgeLight` 渐变画笔） | glass v1 `--rim-width` |
| 窗口内边距 | 24 dp（`WindowPadding`） | 模板 Token |
| 卡片内边距 | 20 dp（`CardPadding`） | 模板 Token |
| 控件间距 | 16 dp（`GapMin`） | HIG 16pt margin |
| 破坏性操作隔离 | 24 dp（`DestructiveGap`） | 模板 Token |
| 区块间距 | 24 dp（`SectionGap`） | 模板 Token |
| 最小热区 | 60 × 60 dp（`spatialHitTarget()`） | HIG 60pt / SP-ERG-001 |
| 评级按钮 | 168 × 76 dp（最小） | 双行文案 + 眼手瞄准 |
| 图标按钮（喇叭/窗口/语言） | 64 × 64 dp 视觉，热区 ≥60 | 超过下限 |
| 一行文字按钮上限 | 常规页面 ≤2 个文字按钮/行；评级行 4 个为任务核心控件，按 7.4 宽度与换行规则豁免 | HIG Layout |

### 13.2 字阶（sp，Medium 起，避免 Micro-OLED 细字重闪烁）

在 `SpatialTokens` 现有 `DisplaySize=34 / TitleSize=22 / BodySize=17 / MetaSize=15` 基础上扩展：

| Token | 字号/字重 | 用途 |
| --- | --- | --- |
| `WordHeroSize`（新增） | 44 sp / SemiBold | 卡片正面主词（长词降级 36/30） |
| `HeroMeaningSize`（新增） | 28 sp / SemiBold | 卡片背面中文释义 |
| `DisplaySize` | 34 sp / SemiBold | 页面标题（今日/词库等） |
| `TitleSize` | 22 sp / SemiBold | 区块标题、对话框标题 |
| `CardWordSize`（新增） | 19 sp / SemiBold | 评级按钮主文案、例句英文 |
| `BodySize` | 17 sp / Medium | 正文、按钮、列表主文本 |
| `MetaSize` | 15 sp / Medium | 音标、辅助说明、预览间隔、状态条 |
| 行高 | 正文 ≥1.4；例句 1.45；主词 1.15 | 长文不挤 |

大字号档通过覆盖 `LocalDensity` 的 `fontScale = 1.0 / 1.15 / 1.3` 实现（所有 sp 等比放大），布局用 `weight`/滚动/换行适配，禁止固定高度裁切文字。

### 13.3 颜色（白瓷液态玻璃 v1 暖纸色板，落地 `pico-design-lab/glass/v1/tokens.css`）

唯一令牌源是 `app/src/main/kotlin/io/github/boulea7/wordspace/tokens/WordSpaceTokens.kt`
（对象 `WordSpaceTokens` + `wsGlassSurface()`）；历史屏幕成员名（`TextPrimary`、
`AccentSurface`、`GlassSurface` 等）全部保留，取值整体切换到 glass/v1，屏幕结构不改。

```kotlin
// 纸面色板（暖奶油，不用纯白压彩色透视）
val Paper0 = Color(0xFFF4F1EA)          // 页面兜底纸色
val Paper1 = Color(0xFFFAF8F3)          // 最浅奶白（实底卡片）
val Paper2 = Color(0xFFFFFDF8)          // 最高亮纸面（模态/阅读面实底）
val Ink1   = Color(0xFF23201A)          // 主文字 / 主 CTA 深面：暖近黑
val Ink2   = Color(0xFF4C463C)          // 次文字
val Ink3   = Color(0xFF6B6354)          // 弱文字（86% 奶白玻璃压最暗房间底 ≥5.5:1）
val Ink4   = Color(0xFF746B5A)          // 占位符（≥4.5:1）
val InkOnDark = Color(0xFFFBF7EF)        // 深底上的奶白文字（主按钮恒定，不随强调反转）

// 单一陶土强调（只用于当前阶段点 / 选中徽标 / 聚焦边等关键状态）
val Clay = Color(0xFFC05F3C); val ClayStrong = Color(0xFFA84E2E)
val ClaySoft = Color(0x1FC05F3C); val ClayInk = Color(0xFFFFF8F2)

// 玻璃四层材质（ARGB 由 CSS rgba 1:1 转换）
val GlassWindow       = Color(0xDBFCFAF5) // 主阅读窗 rgba(252,250,245,.86)
val GlassElevated     = Color(0xF0FDFBF7) // 学习卡/对话框/详情 = GlassWindowStrong .94
val GlassSurface      = Color(0xB8FFFDF8) // WsPanel/行卡/次级钮 = GlassCard .72
val GlassPill         = Color(0x9EFAF7F0) // 底部 Augment 胶囊/铬件 rgba(250,247,240,.62)
val GlassScrim        = Color(0x423A3226) // 模态暖黑遮罩 rgba(58,50,38,.26)
val Hairline          = Color(0x245E5240) // 暖灰发丝线 rgba(94,82,64,.14)
val HairlineStrong    = Color(0x385E5240) // .22；RimHairline 取此值供实底降级
val ChartTrack        = Color(0xFFE6E1D8) // v1 track 复合到暖纸面的不透明暖灰
val ChartFill         = Ink1              // 进度/图表主色（暖墨）

// 语义四档（评级按钮 / Badge / 统计分布）
val AccentSurface = Ink1;  val AccentInk = InkOnDark   // 良好 / 每屏唯一主 CTA：暖近黑 + 奶白（15.2:1）
val OkSurface   = Color(0xFFE7EDE1); val OkInk   = Color(0xFF336349) // 简单：桉绿柔底 + 深绿字
val WarnSurface = Color(0xFFF7ECD8); val WarnInk = Color(0xFF7A4E0D)  // 困难：暖琥珀柔底 + 加深琥珀字
val DangerSurface = Color(0xFFF7E5E0); val DangerInk = Color(0xFF96392F) // 重来：陶粉柔底 + 砖红字
```

对比度验收（glass/v1 token 核算 + 本应用柔底复合）：`AccentInk` on `AccentSurface` ≈ 15.2:1；
`TextPrimary` on `GlassWindow` ≈ 15:1；`TextSecondary`（#4C463C）≈ 7.5:1；`TextMuted`（#6B6354）
在 86% 奶白玻璃混合面上 ≥5.5:1；`OkInk` on `OkSurface` ≈ 5.7:1；`DangerInk` on `DangerSurface` ≈ 5.9:1；
`WarnInk` on `WarnSurface` ≈ 6.0:1。任何新增文字色必须 ≥4.5:1（大字号 19sp SemiBold 可按大文本
3:1，但本应用统一按 4.5 设计）。陶土 `Clay` 上的图标按非文本对比 ≥3:1（实测 4.04:1）。

等级配色不仅靠颜色：四个按钮都有文字标签 + 间隔文案 + 快捷键数字；统计分布条每段带文字计数。

### 13.4 白色液体玻璃与「无黑边」实现

- 窗口层优先使用 PICO 系统 Cloud Crystal 材质（Manifest `materialbackground=1`）；应用内面板统一用 `WordSpaceTokens.wsGlassSurface(shape, fill, opaque)`（glass/v1 配方）：暖调三层阴影的 Compose 映射（`shadow(8dp, …, ambient/spot = 0x4D423626)` 暖棕 tint）→ `clip` → 半透暖奶白填充（主窗 `GlassWindow` 86% / 强面 `GlassElevated` 94%）→ `FaceLight` 左上柔光箱 + 右下暖反弹渐变 → **1.5dp `EdgeLight` v1 反光渐变边**（停止序列 98% 白 → 72% → 18% → 5% 中段近透明 → 30% → 82% 暖白收光，138° 语义）。这就是本项目的「白瓷液态玻璃 v1」落地：不使用高成本 backdrop shader / SVG 折射（空间合成路径兼容性与功耗风险，见 avp 报告路径 C），玻璃感由暖调半透明、渐变光学边、非对称高光与暖投影表达；真实模糊/折射由 PICO 窗口系统材质承担，Compose 令牌只编码填充/光边/阴影。
- 页面内分组卡片 `WsPanel` / `wsFlatCard` 不叠反光环，使用内卡 tier `GlassSurface`（72% 暖奶白）+ 1dp `Hairline`（`rgba(94,82,64,.14)` 暖灰发丝线），与承载面形成亮度/材质差。
- 铁律：
  1. 全工程禁止 `Color.Black`、`#000000`、`#111111`、`#1F2937` 等实色深描边用于边框（Lint/grep 门禁，无障碍高对比模式除外且只能用 `RimHairline` 级别暖发丝）；
  2. 一个视图层级只有一层玻璃承载面（`wsGlassSurface`），内部卡片用更高不透明度白/亮度差 + 发丝线区分，不叠第二层反光玻璃（no glass-on-glass）；
  3. 单一光源左上 138°：所有高光、反光边、投影方向一致（阴影 tint 统一暖棕 `#423626` 系）；
  4. 大面积底板用暖纸 `#F4F1EA/#FAF8F3` 而非全屏峰值 `#FFFFFF`，最高亮纸白 `#FFFDF8` 只用于强阅读面/实底卡片与高光；
  5. 不使用 AI 风紫蓝渐变背景、不使用 emoji 作为功能图标；图标统一用 PICO `PicoIcons` 或自绘 24dp 线性矢量（描边 1.8–2dp、圆角端点，描边色取 `TextPrimary` 令牌）。
- 强调色纪律：陶土 `Clay #C05F3C` 是唯一品牌强调，只出现在 Onboarding 当前步骤点/选中词库对勾徽标、TextField 聚焦边与光标等关键状态；主 CTA 与评级「良好」保持暖近黑 `Ink1 #23201A` + 奶白文字（对应 v1 `.gk-btn--primary`），不把所有主按钮改成陶土。
- `reduceTransparency=true`（设置「减少透明度」）时所有 `wsGlassSurface(opaque=true)`：面填充实色（填充 RGB 不透明化，得到 `#FCFAF5/#FDFBF7/#FAF7F0` 同系暖纸实底；`WsPanel` 用 `OpaquePanel #FFFDF8`），边框退为 `RimHairline`（`rgba(94,82,64,.22)` 1dp 暖灰发丝边）；选择持久化到 JSON Settings。

### 13.5 间距令牌

`space_4=4dp`（图标与文字微调）、`space_8=8dp`、`space_12=12dp`、`space_16=GapMin`（控件间）、`space_20=CardPadding`、`space_24=WindowPadding/SectionGap/DestructiveGap`、`space_32`（大区块）、`space_40`（页顶留白）。所有布局只引用令牌，不写魔法数（热区/圆角同理）。

### 13.6 动效

- 统一 `SpatialTokens.contentSpring()`（`DampingRatioNoBouncy` + `StiffnessMediumLow`）；页面/卡片过渡 220–320ms；hover 反馈 120–160ms；翻面 320ms。
- 只做透明度、位移（≤8dp）、Y 轴翻转与 rim/阴影变化；不做弹性缩放、不做自动循环动画、不做视差跟随。
- `reduceMotion=true` 或系统减弱动效时：翻转改淡入淡出（150ms），位移/弹簧全部取消。
- 触觉只在提交时触发（沿用 `SpatialHapticFeedback` 三档：`commitPinch`/`confirmSelection`/`destructiveConfirm`），hover 与射线扫过零震动。

---

## 14. 空状态与错误状态

每个列表/页面必须有完整五态（加载、空、错误、正常、完成），空态不是空白页：

| 场景 | 文案键 | 内容与动作 |
| --- | --- | --- |
| 词库列表（理论上总有内置库） | — | 内置 3 库恒定存在；导入区为空时显示导入说明与按钮 |
| 词库搜索无结果 | `deck_detail_empty_search` | 「没有匹配的卡片」+ 清除搜索词按钮 |
| 词库详情卡片列表 | `common_loading` | 首次打开从内存库过滤，无网络加载；大数据量用 LazyColumn，不显示骨架屏超过 100ms |
| 错词本为空 | `mistakes_empty_title/body` | 插画位用简洁线性卡图；主按钮 `today_start`（去今日学习） |
| 错词到期为空但有全部错词 | `mistakes_due_empty_title/body` | 按钮 `mistakes_practice_all` |
| 统计无数据 | `stats_empty_title/body` | 主按钮去今日学习；图表区不渲染空坐标 |
| 今日队列空（完成态） | `today_all_done_title/body` | 计数 + 「去错词本」「打开统计窗」 |
| 会话启动时无卡 | `summary_empty_title/body` | 返回今日 / 去导入 |
| TTS 不可用 | `tts_unavailable` | 状态条常驻提示；喇叭可重试；学习流程不阻断 |
| 导入文件不可读 | `import_error_unreadable` | 向导内错误条 + 重新选择 |
| 导入零有效行 | `import_error_empty` | 留在预览屏，允许改映射/分隔符/编码后重解析 |
| 编码无法识别 | `import_error_encoding` | 编码手动选择器 |
| 文件超限 | `import_error_too_large` | 错误条 + 重新选择 |
| 数据写失败 | `error_storage_write` | 底部状态条；继续操作；下次启动校验备份 |
| 数据损坏已恢复 | `error_data_restored` | 今日页顶部可关闭警告条 + 说明 |
| 数据不可读重置 | `error_data_reset` | 警告条 + 「导入词表」主按钮 |
| 未知异常 | `error_unknown` | 对话框含「重试」；任何异常不得导致进程崩溃（顶层 `CoroutineExceptionHandler` + 解析/IO 全 try/catch） |

---

## 15. 无障碍

1. **减少透明度**：设置开关（默认关），开启后全部玻璃面实底 + 浅发丝边（见 13.4），与模板已验证的 `opaqueSurfaces` 机制一致并持久化。
2. **更大文字**：标准 1.0 / 较大 1.15 / 特大 1.3 三档，即时生效、持久化；所有布局在 1.3× 下不截断、不重叠（验收逐页截图）。
3. **TTS 语速**：0.8/1.0/1.2 三档 + 试听按钮 `settings_tts_test`（朗读 `card_speak_word` 示例词 `abandon`）；自动发音开关独立。
4. **减少动效**：应用内开关，关闭翻转/弹簧/位移动效；同时尊重系统动画缩放（可选读取 `Settings.Global.ANIMATOR_DURATION_SCALE`，MVP 以应用开关为准）。
5. **对比度**：第 13.3 节色板全部 ≥4.5:1；高对比需求用户可通过「减少透明度」获得实底界面；不使用低对比的 `TextMuted` 承载关键信息（关键计数用 `TextPrimary/Secondary`）。
6. **语义与焦点**：所有可点元素有 `contentDescription`（键见 12.10 与各按钮）；卡片整体语义含单词/音标与操作提示；评级按钮语义含等级、间隔、快捷键；焦点顺序符合视觉顺序（顶部行 → 卡片 → 翻面/评级 → 底部胶囊）；`Tab` 可遍历全部控件且焦点环使用 PICO 系统样式。
7. **多输入等价**：眼手、手柄、键盘三条路径完成全部任务；不把任何操作设计成「仅 hover 可见」（hover 只增强，操作按钮常驻）。
8. **舒适与防眩晕**：默认坐姿、窗口固定在正前方可移动；无自动镜头运动、无快速闪烁、无全屏峰值白；卡片翻转 320ms 且无弹性过冲；长会话建议（v1.1 可加 25 分钟休息提示）。
9. **触觉/听觉冗余**：评级结果有触觉与音效区分（重来更强脉冲），等级不仅靠颜色/文字位置。
10. **语言**：简中默认、英文完整；英文模式下字号与布局同样验收（英文单词更长，主词降级规则生效）。

---

## 16. 30 分钟稳定性与工程约束

对应赛事准入第 3 条「连续运行 30 分钟无崩溃、卡死、数据丢失」。

### 16.1 资源与生命周期

- **单一仓库与单例控制器**：`WordSpaceRepository`（持有 `StateFlow<AppData>`、调度、导入、持久化）由 `SpatialApplication` 创建并持有；UI 与第二窗口都收集同一实例；禁止每个 Composable 新建仓库/数据库/线程。
- **TTS 生命周期**：`TtsManager` 应用级单例，用 `applicationContext` 懒创建唯一 `TextToSpeech`，`OnInitListener` 记录就绪状态；全局只设置一次语言/语速；每次朗读 `QUEUE_FLUSH`，切卡先 `stop()`；`UtteranceProgressListener` 只注册一次且不持有 Compose 引用；初始化失败进入不可用态并允许重试；不在 `onDestroy` 反复 shutdown/重建（Activity 因 `configChanges` 不重建；进程退出由系统回收）。
- **音效/触觉**：复用模板 `SpatialAudioCuePlayer`（根组合 `remember` + `DisposableEffect` 释放 `AudioResource`）与 `SpatialHapticFeedback` 的 try/catch 兜底；不在 hover 路径加载资源。
- **协程**：应用级 `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)` 供状态协调；文件 IO 用专用单线程 `Executor`/`Dispatchers.IO`；禁止 `GlobalScope`、禁止主线程文件/SAF/解析；所有协程异常被捕获并转状态条。
- **窗口**：统计窗使用固定 id `wordspace_stats_board` 的 `WindowContainer` 声明 + SDK 打开/关闭；反复开关（soak 中 ≥30 次）不得产生重复容器或泄漏组合；`Subwindow`/对话框状态在返回处理中正确关闭；`LaunchActivity` 的 `OnBackInvokedCallback` 在 `onDestroy` 反注册（模板已实现）。
- **Compose 列表**：词库卡片/错词/日志相关列表一律 `LazyColumn` + `key = { it.id }`；卡片详情最近记录只取 ≤10 条；统计图表只画固定桶（7/30/126），不对全量日志做逐点 UI。
- **内存**：不加载位图（图标矢量）；导入文件字节读入后及时释放；JSON 全量对象在 MVP 数据量（520 内置卡 + 导入 ≤2 万行 + 日志）下可控；日志增长通过只追加 + 统计聚合，不在 UI 全量持有展示。

### 16.2 数据一致性

- 每次评级的状态变更与 `ReviewLog` 追加在同一个内存事务内完成，再触发落盘；soak 结束后校验：`reviewLogs.size` == 会话评级总数（含跨会话）、每张卡 `lastReviewedAt` 与最后一条日志一致、JSON 可被 `org.json` 重新解析且 `schemaVersion=1`。
- 原子写保证不会出现半截 JSON；kill 进程测试（评级中 `adb shell am force-stop`）后重启：主文件或 `.bak` 至少有一份完整，丢失最多最后一次未落盘的合并批次（≤300ms 窗口），且已 flush 的评级不丢。

### 16.3 Soak 验收方案（提交前在 Space Pro 真机执行并留记录）

- 脚本/手动循环 30 分钟，每轮约 3–5 分钟：进入今日会话 → 用键盘 `Space/1-4`（或 adb keyevent）连续完成至少 40 张卡（含制造两次 AGAIN 让卡进错词本、完成错词练习）→ 总结 → 开关统计窗 2 次并核对数字同步 → 切换 5 个 Tab → 切换语言 4 次 → 切换减少透明度/大字号/减少动效 → 导入一个测试 CSV 与一个 Anki txt → 回到今日继续。
- 每 5 分钟采集：`adb shell dumpsys meminfo io.github.boulea7.wordspace | grep TOTAL PSS`、`logcat` 中 `FATAL EXCEPTION/ANR in`、`dumpsys gfxinfo` 掉帧；用 `pico-cli`/kit 的 `xr soak-test` 与 `zero-leak-audit`（若可用）出报告。
- 通过标准：
  1. 30 分钟内 0 崩溃、0 ANR、无卡死（每轮流程可在 ≤5 分钟完成）；
  2. 进程始终存活，窗口可正常开关；
  3. PSS 在第 5 分钟后进入稳态，最后 10 分钟均值相对第 5–10 分钟均值增长 <20%，无单调线性泄漏；
  4. 帧率：学习/翻页稳态 ≥72 fps（目标 90），无持续 jank；
  5. 数据一致性校验全部通过；TTS 引擎只初始化一次（日志/计数验证）；
  6. 统计窗反复开关后窗口数与 Compose 树无增长泄漏。
- 另做一次「重复完整体验」短测（规则允许短时体验重复验证）：连续 3 个完整会话 + 3 次导入 + 20 次窗口开关，作为评审演示备份路径。

### 16.4 构建与静态门禁

- JDK 21 + Android SDK 35 + Gradle（模板 wrapper）；`./gradlew assembleDebug` 必须通过；`arm64-v8a`、16KB 对齐、`useLegacyPackaging=false` 保持。
- 包名重构：`namespace` 与 `applicationId` 改为 `io.github.boulea7.wordspace`，Kotlin 包目录从 `com/example/spacepro` 迁移到 `io/github/boulea7/wordspace`（或保留源码包但改 applicationId——**决策：源码包同步迁移**，避免开源仓库名实不符）；`AndroidManifest` 的 activity/meta-data 保持。
- 新增 JVM 单测（`app/src/test/`）：`SchedulerTest`（第 9 节全部表行 + EF 数值 + 边界）、`MistakeRulesTest`（第 8 节）、`ImportParserTest`（CSV 引号/逗号、TSV、GBK 字节、表头别名、Anki 指令与 tags 列、重复键）、`JsonStoreMigrationTest`（v1 加载/损坏回退）。`./gradlew testDebugUnitTest` 全绿。
- `node ../../tools/spatial-lint/cli.mjs --strict .`（按 wordspace-xr 与 kit 的相对路径调整）通过；新增 grep 门禁：边框无 `Color.Black`/`#000`；所有可点元素有 `spatialHitTarget()` 或 ≥60dp 尺寸。
- 不新增网络/重型依赖；CSV 自研；JSON 用内置 org.json；TTS 用系统 API。

---

## 17. 验收清单（评审可逐项验证）

### A. 赛事准入与交付

- [ ] APK 可在 Space Pro（PICO OS 6）安装、启动、退出、再启动恢复；包名 `io.github.boulea7.wordspace`，标签「空间单词卡」。
- [ ] GitHub 公开仓库含 Apache-2.0 LICENSE、README（构建/安装/测试/参赛说明），提交材料填写锁定 Commit ID；图标 1024² JPG ≤4MB、16:9 2560×1440 与 1:1 1024² 海报 ≤5MB、≥1 张详情图规格达标；包体含 R1001 三层图标与 16KB 对齐。
- [ ] 30 分钟 soak 报告满足 16.3 全部标准（0 崩溃/ANR、内存稳态、数据一致、帧率）。
- [ ] `assembleDebug`、`testDebugUnitTest`、`spatial-lint --strict` 均通过并附输出。

### B. 首启与离线

- [ ] 清除数据后首次启动进入引导：欢迎 → 3 个内置词库可选（默认四级）→ 4 档新词量（默认 20）→ 开始后直接进入第一张真实卡片。
- [ ] 全程无登录、无任何网络请求（Manifest 无 `INTERNET`；可断网飞行模式完成学习与导入）。
- [ ] 内置 3 词库共 520 卡，每卡 word/ipa/meaningZh/exampleEn/exampleZh 非空（CI 校验脚本通过）。
- [ ] 杀掉应用重进，引导不重复；设置保留。

### C. 学习闭环与算法

- [ ] 主窗口 5 个 Tab 均可切换，返回键按 5.1 优先级工作。
- [ ] 注视卡片有高亮；裸手捏合卡片翻面；手柄扳机等价；键盘 `Space` 翻面、`1/2/3/4` 分别评级、`R` 重播发音、`Esc` 返回。
- [ ] 正面出现自动朗读单词（默认开）；设置关闭后不自动读；语速三档生效；TTS 缺失时显示 `tts_unavailable` 且不崩溃。
- [ ] 四个评级按钮显示实时间隔预览；单测与手动核对第 9 节表：NEW 良好→10 分钟步；再良好→1 天毕业；NEW 简单→4 天；REVIEW 良好（I=1,EF=2.5）→3 天；EF 公式数值 2.18/2.36/2.50/2.60 与下限 1.3 正确。
- [ ] 默认限额新词 20/复习 200；改限额后队列遵守；当日计数在 `dailyCounters` 正确。
- [ ] 会话结束有总结（评级数/新学/复习/重来/通过率/时长/连续/下次到期）；中途退出重进可继续且已评不丢。

### D. 错词本

- [ ] 同一卡累计两次 AGAIN 后出现在错词本（列表、计数、练习入口一致）。
- [ ] 入本后连续 3 次 HARD/GOOD/EASY 后自动移出并出现提示；期间一次 AGAIN 重置连续计数。
- [ ] 错词练习会话可完成并正确调度。

### E. 多窗口

- [ ] 「打开统计窗」打开独立第二窗口（520×720 看板），可移动/缩放/关闭；主窗口学习评级时，副窗今日数字、本轮进度、四分布、7 日柱即时变化。
- [ ] 反复开关 30 次无崩溃、无重复窗口、内存不泄漏。

### F. 导入

- [ ] UTF-8 CSV（含表头 `word,ipa,meaning,example`、引号内逗号）正确映射预览并导入。
- [ ] GBK 编码、无表头两列 TSV 自动检测编码/分隔符并按位置映射。
- [ ] 分号/竖线分隔与手动分隔符切换生效。
- [ ] Anki Notes in Plain Text（含 `#separator:tab`、`#html:true`、`#tags column:3`）正确解析、剥 HTML、tags 入字段。
- [ ] 预览显示行数/有效/无效；缺单词行被跳过并给行号。
- [ ] 重复三策略（跳过/覆盖保留进度/全部导入）行为正确；文件内重复去重。
- [ ] 5MB/20000 行上限与不可读文件有错误态；导入取消不写入。

### G. 数据

- [ ] `wordspace.json` 为合法 org.json、`schemaVersion=1`；写入走 tmp+rename 且存在 `.bak`。
- [ ] 手动损坏主文件后重启：从 `.bak` 恢复并提示；主备皆坏时隔离损坏文件并以空库+种子启动。
- [ ] 改字段后迁移链有测试；设置/进度/日志在重启后一致。

### H. 双语与视觉无障碍

- [ ] 语言切换后第 12 节全部键即时切换，无遗漏中文硬编码（代码中除键表与资源外无用户可见字面量；可写一个键齐全性测试）。
- [ ] 逐页截图（zh/en × 标准/1.3× 字号 × 透明/实底）：无文字截断/重叠；英文长词降级正常。
- [ ] 全工程无边框黑边（grep 门禁 0 处）；三种背景（白页面、复杂透视、深色环境）下玻璃边缘可辨。
- [ ] 所有可点元素热区 ≥60dp（评级按钮 76dp 高）；相邻控件间距 ≥16dp；破坏性操作隔离 24dp。
- [ ] 文字对比度抽检全部 ≥4.5:1；减少透明度下实底可读；减少动效下无翻转/弹簧。
- [ ] 所有控件有 contentDescription；纯键盘可完成一次完整会话。

### I. 真实设备体验

- [ ] Space Pro 真机裸手（无手柄）完成「首启→一个会话→错词→统计窗→导入」全流程；注视高亮稳定、捏合确认无误触连发。
- [ ] 佩戴 30 分钟白色主题无明显眼干/眩晕主诉（团队 A/B 记录）；学习页帧率达标。
- [ ] 手柄路径与键盘路径分别验收；系统返回/B/Y 导航层级正确。

---

## 18. 实施排期（对齐 12-19 提交）

| 时间 | 交付 |
| --- | --- |
| 12-04 ~ 12-06 | 包名重构与工程骨架；`SpatialTokens` 扩展；数据模型 + `JsonStore`（原子写/备份/迁移）；`Scheduler` + `MistakeRules` + 单测全绿；内置 3 词库 JSON 内容（520 卡）与校验脚本 |
| 12-07 ~ 12-10 | 仓库/状态/控制器；首启三屏；今日页；学习会话（卡片、翻面、四评级、预览、TtsManager、触觉音效、键盘）；总结页 |
| 12-11 ~ 12-12 | 词库/词库详情/卡片详情/搜索/重置删除；错词本与错词会话；统计页与统计第二窗口实时同步 |
| 12-13 ~ 12-14 | 导入向导（编码/分隔符/表头/Anki/预览/重复）+ 解析单测；设置页与双语键表全覆盖；无障碍三档 |
| 12-15 ~ 12-16 | 视觉走查与截图回归、对比度/热区/黑边门禁；真机眼手全流程；修 bug |
| 12-17 | 30 分钟 soak + 内存/帧率/数据一致性报告；`spatial-lint`、单测、构建全绿；LICENSE/README/仓库整理 |
| 12-18 | 参赛材料（Commit ID 锁定、图标/海报/详情图、<3 分钟实录视频、简介中英、AI 工具说明）；按准入六条模拟提审 |
| 12-19 上午 | 留缓冲提交（截止 09:00 UTC+8） |

---

## 附录 A：内置词库数据样例（`assets/decks/*.json` 卡片形状与真实内容示例）

词库文件顶层：`{ "id": "bundled-cet4", "nameZh": "四级核心词 · 精选240", "nameEn": "CET-4 Core · 240", "descZh": "...", "descEn": "...", "license": "Apache-2.0", "cards": [ ... ] }`。每条卡片字段与 10.5 内容字段一致（不含 SRS 字段，种子时由仓库补默认值）。样例：

| word | ipa | meaningZh | exampleEn | exampleZh |
| --- | --- | --- | --- | --- |
| abandon | əˈbændən | v. 放弃；抛弃 | They had to abandon the car and walk home in the snow. | 他们只好弃车，冒雪步行回家。 |
| benefit | ˈbenɪfɪt | n. 益处；好处 v. 受益 | Regular exercise benefits your health. | 经常锻炼有益健康。 |
| consequence | ˈkɒnsɪkwəns | n. 结果；后果 | Every choice has consequences. | 每个选择都会产生后果。 |
| diligent | ˈdɪlɪdʒənt | adj. 勤奋的；用功的 | She is a diligent student who reviews every day. | 她是个每天复习的勤奋学生。 |
| efficient | ɪˈfɪʃnt | adj. 高效的；有效率的 | This review method makes memorizing more efficient. | 这种复习方法让记忆更高效。 |
| curious | ˈkjʊəriəs | adj. 好奇的；求知欲强的 | Children are naturally curious about the world. | 孩子天生对世界充满好奇。 |
| persist | pəˈsɪst | v. 坚持；持续存在 | If you persist with daily review, these words will stick. | 只要坚持每天复习，这些单词就能记住。 |
| available | əˈveɪləbl | adj. 可获得的；可使用的 | The offline deck is available without a network connection. | 离线词库无需网络即可使用。 |

MVP 词库清单与规模：`bundled-cet4` 240 词（四级高频核心，按词频/考频排序）、`bundled-gaokao` 160 词（高考核心）、`bundled-daily` 120 词（日常场景：生活、学习、旅行、工作）。选词依据公开考试大纲的事实性词表，音标与例句由项目自行编写；仓库 `assets/decks/LICENSES.md` 记录来源与许可；若采用任何 CC/开源词表数据，按其许可署名并在商店/仓库 NOTICE 中声明。验收要求每张卡六字段（word/ipa/meaningZh/exampleEn/exampleZh）非空且例句为完整英文句子。

## 附录 B：关键术语

- **SM-2**：Piotr Wozniak 1987 年提出的间隔重复算法，本应用用其 EF 更新公式与间隔递推。
- **学习步（learning steps）**：新卡/重学卡在毕业前的短间隔重复，本应用为 1 分钟、10 分钟。
- **毕业（graduate）**：学习步完成后进入长期 Review，Good/Hard 给 1 天间隔，Easy 给 4 天。
- **EF（Easiness Factor）**：难度系数，初值 2.5，下限 1.3，越高间隔增长越快。
- **错词本**：由 AGAIN 次数与连续通过次数自动维护的卡片集合。
- **WhiteGlass / Cloud Crystal**：本项目浅色玻璃视觉语言；Cloud Crystal 是 PICO OS 6 系统材质，WhiteGlass 是我们在其上的白色令牌与渐变反光边实现。
- **眼手输入（eye-hand）**：视线注视目标产生 hover 高亮，拇指与食指捏合（或手柄扳机）确认；捏合前系统不提供注视位置。

## 参考来源（本次规格核验）

- 本地调研：`~/Developer/Personal/pico-space-pro-kit-claude/docs/research/claude-sweep/pico-store-clones.md`（候选 2 空间单词卡与 VR 单词斩评论）、`pico-contests.md`（Space Program 规则、六维评分、30 分钟门槛、截止时间）、`avp-design-porting.md`（HIG 数值、WhiteGlass 令牌与降级）。
- SM-2 公式核对：https://en.wikipedia.org/wiki/SuperMemo （Description of SM-2 algorithm）。
- Anki 调度语义核对：https://docs.ankiweb.net/deck-options.html （learning steps `1m 10m`、graduating/easy interval、Hard 1.2、Easy 1.3、ease 2.50、限额语义）。
- 模板实现：`app/src/main/kotlin/com/example/spacepro/tokens/SpatialTokens.kt`、`Main.kt`、`state/SpatialStarterController.kt`、`spatial/SpatialAudioCuePlayer.kt`、`spatial/SpatialHapticFeedback.kt`、`platform/LaunchActivity.kt`、`AndroidManifest.xml`。

> 本文件只定义产品与交互规格；实现阶段如发现 SDK 6.3.4 API 与本文窗口/输入描述有出入，以真机验证过的 SDK 能力为准并回写本文。
