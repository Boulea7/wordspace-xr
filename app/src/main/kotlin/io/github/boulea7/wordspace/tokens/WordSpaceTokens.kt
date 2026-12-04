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
 * WordSpace 白瓷液态玻璃 v1 设计令牌（落地自 `pico-design-lab/glass/v1/tokens.css`
 * 与同目录 `compose/GlassTokens.kt`；产品布局/字阶/热区契约仍以 docs/SPEC.md 第 13 节为准）。
 *
 * 与旧 WhiteGlass/Cloud Crystal 冷灰体系的差异：
 * - 纸面色板改为暖奶油（`#F4F1EA / #FAF8F3 / #FFFDF8`），文字为暖墨（`#23201A …`），
 *   主 CTA 深面是 v1 主按钮的暖近黑 [Ink1] + 奶白 [InkOnDark]，不随强调色反转；
 * - 单一陶土橙 [Clay]（`#C05F3C`）只用于当前阶段点、选中徽标、聚焦边等关键状态；
 * - 玻璃分四层材质：主阅读窗 [GlassWindow]（86% 暖奶白）、强阅读面 [GlassElevated]
 *   （94%，学习卡/对话框）、内卡 [GlassSurface]（72%）、铬件胶囊 [GlassPill]（62%）；
 * - 反光边升级为 1.5dp v1 `--rim-gradient` 停止序列（左上硬高光 → 中段近透明 →
 *   右下暖反弹），全套件没有任何黑色/深灰实色描边；分隔只用暖灰低透明 [Hairline]；
 * - 阴影改为暖棕 tint（`rgba(66,54,38,…)`）的 Compose elevation 映射；
 * - 「减少透明度」降级时 [wsGlassSurface] 用填充 RGB 不透明化得到 v1 同系实底色
 *   （[OpaqueWindow]/[OpaquePanel]）+ 1dp [RimHairline] 暖发丝边。
 *
 * 所有既有屏幕继续引用本对象的历史成员名（[TextPrimary]、[AccentSurface]、
 * [GlassSurface]、[RadiusPanel]、[BodySize] 等），因此换肤不需要重写屏幕结构。
 * 颜色 hex 为 ARGB（`Color(0xAARRGGBB)`），由 CSS `#rrggbb` / `rgba(r,g,b,a)` 1:1 转换。
 */
object WordSpaceTokens {

    // ==================================================================
    // 1. 间距（4dp 基准；历史成员名与取值保持不变，屏幕按名引用）
    //    命名约定：Space<N> 的 N 即 dp 值；Space4 是历史遗留的 4dp 微间距。
    // ==================================================================
    val Space4: Dp = 4.dp          // v1 --sp-1（图标与文字微调）
    val Space8: Dp = 8.dp          // v1 --sp-2
    val Space12: Dp = 12.dp        // v1 --sp-3
    val Space16: Dp = 16.dp        // v1 --sp-4（= [GapMin]）
    val Space20: Dp = 20.dp        // v1 --sp-5（= [CardPadding]）
    val Space24: Dp = 24.dp        // v1 --sp-6（= [WindowPadding]）
    val Space32: Dp = 32.dp        // v1 --sp-8（大区块）
    val Space40: Dp = 40.dp        // v1 --sp-10（页顶留白）
    val Space48: Dp = 48.dp        // v1 --sp-12
    val Space64: Dp = 64.dp        // v1 --sp-16

    val GapMin: Dp = 16.dp          // 相邻控件间距（SP-ERG-002）
    val CardPadding: Dp = 20.dp     // 卡片内边距
    val WindowPadding: Dp = 24.dp   // 窗口内边距 / SectionGap / DestructiveGap
    val SectionGap: Dp = 24.dp
    val DestructiveGap: Dp = 24.dp  // 破坏性操作隔离

    // ---- 热区 / 产品尺寸（SPEC 13.1 契约，保持不变）----
    val HitMin: Dp = 60.dp          // 眼动 + 捏合最小目标（SP-ERG-001）
    val HitSm: Dp = 52.dp
    val HitExpand: Dp = 6.dp        // 48 + 2*6 = 60 透明热区外扩
    val IconButtonVisual: Dp = 64.dp
    val GradeButtonMinWidth: Dp = 168.dp
    val GradeButtonHeight: Dp = 76.dp
    val StudyCardWidth: Dp = 760.dp
    val StudyCardMinHeight: Dp = 420.dp
    val SubwindowWidth: Dp = 380.dp
    val StatsBoardWidth: Dp = 520.dp
    val StatsBoardHeight: Dp = 720.dp
    val BottomSafeArea: Dp = 96.dp

