package com.example.siaga

import com.example.siaga.models.ApiResult
import com.example.siaga.models.StatusLaporan
import com.example.siaga.services.AdminBencanaService
import com.example.siaga.services.LaporanService
import com.example.siaga.services.ServiceBuilder
import com.example.siaga.services.SiagaRemoteRepository
import com.example.siaga.services.UserService
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SiagaRemoteRepositoryTest {

    private lateinit var server: MockWebServer
    private var currentToken: String? = null
    private lateinit var repository: SiagaRemoteRepository

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()

        val baseUrl = server.url("/api/").toString()
        val userApi = ServiceBuilder.buildService(UserService::class.java, baseUrl) { currentToken }
        val laporanApi = ServiceBuilder.buildService(LaporanService::class.java, baseUrl) { currentToken }
        val adminBencanaApi = ServiceBuilder.buildService(AdminBencanaService::class.java, baseUrl) { currentToken }

        repository = SiagaRemoteRepository(
            userServiceProvider = { userApi },
            laporanServiceProvider = { laporanApi },
            adminBencanaServiceProvider = { adminBencanaApi },
        )
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun login_parsesTokenAndPengguna() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "sukses": true,
                      "pesan": "Login berhasil",
                      "data": {
                        "token": "1|secret_token",
                        "pengguna": {
                          "id_pengguna": 3,
                          "nama": "Pelapor Satu",
                          "email": "pelapor@example.test",
                          "no_hp": "08123456789",
                          "peran": "masyarakat",
                          "aktif": true
                        }
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.login("pelapor@example.test", "password")

        val recorded = server.takeRequest()
        assertEquals("/api/auth/login", recorded.path)
        assertEquals("application/json", recorded.getHeader("Accept"))
        assertTrue(result is ApiResult.Success)
        val data = (result as ApiResult.Success).data
        assertEquals("1|secret_token", data.token)
        assertEquals("Pelapor Satu", data.pengguna.nama)
        assertEquals("masyarakat", data.pengguna.peran)
    }

    @Test
    fun fetchReports_attachesBearerTokenAndMapsItems() = runTest {
        currentToken = "9|sanctum_token"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "sukses": true,
                      "pesan": "Daftar laporan berhasil dimuat",
                      "data": {
                        "items": [
                          {
                            "id_laporan": 10,
                            "no_laporan": "LPM-20261201-0001",
                            "id_pengguna": 3,
                            "id_kategori": 1,
                            "judul": "Jalan Berlubang",
                            "deskripsi": "Lubang cukup dalam di jalur utama.",
                            "lokasi": "Jl. Ahmad Yani",
                            "status": "diproses",
                            "nama_kategori": "Infrastruktur & Jalan",
                            "dibuat_pada": "2026-12-01T08:00:00+00:00"
                          }
                        ],
                        "current_page": 1,
                        "last_page": 1,
                        "per_page": 50,
                        "total": 1
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.fetchReports()

        val recorded = server.takeRequest()
        assertEquals("Bearer 9|sanctum_token", recorded.getHeader("Authorization"))
        assertTrue(result is ApiResult.Success)
        val page = (result as ApiResult.Success).data
        assertEquals(1, page.total)
        assertEquals("LPM-20261201-0001", page.items.first().noLaporan)
        assertEquals(StatusLaporan.DIPROSES, page.items.first().status)
    }

    @Test
    fun fetchReportDetail_returnsUnauthorizedOn401() = runTest {
        currentToken = "expired"
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"sukses":false,"pesan":"Tidak terautentikasi. Silakan login kembali."}"""),
        )

        val result = repository.fetchReportDetail(10L)

        assertTrue(result is ApiResult.Unauthorized)
        assertEquals(
            "Tidak terautentikasi. Silakan login kembali.",
            (result as ApiResult.Unauthorized).message,
        )
    }

    @Test
    fun createReport_returnsValidationErrorFieldsOn422() = runTest {
        currentToken = "9|sanctum_token"
        server.enqueue(
            MockResponse()
                .setResponseCode(422)
                .setBody(
                    """
                    {
                      "sukses": false,
                      "pesan": "Validasi gagal",
                      "kesalahan": {
                        "judul": ["Judul wajib diisi."]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.createReport(1L, "", "Deskripsi cukup panjang", "Jl. Merdeka")

        assertTrue(result is ApiResult.ValidationError)
        val validation = result as ApiResult.ValidationError
        assertEquals(listOf("Judul wajib diisi."), validation.fields["judul"])
    }

    @Test
    fun fetchReportDetail_parsesRiwayatAndTanggapan() = runTest {
        currentToken = "9|sanctum_token"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "sukses": true,
                      "pesan": "Detail laporan berhasil dimuat",
                      "data": {
                        "id_laporan": 10,
                        "no_laporan": "LPM-20261201-0001",
                        "id_pengguna": 3,
                        "id_kategori": 1,
                        "judul": "Jalan Berlubang",
                        "deskripsi": "Lubang cukup dalam di jalur utama.",
                        "lokasi": "Jl. Ahmad Yani",
                        "status": "diproses",
                        "nama_kategori": "Infrastruktur & Jalan",
                        "riwayat_status": [
                          {
                            "id_riwayat": 1,
                            "status_lama": null,
                            "status_baru": "menunggu",
                            "catatan": "Laporan diterima sistem.",
                            "dibuat_pada": "2026-12-01T08:00:00+00:00"
                          }
                        ],
                        "tanggapan": [
                          {
                            "id_tanggapan": 2,
                            "isi_tanggapan": "Tim sedang menuju lokasi.",
                            "dibuat_pada": "2026-12-01T09:00:00+00:00",
                            "pemberi": { "id_pengguna": 2, "nama": "Petugas Lapangan", "peran": "petugas" }
                          }
                        ],
                        "dibuat_pada": "2026-12-01T08:00:00+00:00"
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.fetchReportDetail(10L)

        assertTrue(result is ApiResult.Success)
        val detail = (result as ApiResult.Success).data
        assertEquals(1, detail.riwayat.size)
        assertEquals("Laporan diterima sistem.", detail.riwayat.first().catatan)
        assertEquals(1, detail.tanggapan.size)
        assertEquals("Petugas Lapangan", detail.tanggapan.first().pemberiNama)
    }

    @Test
    fun updateProfile_andAdminUpdateStatus_and404EndpointMissing_behaveCleanly() = runTest {
        currentToken = "9|sanctum_token"
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "sukses": true,
                  "pesan": "Profil diperbarui",
                  "data": {
                    "id_pengguna": 3,
                    "nama": "Nama Baru",
                    "email": "pelapor@example.test",
                    "no_hp": "0899999999",
                    "peran": "masyarakat",
                    "aktif": true
                  }
                }
                """.trimIndent(),
            ),
        )
        val profRes = repository.updateProfile("Nama Baru", "0899999999")
        assertTrue(profRes is ApiResult.Success)
        assertEquals("Nama Baru", (profRes as ApiResult.Success).data.nama)

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "sukses": true,
                  "pesan": "Status diperbarui",
                  "data": {
                    "id_laporan": 10,
                    "no_laporan": "LPM-20261201-0001",
                    "id_pengguna": 3,
                    "id_kategori": 1,
                    "judul": "Laporan Banjir",
                    "deskripsi": "Air naik cepat",
                    "lokasi": "Jl. Merdeka",
                    "lintang": -6.2,
                    "bujur": 106.8,
                    "status": "ditolak",
                    "nama_kategori": "Banjir"
                  }
                }
                """.trimIndent(),
            ),
        )
        val adminRes = repository.adminUpdateReportStatus(
            reportId = 10L,
            status = StatusLaporan.DITOLAK,
            note = "Laporan duplikat dengan LPM-001",
            rejectionReason = "Laporan duplikat dengan LPM-001",
        )
        assertTrue(adminRes is ApiResult.Success)
        val updated = (adminRes as ApiResult.Success).data
        assertEquals(StatusLaporan.DITOLAK, updated.status)
        assertEquals(-6.2, updated.lintang!!, 0.001)

        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
        val rawanRes = repository.fetchTitikRawan()
        assertTrue(rawanRes is ApiResult.Failure)
        assertTrue((rawanRes as ApiResult.Failure).isEndpointMissing)
    }

    @Test
    fun laravelContract_parsesSuccessEnvelopePaginatorUrlFotoPenggunaAndErrors() = runTest {
        currentToken = "10|laravel_token"

        // 1. Laravel GET /api/laporan paginator payload with success/message & data.data & url_foto
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "Daftar laporan berhasil diambil.",
                      "data": {
                        "current_page": 1,
                        "last_page": 1,
                        "per_page": 15,
                        "total": 1,
                        "data": [
                          {
                            "id_laporan": 42,
                            "no_laporan": "LPM-20261208-ABCDE",
                            "id_pengguna": 3,
                            "id_kategori": 8,
                            "judul": "Banjir di Jl. Melati",
                            "deskripsi": "Air menggenangi jalan.",
                            "lokasi": "Jl. Melati No. 12",
                            "status": "menunggu",
                            "waktu_kejadian": "2026-12-08 08:24",
                            "kategori": { "id_kategori": 8, "nama_kategori": "Banjir" },
                            "foto": [
                              {
                                "id_foto": 7,
                                "lokasi_foto": "laporan/42/foto.jpg",
                                "url_foto": "http://10.0.2.2:8000/storage/laporan/42/foto.jpg"
                              }
                            ],
                            "riwayat_status": [
                              {
                                "id_riwayat": 1,
                                "status_lama": null,
                                "status_baru": "menunggu",
                                "catatan": "Laporan dikirim oleh pelapor.",
                                "dibuat_pada": "2026-12-08T01:00:00.000000Z",
                                "pengguna": { "id_pengguna": 3, "nama": "Budi Santoso", "peran": "masyarakat" }
                              }
                            ],
                            "tanggapan": [
                              {
                                "id_tanggapan": 5,
                                "isi_tanggapan": "Petugas segera menuju lokasi.",
                                "dibuat_pada": "2026-12-08T01:15:00.000000Z",
                                "pengguna": { "id_pengguna": 2, "nama": "Petugas Lapangan", "peran": "petugas" }
                              }
                            ],
                            "dibuat_pada": "2026-12-08T01:00:00.000000Z"
                          }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val listRes = repository.fetchReports()
        val listReq = server.takeRequest()
        assertEquals("/api/laporan?page=1&per_page=50", listReq.path)
        assertTrue(listRes is ApiResult.Success)
        val page = (listRes as ApiResult.Success).data
        assertEquals(1, page.total)
        val item = page.items.first()
        assertEquals("Banjir", item.kategori)
        assertEquals(listOf("http://10.0.2.2:8000/storage/laporan/42/foto.jpg"), item.fotoUrls)
        assertEquals("Budi Santoso", item.riwayat.first().olehNama)
        assertEquals("Petugas Lapangan", item.tanggapan.first().pemberiNama)

        // 2. Laravel 422 validation envelope (success/message/errors)
        server.enqueue(
            MockResponse()
                .setResponseCode(422)
                .setBody(
                    """
                    {
                      "success": false,
                      "message": "The email has already been taken.",
                      "errors": {
                        "email": ["Email sudah digunakan."]
                      }
                    }
                    """.trimIndent(),
                ),
        )
        val regRes = repository.register("Budi", "budi@example.test", null, "Password123")
        val regReq = server.takeRequest()
        assertEquals("/api/auth/register", regReq.path)
        assertTrue(regRes is ApiResult.ValidationError)
        assertEquals(
            listOf("Email sudah digunakan."),
            (regRes as ApiResult.ValidationError).fields["email"],
        )

        // 3. Laravel paginated GET /api/admin/pengguna
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "Daftar pengguna berhasil diambil.",
                      "data": {
                        "current_page": 1,
                        "total": 1,
                        "data": [
                          {
                            "id_pengguna": 2,
                            "nama": "Petugas Lapangan",
                            "email": "petugas@lapormas.test",
                            "no_hp": "081200000002",
                            "peran": "petugas",
                            "aktif": true
                          }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )
        val usersRes = repository.adminFetchUsers()
        val usersReq = server.takeRequest()
        assertEquals("/api/admin/pengguna", usersReq.path)
        assertTrue(usersRes is ApiResult.Success)
        val users = (usersRes as ApiResult.Success).data
        assertEquals(1, users.size)
        assertEquals("Petugas Lapangan", users.first().nama)

        // 4. Upload foto profil via multipart POST /api/profil?_method=PATCH
        val tmpAvatar = kotlin.io.path.createTempFile("avatar", ".jpg").toFile().apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
        }
        try {
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "success": true,
                          "message": "Profil berhasil diperbarui.",
                          "data": {
                            "id_pengguna": 3,
                            "nama": "Budi Santoso",
                            "email": "warga@lapormas.test",
                            "peran": "masyarakat",
                            "url_foto_profil": "http://10.0.0.127:8000/storage/profil/avatar.jpg",
                            "aktif": true
                          }
                        }
                        """.trimIndent(),
                    ),
            )
            val avatarRes = repository.uploadProfilePhoto(tmpAvatar)
            val avatarReq = server.takeRequest()
            assertEquals("/api/profil", avatarReq.path)
            assertEquals("POST", avatarReq.method)
            assertTrue(avatarRes is ApiResult.Success)
            assertEquals(
                "http://10.0.0.127:8000/storage/profil/avatar.jpg",
                (avatarRes as ApiResult.Success).data.fotoProfil,
            )
        } finally {
            tmpAvatar.delete()
        }
    }

    @Test
    fun register_returnsPenggunaWithoutAutoLoginToken() = runTest {
        currentToken = null
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "Registrasi berhasil. Silakan masuk menggunakan email dan kata sandi Anda.",
                      "data": {
                        "pengguna": {
                          "id_pengguna": 18,
                          "nama": "Siti Aisyah",
                          "email": "siti@lapormas.test",
                          "no_hp": "081234567890",
                          "peran": "masyarakat",
                          "aktif": true
                        },
                        "memerlukan_login": true
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val regRes = repository.register("Siti Aisyah", "siti@lapormas.test", "081234567890", "Password123!")
        val req = server.takeRequest()
        assertEquals("/api/auth/register", req.path)
        assertEquals("POST", req.method)
        assertTrue(regRes is ApiResult.Success)
        val user = (regRes as ApiResult.Success).data
        assertEquals("Siti Aisyah", user.nama)
        assertEquals("siti@lapormas.test", user.email)
        assertNull(currentToken)
    }

    @Test
    fun petaEndpoints_parseKejadianRiwayatAndWilayahRawanWithNullableRisk() = runTest {
        // 1. GET /api/peta/kejadian
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "ok",
                      "data": [
                        {
                          "id_laporan": 91,
                          "no_laporan": "LPR-20261216-0091",
                          "id_pengguna": 7,
                          "id_kategori": 1,
                          "judul": "Banjir Luapan Sungai Bengkalis",
                          "deskripsi": "Air menggenangi badan jalan",
                          "kategori": "Banjir",
                          "lokasi": "Jl. Sudirman, Bengkalis",
                          "lintang": 1.4802,
                          "bujur": 102.1112,
                          "waktu_kejadian": "2026-12-16T08:30:00Z",
                          "status": "terverifikasi",
                          "sumber": "Laporan Masyarakat · LAPORMAS",
                          "jarak_km": 1.25,
                          "foto": []
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )
        val kRes = repository.fetchPetaKejadian(lat = 1.48, lon = 102.11)
        val kReq = server.takeRequest()
        assertEquals("/api/peta/kejadian?lat=1.48&lng=102.11", kReq.path)
        assertTrue(kRes is ApiResult.Success)
        val kItems = (kRes as ApiResult.Success).data
        assertEquals(1, kItems.size)
        assertEquals(7L, kItems[0].ownerUserId)
        assertEquals("Laporan Masyarakat · LAPORMAS", kItems[0].sumber)
        assertEquals(1.25, kItems[0].jarakKm!!, 0.01)

        // 2. GET /api/peta/riwayat
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "ok",
                      "data": {
                        "rentang_tahun": { "min_tahun": 2021, "max_tahun": 2026 },
                        "items": [
                          {
                            "id": "lap_91",
                            "id_laporan": 91,
                            "judul": "Banjir Pasang Bengkalis",
                            "kategori": "Banjir",
                            "lokasi": "Bengkalis Kota",
                            "tanggal_kejadian": "2024-11-18T10:00:00Z",
                            "tahun": 2024,
                            "deskripsi": "Pasang purnama pesisir.",
                            "lintang": 1.4801,
                            "bujur": 102.1102,
                            "sumber": "Arsip BPBD",
                            "status": "selesai",
                            "jarak_km": 0.4,
                            "epoch_millis": 1731924000000
                          }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )
        val rRes = repository.fetchPetaRiwayat(lat = 1.48, lon = 102.11)
        val rReq = server.takeRequest()
        assertEquals("/api/peta/riwayat?lat=1.48&lng=102.11", rReq.path)
        assertTrue(rRes is ApiResult.Success)
        val rData = (rRes as ApiResult.Success).data
        assertEquals(2021, rData.minTahunData)
        assertEquals(2026, rData.maxTahunData)
        assertEquals(1, rData.items.size)
        assertEquals(2024, rData.items[0].tahun)
        assertEquals(0.4, rData.items[0].jarakKm!!, 0.01)

        // 3. GET /api/peta/wilayah-rawan (null vs present tingkat_risiko)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "ok",
                      "data": [
                        {
                          "id": 11,
                          "nama_lokasi": "Area Tanpa Skor",
                          "jenis_ancaman": "Banjir",
                          "tingkat_risiko": null,
                          "lintang": 1.48,
                          "bujur": 102.12,
                          "sumber_data": "BPBD",
                          "tanggal_tinjauan": "2026-12-10",
                          "status": "terverifikasi",
                          "jarak_km": 2.1
                        }
                      ]
                    }
                    """.trimIndent(),
                ),
        )
        val wRes = repository.fetchPetaWilayahRawan(lat = 1.48, lon = 102.11)
        val wReq = server.takeRequest()
        assertEquals("/api/peta/wilayah-rawan?lat=1.48&lng=102.11", wReq.path)
        assertTrue(wRes is ApiResult.Success)
        val wItems = (wRes as ApiResult.Success).data
        assertEquals(1, wItems.size)
        assertFalse(wItems[0].tingkatRisikoTersedia)
        assertEquals(2.1, wItems[0].jarakKm!!, 0.01)
    }
}
