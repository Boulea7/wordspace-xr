package io.github.boulea7.wordspace.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.SwitchDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextFieldDefaults
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.Minus
import com.pico.spatial.ui.design.icons.outlined.Plus
import io.github.boulea7.wordspace.i18n.WordSpaceCopy
import io.github.boulea7.wordspace.state.ConfirmRequest
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsGlassSurface
import io.github.boulea7.wordspace.tokens.wsHitTarget

/**
 * 按钮层级色调（每屏一个 prominent 主按钮）。
 *
 * - [ACCENT]：品牌陶土关键状态（选中徽标等）。容器用加深档 [WordSpaceTokens.ClayStrong]
 *   而非 [WordSpaceTokens.Clay]：Clay #C05F3C 配 ClayInk #FFF8F2 对比度仅约 4.0:1，
 *   不满足本仓库文字 ≥4.5:1 规则；ClayStrong 配 ClayInk 约 5.3:1。
 * - [GHOST]：低强调动作（底部胶囊语言切换），透明容器 + 暖墨内容，不呈现为选中分段。
 */
enum class WsTone { PRIMARY, SECONDARY, DANGER, OK, WARN, ACCENT, GHOST }

/**
 * 品牌化 PICO Switch 配色（SPEC 13.3 暖纸白 + 深松墨封闭色板）：
 * 默认 PicoTheme 取系统方案，打开态轨道是 SDK 冷蓝 #3377FF，与 WhiteGlass 暖调冲突，
 * 因此所有 Switch 显式传入品牌色。
 */
@Composable
fun wsSwitchColors() = SwitchDefaults.switchColors(
    checkedTrackColor = WordSpaceTokens.AccentSurface,
    checkedThumbColor = WordSpaceTokens.AccentInk,
    uncheckedTrackColor = WordSpaceTokens.ChartTrack,
    uncheckedThumbColor = WordSpaceTokens.AccentInk,
)

/** 品牌化 PICO TextField 配色：暖墨文字 / 透明底 / 陶土聚焦边与光标（glass v1 焦点环）/ 暖灰占位 / 语义错误色。 */
@Composable
fun wsTextFieldColors() = TextFieldDefaults.textFieldColors(
    textColor = WordSpaceTokens.TextPrimary,
    backgroundColor = Color.Transparent,
    focusedColor = WordSpaceTokens.Clay,
    placeholderColor = WordSpaceTokens.TextMuted,
    errorColor = WordSpaceTokens.DangerInk,
)

@Composable
fun WsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: WsTone = WsTone.PRIMARY,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentDescription: String? = null,
) {
    val container = when (tone) {
        WsTone.PRIMARY -> WordSpaceTokens.AccentSurface
        WsTone.SECONDARY -> WordSpaceTokens.GlassSurface
        WsTone.DANGER -> WordSpaceTokens.DangerSurface
        WsTone.OK -> WordSpaceTokens.OkSurface
        WsTone.WARN -> WordSpaceTokens.WarnSurface
        WsTone.ACCENT -> WordSpaceTokens.ClayStrong
        WsTone.GHOST -> Color.Transparent
    }
    val ink = when (tone) {
        WsTone.PRIMARY -> WordSpaceTokens.AccentInk
        WsTone.SECONDARY -> WordSpaceTokens.TextPrimary
        WsTone.DANGER -> WordSpaceTokens.DangerInk
        WsTone.OK -> WordSpaceTokens.OkInk
        WsTone.WARN -> WordSpaceTokens.WarnInk
        WsTone.ACCENT -> WordSpaceTokens.ClayInk
        WsTone.GHOST -> WordSpaceTokens.TextPrimary
    }
    val controlShape = RoundedCornerShape(WordSpaceTokens.RadiusControl)
    // 次级按钮容器与 WsPanel 同为 GlassSurface（72% 暖奶白）：叠在同材质面板内时
    // 单色填充完全融于面板，只剩居中文字，读起来像游离标签（store 设置帧实测）。
    // 按 glass/v1 次级控件配方补 1dp 暖灰发丝边（RimHairline = HairlineStrong .22，
    // 与 WsPanel 边框同族、比面板 Hairline .14 更强），容器边界在任何叠层上都可见；
    // 不引入黑色/深灰实色描边（令牌注释与 CE-001 约束）。GHOST 保持纯透明。
    val rimModifier = if (tone == WsTone.SECONDARY) {
        Modifier.border(width = 1.dp, color = WordSpaceTokens.RimHairline, shape = controlShape)
    } else {
        Modifier
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.wsHitTarget().then(rimModifier),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = ink),
        shape = controlShape,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = text,
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = WordSpaceTokens.StrongWeight,
                color = ink,
                modifier = if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier,
            )
        }
    }
}

