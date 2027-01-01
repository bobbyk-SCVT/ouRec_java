/*
 * ARCH CONTRACT — OcrRecipeImporter
 * Role: Offline on-device ML Kit OCR extraction for single/multi-page recipe photos and bitmaps.
 * Owns: Two-column layout ordering, OCR line normalization, noise filtering, and retry handling.
 * Does NOT own: Cloud AI transcription (GeminiVisionImporter) or UI review dialogs.
 * Depends on: com.google.mlkit.vision.text.TextRecognition, domain.ingest.RecipeTextParser
 * Invariant: 100% local/offline; always prefer before offering opt-in Gemini Vision.
 */
package com.local.recipebook.domain.ingest

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.local.recipebook.data.schema.Recipe
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine

object OcrRecipeImporter {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /**
     * Extracts clean, layout-ordered OCR text from a single image without forcing Recipe parsing.
     * Used by SharedIntakeSheet (Smart Import) so snapped photos can auto-sort into
     * Grocery, Recipes, Planning, or Brain Data.
     */
    suspend fun extractTextFromUri(
        context: Context,
        imageUri: Uri,
        onRetryStatus: ((String) -> Unit)? = null
    ): Result<String> = runCatching {
        val inputImage = InputImage.fromFilePath(context, imageUri)
        val visionText = processImageWithRetry(
            image = inputImage,
            onRetryStatus = onRetryStatus
        )
        val cleaned = assembleReadableText(visionText, inputImage.width)
        require(cleaned.isNotBlank()) { "No readable text found in that photo." }
        cleaned
    }

    suspend fun importFromUri(
        context: Context,
        imageUri: Uri,
        onRetryStatus: ((String) -> Unit)? = null
    ): Result<Recipe> = importFromUris(context, listOf(imageUri), onRetryStatus)

    suspend fun importFromUris(
        context: Context,
        imageUris: List<Uri>,
        onRetryStatus: ((String) -> Unit)? = null
    ): Result<Recipe> = runCatching {
        require(imageUris.isNotEmpty()) { "Select or snap at least one recipe page." }
        val combinedPages = imageUris.mapIndexedNotNull { index, uri ->
            val inputImage = InputImage.fromFilePath(context, uri)
            val visionText = processImageWithRetry(
                image = inputImage,
                pageLabel = if (imageUris.size > 1) "page ${index + 1}/${imageUris.size}" else null,
                onRetryStatus = onRetryStatus
            )
            assembleReadableText(visionText, inputImage.width).takeIf { it.isNotBlank() }
        }.joinToString("\n\n")

        require(combinedPages.isNotBlank()) { "No readable text found in those images." }
        RecipeTextParser.parseRawText(combinedPages, defaultBook = "Scanned Recipes")
            .copy(tags = listOf("scanned", "imported"))
    }

    suspend fun importFromBitmap(
        bitmap: Bitmap,
        onRetryStatus: ((String) -> Unit)? = null
    ): Result<Recipe> = runCatching {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val visionText = processImageWithRetry(
            image = inputImage,
            onRetryStatus = onRetryStatus
        )
        val cleanedText = assembleReadableText(visionText, bitmap.width)
        require(cleanedText.isNotBlank()) { "No readable text found in that photo." }
        RecipeTextParser.parseRawText(cleanedText, defaultBook = "Scanned Recipes")
            .copy(tags = listOf("scanned", "imported"))
    }

    private suspend fun processImageWithRetry(
        image: InputImage,
        maxAttempts: Int = 3,
        initialDelayMs: Long = 800L,
        pageLabel: String? = null,
        onRetryStatus: ((String) -> Unit)? = null
    ): Text {
        var currentDelay = initialDelayMs
        var lastError: Throwable? = null

        for (attempt in 1..maxAttempts) {
            try {
                return processImageOnce(image)
            } catch (e: Throwable) {
                lastError = e
                if (attempt == maxAttempts) break
                val prefix = if (pageLabel != null) "Scanning $pageLabel — " else ""
                onRetryStatus?.invoke("${prefix}busy, retrying (${attempt + 1}/$maxAttempts)...")
                delay(currentDelay)
                currentDelay *= 2
            }
        }
        throw lastError ?: IllegalStateException("Unable to process image after $maxAttempts attempts.")
    }

