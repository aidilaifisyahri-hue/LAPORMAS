package com.example.siaga.models

import com.example.siaga.helpers.DisasterDetailRecord
import com.google.gson.annotations.SerializedName
import java.io.Serializable

data class PetaKejadianDto(
    @SerializedName("id_laporan") val idLaporan: Long = 0L,
    @SerializedName("no_laporan") val noLaporan: String = "",
    @SerializedName("id_pengguna") val idPengguna: Long? = null,
    @SerializedName("id_kategori") val idKategori: Long = 0L,
    @SerializedName("judul") val judul: String = "",
    @SerializedName("deskripsi") val deskripsi: String = "",
    @SerializedName("kategori") val kategori: String = "",
    @SerializedName("lokasi") val lokasi: String = "",
    @SerializedName("lintang") val lintang: Double? = null,
    @SerializedName("bujur") val bujur: Double? = null,
    @SerializedName("waktu_kejadian") val waktuKejadian: String? = null,
    @SerializedName("dibuat_pada") val dibuatPada: String? = null,
    @SerializedName("status") val status: String = "menunggu",
    @SerializedName("sumber") val sumber: String? = null,
    @SerializedName("jarak_km") val jarakKm: Double? = null,
    @SerializedName("foto") val foto: List<FotoLaporanDto> = emptyList(),
)

data class PetaRiwayatRentangDto(
    @SerializedName("min_tahun") val minTahun: Int = 2026,
    @SerializedName("max_tahun") val maxTahun: Int = 2026,
)

data class PetaRiwayatItemDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("id_laporan") val idLaporan: Long? = null,
    @SerializedName("judul") val judul: String = "",
    @SerializedName("kategori") val kategori: String = "",
    @SerializedName("lokasi") val lokasi: String = "",
    @SerializedName("tanggal_kejadian") val tanggalKejadian: String? = null,
    @SerializedName("tahun") val tahun: Int = 2026,
    @SerializedName("deskripsi") val deskripsi: String = "",
    @SerializedName("lintang") val lintang: Double? = null,
    @SerializedName("bujur") val bujur: Double? = null,
    @SerializedName("sumber") val sumber: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("jarak_km") val jarakKm: Double? = null,
    @SerializedName("epoch_millis") val epochMillis: Long = 0L,
)

data class PetaRiwayatResponseDto(
    @SerializedName("rentang_tahun") val rentangTahun: PetaRiwayatRentangDto? = null,
    @SerializedName("items") val items: List<PetaRiwayatItemDto> = emptyList(),
)

data class PetaKejadianItem(
    val report: Laporan,
    val ownerUserId: Long? = null,
    val sumber: String,
    val jarakKm: Double? = null,
) : Serializable

data class PetaRiwayatEntry(
    val id: String,
    val reportId: Long? = null,
    val judul: String,
    val kategori: String,
    val lokasi: String,
    val tanggalLabel: String,
    val tahun: Int,
    val deskripsi: String,
    val latitude: Double,
    val longitude: Double,
    val sumber: String,
    val jarakKm: Double? = null,
    val epochMillis: Long = 0L,
    val detailRecord: DisasterDetailRecord? = null,
) : Serializable

data class PetaRiwayatResult(
    val minTahunData: Int,
    val maxTahunData: Int,
    val items: List<PetaRiwayatEntry>,
)

fun PetaKejadianDto.toDomain(): PetaKejadianItem? {
    val lat = lintang ?: return null
    val lon = bujur ?: return null
    val photoUrls = foto.mapNotNull { it.url?.takeIf { u -> u.isNotBlank() } ?: it.lokasiFoto?.takeIf { p -> p.isNotBlank() } }
    val statusDomain = StatusLaporan.dari(status)
    val report = Laporan(
        id = idLaporan,
        noLaporan = noLaporan.ifBlank { "LPR-$idLaporan" },
        judul = judul,
        deskripsi = deskripsi,
        kategori = kategori.ifBlank { "Lainnya" },
        lokasi = lokasi,
        status = statusDomain,
        tanggal = formatIsoDate(dibuatPada ?: waktuKejadian),
        idKategori = idKategori,
        lintang = lat,
        bujur = lon,
        waktuKejadian = waktuKejadian?.takeIf { it.isNotBlank() }?.let { formatIsoDate(it) },
        fotoUrls = photoUrls,
        idPengguna = idPengguna,
    )
    return PetaKejadianItem(
        report = report,
        ownerUserId = idPengguna,
        sumber = sumber?.takeIf { it.isNotBlank() } ?: "Laporan Masyarakat · LAPORMAS",
        jarakKm = jarakKm,
    )
}

fun PetaRiwayatItemDto.toDomain(): PetaRiwayatEntry? {
    val lat = lintang ?: return null
    val lon = bujur ?: return null
    val sourceStr = sumber?.takeIf { it.isNotBlank() } ?: "LAPORMAS"
    val cleanDate = tanggalKejadian?.takeIf { it.isNotBlank() } ?: tahun.toString()
    val officialGov = sourceStr.contains("BMKG", ignoreCase = true) ||
        sourceStr.contains("BNPB", ignoreCase = true) ||
        sourceStr.contains("BPBD", ignoreCase = true) ||
        sourceStr.contains("USGS", ignoreCase = true) ||
        sourceStr.contains("LAPORMAS", ignoreCase = true)

    val detail = com.example.siaga.helpers.DisasterDetailRecord(
        id = id.ifBlank { "riwayat_${lat}_${lon}_$tahun" },
        title = judul,
        category = kategori.ifBlank { "Lainnya" },
        dateLabel = cleanDate,
        year = tahun,
        scaleLabel = status?.replace("_", " ")?.replaceFirstChar { it.uppercase() },
        locationLabel = lokasi,
        latitude = lat,
        longitude = lon,
        photoCaption = "Sumber: $sourceStr",
        storyText = deskripsi.ifBlank { "Catatan kejadian $kategori di $lokasi." },
        whyProneText = "Kawasan $lokasi pernah mencatat kejadian $kategori yang terekam pada basis data siaga bencana.",
        affectedAreasText = lokasi,
        evacuationSummaryText = "Pantau arahan petugas BPBD dan rute evakuasi terdekat",
        relatedHazardName = lokasi,
        relatedHazardRisk = TingkatRisiko.SEDANG,
        relatedHazardDistanceKm = jarakKm ?: 0.0,
        relatedEvacPoint = TitikEvakuasi(
            id = (idLaporan ?: id.hashCode().toLong()),
            namaLokasi = "Posko Evakuasi Terdekat",
            alamat = lokasi,
            lintang = lat + 0.008,
            bujur = lon + 0.008,
            keterangan = "Titik kumpul rujukan di sekitar lokasi kejadian.",
            terverifikasi = true,
            isLocalOnly = true,
        ),
        sourceLabel = sourceStr,
        hasOfficialGovSource = officialGov,
        newsLinks = listOf(
            com.example.siaga.helpers.LocationNewsLink(
                headline = judul,
                publisherLine = "$sourceStr · $tahun",
                url = "https://www.bnpb.go.id/",
            ),
        ),
    )
    return PetaRiwayatEntry(
        id = detail.id,
        reportId = idLaporan,
        judul = judul,
        kategori = detail.category,
        lokasi = lokasi,
        tanggalLabel = cleanDate,
        tahun = tahun,
        deskripsi = detail.storyText,
        latitude = lat,
        longitude = lon,
        sumber = sourceStr,
        jarakKm = jarakKm,
        epochMillis = epochMillis,
        detailRecord = detail,
    )
}
