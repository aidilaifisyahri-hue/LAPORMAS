package com.example.siaga.activities

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import com.example.siaga.R
import com.example.siaga.adapters.LaporanAdapter
import com.example.siaga.helpers.LocationHistoryBundle
import com.example.siaga.helpers.LocationHistoryCatalog
import com.example.siaga.helpers.LocationTimelineEvent
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.RiwayatBencanaItem
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.services.BmkgRepository
import com.example.siaga.views.SiagaDisasterMapView
import com.example.siaga.views.SiagaMapPin
import com.google.android.material.button.MaterialButton
import java.util.Locale

/**
 * 1:1 Detail Titik Rawan screen displaying interactive zone map preview, category & risk
 * pills, historical incident summary, brief timeline preview, nearest evacuation points,
 * archival data source info, news links, and quick actions to Evacuation Route / History.
 */
class DetailTitikRawanActivity : AppCompatActivity() {

    private lateinit var rootView: View
    private lateinit var topBar: View
    private lateinit var bottomBar: View
    private lateinit var btnBack: ImageButton

    private lateinit var mapFrame: View
    private lateinit var mapPreview: SiagaDisasterMapView
    private lateinit var titleText: TextView
    private lateinit var catIcon: ImageView
    private lateinit var catLabel: TextView
    private lateinit var riskPill: View
    private lateinit var riskIcon: ImageView
    private lateinit var riskLabel: TextView

    private lateinit var totalNotesText: TextView
    private lateinit var firstYearText: TextView
    private lateinit var latestDateText: TextView
    private lateinit var aboutText: TextView

    private lateinit var historyPreviewContainer: LinearLayout
    private lateinit var btnSeeAllHistory: View
    private lateinit var evacContainer: LinearLayout
    private lateinit var dataSourceText: TextView
    private lateinit var reviewedText: TextView
    private lateinit var newsContainer: LinearLayout

    private lateinit var btnPrimaryRouteEvac: MaterialButton
    private lateinit var btnSecondaryHistory: MaterialButton

