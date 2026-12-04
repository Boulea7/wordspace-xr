package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [SessionReadyQueue]：SPEC 7.6 统一就绪队列的桶优先级、到期回插、等待项与撤销回滚。
 * 这是评审 core#3（会话队列交错）修复的核心守卫。
 */
class SessionReadyQueueTest {

    private val now = 1_733_300_000_000L

    private fun card(
        id: String,
        state: CardState = CardState.NEW,
        due: Long = 0L,
    ): Card = Card(
        id = id,
        deckId = "d1",
        word = id,
        meaningZh = "释义 $id",
        state = state,
        dueEpochMs = due,
        createdAtEpochMs = now,
    )

    @Test
    fun initialPollFollowsReviewThenLearningThenNewPriority() {
        val queue = SessionReadyQueue()
        // 入队顺序刻意按 QueueBuilder 的静态顺序（学习步 → 复习 → 新卡），
        // 运行时选取必须按 SPEC 7.6 桶优先级重排。
        queue.addInitial(
            listOf(
                card("learn-due", CardState.LEARNING, due = now - 1_000),
                card("review-old", CardState.REVIEW, due = now - 5_000),
                card("review-mid", CardState.REVIEW, due = now - 1_000),
                card("relearn-due", CardState.RELEARNING, due = now - 100),
                card("review-future", CardState.REVIEW, due = now + 100_000),
                card("new-01"),
                card("new-02"),
            ),
            now,
        )

        // 桶 0：到期 REVIEW/RELEARNING，桶内按 availableAt（due）升序。
        assertEquals("review-old", queue.poll(now))
        assertEquals("review-mid", queue.poll(now))
        assertEquals("relearn-due", queue.poll(now))
        // 桶 1：到期 LEARNING（尽管它在静态列表最前）。
        assertEquals("learn-due", queue.poll(now))
        // 桶 2：NEW，按入队序号。
        assertEquals("new-01", queue.poll(now))
        assertEquals("new-02", queue.poll(now))
        // 仅剩未来复习卡：无立即可学项。
        assertNull(queue.poll(now))
        assertEquals("review-future", queue.nextFuture(now)?.cardId)
    }

    @Test
    fun higherBucketNeverBeatsLowerBucketEvenIfDueLater() {
        val queue = SessionReadyQueue()
        queue.addInitial(
            listOf(
                card("learning", CardState.LEARNING, due = now - 1),
                card("review", CardState.REVIEW, due = now - 100),
                card("new"),
            ),
            now,
        )
        assertEquals("review", queue.poll(now))
        assertEquals("learning", queue.poll(now))
        assertEquals("new", queue.poll(now))
        assertTrue(queue.isEmpty())
    }

    @Test
    fun dueOneMinuteReentryJumpsAheadOfRemainingNewCards() {
        // 评审 core#3 的回归场景：新卡评 AGAIN 进入 1m 步后，到期时必须在
        // 剩余 NEW 卡之前被取出，而不是等整个初始快照 drain。
        val queue = SessionReadyQueue()
        queue.addInitial((1..6).map { card("new-%02d".format(it)) }, now)

        // 会话首卡 new-01 被取出评级。
        assertEquals("new-01", queue.poll(now))
        // new-01 评 AGAIN：1 分钟学习步，未来到期重入（桶 1）。
        queue.enqueueReentry("new-01", CardState.LEARNING, now + TimeConstants.STEP_1_MS)

        // 1 分钟内继续服务剩余 NEW 卡。
        assertEquals("new-02", queue.poll(now))
        assertEquals("new-03", queue.poll(now))
        // 时间推进到 1 分钟后：new-01 到期，优先于仍在队列的 new-04..06（桶 2）。
        val atDue = now + TimeConstants.STEP_1_MS
        assertEquals("new-01", queue.poll(atDue))
        assertEquals("new-04", queue.poll(atDue))
        assertEquals("new-05", queue.poll(atDue))
        assertEquals("new-06", queue.poll(atDue))
        assertTrue(queue.isEmpty())
    }

    @Test
    fun futureStepDrivesWaitAndTickPicksItWhenDue() {
        val queue = SessionReadyQueue()
        queue.enqueueReentry("step-1m", CardState.LEARNING, now + TimeConstants.STEP_1_MS)
        queue.enqueueReentry("step-10m", CardState.LEARNING, now + TimeConstants.STEP_2_MS)

        // 没有立即可学项：最近未来项是 1m 步（等待卡据此显示倒计时）。
        assertNull(queue.poll(now))
        assertEquals("step-1m", queue.nextFuture(now)?.cardId)

        // 未到期时 tick 仍取不到。
        assertNull(queue.poll(now + 30_000))
        // 到期后取出 1m 步；10m 步仍在队列。
        assertEquals("step-1m", queue.poll(now + TimeConstants.STEP_1_MS))
        assertEquals("step-10m", queue.poll(now + TimeConstants.STEP_2_MS))
    }

