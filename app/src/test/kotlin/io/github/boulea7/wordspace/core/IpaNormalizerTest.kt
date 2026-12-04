package io.github.boulea7.wordspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * [IpaNormalizer] 守卫：
 * 1. 映射表中的每一条西里尔/遗留形似字符都一对一映射到约定 IPA 码点；
 * 2. 规范化是幂等的，且不改动合法 IPA / ASCII；
 * 3. 经生产解析路径（[BundledDecks.loadAll] → [DeckParser]）加载的全部
 *    2100 张内置卡，其 `ipa` 中不再残留任何西里尔区块码点 U+0400–U+04FF；
 * 4. 源 TSV 文件保持原样（仍含西里尔形似字），规范化只发生在解析层。
 */
class IpaNormalizerTest {

    // ---- 每条映射逐一覆盖 ----

    @Test
    fun mapsEveryCyrillicLookAlikeToCanonicalIpa() {
        // 任务点名的两对实际/潜在混淆。
        assertMapping("ә", "ə", 0x04D9, 0x0259)
        assertMapping("Ә", "ə", 0x04D8, 0x0259)
        assertMapping("є", "ɛ", 0x0454, 0x025B)
        assertMapping("Є", "ɛ", 0x0404, 0x025B)
        assertMapping("ӡ", "ʒ", 0x04E1, 0x0292)
        assertMapping("Ӡ", "ʒ", 0x04E0, 0x0292)
        assertMapping("о", "ɔ", 0x043E, 0x0254)
        assertMapping("О", "ɔ", 0x041E, 0x0254)
        assertMapping("а", "ɑ", 0x0430, 0x0251)
        assertMapping("А", "ɑ", 0x0410, 0x0251)
        assertMapping("і", "i", 0x0456, 0x0069)
        assertMapping("І", "I", 0x0406, 0x0049)

        // 映射表自身完整性：所有键都在西里尔区块，所有值都与键不同，
        // 且 normalize 对每个键的输出恰好是表中值。
        IpaNormalizer.LOOKALIKE_MAP.forEach { (from, to) ->
            assertTrue("key U+${hex(from)} must be Cyrillic", from.code in 0x0400..0x04FF)
            assertTrue("mapping must change the code point", from != to)
            assertEquals(to.toString(), IpaNormalizer.normalize(from.toString()))
        }
    }

    @Test
    fun normalizesRealBundledPhonetics() {
        // cet4-core 实际数据：against /ә'geinst/、area /'єәriә/。
        assertEquals("ə'geinst", IpaNormalizer.normalize("ә'geinst"))
        assertEquals("'ɛəriə", IpaNormalizer.normalize("'єәriә"))
        // 混合串：同一音标内多个形似字全部替换，其余 IPA 字符不动。
        val mixed = "in.vaiәrәn'mentәl"
        assertEquals("in.vaiərən'mentəl", IpaNormalizer.normalize(mixed))
        // 已是正确 IPA 的字符保持不变。
        val canonical = "'næʃənəl pɑ:t ɒv ʌŋ θð ʃʒ ɡ"
        assertEquals(canonical, IpaNormalizer.normalize(canonical))
    }

    @Test
    fun normalizeIsIdempotentAndPreservesEmpty() {
        val sample = "ә'geinst 'єәriә ӡоаі"
        val once = IpaNormalizer.normalize(sample)
        assertEquals(once, IpaNormalizer.normalize(once))
        assertEquals("", IpaNormalizer.normalize(""))
        assertFalse(IpaNormalizer.containsCyrillic(IpaNormalizer.normalize(sample)))
        assertTrue(IpaNormalizer.containsCyrillic("abcә"))
        assertFalse(IpaNormalizer.containsCyrillic("əɛʒɔɑi"))
    }

    // ---- 解析路径集成：CSV/TSV/Anki 与内置词库全部规范化 ----