    private lateinit var hazardZone: TitikRawan
    private lateinit var historyBundle: LocationHistoryBundle
    private var nearestEvacPoints: List<Pair<TitikEvakuasi, Double>> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_detail_titik_rawan)

        val zone = readZoneExtra() ?: LocationHistoryCatalog.defaultShowcaseMountZone()
        hazardZone = zone
        val evacExtras = readEvacExtras()
        val liveHistoryExtras = readLiveHistoryExtras()

        historyBundle = LocationHistoryCatalog.buildForZone(zone, liveHistoryExtras)
        nearestEvacPoints = buildNearestEvacList(zone, evacExtras)

        bindViews()
        applyWindowInsets()
        bindData()
        setupActions()
    }

    private fun bindViews() {
        rootView = findViewById(R.id.detailRawanRoot)
        topBar = findViewById(R.id.detailRawanTopBar)
        bottomBar = findViewById(R.id.detailRawanBottomBar)
        btnBack = findViewById(R.id.btnDetailRawanBack)

        mapFrame = findViewById(R.id.detailRawanMapFrame)
        mapPreview = findViewById(R.id.detailRawanMapView)
        titleText = findViewById(R.id.detailRawanTitle)
        catIcon = findViewById(R.id.detailRawanCatIcon)
        catLabel = findViewById(R.id.detailRawanCatLabel)
        riskPill = findViewById(R.id.detailRawanRiskPill)
        riskIcon = findViewById(R.id.detailRawanRiskIcon)
        riskLabel = findViewById(R.id.detailRawanRiskLabel)

        totalNotesText = findViewById(R.id.detailRawanTotalNotes)
        firstYearText = findViewById(R.id.detailRawanFirstYear)
        latestDateText = findViewById(R.id.detailRawanLatestDate)
        aboutText = findViewById(R.id.detailRawanAboutText)

        historyPreviewContainer = findViewById(R.id.detailRawanHistoryPreviewContainer)
        btnSeeAllHistory = findViewById(R.id.btnSeeAllZoneHistory)
        evacContainer = findViewById(R.id.detailRawanEvacContainer)
        dataSourceText = findViewById(R.id.detailRawanDataSourceText)
        reviewedText = findViewById(R.id.detailRawanReviewedText)
        newsContainer = findViewById(R.id.detailRawanNewsContainer)

        btnPrimaryRouteEvac = findViewById(R.id.btnRawanPrimaryRouteEvac)
        btnSecondaryHistory = findViewById(R.id.btnRawanSecondaryHistory)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.updatePadding(top = bars.top)
            bottomBar.updatePadding(bottom = bars.bottom + (12 * resources.displayMetrics.density).toInt())
            insets
        }
    }

    private fun bindData() {
        mapFrame.clipToOutline = true
        val zonePin = SiagaMapPin.HazardZonePin(hazardZone)
        val evacPins = nearestEvacPoints.map { (pt, dist) -> SiagaMapPin.EvacuationPin(pt, dist) }
        mapPreview.setPins(listOf(zonePin) + evacPins, selectedKey = zonePin.key)
        mapPreview.focusOnCoordinate(hazardZone.lintang, hazardZone.bujur, zoom = 10f)

        titleText.text = hazardZone.namaLokasi
        SiagaMotion.bindIncomingSharedElement(this, titleText)
        catIcon.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(hazardZone.jenisAncaman))
        catLabel.text = hazardZone.jenisAncaman

        val (bgRes, fgRes, labelRes, iconRes) = when (hazardZone.tingkatRisiko) {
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
        if (hazardZone.tingkatRisiko == TingkatRisiko.SEDANG) {
            riskIcon.setColorFilter(ContextCompat.getColor(this, fgRes))
        } else {
            riskIcon.clearColorFilter()
        }
        val pillBg = ContextCompat.getDrawable(this, R.drawable.bg_lapormas_badge_status)?.mutate()
        if (pillBg is GradientDrawable) {
            pillBg.setColor(ContextCompat.getColor(this, bgRes))
            riskPill.background = pillBg
        }

        totalNotesText.text = getString(R.string.riwayat_summary_notes_format, historyBundle.totalRecords)
        firstYearText.text = historyBundle.firstRecordedYear
        latestDateText.text = historyBundle.latestIncidentLabel
        aboutText.text = historyBundle.aboutDescription

        renderHistoryPreview(historyBundle.timelineEvents.take(3))
        renderNearestEvacuations()

        dataSourceText.text = hazardZone.sumberData
        reviewedText.text = getString(R.string.rawan_data_source_reviewed_format, hazardZone.tanggalTinjauan)
        renderNewsLinks()
    }

    private fun renderHistoryPreview(previewEvents: List<LocationTimelineEvent>) {
        historyPreviewContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        previewEvents.forEachIndexed { idx, ev ->
            val row = inflater.inflate(R.layout.item_rawan_timeline_preview, historyPreviewContainer, false)
            val dot = row.findViewById<View>(R.id.rawanPreviewDot)
            val line = row.findViewById<View>(R.id.rawanPreviewLine)
            val col = row.findViewById<View>(R.id.rawanPreviewContentCol)
            val title = row.findViewById<TextView>(R.id.rawanPreviewTitle)
            val year = row.findViewById<TextView>(R.id.rawanPreviewYear)
            val date = row.findViewById<TextView>(R.id.rawanPreviewDate)

            title.text = ev.previewTitle
            year.text = ev.year.toString()
            date.text = ev.previewDateLabel

            if (idx == 0) {
                dot.setBackgroundResource(R.drawable.bg_timeline_dot_blue)
                year.setTextColor(ContextCompat.getColor(this, R.color.lapormas_cta_blue))
            } else {
                dot.setBackgroundResource(R.drawable.bg_timeline_dot_muted)
                year.setTextColor(ContextCompat.getColor(this, R.color.lapormas_ink_secondary))
            }

            if (idx == previewEvents.lastIndex) {
                line.visibility = View.INVISIBLE
                col.updatePadding(bottom = (8 * resources.displayMetrics.density).toInt())
            }
            historyPreviewContainer.addView(row)
        }
        SiagaMotion.staggerRevealChildren(historyPreviewContainer)
    }

    private fun renderNearestEvacuations() {
        evacContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        nearestEvacPoints.forEach { (point, distKm) ->
            val card = inflater.inflate(R.layout.item_rawan_evac_card, evacContainer, false)
            val nameView = card.findViewById<TextView>(R.id.rawanEvacName)
            val distView = card.findViewById<TextView>(R.id.rawanEvacDistance)
            val pill = card.findViewById<View>(R.id.rawanEvacVerifiedPill)
            val statusText = card.findViewById<TextView>(R.id.rawanEvacStatusText)
            val btnRoute = card.findViewById<MaterialButton>(R.id.btnRawanEvacRoute)

            nameView.text = point.namaLokasi
            distView.text = String.format(Locale.forLanguageTag("id-ID"), "%.1f km", distKm)

            val (bgRes, fgRes, labelRes) = if (point.terverifikasi) {
                Triple(R.color.lapormas_badge_done_bg, R.color.lapormas_verified_pill_fg_aa, R.string.evak_verified_label)
            } else {
                Triple(R.color.lapormas_warning_pill_bg_aa, R.color.lapormas_warning_pill_fg_aa, R.string.evak_unverified_label)
            }
            statusText.setText(labelRes)
            statusText.setTextColor(ContextCompat.getColor(this, fgRes))
            val bg = ContextCompat.getDrawable(this, R.drawable.bg_lapormas_badge_status)?.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(ContextCompat.getColor(this, bgRes))
                pill.background = bg
            }

            btnRoute.setOnClickListener { openDetailEvakuasi(point, nameView) }
            card.setOnClickListener { openDetailEvakuasi(point, nameView) }
            evacContainer.addView(card)
        }
        SiagaMotion.staggerRevealChildren(evacContainer)
    }

    private fun renderNewsLinks() {
        newsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        historyBundle.newsLinks.forEach { news ->
            val card = inflater.inflate(R.layout.item_rawan_news_link, newsContainer, false)
            val headlineView = card.findViewById<TextView>(R.id.rawanNewsHeadline)
            val metaView = card.findViewById<TextView>(R.id.rawanNewsMeta)
            headlineView.text = news.headline
            metaView.text = news.publisherLine
            card.setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(news.url)))
            }
            newsContainer.addView(card)
        }
    }

    private fun setupActions() {
        btnBack.setOnClickListener { finish() }
        btnSeeAllHistory.setOnClickListener { openRiwayatLokasi() }
        btnSecondaryHistory.setOnClickListener { openRiwayatLokasi() }
        btnPrimaryRouteEvac.setOnClickListener {
            val best = nearestEvacPoints.firstOrNull()?.first ?: return@setOnClickListener
            val intent = Intent(this, RuteEvakuasiActivity::class.java).apply {
                putExtra(RuteEvakuasiActivity.EXTRA_DEST_POINT, best)
                putExtra(RuteEvakuasiActivity.EXTRA_ALL_DESTINATIONS, ArrayList(nearestEvacPoints.map { it.first }))
                putExtra(RuteEvakuasiActivity.EXTRA_HAZARD_ZONES, arrayListOf(hazardZone))
                putExtra(RuteEvakuasiActivity.EXTRA_ORIGIN_LAT, hazardZone.lintang)
                putExtra(RuteEvakuasiActivity.EXTRA_ORIGIN_LON, hazardZone.bujur)
            }
            startActivity(intent)
        }
    }

    private fun openDetailEvakuasi(point: TitikEvakuasi, sharedView: View? = null) {
        val intent = Intent(this, DetailEvakuasiActivity::class.java).apply {
            putExtra(DetailEvakuasiActivity.EXTRA_EVAC_POINT, point)
            putExtra(DetailEvakuasiActivity.EXTRA_HAZARD_ZONES, arrayListOf(hazardZone))
        }
        SiagaMotion.launchWithSharedElement(this, intent, sharedView, "transition_evac_title")
    }

    private fun openRiwayatLokasi() {
        val intent = Intent(this, RiwayatLokasiActivity::class.java).apply {
            putExtra(RiwayatLokasiActivity.EXTRA_HAZARD_ZONE, hazardZone)
            putExtra(RiwayatLokasiActivity.EXTRA_HISTORY_BUNDLE, historyBundle)
        }
        startActivity(intent)
    }

    private fun buildNearestEvacList(
        zone: TitikRawan,
        passedPoints: List<TitikEvakuasi>,
    ): List<Pair<TitikEvakuasi, Double>> {
        val pool = if (passedPoints.isNotEmpty()) {
            passedPoints
        } else {
            LocationHistoryCatalog.defaultNearbyEvacFallbacks(zone)
        }
        return pool
            .map { pt -> pt to BmkgRepository.haversineKm(zone.lintang, zone.bujur, pt.lintang, pt.bujur) }
            .sortedBy { it.second }
            .take(3)
    }

    @Suppress("DEPRECATION")
    private fun readZoneExtra(): TitikRawan? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_HAZARD_ZONE, TitikRawan::class.java)
        } else {
            intent.getSerializableExtra(EXTRA_HAZARD_ZONE) as? TitikRawan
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
        const val EXTRA_HAZARD_ZONE = "extra_detail_rawan_zone"
        const val EXTRA_EVAC_POINTS = "extra_detail_rawan_evac_points"
        const val EXTRA_LIVE_HISTORY = "extra_detail_rawan_live_history"
    }
}
