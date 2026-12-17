package com.example.siaga

import com.example.siaga.helpers.SiagaMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiagaMotionTest {

    @Test
    fun springPhysics_startsAtZeroEndsAtOneAndMatchesReferenceDampingRatio() {
        val ratio = SiagaMotion.computeDampingRatio(stiffness = 350f, damping = 28f)
        assertEquals(0.7483f, ratio, 0.01f)
        assertEquals(0f, SiagaMotion.evaluateSpring(0f), 0.0001f)
        assertEquals(1f, SiagaMotion.evaluateSpring(1f), 0.0001f)
        val mid = SiagaMotion.evaluateSpring(0.4f)
        assertTrue(mid > 0.7f && mid <= 1.08f)
    }

    @Test
    fun shouldReduceMotion_respectsSystemScalesAndInAppPreference() {
        assertFalse(SiagaMotion.shouldReduceMotion(1f, 1f, inAppReducedMotionPref = false))
        assertTrue(SiagaMotion.shouldReduceMotion(0f, 1f, inAppReducedMotionPref = false))
        assertTrue(SiagaMotion.shouldReduceMotion(1f, 0f, inAppReducedMotionPref = false))
        assertTrue(SiagaMotion.shouldReduceMotion(1f, 1f, inAppReducedMotionPref = true))
    }
}
