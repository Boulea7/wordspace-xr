package io.github.boulea7.wordspace.screenshot

import io.github.boulea7.wordspace.core.BundledDeckSeed
import io.github.boulea7.wordspace.core.Card
import io.github.boulea7.wordspace.core.CardState
import io.github.boulea7.wordspace.core.Clock
import io.github.boulea7.wordspace.core.DailyCount
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.core.SessionMode
import io.github.boulea7.wordspace.core.StudyCalendar
import io.github.boulea7.wordspace.core.StudyEngine
import io.github.boulea7.wordspace.core.WordSpaceData
import io.github.boulea7.wordspace.core.AppLanguage
import io.github.boulea7.wordspace.core.Settings
import io.github.boulea7.wordspace.state.StudyController
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * Sample-state builders for the JVM store screenshots.
 *
 * Every screen is fed the SAME real bundled decks the app ships
 * (`app/src/main/assets/decks/index.json` + the three ECDICT TSVs), decoded by
 * the production [io.github.boulea7.wordspace.core.BundledDecks] /
 * [io.github.boulea7.wordspace.core.DeckParser] path. Richer state (7-day
 * review history, streak, overdue reviews, mistake-book cards, a live session
 * with grade distribution) is produced by the production [StudyEngine] and
 * [StudyController] APIs exactly as a real user's persisted state would be;
 * the controllers are never attached to an Android [io.github.boulea7.wordspace.data.AppContainer],
 * so persistence is a safe no-op. UI action callbacks are empty lambdas in the
 * test hosts.
 */
object StoreScreenFixtures {

    private val zone: ZoneId = ZoneId.systemDefault()

    /**
     * 固定采样「今天」与时钟：store 帧的示例状态必须跨次运行可复现。
     * 旧实现直接用 [System.currentTimeMillis] + [LocalDate.now]，同一天上午
     * 09:03 首录与下午 13:08 重录之间，脚本化的「今天 10:30」复习历史卡越过
     * 1m/10m 学习步到期点，今日页「到期复习」从 49 漂到 54、主 CTA 剩余 57→62，
     * 与 store/README.md 记录的帧内容不一致。固定到首版帧录制日 2026-12-04 09:00
     * （本机 +08:00，处于 04:00 学习日分界之后、当天 10:30 脚本历史之前），
     * [dayAt] 也基于同一固定日期；today/decks/settings 控制器另经 [MutableClock]
     * 注入同一时刻——否则控制器队列计数仍读系统墙钟，下午重录依旧漂移。
     * 所有帧的数字与布局由此确定性复现。
     */
    private val fixedToday: LocalDate = LocalDate.of(2026, 12, 4)
    private val nowMs: Long = fixedToday.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
    private val calendar = StudyCalendar(zone)
    private val todayKey: String = calendar.currentDayKey(nowMs)

    /** Fixed panel sizes read from the code / manifest (dp at xhdpi, density 2). */
    const val MAIN_QUALIFIERS = "w1120dp-h680dp-xhdpi" // AndroidManifest MainPlanarWindow 1120x680dp
    const val STATS_QUALIFIERS = "w520dp-h720dp-xhdpi" // WordSpaceApp StatsBoard WindowContainer 520x720dp

    /** The three bundled decks parsed from the shipped assets (CET-4 / CET-6 / Daily 300). */
    fun bundledSeeds(): List<BundledDeckSeed> {
        val indexFile = listOf(
            File("src/main/assets/decks/index.json"),
            File("../app/src/main/assets/decks/index.json"),
            File(System.getProperty("user.dir"), "src/main/assets/decks/index.json"),
        ).firstOrNull { it.exists() }
            ?: error("decks/index.json not found; user.dir=${System.getProperty("user.dir")}")
        val decksDir = indexFile.parentFile
        val indexJson = indexFile.readText(Charsets.UTF_8)
        val entries = io.github.boulea7.wordspace.core.BundledDecks.parseIndex(indexJson)
        val contents = entries.associate { entry ->
            entry.file to File(decksDir, entry.file).readText(Charsets.UTF_8)
        }
        val seeds = io.github.boulea7.wordspace.core.BundledDecks.loadAll(indexJson, contents, nowMs)
        check(seeds.size == 3) { "expected 3 bundled decks, got ${seeds.size}" }
        check(seeds.sumOf { it.cards.size } == 2100) {
            "expected 2100 bundled cards, got ${seeds.sumOf { it.cards.size }}"
        }
        return seeds
    }

