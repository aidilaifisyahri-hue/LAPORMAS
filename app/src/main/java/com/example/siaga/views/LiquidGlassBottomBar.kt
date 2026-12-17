package com.example.siaga.views

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect as AndroidRect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import com.example.siaga.R
import java.lang.ref.WeakReference
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Navigation tab item metadata for [LiquidGlassBottomBar].
 */
data class LiquidGlassTabItem(
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
)

/**
 * Pure geometric parameters for carving a C1-continuous concave notch into the bar top edge.
 */
data class ConcaveNotchGeometry(
    val filletOffsetX: Float,
    val filletCenterY: Float,
    val joinAngleDeg: Float,
    val leftFilletSweepDeg: Float,
    val notchStartAngleDeg: Float,
    val notchSweepDeg: Float,
)

/**
 * Pure mathematical helpers for slot mapping, concave notch geometry, and liquid-lens physics.
 */
object LiquidGlassMath {

    fun defaultTabs(): List<LiquidGlassTabItem> = listOf(
        LiquidGlassTabItem("Beranda", LaporMasGlassIcons.HomeOutlined, LaporMasGlassIcons.HomeFilled),
        LiquidGlassTabItem("Cari", LaporMasGlassIcons.SearchOutlined, LaporMasGlassIcons.SearchFilled),
        LiquidGlassTabItem("Riwayat", LaporMasGlassIcons.HistoryOutlined, LaporMasGlassIcons.HistoryFilled),
        LiquidGlassTabItem("Profil", LaporMasGlassIcons.PersonOutlined, LaporMasGlassIcons.PersonFilled),
    )

    fun siagaTabs(): List<LiquidGlassTabItem> = listOf(
        LiquidGlassTabItem("Beranda", LaporMasGlassIcons.HomeOutlined, LaporMasGlassIcons.HomeFilled),
        LiquidGlassTabItem("Peta", LaporMasGlassIcons.MapOutlined, LaporMasGlassIcons.MapFilled),
        LiquidGlassTabItem("Laporan", LaporMasGlassIcons.ReportsOutlined, LaporMasGlassIcons.ReportsFilled),
        LiquidGlassTabItem("Profil", LaporMasGlassIcons.PersonOutlined, LaporMasGlassIcons.PersonFilled),
    )

    /** Maps selectable tab index (0..3) onto 5 slots (when center action is visible) or 4 slots. */
    fun slotIndexForTab(tabIndex: Int, showCenterAction: Boolean = true): Int {
        val clamped = tabIndex.coerceIn(0, 3)
        if (!showCenterAction) return clamped
        return when (clamped) {
            0 -> 0
            1 -> 1
            2 -> 3
            else -> 4
        }
    }

    /** Normalized X center (0f..1f) across the bar for selectable tab [tabIndex]. */
    fun tabCenterFraction(
        tabIndex: Int,
        showCenterAction: Boolean = true,
        rowInsetFraction: Float = 0f,
    ): Float {
        val slots = if (showCenterAction) 5f else 4f
        val safeInset = rowInsetFraction.coerceIn(0f, 0.15f)
        val innerFraction = (slotIndexForTab(tabIndex, showCenterAction) + 0.5f) / slots
        return safeInset + (1f - 2f * safeInset) * innerFraction
    }

    /** Nearest selectable tab (0..3) for a normalized X coordinate in `[0f, 1f]`. */
    fun nearestTabForFraction(
        fraction: Float,
        showCenterAction: Boolean = true,
        rowInsetFraction: Float = 0f,
    ): Int {
        val safeInset = rowInsetFraction.coerceIn(0f, 0.15f)
        val span = (1f - 2f * safeInset).coerceAtLeast(0.01f)
        val x = ((fraction - safeInset) / span).coerceIn(0f, 1f)
        return if (showCenterAction) {
            when {
                x < 0.2f -> 0
                x < 0.5f -> 1
                x < 0.8f -> 2
                else -> 3
            }
        } else {
            when {
                x < 0.25f -> 0
                x < 0.5f -> 1
                x < 0.75f -> 2
                else -> 3
            }
        }
    }

    /** Dimming bridge factor when lens glides between left (tabs 0-1) and right (tabs 2-3) wings. */
    fun bridgeAlphaForFraction(centerFraction: Float, showCenterAction: Boolean = true): Float {
        if (!showCenterAction) return 1f
        val distFromCenter = abs(centerFraction - 0.5f)
        return ((distFromCenter - 0.05f) / 0.09f).coerceIn(0.28f, 1f)
    }

    /** Subtle velocity-driven jelly elongation (`scaleX in 1f..1.16f`, area-preserving `scaleY <= 1f`). */
    fun computeJellyStretch(velocityPxPerSec: Float): Pair<Float, Float> {
        val extra = (abs(velocityPxPerSec) / 4800f).coerceIn(0f, 0.16f)
        val scaleX = 1f + extra
        val scaleY = 1f / sqrt(scaleX)
        return scaleX to scaleY
    }

    /** Computes tangent-continuous shoulder fillet and concave arc angles around the center button. */
    fun computeConcaveNotchGeometry(
        cutoutRadius: Float,
        circleCenterY: Float,
        filletRadius: Float,
    ): ConcaveNotchGeometry {
        val safeCutout = cutoutRadius.coerceAtLeast(1f)
        val safeFillet = filletRadius.coerceAtLeast(1f)
        val dy = circleCenterY - safeFillet
        val centerDist = safeCutout + safeFillet
        val dxSq = (centerDist * centerDist - dy * dy).coerceAtLeast(1f)
        val dx = sqrt(dxSq)

        val joinRad = atan2(dy, dx)
        val joinDeg = (joinRad * 180.0 / PI).toFloat()
        val leftFilletSweep = joinDeg - (-90f)
        val notchStartDeg = 180f + joinDeg
        val notchEndDeg = -joinDeg
        val notchSweep = notchEndDeg - notchStartDeg

        return ConcaveNotchGeometry(
            filletOffsetX = dx,
            filletCenterY = safeFillet,
            joinAngleDeg = joinDeg,
            leftFilletSweepDeg = leftFilletSweep,
            notchStartAngleDeg = notchStartDeg,
            notchSweepDeg = notchSweep,
        )
    }
}

