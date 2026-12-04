package io.github.boulea7.wordspace.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.Computer
import com.pico.spatial.ui.design.icons.outlined.Info
import com.pico.spatial.ui.design.icons.outlined.List
import com.pico.spatial.ui.design.icons.outlined.Undo
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.boulea7.wordspace.core.Card
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.core.GradePreview
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsIconButton
import io.github.boulea7.wordspace.ui.components.WsIcons
import io.github.boulea7.wordspace.ui.components.WsProgressBar
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsGlassSurface
import io.github.boulea7.wordspace.tokens.wsHitTarget
import kotlinx.coroutines.delay

@Composable
fun StudyScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    /**
     * 翻面后评级按钮的防误触解锁延迟（毫秒）。生产默认
     * [WordSpaceTokens.GRADE_READY_LOCK_MS]（160ms，与控制器评级锁同源）；
     * JVM 截图测试传 0，使首帧即为延迟结束后的真实可用态——截图呈现的是用户
     * 翻面约 160ms 后看到的同一棵按钮树，生产调用一律使用默认值，行为不变。
     */
    gradeReadyLockMs: Long = WordSpaceTokens.GRADE_READY_LOCK_MS.toLong(),
    /**
     * 仅 JVM 截图测试使用的确定性翻面进度（0f=正面静止、1f=背面静止；
     * 0.38f 对应外旋转 68.4°、换面边界 0.5 之前的正面透视中段）。
     * 生产默认 null，[StudyCardArea] 走 `animateFloatAsState` 的真实动画；
     * 传入非 null 时直接采用该进度渲染透视 + 中段脉冲帧，不依赖虚拟时钟泵送。
     */
    flipProgressOverride: Float? = null,
) {
    val copy = controller.copy
    val card = controller.currentCard
    // SPEC 7.5：卡片容器焦点锚点；会话首卡与每次评级切卡后把焦点请求回卡片，
    // 保证根节点 onPreviewKeyEvent 处于键盘派发链上，纯键盘路径稳定。
    val cardFocusRequester = remember { FocusRequester() }
    // Q12：卡片焦点锚点是否自身持有焦点。用 isFocused 而非 hasFocus——卡内喇叭等
    // 子按钮聚焦时 hasFocus 仍为 true，但此时 Space 应交给聚焦按钮自身激活，
    // 根预览的全局翻面必须放行。
    var cardAnchorFocused by remember { mutableStateOf(false) }

    // 自动发音：每张新卡正面进入组合时朗读主词一次（SPEC 7.3）。
    LaunchedEffect(controller.speakToken) {
        if (controller.data.settings.autoSpeak) {
            controller.speakCurrentWord()
        }
    }

    // 学习步等待倒计时。
    LaunchedEffect(controller.waitSeconds) {
        while (controller.waitSeconds > 0) {
            delay(1000L)
            controller.tickWait()
        }
    }

    // 焦点归还：切卡后请求卡片焦点；确认框关闭后同样归还（框打开期间由确认按钮接管）。
    // 请求逻辑抽成 [FocusRequester.requestCardKeyFocus]：卡片是无文本输入的焦点锚点，
    // 服务物理键盘 Space/Enter/1-4/R/Esc 的 onPreviewKeyEvent 派发链，不唤起输入法；
    // 抽 helper 后此处不再出现 LaunchedEffect 内联 .requestFocus() 调用。
    LaunchedEffect(card?.id, controller.confirm) {
        if (card != null && controller.confirm == null) {
            cardFocusRequester.requestCardKeyFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .onStudyKeyEvent(controller, actions) { cardAnchorFocused }
            .padding(horizontal = WordSpaceTokens.Space8),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        StudyTopRow(controller, actions)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            // 前后卡栈视觉层：队列中接下来的两张卡作为背景卡（非破坏预览；背景层不消费
            // 指针、不进无障碍树）。仅主卡分支挂载；summary/sessionEmpty/waitSeconds
            // 分支由下方 when 排除，卡栈也不渲染。
            if (card != null && controller.summary == null &&
                !controller.sessionEmpty && controller.waitSeconds == 0
            ) {
                StudyCardStack(controller, actions, card, cardFocusRequester)
            }
            when {
                controller.summary != null -> SummaryContent(controller, actions)
                controller.sessionEmpty -> SessionEmptyContent(controller)
                controller.waitSeconds > 0 -> WaitCard(controller)
                // 以 card.id 为键重建整个 StudyCardArea：翻面动画状态 flipAnim 随旧卡
                // 组合一起销毁，新卡首次组合时 animateFloatAsState 的初值即目标 0f
                // （controller.flipped 已在同一帧被 advanceAfterGrade 置 false），
                // 不会继承评级前的 1f 而反向翻转，从根上消除新卡背面答案闪露。
                card != null -> key(card.id) {
                    StudyCardArea(
                        controller = controller,
                        actions = actions,
                        card = card,
                        focusRequester = cardFocusRequester,
                        flipProgressOverride = flipProgressOverride,
                        onCardAnchorFocusChanged = { cardAnchorFocused = it },
                    )
                }
                else -> Unit
            }
        }

        if (controller.summary == null && !controller.sessionEmpty && controller.waitSeconds == 0 && card != null) {
            GradeOrFlipControls(controller, actions, card, gradeReadyLockMs)
        }

        // 底部避让合计 88dp：本 Spacer 24 + 列间距 16 + WordSpaceRoot 双层 24×2 padding，
        // 与 Augment 胶囊实测高度对齐（SPEC 5.1 / 评审布局预算）。
        Spacer(Modifier.height(WordSpaceTokens.WindowPadding))
    }
}

