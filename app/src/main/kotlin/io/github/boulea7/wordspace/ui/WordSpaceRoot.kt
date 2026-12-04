package io.github.boulea7.wordspace.ui

import android.os.Bundle
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.LocalContentColor
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Gear
import com.pico.spatial.ui.design.icons.filled.Grid
import com.pico.spatial.ui.design.icons.outlined.Book
import com.pico.spatial.ui.design.icons.outlined.Home
import com.pico.spatial.ui.design.icons.outlined.List
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.design.windows.TabBar
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.ViewPoint
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.wordspace.data.AppContainer
import io.github.boulea7.wordspace.core.WordSpaceData
import io.github.boulea7.wordspace.spatial.WsCuePort
import io.github.boulea7.wordspace.spatial.WsHapticPort
import io.github.boulea7.wordspace.spatial.rememberSpatialAudioCuePlayer
import io.github.boulea7.wordspace.spatial.rememberSpatialHapticFeedback
import io.github.boulea7.wordspace.state.SubRoute
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.state.WSRoute
import io.github.boulea7.wordspace.ui.components.ConfirmOverlay
import io.github.boulea7.wordspace.ui.components.UnsupportedVersionOverlay
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsIcons
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsGlassSurface

/** 跨屏幕共享的刻意反馈与第二窗口动作（触觉/音效只在提交时触发）。 */
class WordSpaceActions(
    val haptic: WsHapticPort,
    val cue: WsCuePort,
    val openStatsBoard: () -> Unit,
    val closeStatsBoard: () -> Unit,
) {
    fun toggleStats(controller: StudyController) {
        if (controller.statsBoardOpen) closeStatsBoard() else openStatsBoard()
    }

    fun toggleLanguage(controller: StudyController) {
        haptic.confirmSelection()
        cue.playSelectionCue()
        controller.toggleLanguage()
    }
}

/**
 * 底部状态胶囊的纯 Compose 内容（状态文案 + 语言快捷切换）。
 *
 * 生产路径由 [WordSpaceRoot] 的 Spatial `Augment` 装饰器托管；JVM 截图测试
 * 直接渲染本 composable 作为底部覆盖层，因此这棵树不包含任何 Spatial 宿主
 * API（Augment / navigator / 触觉 locals），但与面板内的真实胶囊完全同构。
 */
