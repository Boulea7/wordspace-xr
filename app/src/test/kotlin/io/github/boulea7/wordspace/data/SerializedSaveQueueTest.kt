package io.github.boulea7.wordspace.data

import io.github.boulea7.wordspace.core.WordSpaceData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * [SerializedSaveQueue]：300ms 合并只留最新快照、flush 取消待写并等待、
 * 多线程 flush 单写者串行、只读模式 no-op、IO 任务共用单线程。
 * 对应评审 core#1 的持久化串行化修复。
 */
class SerializedSaveQueueTest {

    private fun snapshot(updatedAt: Long): WordSpaceData = WordSpaceData(updatedAtEpochMs = updatedAt)

    private fun waitUntil(timeoutMs: Long = 2_000L, condition: () -> Boolean): Boolean {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (System.nanoTime() < deadline) {
            if (condition()) return true
            Thread.sleep(5L)
        }
        return condition()
    }

    @Test
    fun coalescesRapidRequestsToLatestSnapshotOnly() {
        val writes = Collections.synchronizedList(mutableListOf<Long>())
        val firstWrite = CountDownLatch(1)
        val queue = SerializedSaveQueue(
            persist = { d ->
                writes.add(d.updatedAtEpochMs)
                firstWrite.countDown()
            },
            coalesceDelayMs = 40L,
            flushTimeoutMs = 2_000L,
        )
        try {
            queue.requestSave(snapshot(1))
            queue.requestSave(snapshot(2))
            queue.requestSave(snapshot(3))
            assertTrue("coalesced write should fire", firstWrite.await(2, TimeUnit.SECONDS))
            assertEquals(listOf(3L), writes.toList())

            // 窗口结束后的新请求产生下一次写入。
            val secondWrite = CountDownLatch(1)
            // 复用同一 persist 会再次 countDown 已归零的 latch（无害）；用轮询断言。
            queue.requestSave(snapshot(4))
            assertTrue(waitUntil { writes.size == 2 })
            assertEquals(listOf(3L, 4L), writes.toList())
        } finally {
            queue.shutdown()
        }
    }

    @Test
    fun flushCancelsPendingCoalesceAndWritesGivenSnapshot() {
        val writes = Collections.synchronizedList(mutableListOf<Long>())
        val queue = SerializedSaveQueue(
            persist = { d -> writes.add(d.updatedAtEpochMs) },
            coalesceDelayMs = 60_000L,
            flushTimeoutMs = 2_000L,
        )
        try {
            queue.requestSave(snapshot(1)) // 合并任务 60s 后才触发
            val completed = queue.flush(snapshot(2))
            assertTrue("flush should complete within timeout", completed)
            assertEquals(listOf(2L), writes.toList())
            // 被取消的合并任务不得在之后补写旧快照。
            Thread.sleep(120L)
            assertEquals(listOf(2L), writes.toList())
        } finally {
            queue.shutdown()
        }
    }

    @Test
    fun concurrentFlushesRunWithSingleWriter() {
        val active = AtomicInteger(0)
        val maxActive = AtomicInteger(0)
        val writes = Collections.synchronizedList(mutableListOf<Long>())
        val queue = SerializedSaveQueue(
            persist = { d ->
                val current = active.incrementAndGet()
                maxActive.updateAndGet { maxOf(it, current) }
                Thread.sleep(15L)
                writes.add(d.updatedAtEpochMs)
                active.decrementAndGet()
            },
            coalesceDelayMs = 30_000L,
            flushTimeoutMs = 5_000L,
        )
        try {
            val results = Collections.synchronizedList(mutableListOf<Boolean>())
            val threads = (1..8).map { i ->
                Thread { results.add(queue.flush(snapshot(i.toLong()))) }
            }
            threads.forEach { it.start() }
            threads.forEach { it.join(10_000L) }

            assertEquals(8, results.size)
            assertTrue("all flushes should succeed", results.all { it })
            assertEquals(8, writes.size)
            assertEquals((1..8).map { it.toLong() }.toSet(), writes.toSet())
            assertEquals("persist must never overlap on the single IO thread", 1, maxActive.get())
        } finally {
            queue.shutdown()
        }
    }

