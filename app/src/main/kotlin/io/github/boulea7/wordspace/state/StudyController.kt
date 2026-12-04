package io.github.boulea7.wordspace.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import android.net.Uri
import io.github.boulea7.wordspace.core.AppLanguage
import io.github.boulea7.wordspace.core.Card
import io.github.boulea7.wordspace.core.CardState
import io.github.boulea7.wordspace.core.Clock
import io.github.boulea7.wordspace.core.DailyCount
import io.github.boulea7.wordspace.core.DailyCounters
import io.github.boulea7.wordspace.core.DataExport
import io.github.boulea7.wordspace.core.Deck
import io.github.boulea7.wordspace.core.DeckParser
import io.github.boulea7.wordspace.core.Grade
import io.github.boulea7.wordspace.core.ImportPlanner
import io.github.boulea7.wordspace.core.Mistakes
import io.github.boulea7.wordspace.core.ParseOptions
import io.github.boulea7.wordspace.core.QueueBuilder
import io.github.boulea7.wordspace.core.ReviewLog
import io.github.boulea7.wordspace.core.SessionMode
import io.github.boulea7.wordspace.core.SessionReadyQueue
import io.github.boulea7.wordspace.core.SessionRecord
import io.github.boulea7.wordspace.core.Settings
import io.github.boulea7.wordspace.core.Stats
import io.github.boulea7.wordspace.core.StatsSnapshot
import io.github.boulea7.wordspace.core.WordSpaceData
import io.github.boulea7.wordspace.data.AppContainer
import io.github.boulea7.wordspace.import.ImportLoadResult
import io.github.boulea7.wordspace.i18n.WordSpaceCopy
import io.github.boulea7.wordspace.i18n.WordSpaceStrings
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import java.util.UUID
import kotlin.math.roundToInt

/** 主窗口五个一级路由（SPEC 5.1，前导 TabBar 唯一导航权威）。 */
enum class WSRoute { TODAY, DECKS, MISTAKES, STATS, SETTINGS }

/** 主窗口内子路由（词库详情 / 卡片详情 / 导入占位 / 法律文本），不新增窗口。 */
sealed class SubRoute {
    data class DeckDetail(val deckId: String) : SubRoute()
    data class CardDetail(val cardId: String) : SubRoute()
    object Import : SubRoute()
    /** 应用内开源许可 / 隐私 / 署名面板；[doc] 取 [io.github.boulea7.wordspace.ui.LegalDocs] 的 id。 */
    data class Legal(val doc: String) : SubRoute()
}

/** 通用确认对话框请求（结束会话 / 重置词库 / 清空数据）。 */
data class ConfirmRequest(
    val title: String,
    val body: String,
    val confirmLabel: String,
    val destructive: Boolean = false,
    val onConfirm: () -> Unit,
)

/** 会话总结数据（SPEC 7.7）。 */
data class SessionSummary(
    val mode: SessionMode,
    val graded: Int,
    val newIntroduced: Int,
    val reviews: Int,
    val again: Int,
    val pass: Int,
    val passRate: Int?,
    val durationMs: Long,
    val streak: Int,
    val nextDueLabel: String,
    val mistakeCount: Int,
    val empty: Boolean = false,
)

private data class SessionCounts(
    val graded: Int = 0,
    val new: Int = 0,
    val review: Int = 0,
    val again: Int = 0,
    val pass: Int = 0,
)

private data class UndoEntry(
    val cardId: String,
    val cardBefore: Card,
    val logId: String,
    val countersBefore: Map<String, DailyCount>,
    val sessionCounts: SessionCounts,
    val sessionGradeCounts: Map<Grade, Int>,
)

/** 导入向导阶段（IDLE 选文件 → LOADING 后台解析 → PREVIEW 预览确认 / ERROR → DONE 结果）。 */
enum class ImportPhase { IDLE, LOADING, PREVIEW, ERROR, DONE }

/** 导入完成后的结果计数（结果屏展示）。 */
data class ImportOutcome(
    val deckId: String,
    val deckName: String,
    val imported: Int,
    val skippedInvalid: Int,
    val skippedDuplicates: Int,
)

/**
 * WordSpace 唯一 UI 状态持有者（SPEC 3.3 / 16.1）。
 *
 * 进程级单例 [shared]：主窗口、统计第二 [AppContainer.STATS_BOARD_WINDOW_ID] 窗口、
 * 单词详情 Subwindow 与 [io.github.boulea7.wordspace.platform.LaunchActivity] 的返回回调
 * 都读写同一实例。所有 Compose 状态变更驱动当前进程内所有已组合窗口重组。
 *
 * 纯调度/错词/统计数学在 `core` 包（带 JVM 单测）；本类负责会话队列编排、
 * 内存事务 + 持久化触发、导航与返回优先级、TTS 触发。
 */