@Composable
internal fun StatusCapsuleContent(
    controller: StudyController,
    onToggleLanguage: () -> Unit,
) {
    Row(
        modifier = Modifier
            .wsGlassSurface(
                shape = RoundedCornerShape(WordSpaceTokens.RadiusPill),
                fill = WordSpaceTokens.GlassPill,
                opaque = controller.opaqueSurfaces,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Text(
            text = if (controller.loaded) controller.status else controller.copy.loading,
            modifier = Modifier.padding(end = WordSpaceTokens.Space8),
            fontSize = WordSpaceTokens.MetaSize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
            maxLines = 2,
        )
        // SPEC 5.1：学习页只保留顶部标题行那一组语言切换；会话（学习/等待/总结/空态）
        // 期间隐藏胶囊内的语言钮，避免同一动作两个等权重深色按钮争夺层级。
        // loaded 门禁（评审 core#1）：首载回调完成前控制器持有占位空库，
        // 胶囊在 MainContent 的 loaded 加载门之外始终组合，必须一并禁用，
        // 否则冷启动大库加载窗口内点语言钮会把占位快照强制落盘。
        // 语言切换用低强调 ghost 样式：透明容器 + 线性 globe + 目标语言名，与顶栏
        // globe 图标钮同一动作语言。旧的 SECONDARY 实色玻璃容器在 62% 胶囊上像一块
        // 「当前选中 English」分段，而文案实际是目标语言（中文界面显示 English），语义相反。
        // 首启引导期间隐藏胶囊内重复语言入口：引导顶行已有一个等权语言 WsButton
        // （评审问题 8：同一动作两个入口争夺层级）；截图宿主 todayController 不跑
        // load()，onboardingVisible 恒为 false，既有今日帧胶囊不受影响。
        if (!controller.sessionActive && controller.loaded && !controller.onboardingVisible) {
            WsButton(
                text = controller.copy.otherLanguageName,
                onClick = onToggleLanguage,
                tone = WsTone.GHOST,
                leadingIcon = WsIcons.Globe,
            )
        }
    }
}

/**
 * 主窗口根组合：白色液体玻璃主面 + 前导 5 项 [TabBar]（唯一导航权威）+
 * 底部 Augment 状态胶囊（状态 + 语言快捷切换）+ 单词详情 Subwindow + 确认对话框遮罩。
 * 所有屏幕与第二窗口共享 [StudyController.shared]。
 */
@Composable
fun WordSpaceRoot(controller: StudyController) {
    val haptic = rememberSpatialHapticFeedback()
    val cue = rememberSpatialAudioCuePlayer()
    val navigator = LocalSpatialNavigator.current

    val actions = remember(haptic, cue, navigator, controller) {
        WordSpaceActions(
            haptic = haptic,
            cue = cue,
            openStatsBoard = {
                runCatching {
                    navigator.openWindowContainer(
                        AppContainer.STATS_BOARD_WINDOW_ID,
                        AppContainer.STATS_BOARD_WINDOW_ID,
                        Bundle(),
                    )
                }
                controller.updateStatsBoardOpen(true)
                controller.showStatus(controller.copy.openStatsWindow)
            },
            closeStatsBoard = {
                runCatching {
                    navigator.closeWindowContainer(
                        AppContainer.STATS_BOARD_WINDOW_ID,
                        AppContainer.STATS_BOARD_WINDOW_ID,
                    )
                }
                controller.updateStatsBoardOpen(false)
            },
        )
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val followPoints = remember(isRtl) {
        setOf(ViewPoint.Front, if (isRtl) ViewPoint.Right else ViewPoint.Left)
    }

    CompositionLocalProvider(
        LocalDensity provides Density(
            density = LocalDensity.current.density,
            fontScale = controller.textScale.toFloat(),
        ),
    ) {
        // Q2：确认框是本 Box 的兄弟 overlay（ConfirmOverlay），打开后焦点在框内按钮，
        // StudyScreen 根的 onPreviewKeyEvent 不在派发链上；根层统一拦截 Esc 关闭确认框。
        // 根预览先于子树派发，消费后 StudyScreen 内同名分支不会双触发。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    if (native.action == AndroidKeyEvent.ACTION_DOWN &&
                        native.repeatCount == 0 &&
                        controller.confirm != null &&
                        native.keyCode == AndroidKeyEvent.KEYCODE_ESCAPE
                    ) {
                        controller.handleBack()
                        true
                    } else {
                        false
                    }
                },
        ) {
            // 1. 主 Cloud Crystal / WhiteGlass 内容面
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(WordSpaceTokens.WindowPadding)
                    .wsGlassSurface(
                        shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                        fill = WordSpaceTokens.GlassWindow,
                        opaque = controller.opaqueSurfaces,
                    )
                    .padding(WordSpaceTokens.WindowPadding),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    MainContent(controller, actions)
                }
            }

            // 2. 前导原生垂直 TabBar（5 个一级目的地，单一导航权威 CE-012）
            TabBar(followViewpoints = followPoints) {
                item(
                    selected = controller.route == WSRoute.TODAY,
                    onClick = {
                        haptic.confirmSelection()
                        cue.playSelectionCue()
                        controller.selectRoute(WSRoute.TODAY)
                    },
                    modifier = Modifier.semantics {
                        contentDescription = controller.copy.a11yTab(controller.copy.navToday)
                        role = Role.Tab
                    },
                    mainContent = {
                        Icon(
                            imageVector = PicoIcons.Outlined.Home,
                            contentDescription = controller.copy.navToday,
                            tint = LocalContentColor.current,
                        )
                    },
                    supportContent = { Text(text = controller.copy.navToday) },
                )
                item(
                    selected = controller.route == WSRoute.DECKS,
                    onClick = {
                        haptic.confirmSelection()
                        cue.playSelectionCue()
                        controller.selectRoute(WSRoute.DECKS)
                    },
                    modifier = Modifier.semantics {
                        contentDescription = controller.copy.a11yTab(controller.copy.navDecks)
                        role = Role.Tab
                    },
                    mainContent = {
                        Icon(
                            imageVector = PicoIcons.Outlined.Book,
                            contentDescription = controller.copy.navDecks,
                            tint = LocalContentColor.current,
                        )
                    },
                    supportContent = { Text(text = controller.copy.navDecks) },
                )
                item(
                    selected = controller.route == WSRoute.MISTAKES,
                    onClick = {
                        haptic.confirmSelection()
                        cue.playSelectionCue()
                        controller.selectRoute(WSRoute.MISTAKES)
                    },
                    modifier = Modifier.semantics {
                        contentDescription = controller.copy.a11yTab(controller.copy.navMistakes)
                        role = Role.Tab
                    },
                    mainContent = {
                        Icon(
                            imageVector = PicoIcons.Outlined.List,
                            contentDescription = controller.copy.navMistakes,
                            tint = LocalContentColor.current,
                        )
                    },
                    supportContent = { Text(text = controller.copy.navMistakes) },
                )
                item(
                    selected = controller.route == WSRoute.STATS,
                    onClick = {
                        haptic.confirmSelection()
                        cue.playSelectionCue()
                        controller.selectRoute(WSRoute.STATS)
                    },
                    modifier = Modifier.semantics {
                        contentDescription = controller.copy.a11yTab(controller.copy.navStats)
                        role = Role.Tab
                    },
                    mainContent = {
                        Icon(
                            imageVector = PicoIcons.Filled.Grid,
                            contentDescription = controller.copy.navStats,
                            tint = LocalContentColor.current,
                        )
                    },
                    supportContent = { Text(text = controller.copy.navStats) },
                )
                item(
                    selected = controller.route == WSRoute.SETTINGS,
                    onClick = {
                        haptic.confirmSelection()
                        cue.playSelectionCue()
                        controller.selectRoute(WSRoute.SETTINGS)
                    },
                    modifier = Modifier.semantics {
                        contentDescription = controller.copy.a11yTab(controller.copy.navSettings)
                        role = Role.Tab
                    },
                    mainContent = {
                        Icon(
                            imageVector = PicoIcons.Filled.Gear,
                            contentDescription = controller.copy.navSettings,
                            tint = LocalContentColor.current,
                        )
                    },
                    supportContent = { Text(text = controller.copy.navSettings) },
                )
            }

            // 3. 底部浮动玻璃状态胶囊（永不在顶部锚定）。胶囊内部是无 Spatial
            //    宿主依赖的 [StatusCapsuleContent]，JVM 截图测试把同一棵树作为
            //    底部覆盖层渲染；生产路径仍由原生 Augment 装饰器托管。
            Augment(
                anchor = NormalizedPoint3D.Bottom,
                alignment = AugmentContentAlignment.TopCenter,
                offset = DpOffset3D(x = 0.dp, y = (-24).dp, z = 24.dp),
                followViewpoints = followPoints,
                cornerRadius = WordSpaceTokens.RadiusPill,
                enableMaterialBackground = !controller.opaqueSurfaces,
            ) {
                StatusCapsuleContent(
                    controller = controller,
                    onToggleLanguage = { actions.toggleLanguage(controller) },
                )
            }

            // 4. 单词详情右侧 Subwindow（跟随当前卡；返回优先关闭）
            if (controller.wordDetailOpen) {
                Subwindow(
                    followViewpoints = followPoints,
                    placement = SubwindowPlacement.Right,
                    focusable = true,
                ) {
                    WordDetailSubwindowContent(
                        controller = controller,
                        actions = actions,
                        onClose = { controller.updateWordDetailOpen(false) },
                    )
                }
            }

            // 5. 统一确认对话框（最上层；返回键优先关闭）
            ConfirmOverlay(
                request = controller.confirm,
                copy = controller.copy,
                opaque = controller.opaqueSurfaces,
                onDismiss = controller::dismissConfirm,
                onConfirm = controller::confirmDialogAction,
            )

            // 6. SPEC 10.9 高版本 schema 只读错误态（模态 error_unknown + 重试；
            //    容器在此状态下所有落盘 no-op，不会破坏高版本数据）。
            val unsupportedVersion = controller.unsupportedVersion
            if (unsupportedVersion != null) {
                UnsupportedVersionOverlay(
                    foundVersion = unsupportedVersion,
                    currentVersion = WordSpaceData.CURRENT_SCHEMA,
                    copy = controller.copy,
                    opaque = controller.opaqueSurfaces,
                    onRetry = controller::retryLoad,
                )
            }
        }
    }
}

