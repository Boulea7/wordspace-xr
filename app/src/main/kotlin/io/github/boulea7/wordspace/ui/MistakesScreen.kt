package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import io.github.boulea7.wordspace.tokens.WordSpaceTokens

@Composable
fun MistakesScreen(controller: StudyController, actions: WordSpaceActions) {
    val copy = controller.copy
    val mistakes = remember(controller.data) { controller.mistakeCards() }
    val dueCount = remember(controller.data) { controller.mistakeDueCount() }

    TabScreenScaffold(
        title = copy.mistakesTitle,
        copy = copy,
        statsOpen = controller.statsBoardOpen,
        onStatsToggle = { actions.toggleStats(controller) },
        onLanguageToggle = { actions.toggleLanguage(controller) },
    ) {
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
                color = WordSpaceTokens.DangerInk,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            ) {
                WsButton(
                    text = copy.mistakesPracticeDue(dueCount),
                    onClick = {
                        actions.haptic.destructiveConfirm()
                        actions.cue.playCommitCue()
                        controller.startMistakeSession(dueOnly = true)
                    },
                    tone = WsTone.DANGER,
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
                    tone = WsTone.PRIMARY,
                    modifier = Modifier.weight(1f),
                    enabled = mistakes.isNotEmpty(),
                )
            }
        }

        if (mistakes.isEmpty()) {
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
        } else {
            if (dueCount == 0) {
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
            mistakes.forEach { card ->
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
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .background(WordSpaceTokens.GlassSurface)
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
                    fontSize = 14.sp,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextMuted,
                )
            }
        }
    }
}
