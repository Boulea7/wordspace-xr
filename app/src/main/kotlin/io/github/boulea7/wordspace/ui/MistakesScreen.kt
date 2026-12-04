package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.List
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.boulea7.wordspace.state.SubRoute
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.EmptyState
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.ui.components.wsFlatCard
import io.github.boulea7.wordspace.tokens.WordSpaceTokens

@Composable
fun MistakesScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    /**
     * 仅 JVM 截图测试使用的初始滚动偏移（dp）；生产调用一律取默认 0。
     * 截图 seam（MISTAKES_SEAM_DP=12）映射为 LazyColumn 的
     * `initialFirstVisibleItemScrollOffset`（首项索引恒为 0），
     * 与旧 TabScreenScaffold 内 verticalScroll 的初始像素偏移等价。
     */
    initialScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val mistakes = remember(controller.data) { controller.mistakeCards() }
    val dueCount = remember(controller.data) { controller.mistakeDueCount() }
    val initialScrollPx = with(LocalDensity.current) { initialScrollDp.toPx().toInt() }

    // SPEC 16.1：错词本长期可累积数百卡，列表改用 LazyColumn + key 按需组合，
    // 不再把全量 MistakeRow 放进 TabScreenScaffold 的 verticalScroll Column
    // （LazyColumn 不能嵌套在 verticalScroll 里）。骨架与 TabScreenScaffold 同构：
    // 同一个 WsTopBar + weight(1f) 滚动区 + 相同的底部避让 Spacer。
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.SectionGap),
    ) {
        WsTopBar(
            title = copy.mistakesTitle,
            copy = copy,
            statsOpen = controller.statsBoardOpen,
            onStatsToggle = { actions.toggleStats(controller) },
            onLanguageToggle = { actions.toggleLanguage(controller) },
        )
        LazyColumn(
            state = rememberLazyListState(
                initialFirstVisibleItemIndex = 0,
                initialFirstVisibleItemScrollOffset = initialScrollPx,
            ),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            // 规则 / 计数 / 双按钮面板作为固定 header item（截图 seam 的首项）。
            item {
                WsPanel {
                    Text(
                        text = copy.mistakesRule,
                        fontSize = WordSpaceTokens.BodySize,
                        fontWeight = WordSpaceTokens.BodyWeight,
                        color = WordSpaceTokens.TextSecondary,
                    )
                    Text(
                        text = copy.mistakesCount(mistakes.size),
                        fontSize = WordSpaceTokens.TitleSize,
                        fontWeight = WordSpaceTokens.StrongWeight,
                        // 零错词是正向状态，用 OkInk；有错词时用主墨（关键计数不用 DangerInk 制造误报）。
                        color = if (mistakes.isEmpty()) WordSpaceTokens.OkInk else WordSpaceTokens.TextPrimary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
                    ) {
                        // 推荐主路径「练习到期错词」：唯一 PRIMARY 主行动 + 普通确认触觉；
                        // 开始练习不是破坏操作，不使用 DANGER 红面与 destructiveConfirm 强脉冲
                        // （后者只保留给清空数据 / 重置进度等真正破坏性提交）。
                        WsButton(
                            text = copy.mistakesPracticeDue(dueCount),
                            onClick = {
                                actions.haptic.confirmSelection()
                                actions.cue.playCommitCue()
                                controller.startMistakeSession(dueOnly = true)
                            },
                            tone = WsTone.PRIMARY,
                            modifier = Modifier.weight(1f),
                            enabled = dueCount > 0,
                        )
                        WsButton(
                            text = copy.mistakesPracticeAll(mistakes.size),
                            onClick = {
                                actions.haptic.confirmSelection()
                                actions.cue.playSelectionCue()
                                controller.startMistakeSession(dueOnly = false)
                            },
                            tone = WsTone.SECONDARY,
                            modifier = Modifier.weight(1f),
                            enabled = mistakes.isNotEmpty(),
                        )
                    }
                }
            }

            if (mistakes.isEmpty()) {
                item {
                    EmptyState(
                        title = copy.mistakesEmptyTitle,
                        body = copy.mistakesEmptyBody,
                        actionText = copy.todayStart,
                        onAction = {
                            actions.haptic.commitPinch()
                            controller.startTodaySession()
                        },
                        icon = PicoIcons.Outlined.List,
                    )
                }
            } else {
                if (dueCount == 0) {
                    item {
                        WsPanel {
                            Text(
                                text = copy.mistakesDueEmptyTitle,
                                fontSize = WordSpaceTokens.BodySize,
                                fontWeight = WordSpaceTokens.StrongWeight,
                                color = WordSpaceTokens.TextPrimary,
                            )
                            MetaText(text = copy.mistakesDueEmptyBody)
                        }
                    }
                }
                items(mistakes, key = { it.id }) { card ->
                    MistakeRow(
                        word = card.word,
                        ipa = card.ipa,
                        meaning = card.meaningZh,
                        deckName = controller.deckById(card.deckId)?.displayName(controller.language).orEmpty(),
                        onOpen = { controller.openSub(SubRoute.CardDetail(card.id)) },
                    )
                }
            }
        }
        Spacer(Modifier.height(WordSpaceTokens.BottomSafeArea - 48.dp))
    }
}

@Composable
private fun MistakeRow(
    word: String,
    ipa: String,
    meaning: String,
    deckName: String,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // P2-9：错词行统一 wsFlatCard + Hairline 发丝边。
            .wsFlatCard(shape = RoundedCornerShape(WordSpaceTokens.RadiusPanel), hairline = true)
            .spatialHoverEffect()
            .clickable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = "$word $meaning" }
            .padding(WordSpaceTokens.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = word,
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = FontWeight.SemiBold,
                color = WordSpaceTokens.TextPrimary,
            )
            Text(
                text = listOf(ipa.takeIf { it.isNotBlank() }, meaning).filterNotNull().joinToString(" · "),
                fontSize = WordSpaceTokens.MetaSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextSecondary,
            )
            if (deckName.isNotBlank()) {
                Text(
                    text = deckName,
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextMuted,
                )
            }
        }
    }
}
