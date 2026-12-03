package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SPEC 第 8 节错词本状态机的逐条规则。 */
class MistakesTest {

    private fun card(
        againCount: Int = 0,
        goodStreak: Int = 0,
        inBook: Boolean = false,
    ): Card = Card(
        id = "c1", deckId = "d1", word = "abandon", meaningZh = "放弃",
        againCount = againCount, goodStreak = goodStreak, inMistakeBook = inBook,
    )

    @Test
    fun firstAgainDoesNotEnterBook() {
        val after = Mistakes.applyGrade(card(), Grade.AGAIN)
        assertEquals(1, after.againCount)
        assertEquals(0, after.goodStreak)
        assertFalse(after.inMistakeBook)
    }

    @Test
    fun secondAgainEntersBook() {
        val first = Mistakes.applyGrade(card(), Grade.AGAIN)
        val second = Mistakes.applyGrade(first, Grade.AGAIN)
        assertEquals(2, second.againCount)
        assertEquals(0, second.goodStreak)
        assertTrue(second.inMistakeBook)
    }

    @Test
    fun threeConsecutivePassesRemoveFromBookAndReset() {
        var c = card(againCount = 2, inBook = true)
        c = Mistakes.applyGrade(c, Grade.HARD)
        assertTrue(c.inMistakeBook)
        assertEquals(1, c.goodStreak)
        assertEquals(2, c.againCount) // 计数在移出前保留

        c = Mistakes.applyGrade(c, Grade.GOOD)
        assertEquals(2, c.goodStreak)
        assertTrue(c.inMistakeBook)

        val beforeThird = c
        c = Mistakes.applyGrade(c, Grade.EASY)
        assertFalse(c.inMistakeBook)
        assertEquals(0, c.goodStreak)
        assertEquals(0, c.againCount)
        assertTrue(Mistakes.removedByGrade(beforeThird, c))
    }

    @Test
    fun againWhileInBookResetsStreakAndKeepsBook() {
        var c = card(againCount = 2, goodStreak = 2, inBook = true)
        c = Mistakes.applyGrade(c, Grade.AGAIN)
        assertTrue(c.inMistakeBook)
        assertEquals(0, c.goodStreak)
        assertEquals(3, c.againCount)

        // 之后需要重新连续 3 次通过才移出
        c = Mistakes.applyGrade(c, Grade.GOOD)
        assertEquals(1, c.goodStreak)
        c = Mistakes.applyGrade(c, Grade.GOOD)
        assertEquals(2, c.goodStreak)
        c = Mistakes.applyGrade(c, Grade.GOOD)
        assertFalse(c.inMistakeBook)
    }

    @Test
    fun passesOutsideBookDoNotMaintainStreak() {
        val c = card(againCount = 1, inBook = false)
        val after = Mistakes.applyGrade(c, Grade.GOOD)
        assertFalse(after.inMistakeBook)
        assertEquals(0, after.goodStreak)
        assertEquals(1, after.againCount)
    }

    @Test
    fun reEnterAfterResetRequiresTwoAgain() {
        // 移出后计数清零：一次 AGAIN 不进本，第二次才进。
        var c = card(againCount = 0, goodStreak = 0, inBook = false)
        c = Mistakes.applyGrade(c, Grade.AGAIN)
        assertFalse(c.inMistakeBook)
        c = Mistakes.applyGrade(c, Grade.AGAIN)
        assertTrue(c.inMistakeBook)
    }

    @Test
    fun mistakeQueueAndOrdering() {
        val now = 1_733_300_000_000L
        val inBookDue = card().copy(
            id = "a", inMistakeBook = true, dueEpochMs = now - 1,
            lastReviewedAtEpochMs = now - 1000,
        )
        val inBookFuture = card().copy(
            id = "b", inMistakeBook = true, dueEpochMs = now + 10_000,
            lastReviewedAtEpochMs = now - 2000,
        )
        val notInBook = card().copy(id = "c", dueEpochMs = now - 1)
        val all = listOf(inBookFuture, inBookDue, notInBook)

        assertEquals(2, Mistakes.count(all))
        val due = Mistakes.mistakeQueue(all, now, dueOnly = true)
        assertEquals(listOf("a"), due.map { it.id })

        val every = Mistakes.mistakeQueue(all, now, dueOnly = false)
        // 列表按 lastReviewedAt 倒序：a(now-1000) 新于 b(now-2000)
        assertEquals(listOf("a", "b"), every.map { it.id })
    }
}
