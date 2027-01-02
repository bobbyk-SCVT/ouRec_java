/*
 * ARCH CONTRACT — SafFolderSyncProvider
 * Role: Android Storage Access Framework (SAF) folder backup & household sync provider implementing RemoteStorageProvider.
 * Owns: Persisted tree URI read/write, atomic temp-then-rename envelope writes, rotating history/ snapshots,
 *       and per-device sync/device-<installId>.json discovery for conflict-free household merges.
 * Does NOT own: UI pickers (StorageSyncSettingsCard) or library merge conflict resolution (RemoteSyncCoordinator).
 * Depends on: core.source.RemoteStorageProvider, core.source.RemoteSnapshotEnvelope, androidx.documentfile.provider.DocumentFile
 * Invariant: Never overwrite a live snapshot with partial JSON; always exclude device-only secrets (gemini_api_key).
 */
package com.local.recipebook.data.storage

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.local.recipebook.core.identity.PrefsInstallIdentityStore
import com.local.recipebook.core.source.RemoteBackendKind
import com.local.recipebook.core.source.RemoteSnapshotEnvelope
import com.local.recipebook.core.source.RemoteStorageProvider
import com.local.recipebook.core.source.SourceDescriptor
import com.local.recipebook.core.source.SourceKind
import com.local.recipebook.core.source.SyncPolicy
import com.local.recipebook.core.source.WorkspaceStateSnapshot
import com.local.recipebook.data.schema.ActiveSessionMirror
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@kotlinx.serialization.Serializable
data class GuestLocation(
    val id: String,
    val label: String,
    val treeUri: String,
    val lastSyncEpochMs: Long = 0L,
    val recipeCount: Int = 0,
    val isVisibleOnHome: Boolean = true,
    val houseSigilId: String = "home"
)

