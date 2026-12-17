package com.example.siaga.activities

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.siaga.R
import com.example.siaga.helpers.BmkgDialogHelper
import com.example.siaga.helpers.GpsLocationManager
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.ApiResult
import com.example.siaga.models.CuacaIconVariant
import com.example.siaga.models.CuacaWilayah
import com.example.siaga.models.DailyWeatherForecast
import com.example.siaga.models.GpsSnapshot
import com.example.siaga.models.PrakiraanSlot
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.services.BmkgRepository
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Full-screen 1:1 Informasi Cuaca screen combining BMKG official forecasts, Open-Meteo
 * hourly / 3-day outlook & precipitation chance, GPS region auto-detection, and
 * interactive BMKG + RainViewer radar map viewing.
 */
class InformasiCuacaActivity : AppCompatActivity() {

    private lateinit var sessionHandler: SessionHandler
    private lateinit var repository: BmkgRepository
    private lateinit var gpsManager: GpsLocationManager

    private lateinit var cuacaRoot: View
    private lateinit var cuacaTopBar: View
    private lateinit var cuacaScrollView: View
    private lateinit var cuacaBottomBar: View
    private lateinit var btnCuacaBack: ImageButton

    private lateinit var btnCuacaPickRegion: View
    private lateinit var cuacaLocationTitle: TextView
    private lateinit var btnCuacaUseGps: View

    private lateinit var cuacaLoadingRow: View
    private lateinit var cuacaLoadingLabel: TextView
    private lateinit var cuacaErrorBanner: View
    private lateinit var cuacaErrorText: TextView
    private lateinit var btnCuacaRetry: View

    private lateinit var cuacaHeroIcon: ImageView
    private lateinit var cuacaHeroTemp: TextView
    private lateinit var cuacaHeroDesc: TextView
    private lateinit var cuacaMetricHumidity: TextView
    private lateinit var cuacaMetricWind: TextView
    private lateinit var cuacaMetricRainChance: TextView

    private lateinit var cuacaHourlyContainer: LinearLayout
    private lateinit var cuacaDailyContainer: LinearLayout
    private lateinit var cuacaFooterAttribution: TextView
    private lateinit var btnCuacaRadarMap: MaterialButton

