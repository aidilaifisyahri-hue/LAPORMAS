package com.example.siaga

import com.example.siaga.models.ApiResult
import com.example.siaga.models.LocationSource
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.ReverseAddressHints
import com.example.siaga.models.WeatherDiskCache
import com.example.siaga.services.BmkgImageApiService
import com.example.siaga.services.BmkgRepository
import com.example.siaga.services.BmkgTewsApiService
import com.example.siaga.services.BmkgWeatherApiService
import com.example.siaga.services.NominatimApiService
import com.example.siaga.services.OpenMeteoApiService
import com.example.siaga.services.PetaBencanaApiService
import com.example.siaga.services.RainViewerApiService
import com.example.siaga.services.UsgsEarthquakeApiService
import com.example.siaga.services.WilayahApiService
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class BmkgRepositoryTest {

    private lateinit var server: MockWebServer
    private var fakeClockMillis: Long = 1_796_227_200_000L // ~2026-12-02 16:00 UTC
    private val inMemoryDisk = mutableMapOf<String, Pair<String, Long>>()
    private lateinit var repository: BmkgRepository

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()

        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val diskCache = object : WeatherDiskCache {
            override fun readWeatherJson(adm4: String): Pair<String, Long>? = inMemoryDisk[adm4]
            override fun writeWeatherJson(adm4: String, rawJson: String, savedAtMillis: Long) {
                inMemoryDisk[adm4] = rawJson to savedAtMillis
            }
        }

        repository = BmkgRepository(
            weatherService = retrofit.create(BmkgWeatherApiService::class.java),
            tewsService = retrofit.create(BmkgTewsApiService::class.java),
            imageService = retrofit.create(BmkgImageApiService::class.java),
            wilayahService = retrofit.create(WilayahApiService::class.java),
            nominatimService = retrofit.create(NominatimApiService::class.java),
            petaBencanaService = retrofit.create(PetaBencanaApiService::class.java),
            usgsService = retrofit.create(UsgsEarthquakeApiService::class.java),
            openMeteoService = retrofit.create(OpenMeteoApiService::class.java),
            rainViewerService = retrofit.create(RainViewerApiService::class.java),
            weatherDiskCache = diskCache,
            clockMillis = { fakeClockMillis },
        )
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun fetchPrakiraanCuaca_parsesEmptyVsStringAndCachesWithinTwoMinutes() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "lokasi": {
                    "adm4": "31.71.03.1001",
                    "provinsi": "DKI Jakarta",
                    "kotkab": "Kota Adm. Jakarta Pusat",
                    "kecamatan": "Kemayoran",
                    "desa": "Kemayoran",
                    "timezone": "Asia/Jakarta"
                  },
                  "data": [
                    {
                      "cuaca": [
                        [
                          {
                            "utc_datetime": "2026-12-02 16:00:00",
                            "local_datetime": "2026-12-02 23:00:00",
                            "t": 28,
                            "hu": 89,
                            "tcc": 94,
                            "weather": 3,
                            "weather_desc": "Berawan",
                            "wd": "SE",
                            "ws": 1.4,
                            "vs": "",
                            "vs_text": ""
                          }
                        ]
                      ]
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )

        val first = repository.fetchPrakiraanCuaca("31.71.03.1001")
        assertTrue(first is ApiResult.Success)
        val cuaca = (first as ApiResult.Success).data
        assertEquals("Kemayoran", cuaca.desa)
        assertEquals(28, cuaca.currentSlot?.tempC)
        assertEquals("Berawan", cuaca.currentSlot?.weatherDesc)
        assertEquals(null, cuaca.currentSlot?.visibilityText)
        assertFalse(cuaca.isCachedFallback)
        assertTrue(inMemoryDisk.containsKey("31.71.03.1001"))

        fakeClockMillis += 30_000L
        val cached = repository.fetchPrakiraanCuaca("31.71.03.1001")
        assertTrue(cached is ApiResult.Success)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun fetchPrakiraanCuaca_fallsBackToDiskCache_whenServerFails() = runTest {
        inMemoryDisk["31.71.03.1001"] =
            """
            {
              "lokasi": {
                "adm4": "31.71.03.1001",
                "provinsi": "DKI Jakarta",
                "kotkab": "Kota Adm. Jakarta Pusat",
                "kecamatan": "Kemayoran",
                "desa": "Kemayoran"
              },
              "data": [
                {
                  "cuaca": [
                    [
                      {
                        "utc_datetime": "2026-12-02 16:00:00",
                        "local_datetime": "2026-12-02 23:00:00",
                        "t": 27,
                        "hu": 90,
                        "weather": 61,
                        "weather_desc": "Hujan Sedang"
                      }
                    ]
                  ]
                }
              ]
            }
            """.trimIndent() to fakeClockMillis

        server.enqueue(MockResponse().setResponseCode(503).setBody("Service Unavailable"))

        val fallbackRes = repository.fetchPrakiraanCuaca("31.71.03.1001", forceRefresh = true)
        assertTrue(fallbackRes is ApiResult.Success)
        val cuaca = (fallbackRes as ApiResult.Success).data
        assertTrue(cuaca.isCachedFallback)
        assertEquals(27, cuaca.currentSlot?.tempC)
        assertEquals("Hujan Sedang", cuaca.currentSlot?.weatherDesc)
    }

    @Test
    fun fetchGempaTerkini_parsesLatestAndList() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "Infogempa": {
                    "gempa": {
                      "Tanggal": "02 Des 2026",
                      "Jam": "20:17:44 WIB",
                      "DateTime": "2026-12-02T13:17:44+00:00",
                      "Coordinates": "-0.76,99.71",
                      "Lintang": "0.76 LS",
                      "Bujur": "99.71 BT",
                      "Magnitude": "5.5",
                      "Kedalaman": "55 km",
                      "Wilayah": "Pusat gempa berada di laut 50 km barat Pariaman",
                      "Potensi": "Tidak berpotensi tsunami",
                      "Dirasakan": "III Kota Padang",
                      "Shakemap": "20261202201744.mmi.jpg"
                    }
                  }
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "Infogempa": {
                    "gempa": [
                      {
                        "Tanggal": "02 Des 2026",
                        "Jam": "20:17:44 WIB",
                        "Coordinates": "-0.76,99.71",
                        "Magnitude": "5.5",
                        "Kedalaman": "55 km",
                        "Wilayah": "49 km BaratDaya PARIAMAN-SUMBAR",
                        "Potensi": "Tidak berpotensi tsunami"
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        val result = repository.fetchGempaTerkini()
        assertTrue(result is ApiResult.Success)
        val (latest, list) = (result as ApiResult.Success).data
        assertEquals(5.5, latest.magnitude!!, 0.01)
        assertEquals(-0.76, latest.latitude!!, 0.01)
        assertEquals(99.71, latest.longitude!!, 0.01)
        assertFalse(latest.hasTsunamiPotential())
        assertEquals("https://data.bmkg.go.id/DataMKG/TEWS/20261202201744.mmi.jpg", latest.shakemapUrl())
        assertEquals(1, list.size)
    }

    @Test
    fun fetchImageWithMeta_returnsRawBytesAndLastModifiedHeader() = runTest {
        val sampleBytes = byteArrayOf(1, 2, 3, 4)
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Last-Modified", "Wed, 02 Dec 2026 16:00:00 GMT")
                .setBody(okio.Buffer().write(sampleBytes)),
        )

        val imageUrl = server.url("/IMAGE/HIMA/H08_RP_Indonesia.png").toString()
        val result = repository.fetchImageWithMeta(imageUrl)
        assertTrue(result is ApiResult.Success)
        val (bytes, lastModified) = (result as ApiResult.Success).data
        assertArrayEquals(sampleBytes, bytes)
        assertEquals("Wed, 02 Dec 2026 16:00:00 GMT", lastModified)
    }

    @Test
    fun resolveAdm4FromHints_matchesOrderInsensitiveVillageNamesAndProvinceAliases() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"code":"14","name":"Riau"},{"code":"31","name":"DKI Jakarta"}]}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"code":"14.03","name":"Kabupaten Bengkalis"}]}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"code":"14.03.01","name":"Bengkalis"}]}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"code":"14.03.01.1001","name":"Bengkalis Kota"}]}""",
            ),
        )

        val hints = ReverseAddressHints(
            provinceCandidates = listOf("Riau"),
            regencyCandidates = listOf("Bengkalis"),
            districtCandidates = listOf("Bengkalis"),
            villageCandidates = listOf("Kota Bengkalis"),
            readableAddress = "Jl. Hang Tuah, Bengkalis",
        )
        val res = repository.resolveAdm4FromHints(hints, 1.471, 102.112)
        assertTrue(res is ApiResult.Success)
        val lokasi = (res as ApiResult.Success).data
        assertEquals("14.03.01.1001", lokasi.adm4)
        assertEquals("Bengkalis Kota", lokasi.desa)
    }

    @Test
    fun fetchDisasterHistory_mergesBmkgPetaBencanaAndUsgsSortedByTime() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("gempaterkini.json") -> MockResponse().setResponseCode(200).setBody(
                        """
                        {"Infogempa":{"gempa":[{
                          "Tanggal":"13 Des 2026","Jam":"10:00:00 WIB","DateTime":"2026-12-13T03:00:00+00:00",
                          "Coordinates":"-6.2,106.8","Magnitude":"5.2","Kedalaman":"10 km",
                          "Wilayah":"Banten","Potensi":"Tidak berpotensi tsunami"
                        }]}}
                        """.trimIndent(),
                    )
                    path.contains("gempadirasakan.json") -> MockResponse().setResponseCode(500)
                    path.contains("reports") -> MockResponse().setResponseCode(200).setBody(
                        """
                        {"statusCode":200,"result":{"type":"FeatureCollection","features":[{
                          "type":"Feature",
                          "geometry":{"type":"Point","coordinates":[102.1147,1.4754]},
                          "properties":{
                            "pkey":"pb-101","created_at":"2026-12-14T01:00:00.000Z",
                            "disaster_type":"flood","title":"Banjir Pesisir",
                            "text":"Genangan 40 cm di jalan utama","status":"confirmed",
                            "tags":{"instance_region_code":"ID-RI"}
                          }
                        }]}}
                        """.trimIndent(),
                    )
                    path.contains("query") -> MockResponse().setResponseCode(200).setBody(
                        """
                        {"type":"FeatureCollection","features":[{
                          "id":"us7000abc",
                          "geometry":{"type":"Point","coordinates":[100.5,-1.2,25.0]},
                          "properties":{"mag":5.6,"place":"Sumatra","time":1797100000000,"title":"M 5.6 - Sumatra","tsunami":0}
                        }]}
                        """.trimIndent(),
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val res = repository.fetchDisasterHistory(forceRefresh = true)
        assertTrue(res is ApiResult.Success)
        val items = (res as ApiResult.Success).data
        assertEquals(3, items.size)
        assertEquals("PetaBencana.id", items[0].sumber)
        assertEquals("Banjir", items[0].kategori)
        assertTrue(items.any { it.sumber == "BMKG" })
        assertTrue(items.any { it.sumber == "USGS" })
    }

    @Test
    fun fetchCuacaLengkap_fallsBackToOpenMeteoHourlyAndThreeDayForecast() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.contains("prakiraan-cuaca") -> MockResponse().setResponseCode(500)
                    path.contains("forecast") -> MockResponse().setResponseCode(200).setBody(
                        """
                        {
                          "latitude": 1.4754,
                          "longitude": 102.1147,
                          "timezone": "Asia/Jakarta",
                          "current": {
                            "time": "2026-12-14T11:00",
                            "temperature_2m": 29.1,
                            "relative_humidity_2m": 78.0,
                            "precipitation": 0.4,
                            "weather_code": 61,
                            "cloud_cover": 80.0,
                            "wind_speed_10m": 12.2
                          },
                          "hourly": {
                            "time": ["2026-12-14T11:00", "2026-12-14T12:00", "2026-12-14T13:00"],
                            "temperature_2m": [29.0, 28.0, 27.0],
                            "relative_humidity_2m": [78.0, 82.0, 85.0],
                            "precipitation_probability": [65.0, 75.0, 85.0],
                            "weather_code": [61, 63, 95],
                            "wind_speed_10m": [12.0, 14.0, 18.0]
                          },
                          "daily": {
                            "time": ["2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17"],
                            "weather_code": [61, 2, 63, 1],
                            "temperature_2m_max": [31.0, 31.4, 29.2, 32.1],
                            "temperature_2m_min": [24.0, 24.1, 23.2, 24.9],
                            "precipitation_probability_max": [65.0, 30.0, 80.0, 20.0]
                          }
                        }
                        """.trimIndent(),
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val lokasi = ResolvedLokasi(
            adm4 = "14.03.01.1001",
            provinsi = "Riau",
            kotkab = "Kabupaten Bengkalis",
            kecamatan = "Bengkalis",
            desa = "Damon",
            latitude = 1.4754,
            longitude = 102.1147,
            source = LocationSource.GPS,
        )
        val res = repository.fetchCuacaLengkap(lokasi, forceRefresh = true)
        assertTrue(res is ApiResult.Success)
        val cuaca = (res as ApiResult.Success).data
        assertEquals(29, cuaca.currentSlot?.tempC)
        assertEquals(78, cuaca.currentSlot?.humidityPct)
        assertEquals(65, cuaca.currentSlot?.precipProbPct)
        assertEquals("11.00", cuaca.upcomingSlots.first().hourLabel)
        assertEquals(3, cuaca.dailyForecasts.size)
        assertEquals("Besok", cuaca.dailyForecasts[0].dayTitle)
        assertEquals(24, cuaca.dailyForecasts[0].minTempC)
        assertEquals(31, cuaca.dailyForecasts[0].maxTempC)
    }

    @Test
    fun fetchRainViewerLiveTile_resolvesLatestFrameTileForBengkalisCoordinates() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "host": "https://tilecache.rainviewer.com",
                  "radar": {
                    "past": [
                      {"time": 1797250000, "path": "/v2/radar/1797250000"},
                      {"time": 1797250600, "path": "/v2/radar/1797250600"}
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        val res = repository.fetchRainViewerLiveTile(latitude = 1.4754, longitude = 102.1147, zoom = 5)
        assertTrue(res is ApiResult.Success)
        val info = (res as ApiResult.Success).data
        assertEquals("https://tilecache.rainviewer.com/v2/radar/1797250600/512/5/25/15/2/1_1.png", info.radarTileUrl)
        assertTrue(info.osmTileUrl.endsWith("/5/25/15.png"))
    }
}
