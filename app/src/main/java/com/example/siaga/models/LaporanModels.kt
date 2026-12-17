package com.example.siaga.models

import com.google.gson.annotations.SerializedName
import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.Locale

enum class StatusLaporan(val nilai: String, val label: String) {
    MENUNGGU("menunggu", "Menunggu Verifikasi"),
    PERLU_INFO("perlu_informasi_tambahan", "Perlu Info Tambahan"),
    DIVERIFIKASI("diverifikasi", "Terverifikasi"),
    DIPROSES("diproses", "Dalam Penanganan"),
    SELESAI("selesai", "Selesai"),
    DITOLAK("ditolak", "Ditolak");

    companion object {
        fun dari(nilai: String): StatusLaporan = when (nilai.trim().lowercase()) {
            "menunggu", "menunggu_verifikasi" -> MENUNGGU
            "perlu_informasi_tambahan", "perlu_info" -> PERLU_INFO
            "diverifikasi", "terverifikasi" -> DIVERIFIKASI
            "diproses", "dalam_penanganan" -> DIPROSES
            "selesai" -> SELESAI
            "ditolak" -> DITOLAK
            else -> MENUNGGU
        }
    }
}

data class KategoriLaporan(
    val id: Long,
    val nama: String,
    val keterangan: String? = null,
    val aktif: Boolean = true,
) : Serializable {
    override fun toString(): String = nama
}

data class RiwayatStatus(
    val id: Long,
    val statusLama: String?,
    val statusBaru: String,
    val catatan: String?,
    val dibuatPada: String,
    val olehNama: String?,
    val olehPeran: String?,
) : Serializable

data class Tanggapan(
    val id: Long,
    val isi: String,
    val dibuatPada: String,
    val pemberiNama: String?,
    val pemberiPeran: String?,
) : Serializable

data class Laporan(
    val id: Long,
    val noLaporan: String,
    val judul: String,
    val deskripsi: String,
    val kategori: String,
    val lokasi: String,
    val status: StatusLaporan,
    val tanggal: String,
    val idKategori: Long = 0L,
    val riwayat: List<RiwayatStatus> = emptyList(),
    val tanggapan: List<Tanggapan> = emptyList(),
    val lintang: Double? = null,
    val bujur: Double? = null,
    val waktuKejadian: String? = null,
    val fotoUrls: List<String> = emptyList(),
    val idPengguna: Long? = null,
) : Serializable

data class RingkasanLaporan(
    val total: Int = 0,
    val menunggu: Int = 0,
    val perluInfo: Int = 0,
    val diverifikasi: Int = 0,
    val diproses: Int = 0,
    val selesai: Int = 0,
    val ditolak: Int = 0,
    val perKategori: Map<String, Int> = emptyMap(),
) {
    companion object {
        fun dariDaftar(daftar: List<Laporan>, totalServer: Int = daftar.size): RingkasanLaporan {
            var menunggu = 0
            var perluInfo = 0
            var diverifikasi = 0
            var diprosesOnly = 0
            var selesai = 0
            var ditolak = 0
            val catCounts = linkedMapOf<String, Int>()
            for (item in daftar) {
                catCounts[item.kategori] = (catCounts[item.kategori] ?: 0) + 1
                when (item.status) {
                    StatusLaporan.MENUNGGU -> menunggu++
                    StatusLaporan.PERLU_INFO -> perluInfo++
                    StatusLaporan.DIVERIFIKASI -> diverifikasi++
                    StatusLaporan.DIPROSES -> diprosesOnly++
                    StatusLaporan.SELESAI -> selesai++
                    StatusLaporan.DITOLAK -> ditolak++
                }
            }
            return RingkasanLaporan(
                total = maxOf(totalServer, daftar.size),
                menunggu = menunggu,
                perluInfo = perluInfo,
                diverifikasi = diverifikasi,
                diproses = diverifikasi + diprosesOnly,
                selesai = selesai,
                ditolak = ditolak,
                perKategori = catCounts,
            )
        }
    }
}

data class TanggapanRequestBody(
    @SerializedName("isi_tanggapan") val isiTanggapan: String,
)

data class AdminUpdateStatusRequestBody(
    @SerializedName("status") val status: String,
    @SerializedName("catatan") val catatan: String? = null,
    @SerializedName("alasan") val alasan: String? = null,
    @SerializedName("id_petugas") val idPetugas: Long? = null,
)

data class KategoriUpsertRequestBody(
    @SerializedName("nama_kategori") val namaKategori: String,
    @SerializedName("keterangan") val keterangan: String? = null,
    @SerializedName("aktif") val aktif: Boolean = true,
)

data class KategoriDto(
    @SerializedName("id_kategori") val idKategori: Long,
    @SerializedName("nama_kategori") val namaKategori: String,
    @SerializedName("keterangan") val keterangan: String? = null,
    @SerializedName("aktif") val aktif: Boolean = true,
)

