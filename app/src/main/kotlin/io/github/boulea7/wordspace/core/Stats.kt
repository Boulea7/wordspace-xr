package io.github.boulea7.wordspace.core

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

/** 某学习日的评级数（柱状图/日历聚合）。 */
data class DayCount(val dayKey: String, val count: Int)

/**
 * 学习日历热力图的一格。
 * @param dayKey 学习日 `yyyy-MM-dd`；null 表示今天之后的补位格（渲染为透明空位，不计档）。
 * @param count 该学习日的评级条数（无日志补 0）。
 */
data class HeatCell(val dayKey: String?, val count: Int)

/** 未来某天的预计到期卡片数（预测）。 */
data class ForecastDay(val dayKey: String, val date: LocalDate, val dueCount: Int)

/** 近 30 天保留率；样本 < 20 时 [percent] 为 null（UI 显示「样本不足」）。 */
data class Retention(val percent: Int?, val sample: Int, val passed: Int)

/** 词库进度（SPEC 9.5）。 */
data class DeckProgress(
    val deckId: String,
    val learned: Int,
    val total: Int,
    val due: Int,
)

/** 统计看板快照（Stats 第二窗口与统计页共用）。 */
data class StatsSnapshot(
    val todayGraded: Int,
    val todayUniqueCards: Int,
    val todayAgain: Int,
    val streakDays: Int,
    val totalStudied: Int,
    val totalReviews: Int,
    val retention30: Retention,
    val gradeDistribution: Map<Grade, Int>,
    val last7Days: List<DayCount>,
    val last30Days: List<DayCount>,
    /** 近 18 周学习日历网格：外层 18 个周列、每列 7 行（周一→周日），严格 126 格。 */
    val calendarGrid: List<List<HeatCell>>,
    val forecastNext7Days: List<ForecastDay>,
    val deckProgress: List<DeckProgress>,
    val nextDueEpochMs: Long?,
)

/**
 * 统计口径（SPEC 9.5）。所有时间经 [StudyCalendar] 按 04:00 学习日聚合，
 * 与队列/计数使用同一分界。
 */
object Stats {

    /** 今日评级行数（ReviewLog 条数）。 */
    fun todayStudied(logs: List<ReviewLog>, nowMs: Long, calendar: StudyCalendar): Int {
        val key = calendar.currentDayKey(nowMs)
        return logs.count { calendar.dayKey(it.gradedAtEpochMs) == key }
    }

    /** 今日涉及的去重卡片数。 */
    fun todayUniqueCards(logs: List<ReviewLog>, nowMs: Long, calendar: StudyCalendar): Int {
        val key = calendar.currentDayKey(nowMs)
        return logs.filter { calendar.dayKey(it.gradedAtEpochMs) == key }
            .map { it.cardId }.toSet().size
    }

    /** 今日 AGAIN 次数。 */
    fun todayAgain(logs: List<ReviewLog>, nowMs: Long, calendar: StudyCalendar): Int {
        val key = calendar.currentDayKey(nowMs)
        return logs.count {
            calendar.dayKey(it.gradedAtEpochMs) == key && it.grade == Grade.AGAIN
        }
    }

