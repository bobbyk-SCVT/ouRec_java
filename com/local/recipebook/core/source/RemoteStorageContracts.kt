/*
 * ARCH CONTRACT — RemoteStorageContracts
 * Role: Open-ended remote storage provider seam and portable workspace snapshot schema for backups and household sync.
 * Owns: RemoteStorageProvider interface, RemoteBackendKind, and WorkspaceStateSnapshot (never storing device-only API keys).
 * Does NOT own: Concrete network/SAF I/O implementations (Step 12B) or UI settings screens.
 * Depends on: data.schema.Meal, data.schema.Recipe, data.storage.CustomSubstitution, data.storage.OngoingGroceryItem, data.storage.SmartShelf
 * Invariant: All snapshot fields carry safe defaults (Rule 3D); gemini_api_key and tour history are NEVER serialized into remote snapshots.
 */
package com.local.recipebook.core.source

import com.local.recipebook.core.identity.LocalUserProfile
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.CustomSubstitution
import com.local.recipebook.data.storage.OngoingGroceryItem
import com.local.recipebook.data.storage.SmartShelf
import com.local.recipebook.domain.math.ConversionRule
import kotlinx.serialization.Serializable

@Serializable
enum class RemoteBackendKind {
    /** User-picked Android SAF folder (local phone folder, SD card, Drive, Dropbox, Nextcloud, Syncthing). */
    SAF_FOLDER,
    /** Pro tier: WebDAV (Nextcloud, OwnCloud, Synology, Apache/Nginx). */
    WEBDAV,
    /** Pro tier: SFTP / SSH file server. */
    SFTP,
    /** Pro tier: FTP / FTPS server. */
    FTP,
    /** Pro tier: Custom self-hosted REST/sync endpoint. */
    CUSTOM_SERVER
}

@Serializable
data class RemoteSnapshotEnvelope(
    val schemaVersion: Int = 1,
    val deviceInstallId: String = "",
    val ownerProfile: LocalUserProfile? = null,
    val exportedAtEpochMs: Long = 0L,
    val recipes: List<Recipe> = emptyList(),
    val meals: List<Meal> = emptyList(),
    val deletedIds: Map<String, Long> = emptyMap(),
    val workspace: WorkspaceStateSnapshot = WorkspaceStateSnapshot()
)

@Serializable
data class WorkspaceStateSnapshot(
    val smartShelves: List<SmartShelf> = emptyList(),
    val weeklyMealPlan: Map<String, List<String>> = emptyMap(),
    val mealReadyTimes: Map<String, String> = emptyMap(),
    val ongoingGroceryItems: List<OngoingGroceryItem> = emptyList(),
    val checkedGroceryKeys: Set<String> = emptySet(),
    val conversionOverrides: Map<String, ConversionRule> = emptyMap(),
    val densityOverrides: Map<String, Double> = emptyMap(),
    val customSubstitutions: List<CustomSubstitution> = emptyList(),
    val collectionCovers: Map<String, String> = emptyMap()
)

interface RemoteStorageProvider {
    val kind: RemoteBackendKind
    val descriptor: SourceDescriptor

    suspend fun testConnection(): Result<String>
    suspend fun pushEnvelope(envelope: RemoteSnapshotEnvelope): Result<Unit>
    suspend fun pullEnvelopes(): Result<List<RemoteSnapshotEnvelope>>
    suspend fun listRemoteFiles(): Result<List<String>>
}
