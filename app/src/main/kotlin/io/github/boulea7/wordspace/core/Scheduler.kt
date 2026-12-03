package io.github.boulea7.wordspace.core

import kotlin.math.max
import kotlin.math.roundToInt

/** 间隔预览的时间单位。 */
enum class IntervalUnit { MINUTES, DAYS }

/**
 * 按钮间隔预览文案（SPEC 9.3）。
 *
 * 同一 [DurationLabel] 同时携带：
 * - [compactZh]/[compactEn]：按钮第二行短文案，任务契约样例为 `<1分钟` / `10分钟` / `1天` / `4天`；
 * - [fullZh]/[fullEn]：SPEC 12.4 键表的完整文案（如 `1 分钟后` / `1 min`）；
 * - [key]：SPEC 字符串键（`grade_preview_1m` 等固定键或 `grade_preview_min`/`grade_preview_day` 模板键）。
 *
 * 预览与实际调度都经由 [Scheduler.transition] 计算，保证「所见即所排」。
 */
data class DurationLabel(
    val intervalMs: Long,
    val amount: Long,
    val unit: IntervalUnit,
    val key: String,
    val compactZh: String,
    val compactEn: String,
    val fullZh: String,
    val fullEn: String,
) {
    fun compact(language: AppLanguage): String =
        if (language == AppLanguage.EN) compactEn else compactZh

    fun full(language: AppLanguage): String =
        if (language == AppLanguage.EN) fullEn else fullZh
}

/** 一次评级的纯计算结果：新卡片状态 + 写 ReviewLog 所需的前后快照。 */
data class Transition(
    val card: Card,
    val grade: Grade,
    val q: Int,
    val efBefore: Double,
    val efAfter: Double,
    val stateBefore: CardState,
    val stateAfter: CardState,
    val stepIndexAfter: Int,
    val intervalBeforeMs: Long,
    val intervalAfterMs: Long,
    val dueEpochMs: Long,
)

/**
 * SM-2 / Anki 式调度器（SPEC 第 9 节，唯一数学实现）。
 *
 * 纯函数对象：所有时间由调用方以 `nowMs` 注入，内部不读取系统时钟；
 * 间隔 fuzz 关闭，相同输入永远得到相同输出（确定性，便于单测与审计）。
 *
 * 与经典 SM-2 的关系（SPEC 9.2）：EF 更新公式与 1.3 下限与 SM-2 完全一致；
 * 新卡前两次接触由 1m/10m 学习步承载，毕业种子间隔为 1d（Hard/Good）/4d（Easy），
 * 毕业后统一走 `round(I × EF')` 递推（经典 SM-2 的 I(1)=1、I(2)=6 不使用）。
 */
object Scheduler {

