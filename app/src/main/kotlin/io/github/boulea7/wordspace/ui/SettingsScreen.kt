package io.github.boulea7.wordspace.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.wordspace.core.AppLanguage
import io.github.boulea7.wordspace.core.Settings
import io.github.boulea7.wordspace.core.WordSpaceData
import io.github.boulea7.wordspace.export.ExportPick
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.state.SubRoute
import io.github.boulea7.wordspace.ui.components.LimitStepper
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.SettingSwitchRow
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsIcons
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import kotlin.math.abs

@Composable
fun SettingsScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    /** 仅 JVM 截图测试用：把长设置页停在指定初始滚动位置；生产默认 0。 */
    initialScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val settings = controller.data.settings
    val context = LocalContext.current

    TabScreenScaffold(
        title = copy.settingsTitle,
        copy = copy,
        statsOpen = controller.statsBoardOpen,
        onStatsToggle = { actions.toggleStats(controller) },
        onLanguageToggle = { actions.toggleLanguage(controller) },
        initialScrollDp = initialScrollDp,
    ) {
        // ---- 语言 ----
        WsPanel {
            SectionHeading(copy.sectionLanguage)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
            ) {
                WsButton(
                    text = copy.langZh,
                    onClick = { controller.setLanguage(AppLanguage.ZH) },
                    tone = if (controller.language == AppLanguage.ZH) WsTone.PRIMARY else WsTone.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
                WsButton(
                    text = copy.langEn,
                    onClick = { controller.setLanguage(AppLanguage.EN) },
                    tone = if (controller.language == AppLanguage.EN) WsTone.PRIMARY else WsTone.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // ---- 发音 ----
        WsPanel {
            SectionHeading(copy.sectionTts)
            SettingSwitchRow(
                label = copy.autoTts,
                checked = settings.autoSpeak,
                onCheckedChange = { controller.setAutoSpeak(it) },
            )
            TextLabel(copy.ttsRate)
            ChoiceRow(
                options = Settings.SPEECH_RATE_OPTIONS,
                selected = settings.speechRate,
                label = { rate ->
                    when (rate) {
                        0.8 -> copy.rateSlow
                        1.2 -> copy.rateFast
                        else -> copy.rateNormal
                    }
                },
                onSelect = { controller.setSpeechRate(it) },
            )
            WsButton(
                text = copy.ttsTest,
                onClick = {
                    actions.haptic.confirmSelection()
                    controller.testTts()
                },
                tone = WsTone.SECONDARY,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // ---- 学习节奏 ----
        WsPanel {
            SectionHeading(copy.sectionStudy)
            LimitStepper(
                label = copy.newLimit,
                options = Settings.DAILY_NEW_OPTIONS,
                current = settings.dailyNew,
                unit = copy.limitUnit,
                decreaseLabel = copy.a11yDecrease,
                increaseLabel = copy.a11yIncrease,
                onSelect = { controller.setDailyNew(it) },
            )
            LimitStepper(
                label = copy.reviewLimit,
                options = Settings.DAILY_REVIEW_OPTIONS,
                current = settings.dailyReview,
                unit = copy.limitUnit,
                decreaseLabel = copy.a11yDecrease,
                increaseLabel = copy.a11yIncrease,
                onSelect = { controller.setDailyReview(it) },
            )
        }

        // ---- 显示与无障碍 ----
        WsPanel {
            SectionHeading(copy.sectionDisplay)
            SettingSwitchRow(
                label = copy.reduceTransparency,
                checked = settings.reduceTransparency,
                onCheckedChange = { controller.setReduceTransparency(it) },
            )
            TextLabel(copy.largerText)
            ChoiceRow(
                options = Settings.TEXT_SCALE_OPTIONS,
                selected = settings.textScale,
                label = { scale ->
                    when (scale) {
                        1.15 -> copy.textLarge
                        1.3 -> copy.textXLarge
                        else -> copy.textStandard
                    }
                },
                onSelect = { controller.setTextScale(it) },
            )
            SettingSwitchRow(
                label = copy.reduceMotion,
                checked = settings.reduceMotion,
                onCheckedChange = { controller.setReduceMotion(it) },
            )
        }

        // ---- 数据与隐私（隐私说明 + 导入 + 导出）----
        // 原单面板把导入、导出、重看引导、清空全部六个动作堆在一张卡里，高度超过
        // 428dp 滚动视口，store 导出帧只能在面板中部硬切。按设置页既有「一类一卡」
        // 节奏拆成两张卡：本卡收隐私说明 / 导入 / 导出，导出帧可完整收进本卡圆角内；
        // 重看引导与清空数据归入下一张「数据管理」卡，破坏性操作与导出动作天然隔离。
        // 本卡比其余设置卡多一行导入说明，卡高约 411dp；用 Space12 卡内边距 +
        // 提示行 20sp 行高做局部收紧（不改 WsPanel 默认 20dp / 16dp 间距令牌），
        // 使整张卡（标题→两条说明→三枚按钮→卡底边）能完整落在截图 428dp 滚动视口。
        WsPanel(contentPadding = WordSpaceTokens.Space12) {
            SectionHeading(copy.sectionData)
            MetaText(text = copy.offlineNote)
            // ---- 导入组：格式/编码说明紧贴导入钮（glass P2-14：原长段讲的是
            // 导出列契约，却夹在导入钮与导出钮之间，归属错位）----
            MetaText(text = copy.settingsImportHint, lineHeight = 20.sp)
            WsButton(
                text = copy.settingsImport,
                onClick = { controller.openImportWizard(fromOnboarding = false) },
                tone = WsTone.SECONDARY,
                modifier = Modifier.fillMaxWidth(),
            )
            // 导入 / 导出两组沿用 WsPanel 统一的 16dp 子间距分组（不再额外插
            // Spacer：新增导入说明行后整卡高度已逼近 428dp 滚动视口，额外 8dp
            // 间隔会让卡顶/卡底无法同时完整落框）。
            // ---- 导出组：人话说明紧贴导出钮；CSV 九列契约仍由 core/DataExportTest
            // 与 store/README 守卫，UI 文案不再原样外露列名（onboarding 问题 15）----
            MetaText(text = copy.exportHint, lineHeight = 20.sp)
            WsButton(
                text = copy.exportCsv,
                onClick = {
                    actions.haptic.confirmSelection()
                    actions.cue.playClickCue()
                    launchExportDocument(context, exportJson = false, controller = controller)
                },
                tone = WsTone.PRIMARY,
                leadingIcon = WsIcons.Download,
                enabled = !controller.exportBusy,
                modifier = Modifier.fillMaxWidth(),
            )
            WsButton(
                text = copy.exportJson,
                onClick = {
                    actions.haptic.confirmSelection()
                    actions.cue.playClickCue()
                    launchExportDocument(context, exportJson = true, controller = controller)
                },
                tone = WsTone.SECONDARY,
                leadingIcon = WsIcons.Download,
                enabled = !controller.exportBusy,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // ---- 数据管理（引导重播 / 清空全部；破坏性操作独立成组）----
        WsPanel {
            SectionHeading(copy.sectionDataManage)
            WsButton(
                text = copy.replayOnboarding,
                onClick = {
                    actions.haptic.confirmSelection()
                    controller.replayOnboarding()
                },
                tone = WsTone.SECONDARY,
                modifier = Modifier.fillMaxWidth(),
            )
            WsButton(
                text = copy.eraseAll,
                onClick = {
                    actions.haptic.destructiveConfirm()
                    controller.requestEraseAll()
                },
                tone = WsTone.DANGER,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // ---- 关于 ----
        WsPanel {
            SectionHeading(copy.about)
            MetaText(text = copy.version(WordSpaceData.APP_VERSION))
            MetaText(text = copy.license)
            MetaText(text = copy.repo)
            // 应用内开源许可 / 隐私 / 署名面板（新增路由，设置页仅加入口，原三行保留）。
            WsButton(
                text = copy.legalPanelEntry,
                onClick = {
                    actions.haptic.confirmSelection()
                    actions.cue.playClickCue()
                    controller.openSub(SubRoute.Legal(LegalDocs.INDEX))
                },
                tone = WsTone.SECONDARY,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        fontSize = WordSpaceTokens.TitleSize,
        fontWeight = FontWeight.SemiBold,
        color = WordSpaceTokens.TextPrimary,
    )
}

@Composable
private fun TextLabel(text: String) {
    Text(
        text = text,
        fontSize = WordSpaceTokens.BodySize,
        fontWeight = WordSpaceTokens.BodyWeight,
        color = WordSpaceTokens.TextPrimary,
    )
}

/** 等宽分段选择行（语速 / 字号）。 */
@Composable
private fun ChoiceRow(
    options: List<Double>,
    selected: Double,
    label: (Double) -> String,
    onSelect: (Double) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        options.forEach { option ->
            WsButton(
                text = label(option),
                onClick = { onSelect(option) },
                tone = if (abs(option - selected) < 0.001) WsTone.PRIMARY else WsTone.SECONDARY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * 经 [LaunchActivity] 注册的 SAF `CreateDocument` 拉起导出选择器；
 * 选中 Uri 后交给 [StudyController] 序列化并写盘，取消不做任何事。
 * 与导入向导共用同一个 `Context.findLaunchActivity()` 解包逻辑。
 */
private fun launchExportDocument(
    context: Context,
    exportJson: Boolean,
    controller: StudyController,
) {
    val activity = context.findLaunchActivity()
    if (activity == null) {
        controller.onExportPickerFailed()
        return
    }
    val onResult: (ExportPick) -> Unit = { pick ->
        when (pick) {
            is ExportPick.Picked -> if (exportJson) {
                controller.exportProgressJson(pick.uri)
            } else {
                controller.exportWordsCsv(pick.uri)
            }
            ExportPick.Cancelled -> Unit
            is ExportPick.Failed -> controller.onExportPickerFailed()
        }
    }
    if (exportJson) activity.launchExportJson(onResult) else activity.launchExportCsv(onResult)
}
