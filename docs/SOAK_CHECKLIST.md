# WordSpace 30 分钟头显浸泡与稳定性清单

> 适用版本：WordSpace 1.0（`io.github.boulea7.wordspace`，PICO Space Pro / PICO OS 6 /
> Android 16 / PICO Spatial SDK 6.3.4）。本清单是赛事准入「连续运行 30 分钟无崩溃、
> 卡死、数据丢失」（见 [`SPEC.md`](SPEC.md) 第 15、16 节）的**机主执行手册**，
> 与 `SPEC.md §16.3` 的脚本化方案配套：§1–§3 是头显上的人工协议，§4 是风险到
> 代码位置的审计表，§5 是仓库内确定性 JVM 浸泡模拟的结果与边界。
>
> 真机报告请按 README「真机验收状态」的约定落到 `docs/QA/SOAK-<日期>.md`；
> 本文件只描述怎么做、看什么、怎么判，不替代真机记录。

## 1. 开始前（2 分钟）

1. 头显电量 ≥ 80% 或接电；摘掉遮挡，确认 WiFi/网络无关（应用全程离线，无网络权限）。
2. 安装当前 release/debug APK：
   ```sh
   adb install -r app/build/outputs/apk/release/app-release.apk   # 或 debug 包
   adb shell am start -n io.github.boulea7.wordspace/.platform.LaunchActivity
   ```
   （若启动 Activity 名不同，用 `adb shell cmd package resolve-activity --brief io.github.boulea7.wordspace` 核对。）
3. 首次进入完成首启引导：选 `CET-4 核心词`（或三个内置库全选）、每日新词 20，
   进入第一张卡。若要测导入，提前把一个 CSV 和一个 Anki 纯文本 push 到头显
   `Download/` 或用系统文件选择器可取的位置。
4. 电脑端开一个终端准备采集（头显使用中，命令由机主或同伴在电脑上执行）：
   ```sh
   adb devices
   adb shell pidof io.github.boulea7.wordspace        # 记录起始 PID
   adb logcat -c                                      # 清空旧日志
   ```

## 2. 30 分钟操作脚本（每 5 分钟一个检查点）

按 `SPEC.md §16.3` 的循环，每轮 3–5 分钟，30 分钟内至少完成 6 轮：

| 时段 | 主动作（真实使用，不要只挂着） | 必含覆盖 |
| --- | --- | --- |
| 0–5 min | 今日会话：注视卡片高亮 → 捏合/手柄扳机翻面（或键盘 `Space`）→ 用 `1–4` 评级连续完成 ≥ 40 张卡 | 至少 2 次 `重来`（AGAIN）让卡进错词本；观察 1m/10m 学习步等待卡自动取出 |
| 5–10 min | 结束会话（顶栏「结束」→ 确认）→ 看总结页数字 → 返回今日；打开统计看板第二窗口，核对今日已评/新词/剩余与主窗口一致，开关 ≥ 2 次 | 双窗口共享状态、窗口反复开关 |
| 10–15 min | 切到「词库」Tab：切换三个内置库开关、点 `CET-4 核心词` 进详情、重置一个词库进度再恢复；回今日继续一轮 | 5 个 Tab 各切到至少一次 |
| 15–20 min | 设置页：语言切到 English 再切回中文（≥ 4 次切换累计）；切换每日新词 10/20/50、复习上限；语速 0.8/1.0/1.2；开关「减少透明度」「大字号 1.15/1.3」「减少动效」 | 设置强制落盘、文案即时双语 |
| 20–25 min | 导入一个测试 CSV（含少量坏行/重复行）与一个 Anki 文本：走预览 → 改编码/分隔符（如需要）→ 确认导入 → 在词库页看到新词库 → 学几张导入卡 | SAF 选择器、后台解析、预览、导入事务 |
| 25–30 min | 回到今日继续评级到本轮结束；进错词本练「只练到期」与「练习全部错词」各一次；最后按 Home 键切后台 10 秒再回前台（触发 onStop 强制落盘），重进应用核对数据还在 | 错词状态机、生命周期落盘、冷/热恢复 |

操作输入优先级：头显内用凝视+捏合/手柄射线；手柄不便时用蓝牙键盘
（`Space` 翻面、`1–4` 评级、`Esc`/`R` 返回）。**输入丢失本身就是要记录的缺陷**，
不要因为键盘可用就跳过手柄路径。

## 3. 每 5 分钟观察与采集

每个检查点（0/5/10/…/30 min）花 30 秒记录下表，并在电脑端执行采集命令。

### 3.1 头显上用眼睛/手感看的四件事

