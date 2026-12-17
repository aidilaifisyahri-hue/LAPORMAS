package com.example.siaga

import com.example.siaga.helpers.SplashAnimationMath
import com.example.siaga.helpers.SplashDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashAnimationMathTest {

    @Test
    fun computeLockupOffsets_centersCombinedLogoAndWordmarkSymmetrically() {
        val logoW = 104f
        val wordW = 160f
        val gap = 10f

        val offsets = SplashAnimationMath.computeLockupOffsets(
            logoWidth = logoW,
            wordmarkWidth = wordW,
            gapPx = gap,
            revealSlidePx = 18f,
        )

        val actualGap = (offsets.wordExpandedTx - wordW * 0.5f) - (offsets.logoExpandedTx + logoW * 0.5f)
        assertEquals(gap, actualGap, 0.01f)
        val lockupMidpoint = ((offsets.logoExpandedTx - logoW * 0.5f) + (offsets.wordExpandedTx + wordW * 0.5f)) * 0.5f
        assertEquals(0f, lockupMidpoint, 0.01f)
    }

    @Test
    fun computeFullScreenCoverScale_exceedsDiagonalAndMinimumScale35() {
        val smallScale = SplashAnimationMath.computeFullScreenCoverScale(1080f, 1920f, 180f)
        assertTrue(smallScale >= SplashAnimationMath.MIN_ZOOM_FILL_SCALE)

        val tinyCircleScale = SplashAnimationMath.computeFullScreenCoverScale(1080f, 2400f, 50f)
        assertTrue(tinyCircleScale > 50f)
    }

    @Test
    fun shouldUseHeroMorph_onlyWhenHomeAndMotionEnabled() {
        assertTrue(SplashAnimationMath.shouldUseHeroMorph(SplashDestination.HOME, reducedMotionEnabled = false))
        assertFalse(SplashAnimationMath.shouldUseHeroMorph(SplashDestination.HOME, reducedMotionEnabled = true))
        assertFalse(SplashAnimationMath.shouldUseHeroMorph(SplashDestination.LOGIN, reducedMotionEnabled = false))
        assertFalse(SplashAnimationMath.shouldUseHeroMorph(SplashDestination.LOGIN, reducedMotionEnabled = true))
    }
}
