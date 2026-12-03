package io.github.boulea7.wordspace.tokens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * WordSpace WhiteGlass / Cloud Crystal design tokens（docs/SPEC.md 第 13 节）。
 *
 * 由模板 `SpatialTokens` 校准暖白体系扩展而来：
 * - 白色 / 柔白液体玻璃，1dp 渐变反光边（[EdgeLight]），全工程禁止黑色实色描边；
 * - 同心圆角 32（窗口）→ 22（面板）→ 16（控件）；
 * - 热区下限 60dp，控件间距 16dp，破坏性隔离 24dp；
 * - 字阶 Medium 起、最小 15sp，主词 44sp SemiBold。
 */
object WordSpaceTokens {
    // ---- 间距令牌（SPEC 13.5）----
    val Space4: Dp = 4.dp
    val Space8: Dp = 8.dp
    val Space12: Dp = 12.dp
    val GapMin: Dp = 16.dp          // 相邻控件间距
    val CardPadding: Dp = 20.dp
    val WindowPadding: Dp = 24.dp   // 窗口内边距 / SectionGap / DestructiveGap
    val SectionGap: Dp = 24.dp
    val DestructiveGap: Dp = 24.dp
    val Space32: Dp = 32.dp
    val Space40: Dp = 40.dp

    // ---- 热区 / 尺寸 ----
    val HitMin: Dp = 60.dp
    val IconButtonVisual: Dp = 64.dp
    val GradeButtonMinWidth: Dp = 168.dp
    val GradeButtonHeight: Dp = 76.dp
    val StudyCardWidth: Dp = 760.dp
    val StudyCardMinHeight: Dp = 420.dp
    val SubwindowWidth: Dp = 380.dp
    val StatsBoardWidth: Dp = 520.dp
    val StatsBoardHeight: Dp = 720.dp
    val BottomSafeArea: Dp = 96.dp

    // ---- 同心圆角 ----
    val RadiusWindow: Dp = 32.dp
    val RadiusPanel: Dp = 22.dp
    val RadiusControl: Dp = 16.dp
    val RadiusPill: Dp = 999.dp

    // ---- 白色液体玻璃面（半透明暖白，绝不 opaque #fff/#000  slabs）----
    val GlassWindow: Color = Color(0xF4FEFEFD)
    val GlassSurface: Color = Color(0xFFF1F2EF)
    val GlassElevated: Color = Color(0xF3FCFCFB)
    val GlassPill: Color = Color(0xB5E8EEEB)
    /** 大面积底板柔白（页面底）。 */
    val PageBackdrop: Color = Color(0xFFF7F9FC)

    /** 左上 135° 柔光。 */
    val FaceLight = Brush.linearGradient(
        0f to Color.White.copy(alpha = .32f),
        .42f to Color.Transparent,
        .76f to Color.Transparent,
        1f to Color(0x26EDF9F5),
    )

    /** 1dp 渐变反光边 —— 「无黑边」的替代实现。 */
    val EdgeLight = Brush.linearGradient(
        0f to Color.White,
        .16f to Color.White.copy(alpha = .82f),
        .40f to Color.White.copy(alpha = .10f),
        .56f to Color.Transparent,
        .75f to Color.Transparent,
        1f to Color(0x8EF8FFFD),
    )

    /** 实底降级（减少透明度）时的极浅冷灰发丝边（约 10% 墨，非黑边）。 */
    val RimHairline: Color = Color(0x1A0F172A)

    // ---- 文字（暖墨，非纯黑；对比度均 ≥4.5:1）----
    val TextPrimary: Color = Color(0xFF252928)
    val TextSecondary: Color = Color(0xFF4D5551)
    val TextMuted: Color = Color(0xFF58635D)

    // ---- 主行动 / 语义色（SPEC 13.3）----
    val AccentSurface: Color = Color(0xFF303C37)   // 深松墨：主 CTA / 良好
    val AccentInk: Color = Color(0xFFF9FAF8)
    val OkSurface: Color = Color(0xFFE2EEE5)       // 简单
    val OkInk: Color = Color(0xFF325740)
    val WarnSurface: Color = Color(0xFFF7ECD8)     // 困难
    val WarnInk: Color = Color(0xFF7A4E0D)
    val DangerSurface: Color = Color(0xFFF3E6E2)    // 重来
    val DangerInk: Color = Color(0xFF96392F)

    // ---- 图表中性色 ----
    val ChartTrack: Color = Color(0xFFE7EAE6)
    val ChartFill: Color = Color(0xFF303C37)
    val ChartFillSoft: Color = Color(0x66303C37)

    // ---- 字阶（sp；Medium 起）----
    val WordHeroSize = 44.sp
    val WordHeroLongSize = 36.sp
    val WordHeroVeryLongSize = 30.sp
    val HeroMeaningSize = 28.sp
    val DisplaySize = 34.sp
    val TitleSize = 22.sp
    val CardWordSize = 19.sp
    val BodySize = 17.sp
    val MetaSize = 15.sp

    val BodyWeight: FontWeight = FontWeight.Medium
    val StrongWeight: FontWeight = FontWeight.SemiBold

    // ---- 动效（NoBouncy / MediumLow；reduceMotion 时调用方改用淡入）----
    fun <T> contentSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    const val FLIP_DURATION_MS = 320
    const val FADE_DURATION_MS = 150

    /**
     * 翻面后评级输入锁时长（SPEC 7.4：约 160ms，翻转半程换面、背面可见后才允许评级）；
     * reduceMotion 时使用 [FADE_DURATION_MS]（150ms 淡入淡出）。UI 解锁态与控制器权威锁同源。
     */
    const val GRADE_READY_LOCK_MS = 160
}

/** 强制 60×60dp 眼手捏合热区（SP-ERG-001）。 */
fun Modifier.wsHitTarget(): Modifier =
    this.sizeIn(minWidth = WordSpaceTokens.HitMin, minHeight = WordSpaceTokens.HitMin)

/**
 * WordSpace 统一玻璃承载面：浅投影 → clip → 半透暖白 → 左上柔光 → 1dp 渐变反光边。
 *
 * @param opaque 「减少透明度」无障碍降级：实底填充 + 极浅发丝边（无黑色描边）。
 */
fun Modifier.wsGlassSurface(
    shape: Shape = RoundedCornerShape(WordSpaceTokens.RadiusPanel),
    fill: Color = WordSpaceTokens.GlassSurface,
    opaque: Boolean = false,
): Modifier {
    if (opaque) {
        return this
            .clip(shape)
            .background(fill.copy(alpha = 1f))
            .border(width = 1.dp, color = WordSpaceTokens.RimHairline, shape = shape)
    }
    return this
        .shadow(2.dp, shape, clip = false, ambientColor = Color(0x2426312B), spotColor = Color(0x2A26312B))
        .clip(shape)
        .background(fill)
        .background(WordSpaceTokens.FaceLight)
        .border(width = 1.dp, brush = WordSpaceTokens.EdgeLight, shape = shape)
}
