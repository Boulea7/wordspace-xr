package io.github.boulea7.wordspace.data

import android.content.Context
import io.github.boulea7.wordspace.core.BundledDecks
import io.github.boulea7.wordspace.core.Clock
import io.github.boulea7.wordspace.core.JsonStore
import io.github.boulea7.wordspace.core.StudyCalendar
import io.github.boulea7.wordspace.core.StudyEngine
import io.github.boulea7.wordspace.core.SystemClock
import io.github.boulea7.wordspace.core.UnsupportedSchemaException
import io.github.boulea7.wordspace.core.WordSpaceData
import io.github.boulea7.wordspace.import.ImportService
import io.github.boulea7.wordspace.speech.SpeechPlayer
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

/**
 * 应用级容器（SPEC 16.1 单一仓库/单例）：持有文件存储、内置词库种子、调度引擎、
 * 学习日日历与系统 TTS。由 `WordSpaceApplication` 创建一次，[io.github.boulea7.wordspace.state.StudyController.shared]
 * 与主窗口 / 统计第二窗口共享同一实例。
 *
 * 线程模型：
 * - 所有磁盘读写串行化到单线程 [ioExecutor]（[JsonStore] 自身保证单次原子写）；
 * - 评级后的保存请求按提交顺序排队，不会并发写同一文件；
 * - [saveNow] 供 Application `onStop` 强制落盘（调用方在主线程，写量在 MVP 数据规模下可控）。
 */
