package io.github.boulea7.wordspace.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 存储层异常（写入失败等；调用方捕获后内存继续可用，SPEC 10.8）。 */
open class WordSpaceStorageException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** 数据文件 schemaVersion 高于当前实现（新版本回装）：不覆盖写，进入只读错误态（SPEC 10.9）。 */
class UnsupportedSchemaException(val foundVersion: Int, val currentVersion: Int) :
    WordSpaceStorageException("Unsupported schemaVersion $foundVersion (current $currentVersion)")

/** 启动加载后的恢复状态（今日页错误条 / 状态条据此提示）。 */
enum class RecoveryStatus {
    /** 主文件正常加载。 */
    LOADED_MAIN,
    /** 主文件不存在，从 .bak 加载并回写主文件。 */
    LOADED_FROM_BACKUP,
    /** 主文件损坏，.bak 有效：用备份恢复主文件（error_data_restored）。 */
    RESTORED_FROM_BACKUP,
    /** 主文件与备份均不可用：损坏主文件已隔离，以空库启动（error_data_reset）。 */
    RESET_FROM_CORRUPT,
    /** 主文件 schemaVersion 高于当前版本（error_unknown，只读）。 */
    UNKNOWN_VERSION,
    /** 首次安装、无任何文件：空库 + 内置种子。 */
    EMPTY,
}

/**
 * Schema 迁移框架（SPEC 10.9）。当前 CURRENT_SCHEMA=1，无迁移步骤；
 * 未来版本在此追加 [Migration]，加载时按 fromVersion 顺序执行并立即落盘。
 */
interface Migration {
    val fromVersion: Int
    val toVersion: Int
    fun apply(root: JSONObject)
}

object Migrations {
    val MIGRATIONS: List<Migration> = emptyList()

    fun migrate(root: JSONObject, fromVersion: Int): JSONObject {
        var version = fromVersion
        for (migration in MIGRATIONS.sortedBy { it.fromVersion }) {
            if (version == migration.fromVersion) {
                migration.apply(root)
                version = migration.toVersion
                root.put("schemaVersion", version)
            }
        }
        if (version > WordSpaceData.CURRENT_SCHEMA) {
            throw UnsupportedSchemaException(version, WordSpaceData.CURRENT_SCHEMA)
        }
        return root
    }
}

/**
 * 基于 org.json + 原子文件写的持久化（SPEC 第 10 节）。
 *
 * 文件布局（目录由 Android 层传入 `context.filesDir/wordspace/`）：
 * - 主文件 `wordspace.json`；
 * - 临时文件 `wordspace.json.tmp`（写 + flush + fsync 后原子 rename）；
 * - 备份 `wordspace.json.bak`（每次成功保存前复制上一版主文件）；
 * - 损坏隔离 `wordspace.corrupt-<epochMs>.json`。
 *
 * 本类不做 300ms 合并——那是 Android 仓库层单线程 IO 队列的职责；
 * [save] 自身加 `@Synchronized` 作为同一文件多写者的兜底锁。
 * 核心保证单次 [save] 的原子性与 [load] 的恢复语义，可在 JVM 单测中直接用临时目录验证。
 */
