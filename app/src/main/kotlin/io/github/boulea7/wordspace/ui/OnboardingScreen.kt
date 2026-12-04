package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.Check
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.boulea7.wordspace.core.Settings
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import kotlin.math.roundToInt

@Composable
fun OnboardingScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    /**
     * 仅 JVM 截图测试使用的初始滚动偏移（dp）；生产调用一律取默认 0，
     * 与各页面的截图 seam 同一约定，不改变任何生产布局。
     */
    initialScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val step = controller.onboardingStep
    val decks = controller.data.decks
    val initialScrollPx = with(LocalDensity.current) { initialScrollDp.toPx().toInt() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState(initial = initialScrollPx))
            .padding(horizontal = WordSpaceTokens.Space40, vertical = WordSpaceTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.SectionGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StepDots(step, copy)
            WsButton(
                text = copy.otherLanguageName,
                onClick = { actions.toggleLanguage(controller) },
                tone = WsTone.SECONDARY,
            )
        }

        Text(
            text = copy.appName,
            fontSize = WordSpaceTokens.DisplaySize,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextPrimary,
        )
        Text(
            text = copy.tagline,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
            textAlign = TextAlign.Center,
        )

        when (step) {
            0 -> DeckStep(controller, actions, decks)
            1 -> CountStep(controller, actions)
            else -> ReadyStep(controller, actions)
        }
    }
}