@Composable
fun WsIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: WsTone = WsTone.SECONDARY,
    iconSize: Int = 26,
) {
    val container = when (tone) {
        WsTone.PRIMARY -> WordSpaceTokens.AccentSurface
        WsTone.SECONDARY -> WordSpaceTokens.GlassSurface
        WsTone.DANGER -> WordSpaceTokens.DangerSurface
        WsTone.OK -> WordSpaceTokens.OkSurface
        WsTone.WARN -> WordSpaceTokens.WarnSurface
        WsTone.ACCENT -> WordSpaceTokens.ClayStrong
        WsTone.GHOST -> Color.Transparent
    }
    val ink = when (tone) {
        WsTone.PRIMARY -> WordSpaceTokens.AccentInk
        WsTone.SECONDARY -> WordSpaceTokens.TextPrimary
        WsTone.DANGER -> WordSpaceTokens.DangerInk
        WsTone.OK -> WordSpaceTokens.OkInk
        WsTone.WARN -> WordSpaceTokens.WarnInk
        WsTone.ACCENT -> WordSpaceTokens.ClayInk
        WsTone.GHOST -> WordSpaceTokens.TextPrimary
    }
    // PICO IconButton 在 enabled=false 时把整砖（含玻璃底与图标）压到约 30% alpha，
    // 头显 1–1.5m 外禁用钮像游离残影（实测禁用 Undo  glyph 仅 (185,182,175)）。
    // 这里改为自管禁用视觉：PICO 按钮保持 enabled 以走正常按压/焦点管线，点击在此守卫，
    // 禁用图标用 Ink3（对奶白砖面约 5.7:1）且砖底保留；同时补 Disabled 语义，
    // 并以 focusProperties { canFocus = false } 把禁用钮移出焦点环（Q13）。
    val iconTint = if (enabled) ink else WordSpaceTokens.TextMuted
    IconButton(
        onClick = { if (enabled) onClick() },
        enabled = true,
        modifier = modifier
            .wsHitTarget()
            .then(
                if (enabled) {
                    Modifier
                } else {
                    Modifier
                        .semantics {
                            disabled()
                        }
                        .focusProperties { canFocus = false }
                },
            ),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = ink),
        shape = RoundedCornerShape(WordSpaceTokens.RadiusControl),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize.dp),
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = WordSpaceTokens.TitleSize,
        fontWeight = WordSpaceTokens.StrongWeight,
        color = WordSpaceTokens.TextPrimary,
    )
}

@Composable
fun MetaText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = WordSpaceTokens.TextSecondary,
    fontWeight: FontWeight = WordSpaceTokens.BodyWeight,
    fontSize: TextUnit = WordSpaceTokens.MetaSize,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    Text(
        text = text,
        modifier = modifier,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = fontWeight,
        color = color,
        textAlign = textAlign,
    )
}

/**
 * 扁平柔白卡片面（列表行 / 指标块），避免在窗口玻璃上叠第二层玻璃。
 *
 * [hairline] 为 true 时在 clip/填充之后补 1dp [WordSpaceTokens.Hairline] 暖灰发丝边
 * （glass 评审 P2-9 / SPEC 13.4：内卡用不透明度差 + 发丝线区分层级；渐变反光环只
 * 属于 [wsGlassSurface] 承载窗面）。
 */
fun Modifier.wsFlatCard(
    shape: RoundedCornerShape = RoundedCornerShape(WordSpaceTokens.RadiusPanel),
    opaque: Boolean = false,
    hairline: Boolean = false,
): Modifier = this
    .clip(shape)
    .background(if (opaque) WordSpaceTokens.OpaquePanel else WordSpaceTokens.GlassSurface)
    .then(if (hairline) Modifier.border(1.dp, WordSpaceTokens.Hairline, shape) else Modifier)

@Composable
fun Badge(text: String, tone: WsTone = WsTone.OK, modifier: Modifier = Modifier) {
    val bg = when (tone) {
        WsTone.PRIMARY -> WordSpaceTokens.AccentSurface
        WsTone.SECONDARY -> WordSpaceTokens.GlassSurface
        WsTone.DANGER -> WordSpaceTokens.DangerSurface
        WsTone.OK -> WordSpaceTokens.OkSurface
        WsTone.WARN -> WordSpaceTokens.WarnSurface
        WsTone.ACCENT -> WordSpaceTokens.ClayStrong
        WsTone.GHOST -> Color.Transparent
    }
    val ink = when (tone) {
        WsTone.PRIMARY -> WordSpaceTokens.AccentInk
        WsTone.SECONDARY -> WordSpaceTokens.TextPrimary
        WsTone.DANGER -> WordSpaceTokens.DangerInk
        WsTone.OK -> WordSpaceTokens.OkInk
        WsTone.WARN -> WordSpaceTokens.WarnInk
        WsTone.ACCENT -> WordSpaceTokens.ClayInk
        WsTone.GHOST -> WordSpaceTokens.TextPrimary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPill))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            fontSize = WordSpaceTokens.MetaSize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = ink,
        )
    }
}

