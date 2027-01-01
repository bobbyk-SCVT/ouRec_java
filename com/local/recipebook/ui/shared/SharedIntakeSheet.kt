/*
 * ARCH CONTRACT — SharedIntakeSheet
 * Role: Fast 4-bucket Smart Import triage overlay (Grocery, Recipes, Planning, Brain Data) for text, URLs, OS shares, and single-photo camera snaps.
 * Owns: Active bucket selection, grocery checklist confirmation, planning/note pre-fill, and single-photo camera OCR trigger.
 * Does NOT own: Heavy multi-page cookbook batching (ImportCookbookDialog -> BookScanQueueRunner -> ScanReviewInboxDialog).
 * Depends on: core.intake.SharedIntakeClassifier, domain.ingest.OcrRecipeImporter, ui.shared.BrandedOverlayFrame, ui.shared.LocalOverlayChrome
 * Invariant: Offline ML Kit OCR runs first for snapped photos; multi-image recipe shares route to the unified Scan Queue.
 */
/*
 * FILE MAP
 * - SharedIntakeSheet: 4-bucket wispy intake triage dialog (Grocery, Recipes, Planning, Brain Data)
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
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.local.recipebook.ui.library.createTempCaptureUri
import com.local.recipebook.domain.ingest.OcrRecipeImporter
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    onSaveCustomSubstitution: (ingredient: String, replacement: String) -> Unit,
    onSnapPayloadChange: ((SharedIntakePayload) -> Unit)? = null,
    geminiApiKey: String = ""
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = (chrome.cornerRadiusDp * 0.7f).coerceIn(4f, 20f).dp
    val rowRadius = (chrome.cornerRadiusDp * 0.55f).coerceIn(4f, 16f).dp
    val chipRadius = (chrome.cornerRadiusDp * 0.45f).coerceIn(4f, 14f).dp
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activePayload by remember(payload) { mutableStateOf(payload) }
    var isScanningSnap by remember { mutableStateOf(false) }
    var snapStatus by remember { mutableStateOf<String?>(null) }
    var pendingSnapUri by remember { mutableStateOf<Uri?>(null) }
    var cropSourceUri by remember { mutableStateOf<Uri?>(null) }
    var lastCroppedUri by remember { mutableStateOf<Uri?>(null) }
    var looksMessyOcr by remember { mutableStateOf(false) }

    fun runOcrOnUri(uri: Uri) {
        lastCroppedUri = uri
        isScanningSnap = true
        looksMessyOcr = false
        snapStatus = "Reading photo..."
        scope.launch {
            OcrRecipeImporter.extractTextFromUri(context, uri) { status ->
                snapStatus = status
            }.onSuccess { extracted ->
                val messy = OcrRecipeImporter.looksLikeGarbage(extracted)
                looksMessyOcr = messy
                val nextPayload = SharedIntakePayload.Text(
                    text = extracted,
                    sourceHint = if (messy) "Camera Snap (Check text)" else "Camera Snap"
                )
                activePayload = nextPayload
                onSnapPayloadChange?.invoke(nextPayload)
                snapStatus = if (messy) "Handwriting looks messy — try AI transcription below." else null
            }.onFailure { err ->
                looksMessyOcr = true
                snapStatus = err.message ?: "Could not read text from photo."
            }
            isScanningSnap = false
        }
    }

    val snapCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingSnapUri
        pendingSnapUri = null
        if (ok && uri != null) {
            // Route through KeystoneCropDialog first so user can isolate just the list/note
            cropSourceUri = uri
        }
    }

    val snapPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = createTempCaptureUri(context)
            pendingSnapUri = uri
            snapCameraLauncher.launch(uri)
        } else {
            snapStatus = "Camera permission is required to snap a photo."
        }
    }

    fun launchCameraSnap() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = createTempCaptureUri(context)
            pendingSnapUri = uri
            snapCameraLauncher.launch(uri)
        } else {
            snapPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val classification = remember(activePayload) { SharedIntakeClassifier.classify(activePayload) }
    var activeBucket by remember(activePayload) { mutableStateOf(classification.bucket) }

    // Grocery state
    var groceryItems by remember(activePayload) {
        val seed = if (classification.groceryCandidates.isNotEmpty()) {
            classification.groceryCandidates
        } else if (activePayload is SharedIntakePayload.Text) {
            SharedIntakeClassifier.extractGroceryCandidates((activePayload as SharedIntakePayload.Text).text)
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
    var planNote by remember(activePayload) {
        val seed = if (activePayload is SharedIntakePayload.Text) (activePayload as SharedIntakePayload.Text).text.trim() else activePayload.label
        mutableStateOf(seed)
    }

    // Brain Data state
    var subIngredient by remember(payload) { mutableStateOf(classification.suggestedSub?.first.orEmpty()) }
    var subReplacement by remember(payload) { mutableStateOf(classification.suggestedSub?.second.orEmpty()) }
    var noteText by remember(activePayload) {
        val seed = if (activePayload is SharedIntakePayload.Text) (activePayload as SharedIntakePayload.Text).text.trim() else ""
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
                IconButton(
                    onClick = { launchCameraSnap() },
                    enabled = !isScanningSnap,
                    modifier = Modifier.size(34.dp)
                ) {
                    if (isScanningSnap) {
                        CircularProgressIndicator(
                            color = tokens.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.CameraAlt, "Snap photo to Smart Import", tint = tokens.accent)
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, "Close Smart Import", tint = tokens.textSecondary)
                }
            }

            // Compact Preview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardRadius),
                color = tokens.surfaceElevated.copy(alpha = chrome.itemFillAlpha.coerceIn(0f, 1f)),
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
                                .clip(RoundedCornerShape(chipRadius))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(chipRadius))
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
                        text = snapStatus ?: when (activePayload) {
                            is SharedIntakePayload.Text -> (activePayload as SharedIntakePayload.Text).text.trim()
                            is SharedIntakePayload.Images -> (activePayload as SharedIntakePayload.Images).sourceHint
                            is SharedIntakePayload.Bundle -> (activePayload as SharedIntakePayload.Bundle).label
                        },
                        color = tokens.textPrimary.copy(alpha = 0.88f),
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Opt-in AI transcription bump when offline OCR looks messy / handwritten
            if (looksMessyOcr && lastCroppedUri != null) {
                Surface(
                    shape = RoundedCornerShape(rowRadius),
                    color = tokens.accent.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, tokens.accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (geminiApiKey.isNotBlank()) {
                                "Looks like messy handwriting."
                            } else {
                                "Messy handwriting — add a Gemini key to transcribe with AI."
                            },
                            color = tokens.textPrimary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (geminiApiKey.isNotBlank()) {
                            TextButton(
                                enabled = !isScanningSnap,
                                onClick = {
                                    val targetUri = lastCroppedUri ?: return@TextButton
                                    isScanningSnap = true
                                    snapStatus = "Transcribing with AI..."
                                    scope.launch {
                                        com.local.recipebook.domain.ingest.GeminiVisionImporter
                                            .importHandwritingFromUri(context, targetUri, geminiApiKey) { s ->
                                                snapStatus = s
                                            }.onSuccess { rec ->
                                                val lines = buildList {
                                                    if (rec.title.isNotBlank()) add(rec.title)
                                                    rec.ingredients.forEach { ing ->
                                                        add(listOf(if (ing.qty > 0) ing.qty.toString() else "", ing.unit, ing.name).filter { it.isNotBlank() }.joinToString(" "))
                                                    }
                                                    rec.steps.forEach { st ->
                                                        if (st.instruction.isNotBlank()) add(st.instruction)
                                                    }
                                                }.joinToString("\n")
                                                val nextPayload = SharedIntakePayload.Text(
                                                    text = lines.ifBlank { rec.title },
                                                    sourceHint = "AI Transcribed Snap"
                                                )
                                                activePayload = nextPayload
                                                onSnapPayloadChange?.invoke(nextPayload)
                                                looksMessyOcr = false
                                                snapStatus = null
                                            }.onFailure { err ->
                                                snapStatus = err.message ?: "AI transcription failed."
                                            }
                                        isScanningSnap = false
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Use AI", color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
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
                                        "We can't read grocery items from photos here yet—tap Recipes to scan the photo instead."
                                    } else {
                                        "No grocery items found."
                                    },
                                    color = tokens.textSecondary,
                                    fontSize = 13.sp
                                )
                            } else {
                                Text(
                                    text = "Uncheck anything you don't want on your list:",
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp
                                )
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(groceryItems, key = { it.id }) { item ->
                                        Surface(
                                            shape = RoundedCornerShape(rowRadius),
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
                                text = if (selectedCount > 0) "Add $selectedCount item${if (selectedCount == 1) "" else "s"} to list" else "Done",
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
                                            "Open this web page as a draft recipe you can edit."
                                        } else {
                                            "Turn this text into a draft recipe you can edit."
                                        },
                                        color = tokens.textSecondary,
                                        fontSize = 13.sp
                                    )
                                    Spacer(Modifier.weight(1f))
                                    WispyPrimaryButton(
                                        text = if (classification.isUrl) "Import web recipe" else "Turn into a recipe",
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
                                            text = if (payload.uris.size > 1) "Scan ${payload.uris.size} pages as a recipe" else "Scan photo as a recipe",
                                            onClick = {
                                                onImportRecipeImages(payload.uris)
                                                onDismiss()
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (payload.uris.size == 1 && recipes.isNotEmpty()) {
                                            WispyGhostButton(
                                                text = "Use as cover photo for an existing recipe",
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
                                                    shape = RoundedCornerShape(rowRadius),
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
                            Text("Add to a day on your meal plan:", color = tokens.textSecondary, fontSize = 12.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(days) { day ->
                                    val selected = day == selectedDay
                                    Surface(
                                        shape = RoundedCornerShape(chipRadius),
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
                                text = "Save to $selectedDay",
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
                                Text("Save as a swap:", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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
                                    label = { Text("Use instead") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                WispyPrimaryButton(
                                    text = "Save swap",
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

                            Text("Or save as a recipe note:", color = tokens.textSecondary, fontSize = 12.sp)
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
                                            shape = RoundedCornerShape(chipRadius),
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
                                text = "Attach note to recipe",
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

    cropSourceUri?.let { rawUri ->
        KeystoneCropDialog(
            sourceUri = rawUri,
            title = "Crop Smart Import Photo",
            onCropped = { croppedUri ->
                cropSourceUri = null
                runOcrOnUri(croppedUri)
            },
            onCancel = {
                cropSourceUri = null
            }
        )
    }
}
