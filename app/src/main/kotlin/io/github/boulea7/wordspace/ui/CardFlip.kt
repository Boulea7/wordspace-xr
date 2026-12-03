package io.github.boulea7.wordspace.ui

/**
 * 卡片翻面进度下应渲染的面。
 *
 * 翻面动画进度 `flipProgress` 从 0（正面）走到 1（背面）：外层卡片
 * `rotationY = flipProgress * 180°`，背面内容自身再预旋转 `rotationY = 180°`，
 * 因此外层转到半程（90°，卡片侧对观众）时切换内容不可见，外层到 180° 时
 * 背面恰好正向可读。
 *
 * 切卡时 [StudyScreen] 以 `card.id` 为键重建 [StudyCardArea]，新卡的动画状态
 * 从零开始，所以新卡始终以 [CardFace.FRONT] 进入，不会继承上一张卡评级后的
 * 反向翻转而闪露新卡答案。
 */
enum class CardFace { FRONT, BACK }

/** 半程换面阈值：进度严格小于该值显示正面，达到该值起显示预旋转的背面。 */
const val CARD_FACE_SWITCH_PROGRESS: Float = 0.5f

/**
 * 根据翻面动画进度决定渲染卡片正面还是背面（纯函数，不依赖 Compose，可 JVM 单测）。
 *
 * 边界口径与历史内联判断 `if (flipAnim < 0.5f)` 完全一致：恰好 0.5 时换背面。
 */
fun cardFaceAtFlipProgress(flipProgress: Float): CardFace =
    if (flipProgress < CARD_FACE_SWITCH_PROGRESS) CardFace.FRONT else CardFace.BACK
