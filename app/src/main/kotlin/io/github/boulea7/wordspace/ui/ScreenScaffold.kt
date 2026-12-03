package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.ArrowLeft
import com.pico.spatial.ui.design.icons.outlined.Computer
import io.github.boulea7.wordspace.i18n.WordSpaceCopy
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsIconButton
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens

/**
 * 页面顶部标题行：标题（34sp SemiBold）+ 右侧两个常驻 60dp 操作
 * （统计窗开关、语言切换），符合 SPEC 5.1 每个页面标题行规范。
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
        WsButton(
            text = copy.otherLanguageName,
            onClick = onLanguageToggle,
            tone = WsTone.PRIMARY,
        )
    }
}

/** 五个一级 Tab 页面的统一骨架：固定标题行 + bounded 滚动内容 + 底部胶囊避让。 */
@Composable
fun TabScreenScaffold(
    title: String,
    copy: WordSpaceCopy,
    statsOpen: Boolean,
    onStatsToggle: () -> Unit,
    onLanguageToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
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
                .verticalScroll(rememberScrollState()),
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
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.SectionGap),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            content = content,
        )
        Spacer(Modifier.height(WordSpaceTokens.BottomSafeArea - 48.dp))
    }
}

/** 页面内分组卡片容器（扁平柔白实底，统一圆角/内边距；不叠渐变玻璃）。 */
@Composable
fun WsPanel(
    modifier: Modifier = Modifier,
    opaque: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .background(if (opaque) Color(0xFFFFFFFF) else WordSpaceTokens.GlassSurface)
            .padding(WordSpaceTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        content = content,
    )
}