@Composable
private fun StepDots(current: Int, copy: io.github.boulea7.wordspace.i18n.WordSpaceCopy) {
    val labels = listOf(copy.obStepDeck, copy.obStepCount, copy.obStepReady)
    Row(horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8), verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { index, label ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8)) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        // glass v1 步骤语言：已完成 = 暖墨实点，当前 = 陶土强调点，未到 = 暖灰发丝。
                        .background(
                            when {
                                index < current -> WordSpaceTokens.AccentSurface
                                index == current -> WordSpaceTokens.Clay
                                else -> WordSpaceTokens.HairlineStrong
                            },
                        ),
                )
                if (index == current) {
                    Text(
                        text = label,
                        fontSize = WordSpaceTokens.MetaSize,
                        fontWeight = FontWeight.SemiBold,
                        color = WordSpaceTokens.TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckStep(
    controller: StudyController,
    actions: WordSpaceActions,
    decks: List<io.github.boulea7.wordspace.core.Deck>,
) {
    val copy = controller.copy
    Text(
        text = copy.obStepDeck,
        fontSize = WordSpaceTokens.TitleSize,
        fontWeight = FontWeight.SemiBold,
        color = WordSpaceTokens.TextPrimary,
    )
    Text(
        text = copy.obWelcomeBody,
        fontSize = WordSpaceTokens.BodySize,
        fontWeight = WordSpaceTokens.BodyWeight,
        color = WordSpaceTokens.TextSecondary,
        textAlign = TextAlign.Center,
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        val opaque = controller.opaqueSurfaces
        decks.forEach { deck ->
            val selected = controller.onboardingDeckId == deck.id
            val shape = RoundedCornerShape(WordSpaceTokens.RadiusPanel)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (selected) WordSpaceTokens.GlassElevated else WordSpaceTokens.GlassSurface)
                    // SPEC 13.4：禁止 2dp 实色深描边。选中态用 1.5dp EdgeLight 渐变反光边 +
                    // Accent 填充对勾徽标；常态不画深色边；减少透明度降级为 1dp RimHairline。
                    .then(
                        when {
                            opaque -> Modifier.border(1.dp, WordSpaceTokens.RimHairline, shape)
                            selected -> Modifier.border(1.5.dp, WordSpaceTokens.EdgeLight, shape)
                            else -> Modifier
                        },
                    )
                    .spatialHoverEffect()
                    .clickable(role = Role.Button) {
                        actions.haptic.confirmSelection()
                        controller.selectOnboardingDeck(deck.id)
                    }
                    .padding(WordSpaceTokens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8)) {
                    Text(
                        text = deck.displayName(controller.language),
                        modifier = Modifier.weight(1f),
                        fontSize = WordSpaceTokens.BodySize,
                        fontWeight = FontWeight.SemiBold,
                        color = WordSpaceTokens.TextPrimary,
                    )
                    if (selected) {
                        // SPEC 6 屏 1：陶土实心圆底（glass v1 关键状态强调）+ ClayInk 对勾徽标。
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(WordSpaceTokens.Clay),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = PicoIcons.Outlined.Check,
                                contentDescription = null,
                                tint = WordSpaceTokens.ClayInk,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                MetaText(
                    text = copy.deckDetailCards(deck.cardCount) + " · " +
                        if (deck.source == io.github.boulea7.wordspace.core.DeckSource.BUNDLED) copy.sectionBundled else copy.sectionImported,
                )
            }
        }
    }
    MetaText(text = copy.obDeckHint)
    WsButton(
        text = copy.obStart,
        onClick = {
            actions.haptic.commitPinch()
            actions.cue.playCommitCue()
            controller.onboardingNext()
        },
        tone = WsTone.PRIMARY,
        modifier = Modifier.fillMaxWidth(),
    )
    WsButton(
        text = copy.obImportFirst,
        onClick = {
            actions.haptic.confirmSelection()
            actions.cue.playClickCue()
            controller.openImportWizard(fromOnboarding = true)
        },
        tone = WsTone.SECONDARY,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CountStep(controller: StudyController, actions: WordSpaceActions) {
    val copy = controller.copy
    val limits = Settings.DAILY_NEW_OPTIONS
    Text(
        text = copy.obStepCount,
        fontSize = WordSpaceTokens.TitleSize,
        fontWeight = FontWeight.SemiBold,
        color = WordSpaceTokens.TextPrimary,
    )
    Text(
        text = copy.obNewHint,
        fontSize = WordSpaceTokens.BodySize,
        fontWeight = WordSpaceTokens.BodyWeight,
        color = WordSpaceTokens.TextSecondary,
        textAlign = TextAlign.Center,
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        limits.chunked(2).forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            ) {
                rowOptions.forEach { limit ->
                    val selected = controller.onboardingNewLimit == limit
                    val label = when (limit) {
                        10 -> copy.obLimitLight
                        20 -> copy.obLimitRecommended
                        30 -> copy.obLimitStandard
                        else -> copy.obLimitIntensive
                    }
                    WsButton(
                        // obLimitRecommended 本身已含「推荐 / Recommended」标签，
                        // 不再额外拼接 obRecommendedTag，避免渲染成「20 个 · 推荐 · 推荐」。
                        text = label,
                        onClick = {
                            actions.haptic.confirmSelection()
                            controller.setOnboardingLimit(limit)
                        },
                        tone = if (selected) WsTone.PRIMARY else WsTone.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    val estimate = (controller.onboardingNewLimit * 0.35f).roundToInt().coerceAtLeast(1)
    Text(
        text = copy.todayEstimate(estimate),
        fontSize = WordSpaceTokens.BodySize,
        fontWeight = FontWeight.SemiBold,
        color = WordSpaceTokens.AccentSurface,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
    ) {
        WsButton(text = copy.obBack, onClick = { controller.onboardingBack() }, tone = WsTone.SECONDARY, modifier = Modifier.weight(1f))
        WsButton(
            text = copy.obStart,
            onClick = {
                actions.haptic.commitPinch()
                controller.onboardingNext()
            },
            tone = WsTone.PRIMARY,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ReadyStep(controller: StudyController, actions: WordSpaceActions) {
    val copy = controller.copy
    val deckName = controller.onboardingDeckId.let { id ->
        controller.deckById(id)?.displayName(controller.language) ?: controller.data.decks.firstOrNull()?.displayName(controller.language).orEmpty()
    }
    Text(
        text = copy.obStepReady,
        fontSize = WordSpaceTokens.TitleSize,
        fontWeight = FontWeight.SemiBold,
        color = WordSpaceTokens.TextPrimary,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .background(WordSpaceTokens.GlassSurface)
            .padding(WordSpaceTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        MetaText(text = copy.labelValue(copy.todayActiveDeck, deckName))
        MetaText(text = copy.limitUnit(controller.onboardingNewLimit))
        Text(
            text = copy.cardHintFlip,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
        )
        Text(
            text = copy.readyKeyHints,
            fontSize = WordSpaceTokens.MetaSize,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextMuted,
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
    ) {
        WsButton(text = copy.obBack, onClick = { controller.onboardingBack() }, tone = WsTone.SECONDARY, modifier = Modifier.weight(1f))
        WsButton(
            text = copy.obBegin,
            onClick = {
                actions.haptic.commitPinch()
                actions.cue.playCommitCue()
                controller.completeOnboarding()
            },
            tone = WsTone.PRIMARY,
            modifier = Modifier.weight(1f),
        )
    }
}
