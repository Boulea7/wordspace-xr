package io.github.boulea7.wordspace.data

import io.github.boulea7.wordspace.core.WordSpaceData
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.locks.ReentrantLock

/**
 * 单线程持久化串行队列（SPEC 10.8 / 16.2，评审 blocker 修复）。
 *
 * 所有落盘与文件维护任务都在同一个 `wordspace-io` 单线程调度执行器上串行运行，
 * 与 [AppContainer] 的加载 / 清空重建任务共用该线程，因此同一时刻只有一个写者
 * 触碰 `wordspace.json` / `.bak` / `.tmp`；[io.github.boulea7.wordspace.core.JsonStore.save]
 * 上的 `@Synchronized` 是第二层兜底。
 *
 * - [requestSave]：实现 SPEC 10.8 的 300ms 合并——窗口内的连续请求只保留
 *   最新 [WordSpaceData] 快照，窗口结束后写一次（会话中快速连评的写放大可控）；
 * - [flush]：强制节点（会话结束 / 导入完成 / 设置变更 / Application onStop /
 *   Activity onDestroy / 重置）使用。取消尚未触发的合并任务，立即把给定的最新
 *   快照提交到 IO 线程，并用 `Future.get` 带超时等待完成；调用方在主线程，
 *   绝不在调用线程直接写文件；
 * - [runIo]：把加载、清空重建等整体 IO 任务排到同一线程；
 * - [readOnly]：SPEC 10.9 读到更高 schemaVersion 时置 true，此后所有保存 no-op
 *   （只读模式，绝不覆盖高版本数据）。
 *
 * 本类不依赖 Android，合并/flush/串行语义可在 JVM 单测中用短窗口与假 persist 验证。
 * 注意：[flush] 不能在 IO 线程自身调用（单线程自等待会超时）；IO 任务内部需要
 * 落盘时应直接调用 `JsonStore.save`（见 [AppContainer] 的种子路径）。
 */
class SerializedSaveQueue(
    private val persist: (WordSpaceData) -> Unit,
    private val coalesceDelayMs: Long = DEFAULT_COALESCE_DELAY_MS,
    private val flushTimeoutMs: Long = DEFAULT_FLUSH_TIMEOUT_MS,
    threadName: String = "wordspace-io",
) {
    private val executor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, threadName).apply { isDaemon = true }
    }

    private val stateLock = ReentrantLock()
    private var pendingSnapshot: WordSpaceData? = null
    private var pendingTask: ScheduledFuture<*>? = null

    /** 只读模式（SPEC 10.9）：true 时 [requestSave]/[flush] 均不触发写入。 */
    @Volatile
    var readOnly: Boolean = false

    /** 把一个 IO 任务排到唯一 IO 线程（与落盘任务串行）。任务内部自行捕获异常。 */
    fun runIo(task: () -> Unit) {
        executor.execute(task)
    }

    /**
     * 异步保存请求：进入 [coalesceDelayMs] 合并窗口。窗口内多次调用只保留
     * 最后一个快照；窗口到期由 IO 线程执行一次 [persist]。
     */
    fun requestSave(data: WordSpaceData) {
        if (readOnly) return
        stateLock.lock()
        try {
            pendingSnapshot = data
            if (pendingTask == null) {
                pendingTask = executor.schedule(
                    { drainPending() },
                    coalesceDelayMs,
                    TimeUnit.MILLISECONDS,
                )
            }
        } finally {
            stateLock.unlock()
        }
    }

    private fun drainPending() {
        val snapshot = takePending() ?: return
        if (!readOnly) {
            // persist 实现方负责吞掉写异常（内存继续可用，状态条报 error_storage_write）。
            runCatching { persist(snapshot) }
        }
    }

    private fun takePending(): WordSpaceData? {
        stateLock.lock()
        try {
            pendingTask = null
            val snapshot = pendingSnapshot
            pendingSnapshot = null
            return snapshot
        } finally {
            stateLock.unlock()
        }
    }

    /**
     * 强制落盘并等待完成。取消尚未触发的合并任务（其旧快照由 [data] 取代——
     * 调用方传入的是控制器当前最新内存态），立即提交 [data] 到 IO 线程。
     *
     * @return true 表示写入在 [flushTimeoutMs] 内正常完成（或只读模式 no-op）；
     *         false 表示等待超时或写入抛出异常。
     */
    fun flush(data: WordSpaceData): Boolean {
        if (readOnly) return true
        cancelPendingLocked()
        val future = executor.submit {
            if (!readOnly) persist(data)
        }
        return try {
            future.get(flushTimeoutMs, TimeUnit.MILLISECONDS)
            true
        } catch (_: TimeoutException) {
            // 超时不阻断退出路径：中断信号尽力而为；原子 rename 保证主库不出现半文件。
            future.cancel(true)
            false
        } catch (_: Throwable) {
            false
        }
    }

    /** 取消待写的合并任务并丢弃待写快照（清空重建前调用，避免旧快照在重建后回写）。 */
    fun cancelPending() {
        stateLock.lock()
        try {
            cancelPendingLocked()
        } finally {
            stateLock.unlock()
        }
    }

    private fun cancelPendingLocked() {
        pendingTask?.cancel(false)
        pendingTask = null
        pendingSnapshot = null
    }

    /** 关闭队列（应用容器销毁路径；正常进程生命周期内不调用）。 */
    fun shutdown() {
        cancelPending()
        executor.shutdown()
    }

    companion object {
        /** SPEC 10.8：连续保存请求合并窗口 300ms。 */
        const val DEFAULT_COALESCE_DELAY_MS = 300L

        /** 强制 flush 等待上限：MVP 数据规模（≤2 万卡/日志）下序列化+fsync 远小于此。 */
        const val DEFAULT_FLUSH_TIMEOUT_MS = 8_000L
    }
}
