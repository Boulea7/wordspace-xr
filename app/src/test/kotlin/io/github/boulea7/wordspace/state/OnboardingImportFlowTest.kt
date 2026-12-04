package io.github.boulea7.wordspace.state

import io.github.boulea7.wordspace.core.Clock
import io.github.boulea7.wordspace.core.Deck
import io.github.boulea7.wordspace.core.Settings
import io.github.boulea7.wordspace.core.WordSpaceData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 首启引导内导入结果主路径的选中语义（uiux_r3 onboarding 问题 2）。
 *
 * 缺陷流程：引导 step0 点「先导入我的词表」→ 导入完成结果屏点「查看词库」→
 * [StudyController.importResultViewDeck] 只替换子路由，没有把
 * [StudyController.onboardingDeckId] 指向导入库；随后 [StudyController.completeOnboarding]
 * 用旧的默认 CET-4 覆盖 `activeDeckIds`，首卡仍是 CET-4。
 *
 * 这里用纯 JUnit + [StudyController.seedDataForTest]（仿 StudyControllerQueueTest）
 * 驱动两条结果分支；[ImportOutcome] 经 [StudyController.seedImportOutcomeForTest]
 * 测试缝注入（生产只经 confirmImport 写入，outcome setter 为 private）。
 */
class OnboardingImportFlowTest {

    private class MutableClock(var now: Long) : Clock {
        override fun nowMillis(): Long = now
    }

    private val t0 = 1_733_300_000_000L
    private val clock = MutableClock(t0)

    private fun newController(): StudyController {
        val controller = StudyController(injectedClock = clock)
        controller.seedDataForTest(
            WordSpaceData(
                decks = listOf(
                    Deck(id = "cet4-core", nameZh = "CET-4 核心词", nameEn = "CET-4 Core"),
                ),
                settings = Settings(onboardingCompleted = false),
            ),
        )
        // 与生产 load 初始化一致：引导默认选中第一个内置词库。
        controller.selectOnboardingDeck("cet4-core")
        controller.openImportWizard(fromOnboarding = true)
        controller.seedImportOutcomeForTest(
            ImportOutcome(
                deckId = "my-import",
                deckName = "我的词表",
                imported = 12,
                skippedInvalid = 1,
                skippedDuplicates = 0,
            ),
        )
        return controller
    }

    @Test
    fun viewDeckBranchSelectsImportedDeckAndOpensDeckDetail() {
        val controller = newController()
        // 前置：导入子路由在栈顶。
        assertTrue(controller.subRoute is SubRoute.Import)

        controller.importResultViewDeck()

        // 「查看词库」分支也必须把引导选中值同步到导入库（修复点）。
        assertEquals("my-import", controller.onboardingDeckId)
        val sub = controller.subRoute
        assertTrue("expected DeckDetail(my-import), got $sub", sub is SubRoute.DeckDetail)
        assertEquals("my-import", (sub as SubRoute.DeckDetail).deckId)
        // 导入子路由已被词库详情替换，栈内不再是 Import。
        assertTrue(controller.subStack.none { it is SubRoute.Import })
    }

    @Test
    fun doneBranchSelectsImportedDeckReturnsToOnboardingAndCompletesWithIt() {
        val controller = newController()

        controller.importResultDone()

        // 主钮「使用这个词库并继续」：选中导入库、回到引导 step0、弹出 Import 子栈。
        assertEquals("my-import", controller.onboardingDeckId)
        assertEquals(0, controller.onboardingStep)
        assertTrue("Import sub-route must be popped", controller.subStack.isEmpty())
        assertNull(controller.subRoute)

        // 完成引导：completeOnboarding 的覆盖语义（引导本就单选一个起始库）必须落到导入库。
        controller.completeOnboarding()

        assertEquals("my-import", controller.data.settings.activeDeckId)
        assertEquals(listOf("my-import"), controller.data.settings.activeDeckIds)
        assertTrue(controller.data.settings.onboardingCompleted)
    }

    @Test
    fun nonOnboardingViewDeckBranchDoesNotTouchOnboardingSelection() {
        // 普通入口（词库页/设置）打开导入向导时 importReturnToOnboarding=false：
        // 「查看词库」保持原行为，不写 onboardingDeckId（引导状态本就不可见）。
        val controller = StudyController(injectedClock = clock)
        controller.seedDataForTest(
            WordSpaceData(
                decks = listOf(
                    Deck(id = "cet4-core", nameZh = "CET-4 核心词", nameEn = "CET-4 Core"),
                ),
                settings = Settings(onboardingCompleted = true, activeDeckId = "cet4-core"),
            ),
        )
        controller.openImportWizard(fromOnboarding = false)
        controller.seedImportOutcomeForTest(
            ImportOutcome(
                deckId = "my-import-2",
                deckName = "普通导入",
                imported = 3,
                skippedInvalid = 0,
                skippedDuplicates = 0,
            ),
        )

        controller.importResultViewDeck()

        // onboardingDeckId 保持初始空串（测试未走引导选中），子路由仍是新词库详情。
        assertEquals("", controller.onboardingDeckId)
        assertTrue(controller.subRoute is SubRoute.DeckDetail)
        assertEquals("my-import-2", (controller.subRoute as SubRoute.DeckDetail).deckId)
    }
}
