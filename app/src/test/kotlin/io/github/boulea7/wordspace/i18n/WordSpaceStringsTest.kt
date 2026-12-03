package io.github.boulea7.wordspace.i18n

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 双语键表齐全性守卫（SPEC 17.H）。
 *
 * [WordSpaceCopy] 是一个字段很多的数据类（240+ 字段），其构造器签名接近
 * JVM class 文件方法参数上限，无法在 JVM 单测中被 ClassLoader 加载
 * （Android ART / D8 不受此 HotSpot 限制）。因此这里不反射加载类，
 * 而是对 `WordSpaceStrings.kt` 做源码级键对齐检查：
 * 1. 数据类声明的每个 `val key` 都必须在 ZH 与 EN 两个构造块中以 `key =` 赋值
 *    （Kotlin 命名参数 + 单一数据类本身也在编译期强制两语都提供全部字段）；
 * 2. 关键导入/空态键在两语块中都有非空文案；
 * 3. 已移除的占位键不得残留。
 */
class WordSpaceStringsTest {

    private val source: String by lazy {
        val candidates = listOf(
            File("src/main/kotlin/io/github/boulea7/wordspace/i18n/WordSpaceStrings.kt"),
            File("app/src/main/kotlin/io/github/boulea7/wordspace/i18n/WordSpaceStrings.kt"),
            File("/Users/ln/Developer/Personal/wordspace-xr/app/src/main/kotlin/io/github/boulea7/wordspace/i18n/WordSpaceStrings.kt"),
        )
        val file = candidates.first { it.exists() }
        file.readText(Charsets.UTF_8)
    }

    @Test
    fun everyCopyFieldIsAssignedInBothLocales() {
        val fieldNames = Regex("""^\s*val\s+([A-Za-z0-9_]+)\s*:""", RegexOption.MULTILINE)
            .findAll(source.substringAfter("data class WordSpaceCopy(").substringBefore("\n)"))
            .map { it.groupValues[1] }
            .toList()
        assertTrue("WordSpaceCopy should declare many fields", fieldNames.size > 150)

        // ZH / EN 两个实例构造块的边界。
        val zhBlock = blockBetween("private val ZH = WordSpaceCopy(")
        val enBlock = blockBetween("private val EN = WordSpaceCopy(")
        assertTrue("ZH block found", zhBlock.isNotBlank())
        assertTrue("EN block found", enBlock.isNotBlank())

        for (name in fieldNames) {
            val assignment = Regex("""\b${Regex.escape(name)}\s*=""")
            assertTrue("ZH must assign $name", assignment.containsMatchIn(zhBlock))
            assertTrue("EN must assign $name", assignment.containsMatchIn(enBlock))
        }
    }

    @Test
    fun importAndEmptyStateKeysExistInBothLanguages() {
        val zhBlock = blockBetween("private val ZH = WordSpaceCopy(")
        val enBlock = blockBetween("private val EN = WordSpaceCopy(")

        // 中文关键文案
        assertTrue(zhBlock.contains("importConfirm = \"确认导入\""))
        assertTrue(zhBlock.contains("importTitle = \"导入词表\""))
        assertTrue(zhBlock.contains("importErrorTooLarge = \"文件过大：上限 5 MB、20,000 行。\""))
        assertTrue(zhBlock.contains("todayLearnNew = \"学新词\""))
        assertTrue(zhBlock.contains("todayNoDecksTitle = \"没有启用的词库\""))
        assertTrue(zhBlock.contains("a11yDecrease = \"减少\""))
        assertTrue(zhBlock.contains("a11yIncrease = \"增加\""))

        // English key copy
        assertTrue(enBlock.contains("importConfirm = \"Import\""))
        assertTrue(enBlock.contains("importTitle = \"Import deck\""))
        assertTrue(enBlock.contains("importErrorTooLarge = \"File too large: limit 5 MB / 20,000 rows.\""))
        assertTrue(enBlock.contains("todayLearnNew = \"Learn new words\""))
        assertTrue(enBlock.contains("todayNoDecksTitle = \"No deck enabled\""))
        assertTrue(enBlock.contains("a11yDecrease = \"Decrease\""))
        assertTrue(enBlock.contains("a11yIncrease = \"Increase\""))
    }

    @Test
    fun removedPlaceholderKeysAreGone() {
        assertTrue(!source.contains("importPlaceholderTitle"))
        assertTrue(!source.contains("importPlaceholderBody"))
        assertTrue(!source.contains("importComingSoon"))
    }

    /** 取从 [marker] 开始到下一个顶层 `)` 结束的构造块文本。 */
    private fun blockBetween(marker: String): String {
        val start = source.indexOf(marker)
        if (start < 0) return ""
        val after = source.substring(start)
        val end = after.indexOf("\n    )")
        return if (end < 0) after else after.substring(0, end)
    }
}