/**
 * Custom Compose [Shape] carving a smooth symmetrical concave circular cutout into the
 * top-center edge of a floating stadium glass bar to cradle the elevated "Lapor" button.
 */
class NotchedGlassBarShape(
    private val actionRadius: Dp = 27.dp,
    private val notchGap: Dp = 7.dp,
    private val buttonCenterYFromBarTop: Dp = 2.dp,
    private val shoulderFilletRadius: Dp = 14.dp,
    private val cornerRadius: Dp = 40.dp,
) : Shape {

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = buildNotchedBarPath(size, density)
        return Outline.Generic(path)
    }

    fun buildNotchedBarPath(size: Size, density: Density): Path {
        val w = size.width
        val h = size.height
        val cornerR = with(density) { cornerRadius.toPx() }.coerceAtMost(h * 0.5f)
        val cutoutR = with(density) { (actionRadius + notchGap).toPx() }
        val buttonCy = with(density) { buttonCenterYFromBarTop.toPx() }
        val maxFillet = ((w * 0.5f - cornerR - cutoutR * 0.65f)).coerceAtLeast(4f)
        val filletR = with(density) { shoulderFilletRadius.toPx() }.coerceAtMost(maxFillet)

        val geom = LiquidGlassMath.computeConcaveNotchGeometry(
            cutoutRadius = cutoutR,
            circleCenterY = buttonCy,
            filletRadius = filletR,
        )

        val cx = w * 0.5f
        val leftFilletCx = (cx - geom.filletOffsetX).coerceAtLeast(cornerR + filletR)
        val rightFilletCx = (cx + geom.filletOffsetX).coerceAtMost(w - cornerR - filletR)

        return Path().apply {
            // Top-left stadium corner starting at (0, cornerR)
            moveTo(0f, cornerR)
            arcTo(
                rect = Rect(0f, 0f, cornerR * 2f, cornerR * 2f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )

            // Horizontal segment up to left shoulder fillet
            lineTo(leftFilletCx, 0f)

            // Left shoulder fillet curving into concave cutout
            arcTo(
                rect = Rect(
                    leftFilletCx - filletR,
                    0f,
                    leftFilletCx + filletR,
                    filletR * 2f,
                ),
                startAngleDegrees = -90f,
                sweepAngleDegrees = geom.leftFilletSweepDeg,
                forceMoveTo = false,
            )

            // Concave circular notch wrapping the center floating button
            arcTo(
                rect = Rect(
                    cx - cutoutR,
                    buttonCy - cutoutR,
                    cx + cutoutR,
                    buttonCy + cutoutR,
                ),
                startAngleDegrees = geom.notchStartAngleDeg,
                sweepAngleDegrees = geom.notchSweepDeg,
                forceMoveTo = false,
            )

            // Right shoulder fillet curving back onto top edge y = 0
            arcTo(
                rect = Rect(
                    rightFilletCx - filletR,
                    0f,
                    rightFilletCx + filletR,
                    filletR * 2f,
                ),
                startAngleDegrees = 180f - geom.joinAngleDeg,
                sweepAngleDegrees = geom.leftFilletSweepDeg,
                forceMoveTo = false,
            )

            // Horizontal segment to top-right stadium corner
            lineTo(w - cornerR, 0f)
            arcTo(
                rect = Rect(w - cornerR * 2f, 0f, w, cornerR * 2f),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )

            // Right vertical edge & bottom-right stadium corner
            lineTo(w, h - cornerR)
            arcTo(
                rect = Rect(w - cornerR * 2f, h - cornerR * 2f, w, h),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )

            // Bottom edge & bottom-left stadium corner
            lineTo(cornerR, h)
            arcTo(
                rect = Rect(0f, h - cornerR * 2f, cornerR * 2f, h),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            close()
        }
    }
}

/**
 * Interactive "Liquid Glass" Notched Bottom Navigation Bar tailored for LaporMas.
 * Supports spring-animated tap transitions, live backdrop refraction blur on Android 12+,
 * Light/Dark surface adaptation, and continuous horizontal drag scrubbing with jelly physics.
 */
@Composable
fun LiquidGlassBottomBar(
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    onCenterActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<LiquidGlassTabItem> = remember { LiquidGlassMath.defaultTabs() },
    centerLabel: String = "Lapor",
    showCenterAction: Boolean = true,
    barHeight: Dp = 80.dp,
    horizontalMargin: Dp = 16.dp,
    actionSize: Dp = 54.dp,
    notchGap: Dp = 7.dp,
    isDarkMode: Boolean = isSystemInDarkTheme(),
    accentColor: Color = Color(0xFF1967D2),
    backdropLayer: GraphicsLayer? = null,
    feedTopInRootPx: Float = 0f,
    backdropSourceView: View? = null,
) {
    require(tabs.size == 4) { "LiquidGlassBottomBar expects 4 side tabs." }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val buttonCenterYFromBarTop = 0.dp
    val rowInset = 8.dp
    val topProtrusion = if (showCenterAction) (actionSize / 2f) - buttonCenterYFromBarTop else 0.dp
    val totalOverlayHeight = barHeight + topProtrusion
    val notchedShape = remember(actionSize, notchGap, barHeight) {
        NotchedGlassBarShape(
            actionRadius = actionSize / 2f,
            notchGap = notchGap,
            buttonCenterYFromBarTop = buttonCenterYFromBarTop,
            shoulderFilletRadius = 14.dp,
            cornerRadius = barHeight / 2f,
        )
    }
    val barShape: Shape = if (showCenterAction) notchedShape else RoundedCornerShape(percent = 50)
    val hasHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        (backdropLayer != null || backdropSourceView != null)

    var barWidthPx by remember { mutableFloatStateOf(0f) }
    var barHeightPx by remember { mutableFloatStateOf(0f) }
    var barTopInRootPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragPreviewIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, 3)) }

    val rowInsetPx = with(density) { rowInset.toPx() }
    val rowInsetFraction = if (barWidthPx > 0f) (rowInsetPx / barWidthPx).coerceIn(0f, 0.1f) else 0.022f

    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val currentRowInsetFraction by rememberUpdatedState(rowInsetFraction)

    val lensCenterFraction = remember(showCenterAction) {
        Animatable(LiquidGlassMath.tabCenterFraction(selectedIndex, showCenterAction, rowInsetFraction))
    }
    val jellyVelocity = remember { Animatable(0f) }

    LaunchedEffect(selectedIndex, showCenterAction, isDragging, rowInsetFraction) {
        if (!isDragging) {
            val target = LiquidGlassMath.tabCenterFraction(
                selectedIndex,
                showCenterAction,
                rowInsetFraction,
            )
            launch {
                jellyVelocity.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                )
            }
            lensCenterFraction.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 360f,
                ),
            )
        }
    }

    val activeDisplayIndex = if (isDragging) dragPreviewIndex else selectedIndex.coerceIn(0, 3)

    // Cache all gradients & brushes across frames so animations allocate 0 objects per frame
    val inactiveTint = if (isDarkMode) Color(0xFFCBD5E1) else Color(0xFF1E293B)
    val glassBaseBrush = remember(isDarkMode, hasHardwareBlur) {
        val colors = if (isDarkMode) {
            listOf(
                Color(0xFF121826).copy(alpha = if (hasHardwareBlur) 0.64f else 0.84f),
                Color(0xFF0E1422).copy(alpha = if (hasHardwareBlur) 0.76f else 0.92f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = if (hasHardwareBlur) 0.62f else 0.86f),
                Color(0xFFF1F5F9).copy(alpha = if (hasHardwareBlur) 0.72f else 0.92f),
            )
        }
        Brush.verticalGradient(colors)
    }
    val topRimHighlight = if (isDarkMode) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.92f)
    val bottomRimShade = if (isDarkMode) Color.White.copy(alpha = 0.06f) else Color(0xFF94A3B8).copy(alpha = 0.24f)
    val lensFillBrush = remember(isDarkMode, accentColor) {
        if (isDarkMode) {
            Brush.verticalGradient(
                listOf(
                    accentColor.copy(alpha = 0.34f),
                    Color(0xFF1E3A5F).copy(alpha = 0.38f),
                    Color.White.copy(alpha = 0.10f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    Color.White.copy(alpha = 0.70f),
                    accentColor.copy(alpha = 0.16f),
                ),
            )
        }
    }
    val lensRimBrush = remember(isDarkMode, accentColor) {
        val rimColor = if (isDarkMode) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.96f)
        Brush.verticalGradient(
            listOf(
                rimColor,
                accentColor.copy(alpha = if (isDarkMode) 0.36f else 0.18f),
                rimColor.copy(alpha = 0.18f),
            ),
        )
    }
    val centerButtonBgBrush = remember(accentColor) {
        Brush.verticalGradient(
            listOf(
                accentColor.copy(alpha = 0.95f),
                accentColor,
            ),
        )
    }
    val centerButtonBorderBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.10f),
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = horizontalMargin, vertical = 10.dp)
            .height(totalOverlayHeight),
    ) {
        // Glass bar container aligned at BottomCenter so floating center button above it stays 100% touchable
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(barHeight)
                .onGloballyPositioned { coords ->
                    barWidthPx = coords.size.width.toFloat()
                    barHeightPx = coords.size.height.toFloat()
                    barTopInRootPx = coords.positionInRoot().y
                }
                .shadow(
                    elevation = if (isDarkMode) 18.dp else 14.dp,
                    shape = barShape,
                    ambientColor = Color.Black.copy(alpha = if (isDarkMode) 0.55f else 0.18f),
                    spotColor = accentColor.copy(alpha = if (isDarkMode) 0.28f else 0.14f),
                )
                .clip(barShape)
                .pointerInput(showCenterAction) {
                    val velocityTracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            if (barWidthPx <= 0f) return@detectHorizontalDragGestures
                            velocityTracker.resetTracking()
                            isDragging = true
                            val insetF = currentRowInsetFraction
                            val fraction = (startOffset.x / barWidthPx).coerceIn(insetF + 0.05f, 1f - insetF - 0.05f)
                            val hovered = LiquidGlassMath.nearestTabForFraction(fraction, showCenterAction, insetF)
                            dragPreviewIndex = hovered
                            scope.launch {
                                lensCenterFraction.snapTo(fraction)
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            if (barWidthPx <= 0f) return@detectHorizontalDragGestures
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val vx = velocityTracker.calculateVelocity().x
                            val insetF = currentRowInsetFraction
                            val fraction = (change.position.x / barWidthPx).coerceIn(insetF + 0.05f, 1f - insetF - 0.05f)
                            val hovered = LiquidGlassMath.nearestTabForFraction(fraction, showCenterAction, insetF)
                            if (hovered != dragPreviewIndex) {
                                dragPreviewIndex = hovered
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            scope.launch {
                                lensCenterFraction.snapTo(fraction)
                                jellyVelocity.snapTo(vx)
                            }
                        },
                        onDragEnd = {
                            val insetF = currentRowInsetFraction
                            val snapped = LiquidGlassMath.nearestTabForFraction(
                                lensCenterFraction.value,
                                showCenterAction,
                                insetF,
                            )
                            isDragging = false
                            if (snapped != currentSelectedIndex) {
                                currentOnTabSelected(snapped)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            scope.launch {
                                launch {
                                    jellyVelocity.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                    )
                                }
                                lensCenterFraction.animateTo(
                                    targetValue = LiquidGlassMath.tabCenterFraction(snapped, showCenterAction, insetF),
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                )
                            }
                        },
                        onDragCancel = {
                            val insetF = currentRowInsetFraction
                            isDragging = false
                            scope.launch {
                                launch {
                                    jellyVelocity.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 360f))
                                }
                                lensCenterFraction.animateTo(
                                    targetValue = LiquidGlassMath.tabCenterFraction(currentSelectedIndex, showCenterAction, insetF),
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                )
                            }
                        },
                    )
                },
        ) {
            // Layer A: Live frosted backdrop blur (Android 12+) or smooth multi-stop fallback
            if (backdropLayer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(radius = 22.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                        .drawWithContent {
                            translate(top = -(barTopInRootPx - feedTopInRootPx)) {
                                drawLayer(backdropLayer)
                            }
                        },
                )
            } else if (backdropSourceView != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AndroidView(
                    factory = { ctx -> GlassScrollBackdropView(ctx) },
                    update = { it.attachSource(backdropSourceView, isDarkMode, selectedIndex) },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Layer B: Translucent glass tint + subtle specular surface sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glassBaseBrush),
            )

            // Layer C: Specular outer border following active bar shape perimeter
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val outline = barShape.createOutline(size, layoutDirection, this)
                        val outlinePath = when (outline) {
                            is Outline.Generic -> outline.path
                            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                        }
                        val rimBrush = Brush.verticalGradient(
                            0f to topRimHighlight,
                            0.45f to topRimHighlight.copy(alpha = topRimHighlight.alpha * 0.45f),
                            1f to bottomRimShade,
                        )
                        val rimStroke = Stroke(width = 1.4.dp.toPx())
                        onDrawBehind {
                            drawPath(path = outlinePath, brush = rimBrush, style = rimStroke)
                        }
                    },
            )

            // Layer D: Uniform symmetrical circular Liquid Glass lens (read animated values only in layout/draw phases)
            if (barWidthPx > 0f && barHeightPx > 0f) {
                val slotCount = if (showCenterAction) 5f else 4f
                val innerSlotWPx = ((barWidthPx - 2f * rowInsetPx) / slotCount).coerceAtLeast(1f)
                val targetDiameterPx = with(density) { 64.dp.toPx() }
                val lensDiameterPx = min(targetDiameterPx, innerSlotWPx - with(density) { 2.dp.toPx() })
                    .coerceAtLeast(with(density) { 52.dp.toPx() })
                val lensSizeDp = with(density) { lensDiameterPx.toDp() }
                val lensOffsetY = ((barHeightPx - lensDiameterPx) * 0.5f).roundToInt()

                Box(
                    modifier = Modifier
                        .offset {
                            val lensOffsetX = (lensCenterFraction.value * barWidthPx - lensDiameterPx * 0.5f).roundToInt()
                            IntOffset(lensOffsetX, lensOffsetY)
                        }
                        .size(lensSizeDp)
                        .graphicsLayer {
                            val (stretchX, stretchY) = if (isDragging) {
                                LiquidGlassMath.computeJellyStretch(jellyVelocity.value)
                            } else {
                                1f to 1f
                            }
                            scaleX = stretchX
                            scaleY = stretchY
                            alpha = LiquidGlassMath.bridgeAlphaForFraction(
                                lensCenterFraction.value,
                                showCenterAction,
                            )
                        }
                        .clip(CircleShape)
                        .background(lensFillBrush)
                        .border(
                            width = 1.1.dp,
                            brush = lensRimBrush,
                            shape = CircleShape,
                        ),
                )
            }

            // Layer E: 4 navigation tabs + center bottom label slot (aligned symmetrically inside circles)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = rowInset),
                verticalAlignment = Alignment.Bottom,
            ) {
                LiquidTabSlot(
                    item = tabs[0],
                    isActive = activeDisplayIndex == 0,
                    accentColor = accentColor,
                    inactiveTint = inactiveTint,
                    onClick = { onTabSelected(0) },
                    modifier = Modifier.weight(1f),
                )
                LiquidTabSlot(
                    item = tabs[1],
                    isActive = activeDisplayIndex == 1,
                    accentColor = accentColor,
                    inactiveTint = inactiveTint,
                    onClick = { onTabSelected(1) },
                    modifier = Modifier.weight(1f),
                )

                // Center slot baseline label for "Lapor" matching the exact bottom baseline of the 4 tabs
                if (showCenterAction) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(bottom = 20.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Text(
                            text = centerLabel,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                LiquidTabSlot(
                    item = tabs[2],
                    isActive = activeDisplayIndex == 2,
                    accentColor = accentColor,
                    inactiveTint = inactiveTint,
                    onClick = { onTabSelected(2) },
                    modifier = Modifier.weight(1f),
                )
                LiquidTabSlot(
                    item = tabs[3],
                    isActive = activeDisplayIndex == 3,
                    accentColor = accentColor,
                    inactiveTint = inactiveTint,
                    onClick = { onTabSelected(3) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Floating Circular Center Action Button cradling neatly inside the top-center concave notch
        if (showCenterAction) {
            Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(actionSize)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = accentColor.copy(alpha = 0.45f),
                    spotColor = accentColor.copy(alpha = 0.55f),
                )
                .clip(CircleShape)
                .background(centerButtonBgBrush)
                .border(
                    width = 1.2.dp,
                    brush = centerButtonBorderBrush,
                    shape = CircleShape,
                )
                .clickable(
                    role = Role.Button,
                    onClickLabel = centerLabel,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCenterActionClick()
                    },
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LaporMasGlassIcons.Add,
                    contentDescription = centerLabel,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun LiquidTabSlot(
    item: LiquidGlassTabItem,
    isActive: Boolean,
    accentColor: Color,
    inactiveTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentTint by animateColorAsState(
        targetValue = if (isActive) accentColor else inactiveTint,
        animationSpec = tween(durationMillis = 180),
        label = "tabTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isActive) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "tabScale",
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(top = 18.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Crossfade(
            targetState = isActive,
            animationSpec = tween(durationMillis = 180),
            label = "tabIconCrossfade",
        ) { active ->
            Icon(
                imageVector = if (active) item.filledIcon else item.outlinedIcon,
                contentDescription = item.label,
                tint = contentTint,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
        }

        Text(
            text = item.label,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = contentTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Interactive Light/Dark theme Scaffold demo showcasing scrollable citizen report cards
 * passing smoothly beneath the translucent notched Liquid Glass bottom navigation bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiquidGlassLaporMasDemoScreen(
    initialDarkMode: Boolean = false,
    accentColor: Color = Color(0xFF1967D2),
    onBackClick: (() -> Unit)? = null,
) {
    var isDarkMode by remember { mutableStateOf(initialDarkMode) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var lastActionNote by remember { mutableStateOf("Geser atau ketuk tab untuk mencoba lensa Liquid Glass") }
    var feedTopInRootPx by remember { mutableFloatStateOf(0f) }

    val tabs = remember { LiquidGlassMath.defaultTabs() }
    val backdropGraphicsLayer = rememberGraphicsLayer()

    val scheme = if (isDarkMode) {
        darkColorScheme(
            primary = accentColor,
            background = Color(0xFF090E1A),
            surface = Color(0xFF111827),
            onBackground = Color(0xFFF1F5F9),
            onSurface = Color(0xFFF1F5F9),
        )
    } else {
        lightColorScheme(
            primary = accentColor,
            background = Color(0xFFF5F7FB),
            surface = Color.White,
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A),
        )
    }

    val sampleCards = remember {
        listOf(
            DemoFeedCard("Banjir Genangan Jl. Sudirman", "Drainase meluap 35 cm setelah hujan lebat", "Menunggu Verifikasi", Color(0xFF0284C7)),
            DemoFeedCard("Pohon Tumbang Jl. Antara", "Menutup sebagian lajur menuju dermaga", "Dalam Penanganan", Color(0xFF7C3AED)),
            DemoFeedCard("Gempa Terkini M 4.8", "Pusat gempa dangkal terpantau BMKG", "Informasi BMKG", Color(0xFFEA580C)),
            DemoFeedCard("Posko Evakuasi Balai Bengkalis", "Tersedia tenda darurat & logistik air bersih", "Siap Siaga", Color(0xFF16A34A)),
            DemoFeedCard("Longsor Tebing Pesisir Utara", "Disarankan memantau jalur alternatif", "Dipantau Petugas", Color(0xFFD97706)),
            DemoFeedCard("Kebakaran Lahan Semak", "Titik api terkendali oleh tim pemadam", "Selesai", Color(0xFF059669)),
            DemoFeedCard("Pasang Rob Pesisir", "Puncak pasang diprediksi pukul 19.30 WIB", "Waspada", Color(0xFF2563EB)),
        )
    }

    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color(0xFFDCE4F0), RoundedCornerShape(8.dp))
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_lapormas_logo_mark),
                                    contentDescription = "Logo LaporMas",
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "LaporMas Liquid Glass",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${tabs[selectedTab].label} · $lastActionNote",
                                    fontSize = 11.sp,
                                    color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF475569),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        if (onBackClick != null) {
                            IconButton(onClick = onBackClick) {
                                Icon(
                                    imageVector = LaporMasGlassIcons.ArrowBack,
                                    contentDescription = "Kembali",
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { isDarkMode = !isDarkMode }) {
                            Icon(
                                imageVector = if (isDarkMode) LaporMasGlassIcons.LightModeSun else LaporMasGlassIcons.DarkModeMoon,
                                contentDescription = if (isDarkMode) "Ubah ke Mode Terang" else "Ubah ke Mode Gelap",
                                tint = if (isDarkMode) Color(0xFFFACC15) else Color(0xFF1E293B),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isDarkMode) Color(0xFF0F1627) else Color.White,
                    ),
                )
            },
            containerColor = scheme.background,
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                // Record scrollable cards so LiquidGlassBottomBar refracts and blurs them behind the glass
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            feedTopInRootPx = coords.positionInRoot().y
                        }
                        .drawWithContent {
                            backdropGraphicsLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(backdropGraphicsLayer)
                        },
                    contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 126.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = accentColor,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Tab Aktif: ${tabs[selectedTab].label}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Gulir kartu di bawah ini untuk melihat konten menembus efek kaca buram, atau geser jari horizontal di atas tab bar.",
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }

                    items(sampleCards) { card ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDarkMode) Color(0xFF172033) else Color.White,
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(card.tint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(card.tint),
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = card.title,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        color = scheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = card.subtitle,
                                        fontSize = 12.5.sp,
                                        color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF475569),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(100.dp),
                                        color = card.tint.copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            text = card.badge,
                                            color = card.tint,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LiquidGlassBottomBar(
                    selectedIndex = selectedTab,
                    onTabSelected = { index ->
                        selectedTab = index
                        lastActionNote = "Tab ${tabs[index].label} dipilih"
                    },
                    onCenterActionClick = {
                        lastActionNote = "Tombol Lapor cepat ditekan"
                    },
                    isDarkMode = isDarkMode,
                    accentColor = accentColor,
                    backdropLayer = backdropGraphicsLayer,
                    feedTopInRootPx = feedTopInRootPx,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

private data class DemoFeedCard(
    val title: String,
    val subtitle: String,
    val badge: String,
    val tint: Color,
)

/**
 * Lightweight built-in Material 24dp ImageVector icons avoiding heavy icon-pack DEX overhead.
 */
object LaporMasGlassIcons {

    val HomeOutlined: ImageVector by lazy {
        ImageVector.Builder("HomeOutlined", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 10.5f)
                lineTo(12f, 3.5f)
                lineTo(21f, 10.5f)
                moveTo(5.5f, 8.8f)
                verticalLineTo(20f)
                horizontalLineTo(9.8f)
                verticalLineTo(14.2f)
                horizontalLineTo(14.2f)
                verticalLineTo(20f)
                horizontalLineTo(18.5f)
                verticalLineTo(8.8f)
            }
        }.build()
    }

    val HomeFilled: ImageVector by lazy {
        ImageVector.Builder("HomeFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3.2f)
                lineTo(3f, 10.4f)
                horizontalLineTo(5.5f)
                verticalLineTo(20.5f)
                horizontalLineTo(10f)
                verticalLineTo(14.5f)
                horizontalLineTo(14f)
                verticalLineTo(20.5f)
                horizontalLineTo(18.5f)
                verticalLineTo(10.4f)
                horizontalLineTo(21f)
                close()
            }
        }.build()
    }

    val SearchOutlined: ImageVector by lazy {
        ImageVector.Builder("SearchOutlined", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(10.5f, 4f)
                arcToRelative(6.5f, 6.5f, 0f, true, true, 0f, 13f)
                arcToRelative(6.5f, 6.5f, 0f, true, true, 0f, -13f)
                moveTo(15.4f, 15.4f)
                lineTo(20.2f, 20.2f)
            }
        }.build()
    }

    val SearchFilled: ImageVector by lazy {
        ImageVector.Builder("SearchFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(10.5f, 3.5f)
                arcToRelative(7f, 7f, 0f, true, true, 0f, 14f)
                arcToRelative(7f, 7f, 0f, true, true, 0f, -14f)
                close()
                moveTo(10.5f, 6.5f)
                arcToRelative(4f, 4f, 0f, true, false, 0f, 8f)
                arcToRelative(4f, 4f, 0f, true, false, 0f, -8f)
                close()
            }
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(15.5f, 15.5f)
                lineTo(20.5f, 20.5f)
            }
        }.build()
    }

    val HistoryOutlined: ImageVector by lazy {
        ImageVector.Builder("HistoryOutlined", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 12f)
                arcToRelative(8f, 8f, 0f, true, true, 2.34f, 5.66f)
                moveTo(4f, 7.2f)
                verticalLineTo(12f)
                horizontalLineTo(8.5f)
                moveTo(12f, 7.8f)
                verticalLineTo(12.2f)
                lineTo(15.2f, 14.2f)
            }
        }.build()
    }

    val HistoryFilled: ImageVector by lazy {
        ImageVector.Builder("HistoryFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(13f, 3f)
                arcToRelative(9f, 9f, 0f, false, false, -9f, 9f)
                horizontalLineTo(1.5f)
                lineTo(5.2f, 15.8f)
                lineTo(9.1f, 12f)
                horizontalLineTo(6.5f)
                arcToRelative(6.5f, 6.5f, 0f, true, true, 1.9f, 4.6f)
                lineTo(6.9f, 18.1f)
                arcTo(8.9f, 8.9f, 0f, true, false, 13f, 3f)
                close()
                moveTo(12f, 8f)
                verticalLineTo(13f)
                lineTo(16.2f, 15.5f)
                lineTo(17.1f, 14f)
                lineTo(13.6f, 11.9f)
                verticalLineTo(8f)
                close()
            }
        }.build()
    }

    val PersonOutlined: ImageVector by lazy {
        ImageVector.Builder("PersonOutlined", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4.5f)
                arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, 7f)
                arcToRelative(3.5f, 3.5f, 0f, true, true, 0f, -7f)
                moveTo(5f, 19.8f)
                curveTo(5f, 16.5f, 8f, 14.5f, 12f, 14.5f)
                curveTo(16f, 14.5f, 19f, 16.5f, 19f, 19.8f)
            }
        }.build()
    }

    val PersonFilled: ImageVector by lazy {
        ImageVector.Builder("PersonFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 4f)
                arcToRelative(4f, 4f, 0f, true, true, 0f, 8f)
                arcToRelative(4f, 4f, 0f, true, true, 0f, -8f)
                close()
                moveTo(4.5f, 20f)
                curveTo(4.5f, 16.2f, 7.8f, 14f, 12f, 14f)
                curveTo(16.2f, 14f, 19.5f, 16.2f, 19.5f, 20f)
                close()
            }
        }.build()
    }

    val Add: ImageVector by lazy {
        ImageVector.Builder("Add", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }.build()
    }

    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder("ArrowBack", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(11f, 6f)
                lineTo(5f, 12f)
                lineTo(11f, 18f)
            }
        }.build()
    }

    val LightModeSun: ImageVector by lazy {
        ImageVector.Builder("LightModeSun", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 7.5f)
                arcToRelative(4.5f, 4.5f, 0f, true, true, 0f, 9f)
                arcToRelative(4.5f, 4.5f, 0f, true, true, 0f, -9f)
                moveTo(12f, 2.5f)
                verticalLineTo(4.5f)
                moveTo(12f, 19.5f)
                verticalLineTo(21.5f)
                moveTo(2.5f, 12f)
                horizontalLineTo(4.5f)
                moveTo(19.5f, 12f)
                horizontalLineTo(21.5f)
                moveTo(5.3f, 5.3f)
                lineTo(6.7f, 6.7f)
                moveTo(17.3f, 17.3f)
                lineTo(18.7f, 18.7f)
                moveTo(5.3f, 18.7f)
                lineTo(6.7f, 17.3f)
                moveTo(17.3f, 6.7f)
                lineTo(18.7f, 5.3f)
            }
        }.build()
    }

    val DarkModeMoon: ImageVector by lazy {
        ImageVector.Builder("DarkModeMoon", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12.2f, 3.2f)
                arcToRelative(8.8f, 8.8f, 0f, true, false, 8.6f, 11.1f)
                arcToRelative(7.2f, 7.2f, 0f, false, true, -8.6f, -11.1f)
                close()
            }
        }.build()
    }

    val MapOutlined: ImageVector by lazy {
        ImageVector.Builder("MapOutlined", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 4.5f)
                lineTo(3.5f, 6.8f)
                verticalLineTo(19.5f)
                lineTo(9f, 17.2f)
                lineTo(15f, 19.5f)
                lineTo(20.5f, 17.2f)
                verticalLineTo(4.5f)
                lineTo(15f, 6.8f)
                close()
                moveTo(9f, 4.5f)
                verticalLineTo(17.2f)
                moveTo(15f, 6.8f)
                verticalLineTo(19.5f)
            }
        }.build()
    }

    val MapFilled: ImageVector by lazy {
        ImageVector.Builder("MapFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(20.5f, 3.5f)
                lineTo(15f, 5.6f)
                lineTo(9f, 3.5f)
                lineTo(3.4f, 5.4f)
                curveTo(3.15f, 5.5f, 3f, 5.75f, 3f, 6f)
                verticalLineTo(20f)
                curveTo(3f, 20.3f, 3.3f, 20.5f, 3.6f, 20.4f)
                lineTo(9f, 18.4f)
                lineTo(15f, 20.5f)
                lineTo(20.6f, 18.6f)
                curveTo(20.85f, 18.5f, 21f, 18.25f, 21f, 18f)
                verticalLineTo(4f)
                curveTo(21f, 3.65f, 20.75f, 3.4f, 20.5f, 3.5f)
                close()
                moveTo(15f, 18.5f)
                lineTo(9f, 16.4f)
                verticalLineTo(5.5f)
                lineTo(15f, 7.6f)
                close()
            }
        }.build()
    }

    val ReportsOutlined: ImageVector by lazy {
        ImageVector.Builder("ReportsOutlined", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 4f)
                horizontalLineTo(18f)
                arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
                verticalLineTo(18f)
                arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
                horizontalLineTo(6f)
                arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
                verticalLineTo(6f)
                arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
                close()
                moveTo(8f, 9f)
                horizontalLineTo(16f)
                moveTo(8f, 12.5f)
                horizontalLineTo(16f)
                moveTo(8f, 16f)
                horizontalLineTo(13f)
            }
        }.build()
    }

    val ReportsFilled: ImageVector by lazy {
        ImageVector.Builder("ReportsFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(6f, 3.5f)
                horizontalLineTo(18f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, 2.5f)
                verticalLineTo(18f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, 2.5f)
                horizontalLineTo(6f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, -2.5f, -2.5f)
                verticalLineTo(6f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, -2.5f)
                close()
                moveTo(7.5f, 8.2f)
                verticalLineTo(9.8f)
                horizontalLineTo(16.5f)
                verticalLineTo(8.2f)
                close()
                moveTo(7.5f, 11.7f)
                verticalLineTo(13.3f)
                horizontalLineTo(16.5f)
                verticalLineTo(11.7f)
                close()
                moveTo(7.5f, 15.2f)
                verticalLineTo(16.8f)
                horizontalLineTo(13.2f)
                verticalLineTo(15.2f)
                close()
            }
        }.build()
    }
}

