package com.example.siaga.activities

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.siaga.R
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.helpers.SplashAnimationMath
import com.example.siaga.helpers.SplashDestination
import com.example.siaga.helpers.SplashSessionResolver
import com.example.siaga.helpers.SplashUiState
import com.example.siaga.helpers.applySystemBarInsets
import com.example.siaga.helpers.readAppVersionName
import com.example.siaga.views.LaporMasLogoView
import com.google.android.material.button.MaterialButton

/**
 * Multi-stage animated Splash screen featuring the custom LaporMas megaphone Canvas logo:
 * - Phase 1 (1000ms): Overshoot bounce megaphone build, 3 staggered waves, left-to-right PathMeasure pulse line
 * - Phase 2 (680ms): Horizontal shift left + "LaporMas" two-tone wordmark & tagline reveal
 * - Phase 3 (450ms hold -> retract -> 650ms zoom): Recenter icon & expand royal blue (#1967D2) full-screen
 * - Handoff: Shared-element morph ("lapormas_hero_card") directly into MainActivity's hero banner card.
 */
class SplashActivity : AppCompatActivity() {

    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var splashRoot: View
    private lateinit var brandGroup: View
    private lateinit var logoView: LaporMasLogoView
    private lateinit var wordmarkGroup: View
    private lateinit var wordmarkTitle: TextView
    private lateinit var taglineText: TextView
    private lateinit var versionLabel: TextView
    private lateinit var blueZoomCircle: View
    private lateinit var blueHeroOverlay: View

    private lateinit var loadingPanel: View
    private lateinit var errorPanel: View
    private lateinit var errorMessage: TextView
    private lateinit var retryButton: MaterialButton

    private lateinit var sessionResolver: SplashSessionResolver

    private var masterAnimator: AnimatorSet? = null
    private var pendingCheckRunnable: Runnable? = null
    private var pendingFallbackFinish: Runnable? = null

