package com.example.siaga.controllers

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleCoroutineScope
import com.example.siaga.R
import com.example.siaga.activities.DetailBencanaActivity
import com.example.siaga.activities.DetailEvakuasiActivity
import com.example.siaga.activities.DetailPeringatanActivity
import com.example.siaga.activities.DetailTitikRawanActivity
import com.example.siaga.activities.RiwayatLokasiActivity
import com.example.siaga.adapters.LaporanAdapter
import com.example.siaga.helpers.DisasterDetailRecord
import com.example.siaga.helpers.LocationHistoryCatalog
import com.example.siaga.helpers.LocationNewsLink
import com.example.siaga.helpers.PetaRangeHelper
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.helpers.YearBoundsState
import com.example.siaga.models.ApiResult
import com.example.siaga.models.GempaInfo
import com.example.siaga.models.GpsSnapshot
import com.example.siaga.models.Laporan
import com.example.siaga.models.LocationSource
import com.example.siaga.models.PeringatanDini
import com.example.siaga.models.PetaKejadianItem
import com.example.siaga.models.PetaRiwayatEntry
import com.example.siaga.models.PetaRiwayatResult
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.RiwayatBencanaItem
import com.example.siaga.models.StatusTitikRawan
import com.example.siaga.models.TingkatPeringatan
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.services.BmkgRepository
import com.example.siaga.services.SiagaRemoteRepository
import com.example.siaga.views.GoogleMapMarkerFactory
import com.example.siaga.views.SiagaGoogleMapView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.slider.RangeSlider
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class MapLayerMode {
    SEBARAN_AKTUAL,
    RIWAYAT,
    TITIK_RAWAN,
    EVAKUASI,
    KAJIAN_ADMIN,
}

/**
 * Manages the unified Peta screen (`Kejadian`, `Riwayat`, `Wilayah Rawan`) over
 * [SiagaGoogleMapView] (local Google-Maps-styled cartography without Google Maps API keys),
 * GPS-centered proximity history, dismissible marker popups, and manual refresh.
 */