/**
 * Throttled, 0.25x downsampled hardware-blurred backdrop View (Android 12+) for zero-jank
 * 60-120fps frosted glass over traditional XML ScrollViews. Captures only intersecting children
 * into a tiny reusable offscreen bitmap at most every ~32ms during active scroll changes.
 */
@RequiresApi(Build.VERSION_CODES.S)
private class GlassScrollBackdropView(context: Context) : View(context) {

    private var sourceRef: WeakReference<View>? = null
    private var darkMode: Boolean = false
    private var lastTabKey: Int = -1
    private var isCapturing: Boolean = false
    private var needsRefresh: Boolean = true
    private var lastCaptureMs: Long = 0L
    private var lastScrollY: Int = Int.MIN_VALUE

    private var smallBitmap: Bitmap? = null
    private var smallCanvas: Canvas? = null
    private val destRect = AndroidRect()
    private val srcLoc = IntArray(2)
    private val selfLoc = IntArray(2)
    private val childLoc = IntArray(2)
    private val blitPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val scheduledRefresh = Runnable {
        if (!isAttachedToWindow || isCapturing) return@Runnable
        needsRefresh = true
        invalidate()
    }

    private val scrollListener = ViewTreeObserver.OnScrollChangedListener {
        if (!isAttachedToWindow || isCapturing) return@OnScrollChangedListener
        val src = sourceRef?.get() ?: return@OnScrollChangedListener
        val currentScrollY = src.scrollY
        val now = SystemClock.uptimeMillis()
        if (currentScrollY == lastScrollY) return@OnScrollChangedListener

        if (now - lastCaptureMs >= REFRESH_INTERVAL_MS) {
            removeCallbacks(scheduledRefresh)
            needsRefresh = true
            invalidate()
        } else {
            removeCallbacks(scheduledRefresh)
            postDelayed(scheduledRefresh, REFRESH_INTERVAL_MS - (now - lastCaptureMs))
        }
    }

