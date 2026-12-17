package com.example.siaga.activities

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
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
import com.example.siaga.helpers.EarlyWarningEvaluator
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.views.SiagaDisasterMapView
import com.example.siaga.views.SiagaMapPin
import com.google.android.material.button.MaterialButton
import java.util.Locale

class DetailEvakuasiActivity : AppCompatActivity() {

    private lateinit var detailEvacRoot: View
    private lateinit var detailEvacTopBar: View
    private lateinit var detailEvacScrollView: View
    private lateinit var detailEvacBottomBar: View
    private lateinit var btnDetailEvacBack: ImageButton
    private lateinit var detailEvacMapPreview: SiagaDisasterMapView
    private lateinit var detailEvacName: TextView
    private lateinit var detailEvacVerifiedPill: View
    private lateinit var detailEvacVerifiedIcon: ImageView
    private lateinit var detailEvacVerifiedText: TextView
    private lateinit var detailEvacAddress: TextView
    private lateinit var detailEvacCoords: TextView
    private lateinit var detailEvacMetaStatus: TextView
    private lateinit var detailEvacStepsContainer: LinearLayout
    private lateinit var detailEvacHazardsContainer: LinearLayout
    private lateinit var detailEvacHazardsEmpty: View
    private lateinit var btnDetailEvacRoute: MaterialButton
    private lateinit var btnDetailEvacOpenMaps: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_detail_evakuasi)

        val point = readEvacPoint()
        if (point == null) {
            finish()
            return
        }
        val hazards = readHazardZones()

        bindViews()
        applyWindowInsets()
        bindPoint(point, hazards)
    }

    @Suppress("DEPRECATION")
    private fun readEvacPoint(): TitikEvakuasi? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_EVAC_POINT, TitikEvakuasi::class.java)
        } else {
            intent.getSerializableExtra(EXTRA_EVAC_POINT) as? TitikEvakuasi
        }
    }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readHazardZones(): List<TitikRawan> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_HAZARD_ZONES, ArrayList::class.java) as? ArrayList<TitikRawan>
        } else {
            intent.getSerializableExtra(EXTRA_HAZARD_ZONES) as? ArrayList<TitikRawan>
        }.orEmpty()
    }

    private fun bindViews() {
        detailEvacRoot = findViewById(R.id.detailEvacRoot)
        detailEvacTopBar = findViewById(R.id.detailEvacTopBar)
        detailEvacScrollView = findViewById(R.id.detailEvacScrollView)
        detailEvacBottomBar = findViewById(R.id.detailEvacBottomBar)
        btnDetailEvacBack = findViewById(R.id.btnDetailEvacBack)
        detailEvacMapPreview = findViewById(R.id.detailEvacMapPreview)
        detailEvacName = findViewById(R.id.detailEvacName)
        detailEvacVerifiedPill = findViewById(R.id.detailEvacVerifiedPill)
        detailEvacVerifiedIcon = findViewById(R.id.detailEvacVerifiedIcon)
        detailEvacVerifiedText = findViewById(R.id.detailEvacVerifiedText)
        detailEvacAddress = findViewById(R.id.detailEvacAddress)
        detailEvacCoords = findViewById(R.id.detailEvacCoords)
        detailEvacMetaStatus = findViewById(R.id.detailEvacMetaStatus)
        detailEvacStepsContainer = findViewById(R.id.detailEvacStepsContainer)
        detailEvacHazardsContainer = findViewById(R.id.detailEvacHazardsContainer)
        detailEvacHazardsEmpty = findViewById(R.id.detailEvacHazardsEmpty)
        btnDetailEvacRoute = findViewById(R.id.btnDetailEvacRoute)
        btnDetailEvacOpenMaps = findViewById(R.id.btnDetailEvacOpenMaps)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(detailEvacRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            detailEvacTopBar.updatePadding(top = bars.top)
            detailEvacBottomBar.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindPoint(point: TitikEvakuasi, hazards: List<TitikRawan>) {
        btnDetailEvacBack.setOnClickListener { finish() }

        detailEvacMapPreview.setPins(
            listOf(SiagaMapPin.EvacuationPin(point)),
            selectedKey = "evak_${point.id}",
        )
        detailEvacMapPreview.focusOnCoordinate(point.lintang, point.bujur, zoom = 11f)
        detailEvacMapPreview.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }

        detailEvacName.text = point.namaLokasi
        SiagaMotion.bindIncomingSharedElement(this, detailEvacName)
        InformasiEvakuasiActivity.bindVerifiedBadge(
            context = this,
            pillContainer = detailEvacVerifiedPill,
            iconView = detailEvacVerifiedIcon,
            textView = detailEvacVerifiedText,
            verified = point.terverifikasi,
        )
        detailEvacAddress.text = point.alamat
        detailEvacCoords.text = String.format(Locale.US, "%.4f, %.4f", point.lintang, point.bujur)
        detailEvacMetaStatus.text = point.kapasitas?.takeIf { it.isNotBlank() }?.let {
            "Kapasitas: $it"
        } ?: getString(R.string.evak_status_ready)

        renderSteps(point)
        renderNearbyHazards(point, hazards)

        btnDetailEvacRoute.setOnClickListener {
            val intent = Intent(this, RuteEvakuasiActivity::class.java).apply {
                putExtra(RuteEvakuasiActivity.EXTRA_DEST_POINT, point)
                putExtra(RuteEvakuasiActivity.EXTRA_HAZARD_ZONES, ArrayList(hazards))
            }
            startActivity(intent)
        }
        btnDetailEvacOpenMaps.setOnClickListener { openExternalPlace(point) }
    }

    private fun renderSteps(point: TitikEvakuasi) {
        detailEvacStepsContainer.removeAllViews()
        val parsedSteps = point.keterangan
            .split("\n", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty {
                listOf(
                    "Gunakan akses jalan utama terdekat yang aman menuju ${point.namaLokasi}.",
                    "Hindari area genangan tinggi atau tiang listrik saat menuju titik kumpul.",
                    "Lapor kepada petugas atau relawan posko setibanya di lokasi.",
                )
            }

        val inflater = LayoutInflater.from(this)
        parsedSteps.forEachIndexed { idx, stepText ->
            val row = inflater.inflate(R.layout.item_evakuasi_step, detailEvacStepsContainer, false)
            row.findViewById<TextView>(R.id.evacStepNumber).text = "${idx + 1}"
            row.findViewById<TextView>(R.id.evacStepText).text = stepText
            detailEvacStepsContainer.addView(row)
        }
        SiagaMotion.staggerRevealChildren(detailEvacStepsContainer)
    }

    private fun renderNearbyHazards(point: TitikEvakuasi, hazards: List<TitikRawan>) {
        detailEvacHazardsContainer.removeAllViews()
        val nearby = hazards
            .map { zone ->
                zone to EarlyWarningEvaluator.haversineKm(point.lintang, point.bujur, zone.lintang, zone.bujur)
            }
            .filter { (_, km) -> km <= 10.0 }
            .sortedBy { (_, km) -> km }
            .take(5)

        if (nearby.isEmpty()) {
            detailEvacHazardsEmpty.visibility = View.VISIBLE
            return
        }
        detailEvacHazardsEmpty.visibility = View.GONE
        val inflater = LayoutInflater.from(this)

        for ((zone, km) in nearby) {
            val row = inflater.inflate(R.layout.item_evakuasi_hazard_row, detailEvacHazardsContainer, false)
            row.findViewById<TextView>(R.id.hazardItemName).text = zone.namaLokasi
            row.findViewById<TextView>(R.id.hazardItemDistance).text =
                InformasiEvakuasiActivity.formatDistanceKm(km)

            val pill = row.findViewById<View>(R.id.hazardItemRiskPill)
            val icon = row.findViewById<ImageView>(R.id.hazardItemRiskIcon)
            val text = row.findViewById<TextView>(R.id.hazardItemRiskText)

            val (bgRes, fgRes, labelRes) = when (zone.tingkatRisiko) {
                TingkatRisiko.TINGGI -> Triple(
                    R.color.lapormas_detail_rejected_bg,
                    R.color.lapormas_detail_rejected_fg,
                    R.string.evak_risk_high,
                )
                TingkatRisiko.SEDANG -> Triple(
                    R.color.lapormas_warning_pill_bg_aa,
                    R.color.lapormas_warning_pill_fg_aa,
                    R.string.evak_risk_medium,
                )
                TingkatRisiko.RENDAH -> Triple(
                    R.color.lapormas_badge_done_bg,
                    R.color.lapormas_verified_pill_fg_aa,
                    R.string.evak_risk_low,
                )
            }
            text.setText(labelRes)
            text.setTextColor(ContextCompat.getColor(this, fgRes))
            icon.setImageResource(R.drawable.ic_alert_triangle)
            icon.setColorFilter(ContextCompat.getColor(this, fgRes))
            val bg = ContextCompat.getDrawable(this, R.drawable.bg_lapormas_badge_status)?.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(ContextCompat.getColor(this, bgRes))
                pill.background = bg
            }
            detailEvacHazardsContainer.addView(row)
        }
    }

    private fun openExternalDirections(point: TitikEvakuasi) {
        val uri = Uri.parse("google.navigation:q=${point.lintang},${point.bujur}")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            val webUri = Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=${point.lintang},${point.bujur}",
            )
            startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }

    private fun openExternalPlace(point: TitikEvakuasi) {
        val encoded = Uri.encode(point.namaLokasi)
        val uri = Uri.parse("geo:${point.lintang},${point.bujur}?q=${point.lintang},${point.bujur}($encoded)")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${point.lintang},${point.bujur}")
            startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }

    companion object {
        const val EXTRA_EVAC_POINT = "extra_detail_evac_point"
        const val EXTRA_HAZARD_ZONES = "extra_detail_evac_hazards"
    }
}
