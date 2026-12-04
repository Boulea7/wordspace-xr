package io.github.boulea7.wordspace.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.Book
import com.pico.spatial.ui.design.icons.outlined.CheckCircle
import com.pico.spatial.ui.design.icons.outlined.FolderPlus
import io.github.boulea7.wordspace.core.DeckFormat
import io.github.boulea7.wordspace.core.ImportPlanner
import io.github.boulea7.wordspace.import.ImportPick
import io.github.boulea7.wordspace.i18n.WordSpaceCopy
import io.github.boulea7.wordspace.platform.LaunchActivity
import io.github.boulea7.wordspace.state.ImportPhase
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.Badge
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.ui.components.wsTextFieldColors
import io.github.boulea7.wordspace.tokens.WordSpaceTokens

/**
 * 导入向导（任务契约 + SPEC 第 11 节的 MVP 链路）：
 *
 * 1. 点击「选择文件」经 [LaunchActivity] 注册的 SAF `OpenDocument` 拉起
 *    `ACTION_OPEN_DOCUMENT`（CSV、TSV、纯文本三类 MIME，并以通配 MIME 兜底）；
 * 2. [io.github.boulea7.wordspace.import.ImportService] 在单线程 Executor 上
 *    有界读取（≤5 MB）并用核心 [io.github.boulea7.wordspace.core.DeckParser] 解析
 *    （≤20,000 行），主线程回调；
 * 3. 预览屏展示前 10 行、检测到的格式/编码/分隔符与行数/无效/文件内重复/
 *    与已有词库重复计数，词库名默认取文件名且可编辑；
 * 4. 「确认导入」新建 `imp-*` 词库并写入卡片（一次事务 + 原子落盘）；
 *    「取消」/返回丢弃全部未确认内容。
 *
 * 所有文案来自 [WordSpaceCopy] 中英键表；控件统一使用 [WsButton]（自带 ≥60dp 热区）。
 */
@Composable
fun ImportWizardScreen(
    controller: StudyController,
    actions: WordSpaceActions,
    /**
     * 仅 JVM 截图测试使用的初始滚动偏移（dp）；生产调用一律取默认 0，
     * 与 [SubRouteScaffold] 的截图 seam 同一约定，不改变任何生产布局。
     */
    initialScrollDp: Dp = 0.dp,
) {
    val copy = controller.copy
    val context = LocalContext.current

    fun pickFile() {
        val activity = context.findLaunchActivity()
        if (activity == null) {
            controller.onImportPickerFailed()
            return
        }
        activity.launchImportPicker { pick ->
            when (pick) {
                is ImportPick.Picked -> controller.onImportFilePicked(pick.uri)
                ImportPick.Cancelled -> Unit
                is ImportPick.Failed -> controller.onImportPickerFailed()
            }
        }
    }

    SubRouteScaffold(
        title = copy.importTitle,
        backLabel = copy.importBack,
        onBack = {
            actions.cue.playCloseCue()
            controller.cancelImport()
        },
        initialScrollDp = initialScrollDp,
    ) {
        when (controller.importPhase) {
            ImportPhase.IDLE -> ImportIdlePanel(copy) {
                actions.haptic.confirmSelection()
                actions.cue.playClickCue()
                pickFile()
            }

            ImportPhase.LOADING -> ImportLoadingPanel(copy)

            ImportPhase.ERROR -> ImportErrorPanel(
                copy = copy,
                message = errorMessage(controller.importError, copy),
                onRerechoose = {
                    actions.haptic.confirmSelection()
                    actions.cue.playClickCue()
                    pickFile()
                },
                onCancel = {
                    actions.cue.playCloseCue()
                    controller.cancelImport()
                },
            )

            ImportPhase.PREVIEW -> controller.importPreview?.let { preview ->
                ImportPreviewPanel(
                    controller = controller,
                    copy = copy,
                    preview = preview,
                    onConfirm = {
                        actions.haptic.commitPinch()
                        actions.cue.playCommitCue()
                        controller.confirmImport()
                    },
                    onCancel = {
                        actions.cue.playCloseCue()
                        controller.cancelImport()
                    },
                )
            }

            ImportPhase.DONE -> controller.importOutcome?.let { outcome ->
                ImportDonePanel(
                    copy = copy,
                    outcome = outcome,
                    // 引导内进入时结果屏主路径是「使用这个词库并继续」（回引导 step0
                    // 且 onboardingDeckId 已选中新库）；「查看词库」降为次钮并在
                    // controller.importResultViewDeck() 内同步 onboardingDeckId。
                    fromOnboarding = controller.importReturnToOnboarding,
                    onViewDeck = {
                        actions.haptic.confirmSelection()
                        actions.cue.playSelectionCue()
                        controller.importResultViewDeck()
                    },
                    onDone = {
                        actions.cue.playCloseCue()
                        controller.importResultDone()
                    },
                )
            }
        }
    }
}

