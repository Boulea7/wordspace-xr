package io.github.boulea7.wordspace.core

/**
 * 今日队列构建与每日限额计数（SPEC 7.6 / 9.4）。
 *
 * 初始队列顺序（任务契约）：
 *   1. 已到期的学习步卡片（state=LEARNING 且 due ≤ now，1m/10m 步重复，不占限额）；
 *   2. 到期复习/重学卡片（REVIEW/RELEARNING 且 due ≤ now），最多 `dailyReview - 今日 review 计数`；
 *   3. 新卡（NEW），最多 `dailyNew - 今日 new 计数`。
 *
 * 会话运行时的交错（每轮先取到期复习再取新卡/学习步、学习步到期重新入队）
 * 由会话控制器在 [TodayQueue.items] 基础上驱动；本类只负责按限额截断的当日队列与计数。
 *
 * 「今天」按 [StudyCalendar] 的 04:00 分界计算，计数键为学习日 `yyyy-MM-dd`。
 */
object QueueBuilder {

    /**
     * 构建今日队列。
     *
     * @param cards 全量卡片（仓库内存态）
     * @param settings 当前设置（限额 + 生效词库）
     * @param counters 每日计数表（键为学习日）
     * @param nowMs 当前时间（注入）
     * @param calendar 学习日日历（注入 ZoneId / 分界小时）
     * @param activeDeckIds 显式词库集合；`null` 时使用 [Settings.effectiveActiveDeckIds]，
     *        仍为空则视为全部词库。传入**空集合**表示用户显式关闭了全部词库，
     *        队列范围为空（今日页展示「没有启用的词库」空态）。
     */
    fun buildTodayQueue(
        cards: List<Card>,
        settings: Settings,
        counters: Map<String, DailyCount>,
        nowMs: Long,
        calendar: StudyCalendar,
        activeDeckIds: Collection<String>? = null,
    ): TodayQueue {
        val dayKey = calendar.currentDayKey(nowMs)
        val todayCount = counters[dayKey] ?: DailyCount()

        // null（未显式指定）→ 回退设置；设置也为空 → null 集合表示全部词库。
        // 非 null（含空集合）→ 原样使用：空集合 = 没有任何启用词库。
        val activeSet: Set<String>? = when {
            activeDeckIds != null -> activeDeckIds.toSet()
            else -> settings.effectiveActiveDeckIds().takeIf { it.isNotEmpty() }?.toSet()
        }
        val deckOrder = (activeSet ?: emptySet()).toList()

        val inScope = cards.filter { activeSet == null || it.deckId in activeSet }

        // 1) 到期学习步（NEW 卡进入学习阶梯后的 1m/10m 重复），全部纳入，不受限额截断。
        val learningDue = inScope
            .filter { it.state == CardState.LEARNING && it.dueEpochMs <= nowMs }
            .sortedByDueThenId()

        // 2) 到期复习 / 重学（RELEARNING 是 lapse 后的 1m 重学，计入 review 限额）。
        val reviewQuota = (settings.dailyReview - todayCount.review).coerceAtLeast(0)
        val reviewDueAll = inScope
            .filter { it.state == CardState.REVIEW || it.state == CardState.RELEARNING }
            .filter { it.dueEpochMs <= nowMs }
            .sortedByDueThenId()
        val reviewQueued = reviewDueAll.take(reviewQuota)

        // 3) 新卡。
        val newQuota = (settings.dailyNew - todayCount.new).coerceAtLeast(0)
        val newAll = inScope
            .filter { it.state == CardState.NEW }
            .sortedWith(
                compareBy<Card> { deckOrder.indexOf(it.deckId).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
                    .thenBy { it.id },
            )
        val newQueued = newAll.take(newQuota)

        val items = learningDue + reviewQueued + newQueued

        val counts = QueueCounts(
            dayKey = dayKey,
            todayNewCount = todayCount.new,
            todayReviewCount = todayCount.review,
            dailyNewLimit = settings.dailyNew,
            dailyReviewLimit = settings.dailyReview,
            newQuota = newQuota,
            reviewQuota = reviewQuota,
            newAvailable = newAll.size,
            reviewDueTotal = reviewDueAll.size,
            learningDueTotal = learningDue.size,
            newQueued = newQueued.size,
            reviewQueued = reviewQueued.size,
            learningQueued = learningDue.size,
            reviewDeferredByLimit = (reviewDueAll.size - reviewQueued.size).coerceAtLeast(0),
            newDeferredByLimit = (newAll.size - newQueued.size).coerceAtLeast(0),
        )

        return TodayQueue(items = items, counts = counts)
    }

    /** 卡片是否当前到期（due ≤ now）；NEW 卡的 due=0 但按状态单独取，不走此判断。 */
    fun isDue(card: Card, nowMs: Long): Boolean =
        card.state != CardState.NEW && card.dueEpochMs <= nowMs

    private fun List<Card>.sortedByDueThenId(): List<Card> =
        sortedWith(compareBy<Card> { it.dueEpochMs }.thenBy { it.id })
}

/** 今日队列结果。 */
data class TodayQueue(
    /** 初始有序队列：学习步到期 → 复习到期（限额内）→ 新卡（限额内）。 */
    val items: List<Card>,
    val counts: QueueCounts,
) {
    val total: Int get() = items.size
    val isEmpty: Boolean get() = items.isEmpty()
}

/** 今日队列计数与限额快照（今日页/统计窗直接消费）。 */
data class QueueCounts(
    val dayKey: String,
    val todayNewCount: Int,
    val todayReviewCount: Int,
    val dailyNewLimit: Int,
    val dailyReviewLimit: Int,
    /** 本次建队实际可用的新卡/复习差额额度。 */
    val newQuota: Int,
    val reviewQuota: Int,
    /** 范围内各池总量（截断前）。 */
    val newAvailable: Int,
    val reviewDueTotal: Int,
    val learningDueTotal: Int,
    /** 实际入队数量。 */
    val newQueued: Int,
    val reviewQueued: Int,
    val learningQueued: Int,
    /** 因限额未入队的数量（额度是上限不是目标，不累积）。 */
    val reviewDeferredByLimit: Int,
    val newDeferredByLimit: Int,
) {
    /** 今日剩余可学新词额度（设置改限额后即时反映）。 */
    val remainingNew: Int get() = (dailyNewLimit - todayNewCount).coerceAtLeast(0)
    val remainingReview: Int get() = (dailyReviewLimit - todayReviewCount).coerceAtLeast(0)

    /** 今日页主数字：待学总数（队列长度口径）。 */
    val queuedTotal: Int get() = newQueued + reviewQueued + learningQueued
}

/**
 * 每日计数表的纯函数更新（SPEC 9.4）。
 *
 * - `new`：当天首次 NEW→LEARNING/REVIEW 的卡（stateBefore=NEW），每张卡每天最多一次；
 * - `review`：当天对 REVIEW/RELEARNING 状态卡的评级次数（含 lapse 重学评级）；
 *   LEARNING 学习步卡的重复评级不计入 review 上限。
 */
object DailyCounters {

    /** 按一次评级的前后状态更新计数表，返回新 Map（不可变风格，便于测试与串行保存）。 */
    fun recordGrade(
        counters: Map<String, DailyCount>,
        dayKey: String,
        stateBefore: CardState,
    ): Map<String, DailyCount> {
        val current = counters[dayKey] ?: DailyCount()
        val incrementNew = if (stateBefore == CardState.NEW) 1 else 0
        val incrementReview =
            if (stateBefore == CardState.REVIEW || stateBefore == CardState.RELEARNING) 1 else 0
        if (incrementNew == 0 && incrementReview == 0) return counters
        val updated = current.copy(
            new = current.new + incrementNew,
            review = current.review + incrementReview,
        )
        return counters + (dayKey to updated)
    }

    fun get(counters: Map<String, DailyCount>, dayKey: String): DailyCount =
        counters[dayKey] ?: DailyCount()
}
