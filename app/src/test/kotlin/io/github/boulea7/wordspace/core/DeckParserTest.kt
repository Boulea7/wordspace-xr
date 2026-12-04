package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.Charset

/**
 * DeckParser：CSV 引号/逗号/转义、TSV 表头、分号、中文表头、Anki 纯文本指令与 HTML、
 * BOM、GBK 回退、无效行、文件内去重，以及仓库真实 assets/decks 目录 TSV 的加载。
 */
class DeckParserTest {

    // ---- CSV with quotes and commas ----

    @Test
    fun parsesCsvWithQuotedCommasAndEscapedQuotes() {
        val csv = buildString {
            appendLine("word,meaning,ipa,example")
            appendLine("apple,\"苹果,一种水果\",ˈæpl,\"An apple a day, keeps the doctor away.\"")
            appendLine("hello,\"他说\"\"你好\"\"\",həˈləʊ,\"Say \"\"hi\"\"\"")
        }
        val result = DeckParser.parseText(csv, ParseOptions(fileName = "words.csv"))

        assertEquals(DeckFormat.CSV, result.format)
        assertEquals(',', result.delimiter)
        assertTrue(result.hasHeader)
        assertEquals(0, result.mapping.word)
        assertEquals(1, result.mapping.meaningZh)
        assertEquals(2, result.mapping.ipa)
        assertEquals(3, result.mapping.exampleEn)
        assertEquals(2, result.rows.size)

        val apple = result.rows[0]
        assertEquals("apple", apple.word)
        assertEquals("苹果,一种水果", apple.meaningZh)
        assertEquals("ˈæpl", apple.ipa)
        assertEquals("An apple a day, keeps the doctor away.", apple.exampleEn)
        assertTrue(apple.valid)

        val hello = result.rows[1]
        assertEquals("hello", hello.word)
        assertEquals("他说\"你好\"", hello.meaningZh)
        assertEquals("Say \"hi\"", hello.exampleEn)
    }

    // ---- TSV with the bundled header shape ----

    @Test
    fun parsesTsvWithBundledHeaderAndEmptyOptionalExample() {
        val tsv = "word\tphonetic\tpos\tmeaning\texample\n" +
            "abandon\təˈbændən\tv.\t放弃；抛弃\t\n" +
            "benefit\tˈbenɪfɪt\tn.\t益处；好处 v. 受益\tRegular exercise benefits health.\n"
        val result = DeckParser.parseText(tsv, ParseOptions(fileName = "cet4-core.tsv"))

        assertEquals(DeckFormat.TSV, result.format)
        assertEquals('\t', result.delimiter)
        assertTrue(result.hasHeader)
        assertEquals(0, result.mapping.word)
        assertEquals(1, result.mapping.ipa)
        assertEquals(2, result.mapping.pos)
        assertEquals(3, result.mapping.meaningZh)
        assertEquals(4, result.mapping.exampleEn)

        val first = result.rows[0]
        assertEquals("abandon", first.word)
        assertEquals("əˈbændən", first.ipa)
        assertEquals("v.", first.pos)
        assertEquals("放弃；抛弃", first.meaningZh)
        assertEquals("", first.exampleEn)
        assertTrue(first.valid)

        val second = result.rows[1]
        assertEquals("Regular exercise benefits health.", second.exampleEn)
    }

    @Test
    fun detectsSemicolonDelimiter() {
        val text = "word;meaning;ipa\napple;苹果;ˈæpl\n"
        val result = DeckParser.parseText(text, ParseOptions(fileName = "list.txt"))
        assertEquals(';', result.delimiter)
        assertTrue(result.hasHeader)
        assertEquals("apple", result.rows.single().word)
        assertEquals("苹果", result.rows.single().meaningZh)
        assertEquals("ˈæpl", result.rows.single().ipa)
    }

    @Test
    fun detectsChineseHeaderAliases() {
        val text = "单词,释义,音标,例句\napple,苹果,ˈæpl,An apple.\n"
        val result = DeckParser.parseText(text)
        assertTrue(result.hasHeader)
        assertEquals(0, result.mapping.word)
        assertEquals(1, result.mapping.meaningZh)
        assertEquals(2, result.mapping.ipa)
        assertEquals(3, result.mapping.exampleEn)
        assertEquals("苹果", result.rows.single().meaningZh)
    }

    @Test
    fun positionalMappingWithoutHeader() {
        // 3 列无表头 → [word, ipa, meaning]
        val text = "apple\tˈæpl\t苹果\nbanana\tbəˈnɑːnə\t香蕉\n"
        val result = DeckParser.parseText(text)
        assertFalse(result.hasHeader)
        assertEquals(0, result.mapping.word)
        assertEquals(1, result.mapping.ipa)
        assertEquals(2, result.mapping.meaningZh)
        assertEquals("苹果", result.rows[0].meaningZh)
        assertEquals("bəˈnɑːnə", result.rows[1].ipa)
    }

