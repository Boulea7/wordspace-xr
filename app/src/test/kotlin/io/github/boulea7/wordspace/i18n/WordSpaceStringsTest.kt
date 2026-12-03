package io.github.boulea7.wordspace.i18n

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 双语键表齐全性守卫（SPEC 17.H）。
 *
 * [WordSpaceCopy] 是一个 263 成员的文案端口：早期它是 263 参的数据类，
 * HotSpot 因方法签名参数槽超过 255 直接抛 ClassFormatError，JVM/Robolectric
 * 测试一旦触碰 `controller.copy` 就无法加载该类（Android ART / D8 不受此
 * HotSpot 限制）。现在它是同名 interface，ZH/EN 是两个匿名实现，属性名与
 * 全部文案保持不变，JVM 截图测试可以真实渲染双语文案。
 *
 * 这里仍做源码级键对齐检查：
 * 1. 接口声明的每个 `val key` 都必须在 ZH 与 EN 两个匿名对象中以 `override val key =` 赋值
 *    （Kotlin 接口 + 匿名对象本身也在编译期强制两语都实现全部成员）；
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
            .findAll(source.substringAfter("interface WordSpaceCopy {").substringBefore("\n}"))
            .map { it.groupValues[1] }
            .toList()
        assertTrue("WordSpaceCopy should declare many fields", fieldNames.size > 150)

        // ZH / EN 两个匿名实现块的边界。
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)
        assertTrue("ZH block found", zhBlock.isNotBlank())
        assertTrue("EN block found", enBlock.isNotBlank())

        for (name in fieldNames) {
            // 重构后函数类型键的实现行带显式类型（`override val a11yTab: (String) -> String = …`），
            // 因此按整行 `override val <name> … =` 匹配，而不是要求名字后紧跟 `=`。
            val assignment = Regex("""(?m)^\s*override\s+val\s+${Regex.escape(name)}\b[^\n=]*=""")
            assertTrue("ZH must assign $name", assignment.containsMatchIn(zhBlock))
            assertTrue("EN must assign $name", assignment.containsMatchIn(enBlock))
        }
    }

    @Test
    fun importAndEmptyStateKeysExistInBothLanguages() {
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)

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

    @Test
    fun onboardingRecommendedLimitButtonDoesNotDuplicateTag() {
        // 评审 major：limit==20 的 label 本身已是「20 个 · 推荐 / 20 · Recommended」，
        // OnboardingScreen 不得再拼接 obRecommendedTag（旧代码渲染成「推荐 · 推荐」）。
        val onboarding = uiSource("OnboardingScreen.kt")
        assertTrue("OnboardingScreen must not append obRecommendedTag again", !onboarding.contains("copy.obRecommendedTag"))
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)
        assertTrue(zhBlock.contains("obLimitRecommended = \"20 个 · 推荐\""))
        assertTrue(enBlock.contains("obLimitRecommended = \"20 · Recommended\""))
    }

    @Test
    fun localizedKeyHintsAndLabelSeparatorExistAndAreUsed() {
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)
        assertTrue(zhBlock.contains("readyKeyHints = \"1 / 2 / 3 / 4 · 空格\""))
        assertTrue(enBlock.contains("readyKeyHints = \"1 / 2 / 3 / 4 · Space\""))
        // 函数类型键在 interface 重构后带显式参数类型，断言完整实现行（含分隔符格式）。
        assertTrue(zhBlock.contains("override val labelValue: (label: String, value: String) -> String = { label, value -> \"\$label：\$value\" }"))
        assertTrue(enBlock.contains("override val labelValue: (label: String, value: String) -> String = { label, value -> \"\$label: \$value\" }"))

        val onboarding = uiSource("OnboardingScreen.kt")
        val study = uiSource("StudyScreen.kt")
        assertTrue(onboarding.contains("copy.readyKeyHints"))
        assertTrue(onboarding.contains("copy.labelValue("))
        assertTrue(study.contains("copy.labelValue("))
        // 硬编码键位提示字面量不得残留在 UI 代码中（SPEC 17.H）。
        uiDir().walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val text = file.readText(Charsets.UTF_8)
            assertTrue("${file.name} must not hardcode the English key-hint line", !text.contains("\"1 / 2 / 3 / 4 · Space\""))
        }
    }

    @Test
    fun noSubMetaHardcoded14SpLiteralsRemain() {
        // SPEC 13.2 / SPATIAL_API_NOTES 4.2：辅助文字统一 MetaSize=15sp，禁止 14.sp 字面量。
        uiDir().walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val text = file.readText(Charsets.UTF_8)
            assertTrue("${file.name} still uses hardcoded 14.sp", !Regex("""fontSize\s*=\s*14\.sp""").containsMatchIn(text))
        }
    }

    @Test
    fun newAccessibilityAndImportKeysExistInBothLocales() {
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)
        listOf(
            "deckDetailClearSearch",
            "wordDetailEmpty",
            "recoveryReimport",
            "importChoiceAuto",
            "importEncodingUtf8",
            "importEncodingGbk",
            "importErrorEncoding",
        ).forEach { key ->
            assertTrue("ZH must assign $key", Regex("""\b$key\s*=""").containsMatchIn(zhBlock))
            assertTrue("EN must assign $key", Regex("""\b$key\s*=""").containsMatchIn(enBlock))
        }
        assertTrue(zhBlock.contains("deckDetailClearSearch = \"清除搜索词\""))
        assertTrue(enBlock.contains("deckDetailClearSearch = \"Clear search\""))
        assertTrue(zhBlock.contains("recoveryReimport = \"重新导入词表\""))
        assertTrue(enBlock.contains("recoveryReimport = \"Re-import deck\""))
    }

    private fun uiDir(): File {
        val candidates = listOf(
            File("src/main/kotlin/io/github/boulea7/wordspace/ui"),
            File("app/src/main/kotlin/io/github/boulea7/wordspace/ui"),
            File("/Users/ln/Developer/Personal/wordspace-xr/app/src/main/kotlin/io/github/boulea7/wordspace/ui"),
        )
        return candidates.first { it.exists() }
    }

    private fun uiSource(fileName: String): String =
        File(uiDir(), fileName).readText(Charsets.UTF_8)

    /** 取从 [marker] 开始到下一个顶层对象闭合 `    }` 结束的实现块文本。 */
    private fun blockBetween(marker: String): String {
        val start = source.indexOf(marker)
        if (start < 0) return ""
        val after = source.substring(start)
        val end = after.indexOf("\n    }")
        return if (end < 0) after else after.substring(0, end)
    }

    companion object {
        private const val ZH_MARKER = "private val ZH: WordSpaceCopy = object : WordSpaceCopy {"
        private const val EN_MARKER = "private val EN: WordSpaceCopy = object : WordSpaceCopy {"
    }
}
