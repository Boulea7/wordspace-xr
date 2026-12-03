package io.github.boulea7.wordspace

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.boulea7.wordspace.data.AppContainer
import io.github.boulea7.wordspace.spatial.ZeroHoverBuzzHapticConfiguration
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.StatsBoardWindowContent
import io.github.boulea7.wordspace.ui.WordSpaceRoot
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.LocalControllerHapticConfiguration
import com.pico.spatial.ui.platform.resize.ContainerResizeType

/**
 * 三档大字号（SPEC 15.2：1.0 / 1.15 / 1.3）对所有窗口即时生效。
 *
 * 主窗口 [WordSpaceRoot] 内部已有同样的 LocalDensity 覆盖；第二统计窗口
 * [StatsBoardWindowContent] 原先漏接，设置「特大」时看板仍按系统 fontScale 渲染。
 * 这里抽成共享包装，两个 WindowContainer 统一包裹（主窗口内层覆盖同值，嵌套无害）。
 */
@Composable
fun WordSpaceTextDensity(controller: StudyController, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = LocalDensity.current.density,
            fontScale = controller.textScale.toFloat(),
        ),
    ) {
        content()
    }
}

/**
 * WordSpace Spatial 窗口图（由 [io.github.boulea7.wordspace.platform.WordSpaceApplication]
 * 的 `launch(::wordSpaceApp)` 构建）：
 *
 * 1. [DefaultWindowContainer]：主学习窗口（Manifest 元数据 MainPlanarWindow，1120×680 Planar，
 *    系统材质背景），承载全部五个 Tab 页面、学习会话、引导与单词详情 Subwindow；
 * 2. [WindowContainer] id=[AppContainer.STATS_BOARD_WINDOW_ID]：SPEC 5.2 独立竖版实时统计看板
 *    （520×720 Planar），运行时由主窗口经 `LocalSpatialNavigator.openWindowContainer` 打开，
 *    与主窗口共享 [StudyController.shared]，评级即时同步。
 */
fun wordSpaceApp(scope: SpatialAppScope) = with(scope) {
    DefaultWindowContainer {
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                WordSpaceTextDensity(StudyController.shared) {
                    WordSpaceRoot(controller = StudyController.shared)
                }
            }
        }
    }

    WindowContainer(
        id = AppContainer.STATS_BOARD_WINDOW_ID,
        resizeType = ContainerResizeType.Automatic,
        defaultSize = WindowContainerSize(width = 520.dp, height = 720.dp, depth = 0.dp),
        form = Form.Planar,
        worldScale = WorldScale.Dynamic,
        enableMaterialBackground = true,
    ) {
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                WordSpaceTextDensity(StudyController.shared) {
                    StatsBoardWindowContent(controller = StudyController.shared)
                }
            }
        }
    }
}
