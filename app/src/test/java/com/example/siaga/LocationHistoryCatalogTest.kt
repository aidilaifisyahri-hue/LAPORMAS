package com.example.siaga

import com.example.siaga.helpers.DisasterHistoryFilterState
import com.example.siaga.helpers.LocationHistoryCatalog
import com.example.siaga.models.RiwayatBencanaItem
import com.example.siaga.models.StatusTitikRawan
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikRawan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationHistoryCatalogTest {

    @Test
    fun buildForZone_volcanoZoneReturnsExpectedFiveChronologicalRecords() {
        val mountZone = LocationHistoryCatalog.defaultShowcaseMountZone()
        val bundle = LocationHistoryCatalog.buildForZone(mountZone)

        assertEquals(5, bundle.totalRecords)
        assertEquals("1930", bundle.firstRecordedYear)
        assertEquals("Oktober 2010", bundle.latestIncidentLabel)
        assertEquals(5, bundle.timelineEvents.size)
        assertEquals(2010, bundle.timelineEvents.first().year)
        assertEquals(1930, bundle.timelineEvents.last().year)
        assertTrue(bundle.timelineEvents.all { it.sources.size == 3 })
        assertEquals(2, bundle.newsLinks.size)
    }

    @Test
    fun buildForZone_mergesNearbyLiveEventsWithinRadius() {
        val floodZone = TitikRawan(
            id = 701L,
            namaLokasi = "Kel. Pematang Pudu",
            jenisAncaman = "Banjir",
            tingkatRisiko = TingkatRisiko.TINGGI,
            lintang = 1.4754,
            bujur = 102.1147,
            sumberData = "Kajian instansi",
            tanggalTinjauan = "12 Maret 2026",
            status = StatusTitikRawan.TERVERIFIKASI,
        )
        val liveNearby = RiwayatBencanaItem(
            id = "pb-near-1",
            judul = "Banjir Pasang Bengkalis",
            kategori = "Banjir",
            lokasi = "Kec. Bengkalis",
            waktuLabel = "14 Des 2026",
            epochMillis = 1_797_250_000_000L,
            latitude = 1.4800,
            longitude = 102.1180,
            sumber = "PetaBencana.id",
            deskripsi = "Genangan setinggi 35 cm.",
        )
        val liveFar = RiwayatBencanaItem(
            id = "usgs-far-1",
            judul = "Gempa Papua",
            kategori = "Gempa Bumi",
            lokasi = "Jayapura",
            waktuLabel = "14 Des 2026",
            epochMillis = 1_797_250_000_000L,
            latitude = -2.5,
            longitude = 140.7,
            sumber = "USGS",
            deskripsi = "Gempa jauh di luar radius 120 km.",
        )

        val bundle = LocationHistoryCatalog.buildForZone(floodZone, listOf(liveNearby, liveFar))
        assertTrue(bundle.timelineEvents.any { it.id == "pb-near-1" })
        assertTrue(bundle.timelineEvents.none { it.id == "usgs-far-1" })
    }

    @Test
    fun filterDisasterArchive_respectsYearRangeCategoriesAndOfficialSource() {
        val archive = LocationHistoryCatalog.buildNationalDisasterArchive()
        assertTrue(archive.size >= 8)

        val filter = DisasterHistoryFilterState(
            minYear = 2005,
            maxYear = 2024,
            selectedCategories = setOf("Banjir", "Gempa Bumi"),
            officialGovOnly = true,
        )
        assertEquals(3, filter.activeFilterCount())

        val filtered = LocationHistoryCatalog.filterDisasterArchive(archive, filter)
        assertTrue(filtered.isNotEmpty())
        assertTrue(
            filtered.all {
                it.year in 2005..2024 &&
                    (it.category == "Banjir" || it.category == "Gempa Bumi") &&
                    it.hasOfficialGovSource
            },
        )
    }
}
