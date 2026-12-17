package com.example.siaga.views

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.GempaInfo
import com.example.siaga.models.PetaKejadianItem
import com.example.siaga.models.PetaRiwayatEntry
import com.example.siaga.models.StatusTitikRawan
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.services.BmkgRepository
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interactive vector map view styled to mirror Google Maps Light mode (ocean azure, coastal shelf,
 * warm cream landmasses, green parks, rivers, multi-tier roads with casings and amber arterials,
 * extruded building footprints, haloed labels, scale bar, blue GPS halo, and vector teardrop pins)
 * rendered 100% locally without calling the Google Maps SDK or requiring an API key.
 */
class SiagaGoogleMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    sealed class MarkerItem(
        val key: String,
        val title: String,
        val summary: String,
        val latitude: Double,
        val longitude: Double,
    ) {
        class Incident(val item: PetaKejadianItem) : MarkerItem(
            key = "incident_${item.report.id}",
            title = item.report.judul,
            summary = item.report.lokasi,
            latitude = item.report.lintang ?: 0.0,
            longitude = item.report.bujur ?: 0.0,
        )

        class Quake(val gempa: GempaInfo, lat: Double, lon: Double) : MarkerItem(
            key = "gempa_${gempa.dateTimeIso.ifBlank { gempa.jam }}",
            title = "Gempa M ${gempa.magnitudeText} (BMKG)",
            summary = gempa.wilayah,
            latitude = lat,
            longitude = lon,
        )

        class History(val entry: PetaRiwayatEntry, val isNearby: Boolean) : MarkerItem(
            key = "riwayat_${entry.id}",
            title = entry.judul,
            summary = "${entry.lokasi} · ${entry.tanggalLabel}",
            latitude = entry.latitude,
            longitude = entry.longitude,
        )

        class HazardZone(val zone: TitikRawan) : MarkerItem(
            key = "rawan_${zone.id}",
            title = zone.namaLokasi,
            summary = "${zone.jenisAncaman} · ${zone.sumberData}",
            latitude = zone.lintang,
            longitude = zone.bujur,
        )

        class Evacuation(val point: TitikEvakuasi) : MarkerItem(
            key = "evak_${point.id}",
            title = point.namaLokasi,
            summary = point.alamat,
            latitude = point.lintang,
            longitude = point.bujur,
        )
    }

    private data class HitTarget(
        val key: String,
        val cx: Float,
        val cy: Float,
        val radiusPx: Float,
    )

    private data class RoadSpec(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val widthPx: Float,
        val isArterial: Boolean,
    )

    private data class StreetLabelSpec(
        val text: String,
        val x: Float,
        val y: Float,
        val angleDeg: Float,
    )

    var onMarkerSelected: ((MarkerItem) -> Unit)? = null
    var onMapEmptyTapped: (() -> Unit)? = null

    private var items: List<MarkerItem> = emptyList()
    private var selectedKey: String? = null
    private var userLocation: Pair<Double, Double>? = null
    private var userLocationLabel: String = "Lokasi Saya"

    private var centerLat: Double = -2.4
    private var centerLon: Double = 114.0
    private var zoomFactor: Float = 1.05f
    private var cameraAnimator: ValueAnimator? = null

    private val density = resources.displayMetrics.density
    private val hitTargets = mutableListOf<HitTarget>()
    private val islandClipPath = Path()
    private val reusablePath = Path()
    private val reusableRect = RectF()
    private val localRoadsBuffer = ArrayList<RoadSpec>(160)
    private val streetLabelsBuffer = ArrayList<StreetLabelSpec>(24)

    // Google Maps Light Palette Paints
    private val oceanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFA3CCFF.toInt()
    }
    private val coastalShelfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8.5f * density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = 0xFFC2E4FF.toInt()
    }
    private val landPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFF2EFE9.toInt()
    }
    private val foreignLandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFEAE7DF.toInt()
    }
    private val landStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.0f * density
        strokeJoin = Paint.Join.ROUND
        color = 0xFFD4D0C7.toInt()
    }
    private val parkFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFC8E6C9.toInt()
    }
    private val parkForestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFCEE7C9.toInt()
    }
    private val parkTreeDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF9ED1A1.toInt()
    }
    private val riverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = 0xFF9DD0FA.toInt()
    }
    private val buildingExtrudePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFD8DCE2.toInt()
    }
    private val buildingFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFE8EAED.toInt()
    }
    private val buildingStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f * density
        color = 0xFFD6DAE0.toInt()
    }
    private val roadCasingLocalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = 0xFFDADCE0.toInt()
    }
    private val roadFillLocalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = 0xFFFFFFFF.toInt()
    }
    private val roadCasingArterialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = 0xFFE3B341.toInt()
    }
    private val roadFillArterialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = 0xFFFDE293.toInt()
    }
    private val mapTextHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        strokeJoin = Paint.Join.ROUND
        color = 0xFAFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val mapTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF3C4043.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val seaTextHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.8f * density
        color = 0xB8C7E5FF.toInt()
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        textAlign = Paint.Align.CENTER
    }
    private val seaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF4379B3.toInt()
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        textAlign = Paint.Align.CENTER
    }
    private val cityDotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFFFFFFF.toInt()
    }
    private val cityDotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF5F6368.toInt()
    }
    private val hazardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val hazardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
    }
    private val hazardDashedEffect = DashPathEffect(floatArrayOf(6f * density, 5f * density), 0f)
    private val quakeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
        color = 0xFFD93025.toInt()
    }
    private val gpsAccuracyHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x2B1A73E8
    }
    private val gpsAccuracyRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = 0x661A73E8
    }
    private val gpsDotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFFFFFFF.toInt()
    }
    private val gpsDotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF1A73E8.toInt()
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val labelPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFCFFFFFF.toInt()
    }
    private val labelPillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.0f * density
        color = 0xFFDADCE0.toInt()
    }
    private val labelPillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = spToPx(10.5f)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        color = 0xFF202124.toInt()
    }
    private val yearBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xF51A73E8.toInt()
    }
    private val yearBadgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = spToPx(9.5f)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val scaleBarHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        color = 0xE6FFFFFF.toInt()
    }
    private val scaleBarLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        color = 0xFF5F6368.toInt()
    }
    private val scaleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = spToPx(10.0f)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        color = 0xFF5F6368.toInt()
    }

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downTouchX = 0f
    private var downTouchY = 0f
    private var isDragging = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                cameraAnimator?.cancel()
                zoomFactor = (zoomFactor * detector.scaleFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
                invalidate()
                return true
            }
        },
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val (tapLat, tapLon) = screenToGeo(e.x, e.y)
                val targetZoom = (zoomFactor * 2.2f).coerceIn(MIN_ZOOM, MAX_ZOOM)
                animateCameraTo(tapLat, tapLon, targetZoom)
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                handleSingleTap(e.x, e.y)
                return true
            }
        },
    )

    fun setMarkers(
        newItems: List<MarkerItem>,
        selectedMarkerKey: String? = selectedKey,
        userCoords: Pair<Double, Double>? = userLocation,
        userTitle: String = userLocationLabel,
    ) {
        items = newItems
        selectedKey = selectedMarkerKey
        userLocation = userCoords
        userLocationLabel = userTitle
        invalidate()
    }

    fun setSelectedKey(key: String?) {
        selectedKey = key
        invalidate()
    }

    fun focusOnCoordinate(lat: Double, lon: Double, zoom: Float = 260f, animate: Boolean = true) {
        val targetLat = lat.coerceIn(-12.0, 7.0)
        val targetLon = lon.coerceIn(93.0, 143.0)
        val targetZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (animate) {
            animateCameraTo(targetLat, targetLon, targetZoom)
        } else {
            cameraAnimator?.cancel()
            centerLat = targetLat
            centerLon = targetLon
            zoomFactor = targetZoom
            invalidate()
        }
    }

    fun focusOnAllMarkersOrUser(animate: Boolean = true) {
        val coords = mutableListOf<Pair<Double, Double>>()
        userLocation?.let { (uLat, uLon) ->
            if (uLat in -12.0..7.0 && uLon in 93.0..143.0) coords.add(uLat to uLon)
        }
        items.forEach { m ->
            if (m.latitude in -12.0..7.0 && m.longitude in 93.0..143.0) {
                coords.add(m.latitude to m.longitude)
            }
        }
        if (coords.isEmpty()) {
            resetView(animate)
            return
        }
        if (coords.size == 1) {
            focusOnCoordinate(coords.first().first, coords.first().second, zoom = 260f, animate = animate)
            return
        }
        val minLat = coords.minOf { it.first }
        val maxLat = coords.maxOf { it.first }
        val minLon = coords.minOf { it.second }
        val maxLon = coords.maxOf { it.second }
        val targetLat = (minLat + maxLat) / 2.0
        val targetLon = (minLon + maxLon) / 2.0
        val spanLon = max(maxLon - minLon, 0.045)
        val spanLat = max(maxLat - minLat, 0.045)
        val desiredZoomLon = (DEFAULT_LON_SPAN / (spanLon * 1.55)).toFloat()
        val desiredZoomLat = (DEFAULT_LAT_SPAN / (spanLat * 1.55)).toFloat()
        val targetZoom = min(desiredZoomLon, desiredZoomLat).coerceIn(1.0f, 360f)
        if (animate) {
            animateCameraTo(targetLat, targetLon, targetZoom)
        } else {
            cameraAnimator?.cancel()
            centerLat = targetLat
            centerLon = targetLon
            zoomFactor = targetZoom
            invalidate()
        }
    }

    fun zoomIn() {
        animateCameraTo(centerLat, centerLon, (zoomFactor * 1.85f).coerceIn(MIN_ZOOM, MAX_ZOOM))
    }

    fun zoomOut() {
        animateCameraTo(centerLat, centerLon, (zoomFactor / 1.85f).coerceIn(MIN_ZOOM, MAX_ZOOM))
    }

    fun resetView(animate: Boolean = true) {
        val targetLat = -2.4
        val targetLon = 114.0
        val targetZoom = 1.05f
        if (animate) {
            animateCameraTo(targetLat, targetLon, targetZoom)
        } else {
            cameraAnimator?.cancel()
            centerLat = targetLat
            centerLon = targetLon
            zoomFactor = targetZoom
            invalidate()
        }
    }

    private fun animateCameraTo(targetLat: Double, targetLon: Double, targetZoom: Float) {
        cameraAnimator?.cancel()
        if (SiagaMotion.isReducedMotionEnabled(context) || width <= 0 || height <= 0) {
            centerLat = targetLat
            centerLon = targetLon
            zoomFactor = targetZoom
            invalidate()
            return
        }
        val startLat = centerLat
        val startLon = centerLon
        val startLogZ = ln(zoomFactor.toDouble().coerceAtLeast(0.1))
        val endLogZ = ln(targetZoom.toDouble().coerceAtLeast(0.1))
        cameraAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                centerLat = startLat + (targetLat - startLat) * f
                centerLon = startLon + (targetLon - startLon) * f
                zoomFactor = kotlin.math.exp(startLogZ + (endLogZ - startLogZ) * f).toFloat()
                    .coerceIn(MIN_ZOOM, MAX_ZOOM)
                invalidate()
            }
            start()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_DOWN ->
                parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                parent?.requestDisallowInterceptTouchEvent(false)
        }
        return super.dispatchTouchEvent(ev)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cameraAnimator?.cancel()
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
                    if (!isDragging && hypot((event.x - downTouchX).toDouble(), (event.y - downTouchY).toDouble()) > 7f * density) {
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

            MotionEvent.ACTION_UP -> {
                isDragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleSingleTap(tapX: Float, tapY: Float) {
        var bestTarget: HitTarget? = null
        var bestDist = Float.MAX_VALUE
        // Iterate reverse so markers rendered last (on top) win hit tests
        for (i in hitTargets.indices.reversed()) {
            val t = hitTargets[i]
            val d = hypot((tapX - t.cx).toDouble(), (tapY - t.cy).toDouble()).toFloat()
            if (d <= t.radiusPx && d < bestDist) {
                bestDist = d
                bestTarget = t
            }
        }
        if (bestTarget != null) {
            val matched = items.firstOrNull { it.key == bestTarget.key }
            if (matched != null) {
                selectedKey = matched.key
                invalidate()
                onMarkerSelected?.invoke(matched)
                performClick()
                return
            }
        }
        if (selectedKey != null) {
            selectedKey = null
            invalidate()
        }
        onMapEmptyTapped?.invoke()
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // 1. Google Maps Ocean Sea Background
        canvas.drawRect(0f, 0f, w, h, oceanPaint)

        // 2. Neighboring Peninsula / Landmass + Indonesia Archipelagic Landmasses + Coastal Shelf
        drawNeighboringLand(canvas)
        buildAndDrawIndonesiaLand(canvas)

        // 3. Regional Parks, Highways, and Zoom-Adaptive Urban Streets/Buildings Clipped Inside Land
        canvas.save()
        canvas.clipPath(islandClipPath)
        drawRegionalNatureAndRoads(canvas)
        if (zoomFactor >= 8.0f) {
            drawGeoAnchoredUrbanTiles(canvas, w, h)
        }
        canvas.restore()

        // 4. Google Maps Sea & City Labels
        drawMapLabels(canvas)

        // 5. Hazard Zones & Seismic Ripples Below Foreground Markers
        hitTargets.clear()
        items.filterIsInstance<MarkerItem.HazardZone>().forEach { drawHazardCircleOverlay(canvas, it) }
        items.filterIsInstance<MarkerItem.Quake>().forEach { drawQuakeRingsOverlay(canvas, it) }

        // 6. Blue User GPS Accuracy Halo & Pin
        userLocation?.let { (uLat, uLon) -> drawUserLocationDot(canvas, uLat, uLon) }

        // 7. Markers (draw unselected first, selected last on top)
        val unselected = items.filter { it.key != selectedKey }
        val selectedItem = items.firstOrNull { it.key == selectedKey }
        unselected.forEach { drawSingleMarker(canvas, it, isSelected = false) }
        selectedItem?.let {
            drawSingleMarker(canvas, it, isSelected = true)
            drawSelectedCalloutPill(canvas, it)
        }

        // 8. Bottom-Left Google Maps-style Scale Bar
        drawScaleBar(canvas, h)
    }

    private fun drawNeighboringLand(canvas: Canvas) {
        for (poly in NEIGHBORING_LAND) {
            reusablePath.reset()
            poly.forEachIndexed { idx, (lat, lon) ->
                val (px, py) = geoToScreen(lat, lon)
                if (idx == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
            }
            reusablePath.close()
            canvas.drawPath(reusablePath, coastalShelfPaint)
            canvas.drawPath(reusablePath, foreignLandPaint)
            canvas.drawPath(reusablePath, landStrokePaint)
        }
    }

    private fun buildAndDrawIndonesiaLand(canvas: Canvas) {
        islandClipPath.reset()
        for (poly in INDONESIA_ISLANDS) {
            reusablePath.reset()
            poly.forEachIndexed { idx, (lat, lon) ->
                val (px, py) = geoToScreen(lat, lon)
                if (idx == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
            }
            reusablePath.close()
            islandClipPath.addPath(reusablePath)
            canvas.drawPath(reusablePath, coastalShelfPaint)
            canvas.drawPath(reusablePath, landPaint)
            canvas.drawPath(reusablePath, landStrokePaint)
        }
    }

    private fun drawRegionalNatureAndRoads(canvas: Canvas) {
        // Subtle national forest / highland green patches
        for ((lat, lon, rDeg) in REGIONAL_PARKS) {
            val (px, py) = geoToScreen(lat, lon)
            val rx = (rDeg / currentLonSpan() * width).toFloat()
            val ry = (rDeg * 0.85 / currentLatSpan() * height).toFloat()
            if (px + rx < 0f || px - rx > width || py + ry < 0f || py - ry > height) continue
            reusableRect.set(px - rx, py - ry, px + rx, py + ry)
            canvas.drawRoundRect(reusableRect, rx * 0.45f, ry * 0.45f, parkForestPaint)
        }

        if (zoomFactor < 2.2f) return
        val highwayW = when {
            zoomFactor < 6f -> 1.8f * density
            zoomFactor < 24f -> 2.8f * density
            else -> 4.2f * density
        }
        roadCasingArterialPaint.strokeWidth = highwayW + 1.8f * density
        roadFillArterialPaint.strokeWidth = highwayW

        for (corridor in NATIONAL_HIGHWAYS) {
            reusablePath.reset()
            corridor.forEachIndexed { idx, (lat, lon) ->
                val (px, py) = geoToScreen(lat, lon)
                if (idx == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
            }
            canvas.drawPath(reusablePath, roadCasingArterialPaint)
        }
        for (corridor in NATIONAL_HIGHWAYS) {
            reusablePath.reset()
            corridor.forEachIndexed { idx, (lat, lon) ->
                val (px, py) = geoToScreen(lat, lon)
                if (idx == 0) reusablePath.moveTo(px, py) else reusablePath.lineTo(px, py)
            }
            canvas.drawPath(reusablePath, roadFillArterialPaint)
        }
    }

    private fun drawGeoAnchoredUrbanTiles(canvas: Canvas, w: Float, h: Float) {
        // Pick a power-of-two aligned geo cell size so street density stays consistent across zoom octaves
        val targetSpan = currentLonSpan()
        val cellDeg = pickCellStepDeg(targetSpan)
        val halfLon = currentLonSpan() / 2.0
        val halfLat = currentLatSpan() / 2.0
        val minLon = centerLon - halfLon - cellDeg
        val maxLon = centerLon + halfLon + cellDeg
        val minLat = centerLat - halfLat - cellDeg
        val maxLat = centerLat + halfLat + cellDeg

        val startGX = floor(minLon / cellDeg).toLong()
        val endGX = floor(maxLon / cellDeg).toLong()
        val startGY = floor(minLat / cellDeg).toLong()
        val endGY = floor(maxLat / cellDeg).toLong()

        val cellsCount = (endGX - startGX + 1) * (endGY - startGY + 1)
        if (cellsCount > 160L) return

        val pxPerCell = ((cellDeg / currentLonSpan()) * w).toFloat()
        val drawBuildings = zoomFactor >= 120f && pxPerCell >= 28f * density
        val drawStreetNames = zoomFactor >= 160f && pxPerCell >= 44f * density

        localRoadsBuffer.clear()
        streetLabelsBuffer.clear()

        // Pass 1: Parks, Rivers & Extruded Urban Building Blocks
        for (gx in startGX..endGX) {
            for (gy in startGY..endGY) {
                val cellHash = hashCell(gx, gy)
                val lat0 = gy * cellDeg
                val lon0 = gx * cellDeg
                val (xLeft, yBottom) = geoToScreen(lat0, lon0)
                val (xRight, yTop) = geoToScreen(lat0 + cellDeg, lon0 + cellDeg)
                val cw = xRight - xLeft
                val ch = yBottom - yTop
                if (cw <= 3f || ch <= 3f) continue

                val kind = abs(cellHash % 10)
                // Urban Green Parks (~22%)
                if (kind == 1 || kind == 6) {
                    val padX = cw * 0.14f
                    val padY = ch * 0.14f
                    reusableRect.set(xLeft + padX, yTop + padY, xRight - padX, yBottom - padY)
                    canvas.drawRoundRect(reusableRect, 4f * density, 4f * density, parkFillPaint)
                    if (drawBuildings && cw > 34f * density) {
                        canvas.drawCircle(reusableRect.centerX() - cw * 0.12f, reusableRect.centerY(), 2.8f * density, parkTreeDotPaint)
                        canvas.drawCircle(reusableRect.centerX() + cw * 0.14f, reusableRect.centerY() - ch * 0.1f, 2.3f * density, parkTreeDotPaint)
                    }
                } else if (drawBuildings && (kind == 0 || kind == 3 || kind == 5 || kind == 8)) {
                    drawBlockBuildings(canvas, cellHash, xLeft, yTop, cw, ch)
                }

                // Organic Curved Rivers (~15%)
                if (abs((cellHash shr 4) % 7) == 0) {
                    riverPaint.strokeWidth = max(2.2f * density, min(8f * density, cw * 0.08f))
                    reusablePath.reset()
                    reusablePath.moveTo(xLeft, yTop + ch * 0.28f)
                    reusablePath.quadTo(xLeft + cw * 0.45f, yTop + ch * 0.65f, xRight, yTop + ch * 0.38f)
                    canvas.drawPath(reusablePath, riverPaint)
                }

                // Collect Road Segments (Google Maps Arterial + White City Streets)
                val topIsArterial = abs(hashCell(gx, gy + 1) % 4) == 0
                val leftIsArterial = abs(hashCell(gx - 1, gy) % 4) == 0
                localRoadsBuffer.add(
                    RoadSpec(
                        x1 = xLeft,
                        y1 = yTop,
                        x2 = xRight,
                        y2 = yTop,
                        widthPx = (if (topIsArterial) 4.6f else 2.6f) * density,
                        isArterial = topIsArterial,
                    ),
                )
                localRoadsBuffer.add(
                    RoadSpec(
                        x1 = xLeft,
                        y1 = yTop,
                        x2 = xLeft,
                        y2 = yBottom,
                        widthPx = (if (leftIsArterial) 4.6f else 2.6f) * density,
                        isArterial = leftIsArterial,
                    ),
                )

                // Diagonal or internal collector lane
                if (abs((cellHash shr 8) % 3) != 0 && cw >= 22f * density) {
                    val splitX = xLeft + cw * (0.42f + ((cellHash and 0x7) * 0.025f))
                    localRoadsBuffer.add(
                        RoadSpec(
                            x1 = splitX,
                            y1 = yTop,
                            x2 = splitX,
                            y2 = yBottom,
                            widthPx = 1.8f * density,
                            isArterial = false,
                        ),
                    )
                    if (drawStreetNames && abs((cellHash shr 11) % 3) == 0) {
                        val name = LOCAL_ROAD_NAMES[abs(cellHash) % LOCAL_ROAD_NAMES.size]
                        streetLabelsBuffer.add(
                            StreetLabelSpec(
                                text = name,
                                x = xLeft + cw * 0.5f,
                                y = yTop + 3.5f * density,
                                angleDeg = 0f,
                            ),
                        )
                    }
                }
            }
        }

        // Pass 2A: All Road Casings First (so intersections merge seamlessly!)
        for (road in localRoadsBuffer) {
            val casingPaint = if (road.isArterial) roadCasingArterialPaint else roadCasingLocalPaint
            casingPaint.strokeWidth = road.widthPx + 1.8f * density
            canvas.drawLine(road.x1, road.y1, road.x2, road.y2, casingPaint)
        }
        // Pass 2B: All Road Inner Fills On Top
        for (road in localRoadsBuffer) {
            val fillPaint = if (road.isArterial) roadFillArterialPaint else roadFillLocalPaint
            fillPaint.strokeWidth = road.widthPx
            canvas.drawLine(road.x1, road.y1, road.x2, road.y2, fillPaint)
        }

        // Pass 3: Street Labels
        if (streetLabelsBuffer.isNotEmpty()) {
            mapTextHaloPaint.textSize = spToPx(9.0f)
            mapTextPaint.textSize = spToPx(9.0f)
            mapTextPaint.color = 0xFF5F6368.toInt()
            mapTextPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            for (lbl in streetLabelsBuffer.take(10)) {
                canvas.drawText(lbl.text, lbl.x, lbl.y, mapTextHaloPaint)
                canvas.drawText(lbl.text, lbl.x, lbl.y, mapTextPaint)
            }
        }
    }

    private fun drawBlockBuildings(
        canvas: Canvas,
        cellHash: Int,
        xLeft: Float,
        yTop: Float,
        cw: Float,
        ch: Float,
    ) {
        val margin = cw * 0.10f
        val innerW = cw - margin * 2f
        val innerH = ch - margin * 2f
        if (innerW < 10f * density || innerH < 10f * density) return

        val cols = if (cw > 60f * density) 3 else 2
        val rows = if (ch > 60f * density) 3 else 2
        val slotW = innerW / cols
        val slotH = innerH / rows
        val depthOffset = 1.6f * density

        for (c in 0 until cols) {
            for (r in 0 until rows) {
                val bit = (cellHash shr ((c * 3 + r) % 24)) and 0x3
                if (bit == 0) continue
                val bx1 = xLeft + margin + c * slotW + slotW * 0.14f
                val by1 = yTop + margin + r * slotH + slotH * 0.14f
                val bx2 = xLeft + margin + (c + 1) * slotW - slotW * 0.14f
                val by2 = yTop + margin + (r + 1) * slotH - slotH * 0.14f
                if (bx2 - bx1 < 4f * density || by2 - by1 < 4f * density) continue

                reusableRect.set(bx1, by1 + depthOffset, bx2, by2 + depthOffset)
                canvas.drawRoundRect(reusableRect, 1.5f * density, 1.5f * density, buildingExtrudePaint)

                reusableRect.set(bx1, by1, bx2, by2)
                canvas.drawRoundRect(reusableRect, 1.5f * density, 1.5f * density, buildingFillPaint)
                canvas.drawRoundRect(reusableRect, 1.5f * density, 1.5f * density, buildingStrokePaint)
            }
        }
    }

    private fun drawMapLabels(canvas: Canvas) {
        // Sea names at macro/regional zoom
        if (zoomFactor < 8.5f) {
            seaTextHaloPaint.textSize = spToPx(10.5f)
            seaTextPaint.textSize = spToPx(10.5f)
            for ((name, lat, lon) in SEA_LABELS) {
                val (px, py) = geoToScreen(lat, lon)
                if (px < -40f || px > width + 40f || py < -20f || py > height + 20f) continue
                canvas.drawText(name, px, py, seaTextHaloPaint)
                canvas.drawText(name, px, py, seaTextPaint)
            }
        }

        // Major Indonesian city markers & Google Maps city names
        if (zoomFactor <= 95f) {
            mapTextHaloPaint.textSize = spToPx(if (zoomFactor >= 8f) 11.0f else 9.8f)
            mapTextPaint.textSize = mapTextHaloPaint.textSize
            mapTextPaint.color = 0xFF3C4043.toInt()
            mapTextPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            for ((name, lat, lon, minZ) in MAJOR_CITIES) {
                if (zoomFactor < minZ) continue
                val (px, py) = geoToScreen(lat, lon)
                if (px < -30f || px > width + 30f || py < -20f || py > height + 20f) continue
                canvas.drawCircle(px, py, 3.3f * density, cityDotBorderPaint)
                canvas.drawCircle(px, py, 2.1f * density, cityDotFillPaint)
                canvas.drawText(name, px, py - 5.5f * density, mapTextHaloPaint)
                canvas.drawText(name, px, py - 5.5f * density, mapTextPaint)
            }
        }
    }

    private fun drawHazardCircleOverlay(canvas: Canvas, marker: MarkerItem.HazardZone) {
        val (px, py) = geoToScreen(marker.latitude, marker.longitude)
        val risk = if (marker.zone.tingkatRisikoTersedia) marker.zone.tingkatRisiko else null
        val colorInt = when (risk) {
            TingkatRisiko.TINGGI -> 0xFFD93025.toInt()
            TingkatRisiko.SEDANG -> 0xFFE37400.toInt()
            TingkatRisiko.RENDAH -> 0xFF1E8E3E.toInt()
            null -> 0xFF1A73E8.toInt()
        }
        // Approx ~1.6 km geo radius scaled smoothly by zoom and clamped comfortably on screen
        val geoRadiusPx = ((0.015 / currentLonSpan()) * width).toFloat()
        val radiusPx = geoRadiusPx.coerceIn(22f * density, 76f * density)

        hazardFillPaint.color = colorInt
        hazardFillPaint.alpha = if (marker.key == selectedKey) 58 else 36
        hazardStrokePaint.color = colorInt
        hazardStrokePaint.alpha = if (marker.key == selectedKey) 235 else 175
        hazardStrokePaint.pathEffect =
            if (marker.zone.status == StatusTitikRawan.TERVERIFIKASI) null else hazardDashedEffect

        canvas.drawCircle(px, py, radiusPx, hazardFillPaint)
        canvas.drawCircle(px, py, radiusPx, hazardStrokePaint)

        // Allow tapping inside the shaded hazard zone circle directly
        hitTargets.add(HitTarget(marker.key, px, py, max(radiusPx, 28f * density)))
    }

    private fun drawQuakeRingsOverlay(canvas: Canvas, marker: MarkerItem.Quake) {
        val (px, py) = geoToScreen(marker.latitude, marker.longitude)
        quakeRingPaint.alpha = 165
        canvas.drawCircle(px, py, 18f * density, quakeRingPaint)
        quakeRingPaint.alpha = 95
        canvas.drawCircle(px, py, 30f * density, quakeRingPaint)
    }

    private fun drawUserLocationDot(canvas: Canvas, lat: Double, lon: Double) {
        val (px, py) = geoToScreen(lat, lon)
        canvas.drawCircle(px, py, 20f * density, gpsAccuracyHaloPaint)
        canvas.drawCircle(px, py, 20f * density, gpsAccuracyRingPaint)
        canvas.drawCircle(px, py, 8.2f * density, gpsDotBorderPaint)
        canvas.drawCircle(px, py, 5.8f * density, gpsDotFillPaint)
    }

    private fun drawSingleMarker(canvas: Canvas, marker: MarkerItem, isSelected: Boolean) {
        val (px, py) = geoToScreen(marker.latitude, marker.longitude)
        val bmp = when (marker) {
            is MarkerItem.Incident -> GoogleMapMarkerFactory.kejadianPin(
                context = context,
                category = marker.item.report.kategori,
                status = marker.item.report.status,
                selected = isSelected,
            )
            is MarkerItem.Quake -> GoogleMapMarkerFactory.quakePin(context, isSelected)
            is MarkerItem.History -> GoogleMapMarkerFactory.historyPin(
                context = context,
                category = marker.entry.kategori,
                isNearby = marker.isNearby,
                selected = isSelected,
            )
            is MarkerItem.HazardZone -> GoogleMapMarkerFactory.hazardZonePin(
                context = context,
                risk = if (marker.zone.tingkatRisikoTersedia) marker.zone.tingkatRisiko else null,
                selected = isSelected,
            )
            is MarkerItem.Evacuation -> GoogleMapMarkerFactory.evacuationPin(
                context = context,
                verified = marker.point.terverifikasi,
                selected = isSelected,
            )
        }

        val isTeardrop = marker is MarkerItem.Incident ||
            marker is MarkerItem.Quake ||
            marker is MarkerItem.HazardZone

        val drawLeft = px - bmp.width / 2f
        val drawTop = if (isTeardrop) {
            py - bmp.height + 3f * density
        } else {
            py - bmp.height / 2f
        }
        canvas.drawBitmap(bmp, drawLeft, drawTop, bitmapPaint)

        // Compact year pill under Riwayat circle pin cleanly
        if (marker is MarkerItem.History) {
            val yearText = marker.entry.tahun.toString()
            val bw = 34f * density
            val bh = 14f * density
            val by = py + bmp.height * 0.48f
            reusableRect.set(px - bw / 2f, by, px + bw / 2f, by + bh)
            yearBadgePaint.color = if (marker.isNearby) 0xF51A73E8.toInt() else 0xF05F6368.toInt()
            canvas.drawRoundRect(reusableRect, 7f * density, 7f * density, yearBadgePaint)
            canvas.drawText(yearText, px, by + bh - 3.6f * density, yearBadgeTextPaint)
        }

        val hitCenterY = if (isTeardrop) py - bmp.height * 0.56f else py
        hitTargets.add(
            HitTarget(
                key = marker.key,
                cx = px,
                cy = hitCenterY,
                radiusPx = 28f * density,
            ),
        )
    }

    private fun drawSelectedCalloutPill(canvas: Canvas, marker: MarkerItem) {
        val (px, py) = geoToScreen(marker.latitude, marker.longitude)
        val raw = marker.title
        val text = if (raw.length > 28) "${raw.take(25)}…" else raw
        val textW = labelPillTextPaint.measureText(text)
        val padH = 9f * density
        val boxW = textW + padH * 2f
        val boxH = 24f * density
        val offsetUp = 58f * density
        val left = (px - boxW / 2f).coerceIn(8f * density, max(8f * density, width - boxW - 8f * density))
        val top = max(8f * density, py - offsetUp - boxH)
        reusableRect.set(left, top, left + boxW, top + boxH)
        canvas.drawRoundRect(reusableRect, 12f * density, 12f * density, labelPillPaint)
        canvas.drawRoundRect(reusableRect, 12f * density, 12f * density, labelPillBorderPaint)
        canvas.drawText(text, left + padH, top + 16f * density, labelPillTextPaint)
    }

    private fun drawScaleBar(canvas: Canvas, viewH: Float) {
        if (width <= 0) return
        val maxBarPx = 72f * density
        val lonDelta = currentLonSpan() * (maxBarPx / width.toDouble())
        val rawMeters = BmkgRepository.haversineKm(centerLat, centerLon, centerLat, centerLon + lonDelta) * 1000.0
        if (rawMeters <= 0.0 || rawMeters.isNaN()) return

        val niceMeters = SCALE_STEPS_METERS.lastOrNull { it <= rawMeters } ?: SCALE_STEPS_METERS.first()
        val barPx = ((niceMeters / rawMeters) * maxBarPx).toFloat().coerceIn(28f * density, maxBarPx)
        val label = if (niceMeters >= 1000.0) {
            "${(niceMeters / 1000.0).roundToInt()} km"
        } else {
            "${niceMeters.roundToInt()} m"
        }

        val xStart = 12f * density
        val yBase = viewH - 22f * density
        val tickH = 4.5f * density

        reusablePath.reset()
        reusablePath.moveTo(xStart, yBase - tickH)
        reusablePath.lineTo(xStart, yBase)
        reusablePath.lineTo(xStart + barPx, yBase)
        reusablePath.lineTo(xStart + barPx, yBase - tickH)

        canvas.drawPath(reusablePath, scaleBarHaloPaint)
        canvas.drawPath(reusablePath, scaleBarLinePaint)

        mapTextHaloPaint.textSize = scaleTextPaint.textSize
        mapTextHaloPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(label, xStart + 2f * density, yBase - 6f * density, mapTextHaloPaint)
        canvas.drawText(label, xStart + 2f * density, yBase - 6f * density, scaleTextPaint)
        mapTextHaloPaint.textAlign = Paint.Align.CENTER
    }

    private fun pickCellStepDeg(lonSpan: Double): Double = when {
        lonSpan > 2.4 -> 0.50
        lonSpan > 0.70 -> 0.16
        lonSpan > 0.18 -> 0.04
        lonSpan > 0.045 -> 0.01
        else -> 0.0025
    }

    private fun hashCell(gx: Long, gy: Long): Int {
        var h = (gx * 73856093L) xor (gy * 19349663L)
        h = (h xor (h ushr 13)) * 1274126177L
        return ((h xor (h ushr 16)) and 0x7FFFFFFFL).toInt()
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

    private fun spToPx(sp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)

    companion object {
        private const val DEFAULT_LON_SPAN = 48.0
        private const val DEFAULT_LAT_SPAN = 20.0
        private const val MIN_ZOOM = 0.9f
        private const val MAX_ZOOM = 2400.0f

        private val SCALE_STEPS_METERS = listOf(
            50.0, 100.0, 200.0, 500.0,
            1_000.0, 2_000.0, 5_000.0, 10_000.0,
            20_000.0, 50_000.0, 100_000.0, 200_000.0, 500_000.0, 1_000_000.0,
        )

        private val LOCAL_ROAD_NAMES = listOf(
            "Jl. Jenderal Sudirman",
            "Jl. Ahmad Yani",
            "Jl. Merdeka",
            "Jl. Diponegoro",
            "Jl. Kartini",
            "Jl. Gatot Subroto",
            "Jl. Pahlawan",
            "Jl. Melati",
            "Jl. Hang Tuah",
            "Jl. Veteran",
        )

        private data class CityAnnotation(
            val name: String,
            val lat: Double,
            val lon: Double,
            val minZoom: Float,
        )

        private data class ParkAnnotation(
            val lat: Double,
            val lon: Double,
            val radiusDeg: Double,
        )

        private val MAJOR_CITIES = listOf(
            CityAnnotation("Jakarta", -6.2088, 106.8456, 0.9f),
            CityAnnotation("Bandung", -6.9175, 107.6191, 2.2f),
            CityAnnotation("Semarang", -6.9667, 110.4167, 2.5f),
            CityAnnotation("Yogyakarta", -7.7956, 110.3695, 2.5f),
            CityAnnotation("Surabaya", -7.2575, 112.7521, 0.9f),
            CityAnnotation("Malang", -7.9666, 112.6326, 3.0f),
            CityAnnotation("Denpasar", -8.6705, 115.2126, 2.0f),
            CityAnnotation("Medan", 3.5952, 98.6722, 0.9f),
            CityAnnotation("Banda Aceh", 5.5483, 95.3238, 1.8f),
            CityAnnotation("Pekanbaru", 0.5071, 101.4478, 1.6f),
            CityAnnotation("Dumai", 1.6671, 101.4432, 3.0f),
            CityAnnotation("Bengkalis", 1.4810, 102.1100, 3.0f),
            CityAnnotation("Padang", -0.9471, 100.4172, 1.8f),
            CityAnnotation("Palembang", -2.9761, 104.7754, 1.4f),
            CityAnnotation("Pontianak", -0.0263, 109.3425, 1.2f),
            CityAnnotation("Banjarmasin", -3.3186, 114.5944, 1.5f),
            CityAnnotation("Balikpapan", -1.2379, 116.8529, 1.2f),
            CityAnnotation("Makassar", -5.1477, 119.4327, 0.9f),
            CityAnnotation("Manado", 1.4748, 124.8421, 1.5f),
            CityAnnotation("Jayapura", -2.5916, 140.6690, 0.9f),
        )

        private val SEA_LABELS = listOf(
            Triple("Selat Malaka", 2.8, 100.8),
            Triple("Laut Cina Selatan", 3.2, 106.5),
            Triple("Laut Jawa", -5.2, 110.5),
            Triple("Selat Makassar", -1.5, 118.2),
            Triple("Laut Banda", -5.5, 127.0),
            Triple("Samudra Hindia", -9.2, 104.5),
        )

        private val REGIONAL_PARKS = listOf(
            ParkAnnotation(3.8, 97.4, 0.75),     // Leuser
            ParkAnnotation(-2.2, 101.6, 0.65),    // Kerinci Seblat
            ParkAnnotation(0.9, 113.8, 0.95),     // Heart of Borneo
            ParkAnnotation(-7.5, 109.8, 0.45),    // Central Java highlands
            ParkAnnotation(-1.8, 120.4, 0.65),    // Sulawesi highlands
            ParkAnnotation(-4.4, 137.2, 1.15),    // Lorentz Papua
        )

        private val NATIONAL_HIGHWAYS: List<List<Pair<Double, Double>>> = listOf(
            // Trans-Sumatra
            listOf(
                5.54 to 95.32, 3.59 to 98.67, 1.67 to 101.44, 0.51 to 101.45,
                -1.60 to 103.61, -2.98 to 104.78, -5.42 to 105.26,
            ),
            // Trans-Jawa
            listOf(
                -6.01 to 105.95, -6.21 to 106.85, -6.92 to 107.62, -6.97 to 110.42,
                -7.26 to 112.75, -7.97 to 112.63, -8.22 to 114.37,
            ),
            // Jogja - Solo link
            listOf(-6.97 to 110.42, -7.57 to 110.82, -7.80 to 110.37),
            // Trans-Kalimantan Selatan-Timur
            listOf(
                -0.03 to 109.34, -2.21 to 113.92, -3.32 to 114.59,
                -1.24 to 116.85, -0.50 to 117.15,
            ),
            // Sulawesi
            listOf(-5.15 to 119.43, -3.54 to 118.97, -0.90 to 119.87, 0.54 to 123.06, 1.47 to 124.84),
        )

        private val NEIGHBORING_LAND: List<List<Pair<Double, Double>>> = listOf(
            // Peninsular Malaysia
            listOf(
                6.5 to 100.1, 6.2 to 102.2, 4.1 to 103.4, 1.35 to 104.2,
                1.28 to 103.6, 2.2 to 102.2, 3.8 to 100.8, 5.4 to 100.2,
            ),
            // Sabah / Sarawak Northern Edge overlay
            listOf(
                1.9 to 109.6, 4.4 to 114.0, 6.9 to 116.8, 5.1 to 119.2,
                4.2 to 117.8, 4.0 to 115.6, 2.0 to 113.5, 1.5 to 110.2,
            ),
        )

        // Detailed Indonesian island polygons ensuring cities & Bengkalis/Riau coasts sit on land
        private val INDONESIA_ISLANDS: List<List<Pair<Double, Double>>> = listOf(
            // Sumatra (detailed East Riau coast near Dumai/Siak)
            listOf(
                5.58 to 95.30, 5.15 to 97.20, 3.85 to 98.65, 2.65 to 100.05,
                1.95 to 101.10, 1.68 to 101.62, 1.30 to 102.18, 0.88 to 102.85,
                -0.25 to 103.68, -1.25 to 104.35, -2.55 to 105.75, -4.45 to 105.88,
                -5.92 to 105.85, -5.85 to 104.60, -4.35 to 102.85, -2.55 to 101.20,
                -0.95 to 100.32, 1.10 to 98.95, 2.90 to 97.35, 4.45 to 95.85,
            ),
            // Pulau Bengkalis & Rupat
            listOf(1.59 to 102.02, 1.56 to 102.38, 1.44 to 102.54, 1.33 to 102.36, 1.41 to 102.06),
            listOf(1.98 to 101.42, 2.04 to 101.72, 1.78 to 101.82, 1.72 to 101.52),
            // Batam & Bintan (Kep. Riau)
            listOf(1.18 to 103.92, 1.15 to 104.14, 0.96 to 104.10, 1.00 to 103.88),
            listOf(1.19 to 104.30, 1.18 to 104.65, 0.85 to 104.60, 0.90 to 104.25),
            // Bangka & Belitung
            listOf(-1.50 to 105.20, -1.55 to 106.15, -2.95 to 106.55, -2.75 to 105.85, -2.10 to 105.15),
            listOf(-2.55 to 107.55, -2.65 to 108.25, -3.20 to 108.15, -3.10 to 107.55),
            // Jawa (detailed north bays & south coast)
            listOf(
                -5.95 to 105.85, -6.08 to 106.85, -6.30 to 107.85, -6.70 to 108.60,
                -6.85 to 110.40, -6.65 to 111.40, -7.15 to 112.75, -7.70 to 114.25,
                -8.22 to 114.42, -8.52 to 113.85, -8.28 to 111.70, -7.90 to 110.10,
                -7.72 to 108.45, -7.35 to 106.35, -6.85 to 105.35,
            ),
            // Madura
            listOf(-6.88 to 112.75, -6.92 to 114.08, -7.22 to 114.02, -7.18 to 112.78),
            // Bali, Lombok, Sumbawa, Flores, Sumba, Timor
            listOf(-8.08 to 114.45, -8.12 to 115.65, -8.84 to 115.22, -8.48 to 114.48),
            listOf(-8.22 to 116.05, -8.30 to 116.72, -8.92 to 116.58, -8.86 to 115.88),
            listOf(-8.12 to 116.82, -8.25 to 119.12, -9.05 to 119.00, -8.88 to 116.82),
            listOf(-8.25 to 119.95, -8.35 to 122.95, -8.82 to 122.90, -8.92 to 119.90),
            listOf(-9.32 to 119.15, -9.62 to 120.75, -10.32 to 120.52, -9.90 to 119.05),
            listOf(-8.45 to 123.50, -9.20 to 127.15, -10.35 to 123.55, -9.35 to 123.45),
            // Kalimantan (detailed deltas)
            listOf(
                1.85 to 109.45, 2.05 to 113.45, 4.22 to 115.65, 4.25 to 117.85,
                2.05 to 117.95, 0.90 to 117.90, -0.55 to 117.45, -1.65 to 116.55,
                -3.55 to 116.10, -3.95 to 114.65, -3.15 to 113.10, -3.45 to 111.45,
                -2.75 to 110.15, -0.25 to 109.15,
            ),
            // Sulawesi
            listOf(
                1.65 to 125.15, 0.55 to 123.60, 0.35 to 121.00, -0.85 to 119.82,
                -1.60 to 121.55, -1.05 to 123.35, -3.55 to 122.45, -4.65 to 122.85,
                -4.10 to 121.20, -3.35 to 120.25, -5.65 to 119.45, -4.65 to 119.55,
                -3.45 to 118.95, -1.45 to 119.25, 0.70 to 119.95, 1.35 to 122.00,
                1.80 to 124.85,
            ),
            // Halmahera, Seram & Buru
            listOf(2.15 to 127.85, 1.10 to 128.65, -0.75 to 128.00, 0.35 to 127.45),
            listOf(-2.75 to 128.15, -3.55 to 130.75, -3.85 to 128.35, -3.15 to 127.80),
            listOf(-3.12 to 126.05, -3.22 to 127.15, -3.82 to 126.95, -3.72 to 126.00),
            // Papua
            listOf(
                -0.45 to 131.05, -1.35 to 134.15, -2.55 to 140.95, -8.85 to 140.95,
                -8.25 to 137.85, -4.85 to 134.85, -2.35 to 132.25, -1.30 to 130.85,
            ),
        )
    }
}