class JsonStore(
    val file: File,
    private val clock: Clock = SystemClock,
) {
    val backupFile: File get() = File(file.parentFile, file.name + ".bak")
    private val tmpFile: File get() = File(file.parentFile, file.name + ".tmp")

    /** 最近一次 [load] 的恢复状态。 */
    var recoveryStatus: RecoveryStatus = RecoveryStatus.EMPTY
        private set

    /** 恢复提示码（`error_data_restored` / `error_data_reset`），无则 null。 */
    var recoveryMessage: String? = null
        private set

    /**
     * 加载数据并执行 SPEC 10.8 的恢复流程。
     * @throws UnsupportedSchemaException 主文件版本高于当前（不触碰文件）。
     */
    fun load(): WordSpaceData {
        if (!file.exists()) {
            if (backupFile.exists()) {
                val restored = loadFromBackup(restoreMain = true)
                if (restored != null) {
                    recoveryStatus = RecoveryStatus.LOADED_FROM_BACKUP
                    return restored
                }
            }
            recoveryStatus = RecoveryStatus.EMPTY
            recoveryMessage = null
            return WordSpaceData()
        }

        val mainJson = readJsonObject(file)
        if (mainJson != null) {
            val version = mainJson.optInt("schemaVersion", WordSpaceData.CURRENT_SCHEMA)
            if (version > WordSpaceData.CURRENT_SCHEMA) {
                recoveryStatus = RecoveryStatus.UNKNOWN_VERSION
                throw UnsupportedSchemaException(version, WordSpaceData.CURRENT_SCHEMA)
            }
            try {
                val migrated = Migrations.migrate(mainJson, version)
                val data = JsonCodec.fromJson(migrated)
                recoveryStatus = RecoveryStatus.LOADED_MAIN
                recoveryMessage = null
                return data
            } catch (e: UnsupportedSchemaException) {
                throw e
            } catch (_: Exception) {
                // 主文件结构损坏：落到备份恢复。
            }
        }

        val fromBackup = loadFromBackup(restoreMain = true)
        if (fromBackup != null) {
            recoveryStatus = RecoveryStatus.RESTORED_FROM_BACKUP
            recoveryMessage = "error_data_restored"
            return fromBackup
        }

        // 主文件与备份都不可用：隔离损坏主文件，空库启动。
        quarantineCorruptMain()
        recoveryStatus = RecoveryStatus.RESET_FROM_CORRUPT
        recoveryMessage = "error_data_reset"
        return WordSpaceData()
    }

    private fun loadFromBackup(restoreMain: Boolean): WordSpaceData? {
        val bak = backupFile
        if (!bak.exists()) return null
        val json = readJsonObject(bak) ?: return null
        val version = json.optInt("schemaVersion", WordSpaceData.CURRENT_SCHEMA)
        if (version > WordSpaceData.CURRENT_SCHEMA) return null
        return try {
            val data = JsonCodec.fromJson(Migrations.migrate(json, version))
            if (restoreMain) {
                try {
                    bak.copyTo(file, overwrite = true)
                } catch (_: Exception) {
                    // 回写失败不影响本次使用备份数据。
                }
            }
            data
        } catch (_: Exception) {
            null
        }
    }

    private fun quarantineCorruptMain() {
        if (!file.exists()) return
        val quarantine = File(
            file.parentFile,
            "${file.nameWithoutExtension}.corrupt-${clock.nowMillis()}.json",
        )
        try {
            if (!file.renameTo(quarantine)) {
                Files.copy(file.toPath(), quarantine.toPath(), StandardCopyOption.REPLACE_EXISTING)
                file.delete()
            }
        } catch (_: Exception) {
            // 隔离失败也以空库启动，不崩溃。
        }
    }

    /**
     * 原子保存（SPEC 10.8 步骤 1–4）。日志超过 [WordSpaceData.MAX_REVIEW_LOGS] 时只保留最新部分。
     *
     * `@Synchronized` 是第二层兜底：正常路径下 AppContainer 的单线程 IO 队列已保证
     * 同一时刻只有一个写者；这里锁住整个 tmp 写 → .bak 复制 → rename 区间，
     * 即使未来有其它调用线程直接使用 JsonStore，也不会出现两个 save 交错写同一 tmp/inode。
     */
    @Synchronized
    fun save(data: WordSpaceData) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()

        val capped = if (data.reviewLogs.size > WordSpaceData.MAX_REVIEW_LOGS) {
            data.copy(reviewLogs = data.reviewLogs.takeLast(WordSpaceData.MAX_REVIEW_LOGS))
        } else {
            data
        }
        val stamped = capped.copy(updatedAtEpochMs = clock.nowMillis())
        val root = JsonCodec.toJson(stamped)

        // 1) 写 tmp 并 flush；fsync 为尽力而为（某些沙箱/文件系统会拒绝 fsync，
        //    但字节已 flush 到 OS，原子 rename 仍是提交点；真机 Android 上 sync 正常）。
        FileOutputStream(tmpFile).use { fos ->
            OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
                writer.flush()
            }
            try {
                fos.fd.sync()
            } catch (_: java.io.IOException) {
                // sync 失败不阻断落盘：rename 同目录原子替换保证不会出现半文件主库。
            }
        }

        // 2) 上一版主文件复制为 .bak（原子覆盖）。
        if (file.exists()) {
            try {
                file.copyTo(backupFile, overwrite = true)
            } catch (_: Exception) {
                // 备份失败不阻断本次落盘；tmp 仍可 rename。
            }
        }

        // 3) 原子 rename；失败退 ATOMIC_MOVE，再退复制。
        if (!tmpFile.renameTo(file)) {
            try {
                Files.move(
                    tmpFile.toPath(), file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: Exception) {
                try {
                    Files.copy(tmpFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    tmpFile.delete()
                } catch (e: Exception) {
                    throw WordSpaceStorageException("Failed to persist ${file.absolutePath}", e)
                }
            }
        }
    }

    private fun readJsonObject(f: File): JSONObject? = try {
        JSONObject(f.readText(StandardCharsets.UTF_8))
    } catch (_: Exception) {
        null
    }
}

