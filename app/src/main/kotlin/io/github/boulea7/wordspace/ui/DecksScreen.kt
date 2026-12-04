package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.VolumeLoud
import com.pico.spatial.ui.design.icons.outlined.FolderPlus
import com.pico.spatial.ui.design.icons.outlined.Search
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.boulea7.wordspace.core.Card
import io.github.boulea7.wordspace.core.CardState
import io.github.boulea7.wordspace.core.Deck
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.core.Stats
import io.github.boulea7.wordspace.state.SubRoute
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.Badge
import io.github.boulea7.wordspace.ui.components.EmptyState
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.SettingSwitchRow
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsIconButton
import io.github.boulea7.wordspace.ui.components.WsIcons
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.ui.components.wsFlatCard
import io.github.boulea7.wordspace.ui.components.wsSwitchColors
import io.github.boulea7.wordspace.ui.components.wsTextFieldColors
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsHitTarget
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DecksScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    initialScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val data = controller.data
    val progress = remember(data) {
        Stats.deckProgress(data.decks, data.cards, controller.nowMs()).associateBy { it.deckId }
    }
    val bundled = data.decks.filter { it.source == io.github.boulea7.wordspace.core.DeckSource.BUNDLED }
    val imported = data.decks.filter { it.source == io.github.boulea7.wordspace.core.DeckSource.IMPORTED }

    TabScreenScaffold(
        title = copy.decksTitle,
        copy = copy,
        statsOpen = controller.statsBoardOpen,
        onStatsToggle = { actions.toggleStats(controller) },
        onLanguageToggle = { actions.toggleLanguage(controller) },
        initialScrollDp = initialScrollDp,
    ) {
        WsButton(
            text = copy.decksImport,
            onClick = {
                actions.haptic.confirmSelection()
                actions.cue.playClickCue()
                controller.openImportWizard(fromOnboarding = false)
            },
            tone = WsTone.PRIMARY,
            leadingIcon = PicoIcons.Outlined.FolderPlus,
            modifier = Modifier.fillMaxWidth(),
        )
        MetaText(text = copy.decksImportHint)
        // glass P2-5 / onboarding 问题 10：显式区分右侧 Switch（参与今日队列、可多选）
        // 与陶土「学习中」徽标（当前聚焦单库），消除两个概念的混淆。
        MetaText(text = copy.deckEnableHint)

        SectionLabel(copy.sectionBundled)
        bundled.forEach { deck ->
            DeckRow(
                deck = deck,
                learned = progress[deck.id]?.learned ?: 0,
                total = progress[deck.id]?.total ?: deck.cardCount,
                due = progress[deck.id]?.due ?: 0,
                enabled = controller.isDeckEnabled(deck.id),
                active = data.settings.activeDeckId == deck.id,
                controller = controller,
                actions = actions,
                onOpen = { controller.openSub(SubRoute.DeckDetail(deck.id)) },
            )
        }

        if (imported.isNotEmpty()) {
            SectionLabel(copy.sectionImported)
            imported.forEach { deck ->
                DeckRow(
                    deck = deck,
                    learned = progress[deck.id]?.learned ?: 0,
                    total = progress[deck.id]?.total ?: deck.cardCount,
                    due = progress[deck.id]?.due ?: 0,
                    enabled = controller.isDeckEnabled(deck.id),
                    active = data.settings.activeDeckId == deck.id,
                    controller = controller,
                    actions = actions,
                    onOpen = { controller.openSub(SubRoute.DeckDetail(deck.id)) },
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = WordSpaceTokens.TitleSize,
        fontWeight = WordSpaceTokens.StrongWeight,
        color = WordSpaceTokens.TextPrimary,
        modifier = Modifier.padding(top = WordSpaceTokens.Space8),
    )
}

@Composable
private fun DeckRow(
    deck: Deck,
    learned: Int,
    total: Int,
    due: Int,
    enabled: Boolean,
    active: Boolean,
    controller: StudyController,
    actions: WordSpaceActions,
    onOpen: () -> Unit,
) {
    val copy = controller.copy
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // P2-9：列表内卡统一发丝边（保留 hover/clickable/semantics/padding 顺序）。
            .wsFlatCard(shape = RoundedCornerShape(WordSpaceTokens.RadiusPanel), hairline = true)
            .spatialHoverEffect()
            .clickable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = deck.displayName(controller.language) }
            .padding(WordSpaceTokens.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8)) {
                Text(
                    text = deck.displayName(controller.language),
                    fontSize = WordSpaceTokens.BodySize,
                    fontWeight = FontWeight.SemiBold,
                    color = WordSpaceTokens.TextPrimary,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (active) Badge(text = copy.activeBadge, tone = WsTone.ACCENT)
            }
            MetaText(text = copy.deckProgressLine(learned, total, due))
        }
        Switch(
            checked = enabled,
            onCheckedChange = { value ->
                actions.haptic.confirmSelection()
                controller.toggleDeckEnabled(deck.id, value)
            },
            modifier = Modifier
                .wsHitTarget()
                .semantics { contentDescription = copy.deckEnable },
            colors = wsSwitchColors(),
        )
    }
}

