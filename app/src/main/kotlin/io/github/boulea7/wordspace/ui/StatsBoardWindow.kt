package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.data.AppContainer
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.MiniBarChart
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.StudyCalendarHeatmap
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsProgressBar
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.ui.components.wsFlatCard
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsGlassSurface
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 第二窗口「实时学习看板」（SPEC 5.2，id [AppContainer.STATS_BOARD_WINDOW_ID]）。
 *
 * 与主窗口共享同一个 [StudyController.shared] 与仓库状态：主窗口每评一张卡，
 * 本窗口的今日数字、本轮分布、7 日柱在同一快照状态上即时重组——多窗口协同的可验证演示。
 * 本窗口只读数据 + 关闭自身，不触发写库。
 *
 * 本 composable 是 Spatial `WindowContainer` 的真实宿主入口：它只负责取
 * [LocalSpatialNavigator] 并把关闭动作交给 [StatsBoardContent]。JVM 截图测试
 * 直接渲染 [StatsBoardContent]（同一棵内容树，动作传空 lambda），因此不依赖
 * Spatial navigator CompositionLocal。
 */
@Composable
fun StatsBoardWindowContent(controller: StudyController) {
    val navigator = LocalSpatialNavigator.current
    StatsBoardContent(
        controller = controller,
        onClose = {
            runCatching {
                navigator.closeWindowContainer(AppContainer.STATS_BOARD_WINDOW_ID, AppContainer.STATS_BOARD_WINDOW_ID)
            }
            controller.updateStatsBoardOpen(false)
        },
    )
}

/**
 * 统计看板的纯 Compose 内容（无 Spatial 宿主 / navigator 依赖），即
 * `wordSpaceApp` 中 520×720dp 第二 WindowContainer 内的同一棵树。
 *
 * [initialChartScrollDp] 仅用于 JVM 截图把近 7 日柱图连同星期标签停在
 * 可视区内（生产默认 0，即从标题开始的真实首帧）。
 */
