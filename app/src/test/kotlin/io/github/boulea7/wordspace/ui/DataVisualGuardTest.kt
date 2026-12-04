package io.github.boulea7.wordspace.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 数据视觉三件套的源码守卫（glass P2-10 / P2-11 / P2-12）：
 * 统计大数字 tabular-nums、MiniBarChart 基线 + 今日陶土柱、热力图 0 档加深。
 *
 * 与 [io.github.boulea7.wordspace.i18n.WordSpaceStringsTest] 一样直接读源码，
 * 防止后续重构悄悄丢掉这些评审项；渲染效果另由 StoreScreenScreenshotTest 的
 * real-stats-board / real-stats-calendar / real-today 帧目视复核。
 */
class DataVisualGuardTest {

    private fun source(relativePath: String): String {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        val file = candidates.first { it.exists() }
        return file.readText(Charsets.UTF_8)
    }

    private val tokens = source("src/main/kotlin/io/github/boulea7/wordspace/tokens/WordSpaceTokens.kt")
    private val heatmap = source("src/main/kotlin/io/github/boulea7/wordspace/ui/components/StudyCalendarHeatmap.kt")
    private val uiKit = source("src/main/kotlin/io/github/boulea7/wordspace/ui/components/UiKit.kt")
    private val today = source("src/main/kotlin/io/github/boulea7/wordspace/ui/TodayScreen.kt")
    private val stats = source("src/main/kotlin/io/github/boulea7/wordspace/ui/StatsScreen.kt")
    private val board = source("src/main/kotlin/io/github/boulea7/wordspace/ui/StatsBoardWindow.kt")

    @Test
    fun heatEmptyTokenIsDeeperWarmGrayAndUsedTwice() {
        // P2-12：0 档空格从 #E6E1D8 加深到 #E2DCD0。
        assertTrue("WordSpaceTokens must declare HeatEmpty = Color(0xFFE2DCD0)",
            tokens.contains("val HeatEmpty") && tokens.contains("Color(0xFFE2DCD0)"))
        // heatCellColor 的 bucket 0 分支与 legendColors 首块都必须改用 HeatEmpty。
        val uses = Regex("WordSpaceTokens\\.HeatEmpty").findAll(heatmap).count()
        assertTrue("StudyCalendarHeatmap must use HeatEmpty in cell color and legend (got $uses)", uses >= 2)
        // 旧的 0 档 ChartTrack 分支不得残留。
        assertTrue(!heatmap.contains("0 -> WordSpaceTokens.ChartTrack"))
        assertTrue(!heatmap.contains("listOf(WordSpaceTokens.ChartTrack)"))
    }

    @Test
    fun miniBarChartHasBaselineAndHighlightIndex() {
        // P2-11：新增 highlightIndex 参数、带 index 的柱色分支与 drawBehind 基线。
        assertTrue("MiniBarChart must declare highlightIndex", uiKit.contains("highlightIndex: Int? = null"))
        assertTrue("MiniBarChart must iterate with index", uiKit.contains("forEachIndexed"))
        assertTrue("highlighted bar must use ClayStrong", uiKit.contains("index == highlightIndex -> WordSpaceTokens.ClayStrong"))
        assertTrue("bar area must draw the Hairline baseline", uiKit.contains("drawBehind") && uiKit.contains("drawLine("))
        assertTrue("baseline must use WordSpaceTokens.Hairline", uiKit.contains("color = WordSpaceTokens.Hairline"))
    }

    @Test
    fun last7DayCallSitesHighlightLastBar() {
        // 近 7 天按旧→今排序，末柱即今天；未来 7 天预测柱不传 highlightIndex。
        assertTrue("StatsScreen last7 chart must highlight lastIndex",
            stats.contains("highlightIndex = snapshot.last7Days.lastIndex"))
        assertTrue("StatsBoardWindow last7 chart must highlight lastIndex",
            board.contains("highlightIndex = snapshot.last7Days.lastIndex"))
        // 预测柱仍用 AccentSurface 且不带高亮。
        val forecastCall = stats.substringAfter("copy.statsForecast7")
        assertTrue("forecast chart keeps AccentSurface", forecastCall.contains("barColor = WordSpaceTokens.AccentSurface"))
    }

    @Test
    fun bigNumbersUseTabularFigures() {
        // P2-10：三个数字调用文件的大数字 Text 都必须带 tnum feature settings。
        assertTrue("TodayScreen CountTile must set fontFeatureSettings tnum",
            today.contains("fontFeatureSettings = \"tnum\""))
        assertTrue("StatsScreen StatTile must set fontFeatureSettings tnum",
            stats.contains("fontFeatureSettings = \"tnum\""))
        assertTrue("StatsBoardWindow BoardNumber/streak must set fontFeatureSettings tnum",
            board.contains("fontFeatureSettings = \"tnum\""))
    }
}
