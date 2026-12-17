package com.example.siaga

import com.example.siaga.views.LiquidGlassMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class LiquidGlassMathTest {

    @Test
    fun defaultTabs_containsFourTabsWithDistinctOutlinedAndFilledIcons() {
        val tabs = LiquidGlassMath.defaultTabs()
        assertEquals(listOf("Beranda", "Cari", "Riwayat", "Profil"), tabs.map { it.label })
        tabs.forEach { tab ->
            assertNotEquals(tab.outlinedIcon, tab.filledIcon)
        }
    }

    @Test
    fun slotMapping_skipsCenterSlotReservedForLaporButton() {
        assertEquals(0, LiquidGlassMath.slotIndexForTab(0))
        assertEquals(1, LiquidGlassMath.slotIndexForTab(1))
        assertEquals(3, LiquidGlassMath.slotIndexForTab(2))
        assertEquals(4, LiquidGlassMath.slotIndexForTab(3))

        assertEquals(0.1f, LiquidGlassMath.tabCenterFraction(0), 1e-4f)
        assertEquals(0.3f, LiquidGlassMath.tabCenterFraction(1), 1e-4f)
        assertEquals(0.7f, LiquidGlassMath.tabCenterFraction(2), 1e-4f)
        assertEquals(0.9f, LiquidGlassMath.tabCenterFraction(3), 1e-4f)
    }

    @Test
    fun nearestTabForFraction_snapsCleanlyAcrossCenterNotchBoundary() {
        assertEquals(0, LiquidGlassMath.nearestTabForFraction(0.05f))
        assertEquals(1, LiquidGlassMath.nearestTabForFraction(0.32f))
        assertEquals(1, LiquidGlassMath.nearestTabForFraction(0.49f))
        assertEquals(2, LiquidGlassMath.nearestTabForFraction(0.50f))
        assertEquals(2, LiquidGlassMath.nearestTabForFraction(0.68f))
        assertEquals(3, LiquidGlassMath.nearestTabForFraction(0.92f))
    }

    @Test
    fun computeJellyStretch_scalesProportionallyWithVelocityAndClamps() {
        val (restX, restY) = LiquidGlassMath.computeJellyStretch(0f)
        assertEquals(1f, restX, 1e-4f)
        assertEquals(1f, restY, 1e-4f)

        val (fastX, fastY) = LiquidGlassMath.computeJellyStretch(-9999f)
        assertEquals(1.16f, fastX, 1e-4f)
        assertTrue(fastY < 1f)
        assertEquals(1f, fastX * fastY * fastY, 1e-4f)
    }

    @Test
    fun insetTabCenterFraction_keepsEndsSymmetricInsideStadiumCaps() {
        val inset = 0.025f
        val left = LiquidGlassMath.tabCenterFraction(0, showCenterAction = true, rowInsetFraction = inset)
        val right = LiquidGlassMath.tabCenterFraction(3, showCenterAction = true, rowInsetFraction = inset)
        assertEquals(1f, left + right, 1e-4f)
        assertEquals(0, LiquidGlassMath.nearestTabForFraction(left, showCenterAction = true, rowInsetFraction = inset))
        assertEquals(3, LiquidGlassMath.nearestTabForFraction(right, showCenterAction = true, rowInsetFraction = inset))
    }

    @Test
    fun computeConcaveNotchGeometry_matchesTangentJoinPointsPrecisely() {
        val cutoutR = 34f
        val buttonCy = 2f
        val filletR = 14f
        val geom = LiquidGlassMath.computeConcaveNotchGeometry(cutoutR, buttonCy, filletR)

        val cx = 200f
        val leftFilletCx = cx - geom.filletOffsetX
        val filletEndRad = (-90f + geom.leftFilletSweepDeg) * PI / 180.0
        val filletEndX = leftFilletCx + filletR * cos(filletEndRad).toFloat()
        val filletEndY = geom.filletCenterY + filletR * sin(filletEndRad).toFloat()

        val notchStartRad = geom.notchStartAngleDeg * PI / 180.0
        val notchStartX = cx + cutoutR * cos(notchStartRad).toFloat()
        val notchStartY = buttonCy + cutoutR * sin(notchStartRad).toFloat()

        assertEquals(filletEndX, notchStartX, 1e-3f)
        assertEquals(filletEndY, notchStartY, 1e-3f)
        assertTrue(geom.notchSweepDeg < 0f)
    }

    @Test
    fun siagaTabs_andFourSlotStaffMode_mapCleanlyWithoutNotch() {
        val siaga = LiquidGlassMath.siagaTabs()
        assertEquals(listOf("Beranda", "Peta", "Laporan", "Profil"), siaga.map { it.label })
        siaga.forEach { assertNotEquals(it.outlinedIcon, it.filledIcon) }

        assertEquals(0.125f, LiquidGlassMath.tabCenterFraction(0, showCenterAction = false), 1e-4f)
        assertEquals(0.375f, LiquidGlassMath.tabCenterFraction(1, showCenterAction = false), 1e-4f)
        assertEquals(0.625f, LiquidGlassMath.tabCenterFraction(2, showCenterAction = false), 1e-4f)
        assertEquals(0.875f, LiquidGlassMath.tabCenterFraction(3, showCenterAction = false), 1e-4f)
        assertEquals(1, LiquidGlassMath.nearestTabForFraction(0.45f, showCenterAction = false))
        assertEquals(2, LiquidGlassMath.nearestTabForFraction(0.55f, showCenterAction = false))
        assertEquals(1f, LiquidGlassMath.bridgeAlphaForFraction(0.5f, showCenterAction = false), 1e-4f)
    }
}
