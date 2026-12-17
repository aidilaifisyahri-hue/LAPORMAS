package com.example.siaga.models

enum class LocationSource {
    GPS,
    MANUAL,
    DEFAULT,
}

enum class WeatherVisualType {
    SUN,
    CLOUD,
    RAIN,
}

enum class CuacaIconVariant {
    SUN,
    PARTLY_CLOUDY,
    CLOUDY,
    RAIN,
    STORM,
}

data class WilayahItem(
    val code: String,
    val name: String,
) {
    override fun toString(): String = name
}

data class GpsSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
    val provider: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class ResolvedLokasi(
    val adm4: String,
    val provinsi: String,
    val kotkab: String,
    val kecamatan: String,
    val desa: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val source: LocationSource = LocationSource.DEFAULT,
) {
    fun shortLabel(): String = listOf(desa, kecamatan, kotkab)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(", ")
}

data class PrakiraanSlot(
    val utcDatetime: String,
    val localDatetime: String,
    val dayLabel: String,
    val hourLabel: String,
    val tempC: Int?,
    val humidityPct: Int?,
    val weatherDesc: String,
    val weatherCode: Int?,
    val windSpeedKmh: Double?,
    val windFrom: String?,
    val cloudCoverPct: Int?,
    val visibilityText: String?,
    val precipProbPct: Int? = null,
) {
    fun visualType(): WeatherVisualType {
        val desc = weatherDesc.lowercase()
        return when {
            desc.contains("hujan") || desc.contains("petir") || desc.contains("badai") ||
                (weatherCode != null && weatherCode >= 60) -> WeatherVisualType.RAIN
            desc.contains("cerah") && !desc.contains("berawan") -> WeatherVisualType.SUN
            weatherCode == 0 || weatherCode == 1 -> WeatherVisualType.SUN
            else -> WeatherVisualType.CLOUD
        }
    }

    fun iconVariant(): CuacaIconVariant {
        val desc = weatherDesc.lowercase()
        return when {
            desc.contains("petir") || desc.contains("badai") || desc.contains("guntur") ||
                (weatherCode != null && weatherCode >= 95) -> CuacaIconVariant.STORM
            desc.contains("hujan") || desc.contains("gerimis") ||
                (weatherCode != null && weatherCode >= 51) -> CuacaIconVariant.RAIN
            desc.contains("cerah berawan") || weatherCode == 1 || weatherCode == 2 ->
                CuacaIconVariant.PARTLY_CLOUDY
            desc.contains("cerah") || weatherCode == 0 -> CuacaIconVariant.SUN
            else -> CuacaIconVariant.CLOUDY
        }
    }
}

data class DailyWeatherForecast(
    val dateIso: String,
    val dayTitle: String,
    val weatherDesc: String,
    val minTempC: Int?,
    val maxTempC: Int?,
    val iconVariant: CuacaIconVariant,
)

data class CuacaWilayah(
    val adm4: String,
    val provinsi: String,
    val kotkab: String,
    val kecamatan: String,
    val desa: String,
    val timezone: String,
    val analysisDate: String?,
    val currentSlot: PrakiraanSlot?,
    val upcomingSlots: List<PrakiraanSlot>,
    val isCachedFallback: Boolean = false,
    val fetchedAtLabel: String? = null,
    val dailyForecasts: List<DailyWeatherForecast> = emptyList(),
    val sourceLabel: String = "Layanan Data Cuaca",
    val latitude: Double? = null,
    val longitude: Double? = null,
) {
    fun locationLabel(): String = listOf(desa, kecamatan, kotkab, provinsi)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(", ")
}

data class GempaInfo(
    val tanggal: String,
    val jam: String,
    val dateTimeIso: String,
    val lintang: String,
    val bujur: String,
    val latitude: Double?,
    val longitude: Double?,
    val magnitude: Double?,
    val magnitudeText: String,
    val kedalaman: String,
    val wilayah: String,
    val potensi: String?,
    val dirasakan: String?,
    val shakemapFile: String?,
) {
    fun hasTsunamiPotential(): Boolean {
        val p = potensi?.lowercase().orEmpty()
        return p.contains("berpotensi tsunami") && !p.contains("tidak berpotensi")
    }

    fun shakemapUrl(): String? = shakemapFile?.takeIf { it.isNotBlank() }?.let {
        "https://data.bmkg.go.id/DataMKG/TEWS/$it"
    }
}

data class PreferensiNotifikasi(
    val gempa: Boolean = true,
    val cuacaEkstrem: Boolean = true,
    val banjirLongsor: Boolean = true,
    val peringatanAdmin: Boolean = true,
    val hanyaWilayahSaya: Boolean = true,
)

data class ReverseAddressHints(
    val provinceCandidates: List<String>,
    val regencyCandidates: List<String>,
    val districtCandidates: List<String>,
    val villageCandidates: List<String>,
    val readableAddress: String,
)

interface WeatherDiskCache {
    fun readWeatherJson(adm4: String): Pair<String, Long>?
    fun writeWeatherJson(adm4: String, rawJson: String, savedAtMillis: Long)
}
