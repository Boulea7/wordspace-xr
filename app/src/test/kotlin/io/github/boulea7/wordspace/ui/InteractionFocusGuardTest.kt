package io.github.boulea7.wordspace.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 键盘 / 焦点 / 无障碍批量收口的源码守卫（交互分诊 Q2、Q9、Q12、Q13、Q14）。
 *
 * 这些缺陷的运行时行为依赖 Compose 焦点派发与 PICO 宿主，JVM 单测不模拟按键链；
 * 这里像 WordSpaceStringsTest / MistakesLazyGuardTest 一样做源码级结构守卫，
 * 防止派发链接线被回退。真机蓝牙键盘手感归入 README 的 Q1 真机 soak 闸门。
 */
class InteractionFocusGuardTest {

    private fun readSource(relativePath: String): String {
        val candidates = listOf(
            File("src/main/kotlin/io/github/boulea7/wordspace/$relativePath"),
            File("app/src/main/kotlin/io/github/boulea7/wordspace/$relativePath"),
        )
        val file = candidates.first { it.exists() }
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun rootBoxHandlesEscToDismissConfirmOverlay() {
        val root = readSource("ui/WordSpaceRoot.kt")
        assertTrue("WordSpaceRoot must import onPreviewKeyEvent", root.contains("import androidx.compose.ui.input.key.onPreviewKeyEvent"))
        // 最外层根 Box 的预览链：确认框存在时 Esc → handleBack（首分支关闭确认框）。
        val rootBoxHandler = root.substringAfter("Box(\n            modifier = Modifier\n                .fillMaxSize()\n                .onPreviewKeyEvent")
        assertTrue("root handler must check KEYCODE_ESCAPE", rootBoxHandler.contains("AndroidKeyEvent.KEYCODE_ESCAPE"))
        assertTrue("root handler must gate on controller.confirm != null", rootBoxHandler.contains("controller.confirm != null"))
        assertTrue("root Esc must call controller.handleBack()", rootBoxHandler.contains("controller.handleBack()"))
        assertTrue("root Esc must consume the event (return true)", rootBoxHandler.contains("true"))
    }

    @Test
    fun tabScaffoldMapsSToStatsToggle() {
        val scaffold = readSource("ui/ScreenScaffold.kt")
        val tabScaffoldBlock = scaffold.substringAfter("fun TabScreenScaffold(").substringBefore("fun SubRouteScaffold(")
        assertTrue("TabScreenScaffold must register onPreviewKeyEvent", tabScaffoldBlock.contains(".onPreviewKeyEvent"))
        assertTrue("S key must be KEYCODE_S", tabScaffoldBlock.contains("AndroidKeyEvent.KEYCODE_S"))
        assertTrue("S handler must ignore key repeat", tabScaffoldBlock.contains("native.repeatCount == 0"))
        val sHandler = tabScaffoldBlock.substringAfter("KEYCODE_S").substringBefore("else")
        assertTrue("KEYCODE_S branch must call onStatsToggle()", sHandler.contains("onStatsToggle()"))
        assertTrue("S branch must consume the event", sHandler.contains("true"))
    }

    @Test
    fun studySpaceOnlyFlipsWhenCardAnchorFocusedAndCardSemanticsMerged() {
        val study = readSource("ui/StudyScreen.kt")
        assertTrue(
            "onStudyKeyEvent must take an isCardFocused provider",
            study.contains("isCardFocused: () -> Boolean"),
        )
        assertTrue(
            "root Column must pass cardAnchorFocused into onStudyKeyEvent",
            study.contains(".onStudyKeyEvent(controller, actions) { cardAnchorFocused }"),
        )
        val spaceBranch = study.substringAfter("AndroidKeyEvent.KEYCODE_SPACE -> {").substringBefore("AndroidKeyEvent.KEYCODE_1")
        assertTrue(
            "Space branch must guard on isCardFocused() so focused buttons get their own Space activation",
            spaceBranch.contains("if (isCardFocused() &&"),
        )
        assertTrue(
            "card anchor must observe focus changes via onFocusChanged",
            study.contains(".onFocusChanged { onCardAnchorFocusChanged(it.isFocused) }"),
        )
        assertTrue(
            "card semantics must merge descendants (Q14)",
            study.contains(".semantics(mergeDescendants = true) {"),
        )
        assertTrue(
            "StudyScreen must hold cardAnchorFocused state",
            study.contains("var cardAnchorFocused by remember { mutableStateOf(false) }"),
        )
    }

    @Test
    fun disabledIconButtonIsRemovedFromFocusRing() {
        val kit = readSource("ui/components/UiKit.kt")
        val iconButtonBlock = kit.substringAfter("fun WsIconButton(").substringBefore("fun SectionTitle(")
        assertTrue("UiKit must import focusProperties", kit.contains("import androidx.compose.ui.focus.focusProperties"))
        assertTrue(
            "disabled WsIconButton must set focusProperties { canFocus = false }",
            iconButtonBlock.contains(".focusProperties { canFocus = false }"),
        )
        assertTrue("disabled semantics must still be announced", iconButtonBlock.contains("disabled()"))
        // 既有 PICO IconButton enabled=true + 点击守卫方案保持不变。
        assertTrue("PICO IconButton must stay enabled with click guard", iconButtonBlock.contains("onClick = { if (enabled) onClick() }"))
    }
}
