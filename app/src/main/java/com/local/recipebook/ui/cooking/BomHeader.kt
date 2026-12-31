package com.local.recipebook.ui.cooking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.format.QuantityFormatter
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.CustomSubstitution
import com.local.recipebook.domain.ingest.IngredientLineParser
import com.local.recipebook.domain.math.ConversionRule
import com.local.recipebook.domain.math.EquipmentConverter
import com.local.recipebook.domain.math.ScaledIngredient
import com.local.recipebook.domain.math.UnitSystem
import com.local.recipebook.domain.subs.IngredientSwap
import com.local.recipebook.domain.subs.SubstitutionEngine

private fun findCombinedSwaps(
    ingredientName: String,
    customSubstitutions: List<CustomSubstitution>
): List<IngredientSwap> {
    val cleanTarget = ingredientName.trim().lowercase()
    val customMatches = customSubstitutions
        .filter { sub ->
            val cleanSub = sub.ingredient.trim().lowercase()
            cleanSub.isNotBlank() && (cleanTarget.contains(cleanSub) || cleanSub.contains(cleanTarget))
        }
        .map { sub ->
            IngredientSwap(
                replacementName = sub.replacement,
                culinaryNote = buildString {
                    append("Custom swap for ${sub.ingredient}")
                    if (sub.qtyMultiplier != 1.0) append(" (${sub.qtyMultiplier}×)")
                    if (!sub.overrideUnit.isNullOrBlank()) append(" → ${sub.overrideUnit}")
                },
                qtyMultiplier = sub.qtyMultiplier,
                overrideUnit = sub.overrideUnit?.takeIf { it.isNotBlank() }
            )
        }
    return customMatches + SubstitutionEngine.findSwaps(ingredientName)
}

