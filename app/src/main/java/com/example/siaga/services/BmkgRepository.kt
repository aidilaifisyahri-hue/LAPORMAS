package com.example.siaga.services

import com.example.siaga.helpers.Config
import com.example.siaga.models.ApiResult
import com.example.siaga.models.BmkgCuacaResponseDto
import com.example.siaga.models.BmkgCuacaSlotDto
import com.example.siaga.models.BmkgGempaDto
import com.example.siaga.models.CuacaIconVariant
import com.example.siaga.models.CuacaWilayah
import com.example.siaga.models.DailyWeatherForecast
import com.example.siaga.models.GempaInfo
import com.example.siaga.models.LocationSource
import com.example.siaga.models.OpenMeteoForecastDto
import com.example.siaga.models.PrakiraanSlot
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.ReverseAddressHints
import com.example.siaga.models.RiwayatBencanaItem
import com.example.siaga.models.WeatherDiskCache
import com.example.siaga.models.WilayahItem
import com.example.siaga.models.WilayahItemDto
import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class BmkgRepository(
    private val weatherService: BmkgWeatherApiService = ServiceBuilder.weatherService,
    private val tewsService: BmkgTewsApiService = ServiceBuilder.tewsService,
    private val imageService: BmkgImageApiService = ServiceBuilder.imageService,
    private val wilayahService: WilayahApiService = ServiceBuilder.wilayahService,
    private val nominatimService: NominatimApiService = ServiceBuilder.nominatimService,
    private val petaBencanaService: PetaBencanaApiService = ServiceBuilder.petaBencanaService,
    private val usgsService: UsgsEarthquakeApiService = ServiceBuilder.usgsService,
    private val openMeteoService: OpenMeteoApiService = ServiceBuilder.openMeteoService,
    private val rainViewerService: RainViewerApiService = ServiceBuilder.rainViewerService,
    private val weatherDiskCache: WeatherDiskCache? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val gson = Gson()
    private var cachedProvinces: List<WilayahItem>? = null
    private val cachedRegencies = mutableMapOf<String, List<WilayahItem>>()
    private val cachedDistricts = mutableMapOf<String, List<WilayahItem>>()
    private val cachedVillages = mutableMapOf<String, List<WilayahItem>>()

    private data class CachedWeatherEntry(val fetchedAt: Long, val data: CuacaWilayah)
    private val cachedWeather = mutableMapOf<String, CachedWeatherEntry>()
    private var cachedHistory: Pair<Long, List<RiwayatBencanaItem>>? = null

    suspend fun fetchPrakiraanCuaca(adm4: String, forceRefresh: Boolean = false): ApiResult<CuacaWilayah> {
        val code = adm4.trim()
        if (code.isEmpty()) return ApiResult.Failure("Kode wilayah adm4 belum dipilih.")

        // Respect BMKG's 60 req/min IP limit by reusing fresh weather responses for 2 minutes.
        val now = clockMillis()
        if (!forceRefresh) {
            cachedWeather[code]?.let { entry ->
                if (now - entry.fetchedAt < WEATHER_CACHE_TTL_MS) {
                    return ApiResult.Success(entry.data)
                }
            }
        }

        return try {
            val response = weatherService.getPrakiraanCuaca(code)
            if (!response.isSuccessful) {
                return fallbackToCachedWeather(code, "Gagal memuat prakiraan cuaca BMKG (${response.code()}).")
            }
            val body = response.body()
                ?: return fallbackToCachedWeather(code, "Data cuaca BMKG kosong.")
            val model = mapWeatherDto(code, body, isCached = false, fetchedMillis = now)
                ?: return fallbackToCachedWeather(code, "Prakiraan cuaca belum tersedia untuk wilayah $code.")

            cachedWeather[code] = CachedWeatherEntry(now, model)
            weatherDiskCache?.writeWeatherJson(code, gson.toJson(body), now)
            ApiResult.Success(model)
        } catch (_: IOException) {
            fallbackToCachedWeather(code, "Tidak dapat terhubung ke BMKG Cuaca. Periksa koneksi internet.")
        } catch (exception: Exception) {
            fallbackToCachedWeather(code, exception.localizedMessage ?: "Gagal memproses data cuaca BMKG.")
        }
    }

    private fun fallbackToCachedWeather(adm4: String, errorMessage: String): ApiResult<CuacaWilayah> {
        val mem = cachedWeather[adm4]
        if (mem != null) {
            return ApiResult.Success(
                mem.data.copy(
                    isCachedFallback = true,
                    fetchedAtLabel = formatTimestampLabel(mem.fetchedAt),
                ),
            )
        }
        val disk = weatherDiskCache?.readWeatherJson(adm4)
        if (disk != null) {
            try {
                val dto = gson.fromJson(disk.first, BmkgCuacaResponseDto::class.java)
                val mapped = mapWeatherDto(adm4, dto, isCached = true, fetchedMillis = disk.second)
                if (mapped != null) return ApiResult.Success(mapped)
            } catch (_: Exception) {
            }
        }
        return ApiResult.Failure(errorMessage)
    }

    suspend fun fetchCuacaLengkap(
        lokasi: ResolvedLokasi,
        forceRefresh: Boolean = false,
    ): ApiResult<CuacaWilayah> = coroutineScope {
        val targetLat = lokasi.latitude ?: Config.DEFAULT_LOKASI.latitude
        val targetLon = lokasi.longitude ?: Config.DEFAULT_LOKASI.longitude

        val bmkgDeferred = async { fetchPrakiraanCuaca(lokasi.adm4, forceRefresh = forceRefresh) }
        val openMeteoDeferred = if (targetLat != null && targetLon != null) {
            async {
                try {
                    val res = openMeteoService.getForecast(targetLat, targetLon)
                    if (res.isSuccessful) res.body() else null
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            null
        }

        val bmkgRes = bmkgDeferred.await()
        val omDto = openMeteoDeferred?.await()
        val omWeather = if (omDto != null) mapOpenMeteoDto(lokasi, omDto, clockMillis()) else null

        when {
            bmkgRes is ApiResult.Success && omWeather != null -> {
                val bmkg = bmkgRes.data
                val mergedCurrent = bmkg.currentSlot?.let { cur ->
                    cur.copy(
                        precipProbPct = cur.precipProbPct ?: omWeather.currentSlot?.precipProbPct,
                    )
                } ?: omWeather.currentSlot
                val mergedHourly = if (omWeather.upcomingSlots.isNotEmpty()) {
                    omWeather.upcomingSlots
                } else {
                    bmkg.upcomingSlots
                }
                val mergedDaily = if (omWeather.dailyForecasts.isNotEmpty()) {
                    omWeather.dailyForecasts
                } else {
                    bmkg.dailyForecasts
                }
                ApiResult.Success(
                    bmkg.copy(
                        currentSlot = mergedCurrent,
                        upcomingSlots = mergedHourly,
                        dailyForecasts = mergedDaily,
                        sourceLabel = if (bmkg.isCachedFallback) "Cache BMKG & Open-Meteo" else "BMKG & Open-Meteo",
                        latitude = bmkg.latitude ?: targetLat,
                        longitude = bmkg.longitude ?: targetLon,
                    ),
                )
            }
            bmkgRes is ApiResult.Success -> bmkgRes
            omWeather != null -> ApiResult.Success(omWeather)
            bmkgRes is ApiResult.Failure -> bmkgRes
            else -> ApiResult.Failure("Gagal memuat prakiraan cuaca dari BMKG maupun Open-Meteo.")
        }
    }

    data class RainViewerTileInfo(
        val osmTileUrl: String,
        val radarTileUrl: String,
        val updatedLabel: String,
    )

    suspend fun fetchRainViewerLiveTile(
        latitude: Double,
        longitude: Double,
        zoom: Int = 5,
    ): ApiResult<RainViewerTileInfo> {
        return try {
            val res = rainViewerService.getWeatherMaps()
            if (!res.isSuccessful) {
                return ApiResult.Failure("Gagal mengambil indeks radar RainViewer (${res.code()}).")
            }
            val body = res.body()
            val host = body?.host?.trimEnd('/')?.takeIf { it.isNotBlank() } ?: "https://tilecache.rainviewer.com"
            val frame = body?.radar?.past?.lastOrNull { !it.path.isNullOrBlank() }
                ?: return ApiResult.Failure("Frame radar RainViewer tidak tersedia.")
            val (tileX, tileY) = latLonToTileXY(latitude, longitude, zoom)
            val radarUrl = "$host${frame.path}/512/$zoom/$tileX/$tileY/2/1_1.png"
            val osmUrl = "${Config.OSM_TILE_BASE_URL}$zoom/$tileX/$tileY.png"
            val tsLabel = frame.time?.let { formatTimestampLabel(it * 1000L) } ?: "Terkini"
            ApiResult.Success(
                RainViewerTileInfo(
                    osmTileUrl = osmUrl,
                    radarTileUrl = radarUrl,
                    updatedLabel = "Radar RainViewer · $tsLabel",
                ),
            )
        } catch (_: IOException) {
            ApiResult.Failure("Tidak dapat terhubung ke API RainViewer. Periksa koneksi internet.")
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Gagal memproses radar RainViewer.")
        }
    }

    private fun mapWeatherDto(
        code: String,
        body: BmkgCuacaResponseDto,
        isCached: Boolean,
        fetchedMillis: Long,
    ): CuacaWilayah? {
        val dataBlock = body.data?.firstOrNull()
        val lokasi = body.lokasi ?: dataBlock?.lokasi
        val rawSlots = dataBlock?.cuaca.orEmpty().flatten()
        if (rawSlots.isEmpty()) return null
        val allSlots = rawSlots.map { it.toDomain() }
        val currentIndex = findClosestWeatherSlotIndex(allSlots, clockMillis())
        val currentSlot = allSlots.getOrNull(currentIndex)
        val upcoming = if (currentIndex >= 0) {
            allSlots.drop(currentIndex).take(MAX_FORECAST_SLOTS)
        } else {
            allSlots.take(MAX_FORECAST_SLOTS)
        }
        return CuacaWilayah(
            adm4 = lokasi?.adm4 ?: code,
            provinsi = lokasi?.provinsi.orEmpty(),
            kotkab = lokasi?.kotkab.orEmpty(),
            kecamatan = lokasi?.kecamatan.orEmpty(),
            desa = lokasi?.desa.orEmpty(),
            timezone = lokasi?.timezone ?: "Asia/Jakarta",
            analysisDate = rawSlots.firstOrNull()?.analysisDate,
            currentSlot = currentSlot,
            upcomingSlots = upcoming,
            isCachedFallback = isCached,
            fetchedAtLabel = formatTimestampLabel(fetchedMillis),
            dailyForecasts = deriveDailyForecastsFromSlots(allSlots),
            sourceLabel = if (isCached) "Cache Offline BMKG" else "BMKG",
            latitude = lokasi?.lat,
            longitude = lokasi?.lon,
        )
    }

    suspend fun fetchGempaTerkini(): ApiResult<Pair<GempaInfo, List<GempaInfo>>> {
        return try {
            val autoRes = tewsService.getAutoGempa()
            if (!autoRes.isSuccessful) {
                return ApiResult.Failure("Gagal memuat data gempa BMKG (${autoRes.code()}).")
            }
            val latest = autoRes.body()?.infoGempa?.gempa?.toDomain()
                ?: return ApiResult.Failure("Data gempa terkini BMKG tidak tersedia.")

            val recentList = try {
                val listRes = tewsService.getGempaTerkini()
                if (listRes.isSuccessful) {
                    listRes.body()?.infoGempa?.gempa.orEmpty().map { it.toDomain() }
                } else {
                    emptyList()
                }
            } catch (_: Exception) {
                emptyList()
            }
            ApiResult.Success(latest to recentList)
        } catch (_: IOException) {
            ApiResult.Failure("Tidak dapat terhubung ke BMKG Gempa. Periksa koneksi internet.")
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Gagal memproses data gempa BMKG.")
        }
    }

    suspend fun fetchDisasterHistory(forceRefresh: Boolean = false): ApiResult<List<RiwayatBencanaItem>> {
        val now = clockMillis()
        if (!forceRefresh) {
            cachedHistory?.let { (fetchedAt, list) ->
                if (now - fetchedAt < WEATHER_CACHE_TTL_MS && list.isNotEmpty()) {
                    return ApiResult.Success(list)
                }
            }
        }

        return coroutineScope {
            val bmkgRecentDeferred = async {
                try {
                    val res = tewsService.getGempaTerkini()
                    if (res.isSuccessful) res.body()?.infoGempa?.gempa.orEmpty().map { it.toDomain() } else null
                } catch (_: Exception) {
                    null
                }
            }
            val bmkgFeltDeferred = async {
                try {
                    val res = tewsService.getGempaDirasakan()
                    if (res.isSuccessful) res.body()?.infoGempa?.gempa.orEmpty().map { it.toDomain() } else null
                } catch (_: Exception) {
                    null
                }
            }
            val petaBencanaDeferred = async {
                try {
                    val res = petaBencanaService.getRecentReports()
                    if (res.isSuccessful) res.body()?.result?.features.orEmpty() else null
                } catch (_: Exception) {
                    null
                }
            }
            val usgsDeferred = async {
                try {
                    val res = usgsService.queryIndonesiaQuakes()
                    if (res.isSuccessful) res.body()?.features.orEmpty() else null
                } catch (_: Exception) {
                    null
                }
            }

            val bmkgRecent = bmkgRecentDeferred.await()
            val bmkgFelt = bmkgFeltDeferred.await()
            val petaFeatures = petaBencanaDeferred.await()
            val usgsFeatures = usgsDeferred.await()

            val anySourceSucceeded = bmkgRecent != null || bmkgFelt != null || petaFeatures != null || usgsFeatures != null
            if (!anySourceSucceeded) {
                cachedHistory?.let { (_, stale) ->
                    if (stale.isNotEmpty()) return@coroutineScope ApiResult.Success(stale)
                }
                return@coroutineScope ApiResult.Failure(
                    "Tidak dapat terhubung ke API riwayat bencana (BMKG, PetaBencana, USGS). Periksa koneksi internet.",
                )
            }

            val combined = mutableListOf<RiwayatBencanaItem>()

            (bmkgRecent.orEmpty() + bmkgFelt.orEmpty()).forEach { g ->
                val lat = g.latitude ?: return@forEach
                val lon = g.longitude ?: return@forEach
                val epoch = parseIsoEpochMillis(g.dateTimeIso)
                combined += RiwayatBencanaItem(
                    id = "bmkg_${g.dateTimeIso}_${lat}_${lon}",
                    judul = "Gempa M ${g.magnitudeText}",
                    kategori = "Gempa Bumi",
                    lokasi = g.wilayah,
                    waktuLabel = "${g.tanggal} ${g.jam}".trim(),
                    epochMillis = epoch,
                    latitude = lat,
                    longitude = lon,
                    sumber = "BMKG",
                    deskripsi = buildString {
                        append("Kedalaman ${g.kedalaman}")
                        g.potensi?.takeIf { it.isNotBlank() }?.let { append(" \u00B7 $it") }
                        g.dirasakan?.takeIf { it.isNotBlank() }?.let { append(" \u00B7 Dirasakan: $it") }
                    },
                    tingkatKeparahan = if ((g.magnitude ?: 0.0) >= 6.0) "Tinggi" else "Sedang",
                )
            }

            petaFeatures.orEmpty().forEach { feature ->
                val coords = feature.geometry?.coordinates
                if (coords == null || coords.size < 2) return@forEach
                val lon = coords[0]
                val lat = coords[1]
                val props = feature.properties ?: return@forEach
                val typeLabel = mapPetaBencanaCategory(props.disasterType)
                val epoch = parseIsoEpochMillis(props.createdAt.orEmpty())
                val title = props.title?.takeIf { it.isNotBlank() } ?: "$typeLabel (${props.source ?: "PetaBencana"})"
                val area = props.tags?.instanceRegionCode?.takeIf { it.isNotBlank() }
                    ?: String.format(Locale.US, "%.4f, %.4f", lat, lon)
                combined += RiwayatBencanaItem(
                    id = "pb_${props.pkey ?: "${lat}_${lon}_${epoch}"}",
                    judul = title,
                    kategori = typeLabel,
                    lokasi = area,
                    waktuLabel = if (epoch > 0L) formatTimestampLabel(epoch) else props.createdAt.orEmpty(),
                    epochMillis = epoch,
                    latitude = lat,
                    longitude = lon,
                    sumber = "PetaBencana.id",
                    deskripsi = props.text?.takeIf { it.isNotBlank() }
                        ?: "Laporan crowdsourcing ${props.status ?: "tercatat"}",
                    tingkatKeparahan = props.status,
                )
            }

            usgsFeatures.orEmpty().forEach { feature ->
                val coords = feature.geometry?.coordinates
                if (coords == null || coords.size < 2) return@forEach
                val lon = coords[0]
                val lat = coords[1]
                val depthKm = coords.getOrNull(2)
                val props = feature.properties ?: return@forEach
                val mag = props.mag ?: 0.0
                val epoch = props.time ?: 0L
                val title = props.title?.takeIf { it.isNotBlank() }
                    ?: String.format(Locale.US, "Gempa M %.1f", mag)
                combined += RiwayatBencanaItem(
                    id = "usgs_${feature.id ?: "${lat}_${lon}_${epoch}"}",
                    judul = title,
                    kategori = "Gempa Bumi",
                    lokasi = props.place?.takeIf { it.isNotBlank() } ?: "Wilayah Indonesia",
                    waktuLabel = if (epoch > 0L) formatTimestampLabel(epoch) else "-",
                    epochMillis = epoch,
                    latitude = lat,
                    longitude = lon,
                    sumber = "USGS",
                    deskripsi = buildString {
                        append(String.format(Locale.US, "Magnitudo %.1f", mag))
                        depthKm?.let { append(String.format(Locale.US, " \u00B7 Kedalaman %.0f km", it)) }
                        if (props.tsunami == 1) append(" \u00B7 Peringatan Tsunami")
                    },
                    tingkatKeparahan = if (mag >= 6.0) "Tinggi" else if (mag >= 5.0) "Sedang" else "Rendah",
                )
            }

            val deduped = combined
                .distinctBy { it.id }
                .sortedByDescending { it.epochMillis }

            cachedHistory = now to deduped
            ApiResult.Success(deduped)
        }
    }

    suspend fun fetchImageWithMeta(url: String): ApiResult<Pair<ByteArray, String?>> {
        return try {
            val res = imageService.downloadImage(url)
            if (!res.isSuccessful) {
                return ApiResult.Failure("Citra tidak tersedia (${res.code()}).")
            }
            val bytes = res.body()?.bytes()
                ?: return ApiResult.Failure("Citra kosong dari server BMKG.")
            val lastModified = res.headers()["Last-Modified"]
            ApiResult.Success(bytes to lastModified)
        } catch (_: IOException) {
            ApiResult.Failure("Gagal mengunduh citra dari BMKG. Periksa koneksi internet.")
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Gagal memuat citra BMKG.")
        }
    }

    suspend fun fetchProvinces(): ApiResult<List<WilayahItem>> {
        cachedProvinces?.let { return ApiResult.Success(it) }
        return try {
            val res = wilayahService.getProvinces()
            if (!res.isSuccessful) return ApiResult.Failure("Gagal memuat daftar provinsi (${res.code()}).")
            val list = res.body()?.data.orEmpty().mapNotNull { it.toWilayah() }
            if (list.isEmpty()) return ApiResult.Failure("Daftar provinsi kosong.")
            cachedProvinces = list
            ApiResult.Success(list)
        } catch (_: IOException) {
            ApiResult.Failure("Gagal terhubung ke layanan kode wilayah.")
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Gagal memuat daftar provinsi.")
        }
    }

    suspend fun fetchRegencies(provinceCode: String): ApiResult<List<WilayahItem>> {
        cachedRegencies[provinceCode]?.let { return ApiResult.Success(it) }
        return try {
            val res = wilayahService.getRegencies(provinceCode)
            if (!res.isSuccessful) return ApiResult.Failure("Gagal memuat daftar kab/kota (${res.code()}).")
            val list = res.body()?.data.orEmpty().mapNotNull { it.toWilayah() }
            cachedRegencies[provinceCode] = list
            ApiResult.Success(list)
        } catch (_: IOException) {
            ApiResult.Failure("Gagal terhubung ke layanan kode wilayah.")
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Gagal memuat kab/kota.")
        }
    }

    suspend fun fetchDistricts(regencyCode: String): ApiResult<List<WilayahItem>> {
        cachedDistricts[regencyCode]?.let { return ApiResult.Success(it) }
        return try {
            val res = wilayahService.getDistricts(regencyCode)
            if (!res.isSuccessful) return ApiResult.Failure("Gagal memuat daftar kecamatan (${res.code()}).")
            val list = res.body()?.data.orEmpty().mapNotNull { it.toWilayah() }
            cachedDistricts[regencyCode] = list
            ApiResult.Success(list)
        } catch (_: IOException) {
            ApiResult.Failure("Gagal terhubung ke layanan kode wilayah.")
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Gagal memuat kecamatan.")
        }
    }

    suspend fun fetchVillages(districtCode: String): ApiResult<List<WilayahItem>> {
        cachedVillages[districtCode]?.let { return ApiResult.Success(it) }
        return try {
            val res = wilayahService.getVillages(districtCode)
            if (!res.isSuccessful) return ApiResult.Failure("Gagal memuat daftar kelurahan/desa (${res.code()}).")
            val list = res.body()?.data.orEmpty().mapNotNull { it.toWilayah() }
            cachedVillages[districtCode] = list
            ApiResult.Success(list)
        } catch (_: IOException) {
            ApiResult.Failure("Gagal terhubung ke layanan kode wilayah.")
        } catch (exception: Exception) {
            ApiResult.Failure(exception.localizedMessage ?: "Gagal memuat kelurahan/desa.")
        }
    }

    suspend fun reverseGeocodeNominatim(latitude: Double, longitude: Double): ReverseAddressHints? {
        return try {
            val res = nominatimService.reverseGeocode(latitude = latitude, longitude = longitude)
            if (!res.isSuccessful) return null
            val body = res.body() ?: return null
            val addr = body.address ?: return null
            val provinces = listOfNotNull(addr.state, addr.city).filter { it.isNotBlank() }.distinct()
            val regencies = listOfNotNull(
                addr.cityDistrict,
                addr.county,
                addr.municipality,
                addr.city,
                addr.town,
            ).filter { it.isNotBlank() }.distinct()
            val districts = listOfNotNull(
                addr.subdistrict,
                addr.cityDistrict,
                addr.municipality,
                addr.suburb,
                addr.village,
                addr.county,
            ).filter { it.isNotBlank() }.distinct()
            val villages = listOfNotNull(
                addr.village,
                addr.suburb,
                addr.neighbourhood,
                addr.hamlet,
            ).filter { it.isNotBlank() }.distinct()
            val label = body.displayName?.takeIf { it.isNotBlank() }
                ?: listOfNotNull(addr.road, villages.firstOrNull(), districts.firstOrNull(), regencies.firstOrNull())
                    .distinct()
                    .joinToString(", ")
            ReverseAddressHints(
                provinceCandidates = provinces,
                regencyCandidates = regencies,
                districtCandidates = districts,
                villageCandidates = villages,
                readableAddress = label,
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun resolveAdm4FromHints(
        hints: ReverseAddressHints,
        latitude: Double?,
        longitude: Double?,
    ): ApiResult<ResolvedLokasi> {
        val provincesRes = fetchProvinces()
        if (provincesRes !is ApiResult.Success) {
            return ApiResult.Failure((provincesRes as? ApiResult.Failure)?.message ?: "Gagal memuat provinsi.")
        }
        val provinces = provincesRes.data
        val matchedProvince = matchAnyCandidate(hints.provinceCandidates, provinces)
            ?: return ApiResult.Failure("Provinsi dari GPS tidak cocok dengan data wilayah Indonesia.")

        val regenciesRes = fetchRegencies(matchedProvince.code)
        if (regenciesRes !is ApiResult.Success || regenciesRes.data.isEmpty()) {
            return ApiResult.Failure("Daftar kab/kota tidak ditemukan untuk ${matchedProvince.name}.")
        }
        val regencies = regenciesRes.data
        val matchedRegency = matchAnyCandidate(hints.regencyCandidates, regencies)
            ?: regencies.first()

        val districtsRes = fetchDistricts(matchedRegency.code)
        if (districtsRes !is ApiResult.Success || districtsRes.data.isEmpty()) {
            return ApiResult.Failure("Daftar kecamatan tidak ditemukan untuk ${matchedRegency.name}.")
        }
        val districts = districtsRes.data
        val matchedDistrict = matchAnyCandidate(hints.districtCandidates, districts)
            ?: matchAnyCandidate(hints.villageCandidates, districts)
            ?: districts.first()

        val villagesRes = fetchVillages(matchedDistrict.code)
        if (villagesRes !is ApiResult.Success || villagesRes.data.isEmpty()) {
            return ApiResult.Failure("Daftar kelurahan/desa tidak ditemukan untuk ${matchedDistrict.name}.")
        }
        val villages = villagesRes.data
        val matchedVillage = matchAnyCandidate(hints.villageCandidates, villages)
            ?: matchAnyCandidate(hints.districtCandidates, villages)
            ?: villages.first()

        return ApiResult.Success(
            ResolvedLokasi(
                adm4 = matchedVillage.code,
                provinsi = matchedProvince.name,
                kotkab = matchedRegency.name,
                kecamatan = matchedDistrict.name,
                desa = matchedVillage.name,
                latitude = latitude,
                longitude = longitude,
                source = LocationSource.GPS,
            ),
        )
    }

    private fun WilayahItemDto.toWilayah(): WilayahItem? {
        val c = code?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val n = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return WilayahItem(code = c, name = n)
    }

    private fun BmkgCuacaSlotDto.toDomain(): PrakiraanSlot {
        val localStr = localDatetime.orEmpty()
        val hourLabel = if (localStr.length >= 16) localStr.substring(11, 16) else "-"
        val dayLabel = formatShortDate(localStr.take(10))
        return PrakiraanSlot(
            utcDatetime = utcDatetime.orEmpty(),
            localDatetime = localStr,
            dayLabel = dayLabel,
            hourLabel = hourLabel,
            tempC = t?.toInt(),
            humidityPct = hu?.toInt(),
            weatherDesc = weatherDesc ?: weatherDescEn ?: "-",
            weatherCode = weather,
            windSpeedKmh = ws,
            windFrom = wd,
            cloudCoverPct = tcc?.toInt(),
            visibilityText = vsText?.takeIf { it.isNotBlank() },
            precipProbPct = estimatePrecipProbPct(tp = tp, weatherCode = weather, weatherDesc = weatherDesc ?: weatherDescEn),
        )
    }

    private fun mapOpenMeteoDto(
        lokasi: ResolvedLokasi,
        dto: OpenMeteoForecastDto,
        fetchedMillis: Long,
    ): CuacaWilayah? {
        val hourly = dto.hourly
        val times = hourly?.time.orEmpty()
        val temps = hourly?.temperature2m.orEmpty()
        val hums = hourly?.relativeHumidity2m.orEmpty()
        val probs = hourly?.precipitationProbability.orEmpty()
        val codes = hourly?.weatherCode.orEmpty()
        val winds = hourly?.windSpeed10m.orEmpty()

        val slots = times.mapIndexed { idx, isoTime ->
            val datePart = isoTime.take(10)
            val hourPart = if (isoTime.length >= 16) isoTime.substring(11, 16).replace(":", ".") else "-"
            val code = codes.getOrNull(idx)
            PrakiraanSlot(
                utcDatetime = "",
                localDatetime = isoTime.replace("T", " "),
                dayLabel = formatShortDate(datePart),
                hourLabel = hourPart,
                tempC = temps.getOrNull(idx)?.roundToInt(),
                humidityPct = hums.getOrNull(idx)?.roundToInt(),
                weatherDesc = wmoCodeToIndonesian(code),
                weatherCode = code,
                windSpeedKmh = winds.getOrNull(idx),
                windFrom = null,
                cloudCoverPct = null,
                visibilityText = null,
                precipProbPct = probs.getOrNull(idx)?.roundToInt(),
            )
        }

        val currentTimePrefix = dto.current?.time?.take(13)
        val startIdx = if (!currentTimePrefix.isNullOrBlank()) {
            slots.indexOfFirst { it.localDatetime.startsWith(currentTimePrefix.replace("T", " ")) }.coerceAtLeast(0)
        } else {
            0
        }
        val upcomingHourly = slots.drop(startIdx).take(12)

        val currentDto = dto.current
        val currentSlot = if (currentDto != null) {
            val curProb = upcomingHourly.firstOrNull()?.precipProbPct
                ?: estimatePrecipProbPct(currentDto.precipitation, currentDto.weatherCode, wmoCodeToIndonesian(currentDto.weatherCode))
            val curHour = currentDto.time?.let { if (it.length >= 16) it.substring(11, 16).replace(":", ".") else "-" } ?: "-"
            PrakiraanSlot(
                utcDatetime = "",
                localDatetime = currentDto.time.orEmpty().replace("T", " "),
                dayLabel = formatShortDate(currentDto.time.orEmpty().take(10)),
                hourLabel = curHour,
                tempC = currentDto.temperature2m?.roundToInt(),
                humidityPct = currentDto.relativeHumidity2m?.roundToInt(),
                weatherDesc = wmoCodeToIndonesian(currentDto.weatherCode),
                weatherCode = currentDto.weatherCode,
                windSpeedKmh = currentDto.windSpeed10m,
                windFrom = null,
                cloudCoverPct = currentDto.cloudCover?.roundToInt(),
                visibilityText = null,
                precipProbPct = curProb,
            )
        } else {
            upcomingHourly.firstOrNull()
        }

        val dailyDto = dto.daily
        val dailyDates = dailyDto?.time.orEmpty()
        val dailyForecasts = dailyDates
            .drop(1) // index 0 is today; show next 3 days ("3 Hari ke Depan")
            .take(3)
            .mapIndexed { offset, dateIso ->
                val rawIdx = offset + 1
                val code = dailyDto?.weatherCode?.getOrNull(rawIdx)
                val desc = wmoCodeToIndonesian(code)
                DailyWeatherForecast(
                    dateIso = dateIso,
                    dayTitle = formatForecastDayTitle(dateIso = dateIso, offsetFromTomorrow = offset),
                    weatherDesc = desc,
                    minTempC = dailyDto?.temperature2mMin?.getOrNull(rawIdx)?.roundToInt(),
                    maxTempC = dailyDto?.temperature2mMax?.getOrNull(rawIdx)?.roundToInt(),
                    iconVariant = wmoCodeToVariant(code),
                )
            }

        if (currentSlot == null && upcomingHourly.isEmpty()) return null
        return CuacaWilayah(
            adm4 = lokasi.adm4,
            provinsi = lokasi.provinsi,
            kotkab = lokasi.kotkab,
            kecamatan = lokasi.kecamatan,
            desa = lokasi.desa,
            timezone = dto.timezone ?: "Asia/Jakarta",
            analysisDate = dto.current?.time,
            currentSlot = currentSlot,
            upcomingSlots = upcomingHourly,
            isCachedFallback = false,
            fetchedAtLabel = formatTimestampLabel(fetchedMillis),
            dailyForecasts = dailyForecasts,
            sourceLabel = "Open-Meteo",
            latitude = dto.latitude ?: lokasi.latitude,
            longitude = dto.longitude ?: lokasi.longitude,
        )
    }

    private fun deriveDailyForecastsFromSlots(slots: List<PrakiraanSlot>): List<DailyWeatherForecast> {
        val grouped = slots
            .filter { it.localDatetime.length >= 10 }
            .groupBy { it.localDatetime.take(10) }
        val sortedDates = grouped.keys.sorted()
        return sortedDates
            .drop(1)
            .take(3)
            .mapIndexed { offset, dateIso ->
                val daySlots = grouped[dateIso].orEmpty()
                val temps = daySlots.mapNotNull { it.tempC }
                val dominant = daySlots.getOrNull(daySlots.size / 2) ?: daySlots.firstOrNull()
                DailyWeatherForecast(
                    dateIso = dateIso,
                    dayTitle = formatForecastDayTitle(dateIso = dateIso, offsetFromTomorrow = offset),
                    weatherDesc = dominant?.weatherDesc ?: "Berawan",
                    minTempC = temps.minOrNull(),
                    maxTempC = temps.maxOrNull(),
                    iconVariant = dominant?.iconVariant() ?: CuacaIconVariant.CLOUDY,
                )
            }
    }

    private fun BmkgGempaDto.toDomain(): GempaInfo {
        val coords = parseBmkgCoordinates(coordinates)
        val magStr = magnitude.orEmpty().trim()
        return GempaInfo(
            tanggal = tanggal.orEmpty(),
            jam = jam.orEmpty(),
            dateTimeIso = dateTime.orEmpty(),
            lintang = lintang.orEmpty(),
            bujur = bujur.orEmpty(),
            latitude = coords?.first,
            longitude = coords?.second,
            magnitude = magStr.toDoubleOrNull(),
            magnitudeText = magStr.ifBlank { "-" },
            kedalaman = kedalaman.orEmpty(),
            wilayah = wilayah.orEmpty(),
            potensi = potensi?.takeIf { it.isNotBlank() },
            dirasakan = dirasakan?.takeIf { it.isNotBlank() },
            shakemapFile = shakemap?.takeIf { it.isNotBlank() },
        )
    }

    companion object {
        private const val WEATHER_CACHE_TTL_MS = 120_000L
        private const val MAX_FORECAST_SLOTS = 16
        const val DEFAULT_ADM4 = Config.DEFAULT_BMKG_ADM4
        const val RADAR_RAIN_URL = Config.RADAR_RAIN_URL
        const val RADAR_CLOUD_URL = Config.RADAR_CLOUD_URL

        val DEFAULT_LOKASI = Config.DEFAULT_LOKASI

        private val PROVINCE_ALIASES = mapOf(
            "daerah khusus ibukota jakarta" to "dki jakarta",
            "jakarta" to "dki jakarta",
            "daerah istimewa yogyakarta" to "di yogyakarta",
            "yogyakarta" to "di yogyakarta",
            "nanggroe aceh darussalam" to "aceh",
            "bangka belitung" to "kepulauan bangka belitung",
            "kep bangka belitung" to "kepulauan bangka belitung",
            "kep riau" to "kepulauan riau",
            "dk jakarta" to "dki jakarta",
        )

        private val REGION_PREFIXES = listOf(
            "provinsi ",
            "kota administrasi ",
            "kota adm. ",
            "kota adm ",
            "kabupaten ",
            "kab. ",
            "kab ",
            "kota ",
            "kecamatan ",
            "kec. ",
            "kec ",
            "kelurahan ",
            "kel. ",
            "kel ",
            "desa ",
            "gampong ",
            "nagari ",
        )

        fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earthRadiusKm = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return earthRadiusKm * c
        }

        fun parseBmkgCoordinates(raw: String?): Pair<Double, Double>? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split(",")
            if (parts.size != 2) return null
            val lat = parts[0].trim().toDoubleOrNull() ?: return null
            val lon = parts[1].trim().toDoubleOrNull() ?: return null
            return lat to lon
        }

        fun normalizeRegionName(raw: String): String {
            var s = raw.lowercase(Locale.US)
                .replace(".", " ")
                .replace("-", " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            PROVINCE_ALIASES[s]?.let { s = it }
            var changed = true
            while (changed) {
                changed = false
                for (prefix in REGION_PREFIXES) {
                    val cleanPrefix = prefix.replace(".", " ").replace(Regex("\\s+"), " ").trim() + " "
                    if (s.startsWith(cleanPrefix)) {
                        s = s.removePrefix(cleanPrefix).trim()
                        changed = true
                    }
                }
            }
            PROVINCE_ALIASES[s]?.let { s = it }
            return s
        }

        fun matchAnyCandidate(candidates: List<String>, items: List<WilayahItem>): WilayahItem? {
            if (candidates.isEmpty() || items.isEmpty()) return null
            var bestItem: WilayahItem? = null
            var bestScore = 0
            for (candidate in candidates) {
                val normCand = normalizeRegionName(candidate)
                if (normCand.isBlank()) continue
                val candTokens = normCand.split(" ").filter { it.isNotBlank() }.toSet()

                for (item in items) {
                    val normItem = normalizeRegionName(item.name)
                    if (normItem.isBlank()) continue
                    val itemTokens = normItem.split(" ").filter { it.isNotBlank() }.toSet()

                    val score = when {
                        normCand == normItem -> 100
                        candTokens.isNotEmpty() && candTokens == itemTokens -> 90
                        normItem.contains(normCand) || normCand.contains(normItem) -> 75
                        else -> {
                            val overlap = candTokens.intersect(itemTokens).size
                            if (overlap > 0) (overlap * 60) / maxOf(candTokens.size, itemTokens.size) else 0
                        }
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestItem = item
                    }
                }
            }
            return if (bestScore >= 50) bestItem else null
        }

        internal fun findClosestWeatherSlotIndex(slots: List<PrakiraanSlot>, nowMillis: Long): Int {
            if (slots.isEmpty()) return -1
            val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            var bestIndex = 0
            var bestDiff = Long.MAX_VALUE
            slots.forEachIndexed { index, slot ->
                val rawUtc = slot.utcDatetime
                val parsed = try {
                    if (rawUtc.isNotBlank()) parser.parse(rawUtc) else null
                } catch (_: Exception) {
                    null
                }
                if (parsed != null) {
                    val diff = abs(parsed.time - nowMillis)
                    if (diff < bestDiff) {
                        bestDiff = diff
                        bestIndex = index
                    }
                }
            }
            return bestIndex
        }

        private fun formatShortDate(yyyyMmDd: String): String {
            if (yyyyMmDd.length < 10) return yyyyMmDd
            return try {
                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val parsed = parser.parse(yyyyMmDd) ?: return yyyyMmDd
                SimpleDateFormat("dd MMM", Locale.forLanguageTag("id-ID")).format(parsed)
            } catch (_: Exception) {
                yyyyMmDd
            }
        }

        private fun mapPetaBencanaCategory(rawType: String?): String = when (rawType?.trim()?.lowercase()) {
            "flood" -> "Banjir"
            "earthquake" -> "Gempa Bumi"
            "haze", "fire" -> "Kebakaran"
            "wind" -> "Angin Puting Beliung"
            "volcano" -> "Erupsi Gunung Api"
            "landslide" -> "Tanah Longsor"
            else -> "Lainnya"
        }

        private fun parseIsoEpochMillis(rawIso: String): Long {
            if (rawIso.isBlank()) return 0L
            val normalized = rawIso.trim()
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSSX",
                "yyyy-MM-dd'T'HH:mm:ssX",
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd HH:mm:ss",
            )
            for (pattern in patterns) {
                try {
                    val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val parsed = sdf.parse(normalized)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {
                    // Try next format.
                }
            }
            return 0L
        }

        private fun formatTimestampLabel(millis: Long): String {
            return try {
                SimpleDateFormat("HH.mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date(millis))
            } catch (_: Exception) {
                "-"
            }
        }

        private fun formatForecastDayTitle(dateIso: String, offsetFromTomorrow: Int): String {
            if (offsetFromTomorrow == 0) return "Besok"
            return try {
                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val parsed = parser.parse(dateIso) ?: return formatShortDate(dateIso)
                val cal = Calendar.getInstance().apply { time = parsed }
                when (cal.get(Calendar.DAY_OF_WEEK)) {
                    Calendar.SUNDAY -> "Minggu"
                    Calendar.MONDAY -> "Senin"
                    Calendar.TUESDAY -> "Selasa"
                    Calendar.WEDNESDAY -> "Rabu"
                    Calendar.THURSDAY -> "Kamis"
                    Calendar.FRIDAY -> "Jumat"
                    Calendar.SATURDAY -> "Sabtu"
                    else -> formatShortDate(dateIso)
                }
            } catch (_: Exception) {
                formatShortDate(dateIso)
            }
        }

        private fun estimatePrecipProbPct(tp: Double?, weatherCode: Int?, weatherDesc: String?): Int? {
            val desc = weatherDesc?.lowercase().orEmpty()
            return when {
                tp != null && tp > 0.0 -> (tp * 25.0).roundToInt().coerceIn(35, 95)
                desc.contains("petir") || desc.contains("lebat") || (weatherCode != null && weatherCode >= 80) -> 85
                desc.contains("sedang") -> 75
                desc.contains("hujan ringan") || desc.contains("gerimis") || (weatherCode != null && weatherCode >= 51) -> 65
                desc.contains("mendung") || desc.contains("berawan tebal") -> 35
                desc.contains("berawan") -> 20
                desc.contains("cerah") -> 10
                else -> null
            }
        }

        private fun wmoCodeToIndonesian(code: Int?): String = when (code) {
            0 -> "Cerah"
            1 -> "Cerah Berawan"
            2 -> "Berawan Sebagian"
            3 -> "Berawan"
            45, 48 -> "Berkabut"
            51, 53, 55 -> "Gerimis"
            56, 57, 61 -> "Hujan Ringan"
            63, 66, 80, 81 -> "Hujan Sedang"
            65, 67, 82 -> "Hujan Lebat"
            95, 96, 99 -> "Hujan Petir"
            else -> "Berawan"
        }

        private fun wmoCodeToVariant(code: Int?): CuacaIconVariant = when {
            code == null -> CuacaIconVariant.CLOUDY
            code >= 95 -> CuacaIconVariant.STORM
            code >= 51 -> CuacaIconVariant.RAIN
            code == 1 || code == 2 -> CuacaIconVariant.PARTLY_CLOUDY
            code == 0 -> CuacaIconVariant.SUN
            else -> CuacaIconVariant.CLOUDY
        }

        fun latLonToTileXY(lat: Double, lon: Double, zoom: Int): Pair<Int, Int> {
            val clampedLat = lat.coerceIn(-85.0511, 85.0511)
            val n = 1 shl zoom
            val x = floor((lon + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
            val latRad = Math.toRadians(clampedLat)
            val y = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)
            return x to y
        }
    }
}
