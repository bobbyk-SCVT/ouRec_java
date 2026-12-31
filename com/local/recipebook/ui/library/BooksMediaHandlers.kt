package com.local.recipebook.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

internal enum class KeystoneTarget {
    BULK_COVER,
    BULK_PAGE,
    SINGLE_PAGE,
    COLLECTION_COVER,
    QR_SCAN
}

internal fun createTempCaptureUri(context: Context): Uri {
    val dir = File(context.cacheDir, "captures").apply { mkdirs() }
    val file = File(dir, "recipe_scan_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

internal fun saveCollectionCoverToInternalStorage(context: Context, uri: Uri): String? {
    return runCatching {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val decoded = inputStream.use { BitmapFactory.decodeStream(it) } ?: return null

        val maxDim = 900
        val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else {
            decoded
        }

        val dir = File(context.filesDir, "collection_covers").apply { mkdirs() }
        val outFile = File(dir, "cover_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { out ->
            resized.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        if (resized !== decoded) decoded.recycle()
        decoded.recycle()
        outFile.absolutePath
    }.getOrNull()
}

internal fun saveQueuedPageToInternalStorage(context: Context, uri: Uri): String? {
    return runCatching {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val decoded = inputStream.use { BitmapFactory.decodeStream(it) } ?: return null

        val maxDim = 1600
        val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else {
            decoded
        }

        val dir = File(context.filesDir, "scan_queue_pages").apply { mkdirs() }
        val outFile = File(dir, "page_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
        FileOutputStream(outFile).use { out ->
            resized.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        if (resized !== decoded) decoded.recycle()
        decoded.recycle()
        outFile.absolutePath
    }.getOrNull()
}