    @Test
    fun requeueForUndoRestoresDisplacedCardFirstWithinBucket() {
        val queue = SessionReadyQueue()
        queue.addInitial(listOf(card("n1"), card("n2"), card("n3")), now)

        // n1 成为当前卡（被 poll 移除）；评级后推进取出 n2。
        assertEquals("n1", queue.poll(now))
        queue.enqueueReentry("n1", CardState.LEARNING, now + TimeConstants.STEP_1_MS)
        assertEquals("n2", queue.poll(now))

        // 撤销 n1 的评级：移除 n1 重入，把顶替上来的 n2 回插。
        queue.removeForCard("n1")
        queue.requeue(card("n2"), now)

        // n2 在同桶 NEW 中获得最前次序，先于初始的 n3。
        assertEquals("n2", queue.poll(now))
        assertEquals("n3", queue.poll(now))
        assertTrue(queue.isEmpty())
    }

    @Test
    fun requeueDoesNotDuplicateExistingCard() {
        val queue = SessionReadyQueue()
        queue.addInitial(listOf(card("n1"), card("n2")), now)
        queue.requeue(card("n1"), now) // n1 仍在队列（未被 poll）
        assertEquals(2, queue.size())
    }

    @Test
    fun forceImmediateMakesFutureDueCardsAvailable() {
        // 「练习全部错词」队列含未来到期卡：用户显式要求全部练习，全部立即可学。
        val queue = SessionReadyQueue()
        queue.addInitial(listOf(card("future-review", CardState.REVIEW, due = now + 999_999)), now, forceImmediate = true)
        assertEquals("future-review", queue.poll(now))
        assertTrue(queue.isEmpty())
    }

    @Test
    fun resetClearsQueueAndSequence() {
        val queue = SessionReadyQueue()
        queue.addInitial(listOf(card("n1")), now)
        queue.poll(now)
        queue.reset()
        assertTrue(queue.isEmpty())
        assertNull(queue.poll(now))
    }

    @Test
    fun peekNextIdsMatchesPollOrderAndNeverRemoves() {
        val queue = SessionReadyQueue()
        // 入队顺序刻意打乱优先级：未来复习卡、同桶 NEW 三张（seq 稳定序）、到期复习。
        queue.addInitial(
            listOf(
                card("new-01"),
                card("review-future", CardState.REVIEW, due = now + 100_000),
                card("new-02"),
                card("review-due", CardState.REVIEW, due = now - 1_000),
                card("new-03"),
            ),
            now,
        )

        // 同桶同 availableAt 的 NEW 按 seq 稳定序；bucket 优先级让到期 REVIEW 居首；
        // availableAtMs > now 的未来项被排除。
        assertEquals(listOf("review-due", "new-01"), queue.peekNextIds(now, 2))
        assertEquals(
            listOf("review-due", "new-01", "new-02", "new-03"),
            queue.peekNextIds(now, 10),
        )
        assertEquals(emptyList<String>(), queue.peekNextIds(now, 0))

        // 非破坏：peek 后队列大小不变，poll 顺序与不 peek 时完全一致。
        assertEquals(5, queue.size())
        assertEquals("review-due", queue.poll(now))
        assertEquals("new-01", queue.poll(now))
        assertEquals("new-02", queue.poll(now))
        assertEquals("new-03", queue.poll(now))
        // 仅剩未来复习卡。
        assertNull(queue.poll(now))
        assertEquals("review-future", queue.nextFuture(now)?.cardId)
    }

    @Test
    fun peekNextIdsAtLaterTimeIncludesPreviouslyFutureItem() {
        val queue = SessionReadyQueue()
        queue.addInitial(
            listOf(
                card("new-01"),
                card("review-future", CardState.REVIEW, due = now + TimeConstants.STEP_1_MS),
            ),
            now,
        )
        // 未到期：预览只有 NEW。
        assertEquals(listOf("new-01"), queue.peekNextIds(now, 2))
        // 到期后：REVIEW 桶优先于 NEW。
        val atDue = now + TimeConstants.STEP_1_MS
        assertEquals(listOf("review-future", "new-01"), queue.peekNextIds(atDue, 2))
        // peek 不移除。
        assertEquals(2, queue.size())
    }
}
