# 空间单词卡 WordSpace

> **在空间里，把单词真正记住。**
> 面向 PICO Space Pro（PICO OS 6 / Android 16 / PICO Spatial SDK 6.3.4）的开源空间背词应用：
> 2100 张可直接学习的离线 ECDICT 词卡、SM-2 间隔重复、双面空间卡、系统离线 TTS、
> CSV/TSV/Anki 导入预览、统计页与独立实时统计双窗口。
> 全程离线、无登录、无网络权限、无广告、无数据收集；应用代码 Apache-2.0 开源。
> 包名 `io.github.boulea7.wordspace`，应用名「空间单词卡」，版本 `1.0`。
>
> **路演套件**：[`docs/ROADSHOW.md`](docs/ROADSHOW.md) —— 3 分钟故事板（0:00–3:00 分镜表）、
> 头显逐步演示运行手册与凝视/捏合失败时的手柄/键盘兜底、官方评分项到代码证据的映射、8 个评委问答。

![空间单词卡宽幅海报](store/poster-2560x1440.jpg)

---

## 为什么做 WordSpace

WordSpace 的立项动机，是 PICO 中国区商店里的同类付费背词产品「VR 单词斩」（买断制，调研时标价 ¥59.9）
在真实学习闭环上的缺口：没有内置词库、依赖手动导入、缺少间隔复习算法、节奏被砍击玩法催赶。

> 调研口径：以下对比基于 **2026-12-04** 对 PICO 中国区商店公开页面与实际体验的调研记录；
> 商店价格、更新时间与功能可能随时间变化，提交/引用前请以当期商店页面为准。
> WordSpace 自身的能力均以本仓代码与词库数据为准，可自行构建核验。

| 调研中同类付费应用的短板 | WordSpace 的对策（已实现） |
| --- | --- |
| 无内置词库，必须自行找词表导入 | 随 APK 分发 3 个由 ECDICT（MIT）派生的词库共 **2100 张**真实卡片（CET-4 核心 1000 / CET-6 核心 800 / 日常高频 300），首启选词后立即进入第一张卡 |
| 没有复习算法，只有节奏砍击 | 精确实现 SM-2 难度公式（q=2/3/4/5 → EF 2.18/2.36/2.50/2.60，下限 1.3）+ Anki 式 1m/10m 学习步、毕业 1d/4d、每日新词/复习限额 |
| 题目闪过太快、节奏被催 | 自定节奏：卡片不自动消失，翻面后才出现四评级按钮，按钮上实时显示下次间隔 |
| 发音依赖额外音频或手动导入 | 发音用 Android 系统离线 TTS（`TextToSpeech`），零音频资源、零导入；语速 0.8/1.0/1.2× 可调、可自动朗读 |
| 导入流程体验差 | SAF 选文件 → 后台解析 → 前 10 行预览与检测信息 → 一键新建词库；支持 CSV/TSV/分号/竖线与 Anki Notes 纯文本、UTF-8/GBK 自动检测、表头中英别名映射、文件内去重 |
| 空间交互与多窗口能力弱 | 原生 Spatial Compose + PICO 设计组件：白色液态玻璃双面卡、注视高亮/捏合确认设计、60dp+ 热区、触觉与轻音效；主窗口 + 固定 id `wordspace_stats_board` 的 520×720 实时看板第二窗口共享状态 |
| 闭源、不可审计 | Apache-2.0 开源；学习数据为标准 JSON（`org.json` + 原子写 + `.bak`），核心调度/解析/存储/导出均为纯 Kotlin 并配 175 个 JVM 单测（按 `app/build/test-results` XML 汇总，2026-12-04 全绿，含 19 个 Roborazzi 截图测试与 46 分钟确定性 soak 模拟） |

## 功能一览

