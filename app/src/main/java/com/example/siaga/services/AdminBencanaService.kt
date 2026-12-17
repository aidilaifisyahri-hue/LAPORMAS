package com.example.siaga.services

import com.example.siaga.models.AdminUpdateStatusRequestBody
import com.example.siaga.models.AdminUserUpdateRequestBody
import com.example.siaga.models.ApiEnvelope
import com.example.siaga.models.KategoriDto
import com.example.siaga.models.KategoriUpsertRequestBody
import com.example.siaga.models.LaporanDto
import com.example.siaga.models.PenggunaDto
import com.example.siaga.models.PeringatanDiniDto
import com.example.siaga.models.PetaKejadianDto
import com.example.siaga.models.PetaRiwayatResponseDto
import com.example.siaga.models.TitikEvakuasiDto
import com.example.siaga.models.TitikRawanDto
import com.google.gson.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface AdminBencanaService {

    @PATCH("admin/laporan/{id}/status")
    suspend fun ubahStatusLaporan(
        @Path("id") id: Long,
        @Body body: AdminUpdateStatusRequestBody,
    ): Response<ApiEnvelope<LaporanDto>>

    @POST("admin/kategori-laporan")
    suspend fun tambahKategori(@Body body: KategoriUpsertRequestBody): Response<ApiEnvelope<KategoriDto>>

    @PATCH("admin/kategori-laporan/{id}")
    suspend fun ubahKategori(
        @Path("id") id: Long,
        @Body body: KategoriUpsertRequestBody,
    ): Response<ApiEnvelope<KategoriDto>>

    @GET("admin/pengguna")
    suspend fun daftarPengguna(): Response<ApiEnvelope<JsonElement>>

    @PATCH("admin/pengguna/{id}")
    suspend fun ubahPengguna(
        @Path("id") id: Long,
        @Body body: AdminUserUpdateRequestBody,
    ): Response<ApiEnvelope<PenggunaDto>>

    @GET("titik-rawan")
    suspend fun daftarTitikRawan(): Response<ApiEnvelope<List<TitikRawanDto>>>

    @POST("titik-rawan")
    suspend fun simpanTitikRawan(@Body body: TitikRawanDto): Response<ApiEnvelope<TitikRawanDto>>

    @PATCH("titik-rawan/{id}")
    suspend fun ubahTitikRawan(
        @Path("id") id: Long,
        @Body body: TitikRawanDto,
    ): Response<ApiEnvelope<TitikRawanDto>>

    @GET("evakuasi")
    suspend fun daftarEvakuasi(): Response<ApiEnvelope<List<TitikEvakuasiDto>>>

    @POST("evakuasi")
    suspend fun simpanEvakuasi(@Body body: TitikEvakuasiDto): Response<ApiEnvelope<TitikEvakuasiDto>>

    @PATCH("evakuasi/{id}")
    suspend fun ubahEvakuasi(
        @Path("id") id: Long,
        @Body body: TitikEvakuasiDto,
    ): Response<ApiEnvelope<TitikEvakuasiDto>>

    @GET("peringatan")
    suspend fun daftarPeringatan(): Response<ApiEnvelope<List<PeringatanDiniDto>>>

    @POST("peringatan")
    suspend fun simpanPeringatan(@Body body: PeringatanDiniDto): Response<ApiEnvelope<PeringatanDiniDto>>

    @PATCH("peringatan/{id}")
    suspend fun ubahPeringatan(
        @Path("id") id: String,
        @Body body: PeringatanDiniDto,
    ): Response<ApiEnvelope<PeringatanDiniDto>>

    @GET("peta/kejadian")
    suspend fun daftarPetaKejadian(
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("q") query: String? = null,
    ): Response<ApiEnvelope<List<PetaKejadianDto>>>

    @GET("peta/riwayat")
    suspend fun daftarPetaRiwayat(
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("tahun_mulai") tahunMulai: Int? = null,
        @Query("tahun_selesai") tahunSelesai: Int? = null,
        @Query("q") query: String? = null,
    ): Response<ApiEnvelope<PetaRiwayatResponseDto>>

    @GET("peta/wilayah-rawan")
    suspend fun daftarPetaWilayahRawan(
        @Query("lat") lat: Double? = null,
        @Query("lng") lng: Double? = null,
        @Query("q") query: String? = null,
    ): Response<ApiEnvelope<List<TitikRawanDto>>>
}
