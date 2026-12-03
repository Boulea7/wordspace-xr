package io.github.boulea7.wordspace.screenshot

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.wordspace.WordSpaceTextDensity
import io.github.boulea7.wordspace.core.AppLanguage
import io.github.boulea7.wordspace.ui.DecksScreen
import io.github.boulea7.wordspace.ui.StatsBoardContent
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
 *                                   caps, due tiles, resume CTA, status capsule)
 *   real-today-en.png               Same Today page in English locale
 *   real-decks-zh.png               Decks/library page with the three bundled
 *                                   ECDICT decks and real progress counts
 *   real-study-card-front-zh.png    Study session card front (real CET-4 seed
 *                                   card "state", IPA + deck chip + flip hint)
 *   real-study-card-back-zh.png     Same card flipped to the answer with the
 *                                   four grade buttons and interval previews
 *   real-stats-board-zh.png         Second 520x720dp stats board window with
 *                                   live session grade distribution + 7-day chart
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
    fun realTodayChinese() {
        val controller = StoreScreenFixtures.todayController(AppLanguage.ZH)
        captureStorePng(
            fileName = "real-today-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            MainWindowHost(controller, showCapsule = true) {
                // Scroll 36dp so the 88dp primary CTA keeps its full rounded
                // bottom corners inside the bounded scroll viewport (at offset 0
                // the long Today column clips the CTA's lower edge).
                TodayScreen(controller, testActions(), initialScrollDp = 36.dp)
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
                // Scroll 36dp so the 88dp primary CTA keeps its full rounded
                // bottom corners inside the bounded scroll viewport (at offset 0
                // the long Today column clips the CTA's lower edge).
                TodayScreen(controller, testActions(), initialScrollDp = 36.dp)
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
                // Scroll the real Decks column by 75dp so all three bundled deck
                // rows (with progress + enable switches) are inside the 680dp panel.
                DecksScreen(controller, testActions(), initialScrollDp = 75.dp)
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
     * Replicates the main `DefaultWindowContainer` content box from
     * [io.github.boulea7.wordspace.WordSpaceApp] / [io.github.boulea7.wordspace.ui.WordSpaceRoot]:
     * full-panel warm backdrop (the Spatial material background stand-in), the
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
                modifier = Modifier
                    .fillMaxSize()
                    .background(WarmBackdropBrush),
            ) {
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
                modifier = Modifier
                    .fillMaxSize()
                    .background(WarmBackdropBrush),
            ) {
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

    private object NoopHaptics : WsHapticPort {
        override fun commitPinch() = Unit
        override fun confirmSelection() = Unit
        override fun destructiveConfirm() = Unit
    }

    private object NoopCues : WsCuePort {
        override fun playCommitCue() = Unit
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
