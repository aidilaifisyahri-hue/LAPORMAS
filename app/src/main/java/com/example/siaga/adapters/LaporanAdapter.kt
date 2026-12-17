package com.example.siaga.adapters

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleCoroutineScope
import com.example.siaga.R
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.ApiResult
import com.example.siaga.models.Laporan
import com.example.siaga.models.StatusLaporan
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.services.BmkgRepository
import kotlinx.coroutines.launch

class LaporanAdapter(
    private val context: Context,
    private val scope: LifecycleCoroutineScope,
    private val sessionHandler: SessionHandler,
    private val bmkgRepository: BmkgRepository,
) {
    private var onItemClickCallback: OnItemClickCallback? = null
    private var onItemClickWithViewCallback: OnItemClickWithViewCallback? = null
    private var onItemLongClickCallback: OnItemLongClickCallback? = null

    fun setOnItemClickCallback(callback: OnItemClickCallback) {
        this.onItemClickCallback = callback
    }

    fun setOnItemClickWithViewCallback(callback: OnItemClickWithViewCallback) {
        this.onItemClickWithViewCallback = callback
    }

    fun setOnItemLongClickCallback(callback: OnItemLongClickCallback) {
        this.onItemLongClickCallback = callback
    }

    interface OnItemClickCallback {
        fun onItemClicked(data: Laporan)
    }

    interface OnItemClickWithViewCallback {
        fun onItemClicked(data: Laporan, sharedView: View)
    }

    interface OnItemLongClickCallback {
        fun onItemLongClicked(data: Laporan): Boolean
    }

    fun renderCompactCards(container: LinearLayout, items: List<Laporan>) {
        container.removeAllViews()
        val inflater = LayoutInflater.from(context)
        for (item in items) {
            val card = inflater.inflate(R.layout.item_laporan_card, container, false)
            card.findViewById<TextView>(R.id.itemReportNumber).text = item.noLaporan
            val titleView = card.findViewById<TextView>(R.id.itemReportTitle)
            titleView.text = item.judul
            card.findViewById<TextView>(R.id.itemReportCategory).text = item.kategori
            card.findViewById<TextView>(R.id.itemReportLocation).text = item.lokasi
            card.findViewById<TextView>(R.id.itemReportDate).text = item.tanggal
            card.findViewById<ImageView>(R.id.itemReportCategoryIcon)
                .setImageResource(resolveCategoryIconRes(item.kategori))
            bindStatusBadge(
                context = context,
                badge = card.findViewById(R.id.itemReportStatus),
                status = item.status,
                pillContainer = card.findViewById(R.id.itemReportStatusPill),
                statusIcon = card.findViewById(R.id.itemReportStatusIcon),
            )
            card.setOnClickListener {
                onItemClickWithViewCallback?.onItemClicked(item, titleView)
                    ?: onItemClickCallback?.onItemClicked(item)
            }
            card.setOnLongClickListener {
                onItemLongClickCallback?.onItemLongClicked(item) ?: false
            }
            container.addView(card)
        }
        SiagaMotion.staggerRevealChildren(container)
    }

    fun renderDetailCards(container: LinearLayout, items: List<Laporan>) {
        container.removeAllViews()
        val inflater = LayoutInflater.from(context)
        val origin = sessionHandler.readBaseUrl().removeSuffix("/api/").removeSuffix("/api")
        for (item in items) {
            val card = inflater.inflate(R.layout.item_laporan_saya_card, container, false)
            val titleView = card.findViewById<TextView>(R.id.itemSayaTitle)
            titleView.text = item.judul
            card.findViewById<TextView>(R.id.itemSayaLocation).text = item.lokasi
            val timeLabel = item.waktuKejadian?.trim()
            card.findViewById<TextView>(R.id.itemSayaDate).text = if (
                !timeLabel.isNullOrBlank() &&
                !timeLabel.equals(item.tanggal.trim(), ignoreCase = true)
            ) {
                "${item.tanggal} \u2022 $timeLabel"
            } else {
                item.tanggal
            }
            card.findViewById<ImageView>(R.id.itemSayaCategoryIcon)
                .setImageResource(resolveLaporanSayaIconRes(item.kategori))
            bindStatusBadge(
                context = context,
                badge = card.findViewById(R.id.itemSayaStatus),
                status = item.status,
                pillContainer = card.findViewById(R.id.itemSayaStatusPill),
                statusIcon = card.findViewById(R.id.itemSayaStatusIcon),
                compactLabel = true,
            )

            val thumbView = card.findViewById<ImageView>(R.id.itemSayaThumb)
            thumbView.setImageResource(resolveCategoryThumbRes(item.kategori))
            val firstPhoto = item.fotoUrls.firstOrNull()?.trim()
            if (!firstPhoto.isNullOrBlank()) {
                val fullUrl = if (firstPhoto.startsWith("http://") || firstPhoto.startsWith("https://")) {
                    firstPhoto
                } else {
                    val clean = firstPhoto.trimStart('/')
                    if (clean.startsWith("storage/")) "$origin/$clean" else "$origin/storage/$clean"
                }
                scope.launch {
                    val imgRes = bmkgRepository.fetchImageWithMeta(fullUrl)
                    if (imgRes is ApiResult.Success) {
                        val bmp = BitmapFactory.decodeByteArray(imgRes.data.first, 0, imgRes.data.first.size)
                        if (bmp != null) {
                            thumbView.setImageBitmap(bmp)
                        }
                    }
                }
            }

            card.setOnClickListener {
                onItemClickWithViewCallback?.onItemClicked(item, titleView)
                    ?: onItemClickCallback?.onItemClicked(item)
            }
            card.setOnLongClickListener {
                onItemLongClickCallback?.onItemLongClicked(item) ?: false
            }
            container.addView(card)
        }
        SiagaMotion.staggerRevealChildren(container)
    }

    companion object {
        internal fun resolveLaporanSayaIconRes(kategori: String): Int {
            val lower = kategori.lowercase()
            return when {
                lower.contains("erupsi") || lower.contains("gunung") -> R.drawable.ic_jenis_erupsi
                lower.contains("banjir") -> R.drawable.ic_cat_waves
                lower.contains("pohon") || lower.contains("angin") -> R.drawable.ic_jenis_angin
                lower.contains("bakar") || lower.contains("api") -> R.drawable.ic_cat_kebakaran
                lower.contains("gempa") -> R.drawable.ic_cat_gempa
                lower.contains("longsor") -> R.drawable.ic_cat_longsor
                else -> R.drawable.ic_cat_waves
            }
        }

        internal fun resolveCategoryThumbRes(kategori: String): Int {
            val lower = kategori.lowercase()
            return when {
                lower.contains("longsor") -> R.drawable.ic_thumb_longsor
                lower.contains("pohon") || lower.contains("angin") -> R.drawable.ic_thumb_pohon
                lower.contains("bakar") || lower.contains("api") -> R.drawable.ic_thumb_kebakaran
                lower.contains("gempa") -> R.drawable.ic_thumb_gempa
                else -> R.drawable.ic_thumb_banjir
            }
        }

        private fun resolveCategoryIconRes(kategori: String): Int {
            val lower = kategori.lowercase()
            return when {
                lower.contains("pohon") || lower.contains("angin") -> R.drawable.ic_cat_pohon
                lower.contains("bakar") || lower.contains("api") -> R.drawable.ic_cat_kebakaran
                lower.contains("gempa") -> R.drawable.ic_cat_gempa
                lower.contains("longsor") -> R.drawable.ic_cat_longsor
                else -> R.drawable.ic_cat_banjir
            }
        }

        fun bindStatusBadge(
            context: Context,
            badge: TextView,
            status: StatusLaporan,
            pillContainer: View? = null,
            statusIcon: ImageView? = null,
            compactLabel: Boolean = false,
        ) {
            val (bgRes, fgRes, iconRes) = when (status) {
                StatusLaporan.MENUNGGU ->
                    Triple(R.color.lapormas_badge_wait_bg, R.color.lapormas_badge_wait_fg, R.drawable.ic_badge_clock)
                StatusLaporan.PERLU_INFO ->
                    Triple(R.color.lapormas_summary_info_bg, R.color.lapormas_summary_info_icon, R.drawable.ic_summary_help)
                StatusLaporan.DIVERIFIKASI ->
                    Triple(R.color.lapormas_badge_verified_bg, R.color.lapormas_badge_verified_fg, R.drawable.ic_badge_shield_check)
                StatusLaporan.DIPROSES ->
                    Triple(R.color.lapormas_badge_process_bg, R.color.lapormas_badge_process_fg, R.drawable.ic_badge_wrench)
                StatusLaporan.SELESAI ->
                    Triple(R.color.lapormas_badge_done_bg, R.color.lapormas_badge_done_fg, R.drawable.ic_badge_check)
                StatusLaporan.DITOLAK ->
                    Triple(R.color.lapormas_detail_rejected_bg, R.color.lapormas_detail_rejected_fg, R.drawable.ic_close_circle_red)
            }
            badge.text = if (compactLabel) {
                when (status) {
                    StatusLaporan.MENUNGGU -> context.getString(R.string.status_waiting)
                    StatusLaporan.PERLU_INFO -> context.getString(R.string.status_need_info)
                    StatusLaporan.DIVERIFIKASI -> context.getString(R.string.status_verified)
                    StatusLaporan.DIPROSES -> context.getString(R.string.status_process)
                    StatusLaporan.SELESAI -> context.getString(R.string.status_resolved)
                    StatusLaporan.DITOLAK -> context.getString(R.string.status_rejected)
                }
            } else {
                status.label
            }
            badge.setTextColor(ContextCompat.getColor(context, fgRes))
            statusIcon?.setImageResource(iconRes)
            val bgTarget = pillContainer ?: badge
            val drawableRes = if (pillContainer != null) R.drawable.bg_lapormas_badge_status else R.drawable.bg_siaga_badge_pill
            val pill = ContextCompat.getDrawable(context, drawableRes)?.mutate()
            if (pill is GradientDrawable) {
                pill.setColor(ContextCompat.getColor(context, bgRes))
                bgTarget.background = pill
            }
        }

        private data class RiskStyle(val bgRes: Int, val fgRes: Int, val labelRes: Int, val iconRes: Int)

        fun bindRiskBadge(
            context: Context,
            pillContainer: View,
            iconView: ImageView,
            labelView: TextView,
            risk: TingkatRisiko,
        ) {
            val style = when (risk) {
                TingkatRisiko.TINGGI -> RiskStyle(
                    R.color.lapormas_detail_rejected_bg,
                    R.color.lapormas_detail_rejected_fg,
                    R.string.peta_risk_high,
                    R.drawable.ic_error_circle_filled_red,
                )
                TingkatRisiko.SEDANG -> RiskStyle(
                    R.color.lapormas_warning_pill_bg_aa,
                    R.color.lapormas_warning_pill_fg_aa,
                    R.string.peta_risk_medium,
                    R.drawable.ic_alert_triangle,
                )
                TingkatRisiko.RENDAH -> RiskStyle(
                    R.color.lapormas_badge_done_bg,
                    R.color.lapormas_verified_pill_fg_aa,
                    R.string.peta_risk_low,
                    R.drawable.ic_check_circle_green,
                )
            }
            labelView.setText(style.labelRes)
            labelView.setTextColor(ContextCompat.getColor(context, style.fgRes))
            iconView.setImageResource(style.iconRes)
            if (risk == TingkatRisiko.SEDANG) {
                iconView.setColorFilter(ContextCompat.getColor(context, style.fgRes))
            } else {
                iconView.clearColorFilter()
            }
            val bg = ContextCompat.getDrawable(context, R.drawable.bg_lapormas_badge_status)?.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(ContextCompat.getColor(context, style.bgRes))
                pillContainer.background = bg
            }
        }
    }
}
