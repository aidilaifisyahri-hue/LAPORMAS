package com.example.siaga.models

import com.google.gson.annotations.SerializedName
import java.io.Serializable

enum class StatusTitikRawan(val nilai: String, val label: String) {
    TERVERIFIKASI("terverifikasi", "Terverifikasi"),
    PERLU_KAJIAN("perlu_kajian", "Perlu Kajian"),
    TIDAK_DITETAPKAN("tidak_ditetapkan", "Tidak Ditetapkan");

    companion object {
        fun dari(nilai: String?): StatusTitikRawan = when (nilai?.trim()?.lowercase()) {
            "terverifikasi" -> TERVERIFIKASI
            "tidak_ditetapkan" -> TIDAK_DITETAPKAN
            else -> PERLU_KAJIAN
        }
    }
}

enum class TingkatRisiko(val label: String) {
    RENDAH("Rendah"),
    SEDANG("Sedang"),
    TINGGI("Tinggi");

    companion object {
        fun dari(nilai: String?): TingkatRisiko = when (nilai?.trim()?.lowercase()) {
            "tinggi", "kritis" -> TINGGI
            "rendah" -> RENDAH
            else -> SEDANG
        }

        fun dariNullable(nilai: String?): TingkatRisiko? = when (nilai?.trim()?.lowercase()) {
            "tinggi", "kritis" -> TINGGI
            "sedang" -> SEDANG
            "rendah" -> RENDAH
            else -> null
        }
    }
}

data class TitikRawan(
    val id: Long,
    val namaLokasi: String,
    val jenisAncaman: String,
    val tingkatRisiko: TingkatRisiko,
    val lintang: Double,
    val bujur: Double,
    val sumberData: String,
    val tanggalTinjauan: String,
    val status: StatusTitikRawan = StatusTitikRawan.PERLU_KAJIAN,
    val alasanKeputusan: String? = null,
    val isLocalOnly: Boolean = false,
    val tingkatRisikoTersedia: Boolean = true,
    val jarakKm: Double? = null,
) : Serializable

data class TitikEvakuasi(
    val id: Long,
    val namaLokasi: String,
    val alamat: String,
    val lintang: Double,
    val bujur: Double,
    val keterangan: String,
    val kapasitas: String? = null,
    val terverifikasi: Boolean = true,
    val isLocalOnly: Boolean = false,
) : Serializable

enum class TingkatPeringatan(val label: String) {
    INFO("Waspada"),
    SIAGA("Siaga"),
    AWAS("Awas");

    companion object {
        fun dari(nilai: String?): TingkatPeringatan = when (nilai?.trim()?.lowercase()) {
            "awas", "tinggi" -> AWAS
            "siaga" -> SIAGA
            else -> INFO
        }
    }
}

data class PeringatanDini(
    val id: String,
    val jenisBahaya: String,
    val wilayahSasaran: String,
    val tingkat: TingkatPeringatan,
    val pesan: String,
    val saranKewaspadaan: String,
    val masaBerlaku: String,
    val sumber: String,
    val isOtomatis: Boolean,
    val aktif: Boolean = true,
    val dibatalkan: Boolean = false,
    val riwayatPerubahan: List<String> = emptyList(),
    val isLocalOnly: Boolean = false,
) : Serializable

data class TitikRawanDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("nama_lokasi") val namaLokasi: String = "",
    @SerializedName("jenis_ancaman") val jenisAncaman: String = "",
    @SerializedName("tingkat_risiko") val tingkatRisiko: String? = null,
    @SerializedName("lintang") val lintang: Double = 0.0,
    @SerializedName("bujur") val bujur: Double = 0.0,
    @SerializedName("sumber_data") val sumberData: String = "",
    @SerializedName("tanggal_tinjauan") val tanggalTinjauan: String? = null,
    @SerializedName("status") val status: String = "perlu_kajian",
    @SerializedName("alasan_keputusan") val alasanKeputusan: String? = null,
    @SerializedName("jarak_km") val jarakKm: Double? = null,
)