    /** Today page (and Decks page) controller with a rich, realistic persisted library. */
    fun todayController(locale: AppLanguage = AppLanguage.ZH): StudyController {
        val seeds = bundledSeeds()
        val cards = LinkedHashMap<String, Card>()
        seeds.forEach { seed -> seed.cards.forEach { cards[it.id] = it } }
        val logs = mutableListOf<io.github.boulea7.wordspace.core.ReviewLog>()
        val engine = StudyEngine()
        var sessionSeq = 0

        fun grade(card: Card, grade: Grade, atMs: Long) {
            val outcome = engine.grade(
                card = card,
                grade = grade,
                sessionId = "fixture-history-${sessionSeq++}",
                mode = SessionMode.TODAY,
                nowMs = atMs,
            )
            logs += outcome.log
            cards[card.id] = outcome.card
        }

        fun dayAt(offsetDays: Long, hour: Int = 10, minute: Int = 30): Long =
            fixedToday.minusDays(offsetDays)
                .atTime(hour, minute)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()

        val daily = seeds.first { it.deck.id == "daily-300" }.cards
        val cet4 = seeds.first { it.deck.id == "cet4-core" }.cards
        val cet6 = seeds.first { it.deck.id == "cet6-core" }.cards

        // 7 consecutive study days (today included): five real daily-300 cards
        // graded per day with a rotating grade mix -> streak = 7 and a real
        // last-7-day log set (the Today page reads streak from these logs).
        val gradeCycle = listOf(Grade.GOOD, Grade.HARD, Grade.EASY, Grade.GOOD, Grade.AGAIN)
        for (offset in 6 downTo 0) {
            val dayCards = daily.drop((6 - offset) * 5).take(5)
            dayCards.forEachIndexed { index, card ->
                grade(card, gradeCycle[(index + offset.toInt()) % gradeCycle.size], dayAt(offset.toLong()))
            }
        }

        // 18 overdue CET-4 review cards (the three count tiles + main CTA).
        cet4.take(18).forEachIndexed { index, card ->
            cards[card.id] = card.copy(
                state = CardState.REVIEW,
                stepIndex = 0,
                ef = 2.5,
                intervalDays = 3.0 + (index % 4),
                reps = 4,
                lapses = if (index % 7 == 0) 1 else 0,
                dueEpochMs = nowMs - (30L + index) * 60_000L,
                introducedAtEpochMs = nowMs - 9L * 86_400_000L,
                lastReviewedAtEpochMs = nowMs - 2L * 3_600_000L,
            )
        }

        // 2 due learning-step cards.
        cet6.take(2).forEach { card ->
            cards[card.id] = card.copy(
                state = CardState.LEARNING,
                stepIndex = 0,
                reps = 1,
                dueEpochMs = nowMs - 90_000L,
                introducedAtEpochMs = nowMs - 3_600_000L,
                lastReviewedAtEpochMs = nowMs - 600_000L,
            )
        }

        // 3 cards in the mistake book, all due (Mistakes.count / due hint).
        daily.drop(120).take(3).forEach { card ->
            cards[card.id] = card.copy(
                state = CardState.REVIEW,
                intervalDays = 1.0,
                reps = 2,
                againCount = 2,
                goodStreak = 1,
                inMistakeBook = true,
                dueEpochMs = nowMs - 1_800_000L,
                lastReviewedAtEpochMs = nowMs - 3_600_000L,
            )
        }

        val data = WordSpaceData(
            settings = Settings(
                language = locale.code,
                dailyNew = 20,
                dailyReview = 200,
                autoSpeak = false,
                onboardingCompleted = true,
                activeDeckIds = seeds.map { it.deck.id },
                activeDeckId = "cet4-core",
                reduceMotion = true,
            ),
            dailyCounters = mapOf(todayKey to DailyCount(new = 12, review = 34)),
            decks = seeds.map { it.deck },
            cards = cards.values.toList(),
            reviewLogs = logs,
            sessions = listOf(
                io.github.boulea7.wordspace.core.SessionRecord(
                    id = "fixture-session-today",
                    mode = SessionMode.TODAY,
                    startedAtEpochMs = nowMs - 3_600_000L,
                    endedAtEpochMs = nowMs - 3_000_000L,
                    gradedCount = 46,
                    newIntroduced = 12,
                    againCount = 5,
                    passCount = 41,
                ),
            ),
            updatedAtEpochMs = nowMs,
        )
        return StudyController(injectedClock = MutableClock(nowMs)).also { controller ->
            controller.seedDataForTest(data)
            controller.showStatus(controller.copy.statusReady)
        }
    }

