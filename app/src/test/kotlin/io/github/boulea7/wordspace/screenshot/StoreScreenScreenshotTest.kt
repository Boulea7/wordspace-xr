package io.github.boulea7.wordspace.screenshot

import android.app.Application
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.wordspace.WordSpaceTextDensity
import io.github.boulea7.wordspace.core.AppLanguage
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.ui.DecksScreen
import io.github.boulea7.wordspace.ui.ImportWizardScreen
import io.github.boulea7.wordspace.ui.LegalDocs
import io.github.boulea7.wordspace.ui.LegalScreen
import io.github.boulea7.wordspace.ui.LegalTextLoader
import io.github.boulea7.wordspace.ui.MistakesScreen
import io.github.boulea7.wordspace.ui.OnboardingScreen
import io.github.boulea7.wordspace.ui.StatsBoardContent
import io.github.boulea7.wordspace.ui.StatsScreen
import io.github.boulea7.wordspace.ui.SettingsScreen
import io.github.boulea7.wordspace.ui.StatusCapsuleContent
import io.github.boulea7.wordspace.ui.StudyScreen
import io.github.boulea7.wordspace.ui.TodayScreen
import io.github.boulea7.wordspace.ui.WordSpaceActions
import io.github.boulea7.wordspace.spatial.WsCuePort
import io.github.boulea7.wordspace.spatial.WsHapticPort
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsGlassSurface
import androidx.compose.foundation.shape.RoundedCornerShape
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream

/**
 * Renders the app's REAL Compose window content on the JVM (Robolectric NATIVE
 * graphics + Roborazzi) and writes the store screenshots to the directory in
 * the `store.screens.dir` system property (set by the Gradle test tasks):
 *
 *   real-today-zh.png               Today page, Chinese, 1120x680dp main panel
 *                                   (streak 7, 12/20 new + 34/200 review
 *                                   caps, due tiles, resume CTA, status capsule;
 *                                   36dp seam ends on the full CTA)
 *   real-today-en.png               Same Today page in English locale (20dp seam
 *                                   compensates CJK metric height so the pair share
 *                                   the CTA-only boundary, estimate clipped)
 *   real-decks-zh.png               Decks/library page scrolled to the
 *                                   DECKS_ALL_ROWS_SEAM_DP (~115dp) seam with the
 *                                   three bundled ECDICT decks, real progress
 *                                   counts and enable switches
 *   real-decks-top-zh.png           Decks page at the DECKS_TOP_SEAM_DP (0dp)
 *                                   top-story seam: the primary 导入词表 (Import
 *                                   list) CTA + import hint + the new
 *                                   deckEnableHint (switch vs active badge) +
 *                                   内置词库 title and the first two rows, with
 *                                   the fold in the clean gap before row three
 *   real-study-card-front-zh.png    Study session card front (real CET-4 seed
 *                                   card "state", IPA + deck chip + flip hint)
 *   real-study-card-back-zh.png     Same card flipped to the answer with the
 *                                   four grade buttons and interval previews
 *   real-study-card-flip-zh.png     Mid-flip perspective hook at 0.38 (68.4°;
 *                                   ROADSHOW hook frame, word heavily compressed)
 *   real-study-card-flip-hero-zh.png Flagship store hero at 0.26 (46.8°):
 *                                   readable "state"/"steit" under the Y-axis
 *                                   perspective with the two background stack cards
 *   real-stats-board-zh.png         Second 520x720dp stats board window with
 *                                   live session grade distribution + 7-day chart
 *   real-import-preview-zh.png      Import wizard PREVIEW (real parsed CSV:
 *                                   file/format/encoding/delimiter rows, encoding
 *                                   + delimiter override chips, counts, deck name,
 *                                   first 10 sample rows) — store detail-4 main frame
 *   real-mistakes-zh.png            Mistake book with the 3 seeded due cards
 *                                   (rule copy, 3 张错词 count, practice-due/all
 *                                   buttons, three MistakeRow entries)
 *   real-onboarding-zh.png          First-run onboarding step 0 (deck pick) in the
 *                                   fixed top-row / scrolling middle / fixed bottom
 *                                   bar layout at scroll 0: StepDots with step 1
 *                                   highlighted + language button, app name, new
 *                                   tagline, the 2,100-card intro and three bundled
 *                                   deck rows (CET-4 selected with check + bilingual
 *                                   desc), and the full-width 下一步 / 先导入我的词表
 *                                   action bar
 *   real-onboarding-en.png          Same step-0 frame in English (Continue /
 *                                   Import my own list first; long English copy wraps)
 *   real-onboarding-ready-zh.png    Onboarding step 2 (Ready) after two
 *                                   onboardingNext() calls: summary card with the
 *                                   full four-grade explanation obReadyBody, new
 *                                   key hints and offline helper, fixed
 *                                   上一步 / 开始今日学习 bar (210dp middle seam)
 *   real-study-summary-zh.png       Session summary after 6 scripted Easy grades
 *                                   (six metric tiles, streak/next-due line,
 *                                   back-to-today / view-stats buttons)
 *
 * The Spatial SDK panel/scene hosts (`DefaultWindowContainer`, `WindowContainer`,
 * native `TabBar`, `Augment`, `Subwindow`, navigator/haptic/audio CompositionLocals)
 * are intentionally not rendered: the tests target the exact inner content
 * composables ([TodayScreen], [DecksScreen], [StudyScreen], [StatsBoardContent]
 * and [StatusCapsuleContent]) inside those panels, fed real bundled seed data
 * through the production parser/controller/engine. Spatial feedback ports are
 * supplied as no-op implementations; every UI action callback is an empty lambda.
 *
 * Run via `./gradlew :app:recordStoreScreens` to write directly into store/screens/.
 */
