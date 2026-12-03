package io.github.boulea7.wordspace.core

/**
 * 错词本规则（SPEC 第 8 节，精确状态机，可单测）。
 *
 * 错词本是卡片上的派生标记 + 独立练习队列，不是独立词库：
 * 1. 任何 AGAIN：`againCount += 1`、`goodStreak = 0`；累计 AGAIN ≥ 2 即 `inMistakeBook = true`
 *    （可跨会话、跨天）。
 * 2. 在错词本中时，任何 HARD/GOOD/EASY：`goodStreak += 1`；连续 3 次通过后
 *    移出（`inMistakeBook = false`、`goodStreak = 0`、`againCount = 0` 重新计数）。
 *    期间再评 AGAIN 则连续计数归零且留在本中。
 * 3. 不在错词本中的卡，通过评级不维护 goodStreak（保持 0）。
 *
 * 本对象只做标记状态转移；SRS 调度由 [Scheduler] 负责，会话层依次组合两者。
 */
object Mistakes {

    /** 进入错词本所需的累计 AGAIN 次数。 */
    const val AGAIN_THRESHOLD = 2

    /** 移出错词本所需的连续通过次数。 */
    const val GOOD_STREAK_TO_REMOVE = 3

    /**
     * 应用一次评级到错词标记，返回新卡片（不修改入参）。
     * 与 [Scheduler.transition] 产出的卡片组合使用：
     * `Mistakes.applyGrade(schedulerCard, grade)`。
     */
    fun applyGrade(card: Card, grade: Grade): Card = when (grade) {
        Grade.AGAIN -> card.copy(
            againCount = card.againCount + 1,
            goodStreak = 0,
            inMistakeBook = card.inMistakeBook || card.againCount + 1 >= AGAIN_THRESHOLD,
        )

        Grade.HARD, Grade.GOOD, Grade.EASY -> {
            if (!card.inMistakeBook) {
                // 规则 3：未在错词本中，通过评级不维护 goodStreak。
                card
            } else {
                val streak = card.goodStreak + 1
                if (streak >= GOOD_STREAK_TO_REMOVE) {
                    card.copy(
                        goodStreak = 0,
                        againCount = 0,
                        inMistakeBook = false,
                    )
                } else {
                    card.copy(goodStreak = streak)
                }
            }
        }
    }

    /** 本次评级是否导致卡片移出错词本（用于 `mistakes_removed_toast`）。 */
    fun removedByGrade(before: Card, after: Card): Boolean =
        before.inMistakeBook && !after.inMistakeBook

    /** 错词本全部卡片，按最近评级时间倒序（SPEC 8.6 列表口径）。 */
    fun mistakeCards(cards: List<Card>): List<Card> =
        cards.filter { it.inMistakeBook }
            .sortedWith(compareByDescending<Card> { it.lastReviewedAtEpochMs ?: 0L }.thenBy { it.id })

    /**
     * 错词练习队列。
     * @param dueOnly true 时只取 `dueEpochMs <= nowMs` 的到期错词（含学习步/重学步）；
     *                false 时取全部错词（「练习全部错词」）。
     */
    fun mistakeQueue(cards: List<Card>, nowMs: Long, dueOnly: Boolean): List<Card> {
        val all = mistakeCards(cards)
        return if (dueOnly) all.filter { it.dueEpochMs <= nowMs } else all
    }

    /** 错词本数量（列表页/总结按钮用）。 */
    fun count(cards: List<Card>): Int = cards.count { it.inMistakeBook }
}
