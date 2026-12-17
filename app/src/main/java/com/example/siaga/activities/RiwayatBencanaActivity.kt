package com.example.siaga.activities

import android.content.Intent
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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.siaga.R
import com.example.siaga.adapters.LaporanAdapter
import com.example.siaga.helpers.DisasterDetailRecord
import com.example.siaga.helpers.DisasterHistoryFilterState
import com.example.siaga.helpers.LocationHistoryCatalog
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.ApiResult
import com.example.siaga.models.RiwayatBencanaItem
import com.example.siaga.services.BmkgRepository
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.slider.RangeSlider
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

/**
 * 1:1 Riwayat Bencana screen displaying live BMKG/PetaBencana/USGS + historical Indonesian
 * disaster events, interactive active filter summary, and the 1:1 Filter Bottom Sheet
 * (Rentang Tahun slider + inputs, multi-select Jenis Bencana chips, Sumber Pemerintah toggle).
 */
class RiwayatBencanaActivity : AppCompatActivity() {

    private lateinit var bmkgRepository: BmkgRepository
    private lateinit var rootView: View
    private lateinit var topBar: View
    private lateinit var scrollView: View
    private lateinit var btnBack: ImageButton
    private lateinit var btnFilterIcon: ImageButton
    private lateinit var countLabel: TextView
    private lateinit var btnFilterPill: View
    private lateinit var filterPillText: TextView
    private lateinit var cardsContainer: LinearLayout

