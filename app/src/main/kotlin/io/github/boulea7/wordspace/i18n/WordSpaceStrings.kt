package io.github.boulea7.wordspace.i18n

import io.github.boulea7.wordspace.core.AppLanguage

/**
 * WordSpace 运行时双语文案（SPEC 第 12 节键表的 Kotlin 落地）。
 *
 * 与模板 `StarterStrings` 同一模式：控制器持有 [AppLanguage]（默认中文），
 * `copy` 随 Compose 状态重组即时切换；Android 资源只保留 `app_name`。
 * 带占位符的文案用 lambda，占位顺序两语一致。
 */
interface WordSpaceCopy {
    // ---- 全局 / 导航 ----
    val appName: String
    val tagline: String
    val confirm: String
    val cancel: String
    val close: String
    val back: String
    val retry: String
    val done: String
    val loading: String
    val on: String
    val off: String
    val otherLanguageName: String
    val statusReady: String
    val statusSaved: String
    val statusLocaleZh: String
    val statusLocaleEn: String
    val navToday: String
    val navDecks: String
    val navMistakes: String
    val navStats: String
    val navSettings: String
    val openStatsWindow: String
    val closeStatsWindow: String
    val a11yTab: (String) -> String
    val a11yProgress: (Int, Int) -> String
    val a11yChart7: (Int) -> String

    // ---- 首次引导 ----
    val obWelcomeBody: String
    val obStart: String
    val obImportFirst: String
    val obStepDeck: String
    val obStepCount: String
    val obStepReady: String
    val obDeckHint: String
    val obNewHint: String
    val obLimitLight: String
    val obLimitRecommended: String
    val obLimitStandard: String
    val obLimitIntensive: String
    val obRecommendedTag: String
    val obBegin: String
    val obBack: String
    /** 引导第三步摘要卡内的四档评级完整说明（含错词本进出规则）。 */
    val obReadyBody: String
    /** 引导第三步摘要卡末尾的离线/隐私/开源信任行。 */
    val obOfflineHelper: String

    // ---- 今日 ----
    val todayTitle: String
    val todayStreak: (Int) -> String
    val todayStreakZero: String
    val todayDueReview: String
    val todayNewWords: String
    val todayMistakeCards: String
    val todayDueHint: (Int) -> String
    val todayProgressLabel: String
    val todayActiveDeck: String
    val todayCaps: (Int, Int, Int, Int) -> String
    val todayStart: String
    val todayResume: (Int) -> String
    val todayPracticeMistakes: (Int) -> String
    val todayOpenStats: String
    val todayEstimate: (Int) -> String
    val todayAllDoneTitle: String
    val todayAllDoneBody: String
    val todayAllDoneMistakes: String
    val todayNextDue: (String) -> String
    val todayLearnNew: String
    val todayNoDecksTitle: String
    val todayNoDecksBody: String
    val todayChooseDecks: String
    val todayAllDecks: String
    val errorDataRestored: String
    val errorDataReset: String
    /** SPEC 10.9：读到更高 schemaVersion 的数据时的只读错误态（error_unknown）。 */
    val errorUnknownTitle: String
    val errorUnknownBody: (foundVersion: Int, currentVersion: Int) -> String
    val errorUnknownStatus: String

    // ---- 学习会话 ----
    val sessionTitle: String
    val sessionProgress: (Int, Int) -> String
    val sessionEnd: String
    val endConfirmTitle: String
    val endConfirmBody: (Int) -> String
    val endConfirmEnd: String
    val endConfirmContinue: String
    val cardHintFlip: String
    val cardHintGrade: String
    val showAnswer: String
    val ipaFormat: (String) -> String
    val a11yCardFront: (word: String, ipa: String) -> String
    val a11yCardBack: (meaning: String) -> String
    val speakWord: String
    val speakExample: String
    val meaningLabel: String
    val exampleLabel: String
    val gradeAgain: String
    val gradeHard: String
    val gradeGood: String
    val gradeEasy: String
    val gradeA11y: (String, String, String) -> String
    val undoLast: String
    val waitTitle: String
    val waitBody: (Int) -> String
    val waitEnd: String
    val ttsUnavailable: String
    val summaryTitle: String
    val summaryGraded: String
    val summaryNew: String
    val summaryReview: String
    val summaryAgain: String
    val summaryPassRate: String
    val summaryDuration: String
    val summaryStreak: (Int) -> String
    val summaryNextDue: String
    val summaryBackToday: String
    val summaryViewStats: String
    val summaryPracticeMistakes: (Int) -> String
    val summaryEmptyTitle: String
    val summaryEmptyBody: String
    val wordDetailTitle: String
    val wordDetailReplay: String

    // ---- 词库 / 详情 / 导入占位 ----
    val decksTitle: String
    val sectionBundled: String
    val sectionImported: String
    val activeBadge: String
    val useDeck: String
    val deckProgressLine: (Int, Int, Int) -> String
    val deckEnable: String
    /** 词库页开关 vs「学习中」徽标的概念说明：开关=今日队列多选，点行=设当前聚焦库（glass P2-5）。 */
    val deckEnableHint: String
    val decksImport: String
    val decksImportHint: String
    val decksBack: String
    val deckDetailCards: (Int) -> String
    val deckDetailSearch: String
    val deckDetailEmptySearch: String
    val deckDetailReset: String
    val deckDetailResetConfirm: (String) -> String
    val cardDetailTitle: String
    val cardDetailState: String
    val stateNew: String
    val stateLearning: String
    val stateReview: String
    val stateRelearning: String
    val cardDetailEf: String
    val cardDetailInterval: String
    val cardDetailDue: String
    val cardDetailLapses: String
    val cardDetailMistake: String
    val cardDetailInBook: String
    val cardDetailNotInBook: String
    val cardDetailRecentLogs: String
    val cardDetailResetCard: String
    val cardDetailNoLogs: String
    val intervalMinShort: (Int) -> String
    val intervalDayShort: (Int) -> String

