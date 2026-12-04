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
        WsPanel {
            SectionHeading(copy.sectionData)
            MetaText(text = copy.offlineNote)
            WsButton(
                text = copy.settingsImport,
                onClick = { controller.openImportWizard(fromOnboarding = false) },
                tone = WsTone.SECONDARY,
                modifier = Modifier.fillMaxWidth(),
            )
            // 数据导出：SAF ACTION_CREATE_DOCUMENT，无需新增权限；CSV 为任务契约
            // 9 列，JSON 为可选的完整进度导出。点击只拉起系统创建文档选择器，
            // 写盘结果由 StudyController 经 ExportService 回调到状态胶囊。
            MetaText(text = copy.exportHint)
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
