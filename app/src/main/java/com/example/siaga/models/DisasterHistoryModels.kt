package com.example.siaga.models

import com.google.gson.annotations.SerializedName
import java.io.Serializable

data class RiwayatBencanaItem(
    val id: String,
    val judul: String,
    val kategori: String,
    val lokasi: String,
    val waktuLabel: String,
    val epochMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val sumber: String,
    val deskripsi: String,
    val tingkatKeparahan: String? = null,
) : Serializable

data class PetaBencanaReportsResponseDto(
    @SerializedName("statusCode") val statusCode: Int? = null,
    @SerializedName("result") val result: PetaBencanaFeatureCollectionDto? = null,
)

data class PetaBencanaFeatureCollectionDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("features") val features: List<PetaBencanaFeatureDto>? = null,
)

data class PetaBencanaFeatureDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("geometry") val geometry: PetaBencanaGeometryDto? = null,
    @SerializedName("properties") val properties: PetaBencanaPropertiesDto? = null,
)

data class PetaBencanaGeometryDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("coordinates") val coordinates: List<Double>? = null,
)

data class PetaBencanaPropertiesDto(
    @SerializedName("pkey") val pkey: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("source") val source: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("disaster_type") val disasterType: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("tags") val tags: PetaBencanaTagsDto? = null,
)

data class PetaBencanaTagsDto(
    @SerializedName("district_id") val districtId: String? = null,
    @SerializedName("instance_region_code") val instanceRegionCode: String? = null,
)

data class UsgsEarthquakeResponseDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("features") val features: List<UsgsFeatureDto>? = null,
)

data class UsgsFeatureDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("properties") val properties: UsgsPropertiesDto? = null,
    @SerializedName("geometry") val geometry: UsgsGeometryDto? = null,
)

data class UsgsPropertiesDto(
    @SerializedName("mag") val mag: Double? = null,
    @SerializedName("place") val place: String? = null,
    @SerializedName("time") val time: Long? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("tsunami") val tsunami: Int? = null,
    @SerializedName("url") val url: String? = null,
)

data class UsgsGeometryDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("coordinates") val coordinates: List<Double>? = null,
)
