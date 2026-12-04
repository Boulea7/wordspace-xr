package io.github.boulea7.wordspace.core

import org.json.JSONArray
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.EnumMap
import java.util.Locale

/**
 * 词表解析（SPEC 第 11 节）：CSV / TSV / 分号分隔 / Anki 纯文本。
 *
 * 纯 Kotlin 自研解析，不引入第三方 CSV 库：
 * - 编码：BOM（UTF-8/UTF-16）→ 严格 UTF-8 解码 → 失败回退 GBK；
 * - 分隔符：Tab / 逗号 / 分号 / 竖线，按引号外计数的一致性得分自动检测，扩展名先验与手动覆盖优先；
 * - RFC4180 子集：双引号包裹、`""` 转义、引号内换行、`\r\n`；
 * - 表头别名自动映射（中英），无表头按列数位置映射；
 * - Anki `#separator:` / `#html:` / `#tags column:` 指令、`#` 注释行跳过、HTML 剥离。
 */
object DeckParser {

    /** 解析字节内容（Android 层从 SAF Uri 读到字节后调用）。 */
    fun parseBytes(bytes: ByteArray, options: ParseOptions = ParseOptions()): ParseResult {
        val decoded = decodeBytes(bytes, options.encoding)
        return parseText(decoded.text, options.copy(encoding = decoded.charsetName))
    }

    /** 解析已解码文本（assets/decks 目录下的 TSV 内容直接走这里）。 */
    fun parseText(text: String, options: ParseOptions = ParseOptions()): ParseResult {
        val warnings = mutableListOf<String>()

        // 1) 先扫描 Anki 指令行（只看行首，指令永远不在引号字段内）。
        val directives = scanDirectives(text)
        val isAnki = options.fileName?.lowercase(Locale.ROOT)?.endsWith(".txt") == true &&
            (directives.isNotEmpty() || looksLikeAnkiPlainText(text)) ||
            directives.containsKey("separator") || directives.containsKey("html") ||
            directives.containsKey("tags column")

        // 2) 确定分隔符：手动覆盖 > Anki 指令 > 自动检测（含扩展名先验）。
        val delimiter = options.delimiter
            ?: directives["separator"]?.let { separatorChar(it) }
            ?: detectDelimiter(text, options.fileName, warnings)

        // 3) 全量 RFC 风格记录解析（支持引号内换行）。
        val rawRecords = parseDelimited(text, delimiter)

        // 4) 过滤整行空白 / `#` 注释与指令记录。
        data class KeptRecord(val raw: RawRecord, val comment: Boolean)
        val dataRecords = mutableListOf<RawRecord>()
        var skipped = 0
        for (record in rawRecords) {
            val joined = record.fields.joinToString("")
            if (joined.isBlank()) {
                skipped += 1
                continue
            }
            val first = record.fields.firstOrNull()?.trimStart().orEmpty()
            if (first.startsWith("#")) {
                skipped += 1
                continue
            }
            dataRecords.add(record)
        }

        if (dataRecords.isEmpty()) {
            return ParseResult(
                rows = emptyList(), warnings = warnings, skipped = skipped,
                format = if (isAnki) DeckFormat.ANKI_TEXT else DeckFormat.UNKNOWN,
                delimiter = delimiter, encoding = options.encoding ?: "UTF-8",
                hasHeader = false, mapping = ColumnMapping(), directives = directives,
                totalRecords = rawRecords.size,
            )
        }

        // 5) 表头检测与列映射。
        val firstRecord = dataRecords.first()
        val headerDetected = options.hasHeader ?: detectHeader(firstRecord.fields)
        val mapping = if (headerDetected) {
            buildHeaderMapping(firstRecord.fields, warnings)
        } else {
            buildPositionalMapping(firstRecord.fields.size, directives, warnings)
        }

        // 表头是列描述，不是数据行：检测到表头时从行映射中剔除首条记录。
        val rowRecords = if (headerDetected) dataRecords.drop(1) else dataRecords

        val htmlEnabled = options.ankiHtml
            ?: directives["html"]?.equals("true", ignoreCase = true)
            ?: false

        // 6) 逐行映射 + 校验。
        val rows = rowRecords.mapIndexed { index, record ->
            mapRow(
                record = record,
                recordIndex = index,
                mapping = mapping,
                htmlEnabled = htmlEnabled,
                tagsColumn = directives["tags column"]?.toIntOrNull(),
            )
        }

        val format = when {
            isAnki -> DeckFormat.ANKI_TEXT
            delimiter == '\t' -> DeckFormat.TSV
            delimiter == ',' -> DeckFormat.CSV
            else -> DeckFormat.CSV
        }

        return ParseResult(
            rows = rows,
            warnings = warnings,
            skipped = skipped,
            format = format,
            delimiter = delimiter,
            encoding = options.encoding ?: "UTF-8",
            hasHeader = headerDetected,
            mapping = mapping,
            directives = directives,
            totalRecords = rawRecords.size,
        )
    }

