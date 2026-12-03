package io.github.boulea7.wordspace.import

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.os.Handler
import android.os.Looper
import io.github.boulea7.wordspace.core.DeckParser
import io.github.boulea7.wordspace.core.ImportLimitException
import io.github.boulea7.wordspace.core.ImportPlanner
import io.github.boulea7.wordspace.core.ParseOptions
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/** SAF 文件选择结果（由 [io.github.boulea7.wordspace.platform.LaunchActivity] 的 launcher 回调产出）。 */
sealed interface ImportPick {
    data class Picked(val uri: Uri) : ImportPick
    data object Cancelled : ImportPick
    data class Failed(val reason: String) : ImportPick
}

/** 后台读取 + 解析的结果。 */
sealed class ImportLoadResult {
    data class Success(val preview: ImportPlanner.Preview) : ImportLoadResult()
    data class Failure(val error: ImportPlanner.ImportErrorKind) : ImportLoadResult()
}

/**
 * 导入文件读取与解析（SPEC 11.1 / 16.1 线程模型）。
 *
 * - 所有 ContentResolver 读取、字节上限检查与 [DeckParser] 解析都在单线程
 *   `wordspace-import` Executor 上执行，绝不阻塞主线程；
 * - 结果通过主线程 [Handler] 回调，控制器可直接写 Compose state；
 * - 不持有任何 Activity / Compose 引用，只持有 applicationContext；
 * - [shutdown] 在 Application/容器释放时关闭线程（守护线程，重复调用安全）。
 */
class ImportService(private val appContext: Context) {

    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "wordspace-import").apply { isDaemon = true }
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * 读取并解析 [uri]，完成后在主线程回调 [callback]。
     *
     * @param existingWords 仓库现有归一化单词键（用于「与已有重复」计数）。
     * @param options 预览屏手动覆盖（编码 / 分隔符）；默认全 null 走自动检测。
     *        零有效行不作为失败抛出：返回带 0 可导入计数的预览，由预览屏显示内联错误
     *        并允许用户调整编码 / 分隔符后用新选项重新解析（SPEC 11.2/11.3/14）。
     */
    fun loadPreview(
        uri: Uri,
        existingWords: Set<String>,
        options: ParseOptions = ParseOptions(),
        callback: (ImportLoadResult) -> Unit,
    ) {
        ioExecutor.execute {
            val result = try {
                val displayName = queryDisplayName(uri)
                val bytes = readBounded(uri)
                val parse = DeckParser.parseBytes(
                    bytes,
                    ParseOptions(
                        fileName = displayName,
                        delimiter = options.delimiter,
                        encoding = options.encoding,
                        hasHeader = options.hasHeader,
                        ankiHtml = options.ankiHtml,
                    ),
                )
                ImportPlanner.checkRowLimit(parse)
                val preview = ImportPlanner.analyze(displayName, parse, existingWords)
                ImportLoadResult.Success(preview)
            } catch (e: ImportLimitException) {
                ImportLoadResult.Failure(e.kind)
            } catch (e: SecurityException) {
                // SAF 授权被撤销 / provider 拒绝访问。
                ImportLoadResult.Failure(ImportPlanner.ImportErrorKind.PERMISSION)
            } catch (_: Throwable) {
                ImportLoadResult.Failure(ImportPlanner.ImportErrorKind.UNREADABLE)
            }
            mainHandler.post { callback(result) }
        }
    }

    fun shutdown() {
        try {
            ioExecutor.shutdown()
        } catch (_: Throwable) {
            // ignore
        }
    }

    private fun queryDisplayName(uri: Uri): String? = try {
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Throwable) {
        null
    }

    /**
     * 有界读取：累计超过 [ImportPlanner.MAX_FILE_BYTES] 立即抛 TOO_LARGE，
     * 避免超大文件把字节数组撑爆内存。
     */
    private fun readBounded(uri: Uri): ByteArray {
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw ImportLimitException(ImportPlanner.ImportErrorKind.UNREADABLE)
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > ImportPlanner.MAX_FILE_BYTES) {
                    throw ImportLimitException(ImportPlanner.ImportErrorKind.TOO_LARGE)
                }
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }
}