- **五个主窗口页面**（前导 TabBar 单一导航）：今日 / 词库 / 错词本 / 统计 / 设置。
- **首启引导**：固定顶栏（步骤点 + 语言切换）与固定底部 CTA 的三屏布局——选择内置词库（默认 CET-4 核心词；三张词库卡带中英简介，首屏说明 2100 张内置词卡与离线属性）→ 每日新词量（10/20/30/50，默认 20）→ 就绪页（评级节奏、键盘快捷键与离线信任说明）→ 直接进入第一张卡；首屏可走「先导入我的词表」，从引导进入的导入结果页主按钮为「使用这个词库并继续」，查看词库与继续两条分支都会把导入词库选为当前词库。
- **学习会话与「空间卡台」双面卡**（760×470dp 白色玻璃卡，绕 Y 轴真实 3D 翻面：`cameraDistance=1200dp`，翻面中段有 0.982 倍呼吸脉冲；开启「减少动效」时改为淡入）：
  - 主卡后方叠放两张** upcoming 背景卡**（`SessionReadyQueue.peekNextIds` 非破坏性预览队列中接下来的两张卡，分别缩放 0.96/0.92、下移 10/20dp、透明度 0.90/0.70），形成卡台纵深；背景卡对无障碍隐藏；
  - 卡**正面**：词库名、单词（长词自动降字号）、IPA 音标、系统 TTS 发音按钮与翻面提示；底部「显示答案」CTA 改为与翻面后四评级 Row 同宽的全宽按钮（渲染断言左右边距各 112px、宽 2016px @2x）；
  - 卡**背面**：单词+音标、词性标签、中文释义；**仅当词表数据含例句列时**（例如用户导入的带 `example` 列 CSV/TSV）才渲染中英例句区与例句发音；
  - 翻面后出现四评级（重来/困难/良好/简单），按钮带实时间隔预览与无障碍语义；支持 `Space/Enter` 翻面、`1–4` 评级、`R` 重播、`Esc` 返回；可撤销上一次评级；学习步等待倒计时；
  - 会话总结：评级数/新学/复习/重来/通过率/时长/连续天数/下一张到期。
  - **数据事实**：三个内置 ECDICT 派生词库的 `example` 列全部为空（ECDICT CSV 不含例句，按署名与不编造原则未补写），因此 2100 张内置卡不展示例句；例句能力对用户导入的含例句词表生效。
- **错词本**：一张卡累计两次「重来」自动入本，连续 3 次通过（困难/良好/简单）自动移出；支持练习到期错词 / 全部错词。
- **词库与卡片**：内置/导入分组、启用开关、设为当前词库、词库详情（搜索、卡片列表、重置进度、删除）、卡片详情（完整字段、SRS 状态、EF、间隔、到期、最近 10 条记录、单卡重置）。
- **导入向导**：`Intent.ACTION_OPEN_DOCUMENT`（`text/csv`、`text/tab-separated-values`、`text/plain`、`*/*`），`ContentResolver` 读取；单文件 ≤ 5 MB、≤ 20,000 行；解析在单线程 Executor 进行、主线程回调；
  预览前 10 行、检测格式/编码/分隔符、总行数/可导入/无效/文件内重复/与已有词库重复计数；预览屏可手动切换编码（自动/UTF-8/GBK）与分隔符（自动/Tab/逗号/分号/竖线）并重新解析；零有效行/编码异常留在预览屏显示内联错误；词库名默认取文件名且可编辑；确认后新建 `imp-*` 词库并原子落盘（提交幂等，防连点重复建库）；取消即丢弃；权限/IO/超限均有清晰中英文提示。
  **v1.0 导入裁剪**：SPEC 11.4 的六列手动映射下拉、11.1/11.6 的「导入到已有词库」目标选择、11.6 的重复三策略（跳过/覆盖并保留 SRS/全部导入）尚未提供；当前重复处理为文件内去重（保留第一条）+ 与已有词库同键仅计数提示，确认后一律写入新建词库。这些能力列入赛后路线图。
