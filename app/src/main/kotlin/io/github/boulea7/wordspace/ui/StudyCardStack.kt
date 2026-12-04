package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.wordspace.core.Card
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsGlassSurface

/**
 * 旗舰学习页的「前后卡栈」视觉层（候选 #4 视觉核心）。
 *
 * 在主卡 [StudyCardArea] 之下先画两张背景卡：数据来自
 * [StudyController.upcomingStackCards]（[io.github.boulea7.wordspace.core.SessionReadyQueue.peekNextIds]
 * 的非破坏预览，与真实 poll 同序、不移除队列项），即主卡之后队列里最优先的两张卡
 * （截图 fixture 中为 `might` / `part`）。
 *
 * 层级（先画远层、后画近层，主卡由调用方在本组件之后绘制并盖在最上）：
 * - 第 1 层（紧邻主卡）：scale 0.96、下移 10dp、alpha 0.9；
 * - 第 2 层（最远）：scale 0.92、下移 20dp、alpha 0.7。
 *
 * 背景卡与主卡同尺寸约束 / 同玻璃材质 / 同圆角，内容仅居中的 deck 芯片 +
 * 降一档单词 hero + IPA；无按钮、无 clickable、不消费指针，根节点
 * `hideFromAccessibility`——命中与键盘焦点始终归主卡。不足两张时对应层不渲染。
 *
 * [actions] / [focusRequester] 与 [StudyScreen] 主卡宿主签名保持一致，
 * 卡栈本身是纯视觉层，不持有交互（键盘派发链在 StudyScreen 根 Modifier 上）。
 */
@Composable
fun StudyCardStack(
    controller: StudyController,
    actions: WordSpaceActions,
    card: Card,
    focusRequester: FocusRequester,
) {
    // card.id 作为键：切卡后重新读取队列预览（主卡已被 poll 移除，后续卡前移）。
    val upcoming = remember(card.id, controller) { controller.upcomingStackCards(depth = 2) }

    // 远层先画（第 2 张），近层后画（第 1 张）。
    upcoming.getOrNull(1)?.let { backdrop ->
        StackCardBackdrop(
            card = backdrop,
            controller = controller,
            modifier = Modifier.stackLayer(scale = FAR_SCALE, translationYDp = FAR_TRANSLATION_DP, alpha = FAR_ALPHA),
        )
    }
    upcoming.getOrNull(0)?.let { backdrop ->
        StackCardBackdrop(
            card = backdrop,
            controller = controller,
            modifier = Modifier.stackLayer(scale = NEAR_SCALE, translationYDp = NEAR_TRANSLATION_DP, alpha = NEAR_ALPHA),
        )
    }
}

/** 背景卡：与主卡相同的宽度上限 / 满宽满高 / 玻璃面 / 圆角，仅展示芯片、单词、IPA。 */
@Composable
private fun StackCardBackdrop(
    card: Card,
    controller: StudyController,
    modifier: Modifier = Modifier,
) {
    val copy = controller.copy
    val deckName = controller.deckById(card.deckId)?.displayName(controller.language).orEmpty()
    // 比主卡 WordHeroSize(44sp) 降一档：长词用 Long(36)，普通词也用 36，
    // 让背景层在主卡之后保持「次一级」的视觉权重。
    val heroSize = when {
        card.word.length > 18 -> WordSpaceTokens.WordHeroVeryLongSize
        else -> WordSpaceTokens.WordHeroLongSize
    }
    Box(
        modifier = modifier
            .widthIn(max = WordSpaceTokens.StudyCardWidth)
            .fillMaxWidth()
            .fillMaxHeight()
            .wsGlassSurface(
                shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                fill = WordSpaceTokens.GlassElevated,
                opaque = controller.opaqueSurfaces,
            )
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusWindow))
            .semantics { hideFromAccessibility() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(WordSpaceTokens.WindowPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin, Alignment.CenterVertically),
        ) {
            if (deckName.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WordSpaceTokens.RadiusPill))
                        .background(WordSpaceTokens.GlassSurface)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = deckName,
                        fontSize = WordSpaceTokens.MetaSize,
                        fontWeight = WordSpaceTokens.StrongWeight,
                        color = WordSpaceTokens.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Text(
                text = card.word,
                fontSize = heroSize,
                fontWeight = FontWeight.SemiBold,
                color = WordSpaceTokens.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = (heroSize.value * 1.15f).sp,
            )
            if (card.ipa.isNotBlank()) {
                Text(
                    text = copy.ipaFormat(card.ipa),
                    fontSize = 22.sp,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 卡栈层变换：等比缩放 + 下移（dp→px 在 GraphicsLayerScope 的 Density 上解析）+ 透明度。 */
private fun Modifier.stackLayer(scale: Float, translationYDp: Dp, alpha: Float): Modifier =
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
        translationY = translationYDp.toPx()
    }

private const val NEAR_SCALE = 0.96f
private const val NEAR_ALPHA = 0.9f
private val NEAR_TRANSLATION_DP = 10.dp
private const val FAR_SCALE = 0.92f
private const val FAR_ALPHA = 0.7f
private val FAR_TRANSLATION_DP = 20.dp