    // ==================================================================
    // 2. 同心圆角（v1：外窗 32 / 面板 24 / 行 18 / 控件 16 / 图标砖 14-15）
    // ==================================================================
    val RadiusWindow: Dp = 32.dp    // 大面板 / 学习卡 / 模态（v1 --r-window）
    val RadiusPanel: Dp = 24.dp     // 面板内卡片 / 分组容器（v1 --r-panel；旧值 22）
    val RadiusRow: Dp = 18.dp       // 列表行（v1 --r-row）
    val RadiusControl: Dp = 16.dp   // 按钮 / 输入框（v1 --r-control）
    val RadiusIcon: Dp = 14.dp      // 图标按钮 / 小磁贴（v1 --r-icon）
    val RadiusTile: Dp = 15.dp      // 语义图标砖（v1 --r-tile）
    val RadiusToast: Dp = 20.dp
    val RadiusBubble: Dp = 20.dp
    val RadiusOrnamentItem: Dp = 22.dp
    val RadiusPill: Dp = 999.dp     // 胶囊 / Ornament / 芯片
    val RimWidth: Dp = 1.5.dp       // v1 --rim-width（反光环宽度）

    // ==================================================================
    // 3. 纸面色板（浅色主题；暖奶油底，避免纯白在彩色透视画面上发飘）
    // ==================================================================
    val Paper0: Color = Color(0xFFF4F1EA)   // 页面兜底纸色（背景缺失时）
    val Paper1: Color = Color(0xFFFAF8F3)   // 最浅奶白
    val Paper2: Color = Color(0xFFFFFDF8)   // 最高亮纸面（模态 / 阅读面）
    val PageBackdrop: Color = Paper0        // 旧成员名：大面积底板柔白

    val Ink1: Color = Color(0xFF23201A)    // 主文字 / 主按钮深面：暖近黑
    val Ink2: Color = Color(0xFF4C463C)    // 次文字
    val Ink3: Color = Color(0xFF6B6354)    // 弱文字（86% 奶白玻璃压最暗房间底 ≥5.5:1）
    val Ink4: Color = Color(0xFF746B5A)    // 占位符（≥4.5:1）
    val InkOnDark: Color = Color(0xFFFBF7EF) // 深底上的文字（主按钮 / 完成节点，两主题恒定）

    // 单一品牌强调：克制的陶土橙，只用于当前阶段、关键状态点、聚焦环与极少量点缀。
    val Clay: Color = Color(0xFFC05F3C)          // v1 --accent
    val ClayStrong: Color = Color(0xFFA84E2E)    // 按压 / 渐变下端
    val ClaySoft: Color = Color(0x1FC05F3C)      // rgba(192,95,60,.12)
    val ClayInk: Color = Color(0xFFFFF8F2)       // 陶土面上的图标/文字

    // 语义色（文字用加深 strong 档保证 4.5:1；soft 为低透明底）
    val Success: Color = Color(0xFF3F7A5B)
    val SuccessStrong: Color = Color(0xFF336349)
    val SuccessSoft: Color = Color(0x213F7A5B)   // rgba(63,122,91,.13)
    val Warning: Color = Color(0xFFB07D2B)
    val WarningSoft: Color = Color(0x24B07D2B)  // rgba(176,125,43,.14)
    val Danger: Color = Color(0xFFB2402F)
    val DangerSoft: Color = Color(0x1FB2402F)     // rgba(178,64,47,.12)

    // 语义图标砖实底（v1 tile-* 色板；评级按钮的柔色底与之同源）
    val TileGreenBg: Color = Color(0xFFE7EDE1)
    val TileGreenInk: Color = Color(0xFF55704A)
    val TileClayBg: Color = Color(0xFFF6E7DC)
    val TileClayInk: Color = Color(0xFFA84E2E)
    val TileRoseBg: Color = Color(0xFFF7E5E0)
    val TileRoseInk: Color = Color(0xFFB05A4E)

    // ==================================================================
    // 4. 玻璃面四层材质（ARGB 由 CSS rgba 1:1 转换；alpha 字节四舍五入）
    // ==================================================================
    val GlassAlphaDefault: Float = 0.86f
    val GlassAlphaMin: Float = 0.55f
    val GlassAlphaMax: Float = 0.96f

