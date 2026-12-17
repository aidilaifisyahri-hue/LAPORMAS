package com.example.siaga.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import androidx.core.content.ContextCompat
import com.example.siaga.R
import com.example.siaga.models.GempaInfo
import com.example.siaga.models.RiwayatBencanaItem
import com.example.siaga.models.StatusLaporan
import com.example.siaga.models.StatusTitikRawan
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

sealed interface SiagaMapPin {
    val key: String
    val latitude: Double
    val longitude: Double
    val title: String
    val summary: String

    data class UserLocationPin(
        override val latitude: Double,
        override val longitude: Double,
        val sourceLabel: String,
    ) : SiagaMapPin {
        override val key: String = "user"
        override val title: String = "Lokasi Anda"
        override val summary: String = sourceLabel
    }

    data class IncidentPin(
        val reportId: Long,
        override val title: String,
        val category: String,
        val status: StatusLaporan,
        val locationName: String,
        override val latitude: Double,
        override val longitude: Double,
    ) : SiagaMapPin {
        override val key: String = "incident_$reportId"
        override val summary: String = "$category | ${status.label} | $locationName"
    }

    data class QuakePin(
        val gempa: GempaInfo,
        override val latitude: Double,
        override val longitude: Double,
    ) : SiagaMapPin {
        override val key: String = "quake_${gempa.dateTimeIso}"
        override val title: String = "Gempa M ${gempa.magnitudeText} (BMKG)"
        override val summary: String = "${gempa.wilayah} | Kedalaman ${gempa.kedalaman} | ${gempa.jam}"
    }

    data class HistoryPin(
        val item: RiwayatBencanaItem,
    ) : SiagaMapPin {
        override val key: String = "history_${item.id}"
        override val latitude: Double = item.latitude
        override val longitude: Double = item.longitude
        override val title: String = item.judul
        override val summary: String = "${item.sumber} | ${item.lokasi} | ${item.waktuLabel}"
    }

    data class HazardZonePin(
        val zone: TitikRawan,
    ) : SiagaMapPin {
        override val key: String = "rawan_${zone.id}"
        override val latitude: Double = zone.lintang
        override val longitude: Double = zone.bujur
        override val title: String = zone.namaLokasi
        override val summary: String =
            "${zone.jenisAncaman} | Risiko ${zone.tingkatRisiko.label} | Status: ${zone.status.label}"
    }

    data class EvacuationPin(
        val point: TitikEvakuasi,
        val distanceKm: Double? = null,
    ) : SiagaMapPin {
        override val key: String = "evak_${point.id}"
        override val latitude: Double = point.lintang
        override val longitude: Double = point.bujur
        override val title: String = point.namaLokasi
        override val summary: String = buildString {
            append(point.alamat)
            distanceKm?.let { append(String.format(Locale.US, " (%.1f km)", it)) }
            point.kapasitas?.takeIf { it.isNotBlank() }?.let { append(" | Kapasitas: $it") }
        }
    }
}

/**
 * Interactive WGS84 coordinate map canvas for Indonesia (`UC12`, `UC15`, `UC26`).
 * Supports pan, pinch-zoom, pin selection, programmatic zoom/reset, and tap-to-pick coordinates
 * without external API keys.
 */
class SiagaDisasterMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    var onPinSelected: ((SiagaMapPin) -> Unit)? = null
    var onCoordinatePicked: ((Double, Double) -> Unit)? = null

    private var pins: List<SiagaMapPin> = emptyList()
    private var selectedPinKey: String? = null
    private var coordinatePickMode: Boolean = false
    private var pickedPoint: Pair<Double, Double>? = null
    private var routeSegment: RouteSegment? = null

    private data class RouteSegment(
        val originLat: Double,
        val originLon: Double,
        val destLat: Double,
        val destLon: Double,
    )

    // Viewport bounds centered on Indonesia by default (94..142 E, -11.5..6.5 N).
    private var centerLon: Double = 113.5
    private var centerLat: Double = -2.5
    private var zoomFactor: Float = 1.0f

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var isDragging = false

    private val density = resources.displayMetrics.density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.siaga_chip_surface)
    }
    private val islandFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.siaga_surface_elevated)
    }
    private val islandStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = ContextCompat.getColor(context, R.color.siaga_border)
        alpha = 150
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f * density
        color = ContextCompat.getColor(context, R.color.siaga_border)
        alpha = 55
    }
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10.5f, resources.displayMetrics)
        color = ContextCompat.getColor(context, R.color.siaga_ink_primary)
    }
    private val coordTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 9.5f, resources.displayMetrics)
        color = ContextCompat.getColor(context, R.color.siaga_ink_muted)
    }
    private val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.siaga_surface_elevated)
        alpha = 232
    }
    private val labelStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = ContextCompat.getColor(context, R.color.siaga_border)
    }
    private val pinFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pinStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = ContextCompat.getColor(context, R.color.siaga_surface_elevated)
    }
    private val zoneHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val zoneOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
    }
    private val dashedEffect = DashPathEffect(floatArrayOf(6f * density, 5f * density), 0f)
    private val selectionRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
        color = ContextCompat.getColor(context, R.color.siaga_ink_primary)
    }
    private val routeSolidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = ContextCompat.getColor(context, R.color.lapormas_cta_blue)
    }
    private val routeDashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        color = ContextCompat.getColor(context, R.color.lapormas_brand_blue)
        alpha = 140
        pathEffect = DashPathEffect(floatArrayOf(8f * density, 6f * density), 0f)
    }

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val nextZoom = (zoomFactor * detector.scaleFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
                zoomFactor = nextZoom
                invalidate()
                return true
            }
        },
    )

    fun setPins(newPins: List<SiagaMapPin>, selectedKey: String? = selectedPinKey) {
        pins = newPins
        selectedPinKey = selectedKey
        invalidate()
    }

    fun setSelectedPinKey(key: String?) {
        selectedPinKey = key
        invalidate()
    }

    fun setCoordinatePickMode(enabled: Boolean, initialPoint: Pair<Double, Double>? = null) {
        coordinatePickMode = enabled
        pickedPoint = initialPoint
        invalidate()
    }

    fun setRouteSegment(originLat: Double, originLon: Double, destLat: Double, destLon: Double) {
        routeSegment = RouteSegment(originLat, originLon, destLat, destLon)
        invalidate()
    }

    fun focusOnCoordinate(lat: Double, lon: Double, zoom: Float = 8f) {
        centerLat = lat.coerceIn(-12.0, 7.0)
        centerLon = lon.coerceIn(93.0, 143.0)
        zoomFactor = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        invalidate()
    }

    fun focusOnAllPinsOrUser() {
        val anchorPins = pins.filter { it.latitude in -12.0..7.0 && it.longitude in 93.0..143.0 }
        if (anchorPins.isEmpty()) {
            resetView()
            return
        }
        val minLat = anchorPins.minOf { it.latitude }
        val maxLat = anchorPins.maxOf { it.latitude }
        val minLon = anchorPins.minOf { it.longitude }
        val maxLon = anchorPins.maxOf { it.longitude }
        centerLat = (minLat + maxLat) / 2.0
        centerLon = (minLon + maxLon) / 2.0
        val spanLon = max(maxLon - minLon, 0.35)
        val spanLat = max(maxLat - minLat, 0.35)
        val desiredZoomLon = (DEFAULT_LON_SPAN / (spanLon * 1.6)).toFloat()
        val desiredZoomLat = (DEFAULT_LAT_SPAN / (spanLat * 1.6)).toFloat()
        zoomFactor = min(desiredZoomLon, desiredZoomLat).coerceIn(1.0f, 12.0f)
        invalidate()
    }

    fun zoomIn() {
        zoomFactor = (zoomFactor * 1.5f).coerceIn(MIN_ZOOM, MAX_ZOOM)
        invalidate()
    }

    fun zoomOut() {
        zoomFactor = (zoomFactor / 1.5f).coerceIn(MIN_ZOOM, MAX_ZOOM)
        invalidate()
    }

    fun resetView() {
        centerLon = 114.0
        centerLat = -2.2
        zoomFactor = 1.0f
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastTouchX = event.x
                lastTouchY = event.y
                downTouchX = event.x
                downTouchY = event.y
                isDragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && width > 0 && height > 0) {
                    val dx = event.x - lastTouchX
                    val dy = event.y - lastTouchY
                    if (!isDragging && hypot((event.x - downTouchX).toDouble(), (event.y - downTouchY).toDouble()) > 8f * density) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val lonPerPx = currentLonSpan() / width.toDouble()
                        val latPerPx = currentLatSpan() / height.toDouble()
                        centerLon = (centerLon - dx * lonPerPx).coerceIn(93.0, 143.0)
                        centerLat = (centerLat + dy * latPerPx).coerceIn(-12.0, 7.0)
                        invalidate()
                    }
                    lastTouchX = event.x
                    lastTouchY = event.y
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!isDragging && event.actionMasked == MotionEvent.ACTION_UP) {
                    handleTap(event.x, event.y)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleTap(tapX: Float, tapY: Float) {
        if (coordinatePickMode && width > 0 && height > 0) {
            val (lat, lon) = screenToGeo(tapX, tapY)
            pickedPoint = lat to lon
            invalidate()
            onCoordinatePicked?.invoke(lat, lon)
            return
        }

        val tapThreshold = 26f * density
        var closestPin: SiagaMapPin? = null
        var closestDist = Float.MAX_VALUE
        for (pin in pins) {
            val (px, py) = geoToScreen(pin.latitude, pin.longitude)
            val d = hypot((tapX - px).toDouble(), (tapY - py).toDouble()).toFloat()
            if (d <= tapThreshold && d < closestDist) {
                closestDist = d
                closestPin = pin
            }
        }
        closestPin?.let {
            selectedPinKey = it.key
            invalidate()
            onPinSelected?.invoke(it)
            performClick()
        }
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, bgPaint)
        drawGraticule(canvas, w, h)
        drawIndonesiaCoastlines(canvas)

        // Draw hazard zone halos underneath sharp pins.
        pins.filterIsInstance<SiagaMapPin.HazardZonePin>().forEach { drawHazardHalo(canvas, it) }
        pins.filterIsInstance<SiagaMapPin.QuakePin>().forEach { drawQuakeRings(canvas, it) }

        routeSegment?.let { seg -> drawRouteOverlay(canvas, seg) }

        // Draw foreground pins.
        pins.forEach { pin -> drawPinMarker(canvas, pin) }

        pickedPoint?.let { (lat, lon) ->
            val (px, py) = geoToScreen(lat, lon)
            pinFillPaint.color = ContextCompat.getColor(context, R.color.siaga_brand)
            canvas.drawCircle(px, py, 9f * density, pinFillPaint)
            canvas.drawCircle(px, py, 9f * density, pinStrokePaint)
            canvas.drawCircle(px, py, 15f * density, selectionRingPaint)
        }

        // Draw coordinate footer hint inside canvas bottom-left.
        val centerText = String.format(
            Locale.US,
            "Pusat: %.2f, %.2f (%.1fx)",
            centerLat,
            centerLon,
            zoomFactor,
        )
        canvas.drawText(centerText, 10f * density, h - 10f * density, coordTextPaint)
    }

    private fun drawRouteOverlay(canvas: Canvas, seg: RouteSegment) {
        val (ox, oy) = geoToScreen(seg.originLat, seg.originLon)
        val (dx, dy) = geoToScreen(seg.destLat, seg.destLon)
        canvas.drawLine(ox, oy, dx, dy, routeDashedPaint)

        // Orthogonal street-like step polyline between origin and destination.
        val midX = ox + (dx - ox) * 0.52f
        val midY = oy + (dy - oy) * 0.45f
        val path = Path().apply {
            moveTo(ox, oy)
            lineTo(ox, midY)
            lineTo(midX, midY)
            lineTo(midX, dy)
            lineTo(dx, dy)
        }
        canvas.drawPath(path, routeSolidPaint)
    }

    private fun drawGraticule(canvas: Canvas, w: Float, h: Float) {
        val stepDeg = when {
            zoomFactor >= 8f -> 0.5
            zoomFactor >= 3f -> 2.0
            else -> 5.0
        }
        val minLon = centerLon - currentLonSpan() / 2.0
        val maxLon = centerLon + currentLonSpan() / 2.0
        val minLat = centerLat - currentLatSpan() / 2.0
        val maxLat = centerLat + currentLatSpan() / 2.0

        var lon = (kotlin.math.floor(minLon / stepDeg) * stepDeg)
        while (lon <= maxLon) {
            val (x, _) = geoToScreen(centerLat, lon)
            canvas.drawLine(x, 0f, x, h, gridPaint)
            lon += stepDeg
        }

        var lat = (kotlin.math.floor(minLat / stepDeg) * stepDeg)
        while (lat <= maxLat) {
            val (_, y) = geoToScreen(lat, centerLon)
            canvas.drawLine(0f, y, w, y, gridPaint)
            lat += stepDeg
        }
    }

    private fun drawIndonesiaCoastlines(canvas: Canvas) {
        val path = Path()
        for (poly in INDONESIA_ISLANDS) {
            path.reset()
            poly.forEachIndexed { idx, (lat, lon) ->
                val (px, py) = geoToScreen(lat, lon)
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            canvas.drawPath(path, islandFillPaint)
            canvas.drawPath(path, islandStrokePaint)
        }
    }

    private fun drawHazardHalo(canvas: Canvas, pin: SiagaMapPin.HazardZonePin) {
        val (px, py) = geoToScreen(pin.latitude, pin.longitude)
        val (halfW, halfH) = when (pin.zone.tingkatRisiko) {
            TingkatRisiko.TINGGI -> (44f * density) to (30f * density)
            TingkatRisiko.SEDANG -> (40f * density) to (28f * density)
            TingkatRisiko.RENDAH -> (38f * density) to (26f * density)
        }
        val colorRes = when (pin.zone.tingkatRisiko) {
            TingkatRisiko.TINGGI -> R.color.lapormas_detail_rejected_fg
            TingkatRisiko.SEDANG -> R.color.lapormas_warning_pill_fg_aa
            TingkatRisiko.RENDAH -> R.color.lapormas_verified_pill_fg_aa
        }
        val zoneRect = RectF(px - halfW, py - halfH, px + halfW, py + halfH)
        val corner = 12f * density
        val zoneColor = ContextCompat.getColor(context, colorRes)
        zoneHaloPaint.color = zoneColor
        zoneHaloPaint.alpha = if (pin.zone.status == StatusTitikRawan.TERVERIFIKASI) 44 else 28
        zoneOutlinePaint.color = zoneColor
        zoneOutlinePaint.pathEffect = if (pin.zone.status == StatusTitikRawan.TERVERIFIKASI) null else dashedEffect
        canvas.drawRoundRect(zoneRect, corner, corner, zoneHaloPaint)
        canvas.drawRoundRect(zoneRect, corner, corner, zoneOutlinePaint)
    }

    private fun drawQuakeRings(canvas: Canvas, pin: SiagaMapPin.QuakePin) {
        val (px, py) = geoToScreen(pin.latitude, pin.longitude)
        zoneOutlinePaint.pathEffect = null
        zoneOutlinePaint.color = ContextCompat.getColor(context, R.color.siaga_status_process_fg)
        zoneOutlinePaint.alpha = 150
        canvas.drawCircle(px, py, 16f * density, zoneOutlinePaint)
        zoneOutlinePaint.alpha = 90
        canvas.drawCircle(px, py, 26f * density, zoneOutlinePaint)
        zoneOutlinePaint.alpha = 255
    }

    private fun drawPinMarker(canvas: Canvas, pin: SiagaMapPin) {
        val (px, py) = geoToScreen(pin.latitude, pin.longitude)
        val isSelected = pin.key == selectedPinKey

        when (pin) {
            is SiagaMapPin.UserLocationPin -> {
                pinFillPaint.color = ContextCompat.getColor(context, R.color.siaga_brand)
                canvas.drawCircle(px, py, 7.5f * density, pinFillPaint)
                canvas.drawCircle(px, py, 7.5f * density, pinStrokePaint)
            }

            is SiagaMapPin.IncidentPin -> {
                pinFillPaint.color = ContextCompat.getColor(
                    context,
                    when (pin.status) {
                        StatusLaporan.SELESAI -> R.color.lapormas_badge_done_fg
                        StatusLaporan.DITOLAK -> R.color.lapormas_ink_muted
                        StatusLaporan.DIPROSES -> R.color.lapormas_badge_process_fg
                        StatusLaporan.MENUNGGU -> R.color.lapormas_warning_pill_fg_aa
                        else -> R.color.lapormas_cta_blue
                    },
                )
                val r = 10.5f * density
                canvas.drawCircle(px, py, r, pinFillPaint)
                canvas.drawCircle(px, py, r, pinStrokePaint)
                pinFillPaint.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(px, py, 3.3f * density, pinFillPaint)
            }

            is SiagaMapPin.QuakePin -> {
                pinFillPaint.color = ContextCompat.getColor(context, R.color.siaga_status_process_fg)
                canvas.drawCircle(px, py, 8f * density, pinFillPaint)
                canvas.drawCircle(px, py, 8f * density, pinStrokePaint)
            }

            is SiagaMapPin.HistoryPin -> {
                pinFillPaint.color = 0xFFFFFFFF.toInt()
                val r = 10.5f * density
                canvas.drawCircle(px, py, r, pinFillPaint)
                zoneOutlinePaint.pathEffect = null
                zoneOutlinePaint.strokeWidth = 2.2f * density
                zoneOutlinePaint.color = ContextCompat.getColor(context, R.color.lapormas_cta_blue)
                canvas.drawCircle(px, py, r, zoneOutlinePaint)
                pinFillPaint.color = ContextCompat.getColor(context, R.color.lapormas_cta_blue)
                canvas.drawCircle(px, py, 3.8f * density, pinFillPaint)
                val yearMatch = Regex("(19|20)\\d{2}").find(pin.item.waktuLabel)?.value
                if (!yearMatch.isNullOrBlank()) {
                    drawLabelPill(canvas, yearMatch, px, py + 15f * density)
                }
            }

            is SiagaMapPin.HazardZonePin -> {
                val label = when (pin.zone.tingkatRisiko) {
                    TingkatRisiko.TINGGI -> "Risiko Tinggi"
                    TingkatRisiko.SEDANG -> "Risiko Sedang"
                    TingkatRisiko.RENDAH -> "Risiko Rendah"
                }
                drawLabelPill(canvas, label, px, py + 9f * density)
            }

            is SiagaMapPin.EvacuationPin -> {
                pinFillPaint.color = ContextCompat.getColor(context, R.color.siaga_status_resolved_fg)
                val r = 6.5f * density
                val rect = RectF(px - r, py - r, px + r, py + r)
                canvas.drawRoundRect(rect, 3f * density, 3f * density, pinFillPaint)
                canvas.drawRoundRect(rect, 3f * density, 3f * density, pinStrokePaint)
            }
        }

        if (isSelected) {
            canvas.drawCircle(px, py, 13f * density, selectionRingPaint)
            drawLabelPill(canvas, pin.title, px, py - 18f * density)
        }
    }

    private fun drawLabelPill(canvas: Canvas, rawText: String, cx: Float, baselineY: Float) {
        val text = if (rawText.length > 26) "${rawText.take(23)}..." else rawText
        val textW = labelTextPaint.measureText(text)
        val padH = 7f * density
        val padV = 4f * density
        val boxW = textW + padH * 2
        val left = (cx - boxW / 2f).coerceIn(6f * density, max(6f * density, width - boxW - 6f * density))
        val top = max(6f * density, baselineY - 16f * density)
        val rect = RectF(left, top, left + boxW, top + 18f * density + padV)
        canvas.drawRoundRect(rect, 6f * density, 6f * density, labelBgPaint)
        canvas.drawRoundRect(rect, 6f * density, 6f * density, labelStrokePaint)
        canvas.drawText(text, left + padH, top + 14.5f * density, labelTextPaint)
    }

    private fun currentLonSpan(): Double = DEFAULT_LON_SPAN / zoomFactor.toDouble()

    private fun currentLatSpan(): Double {
        val w = max(width, 1).toDouble()
        val h = max(height, 1).toDouble()
        val latCorrection = cos(Math.toRadians(abs(centerLat))).coerceAtLeast(0.75)
        return (currentLonSpan() * (h / w)) * latCorrection
    }

    private fun geoToScreen(lat: Double, lon: Double): Pair<Float, Float> {
        val w = max(width, 1).toFloat()
        val h = max(height, 1).toFloat()
        val halfLon = currentLonSpan() / 2.0
        val halfLat = currentLatSpan() / 2.0
        val nx = (lon - (centerLon - halfLon)) / (2.0 * halfLon)
        val ny = ((centerLat + halfLat) - lat) / (2.0 * halfLat)
        return (nx * w).toFloat() to (ny * h).toFloat()
    }

    private fun screenToGeo(px: Float, py: Float): Pair<Double, Double> {
        val w = max(width, 1).toDouble()
        val h = max(height, 1).toDouble()
        val halfLon = currentLonSpan() / 2.0
        val halfLat = currentLatSpan() / 2.0
        val lon = (centerLon - halfLon) + (px / w) * (2.0 * halfLon)
        val lat = (centerLat + halfLat) - (py / h) * (2.0 * halfLat)
        return lat to lon
    }

    companion object {
        private const val DEFAULT_LON_SPAN = 48.0
        private const val DEFAULT_LAT_SPAN = 20.0
        private const val MIN_ZOOM = 0.8f
        private const val MAX_ZOOM = 40.0f

        // Simplified coastline polygons for geographic orientation across the Indonesian archipelago.
        private val INDONESIA_ISLANDS: List<List<Pair<Double, Double>>> = listOf(
            // Sumatra
            listOf(
                5.5 to 95.3, 4.1 to 98.2, 1.5 to 101.8, -1.0 to 104.4,
                -5.9 to 105.9, -5.5 to 104.2, -1.8 to 100.7, 2.2 to 97.6,
            ),
            // Jawa
            listOf(
                -6.0 to 105.9, -6.2 to 108.5, -7.0 to 112.7, -8.3 to 114.4,
                -8.7 to 111.5, -7.8 to 108.2, -6.9 to 105.6,
            ),
            // Bali & Nusa Tenggara chain
            listOf(-8.1 to 114.5, -8.3 to 115.6, -8.8 to 115.1, -8.5 to 114.5),
            listOf(-8.3 to 116.0, -8.5 to 119.0, -8.9 to 118.2, -8.9 to 116.1),
            listOf(-8.4 to 120.0, -8.6 to 123.0, -10.3 to 123.6, -9.8 to 120.2),
            // Kalimantan
            listOf(
                4.3 to 117.6, 1.0 to 117.9, -3.5 to 116.0, -3.4 to 111.5,
                -1.4 to 109.9, 1.8 to 109.4, 2.0 to 113.5, 4.2 to 115.5,
            ),
            // Sulawesi
            listOf(
                1.5 to 125.1, 0.4 to 123.5, -1.5 to 121.6, -4.5 to 122.9,
                -5.6 to 119.4, -3.5 to 119.0, 0.6 to 120.0, 1.2 to 121.8,
            ),
            // Halmahera & Seram
            listOf(1.9 to 127.8, 0.2 to 128.6, -0.7 to 127.9, 0.4 to 127.4),
            listOf(-2.8 to 128.2, -3.6 to 130.6, -3.8 to 128.3, -3.2 to 127.8),
            // Papua
            listOf(
                -0.5 to 131.0, -1.4 to 134.2, -2.5 to 140.9, -8.5 to 140.9,
                -8.1 to 138.0, -4.5 to 134.5, -2.1 to 132.2,
            ),
        )
    }
}
