package com.example.siaga.helpers

import com.example.siaga.models.KategoriLaporan
import com.example.siaga.models.Laporan
import com.example.siaga.models.RingkasanLaporan
import com.example.siaga.models.StatusLaporan
import java.text.SimpleDateFormat
import java.util.Locale

enum class HomeTab {
    BERANDA,
    PETA,
    LAPORAN,
    PROFIL,
}

enum class ReportPeriodFilter {
    SEMUA,
    TUJUH_HARI,
    TIGA_PULUH_HARI,
}

sealed interface HomeContentState {
    data object Loading : HomeContentState
    data object Empty : HomeContentState
    data class Ready(
        val summary: RingkasanLaporan,
        val recentReports: List<Laporan>,
        val allReports: List<Laporan>,
    ) : HomeContentState

    data class Error(val message: String) : HomeContentState
}

data class BuatLaporanInput(
    val judul: String,
    val kategori: KategoriLaporan?,
    val lokasi: String,
    val deskripsi: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val incidentTime: String? = null,
)

enum class ValidationErrorCode {
    TITLE_REQUIRED,
    TITLE_TOO_LONG,
    CATEGORY_REQUIRED,
    LOCATION_REQUIRED,
    LOCATION_TOO_LONG,
    DESCRIPTION_TOO_SHORT,
}

object BuatLaporanValidator {
    const val MAX_TITLE_LENGTH = 150
    const val MAX_LOCATION_LENGTH = 255
    const val MIN_DESCRIPTION_LENGTH = 10

    fun validate(input: BuatLaporanInput): Map<String, ValidationErrorCode> {
        val errors = linkedMapOf<String, ValidationErrorCode>()
        val title = input.judul.trim()
        val location = input.lokasi.trim()
        val description = input.deskripsi.trim()

        if (title.isEmpty()) {
            errors[FIELD_TITLE] = ValidationErrorCode.TITLE_REQUIRED
        } else if (title.length > MAX_TITLE_LENGTH) {
            errors[FIELD_TITLE] = ValidationErrorCode.TITLE_TOO_LONG
        }

        if (input.kategori == null || input.kategori.id <= 0L) {
            errors[FIELD_CATEGORY] = ValidationErrorCode.CATEGORY_REQUIRED
        }

        if (location.isEmpty()) {
            errors[FIELD_LOCATION] = ValidationErrorCode.LOCATION_REQUIRED
        } else if (location.length > MAX_LOCATION_LENGTH) {
            errors[FIELD_LOCATION] = ValidationErrorCode.LOCATION_TOO_LONG
        }

        if (description.length < MIN_DESCRIPTION_LENGTH) {
            errors[FIELD_DESCRIPTION] = ValidationErrorCode.DESCRIPTION_TOO_SHORT
        }

        return errors
    }

    const val FIELD_TITLE = "judul"
    const val FIELD_CATEGORY = "id_kategori"
    const val FIELD_LOCATION = "lokasi"
    const val FIELD_DESCRIPTION = "deskripsi"
}

object ReportFilterHelper {
    private const val RECENT_LIMIT = 3
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun buildReadyState(reports: List<Laporan>, totalServer: Int = reports.size): HomeContentState {
        if (reports.isEmpty() && totalServer == 0) {
            return HomeContentState.Empty
        }
        return HomeContentState.Ready(
            summary = RingkasanLaporan.dariDaftar(reports, totalServer),
            recentReports = reports.take(RECENT_LIMIT),
            allReports = reports,
        )
    }

    fun filterReports(
        reports: List<Laporan>,
        statusFilter: StatusLaporan?,
        query: String,
        categoryFilter: String? = null,
        periodFilter: ReportPeriodFilter = ReportPeriodFilter.SEMUA,
        referenceTimeMillis: Long = System.currentTimeMillis(),
    ): List<Laporan> {
        val needle = query.trim().lowercase()
        val catNeedle = categoryFilter?.trim()?.takeIf { it.isNotEmpty() }
        val cutoffMillis = when (periodFilter) {
            ReportPeriodFilter.SEMUA -> null
            ReportPeriodFilter.TUJUH_HARI -> referenceTimeMillis - 7L * DAY_MS
            ReportPeriodFilter.TIGA_PULUH_HARI -> referenceTimeMillis - 30L * DAY_MS
        }

        return reports.filter { item ->
            val matchesStatus = statusFilter == null || item.status == statusFilter
            val matchesCategory = catNeedle == null || item.kategori.equals(catNeedle, ignoreCase = true)
            val matchesQuery = needle.isEmpty() ||
                item.judul.lowercase().contains(needle) ||
                item.noLaporan.lowercase().contains(needle) ||
                item.lokasi.lowercase().contains(needle) ||
                item.kategori.lowercase().contains(needle)
            val matchesPeriod = if (cutoffMillis == null) {
                true
            } else {
                val parsed = parseReportDateMillis(item.tanggal)
                parsed == null || parsed >= cutoffMillis
            }
            matchesStatus && matchesCategory && matchesQuery && matchesPeriod
        }
    }

    private fun parseReportDateMillis(label: String): Long? {
        val trimmed = label.trim()
        if (trimmed.isEmpty() || trimmed == "-") return null
        val patterns = listOf("dd MMM yyyy", "yyyy-MM-dd")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.forLanguageTag("id-ID"))
                val parsed = sdf.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // Try fallback pattern.
            }
        }
        return null
    }
}
