package com.example.siaga.helpers

import com.example.siaga.models.CuacaWilayah
import com.example.siaga.models.GempaInfo
import com.example.siaga.models.PeringatanDini
import com.example.siaga.models.PreferensiNotifikasi
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.TingkatPeringatan
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class EvaluatedWarningItem(
    val warning: PeringatanDini,
    val isSafetyOverride: Boolean = false,
)

/**
 * Evaluates automatic early warnings from BMKG feeds + Admin/Server bulletins (`UC20`)
 * and filters them against user notification preferences (`UC23`) while preserving critical safety overrides.
 */
object EarlyWarningEvaluator {

    fun evaluate(
        cuaca: CuacaWilayah?,
        gempa: GempaInfo?,
        serverWarnings: List<PeringatanDini>,
        userLokasi: ResolvedLokasi?,
    ): List<PeringatanDini> {
        val result = mutableListOf<PeringatanDini>()

        serverWarnings
            .filter { it.aktif && !it.dibatalkan }
            .forEach { result.add(it) }

        gempa?.let { info ->
            buildEarthquakeWarning(info, userLokasi)?.let { result.add(it) }
        }

        cuaca?.let { wilayah ->
            buildWeatherWarning(wilayah)?.let { result.add(it) }
        }

        return result
            .distinctBy { it.id }
            .sortedByDescending { severityRank(it.tingkat) }
    }

    fun filterForPreferences(
        warnings: List<PeringatanDini>,
        preferences: PreferensiNotifikasi,
        userLokasi: ResolvedLokasi?,
    ): List<EvaluatedWarningItem> {
        return warnings.mapNotNull { warning ->
            if (!warning.aktif || warning.dibatalkan) return@mapNotNull null

            val isCriticalOverride = warning.tingkat == TingkatPeringatan.AWAS ||
                warning.jenisBahaya.contains("tsunami", ignoreCase = true)

            if (isCriticalOverride) {
                val mutedByUser = !matchesCategoryPreference(warning, preferences) ||
                    (preferences.hanyaWilayahSaya && !matchesLocationScope(warning, userLokasi))
                return@mapNotNull EvaluatedWarningItem(
                    warning = warning,
                    isSafetyOverride = mutedByUser,
                )
            }

            if (!matchesCategoryPreference(warning, preferences)) return@mapNotNull null
            if (preferences.hanyaWilayahSaya && !matchesLocationScope(warning, userLokasi)) {
                return@mapNotNull null
            }
            EvaluatedWarningItem(warning = warning, isSafetyOverride = false)
        }
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val radiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return radiusKm * c
    }

    private fun buildEarthquakeWarning(gempa: GempaInfo, userLokasi: ResolvedLokasi?): PeringatanDini? {
        val magnitude = gempa.magnitude ?: return null
        val distanceKm = if (userLokasi?.latitude != null &&
            userLokasi.longitude != null &&
            gempa.latitude != null &&
            gempa.longitude != null
        ) {
            haversineKm(userLokasi.latitude, userLokasi.longitude, gempa.latitude, gempa.longitude)
        } else {
            null
        }

        val tsunami = gempa.hasTsunamiPotential()
        val tingkat = when {
            tsunami || magnitude >= 6.0 -> TingkatPeringatan.AWAS
            magnitude >= 5.0 -> TingkatPeringatan.SIAGA
            magnitude >= 4.0 && distanceKm != null && distanceKm <= 150.0 -> TingkatPeringatan.INFO
            else -> return null
        }

        val jenis = if (tsunami) {
            "Gempa M ${gempa.magnitudeText} dan Potensi Tsunami"
        } else {
            "Gempa M ${gempa.magnitudeText}"
        }

        val distanceNote = distanceKm?.let {
            String.format(Locale.US, " (~%.0f km dari lokasi Anda)", it)
        }.orEmpty()

        val saran = if (tsunami) {
            "Segera menjauh dari wilayah pantai menuju dataran tinggi atau titik evakuasi resmi."
        } else if (tingkat == TingkatPeringatan.AWAS) {
            "Waspadai gempa susulan, jauhi bangunan retak, dan pantau jalur evakuasi terdekat."
        } else {
            "Tetap tenang, periksa kondisi bangunan sekitar, dan pantau informasi resmi BMKG."
        }

        val idSuffix = gempa.dateTimeIso.ifBlank { "${gempa.tanggal}_${gempa.jam}" }
            .replace(Regex("[^A-Za-z0-9_-]"), "")
        return PeringatanDini(
            id = "bmkg-gempa-$idSuffix",
            jenisBahaya = jenis,
            wilayahSasaran = gempa.wilayah,
            tingkat = tingkat,
            pesan = "Gempa bumi M ${gempa.magnitudeText} kedalaman ${gempa.kedalaman} di ${gempa.wilayah}$distanceNote.",
            saranKewaspadaan = saran,
            masaBerlaku = "${gempa.tanggal} ${gempa.jam}",
            sumber = "Otomatis dari BMKG TEWS",
            isOtomatis = true,
            aktif = true,
            dibatalkan = false,
        )
    }

