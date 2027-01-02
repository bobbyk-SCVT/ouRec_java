/*
 * ARCH CONTRACT — IngredientTextSanitizer
 * Role: Single normalization/sanitization pass for ingredient names feeding tag clouds and autocomplete.
 * Owns: HTML entity decoding, JSON escape/control-char stripping, stray sigil/punctuation trimming, and whitespace collapse.
 * Does NOT own: Recipe persistence, ingredient parsing (IngredientLineParser), or UI rendering.
 * Depends on: android.text.Html (pure Android framework, zero external deps).
 * Invariant: Idempotent and safe on blank/malformed strings; never throws.
 */
package com.local.recipebook.core.format

import android.text.Html

object IngredientTextSanitizer {
    private val escapedJunkRegex = Regex("""\\([nrt"\\/])""")
    private val controlCharsRegex = Regex("""[\u0000-\u001F\u007F]""")
    private val edgeJunkRegex = Regex("""^[#$%&@*\-•.,:;!?'"()\[\]{}\s]+|[#$%&@*\-•.,:;!?'"()\[\]{}\s]+$""")
    private val multiSpaceRegex = Regex("""\s+""")

    fun clean(raw: String): String {
        if (raw.isBlank()) return ""
        val unescaped = raw
            .replace(escapedJunkRegex, " ")
            .replace(controlCharsRegex, " ")
        val decoded = runCatching {
            Html.fromHtml(unescaped, Html.FROM_HTML_MODE_LEGACY).toString()
        }.getOrDefault(unescaped)
        return decoded
            .replace('\u00A0', ' ')
            .replace(edgeJunkRegex, "")
            .replace(multiSpaceRegex, " ")
            .trim()
            .lowercase()
    }
}
