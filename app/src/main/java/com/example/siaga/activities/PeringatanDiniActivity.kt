package com.example.siaga.activities

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.siaga.R
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.PeringatanDini
import com.example.siaga.models.TingkatPeringatan
import com.google.android.material.button.MaterialButton

class PeringatanDiniActivity : AppCompatActivity() {

    private enum class WarningFilter {
        ALL,
        WASPADA,
        SIAGA,
        AWAS,
    }

    private lateinit var peringatanRoot: View
    private lateinit var peringatanTopBar: View
    private lateinit var peringatanScrollView: View
    private lateinit var btnPeringatanBack: ImageButton
    private lateinit var chipWarningAll: TextView
    private lateinit var chipWarningWaspada: TextView
    private lateinit var chipWarningSiaga: TextView
    private lateinit var chipWarningAwas: TextView
    private lateinit var peringatanCardsContainer: LinearLayout
    private lateinit var peringatanEmptyCard: View

    private var allWarnings: List<PeringatanDini> = emptyList()
    private var activeFilter: WarningFilter = WarningFilter.ALL
    private var centerLat: Double = Config.DEFAULT_LOKASI.latitude ?: -6.164721
    private var centerLon: Double = Config.DEFAULT_LOKASI.longitude ?: 106.845384

    private val detailWarningLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            setResult(RESULT_OK, result.data)
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_peringatan_dini)

        bindViews()
        applyWindowInsets()
        readExtras()
        setupListeners()
        selectFilter(WarningFilter.ALL)
    }

    private fun bindViews() {
        peringatanRoot = findViewById(R.id.peringatanRoot)
        peringatanTopBar = findViewById(R.id.peringatanTopBar)
        peringatanScrollView = findViewById(R.id.peringatanScrollView)
        btnPeringatanBack = findViewById(R.id.btnPeringatanBack)
        chipWarningAll = findViewById(R.id.chipWarningAll)
        chipWarningWaspada = findViewById(R.id.chipWarningWaspada)
        chipWarningSiaga = findViewById(R.id.chipWarningSiaga)
        chipWarningAwas = findViewById(R.id.chipWarningAwas)
        peringatanCardsContainer = findViewById(R.id.peringatanCardsContainer)
        peringatanEmptyCard = findViewById(R.id.peringatanEmptyCard)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(peringatanRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            peringatanTopBar.updatePadding(top = bars.top)
            peringatanScrollView.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readExtras() {
        val passed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_WARNINGS, ArrayList::class.java) as? ArrayList<PeringatanDini>
        } else {
            intent.getSerializableExtra(EXTRA_WARNINGS) as? ArrayList<PeringatanDini>
        }.orEmpty()

        val isGuestMode = intent.getBooleanExtra(EXTRA_GUEST_MODE, false)
        centerLat = intent.getDoubleExtra(EXTRA_LAT, Config.DEFAULT_LOKASI.latitude ?: -6.164721)
        centerLon = intent.getDoubleExtra(EXTRA_LON, Config.DEFAULT_LOKASI.longitude ?: 106.845384)

        allWarnings = if (passed.isNotEmpty()) {
            passed
        } else if (isGuestMode) {
            defaultShowcaseWarnings()
        } else {
            emptyList()
        }
    }

    private fun setupListeners() {
        btnPeringatanBack.setOnClickListener { finish() }
        chipWarningAll.setOnClickListener { selectFilter(WarningFilter.ALL) }
        chipWarningWaspada.setOnClickListener { selectFilter(WarningFilter.WASPADA) }
        chipWarningSiaga.setOnClickListener { selectFilter(WarningFilter.SIAGA) }
        chipWarningAwas.setOnClickListener { selectFilter(WarningFilter.AWAS) }
    }

    private fun selectFilter(filter: WarningFilter) {
        activeFilter = filter
        val chipMap = listOf(
            WarningFilter.ALL to chipWarningAll,
            WarningFilter.WASPADA to chipWarningWaspada,
            WarningFilter.SIAGA to chipWarningSiaga,
            WarningFilter.AWAS to chipWarningAwas,
        )
        val white = ContextCompat.getColor(this, R.color.white)
        val primaryInk = ContextCompat.getColor(this, R.color.lapormas_ink_primary)

        chipMap.forEach { (key, chip) ->
            val selected = key == filter
            chip.setBackgroundResource(
                if (selected) R.drawable.bg_peringatan_chip_selected else R.drawable.bg_peringatan_chip_unselected,
            )
            chip.setTextColor(if (selected) white else primaryInk)
            chip.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            if (selected) {
                SiagaMotion.springPop(chip)
            }
        }

        (peringatanCardsContainer.parent as? android.view.ViewGroup)?.let {
            SiagaMotion.beginSmoothReflow(it)
        }

        val filtered = when (filter) {
            WarningFilter.ALL -> allWarnings
            WarningFilter.WASPADA -> allWarnings.filter { it.tingkat == TingkatPeringatan.INFO }
            WarningFilter.SIAGA -> allWarnings.filter { it.tingkat == TingkatPeringatan.SIAGA }
            WarningFilter.AWAS -> allWarnings.filter { it.tingkat == TingkatPeringatan.AWAS }
        }
        renderWarnings(filtered)
    }

    private fun renderWarnings(items: List<PeringatanDini>) {
        peringatanCardsContainer.removeAllViews()
        if (items.isEmpty()) {
            peringatanEmptyCard.visibility = View.VISIBLE
            return
        }
        peringatanEmptyCard.visibility = View.GONE
        val inflater = LayoutInflater.from(this)

        for (warning in items) {
            val card = inflater.inflate(R.layout.item_peringatan_card, peringatanCardsContainer, false)
            val badgePill = card.findViewById<View>(R.id.itemWarningBadgePill)
            val badgeIcon = card.findViewById<ImageView>(R.id.itemWarningBadgeIcon)
            val badgeText = card.findViewById<TextView>(R.id.itemWarningBadgeText)
            val titleView = card.findViewById<TextView>(R.id.itemWarningTitle)
            val locationView = card.findViewById<TextView>(R.id.itemWarningLocation)
            val validityView = card.findViewById<TextView>(R.id.itemWarningValidity)
            val sourceView = card.findViewById<TextView>(R.id.itemWarningSource)

            bindWarningLevelBadge(this, badgePill, badgeIcon, badgeText, warning.tingkat)
            titleView.text = warning.jenisBahaya
            locationView.text = warning.wilayahSasaran

            val validityRaw = warning.masaBerlaku.trim()
            validityView.text = if (validityRaw.startsWith("Berlaku", ignoreCase = true)) {
                validityRaw
            } else {
                getString(R.string.peringatan_valid_until_format, validityRaw)
            }

            val updatedSuffix = warning.riwayatPerubahan.lastOrNull()?.trim()
            sourceView.text = if (!updatedSuffix.isNullOrBlank()) {
                getString(R.string.peringatan_source_updated_format, warning.sumber, updatedSuffix)
            } else {
                "Sumber: ${warning.sumber}"
            }

            card.setOnClickListener {
                val detailIntent = Intent(this, DetailPeringatanActivity::class.java).apply {
                    putExtra(DetailPeringatanActivity.EXTRA_WARNING, warning)
                    putExtra(DetailPeringatanActivity.EXTRA_LAT, centerLat)
                    putExtra(DetailPeringatanActivity.EXTRA_LON, centerLon)
                }
                SiagaMotion.launchWithSharedElement(
                    activity = this,
                    intent = detailIntent,
                    sharedView = titleView,
                    transitionName = "transition_warning_title",
                    launcher = detailWarningLauncher,
                )
            }
            peringatanCardsContainer.addView(card)
        }
        SiagaMotion.staggerRevealChildren(peringatanCardsContainer)
    }

    private fun defaultShowcaseWarnings(): List<PeringatanDini> = listOf(
        PeringatanDini(
            id = "showcase_siaga_1",
            jenisBahaya = "Hujan Lebat dan Angin Kencang",
            wilayahSasaran = "Kec. Bengkalis dan sekitarnya",
            tingkat = TingkatPeringatan.SIAGA,
            pesan = "Potensi hujan dengan intensitas lebat disertai angin kencang berisiko menyebabkan genangan air, pohon tumbang, dan jarak pandang terbatas.",
            saranKewaspadaan = "Hindari melintasi jalan rawan banjir, amankan barang-barang di luar ruangan yang mudah terbawa angin, serta tetap waspada terhadap perubahan cuaca di sekitar Anda.",
            masaBerlaku = "18.00 WIB",
            sumber = "Layanan Data Cuaca",
            isOtomatis = true,
            riwayatPerubahan = listOf("05 Des 2026, 08.00 - 18.00 WIB", "07.45 WIB", "10.30 WIB"),
            isLocalOnly = true,
        ),
        PeringatanDini(
            id = "showcase_waspada_2",
            jenisBahaya = "Potensi Genangan Air di Wilayah Pesisir",
            wilayahSasaran = "Kec. Bantan dan sekitarnya",
            tingkat = TingkatPeringatan.INFO,
            pesan = "Pasang air laut disertai hujan ringan berpotensi menimbulkan genangan di area pesisir dan jalan rendah.",
            saranKewaspadaan = "Pantau ketinggian air di sekitar pemukiman dan siapkan jalur evakuasi mandiri jika air mulai meningkat.",
            masaBerlaku = "21.00 WIB",
            sumber = "Layanan Data Cuaca",
            isOtomatis = true,
            riwayatPerubahan = listOf("09.15 WIB"),
            isLocalOnly = true,
        ),
        PeringatanDini(
            id = "showcase_awas_3",
            jenisBahaya = "Cuaca Ekstrem & Angin Kencang",
            wilayahSasaran = "Kab. Bengkalis bagian Barat",
            tingkat = TingkatPeringatan.AWAS,
            pesan = "Kecepatan angin meningkat signifikan disertai potensi hujan ekstrem di wilayah barat.",
            saranKewaspadaan = "Tunda perjalanan luar ruang yang tidak mendesak dan hindari berteduh di bawah pohon atau papan reklame.",
            masaBerlaku = "16.00 WIB",
            sumber = "Layanan Data Cuaca",
            isOtomatis = true,
            riwayatPerubahan = listOf("08.00 WIB"),
            isLocalOnly = true,
        ),
    )

    companion object {
        const val EXTRA_WARNINGS = "extra_peringatan_list"
        const val EXTRA_LAT = "extra_peringatan_lat"
        const val EXTRA_LON = "extra_peringatan_lon"
        const val EXTRA_GUEST_MODE = Config.EXTRA_GUEST_MODE

        const val EXTRA_ACTION = "extra_peringatan_action"
        const val ACTION_CREATE_REPORT = "action_peringatan_create_report"

        internal fun bindWarningLevelBadge(
            context: android.content.Context,
            pillContainer: View,
            iconView: ImageView,
            labelView: TextView,
            level: TingkatPeringatan,
        ) {
            val (bgRes, fgRes, iconRes) = when (level) {
                TingkatPeringatan.SIAGA -> Triple(
                    R.color.lapormas_warning_pill_bg_aa,
                    R.color.lapormas_warning_pill_fg_aa,
                    R.drawable.ic_alert_triangle,
                )
                TingkatPeringatan.INFO -> Triple(
                    R.color.lapormas_warning_pill_bg_aa,
                    R.color.lapormas_warning_pill_fg_aa,
                    R.drawable.ic_info_circle_amber,
                )
                TingkatPeringatan.AWAS -> Triple(
                    R.color.lapormas_detail_rejected_bg,
                    R.color.lapormas_detail_rejected_fg,
                    R.drawable.ic_close_circle_red,
                )
            }
            labelView.text = level.label
            labelView.setTextColor(ContextCompat.getColor(context, fgRes))
            iconView.setImageResource(iconRes)
            if (level == TingkatPeringatan.SIAGA || level == TingkatPeringatan.INFO) {
                iconView.setColorFilter(ContextCompat.getColor(context, fgRes))
            } else {
                iconView.clearColorFilter()
            }
            val bg = ContextCompat.getDrawable(context, R.drawable.bg_lapormas_badge_status)?.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(ContextCompat.getColor(context, bgRes))
                pillContainer.background = bg
            }
        }
    }
}
