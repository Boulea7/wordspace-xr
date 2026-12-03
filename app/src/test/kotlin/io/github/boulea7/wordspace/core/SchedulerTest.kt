package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC 第 9 节调度表的逐格验证：四个评级在 NEW / LEARNING(step0/1) / RELEARNING / REVIEW
 * 下的状态、步索引、间隔、EF、lapse 与预览文案；含 EF 下限与确定性。
 */
class SchedulerTest {

    private val now = 1_733_300_000_000L
    private val minute = TimeConstants.MINUTE_MS
    private val day = TimeConstants.DAY_MS

    private fun newCard(ef: Double = Card.DEFAULT_EF): Card = Card(
        id = "d1:0001",
        deckId = "d1",
        word = "abandon",
        ipa = "əˈbændən",
        meaningZh = "放弃；抛弃",
        ef = ef,
        createdAtEpochMs = now - 10_000,
    )

    private fun learningCard(step: Int, ef: Double = 2.5): Card = newCard(ef).copy(
        state = CardState.LEARNING,
        stepIndex = step,
        introducedAtEpochMs = now - 60_000,
        lastReviewedAtEpochMs = now - 60_000,
        dueEpochMs = now - 1,
    )

    private fun reviewCard(intervalDays: Double = 1.0, ef: Double = 2.5, lapses: Int = 0): Card =
        newCard(ef).copy(
            state = CardState.REVIEW,
            stepIndex = 0,
            intervalDays = intervalDays,
            lapses = lapses,
            introducedAtEpochMs = now - 10L * day,
            lastReviewedAtEpochMs = now - intervalDays.toLong() * day,
            dueEpochMs = now - 1,
        )

    // ---- EF 公式（SPEC 9.1 参考值） ----

    @Test
    fun efUpdatesMatchSpecTable() {
        assertEquals(2.18, Scheduler.updatedEf(2.5, 2), 1e-9) // AGAIN q2: -0.32
        assertEquals(2.36, Scheduler.updatedEf(2.5, 3), 1e-9) // HARD q3: -0.14
        assertEquals(2.50, Scheduler.updatedEf(2.5, 4), 1e-9) // GOOD q4: 0.00
        assertEquals(2.60, Scheduler.updatedEf(2.5, 5), 1e-9) // EASY q5: +0.10
    }

    @Test
    fun efNeverBelowFloor() {
        assertEquals(Card.EF_MIN, Scheduler.updatedEf(1.3, 2), 1e-9)
        assertEquals(Card.EF_MIN, Scheduler.updatedEf(1.3, 3), 1e-9)
        // 连续 AGAIN 也不会跌破 1.3。
        var ef = 2.5
        repeat(20) { ef = Scheduler.updatedEf(ef, 2) }
        assertEquals(Card.EF_MIN, ef, 1e-9)
    }

    // ---- NEW 行（SPEC 9.2 表前四行） ----

    @Test
    fun newAgainGoesToLearningStep0OneMinute() {
        val t = Scheduler.transition(newCard(), Grade.AGAIN, now)
        assertEquals(CardState.LEARNING, t.stateAfter)
        assertEquals(0, t.stepIndexAfter)
        assertEquals(now + minute, t.dueEpochMs)
        assertEquals(minute, t.intervalAfterMs)
        assertEquals(2.18, t.efAfter, 1e-9)
        assertEquals(0, t.card.lapses)
        assertEquals(0, t.card.reps)
        assertEquals(now, t.card.introducedAtEpochMs)
        assertEquals(now, t.card.lastReviewedAtEpochMs)
    }

    @Test
    fun newHardGoesToLearningStep0OneMinute() {
        val t = Scheduler.transition(newCard(), Grade.HARD, now)
        assertEquals(CardState.LEARNING, t.stateAfter)
        assertEquals(0, t.stepIndexAfter)
        assertEquals(now + minute, t.dueEpochMs)
        assertEquals(2.36, t.efAfter, 1e-9)
    }

    @Test
    fun newGoodGoesToLearningStep1TenMinutes() {
        val t = Scheduler.transition(newCard(), Grade.GOOD, now)
        assertEquals(CardState.LEARNING, t.stateAfter)
        assertEquals(1, t.stepIndexAfter)
        assertEquals(now + 10 * minute, t.dueEpochMs)
        assertEquals(10 * minute, t.intervalAfterMs)
        assertEquals(2.5, t.efAfter, 1e-9)
        assertEquals(1, t.card.reps)
    }

