package io.github.boulea7.wordspace.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.VolumeLoud
import io.github.boulea7.wordspace.state.StudyController
import io.github.boulea7.wordspace.ui.components.MetaText
import io.github.boulea7.wordspace.ui.components.WsButton
import io.github.boulea7.wordspace.ui.components.WsIconButton
import io.github.boulea7.wordspace.ui.components.WsTone
import io.github.boulea7.wordspace.tokens.WordSpaceTokens
import io.github.boulea7.wordspace.tokens.wsGlassSurface

/**
 * 任务契约的单词详情侧窗（模板 Subwindow 机制，[com.pico.spatial.ui.design.windows.Subwindow]）：
 * 大单词 / 音标 / 释义 / 例句 / 重播发音，直接收集 [StudyController.currentCard]，
 * 学习主卡切换时本窗实时跟随。关闭路径：内容内「关闭」按钮 + 系统返回（控制器优先关闭本窗）。
 */
@Composable
fun WordDetailSubwindowContent(
    controller: StudyController,
    actions: WordSpaceActions,
    onClose: () -> Unit,
) {
    val copy = controller.copy
    val card = controller.currentCard
    Column(
        modifier = Modifier
            .width(WordSpaceTokens.SubwindowWidth)
            .wsGlassSurface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(WordSpaceTokens.RadiusWindow),
                fill = WordSpaceTokens.GlassElevated,
                opaque = controller.opaqueSurfaces,
            )
            .padding(WordSpaceTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = copy.wordDetailTitle,
                fontSize = WordSpaceTokens.TitleSize,
                fontWeight = WordSpaceTokens.StrongWeight,
                color = WordSpaceTokens.TextPrimary,
            )
            WsButton(
                text = copy.close,
                onClick = {
                    actions.cue.playCloseCue()
                    onClose()
                },
                tone = WsTone.SECONDARY,
            )
        }

        if (card == null) {
            MetaText(text = copy.cardHintFlip)
            return@Column
        }

        Text(
            text = card.word,
            fontSize = WordSpaceTokens.DisplaySize,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextPrimary,
        )
        if (card.ipa.isNotBlank()) {
            Text(
                text = copy.ipaFormat(card.ipa),
                fontSize = 22.sp,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextSecondary,
            )
        }
        Text(
            text = card.meaningZh,
            fontSize = WordSpaceTokens.HeroMeaningSize,
            fontWeight = FontWeight.SemiBold,
            color = WordSpaceTokens.TextPrimary,
        )
        if (!card.exampleEn.isNullOrBlank()) {
            Text(
                text = card.exampleEn,
                fontSize = WordSpaceTokens.CardWordSize,
                fontWeight = WordSpaceTokens.BodyWeight,
                color = WordSpaceTokens.TextPrimary,
                lineHeight = 28.sp,
            )
            card.exampleZh?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    fontSize = WordSpaceTokens.BodySize,
                    fontWeight = WordSpaceTokens.BodyWeight,
                    color = WordSpaceTokens.TextSecondary,
                    lineHeight = 26.sp,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WordSpaceTokens.GapMin),
        ) {
            WsIconButton(
                icon = PicoIcons.Filled.VolumeLoud,
                contentDescription = copy.wordDetailReplay,
                onClick = {
                    actions.haptic.confirmSelection()
                    controller.speakCardWord(card)
                },
                tone = WsTone.PRIMARY,
                iconSize = 28,
            )
            WsButton(
                text = copy.wordDetailReplay,
                onClick = {
                    actions.haptic.confirmSelection()
                    controller.speakCardWord(card)
                },
                tone = WsTone.SECONDARY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
