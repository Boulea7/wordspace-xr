package io.github.boulea7.wordspace.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 可注入时钟：核心逻辑不直接调用 `System.currentTimeMillis()`，
 * 生产环境用 [SystemClock]，测试注入固定时钟或直接传 `nowMs`。
 */
interface Clock {
    fun nowMillis(): Long
}

object SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

/**
 * 学习日日历。WordSpace 的「今天」按 Anki 式 04:00 分界
 * （任务契约：day boundary at 04:00 local）：本地时间 00:00–03:59 的评级
 * 仍属于前一个学习日。[rolloverHour] 可注入以便测试或未来调整。
 *
 * 计数键统一为学习日的 `yyyy-MM-dd`（即分界时刻所在日历日的前一天标签）。
 */
class StudyCalendar(
    val zone: ZoneId = ZoneId.systemDefault(),
    val rolloverHour: Int = DEFAULT_ROLLOVER_HOUR,
) {
    /** 返回 epoch ms 所属学习日的日历日期（键用其 ISO 字符串）。 */
    fun studyDay(epochMs: Long): LocalDate {
        val zoned = Instant.ofEpochMilli(epochMs).atZone(zone)
        return if (zoned.hour < rolloverHour) zoned.toLocalDate().minusDays(1)
        else zoned.toLocalDate()
    }

    fun dayKey(epochMs: Long): String = studyDay(epochMs).toString()

    /** 某学习日 D 的起点 epoch ms = D 日 [rolloverHour]:00 本地。 */
    fun dayStartEpochMs(studyDay: LocalDate): Long =
        studyDay.atStartOfDay(zone).plusHours(rolloverHour.toLong()).toInstant().toEpochMilli()

    /** 某学习日 D 的终点（= 下一学习日起点）epoch ms。 */
    fun dayEndEpochMs(studyDay: LocalDate): Long = dayStartEpochMs(studyDay.plusDays(1))

    fun currentStudyDay(nowMs: Long): LocalDate = studyDay(nowMs)

    fun currentDayKey(nowMs: Long): String = dayKey(nowMs)

    companion object {
        const val DEFAULT_ROLLOVER_HOUR = 4
    }
}

/** 毫秒/分钟/天常量，调度表唯一时间来源（SPEC 9.2）。 */
object TimeConstants {
    const val MINUTE_MS: Long = 60_000L
    const val STEP_1_MINUTES: Long = 1L
    const val STEP_2_MINUTES: Long = 10L
    const val STEP_1_MS: Long = STEP_1_MINUTES * MINUTE_MS
    const val STEP_2_MS: Long = STEP_2_MINUTES * MINUTE_MS
    const val DAY_MS: Long = 24L * 60L * MINUTE_MS

    const val GRADUATE_GOOD_DAYS: Int = 1
    const val GRADUATE_EASY_DAYS: Int = 4
}