    // ---- Anki plain text ----

    @Test
    fun parsesAnkiPlainTextWithDirectivesHtmlAndTags() {
        val anki = """
            #separator:tab
            #html:true
            #tags column:4
            apple	ˈæpl	苹果	food fruit
            <b>banana</b>	/bəˈnɑːnə/	香蕉	[sound:banana.mp3] fruit
        """.trimIndent()

        val result = DeckParser.parseText(anki, ParseOptions(fileName = "anki-export.txt"))

        assertEquals(DeckFormat.ANKI_TEXT, result.format)
        assertEquals('\t', result.delimiter)
        assertEquals("three # directive lines are skipped", 3, result.skipped)
        assertEquals(2, result.rows.size)
        assertEquals("true", result.directives["html"])
        assertEquals(3, result.mapping.tags)

        val apple = result.rows[0]
        assertEquals("apple", apple.word)
        assertEquals(listOf("food", "fruit"), apple.tags)

        val banana = result.rows[1]
        assertEquals("HTML tags stripped from word", "banana", banana.word)
        assertFalse(banana.ipa.contains("<"))
        assertTrue(banana.ipa.contains("bəˈnɑːnə"))
        assertEquals("香蕉", banana.meaningZh)
        assertEquals("sound marker dropped, tag kept", listOf("fruit"), banana.tags)
    }

    @Test
    fun stripsHtmlEntitiesAndTags() {
        val html = "<p>He said &quot;hi&quot; &amp; left&nbsp;now</p>"
        val stripped = DeckParser.stripHtml(html)
        assertEquals("He said \"hi\" & left now", stripped)
    }

    // ---- BOM and GBK ----

    @Test
    fun stripsUtf8Bom() {
        val content = "word\tmeaning\napple\t苹果\n".toByteArray(Charsets.UTF_8)
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + content
        val result = DeckParser.parseBytes(bom)
        assertEquals("UTF-8", result.encoding)
        assertEquals("apple", result.rows.single { it.word == "apple" }.word)
        assertTrue(result.rows.none { it.word.startsWith("﻿") })
    }

    @Test
    fun fallsBackToGbkForNonUtf8Bytes() {
        val gbkText = "apple\t苹果\nbanana\t香蕉\n"
        val bytes = gbkText.toByteArray(Charset.forName("GBK"))
        // 前置断言：这些字节确实不是合法 UTF-8
        val strict = Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
        var utf8Failed = false
        try {
            strict.decode(java.nio.ByteBuffer.wrap(bytes))
        } catch (_: Exception) {
            utf8Failed = true
        }
        assertTrue("GBK sample must be invalid UTF-8", utf8Failed)

        val result = DeckParser.parseBytes(bytes)
        assertEquals("GBK", result.encoding)
        assertEquals(2, result.rows.size)
        assertEquals("苹果", result.rows[0].meaningZh)
        assertEquals("香蕉", result.rows[1].meaningZh)
        assertEquals("apple", result.rows[0].word)
    }

    @Test
    fun forcedEncodingOverride() {
        val bytes = "apple\t苹果\n".toByteArray(Charset.forName("GBK"))
        val result = DeckParser.parseBytes(bytes, ParseOptions(encoding = "GBK"))
        assertEquals("GBK", result.encoding)
        assertEquals("苹果", result.rows.single().meaningZh)
    }

    // ---- validation and dedupe ----

    @Test
    fun marksInvalidRowsWithoutBlockingOthers() {
        val text = "word,meaning\napple,苹果\n,有释义\nbanana,\n"
        val result = DeckParser.parseText(text)
        assertEquals(3, result.rows.size)
        assertEquals(1, result.validCount)
        assertEquals(2, result.invalidCount)
        assertEquals("NO_WORD", result.rows[1].invalidReason)
        assertEquals("NO_MEANING", result.rows[2].invalidReason)
    }

    @Test
    fun dedupesWithinFileByNormalizedWord() {
        val text = "word,meaning\nApple,苹果\napple ,苹果2\nbanana,香蕉\n"
        val result = DeckParser.parseText(text)
        val deduped = DeckParser.dedupeWithinFile(result.rows)
        assertEquals(2, deduped.rows.size)
        assertEquals(1, deduped.duplicateSkipped)
        assertEquals("Apple", deduped.rows.first().word)
    }

    // ---- real bundled assets ----