    @Test
    fun readOnlyModeSkipsAllWrites() {
        val writes = Collections.synchronizedList(mutableListOf<Long>())
        val queue = SerializedSaveQueue(
            persist = { d -> writes.add(d.updatedAtEpochMs) },
            coalesceDelayMs = 20L,
            flushTimeoutMs = 1_000L,
        )
        try {
            queue.readOnly = true
            queue.requestSave(snapshot(1))
            assertTrue(queue.flush(snapshot(2))) // 只读 no-op 视为成功
            Thread.sleep(120L)
            assertTrue("read-only queue must not persist", writes.isEmpty())
        } finally {
            queue.shutdown()
        }
    }

    @Test
    fun runIoTasksShareTheSingleIoThread() {
        val latch = CountDownLatch(1)
        val threadNames = Collections.synchronizedList(mutableListOf<String>())
        val queue = SerializedSaveQueue(
            persist = { },
            coalesceDelayMs = 1_000L,
        )
        try {
            queue.runIo {
                threadNames.add(Thread.currentThread().name)
                latch.countDown()
            }
            assertTrue(latch.await(2, TimeUnit.SECONDS))
            assertEquals(listOf("wordspace-io"), threadNames.toList())
        } finally {
            queue.shutdown()
        }
    }

    @Test
    fun flushWaitsForSlowPersistWithinTimeout() {
        val queue = SerializedSaveQueue(
            persist = { Thread.sleep(60L) },
            coalesceDelayMs = 30_000L,
            flushTimeoutMs = 2_000L,
        )
        try {
            val start = System.nanoTime()
            val ok = queue.flush(snapshot(1))
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
            assertTrue(ok)
            assertTrue("flush should wait for the write (~60ms), got ${elapsedMs}ms", elapsedMs >= 50L)
        } finally {
            queue.shutdown()
        }
    }

    @Test
    fun flushAndSaveDuringInitialLoadWindowAreDroppedBeforeLoadWrite() {
        // 第二轮评审 core#1 顺序回归：runIo(初始 load/seed) 任务尚未完成时到达的
        // 强制 flush / requestSave 持有的是控制器占位空快照；首载门禁必须丢弃它们，
        // 保证加载任务内的真实种子写（生产路径在 IO 线程内直接 JsonStore.save，
        // 这里直接记录到 writes 模拟）之后不会再被占位快照覆盖。
        val loadSeed = 100L
        val placeholder = 0L
        val afterLoad = 200L
        val writes = Collections.synchronizedList(mutableListOf<Long>())
        val loadStarted = CountDownLatch(1)
        val releaseLoad = CountDownLatch(1)
        val queue = SerializedSaveQueue(
            persist = { d -> writes.add(d.updatedAtEpochMs) },
            coalesceDelayMs = 60_000L,
            flushTimeoutMs = 2_000L,
        )
        try {
            queue.beginInitialLoad()
            queue.runIo {
                // 加载 IO 体：真实库读取 + 种子落盘先完成，随后模拟大库（2 万卡/日志）
                // 解析与种子合并耗时，使加载任务在主线程首载回调前一直未结束。
                writes.add(loadSeed)
                loadStarted.countDown()
                assertTrue(releaseLoad.await(5, TimeUnit.SECONDS))
                queue.markInitialLoadCompleted()
            }
            assertTrue(loadStarted.await(2, TimeUnit.SECONDS))

            // 首载窗口内：Application onStop 的强制落盘与设置变更的保存都必须被门禁丢弃。
            assertTrue(queue.flush(snapshot(placeholder)))
            queue.requestSave(snapshot(placeholder))
            Thread.sleep(120L)
            assertEquals(
                "placeholder snapshot must not be persisted while initial load is running",
                listOf(loadSeed),
                writes.toList(),
            )

            // 加载任务结束、门禁打开后，强制 flush 恢复写入且严格排在加载写之后。
            releaseLoad.countDown()
            assertTrue(waitUntil { queue.initialLoadCompleted })
            assertTrue(queue.flush(snapshot(afterLoad)))
            assertEquals(listOf(loadSeed, afterLoad), writes.toList())
        } finally {
            releaseLoad.countDown()
            queue.shutdown()
        }
    }
}