    /**
     * Study session on the pristine bundled CET-4 deck via the real
     * [StudyController.startNewWordsSession] path; the first card is the real
     * seed card `cet4-core:0001` ("state"). [flipped] renders the card back
     * with the four grade buttons instead of the front.
     */
    fun studyController(flipped: Boolean): StudyController {
        val seeds = bundledSeeds()
        val data = WordSpaceData(
            settings = Settings(
                language = AppLanguage.ZH.code,
                dailyNew = 20,
                dailyReview = 200,
                autoSpeak = false,
                onboardingCompleted = true,
                activeDeckIds = listOf("cet4-core"),
                activeDeckId = "cet4-core",
                reduceMotion = true,
            ),
            decks = seeds.map { it.deck },
            cards = seeds.flatMap { it.cards },
            updatedAtEpochMs = nowMs,
        )
        val controller = StudyController(injectedClock = MutableClock(nowMs))
        controller.seedDataForTest(data)
        controller.startNewWordsSession()
        check(controller.currentCard?.id == "cet4-core:0001") {
            "expected first CET-4 seed card, got ${controller.currentCard?.id}"
        }
        if (flipped) {
            controller.flipCard()
            check(controller.flipped) { "fixture flip failed" }
        }
        return controller
    }

    /**
     * Stats board controller: a 12-card due learning session with five real
     * grades scripted through the controller (mixed four-grade distribution),
     * plus a 7-day review history that drives the bar chart and streak.
     */
    fun statsBoardController(): StudyController {
        val seeds = bundledSeeds()
        val cards = LinkedHashMap<String, Card>()
        seeds.forEach { seed -> seed.cards.forEach { cards[it.id] = it } }
        val logs = mutableListOf<io.github.boulea7.wordspace.core.ReviewLog>()
        val engine = StudyEngine()
        var sessionSeq = 0

        fun grade(card: Card, grade: Grade, atMs: Long): Card {
            val outcome = engine.grade(
                card = card,
                grade = grade,
                sessionId = "fixture-board-history-${sessionSeq++}",
                mode = SessionMode.TODAY,
                nowMs = atMs,
            )
            logs += outcome.log
            cards[card.id] = outcome.card
            return outcome.card
        }

        fun dayAt(offsetDays: Long, hour: Int = 10, minute: Int = 15): Long =
            fixedToday.minusDays(offsetDays)
                .atTime(hour, minute)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()

        val daily = seeds.first { it.deck.id == "daily-300" }.cards
        val cet6 = seeds.first { it.deck.id == "cet6-core" }.cards

        // A first round 12 days ago graduates 24 daily cards to REVIEW; the
        // last-7-day round grades the same cards again (stateBefore=REVIEW),
        // giving the retention calculation a real >=20 sample.
        val reviewPool = daily.drop(200).take(24)
        reviewPool.forEachIndexed { index, card ->
            grade(card, if (index % 5 == 0) Grade.HARD else Grade.EASY, dayAt(12))
        }
        val chartExtras = listOf(2, 4, 3, 6, 5, 8, 10)
        for (offset in 6 downTo 0) {
            val roundCards = reviewPool.drop((6 - offset) * 4).take(4)
            roundCards.forEachIndexed { index, card ->
                grade(card, when ((index + offset.toInt()) % 4) {
                    0 -> Grade.AGAIN
                    1 -> Grade.HARD
                    2 -> Grade.GOOD
                    else -> Grade.EASY
                }, dayAt(offset.toLong()))
            }
            // Extra fresh-card grades make the seven bars varied.
            val extraCount = chartExtras[6 - offset.toInt()]
            daily.drop(40 + (6 - offset) * 12).take(extraCount).forEachIndexed { index, card ->
                grade(card, if (index % 3 == 0) Grade.GOOD else Grade.EASY, dayAt(offset.toLong(), 15, 40))
            }
        }

        // Twelve due LEARNING cards form the live session queue (review/new
        // quotas are consumed by the explicit today counters below).
        cet6.take(12).forEach { card ->
            cards[card.id] = card.copy(
                state = CardState.LEARNING,
                stepIndex = 0,
                reps = 1,
                ef = 2.4,
                dueEpochMs = nowMs - 30_000L,
                introducedAtEpochMs = nowMs - 1_800_000L,
                lastReviewedAtEpochMs = nowMs - 120_000L,
            )
        }

        val data = WordSpaceData(
            settings = Settings(
                language = AppLanguage.ZH.code,
                dailyNew = 20,
                dailyReview = 200,
                autoSpeak = false,
                onboardingCompleted = true,
                // Scope the live session queue to CET-6: the twelve crafted due
                // learning cards are then the whole queue (history lives in
                // daily-300 and still feeds the board-wide chart/snapshot).
                activeDeckIds = listOf("cet6-core"),
                activeDeckId = "cet6-core",
                reduceMotion = true,
            ),
            // Quotas fully consumed so the today queue is exactly the 12
            // uncapped due learning-step cards.
            dailyCounters = mapOf(todayKey to DailyCount(new = 20, review = 200)),
            decks = seeds.map { it.deck },
            cards = cards.values.toList(),
            reviewLogs = logs,
            updatedAtEpochMs = nowMs,
        )

        val clock = MutableClock(nowMs)
        val controller = StudyController(injectedClock = clock)
        controller.seedDataForTest(data)
        controller.startTodaySession()
        check(controller.totalPlanned == 12) { "expected 12 planned cards, got ${controller.totalPlanned}" }

        // Five real ratings through the controller (flip -> advance the
        // injected past the 160ms grade lock -> grade), mixed distribution.
        val scriptedGrades = listOf(Grade.AGAIN, Grade.HARD, Grade.GOOD, Grade.GOOD, Grade.EASY)
        scriptedGrades.forEach { grade ->
            controller.flipCard()
            clock.now += 200L
            controller.grade(grade)
        }
        check(controller.gradedCount == 5) { "expected 5 graded, got ${controller.gradedCount}" }
        return controller
    }

