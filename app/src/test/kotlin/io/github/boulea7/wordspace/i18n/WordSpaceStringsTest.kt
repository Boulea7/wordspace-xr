package io.github.boulea7.wordspace.i18n

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 双语键表齐全性守卫（SPEC 17.H）。
 *
 * [WordSpaceCopy] 是一个 263 成员的文案端口：早期它是 263 参的数据类，
 * HotSpot 因方法签名参数槽超过 255 直接抛 ClassFormatError，JVM/Robolectric
 * 测试一旦触碰 `controller.copy` 就无法加载该类（Android ART / D8 不受此
 * HotSpot 限制）。现在它是同名 interface，ZH/EN 是两个匿名实现，属性名与
 * 全部文案保持不变，JVM 截图测试可以真实渲染双语文案。
 *
 * 这里仍做源码级键对齐检查：
 * 1. 接口声明的每个 `val key` 都必须在 ZH 与 EN 两个匿名对象中以 `override val key =` 赋值
 *    （Kotlin 接口 + 匿名对象本身也在编译期强制两语都实现全部成员）；
 * 2. 关键导入/空态键在两语块中都有非空文案；
 * 3. 已移除的占位键不得残留。
 */
class WordSpaceStringsTest {

    private val source: String by lazy {
        val candidates = listOf(
            File("src/main/kotlin/io/github/boulea7/wordspace/i18n/WordSpaceStrings.kt"),
            File("app/src/main/kotlin/io/github/boulea7/wordspace/i18n/WordSpaceStrings.kt"),
        )
        val file = candidates.first { it.exists() }
        file.readText(Charsets.UTF_8)
    }

    @Test
    fun everyCopyFieldIsAssignedInBothLocales() {
        val fieldNames = Regex("""^\s*val\s+([A-Za-z0-9_]+)\s*:""", RegexOption.MULTILINE)
            .findAll(source.substringAfter("interface WordSpaceCopy {").substringBefore("\n}"))
            .map { it.groupValues[1] }
            .toList()
        assertTrue("WordSpaceCopy should declare many fields", fieldNames.size > 150)

        // ZH / EN 两个匿名实现块的边界。
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)
        assertTrue("ZH block found", zhBlock.isNotBlank())
        assertTrue("EN block found", enBlock.isNotBlank())

