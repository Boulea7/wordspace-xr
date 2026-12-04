package io.github.boulea7.wordspace.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 错词本懒加载结构守卫（交互分诊 Q7；SPEC 16.1 要求 LazyColumn + key）。
 *
 * 错词本曾把全量 MistakeRow 放进 TabScreenScaffold 的 verticalScroll Column，
 * 数百卡时全量组合有性能风险。重构后列表必须是 LazyColumn 且按 card.id 提供 key，
 * 规则/双按钮面板与空态作为 header item 保留截图 seam。这里做源码级守卫，
 * 行为与渲染由 StoreScreenScreenshotTest.realMistakesChinese 与 core/MistakesTest 覆盖。
 */
class MistakesLazyGuardTest {

    private val source: String by lazy {
        val candidates = listOf(
            File("src/main/kotlin/io/github/boulea7/wordspace/ui/MistakesScreen.kt"),
            File("app/src/main/kotlin/io/github/boulea7/wordspace/ui/MistakesScreen.kt"),
        )
        val file = candidates.first { it.exists() }
        file.readText(Charsets.UTF_8)
    }

    @Test
    fun mistakesListUsesLazyColumnWithCardIdKeys() {
        assertTrue("MistakesScreen must use LazyColumn", source.contains("LazyColumn("))
        assertTrue(
            "Mistake rows must be emitted via items(mistakes, key = { it.id })",
            source.contains("items(mistakes, key = { it.id })"),
        )
        assertTrue(
            "LazyColumn must use rememberLazyListState for the screenshot seam",
            source.contains("rememberLazyListState("),
        )
        assertTrue(
            "12dp screenshot seam must map to initialFirstVisibleItemScrollOffset",
            source.contains("initialFirstVisibleItemScrollOffset = initialScrollPx"),
        )
    }

    @Test
    fun headerPanelEmptyStateAndBottomSafeSpacerRemain() {
        assertTrue("rule/count/dual-button WsPanel must remain as a header item", source.contains("item {"))
        assertTrue("empty state must remain", source.contains("EmptyState("))
        assertTrue(
            "bottom safe-area spacer must match TabScreenScaffold",
            source.contains("Spacer(Modifier.height(WordSpaceTokens.BottomSafeArea - 48.dp))"),
        )
        assertTrue("WsTopBar must be used directly (same component as TabScreenScaffold)", source.contains("WsTopBar("))
    }
}