data class TitikEvakuasiDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("nama_lokasi") val namaLokasi: String = "",
    @SerializedName("alamat") val alamat: String = "",
    @SerializedName("lintang") val lintang: Double = 0.0,
    @SerializedName("bujur") val bujur: Double = 0.0,
    @SerializedName("keterangan") val keterangan: String = "",
    @SerializedName("kapasitas") val kapasitas: String? = null,
    @SerializedName("terverifikasi") val terverifikasi: Boolean = true,
)

data class PeringatanDiniDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("jenis_bahaya") val jenisBahaya: String = "",
    @SerializedName("wilayah_sasaran") val wilayahSasaran: String = "",
    @SerializedName("tingkat") val tingkat: String = "waspada",
    @SerializedName("pesan") val pesan: String = "",
    @SerializedName("saran_kewaspadaan") val saranKewaspadaan: String = "",
    @SerializedName("masa_berlaku") val masaBerlaku: String = "",
    @SerializedName("sumber") val sumber: String = "",
    @SerializedName("aktif") val aktif: Boolean = true,
    @SerializedName("dibatalkan") val dibatalkan: Boolean = false,
)

fun TitikRawanDto.toDomain(): TitikRawan {
    val parsedRisk = TingkatRisiko.dariNullable(tingkatRisiko)
    return TitikRawan(
        id = id,
        namaLokasi = namaLokasi,
        jenisAncaman = jenisAncaman,
        tingkatRisiko = parsedRisk ?: TingkatRisiko.SEDANG,
        lintang = lintang,
        bujur = bujur,
        sumberData = sumberData.ifBlank { "Data wilayah rawan" },
        tanggalTinjauan = tanggalTinjauan.orEmpty(),
        status = StatusTitikRawan.dari(status),
        alasanKeputusan = alasanKeputusan,
        tingkatRisikoTersedia = parsedRisk != null,
        jarakKm = jarakKm,
    )
}

fun TitikRawan.toDto(): TitikRawanDto = TitikRawanDto(
    id = id,
    namaLokasi = namaLokasi,
    jenisAncaman = jenisAncaman,
    tingkatRisiko = tingkatRisiko.name.lowercase(),
    lintang = lintang,
    bujur = bujur,
    sumberData = sumberData,
    tanggalTinjauan = tanggalTinjauan,
    status = status.nilai,
    alasanKeputusan = alasanKeputusan,
)

fun TitikEvakuasiDto.toDomain(): TitikEvakuasi = TitikEvakuasi(
    id = id,
    namaLokasi = namaLokasi,
    alamat = alamat,
    lintang = lintang,
    bujur = bujur,
    keterangan = keterangan,
    kapasitas = kapasitas,
    terverifikasi = terverifikasi,
)

fun TitikEvakuasi.toDto(): TitikEvakuasiDto = TitikEvakuasiDto(
    id = id,
    namaLokasi = namaLokasi,
    alamat = alamat,
    lintang = lintang,
    bujur = bujur,
    keterangan = keterangan,
    kapasitas = kapasitas,
    terverifikasi = terverifikasi,
)

fun PeringatanDiniDto.toDomain(): PeringatanDini = PeringatanDini(
    id = id,
    jenisBahaya = jenisBahaya,
    wilayahSasaran = wilayahSasaran,
    tingkat = TingkatPeringatan.dari(tingkat),
    pesan = pesan,
    saranKewaspadaan = saranKewaspadaan,
    masaBerlaku = masaBerlaku,
    sumber = sumber,
    isOtomatis = false,
    aktif = aktif,
    dibatalkan = dibatalkan,
)

fun PeringatanDini.toDto(): PeringatanDiniDto = PeringatanDiniDto(
    id = id,
    jenisBahaya = jenisBahaya,
    wilayahSasaran = wilayahSasaran,
    tingkat = tingkat.name.lowercase(),
    pesan = pesan,
    saranKewaspadaan = saranKewaspadaan,
    masaBerlaku = masaBerlaku,
    sumber = sumber,
    aktif = aktif,
    dibatalkan = dibatalkan,
)
