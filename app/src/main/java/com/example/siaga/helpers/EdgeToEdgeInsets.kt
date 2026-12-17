package com.example.siaga.helpers

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

fun applySystemBarInsets(root: View, container: View) {
    val baseLeft = container.paddingLeft
    val baseTop = container.paddingTop
    val baseRight = container.paddingRight
    val baseBottom = container.paddingBottom

    ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        container.updatePadding(
            left = baseLeft + bars.left,
            top = baseTop + bars.top,
            right = baseRight + bars.right,
            bottom = baseBottom + bars.bottom,
        )
        insets
    }
}
