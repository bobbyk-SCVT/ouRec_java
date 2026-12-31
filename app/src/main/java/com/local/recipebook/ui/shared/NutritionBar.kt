package com.local.recipebook.ui.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import kotlin.math.roundToInt

object MacroColors {
    val Protein = Color(0xFF6ED49B) // Sage Mint
    val Carbs = Color(0xFF6BB5FF)   // Sky Blue
    val Fat = Color(0xFFF5C156)     // Amber Gold
}

/**
 * Lightweight view model for any single recipe, @Meal, or planner day.
 * Map directly from your RecipeNutrition / aggregated meal totals.
 */
data class NutritionSnapshot(
    val title: String,
    val subtitle: String? = null,
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int,
    val fiberGrams: Int? = null,
    val sugarGrams: Int? = null,
    val sodiumMg: Int? = null,
    val contributions: List<NutritionSnapshot> = emptyList()
) {
    val proteinCalories: Int get() = proteinGrams * 4
    val carbsCalories: Int get() = carbsGrams * 4
    val fatCalories: Int get() = fatGrams * 9
    private val macroCalSum: Int get() = (proteinCalories + carbsCalories + fatCalories).coerceAtLeast(1)

    val proteinFraction: Float get() = proteinCalories.toFloat() / macroCalSum.toFloat()
    val carbsFraction: Float get() = carbsCalories.toFloat() / macroCalSum.toFloat()
    val fatFraction: Float get() = fatCalories.toFloat() / macroCalSum.toFloat()

    val proteinPct: Int get() = (proteinFraction * 100f).roundToInt()
    val carbsPct: Int get() = (carbsFraction * 100f).roundToInt()
    val fatPct: Int get() = (100 - proteinPct - carbsPct).coerceAtLeast(0)

    val hasData: Boolean get() = calories > 0 || proteinGrams > 0 || carbsGrams > 0 || fatGrams > 0

    val highlightBadge: String?
        get() = when {
            !hasData -> null
            proteinPct >= 35 -> "High Protein"
            carbsPct <= 15 && calories >= 150 -> "Low Carb"
            (fiberGrams ?: 0) >= 8 -> "High Fiber"
            proteinPct in 22..34 && carbsPct in 30..45 && fatPct in 25..38 -> "Balanced"
            else -> null
        }
}

/**
 * Pure segmented horizontal pill bar (Protein / Carbs / Fat by calorie share).
 */
@Composable
fun MacroSegmentedBar(
    snapshot: NutritionSnapshot,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
    cornerRadius: Dp = 3.dp
) {
    val tokens = LocalThemeTokens.current
    if (!snapshot.hasData) return

    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(tokens.border),
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        if (snapshot.proteinFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(snapshot.proteinFraction)
                    .fillMaxHeight()
                    .background(MacroColors.Protein)
            )
        }
        if (snapshot.carbsFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(snapshot.carbsFraction)
                    .fillMaxHeight()
                    .background(MacroColors.Carbs)
            )
        }
        if (snapshot.fatFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(snapshot.fatFraction)
                    .fillMaxHeight()
                    .background(MacroColors.Fat)
            )
        }
    }
}

/**
 * Compact inline strip for Recipe / @Meal cards and expanded planner course rows.
 * Tapping anywhere on the strip opens [NutritionDetailDialog] (or invokes [onClick]).
 */