data class LaporanPageDto(
    @SerializedName(value = "data", alternate = ["items"]) val items: List<LaporanDto> = emptyList(),
    @SerializedName("current_page") val currentPage: Int = 1,
    @SerializedName("last_page") val lastPage: Int = 1,
    @SerializedName("per_page") val perPage: Int = 10,
    @SerializedName("total") val total: Int = 0,
)

data class RiwayatStatusDto(
    @SerializedName("id_riwayat") val idRiwayat: Long,
    @SerializedName("status_lama") val statusLama: String? = null,
    @SerializedName("status_baru") val statusBaru: String,
    @SerializedName("catatan") val catatan: String? = null,
    @SerializedName("dibuat_pada") val dibuatPada: String? = null,
    @SerializedName(value = "pengguna", alternate = ["oleh"]) val oleh: AktorDto? = null,
)

data class TanggapanDto(
    @SerializedName("id_tanggapan") val idTanggapan: Long,
    @SerializedName("isi_tanggapan") val isiTanggapan: String,
    @SerializedName("dibuat_pada") val dibuatPada: String? = null,
    @SerializedName(value = "pengguna", alternate = ["pemberi"]) val pemberi: AktorDto? = null,
)

data class FotoLaporanDto(
    @SerializedName("id_foto") val idFoto: Long? = null,
    @SerializedName("lokasi_foto") val lokasiFoto: String? = null,
    @SerializedName(value = "url_foto", alternate = ["url"]) val url: String? = null,
)

data class LaporanDto(
    @SerializedName("id_laporan") val idLaporan: Long,
    @SerializedName("no_laporan") val noLaporan: String,
    @SerializedName("id_pengguna") val idPengguna: Long,
    @SerializedName("id_kategori") val idKategori: Long,
    @SerializedName("judul") val judul: String,
    @SerializedName("deskripsi") val deskripsi: String,
    @SerializedName("lokasi") val lokasi: String,
    @SerializedName("status") val status: String,
    @SerializedName("lintang") val lintang: Double? = null,
    @SerializedName("bujur") val bujur: Double? = null,
    @SerializedName("waktu_kejadian") val waktuKejadian: String? = null,
    @SerializedName("nama_kategori") val namaKategori: String? = null,
    @SerializedName("kategori") val kategori: KategoriDto? = null,
    @SerializedName("foto") val foto: List<FotoLaporanDto>? = null,
    @SerializedName("foto_laporan") val fotoLaporan: List<FotoLaporanDto>? = null,
    @SerializedName("riwayat_status") val riwayatStatus: List<RiwayatStatusDto>? = null,
    @SerializedName("tanggapan") val tanggapan: List<TanggapanDto>? = null,
    @SerializedName("dibuat_pada") val dibuatPada: String? = null,
    @SerializedName("diubah_pada") val diubahPada: String? = null,
)

fun TanggapanDto.toDomain(): Tanggapan = Tanggapan(
    id = idTanggapan,
    isi = isiTanggapan,
    dibuatPada = formatIsoDate(dibuatPada),
    pemberiNama = pemberi?.nama,
    pemberiPeran = pemberi?.peran,
)

fun LaporanDto.toDomain(): Laporan {
    val categoryName = namaKategori ?: kategori?.namaKategori ?: "Lainnya"
    val photos = (foto.orEmpty() + fotoLaporan.orEmpty())
        .mapNotNull { it.url?.takeIf { url -> url.isNotBlank() } ?: it.lokasiFoto?.takeIf { path -> path.isNotBlank() } }
        .distinct()
    return Laporan(
        id = idLaporan,
        noLaporan = noLaporan,
        judul = judul,
        deskripsi = deskripsi,
        kategori = categoryName,
        lokasi = lokasi,
        status = StatusLaporan.dari(status),
        tanggal = formatIsoDate(dibuatPada),
        idKategori = idKategori,
        riwayat = riwayatStatus.orEmpty().map {
            RiwayatStatus(
                id = it.idRiwayat,
                statusLama = it.statusLama,
                statusBaru = it.statusBaru,
                catatan = it.catatan,
                dibuatPada = formatIsoDate(it.dibuatPada),
                olehNama = it.oleh?.nama,
                olehPeran = it.oleh?.peran,
            )
        },
        tanggapan = tanggapan.orEmpty().map { it.toDomain() },
        lintang = lintang,
        bujur = bujur,
        waktuKejadian = waktuKejadian?.takeIf { it.isNotBlank() }?.let { formatIsoDate(it) },
        fotoUrls = photos,
        idPengguna = idPengguna,
    )
}

internal fun formatIsoDate(isoDate: String?): String {
    if (isoDate.isNullOrBlank()) return "-"
    val datePart = isoDate.take(10)
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(datePart) ?: return datePart
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(parsed)
    } catch (_: Exception) {
        datePart
    }
}