    // ---- 导入向导（SPEC 12.9）----
    val importTitle: String
    val importChooseFile: String
    val importFileLabel: String
    val importFormat: String
    val importFormatTable: String
    val importFormatAnki: String
    val importEncoding: String
    val importDelimiter: String
    val importDelimiterTab: String
    val importDelimiterComma: String
    val importDelimiterSemicolon: String
    val importDelimiterPipe: String
    val importDeckName: String
    val importPreview: String
    val importRowsTotal: (Int) -> String
    val importRowsValid: (Int) -> String
    val importRowsInvalid: (Int) -> String
    val importRowsSkipped: (Int) -> String
    val importDupInFile: (Int) -> String
    val importDupExisting: (Int) -> String
    val importConfirm: String
    val importRerechoose: String
    val importLoading: String
    val importDefaultDeckName: String
    val importSampleInvalid: String
    val importResultTitle: String
    val importResultImported: (Int) -> String
    val importResultSkipped: (Int) -> String
    val importResultInvalid: (Int) -> String
    val importResultOpen: String
    /** 引导内导入结果屏的主按钮：选中导入库并返回引导第 1 屏继续。 */
    val importResultContinue: String
    val importErrorUnreadable: String
    val importErrorPermission: String
    val importErrorEmpty: String
    val importErrorTooLarge: String
    val importBack: String
    val importFormats: String

    // ---- 错词本 ----
    val mistakesTitle: String
    val mistakesRule: String
    val mistakesCount: (Int) -> String
    val mistakesPracticeDue: (Int) -> String
    val mistakesPracticeAll: (Int) -> String
    val mistakesEmptyTitle: String
    val mistakesEmptyBody: String
    val mistakesDueEmptyTitle: String
    val mistakesDueEmptyBody: String
    val mistakesRemovedToast: String

    // ---- 统计 / 看板 ----
    val statsTitle: String
    val statsWindowTitle: String
    val statsWindowToday: String
    val statsWindowRemaining: String
    val statsWindowGrades: String
    val statsWindowStreak: String
    val statsStreak: String
    val statsTotalStudied: String
    val statsTotalReviews: String
    val statsRetention: String
    val statsRetentionHint: String
    val statsRetentionLowSample: String
    val statsGradeDistribution: String
    val statsLast7: String
    val statsForecast7: String
    val statsDeckProgress: String
    val statsEmptyTitle: String
    val statsEmptyBody: String
    val statsOpenBoard: String
    val statsCloseBoard: String
    val weekdayShort: List<String>
    /** 近 18 周 126 格学习日历热力图标题 / 图例两端文案 / 整图无障碍汇总。 */
    val statsCalendarTitle: String
    val statsCalendarLegendLess: String
    val statsCalendarLegendMore: String
    val a11yCalendarGrid: (activeDays: Int, totalGrades: Int) -> String

    // ---- 设置 ----
    val settingsTitle: String
    val sectionLanguage: String
    val langZh: String
    val langEn: String
    val sectionTts: String
    val autoTts: String
    val ttsRate: String
    val rateSlow: String
    val rateNormal: String
    val rateFast: String
    val ttsTest: String
    val sectionStudy: String
    val newLimit: String
    val reviewLimit: String
    val limitUnit: (Int) -> String
    val sectionDisplay: String
    val reduceTransparency: String
    val largerText: String
    val textStandard: String
    val textLarge: String
    val textXLarge: String
    val reduceMotion: String
    val sectionData: String
    val offlineNote: String
    val settingsImport: String
    /** 设置卡导入组说明：支持格式/编码自动识别 + 导入词库出现在「词库」页（glass P2-14）。 */
    val settingsImportHint: String
    /** 数据导出（SAF CREATE_DOCUMENT）：CSV 主按钮 / 进度 JSON 次按钮 / 说明 / 结果状态。 */
    val exportCsv: String
    val exportJson: String
    val exportHint: String
    val exportCsvDone: String
    val exportJsonDone: String
    val exportFailed: String
    val eraseAll: String
    val resetAllConfirmTitle: String
    val resetAllConfirmBody: String
    val resetAllConfirmButton: String
    val replayOnboarding: String
    /** 设置页「数据管理」分组标题（重看首次引导 / 清空全部数据）。 */
    val sectionDataManage: String
    val about: String
    val version: (String) -> String
    val license: String
    val repo: String
    val a11yDecrease: String
    val a11yIncrease: String

    // ---- 评审修复补充键（键表同步，SPEC 17.H）----
    /** 引导第三步的键盘键位提示（替代 UI 内硬编码字面量）。 */
    val readyKeyHints: String
    /** 语言感知的「标签：值」拼接（ZH 全角冒号 / EN 半角冒号）。 */
    val labelValue: (label: String, value: String) -> String
    /** 词库详情搜索无结果时的清除搜索动作。 */
    val deckDetailClearSearch: String
    /** 单词详情侧窗在无当前卡时的空态文案。 */
    val wordDetailEmpty: String
    /** 数据不可读重置警告条的「重新导入词表」主动作。 */
    val recoveryReimport: String
    /** 导入预览的编码 / 分隔符手动分段选择。 */
    val importChoiceAuto: String
    val importEncodingUtf8: String
    val importEncodingGbk: String
    val importDelimTabShort: String
    val importDelimCommaShort: String
    val importDelimSemicolonShort: String
    val importDelimPipeShort: String
    /** 编码无法识别 / 手动编码重解析仍失败时的预览内错误条。 */
    val importErrorEncoding: String

    // ---- 应用内开源许可 / 法律信息面板（LegalScreen）----
    val legalTitle: String
    val legalPanelEntry: String
    val legalDocApache: String
    val legalDocEcdict: String
    val legalDocNoto: String
    val legalDocPrivacy: String
    val legalOpenRepo: String
    val legalLoadFailed: String
}

object WordSpaceStrings {

    fun forLanguage(language: AppLanguage): WordSpaceCopy =
        if (language == AppLanguage.EN) EN else ZH