    val GlassWindow: Color = Color(0xDBFCFAF5)        // 主阅读窗 rgba(252,250,245,.86)
    val GlassWindowStrong: Color = Color(0xF0FDFBF7)  // 模态 / 详情 rgba(253,251,247,.94)
    val GlassCard: Color = Color(0xB8FFFDF8)           // 面板内卡片 / 行 rgba(255,253,248,.72)
    val GlassPlate: Color = Color(0x94FFFFFF)          // 轻内容层 rgba(255,255,255,.58)
    val GlassCardHover: Color = Color(0xEBFFFEFA)      // rgba(255,254,250,.92)
    val GlassPill: Color = Color(0x9EFAF7F0)           // 底部胶囊 / 铬件 rgba(250,247,240,.62)
    val GlassChrome: Color = Color(0x9EFAF7F0)         // Ornament / Toast / chip
    val GlassChromeStrong: Color = Color(0xCCFDFBF7)   // 略实铬件 rgba(253,251,247,.80)
    val GlassInput: Color = Color(0xA8FFFFFF)          // 输入框 rgba(255,255,255,.66)
    val GlassBubbleIn: Color = Color(0xC7FFFFFF)      // 收到的气泡 rgba(255,255,255,.78)
    val GlassScrim: Color = Color(0x423A3226)         // 模态遮罩 rgba(58,50,38,.26) 暖黑

    // 既有屏幕成员名 → v1 材质 tier（所有屏幕继续按旧名取值，无需改调用点）：
    /** 次级柔白底板 / WsPanel 内卡 / 次级按钮：v1 内卡 tier（72% 暖奶白）。 */
    val GlassSurface: Color = GlassCard
    /** 学习主卡 / 对话框 / 详情子窗：v1 强阅读面 tier（94%）。 */
    val GlassElevated: Color = GlassWindowStrong

    // 降低透明度（无障碍实底）模式的实底色：与 v1 `@supports not(backdrop-filter)`
    // 降级同系；wsGlassSurface(opaque=true) 也会直接把填充 RGB 不透明化。
    val OpaqueWindow: Color = Color(0xFFFCFAF5)
    val OpaquePanel: Color = Color(0xFFFFFDF8)
    val OpaqueCard: Color = Color(0xFFFAF8F3)

    // 玻璃内分隔线 / 轨道：暖灰低透明，绝不用黑色描边
    val Hairline: Color = Color(0x245E5240)          // rgba(94,82,64,.14)
    val HairlineStrong: Color = Color(0x385E5240)     // rgba(94,82,64,.22)
    val Track: Color = Color(0x215E5240)              // rgba(94,82,64,.13)
    /** 实底 / 高对比降级时的 1dp 暖灰发丝边（约 22% 暖墨，非黑边）。 */
    val RimHairline: Color = HairlineStrong

    // ==================================================================
    // 5. 既有屏幕语义成员 → v1 令牌映射（成员名不变，取值整体换肤）
    // ==================================================================
    /** 主文字：v1 [Ink1] 暖近黑（旧冷墨 #252928 退役）。 */
    val TextPrimary: Color = Ink1
    /** 次文字：v1 [Ink2]。 */
    val TextSecondary: Color = Ink2
    /** 弱文字 / 说明：v1 [Ink3]（二次加深档）。 */
    val TextMuted: Color = Ink3
    val TextPlaceholder: Color = Ink4

    /**
     * 主 CTA 深面：映射 v1 `.gk-btn--primary` 的暖近黑 [Ink1] + 奶白 [AccentInk]。
     * 注意主按钮不是陶土色——陶土 [Clay] 是克制的状态强调；每屏唯一 prominent
     * 深色主按钮的层级契约（SPEC 13.3 / lint CE-014）保持不变。
     */
    val AccentSurface: Color = Ink1
    val AccentInk: Color = InkOnDark
    /** v1 主按钮同系微渐变两端（需要渐变背景时使用；PICO Button 单色容器取 [AccentSurface]）。 */
    val PrimaryButtonTop: Color = Color(0xFF2E2920)
    val PrimaryButtonBottom: Color = Color(0xFF1D1A14)

