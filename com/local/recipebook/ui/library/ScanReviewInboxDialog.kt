package com.local.recipebook.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.ScanQueueItem
import com.local.recipebook.data.storage.ScanQueueStatus
import com.local.recipebook.domain.ingest.BookScanQueueRunner
import java.io.File

@Composable
fun ScanReviewInboxDialog(
    queueItems: List<ScanQueueItem>,
    onApprove: (ScanQueueItem) -> Unit,
    onEdit: (ScanQueueItem) -> Unit,
    onMergeWithPrevious: (previous: ScanQueueItem, current: ScanQueueItem) -> Unit,
    onRetryFourMore: (ScanQueueItem) -> Unit,
    onDiscard: (ScanQueueItem) -> Unit,
    onApproveAllReady: () -> Unit,
    onClearAll: () -> Unit = { queueItems.forEach { onDiscard(it) } },
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var showClearAllConfirm by remember { mutableStateOf(false) }

    val activeItems = remember(queueItems) {
        queueItems.filterNot { it.status == ScanQueueStatus.DISCARDED }
    }
    val readyCount = remember(activeItems) {
        activeItems.count { it.status == ScanQueueStatus.READY_FOR_REVIEW && it.parsedRecipe != null }
    }
    val retryCount = remember(activeItems) {
        activeItems.count { it.status == ScanQueueStatus.NEEDS_RETRY }
    }
    val processingCount = remember(activeItems) {
        activeItems.count { it.status == ScanQueueStatus.PROCESSING || it.status == ScanQueueStatus.PENDING }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f),
            shape = RoundedCornerShape(20.dp),
            color = tokens.surface,
            border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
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
                            text = "Scan Review Inbox",
                            color = tokens.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val summary = buildList {
                            if (processingCount > 0) add("$processingCount queued")
                            if (readyCount > 0) add("$readyCount ready")
                            if (retryCount > 0) add("$retryCount paused")
                        }.joinToString(" • ").ifBlank { "All caught up" }
                        Text(
                            text = summary,
                            color = tokens.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (activeItems.isNotEmpty()) {
                        TextButton(
                            onClick = { showClearAllConfirm = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "Clear All",
                                color = tokens.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close inbox",
                            tint = tokens.textSecondary
                        )
                    }
                }

                if (readyCount > 1) {
                    Button(
                        onClick = onApproveAllReady,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = tokens.background,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Approve All Ready ($readyCount)",
                            color = tokens.background,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                HorizontalDivider(color = tokens.border)

                if (activeItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Inbox,
                                contentDescription = null,
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No pages in your scan queue.",
                                color = tokens.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        itemsIndexed(activeItems, key = { _, it -> it.id }) { index, item ->
                            val previousReady = if (index > 0) {
                                activeItems.getOrNull(index - 1)?.takeIf {
                                    it.status == ScanQueueStatus.READY_FOR_REVIEW && it.parsedRecipe != null
                                }
                            } else {
                                null
                            }

                            ScanQueueItemCard(
                                item = item,
                                canMergeWithPrevious = item.status == ScanQueueStatus.READY_FOR_REVIEW &&
                                        item.parsedRecipe != null &&
                                        previousReady != null,
                                onApprove = { onApprove(item) },
                                onEdit = { onEdit(item) },
                                onMergeWithPrevious = {
                                    if (previousReady != null) {
                                        onMergeWithPrevious(previousReady, item)
                                    }
                                },
                                onRetryFourMore = { onRetryFourMore(item) },
                                onDiscard = { onDiscard(item) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            containerColor = tokens.surface,
            title = {
                Text(
                    text = "Clear Scan Queue?",
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Text(
                    text = "Remove all ${activeItems.size} item${if (activeItems.size == 1) "" else "s"} from your scan review inbox? This cannot be undone.",
                    color = tokens.textSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(
                        text = "Clear All",
                        color = MaterialTheme.colorScheme.onError,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ScanQueueItemCard(
    item: ScanQueueItem,
    canMergeWithPrevious: Boolean,
    onApprove: () -> Unit,
    onEdit: () -> Unit,
    onMergeWithPrevious: () -> Unit,
    onRetryFourMore: () -> Unit,
    onDiscard: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val thumbBitmap = remember(item.imagePath) {
        if (File(item.imagePath).exists()) {
            runCatching { BitmapFactory.decodeFile(item.imagePath)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }

    val borderColor = when (item.status) {
        ScanQueueStatus.READY_FOR_REVIEW -> tokens.accent
        ScanQueueStatus.NEEDS_RETRY -> tokens.timerActive
        ScanQueueStatus.PROCESSING -> tokens.accent.copy(alpha = 0.6f)
        else -> tokens.border
    }

    Surface(
        color = tokens.surfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (item.status == ScanQueueStatus.READY_FOR_REVIEW || item.status == ScanQueueStatus.NEEDS_RETRY) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap,
                        contentDescription = "Scanned page thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 56.dp, height = 72.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 72.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(tokens.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = tokens.textSecondary
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = item.parsedRecipe?.title?.ifBlank { "Untitled Recipe" }
                            ?: item.bookTitle.ifBlank { "Queued Cookbook Page" },
                        color = tokens.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.bookTitle.ifBlank { "Uncategorized" },
                        color = tokens.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    when (item.status) {
                        ScanQueueStatus.PENDING -> {
                            Text(
                                text = "Waiting in queue...",
                                color = tokens.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        ScanQueueStatus.PROCESSING -> {
                            Text(
                                text = "Scanning (try ${item.attemptsInWave}/${BookScanQueueRunner.MAX_ATTEMPTS_PER_WAVE})...",
                                color = tokens.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp),
                                color = tokens.accent,
                                trackColor = tokens.border
                            )
                        }
                        ScanQueueStatus.READY_FOR_REVIEW -> {
                            val rec = item.parsedRecipe
                            if (rec != null) {
                                Text(
                                    text = "${rec.ingredients.size} ingredients • ${rec.steps.size} steps",
                                    color = tokens.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        ScanQueueStatus.NEEDS_RETRY -> {
                            Text(
                                text = item.lastError ?: "Tried ${item.totalAttempts} times — paused safely.",
                                color = tokens.timerActive,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        ScanQueueStatus.DISCARDED -> Unit
                    }
                }
            }

            // Action row
            when (item.status) {
                ScanQueueStatus.READY_FOR_REVIEW -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onApprove,
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                        ) {
                            Text(
                                text = "Approve",
                                color = tokens.background,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = onEdit,
                            modifier = Modifier.height(32.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Text("Edit", color = tokens.textPrimary, fontSize = 11.sp)
                        }
                        if (canMergeWithPrevious) {
                            OutlinedButton(
                                onClick = onMergeWithPrevious,
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Merge ↑", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        IconButton(
                            onClick = onDiscard,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Discard scan",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                ScanQueueStatus.NEEDS_RETRY -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onRetryFourMore,
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.timerActive)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = tokens.background,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Try 4 More",
                                color = tokens.background,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = onDiscard,
                            modifier = Modifier.height(32.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Text("Discard", color = tokens.textSecondary, fontSize = 11.sp)
                        }
                    }
                }

                ScanQueueStatus.PENDING, ScanQueueStatus.PROCESSING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.status == ScanQueueStatus.PROCESSING) {
                            TextButton(
                                onClick = onRetryFourMore,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text("Reset & Retry", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        TextButton(
                            onClick = onDiscard,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Text("Cancel Page", color = tokens.textSecondary, fontSize = 11.sp)
                        }
                    }
                }

                ScanQueueStatus.DISCARDED -> Unit
            }
        }
    }
}

/**
 * Helper to merge two consecutive scanned recipe pages (e.g. page 1 ingredients + page 2 steps).
 */
fun mergeScannedRecipes(first: Recipe, second: Recipe): Recipe {
    val mergedIngredients = first.ingredients + second.ingredients
    val offset = first.steps.size
    val mergedSteps = first.steps + second.steps.mapIndexed { idx, s ->
        s.copy(stepNumber = offset + idx + 1)
    }
    val mergedCategories = (first.effectiveCategories + second.effectiveCategories)
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
    val mergedTags = (first.tags + second.tags)
        .map { it.trim().removePrefix("#").lowercase() }
        .filter { it.isNotBlank() }
        .distinct()

    return first.copy(
        bookTitle = mergedCategories.firstOrNull() ?: first.bookTitle,
        bookTitles = mergedCategories,
        subtitle = "${mergedIngredients.size} ingredients • ${mergedSteps.size} steps",
        prepMinutes = maxOf(first.prepMinutes, second.prepMinutes),
        cookMinutes = maxOf(first.cookMinutes, second.cookMinutes),
        ingredients = mergedIngredients,
        steps = mergedSteps,
        tags = mergedTags,
        imagePath = first.imagePath ?: second.imagePath
    )
}