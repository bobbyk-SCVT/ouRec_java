package com.local.recipebook.ui.cooking

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.domain.ingest.IngredientLineParser
import com.local.recipebook.domain.math.ConversionRule
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ISO_DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE
private val CHIP_DAY_FMT = DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())

@Composable
fun TuneConversionRuleDialog(
    rule: ConversionRule,
    hasOverride: Boolean,
    onSave: (ConversionRule) -> Unit,
    onReset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var tempText by remember(rule.id) { mutableStateOf(rule.tempDeltaF.toString()) }
    var multText by remember(rule.id) {
        mutableStateOf(IngredientLineParser.formatQuantity(rule.timeMultiplier))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Tune ${rule.targetLabel}",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Customize the formula for your kitchen appliances:",
                    color = tokens.textSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = tempText,
                    onValueChange = { tempText = it },
                    label = { Text("Temp Offset (°F, e.g. -25 or +25)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = multText,
                    onValueChange = { multText = it },
                    label = { Text("Time Multiplier (e.g. 0.8 or 1.25)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedTemp = tempText.trim().toIntOrNull() ?: rule.tempDeltaF
                    val parsedMult = (multText.trim().toDoubleOrNull() ?: rule.timeMultiplier)
                        .coerceIn(0.1, 10.0)
                    onSave(
                        rule.copy(
                            tempDeltaF = parsedTemp,
                            timeMultiplier = parsedMult
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Save", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (hasOverride) {
                    TextButton(onClick = { onReset(rule.id) }) {
                        Text("Reset", color = tokens.accent)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        }
    )
}

@Composable
fun RecipeQrDialog(
    qrBitmap: Bitmap,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .size(280.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .clickable { onDismiss() }
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "Recipe QR Code",
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleRecipeDialog(
    recipeId: String,
    recipeTitle: String,
    weeklyMealPlan: Map<String, List<String>>,
    onUpdateMealPlan: (Map<String, List<String>>) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val today = remember { LocalDate.now() }
    val upcomingDates = remember(today) {
        (0..6).map { today.plusDays(it.toLong()) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Schedule \"$recipeTitle\"",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tap dates to add or remove from the next 7 days:",
                    color = tokens.textSecondary,
                    fontSize = 13.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    upcomingDates.forEach { date ->
                        val dateKey = date.format(ISO_DATE_FMT)
                        val labelBase = if (date == today) "Today" else date.format(CHIP_DAY_FMT)
                        val currentList = weeklyMealPlan[dateKey].orEmpty()
                        val isAssigned = recipeId in currentList
                        FilterChip(
                            selected = isAssigned,
                            onClick = {
                                val updated = if (isAssigned) {
                                    currentList - recipeId
                                } else {
                                    currentList + recipeId
                                }
                                onUpdateMealPlan(weeklyMealPlan + (dateKey to updated))
                            },
                            label = {
                                Text(
                                    text = if (isAssigned) "$labelBase ✓" else labelBase,
                                    fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Done", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        }
    )
}