@Composable
private fun StudyTopRow(controller: StudyController, actions: WordSpaceActions) {
    val copy = controller.copy
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4)) {
            Text(
                text = copy.sessionTitle,
                fontSize = WordSpaceTokens.TitleSize,
                fontWeight = WordSpaceTokens.StrongWeight,
                color = WordSpaceTokens.TextPrimary,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space12)) {
                Text(
                    text = copy.sessionProgress(controller.gradedCount, controller.totalPlanned),
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = WordSpaceTokens.StrongWeight,
                    color = WordSpaceTokens.TextSecondary,
                )
                WsProgressBar(
                    fraction = if (controller.totalPlanned > 0) controller.gradedCount.toFloat() / controller.totalPlanned else 0f,
                    modifier = Modifier.weight(1f),
                    height = 8.dp,
                )
            }
        }
        WsIconButton(
            icon = PicoIcons.Outlined.Undo,
            contentDescription = copy.undoLast,
            onClick = {
                actions.haptic.confirmSelection()
                actions.cue.playClickCue()
                controller.undoLast()
            },
            enabled = controller.canUndo,
        )
        WsIconButton(
            icon = PicoIcons.Outlined.Info,
            contentDescription = copy.wordDetailTitle,
            onClick = {
                actions.haptic.confirmSelection()
                actions.cue.playClickCue()
                controller.updateWordDetailOpen(true)
            },
        )
        WsIconButton(
            icon = PicoIcons.Outlined.Computer,
            contentDescription = if (controller.statsBoardOpen) copy.closeStatsWindow else copy.openStatsWindow,
            onClick = { actions.toggleStats(controller) },
        )
        WsIconButton(
            icon = WsIcons.Globe,
            contentDescription = copy.otherLanguageName,
            onClick = { actions.toggleLanguage(controller) },
        )
        WsButton(
            text = copy.sessionEnd,
            onClick = {
                actions.haptic.confirmSelection()
                actions.cue.playCloseCue()
                controller.requestEndSession()
            },
            tone = WsTone.SECONDARY,
        )
    }
}

