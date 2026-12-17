package com.example.siaga.activities

import android.content.Intent
import android.graphics.Typeface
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
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.EarlyWarningEvaluator
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.StatusTitikRawan
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.views.SiagaDisasterMapView
import com.example.siaga.views.SiagaMapPin
import com.google.android.material.button.MaterialButton
import java.util.Locale

class InformasiEvakuasiActivity : AppCompatActivity() {

    private lateinit var evacRoot: View
    private lateinit var evacTopBar: View
    private lateinit var btnEvacBack: ImageButton
    private lateinit var tabEvacList: View
    private lateinit var iconEvacTabList: ImageView
    private lateinit var textEvacTabList: TextView
    private lateinit var tabEvacMap: View
    private lateinit var iconEvacTabMap: ImageView
    private lateinit var textEvacTabMap: TextView
    private lateinit var evacListScroll: View
    private lateinit var evacCardsContainer: LinearLayout
    private lateinit var evacEmptyCard: View
    private lateinit var evacMapContainer: View
    private lateinit var evacFullMapView: SiagaDisasterMapView
    private lateinit var evacMapSelectedInfo: TextView

    private var userLat: Double = Config.DEFAULT_LOKASI.latitude ?: 1.4754
    private var userLon: Double = Config.DEFAULT_LOKASI.longitude ?: 102.1147
    private var evacPoints: List<TitikEvakuasi> = emptyList()
    private var hazardZones: List<TitikRawan> = emptyList()
    private var selectedPinPoint: TitikEvakuasi? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_informasi_evakuasi)

        bindViews()
        applyWindowInsets()
        readExtras()
        setupListeners()
        selectMode(isMapMode = false)
        renderList()
        renderMap()
    }

    private fun bindViews() {
        evacRoot = findViewById(R.id.evacRoot)
        evacTopBar = findViewById(R.id.evacTopBar)
        btnEvacBack = findViewById(R.id.btnEvacBack)
        tabEvacList = findViewById(R.id.tabEvacList)
        iconEvacTabList = findViewById(R.id.iconEvacTabList)
        textEvacTabList = findViewById(R.id.textEvacTabList)
        tabEvacMap = findViewById(R.id.tabEvacMap)
        iconEvacTabMap = findViewById(R.id.iconEvacTabMap)
        textEvacTabMap = findViewById(R.id.textEvacTabMap)
        evacListScroll = findViewById(R.id.evacListScroll)
        evacCardsContainer = findViewById(R.id.evacCardsContainer)
        evacEmptyCard = findViewById(R.id.evacEmptyCard)
        evacMapContainer = findViewById(R.id.evacMapContainer)
        evacFullMapView = findViewById(R.id.evacFullMapView)
        evacMapSelectedInfo = findViewById(R.id.evacMapSelectedInfo)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(evacRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            evacTopBar.updatePadding(top = bars.top)
            evacListScroll.updatePadding(bottom = bars.bottom)
            evacMapContainer.updatePadding(bottom = bars.bottom + (16 * resources.displayMetrics.density).toInt())
            insets
        }
    }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readExtras() {
        val passedEvac = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_EVAC_POINTS, ArrayList::class.java) as? ArrayList<TitikEvakuasi>
        } else {
            intent.getSerializableExtra(EXTRA_EVAC_POINTS) as? ArrayList<TitikEvakuasi>
        }.orEmpty()

        val passedHazards = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_HAZARD_ZONES, ArrayList::class.java) as? ArrayList<TitikRawan>
        } else {
            intent.getSerializableExtra(EXTRA_HAZARD_ZONES) as? ArrayList<TitikRawan>
        }.orEmpty()

        val isGuest = intent.getBooleanExtra(EXTRA_GUEST_MODE, false)
        val hasPassedCoords = intent.hasExtra(EXTRA_USER_LAT) && intent.hasExtra(EXTRA_USER_LON)

        if (passedEvac.isNotEmpty()) {
            userLat = if (hasPassedCoords) intent.getDoubleExtra(EXTRA_USER_LAT, 1.4754) else (Config.DEFAULT_LOKASI.latitude ?: 1.4754)
            userLon = if (hasPassedCoords) intent.getDoubleExtra(EXTRA_USER_LON, 102.1147) else (Config.DEFAULT_LOKASI.longitude ?: 102.1147)
            evacPoints = passedEvac.filter { it.terverifikasi }.ifEmpty { passedEvac }
            hazardZones = passedHazards.filter { it.status == StatusTitikRawan.TERVERIFIKASI }
        } else if (isGuest) {
            userLat = 1.4660
            userLon = 102.1100
            evacPoints = defaultShowcaseEvacPoints()
            hazardZones = defaultShowcaseHazards()
        } else {
            userLat = if (hasPassedCoords) intent.getDoubleExtra(EXTRA_USER_LAT, 1.4754) else (Config.DEFAULT_LOKASI.latitude ?: 1.4754)
            userLon = if (hasPassedCoords) intent.getDoubleExtra(EXTRA_USER_LON, 102.1147) else (Config.DEFAULT_LOKASI.longitude ?: 102.1147)
            evacPoints = emptyList()
            hazardZones = passedHazards.filter { it.status == StatusTitikRawan.TERVERIFIKASI }
        }

        evacPoints = evacPoints.sortedBy {
            EarlyWarningEvaluator.haversineKm(userLat, userLon, it.lintang, it.bujur)
        }
    }

    private fun setupListeners() {
        btnEvacBack.setOnClickListener { finish() }
        tabEvacList.setOnClickListener { selectMode(isMapMode = false) }
        tabEvacMap.setOnClickListener { selectMode(isMapMode = true) }
        evacMapSelectedInfo.setOnClickListener {
            selectedPinPoint?.let { openDetail(it) }
        }
    }

    private fun selectMode(isMapMode: Boolean) {
        val white = ContextCompat.getColor(this, R.color.white)
        val primaryInk = ContextCompat.getColor(this, R.color.lapormas_ink_primary)
        (evacListScroll.parent as? android.view.ViewGroup)?.let {
            SiagaMotion.beginSmoothReflow(it)
        }

        if (!isMapMode) {
            tabEvacList.setBackgroundResource(R.drawable.bg_evac_toggle_selected)
            iconEvacTabList.setColorFilter(white)
            textEvacTabList.setTextColor(white)
            textEvacTabList.setTypeface(null, Typeface.BOLD)

            tabEvacMap.background = null
            iconEvacTabMap.setColorFilter(primaryInk)
            textEvacTabMap.setTextColor(primaryInk)
            textEvacTabMap.setTypeface(null, Typeface.NORMAL)

            evacListScroll.visibility = View.VISIBLE
            evacMapContainer.visibility = View.GONE
            SiagaMotion.springPop(tabEvacList)
        } else {
            tabEvacMap.setBackgroundResource(R.drawable.bg_evac_toggle_selected)
            iconEvacTabMap.setColorFilter(white)
            textEvacTabMap.setTextColor(white)
            textEvacTabMap.setTypeface(null, Typeface.BOLD)

            tabEvacList.background = null
            iconEvacTabList.setColorFilter(primaryInk)
            textEvacTabList.setTextColor(primaryInk)
            textEvacTabList.setTypeface(null, Typeface.NORMAL)

            evacListScroll.visibility = View.GONE
            evacMapContainer.visibility = View.VISIBLE
            SiagaMotion.springPop(tabEvacMap)
        }
    }

    private fun renderList() {
        evacCardsContainer.removeAllViews()
        if (evacPoints.isEmpty()) {
            evacEmptyCard.visibility = View.VISIBLE
            return
        }
        evacEmptyCard.visibility = View.GONE
        val inflater = LayoutInflater.from(this)

        for (point in evacPoints) {
            val card = inflater.inflate(R.layout.item_evakuasi_card, evacCardsContainer, false)
            val nameView = card.findViewById<TextView>(R.id.itemEvacName)
            val distView = card.findViewById<TextView>(R.id.itemEvacDistance)
            val addressView = card.findViewById<TextView>(R.id.itemEvacAddress)
            val verifiedPill = card.findViewById<View>(R.id.itemEvacVerifiedPill)
            val verifiedIcon = card.findViewById<ImageView>(R.id.itemEvacVerifiedIcon)
            val verifiedText = card.findViewById<TextView>(R.id.itemEvacVerifiedText)
            val routeBtn = card.findViewById<MaterialButton>(R.id.itemEvacRouteBtn)

            nameView.text = point.namaLokasi
            addressView.text = point.alamat

            val distKm = EarlyWarningEvaluator.haversineKm(userLat, userLon, point.lintang, point.bujur)
            distView.text = formatDistanceKm(distKm)

            bindVerifiedBadge(this, verifiedPill, verifiedIcon, verifiedText, point.terverifikasi)

            card.setOnClickListener { openDetail(point, nameView) }
            routeBtn.setOnClickListener {
                val intent = Intent(this, RuteEvakuasiActivity::class.java).apply {
                    putExtra(RuteEvakuasiActivity.EXTRA_DEST_POINT, point)
                    putExtra(RuteEvakuasiActivity.EXTRA_ALL_DESTINATIONS, ArrayList(evacPoints))
                    putExtra(RuteEvakuasiActivity.EXTRA_HAZARD_ZONES, ArrayList(hazardZones))
                    putExtra(RuteEvakuasiActivity.EXTRA_ORIGIN_LAT, userLat)
                    putExtra(RuteEvakuasiActivity.EXTRA_ORIGIN_LON, userLon)
                }
                startActivity(intent)
            }
            evacCardsContainer.addView(card)
        }
        SiagaMotion.staggerRevealChildren(evacCardsContainer)
    }

    private fun renderMap() {
        val pins = mutableListOf<SiagaMapPin>(
            SiagaMapPin.UserLocationPin(
                latitude = userLat,
                longitude = userLon,
                sourceLabel = "Lokasi Anda",
            ),
        )
        evacPoints.forEach { pt ->
            val distKm = EarlyWarningEvaluator.haversineKm(userLat, userLon, pt.lintang, pt.bujur)
            pins.add(SiagaMapPin.EvacuationPin(pt, distKm))
        }
        val firstEvac = evacPoints.firstOrNull()
        selectedPinPoint = firstEvac
        if (firstEvac != null) {
            val dist = EarlyWarningEvaluator.haversineKm(userLat, userLon, firstEvac.lintang, firstEvac.bujur)
            evacMapSelectedInfo.text = "${firstEvac.namaLokasi} (${formatDistanceKm(dist)}) \u2014 Ketuk untuk detail"
        } else {
            evacMapSelectedInfo.setText(R.string.evak_empty_desc)
        }

        evacFullMapView.setPins(pins, selectedKey = firstEvac?.let { "evak_${it.id}" })
        if (firstEvac != null) {
            evacFullMapView.focusOnCoordinate(firstEvac.lintang, firstEvac.bujur, zoom = 9.5f)
        } else {
            evacFullMapView.focusOnCoordinate(userLat, userLon, zoom = 8.0f)
        }
        evacFullMapView.onPinSelected = { pin ->
            if (pin is SiagaMapPin.EvacuationPin) {
                selectedPinPoint = pin.point
                evacMapSelectedInfo.text = "${pin.title} \u00B7 ${pin.point.alamat} (Ketuk untuk detail)"
            }
        }
    }

    private fun openDetail(point: TitikEvakuasi, sharedView: View? = null) {
        val intent = Intent(this, DetailEvakuasiActivity::class.java).apply {
            putExtra(DetailEvakuasiActivity.EXTRA_EVAC_POINT, point)
            putExtra(DetailEvakuasiActivity.EXTRA_HAZARD_ZONES, ArrayList(hazardZones))
        }
        SiagaMotion.launchWithSharedElement(this, intent, sharedView, "transition_evac_title")
    }

    private fun openExternalDirections(point: TitikEvakuasi) {
        val uri = Uri.parse("google.navigation:q=${point.lintang},${point.bujur}")
        val navIntent = Intent(Intent.ACTION_VIEW, uri)
        if (navIntent.resolveActivity(packageManager) != null) {
            startActivity(navIntent)
            return
        }
        val webUri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&destination=${point.lintang},${point.bujur}",
        )
        startActivity(Intent(Intent.ACTION_VIEW, webUri))
    }

    private fun defaultShowcaseEvacPoints(): List<TitikEvakuasi> = listOf(
        TitikEvakuasi(
            id = 501L,
            namaLokasi = "Lapangan Merdeka",
            alamat = "Jl. Jenderal Sudirman, Kec. Bengkalis, Kab. Bengkalis",
            lintang = 1.4754,
            bujur = 102.1147,
            keterangan = "Ikuti jalur utama Jl. Jenderal Sudirman menuju pusat kota.\nGunakan akses gerbang utama di sisi timur lapangan.\nLapor kepada petugas posko setibanya di lokasi.",
            kapasitas = "500 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
        TitikEvakuasi(
            id = 502L,
            namaLokasi = "GOR Perkasa Alam",
            alamat = "Jl. Pramuka, Kec. Bengkalis",
            lintang = 1.4830,
            bujur = 102.1235,
            keterangan = "Akses melalui Jl. Pramuka arah timur.\nArea parkir luas dapat digunakan untuk titik kumpul keluarga.",
            kapasitas = "800 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
        TitikEvakuasi(
            id = 503L,
            namaLokasi = "Aula Kantor Camat Bengkalis",
            alamat = "Jl. Ahmad Yani, Kec. Bengkalis",
            lintang = 1.4875,
            bujur = 102.1290,
            keterangan = "Masuk dari pintu utama kantor camat.\nTersedia pos kesehatan darurat.",
            kapasitas = "250 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
        TitikEvakuasi(
            id = 504L,
            namaLokasi = "Masjid Agung Istiqomah",
            alamat = "Jl. Antara, Kec. Bengkalis",
            lintang = 1.4910,
            bujur = 102.1355,
            keterangan = "Gunakan halaman depan masjid sebagai titik kumpul awal.\nIkuti arahan relawan setempat.",
            kapasitas = "600 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
    )

    private fun defaultShowcaseHazards(): List<TitikRawan> = listOf(
        TitikRawan(
            id = 601L,
            namaLokasi = "Sungai Bengkel",
            jenisAncaman = "Banjir Luapan",
            tingkatRisiko = TingkatRisiko.TINGGI,
            lintang = 1.4788,
            bujur = 102.1168,
            sumberData = "BPBD Kab. Bengkalis",
            tanggalTinjauan = "2026-12-01",
            status = StatusTitikRawan.TERVERIFIKASI,
            isLocalOnly = true,
        ),
        TitikRawan(
            id = 602L,
            namaLokasi = "Jl. Ahmad Yani",
            jenisAncaman = "Genangan Air",
            tingkatRisiko = TingkatRisiko.SEDANG,
            lintang = 1.4810,
            bujur = 102.1190,
            sumberData = "BPBD Kab. Bengkalis",
            tanggalTinjauan = "2026-12-01",
            status = StatusTitikRawan.TERVERIFIKASI,
            isLocalOnly = true,
        ),
    )

    companion object {
        const val EXTRA_EVAC_POINTS = "extra_evac_points"
        const val EXTRA_HAZARD_ZONES = "extra_evac_hazards"
        const val EXTRA_USER_LAT = "extra_evac_user_lat"
        const val EXTRA_USER_LON = "extra_evac_user_lon"
        const val EXTRA_GUEST_MODE = Config.EXTRA_GUEST_MODE

        internal fun formatDistanceKm(km: Double): String {
            return if (km < 1.0) {
                "${(km * 1000).toInt()} m"
            } else {
                String.format(Locale.forLanguageTag("id-ID"), "%.1f km", km)
            }
        }

        internal fun bindVerifiedBadge(
            context: android.content.Context,
            pillContainer: View,
            iconView: ImageView,
            textView: TextView,
            verified: Boolean,
        ) {
            val (bgRes, fgRes, iconRes, labelRes) = if (verified) {
                Quad(
                    R.color.lapormas_badge_done_bg,
                    R.color.lapormas_verified_pill_fg_aa,
                    R.drawable.ic_check_circle_green,
                    R.string.evak_verified_label,
                )
            } else {
                Quad(
                    R.color.lapormas_warning_pill_bg_aa,
                    R.color.lapormas_warning_pill_fg_aa,
                    R.drawable.ic_info_circle_amber,
                    R.string.evak_unverified_label,
                )
            }
            textView.setText(labelRes)
            textView.setTextColor(ContextCompat.getColor(context, fgRes))
            iconView.setImageResource(iconRes)
            val bg = ContextCompat.getDrawable(context, R.drawable.bg_lapormas_badge_status)?.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(ContextCompat.getColor(context, bgRes))
                pillContainer.background = bg
            }
        }

        private data class Quad(val bg: Int, val fg: Int, val icon: Int, val label: Int)
    }
}