@Composable
private fun MainContent(controller: StudyController, actions: WordSpaceActions) {
    if (!controller.loaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            ) {
                Text(
                    text = controller.copy.appName,
                    fontSize = WordSpaceTokens.DisplaySize,
                    fontWeight = WordSpaceTokens.StrongWeight,
                    color = WordSpaceTokens.TextPrimary,
                )
                Text(
                    text = controller.copy.loading,
                    fontSize = WordSpaceTokens.BodySize,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextSecondary,
                )
            }
        }
        return
    }

    val sub = controller.subRoute
    when {
        sub is SubRoute.Import -> ImportWizardScreen(controller, actions)
        sub is SubRoute.DeckDetail -> DeckDetailScreen(controller, actions, sub.deckId)
        sub is SubRoute.CardDetail -> CardDetailScreen(controller, actions, sub.cardId)
        sub is SubRoute.Legal -> LegalScreen(controller, actions, sub.doc)
        controller.onboardingVisible -> OnboardingScreen(controller, actions)
        controller.sessionActive -> StudyScreen(controller, actions)
        else -> AnimatedContent(
            targetState = controller.route,
            transitionSpec = {
                fadeIn(WordSpaceTokens.contentSpring()) togetherWith
                    fadeOut(WordSpaceTokens.contentSpring())
            },
            label = "routeTransition",
        ) { route ->
            when (route) {
                WSRoute.TODAY -> TodayScreen(controller, actions)
                WSRoute.DECKS -> DecksScreen(controller, actions)
                WSRoute.MISTAKES -> MistakesScreen(controller, actions)
                WSRoute.STATS -> StatsScreen(controller, actions)
                WSRoute.SETTINGS -> SettingsScreen(controller, actions)
            }
        }
    }
}
