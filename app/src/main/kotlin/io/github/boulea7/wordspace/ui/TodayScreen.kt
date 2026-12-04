package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.Book
import com.pico.spatial.ui.design.icons.outlined.Computer
import com.pico.spatial.ui.design.icons.outlined.FolderPlus
import com.pico.spatial.ui.design.icons.outlined.List
import com.pico.spatial.ui.design.icons.outlined.Plus
import io.github.boulea7.wordspace.core.DailyCount
import io.github.boulea7.wordspace.core.Mistakes
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsIconButton
import io.github.boulea7.wordspace.ui.components.WsIcons
import io.github.boulea7.wordspace.ui.components.WsProgressBar
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.ui.components.wsFlatCard
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsHitTarget
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    /**
     * 页面滚动列的初始滚动偏移（dp）。生产调用一律取默认 0（从日期开始的真实首帧）；
     * JVM 截图用它把长页面停在完整主 CTA / 计数卡的取景位置，与
     * [TabScreenScaffold] 的 initialScrollDp 同一机制。
     */
    initialScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val data = controller.data
    val counts = remember(data) { controller.todayQueueCounts() }
    val snapshot = remember(data) { controller.statsSnapshot() }
    val mistakeTotal = remember(data) { Mistakes.count(data.cards) }
    val mistakeDue = remember(data) { controller.mistakeDueCount() }
    val todayCount: DailyCount = data.dailyCounters[counts.dayKey] ?: DailyCount()

    var showRecovery by remember(controller.recoveryMessage) {
        mutableStateOf(controller.recoveryMessage != null)
    }

    val enabledDeckIds = controller.enabledDeckIds()
    val noDecksEnabled = enabledDeckIds.isEmpty()
    val activeDeckName = enabledDeckIds
        .mapNotNull { id -> data.decks.firstOrNull { it.id == id }?.displayName(controller.language) }
        .takeIf { it.isNotEmpty() }
        ?.joinToString(if (controller.language.name == "EN") ", " else "、")
        ?: copy.todayAllDecks
    val nextDueLabel = remember(data) { controller.nextDueRelativeLabel() }

    val queueTotal = counts.queuedTotal
    val progressFraction = (todayCount.new + todayCount.review).toFloat() /
        (counts.dailyNewLimit + counts.dailyReviewLimit).coerceAtLeast(1)
    val estimateMinutes = (queueTotal * 0.35f).roundToInt().coerceAtLeast(if (queueTotal > 0) 1 else 0)
    val dateText = remember(controller.language) {
        val pattern = if (controller.language.name == "EN") "EEEE, MMM d" else "M月d日 EEEE"
        LocalDate.now().format(DateTimeFormatter.ofPattern(pattern, if (controller.language.name == "EN") Locale.US else Locale.CHINA))
    }

    TabScreenScaffold(
        title = copy.todayTitle,
        copy = copy,
        statsOpen = controller.statsBoardOpen,
        onStatsToggle = { actions.toggleStats(controller) },
        onLanguageToggle = { actions.toggleLanguage(controller) },
        initialScrollDp = initialScrollDp,
    ) {
        Text(
            text = dateText,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextMuted,
        )

        if (showRecovery && controller.recoveryMessage != null) {
            RecoveryBanner(
                message = controller.recoveryBannerText ?: controller.recoveryMessage!!,
                closeLabel = copy.close,
                reimportLabel = if (controller.isRecoveryReset) copy.recoveryReimport else null,
                onDismiss = { showRecovery = false },
                onReimport = if (controller.isRecoveryReset) {
                    {
                        actions.haptic.confirmSelection()
                        actions.cue.playClickCue()
                        controller.openImportWizard(fromOnboarding = false)
                    }
                } else null,
            )
        }

        // 连续天数
        WsPanel {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4)) {
                    Text(
                        text = if (snapshot.streakDays > 0) copy.todayStreak(snapshot.streakDays) else copy.todayStreakZero,
                        fontSize = WordSpaceTokens.TitleSize,
                        fontWeight = WordSpaceTokens.StrongWeight,
                        color = WordSpaceTokens.TextPrimary,
                    )
                    MetaText(text = copy.todayActiveDeck + " · " + activeDeckName)
                }
                Text(
                    text = snapshot.streakDays.toString(),
                    fontSize = 44.sp,
                    fontWeight = WordSpaceTokens.StrongWeight,
                    color = WordSpaceTokens.AccentSurface,
                )
            }
            WsProgressBar(fraction = progressFraction)
            MetaText(text = copy.todayCaps(todayCount.new, counts.dailyNewLimit, todayCount.review, counts.dailyReviewLimit))
        }

        // 三类计数
        // IntrinsicSize.Min + CountTile.fillMaxHeight：第三砖带红色「到期 n」hint 时
        // 三砖仍等高、底边对齐（否则 wrap 内容的第三砖高出约 26dp，节奏错位）。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            CountTile(
                value = counts.reviewDueTotal + counts.learningDueTotal,
                label = copy.todayDueReview,
                modifier = Modifier.weight(1f),
            )
            CountTile(
                value = counts.newQueued,
                label = copy.todayNewWords,
                modifier = Modifier.weight(1f),
            )
            CountTile(
                value = mistakeTotal,
                label = copy.todayMistakeCards,
                modifier = Modifier.weight(1f),
                hint = if (mistakeDue > 0) copy.todayDueHint(mistakeDue) else null,
            )
        }

        if (noDecksEnabled) {
            // 空态：没有启用的词库 → 引导去词库页启用或直接导入。
            WsPanel {
                Text(
                    text = copy.todayNoDecksTitle,
                    fontSize = WordSpaceTokens.TitleSize,
                    fontWeight = WordSpaceTokens.StrongWeight,
                    color = WordSpaceTokens.TextPrimary,
                )
                MetaText(text = copy.todayNoDecksBody)
                WsButton(
                    text = copy.todayChooseDecks,
                    onClick = { controller.selectRoute(io.github.boulea7.wordspace.state.WSRoute.DECKS) },
                    tone = WsTone.PRIMARY,
                    leadingIcon = PicoIcons.Outlined.Book,
                    modifier = Modifier.fillMaxWidth(),
                )
                WsButton(
                    text = copy.decksImport,
                    onClick = {
                        actions.haptic.confirmSelection()
                        actions.cue.playClickCue()
                        controller.openImportWizard(fromOnboarding = false)
                    },
                    tone = WsTone.SECONDARY,
                    leadingIcon = PicoIcons.Outlined.FolderPlus,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (queueTotal > 0) {
            // 主 CTA：每屏唯一 prominent 大按钮
            Button(
                onClick = {
                    actions.haptic.commitPinch()
                    actions.cue.playCommitCue()
                    controller.startTodaySession()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .wsHitTarget(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WordSpaceTokens.AccentSurface,
                    contentColor = WordSpaceTokens.AccentInk,
                ),
                shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
            ) {
                Text(
                    text = if (todayCount.new + todayCount.review > 0) copy.todayResume(queueTotal) else copy.todayStart,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            MetaText(
                text = copy.todayEstimate(estimateMinutes),
                modifier = Modifier.fillMaxWidth(),
                color = WordSpaceTokens.TextMuted,
            )
        } else {
            // 完成态：无到期卡 → 显示下一张到期时间 + 「学新词」主动作 + 错词入口。
            WsPanel {
                Text(
                    text = copy.todayAllDoneTitle,
                    fontSize = WordSpaceTokens.TitleSize,
                    fontWeight = WordSpaceTokens.StrongWeight,
                    color = WordSpaceTokens.TextPrimary,
                )
                MetaText(text = copy.todayAllDoneBody)
                if (nextDueLabel != null) {
                    Text(
                        text = copy.todayNextDue(nextDueLabel),
                        fontSize = WordSpaceTokens.BodySize,
                        fontWeight = WordSpaceTokens.StrongWeight,
                        color = WordSpaceTokens.AccentSurface,
                    )
                }
                WsButton(
                    text = copy.todayLearnNew,
                    onClick = {
                        actions.haptic.commitPinch()
                        actions.cue.playCommitCue()
                        controller.startNewWordsSession()
                    },
                    tone = WsTone.PRIMARY,
                    leadingIcon = PicoIcons.Outlined.Plus,
                    modifier = Modifier.fillMaxWidth(),
                )
                WsButton(
                    text = copy.todayAllDoneMistakes,
                    onClick = { controller.selectRoute(io.github.boulea7.wordspace.state.WSRoute.MISTAKES) },
                    tone = WsTone.SECONDARY,
                    leadingIcon = PicoIcons.Outlined.List,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 错词练习 + 统计窗入口
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            WsButton(
                text = copy.todayPracticeMistakes(mistakeTotal),
                onClick = {
                    actions.haptic.confirmSelection()
                    actions.cue.playSelectionCue()
                    controller.startMistakeSession(dueOnly = false)
                },
                tone = WsTone.SECONDARY,
                leadingIcon = PicoIcons.Outlined.Book,
                modifier = Modifier.weight(1f),
                enabled = mistakeTotal > 0,
            )
            WsButton(
                text = copy.todayOpenStats,
                onClick = { actions.openStatsBoard() },
                tone = WsTone.SECONDARY,
                leadingIcon = PicoIcons.Outlined.Computer,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CountTile(value: Int, label: String, modifier: Modifier = Modifier, hint: String? = null) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            // P2-9：内卡统一 wsFlatCard + 1dp Hairline 发丝边（窗面才用渐变反光环）。
            .wsFlatCard(shape = RoundedCornerShape(WordSpaceTokens.RadiusPanel), hairline = true)
            .padding(WordSpaceTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value.toString(),
            fontSize = 34.sp,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
            // glass P2-10：49/8/3 计数大数字启用等宽数字，数值变化时不位移。
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        Text(
            text = label,
            fontSize = WordSpaceTokens.MetaSize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
        )
        if (hint != null) {
            Text(
                text = hint,
                fontSize = WordSpaceTokens.MetaSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.DangerInk,
            )
        }
    }
}

/**
 * 数据恢复警告条（SPEC 14）：WarnSurface 暖底 + WarnInk 文案；关闭动作为有可见边界的
 * 中性玻璃 X 图标钮（不再用与条同色融合的 WsTone.WARN 文字钮）；数据重置变体额外提供
 * 深松墨 PRIMARY「重新导入词表」主动作。
 */
@Composable
private fun RecoveryBanner(
    message: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    reimportLabel: String? = null,
    onReimport: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .background(WordSpaceTokens.WarnSurface)
            .padding(WordSpaceTokens.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Text(
            text = message,
            modifier = Modifier.weight(1f),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.WarnInk,
        )
        if (onReimport != null && reimportLabel != null) {
            WsButton(
                text = reimportLabel,
                onClick = onReimport,
                tone = WsTone.PRIMARY,
                leadingIcon = PicoIcons.Outlined.FolderPlus,
            )
        }
        WsIconButton(
            icon = WsIcons.Close,
            contentDescription = closeLabel,
            onClick = onDismiss,
            tone = WsTone.SECONDARY,
            iconSize = 22,
        )
    }
}
