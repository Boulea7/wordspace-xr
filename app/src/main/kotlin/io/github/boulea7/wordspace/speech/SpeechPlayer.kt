package io.github.boulea7.wordspace.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * 系统离线 TTS 封装（SPEC 7.3 / 16.1）。
 *
 * - 应用级单例：用 `applicationContext` 懒创建唯一 [TextToSpeech]，引擎只初始化一次；
 * - 英语单词默认 [Locale.US]，中文释义/例句回退 [Locale.CHINESE]；语言不可用不阻断学习；
 * - 每次朗读 `QUEUE_FLUSH`，切卡先 [stop]，不堆积语音；
 * - 所有调用 try/catch，TTS 缺失时进入不可用态，喇叭按钮仍可重试；
 * - [shutdown] 仅在 Activity 销毁/进程退出路径调用（任务契约要求 onDestroy 释放）。
 */
class SpeechPlayer(private val appContext: Context) {

    private var tts: TextToSpeech? = null

    /** 引擎初始化且至少设置过语言结果。 */
    @Volatile
    var ready: Boolean = false
        private set

    /** 最近一次初始化/语言错误信息（供状态条提示）。 */
    @Volatile
    var lastError: String? = null
        private set

    private var rate: Float = 1.0f
    private var utteranceSeq: Long = 0L

    /**
     * 初始化 TTS 引擎（幂等）。[onReady] 在初始化回调（主线程）触发，参数为是否可用。
     * 不在组合中直接调用构造；由 Application/控制器在启动时触发一次。
     */
    fun init(onReady: ((Boolean) -> Unit)? = null) {
        if (tts != null) {
            onReady?.invoke(ready)
            return
        }
        try {
            val ttsEngine = TextToSpeech(appContext.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val ok = applyLanguage(Locale.US)
                    tts?.setSpeechRate(rate)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {}
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {}
                        override fun onError(utteranceId: String?, errorCode: Int) {}
                    })
                    ready = ok
                    lastError = if (ok) null else "language-unavailable"
                } else {
                    ready = false
                    lastError = "init-failed-$status"
                }
                onReady?.invoke(ready)
            }
            tts = ttsEngine
        } catch (t: Throwable) {
            ready = false
            lastError = t.message ?: "tts-exception"
            onReady?.invoke(false)
        }
    }

    /** 设置语速倍率（设置页 0.8/1.0/1.2），映射到 [TextToSpeech.setSpeechRate]。 */
    fun setRate(rateMultiplier: Double) {
        rate = rateMultiplier.toFloat().coerceIn(0.5f, 2.0f)
        try {
            tts?.setSpeechRate(rate)
        } catch (_: Throwable) {
            // 引擎未就绪时只记录，init 回调会应用当前 rate。
        }
    }

    /**
     * 朗读文本。[langTag] 为 BCP-47 风格（`en-US` / `zh-CN`），按前缀选择 Locale；
     * 朗读前 stop 上一句并使用 QUEUE_FLUSH。返回是否成功提交给引擎。
     */
    fun speak(text: String, langTag: String = "en-US"): Boolean {
        val engine = tts ?: run {
            // 尚未初始化：尝试懒初始化一次（初始化是异步的，本次不会出声；下次卡片即可）。
            init()
            return false
        }
        if (text.isBlank()) return false
        return try {
            applyLanguage(localeFor(langTag))
            engine.setSpeechRate(rate)
            engine.stop()
            val utteranceId = "ws-utter-${++utteranceSeq}"
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            result == TextToSpeech.SUCCESS
        } catch (_: Throwable) {
            false
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Throwable) {
            // ignore
        }
    }

    /** 释放引擎（Activity onDestroy / 进程退出）。重复调用安全。 */
    fun shutdown() {
        val engine = tts
        tts = null
        ready = false
        if (engine != null) {
            try {
                engine.stop()
                engine.shutdown()
            } catch (_: Throwable) {
                // ignore teardown races
            }
        }
    }

    private fun applyLanguage(locale: Locale): Boolean {
        val engine = tts ?: return false
        return try {
            val result = engine.setLanguage(locale)
            result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        } catch (_: Throwable) {
            false
        }
    }

    private fun localeFor(langTag: String): Locale =
        when {
            langTag.lowercase().startsWith("zh") -> Locale.CHINESE
            langTag.lowercase().startsWith("en") -> Locale.US
            else -> Locale.forLanguageTag(langTag) ?: Locale.US
        }
}
