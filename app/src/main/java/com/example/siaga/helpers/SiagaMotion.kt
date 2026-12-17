package com.example.siaga.helpers

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.transition.ChangeBounds
import androidx.transition.Fade
import androidx.transition.TransitionManager
import androidx.transition.TransitionSet
import com.example.siaga.R
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec
import com.google.android.material.progressindicator.IndeterminateDrawable
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Contextual motion coordinator implementing Siaga's 8 cohesive motion techniques:
 * 1) Shared Element transitions, 2) Damped Spring physics (stiffness=350, damping=28),
 * 3) Morphing CTA buttons, 4) 40ms staggered list reveals, 5) Smooth layout reflow,
 * 6) Tabular rolling numbers, 7) Asymmetric overlay timing (250ms in / 150ms out),
 * and 8) System & in-app Reduced Motion fallback.
 */
object SiagaMotion {

    const val DEFAULT_STIFFNESS = 350f
    const val DEFAULT_DAMPING = 28f
    const val STAGGER_STEP_MS = 40L
    const val OVERLAY_ENTER_MS = 250L
    const val OVERLAY_EXIT_MS = 150L
    const val REDUCED_FADE_MS = 140L

    private const val TAG_LAST_ROLL_VALUE = -10948271
    private const val TAG_IDLE_TEXT = -10948272
    private const val TAG_IDLE_ICON = -10948273
    private const val TAG_IDLE_BG_TINT = -10948274

    /**
     * Exact analytical damped harmonic oscillator curve normalized cleanly so t=0 -> 0 and t=1 -> 1.
     */
    class SpringInterpolator(
        private val stiffness: Float = DEFAULT_STIFFNESS,
        private val damping: Float = DEFAULT_DAMPING,
        private val settleSeconds: Float = 0.42f,
    ) : TimeInterpolator {
        override fun getInterpolation(input: Float): Float =
            evaluateSpring(input, stiffness, damping, settleSeconds)
    }