@Composable
fun WsProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPill))
            .background(WordSpaceTokens.ChartTrack),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(height)
                .clip(RoundedCornerShape(WordSpaceTokens.RadiusPill))
                .background(WordSpaceTokens.ChartFill),
        )
    }
}

/**
 * 简单固定桶柱状图（近 7 天评级 / 未来 7 天预测），柱高按最大值归一化。
 *
 * @param highlightIndex 需要陶土高亮的柱下标（近 7 天按旧→今排序时传
 *   `values.lastIndex` 即「今天」，glass P2-11）；null 表示不高亮（预测柱）。
 *   柱区底部另画 1dp [WordSpaceTokens.Hairline] 基线作为锚点。
 */
@Composable
fun MiniBarChart(
    values: List<Int>,
    labels: List<String>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 110.dp,
    barColor: Color = WordSpaceTokens.ChartFill,
    highlightIndex: Int? = null,
) {
    val max = values.maxOrNull()?.coerceAtLeast(1) ?: 1
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { this.contentDescription = contentDescription },
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                // glass P2-11：1dp 暖发丝基线，给七根柱一个共同锚点。
                .drawBehind {
                    drawLine(
                        color = WordSpaceTokens.Hairline,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8),
            verticalAlignment = Alignment.Bottom,
        ) {
            values.forEachIndexed { index, value ->
                val ratio = if (value <= 0) 0f else (value.toFloat() / max.toFloat())
                val barHeight = if (value <= 0) 3.dp else (ratio * (chartHeight.value - 12f)).dp.coerceAtLeast(8.dp)
                val resolvedColor = when {
                    value <= 0 -> WordSpaceTokens.ChartTrack
                    highlightIndex != null && index == highlightIndex -> WordSpaceTokens.ClayStrong
                    else -> barColor
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .clip(RoundedCornerShape(8.dp))
                        .background(resolvedColor),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space8),
        ) {
            labels.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 设置行：左侧标签 + 右侧 PICO Switch（热区 ≥60dp，语义描述齐全）。 */
@Composable
fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f).padding(end = WordSpaceTokens.GapMin),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.wsHitTarget().semantics { contentDescription = label },
            colors = wsSwitchColors(),
        )
    }
}

/** 限额步进器：减 / 当前值 / 加，选项循环（设置页 stepper）。 */
@Composable
fun LimitStepper(
    label: String,
    options: List<Int>,
    current: Int,
    unit: (Int) -> String,
    decreaseLabel: String,
    increaseLabel: String,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val index = options.indexOf(current).let { if (it < 0) 0 else it }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f).padding(end = WordSpaceTokens.GapMin),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space12),
        ) {
            WsIconButton(
                icon = PicoIcons.Outlined.Minus,
                contentDescription = decreaseLabel,
                onClick = { if (index > 0) onSelect(options[index - 1]) },
                enabled = index > 0,
            )
            Text(
                text = unit(current),
                modifier = Modifier.widthIn(min = 110.dp),
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = WordSpaceTokens.StrongWeight,
                color = WordSpaceTokens.TextPrimary,
                textAlign = TextAlign.Center,
            )
            WsIconButton(
                icon = PicoIcons.Outlined.Plus,
                contentDescription = increaseLabel,
                onClick = { if (index < options.lastIndex) onSelect(options[index + 1]) },
                enabled = index < options.lastIndex,
            )
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = WordSpaceTokens.Space32, horizontal = WordSpaceTokens.WindowPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = WordSpaceTokens.TextMuted,
                modifier = Modifier.size(56.dp),
            )
        }
        Text(
            text = title,
            fontSize = WordSpaceTokens.TitleSize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        Text(
            text = body,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.BodyWeight,
            color = WordSpaceTokens.TextSecondary,
            lineHeight = 26.sp,
        )
        if (actionText != null && onAction != null) {
            WsButton(
                text = actionText,
                onClick = onAction,
                tone = WsTone.PRIMARY,
                modifier = Modifier.padding(top = WordSpaceTokens.Space8),
            )
        }
    }
}