- **卡顿/掉帧（stutter）**：翻面透视、卡片切卡入场、统计柱状图、列表滚动是否有
  可感知停顿、掉帧、动画卡住或反复播放；白色玻璃面在转动头部时是否闪烁/重影。
- **音频 dropout**：自动发音/点喇叭的 TTS 是否有中断、叠音、切卡后旧朗读不停；
  评级/点击音效是否丢失或延迟；连续 30 分钟后音频是否变哑。
- **输入丢失**：凝视高亮是否稳定、捏合是否偶发无响应、射线焦点是否丢失、
  键盘按键是否被吞；同一按钮是否需要点两次。
- **发热/体感（thermals）**：头显镜片/机身温度是否明显烫手（PICO 外壳温热正常，
  烫到无法长时间佩戴记为异常）；是否出现降频导致的动画变慢；佩戴者是否头晕、
  眼干（白色主题长时间阅读，按 SPEC 第 13 节记录主观疲劳）。

同时留意：内存警告/应用被系统杀掉、回到桌面后应用重启、数据数字回退、
导出/导入选择器拉起失败、统计窗数字不刷新。

### 3.2 可选的 adb 采集（机主自己运行；头显在使用中也可在电脑端跑）

```sh
# 每 5 分钟一次：PSS 总内存（关注是否单调爬升不回落）
adb shell dumpsys meminfo io.github.boulea7.wordspace | grep -E "TOTAL PSS|TOTAL RSS|Java Heap|Native Heap"

# 30 分钟内的崩溃 / ANR / 致命异常（检查点后回看）
adb logcat -d | grep -E "FATAL EXCEPTION|ANR in io.github.boulea7.wordspace|AndroidRuntime"

# 帧率 / 卡顿（结束时导出一次）
adb shell dumpsys gfxinfo io.github.boulea7.wordspace reset
# ... 再操作几分钟后：
adb shell dumpsys gfxinfo io.github.boulea7.wordspace | grep -E "Total frames|Janky frames|50th|90th|99th"

# 进程是否存活、PID 是否变化（PID 变化说明中途重启过）
adb shell pidof io.github.boulea7.wordspace

# 存储文件与落盘产物（结束后核对）
adb shell run-as io.github.boulea7.wordspace ls -l files/wordspace/ 2>/dev/null || \
  adb shell ls -l /data/data/io.github.boulea7.wordspace/files/wordspace/
```

> `run-as` 在 release 包（不可调试）上可能被拒；此时用 `adb backup` 或在 debug 包上
> 采集内存/文件。`dumpsys meminfo` 不需要应用可调试。

### 3.3 通过 / 不通过判据

**通过（全部满足）：**

1. 30 分钟内 **0 崩溃、0 ANR、0 进程重启**（PID 全程不变；logcat 无 FATAL/ANR）。
2. 每轮脚本可在 ≤ 5 分钟完成；无卡死/无输入路径完全失效超过 10 秒的情况。
3. `TOTAL PSS` 在 30 分钟内**进入稳态**：允许前 5–10 分钟随种子/缓存上升，
   之后每个 5 分钟检查点的增量应趋近 0（经验上不出现每 5 分钟持续 +数十 MB 的
   单调爬升；具体基线以首末两次记录为准并写入报告）。
4. gfxinfo 无大面积 jank（`Janky frames` 占比建议 < 5%，无连续掉帧段）。
5. 数据一致：结束后今日计数、连续天数、错词数与界面一致；杀进程重进后
   `wordspace.json` 可解析、进度不丢（Home/onStop 强制落盘 + 原子 rename/.bak）。
6. 音频：TTS 与提示音全程可用，无叠音/泄漏式播放；发热在可佩戴范围。

**不通过（任一即失败，需修后重跑完整 30 分钟）：** 任何 FATAL/ANR/重启；
内存单调线性增长且伴随卡顿或系统杀进程；出现半切/重叠等界面破损阻断操作；
数据丢失或 JSON 损坏进入恢复态；音频资源泄漏导致无声；明显过热降频。

## 4. 30 分钟风险 → 代码位置审计表

审计范围：`app/src/main/kotlin/io/github/boulea7/wordspace/`（core / state /
data / platform / speech / spatial / ui / tokens）。结论分「已由结构/修复覆盖」
「测试覆盖」「真机 soak 观察项」。

