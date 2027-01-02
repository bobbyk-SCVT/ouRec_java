/*
 * ARCH CONTRACT — GuidedTourOverlay
 * Role: Interactive dimmed walkthrough overlay with gliding spotlight cutout, breathing ring, and typewriter dialogue card.
 * Owns: Spotlight animation, gesture-gate repetition counter, typewriter playback state, and step card placement.
 * Does NOT own: Tour definitions (TourRegistry) or live screen bounds (TourAnchorRegistry).
 * Depends on: ui.tour.LocalTourAnchors, ui.shared.LocalOverlayChrome, core.tour.TourManifest
 * Invariant: Runs isolated inside sandbox mode; block touches strictly outside the spotlight cutout when live pass-through is enabled.
 */
/*
 * FILE MAP
 * - GuidedTourOverlay: dimmed "behind the glass" scrim with gliding spotlight cutout & breathing ring
 * - Auto-scrolls focused targets into view via TourAnchorRegistry.bringIntoView
 * - Soft typewriter dialogue (tap card to finish line early) with subtle fades and calm rhythm
 * - Supports TAP, LONG_PRESS, SWIPE_*, DRAG, and OBSERVE with repetition counter inside the spotlight
 */
package com.local.recipebook.ui.tour

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.core.tour.TourBrandingConfig
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyGhostButton
import com.local.recipebook.ui.shared.WispyPrimaryButton
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun GuidedTourOverlay(
    manifest: TourManifest,
    stepIndex: Int,
    brand: BrandSkin,
    tourBranding: TourBrandingConfig = TourBrandingConfig(),
    onStepIndexChange: (Int) -> Unit,
    onStepAction: (String) -> Unit = {},
    onComplete: (TourManifest) -> Unit,
    onLaunchLinkedTour: (String) -> Unit = {},
    onSpeakStep: (String) -> Unit = {},
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val density = LocalDensity.current
    val registry = LocalTourAnchors.current

    val step = manifest.steps.getOrNull(stepIndex) ?: return

    // Smoothly scroll the focused target into view whenever the step changes
    LaunchedEffect(step.id, step.title, step.body) {
        onSpeakStep("${step.title}. ${step.body}")
    }
    LaunchedEffect(step.id, step.targetId) {
        delay(120L)
        registry?.bringIntoView(step.targetId)
    }

    val rawTargetRect: Rect? = registry?.boundsFor(step.targetId)
    val padPx = with(density) { tourBranding.spotlightPaddingDp.dp.toPx() }
    val spotCornerPx = with(density) { tourBranding.spotlightCornerRadiusDp.dp.toPx() }

    val targetRect = rawTargetRect?.let {
        Rect(
            left = (it.left - padPx).coerceAtLeast(0f),
            top = (it.top - padPx).coerceAtLeast(0f),
            right = it.right + padPx,
            bottom = it.bottom + padPx
        )
    }

    // Gliding spotlight animation so the cutout flows softly between controls
    val hasSpotlight = targetRect != null
    val animLeft by animateFloatAsState(
        targetValue = targetRect?.left ?: 0f,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "spot_left"
    )
    val animTop by animateFloatAsState(
        targetValue = targetRect?.top ?: 0f,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "spot_top"
    )
    val animRight by animateFloatAsState(
        targetValue = targetRect?.right ?: 0f,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "spot_right"
    )
    val animBottom by animateFloatAsState(
        targetValue = targetRect?.bottom ?: 0f,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "spot_bottom"
    )
    val spotlightAlpha by animateFloatAsState(
        targetValue = if (hasSpotlight) 1f else 0f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "spot_alpha"
    )

    val paddedRect = if (hasSpotlight) {
        Rect(animLeft, animTop, animRight, animBottom)
    } else null

    // Gentle breathing pulse on the spotlight hairline ring
    val infinite = rememberInfiniteTransition(label = "tour_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spot_pulse_alpha"
    )

    var completedReps by remember(step.id) { mutableIntStateOf(0) }
    var dryRunNotice by remember(step.id) { mutableStateOf<String?>(null) }

    // Typewriter dialogue state (tap card to finish line early)
    var typedBody by remember(step.id) { mutableStateOf("") }
    var finishTypingEarly by remember(step.id) { mutableStateOf(false) }

    LaunchedEffect(step.id, step.body, finishTypingEarly) {
        if (finishTypingEarly) {
            typedBody = step.body
            return@LaunchedEffect
        }
        typedBody = ""
        delay(120L)
        step.body.forEach { ch ->
            typedBody += ch
            val beat = when (ch) {
                '.', '!', '?' -> 240L
                ',', '—', ':' -> 130L
                else -> 62L
            }
            delay(beat)
        }
    }

    val isActionStep = step.gesture != TourGesture.OBSERVE
    val targetSatisfied = !isActionStep || completedReps >= step.requiredRepetitions.coerceAtLeast(1)

    val scrimAlpha by animateFloatAsState(
        targetValue = tourBranding.scrimOpacity.coerceIn(0.18f, 0.70f),
        animationSpec = tween(340, easing = FastOutSlowInEasing),
        label = "tour_scrim_alpha"
    )

    fun registerRepetition() {
        val nextReps = (completedReps + 1).coerceAtMost(step.requiredRepetitions.coerceAtLeast(1))
        completedReps = nextReps
        if (step.dryRunToast != null) {
            dryRunNotice = step.dryRunToast
        }
        val isLast = stepIndex >= manifest.steps.lastIndex
        if (nextReps >= step.requiredRepetitions.coerceAtLeast(1)) {
            onStepAction(step.id)
            if (step.autoAdvanceOnGesture) {
                if (isLast) onComplete(manifest) else onStepIndexChange(stepIndex + 1)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Full-screen soft scrim (visual only — touch blocking is handled strictly outside the spotlight)
        val allowLiveShelfSwipe = step.id == "shelf_peek" ||
                step.id == "snd_voice_picker" ||
                step.id.startsWith("ob_bulk_") ||
                step.id.startsWith("ms_") ||
                step.targetId == TourTargetId.SEARCH_INPUT_FIELD ||
                step.targetId == TourTargetId.DEVICES_VOICE_PICKER ||
                step.targetId == TourTargetId.DEVICES_SPOKEN_ALERTS ||
                step.targetId == TourTargetId.DEVICES_HANDS_FREE ||
                (step.targetId?.name?.startsWith("BULK_BAR_") == true)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .then(
                    if (!allowLiveShelfSwipe) {
                        Modifier.pointerInput(step.id) {
                            detectTapGestures { /* Swallow taps when live pass-through is disabled */ }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            drawRect(color = Color.Black.copy(alpha = scrimAlpha))
            if (paddedRect != null && spotlightAlpha > 0.01f && paddedRect.width > 1f && paddedRect.height > 1f) {
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(paddedRect.left, paddedRect.top),
                    size = Size(paddedRect.width, paddedRect.height),
                    cornerRadius = CornerRadius(spotCornerPx, spotCornerPx),
                    blendMode = BlendMode.Clear
                )
                if (tourBranding.spotlightAccentGlow) {
                    drawRoundRect(
                        color = tokens.accent.copy(alpha = pulseAlpha * spotlightAlpha),
                        topLeft = Offset(paddedRect.left, paddedRect.top),
                        size = Size(paddedRect.width, paddedRect.height),
                        cornerRadius = CornerRadius(spotCornerPx, spotCornerPx),
                        style = Stroke(width = 1.75.dp.toPx())
                    )
                }
            }
        }

        // Swallow touches strictly outside the spotlight cutout when live pass-through is enabled
        if (allowLiveShelfSwipe && paddedRect != null) {
            val topH = with(density) { paddedRect.top.coerceAtLeast(0f).toDp() }
            val botTop = paddedRect.bottom.coerceAtLeast(0f)
            val leftW = with(density) { paddedRect.left.coerceAtLeast(0f).toDp() }
            val spotH = with(density) { paddedRect.height.coerceAtLeast(0f).toDp() }
            val rightStart = paddedRect.right.coerceAtLeast(0f)

            // Top strip
            if (paddedRect.top > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(topH)
                        .pointerInput(step.id) { detectTapGestures { } }
                )
            }
            // Bottom strip
            Box(
                Modifier
                    .offset { IntOffset(0, botTop.roundToInt()) }
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .pointerInput(step.id) { detectTapGestures { } }
            )
            // Left strip
            if (paddedRect.left > 0f) {
                Box(
                    Modifier
                        .offset { IntOffset(0, paddedRect.top.roundToInt()) }
                        .width(leftW)
                        .height(spotH)
                        .pointerInput(step.id) { detectTapGestures { } }
                )
            }
            // Right strip
            Box(
                Modifier
                    .offset { IntOffset(rightStart.roundToInt(), paddedRect.top.roundToInt()) }
                    .fillMaxWidth()
                    .height(spotH)
                    .pointerInput(step.id) { detectTapGestures { } }
            )
        }

        // 2. Interactive gesture gate positioned strictly inside the spotlight cutout
        if (targetRect != null && isActionStep && !targetSatisfied && !allowLiveShelfSwipe) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(targetRect.left.roundToInt(), targetRect.top.roundToInt()) }
                    .size(
                        width = with(density) { targetRect.width.toDp() },
                        height = with(density) { targetRect.height.toDp() }
                    )
                    .pointerInput(step.id, step.gesture) {
                        when (step.gesture) {
                            TourGesture.TAP -> detectTapGestures(onTap = { registerRepetition() })
                            TourGesture.LONG_PRESS -> detectTapGestures(onLongPress = { registerRepetition() })
                            TourGesture.SWIPE_LEFT,
                            TourGesture.SWIPE_RIGHT,
                            TourGesture.SWIPE_UP,
                            TourGesture.SWIPE_DOWN,
                            TourGesture.DRAG -> {
                                var totalDx = 0f
                                var totalDy = 0f
                                var fired = false
                                detectDragGestures(
                                    onDragStart = { totalDx = 0f; totalDy = 0f; fired = false },
                                    onDrag = { _, dragAmount ->
                                        totalDx += dragAmount.x
                                        totalDy += dragAmount.y
                                        if (!fired) {
                                            val threshold = 48f
                                            val match = when (step.gesture) {
                                                TourGesture.SWIPE_LEFT -> totalDx < -threshold
                                                TourGesture.SWIPE_RIGHT -> totalDx > threshold
                                                TourGesture.SWIPE_UP -> totalDy < -threshold
                                                TourGesture.SWIPE_DOWN -> totalDy > threshold
                                                TourGesture.DRAG -> abs(totalDx) > threshold || abs(totalDy) > threshold
                                                else -> false
                                            }
                                            if (match) {
                                                fired = true
                                                registerRepetition()
                                            }
                                        }
                                    }
                                )
                            }
                            TourGesture.OBSERVE -> Unit
                        }
                    }
            )
        }

        // 3. Soft, floaty floating card with smooth fade/drift transitions
        val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
        val isBottomDialogStep = step.targetId == TourTargetId.SHELF_SAVE_BUTTON ||
                step.id == "shelf_tap_save"
        val isBulkBarTargetStep = step.id.startsWith("ob_bulk_") ||
                step.id.startsWith("ms_") ||
                (step.targetId?.name?.startsWith("BULK_BAR_") == true)
        val placeAboveTarget = isBottomDialogStep || isBulkBarTargetStep || (targetRect != null && targetRect.center.y > 780f)
        val gapPx = with(density) { (if (isBulkBarTargetStep) 22.dp else 14.dp).toPx() }
        val minTopPx = with(density) { 76.dp.toPx() }
        val estCardHeightPx = with(density) { (if (isBulkBarTargetStep) 290.dp else 210.dp).toPx() }
        val cardOffsetY = if (targetRect != null) {
            if (placeAboveTarget) {
                (targetRect.top - gapPx - estCardHeightPx).coerceAtLeast(minTopPx)
            } else {
                (targetRect.bottom + gapPx).coerceAtLeast(minTopPx)
            }
        } else null

        val isRailStep = step.id.startsWith("rail_") ||
                step.targetId == TourTargetId.PULLOUT_ACTION_TAB ||
                (step.targetId?.name?.startsWith("RAIL_") == true)
        val cardStartPad = if (isRailStep) 16.dp else 24.dp
        val cardEndPad = if (isRailStep) 76.dp else 24.dp

        val isBulkBarStep = step.id == "shelf_peek" ||
            step.id.startsWith("ms_") ||
            (step.targetId?.name?.startsWith("BULK_BAR_") == true)
        val bottomPad = when {
            step.id == "shelf_peek" -> 112.dp
            isBulkBarStep -> 104.dp
            else -> 36.dp
        }
        val cardModifier = if (cardOffsetY != null && !isRailStep) {
            Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, cardOffsetY.roundToInt()) }
                .fillMaxWidth()
                .padding(start = cardStartPad, end = cardEndPad)
        } else if (isRailStep) {
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .padding(start = cardStartPad, end = cardEndPad)
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = cardStartPad, end = cardEndPad, bottom = bottomPad)
        }

        Box(modifier = cardModifier) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    fadeIn(tween(650, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(480, easing = FastOutSlowInEasing))
                },
                label = "tour_card_transition"
            ) { currentStep ->
                val isLast = stepIndex >= manifest.steps.lastIndex
                val cardInteraction = remember { MutableInteractionSource() }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null
                        ) {
                            if (typedBody.length < currentStep.body.length) {
                                finishTypingEarly = true
                            }
                        },
                    shape = RoundedCornerShape((chrome.cornerRadiusDp + 8).dp),
                    color = tokens.surface.copy(alpha = (chrome.itemFillAlpha + 0.36f).coerceIn(0.80f, 0.96f)),
                    shadowElevation = 0.dp,
                    border = if (borderAlpha > 0f) {
                        BorderStroke(
                            OverlayChrome.InnerBorderWidth,
                            tokens.accent.copy(alpha = (borderAlpha * 0.48f).coerceIn(0.10f, 0.46f))
                        )
                    } else null
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${stepIndex + 1} of ${manifest.steps.size}",
                                color = tokens.accent.copy(alpha = 0.78f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.5.sp
                            )
                            if (tourBranding.showGestureHintBadge && isActionStep) {
                                Text(
                                    text = if (currentStep.requiredRepetitions > 1) {
                                        "${currentStep.gesture.label} ($completedReps/${currentStep.requiredRepetitions})"
                                    } else {
                                        currentStep.gesture.label
                                    },
                                    color = if (targetSatisfied) tokens.accent else tokens.textSecondary.copy(alpha = 0.78f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Text(
                            text = currentStep.title,
                            color = tokens.textPrimary.copy(alpha = 0.94f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.1.sp
                        )
                        Text(
                            text = typedBody,
                            color = tokens.textSecondary.copy(alpha = 0.90f),
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        )

                        if (isLast) {
                            Text(
                                text = TourRegistry.RETURN_TO_TOURS_HINT,
                                color = tokens.textSecondary.copy(alpha = 0.78f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (dryRunNotice != null) {
                            Text(
                                text = dryRunNotice!!,
                                color = tokens.accent.copy(alpha = 0.88f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (isLast && currentStep.linkedTourId != null) {
                            WispyGhostButton(
                                text = currentStep.linkedTourLabel ?: "Next Tour →",
                                onClick = { onLaunchLinkedTour(currentStep.linkedTourId) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WispyGhostButton(
                                text = "Exit",
                                onClick = onExit
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (stepIndex > 0) {
                                    WispyGhostButton(
                                        text = "Back",
                                        onClick = { onStepIndexChange(stepIndex - 1) }
                                    )
                                }
                                if (!isActionStep || !currentStep.autoAdvanceOnGesture || isLast || targetSatisfied) {
                                    WispyPrimaryButton(
                                        text = if (isLast) "Finish" else "Next",
                                        onClick = {
                                            if (isLast) onComplete(manifest)
                                            else onStepIndexChange(stepIndex + 1)
                                        }
                                    )
                                } else if (currentStep.allowSkip) {
                                    WispyGhostButton(
                                        text = "Skip",
                                        onClick = { onStepIndexChange(stepIndex + 1) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