    private var resolvedDestination: SplashDestination? = null
    private var isSequenceFinished: Boolean = false
    private var hasNavigated: Boolean = false
    private var useSharedElementOnExit: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_splash)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        bindViews()
        applySystemBarInsets(splashRoot, findViewById(R.id.splashContainer))
        renderWordmarkSpans()
        renderAppVersion()

        sessionResolver = SplashSessionResolver(SessionHandler(this))
        retryButton.setOnClickListener {
            resetSplashOverlays()
            startSessionCheck()
            startSplashAnimationSequence()
        }

        startSessionCheck()
        startSplashAnimationSequence()
    }

    override fun onStop() {
        super.onStop()
        if (hasNavigated && useSharedElementOnExit && !isFinishing) {
            finish()
        }
    }

    override fun onDestroy() {
        clearPendingCallbacks()
        masterAnimator?.cancel()
        masterAnimator = null
        super.onDestroy()
    }

    private fun bindViews() {
        splashRoot = findViewById(R.id.splashRoot)
        brandGroup = findViewById(R.id.brandGroup)
        logoView = findViewById(R.id.laporMasLogoView)
        wordmarkGroup = findViewById(R.id.wordmarkGroup)
        wordmarkTitle = findViewById(R.id.wordmarkTitle)
        taglineText = findViewById(R.id.tagline)
        versionLabel = findViewById(R.id.versionLabel)
        blueZoomCircle = findViewById(R.id.splashBlueZoomCircle)
        blueHeroOverlay = findViewById(R.id.splashBlueHeroOverlay)

        loadingPanel = findViewById(R.id.loadingPanel)
        errorPanel = findViewById(R.id.errorPanel)
        errorMessage = findViewById(R.id.errorMessage)
        retryButton = findViewById(R.id.retryButton)
    }

    private fun renderWordmarkSpans() {
        val prefix = getString(R.string.lapormas_brand_prefix)
        val suffix = getString(R.string.lapormas_brand_suffix)
        val spannable = SpannableStringBuilder(prefix).append(suffix)
        spannable.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(this, R.color.white)),
            0,
            prefix.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        spannable.setSpan(
            ForegroundColorSpan(ContextCompat.getColor(this, R.color.lapormas_splash_mas_blue)),
            prefix.length,
            prefix.length + suffix.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        wordmarkTitle.text = spannable
    }

    private fun renderAppVersion() {
        val versionName = readAppVersionName(this, DEFAULT_VERSION)
        versionLabel.text = getString(R.string.splash_version_format, versionName)
    }

    private fun resetSplashOverlays() {
        isSequenceFinished = false
        resolvedDestination = null
        hasNavigated = false
        blueZoomCircle.visibility = View.INVISIBLE
        blueZoomCircle.alpha = 0f
        blueZoomCircle.scaleX = 1f
        blueZoomCircle.scaleY = 1f
        blueHeroOverlay.visibility = View.INVISIBLE
        blueHeroOverlay.alpha = 0f
        logoView.scaleX = 1f
        logoView.scaleY = 1f
        logoView.alpha = 1f
        logoView.translationX = 0f
        versionLabel.alpha = 1f
    }

    private fun startSplashAnimationSequence() {
        masterAnimator?.cancel()

        if (SiagaMotion.isReducedMotionEnabled(this)) {
            logoView.showFinalStateImmediately()
            brandGroup.post {
                if (isFinishing || isDestroyed) return@post
                val density = resources.displayMetrics.density
                val gapPx = 10f * density
                val logoW = logoView.width.toFloat().coerceAtLeast(104f * density)
                val wordW = wordmarkGroup.width.toFloat().coerceAtLeast(150f * density)
                val offsets = SplashAnimationMath.computeLockupOffsets(logoW, wordW, gapPx, 18f * density)
                logoView.translationX = offsets.logoExpandedTx
                wordmarkGroup.translationX = offsets.wordExpandedTx
                wordmarkGroup.alpha = 1f
            }
            brandGroup.alpha = 0f
            brandGroup.animate()
                .alpha(1f)
                .setDuration(SiagaMotion.REDUCED_FADE_MS)
                .withEndAction {
                    isSequenceFinished = true
                    maybeNavigateToMain()
                }
                .start()
            return
        }

        logoView.resetForAnimation()
        wordmarkGroup.alpha = 0f

        splashRoot.post {
            if (isFinishing || isDestroyed) return@post
            val density = resources.displayMetrics.density
            val gapPx = 10f * density
            val logoW = logoView.width.toFloat().coerceAtLeast(104f * density)
            val wordW = wordmarkGroup.width.toFloat().coerceAtLeast(150f * density)
            val offsets = SplashAnimationMath.computeLockupOffsets(logoW, wordW, gapPx, 18f * density)

            wordmarkGroup.translationX = offsets.wordStartTx

            val phase1 = buildPhase1Animator()
            val phase2 = buildPhase2Animator(offsets.logoExpandedTx, offsets.wordStartTx, offsets.wordExpandedTx, density)
            val phase3 = buildPhase3Animator(offsets.logoExpandedTx, offsets.wordExpandedTx, offsets.wordStartTx)

            masterAnimator = AnimatorSet().apply {
                playSequentially(phase1, phase2, phase3)
                addListener(
                    object : AnimatorListenerAdapter() {
                        private var canceled = false
                        override fun onAnimationCancel(animation: Animator) {
                            canceled = true
                        }

                        override fun onAnimationEnd(animation: Animator) {
                            if (!canceled && !isFinishing && !isDestroyed) {
                                isSequenceFinished = true
                                maybeNavigateToMain()
                            }
                        }
                    },
                )
                start()
            }
        }
    }

    private fun buildPhase1Animator(): AnimatorSet {
        val megaAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 440L
            interpolator = OvershootInterpolator(1.65f)
            addUpdateListener { logoView.megaphoneProgress = it.animatedValue as Float }
        }
        val wave1Anim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 280L
            duration = 240L
            interpolator = DecelerateInterpolator()
            addUpdateListener { logoView.wave1Progress = it.animatedValue as Float }
        }
        val wave2Anim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 380L
            duration = 240L
            interpolator = DecelerateInterpolator()
            addUpdateListener { logoView.wave2Progress = it.animatedValue as Float }
        }
        val wave3Anim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 480L
            duration = 240L
            interpolator = DecelerateInterpolator()
            addUpdateListener { logoView.wave3Progress = it.animatedValue as Float }
        }
        val pulseAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 520L
            duration = 480L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { logoView.pulseProgress = it.animatedValue as Float }
        }
        return AnimatorSet().apply {
            playTogether(megaAnim, wave1Anim, wave2Anim, wave3Anim, pulseAnim)
        }
    }

    private fun buildPhase2Animator(
        logoExpandedTx: Float,
        wordStartTx: Float,
        wordExpandedTx: Float,
        density: Float,
    ): AnimatorSet {
        val logoShift = ObjectAnimator.ofFloat(logoView, View.TRANSLATION_X, 0f, logoExpandedTx)
        val wordSlide = ObjectAnimator.ofFloat(wordmarkGroup, View.TRANSLATION_X, wordStartTx, wordExpandedTx)
        val wordFade = ObjectAnimator.ofFloat(wordmarkGroup, View.ALPHA, 0f, 1f)
        val taglineLift = ObjectAnimator.ofFloat(taglineText, View.TRANSLATION_Y, 8f * density, 0f)
        return AnimatorSet().apply {
            duration = PHASE_2_WORDMARK_MS
            interpolator = DecelerateInterpolator(1.3f)
            playTogether(logoShift, wordSlide, wordFade, taglineLift)
        }
    }

    private fun buildPhase3Animator(
        logoExpandedTx: Float,
        wordExpandedTx: Float,
        wordStartTx: Float,
    ): AnimatorSet {
        val retractSet = AnimatorSet().apply {
            startDelay = PHASE_3_HOLD_MS
            duration = PHASE_3_RETRACT_MS
            interpolator = AccelerateInterpolator(1.1f)
            playTogether(
                ObjectAnimator.ofFloat(logoView, View.TRANSLATION_X, logoExpandedTx, 0f),
                ObjectAnimator.ofFloat(wordmarkGroup, View.TRANSLATION_X, wordExpandedTx, wordStartTx),
                ObjectAnimator.ofFloat(wordmarkGroup, View.ALPHA, 1f, 0f),
            )
        }

        val rootW = splashRoot.width.toFloat().coerceAtLeast(1080f)
        val rootH = splashRoot.height.toFloat().coerceAtLeast(1920f)
        val circleBase = blueZoomCircle.width.toFloat().coerceAtLeast(72f * resources.displayMetrics.density)
        val maxCircleScale = SplashAnimationMath.computeFullScreenCoverScale(rootW, rootH, circleBase)

        val zoomAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = PHASE_3_ZOOM_MS
            interpolator = AccelerateDecelerateInterpolator()
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        blueZoomCircle.visibility = View.VISIBLE
                        blueZoomCircle.alpha = 0f
                        blueZoomCircle.scaleX = 0.2f
                        blueZoomCircle.scaleY = 0.2f
                    }
                },
            )
            addUpdateListener { animator ->
                val v = animator.animatedValue as Float
                val circleScale = 0.2f + (maxCircleScale - 0.2f) * v
                blueZoomCircle.alpha = (v / 0.18f).coerceIn(0f, 1f)
                blueZoomCircle.scaleX = circleScale
                blueZoomCircle.scaleY = circleScale

                val logoScale = 1f + 3.4f * v
                logoView.scaleX = logoScale
                logoView.scaleY = logoScale
                logoView.alpha = (1f - v * 1.35f).coerceIn(0f, 1f)
                versionLabel.alpha = (1f - v * 2.4f).coerceIn(0f, 1f)

                if (v >= 0.94f && blueHeroOverlay.visibility != View.VISIBLE) {
                    blueHeroOverlay.visibility = View.VISIBLE
                    blueHeroOverlay.alpha = 1f
                }
            }
        }

        return AnimatorSet().apply {
            playSequentially(retractSet, zoomAnim)
        }
    }

    private fun startSessionCheck() {
        pendingCheckRunnable?.let(mainHandler::removeCallbacks)
        renderState(SplashUiState.CheckingSession)

        val checkRunnable = Runnable {
            val state = sessionResolver.resolve(getString(R.string.splash_error_fallback))
            renderState(state)
        }
        pendingCheckRunnable = checkRunnable
        mainHandler.postDelayed(checkRunnable, Config.SPLASH_SCREEN_DELAY)
    }

    private fun renderState(state: SplashUiState) {
        when (state) {
            SplashUiState.CheckingSession -> {
                errorPanel.visibility = View.GONE
                loadingPanel.contentDescription = getString(R.string.splash_status_checking)
            }

            is SplashUiState.Navigate -> {
                errorPanel.visibility = View.GONE
                loadingPanel.contentDescription = when (state.destination) {
                    SplashDestination.LOGIN -> getString(R.string.splash_status_to_login)
                    SplashDestination.HOME -> getString(R.string.splash_status_to_home)
                }
                resolvedDestination = state.destination
                maybeNavigateToMain()
            }

            is SplashUiState.Error -> {
                masterAnimator?.cancel()
                blueZoomCircle.visibility = View.INVISIBLE
                blueHeroOverlay.visibility = View.INVISIBLE
                loadingPanel.visibility = View.GONE
                errorPanel.visibility = View.VISIBLE
                errorMessage.text = state.message
                retryButton.requestFocus()
            }
        }
    }

    private fun maybeNavigateToMain() {
        val destination = resolvedDestination ?: return
        if (!isSequenceFinished || hasNavigated || isFinishing || isDestroyed) return
        hasNavigated = true

        val reducedMotion = SiagaMotion.isReducedMotionEnabled(this)
        val morphEligible = SplashAnimationMath.shouldUseHeroMorph(destination, reducedMotion)

        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_DESTINATION, destination.name)
            putExtra(Config.EXTRA_FROM_SPLASH_MORPH, morphEligible)
        }

        if (morphEligible) {
            useSharedElementOnExit = true
            blueHeroOverlay.visibility = View.VISIBLE
            blueHeroOverlay.alpha = 1f
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                this,
                blueHeroOverlay,
                Config.TRANSITION_HERO_CARD,
            )
            startActivity(intent, options.toBundle())

            val finishRunnable = Runnable {
                if (!isFinishing && !isDestroyed) finish()
            }
            pendingFallbackFinish = finishRunnable
            mainHandler.postDelayed(finishRunnable, SHARED_EXIT_FALLBACK_FINISH_MS)
        } else {
            useSharedElementOnExit = false
            val options = ActivityOptionsCompat.makeCustomAnimation(
                this,
                R.anim.anim_fade_enter_short,
                R.anim.anim_fade_exit_short,
            )
            startActivity(intent, options.toBundle())
            finish()
        }
    }

    private fun clearPendingCallbacks() {
        pendingCheckRunnable?.let(mainHandler::removeCallbacks)
        pendingFallbackFinish?.let(mainHandler::removeCallbacks)
        pendingCheckRunnable = null
        pendingFallbackFinish = null
    }

    private companion object {
        const val DEFAULT_VERSION = "1.0"
        const val PHASE_2_WORDMARK_MS = 680L
        const val PHASE_3_HOLD_MS = 450L
        const val PHASE_3_RETRACT_MS = 260L
        const val PHASE_3_ZOOM_MS = 650L
        const val SHARED_EXIT_FALLBACK_FINISH_MS = 1200L
    }
}
