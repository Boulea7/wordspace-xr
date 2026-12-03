package io.github.boulea7.wordspace.spatial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.audio.AmbisonicsType
import com.pico.spatial.core.ecs.audio.AudioResourceConfig
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.ui.platform.LocalAudioEffectPlayer
import com.pico.spatial.ui.platform.SpatialAudioEffectPlayer
import com.pico.spatial.ui.platform.SpatialSoundEffect

/**
 * UI 系统音效端口：UI 层（[io.github.boulea7.wordspace.ui.WordSpaceActions]）
 * 只依赖这四个提交音；生产实现是 [SpatialAudioCuePlayer]，JVM/Robolectric
 * 截图测试传入空实现。
 */
interface WsCuePort {
    fun playCommitCue()
    fun playSelectionCue()
    fun playClickCue()
    fun playCloseCue()
}

/**
 * UI 系统音效（评级成功 / 选择 / 点击 / 关闭），沿用模板的
 * [LocalAudioEffectPlayer] 系统提示音路径；另预加载 bundled `audio/spatial_commit_cue.wav`
 * 作为可选空间提交音。WordSpace 的单词发音走 Android 系统 TTS（[io.github.boulea7.wordspace.speech.SpeechPlayer]），
 * 与本类的 UI 音效互不干扰。
 *
 * 严格只在刻意提交时调用，绝不在 hover 路径加载或播放。
 */
class SpatialAudioCuePlayer(
    private val uiAudioPlayer: SpatialAudioEffectPlayer,
) : WsCuePort {
    private var loadedResource: AudioResource? = null

    val isAudioResourceLoaded: Boolean
        get() = loadedResource != null

    fun preloadIfNeeded() {
        if (loadedResource != null) return
        try {
            val config = AudioResourceConfig(
                mixerGroupID = "ui_cues",
                ambisonicsType = AmbisonicsType.NONE,
                randomStart = false,
                loopEnable = false,
            )
            loadedResource = AudioResource.load(
                COMMIT_CUE_RESOURCE_NAME,
                COMMIT_CUE_ASSET_PATH,
                LoadType.FROM_ASSETS,
                config,
            )
        } catch (_: Throwable) {
            // PICO Spatial 原生引擎不可用（普通 Android 预览）：回退系统 UI 音。
            loadedResource = null
        }
    }

    override fun playCommitCue() {
        preloadIfNeeded()
        playSystemSafe(SpatialSoundEffect.StateSuccess)
    }

    override fun playSelectionCue() {
        playSystemSafe(SpatialSoundEffect.StateSelected)
    }

    override fun playClickCue() {
        playSystemSafe(SpatialSoundEffect.OpClick)
    }

    override fun playCloseCue() {
        playSystemSafe(SpatialSoundEffect.OpClose)
    }

    fun release() {
        val res = loadedResource
        loadedResource = null
        if (res != null) {
            try {
                res.close()
            } catch (_: Throwable) {
                // 原生 teardown 竞争忽略。
            }
        }
    }

    private fun playSystemSafe(effect: SpatialSoundEffect) {
        try {
            uiAudioPlayer.playSystem(effect)
        } catch (_: Throwable) {
            // 音频服务不可用：不阻断学习。
        }
    }

    companion object {
        const val COMMIT_CUE_RESOURCE_NAME = "spatial_commit_cue"
        const val COMMIT_CUE_ASSET_PATH = "audio/spatial_commit_cue.wav"
    }
}

@Composable
fun rememberSpatialAudioCuePlayer(): SpatialAudioCuePlayer {
    val uiAudioPlayer = LocalAudioEffectPlayer.current
    val cuePlayer = remember(uiAudioPlayer) {
        SpatialAudioCuePlayer(uiAudioPlayer).apply { preloadIfNeeded() }
    }
    DisposableEffect(cuePlayer) {
        onDispose { cuePlayer.release() }
    }
    return cuePlayer
}