- **音标码点规范化**：解析层 `core.IpaNormalizer` 把音标中的西里尔/遗留形似字母一对一映射为正确 IPA 码点（`ә` U+04D9→`ə` U+0259、`є` U+0454→`ɛ` U+025B、`ӡ` U+04E1→`ʒ` U+0292、`о` U+043E→`ɔ` U+0254、`а` U+0430→`ɑ` U+0251、`і` U+0456→`i` U+0069，含大写变体）；随包 TSV 源文件保持不变，内置 TSV 与 CSV/TSV/Anki、SAF 导入走同一 `DeckParser.mapRow` 收口全部生效。`IpaNormalizerTest` 逐条映射并断言全量 2100 张内置卡解析后的 IPA 不含任何 U+0400–U+04FF 西里尔码点。
- **数据导出（SAF，零新增权限）**：设置 → 数据与隐私新增「导出学习数据（CSV）」与「导出进度 JSON」两个入口，经 `ActivityResultContracts.CreateDocument`（`ACTION_CREATE_DOCUMENT`）拉起系统文件选择器，由用户选定保存位置：CSV 为任务契约 9 列 `word,phonetic,pos,meaning,deck,interval,ease,due,reviews`（RFC4180 转义逗号/引号/换行、CRLF、UTF-8；`deck` 取当前语言词库显示名；interval/ease/due/reviews 对应 `intervalDays/ef/dueEpochMs/reps`）；可选 JSON 含完整卡片 SRS 字段、复习日志、会话、设置与每日计数。序列化是纯 Kotlin `core.DataExport`（`DataExportTest` 6 例：表头契约、经生产 RFC 解析器往返、逗号/引号/换行转义、JSON 往返、建议文件名），写盘由 `export.ExportService` 单线程后台执行、主线程回调状态胶囊；SAF Uri 自带授权，Manifest 仍无任何权限。设置页导出入口有专属 Roborazzi 真实渲染帧 `store/screens/real-settings-export-zh.png`。
- **第二窗口（多窗口）**：固定容器 id `wordspace_stats_board` 的 520×720 Planar 竖版「实时学习看板」`WindowContainer`，与主窗口共享同一 `StateFlow`/Compose 状态仓库（`StudyController.shared` / `AppContainer`），评级后今日数字、本轮进度、四评级分布、近 7 天柱即时刷新；可移动/缩放/窗内关闭，反复开关不泄漏。
- **统计**：连续天数、累计学习卡片/累计评级、近 30 天保持率（样本 <20 显示不足）、评级分布（堆叠条 + 四档图例）、近 7 天柱状、**近 18 周 × 7 天共 126 格学习日历热力图**（周一开头、按 04:00 学习日切分归属、5 档陶土透明度色阶 + 「少/多」图例与月份标签，外层语义节点播报活跃天数与评级总数；主统计页限宽 660dp 居中，`wordspace_stats_board` 看板窗口同步挂载）、未来 7 天到期预测、词库进度；独立统计看板窗口另含今日三数、本轮评级分布、连续天数与近 7 天柱。SPEC 规划的近 30 天柱状仍在赛后路线图。
- **应用内法律面板**：设置 → 关于 →「开源许可 · 隐私 · 署名」进入只读 `LegalScreen` 子路由，随包分发四份法律文本资产（`app/src/main/assets/legal/`）：Apache License 2.0（应用代码）、ECDICT 词库 MIT、Noto Sans SC SIL OFL 1.1、中文隐私政策；索引页另提供「在 GitHub 查看源代码」入口。资产存在性/关键标记与 `LegalDocs` 注册表一一对应由 `LegalAssetsTest` 守卫，并附索引页与 Apache 文档页两张 Roborazzi 真实渲染截图；`tools/spatial-lint` strict 对全仓 0 findings。
- **双语与无障碍**：全部用户可见文案走 `WordSpaceCopy` 中英键表（`WordSpaceStrings.kt`），切换即时重组生效；减少透明度（所有玻璃面切实底 + 暖发丝边）、三档字号（1.0/1.15/1.3，经 `LocalDensity.fontScale`）、减少动效、TTS 语速与自动发音开关；所有可点元素 ≥60dp 热区并带 `contentDescription`。
- **数据与稳定性**：`filesDir/wordspace/wordspace.json` 单文件，tmp+fsync+原子 rename、`.bak` 备份、损坏隔离与备份恢复、`schemaVersion` 迁移框架；Application `onStop` 强制落盘；TTS 为 applicationContext 级单例；控制器只持有 Application Context，不泄漏 Activity；核心调度/错词/队列/统计日历/解析/音标规范化/存储/导入规划/导出序列化/法律资产均为纯 Kotlin 或资产守卫并配 JVM 单测（**当前 175 个测试全部通过**，按 `app/build/test-results/testDebugUnitTest` 下 22 个 XML 汇总：failures/errors/skipped 均为 0，其中含 19 个 Roborazzi 截图测试与 `SoakSimulationTest` 的 46 分钟假时钟浸泡/日志上限回归；2026-12-04 实测口径）。

## 商店物料与功能图

下列位图由本仓 `tools/make_store_assets.py` 生成（品牌色与 `WordSpaceTokens.kt` 白瓷液态玻璃 v1 令牌同源，
中文使用随仓 vendored 的 SIL OFL Noto Sans SC，精确像素与体积在脚本内校验，JPEG 无 EXIF）。
宽海报与六张详情图合成 `store/screens/real-*.png` 的真实 Compose JVM 渲染（截图测试
`StoreScreenScreenshotTest.kt` 产出，无需头显或 adb），方形海报与投稿图标使用同一矢量品牌稿。
复现方式（需要 Pillow）：

```sh
uv run --no-project --with pillow python3 tools/make_store_assets.py
# 或在已安装 Pillow 的 Python 中：python3 tools/make_store_assets.py
```

