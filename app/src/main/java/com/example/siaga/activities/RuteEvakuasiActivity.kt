package com.example.siaga.activities

import android.content.ActivityNotFoundException
import android.content.Intent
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
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.siaga.R
import com.example.siaga.helpers.LocationHistoryCatalog
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.services.BmkgRepository
import com.example.siaga.views.SiagaDisasterMapView
import com.example.siaga.views.SiagaMapPin
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 1:1 Rute Evakuasi screen displaying interactive route path over SiagaDisasterMapView,
 * distance/walking time metrics strip, collapsible turn-by-turn steps, external Maps
 * deep link, and an interactive destination switcher.
 */
class RuteEvakuasiActivity : AppCompatActivity() {

    private lateinit var rootView: View
    private lateinit var topBar: View
    private lateinit var scrollView: View
    private lateinit var btnBack: ImageButton

    private lateinit var mapView: SiagaDisasterMapView
    private lateinit var destPinPill: TextView
    private lateinit var destTitle: TextView
    private lateinit var verifiedPill: View
    private lateinit var verifiedIcon: ImageView
    private lateinit var verifiedText: TextView

    private lateinit var distanceValue: TextView
    private lateinit var walkingValue: TextView
    private lateinit var updatedValue: TextView

    private lateinit var stepsHeader: View
    private lateinit var stepsChevron: ImageView
    private lateinit var stepsContainer: LinearLayout

    private lateinit var btnOpenMaps: MaterialButton
    private lateinit var btnChangeDest: MaterialButton