    private val ZH: WordSpaceCopy = object : WordSpaceCopy {
        override val appName = "空间单词卡"
        override val tagline = "在空间里，把单词真正记住"
        override val confirm = "确认"
        override val cancel = "取消"
        override val close = "关闭"
        override val back = "返回"
        override val retry = "重试"
        override val done = "完成"
        override val loading = "加载中…"
        override val on = "开"
        override val off = "关"
        override val otherLanguageName = "English"
        override val statusReady = "准备就绪"
        override val statusSaved = "进度已自动保存"
        override val statusLocaleZh = "已切换为简体中文"
        override val statusLocaleEn = "Switched to English"
        override val navToday = "今日"
        override val navDecks = "词库"
        override val navMistakes = "错词本"
        override val navStats = "统计"
        override val navSettings = "设置"
        override val openStatsWindow = "打开统计窗"
        override val closeStatsWindow = "关闭统计窗"
        override val a11yTab: (String) -> String = { label -> "$label 标签页" }
        override val a11yProgress: (Int, Int) -> String = { done, total -> "学习进度 $done，共 $total" }
        override val a11yChart7: (Int) -> String = { max -> "近七天学习柱状图，最高 $max 张" }

        override val obWelcomeBody = "2100 张词卡已经随应用装好——四级核心 1000 张、六级核心 800 张、日常高频 300 张。不用注册账号，应用不联网；你的学习记录只存在这台头显里。"
        override val obStart = "下一步"
        override val obImportFirst = "先导入我的词表"
        override val obStepDeck = "第一步 · 选择词库"
        override val obStepCount = "第二步 · 每日新词"
        override val obStepReady = "第三步 · 开始学习"
        override val obDeckHint = "三个词库都按考试频率和日常使用筛选。默认选中「CET-4 核心词」，适合系统打基础；以后随时能在「词库」里切换、同时启用多个词库。你也可以现在导入自己的 CSV / TSV 词表。"
        override val obNewHint = "选一个你能坚持的量。新词和到期复习排在一起：每张卡都会按你回忆的程度，在合适的时间自动回来——记得越牢，间隔越久。"
        override val obLimitLight = "10 个 · 轻松"
        override val obLimitRecommended = "20 个 · 推荐"
        override val obLimitStandard = "30 个 · 标准"
        override val obLimitIntensive = "50 个 · 冲刺"
        override val obRecommendedTag = "推荐"
        override val obBegin = "开始今日学习"
        override val obBack = "上一步"
        override val obReadyBody = "翻面后按记住的程度选一档：重来（1）完全没记住，1 分钟后再练；困难（2）想了很久才想起，很快会再出现；良好（3）正常回忆，10 分钟后进入下一步；简单（4）一眼认出，4 天后再见。一张卡累计两次「重来」会自动进入错词本，连续三次通过就自动移出。"
        override val obOfflineHelper = "全程离线 · 无登录 · 无广告 · 开源（Apache-2.0）"

        override val todayTitle = "今日"
        override val todayStreak: (Int) -> String = { days -> "连续学习 $days 天" }
        override val todayStreakZero = "今天开始第一天"
        override val todayDueReview = "到期复习"
        override val todayNewWords = "今日新词"
        override val todayMistakeCards = "错词"
        override val todayDueHint: (Int) -> String = { n -> "到期 $n" }
        override val todayProgressLabel = "今日进度"
        override val todayActiveDeck = "当前词库"
        override val todayCaps: (Int, Int, Int, Int) -> String = { new, newCap, review, reviewCap ->
            "新词 $new/$newCap · 复习 $review/$reviewCap"
        }
        override val todayStart = "开始今日学习"
        override val todayResume: (Int) -> String = { n -> "继续学习（剩余 $n 张）" }
        override val todayPracticeMistakes: (Int) -> String = { n -> "练习错词（$n）" }
        override val todayOpenStats = "打开实时统计窗"
        override val todayEstimate: (Int) -> String = { minutes -> "预计约 $minutes 分钟" }
        override val todayAllDoneTitle = "今日任务已完成"
        override val todayAllDoneBody = "新词和到期复习都已完成。下一张卡片会按记忆节奏到期，也可以现在练习错词。"
        override val todayAllDoneMistakes = "去错词本看看"
        override val todayNextDue: (String) -> String = { label -> "下一张卡片 $label 到期" }
        override val todayLearnNew = "学新词"
        override val todayNoDecksTitle = "没有启用的词库"
        override val todayNoDecksBody = "当前没有参与今日学习的词库。请在词库页启用一个词库，或导入自己的 CSV / TSV 词表。"
        override val todayChooseDecks = "去词库选择"
        override val todayAllDecks = "全部词库"
        override val errorDataRestored = "主数据文件损坏，已从备份恢复。"
        override val errorDataReset = "数据无法读取，已创建新的空库；损坏文件已留存。"
        override val errorUnknownTitle = "数据版本不受支持"
        override val errorUnknownBody: (foundVersion: Int, currentVersion: Int) -> String = { found, current ->
            "数据由更新版本的 WordSpace 写入（数据版本 v$found，本应用支持到 v$current）。" +
                "为避免新版本数据被覆盖损坏，已进入只读模式。请升级到最新版 WordSpace 后重试。"
        }
        override val errorUnknownStatus = "数据版本过高，已进入只读模式"

        override val sessionTitle = "学习"
        override val sessionProgress: (Int, Int) -> String = { done, total -> "$done / $total" }
        override val sessionEnd = "结束"
        override val endConfirmTitle = "结束本次学习？"
        override val endConfirmBody: (Int) -> String = { graded -> "本次已评级 $graded 张，所有进度已保存。" }
        override val endConfirmEnd = "结束并查看总结"
        override val endConfirmContinue = "继续学习"
        override val cardHintFlip = "注视卡片高亮后捏合翻面，也可以点「显示答案」"
        override val cardHintGrade = "翻面后选择记忆程度"
        override val showAnswer = "显示答案"
        override val ipaFormat: (String) -> String = { ipa -> "/$ipa/" }
        override val a11yCardFront: (word: String, ipa: String) -> String = { word, ipa ->
            if (ipa.isBlank()) "单词卡片：$word。注视或聚焦后捏合翻面。"
            else "单词卡片：$word，音标 $ipa。注视或聚焦后捏合翻面。"
        }
        override val a11yCardBack: (meaning: String) -> String = { meaning -> "释义卡片：$meaning。" }
        override val speakWord = "朗读单词"
        override val speakExample = "朗读例句"
        override val meaningLabel = "释义"
        override val exampleLabel = "例句"
        override val gradeAgain = "重来"
        override val gradeHard = "困难"
        override val gradeGood = "良好"
        override val gradeEasy = "简单"
        override val gradeA11y: (String, String, String) -> String = { grade, interval, key -> "$grade，$interval，快捷键 $key" }
        override val undoLast = "撤销上一次评级"
        override val waitTitle = "学习步等待"
        override val waitBody: (Int) -> String = { seconds -> "这张卡进入短复习步，$seconds 秒后自动回来。" }
        override val waitEnd = "结束本次"
        override val ttsUnavailable = "系统语音不可用：请在系统设置中安装离线语音数据。"
        override val summaryTitle = "本次学习总结"
        override val summaryGraded = "评级卡片"
        override val summaryNew = "新学单词"
        override val summaryReview = "复习卡片"
        override val summaryAgain = "重来次数"
        override val summaryPassRate = "通过比例"
        override val summaryDuration = "学习时长"
        override val summaryStreak: (Int) -> String = { days -> "连续学习 $days 天" }
        override val summaryNextDue = "下一张到期"
        override val summaryBackToday = "返回今日"
        override val summaryViewStats = "查看统计"
        override val summaryPracticeMistakes: (Int) -> String = { n -> "练习错词（$n）" }
        override val summaryEmptyTitle = "没有可学习的卡片"
        override val summaryEmptyBody = "当前没有到期卡片。可以导入新词表，或稍后再来。"
        override val wordDetailTitle = "单词详情"
        override val wordDetailReplay = "重播发音"

        override val decksTitle = "词库"
        override val sectionBundled = "内置词库"
        override val sectionImported = "我导入的词库"
        override val activeBadge = "学习中"
        override val useDeck = "使用此词库"
        override val deckProgressLine: (Int, Int, Int) -> String = { learned, total, due -> "已学 $learned/$total · 到期 $due" }
        override val deckEnable = "加入今日学习"
        override val deckEnableHint = "右侧开关决定哪些词库进入今日学习（可同时开多个）；点词库行进入详情，可把某个词库设为当前聚焦词库。"
        override val decksImport = "导入词表"
        override val decksImportHint = "支持 CSV、TSV、Anki 纯文本；自动识别编码与分隔符"
        override val decksBack = "返回词库"
        override val deckDetailCards: (Int) -> String = { n -> "$n 张卡片" }
        override val deckDetailSearch = "搜索单词或释义"
        override val deckDetailEmptySearch = "没有匹配的卡片"
        override val deckDetailReset = "重置本词库进度"
        override val deckDetailResetConfirm: (String) -> String = { name ->
            "重置「$name」的全部学习进度？卡片内容保留，相关统计记录会清除。"
        }
        override val cardDetailTitle = "卡片详情"
        override val cardDetailState = "学习状态"
        override val stateNew = "未学习"
        override val stateLearning = "学习中（1/10 分钟步）"
        override val stateReview = "复习中"
        override val stateRelearning = "重学中"
        override val cardDetailEf = "难度系数 EF"
        override val cardDetailInterval = "当前间隔"
        override val cardDetailDue = "下次到期"
        override val cardDetailLapses = "重来次数"
        override val cardDetailMistake = "错词本状态"
        override val cardDetailInBook = "在错词本中"
        override val cardDetailNotInBook = "不在错词本"
        override val cardDetailRecentLogs = "最近评级"
        override val cardDetailResetCard = "重置此卡进度"
        override val cardDetailNoLogs = "还没有评级记录"
        override val intervalMinShort: (Int) -> String = { n -> "$n 分钟" }
        override val intervalDayShort: (Int) -> String = { n -> "$n 天" }

        override val importTitle = "导入词表"
        override val importChooseFile = "选择 CSV / TSV / TXT 文件"
        override val importFileLabel = "文件"
        override val importFormat = "识别格式"
        override val importFormatTable = "表格（CSV/TSV）"
        override val importFormatAnki = "Anki 纯文本"
        override val importEncoding = "编码"
        override val importDelimiter = "分隔符"
        override val importDelimiterTab = "制表符 Tab"
        override val importDelimiterComma = "逗号 ,"
        override val importDelimiterSemicolon = "分号 ;"
        override val importDelimiterPipe = "竖线 |"
        override val importDeckName = "词库名称"
        override val importPreview = "预览（前 10 行）"
        override val importRowsTotal: (Int) -> String = { n -> "共 $n 行" }
        override val importRowsValid: (Int) -> String = { n -> "可导入 $n 条" }
        override val importRowsInvalid: (Int) -> String = { n -> "无效 $n 条" }
        override val importRowsSkipped: (Int) -> String = { n -> "跳过 $n 条" }
        override val importDupInFile: (Int) -> String = { n -> "文件内重复 $n 条（仅保留第一条）" }
        override val importDupExisting: (Int) -> String = { n -> "与已有词库重复 $n 个（仍会导入到新词库）" }
        override val importConfirm = "确认导入"
        override val importRerechoose = "重新选择文件"
        override val importLoading = "正在读取并解析文件…"
        override val importDefaultDeckName = "导入词库"
        override val importSampleInvalid = "无效行"
        override val importResultTitle = "导入完成"
        override val importResultImported: (Int) -> String = { n -> "已导入 $n 张卡片" }
        override val importResultSkipped: (Int) -> String = { n -> "跳过重复 $n 条" }
        override val importResultInvalid: (Int) -> String = { n -> "跳过无效行 $n 条" }
        override val importResultOpen = "查看词库"
        override val importResultContinue = "使用这个词库并继续"
        override val importErrorUnreadable = "文件无法读取，请重新选择。"
        override val importErrorPermission = "无法访问该文件，请在系统文件选择器中重新选择并授权。"
        override val importErrorEmpty = "没有解析到有效卡片，请检查文件格式与内容。"
        override val importErrorTooLarge = "文件过大：上限 5 MB、20,000 行。"
        override val importBack = "返回词库"
        override val importFormats = "支持 CSV（逗号）、TSV（制表符）、分号/竖线分隔与 Anki Notes in Plain Text；自动识别编码与分隔符，单文件 ≤ 5 MB、≤ 20,000 行。"

        override val mistakesTitle = "错词本"
        override val mistakesRule = "规则：一张卡累计被评「重来」2 次进入错词本；进入后连续 3 次评为困难/良好/简单即移出。"
        override val mistakesCount: (Int) -> String = { n -> "$n 张错词" }
        override val mistakesPracticeDue: (Int) -> String = { n -> "练习到期错词（$n）" }
        override val mistakesPracticeAll: (Int) -> String = { n -> "练习全部错词（$n）" }
        override val mistakesEmptyTitle = "错词本是空的"
        override val mistakesEmptyBody = "学习时被评「重来」两次的卡片会自动进入这里，方便集中攻克。"
        override val mistakesDueEmptyTitle = "今天没有到期错词"
        override val mistakesDueEmptyBody = "可以练习全部错词，或继续今日学习。"
        override val mistakesRemovedToast = "连续通过 3 次，已移出错词本"

        override val statsTitle = "统计"
        override val statsWindowTitle = "实时学习看板"
        override val statsWindowToday = "今日已评"
        override val statsWindowRemaining = "剩余可学"
        override val statsWindowGrades = "本轮评级"
        override val statsWindowStreak = "连续天数"
        override val statsStreak = "连续学习（天）"
        override val statsTotalStudied = "累计学习卡片"
        override val statsTotalReviews = "累计评级"
        override val statsRetention = "近 30 天保持率"
        override val statsRetentionHint = "近 30 天复习中未评「重来」的比例"
        override val statsRetentionLowSample = "样本不足（少于 20 次）"
        override val statsGradeDistribution = "评级分布"
        override val statsLast7 = "近 7 天评级"
        override val statsForecast7 = "未来 7 天到期预测"
        override val statsDeckProgress = "词库进度"
        override val statsEmptyTitle = "还没有统计数据"
        override val statsEmptyBody = "完成第一次学习后，这里会出现你的复习记录。"
        override val statsOpenBoard = "在独立窗口打开看板"
        override val statsCloseBoard = "关闭看板窗口"
        override val weekdayShort = listOf("一", "二", "三", "四", "五", "六", "日")
        override val statsCalendarTitle = "近 18 周学习日历"
        override val statsCalendarLegendLess = "少"
        override val statsCalendarLegendMore = "多"
        override val a11yCalendarGrid: (Int, Int) -> String = { activeDays, totalGrades ->
            "近 18 周 126 天中 $activeDays 天有学习记录，共 $totalGrades 次评级"
        }

        override val settingsTitle = "设置"
        override val sectionLanguage = "语言"
        override val langZh = "简体中文"
        override val langEn = "English"
        override val sectionTts = "发音"
        override val autoTts = "卡片出现时自动朗读单词"
        override val ttsRate = "朗读语速"
        override val rateSlow = "慢（0.8×）"
        override val rateNormal = "标准（1.0×）"
        override val rateFast = "快（1.2×）"
        override val ttsTest = "试听发音"
        override val sectionStudy = "学习节奏"
        override val newLimit = "每日新词上限"
        override val reviewLimit = "每日复习上限"
        override val limitUnit: (Int) -> String = { n -> "$n 个/天" }
        override val sectionDisplay = "显示与无障碍"
        override val reduceTransparency = "减少透明度（实底界面）"
        override val largerText = "更大文字"
        override val textStandard = "标准（1.0×）"
        override val textLarge = "较大（1.15×）"
        override val textXLarge = "特大（1.3×）"
        override val reduceMotion = "减少动效"
        override val sectionData = "数据与隐私"
        override val offlineNote = "所有数据只保存在本设备；应用不联网、不登录、不收集数据。"
        override val settingsImport = "导入词表"
        override val settingsImportHint = "支持 CSV、TSV 与 Anki 纯文本词表，自动识别编码和分隔符；导入的词库会出现在「词库」页。"
        override val exportCsv = "导出学习数据（CSV）"
        override val exportJson = "导出进度 JSON"
        override val exportHint = "导出文件通过系统文件选择器保存到你指定的位置，无需存储权限。CSV 含单词、音标、词性、释义、词库、进度与到期时间；JSON 含完整卡片、复习日志与设置。"
        override val exportCsvDone = "学习数据 CSV 已导出"
        override val exportJsonDone = "进度 JSON 已导出"
        override val exportFailed = "导出失败，请重试"
        override val eraseAll = "清空全部数据"
        override val resetAllConfirmTitle = "清空全部数据？"
        override val resetAllConfirmBody = "将删除全部学习记录、设置和导入的词库；内置词库恢复为初始状态。此操作不可撤销。"
        override val resetAllConfirmButton = "全部清空"
        override val replayOnboarding = "重新查看首次引导"
        override val sectionDataManage = "数据管理"
        override val about = "关于"
        override val version: (String) -> String = { v -> "版本 $v" }
        override val license = "开源许可：Apache License 2.0"
        override val repo = "源代码仓库：github.com/Boulea7/wordspace-xr"
        override val a11yDecrease = "减少"
        override val a11yIncrease = "增加"

        override val readyKeyHints = "键盘快捷键：空格翻面 · 1–4 评级 · R 重播 · Esc 返回"
        override val labelValue: (label: String, value: String) -> String = { label, value -> "$label：$value" }
        override val deckDetailClearSearch = "清除搜索词"
        override val wordDetailEmpty = "当前没有打开的学习卡，进入学习会话后这里会显示单词详情。"
        override val recoveryReimport = "重新导入词表"
        override val importChoiceAuto = "自动"
        override val importEncodingUtf8 = "UTF-8"
        override val importEncodingGbk = "GBK"
        override val importDelimTabShort = "Tab"
        override val importDelimCommaShort = ","
        override val importDelimSemicolonShort = ";"
        override val importDelimPipeShort = "|"
        override val importErrorEncoding = "编码无法识别或所选编码解析异常，请手动选择 UTF-8 / GBK 后重试。"

        override val legalTitle = "开源许可与法律信息"
        override val legalPanelEntry = "开源许可 · 隐私 · 署名"
        override val legalDocApache = "Apache License 2.0 · 应用代码"
        override val legalDocEcdict = "ECDICT 词库数据 · MIT"
        override val legalDocNoto = "Noto Sans SC 字体 · SIL OFL 1.1"
        override val legalDocPrivacy = "隐私政策"
        override val legalOpenRepo = "在 GitHub 查看源代码"
        override val legalLoadFailed = "法律文本读取失败"
    }