APK 启动器图标与 PICO `PXRC-Package-R1001` 三层 1024² 立体图标（`mipmap-xxxhdpi/ic_spatial_launcher.png`、`drawable/icon_3d_layer_0..2.png` 与 `icon_3d_sdf_0..2.png`，数组引用顺序见 `app/src/main/res/values/drawables_3d.xml`）由 `tools/make_app_icons.py` 按同一品牌稿生成：暖奶油实底背景层（内切圆区域 alpha=255）+ 陶土轨道环/白瓷玻璃卡中层 + 陶土「词」印章前景层与对应 SDF 柔边遮罩，扁平启动器图标即三层合成，与 `store/icon-1024.jpg` 同源：

```sh
uv run --no-project --with pillow python3 tools/make_app_icons.py
```

宽幅海报（2560×1440，Vibe Lab 必填）：

![空间单词卡宽海报](store/poster-2560x1440.jpg)

投稿图标（1024×1024 JPG ≤4 MiB）与 Space Program 方形海报（1024×1024 JPG ≤5 MiB）：

<p align="center">
  <img src="store/icon-1024.jpg" width="260" alt="空间单词卡投稿图标"/>
  &nbsp;&nbsp;
  <img src="store/square-poster-1024.jpg" width="260" alt="空间单词卡方形海报"/>
</p>

详情页功能图（2560×1440，共 8 张；detail-1..7 登记于 `vibelab.yaml` 的 7 图上限，detail-8 为 README/路演专用；叙事顺序对应赛事 shotlist）：

**01 钩子帧 · 双面学习卡与四评级**

![详情图1 双面学习卡](store/detail-1.jpg)

**02 核心三步 · 选词库 → 学习翻面 → 四档评级**

![详情图2 核心三步](store/detail-2.jpg)

**03 双窗口同步 · 主窗口与 wordspace_stats_board 看板**

![详情图3 双窗口](store/detail-3.jpg)

**04 导入预览 · CSV/TSV/Anki 解析检测**

![详情图4 导入预览](store/detail-4.jpg)

**05 统计页 · 四项 KPI、评级分布、近 7 天柱、未来 7 天预测与词库进度**

![详情图5 统计](store/detail-5.jpg)

**06 隐私与美术 · 零权限、离线、无障碍与品牌令牌**

![详情图6 隐私与美术](store/detail-6.jpg)

**07 空间翻面英雄帧 · Y 轴 3D 透视、前后卡栈与四档评级**

![详情图7 空间翻面英雄帧](store/detail-7.jpg)

**08 126 格学习日历 · 近 18 周热力图与五档色阶**

![详情图8 学习日历](store/detail-8.jpg)

> **关于详情图的真实性**：`store/poster-2560x1440.jpg` 与 `store/detail-1..8.jpg`
> （其中 detail-1..7 登记于 `vibelab.yaml`，detail-8 日历帧仅供 README/路演）
> 由 `tools/make_store_assets.py` 把 `store/screens/real-*.png` 真实 Compose 渲染
> （Roborazzi + Robolectric 在 JVM 上渲染的精确界面树，使用随仓真实词库与生产
> 控制器状态；取景范围与局限见 [`store/README.md`](store/README.md)）合成进白瓷
> 液态玻璃版式，不再使用手绘界面 mock。它们不是 PICO Space Pro 真机截图或录屏；
> 本仓库不发布伪造的设备截图。按 PICO Space Program 统一准入门槛，正式提交前仍需
> 在真机上按 [`docs/SPEC.md`](docs/SPEC.md) 第 16.3 节执行 30 分钟 soak，并按
> 「钩子帧 → 核心三步 → 双窗口同步 → 导入预览 → 统计/设置 → 美术」采集 1–7 张
> 2560×1440 真机图，以同名角色放入 `store/screens/` 后重跑脚本即可替换/增补；
> 计划采集的画面清单见下文「真机验收」。

## 构建与测试

工具链与 Vibe Lab 云端打包口径一致：

- **JDK 17**（Vibe Lab 云端固定 JDK 17；本机 Eclipse Temurin 21 同样已验证）；Java/Kotlin 字节码目标 11（≤17）。
- Android SDK 35：`compileSdk = 35`、`minSdk = 35`、`targetSdk = 35`。
- Gradle 8.13 wrapper、AGP 8.13.2、Kotlin 2.1.20、PICO Spatial SDK BOM 6.3.4。
- ABI 仅 `arm64-v8a`；`packaging.jniLibs.useLegacyPackaging = false`（原生库未压缩、16 KB ELF 页对齐）。