    init {
        setWillNotDraw(false)
        setRenderEffect(RenderEffect.createBlurEffect(28f, 28f, Shader.TileMode.CLAMP))
    }

    fun attachSource(sourceView: View, isDark: Boolean, tabKey: Int) {
        val existing = sourceRef?.get()
        if (existing === sourceView && darkMode == isDark && lastTabKey == tabKey) {
            return
        }
        darkMode = isDark
        lastTabKey = tabKey
        if (existing !== sourceView) {
            detachListeners()
            sourceRef = WeakReference(sourceView)
            if (isAttachedToWindow) {
                attachListeners(sourceView)
            }
        }
        needsRefresh = true
        invalidate()
    }

    private fun attachListeners(sourceView: View) {
        val observer = sourceView.viewTreeObserver
        if (observer.isAlive) {
            observer.addOnScrollChangedListener(scrollListener)
        }
    }

    private fun detachListeners() {
        removeCallbacks(scheduledRefresh)
        val observer = sourceRef?.get()?.viewTreeObserver
        if (observer != null && observer.isAlive) {
            observer.removeOnScrollChangedListener(scrollListener)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        sourceRef?.get()?.let(::attachListeners)
        needsRefresh = true
    }

    override fun onDetachedFromWindow() {
        detachListeners()
        smallBitmap?.recycle()
        smallBitmap = null
        smallCanvas = null
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        needsRefresh = true
    }

    private fun ensureBitmap(w: Int, h: Int): Boolean {
        val targetW = (w * DOWNSAMPLE_SCALE).toInt().coerceAtLeast(16)
        val targetH = (h * DOWNSAMPLE_SCALE).toInt().coerceAtLeast(8)
        val bmp = smallBitmap
        if (bmp != null && bmp.width == targetW && bmp.height == targetH) return true
        bmp?.recycle()
        smallBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        smallCanvas = Canvas(smallBitmap!!)
        return true
    }

    override fun onDraw(canvas: Canvas) {
        if (!isAttachedToWindow || width <= 0 || height <= 0) return
        val scrollHost = sourceRef?.get() ?: return
        if (!scrollHost.isShown || !ensureBitmap(width, height)) return

        if (needsRefresh && !isCapturing) {
            isCapturing = true
            try {
                captureIntersectingContent(scrollHost)
                lastCaptureMs = SystemClock.uptimeMillis()
                lastScrollY = scrollHost.scrollY
                needsRefresh = false
            } finally {
                isCapturing = false
            }
        }

        smallBitmap?.let { bmp ->
            destRect.set(0, 0, width, height)
            canvas.drawBitmap(bmp, null, destRect, blitPaint)
        }
    }

    private fun captureIntersectingContent(scrollHost: View) {
        val offCanvas = smallCanvas ?: return
        val hostGroup = (scrollHost as? ViewGroup)?.getChildAt(0) as? ViewGroup
        offCanvas.drawColor(if (darkMode) 0xFF0E1422.toInt() else 0xFFF7F9FF.toInt())

        if (hostGroup == null) return
        getLocationInWindow(selfLoc)
        val barTopWin = selfLoc[1]
        val barBotWin = barTopWin + height
        val marginPx = (24 * resources.displayMetrics.density).toInt()

        // Find active visible tab container inside tabHostFrame and draw only its intersecting children
        for (tabIdx in 0 until hostGroup.childCount) {
            val tabChild = hostGroup.getChildAt(tabIdx)
            if (tabChild.visibility != VISIBLE) continue

            if (tabChild is ViewGroup && tabChild.childCount > 0) {
                for (i in 0 until tabChild.childCount) {
                    val section = tabChild.getChildAt(i)
                    if (section.visibility != VISIBLE || section.height <= 0) continue
                    section.getLocationInWindow(childLoc)
                    val secTop = childLoc[1]
                    val secBot = secTop + section.height
                    if (secBot < barTopWin - marginPx || secTop > barBotWin + marginPx) continue

                    val save = offCanvas.save()
                    offCanvas.scale(DOWNSAMPLE_SCALE, DOWNSAMPLE_SCALE)
                    offCanvas.translate(
                        (childLoc[0] - selfLoc[0]).toFloat(),
                        (secTop - barTopWin).toFloat(),
                    )
                    section.draw(offCanvas)
                    offCanvas.restoreToCount(save)
                }
            } else {
                tabChild.getLocationInWindow(srcLoc)
                val save = offCanvas.save()
                offCanvas.scale(DOWNSAMPLE_SCALE, DOWNSAMPLE_SCALE)
                offCanvas.translate(
                    (srcLoc[0] - selfLoc[0]).toFloat(),
                    (srcLoc[1] - barTopWin).toFloat(),
                )
                tabChild.draw(offCanvas)
                offCanvas.restoreToCount(save)
            }
        }
    }

    companion object {
        private const val DOWNSAMPLE_SCALE = 0.25f
        private const val REFRESH_INTERVAL_MS = 32L
    }
}

@Preview(showBackground = true, name = "LaporMas Liquid Glass - Light")
@Composable
private fun LiquidGlassDemoLightPreview() {
    LiquidGlassLaporMasDemoScreen(initialDarkMode = false)
}

@Preview(showBackground = true, name = "LaporMas Liquid Glass - Dark & Red Accent")
@Composable
private fun LiquidGlassDemoDarkPreview() {
    LiquidGlassLaporMasDemoScreen(
        initialDarkMode = true,
        accentColor = Color(0xFFEF4444),
    )
}
