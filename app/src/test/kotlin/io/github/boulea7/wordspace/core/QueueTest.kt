package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * QueueBuilder：顺序（学习步到期 → 复习到期 → 新卡）、限额截断、
 * 每日计数口径，以及 04:00 学习日分界（注入 ZoneId）。
 */
class QueueTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")
    private val calendar = StudyCalendar(shanghai, 4)

    private fun ms(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(shanghai).toInstant().toEpochMilli()

    private val now = ms(2026, 12, 4, 12, 0) // 上海时间 2026-12-04 12:00 → 学习日 12-04

    private fun card(
        id: String,
        deckId: String = "d1",
        state: CardState = CardState.NEW,
        due: Long = 0L,
        step: Int = 0,
    ): Card = Card(
        id = id,
        deckId = deckId,
        word = id,
        meaningZh = "释义 $id",
        state = state,
        dueEpochMs = due,
        stepIndex = step,
        createdAtEpochMs = now,
    )

    private fun sampleCards(): List<Card> = listOf(
        // 到期学习步（LEARNING）——最优先，不受限额
        card("learn-due", state = CardState.LEARNING, due = now - 1_000, step = 0),
        // 到期复习，按 due 升序
        card("review-old", state = CardState.REVIEW, due = now - 5_000),
        card("review-mid", state = CardState.REVIEW, due = now - 1_000),
        card("relearn-due", state = CardState.RELEARNING, due = now - 100),
        // 未到期复习
        card("review-future", state = CardState.REVIEW, due = now + 100_000),
        // 新卡 25 张（id 顺序即期望顺序）
        *(1..25).map { card("new-%02d".format(it)) }.toTypedArray(),
        // 其他词库（不在 active 集合）
        card("other-deck-new", deckId = "d2"),
        card("other-deck-review", deckId = "d2", state = CardState.REVIEW, due = now - 1),
    )

    @Test
    fun queueOrderingAndDefaultLimits() {
        val queue = QueueBuilder.buildTodayQueue(
            cards = sampleCards(),
            settings = Settings(), // dailyNew=20, dailyReview=200, activeDeckIds 空 → 全部词库
            counters = emptyMap(),
            nowMs = now,
            calendar = calendar,
            activeDeckIds = listOf("d1"),
        )

        val ids = queue.items.map { it.id }
        // 学习步第一
        assertEquals("learn-due", ids.first())
        // 复习按 due 升序：review-old(now-5000) < review-mid(now-1000) < relearn-due(now-100)
        assertEquals(
            listOf("learn-due", "review-old", "review-mid", "relearn-due"),
            ids.take(4),
        )
        // 新卡取 id 序前 20
        val newIds = ids.drop(4)
        assertEquals((1..20).map { "new-%02d".format(it) }, newIds)
        assertEquals(24, queue.total)

        val c = queue.counts
        assertEquals(1, c.learningQueued)
        assertEquals(3, c.reviewQueued)
        assertEquals(20, c.newQueued)
        assertEquals(25, c.newAvailable)
        assertEquals(3, c.reviewDueTotal)
        assertEquals(5, c.newDeferredByLimit)
        assertEquals(0, c.reviewDeferredByLimit)
        assertEquals("2026-12-04", c.dayKey)
    }

    @Test
    fun limitsTruncateReviewAndNew() {
        val settings = Settings(dailyNew = 2, dailyReview = 1)
        val queue = QueueBuilder.buildTodayQueue(
            cards = sampleCards(),
            settings = settings,
            counters = emptyMap(),
            nowMs = now,
            calendar = calendar,
            activeDeckIds = listOf("d1"),
        )
        val ids = queue.items.map { it.id }
        // 学习步不受限额；复习只取最早 1 张；新卡只取 2 张。
        assertEquals(listOf("learn-due", "review-old", "new-01", "new-02"), ids)
        assertEquals(1, queue.counts.reviewQueued)
        assertEquals(2, queue.counts.newQueued)
        assertEquals(2, queue.counts.reviewDeferredByLimit)
        assertEquals(23, queue.counts.newDeferredByLimit)
    }

    @Test
    fun todayCountersConsumeQuota() {
        val counters = mapOf(
            "2026-12-04" to DailyCount(new = 18, review = 199),
        )
        val queue = QueueBuilder.buildTodayQueue(
            cards = sampleCards(),
            settings = Settings(dailyNew = 20, dailyReview = 200),
            counters = counters,
            nowMs = now,
            calendar = calendar,
            activeDeckIds = listOf("d1"),
        )
        assertEquals(2, queue.counts.newQuota)
        assertEquals(1, queue.counts.reviewQuota)
        assertEquals(2, queue.counts.newQueued)
        assertEquals(1, queue.counts.reviewQueued)
        // 复习额度只够最早一张
        assertEquals("review-old", queue.items.first { it.state == CardState.REVIEW }.id)
    }

    @Test
    fun dayBoundaryIsFourAmLocal() {
        // 上海 2026-12-04 03:59 → 学习日仍是 2026-12-03
        val before4 = ms(2026, 12, 4, 3, 59)
        assertEquals("2026-12-03", calendar.dayKey(before4))
        // 04:00 整 → 学习日 2026-12-04
        val at4 = ms(2026, 12, 4, 4, 0)
        assertEquals("2026-12-04", calendar.dayKey(at4))
        // 00:30 也属于前一学习日
        assertEquals("2026-12-03", calendar.dayKey(ms(2026, 12, 4, 0, 30)))

        // 限额按学习日计数：凌晨 03:30 仍用 12-03 的计数（新词已满 → 0 额度）
        val lateNight = ms(2026, 12, 4, 3, 30)
        val countersPrevDay = mapOf("2026-12-03" to DailyCount(new = 20, review = 0))
        // 边界测试专用卡片：到期时间相对凌晨时刻构造，保证在 03:30 已到期。
        val boundaryCards = listOf(
            card("learn-due", state = CardState.LEARNING, due = lateNight - 1_000, step = 0),
            card("review-old", state = CardState.REVIEW, due = lateNight - 5_000),
            *(1..25).map { card("new-%02d".format(it)) }.toTypedArray(),
        )
        val queueLate = QueueBuilder.buildTodayQueue(
            cards = boundaryCards,
            settings = Settings(),
            counters = countersPrevDay,
            nowMs = lateNight,
            calendar = calendar,
            activeDeckIds = listOf("d1"),
        )
        assertEquals("2026-12-03", queueLate.counts.dayKey)
        assertEquals(0, queueLate.counts.newQuota)
        assertEquals(0, queueLate.counts.newQueued)
        // 学习步与复习仍在队列中（不受新词限额影响）
        assertTrue(queueLate.items.any { it.id == "learn-due" })
        assertTrue(queueLate.items.any { it.id == "review-old" })

        // 04:30 进入新学习日，额度重置；同一批卡片在 04:30 仍到期
        val after4 = ms(2026, 12, 4, 4, 30)
        val queueEarly = QueueBuilder.buildTodayQueue(
            cards = boundaryCards,
            settings = Settings(),
            counters = countersPrevDay, // 旧键不应影响新学习日
            nowMs = after4,
            calendar = calendar,
            activeDeckIds = listOf("d1"),
        )
        assertEquals("2026-12-04", queueEarly.counts.dayKey)
        assertEquals(20, queueEarly.counts.newQuota)
        assertEquals(20, queueEarly.counts.newQueued)
        assertTrue(queueEarly.items.any { it.id == "learn-due" })
        assertTrue(queueEarly.items.any { it.id == "review-old" })
    }

    @Test
    fun activeDeckFilteringAndSettingsFallback() {
        // 显式 activeDeckIds 优先
        val q1 = QueueBuilder.buildTodayQueue(
            cards = sampleCards(), settings = Settings(), counters = emptyMap(),
            nowMs = now, calendar = calendar, activeDeckIds = listOf("d2"),
        )
        assertTrue(q1.items.all { it.deckId == "d2" })
        assertEquals(2, q1.total) // other-deck-new + other-deck-review(due)

        // 不传 activeDeckIds 时用 Settings.activeDeckIds
        val q2 = QueueBuilder.buildTodayQueue(
            cards = sampleCards(),
            settings = Settings(activeDeckIds = listOf("d1")),
            counters = emptyMap(), nowMs = now, calendar = calendar,
        )
        assertTrue(q2.items.none { it.deckId == "d2" })

        // 都为空 → 全部词库
        val q3 = QueueBuilder.buildTodayQueue(
            cards = sampleCards(), settings = Settings(), counters = emptyMap(),
            nowMs = now, calendar = calendar,
        )
        assertTrue(q3.items.any { it.deckId == "d2" })
    }

    @Test
    fun dailyCountersCountNewOnceAndReviewStates() {
        var counters = emptyMap<String, DailyCount>()
        val day = "2026-12-04"

        counters = DailyCounters.recordGrade(counters, day, CardState.NEW)
        assertEquals(DailyCount(new = 1, review = 0), DailyCounters.get(counters, day))

        // LEARNING 学习步重复不计 review
        counters = DailyCounters.recordGrade(counters, day, CardState.LEARNING)
        assertEquals(DailyCount(new = 1, review = 0), DailyCounters.get(counters, day))

        // REVIEW 评级计 review
        counters = DailyCounters.recordGrade(counters, day, CardState.REVIEW)
        assertEquals(DailyCount(new = 1, review = 1), DailyCounters.get(counters, day))

        // RELEARNING（lapse 重学）评级也计 review
        counters = DailyCounters.recordGrade(counters, day, CardState.RELEARNING)
        assertEquals(DailyCount(new = 1, review = 2), DailyCounters.get(counters, day))

        // 其他学习日互不影响
        assertEquals(DailyCount(), DailyCounters.get(counters, "2026-12-03"))
    }

    @Test
    fun emptyQueueWhenNothingDueAndNoNew() {
        val queue = QueueBuilder.buildTodayQueue(
            cards = listOf(card("future", state = CardState.REVIEW, due = now + 999_999)),
            settings = Settings(),
            counters = emptyMap(),
            nowMs = now,
            calendar = calendar,
            activeDeckIds = listOf("d1"),
        )
        assertTrue(queue.isEmpty)
        assertEquals(0, queue.total)
    }
}
