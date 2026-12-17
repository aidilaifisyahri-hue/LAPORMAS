package com.example.siaga.views

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.example.siaga.R
import com.example.siaga.models.StatusLaporan
import com.example.siaga.models.TingkatRisiko

/**
 * Generates cached, crisp vector-backed [Bitmap] pins styled like Google Maps markers
 * with ground drop shadows, white borders, category vectors, and selection halos.
 * Operates purely locally without external map SDK dependencies.
 */
object GoogleMapMarkerFactory {

    private val cache = mutableMapOf<String, Bitmap>()

    fun clearCache() {
        cache.clear()
    }

    fun kejadianPin(
        context: Context,
        category: String,
        status: StatusLaporan,
        selected: Boolean,
    ): Bitmap {
        @ColorInt val fillColor = when (status) {
            StatusLaporan.MENUNGGU -> 0xFFD97706.toInt()
            StatusLaporan.PERLU_INFO -> 0xFF006978.toInt()
            StatusLaporan.DIVERIFIKASI -> 0xFF1A73E8.toInt()
            StatusLaporan.DIPROSES -> 0xFF7B1FA2.toInt()
            StatusLaporan.SELESAI -> 0xFF1E8E3E.toInt()
            StatusLaporan.DITOLAK -> 0xFFC5221F.toInt()
        }
        val iconRes = resolveCategoryVector(category)
        val cacheKey = "kej_${iconRes}_${fillColor}_$selected"
        return getOrCreate(cacheKey) {
            drawTeardropMarker(context, fillColor, iconRes, selected)
        }
    }

    fun quakePin(context: Context, selected: Boolean): Bitmap {
        val fillColor = 0xFFD93025.toInt()
        return getOrCreate("quake_$selected") {
            drawTeardropMarker(context, fillColor, R.drawable.ic_jenis_gempa, selected)
        }
    }

    fun historyPin(
        context: Context,
        category: String,
        isNearby: Boolean,
        selected: Boolean,
    ): Bitmap {
        @ColorInt val fillColor = if (isNearby) 0xFF1A73E8.toInt() else 0xFF5F6368.toInt()
        val iconRes = resolveCategoryVector(category)
        return getOrCreate("hist_${iconRes}_${fillColor}_$selected") {
            drawCircleBadgeMarker(context, fillColor, iconRes, selected)
        }
    }

    fun hazardZonePin(
        context: Context,
        risk: TingkatRisiko?,
        selected: Boolean,
    ): Bitmap {
        @ColorInt val fillColor = when (risk) {
            TingkatRisiko.TINGGI -> 0xFFD93025.toInt()
            TingkatRisiko.SEDANG -> 0xFFE37400.toInt()
            TingkatRisiko.RENDAH -> 0xFF1E8E3E.toInt()
            null -> 0xFF1A73E8.toInt()
        }
        return getOrCreate("rawan_${fillColor}_$selected") {
            drawTeardropMarker(context, fillColor, R.drawable.ic_alert_triangle, selected)
        }
    }

    fun evacuationPin(context: Context, verified: Boolean, selected: Boolean): Bitmap {
        @ColorInt val fillColor = if (verified) 0xFF188038.toInt() else 0xFFE37400.toInt()
        return getOrCreate("evak_${fillColor}_$selected") {
            drawCircleBadgeMarker(context, fillColor, R.drawable.ic_evacuation, selected)
        }
    }

    private fun drawTeardropMarker(
        context: Context,
        @ColorInt fillColor: Int,
        @DrawableRes iconRes: Int,
        selected: Boolean,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val widthPx = ((if (selected) 48 else 38) * density).toInt()
        val heightPx = ((if (selected) 58 else 48) * density).toInt()
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cx = widthPx / 2f
        val circleRadius = widthPx * (if (selected) 0.37f else 0.39f)
        val cy = circleRadius + (if (selected) 4f * density else 3f * density)
        val tipY = heightPx - 3f * density

        // Subtle Google Maps oval ground shadow under pointer tip
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3A202124
            style = Paint.Style.FILL
        }
        canvas.drawOval(
            cx - circleRadius * 0.48f,
            tipY - 2.2f * density,
            cx + circleRadius * 0.48f,
            tipY + 2.4f * density,
            shadowPaint,
        )

        if (selected) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x3D1A73E8
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, circleRadius + 4.5f * density, glowPaint)
        }

        val pointerOuter = Path().apply {
            moveTo(cx - circleRadius * 0.62f, cy + circleRadius * 0.48f)
            lineTo(cx, tipY)
            lineTo(cx + circleRadius * 0.62f, cy + circleRadius * 0.48f)
            close()
        }
        val pointerInner = Path().apply {
            moveTo(cx - circleRadius * 0.48f, cy + circleRadius * 0.46f)
            lineTo(cx, tipY - 2f * density)
            lineTo(cx + circleRadius * 0.48f, cy + circleRadius * 0.46f)
            close()
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }

        canvas.drawPath(pointerOuter, borderPaint)
        canvas.drawCircle(cx, cy, circleRadius + 2.2f * density, borderPaint)
        canvas.drawPath(pointerInner, fillPaint)
        canvas.drawCircle(cx, cy, circleRadius, fillPaint)

        drawTintedVector(context, canvas, iconRes, cx, cy, (circleRadius * 1.15f).toInt(), Color.WHITE)
        return bmp
    }

    private fun drawCircleBadgeMarker(
        context: Context,
        @ColorInt fillColor: Int,
        @DrawableRes iconRes: Int,
        selected: Boolean,
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val sizePx = ((if (selected) 44 else 36) * density).toInt()
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val radius = sizePx * (if (selected) 0.35f else 0.37f)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33202124
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy + 1.5f * density, radius + 2.2f * density, shadowPaint)

        if (selected) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x3D1A73E8
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, radius + 4.5f * density, haloPaint)
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, radius + 2f * density, borderPaint)
        canvas.drawCircle(cx, cy, radius, fillPaint)

        drawTintedVector(context, canvas, iconRes, cx, cy, (radius * 1.16f).toInt(), Color.WHITE)
        return bmp
    }

    private fun drawTintedVector(
        context: Context,
        canvas: Canvas,
        @DrawableRes iconRes: Int,
        cx: Float,
        cy: Float,
        iconSizePx: Int,
        @ColorInt tintColor: Int,
    ) {
        val drawable = ContextCompat.getDrawable(context, iconRes)?.mutate() ?: return
        val wrapped = DrawableCompat.wrap(drawable)
        DrawableCompat.setTint(wrapped, tintColor)
        val half = iconSizePx / 2
        wrapped.setBounds(
            (cx - half).toInt(),
            (cy - half).toInt(),
            (cx + half).toInt(),
            (cy + half).toInt(),
        )
        wrapped.draw(canvas)
    }

    @DrawableRes
    private fun resolveCategoryVector(category: String): Int {
        val lower = category.lowercase()
        return when {
            lower.contains("gempa") -> R.drawable.ic_jenis_gempa
            lower.contains("banjir") -> R.drawable.ic_cat_waves
            lower.contains("longsor") -> R.drawable.ic_cat_longsor
            lower.contains("bakar") || lower.contains("api") -> R.drawable.ic_cat_kebakaran
            lower.contains("erupsi") || lower.contains("gunung") -> R.drawable.ic_jenis_erupsi
            lower.contains("angin") || lower.contains("pohon") -> R.drawable.ic_jenis_angin
            else -> R.drawable.ic_location_pin
        }
    }

    private inline fun getOrCreate(key: String, creator: () -> Bitmap): Bitmap =
        cache[key] ?: creator().also { cache[key] = it }
}
