package com.example.siaga.services

import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SessionTokenSource
import com.example.siaga.models.AdminUpdateStatusRequestBody
import com.example.siaga.models.AdminUserUpdateRequestBody
import com.example.siaga.models.ApiEnvelope
import com.example.siaga.models.ApiResult
import com.example.siaga.models.AuthSessionResult
import com.example.siaga.models.ChangePasswordRequestBody
import com.example.siaga.models.ForgotPasswordRequestBody
import com.example.siaga.models.KategoriLaporan
import com.example.siaga.models.KategoriUpsertRequestBody
import com.example.siaga.models.Laporan
import com.example.siaga.models.LaporanListPage
import com.example.siaga.models.LoginRequestBody
import com.example.siaga.models.Pengguna
import com.example.siaga.models.PenggunaDto
import com.example.siaga.models.PenggunaPageDto
import com.example.siaga.models.PeringatanDini
import com.example.siaga.models.PetaKejadianItem
import com.example.siaga.models.PetaRiwayatResult
import com.example.siaga.models.RegisterRequestBody
import com.example.siaga.models.StatusLaporan
import com.example.siaga.models.Tanggapan
import com.example.siaga.models.TanggapanRequestBody
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.models.UpdateProfileRequestBody
import com.example.siaga.models.toDomain
import com.example.siaga.models.toDto
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.File
import java.io.IOException