    // 评级四档语义面/字（GradeButton、Badge、统计分布条共用）：
    /** 简单 = 沉静桉绿：v1 success-strong 字 + 柔绿图标砖底。 */
    val OkSurface: Color = TileGreenBg
    val OkInk: Color = SuccessStrong
    /** 困难 = 暖琥珀：v1 warning-soft 的实底复合色 + 加深琥珀字（正文对比 ≥4.5:1）。 */
    val WarnSurface: Color = Color(0xFFF7ECD8)
    val WarnInk: Color = Color(0xFF7A4E0D)
    /** 重来 = 暖陶粉：v1 tile-rose 底 + 加深砖红字。 */
    val DangerSurface: Color = TileRoseBg
    val DangerInk: Color = Color(0xFF96392F)

    // 图表 / 进度中性色：轨道用 v1 track 复合到暖纸面上的不透明暖灰（保证 Switch/
    // 进度槽/空柱在任何叠层上都可见），填充用暖墨（v1 进度条深色填充）。
    val ChartTrack: Color = Color(0xFFE6E1D8)
    /** 热力图 0 档空格 / 图例首块：比 [ChartTrack] 略深的暖灰，保证 0 格在暖纸面上可辨（glass P2-12）。 */
    val HeatEmpty: Color = Color(0xFFE2DCD0)
    val ChartFill: Color = Ink1
    val ChartFillSoft: Color = Color(0x6623201A)

    // ==================================================================
    // 6. 光学画笔：表面打光 + 1.5dp 反光渐变边（v1 rim/face-light 停止序列）
    // ==================================================================
    /** 面板表面打光：左上柔光箱 + 右下暖色环境反弹（CSS 双径向光的 Compose 线性近似）。 */
    val FaceLight: Brush = Brush.linearGradient(
        0.00f to Color.White.copy(alpha = 0.90f),
        0.42f to Color.White.copy(alpha = 0.10f),
        0.56f to Color.Transparent,
        1.00f to Color(0x40FFF0DB), // rgba(255,240,219,.40) 右下暖反弹
    )

    /**
     * 1.5dp 渐变反光边 —— v1 `--rim-gradient`（138°）的同序停止点：
     * 左上近白硬高光 → 中段近透明 → 右下暖白环境反弹。它是光，不是边框；
     * 不支持 mask 挖环的平台上由 [wsGlassSurface] 的描边渐变本身承担。
     */
    val EdgeLight: Brush = Brush.linearGradient(
        0.00f to Color(0xFAFFFFFF), // rgba(255,255,255,.98)
        0.14f to Color(0xB8FFFFFF), // .72
        0.38f to Color(0x2EFFFFFF), // .18
        0.52f to Color(0x0DFFFFFF), // .05 中段近透明
        0.74f to Color(0x4DFFFFFF), // .30
        1.00f to Color(0xD1FFFFFF), // .82 右下收光
    )

    /** 暗色主题预留反光边（WordSpace 当前只有浅色主题；无主题切换入口）。 */
    val EdgeLightDark: Brush = Brush.linearGradient(
        0.00f to Color(0x8CFFFAF0),
        0.16f to Color(0x4DFFFAF0),
        0.40f to Color(0x14FFFAF0),
        0.54f to Color(0x0AFFFAF0),
        0.76f to Color(0x29FFFAF0),
        1.00f to Color(0xABFFFAF0),
    )

    // ==================================================================
    // 7. 阴影：v1 三层暖调 CSS 阴影 → Compose elevation + 暖 tint 映射
    //    （Compose shadow 的模糊/偏移由 elevation 驱动，颜色取最强层暖棕）。
    // ==================================================================
    val ShadowTint: Color = Color(0x4D423626)          // rgba(66,54,38,.30)
    val ShadowTintSoft: Color = Color(0x26423626)      // rgba(66,54,38,.15)
    val ShadowAccentTint: Color = Color(0x8CA84E2E)     // rgba(168,78,46,.55)
    val ShadowPanelElevation: Dp = 8.dp
    val ShadowFloatElevation: Dp = 8.dp
    val ShadowChromeElevation: Dp = 6.dp
    val ShadowControlElevation: Dp = 4.dp
    val ShadowPressElevation: Dp = 1.dp
    val ShadowThumbElevation: Dp = 3.dp

