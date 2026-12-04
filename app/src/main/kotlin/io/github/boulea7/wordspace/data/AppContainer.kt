package io.github.boulea7.wordspace.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import io.github.boulea7.wordspace.core.BundledDecks
import io.github.boulea7.wordspace.core.Clock
import io.github.boulea7.wordspace.core.JsonStore
import io.github.boulea7.wordspace.core.RecoveryStatus
import io.github.boulea7.wordspace.core.StudyCalendar
import io.github.boulea7.wordspace.core.StudyEngine
import io.github.boulea7.wordspace.core.SystemClock
import io.github.boulea7.wordspace.core.UnsupportedSchemaException
import io.github.boulea7.wordspace.core.WordSpaceData
import io.github.boulea7.wordspace.export.ExportService
import io.github.boulea7.wordspace.import.ImportService
import io.github.boulea7.wordspace.speech.SpeechPlayer
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * 应用级容器（SPEC 16.1 单一仓库/单例）：持有文件存储、内置词库种子、调度引擎、
 * 学习日日历与系统 TTS。由 `WordSpaceApplication` 创建一次，[io.github.boulea7.wordspace.state.StudyController.shared]
 * 与主窗口 / 统计第二窗口共享同一实例。
 *
 * 线程模型（SPEC 10.8 / 16.2，持久化竞态修复）：
 * - 加载 / 种子解析 / 落盘 / 清空重建全部经过同一个单线程 [saveQueue]（`wordspace-io`），
 *   同一时刻只有一个写者触碰 wordspace.json/.bak/.tmp；[JsonStore.save] 的
 *   `@Synchronized` 是兜底锁；
 * - 评级保存走 300ms 合并（[SerializedSaveQueue.requestSave]，只保留最新快照）；
 * - 会话结束 / 导入完成 / 设置变更 / Application `onStop` / Activity `onDestroy` /
 *   重置走 [saveNow]：向 IO 线程提交最新快照并用 Future 带超时等待，调用线程不直接写文件；
 * - SPEC 10.9：读到更高 schemaVersion 时 [unsupportedVersion] 非 null，队列进入只读
 *   模式，所有保存 no-op，且不种子、不覆盖高版本主文件。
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
    /** SAF 导出写盘专用服务（CSV / 进度 JSON 写入用户选定 Uri）。 */
    val exportService: ExportService = ExportService(appContext)

    private val dataDir: File = File(appContext.filesDir, DATA_DIR_NAME)
    val store: JsonStore = JsonStore(File(dataDir, FILE_NAME), clock)

    /** 单线程 IO 串行队列：文件加载 / 种子 / 落盘合并 / 清空重建全部在此串行。 */
    private val saveQueue = SerializedSaveQueue(
        persist = { snapshot ->
            try {
                store.save(snapshot)
            } catch (_: Throwable) {
                // 写失败不崩溃：内存继续可用，控制器状态条提示 error_storage_write。
            }
        },
    )

    /** 加载/重建完成后回主线程回调（控制器在主线程写 Compose 状态）。 */
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 最近一次加载的恢复状态码（`error_data_restored` / `error_data_reset` / null）。 */
    @Volatile
    var recoveryMessage: String? = null
        private set

    /** 最近一次加载的 [RecoveryStatus]（透传给控制器/UI）。 */
    @Volatile
    var recoveryStatus: RecoveryStatus = RecoveryStatus.EMPTY
        private set

    /**
     * SPEC 10.9：主文件 schemaVersion 高于当前实现时的版本号；非 null 表示
     * 只读错误态（error_unknown），此时不种子、不落盘、不清空。
     */
    @Volatile
    var unsupportedVersion: Int? = null
        private set

    /**
     * 后台加载：读 `filesDir/wordspace/wordspace.json`（含备份/损坏恢复），
     * 首次运行或内置词库缺失时从 `assets/decks/index.json` + TSV 种子化；
     * 内置词库按稳定 id upsert 内容但保留已有卡片的 SRS 进度（SPEC 10.4）。
     * 完成后在主线程回调 [onLoaded]。
     */
    fun loadAsync(onLoaded: (WordSpaceData) -> Unit) {
        // 关闭队列首载门禁：加载 IO 任务（读真实库 + 种子落盘）完成前到达的
        // flush/requestSave（如冷启动加载窗口内点语言钮、立刻按 Home 触发 onStop）
        // 一律丢弃，防止占位空快照排在加载任务之后覆盖真实主文件（评审 core#1）。
        saveQueue.beginInitialLoad()
        saveQueue.runIo {
            val data = loadAndSeedOnIo()
            saveQueue.markInitialLoadCompleted()
            mainHandler.post { onLoaded(data) }
        }
    }

    /** 加载流程的 IO 线程体：恢复/版本判定 → 种子合并（种子落盘直接走 store）。 */
    private fun loadAndSeedOnIo(): WordSpaceData {
        val data = try {
            store.load()
        } catch (e: UnsupportedSchemaException) {
            // SPEC 10.9：新版本回装——不构造空库、不 seed、不 save、不触碰主文件；
            // 透传 foundVersion 给控制器的 error_unknown 只读错误态。
            recoveryStatus = RecoveryStatus.UNKNOWN_VERSION
            recoveryMessage = null
            unsupportedVersion = e.foundVersion
            saveQueue.readOnly = true
            return WordSpaceData()
        } catch (_: Throwable) {
            WordSpaceData()
        }
        recoveryStatus = store.recoveryStatus
        recoveryMessage = store.recoveryMessage
        unsupportedVersion = null
        saveQueue.readOnly = false
        return seedBundledIfNeeded(data)
    }

    /** 异步合并保存（评级 / 高频状态变更后调用）；300ms 窗口内只写最新快照。 */
    fun saveAsync(data: WordSpaceData) {
        saveQueue.requestSave(data)
    }

    /**
     * 强制同步落盘（Application onStop / Activity onDestroy / 会话结束 / 导入完成 /
     * 设置变更）：取消合并等待，向单线程 IO 提交 [data] 并带超时等待完成；
     * 不在调用线程直接执行 `store.save`。返回是否在超时内完成。
     */
    fun saveNow(data: WordSpaceData): Boolean = saveQueue.flush(data)

    /**
     * 清空全部数据（设置页「清空全部数据」）：删主文件与备份后重新种子化内置词库，
     * 返回全新的首启数据（onboardingCompleted=false）。
     *
     * 「删主文件/bak/tmp → 种子 → save」整体作为单个 IO 任务在 [saveQueue] 上执行，
     * 与所有落盘串行；完成后回主线程回调 [onComplete]，由控制器整体替换 data。
     * UNKNOWN_VERSION 只读态下拒绝执行（避免删除/覆盖高版本数据）。
     */
    fun eraseAllAndReseedAsync(onComplete: (WordSpaceData) -> Unit) {
        if (unsupportedVersion != null) {
            // SPEC 10.9 只读态：绝不删除/覆盖高版本数据；控制器侧也已拦截入口。
            return
        }
        // 丢弃可能挂起的合并写，防止旧快照在删除/重建之后回写。
        saveQueue.cancelPending()
        saveQueue.runIo {
            val seeded = eraseAllAndReseedOnIo()
            mainHandler.post { onComplete(seeded) }
        }
    }

    private fun eraseAllAndReseedOnIo(): WordSpaceData {
        listOf(store.file, store.backupFile, File(dataDir, "$FILE_NAME.tmp")).forEach { f ->
            try {
                if (f.exists()) f.delete()
            } catch (_: Throwable) {
                // ignore
            }
        }
        // 重建后恢复状态归零：新库正常加载，不再携带旧的损坏恢复提示。
        recoveryMessage = null
        recoveryStatus = RecoveryStatus.EMPTY
        return seedBundledIfNeeded(WordSpaceData())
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
        try {
            exportService.shutdown()
        } catch (_: Throwable) {
            // ignore
        }
        saveQueue.shutdown()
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
        // 本方法只在 wordspace-io 线程（load/erase 的 IO 任务）内调用，直接走
        // JsonStore.save（@Synchronized 兜底）；不能经 saveQueue.flush 自等待同一单线程。
        if (data.decks.isEmpty() || addedDeck || addedCard) {
            try {
                store.save(merged)
            } catch (_: Throwable) {
                // 种子落盘失败不阻断启动：下次加载仍会尝试种子/恢复。
            }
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
