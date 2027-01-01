package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.tour.tourTarget
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome

enum class BulkEditMode {
    ORGANIZE,
    RATE
}

@Composable
fun BulkSelectionBar(
    selectedRecipeCount: Int,
    selectedMealCount: Int,
    ratingsEnabled: Boolean,
    onClear: () -> Unit,
    onOpenMode: (BulkEditMode) -> Unit,
    onToggleFavoriteAll: () -> Unit,
    onToggleShareWithGuestsAll: () -> Unit = {},
    anyGuestVisible: Boolean = true,
    onExportSelected: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val totalCount = selectedRecipeCount + selectedMealCount

    Surface(
        modifier = Modifier.tourTarget(TourTargetId.BULK_BAR_CONTAINER),
        color = tokens.surfaceElevated,
        shape = RoundedCornerShape(LocalOverlayChrome.current.cornerRadiusDp.dp),
        border = BorderStroke(1.5.dp, tokens.accent),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onClear, modifier = Modifier.size(32.dp).tourTarget(TourTargetId.BULK_BAR_CLEAR)) {
                Icon(Icons.Rounded.Close, "Clear selection", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
            }
            Text(
                text = "$totalCount",
                color = tokens.accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(end = 4.dp)
            )
            IconButton(onClick = { onOpenMode(BulkEditMode.ORGANIZE) }, modifier = Modifier.size(34.dp).tourTarget(TourTargetId.BULK_BAR_ORGANIZE)) {
                Icon(Icons.AutoMirrored.Rounded.Label, "Organize shelves, collections, meals & tags", tint = tokens.accent, modifier = Modifier.size(19.dp))
            }
            if (ratingsEnabled) {
                IconButton(onClick = onToggleFavoriteAll, modifier = Modifier.size(34.dp).tourTarget(TourTargetId.BULK_BAR_FAVORITE)) {
                    Icon(Icons.Rounded.Favorite, "Toggle favorite", tint = tokens.accent, modifier = Modifier.size(18.dp))
                }
            IconButton(onClick = onToggleShareWithGuestsAll, modifier = Modifier.size(34.dp).tourTarget(TourTargetId.BULK_BAR_SHARE_GUESTS)) {
                Icon(
                    imageVector = if (anyGuestVisible) Icons.Rounded.Lock else Icons.Rounded.Public,
                    contentDescription = if (anyGuestVisible) "Set Home only" else "Share with guests",
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
                IconButton(onClick = { onOpenMode(BulkEditMode.RATE) }, modifier = Modifier.size(34.dp).tourTarget(TourTargetId.BULK_BAR_RATE)) {
                    Icon(Icons.Rounded.Star, "Rate selected", tint = tokens.accent, modifier = Modifier.size(19.dp))
                }
            }
            IconButton(onClick = onExportSelected, modifier = Modifier.size(34.dp).tourTarget(TourTargetId.BULK_BAR_EXPORT)) {
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = "Export selected",
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDeleteSelected, modifier = Modifier.size(34.dp).tourTarget(TourTargetId.BULK_BAR_DELETE)) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete selected",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun BulkRateDialog(
    totalCount: Int,
    onSelectRating: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var selectedStars by remember { mutableStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text("Rate $totalCount Item(s)", color = tokens.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                (1..5).forEach { star ->
                    IconButton(onClick = { selectedStars = star }) {
                        Icon(
                            imageVector = if (star <= selectedStars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "$star stars",
                            tint = if (star <= selectedStars) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedStars > 0,
                onClick = { onSelectRating(selectedStars) },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Set Rating", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}