/*
 * ARCH CONTRACT — OrganizeModalSheet
 * Role: Fixed branded dialog for assigning/removing shelves, collections, meals, and tags on single or bulk items.
 * Owns: Wrapping OrganizeKind/OrganizeChipItem around SigilOmniField.
 * Does NOT own: Recipe/meal persistence or input/suggestion layout (SigilOmniField).
 * Depends on: ui.shared.BrandedOverlayFrame, ui.shared.SigilOmniField, ui.shared.WispyPrimaryButton
 * Invariant: Reuse SigilOmniField for all tag/sigil input; never duplicate omni-input or hint-row logic here.
 */
package com.local.recipebook.ui.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.SigilOmniField
import com.local.recipebook.ui.shared.SigilOption
import com.local.recipebook.ui.shared.SigilSuggestionItem
import com.local.recipebook.ui.shared.WispyPrimaryButton

enum class OrganizeKind(val prefix: String, val label: String) {
    SHELF("+", "Shelf"),
    COLLECTION("&", "Collection"),
    MEAL("@", "Meal"),
    TAG("#", "Tag")
}

data class OrganizeChipItem(
    val kind: OrganizeKind,
    val value: String,
    val id: String? = null
) {
    val key: String get() = "${kind.name}:${(id ?: value).trim().lowercase()}"
    val displayText: String get() = "${kind.prefix} $value"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeModalSheet(
    title: String,
    allowedKinds: Set<OrganizeKind> = OrganizeKind.entries.toSet(),
    appliedItems: List<OrganizeChipItem>,
    availableShelves: List<OrganizeChipItem> = emptyList(),
    availableCollections: List<String> = emptyList(),
    availableMeals: List<String> = emptyList(),
    availableTags: List<String> = emptyList(),
    onAddItem: (OrganizeChipItem) -> Unit,
    onRemoveItem: (OrganizeChipItem) -> Unit,
    onDismiss: () -> Unit,
    brand: BrandSkin = BrandSkin()
) {
    val tokens = LocalThemeTokens.current

    val orderedKinds = remember(allowedKinds) {
        OrganizeKind.entries.filter { it in allowedKinds }
    }
    val defaultKind = remember(orderedKinds) {
        when {
            OrganizeKind.TAG in orderedKinds -> OrganizeKind.TAG
            else -> orderedKinds.firstOrNull() ?: OrganizeKind.SHELF
        }
    }

    val sigilOptions = remember(orderedKinds) {
        orderedKinds.map { SigilOption(prefix = it.prefix, label = it.label, id = it.name) }
    }

    val appliedSigilItems = remember(appliedItems) {
        appliedItems.map { SigilSuggestionItem(prefix = it.kind.prefix, value = it.value, id = it.id) }
    }

    val catalogSigilItems = remember(
        orderedKinds,
        availableShelves,
        availableCollections,
        availableMeals,
        availableTags
    ) {
        buildList {
            if (OrganizeKind.SHELF in orderedKinds) {
                availableShelves.forEach {
                    add(SigilSuggestionItem(OrganizeKind.SHELF.prefix, it.value, it.id))
                }
            }
            if (OrganizeKind.COLLECTION in orderedKinds) {
                availableCollections
                    .map { it.trim().removePrefix("&").trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .forEach { add(SigilSuggestionItem(OrganizeKind.COLLECTION.prefix, it)) }
            }
            if (OrganizeKind.MEAL in orderedKinds) {
                availableMeals
                    .map { it.trim().removePrefix("@").trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .forEach { add(SigilSuggestionItem(OrganizeKind.MEAL.prefix, it)) }
            }
            if (OrganizeKind.TAG in orderedKinds) {
                availableTags
                    .map { it.trim().removePrefix("#").trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .forEach { add(SigilSuggestionItem(OrganizeKind.TAG.prefix, it)) }
            }
        }
    }

    fun toChipItem(item: SigilSuggestionItem): OrganizeChipItem {
        val kind = OrganizeKind.entries.firstOrNull { it.prefix == item.prefix } ?: defaultKind
        return OrganizeChipItem(kind = kind, value = item.value, id = item.id)
    }

    BrandedOverlayFrame(
        brand = brand,
        heightFraction = 0.64f,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = tokens.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                WispyPrimaryButton(
                    text = "Done",
                    onClick = onDismiss
                )
            }

            val hint = orderedKinds.joinToString(", ") { "${it.prefix} ${it.label}" }
            SigilOmniField(
                placeholder = "Search or add ($hint)...",
                helperText = if (appliedItems.isEmpty()) "Tap a suggestion below or type with a comma to add." else null,
                sigils = sigilOptions,
                appliedItems = appliedSigilItems,
                catalogItems = catalogSigilItems,
                allowCreate = true,
                defaultPrefix = defaultKind.prefix,
                onAddItem = { onAddItem(toChipItem(it)) },
                onRemoveItem = { onRemoveItem(toChipItem(it)) }
            )
        }
    }
}
