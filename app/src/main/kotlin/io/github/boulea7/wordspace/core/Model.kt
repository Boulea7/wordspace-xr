package io.github.boulea7.wordspace.core

/**
 * WordSpace 纯 Kotlin 核心领域模型。
 *
 * 本包不依赖 Android / Compose / PICO SDK，可在 JVM 单元测试中直接运行。
 * 字段命名与 docs/SPEC.md 第 10 节持久化契约对齐；JSON 键名由 [io.github.boulea7.wordspace.core.StoreKt]
 * （[JsonStore] 的编解码）负责，领域层只使用 Kotlin 属性名。
 */

/** 卡片调度状态（SPEC 10.5）。 */
enum class CardState {
    /** 从未学习的新卡。 */
    NEW,

    /** 新卡学习阶梯中（1m / 10m 步）。 */
    LEARNING,

    /** 已毕业进入长期间隔复习。 */
    REVIEW,

    /** 复习中被评 AGAIN 后的重学阶梯（step 从 0 开始）。 */
    RELEARNING,
}

/** 四评级按钮；[q] 是 SM-2 质量分（SPEC 9.1）。 */
enum class Grade(val q: Int) {
    AGAIN(2),
    HARD(3),
    GOOD(4),
    EASY(5);

    companion object {
        fun fromName(name: String?): Grade? =
            name?.let { n -> entries.firstOrNull { it.name == n } }
    }
}

/** 词库来源（SPEC 10.4）。 */
enum class DeckSource { BUNDLED, IMPORTED }

/** 学习会话模式（ReviewLog.mode / SessionRecord.mode）。 */
enum class SessionMode { TODAY, MISTAKES }

/** 导入文件格式（SPEC 11）。 */
enum class DeckFormat { CSV, TSV, ANKI_TEXT, UNKNOWN }

/** 应用语言（任务契约使用 zh/en；持久化同时保留 SPEC 的 locale 键）。 */
enum class AppLanguage(val code: String, val locale: String) {
    ZH("zh", "zh-CN"),
    EN("en", "en-US");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code?.lowercase() || it.locale == code } ?: ZH
    }
}

/**
 * 词库（SPEC 10.4）。
 *
 * @param id 内置 `bundled-*` / 实际资产 id（如 `cet4-core`）；导入为 `imp-<uuid 前 12 位>`。
 */
data class Deck(
    val id: String,
    val nameZh: String,
    val nameEn: String,
    val descZh: String = "",
    val descEn: String = "",
    val source: DeckSource = DeckSource.BUNDLED,
    val format: String? = null,
    val license: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
    val cardCount: Int = 0,
) {
    /** 按当前语言取词库名，缺省回退中文。 */
    fun displayName(language: AppLanguage): String =
        if (language == AppLanguage.EN && nameEn.isNotBlank()) nameEn else nameZh
}

/**
 * 卡片：内容字段 + SRS 状态一体（SPEC 10.5）。
 *
 * 内容字段在导入/种子化后不可被调度修改；调度只复制出新的 SRS 字段。
 */
data class Card(
    val id: String,
    val deckId: String,
    /** 正面主词，必填非空。 */
    val word: String,
    /** 音标（不含外层斜杠），内置词库必填。 */
    val ipa: String = "",
    /** 词性，如 `v.` / `n.`，可空。 */
    val pos: String? = null,
    /** 中文释义，必填非空。 */
    val meaningZh: String,
    val exampleEn: String? = null,
    val exampleZh: String? = null,
    val ttsLang: String = "en-US",
    val tags: List<String> = emptyList(),

    // ---- SRS 状态 ----
    val state: CardState = CardState.NEW,
    /** 学习步索引：0 = 1 分钟步，1 = 10 分钟步。 */
    val stepIndex: Int = 0,
    /** 难度系数 EF，初值 2.5，下限 1.3，保留两位小数。 */
    val ef: Double = DEFAULT_EF,
    /** 当前毕业间隔（天）；学习态为 0。 */
    val intervalDays: Double = 0.0,
    /** 下次到期时间（epoch ms）；NEW 卡为 0，不参与到期排序。 */
    val dueEpochMs: Long = 0L,
    /** 连续成功次数（AGAIN 归零）。 */
    val reps: Int = 0,
    /** REVIEW 态被 AGAIN（lapse）的累计次数。 */
    val lapses: Int = 0,

    // ---- 错词本状态机（SPEC 第 8 节） ----
    /** 自上次移出错词本以来累计的 AGAIN 次数。 */
    val againCount: Int = 0,
    /** 进入错词本后的连续通过次数。 */
    val goodStreak: Int = 0,
    val inMistakeBook: Boolean = false,

    // ---- 时间戳 ----
    val introducedAtEpochMs: Long? = null,
    val lastReviewedAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = 0L,
) {
    companion object {
        const val DEFAULT_EF = 2.5
        const val EF_MIN = 1.3
    }
}

