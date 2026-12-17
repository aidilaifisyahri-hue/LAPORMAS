package com.example.siaga.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.siaga.views.LiquidGlassLaporMasDemoScreen

/**
 * Standalone interactive Compose demo host for [com.example.siaga.views.LiquidGlassBottomBar],
 * featuring Light/Dark theme toggling, horizontal drag scrubbing, and live backdrop glass blur.
 */
class LiquidGlassDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LiquidGlassLaporMasDemoScreen(
                onBackClick = { finish() },
            )
        }
    }
}