@RunWith(RobolectricTestRunner::class)
class StoreScreenScreenshotTest {

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun storeBackdropAssetExists() {
        // glass P1-3：截图宿主的高色彩复杂度房间背景放在 test 源集资源
        // （app/src/test/resources/store-backdrop/room.jpg），只供 JVM 渲染、不进 APK。
        val stream = StoreScreenScreenshotTest::class.java
            .getResourceAsStream("/store-backdrop/room.jpg")
        assertTrue("test resource /store-backdrop/room.jpg must exist on the test classpath", stream != null)
        stream!!.use { input ->
            val bytes = input.readBytes()
            assertTrue("room.jpg must be a real >100KB backdrop, got ${bytes.size}B", bytes.size > 100_000)
            assertTrue(
                "room.jpg must be a JPEG (FF D8 FF magic), got ${bytes.take(3).joinToString { "%02X".format(it) }}",
                bytes.size >= 3 &&
                    bytes[0] == 0xFF.toByte() &&
                    bytes[1] == 0xD8.toByte() &&
                    bytes[2] == 0xFF.toByte(),
            )
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realTodayChinese() {
        val controller = StoreScreenFixtures.todayController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-today-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = true) {
                // ZH seam 36dp: the CJK line metrics make the Chinese column ~27.5dp
                // taller above the CTA than English at the same offset. At 36dp the
                // 88dp primary CTA keeps its full rounded corners and the Chinese
                // estimate line (预计约 N 分钟) stays clipped below the 428dp scroll
                // viewport, so the frame ends on the CTA like the English pair.
                TodayScreen(controller, testActions(), initialScrollDp = ZH_TODAY_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realTodayEnglish() {
        val controller = StoreScreenFixtures.todayController(AppLanguage.EN)
        captureStorePng(
            fileName = "real-today-en.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = true) {
                // EN seam 20dp (vs ZH 36dp): compensate the ~27.5dp CJK metric
                // accumulation so both paired frames share the same editing boundary
                // — the full 88dp CTA as the last visible element, with the
                // "About N min" estimate clipped in BOTH languages (at the old
                // shared 36dp seam the English estimate peeked into the frame while
                // the Chinese one was cut, making the pair inconsistent).
                TodayScreen(controller, testActions(), initialScrollDp = EN_TODAY_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realDecksChinese() {
        val controller = StoreScreenFixtures.todayController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-decks-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = true) {
                // Scroll the real Decks column to its bottom seam (DECKS_ALL_ROWS_SEAM_DP)
                // so all three bundled deck rows (with progress + enable switches and the
                // third row's full card) are inside the 428dp scroll viewport. The extra
                // deckEnableHint line added by glass P2-5 grows the top block ~40dp, so
                // the old 75dp seam was retuned to ~115dp from the rendered PNG geometry.
                // The page-top import CTA is carried by the separate real-decks-top frame.
                DecksScreen(controller, testActions(), initialScrollDp = DECKS_ALL_ROWS_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realDecksTopChinese() {
        val controller = StoreScreenFixtures.todayController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-decks-top-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = true) {
                // Top-story seam DECKS_TOP_SEAM_DP (glass P2-5): at 0dp the primary
                // 导入词表 CTA, the CSV/TSV/Anki hint and the new deckEnableHint
                // (switch vs active badge) plus the 内置词库 title and first two
                // rows are all complete; after the hint reflow the fold lands in the
                // clean CET-6 / third-row gap, so the old blank third-row strip is
                // gone. The third row's full title is carried by real-decks-zh at
                // DECKS_ALL_ROWS_SEAM_DP (a positive top seam would slice the CTA at
                // the top fold — see the companion constant comment for the geometry).
                DecksScreen(controller, testActions(), initialScrollDp = DECKS_TOP_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realStudyCardFrontChinese() {
        val controller = StoreScreenFixtures.studyController(flipped = false)
        captureStorePng(
            fileName = "real-study-card-front-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                StudyScreen(controller, testActions())
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realStudyCardBackChinese() {
        val controller = StoreScreenFixtures.studyController(flipped = true)
        captureStorePng(
            fileName = "real-study-card-back-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                // 0ms unlock seam: render the settled frame a real user sees ~160ms
                // after flipping (all four grade buttons enabled with brand colors).
                StudyScreen(controller, testActions(), gradeReadyLockMs = 0L)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realStudyCardFlipPerspectiveChinese() {
        val controller = StoreScreenFixtures.studyController(flipped = false)
        captureStorePng(
            fileName = "real-study-card-flip-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                // 确定性翻页中段：0.38 → 外旋转 68.4°（换面边界 0.5 之前，正面可见），
                // 透视相机 + 中段脉冲 + 前后卡栈同框；两张背景层是空白玻璃面，
                // 不带 might/part 等下一张卡的文字，不会透过半透明主卡形成重影。
                StudyScreen(
                    controller,
                    testActions(),
                    gradeReadyLockMs = 0L,
                    flipProgressOverride = FLIP_PERSPECTIVE_PROGRESS,
                )
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realStudyCardFlipHeroChinese() {
        val controller = StoreScreenFixtures.studyController(flipped = false)
        captureStorePng(
            fileName = "real-study-card-flip-hero-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                // 招牌空间英雄帧：0.26 → 外旋 46.8°（FLIP_HERO_PROGRESS，在
                // 0.22–0.26 目视区间内锁定）。比路演钩子帧 0.38/68.4° 更缓——
                // 0.38 帧里正面单词被透视压缩成近不可读窄字形，不能直接当商店
                // 主视觉；0.26 在真实 Y 轴 3D 翻面空间感与 `state`/`steit`
                // 可读性之间取平衡，卡后两张队列背景卡的纵深与中段脉冲同框保留。
                StudyScreen(
                    controller,
                    testActions(),
                    gradeReadyLockMs = 0L,
                    flipProgressOverride = FLIP_HERO_PROGRESS,
                )
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.STATS_QUALIFIERS, application = Application::class)
    fun realStatsBoardChinese() {
        val controller = StoreScreenFixtures.statsBoardController()
        captureStorePng(
            fileName = "real-stats-board-zh.png",
            expectedWidthPx = STATS_WIDTH_PX,
            expectedHeightPx = STATS_HEIGHT_PX,
        ) {
            StatsBoardHost(controller)
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realStatsCalendarChinese() {
        val controller = StoreScreenFixtures.calendarController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-stats-calendar-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                // Seam 初值 560dp，渲染后按 PNG 微调：让日历面板标题 + 126 格 + 图例
                // 完整落在 2240×1360 主窗帧的滚动视口内。
                StatsScreen(controller, testActions(), initialScrollDp = CALENDAR_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realSettingsExportChinese() {
        val controller = StoreScreenFixtures.todayController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-settings-export-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = true) {
                // Seam 初值见 SETTINGS_EXPORT_SEAM_DP：把设置页滚到「数据与隐私」
                // 面板，使「导出学习数据（CSV）」主按钮与「导出进度 JSON」次按钮
                // 连同说明文字完整落在滚动视口内（底部状态胶囊不遮挡按钮）。
                SettingsScreen(controller, testActions(), initialScrollDp = SETTINGS_EXPORT_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realLegalIndexChinese() {
        val controller = StoreScreenFixtures.todayController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-legal-index-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                LegalScreen(
                    controller = controller,
                    actions = testActions(),
                    docId = LegalDocs.INDEX,
                    loader = FileLegalTextLoader(legalAssetsDir()),
                )
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realLegalApacheChinese() {
        val controller = StoreScreenFixtures.todayController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-legal-apache-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                LegalScreen(
                    controller = controller,
                    actions = testActions(),
                    docId = LegalDocs.APACHE,
                    loader = FileLegalTextLoader(legalAssetsDir()),
                    // Seam 见 LEGAL_APACHE_SEAM_DP：重排 + 680dp 阅读列后把帧下沿
                    // 停在段落间隙，避免 Apache 末行被滚动视口切成半字（glass P1-2）。
                    initialScrollDp = LEGAL_APACHE_SEAM_DP,
                )
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realImportPreviewChinese() {
        val controller = StoreScreenFixtures.importPreviewController()
        captureStorePng(
            fileName = "real-import-preview-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                // Seam 初值见 IMPORT_PREVIEW_SEAM_DP：0dp 时顶部信息面板完整，但
                // 编码/分隔符覆盖面板的分隔符 chips 底边被 428dp 滚动视口裁切、计数
                // 面板完全在折叠下方；下滚到计数面板与词库名面板完整落框、底边停在
                // 词库名卡下沿的干净边界（固定 SubRoute 标题始终可见）。
                ImportWizardScreen(controller, testActions(), initialScrollDp = IMPORT_PREVIEW_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realMistakesChinese() {
        val controller = StoreScreenFixtures.mistakesController()
        captureStorePng(
            fileName = "real-mistakes-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = true) {
                // Seam 见 MISTAKES_SEAM_DP：0dp 时顶部规则/计数/双按钮面板完整，
                // 但第二行 MistakeRow（need）的底部圆角被 428dp 滚动视口裁切、
                // 第三行（too）在折叠下方；小幅下滚把底边停在 need 卡与 too 卡
                // 之间的空白间隙，保证可见卡片圆角完整（顶部面板仅滚入其卡内边距）。
                MistakesScreen(controller, testActions(), initialScrollDp = MISTAKES_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realOnboardingStep0Chinese() {
        val controller = StoreScreenFixtures.onboardingController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-onboarding-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                // 新固定布局首帧（中间滚动区 scroll=0）：固定顶行 StepDots + 右上语言钮；
                // 中间列是 app 名/新 tagline/2100 卡简介/三个词库卡（默认选中 CET-4，
                // 带陶土对勾与双语简介）；固定底部操作条竖排主「下一步」+ 次「先导入我的词表」，
                // 1120×680dp 首帧主 CTA 完整可见（评审问题 1/4/17）。
                OnboardingScreen(controller, testActions(), initialScrollDp = 0.dp)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realOnboardingStep0English() {
        val controller = StoreScreenFixtures.onboardingController(AppLanguage.EN)
        captureStorePng(
            fileName = "real-onboarding-en.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                // 英文首帧：新英文 tagline / obWelcomeBody / obDeckHint 长句在中间列内
                // 正常换行不截断；固定底栏 Continue（主）+ Import my own list first（次）完整。
                OnboardingScreen(controller, testActions(), initialScrollDp = 0.dp)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realOnboardingReadyChinese() {
        val controller = StoreScreenFixtures.onboardingController(AppLanguage.ZH)
        // 从 step0 经生产 onboardingNext() 连进两次到 step2（ReadyStep 摘要卡）。
        controller.onboardingNext()
        controller.onboardingNext()
        captureStorePng(
            fileName = "real-onboarding-ready-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                // Ready 帧：摘要卡含 当前词库 / 每日上限（labelValue）、新翻面提示、
                // 四档评级完整说明 obReadyBody、新键位提示与离线信任行 obOfflineHelper；
                // 固定底栏为 上一步 + 开始今日学习 等宽 Row。
                OnboardingScreen(controller, testActions(), initialScrollDp = ONBOARDING_READY_SEAM_DP)
            }
        }
    }

    @Test
    @Config(qualifiers = StoreScreenFixtures.MAIN_QUALIFIERS, application = Application::class)
    fun realStudySummaryChinese() {
        val controller = StoreScreenFixtures.summaryController()
        captureStorePng(
            fileName = "real-study-summary-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = false) {
                StudyScreen(controller, testActions())
            }
        }
    }

    private fun captureStorePng(
        fileName: String,
        expectedWidthPx: Int,
        expectedHeightPx: Int,
        content: @Composable () -> Unit,
    ) {
        val dir = File(System.getProperty("store.screens.dir") ?: "build/store-screens")
        dir.mkdirs()
        val out = File(dir, fileName)
        // roborazzi.test.record=true is set by the Gradle Test tasks; without
        // it Roborazzi defaults to task type None and silently no-ops.
        // Timers that gate real UI state (the study card grade-unlock lock) are
        // made deterministic via production seam parameters (gradeReadyLockMs=0,
        // initialScrollDp / initialChartScrollDp), so no looper pumping is needed.
        captureRoboImage(out.absolutePath) { content() }

        assertTrue("screenshot was not written: ${out.absolutePath}", out.exists())
        assertTrue("screenshot too small: ${out.absolutePath} (${out.length()} bytes)", out.length() > 30_000)
        // Read dimensions straight from the PNG IHDR chunk. BitmapFactory.decodeFile
        // trips Robolectric's FileDescriptor interceptor on JDK 21 module access.
        val (width, height) = readPngDimensions(out)
        assertTrue("screenshot has no decodable dimensions: ${out.absolutePath}", width > 0 && height > 0)
        assertTrue(
            "unexpected size for $fileName: ${width}x$height, expected ${expectedWidthPx}x$expectedHeightPx " +
                "(panel dp x xhdpi density 2)",
            width == expectedWidthPx && height == expectedHeightPx,
        )
        println("STORE_SCREEN $fileName ${width}x${height} ${out.length()}B -> ${out.absolutePath}")
    }

    /** Parses the PNG IHDR width/height (big-endian uint32 at bytes 16..23). */
    private fun readPngDimensions(png: File): Pair<Int, Int> {
        DataInputStream(FileInputStream(png)).use { input ->
            val signature = ByteArray(8)
            input.readFully(signature)
            check(signature.contentEquals(
                byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            )) {
                "not a PNG: ${png.absolutePath}"
            }
            input.readInt() // IHDR chunk length
            val type = ByteArray(4)
            input.readFully(type)
            check(type.contentEquals("IHDR".toByteArray())) { "missing IHDR: ${png.absolutePath}" }
            val width = input.readInt()
            val height = input.readInt()
            return width to height
        }
    }

    /**
     * 截图宿主背景（glass 升级点 1 / P1-3）：高色彩复杂度的真实房间照片
     * （test 资源 `/store-backdrop/room.jpg`，1920×1200）经 ContentScale.Crop
     * 铺满面板，让 86% 暖奶白玻璃窗的光边/打光/暖影与半透叠色被看见。
     * 资源缺失或解码异常时回退旧的 WarmBackdropBrush 暖色渐变，保证 CI /
     * 解码异常不会让整组截图测试失败。背景作为最底层子节点，玻璃窗与胶囊叠在其上。
     */
    @Composable
    private fun StoreRoomBackdrop() {
        Box(modifier = Modifier.fillMaxSize()) {
            val bmp = remember {
                runCatching {
                    BitmapFactory.decodeStream(
                        StoreScreenScreenshotTest::class.java.getResourceAsStream("/store-backdrop/room.jpg"),
                    )
                }.getOrNull()
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(WarmBackdropBrush))
            }
        }
    }

    /**
     * Replicates the main `DefaultWindowContainer` content box from
     * [io.github.boulea7.wordspace.WordSpaceApp] / [io.github.boulea7.wordspace.ui.WordSpaceRoot]:
     * full-panel room backdrop (the Spatial material background stand-in), the
     * 24dp outer padding, the white-liquid-glass window surface (GlassWindow
     * 86% warm cream + 1.5dp rim), and the 24dp inner padding around the page.
     * The native leading TabBar is a Spatial navigation host and is not part of
     * the rendered page tree; the bottom status capsule is rendered as the same
     * extracted [StatusCapsuleContent] overlay the Augment host carries.
     */
    @Composable
    private fun MainWindowHost(
        controller: io.github.boulea7.wordspace.state.StudyController,
        showCapsule: Boolean,
        content: @Composable () -> Unit,
    ) {
        WordSpaceTextDensity(controller) {
            Box(
                modifier = Modifier.fillMaxSize(),
            ) {
                StoreRoomBackdrop()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(WordSpaceTokens.WindowPadding)
                        .wsGlassSurface(
                            shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                            fill = WordSpaceTokens.GlassWindow,
                            opaque = false,
                        )
                        .padding(WordSpaceTokens.WindowPadding),
                ) {
                    content()
                }
                if (showCapsule) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    ) {
                        StatusCapsuleContent(controller = controller, onToggleLanguage = { })
                    }
                }
            }
        }
    }

    /** The 520x720dp stats second window already carries its own 12dp margin + glass surface. */
    @Composable
    private fun StatsBoardHost(controller: io.github.boulea7.wordspace.state.StudyController) {
        WordSpaceTextDensity(controller) {
            Box(
                modifier = Modifier.fillMaxSize(),
            ) {
                StoreRoomBackdrop()
                // Scroll the chart column ~56dp so the 7 bars keep their rounded
                // tops/bottoms, the weekday labels and the retention line are all
                // inside the 720dp board's bounded chart viewport.
                StatsBoardContent(
                    controller = controller,
                    onClose = { },
                    initialChartScrollDp = 56.dp,
                )
            }
        }
    }

    private fun testActions(): WordSpaceActions = WordSpaceActions(
        haptic = NoopHaptics,
        cue = NoopCues,
        openStatsBoard = { },
        closeStatsBoard = { },
    )

    /** JVM 截图用法律文本加载器：直接读仓库 assets/legal 副本（不经 Android AssetManager）。 */
    private class FileLegalTextLoader(private val assetsDir: File) : LegalTextLoader {
        override fun load(assetPath: String): String =
            File(assetsDir, assetPath).takeIf { it.exists() }?.readText(Charsets.UTF_8).orEmpty()
    }

    private fun legalAssetsDir(): File =
        LEGAL_ASSETS_CANDIDATES.first { File(it, "legal/apache-2.0.txt").exists() }

    private object NoopHaptics : WsHapticPort {
        override fun commitPinch() = Unit
        override fun confirmSelection() = Unit
        override fun destructiveConfirm() = Unit
    }

    private object NoopCues : WsCuePort {
        override fun playCommitCue() = Unit
        override fun playGradeCue(grade: Grade) = Unit
        override fun playSelectionCue() = Unit
        override fun playClickCue() = Unit
        override fun playCloseCue() = Unit
    }

    companion object {
        // Panel dp sizes from AndroidManifest (MainPlanarWindow 1120x680dp) and
        // WordSpaceApp (StatsBoard 520x720dp), rendered at xhdpi density 2.0.
        private const val MAIN_WIDTH_PX = 1120 * 2
        private const val MAIN_HEIGHT_PX = 680 * 2
        private const val STATS_WIDTH_PX = 520 * 2
        private const val STATS_HEIGHT_PX = 720 * 2

        // Framing seams (dp) for the paired Today frames. The Chinese column's
        // CJK line metrics accumulate ~27.5dp more height above the CTA than the
        // English column, so the two locales need different offsets to land on
        // the same editing boundary (full CTA, estimate clipped).
        private val ZH_TODAY_SEAM_DP = 36.dp
        private val EN_TODAY_SEAM_DP = 20.dp
        // Decks top-story seam (glass P2-5). The P2-5 deckEnableHint line grows the
        // top block; measured PNG geometry shows the span from the first child (导入词表
        // CTA) to the third row title is ~965px while the 428dp scroll viewport is
        // 856px — no positive offset can both keep the CTA's top edge uncut at the top
        // fold and expose the third row title without slicing a card at the bottom
        // fold. The top evidence frame therefore stays at 0dp: the CTA, the import
        // hint and the new enable hint plus the first two rows are all complete, and
        // the fold lands in the clean gap between the CET-6 and 日常高频 rows (the
        // old 0dp blank third-row strip is gone because the added line pushes that
        // row below the fold). The third row's full title/card is framed by
        // DECKS_ALL_ROWS_SEAM_DP in real-decks-zh.png. The named constant keeps the
        // seam explicit and tunable if the top block is compacted later.
        private val DECKS_TOP_SEAM_DP = 0.dp
        // Decks all-rows bottom seam that brings all three bundled rows (title +
        // progress + switch + full card bottom) into the 428dp scroll viewport,
        // with the new deckEnableHint as the first visible line at the top fold.
        // Retuned 75 → 115 after the new deckEnableHint line grew the top block;
        // calibrated from the rendered PNG geometry (~10px clearance at both folds).
        private val DECKS_ALL_ROWS_SEAM_DP = 115.dp
        // Stats calendar seam: scroll the Stats column so the 18-week heatmap
        // panel (title + 126 cells + legend) is fully inside the main frame.
        // 632dp (retuned from 670 after the detail-8 composite QA) places the
        // calendar card's bottom border ~20px above the 428dp scroll fold and
        // keeps the following 未来 7 天到期预测 panel entirely below the fold
        // (at 670 its title top was clipped at the fold and showed as a sliver
        // inside detail-8). Tuned from the rendered PNG geometry.
        private val CALENDAR_SEAM_DP = 632.dp
        // Settings seam: scroll the long settings column so the「数据与隐私」
        // panel（标题 → offlineNote 隐私说明 → settingsImportHint 导入说明 +
        // 「导入词表」次钮 → exportHint 人话导出说明 + CSV 主钮 + JSON 次钮）
        // 完整落在 428dp 滚动视口内：面板顶部圆角与底部圆角（含 12dp 收紧内边距）
        // 都不被视口上下沿裁切；下一张「数据管理」卡（重看引导 / 清空）整体位于
        // 视口下沿之外；底部状态胶囊在滚动视口下方，不压任何按钮。glass P2-14
        // 重排后卡内多一行导入说明，卡高约 418dp；为让整卡落框，该卡 WsPanel
        // 局部用 Space12 内边距、两条新提示用 20sp 行高（见 SettingsScreen），
        // 1116dp 由渲染 PNG 几何标定（卡顶/卡底距 428dp 视口沿各约 5dp）。
        private val SETTINGS_EXPORT_SEAM_DP = 1116.dp
        // Import preview seam: at scroll 0 the detected-info panel plus the
        // encoding/delimiter override panel fill the 428dp viewport and the
        // delimiter chip row's bottom corners are clipped at the fold while the
        // count panel sits below it. 460dp lands the 428dp window inside the gaps
        // around the count panel (共 N 行 / 可导入 / 跳过 / 无效 + duplicate notes)
        // and the deck-name panel, so both cards keep complete rounded corners
        // and the fold falls on empty glass gaps; the SubRoute title/back stay
        // pinned above the scroll column. Tuned from the rendered PNG geometry.
        private val IMPORT_PREVIEW_SEAM_DP = 460.dp
        // Mistakes seam: a small offset that moves the bottom fold from inside the
        // second MistakeRow (need) to the gap between the need and too rows, so
        // every visible card keeps its rounded corners; the pinned 错词本 top bar
        // stays fixed and the rule/count/action panel's text and buttons remain
        // fully inside the viewport. Tuned from the rendered PNG geometry.
        private val MISTAKES_SEAM_DP = 12.dp
        // Onboarding ready seam: the ReadyStep summary card (deck/limit rows + flip
        // hint + the full four-grade obReadyBody paragraph + key hints + offline
        // helper) is taller than the middle scroll viewport between the fixed top
        // row and the fixed bottom action bar. A ~210dp initial offset of the
        // MIDDLE scroll column (the seam no longer moves the fixed top/bottom bars)
        // brings the whole summary card — including the last obOfflineHelper line —
        // inside the viewport with the fold landing below the card. Tuned from the
        // rendered PNG geometry after the fixed-layout onboarding rewrite.
        private val ONBOARDING_READY_SEAM_DP = 210.dp
        // Legal Apache seam (glass P1-2). After LegalTextReflow merges the ~77-col
        // hard wraps and the document Text is capped to a centered 680dp column with
        // 24sp line height, the 0dp first frame already lands the scroll fold in the
        // paragraph gap right after the third complete definition ("Legal Entity"
        // ends with "ownership of such entity."): the fixed SubRoute header, the
        // merged Apache License / Version 2.0 / URL block, the TERMS heading,
        // "1. Definitions." and the complete License / Licensor / Legal Entity
        // paragraphs are all inside the 2240x1360 frame with no half glyph.
        // A 120dp candidate was rendered and rejected: it scrolled the title block
        // off the top and left the "Source" paragraph's first line at the fold.
        // Calibrated from the rendered PNG line geometry (IHDR + pixel row bands).
        private val LEGAL_APACHE_SEAM_DP = 0.dp

        /** 翻页透视帧的确定性进度（0.38 → 68.4°，正面、换面边界之前）。 */
        private const val FLIP_PERSPECTIVE_PROGRESS = 0.38f

        /**
         * 招牌英雄帧进度（0.26 → 外旋 46.8°）：比 0.38/68.4° 的路演钩子帧更缓，
         * 保证透视下 `state`/`steit` 仍清晰可读，同时保留 Y 轴 3D 翻面与卡栈纵深。
         */
        private const val FLIP_HERO_PROGRESS = 0.26f

        /** legal 资产目录多候选（Gradle 工作目录为 app/，兼容仓库根 / IDE 运行）。 */
        private val LEGAL_ASSETS_CANDIDATES: List<File> = listOf(
            File("src/main/assets"),
            File("../app/src/main/assets"),
            File(System.getProperty("user.dir"), "src/main/assets"),
        )

        /** Warm cream room-like backdrop behind the 86% glass (light theme only). */
        private val WarmBackdropBrush: Brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF4EFE4),
                Color(0xFFECE3D1),
                Color(0xFFDFD5C0),
            ),
        )
    }
}