    // ==================================================================
    // 8. 字阶
    //    WordSpace 空间阅读阶（SPATIAL_API_NOTES §4.2 / lint CE-002）：
    //    正文 17sp Medium、辅助 15sp Medium，避免 Micro-OLED 细字重闪烁；
    //    三档大字号通过 LocalDensity.fontScale(1.0/1.15/1.3) 等比放大。
    //    Glass*Size 是 v1 Web 字阶原值，供新组件对照使用。
    // ==================================================================
    val WordHeroSize = 44.sp
    val WordHeroLongSize = 36.sp
    val WordHeroVeryLongSize = 30.sp
    val HeroMeaningSize = 28.sp
    val DisplaySize = 34.sp
    val TitleSize = 22.sp
    val CardWordSize = 19.sp
    val BodySize = 17.sp
    val MetaSize = 15.sp

    val GlassDisplaySize = 34.sp
    val GlassTitleSize = 23.sp
    val GlassTitleSmSize = 19.sp
    val GlassBodySize = 16.sp
    val GlassBodySmSize = 15.sp
    val GlassMetaSize = 13.5.sp
    val GlassCaptionSize = 12.sp
    val BadgeSize = 11.sp

    val BodyWeight: FontWeight = FontWeight.Medium
    val StrongWeight: FontWeight = FontWeight.SemiBold
    val WeightRegular: FontWeight = FontWeight.Normal
    val WeightMedium: FontWeight = FontWeight.Medium
    val WeightSemibold: FontWeight = FontWeight.SemiBold
    val WeightBold: FontWeight = FontWeight.Bold

    // ---- 动效（SPEC 13.6：统一 NoBouncy / MediumLow；reduceMotion 时调用方改淡入）----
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

    /**
     * 切卡入场动画时长（SPEC 7.4：评级后卡片以过渡动画切到下一张）：新卡正面淡入 +
     * 小幅上移，总时长 ≤250ms；reduceMotion 时退化为 [FADE_DURATION_MS] 的纯淡入。
     */
    const val CARD_ENTER_DURATION_MS = 220

    /** 切卡入场的小幅上移距离。 */
    val CardEnterSlideDp: Dp = 12.dp
}

/** 强制 60×60dp 眼手捏合热区（SP-ERG-001）。 */
fun Modifier.wsHitTarget(): Modifier =
    this.sizeIn(minWidth = WordSpaceTokens.HitMin, minHeight = WordSpaceTokens.HitMin)

/**
 * WordSpace 统一白瓷液态玻璃承载面（glass/v1 材质配方）：
 * 暖调投影 → clip → 暖奶白半透填充 → [WordSpaceTokens.FaceLight] 左上柔光/右下暖反弹 →
 * 1.5dp [WordSpaceTokens.EdgeLight] 渐变反光边（光边，全工程禁止黑色/深灰实色描边）。
 *
 * @param shape 同心圆角形状，默认面板半径 [WordSpaceTokens.RadiusPanel]
 * @param fill 玻璃填充色（主窗 [WordSpaceTokens.GlassWindow]、强面
 *   [WordSpaceTokens.GlassElevated]、铬件 [WordSpaceTokens.GlassPill]）
 * @param opaque 「减少透明度」无障碍降级：填充取实底（`fill.copy(alpha = 1f)`，
 *   得到 v1 同系暖纸实色）+ 1dp [WordSpaceTokens.RimHairline] 暖发丝边
 * @param rim 反光边画笔（浅色 [WordSpaceTokens.EdgeLight] / 暗色 [WordSpaceTokens.EdgeLightDark]）
 * @param faceLight 表面打光画笔
 * @param elevation 暖调阴影 elevation
 * @param shadowTint 阴影暖 tint（ambient + spot 同色）
 */
fun Modifier.wsGlassSurface(
    shape: Shape = RoundedCornerShape(WordSpaceTokens.RadiusPanel),
    fill: Color = WordSpaceTokens.GlassSurface,
    opaque: Boolean = false,
    rim: Brush = WordSpaceTokens.EdgeLight,
    faceLight: Brush = WordSpaceTokens.FaceLight,
    elevation: Dp = WordSpaceTokens.ShadowPanelElevation,
    shadowTint: Color = WordSpaceTokens.ShadowTint,
): Modifier {
    if (opaque) {
        return this
            .clip(shape)
            .background(fill.copy(alpha = 1f))
            .border(width = 1.dp, color = WordSpaceTokens.RimHairline, shape = shape)
    }
    return this
        .shadow(elevation, shape, clip = false, ambientColor = shadowTint, spotColor = shadowTint)
        .clip(shape)
        .background(fill)
        .background(faceLight)
        .border(width = WordSpaceTokens.RimWidth, brush = rim, shape = shape)
}
