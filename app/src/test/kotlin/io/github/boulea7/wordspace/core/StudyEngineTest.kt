package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** StudyEngine：调度 + 错词状态机组合、ReviewLog 字段、会话计数联动。 */
class StudyEngineTest {

    private val now = 1_733_300_000_000L
    private val engine = StudyEngine(
        clock = object : Clock { override fun nowMillis(): Long = now },
        idGenerator = { "log-fixed" },
    )

    private fun newCard(): Card = Card(
        id = "d1:0001", deckId = "d1", word = "apple", meaningZh = "苹果",
        createdAtEpochMs = now - 1000,
    )

    @Test
    fun gradeBuildsCompleteReviewLogAndUpdatedCard() {
        val outcome = engine.grade(newCard(), Grade.GOOD, sessionId = "sess-1", mode = SessionMode.TODAY)

        // 调度结果
        assertEquals(CardState.LEARNING, outcome.card.state)
        assertEquals(1, outcome.card.stepIndex)
        assertEquals(now + 10 * TimeConstants.MINUTE_MS, outcome.card.dueEpochMs)

        // 日志快照
        val log = outcome.log
        assertEquals("log-fixed", log.id)
        assertEquals("sess-1", log.sessionId)
        assertEquals("d1:0001", log.cardId)
        assertEquals("d1", log.deckId)
        assertEquals(now, log.gradedAtEpochMs)
        assertEquals(Grade.GOOD, log.grade)
        assertEquals(4, log.q)
        assertEquals(2.5, log.efBefore, 1e-9)
        assertEquals(2.5, log.efAfter, 1e-9)
        assertEquals(CardState.NEW, log.stateBefore)
        assertEquals(CardState.LEARNING, log.stateAfter)
        assertEquals(0L, log.intervalBeforeMs)
        assertEquals(10 * TimeConstants.MINUTE_MS, log.intervalAfterMs)
        assertEquals(now + 10 * TimeConstants.MINUTE_MS, log.scheduledDueEpochMs)
        assertEquals(SessionMode.TODAY, log.mode)
        assertFalse(outcome.mistakeRemoved)
    }

    @Test
    fun gradeComposesMistakeStateMachineAcrossCalls() {
        var card = newCard()
        val s1 = engine.grade(card, Grade.AGAIN, "s1")
        card = s1.card
        assertFalse(card.inMistakeBook)
        assertEquals(1, card.againCount)
        // 第一次 AGAIN 的日志 stateAfter 是 LEARNING
        assertEquals(CardState.LEARNING, s1.log.stateAfter)

        val s2 = engine.grade(card, Grade.AGAIN, "s1")
        card = s2.card
        assertTrue(card.inMistakeBook)
        assertEquals(2, card.againCount)

        // 连续 3 次通过移出
        card = engine.grade(card, Grade.HARD, "s1").card
        card = engine.grade(card, Grade.GOOD, "s1").card
        val removed = engine.grade(card, Grade.EASY, "s1")
        assertTrue(removed.mistakeRemoved)
        assertFalse(removed.card.inMistakeBook)
        assertEquals(0, removed.card.againCount)
        assertEquals(0, removed.card.goodStreak)
    }

    @Test
    fun mistakeSessionUsesMistakesMode() {
        val card = newCard().copy(inMistakeBook = true, againCount = 2, state = CardState.REVIEW, intervalDays = 1.0)
        val outcome = engine.grade(card, Grade.GOOD, sessionId = "mistake-sess", mode = SessionMode.MISTAKES)
        assertEquals(SessionMode.MISTAKES, outcome.log.mode)
        assertEquals("mistake-sess", outcome.log.sessionId)
        assertEquals(1, outcome.card.goodStreak)
    }

    @Test
    fun previewThroughEngineMatchesGradeSchedule() {
        val card = newCard()
        val previews = engine.previewIntervals(card, now)
        val grade = engine.grade(card, Grade.EASY, "s")
        val easyPreview = previews.first { it.grade == Grade.EASY }
        assertEquals(grade.log.intervalAfterMs, easyPreview.intervalMs)
        assertEquals("4天", easyPreview.label.compactZh)
    }

    @Test
    fun dailyCountersIntegrateWithGradeStates() {
        var counters = emptyMap<String, DailyCount>()
        val dayKey = "2026-12-04"

        // NEW GOOD → new +1（LEARNING 步）
        val first = engine.grade(newCard(), Grade.GOOD, "s")
        counters = DailyCounters.recordGrade(counters, dayKey, first.log.stateBefore)
        assertEquals(DailyCount(new = 1, review = 0), DailyCounters.get(counters, dayKey))

        // LEARNING step1 GOOD 毕业：stateBefore=LEARNING → 不计 review
        val second = engine.grade(first.card, Grade.GOOD, "s")
        counters = DailyCounters.recordGrade(counters, dayKey, second.log.stateBefore)
        assertEquals(DailyCount(new = 1, review = 0), DailyCounters.get(counters, dayKey))

        // REVIEW AGAIN lapse：stateBefore=REVIEW → review +1
        val reviewCard = second.card.copy(state = CardState.REVIEW, intervalDays = 1.0)
        val third = engine.grade(reviewCard, Grade.AGAIN, "s")
        counters = DailyCounters.recordGrade(counters, dayKey, third.log.stateBefore)
        assertEquals(DailyCount(new = 1, review = 1), DailyCounters.get(counters, dayKey))
    }
}
