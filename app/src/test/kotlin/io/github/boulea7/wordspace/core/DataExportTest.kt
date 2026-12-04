package io.github.boulea7.wordspace.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [DataExport] 纯序列化守卫：
 * - CSV 表头恰好是任务契约 9 列；
 * - 产出的 CSV 能被仓库自己的 RFC4180 解析器 [DeckParser.parseDelimited] 往返解析，
 *   表头与样例行逐字段一致；
 * - 逗号 / 双引号 / 换行的转义正确；
 * - 进度 JSON 可被 org.json 解析且卡片 / 日志 / 设置字段往返。
 */
class DataExportTest {

    private val deckNames = mapOf("cet4-core" to "CET-4 核心词", "imp-1" to "我的词库")

    private fun stateCard() = Card(
        id = "cet4-core:0001",
        deckId = "cet4-core",
        word = "state",
        ipa = "steit",
        pos = "n",
        meaningZh = "州；状态；情形",
        intervalDays = 0.0,
        ef = Card.DEFAULT_EF,
        dueEpochMs = 0L,
        reps = 0,
        createdAtEpochMs = 1_733_300_000_000L,
    )

    @Test
    fun csvHeaderMatchesContract() {
        assertEquals(
            listOf("word", "phonetic", "pos", "meaning", "deck", "interval", "ease", "due", "reviews"),
            DataExport.CSV_HEADER.split(","),
        )
        assertEquals(9, DataExport.CSV_HEADER.split(",").size)
    }

