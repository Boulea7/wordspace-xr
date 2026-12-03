package io.github.boulea7.wordspace.core

/**
 * 导入预览与提交的纯逻辑（SPEC 第 11 节 + 本任务契约）。
 *
 * Android 层（`import.ImportService`）负责 SAF Uri 读取、字节上限与后台线程；
 * 本对象只消费 [DeckParser] 的 [ParseResult] 与现有词键集合，产出预览统计、
 * 新词库 [Deck] 与带默认 SRS 字段的 [Card]，保证可在 JVM 单测中覆盖。
 *
 * 本任务的导入流程为「选文件 → 解析 → 预览（前 10 行 + 检测信息 + 计数）→
 * 确认新建词库（名称可编辑）→ 取消丢弃」：
 * - 文件内重复按 [DeckParser.dedupeWithinFile] 保留第一条；
 * - 无效行不导入；
 * - 「与已有词库重复」只作预览计数：确认后仍在**新词库**中生成独立卡片，
 *   不改动任何已有词库（新建目标库内重复为 0）。
 */
object ImportPlanner {

    /** 单文件字节上限（SPEC 11.1：5 MB）。 */
    const val MAX_FILE_BYTES = 5 * 1024 * 1024

    /** 数据行上限（任务契约：cap 20000 行；超出报 [ImportErrorKind.TOO_LARGE]）。 */
    const val MAX_DATA_ROWS = 20_000

    /** 预览展示的行数（任务契约：前 10 行）。 */
    const val PREVIEW_ROW_COUNT = 10

    /** 导入错误类别（Android 层映射为双语状态文案）。 */
    enum class ImportErrorKind { UNREADABLE, PERMISSION, TOO_LARGE, EMPTY }

    /** 预览统计（全部为可直接展示的整数）。 */
    data class Stats(
        /** 解析出的数据行总数（已剔除空行 / `#` 注释 / Anki 指令 / 表头）。 */
        val totalRows: Int,
        /** 字段校验通过的行数（含文件内重复行，去重前）。 */
        val validRows: Int,
        /** 缺单词或释义的无效行数。 */
        val invalidRows: Int,
        /** 被解析器跳过的记录数（空行 / 注释 / 指令行）。 */
        val skippedRecords: Int,
        /** 文件内归一化单词重复条数（仅保留第一条）。 */
        val withinFileDuplicates: Int,
        /** 与仓库现有卡片同归一化键的条数（信息性计数）。 */
        val existingDuplicates: Int,
        /** 最终可导入卡片数 = 有效行 − 文件内重复。 */
        val importableCount: Int,
    )

    /** 预览数据：检测元信息 + 统计 + 前 [PREVIEW_ROW_COUNT] 行样例 + 待提交行。 */
    data class Preview(
        val fileName: String,
        /** 由文件名推导的默认词库名（去扩展名），可能为空（调用方回退本地化默认名）。 */
        val suggestedName: String,
        val format: DeckFormat,
        val encoding: String,
        val delimiter: Char,
        val hasHeader: Boolean,
        val stats: Stats,
        /** 前 10 行（含无效行，UI 据此标记）。 */
        val samples: List<ParsedRow>,
        /** 去重 + 校验后真正要写入的行。 */
        val importable: List<ParsedRow>,
    )

    /** 从 SAF `OpenableColumns.DISPLAY_NAME`（可能含路径分隔）推导去扩展名的词库名。 */
    fun suggestedDeckName(displayName: String?): String {
        if (displayName.isNullOrBlank()) return ""
        val base = displayName.substringAfterLast('/').substringAfterLast('\\').trim()
        val dot = base.lastIndexOf('.')
        return if (dot > 0) base.substring(0, dot).trim() else base
    }

    /**
     * 由解析结果构建预览。调用方需先完成行数上限与零有效行检查
     * （[checkLimits] / [Preview.stats]）。
     *
     * @param existingWords 仓库现有全部卡片的 [DeckParser.normalizedWord] 集合。
     */
    fun analyze(fileName: String?, parse: ParseResult, existingWords: Set<String>): Preview {
        val dedup = DeckParser.dedupeWithinFile(parse.rows)
        val uniqueValid = dedup.rows.filter { it.valid }
        val existingDupes = uniqueValid.count { row ->
            DeckParser.normalizedWord(row.word) in existingWords
        }
        val stats = Stats(
            totalRows = parse.rows.size,
            validRows = parse.validCount,
            invalidRows = parse.invalidCount,
            skippedRecords = parse.skipped,
            withinFileDuplicates = dedup.duplicateSkipped,
            existingDuplicates = existingDupes,
            importableCount = uniqueValid.size,
        )
        return Preview(
            fileName = fileName?.takeIf { it.isNotBlank() } ?: "import",
            suggestedName = suggestedDeckName(fileName),
            format = parse.format,
            encoding = parse.encoding,
            delimiter = parse.delimiter,
            hasHeader = parse.hasHeader,
            stats = stats,
            samples = parse.rows.take(PREVIEW_ROW_COUNT),
            importable = uniqueValid,
        )
    }

    /** 行数上限检查：数据行超过 [MAX_DATA_ROWS] 抛 [ImportLimitException]。 */
    fun checkRowLimit(parse: ParseResult) {
        if (parse.rows.size > MAX_DATA_ROWS) {
            throw ImportLimitException(ImportErrorKind.TOO_LARGE)
        }
    }

    /** 零有效行检查：没有可导入卡片时抛 [ImportLimitException.EMPTY]。 */
    fun checkNonEmpty(preview: Preview) {
        if (preview.stats.importableCount <= 0) {
            throw ImportLimitException(ImportErrorKind.EMPTY)
        }
    }

    /** 构建导入词库元数据（id 由 Android 控制器生成，形如 `imp-<12 位 hex>`）。 */
    fun buildDeck(preview: Preview, deckName: String, deckId: String, nowMs: Long): Deck = Deck(
        id = deckId,
        nameZh = deckName,
        nameEn = deckName,
        descZh = "",
        descEn = "",
        source = DeckSource.IMPORTED,
        format = preview.format.name.lowercase(),
        license = null,
        createdAtEpochMs = nowMs,
        updatedAtEpochMs = nowMs,
        cardCount = preview.importable.size,
    )

    /**
     * 构建导入卡片：稳定 id `<deckId>:<4 位序号>`（与内置词库同一约定），
     * 内容字段来自映射后的行，SRS 字段全部取 NEW 默认值。
     */
    fun buildCards(preview: Preview, deckId: String, nowMs: Long): List<Card> =
        preview.importable.mapIndexed { index, row ->
            Card(
                id = "${deckId}:${(index + 1).toString().padStart(4, '0')}",
                deckId = deckId,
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
}

/** 导入流程的可预期错误（上限 / 空文件）；IO 与权限错误由 Android 层包装。 */
class ImportLimitException(val kind: ImportPlanner.ImportErrorKind) : Exception(kind.name)