class AppContainer(
    private val appContext: Context,
    val clock: Clock = SystemClock,
) {
    val calendar: StudyCalendar = StudyCalendar()
    val engine: StudyEngine = StudyEngine(clock)
    val speech: SpeechPlayer = SpeechPlayer(appContext)
    /** SAF 导入读取/解析专用服务（自带单线程 Executor + 主线程 Handler）。 */
    val importService: ImportService = ImportService(appContext)

    private val dataDir: File = File(appContext.filesDir, DATA_DIR_NAME)
    val store: JsonStore = JsonStore(File(dataDir, FILE_NAME), clock)

    /** 单线程 IO：文件加载 / 种子解析 / 落盘全部在此串行。 */
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "wordspace-io").apply { isDaemon = true }
    }

    /** 最近一次加载的恢复状态码（`error_data_restored` / `error_data_reset` / null）。 */
    @Volatile
    var recoveryMessage: String? = null
        private set

    /**
     * 后台加载：读 `filesDir/wordspace/wordspace.json`（含备份/损坏恢复），
     * 首次运行或内置词库缺失时从 `assets/decks/index.json` + TSV 种子化；
     * 内置词库按稳定 id upsert 内容但保留已有卡片的 SRS 进度（SPEC 10.4）。
     * 完成后在 IO 线程回调 [onLoaded]（控制器直接写 Compose state 即可，快照状态线程安全）。
     */
    fun loadAsync(onLoaded: (WordSpaceData) -> Unit) {
        ioExecutor.execute {
            val data = try {
                store.load()
            } catch (e: UnsupportedSchemaException) {
                // 新版本回装：不覆盖写，以空库进入只读错误态（SPEC 10.9）。
                WordSpaceData()
            } catch (_: Throwable) {
                WordSpaceData()
            }
            recoveryMessage = store.recoveryMessage
            val seeded = seedBundledIfNeeded(data)
            onLoaded(seeded)
        }
    }

    /** 异步原子保存（评级 / 设置变更 / 导入后调用）；串行排队保证顺序。 */
    fun saveAsync(data: WordSpaceData) {
        val snapshot = data
        ioExecutor.execute {
            try {
                store.save(snapshot)
            } catch (_: Throwable) {
                // 写失败不崩溃：内存继续可用，控制器状态条提示 error_storage_write。
            }
        }
    }

    /** 强制同步落盘（Application onStop / 重置前）。 */
    fun saveNow(data: WordSpaceData) {
        try {
            store.save(data)
        } catch (_: Throwable) {
            // 忽略：下次启动走备份/恢复流程。
        }
    }

    /**
     * 清空全部数据（设置页「清空全部数据」）：删除主文件与备份后重新种子化内置词库，
     * 返回全新的首启数据（onboardingCompleted=false）。
     */
    fun eraseAllAndReseed(): WordSpaceData {
        listOf(store.file, store.backupFile, File(dataDir, "$FILE_NAME.tmp")).forEach { f ->
            try {
                if (f.exists()) f.delete()
            } catch (_: Throwable) {
                // ignore
            }
        }
        val fresh = WordSpaceData()
        val seeded = seedBundledIfNeeded(fresh)
        saveNow(seeded)
        return seeded
    }

    fun shutdown() {
        try {
            speech.shutdown()
        } catch (_: Throwable) {
            // ignore
        }
        try {
            importService.shutdown()
        } catch (_: Throwable) {
            // ignore
        }
        ioExecutor.shutdown()
    }

    // ------------------------------------------------------------------
    // 内置词库种子
    // ------------------------------------------------------------------

    private fun seedBundledIfNeeded(data: WordSpaceData): WordSpaceData {
        val indexJson = readAsset(INDEX_ASSET) ?: return data
        val entries = try {
            BundledDecks.parseIndex(indexJson)
        } catch (_: Throwable) {
            return data
        }
        val contents = entries.associate { entry ->
            entry.file to (readAsset("$DECKS_DIR/${entry.file}") ?: "")
        }
        val seeds = try {
            BundledDecks.loadAll(indexJson, contents, clock.nowMillis())
        } catch (_: Throwable) {
            emptyList()
        }
        if (seeds.isEmpty()) return data

        val mergedDecks = data.decks.toMutableList()
        val mergedCards = data.cards.toMutableList()
        val cardIndexById = mutableMapOf<String, Int>()
        mergedCards.forEachIndexed { index, card -> cardIndexById[card.id] = index }

        var addedDeck = false
        var addedCard = false

        for (seed in seeds) {
            val existingDeckIndex = mergedDecks.indexOfFirst { it.id == seed.deck.id }
            if (existingDeckIndex < 0) {
                mergedDecks.add(seed.deck)
                addedDeck = true
            } else {
                val old = mergedDecks[existingDeckIndex]
                mergedDecks[existingDeckIndex] = seed.deck.copy(
                    createdAtEpochMs = old.createdAtEpochMs.takeIf { it > 0L } ?: seed.deck.createdAtEpochMs,
                )
            }

            for (seedCard in seed.cards) {
                val existingIndex = cardIndexById[seedCard.id]
                if (existingIndex == null) {
                    mergedCards.add(seedCard)
                    cardIndexById[seedCard.id] = mergedCards.lastIndex
                    addedCard = true
                } else {
                    // 内容刷新，保留 SRS / 错词状态（SPEC 10.4 upsert 语义）。
                    val old = mergedCards[existingIndex]
                    mergedCards[existingIndex] = old.copy(
                        deckId = seedCard.deckId,
                        word = seedCard.word,
                        ipa = seedCard.ipa,
                        pos = seedCard.pos,
                        meaningZh = seedCard.meaningZh,
                        exampleEn = seedCard.exampleEn,
                        exampleZh = seedCard.exampleZh,
                        tags = seedCard.tags,
                    )
                }
            }
        }

        var settings = data.settings
        if (settings.activeDeckId == null && settings.activeDeckIds.isEmpty()) {
            val firstId = seeds.first().deck.id
            settings = settings.copy(activeDeckId = firstId, activeDeckIds = listOf(firstId))
        }

        val merged = data.copy(
            decks = mergedDecks.sortedBy { it.id },
            cards = mergedCards,
            settings = settings,
        )

        // 首次种子（库为空或有新内置库/卡）立即落盘，避免首启后立刻被杀丢失种子。
        if (data.decks.isEmpty() || addedDeck || addedCard) {
            saveNow(merged)
        }
        return merged
    }

    private fun readAsset(path: String): String? = try {
        appContext.assets.open(path).use { input ->
            input.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        }
    } catch (_: Throwable) {
        null
    }

    companion object {
        const val DATA_DIR_NAME = "wordspace"
        const val FILE_NAME = "wordspace.json"
        const val DECKS_DIR = "decks"
        const val INDEX_ASSET = "decks/index.json"

        /** 固定第二窗口 id（SPEC 5.2）。 */
        const val STATS_BOARD_WINDOW_ID = "wordspace_stats_board"
    }
}
