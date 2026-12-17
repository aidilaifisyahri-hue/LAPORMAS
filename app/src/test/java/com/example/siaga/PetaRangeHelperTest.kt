package com.example.siaga

import com.example.siaga.helpers.PetaRangeHelper
import com.example.siaga.models.PetaRiwayatEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PetaRangeHelperTest {

    @Test
    fun `computeYearBoundsState disables range on empty or single-year dataset`() {
        val emptyState = PetaRangeHelper.computeYearBoundsState(
            years = emptyList(),
            previousStart = 2000,
            previousEnd = 2026,
            fallbackYear = 2026,
        )
        assertFalse(emptyState.hasRange)
        assertEquals(2026, emptyState.minAvailableYear)
        assertEquals(2026, emptyState.maxAvailableYear)
        assertEquals(2026, emptyState.selectedStartYear)
        assertEquals(2026, emptyState.selectedEndYear)

        val singleYearState = PetaRangeHelper.computeYearBoundsState(
            years = listOf(2025, 2025),
            previousStart = 1990,
            previousEnd = 2026,
        )
        assertFalse(singleYearState.hasRange)
        assertEquals(2025, singleYearState.minAvailableYear)
        assertEquals(2025, singleYearState.maxAvailableYear)
    }

    @Test
    fun `computeYearBoundsState clamps previous selection to real dataset bounds`() {
        val state = PetaRangeHelper.computeYearBoundsState(
            years = listOf(2021, 2026, 2023),
            previousStart = 1950,
            previousEnd = 2030,
        )
        assertTrue(state.hasRange)
        assertEquals(2021, state.minAvailableYear)
        assertEquals(2026, state.maxAvailableYear)
        assertEquals(2021, state.selectedStartYear)
        assertEquals(2026, state.selectedEndYear)

        val narrowed = PetaRangeHelper.computeYearBoundsState(
            years = listOf(2021, 2026),
            previousStart = 2022,
            previousEnd = 2024,
        )
        assertEquals(2022, narrowed.selectedStartYear)
        assertEquals(2024, narrowed.selectedEndYear)
    }

    @Test
    fun `prioritizeHistoryByGps sorts ascending by distance and filters year range`() {
        val bengkalisNear = PetaRiwayatEntry(
            id = "near",
            judul = "Banjir Bengkalis Kota",
            kategori = "Banjir",
            lokasi = "Kec. Bengkalis",
            tanggalLabel = "10 Nov 2024",
            tahun = 2024,
            deskripsi = "Genangan pesisir.",
            latitude = 1.4820,
            longitude = 102.1150,
            sumber = "LAPORMAS",
            epochMillis = 1731196800000L,
        )
        val dumaiMedium = PetaRiwayatEntry(
            id = "med",
            judul = "Karhutla Dumai",
            kategori = "Kebakaran",
            lokasi = "Kota Dumai",
            tanggalLabel = "04 Agu 2023",
            tahun = 2023,
            deskripsi = "Titik api gambut.",
            latitude = 1.6670,
            longitude = 101.4450,
            sumber = "BPBD",
            epochMillis = 1691107200000L,
        )
        val oldExcluded = PetaRiwayatEntry(
            id = "old",
            judul = "Longsor Lama",
            kategori = "Tanah Longsor",
            lokasi = "Bukit Batu",
            tanggalLabel = "01 Jan 2018",
            tahun = 2018,
            deskripsi = "Kejadian lama.",
            latitude = 1.4600,
            longitude = 101.9500,
            sumber = "BNPB",
            epochMillis = 1514764800000L,
        )

        val userLat = 1.4800
        val userLon = 102.1100
        val sorted = PetaRangeHelper.prioritizeHistoryByGps(
            entries = listOf(dumaiMedium, oldExcluded, bengkalisNear),
            userLat = userLat,
            userLon = userLon,
            minYear = 2020,
            maxYear = 2026,
        )

        assertEquals(2, sorted.size)
        assertEquals("near", sorted[0].id)
        assertEquals("med", sorted[1].id)
        assertTrue((sorted[0].jarakKm ?: 999.0) < (sorted[1].jarakKm ?: 0.0))
        assertNull(PetaRangeHelper.formatDistanceKm(null))
        assertTrue(PetaRangeHelper.formatDistanceKm(0.65)!!.endsWith("m"))
        assertTrue(PetaRangeHelper.formatDistanceKm(12.34)!!.endsWith("km"))
    }
}
