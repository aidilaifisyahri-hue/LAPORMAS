package com.example.siaga.activities

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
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
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.siaga.R
import com.example.siaga.adapters.LaporanAdapter
import com.example.siaga.helpers.DisasterDetailRecord
import com.example.siaga.helpers.LocationHistoryCatalog
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.StatusTitikRawan
import com.example.siaga.models.TitikRawan
import com.example.siaga.views.SiagaDisasterMapView
import com.example.siaga.views.SiagaMapPin
import com.google.android.material.button.MaterialButton
import java.util.Locale
import kotlin.math.abs

/**
 * 1:1 Detail Bencana screen displaying hero media & caption, category/date/scale pills,
 * mini coordinate map preview, story narrative, "Lihat Riwayat Lokasi Ini" CTA,
 * impact box, news links, related hazard zone, nearest evacuation point, and sibling events.
 */
class DetailBencanaActivity : AppCompatActivity() {

    private lateinit var rootView: View
    private lateinit var topBar: View
    private lateinit var scrollView: View
    private lateinit var btnBack: ImageButton

    private lateinit var heroThumb: ImageView
    private lateinit var photoCaption: TextView
    private lateinit var titleText: TextView
    private lateinit var catIcon: ImageView
    private lateinit var catText: TextView
    private lateinit var datePill: TextView
    private lateinit var scalePill: TextView
    private lateinit var locationLabel: TextView
    private lateinit var miniMapFrame: View
    private lateinit var miniMapPreview: SiagaDisasterMapView
    private lateinit var coordsText: TextView
    private lateinit var btnOpenMap: View

    private lateinit var storyText: TextView
    private lateinit var btnLocationHistory: MaterialButton
    private lateinit var whyProneText: TextView
    private lateinit var affectedText: TextView
    private lateinit var evacSummaryText: TextView
    private lateinit var newsContainer: LinearLayout

    private lateinit var relatedRawanCard: View
    private lateinit var relatedRawanName: TextView
    private lateinit var relatedRiskPill: View
    private lateinit var relatedRiskIcon: ImageView
    private lateinit var relatedRiskText: TextView
    private lateinit var relatedRawanDist: TextView

    private lateinit var evacName: TextView
    private lateinit var evacDist: TextView
    private lateinit var evacVerifiedPill: View
    private lateinit var evacVerifiedIcon: ImageView
    private lateinit var evacVerifiedText: TextView
    private lateinit var btnEvacRoute: MaterialButton

    private lateinit var otherEventsContainer: LinearLayout