@Composable
internal fun StatsBoardContent(
    controller: StudyController,
    onClose: () -> Unit,
    initialChartScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val snapshot = remember(controller.data) { controller.statsSnapshot() }
    val counts = remember(controller.data) { controller.todayQueueCounts() }
    val todayCount = controller.data.dailyCounters[counts.dayKey]
    // SPEC 5.2 口径：「剩余可学」= 实际队列张数（到期复习 + 到期学习步 + 限额内新词，
    // QueueCounts.queuedTotal），与今日页主 CTA 的 queueTotal / todayResume 同源；
    // 不能用 remainingNew + remainingReview（那是限额剩余额度，评级后会显示 0+200 之类矛盾值）。
    val remaining = counts.queuedTotal.coerceAtLeast(0)
    val dateText = LocalDate.now().format(
        DateTimeFormatter.ofPattern(if (controller.language.code == "en") "MMM d" else "M月d日",
            if (controller.language.code == "en") Locale.US else Locale.CHINA),
    )
    val chartInitialScrollPx = with(LocalDensity.current) { initialChartScrollDp.toPx().toInt() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .wsGlassSurface(
                shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                fill = WordSpaceTokens.GlassWindow,
                opaque = controller.opaqueSurfaces,
            )
            .padding(WordSpaceTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Text(
            text = copy.statsWindowTitle,
            fontSize = WordSpaceTokens.TitleSize,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextPrimary,
        )
        MetaText(text = dateText)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            BoardNumber(copy.statsWindowToday, snapshot.todayGraded.toString(), Modifier.weight(1f))
            BoardNumber(copy.todayNewWords, (todayCount?.new ?: 0).toString(), Modifier.weight(1f))
            BoardNumber(copy.statsWindowRemaining, remaining.toString(), Modifier.weight(1f))
        }

        // 本轮会话进度 + 四评级分布
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
                .background(WordSpaceTokens.GlassSurface)
                .padding(WordSpaceTokens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8),
        ) {
            Text(
                text = copy.statsWindowGrades,
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = FontWeight.SemiBold,
                color = WordSpaceTokens.TextPrimary,
            )
            WsProgressBar(
                fraction = if (controller.totalPlanned > 0) controller.gradedCount.toFloat() / controller.totalPlanned else 0f,
                height = 10.dp,
            )
            MetaText(text = copy.sessionProgress(controller.gradedCount, controller.totalPlanned))
            SessionGradeBar(controller.sessionGradeCounts)
            // 图例列必须与上方分布段同权重、同缝宽（2dp）：四段按 count/total 比例
            // 分配，四列中心才与四段中心重合；旧实现四列等宽 + 8dp 缝，困难列相对
            // 窄琥珀段中心右偏约 30dp。
            val gradeCounts = controller.sessionGradeCounts
            val gradeTotal = gradeCounts.values.sum()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                GradeCount(Grade.AGAIN, copy.gradeAgain, gradeCounts[Grade.AGAIN] ?: 0,
                    Modifier.weight(gradeLegendWeight(gradeCounts, gradeTotal, Grade.AGAIN)))
                GradeCount(Grade.HARD, copy.gradeHard, gradeCounts[Grade.HARD] ?: 0,
                    Modifier.weight(gradeLegendWeight(gradeCounts, gradeTotal, Grade.HARD)))
                GradeCount(Grade.GOOD, copy.gradeGood, gradeCounts[Grade.GOOD] ?: 0,
                    Modifier.weight(gradeLegendWeight(gradeCounts, gradeTotal, Grade.GOOD)))
                GradeCount(Grade.EASY, copy.gradeEasy, gradeCounts[Grade.EASY] ?: 0,
                    Modifier.weight(gradeLegendWeight(gradeCounts, gradeTotal, Grade.EASY)))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = copy.statsWindowStreak,
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = FontWeight.Medium,
                color = WordSpaceTokens.TextSecondary,
            )
            Text(
                text = snapshot.streakDays.toString(),
                fontSize = 34.sp,
                fontWeight = FontWeight.SemiBold,
                color = WordSpaceTokens.AccentSurface,
                // glass P2-10：连续天数大数字等宽，7 与两位数切换不位移。
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(initial = chartInitialScrollPx)),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            Text(
                text = copy.statsLast7,
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = FontWeight.SemiBold,
                color = WordSpaceTokens.TextPrimary,
            )
            MiniBarChart(
                values = snapshot.last7Days.map { it.count },
                labels = snapshot.last7Days.map { day ->
                    copy.weekdayShort[java.time.LocalDate.parse(day.dayKey).dayOfWeek.value - 1]
                },
                contentDescription = copy.a11yChart7(snapshot.last7Days.maxOfOrNull { it.count } ?: 0),
                chartHeight = 96.dp,
                // 末柱=今天（周五），陶土高亮 + 基线锚点（glass P2-11）。
                highlightIndex = snapshot.last7Days.lastIndex,
            )
            val retention = snapshot.retention30.percent
            MetaText(
                text = if (retention != null) "${copy.statsRetention} $retention%" else copy.statsRetentionLowSample,
            )

            // 近 18 周学习日历（与统计页同一组件/同一快照网格）；看板内宽度自适应，
            // 520dp 板内每格约 20–22dp。标题用 BodySize 与看板其余段标题一致。
            Text(
                text = copy.statsCalendarTitle,
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = FontWeight.SemiBold,
                color = WordSpaceTokens.TextPrimary,
            )
            val calendarGrid = snapshot.calendarGrid
            val activeDays = calendarGrid.flatten().count { it.dayKey != null && it.count > 0 }
            val totalGrades = calendarGrid.flatten().sumOf { it.count }
            StudyCalendarHeatmap(
                weeks = calendarGrid,
                contentDescription = copy.a11yCalendarGrid(activeDays, totalGrades),
                language = controller.language,
                legendLess = copy.statsCalendarLegendLess,
                legendMore = copy.statsCalendarLegendMore,
            )
        }

        WsButton(
            text = copy.closeStatsWindow,
            onClick = onClose,
            tone = WsTone.SECONDARY,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BoardNumber(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .wsFlatCard(shape = RoundedCornerShape(WordSpaceTokens.RadiusPanel), hairline = true)
            .padding(vertical = WordSpaceTokens.CardPadding, horizontal = WordSpaceTokens.Space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4),
    ) {
        Text(
            text = value,
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextPrimary,
            // glass P2-10：今日已评 15 / 今日新词 20 / 剩余可学 7 等宽数字。
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Text(
            text = label,
            fontSize = WordSpaceTokens.MetaSize,
            fontWeight = FontWeight.Medium,
            color = WordSpaceTokens.TextSecondary,
        )
    }
}

@Composable
private fun SessionGradeBar(counts: Map<Grade, Int>) {
    val total = counts.values.sum().coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPill)),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Grade.entries.forEach { grade ->
            val count = counts[grade] ?: 0
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .weight(count.toFloat() / total.toFloat())
                        .height(14.dp)
                        .background(boardGradeColor(grade)),
                )
            }
        }
    }
}

@Composable
private fun GradeCount(grade: Grade, label: String, count: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = FontWeight.SemiBold,
            color = boardGradeColor(grade),
        )
        Text(
            text = label,
            fontSize = WordSpaceTokens.MetaSize,
            fontWeight = FontWeight.Medium,
            color = WordSpaceTokens.TextSecondary,
        )
    }
}

/**
 * 图例列权重：有计数的档与 [SessionGradeBar] 完全同比例（count/total），保证列中心
 * 与分布段中心重合；会话尚未评级（total=0）时四档等宽；个别 0 档给最小占位权重，
 * 让「0 + 档名」仍可读（此时分布条本就省略该段，不要求对位）。
 */
private fun gradeLegendWeight(counts: Map<Grade, Int>, total: Int, grade: Grade): Float {
    if (total <= 0) return 1f
    val count = counts[grade] ?: 0
    return if (count > 0) count.toFloat() / total else 0.12f
}

private fun boardGradeColor(grade: Grade): Color = when (grade) {
    Grade.AGAIN -> WordSpaceTokens.DangerInk
    Grade.HARD -> WordSpaceTokens.WarnInk
    Grade.GOOD -> WordSpaceTokens.AccentSurface
    Grade.EASY -> WordSpaceTokens.OkInk
}
