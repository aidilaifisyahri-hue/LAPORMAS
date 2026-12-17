package com.example.siaga.helpers

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.TextView

/**
 * Helper to style the official two-tone "LaporMas" wordmark:
 * "Lapor" in deep navy (#0B3D8E) and "Mas" in royal blue (#1967D2).
 */
object BrandLogoHelper {

    const val COLOR_LAPOR_NAVY = 0xFF0B3D8E.toInt()
    const val COLOR_MAS_BLUE = 0xFF1967D2.toInt()

    fun applyTwoToneWordmark(target: TextView) {
        val prefix = "Lapor"
        val suffix = "Mas"
        val span = SpannableStringBuilder(prefix).append(suffix).apply {
            setSpan(
                ForegroundColorSpan(COLOR_LAPOR_NAVY),
                0,
                prefix.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            setSpan(
                ForegroundColorSpan(COLOR_MAS_BLUE),
                prefix.length,
                prefix.length + suffix.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        target.text = span
    }
}