    // ------------------------------------------------------------------
    // 编码检测
    // ------------------------------------------------------------------

    data class DecodedText(val text: String, val charsetName: String)

    fun decodeBytes(bytes: ByteArray, forcedCharset: String?): DecodedText {
        // BOM 优先。
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return DecodedText(String(bytes, 3, bytes.size - 3, Charsets.UTF_8), "UTF-8")
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return DecodedText(String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE), "UTF-16LE")
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return DecodedText(String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE), "UTF-16BE")
        }
        if (forcedCharset != null) {
            val cs = Charset.forName(forcedCharset)
            return DecodedText(String(bytes, cs), forcedCharset.uppercase(Locale.ROOT))
        }
        // 严格 UTF-8：遇到非法字节序列即失败。
        try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val decoded = decoder.decode(ByteBuffer.wrap(bytes))
            return DecodedText(decoded.toString(), "UTF-8")
        } catch (_: CharacterCodingException) {
            // GBK 回退（Android 内置 GBK；桌面 JDK 含 jdk.charsets）。
            return try {
                DecodedText(String(bytes, Charset.forName("GBK")), "GBK")
            } catch (_: Exception) {
                DecodedText(String(bytes, Charsets.UTF_8), "UTF-8")
            }
        }
    }

    // ------------------------------------------------------------------
    // 分隔符检测
    // ------------------------------------------------------------------

    private val candidateDelimiters = listOf('\t', ',', ';', '|')

    fun detectDelimiter(text: String, fileName: String?, warnings: MutableList<String>): Char {
        val sampleLines = text.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
            .take(20)
            .toList()

        val scores = candidateDelimiters.map { delim ->
            val counts = sampleLines.map { countOutsideQuotes(it, delim) }
            val total = counts.sum()
            if (total == 0) return@map delim to 0
            val positive = counts.filter { it > 0 }
            val modal = positive.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 0
            val allEqual = counts.isNotEmpty() && counts.all { it == counts.first() } && counts.first() > 0
            val score = total + (counts.minOrNull() ?: 0) * 20 +
                if (allEqual) 50 else (modal * 5)
            delim to score
        }.toMap()

        val extensionPrior = when (fileName?.lowercase(Locale.ROOT)?.substringAfterLast('.')) {
            "tsv" -> '\t'
            "csv" -> ','
            else -> null
        }

        val best = candidateDelimiters.maxByOrNull { d ->
            (scores[d] ?: 0) + if (d == extensionPrior) 3 else 0
        } ?: '\t'

        if ((scores[best] ?: 0) == 0) {
            // 没有任何候选符出现：扩展名先验或默认 Tab。
            return extensionPrior ?: '\t'
        }
        return best
    }

    /** 统计一行中引号外的分隔符数量（支持 `""` 转义）。 */
    internal fun countOutsideQuotes(line: String, delim: Char): Int {
        var count = 0
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        i += 2
                        continue
                    }
                    inQuotes = !inQuotes
                }
                c == delim && !inQuotes -> count += 1
            }
            i += 1
        }
        return count
    }

    // ------------------------------------------------------------------
    // RFC4180 子集记录解析
    // ------------------------------------------------------------------

    internal data class RawRecord(val fields: List<String>, val startLine: Int)

    internal fun parseDelimited(text: String, delim: Char): List<RawRecord> {
        val records = mutableListOf<RawRecord>()
        var fields = mutableListOf<String>()
        val buffer = StringBuilder()
        var inQuotes = false
        var recordStartLine = 1
        var currentLine = 1
        var i = 0

        fun finishRecord() {
            fields.add(buffer.toString())
            records.add(RawRecord(fields, recordStartLine))
            fields = mutableListOf()
            buffer.setLength(0)
        }

        while (i < text.length) {
            val c = text[i]
            when {
                c == '"' -> {
                    if (!inQuotes && buffer.isEmpty()) {
                        inQuotes = true
                    } else if (inQuotes) {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            buffer.append('"')
                            i += 1 // 跳过第二个引号（循环末尾再 +1）
                        } else {
                            inQuotes = false
                        }
                    } else {
                        buffer.append(c)
                    }
                }

                c == delim && !inQuotes -> {
                    fields.add(buffer.toString())
                    buffer.setLength(0)
                }

                c == '\n' && !inQuotes -> {
                    finishRecord()
                    currentLine += 1
                    recordStartLine = currentLine
                }

                c == '\r' && !inQuotes -> {
                    finishRecord()
                    currentLine += 1
                    if (i + 1 < text.length && text[i + 1] == '\n') i += 1
                    recordStartLine = currentLine
                }

                c == '\n' && inQuotes -> {
                    buffer.append('\n')
                    currentLine += 1
                }

                c == '\r' && inQuotes -> {
                    buffer.append('\r')
                    currentLine += 1
                    if (i + 1 < text.length && text[i + 1] == '\n') {
                        buffer.append('\n')
                        i += 1
                    }
                }

                else -> buffer.append(c)
            }
            i += 1
        }

        // 最后一条记录（无结尾换行）。
        if (buffer.isNotEmpty() || fields.isNotEmpty()) {
            fields.add(buffer.toString())
            records.add(RawRecord(fields, recordStartLine))
        }
        return records
    }

    // ------------------------------------------------------------------
    // Anki 指令
    // ------------------------------------------------------------------

    internal fun scanDirectives(text: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trimEnd('\r')
            val trimmed = line.trimStart()
            if (!trimmed.startsWith("#")) continue
            val body = trimmed.drop(1).trim()
            val colon = body.indexOf(':')
            if (colon <= 0) continue
            val key = body.substring(0, colon).trim().lowercase(Locale.ROOT)
            val value = body.substring(colon + 1).trim()
            // 只记录已知指令，避免把普通 `#` 注释误当指令。
            if (key == "separator" || key == "html" || key == "tags column" ||
                key == "columns" || key == "notetype" || key == "deck"
            ) {
                result[key] = value
            }
        }
        return result
    }

    private fun separatorChar(value: String): Char? = when (value.trim().lowercase(Locale.ROOT)) {
        "tab", "\\t" -> '\t'
        "comma", "," -> ','
        "semicolon", ";" -> ';'
        "pipe", "|" -> '|'
        "space" -> ' '
        else -> value.trim().firstOrNull()
    }

    /** 无指令时的 Anki 纯文本启发：Tab 分隔且首行字段数 2–6、无表头别名。 */
    private fun looksLikeAnkiPlainText(text: String): Boolean {
        val firstLines = text.lineSequence().map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
            .take(3).toList()
        if (firstLines.isEmpty()) return false
        return firstLines.all { line ->
            val fields = parseDelimited(line, '\t')
            val count = fields.singleOrNull()?.fields?.size ?: 0
            count in 2..6 && !detectHeader(fields.single().fields)
        }
    }

    // ------------------------------------------------------------------
    // 表头与列映射
    // ------------------------------------------------------------------

    private enum class Target { WORD, MEANING_ZH, IPA, POS, EXAMPLE_EN, EXAMPLE_ZH, TAGS }

    private val headerAliases: Map<String, Target> = buildMap {
        fun add(target: Target, aliases: List<String>) {
            aliases.forEach { put(normalizeHeader(it), target) }
        }
        add(Target.WORD, listOf(
            "word", "term", "front", "english", "spelling", "vocabulary",
            "单词", "英文", "词汇", "生词", "正面",
        ))
        add(Target.MEANING_ZH, listOf(
            "meaning", "definition", "back", "translation", "chinese", "meaning_zh",
            "释义", "中文", "意思", "词义", "翻译", "背面", "解释",
        ))
        add(Target.IPA, listOf(
            "ipa", "phonetic", "phonetics", "phonetic symbol",
            "音标", "国际音标", "发音",
        ))
        add(Target.POS, listOf("pos", "part of speech", "词性", "词类"))
        add(Target.EXAMPLE_EN, listOf(
            "example", "sentence", "example_en",
            "例句", "英文例句", "示例",
        ))
        add(Target.EXAMPLE_ZH, listOf(
            "example_translation", "example_zh", "sentence_translation",
            "例句翻译", "例句中文", "例句译文",
        ))
        add(Target.TAGS, listOf("tags", "tag", "标签"))
    }

    internal fun normalizeHeader(raw: String): String =
        raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[（(].*?[）)]"), " ")
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun aliasTarget(cell: String): Target? = headerAliases[normalizeHeader(cell)]

    /** SPEC 11.4：首行每个非空单元格都命中别名才判定为表头。 */
    internal fun detectHeader(cells: List<String>): Boolean {
        val nonBlank = cells.map { it.trim() }.filter { it.isNotEmpty() }
        if (nonBlank.isEmpty()) return false
        val mapped = nonBlank.map { aliasTarget(it) }
        return mapped.all { it != null } && mapped.any { it == Target.WORD || it == Target.MEANING_ZH }
    }

    private fun buildHeaderMapping(cells: List<String>, warnings: MutableList<String>): ColumnMapping {
        val indices = EnumMap<Target, Int>(Target::class.java)
        cells.forEachIndexed { index, cell ->
            val target = aliasTarget(cell) ?: return@forEachIndexed
            if (indices.containsKey(target)) {
                warnings.add("表头列「${cell.trim()}」与另一列映射到同一字段，已保留先出现的列。")
                return@forEachIndexed
            }
            indices[target] = index
        }
        return ColumnMapping(
            word = indices[Target.WORD] ?: 0,
            meaningZh = indices[Target.MEANING_ZH] ?: 1,
            ipa = indices[Target.IPA] ?: -1,
            pos = indices[Target.POS] ?: -1,
            exampleEn = indices[Target.EXAMPLE_EN] ?: -1,
            exampleZh = indices[Target.EXAMPLE_ZH] ?: -1,
            tags = indices[Target.TAGS] ?: -1,
        ).also { mapping ->
            if (mapping.word < 0 || mapping.meaningZh < 0) {
                warnings.add("表头缺少单词或释义列，已按位置补充默认映射，请在预览中确认。")
            }
            val unknown = cells.mapIndexedNotNull { i, c ->
                if (c.isBlank()) null else if (aliasTarget(c) == null) "第 ${i + 1} 列「${c.trim()}」" else null
            }
            if (unknown.isNotEmpty()) {
                warnings.add("无法识别的表头列已忽略：${unknown.joinToString("、")}。")
            }
        }
    }

    /** SPEC 11.4 无表头位置默认；Anki tags column 指令占用的列不参与内容位置映射。 */
    private fun buildPositionalMapping(
        columnCount: Int,
        directives: Map<String, String>,
        warnings: MutableList<String>,
    ): ColumnMapping {
        val tagsColumn1Based = directives["tags column"]?.toIntOrNull()
        val tagsIndex = tagsColumn1Based?.minus(1)?.takeIf { it in 0 until columnCount } ?: -1

        // 内容列按位置取，跳过 tags 列。
        val contentIndices = (0 until columnCount).filter { it != tagsIndex }
        fun col(position: Int): Int = contentIndices.getOrNull(position) ?: -1

        val mapping = when {
            columnCount <= 2 -> ColumnMapping(word = col(0), meaningZh = col(1), tags = tagsIndex)
            columnCount == 3 -> ColumnMapping(
                word = col(0), ipa = col(1), meaningZh = col(2), tags = tagsIndex,
            )
            else -> ColumnMapping(
                word = col(0), ipa = col(1), meaningZh = col(2), exampleEn = col(3), tags = tagsIndex,
            )
        }
        if (columnCount > 4) {
            warnings.add("共有 $columnCount 列，默认仅映射前 4 个内容列，其余列已忽略，可在预览中调整。")
        }
        if (tagsIndex >= 0) {
            warnings.add("已按 Anki 指令将第 ${tagsIndex + 1} 列作为标签列（按空格拆分）。")
        }
        return mapping
    }

    // ------------------------------------------------------------------
    // 行映射与校验
    // ------------------------------------------------------------------

    private fun mapRow(
        record: RawRecord,
        recordIndex: Int,
        mapping: ColumnMapping,
        htmlEnabled: Boolean,
        tagsColumn: Int?,
    ): ParsedRow {
        val fields = record.fields
        fun cell(index: Int): String {
            if (index < 0 || index >= fields.size) return ""
            val raw = fields[index]
            return if (htmlEnabled) stripHtml(raw) else raw.trim()
        }

        val word = cell(mapping.word).trim()
        val meaning = cell(mapping.meaningZh).trim()
        // IPA 码点规范化：把西里尔/遗留形似字母（ә U+04D9→ə U+0259、
        // є U+0454→ɛ U+025B 等）替换为正确 IPA。此处是所有解析路径
        // （内置 TSV / CSV / Anki / SAF 导入）的唯一行映射收口，源文件保持不变。
        val ipa = IpaNormalizer.normalize(cell(mapping.ipa).trim())
        val pos = cell(mapping.pos).trim()
        val exampleEn = cell(mapping.exampleEn).trim()
        val exampleZh = cell(mapping.exampleZh).trim()

        val tagsIndex = tagsColumn?.minus(1)?.takeIf { it in fields.indices } ?: mapping.tags
        val tags = if (tagsIndex >= 0) {
            cell(tagsIndex).split(Regex("\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        } else emptyList()

        val invalidReason = when {
            word.isEmpty() -> "NO_WORD"
            meaning.isEmpty() -> "NO_MEANING"
            else -> null
        }

        return ParsedRow(
            recordIndex = recordIndex,
            startLine = record.startLine,
            fields = fields,
            word = word,
            meaningZh = meaning,
            ipa = ipa,
            pos = pos,
            exampleEn = exampleEn,
            exampleZh = exampleZh,
            tags = tags,
            valid = invalidReason == null,
            invalidReason = invalidReason,
        )
    }

    /** HTML 剥离（SPEC 11.5）：去标签、反转义常见实体、丢弃 `[sound:...]` 媒体标记。 */
    fun stripHtml(input: String): String {
        var s = input
        s = s.replace(Regex("""\[sound:[^\]]*]""", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("""\[[a-z][a-z0-9]*:[^\]]*]""", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("""<[^>]+>"""), "")
        s = s.replace("&nbsp;", " ")
        s = s.replace("&lt;", "<")
        s = s.replace("&gt;", ">")
        s = s.replace("&quot;", "\"")
        s = s.replace("&#39;", "'")
        s = s.replace("&apos;", "'")
        s = Regex("""&#(\d+);""").replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        s = Regex("""&#x([0-9a-fA-F]+);""").replace(s) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
        }
        s = s.replace("&amp;", "&")
        return s.trim().replace(Regex("\\s+"), " ")
    }

    /**
     * 文件内重复去重（SPEC 11.6）：重复键 `normalizedWord` 保留第一条。
     * @return 去重后的有效行与重复条数（无效行不参与）。
     */
    fun dedupeWithinFile(rows: List<ParsedRow>): DedupeResult {
        val seen = HashSet<String>()
        val kept = mutableListOf<ParsedRow>()
        var duplicates = 0
        for (row in rows) {
            if (!row.valid) {
                kept.add(row)
                continue
            }
            val key = normalizedWord(row.word)
            if (!seen.add(key)) {
                duplicates += 1
            } else {
                kept.add(row)
            }
        }
        return DedupeResult(rows = kept, duplicateSkipped = duplicates)
    }

    /** 重复判定键：trim + 小写 ROOT + 空白折叠（SPEC 11.6）。 */
    fun normalizedWord(word: String): String =
        word.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
}

/** 列映射（列索引 0 基；-1 表示未映射）。 */
data class ColumnMapping(
    val word: Int = 0,
    val meaningZh: Int = 1,
    val ipa: Int = -1,
    val pos: Int = -1,
    val exampleEn: Int = -1,
    val exampleZh: Int = -1,
    val tags: Int = -1,
)

/** 解析选项；所有覆盖项为 null 时走自动检测。 */
data class ParseOptions(
    val fileName: String? = null,
    val delimiter: Char? = null,
    val encoding: String? = null,
    val hasHeader: Boolean? = null,
    val ankiHtml: Boolean? = null,
)

/** 单行解析结果（[valid]=false 时 [invalidReason] 为 `NO_WORD`/`NO_MEANING`）。 */
data class ParsedRow(
    val recordIndex: Int,
    val startLine: Int,
    val fields: List<String>,
    val word: String,
    val meaningZh: String,
    val ipa: String = "",
    val pos: String = "",
    val exampleEn: String = "",
    val exampleZh: String = "",
    val tags: List<String> = emptyList(),
    val valid: Boolean = true,
    val invalidReason: String? = null,
)

/**
 * 解析结果。任务契约的三元组为 [rows] / [warnings] / [skipped]；
 * 其余字段供导入预览屏展示检测到的格式、编码、分隔符与映射。
 */
data class ParseResult(
    val rows: List<ParsedRow>,
    val warnings: List<String>,
    val skipped: Int,
    val format: DeckFormat = DeckFormat.UNKNOWN,
    val delimiter: Char = '\t',
    val encoding: String = "UTF-8",
    val hasHeader: Boolean = false,
    val mapping: ColumnMapping = ColumnMapping(),
    val directives: Map<String, String> = emptyMap(),
    val totalRecords: Int = 0,
) {
    val validRows: List<ParsedRow> get() = rows.filter { it.valid }
    val invalidRows: List<ParsedRow> get() = rows.filter { !it.valid }
    val validCount: Int get() = validRows.size
    val invalidCount: Int get() = invalidRows.size
}

data class DedupeResult(val rows: List<ParsedRow>, val duplicateSkipped: Int)

/** assets/decks/index.json 的条目（仓库现有 TSV 内置词库清单）。 */
data class BundledIndexEntry(
    val id: String,
    val titleZh: String,
    val titleEn: String,
    val file: String,
    val count: Int,
    val source: String,
    /** 词库双语简介（引导选词卡 / 词库页展示）；缺省为空串。 */
    val descZh: String = "",
    val descEn: String = "",
)

/** 内置词库种子：Deck 元数据 + 带默认 SRS 字段的卡片。 */
data class BundledDeckSeed(
    val deck: Deck,
    val cards: List<Card>,
    val warnings: List<String>,
)

/**
 * 内置词库加载入口：Android 层读取 `assets/decks/index.json` 与各 `*.tsv` 文本后调用本对象。
 * 核心不碰 Android AssetManager / 文件系统，保证纯 JVM 可测。
 */
object BundledDecks {

    /** 解析 assets/decks/index.json（org.json）。 */
    fun parseIndex(indexJson: String): List<BundledIndexEntry> {
        val array = JSONArray(indexJson)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            BundledIndexEntry(
                id = o.getString("id"),
                titleZh = o.optString("title_zh", o.optString("titleZh", o.getString("id"))),
                titleEn = o.optString("title_en", o.optString("titleEn", o.getString("id"))),
                file = o.getString("file"),
                count = o.optInt("count", 0),
                source = o.optString("source", "bundled"),
                descZh = o.optString("desc_zh", o.optString("descZh", "")),
                descEn = o.optString("desc_en", o.optString("descEn", "")),
            )
        }
    }

    /**
     * 解析单个内置 TSV 内容并生成 Deck + Card 种子。
     * 卡片稳定 id 为 `<deckId>:<4 位序号>`（SPEC 10.5）；SRS 字段全部取默认值。
     */
    fun loadDeck(entry: BundledIndexEntry, tsvContent: String, nowMs: Long): BundledDeckSeed {
        val parsed = DeckParser.parseText(tsvContent, ParseOptions(fileName = entry.file))
        val deck = Deck(
            id = entry.id,
            nameZh = entry.titleZh,
            nameEn = entry.titleEn,
            descZh = entry.descZh,
            descEn = entry.descEn,
            source = DeckSource.BUNDLED,
            format = "tsv",
            license = entry.source,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs,
            cardCount = parsed.validCount,
        )
        val cards = parsed.validRows.mapIndexed { index, row ->
            Card(
                id = "${entry.id}:${(index + 1).toString().padStart(4, '0')}",
                deckId = entry.id,
                word = row.word,
                ipa = row.ipa,
                pos = row.pos.ifBlank { null },
                meaningZh = row.meaningZh,
                exampleEn = row.exampleEn.ifBlank { null },
                exampleZh = row.exampleZh.ifBlank { null },
                tags = row.tags,
                createdAtEpochMs = nowMs,
            )
        }
        return BundledDeckSeed(deck = deck, cards = cards, warnings = parsed.warnings)
    }

    /**
     * 批量加载：[contents] 键为 index 条目的 `file` 名（如 `cet4-core.tsv`），值为 TSV 文本。
     * 缺失文件的条目跳过并由调用方记录。
     */
    fun loadAll(
        indexJson: String,
        contents: Map<String, String>,
        nowMs: Long,
    ): List<BundledDeckSeed> =
        parseIndex(indexJson).mapNotNull { entry ->
            val content = contents[entry.file] ?: return@mapNotNull null
            loadDeck(entry, content, nowMs)
        }
}