    @Test
    fun newEasyGraduatesToReviewFourDays() {
        val t = Scheduler.transition(newCard(), Grade.EASY, now)
        assertEquals(CardState.REVIEW, t.stateAfter)
        assertEquals(0, t.stepIndexAfter)
        assertEquals(4.0, t.card.intervalDays, 0.0)
        assertEquals(now + 4 * day, t.dueEpochMs)
        assertEquals(4 * day, t.intervalAfterMs)
        assertEquals(2.6, t.efAfter, 1e-9)
        assertEquals(1, t.card.reps)
    }

    // ---- LEARNING step 0 ----

    @Test
    fun learningStep0Transitions() {
        val step0 = learningCard(step = 0)

        val again = Scheduler.transition(step0, Grade.AGAIN, now)
        assertEquals(CardState.LEARNING, again.stateAfter)
        assertEquals(0, again.stepIndexAfter)
        assertEquals(now + minute, again.dueEpochMs)

        val hard = Scheduler.transition(step0, Grade.HARD, now)
        assertEquals(CardState.LEARNING, hard.stateAfter)
        assertEquals(1, hard.stepIndexAfter)
        assertEquals(now + 10 * minute, hard.dueEpochMs)
        assertEquals(2.36, hard.efAfter, 1e-9)

        val good = Scheduler.transition(step0, Grade.GOOD, now)
        assertEquals(1, good.stepIndexAfter)
        assertEquals(now + 10 * minute, good.dueEpochMs)

        val easy = Scheduler.transition(step0, Grade.EASY, now)
        assertEquals(CardState.REVIEW, easy.stateAfter)
        assertEquals(4.0, easy.card.intervalDays, 0.0)
        assertEquals(now + 4 * day, easy.dueEpochMs)
    }

    // ---- LEARNING step 1 ----

    @Test
    fun learningStep1Transitions() {
        val step1 = learningCard(step = 1)

        val again = Scheduler.transition(step1, Grade.AGAIN, now)
        assertEquals(CardState.LEARNING, again.stateAfter)
        assertEquals(0, again.stepIndexAfter)
        assertEquals(now + minute, again.dueEpochMs)

        val hard = Scheduler.transition(step1, Grade.HARD, now)
        assertEquals(CardState.REVIEW, hard.stateAfter)
        assertEquals(1.0, hard.card.intervalDays, 0.0)
        assertEquals(now + day, hard.dueEpochMs)

        val good = Scheduler.transition(step1, Grade.GOOD, now)
        assertEquals(CardState.REVIEW, good.stateAfter)
        assertEquals(1.0, good.card.intervalDays, 0.0)
        assertEquals(now + day, good.dueEpochMs)

        val easy = Scheduler.transition(step1, Grade.EASY, now)
        assertEquals(CardState.REVIEW, easy.stateAfter)
        assertEquals(4.0, easy.card.intervalDays, 0.0)
        assertEquals(now + 4 * day, easy.dueEpochMs)
    }

    // ---- RELEARNING 阶梯与 REVIEW lapse ----

    @Test
    fun relearningUsesSameLadderAndKeepsStateUntilGraduation() {
        val relStep0 = reviewCard(lapses = 1).copy(
            state = CardState.RELEARNING, stepIndex = 0, intervalDays = 0.0,
        )

        val goodAtStep0 = Scheduler.transition(relStep0, Grade.GOOD, now)
        assertEquals(CardState.RELEARNING, goodAtStep0.stateAfter)
        assertEquals(1, goodAtStep0.stepIndexAfter)
        assertEquals(now + 10 * minute, goodAtStep0.dueEpochMs)

        val relStep1 = goodAtStep0.card
        val goodAtStep1 = Scheduler.transition(relStep1, Grade.GOOD, now)
        assertEquals(CardState.REVIEW, goodAtStep1.stateAfter)
        assertEquals(1.0, goodAtStep1.card.intervalDays, 0.0)

        val againAtStep1 = Scheduler.transition(relStep1, Grade.AGAIN, now)
        assertEquals(CardState.RELEARNING, againAtStep1.stateAfter)
        assertEquals(0, againAtStep1.stepIndexAfter)
        assertEquals(now + minute, againAtStep1.dueEpochMs)
    }