    @Test
    fun parserNormalizesIpaForCsvTsvAndAnkiImports() {
        val tsv = "word\tphonetic\tpos\tmeaning\n" +
            "against\tә'geinst\tprep\t反对\n" +
            "area\t'єәriә\tn\t区域\n"
        val tsvResult = DeckParser.parseText(tsv, ParseOptions(fileName = "x.tsv"))
        assertEquals("ə'geinst", tsvResult.rows[0].ipa)
        assertEquals("'ɛəriə", tsvResult.rows[1].ipa)
        assertTrue(tsvResult.rows.none { IpaNormalizer.containsCyrillic(it.ipa) })

        val csv = "word,phonetic,meaning\nmajor,'meidӡә,主要\n"
        val csvResult = DeckParser.parseText(csv, ParseOptions(fileName = "x.csv"))
        assertEquals("'meidʒə", csvResult.rows.single().ipa)

        val anki = "#separator:tab\napple\tәpl\t苹果\n".trimIndent()
        val ankiResult = DeckParser.parseText(anki, ParseOptions(fileName = "x.txt"))
        assertEquals("əpl", ankiResult.rows.single().ipa)
    }

    @Test
    fun fullBundledDeckHasNoCyrillicInAnyParsedIpa() {
        val assetsDir = resolveAssetsDir()
        val indexJson = File(assetsDir, "index.json").readText(Charsets.UTF_8)
        val entries = BundledDecks.parseIndex(indexJson)
        val contents = entries.associate { entry ->
            entry.file to File(assetsDir, entry.file).readText(Charsets.UTF_8)
        }
        val seeds = BundledDecks.loadAll(indexJson, contents, nowMs = 1_733_300_000_000L)
        assertEquals(3, seeds.size)
        val totalCards = seeds.sumOf { it.cards.size }
        assertEquals(2100, totalCards)

        val offenders = seeds.flatMap { seed ->
            seed.cards.mapNotNull { card ->
                if (IpaNormalizer.containsCyrillic(card.ipa)) {
                    "${seed.deck.id}/${card.id} word=${card.word} ipa=${card.ipa}"
                } else null
            }
        }
        assertTrue(
            "parsed IPA must contain no Cyrillic U+0400-U+04FF, offenders: $offenders",
            offenders.isEmpty(),
        )

        // 关键回归：任务点名的词在解析后显示正确 IPA（学习卡 /steit/ 等）。
        val cet4 = seeds.first { it.deck.id == "cet4-core" }
        assertEquals("steit", cet4.cards.first { it.word == "state" }.ipa)
        assertEquals("ə'geinst", cet4.cards.first { it.word == "against" }.ipa)
        assertEquals("'ɛəriə", cet4.cards.first { it.word == "area" }.ipa)
    }

    @Test
    fun sourceTsvFilesRemainUnchangedWithCyrillicLookAlikes() {
        // 设计契约：源资产不修改，规范化只在解析层；若有人“修源文件”，
        // 本测试与 fullBundledDeckHasNoCyrillicInAnyParsedIpa 共同锁定该分工。
        val assetsDir = resolveAssetsDir()
        val cet4 = File(assetsDir, "cet4-core.tsv").readText(Charsets.UTF_8)
        assertTrue("source cet4-core.tsv should still contain U+04D9", cet4.contains('ә'))
        assertTrue("source cet4-core.tsv should still contain U+0454", cet4.contains('є'))
    }

    private fun assertMapping(input: String, expected: String, expectedFromCode: Int, expectedToCode: Int) {
        assertEquals(expectedFromCode, input.single().code)
        assertEquals(expectedToCode, expected.single().code)
        assertEquals(expected, IpaNormalizer.normalize(input))
    }

    private fun hex(ch: Char): String = ch.code.toString(16)

    private fun resolveAssetsDir(): File {
        val candidates = listOf(
            File("src/main/assets/decks"),
            File("app/src/main/assets/decks"),
            File("/Users/ln/Developer/Personal/wordspace-xr/app/src/main/assets/decks"),
        )
        return candidates.first { it.exists() && File(it, "index.json").exists() }
    }
}
