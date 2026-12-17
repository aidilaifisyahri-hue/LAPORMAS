package com.example.siaga.activities

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.siaga.R
import com.example.siaga.adapters.LaporanAdapter
import com.example.siaga.helpers.BmkgDialogHelper
import com.example.siaga.helpers.LocationHistoryCatalog
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.RiwayatBencanaItem
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.services.BmkgRepository
import com.example.siaga.views.SiagaDisasterMapView
import com.example.siaga.views.SiagaMapPin
import java.util.Locale

/**
 * 1:1 Titik Rawan Terdekat screen showing current location chip with change button,
 * Daftar | Peta segmented toggle, distance-sorted nearby hazard zone cards with risk
 * pill, latest incident count, nearest evacuation point, and click-through to DetailTitikRawanActivity.
 */
class TitikRawanTerdekatActivity : AppCompatActivity() {

    private lateinit var sessionHandler: SessionHandler
    private lateinit var bmkgRepository: BmkgRepository

    private lateinit var rootView: View
    private lateinit var topBar: View
    private lateinit var btnBack: ImageButton
    private lateinit var locationText: TextView
    private lateinit var btnChangeLoc: View
    private lateinit var radiusCaption: TextView

    private lateinit var tabList: View
    private lateinit var iconTabList: ImageView
    private lateinit var textTabList: TextView
    private lateinit var tabMap: View
    private lateinit var iconTabMap: ImageView
    private lateinit var textTabMap: TextView

    private lateinit var listScroll: View
    private lateinit var cardsContainer: LinearLayout
    private lateinit var mapContainer: View
    private lateinit var mapView: SiagaDisasterMapView
    private lateinit var mapFooter: View
    private lateinit var mapSelectedInfo: TextView

