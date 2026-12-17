package com.example.siaga.activities

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.siaga.R
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.PeringatanDini
import com.example.siaga.models.StatusLaporan
import com.example.siaga.views.SiagaDisasterMapView
import com.example.siaga.views.SiagaMapPin
import com.google.android.material.button.MaterialButton

class DetailPeringatanActivity : AppCompatActivity() {

    private lateinit var detailWarningRoot: View
    private lateinit var detailWarningTopBar: View
    private lateinit var detailWarningScrollView: View
    private lateinit var btnDetailWarningBack: ImageButton
    private lateinit var detailWarningBadgePill: View
    private lateinit var detailWarningBadgeIcon: ImageView
    private lateinit var detailWarningBadgeText: TextView
    private lateinit var detailWarningTitle: TextView
    private lateinit var detailWarningValidity: TextView
    private lateinit var detailWarningLocation: TextView
    private lateinit var detailWarningMapPreview: SiagaDisasterMapView
    private lateinit var detailWarningBody: TextView
    private lateinit var detailWarningSource: TextView
    private lateinit var btnWarningCreateReport: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_detail_peringatan)

        val warning = readPassedWarning()
        if (warning == null) {
            finish()
            return
        }

        bindViews()
        applyWindowInsets()
        SiagaMotion.bindIncomingSharedElement(this, detailWarningTitle)
        bindWarning(warning)
    }

    @Suppress("DEPRECATION")
    private fun readPassedWarning(): PeringatanDini? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_WARNING, PeringatanDini::class.java)
        } else {
            intent.getSerializableExtra(EXTRA_WARNING) as? PeringatanDini
        }
    }

    private fun bindViews() {
        detailWarningRoot = findViewById(R.id.detailWarningRoot)
        detailWarningTopBar = findViewById(R.id.detailWarningTopBar)
        detailWarningScrollView = findViewById(R.id.detailWarningScrollView)
        btnDetailWarningBack = findViewById(R.id.btnDetailWarningBack)
        detailWarningBadgePill = findViewById(R.id.detailWarningBadgePill)
        detailWarningBadgeIcon = findViewById(R.id.detailWarningBadgeIcon)
        detailWarningBadgeText = findViewById(R.id.detailWarningBadgeText)
        detailWarningTitle = findViewById(R.id.detailWarningTitle)
        detailWarningValidity = findViewById(R.id.detailWarningValidity)
        detailWarningLocation = findViewById(R.id.detailWarningLocation)
        detailWarningMapPreview = findViewById(R.id.detailWarningMapPreview)
        detailWarningBody = findViewById(R.id.detailWarningBody)
        detailWarningSource = findViewById(R.id.detailWarningSource)
        btnWarningCreateReport = findViewById(R.id.btnWarningCreateReport)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(detailWarningRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            detailWarningTopBar.updatePadding(top = bars.top)
            detailWarningScrollView.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindWarning(warning: PeringatanDini) {
        btnDetailWarningBack.setOnClickListener { finish() }

        PeringatanDiniActivity.bindWarningLevelBadge(
            context = this,
            pillContainer = detailWarningBadgePill,
            iconView = detailWarningBadgeIcon,
            labelView = detailWarningBadgeText,
            level = warning.tingkat,
        )

        detailWarningTitle.text = warning.jenisBahaya

        val rangeText = warning.riwayatPerubahan.firstOrNull()
            ?.takeIf { it.contains("-") || it.length > 10 }
            ?: warning.masaBerlaku
        detailWarningValidity.text = if (rangeText.startsWith("Berlaku", ignoreCase = true)) {
            rangeText
        } else {
            getString(R.string.peringatan_valid_prefix_format, rangeText)
        }
        detailWarningLocation.text = warning.wilayahSasaran

        val lat = intent.getDoubleExtra(EXTRA_LAT, Config.DEFAULT_LOKASI.latitude ?: -6.164721)
        val lon = intent.getDoubleExtra(EXTRA_LON, Config.DEFAULT_LOKASI.longitude ?: 106.845384)
        detailWarningMapPreview.setPins(
            listOf(
                SiagaMapPin.IncidentPin(
                    reportId = 0L,
                    title = warning.jenisBahaya,
                    category = warning.jenisBahaya,
                    status = StatusLaporan.DIPROSES,
                    locationName = warning.wilayahSasaran,
                    latitude = lat,
                    longitude = lon,
                ),
            ),
            selectedKey = "incident_0",
        )
        detailWarningMapPreview.focusOnCoordinate(lat, lon, zoom = 9.0f)
        detailWarningMapPreview.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }

        val combinedBody = buildString {
            append(warning.pesan.trim())
            if (warning.saranKewaspadaan.isNotBlank()) {
                if (!endsWith(".")) append(".")
                append(" ")
                append(warning.saranKewaspadaan.trim())
            }
        }
        detailWarningBody.text = combinedBody

        val publishedTime = warning.riwayatPerubahan.getOrNull(1)?.trim()
            ?: warning.riwayatPerubahan.lastOrNull()?.trim()
        detailWarningSource.text = if (!publishedTime.isNullOrBlank() && publishedTime != rangeText) {
            getString(R.string.peringatan_source_published_format, warning.sumber, publishedTime)
        } else {
            "Sumber: ${warning.sumber}"
        }

        btnWarningCreateReport.setOnClickListener {
            val resultIntent = Intent().apply {
                putExtra(PeringatanDiniActivity.EXTRA_ACTION, PeringatanDiniActivity.ACTION_CREATE_REPORT)
                putExtra(Config.EXTRA_PRESELECTED_CATEGORY, inferCategoryHint(warning.jenisBahaya))
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }
    }

    private fun inferCategoryHint(hazard: String): String {
        val lower = hazard.lowercase()
        return when {
            lower.contains("banjir") || lower.contains("genangan") || lower.contains("hujan") -> "Banjir"
            lower.contains("gempa") -> "Gempa Bumi"
            lower.contains("longsor") -> "Tanah Longsor"
            lower.contains("angin") || lower.contains("pohon") -> "Angin Puting Beliung"
            lower.contains("bakar") || lower.contains("api") -> "Kebakaran"
            lower.contains("erupsi") || lower.contains("gunung") -> "Erupsi Gunung Api"
            else -> "Lainnya"
        }
    }

    companion object {
        const val EXTRA_WARNING = "extra_detail_warning"
        const val EXTRA_LAT = "extra_detail_warning_lat"
        const val EXTRA_LON = "extra_detail_warning_lon"
    }
}