        for (name in fieldNames) {
            // 重构后函数类型键的实现行带显式类型（`override val a11yTab: (String) -> String = …`），
            // 因此按整行 `override val <name> … =` 匹配，而不是要求名字后紧跟 `=`。
            val assignment = Regex("""(?m)^\s*override\s+val\s+${Regex.escape(name)}\b[^\n=]*=""")
            assertTrue("ZH must assign $name", assignment.containsMatchIn(zhBlock))
            assertTrue("EN must assign $name", assignment.containsMatchIn(enBlock))
        }
    }

    @Test
    fun importAndEmptyStateKeysExistInBothLanguages() {
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)

        // 中文关键文案
        assertTrue(zhBlock.contains("importConfirm = \"确认导入\""))
        assertTrue(zhBlock.contains("importTitle = \"导入词表\""))
        assertTrue(zhBlock.contains("importErrorTooLarge = \"文件过大：上限 5 MB、20,000 行。\""))
        assertTrue(zhBlock.contains("importResultOpen = \"查看词库\""))
        assertTrue(zhBlock.contains("importResultContinue = \"使用这个词库并继续\""))
        assertTrue(zhBlock.contains("todayLearnNew = \"学新词\""))
        assertTrue(zhBlock.contains("todayNoDecksTitle = \"没有启用的词库\""))
        assertTrue(zhBlock.contains("a11yDecrease = \"减少\""))
        assertTrue(zhBlock.contains("a11yIncrease = \"增加\""))

        // English key copy
        assertTrue(enBlock.contains("importConfirm = \"Import\""))
        assertTrue(enBlock.contains("importTitle = \"Import deck\""))
        assertTrue(enBlock.contains("importErrorTooLarge = \"File too large: limit 5 MB / 20,000 rows.\""))
        assertTrue(enBlock.contains("importResultOpen = \"View deck\""))
        assertTrue(enBlock.contains("importResultContinue = \"Use this deck and continue\""))
        assertTrue(enBlock.contains("todayLearnNew = \"Learn new words\""))
        assertTrue(enBlock.contains("todayNoDecksTitle = \"No deck enabled\""))
        assertTrue(enBlock.contains("a11yDecrease = \"Decrease\""))
        assertTrue(enBlock.contains("a11yIncrease = \"Increase\""))
    }

    @Test
    fun settingsDataCardSplitHintsAreUserLanguage() {
        // glass P2-14 / onboarding 问题 15：设置「数据与隐私」卡拆成导入/导出两组，
        // exportHint 不再原样外露九个 CSV 列名（列契约由 core/DataExportTest 守卫），
        // 新增 settingsImportHint 独立键承载「导入词库出现在词库页」。
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)

        assertTrue(
            zhBlock.contains(
                "settingsImportHint = \"支持 CSV、TSV 与 Anki 纯文本词表，自动识别编码和分隔符；" +
                    "导入的词库会出现在「词库」页。\"",
            ),
        )
        assertTrue(
            enBlock.contains(
                "settingsImportHint = \"Supports CSV, TSV and plain-text Anki lists; encoding and " +
                    "delimiters are detected automatically. Imported decks appear in Decks.\"",
            ),
        )
        assertTrue(
            zhBlock.contains(
                "exportHint = \"导出文件通过系统文件选择器保存到你指定的位置，无需存储权限。" +
                    "CSV 含单词、音标、词性、释义、词库、进度与到期时间；" +
                    "JSON 含完整卡片、复习日志与设置。\"",
            ),
        )
        assertTrue(
            enBlock.contains(
                "exportHint = \"Save the file to any location you choose with the system file picker — " +
                    "no storage permission needed. CSV includes words, phonetics, parts of speech, " +
                    "meanings, decks, progress and due dates; JSON includes full cards, review logs and settings.\"",
            ),
        )
        // 旧的九列名外露文案必须从两语表中消失。
        assertTrue(!source.contains("word, phonetic, pos, meaning, deck, interval, ease, due, reviews"))
        assertTrue(!source.contains("CSV 列：word, phonetic"))
    }

    @Test
    fun deckEnableHintDistinguishesSwitchFromActiveBadge() {
        // glass P2-5 / onboarding 问题 10：词库页新增可见提示，说明 Switch=今日队列
        // 多选、点行=设当前聚焦词库（陶土「学习中」徽标）。
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)

        assertTrue(
            zhBlock.contains(
                "deckEnableHint = \"右侧开关决定哪些词库进入今日学习（可同时开多个）；" +
                    "点词库行进入详情，可把某个词库设为当前聚焦词库。\"",
            ),
        )
        assertTrue(
            enBlock.contains(
                "deckEnableHint = \"The switches choose which decks join today's study — " +
                    "you can enable several at once. Tap a deck row for details and to set the active deck.\"",
            ),
        )
        // 提示必须真实挂到词库页（源守卫，防止键表有键但 UI 未引用）。
        val decks = uiSource("DecksScreen.kt")
        assertTrue("DecksScreen must render copy.deckEnableHint", decks.contains("copy.deckEnableHint"))
    }

    @Test
    fun removedPlaceholderKeysAreGone() {
        assertTrue(!source.contains("importPlaceholderTitle"))
        assertTrue(!source.contains("importPlaceholderBody"))
        assertTrue(!source.contains("importComingSoon"))
    }

    @Test
    fun onboardingRecommendedLimitButtonDoesNotDuplicateTag() {
        // 评审 major：limit==20 的 label 本身已是「20 个 · 推荐 / 20 · Recommended」，
        // OnboardingScreen 不得再拼接 obRecommendedTag（旧代码渲染成「推荐 · 推荐」）。
        val onboarding = uiSource("OnboardingScreen.kt")
        assertTrue("OnboardingScreen must not append obRecommendedTag again", !onboarding.contains("copy.obRecommendedTag"))
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)
        assertTrue(zhBlock.contains("obLimitRecommended = \"20 个 · 推荐\""))
        assertTrue(enBlock.contains("obLimitRecommended = \"20 · Recommended\""))
    }

    @Test
    fun localizedKeyHintsAndLabelSeparatorExistAndAreUsed() {
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)
        assertTrue(zhBlock.contains("readyKeyHints = \"键盘快捷键：空格翻面 · 1–4 评级 · R 重播 · Esc 返回\""))
        assertTrue(enBlock.contains("readyKeyHints = \"Keyboard: Space flip · 1–4 grade · R replay · Esc back\""))
        // 函数类型键在 interface 重构后带显式参数类型，断言完整实现行（含分隔符格式）。
        assertTrue(zhBlock.contains("override val labelValue: (label: String, value: String) -> String = { label, value -> \"\$label：\$value\" }"))
        assertTrue(enBlock.contains("override val labelValue: (label: String, value: String) -> String = { label, value -> \"\$label: \$value\" }"))

        val onboarding = uiSource("OnboardingScreen.kt")
        val study = uiSource("StudyScreen.kt")
        assertTrue(onboarding.contains("copy.readyKeyHints"))
        assertTrue(onboarding.contains("copy.labelValue("))
        assertTrue(study.contains("copy.labelValue("))
        // 硬编码键位提示字面量不得残留在 UI 代码中（SPEC 17.H）。
        uiDir().walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val text = file.readText(Charsets.UTF_8)
            assertTrue("${file.name} must not hardcode the English key-hint line", !text.contains("\"1 / 2 / 3 / 4 · Space\""))
        }
    }

    @Test
    fun rewrittenOnboardingCopyLanded() {
        // uiux_r3 第七节中英引导文案逐键落地（问题 1/4/5/6/7/8/11/12/13/17/18）。
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)

        // tagline：ZH 保留原句，EN 换成成稿。
        assertTrue(zhBlock.contains("tagline = \"在空间里，把单词真正记住\""))
        assertTrue(enBlock.contains("tagline = \"Words that stick — in your own spatial study room.\""))

        // 首屏简介：2100 张卡构成 + 离线/不登录/数据只在头显。
        assertTrue(zhBlock.contains(
            "obWelcomeBody = \"2100 张词卡已经随应用装好——四级核心 1000 张、六级核心 800 张、日常高频 300 张。" +
                "不用注册账号，应用不联网；你的学习记录只存在这台头显里。\"",
        ))
        assertTrue(enBlock.contains(
            "obWelcomeBody = \"2,100 word cards come built in — 1,000 CET-4 core words, 800 CET-6 core words " +
                "and 300 everyday words. No account and no internet connection; your progress stays on this headset.\"",
        ))

        // 屏 1 词库提示：三库筛选逻辑 + 默认 CET-4 + 可多库/可导入。
        assertTrue(zhBlock.contains(
            "obDeckHint = \"三个词库都按考试频率和日常使用筛选。默认选中「CET-4 核心词」，适合系统打基础；" +
                "以后随时能在「词库」里切换、同时启用多个词库。你也可以现在导入自己的 CSV / TSV 词表。\"",
        ))
        assertTrue(enBlock.contains(
            "obDeckHint = \"The three decks are built from exam frequency and everyday usage. CET-4 Core is " +
                "selected by default — a good place to start. You can switch decks or enable several at any time " +
                "in Decks. You can also import your own CSV / TSV list right now.\"",
        ))

        // 屏 2 节奏说明：新词与到期复习同排 + SM-2 记忆间隔叙事（动态估算保留）。
        assertTrue(zhBlock.contains(
            "obNewHint = \"选一个你能坚持的量。新词和到期复习排在一起：每张卡都会按你回忆的程度，" +
                "在合适的时间自动回来——记得越牢，间隔越久。\"",
        ))
        assertTrue(enBlock.contains(
            "obNewHint = \"Choose a pace you can keep. New words and due reviews are scheduled together: each " +
                "card comes back at the right moment based on how well you remembered it — the stronger the " +
                "memory, the longer the gap.\"",
        ))

        // 屏 1/屏 2 共用主 CTA：「开始」→「下一步 / Continue」，销同名歧义（问题 11）。
        assertTrue(zhBlock.contains("obStart = \"下一步\""))
        assertTrue(enBlock.contains("obStart = \"Continue\""))
        // 屏 3 最终 CTA 保持不变。
        assertTrue(zhBlock.contains("obBegin = \"开始今日学习\""))
        assertTrue(enBlock.contains("obBegin = \"Start today's session\""))

        // 翻面提示（StudyScreen 前 3 卡与 ReadyStep 共用）。
        assertTrue(zhBlock.contains("cardHintFlip = \"注视卡片高亮后捏合翻面，也可以点「显示答案」\""))
        assertTrue(enBlock.contains("cardHintFlip = \"Look at the card until it highlights, then pinch — or tap Show answer\""))

        // 键盘键位提示成稿。
        assertTrue(zhBlock.contains("readyKeyHints = \"键盘快捷键：空格翻面 · 1–4 评级 · R 重播 · Esc 返回\""))
        assertTrue(enBlock.contains("readyKeyHints = \"Keyboard: Space flip · 1–4 grade · R replay · Esc back\""))

        // 短复习步等待文案（lambda 内 $seconds 需在断言串中转义）。
        assertTrue(zhBlock.contains("这张卡进入短复习步，\$seconds 秒后自动回来。"))
        assertTrue(enBlock.contains("This card is in a short learning step and returns in \$seconds seconds."))

        // 第三步四档评级完整说明 + 离线信任行（新增键，两语都必须赋值）。
        assertTrue(zhBlock.contains(
            "obReadyBody = \"翻面后按记住的程度选一档：重来（1）完全没记住，1 分钟后再练；困难（2）想了很久才想起，" +
                "很快会再出现；良好（3）正常回忆，10 分钟后进入下一步；简单（4）一眼认出，4 天后再见。" +
                "一张卡累计两次「重来」会自动进入错词本，连续三次通过就自动移出。\"",
        ))
        assertTrue(enBlock.contains(
            "obReadyBody = \"After flipping, rate how well you remembered: Again (1) — you did not remember it, " +
                "back in under a minute; Hard (2) — you struggled, it returns soon; Good (3) — you recalled it " +
                "normally, next step in 10 minutes; Easy (4) — you knew it instantly, back in 4 days. Two Again " +
                "grades send a card to your Mistake book; three consecutive passes move it out.\"",
        ))
        assertTrue(zhBlock.contains("obOfflineHelper = \"全程离线 · 无登录 · 无广告 · 开源（Apache-2.0）\""))
        assertTrue(enBlock.contains("obOfflineHelper = \"Fully offline · No sign-in · No ads · Open source (Apache-2.0)\""))

        // 死键 obWelcomeTitle 全仓删除（问题 12）：interface 与两实现都不得残留。
        assertTrue("obWelcomeTitle must be removed from the strings source", !source.contains("obWelcomeTitle"))
    }

    @Test
    fun noSubMetaHardcoded14SpLiteralsRemain() {
        // SPEC 13.2 / SPATIAL_API_NOTES 4.2：辅助文字统一 MetaSize=15sp，禁止 14.sp 字面量。
        uiDir().walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val text = file.readText(Charsets.UTF_8)
            assertTrue("${file.name} still uses hardcoded 14.sp", !Regex("""fontSize\s*=\s*14\.sp""").containsMatchIn(text))
        }
    }

    @Test
    fun newAccessibilityAndImportKeysExistInBothLocales() {
        val zhBlock = blockBetween(ZH_MARKER)
        val enBlock = blockBetween(EN_MARKER)
        listOf(
            "deckDetailClearSearch",
            "wordDetailEmpty",
            "recoveryReimport",
            "importChoiceAuto",
            "importEncodingUtf8",
            "importEncodingGbk",
            "importErrorEncoding",
        ).forEach { key ->
            assertTrue("ZH must assign $key", Regex("""\b$key\s*=""").containsMatchIn(zhBlock))
            assertTrue("EN must assign $key", Regex("""\b$key\s*=""").containsMatchIn(enBlock))
        }
        assertTrue(zhBlock.contains("deckDetailClearSearch = \"清除搜索词\""))
        assertTrue(enBlock.contains("deckDetailClearSearch = \"Clear search\""))
        assertTrue(zhBlock.contains("recoveryReimport = \"重新导入词表\""))
        assertTrue(enBlock.contains("recoveryReimport = \"Re-import deck\""))
    }

    private fun uiDir(): File {
        val candidates = listOf(
            File("src/main/kotlin/io/github/boulea7/wordspace/ui"),
            File("app/src/main/kotlin/io/github/boulea7/wordspace/ui"),
        )
        return candidates.first { it.exists() }
    }

    private fun uiSource(fileName: String): String =
        File(uiDir(), fileName).readText(Charsets.UTF_8)

    /** 取从 [marker] 开始到下一个顶层对象闭合 `    }` 结束的实现块文本。 */
    private fun blockBetween(marker: String): String {
        val start = source.indexOf(marker)
        if (start < 0) return ""
        val after = source.substring(start)
        val end = after.indexOf("\n    }")
        return if (end < 0) after else after.substring(0, end)
    }

    companion object {
        private const val ZH_MARKER = "private val ZH: WordSpaceCopy = object : WordSpaceCopy {"
        private const val EN_MARKER = "private val EN: WordSpaceCopy = object : WordSpaceCopy {"
    }
}