@Composable
fun DeckDetailScreen(controller: StudyController, actions: WordSpaceActions, deckId: String) {
    val copy = controller.copy
    val deck = controller.deckById(deckId)
    if (deck == null) {
        SubRouteScaffold(title = copy.decksTitle, backLabel = copy.decksBack, onBack = controller::closeSub) {
            MetaText(text = copy.deckDetailEmptySearch)
        }
        return
    }
    val data = controller.data
    val deckCards = remember(data, deckId) { data.cards.filter { it.deckId == deckId } }
    val progress = remember(data, deckId) { Stats.deckProgress(listOf(deck), data.cards, controller.nowMs()).firstOrNull() }
    var query by remember { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val filtered = remember(deckCards, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) deckCards
        else deckCards.filter {
            it.word.lowercase().contains(q) || it.meaningZh.contains(query.trim())
        }
    }
    fun clearQuery() {
        query = ""
        runCatching { searchFocus.requestFocus() }
    }

    // 自定义布局：固定顶部返回行；信息面板与搜索框作为 header item 进入同一个
    // weight(1f) LazyColumn，卡片列表占满剩余视口。此前信息区是无高度上限的
    // verticalScroll 子节点，滚动节点按完整内容高回报尺寸，把 weight(1f) 的
    // LazyColumn 压成不足一行（第二轮评审 ui#2）；单一懒列表后列表视口始终保留
    // 数行高度，且 20,000 行导入词库也只组合可见项（SPEC 14 / 16.1），
    // 不再 take(500) + 不可点「…」。
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.SectionGap),
    ) {
        SubRouteHeader(
            title = deck.displayName(controller.language),
            backLabel = copy.decksBack,
            onBack = controller::closeSub,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            contentPadding = PaddingValues(bottom = WordSpaceTokens.BottomSafeArea - 48.dp),
        ) {
            item(key = "deck-detail-info") {
                WsPanel {
                    Text(
                        text = deck.displayName(controller.language),
                        fontSize = WordSpaceTokens.TitleSize,
                        fontWeight = WordSpaceTokens.StrongWeight,
                        color = WordSpaceTokens.TextPrimary,
                    )
                    if (deck.descZh.isNotBlank() || deck.descEn.isNotBlank()) {
                        MetaText(text = if (controller.language == io.github.boulea7.wordspace.core.AppLanguage.EN) deck.descEn.ifBlank { deck.descZh } else deck.descZh.ifBlank { deck.descEn })
                    }
                    MetaText(text = copy.deckDetailCards(progress?.total ?: deckCards.size))
                    MetaText(text = copy.deckProgressLine(progress?.learned ?: 0, progress?.total ?: deckCards.size, progress?.due ?: 0))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (data.settings.activeDeckId != deck.id) {
                            WsButton(
                                text = copy.useDeck,
                                onClick = {
                                    actions.haptic.confirmSelection()
                                    controller.useDeck(deck.id)
                                },
                                tone = WsTone.PRIMARY,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Badge(text = copy.activeBadge, tone = WsTone.ACCENT, modifier = Modifier.padding(vertical = 8.dp))
                        }
                        WsButton(
                            text = copy.deckDetailReset,
                            onClick = {
                                actions.haptic.destructiveConfirm()
                                controller.requestResetDeck(deck)
                            },
                            tone = WsTone.DANGER,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    SettingSwitchRow(
                        label = copy.deckEnable,
                        checked = controller.isDeckEnabled(deck.id),
                        onCheckedChange = { controller.toggleDeckEnabled(deck.id, it) },
                    )
                }
            }

            item(key = "deck-detail-search") {
                DeckSearchField(
                    query = query,
                    focusRequester = searchFocus,
                    onQueryChange = { query = it },
                    onClear = ::clearQuery,
                    searchPlaceholder = copy.deckDetailSearch,
                    clearLabel = copy.deckDetailClearSearch,
                )
            }

            if (filtered.isEmpty()) {
                // SPEC 14：搜索无结果必须提供「清除搜索词」动作。
                item(key = "deck-detail-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(WordSpaceTokens.WindowPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
                    ) {
                        MetaText(text = copy.deckDetailEmptySearch)
                        WsButton(
                            text = copy.deckDetailClearSearch,
                            onClick = {
                                actions.haptic.confirmSelection()
                                clearQuery()
                            },
                            tone = WsTone.SECONDARY,
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { card ->
                    CardRow(card = card, controller = controller) {
                        controller.openSub(SubRoute.CardDetail(card.id))
                    }
                }
            }
        }
    }
}

/** 词库详情搜索行：搜索图标 + 暖色系 TextField + 有输入时的清除钮（请求回焦点）。 */
@Composable
private fun DeckSearchField(
    query: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    searchPlaceholder: String,
    clearLabel: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8),
    ) {
        Icon(
            imageVector = PicoIcons.Outlined.Search,
            contentDescription = null,
            tint = WordSpaceTokens.TextMuted,
            modifier = Modifier.padding(start = WordSpaceTokens.Space4),
        )
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            colors = wsTextFieldColors(),
            placeholder = {
                Text(
                    text = searchPlaceholder,
                    fontSize = WordSpaceTokens.BodySize,
                    color = WordSpaceTokens.TextMuted,
                )
            },
            singleLine = true,
        )
        if (query.isNotEmpty()) {
            WsIconButton(
                icon = WsIcons.Close,
                contentDescription = clearLabel,
                onClick = onClear,
                tone = WsTone.SECONDARY,
                iconSize = 22,
            )
        }
    }
}