/** org.json 编解码：领域模型 ↔ SPEC 10.2 顶层 JSON。 */
object JsonCodec {

    fun toJson(data: WordSpaceData): JSONObject = JSONObject()
        .put("schemaVersion", data.schemaVersion)
        .put("appVersion", data.appVersion)
        .put("updatedAtEpochMs", data.updatedAtEpochMs)
        .put("settings", settingsToJson(data.settings))
        .put("dailyCounters", countersToJson(data.dailyCounters))
        .put("decks", JSONArray().apply { data.decks.forEach { put(deckToJson(it)) } })
        .put("cards", JSONArray().apply { data.cards.forEach { put(cardToJson(it)) } })
        .put("reviewLogs", JSONArray().apply { data.reviewLogs.forEach { put(logToJson(it)) } })
        .put("sessions", JSONArray().apply { data.sessions.forEach { put(sessionToJson(it)) } })

    fun fromJson(root: JSONObject): WordSpaceData {
        val settings = settingsFromJson(root.optJSONObject("settings") ?: JSONObject())
        val counters = countersFromJson(root.optJSONObject("dailyCounters"))
        val decks = root.optJSONArray("decks")?.let { arr ->
            (0 until arr.length()).map { deckFromJson(arr.getJSONObject(it)) }
        } ?: emptyList()
        val cards = root.optJSONArray("cards")?.let { arr ->
            (0 until arr.length()).map { cardFromJson(arr.getJSONObject(it)) }
        } ?: emptyList()
        val logs = root.optJSONArray("reviewLogs")?.let { arr ->
            (0 until arr.length()).map { logFromJson(arr.getJSONObject(it)) }
        } ?: emptyList()
        val sessions = root.optJSONArray("sessions")?.let { arr ->
            (0 until arr.length()).map { sessionFromJson(arr.getJSONObject(it)) }
        } ?: emptyList()
        return WordSpaceData(
            schemaVersion = root.optInt("schemaVersion", WordSpaceData.CURRENT_SCHEMA),
            appVersion = root.optString("appVersion", WordSpaceData.APP_VERSION),
            updatedAtEpochMs = root.optLong("updatedAtEpochMs", 0L),
            settings = settings,
            dailyCounters = counters,
            decks = decks,
            cards = cards,
            reviewLogs = logs,
            sessions = sessions,
        )
    }

    // ---- Settings ----

    fun settingsToJson(s: Settings): JSONObject = JSONObject()
        // 任务契约短名（核心 API 主属性）
        .put("language", s.language)
        .put("dailyNew", s.dailyNew)
        .put("dailyReview", s.dailyReview)
        .put("autoSpeak", s.autoSpeak)
        .put("speechRate", s.speechRate)
        .put("reduceTransparency", s.reduceTransparency)
        .put("activeDeckIds", JSONArray(s.activeDeckIds))
        // SPEC 10.3 规范键（与短名保持同值，便于审计/未来迁移）
        .put("locale", s.locale)
        .put("dailyNewLimit", s.dailyNewLimit)
        .put("dailyReviewLimit", s.dailyReviewLimit)
        .put("autoTts", s.autoTts)
        .put("ttsRate", s.ttsRate)
        .put("onboardingCompleted", s.onboardingCompleted)
        .put("activeDeckId", s.activeDeckId ?: JSONObject.NULL)
        .put("ttsVoiceLang", s.ttsVoiceLang)
        .put("textScale", s.textScale)
        .put("reduceMotion", s.reduceMotion)
        .put("statsWindowOpen", s.statsWindowOpen)
        .put("lastStudyDate", s.lastStudyDate ?: JSONObject.NULL)
        .put("streak", s.streak)

