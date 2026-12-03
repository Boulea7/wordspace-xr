package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ImportPlanner：预览统计（总数/有效/无效/文件内重复/与已有重复/可导入）、
 * 文件名推导、20,000 行与零有效行上限、新词库与卡片构建。
 */
class ImportPlannerTest {

    private fun parse(csv: String, fileName: String = "my-list.csv"): ParseResult =
        DeckParser.parseText(csv, ParseOptions(fileName = fileName))

    @Test
    fun analyzesPreviewCountsAndDeduplicates() {
        val csv = buildString {
            appendLine("word,meaning,ipa,example")
            appendLine("apple,苹果,ˈæpl,An apple.")
            appendLine("Apple,苹果（重复大小写）,ˈæpl,") // 文件内重复（归一化后同键）
            appendLine("banana,香蕉,bəˈnɑːnə,")
            appendLine(",缺单词,") // 无效 NO_WORD
            appendLine("cherry,,") // 无效 NO_MEANING
        }
        val result = parse(csv)
        // 5 条数据行（表头剔除）：apple / Apple / banana / 空word / cherry空释义
        assertEquals(5, result.rows.size)
        assertEquals(3, result.validCount)
        assertEquals(2, result.invalidCount)

        // 仓库已有 apple（与文件首行同键）
        val existing = setOf(DeckParser.normalizedWord("apple"), DeckParser.normalizedWord("existing"))
        val preview = ImportPlanner.analyze("my-list.csv", result, existing)

        assertEquals("my-list", preview.suggestedName)
        assertEquals(DeckFormat.CSV, preview.format)
        assertEquals(',', preview.delimiter)
        assertTrue(preview.hasHeader)
        assertEquals(5, preview.stats.totalRows)
        assertEquals(3, preview.stats.validRows)
        assertEquals(2, preview.stats.invalidRows)
        assertEquals(1, preview.stats.withinFileDuplicates)
        // 去重后唯一有效行：apple、banana；apple 与已有重复
        assertEquals(1, preview.stats.existingDuplicates)
        assertEquals(2, preview.stats.importableCount)
        // 预览样例为前 10 行（这里 5 行全量）
        assertEquals(5, preview.samples.size)
        assertEquals(2, preview.importable.size)
        assertEquals("apple", preview.importable.first().word)
    }

    @Test
    fun suggestedDeckNameStripsExtensionAndPath() {
        assertEquals("四级词表", ImportPlanner.suggestedDeckName("四级词表.csv"))
        assertEquals("anki-export", ImportPlanner.suggestedDeckName("/sdcard/Download/anki-export.txt"))
        assertEquals("noext", ImportPlanner.suggestedDeckName("noext"))
        assertEquals("", ImportPlanner.suggestedDeckName(null))
        assertEquals("", ImportPlanner.suggestedDeckName(""))
    }

    @Test
    fun rowLimitRejectsOver20000DataRows() {
        val sb = StringBuilder("word\tmeaning\n")
        repeat(ImportPlanner.MAX_DATA_ROWS + 1) { i ->
            sb.append("word$i\t释义$i\n")
        }
        val result = parse(sb.toString(), "big.tsv")
        assertEquals(ImportPlanner.MAX_DATA_ROWS + 1, result.rows.size)
        val ex = assertThrows(ImportLimitException::class.java) {
            ImportPlanner.checkRowLimit(result)
        }
        assertEquals(ImportPlanner.ImportErrorKind.TOO_LARGE, ex.kind)
    }

    @Test
    fun emptyValidRowsRaisesEmptyError() {
        val result = parse("word,meaning\n,只有释义\nanother,\n")
        val preview = ImportPlanner.analyze("bad.csv", result, emptySet())
        assertEquals(0, preview.stats.importableCount)
        val ex = assertThrows(ImportLimitException::class.java) {
            ImportPlanner.checkNonEmpty(preview)
        }
        assertEquals(ImportPlanner.ImportErrorKind.EMPTY, ex.kind)
    }

    @Test
    fun buildsImportedDeckAndCardsWithStableIdsAndDefaults() {
        val csv = "word,meaning,ipa,example,example_zh\n" +
            "apple,苹果,ˈæpl,An apple a day.,一天一苹果。\n" +
            "banana,香蕉,bəˈnɑːnə,,\n"
        val preview = ImportPlanner.analyze("fruits.csv", parse(csv), emptySet())
        val now = 1_733_300_000_000L
        val deck = ImportPlanner.buildDeck(preview, "水果词库", "imp-abc123def456", now)
        val cards = ImportPlanner.buildCards(preview, "imp-abc123def456", now)

        assertEquals("imp-abc123def456", deck.id)
        assertEquals("水果词库", deck.nameZh)
        assertEquals("水果词库", deck.nameEn)
        assertEquals(DeckSource.IMPORTED, deck.source)
        assertEquals("csv", deck.format)
        assertEquals(2, deck.cardCount)
        assertEquals(now, deck.createdAtEpochMs)

        assertEquals(2, cards.size)
        assertEquals("imp-abc123def456:0001", cards.first().id)
        assertEquals("imp-abc123def456:0002", cards[1].id)
        assertEquals("apple", cards[0].word)
        assertEquals("ˈæpl", cards[0].ipa)
        assertEquals("苹果", cards[0].meaningZh)
        assertEquals("An apple a day.", cards[0].exampleEn)
        assertEquals("一天一苹果。", cards[0].exampleZh)
        // 可选空字段为 null，SRS 全部 NEW 默认
        assertEquals(null, cards[1].exampleEn)
        assertTrue(cards.all { it.state == CardState.NEW && it.ef == Card.DEFAULT_EF && it.dueEpochMs == 0L })
    }

    @Test
    fun existingDuplicatesAreCountedButStillImportedIntoNewDeck() {
        // 新建词库目标内重复为 0；与全库已有词同键只计数，不阻止导入。
        val csv = "word,meaning\napple,苹果\n"
        val existing = setOf("apple")
        val preview = ImportPlanner.analyze("dup.csv", parse(csv), existing)
        assertEquals(1, preview.stats.existingDuplicates)
        assertEquals(1, preview.stats.importableCount)
        val cards = ImportPlanner.buildCards(preview, "imp-newdeck", 1L)
        assertEquals(1, cards.size)
        assertEquals("imp-newdeck:0001", cards.single().id)
    }
}
