package com.local.recipebook

import android.content.Intent
import android.net.Uri
import android.os.Build

sealed interface IncomingAppPayload {
    data class SharedText(val text: String) : IncomingAppPayload
    data class SharedImage(val uri: Uri) : IncomingAppPayload
    data class SharedImages(val uris: List<Uri>) : IncomingAppPayload
    data class RecipeBundle(val uri: Uri) : IncomingAppPayload
    data class GroceryItems(val items: List<String>) : IncomingAppPayload
}

object AppIntentRouter {

    private val GROCERY_SCHEMES = setOf("recipebook", "ourecipe", "herecipe")

    @Suppress("DEPRECATION")
    fun parse(intent: Intent?): IncomingAppPayload? {
        val action = intent?.action ?: return null
        return when (action) {
            Intent.ACTION_PROCESS_TEXT -> {
                val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
                    ?.toString()
                    ?.takeIf { it.isNotBlank() }
                    ?: return null
                IncomingAppPayload.SharedText(selected)
            }
            Intent.ACTION_SEND -> {
                val mime = intent.type.orEmpty()
                when {
                    mime == "text/plain" -> {
                        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                            ?.takeIf { it.isNotBlank() }
                            ?: return null
                        parseVoiceGroceryCommand(text)?.let { IncomingAppPayload.GroceryItems(it) }
                            ?: IncomingAppPayload.SharedText(text)
                    }
                    mime.startsWith("image/") -> {
                        extractStreamUri(intent)?.let { IncomingAppPayload.SharedImage(it) }
                    }
                    else -> {
                        extractStreamUri(intent)?.let { IncomingAppPayload.RecipeBundle(it) }
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = extractStreamUriList(intent)
                when {
                    uris.isEmpty() -> null
                    uris.size == 1 -> IncomingAppPayload.SharedImage(uris.first())
                    else -> IncomingAppPayload.SharedImages(uris)
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return null
                if (uri.scheme in GROCERY_SCHEMES && uri.host == "grocery") {
                    val raw = uri.getQueryParameter("items") ?: uri.getQueryParameter("item")
                    val items = splitGroceryList(raw.orEmpty())
                    if (items.isNotEmpty()) {
                        return IncomingAppPayload.GroceryItems(items)
                    }
                }
                IncomingAppPayload.RecipeBundle(uri)
            }
            else -> null
        }
    }

    private fun parseVoiceGroceryCommand(text: String): List<String>? {
        val trimmed = text.trim()
        val match = Regex(
            pattern = """^add\s+(.+?)\s+to\s+(?:my\s+|the\s+)?(?:grocery|shopping)\s+list[.!?]*$""",
            option = RegexOption.IGNORE_CASE
        ).find(trimmed) ?: return null

        val items = splitGroceryList(match.groupValues[1])
        return items.takeIf { it.isNotEmpty() }
    }

    private fun splitGroceryList(raw: String): List<String> {
        return raw
            .replace(Regex("""\s+and\s+""", RegexOption.IGNORE_CASE), ",")
            .split(Regex("""[,\n]+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUriList(intent: Intent): List<Uri> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        }
    }
}
