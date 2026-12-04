package io.github.boulea7.wordspace.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 卡背释义圆点义项拆分口径（glass P2-15）。
 *
 * 回归背景：卡背曾把 `州；状态；情形` 用全角分号连排成单个 28sp Text，
 * 一行占满后卡面纵向利用率低、义项层次不清。[splitMeaningSenses] 只按
 * 全角/半角分号与换行拆义项，不拆顿号（避免切碎义项内部并列），并清理空白项。
 */
class MeaningSensesTest {

    @Test
    fun chineseSemicolonSplitsIntoThreeSenses() {
        assertEquals(listOf("州", "状态", "情形"), splitMeaningSenses("州；状态；情形"))
    }

    @Test
    fun englishSemicolonAndLineBreaksSplit() {
        assertEquals(listOf("state", "condition"), splitMeaningSenses("state; condition"))
        assertEquals(listOf("a", "b"), splitMeaningSenses("a\nb"))
        assertEquals(listOf("a", "b", "c"), splitMeaningSenses("a；b\nc"))
        assertEquals(listOf("a", "b"), splitMeaningSenses("a\r\nb"))
    }

    @Test
    fun singleSenseWithoutSeparatorStaysOne() {
        assertEquals(listOf("状态"), splitMeaningSenses("状态"))
        // 顿号是义项内部标点，不得拆分。
        assertEquals(listOf("州、状态"), splitMeaningSenses("州、状态"))
    }

    @Test
    fun blankAndWhitespaceItemsAreFiltered() {
        assertEquals(listOf("州", "情形"), splitMeaningSenses("州；；情形；"))
        assertEquals(listOf("a", "b"), splitMeaningSenses("  a ;  \n b  "))
        assertEquals(emptyList<String>(), splitMeaningSenses("；;\n"))
    }
}
