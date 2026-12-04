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

/**
 * 会话统一就绪队列（SPEC 7.6）：把 [QueueBuilder] 的建队固定快照与评级后
 * 重新入队的 1m/10m 学习步卡合并为同一个队列，每项携带 `cardId` /
 * `availableAtMs` / 优先级桶，消除「固定快照全部 drain 后才处理重入」的竞态
 * （大队列下短时学习步被推迟到整个初始队列之后）。
 *
 * 每次推进都按同一规则选下一张（[poll]）：在 `availableAtMs ≤ nowMs` 的项中
 * 取桶号最小者——
 * 0. [CardState.REVIEW] / [CardState.RELEARNING] 到期复习/重学（每轮先取复习，
 *    保证复习不被新卡挤占）；
 * 1. [CardState.LEARNING] 到期学习步卡（1m/10m 步，到期即按桶回插）；
 * 2. [CardState.NEW] 新卡（availableAt=0，始终立即可学）。
 * 同桶内按 `availableAtMs`、再按入队单调序号（保持建队/重入次序）。
 *
 * 没有立即可学项但仍有未来到期项时，调用方用 [nextFuture] 取最近到期项显示
 * 学习间歇等待卡；倒计时结束后再次 [poll] 取出。队列本身不读时钟、不做倒计时。
 *
 * 仅在会话线程（主线程 UI 事件与 tick 协程）访问，非线程安全。
 */
class SessionReadyQueue {

    /** 队列项；[seq] 为入队单调序号，作为同优先级下的稳定次序。 */
    data class Entry(
        val cardId: String,
        val availableAtMs: Long,
        val bucket: Int,
        val seq: Long,
    )

    private val entries = ArrayDeque<Entry>()
    private var nextSeq = 0L
    /** 撤销回插队使用的负序号序列：在同桶同 availableAt 下排在普通入队项之前。 */
    private var nextFrontSeq = 0L

    /** 清空队列（开始新会话时）。 */
    fun reset() {
        entries.clear()
        nextSeq = 0L
        nextFrontSeq = 0L
    }

    /**
     * 用建队快照初始化队列。
     * @param forceImmediate true 时所有项视为立即可学（「练习全部错词」这类
     *        用户显式要求练习全部、不受 due 限制的队列）。
     */
    fun addInitial(cards: List<Card>, nowMs: Long, forceImmediate: Boolean = false) {
        cards.forEach { card ->
            enqueue(
                cardId = card.id,
                availableAtMs = if (forceImmediate) nowMs else availableAtOf(card),
                bucket = bucketOf(card.state),
            )
        }
    }

    /** 评级后把学习步/重学步卡以新的到期时间重新入队（SPEC 7.6；totalPlanned +1 由控制器维护）。 */
    fun enqueueReentry(cardId: String, state: CardState, dueAtMs: Long) {
        enqueue(cardId = cardId, availableAtMs = dueAtMs, bucket = bucketOf(state))
    }

    /**
     * 撤销评级时把评级后顶替上来的卡重新放回队列。该卡理论上已不在队列
     * （成为当前卡时已被 [poll] 移除），重复 id 时不重复入队。
     * 回插项在同桶内获得最前次序（保持旧实现「被顶替卡回到队列最前」的撤销语义；
     * 桶优先级仍高于次序，到期复习依旧先于学习步/新卡）。
     */
    fun requeue(card: Card, nowMs: Long, forceImmediate: Boolean = false) {
        if (entries.any { it.cardId == card.id }) return
        nextFrontSeq -= 1
        entries.addLast(
            Entry(
                cardId = card.id,
                availableAtMs = if (forceImmediate) nowMs else availableAtOf(card),
                bucket = bucketOf(card.state),
                seq = nextFrontSeq,
            ),
        )
    }

    /** 移除某张卡的全部队列项（撤销该卡评级登记的学习步重入）。 */
    fun removeForCard(cardId: String) {
        entries.removeAll { it.cardId == cardId }
    }

    /**
     * 取出并移除当前最优先的立即可学卡；没有任何 `availableAtMs ≤ nowMs` 的项时返回 null。
     */
    fun poll(nowMs: Long): String? {
        var bestIndex = -1
        var best: Entry? = null
        for (index in entries.indices) {
            val entry = entries[index]
            if (entry.availableAtMs > nowMs) continue
            val currentBest = best
            if (currentBest == null || comparePriority(entry, currentBest) < 0) {
                best = entry
                bestIndex = index
            }
        }
        if (bestIndex < 0) return null
        return entries.removeAt(bestIndex).cardId
    }

    /** 最近的未来到期项（驱动等待卡）；无未来项时返回 null。 */
    fun nextFuture(nowMs: Long): Entry? =
        entries.filter { it.availableAtMs > nowMs }.minByOrNull { it.availableAtMs }

    /**
     * 非破坏预览：复用 [poll] 的筛选条件（仅 `availableAtMs ≤ nowMs` 的立即可学项）
     * 与 [comparePriority]（bucket → availableAtMs → seq）排序，返回最优先的前
     * [depth] 个 cardId；不移除任何队列项、不改变序号。供学习页前后卡栈背景层展示
     * 「主卡之后接下来的卡」，与真实 [poll] 选取顺序保持一致。
     */
    fun peekNextIds(nowMs: Long, depth: Int): List<String> {
        if (depth <= 0) return emptyList()
        return entries
            .filter { it.availableAtMs <= nowMs }
            .sortedWith { a, b -> comparePriority(a, b) }
            .take(depth)
            .map { it.cardId }
    }

    fun size(): Int = entries.size

    fun isEmpty(): Boolean = entries.isEmpty()

    private fun enqueue(cardId: String, availableAtMs: Long, bucket: Int) {
        entries.addLast(Entry(cardId, availableAtMs, bucket, nextSeq++))
    }

    private fun comparePriority(a: Entry, b: Entry): Int =
        compareValuesBy(a, b, { it.bucket }, { it.availableAtMs }, { it.seq })

    /**
     * 建队/回插卡的可用时间：NEW 始终立即可用（0）；其余取调度 due。
     * 建队来源（[QueueBuilder] / 错词到期队列）已保证 due ≤ now；「练习全部错词」
     * 这类显式全量队列由 [addInitial]/[requeue] 的 `forceImmediate` 置为 now。
     */
    private fun availableAtOf(card: Card): Long =
        if (card.state == CardState.NEW) 0L else card.dueEpochMs

    companion object {
        /** 到期 REVIEW/RELEARNING：最高运行时优先级（SPEC 7.6 复习优先）。 */
        const val BUCKET_REVIEW = 0

        /** 到期 LEARNING 学习步卡（1m/10m）。 */
        const val BUCKET_LEARNING = 1

        /** NEW 新卡。 */
        const val BUCKET_NEW = 2

        fun bucketOf(state: CardState): Int = when (state) {
            CardState.REVIEW, CardState.RELEARNING -> BUCKET_REVIEW
            CardState.LEARNING -> BUCKET_LEARNING
            CardState.NEW -> BUCKET_NEW
        }
    }
}