@Composable
private fun CardRow(card: Card, controller: StudyController, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .background(WordSpaceTokens.GlassSurface)
            .spatialHoverEffect()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${card.word} ${card.meaningZh}" }
            .padding(WordSpaceTokens.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = card.word,
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = FontWeight.SemiBold,
                color = WordSpaceTokens.TextPrimary,
            )
            Text(
                text = listOf(card.ipa.takeIf { it.isNotBlank() }, card.meaningZh).filterNotNull().joinToString(" · "),
                fontSize = WordSpaceTokens.MetaSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextSecondary,
            )
        }
        if (card.inMistakeBook) Badge(text = controller.copy.mistakesTitle, tone = WsTone.DANGER)
    }
}

@Composable
fun CardDetailScreen(controller: StudyController, actions: WordSpaceActions, cardId: String) {
    val copy = controller.copy
    val card = controller.cardById(cardId)
    SubRouteScaffold(title = copy.cardDetailTitle, backLabel = copy.decksBack, onBack = controller::closeSub) {
        if (card == null) {
            MetaText(text = copy.deckDetailEmptySearch)
            return@SubRouteScaffold
        }
        val deckName = controller.deckById(card.deckId)?.displayName(controller.language).orEmpty()
        val logs = remember(cardId, controller.data) { controller.recentLogs(cardId, 10) }
        WsPanel {
            Text(text = deckName, fontSize = WordSpaceTokens.MetaSize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextMuted)
            Text(text = card.word, fontSize = WordSpaceTokens.DisplaySize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
            if (card.ipa.isNotBlank()) {
                Text(text = copy.ipaFormat(card.ipa), fontSize = 22.sp, fontWeight = WordSpaceTokens.BodyWeight, color = WordSpaceTokens.TextSecondary)
            }
            Text(text = card.meaningZh, fontSize = WordSpaceTokens.HeroMeaningSize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
            if (!card.exampleEn.isNullOrBlank()) {
                Text(text = card.exampleEn, fontSize = WordSpaceTokens.CardWordSize, fontWeight = WordSpaceTokens.BodyWeight, color = WordSpaceTokens.TextPrimary)
                card.exampleZh?.takeIf { it.isNotBlank() }?.let {
                    Text(text = it, fontSize = WordSpaceTokens.BodySize, fontWeight = WordSpaceTokens.BodyWeight, color = WordSpaceTokens.TextSecondary)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin)) {
                WsButton(text = copy.speakWord, onClick = { controller.speakCardWord(card) }, tone = WsTone.SECONDARY, leadingIcon = PicoIcons.Filled.VolumeLoud)
                if (!card.exampleEn.isNullOrBlank()) {
                    WsButton(text = copy.speakExample, onClick = { controller.speakCardExample(card) }, tone = WsTone.SECONDARY, leadingIcon = PicoIcons.Filled.VolumeLoud)
                }
            }
        }

        WsPanel {
            DetailRow(copy.cardDetailState, stateLabel(card.state, copy))
            DetailRow(copy.cardDetailEf, card.ef.toString())
            DetailRow(copy.cardDetailInterval, intervalLabel(card, copy))
            DetailRow(copy.cardDetailDue, card.dueEpochMs.takeIf { it > 0L }?.let { formatTime(it) } ?: "—")
            DetailRow(copy.cardDetailLapses, card.lapses.toString())
            DetailRow(
                copy.cardDetailMistake,
                if (card.inMistakeBook) copy.cardDetailInBook else copy.cardDetailNotInBook,
            )
            WsButton(
                text = copy.cardDetailResetCard,
                onClick = {
                    actions.haptic.destructiveConfirm()
                    controller.resetCardProgress(card.id)
                },
                tone = WsTone.DANGER,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        WsPanel {
            Text(text = copy.cardDetailRecentLogs, fontSize = WordSpaceTokens.TitleSize, fontWeight = FontWeight.SemiBold, color = WordSpaceTokens.TextPrimary)
            if (logs.isEmpty()) {
                MetaText(text = copy.cardDetailNoLogs)
            } else {
                logs.forEach { log ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = gradeLabel(log.grade, copy), fontSize = WordSpaceTokens.BodySize, fontWeight = FontWeight.SemiBold, color = gradeColor(log.grade))
                        MetaText(text = formatTime(log.gradedAtEpochMs))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        MetaText(text = label)
        Text(
            text = value,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
    }
}

private fun stateLabel(state: CardState, copy: io.github.boulea7.wordspace.i18n.WordSpaceCopy): String = when (state) {
    CardState.NEW -> copy.stateNew
    CardState.LEARNING -> copy.stateLearning
    CardState.REVIEW -> copy.stateReview
    CardState.RELEARNING -> copy.stateRelearning
}

private fun gradeLabel(grade: Grade, copy: io.github.boulea7.wordspace.i18n.WordSpaceCopy): String = when (grade) {
    Grade.AGAIN -> copy.gradeAgain
    Grade.HARD -> copy.gradeHard
    Grade.GOOD -> copy.gradeGood
    Grade.EASY -> copy.gradeEasy
}

private fun gradeColor(grade: Grade): androidx.compose.ui.graphics.Color = when (grade) {
    Grade.AGAIN -> WordSpaceTokens.DangerInk
    Grade.HARD -> WordSpaceTokens.WarnInk
    Grade.GOOD -> WordSpaceTokens.AccentSurface
    Grade.EASY -> WordSpaceTokens.OkInk
}

private fun intervalLabel(card: Card, copy: io.github.boulea7.wordspace.i18n.WordSpaceCopy): String = when (card.state) {
    CardState.NEW -> "—"
    CardState.LEARNING, CardState.RELEARNING ->
        copy.intervalMinShort(if (card.stepIndex >= 1) 10 else 1)
    CardState.REVIEW -> copy.intervalDayShort(card.intervalDays.toInt().coerceAtLeast(1))
}

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private fun formatTime(epochMs: Long): String =
    timeFormatter.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
