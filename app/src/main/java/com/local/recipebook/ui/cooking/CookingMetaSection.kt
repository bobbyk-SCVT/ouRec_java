/*
 * FILE MAP
 * - CookingMetaSection: header bar (Back/QR/Plan/Edit), title, favorite/stars, minimal read-only Notes line, related chips
 */
package com.local.recipebook.ui.cooking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.Recipe

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookingMetaSection(
    recipe: Recipe,
    layers: WorkspaceLayers,
    weeklyMealPlan: Map<String, List<String>>,
    pairedRecipes: List<Recipe>,
    referencedByRecipes: List<Recipe>,
    onBackToBooks: () -> Unit,
    onShowQr: () -> Unit,
    onOpenPlanDialog: () -> Unit,
    onEditRecipe: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRateRecipe: (String, Int) -> Unit,
    onSelectRelatedRecipe: (Recipe) -> Unit
) {
    val tokens = LocalThemeTokens.current

    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "← ${recipe.effectiveCategories.first().uppercase()}",
                color = tokens.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onBackToBooks() }
                    .padding(vertical = 4.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier.clickable { onShowQr() },
                    color = tokens.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = "Show Recipe QR",
                            tint = tokens.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "QR",
                            color = tokens.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (layers.mealPlannerEnabled) {
                    val scheduledDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                        .filter { recipe.id in weeklyMealPlan[it].orEmpty() }
                    Surface(
                        modifier = Modifier.clickable { onOpenPlanDialog() },
                        color = if (scheduledDays.isNotEmpty()) tokens.surfaceElevated else tokens.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (scheduledDays.isNotEmpty()) tokens.accent else tokens.border
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 124.dp)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Schedule recipe",
                                tint = tokens.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (scheduledDays.isEmpty()) "Plan" else scheduledDays.joinToString(", "),
                                color = tokens.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.clickable { onEditRecipe() },
                    color = tokens.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit recipe",
                            tint = tokens.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Edit",
                            color = tokens.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = recipe.title,
                color = tokens.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (layers.ratingsEnabled) {
                IconButton(
                    onClick = { onToggleFavorite(recipe.id) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (recipe.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (recipe.isFavorite) "Remove favorite" else "Favorite recipe",
                        tint = if (recipe.isFavorite) tokens.accent else tokens.textSecondary
                    )
                }
            }
        }

        if (layers.ratingsEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (star in 1..5) {
                    val filled = star <= recipe.rating
                    Icon(
                        imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Rate $star stars",
                        tint = if (filled) tokens.timerActive else tokens.textSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable {
                                val nextRating = if (recipe.rating == star) 0 else star
                                onRateRecipe(recipe.id, nextRating)
                            }
                    )
                }
            }
        }

        // Minimal read-only note display (edit at the bottom of the recipe)
        if (recipe.notes.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                recipe.notes.forEach { note ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (note.isPrivate) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Private note",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                        Text(
                            text = note.text,
                            color = tokens.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (pairedRecipes.isNotEmpty() || referencedByRecipes.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (pairedRecipes.isNotEmpty()) {
                    Text(
                        text = "RELATED RECIPES",
                        color = tokens.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        pairedRecipes.forEach { companion ->
                            AssistChip(
                                onClick = { onSelectRelatedRecipe(companion) },
                                label = {
                                    Text(
                                        text = "${companion.title} →",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
                if (referencedByRecipes.isNotEmpty()) {
                    Text(
                        text = "ALSO USED IN",
                        color = tokens.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        referencedByRecipes.forEach { parent ->
                            AssistChip(
                                onClick = { onSelectRelatedRecipe(parent) },
                                label = {
                                    Text(
                                        text = "${parent.title} →",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}