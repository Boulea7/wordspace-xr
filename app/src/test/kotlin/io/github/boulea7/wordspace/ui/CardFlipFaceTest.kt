package io.github.boulea7.wordspace.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 翻面进度 → 展示面的纯函数口径。
 *
 * 回归背景：切卡时 flipAnim 状态曾位于 key(card.id) 之外，评级切卡后旧的反向
 * 翻转动画会让新卡的 CardBack 在半程前渲染、与内层 180° 抵消而闪露答案。
 * 现在调用处按 card.id 重建卡片区域，新卡 flipAnim 从 0 开始，始终为正面。
 */
class CardFlipFaceTest {

    @Test
    fun zeroProgressShowsFront() {
        assertEquals(CardFace.FRONT, cardFaceAtFlipProgress(0f))
    }

    @Test
    fun progressJustBelowHalfShowsFront() {
        assertEquals(CardFace.FRONT, cardFaceAtFlipProgress(0.499f))
    }

    @Test
    fun exactlyHalfProgressSwitchesToBack() {
        // 保持历史内联判断 `flipAnim < 0.5f` 的边界：恰好 0.5 渲染预旋转背面。
        assertEquals(CardFace.BACK, cardFaceAtFlipProgress(CARD_FACE_SWITCH_PROGRESS))
    }

    @Test
    fun progressJustAboveHalfShowsBack() {
        assertEquals(CardFace.BACK, cardFaceAtFlipProgress(0.501f))
    }

    @Test
    fun fullProgressShowsBack() {
        assertEquals(CardFace.BACK, cardFaceAtFlipProgress(1f))
    }

    @Test
    fun newCardInitialProgressIsFront() {
        // 新卡首次组合时 animateFloatAsState 的目标为 flipped=false → 初值 0f。
        assertEquals(CardFace.FRONT, cardFaceAtFlipProgress(0f))
    }
}
