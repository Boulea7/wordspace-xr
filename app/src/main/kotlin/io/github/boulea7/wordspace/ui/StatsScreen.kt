package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.Computer
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.EmptyState
import io.github.boulea7.wordspace.ui.components.MiniBarChart
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsProgressBar
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import java.time.DayOfWeek

@Composable
fun StatsScreen(controller: StudyController, actions: WordSpaceActions) {
    val copy = controller.copy
    val snapshot = remember(controller.data) { controller.statsSnapshot() }
    val hasData = snapshot.totalReviews > 0 || snapshot.totalStudied > 0

    TabScreenScaffold(
        title = copy.statsTitle,
        copy = copy,
        statsOpen = controller.statsBoardOpen,
        onStatsToggle = { actions.toggleStats(controller) },
        onLanguageToggle = { actions.toggleLanguage(controller) },
    ) {
        WsButton(
            text = if (controller.statsBoardOpen) copy.statsCloseBoard else copy.statsOpenBoard,
            onClick = {
                actions.haptic.confirmSelection()
                if (controller.statsBoardOpen) actions.closeStatsBoard() else actions.openStatsBoard()
            },
            tone = WsTone.PRIMARY,
            leadingIcon = PicoIcons.Outlined.Computer,
            modifier = Modifier.fillMaxWidth(),
        )

        if (!hasData) {
            EmptyState(
                title = copy.statsEmptyTitle,
                body = copy.statsEmptyBody,
                actionText = copy.todayStart,
                onAction = { controller.startTodaySession() },
            )
            return@TabScreenScaffold
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            StatTile(copy.statsStreak, snapshot.streakDays.toString(), Modifier.weight(1f))
            StatTile(copy.statsTotalStudied, snapshot.totalStudied.toString(), Modifier.weight(1f))
            StatTile(copy.statsTotalReviews, snapshot.totalReviews.toString(), Modifier.weight(1f))
            StatTile(
                copy.statsRetention,
                snapshot.retention30.percent?.let { "$it%" } ?: "—",
                Modifier.weight(1f),
                hint = if (snapshot.retention30.percent == null) copy.statsRetentionLowSample else null,
            )
        }
        MetaText(text = copy.statsRetentionHint)

        WsPanel {
            Text(text = copy.statsGradeDistribution, fontSize = WordSpaceTokens.TitleSize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
            GradeDistributionBar(snapshot.gradeDistribution)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            ) {
                GradeLegend(Grade.AGAIN, copy.gradeAgain, snapshot.gradeDistribution[Grade.AGAIN] ?: 0, Modifier.weight(1f))
                GradeLegend(Grade.HARD, copy.gradeHard, snapshot.gradeDistribution[Grade.HARD] ?: 0, Modifier.weight(1f))
                GradeLegend(Grade.GOOD, copy.gradeGood, snapshot.gradeDistribution[Grade.GOOD] ?: 0, Modifier.weight(1f))
                GradeLegend(Grade.EASY, copy.gradeEasy, snapshot.gradeDistribution[Grade.EASY] ?: 0, Modifier.weight(1f))
            }
        }

        WsPanel {
            Text(text = copy.statsLast7, fontSize = WordSpaceTokens.TitleSize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
            MiniBarChart(
                values = snapshot.last7Days.map { it.count },
                labels = snapshot.last7Days.map { day ->
                    val dow = java.time.LocalDate.parse(day.dayKey).dayOfWeek.value // 1=Mon
                    copy.weekdayShort[dow - 1]
                },
                contentDescription = copy.a11yChart7(snapshot.last7Days.maxOfOrNull { it.count } ?: 0),
            )
        }

        WsPanel {
            Text(text = copy.statsForecast7, fontSize = WordSpaceTokens.TitleSize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
            MiniBarChart(
                values = snapshot.forecastNext7Days.map { it.dueCount },
                labels = snapshot.forecastNext7Days.map { day ->
                    copy.weekdayShort[day.date.dayOfWeek.let { dowIndex(it) }]
                },
                contentDescription = copy.statsForecast7,
                barColor = WordSpaceTokens.AccentSurface,
            )
        }

        WsPanel {
            Text(text = copy.statsDeckProgress, fontSize = WordSpaceTokens.TitleSize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
            snapshot.deckProgress.forEach { dp ->
                val deckName = controller.deckById(dp.deckId)?.displayName(controller.language) ?: dp.deckId
                Column(verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = deckName, fontSize = WordSpaceTokens.BodySize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
                        MetaText(text = copy.deckProgressLine(dp.learned, dp.total, dp.due))
                    }
                    WsProgressBar(
                        fraction = if (dp.total > 0) dp.learned.toFloat() / dp.total else 0f,
                        height = 8.dp,
                    )
                }
            }
        }
    }
}

private fun dowIndex(dow: DayOfWeek): Int = dow.value - 1

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier, hint: String? = null) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .background(WordSpaceTokens.GlassSurface)
            .padding(WordSpaceTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4),
    ) {
        Text(text = value, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
        Text(text = label, fontSize = WordSpaceTokens.MetaSize, fontWeight = WordSpaceTokens.BodyWeight, color = WordSpaceTokens.TextSecondary)
        if (hint != null) {
            Text(text = hint, fontSize = WordSpaceTokens.MetaSize, fontWeight = WordSpaceTokens.BodyWeight, color = WordSpaceTokens.TextMuted)
        }
    }
}

@Composable
private fun GradeDistributionBar(distribution: Map<Grade, Int>) {
    val total = distribution.values.sum().coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPill)),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Grade.entries.forEach { grade ->
            val count = distribution[grade] ?: 0
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .weight(count.toFloat() / total.toFloat())
                        .height(18.dp)
                        .background(gradeColor(grade)),
                )
            }
        }
    }
}

@Composable
private fun GradeLegend(grade: Grade, label: String, count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8),
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(gradeColor(grade)),
        )
        Text(
            text = "$label $count",
            fontSize = WordSpaceTokens.MetaSize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
        )
    }
}

private fun gradeColor(grade: Grade): Color = when (grade) {
    Grade.AGAIN -> WordSpaceTokens.DangerInk
    Grade.HARD -> WordSpaceTokens.WarnInk
    Grade.GOOD -> WordSpaceTokens.AccentSurface
    Grade.EASY -> WordSpaceTokens.OkInk
}
