/*
 * FILE MAP
 * - CollectionHeader: collapsible collection header with cover art, timer badge, options menu
 * - LibraryRecipeCard: recipe card with collapsed note indicator + expanded preview with note badge, tags, nutrition
 * - toDisplayTitleCase, formatCompactTimer
 */
package com.local.recipebook.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.devices.ActiveKitchenTimer
import com.local.recipebook.ui.shared.NutritionCompactRow
import com.local.recipebook.ui.shared.NutritionDetailDialog
import com.local.recipebook.ui.shared.NutritionSnapshot
import java.io.File
import java.util.Locale

@Composable
fun CollectionHeader(
    bookTitle: String,
    recipeCount: Int,
    isExpanded: Boolean,
    isFiltering: Boolean,
    collectionTimers: List<ActiveKitchenTimer>,
    coverImagePath: String? = null,
    isSelectionMode: Boolean = false,
    isAllSelected: Boolean = false,
    onSelectAllClick: () -> Unit = {},
    onToggleExpand: () -> Unit,
    onOrganizeClick: () -> Unit = {},
    onRenameClick: () -> Unit,
    onPrintPdfClick: () -> Unit,
    onChangeCoverClick: () -> Unit = {},
    onRemoveCoverClick: () -> Unit = {}
) {
    val tokens = LocalThemeTokens.current
    var menuOpen by remember(bookTitle) { mutableStateOf(false) }

    val coverBitmap = remember(coverImagePath) {
        if (!coverImagePath.isNullOrBlank() && File(coverImagePath).exists()) {
            runCatching { BitmapFactory.decodeFile(coverImagePath)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }

    val primaryCollectionTimer = collectionTimers.sortedWith(
        compareByDescending<ActiveKitchenTimer> { it.isFinished }
            .thenByDescending { it.isRunning }
            .thenBy { it.remainingSeconds }
    ).firstOrNull()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onToggleExpand() },
        color = tokens.surfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = when {
                isSelectionMode && isAllSelected -> 2.dp
                isExpanded && !isFiltering -> 1.5.dp
                else -> 1.dp
            },
            color = when {
                isSelectionMode && isAllSelected -> tokens.accent
                isExpanded && !isFiltering -> tokens.accent
                else -> tokens.border
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (coverBitmap != null || isSelectionMode) 8.dp else 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (isSelectionMode) {
                    IconButton(
                        onClick = onSelectAllClick,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (isAllSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isAllSelected) "Deselect all in $bookTitle" else "Select all in $bookTitle",
                            tint = if (isAllSelected) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap,
                        contentDescription = "$bookTitle cover art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 30.dp, height = 38.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                }
                Text(
                    text = bookTitle.uppercase(),
                    color = tokens.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "($recipeCount)",
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                if (primaryCollectionTimer != null) {
                    Surface(
                        color = tokens.surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            1.dp,
                            if (primaryCollectionTimer.isFinished) tokens.accent else tokens.timerActive
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Active timer in collection",
                                tint = if (primaryCollectionTimer.isFinished) tokens.accent else tokens.timerActive,
                                modifier = Modifier.size(12.dp)
                            )
                            val extraSuffix = if (collectionTimers.size > 1) " +${collectionTimers.size - 1}" else ""
                            Text(
                                text = if (primaryCollectionTimer.isFinished) {
                                    "DONE$extraSuffix"
                                } else {
                                    "${formatCompactTimer(primaryCollectionTimer.remainingSeconds)}$extraSuffix"
                                },
                                color = if (primaryCollectionTimer.isFinished) tokens.accent else tokens.timerActive,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isSelectionMode) {
                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Collection options",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = tokens.surfaceElevated
                        ) {
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.BookmarkAdd,
                                        contentDescription = "Organize collection shelves and tags",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                text = { Text("Organize", color = tokens.textPrimary) },
                                onClick = {
                                    menuOpen = false
                                    onOrganizeClick()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isAllSelected) Icons.Rounded.RemoveDone else Icons.Rounded.SelectAll,
                                        contentDescription = "Select all in collection",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                text = {
                                    Text(
                                        text = if (isAllSelected) "Deselect All ($recipeCount)" else "Select All ($recipeCount)",
                                        color = tokens.textPrimary
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onSelectAllClick()
                                }
                            )
                            HorizontalDivider(color = tokens.border)
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = "Set cover art",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                text = {
                                    Text(
                                        text = if (coverBitmap == null) "Add Cover Art" else "Change Cover Art",
                                        color = tokens.textPrimary
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onChangeCoverClick()
                                }
                            )
                            if (coverBitmap != null) {
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove cover art",
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    text = { Text("Remove Cover Art", color = tokens.textSecondary) },
                                    onClick = {
                                        menuOpen = false
                                        onRemoveCoverClick()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Rename collection",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                text = { Text("Rename Collection", color = tokens.textPrimary) },
                                onClick = {
                                    menuOpen = false
                                    onRenameClick()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.IosShare,
                                        contentDescription = "Print or export collection PDF",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                text = { Text("Print / Share Collection PDF", color = tokens.textPrimary) },
                                onClick = {
                                    menuOpen = false
                                    onPrintPdfClick()
                                }
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse collection" else "Expand collection",
                    tint = if (isExpanded) tokens.accent else tokens.textSecondary,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryRecipeCard(
    recipe: Recipe,
    layers: WorkspaceLayers,
    recipeTimers: List<ActiveKitchenTimer>,
    isPreviewExpanded: Boolean,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onTogglePreview: () -> Unit,
    onLongClick: () -> Unit = {},
    onOpenRecipe: () -> Unit,
    onShareRecipe: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRate: (Int) -> Unit
) {
    val tokens = LocalThemeTokens.current
    val normalizedTitle = remember(recipe.title) { recipe.title.toDisplayTitleCase() }
    val displayTags = remember(recipe.tags) {
        recipe.tags.map { it.trim().removePrefix("#").lowercase() }.filter { it.isNotEmpty() }
    }
    var showNutritionDialog by remember(recipe.id) { mutableStateOf(false) }

    val nutritionSnapshot = remember(recipe, normalizedTitle) {
        recipe.nutrition?.let { n ->
            NutritionSnapshot(
                title = normalizedTitle,
                subtitle = "per serving",
                calories = n.caloriesPerServing,
                proteinGrams = n.proteinGrams,
                carbsGrams = n.carbsGrams,
                fatGrams = n.fatGrams
            )
        }
    }

    val thumbBitmap = remember(recipe.imagePath, isPreviewExpanded) {
        if (!isPreviewExpanded) return@remember null
        val path = recipe.imagePath
        if (!path.isNullOrBlank() && File(path).exists()) {
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .combinedClickable(
                onClick = onTogglePreview,
                onLongClick = onLongClick
            ),
        color = tokens.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = when {
                isSelected -> 2.dp
                recipeTimers.isNotEmpty() -> 1.5.dp
                isPreviewExpanded -> 1.5.dp
                else -> 1.dp
            },
            color = when {
                isSelected -> tokens.accent
                recipeTimers.isNotEmpty() -> tokens.timerActive
                isPreviewExpanded -> tokens.accent
                else -> tokens.border
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isSelectionMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "Selected" else "Not selected",
                            tint = if (isSelected) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = normalizedTitle,
                                color = tokens.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = if (isPreviewExpanded) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (recipe.notes.isNotEmpty() && !isPreviewExpanded) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                                    contentDescription = "${recipe.notes.size} note(s)",
                                    tint = tokens.accent.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        if (recipe.subtitle.isNotBlank()) {
                            Text(
                                text = recipe.subtitle,
                                color = tokens.textSecondary,
                                fontSize = 13.sp,
                                maxLines = if (isPreviewExpanded) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (!isSelectionMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onShareRecipe,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.IosShare,
                                contentDescription = "Share Recipe",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (layers.ratingsEnabled) {
                            IconButton(
                                onClick = onToggleFavorite,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (recipe.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = if (recipe.isFavorite) "Remove favorite" else "Favorite recipe",
                                    tint = if (recipe.isFavorite) tokens.accent else tokens.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isPreviewExpanded && !isSelectionMode) {
                HorizontalDivider(color = tokens.border.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "${recipe.totalMinutes} min • ${recipe.baseServings} servings • ${recipe.difficulty}",
                            color = tokens.textSecondary,
                            fontSize = 12.sp
                        )

                        if (layers.ratingsEnabled) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                for (star in 1..5) {
                                    val filled = star <= recipe.rating
                                    Icon(
                                        imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "Rate $star stars",
                                        tint = if (filled) tokens.timerActive else tokens.textSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                val nextRating = if (recipe.rating == star) 0 else star
                                                onRate(nextRating)
                                            }
                                    )
                                }
                            }
                        }

                        if (recipeTimers.isNotEmpty()) {
                            val timerSummary = recipeTimers.joinToString(" • ") { t ->
                                if (t.isFinished) "${t.label}: DONE" else "${t.label}: ${formatCompactTimer(t.remainingSeconds)}"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Recipe timer in progress",
                                    tint = tokens.timerActive,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = timerSummary,
                                    color = tokens.timerActive,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (recipe.notes.isNotEmpty()) {
                            val leadNote = recipe.notes.first()
                            Surface(
                                color = tokens.surfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.75.dp, tokens.accent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                                        contentDescription = "Recipe note",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (recipe.notes.size > 1) {
                                            "(${recipe.notes.size}) ${leadNote.text}"
                                        } else {
                                            leadNote.text
                                        },
                                        color = tokens.textPrimary.copy(alpha = 0.9f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (displayTags.isNotEmpty()) {
                            Text(
                                text = displayTags.joinToString("  ") { "#$it" },
                                color = tokens.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (layers.nutritionEnabled && nutritionSnapshot != null && nutritionSnapshot.hasData) {
                            NutritionCompactRow(
                                snapshot = nutritionSnapshot,
                                barWidth = 76.dp,
                                showBadge = true,
                                onClick = { showNutritionDialog = true }
                            )
                        }
                    }

                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap,
                            contentDescription = normalizedTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }

                Button(
                    onClick = onOpenRecipe,
                    modifier = Modifier.fillMaxWidth().height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Open Recipe →",
                        color = tokens.background,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showNutritionDialog && nutritionSnapshot != null) {
        NutritionDetailDialog(
            rootSnapshot = nutritionSnapshot,
            onDismiss = { showNutritionDialog = false }
        )
    }
}

private val minorTitleWords = setOf(
    "a", "an", "and", "as", "at", "but", "by", "for", "in", "nor", "of", "on", "or", "per", "the", "to", "with"
)

internal fun String.toDisplayTitleCase(): String {
    val trimmed = trim()
    if (trimmed.isEmpty()) return trimmed
    return trimmed.split(Regex("\\s+")).mapIndexed { index, word ->
        val lower = word.lowercase(Locale.US)
        if (index > 0 && lower in minorTitleWords) {
            lower
        } else {
            lower.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
            }
        }
    }.joinToString(" ")
}

internal fun formatCompactTimer(totalSec: Int): String {
    val safe = totalSec.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}