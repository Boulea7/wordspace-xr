package io.github.boulea7.wordspace.spatial

import com.pico.spatial.ui.platform.SpatialSoundEffect
import io.github.boulea7.wordspace.core.Grade
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 评级四档听觉分级守卫（SPEC 15.9；交互分诊 Q3）。
 *
 * 映射值表经 javap 核实（docs/dev/SPATIAL_API_NOTES.md §8.2）：
 * StateFailure / StateSelected / StateSuccess / StateOn 均为
 * `SpatialSoundEffect` 的真实枚举常量。若 PICO 枚举在纯 JVM 下
 * 无法加载，本测试需改用 Robolectric runner。
 */
class GradeCueMappingTest {

    @Test
    fun gradeCueEffectMapsFourGradesToDistinctSystemEffects() {
        assertEquals(SpatialSoundEffect.StateFailure, gradeCueEffect(Grade.AGAIN))
        assertEquals(SpatialSoundEffect.StateSelected, gradeCueEffect(Grade.HARD))
        assertEquals(SpatialSoundEffect.StateSuccess, gradeCueEffect(Grade.GOOD))
        assertEquals(SpatialSoundEffect.StateOn, gradeCueEffect(Grade.EASY))
    }

    @Test
    fun fourGradesMapToFourDistinctEffects() {
        val effects = Grade.entries.map { gradeCueEffect(it) }
        assertEquals(Grade.entries.size, effects.distinct().size)
    }
}
