/*
 * FILE MAP
 * - FocusStepCard: active step card with timers, step BOM, voice read, and Next/Done actions
 * - CollapsedStepRow: compact or expanded non-active step row with completion + timer badge
 */
package com.local.recipebook.ui.cooking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.format.QuantityFormatter
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.schema.IngredientItem
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.domain.math.EquipmentConverter

@Composable
fun FocusStepCard(
    step: ProcedureStep,
    stepIngredients: List<IngredientItem>,
    layers: WorkspaceLayers,
    remainingSec: Int?,
    isRunning: Boolean,
    isLastStep: Boolean,
    isCompleted: Boolean = false,
    accentOverride: Color? = null,
    onToggleComplete: () -> Unit = {},
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onAdjustTimerMinutes: (Int) -> Unit = {},
    onPrevStep: (() -> Unit)? = null,
    onNextStep: () -> Unit,
    onFinishCooking: () -> Unit,
    onReadStep: (() -> Unit)? = null,
    isReadingStep: Boolean = false,
    onStopReading: (() -> Unit)? = null
) {
    val tokens = LocalThemeTokens.current
    val isPreheat = EquipmentConverter.isPreheatOrPrepStep(step)
    val cardAccent = accentOverride ?: tokens.accent

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = tokens.surfaceElevated,
        shape = RoundedCornerShape(LocalOverlayChrome.current.cornerRadiusDp.dp),
        border = BorderStroke(
            1.5.dp,
            when {
                isCompleted -> cardAccent.copy(alpha = 0.55f)
                accentOverride != null -> cardAccent
                isPreheat -> tokens.timerActive
                else -> cardAccent
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (onPrevStep != null) {
                Button(
                    onClick = onPrevStep,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.surface)
                ) {
                    Text("← Previous Step", color = cardAccent, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isLastStep) "STEP ${step.stepNumber} • FINAL STEP" else "STEP ${step.stepNumber} • FOCUS",
                        color = cardAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (isPreheat) {
                        Surface(
                            color = tokens.timerActive.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, tokens.timerActive)
                        ) {
                            Text(
                                text = "PREHEAT",
                                color = tokens.timerActive,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(
                        onClick = onToggleComplete,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isCompleted) "Mark step incomplete" else "Mark step done",
                            tint = if (isCompleted) cardAccent else tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isCompleted) "Done" else "Mark Done",
                            color = if (isCompleted) cardAccent else tokens.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (onReadStep != null) {
                        TextButton(
                            onClick = {
                                if (isReadingStep) onStopReading?.invoke() else onReadStep()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(
                                imageVector = if (isReadingStep) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isReadingStep) "Stop reading" else "Read step aloud",
                                tint = if (isReadingStep) tokens.timerActive else cardAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isReadingStep) "Stop" else "Read",
                                color = if (isReadingStep) tokens.timerActive else cardAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Text(
                text = step.title,
                color = tokens.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
            )

            if (stepIngredients.isNotEmpty()) {
                Surface(
                    color = tokens.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "FOR THIS STEP",
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        stepIngredients.forEach { ing ->
                            val qtyText = if (ing.qty == 0.0) "" else QuantityFormatter.formatFraction(ing.qty)
                            val unitText = QuantityFormatter.formatUnit(ing.unit)
                            val line = listOf(qtyText, unitText, ing.name)
                                .filter { it.isNotBlank() }
                                .joinToString(" ")
                            val note = if (ing.prepNote.isNotBlank()) " (${ing.prepNote})" else ""
                            Text(
                                text = "• $line$note",
                                color = tokens.textPrimary,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            Text(
                text = QuantityFormatter.replaceDecimalsInText(step.instruction),
                color = tokens.textPrimary,
                fontSize = 16.sp,
                lineHeight = 23.sp
            )

            val timer = step.timer
            if (timer != null) {
                val displaySec = remainingSec ?: timer.durationSeconds
                val mins = displaySec / 60
                val secs = displaySec % 60
                val formatted = "%d:%02d".format(mins, secs)
                val canReset = remainingSec != null && (remainingSec < timer.durationSeconds || isRunning)

                Surface(
                    color = tokens.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isRunning) tokens.timerActive else tokens.border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = timer.label,
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = formatted,
                                    color = if (isRunning) tokens.timerActive else tokens.textPrimary,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (canReset) {
                                    IconButton(onClick = onResetTimer) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Reset Timer",
                                            tint = tokens.textSecondary
                                        )
                                    }
                                }
                                Button(
                                    onClick = onToggleTimer,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRunning) tokens.timerActive else cardAccent
                                    )
                                ) {
                                    Text(
                                        text = when {
                                            isRunning -> "Pause"
                                            remainingSec != null && remainingSec in 1 until timer.durationSeconds -> "Resume"
                                            else -> "Start"
                                        },
                                        color = tokens.background,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onAdjustTimerMinutes(-1) },
                                enabled = displaySec > 60,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("−1m", color = cardAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onAdjustTimerMinutes(2) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("+2m", color = cardAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (isLastStep) {
                Button(
                    onClick = onFinishCooking,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = cardAccent)
                ) {
                    Text("✓ Done Cooking", color = tokens.background, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onNextStep,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.surface)
                ) {
                    Text("Next Step →", color = cardAccent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun CollapsedStepRow(
    step: ProcedureStep,
    remainingSec: Int?,
    isCompleted: Boolean = false,
    isExpanded: Boolean = false,
    accentOverride: Color? = null,
    onToggleComplete: () -> Unit = {},
    onSelect: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val isPreheat = EquipmentConverter.isPreheatOrPrepStep(step)
    val rowAccent = accentOverride ?: tokens.accent
    val timer = step.timer
    val timerBadge = if (timer != null) {
        val sec = remainingSec ?: timer.durationSeconds
        "%d:%02d".format(sec / 60, sec % 60)
    } else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .alpha(if (isCompleted) 0.62f else 1f)
            .clickable { onSelect() },
        color = tokens.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            when {
                isCompleted -> tokens.border
                accentOverride != null -> rowAccent.copy(alpha = 0.45f)
                isPreheat -> tokens.timerActive.copy(alpha = 0.7f)
                else -> tokens.border
            }
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isExpanded) 6.dp else 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = if (isExpanded) 2.dp else 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleComplete,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isCompleted) "Mark step incomplete" else "Mark step done",
                        tint = if (isCompleted) rowAccent else tokens.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (accentOverride != null) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(rowAccent, CircleShape)
                            )
                        }
                        Text(
                            text = "Step ${step.stepNumber}: ${step.title}",
                            color = tokens.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                    if (step.summary.isNotBlank()) {
                        Text(
                            text = QuantityFormatter.replaceDecimalsInText(step.summary),
                            color = tokens.textSecondary,
                            fontSize = 12.sp,
                            maxLines = if (isExpanded) 3 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    if (isPreheat && !isCompleted) {
                        Surface(
                            color = tokens.timerActive.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, tokens.timerActive)
                        ) {
                            Text(
                                text = "PREHEAT",
                                color = tokens.timerActive,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (timerBadge != null) {
                        Text(
                            text = timerBadge,
                            color = rowAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (isExpanded && step.instruction.isNotBlank()) {
                Text(
                    text = QuantityFormatter.replaceDecimalsInText(step.instruction),
                    color = tokens.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(start = 44.dp, end = 16.dp, bottom = 12.dp)
                )
            }
        }
    }
}