@Composable
fun NutritionCompactRow(
    snapshot: NutritionSnapshot,
    modifier: Modifier = Modifier,
    barWidth: Dp = 72.dp,
    showBadge: Boolean = true,
    showMacrosText: Boolean = false,
    onClick: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    if (!snapshot.hasData) return

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "${snapshot.calories} kcal",
            color = tokens.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        MacroSegmentedBar(
            snapshot = snapshot,
            modifier = Modifier.width(barWidth),
            height = 5.dp
        )
        if (showMacrosText) {
            Text(
                text = "${snapshot.proteinGrams}P · ${snapshot.carbsGrams}C · ${snapshot.fatGrams}F",
                color = tokens.textSecondary,
                fontSize = 10.sp
            )
        }
        if (showBadge && snapshot.highlightBadge != null) {
            Surface(
                color = tokens.surfaceElevated,
                shape = RoundedCornerShape(4.dp),
                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
            ) {
                Text(
                    text = snapshot.highlightBadge!!,
                    color = tokens.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/**
 * Full-width bar + compact summary line for 7-Day Planner day headers.
 */
@Composable
fun DayNutritionStrip(
    snapshot: NutritionSnapshot,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    if (!snapshot.hasData) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MacroSegmentedBar(
            snapshot = snapshot,
            modifier = Modifier.fillMaxWidth(),
            height = 5.dp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${snapshot.proteinGrams}g P · ${snapshot.carbsGrams}g C · ${snapshot.fatGrams}g F",
                color = tokens.textSecondary,
                fontSize = 10.sp
            )
            snapshot.highlightBadge?.let { badge ->
                Text(
                    text = badge,
                    color = tokens.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Reusable tap-to-inspect Nutrition Breakdown Modal.
 * Supports drilling down into [NutritionSnapshot.contributions] (e.g. courses in a @Meal
 * or meals in a planner day) with a built-in Back button.
 */
@Composable
fun NutritionDetailDialog(
    rootSnapshot: NutritionSnapshot,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var drilldownStack by remember(rootSnapshot) { mutableStateOf(listOf(rootSnapshot)) }
    val current = drilldownStack.last()
    val canGoBack = drilldownStack.size > 1

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Nutrition Breakdown",
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Text(
                    text = listOfNotNull(current.title, current.subtitle).joinToString(" • "),
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "${current.calories} kcal",
                        color = tokens.accent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    current.highlightBadge?.let { badge ->
                        Surface(
                            color = tokens.surfaceElevated,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = badge,
                                color = tokens.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                MacroSegmentedBar(
                    snapshot = current,
                    modifier = Modifier.fillMaxWidth(),
                    height = 8.dp,
                    cornerRadius = 4.dp
                )

                // Macro rows
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MacroStatRow("Protein", MacroColors.Protein, "${current.proteinGrams}g", "${current.proteinPct}%")
                    MacroStatRow("Carbs", MacroColors.Carbs, "${current.carbsGrams}g", "${current.carbsPct}%")
                    MacroStatRow("Fat", MacroColors.Fat, "${current.fatGrams}g", "${current.fatPct}%")

                    val hasSecondary = current.fiberGrams != null || current.sugarGrams != null || current.sodiumMg != null
                    if (hasSecondary) {
                        HorizontalDivider(color = tokens.border, modifier = Modifier.padding(vertical = 2.dp))
                        current.fiberGrams?.let {
                            SecondaryStatRow("Fiber", "${it}g")
                        }
                        current.sugarGrams?.let {
                            SecondaryStatRow("Sugar", "${it}g")
                        }
                        current.sodiumMg?.let {
                            SecondaryStatRow("Sodium", "${it}mg")
                        }
                    }
                }

                // Per-course / per-recipe drilldown
                if (current.contributions.isNotEmpty()) {
                    HorizontalDivider(color = tokens.border)
                    Text(
                        text = "CONTRIBUTION BY ITEM",
                        color = tokens.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        current.contributions.forEach { item ->
                            val sharePct = if (current.calories > 0) {
                                ((item.calories.toFloat() / current.calories.toFloat()) * 100f).roundToInt()
                            } else 0
                            Surface(
                                color = tokens.surfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { drilldownStack = drilldownStack + item }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            color = tokens.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        MacroSegmentedBar(
                                            snapshot = item,
                                            modifier = Modifier.width(80.dp),
                                            height = 4.dp
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${item.calories} kcal ($sharePct%)",
                                            color = tokens.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = "Inspect ${item.title}",
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (canGoBack) {
                TextButton(
                    onClick = { drilldownStack = drilldownStack.dropLast(1) }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = tokens.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Back", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
private fun MacroStatRow(
    label: String,
    dotColor: Color,
    amount: String,
    share: String
) {
    val tokens = LocalThemeTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dotColor, CircleShape)
            )
            Text(text = label, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text = amount, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(text = share, color = tokens.textSecondary, fontSize = 12.sp, modifier = Modifier.width(34.dp))
        }
    }
}

@Composable
private fun SecondaryStatRow(label: String, amount: String) {
    val tokens = LocalThemeTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = tokens.textSecondary, fontSize = 12.sp)
        Text(text = amount, color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}