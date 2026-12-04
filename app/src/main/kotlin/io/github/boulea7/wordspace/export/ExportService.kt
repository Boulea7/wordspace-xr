package io.github.boulea7.wordspace.export

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

/** SAF `ACTION_CREATE_DOCUMENT` 的结果（由 [io.github.boulea7.wordspace.platform.LaunchActivity] 回调产出）。 */
sealed interface ExportPick {
    data class Picked(val uri: Uri) : ExportPick
    data object Cancelled : ExportPick
    data class Failed(val reason: String) : ExportPick
}

/**
 * 导出文件写入服务：把核心 [io.github.boulea7.wordspace.core.DataExport]
 * 已序列化好的文本写入用户通过 SAF「创建文档」选定的 [Uri]。
 *
 * 与 [io.github.boulea7.wordspace.import.ImportService] 同一线程模型：
 * ContentResolver 写盘在单线程 `wordspace-export` 守护 Executor 上执行，
 * 结果经主线程 [Handler] 回调；只持有 applicationContext，不持有 Activity。
 * 导出不申请任何权限——SAF 创建的 Uri 自带读写授权。
 */
class ExportService(private val appContext: Context) {

    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "wordspace-export").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * 以 UTF-8 把 [content] 写入 [uri]（`wt` 截断模式）。
     * 完成后在主线程回调 [onResult]：true=写入成功；false=打开/写入失败。
     */
    fun writeText(uri: Uri, content: String, onResult: (Boolean) -> Unit) {
        ioExecutor.execute {
            val ok = try {
                val output = appContext.contentResolver.openOutputStream(uri, "wt")
                if (output == null) {
                    false
                } else {
                    output.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                    true
                }
            } catch (_: Throwable) {
                false
            }
            mainHandler.post { onResult(ok) }
        }
    }

    fun shutdown() {
        try {
            ioExecutor.shutdown()
        } catch (_: Throwable) {
            // ignore
        }
    }
}