class MapSiagaController(
    private val activity: AppCompatActivity,
    private val scope: LifecycleCoroutineScope,
    private val sessionHandler: SessionHandler,
    private val repository: SiagaRemoteRepository,
    private val isStaffRole: () -> Boolean,
    private val currentCoordinatesProvider: () -> Pair<Double, Double>?,
    private val onRequestLocationPermission: () -> Unit,
    private val onOpenReportDetail: (Laporan) -> Unit,
    private val onOpenNearestEvacuation: ((Double, Double) -> Unit)? = null,
    private val bmkgRepository: BmkgRepository = BmkgRepository(),
) {
    private val btnPetaHeaderRefresh: ImageButton = activity.findViewById(R.id.btnPetaHeaderRefresh)
    private val btnPetaHeaderSearch: ImageButton = activity.findViewById(R.id.btnPetaHeaderSearch)
    private val petaSearchInput: EditText = activity.findViewById(R.id.petaSearchInput)
    private val tabPetaKejadian: TextView = activity.findViewById(R.id.tabPetaKejadian)
    private val tabPetaRiwayat: TextView = activity.findViewById(R.id.tabPetaRiwayat)
    private val tabPetaRawan: TextView = activity.findViewById(R.id.tabPetaRawan)

    private val petaRefreshStatusBanner: View = activity.findViewById(R.id.petaRefreshStatusBanner)
    private val petaRefreshSpinner: ProgressBar = activity.findViewById(R.id.petaRefreshSpinner)
    private val petaRefreshStatusText: TextView = activity.findViewById(R.id.petaRefreshStatusText)

    private val petaRiwayatRangeOverlay: View = activity.findViewById(R.id.petaRiwayatRangeOverlay)
    private val petaRiwayatRangeTitle: TextView = activity.findViewById(R.id.petaRiwayatRangeTitle)
    private val petaRiwayatRangeBoundsLabel: TextView = activity.findViewById(R.id.petaRiwayatRangeBoundsLabel)
    private val petaRiwayatSingleYearLabel: TextView = activity.findViewById(R.id.petaRiwayatSingleYearLabel)
    private val petaRiwayatRangeSliderGroup: View = activity.findViewById(R.id.petaRiwayatRangeSliderGroup)
    private val petaRiwayatRangeSlider: RangeSlider = activity.findViewById(R.id.petaRiwayatRangeSlider)
    private val petaRiwayatYearMinLabel: TextView = activity.findViewById(R.id.petaRiwayatYearMinLabel)
    private val petaRiwayatYearMaxLabel: TextView = activity.findViewById(R.id.petaRiwayatYearMaxLabel)

    private val petaStaffChipScroll: View = activity.findViewById(R.id.petaStaffChipScroll)
    private val mapLayerChipGroup: ChipGroup = activity.findViewById(R.id.mapLayerChipGroup)
    private val chipLayerKajian: Chip = activity.findViewById(R.id.chipLayerKajian)

    private val googleMapView: SiagaGoogleMapView = activity.findViewById(R.id.googleMapView)
    private val petaLegendKejadian: View = activity.findViewById(R.id.petaLegendKejadian)
    private val petaLegendRawan: View = activity.findViewById(R.id.petaLegendRawan)
    private val petaLegendRiwayat: View = activity.findViewById(R.id.petaLegendRiwayat)
    private val btnMapFocusMe: View = activity.findViewById(R.id.btnMapFocusMe)
    private val btnMapZoomOut: MaterialButton = activity.findViewById(R.id.btnMapZoomOut)
    private val btnMapZoomIn: MaterialButton = activity.findViewById(R.id.btnMapZoomIn)
    private val btnMapReset: MaterialButton = activity.findViewById(R.id.btnMapReset)

    private val selectedPinCard: View = activity.findViewById(R.id.selectedPinCard)
    private val btnClosePinPopup: ImageButton = activity.findViewById(R.id.btnClosePinPopup)

    private val petaSheetIncidentGroup: View = activity.findViewById(R.id.petaSheetIncidentGroup)
    private val petaSheetCategoryIcon: ImageView = activity.findViewById(R.id.petaSheetCategoryIcon)
    private val petaSheetIncidentTitle: TextView = activity.findViewById(R.id.petaSheetIncidentTitle)
    private val petaSheetIncidentMeta: TextView = activity.findViewById(R.id.petaSheetIncidentMeta)
    private val petaSheetIncidentDateTime: TextView = activity.findViewById(R.id.petaSheetIncidentDateTime)
    private val petaSheetCategoryLabel: TextView = activity.findViewById(R.id.petaSheetCategoryLabel)
    private val petaSheetStatusPill: View = activity.findViewById(R.id.petaSheetStatusPill)
    private val petaSheetStatusIcon: ImageView = activity.findViewById(R.id.petaSheetStatusIcon)
    private val petaSheetStatusText: TextView = activity.findViewById(R.id.petaSheetStatusText)
    private val petaSheetIncidentSource: TextView = activity.findViewById(R.id.petaSheetIncidentSource)
    private val btnPetaSeeDetail: MaterialButton = activity.findViewById(R.id.btnPetaSeeDetail)

    private val petaSheetRiwayatDetailGroup: View = activity.findViewById(R.id.petaSheetRiwayatDetailGroup)
    private val petaSheetRiwayatCatIcon: ImageView = activity.findViewById(R.id.petaSheetRiwayatCatIcon)
    private val petaSheetRiwayatTitle: TextView = activity.findViewById(R.id.petaSheetRiwayatTitle)
    private val petaSheetRiwayatMeta: TextView = activity.findViewById(R.id.petaSheetRiwayatMeta)
    private val petaSheetRiwayatCategoryText: TextView = activity.findViewById(R.id.petaSheetRiwayatCategoryText)
    private val petaSheetRiwayatYearBadge: TextView = activity.findViewById(R.id.petaSheetRiwayatYearBadge)
    private val petaSheetRiwayatDistancePill: View = activity.findViewById(R.id.petaSheetRiwayatDistancePill)
    private val petaSheetRiwayatDistanceText: TextView = activity.findViewById(R.id.petaSheetRiwayatDistanceText)
    private val petaSheetRiwayatDescription: TextView = activity.findViewById(R.id.petaSheetRiwayatDescription)
    private val petaSheetRiwayatSource: TextView = activity.findViewById(R.id.petaSheetRiwayatSource)
    private val btnPetaRiwayatDetailOpen: MaterialButton = activity.findViewById(R.id.btnPetaRiwayatDetailOpen)

    private val petaSheetRawanGroup: View = activity.findViewById(R.id.petaSheetRawanGroup)
    private val selectedPinTitle: TextView = activity.findViewById(R.id.selectedPinTitle)
    private val petaRawanSubtitle: TextView = activity.findViewById(R.id.petaRawanSubtitle)
    private val petaRawanCatIcon: ImageView = activity.findViewById(R.id.petaRawanCatIcon)
    private val petaRawanCatText: TextView = activity.findViewById(R.id.petaRawanCatText)
    private val petaRawanRiskPill: View = activity.findViewById(R.id.petaRawanRiskPill)
    private val petaRawanRiskIcon: ImageView = activity.findViewById(R.id.petaRawanRiskIcon)
    private val petaRawanRiskText: TextView = activity.findViewById(R.id.petaRawanRiskText)
    private val selectedPinSummary: TextView = activity.findViewById(R.id.selectedPinSummary)
    private val btnPetaRawanDetail: MaterialButton = activity.findViewById(R.id.btnPetaRawanDetail)
    private val btnPetaSeeHistory: MaterialButton = activity.findViewById(R.id.btnPetaSeeHistory)
    private val btnPetaNearestEvac: MaterialButton = activity.findViewById(R.id.btnPetaNearestEvac)
    private val btnOpenPinMaps: MaterialButton = activity.findViewById(R.id.btnOpenPinMaps)
    private val btnPinVerifyRawan: MaterialButton = activity.findViewById(R.id.btnPinVerifyRawan)

    private val petaSheetRiwayatGroup: View = activity.findViewById(R.id.petaSheetRiwayatGroup)

    private val mapAdminActionsRow: View = activity.findViewById(R.id.mapAdminActionsRow)
    private val btnAddTitikRawan: MaterialButton = activity.findViewById(R.id.btnAddTitikRawan)
    private val btnAddEvakuasi: MaterialButton = activity.findViewById(R.id.btnAddEvakuasi)
    private val mapEmptyText: TextView = activity.findViewById(R.id.mapEmptyText)
    private val mapItemsListContainer: LinearLayout = activity.findViewById(R.id.mapItemsListContainer)

    private var activeLayer: MapLayerMode = MapLayerMode.SEBARAN_AKTUAL
    private var searchQuery: String = ""
    private var reports: List<Laporan> = emptyList()
    private var latestGempa: GempaInfo? = null
    private var userLokasi: ResolvedLokasi? = null
    private var latestGps: GpsSnapshot? = null

    private var serverKejadian: List<PetaKejadianItem> = emptyList()
    private var serverRiwayatResult: PetaRiwayatResult? = null
    private var serverRawan: List<TitikRawan> = emptyList()
    private var staffRawan: List<TitikRawan> = emptyList()
    private var serverEvakuasi: List<TitikEvakuasi> = emptyList()
    private var nearbyLiveHistory: List<RiwayatBencanaItem> = emptyList()

    private var isRefreshingData: Boolean = false
    private var hasLoadedInitialPeta: Boolean = false
    private var lastFetchTimestampMs: Long = 0L
    private var statusBannerHideJob: Job? = null

    private var featureByKey = mapOf<String, SiagaGoogleMapView.MarkerItem>()
    private var selectedFeatureKey: String? = null
    private var selectedStartYear: Int? = null
    private var selectedEndYear: Int? = null
    private var isUpdatingRangeSlider: Boolean = false

    init {
        bindActions()
        refreshRoleVisibility()
    }

    fun onMapCreate(savedInstanceState: Bundle?) {
        renderCurrentLayer(recenter = false)
    }

    fun onMapStart() = Unit
    fun onMapResume() = Unit
    fun onMapPause() = Unit
    fun onMapStop() = Unit

    fun onMapDestroy() {
        statusBannerHideJob?.cancel()
        GoogleMapMarkerFactory.clearCache()
    }

    fun onMapLowMemory() {
        GoogleMapMarkerFactory.clearCache()
    }

    fun onMapSaveInstanceState(outState: Bundle) = Unit

    @SuppressLint("ClickableViewAccessibility")
    private fun bindActions() {
        googleMapView.onMarkerSelected = { item ->
            selectFeatureByKey(item.key, focusCamera = false)
        }
        googleMapView.onMapEmptyTapped = {
            dismissSelectedPopup()
        }

        btnPetaHeaderRefresh.setOnClickListener {
            refreshAllPetaData(forceRefresh = true)
        }

        btnPetaHeaderSearch.setOnClickListener {
            val showing = petaSearchInput.visibility == View.VISIBLE
            petaSearchInput.visibility = if (showing) View.GONE else View.VISIBLE
            if (showing) {
                searchQuery = ""
                petaSearchInput.setText("")
                renderCurrentLayer(recenter = false)
            } else {
                petaSearchInput.requestFocus()
            }
        }

        petaSearchInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    searchQuery = s?.toString()?.trim().orEmpty()
                    renderCurrentLayer(recenter = false)
                }
            },
        )

        tabPetaKejadian.setOnClickListener { selectLayer(MapLayerMode.SEBARAN_AKTUAL) }
        tabPetaRiwayat.setOnClickListener { selectLayer(MapLayerMode.RIWAYAT) }
        tabPetaRawan.setOnClickListener { selectLayer(MapLayerMode.TITIK_RAWAN) }

        petaRiwayatRangeSlider.addOnChangeListener { slider, _, fromUser ->
            if (!fromUser || isUpdatingRangeSlider) return@addOnChangeListener
            val values = slider.values
            if (values.size >= 2) {
                selectedStartYear = values[0].roundToInt()
                selectedEndYear = values[1].roundToInt()
                updateRangeTitleText()
                renderCurrentLayer(recenter = false)
            }
        }

        btnClosePinPopup.setOnClickListener {
            dismissSelectedPopup()
        }

        mapLayerChipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val mode = when (checkedIds.firstOrNull()) {
                R.id.chipLayerRawan -> MapLayerMode.TITIK_RAWAN
                R.id.chipLayerEvakuasi -> MapLayerMode.EVAKUASI
                R.id.chipLayerKajian -> MapLayerMode.KAJIAN_ADMIN
                else -> MapLayerMode.SEBARAN_AKTUAL
            }
            if (activeLayer != mode) {
                activeLayer = mode
                dismissSelectedPopup()
                syncTopModeControls()
                renderCurrentLayer(recenter = true)
            }
        }

        btnMapZoomIn.setOnClickListener { googleMapView.zoomIn() }
        btnMapZoomOut.setOnClickListener { googleMapView.zoomOut() }
        btnMapReset.setOnClickListener { googleMapView.focusOnAllMarkersOrUser(animate = true) }
        btnMapFocusMe.setOnClickListener {
            val coords = resolveUserCoordinates()
            if (coords != null) {
                googleMapView.focusOnCoordinate(coords.first, coords.second, zoom = 340f, animate = true)
            } else {
                onRequestLocationPermission()
                showTransientStatusBanner(
                    message = activity.getString(R.string.gps_fill_report_unavailable),
                    isError = false,
                )
            }
        }

        btnAddTitikRawan.setOnClickListener { openManageHazardDialog(existing = null) }
        btnAddEvakuasi.setOnClickListener { openManageEvacuationDialog(existing = null) }
        syncTopModeControls()
    }

    fun onTabOpened() {
        refreshRoleVisibility()
        syncTopModeControls()
        renderCurrentLayer(recenter = !hasLoadedInitialPeta)
        val elapsedMs = System.currentTimeMillis() - lastFetchTimestampMs
        if (!hasLoadedInitialPeta || elapsedMs > REFRESH_THROTTLE_MS) {
            refreshAllPetaData(forceRefresh = false)
        }
    }

    fun refreshMapLayers() {
        refreshAllPetaData(forceRefresh = true)
    }

    fun refreshRoleVisibility() {
        val staff = isStaffRole()
        petaStaffChipScroll.visibility = if (staff) View.VISIBLE else View.GONE
        mapAdminActionsRow.visibility = if (staff) View.VISIBLE else View.GONE
        chipLayerKajian.visibility = if (staff) View.VISIBLE else View.GONE
    }

    fun updateReports(newReports: List<Laporan>) {
        reports = newReports
        renderCurrentLayer(recenter = false)
    }

    fun updateOperationalData(
        newReports: List<Laporan>,
        newLokasi: ResolvedLokasi?,
        newGps: GpsSnapshot?,
        newGempa: GempaInfo?,
    ) {
        reports = newReports
        if (newLokasi != null) userLokasi = newLokasi
        if (newGps != null) latestGps = newGps
        if (newGempa != null) latestGempa = newGempa
        renderCurrentLayer(recenter = false)
    }

    fun focusOnExternalCoordinate(lat: Double, lon: Double, reportId: Long? = null) {
        activeLayer = MapLayerMode.SEBARAN_AKTUAL
        mapLayerChipGroup.check(R.id.chipLayerAktual)
        syncTopModeControls()
        renderCurrentLayer(recenter = false)
        googleMapView.focusOnCoordinate(lat, lon, zoom = 340f, animate = true)
        if (reportId != null) {
            selectFeatureByKey("incident_$reportId", focusCamera = false)
        }
    }

    fun selectLayer(mode: MapLayerMode) {
        activeLayer = mode
        dismissSelectedPopup()
        when (mode) {
            MapLayerMode.SEBARAN_AKTUAL -> mapLayerChipGroup.check(R.id.chipLayerAktual)
            MapLayerMode.TITIK_RAWAN -> mapLayerChipGroup.check(R.id.chipLayerRawan)
            MapLayerMode.EVAKUASI -> mapLayerChipGroup.check(R.id.chipLayerEvakuasi)
            MapLayerMode.KAJIAN_ADMIN -> mapLayerChipGroup.check(R.id.chipLayerKajian)
            MapLayerMode.RIWAYAT -> Unit
        }
        syncTopModeControls()
        renderCurrentLayer(recenter = true)
        val isEmptyActive = when (mode) {
            MapLayerMode.SEBARAN_AKTUAL -> serverKejadian.isEmpty() && reports.isEmpty()
            MapLayerMode.RIWAYAT -> serverRiwayatResult == null
            MapLayerMode.TITIK_RAWAN -> serverRawan.isEmpty()
            else -> false
        }
        if (isEmptyActive && !isRefreshingData) {
            refreshAllPetaData(forceRefresh = false)
        }
    }

    fun currentEvakuasiPoints(): List<TitikEvakuasi> =
        mergedEvakuasi().filter { it.terverifikasi }

    fun currentVerifiedHazards(): List<TitikRawan> =
        mergedRawan().filter { it.status == StatusTitikRawan.TERVERIFIKASI }

    private fun refreshAllPetaData(forceRefresh: Boolean) {
        if (isRefreshingData) return
        isRefreshingData = true
        statusBannerHideJob?.cancel()
        petaRefreshStatusBanner.visibility = View.VISIBLE
        petaRefreshSpinner.visibility = View.VISIBLE
        petaRefreshStatusText.setText(R.string.peta_refresh_loading)
        btnPetaHeaderRefresh.isEnabled = false
        btnPetaHeaderRefresh.alpha = 0.45f

        val coords = resolveUserCoordinates()
        val hasToken = !sessionHandler.readToken().isNullOrBlank()
        val staff = isStaffRole()

        scope.launch {
            var anySuccess = false
            var anyFailure = false

            coroutineScope {
                val kejadianDef = async {
                    repository.fetchPetaKejadian(lat = coords?.first, lon = coords?.second, query = null)
                }
                val riwayatDef = async {
                    repository.fetchPetaRiwayat(lat = coords?.first, lon = coords?.second, query = null)
                }
                val rawanDef = async {
                    repository.fetchPetaWilayahRawan(lat = coords?.first, lon = coords?.second, query = null)
                }
                val liveHistoryDef = async {
                    bmkgRepository.fetchDisasterHistory(forceRefresh = forceRefresh)
                }
                val staffRawanDef = if (hasToken && staff) {
                    async { repository.fetchTitikRawan() }
                } else {
                    null
                }
                val evacDef = if (hasToken) {
                    async { repository.fetchEvakuasi() }
                } else {
                    null
                }

                when (val kRes = kejadianDef.await()) {
                    is ApiResult.Success -> {
                        serverKejadian = kRes.data
                        anySuccess = true
                    }
                    else -> anyFailure = true
                }

                when (val rRes = riwayatDef.await()) {
                    is ApiResult.Success -> {
                        serverRiwayatResult = rRes.data
                        anySuccess = true
                    }
                    else -> anyFailure = true
                }

                when (val wRes = rawanDef.await()) {
                    is ApiResult.Success -> {
                        serverRawan = wRes.data
                        anySuccess = true
                    }
                    else -> anyFailure = true
                }

                when (val hRes = liveHistoryDef.await()) {
                    is ApiResult.Success -> nearbyLiveHistory = hRes.data
                    else -> Unit
                }

                if (staffRawanDef != null) {
                    when (val srRes = staffRawanDef.await()) {
                        is ApiResult.Success -> staffRawan = srRes.data
                        else -> Unit
                    }
                }
                if (evacDef != null) {
                    when (val evRes = evacDef.await()) {
                        is ApiResult.Success -> serverEvakuasi = evRes.data
                        else -> Unit
                    }
                }
            }

            isRefreshingData = false
            hasLoadedInitialPeta = true
            lastFetchTimestampMs = System.currentTimeMillis()
            btnPetaHeaderRefresh.isEnabled = true
            btnPetaHeaderRefresh.alpha = 1f

            renderCurrentLayer(recenter = false)

            when {
                !anyFailure -> showTransientStatusBanner(
                    message = activity.getString(R.string.peta_refresh_success),
                    isError = false,
                )
                anySuccess -> showTransientStatusBanner(
                    message = activity.getString(R.string.peta_refresh_partial_error),
                    isError = true,
                )
                else -> showTransientStatusBanner(
                    message = activity.getString(R.string.peta_refresh_partial_error),
                    isError = true,
                )
            }
        }
    }

    private fun showTransientStatusBanner(message: String, isError: Boolean) {
        statusBannerHideJob?.cancel()
        petaRefreshStatusBanner.visibility = View.VISIBLE
        petaRefreshSpinner.visibility = View.GONE
        petaRefreshStatusText.text = message
        val tintRes = if (isError) R.color.lapormas_warning_pill_fg_aa else R.color.lapormas_detail_advice_title
        petaRefreshStatusText.setTextColor(ContextCompat.getColor(activity, tintRes))
        statusBannerHideJob = scope.launch {
            delay(2_800L)
            petaRefreshStatusBanner.visibility = View.GONE
        }
    }

    private fun syncTopModeControls() {
        val isKejadian = activeLayer == MapLayerMode.SEBARAN_AKTUAL
        val isRiwayat = activeLayer == MapLayerMode.RIWAYAT
        val isRawan = activeLayer == MapLayerMode.TITIK_RAWAN

        val tabs = listOf(
            Triple(tabPetaKejadian, isKejadian, R.drawable.bg_evac_toggle_selected),
            Triple(tabPetaRiwayat, isRiwayat, R.drawable.bg_evac_toggle_selected),
            Triple(tabPetaRawan, isRawan, R.drawable.bg_evac_toggle_selected),
        )
        tabs.forEach { (tab, selected, selectedBg) ->
            if (selected) {
                tab.setBackgroundResource(selectedBg)
                tab.setTextColor(ContextCompat.getColor(activity, R.color.white))
                tab.setTypeface(null, android.graphics.Typeface.BOLD)
                SiagaMotion.springPop(tab, fromScale = 0.94f, durationMs = 320L)
            } else {
                tab.background = null
                tab.setTextColor(ContextCompat.getColor(activity, R.color.lapormas_ink_secondary))
                tab.setTypeface(null, android.graphics.Typeface.NORMAL)
            }
        }

        petaRiwayatRangeOverlay.visibility = if (isRiwayat) View.VISIBLE else View.GONE
        petaLegendKejadian.visibility = if (isKejadian) View.VISIBLE else View.GONE
        petaLegendRiwayat.visibility = if (isRiwayat) View.VISIBLE else View.GONE
        petaLegendRawan.visibility = if (isRawan || activeLayer == MapLayerMode.KAJIAN_ADMIN) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private fun renderCurrentLayer(recenter: Boolean) {
        val userCoords = resolveUserCoordinates()
        val features = mutableListOf<SiagaGoogleMapView.MarkerItem>()
        val listRows = mutableListOf<Pair<SiagaGoogleMapView.MarkerItem, String?>>()
        var emptyHint = ""
        var listHeaderNote: String? = null

        when (activeLayer) {
            MapLayerMode.SEBARAN_AKTUAL -> {
                val mergedIncidents = buildMergedKejadianItems(userCoords)
                mergedIncidents.forEach { item ->
                    val feat = SiagaGoogleMapView.MarkerItem.Incident(item)
                    features.add(feat)
                    val timePart = item.report.waktuKejadian?.takeIf { it.isNotBlank() } ?: item.report.tanggal
                    listRows.add(feat to "${item.report.kategori} · $timePart")
                }

                latestGempa?.let { g ->
                    val gLat = g.latitude
                    val gLon = g.longitude
                    if (gLat != null && gLon != null &&
                        (searchQuery.isBlank() || g.wilayah.contains(searchQuery, ignoreCase = true))
                    ) {
                        val quakeFeat = SiagaGoogleMapView.MarkerItem.Quake(g, gLat, gLon)
                        features.add(quakeFeat)
                        listRows.add(quakeFeat to "${g.tanggal} ${g.jam} · ${g.potensi ?: "BMKG TEWS"}")
                    }
                }
                emptyHint = "Belum ada kejadian bencana berkoordinat dari server saat ini."
            }

            MapLayerMode.RIWAYAT -> {
                val combinedPool = buildCombinedRiwayatEntries(userCoords)
                val availableYears = buildList {
                    serverRiwayatResult?.let {
                        if (it.minTahunData in 1900..2100) add(it.minTahunData)
                        if (it.maxTahunData in 1900..2100) add(it.maxTahunData)
                    }
                    combinedPool.forEach { if (it.tahun in 1900..2100) add(it.tahun) }
                }
                val bounds = PetaRangeHelper.computeYearBoundsState(
                    years = availableYears,
                    previousStart = selectedStartYear,
                    previousEnd = selectedEndYear,
                )
                selectedStartYear = bounds.selectedStartYear
                selectedEndYear = bounds.selectedEndYear
                applyRiwayatRangeBounds(bounds)

                val prioritized = PetaRangeHelper.prioritizeHistoryByGps(
                    entries = combinedPool,
                    userLat = userCoords?.first,
                    userLon = userCoords?.second,
                    minYear = bounds.selectedStartYear,
                    maxYear = bounds.selectedEndYear,
                    searchQuery = searchQuery,
                )
                prioritized.forEach { entry ->
                    val feat = SiagaGoogleMapView.MarkerItem.History(
                        entry = entry,
                        isNearby = (entry.jarakKm ?: Double.MAX_VALUE) <= 50.0,
                    )
                    features.add(feat)
                    val distLabel = PetaRangeHelper.formatDistanceKm(entry.jarakKm)?.let {
                        activity.getString(R.string.peta_riwayat_distance_format, it)
                    }
                    val rowSub = listOfNotNull(distLabel, entry.sumber).joinToString(" · ")
                    listRows.add(feat to rowSub)
                }

                listHeaderNote = if (userCoords != null && prioritized.isNotEmpty()) {
                    activity.getString(R.string.peta_riwayat_nearby_header_format, prioritized.size)
                } else if (userCoords == null && prioritized.isNotEmpty()) {
                    "Aktifkan GPS (tombol fokus kanan atas) untuk mengurutkan riwayat terdekat dari lokasi Anda."
                } else {
                    null
                }
                emptyHint = if (combinedPool.isEmpty()) {
                    "Belum ada data riwayat bencana sekitar untuk ditampilkan."
                } else {
                    "Tidak ada riwayat pada rentang tahun ${bounds.selectedStartYear} - ${bounds.selectedEndYear}."
                }
            }

            MapLayerMode.TITIK_RAWAN -> {
                val verified = mergedRawan().filter { zone ->
                    zone.status == StatusTitikRawan.TERVERIFIKASI &&
                        matchesZoneSearch(zone)
                }.let { list ->
                    if (userCoords != null) {
                        list.map { z ->
                            z.copy(
                                jarakKm = z.jarakKm ?: BmkgRepository.haversineKm(
                                    userCoords.first,
                                    userCoords.second,
                                    z.lintang,
                                    z.bujur,
                                ),
                            )
                        }.sortedBy { it.jarakKm ?: Double.MAX_VALUE }
                    } else {
                        list
                    }
                }
                verified.forEach { zone ->
                    val feat = SiagaGoogleMapView.MarkerItem.HazardZone(zone)
                    features.add(feat)
                    val riskPart = if (zone.tingkatRisikoTersedia) zone.tingkatRisiko.label else null
                    val distPart = PetaRangeHelper.formatDistanceKm(zone.jarakKm)
                    val sub = listOfNotNull(riskPart, distPart, zone.sumberData).joinToString(" · ")
                    listRows.add(feat to sub)
                }
                emptyHint = "Belum ada data wilayah rawan terverifikasi."
            }

            MapLayerMode.KAJIAN_ADMIN -> {
                val staffPool = (staffRawan + serverRawan + sessionHandler.readLocalTitikRawan())
                    .distinctBy { "${it.id}_${it.namaLokasi}" }
                    .filter { it.status != StatusTitikRawan.TERVERIFIKASI && matchesZoneSearch(it) }
                staffPool.forEach { zone ->
                    val feat = SiagaGoogleMapView.MarkerItem.HazardZone(zone)
                    features.add(feat)
                    listRows.add(feat to "${zone.status.label} · ${zone.sumberData}")
                }
                emptyHint = "Tidak ada zona perlu kajian admin saat ini."
            }

            MapLayerMode.EVAKUASI -> {
                val evaks = mergedEvakuasi().filter { pt ->
                    searchQuery.isBlank() ||
                        pt.namaLokasi.contains(searchQuery, ignoreCase = true) ||
                        pt.alamat.contains(searchQuery, ignoreCase = true)
                }
                evaks.forEach { pt ->
                    val feat = SiagaGoogleMapView.MarkerItem.Evacuation(pt)
                    features.add(feat)
                    listRows.add(feat to pt.keterangan)
                }
                emptyHint = "Belum ada data titik evakuasi terverifikasi."
            }
        }

        featureByKey = features.associateBy { it.key }
        if (selectedFeatureKey != null && !featureByKey.containsKey(selectedFeatureKey)) {
            dismissSelectedPopup()
        }

        if (listRows.isEmpty()) {
            mapEmptyText.visibility = View.VISIBLE
            mapEmptyText.text = emptyHint
        } else if (listHeaderNote != null) {
            mapEmptyText.visibility = View.VISIBLE
            mapEmptyText.text = listHeaderNote
        } else {
            mapEmptyText.visibility = View.GONE
        }

        googleMapView.setMarkers(
            newItems = features,
            selectedMarkerKey = selectedFeatureKey,
            userCoords = userCoords,
            userTitle = activity.getString(R.string.map_focus_me),
        )
        if (recenter) {
            googleMapView.focusOnAllMarkersOrUser(animate = true)
        }
        renderListItems(listRows)
    }

    private fun buildMergedKejadianItems(userCoords: Pair<Double, Double>?): List<PetaKejadianItem> {
        val byReportId = LinkedHashMap<Long, PetaKejadianItem>()
        serverKejadian.forEach { item ->
            val lat = item.report.lintang
            val lon = item.report.bujur
            if (lat != null && lon != null) {
                val dist = item.jarakKm ?: userCoords?.let {
                    BmkgRepository.haversineKm(it.first, it.second, lat, lon)
                }
                byReportId[item.report.id] = item.copy(jarakKm = dist)
            }
        }
        reports.forEach { rep ->
            val lat = rep.lintang
            val lon = rep.bujur
            if (lat != null && lon != null && !byReportId.containsKey(rep.id)) {
                val dist = userCoords?.let { BmkgRepository.haversineKm(it.first, it.second, lat, lon) }
                byReportId[rep.id] = PetaKejadianItem(
                    report = rep,
                    ownerUserId = rep.idPengguna,
                    sumber = "Laporan Warga (LAPORMAS)",
                    jarakKm = dist,
                )
            }
        }
        val filtered = byReportId.values.filter { item ->
            searchQuery.isBlank() ||
                item.report.judul.contains(searchQuery, ignoreCase = true) ||
                item.report.lokasi.contains(searchQuery, ignoreCase = true) ||
                item.report.kategori.contains(searchQuery, ignoreCase = true)
        }
        return if (userCoords != null) {
            filtered.sortedWith(
                compareBy<PetaKejadianItem> { it.jarakKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.report.id },
            )
        } else {
            filtered.sortedByDescending { it.report.id }
        }
    }

    private fun buildCombinedRiwayatEntries(userCoords: Pair<Double, Double>?): List<PetaRiwayatEntry> {
        val combined = LinkedHashMap<String, PetaRiwayatEntry>()
        val seenReportIds = mutableSetOf<Long>()

        serverRiwayatResult?.items.orEmpty().forEach { entry ->
            combined[entry.id] = entry
            entry.reportId?.let { seenReportIds.add(it) }
        }

        reports.forEach { rep ->
            val lat = rep.lintang
            val lon = rep.bujur
            if (lat != null && lon != null && !seenReportIds.contains(rep.id)) {
                seenReportIds.add(rep.id)
                val year = extractYearFromLabel(rep.waktuKejadian ?: rep.tanggal)
                val idKey = "laporan_${rep.id}"
                combined[idKey] = buildRiwayatEntryFromReport(rep, lat, lon, year, idKey)
            }
        }

        if (userCoords != null) {
            nearbyLiveHistory.forEach { live ->
                val distKm = BmkgRepository.haversineKm(
                    userCoords.first,
                    userCoords.second,
                    live.latitude,
                    live.longitude,
                )
                if (distKm <= NEARBY_LIVE_HISTORY_RADIUS_KM) {
                    val key = "live_${live.id}"
                    if (!combined.containsKey(key)) {
                        val year = yearFromEpoch(live.epochMillis, live.waktuLabel)
                        combined[key] = buildRiwayatEntryFromLive(live, distKm, year, key)
                    }
                }
            }
        }

        return combined.values.toList()
    }

    private fun buildRiwayatEntryFromReport(
        rep: Laporan,
        lat: Double,
        lon: Double,
        year: Int,
        idKey: String,
    ): PetaRiwayatEntry {
        val dateText = rep.waktuKejadian?.takeIf { it.isNotBlank() } ?: rep.tanggal.ifBlank { year.toString() }
        val detail = DisasterDetailRecord(
            id = idKey,
            title = rep.judul,
            category = rep.kategori,
            dateLabel = dateText,
            year = year,
            scaleLabel = rep.status.label,
            locationLabel = rep.lokasi,
            latitude = lat,
            longitude = lon,
            photoCaption = "Sumber: Laporan Warga (LAPORMAS)",
            storyText = rep.deskripsi,
            whyProneText = "Laporan kejadian ${rep.kategori} di ${rep.lokasi} yang tercatat pada platform LAPORMAS.",
            affectedAreasText = rep.lokasi,
            evacuationSummaryText = "Ikuti arahan BPBD dan petugas lapangan setempat.",
            relatedHazardName = rep.lokasi,
            relatedHazardRisk = TingkatRisiko.SEDANG,
            relatedHazardDistanceKm = 0.0,
            relatedEvacPoint = TitikEvakuasi(
                id = rep.id,
                namaLokasi = "Posko Evakuasi Terdekat",
                alamat = rep.lokasi,
                lintang = lat + 0.008,
                bujur = lon + 0.008,
                keterangan = "Titik kumpul rujukan.",
                terverifikasi = true,
                isLocalOnly = true,
            ),
            sourceLabel = "Laporan Warga (LAPORMAS)",
            hasOfficialGovSource = true,
            newsLinks = listOf(LocationNewsLink(rep.judul, "LAPORMAS · $year", "https://www.bnpb.go.id/")),
        )
        return PetaRiwayatEntry(
            id = idKey,
            reportId = rep.id,
            judul = rep.judul,
            kategori = rep.kategori,
            lokasi = rep.lokasi,
            tanggalLabel = dateText,
            tahun = year,
            deskripsi = rep.deskripsi,
            latitude = lat,
            longitude = lon,
            sumber = "Laporan Warga (LAPORMAS)",
            jarakKm = null,
            epochMillis = rep.id,
            detailRecord = detail,
        )
    }

    private fun buildRiwayatEntryFromLive(
        live: RiwayatBencanaItem,
        distKm: Double,
        year: Int,
        idKey: String,
    ): PetaRiwayatEntry {
        val detail = DisasterDetailRecord(
            id = idKey,
            title = live.judul,
            category = live.kategori,
            dateLabel = live.waktuLabel,
            year = year,
            scaleLabel = live.tingkatKeparahan,
            locationLabel = live.lokasi,
            latitude = live.latitude,
            longitude = live.longitude,
            photoCaption = "Sumber: ${live.sumber}",
            storyText = live.deskripsi,
            whyProneText = "Kejadian terekam di sekitar lokasi pengguna oleh ${live.sumber}.",
            affectedAreasText = live.lokasi,
            evacuationSummaryText = "Periksa jalur evakuasi terdekat dan tetap waspada.",
            relatedHazardName = live.lokasi,
            relatedHazardRisk = TingkatRisiko.SEDANG,
            relatedHazardDistanceKm = distKm,
            relatedEvacPoint = TitikEvakuasi(
                id = live.id.hashCode().toLong(),
                namaLokasi = "Posko Evakuasi Terdekat",
                alamat = live.lokasi,
                lintang = live.latitude + 0.008,
                bujur = live.longitude + 0.008,
                keterangan = "Titik kumpul rujukan.",
                terverifikasi = true,
                isLocalOnly = true,
            ),
            sourceLabel = live.sumber,
            hasOfficialGovSource = true,
            newsLinks = listOf(LocationNewsLink(live.judul, "${live.sumber} · $year", "https://www.bmkg.go.id/")),
        )
        return PetaRiwayatEntry(
            id = idKey,
            reportId = null,
            judul = live.judul,
            kategori = live.kategori,
            lokasi = live.lokasi,
            tanggalLabel = live.waktuLabel,
            tahun = year,
            deskripsi = live.deskripsi,
            latitude = live.latitude,
            longitude = live.longitude,
            sumber = live.sumber,
            jarakKm = distKm,
            epochMillis = live.epochMillis,
            detailRecord = detail,
        )
    }

    private fun applyRiwayatRangeBounds(bounds: YearBoundsState) {
        if (!bounds.hasRange) {
            petaRiwayatRangeSliderGroup.visibility = View.GONE
            petaRiwayatSingleYearLabel.visibility = View.VISIBLE
            petaRiwayatSingleYearLabel.text = activity.getString(
                R.string.peta_riwayat_single_year_format,
                bounds.minAvailableYear,
            )
            petaRiwayatRangeTitle.setText(R.string.peta_riwayat_range_title)
            petaRiwayatRangeBoundsLabel.text = bounds.minAvailableYear.toString()
            return
        }

        petaRiwayatSingleYearLabel.visibility = View.GONE
        petaRiwayatRangeSliderGroup.visibility = View.VISIBLE
        petaRiwayatRangeBoundsLabel.text = "${bounds.minAvailableYear} - ${bounds.maxAvailableYear}"
        petaRiwayatYearMinLabel.text = "Mulai: ${bounds.minAvailableYear}"
        petaRiwayatYearMaxLabel.text = "Akhir: ${bounds.maxAvailableYear}"
        updateRangeTitleText()

        isUpdatingRangeSlider = true
        try {
            val newMin = bounds.minAvailableYear.toFloat()
            val newMax = bounds.maxAvailableYear.toFloat()
            if (newMin < petaRiwayatRangeSlider.valueFrom) {
                petaRiwayatRangeSlider.valueFrom = newMin
            }
            if (newMax > petaRiwayatRangeSlider.valueTo) {
                petaRiwayatRangeSlider.valueTo = newMax
            }
            petaRiwayatRangeSlider.stepSize = 1f
            petaRiwayatRangeSlider.setValues(
                bounds.selectedStartYear.toFloat(),
                bounds.selectedEndYear.toFloat(),
            )
            petaRiwayatRangeSlider.valueFrom = newMin
            petaRiwayatRangeSlider.valueTo = newMax
        } catch (_: IllegalStateException) {
            petaRiwayatRangeSliderGroup.visibility = View.GONE
        } finally {
            isUpdatingRangeSlider = false
        }
    }

    private fun updateRangeTitleText() {
        val start = selectedStartYear ?: 2026
        val end = selectedEndYear ?: 2026
        petaRiwayatRangeTitle.text = "Rentang Tahun: $start - $end"
    }

    private fun dismissSelectedPopup() {
        selectedFeatureKey = null
        googleMapView.setSelectedKey(null)
        if (selectedPinCard.visibility == View.VISIBLE) {
            selectedPinCard.visibility = View.GONE
        }
    }

    private fun selectFeatureByKey(key: String, focusCamera: Boolean) {
        val feat = featureByKey[key] ?: return
        selectedFeatureKey = key
        googleMapView.setSelectedKey(key)
        if (focusCamera) {
            googleMapView.focusOnCoordinate(feat.latitude, feat.longitude, zoom = 320f, animate = true)
        }
        showFeaturePopup(feat)
    }

    private fun showFeaturePopup(feat: SiagaGoogleMapView.MarkerItem) {
        val wasVisible = selectedPinCard.visibility == View.VISIBLE
        selectedPinCard.visibility = View.VISIBLE
        if (!wasVisible) {
            SiagaMotion.springSlideUp(selectedPinCard)
        }

        petaSheetIncidentGroup.visibility = View.GONE
        petaSheetRiwayatDetailGroup.visibility = View.GONE
        petaSheetRawanGroup.visibility = View.GONE
        petaSheetRiwayatGroup.visibility = View.GONE

        when (feat) {
            is SiagaGoogleMapView.MarkerItem.Incident -> showIncidentPopup(feat.item)
            is SiagaGoogleMapView.MarkerItem.Quake -> showQuakePopup(feat.gempa, feat.latitude, feat.longitude)
            is SiagaGoogleMapView.MarkerItem.History -> showHistoryPopup(feat.entry)
            is SiagaGoogleMapView.MarkerItem.HazardZone -> showHazardZonePopup(feat.zone)
            is SiagaGoogleMapView.MarkerItem.Evacuation -> showEvacuationPopup(feat.point)
        }
    }

    private fun showIncidentPopup(item: PetaKejadianItem) {
        val report = item.report
        petaSheetIncidentGroup.visibility = View.VISIBLE
        petaSheetCategoryIcon.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(report.kategori))
        petaSheetIncidentTitle.text = report.judul
        petaSheetIncidentMeta.text = report.lokasi
        val dateStr = report.waktuKejadian?.takeIf { it.isNotBlank() } ?: report.tanggal
        val distSuffix = PetaRangeHelper.formatDistanceKm(item.jarakKm)?.let { " · $it" }.orEmpty()
        petaSheetIncidentDateTime.text = if (dateStr.isNotBlank()) "$dateStr$distSuffix" else distSuffix.removePrefix(" · ")
        petaSheetIncidentDateTime.visibility = if (petaSheetIncidentDateTime.text.isNullOrBlank()) View.GONE else View.VISIBLE

        petaSheetCategoryLabel.text = report.kategori
        LaporanAdapter.bindStatusBadge(
            context = activity,
            badge = petaSheetStatusText,
            status = report.status,
            pillContainer = petaSheetStatusPill,
            statusIcon = petaSheetStatusIcon,
        )
        petaSheetIncidentSource.text = activity.getString(R.string.peta_source_label_format, item.sumber)
        btnPetaSeeDetail.setOnClickListener {
            onOpenReportDetail(report)
        }
    }

    private fun showQuakePopup(gempa: GempaInfo, lat: Double, lon: Double) {
        petaSheetIncidentGroup.visibility = View.VISIBLE
        petaSheetCategoryIcon.setImageResource(R.drawable.ic_jenis_gempa)
        petaSheetIncidentTitle.text = "Gempa M ${gempa.magnitudeText} (BMKG)"
        petaSheetIncidentMeta.text = gempa.wilayah
        petaSheetIncidentDateTime.visibility = View.VISIBLE
        petaSheetIncidentDateTime.text = "${gempa.tanggal} · ${gempa.jam} · Kedalaman ${gempa.kedalaman}"
        petaSheetCategoryLabel.text = activity.getString(R.string.home_cat_gempa)

        petaSheetStatusText.text = if (gempa.hasTsunamiPotential()) "Siaga Tsunami" else "Informasi Gempa"
        petaSheetStatusText.setTextColor(ContextCompat.getColor(activity, R.color.lapormas_detail_advice_title))
        petaSheetStatusIcon.setImageResource(R.drawable.ic_info_circle)
        val pillBg = ContextCompat.getDrawable(activity, R.drawable.bg_lapormas_badge_status)?.mutate()
        if (pillBg is GradientDrawable) {
            pillBg.setColor(ContextCompat.getColor(activity, R.color.lapormas_detail_advice_bg))
            petaSheetStatusPill.background = pillBg
        }

        petaSheetIncidentSource.text = activity.getString(R.string.peta_source_label_format, "BMKG TEWS")
        btnPetaSeeDetail.setOnClickListener {
            val warning = PeringatanDini(
                id = "gempa_${gempa.dateTimeIso.ifBlank { gempa.jam }}",
                jenisBahaya = "Gempa Bumi M ${gempa.magnitudeText}",
                wilayahSasaran = gempa.wilayah,
                tingkat = if (gempa.hasTsunamiPotential() || (gempa.magnitude ?: 0.0) >= 5.5) {
                    TingkatPeringatan.SIAGA
                } else {
                    TingkatPeringatan.INFO
                },
                pesan = buildString {
                    append("${gempa.potensi ?: "Tidak berpotensi tsunami."}\n")
                    append("Kedalaman: ${gempa.kedalaman} (${gempa.lintang}, ${gempa.bujur}).")
                    gempa.dirasakan?.takeIf { it.isNotBlank() }?.let { append("\nDirasakan: $it") }
                },
                saranKewaspadaan = "Jauhi bangunan retak, lindungi kepala saat guncangan, dan ikuti informasi resmi BMKG.",
                masaBerlaku = "${gempa.tanggal} ${gempa.jam}",
                sumber = "BMKG TEWS",
                isOtomatis = true,
            )
            val intent = Intent(activity, DetailPeringatanActivity::class.java).apply {
                putExtra(DetailPeringatanActivity.EXTRA_WARNING, warning)
                putExtra(DetailPeringatanActivity.EXTRA_LAT, lat)
                putExtra(DetailPeringatanActivity.EXTRA_LON, lon)
            }
            activity.startActivity(intent)
        }
    }

    private fun showHistoryPopup(entry: PetaRiwayatEntry) {
        petaSheetRiwayatDetailGroup.visibility = View.VISIBLE
        petaSheetRiwayatCatIcon.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(entry.kategori))
        petaSheetRiwayatTitle.text = entry.judul
        petaSheetRiwayatMeta.text = "${entry.lokasi} · ${entry.tanggalLabel}"
        petaSheetRiwayatCategoryText.text = entry.kategori
        petaSheetRiwayatYearBadge.text = entry.tahun.toString()

        val distFormatted = PetaRangeHelper.formatDistanceKm(entry.jarakKm)
        if (distFormatted != null) {
            petaSheetRiwayatDistancePill.visibility = View.VISIBLE
            petaSheetRiwayatDistanceText.text = distFormatted
        } else {
            petaSheetRiwayatDistancePill.visibility = View.GONE
        }

        petaSheetRiwayatDescription.text = entry.deskripsi.ifBlank {
            "Catatan kejadian ${entry.kategori} di ${entry.lokasi}."
        }
        petaSheetRiwayatSource.text = activity.getString(R.string.peta_source_label_format, entry.sumber)

        btnPetaRiwayatDetailOpen.setOnClickListener { view ->
            val rec = entry.detailRecord ?: return@setOnClickListener
            val archivePool = serverRiwayatResult?.items.orEmpty().mapNotNull { it.detailRecord }
            openDetailBencana(rec, archivePool.ifEmpty { listOf(rec) }, view)
        }
    }

    private fun showHazardZonePopup(zone: TitikRawan) {
        petaSheetRawanGroup.visibility = View.VISIBLE
        selectedPinTitle.text = zone.namaLokasi
        petaRawanSubtitle.text = zone.alasanKeputusan?.takeIf { it.isNotBlank() }
            ?: "Ancaman: ${zone.jenisAncaman}"
        petaRawanCatIcon.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(zone.jenisAncaman))
        petaRawanCatText.text = zone.jenisAncaman

        if (zone.tingkatRisikoTersedia) {
            petaRawanRiskPill.visibility = View.VISIBLE
            val (bgRes, fgRes, riskLabelRes, riskIconRes) = when (zone.tingkatRisiko) {
                TingkatRisiko.TINGGI -> RiskBadgeStyle(
                    R.color.lapormas_detail_rejected_bg,
                    R.color.lapormas_detail_rejected_fg,
                    R.string.peta_risk_high,
                    R.drawable.ic_error_circle_filled_red,
                )
                TingkatRisiko.SEDANG -> RiskBadgeStyle(
                    R.color.lapormas_warning_pill_bg_aa,
                    R.color.lapormas_warning_pill_fg_aa,
                    R.string.peta_risk_medium,
                    R.drawable.ic_alert_triangle,
                )
                TingkatRisiko.RENDAH -> RiskBadgeStyle(
                    R.color.lapormas_badge_done_bg,
                    R.color.lapormas_verified_pill_fg_aa,
                    R.string.peta_risk_low,
                    R.drawable.ic_check_circle_green,
                )
            }
            petaRawanRiskText.setText(riskLabelRes)
            petaRawanRiskText.setTextColor(ContextCompat.getColor(activity, fgRes))
            petaRawanRiskIcon.setImageResource(riskIconRes)
            if (zone.tingkatRisiko == TingkatRisiko.SEDANG) {
                petaRawanRiskIcon.setColorFilter(ContextCompat.getColor(activity, fgRes))
            } else {
                petaRawanRiskIcon.clearColorFilter()
            }
            val bg = ContextCompat.getDrawable(activity, R.drawable.bg_lapormas_badge_status)?.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(ContextCompat.getColor(activity, bgRes))
                petaRawanRiskPill.background = bg
            }
        } else {
            petaRawanRiskPill.visibility = View.GONE
        }

        val distLine = PetaRangeHelper.formatDistanceKm(zone.jarakKm)?.let {
            "\nJarak: ${activity.getString(R.string.peta_riwayat_distance_format, it)}"
        }.orEmpty()
        selectedPinSummary.text =
            "Sumber: ${zone.sumberData}\nTerakhir ditinjau: ${zone.tanggalTinjauan}$distLine"

        btnPetaRawanDetail.setText(R.string.peta_btn_see_detail)
        btnPetaRawanDetail.setOnClickListener { openDetailTitikRawan(zone) }
        btnPetaSeeHistory.visibility = View.VISIBLE
        btnPetaSeeHistory.setOnClickListener { openRiwayatLokasi(zone) }
        btnPetaNearestEvac.visibility = View.VISIBLE
        btnPetaNearestEvac.setOnClickListener {
            onOpenNearestEvacuation?.invoke(zone.lintang, zone.bujur)
        }
        btnOpenPinMaps.setOnClickListener {
            openExternalMaps(zone.lintang, zone.bujur, zone.namaLokasi)
        }
        btnPinVerifyRawan.visibility = if (isStaffRole()) View.VISIBLE else View.GONE
        btnPinVerifyRawan.setOnClickListener {
            openManageHazardDialog(existing = zone)
        }
    }

    private fun showEvacuationPopup(point: TitikEvakuasi) {
        petaSheetRawanGroup.visibility = View.VISIBLE
        selectedPinTitle.text = point.namaLokasi
        petaRawanSubtitle.text = point.alamat
        petaRawanCatIcon.setImageResource(R.drawable.ic_evacuation)
        petaRawanCatText.text = "Evakuasi"
        petaRawanRiskPill.visibility = View.VISIBLE
        petaRawanRiskText.text = if (point.terverifikasi) "Terverifikasi" else "Usulan"
        petaRawanRiskText.setTextColor(ContextCompat.getColor(activity, R.color.lapormas_detail_advice_title))
        petaRawanRiskIcon.setImageResource(R.drawable.ic_info_circle)
        petaRawanRiskIcon.clearColorFilter()
        selectedPinSummary.text = buildString {
            append(point.keterangan)
            point.kapasitas?.takeIf { it.isNotBlank() }?.let { append("\nKapasitas: $it") }
        }
        btnPetaRawanDetail.setText(R.string.peta_btn_see_detail)
        btnPetaRawanDetail.setOnClickListener {
            val intent = Intent(activity, DetailEvakuasiActivity::class.java).apply {
                putExtra(DetailEvakuasiActivity.EXTRA_EVAC_POINT, point)
                putExtra(DetailEvakuasiActivity.EXTRA_HAZARD_ZONES, ArrayList(currentVerifiedHazards()))
            }
            activity.startActivity(intent)
        }
        btnPetaSeeHistory.visibility = View.GONE
        btnPetaNearestEvac.visibility = View.GONE
        btnOpenPinMaps.setOnClickListener {
            openExternalMaps(point.lintang, point.bujur, point.namaLokasi)
        }
        btnPinVerifyRawan.visibility = if (isStaffRole()) View.VISIBLE else View.GONE
        btnPinVerifyRawan.text = "Ubah Titik Evakuasi"
        btnPinVerifyRawan.setOnClickListener {
            openManageEvacuationDialog(existing = point)
        }
    }

    private fun renderListItems(rows: List<Pair<SiagaGoogleMapView.MarkerItem, String?>>) {
        (mapItemsListContainer.parent as? android.view.ViewGroup)?.let {
            SiagaMotion.beginSmoothReflow(it)
        }
        mapItemsListContainer.removeAllViews()
        val density = activity.resources.displayMetrics.density
        for ((feat, footer) in rows) {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = ContextCompat.getDrawable(activity, R.drawable.bg_siaga_status_card)
                val pad = (12 * density).roundToInt()
                setPadding(pad, pad, pad, pad)
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = (8 * density).roundToInt()
                }
                setOnClickListener {
                    selectFeatureByKey(feat.key, focusCamera = true)
                }
            }

            val title = TextView(activity).apply {
                text = feat.title
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColor(activity, R.color.siaga_ink_primary))
            }
            val summary = TextView(activity).apply {
                text = feat.summary
                textSize = 13f
                setTextColor(ContextCompat.getColor(activity, R.color.siaga_ink_secondary))
                setPadding(0, (2 * density).roundToInt(), 0, 0)
            }
            card.addView(title)
            card.addView(summary)

            footer?.takeIf { it.isNotBlank() }?.let { note ->
                val footView = TextView(activity).apply {
                    text = note
                    textSize = 12f
                    setTextColor(ContextCompat.getColor(activity, R.color.siaga_ink_muted))
                    setPadding(0, (2 * density).roundToInt(), 0, 0)
                }
                card.addView(footView)
            }

            mapItemsListContainer.addView(card)
        }
        SiagaMotion.staggerRevealChildren(mapItemsListContainer)
    }

    private fun openDetailBencana(
        rec: DisasterDetailRecord,
        pool: List<DisasterDetailRecord>,
        sharedView: View? = null,
    ) {
        val intent = Intent(activity, DetailBencanaActivity::class.java).apply {
            putExtra(DetailBencanaActivity.EXTRA_RECORD, rec)
            putExtra(DetailBencanaActivity.EXTRA_ARCHIVE, ArrayList(pool))
        }
        SiagaMotion.launchWithSharedElement(activity, intent, sharedView, "transition_disaster_title")
    }

    private fun openDetailTitikRawan(zone: TitikRawan) {
        val intent = Intent(activity, DetailTitikRawanActivity::class.java).apply {
            putExtra(DetailTitikRawanActivity.EXTRA_HAZARD_ZONE, zone)
            putExtra(DetailTitikRawanActivity.EXTRA_EVAC_POINTS, ArrayList(currentEvakuasiPoints()))
            putExtra(DetailTitikRawanActivity.EXTRA_LIVE_HISTORY, ArrayList(nearbyLiveHistory))
        }
        activity.startActivity(intent)
    }

    private fun openRiwayatLokasi(zone: TitikRawan) {
        val intent = Intent(activity, RiwayatLokasiActivity::class.java).apply {
            putExtra(RiwayatLokasiActivity.EXTRA_HAZARD_ZONE, zone)
            putExtra(
                RiwayatLokasiActivity.EXTRA_HISTORY_BUNDLE,
                LocationHistoryCatalog.buildForZone(zone, nearbyLiveHistory),
            )
        }
        activity.startActivity(intent)
    }

    fun openExternalMaps(lat: Double, lon: Double, label: String) {
        val encoded = Uri.encode(label)
        val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon($encoded)")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        if (intent.resolveActivity(activity.packageManager) != null) {
            activity.startActivity(intent)
        } else {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
            activity.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }

    private fun mergedRawan(): List<TitikRawan> {
        val local = sessionHandler.readLocalTitikRawan()
        return (serverRawan + staffRawan + local).distinctBy { "${it.id}_${it.namaLokasi}" }
    }

    private fun mergedEvakuasi(): List<TitikEvakuasi> =
        (serverEvakuasi + sessionHandler.readLocalEvakuasi()).distinctBy { "${it.id}_${it.namaLokasi}" }

    private fun matchesZoneSearch(zone: TitikRawan): Boolean =
        searchQuery.isBlank() ||
            zone.namaLokasi.contains(searchQuery, ignoreCase = true) ||
            zone.jenisAncaman.contains(searchQuery, ignoreCase = true)

    private fun resolveUserCoordinates(): Pair<Double, Double>? {
        currentCoordinatesProvider()?.let { return it }
        latestGps?.let { return it.latitude to it.longitude }
        val uLat = userLokasi?.latitude
        val uLon = userLokasi?.longitude
        if (uLat != null && uLon != null) return uLat to uLon
        val saved = sessionHandler.readBmkgLokasi()
        if (saved.latitude != null && saved.longitude != null &&
            saved.source != LocationSource.DEFAULT
        ) {
            return saved.latitude to saved.longitude
        }
        return null
    }

    private fun extractYearFromLabel(raw: String?): Int {
        if (raw.isNullOrBlank()) return 2026
        val match = Regex("\\b(19\\d{2}|20\\d{2}|2100)\\b").find(raw)
        return match?.value?.toIntOrNull() ?: 2026
    }

    private fun yearFromEpoch(epochMillis: Long, label: String): Int {
        if (epochMillis > 0L) {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
            val yr = cal.get(Calendar.YEAR)
            if (yr in 1900..2100) return yr
        }
        return extractYearFromLabel(label)
    }

    private fun openManageHazardDialog(existing: TitikRawan?) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_kelola_rawan, null)
        val nameInput = view.findViewById<EditText>(R.id.inputRawanName)
        val threatInput = view.findViewById<EditText>(R.id.inputRawanThreat)
        val riskSpinner = view.findViewById<Spinner>(R.id.spinnerRawanRisk)
        val statusSpinner = view.findViewById<Spinner>(R.id.spinnerRawanStatus)
        val latInput = view.findViewById<EditText>(R.id.inputRawanLat)
        val lonInput = view.findViewById<EditText>(R.id.inputRawanLon)
        val btnGps = view.findViewById<MaterialButton>(R.id.btnRawanUseGps)
        val sourceInput = view.findViewById<EditText>(R.id.inputRawanSource)
        val reasonInput = view.findViewById<EditText>(R.id.inputRawanReason)
        val errView = view.findViewById<TextView>(R.id.rawanFormError)

        val risks = TingkatRisiko.entries.toList()
        riskSpinner.adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_item, risks.map { it.label })
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        val statuses = StatusTitikRawan.entries.toList()
        statusSpinner.adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_item, statuses.map { it.label })
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        if (existing != null) {
            nameInput.setText(existing.namaLokasi)
            threatInput.setText(existing.jenisAncaman)
            riskSpinner.setSelection(risks.indexOf(existing.tingkatRisiko).coerceAtLeast(0))
            statusSpinner.setSelection(statuses.indexOf(existing.status).coerceAtLeast(0))
            latInput.setText(existing.lintang.toString())
            lonInput.setText(existing.bujur.toString())
            sourceInput.setText(existing.sumberData)
            reasonInput.setText(existing.alasanKeputusan.orEmpty())
        } else {
            resolveUserCoordinates()?.let { (lat, lon) ->
                latInput.setText(String.format(Locale.US, "%.5f", lat))
                lonInput.setText(String.format(Locale.US, "%.5f", lon))
            }
        }

        btnGps.setOnClickListener {
            val coords = resolveUserCoordinates()
            if (coords != null) {
                latInput.setText(String.format(Locale.US, "%.5f", coords.first))
                lonInput.setText(String.format(Locale.US, "%.5f", coords.second))
            } else {
                errView.visibility = View.VISIBLE
                errView.setText(R.string.gps_fill_report_unavailable)
            }
        }

        val dialog = AlertDialog.Builder(activity)
            .setTitle(if (existing == null) R.string.map_btn_add_rawan else R.string.map_btn_verify_rawan)
            .setView(view)
            .setNegativeButton(R.string.form_btn_cancel, null)
            .setPositiveButton("Simpan", null)
            .create()

        dialog.setOnShowListener {
            val saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            saveBtn.setOnClickListener {
                val name = nameInput.text.toString().trim()
                val threat = threatInput.text.toString().trim()
                val lat = latInput.text.toString().trim().toDoubleOrNull()
                val lon = lonInput.text.toString().trim().toDoubleOrNull()
                val source = sourceInput.text.toString().trim()
                val status = statuses[statusSpinner.selectedItemPosition]
                val reason = reasonInput.text.toString().trim()

                if (name.isEmpty() || threat.isEmpty() || lat == null || lon == null) {
                    errView.visibility = View.VISIBLE
                    errView.text = "Nama lokasi, ancaman, lintang, dan bujur wajib diisi valid."
                    return@setOnClickListener
                }
                if (status != StatusTitikRawan.PERLU_KAJIAN && reason.length < 5) {
                    errView.visibility = View.VISIBLE
                    errView.text = "Alasan peninjauan wajib diisi minimal 5 karakter saat menetapkan atau menolak zona."
                    return@setOnClickListener
                }
                errView.visibility = View.GONE
                saveBtn.isEnabled = false

                val today = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
                val draft = TitikRawan(
                    id = existing?.id ?: System.currentTimeMillis(),
                    namaLokasi = name,
                    jenisAncaman = threat,
                    tingkatRisiko = risks[riskSpinner.selectedItemPosition],
                    lintang = lat,
                    bujur = lon,
                    sumberData = source.ifBlank { "Kajian Lapangan Admin" },
                    tanggalTinjauan = today,
                    status = status,
                    alasanKeputusan = reason.ifBlank { null },
                    isLocalOnly = existing?.isLocalOnly ?: false,
                )

                scope.launch {
                    val res = if (existing == null || existing.isLocalOnly) {
                        repository.saveTitikRawan(draft)
                    } else {
                        repository.updateTitikRawan(draft)
                    }
                    saveBtn.isEnabled = true

                    when (res) {
                        is ApiResult.Success -> {
                            dialog.dismiss()
                            refreshAllPetaData(forceRefresh = true)
                        }
                        is ApiResult.Failure -> {
                            if (res.isEndpointMissing) {
                                val local = draft.copy(isLocalOnly = true)
                                val next = sessionHandler.readLocalTitikRawan()
                                    .filterNot { it.id == local.id } + local
                                sessionHandler.saveLocalTitikRawan(next)
                                dialog.dismiss()
                                renderCurrentLayer(recenter = true)
                            } else {
                                errView.visibility = View.VISIBLE
                                errView.text = res.message
                            }
                        }
                        else -> {
                            errView.visibility = View.VISIBLE
                            errView.text = "Gagal menyimpan data titik rawan."
                        }
                    }
                }
            }
        }
        SiagaMotion.showDialogAsymmetric(dialog)
    }

    private fun openManageEvacuationDialog(existing: TitikEvakuasi?) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_kelola_evakuasi, null)
        val nameInput = view.findViewById<EditText>(R.id.inputEvakName)
        val addrInput = view.findViewById<EditText>(R.id.inputEvakAddress)
        val latInput = view.findViewById<EditText>(R.id.inputEvakLat)
        val lonInput = view.findViewById<EditText>(R.id.inputEvakLon)
        val btnGps = view.findViewById<MaterialButton>(R.id.btnEvakUseGps)
        val capInput = view.findViewById<EditText>(R.id.inputEvakCapacity)
        val noteInput = view.findViewById<EditText>(R.id.inputEvakNote)
        val checkVerified = view.findViewById<CheckBox>(R.id.checkEvakVerified)
        val errView = view.findViewById<TextView>(R.id.evakFormError)

        if (existing != null) {
            nameInput.setText(existing.namaLokasi)
            addrInput.setText(existing.alamat)
            latInput.setText(existing.lintang.toString())
            lonInput.setText(existing.bujur.toString())
            capInput.setText(existing.kapasitas.orEmpty())
            noteInput.setText(existing.keterangan)
            checkVerified.isChecked = existing.terverifikasi
        } else {
            resolveUserCoordinates()?.let { (lat, lon) ->
                latInput.setText(String.format(Locale.US, "%.5f", lat))
                lonInput.setText(String.format(Locale.US, "%.5f", lon))
            }
        }

        btnGps.setOnClickListener {
            val coords = resolveUserCoordinates()
            if (coords != null) {
                latInput.setText(String.format(Locale.US, "%.5f", coords.first))
                lonInput.setText(String.format(Locale.US, "%.5f", coords.second))
            } else {
                errView.visibility = View.VISIBLE
                errView.setText(R.string.gps_fill_report_unavailable)
            }
        }

        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.map_btn_add_evakuasi)
            .setView(view)
            .setNegativeButton(R.string.form_btn_cancel, null)
            .setPositiveButton("Simpan", null)
            .create()

        dialog.setOnShowListener {
            val saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            saveBtn.setOnClickListener {
                val name = nameInput.text.toString().trim()
                val addr = addrInput.text.toString().trim()
                val lat = latInput.text.toString().trim().toDoubleOrNull()
                val lon = lonInput.text.toString().trim().toDoubleOrNull()
                val cap = capInput.text.toString().trim().takeIf { it.isNotEmpty() }
                val note = noteInput.text.toString().trim()

                if (name.isEmpty() || addr.isEmpty() || lat == null || lon == null) {
                    errView.visibility = View.VISIBLE
                    errView.text = "Nama lokasi, alamat, lintang, dan bujur wajib diisi valid."
                    return@setOnClickListener
                }
                errView.visibility = View.GONE
                saveBtn.isEnabled = false

                val draft = TitikEvakuasi(
                    id = existing?.id ?: System.currentTimeMillis(),
                    namaLokasi = name,
                    alamat = addr,
                    lintang = lat,
                    bujur = lon,
                    keterangan = note.ifBlank { "Posko evakuasi resmi." },
                    kapasitas = cap,
                    terverifikasi = checkVerified.isChecked,
                    isLocalOnly = existing?.isLocalOnly ?: false,
                )

                scope.launch {
                    val res = if (existing == null || existing.isLocalOnly) {
                        repository.saveEvakuasi(draft)
                    } else {
                        repository.updateEvakuasi(draft)
                    }
                    saveBtn.isEnabled = true

                    when (res) {
                        is ApiResult.Success -> {
                            dialog.dismiss()
                            refreshAllPetaData(forceRefresh = true)
                        }
                        is ApiResult.Failure -> {
                            if (res.isEndpointMissing) {
                                val local = draft.copy(isLocalOnly = true)
                                val next = sessionHandler.readLocalEvakuasi()
                                    .filterNot { it.id == local.id } + local
                                sessionHandler.saveLocalEvakuasi(next)
                                dialog.dismiss()
                                renderCurrentLayer(recenter = true)
                            } else {
                                errView.visibility = View.VISIBLE
                                errView.text = res.message
                            }
                        }
                        else -> {
                            errView.visibility = View.VISIBLE
                            errView.text = "Gagal menyimpan data evakuasi."
                        }
                    }
                }
            }
        }
        SiagaMotion.showDialogAsymmetric(dialog)
    }

    private data class RiskBadgeStyle(
        val bg: Int,
        val fg: Int,
        val label: Int,
        val icon: Int,
    )

    companion object {
        private const val REFRESH_THROTTLE_MS = 60_000L
        private const val NEARBY_LIVE_HISTORY_RADIUS_KM = 150.0
    }
}
