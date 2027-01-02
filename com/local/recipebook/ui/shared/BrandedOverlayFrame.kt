/*
 * ARCH CONTRACT — BrandedOverlayFrame
 * Role: Unified wispy overlay shell providing 4-edge click-away dismissal, swipe-down drag handle, and branded chrome.
 * Owns: Screening veil, horizontal/vertical gutter margins (capped at 0.88f height), drag-to-dismiss handle, hairlines, and watermark.
 * Does NOT own: Inner overlay content or unsaved-draft discard confirmation logic (caller's onDismiss handles guards).
 * Depends on: core.branding.BrandSkin, core.branding.OverlayChromeConfig, core.theme.LocalThemeTokens
 * Invariant: Always leave clickable outer veil margins on all 4 sides and never exceed 0.88f heightFraction so users are never trapped.
 */
/*
 * FILE MAP
 * - LocalOverlayChrome: CompositionLocal backed by BrandSkin.overlayChrome
 * - OverlayChrome: default fallback constants kept so existing call sites continue to compile cleanly
 * - BrandedOverlayFrame: washed-out screening veil + 4-edge click-away canvas + swipe-down handle + fading hairlines + watermark
 * - WispyItemSurface: borderless gradient-fade card for items inside overlays
 * - WispyHairlineDivider / WispyPrimaryButton / WispyGhostButton: shared wispy primitives (linked to cornerRadiusDp)
 */
package com.local.recipebook.ui.shared

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.branding.OverlayChromeConfig
import com.local.recipebook.core.theme.LocalThemeTokens

val LocalOverlayChrome = compositionLocalOf { OverlayChromeConfig.WISPY }

object OverlayChrome {
    val CornerRadius: Dp = 18.dp
    val OuterBorderWidth: Dp = 1.dp
    val InnerBorderWidth: Dp = 0.75.dp

    const val VeilAlpha = 0.58f
    const val VeilTintMix = 0.12f
    const val SurfaceCenterAlpha = 0.72f
    const val SurfaceEdgeAlpha = 0.0f

    const val ItemFillAlpha = 0.42f
    const val ItemFillElevatedAlpha = 0.54f
    const val HairlineBorderAlpha = 0.18f
    const val CardBorderAlpha = 0.12f
    const val WatermarkAlpha = 0.045f
    const val DividerAlpha = 0.14f
    const val PrimaryFillAlpha = 0.14f
    const val PrimaryBorderAlpha = 0.34f
}

@Composable
fun BrandedOverlayFrame(
    brand: BrandSkin,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    heightFraction: Float = 0.88f,
    watermarkText: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val mark = (watermarkText ?: brand.accentPrefix.take(2)).ifBlank { "oR" }
    val hairlineColor = tokens.accent.copy(alpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f))
    val surfaceCenter = (chrome.itemFillAlpha * 0.85f).coerceIn(0f, 1f)
    val safeHeightFraction = heightFraction.coerceIn(0.35f, 0.88f)

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
        label = "overlay_drag_offset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.surface.copy(alpha = chrome.veilAlpha.coerceIn(0f, 1f)))
            .background(tokens.textPrimary.copy(alpha = (OverlayChrome.VeilTintMix * 0.35f) * chrome.veilAlpha.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .fillMaxHeight(safeHeightFraction)
                .graphicsLayer { translationY = animatedOffsetY }
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to tokens.surface.copy(alpha = OverlayChrome.SurfaceEdgeAlpha),
                            0.08f to tokens.surface.copy(alpha = surfaceCenter * 0.72f),
                            0.50f to tokens.surfaceElevated.copy(alpha = surfaceCenter),
                            0.92f to tokens.surface.copy(alpha = surfaceCenter * 0.72f),
                            1.00f to tokens.surface.copy(alpha = OverlayChrome.SurfaceEdgeAlpha)
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            if (chrome.hairlineBorderAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, hairlineColor, Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, hairlineColor, Color.Transparent)
                            )
                        )
                )
            }

            if (chrome.watermarkAlpha > 0f) {
                Text(
                    text = mark,
                    color = tokens.accent,
                    fontSize = 112.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 24.dp, top = 8.dp)
                        .alpha(chrome.watermarkAlpha.coerceIn(0f, 1f))
                )
            }

            // Inner content area with safe top clearance for the swipe-down handle
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 18.dp)
            ) {
                content()
            }

            // Quiet top swipe-down-to-dismiss handle (does not interfere with inner scrolling)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.5f)
                    .height(22.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY > 110f) {
                                    dragOffsetY = 0f
                                    onDismiss()
                                } else {
                                    dragOffsetY = 0f
                                }
                            },
                            onDragCancel = { dragOffsetY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                val next = dragOffsetY + dragAmount
                                dragOffsetY = if (next > 0f) next else 0f
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .background(
                            color = tokens.textSecondary.copy(alpha = 0.38f),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
fun WispyItemSurface(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentHighlight: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val fillAlpha = if (elevated) (chrome.itemFillAlpha + 0.28f).coerceIn(0.62f, 0.96f) else (chrome.itemFillAlpha + 0.20f).coerceIn(0.55f, 0.92f)
    val hairlineAlpha = if (accentHighlight) {
        (chrome.hairlineBorderAlpha * 1.6f).coerceIn(0.22f, 1f)
    } else {
        (chrome.hairlineBorderAlpha * 0.95f).coerceIn(0.12f, 0.85f)
    }
    val hairlineColor = tokens.accent.copy(alpha = hairlineAlpha)

    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(clickMod)
            .background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.06f to tokens.surface.copy(alpha = fillAlpha),
                        0.50f to tokens.surfaceElevated.copy(alpha = fillAlpha),
                        0.94f to tokens.surface.copy(alpha = fillAlpha),
                        1.00f to Color.Transparent
                    )
                )
            )
    ) {
        if (hairlineAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, hairlineColor, Color.Transparent)
                        )
                    )
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            content = content
        )
        if (hairlineAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, hairlineColor, Color.Transparent)
                        )
                    )
            )
        }
    }
}

@Composable
fun WispyHairlineDivider(
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 4.dp
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val lineAlpha = (chrome.hairlineBorderAlpha * 0.8f).coerceIn(0f, 1f)
    if (lineAlpha <= 0f) return
    val lineColor = tokens.accent.copy(alpha = lineAlpha)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = verticalPadding)
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, lineColor, Color.Transparent)
                )
            )
    )
}

@Composable
fun WispyPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val alphaMult = if (enabled) 1f else 0.4f
    val borderAlpha = (chrome.hairlineBorderAlpha * 1.9f).coerceIn(0f, 1f)
    val btnRadius = (chrome.cornerRadiusDp * 0.65f).coerceIn(4f, 24f).dp
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(btnRadius),
        color = tokens.accent.copy(alpha = OverlayChrome.PrimaryFillAlpha * alphaMult),
        border = if (borderAlpha > 0f) {
            BorderStroke(
                OverlayChrome.OuterBorderWidth,
                tokens.accent.copy(alpha = borderAlpha * alphaMult)
            )
        } else null
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = text,
                color = tokens.accent.copy(alpha = 0.92f * alphaMult),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp
            )
        }
    }
}

@Composable
fun WispyGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val alphaMult = if (enabled) 1f else 0.4f
    val btnRadius = (chrome.cornerRadiusDp * 0.65f).coerceIn(4f, 24f).dp
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(btnRadius),
        color = Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = text,
                color = tokens.textSecondary.copy(alpha = 0.72f * alphaMult),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