class SiagaRemoteRepository(
    private val userServiceProvider: () -> UserService,
    private val laporanServiceProvider: () -> LaporanService,
    private val adminBencanaServiceProvider: () -> AdminBencanaService,
) {
    constructor(
        baseUrlProvider: () -> String,
        tokenSource: SessionTokenSource,
    ) : this(
        userServiceProvider = { ServiceBuilder.buildService(UserService::class.java, baseUrlProvider(), tokenSource) },
        laporanServiceProvider = { ServiceBuilder.buildService(LaporanService::class.java, baseUrlProvider(), tokenSource) },
        adminBencanaServiceProvider = { ServiceBuilder.buildService(AdminBencanaService::class.java, baseUrlProvider(), tokenSource) },
    )

    constructor(sessionHandler: SessionHandler) : this(
        baseUrlProvider = { sessionHandler.readBaseUrl() },
        tokenSource = sessionHandler,
    )

    private val gson = Gson()

    suspend fun login(email: String, password: String): ApiResult<AuthSessionResult> =
        when (val res = execute {
            userServiceProvider().login(LoginRequestBody(email = email.trim(), kataSandi = password))
        }) {
            is ApiResult.Success -> {
                val token = res.data.token?.takeIf { it.isNotBlank() }
                if (token == null) {
                    ApiResult.Failure("Server tidak mengembalikan token autentikasi.")
                } else {
                    ApiResult.Success(
                        AuthSessionResult(token = token, pengguna = res.data.pengguna.toDomain()),
                        res.message,
                    )
                }
            }
            is ApiResult.ValidationError -> res
            is ApiResult.Unauthorized -> res
            is ApiResult.Failure -> res
        }

    suspend fun register(
        nama: String,
        email: String,
        noHp: String?,
        password: String,
    ): ApiResult<Pengguna> =
        execute {
            userServiceProvider().register(
                RegisterRequestBody(
                    nama = nama.trim(),
                    email = email.trim(),
                    noHp = noHp?.trim()?.takeIf { it.isNotEmpty() },
                    kataSandi = password,
                    kataSandiConfirmation = password,
                ),
            )
        }.map { dto ->
            dto.pengguna.toDomain()
        }

    suspend fun logout(): ApiResult<Unit> =
        executeNullable { userServiceProvider().logout() }

    suspend fun fetchProfile(): ApiResult<Pengguna> =
        execute { userServiceProvider().profil() }.map { it.toDomain() }

    suspend fun updateProfile(nama: String, noHp: String?): ApiResult<Pengguna> =
        execute {
            userServiceProvider().updateProfil(
                UpdateProfileRequestBody(
                    nama = nama.trim(),
                    noHp = noHp?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        }.map { it.toDomain() }

    suspend fun uploadProfilePhoto(photoFile: File): ApiResult<Pengguna> =
        execute {
            val plain = "text/plain".toMediaType()
            val imageType = "image/jpeg".toMediaType()
            val photoPart = MultipartBody.Part.createFormData(
                "foto_profil",
                photoFile.name,
                photoFile.asRequestBody(imageType),
            )
            userServiceProvider().updateProfilFoto(
                methodOverride = "PATCH".toRequestBody(plain),
                fotoProfil = photoPart,
            )
        }.map { it.toDomain() }

    suspend fun changePassword(oldPassword: String, newPassword: String): ApiResult<Unit> =
        executeNullable {
            userServiceProvider().ubahKataSandi(
                ChangePasswordRequestBody(
                    kataSandiLama = oldPassword,
                    kataSandiBaru = newPassword,
                    kataSandiBaruConfirmation = newPassword,
                ),
            )
        }

    suspend fun requestPasswordReset(email: String): ApiResult<Unit> =
        executeNullable {
            userServiceProvider().lupaKataSandi(ForgotPasswordRequestBody(email = email.trim()))
        }

    suspend fun fetchCategories(): ApiResult<List<KategoriLaporan>> =
        execute { laporanServiceProvider().kategoriLaporan() }.map { list ->
            list.map {
                KategoriLaporan(
                    id = it.idKategori,
                    nama = it.namaKategori,
                    keterangan = it.keterangan,
                    aktif = it.aktif,
                )
            }
        }

    suspend fun fetchReports(
        status: StatusLaporan? = null,
        query: String? = null,
    ): ApiResult<LaporanListPage> =
        execute {
            laporanServiceProvider().daftarLaporan(
                page = 1,
                perPage = 50,
                status = status?.nilai,
                query = query?.trim()?.takeIf { it.isNotEmpty() },
            )
        }.map { page ->
            LaporanListPage(
                items = page.items.map { it.toDomain() },
                total = page.total,
            )
        }

    suspend fun fetchReportDetail(reportId: Long): ApiResult<Laporan> =
        execute { laporanServiceProvider().detailLaporan(reportId) }.map { it.toDomain() }

    suspend fun createReport(
        categoryId: Long,
        title: String,
        description: String,
        location: String,
        latitude: Double? = null,
        longitude: Double? = null,
        incidentTime: String? = null,
        photoFiles: List<File> = emptyList(),
    ): ApiResult<Laporan> =
        execute {
            val plain = "text/plain".toMediaType()
            val imageType = "image/jpeg".toMediaType()
            val parts = photoFiles.take(3).filter { it.exists() }.map { file ->
                MultipartBody.Part.createFormData("foto[]", file.name, file.asRequestBody(imageType))
            }
            laporanServiceProvider().buatLaporan(
                idKategori = categoryId.toString().toRequestBody(plain),
                judul = title.trim().toRequestBody(plain),
                deskripsi = description.trim().toRequestBody(plain),
                lokasi = location.trim().toRequestBody(plain),
                lintang = latitude?.toString()?.toRequestBody(plain),
                bujur = longitude?.toString()?.toRequestBody(plain),
                waktuKejadian = incidentTime?.trim()?.takeIf { it.isNotEmpty() }?.toRequestBody(plain),
                foto = parts,
            )
        }.map { it.toDomain() }

    suspend fun updateReport(
        reportId: Long,
        categoryId: Long,
        title: String,
        description: String,
        location: String,
        latitude: Double? = null,
        longitude: Double? = null,
        incidentTime: String? = null,
        retainedPhotos: List<String> = emptyList(),
        newPhotoFiles: List<File> = emptyList(),
    ): ApiResult<Laporan> =
        execute {
            val plain = "text/plain".toMediaType()
            val imageType = "image/jpeg".toMediaType()
            val retainedParts = retainedPhotos.mapNotNull { raw ->
                val clean = raw.trim()
                if (clean.isEmpty()) null else MultipartBody.Part.createFormData("retained_foto[]", clean)
            }
            val newParts = newPhotoFiles.take(3).filter { it.exists() }.map { file ->
                MultipartBody.Part.createFormData("foto[]", file.name, file.asRequestBody(imageType))
            }
            laporanServiceProvider().ubahLaporan(
                id = reportId,
                methodOverride = "PATCH".toRequestBody(plain),
                idKategori = categoryId.toString().toRequestBody(plain),
                judul = title.trim().toRequestBody(plain),
                deskripsi = description.trim().toRequestBody(plain),
                lokasi = location.trim().toRequestBody(plain),
                lintang = latitude?.toString()?.toRequestBody(plain),
                bujur = longitude?.toString()?.toRequestBody(plain),
                waktuKejadian = incidentTime?.trim()?.takeIf { it.isNotEmpty() }?.toRequestBody(plain),
                syncFoto = "1".toRequestBody(plain),
                retainedFoto = retainedParts,
                foto = newParts,
            )
        }.map { it.toDomain() }

    suspend fun addDocumentation(
        reportId: Long,
        note: String,
        photoFiles: List<File> = emptyList(),
    ): ApiResult<Laporan> =
        execute {
            val plain = "text/plain".toMediaType()
            val imageType = "image/jpeg".toMediaType()
            val parts = photoFiles.take(3).filter { it.exists() }.map { file ->
                MultipartBody.Part.createFormData("foto[]", file.name, file.asRequestBody(imageType))
            }
            laporanServiceProvider().tambahDokumentasi(
                id = reportId,
                keterangan = note.trim().toRequestBody(plain),
                foto = parts,
            )
        }.map { it.toDomain() }

    suspend fun deleteReport(reportId: Long): ApiResult<Unit> =
        executeNullable { laporanServiceProvider().hapusLaporan(reportId) }

    suspend fun addComment(reportId: Long, message: String): ApiResult<Tanggapan> =
        execute {
            laporanServiceProvider().kirimTanggapan(reportId, TanggapanRequestBody(message.trim()))
        }.map { it.toDomain() }

    suspend fun adminUpdateReportStatus(
        reportId: Long,
        status: StatusLaporan,
        note: String? = null,
        rejectionReason: String? = null,
        assignedOfficerId: Long? = null,
    ): ApiResult<Laporan> =
        execute {
            adminBencanaServiceProvider().ubahStatusLaporan(
                id = reportId,
                body = AdminUpdateStatusRequestBody(
                    status = status.nilai,
                    catatan = note?.trim()?.takeIf { it.isNotEmpty() },
                    alasan = rejectionReason?.trim()?.takeIf { it.isNotEmpty() },
                    idPetugas = assignedOfficerId,
                ),
            )
        }.map { it.toDomain() }

    suspend fun adminCreateCategory(
        nama: String,
        keterangan: String? = null,
        aktif: Boolean = true,
    ): ApiResult<KategoriLaporan> =
        execute {
            adminBencanaServiceProvider().tambahKategori(
                KategoriUpsertRequestBody(
                    namaKategori = nama.trim(),
                    keterangan = keterangan?.trim()?.takeIf { it.isNotEmpty() },
                    aktif = aktif,
                ),
            )
        }.map { KategoriLaporan(id = it.idKategori, nama = it.namaKategori, keterangan = it.keterangan, aktif = it.aktif) }

    suspend fun adminUpdateCategory(
        categoryId: Long,
        nama: String,
        keterangan: String? = null,
        aktif: Boolean = true,
    ): ApiResult<KategoriLaporan> =
        execute {
            adminBencanaServiceProvider().ubahKategori(
                id = categoryId,
                body = KategoriUpsertRequestBody(
                    namaKategori = nama.trim(),
                    keterangan = keterangan?.trim()?.takeIf { it.isNotEmpty() },
                    aktif = aktif,
                ),
            )
        }.map { KategoriLaporan(id = it.idKategori, nama = it.namaKategori, keterangan = it.keterangan, aktif = it.aktif) }

    suspend fun adminFetchUsers(): ApiResult<List<Pengguna>> =
        execute { adminBencanaServiceProvider().daftarPengguna() }.map { json ->
            val users: List<PenggunaDto> = when {
                json.isJsonArray -> {
                    val listType = object : TypeToken<List<PenggunaDto>>() {}.type
                    gson.fromJson<List<PenggunaDto>>(json, listType).orEmpty()
                }
                json.isJsonObject -> {
                    gson.fromJson(json, PenggunaPageDto::class.java)?.items.orEmpty()
                }
                else -> emptyList()
            }
            users.map { it.toDomain() }
        }

    suspend fun adminUpdateUser(userId: Long, role: String?, aktif: Boolean?): ApiResult<Pengguna> =
        execute {
            adminBencanaServiceProvider().ubahPengguna(userId, AdminUserUpdateRequestBody(peran = role, aktif = aktif))
        }.map { it.toDomain() }

    suspend fun fetchTitikRawan(): ApiResult<List<TitikRawan>> =
        execute { adminBencanaServiceProvider().daftarTitikRawan() }.map { list -> list.map { it.toDomain() } }

    suspend fun saveTitikRawan(item: TitikRawan): ApiResult<TitikRawan> =
        execute { adminBencanaServiceProvider().simpanTitikRawan(item.toDto()) }.map { it.toDomain() }

    suspend fun updateTitikRawan(item: TitikRawan): ApiResult<TitikRawan> =
        execute { adminBencanaServiceProvider().ubahTitikRawan(item.id, item.toDto()) }.map { it.toDomain() }

    suspend fun fetchEvakuasi(): ApiResult<List<TitikEvakuasi>> =
        execute { adminBencanaServiceProvider().daftarEvakuasi() }.map { list -> list.map { it.toDomain() } }

    suspend fun saveEvakuasi(item: TitikEvakuasi): ApiResult<TitikEvakuasi> =
        execute { adminBencanaServiceProvider().simpanEvakuasi(item.toDto()) }.map { it.toDomain() }

    suspend fun updateEvakuasi(item: TitikEvakuasi): ApiResult<TitikEvakuasi> =
        execute { adminBencanaServiceProvider().ubahEvakuasi(item.id, item.toDto()) }.map { it.toDomain() }

    suspend fun fetchPeringatan(): ApiResult<List<PeringatanDini>> =
        execute { adminBencanaServiceProvider().daftarPeringatan() }.map { list -> list.map { it.toDomain() } }

    suspend fun savePeringatan(item: PeringatanDini): ApiResult<PeringatanDini> =
        execute { adminBencanaServiceProvider().simpanPeringatan(item.toDto()) }.map { it.toDomain() }

    suspend fun updatePeringatan(item: PeringatanDini): ApiResult<PeringatanDini> =
        execute { adminBencanaServiceProvider().ubahPeringatan(item.id, item.toDto()) }.map { it.toDomain() }

    suspend fun fetchPetaKejadian(
        lat: Double? = null,
        lon: Double? = null,
        query: String? = null,
    ): ApiResult<List<PetaKejadianItem>> =
        execute {
            adminBencanaServiceProvider().daftarPetaKejadian(
                lat = lat,
                lng = lon,
                query = query?.trim()?.takeIf { it.isNotEmpty() },
            )
        }.map { list -> list.mapNotNull { it.toDomain() } }

    suspend fun fetchPetaRiwayat(
        lat: Double? = null,
        lon: Double? = null,
        minYear: Int? = null,
        maxYear: Int? = null,
        query: String? = null,
    ): ApiResult<PetaRiwayatResult> =
        execute {
            adminBencanaServiceProvider().daftarPetaRiwayat(
                lat = lat,
                lng = lon,
                tahunMulai = minYear,
                tahunSelesai = maxYear,
                query = query?.trim()?.takeIf { it.isNotEmpty() },
            )
        }.map { dto ->
            val items = dto.items.mapNotNull { it.toDomain() }
            val years = items.map { it.tahun }
            val minY = dto.rentangTahun?.minTahun ?: years.minOrNull() ?: 2026
            val maxY = dto.rentangTahun?.maxTahun ?: years.maxOrNull() ?: minY
            PetaRiwayatResult(
                minTahunData = minOf(minY, maxY),
                maxTahunData = maxOf(minY, maxY),
                items = items,
            )
        }

    suspend fun fetchPetaWilayahRawan(
        lat: Double? = null,
        lon: Double? = null,
        query: String? = null,
    ): ApiResult<List<TitikRawan>> =
        execute {
            adminBencanaServiceProvider().daftarPetaWilayahRawan(
                lat = lat,
                lng = lon,
                query = query?.trim()?.takeIf { it.isNotEmpty() },
            )
        }.map { list -> list.map { it.toDomain() } }

    private suspend fun <T> execute(call: suspend () -> Response<ApiEnvelope<T>>): ApiResult<T> {
        return try {
            val response = call()
            if (response.isSuccessful) {
                val envelope = response.body()
                val payload = envelope?.data
                if (envelope != null && envelope.sukses && payload != null) {
                    ApiResult.Success(payload, envelope.pesan)
                } else {
                    ApiResult.Failure(envelope?.pesan ?: "Respons server tidak lengkap.")
                }
            } else {
                parseErrorResponse(response)
            }
        } catch (io: IOException) {
            ApiResult.Failure(formatNetworkError(io))
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Terjadi kendala saat menghubungi server.")
        }
    }

    private suspend fun executeNullable(call: suspend () -> Response<ApiEnvelope<Any?>>): ApiResult<Unit> {
        return try {
            val response = call()
            if (response.isSuccessful) {
                ApiResult.Success(Unit, response.body()?.pesan)
            } else {
                parseErrorResponse(response)
            }
        } catch (io: IOException) {
            ApiResult.Failure(formatNetworkError(io))
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Terjadi kendala saat menghubungi server.")
        }
    }

    private fun formatNetworkError(io: IOException): String {
        val detail = io.localizedMessage?.trim()?.takeIf { it.isNotBlank() } ?: io.javaClass.simpleName
        return "Tidak dapat terhubung ke server Laravel ($detail). Periksa koneksi dan URL server API."
    }

    private fun parseErrorResponse(response: Response<*>): ApiResult<Nothing> {
        val rawError = try {
            response.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        val envelope = parseEnvelope(rawError)
        val message = envelope?.pesan?.takeIf { it.isNotBlank() } ?: when (response.code()) {
            401 -> "Sesi tidak valid atau berakhir. Silakan masuk kembali."
            403 -> "Anda tidak memiliki akses untuk aksi ini."
            404 -> "Data tidak ditemukan di server."
            422 -> "Validasi gagal. Periksa kembali isian Anda."
            429 -> "Terlalu banyak permintaan. Coba lagi sebentar lagi."
            in 500..599 -> "Server Laravel sedang mengalami gangguan (${response.code()})."
            else -> "Permintaan gagal (${response.code()})."
        }
        return when (response.code()) {
            401 -> ApiResult.Unauthorized(message)
            422 -> ApiResult.ValidationError(message, envelope?.kesalahan.orEmpty())
            else -> ApiResult.Failure(message, httpCode = response.code())
        }
    }

    private fun parseEnvelope(rawJson: String?): ApiEnvelope<Any?>? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            val type = object : TypeToken<ApiEnvelope<Any?>>() {}.type
            gson.fromJson<ApiEnvelope<Any?>>(rawJson, type)
        } catch (_: Exception) {
            null
        }
    }

    private inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
        is ApiResult.Success -> ApiResult.Success(transform(data), message)
        is ApiResult.ValidationError -> this
        is ApiResult.Unauthorized -> this
        is ApiResult.Failure -> this
    }
}
