package io.github.boulea7.wordspace.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.charset.StandardCharsets

/** JsonStore：全量往返、原子写产物、.bak 恢复、双损坏隔离、未来版本拒绝、日志上限。 */
class StoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fixedNow = 1_733_300_000_000L
    private val fixedClock = object : Clock {
        override fun nowMillis(): Long = fixedNow
    }

    private fun newStore(): JsonStore {
        val dir = tempFolder.newFolder("wordspace")
        return JsonStore(File(dir, "wordspace.json"), fixedClock)
    }

    private fun sampleData(): WordSpaceData {
        val deck = Deck(
            id = "cet4-core", nameZh = "CET-4 核心词", nameEn = "CET-4 Core",
            descZh = "精选", descEn = "Selected", source = DeckSource.BUNDLED,
            format = "tsv", license = "ECDICT (MIT)",
            createdAtEpochMs = fixedNow - 1000, updatedAtEpochMs = fixedNow - 1000, cardCount = 2,
        )
        val card1 = Card(
            id = "cet4-core:0001", deckId = "cet4-core", word = "abandon", ipa = "əˈbændən",
            pos = "v.", meaningZh = "放弃；抛弃", exampleEn = "They abandon the car.",
            exampleZh = "他们弃车。", ttsLang = "en-US", tags = listOf("cet4", "core"),
            state = CardState.LEARNING, stepIndex = 1, ef = 2.36, intervalDays = 0.0,
            dueEpochMs = fixedNow + 600_000, reps = 1, lapses = 0,
            againCount = 1, goodStreak = 0, inMistakeBook = false,
            introducedAtEpochMs = fixedNow - 60_000, lastReviewedAtEpochMs = fixedNow - 60_000,
            createdAtEpochMs = fixedNow - 1000,
        )
        val card2 = Card(
            id = "cet4-core:0002", deckId = "cet4-core", word = "benefit", ipa = "ˈbenɪfɪt",
            pos = null, meaningZh = "益处", exampleEn = null, exampleZh = null,
            tags = emptyList(), state = CardState.REVIEW, stepIndex = 0, ef = 2.5,
            intervalDays = 3.0, dueEpochMs = fixedNow + 3 * TimeConstants.DAY_MS, reps = 2,
            lapses = 1, againCount = 2, goodStreak = 1, inMistakeBook = true,
            introducedAtEpochMs = fixedNow - 10L * TimeConstants.DAY_MS,
            lastReviewedAtEpochMs = fixedNow - TimeConstants.DAY_MS,
            createdAtEpochMs = fixedNow - 1000,
        )
        val log = ReviewLog(
            id = "log-1", sessionId = "sess-1", cardId = card1.id, deckId = deck.id,
            gradedAtEpochMs = fixedNow - 60_000, grade = Grade.GOOD, q = 4,
            efBefore = 2.5, efAfter = 2.5, stateBefore = CardState.NEW, stateAfter = CardState.LEARNING,
            intervalBeforeMs = 0L, intervalAfterMs = 600_000L,
            scheduledDueEpochMs = fixedNow + 600_000, mode = SessionMode.TODAY,
        )
        val session = SessionRecord(
            id = "sess-1", mode = SessionMode.TODAY, startedAtEpochMs = fixedNow - 120_000,
            endedAtEpochMs = fixedNow - 60_000, gradedCount = 1, newIntroduced = 1,
            againCount = 0, passCount = 1,
        )
        val settings = Settings(
            language = "en", dailyNew = 10, dailyReview = 100, autoSpeak = false,
            speechRate = 1.2, reduceTransparency = true,
            activeDeckIds = listOf("cet4-core"), onboardingCompleted = true,
            activeDeckId = "cet4-core", ttsVoiceLang = "en-US", textScale = 1.15,
            reduceMotion = true, statsWindowOpen = true, lastStudyDate = "2026-12-04", streak = 3,
        )
        return WordSpaceData(
            updatedAtEpochMs = 0L,
            settings = settings,
            dailyCounters = mapOf("2026-12-04" to DailyCount(new = 1, review = 1)),
            decks = listOf(deck),
            cards = listOf(card1, card2),
            reviewLogs = listOf(log),
            sessions = listOf(session),
        )
    }

    @Test
    fun saveAndLoadRoundTripsAllEntities() {
        val store = newStore()
        val data = sampleData()
        store.save(data)

        val loaded = store.load()
        assertEquals(RecoveryStatus.LOADED_MAIN, store.recoveryStatus)
        // save 会盖上 updatedAt 时间戳
        assertEquals(fixedNow, loaded.updatedAtEpochMs)
        assertEquals(data.settings, loaded.settings)
        assertEquals(data.dailyCounters, loaded.dailyCounters)
        assertEquals(data.decks, loaded.decks)
        assertEquals(data.cards, loaded.cards)
        assertEquals(data.reviewLogs, loaded.reviewLogs)
        assertEquals(data.sessions, loaded.sessions)

        // 文件产物：主文件存在、tmp 已 rename 走
        assertTrue(store.file.exists())
        assertFalse(File(store.file.parentFile, "wordspace.json.tmp").exists())
    }

    @Test
    fun settingsAcceptSpecLongKeysAndShortKeys() {
        val dir = tempFolder.newFolder("wordspace2")
        val file = File(dir, "wordspace.json")
        file.writeText(
            """
            {
              "schemaVersion": 1,
              "settings": {
                "locale": "en-US",
                "dailyNewLimit": 30,
                "dailyReviewLimit": 500,
                "autoTts": false,
                "ttsRate": 0.8,
                "reduceTransparency": true,
                "activeDeckId": "bundled-daily"
              },
              "decks": [], "cards": [], "reviewLogs": [], "sessions": {},
              "dailyCounters": {}
            }
            """.trimIndent(),
        )
        val store = JsonStore(file, fixedClock)
        val loaded = store.load()
        assertEquals("en", loaded.settings.language)
        assertEquals("en-US", loaded.settings.locale)
        assertEquals(30, loaded.settings.dailyNew)
        assertEquals(500, loaded.settings.dailyReview)
        assertFalse(loaded.settings.autoSpeak)
        assertEquals(0.8, loaded.settings.speechRate, 1e-9)
        assertTrue(loaded.settings.reduceTransparency)
        assertEquals(listOf("bundled-daily"), loaded.settings.activeDeckIds)
        assertEquals("bundled-daily", loaded.settings.activeDeckId)
    }

    @Test
    fun corruptedMainRecoversFromBackup() {
        val store = newStore()
        val dataV1 = WordSpaceData(cards = listOf(sampleData().cards.first()))
        store.save(dataV1)
        // 第二次保存产生 .bak（内容为 v1），主文件为 v2
        val dataV2 = dataV1.copy(cards = dataV1.cards + sampleData().cards.last())
        store.save(dataV2)
        assertTrue(store.backupFile.exists())

        // 损坏主文件
        store.file.writeText("{broken json !!!")
        val loaded = store.load()

        assertEquals(RecoveryStatus.RESTORED_FROM_BACKUP, store.recoveryStatus)
        assertEquals("error_data_restored", store.recoveryMessage)
        assertEquals("backup holds v1 with one card", 1, loaded.cards.size)
        // 备份已回写主文件，主文件可解析且含 v1 内容
        assertTrue(store.file.readText().contains("cet4-core:0001"))
        assertFalse(store.file.readText().contains("cet4-core:0002"))
    }

    @Test
    fun missingMainLoadsBackupAndMarksLoadedFromBackup() {
        val store = newStore()
        store.save(sampleData())
        assertTrue(store.backupFile.exists() == false) // 首次保存无旧主文件 → 无 bak
        // 再存一次以生成 bak
        store.save(sampleData().copy(updatedAtEpochMs = 1))
        assertTrue(store.backupFile.exists())
        assertTrue(store.file.delete())

        val loaded = store.load()
        assertEquals(RecoveryStatus.LOADED_FROM_BACKUP, store.recoveryStatus)
        assertEquals(2, loaded.cards.size)
        assertTrue("backup restored to main", store.file.exists())
    }

    @Test
    fun corruptMainAndBackupQuarantinesAndStartsEmpty() {
        val store = newStore()
        store.save(WordSpaceData(cards = listOf(sampleData().cards.first())))
        store.save(WordSpaceData(cards = listOf(sampleData().cards.last())))
        store.file.writeText("not json at all")
        store.backupFile.writeText("also not json")

        val loaded = store.load()
        assertEquals(RecoveryStatus.RESET_FROM_CORRUPT, store.recoveryStatus)
        assertEquals("error_data_reset", store.recoveryMessage)
        assertEquals(0, loaded.cards.size)

        val quarantined = store.file.parentFile.listFiles { f -> f.name.startsWith("wordspace.corrupt-") }
        assertNotNull(quarantined)
        assertTrue(quarantined!!.isNotEmpty())
    }

    @Test
    fun firstInstallReturnsEmptyData() {
        val store = newStore()
        val loaded = store.load()
        assertEquals(RecoveryStatus.EMPTY, store.recoveryStatus)
        assertEquals(0, loaded.cards.size)
        assertEquals(Settings(), loaded.settings)
    }

    @Test
    fun futureSchemaVersionThrowsAndDoesNotOverwrite() {
        val store = newStore()
        store.file.writeText("""{"schemaVersion": 99, "cards": []}""")
        val error = try {
            store.load()
            null
        } catch (e: UnsupportedSchemaException) {
            e
        }
        assertNotNull(error)
        assertEquals(99, error!!.foundVersion)
        assertEquals(RecoveryStatus.UNKNOWN_VERSION, store.recoveryStatus)
        // 不覆盖写
        assertTrue(store.file.readText().contains("99"))
    }

    @Test
    fun reviewLogsAreCappedToLast20000OnSave() {
        val store = newStore()
        val logs = (0 until 20_005).map { i ->
            ReviewLog(
                id = "log-$i", sessionId = "s", cardId = "c", deckId = "d",
                gradedAtEpochMs = fixedNow + i, grade = Grade.GOOD, q = 4,
                efBefore = 2.5, efAfter = 2.5, stateBefore = CardState.NEW,
                stateAfter = CardState.LEARNING, intervalBeforeMs = 0,
                intervalAfterMs = 60_000, scheduledDueEpochMs = fixedNow + i + 60_000,
            )
        }
        store.save(WordSpaceData(reviewLogs = logs))
        val loaded = store.load()
        assertEquals(WordSpaceData.MAX_REVIEW_LOGS, loaded.reviewLogs.size)
        assertEquals("log-5", loaded.reviewLogs.first().id)
        assertEquals("log-20004", loaded.reviewLogs.last().id)
    }

    @Test
    fun tmpFileIsNeverLeftAfterSuccessfulSave() {
        val store = newStore()
        repeat(3) { store.save(sampleData().copy(updatedAtEpochMs = it.toLong())) }
        val dir = store.file.parentFile
        assertNull(File(dir, "wordspace.json.tmp").takeIf { it.exists() })
        assertTrue(store.backupFile.exists())
    }

    /**
     * 评审 core#1 兜底：多线程并发直接调用 [JsonStore.save] 时，`@Synchronized`
     * 保证 tmp 写 → .bak 复制 → rename 区间不交错；主文件与备份始终是可解析 JSON。
     * 生产路径另有 AppContainer 单线程 IO 队列串行化。
     */
    @Test
    fun concurrentSavesNeverCorruptMainOrBackup() {
        val store = newStore()
        val threads = (1..8).map { threadIndex ->
            Thread {
                repeat(10) { i ->
                    store.save(sampleData().copy(updatedAtEpochMs = threadIndex * 1_000L + i))
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join(30_000L) }

        val mainJson = JSONObject(store.file.readText(StandardCharsets.UTF_8))
        assertEquals(WordSpaceData.CURRENT_SCHEMA, mainJson.optInt("schemaVersion"))
        assertFalse(
            "tmp must be renamed away",
            File(store.file.parentFile, "wordspace.json.tmp").exists(),
        )
        if (store.backupFile.exists()) {
            // 备份也必须是完整 JSON（并发交错曾可能把混合内容复制成 .bak）。
            JSONObject(store.backupFile.readText(StandardCharsets.UTF_8))
        }
    }
}