```sh
./gradlew assembleDebug          # 产物 app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # 175 个 JVM 单元测试（含 19 个 Roborazzi 截图测试、46 分钟确定性 soak 模拟；SM-2、错词状态机、队列 peek、统计日历、解析、音标规范化、CSV/JSON 导出、存储、导入规划、双语键对齐、法律资产守卫）
./gradlew assembleRelease        # 产物 app/build/outputs/apk/release/app-release-unsigned.apk
```

release 构建不配置签名（Vibe Lab 云端统一签名）；在已授权的头显上安装调试包：

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

离线环境若 Gradle 缓存已包含全部依赖，可追加 `--offline`；请按本机情况设置 `JAVA_HOME` 与 `ANDROID_HOME`，
不要把本机绝对路径写入仓库——`local.properties` 已在 `.gitignore` 中且不会被提交。

**可选静态门禁**：PICO Spatial lint（strict，R1001 图标/空间 API、Compose 无障碍与交互规则）的零依赖 Node 工具已 vendored 到本仓 `tools/spatial-lint/`（上游 `Boulea7/pico-space-pro-kit`，来源、版本 SHA 与改动说明见 `tools/spatial-lint/PROVENANCE.md`），本仓构建与测试不依赖它，但 CI 会运行：

```sh
node tools/spatial-lint/cli.mjs --strict --ignore tools/spatial-lint/test .
```

最近一次实跑（2026-12-04，vendored 副本与上游 kit HEAD `6d19f3c` 双跑一致；新增音标规范化与导出代码后复跑）：扫描 66 个文件，PASS 0 errors、0 warnings，退出码 0。
`.github/workflows/ci.yml` 在 GitHub Actions（JDK 21）中依次运行 `:app:testDebugUnitTest` + `:app:assembleRelease`、上述 spatial-lint strict 门禁，以及 `tools/build_decks.py` 的词库行数（1000/800/300）与表头一致性检查。

## Vibe Lab / Space Program 提交底稿

- [`vibelab.yaml`](vibelab.yaml) 是官方 `pico-release-cli-cn` 清单，也是网页表单的同一份填写底稿：
  名称/简介/标签（CLI 路线恰好一个 `..._education` 预设键）/分类/物料路径/版本说明/审核测试路径/
  仓库地址/技术栈/AI 工具与模型/特性枚举/两个空间容器均已固化为真实值。
- 提交前可用 `vibelab-starter` 仓库的 `tools/vibelab_check.py` 对本仓根运行自检（纯标准库，
  校验清单 schema、枚举、文案长度、物料精确像素/体积、Gradle 工具链与 APK 对齐）。
  2026-12-04 完成 IPA 规范化、SAF 数据导出与路演套件后实测复跑结果：**PASS（26 PASS · 1 WARN · 0 FAIL，退出码 0，无阻断项）**。
  唯一 WARN 为根目录存在本机 `local.properties` 但未被 git 跟踪且已被 `.gitignore` 忽略，属预期
  （云构建环境自行提供 `ANDROID_HOME`）。release APK 已于当日 09:03 用当前源码执行
  `./gradlew --offline :app:recordStoreScreens assembleRelease` 重建，APK 时效、zipalign -P 16、
  原生库 16KB ELF 对齐与体积检查均 PASS；APK 为未签名 release 包，由 Vibe Lab 云端统一签名。
- 提交链路要求 GitHub 公开仓 `https://github.com/Boulea7/wordspace-xr` 与完整 40 位 Commit SHA：
  建仓并 `git push -u origin main` 后，用 `git rev-parse HEAD` 取 SHA 填入 `vibelab.yaml` 的
  `build.commit_sha` 或网页表单，并确认远端 HEAD 一致。

## 隐私

WordSpace 完全离线，隐私政策见仓库根的 **[PRIVACY.md](PRIVACY.md)**（简体中文为主，附英文摘要）。要点：