    private var allArchiveRecords: List<DisasterDetailRecord> = emptyList()
    private var filterState = DisasterHistoryFilterState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_riwayat_bencana)

        bmkgRepository = BmkgRepository(weatherDiskCache = SessionHandler(this))
        val passedLive = readLiveHistoryExtras()
        allArchiveRecords = LocationHistoryCatalog.buildNationalDisasterArchive(passedLive)

        bindViews()
        applyWindowInsets()
        setupListeners()
        renderFilteredList()

        if (passedLive.isEmpty()) {
            loadLiveDisasterFeeds()
        }
    }

    private fun bindViews() {
        rootView = findViewById(R.id.riwayatBencanaRoot)
        topBar = findViewById(R.id.riwayatBencanaTopBar)
        scrollView = findViewById(R.id.riwayatBencanaScroll)
        btnBack = findViewById(R.id.btnRiwayatBencanaBack)
        btnFilterIcon = findViewById(R.id.btnRiwayatBencanaFilterIcon)
        countLabel = findViewById(R.id.riwayatBencanaCountLabel)
        btnFilterPill = findViewById(R.id.btnRiwayatBencanaFilterPill)
        filterPillText = findViewById(R.id.riwayatBencanaFilterPillText)
        cardsContainer = findViewById(R.id.riwayatBencanaCardsContainer)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.updatePadding(top = bars.top)
            scrollView.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    private fun setupListeners() {
        btnBack.setOnClickListener { finish() }
        btnFilterIcon.setOnClickListener { openFilterBottomSheet() }
        btnFilterPill.setOnClickListener { openFilterBottomSheet() }
    }

    private fun loadLiveDisasterFeeds() {
        lifecycleScope.launch {
            val res = bmkgRepository.fetchDisasterHistory(forceRefresh = false)
            if (res is ApiResult.Success && res.data.isNotEmpty()) {
                allArchiveRecords = LocationHistoryCatalog.buildNationalDisasterArchive(res.data)
                renderFilteredList()
            }
        }
    }

    private fun renderFilteredList() {
        val visibleRecords = LocationHistoryCatalog.filterDisasterArchive(allArchiveRecords, filterState)
        (cardsContainer.parent as? android.view.ViewGroup)?.let {
            SiagaMotion.beginSmoothReflow(it)
        }
        SiagaMotion.rollInt(countLabel, visibleRecords.size) {
            getString(R.string.riwayat_showing_count_format, it)
        }

        val activeCount = filterState.activeFilterCount()
        filterPillText.text = if (activeCount > 0) {
            getString(R.string.riwayat_active_filters_format, activeCount)
        } else {
            getString(R.string.riwayat_no_active_filters)
        }

        cardsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        visibleRecords.forEach { rec ->
            val card = inflater.inflate(R.layout.item_riwayat_bencana_list_card, cardsContainer, false)
            val iconView = card.findViewById<ImageView>(R.id.riwayatBencanaCardIcon)
            val titleView = card.findViewById<TextView>(R.id.riwayatBencanaCardTitle)
            val metaView = card.findViewById<TextView>(R.id.riwayatBencanaCardMeta)
            val sourceView = card.findViewById<TextView>(R.id.riwayatBencanaCardSource)

            iconView.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(rec.category))
            titleView.text = rec.title
            metaView.text = "${rec.dateLabel} \u00B7 ${rec.locationLabel}"
            sourceView.text = rec.sourceLabel

            card.setOnClickListener {
                val intent = Intent(this, DetailBencanaActivity::class.java).apply {
                    putExtra(DetailBencanaActivity.EXTRA_RECORD, rec)
                    putExtra(DetailBencanaActivity.EXTRA_ARCHIVE, ArrayList(allArchiveRecords))
                }
                SiagaMotion.launchWithSharedElement(this, intent, titleView, "transition_disaster_title")
            }
            cardsContainer.addView(card)
        }
        SiagaMotion.staggerRevealChildren(cardsContainer)
    }

    private fun openFilterBottomSheet() {
        val dialog = BottomSheetDialog(this)
        val sheetView = LayoutInflater.from(this).inflate(R.layout.dialog_filter_riwayat, null)
        dialog.setContentView(sheetView)

        val btnClose = sheetView.findViewById<View>(R.id.btnFilterClose)
        val rangeLabel = sheetView.findViewById<TextView>(R.id.filterYearRangeLabel)
        val rangeSlider = sheetView.findViewById<RangeSlider>(R.id.filterYearRangeSlider)
        val fromInput = sheetView.findViewById<TextInputEditText>(R.id.filterYearFromInput)
        val toInput = sheetView.findViewById<TextInputEditText>(R.id.filterYearToInput)

        val chipPairs = listOf(
            sheetView.findViewById<Chip>(R.id.filterChipBanjir) to "Banjir",
            sheetView.findViewById<Chip>(R.id.filterChipGempa) to "Gempa Bumi",
            sheetView.findViewById<Chip>(R.id.filterChipLongsor) to "Tanah Longsor",
            sheetView.findViewById<Chip>(R.id.filterChipKebakaran) to "Kebakaran",
            sheetView.findViewById<Chip>(R.id.filterChipAngin) to "Angin Puting Beliung",
            sheetView.findViewById<Chip>(R.id.filterChipErupsi) to "Erupsi Gunung Api",
            sheetView.findViewById<Chip>(R.id.filterChipLainnya) to "Lainnya",
        )
        val officialSwitch = sheetView.findViewById<SwitchMaterial>(R.id.filterOfficialGovSwitch)
        val btnReset = sheetView.findViewById<MaterialButton>(R.id.btnFilterReset)
        val btnApply = sheetView.findViewById<MaterialButton>(R.id.btnFilterApply)

        fun syncYearLabels(minY: Int, maxY: Int) {
            rangeLabel.text = "$minY - $maxY"
            fromInput.setText(minY.toString())
            toInput.setText(maxY.toString())
        }

        rangeSlider.setValues(filterState.minYear.toFloat(), filterState.maxYear.toFloat())
        syncYearLabels(filterState.minYear, filterState.maxYear)
        chipPairs.forEach { (chip, catName) ->
            chip.isChecked = filterState.selectedCategories.any { it.equals(catName, ignoreCase = true) }
        }
        officialSwitch.isChecked = filterState.officialGovOnly

        rangeSlider.addOnChangeListener { slider, _, _ ->
            val vals = slider.values
            if (vals.size >= 2) {
                syncYearLabels(vals[0].toInt(), vals[1].toInt())
            }
        }

        btnClose.setOnClickListener { dialog.dismiss() }
        btnReset.setOnClickListener {
            rangeSlider.setValues(1950f, 2026f)
            syncYearLabels(1950, 2026)
            chipPairs.forEach { (chip, _) -> chip.isChecked = false }
            officialSwitch.isChecked = false
        }
        btnApply.setOnClickListener {
            val typedFrom = fromInput.text?.toString()?.toIntOrNull()?.coerceIn(1950, 2026)
            val typedTo = toInput.text?.toString()?.toIntOrNull()?.coerceIn(1950, 2026)
            val sliderVals = rangeSlider.values
            val finalFrom = typedFrom ?: sliderVals.getOrNull(0)?.toInt() ?: 1950
            val finalTo = typedTo ?: sliderVals.getOrNull(1)?.toInt() ?: 2026
            val minY = minOf(finalFrom, finalTo)
            val maxY = maxOf(finalFrom, finalTo)

            val pickedCategories = chipPairs
                .filter { (chip, _) -> chip.isChecked }
                .map { (_, name) -> name }
                .toSet()

            filterState = DisasterHistoryFilterState(
                minYear = minY,
                maxYear = maxY,
                selectedCategories = pickedCategories,
                officialGovOnly = officialSwitch.isChecked,
            )
            renderFilteredList()
            dialog.dismiss()
        }

        SiagaMotion.showBottomSheetAsymmetric(dialog)
    }

    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    private fun readLiveHistoryExtras(): List<RiwayatBencanaItem> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (intent.getSerializableExtra(EXTRA_LIVE_HISTORY, ArrayList::class.java) as? ArrayList<RiwayatBencanaItem>).orEmpty()
        } else {
            (intent.getSerializableExtra(EXTRA_LIVE_HISTORY) as? ArrayList<RiwayatBencanaItem>).orEmpty()
        }

    companion object {
        const val EXTRA_LIVE_HISTORY = "extra_riwayat_bencana_live_history"
    }
}
