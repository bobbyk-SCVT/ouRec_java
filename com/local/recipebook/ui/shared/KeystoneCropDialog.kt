package com.local.recipebook.ui.shared

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.theme.LocalThemeTokens
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val EDGE_PAIRS = listOf(
    0 to 1, // Top edge    (TL - TR)
    1 to 2, // Right edge  (TR - BR)
    2 to 3, // Bottom edge (BR - BL)
    3 to 0  // Left edge   (BL - TL)
)

@Composable
fun KeystoneCropDialog(
    sourceUri: Uri,
    title: String = "Flatten & Crop Page",
    onCropped: (Uri) -> Unit,
    onCancel: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var rotationDegrees by remember(sourceUri) { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }

    // Normalized 0..1 corner coordinates: TL, TR, BR, BL
    var corners by remember(sourceUri) {
        mutableStateOf(
            listOf(
                Offset(0.06f, 0.06f),
                Offset(0.94f, 0.06f),
                Offset(0.94f, 0.94f),
                Offset(0.06f, 0.94f)
            )
        )
    }

    LaunchedEffect(sourceUri) {
        sourceBitmap = withContext(Dispatchers.IO) {
            decodeWithExifOrientation(context, sourceUri)
        }
    }

    val displayBitmap = remember(sourceBitmap, rotationDegrees) {
        val base = sourceBitmap ?: return@remember null
        if (rotationDegrees % 360 == 0) {
            base
        } else {
            val m = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true)
        }
    }

    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var activeCornerIdx by remember { mutableStateOf<Int?>(null) }
    var activeEdgeIdx by remember { mutableStateOf<Int?>(null) }
    var draggingWholeBox by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background)
        ) {
            // Minimal top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = tokens.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Drag corners, edges, or inside",
                    color = tokens.textSecondary,
                    fontSize = 11.sp
                )
            }

            // Image + 4-corner keystone overlay
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = displayBitmap
                if (bmp == null) {
                    CircularProgressIndicator(color = tokens.accent)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { boxSize = it }
                            .pointerInput(boxSize) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        if (boxSize.width == 0 || boxSize.height == 0) return@detectDragGestures
                                        val touchNorm = Offset(start.x / boxSize.width, start.y / boxSize.height)

                                        // 1. Check corners first
                                        var bestCornerIdx = 0
                                        var bestCornerDist = Float.MAX_VALUE
                                        corners.forEachIndexed { idx, pt ->
                                            val d = hypot(pt.x - touchNorm.x, pt.y - touchNorm.y)
                                            if (d < bestCornerDist) {
                                                bestCornerDist = d
                                                bestCornerIdx = idx
                                            }
                                        }

                                        if (bestCornerDist < 0.16f) {
                                            activeCornerIdx = bestCornerIdx
                                            activeEdgeIdx = null
                                            draggingWholeBox = false
                                        } else {
                                            // 2. Check edge midpoints second
                                            var bestEdgeIdx: Int? = null
                                            var bestEdgeDist = 0.14f
                                            EDGE_PAIRS.forEachIndexed { edgeIdx, (a, b) ->
                                                val mid = Offset(
                                                    x = (corners[a].x + corners[b].x) * 0.5f,
                                                    y = (corners[a].y + corners[b].y) * 0.5f
                                                )
                                                val d = hypot(mid.x - touchNorm.x, mid.y - touchNorm.y)
                                                if (d < bestEdgeDist) {
                                                    bestEdgeDist = d
                                                    bestEdgeIdx = edgeIdx
                                                }
                                            }

                                            if (bestEdgeIdx != null) {
                                                activeCornerIdx = null
                                                activeEdgeIdx = bestEdgeIdx
                                                draggingWholeBox = false
                                            } else if (isPointInsideQuad(touchNorm, corners)) {
                                                // 3. Whole-box drag
                                                activeCornerIdx = null
                                                activeEdgeIdx = null
                                                draggingWholeBox = true
                                            } else {
                                                activeCornerIdx = null
                                                activeEdgeIdx = null
                                                draggingWholeBox = false
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        activeCornerIdx = null
                                        activeEdgeIdx = null
                                        draggingWholeBox = false
                                    },
                                    onDragCancel = {
                                        activeCornerIdx = null
                                        activeEdgeIdx = null
                                        draggingWholeBox = false
                                    },
                                    onDrag = { change, dragAmount ->
                                        if (boxSize.width == 0 || boxSize.height == 0) return@detectDragGestures
                                        val cIdx = activeCornerIdx
                                        val eIdx = activeEdgeIdx

                                        when {
                                            cIdx != null -> {
                                                change.consume()
                                                val nx = (change.position.x / boxSize.width).coerceIn(0f, 1f)
                                                val ny = (change.position.y / boxSize.height).coerceIn(0f, 1f)
                                                corners = corners.toMutableList().apply { this[cIdx] = Offset(nx, ny) }
                                            }
                                            eIdx != null -> {
                                                change.consume()
                                                val (a, b) = EDGE_PAIRS[eIdx]
                                                val pA = corners[a]
                                                val pB = corners[b]
                                                val rawDx = dragAmount.x / boxSize.width
                                                val rawDy = dragAmount.y / boxSize.height

                                                // Clamp dx/dy so BOTH corners stay within [0..1] without squishing the edge
                                                val minDx = maxOf(-pA.x, -pB.x)
                                                val maxDx = minOf(1f - pA.x, 1f - pB.x)
                                                val minDy = maxOf(-pA.y, -pB.y)
                                                val maxDy = minOf(1f - pA.y, 1f - pB.y)

                                                val clampedDx = rawDx.coerceIn(minDx, maxDx)
                                                val clampedDy = rawDy.coerceIn(minDy, maxDy)

                                                corners = corners.toMutableList().apply {
                                                    this[a] = Offset(pA.x + clampedDx, pA.y + clampedDy)
                                                    this[b] = Offset(pB.x + clampedDx, pB.y + clampedDy)
                                                }
                                            }
                                            draggingWholeBox -> {
                                                change.consume()
                                                val rawDx = dragAmount.x / boxSize.width
                                                val rawDy = dragAmount.y / boxSize.height
                                                val minX = corners.minOf { it.x }
                                                val maxX = corners.maxOf { it.x }
                                                val minY = corners.minOf { it.y }
                                                val maxY = corners.maxOf { it.y }
                                                val clampedDx = rawDx.coerceIn(-minX, 1f - maxX)
                                                val clampedDy = rawDy.coerceIn(-minY, 1f - maxY)
                                                corners = corners.map { Offset(it.x + clampedDx, it.y + clampedDy) }
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Page to crop",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val pts = corners.map { Offset(it.x * w, it.y * h) }

                            val quad = Path().apply {
                                moveTo(pts[0].x, pts[0].y)
                                lineTo(pts[1].x, pts[1].y)
                                lineTo(pts[2].x, pts[2].y)
                                lineTo(pts[3].x, pts[3].y)
                                close()
                            }

                            drawPath(
                                quad,
                                color = tokens.accent.copy(alpha = if (draggingWholeBox) 0.24f else 0.14f)
                            )
                            drawPath(
                                quad,
                                color = tokens.accent,
                                style = Stroke(width = if (draggingWholeBox) 7f else 5f)
                            )

                            // Edge midpoint handles
                            EDGE_PAIRS.forEachIndexed { edgeIdx, (a, b) ->
                                val mid = Offset(
                                    x = (pts[a].x + pts[b].x) * 0.5f,
                                    y = (pts[a].y + pts[b].y) * 0.5f
                                )
                                val isActiveEdge = activeEdgeIdx == edgeIdx
                                drawCircle(
                                    color = Color.White,
                                    radius = if (isActiveEdge) 16f else 11f,
                                    center = mid
                                )
                                drawCircle(
                                    color = tokens.accent,
                                    radius = if (isActiveEdge) 10f else 6f,
                                    center = mid
                                )
                            }

                            // Corner handles
                            pts.forEachIndexed { idx, pt ->
                                val edgePair = activeEdgeIdx?.let { EDGE_PAIRS[it] }
                                val isConnectedToActiveEdge = edgePair != null && (idx == edgePair.first || idx == edgePair.second)
                                val isActive = activeCornerIdx == idx || isConnectedToActiveEdge || draggingWholeBox
                                drawCircle(
                                    color = Color.White,
                                    radius = if (isActive) 22f else 17f,
                                    center = pt
                                )
                                drawCircle(
                                    color = tokens.accent,
                                    radius = if (isActive) 15f else 11f,
                                    center = pt
                                )
                            }
                        }
                    }
                }
            }

            // Bottom thumb-zone controls
            Surface(
                color = tokens.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(
                            onClick = {
                                corners = listOf(
                                    Offset(0.08f, 0.08f),
                                    Offset(0.92f, 0.08f),
                                    Offset(0.92f, 0.92f),
                                    Offset(0.08f, 0.92f)
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Inset", color = tokens.textPrimary, fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = {
                                corners = listOf(
                                    Offset(0f, 0f),
                                    Offset(1f, 0f),
                                    Offset(1f, 1f),
                                    Offset(0f, 1f)
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.RestartAlt, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Full", color = tokens.textPrimary, fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = { rotationDegrees = (rotationDegrees + 90) % 360 }
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.RotateRight, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rotate", color = tokens.textPrimary, fontSize = 12.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            enabled = !isSaving,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Cancel", color = tokens.textSecondary, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            enabled = displayBitmap != null && !isSaving,
                            onClick = {
                                val bmp = displayBitmap ?: return@Button
                                isSaving = true
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        warpAndSaveKeystone(context, bmp, corners)
                                    }
                                    isSaving = false
                                    if (saved != null) onCropped(saved) else onCancel()
                                }
                            },
                            modifier = Modifier.weight(1.6f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                        ) {
                            Text(
                                text = if (isSaving) "Flattening..." else "Use Page →",
                                color = tokens.background,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun isPointInsideQuad(p: Offset, quad: List<Offset>): Boolean {
    var inside = false
    var j = quad.lastIndex
    for (i in quad.indices) {
        val pi = quad[i]
        val pj = quad[j]
        val intersects = ((pi.y > p.y) != (pj.y > p.y)) &&
                (p.x < (pj.x - pi.x) * (p.y - pi.y) / (pj.y - pi.y + 1e-6f) + pi.x)
        if (intersects) inside = !inside
        j = i
    }
    return inside
}

private fun decodeWithExifOrientation(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null

        val exifOrientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return raw
        }

        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        rotated
    }.getOrNull()
}

private fun warpAndSaveKeystone(
    context: Context,
    srcBitmap: Bitmap,
    normCorners: List<Offset>
): Uri? {
    return runCatching {
        val w = srcBitmap.width.toFloat()
        val h = srcBitmap.height.toFloat()
        val tl = Offset(normCorners[0].x * w, normCorners[0].y * h)
        val tr = Offset(normCorners[1].x * w, normCorners[1].y * h)
        val br = Offset(normCorners[2].x * w, normCorners[2].y * h)
        val bl = Offset(normCorners[3].x * w, normCorners[3].y * h)

        val outW = max(hypot(tr.x - tl.x, tr.y - tl.y), hypot(br.x - bl.x, br.y - bl.y)).toInt().coerceAtLeast(320)
        val outH = max(hypot(bl.x - tl.x, bl.y - tl.y), hypot(br.x - tr.x, br.y - tr.y)).toInt().coerceAtLeast(320)

        val src = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)
        val dst = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())

        val matrix = Matrix().apply { setPolyToPoly(src, 0, dst, 0, 4) }
        val warped = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        Canvas(warped).drawBitmap(srcBitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))

        val dir = File(context.cacheDir, "keystone_crops").apply { mkdirs() }
        val outFile = File(dir, "crop_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { out ->
            warped.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        warped.recycle()
        Uri.fromFile(outFile)
    }.getOrNull()
}