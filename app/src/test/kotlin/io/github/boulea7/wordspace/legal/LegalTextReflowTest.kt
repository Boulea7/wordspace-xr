package io.github.boulea7.wordspace.legal

import io.github.boulea7.wordspace.ui.LegalTextReflow
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [LegalTextReflow] 的纯 JUnit 守卫（glass 评审 P2-7）：
 * 随包 Apache/ECDICT/Noto `.txt` 资产的约 77 列硬换行与续行缩进必须被重排为
 * 段落内单行（交给 Compose 按 680dp 阅读列软换行），段落空行保留。
 */
class LegalTextReflowTest {

    @Test
    fun mergesHardWrappedLinesWithinParagraphWithSingleSpaces() {
        val raw = "\"License\" shall mean the terms and conditions for use, reproduction,\n" +
            "       and distribution as defined by Sections 1 through 9 of this document."
        assertEquals(
            "\"License\" shall mean the terms and conditions for use, reproduction, and distribution " +
                "as defined by Sections 1 through 9 of this document.",
            LegalTextReflow.reflow(raw),
        )
    }

    @Test
    fun preservesBlankLineParagraphSeparators() {
        val raw = "TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION\n\n1. Definitions.\n"
        assertEquals(
            "TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION\n\n1. Definitions.",
            LegalTextReflow.reflow(raw),
        )
    }

    @Test
    fun stripsContinuationLineIndentation() {
        val raw = "       \"Licensor\" shall mean the copyright owner or entity authorized by\n" +
            "       the copyright owner that is granting the License."
        assertEquals(
            "\"Licensor\" shall mean the copyright owner or entity authorized by the copyright owner " +
                "that is granting the License.",
            LegalTextReflow.reflow(raw),
        )
    }

    @Test
    fun collapsesMultipleBlankLinesBetweenParagraphs() {
        val raw = "First paragraph line one\nline two.\n\n\n\nSecond paragraph."
        assertEquals("First paragraph line one line two.\n\nSecond paragraph.", LegalTextReflow.reflow(raw))
    }

    @Test
    fun emptyOrWhitespaceInputReturnsEmpty() {
        assertEquals("", LegalTextReflow.reflow(""))
        assertEquals("", LegalTextReflow.reflow("   \n  \n"))
    }
}
