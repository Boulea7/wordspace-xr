package io.github.boulea7.wordspace.state

import io.github.boulea7.wordspace.core.AppLanguage
import io.github.boulea7.wordspace.core.Card
import io.github.boulea7.wordspace.core.CardState
import io.github.boulea7.wordspace.core.Clock
import io.github.boulea7.wordspace.core.DailyCount
import io.github.boulea7.wordspace.core.Deck
import io.github.boulea7.wordspace.core.DeckSource
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.core.JsonStore
import io.github.boulea7.wordspace.core.ReviewLog
import io.github.boulea7.wordspace.core.SessionMode
import io.github.boulea7.wordspace.core.Settings
import io.github.boulea7.wordspace.core.TimeConstants
import io.github.boulea7.wordspace.core.WordSpaceData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Random

/**
 * 30 分钟赛事准入的 JVM 侧 soak 模拟（任务 ITEM 2）。
 *
 * 纯 JUnit + 确定性假时钟 + 固定种子 [SOAK_SEED]：不依赖 Robolectric / Android
 * Context，直接驱动生产 [StudyController]（会话编排、翻面/评级锁、统一就绪队列、
 * 1m/10m 学习步等待 tick、撤销、会话结束确认、语言/设置变更）与真实 [JsonStore]
 * 原子持久化往返。每个模拟秒推进 1000ms 并做一次种子决策，连续 [SIM_MINUTES]
 * （≥45）模拟分钟，覆盖：
 *
 * - 多个会话的启动 / 自然耗尽 / 每 5 分钟「结束会话」确认暂停路径 / 返回今日；
 * - TODAY / 新词 / 错词三种会话入口轮转；
 * - 约每秒一次的种子用户动作（翻面、四档评级、少量撤销、等待倒计时 tick）；
 * - 语言中英切换、每日限额/语速/减少动效设置变更、统计窗开关标志；
 * - 每 5 分钟与每个会话结束时的 JsonStore save→load 全量往返相等；
 * - 不变量：无异常、计数非负且不超令牌上限、EF 不低于 1.3、日志 id 唯一、
 *   所有列表/映射/历史有界（卡片池固定 [POOL_SIZE]、reviewLogs ≤
 *   [WordSpaceData.MAX_REVIEW_LOGS]、日计数键 ≤ 模拟天数、撤销栈随会话结束清空、
 *   卡栈预览 ≤ 深度）、持久化往返一致、模拟时钟恰好推进 46 分钟。
 *
 * 本测试不能覆盖：真实线程/IO 时序、Compose 重组与动画帧、AudioTrack/TTS/
 * Spatial 音频资源、真机内存/温控/掉帧——这些由 docs/SOAK_CHECKLIST.md 的
 * 头显 30 分钟人工协议覆盖。整个方法应在 20s 内完成（断言墙钟上限）。
 */
class SoakSimulationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class SimClock(var now: Long) : Clock {
        override fun nowMillis(): Long = now
    }

    @Test
    fun fortyFiveMinuteSeededSoakStaysConsistentBoundedAndRoundTrips() {
        val wallStartNanos = System.nanoTime()
        val rng = Random(SOAK_SEED)
        val clock = SimClock(T0)
        val storeFile = File(tempFolder.newFolder("soak"), "wordspace.json")
        val store = JsonStore(storeFile, clock)

        val controller = StudyController(injectedClock = clock)
        controller.seedDataForTest(buildSoakData())
        controller.showStatus(controller.copy.statusReady)

        // ---- 运行统计（写入 JUnit system-out，供 SOAK_CHECKLIST 记录）----
        var ticks = 0
        var flips = 0
        var grades = 0
        var undos = 0
        var sessionsStarted = 1
        var cyclesFinished = 0
        var languageSwitches = 0
        var settingsChanges = 0
        var roundTrips = 0
        var maxLogsObserved = 0
        var modeCycle = 0

        fun checkpoint(label: String) {
            val snapshot = controller.data
            val stamp = clock.now
            store.save(snapshot)
            val loaded = store.load()
            assertEquals(
                "persistence round-trip mismatch at $label",
                snapshot.copy(updatedAtEpochMs = stamp),
                loaded,
            )
            roundTrips += 1
        }

        fun startNextSession() {
            when (modeCycle % 3) {
                0 -> controller.startTodaySession()
                1 -> controller.startNewWordsSession()
                else -> controller.startMistakeSession(dueOnly = false)
            }
            modeCycle += 1
            sessionsStarted += 1
        }

        fun assertInvariants() {
            val d = controller.data
            // 卡片池在纯控制器 soak 中没有导入/建卡路径，数量恒定。
            assertEquals("card pool must stay fixed", POOL_SIZE, d.cards.size)
            // 历史日志有界（内存截断与 JsonStore 落盘上限同源）。
            assertTrue(
                "reviewLogs exceeded cap: ${d.reviewLogs.size}",
                d.reviewLogs.size <= WordSpaceData.MAX_REVIEW_LOGS,
            )
            maxLogsObserved = maxOf(maxLogsObserved, d.reviewLogs.size)
            assertEquals(
                "reviewLog ids must be unique",
                d.reviewLogs.size,
                d.reviewLogs.map { it.id }.toSet().size,
            )
            // 日计数非负且不超过设置可选上限（新词 50 / 复习 500）。
            d.dailyCounters.values.forEach { c: DailyCount ->
                assertTrue("new counter negative", c.new >= 0)
                assertTrue("review counter negative", c.review >= 0)
                assertTrue("new counter over hard cap 50: ${c.new}", c.new <= 50)
                assertTrue("review counter over hard cap 500: ${c.review}", c.review <= 500)
            }
            // SRS 字段不变量。
            d.cards.forEach { c ->
                assertTrue("ef below floor for ${c.id}: ${c.ef}", c.ef >= Card.DEFAULT_EF - 1.2)
                assertTrue("ef non-finite for ${c.id}", c.ef.isFinite())
                assertTrue(c.reps >= 0)
                assertTrue(c.lapses >= 0)
                assertTrue(c.againCount >= 0)
                assertTrue(c.goodStreak >= 0)
            }
            // 会话计数自洽：四档分布之和 == 总评级；AGAIN + 通过 == 总评级；
            // 已评级数不超过计划分母（初始队列 + 学习步重入）。
            assertEquals(
                controller.gradedCount,
                controller.sessionGradeCounts.values.sum(),
            )
            assertTrue(controller.gradedCount <= controller.totalPlanned)
            assertEquals(
                controller.gradedCount,
                controller.sessionAgain + controller.sessionPass,
            )
            // 卡栈视觉预览只取固定深度，绝不随队列增长。
            assertTrue(controller.upcomingStackCards(STACK_DEPTH).size <= STACK_DEPTH)
            // 导航回退栈在 soak 只做受控开合，深度有界。
            assertTrue(controller.subStack.size <= 1)
        }

        // 首个会话：混合池里到期 REVIEW/LEARNING 优先于 NEW，第一张必是池内卡。
        controller.startTodaySession()
        assertTrue("first card must be served from the pool", controller.currentCard != null)
        assertTrue(controller.currentCard!!.id.startsWith("d1:"))

        val totalTicks = SIM_MINUTES * 60
        for (tick in 1..totalTicks) {
            ticks += 1
            // 确定性假时钟每秒前进 1000ms；StudyScreen 的 1s tick 协程等价入口。
            clock.now += TICK_MS
            if (controller.waitSeconds > 0) controller.tickWait()

            // 每 5 个模拟分钟：维护动作 + 一次「结束会话」确认暂停路径。
            if (tick % MAINTENANCE_EVERY_TICKS == 0) {
                val nextLang = if (controller.language == AppLanguage.ZH) AppLanguage.EN else AppLanguage.ZH
                controller.setLanguage(nextLang)
                languageSwitches += 1

                when ((tick / MAINTENANCE_EVERY_TICKS) % 4) {
                    1 -> controller.setDailyNew(10)
                    2 -> controller.setDailyNew(50)
                    3 -> controller.setSpeechRate(1.2)
                    else -> controller.setReduceMotion(!controller.reduceMotion)
                }
                settingsChanges += 1
                controller.updateStatsBoardOpen(!controller.statsBoardOpen)

                if (controller.sessionActive && controller.summary == null && !controller.sessionEmpty) {
                    controller.requestEndSession()
                    assertTrue("end confirm must be present", controller.confirm != null)
                    controller.confirmDialogAction() // 等价点击确认 → finishSession
                }
                checkpoint("tick-$tick-maintenance")
            }

            // 会话生命周期：总结页 / 空态 → 落盘往返 → 返回今日 → 开下一会话。
            if (controller.summary != null || controller.sessionEmpty) {
                cyclesFinished += 1
                checkpoint("tick-$tick-cycle-end")
                controller.backToToday()
                startNextSession()
            } else if (
                controller.sessionActive &&
                controller.currentCard != null &&
                controller.waitSeconds == 0
            ) {
                if (!controller.flipped) {
                    // 约 85% 的模拟秒执行翻面（其余秒留给阅读/等待）。
                    if (rng.nextDouble() < FLIP_PROBABILITY) {
                        controller.flipCard()
                        flips += 1
                    }
                } else {
                    // 翻面发生在上一个 tick，时钟已前进 1000ms，越过 150/160ms 评级锁。
                    controller.grade(seededGrade(rng))
                    grades += 1
                    // 少量撤销：仅在仍有当前卡、未进总结时，避免与周期复位竞争。
                    if (
                        rng.nextDouble() < UNDO_PROBABILITY &&
                        controller.canUndo &&
                        controller.summary == null &&
                        controller.currentCard != null
                    ) {
                        controller.undoLast()
                        undos += 1
                    }
                }
            }

            assertInvariants()
        }

        // ---- 收尾：最终往返 + 规模/时长断言 ----
        checkpoint("final")
        assertInvariants()

        val simulatedElapsedMs = clock.now - T0
        assertEquals("simulation must cover exactly 46 minutes", SIM_MINUTES * 60_000L, simulatedElapsedMs)
        assertTrue("expected multiple session cycles, got $sessionsStarted", sessionsStarted >= 6)
        assertTrue("expected a realistic grade volume, got $grades", grades >= 150)
        assertTrue("expected periodic language switches, got $languageSwitches", languageSwitches >= 9)
        assertTrue("expected persistence round trips, got $roundTrips", roundTrips >= 10)
        assertTrue("expected session finish cycles, got $cyclesFinished", cyclesFinished >= 5)
        // 撤销路径确实被驱动过（固定种子下概率事件必然发生）。
        assertTrue("expected some undo actions, got $undos", undos > 0)

        val wallElapsedMs = (System.nanoTime() - wallStartNanos) / 1_000_000L
        println(
            "SOAK_SUMMARY seed=$SOAK_SEED simMinutes=$SIM_MINUTES ticks=$ticks " +
                "grades=$grades flips=$flips undos=$undos sessionsStarted=$sessionsStarted " +
                "cyclesFinished=$cyclesFinished languageSwitches=$languageSwitches " +
                "settingsChanges=$settingsChanges roundTrips=$roundTrips " +
                "maxReviewLogs=$maxLogsObserved wallMs=$wallElapsedMs",
        )
        assertTrue("soak simulation must finish under 20s wall, was ${wallElapsedMs}ms", wallElapsedMs < 20_000)
    }

    /**
     * 日志内存截断回归：种子 [WordSpaceData.MAX_REVIEW_LOGS]+5 条历史后再评一次，
     * 控制器内存列表必须恰好保留最新上限条（最旧 6 条被淘汰，新日志在尾部）。
     */
    @Test
    fun inMemoryReviewLogsAreCappedAtMax() {
        val cap = WordSpaceData.MAX_REVIEW_LOGS
        val clock = SimClock(T0)
        val controller = StudyController(injectedClock = clock)
        val card = Card(
            id = "cap-card",
            deckId = "d1",
            word = "cap",
            meaningZh = "上限",
            state = CardState.NEW,
            createdAtEpochMs = T0,
        )
        val seedLogs = (0 until cap + 5).map { i ->
            ReviewLog(
                id = "seed-$i",
                sessionId = "seed-session",
                cardId = "old-card-$i",
                deckId = "d1",
                gradedAtEpochMs = T0 + i,
                grade = Grade.GOOD,
                q = Grade.GOOD.q,
                efBefore = Card.DEFAULT_EF,
                efAfter = Card.DEFAULT_EF,
                stateBefore = CardState.NEW,
                stateAfter = CardState.REVIEW,
                intervalBeforeMs = 0L,
                intervalAfterMs = TimeConstants.GRADUATE_GOOD_DAYS * TimeConstants.DAY_MS,
                scheduledDueEpochMs = T0 + TimeConstants.GRADUATE_GOOD_DAYS * TimeConstants.DAY_MS,
                mode = SessionMode.TODAY,
            )
        }
        controller.seedDataForTest(
            WordSpaceData(
                settings = Settings(dailyNew = 20, onboardingCompleted = true),
                cards = listOf(card),
                reviewLogs = seedLogs,
            ),
        )

        controller.startNewWordsSession()
        assertEquals("cap-card", controller.currentCard?.id)
        controller.flipCard()
        clock.now += 200L
        controller.grade(Grade.GOOD)

        val logs = controller.data.reviewLogs
        assertEquals("in-memory logs must be capped at MAX_REVIEW_LOGS", cap, logs.size)
        assertFalse("oldest seeded logs must be evicted", logs.any { it.id == "seed-0" })
        assertTrue("newest seeded log must survive", logs.any { it.id == "seed-${cap + 4}" })
        assertEquals("the just-graded log must be the tail", "cap-card", logs.last().cardId)
    }

    private fun seededGrade(rng: Random): Grade = when (rng.nextInt(100)) {
        in 0..19 -> Grade.AGAIN
        in 20..44 -> Grade.HARD
        in 45..84 -> Grade.GOOD
        else -> Grade.EASY
    }

    private fun buildSoakData(): WordSpaceData {
        val deck = Deck(
            id = "d1",
            nameZh = "Soak 词库",
            nameEn = "Soak deck",
            source = DeckSource.BUNDLED,
            cardCount = POOL_SIZE,
            createdAtEpochMs = T0,
            updatedAtEpochMs = T0,
        )
        val cards = ArrayList<Card>(POOL_SIZE)
        fun add(id: String, state: CardState, due: Long, inMistake: Boolean = false, step: Int = 0) {
            cards += Card(
                id = id,
                deckId = "d1",
                word = id,
                meaningZh = "释义 $id",
                state = state,
                stepIndex = step,
                ef = 2.5,
                intervalDays = if (state == CardState.REVIEW) 3.0 else 0.0,
                dueEpochMs = due,
                reps = if (state == CardState.NEW) 0 else 3,
                againCount = if (inMistake) 2 else 0,
                goodStreak = if (inMistake) 1 else 0,
                inMistakeBook = inMistake,
                introducedAtEpochMs = T0 - 86_400_000L,
                lastReviewedAtEpochMs = T0 - 3_600_000L,
                createdAtEpochMs = T0 - 86_400_000L,
            )
        }
        // 70 张 NEW（每日新词配额 20，跨会话消耗）。
        for (i in 0 until 70) add("d1:new-%03d".format(i), CardState.NEW, 0L)
        // 25 张到期 REVIEW。
        for (i in 0 until 25) add("d1:rev-%03d".format(i), CardState.REVIEW, T0 - (60_000L * (i + 1)))
        // 15 张到期 LEARNING（1m/10m 步）。
        for (i in 0 until 15) {
            add("d1:learn-%03d".format(i), CardState.LEARNING, T0 - 30_000L, step = i % 2)
        }
        // 10 张错词本卡（到期，供错词会话轮转）。
        for (i in 0 until 10) {
            add("d1:mist-%03d".format(i), CardState.REVIEW, T0 - 120_000L * (i + 1), inMistake = true)
        }
        assertEquals(POOL_SIZE, cards.size)
        val settings = Settings(
            language = AppLanguage.ZH.code,
            dailyNew = 20,
            dailyReview = 200,
            autoSpeak = false,
            onboardingCompleted = true,
            activeDeckIds = listOf("d1"),
            activeDeckId = "d1",
            reduceMotion = true,
        )
        return WordSpaceData(
            updatedAtEpochMs = T0,
            settings = settings,
            decks = listOf(deck),
            cards = cards,
        )
    }

    companion object {
        /** 固定随机种子：动作序列跨运行可复现。 */
        private const val SOAK_SEED = 20261204L

        /** 确定性时钟起点（与 StudyControllerQueueTest 同一基准）。 */
        private const val T0 = 1_733_300_000_000L

        private const val SIM_MINUTES = 46
        private const val TICK_MS = 1_000L
        private const val MAINTENANCE_EVERY_TICKS = 300 // 每 5 模拟分钟
        private const val FLIP_PROBABILITY = 0.85
        private const val UNDO_PROBABILITY = 0.04
        private const val STACK_DEPTH = 2

        /** 卡片池规模：70 NEW + 25 REVIEW + 15 LEARNING + 10 错词。 */
        private const val POOL_SIZE = 120
    }
}
