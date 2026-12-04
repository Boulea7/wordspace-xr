package io.github.boulea7.wordspace.ui.components

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import io.github.boulea7.wordspace.tokens.WordSpaceTokens

/**
 * WordSpace 自绘线性图标（SPEC 13.4 铁律 5：PICO 图标集没有 globe / Close(X)，
 * 按规范自绘 24dp 线性矢量，描边 1.8–2dp、圆角端点）。
 *
 * 描边使用 v1 暖墨令牌 [WordSpaceTokens.TextPrimary]；调用方通过 `Icon(tint = …)`
 * 着色（与 PICO 图标同一用法，tint 会覆盖矢量描边色）。
 */
object WsIcons {

    /** 24dp 线性地球：外圆 + 经线椭圆 + 赤道线，用于语言切换（SPEC 5.1）。 */
    val Globe: ImageVector by lazy {
        ImageVector.Builder(
            name = "WsGlobe",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(
            fill = null,
            stroke = SolidColor(WordSpaceTokens.TextPrimary),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // 外圆（两段半圆弧）。
            moveTo(3.2f, 12f)
            arcTo(8.8f, 8.8f, 0f, false, true, 20.8f, 12f)
            arcTo(8.8f, 8.8f, 0f, false, true, 3.2f, 12f)
            close()
            // 经线（竖直椭圆）。
            moveTo(12f, 3.2f)
            arcTo(4.1f, 8.8f, 0f, false, true, 12f, 20.8f)
            arcTo(4.1f, 8.8f, 0f, false, true, 12f, 3.2f)
            close()
            // 赤道。
            moveTo(3.6f, 12f)
            lineTo(20.4f, 12f)
        }.build()
    }

    /** 24dp 线性关闭 X（PICO 6.3.4 图标集无 Close/ X）。 */
    val Close: ImageVector by lazy {
        ImageVector.Builder(
            name = "WsClose",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(
            fill = null,
            stroke = SolidColor(WordSpaceTokens.TextPrimary),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }.build()
    }

    /** 24dp 线性下载/导出：向下箭头 + 底部托盘，用于设置页「导出学习数据」。 */
    val Download: ImageVector by lazy {
        ImageVector.Builder(
            name = "WsDownload",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(
            fill = null,
            stroke = SolidColor(WordSpaceTokens.TextPrimary),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // 箭头竖杆与箭头头。
            moveTo(12f, 4f)
            lineTo(12f, 14f)
            moveTo(7.5f, 10.5f)
            lineTo(12f, 15f)
            lineTo(16.5f, 10.5f)
            // 底部托盘。
            moveTo(4.5f, 15.5f)
            lineTo(4.5f, 19f)
            lineTo(19.5f, 19f)
            lineTo(19.5f, 15.5f)
        }.build()
    }
}
