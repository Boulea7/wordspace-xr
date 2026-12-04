package io.github.boulea7.wordspace.core

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 用户学习数据导出的**纯序列化**层（不碰 Android ContentResolver / SAF）。
 *
 * Android 层（`io.github.boulea7.wordspace.export.ExportService` +
 * `LaunchActivity` 的 `ActivityResultContracts.CreateDocument`）负责拉起
 * 系统「创建文档」选择器并把这里生成的文本写入用户选定的 Uri；本对象只负责
 * 把 [WordSpaceData] / [Card] 序列化为：
 *
 * - [wordsCsv]：任务契约的 9 列 CSV
 *   `word,phonetic,pos,meaning,deck,interval,ease,due,reviews`，
 *   RFC4180 子集转义（逗号 / 引号 / 换行加引号包裹、`""` 转义），CRLF 行尾；
 * - [progressJson]：完整进度 JSON（卡片 SRS 字段、词库、设置、日计数、
 *   复习日志与会话记录），供备份/二次分析。
 *
 * 两个函数都是纯 Kotlin + org.json（Android 运行时与 JVM 单测类路径均提供），
 * 可在 JVM 单测中做往返与转义断言。
 */
object DataExport {

    /** CSV 表头（列顺序即任务契约；任何列调整都必须同步测试与文档）。 */
    const val CSV_HEADER: String =
        "word,phonetic,pos,meaning,deck,interval,ease,due,reviews"

    /** 导出文件种类：建议文件名前缀与 SAF MIME。 */
    enum class ExportKind(val fileBase: String, val extension: String, val mimeType: String) {
        WORDS_CSV("wordspace-words", "csv", "text/csv"),
        PROGRESS_JSON("wordspace-progress", "json", "application/json"),
    }

    /**
     * RFC4180 子集字段转义：字段含逗号、双引号、CR 或 LF 时用双引号包裹，
     * 内部双引号翻倍；否则原样返回（含空串）。
     */
    fun csvEscape(field: String): String {
        val needsQuotes = field.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return field
        return "\"" + field.replace("\"", "\"\"") + "\""
    }

    /** 单张卡片 → 一行 9 列 CSV（[deckDisplayName] 由调用方按当前语言解析）。 */
    fun csvRow(card: Card, deckDisplayName: String): String = listOf(
        card.word,
        card.ipa,
        card.pos.orEmpty(),
        card.meaningZh,
        deckDisplayName,
        formatNumber(card.intervalDays),
        formatNumber(card.ef),
        card.dueEpochMs.toString(),
        card.reps.toString(),
    ).joinToString(separator = ",") { csvEscape(it) }

    /**
     * 全部用户单词 → CSV 文本（含表头，CRLF 行尾）。
     * @param deckNames deckId → 词库显示名；缺失时回退 deckId。
     */
    fun wordsCsv(cards: List<Card>, deckNames: Map<String, String>): String = buildString {
        append(CSV_HEADER).append("\r\n")
        cards.forEach { card ->
            val deckName = deckNames[card.deckId] ?: card.deckId
            append(csvRow(card, deckName)).append("\r\n")
        }
    }

