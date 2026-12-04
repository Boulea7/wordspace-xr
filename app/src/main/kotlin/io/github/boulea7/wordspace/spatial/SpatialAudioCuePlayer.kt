package io.github.boulea7.wordspace.spatial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pico.spatial.ui.platform.LocalAudioEffectPlayer
import com.pico.spatial.ui.platform.SpatialAudioEffectPlayer
import com.pico.spatial.ui.platform.SpatialSoundEffect
import io.github.boulea7.wordspace.core.Grade

/**
 * UI 系统音效端口：UI 层（[io.github.boulea7.wordspace.ui.WordSpaceActions]）
 * 只依赖这些系统提示音；生产实现是 [SpatialAudioCuePlayer]，JVM/Robolectric
 * 截图测试传入空实现。
 */
interface WsCuePort {
    /** 非评级提交音：引导开始、错词练习、今日 CTA、导入确认等刻意提交。 */
    fun playCommitCue()

    /** 评级提交音：按四档评级分级（SPEC 15.9）。 */
    fun playGradeCue(grade: Grade)

    fun playSelectionCue()
    fun playClickCue()
    fun playCloseCue()
}

/**
 * 评级四档到 PICO 系统提示音的听觉分级映射（SPEC 15.9）。
 *
 * 值表经 javap 核实（docs/dev/SPATIAL_API_NOTES.md §8.2）：
 * AGAIN（重来）→ [SpatialSoundEffect.StateFailure]；
 * HARD（困难）→ [SpatialSoundEffect.StateSelected]；
 * GOOD（良好）→ [SpatialSoundEffect.StateSuccess]；
 * EASY（简单）→ [SpatialSoundEffect.StateOn]。
 */
internal fun gradeCueEffect(grade: Grade): SpatialSoundEffect = when (grade) {
    Grade.AGAIN -> SpatialSoundEffect.StateFailure
    Grade.HARD -> SpatialSoundEffect.StateSelected
    Grade.GOOD -> SpatialSoundEffect.StateSuccess
    Grade.EASY -> SpatialSoundEffect.StateOn
}

/**
 * UI 系统音效（评级四档分级 / 通用提交成功 / 选择 / 点击 / 关闭），沿用模板的
 * [LocalAudioEffectPlayer] 系统提示音路径。WordSpace 的单词发音走 Android 系统
 * TTS（[io.github.boulea7.wordspace.speech.SpeechPlayer]），与本类的 UI 音效互不干扰。
 *
 * 严格只在刻意提交时调用，绝不在 hover 路径播放。
 */
class SpatialAudioCuePlayer(
    private val uiAudioPlayer: SpatialAudioEffectPlayer,
) : WsCuePort {

    override fun playCommitCue() = playSystemSafe(SpatialSoundEffect.StateSuccess)

    override fun playGradeCue(grade: Grade) = playSystemSafe(gradeCueEffect(grade))

    override fun playSelectionCue() {
        playSystemSafe(SpatialSoundEffect.StateSelected)
    }

    override fun playClickCue() {
        playSystemSafe(SpatialSoundEffect.OpClick)
    }

    override fun playCloseCue() {
        playSystemSafe(SpatialSoundEffect.OpClose)
    }

    private fun playSystemSafe(effect: SpatialSoundEffect) {
        try {
            uiAudioPlayer.playSystem(effect)
        } catch (_: Throwable) {
            // PICO Spatial 原生音频服务不可用（普通 Android 预览）：不阻断学习。
        }
    }
}

@Composable
fun rememberSpatialAudioCuePlayer(): SpatialAudioCuePlayer {
    val uiAudioPlayer = LocalAudioEffectPlayer.current
    return remember(uiAudioPlayer) { SpatialAudioCuePlayer(uiAudioPlayer) }
}
