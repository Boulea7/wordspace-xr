package io.github.boulea7.wordspace.platform

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import io.github.boulea7.wordspace.import.ImportPick
import io.github.boulea7.wordspace.state.StudyController
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

/**
 * Spatial 入口 Activity（PICO Spatial SDK 6.3.4 [SpatialLaunchActivity]，
 * 实为 FragmentActivity 子类）。注册 Android 13+ OnBackInvokedCallback，
 * 把系统返回 / 手柄 B-Y / Esc 统一交给 [StudyController.handleBack]：
 * 确认框 → 单词详情侧窗 → 导入向导（含首启引导内进入）→ 引导步骤 → 会话结束确认 → 子路由 → 非今日 Tab → 根（finish）。
 *
 * 同时承载词库导入的 Storage Access Framework 选择器
 * （[ActivityResultContracts.OpenDocument]，ACTION_OPEN_DOCUMENT + EXTRA_MIME_TYPES）。
 * 回调只把一次性 [ImportPick] 交给调用方 lambda，Activity 不被单例控制器持有；
 * 回调在结果返回或 onDestroy 时清空，避免泄漏。
 */
class LaunchActivity : SpatialLaunchActivity() {

    private var backCallback: OnBackInvokedCallback? = null

    private var openDocumentLauncher: ActivityResultLauncher<Array<String>>? = null
    private var importCallback: ((ImportPick) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        openDocumentLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            val callback = importCallback
            importCallback = null
            callback?.invoke(if (uri != null) ImportPick.Picked(uri) else ImportPick.Cancelled)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback {
                val handled = StudyController.shared.handleBack()
                if (!handled) {
                    finish()
                }
            }
            backCallback = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
        }
    }

    /**
     * 拉起 SAF 文件选择器。[onResult] 在主线程一次性回调（选中 / 取消 / 拉起失败）。
     * MIME 类型按任务契约：CSV、TSV、纯文本，并以通配 MIME 兜底（同时写入 EXTRA_MIME_TYPES）。
     */
    fun launchImportPicker(onResult: (ImportPick) -> Unit) {
        val launcher = openDocumentLauncher
        if (launcher == null) {
            onResult(ImportPick.Failed("launcher-not-ready"))
            return
        }
        importCallback = onResult
        try {
            launcher.launch(IMPORT_MIME_TYPES)
        } catch (t: Throwable) {
            importCallback = null
            onResult(ImportPick.Failed(t.message ?: "open-document-unavailable"))
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = backCallback
            if (callback != null) {
                try {
                    onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                } catch (_: Throwable) {
                    // dispatcher 可能已分离。
                }
                backCallback = null
            }
        }
        // 释放可能仍挂起的 SAF 回调，避免 Activity 被 lambda 链持有。
        importCallback = null
        openDocumentLauncher = null
        // SPEC 16.1：TTS 是 applicationContext 级单例，不在 Activity onDestroy 反复
        // shutdown/重建（configChanges 已覆盖配置变更；进程退出由系统回收）。
        // 若在这里 shutdown，进程缓存热启动时 StudyController 的 ttsReady 不会复位，
        // 懒初始化回调缺失会导致整个会话误报「系统语音不可用」且首张卡自动朗读丢失。
        try {
            StudyController.shared.flushToDisk()
        } catch (_: Throwable) {
            // 退出路径不抛异常。
        }
        super.onDestroy()
    }

    companion object {
        /** SAF 过滤的 MIME 类型（任务契约顺序）。 */
        val IMPORT_MIME_TYPES: Array<String> = arrayOf(
            "text/csv",
            "text/tab-separated-values",
            "text/plain",
            "*/*",
        )
    }
}
