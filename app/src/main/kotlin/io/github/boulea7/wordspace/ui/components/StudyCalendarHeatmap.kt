package io.github.boulea7.wordspace.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.wordspace.core.AppLanguage
import io.github.boulea7.wordspace.core.HeatCell
import io.github.boulea7.wordspace.core.Stats
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 近 18 周学习日历热力图（18 个周列 × 7 行，周一→周日，共 126 格）。
 *
 * 数据由 [Stats.calendarGrid] 纯函数聚合；本组件只负责渲染：
 * - 顶部月份刻度只在周列首日所属月份相对前一列变化时出标签（首列必出）；
 * - 左侧 18dp 星期列仅标周一/三/五（ZH 一/三/五，EN Mon/Wed/Fri）；
 * - 格色五档：无记录 [WordSpaceTokens.ChartTrack]，1–2 / 3–5 / 6–10 / ≥11
 *   为 [WordSpaceTokens.Clay] 的四档 alpha；今天之后的补位格透明；
 * - 底部图例「少 ■■■■■ 多」。
 *
 * 无障碍沿用 [MiniBarChart] 模式：整图一个 [contentDescription]（由调用方用
 * `a11yCalendarGrid(activeDays, total)` 生成汇总），不给 126 个格子逐个加 semantics。
 *
 * [language] 决定月份/星期/图例内置短文案的语言；调用方传入 `controller.language`，
 * 与应用内语言切换同源（截图测试固定 ZH）。[legendLess]/[legendMore] 由调用方
 * 传入双语文案键，缺省回退到与 [language] 一致的内置字面量。
 */
@Composable
fun StudyCalendarHeatmap(
    weeks: List<List<HeatCell>>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    language: AppLanguage = AppLanguage.ZH,
    legendLess: String = if (language == AppLanguage.EN) "Less" else "少",
    legendMore: String = if (language == AppLanguage.EN) "More" else "多",
) {
    val en = language == AppLanguage.EN
    val monthFormatter = remember(language) {
        DateTimeFormatter.ofPattern(
            if (en) "MMM" else "M月",
            if (en) Locale.US else Locale.CHINA,
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { this.contentDescription = contentDescription },
        verticalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp),
    ) {
        // 月份刻度：首个 18dp 占位与下方星期列同宽、同缝，保证月份小格与周列严格对位。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp),
        ) {
            Spacer(modifier = Modifier.width(WEEKDAY_COLUMN_DP.dp))
            weeks.forEachIndexed { index, week ->
                val mondayKey = week.firstOrNull()?.dayKey
                val label = monthLabel(mondayKey, weeks.getOrNull(index - 1)?.firstOrNull()?.dayKey, monthFormatter)
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        // 7 个行 Row（周一→周日）；每行首格是 18dp 星期标签槽，其余 18 格为周列。
        Column(verticalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp)) {
            for (row in 0 until DAYS_PER_WEEK) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GRID_GAP_DP.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.width(WEEKDAY_COLUMN_DP.dp), contentAlignment = Alignment.Center) {
                        if (row in LABELED_WEEKDAY_ROWS) {
                            Text(
                                text = if (en) EN_WEEKDAY_LABELS[row] else ZH_WEEKDAY_LABELS[row],
                                fontSize = WEEKDAY_LABEL_SIZE.sp,
                                fontWeight = WordSpaceTokens.BodyWeight,
                                color = WordSpaceTokens.TextMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    weeks.forEach { week ->
                        val cell = week[row]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(CELL_CORNER_DP.dp))
                                .background(heatCellColor(cell)),
                        )
                    }
                }
            }
        }

        // 图例：少 + 5 个 12dp 色块（0 档轨道色 + 4 档陶土 alpha）+ 多。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = legendLess,
                fontSize = WordSpaceTokens.MetaSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextMuted,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(LEGEND_SWATCH_GAP_DP.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                legendColors().forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(LEGEND_SWATCH_DP.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color),
                    )
                }
            }
            Text(
                text = legendMore,
                fontSize = WordSpaceTokens.MetaSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextMuted,
            )
        }
    }
}

/** 月份刻度文案：首列或该列首日月份相对前一列变化时显示，否则空串占位。 */
private fun monthLabel(
    mondayKey: String?,
    previousMondayKey: String?,
    formatter: DateTimeFormatter,
): String {
    if (mondayKey == null) return ""
    val monday = LocalDate.parse(mondayKey)
    val previousMonth = previousMondayKey?.let { LocalDate.parse(it).month }
    if (previousMonth != null && previousMonth == monday.month) return ""
    return monday.format(formatter)
}

/** 格子配色：未来补位格透明；0 档轨道色；1..4 档陶土按标定 alpha。 */
private fun heatCellColor(cell: HeatCell): Color {
    if (cell.dayKey == null) return Color.Transparent
    val bucket = Stats.heatBucket(cell.count)
    return when (bucket) {
        0 -> WordSpaceTokens.ChartTrack
        else -> WordSpaceTokens.Clay.copy(alpha = HEAT_BUCKET_ALPHAS[bucket - 1])
    }
}

/** 图例五色：与 [heatCellColor] 的 0..4 档一一对应。 */
private fun legendColors(): List<Color> =
    listOf(WordSpaceTokens.ChartTrack) + HEAT_BUCKET_ALPHAS.map { WordSpaceTokens.Clay.copy(alpha = it) }

private const val DAYS_PER_WEEK = 7
private const val WEEKDAY_COLUMN_DP = 18
private const val GRID_GAP_DP = 3
private const val CELL_CORNER_DP = 4
private const val LEGEND_SWATCH_DP = 12
private const val LEGEND_SWATCH_GAP_DP = 4
private const val WEEKDAY_LABEL_SIZE = 12

/** 仅周一(0)/周三(2)/周五(4) 标星期。 */
private val LABELED_WEEKDAY_ROWS = setOf(0, 2, 4)
private val ZH_WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")
private val EN_WEEKDAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** 四档陶土透明度（与 Stats.heatBucket 的 1–4 档对应；渲染后目视标定）。 */
private val HEAT_BUCKET_ALPHAS = listOf(0.22f, 0.42f, 0.64f, 0.95f)
