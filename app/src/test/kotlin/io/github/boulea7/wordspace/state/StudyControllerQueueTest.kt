package io.github.boulea7.wordspace.state

import io.github.boulea7.wordspace.core.Card
import io.github.boulea7.wordspace.core.CardState
import io.github.boulea7.wordspace.core.Clock
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.core.Settings
import io.github.boulea7.wordspace.core.TimeConstants
import io.github.boulea7.wordspace.core.WordSpaceData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [StudyController] 会话队列编排（评审 core#3）：统一就绪队列后的
 * 1m/10m 学习步按时回插、等待卡倒计时取出、撤销回滚。
 *
 * 不 attach AppContainer（需要 Android Context）：通过构造器注入固定时钟、
 * [StudyController.seedDataForTest] 注入内存数据；落盘在无容器时自然 no-op。
 * 测试路径不触发双语 WordSpaceCopy 加载（无错词移出 toast）。
 */
class StudyControllerQueueTest {

    private class MutableClock(var now: Long) : Clock {
        override fun nowMillis(): Long = now
    }

    private val t0 = 1_733_300_000_000L
    private val clock = MutableClock(t0)

    private fun newCard(id: String, state: CardState = CardState.NEW, due: Long = 0L): Card =
        Card(
            id = id,
            deckId = "d1",
            word = id,
            meaningZh = "释义 $id",
            state = state,
            dueEpochMs = due,
            createdAtEpochMs = t0,
        )

    private fun controllerWithCards(cards: List<Card>): StudyController {
        val controller = StudyController(injectedClock = clock)
        controller.seedDataForTest(
            WordSpaceData(cards = cards, settings = Settings(dailyNew = 20, onboardingCompleted = true)),
        )
        return controller
    }

    /**
     * 生产路径 [StudyController.grade] 要求已翻面且越过约 160ms 评级锁（评审输入锁修复）。
     * 测试中显式翻面并把注入时钟推进 200ms 后再评级；推进量不改变各用例的相对到期断言
     * （等待倒计时用例的绝对时钟点已相应调整）。
     */
    private fun gradeAfterFlip(controller: StudyController, grade: Grade) {
        controller.flipCard()
        clock.now += 200L
        controller.grade(grade)
    }

    @Test
    fun gradeWithoutFlipOrWithinLockIsIgnored() {
        val controller = controllerWithCards(listOf(newCard("n1")))
        controller.startNewWordsSession()
        assertEquals("n1", controller.currentCard?.id)

        // 未翻面直接评级：权威入口拒绝（旧测试路径曾绕过 flipped 守卫）。
        controller.grade(Grade.AGAIN)
        assertEquals("n1", controller.currentCard?.id)
        assertEquals(0, controller.gradedCount)

        // 翻面后 160ms 锁内评级同样拒绝。
        controller.flipCard()
        controller.grade(Grade.AGAIN)
        assertEquals("n1", controller.currentCard?.id)
        assertEquals(0, controller.gradedCount)

        // 越过锁后评级生效：唯一卡评 AGAIN 进入 1m 学习步未来等待。
        clock.now += 200L
        controller.grade(Grade.AGAIN)
        assertEquals(1, controller.gradedCount)
        assertEquals(60, controller.waitSeconds)
    }