    private val EN: WordSpaceCopy = object : WordSpaceCopy {
        override val appName = "WordSpace"
        override val tagline = "Words that stick — in your own spatial study room."
        override val confirm = "Confirm"
        override val cancel = "Cancel"
        override val close = "Close"
        override val back = "Back"
        override val retry = "Retry"
        override val done = "Done"
        override val loading = "Loading…"
        override val on = "On"
        override val off = "Off"
        override val otherLanguageName = "中文"
        override val statusReady = "Ready"
        override val statusSaved = "Progress saved automatically"
        override val statusLocaleZh = "已切换为简体中文"
        override val statusLocaleEn = "Switched to English"
        override val navToday = "Today"
        override val navDecks = "Decks"
        override val navMistakes = "Mistakes"
        override val navStats = "Stats"
        override val navSettings = "Settings"
        override val openStatsWindow = "Open stats window"
        override val closeStatsWindow = "Close stats window"
        override val a11yTab: (String) -> String = { label -> "$label tab" }
        override val a11yProgress: (Int, Int) -> String = { done, total -> "Study progress $done of $total" }
        override val a11yChart7: (Int) -> String = { max -> "Last 7 days study bar chart, max $max cards" }

        override val obWelcomeBody = "2,100 word cards come built in — 1,000 CET-4 core words, 800 CET-6 core words and 300 everyday words. No account and no internet connection; your progress stays on this headset."
        override val obStart = "Continue"
        override val obImportFirst = "Import my own list first"
        override val obStepDeck = "Step 1 · Choose a deck"
        override val obStepCount = "Step 2 · New words per day"
        override val obStepReady = "Step 3 · Start studying"
        override val obDeckHint = "The three decks are built from exam frequency and everyday usage. CET-4 Core is selected by default — a good place to start. You can switch decks or enable several at any time in Decks. You can also import your own CSV / TSV list right now."
        override val obNewHint = "Choose a pace you can keep. New words and due reviews are scheduled together: each card comes back at the right moment based on how well you remembered it — the stronger the memory, the longer the gap."
        override val obLimitLight = "10 · Light"
        override val obLimitRecommended = "20 · Recommended"
        override val obLimitStandard = "30 · Standard"
        override val obLimitIntensive = "50 · Intensive"
        override val obRecommendedTag = "Recommended"
        override val obBegin = "Start today's session"
        override val obBack = "Back"
        override val obReadyBody = "After flipping, rate how well you remembered: Again (1) — you did not remember it, back in under a minute; Hard (2) — you struggled, it returns soon; Good (3) — you recalled it normally, next step in 10 minutes; Easy (4) — you knew it instantly, back in 4 days. Two Again grades send a card to your Mistake book; three consecutive passes move it out."
        override val obOfflineHelper = "Fully offline · No sign-in · No ads · Open source (Apache-2.0)"

        override val todayTitle = "Today"
        override val todayStreak: (Int) -> String = { days -> "$days-day streak" }
        override val todayStreakZero = "Start your first day today"
        override val todayDueReview = "Due reviews"
        override val todayNewWords = "New words"
        override val todayMistakeCards = "Mistakes"
        override val todayDueHint: (Int) -> String = { n -> "$n due" }
        override val todayProgressLabel = "Today's progress"
        override val todayActiveDeck = "Active deck"
        override val todayCaps: (Int, Int, Int, Int) -> String = { new, newCap, review, reviewCap ->
            "New $new/$newCap · Reviews $review/$reviewCap"
        }
        override val todayStart = "Start today's session"
        override val todayResume: (Int) -> String = { n -> "Resume ($n cards left)" }
        override val todayPracticeMistakes: (Int) -> String = { n -> "Practice mistakes ($n)" }
        override val todayOpenStats = "Open live stats window"
        override val todayEstimate: (Int) -> String = { minutes -> "About $minutes min" }
        override val todayAllDoneTitle = "Today's goals complete"
        override val todayAllDoneBody = "All new words and due reviews are done. The next card returns on its schedule, or practice mistakes now."
        override val todayAllDoneMistakes = "Open mistake book"
        override val todayNextDue: (String) -> String = { label -> "Next card due $label" }
        override val todayLearnNew = "Learn new words"
        override val todayNoDecksTitle = "No deck enabled"
        override val todayNoDecksBody = "No deck is included in today's study. Enable a deck in Decks, or import your own CSV / TSV list."
        override val todayChooseDecks = "Choose decks"
        override val todayAllDecks = "All decks"
        override val errorDataRestored = "Main data file was corrupted; restored from backup."
        override val errorDataReset = "Data unreadable; a fresh library was created and the corrupt file kept."
        override val errorUnknownTitle = "Unsupported data version"
        override val errorUnknownBody: (foundVersion: Int, currentVersion: Int) -> String = { found, current ->
            "This data was written by a newer WordSpace (data schema v$found; this app supports up to v$current). " +
                "To avoid overwriting the newer data, the app is in read-only mode. Please upgrade WordSpace and retry."
        }
        override val errorUnknownStatus = "Newer data version; read-only mode"

        override val sessionTitle = "Study"
        override val sessionProgress: (Int, Int) -> String = { done, total -> "$done / $total" }
        override val sessionEnd = "End"
        override val endConfirmTitle = "End this session?"
        override val endConfirmBody: (Int) -> String = { graded -> "$graded cards graded this session; all progress is saved." }
        override val endConfirmEnd = "End and see summary"
        override val endConfirmContinue = "Keep studying"
        override val cardHintFlip = "Look at the card until it highlights, then pinch — or tap Show answer"
        override val cardHintGrade = "Rate your recall after flipping"
        override val showAnswer = "Show answer"
        override val ipaFormat: (String) -> String = { ipa -> "/$ipa/" }
        override val a11yCardFront: (word: String, ipa: String) -> String = { word, ipa ->
            if (ipa.isBlank()) "Word card: $word. Look or focus, then pinch to flip."
            else "Word card: $word, $ipa. Look or focus, then pinch to flip."
        }
        override val a11yCardBack: (meaning: String) -> String = { meaning -> "Meaning card: $meaning." }
        override val speakWord = "Pronounce word"
        override val speakExample = "Read example sentence"
        override val meaningLabel = "Meaning"
        override val exampleLabel = "Example"
        override val gradeAgain = "Again"
        override val gradeHard = "Hard"
        override val gradeGood = "Good"
        override val gradeEasy = "Easy"
        override val gradeA11y: (String, String, String) -> String = { grade, interval, key -> "$grade, $interval, shortcut $key" }
        override val undoLast = "Undo last grade"
        override val waitTitle = "Learning-step wait"
        override val waitBody: (Int) -> String = { seconds -> "This card is in a short learning step and returns in $seconds seconds." }
        override val waitEnd = "End session"
        override val ttsUnavailable = "System TTS unavailable: install offline voice data in system settings."
        override val summaryTitle = "Session summary"
        override val summaryGraded = "Cards graded"
        override val summaryNew = "New words"
        override val summaryReview = "Reviews"
        override val summaryAgain = "Again count"
        override val summaryPassRate = "Pass rate"
        override val summaryDuration = "Study time"
        override val summaryStreak: (Int) -> String = { days -> "$days-day streak" }
        override val summaryNextDue = "Next due"
        override val summaryBackToday = "Back to Today"
        override val summaryViewStats = "View statistics"
        override val summaryPracticeMistakes: (Int) -> String = { n -> "Practice mistakes ($n)" }
        override val summaryEmptyTitle = "No cards to study"
        override val summaryEmptyBody = "No cards are due. Import a list or come back later."
        override val wordDetailTitle = "Word detail"
        override val wordDetailReplay = "Replay pronunciation"

        override val decksTitle = "Decks"
        override val sectionBundled = "Bundled decks"
        override val sectionImported = "Imported decks"
        override val activeBadge = "Active"
        override val useDeck = "Use this deck"
        override val deckProgressLine: (Int, Int, Int) -> String = { learned, total, due -> "$learned/$total learned · $due due" }
        override val deckEnable = "Include in today's study"
        override val deckEnableHint = "The switches choose which decks join today's study — you can enable several at once. Tap a deck row for details and to set the active deck."
        override val decksImport = "Import list"
        override val decksImportHint = "CSV, TSV and Anki plain text; encoding and delimiter auto-detected"
        override val decksBack = "Back to decks"
        override val deckDetailCards: (Int) -> String = { n -> "$n cards" }
        override val deckDetailSearch = "Search word or meaning"
        override val deckDetailEmptySearch = "No matching cards"
        override val deckDetailReset = "Reset deck progress"
        override val deckDetailResetConfirm: (String) -> String = { name ->
            "Reset all progress for \"$name\"? Card content is kept; related history is cleared."
        }
        override val cardDetailTitle = "Card detail"
        override val cardDetailState = "Status"
        override val stateNew = "New"
        override val stateLearning = "Learning (1/10 min steps)"
        override val stateReview = "Review"
        override val stateRelearning = "Relearning"
        override val cardDetailEf = "Ease factor"
        override val cardDetailInterval = "Current interval"
        override val cardDetailDue = "Next due"
        override val cardDetailLapses = "Again count"
        override val cardDetailMistake = "Mistake book status"
        override val cardDetailInBook = "In mistake book"
        override val cardDetailNotInBook = "Not in mistake book"
        override val cardDetailRecentLogs = "Recent reviews"
        override val cardDetailResetCard = "Reset card progress"
        override val cardDetailNoLogs = "No reviews yet"
        override val intervalMinShort: (Int) -> String = { n -> "$n min" }
        override val intervalDayShort: (Int) -> String = { n -> "$n d" }

        override val importTitle = "Import deck"
        override val importChooseFile = "Choose a CSV / TSV / TXT file"
        override val importFileLabel = "File"
        override val importFormat = "Detected format"
        override val importFormatTable = "Table (CSV/TSV)"
        override val importFormatAnki = "Anki plain text"
        override val importEncoding = "Encoding"
        override val importDelimiter = "Delimiter"
        override val importDelimiterTab = "Tab"
        override val importDelimiterComma = "Comma (,)"
        override val importDelimiterSemicolon = "Semicolon (;)"
        override val importDelimiterPipe = "Pipe (|)"
        override val importDeckName = "Deck name"
        override val importPreview = "Preview (first 10 rows)"
        override val importRowsTotal: (Int) -> String = { n -> "$n rows total" }
        override val importRowsValid: (Int) -> String = { n -> "$n valid" }
        override val importRowsInvalid: (Int) -> String = { n -> "$n invalid" }
        override val importRowsSkipped: (Int) -> String = { n -> "$n skipped" }
        override val importDupInFile: (Int) -> String = { n -> "$n in-file duplicates (first kept)" }
        override val importDupExisting: (Int) -> String = { n -> "$n duplicates of existing cards (still imported into the new deck)" }
        override val importConfirm = "Import"
        override val importRerechoose = "Choose another file"
        override val importLoading = "Reading and parsing the file…"
        override val importDefaultDeckName = "Imported deck"
        override val importSampleInvalid = "Invalid row"
        override val importResultTitle = "Import complete"
        override val importResultImported: (Int) -> String = { n -> "Imported $n cards" }
        override val importResultSkipped: (Int) -> String = { n -> "Skipped $n duplicates" }
        override val importResultInvalid: (Int) -> String = { n -> "Skipped $n invalid rows" }
        override val importResultOpen = "View deck"
        override val importResultContinue = "Use this deck and continue"
        override val importErrorUnreadable = "Cannot read the file. Please choose it again."
        override val importErrorPermission = "Cannot access the file. Choose it again and grant access in the system picker."
        override val importErrorEmpty = "No valid cards parsed. Check the file format and content."
        override val importErrorTooLarge = "File too large: limit 5 MB / 20,000 rows."
        override val importBack = "Back to decks"
        override val importFormats = "CSV (comma), TSV (tab), semicolon/pipe separated and Anki Notes in Plain Text; encoding and delimiter auto-detected; up to 5 MB / 20,000 rows per file."

        override val mistakesTitle = "Mistake book"
        override val mistakesRule = "Rule: a card enters after 2 Again grades; it leaves after 3 consecutive passes (Hard/Good/Easy)."
        override val mistakesCount: (Int) -> String = { n -> "$n mistake cards" }
        override val mistakesPracticeDue: (Int) -> String = { n -> "Practice due mistakes ($n)" }
        override val mistakesPracticeAll: (Int) -> String = { n -> "Practice all mistakes ($n)" }
        override val mistakesEmptyTitle = "Mistake book is empty"
        override val mistakesEmptyBody = "Cards graded Again twice appear here automatically for focused review."
        override val mistakesDueEmptyTitle = "No mistake cards due today"
        override val mistakesDueEmptyBody = "Practice all mistakes, or continue today's session."
        override val mistakesRemovedToast = "Removed after 3 consecutive passes"

        override val statsTitle = "Statistics"
        override val statsWindowTitle = "Live study board"
        override val statsWindowToday = "Graded today"
        override val statsWindowRemaining = "Remaining"
        override val statsWindowGrades = "Session grades"
        override val statsWindowStreak = "Streak"
        override val statsStreak = "Day streak"
        override val statsTotalStudied = "Total cards studied"
        override val statsTotalReviews = "Total reviews"
        override val statsRetention = "Retention (30 days)"
        override val statsRetentionHint = "Share of reviews in last 30 days not graded Again"
        override val statsRetentionLowSample = "Not enough samples (fewer than 20)"
        override val statsGradeDistribution = "Grade distribution"
        override val statsLast7 = "Last 7 days"
        override val statsForecast7 = "Next 7 days due forecast"
        override val statsDeckProgress = "Deck progress"
        override val statsEmptyTitle = "No statistics yet"
        override val statsEmptyBody = "Your review history will appear after your first session."
        override val statsOpenBoard = "Open board in a separate window"
        override val statsCloseBoard = "Close board window"
        override val weekdayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        override val statsCalendarTitle = "Last 18 weeks"
        override val statsCalendarLegendLess = "Less"
        override val statsCalendarLegendMore = "More"
        override val a11yCalendarGrid: (Int, Int) -> String = { activeDays, totalGrades ->
            "Study calendar: $activeDays of 126 days active, $totalGrades grades in total"
        }

        override val settingsTitle = "Settings"
        override val sectionLanguage = "Language"
        override val langZh = "简体中文"
        override val langEn = "English"
        override val sectionTts = "Pronunciation"
        override val autoTts = "Auto-speak word when a card appears"
        override val ttsRate = "Speech rate"
        override val rateSlow = "Slow (0.8×)"
        override val rateNormal = "Normal (1.0×)"
        override val rateFast = "Fast (1.2×)"
        override val ttsTest = "Test pronunciation"
        override val sectionStudy = "Study pace"
        override val newLimit = "Daily new-word limit"
        override val reviewLimit = "Daily review limit"
        override val limitUnit: (Int) -> String = { n -> "$n/day" }
        override val sectionDisplay = "Display & accessibility"
        override val reduceTransparency = "Reduce transparency (opaque surfaces)"
        override val largerText = "Larger text"
        override val textStandard = "Standard (1.0×)"
        override val textLarge = "Large (1.15×)"
        override val textXLarge = "Extra large (1.3×)"
        override val reduceMotion = "Reduce motion"
        override val sectionData = "Data & privacy"
        override val offlineNote = "All data stays on this device. The app is offline, has no login and collects no data."
        override val settingsImport = "Import a list"
        override val settingsImportHint = "Supports CSV, TSV and plain-text Anki lists; encoding and delimiters are detected automatically. Imported decks appear in Decks."
        override val exportCsv = "Export learning data (CSV)"
        override val exportJson = "Export progress JSON"
        override val exportHint = "Save the file to any location you choose with the system file picker — no storage permission needed. CSV includes words, phonetics, parts of speech, meanings, decks, progress and due dates; JSON includes full cards, review logs and settings."
        override val exportCsvDone = "Learning data CSV exported"
        override val exportJsonDone = "Progress JSON exported"
        override val exportFailed = "Export failed, please try again"
        override val eraseAll = "Erase all data"
        override val resetAllConfirmTitle = "Erase all data?"
        override val resetAllConfirmBody = "All progress, settings and imported decks will be deleted; bundled decks reset. This cannot be undone."
        override val resetAllConfirmButton = "Erase everything"
        override val replayOnboarding = "Replay first-run guide"
        override val sectionDataManage = "Data management"
        override val about = "About"
        override val version: (String) -> String = { v -> "Version $v" }
        override val license = "Open source: Apache License 2.0"
        override val repo = "Source: github.com/Boulea7/wordspace-xr"
        override val a11yDecrease = "Decrease"
        override val a11yIncrease = "Increase"

        override val readyKeyHints = "Keyboard: Space flip · 1–4 grade · R replay · Esc back"
        override val labelValue: (label: String, value: String) -> String = { label, value -> "$label: $value" }
        override val deckDetailClearSearch = "Clear search"
        override val wordDetailEmpty = "No active study card yet. Open a study session to see word details here."
        override val recoveryReimport = "Re-import deck"
        override val importChoiceAuto = "Auto"
        override val importEncodingUtf8 = "UTF-8"
        override val importEncodingGbk = "GBK"
        override val importDelimTabShort = "Tab"
        override val importDelimCommaShort = ","
        override val importDelimSemicolonShort = ";"
        override val importDelimPipeShort = "|"
        override val importErrorEncoding = "Encoding not recognized or the selected encoding failed. Choose UTF-8 / GBK manually and retry."

        override val legalTitle = "Licenses & legal"
        override val legalPanelEntry = "Licenses, privacy & credits"
        override val legalDocApache = "Apache License 2.0 · app code"
        override val legalDocEcdict = "ECDICT deck data · MIT"
        override val legalDocNoto = "Noto Sans SC font · SIL OFL 1.1"
        override val legalDocPrivacy = "Privacy policy"
        override val legalOpenRepo = "View source on GitHub"
        override val legalLoadFailed = "Legal text unavailable"
    }
}