    private suspend fun processImageOnce(image: InputImage): Text =
        suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resumeWithException(e)
                }
        }

    private fun assembleReadableText(visionText: Text, imageWidth: Int): String {
        val blocks = visionText.textBlocks.filter { it.text.isNotBlank() }
        if (blocks.isEmpty()) return ""

        val effectiveWidth = if (imageWidth > 0) imageWidth else {
            blocks.maxOfOrNull { it.boundingBox?.right ?: 0 } ?: 1000
        }
        val midX = effectiveWidth * 0.45f

        val leftBlocks = blocks.filter { (it.boundingBox?.left ?: 0) < midX && (it.boundingBox?.right ?: 0) <= effectiveWidth * 0.62f }
        val rightBlocks = blocks.filter { (it.boundingBox?.left ?: 0) >= midX * 0.9f }
        val isTwoColumn = leftBlocks.size >= 2 && rightBlocks.size >= 2

        val orderedBlocks = if (isTwoColumn) {
            val fullWidthHeader = blocks.filter {
                (it.boundingBox?.left ?: 0) < midX && (it.boundingBox?.right ?: 0) > effectiveWidth * 0.62f
            }.sortedBy { it.boundingBox?.top ?: 0 }
            val remainingLeft = (leftBlocks - fullWidthHeader.toSet()).sortedBy { it.boundingBox?.top ?: 0 }
            val remainingRight = (rightBlocks - fullWidthHeader.toSet()).sortedBy { it.boundingBox?.top ?: 0 }
            fullWidthHeader + remainingLeft + remainingRight
        } else {
            blocks.sortedWith(compareBy({ (it.boundingBox?.top ?: 0) / 30 }, { it.boundingBox?.left ?: 0 }))
        }

        val mergedLines = mutableListOf<String>()
        for (block in orderedBlocks) {
            for (line in block.lines) {
                val clean = normalizeOcrLine(line.text)
                if (clean.isBlank() || isNoiseLine(clean)) continue

                val startsNewItem = isNewLogicalLine(clean)
                if (mergedLines.isEmpty() || startsNewItem) {
                    mergedLines.add(clean)
                } else {
                    val prev = mergedLines.removeAt(mergedLines.lastIndex)
                    mergedLines.add(if (prev.endsWith("-")) prev.dropLast(1) + clean else "$prev $clean")
                }
            }
        }
        return mergedLines.joinToString("\n")
    }

    /**
     * Heuristic check for low-quality / messy handwriting OCR output.
     * Returns true when text looks like gibberish, stray symbols, or broken single-letter fragments.
     */
    fun looksLikeGarbage(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val nonSpaceChars = trimmed.filter { !it.isWhitespace() }
        if (nonSpaceChars.isEmpty()) return true

        val weirdSymbols = nonSpaceChars.count { !it.isLetterOrDigit() && it !in setOf(',', '.', '/', '-', '&', ':', ';', '(', ')', '\'', '"', '#') }
        val symbolRatio = weirdSymbols.toFloat() / nonSpaceChars.length.toFloat()
        if (symbolRatio > 0.22f) return true

        val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return true

        val avgWordLen = words.map { it.length }.average()
        val singleCharRatio = words.count { it.length == 1 && it !in setOf("a", "A", "I", "1", "2", "3", "4", "5", "6", "7", "8", "9", "&") }.toFloat() / words.size.toFloat()
        if (singleCharRatio > 0.35f) return true
        if (words.size >= 4 && avgWordLen < 2.2) return true

        val noVowelWords = words.count { w ->
            w.length >= 3 && w.all { it.isLetter() } && w.none { it.lowercaseChar() in "aeiouy" }
        }
        val noVowelRatio = noVowelWords.toFloat() / words.size.toFloat()
        if (noVowelRatio > 0.45f) return true

        return lines.all { it.length <= 2 }
    }

    private fun normalizeOcrLine(raw: String): String {
        return raw.trim()
            .replace(Regex("(\\d)\\s*/\\s*(\\d)"), "$1/$2")
            .replace(Regex("\\b(\\d{3})\\s*[oO°*]?\\s*([FC])\\b"), "$1°$2")
            .replace(Regex("^[lI](?=\\s+(?:cup|cups|tbsp|tsp|oz|lb|g|ml|clove|can|pinch|large|medium|small|1/\\d))", RegexOption.IGNORE_CASE), "1")
            .replace(Regex("\\s+"), " ")
    }

    private fun isNoiseLine(line: String): Boolean {
        val lower = line.lowercase().trim()
        if (lower.matches(Regex("^(?:page\\s*)?\\d{1,3}$"))) return true
        val junkPhrases = setOf(
            "jump to recipe", "print recipe", "save recipe", "rate this recipe",
            "advertisement", "share", "pin", "tweet", "email", "prep time", "cook time", "total time"
        )
        return lower in junkPhrases
    }

    private fun isNewLogicalLine(line: String): Boolean {
        if (line.endsWith(":") && line.length <= 35) return true
        if (line.matches(Regex("^[-•*▪◦]\\s*.*"))) return true
        if (line.matches(Regex("^(?:step\\s*)?\\d+[.):]\\s+.*", RegexOption.IGNORE_CASE))) return true
        if (line.matches(Regex("^(?:\\d+|[¼½¾⅓⅔⅛⅜⅝⅞]).*"))) return true
        val lower = line.lowercase()
        return lower.startsWith("ingredients") || lower.startsWith("instructions") ||
                lower.startsWith("directions") || lower.startsWith("method") || lower.startsWith("serves")
    }
}