    private lateinit var record: DisasterDetailRecord
    private var archivePool: List<DisasterDetailRecord> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_detail_bencana)

        val defaultArchive = LocationHistoryCatalog.buildNationalDisasterArchive()
        archivePool = readArchiveExtras().ifEmpty { defaultArchive }
        record = readRecordExtra() ?: defaultArchive.first()

        bindViews()
        applyWindowInsets()
        bindData()
        setupListeners()
    }

    private fun bindViews() {
        rootView = findViewById(R.id.detailBencanaRoot)
        topBar = findViewById(R.id.detailBencanaTopBar)
        scrollView = findViewById(R.id.detailBencanaScroll)
        btnBack = findViewById(R.id.btnDetailBencanaBack)

        heroThumb = findViewById(R.id.detailBencanaHeroThumb)
        photoCaption = findViewById(R.id.detailBencanaPhotoCaption)
        titleText = findViewById(R.id.detailBencanaTitle)
        catIcon = findViewById(R.id.detailBencanaCatIcon)
        catText = findViewById(R.id.detailBencanaCatText)
        datePill = findViewById(R.id.detailBencanaDatePill)
        scalePill = findViewById(R.id.detailBencanaScalePill)
        locationLabel = findViewById(R.id.detailBencanaLocationLabel)
        miniMapFrame = findViewById(R.id.detailBencanaMiniMapFrame)
        miniMapPreview = findViewById(R.id.detailBencanaMapPreview)
        coordsText = findViewById(R.id.detailBencanaCoordsText)
        btnOpenMap = findViewById(R.id.btnDetailBencanaOpenMap)

        storyText = findViewById(R.id.detailBencanaStoryText)
        btnLocationHistory = findViewById(R.id.btnDetailBencanaLocationHistory)
        whyProneText = findViewById(R.id.detailBencanaWhyProneText)
        affectedText = findViewById(R.id.detailBencanaAffectedText)
        evacSummaryText = findViewById(R.id.detailBencanaEvacSummaryText)
        newsContainer = findViewById(R.id.detailBencanaNewsContainer)

        relatedRawanCard = findViewById(R.id.detailBencanaRelatedRawanCard)
        relatedRawanName = findViewById(R.id.detailBencanaRelatedRawanName)
        relatedRiskPill = findViewById(R.id.detailBencanaRelatedRiskPill)
        relatedRiskIcon = findViewById(R.id.detailBencanaRelatedRiskIcon)
        relatedRiskText = findViewById(R.id.detailBencanaRelatedRiskText)
        relatedRawanDist = findViewById(R.id.detailBencanaRelatedRawanDist)

        evacName = findViewById(R.id.detailBencanaEvacName)
        evacDist = findViewById(R.id.detailBencanaEvacDist)
        evacVerifiedPill = findViewById(R.id.detailBencanaEvacVerifiedPill)
        evacVerifiedIcon = findViewById(R.id.detailBencanaEvacVerifiedIcon)
        evacVerifiedText = findViewById(R.id.detailBencanaEvacVerifiedText)
        btnEvacRoute = findViewById(R.id.btnDetailBencanaEvacRoute)

        otherEventsContainer = findViewById(R.id.detailBencanaOtherEventsContainer)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.updatePadding(top = bars.top)
            scrollView.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    private fun bindData() {
        heroThumb.setImageResource(LaporanAdapter.resolveCategoryThumbRes(record.category))
        photoCaption.text = record.photoCaption
        titleText.text = record.title
        SiagaMotion.bindIncomingSharedElement(this, titleText)
        catIcon.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(record.category))
        catText.text = record.category
        datePill.text = record.dateLabel

        val scale = record.scaleLabel?.trim()
        if (scale.isNullOrEmpty()) {
            scalePill.visibility = View.GONE
        } else {
            scalePill.visibility = View.VISIBLE
            scalePill.text = scale
        }

        locationLabel.text = record.locationLabel
        miniMapFrame.clipToOutline = true
        val pin = SiagaMapPin.UserLocationPin(record.latitude, record.longitude, record.locationLabel)
        miniMapPreview.setPins(listOf(pin), selectedKey = pin.key)
        miniMapPreview.focusOnCoordinate(record.latitude, record.longitude, zoom = 9.5f)
        coordsText.text = formatIndonesianCoords(record.latitude, record.longitude)

        storyText.text = record.storyText
        whyProneText.text = record.whyProneText
        affectedText.text = boldPrefix("Wilayah terdampak: ", record.affectedAreasText)
        evacSummaryText.text = boldPrefix("Pengungsian: ", record.evacuationSummaryText)

        renderNewsRows()

        relatedRawanName.text = record.relatedHazardName
        LaporanAdapter.bindRiskBadge(
            context = this,
            pillContainer = relatedRiskPill,
            iconView = relatedRiskIcon,
            labelView = relatedRiskText,
            risk = record.relatedHazardRisk,
        )
        relatedRawanDist.text = String.format(
            Locale.forLanguageTag("id-ID"),
            "%.1f km",
            record.relatedHazardDistanceKm,
        )

        evacName.text = record.relatedEvacPoint.namaLokasi
        evacDist.text = "2,4 km"
        InformasiEvakuasiActivity.bindVerifiedBadge(
            context = this,
            pillContainer = evacVerifiedPill,
            iconView = evacVerifiedIcon,
            textView = evacVerifiedText,
            verified = record.relatedEvacPoint.terverifikasi,
        )

        renderOtherEvents()
    }

    private fun renderNewsRows() {
        newsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        record.newsLinks.forEach { link ->
            val row = inflater.inflate(R.layout.item_detail_bencana_news_row, newsContainer, false)
            row.findViewById<TextView>(R.id.bencanaNewsHeadline).text = link.headline
            row.findViewById<TextView>(R.id.bencanaNewsPublisher).text = link.publisherLine
            row.setOnClickListener { openExternalUrl(link.url) }
            newsContainer.addView(row)
        }
    }

    private fun renderOtherEvents() {
        otherEventsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val siblings = archivePool.filterNot { it.id == record.id }.take(5)
        siblings.forEach { sibling ->
            val card = inflater.inflate(R.layout.item_detail_bencana_other_card, otherEventsContainer, false)
            card.findViewById<TextView>(R.id.bencanaOtherYear).text = sibling.year.toString()
            val otherTitleView = card.findViewById<TextView>(R.id.bencanaOtherTitle)
            otherTitleView.text = sibling.title
            card.setOnClickListener {
                val intent = Intent(this, DetailBencanaActivity::class.java).apply {
                    putExtra(EXTRA_RECORD, sibling)
                    putExtra(EXTRA_ARCHIVE, ArrayList(archivePool))
                }
                SiagaMotion.launchWithSharedElement(this, intent, otherTitleView, "transition_disaster_title")
            }
            otherEventsContainer.addView(card)
        }
        SiagaMotion.staggerRevealChildren(otherEventsContainer)
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { finish() }

        btnOpenMap.setOnClickListener {
            val encoded = Uri.encode(record.title)
            openExternalUrl("geo:${record.latitude},${record.longitude}?q=${record.latitude},${record.longitude}($encoded)")
        }

        val targetZone = buildRelatedTitikRawan()
        btnLocationHistory.setOnClickListener {
            val intent = Intent(this, RiwayatLokasiActivity::class.java).apply {
                putExtra(RiwayatLokasiActivity.EXTRA_HAZARD_ZONE, targetZone)
                putExtra(
                    RiwayatLokasiActivity.EXTRA_HISTORY_BUNDLE,
                    LocationHistoryCatalog.buildForZone(targetZone),
                )
            }
            startActivity(intent)
        }

        relatedRawanCard.setOnClickListener {
            val intent = Intent(this, DetailTitikRawanActivity::class.java).apply {
                putExtra(DetailTitikRawanActivity.EXTRA_HAZARD_ZONE, targetZone)
                putExtra(
                    DetailTitikRawanActivity.EXTRA_EVAC_POINTS,
                    arrayListOf(record.relatedEvacPoint),
                )
            }
            startActivity(intent)
        }

        btnEvacRoute.setOnClickListener {
            val intent = Intent(this, RuteEvakuasiActivity::class.java).apply {
                putExtra(RuteEvakuasiActivity.EXTRA_DEST_POINT, record.relatedEvacPoint)
                putExtra(RuteEvakuasiActivity.EXTRA_HAZARD_ZONES, arrayListOf(targetZone))
                putExtra(RuteEvakuasiActivity.EXTRA_ORIGIN_LAT, record.latitude)
                putExtra(RuteEvakuasiActivity.EXTRA_ORIGIN_LON, record.longitude)
            }
            startActivity(intent)
        }
    }

    private fun buildRelatedTitikRawan(): TitikRawan = TitikRawan(
        id = record.id.hashCode().toLong(),
        namaLokasi = record.relatedHazardName,
        jenisAncaman = record.category,
        tingkatRisiko = record.relatedHazardRisk,
        lintang = record.latitude,
        bujur = record.longitude,
        sumberData = record.sourceLabel,
        tanggalTinjauan = record.dateLabel,
        status = StatusTitikRawan.TERVERIFIKASI,
        alasanKeputusan = record.whyProneText,
        isLocalOnly = true,
    )

    private fun openExternalUrl(rawUrl: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl))
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val dlg = AlertDialog.Builder(this)
                .setTitle(R.string.bencana_detail_title)
                .setMessage("Tidak ditemukan aplikasi untuk membuka tautan eksternal.")
                .setPositiveButton(R.string.detail_btn_close, null)
                .create()
            SiagaMotion.showDialogAsymmetric(dlg)
        }
    }

    private fun formatIndonesianCoords(lat: Double, lon: Double): String {
        val ns = if (lat < 0) "LS" else "LU"
        val ew = if (lon >= 0) "BT" else "BB"
        return String.format(Locale.US, "%.4f\u00B0 %s,\n%.4f\u00B0 %s", abs(lat), ns, abs(lon), ew)
    }

    private fun boldPrefix(prefix: String, body: String): SpannableString {
        val full = "$prefix$body"
        return SpannableString(full).apply {
            setSpan(StyleSpan(android.graphics.Typeface.BOLD), 0, prefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    @Suppress("DEPRECATION")
    private fun readRecordExtra(): DisasterDetailRecord? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_RECORD, DisasterDetailRecord::class.java)
        } else {
            intent.getSerializableExtra(EXTRA_RECORD) as? DisasterDetailRecord
        }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readArchiveExtras(): List<DisasterDetailRecord> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (intent.getSerializableExtra(EXTRA_ARCHIVE, ArrayList::class.java) as? ArrayList<DisasterDetailRecord>).orEmpty()
        } else {
            (intent.getSerializableExtra(EXTRA_ARCHIVE) as? ArrayList<DisasterDetailRecord>).orEmpty()
        }

    companion object {
        const val EXTRA_RECORD = "extra_detail_bencana_record"
        const val EXTRA_ARCHIVE = "extra_detail_bencana_archive"
    }
}
