/*
 * ARCH CONTRACT — ImportCookbookDialog
 * Role: Fixed dialog for queuing multi-page cookbook scans or .docx/.txt imports with optional cover art and batch tags.
 * Owns: Dialog expand/collapse state, book title, and batch tag/collection/meal staging via SigilOmniField.
 * Does NOT own: Queue execution (BookScanQueueRunner) or omni-input UI (SigilOmniField).
 * Depends on: ui.shared.SigilOmniField, core.theme.LocalThemeTokens
 * Invariant: Reuse SigilOmniField for both locked & Collection Title selection and Apply-to-all batch tagging; zero duplicate suggestion-row logic.
 */
package com.local.recipebook.ui.library

import android.graphics.BitmapFactory
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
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
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.SigilOmniField
import com.local.recipebook.ui.shared.SigilOption
import com.local.recipebook.ui.shared.SigilSuggestionItem
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportCookbookDialog(
    bookTitle: String,
    onBookTitleChange: (String) -> Unit,
    coverImagePath: String?,
    queuedPageCount: Int,
    queuedDocBlockCount: Int,
    batchTags: List<String> = emptyList(),
    batchCategories: List<String> = emptyList(),
    batchMeals: List<String> = emptyList(),
    existingTags: List<String> = emptyList(),
    existingCategories: List<String> = emptyList(),
    existingMeals: List<String> = emptyList(),
    onBatchTagsChange: (List<String>) -> Unit = {},
    onBatchCategoriesChange: (List<String>) -> Unit = {},
    onBatchMealsChange: (List<String>) -> Unit = {},
    onCoverCamera: () -> Unit,
    onCoverGallery: () -> Unit,
    onRemoveCover: () -> Unit,
    onAddPageCamera: () -> Unit,
    onAddPagesGallery: () -> Unit,
    onAddDocument: () -> Unit,
    onStartQueue: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current

    val coverBitmap = remember(coverImagePath) {
        if (!coverImagePath.isNullOrBlank() && File(coverImagePath).exists()) {
            runCatching { BitmapFactory.decodeFile(coverImagePath)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }

    // All optional sections collapsed by default
    var isCoverExpanded by remember { mutableStateOf(false) }
    var isApplyAllExpanded by remember { mutableStateOf(false) }
    var applyAllInput by remember { mutableStateOf("") }

    val totalBatchItems = batchTags.size + batchCategories.size + batchMeals.size
    val totalQueued = queuedPageCount + queuedDocBlockCount

    fun commitApplyAllToken(rawToken: String) {
        val trimmed = rawToken.trim()
        if (trimmed.isEmpty()) return
        when {
            trimmed.startsWith("@") -> {
                val meal = trimmed.removePrefix("@").trim()
                if (meal.isNotEmpty() && batchMeals.none { it.equals(meal, ignoreCase = true) }) {
                    onBatchMealsChange(batchMeals + meal)
                }
            }
            trimmed.startsWith("&") -> {
                val cat = trimmed.removePrefix("&").trim()
                if (cat.isNotEmpty() && batchCategories.none { it.equals(cat, ignoreCase = true) }) {
                    onBatchCategoriesChange(batchCategories + cat)
                }
            }
            else -> {
                val tag = trimmed.removePrefix("#").trim().lowercase()
                if (tag.isNotEmpty() && batchTags.none { it.equals(tag, ignoreCase = true) }) {
                    onBatchTagsChange(batchTags + tag)
                }
            }
        }
    }

    fun commitInputBuffer() {
        applyAllInput.split(",").forEach { commitApplyAllToken(it) }
        applyAllInput = ""
    }

    val activeToken = remember(applyAllInput) {
        applyAllInput.substringAfterLast(",").trim()
    }

    val suggestions = remember(activeToken, existingMeals, existingCategories, existingTags, batchMeals, batchCategories, batchTags) {
        if (activeToken.isEmpty()) {
            emptyList()
        } else {
            when {
                activeToken.startsWith("@") -> {
                    val needle = activeToken.removePrefix("@").trim().lowercase()
                    existingMeals
                        .filter { it.lowercase().contains(needle) && batchMeals.none { b -> b.equals(it, ignoreCase = true) } }
                        .take(6)
                        .map { "@$it" }
                }
                activeToken.startsWith("&") -> {
                    val needle = activeToken.removePrefix("&").trim().lowercase()
                    existingCategories
                        .filter { it.lowercase().contains(needle) && batchCategories.none { b -> b.equals(it, ignoreCase = true) } }
                        .take(6)
                        .map { "&$it" }
                }
                else -> {
                    val needle = activeToken.removePrefix("#").trim().lowercase()
                    existingTags
                        .filter { it.lowercase().contains(needle) && batchTags.none { b -> b.equals(it, ignoreCase = true) } }
                        .take(6)
                        .map { "#$it" }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            dismissOnBackPress = false
        ),
        containerColor = tokens.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Import Cookbook",
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Collection Title (locked to & Collections SigilOmniField)
                SigilOmniField(
                    label = "Cookbook / Collection Title",
                    placeholder = "e.g. Grandma's Binder",
                    sigils = listOf(SigilOption(prefix = "&", label = "Collection")),
                    defaultPrefix = "&",
                    appliedItems = if (bookTitle.isNotBlank()) {
                        listOf(SigilSuggestionItem(prefix = "&", value = bookTitle.trim()))
                    } else emptyList(),
                    catalogItems = remember(existingCategories) {
                        existingCategories.map { SigilSuggestionItem(prefix = "&", value = it) }
                    },
                    allowCreate = true,
                    onAddItem = { item ->
                        onBookTitleChange(item.value.trim().removePrefix("&").trim())
                    },
                    onRemoveItem = {
                        onBookTitleChange("")
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = tokens.border)

                // 2. Optional Cover Art (collapsed by default)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isCoverExpanded = !isCoverExpanded }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (coverBitmap == null) "Cover Art (optional)" else "Cover Art (1)",
                                color = tokens.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (!isCoverExpanded && coverBitmap != null) {
                                Text(
                                    text = "Custom cover set",
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = onCoverCamera,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = "Take cover photo",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onCoverGallery,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = "Choose cover from gallery",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Icon(
                                imageVector = if (isCoverExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (isCoverExpanded) "Collapse cover art" else "Expand cover art",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (isCoverExpanded) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (coverBitmap != null) {
                                Image(
                                    bitmap = coverBitmap,
                                    contentDescription = "Cookbook cover preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 48.dp, height = 62.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Custom cropped cover set",
                                        color = tokens.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    TextButton(
                                        onClick = onRemoveCover,
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.height(24.dp)
                                    ) {
                                        Text("Remove", color = tokens.textSecondary, fontSize = 11.sp)
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(width = 48.dp, height = 62.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(tokens.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = tokens.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = "Tap the camera or gallery icon above to add a cover.",
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = tokens.border)

                // 3. Optional "Apply to all (@ / & / #)" Section (collapsed by default)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isApplyAllExpanded = !isApplyAllExpanded }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Apply to all ($totalBatchItems)",
                                color = tokens.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (!isApplyAllExpanded && totalBatchItems > 0) {
                                val summary = (batchMeals.map { "@$it" } +
                                        batchCategories.map { "&$it" } +
                                        batchTags.map { "#$it" }).joinToString(", ")
                                Text(
                                    text = summary,
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = if (isApplyAllExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isApplyAllExpanded) "Collapse batch tags" else "Expand batch tags",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (isApplyAllExpanded) {
                        val batchSigils = remember {
                            listOf(
                                SigilOption("@", "Meal"),
                                SigilOption("&", "Collection"),
                                SigilOption("#", "Tag")
                            )
                        }
                        val batchApplied = remember(batchMeals, batchCategories, batchTags) {
                            batchMeals.map { SigilSuggestionItem("@", it) } +
                                batchCategories.map { SigilSuggestionItem("&", it) } +
                                batchTags.map { SigilSuggestionItem("#", it) }
                        }
                        val batchCatalog = remember(existingMeals, existingCategories, existingTags) {
                            existingMeals.distinctBy { it.lowercase() }.map { SigilSuggestionItem("@", it) } +
                                existingCategories.distinctBy { it.lowercase() }.map { SigilSuggestionItem("&", it) } +
                                existingTags.distinctBy { it.lowercase() }.map { SigilSuggestionItem("#", it.lowercase()) }
                        }
                        SigilOmniField(
                            placeholder = "Search or add (@meal, &collection, #tag)...",
                            sigils = batchSigils,
                            appliedItems = batchApplied,
                            catalogItems = batchCatalog,
                            allowCreate = true,
                            defaultPrefix = "#",
                            onAddItem = { item -> commitApplyAllToken(item.rawToken) },
                            onRemoveItem = { item ->
                                when (item.prefix) {
                                    "@" -> onBatchMealsChange(batchMeals - item.value)
                                    "&" -> onBatchCategoriesChange(batchCategories - item.value)
                                    else -> onBatchTagsChange(batchTags - item.value)
                                }
                            }
                        )
                    }
                }

                HorizontalDivider(color = tokens.border)

                // 4. Add Recipes to Queue (positioned right above the queue summary & buttons)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ADD RECIPES TO QUEUE",
                        color = tokens.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onAddPageCamera,
                            modifier = Modifier.weight(1f).height(40.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Camera", color = tokens.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onAddPagesGallery,
                            modifier = Modifier.weight(1f).height(40.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Gallery", color = tokens.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        onClick = onAddDocument,
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Rounded.Description, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Document (Word .docx / .txt)",
                            color = tokens.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // 5. Queue status summary
                if (totalQueued > 0) {
                    val summary = buildList {
                        if (queuedPageCount > 0) add("$queuedPageCount photo page${if (queuedPageCount == 1) "" else "s"}")
                        if (queuedDocBlockCount > 0) add("$queuedDocBlockCount doc recipe${if (queuedDocBlockCount == 1) "" else "s"}")
                    }.joinToString(" + ")
                    Text(
                        text = "Ready to queue: $summary (4 tries per wave in background).",
                        color = tokens.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Text(
                        text = "Add pages or a document to start the background queue (4 tries per wave — paused safely if anything needs another try).",
                        color = tokens.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = totalQueued > 0 || (bookTitle.isNotBlank() && !coverImagePath.isNullOrBlank()),
                onClick = {
                    if (applyAllInput.isNotBlank()) commitInputBuffer()
                    onStartQueue()
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text(
                    text = if (totalQueued > 0) "Start Queue ($totalQueued)" else "Save Cover",
                    color = tokens.background,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}
