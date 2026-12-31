package com.local.recipebook.core.intake

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

/**
 * Copies temporary content:// URIs from Android Share Intents into app-internal storage
 * immediately so queued scans and recipe cover photos survive reboots and task clears.
 */
object IntakeUriCopier {
    fun copyToInternalCache(context: Context, uri: Uri, subDir: String = "intake"): File? {
        return runCatching {
            val dir = File(context.filesDir, subDir).apply { if (!exists()) mkdirs() }
            val ext = when (context.contentResolver.getType(uri)?.lowercase()) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val dest = File(dir, "shared_${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            if (dest.length() > 0L) dest else null
        }.getOrNull()
    }
}
