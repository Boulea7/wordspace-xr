package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

/** Stats：今日计数、30 天保留率（样本阈值）、连续天数、未来 7 天预测。 */
class StatsTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val calendar = StudyCalendar(zone, 4)

    private fun ms(daysAgo: Long, hour: Int = 12, minute: Int = 0): Long {
        val today = LocalDateTime.of(2026, 12, 4, hour, minute)
        return today.minusDays(daysAgo).atZone(zone).toInstant().toEpochMilli()
    }

    private val now = ms(0, 12) // 2026-12-04 12:00 上海

    private fun log(
        at: Long,
        grade: Grade = Grade.GOOD,
        stateBefore: CardState = CardState.REVIEW,
        cardId: String = "c1",
    ): ReviewLog = ReviewLog(
        id = "log-${at}-${cardId}-${grade.name}",
        sessionId = "s1",
        cardId = cardId,
        deckId = "d1",
        gradedAtEpochMs = at,
        grade = grade,
        q = grade.q,
        efBefore = 2.5,
        efAfter = 2.5,
        stateBefore = stateBefore,
        stateAfter = CardState.REVIEW,
        intervalBeforeMs = TimeConstants.DAY_MS,
        intervalAfterMs = TimeConstants.DAY_MS,
        scheduledDueEpochMs = at + TimeConstants.DAY_MS,
    )

    @Test
    fun todayStudiedUsesFourAmBoundary() {
        val logs = listOf(
            log(ms(0, 5, 0)),   // 12-04 05:00 → 学习日 12-04 计入今天
            log(ms(0, 3, 0)),   // 12-04 03:00 → 学习日 12-03 不计
            log(ms(1, 20, 0)),  // 12-03 20:00 → 12-03 不计
        )
        assertEquals(1, Stats.todayStudied(logs, now, calendar))
        assertEquals(1, Stats.todayUniqueCards(logs, now, calendar))
        assertEquals(0, Stats.todayAgain(logs, now, calendar))

        val withAgain = logs + log(ms(0, 6, 0), Grade.AGAIN)
        assertEquals(2, Stats.todayStudied(withAgain, now, calendar))
        assertEquals(1, Stats.todayAgain(withAgain, now, calendar))
    }

    @Test
    fun streakCountsConsecutiveStudyDays() {
        val logs = listOf(
            log(ms(0)),       // 今天
            log(ms(1)),       // 昨天
            log(ms(2)),       // 前天
        )
        assertEquals(3, Stats.streakDays(logs, now, calendar))

        // 今天没学，但昨天和前天学了 → 连续到昨天 = 2
        val noToday = listOf(log(ms(1)), log(ms(2)))
        assertEquals(2, Stats.streakDays(noToday, now, calendar))

        // 断档
        val gap = listOf(log(ms(0)), log(ms(3)))
        assertEquals(1, Stats.streakDays(gap, now, calendar))

        // 空日志
        assertEquals(0, Stats.streakDays(emptyList(), now, calendar))
    }

    @Test
    fun retention30RequiresSampleOf20AndCountsOnlyReviewState() {
        // 19 条 REVIEW 日志：样本不足 → null
        val small = (0..18).map { i -> log(ms(i % 25L), if (i % 5 == 0) Grade.AGAIN else Grade.GOOD) }
        val rSmall = Stats.retentionLast30Days(small, now, calendar)
        assertEquals(19, rSmall.sample)
        assertNull(rSmall.percent)

        // 20 条：16 通过 / 4 AGAIN → 80%
        val enough = (0..19).map { i ->
            log(ms(i % 28L), if (i < 4) Grade.AGAIN else Grade.GOOD)
        }
        val r = Stats.retentionLast30Days(enough, now, calendar)
        assertEquals(20, r.sample)
        assertEquals(16, r.passed)
        assertEquals(80, r.percent)

        // LEARNING 态日志不计入保留率样本
        val withLearning = enough + log(ms(0), Grade.AGAIN, stateBefore = CardState.LEARNING)
        val r2 = Stats.retentionLast30Days(withLearning, now, calendar)
        assertEquals(20, r2.sample)
        assertEquals(80, r2.percent)
    }

    @Test
    fun forecastNext7DaysBucketsDueCards() {
        val cards = listOf(
            Card(id = "overdue", deckId = "d1", word = "a", meaningZh = "a",
                state = CardState.REVIEW, dueEpochMs = now - 1_000),
            Card(id = "todayLater", deckId = "d1", word = "b", meaningZh = "b",
                state = CardState.LEARNING, dueEpochMs = ms(0, 20)),
            Card(id = "day2", deckId = "d1", word = "c", meaningZh = "c",
                state = CardState.REVIEW, dueEpochMs = ms(-2, 12)),
            Card(id = "day6", deckId = "d1", word = "d", meaningZh = "d",
                state = CardState.RELEARNING, dueEpochMs = ms(-6, 12)),
            Card(id = "day8", deckId = "d1", word = "e", meaningZh = "e",
                state = CardState.REVIEW, dueEpochMs = ms(-8, 12)),
            Card(id = "new", deckId = "d1", word = "f", meaningZh = "f",
                state = CardState.NEW, dueEpochMs = 0L),
        )
        val forecast = Stats.forecastNext7Days(cards, now, calendar)
        assertEquals(7, forecast.size)
        assertEquals("2026-12-04", forecast[0].dayKey)
        assertEquals("overdue + today-later both land in today bucket", 2, forecast[0].dueCount)
        assertEquals(0, forecast[1].dueCount)
        assertEquals(1, forecast[2].dueCount)
        assertEquals(1, forecast[6].dueCount)
        assertEquals(0, forecast[3].dueCount)
        // day8 与 NEW 不进窗口
        assertEquals(4, forecast.sumOf { it.dueCount })
    }

    @Test
    fun last7DaysFillsZeroBucketsAndOrdersAscending() {
        val logs = listOf(log(ms(0)), log(ms(0)), log(ms(2)))
        val days = Stats.lastDayCounts(logs, now, calendar, 7)
        assertEquals(7, days.size)
        assertEquals("2026-11-28", days.first().dayKey) // today-6
        assertEquals("2026-12-04", days.last().dayKey)
        assertEquals(2, days.last().count)
        assertEquals(1, days[days.size - 3].count) // 12-02 = today-2
    }

    @Test
    fun calendarGridIs18ColumnsOf7WithMondayAlignmentAndFuturePlaceholders() {
        val grid = Stats.calendarGrid(emptyList(), now, calendar)

        // 严格 18 个周列 × 7 行 = 126 格。
        assertEquals(Stats.CALENDAR_WEEKS, 18)
        assertEquals(18, grid.size)
        assertEquals(126, grid.flatten().size)
        grid.forEach { column -> assertEquals(7, column.size) }

        // 固定今天 2026-12-04（周五）：本周一 = 2026-11-30；首列周一 = 再往前 17 周 = 2026-08-03。
        val today = calendar.currentStudyDay(now)
        assertEquals(java.time.LocalDate.of(2026, 12, 4), today)
        val thisMonday = today.with(DayOfWeek.MONDAY)
        assertEquals(java.time.LocalDate.of(2026, 11, 30), thisMonday)
        val firstMonday = thisMonday.minusWeeks(17)
        assertEquals(java.time.LocalDate.of(2026, 8, 3), firstMonday)
        assertEquals("2026-08-03", grid.first().first().dayKey)

        var futureCells = 0
        grid.forEachIndexed { weekIndex, column ->
            val monday = firstMonday.plusWeeks(weekIndex.toLong())
            column.forEachIndexed { rowIndex, cell ->
                val expectedDay = monday.plusDays(rowIndex.toLong())
                if (expectedDay.isAfter(today)) {
                    // 今天之后的补位格：dayKey=null 且计数 0。
                    assertNull("future cell at w$weekIndex r$rowIndex", cell.dayKey)
                    assertEquals(0, cell.count)
                    futureCells += 1
                } else {
                    assertEquals(expectedDay.toString(), cell.dayKey)
                    assertTrue(cell.count >= 0)
                }
            }
        }
        // 今天是周五：仅最后一列的周六/周日两个补位格。
        assertEquals(2, futureCells)
    }

    @Test
    fun calendarGridAggregatesLogsByStudyDayAndFillsZero() {
        // 今天 12 条（最深档）、昨天 7 条、前天 3 条、大前天 2 条、周一（4 天前）1 条；
        // 另在 124/200 天前放日志，落在 18 周窗口之外，不得计入。
        val logs = buildList {
            repeat(12) { add(log(ms(0), cardId = "today-$it")) }
            repeat(7) { add(log(ms(1), cardId = "y1-$it")) }
            repeat(3) { add(log(ms(2), cardId = "y2-$it")) }
            repeat(2) { add(log(ms(3), cardId = "y3-$it")) }
            repeat(1) { add(log(ms(4), cardId = "mon")) }
            add(log(ms(124), cardId = "outside-124"))
            add(log(ms(200), cardId = "outside-200"))
        }

        val grid = Stats.calendarGrid(logs, now, calendar)
        val byKey = grid.flatten().mapNotNull { cell -> cell.dayKey?.let { it to cell.count } }.toMap()

        assertEquals(12, byKey["2026-12-04"])
        assertEquals(7, byKey["2026-12-03"])
        assertEquals(3, byKey["2026-12-02"])
        assertEquals(2, byKey["2026-12-01"])
        assertEquals(1, byKey["2026-11-30"])
        // 无日志的历史日补 0（如 2026-12-0? 之外的普通日）。
        assertEquals(0, byKey["2026-11-29"])
        // 窗口外日期不出现在网格键中。
        assertTrue("2026-08-02" !in byKey) // today-124
        assertTrue("2026-05-18" !in byKey) // today-200

        // 今天格位于最后一列第 4 行（周五），且桶档为 4。
        val todayCell = grid.last()[4]
        assertEquals("2026-12-04", todayCell.dayKey)
        assertEquals(12, todayCell.count)
        assertEquals(4, Stats.heatBucket(todayCell.count))
    }

    @Test
    fun heatBucketUsesFiveTiers() {
        assertEquals(0, Stats.heatBucket(0))
        assertEquals(1, Stats.heatBucket(1))
        assertEquals(1, Stats.heatBucket(2))
        assertEquals(2, Stats.heatBucket(3))
        assertEquals(2, Stats.heatBucket(5))
        assertEquals(3, Stats.heatBucket(6))
        assertEquals(3, Stats.heatBucket(10))
        assertEquals(4, Stats.heatBucket(11))
        assertEquals(4, Stats.heatBucket(99))
    }

    @Test
    fun snapshotPopulatesCalendarGrid() {
        val logs = listOf(log(ms(0)), log(ms(0)), log(ms(2)))
        val snapshot = Stats.snapshot(
            WordSpaceData(reviewLogs = logs),
            now,
            calendar,
        )
        assertEquals(18, snapshot.calendarGrid.size)
        assertEquals(126, snapshot.calendarGrid.flatten().size)
        assertEquals(2, snapshot.calendarGrid.last()[4].count)
    }

    @Test
    fun deckProgressAndNextDueLabel() {
        val decks = listOf(Deck(id = "d1", nameZh = " deck", nameEn = "Deck"))
        val cards = listOf(
            Card(id = "n1", deckId = "d1", word = "a", meaningZh = "a", state = CardState.NEW),
            Card(id = "r1", deckId = "d1", word = "b", meaningZh = "b",
                state = CardState.REVIEW, dueEpochMs = now - 1),
            Card(id = "r2", deckId = "d1", word = "c", meaningZh = "c",
                state = CardState.REVIEW, dueEpochMs = now + 10 * TimeConstants.MINUTE_MS),
        )
        val progress = Stats.deckProgress(decks, cards, now).single()
        assertEquals(3, progress.total)
        assertEquals(2, progress.learned)
        assertEquals(1, progress.due)

        // nextDueEpochMs 取所有调度态卡片的最小 due（含已逾期的 r1 = now-1）
        val nextDue = Stats.nextDueEpochMs(cards)
        assertEquals(now - 1, nextDue)
        assertEquals("Now", Stats.relativeDueLabel(nextDue!!, now, AppLanguage.EN, calendar))

        // 未来 10 分钟的卡片文案
        val futureDue = now + 10 * TimeConstants.MINUTE_MS
        assertEquals("10 分钟后", Stats.relativeDueLabel(futureDue, now, AppLanguage.ZH, calendar))
        assertEquals("10 min", Stats.relativeDueLabel(futureDue, now, AppLanguage.EN, calendar))

        val tomorrow = ms(-1, 9) // 明天 09:00
        assertEquals("明天", Stats.relativeDueLabel(tomorrow, now, AppLanguage.ZH, calendar))
    }
}
