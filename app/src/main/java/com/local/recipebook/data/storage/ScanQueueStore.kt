package com.local.recipebook.data.storage

import android.content.Context
import com.local.recipebook.data.schema.Recipe
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class ScanQueueStatus {
    PENDING,
    PROCESSING,
    READY_FOR_REVIEW,
    NEEDS_RETRY,
    DISCARDED
}

@Serializable
data class ScanQueueItem(
    val id: String = "sq_${System.currentTimeMillis()}_${(100..999).random()}",
    val bookTitle: String,
    val imagePath: String,
    val useAi: Boolean = true,
    val isCover: Boolean = false,
    val batchTags: List<String> = emptyList(),
    val batchCategories: List<String> = emptyList(),
    val batchMeals: List<String> = emptyList(),
    val status: ScanQueueStatus = ScanQueueStatus.PENDING,
    val attemptsInWave: Int = 0,
    val totalAttempts: Int = 0,
    val lastError: String? = null,
    val parsedRecipe: Recipe? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

class ScanQueueStore(context: Context) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val queueFile = File(context.filesDir, "cookbook_scan_queue.json")

    fun loadQueue(): List<ScanQueueItem> {
        if (!queueFile.exists()) return emptyList()
        return runCatching {
            val result: List<ScanQueueItem> = json.decodeFromString(queueFile.readText())
            result
        }.getOrDefault(emptyList())
    }

    fun saveQueue(items: List<ScanQueueItem>) {
        queueFile.writeText(json.encodeToString(items))
    }

    fun enqueue(newItems: List<ScanQueueItem>): List<ScanQueueItem> {
        val updated = loadQueue() + newItems
        saveQueue(updated)
        return updated
    }

    fun updateItem(itemId: String, transform: (ScanQueueItem) -> ScanQueueItem): List<ScanQueueItem> {
        val updated = loadQueue().map { item ->
            if (item.id == itemId) transform(item) else item
        }
        saveQueue(updated)
        return updated
    }

    /**
     * Grants a fresh wave of 4 attempts for an item that paused in NEEDS_RETRY.
     */
    fun grantFourMoreAttempts(itemId: String): List<ScanQueueItem> {
        return updateItem(itemId) { item ->
            item.copy(
                status = ScanQueueStatus.PENDING,
                attemptsInWave = 0,
                lastError = null
            )
        }
    }

    fun removeItem(itemId: String): List<ScanQueueItem> {
        val updated = loadQueue().filterNot { it.id == itemId }
        saveQueue(updated)
        return updated
    }

    fun clearCompletedOrDiscarded(): List<ScanQueueItem> {
        val updated = loadQueue().filterNot { it.status == ScanQueueStatus.DISCARDED }
        saveQueue(updated)
        return updated
    }
}