    fun settingsFromJson(o: JSONObject): Settings {
        // 语言：优先 language 短码；否则从 locale（zh-CN/en-US）推导。
        val language = when {
            o.has("language") && !o.isNull("language") ->
                AppLanguage.fromCode(o.optString("language")).code
            o.has("locale") && !o.isNull("locale") ->
                AppLanguage.fromCode(o.optString("locale")).code
            else -> AppLanguage.ZH.code
        }
        val parsedActiveDeckIds = o.optJSONArray("activeDeckIds")?.toStringList()
            ?: o.optJSONArray("activeDeckIdsList")?.toStringList()
            ?: emptyList()
        val activeDeckId = o.nullableString("activeDeckId") ?: parsedActiveDeckIds.firstOrNull()
        // 只有 SPEC 单数 activeDeckId 时，派生单元素 activeDeckIds，保证队列过滤一致。
        val activeDeckIds = parsedActiveDeckIds.ifEmpty { listOfNotNull(activeDeckId) }
        return Settings(
            language = language,
            dailyNew = o.optInt("dailyNew", o.optInt("dailyNewLimit", Settings.DEFAULT_DAILY_NEW)),
            dailyReview = o.optInt("dailyReview", o.optInt("dailyReviewLimit", Settings.DEFAULT_DAILY_REVIEW)),
            autoSpeak = o.optBoolean("autoSpeak", o.optBoolean("autoTts", true)),
            speechRate = o.optDouble("speechRate", o.optDouble("ttsRate", 1.0)),
            reduceTransparency = o.optBoolean("reduceTransparency", false),
            activeDeckIds = activeDeckIds,
            onboardingCompleted = o.optBoolean("onboardingCompleted", false),
            activeDeckId = activeDeckId,
            ttsVoiceLang = o.optString("ttsVoiceLang", "en-US"),
            textScale = o.optDouble("textScale", 1.0),
            reduceMotion = o.optBoolean("reduceMotion", false),
            statsWindowOpen = o.optBoolean("statsWindowOpen", false),
            lastStudyDate = o.nullableString("lastStudyDate"),
            streak = o.optInt("streak", 0),
        )
    }

    // ---- DailyCounters ----

    fun countersToJson(counters: Map<String, DailyCount>): JSONObject {
        val root = JSONObject()
        counters.forEach { (day, count) ->
            root.put(day, JSONObject().put("new", count.new).put("review", count.review))
        }
        return root
    }

