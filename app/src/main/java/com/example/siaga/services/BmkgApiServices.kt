package com.example.siaga.services

import com.example.siaga.models.BmkgCuacaResponseDto
import com.example.siaga.models.BmkgGempaListResponseDto
import com.example.siaga.models.BmkgGempaSingleResponseDto
import com.example.siaga.models.NominatimReverseDto
import com.example.siaga.models.OpenMeteoForecastDto
import com.example.siaga.models.PetaBencanaReportsResponseDto
import com.example.siaga.models.RainViewerMapsDto
import com.example.siaga.models.UsgsEarthquakeResponseDto
import com.example.siaga.models.WilayahResponseDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface BmkgWeatherApiService {
    @GET("publik/prakiraan-cuaca")
    suspend fun getPrakiraanCuaca(
        @Query("adm4") adm4: String,
    ): Response<BmkgCuacaResponseDto>
}

interface BmkgTewsApiService {
    @GET("autogempa.json")
    suspend fun getAutoGempa(): Response<BmkgGempaSingleResponseDto>

    @GET("gempaterkini.json")
    suspend fun getGempaTerkini(): Response<BmkgGempaListResponseDto>

    @GET("gempadirasakan.json")
    suspend fun getGempaDirasakan(): Response<BmkgGempaListResponseDto>
}

interface PetaBencanaApiService {
    @GET("reports")
    suspend fun getRecentReports(
        @Query("timeperiod") timePeriodSeconds: Int = 604800,
        @Query("geoformat") geoformat: String = "geojson",
    ): Response<PetaBencanaReportsResponseDto>
}

interface UsgsEarthquakeApiService {
    @GET("query")
    suspend fun queryIndonesiaQuakes(
        @Query("format") format: String = "geojson",
        @Query("minlatitude") minLat: Double = -11.5,
        @Query("maxlatitude") maxLat: Double = 6.5,
        @Query("minlongitude") minLon: Double = 94.5,
        @Query("maxlongitude") maxLon: Double = 141.5,
        @Query("minmagnitude") minMagnitude: Double = 4.0,
        @Query("limit") limit: Int = 25,
        @Query("orderby") orderBy: String = "time",
    ): Response<UsgsEarthquakeResponseDto>
}

interface BmkgImageApiService {
    @GET
    suspend fun downloadImage(@Url url: String): Response<ResponseBody>
}

interface WilayahApiService {
    @GET("provinces.json")
    suspend fun getProvinces(): Response<WilayahResponseDto>

    @GET("regencies/{provinceCode}.json")
    suspend fun getRegencies(
        @Path("provinceCode") provinceCode: String,
    ): Response<WilayahResponseDto>

    @GET("districts/{regencyCode}.json")
    suspend fun getDistricts(
        @Path("regencyCode") regencyCode: String,
    ): Response<WilayahResponseDto>

    @GET("villages/{districtCode}.json")
    suspend fun getVillages(
        @Path("districtCode") districtCode: String,
    ): Response<WilayahResponseDto>
}

interface NominatimApiService {
    @GET("reverse")
    suspend fun reverseGeocode(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("format") format: String = "jsonv2",
        @Query("zoom") zoom: Int = 18,
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("accept-language") language: String = "id",
        @Header("User-Agent") userAgent: String = "SiagaAndroid/1.0",
    ): Response<NominatimReverseDto>
}

interface OpenMeteoApiService {
    @GET("forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,precipitation,weather_code,cloud_cover,wind_speed_10m",
        @Query("hourly") hourly: String = "temperature_2m,relative_humidity_2m,precipitation_probability,weather_code,wind_speed_10m",
        @Query("daily") daily: String = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 4,
    ): Response<OpenMeteoForecastDto>
}

interface RainViewerApiService {
    @GET("weather-maps.json")
    suspend fun getWeatherMaps(): Response<RainViewerMapsDto>
}
