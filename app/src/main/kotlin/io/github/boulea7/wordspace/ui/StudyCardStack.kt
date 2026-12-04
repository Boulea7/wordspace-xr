package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.boulea7.wordspace.core.Card
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsGlassSurface

/**
 * 旗舰学习页的「前后卡栈」视觉层（候选 #4 视觉核心）。
 *
 * 在主卡 [StudyCardArea] 之下先画两张背景卡：层是否存在来自
 * [StudyController.upcomingStackCards]（[io.github.boulea7.wordspace.core.SessionReadyQueue.peekNextIds]
 * 的非破坏预览，与真实 poll 同序、不移除队列项），即主卡之后队列里最优先的两张卡。
 *
 * 层级（先画远层、后画近层，主卡由调用方在本组件之后绘制并盖在最上）：
 * - 第 1 层（紧邻主卡）：scale 0.96、下移 10dp、alpha 0.9；
 * - 第 2 层（最远）：scale 0.92、下移 20dp、alpha 0.7。
 *
 * 两张背景卡与主卡同尺寸约束 / 同玻璃材质 / 同圆角，但都是**空白玻璃面**，
 * 不含 deck 芯片、单词或 IPA。主卡正面是半透明玻璃，背景层若带文字，
 * 下一张卡的文字（如 `might` 与其 IPA）会透过主卡显示成重影，看起来像渲染
 * 缺陷；空白背板保证半透明主卡永远不会透出下一张卡的文字。
 * 背景层无按钮、无 clickable、不消费指针，根节点 `hideFromAccessibility`
 * ——命中与键盘焦点始终归主卡。不足两张时对应层不渲染。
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

    // 远层先画（队列第 2 张），近层后画（队列第 1 张）；没有对应下一张卡时该层不渲染。
    upcoming.getOrNull(1)?.let {
        StackCardBackdrop(
            controller = controller,
            modifier = Modifier.stackLayer(scale = FAR_SCALE, translationYDp = FAR_TRANSLATION_DP, alpha = FAR_ALPHA),
        )
    }
    upcoming.getOrNull(0)?.let {
        StackCardBackdrop(
            controller = controller,
            modifier = Modifier.stackLayer(scale = NEAR_SCALE, translationYDp = NEAR_TRANSLATION_DP, alpha = NEAR_ALPHA),
        )
    }
}

/**
 * 背景卡：与主卡相同的宽度上限 / 满宽满高 / 玻璃面 / 圆角，但是一块没有任何
 * 内容的空白玻璃面——这样半透明的主卡正面永远不会透出下一张卡的文字。
 */
@Composable
private fun StackCardBackdrop(
    controller: StudyController,
    modifier: Modifier = Modifier,
) {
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
    )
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