    /**
     * 完整进度 JSON（pretty 2 空格缩进）。[exportedAtEpochMs] 由调用方注入时钟，
     * 保证纯函数可测；内容覆盖导出时的整份 [WordSpaceData]。
     */
    fun progressJson(data: WordSpaceData, exportedAtEpochMs: Long): String {
        val root = JSONObject()
        root.put("format", FORMAT_ID)
        root.put("formatVersion", FORMAT_VERSION)
        root.put("exportedAtEpochMs", exportedAtEpochMs)
        root.put("schemaVersion", data.schemaVersion)
        root.put("appVersion", data.appVersion)
        root.put("settings", settingsJson(data.settings))

        val counters = JSONObject()
        data.dailyCounters.forEach { (dayKey, count) ->
            counters.put(dayKey, JSONObject().put("new", count.new).put("review", count.review))
        }
        root.put("dailyCounters", counters)

        root.put("decks", JSONArray().apply {
            data.decks.forEach { deck ->
                put(JSONObject()
                    .put("id", deck.id)
                    .put("nameZh", deck.nameZh)
                    .put("nameEn", deck.nameEn)
                    .put("descZh", deck.descZh)
                    .put("descEn", deck.descEn)
                    .put("source", deck.source.name)
                    .put("format", deck.format ?: JSONObject.NULL)
                    .put("license", deck.license ?: JSONObject.NULL)
                    .put("createdAtEpochMs", deck.createdAtEpochMs)
                    .put("updatedAtEpochMs", deck.updatedAtEpochMs)
                    .put("cardCount", deck.cardCount))
            }
        })

        root.put("cards", JSONArray().apply {
            data.cards.forEach { card -> put(cardJson(card)) }
        })

        root.put("reviewLogs", JSONArray().apply {
            data.reviewLogs.forEach { log ->
                put(JSONObject()
                    .put("id", log.id)
                    .put("sessionId", log.sessionId)
                    .put("cardId", log.cardId)
                    .put("deckId", log.deckId)
                    .put("gradedAtEpochMs", log.gradedAtEpochMs)
                    .put("grade", log.grade.name)
                    .put("q", log.q)
                    .put("efBefore", log.efBefore)
                    .put("efAfter", log.efAfter)
                    .put("stateBefore", log.stateBefore.name)
                    .put("stateAfter", log.stateAfter.name)
                    .put("intervalBeforeMs", log.intervalBeforeMs)
                    .put("intervalAfterMs", log.intervalAfterMs)
                    .put("scheduledDueEpochMs", log.scheduledDueEpochMs)
                    .put("mode", log.mode.name))
            }
        })

        root.put("sessions", JSONArray().apply {
            data.sessions.forEach { session ->
                put(JSONObject()
                    .put("id", session.id)
                    .put("mode", session.mode.name)
                    .put("startedAtEpochMs", session.startedAtEpochMs)
                    .put("endedAtEpochMs", session.endedAtEpochMs ?: JSONObject.NULL)
                    .put("gradedCount", session.gradedCount)
                    .put("newIntroduced", session.newIntroduced)
                    .put("againCount", session.againCount)
                    .put("passCount", session.passCount))
            }
        })

        return root.toString(2)
    }

    /** SAF CreateDocument 的建议文件名：`wordspace-words-20261204.csv` 形式（本地日期）。 */
    fun suggestedFileName(kind: ExportKind, nowMs: Long): String {
        val date = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate()
        return "${kind.fileBase}-${date.format(DateTimeFormatter.BASIC_ISO_DATE)}.${kind.extension}"
    }

    /** 整数浮点（如 3.0）输出为 `3`，非整数（如 2.5 / 2.18）保留最短十进制。 */
    private fun formatNumber(value: Double): String =
        if (value.isFinite() && value.toLong().toDouble() == value) value.toLong().toString()
        else value.toString()

    private fun settingsJson(s: Settings): JSONObject = JSONObject()
        .put("language", s.language)
        .put("dailyNew", s.dailyNew)
        .put("dailyReview", s.dailyReview)
        .put("autoSpeak", s.autoSpeak)
        .put("speechRate", s.speechRate)
        .put("reduceTransparency", s.reduceTransparency)
        .put("activeDeckIds", JSONArray().apply { s.activeDeckIds.forEach { put(it) } })
        .put("activeDeckId", s.activeDeckId ?: JSONObject.NULL)
        .put("onboardingCompleted", s.onboardingCompleted)
        .put("ttsVoiceLang", s.ttsVoiceLang)
        .put("textScale", s.textScale)
        .put("reduceMotion", s.reduceMotion)
        .put("statsWindowOpen", s.statsWindowOpen)
        .put("lastStudyDate", s.lastStudyDate ?: JSONObject.NULL)
        .put("streak", s.streak)

    private fun cardJson(c: Card): JSONObject = JSONObject()
        .put("id", c.id)
        .put("deckId", c.deckId)
        .put("word", c.word)
        .put("ipa", c.ipa)
        .put("pos", c.pos ?: JSONObject.NULL)
        .put("meaningZh", c.meaningZh)
        .put("exampleEn", c.exampleEn ?: JSONObject.NULL)
        .put("exampleZh", c.exampleZh ?: JSONObject.NULL)
        .put("ttsLang", c.ttsLang)
        .put("tags", JSONArray().apply { c.tags.forEach { put(it) } })
        .put("state", c.state.name)
        .put("stepIndex", c.stepIndex)
        .put("ef", c.ef)
        .put("intervalDays", c.intervalDays)
        .put("dueEpochMs", c.dueEpochMs)
        .put("reps", c.reps)
        .put("lapses", c.lapses)
        .put("againCount", c.againCount)
        .put("goodStreak", c.goodStreak)
        .put("inMistakeBook", c.inMistakeBook)
        .put("introducedAtEpochMs", c.introducedAtEpochMs ?: JSONObject.NULL)
        .put("lastReviewedAtEpochMs", c.lastReviewedAtEpochMs ?: JSONObject.NULL)
        .put("createdAtEpochMs", c.createdAtEpochMs)

    const val FORMAT_ID = "wordspace-progress"
    const val FORMAT_VERSION = 1
}