@Composable
private fun ImportIdlePanel(copy: WordSpaceCopy, onChoose: () -> Unit) {
    WsPanel {
        Text(
            text = copy.importChooseFile,
            fontSize = WordSpaceTokens.TitleSize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        MetaText(text = copy.importFormats)
        WsButton(
            text = copy.importChooseFile,
            onClick = onChoose,
            tone = WsTone.PRIMARY,
            leadingIcon = PicoIcons.Outlined.FolderPlus,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ImportLoadingPanel(copy: WordSpaceCopy) {
    WsPanel {
        Text(
            text = copy.importLoading,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        MetaText(text = copy.importFormats)
    }
}

@Composable
private fun ImportErrorPanel(
    copy: WordSpaceCopy,
    message: String,
    onRerechoose: () -> Unit,
    onCancel: () -> Unit,
) {
    WsPanel {
        Text(
            text = message,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.DangerInk,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
        ) {
            WsButton(
                text = copy.importRerechoose,
                onClick = onRerechoose,
                tone = WsTone.PRIMARY,
                leadingIcon = PicoIcons.Outlined.FolderPlus,
                modifier = Modifier.weight(1f),
            )
            WsButton(
                text = copy.cancel,
                onClick = onCancel,
                tone = WsTone.SECONDARY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ImportPreviewPanel(
    controller: StudyController,
    copy: WordSpaceCopy,
    preview: ImportPlanner.Preview,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    // 1) 检测信息：文件名 / 格式 / 编码 / 分隔符
    WsPanel {
        ImportInfoRow(copy.importFileLabel, preview.fileName)
        ImportInfoRow(copy.importFormat, formatLabel(preview.format, copy))
        ImportInfoRow(copy.importEncoding, preview.encoding)
        ImportInfoRow(copy.importDelimiter, delimiterLabel(preview.delimiter, copy))
    }

    // 1b) SPEC 11.2/11.3/14：编码（自动/UTF-8/GBK）与分隔符（自动/Tab/逗号/分号/竖线）
    //     可手动覆盖，切换后用新选项重新解析并刷新预览；误判时用户无需重选同一文件。
    WsPanel {
        Text(
            text = copy.importEncoding,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        ImportChoiceRow(
            options = listOf(
                null to copy.importChoiceAuto,
                "UTF-8" to copy.importEncodingUtf8,
                "GBK" to copy.importEncodingGbk,
            ),
            selected = controller.importEncodingOverride,
            onSelect = controller::setImportEncoding,
        )
        Text(
            text = copy.importDelimiter,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        ImportChoiceRow(
            options = listOf(
                null to copy.importChoiceAuto,
                '\t' to copy.importDelimTabShort,
                ',' to copy.importDelimCommaShort,
                ';' to copy.importDelimSemicolonShort,
                '|' to copy.importDelimPipeShort,
            ),
            selected = controller.importDelimiterOverride,
            onSelect = controller::setImportDelimiter,
        )
        controller.importAdjustError?.let { error ->
            Text(
                text = error,
                fontSize = WordSpaceTokens.MetaSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.DangerInk,
            )
        }
    }

    // 2) 计数统计
    WsPanel {
        ImportStatRow(copy.importRowsTotal(preview.stats.totalRows), preview.stats.totalRows)
        ImportStatRow(copy.importRowsValid(preview.stats.importableCount), preview.stats.importableCount)
        ImportStatRow(
            copy.importRowsSkipped(preview.stats.invalidRows + preview.stats.withinFileDuplicates),
            preview.stats.invalidRows + preview.stats.withinFileDuplicates,
        )
        if (preview.stats.invalidRows > 0) {
            ImportStatRow(copy.importRowsInvalid(preview.stats.invalidRows), preview.stats.invalidRows, valueColor = WordSpaceTokens.DangerInk)
        }
        if (preview.stats.withinFileDuplicates > 0) {
            MetaText(text = copy.importDupInFile(preview.stats.withinFileDuplicates))
        }
        if (preview.stats.existingDuplicates > 0) {
            MetaText(text = copy.importDupExisting(preview.stats.existingDuplicates))
        }
    }

    // 3) 词库名称（默认文件名，可编辑）
    WsPanel {
        Text(
            text = copy.importDeckName,
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        TextField(
            value = controller.importDeckName,
            onValueChange = controller::updateImportDeckName,
            modifier = Modifier.fillMaxWidth(),
            colors = wsTextFieldColors(),
            placeholder = {
                Text(
                    text = copy.importDefaultDeckName,
                    fontSize = WordSpaceTokens.BodySize,
                    color = WordSpaceTokens.TextMuted,
                )
            },
            singleLine = true,
        )
    }

    // 4) 前 10 行预览
    WsPanel {
        Text(
            text = copy.importPreview,
            fontSize = WordSpaceTokens.TitleSize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
        preview.samples.forEach { row ->
            ImportSampleRow(
                word = row.word,
                ipa = row.ipa,
                meaning = row.meaningZh,
                valid = row.valid,
                invalidLabel = copy.importSampleInvalid,
            )
        }
    }

    // 5) 确认 / 取消（取消丢弃）
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
    ) {
        WsButton(
            text = copy.cancel,
            onClick = onCancel,
            tone = WsTone.SECONDARY,
            modifier = Modifier.weight(1f),
        )
        WsButton(
            text = copy.importConfirm,
            onClick = onConfirm,
            tone = WsTone.PRIMARY,
            enabled = preview.stats.importableCount > 0 && !controller.importSubmitting,
            modifier = Modifier.weight(1.4f),
            leadingIcon = PicoIcons.Outlined.CheckCircle,
        )
    }
}

/** 导入预览内的分段选择行（编码 / 分隔符覆盖）；选中段为 PRIMARY，其余 SECONDARY。 */
@Composable
private fun <T> ImportChoiceRow(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        options.forEach { (value, label) ->
            WsButton(
                text = label,
                onClick = { onSelect(value) },
                tone = if (value == selected) WsTone.PRIMARY else WsTone.SECONDARY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ImportDonePanel(
    copy: WordSpaceCopy,
    outcome: io.github.boulea7.wordspace.state.ImportOutcome,
    fromOnboarding: Boolean,
    onViewDeck: () -> Unit,
    onDone: () -> Unit,
) {
    WsPanel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin)) {
            com.pico.spatial.ui.design.Icon(
                imageVector = PicoIcons.Outlined.CheckCircle,
                contentDescription = null,
                tint = WordSpaceTokens.OkInk,
                modifier = Modifier.padding(WordSpaceTokens.Space4),
            )
            Text(
                text = copy.importResultTitle,
                fontSize = WordSpaceTokens.TitleSize,
                fontWeight = WordSpaceTokens.StrongWeight,
                color = WordSpaceTokens.TextPrimary,
            )
        }
        Text(
            text = copy.importResultImported(outcome.imported),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.AccentSurface,
        )
        if (outcome.skippedInvalid > 0) {
            MetaText(text = copy.importResultInvalid(outcome.skippedInvalid))
        }
        if (outcome.skippedDuplicates > 0) {
            MetaText(text = copy.importResultSkipped(outcome.skippedDuplicates))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.DestructiveGap),
        ) {
            if (fromOnboarding) {
                // 引导来源：主钮确认使用导入库并回引导第 1 屏（onDone →
                // importResultDone 选中新库、step 归 0、弹出 Import 子栈）；
                // 次钮「查看词库」进词库详情，控制器同样把 onboardingDeckId 指向新库。
                WsButton(
                    text = copy.importResultContinue,
                    onClick = onDone,
                    tone = WsTone.PRIMARY,
                    leadingIcon = PicoIcons.Outlined.Book,
                    modifier = Modifier.weight(1f),
                )
                WsButton(
                    text = copy.importResultOpen,
                    onClick = onViewDeck,
                    tone = WsTone.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
            } else {
                WsButton(
                    text = copy.importResultOpen,
                    onClick = onViewDeck,
                    tone = WsTone.PRIMARY,
                    leadingIcon = PicoIcons.Outlined.Book,
                    modifier = Modifier.weight(1f),
                )
                WsButton(
                    text = copy.done,
                    onClick = onDone,
                    tone = WsTone.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ImportInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MetaText(text = label)
        Text(
            text = value,
            modifier = Modifier.padding(start = WordSpaceTokens.GapMin),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = WordSpaceTokens.TextPrimary,
        )
    }
}

@Composable
private fun ImportStatRow(label: String, value: Int, valueColor: androidx.compose.ui.graphics.Color = WordSpaceTokens.TextPrimary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MetaText(text = label)
        Text(
            text = value.toString(),
            fontSize = WordSpaceTokens.BodySize,
            fontWeight = WordSpaceTokens.StrongWeight,
            color = valueColor,
        )
    }
}

@Composable
private fun ImportSampleRow(
    word: String,
    ipa: String,
    meaning: String,
    valid: Boolean,
    invalidLabel: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WordSpaceTokens.RadiusPanel))
            .background(WordSpaceTokens.GlassSurface)
            .padding(WordSpaceTokens.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.Space4),
        ) {
            Text(
                text = word.ifBlank { "—" },
                fontSize = WordSpaceTokens.BodySize,
                fontWeight = FontWeight.SemiBold,
                color = if (valid) WordSpaceTokens.TextPrimary else WordSpaceTokens.DangerInk,
            )
            val meta = listOf(ipa.takeIf { it.isNotBlank() }, meaning.takeIf { it.isNotBlank() })
                .filterNotNull().joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    fontSize = WordSpaceTokens.MetaSize,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextSecondary,
                )
            }
        }
        if (!valid) Badge(text = invalidLabel, tone = WsTone.DANGER)
    }
}

private fun errorMessage(
    kind: ImportPlanner.ImportErrorKind?,
    copy: WordSpaceCopy,
): String = when (kind) {
    ImportPlanner.ImportErrorKind.PERMISSION -> copy.importErrorPermission
    ImportPlanner.ImportErrorKind.TOO_LARGE -> copy.importErrorTooLarge
    ImportPlanner.ImportErrorKind.EMPTY -> copy.importErrorEmpty
    ImportPlanner.ImportErrorKind.UNREADABLE, null -> copy.importErrorUnreadable
}

private fun formatLabel(format: DeckFormat, copy: WordSpaceCopy): String =
    if (format == DeckFormat.ANKI_TEXT) copy.importFormatAnki else copy.importFormatTable

private fun delimiterLabel(delimiter: Char, copy: WordSpaceCopy): String = when (delimiter) {
    '\t' -> copy.importDelimiterTab
    ',' -> copy.importDelimiterComma
    ';' -> copy.importDelimiterSemicolon
    '|' -> copy.importDelimiterPipe
    else -> delimiter.toString()
}

/** 从 Compose 的 LocalContext 解包到承载 Composition 的 [LaunchActivity]。 */
internal tailrec fun Context.findLaunchActivity(): LaunchActivity? = when (this) {
    is LaunchActivity -> this
    is ContextWrapper -> baseContext.findLaunchActivity()
    else -> null
}