/**
 * 复习日志，只追加（SPEC 10.6）。
 *
 * 间隔前后统一用毫秒，分钟步与天步可直接比较。
 */
data class ReviewLog(
    val id: String,
    val sessionId: String,
    val cardId: String,
    val deckId: String,
    val gradedAtEpochMs: Long,
    val grade: Grade,
    val q: Int,
    val efBefore: Double,
    val efAfter: Double,
    val stateBefore: CardState,
    val stateAfter: CardState,
    val intervalBeforeMs: Long,
    val intervalAfterMs: Long,
    val scheduledDueEpochMs: Long,
    val mode: SessionMode = SessionMode.TODAY,
)

/** 会话记录（SPEC 10.7）。 */
data class SessionRecord(
    val id: String,
    val mode: SessionMode,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null,
    val gradedCount: Int = 0,
    val newIntroduced: Int = 0,
    val againCount: Int = 0,
    val passCount: Int = 0,
)

/** 某一学习日（04:00 分界）的限额计数（SPEC 9.4）。 */
data class DailyCount(
    val new: Int = 0,
    val review: Int = 0,
)

/**
 * 应用设置（SPEC 10.3 + 任务契约字段名）。
 *
 * 任务口径的短名（[dailyNew]/[dailyReview]/[autoSpeak]/[speechRate]/[language]/[activeDeckIds]）
 * 是核心 API 的主属性；SPEC 的长名以只读别名提供，JSON 编解码同时兼容两套键。
 */
data class Settings(
    /** 语言短码 `zh` / `en`（任务契约）。 */
    val language: String = AppLanguage.ZH.code,
    /** 每日新词上限，默认 20（可选 10/20/30/50）。 */
    val dailyNew: Int = DEFAULT_DAILY_NEW,
    /** 每日复习上限，默认 200（可选 50/100/200/500）。 */
    val dailyReview: Int = DEFAULT_DAILY_REVIEW,
    /** 卡片出现时自动朗读单词。 */
    val autoSpeak: Boolean = true,
    /** TTS 语速倍率，可选 0.8 / 1.0 / 1.2。 */
    val speechRate: Double = 1.0,
    /** true 时所有玻璃面实底（无障碍降级）。 */
    val reduceTransparency: Boolean = false,
    /** 参与今日队列的词库 id 集合；空表示由 [activeDeckId] 或全部词库决定。 */
    val activeDeckIds: List<String> = emptyList(),

    // ---- SPEC 10.3 扩展字段 ----
    val onboardingCompleted: Boolean = false,
    /** 当前聚焦词库（SPEC 单数 activeDeckId）。 */
    val activeDeckId: String? = null,
    val ttsVoiceLang: String = "en-US",
    val textScale: Double = 1.0,
    val reduceMotion: Boolean = false,
    val statsWindowOpen: Boolean = false,
    val lastStudyDate: String? = null,
    val streak: Int = 0,
) {
    /** SPEC locale 键：`zh-CN` / `en-US`。 */
    val locale: String get() = AppLanguage.fromCode(language).locale

    /** SPEC 限额别名。 */
    val dailyNewLimit: Int get() = dailyNew
    val dailyReviewLimit: Int get() = dailyReview
    val autoTts: Boolean get() = autoSpeak
    val ttsRate: Double get() = speechRate

    /** 今日队列实际生效的词库集合：优先 [activeDeckIds]，其次 [activeDeckId]，空则全部。 */
    fun effectiveActiveDeckIds(): List<String> =
        activeDeckIds.ifEmpty { listOfNotNull(activeDeckId) }

    companion object {
        const val DEFAULT_DAILY_NEW = 20
        const val DEFAULT_DAILY_REVIEW = 200

        val DAILY_NEW_OPTIONS = listOf(10, 20, 30, 50)
        val DAILY_REVIEW_OPTIONS = listOf(50, 100, 200, 500)
        val SPEECH_RATE_OPTIONS = listOf(0.8, 1.0, 1.2)
        val TEXT_SCALE_OPTIONS = listOf(1.0, 1.15, 1.3)
    }
}

/** 持久化根对象（SPEC 10.2）。 */
data class WordSpaceData(
    val schemaVersion: Int = CURRENT_SCHEMA,
    val appVersion: String = APP_VERSION,
    val updatedAtEpochMs: Long = 0L,
    val settings: Settings = Settings(),
    val dailyCounters: Map<String, DailyCount> = emptyMap(),
    val decks: List<Deck> = emptyList(),
    val cards: List<Card> = emptyList(),
    val reviewLogs: List<ReviewLog> = emptyList(),
    val sessions: List<SessionRecord> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA = 1
        const val APP_VERSION = "1.0.0"
        /** ReviewLog 最多保留条数（任务要求 cap 20000）。 */
        const val MAX_REVIEW_LOGS = 20_000
    }
}
