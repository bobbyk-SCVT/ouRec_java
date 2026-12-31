package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome

private val QUICK_EXCLUDE_ALLERGENS = listOf(
    "\$peanuts",
    "\$dairy",
    "\$gluten",
    "\$eggs",
    "\$soy",
    "\$shellfish"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    includeQuery: String,
    excludeQuery: String,
    favoritesOnly: Boolean,
    ratingsEnabled: Boolean,
    availableTags: List<String>,
    availableCategories: List<String>,
    availableMeals: List<String>,
    matchingRecipeCount: Int,
    onIncludeQueryChange: (String) -> Unit,
    onExcludeQueryChange: (String) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onResetAll: () -> Unit,
    onPinAsShelf: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val includeTokens = remember(includeQuery) { LibraryFilterEngine.parseTokens(includeQuery) }
    val excludeTokens = remember(excludeQuery) { LibraryFilterEngine.parseTokens(excludeQuery) }
    val hasActiveFilters = includeTokens.isNotEmpty() || excludeTokens.isNotEmpty() || (ratingsEnabled && favoritesOnly)

    var showBrowseTags by remember { mutableStateOf(false) }
    var showBrowseCollections by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = tokens.border) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Refine Recipes",
                    color = tokens.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasActiveFilters) {
                        TextButton(onClick = onResetAll) {
                            Text(
                                text = "Reset",
                                color = tokens.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close filter sheet",
                            tint = tokens.textSecondary
                        )
                    }
                }
            }

            if (ratingsEnabled) {
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { onFavoritesOnlyChange(!favoritesOnly) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (favoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (favoritesOnly) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Favorites Only", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }

            HorizontalDivider(color = tokens.border)

            // --- SHOW ONLY (Include) ---
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SHOW ONLY (Include)",
                    color = tokens.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = includeQuery,
                    onValueChange = onIncludeQueryChange,
                    placeholder = {
                        Text(
                            text = "e.g. \$chicken, #quick, %skillet...",
                            color = tokens.textSecondary,
                            fontSize = 13.sp
                        )
                    },
                    singleLine = true,
                    trailingIcon = {
                        if (includeQuery.isNotEmpty()) {
                            IconButton(onClick = { onIncludeQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear include filter",
                                    tint = tokens.textSecondary
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                // 1-tap prefix helper pills
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        FilterSigil.MEAL,
                        FilterSigil.CATEGORY,
                        FilterSigil.TAG,
                        FilterSigil.INGREDIENT,
                        FilterSigil.EQUIPMENT
                    ).forEach { sigil ->
                        Surface(
                            modifier = Modifier.clickable {
                                val next = if (includeQuery.isBlank() || includeQuery.trimEnd().endsWith(",")) {
                                    "${includeQuery}${sigil.prefix}"
                                } else {
                                    "${includeQuery.trimEnd()}, ${sigil.prefix}"
                                }
                                onIncludeQueryChange(next)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = tokens.surfaceElevated,
                            border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                        ) {
                            Text(
                                text = "${sigil.prefix} ${sigil.label}",
                                color = tokens.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (includeTokens.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        includeTokens.forEach { token ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    onIncludeQueryChange(
                                        LibraryFilterEngine.removeTokenFromQuery(includeQuery, token)
                                    )
                                },
                                label = { Text(token.displayLabel, fontSize = 11.sp) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove ${token.displayLabel}",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // --- Quick Browse (Tags & Collections) ---
            if (availableTags.isNotEmpty() || availableCategories.isNotEmpty() || availableMeals.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (availableTags.isNotEmpty()) {
                        FilterChip(
                            selected = showBrowseTags,
                            onClick = { showBrowseTags = !showBrowseTags },
                            label = { Text("# Tags (${availableTags.size})", fontSize = 11.sp) }
                        )
                    }
                    if (availableCategories.isNotEmpty()) {
                        FilterChip(
                            selected = showBrowseCollections,
                            onClick = { showBrowseCollections = !showBrowseCollections },
                            label = { Text("& Collections (${availableCategories.size})", fontSize = 11.sp) }
                        )
                    }
                }

                if (showBrowseTags && availableTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableTags.forEach { tag ->
                            val raw = "#$tag"
                            val isActive = includeTokens.any { it.sigil == FilterSigil.TAG && it.value == tag.lowercase() }
                            FilterChip(
                                selected = isActive,
                                onClick = {
                                    val updated = if (isActive) {
                                        LibraryFilterEngine.removeTokenFromQuery(
                                            includeQuery,
                                            FilterToken(FilterSigil.TAG, tag.lowercase(), raw)
                                        )
                                    } else {
                                        LibraryFilterEngine.appendTokenToQuery(includeQuery, raw)
                                    }
                                    onIncludeQueryChange(updated)
                                },
                                label = { Text(raw, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                if (showBrowseCollections && availableCategories.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableCategories.forEach { col ->
                            val raw = "&$col"
                            val isActive = includeTokens.any { it.sigil == FilterSigil.CATEGORY && it.value == col.lowercase() }
                            FilterChip(
                                selected = isActive,
                                onClick = {
                                    val updated = if (isActive) {
                                        LibraryFilterEngine.removeTokenFromQuery(
                                            includeQuery,
                                            FilterToken(FilterSigil.CATEGORY, col.lowercase(), raw)
                                        )
                                    } else {
                                        LibraryFilterEngine.appendTokenToQuery(includeQuery, raw)
                                    }
                                    onIncludeQueryChange(updated)
                                },
                                label = { Text(raw, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = tokens.border)

            // --- HIDE (Exclude) ---
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "HIDE RECIPES WITH (Exclude)",
                    color = tokens.timerActive,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = excludeQuery,
                    onValueChange = onExcludeQueryChange,
                    placeholder = {
                        Text(
                            text = "e.g. \$peanuts, \$dairy, #spicy...",
                            color = tokens.textSecondary,
                            fontSize = 13.sp
                        )
                    },
                    singleLine = true,
                    trailingIcon = {
                        if (excludeQuery.isNotEmpty()) {
                            IconButton(onClick = { onExcludeQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear exclude filter",
                                    tint = tokens.textSecondary
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Text(
                    text = "Quick hide allergens:",
                    color = tokens.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QUICK_EXCLUDE_ALLERGENS.forEach { allergen ->
                        val parsed = LibraryFilterEngine.parseSingleToken(allergen)
                        val isExcluded = parsed != null && excludeTokens.any {
                            it.sigil == parsed.sigil && it.value == parsed.value
                        }
                        FilterChip(
                            selected = isExcluded,
                            onClick = {
                                if (parsed == null) return@FilterChip
                                val updated = if (isExcluded) {
                                    LibraryFilterEngine.removeTokenFromQuery(excludeQuery, parsed)
                                } else {
                                    LibraryFilterEngine.appendTokenToQuery(excludeQuery, allergen)
                                }
                                onExcludeQueryChange(updated)
                            },
                            label = { Text(allergen, fontSize = 11.sp) }
                        )
                    }
                }

                if (excludeTokens.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        excludeTokens.forEach { token ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    onExcludeQueryChange(
                                        LibraryFilterEngine.removeTokenFromQuery(excludeQuery, token)
                                    )
                                },
                                label = { Text("-${token.displayLabel}", fontSize = 11.sp) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove excluded ${token.displayLabel}",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasActiveFilters) {
                    OutlinedButton(
                        onClick = onPinAsShelf,
                        modifier = Modifier.height(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Pin as Shelf",
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Pin Shelf",
                            color = tokens.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                ) {
                    Text(
                        text = "Show $matchingRecipeCount Matching Recipe${if (matchingRecipeCount == 1) "" else "s"}",
                        color = tokens.background,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}