    private lateinit var currentLokasi: ResolvedLokasi
    private var anchorLat: Double = 1.4754
    private var anchorLon: Double = 102.1147
    private var rawZonesPool: List<TitikRawan> = emptyList()
    private var evacPool: List<TitikEvakuasi> = emptyList()
    private var liveHistoryPool: List<RiwayatBencanaItem> = emptyList()
    private var sortedZones: List<Pair<TitikRawan, Double>> = emptyList()
    private var selectedZoneOnMap: TitikRawan? = null
    private var isListMode: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_titik_rawan_terdekat)

        sessionHandler = SessionHandler(this)
        bmkgRepository = BmkgRepository(weatherDiskCache = sessionHandler)
        currentLokasi = sessionHandler.readBmkgLokasi()

        anchorLat = intent.getDoubleExtra(EXTRA_USER_LAT, currentLokasi.latitude ?: 1.4754)
        anchorLon = intent.getDoubleExtra(EXTRA_USER_LON, currentLokasi.longitude ?: 102.1147)

        val passedZones = readHazardExtras()
        rawZonesPool = if (passedZones.isNotEmpty()) {
            passedZones
        } else {
            LocationHistoryCatalog.defaultNearbyRawanCatalog(anchorLat, anchorLon)
        }
        val passedEvac = readEvacExtras()
        evacPool = if (passedEvac.isNotEmpty()) {
            passedEvac
        } else {
            defaultEvacPool(anchorLat, anchorLon)
        }
        liveHistoryPool = readLiveHistoryExtras()

        bindViews()
        applyWindowInsets()
        setupListeners()
        renderLocationBanner()
        refreshSortedData()
        applyMode(listMode = true)
    }

    private fun bindViews() {
        rootView = findViewById(R.id.rawanTerdekatRoot)
        topBar = findViewById(R.id.rawanTerdekatTopBar)
        btnBack = findViewById(R.id.btnRawanTerdekatBack)
        locationText = findViewById(R.id.rawanTerdekatLocationText)
        btnChangeLoc = findViewById(R.id.btnRawanTerdekatChangeLoc)
        radiusCaption = findViewById(R.id.rawanTerdekatRadiusCaption)

        tabList = findViewById(R.id.tabRawanList)
        iconTabList = findViewById(R.id.iconRawanTabList)
        textTabList = findViewById(R.id.textRawanTabList)
        tabMap = findViewById(R.id.tabRawanMap)
        iconTabMap = findViewById(R.id.iconRawanTabMap)
        textTabMap = findViewById(R.id.textRawanTabMap)

        listScroll = findViewById(R.id.rawanTerdekatListScroll)
        cardsContainer = findViewById(R.id.rawanTerdekatCardsContainer)
        mapContainer = findViewById(R.id.rawanTerdekatMapContainer)
        mapView = findViewById(R.id.rawanTerdekatMapView)
        mapFooter = findViewById(R.id.rawanTerdekatMapFooter)
        mapSelectedInfo = findViewById(R.id.rawanTerdekatMapSelectedInfo)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.updatePadding(top = bars.top)
            listScroll.updatePadding(bottom = bars.bottom)
            mapFooter.updatePadding(bottom = bars.bottom + (12 * resources.displayMetrics.density).toInt())
            insets
        }
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { finish() }
        tabList.setOnClickListener { applyMode(listMode = true) }
        tabMap.setOnClickListener { applyMode(listMode = false) }
        mapFooter.setOnClickListener {
            selectedZoneOnMap?.let { openDetailTitikRawan(it) }
        }
        btnChangeLoc.setOnClickListener {
            BmkgDialogHelper.showRegionPickerDialog(
                activity = this,
                scope = lifecycleScope,
                repository = bmkgRepository,
                currentLokasi = currentLokasi,
                fallbackLat = anchorLat,
                fallbackLon = anchorLon,
                onApplied = { picked ->
                    currentLokasi = picked
                    sessionHandler.saveBmkgLokasi(picked)
                    picked.latitude?.let { anchorLat = it }
                    picked.longitude?.let { anchorLon = it }
                    renderLocationBanner()
                    refreshSortedData()
                },
            )
        }
    }

    private fun renderLocationBanner() {
        val kec = currentLokasi.kecamatan.trim()
        val displayArea = when {
            kec.isNotBlank() && kec.startsWith("Kec", ignoreCase = true) -> kec
            kec.isNotBlank() -> "Kec. $kec"
            currentLokasi.desa.isNotBlank() -> currentLokasi.desa
            else -> currentLokasi.adm4
        }
        val prefix = getString(R.string.rawan_my_location_prefix)
        val full = "$prefix$displayArea"
        val span = SpannableString(full)
        span.setSpan(StyleSpan(Typeface.BOLD), prefix.length, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        locationText.text = span
    }

    private fun applyMode(listMode: Boolean) {
        isListMode = listMode
        val white = ContextCompat.getColor(this, R.color.white)
        val ink = ContextCompat.getColor(this, R.color.lapormas_ink_primary)
        (listScroll.parent as? android.view.ViewGroup)?.let {
            SiagaMotion.beginSmoothReflow(it)
        }

        if (listMode) {
            tabList.setBackgroundResource(R.drawable.bg_evac_toggle_selected)
            iconTabList.setColorFilter(white)
            textTabList.setTextColor(white)
            textTabList.setTypeface(null, Typeface.BOLD)

            tabMap.background = null
            iconTabMap.setColorFilter(ink)
            textTabMap.setTextColor(ink)
            textTabMap.setTypeface(null, Typeface.NORMAL)

            listScroll.visibility = View.VISIBLE
            mapContainer.visibility = View.GONE
            SiagaMotion.springPop(tabList)
        } else {
            tabMap.setBackgroundResource(R.drawable.bg_evac_toggle_selected)
            iconTabMap.setColorFilter(white)
            textTabMap.setTextColor(white)
            textTabMap.setTypeface(null, Typeface.BOLD)

            tabList.background = null
            iconTabList.setColorFilter(ink)
            textTabList.setTextColor(ink)
            textTabList.setTypeface(null, Typeface.NORMAL)

            listScroll.visibility = View.GONE
            mapContainer.visibility = View.VISIBLE
            SiagaMotion.springPop(tabMap)
        }
    }

    private fun refreshSortedData() {
        val withDistances = rawZonesPool
            .map { zone ->
                zone to BmkgRepository.haversineKm(anchorLat, anchorLon, zone.lintang, zone.bujur)
            }
            .sortedBy { it.second }

        val within25 = withDistances.filter { it.second <= 25.0 }
        sortedZones = if (within25.isNotEmpty()) within25 else withDistances
        radiusCaption.setText(
            if (within25.isNotEmpty()) R.string.rawan_radius_caption else R.string.rawan_radius_expanded_caption,
        )

        renderCards()
        renderMapPins()
    }

    private fun renderCards() {
        (cardsContainer.parent as? android.view.ViewGroup)?.let {
            SiagaMotion.beginSmoothReflow(it)
        }
        cardsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)

        sortedZones.forEach { (zone, distKm) ->
            val card = inflater.inflate(R.layout.item_rawan_terdekat_card, cardsContainer, false)
            val catIcon = card.findViewById<ImageView>(R.id.rawanTerdekatCatIcon)
            val titleView = card.findViewById<TextView>(R.id.rawanTerdekatTitle)
            val distView = card.findViewById<TextView>(R.id.rawanTerdekatDistance)
            val riskPill = card.findViewById<View>(R.id.rawanTerdekatRiskPill)
            val riskIcon = card.findViewById<ImageView>(R.id.rawanTerdekatRiskIcon)
            val riskLabel = card.findViewById<TextView>(R.id.rawanTerdekatRiskLabel)
            val lastIncidentView = card.findViewById<TextView>(R.id.rawanTerdekatLastIncident)
            val nearestEvacView = card.findViewById<TextView>(R.id.rawanTerdekatNearestEvac)

            catIcon.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(zone.jenisAncaman))
            titleView.text = zone.namaLokasi
            distView.text = formatKm(distKm)

            val (bgRes, fgRes, labelRes, iconRes) = when (zone.tingkatRisiko) {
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
            riskLabel.setText(labelRes)
            riskLabel.setTextColor(ContextCompat.getColor(this, fgRes))
            riskIcon.setImageResource(iconRes)
            if (zone.tingkatRisiko == TingkatRisiko.SEDANG) {
                riskIcon.setColorFilter(ContextCompat.getColor(this, fgRes))
            } else {
                riskIcon.clearColorFilter()
            }
            val bg = ContextCompat.getDrawable(this, R.drawable.bg_lapormas_badge_status)?.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(ContextCompat.getColor(this, bgRes))
                riskPill.background = bg
            }

            val historySummary = LocationHistoryCatalog.buildForZone(zone, liveHistoryPool)
            lastIncidentView.text = getString(
                R.string.rawan_card_last_incident_format,
                historySummary.latestIncidentLabel,
                historySummary.totalRecords,
            )

            val nearestEvac = evacPool
                .map { pt -> pt to BmkgRepository.haversineKm(zone.lintang, zone.bujur, pt.lintang, pt.bujur) }
                .minByOrNull { it.second }
            if (nearestEvac != null) {
                val evacLabel = "${nearestEvac.first.namaLokasi}, ${formatKm(nearestEvac.second)}"
                val formatted = getString(R.string.rawan_card_nearest_evac_format, nearestEvac.first.namaLokasi, formatKm(nearestEvac.second))
                val idx = formatted.indexOf(evacLabel)
                if (idx >= 0) {
                    val span = SpannableString(formatted)
                    span.setSpan(StyleSpan(Typeface.BOLD), idx, formatted.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    nearestEvacView.text = span
                } else {
                    nearestEvacView.text = formatted
                }
            } else {
                nearestEvacView.visibility = View.GONE
            }

            card.setOnClickListener { openDetailTitikRawan(zone, titleView) }
            cardsContainer.addView(card)
        }
        SiagaMotion.staggerRevealChildren(cardsContainer)
    }

    private fun renderMapPins() {
        val userPin = SiagaMapPin.UserLocationPin(anchorLat, anchorLon, "Lokasi Anda")
        val zonePins = sortedZones.map { (zone, _) -> SiagaMapPin.HazardZonePin(zone) }
        val firstZone = sortedZones.firstOrNull()
        selectedZoneOnMap = firstZone?.first

        if (firstZone != null) {
            mapSelectedInfo.text = "${firstZone.first.namaLokasi} \u00B7 ${formatKm(firstZone.second)} (Ketuk untuk detail)"
        }

        mapView.setPins(
            listOf(userPin) + zonePins,
            selectedKey = firstZone?.first?.let { "rawan_${it.id}" },
        )
        mapView.focusOnAllPinsOrUser()

        mapView.onPinSelected = { pin ->
            if (pin is SiagaMapPin.HazardZonePin) {
                selectedZoneOnMap = pin.zone
                val dist = BmkgRepository.haversineKm(anchorLat, anchorLon, pin.zone.lintang, pin.zone.bujur)
                mapSelectedInfo.text = "${pin.zone.namaLokasi} \u00B7 ${formatKm(dist)} (Ketuk untuk detail)"
            }
        }
    }

    private fun openDetailTitikRawan(zone: TitikRawan, sharedView: View? = null) {
        val intent = Intent(this, DetailTitikRawanActivity::class.java).apply {
            putExtra(DetailTitikRawanActivity.EXTRA_HAZARD_ZONE, zone)
            putExtra(DetailTitikRawanActivity.EXTRA_EVAC_POINTS, ArrayList(evacPool))
            putExtra(DetailTitikRawanActivity.EXTRA_LIVE_HISTORY, ArrayList(liveHistoryPool))
        }
        SiagaMotion.launchWithSharedElement(this, intent, sharedView, "transition_rawan_title")
    }

    private fun defaultEvacPool(lat: Double, lon: Double): List<TitikEvakuasi> = listOf(
        TitikEvakuasi(
            id = 8101L,
            namaLokasi = "Lapangan Merdeka",
            alamat = "Jl. Jenderal Sudirman, Kec. Bengkalis",
            lintang = lat + 0.015,
            bujur = lon + 0.012,
            keterangan = "Titik kumpul terbuka luas dan mudah diakses.",
            kapasitas = "500 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
        TitikEvakuasi(
            id = 8102L,
            namaLokasi = "GOR Perkasa Alam",
            alamat = "Jl. Antara, Kec. Bengkalis",
            lintang = lat - 0.020,
            bujur = lon + 0.015,
            keterangan = "Gedung olahraga permanen aman dari hujan ekstrem.",
            kapasitas = "900 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
        TitikEvakuasi(
            id = 8103L,
            namaLokasi = "Balai Desa Bukit Batu",
            alamat = "Desa Bukit Batu",
            lintang = lat - 0.042,
            bujur = lon + 0.030,
            keterangan = "Posko pengungsian tingkat desa.",
            kapasitas = "300 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
    )

    private fun formatKm(km: Double): String =
        String.format(Locale.forLanguageTag("id-ID"), "%.1f km", km)

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readHazardExtras(): List<TitikRawan> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (intent.getSerializableExtra(EXTRA_HAZARD_ZONES, ArrayList::class.java) as? ArrayList<TitikRawan>).orEmpty()
        } else {
            (intent.getSerializableExtra(EXTRA_HAZARD_ZONES) as? ArrayList<TitikRawan>).orEmpty()
        }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readEvacExtras(): List<TitikEvakuasi> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (intent.getSerializableExtra(EXTRA_EVAC_POINTS, ArrayList::class.java) as? ArrayList<TitikEvakuasi>).orEmpty()
        } else {
            (intent.getSerializableExtra(EXTRA_EVAC_POINTS) as? ArrayList<TitikEvakuasi>).orEmpty()
        }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readLiveHistoryExtras(): List<RiwayatBencanaItem> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (intent.getSerializableExtra(EXTRA_LIVE_HISTORY, ArrayList::class.java) as? ArrayList<RiwayatBencanaItem>).orEmpty()
        } else {
            (intent.getSerializableExtra(EXTRA_LIVE_HISTORY) as? ArrayList<RiwayatBencanaItem>).orEmpty()
        }

    private data class RiskBadgeStyle(val bg: Int, val fg: Int, val label: Int, val icon: Int)

    companion object {
        const val EXTRA_HAZARD_ZONES = "extra_rawan_terdekat_zones"
        const val EXTRA_EVAC_POINTS = "extra_rawan_terdekat_evac"
        const val EXTRA_LIVE_HISTORY = "extra_rawan_terdekat_history"
        const val EXTRA_USER_LAT = "extra_rawan_terdekat_lat"
        const val EXTRA_USER_LON = "extra_rawan_terdekat_lon"
    }
}