class StudyController(
    /**
     * 测试用时钟注入：生产路径始终通过 [AppContainer.clock]（默认系统时钟）取时；
     * 仅在无容器的 JVM 单测中使用，使 1m/10m 学习步到期可确定性推进。
     */
    private val injectedClock: Clock? = null,
) {

    private var container: AppContainer? = null

    // ---- 仓库数据（整体替换的 Compose 状态；第二窗口据此即时刷新）----
    var data by mutableStateOf(WordSpaceData())
        private set
    var loaded by mutableStateOf(false)
        private set
    var recoveryMessage by mutableStateOf<String?>(null)
        private set
    /** SPEC 10.9：加载到更高 schemaVersion 的数据时的版本号；非 null 即 error_unknown 只读错误态。 */
    var unsupportedVersion by mutableStateOf<Int?>(null)
        private set

    // ---- 导航 ----
    var route by mutableStateOf(WSRoute.TODAY)
        private set
    val subStack = mutableStateListOf<SubRoute>()
    val subRoute: SubRoute? get() = subStack.lastOrNull()

    // ---- 首启引导 ----
    var onboardingVisible by mutableStateOf(false)
        private set
    var onboardingStep by mutableIntStateOf(0)
        private set
    var onboardingDeckId by mutableStateOf("")
        private set
    var onboardingNewLimit by mutableIntStateOf(Settings.DEFAULT_DAILY_NEW)
        private set

    // ---- 伴随面板 / 第二窗口 ----
    /** 任务契约的单词详情侧窗（模板 Subwindow 机制，跟随当前卡）。 */
    var wordDetailOpen by mutableStateOf(false)
        private set
    /** SPEC 5.2 独立统计看板 WindowContainer 的打开状态（实际 navigator 调用在 UI 层）。 */
    var statsBoardOpen by mutableStateOf(false)
        private set

    var confirm by mutableStateOf<ConfirmRequest?>(null)
        private set
    var status by mutableStateOf("")
        private set

    // ---- TTS 状态 ----
    var ttsReady by mutableStateOf(false)
        private set
    var ttsUnavailable by mutableStateOf(false)
        private set

    // ---- 导入向导（SAF → 后台解析 → 预览 → 新建词库）----
    var importPhase by mutableStateOf(ImportPhase.IDLE)
        private set
    var importError by mutableStateOf<ImportPlanner.ImportErrorKind?>(null)
        private set
    var importPreview by mutableStateOf<ImportPlanner.Preview?>(null)
        private set
    var importDeckName by mutableStateOf("")
        private set
    var importOutcome by mutableStateOf<ImportOutcome?>(null)
        private set
    /** 从首启引导进入时，导入完成后返回引导选词屏并选中新库。 */
    var importReturnToOnboarding by mutableStateOf(false)
        private set
    /** 确认导入提交中标志：防止快速连点 / 键盘重复激活产生重复词库（幂等保护）。 */
    var importSubmitting by mutableStateOf(false)
        private set
    /** 预览屏手动编码覆盖：null=自动检测，"UTF-8" / "GBK" 为强制编码。 */
    var importEncodingOverride by mutableStateOf<String?>(null)
        private set
    /** 预览屏手动分隔符覆盖：null=自动检测。 */
    var importDelimiterOverride by mutableStateOf<Char?>(null)
        private set
    /** 预览屏内联错误（零有效行 / 手动重解析失败）；非 null 时在预览面板显示错误条。 */
    var importAdjustError by mutableStateOf<String?>(null)
        private set

    // ---- 数据导出（SAF CREATE_DOCUMENT → 核心纯序列化 → ExportService 写盘）----
    /** 导出写盘在途标志：防止快速连点拉起多个创建文档选择器 / 重复写。 */
    var exportBusy by mutableStateOf(false)
        private set
    /** 当前导入文件的 SAF Uri，供编码 / 分隔符调整后用新选项重新解析。 */
    private var importUri: Uri? = null
    /** 每次打开/发起导入自增；后台回调据此丢弃过期结果。 */
    private var importToken = 0

    // ---- 学习会话 ----
    var sessionActive by mutableStateOf(false)
        private set
    var sessionEmpty by mutableStateOf(false)
        private set
    var summary by mutableStateOf<SessionSummary?>(null)
        private set
    var sessionMode by mutableStateOf(SessionMode.TODAY)
        private set
    var sessionId by mutableStateOf<String?>(null)
        private set
    var currentCard by mutableStateOf<Card?>(null)
        private set
    /** 每次呈现新卡自增；StudyScreen 据此 LaunchedEffect 触发自动发音。 */
    var speakToken by mutableIntStateOf(0)
        private set
    var flipped by mutableStateOf(false)
        private set

    /**
     * 翻面输入锁时刻（[nowMs] 口径）：flipCard 切到背面时记录 now + 160ms
     * （reduceMotion 150ms）；[grade] 在该时刻前一律拒绝，落实 SPEC 7.4 约 160ms 评级锁。
     */
    private var gradeReadyAtMs = 0L
    /** 翻面切换自身的防抖锁：防止退出中的旧按钮 / 连点把刚翻的面切回。 */
    private var flipToggleLockUntilMs = 0L

    var gradedCount by mutableIntStateOf(0)
        private set
    var totalPlanned by mutableIntStateOf(0)
        private set
    var sessionNew by mutableIntStateOf(0)
        private set
    var sessionReview by mutableIntStateOf(0)
        private set
    var sessionAgain by mutableIntStateOf(0)
        private set
    var sessionPass by mutableIntStateOf(0)
        private set
    var sessionGradeCounts by mutableStateOf(emptyMap<Grade, Int>())
        private set
    var sessionStartedAt by mutableLongStateOf(0L)
        private set
    var canUndo by mutableStateOf(false)
        private set

    /** >0 表示处于学习步等待卡，值为剩余秒数。 */
    var waitSeconds by mutableIntStateOf(0)
        private set

    // ---- 会话内部统一就绪队列（非 Compose 状态；currentCard/各计数是可观察面）----
    // 建队快照卡与评级后重入的学习步卡合并在同一优先级队列（SPEC 7.6），
    // 每次推进按 到期 REVIEW/RELEARNING → 到期 LEARNING → NEW 的桶优先级选取。
    private val sessionQueue = SessionReadyQueue()
    private val undoStack = ArrayDeque<UndoEntry>()
    private var waitDueMs: Long? = null

    // ------------------------------------------------------------------
    // 初始化 / 派生
    // ------------------------------------------------------------------

    fun attach(container: AppContainer) {
        this.container = container
        container.speech.init { ok ->
            ttsReady = ok
            ttsUnavailable = !ok
        }
        reloadFromContainer()
    }

    /**
     * （重新）从容器加载数据。首次 [attach] 与 error_unknown 对话框「重试」共用；
     * AppContainer 的加载回调已切回主线程，这里直接写 Compose 状态。
     */
    private fun reloadFromContainer() {
        val app = container ?: return
        app.loadAsync { loadedData ->
            data = loadedData
            // 恢复持久化语速：引擎可能已在 init 回调中按默认 1.0 创建，这里再同步一次。
            app.speech.setRate(loadedData.settings.speechRate)
            recoveryMessage = app.recoveryMessage
            unsupportedVersion = app.unsupportedVersion
            onboardingDeckId = loadedData.decks.firstOrNull()?.id ?: ""
            onboardingNewLimit = loadedData.settings.dailyNew
            // SPEC 10.9 只读错误态下不展示引导/正常空库，由 error_unknown 模态对话框接管。
            onboardingVisible = unsupportedVersion == null && !loadedData.settings.onboardingCompleted
            val loadedCopy = WordSpaceStrings.forLanguage(AppLanguage.fromCode(loadedData.settings.language))
            status = when {
                app.recoveryMessage == "error_data_restored" -> loadedCopy.errorDataRestored
                app.recoveryMessage == "error_data_reset" -> loadedCopy.errorDataReset
                unsupportedVersion != null -> loadedCopy.errorUnknownStatus
                else -> loadedCopy.statusReady
            }
            loaded = true
        }
    }

    /** error_unknown 只读错误对话框的「重试」：重新读取主文件（版本仍过高则继续停留）。 */
    fun retryLoad() {
        loaded = false
        reloadFromContainer()
    }

    /**
     * 仅供 JVM 单测注入内存数据（生产路径只经 [attach] → AppContainer.loadAsync 写入）。
     * 配合构造器的 [injectedClock]，可在无 Android Context / Compose 宿主下驱动会话编排。
     */
    internal fun seedDataForTest(testData: WordSpaceData) {
        data = testData
        loaded = true
    }

    /**
     * 仅供 JVM 截图/单测注入导入预览态（生产路径只经 SAF → ImportService →
     * 私有 `applyImportPreview`）。与 [seedDataForTest] 同一测试缝约定：直接落入
     * `ImportPhase.PREVIEW`，词库名取预览建议名，不触发任何 IO / 后台线程。
     */
    internal fun seedImportPreviewForTest(preview: ImportPlanner.Preview) {
        importPreview = preview
        importDeckName = preview.suggestedName.ifBlank { copy.importDefaultDeckName }
        importAdjustError = if (preview.stats.importableCount <= 0) copy.importErrorEmpty else null
        importPhase = ImportPhase.PREVIEW
    }

    /**
     * 仅供 JVM 单测注入导入结果态（生产路径只经 [confirmImport] 写入 [ImportOutcome]
     * 并把 [importPhase] 置为 DONE）。与 [seedDataForTest] / [seedImportPreviewForTest]
     * 同一测试缝约定：[importOutcome] 的 setter 是 private，测试无法直接赋值。
     */
    internal fun seedImportOutcomeForTest(outcome: ImportOutcome) {
        importOutcome = outcome
        importPhase = ImportPhase.DONE
    }

    val language: AppLanguage get() = AppLanguage.fromCode(data.settings.language)
    val copy: WordSpaceCopy get() = WordSpaceStrings.forLanguage(language)
    val opaqueSurfaces: Boolean get() = data.settings.reduceTransparency
    val textScale: Double get() = data.settings.textScale
    val reduceMotion: Boolean get() = data.settings.reduceMotion

    /**
     * 今日页恢复警告条的本地化文案：[recoveryMessage] 是 JsonStore 写入的原始错误码
     * （`error_data_restored` / `error_data_reset`），不能直接渲染给用户（SPEC 14）。
     */
    val recoveryBannerText: String?
        get() = when (recoveryMessage) {
            "error_data_restored" -> copy.errorDataRestored
            "error_data_reset" -> copy.errorDataReset
            else -> recoveryMessage
        }

    /** 数据不可读重置变体：警告条需要「重新导入词表」主动作（SPEC 14）。 */
    val isRecoveryReset: Boolean get() = recoveryMessage == "error_data_reset"

    fun nowMs(): Long =
        container?.clock?.nowMillis() ?: injectedClock?.nowMillis() ?: System.currentTimeMillis()
    private fun calendar() = container?.calendar ?: io.github.boulea7.wordspace.core.StudyCalendar()

    /** 当前卡四评级的实时间隔预览（与 grade 同一 Scheduler 路径）。 */
    fun gradePreviews(): List<io.github.boulea7.wordspace.core.GradePreview> {
        val card = currentCard ?: return emptyList()
        val c = container ?: return io.github.boulea7.wordspace.core.StudyEngine().previewIntervals(card, nowMs())
        return c.engine.previewIntervals(card, nowMs())
    }

    fun showStatus(message: String) {
        status = message
    }

    private fun commit(newData: WordSpaceData, forceFlush: Boolean = false) {
        data = newData
        val app = container ?: return
        if (eraseInProgress) {
            // 清空重建在途：其 IO 任务负责持久化全新种子，完成后回调会整体替换 data；
            // 期间的提交（如设置开关）不得把旧快照排队写入，以免覆盖重建结果。
            return
        }
        if (forceFlush) {
            // SPEC 10.8 强制节点（会话结束 / 导入完成 / 设置变更 / 重置）：
            // 提交最新快照到单线程 IO 并带超时等待完成，而不是只进 300ms 合并窗口。
            app.saveNow(newData)
        } else {
            app.saveAsync(newData)
        }
    }

    private fun updateSettings(transform: (Settings) -> Settings) {
        // 首载门禁（第二轮评审 core#1）：loaded 回调前 data 仍是占位空 WordSpaceData()
        // （decks/cards/logs 全空、onboardingCompleted=false），此时设置变更若提交并
        // forceFlush，会把占位快照写入队列覆盖加载结果。首载完成前的设置操作直接忽略；
        // 常驻胶囊语言钮在 UI 层同样以 loaded 为组合条件，这里是权威兜底。
        if (!loaded) return
        // 设置变更属于 SPEC 10.8 强制 flush 节点（低频操作，写等待在 IO 线程完成）。
        commit(data.copy(settings = transform(data.settings)), forceFlush = true)
    }

    /** Application onStop / Activity onDestroy 强制落盘。 */
    fun flushToDisk() {
        // 首载窗口门禁（评审 core#1）：初始加载任务已在 wordspace-io 线程内直接
        // store.save 持久化读到的真实库与种子合并结果，跳过占位 flush 不丢任何数据；
        // 若放行，占位空快照的写任务会排在同一单线程队列的加载任务之后，把主文件
        // 覆盖成空库（.bak 反被复制成空库，下次启动不再回读备份）。
        if (!loaded) return
        if (eraseInProgress) {
            // 重建任务自带原子持久化（删除后种子 save）；此时 data 为旧快照，
            // 强制写盘会覆盖重建结果，故跳过；kill 后原子写保证落到新库或空库+种子。
            return
        }
        container?.saveNow(data)
    }

    // ------------------------------------------------------------------
    // 语言 / 设置
    // ------------------------------------------------------------------

    fun toggleLanguage() {
        val next = if (language == AppLanguage.ZH) AppLanguage.EN else AppLanguage.ZH
        updateSettings { it.copy(language = next.code) }
        status = if (next == AppLanguage.ZH) copy.statusLocaleZh else copy.statusLocaleEn
    }

    fun setLanguage(lang: AppLanguage) {
        if (lang == language) return
        updateSettings { it.copy(language = lang.code) }
        status = if (lang == AppLanguage.ZH) copy.statusLocaleZh else copy.statusLocaleEn
    }

    fun setDailyNew(limit: Int) {
        updateSettings { it.copy(dailyNew = limit) }
        status = copy.statusSaved
    }

    fun setDailyReview(limit: Int) {
        updateSettings { it.copy(dailyReview = limit) }
        status = copy.statusSaved
    }

    fun setAutoSpeak(enabled: Boolean) {
        updateSettings { it.copy(autoSpeak = enabled) }
    }

    fun setSpeechRate(rate: Double) {
        updateSettings { it.copy(speechRate = rate) }
        container?.speech?.setRate(rate)
    }

    fun setReduceTransparency(enabled: Boolean) {
        updateSettings { it.copy(reduceTransparency = enabled) }
    }

    fun setTextScale(scale: Double) {
        updateSettings { it.copy(textScale = scale) }
    }

    fun setReduceMotion(enabled: Boolean) {
        updateSettings { it.copy(reduceMotion = enabled) }
    }

    fun testTts() {
        container?.speech?.init { }
        val ok = container?.speech?.speak("abandon", "en-US") ?: false
        if (!ok && !ttsReady) {
            ttsUnavailable = true
            status = copy.ttsUnavailable
        }
    }

    // ------------------------------------------------------------------
    // 导入向导（SAF + DeckParser + 新建词库）
    // ------------------------------------------------------------------

    /** 打开导入子路由；[fromOnboarding] 标记来源为首启引导（完成后返回引导选词屏）。 */
    fun openImportWizard(fromOnboarding: Boolean = false) {
        importReturnToOnboarding = fromOnboarding
        resetImportState()
        openSub(SubRoute.Import)
    }

    /** 重置向导到初始态并使在途后台回调失效。 */
    fun resetImportState() {
        importToken += 1
        importPhase = ImportPhase.IDLE
        importError = null
        importPreview = null
        importDeckName = ""
        importOutcome = null
        importSubmitting = false
        importEncodingOverride = null
        importDelimiterOverride = null
        importAdjustError = null
        importUri = null
    }

    /** SAF 选中文件后：在 ImportService 后台线程读取/解析，主线程回调更新预览。 */
    fun onImportFilePicked(uri: Uri) {
        val service = container?.importService
        if (service == null) {
            importError = ImportPlanner.ImportErrorKind.UNREADABLE
            importPhase = ImportPhase.ERROR
            return
        }
        val token = ++importToken
        importUri = uri
        importPhase = ImportPhase.LOADING
        importError = null
        importPreview = null
        importOutcome = null
        importAdjustError = null
        importEncodingOverride = null
        importDelimiterOverride = null
        val existingWords = data.cards.mapTo(HashSet()) { DeckParser.normalizedWord(it.word) }
        service.loadPreview(uri, existingWords) { result ->
            if (token != importToken) return@loadPreview
            when (result) {
                is ImportLoadResult.Success -> applyImportPreview(result.preview)
                is ImportLoadResult.Failure -> {
                    importError = result.error
                    importPhase = ImportPhase.ERROR
                    status = importErrorMessage(result.error)
                }
            }
        }
    }

    /** 预览屏切换编码分段（自动 / UTF-8 / GBK）：记录覆盖并用新选项重新解析同一文件。 */
    fun setImportEncoding(encoding: String?) {
        if (importEncodingOverride == encoding) return
        importEncodingOverride = encoding
        reparseImportWithOverrides()
    }

    /** 预览屏切换分隔符分段（自动 / Tab / 逗号 / 分号 / 竖线）：覆盖后重新解析。 */
    fun setImportDelimiter(delimiter: Char?) {
        if (importDelimiterOverride == delimiter) return
        importDelimiterOverride = delimiter
        reparseImportWithOverrides()
    }

    /**
     * 用当前编码 / 分隔符覆盖重新解析已选文件（SPEC 11.2/11.3）。
     * 重解析失败或零有效行时留在 PREVIEW 屏并写 [importAdjustError]，不跳 ERROR 屏，
     * 用户可就地继续调整；在途旧回调由 [importToken] 丢弃。
     */
    private fun reparseImportWithOverrides() {
        val uri = importUri ?: return
        val service = container?.importService ?: return
        val token = ++importToken
        importAdjustError = null
        val existingWords = data.cards.mapTo(HashSet()) { DeckParser.normalizedWord(it.word) }
        service.loadPreview(
            uri,
            existingWords,
            ParseOptions(encoding = importEncodingOverride, delimiter = importDelimiterOverride),
        ) { result ->
            if (token != importToken) return@loadPreview
            when (result) {
                is ImportLoadResult.Success -> applyImportPreview(result.preview, keepDeckName = true)
                is ImportLoadResult.Failure -> {
                    importAdjustError = importErrorMessage(result.error)
                }
            }
        }
    }

    /** 应用解析出的预览；零有效行不进 ERROR，改为预览内错误条（SPEC 14）。 */
    private fun applyImportPreview(preview: ImportPlanner.Preview, keepDeckName: Boolean = false) {
        importPreview = preview
        if (!keepDeckName || importDeckName.isBlank()) {
            importDeckName = preview.suggestedName.ifBlank { copy.importDefaultDeckName }
        }
        importAdjustError = if (preview.stats.importableCount <= 0) copy.importErrorEmpty else null
        importPhase = ImportPhase.PREVIEW
    }

    /** SAF 选择器本身无法拉起（无处理应用等）。 */
    fun onImportPickerFailed() {
        importToken += 1
        importError = ImportPlanner.ImportErrorKind.UNREADABLE
        importPhase = ImportPhase.ERROR
        status = copy.importErrorUnreadable
    }

    fun updateImportDeckName(name: String) {
        importDeckName = name
    }

    private fun importErrorMessage(kind: ImportPlanner.ImportErrorKind): String = when (kind) {
        ImportPlanner.ImportErrorKind.UNREADABLE -> copy.importErrorUnreadable
        ImportPlanner.ImportErrorKind.PERMISSION -> copy.importErrorPermission
        ImportPlanner.ImportErrorKind.TOO_LARGE -> copy.importErrorTooLarge
        ImportPlanner.ImportErrorKind.EMPTY -> copy.importErrorEmpty
    }

    /** 预览屏「确认导入」：在内存中构建新词库 + 卡片，一次事务提交并异步落盘。 */
    fun confirmImport() {
        // 幂等保护：只有 PREVIEW 阶段且无提交在途时可执行；快速连点 / 焦点按钮键盘重复
        // 激活的第二次调用直接返回，避免生成两个同名词库与重复卡片。
        if (importPhase != ImportPhase.PREVIEW || importSubmitting) return
        val preview = importPreview ?: return
        if (preview.stats.importableCount <= 0) return
        importSubmitting = true
        try {
            val name = importDeckName.trim()
                .ifBlank { preview.suggestedName.trim() }
                .ifBlank { copy.importDefaultDeckName }
            val now = nowMs()
            val deckId = "imp-" + UUID.randomUUID().toString().replace("-", "").take(12)
            val deck = ImportPlanner.buildDeck(preview, name, deckId, now)
            val cards = ImportPlanner.buildCards(preview, deckId, now)
            val outcome = ImportOutcome(
                deckId = deckId,
                deckName = name,
                imported = cards.size,
                skippedInvalid = preview.stats.invalidRows,
                skippedDuplicates = preview.stats.withinFileDuplicates,
            )
            val nextSettings = data.settings.copy(
                activeDeckIds = (data.settings.activeDeckIds + deckId).distinct(),
                activeDeckId = data.settings.activeDeckId ?: deckId,
            )
            commit(
                data.copy(
                    decks = data.decks + deck,
                    cards = data.cards + cards,
                    settings = nextSettings,
                ),
                forceFlush = true, // SPEC 10.8：导入完成强制 flush 并等待
            )
            importOutcome = outcome
            importPhase = ImportPhase.DONE
            showStatus(copy.importResultImported(cards.size))
        } finally {
            importSubmitting = false
        }
    }

    /** 取消 / 返回：丢弃未确认预览并关闭导入子路由（任务契约 cancel discards）。 */
    fun cancelImport() {
        resetImportState()
        closeSub()
    }

    /** 结果屏「查看词库」：用新词库详情替换导入子路由。 */
    fun importResultViewDeck() {
        val outcome = importOutcome ?: return
        // 评审 onboarding 问题 2：必须在 resetImportState() 清空 importOutcome /
        // importReturnToOnboarding 之前捕获来源与 deckId。引导内走「查看词库」分支时，
        // 与 importResultDone() 同一选中语义把 onboardingDeckId 指向导入库，否则
        // completeOnboarding() 仍用旧的默认 CET-4 覆盖 activeDeckIds，首卡不是导入库。
        val fromOnboarding = importReturnToOnboarding
        val deckId = outcome.deckId
        resetImportState()
        if (fromOnboarding) {
            onboardingDeckId = deckId
        }
        replaceImportSubWith(SubRoute.DeckDetail(deckId))
    }

    /** 结果屏「完成」：普通入口返回来源页；引导入口返回引导选词屏并选中新库。 */
    fun importResultDone() {
        val fromOnboarding = importReturnToOnboarding
        val deckId = importOutcome?.deckId
        resetImportState()
        if (fromOnboarding && deckId != null) {
            onboardingDeckId = deckId
            onboardingStep = 0
            if (subStack.lastOrNull() is SubRoute.Import) subStack.removeAt(subStack.lastIndex)
        } else {
            closeSub()
        }
    }

    private fun replaceImportSubWith(target: SubRoute) {
        if (subStack.lastOrNull() is SubRoute.Import) {
            subStack.removeAt(subStack.lastIndex)
        }
        subStack.add(target)
    }

    // ------------------------------------------------------------------
    // 数据导出（SAF ACTION_CREATE_DOCUMENT）
    // ------------------------------------------------------------------

    /**
     * 把用户全部单词序列化为任务契约 9 列 CSV 并写入 SAF 创建的 [uri]。
     * 词库列取当前语言的词库显示名；序列化是纯核心函数，写盘在 ExportService 后台线程。
     */
    fun exportWordsCsv(uri: Uri) {
        if (exportBusy) return
        val deckNames = data.decks.associate { it.id to it.displayName(language) }
        val csv = DataExport.wordsCsv(data.cards, deckNames)
        writeExport(uri, csv, copy.exportCsvDone)
    }

    /** 把完整进度（卡片 SRS / 日志 / 会话 / 设置）序列化为 JSON 并写入 [uri]。 */
    fun exportProgressJson(uri: Uri) {
        if (exportBusy) return
        val json = DataExport.progressJson(data, nowMs())
        writeExport(uri, json, copy.exportJsonDone)
    }

    /** SAF 创建文档选择器本身无法拉起（无处理应用等）。 */
    fun onExportPickerFailed() {
        showStatus(copy.exportFailed)
    }

    private fun writeExport(uri: Uri, content: String, successStatus: String) {
        val service = container?.exportService
        if (service == null) {
            // 无容器的 JVM 控制器（截图/单测）不执行真实写盘。
            showStatus(copy.exportFailed)
            return
        }
        exportBusy = true
        service.writeText(uri, content) { ok ->
            exportBusy = false
            showStatus(if (ok) successStatus else copy.exportFailed)
        }
    }

    // ------------------------------------------------------------------
    // 词库选择 / 启用
    // ------------------------------------------------------------------

    /**
     * 参与今日队列的词库 id（权威解析）：
     * 优先显式 [Settings.activeDeckIds]；旧数据只有单数 [Settings.activeDeckId] 时回退；
     * 两者皆空（仅全新空库的瞬时状态）视为全部词库。
     *
     * 用户在词库页把开关全部关闭后，[Settings.activeDeckIds] 为显式空列表且
     * [Settings.activeDeckId] 被清空，本方法返回空列表——队列范围为空，
     * 今日页展示「没有启用的词库」空态（不再被「空 = 全部」回退吞掉）。
     */
    fun enabledDeckIds(): List<String> {
        val explicit = data.settings.activeDeckIds
        if (explicit.isNotEmpty()) return explicit
        return listOfNotNull(data.settings.activeDeckId)
    }

    fun isDeckEnabled(deckId: String): Boolean = deckId in enabledDeckIds()

    /** 开关某词库是否参与今日队列（SPEC 词库页 enable toggles）。 */
    fun toggleDeckEnabled(deckId: String, enabled: Boolean) {
        val current = enabledDeckIds()
        val next = if (enabled) (current + deckId).distinct() else current - deckId
        // 若当前聚焦词库被关闭，把聚焦徽标移到剩余第一个；全部关闭则置 null。
        val newActiveId = when {
            data.settings.activeDeckId in next -> data.settings.activeDeckId
            next.isNotEmpty() -> next.first()
            else -> null
        }
        updateSettings {
            it.copy(
                activeDeckIds = next,
                activeDeckId = newActiveId,
            )
        }
    }

    /** 设为当前聚焦词库（今日页徽标 / 首启选择），并确保其在启用集合内。 */
    fun useDeck(deckId: String) {
        val current = enabledDeckIds()
        updateSettings {
            it.copy(
                activeDeckId = deckId,
                activeDeckIds = (current + deckId).distinct(),
            )
        }
        status = copy.statusSaved
    }

    // ------------------------------------------------------------------
    // 导航 / 子路由 / 返回优先级（SPEC 5.1）
    // ------------------------------------------------------------------

    fun selectRoute(target: WSRoute) {
        // 学习会话中切 Tab：先走结束确认，不直接丢会话。
        if (sessionActive && summary == null && !sessionEmpty) {
            requestEndSession()
            return
        }
        // 总结页 / 空态页：TabBar 是 SPEC 5.1 的唯一导航权威。此时会话宿主状态仍使
        // MainContent 优先渲染 StudyScreen 的 Summary/Empty，若只改 route 会出现
        // 「Tab 高亮已切换、屏幕仍是总结」的脱节；先复位会话状态再切目标页。
        if (sessionActive || summary != null || sessionEmpty) {
            sessionActive = false
            sessionEmpty = false
            summary = null
            currentCard = null
            flipped = false
            gradeReadyAtMs = 0L
            flipToggleLockUntilMs = 0L
            waitSeconds = 0
            waitDueMs = null
            undoStack.clear()
            canUndo = false
            confirm = null
        }
        route = target
        subStack.clear()
    }

    fun openSub(sub: SubRoute) {
        subStack.add(sub)
    }

    fun closeSub() {
        if (subStack.isNotEmpty()) subStack.removeAt(subStack.lastIndex)
    }

    fun updateWordDetailOpen(open: Boolean) {
        wordDetailOpen = open
    }

    fun updateStatsBoardOpen(open: Boolean) {
        statsBoardOpen = open
    }

    fun dismissConfirm() {
        confirm = null
    }

    fun confirmDialogAction() {
        val request = confirm
        confirm = null
        request?.onConfirm?.invoke()
    }

    /**
     * Android 13+ OnBackInvokedCallback / 手柄 B-Y / Esc 的统一入口。
     * @return true 表示已在应用内处理；false 表示根路由，Activity 应 finish。
     */
    fun handleBack(): Boolean {
        confirm?.let {
            confirm = null
            return true
        }
        if (unsupportedVersion != null) {
            // SPEC 10.9 只读错误态：返回键不进入任何会话/导航/写入逻辑，交回系统退出。
            return false
        }
        if (wordDetailOpen) {
            wordDetailOpen = false
            return true
        }
        // 导入向导优先级高于首启引导：首启引导屏 1 进入导入时 onboardingVisible=true 且
        // subStack=[Import]，系统返回 / 手柄 B-Y / Esc 必须与向导内返回箭头一致——
        // 取消导入并回到引导选词屏，而不是在引导 step 0 返回 false 让 Activity finish。
        if (subRoute is SubRoute.Import) {
            // 导入向导返回 = 取消并丢弃未确认的预览（任务契约 cancel discards）。
            cancelImport()
            return true
        }
        if (onboardingVisible) {
            if (onboardingStep > 0) {
                onboardingStep -= 1
                return true
            }
            // 引导屏 1：返回键退出应用（SPEC 6）。
            return false
        }
        if (summary != null) {
            backToToday()
            return true
        }
        if (sessionEmpty) {
            backToToday()
            return true
        }
        if (sessionActive) {
            requestEndSession()
            return true
        }
        if (subStack.isNotEmpty()) {
            closeSub()
            return true
        }
        if (route != WSRoute.TODAY) {
            route = WSRoute.TODAY
            return true
        }
        return false
    }

    // ------------------------------------------------------------------
    // 首启引导
    // ------------------------------------------------------------------

    fun selectOnboardingDeck(deckId: String) {
        onboardingDeckId = deckId
    }

    fun setOnboardingLimit(limit: Int) {
        onboardingNewLimit = limit
    }

    fun onboardingNext() {
        if (onboardingStep < 2) onboardingStep += 1
    }

    fun onboardingBack() {
        if (onboardingStep > 0) onboardingStep -= 1
    }

    /** 引导完成：写入词库/限额/onboarding 标记并直接进入第一张卡（SPEC 6 决策）。 */
    fun completeOnboarding() {
        val deckId = onboardingDeckId.ifBlank { data.decks.firstOrNull()?.id ?: "" }
        updateSettings {
            it.copy(
                onboardingCompleted = true,
                activeDeckId = deckId,
                activeDeckIds = listOf(deckId),
                dailyNew = onboardingNewLimit,
            )
        }
        onboardingVisible = false
        route = WSRoute.TODAY
        startTodaySession()
    }

    fun replayOnboarding() {
        onboardingStep = 0
        onboardingDeckId = data.settings.activeDeckId ?: data.decks.firstOrNull()?.id ?: ""
        onboardingNewLimit = data.settings.dailyNew
        onboardingVisible = true
    }

    // ------------------------------------------------------------------
    // 会话启动
    // ------------------------------------------------------------------

    fun startTodaySession() {
        val now = nowMs()
        val queue = QueueBuilder.buildTodayQueue(
            cards = data.cards,
            settings = data.settings,
            counters = data.dailyCounters,
            nowMs = now,
            calendar = calendar(),
            activeDeckIds = enabledDeckIds(),
        ).items
        beginSession(SessionMode.TODAY, queue)
    }

    /**
     * 今日空态「学新词」动作：只取启用词库中的 NEW 卡，按词库顺序/id 排序，
     * 受当日新词剩余额度约束（SPEC 9.4 限额是上限）。额度用尽或无新卡时
     * 进入既有的 sessionEmpty 空态屏（可返回今日 / 词库）。
     */
    fun startNewWordsSession() {
        val now = nowMs()
        val counts = todayQueueCounts()
        val quota = counts.remainingNew.coerceAtLeast(0)
        val enabled = enabledDeckIds().toSet()
        val deckOrder = enabledDeckIds()
        val queue = data.cards
            .filter { it.state == CardState.NEW && (enabled.isEmpty() || it.deckId in enabled) }
            .sortedWith(
                compareBy<Card> { deckOrder.indexOf(it.deckId).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
                    .thenBy { it.id },
            )
            .take(quota)
        beginSession(SessionMode.TODAY, queue)
    }

    fun startMistakeSession(dueOnly: Boolean) {
        val now = nowMs()
        val queue = Mistakes.mistakeQueue(data.cards, now, dueOnly)
        // 「练习全部错词」是用户显式要求练习整个列表，不受 due 限制：全部视为立即可学；
        // 「只练到期」的队列已按 due ≤ now 过滤，走正常 availableAt。
        beginSession(SessionMode.MISTAKES, queue, forceImmediate = !dueOnly)
    }

    private fun beginSession(
        mode: SessionMode,
        queue: List<Card>,
        forceImmediate: Boolean = false,
    ) {
        container?.speech?.stop()
        sessionMode = mode
        sessionActive = true
        sessionEmpty = false
        summary = null
        confirm = null
        flipped = false
        gradeReadyAtMs = 0L
        flipToggleLockUntilMs = 0L
        gradedCount = 0
        sessionNew = 0
        sessionReview = 0
        sessionAgain = 0
        sessionPass = 0
        sessionGradeCounts = emptyMap()
        undoStack.clear()
        sessionQueue.reset()
        waitDueMs = null
        waitSeconds = 0
        canUndo = false

        if (queue.isEmpty()) {
            sessionEmpty = true
            currentCard = null
            totalPlanned = 0
            sessionStartedAt = nowMs()
            return
        }

        val now = nowMs()
        val sid = "sess-${UUID.randomUUID()}"
        sessionId = sid
        sessionStartedAt = now
        totalPlanned = queue.size
        // 建队快照与后续重入合并进同一就绪队列；第一张也走 SPEC 7.6 的统一优先级选取，
        // 不再固定取快照首项（到期复习优先于学习步/新卡）。
        sessionQueue.addInitial(queue, now, forceImmediate = forceImmediate)
        val firstCardId = sessionQueue.poll(now)
        currentCard = firstCardId?.let { id ->
            queue.firstOrNull { it.id == id } ?: data.cards.firstOrNull { it.id == id }
        }
        speakToken += 1

        val record = SessionRecord(
            id = sid,
            mode = mode,
            startedAtEpochMs = now,
        )
        commit(data.copy(sessions = data.sessions + record))
    }

    // ------------------------------------------------------------------
    // 评级 / 撤销 / 队列推进
    // ------------------------------------------------------------------

    fun flipCard() {
        if (!sessionActive || summary != null || sessionEmpty) return
        // 确认对话框打开期间不接受翻面（模态隔离的控制器权威入口）。
        if (confirm != null) return
        if (currentCard == null || waitSeconds > 0) return
        val now = nowMs()
        // 翻面切换防抖锁：退出中的旧按钮 / 快速连点不得把正在翻转的面切回。
        if (now < flipToggleLockUntilMs) return
        flipped = !flipped
        val lockMs = if (reduceMotion) {
            WordSpaceTokens.FADE_DURATION_MS.toLong()
        } else {
            WordSpaceTokens.GRADE_READY_LOCK_MS.toLong()
        }
        flipToggleLockUntilMs = now + lockMs
        // SPEC 7.4：翻到背面后约 160ms（半程换面）才解锁评级。
        if (flipped) gradeReadyAtMs = flipToggleLockUntilMs
    }

    /** 键盘/按钮评级入口；[grade] 执行 SM-2 + 错词状态机事务并推进队列。 */
    fun grade(grade: Grade) {
        val card = currentCard ?: return
        if (!sessionActive || summary != null || sessionEmpty) return
        if (waitSeconds > 0) return
        // 纵深防御：与键盘 gradeKey 的 flipped 守卫对齐；AnimatedContent 退出中的旧评级行
        // 在 fadeOut 期间仍可点，第一次评级已同步把 flipped 置 false / 切到下一张卡，
        // 这里的权威检查保证残留点击不会给未看答案的下一张卡评级。
        if (confirm != null) return
        if (!flipped) return
        if (nowMs() < gradeReadyAtMs) return
        val sid = sessionId ?: return
        val app = container
        val now = nowMs()
        val outcome = if (app != null) {
            app.engine.grade(card, grade, sid, sessionMode, now)
        } else {
            io.github.boulea7.wordspace.core.StudyEngine().grade(card, grade, sid, sessionMode, now)
        }

        // 撤销快照
        val countsBefore = data.dailyCounters
        val sessionCountsBefore = SessionCounts(gradedCount, sessionNew, sessionReview, sessionAgain, sessionPass)
        val gradeCountsBefore = sessionGradeCounts
        undoStack.addLast(
            UndoEntry(
                cardId = card.id,
                cardBefore = card,
                logId = outcome.log.id,
                countersBefore = countsBefore,
                sessionCounts = sessionCountsBefore,
                sessionGradeCounts = gradeCountsBefore,
            ),
        )
        canUndo = true

        // ---- 内存事务：卡片 + 日志 + 日计数 + 会话记录，一次提交后异步落盘 ----
        val dayKey = calendar().currentDayKey(now)
        val newCounters = DailyCounters.recordGrade(data.dailyCounters, dayKey, outcome.transition.stateBefore)
        val updatedCards = data.cards.map { if (it.id == outcome.card.id) outcome.card else it }
        // 内存日志与 JsonStore.save 的落盘上限同源（WordSpaceData.MAX_REVIEW_LOGS）：
        // 长时 soak / 长期使用下 reviewLogs 只追加，若不在内存截断，进程内列表、
        // Stats 全量扫描与 DataExport.progressJson 序列化都会随评级数无界增长。
        // 只保留最新 N 条；撤销针对最近一次评级（必在保留尾部），不受截断影响。
        val appendedLogs = data.reviewLogs + outcome.log
        val updatedLogs: List<ReviewLog> =
            if (appendedLogs.size > WordSpaceData.MAX_REVIEW_LOGS) {
                appendedLogs.takeLast(WordSpaceData.MAX_REVIEW_LOGS)
            } else {
                appendedLogs
            }

        val isNew = outcome.transition.stateBefore == CardState.NEW
        val isReviewState = outcome.transition.stateBefore == CardState.REVIEW ||
            outcome.transition.stateBefore == CardState.RELEARNING
        val newGraded = gradedCount + 1
        val newSessionRecord = SessionRecord(
            id = sid,
            mode = sessionMode,
            startedAtEpochMs = sessionStartedAt,
            gradedCount = newGraded,
            newIntroduced = sessionNew + if (isNew) 1 else 0,
            againCount = sessionAgain + if (grade == Grade.AGAIN) 1 else 0,
            passCount = sessionPass + if (grade != Grade.AGAIN) 1 else 0,
        )
        val updatedSessions = data.sessions.map { if (it.id == sid) newSessionRecord else it }
        commit(
            data.copy(
                cards = updatedCards,
                reviewLogs = updatedLogs,
                dailyCounters = newCounters,
                sessions = updatedSessions,
            ),
        )

        // ---- 会话计数（总结 / 看板本轮分布）----
        gradedCount = newGraded
        if (isNew) sessionNew += 1
        if (isReviewState) sessionReview += 1
        if (grade == Grade.AGAIN) sessionAgain += 1 else sessionPass += 1
        sessionGradeCounts = sessionGradeCounts + (grade to ((sessionGradeCounts[grade] ?: 0) + 1))

        if (outcome.mistakeRemoved) {
            showStatus(copy.mistakesRemovedToast)
        }

        // 学习步 / 重学步卡未来到期：登记进统一就绪队列（与建队快照同一队列），
        // 进度分母动态 +1（SPEC 7.4/7.6）。
        val after = outcome.card
        if ((after.state == CardState.LEARNING || after.state == CardState.RELEARNING) && after.dueEpochMs > now) {
            sessionQueue.enqueueReentry(after.id, after.state, after.dueEpochMs)
            totalPlanned += 1
        }

        advanceAfterGrade()
    }

    /**
     * 评级后按 SPEC 7.6 推进统一队列：每次重新取 `availableAt ≤ now` 中优先级最高者
     * （到期 REVIEW/RELEARNING → 到期 LEARNING → NEW）；没有立即可学项但存在
     * 未来学习步时进入等待卡，由 [tickWait] 到期取出；队列耗尽则结束会话。
     */
    private fun advanceAfterGrade() {
        flipped = false
        val now = nowMs()
        val nextCardId = sessionQueue.poll(now)
        if (nextCardId != null) {
            waitDueMs = null
            waitSeconds = 0
            showCardById(nextCardId)
            return
        }

        val nextWait = sessionQueue.nextFuture(now)
        if (nextWait != null) {
            waitDueMs = nextWait.availableAtMs
            waitSeconds = secondsUntil(nextWait.availableAtMs, now)
            currentCard = null
            return
        }

        finishSession()
    }

    /** StudyScreen 每秒 tick：学习步等待倒计时，到期自动取出该卡。 */
    fun tickWait() {
        val due = waitDueMs ?: return
        val now = nowMs()
        if (now < due) {
            waitSeconds = secondsUntil(due, now)
            return
        }
        val nextCardId = sessionQueue.poll(now)
        if (nextCardId != null) {
            waitDueMs = null
            waitSeconds = 0
            showCardById(nextCardId)
            return
        }
        // 到期项已不在队列（如撤销）：改等最近的未来项；队列空则结束会话，避免卡死。
        val nextWait = sessionQueue.nextFuture(now)
        if (nextWait != null) {
            waitDueMs = nextWait.availableAtMs
            waitSeconds = secondsUntil(nextWait.availableAtMs, now)
        } else {
            waitDueMs = null
            waitSeconds = 0
            finishSession()
        }
    }

    private fun secondsUntil(dueAtMs: Long, nowMs: Long): Int =
        ((dueAtMs - nowMs + 999L) / 1000L).coerceAtLeast(1L).toInt()

    private fun showCardById(cardId: String) {
        val card = data.cards.firstOrNull { it.id == cardId } ?: run {
            // 卡片理论上一定存在；缺失则推进到结束，避免卡死。
            finishSession()
            return
        }
        currentCard = card
        flipped = false
        speakToken += 1
    }

    /** 撤销最近一次评级：恢复卡片/日志/计数，把该卡重新作为当前卡（任务契约 undo last）。 */
    fun undoLast() {
        val entry = undoStack.removeLastOrNull() ?: return
        val sid = sessionId

        val restoredCards = data.cards.map { if (it.id == entry.cardId) entry.cardBefore else it }
        val restoredLogs = data.reviewLogs.filterNot { it.id == entry.logId }
        val restoredSessions = if (sid != null) {
            data.sessions.map { s ->
                if (s.id == sid) {
                    s.copy(
                        gradedCount = entry.sessionCounts.graded,
                        newIntroduced = entry.sessionCounts.new,
                        againCount = entry.sessionCounts.again,
                        passCount = entry.sessionCounts.pass,
                    )
                } else s
            }
        } else data.sessions
        commit(
            data.copy(
                cards = restoredCards,
                reviewLogs = restoredLogs,
                dailyCounters = entry.countersBefore,
                sessions = restoredSessions,
            ),
        )

        gradedCount = entry.sessionCounts.graded
        sessionNew = entry.sessionCounts.new
        sessionReview = entry.sessionCounts.review
        sessionAgain = entry.sessionCounts.again
        sessionPass = entry.sessionCounts.pass
        sessionGradeCounts = entry.sessionGradeCounts
        canUndo = undoStack.isNotEmpty()

        // 统一队列回滚：移除本次评级为该卡登记的学习步重入项。
        sessionQueue.removeForCard(entry.cardId)

        // 被撤销的卡回到当前；评级后顶替上来的那张卡（此刻的 currentCard；
        // 等待态/总结态下为 null）放回统一队列，避免它从会话中丢失。
        val displaced = currentCard
        if (displaced != null && displaced.id != entry.cardId) {
            sessionQueue.requeue(displaced, nowMs())
        }
        currentCard = entry.cardBefore
        flipped = false
        waitDueMs = null
        waitSeconds = 0
        summary = null
        sessionEmpty = false
        speakToken += 1
    }

    // ------------------------------------------------------------------
    // 会话结束 / 总结
    // ------------------------------------------------------------------

    fun requestEndSession() {
        confirm = ConfirmRequest(
            title = copy.endConfirmTitle,
            body = copy.endConfirmBody(gradedCount),
            confirmLabel = copy.endConfirmEnd,
            destructive = false,
        ) { finishSession() }
    }

    private fun finishSession() {
        val now = nowMs()
        val sid = sessionId
        val duration = (now - sessionStartedAt).coerceAtLeast(0L)
        val passRate = if (gradedCount == 0) null else (sessionPass * 100.0 / gradedCount).roundToInt()
        val snapshot = Stats.snapshot(data, now, calendar())
        val nextDue = snapshot.nextDueEpochMs?.let {
            Stats.relativeDueLabel(it, now, language, calendar())
        } ?: "—"

        summary = SessionSummary(
            mode = sessionMode,
            graded = gradedCount,
            newIntroduced = sessionNew,
            reviews = sessionReview,
            again = sessionAgain,
            pass = sessionPass,
            passRate = passRate,
            durationMs = duration,
            streak = snapshot.streakDays,
            nextDueLabel = nextDue,
            mistakeCount = Mistakes.count(data.cards),
        )
        currentCard = null
        flipped = false
        waitSeconds = 0
        waitDueMs = null
        container?.speech?.stop()

        if (sid != null) {
            val ended = data.sessions.map { s ->
                if (s.id == sid) {
                    s.copy(
                        endedAtEpochMs = now,
                        gradedCount = gradedCount,
                        newIntroduced = sessionNew,
                        againCount = sessionAgain,
                        passCount = sessionPass,
                    )
                } else s
            }
            commit(data.copy(sessions = ended), forceFlush = true) // SPEC 10.8：会话结束强制 flush 并等待
        } else {
            container?.saveNow(data)
        }
    }

    /** 总结页「返回今日」。 */
    fun backToToday() {
        sessionActive = false
        sessionEmpty = false
        summary = null
        currentCard = null
        flipped = false
        waitSeconds = 0
        waitDueMs = null
        undoStack.clear()
        canUndo = false
        route = WSRoute.TODAY
        subStack.clear()
    }

    /** 总结页「查看统计」：回到统计页（UI 层负责打开统计看板窗口）。 */
    fun viewStatsFromSummary() {
        sessionActive = false
        summary = null
        currentCard = null
        route = WSRoute.STATS
        subStack.clear()
    }

    /** 总结页「练习错词」：直接以错词模式开新会话。 */
    fun practiceMistakesFromSummary() {
        summary = null
        startMistakeSession(dueOnly = false)
    }

    fun backToDecksFromEmpty() {
        sessionActive = false
        sessionEmpty = false
        summary = null
        route = WSRoute.DECKS
    }

    // ------------------------------------------------------------------
    // TTS 触发（由 UI LaunchedEffect / 按钮调用）
    // ------------------------------------------------------------------

    fun speakCurrentWord() {
        val card = currentCard ?: return
        val ok = container?.speech?.speak(card.word, card.ttsLang) ?: false
        if (!ttsReady) {
            ttsUnavailable = true
            status = copy.ttsUnavailable
        } else if (!ok) {
            // 引擎已初始化但本次提交失败：标记不可用并提示。
            ttsUnavailable = true
            status = copy.ttsUnavailable
        }
    }

    fun speakExample() {
        val card = currentCard ?: return
        speakCardExample(card)
    }

    /**
     * 朗读指定卡片的例句（卡片详情 / 词库子路由没有活动会话，[currentCard] 为 null，
     * 不能复用 [speakExample]）；例句为空时回退朗读该卡主词。
     */
    fun speakCardExample(card: Card) {
        val example = card.exampleEn?.takeIf { it.isNotBlank() }
        if (example == null) {
            speakCardWord(card)
            return
        }
        val ok = container?.speech?.speak(example, "en-US") ?: false
        if (!ok && !ttsReady) {
            ttsUnavailable = true
            status = copy.ttsUnavailable
        }
    }

    /** 单词详情侧窗的重播（主词 + 可选例句）。 */
    fun speakCardWord(card: Card) {
        val ok = container?.speech?.speak(card.word, card.ttsLang) ?: false
        if (!ok && !ttsReady) {
            ttsUnavailable = true
            status = copy.ttsUnavailable
        }
    }

    // ------------------------------------------------------------------
    // 词库 / 卡片重置、清空
    // ------------------------------------------------------------------

    fun requestResetDeck(deck: Deck) {
        confirm = ConfirmRequest(
            title = copy.deckDetailReset,
            body = copy.deckDetailResetConfirm(deck.displayName(language)),
            confirmLabel = copy.confirm,
            destructive = true,
        ) { resetDeckProgress(deck.id) }
    }

    fun resetDeckProgress(deckId: String) {
        val resetCards = data.cards.map { c -> if (c.deckId == deckId) resetCardSrs(c) else c }
        val keptLogs = data.reviewLogs.filterNot { it.deckId == deckId }
        commit(data.copy(cards = resetCards, reviewLogs = keptLogs), forceFlush = true)
        status = copy.statusSaved
    }

    fun resetCardProgress(cardId: String) {
        val resetCards = data.cards.map { c -> if (c.id == cardId) resetCardSrs(c) else c }
        val keptLogs = data.reviewLogs.filterNot { it.cardId == cardId }
        commit(data.copy(cards = resetCards, reviewLogs = keptLogs), forceFlush = true)
        status = copy.statusSaved
    }

    /**
     * 清空重建 IO 任务在途标记（仅主线程访问）。为 true 期间 [data] 仍是重建前的
     * 旧快照，所有保存/强制 flush 必须跳过：重建任务自身已在 IO 线程完成
     * 「删主文件/bak/tmp → 种子 → 原子 save」，旧快照若排队写入会覆盖重建结果。
     */
    private var eraseInProgress = false

    fun requestEraseAll() {
        confirm = ConfirmRequest(
            title = copy.resetAllConfirmTitle,
            body = copy.resetAllConfirmBody,
            confirmLabel = copy.resetAllConfirmButton,
            destructive = true,
        ) { eraseAll() }
    }

    /**
     * 清空全部数据（确认对话框回调）。删除/种子/保存整体在 AppContainer 的单线程 IO
     * 队列上作为一个任务执行，完成后回主线程替换状态（持久化竞态修复，评审 blocker）。
     */
    fun eraseAll() {
        // SPEC 10.9 只读错误态下禁止清空（容器侧同样拒绝），避免删除高版本数据。
        if (unsupportedVersion != null) return
        val app = container
        if (app == null) {
            applyErasedState(WordSpaceData())
            return
        }
        eraseInProgress = true
        app.eraseAllAndReseedAsync { fresh -> applyErasedState(fresh) }
    }

    private fun applyErasedState(fresh: WordSpaceData) {
        eraseInProgress = false
        data = fresh
        sessionActive = false
        sessionEmpty = false
        summary = null
        currentCard = null
        flipped = false
        waitSeconds = 0
        waitDueMs = null
        sessionQueue.reset()
        undoStack.clear()
        canUndo = false
        route = WSRoute.TODAY
        subStack.clear()
        resetImportState()
        importReturnToOnboarding = false
        onboardingStep = 0
        onboardingDeckId = fresh.decks.firstOrNull()?.id ?: ""
        onboardingNewLimit = Settings.DEFAULT_DAILY_NEW
        onboardingVisible = true
        unsupportedVersion = null
        recoveryMessage = null
        status = copy.statusSaved
    }

    private fun resetCardSrs(c: Card): Card = c.copy(
        state = CardState.NEW,
        stepIndex = 0,
        ef = Card.DEFAULT_EF,
        intervalDays = 0.0,
        dueEpochMs = 0L,
        reps = 0,
        lapses = 0,
        againCount = 0,
        goodStreak = 0,
        inMistakeBook = false,
        introducedAtEpochMs = null,
        lastReviewedAtEpochMs = null,
    )

    // ------------------------------------------------------------------
    // 统计 / 列表查询（UI 直接消费）
    // ------------------------------------------------------------------

    fun statsSnapshot(): StatsSnapshot = Stats.snapshot(data, nowMs(), calendar())

    /** 下一张调度态卡片到期的相对文案（今日完成态空态展示）；无未来到期卡返回 null。 */
    fun nextDueRelativeLabel(): String? =
        statsSnapshot().nextDueEpochMs?.let {
            Stats.relativeDueLabel(it, nowMs(), language, calendar())
        }

    fun todayQueueCounts() = QueueBuilder.buildTodayQueue(
        cards = data.cards,
        settings = data.settings,
        counters = data.dailyCounters,
        nowMs = nowMs(),
        calendar = calendar(),
        activeDeckIds = enabledDeckIds(),
    ).counts

    fun mistakeCards(): List<Card> = Mistakes.mistakeCards(data.cards)

    fun mistakeDueCount(): Int = Mistakes.mistakeQueue(data.cards, nowMs(), dueOnly = true).size

    fun recentLogs(cardId: String, limit: Int = 10): List<ReviewLog> =
        data.reviewLogs.filter { it.cardId == cardId }
            .sortedByDescending { it.gradedAtEpochMs }
            .take(limit)

    fun cardById(cardId: String): Card? = data.cards.firstOrNull { it.id == cardId }

    /**
     * 学习页「前后卡栈」背景层的只读预览：当前就绪队列中最优先的前 [depth] 张卡，
     * 来自 [SessionReadyQueue.peekNextIds] 的非破坏排序——不移除队列项、不改变
     * 任何可观察状态。队列 id 在仓库卡片中缺失时跳过；异常退化为空列表
     * （卡栈只是视觉层，绝不能影响学习主流程）。
     */
    fun upcomingStackCards(depth: Int = 2): List<Card> =
        runCatching {
            sessionQueue.peekNextIds(nowMs(), depth).mapNotNull { id ->
                data.cards.firstOrNull { it.id == id }
            }
        }.getOrDefault(emptyList())

    fun deckById(deckId: String): Deck? = data.decks.firstOrNull { it.id == deckId }

    companion object {
        /** 进程级共享状态：主窗口、统计窗口、Subwindow、Activity 返回回调共用。 */
        val shared: StudyController = StudyController()
    }
}
