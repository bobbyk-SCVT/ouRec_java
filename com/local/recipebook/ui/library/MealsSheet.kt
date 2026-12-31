package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyPrimaryButton
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.MealCourseRole
import com.local.recipebook.data.schema.MealSlot
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.export.RecipeExporter
import com.local.recipebook.domain.nutrition.MealNutritionAggregator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealsSheet(
    meals: List<Meal>,
    recipes: List<Recipe>,
    brand: BrandSkin = BrandSkin(),
    nutritionEnabled: Boolean,
    onSaveMeal: (Meal) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSelectRecipe: (Recipe) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = (chrome.cornerRadiusDp * 0.78f).coerceIn(4f, 22f).dp
    val pillRadius = (chrome.cornerRadiusDp * 0.45f).coerceIn(4f, 14f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val cardBorder = if (borderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (borderAlpha * 0.68f).coerceIn(0f, 1f))) else null

    val context = LocalContext.current
    val recipesById = remember(recipes) { recipes.associateBy { it.id } }

    var editingMeal by remember { mutableStateOf<Meal?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var shareErrorMsg by remember { mutableStateOf<String?>(null) }

    if (editingMeal != null || isCreatingNew) {
        MealEditorDialog(
            initialMeal = editingMeal,
            recipes = recipes,
            nutritionEnabled = nutritionEnabled,
            onSave = { saved ->
                onSaveMeal(saved)
                editingMeal = null
                isCreatingNew = false
            },
            onDelete = editingMeal?.let { target ->
                {
                    onDeleteMeal(target.id)
                    editingMeal = null
                    isCreatingNew = false
                }
            },
            onDismiss = {
                editingMeal = null
                isCreatingNew = false
            }
        )
    }

    BrandedOverlayFrame(
        brand = brand,
        heightFraction = 0.86f,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Meals",
                            color = tokens.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${meals.size}",
                            color = tokens.textSecondary.copy(alpha = 0.65f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                    Text(
                        text = "Group recipes together into a full meal.",
                        color = tokens.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WispyPrimaryButton(
                        text = "New meal",
                        onClick = {
                            editingMeal = null
                            isCreatingNew = true
                        }
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "Close meals", tint = tokens.textSecondary)
                    }
                }
            }

            if (shareErrorMsg != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(cardRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = shareErrorMsg!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { shareErrorMsg = null }) {
                            Text("Dismiss", fontSize = 11.sp)
                        }
                    }
                }
            }

            if (meals.isEmpty()) {
                Surface(
                    color = tokens.surfaceElevated.copy(alpha = chrome.itemFillAlpha.coerceIn(0f, 1f)),
                    shape = RoundedCornerShape(cardRadius),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No meals yet",
                            color = tokens.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Bundle a main dish with sides, sauces, drinks, or desserts so you can plan the whole dinner at once.",
                            color = tokens.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(meals, key = { it.id }) { meal ->
                        val totals = remember(meal, recipesById) {
                            MealNutritionAggregator.aggregateMeal(meal, recipesById)
                        }
                        Surface(
                            color = tokens.surfaceElevated.copy(alpha = chrome.itemFillAlpha.coerceIn(0f, 1f)),
                            shape = RoundedCornerShape(cardRadius),
                            border = cardBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = meal.name,
                                            color = tokens.accent,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (meal.subtitle.isNotBlank()) {
                                            Text(
                                                text = meal.subtitle,
                                                color = tokens.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                RecipeExporter.createMealBundleUri(
                                                    context = context,
                                                    meal = meal,
                                                    allRecipes = recipes,
                                                    brand = brand
                                                ).onSuccess { (uri, fileName) ->
                                                    RecipeExporter.launchFileShare(
                                                        context = context,
                                                        uri = uri,
                                                        mimeType = "application/octet-stream",
                                                        chooserTitle = "Share ${meal.name} ($fileName)",
                                                        extraText = "Shared ${meal.name} meal bundle from ${brand.fullDisplayName}"
                                                    )
                                                }.onFailure { err ->
                                                    shareErrorMsg = err.message ?: "Could not export ${meal.name}."
                                                }
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.IosShare,
                                                contentDescription = "Share meal",
                                                tint = tokens.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onToggleFavorite(meal.id) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (meal.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = "Favorite meal",
                                                tint = if (meal.isFavorite) tokens.accent else tokens.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingMeal = meal
                                                isCreatingNew = false
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit meal",
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                if (nutritionEnabled && totals.calories > 0) {
                                    Surface(
                                        color = tokens.surface,
                                        shape = RoundedCornerShape(pillRadius),
                                        border = cardBorder
                                    ) {
                                        Text(
                                            text = "Combined: ${totals.calories} kcal • ${totals.proteinGrams}g P • ${totals.carbsGrams}g C • ${totals.fatGrams}g F",
                                            color = tokens.timerActive,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    meal.slots.forEach { slot ->
                                        val rec = recipesById[slot.recipeId]
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = rec != null) {
                                                    if (rec != null) {
                                                        onDismiss()
                                                        onSelectRecipe(rec)
                                                    }
                                                }
                                                .padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${slot.role.label}: ${rec?.title ?: "Removed recipe"}",
                                                color = if (rec != null) tokens.textPrimary else tokens.textSecondary,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (slot.servingsOverride != null) {
                                                Text(
                                                    text = "${slot.servingsOverride} srv",
                                                    color = tokens.textSecondary,
                                                    fontSize = 11.sp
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealEditorDialog(
    initialMeal: Meal?,
    recipes: List<Recipe>,
    nutritionEnabled: Boolean,
    onSave: (Meal) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val recipesById = remember(recipes) { recipes.associateBy { it.id } }

    var name by remember(initialMeal) { mutableStateOf(initialMeal?.name ?: "") }
    var subtitle by remember(initialMeal) { mutableStateOf(initialMeal?.subtitle ?: "") }
    var slots by remember(initialMeal) { mutableStateOf(initialMeal?.slots ?: emptyList()) }
    var pickerRole by remember { mutableStateOf(MealCourseRole.MAIN) }
    var showRecipePicker by remember { mutableStateOf(false) }

    val previewTotals = remember(slots, recipesById) {
        MealNutritionAggregator.aggregateMeal(
            Meal(id = "preview", name = name, slots = slots),
            recipesById
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = if (initialMeal == null) "New meal" else "Edit ${initialMeal.name}",
                color = tokens.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Meal name (e.g. Friday Taco Night)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Note or occasion (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (nutritionEnabled && previewTotals.calories > 0) {
                    Text(
                        text = "Combined: ${previewTotals.calories} kcal • ${previewTotals.proteinGrams}g P • ${previewTotals.carbsGrams}g C • ${previewTotals.fatGrams}g F",
                        color = tokens.timerActive,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Text(
                    text = "Courses in this meal ${slots.size}",
                    color = tokens.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                if (slots.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        slots.forEachIndexed { idx, slot ->
                            val rec = recipesById[slot.recipeId]
                            Surface(
                                color = tokens.surfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${slot.role.label}: ${rec?.title ?: "Removed recipe"}",
                                        color = tokens.textPrimary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { slots = slots.filterIndexed { i, _ -> i != idx } },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove course",
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MealCourseRole.entries) { role ->
                        FilterChip(
                            selected = pickerRole == role,
                            onClick = { pickerRole = role },
                            label = { Text(role.label, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showRecipePicker = true },
                    enabled = recipes.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add ${pickerRole.label} recipe", color = tokens.accent, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty() && slots.isNotEmpty(),
                onClick = {
                    val saved = Meal(
                        id = initialMeal?.id ?: "meal_${System.currentTimeMillis()}",
                        name = name.trim().removePrefix("@").trim(),
                        subtitle = subtitle.trim(),
                        tags = initialMeal?.tags ?: emptyList(),
                        slots = slots,
                        notes = initialMeal?.notes ?: "",
                        isFavorite = initialMeal?.isFavorite ?: false
                    )
                    onSave(saved)
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Save meal", color = tokens.background, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        }
    )

    if (showRecipePicker) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(recipes, search) {
            val q = search.trim().lowercase()
            if (q.isEmpty()) recipes else recipes.filter {
                it.title.lowercase().contains(q) ||
                        it.effectiveCategories.any { cat -> cat.lowercase().contains(q) }
            }
        }
        AlertDialog(
            onDismissRequest = { showRecipePicker = false },
            containerColor = tokens.surface,
            title = { Text("Pick ${pickerRole.label} recipe", color = tokens.textPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search recipes...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { rec ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        slots = slots + MealSlot(recipeId = rec.id, role = pickerRole)
                                        showRecipePicker = false
                                    },
                                color = tokens.surfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(rec.title, color = tokens.textPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    Text(
                                        text = "${rec.effectiveCategories.first()} • ${rec.totalMinutes}m",
                                        color = tokens.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showRecipePicker = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }
}