    fun countersFromJson(o: JSONObject?): Map<String, DailyCount> {
        if (o == null) return emptyMap()
        val result = linkedMapOf<String, DailyCount>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val day = keys.next()
            val c = o.optJSONObject(day) ?: continue
            result[day] = DailyCount(new = c.optInt("new", 0), review = c.optInt("review", 0))
        }
        return result
    }

    // ---- Deck ----

    fun deckToJson(d: Deck): JSONObject = JSONObject()
        .put("id", d.id)
        .put("nameZh", d.nameZh)
        .put("nameEn", d.nameEn)
        .put("descZh", d.descZh)
        .put("descEn", d.descEn)
        .put("source", d.source.name)
        .put("format", d.format ?: JSONObject.NULL)
        .put("license", d.license ?: JSONObject.NULL)
        .put("createdAtEpochMs", d.createdAtEpochMs)
        .put("updatedAtEpochMs", d.updatedAtEpochMs)
        .put("cardCount", d.cardCount)

    fun deckFromJson(o: JSONObject): Deck = Deck(
        id = o.getString("id"),
        nameZh = o.optString("nameZh", o.optString("name", "")),
        nameEn = o.optString("nameEn", o.optString("name", "")),
        descZh = o.optString("descZh", ""),
        descEn = o.optString("descEn", ""),
        source = DeckSource.valueOf(o.optString("source", DeckSource.BUNDLED.name)),
        format = o.nullableString("format"),
        license = o.nullableString("license"),
        createdAtEpochMs = o.optLong("createdAtEpochMs", 0L),
        updatedAtEpochMs = o.optLong("updatedAtEpochMs", 0L),
        cardCount = o.optInt("cardCount", 0),
    )

    // ---- Card ----

    fun cardToJson(c: Card): JSONObject = JSONObject()
        .put("id", c.id)
        .put("deckId", c.deckId)
        .put("word", c.word)
        .put("ipa", c.ipa)
        .put("pos", c.pos ?: JSONObject.NULL)
        .put("meaningZh", c.meaningZh)
        .put("exampleEn", c.exampleEn ?: JSONObject.NULL)
        .put("exampleZh", c.exampleZh ?: JSONObject.NULL)
        .put("ttsLang", c.ttsLang)
        .put("tags", JSONArray(c.tags))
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

    fun cardFromJson(o: JSONObject): Card = Card(
        id = o.getString("id"),
        deckId = o.getString("deckId"),
        word = o.getString("word"),
        ipa = o.optString("ipa", ""),
        pos = o.nullableString("pos"),
        meaningZh = o.getString("meaningZh"),
        exampleEn = o.nullableString("exampleEn"),
        exampleZh = o.nullableString("exampleZh"),
        ttsLang = o.optString("ttsLang", "en-US"),
        tags = o.optJSONArray("tags")?.toStringList() ?: emptyList(),
        state = CardState.valueOf(o.optString("state", CardState.NEW.name)),
        stepIndex = o.optInt("stepIndex", 0),
        ef = o.optDouble("ef", Card.DEFAULT_EF),
        intervalDays = o.optDouble("intervalDays", 0.0),
        dueEpochMs = o.optLong("dueEpochMs", 0L),
        reps = o.optInt("reps", 0),
        lapses = o.optInt("lapses", 0),
        againCount = o.optInt("againCount", 0),
        goodStreak = o.optInt("goodStreak", 0),
        inMistakeBook = o.optBoolean("inMistakeBook", false),
        introducedAtEpochMs = o.nullableLong("introducedAtEpochMs"),
        lastReviewedAtEpochMs = o.nullableLong("lastReviewedAtEpochMs"),
        createdAtEpochMs = o.optLong("createdAtEpochMs", 0L),
    )

    // ---- ReviewLog ----

    fun logToJson(l: ReviewLog): JSONObject = JSONObject()
        .put("id", l.id)
        .put("sessionId", l.sessionId)
        .put("cardId", l.cardId)
        .put("deckId", l.deckId)
        .put("gradedAtEpochMs", l.gradedAtEpochMs)
        .put("grade", l.grade.name)
        .put("q", l.q)
        .put("efBefore", l.efBefore)
        .put("efAfter", l.efAfter)
        .put("stateBefore", l.stateBefore.name)
        .put("stateAfter", l.stateAfter.name)
        .put("intervalBeforeMs", l.intervalBeforeMs)
        .put("intervalAfterMs", l.intervalAfterMs)
        .put("scheduledDueEpochMs", l.scheduledDueEpochMs)
        .put("mode", l.mode.name)

    fun logFromJson(o: JSONObject): ReviewLog = ReviewLog(
        id = o.getString("id"),
        sessionId = o.optString("sessionId", ""),
        cardId = o.getString("cardId"),
        deckId = o.optString("deckId", ""),
        gradedAtEpochMs = o.getLong("gradedAtEpochMs"),
        grade = Grade.valueOf(o.getString("grade")),
        q = o.optInt("q", Grade.valueOf(o.getString("grade")).q),
        efBefore = o.optDouble("efBefore", Card.DEFAULT_EF),
        efAfter = o.optDouble("efAfter", Card.DEFAULT_EF),
        stateBefore = CardState.valueOf(o.optString("stateBefore", CardState.NEW.name)),
        stateAfter = CardState.valueOf(o.optString("stateAfter", CardState.NEW.name)),
        intervalBeforeMs = o.optLong("intervalBeforeMs", 0L),
        intervalAfterMs = o.optLong("intervalAfterMs", 0L),
        scheduledDueEpochMs = o.optLong("scheduledDueEpochMs", 0L),
        mode = SessionMode.valueOf(o.optString("mode", SessionMode.TODAY.name)),
    )

    // ---- SessionRecord ----

    fun sessionToJson(s: SessionRecord): JSONObject = JSONObject()
        .put("id", s.id)
        .put("mode", s.mode.name)
        .put("startedAtEpochMs", s.startedAtEpochMs)
        .put("endedAtEpochMs", s.endedAtEpochMs ?: JSONObject.NULL)
        .put("gradedCount", s.gradedCount)
        .put("newIntroduced", s.newIntroduced)
        .put("againCount", s.againCount)
        .put("passCount", s.passCount)

    fun sessionFromJson(o: JSONObject): SessionRecord = SessionRecord(
        id = o.getString("id"),
        mode = SessionMode.valueOf(o.optString("mode", SessionMode.TODAY.name)),
        startedAtEpochMs = o.getLong("startedAtEpochMs"),
        endedAtEpochMs = o.nullableLong("endedAtEpochMs"),
        gradedCount = o.optInt("gradedCount", 0),
        newIntroduced = o.optInt("newIntroduced", 0),
        againCount = o.optInt("againCount", 0),
        passCount = o.optInt("passCount", 0),
    )

    // ---- helpers ----

    private fun JSONObject.nullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).ifEmpty { null } else null

    private fun JSONObject.nullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).map { optString(it) }.filter { it.isNotEmpty() }
}
