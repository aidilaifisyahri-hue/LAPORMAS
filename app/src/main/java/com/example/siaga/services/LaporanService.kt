package com.example.siaga.services

import com.example.siaga.models.ApiEnvelope
import com.example.siaga.models.DefaultResponse
import com.example.siaga.models.KategoriDto
import com.example.siaga.models.LaporanDto
import com.example.siaga.models.LaporanPageDto
import com.example.siaga.models.TanggapanDto
import com.example.siaga.models.TanggapanRequestBody
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface LaporanService {

    @GET("kategori-laporan")
    suspend fun kategoriLaporan(): Response<ApiEnvelope<List<KategoriDto>>>

    @GET("laporan")
    suspend fun daftarLaporan(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 50,
        @Query("status") status: String? = null,
        @Query("q") query: String? = null,
    ): Response<ApiEnvelope<LaporanPageDto>>

    @GET("laporan/{id}")
    suspend fun detailLaporan(@Path("id") id: Long): Response<ApiEnvelope<LaporanDto>>

    @Multipart
    @POST("laporan")
    suspend fun buatLaporan(
        @Part("id_kategori") idKategori: RequestBody,
        @Part("judul") judul: RequestBody,
        @Part("deskripsi") deskripsi: RequestBody,
        @Part("lokasi") lokasi: RequestBody,
        @Part("lintang") lintang: RequestBody? = null,
        @Part("bujur") bujur: RequestBody? = null,
        @Part("waktu_kejadian") waktuKejadian: RequestBody? = null,
        @Part foto: List<MultipartBody.Part> = emptyList(),
    ): Response<ApiEnvelope<LaporanDto>>

    @Multipart
    @POST("laporan/{id}")
    suspend fun ubahLaporan(
        @Path("id") id: Long,
        @Part("_method") methodOverride: RequestBody,
        @Part("id_kategori") idKategori: RequestBody,
        @Part("judul") judul: RequestBody,
        @Part("deskripsi") deskripsi: RequestBody,
        @Part("lokasi") lokasi: RequestBody,
        @Part("lintang") lintang: RequestBody? = null,
        @Part("bujur") bujur: RequestBody? = null,
        @Part("waktu_kejadian") waktuKejadian: RequestBody? = null,
        @Part("sync_foto") syncFoto: RequestBody? = null,
        @Part retainedFoto: List<MultipartBody.Part> = emptyList(),
        @Part foto: List<MultipartBody.Part> = emptyList(),
    ): Response<ApiEnvelope<LaporanDto>>

    @Multipart
    @POST("laporan/{id}/dokumentasi")
    suspend fun tambahDokumentasi(
        @Path("id") id: Long,
        @Part("keterangan") keterangan: RequestBody,
        @Part foto: List<MultipartBody.Part> = emptyList(),
    ): Response<ApiEnvelope<LaporanDto>>

    @DELETE("laporan/{id}")
    suspend fun hapusLaporan(@Path("id") id: Long): Response<DefaultResponse>

    @POST("laporan/{id}/tanggapan")
    suspend fun kirimTanggapan(
        @Path("id") id: Long,
        @Body body: TanggapanRequestBody,
    ): Response<ApiEnvelope<TanggapanDto>>
}
