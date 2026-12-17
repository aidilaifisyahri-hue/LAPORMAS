package com.example.siaga.controllers

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleCoroutineScope
import com.example.siaga.R
import com.example.siaga.adapters.CuacaSlotAdapter
import com.example.siaga.helpers.BmkgDialogHelper
import com.example.siaga.helpers.EarlyWarningEvaluator
import com.example.siaga.helpers.EvaluatedWarningItem
import com.example.siaga.helpers.GpsLocationManager
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.helpers.SiagaNotifier
import com.example.siaga.models.ApiResult
import com.example.siaga.models.CuacaWilayah
import com.example.siaga.models.GempaInfo
import com.example.siaga.models.GpsSnapshot
import com.example.siaga.models.LocationSource
import com.example.siaga.models.PeringatanDini
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.TingkatPeringatan
import com.example.siaga.models.WeatherVisualType
import com.example.siaga.services.BmkgRepository
import com.example.siaga.services.SiagaRemoteRepository
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Coordinates real-time GPS location (`UC18`), BMKG weather + offline cache (`UC18`),
 * BMKG radar/satellite & shakemap viewer (`UC19`), BMKG earthquake monitor,
 * and automatic/admin early warnings (`UC20`, `UC21`, `UC23`).
 */
class BmkgDashboardController(
    private val activity: AppCompatActivity,
    private val scope: LifecycleCoroutineScope,
    private val sessionHandler: SessionHandler,
    private val repository: BmkgRepository,
    private val siagaRepository: SiagaRemoteRepository,
    private val gpsManager: GpsLocationManager,
    private val onRequestLocationPermission: () -> Unit,
    private val onOpenCreateReportFromWarning: () -> Unit,
    private val isStaffRole: () -> Boolean,
    private val onDashboardContextUpdated: (ResolvedLokasi, GpsSnapshot?, GempaInfo?) -> Unit,
) {
    private val weatherSheetView: View = LayoutInflater.from(activity).inflate(R.layout.dialog_info_cuaca, null)
    private val notificationSheetView: View = LayoutInflater.from(activity).inflate(R.layout.dialog_notifikasi, null)

    private val gpsSourceBadge: TextView = weatherSheetView.findViewById(R.id.gpsSourceBadge)
    private val gpsLocationLabel: TextView = weatherSheetView.findViewById(R.id.gpsLocationLabel)
    private val gpsStatusDetail: TextView = weatherSheetView.findViewById(R.id.gpsStatusDetail)
    private val btnRefreshGps: MaterialButton = weatherSheetView.findViewById(R.id.btnRefreshGps)
    private val btnPickRegion: MaterialButton = weatherSheetView.findViewById(R.id.btnPickRegion)

    private val weatherAdm4Label: TextView = weatherSheetView.findViewById(R.id.weatherAdm4Label)
    private val weatherIconView: ImageView = weatherSheetView.findViewById(R.id.weatherIconView)
    private val weatherLoadingPanel: View = weatherSheetView.findViewById(R.id.weatherLoadingPanel)
    private val weatherErrorPanel: View = weatherSheetView.findViewById(R.id.weatherErrorPanel)
    private val weatherErrorText: TextView = weatherSheetView.findViewById(R.id.weatherErrorText)
    private val weatherRetryButton: MaterialButton = weatherSheetView.findViewById(R.id.weatherRetryButton)
    private val weatherContentPanel: View = weatherSheetView.findViewById(R.id.weatherContentPanel)
    private val weatherTempText: TextView = weatherSheetView.findViewById(R.id.weatherTempText)
    private val weatherDescText: TextView = weatherSheetView.findViewById(R.id.weatherDescText)
    private val weatherAreaDetailText: TextView = weatherSheetView.findViewById(R.id.weatherAreaDetailText)
    private val weatherHumidityText: TextView = weatherSheetView.findViewById(R.id.weatherHumidityText)
    private val weatherWindText: TextView = weatherSheetView.findViewById(R.id.weatherWindText)
    private val weatherCloudText: TextView = weatherSheetView.findViewById(R.id.weatherCloudText)
    private val weatherVisibilityText: TextView = weatherSheetView.findViewById(R.id.weatherVisibilityText)
    private val weatherForecastStrip: LinearLayout = weatherSheetView.findViewById(R.id.weatherForecastStrip)
    private val weatherCachedBanner: TextView = weatherSheetView.findViewById(R.id.weatherCachedBanner)
    private val weatherTimestampText: TextView = weatherSheetView.findViewById(R.id.weatherTimestampText)
    private val btnOpenWeatherRadar: MaterialButton = weatherSheetView.findViewById(R.id.btnOpenWeatherRadar)

    private val gempaTimeText: TextView = weatherSheetView.findViewById(R.id.gempaTimeText)
    private val gempaLoadingPanel: View = weatherSheetView.findViewById(R.id.gempaLoadingPanel)
    private val gempaErrorPanel: View = weatherSheetView.findViewById(R.id.gempaErrorPanel)
    private val gempaErrorText: TextView = weatherSheetView.findViewById(R.id.gempaErrorText)
    private val gempaRetryButton: MaterialButton = weatherSheetView.findViewById(R.id.gempaRetryButton)
    private val gempaContentPanel: View = weatherSheetView.findViewById(R.id.gempaContentPanel)
    private val gempaMagnitudeText: TextView = weatherSheetView.findViewById(R.id.gempaMagnitudeText)
    private val gempaMetaText: TextView = weatherSheetView.findViewById(R.id.gempaMetaText)
    private val gempaPotensiText: TextView = weatherSheetView.findViewById(R.id.gempaPotensiText)
    private val gempaWilayahText: TextView = weatherSheetView.findViewById(R.id.gempaWilayahText)
    private val gempaDistanceText: TextView = weatherSheetView.findViewById(R.id.gempaDistanceText)
    private val gempaDirasakanText: TextView = weatherSheetView.findViewById(R.id.gempaDirasakanText)
    private val btnGempaList: MaterialButton = weatherSheetView.findViewById(R.id.btnGempaList)
    private val btnGempaShakemap: MaterialButton = weatherSheetView.findViewById(R.id.btnGempaShakemap)

    private val warningCountBadge: TextView = notificationSheetView.findViewById(R.id.warningCountBadge)
    private val warningsEmptyText: TextView = notificationSheetView.findViewById(R.id.warningsEmptyText)
    private val warningsListContainer: LinearLayout = notificationSheetView.findViewById(R.id.warningsListContainer)
    private val btnReportFromWarning: MaterialButton = notificationSheetView.findViewById(R.id.btnReportFromWarning)
    private val btnManageWarnings: MaterialButton = notificationSheetView.findViewById(R.id.btnManageWarnings)

    private var currentLokasi: ResolvedLokasi = sessionHandler.readBmkgLokasi()
    private var latestGps: GpsSnapshot? = null
    private var lastGeocodedLatLon: Pair<Double, Double>? = null
    private var hasAskedPermissionOnce: Boolean = false

    private var latestCuaca: CuacaWilayah? = null
    private var latestGempa: GempaInfo? = null
    private var recentGempaList: List<GempaInfo> = emptyList()
    private var serverWarnings: List<PeringatanDini> = emptyList()
    private var lastEvaluatedWarnings: List<EvaluatedWarningItem> = emptyList()

    init {
        bindActions()
        renderLocationHeader()
        refreshStaffVisibility()
    }

    private fun bindActions() {
        btnRefreshGps.setOnClickListener { handleGpsButtonClick() }
        btnPickRegion.setOnClickListener { openRegionPickerDialog() }
        weatherRetryButton.setOnClickListener { loadWeather(forceRefresh = true) }
        btnOpenWeatherRadar.setOnClickListener {
            openBmkgImageDialog(
                initialUrl = BmkgRepository.RADAR_RAIN_URL,
                showRadarModeTabs = true,
                titleRes = R.string.radar_title,
            )
        }
        gempaRetryButton.setOnClickListener { loadGempa() }
        btnGempaList.setOnClickListener { openGempaListDialog() }
        btnGempaShakemap.setOnClickListener {
            val url = latestGempa?.shakemapUrl() ?: return@setOnClickListener
            openBmkgImageDialog(
                initialUrl = url,
                showRadarModeTabs = false,
                titleRes = R.string.gempa_shakemap_btn,
            )
        }
        btnReportFromWarning.setOnClickListener {
            activeSheetDialog?.dismiss()
            onOpenCreateReportFromWarning()
        }
        btnManageWarnings.setOnClickListener { openWarningManageDialog(existing = null) }
    }

    private var activeSheetDialog: AlertDialog? = null

    fun openWeatherDialog() {
        refreshAll()
        showReusableSheet(R.string.home_weather_dialog_title, weatherSheetView)
    }

    fun openNotificationsDialog() {
        evaluateAndRenderWarnings(notifySystem = false)
        showReusableSheet(R.string.home_notif_dialog_title, notificationSheetView)
    }

    private fun showReusableSheet(titleRes: Int, contentView: View) {
        activeSheetDialog?.dismiss()
        (contentView.parent as? ViewGroup)?.removeView(contentView)
        val dlg = AlertDialog.Builder(activity)
            .setTitle(titleRes)
            .setView(contentView)
            .setPositiveButton(R.string.detail_btn_close, null)
            .create()
        activeSheetDialog = dlg
        SiagaMotion.showDialogAsymmetric(dlg)
    }

    fun refreshStaffVisibility() {
        btnManageWarnings.visibility = if (isStaffRole()) View.VISIBLE else View.GONE
        evaluateAndRenderWarnings(notifySystem = false)
    }

    fun start(autoRequestPermission: Boolean) {
        refreshStaffVisibility()
        loadAllBmkg(forceRefresh = false)
        if (gpsManager.hasLocationPermission()) {
            startRealtimeGps()
        } else {
            renderPermissionOrProviderMessage()
            if (autoRequestPermission && !hasAskedPermissionOnce) {
                hasAskedPermissionOnce = true
                onRequestLocationPermission()
            }
        }
    }

    fun onStart() {
        if (gpsManager.hasLocationPermission() && gpsManager.isLocationEnabled()) {
            startRealtimeGps()
        } else {
            renderPermissionOrProviderMessage()
        }
    }

    fun onStop() {
        gpsManager.stopRealtimeUpdates()
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            if (gpsManager.isLocationEnabled()) {
                startRealtimeGps()
                requestImmediateGpsAndResolve(overrideManual = true)
            } else {
                renderPermissionOrProviderMessage()
            }
        } else {
            renderPermissionOrProviderMessage()
        }
    }

    fun refreshAll() {
        refreshStaffVisibility()
        loadAllBmkg(forceRefresh = true)
        if (gpsManager.hasLocationPermission() && gpsManager.isLocationEnabled()) {
            requestImmediateGpsAndResolve(overrideManual = currentLokasi.source != LocationSource.MANUAL)
        }
    }

    fun refreshWarningsFromPrefs() {
        evaluateAndRenderWarnings(notifySystem = false)
    }

    fun syncLocationFromSession() {
        val saved = sessionHandler.readBmkgLokasi()
        currentLokasi = saved
        renderLocationHeader()
        onDashboardContextUpdated(currentLokasi, latestGps, latestGempa)
        loadWeather(forceRefresh = true)
    }

    fun currentEvaluatedWarnings(): List<PeringatanDini> = lastEvaluatedWarnings.map { it.warning }

    fun openManageWarningsDialog() {
        openWarningManageDialog(existing = null)
    }

    fun currentCoordinatesOrNull(): Pair<Double, Double>? {
        val gps = latestGps
        if (gps != null) return gps.latitude to gps.longitude
        val lat = currentLokasi.latitude
        val lon = currentLokasi.longitude
        return if (lat != null && lon != null) lat to lon else null
    }

    fun currentLocationSummary(): String = currentLokasi.shortLabel().ifBlank { currentLokasi.adm4 }

    fun resolveCurrentAddressForReport(
        onResult: (address: String, lat: Double, lon: Double) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!gpsManager.hasLocationPermission()) {
            onRequestLocationPermission()
            onError(activity.getString(R.string.gps_fill_report_unavailable))
            return
        }
        if (!gpsManager.isLocationEnabled()) {
            onError(activity.getString(R.string.gps_status_disabled))
            return
        }

        val existing = latestGps ?: gpsManager.readBestLastKnown()
        if (existing != null) {
            formatAddressForReport(existing, onResult)
            return
        }

        gpsManager.requestSingleFix(
            onLocation = { snapshot ->
                onGpsSnapshotReceived(snapshot, overrideManual = false)
                formatAddressForReport(snapshot, onResult)
            },
            onUnavailable = {
                onError(activity.getString(R.string.gps_fill_report_unavailable))
            },
        )
    }

    private fun formatAddressForReport(
        snapshot: GpsSnapshot,
        onResult: (String, Double, Double) -> Unit,
    ) {
        scope.launch {
            val hints = gpsManager.reverseGeocodeAndroid(snapshot.latitude, snapshot.longitude)
                ?: repository.reverseGeocodeNominatim(snapshot.latitude, snapshot.longitude)
            val coords = String.format(Locale.US, "%.5f, %.5f", snapshot.latitude, snapshot.longitude)
            val base = hints?.readableAddress?.takeIf { it.isNotBlank() }
                ?: currentLokasi.shortLabel()
            val combined = if (base.isNotBlank()) "$base ($coords)" else "GPS: $coords"
            onResult(combined.take(255), snapshot.latitude, snapshot.longitude)
        }
    }

    private fun handleGpsButtonClick() {
        if (!gpsManager.hasLocationPermission()) {
            onRequestLocationPermission()
            return
        }
        if (!gpsManager.isLocationEnabled()) {
            AlertDialog.Builder(activity)
                .setTitle(R.string.gps_title)
                .setMessage(R.string.gps_status_disabled)
                .setNegativeButton(R.string.form_btn_cancel, null)
                .setPositiveButton(R.string.gps_btn_activate) { _, _ ->
                    activity.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
                .show()
            return
        }
        requestImmediateGpsAndResolve(overrideManual = true)
    }

    private fun startRealtimeGps() {
        if (!gpsManager.isLocationEnabled()) {
            renderPermissionOrProviderMessage()
            return
        }
        gpsStatusDetail.text = activity.getString(R.string.gps_status_searching)
        btnRefreshGps.setText(R.string.gps_btn_refresh)
        gpsManager.startRealtimeUpdates { snapshot ->
            onGpsSnapshotReceived(snapshot, overrideManual = currentLokasi.source != LocationSource.MANUAL)
        }
    }

    private fun requestImmediateGpsAndResolve(overrideManual: Boolean) {
        gpsStatusDetail.text = activity.getString(R.string.gps_status_searching)
        btnRefreshGps.setText(R.string.gps_btn_refresh)
        gpsManager.requestSingleFix(
            onLocation = { snapshot ->
                onGpsSnapshotReceived(snapshot, overrideManual = overrideManual)
            },
            onUnavailable = {
                renderPermissionOrProviderMessage()
            },
        )
    }

    private fun onGpsSnapshotReceived(snapshot: GpsSnapshot, overrideManual: Boolean) {
        latestGps = snapshot
        renderLocationHeader()
        updateGempaDistance()
        onDashboardContextUpdated(currentLokasi, latestGps, latestGempa)

        val lastGeo = lastGeocodedLatLon
        val movedFarEnough = lastGeo == null ||
            BmkgRepository.haversineKm(lastGeo.first, lastGeo.second, snapshot.latitude, snapshot.longitude) >= 0.25

        if (!overrideManual || !movedFarEnough) return

        lastGeocodedLatLon = snapshot.latitude to snapshot.longitude
        gpsStatusDetail.text = activity.getString(R.string.gps_status_resolving)

        scope.launch {
            val hints = gpsManager.reverseGeocodeAndroid(snapshot.latitude, snapshot.longitude)
                ?: repository.reverseGeocodeNominatim(snapshot.latitude, snapshot.longitude)

            if (hints != null) {
                val resolvedRes = repository.resolveAdm4FromHints(
                    hints = hints,
                    latitude = snapshot.latitude,
                    longitude = snapshot.longitude,
                )
                if (resolvedRes is ApiResult.Success) {
                    val newLokasi = resolvedRes.data
                    val changedAdm4 = newLokasi.adm4 != currentLokasi.adm4
                    currentLokasi = newLokasi
                    sessionHandler.saveBmkgLokasi(newLokasi)
                    renderLocationHeader()
                    onDashboardContextUpdated(currentLokasi, latestGps, latestGempa)
                    if (changedAdm4) {
                        loadWeather(forceRefresh = false)
                    } else {
                        evaluateAndRenderWarnings(notifySystem = false)
                    }
                    return@launch
                }
            }
            renderLocationHeader()
        }
    }

    private fun renderPermissionOrProviderMessage() {
        btnRefreshGps.setText(
            if (gpsManager.hasLocationPermission() && gpsManager.isLocationEnabled()) {
                R.string.gps_btn_refresh
            } else {
                R.string.gps_btn_activate
            },
        )
        val snap = latestGps
        if (snap != null) {
            renderLocationHeader()
            return
        }
        gpsStatusDetail.text = when {
            !gpsManager.hasLocationPermission() -> activity.getString(R.string.gps_status_permission_needed)
            !gpsManager.isLocationEnabled() -> activity.getString(R.string.gps_status_disabled)
            else -> activity.getString(R.string.gps_status_searching)
        }
    }

    private fun renderLocationHeader() {
        gpsLocationLabel.text = currentLokasi.shortLabel().ifBlank { currentLokasi.adm4 }
        gpsSourceBadge.setText(
            when (currentLokasi.source) {
                LocationSource.GPS -> R.string.gps_badge_realtime
                LocationSource.MANUAL -> R.string.gps_badge_manual
                LocationSource.DEFAULT -> R.string.gps_badge_default
            },
        )
        btnRefreshGps.setText(
            if (gpsManager.hasLocationPermission() && gpsManager.isLocationEnabled()) {
                R.string.gps_btn_refresh
            } else {
                R.string.gps_btn_activate
            },
        )

        val snap = latestGps
        if (snap != null) {
            val acc = snap.accuracyMeters?.let { "~${it.roundToInt()} m" }
            gpsStatusDetail.text = if (acc != null) {
                activity.getString(R.string.gps_coords_format, snap.latitude, snap.longitude, acc)
            } else {
                activity.getString(R.string.gps_coords_no_acc, snap.latitude, snap.longitude)
            }
        } else {
            renderPermissionOrProviderMessage()
        }
    }

    private fun loadAllBmkg(forceRefresh: Boolean) {
        loadWeather(forceRefresh)
        loadGempa()
        loadServerWarnings()
    }

    private fun loadWeather(forceRefresh: Boolean) {
        weatherAdm4Label.text = activity.getString(R.string.bmkg_weather_subtitle, currentLokasi.adm4)
        weatherLoadingPanel.visibility = View.VISIBLE
        weatherErrorPanel.visibility = View.GONE
        weatherContentPanel.visibility = View.GONE

        scope.launch {
            when (val res = repository.fetchPrakiraanCuaca(currentLokasi.adm4, forceRefresh = forceRefresh)) {
                is ApiResult.Success -> {
                    latestCuaca = res.data
                    renderWeather(res.data)
                    evaluateAndRenderWarnings(notifySystem = true)
                }

                is ApiResult.Failure -> showWeatherError(res.message)
                is ApiResult.Unauthorized -> showWeatherError(res.message)
                is ApiResult.ValidationError -> showWeatherError(res.message)
            }
        }
    }

    private fun showWeatherError(message: String) {
        weatherLoadingPanel.visibility = View.GONE
        weatherContentPanel.visibility = View.GONE
        weatherErrorPanel.visibility = View.VISIBLE
        weatherErrorText.text = message
    }

    private fun renderWeather(cuaca: CuacaWilayah) {
        weatherLoadingPanel.visibility = View.GONE
        weatherErrorPanel.visibility = View.GONE
        weatherContentPanel.visibility = View.VISIBLE

        weatherAdm4Label.text = activity.getString(R.string.bmkg_weather_subtitle, cuaca.adm4)
        val slot = cuaca.currentSlot
        weatherTempText.text = slot?.tempC?.let { "$it\u00B0C" } ?: "-"
        weatherDescText.text = slot?.weatherDesc ?: "-"
        val locPart = listOf(cuaca.desa, cuaca.kecamatan, cuaca.kotkab)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
        weatherAreaDetailText.text = if (slot != null) {
            "$locPart (${slot.hourLabel})"
        } else {
            locPart
        }

        val iconRes = when (slot?.visualType()) {
            WeatherVisualType.SUN -> R.drawable.ic_weather_sun
            WeatherVisualType.RAIN -> R.drawable.ic_weather_rain
            else -> R.drawable.ic_weather_cloud
        }
        weatherIconView.setImageResource(iconRes)

        weatherHumidityText.text = slot?.humidityPct?.let { "$it%" } ?: "-"
        weatherWindText.text = if (slot?.windSpeedKmh != null) {
            val dir = slot.windFrom?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            "${slot.windSpeedKmh} km/jam$dir"
        } else {
            "-"
        }
        weatherCloudText.text = slot?.cloudCoverPct?.let { "$it%" } ?: "-"
        weatherVisibilityText.text = slot?.visibilityText ?: "-"

        if (cuaca.isCachedFallback) {
            weatherCachedBanner.visibility = View.VISIBLE
            weatherCachedBanner.text = activity.getString(
                R.string.weather_cached_banner,
                cuaca.fetchedAtLabel ?: "-",
            )
        } else {
            weatherCachedBanner.visibility = View.GONE
        }

        val ts = cuaca.fetchedAtLabel ?: cuaca.analysisDate
        if (!ts.isNullOrBlank()) {
            weatherTimestampText.visibility = View.VISIBLE
            weatherTimestampText.text = activity.getString(R.string.weather_timestamp_format, ts)
        } else {
            weatherTimestampText.visibility = View.GONE
        }

        CuacaSlotAdapter.renderSlots(activity, weatherForecastStrip, cuaca.upcomingSlots)
    }

    private fun loadGempa() {
        gempaLoadingPanel.visibility = View.VISIBLE
        gempaErrorPanel.visibility = View.GONE
        gempaContentPanel.visibility = View.GONE

        scope.launch {
            when (val res = repository.fetchGempaTerkini()) {
                is ApiResult.Success -> {
                    latestGempa = res.data.first
                    recentGempaList = res.data.second
                    renderGempa(res.data.first)
                    onDashboardContextUpdated(currentLokasi, latestGps, latestGempa)
                    evaluateAndRenderWarnings(notifySystem = true)
                }

                is ApiResult.Failure -> showGempaError(res.message)
                is ApiResult.Unauthorized -> showGempaError(res.message)
                is ApiResult.ValidationError -> showGempaError(res.message)
            }
        }
    }

    private fun showGempaError(message: String) {
        gempaLoadingPanel.visibility = View.GONE
        gempaContentPanel.visibility = View.GONE
        gempaErrorPanel.visibility = View.VISIBLE
        gempaErrorText.text = message
    }

    private fun renderGempa(gempa: GempaInfo) {
        gempaLoadingPanel.visibility = View.GONE
        gempaErrorPanel.visibility = View.GONE
        gempaContentPanel.visibility = View.VISIBLE

        gempaTimeText.text = listOf(gempa.tanggal, gempa.jam).filter { it.isNotBlank() }.joinToString(", ")
        gempaMagnitudeText.text = "M ${gempa.magnitudeText}"
        gempaMetaText.text = "Kedalaman ${gempa.kedalaman} | ${gempa.lintang}, ${gempa.bujur}"
        gempaWilayahText.text = gempa.wilayah

        val potensiText = gempa.potensi ?: "Informasi potensi belum tersedia"
        gempaPotensiText.text = potensiText
        val isDangerous = gempa.hasTsunamiPotential()
        val fgRes = if (isDangerous) R.color.siaga_status_rejected_fg else R.color.siaga_status_resolved_fg
        val bgRes = if (isDangerous) R.color.siaga_status_rejected_bg else R.color.siaga_status_resolved_bg
        gempaPotensiText.setTextColor(ContextCompat.getColor(activity, fgRes))
        val pill = ContextCompat.getDrawable(activity, R.drawable.bg_siaga_badge_pill)?.mutate()
        if (pill is GradientDrawable) {
            pill.setColor(ContextCompat.getColor(activity, bgRes))
            gempaPotensiText.background = pill
        }

        if (gempa.dirasakan.isNullOrBlank()) {
            gempaDirasakanText.visibility = View.GONE
        } else {
            gempaDirasakanText.visibility = View.VISIBLE
            gempaDirasakanText.text = "Dirasakan: ${gempa.dirasakan}"
        }

        btnGempaShakemap.visibility = if (gempa.shakemapUrl() != null) View.VISIBLE else View.GONE
        updateGempaDistance()
    }

    private fun updateGempaDistance() {
        val gempa = latestGempa ?: return
        val gLat = gempa.latitude
        val gLon = gempa.longitude
        val snap = latestGps
        if (snap != null && gLat != null && gLon != null) {
            val km = BmkgRepository.haversineKm(snap.latitude, snap.longitude, gLat, gLon)
            gempaDistanceText.text = activity.getString(
                R.string.bmkg_gempa_distance_format,
                String.format(Locale.US, "%.0f", km),
            )
        } else {
            gempaDistanceText.text = activity.getString(R.string.bmkg_gempa_distance_unknown)
        }
    }

    private fun openGempaListDialog() {
        val list = recentGempaList
        if (list.isEmpty()) {
            val emptyDlg = AlertDialog.Builder(activity)
                .setTitle(R.string.bmkg_gempa_list_title)
                .setMessage(R.string.bmkg_gempa_loading)
                .setPositiveButton(R.string.detail_btn_close, null)
                .create()
            SiagaMotion.showDialogAsymmetric(emptyDlg)
            return
        }

        val snap = latestGps
        val lines = list.map { item ->
            val dist = if (snap != null && item.latitude != null && item.longitude != null) {
                val km = BmkgRepository.haversineKm(snap.latitude, snap.longitude, item.latitude, item.longitude)
                " (${km.roundToInt()} km dari GPS)"
            } else {
                ""
            }
            "M ${item.magnitudeText} | ${item.tanggal} ${item.jam}\n${item.wilayah} | Kedalaman ${item.kedalaman}$dist"
        }

        val listDlg = AlertDialog.Builder(activity)
            .setTitle(R.string.bmkg_gempa_list_title)
            .setItems(lines.toTypedArray(), null)
            .setPositiveButton(R.string.detail_btn_close, null)
            .create()
        SiagaMotion.showDialogAsymmetric(listDlg)
    }

    private fun openBmkgImageDialog(
        initialUrl: String,
        showRadarModeTabs: Boolean,
        titleRes: Int,
    ) {
        val coords = currentCoordinatesOrNull()
        BmkgDialogHelper.showRadarDialog(
            activity = activity,
            scope = scope,
            repository = repository,
            initialUrl = initialUrl,
            showRadarModeTabs = showRadarModeTabs,
            titleRes = titleRes,
            latitude = coords?.first,
            longitude = coords?.second,
        )
    }

    private fun loadServerWarnings() {
        val hasSessionToken = !sessionHandler.readToken().isNullOrBlank()
        if (!hasSessionToken) {
            serverWarnings = sessionHandler.readLocalPeringatan()
            evaluateAndRenderWarnings(notifySystem = true)
            return
        }
        scope.launch {
            serverWarnings = when (val res = siagaRepository.fetchPeringatan()) {
                is ApiResult.Success -> res.data
                is ApiResult.Failure -> sessionHandler.readLocalPeringatan()
                else -> sessionHandler.readLocalPeringatan()
            }
            evaluateAndRenderWarnings(notifySystem = true)
        }
    }

    private fun evaluateAndRenderWarnings(notifySystem: Boolean) {
        val mergedServer = (serverWarnings + sessionHandler.readLocalPeringatan())
            .distinctBy { it.id }
        val allWarnings = EarlyWarningEvaluator.evaluate(
            cuaca = latestCuaca,
            gempa = latestGempa,
            serverWarnings = mergedServer,
            userLokasi = currentLokasi,
        )
        val prefs = sessionHandler.readPreferensiNotifikasi()
        val evaluated = EarlyWarningEvaluator.filterForPreferences(
            warnings = allWarnings,
            preferences = prefs,
            userLokasi = currentLokasi,
        )
        lastEvaluatedWarnings = evaluated

        renderWarningsPanel(evaluated)
        if (notifySystem && evaluated.isNotEmpty()) {
            SiagaNotifier.notifyNewWarnings(activity, sessionHandler, evaluated)
        }
    }

    private fun renderWarningsPanel(items: List<EvaluatedWarningItem>) {
        if (items.isEmpty()) {
            warningCountBadge.visibility = View.GONE
            warningsEmptyText.visibility = View.VISIBLE
            warningsListContainer.visibility = View.GONE
            warningsListContainer.removeAllViews()
            return
        }

        warningCountBadge.visibility = View.VISIBLE
        warningCountBadge.text = "${items.size} Aktif"
        warningsEmptyText.visibility = View.GONE
        warningsListContainer.visibility = View.VISIBLE
        warningsListContainer.removeAllViews()

        val density = activity.resources.displayMetrics.density
        for (item in items) {
            val warning = item.warning
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = ContextCompat.getDrawable(activity, R.drawable.bg_siaga_status_card)
                val pad = (12 * density).roundToInt()
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = (8 * density).roundToInt()
                }
            }

            val badgeRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val levelView = TextView(activity).apply {
                text = warning.tingkat.label
                textSize = 11f
                setTypeface(null, android.graphics.Typeface.BOLD)
                val (bgRes, fgRes) = when (warning.tingkat) {
                    TingkatPeringatan.AWAS -> R.color.siaga_status_rejected_bg to R.color.siaga_status_rejected_fg
                    TingkatPeringatan.SIAGA -> R.color.siaga_status_process_bg to R.color.siaga_status_process_fg
                    TingkatPeringatan.INFO -> R.color.siaga_status_waiting_bg to R.color.siaga_status_waiting_fg
                }
                setTextColor(ContextCompat.getColor(activity, fgRes))
                val pill = ContextCompat.getDrawable(activity, R.drawable.bg_siaga_badge_pill)?.mutate()
                if (pill is GradientDrawable) {
                    pill.setColor(ContextCompat.getColor(activity, bgRes))
                    background = pill
                }
                val hPad = (10 * density).roundToInt()
                val vPad = (3 * density).roundToInt()
                setPadding(hPad, vPad, hPad, vPad)
            }
            badgeRow.addView(levelView)

            if (item.isSafetyOverride) {
                val overrideView = TextView(activity).apply {
                    text = "Prioritas Keselamatan"
                    textSize = 11f
                    setTextColor(ContextCompat.getColor(activity, R.color.siaga_error_ink))
                    setPadding((8 * density).roundToInt(), 0, 0, 0)
                }
                badgeRow.addView(overrideView)
            }
            card.addView(badgeRow)

            val titleView = TextView(activity).apply {
                text = "${warning.jenisBahaya} (${warning.wilayahSasaran})"
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(activity, R.color.siaga_ink_primary))
                setPadding(0, (6 * density).roundToInt(), 0, 0)
            }
            card.addView(titleView)

            val msgView = TextView(activity).apply {
                text = "${warning.pesan}\nSaran: ${warning.saranKewaspadaan}"
                textSize = 13f
                setLineSpacing(0f, 1.2f)
                setTextColor(ContextCompat.getColor(activity, R.color.siaga_ink_secondary))
                setPadding(0, (4 * density).roundToInt(), 0, 0)
            }
            card.addView(msgView)

            val localTag = if (warning.isLocalOnly) " (Lokal Admin)" else ""
            val metaView = TextView(activity).apply {
                text = "Berlaku: ${warning.masaBerlaku} | ${warning.sumber}$localTag"
                textSize = 11f
                setTextColor(ContextCompat.getColor(activity, R.color.siaga_ink_muted))
                setPadding(0, (4 * density).roundToInt(), 0, 0)
            }
            card.addView(metaView)

            if (isStaffRole() && !warning.isOtomatis) {
                val actionBtn = MaterialButton(activity, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "Ubah / Batalkan Peringatan"
                    isAllCaps = false
                    minHeight = (48 * density).roundToInt()
                    setOnClickListener { openWarningManageDialog(existing = warning) }
                }
                card.addView(actionBtn)
            }

            warningsListContainer.addView(card)
        }
        SiagaMotion.staggerRevealChildren(warningsListContainer)
    }

    private fun openWarningManageDialog(existing: PeringatanDini?) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_kelola_peringatan, null)
        val hazardInput = view.findViewById<EditText>(R.id.inputWarningHazard)
        val regionInput = view.findViewById<EditText>(R.id.inputWarningRegion)
        val levelSpinner = view.findViewById<Spinner>(R.id.spinnerWarningLevel)
        val msgInput = view.findViewById<EditText>(R.id.inputWarningMessage)
        val adviceInput = view.findViewById<EditText>(R.id.inputWarningAdvice)
        val expiryInput = view.findViewById<EditText>(R.id.inputWarningExpiry)
        val errView = view.findViewById<TextView>(R.id.warningFormError)

        val levels = TingkatPeringatan.entries.toList()
        val adapter = ArrayAdapter(
            activity,
            android.R.layout.simple_spinner_item,
            levels.map { it.label },
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        levelSpinner.adapter = adapter

        if (existing != null) {
            hazardInput.setText(existing.jenisBahaya)
            regionInput.setText(existing.wilayahSasaran)
            levelSpinner.setSelection(levels.indexOf(existing.tingkat).coerceAtLeast(0))
            msgInput.setText(existing.pesan)
            adviceInput.setText(existing.saranKewaspadaan)
            expiryInput.setText(existing.masaBerlaku)
        } else {
            regionInput.setText(currentLocationSummary())
        }

        val builder = AlertDialog.Builder(activity)
            .setTitle(if (existing == null) R.string.warning_btn_add else R.string.warning_btn_manage)
            .setView(view)
            .setNeutralButton(R.string.form_btn_cancel, null)
            .setPositiveButton(R.string.warning_btn_add, null)

        if (existing != null) {
            builder.setNegativeButton("Batalkan Peringatan", null)
        }

        val dialog = builder.create()
        dialog.setOnShowListener {
            val saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            saveBtn.setOnClickListener {
                val hazard = hazardInput.text.toString().trim()
                val region = regionInput.text.toString().trim()
                val message = msgInput.text.toString().trim()
                val advice = adviceInput.text.toString().trim()
                val expiry = expiryInput.text.toString().trim()

                if (hazard.isEmpty() || region.isEmpty() || message.length < 5) {
                    errView.visibility = View.VISIBLE
                    errView.text = "Jenis bahaya, wilayah sasaran, dan pesan (min. 5 karakter) wajib diisi."
                    return@setOnClickListener
                }
                errView.visibility = View.GONE
                saveBtn.isEnabled = false

                val level = levels[levelSpinner.selectedItemPosition]
                val draft = PeringatanDini(
                    id = existing?.id ?: "adm-${UUID.randomUUID().toString().take(8)}",
                    jenisBahaya = hazard,
                    wilayahSasaran = region,
                    tingkat = level,
                    pesan = message,
                    saranKewaspadaan = advice.ifBlank { "Ikuti arahan petugas dan siapkan jalur evakuasi." },
                    masaBerlaku = expiry.ifBlank { "Hingga pembaruan berikutnya" },
                    sumber = "Buletin Admin SIAGA",
                    isOtomatis = false,
                    aktif = true,
                    dibatalkan = false,
                    riwayatPerubahan = (existing?.riwayatPerubahan.orEmpty() +
                        if (existing == null) "Diterbitkan" else "Diperbarui").takeLast(5),
                )

                scope.launch {
                    val res = if (existing == null || existing.isLocalOnly) {
                        siagaRepository.savePeringatan(draft)
                    } else {
                        siagaRepository.updatePeringatan(draft)
                    }
                    saveBtn.isEnabled = true

                    when (res) {
                        is ApiResult.Success -> {
                            dialog.dismiss()
                            loadServerWarnings()
                        }

                        is ApiResult.Failure -> {
                            if (res.isEndpointMissing) {
                                val savedLocal = draft.copy(isLocalOnly = true)
                                val nextList = (sessionHandler.readLocalPeringatan()
                                    .filterNot { it.id == savedLocal.id } + savedLocal)
                                sessionHandler.saveLocalPeringatan(nextList)
                                dialog.dismiss()
                                evaluateAndRenderWarnings(notifySystem = true)
                            } else {
                                errView.visibility = View.VISIBLE
                                errView.text = res.message
                            }
                        }

                        else -> {
                            errView.visibility = View.VISIBLE
                            errView.text = "Gagal menyimpan peringatan."
                        }
                    }
                }
            }

            if (existing != null) {
                val cancelBtn = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                cancelBtn.setOnClickListener {
                    cancelBtn.isEnabled = false
                    val cancelled = existing.copy(
                        aktif = false,
                        dibatalkan = true,
                        riwayatPerubahan = existing.riwayatPerubahan + "Dibatalkan Admin",
                    )
                    scope.launch {
                        val res = siagaRepository.updatePeringatan(cancelled)
                        if (res is ApiResult.Success) {
                            dialog.dismiss()
                            loadServerWarnings()
                        } else {
                            val nextLocal = sessionHandler.readLocalPeringatan()
                                .filterNot { it.id == existing.id }
                            sessionHandler.saveLocalPeringatan(nextLocal)
                            dialog.dismiss()
                            loadServerWarnings()
                        }
                    }
                }
            }
        }
        SiagaMotion.showDialogAsymmetric(dialog)
    }

    private fun openRegionPickerDialog() {
        BmkgDialogHelper.showRegionPickerDialog(
            activity = activity,
            scope = scope,
            repository = repository,
            currentLokasi = currentLokasi,
            fallbackLat = latestGps?.latitude ?: currentLokasi.latitude,
            fallbackLon = latestGps?.longitude ?: currentLokasi.longitude,
            onApplied = { picked ->
                currentLokasi = picked
                sessionHandler.saveBmkgLokasi(picked)
                renderLocationHeader()
                onDashboardContextUpdated(currentLokasi, latestGps, latestGempa)
                loadWeather(forceRefresh = true)
            },
        )
    }
}
