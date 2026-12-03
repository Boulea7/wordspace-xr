package io.github.boulea7.wordspace.core

import java.util.UUID

/**
 * 一次评级的完整结果：调度后的卡片（SRS + 错词标记）、可直接追加的 [ReviewLog]、
 * 调度转移快照，以及错词本移出提示信号。
 */
data class GradeOutcome(
    val card: Card,
    val log: ReviewLog,
    val transition: Transition,
    val mistakeRemoved: Boolean,
)

/**
 * 学习会话评级入口：把 [Scheduler]（SM-2 调度）与 [Mistakes]（错词状态机）
 * 组合成一次完整评级，并构造只追加的 [ReviewLog]。
 *
 * 会话控制器（Android 层）每次捏合确认调用一次 [grade]，随后：
 * 1. 用 [GradeOutcome.card] 替换仓库中的卡片；
 * 2. 追加 [GradeOutcome.log]；
 * 3. 用 [DailyCounters.recordGrade] 更新当日计数；
 * 4. 触发 [JsonStore.save]（合并/强制策略在 Android 仓库层）。
 */
class StudyEngine(
    private val clock: Clock = SystemClock,
    private val idGenerator: () -> String = { "log-${UUID.randomUUID()}" },
) {

    /**
     * 对一张卡执行评级。
     *
     * @param sessionId 当前会话 id（SessionRecord.id）
     * @param mode 今日学习 / 错词练习
     * @param nowMs 可选注入时间；默认取 [clock]
     */
    fun grade(
        card: Card,
        grade: Grade,
        sessionId: String,
        mode: SessionMode = SessionMode.TODAY,
        nowMs: Long = clock.nowMillis(),
    ): GradeOutcome {
        val transition = Scheduler.transition(card, grade, nowMs)
        val scheduledCard = transition.card
        val finalCard = Mistakes.applyGrade(scheduledCard, grade)
        val mistakeRemoved = Mistakes.removedByGrade(scheduledCard, finalCard)

        val log = ReviewLog(
            id = idGenerator(),
            sessionId = sessionId,
            cardId = card.id,
            deckId = card.deckId,
            gradedAtEpochMs = nowMs,
            grade = grade,
            q = grade.q,
            efBefore = transition.efBefore,
            efAfter = transition.efAfter,
            stateBefore = transition.stateBefore,
            stateAfter = transition.stateAfter,
            intervalBeforeMs = transition.intervalBeforeMs,
            intervalAfterMs = transition.intervalAfterMs,
            scheduledDueEpochMs = transition.dueEpochMs,
            mode = mode,
        )
        return GradeOutcome(
            card = finalCard,
            log = log,
            transition = transition,
            mistakeRemoved = mistakeRemoved,
        )
    }

    /** 四评级预览（透传 [Scheduler]，保证按钮文案与 [grade] 同路径）。 */
    fun previewIntervals(card: Card, nowMs: Long = clock.nowMillis()): List<GradePreview> =
        Scheduler.previewIntervals(card, nowMs)
}