    @Test
    fun loadsRealBundledTsvAssetsAndIndex() {
        val assetsDir = resolveAssetsDir()
        val indexFile = File(assetsDir, "index.json")
        assertTrue("assets/decks/index.json must exist at $indexFile", indexFile.exists())

        val indexJson = indexFile.readText(Charsets.UTF_8)
        val entries = BundledDecks.parseIndex(indexJson)
        assertEquals(3, entries.size)
        assertEquals("cet4-core", entries.first().id)

        val contents = entries.associate { entry ->
            entry.file to File(assetsDir, entry.file).readText(Charsets.UTF_8)
        }
        val seeds = BundledDecks.loadAll(indexJson, contents, nowMs = 1_733_300_000_000L)
        assertEquals(3, seeds.size)

        val cet4 = seeds.first { it.deck.id == "cet4-core" }
        assertEquals(1000, cet4.cards.size)
        assertEquals(1000, cet4.deck.cardCount)
        assertEquals("cet4-core:0001", cet4.cards.first().id)
        assertEquals("state", cet4.cards.first().word)
        assertEquals("steit", cet4.cards.first().ipa)
        assertEquals("n", cet4.cards.first().pos)
        assertEquals("州；状态；情形", cet4.cards.first().meaningZh)
        // 种子卡片全部是 NEW 默认 SRS
        assertTrue(cet4.cards.all { it.state == CardState.NEW && it.ef == 2.5 && it.dueEpochMs == 0L })

        val gaokaoLike = seeds.first { it.deck.id == "daily-300" }
        assertEquals(300, gaokaoLike.cards.size)
        assertEquals("daily-300:0001", gaokaoLike.cards.first().id)

        val cet6 = seeds.first { it.deck.id == "cet6-core" }
        assertEquals(800, cet6.cards.size)
    }

    @Test
    fun parsesAndPropagatesBilingualDeckDescriptions() {
        // 第七节问题 13：index.json 的 desc_zh/desc_en 必须经 parseIndex → loadDeck
        // 传播到 Deck 模型，引导选词卡才能显示双语简介。
        val assetsDir = resolveAssetsDir()
        val indexJson = File(assetsDir, "index.json").readText(Charsets.UTF_8)
        val entries = BundledDecks.parseIndex(indexJson)

        val cet4 = entries.first { it.id == "cet4-core" }
        assertEquals("四级高频核心，适合从零打基础", cet4.descZh)
        assertEquals("High-frequency CET-4 words, ideal for building a foundation", cet4.descEn)
        val cet6 = entries.first { it.id == "cet6-core" }
        assertEquals("六级进阶词汇，建议有四级基础后使用", cet6.descZh)
        assertEquals("Advanced CET-6 vocabulary, best after CET-4", cet6.descEn)
        val daily = entries.first { it.id == "daily-300" }
        assertEquals("生活里最常用的 300 个词", daily.descZh)
        assertEquals("The 300 words you use most in daily life", daily.descEn)

        val contents = entries.associate { entry ->
            entry.file to File(assetsDir, entry.file).readText(Charsets.UTF_8)
        }
        val seeds = BundledDecks.loadAll(indexJson, contents, nowMs = 1_733_300_000_000L)
        assertEquals(cet4.descZh, seeds.first { it.deck.id == "cet4-core" }.deck.descZh)
        assertEquals(cet4.descEn, seeds.first { it.deck.id == "cet4-core" }.deck.descEn)
        assertEquals(daily.descZh, seeds.first { it.deck.id == "daily-300" }.deck.descZh)
        assertEquals(daily.descEn, seeds.first { it.deck.id == "daily-300" }.deck.descEn)

        // 合成索引：snake_case 新键解析；缺失描述回退空串（旧 index 向后兼容）。
        val synthetic = """
            [
              {"id":"d1","title_zh":"甲库","title_en":"Deck A","file":"d1.tsv","count":1,"source":"test",
               "desc_zh":"中文简介","desc_en":"English intro"},
              {"id":"d2","title_zh":"乙库","title_en":"Deck B","file":"d2.tsv","count":0,"source":"test"}
            ]
        """.trimIndent()
        val parsed = BundledDecks.parseIndex(synthetic)
        assertEquals("中文简介", parsed.first { it.id == "d1" }.descZh)
        assertEquals("English intro", parsed.first { it.id == "d1" }.descEn)
        assertEquals("", parsed.first { it.id == "d2" }.descZh)
        assertEquals("", parsed.first { it.id == "d2" }.descEn)

        // loadDeck 把 entry 描述写入 Deck（而非硬编码空串）。
        val seed = BundledDecks.loadDeck(
            parsed.first { it.id == "d1" },
            "word,meaning\napple,苹果\n",
            1_733_300_000_000L,
        )
        assertEquals("中文简介", seed.deck.descZh)
        assertEquals("English intro", seed.deck.descEn)
    }

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets/decks"),
            File("app/src/main/assets/decks"),
        )
        return candidates.first { it.exists() && File(it, "index.json").exists() }
    }
}