@Composable
fun BomHeader(
    recipe: Recipe,
    layers: WorkspaceLayers,
    targetServings: Int,
    unitSystem: UnitSystem,
    scaledIngredients: List<ScaledIngredient>,
    activeSwaps: Map<String, IngredientSwap>,
    checkedIds: Set<String>,
    sourceRole: String? = null,
    compatibleRules: List<ConversionRule> = emptyList(),
    activeRule: ConversionRule? = null,
    conversionTip: String = "",
    customSubstitutions: List<CustomSubstitution> = emptyList(),
    onSelectRule: (String?) -> Unit = {},
    onTuneRule: (ConversionRule) -> Unit = {},
    onChangeServings: (Int) -> Unit,
    onCycleUnits: () -> Unit,
    onApplySwap: (String, IngredientSwap?) -> Unit,
    onToggleChecked: (String) -> Unit
) {
    val tokens = LocalThemeTokens.current
    var expanded by rememberSaveable(recipe.id) { mutableStateOf(false) }
    var swapTargetId by remember { mutableStateOf<String?>(null) }
    var equipmentMenuForId by remember { mutableStateOf<String?>(null) }

    val summaryParts = remember(targetServings, layers.nutritionEnabled, recipe.nutrition, recipe.prepMinutes, recipe.cookMinutes) {
        buildList {
            add("$targetServings servings")
            if (layers.nutritionEnabled && recipe.nutrition != null) {
                add("${recipe.nutrition.caloriesPerServing} kcal")
            }
            if (recipe.prepMinutes > 0 || recipe.cookMinutes > 0) {
                add("${recipe.prepMinutes}m prep / ${recipe.cookMinutes}m cook")
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = tokens.surface,
        shape = RoundedCornerShape(14.dp),
        border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PREP & GEAR (${checkedIds.size}/${recipe.ingredients.size + recipe.equipment.size})",
                    color = tokens.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = if (expanded) "Hide ▲" else "Show ▼",
                    color = tokens.textSecondary,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = summaryParts.joinToString(" • "),
                color = tokens.textSecondary,
                fontSize = 12.sp
            )

            if (expanded) {
                if (layers.nutritionEnabled && recipe.nutrition != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Per Serving: ${recipe.nutrition.proteinGrams}g P • ${recipe.nutrition.carbsGrams}g C • ${recipe.nutrition.fatGrams}g F",
                        color = tokens.textSecondary,
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { if (targetServings > 1) onChangeServings(targetServings - 1) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) { Text("-", color = tokens.textPrimary) }

                        Text("$targetServings servings", color = tokens.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)

                        OutlinedButton(
                            onClick = { onChangeServings(targetServings + 1) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) { Text("+", color = tokens.textPrimary) }
                    }

                    OutlinedButton(
                        onClick = onCycleUnits,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(unitSystem.name.lowercase().replaceFirstChar { it.uppercase() }, color = tokens.accent, fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Equipment", color = tokens.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                recipe.equipment.forEach { eq ->
                    val done = eq.id in checkedIds
                    val effectiveRole = activeRule?.toRole ?: sourceRole
                    val isConvertible = compatibleRules.isNotEmpty() && (
                            EquipmentConverter.isConvertibleEquipmentItem(eq, sourceRole) ||
                                    (activeRule != null && eq.pairableRole?.equals(activeRule.toRole, ignoreCase = true) == true) ||
                                    EquipmentConverter.isConvertibleEquipmentItem(eq, effectiveRole)
                            )
                    val label = "${eq.name}${if (eq.specNote.isNotEmpty()) " (${eq.specNote})" else ""}"

                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (done) "☑ " else "☐ ",
                                    color = tokens.accent,
                                    fontSize = 16.sp,
                                    modifier = Modifier.clickable { onToggleChecked(eq.id) }
                                )
                                if (isConvertible) {
                                    Box {
                                        Text(
                                            text = "$label ▾",
                                            color = if (done) tokens.textSecondary else if (activeRule != null) tokens.timerActive else tokens.accent,
                                            textDecoration = if (done) TextDecoration.LineThrough else null,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            modifier = Modifier.clickable { equipmentMenuForId = eq.id }
                                        )
                                        DropdownMenu(
                                            expanded = equipmentMenuForId == eq.id,
                                            onDismissRequest = { equipmentMenuForId = null }
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "Original Method",
                                                        fontWeight = if (activeRule == null) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (activeRule == null) tokens.accent else tokens.textPrimary
                                                    )
                                                },
                                                onClick = {
                                                    onSelectRule(null)
                                                    equipmentMenuForId = null
                                                }
                                            )
                                            compatibleRules.forEach { rule ->
                                                val isSelected = activeRule?.id == rule.id
                                                val deltaStr = when {
                                                    rule.tempDeltaF > 0 -> "+${rule.tempDeltaF}°F"
                                                    rule.tempDeltaF < 0 -> "${rule.tempDeltaF}°F"
                                                    else -> "Same temp"
                                                }
                                                DropdownMenuItem(
                                                    text = {
                                                        Column {
                                                            Text(
                                                                rule.targetLabel,
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                                color = if (isSelected) tokens.accent else tokens.textPrimary
                                                            )
                                                            Text(
                                                                "$deltaStr • ×${IngredientLineParser.formatQuantity(rule.timeMultiplier)} time",
                                                                fontSize = 11.sp,
                                                                color = tokens.textSecondary
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        onSelectRule(rule.id)
                                                        equipmentMenuForId = null
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = label,
                                        color = if (done) tokens.textSecondary else tokens.textPrimary,
                                        textDecoration = if (done) TextDecoration.LineThrough else null,
                                        fontSize = 14.sp,
                                        modifier = Modifier.clickable { onToggleChecked(eq.id) }
                                    )
                                }
                            }

                            if (isConvertible && activeRule != null) {
                                IconButton(
                                    onClick = { onTuneRule(activeRule) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Tune conversion formula",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (isConvertible && activeRule != null && conversionTip.isNotBlank()) {
                            Text(
                                text = "Tip: $conversionTip",
                                color = tokens.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(start = 24.dp, bottom = 4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Ingredients", color = tokens.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                scaledIngredients.forEach { scaled ->
                    val ing = scaled.original
                    val done = ing.id in checkedIds
                    val swap = activeSwaps[ing.id]
                    val swapsAvailable = findCombinedSwaps(ing.name, customSubstitutions)

                    val finalQtyText = if (swap != null) {
                        val u = QuantityFormatter.formatUnit(swap.overrideUnit ?: scaled.displayUnit)
                        "${QuantityFormatter.formatFraction(scaled.numericQty * swap.qtyMultiplier)} $u ${swap.replacementName}"
                    } else {
                        val u = QuantityFormatter.formatUnit(scaled.displayUnit)
                        "${QuantityFormatter.formatFraction(scaled.numericQty)} $u ${ing.name}"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onToggleChecked(ing.id) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (done) "☑ " else "☐ ", color = tokens.accent, fontSize = 16.sp)
                            Text(
                                text = finalQtyText,
                                color = if (done) tokens.textSecondary else if (swap != null) tokens.timerActive else tokens.textPrimary,
                                textDecoration = if (done) TextDecoration.LineThrough else null,
                                fontSize = 14.sp
                            )
                        }

                        if (swapsAvailable.isNotEmpty() || swap != null) {
                            Text(
                                text = if (swap != null) "Reset" else "Swap",
                                color = tokens.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable {
                                        if (swap != null) onApplySwap(ing.id, null)
                                        else swapTargetId = ing.id
                                    }
                                    .padding(start = 8.dp, top = 2.dp, bottom = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val currentSwapId = swapTargetId
    if (currentSwapId != null) {
        val targetIng = recipe.ingredients.firstOrNull { it.id == currentSwapId }
        val options = targetIng?.let { findCombinedSwaps(it.name, customSubstitutions) }.orEmpty()
        AlertDialog(
            onDismissRequest = { swapTargetId = null },
            containerColor = tokens.surface,
            title = { Text("Swap ${targetIng?.name.orEmpty()}", color = tokens.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    options.forEach { option ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onApplySwap(currentSwapId, option)
                                    swapTargetId = null
                                },
                            color = tokens.surfaceElevated,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(option.replacementName, color = tokens.accent, fontWeight = FontWeight.Bold)
                                Text(option.culinaryNote, color = tokens.textSecondary, fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { swapTargetId = null }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }
}