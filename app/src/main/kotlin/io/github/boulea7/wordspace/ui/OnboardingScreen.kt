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
import io.github.boulea7.wordspace.core.AppLanguage
import io.github.boulea7.wordspace.core.Settings
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import kotlin.math.roundToInt

/**
 * 首次引导（评审 uiux_r3 问题 1 重构）：
 *
 * 旧实现是「单滚动列 + CTA 在流末」，1120×680dp 首帧（scroll=0）主 CTA 在折叠下方，
 * 必须靠截图 seam 把整列滚到特定位置才能同时保住词库行与按钮。新结构改为
 * **固定顶行（步骤点 + 语言钮）+ 中间滚动区（app 名/tagline + 当前步骤内容）+
 * 固定底部操作条（当前步骤的主/次按钮）**：任何滚动位置主 CTA 都完整可见。
 *
 * 根只加水平 [WordSpaceTokens.Space40] 内边距，不再加垂直 WindowPadding——
 * 宿主（[WordSpaceRoot] 的玻璃面 / JVM 截图 MainWindowHost）已有 24dp 内边距。
 * [initialScrollDp] 仅 JVM 截图使用，且只作用于中间滚动区（与各页 seam 同一约定）。
 */
@Composable
fun OnboardingScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    initialScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val step = controller.onboardingStep
    val decks = controller.data.decks
    val initialScrollPx = with(LocalDensity.current) { initialScrollDp.toPx().toInt() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = WordSpaceTokens.Space40),
    ) {
        // 固定顶行：StepDots + 右上语言切换（引导内唯一语言入口；底部状态胶囊的
        // 重复语言钮在 onboardingVisible 期间已隐藏，评审问题 8）。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = WordSpaceTokens.Space8),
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

        // 中间滚动区：品牌行 + 当前步骤的说明/选项/摘要。seam 只作用于此区。
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(initial = initialScrollPx)),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.SectionGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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
                else -> ReadyStep(controller)
            }
        }

        // 固定底部操作条：按钮从各 Step 内容中移出，回调与 haptic/cue 保持原样。
        OnboardingBottomBar(step = step, controller = controller, actions = actions)
    }
}

/** 固定底部操作条：step0 主+次竖排；step1/step2 返回+主操作等宽 Row。 */
@Composable
private fun OnboardingBottomBar(
    step: Int,
    controller: StudyController,
    actions: WordSpaceActions,
) {
    val copy = controller.copy
    when (step) {
        0 -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = WordSpaceTokens.Space8),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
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

        1 -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = WordSpaceTokens.Space8),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
        ) {
            WsButton(
                text = copy.obBack,
                onClick = { controller.onboardingBack() },
                tone = WsTone.SECONDARY,
                modifier = Modifier.weight(1f),
            )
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

        else -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = WordSpaceTokens.Space8),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
        ) {
            WsButton(
                text = copy.obBack,
                onClick = { controller.onboardingBack() },
                tone = WsTone.SECONDARY,
                modifier = Modifier.weight(1f),
            )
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
                // 第七节词库双语简介：index.json 的 desc_zh/desc_en 经 DeckParser 传播到 Deck。
                val desc = if (controller.language == AppLanguage.EN) deck.descEn else deck.descZh
                if (desc.isNotBlank()) {
                    MetaText(text = desc)
                }
            }
        }
    }
    MetaText(text = copy.obDeckHint)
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
}

@Composable
private fun ReadyStep(controller: StudyController) {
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
        MetaText(text = copy.labelValue(copy.newLimit, copy.limitUnit(controller.onboardingNewLimit)))
        Text(
            text = copy.cardHintFlip,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
        )
        // 四档评级完整说明（第七节成稿）：弥补新卡重来/困难预览相同的问题 3；
        // 调度数学（SM-2 间隔）不在此改动。
        MetaText(
            text = copy.obReadyBody,
            fontSize = WordSpaceTokens.BodySize,
            color = WordSpaceTokens.TextSecondary,
            lineHeight = 26.sp,
        )
        Text(
            text = copy.readyKeyHints,
            fontSize = WordSpaceTokens.MetaSize,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextMuted,
        )
        MetaText(
            text = copy.obOfflineHelper,
            modifier = Modifier.fillMaxWidth(),
            color = WordSpaceTokens.TextMuted,
            textAlign = TextAlign.Center,
        )
    }
}