    fun isReducedMotionEnabled(context: Context): Boolean {
        val systemAnimScale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
        } catch (_: Exception) {
            1.0f
        }
        val systemTransitionScale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
                1.0f,
            )
        } catch (_: Exception) {
            1.0f
        }
        val userPref = SessionHandler(context).isReducedMotionPreferred()
        return shouldReduceMotion(systemAnimScale, systemTransitionScale, userPref)
    }

    // 1. Shared Element Transition (with safe Reduced Motion cross-fade fallback)
    fun launchWithSharedElement(
        activity: Activity,
        intent: Intent,
        sharedView: View?,
        transitionName: String,
        launcher: ActivityResultLauncher<Intent>? = null,
    ) {
        val reduced = isReducedMotionEnabled(activity)
        val optionsBundle: Bundle? = if (!reduced && sharedView != null) {
            ViewCompat.setTransitionName(sharedView, transitionName)
            intent.putExtra(EXTRA_SHARED_TRANSITION_NAME, transitionName)
            ActivityOptionsCompat.makeSceneTransitionAnimation(activity, sharedView, transitionName).toBundle()
        } else {
            null
        }
        if (launcher != null) {
            launcher.launch(
                intent,
                optionsBundle?.let {
                    ActivityOptionsCompat.makeSceneTransitionAnimation(activity, sharedView!!, transitionName)
                },
            )
        } else {
            activity.startActivity(intent, optionsBundle)
        }
        if (reduced) {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(R.anim.anim_fade_enter_short, R.anim.anim_fade_exit_short)
        }
    }

    fun bindIncomingSharedElement(activity: Activity, targetView: View) {
        val name = activity.intent.getStringExtra(EXTRA_SHARED_TRANSITION_NAME)
        if (!name.isNullOrBlank()) {
            ViewCompat.setTransitionName(targetView, name)
        }
    }

    // 2. Spring Physics (Tabs, Toggles, Accordions, Interactive Panels)
    fun springPop(
        view: View,
        fromScale: Float = 0.92f,
        durationMs: Long = 380L,
    ) {
        view.animate().cancel()
        if (isReducedMotionEnabled(view.context)) {
            view.scaleX = 1f
            view.scaleY = 1f
            view.alpha = 0.72f
            view.animate().alpha(1f).setDuration(REDUCED_FADE_MS).start()
            return
        }
        view.scaleX = fromScale
        view.scaleY = fromScale
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(durationMs)
            .setInterpolator(SpringInterpolator())
            .start()
    }

    fun springSlideUp(
        panel: View,
        distanceDp: Float = 24f,
        durationMs: Long = 380L,
    ) {
        panel.animate().cancel()
        if (isReducedMotionEnabled(panel.context)) {
            panel.translationY = 0f
            panel.alpha = 0f
            panel.animate().alpha(1f).setDuration(REDUCED_FADE_MS).start()
            return
        }
        val px = distanceDp * panel.resources.displayMetrics.density
        panel.translationY = px
        panel.alpha = 0f
        panel.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(durationMs)
            .setInterpolator(SpringInterpolator())
            .start()
    }

    fun toggleSpringAccordion(
        sceneRoot: ViewGroup,
        contentView: View,
        chevronView: View?,
        expanded: Boolean,
    ) {
        val reduced = isReducedMotionEnabled(sceneRoot.context)
        val transition = if (reduced) {
            Fade().setDuration(REDUCED_FADE_MS)
        } else {
            TransitionSet()
                .addTransition(ChangeBounds())
                .addTransition(Fade())
                .setDuration(320L)
                .setInterpolator(SpringInterpolator())
        }
        TransitionManager.beginDelayedTransition(sceneRoot, transition)
        contentView.visibility = if (expanded) View.VISIBLE else View.GONE
        chevronView?.let { chev ->
            chev.animate().cancel()
            val targetAngle = if (expanded) 180f else 0f
            if (reduced) {
                chev.rotation = targetAngle
            } else {
                chev.animate()
                    .rotation(targetAngle)
                    .setDuration(300L)
                    .setInterpolator(SpringInterpolator())
                    .start()
            }
        }
    }

    // 3. Morphing CTA Button States (Idle Text -> Circular Spinner -> Success / Error)
    fun morphButtonLoading(
        button: MaterialButton,
        loadingText: CharSequence,
        parentContainer: ViewGroup? = button.parent as? ViewGroup,
    ) {
        if (button.getTag(TAG_IDLE_TEXT) == null) {
            button.setTag(TAG_IDLE_TEXT, button.text)
            button.setTag(TAG_IDLE_ICON, button.icon)
            button.setTag(TAG_IDLE_BG_TINT, button.backgroundTintList)
        }
        parentContainer?.let { beginSmoothReflow(it, durationMs = 200L) }
        button.isEnabled = false
        button.text = loadingText

        val spec = CircularProgressIndicatorSpec(button.context, null).apply {
            indicatorSize = (18 * button.resources.displayMetrics.density).toInt()
            trackThickness = (2.5f * button.resources.displayMetrics.density).toInt()
            indicatorColors = intArrayOf(button.currentTextColor)
        }
        val spinner = IndeterminateDrawable.createCircularDrawable(button.context, spec)
        button.icon = spinner
        button.iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
        button.iconTint = ColorStateList.valueOf(button.currentTextColor)
        spinner.start()
    }

    fun morphButtonSuccess(
        button: MaterialButton,
        successText: CharSequence,
        onComplete: (() -> Unit)? = null,
    ) {
        (button.parent as? ViewGroup)?.let { beginSmoothReflow(it, durationMs = 220L) }
        button.isEnabled = false
        button.text = successText
        button.icon = ContextCompat.getDrawable(button.context, R.drawable.ic_check_circle_green)
        button.iconTint = null
        button.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(button.context, R.color.siaga_status_resolved_fg),
        )
        springPop(button, fromScale = 0.95f, durationMs = 280L)
        if (onComplete != null) {
            button.postDelayed(onComplete, if (isReducedMotionEnabled(button.context)) 140L else 380L)
        }
    }

    fun morphButtonErrorReset(
        button: MaterialButton,
        restoreText: CharSequence? = null,
    ) {
        (button.parent as? ViewGroup)?.let { beginSmoothReflow(it, durationMs = 200L) }
        val savedText = restoreText ?: (button.getTag(TAG_IDLE_TEXT) as? CharSequence) ?: button.text
        val savedIcon = button.getTag(TAG_IDLE_ICON) as? Drawable
        val savedBg = button.getTag(TAG_IDLE_BG_TINT) as? ColorStateList
        button.isEnabled = true
        button.text = savedText
        button.icon = savedIcon
        if (savedBg != null) {
            button.backgroundTintList = savedBg
        }
        if (!isReducedMotionEnabled(button.context)) {
            val delta = 6f * button.resources.displayMetrics.density
            ValueAnimator.ofFloat(0f, -delta, delta, -delta * 0.5f, 0f).apply {
                duration = 280L
                addUpdateListener { button.translationX = it.animatedValue as Float }
                start()
            }
        }
    }

    // 4. Stagger Reveal (40ms step per item + slight rise + fade-in)
    fun staggerRevealChildren(
        container: ViewGroup,
        staggerMs: Long = STAGGER_STEP_MS,
        maxAnimatedItems: Int = 10,
    ) {
        val count = container.childCount
        if (count == 0) return
        val reduced = isReducedMotionEnabled(container.context)
        val risePx = 14f * container.resources.displayMetrics.density

        for (i in 0 until count) {
            val child = container.getChildAt(i)
            if (child.visibility != View.VISIBLE) continue
            child.animate().cancel()
            if (reduced) {
                child.translationY = 0f
                child.alpha = 0f
                child.animate()
                    .alpha(1f)
                    .setStartDelay(0L)
                    .setDuration(REDUCED_FADE_MS)
                    .start()
            } else {
                val delay = (i.coerceAtMost(maxAnimatedItems) * staggerMs)
                child.alpha = 0f
                child.translationY = risePx
                child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(delay)
                    .setDuration(260L)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .start()
            }
        }
    }

    // 5. Layout Animation (Smooth Reflow for filter/search/sort changes)
    fun beginSmoothReflow(
        sceneRoot: ViewGroup,
        durationMs: Long = 240L,
    ) {
        val reduced = isReducedMotionEnabled(sceneRoot.context)
        val transition = if (reduced) {
            Fade().setDuration(REDUCED_FADE_MS)
        } else {
            TransitionSet()
                .addTransition(ChangeBounds())
                .addTransition(Fade())
                .setDuration(durationMs)
                .setInterpolator(DecelerateInterpolator(1.5f))
        }
        TransitionManager.beginDelayedTransition(sceneRoot, transition)
    }

    // 6. Rolling Numbers (`tabular-nums` + vertical digit odometer feel)
    fun enableTabularNums(textView: TextView) {
        textView.fontFeatureSettings = "tnum"
    }

    fun rollInt(
        textView: TextView,
        targetValue: Int,
        durationMs: Long = 440L,
        formatter: (Int) -> String = { it.toString() },
    ) {
        enableTabularNums(textView)
        val prev = (textView.getTag(TAG_LAST_ROLL_VALUE) as? Int)
        textView.setTag(TAG_LAST_ROLL_VALUE, targetValue)

        if (prev == null || prev == targetValue) {
            textView.text = formatter(targetValue)
            return
        }

        if (isReducedMotionEnabled(textView.context)) {
            textView.animate().cancel()
            textView.alpha = 0.35f
            textView.text = formatter(targetValue)
            textView.animate().alpha(1f).setDuration(REDUCED_FADE_MS).start()
            return
        }

        val shiftPx = 8f * textView.resources.displayMetrics.density
        ValueAnimator.ofInt(prev, targetValue).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener { anim ->
                val cur = anim.animatedValue as Int
                textView.text = formatter(cur)
                val f = anim.animatedFraction
                textView.translationY = if (f < 0.5f) -shiftPx * f else shiftPx * (1f - f)
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        textView.translationY = 0f
                        textView.text = formatter(targetValue)
                    }
                },
            )
            start()
        }
    }

    // 7. Asymmetric Overlay Enter (250ms ease-out) / Exit (150ms ease-in)
    fun showDialogAsymmetric(dialog: Dialog): Dialog {
        val styleRes = if (isReducedMotionEnabled(dialog.context)) {
            R.style.SiagaReducedDialogAnim
        } else {
            R.style.SiagaOverlayDialogAnim
        }
        dialog.window?.attributes?.windowAnimations = styleRes
        dialog.show()
        return dialog
    }

    fun showBottomSheetAsymmetric(dialog: BottomSheetDialog): BottomSheetDialog {
        val styleRes = if (isReducedMotionEnabled(dialog.context)) {
            R.style.SiagaReducedDialogAnim
        } else {
            R.style.SiagaBottomSheetAnim
        }
        dialog.window?.attributes?.windowAnimations = styleRes
        dialog.show()
        return dialog
    }

    fun showBannerAsymmetric(banner: View, visible: Boolean) {
        val reduced = isReducedMotionEnabled(banner.context)
        banner.animate().cancel()
        if (visible) {
            if (banner.visibility == View.VISIBLE && banner.alpha >= 0.99f) return
            banner.visibility = View.VISIBLE
            banner.alpha = 0f
            banner.translationY = if (reduced) 0f else -8f * banner.resources.displayMetrics.density
            banner.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(if (reduced) REDUCED_FADE_MS else OVERLAY_ENTER_MS)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        } else {
            if (banner.visibility == View.GONE) return
            banner.animate()
                .alpha(0f)
                .translationY(if (reduced) 0f else -6f * banner.resources.displayMetrics.density)
                .setDuration(if (reduced) 120L else OVERLAY_EXIT_MS)
                .setInterpolator(AccelerateInterpolator(1.4f))
                .withEndAction {
                    banner.visibility = View.GONE
                    banner.alpha = 1f
                    banner.translationY = 0f
                }
                .start()
        }
    }

    // Pure math helpers (directly unit-tested in SiagaMotionTest)
    internal fun computeDampingRatio(stiffness: Float, damping: Float): Float {
        if (stiffness <= 0f) return 1f
        return (damping / (2f * sqrt(stiffness))).coerceAtLeast(0.1f)
    }

    internal fun evaluateSpring(
        input: Float,
        stiffness: Float = DEFAULT_STIFFNESS,
        damping: Float = DEFAULT_DAMPING,
        settleSeconds: Float = 0.42f,
    ): Float {
        val u = input.coerceIn(0f, 1f)
        if (u <= 0f) return 0f
        if (u >= 1f) return 1f

        val t = u * settleSeconds
        val omega0 = sqrt(stiffness.coerceAtLeast(1f))
        val zeta = computeDampingRatio(stiffness, damping)

        val displacement = when {
            zeta < 0.999f -> {
                val omegaD = omega0 * sqrt(1f - zeta * zeta)
                val envelope = exp(-zeta * omega0 * t)
                val body = cos(omegaD * t) + (zeta / sqrt(1f - zeta * zeta)) * sin(omegaD * t)
                envelope * body
            }
            else -> {
                exp(-omega0 * t) * (1f + omega0 * t)
            }
        }
        return (1f - displacement).coerceIn(0f, 1.08f)
    }

    internal fun shouldReduceMotion(
        systemAnimatorScale: Float,
        systemTransitionScale: Float,
        inAppReducedMotionPref: Boolean,
    ): Boolean = inAppReducedMotionPref || systemAnimatorScale <= 0f || systemTransitionScale <= 0f

    const val EXTRA_SHARED_TRANSITION_NAME = "extra_siaga_shared_transition"
}