class SafFolderSyncProvider(
    private val context: Context,
    private val treeUri: Uri,
    private val syncPolicy: SyncPolicy = SyncPolicy.MANUAL_PUSH_PULL
) : RemoteStorageProvider {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    override val kind: RemoteBackendKind = RemoteBackendKind.SAF_FOLDER

    override val descriptor: SourceDescriptor = SourceDescriptor(
        id = "saf_${treeUri.hashCode()}",
        label = resolveFolderLabel(context, treeUri),
        kind = SourceKind.CLOUD_FOLDER,
        syncPolicy = syncPolicy,
        readOnly = false,
        endpointHint = treeUri.toString()
    )

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Could not access the selected folder.")
            require(root.exists() && root.canWrite()) { "Selected folder is not writable." }
            "Connected to ${root.name ?: "folder"}"
        }
    }

    override suspend fun pushEnvelope(envelope: RemoteSnapshotEnvelope): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Could not access the selected folder.")
            require(root.canWrite()) { "Selected folder is not writable." }

            val payload = json.encodeToString(envelope)
            require(payload.isNotBlank() && payload.trimStart().startsWith("{")) {
                "Generated snapshot failed integrity check."
            }

            // 1. Write latest snapshot atomically via temp file
            writeAtomicFile(root, "ourecipes-latest.json", payload)

            // 2. Write per-device household dropbox file: sync/device-<installId>.json
            val syncDir = root.findFile("sync")?.takeIf { it.isDirectory }
                ?: root.createDirectory("sync")
                ?: error("Could not create sync/ folder.")
            val safeId = envelope.deviceInstallId.ifBlank { "unknown" }
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            writeAtomicFile(syncDir, "device-$safeId.json", payload)

            // 3. Rotating backup in history/ (keep last 5)
            val historyDir = root.findFile("history")?.takeIf { it.isDirectory }
                ?: root.createDirectory("history")
            if (historyDir != null) {
                val stamp = SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(Date())
                writeAtomicFile(historyDir, "backup-$stamp.json", payload)
                pruneHistory(historyDir, keepCount = 5)
            }
        }
    }

    override suspend fun pullEnvelopes(): Result<List<RemoteSnapshotEnvelope>> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Could not access the selected folder.")
            val envelopes = mutableListOf<RemoteSnapshotEnvelope>()

            // Read household per-device dropboxes first
            val syncDir = root.findFile("sync")?.takeIf { it.isDirectory }
            syncDir?.listFiles()?.filter { it.isFile && it.name?.endsWith(".json") == true }?.forEach { file ->
                readEnvelopeFile(file)?.let { envelopes.add(it) }
            }

            // Fallback: read ourecipes-latest.json if no sync/ files exist yet
            if (envelopes.isEmpty()) {
                root.findFile("ourecipes-latest.json")?.takeIf { it.isFile }?.let { file ->
                    readEnvelopeFile(file)?.let { envelopes.add(it) }
                }
            }
            envelopes
        }
    }

    /**
     * Writes THIS device's guest snapshot into guests/device-<installId>.json inside a host's shared folder.
     * Tombstones are intentionally cleared so a guest can NEVER delete a host's recipes.
     */
    suspend fun pushGuestEnvelope(envelope: RemoteSnapshotEnvelope): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Could not access the guest folder.")
            require(root.canWrite()) { "Guest folder is read-only." }
            val safeGuest = envelope.copy(deletedIds = emptyMap())
            val payload = json.encodeToString(safeGuest)
            val guestsDir = root.findFile("guests")?.takeIf { it.isDirectory }
                ?: root.createDirectory("guests")
                ?: error("Could not create guests/ folder.")
            val safeId = safeGuest.deviceInstallId.ifBlank { "unknown" }
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            writeAtomicFile(guestsDir, "device-$safeId.json", payload)
        }
    }

    /**
     * Reads only host recipes/meals marked `shareWithGuests = true` from sync/ (and fallback
     * ourecipes-latest.json) WITHOUT applying tombstones to the local library. Used to populate
     * a locked, read-only Guest Shelf.
     */
    suspend fun pullHostEnvelopesReadOnly(): Result<List<RemoteSnapshotEnvelope>> =
        pullEnvelopes().map { envelopes ->
            envelopes.map { env ->
                env.copy(
                    recipes = env.recipes.filter { it.shareWithGuests },
                    meals = env.meals.filter { it.shareWithGuests },
                    deletedIds = emptyMap()
                )
            }
        }

    /**
     * Scans guests/device-*.json inside THIS folder so a host automatically discovers
     * any guest who dropped their snapshot into the shared folder—without requiring the
     * host to manually link a separate folder. Always clears deletedIds and filters to
     * `shareWithGuests = true` so deletes never cross between Homes and Guests.
     */
    suspend fun pullGuestEnvelopesReadOnly(): Result<List<RemoteSnapshotEnvelope>> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Could not access the selected folder.")
            val guestsDir = root.findFile("guests")?.takeIf { it.isDirectory }
                ?: return@runCatching emptyList()
            guestsDir.listFiles()
                .filter { it.isFile && it.name?.endsWith(".json") == true }
                .mapNotNull { file -> readEnvelopeFile(file) }
                .map { env ->
                    env.copy(
                        recipes = env.recipes.filter { it.shareWithGuests },
                        meals = env.meals.filter { it.shareWithGuests },
                        deletedIds = emptyMap()
                    )
                }
        }
    }

    /**
     * Writes THIS device's active cooking session into sessions/session-<installId>.json.
     * Kept separate from library backups and rotating history/ snapshots so handoffs never bloat backups.
     * NEVER called for Guest folders.
     */
    suspend fun pushSessionMirror(mirror: ActiveSessionMirror): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Could not access the selected folder.")
            require(root.canWrite()) { "Selected folder is not writable." }
            val sessionsDir = root.findFile("sessions")?.takeIf { it.isDirectory }
                ?: root.createDirectory("sessions")
                ?: error("Could not create sessions/ folder.")
            val safeId = mirror.deviceInstallId.ifBlank { "unknown" }
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val payload = json.encodeToString(mirror)
            writeAtomicFile(sessionsDir, "session-$safeId.json", payload)
        }
    }

    /**
     * Pulls active cooking sessions from other devices in the SAME household (matching effectiveHousehold).
     */
    suspend fun pullHouseholdSessionMirrors(
        localInstallId: String,
        localHousehold: String
    ): Result<List<ActiveSessionMirror>> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Could not access the selected folder.")
            val sessionsDir = root.findFile("sessions")?.takeIf { it.isDirectory }
                ?: return@runCatching emptyList()
            val cleanLocalHome = localHousehold.trim().lowercase()
            sessionsDir.listFiles()
                .filter { it.isFile && it.name?.startsWith("session-") == true && it.name?.endsWith(".json") == true }
                .mapNotNull { file ->
                    runCatching {
                        val raw = context.contentResolver.openInputStream(file.uri)?.bufferedReader()?.use { it.readText() }
                            ?: return@runCatching null
                        json.decodeFromString<ActiveSessionMirror>(raw)
                    }.getOrNull()
                }
                .filter { mirror ->
                    mirror.deviceInstallId != localInstallId &&
                        mirror.household.trim().lowercase() == cleanLocalHome
                }
                .sortedByDescending { it.updatedAtEpochMs }
        }
    }

    override suspend fun listRemoteFiles(): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Could not access the selected folder.")
            root.listFiles().mapNotNull { it.name }.sorted()
        }
    }

    private fun readEnvelopeFile(file: DocumentFile): RemoteSnapshotEnvelope? {
        return runCatching {
            val raw = context.contentResolver.openInputStream(file.uri)?.bufferedReader()?.use { it.readText() }
                ?: return null
            json.decodeFromString<RemoteSnapshotEnvelope>(raw)
        }.getOrNull()
    }

    private fun writeAtomicFile(parent: DocumentFile, fileName: String, content: String) {
        val tempName = "$fileName.tmp"
        parent.findFile(tempName)?.delete()
        val tempFile = parent.createFile("application/json", tempName)
            ?: error("Could not create temporary file $tempName.")
        context.contentResolver.openOutputStream(tempFile.uri, "wt")?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Could not open output stream for $tempName.")

        parent.findFile(fileName)?.delete()
        val renamed = tempFile.renameTo(fileName)
        if (!renamed) {
            // Fallback write directly if provider rejects renameTo
            val target = parent.findFile(fileName)
                ?: parent.createFile("application/json", fileName)
                ?: error("Could not create $fileName.")
            context.contentResolver.openOutputStream(target.uri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            tempFile.delete()
        }
    }

    private fun pruneHistory(historyDir: DocumentFile, keepCount: Int) {
        val backups = historyDir.listFiles()
            .filter { it.isFile && it.name?.startsWith("backup-") == true && it.name?.endsWith(".json") == true }
            .sortedByDescending { it.name.orEmpty() }
        if (backups.size > keepCount) {
            backups.drop(keepCount).forEach { it.delete() }
        }
    }

    companion object {
        private const val PREF_SYNC_TREE_URI = "remote_sync_tree_uri"
        private const val PREF_SYNC_POLICY = "remote_sync_policy"
        private const val PREF_LAST_SYNC_EPOCH = "remote_sync_last_epoch"
        private const val PREF_DELETED_TOMBSTONES = "remote_sync_deleted_tombstones"
        private const val PREF_GUEST_LOCATIONS = "remote_sync_guest_locations"
        private const val PREF_SHOW_GUEST_SHELVES = "remote_sync_show_guest_shelves_on_home"

        private val guestJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun loadGuestLocations(context: Context): List<GuestLocation> {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_GUEST_LOCATIONS, null)?.takeIf { it.isNotBlank() } ?: return emptyList()
            return runCatching { guestJson.decodeFromString<List<GuestLocation>>(raw) }.getOrDefault(emptyList())
        }

        fun saveGuestLocations(context: Context, list: List<GuestLocation>) {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString(PREF_GUEST_LOCATIONS, guestJson.encodeToString(list)).apply()
        }

        fun upsertGuestLocation(context: Context, loc: GuestLocation): List<GuestLocation> {
            val current = loadGuestLocations(context).toMutableList()
            val idx = current.indexOfFirst { it.id == loc.id || it.treeUri == loc.treeUri }
            if (idx >= 0) current[idx] = loc else current.add(loc)
            saveGuestLocations(context, current)
            return current
        }

        fun removeGuestLocation(context: Context, id: String): List<GuestLocation> {
            val updated = loadGuestLocations(context).filterNot { it.id == id }
            saveGuestLocations(context, updated)
            return updated
        }

        fun loadShowGuestShelvesOnHome(context: Context): Boolean {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            return prefs.getBoolean(PREF_SHOW_GUEST_SHELVES, true)
        }

        fun saveShowGuestShelvesOnHome(context: Context, show: Boolean) {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            prefs.edit().putBoolean(PREF_SHOW_GUEST_SHELVES, show).apply()
        }

        fun loadDeletedTombstones(context: Context): Map<String, Long> {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            val raw = prefs.getStringSet(PREF_DELETED_TOMBSTONES, null) ?: return emptyMap()
            return raw.mapNotNull { entry ->
                val idx = entry.lastIndexOf(':')
                if (idx <= 0) return@mapNotNull null
                val id = entry.substring(0, idx)
                val ts = entry.substring(idx + 1).toLongOrNull() ?: return@mapNotNull null
                id to ts
            }.toMap()
        }

        fun recordDeletedTombstone(context: Context, id: String, epochMs: Long = System.currentTimeMillis()) {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            val updated = loadDeletedTombstones(context).toMutableMap()
            updated[id] = maxOf(updated[id] ?: 0L, epochMs)
            val encoded = updated.entries.map { "${it.key}:${it.value}" }.toSet()
            prefs.edit().putStringSet(PREF_DELETED_TOMBSTONES, encoded).apply()
        }

        fun clearDeletedTombstone(context: Context, id: String) {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            val updated = loadDeletedTombstones(context).toMutableMap()
            if (updated.remove(id) != null) {
                val encoded = updated.entries.map { "${it.key}:${it.value}" }.toSet()
                prefs.edit().putStringSet(PREF_DELETED_TOMBSTONES, encoded).apply()
            }
        }

        fun resolveFolderLabel(context: Context, uri: Uri): String {
            return runCatching {
                DocumentFile.fromTreeUri(context, uri)?.name?.takeIf { it.isNotBlank() } ?: "Selected Folder"
            }.getOrDefault("Selected Folder")
        }

        fun loadSavedTreeUri(context: Context): Uri? {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_SYNC_TREE_URI, null)?.takeIf { it.isNotBlank() } ?: return null
            return runCatching { Uri.parse(raw) }.getOrNull()
        }

        fun saveTreeUri(context: Context, uri: Uri?) {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            prefs.edit().apply {
                if (uri == null) remove(PREF_SYNC_TREE_URI) else putString(PREF_SYNC_TREE_URI, uri.toString())
            }.apply()
        }

        fun loadSyncPolicy(context: Context): SyncPolicy {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            val raw = prefs.getString(PREF_SYNC_POLICY, null) ?: return SyncPolicy.LOCAL_ONLY
            return runCatching { SyncPolicy.valueOf(raw) }.getOrDefault(SyncPolicy.LOCAL_ONLY)
        }

        fun saveSyncPolicy(context: Context, policy: SyncPolicy) {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString(PREF_SYNC_POLICY, policy.name).apply()
        }

        fun loadLastSyncEpoch(context: Context): Long {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            return prefs.getLong(PREF_LAST_SYNC_EPOCH, 0L)
        }

        fun saveLastSyncEpoch(context: Context, epochMs: Long) {
            val prefs = context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
            prefs.edit().putLong(PREF_LAST_SYNC_EPOCH, epochMs).apply()
        }

        fun buildLocalEnvelope(
            context: Context,
            store: LocalRecipeStore
        ): RemoteSnapshotEnvelope {
            val identityStore = PrefsInstallIdentityStore(context)
            val profile = identityStore.loadUserProfile()
            return RemoteSnapshotEnvelope(
                schemaVersion = 1,
                deviceInstallId = profile.installId,
                ownerProfile = profile,
                exportedAtEpochMs = System.currentTimeMillis(),
                recipes = store.loadRecipes(),
                meals = store.loadMeals(),
                deletedIds = loadDeletedTombstones(context),
                workspace = WorkspaceStateSnapshot(
                    smartShelves = store.loadSmartShelves(),
                    weeklyMealPlan = store.loadWeeklyMealPlan(),
                    mealReadyTimes = store.loadMealReadyTimes(),
                    ongoingGroceryItems = store.loadOngoingGroceryItems(),
                    checkedGroceryKeys = store.loadCheckedGroceryKeys(),
                    conversionOverrides = store.loadConversionRuleOverrides(),
                    densityOverrides = store.loadDensityOverrides(),
                    customSubstitutions = store.loadCustomSubstitutions(),
                    collectionCovers = store.loadCollectionCovers()
                )
            )
        }
    }
}