    private fun buildWeatherWarning(cuaca: CuacaWilayah): PeringatanDini? {
        val candidates = (listOfNotNull(cuaca.currentSlot) + cuaca.upcomingSlots.take(3))
        if (candidates.isEmpty()) return null

        val severeSlot = candidates.firstOrNull { slot ->
            val desc = slot.weatherDesc.lowercase()
            desc.contains("petir") ||
                desc.contains("hujan lebat") ||
                desc.contains("sangat lebat") ||
                desc.contains("ekstrem") ||
                (slot.windSpeedKmh ?: 0.0) >= 35.0 ||
                slot.weatherCode in setOf(63, 65, 95, 97)
        }

        val moderateRainCount = candidates.count { slot ->
            val desc = slot.weatherDesc.lowercase()
            desc.contains("hujan sedang") || slot.weatherCode == 61
        }

        val targetSlot = severeSlot ?: if (moderateRainCount >= 2) {
            candidates.firstOrNull {
                it.weatherDesc.lowercase().contains("hujan sedang") || it.weatherCode == 61
            }
        } else {
            null
        } ?: return null

        val isSevere = severeSlot != null
        val tingkat = if (isSevere) TingkatPeringatan.SIAGA else TingkatPeringatan.INFO
        val wilayahLabel = cuaca.locationLabel().ifBlank { "Wilayah terpilih (${cuaca.adm4})" }
        val windNote = targetSlot.windSpeedKmh?.let { String.format(Locale.US, ", angin %.0f km/j", it) }.orEmpty()
        val idTime = targetSlot.utcDatetime.ifBlank { targetSlot.localDatetime }
            .replace(Regex("[^A-Za-z0-9_-]"), "")

        return PeringatanDini(
            id = "bmkg-cuaca-${cuaca.adm4}-$idTime",
            jenisBahaya = if (isSevere) "Cuaca Ekstrem & Potensi Banjir" else "Hujan Berkelanjutan",
            wilayahSasaran = wilayahLabel,
            tingkat = tingkat,
            pesan = "BMKG memprakirakan ${targetSlot.weatherDesc} pada ${targetSlot.dayLabel} ${targetSlot.hourLabel} di $wilayahLabel$windNote.",
            saranKewaspadaan = if (isSevere) {
                "Waspadai genangan, banjir, dan pohon tumbang. Laporkan kejadian darurat melalui menu Lapor."
            } else {
                "Siapkan langkah antisipasi drainase dan pantau pembaruan prakiraan BMKG."
            },
            masaBerlaku = "${targetSlot.dayLabel} ${targetSlot.hourLabel}",
            sumber = if (cuaca.isCachedFallback) "Cache BMKG Prakiraan" else "Otomatis dari BMKG Prakiraan",
            isOtomatis = true,
            aktif = true,
            dibatalkan = false,
        )
    }

    private fun matchesCategoryPreference(
        warning: PeringatanDini,
        preferences: PreferensiNotifikasi,
    ): Boolean {
        val text = "${warning.jenisBahaya} ${warning.pesan}".lowercase()
        return when {
            !warning.isOtomatis -> preferences.peringatanAdmin
            text.contains("gempa") || text.contains("tsunami") -> preferences.gempa
            text.contains("banjir") || text.contains("longsor") ->
                preferences.banjirLongsor || preferences.cuacaEkstrem
            else -> preferences.cuacaEkstrem
        }
    }

    private fun matchesLocationScope(
        warning: PeringatanDini,
        userLokasi: ResolvedLokasi?,
    ): Boolean {
        if (userLokasi == null) return true
        val target = warning.wilayahSasaran.lowercase()
        if (target.isBlank() ||
            target.contains("nasional") ||
            target.contains("seluruh") ||
            target.contains("indonesia")
        ) {
            return true
        }
        val tokens = listOf(userLokasi.desa, userLokasi.kecamatan, userLokasi.kotkab, userLokasi.provinsi)
            .map { it.trim().lowercase() }
            .filter { it.length >= 3 }
        if (tokens.isEmpty()) return true
        return tokens.any { token -> target.contains(token) }
    }

    private fun severityRank(tingkat: TingkatPeringatan): Int = when (tingkat) {
        TingkatPeringatan.AWAS -> 3
        TingkatPeringatan.SIAGA -> 2
        TingkatPeringatan.INFO -> 1
    }
}
