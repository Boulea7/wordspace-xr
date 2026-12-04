package io.github.boulea7.wordspace.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.ArrowLeft
import com.pico.spatial.ui.design.icons.outlined.Computer
import io.github.boulea7.wordspace.i18n.WordSpaceCopy
import io.github.boulea7.wordspace.ui.components.WsIconButton
import io.github.boulea7.wordspace.ui.components.WsIcons
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens

/**
 * 页面顶部标题行：标题（34sp SemiBold）+ 右侧两个常驻 60dp 中性图标操作
 * （统计窗开关、语言切换自绘 globe 矢量），符合 SPEC 5.1 每个页面标题行规范。
 * 语言切换不再使用深松墨 PRIMARY 文字钮，避免与页面真正的主 CTA 争夺层级。
 */
@Composable
fun WsTopBar(
    title: String,
    copy: WordSpaceCopy,
    statsOpen: Boolean,
    onStatsToggle: () -> Unit,
    onLanguageToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = WordSpaceTokens.DisplaySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        WsIconButton(
            icon = PicoIcons.Outlined.Computer,
            contentDescription = if (statsOpen) copy.closeStatsWindow else copy.openStatsWindow,
            onClick = onStatsToggle,
            tone = WsTone.SECONDARY,
        )
        WsIconButton(
            icon = WsIcons.Globe,
            contentDescription = copy.otherLanguageName,
            onClick = onLanguageToggle,
            tone = WsTone.SECONDARY,
        )
    }
}

/**
 * 五个一级 Tab 页面的统一骨架：固定标题行 + bounded 滚动内容 + 底部胶囊避让。
 *
 * [initialScrollDp] 仅用于 JVM 截图测试把长页面停在能展示全部关键卡片的位置
 * （与生产 `rememberScrollState` 的初始滚动等价；生产调用一律取默认 0）。
 */
@Composable
fun TabScreenScaffold(
    title: String,
    copy: WordSpaceCopy,
    statsOpen: Boolean,
    onStatsToggle: () -> Unit,
    onLanguageToggle: () -> Unit,
    initialScrollDp: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val initialScrollPx = with(LocalDensity.current) { initialScrollDp.toPx().toInt() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Q9 / SPEC 7.5：五个 Tab 页统一 S 键开关实时统计窗。仅响应首次 ACTION_DOWN
            // （忽略长按重复）；五个 Tab 页均无文本输入框（词库详情搜索框在
            // SubRouteScaffold 子路由内，不在本树），确认框是 WordSpaceRoot 层兄弟
            // overlay、打开时焦点不在 Tab 树，因此不会误触打字或对话框。
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_DOWN &&
                    native.repeatCount == 0 &&
                    native.keyCode == AndroidKeyEvent.KEYCODE_S
                ) {
                    onStatsToggle()
                    true
                } else {
                    false
                }
            },
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.SectionGap),
    ) {
        WsTopBar(
            title = title,
            copy = copy,
            statsOpen = statsOpen,
            onStatsToggle = onStatsToggle,
            onLanguageToggle = onLanguageToggle,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(initial = initialScrollPx)),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            content = content,
        )
        Spacer(Modifier.height(WordSpaceTokens.BottomSafeArea - 48.dp))
    }
}

/** 子路由（词库详情 / 卡片详情 / 导入）骨架：返回按钮 + 标题 + bounded 滚动。 */
@Composable
fun SubRouteScaffold(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    /**
     * 仅用于 JVM 截图测试把长子路由停在能展示关键卡片的位置
     * （与生产 `rememberScrollState` 的初始滚动等价；生产调用一律取默认 0）。
     */
    initialScrollDp: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val initialScrollPx = with(LocalDensity.current) { initialScrollDp.toPx().toInt() }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.SectionGap),
    ) {
        SubRouteHeader(title = title, backLabel = backLabel, onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(initial = initialScrollPx)),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            content = content,
        )
        Spacer(Modifier.height(WordSpaceTokens.BottomSafeArea - 48.dp))
    }
}

/** 子路由顶部行：60dp 返回图标钮 + 标题（供需要自定义正文滚动/懒加载布局的路由复用）。 */
@Composable
fun SubRouteHeader(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        WsIconButton(
            icon = PicoIcons.Outlined.ArrowLeft,
            contentDescription = backLabel,
            onClick = onBack,
            tone = WsTone.SECONDARY,
        )
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = WordSpaceTokens.TitleSize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
    }
}

/**
 * 页面内分组卡片容器（glass v1 内卡材质：72% 暖奶白 + 1dp 暖灰发丝边，
 * 统一圆角/内边距；不叠渐变玻璃与反光环——反光环只属于 [wsGlassSurface] 承载面）。
 * [opaque] 为「减少透明度」降级：实底暖纸 + 略强发丝边。
 */
@Composable
fun WsPanel(
    modifier: Modifier = Modifier,
    opaque: Boolean = false,
    /** 卡片内边距；默认统一 [WordSpaceTokens.CardPadding]（20dp）。个别高密度
     *  证据帧（如设置「数据与隐私」卡新增导入说明行后）可局部收紧到 Space12，
     *  使整张卡仍能完整落进 428dp 滚动视口；其余调用点保持默认。 */
    contentPadding: Dp = WordSpaceTokens.CardPadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(WordSpaceTokens.RadiusPanel)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (opaque) WordSpaceTokens.OpaquePanel else WordSpaceTokens.GlassSurface)
            .border(
                width = 1.dp,
                color = if (opaque) WordSpaceTokens.RimHairline else WordSpaceTokens.Hairline,
                shape = shape,
            )
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        content = content,
    )
}