    private lateinit var currentLokasi: ResolvedLokasi
    private var latestGps: GpsSnapshot? = null
    private var latestCuaca: CuacaWilayah? = null
    private var selectedHourIndex: Int = 0
    private var locationChanged: Boolean = false

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) {
                requestCurrentGpsAndLoadWeather()
            } else {
                showErrorBanner(getString(R.string.gps_status_permission_needed))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_informasi_cuaca)

        sessionHandler = SessionHandler(this)
        repository = BmkgRepository(weatherDiskCache = sessionHandler)
        gpsManager = GpsLocationManager(this)
        currentLokasi = sessionHandler.readBmkgLokasi()

        bindViews()
        applyWindowInsets()
        setupListeners()
        renderLocationLabel()
        loadWeather(forceRefresh = false)
    }

    private fun bindViews() {
        cuacaRoot = findViewById(R.id.cuacaRoot)
        cuacaTopBar = findViewById(R.id.cuacaTopBar)
        cuacaScrollView = findViewById(R.id.cuacaScrollView)
        cuacaBottomBar = findViewById(R.id.cuacaBottomBar)
        btnCuacaBack = findViewById(R.id.btnCuacaBack)

        btnCuacaPickRegion = findViewById(R.id.btnCuacaPickRegion)
        cuacaLocationTitle = findViewById(R.id.cuacaLocationTitle)
        btnCuacaUseGps = findViewById(R.id.btnCuacaUseGps)

        cuacaLoadingRow = findViewById(R.id.cuacaLoadingRow)
        cuacaLoadingLabel = findViewById(R.id.cuacaLoadingLabel)
        cuacaErrorBanner = findViewById(R.id.cuacaErrorBanner)
        cuacaErrorText = findViewById(R.id.cuacaErrorText)
        btnCuacaRetry = findViewById(R.id.btnCuacaRetry)

        cuacaHeroIcon = findViewById(R.id.cuacaHeroIcon)
        cuacaHeroTemp = findViewById(R.id.cuacaHeroTemp)
        cuacaHeroDesc = findViewById(R.id.cuacaHeroDesc)
        cuacaMetricHumidity = findViewById(R.id.cuacaMetricHumidity)
        cuacaMetricWind = findViewById(R.id.cuacaMetricWind)
        cuacaMetricRainChance = findViewById(R.id.cuacaMetricRainChance)

        cuacaHourlyContainer = findViewById(R.id.cuacaHourlyContainer)
        cuacaDailyContainer = findViewById(R.id.cuacaDailyContainer)
        cuacaFooterAttribution = findViewById(R.id.cuacaFooterAttribution)
        btnCuacaRadarMap = findViewById(R.id.btnCuacaRadarMap)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(cuacaRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            cuacaTopBar.updatePadding(top = bars.top)
            cuacaBottomBar.updatePadding(bottom = bars.bottom + dp(12))
            insets
        }
    }

    private fun setupListeners() {
        btnCuacaBack.setOnClickListener { finishWithLocationState() }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    finishWithLocationState()
                }
            },
        )

        btnCuacaPickRegion.setOnClickListener {
            BmkgDialogHelper.showRegionPickerDialog(
                activity = this,
                scope = lifecycleScope,
                repository = repository,
                currentLokasi = currentLokasi,
                fallbackLat = latestGps?.latitude ?: currentLokasi.latitude,
                fallbackLon = latestGps?.longitude ?: currentLokasi.longitude,
                onApplied = { picked ->
                    currentLokasi = picked
                    sessionHandler.saveBmkgLokasi(picked)
                    locationChanged = true
                    renderLocationLabel()
                    loadWeather(forceRefresh = true)
                },
            )
        }

        btnCuacaUseGps.setOnClickListener { handleUseMyLocationClick() }
        btnCuacaRetry.setOnClickListener { loadWeather(forceRefresh = true) }

        btnCuacaRadarMap.setOnClickListener {
            val lat = latestCuaca?.latitude ?: latestGps?.latitude ?: currentLokasi.latitude
            val lon = latestCuaca?.longitude ?: latestGps?.longitude ?: currentLokasi.longitude
            BmkgDialogHelper.showRadarDialog(
                activity = this,
                scope = lifecycleScope,
                repository = repository,
                initialUrl = BmkgRepository.RADAR_RAIN_URL,
                showRadarModeTabs = true,
                titleRes = R.string.radar_title,
                latitude = lat,
                longitude = lon,
                startOnLiveRadar = false,
            )
        }
    }

    private fun handleUseMyLocationClick() {
        if (!gpsManager.hasLocationPermission()) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
            return
        }
        if (!gpsManager.isLocationEnabled()) {
            AlertDialog.Builder(this)
                .setTitle(R.string.gps_title)
                .setMessage(R.string.gps_status_disabled)
                .setNegativeButton(R.string.form_btn_cancel, null)
                .setPositiveButton(R.string.gps_btn_activate) { _, _ ->
                    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                .show()
            return
        }
        requestCurrentGpsAndLoadWeather()
    }

    private fun requestCurrentGpsAndLoadWeather() {
        cuacaLoadingRow.visibility = View.VISIBLE
        cuacaLoadingLabel.setText(R.string.gps_status_searching)
        cuacaErrorBanner.visibility = View.GONE

        gpsManager.requestSingleFix(
            onLocation = { snapshot ->
                latestGps = snapshot
                cuacaLoadingLabel.setText(R.string.gps_status_resolving)
                lifecycleScope.launch {
                    val hints = gpsManager.reverseGeocodeAndroid(snapshot.latitude, snapshot.longitude)
                        ?: repository.reverseGeocodeNominatim(snapshot.latitude, snapshot.longitude)
                    if (hints != null) {
                        val resolvedRes = repository.resolveAdm4FromHints(
                            hints = hints,
                            latitude = snapshot.latitude,
                            longitude = snapshot.longitude,
                        )
                        if (resolvedRes is ApiResult.Success) {
                            currentLokasi = resolvedRes.data
                            sessionHandler.saveBmkgLokasi(resolvedRes.data)
                            locationChanged = true
                            renderLocationLabel()
                            loadWeather(forceRefresh = true)
                            return@launch
                        }
                    }
                    // Fallback to direct coordinates with Open-Meteo if village lookup failed.
                    currentLokasi = currentLokasi.copy(
                        latitude = snapshot.latitude,
                        longitude = snapshot.longitude,
                    )
                    loadWeather(forceRefresh = true)
                }
            },
            onUnavailable = {
                cuacaLoadingRow.visibility = View.GONE
                showErrorBanner(getString(R.string.gps_status_disabled))
            },
        )
    }

    private fun loadWeather(forceRefresh: Boolean) {
        cuacaLoadingRow.visibility = View.VISIBLE
        cuacaLoadingLabel.setText(R.string.cuaca_loading_text)
        cuacaErrorBanner.visibility = View.GONE

        lifecycleScope.launch {
            when (val res = repository.fetchCuacaLengkap(currentLokasi, forceRefresh = forceRefresh)) {
                is ApiResult.Success -> {
                    cuacaLoadingRow.visibility = View.GONE
                    latestCuaca = res.data
                    selectedHourIndex = 0
                    renderWeatherScreen(res.data)
                }

                is ApiResult.Failure -> {
                    cuacaLoadingRow.visibility = View.GONE
                    showErrorBanner(res.message)
                }

                else -> {
                    cuacaLoadingRow.visibility = View.GONE
                    showErrorBanner("Gagal memuat informasi cuaca.")
                }
            }
        }
    }

    private fun showErrorBanner(message: String) {
        cuacaErrorBanner.visibility = View.VISIBLE
        cuacaErrorText.text = message
    }

    private fun renderLocationLabel() {
        val kec = currentLokasi.kecamatan.trim()
        cuacaLocationTitle.text = when {
            kec.isNotBlank() && kec.startsWith("Kec", ignoreCase = true) -> kec
            kec.isNotBlank() -> "Kec. $kec"
            currentLokasi.desa.isNotBlank() -> currentLokasi.desa
            currentLokasi.kotkab.isNotBlank() -> currentLokasi.kotkab
            else -> currentLokasi.adm4
        }
    }

    private fun renderWeatherScreen(cuaca: CuacaWilayah) {
        val slots = cuaca.upcomingSlots
        val heroSlot = slots.getOrNull(selectedHourIndex) ?: cuaca.currentSlot ?: slots.firstOrNull()
        bindHeroCard(heroSlot)
        renderHourlyStrip(slots, animateStagger = true)
        renderDailyList(cuaca.dailyForecasts)

        val timeText = cuaca.fetchedAtLabel?.takeIf { it.isNotBlank() } ?: "-"
        cuacaFooterAttribution.text = getString(
            R.string.cuaca_source_footer_format,
            cuaca.sourceLabel,
            timeText,
        )
    }

    private fun bindHeroCard(slot: PrakiraanSlot?) {
        cuacaHeroIcon.setImageResource(resolveHeroIconRes(slot?.iconVariant()))
        val temp = slot?.tempC
        if (temp != null) {
            SiagaMotion.rollInt(cuacaHeroTemp, temp) { "$it\u00B0C" }
        } else {
            cuacaHeroTemp.text = "-"
        }
        cuacaHeroDesc.text = slot?.weatherDesc ?: "-"
        val humidity = slot?.humidityPct
        if (humidity != null) {
            SiagaMotion.rollInt(cuacaMetricHumidity, humidity) { "$it%" }
        } else {
            cuacaMetricHumidity.text = "-"
        }
        val wind = slot?.windSpeedKmh?.roundToInt()
        if (wind != null) {
            SiagaMotion.rollInt(cuacaMetricWind, wind) { getString(R.string.cuaca_wind_unit_short, it) }
        } else {
            cuacaMetricWind.text = "-"
        }
        val prob = slot?.precipProbPct ?: fallbackRainProb(slot)
        if (prob != null) {
            SiagaMotion.rollInt(cuacaMetricRainChance, prob) { "$it%" }
        } else {
            cuacaMetricRainChance.text = "-"
        }
    }

    private fun renderHourlyStrip(slots: List<PrakiraanSlot>, animateStagger: Boolean = false) {
        cuacaHourlyContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val previewSlots = slots.take(12)

        previewSlots.forEachIndexed { idx, slot ->
            val card = inflater.inflate(R.layout.item_cuaca_hourly_card, cuacaHourlyContainer, false)
            val root = card.findViewById<LinearLayout>(R.id.cuacaHourlyCardRoot)
            val timeView = card.findViewById<TextView>(R.id.cuacaHourlyTime)
            val iconView = card.findViewById<ImageView>(R.id.cuacaHourlyIcon)
            val tempView = card.findViewById<TextView>(R.id.cuacaHourlyTemp)

            val isSelected = idx == selectedHourIndex
            root.setBackgroundResource(
                if (isSelected) R.drawable.bg_cuaca_hourly_selected else R.drawable.bg_cuaca_hourly_normal,
            )
            timeView.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (isSelected) R.color.lapormas_cta_blue else R.color.lapormas_ink_secondary,
                ),
            )
            timeView.text = slot.hourLabel.replace(":", ".")
            iconView.setImageResource(resolveSlotIconRes(slot.iconVariant()))
            tempView.text = slot.tempC?.let { "$it\u00B0C" } ?: "-"

            root.setOnClickListener {
                selectedHourIndex = idx
                val active = latestCuaca ?: return@setOnClickListener
                bindHeroCard(slot)
                renderHourlyStrip(active.upcomingSlots, animateStagger = false)
                cuacaHourlyContainer.getChildAt(idx)?.let { SiagaMotion.springPop(it) }
            }
            cuacaHourlyContainer.addView(card)
        }
        if (animateStagger) {
            SiagaMotion.staggerRevealChildren(cuacaHourlyContainer)
        }
    }

    private fun renderDailyList(days: List<DailyWeatherForecast>) {
        cuacaDailyContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        days.take(3).forEach { day ->
            val row = inflater.inflate(R.layout.item_cuaca_daily_card, cuacaDailyContainer, false)
            val iconView = row.findViewById<ImageView>(R.id.cuacaDailyIcon)
            val dayTitle = row.findViewById<TextView>(R.id.cuacaDailyDayTitle)
            val descView = row.findViewById<TextView>(R.id.cuacaDailyDesc)
            val minView = row.findViewById<TextView>(R.id.cuacaDailyMinTemp)
            val maxView = row.findViewById<TextView>(R.id.cuacaDailyMaxTemp)

            iconView.setImageResource(resolveSlotIconRes(day.iconVariant))
            dayTitle.text = day.dayTitle
            descView.text = day.weatherDesc
            minView.text = day.minTempC?.let { "$it\u00B0" } ?: "-"
            maxView.text = day.maxTempC?.let { " / $it\u00B0C" } ?: ""
            cuacaDailyContainer.addView(row)
        }
        SiagaMotion.staggerRevealChildren(cuacaDailyContainer)
    }

    private fun resolveHeroIconRes(variant: CuacaIconVariant?): Int = when (variant) {
        CuacaIconVariant.SUN -> R.drawable.ic_cuaca_sun
        CuacaIconVariant.PARTLY_CLOUDY -> R.drawable.ic_cuaca_partly_cloudy
        CuacaIconVariant.CLOUDY -> R.drawable.ic_cuaca_cloudy
        CuacaIconVariant.STORM -> R.drawable.ic_cuaca_storm
        else -> R.drawable.ic_cuaca_hero_rain
    }

    private fun resolveSlotIconRes(variant: CuacaIconVariant): Int = when (variant) {
        CuacaIconVariant.SUN -> R.drawable.ic_cuaca_sun
        CuacaIconVariant.PARTLY_CLOUDY -> R.drawable.ic_cuaca_partly_cloudy
        CuacaIconVariant.CLOUDY -> R.drawable.ic_cuaca_cloudy
        CuacaIconVariant.STORM -> R.drawable.ic_cuaca_storm
        CuacaIconVariant.RAIN -> R.drawable.ic_cuaca_rain
    }

    private fun fallbackRainProb(slot: PrakiraanSlot?): Int? {
        if (slot == null) return null
        return when (slot.iconVariant()) {
            CuacaIconVariant.STORM -> 85
            CuacaIconVariant.RAIN -> 65
            CuacaIconVariant.CLOUDY -> 30
            CuacaIconVariant.PARTLY_CLOUDY -> 20
            CuacaIconVariant.SUN -> 10
        }
    }

    private fun finishWithLocationState() {
        if (locationChanged) {
            setResult(RESULT_OK)
        }
        finish()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
