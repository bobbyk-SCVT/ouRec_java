/*
 * ARCH CONTRACT — VoiceCommandsSettingsCard
 * Role: Collapsible Settings card for editing hands-free wake word and comma-separated voice command trigger phrases.
 * Owns: Local draft phrase state and expand/collapse state for Settings.
 * Does NOT own: Speech recognition lifecycle or TTS playback (KitchenDeviceHub).
 * Depends on: domain.devices.KitchenDeviceHub, core.theme.LocalThemeTokens, ui.shared.LocalOverlayChrome
 * Invariant: No redundant Test button at rest in Settings; keep edits persisted immediately via saveVoiceCommandsConfig.
 */
package com.local.recipebook.ui.shared

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.domain.devices.KitchenDeviceHub

@Composable
fun VoiceCommandsSettingsCard(
    deviceHub: KitchenDeviceHub? = null,
    modifier: Modifier = Modifier
) {
    if (deviceHub == null) return
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = (chrome.cornerRadiusDp * 0.78f).coerceIn(4f, 22f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val state by deviceHub.state.collectAsState()

    var expanded by remember { mutableStateOf(false) }

    var wakeWord by remember(state.wakeWord) { mutableStateOf(state.wakeWord) }
    var nextStep by remember(state.cmdNextStep) { mutableStateOf(state.cmdNextStep) }
    var prevStep by remember(state.cmdPrevStep) { mutableStateOf(state.cmdPrevStep) }
    var readStep by remember(state.cmdReadStep) { mutableStateOf(state.cmdReadStep) }
    var stopSpeech by remember(state.cmdStopSpeech) { mutableStateOf(state.cmdStopSpeech) }
    var startTimer by remember(state.cmdStartTimer) { mutableStateOf(state.cmdStartTimer) }
    var pauseTimer by remember(state.cmdPauseTimer) { mutableStateOf(state.cmdPauseTimer) }
    var timerStatus by remember(state.cmdTimerStatus) { mutableStateOf(state.cmdTimerStatus) }
    var peekNext by remember(state.cmdPeekNextStep) { mutableStateOf(state.cmdPeekNextStep) }
    var stepIng by remember(state.cmdStepIngredients) { mutableStateOf(state.cmdStepIngredients) }
    var dinnerPlan by remember(state.cmdDinnerPlan) { mutableStateOf(state.cmdDinnerPlan) }
    var startDinner by remember(state.cmdStartDinnerTime) { mutableStateOf(state.cmdStartDinnerTime) }

    fun saveAll() {
        deviceHub.saveVoiceCommandsConfig(
            wakeWord = wakeWord,
            nextStep = nextStep,
            prevStep = prevStep,
            readStep = readStep,
            stopSpeech = stopSpeech,
            startTimer = startTimer,
            pauseTimer = pauseTimer,
            timerStatus = timerStatus,
            peekNextStep = peekNext,
            stepIngredients = stepIng,
            dinnerPlan = dinnerPlan,
            startDinnerTime = startDinner
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(cardRadius),
        color = tokens.surfaceElevated,
        border = if (borderAlpha > 0f) {
            BorderStroke(
                OverlayChrome.InnerBorderWidth,
                if (expanded) tokens.accent else tokens.accent.copy(alpha = (borderAlpha * 0.68f).coerceIn(0f, 1f))
            )
        } else null
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Voice commands",
                            color = tokens.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Custom trigger phrases for timers, steps & dinner",
                            color = tokens.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = tokens.textSecondary
                )
            }

            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Separate multiple trigger phrases with commas.",
                        color = tokens.textSecondary,
                        fontSize = 11.sp
                    )
                    VoicePhraseField("Wake word (optional)", wakeWord) { wakeWord = it }
                    VoicePhraseField("Timer status", timerStatus) { timerStatus = it }
                    VoicePhraseField("Peek next step", peekNext) { peekNext = it }
                    VoicePhraseField("Step ingredients", stepIng) { stepIng = it }
                    VoicePhraseField("What's for dinner", dinnerPlan) { dinnerPlan = it }
                    VoicePhraseField("When to start dinner", startDinner) { startDinner = it }
                    WispyHairlineDivider(verticalPadding = 2.dp)
                    VoicePhraseField("Next step", nextStep) { nextStep = it }
                    VoicePhraseField("Previous step", prevStep) { prevStep = it }
                    VoicePhraseField("Read step", readStep) { readStep = it }
                    VoicePhraseField("Stop speaking", stopSpeech) { stopSpeech = it }
                    VoicePhraseField("Start timer", startTimer) { startTimer = it }
                    VoicePhraseField("Pause timer", pauseTimer) { pauseTimer = it }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        WispyPrimaryButton(
                            text = "Save phrases",
                            onClick = ::saveAll
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoicePhraseField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
