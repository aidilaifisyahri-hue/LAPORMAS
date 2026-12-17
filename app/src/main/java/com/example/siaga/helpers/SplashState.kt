package com.example.siaga.helpers

enum class SplashDestination {
    LOGIN,
    HOME,
}

sealed interface SplashUiState {
    data object CheckingSession : SplashUiState
    data class Navigate(val destination: SplashDestination) : SplashUiState
    data class Error(val message: String) : SplashUiState
}

fun interface SessionTokenSource {
    fun readToken(): String?
}

class SplashSessionResolver(
    private val tokenSource: SessionTokenSource,
) {
    fun resolve(fallbackErrorMessage: String): SplashUiState {
        return try {
            val token = tokenSource.readToken()
            if (token.isNullOrBlank()) {
                SplashUiState.Navigate(SplashDestination.LOGIN)
            } else {
                SplashUiState.Navigate(SplashDestination.HOME)
            }
        } catch (exception: Exception) {
            val reason = exception.localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackErrorMessage
            SplashUiState.Error(reason)
        }
    }
}

data class SplashLockupOffsets(
    val logoExpandedTx: Float,
    val wordStartTx: Float,
    val wordExpandedTx: Float,
)

/**
 * Pure geometry and handoff policy helpers for [com.example.siaga.activities.SplashActivity].
 */
object SplashAnimationMath {

    const val MIN_ZOOM_FILL_SCALE = 35f

    fun computeLockupOffsets(
        logoWidth: Float,
        wordmarkWidth: Float,
        gapPx: Float,
        revealSlidePx: Float,
    ): SplashLockupOffsets {
        val safeLogoW = logoWidth.coerceAtLeast(1f)
        val safeWordW = wordmarkWidth.coerceAtLeast(1f)
        val safeGap = gapPx.coerceAtLeast(0f)
        val logoTx = -(safeGap + safeWordW) * 0.5f
        val wordEndTx = (safeLogoW + safeGap) * 0.5f
        val wordStartTx = logoTx + revealSlidePx.coerceAtLeast(0f)
        return SplashLockupOffsets(
            logoExpandedTx = logoTx,
            wordStartTx = wordStartTx,
            wordExpandedTx = wordEndTx,
        )
    }

    fun computeFullScreenCoverScale(
        viewportWidth: Float,
        viewportHeight: Float,
        circleBaseDiameter: Float,
    ): Float {
        val safeDiameter = circleBaseDiameter.coerceAtLeast(1f)
        val diagonal = kotlin.math.hypot(viewportWidth.coerceAtLeast(1f), viewportHeight.coerceAtLeast(1f))
        return maxOf(MIN_ZOOM_FILL_SCALE, (diagonal / safeDiameter) * 1.15f)
    }

    fun shouldUseHeroMorph(
        destination: SplashDestination,
        reducedMotionEnabled: Boolean,
    ): Boolean = !reducedMotionEnabled && destination == SplashDestination.HOME
}