- `AndroidManifest.xml` 不声明任何 `<uses-permission>`；debug/release 合并 APK 均无 `INTERNET`
  （仅 AndroidX 自动生成的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`），源码无网络请求/统计/登录。
- 学习数据仅存应用私有目录 `filesDir/wordspace/wordspace.json`（`allowBackup=false`、原子写 + `.bak`），
  设置内「清空全部数据」可删除。
- SAF 导入仅获得用户所选单个文件的临时读取授权；SAF 导出仅向用户通过「创建文档」选定的单个 Uri 写入；TTS 由系统引擎提供。
- 联系方式走 [GitHub Issues](https://github.com/Boulea7/wordspace-xr/issues)，仓库公开材料不含真实姓名、手机号或邮箱。

## 数据来源与许可

- **应用代码**：Apache License 2.0，见 [LICENSE](LICENSE)。
- **内置词库数据**：由开源词典数据库 [ECDICT](https://github.com/skywind3000/ECDICT)
  （作者 skywind3000 / Linwei，**MIT License**）的 `ecdict.csv` 经 `tools/build_decks.py`
  按考试标签与词频筛选、清洗生成 `app/src/main/assets/decks/*.tsv`。
  ECDICT 的 MIT 许可证全文保留在 [`third_party/ECDICT/LICENSE`](third_party/ECDICT/LICENSE)，
  上游提交、CSV SHA-256、选取规则与复现方法见 [`third_party/README.md`](third_party/README.md)；
  `assets/decks/index.json` 每个词库的 `source` 均标注 `ECDICT (MIT)`。
  词库数据版权归 ECDICT 作者所有，应用代码以 Apache-2.0 发布。
- **商店物料字体**：`tools/fonts/NotoSansSC-VF.ttf` 为 SIL Open Font License 1.1 的 Noto Sans SC，
  许可证全文见 [`tools/fonts/NotoSansSC-OFL.txt`](tools/fonts/NotoSansSC-OFL.txt)。
- **应用内法律文本**：上述 Apache-2.0、ECDICT MIT、Noto OFL 1.1 全文与中文隐私政策复制于
  `app/src/main/assets/legal/`（来源、上游日期与 SHA-256 台账见该目录 `README.md`），由
  `LegalScreen` 只读展示、`LegalAssetsTest` 守卫，设置 → 关于 →「开源许可 · 隐私 · 署名」进入。
- 导入功能只读取用户通过系统文件选择器显式授予的文件；导出功能只写入用户通过「创建文档」选择器显式指定的文件；均不申请存储权限。

## 真机验收状态（待完成项，如实记录）

代码侧防护（进程级单例 `StudyController`/`AppContainer`、tmp+fsync+原子 rename+`.bak`、
Application `onStop` 强制落盘、TTS 应用级单例、175 个 JVM 测试全绿（含 19 个 Roborazzi 截图测试与 46 分钟确定性 soak 模拟）、JDK17/21 构建成功、
spatial-lint strict 2026-12-04 实跑 74 文件 0 错 0 警（见上文静态门禁节）、checker 结论 PASS（0 FAIL））已就位，但以下事项必须在用户的 PICO Space Pro 上人工完成：

- 注视 + 捏合、手柄射线/扳机、蓝牙键盘、系统 TTS 离线语音的真机验收；
- 按 `docs/SPEC.md` 16.3 执行 30 分钟 soak（每轮 ≥40 卡含两次 AGAIN 入错词本、统计窗开关 2 次核对同步、
  切 5 个 Tab、切语言 4 次、切换大字号/减少透明度/减少动效、导入一个 CSV 与一个 Anki txt；
  每 5 分钟采集 meminfo PSS、logcat FATAL/ANR、gfxinfo），产出 `docs/QA/SOAK-2026-12-xx.md`；
  机主执行手册（开始前准备、每 5 分钟动作与观察项、可选 adb 采集命令、通过/不通过判据、
  风险→代码位置审计表、仓库内 46 分钟确定性 JVM 浸泡模拟结果与边界）见
  [`docs/SOAK_CHECKLIST.md`](docs/SOAK_CHECKLIST.md)（配套测试
  `app/src/test/kotlin/.../state/SoakSimulationTest.kt`）；
- 采集真机详情截图/录屏替换 `store/detail-*.jpg` 设计图，并在 README 截图节嵌入真实图片。

## 路线图

当前 v1.0（PICO Space Program 参赛版）已交付完整学习闭环、导入、双窗口、双语与无障碍基线。
后续候选（不在当前版本承诺内）：

- APKG / Anki 牌组二进制与媒体导入；
- 更多内置词库（考研/托福/雅思等）；
- 25 分钟长会话休息提示、更多无障碍与对比度降级；
- 端侧数据备份与多设备迁移（本地 CSV/JSON 导出已在 v1.0 交付，仍不做云账号）；
- 赛后基于错词本的低门槛复习小游戏皮肤（不替代 SM-2 调度）；
- 近 30 天柱状统计、空间音频（SP-A11Y/音频 ECS 接线）与 Volumetric word wall 等更激进的空间化表达。

应用内「隐私政策 / 开源许可与 ECDICT 署名」只读面板已在 v1.0 交付（设置 → 关于 → 开源许可 · 隐私 · 署名）。

设计与交互的完整规格见 [`docs/SPEC.md`](docs/SPEC.md)，PICO Spatial SDK 6.3.4 落地笔记见
[`docs/dev/SPATIAL_API_NOTES.md`](docs/dev/SPATIAL_API_NOTES.md)；路演分镜与演示手册见
[`docs/ROADSHOW.md`](docs/ROADSHOW.md)；30 分钟头显浸泡协议、风险代码映射与 JVM 模拟结果见
[`docs/SOAK_CHECKLIST.md`](docs/SOAK_CHECKLIST.md)。

---

# WordSpace (English)

WordSpace is an open-source (Apache-2.0) spatial vocabulary trainer for the **PICO Space Pro**
(PICO OS 6, Android 16, PICO Spatial SDK 6.3.4), built around a real learning loop rather than a
rhythm mini-game. It ships **2100 offline cards derived from [ECDICT](https://github.com/skywind3000/ECDICT)
(MIT)** — CET-4 core 1000, CET-6 core 800, daily high-frequency 300 — with word, IPA, part of speech
and Chinese meaning on the card faces plus offline system TTS. The bundled decks contain no example
sentences (the source ECDICT CSV has none and none were invented); the example area renders only for
user-imported decks that include an `example` column.

The scheduler is an exact SM-2 implementation with Anki-style learning steps and four grades
(Again/Hard/Good/Easy) showing live interval previews; a mistake book auto-collects cards graded Again
twice and removes them after three consecutive passes. A 760×470dp white liquid-glass card sits on a
three-layer "card table": two non-destructively peeked upcoming queue cards render as backdrop layers
(scale 0.96/0.92, offset 10/20dp, alpha 0.90/0.70), and the main card flips on the Y axis with a real
3D perspective (`cameraDistance = 1200dp`) plus a mid-flip 0.982 pulse (fade under reduce-motion).
The full-width Show-Answer CTA aligns exactly with the post-flip grade row (render assertion:
x=112..2128 px, width 2016 px at 2x). Keyboard shortcuts: `Space/Enter` flip, `1–4` grade, `R` replay,
`Esc` back. Import supports CSV/TSV/semicolon/pipe and Anki plain text with UTF-8/GBK detection,
delimiter detection and a 10-row preview. A pure core `IpaNormalizer` maps Cyrillic/legacy look-alike
letters in phonetics to the canonical IPA code points (`ә` U+04D9→`ə` U+0259, `є` U+0454→`ɛ` U+025B,
`ӡ` U+04E1→`ʒ`, `о` U+043E→`ɔ`, `а` U+0430→`ɑ`, `і` U+0456→`i`, plus uppercase variants) at the single
parser row-mapping choke point, so the shipped TSV sources stay untouched and every CSV/TSV/Anki/SAF
import is normalized too; a full-deck test asserts no U+0400–U+04FF Cyrillic code point remains in any
parsed IPA across all 2100 cards. Settings → Data & privacy also offers SAF export with no new
permission: **Export learning data (CSV)** writes the nine contract columns
`word,phonetic,pos,meaning,deck,interval,ease,due,reviews` (RFC4180 escaping for commas/quotes/newlines,
CRLF, UTF-8; deck uses the localized deck name) and an optional **Export progress JSON** with full
card SRS fields, review logs, sessions, settings and daily counters. Serialization is pure Kotlin
`core.DataExport` (six JVM tests cover the header contract, a round-trip through the production RFC
parser, escaping and JSON round-trip); `export.ExportService` writes on a background thread. The export
entry has its own Roborazzi frame `store/screens/real-settings-export-zh.png`. Statistics include the day streak, total cards studied and
total reviews, 30-day retention (with a low-sample state), grade distribution with a stacked bar and
legend, a last-7-day bar chart, an 18-week × 7-day (126-cell) study calendar heatmap (Monday-first,
04:00 study-day rollover, five Clay alpha tiers with Less/More legend and month labels; mounted in
both the main Stats page at 660dp max width and the stats board window), a next-7-day due forecast
and per-deck progress; a second `wordspace_stats_board` 520×720 planar window shares state with the
main window and updates on every grade, showing today's three counters, the current session's grade
distribution, the streak, the last-7 bars and the same calendar. The SPEC-planned 30-day bars remain
on the roadmap. An in-app legal panel (Settings → About → Licenses, privacy & credits) shows the
bundled Apache-2.0, ECDICT MIT, Noto Sans SC OFL 1.1 and Chinese privacy texts as read-only assets
with a GitHub source entry, guarded by `LegalAssetsTest` and two Roborazzi frames. The UI is fully
bilingual (Simplified Chinese / English) with three font scales, reduce-transparency/reduce-motion
toggles and ≥60dp hit targets. Controller, gaze+pinch (design primary, pending real-device
verification) and physical keyboard are all supported paths.

**Privacy:** fully offline. The manifest declares no `uses-permission` and the merged APK has no
`INTERNET` (verified with aapt2 on debug and release APKs); there is no network code, analytics or
login. Progress lives in app-private `filesDir/wordspace/wordspace.json` with atomic writes and a `.bak`
backup (`allowBackup=false`), and **Settings → Data & privacy → Erase all data** deletes it. SAF import
reads only the single file the user picks; SAF export writes only to the single Uri the user creates
via the system document picker. See [PRIVACY.md](PRIVACY.md).

**Build:** JDK 17 (Vibe Lab cloud) or JDK 21 (local, verified), Android SDK 35, Gradle 8.13 wrapper,
AGP 8.13.2, Kotlin 2.1.20, PICO Spatial BOM 6.3.4, arm64-v8a only, `useLegacyPackaging=false`.

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest      # 175 JVM unit tests (incl. 19 Roborazzi screenshot tests and a deterministic 46-minute soak simulation), all green per the app/build/test-results XML aggregate (22 XMLs) on 2026-12-04
./gradlew assembleRelease        # unsigned release APK; Vibe Lab signs in the cloud
```

Store bitmaps in `store/` (1024² icon, 2560×1440 wide poster, 1024² square poster, eight 2560×1440
feature frames — detail-1..7 registered in `vibelab.yaml`, detail-8 README/roadshow only) are generated by `tools/make_store_assets.py` with the vendored OFL Noto Sans SC font.
The APK launcher icon and the PXRC-Package-R1001 three-layer 1024² spatial icons with SDF masks
(`mipmap-xxxhdpi/ic_spatial_launcher.png`, `drawable/icon_3d_layer_0..2.png`,
`drawable/icon_3d_sdf_0..2.png`) are generated by `tools/make_app_icons.py` from the same warm-cream
and clay「词」brand artwork as `store/icon-1024.jpg`.
The wide poster and eight detail frames composite the real Compose screens rendered on the JVM by
`StoreScreenScreenshotTest.kt` (`store/screens/real-*.png`, exact inner UI trees with the shipped
decks and production controllers) into the same glass layouts; detail-1..7 are registered in
`vibelab.yaml` (the seven-image cap) while detail-8 (the 126-cell calendar) is README/roadshow
only; they are not hand-drawn mocks, but
they are also not yet PICO Space Pro headset captures. Real headset screenshots and the 30-minute
soak evidence remain a pre-submission device task tracked in `docs/SPEC.md` §16–17; the Chinese
owner runbook with 5-minute checkpoints, adb meminfo/logcat/gfxinfo commands, pass/fail criteria,
a risk-to-code table and the deterministic 46-minute JVM soak simulation results is
[`docs/SOAK_CHECKLIST.md`](docs/SOAK_CHECKLIST.md) (test:
`app/src/test/kotlin/.../state/SoakSimulationTest.kt`). Dropping
same-role captures into `store/screens/` and rerunning the script replaces the JVM renders. The Vibe Lab manifest and web-form worksheet is [`vibelab.yaml`](vibelab.yaml);
the starter `vibelab_check.py` reports PASS (26 PASS · 1 WARN · 0 FAIL, exit 0, no
blockers) on the final 2026-12-04 run after the IPA-normalizer, SAF export and roadshow-kit
work. The single WARN is the expected untracked, git-ignored `local.properties`. The unsigned
release APK was rebuilt at 09:03 with the current sources via
`./gradlew --offline :app:recordStoreScreens assembleRelease`; APK freshness, zipalign -P 16,
16 KB ELF alignment and size checks all pass, and Vibe Lab signs the release in the cloud.

**License & data:** application code is Apache-2.0 (see [LICENSE](LICENSE)); bundled deck content is
derived from ECDICT (MIT; full text in `third_party/ECDICT/LICENSE`, provenance in
`third_party/README.md`); the Noto Sans SC store font is SIL OFL 1.1. All four legal texts are also
shipped as in-app assets and shown by the read-only Legal panel (Settings → About). A vendored
zero-dependency PICO spatial-lint runs `node tools/spatial-lint/cli.mjs --strict --ignore
tools/spatial-lint/test .` (74 files, 0 errors / 0 warnings on 2026-12-04 after the rebuilt onboarding/legal reflow and glass hairline pass; provenance in
`tools/spatial-lint/PROVENANCE.md`) and `.github/workflows/ci.yml` runs unit tests, release assemble,
the lint gate and deck consistency checks. Contact via [GitHub Issues](https://github.com/Boulea7/wordspace-xr/issues).
