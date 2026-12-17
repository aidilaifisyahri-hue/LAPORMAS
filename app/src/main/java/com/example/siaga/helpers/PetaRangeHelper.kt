package com.example.siaga.helpers

import com.example.siaga.models.PetaRiwayatEntry
import com.example.siaga.services.BmkgRepository
import java.util.Locale

data class YearBoundsState(
    val minAvailableYear: Int,
    val maxAvailableYear: Int,
    val selectedStartYear: Int,
    val selectedEndYear: Int,
) {
    val hasRange: Boolean get() = maxAvailableYear > minAvailableYear
}

/**
 * Pure helper for Riwayat year-range clamping and GPS proximity prioritization
 * on Tab Peta -> Riwayat (`UC13` & nearby-location sorting).
 */
object PetaRangeHelper {

    fun computeYearBoundsState(
        years: List<Int>,
        previousStart: Int?,
        previousEnd: Int?,
        fallbackYear: Int = 2026,
    ): YearBoundsState {
        val validYears = years.filter { it in 1900..2100 }
        val minAvail = validYears.minOrNull() ?: fallbackYear
        val maxAvail = validYears.maxOrNull() ?: minAvail
        if (maxAvail <= minAvail) {
            return YearBoundsState(
                minAvailableYear = minAvail,
                maxAvailableYear = minAvail,
                selectedStartYear = minAvail,
                selectedEndYear = minAvail,
            )
        }
        val rawStart = previousStart ?: minAvail
        val rawEnd = previousEnd ?: maxAvail
        val clampedStart = rawStart.coerceIn(minAvail, maxAvail)
        val clampedEnd = rawEnd.coerceIn(clampedStart, maxAvail)
        return YearBoundsState(
            minAvailableYear = minAvail,
            maxAvailableYear = maxAvail,
            selectedStartYear = clampedStart,
            selectedEndYear = clampedEnd,
        )
    }

    fun prioritizeHistoryByGps(
        entries: List<PetaRiwayatEntry>,
        userLat: Double?,
        userLon: Double?,
        minYear: Int,
        maxYear: Int,
        searchQuery: String = "",
    ): List<PetaRiwayatEntry> {
        val cleanQuery = searchQuery.trim()
        val withDistances = entries
            .filter { entry ->
                val yearMatch = entry.tahun in minYear..maxYear
                val queryMatch = cleanQuery.isBlank() ||
                    entry.judul.contains(cleanQuery, ignoreCase = true) ||
                    entry.lokasi.contains(cleanQuery, ignoreCase = true) ||
                    entry.kategori.contains(cleanQuery, ignoreCase = true)
                yearMatch && queryMatch
            }
            .map { entry ->
                val computedDist = when {
                    userLat != null && userLon != null ->
                        BmkgRepository.haversineKm(userLat, userLon, entry.latitude, entry.longitude)
                    else -> entry.jarakKm
                }
                entry.copy(jarakKm = computedDist)
            }

        return if (userLat != null && userLon != null) {
            withDistances.sortedWith(
                compareBy<PetaRiwayatEntry> { it.jarakKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.tahun }
                    .thenByDescending { it.epochMillis },
            )
        } else {
            withDistances.sortedWith(
                compareByDescending<PetaRiwayatEntry> { it.tahun }
                    .thenByDescending { it.epochMillis },
            )
        }
    }

    fun formatDistanceKm(km: Double?): String? {
        if (km == null || km.isNaN() || km.isInfinite()) return null
        return if (km < 1.0) {
            val meters = (km * 1000.0).toInt().coerceAtLeast(10)
            "$meters m"
        } else {
            String.format(Locale.forLanguageTag("id-ID"), "%.1f km", km)
        }
    }
}