    /**
     * 连续学习天数：从 ReviewLog 的评级学习日集合计算。
     * 今天有评级则连续到今天；否则若昨天有评级则连续到昨天；再往前断档为 0。
     */
    fun streakDays(logs: List<ReviewLog>, nowMs: Long, calendar: StudyCalendar): Int {
        val activeDays = logs.map { calendar.studyDay(it.gradedAtEpochMs) }.toSet()
        val today = calendar.currentStudyDay(nowMs)
        var cursor = if (today in activeDays) today else today.minusDays(1)
        var streak = 0
        while (cursor in activeDays) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * 近 30 天保留率：近 30 个学习日内 `stateBefore=REVIEW` 的日志中
     * `grade != AGAIN` 的比例（百分比整数）；样本 < 20 返回 [Retention.percent]=null。
     */
    fun retentionLast30Days(logs: List<ReviewLog>, nowMs: Long, calendar: StudyCalendar): Retention {
        val today = calendar.currentStudyDay(nowMs)
        val cutoff = today.minusDays(RETENTION_WINDOW_DAYS - 1L)
        val window = logs.filter { log ->
            val day = calendar.studyDay(log.gradedAtEpochMs)
            !day.isBefore(cutoff) && !day.isAfter(today) && log.stateBefore == CardState.REVIEW
        }
        val sample = window.size
        val passed = window.count { it.grade != Grade.AGAIN }
        val percent = if (sample < MIN_RETENTION_SAMPLE) null
        else (passed * 100.0 / sample).roundToInt()
        return Retention(percent = percent, sample = sample, passed = passed)
    }

    /** 全部日志按 grade 计数。 */
    fun gradeDistribution(logs: List<ReviewLog>): Map<Grade, Int> =
        Grade.entries.associateWith { g -> logs.count { it.grade == g } }

    /** 最近 [days] 个学习日（含今天）的评级数序列，无评级日补 0，按日期升序。 */
    fun lastDayCounts(logs: List<ReviewLog>, nowMs: Long, calendar: StudyCalendar, days: Int): List<DayCount> {
        val today = calendar.currentStudyDay(nowMs)
        val countsByKey = logs.groupingBy { calendar.dayKey(it.gradedAtEpochMs) }.eachCount()
        // 升序：today-(days-1) … today，便于柱状图从左到右。
        return (days - 1 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            val key = day.toString()
            DayCount(dayKey = key, count = countsByKey[key] ?: 0)
        }
    }

    /**
     * 近 [weeks] 周学习日历网格（热力图数据源）。
     *
     * 以 [calendar] 的当前学习日为今天，取本周一 `today.with(MONDAY)`；首列周一为
     * 本周一再往前 `weeks - 1` 周。返回 [weeks] 个周列，每列 7 行（周一→周日），
     * 严格 `weeks × 7` 格（默认 18×7=126）。日期晚于今天的格为
     * [HeatCell.dayKey]=null 的补位格；其余格按 [StudyCalendar.dayKey] 聚合
     * ReviewLog 计数，无日志补 0。
     */
    fun calendarGrid(
        logs: List<ReviewLog>,
        nowMs: Long,
        calendar: StudyCalendar,
        weeks: Int = CALENDAR_WEEKS,
    ): List<List<HeatCell>> {
        val today = calendar.currentStudyDay(nowMs)
        val thisMonday = today.with(DayOfWeek.MONDAY)
        val firstMonday = thisMonday.minusWeeks((weeks - 1).toLong())
        val countsByKey = logs.groupingBy { calendar.dayKey(it.gradedAtEpochMs) }.eachCount()
        return (0 until weeks).map { week ->
            val monday = firstMonday.plusWeeks(week.toLong())
            (0 until DAYS_PER_WEEK).map { row ->
                val day = monday.plusDays(row.toLong())
                if (day.isAfter(today)) {
                    HeatCell(dayKey = null, count = 0)
                } else {
                    val key = day.toString()
                    HeatCell(dayKey = key, count = countsByKey[key] ?: 0)
                }
            }
        }
    }

    /**
     * 热力图色阶桶：0 条→0（轨道色）；1–2→1；3–5→2；6–10→3；≥11→4（最深陶土档）。
     */
    fun heatBucket(count: Int): Int = when {
        count <= 0 -> 0
        count <= HEAT_BUCKET_1_MAX -> 1
        count <= HEAT_BUCKET_2_MAX -> 2
        count <= HEAT_BUCKET_3_MAX -> 3
        else -> 4
    }

    /** 未来 7 个学习日（含今天）的预计到期卡片数。 */
    fun forecastNext7Days(cards: List<Card>, nowMs: Long, calendar: StudyCalendar): List<ForecastDay> {        val today = calendar.currentStudyDay(nowMs)
        val buckets = LongArray(FORECAST_DAYS)
        for (card in cards) {
            if (card.state == CardState.NEW || card.dueEpochMs <= 0L) continue
            if (card.state != CardState.REVIEW &&
                card.state != CardState.RELEARNING &&
                card.state != CardState.LEARNING
            ) continue
            val index = if (card.dueEpochMs <= nowMs) {
                0
            } else {
                val dueDay = calendar.studyDay(card.dueEpochMs)
                java.time.temporal.ChronoUnit.DAYS.between(today, dueDay).toInt()
            }
            if (index in 0 until FORECAST_DAYS) buckets[index] += 1
        }
        return (0 until FORECAST_DAYS).map { i ->
            ForecastDay(dayKey = today.plusDays(i.toLong()).toString(), date = today.plusDays(i.toLong()), dueCount = buckets[i].toInt())
        }
    }

    /** 每词库进度：learned = state != NEW；due = 调度态且到期。 */
    fun deckProgress(decks: List<Deck>, cards: List<Card>, nowMs: Long): List<DeckProgress> =
        decks.map { deck ->
            val deckCards = cards.filter { it.deckId == deck.id }
            DeckProgress(
                deckId = deck.id,
                learned = deckCards.count { it.state != CardState.NEW },
                total = deckCards.size,
                due = deckCards.count {
                    it.state != CardState.NEW && it.dueEpochMs <= nowMs
                },
            )
        }

    /** 下一张到期卡的时间戳（所有调度态卡片中最小 due；含已逾期）；无则 null。 */
    fun nextDueEpochMs(cards: List<Card>): Long? =
        cards.filter { it.state != CardState.NEW && it.dueEpochMs > 0L }
            .minOfOrNull { it.dueEpochMs }

    /**
     * 相对到期文案（总结页 `summary_next_due`）：`现在` / `N 分钟后` / `N 小时后` / `明天` / `N 天后`。
     */
    fun relativeDueLabel(dueEpochMs: Long, nowMs: Long, language: AppLanguage, calendar: StudyCalendar): String {
        val en = language == AppLanguage.EN
        val diff = dueEpochMs - nowMs
        if (diff <= 0L) return if (en) "Now" else "现在"
        val minutes = diff / TimeConstants.MINUTE_MS
        if (minutes < 60L) {
            val n = maxOf(1L, minutes)
            return if (en) "$n min" else "${n} 分钟后"
        }
        val hours = diff / (60L * TimeConstants.MINUTE_MS)
        val dueDay = calendar.studyDay(dueEpochMs)
        val today = calendar.currentStudyDay(nowMs)
        return when {
            dueDay == today.plusDays(1) -> if (en) "Tomorrow" else "明天"
            dueDay.isAfter(today.plusDays(1)) -> {
                val days = java.time.temporal.ChronoUnit.DAYS.between(today, dueDay)
                if (en) "$days days" else "${days} 天后"
            }
            else -> if (en) "$hours h" else "${hours} 小时后"
        }
    }

    /** 一次性计算看板快照。 */
    fun snapshot(
        data: WordSpaceData,
        nowMs: Long,
        calendar: StudyCalendar,
    ): StatsSnapshot {
        val logs = data.reviewLogs
        return StatsSnapshot(
            todayGraded = todayStudied(logs, nowMs, calendar),
            todayUniqueCards = todayUniqueCards(logs, nowMs, calendar),
            todayAgain = todayAgain(logs, nowMs, calendar),
            streakDays = streakDays(logs, nowMs, calendar),
            totalStudied = data.cards.count { it.state != CardState.NEW },
            totalReviews = logs.size,
            retention30 = retentionLast30Days(logs, nowMs, calendar),
            gradeDistribution = gradeDistribution(logs),
            last7Days = lastDayCounts(logs, nowMs, calendar, 7),
            last30Days = lastDayCounts(logs, nowMs, calendar, 30),
            calendarGrid = calendarGrid(logs, nowMs, calendar),
            forecastNext7Days = forecastNext7Days(data.cards, nowMs, calendar),
            deckProgress = deckProgress(data.decks, data.cards, nowMs),
            nextDueEpochMs = nextDueEpochMs(data.cards),
        )
    }

    private const val RETENTION_WINDOW_DAYS = 30
    private const val MIN_RETENTION_SAMPLE = 20
    private const val FORECAST_DAYS = 7

    /** 学习日历默认周列数（18 周 × 7 天 = 126 格）。 */
    const val CALENDAR_WEEKS = 18
    private const val DAYS_PER_WEEK = 7
    private const val HEAT_BUCKET_1_MAX = 2
    private const val HEAT_BUCKET_2_MAX = 5
    private const val HEAT_BUCKET_3_MAX = 10
}
