package com.example.siaga.activities

import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.siaga.R
import com.example.siaga.adapters.LaporanAdapter
import com.example.siaga.helpers.LocationHistoryBundle
import com.example.siaga.helpers.LocationHistoryCatalog
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.TitikRawan

/**
 * 1:1 Riwayat Lokasi screen with total historical summary banner, interactive
 * "Lompat ke Tahun" year scrubber, year-grouped vertical timeline, and source dialogs.
 */
class RiwayatLokasiActivity : AppCompatActivity() {

    private lateinit var rootView: View
    private lateinit var topBar: View
    private lateinit var scrollView: ScrollView
    private lateinit var btnBack: ImageButton
    private lateinit var subtitleText: TextView

    private lateinit var summaryText: TextView
    private lateinit var selectedYearPill: TextView
    private lateinit var yearSeekBar: SeekBar
    private lateinit var yearTicksRow: LinearLayout
    private lateinit var groupsContainer: LinearLayout

    private lateinit var hazardZone: TitikRawan
    private lateinit var historyBundle: LocationHistoryBundle
    private val yearAnchorViews = linkedMapOf<Int, View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_riwayat_lokasi)

        hazardZone = readZoneExtra() ?: LocationHistoryCatalog.defaultShowcaseMountZone()
        historyBundle = readBundleExtra() ?: LocationHistoryCatalog.buildForZone(hazardZone)

        bindViews()
        applyWindowInsets()
        bindHeaderAndSummary()
        renderTimelineGroups()
        setupYearScrubber()
        btnBack.setOnClickListener { finish() }
    }

    private fun bindViews() {
        rootView = findViewById(R.id.riwayatLokasiRoot)
        topBar = findViewById(R.id.riwayatLokasiTopBar)
        scrollView = findViewById(R.id.riwayatLokasiScroll)
        btnBack = findViewById(R.id.btnRiwayatLokasiBack)
        subtitleText = findViewById(R.id.riwayatLokasiSubtitle)

        summaryText = findViewById(R.id.riwayatLokasiSummaryText)
        selectedYearPill = findViewById(R.id.riwayatSelectedYearPill)
        yearSeekBar = findViewById(R.id.riwayatYearSeekBar)
        yearTicksRow = findViewById(R.id.riwayatYearTicksRow)
        groupsContainer = findViewById(R.id.riwayatTimelineGroupsContainer)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.updatePadding(top = bars.top)
            scrollView.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    private fun bindHeaderAndSummary() {
        subtitleText.text = hazardZone.namaLokasi

        val countPrefix = getString(R.string.riwayat_summary_notes_format, historyBundle.totalRecords)
        val metaSuffix = getString(
            R.string.riwayat_summary_meta_format,
            historyBundle.firstRecordedYear,
            historyBundle.latestIncidentLabel,
        )
        val fullSummary = "$countPrefix \u00B7 $metaSuffix"
        val span = SpannableString(fullSummary)
        span.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(this, R.color.lapormas_cta_blue)),
            0,
            countPrefix.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        span.setSpan(
            StyleSpan(android.graphics.Typeface.BOLD),
            0,
            countPrefix.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        summaryText.text = span
    }

    private fun renderTimelineGroups() {
        groupsContainer.removeAllViews()
        yearAnchorViews.clear()
        val inflater = LayoutInflater.from(this)
        val grouped = historyBundle.timelineEvents
            .groupBy { it.year }
            .toSortedMap(compareByDescending { it })

        val entries = grouped.entries.toList()
        entries.forEachIndexed { groupIdx, (year, events) ->
            val groupView = inflater.inflate(R.layout.item_riwayat_year_group, groupsContainer, false)
            val yearLabel = groupView.findViewById<TextView>(R.id.riwayatYearLabel)
            val yearLine = groupView.findViewById<View>(R.id.riwayatYearLine)
            val eventsContainer = groupView.findViewById<LinearLayout>(R.id.riwayatYearEventsContainer)

            yearLabel.text = year.toString()
            if (groupIdx == entries.lastIndex) {
                yearLine.visibility = View.INVISIBLE
            }

            events.forEach { ev ->
                val card = inflater.inflate(R.layout.item_riwayat_event_card, eventsContainer, false)
                val catIcon = card.findViewById<ImageView>(R.id.riwayatEventCatIcon)
                val titleView = card.findViewById<TextView>(R.id.riwayatEventTitle)
                val dateView = card.findViewById<TextView>(R.id.riwayatEventDate)
                val descView = card.findViewById<TextView>(R.id.riwayatEventDesc)
                val sourcePill = card.findViewById<View>(R.id.riwayatEventSourcePill)
                val sourceCount = card.findViewById<TextView>(R.id.riwayatEventSourceCount)

                catIcon.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(ev.category))
                titleView.text = ev.title
                dateView.text = ev.dateLabel
                descView.text = ev.description
                sourceCount.text = getString(R.string.riwayat_source_count_format, ev.sources.size)

                val showSources = View.OnClickListener {
                    val dlg = AlertDialog.Builder(this)
                        .setTitle(R.string.riwayat_source_dialog_title)
                        .setMessage("${ev.title} (${ev.dateLabel})\n\nSumber:\n\u2022 ${ev.sources.joinToString("\n\u2022 ")}")
                        .setPositiveButton(R.string.detail_btn_close, null)
                        .create()
                    SiagaMotion.showDialogAsymmetric(dlg)
                }
                sourcePill.setOnClickListener(showSources)
                card.setOnClickListener(showSources)
                eventsContainer.addView(card)
            }

            yearAnchorViews[year] = groupView
            groupsContainer.addView(groupView)
        }
        SiagaMotion.staggerRevealChildren(groupsContainer)
    }

    private fun setupYearScrubber() {
        val sortedYearsAsc = historyBundle.timelineEvents.map { it.year }.distinct().sorted()
        val distinctYears = if (sortedYearsAsc.isNotEmpty()) sortedYearsAsc else listOf(2010)
        val maxIdx = (distinctYears.size - 1).coerceAtLeast(1)

        // Show milestone ticks matching chronological axis (e.g. 1930, 1960, 1994, 2010, 2026)
        val tickYears = buildTickYears(distinctYears)
        yearTicksRow.removeAllViews()
        tickYears.forEachIndexed { i, yr ->
            val tv = TextView(this).apply {
                text = yr.toString()
                textSize = 11.5f
                setTextColor(ContextCompat.getColor(this@RiwayatLokasiActivity, R.color.lapormas_ink_muted))
                gravity = when (i) {
                    0 -> Gravity.START
                    tickYears.lastIndex -> Gravity.END
                    else -> Gravity.CENTER_HORIZONTAL
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val closestIdx = distinctYears.indices.minByOrNull { kotlin.math.abs(distinctYears[it] - yr) } ?: 0
                    yearSeekBar.progress = closestIdx
                    scrollToYear(distinctYears[closestIdx])
                }
            }
            yearTicksRow.addView(tv)
        }

        val initialYear = distinctYears.last()
        selectedYearPill.text = initialYear.toString()
        yearSeekBar.max = maxIdx
        yearSeekBar.progress = maxIdx

        yearSeekBar.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val yr = distinctYears.getOrElse(progress) { initialYear }
                    selectedYearPill.text = yr.toString()
                    if (fromUser) {
                        scrollToYear(yr)
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            },
        )
    }

    private fun buildTickYears(sortedYearsAsc: List<Int>): List<Int> {
        val minY = sortedYearsAsc.first()
        val maxY = maxOf(sortedYearsAsc.last(), 2026)
        val base = sortedYearsAsc.toMutableSet()
        if (minY == 1930 && maxY == 2026) {
            return listOf(1930, 1960, 1994, 2010, 2026)
        }
        base += maxY
        val sorted = base.toList().sorted()
        return if (sorted.size <= 5) {
            sorted
        } else {
            val step = (sorted.size - 1) / 4.0
            (0..4).map { sorted[(it * step).toInt().coerceIn(0, sorted.lastIndex)] }.distinct()
        }
    }

    private fun scrollToYear(year: Int) {
        val anchor = yearAnchorViews[year] ?: return
        scrollView.post {
            val topTarget = (anchor.top + groupsContainer.top - 12).coerceAtLeast(0)
            scrollView.smoothScrollTo(0, topTarget)
        }
    }

    @Suppress("DEPRECATION")
    private fun readZoneExtra(): TitikRawan? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_HAZARD_ZONE, TitikRawan::class.java)
        } else {
            intent.getSerializableExtra(EXTRA_HAZARD_ZONE) as? TitikRawan
        }

    @Suppress("DEPRECATION")
    private fun readBundleExtra(): LocationHistoryBundle? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_HISTORY_BUNDLE, LocationHistoryBundle::class.java)
        } else {
            intent.getSerializableExtra(EXTRA_HISTORY_BUNDLE) as? LocationHistoryBundle
        }

    companion object {
        const val EXTRA_HAZARD_ZONE = "extra_riwayat_hazard_zone"
        const val EXTRA_HISTORY_BUNDLE = "extra_riwayat_history_bundle"
    }
}
