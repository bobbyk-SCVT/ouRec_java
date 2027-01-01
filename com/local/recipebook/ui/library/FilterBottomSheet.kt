/*
 * ARCH CONTRACT — FilterBottomSheet
 * Role: Fixed scrollable branded dialog for building Show-only and Hide recipe filters.
 * Owns: Wrapping LibraryFilterEngine include/exclude token queries around SigilOmniField.
 * Does NOT own: Filter evaluation logic (LibraryFilterEngine) or omni-input UI (SigilOmniField).
 * Depends on: ui.shared.BrandedOverlayFrame, ui.shared.SigilOmniField, ui.library.LibraryFilterEngine
 * Invariant: Uses BrandedOverlayFrame + SigilOmniField; escape all literal \$ inside Kotlin strings.
 */
package com.local.recipebook.ui.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.SigilOmniField
import com.local.recipebook.ui.shared.SigilOption
import com.local.recipebook.ui.shared.SigilSuggestionItem
import com.local.recipebook.ui.shared.WispyGhostButton
import com.local.recipebook.ui.shared.WispyHairlineDivider
import com.local.recipebook.ui.shared.WispyPrimaryButton

private val QUICK_EXCLUDE_ALLERGENS = listOf(
    "\$peanuts",
    "\$dairy",
    "\$gluten",
    "\$eggs",
    "\$soy",
    "\$shellfish"
)

private val FILTER_SIGILS = listOf(
    SigilOption(FilterSigil.MEAL.prefix, FilterSigil.MEAL.label),
    SigilOption(FilterSigil.CATEGORY.prefix, FilterSigil.CATEGORY.label),
    SigilOption(FilterSigil.TAG.prefix, FilterSigil.TAG.label),
    SigilOption(FilterSigil.INGREDIENT.prefix, FilterSigil.INGREDIENT.label),
    SigilOption(FilterSigil.EQUIPMENT.prefix, FilterSigil.EQUIPMENT.label)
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
    onDismiss: () -> Unit,
    brand: BrandSkin = BrandSkin()
) {
    val tokens = LocalThemeTokens.current

    val includeTokens = remember(includeQuery) { LibraryFilterEngine.parseTokens(includeQuery) }
    val excludeTokens = remember(excludeQuery) { LibraryFilterEngine.parseTokens(excludeQuery) }
    val hasActiveFilters = includeTokens.isNotEmpty() || excludeTokens.isNotEmpty() || (ratingsEnabled && favoritesOnly)

    val catalogItems = remember(availableTags, availableCategories, availableMeals) {
        buildList {
            availableMeals
                .map { it.trim().removePrefix("@").trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .forEach { add(SigilSuggestionItem(FilterSigil.MEAL.prefix, it)) }
            availableCategories
                .map { it.trim().removePrefix("&").trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .forEach { add(SigilSuggestionItem(FilterSigil.CATEGORY.prefix, it)) }
            availableTags
                .map { it.trim().removePrefix("#").trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { add(SigilSuggestionItem(FilterSigil.TAG.prefix, it)) }
        }
    }

    val includeApplied = remember(includeTokens) {
        includeTokens.map { SigilSuggestionItem(it.sigil.prefix, it.value) }
    }
    val excludeApplied = remember(excludeTokens) {
        excludeTokens.map { SigilSuggestionItem(it.sigil.prefix, it.value) }
    }

    BrandedOverlayFrame(
        brand = brand,
        heightFraction = 0.86f,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filter recipes",
                    color = tokens.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasActiveFilters) {
                        WispyGhostButton(
                            text = "Reset",
                            onClick = onResetAll
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close filters",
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
                    label = { Text("Favorites only", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                )
            }

            WispyHairlineDivider()

            // --- Show only ---
            SigilOmniField(
                label = "Show only",
                placeholder = "e.g. \$chicken, #quick, %skillet...",
                sigils = FILTER_SIGILS,
                appliedItems = includeApplied,
                catalogItems = catalogItems,
                allowCreate = true,
                defaultPrefix = FilterSigil.TAG.prefix,
                onAddItem = { item ->
                    onIncludeQueryChange(
                        LibraryFilterEngine.appendTokenToQuery(includeQuery, item.rawToken)
                    )
                },
                onRemoveItem = { item ->
                    val token = LibraryFilterEngine.parseSingleToken(item.rawToken)
                    if (token != null) {
                        onIncludeQueryChange(
                            LibraryFilterEngine.removeTokenFromQuery(includeQuery, token)
                        )
                    }
                }
            )

            WispyHairlineDivider()

            // --- Hide recipes with ---
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SigilOmniField(
                    label = "Hide recipes with",
                    accentColor = tokens.timerActive,
                    placeholder = "e.g. \$peanuts, \$dairy, #spicy...",
                    sigils = FILTER_SIGILS,
                    appliedItems = excludeApplied,
                    catalogItems = catalogItems,
                    allowCreate = true,
                    defaultPrefix = FilterSigil.INGREDIENT.prefix,
                    onAddItem = { item ->
                        onExcludeQueryChange(
                            LibraryFilterEngine.appendTokenToQuery(excludeQuery, item.rawToken)
                        )
                    },
                    onRemoveItem = { item ->
                        val token = LibraryFilterEngine.parseSingleToken(item.rawToken)
                        if (token != null) {
                            onExcludeQueryChange(
                                LibraryFilterEngine.removeTokenFromQuery(excludeQuery, token)
                            )
                        }
                    }
                )

                Text(
                    text = "Quick hide allergens",
                    color = tokens.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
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
            }

            Spacer(Modifier.height(4.dp))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasActiveFilters) {
                    WispyGhostButton(
                        text = "Save as shelf",
                        onClick = onPinAsShelf
                    )
                }

                WispyPrimaryButton(
                    text = "Show $matchingRecipeCount recipe${if (matchingRecipeCount == 1) "" else "s"}",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