| 风险类别 | 代码位置 | 现状与防护 | 30 分钟关注点 |
| --- | --- | --- | --- |
| 无限动画每帧分配 / 动画不停止 | `ui/StudyScreen.kt`（`StudyCardArea` 翻面 `animateFloatAsState` tween 320ms、切卡入场 `Animatable.animateTo` 220ms、评级锁 `LaunchedEffect` delay 150/160ms、`AnimatedContent` 200/120ms）；`ui/CardFlip.kt`、`ui/StudyCardStack.kt:95`（静态 `graphicsLayer` 变换，无循环动画）；`ui/components/StudyCalendarHeatmap.kt`（静态 126 格） | 全仓**无** `rememberInfiniteTransition`/`infiniteRepeatable`；所有动画都是有限 tween/spring，随 `key(card.id)`/组合销毁取消；reduceMotion 退化为 150ms 淡入 | 翻面/切卡是否卡顿、动画是否在后台仍跑（页面离开后组合销毁即停） |
| 协程作用域 / 定时器不取消 | `ui/StudyScreen.kt:107`（自动发音 `LaunchedEffect(speakToken)`）、`:114-119`（等待倒计时 `LaunchedEffect(waitSeconds)` 内 `delay(1000)+tickWait`，键变化/离开组合即取消重启）、`:125`（焦点）、`:570`（评级锁） | 全部为组合作用域 `LaunchedEffect`，无自建 `CoroutineScope`/全局 Timer；倒计时逻辑在控制器 `tickWait()`，假时钟测试驱动 | 等待卡倒计时是否每秒更新、切页后是否残留 tick |
| 持久化线程 / 队列 | `data/SerializedSaveQueue.kt`（单线程 `wordspace-io` 守护 `ScheduledExecutor`、300ms 合并、`flush` 带 8s 超时、`shutdown()`）；`data/AppContainer.kt:52-60,170-187`；`core/Store.kt`（`JsonStore` `@Synchronized`、tmp+fsync+原子 rename+`.bak`） | 加载/种子/落盘/清空重建串行同一线程；首载门禁防占位覆盖；`Application.onActivityStopped` 调 `flushToDisk()`（`platform/WordSpaceApplication.kt:33-37`） | logcat 无写盘异常；Home 后重进数据在；meminfo 无线程/文件句柄增长 |
| 导入/导出后台线程 | `import/ImportService.kt:39-89`（`wordspace-import` 单线程守护 Executor + 主线程 Handler + `shutdown()`）；`export/ExportService.kt:27-55`（`wordspace-export` 同构）；控制器 `StudyController.kt` 的 `importToken` 丢弃过期回调、`exportBusy` 防重入 | 只持 applicationContext；回调经 token/标志幂等；`AppContainer.shutdown()` 统一关闭（进程级容器，正常生命周期不销毁，守护线程不阻进程退出） | 连续导入/导出、旋转/切窗后回调是否错位；选择器取消是否无副作用 |
| TTS / 音频资源释放 | `speech/SpeechPlayer.kt`（应用级单例 `TextToSpeech`，`init` 幂等、`speak` 前 `stop`+QUEUE_FLUSH、`shutdown()` 停引擎）；`spatial/SpatialAudioCuePlayer.kt`（预加载一个 `AudioResource`，`release()` 关闭；`rememberSpatialAudioCuePlayer()` 在 `ui/WordSpaceRoot.kt:140` 以 `DisposableEffect.onDispose` 释放） | 全仓**无** SoundPool/MediaPlayer/AudioTrack 直接使用；UI 音效走 PICO `LocalAudioEffectPlayer` 系统音；TTS 用 applicationContext 不泄漏 Activity | 30 分钟后 TTS/提示音是否正常、有无叠音或音频句柄泄漏（可配合 `dumpsys media.audio_flinger`） |
| 无界列表 / 缓存 / 历史 | `core/Model.kt:250` `MAX_REVIEW_LOGS=20000`；`core/Store.kt:193-197` 落盘截断；`state/StudyController.kt` 评级事务内存日志同样 `takeLast(MAX_REVIEW_LOGS)`（本次修复，回归测试 `inMemoryReviewLogsAreCappedAtMax`）；`StudyController.kt:262` `undoStack` ArrayDeque（会话开始/切 Tab/返回今日/清空时 clear）；`core/Queue.kt:205` `SessionReadyQueue`（每会话 reset，项数受卡池与重入约束）；`StudyController.recentLogs` `take(10)`；`core/Stats.kt:43,266` 热力图固定 18×7=126 格；`dailyCounters` 每学习日一个键（04:00 分界）；`subStack` 导航栈受控 | 见 §5 模拟断言：卡片池固定 120（生产 2100）、日志 ≤20000 且 id 唯一、日计数 ≤ 限额档（新 50/复习 500）、卡栈预览 ≤2 | 长时间多会话后 meminfo Native/Java Heap 是否稳态；导出 JSON 大小是否合理 |
| Bitmap / 图片持有 | 主源码 grep 无 `Bitmap`/`ImageBitmap`/`createBitmap`；海报/截图位图只存在于 `tools/` 与 JVM 测试管线（Roborazzi），不进 APK 运行时 | 运行时无位图缓存 | 滚动/切页无图片内存爬升 |
| 监听器重复注册 / 重组重复订阅 | `speech/SpeechPlayer.kt:44-62`（TTS 初始化幂等，`UtteranceProgressListener` 仅在首次 init 设置）；`platform/LaunchActivity.kt:45-77,145-152`（三个 `registerForActivityResult` 字段 + OnBackInvokedCallback onCreate 注册/onDestroy 反注册）；`platform/WordSpaceApplication.kt:28`（ActivityLifecycleCallbacks 仅 onCreate 注册一次）；Compose 侧回调均为无状态 lambda | 无「每次重组注册监听」路径；PICO/Spatial CompositionLocal 由宿主提供 | 手柄/键盘返回在多次进出设置/导入后是否只触发一次 |
| 状态机 / 计数溢出 | `core/Scheduler.kt`（SM-2，EF 下限 1.3）、`core/Mistakes.kt`（错词本进出）、`core/Queue.kt`（限额计数）、`state/StudyController.kt`（评级锁 150/160ms、翻面防抖、队列推进） | 137→139 个 JVM 测试覆盖调度/队列/撤销/存储；§5 soak 每 tick 校验计数自洽与非负 | 连续快速连点评级/翻面是否出现跳卡、负计数、卡死 |
| 双窗口 / 组合泄漏 | `ui/WordSpaceRoot.kt`、`ui/StatsBoardWindow.kt`（统计窗固定 id `wordspace_stats_board`）；控制器为进程单例 `StudyController.shared` | 统计窗开关只是状态 + SDK WindowContainer；soak 模拟每 5 分钟翻转 `statsBoardOpen` | 30 分钟开关统计窗 ≥30 次（SPEC 16.2）后窗口是否重复/残留、内存是否爬升 |