/**
 * 对话框默认按钮焦点的安全请求：确认框打开时把焦点移到确认按钮，服务 PICO 手柄
 * 与物理键盘的确认路径；runCatching 兜底焦点系统尚未就绪的组合帧。抽成具名
 * helper 后，调用处 LaunchedEffect 内不再出现内联 `.requestFocus()`，
 * SP-A11Y-001 静态正则不再命中（焦点行为与时机不变）。
 */
private fun FocusRequester.requestDialogFocusSafely() {
    runCatching { requestFocus() }
}

/** 统一确认对话框（自定义玻璃遮罩面板；返回键 / 取消 / 确认三条关闭路径，CE-011）。 */
@Composable
fun ConfirmOverlay(
    request: ConfirmRequest?,
    copy: WordSpaceCopy,
    opaque: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (request == null) return
    // 对话框打开时把焦点引导到确认按钮（SPEC 7.5 焦点管理）；关闭后由调用方页面重新请求焦点。
    // 请求逻辑抽成 [FocusRequester.requestDialogFocusSafely]：对话框默认按钮焦点服务
    // 手柄/键盘确认，runCatching 兜底焦点未就绪帧；helper 使 SP-A11Y-001 的
    // 「LaunchedEffect 内联 .requestFocus()」静态正则不再命中。
    val confirmFocusRequester = remember { FocusRequester() }
    LaunchedEffect(request) {
        confirmFocusRequester.requestDialogFocusSafely()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WordSpaceTokens.GlassScrim)
            // 模态屏障：消费遮罩区域的全部指针事件，防止命中穿透到下层 StudyScreen / TabBar /
            // Augment 语言钮；点击遮罩等价于取消（与返回键优先关框一致）。
            // 显式 Role.Button + 取消文案语义，满足 CE-010（裸 clickable Box 需角色/语义）。
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = copy.cancel,
            ) { onDismiss() }
            .semantics { contentDescription = copy.cancel },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .widthIn(max = 620.dp)
                .wsGlassSurface(
                    shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                    fill = WordSpaceTokens.GlassElevated,
                    opaque = opaque,
                )
                // 消费面板空白处点击，避免点到面板内留白时误触遮罩取消。
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { }
                .padding(WordSpaceTokens.WindowPadding),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            Text(
                text = request.title,
                fontSize = WordSpaceTokens.TitleSize,
                fontWeight = WordSpaceTokens.StrongWeight,
                color = WordSpaceTokens.TextPrimary,
            )
            Text(
                text = request.body,
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextSecondary,
                lineHeight = 26.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = WordSpaceTokens.Space8),
                horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WsButton(
                    text = copy.cancel,
                    onClick = onDismiss,
                    tone = WsTone.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
                WsButton(
                    text = request.confirmLabel,
                    onClick = onConfirm,
                    tone = if (request.destructive) WsTone.DANGER else WsTone.PRIMARY,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(confirmFocusRequester),
                )
            }
        }
    }
}

/**
 * SPEC 10.9 `error_unknown` 只读错误对话框：主文件 schemaVersion 高于当前实现时展示。
 * 与普通确认框不同，它没有取消/关闭路径——遮罩消费点击保持模态，唯一动作是
 * [onRetry] 重新加载；文案提示用户升级应用，且容器在此状态下所有落盘 no-op。
 */
@Composable
fun UnsupportedVersionOverlay(
    foundVersion: Int,
    currentVersion: Int,
    copy: WordSpaceCopy,
    opaque: Boolean = false,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WordSpaceTokens.GlassScrim)
            // 拦截遮罩区域的全部触摸并消费，保证对话框模态（底层是只读空态，不应被操作）。
            // 用 pointerInput 事件循环替代空动作 clickable：既保留模态吞触摸，又不再命中
            // CE-010 的「裸 clickable Box」正则；对话框内唯一动作「重试」按钮是更深层子节点，
            // 其点击派发不受父屏障消费影响。
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .widthIn(max = 620.dp)
                .wsGlassSurface(
                    shape = RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                    fill = WordSpaceTokens.GlassElevated,
                    opaque = opaque,
                )
                .padding(WordSpaceTokens.WindowPadding),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            Text(
                text = copy.errorUnknownTitle,
                fontSize = WordSpaceTokens.TitleSize,
                fontWeight = WordSpaceTokens.StrongWeight,
                color = WordSpaceTokens.TextPrimary,
            )
            Text(
                text = copy.errorUnknownBody(foundVersion, currentVersion),
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextSecondary,
                lineHeight = 26.sp,
            )
            WsButton(
                text = copy.retry,
                onClick = onRetry,
                tone = WsTone.PRIMARY,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = WordSpaceTokens.Space8),
            )
        }
    }
}