    /**
     * EF 更新（SPEC 9.1 逐字公式）：
     * `EF_new = max(1.3, EF_old + (0.1 - (5-q) * (0.08 + (5-q) * 0.02)))`，
     * Double 计算后保留两位小数存储。
     */
    fun updatedEf(efBefore: Double, q: Int): Double {
        val delta = 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)
        val raw = max(Card.EF_MIN, efBefore + delta)
        return round2(raw)
    }

    /** 保留两位小数（正数四舍五入）。 */
    fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    /**
     * 卡片当前间隔的毫秒表示，用于 ReviewLog.intervalBeforeMs：
     * NEW = 0；学习/重学态取当前步长（stepIndex 0→1m，1→10m）；REVIEW 取 intervalDays 天。
     */
    fun currentIntervalMs(card: Card): Long = when (card.state) {
        CardState.NEW -> 0L
        CardState.LEARNING, CardState.RELEARNING ->
            if (card.stepIndex >= 1) TimeConstants.STEP_2_MS else TimeConstants.STEP_1_MS
        CardState.REVIEW -> (card.intervalDays * TimeConstants.DAY_MS).toLong()
    }

    /**
     * 计算一次评级后的完整转移（不修改入参）。
     *
     * @param nowMs 评级时刻（epoch ms），由 Clock 注入。
     */
    fun transition(card: Card, grade: Grade, nowMs: Long): Transition {
        val stateBefore = card.state
        val efBefore = card.ef
        val efAfter = updatedEf(efBefore, grade.q)
        val intervalBeforeMs = currentIntervalMs(card)

        var stateAfter = stateBefore
        var stepAfter = card.stepIndex.coerceIn(0, 1)
        var intervalAfterMs = intervalBeforeMs
        var intervalDaysAfter = card.intervalDays
        var dueEpochMs = card.dueEpochMs
        var lapsesAfter = card.lapses

        when (stateBefore) {
            CardState.NEW -> when (grade) {
                // NEW + AGAIN/HARD → 1 分钟步（step 0）
                Grade.AGAIN, Grade.HARD -> {
                    stateAfter = CardState.LEARNING
                    stepAfter = 0
                    intervalAfterMs = TimeConstants.STEP_1_MS
                    dueEpochMs = nowMs + TimeConstants.STEP_1_MS
                }
                // NEW + GOOD → 10 分钟步（step 1）
                Grade.GOOD -> {
                    stateAfter = CardState.LEARNING
                    stepAfter = 1
                    intervalAfterMs = TimeConstants.STEP_2_MS
                    dueEpochMs = nowMs + TimeConstants.STEP_2_MS
                }
                // NEW + EASY → 直接毕业，4 天
                Grade.EASY -> {
                    stateAfter = CardState.REVIEW
                    stepAfter = 0
                    intervalDaysAfter = TimeConstants.GRADUATE_EASY_DAYS.toDouble()
                    intervalAfterMs = TimeConstants.GRADUATE_EASY_DAYS * TimeConstants.DAY_MS
                    dueEpochMs = nowMs + intervalAfterMs
                }
            }

            CardState.LEARNING, CardState.RELEARNING -> {
                // RELEARNING 与 LEARNING 共用两行阶梯，区别只是状态名保持 RELEARNING 直到毕业。
                val keepState = stateBefore
                when {
                    grade == Grade.AGAIN -> {
                        stateAfter = keepState
                        stepAfter = 0
                        intervalAfterMs = TimeConstants.STEP_1_MS
                        dueEpochMs = nowMs + TimeConstants.STEP_1_MS
                    }
                    stepAfter == 0 && (grade == Grade.HARD || grade == Grade.GOOD) -> {
                        // step 0 的 HARD/GOOD 都前进到 10 分钟步
                        stateAfter = keepState
                        stepAfter = 1
                        intervalAfterMs = TimeConstants.STEP_2_MS
                        dueEpochMs = nowMs + TimeConstants.STEP_2_MS
                    }
                    stepAfter == 0 && grade == Grade.EASY -> {
                        stateAfter = CardState.REVIEW
                        stepAfter = 0
                        intervalDaysAfter = TimeConstants.GRADUATE_EASY_DAYS.toDouble()
                        intervalAfterMs = TimeConstants.GRADUATE_EASY_DAYS * TimeConstants.DAY_MS
                        dueEpochMs = nowMs + intervalAfterMs
                    }
                    stepAfter == 1 && (grade == Grade.HARD || grade == Grade.GOOD) -> {
                        // step 1 的 HARD/GOOD 毕业种子间隔 1 天
                        stateAfter = CardState.REVIEW
                        stepAfter = 0
                        intervalDaysAfter = TimeConstants.GRADUATE_GOOD_DAYS.toDouble()
                        intervalAfterMs = TimeConstants.GRADUATE_GOOD_DAYS * TimeConstants.DAY_MS
                        dueEpochMs = nowMs + intervalAfterMs
                    }
                    stepAfter == 1 && grade == Grade.EASY -> {
                        stateAfter = CardState.REVIEW
                        stepAfter = 0
                        intervalDaysAfter = TimeConstants.GRADUATE_EASY_DAYS.toDouble()
                        intervalAfterMs = TimeConstants.GRADUATE_EASY_DAYS * TimeConstants.DAY_MS
                        dueEpochMs = nowMs + intervalAfterMs
                    }
                }
            }

            CardState.REVIEW -> when (grade) {
                Grade.AGAIN -> {
                    // lapse：进入 RELEARNING step 0，间隔清零，lapses +1
                    stateAfter = CardState.RELEARNING
                    stepAfter = 0
                    intervalDaysAfter = 0.0
                    intervalAfterMs = TimeConstants.STEP_1_MS
                    dueEpochMs = nowMs + TimeConstants.STEP_1_MS
                    lapsesAfter += 1
                }
                Grade.HARD, Grade.GOOD, Grade.EASY -> {
                    // I' = max(1, round(I × EF'))；EF' 已按本评级 q 更新
                    val newDays = max(
                        1,
                        (card.intervalDays * efAfter).roundToInt(),
                    )
                    stateAfter = CardState.REVIEW
                    stepAfter = 0
                    intervalDaysAfter = newDays.toDouble()
                    intervalAfterMs = newDays * TimeConstants.DAY_MS
                    dueEpochMs = nowMs + intervalAfterMs
                }
            }
        }

        val repsAfter = if (grade == Grade.AGAIN) 0 else card.reps + 1
        val introducedAt = card.introducedAtEpochMs
            ?: if (stateBefore == CardState.NEW) nowMs else card.introducedAtEpochMs

        val updatedCard = card.copy(
            state = stateAfter,
            stepIndex = stepAfter,
            ef = efAfter,
            intervalDays = intervalDaysAfter,
            dueEpochMs = dueEpochMs,
            reps = repsAfter,
            lapses = lapsesAfter,
            introducedAtEpochMs = introducedAt,
            lastReviewedAtEpochMs = nowMs,
        )

        return Transition(
            card = updatedCard,
            grade = grade,
            q = grade.q,
            efBefore = efBefore,
            efAfter = efAfter,
            stateBefore = stateBefore,
            stateAfter = stateAfter,
            stepIndexAfter = stepAfter,
            intervalBeforeMs = intervalBeforeMs,
            intervalAfterMs = intervalAfterMs,
            dueEpochMs = dueEpochMs,
        )
    }

    /** 便捷方法：只取调度后的新卡片。 */
    fun schedule(card: Card, grade: Grade, nowMs: Long): Card =
        transition(card, grade, nowMs).card

    /**
     * 单个评级按钮的间隔预览（SPEC 9.3），与 [transition] 同一计算路径。
     */
    fun preview(card: Card, grade: Grade, nowMs: Long): DurationLabel =
        labelForInterval(transition(card, grade, nowMs).intervalAfterMs)

    /** 四个评级的预览，顺序固定 AGAIN/HARD/GOOD/EASY。 */
    fun previewIntervals(card: Card, nowMs: Long): List<GradePreview> =
        Grade.entries.map { grade ->
            val t = transition(card, grade, nowMs)
            GradePreview(grade = grade, label = labelForInterval(t.intervalAfterMs), intervalMs = t.intervalAfterMs)
        }

    /** 仅取中文短标签列表（任务契约的 `previewIntervals` 人类可读形态）。 */
    fun previewLabelsZh(card: Card, nowMs: Long): List<String> =
        previewIntervals(card, nowMs).map { it.label.compactZh }

    /** 把调度间隔毫秒格式化为预览文案。 */
    fun labelForInterval(intervalMs: Long): DurationLabel {
        if (intervalMs < TimeConstants.MINUTE_MS) {
            return DurationLabel(
                intervalMs = intervalMs, amount = 0, unit = IntervalUnit.MINUTES,
                key = "grade_preview_min",
                compactZh = "<1分钟", compactEn = "<1 min",
                fullZh = "不到 1 分钟", fullEn = "<1 min",
            )
        }
        if (intervalMs % TimeConstants.DAY_MS == 0L) {
            val days = intervalMs / TimeConstants.DAY_MS
            val key = when (days) {
                1L -> "grade_preview_1d"
                4L -> "grade_preview_4d"
                else -> "grade_preview_day"
            }
            return DurationLabel(
                intervalMs = intervalMs, amount = days, unit = IntervalUnit.DAYS, key = key,
                compactZh = "${days}天",
                compactEn = "${days} d",
                fullZh = "${days} 天后",
                fullEn = if (days == 1L) "1 day" else "${days} days",
            )
        }
        val minutes = intervalMs / TimeConstants.MINUTE_MS
        val key = when (minutes) {
            1L -> "grade_preview_1m"
            10L -> "grade_preview_10m"
            else -> "grade_preview_min"
        }
        // 1 分钟学习步按任务契约显示为 `<1分钟`（Anki 式最小步提示）。
        val compactZh = if (minutes == 1L) "<1分钟" else "${minutes}分钟"
        val compactEn = if (minutes == 1L) "<1 min" else "${minutes} min"
        return DurationLabel(
            intervalMs = intervalMs, amount = minutes, unit = IntervalUnit.MINUTES, key = key,
            compactZh = compactZh, compactEn = compactEn,
            fullZh = "${minutes} 分钟后",
            fullEn = "${minutes} min",
        )
    }

}

/** 单个评级的预览结果。 */
data class GradePreview(
    val grade: Grade,
    val label: DurationLabel,
    val intervalMs: Long,
)