    /**
     * Stats 页「近 18 周学习日历」截图控制器：用 daily-300 卡池经生产
     * [StudyEngine.grade] 造 126 天确定性历史。每日计数取 `(offset*7+3)%13`
     * 周期模式（周期内天然含 0 天与 11/12 次档），最近 7 天覆盖为连续递增
     * 2→12（今天 12 次 → 热力图最深档 4），保证 0..4 五档全部出现。
     * Settings 与 [todayController] 同源（reduceMotion=true、三 deck 启用）；
     * 不改动既有三个 fixture。
     */
    fun calendarController(locale: AppLanguage = AppLanguage.ZH): StudyController {
        val seeds = bundledSeeds()
        val cards = LinkedHashMap<String, Card>()
        seeds.forEach { seed -> seed.cards.forEach { cards[it.id] = it } }
        val logs = mutableListOf<io.github.boulea7.wordspace.core.ReviewLog>()
        val engine = StudyEngine()
        var sessionSeq = 0

        fun grade(card: Card, grade: Grade, atMs: Long) {
            val outcome = engine.grade(
                card = card,
                grade = grade,
                sessionId = "fixture-calendar-history-${sessionSeq++}",
                mode = SessionMode.TODAY,
                nowMs = atMs,
            )
            logs += outcome.log
            cards[card.id] = outcome.card
        }

        fun dayAt(offsetDays: Long, hour: Int, minute: Int = 0): Long =
            fixedToday.minusDays(offsetDays)
                .atTime(hour, minute)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()

        val daily = seeds.first { it.deck.id == "daily-300" }.cards

        // 最近 7 天（offset 6 = 7 天前 … 0 = 今天）计数连续递增，今天 12 次。
        val recentCounts = mapOf(
            6L to 2, 5L to 3, 4L to 5, 3L to 7, 2L to 9, 1L to 11, 0L to 12,
        )

        // 全局轮转 daily-300 卡池；始终评级 cards 映射里的最新卡对象（携带 SM-2 演进）。
        var poolCursor = 0
        for (offset in 0..125) {
            val offsetL = offset.toLong()
            val count = recentCounts[offsetL] ?: ((offset * 7 + 3) % 13)
            repeat(count) { index ->
                val seedCard = daily[poolCursor % daily.size]
                poolCursor += 1
                val current = cards[seedCard.id] ?: seedCard
                // 时刻落在 09:00–16:25，均在 04:00 学习日分界之后，日期键与 offset 对齐。
                grade(current, Grade.GOOD, dayAt(offsetL, 9 + (index % 8), (index % 6) * 5))
            }
        }

        val data = WordSpaceData(
            settings = Settings(
                language = locale.code,
                dailyNew = 20,
                dailyReview = 200,
                autoSpeak = false,
                onboardingCompleted = true,
                activeDeckIds = seeds.map { it.deck.id },
                activeDeckId = "cet4-core",
                reduceMotion = true,
            ),
            dailyCounters = mapOf(todayKey to DailyCount(new = 20, review = 200)),
            decks = seeds.map { it.deck },
            cards = cards.values.toList(),
            reviewLogs = logs,
            updatedAtEpochMs = nowMs,
        )
        return StudyController().also { controller ->
            controller.seedDataForTest(data)
            controller.showStatus(controller.copy.statusReady)
        }
    }

    private class MutableClock(var now: Long) : Clock {
        override fun nowMillis(): Long = now
    }
}
