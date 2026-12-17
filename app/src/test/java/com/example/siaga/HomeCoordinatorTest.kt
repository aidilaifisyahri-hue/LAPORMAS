package com.example.siaga

import com.example.siaga.helpers.BuatLaporanInput
import com.example.siaga.helpers.BuatLaporanValidator
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.HomeContentState
import com.example.siaga.helpers.ReportFilterHelper
import com.example.siaga.helpers.ReportPeriodFilter
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.ValidationErrorCode
import com.example.siaga.models.KategoriLaporan
import com.example.siaga.models.Laporan
import com.example.siaga.models.StatusLaporan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCoordinatorTest {

    @Test
    fun buildReadyState_returnsEmpty_whenListAndTotalAreZero() {
        val state = ReportFilterHelper.buildReadyState(emptyList(), totalServer = 0)
        assertEquals(HomeContentState.Empty, state)
    }

    @Test
    fun buildReadyState_computesSummaryAndRecentLimit() {
        val sample = listOf(
            Laporan(4, "LPM-004", "A", "Desc 1234567", "Jalan", "Loc 4", StatusLaporan.MENUNGGU, "04 Des 2026"),
            Laporan(3, "LPM-003", "B", "Desc 1234567", "Jalan", "Loc 3", StatusLaporan.DIVERIFIKASI, "03 Des 2026"),
            Laporan(2, "LPM-002", "C", "Desc 1234567", "Jalan", "Loc 2", StatusLaporan.DIPROSES, "02 Des 2026"),
            Laporan(1, "LPM-001", "D", "Desc 1234567", "Jalan", "Loc 1", StatusLaporan.SELESAI, "01 Des 2026"),
        )

        val state = ReportFilterHelper.buildReadyState(sample, totalServer = 4) as HomeContentState.Ready

        assertEquals(4, state.summary.total)
        assertEquals(1, state.summary.menunggu)
        assertEquals(2, state.summary.diproses)
        assertEquals(1, state.summary.selesai)
        assertEquals(3, state.recentReports.size)
        assertEquals(4, state.allReports.size)
    }

    @Test
    fun filterReports_filtersByStatusAndQuery() {
        val sample = listOf(
            Laporan(2, "LPM-002", "Jalan berlubang", "Desc panjang", "Jalan", "Pasar Baru", StatusLaporan.MENUNGGU, "02 Des 2026"),
            Laporan(1, "LPM-001", "Lampu taman mati", "Desc panjang", "Utilitas", "Alun-alun", StatusLaporan.SELESAI, "01 Des 2026"),
        )

        val byStatus = ReportFilterHelper.filterReports(sample, StatusLaporan.SELESAI, "")
        assertEquals(1, byStatus.size)
        assertEquals("LPM-001", byStatus.first().noLaporan)

        val byQuery = ReportFilterHelper.filterReports(sample, null, "pasar")
        assertEquals(1, byQuery.size)
        assertEquals("LPM-002", byQuery.first().noLaporan)

        val byCategoryAndPeriod = ReportFilterHelper.filterReports(
            reports = listOf(
                Laporan(3, "LPM-003", "Genangan", "Desc panjang", "Banjir", "Cempaka", StatusLaporan.PERLU_INFO, "02 Des 2026"),
                Laporan(4, "LPM-004", "Arsip", "Desc panjang", "Banjir", "Lama", StatusLaporan.SELESAI, "01 Okt 2026"),
            ),
            statusFilter = StatusLaporan.PERLU_INFO,
            query = "",
            categoryFilter = "Banjir",
            periodFilter = ReportPeriodFilter.TUJUH_HARI,
            referenceTimeMillis = 1_796_256_000_000L, // 2026-12-03
        )
        assertEquals(1, byCategoryAndPeriod.size)
        assertEquals("LPM-003", byCategoryAndPeriod.first().noLaporan)
    }

    @Test
    fun validator_checksRequiredAndLengthBounds() {
        val errors = BuatLaporanValidator.validate(
            BuatLaporanInput(judul = " ", kategori = null, lokasi = "", deskripsi = "pendek"),
        )
        assertEquals(ValidationErrorCode.TITLE_REQUIRED, errors[BuatLaporanValidator.FIELD_TITLE])
        assertEquals(ValidationErrorCode.CATEGORY_REQUIRED, errors[BuatLaporanValidator.FIELD_CATEGORY])
        assertEquals(ValidationErrorCode.LOCATION_REQUIRED, errors[BuatLaporanValidator.FIELD_LOCATION])
        assertEquals(ValidationErrorCode.DESCRIPTION_TOO_SHORT, errors[BuatLaporanValidator.FIELD_DESCRIPTION])

        val valid = BuatLaporanValidator.validate(
            BuatLaporanInput(
                judul = "Jalan rusak",
                kategori = KategoriLaporan(1L, "Infrastruktur & Jalan"),
                lokasi = "Jl. Ahmad Yani",
                deskripsi = "Aspal berlubang cukup dalam.",
            ),
        )
        assertTrue(valid.isEmpty())
    }

    @Test
    fun normalizeBaseUrl_addsSchemeApiPathAndTrailingSlash() {
        assertEquals(Config.BASE_URL, SessionHandler.normalizeBaseUrl(""))
        assertEquals("http://192.168.1.5:8000/api/", SessionHandler.normalizeBaseUrl("192.168.1.5:8000"))
        assertEquals("http://10.0.2.2:8000/api/", SessionHandler.normalizeBaseUrl("http://10.0.2.2:8000/api"))
        assertEquals("https://siaga.example.id/api/", SessionHandler.normalizeBaseUrl("https://siaga.example.id/api/"))
    }
}
