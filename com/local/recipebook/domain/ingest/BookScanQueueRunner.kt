/*
 * ARCH CONTRACT — BookScanQueueRunner
 * Role: Processes queued multi-page book scans sequentially with retry waves and crash recovery.
 * Owns: Wave execution loop, PROCESSING->PENDING recovery, and merging batch categories/tags into scanned recipes.
 * Does NOT own: Queue persistence format (ScanQueueStore) or OCR/AI extraction logic itself.
 * Depends on: android.content.Context, data.storage.ScanQueueStore, domain.ingest.GeminiVisionImporter, domain.ingest.OcrRecipeImporter
 * Invariant: Must use locally copied filesDir image paths only; never invoke Gemini Vision unless item.useAi is true and an API key is configured.
 */
package com.local.recipebook.domain.ingest

import android.content.Context
import android.net.Uri
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.ScanQueueItem
import com.local.recipebook.data.storage.ScanQueueStatus
import com.local.recipebook.data.storage.ScanQueueStore
import java.io.File
import kotlinx.coroutines.delay

object BookScanQueueRunner {
    const val MAX_ATTEMPTS_PER_WAVE = 4

    /**
     * Processes one PENDING item at a time so API rate limits are respected.
     * Any items left stuck in PROCESSING (e.g. if the app was backgrounded or
     * killed mid-scan) are automatically recovered back to PENDING first.
     * Each item gets up to 4 attempts per wave. If all 4 fail, it moves to
     * NEEDS_RETRY so the user can tap "Try 4 More" at any time.
     */
    suspend fun processNextWave(
        context: Context,
        store: ScanQueueStore,
        geminiApiKey: String,
        availableTags: List<String>,
        onQueueChanged: (List<ScanQueueItem>) -> Unit
    ) {
        // Recover any items left stuck in PROCESSING if the app was backgrounded or killed mid-scan
        val initialQueue = store.loadQueue()
        if (initialQueue.any { it.status == ScanQueueStatus.PROCESSING }) {
            val recovered = initialQueue.map { item ->
                if (item.status == ScanQueueStatus.PROCESSING) {
                    item.copy(status = ScanQueueStatus.PENDING)
                } else {
                    item
                }
            }
            store.saveQueue(recovered)
            onQueueChanged(recovered)
        }

        while (true) {
            val currentQueue = store.loadQueue()
            val next = currentQueue.firstOrNull { it.status == ScanQueueStatus.PENDING } ?: break

            var updated = store.updateItem(next.id) {
                it.copy(status = ScanQueueStatus.PROCESSING, lastError = null)
            }
            onQueueChanged(updated)

            var successRecipe: Recipe? = null
            var lastFailureMessage: String? = null
            var attemptsUsed = next.attemptsInWave
            var totalUsed = next.totalAttempts

            while (attemptsUsed < MAX_ATTEMPTS_PER_WAVE && successRecipe == null) {
                attemptsUsed++
                totalUsed++

                updated = store.updateItem(next.id) {
                    it.copy(
                        status = ScanQueueStatus.PROCESSING,
                        attemptsInWave = attemptsUsed,
                        totalAttempts = totalUsed
                    )
                }
                onQueueChanged(updated)

                val pageUri = Uri.fromFile(File(next.imagePath))
                val result = if (next.useAi && geminiApiKey.isNotBlank()) {
                    GeminiVisionImporter.importHandwritingFromUris(
                        context,
                        listOf(pageUri),
                        geminiApiKey,
                        availableTags
                    )
                } else {
                    OcrRecipeImporter.importFromUris(
                        context,
                        listOf(pageUri)
                    )
                }

                result.onSuccess { rawRecipe ->
                    val book = next.bookTitle.trim().ifBlank { rawRecipe.bookTitle }

                    val mergedCats = (listOf(book) +
                            next.batchCategories +
                            rawRecipe.effectiveCategories)
                        .map { it.trim().removePrefix("&") }
                        .filter { it.isNotBlank() }
                        .distinctBy { it.lowercase() }

                    val mergedTags = (rawRecipe.tags + next.batchTags)
                        .map { it.trim().removePrefix("#").lowercase() }
                        .filter { it.isNotBlank() }
                        .distinct()

                    successRecipe = rawRecipe.copy(
                        bookTitle = book,
                        bookTitles = mergedCats,
                        tags = mergedTags
                    )
                }.onFailure { err ->
                    lastFailureMessage = err.message ?: "Scan failed."
                    if (attemptsUsed < MAX_ATTEMPTS_PER_WAVE) {
                        delay(1500L * attemptsUsed)
                    }
                }
            }

            updated = if (successRecipe != null) {
                store.updateItem(next.id) {
                    it.copy(
                        status = ScanQueueStatus.READY_FOR_REVIEW,
                        parsedRecipe = successRecipe,
                        lastError = null
                    )
                }
            } else {
                store.updateItem(next.id) {
                    it.copy(
                        status = ScanQueueStatus.NEEDS_RETRY,
                        lastError = "Tried $attemptsUsed times ($totalUsed total): ${lastFailureMessage ?: "Couldn't read page."}"
                    )
                }
            }
            onQueueChanged(updated)
        }
    }
}
