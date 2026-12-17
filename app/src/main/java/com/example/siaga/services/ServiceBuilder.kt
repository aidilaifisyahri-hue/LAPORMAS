package com.example.siaga.services

import com.example.siaga.BuildConfig
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SessionTokenSource
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class AuthInterceptor(
    private val tokenSource: SessionTokenSource,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenSource.readToken()
        val request = chain.request().newBuilder()
            .header("Accept", "application/json")
            .apply {
                if (!token.isNullOrBlank()) {
                    header("Authorization", "Bearer $token")
                }
            }
            .build()
        return chain.proceed(request)
    }
}

object ServiceBuilder {

    private val publicOkHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logger)
        }
        builder.build()
    }

    fun <T> buildService(
        serviceType: Class<T>,
        baseUrl: String = Config.BASE_URL,
        tokenSource: SessionTokenSource? = null,
    ): T {
        val clientBuilder = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)

        if (tokenSource != null) {
            clientBuilder.addInterceptor(AuthInterceptor(tokenSource))
        }

        if (BuildConfig.DEBUG) {
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
                redactHeader("Authorization")
            }
            clientBuilder.addInterceptor(logger)
        }

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(clientBuilder.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(serviceType)
    }

    fun <T> buildService(
        serviceType: Class<T>,
        sessionHandler: SessionHandler,
    ): T = buildService(
        serviceType = serviceType,
        baseUrl = sessionHandler.readBaseUrl(),
        tokenSource = sessionHandler,
    )

    // Separate client from Laravel so Sanctum bearer tokens are never forwarded to public BMKG/OSM APIs.
    fun <T> buildPublicService(
        serviceType: Class<T>,
        baseUrl: String,
    ): T = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(publicOkHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(serviceType)

    val weatherService: BmkgWeatherApiService by lazy {
        buildPublicService(BmkgWeatherApiService::class.java, Config.BMKG_WEATHER_BASE_URL)
    }

    val tewsService: BmkgTewsApiService by lazy {
        buildPublicService(BmkgTewsApiService::class.java, Config.BMKG_TEWS_BASE_URL)
    }

    val imageService: BmkgImageApiService by lazy {
        buildPublicService(BmkgImageApiService::class.java, Config.BMKG_IMAGE_BASE_URL)
    }

    val wilayahService: WilayahApiService by lazy {
        buildPublicService(WilayahApiService::class.java, Config.WILAYAH_BASE_URL)
    }

    val nominatimService: NominatimApiService by lazy {
        buildPublicService(NominatimApiService::class.java, Config.NOMINATIM_BASE_URL)
    }

    val petaBencanaService: PetaBencanaApiService by lazy {
        buildPublicService(PetaBencanaApiService::class.java, Config.PETABENCANA_BASE_URL)
    }

    val usgsService: UsgsEarthquakeApiService by lazy {
        buildPublicService(UsgsEarthquakeApiService::class.java, Config.USGS_BASE_URL)
    }

    val openMeteoService: OpenMeteoApiService by lazy {
        buildPublicService(OpenMeteoApiService::class.java, Config.OPEN_METEO_BASE_URL)
    }

    val rainViewerService: RainViewerApiService by lazy {
        buildPublicService(RainViewerApiService::class.java, Config.RAINVIEWER_BASE_URL)
    }
}