    @Test
    fun csvEscapesCommasQuotesAndLineBreaks() {
        assertEquals("plain", DataExport.csvEscape("plain"))
        assertEquals("", DataExport.csvEscape(""))
        assertEquals("\"a,b\"", DataExport.csvEscape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", DataExport.csvEscape("say \"hi\""))
        assertEquals("\"line1\nline2\"", DataExport.csvEscape("line1\nline2"))
        assertEquals("\"cr\r\nlf\"", DataExport.csvEscape("cr\r\nlf"))
        // 含引号但无分隔符也要包裹并翻倍引号。
        assertEquals("\"a\"\"b\"", DataExport.csvEscape("a\"b"))
    }

    @Test
    fun wordsCsvRoundTripsHeaderAndSampleRowsThroughProductionParser() {
        val tricky = Card(
            id = "imp-1:0002",
            deckId = "imp-1",
            word = "a,\"b\nc",
            ipa = "ə'ɡeɪnst",
            pos = null,
            meaningZh = "含,逗号\"引号\n换行",
            intervalDays = 3.0,
            ef = 2.36,
            dueEpochMs = 1_733_300_000_000L,
            reps = 4,
            tags = listOf("tag1", "tag2"),
        )
        val csv = DataExport.wordsCsv(listOf(stateCard(), tricky), deckNames)

        // 行尾为 CRLF；表头行原样。
        assertTrue(csv.startsWith(DataExport.CSV_HEADER + "\r\n"))

        val records = DeckParser.parseDelimited(csv, ',')
        // 表头 + 2 条数据（tricky 的引号内换行不产生新记录）。
        assertEquals(3, records.size)

        val header = records[0].fields
        assertEquals(DataExport.CSV_HEADER.split(","), header)

        val state = records[1].fields
        assertEquals(9, state.size)
        assertEquals("state", state[0])
        assertEquals("steit", state[1])
        assertEquals("n", state[2])
        assertEquals("州；状态；情形", state[3])
        assertEquals("CET-4 核心词", state[4])
        assertEquals("interval 0.0 should render as 0", "0", state[5])
        assertEquals("2.5", state[6])
        assertEquals("0", state[7])
        assertEquals("0", state[8])

        val trickyFields = records[2].fields
        assertEquals(9, trickyFields.size)
        // 转义字段往返后与原始值完全一致（含逗号 / 引号 / 换行）。
        assertEquals("a,\"b\nc", trickyFields[0])
        assertEquals("ə'ɡeɪnst", trickyFields[1])
        assertEquals("null pos exports as empty field", "", trickyFields[2])
        assertEquals("含,逗号\"引号\n换行", trickyFields[3])
        assertEquals("我的词库", trickyFields[4])
        assertEquals("integer-valued double renders without .0", "3", trickyFields[5])
        assertEquals("2.36", trickyFields[6])
        assertEquals("1733300000000", trickyFields[7])
        assertEquals("4", trickyFields[8])
    }

    @Test
    fun csvFallsBackToDeckIdWhenNameMissing() {
        val csv = DataExport.wordsCsv(listOf(stateCard()), emptyMap())
        val row = DeckParser.parseDelimited(csv, ',').single { it.fields.first() == "state" }
        assertEquals("cet4-core", row.fields[4])
    }

    @Test
    fun progressJsonRoundTripsFullProgress() {
        val card = stateCard().copy(
            state = CardState.REVIEW,
            stepIndex = 2,
            intervalDays = 10.0,
            dueEpochMs = 1_733_386_400_000L,
            reps = 6,
            lapses = 1,
            againCount = 2,
            goodStreak = 3,
            inMistakeBook = true,
            introducedAtEpochMs = 1_733_000_000_000L,
            lastReviewedAtEpochMs = 1_733_300_000_000L,
            tags = listOf("cet4", "core"),
        )
        val log = ReviewLog(
            id = "log-1",
            sessionId = "sess-1",
            cardId = card.id,
            deckId = card.deckId,
            gradedAtEpochMs = 1_733_300_000_000L,
            grade = Grade.GOOD,
            q = 4,
            efBefore = 2.5,
            efAfter = 2.5,
            stateBefore = CardState.NEW,
            stateAfter = CardState.LEARNING,
            intervalBeforeMs = 0L,
            intervalAfterMs = 60_000L,
            scheduledDueEpochMs = 1_733_300_060_000L,
            mode = SessionMode.TODAY,
        )
        val session = SessionRecord(
            id = "sess-1",
            mode = SessionMode.TODAY,
            startedAtEpochMs = 1_733_300_000_000L,
            endedAtEpochMs = 1_733_300_300_000L,
            gradedCount = 1,
            newIntroduced = 1,
        )
        val data = WordSpaceData(
            settings = Settings(language = "zh", dailyNew = 20, activeDeckIds = listOf("cet4-core")),
            dailyCounters = mapOf("2026-12-04" to DailyCount(new = 12, review = 34)),
            decks = listOf(Deck(id = "cet4-core", nameZh = "CET-4 核心词", nameEn = "CET-4 Core", cardCount = 1000)),
            cards = listOf(card),
            reviewLogs = listOf(log),
            sessions = listOf(session),
        )

        val json = DataExport.progressJson(data, exportedAtEpochMs = 1_733_400_000_000L)
        val root = JSONObject(json)
        assertEquals("wordspace-progress", root.getString("format"))
        assertEquals(1, root.getInt("formatVersion"))
        assertEquals(1_733_400_000_000L, root.getLong("exportedAtEpochMs"))
        assertEquals(1, root.getInt("schemaVersion"))

        assertEquals("zh", root.getJSONObject("settings").getString("language"))
        assertEquals(20, root.getJSONObject("settings").getInt("dailyNew"))
        assertEquals("cet4-core", root.getJSONObject("settings").getJSONArray("activeDeckIds").getString(0))
        assertEquals(34, root.getJSONObject("dailyCounters").getJSONObject("2026-12-04").getInt("review"))

        val deck = root.getJSONArray("decks").getJSONObject(0)
        assertEquals("CET-4 核心词", deck.getString("nameZh"))
        assertEquals(1000, deck.getInt("cardCount"))

        val cardJson = root.getJSONArray("cards").getJSONObject(0)
        assertEquals("state", cardJson.getString("word"))
        assertEquals("steit", cardJson.getString("ipa"))
        assertEquals("n", cardJson.getString("pos"))
        assertEquals("REVIEW", cardJson.getString("state"))
        assertEquals(2.5, cardJson.getDouble("ef"), 1e-9)
        assertEquals(10.0, cardJson.getDouble("intervalDays"), 1e-9)
        assertEquals(1_733_386_400_000L, cardJson.getLong("dueEpochMs"))
        assertEquals(6, cardJson.getInt("reps"))
        assertTrue(cardJson.getBoolean("inMistakeBook"))
        assertEquals("cet4", cardJson.getJSONArray("tags").getString(0))

        val logJson = root.getJSONArray("reviewLogs").getJSONObject(0)
        assertEquals("GOOD", logJson.getString("grade"))
        assertEquals("NEW", logJson.getString("stateBefore"))
        assertEquals(60_000L, logJson.getLong("intervalAfterMs"))

        val sessionJson = root.getJSONArray("sessions").getJSONObject(0)
        assertEquals(1, sessionJson.getInt("gradedCount"))
        assertEquals(1_733_300_300_000L, sessionJson.getLong("endedAtEpochMs"))
    }

    @Test
    fun suggestedFileNamesHaveDateStampAndCorrectExtension() {
        val csvName = DataExport.suggestedFileName(DataExport.ExportKind.WORDS_CSV, 1_733_300_000_000L)
        assertTrue(csvName.matches(Regex("wordspace-words-\\d{8}\\.csv")))
        val jsonName = DataExport.suggestedFileName(DataExport.ExportKind.PROGRESS_JSON, 1_733_300_000_000L)
        assertTrue(jsonName.matches(Regex("wordspace-progress-\\d{8}\\.json")))
        assertEquals("text/csv", DataExport.ExportKind.WORDS_CSV.mimeType)
        assertEquals("application/json", DataExport.ExportKind.PROGRESS_JSON.mimeType)
        // 同一时刻两次生成文件名一致（确定性）。
        assertEquals(csvName, DataExport.suggestedFileName(DataExport.ExportKind.WORDS_CSV, 1_733_300_000_000L))
        assertFalse(csvName.contains(" "))
    }
}