    private lateinit var destinationPoint: TitikEvakuasi
    private var allDestinations: List<TitikEvakuasi> = emptyList()
    private var hazardZones: List<TitikRawan> = emptyList()
    private var originLat: Double = 0.0
    private var originLon: Double = 0.0
    private var stepsExpanded: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_rute_evakuasi)

        val passedDest = readDestPoint()
        val passedAll = readAllDestinations()
        hazardZones = readHazardZones()

        val initialDest = passedDest ?: passedAll.firstOrNull()
        if (initialDest == null) {
            finish()
            return
        }
        destinationPoint = initialDest
        allDestinations = if (passedAll.isNotEmpty()) passedAll else listOf(initialDest)

        val sessionLoc = SessionHandler(this).readBmkgLokasi()
        originLat = intent.getDoubleExtra(
            EXTRA_ORIGIN_LAT,
            sessionLoc.latitude ?: (destinationPoint.lintang - 0.008),
        )
        originLon = intent.getDoubleExtra(
            EXTRA_ORIGIN_LON,
            sessionLoc.longitude ?: (destinationPoint.bujur - 0.006),
        )

        bindViews()
        applyWindowInsets()
        bindRouteData()
        setupListeners()
    }

    private fun bindViews() {
        rootView = findViewById(R.id.ruteEvakRoot)
        topBar = findViewById(R.id.ruteEvakTopBar)
        scrollView = findViewById(R.id.ruteEvakScroll)
        btnBack = findViewById(R.id.btnRuteEvakBack)

        mapView = findViewById(R.id.ruteEvakMapView)
        destPinPill = findViewById(R.id.ruteEvakDestPinPill)
        destTitle = findViewById(R.id.ruteEvakDestTitle)
        verifiedPill = findViewById(R.id.ruteEvakVerifiedPill)
        verifiedIcon = findViewById(R.id.ruteEvakVerifiedIcon)
        verifiedText = findViewById(R.id.ruteEvakVerifiedText)

        distanceValue = findViewById(R.id.ruteEvakDistanceValue)
        walkingValue = findViewById(R.id.ruteEvakWalkingValue)
        updatedValue = findViewById(R.id.ruteEvakUpdatedValue)

        stepsHeader = findViewById(R.id.ruteEvakStepsHeader)
        stepsChevron = findViewById(R.id.ruteEvakStepsChevron)
        stepsContainer = findViewById(R.id.ruteEvakStepsContainer)

        btnOpenMaps = findViewById(R.id.btnRuteOpenMaps)
        btnChangeDest = findViewById(R.id.btnRuteChangeDest)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.updatePadding(top = bars.top)
            scrollView.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    private fun bindRouteData() {
        val originPin = SiagaMapPin.UserLocationPin(originLat, originLon, "Posisi Anda")
        val destPin = SiagaMapPin.EvacuationPin(destinationPoint)
        val hazardPins = hazardZones.take(3).map { SiagaMapPin.HazardZonePin(it) }

        mapView.setPins(listOf(originPin, destPin) + hazardPins, selectedKey = destPin.key)
        mapView.setRouteSegment(originLat, originLon, destinationPoint.lintang, destinationPoint.bujur)
        mapView.focusOnAllPinsOrUser()

        destPinPill.text = destinationPoint.namaLokasi
        destTitle.text = destinationPoint.namaLokasi
        InformasiEvakuasiActivity.bindVerifiedBadge(
            context = this,
            pillContainer = verifiedPill,
            iconView = verifiedIcon,
            textView = verifiedText,
            verified = destinationPoint.terverifikasi,
        )

        val distKm = BmkgRepository.haversineKm(
            originLat,
            originLon,
            destinationPoint.lintang,
            destinationPoint.bujur,
        )
        distanceValue.text = formatKm(distKm)
        val walkMinutes = ((distKm / 4.4) * 60.0).roundToInt().coerceAtLeast(3)
        walkingValue.text = getString(R.string.rute_walking_minutes_format, walkMinutes)
        updatedValue.text = SimpleDateFormat("HH.mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())

        val steps = LocationHistoryCatalog.buildRouteSteps(originLat, originLon, destinationPoint)
        stepsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        steps.forEachIndexed { idx, stepText ->
            val row = inflater.inflate(R.layout.item_evakuasi_step, stepsContainer, false)
            row.findViewById<TextView>(R.id.evacStepNumber).text = "${idx + 1}"
            row.findViewById<TextView>(R.id.evacStepText).text = stepText
            stepsContainer.addView(row)
        }
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { finish() }

        stepsHeader.setOnClickListener {
            stepsExpanded = !stepsExpanded
            val rootGroup = (stepsContainer.parent as? android.view.ViewGroup) ?: stepsContainer
            SiagaMotion.toggleSpringAccordion(
                sceneRoot = rootGroup,
                contentView = stepsContainer,
                chevronView = stepsChevron,
                expanded = stepsExpanded,
            )
        }

        btnOpenMaps.setOnClickListener { openExternalDirections(destinationPoint) }
        btnChangeDest.setOnClickListener { showChangeDestinationDialog() }
    }

    private fun showChangeDestinationDialog() {
        val sortedPool = allDestinations
            .sortedBy { BmkgRepository.haversineKm(originLat, originLon, it.lintang, it.bujur) }
        if (sortedPool.size <= 1) {
            val emptyDlg = AlertDialog.Builder(this)
                .setTitle(R.string.rute_change_destination_title)
                .setMessage("${destinationPoint.namaLokasi} saat ini adalah satu-satunya tujuan evakuasi terdekat.")
                .setPositiveButton(R.string.detail_btn_close, null)
                .create()
            SiagaMotion.showDialogAsymmetric(emptyDlg)
            return
        }

        val labels = sortedPool.map { pt ->
            val km = BmkgRepository.haversineKm(originLat, originLon, pt.lintang, pt.bujur)
            "${pt.namaLokasi} (${formatKm(km)})"
        }.toTypedArray()

        val pickDlg = AlertDialog.Builder(this)
            .setTitle(R.string.rute_change_destination_title)
            .setItems(labels) { _, which ->
                destinationPoint = sortedPool[which]
                bindRouteData()
            }
            .setNegativeButton(R.string.form_btn_cancel, null)
            .create()
        SiagaMotion.showDialogAsymmetric(pickDlg)
    }

    private fun openExternalDirections(point: TitikEvakuasi) {
        val navIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("google.navigation:q=${point.lintang},${point.bujur}"),
        )
        try {
            if (navIntent.resolveActivity(packageManager) != null) {
                startActivity(navIntent)
            } else {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${point.lintang},${point.bujur}"),
                    ),
                )
            }
        } catch (_: ActivityNotFoundException) {
            val dlg = AlertDialog.Builder(this)
                .setTitle(R.string.rute_evak_title)
                .setMessage("Tidak ditemukan aplikasi peta di perangkat untuk navigasi eksternal.")
                .setPositiveButton(R.string.detail_btn_close, null)
                .create()
            SiagaMotion.showDialogAsymmetric(dlg)
        }
    }

    private fun formatKm(km: Double): String = if (km < 1.0) {
        String.format(Locale.forLanguageTag("id-ID"), "%.0f m", km * 1000.0)
    } else {
        String.format(Locale.forLanguageTag("id-ID"), "%.1f km", km)
    }

    @Suppress("DEPRECATION")
    private fun readDestPoint(): TitikEvakuasi? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_DEST_POINT, TitikEvakuasi::class.java)
        } else {
            intent.getSerializableExtra(EXTRA_DEST_POINT) as? TitikEvakuasi
        }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readAllDestinations(): List<TitikEvakuasi> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (intent.getSerializableExtra(EXTRA_ALL_DESTINATIONS, ArrayList::class.java) as? ArrayList<TitikEvakuasi>).orEmpty()
        } else {
            (intent.getSerializableExtra(EXTRA_ALL_DESTINATIONS) as? ArrayList<TitikEvakuasi>).orEmpty()
        }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readHazardZones(): List<TitikRawan> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (intent.getSerializableExtra(EXTRA_HAZARD_ZONES, ArrayList::class.java) as? ArrayList<TitikRawan>).orEmpty()
        } else {
            (intent.getSerializableExtra(EXTRA_HAZARD_ZONES) as? ArrayList<TitikRawan>).orEmpty()
        }

    companion object {
        const val EXTRA_DEST_POINT = "extra_rute_dest_point"
        const val EXTRA_ALL_DESTINATIONS = "extra_rute_all_destinations"
        const val EXTRA_HAZARD_ZONES = "extra_rute_hazard_zones"
        const val EXTRA_ORIGIN_LAT = "extra_rute_origin_lat"
        const val EXTRA_ORIGIN_LON = "extra_rute_origin_lon"
    }
}
