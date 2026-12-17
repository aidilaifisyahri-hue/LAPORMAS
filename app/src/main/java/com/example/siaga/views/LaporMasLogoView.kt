package com.example.siaga.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.annotation.ColorInt
import kotlin.math.min

/**
 * Custom Canvas view replicating the LaporMas brand mark:
 * 1) Tilted royal-blue megaphone body (cap, collar, flared horn, elliptical mouth, handle),
 * 2) Three staggered curved sound waves radiating outward,
 * 3) Horizontal pulse/heartbeat line animated left-to-right via [PathMeasure].
 */
class LaporMasLogoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    /** Megaphone entrance scale/reveal progress (can overshoot > 1f with OvershootInterpolator). */
    var megaphoneProgress: Float = 1f
        set(value) {
            field = value
            invalidate()
        }

    /** Individual curved sound wave reveal progress (`0f..1f`), from inner (1) to outer (3). */
    var wave1Progress: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var wave2Progress: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var wave3Progress: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    /** Left-to-right PathMeasure drawing progress (`0f..1f`) for the horizontal pulse line. */
    var pulseProgress: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    /** Optional tint cutout behind the pulse crossover so waves don't clash visually. */
    @ColorInt
    var cutoutColor: Int = DEFAULT_CUTOUT_COLOR
        set(value) {
            field = value
            pulseCutoutPaint.color = value
            invalidate()
        }

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = COLOR_ROYAL_BLUE
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5.4f
        color = COLOR_ROYAL_BLUE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = COLOR_ROYAL_BLUE
    }

    private val pulseCutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8.4f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = DEFAULT_CUTOUT_COLOR
    }

    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.6f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        shader = LinearGradient(
            118f,
            67f,
            224f,
            67f,
            intArrayOf(COLOR_ROYAL_BLUE, COLOR_ROYAL_BLUE, COLOR_PULSE_TIP),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private val rearCapRect = RectF(18f, 64f, 25f, 84f)
    private val collarPath = Path()
    private val hornPath = Path()
    private val handlePath = Path()
    private val rimRect = RectF(109f, 26f, 134f, 122f)

    private val wave1Rect = RectF()
    private val wave2Rect = RectF()
    private val wave3Rect = RectF()
    private val wavePath = Path()

    private val fullPulsePath = Path()
    private val drawnPulsePath = Path()
    private val pulseMeasure = PathMeasure()
    private var pulseLength: Float = 0f

    init {
        buildMegaphonePaths()
        buildWaveRects()
        buildPulsePath()
    }

    fun resetForAnimation() {
        megaphoneProgress = 0f
        wave1Progress = 0f
        wave2Progress = 0f
        wave3Progress = 0f
        pulseProgress = 0f
    }

    fun showFinalStateImmediately() {
        megaphoneProgress = 1f
        wave1Progress = 1f
        wave2Progress = 1f
        wave3Progress = 1f
        pulseProgress = 1f
    }

    private fun buildMegaphonePaths() {
        collarPath.reset()
        collarPath.moveTo(27.5f, 62f)
        collarPath.lineTo(50.5f, 58f)
        collarPath.lineTo(50.5f, 90f)
        collarPath.lineTo(27.5f, 86f)
        collarPath.quadTo(25.5f, 74f, 27.5f, 62f)
        collarPath.close()

        // Main flared bell stopping cleanly on the left outer arc of the mouth ellipse
        hornPath.reset()
        hornPath.moveTo(53.2f, 57.5f)
        hornPath.cubicTo(78f, 54f, 101f, 41f, 121.5f, 26f)
        hornPath.arcTo(rimRect, -90f, -180f, false)
        hornPath.cubicTo(101f, 107f, 78f, 94f, 53.2f, 90.5f)
        hornPath.close()

        // Ergonomic handle beneath collar & horn with front finger grip notch
        handlePath.reset()
        handlePath.moveTo(35f, 87f)
        handlePath.lineTo(54f, 90f)
        handlePath.lineTo(61.5f, 124f)
        handlePath.cubicTo(62.5f, 129f, 59f, 133f, 53.5f, 133f)
        handlePath.lineTo(44.5f, 133f)
        handlePath.cubicTo(40.5f, 133f, 38.5f, 129f, 40f, 123.5f)
        handlePath.quadTo(44f, 114f, 38f, 106f)
        handlePath.quadTo(34f, 101f, 35f, 87f)
        handlePath.close()
    }

    private fun buildWaveRects() {
        val cx = 122f
        val cy = 74f
        wave1Rect.set(cx - 28f, cy - 28f, cx + 28f, cy + 28f)
        wave2Rect.set(cx - 46f, cy - 46f, cx + 46f, cy + 46f)
        wave3Rect.set(cx - 64f, cy - 64f, cx + 64f, cy + 64f)
    }

    private fun buildPulsePath() {
        fullPulsePath.reset()
        fullPulsePath.moveTo(118f, 67f)
        fullPulsePath.cubicTo(126f, 71f, 132f, 64f, 139f, 60f)
        fullPulsePath.cubicTo(145f, 56f, 150f, 68f, 158f, 68f)
        fullPulsePath.lineTo(168f, 68f)
        fullPulsePath.lineTo(173f, 75f)
        fullPulsePath.lineTo(181f, 38f)
        fullPulsePath.lineTo(190f, 90f)
        fullPulsePath.lineTo(198f, 55f)
        fullPulsePath.lineTo(203f, 67f)
        fullPulsePath.lineTo(223f, 67f)

        pulseMeasure.setPath(fullPulsePath, false)
        pulseLength = pulseMeasure.length
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val availW = (width - paddingLeft - paddingRight).toFloat()
        val availH = (height - paddingTop - paddingBottom).toFloat()
        if (availW <= 0f || availH <= 0f) return

        val scale = min(availW / VIEWBOX_W, availH / VIEWBOX_H)
        val offsetX = paddingLeft + (availW - VIEWBOX_W * scale) * 0.5f
        val offsetY = paddingTop + (availH - VIEWBOX_H * scale) * 0.5f

        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)

        // Rotated brand axis (-11 deg upward tilt matching the LaporMas logo)
        canvas.save()
        canvas.rotate(-11f, PIVOT_X, PIVOT_Y)

        // 1. Megaphone body bounce-in
        val bodyScale = megaphoneProgress.coerceAtLeast(0f)
        if (bodyScale > 0.001f) {
            bodyPaint.alpha = (megaphoneProgress.coerceIn(0f, 1f) * 255f).toInt()
            rimPaint.alpha = bodyPaint.alpha

            canvas.save()
            canvas.scale(bodyScale, bodyScale, PIVOT_X, PIVOT_Y)
            canvas.drawRoundRect(rearCapRect, 3.5f, 3.5f, bodyPaint)
            canvas.drawPath(collarPath, bodyPaint)
            canvas.drawPath(hornPath, bodyPaint)
            canvas.drawPath(handlePath, bodyPaint)
            canvas.drawOval(rimRect, rimPaint)
            canvas.restore()
        }

        // 2. Three staggered curved sound waves
        drawSoundWave(canvas, wave1Rect, -36f, 72f, 5.1f, wave1Progress, COLOR_ROYAL_BLUE)
        drawSoundWave(canvas, wave2Rect, -40f, 80f, 5.3f, wave2Progress, COLOR_WAVE_MID)
        drawSoundWave(canvas, wave3Rect, -44f, 88f, 5.6f, wave3Progress, COLOR_ROYAL_BLUE)

        canvas.restore() // end tilted megaphone axis

        // 3. Horizontal pulse/heartbeat wave animated left-to-right with PathMeasure
        if (pulseProgress > 0.001f && pulseLength > 0f) {
            drawnPulsePath.reset()
            pulseMeasure.getSegment(0f, pulseLength * pulseProgress, drawnPulsePath, true)
            drawnPulsePath.rLineTo(0f, 0f)
            pulseCutoutPaint.alpha = (pulseProgress.coerceIn(0f, 0.25f) / 0.25f * 255f).toInt()
            pulsePaint.alpha = 255
            canvas.drawPath(drawnPulsePath, pulseCutoutPaint)
            canvas.drawPath(drawnPulsePath, pulsePaint)
        }

        canvas.restore()
    }

    private fun drawSoundWave(
        canvas: Canvas,
        rect: RectF,
        startAngle: Float,
        sweepAngle: Float,
        stroke: Float,
        progress: Float,
        @ColorInt color: Int,
    ) {
        if (progress <= 0.001f) return
        wavePaint.color = color
        wavePaint.strokeWidth = stroke
        wavePaint.alpha = (progress.coerceIn(0f, 1f) * 255f).toInt()

        // Expand slightly outward along the horn axis as it reveals
        val revealScale = 0.86f + 0.14f * progress
        canvas.save()
        canvas.scale(revealScale, revealScale, rect.centerX(), rect.centerY())
        wavePath.reset()
        wavePath.addArc(rect, startAngle, sweepAngle)
        canvas.drawPath(wavePath, wavePaint)
        canvas.restore()
    }

    companion object {
        private const val VIEWBOX_W = 240f
        private const val VIEWBOX_H = 160f
        private const val PIVOT_X = 76f
        private const val PIVOT_Y = 74f

        const val COLOR_ROYAL_BLUE = 0xFF1967D2.toInt()
        const val COLOR_WAVE_MID = 0xFF1E70E0.toInt()
        const val COLOR_PULSE_TIP = 0xFF60A5FA.toInt()
        const val DEFAULT_CUTOUT_COLOR = 0xFF091124.toInt()
    }
}
