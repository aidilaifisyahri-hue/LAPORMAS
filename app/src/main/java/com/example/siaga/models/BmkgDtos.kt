package com.example.siaga.models

import com.google.gson.annotations.SerializedName

data class BmkgCuacaResponseDto(
    @SerializedName("lokasi") val lokasi: BmkgLokasiDto? = null,
    @SerializedName("data") val data: List<BmkgCuacaDataDto>? = null,
)

data class BmkgLokasiDto(
    @SerializedName("adm1") val adm1: String? = null,
    @SerializedName("adm2") val adm2: String? = null,
    @SerializedName("adm3") val adm3: String? = null,
    @SerializedName("adm4") val adm4: String? = null,
    @SerializedName("provinsi") val provinsi: String? = null,
    @SerializedName("kotkab") val kotkab: String? = null,
    @SerializedName("kecamatan") val kecamatan: String? = null,
    @SerializedName("desa") val desa: String? = null,
    @SerializedName("lon") val lon: Double? = null,
    @SerializedName("lat") val lat: Double? = null,
    @SerializedName("timezone") val timezone: String? = null,
)

data class BmkgCuacaDataDto(
    @SerializedName("lokasi") val lokasi: BmkgLokasiDto? = null,
    @SerializedName("cuaca") val cuaca: List<List<BmkgCuacaSlotDto>>? = null,
)

data class BmkgCuacaSlotDto(
    @SerializedName("datetime") val datetime: String? = null,
    @SerializedName("utc_datetime") val utcDatetime: String? = null,
    @SerializedName("local_datetime") val localDatetime: String? = null,
    @SerializedName("t") val t: Double? = null,
    @SerializedName("hu") val hu: Double? = null,
    @SerializedName("tcc") val tcc: Double? = null,
    @SerializedName("tp") val tp: Double? = null,
    @SerializedName("weather") val weather: Int? = null,
    @SerializedName("weather_desc") val weatherDesc: String? = null,
    @SerializedName("weather_desc_en") val weatherDescEn: String? = null,
    @SerializedName("wd_deg") val wdDeg: Double? = null,
    @SerializedName("wd") val wd: String? = null,
    @SerializedName("ws") val ws: Double? = null,
    // BMKG sends "" when visibility is absent, so String avoids Gson number parse failures.
    @SerializedName("vs") val vs: String? = null,
    @SerializedName("vs_text") val vsText: String? = null,
    @SerializedName("analysis_date") val analysisDate: String? = null,
)

data class BmkgGempaSingleResponseDto(
    @SerializedName("Infogempa") val infoGempa: BmkgGempaSingleWrapperDto? = null,
)

data class BmkgGempaSingleWrapperDto(
    @SerializedName("gempa") val gempa: BmkgGempaDto? = null,
)

data class BmkgGempaListResponseDto(
    @SerializedName("Infogempa") val infoGempa: BmkgGempaListWrapperDto? = null,
)

data class BmkgGempaListWrapperDto(
    @SerializedName("gempa") val gempa: List<BmkgGempaDto>? = null,
)

data class BmkgGempaDto(
    @SerializedName("Tanggal") val tanggal: String? = null,
    @SerializedName("Jam") val jam: String? = null,
    @SerializedName("DateTime") val dateTime: String? = null,
    @SerializedName("Coordinates") val coordinates: String? = null,
    @SerializedName("Lintang") val lintang: String? = null,
    @SerializedName("Bujur") val bujur: String? = null,
    @SerializedName("Magnitude") val magnitude: String? = null,
    @SerializedName("Kedalaman") val kedalaman: String? = null,
    @SerializedName("Wilayah") val wilayah: String? = null,
    @SerializedName("Potensi") val potensi: String? = null,
    @SerializedName("Dirasakan") val dirasakan: String? = null,
    @SerializedName("Shakemap") val shakemap: String? = null,
)

data class WilayahResponseDto(
    @SerializedName("data") val data: List<WilayahItemDto>? = null,
)

data class WilayahItemDto(
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val name: String? = null,
)

data class NominatimReverseDto(
    @SerializedName("display_name") val displayName: String? = null,
    @SerializedName("address") val address: NominatimAddressDto? = null,
)

data class NominatimAddressDto(
    @SerializedName("village") val village: String? = null,
    @SerializedName("suburb") val suburb: String? = null,
    @SerializedName("hamlet") val hamlet: String? = null,
    @SerializedName("neighbourhood") val neighbourhood: String? = null,
    @SerializedName("city_district") val cityDistrict: String? = null,
    @SerializedName("subdistrict") val subdistrict: String? = null,
    @SerializedName("municipality") val municipality: String? = null,
    @SerializedName("county") val county: String? = null,
    @SerializedName("city") val city: String? = null,
    @SerializedName("town") val town: String? = null,
    @SerializedName("state") val state: String? = null,
    @SerializedName("road") val road: String? = null,
)

data class OpenMeteoForecastDto(
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("timezone") val timezone: String? = null,
    @SerializedName("current") val current: OpenMeteoCurrentDto? = null,
    @SerializedName("hourly") val hourly: OpenMeteoHourlyDto? = null,
    @SerializedName("daily") val daily: OpenMeteoDailyDto? = null,
)

data class OpenMeteoCurrentDto(
    @SerializedName("time") val time: String? = null,
    @SerializedName("temperature_2m") val temperature2m: Double? = null,
    @SerializedName("relative_humidity_2m") val relativeHumidity2m: Double? = null,
    @SerializedName("precipitation") val precipitation: Double? = null,
    @SerializedName("weather_code") val weatherCode: Int? = null,
    @SerializedName("cloud_cover") val cloudCover: Double? = null,
    @SerializedName("wind_speed_10m") val windSpeed10m: Double? = null,
)

data class OpenMeteoHourlyDto(
    @SerializedName("time") val time: List<String>? = null,
    @SerializedName("temperature_2m") val temperature2m: List<Double?>? = null,
    @SerializedName("relative_humidity_2m") val relativeHumidity2m: List<Double?>? = null,
    @SerializedName("precipitation_probability") val precipitationProbability: List<Double?>? = null,
    @SerializedName("weather_code") val weatherCode: List<Int?>? = null,
    @SerializedName("wind_speed_10m") val windSpeed10m: List<Double?>? = null,
)

data class OpenMeteoDailyDto(
    @SerializedName("time") val time: List<String>? = null,
    @SerializedName("weather_code") val weatherCode: List<Int?>? = null,
    @SerializedName("temperature_2m_max") val temperature2mMax: List<Double?>? = null,
    @SerializedName("temperature_2m_min") val temperature2mMin: List<Double?>? = null,
    @SerializedName("precipitation_probability_max") val precipitationProbabilityMax: List<Double?>? = null,
)

data class RainViewerMapsDto(
    @SerializedName("host") val host: String? = null,
    @SerializedName("radar") val radar: RainViewerRadarDto? = null,
)

data class RainViewerRadarDto(
    @SerializedName("past") val past: List<RainViewerFrameDto>? = null,
    @SerializedName("nowcast") val nowcast: List<RainViewerFrameDto>? = null,
)

data class RainViewerFrameDto(
    @SerializedName("time") val time: Long? = null,
    @SerializedName("path") val path: String? = null,
)
