package com.local.recipebook.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome

@Composable
fun MultiPageStagingDialog(
    pageUris: List<Uri>,
    useAi: Boolean,
    hasApiKey: Boolean,
    onToggleUseAi: (Boolean) -> Unit,
    onRequestApiKey: () -> Unit,
    onRemovePage: (Int) -> Unit,
    onSnapPage: () -> Unit,
    onAddPhotos: () -> Unit,
    onScan: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Scan Recipe (${pageUris.size} ${if (pageUris.size == 1) "Page" else "Pages"})",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Scan a single page or add extra pages in order (front & back of a recipe card, or consecutive cookbook pages).",
                    color = tokens.textSecondary,
                    fontSize = 12.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useAi,
                        onClick = { onToggleUseAi(false) },
                        label = { Text("Printed (Offline)", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = useAi,
                        onClick = {
                            if (hasApiKey) onToggleUseAi(true) else onRequestApiKey()
                        },
                        label = { Text("Handwritten (AI)", fontSize = 11.sp) }
                    )
                }

                if (pageUris.isEmpty()) {
                    Surface(
                        color = tokens.surfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                    ) {
                        Text(
                            text = "No pages queued yet. Tap \"Snap Page\" or \"Add Photos\" below to start.",
                            color = tokens.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(pageUris) { index, uri ->
                            val pageThumb = remember(uri) {
                                loadScaledUriThumbnail(context, uri, maxDim = 260)?.asImageBitmap()
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 88.dp, height = 114.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tokens.surfaceElevated)
                            ) {
                                if (pageThumb != null) {
                                    Image(
                                        bitmap = pageThumb,
                                        contentDescription = "Page ${index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Surface(
                                    color = tokens.background.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(bottomEnd = 8.dp),
                                    modifier = Modifier.align(Alignment.TopStart)
                                ) {
                                    Text(
                                        text = "P${index + 1}",
                                        color = tokens.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    color = tokens.background.copy(alpha = 0.85f),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(22.dp)
                                        .clickable { onRemovePage(index) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove page ${index + 1}",
                                            tint = tokens.textPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSnapPage,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Snap page",
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Snap Page", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onAddPhotos,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Add photos",
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Add Photos", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = pageUris.isNotEmpty(),
                onClick = onScan,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text(
                    text = "Scan ${pageUris.size} ${if (pageUris.size == 1) "Page" else "Pages"}",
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

private fun loadScaledUriThumbnail(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return runCatching {
        val original = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return null
        val maxSide = maxOf(original.width, original.height)
        if (maxSide <= maxDim) return original
        val scale = maxDim.toFloat() / maxSide
        val scaled = Bitmap.createScaledBitmap(
            original,
            (original.width * scale).toInt().coerceAtLeast(1),
            (original.height * scale).toInt().coerceAtLeast(1),
            true
        )
        original.recycle()
        scaled
    }.getOrNull()
}