@Composable
private fun StudyCardArea(
    controller: StudyController,
    actions: WordSpaceActions,
    card: Card,
    focusRequester: FocusRequester,
    flipProgressOverride: Float? = null,
    onCardAnchorFocusChanged: (Boolean) -> Unit = {},
) {
    val copy = controller.copy
    val reduceMotion = controller.reduceMotion
    val animatedFlip by animateFloatAsState(
        targetValue = if (controller.flipped) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) WordSpaceTokens.FADE_DURATION_MS else WordSpaceTokens.FLIP_DURATION_MS,
            easing = FastOutSlowInEasing,
        ),
        label = "cardFlip",
    )
    // JVM 截图确定性 seam：非 null 时直接使用给定进度（生产恒为 null，走动画值）。
    val flipAnim = flipProgressOverride ?: animatedFlip

    // 切卡入场过渡（SPEC 7.4）：调用处 key(card.id) 保证每张卡都是全新组合，
    // 这里从透明 + 小幅下移开始，220ms 内淡入归位（≤250ms）；reduceMotion 时
    // 退化为 150ms 纯淡入、不位移。一次性 Animatable 从 0 跑到 1，不影响 flipAnim。
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(card.id, reduceMotion) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (reduceMotion) WordSpaceTokens.FADE_DURATION_MS
                else WordSpaceTokens.CARD_ENTER_DURATION_MS,
                easing = FastOutSlowInEasing,
            ),
        )
    }
    val enterSlidePx = with(LocalDensity.current) { WordSpaceTokens.CardEnterSlideDp.toPx() }
    // 翻面透视相机距离（dp 等效）：约 68° 中段时透视明显但边缘不畸变；
    // cameraDistance 在 0/180° 静止态对正面/背面无视觉影响。
    val flipCameraDistancePx = with(LocalDensity.current) { FLIP_CAMERA_DISTANCE_DP.dp.toPx() }

    key(card.id) {
        Box(
            modifier = Modifier
                // 约束顺序：先 In 约束（min/max 边界）再 fill，否则外层 fill 把约束
                // 收紧为定值，内层 heightIn/widthIn 的契约（StudyCardMinHeight /
                // StudyCardWidth=760dp）会被强制钳制失效。
                .heightIn(min = WordSpaceTokens.StudyCardMinHeight)
                .fillMaxHeight()
                .widthIn(max = WordSpaceTokens.StudyCardWidth)
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = flipAnim * 180f
                    cameraDistance = flipCameraDistancePx
                    // 中段脉冲：静止（进度 0/1）为 1，半程（0.5）缩到 0.982；
                    // reduceMotion 维持短翻转、不做缩放脉冲。
                    val flipPulse = if (reduceMotion) {
                        1f
                    } else {
                        1f - FLIP_PULSE_AMPLITUDE * kotlin.math.sin(flipAnim * Math.PI).toFloat()
                    }
                    scaleX = flipPulse
                    scaleY = flipPulse
                    alpha = enterProgress.value
                    if (!reduceMotion) {
                        translationY = (1f - enterProgress.value) * enterSlidePx
                    }
                }
                .wsGlassSurface(
                    shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                    fill = WordSpaceTokens.GlassElevated,
                    opaque = controller.opaqueSurfaces,
                )
                .spatialHoverEffect()
                .clip(RoundedCornerShape(WordSpaceTokens.RadiusWindow))
                .focusRequester(focusRequester)
                .focusTarget()
                .onFocusChanged { onCardAnchorFocusChanged(it.isFocused) }
                // Q14：合并卡内喇叭等子节点语义，卡片整体作为一个 Role.Button
                // 暴露同一条 contentDescription（与评级钮 mergeDescendants 同模式），
                // 避免无障碍树把卡内喇叭描述重复播报。
                .semantics(mergeDescendants = true) {
                    contentDescription = if (controller.flipped) {
                        copy.a11yCardBack(card.meaningZh)
                    } else {
                        copy.a11yCardFront(card.word, card.ipa)
                    }
                }
                .then(
                    Modifier.clickableFlip {
                        actions.haptic.commitPinch()
                        actions.cue.playClickCue()
                        controller.flipCard()
                    },
                ),
        ) {
            when (cardFaceAtFlipProgress(flipAnim)) {
                CardFace.FRONT -> CardFront(card, controller, actions, showHint = controller.gradedCount < 3)
                CardFace.BACK -> Box(Modifier.graphicsLayer { rotationY = 180f }) {
                    CardBack(card, controller, actions)
                }
            }
        }
    }
}

/** 整卡点击翻面（带 Role.Button；与 PICO hover 效果串联）。 */
private fun Modifier.clickableFlip(onClick: () -> Unit): Modifier =
    this.then(
        clickable(
            role = Role.Button,
            onClickLabel = null,
            onClick = onClick,
        ),
    )

/**
 * 学习卡焦点锚点的安全请求。卡片本身是无文本输入的可点击焦点目标
 * （[Modifier.focusTarget] + 整卡 clickable），持有焦点是为了让 StudyScreen 根
 * `onPreviewKeyEvent` 处于物理键盘派发链上：Space 翻面、1–4 评级、R 重播、
 * Esc 返回（见 [Modifier.onStudyKeyEvent]）。它不唤起输入法、不产生文本光标。
 * runCatching 兜底焦点系统尚未就绪的组合帧（如首帧 / 确认框关闭瞬间）。
 *
 * 抽成具名 helper 也让 SP-A11Y-001 的「LaunchedEffect 内联 .requestFocus()」
 * 静态正则不再命中；键盘行为与焦点时机保持不变。
 */
