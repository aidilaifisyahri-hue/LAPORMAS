package com.example.siaga.views

import android.content.Context
import android.graphics.Matrix
import android.graphics.PointF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.max
import kotlin.math.min

/**
 * ImageView supporting pinch-to-zoom, single-finger drag when zoomed, double-tap toggle,
 * and accessible programmatic zoom controls for BMKG Radar/Satellite images (`UC19`).
 */
class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private val matrixValues = FloatArray(9)
    private val imageMatrixCurrent = Matrix()
    private val lastTouch = PointF()
    private var baseScale = 1f
    private var currentZoom = 1f

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                applyScaleFactor(detector.scaleFactor, detector.focusX, detector.focusY)
                return true
            }
        },
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (currentZoom > 1.2f) {
                    resetZoom()
                } else {
                    applyScaleFactor(2.2f / currentZoom, e.x, e.y)
                }
                return true
            }
        },
    )

    init {
        scaleType = ScaleType.MATRIX
    }

    override fun setImageDrawable(drawable: android.graphics.drawable.Drawable?) {
        super.setImageDrawable(drawable)
        post { fitImageToView() }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fitImageToView()
    }

    fun zoomIn() {
        applyScaleFactor(1.4f, width / 2f, height / 2f)
    }

    fun zoomOut() {
        applyScaleFactor(1f / 1.4f, width / 2f, height / 2f)
    }

    fun resetZoom() {
        fitImageToView()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(currentZoom > 1.05f)
                lastTouch.set(event.x, event.y)
            }

            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && currentZoom > 1.02f) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    val dx = event.x - lastTouch.x
                    val dy = event.y - lastTouch.y
                    imageMatrixCurrent.postTranslate(dx, dy)
                    clampTranslation()
                    imageMatrix = imageMatrixCurrent
                    lastTouch.set(event.x, event.y)
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun fitImageToView() {
        val d = drawable ?: return
        if (width <= 0 || height <= 0 || d.intrinsicWidth <= 0 || d.intrinsicHeight <= 0) return

        val scaleX = width.toFloat() / d.intrinsicWidth.toFloat()
        val scaleY = height.toFloat() / d.intrinsicHeight.toFloat()
        baseScale = min(scaleX, scaleY)
        currentZoom = 1f

        val dx = (width - d.intrinsicWidth * baseScale) / 2f
        val dy = (height - d.intrinsicHeight * baseScale) / 2f
        imageMatrixCurrent.reset()
        imageMatrixCurrent.postScale(baseScale, baseScale)
        imageMatrixCurrent.postTranslate(dx, dy)
        imageMatrix = imageMatrixCurrent
    }

    private fun applyScaleFactor(factor: Float, focusX: Float, focusY: Float) {
        val nextZoom = (currentZoom * factor).coerceIn(1f, 6f)
        val delta = nextZoom / currentZoom
        currentZoom = nextZoom
        imageMatrixCurrent.postScale(delta, delta, focusX, focusY)
        clampTranslation()
        imageMatrix = imageMatrixCurrent
    }

    private fun clampTranslation() {
        val d = drawable ?: return
        imageMatrixCurrent.getValues(matrixValues)
        val transX = matrixValues[Matrix.MTRANS_X]
        val transY = matrixValues[Matrix.MTRANS_Y]
        val contentW = d.intrinsicWidth * baseScale * currentZoom
        val contentH = d.intrinsicHeight * baseScale * currentZoom

        val fixX = computeClampOffset(transX, contentW, width.toFloat())
        val fixY = computeClampOffset(transY, contentH, height.toFloat())
        if (fixX != 0f || fixY != 0f) {
            imageMatrixCurrent.postTranslate(fixX, fixY)
        }
    }

    private fun computeClampOffset(trans: Float, contentSize: Float, viewSize: Float): Float {
        if (contentSize <= viewSize) {
            val target = (viewSize - contentSize) / 2f
            return target - trans
        }
        val minTrans = viewSize - contentSize
        val clamped = trans.coerceIn(minTrans, 0f)
        return clamped - trans
    }
}
