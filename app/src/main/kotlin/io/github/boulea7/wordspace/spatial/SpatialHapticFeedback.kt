package io.github.boulea7.wordspace.spatial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pico.spatial.ui.platform.ControllerHapticConfiguration
import com.pico.spatial.ui.platform.HandController
import com.pico.spatial.ui.platform.HandControllerHapticType
import com.pico.spatial.ui.platform.LocalHandControllerHaptic
import com.pico.spatial.ui.platform.SpatialHandControllerHaptic

/**
 * WordSpace「Zero Hover Buzz」红线：hover / press / step 震动全部关闭，
 * 被动视线扫过与射线移动不产生马达疲劳；只有捏合提交时由 [SpatialHapticFeedback] 给一次短脉冲。
 * 沿用模板已验证配置。
 */
val ZeroHoverBuzzHapticConfiguration: ControllerHapticConfiguration =
    ControllerHapticConfiguration(
        hover = HandControllerHapticType.None,
        press = HandControllerHapticType.None,
        step = HandControllerHapticType.None,
        none = HandControllerHapticType.None,
    )

/**
 * 基于 PICO Spatial SDK 6.3.4 [LocalHandControllerHaptic] 的刻意提交触觉。
 * 所有调用 try/catch 兜底：非头显环境（预览/单测）静默 no-op，保证 30 分钟 soak 不崩溃。
 */
class SpatialHapticFeedback(
    private val platformHaptic: SpatialHandControllerHaptic,
) {
    /** 普通捏合提交（翻面、打开面板）。 */
    fun commitPinch() = pulse(level = 45, frequencyHz = 180, durationMs = 18, hand = HandController.Right)

    /** 评级 / 选择确认（困难/良好/简单、导航）。 */
    fun confirmSelection() = pulse(level = 32, frequencyHz = 220, durationMs = 14, hand = HandController.Right)

    /** 重来评级与破坏性操作（更强脉冲，触觉区分等级）。 */
    fun destructiveConfirm() = pulse(level = 68, frequencyHz = 120, durationMs = 28, hand = HandController.Right)

    fun pulse(
        level: Int = 45,
        frequencyHz: Int = 180,
        durationMs: Int = 18,
        hand: HandController = HandController.Right,
    ) {
        val customType = HandControllerHapticType.custom(
            level = level.coerceIn(0, 100),
            frequency = frequencyHz.coerceIn(50, 500),
            duration = durationMs.coerceIn(5, 200),
        ).coerceToValidRange()
        try {
            platformHaptic.feedback(customType, hand)
        } catch (_: Throwable) {
            // 非 PICO 运行时 / 服务不可用：静默。
        }
    }
}

@Composable
fun rememberSpatialHapticFeedback(): SpatialHapticFeedback {
    val platformHaptic = LocalHandControllerHaptic.current
    return remember(platformHaptic) { SpatialHapticFeedback(platformHaptic) }
}