    @Test
    fun oneMinuteReentryReturnsBeforeRemainingNewCards() {
        val controller = controllerWithCards((1..6).map { newCard("new-%02d".format(it)) })

        controller.startNewWordsSession()
        assertEquals("new-01", controller.currentCard?.id)
        assertEquals(6, controller.totalPlanned)

        // new-01 评 AGAIN → LEARNING 1m 步重入；立即继续服务下一张 NEW。
        gradeAfterFlip(controller, Grade.AGAIN)
        assertEquals("new-02", controller.currentCard?.id)
        assertEquals(7, controller.totalPlanned) // reentry 口径：分母 +1
        assertEquals(0, controller.waitSeconds)

        // new-02 同样评 AGAIN（同一时刻，1m 后到期）。
        gradeAfterFlip(controller, Grade.AGAIN)
        assertEquals("new-03", controller.currentCard?.id)
        assertEquals(8, controller.totalPlanned)

        // 推进到 1 分钟后：对 new-03 评 GOOD（进入 10m 步）；本次推进时
        // new-01/new-02 的 1m 步已到期，必须按桶优先级插到剩余 NEW（new-04..06）之前。
        clock.now = t0 + TimeConstants.STEP_1_MS
        gradeAfterFlip(controller, Grade.GOOD)
        assertEquals(
            "1m 步卡必须在剩余 NEW 卡之前回插",
            "new-01",
            controller.currentCard?.id,
        )

        // 再推进一次评级循环：new-01（LEARNING step0）评 GOOD → 10m 步；
        // 下一张应是同时到期的 new-02（桶 1，按入队次序），而不是 new-04。
        gradeAfterFlip(controller, Grade.GOOD)
        assertEquals("new-02", controller.currentCard?.id)
    }

    @Test
    fun waitCardCountdownAndTickPicksDueReentry() {
        val controller = controllerWithCards(listOf(newCard("n1"), newCard("n2")))
        controller.startNewWordsSession()
        assertEquals("n1", controller.currentCard?.id)

        // 两张新卡都评 AGAIN：各自登记 1m 重入；初始 NEW 队列耗尽 → 等待卡。
        gradeAfterFlip(controller, Grade.AGAIN)
        assertEquals("n2", controller.currentCard?.id)
        gradeAfterFlip(controller, Grade.AGAIN)

        assertEquals(null, controller.currentCard)
        assertEquals(60, controller.waitSeconds)
        assertTrue(controller.sessionActive)

        // 30 秒 tick：倒计时更新，仍无卡。评级时刻因解锁推进偏移到 t0+400，
        // n1 到期点为 t0+60200，故 t0+30000 时向上取整为 31 秒。
        clock.now = t0 + 30_000L
        controller.tickWait()
        assertEquals(31, controller.waitSeconds)
        assertNull(controller.currentCard)

        // 到 n1 到期点（t0 + 1m + 200ms 解锁偏移）tick：取出 n1。
        clock.now = t0 + TimeConstants.STEP_1_MS + 200L
        controller.tickWait()
        assertEquals("n1", controller.currentCard?.id)
        assertEquals(0, controller.waitSeconds)
    }

    @Test
    fun undoReturnsGradedCardAndRequeuesDisplacedCard() {
        val controller = controllerWithCards(listOf(newCard("n1"), newCard("n2"), newCard("n3")))
        controller.startNewWordsSession()
        assertEquals("n1", controller.currentCard?.id)

        gradeAfterFlip(controller, Grade.AGAIN) // n1 → 1m 重入；推进到 n2
        assertEquals("n2", controller.currentCard?.id)
        assertTrue(controller.canUndo)

        controller.undoLast()

        // 被撤销的 n1 回到当前；顶替上来的 n2 回到队列最前；n1 的重入已移除。
        assertEquals("n1", controller.currentCard?.id)
        assertEquals(0, controller.gradedCount)
        assertFalse(controller.canUndo)

        // 重新评级 n1 后，下一张仍是被顶替的 n2（撤销语义不丢卡、不换序）。
        gradeAfterFlip(controller, Grade.AGAIN)
        assertEquals("n2", controller.currentCard?.id)
    }

    @Test
    fun sessionFinishesWhenQueueAndReentriesDrain() {
        val controller = controllerWithCards(listOf(newCard("n1")))
        controller.startNewWordsSession()
        gradeAfterFlip(controller, Grade.EASY) // NEW + EASY → 直接毕业 REVIEW，4 天后到期，不重入会话
        // 队列耗尽且无未来学习步 → 进入总结。
        assertEquals(null, controller.currentCard)
        assertTrue(controller.summary != null)
        assertEquals(1, controller.gradedCount)
    }
}
