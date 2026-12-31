/*
 * FILE MAP
 * - SharedIntakeSheet: 4-bucket wispy intake triage sheet (Grocery, Recipes, Planning, Brain Data)
 *   powered by SharedIntakeClassifier with zero-AI local pre-fill and one-tap confirm.
 */
package com.local.recipebook.ui.shared

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.intake.*
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SharedIntakeSheet(
    payload: SharedIntakePayload,
    brand: BrandSkin,
    recipes: List<Recipe>,
    onDismiss: () -> Unit,
    onAddGroceries: (List<ParsedGroceryCandidate>) -> Unit,
    onImportRecipeText: (String) -> Unit,
    onImportRecipeImages: (List<android.net.Uri>) -> Unit,
    onAttachCoverPhoto: (recipeId: String, imageUri: android.net.Uri) -> Unit,
    onSavePlanNote: (dayLabel: String, noteText: String) -> Unit,
    onSaveRecipeNote: (recipeId: String, text: String) -> Unit,
    onSaveCustomSubstitution: (ingredient: String, replacement: String) -> Unit
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current

    val classification = remember(payload) { SharedIntakeClassifier.classify(payload) }
    var activeBucket by remember(payload) { mutableStateOf(classification.bucket) }

    // Grocery state
    var groceryItems by remember(payload) {
        val seed = if (classification.groceryCandidates.isNotEmpty()) {
            classification.groceryCandidates
        } else if (payload is SharedIntakePayload.Text) {
            SharedIntakeClassifier.extractGroceryCandidates(payload.text)
        } else {
            emptyList()
        }
        mutableStateOf(seed)
    }

    // Recipe cover picker state
    var showCoverPicker by remember(payload) { mutableStateOf(false) }

    // Planning state
    val days = remember { listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday") }
    var selectedDay by remember(payload) {
        val hint = classification.detectedDayHint?.lowercase().orEmpty()
        val match = days.firstOrNull { hint.contains(it.lowercase()) } ?: "Friday"
        mutableStateOf(match)
    }
    var planNote by remember(payload) {
        val seed = if (payload is SharedIntakePayload.Text) payload.text.trim() else payload.label
        mutableStateOf(seed)
    }

    // Brain Data state
    var subIngredient by remember(payload) { mutableStateOf(classification.suggestedSub?.first.orEmpty()) }
    var subReplacement by remember(payload) { mutableStateOf(classification.suggestedSub?.second.orEmpty()) }
    var noteText by remember(payload) {
        val seed = if (payload is SharedIntakePayload.Text) payload.text.trim() else ""
        mutableStateOf(seed)
    }
    var selectedNoteRecipeId by remember(payload) { mutableStateOf(recipes.firstOrNull()?.id) }

    // Optional thumbnail for image payloads
    var thumbBitmap by remember(payload) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(payload) {
        if (payload is SharedIntakePayload.Images && payload.uris.isNotEmpty()) {
            thumbBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(payload.uris.first())?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }.getOrNull()
            }
        }
    }

    BrandedOverlayFrame(
        brand = brand,
        heightFraction = 0.82f,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Smart Import",
                        color = tokens.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (classification.reason.isNotBlank()) {
                        Text(
                            text = "Best guess: ${classification.bucket.label} • ${classification.reason}",
                            color = tokens.accent.copy(alpha = 0.88f),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, "Close Smart Import", tint = tokens.textSecondary)
                }
            }

            // Compact Preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = tokens.surfaceElevated.copy(alpha = 0.65f),
                border = BorderStroke(0.75.dp, tokens.border.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap!!.asImageBitmap(),
                            contentDescription = "Shared preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(tokens.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (payload) {
                                    is SharedIntakePayload.Images -> Icons.Rounded.Image
                                    is SharedIntakePayload.Bundle -> Icons.Rounded.Inventory2
                                    is SharedIntakePayload.Text -> if (classification.isUrl) Icons.Rounded.Link else Icons.Rounded.Description
                                },
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = when (payload) {
                            is SharedIntakePayload.Text -> payload.text.trim()
                            is SharedIntakePayload.Images -> payload.sourceHint
                            is SharedIntakePayload.Bundle -> payload.label
                        },
                        color = tokens.textPrimary.copy(alpha = 0.88f),
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4-Bucket Tabs
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(IntakeBucket.entries) { bucket ->
                    val selected = bucket == activeBucket
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) tokens.accent.copy(alpha = 0.20f) else tokens.surfaceElevated.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (selected) 1.25.dp else 0.75.dp,
                            color = if (selected) tokens.accent else tokens.border.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.clickable { activeBucket = bucket }
                    ) {
                        Text(
                            text = bucket.label,
                            color = if (selected) tokens.accent else tokens.textSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            WispyHairlineDivider()

            // Bucket Body
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activeBucket) {
                    IntakeBucket.GROCERY -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (groceryItems.isEmpty()) {
                                Text(
                                    text = if (payload is SharedIntakePayload.Images) {
                                        "Image grocery OCR is ready to hand off via Scan Recipe, or switch to Recipes."
                                    } else {
                                        "No list items detected."
                                    },
                                    color = tokens.textSecondary,
                                    fontSize = 13.sp
                                )
                            } else {
                                Text(
                                    text = "Uncheck anything you don't want on your Running List:",
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp
                                )
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(groceryItems, key = { it.id }) { item ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = tokens.surfaceElevated.copy(alpha = 0.5f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    groceryItems = groceryItems.map {
                                                        if (it.id == item.id) it.copy(checked = !it.checked) else it
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Checkbox(
                                                    checked = item.checked,
                                                    onCheckedChange = { checked ->
                                                        groceryItems = groceryItems.map {
                                                            if (it.id == item.id) it.copy(checked = checked) else it
                                                        }
                                                    }
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(item.cleanName, color = tokens.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                                    Text(item.aisle.displayName, color = tokens.textSecondary, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            val selectedCount = groceryItems.count { it.checked }
                            WispyPrimaryButton(
                                text = if (selectedCount > 0) "Add $selectedCount item(s) to Running List" else "Done",
                                onClick = {
                                    onAddGroceries(groceryItems.filter { it.checked })
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    IntakeBucket.RECIPES -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (payload) {
                                is SharedIntakePayload.Text -> {
                                    Text(
                                        text = if (classification.isUrl) {
                                            "Fetch this web page and open it as an editable recipe draft."
                                        } else {
                                            "Parse this text locally and open it in the recipe editor."
                                        },
                                        color = tokens.textSecondary,
                                        fontSize = 13.sp
                                    )
                                    Spacer(Modifier.weight(1f))
                                    WispyPrimaryButton(
                                        text = if (classification.isUrl) "Import Web Recipe" else "Parse as New Recipe",
                                        onClick = {
                                            onImportRecipeText(payload.text)
                                            onDismiss()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                is SharedIntakePayload.Images -> {
                                    if (!showCoverPicker) {
                                        Text(
                                            text = "Choose how to use ${if (payload.uris.size > 1) "these ${payload.uris.size} photos" else "this photo"}:",
                                            color = tokens.textSecondary,
                                            fontSize = 13.sp
                                        )
                                        WispyPrimaryButton(
                                            text = if (payload.uris.size > 1) "Scan ${payload.uris.size} Pages as Recipe" else "Scan Photo as Recipe",
                                            onClick = {
                                                onImportRecipeImages(payload.uris)
                                                onDismiss()
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (payload.uris.size == 1 && recipes.isNotEmpty()) {
                                            WispyGhostButton(
                                                text = "Attach as Cover Photo to Existing Recipe",
                                                onClick = { showCoverPicker = true },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    } else {
                                        Text("Pick a recipe for this cover photo:", color = tokens.textSecondary, fontSize = 12.sp)
                                        LazyColumn(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            items(recipes, key = { it.id }) { rec ->
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = tokens.surfaceElevated.copy(alpha = 0.55f),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            onAttachCoverPhoto(rec.id, payload.uris.first())
                                                            onDismiss()
                                                        }
                                                ) {
                                                    Text(
                                                        text = rec.title,
                                                        color = tokens.textPrimary,
                                                        fontSize = 13.5.sp,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                    )
                                                }
                                            }
                                        }
                                        WispyGhostButton(
                                            text = "Back",
                                            onClick = { showCoverPicker = false },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                is SharedIntakePayload.Bundle -> {
                                    Text("Recipe pack detected.", color = tokens.textSecondary, fontSize = 13.sp)
                                    Spacer(Modifier.weight(1f))
                                    WispyPrimaryButton(text = "Done", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }

                    IntakeBucket.PLANNING -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Pin to a day on your Meal Plan:", color = tokens.textSecondary, fontSize = 12.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(days) { day ->
                                    val selected = day == selectedDay
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) tokens.accent.copy(alpha = 0.2f) else tokens.surfaceElevated.copy(alpha = 0.45f),
                                        border = BorderStroke(0.75.dp, if (selected) tokens.accent else tokens.border.copy(alpha = 0.4f)),
                                        modifier = Modifier.clickable { selectedDay = day }
                                    ) {
                                        Text(
                                            text = day.take(3),
                                            color = if (selected) tokens.accent else tokens.textSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = planNote,
                                onValueChange = { planNote = it },
                                label = { Text("Meal idea or note") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 3
                            )
                            Spacer(Modifier.weight(1f))
                            WispyPrimaryButton(
                                text = "Save to $selectedDay Plan",
                                onClick = {
                                    onSavePlanNote(selectedDay, planNote.trim())
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    IntakeBucket.BRAIN_DATA -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (classification.suggestedSub != null || (subIngredient.isNotBlank() && subReplacement.isNotBlank())) {
                                Text("Save as Custom Substitution:", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = subIngredient,
                                    onValueChange = { subIngredient = it },
                                    label = { Text("Ingredient") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = subReplacement,
                                    onValueChange = { subReplacement = it },
                                    label = { Text("Replacement") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                WispyPrimaryButton(
                                    text = "Save Substitution",
                                    onClick = {
                                        if (subIngredient.isNotBlank() && subReplacement.isNotBlank()) {
                                            onSaveCustomSubstitution(subIngredient.trim(), subReplacement.trim())
                                        }
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                WispyHairlineDivider()
                            }

                            Text("Or attach as a Recipe Note:", color = tokens.textSecondary, fontSize = 12.sp)
                            OutlinedTextField(
                                value = noteText,
                                onValueChange = { noteText = it },
                                label = { Text("Kitchen tip or note") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 3
                            )
                            if (recipes.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(recipes.take(12), key = { it.id }) { rec ->
                                        val selected = rec.id == selectedNoteRecipeId
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) tokens.accent.copy(alpha = 0.2f) else tokens.surfaceElevated.copy(alpha = 0.45f),
                                            border = BorderStroke(0.75.dp, if (selected) tokens.accent else tokens.border.copy(alpha = 0.4f)),
                                            modifier = Modifier.clickable { selectedNoteRecipeId = rec.id }
                                        ) {
                                            Text(
                                                text = rec.title,
                                                color = if (selected) tokens.accent else tokens.textSecondary,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            WispyPrimaryButton(
                                text = "Attach Note to Recipe",
                                onClick = {
                                    val targetId = selectedNoteRecipeId
                                    if (targetId != null && noteText.isNotBlank()) {
                                        onSaveRecipeNote(targetId, noteText.trim())
                                    }
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