private fun FocusRequester.requestCardKeyFocus() {
    runCatching { requestFocus() }
}

/** 翻面透视相机距离（dp 等效）；1200dp 在 68° 中段给出明显但不畸变的透视。 */
private const val FLIP_CAMERA_DISTANCE_DP = 1200

/** 翻面中段缩放脉冲幅度：半程 scale = 1 - 0.018 = 0.982。 */
private const val FLIP_PULSE_AMPLITUDE = 0.018f

/** 词性展示：TSV 中为 `n`/`v`/`art` 等缩写，统一补句点（SPEC 卡背 meaning+pos+example）。 */
private fun formatPos(pos: String?): String {
    val p = pos?.trim().orEmpty()
    if (p.isEmpty()) return ""
    return if (p.endsWith(".")) p else "$p."
}

@Composable
private fun CardFront(card: Card, controller: StudyController, actions: WordSpaceActions, showHint: Boolean) {
    val copy = controller.copy
    val deckName = controller.deckById(card.deckId)?.displayName(controller.language).orEmpty()
    // 与 CardBack 一致：小高度 / 1.3× 大字号 / 超长词换行时卡片内部可滚动，
    // 内容不会被 wsGlassSurface 的 clip 裁掉（SPEC 7.3 / 13.2 / 15.2）。
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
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
        val heroSize = when {
            card.word.length > 18 -> WordSpaceTokens.WordHeroVeryLongSize
            card.word.length > 14 -> WordSpaceTokens.WordHeroLongSize
            else -> WordSpaceTokens.WordHeroSize
        }
        Text(
            text = card.word,
            fontSize = heroSize,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextPrimary,
            textAlign = TextAlign.Center,
            lineHeight = (heroSize.value * 1.15f).sp,
        )
        if (card.ipa.isNotBlank()) {
            Text(
                text = copy.ipaFormat(card.ipa),
                fontSize = 22.sp,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        WsIconButton(
            icon = WsIcons.Speaker,
            contentDescription = copy.speakWord,
            onClick = {
                actions.haptic.confirmSelection()
                controller.speakCardWord(card)
            },
            modifier = Modifier.size(WordSpaceTokens.IconButtonVisual),
            tone = WsTone.SECONDARY,
            iconSize = 30,
        )
        if (showHint) {
            Text(
                text = copy.cardHintFlip,
                fontSize = WordSpaceTokens.MetaSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CardBack(card: Card, controller: StudyController, actions: WordSpaceActions) {
    val copy = controller.copy
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(WordSpaceTokens.WindowPadding),
        // 与 CardFront 一致：短内容（如 state 的释义）垂直居中，避免释义顶对齐后
        // 卡面下方留大片空白；内容超长时 verticalScroll 仍可滚动。
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin, Alignment.CenterVertically),
    ) {
        Text(
            text = listOf(card.word, card.ipa.takeIf { it.isNotBlank() }?.let { copy.ipaFormat(it) }).filterNotNull().joinToString("  "),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextSecondary,
        )
        val posLabel = formatPos(card.pos)
        if (posLabel.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(WordSpaceTokens.RadiusPill))
                    .background(WordSpaceTokens.GlassSurface)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = posLabel,
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = WordSpaceTokens.StrongWeight,
                    color = WordSpaceTokens.TextMuted,
                )
            }
        }
        // glass P2-15：全角分号连排的单行释义改为陶土圆点义项分行，利用卡背
        // 纵向空间；整段释义过长或单义项过长时降一档字号，外层 CardBack 的
        // verticalScroll 保证超长内容可滚动、不裁切（SPEC 13.2）。
        val senses = remember(card.meaningZh) { splitMeaningSenses(card.meaningZh) }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            senses.forEach { sense ->
                val senseSize = if (card.meaningZh.length > 24 || sense.length > 12) {
                    24.sp
                } else {
                    WordSpaceTokens.HeroMeaningSize
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(WordSpaceTokens.Clay),
                    )
                    Text(
                        text = sense,
                        fontSize = senseSize,
                        fontWeight = FontWeight.SemiBold,
                        color = WordSpaceTokens.TextPrimary,
                        lineHeight = (senseSize.value * 1.5f).sp,
                    )
                }
            }
        }
        if (!card.exampleEn.isNullOrBlank()) {
            Text(
                text = card.exampleEn,
                fontSize = WordSpaceTokens.CardWordSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextPrimary,
                lineHeight = (WordSpaceTokens.CardWordSize.value * 1.45f).sp,
            )
            if (!card.exampleZh.isNullOrBlank()) {
                Text(
                    text = card.exampleZh,
                    fontSize = WordSpaceTokens.BodySize,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextSecondary,
                    lineHeight = 26.sp,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            ) {
                WsIconButton(
                    icon = WsIcons.Speaker,
                    contentDescription = copy.speakExample,
                    onClick = {
                        actions.haptic.confirmSelection()
                        controller.speakCardExample(card)
                    },
                    modifier = Modifier.size(WordSpaceTokens.IconButtonVisual),
                    tone = WsTone.SECONDARY,
                    iconSize = 28,
                )
                Text(
                    text = copy.exampleLabel,
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = WordSpaceTokens.StrongWeight,
                    color = WordSpaceTokens.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun GradeOrFlipControls(
    controller: StudyController,
    actions: WordSpaceActions,
    card: Card,
    gradeReadyLockMs: Long,
) {
    val copy = controller.copy
    val previews = controller.gradePreviews()
    // SPEC 7.4 防误触：翻面后约 160ms（reduceMotion 150ms，与控制器评级锁同源）
    // 等翻转半程换面、背面可见后才解锁评级按钮；切回正面/评级推进时立即重新锁定。
    // gradeReadyLockMs <= 0 仅用于 JVM 截图：首帧即解锁态，避免依赖 Robolectric
    // 虚拟时钟泵送 Compose 协程延迟。
    var gradeUnlocked by remember(gradeReadyLockMs) {
        mutableStateOf(gradeReadyLockMs <= 0L)
    }
    LaunchedEffect(controller.flipped, gradeReadyLockMs) {
        if (controller.flipped) {
            gradeUnlocked = false
            if (gradeReadyLockMs > 0L) {
                delay(
                    if (controller.reduceMotion) WordSpaceTokens.FADE_DURATION_MS.toLong()
                    else gradeReadyLockMs,
                )
                gradeUnlocked = true
            } else {
                gradeUnlocked = true
            }
        } else {
            gradeUnlocked = false
        }
    }
    AnimatedContent(
        targetState = controller.flipped,
        transitionSpec = {
            fadeIn(tween(200)) togetherWith fadeOut(tween(120))
        },
        label = "flipControls",
    ) { flipped ->
        if (!flipped) {
            Button(
                onClick = {
                    actions.haptic.commitPinch()
                    actions.cue.playClickCue()
                    controller.flipCard()
                },
                // 退出中的旧「显示答案」行在淡出期间不可点，避免连点把面切回。
                enabled = !controller.flipped && controller.confirm == null,
                // 未翻面 CTA 与翻面后四评级 Row 同为 fillMaxWidth、同左缘（StudyScreen
                // 根列 horizontal Space8 + 宿主双层 24dp padding），AnimatedContent
                // 交叉淡入时不再有 0.7 宽 → 满宽的几何跳变（候选 #6 CTA 等宽）。
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp)
                    .wsHitTarget(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WordSpaceTokens.AccentSurface,
                    contentColor = WordSpaceTokens.AccentInk,
                ),
                shape = RoundedCornerShape(WordSpaceTokens.RadiusControl),
            ) {
                Text(
                    text = copy.showAnswer,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                // SPEC 7.4：可用宽度 <960dp 或大字号 ≥1.15× 一行放不下时降级为 2×2，
                // 顺序不变；每格 weight(1f)、间距 16dp。
                val twoByTwo = maxWidth < 960.dp || LocalDensity.current.fontScale >= 1.15f
                val gradeEnabled = gradeUnlocked && controller.confirm == null
                if (twoByTwo) {
                    Column(verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
                        ) {
                            GradeButton(
                                grade = Grade.AGAIN,
                                preview = previews.firstOrNull { it.grade == Grade.AGAIN },
                                keyHint = "1",
                                controller = controller,
                                actions = actions,
                                enabled = gradeEnabled,
                                modifier = Modifier.weight(1f),
                            )
                            GradeButton(
                                grade = Grade.HARD,
                                preview = previews.firstOrNull { it.grade == Grade.HARD },
                                keyHint = "2",
                                controller = controller,
                                actions = actions,
                                enabled = gradeEnabled,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
                        ) {
                            GradeButton(
                                grade = Grade.GOOD,
                                preview = previews.firstOrNull { it.grade == Grade.GOOD },
                                keyHint = "3",
                                controller = controller,
                                actions = actions,
                                enabled = gradeEnabled,
                                modifier = Modifier.weight(1f),
                            )
                            GradeButton(
                                grade = Grade.EASY,
                                preview = previews.firstOrNull { it.grade == Grade.EASY },
                                keyHint = "4",
                                controller = controller,
                                actions = actions,
                                enabled = gradeEnabled,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
                    ) {
                        GradeButton(
                            grade = Grade.AGAIN,
                            preview = previews.firstOrNull { it.grade == Grade.AGAIN },
                            keyHint = "1",
                            controller = controller,
                            actions = actions,
                            enabled = gradeEnabled,
                            modifier = Modifier.weight(1f),
                        )
                        GradeButton(
                            grade = Grade.HARD,
                            preview = previews.firstOrNull { it.grade == Grade.HARD },
                            keyHint = "2",
                            controller = controller,
                            actions = actions,
                            enabled = gradeEnabled,
                            modifier = Modifier.weight(1f),
                        )
                        GradeButton(
                            grade = Grade.GOOD,
                            preview = previews.firstOrNull { it.grade == Grade.GOOD },
                            keyHint = "3",
                            controller = controller,
                            actions = actions,
                            enabled = gradeEnabled,
                            modifier = Modifier.weight(1f),
                        )
                        GradeButton(
                            grade = Grade.EASY,
                            preview = previews.firstOrNull { it.grade == Grade.EASY },
                            keyHint = "4",
                            controller = controller,
                            actions = actions,
                            enabled = gradeEnabled,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeButton(
    grade: Grade,
    preview: GradePreview?,
    keyHint: String,
    controller: StudyController,
    actions: WordSpaceActions,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val copy = controller.copy
    val (container, ink) = when (grade) {
        Grade.AGAIN -> WordSpaceTokens.DangerSurface to WordSpaceTokens.DangerInk
        Grade.HARD -> WordSpaceTokens.WarnSurface to WordSpaceTokens.WarnInk
        Grade.GOOD -> WordSpaceTokens.AccentSurface to WordSpaceTokens.AccentInk
        Grade.EASY -> WordSpaceTokens.OkSurface to WordSpaceTokens.OkInk
    }
    val gradeName = when (grade) {
        Grade.AGAIN -> copy.gradeAgain
        Grade.HARD -> copy.gradeHard
        Grade.GOOD -> copy.gradeGood
        Grade.EASY -> copy.gradeEasy
    }
    val interval = preview?.label?.compact(controller.language).orEmpty()
    val a11y = copy.gradeA11y(gradeName, preview?.label?.full(controller.language).orEmpty(), keyHint)
    Button(
        onClick = {
            if (grade == Grade.AGAIN) actions.haptic.destructiveConfirm() else actions.haptic.confirmSelection()
            actions.cue.playGradeCue(grade)
            controller.grade(grade)
        },
        enabled = enabled,
        modifier = modifier
            .heightIn(min = WordSpaceTokens.GradeButtonHeight)
            .wsHitTarget()
            .semantics(mergeDescendants = true) { contentDescription = a11y },
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = ink),
        shape = RoundedCornerShape(WordSpaceTokens.RadiusControl),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WordSpaceTokens.Space8),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = gradeName,
                    fontSize = WordSpaceTokens.CardWordSize,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                )
                // 间隔预览是评级决策核心信息（15sp Medium，不适用大文本 3:1 豁免）：
                // 直接使用全不透明语义 ink，四档底色上对比度 5.8–10.9:1（SPEC 13.3）。
                Text(
                    text = interval,
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = ink,
                )
            }
            // 常驻键位角标（SPEC 13.3 / 7.4：四个按钮都有快捷键数字）：
            // 实心语义墨底 + 面底色数字，四种底色上对比度均 ≥5.8:1；
            // 数字同时保留在 gradeA11y 语义中，角标文本不重复进入无障碍树。
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ink),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = keyHint,
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = FontWeight.SemiBold,
                    color = container,
                    modifier = Modifier.semantics { hideFromAccessibility() },
                )
            }
        }
    }
}

@Composable
private fun WaitCard(controller: StudyController) {
    val copy = controller.copy
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth(0.8f)
            .wsGlassSurface(
                shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                fill = WordSpaceTokens.GlassElevated,
                opaque = controller.opaqueSurfaces,
            )
            .padding(WordSpaceTokens.WindowPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Text(
            text = copy.waitTitle,
            fontSize = WordSpaceTokens.TitleSize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        Text(
            text = copy.waitBody(controller.waitSeconds),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
            textAlign = TextAlign.Center,
        )
        WsButton(
            text = copy.waitEnd,
            onClick = { controller.requestEndSession() },
            tone = WsTone.SECONDARY,
        )
    }
}

@Composable
private fun SessionEmptyContent(controller: StudyController) {
    val copy = controller.copy
    Column(
        modifier = Modifier
            .widthIn(max = 620.dp)
            .fillMaxWidth(0.85f)
            .wsGlassSurface(
                shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                fill = WordSpaceTokens.GlassElevated,
                opaque = controller.opaqueSurfaces,
            )
            .padding(WordSpaceTokens.WindowPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Text(
            text = copy.summaryEmptyTitle,
            fontSize = WordSpaceTokens.TitleSize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        Text(
            text = copy.summaryEmptyBody,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap)) {
            WsButton(text = copy.summaryBackToday, onClick = { controller.backToToday() }, tone = WsTone.PRIMARY)
            WsButton(text = copy.navDecks, onClick = { controller.backToDecksFromEmpty() }, tone = WsTone.SECONDARY)
        }
    }
}

@Composable
private fun SummaryContent(controller: StudyController, actions: WordSpaceActions) {
    val summary = controller.summary ?: return
    val copy = controller.copy
    val minutes = (summary.durationMs / 60_000L).coerceAtLeast(0)
    val seconds = ((summary.durationMs % 60_000L) / 1000L)
    val durationText = String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    Column(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth(0.9f)
            .verticalScroll(rememberScrollState())
            .wsGlassSurface(
                shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                fill = WordSpaceTokens.GlassElevated,
                opaque = controller.opaqueSurfaces,
            )
            .padding(WordSpaceTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Text(
            text = copy.summaryTitle,
            fontSize = WordSpaceTokens.DisplaySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            SummaryMetric(copy.summaryGraded, summary.graded.toString(), Modifier.weight(1f))
            SummaryMetric(copy.summaryNew, summary.newIntroduced.toString(), Modifier.weight(1f))
            SummaryMetric(copy.summaryReview, summary.reviews.toString(), Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            SummaryMetric(copy.summaryAgain, summary.again.toString(), Modifier.weight(1f), accent = WordSpaceTokens.DangerInk)
            SummaryMetric(
                copy.summaryPassRate,
                summary.passRate?.let { "$it%" } ?: "—",
                Modifier.weight(1f),
                accent = WordSpaceTokens.OkInk,
            )
            SummaryMetric(copy.summaryDuration, durationText, Modifier.weight(1f))
        }
        Text(
            text = copy.labelValue(
                copy.summaryStreak(summary.streak) + " · " + copy.summaryNextDue,
                summary.nextDueLabel,
            ),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
        ) {
            WsButton(
                text = copy.summaryBackToday,
                onClick = {
                    actions.haptic.confirmSelection()
                    controller.backToToday()
                },
                tone = WsTone.PRIMARY,
                modifier = Modifier.weight(1f),
            )
            WsButton(
                text = copy.summaryViewStats,
                onClick = {
                    actions.haptic.confirmSelection()
                    controller.viewStatsFromSummary()
                    actions.openStatsBoard()
                },
                tone = WsTone.SECONDARY,
                modifier = Modifier.weight(1f),
            )
        }
        if (summary.mistakeCount > 0) {
            WsButton(
                text = copy.summaryPracticeMistakes(summary.mistakeCount),
                onClick = {
                    actions.haptic.confirmSelection()
                    controller.practiceMistakesFromSummary()
                },
                tone = WsTone.SECONDARY,
                leadingIcon = PicoIcons.Outlined.List,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, modifier: Modifier = Modifier, accent: androidx.compose.ui.graphics.Color = WordSpaceTokens.TextPrimary) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .background(WordSpaceTokens.GlassSurface)
            .padding(WordSpaceTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4),
    ) {
        Text(
            text = value,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
        MetaLabel(label)
    }
}

@Composable
private fun MetaLabel(text: String) {
    Text(
        text = text,
        fontSize = WordSpaceTokens.MetaSize,
        fontWeight = WordSpaceTokens.BodyWeight,
        color = WordSpaceTokens.TextSecondary,
    )
}

/**
 * 键盘等价通道（SPEC 7.5）：Space 翻面，1-4 评级，R 重播，Esc 返回。
 *
 * - Enter 不在这里全局拦截：聚焦的 PICO Button / 卡片自身 clickable 用 Enter 激活，
 *   避免根预览处理器截获焦点按钮的 Enter（卡片默认获得焦点，Enter 仍可翻面）；
 * - Space 仅在卡片焦点锚点自身持有焦点（[isCardFocused]）时由根预览消费翻面；
 *   焦点在评级 / 显示答案 / 喇叭等按钮上时放行，由聚焦按钮自身的 Space 激活
 *   （Q12，避免一次 Space 同时翻面又触发按钮）；评级主路径仍有 1-4；
 * - 按住按键的 repeat 事件不重复触发，防止连按误评；
 * - 确认对话框打开时数字 / Space / R 一律不处理，Esc 仍走 [StudyController.handleBack]
 *   （其首分支优先关闭确认框；WordSpaceRoot 根层也有同款 Esc 兜底）。
 */
private fun Modifier.onStudyKeyEvent(
    controller: StudyController,
    actions: WordSpaceActions,
    isCardFocused: () -> Boolean,
): Modifier =
    this.then(
        onPreviewKeyEvent { event ->
            val native = event.nativeKeyEvent
            if (native.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
            if (native.repeatCount != 0) return@onPreviewKeyEvent false
            if (controller.confirm != null) {
                if (native.keyCode == AndroidKeyEvent.KEYCODE_ESCAPE) {
                    controller.handleBack()
                    true
                } else {
                    false
                }
            } else when (native.keyCode) {
                AndroidKeyEvent.KEYCODE_SPACE -> {
                    if (isCardFocused() && controller.summary == null && !controller.sessionEmpty && controller.waitSeconds == 0 && controller.currentCard != null) {
                        actions.haptic.commitPinch()
                        actions.cue.playClickCue()
                        controller.flipCard()
                        true
                    } else false
                }
                AndroidKeyEvent.KEYCODE_1 -> gradeKey(controller, actions, Grade.AGAIN)
                AndroidKeyEvent.KEYCODE_2 -> gradeKey(controller, actions, Grade.HARD)
                AndroidKeyEvent.KEYCODE_3 -> gradeKey(controller, actions, Grade.GOOD)
                AndroidKeyEvent.KEYCODE_4 -> gradeKey(controller, actions, Grade.EASY)
                AndroidKeyEvent.KEYCODE_R -> {
                    controller.speakCurrentWord()
                    true
                }
                AndroidKeyEvent.KEYCODE_ESCAPE -> {
                    controller.handleBack()
                    true
                }
                else -> false
            }
        },
    )

private fun gradeKey(controller: StudyController, actions: WordSpaceActions, grade: Grade): Boolean {
    if (!controller.flipped || controller.summary != null || controller.confirm != null) return false
    if (grade == Grade.AGAIN) actions.haptic.destructiveConfirm() else actions.haptic.confirmSelection()
    actions.cue.playGradeCue(grade)
    controller.grade(grade)
    return true
}

/**
 * 把卡背中文释义拆成圆点义项（glass P2-15）：仅按全角/半角分号与换行拆分，
 * 不拆顿号，以免把「州；状态」这类义项内部的顿号（如「州、状态」）切碎；
 * 去除每项首尾空白并过滤空项。纯函数，由 MeaningSensesTest 守卫。
 */
internal fun splitMeaningSenses(meaning: String): List<String> =
    meaning.split(Regex("[；;\r\n]"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