    @Test
    fun reviewAgainCausesLapseWithFloorAndCounter() {
        val review = reviewCard(intervalDays = 6.0, ef = 2.5, lapses = 2)
        val t = Scheduler.transition(review, Grade.AGAIN, now)

        assertEquals(CardState.RELEARNING, t.stateAfter)
        assertEquals(0, t.stepIndexAfter)
        assertEquals(0.0, t.card.intervalDays, 0.0)
        assertEquals(now + minute, t.dueEpochMs)
        assertEquals(3, t.card.lapses)
        assertEquals(2.18, t.efAfter, 1e-9)
        assertEquals(0, t.card.reps)
    }

    @Test
    fun reviewGradesGrowIntervalByEfRecurrence() {
        // SPEC 9.3 参考值：I=1, EF=2.5
        val i1 = reviewCard(intervalDays = 1.0, ef = 2.5)
        assertEquals(2, Scheduler.transition(i1, Grade.HARD, now).card.intervalDays.toInt())
        assertEquals(3, Scheduler.transition(i1, Grade.GOOD, now).card.intervalDays.toInt())
        assertEquals(3, Scheduler.transition(i1, Grade.EASY, now).card.intervalDays.toInt())

        // I=6
        val i6 = reviewCard(intervalDays = 6.0, ef = 2.5)
        assertEquals(14, Scheduler.transition(i6, Grade.HARD, now).card.intervalDays.toInt())
        assertEquals(15, Scheduler.transition(i6, Grade.GOOD, now).card.intervalDays.toInt())
        assertEquals(16, Scheduler.transition(i6, Grade.EASY, now).card.intervalDays.toInt())
    }

    @Test
    fun reviewIntervalNeverBelowOneDay() {
        // EF 触底 1.3、I=1：round(1*1.3)=1。
        val card = reviewCard(intervalDays = 1.0, ef = 1.3)
        val t = Scheduler.transition(card, Grade.HARD, now)
        assertEquals(CardState.REVIEW, t.stateAfter)
        assertEquals(1, t.card.intervalDays.toInt())
        assertEquals(now + day, t.dueEpochMs)
    }

    // ---- 预览文案 ----

    @Test
    fun previewLabelsForLearningStep1MatchTaskExamples() {
        val card = learningCard(step = 1)
        val labels = Scheduler.previewIntervals(card, now).map { it.label.compactZh }
        assertEquals(listOf("<1分钟", "1天", "1天", "4天"), labels)
    }

    @Test
    fun previewLabelsForLearningStep0() {
        val card = learningCard(step = 0)
        val labels = Scheduler.previewIntervals(card, now).map { it.label.compactZh }
        assertEquals(listOf("<1分钟", "10分钟", "10分钟", "4天"), labels)
    }

    @Test
    fun previewLabelsForNewCard() {
        val labels = Scheduler.previewIntervals(newCard(), now).map { it.label.compactZh }
        // NEW：AGAIN/HARD → 1m；GOOD → 10m；EASY → 4d
        assertEquals(listOf("<1分钟", "<1分钟", "10分钟", "4天"), labels)
    }

    @Test
    fun previewUsesSamePathAsSchedule() {
        val card = reviewCard(intervalDays = 6.0)
        for (grade in Grade.entries) {
            val preview = Scheduler.preview(card, grade, now)
            val transition = Scheduler.transition(card, grade, now)
            assertEquals(transition.intervalAfterMs, preview.intervalMs)
            assertEquals(transition.dueEpochMs, now + preview.intervalMs)
            assertTrue(preview.key.isNotBlank())
        }
    }

    @Test
    fun previewFullLabelsUseSpecCopy() {
        val step1 = learningCard(step = 1)
        val hard = Scheduler.preview(step1, Grade.HARD, now)
        assertEquals("grade_preview_1d", hard.key)
        assertEquals("1 天后", hard.fullZh)
        assertEquals("1 day", hard.fullEn)

        val step0 = learningCard(step = 0)
        assertEquals("1 分钟后", Scheduler.preview(step0, Grade.AGAIN, now).fullZh)
        assertEquals("1 min", Scheduler.preview(step0, Grade.AGAIN, now).fullEn)
        assertEquals("10 分钟后", Scheduler.preview(step0, Grade.GOOD, now).fullZh)
        assertEquals("4 天后", Scheduler.preview(newCard(), Grade.EASY, now).fullZh)
    }

    @Test
    fun schedulerIsDeterministicWithoutFuzz() {
        val card = reviewCard(intervalDays = 3.0, ef = 2.36)
        val a = Scheduler.transition(card, Grade.GOOD, now)
        val b = Scheduler.transition(card, Grade.GOOD, now)
        assertEquals(a.card, b.card)
        assertEquals(a.dueEpochMs, b.dueEpochMs)
    }
}