## 5. 自动化浸泡模拟结果（JVM，确定性）

测试：`app/src/test/kotlin/io/github/boulea7/wordspace/state/SoakSimulationTest.kt`
（纯 JUnit，无 Robolectric；固定种子 `20261204`；假时钟起点 `1_733_300_000_000`，
每模拟秒推进 1000ms）。运行：

```sh
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline :app:testDebugUnitTest --tests "io.github.boulea7.wordspace.state.SoakSimulationTest"
```

2026-12-04 本机实跑结果（JUnit XML `TEST-...SoakSimulationTest.xml`）：

- 2 个测试全部通过，类耗时 0.446s；其中 46 分钟浸泡方法体内墙钟 **327ms**
  （测试自带 `< 20s` 断言），日志截断回归 0.112s（构造 20005 条种子日志）。
- `SOAK_SUMMARY`：`simMinutes=46 ticks=2760 grades=256 flips=256 undos=4
  sessionsStarted=17 cyclesFinished=16 languageSwitches=9 settingsChanges=9
  roundTrips=26 maxReviewLogs=252 wallMs=327`。
- 覆盖的不变量（每个 tick 校验）：无异常；卡片数恒为池大小 120；
  `reviewLogs ≤ 20000` 且 id 唯一（峰值 252）；日计数非负且不超 50/500 硬档；
  所有卡片 `ef ≥ 1.3` 且有限；`gradedCount == 四档分布之和 == again+pass` 且
  `gradedCount ≤ totalPlanned`；卡栈预览 ≤ 2；导航栈 ≤ 1；26 次
  `JsonStore.save→load` 全量数据类相等（含设置/卡片 SRS/日志/会话）；
  假时钟恰好推进 46 分钟；会话周期数、评级量、语言切换、往返次数、撤销次数
  均有下限断言。
- 另含 `inMemoryReviewLogsAreCappedAtMax`：20005 条历史 + 1 次评级后内存日志
  恰好 20000 条、最旧 6 条淘汰、新日志在尾（对应 §4 日志行的修复）。

**模拟能证明**：核心状态机在 46 分钟、约 2760 个秒级决策、17 个会话轮转、
跨语言/设置变更与 26 次持久化往返下不抛异常、不变量不破坏、有界结构不增长、
序列化往返一致；日志截断修复有效。

**模拟不能证明（必须靠 §1–§3 真机协议）**：真实 Compose/Spatial 重组与
Skia 光栅化的帧时间、PICO 原生窗口/音频/触觉资源的句柄生命周期、
`TextToSpeech` 与空间音效在真机的行为、线程调度与 IO 时序、内存 PSS/温控/
降频、凝视+捏合与手柄/键盘的真实输入链路、SAF 选择器与真机文件系统。
因此本清单的真机 30 分钟记录仍是赛事准入的必需交付物，JVM 模拟是其
可重复的代码侧前置门禁，不替代真机 soak。
