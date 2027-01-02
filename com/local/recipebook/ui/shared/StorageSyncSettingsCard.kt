/*
 * ARCH CONTRACT — StorageSyncSettingsCard
 * Role: Collapsible Settings card for Kitchen Profile (attribution), Storage & Sync folder root (SAF),
 *       SyncPolicy selector, and manual Back Up / Restore actions.
 * Owns: UI state for picking a folder via OpenDocumentTree, saving profile name/household, and triggering push/pull.
 * Does NOT own: Low-level file I/O (SafFolderSyncProvider) or network Pro backends (future plugins).
 * Depends on: core.identity.PrefsInstallIdentityStore, core.source.SyncPolicy, data.storage.SafFolderSyncProvider
 * Invariant: Plain-language zero-jargon labels; Android SAF folder (Drive, Dropbox, Nextcloud, Syncthing, local) is the sole backup/sync UI.
 */
package com.local.recipebook.ui.shared

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.identity.PrefsInstallIdentityStore
import com.local.recipebook.domain.meal.BrigadeRole
import com.local.recipebook.core.source.SyncPolicy
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.tour.tourTarget
import com.local.recipebook.data.storage.ImportDuplicateMode
import com.local.recipebook.data.storage.LocalRecipeStore
import com.local.recipebook.data.storage.SafFolderSyncProvider
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StorageSyncSettingsCard(
    startExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localStore = remember(context) { LocalRecipeStore(context) }
    val identityStore = remember(context) { PrefsInstallIdentityStore(context) }

    var expanded by remember(startExpanded) { mutableStateOf(startExpanded) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var profile by remember { mutableStateOf(identityStore.loadUserProfile()) }
    var draftDisplayName by remember { mutableStateOf(profile.displayName) }
    var draftHousehold by remember { mutableStateOf(profile.effectiveHousehold) }

    var savedTreeUri by remember { mutableStateOf(SafFolderSyncProvider.loadSavedTreeUri(context)) }
    var syncPolicy by remember { mutableStateOf(SafFolderSyncProvider.loadSyncPolicy(context)) }
    var lastSyncEpoch by remember { mutableLongStateOf(SafFolderSyncProvider.loadLastSyncEpoch(context)) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            SafFolderSyncProvider.saveTreeUri(context, uri)
            savedTreeUri = uri
            if (syncPolicy == SyncPolicy.LOCAL_ONLY) {
                syncPolicy = SyncPolicy.MANUAL_PUSH_PULL
                SafFolderSyncProvider.saveSyncPolicy(context, syncPolicy)
            }
            statusMessage = "Folder linked: ${SafFolderSyncProvider.resolveFolderLabel(context, uri)}"
        }
    }

    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val sectionBorder = if (borderAlpha > 0f) {
        BorderStroke(
            OverlayChrome.InnerBorderWidth,
            if (expanded) tokens.accent else tokens.accent.copy(alpha = (borderAlpha * 0.65f).coerceIn(0f, 1f))
        )
    } else null

    Surface(
        shape = RoundedCornerShape(chrome.cornerRadiusDp.dp),
        color = tokens.surfaceElevated,
        border = sectionBorder,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .tourTarget(TourTargetId.SETTINGS_STORAGE_CARD)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Storage, backup & profile",
                        color = tokens.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = if (savedTreeUri != null) {
                            "Folder: ${SafFolderSyncProvider.resolveFolderLabel(context, savedTreeUri!!)}"
                        } else {
                            "Local only • Tap to link a backup folder"
                        },
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = tokens.textSecondary
                )
            }

            if (expanded) {
                WispyHairlineDivider()

                // --- Kitchen Profile (Local Attribution) ---
                Text(
                    text = "Kitchen profile (optional)",
                    color = tokens.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftDisplayName,
                        onValueChange = {
                            draftDisplayName = it
                            val next = profile.copy(displayName = it, household = draftHousehold)
                            profile = next
                            identityStore.saveUserProfile(next)
                        },
                        label = { Text("Name") },
                        placeholder = { Text("e.g. Bobby") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draftHousehold,
                        onValueChange = {
                            draftHousehold = it
                            val next = profile.copy(displayName = draftDisplayName, household = it)
                            profile = next
                            identityStore.saveUserProfile(next)
                        },
                        label = { Text("Household") },
                        placeholder = { Text("Smith Home") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OriginEmblemBadge(
                        houseSigilId = profile.houseSigilId,
                        userSigilId = profile.userSigilId,
                        size = 24.dp,
                        alpha = 0.85f
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Household sigil",
                            color = tokens.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(OriginSigilCatalog.all.size) { idx ->
                                val sigil = OriginSigilCatalog.all[idx]
                                val selected = profile.houseSigilId == sigil.id
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = profile.copy(houseSigilId = sigil.id)
                                        profile = next
                                        identityStore.saveUserProfile(next)
                                    },
                                    label = { Text(sigil.label, fontSize = 10.5.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = sigil.icon,
                                            contentDescription = sigil.label,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    }
                }
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Personal sigil (optional)",
                        color = tokens.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = profile.userSigilId.isNullOrBlank(),
                                onClick = {
                                    val next = profile.copy(userSigilId = null)
                                    profile = next
                                    identityStore.saveUserProfile(next)
                                },
                                label = { Text("None", fontSize = 10.5.sp) },
                                modifier = Modifier.height(28.dp)
                            )
                        }
                        items(OriginSigilCatalog.all.size) { idx ->
                            val sigil = OriginSigilCatalog.all[idx]
                            val selected = profile.userSigilId == sigil.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = profile.copy(userSigilId = sigil.id)
                                    profile = next
                                    identityStore.saveUserProfile(next)
                                },
                                label = { Text(sigil.label, fontSize = 10.5.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = sigil.icon,
                                        contentDescription = sigil.label,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.height(28.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Preferred kitchen role (multi-cook)",
                    color = tokens.textSecondary,
                    fontSize = 10.5.sp
                )
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = profile.preferredRole.isBlank(),
                            onClick = {
                                val next = profile.copy(preferredRole = "")
                                profile = next
                                identityStore.saveUserProfile(next)
                            },
                            label = { Text("Auto", fontSize = 10.5.sp) },
                            modifier = Modifier.height(28.dp)
                        )
                    }
                    items(BrigadeRole.presets.size) { idx ->
                        val role = BrigadeRole.presets[idx]
                        FilterChip(
                            selected = profile.preferredRole.equals(role, ignoreCase = true),
                            onClick = {
                                val next = profile.copy(preferredRole = role)
                                profile = next
                                identityStore.saveUserProfile(next)
                            },
                            label = { Text(role, fontSize = 10.5.sp) },
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }

                WispyHairlineDivider()

                // --- Backup / Sync Folder Picker ---
                Text(
                    text = "Backup & sync folder",
                    color = tokens.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Link a local, Drive, Dropbox, Nextcloud, or Syncthing folder.",
                    color = tokens.textSecondary,
                    fontSize = 11.sp
                )

                if (savedTreeUri == null) {
                    WispyPrimaryButton(
                        text = "Choose folder",
                        onClick = { folderPickerLauncher.launch(null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .tourTarget(TourTargetId.SETTINGS_BACKUP_FOLDER_BTN)
                    )
                } else {
                    // Slim linked folder row (demotes Change / Unlink so Back up now stays the clear primary action)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.surface,
                        border = BorderStroke(0.75.dp, tokens.border.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = SafFolderSyncProvider.resolveFolderLabel(context, savedTreeUri!!),
                                    color = tokens.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { folderPickerLauncher.launch(savedTreeUri) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(28.dp)
                                        .tourTarget(TourTargetId.SETTINGS_BACKUP_FOLDER_BTN)
                                ) {
                                    Text("Change", color = tokens.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                TextButton(
                                    onClick = {
                                        SafFolderSyncProvider.saveTreeUri(context, null)
                                        savedTreeUri = null
                                        syncPolicy = SyncPolicy.LOCAL_ONLY
                                        SafFolderSyncProvider.saveSyncPolicy(context, syncPolicy)
                                        statusMessage = "Folder unlinked. Your library stays safe on this device."
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Unlink", color = tokens.textSecondary, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }

                    Text(
                        text = "Deletes sync to same-household devices (history/ keeps backups).",
                        color = tokens.textSecondary,
                        fontSize = 10.5.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            SyncPolicy.LOCAL_ONLY to "Local",
                            SyncPolicy.MANUAL_PUSH_PULL to "Manual",
                            SyncPolicy.AUTO_SYNC to "Auto"
                        ).forEach { (policy, label) ->
                            FilterChip(
                                selected = syncPolicy == policy,
                                onClick = {
                                    syncPolicy = policy
                                    SafFolderSyncProvider.saveSyncPolicy(context, policy)
                                },
                                label = {
                                    Text(
                                        label,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WispyPrimaryButton(
                            text = if (isBusy) "Working..." else "Back up now",
                            onClick = {
                                if (!isBusy) {
                                    isBusy = true
                                    statusMessage = "Backing up library..."
                                    scope.launch {
                                        val provider = SafFolderSyncProvider(context, savedTreeUri!!, syncPolicy)
                                        val env = SafFolderSyncProvider.buildLocalEnvelope(context, localStore)
                                        provider.pushEnvelope(env)
                                            .onSuccess {
                                                val now = System.currentTimeMillis()
                                                SafFolderSyncProvider.saveLastSyncEpoch(context, now)
                                                lastSyncEpoch = now
                                                statusMessage = "Backup complete (${env.recipes.size} recipes, ${env.meals.size} meals)."
                                            }
                                            .onFailure { err ->
                                                statusMessage = err.message ?: "Backup failed."
                                            }
                                        isBusy = false
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).height(38.dp)
                        )
                        OutlinedButton(
                            onClick = {
                                if (!isBusy) {
                                    isBusy = true
                                    statusMessage = "Checking folder..."
                                    scope.launch {
                                        val provider = SafFolderSyncProvider(context, savedTreeUri!!, syncPolicy)
                                        provider.pullEnvelopes()
                                            .onSuccess { envelopes ->
                                                if (envelopes.isEmpty()) {
                                                    statusMessage = "No backup files found in this folder yet."
                                                } else {
                                                    val localHousehold = identityStore.loadUserProfile().effectiveHousehold.trim().lowercase()
                                                    val (memberEnvs, guestPeerEnvs) = envelopes.partition { env ->
                                                        val remoteHousehold = env.ownerProfile?.effectiveHousehold.orEmpty().trim().lowercase()
                                                        // Same household (or both blank) = full member; different household = mutual guest (isolated)
                                                        localHousehold == remoteHousehold
                                                    }

                                                    var totalRecipes = 0
                                                    var totalDeleted = 0
                                                    val localById = localStore.loadRecipes().associateBy { it.id }
                                                    val mergedTombstones = SafFolderSyncProvider.loadDeletedTombstones(context).toMutableMap()

                                                    // Only merge tombstones from devices in the SAME household
                                                    memberEnvs.forEach { env ->
                                                        env.deletedIds.forEach { (id, ts) ->
                                                            val prev = mergedTombstones[id] ?: 0L
                                                            if (ts > prev) {
                                                                mergedTombstones[id] = ts
                                                                SafFolderSyncProvider.recordDeletedTombstone(context, id, ts)
                                                            }
                                                        }
                                                    }
                                                    memberEnvs.forEach { env ->
                                                        val newerRecipes = env.recipes.filter { inc ->
                                                            val tombstoneTs = mergedTombstones[inc.id] ?: 0L
                                                            if (tombstoneTs > inc.updatedAtEpochMs) return@filter false
                                                            val existing = localById[inc.id]
                                                            existing == null || inc.updatedAtEpochMs >= existing.updatedAtEpochMs
                                                        }
                                                        if (newerRecipes.isNotEmpty()) {
                                                            val res = localStore.mergeRecipesWithRemap(newerRecipes, ImportDuplicateMode.UPDATE_EXISTING)
                                                            totalRecipes += res.affectedCount
                                                            if (env.meals.isNotEmpty()) {
                                                                localStore.mergeMeals(env.meals, res.idRemap, ImportDuplicateMode.UPDATE_EXISTING)
                                                            }
                                                        }
                                                    }
                                                    // Apply tombstones ONLY when same-household member envelopes were merged
                                                    if (memberEnvs.isNotEmpty()) {
                                                        val currentRecipes = localStore.loadRecipes()
                                                        currentRecipes.forEach { rec ->
                                                            val tombstoneTs = mergedTombstones[rec.id] ?: 0L
                                                            if (tombstoneTs > 0L && tombstoneTs >= rec.updatedAtEpochMs) {
                                                                localStore.deleteRecipe(rec.id)
                                                                totalDeleted++
                                                            }
                                                        }
                                                    }

                                                    val isolatedNote = if (guestPeerEnvs.isNotEmpty()) {
                                                        val peerNames = guestPeerEnvs
                                                            .mapNotNull { it.ownerProfile?.effectiveHousehold?.takeIf { h -> h.isNotBlank() } }
                                                            .distinct()
                                                            .joinToString(", ") { "[$it]" }
                                                            .ifBlank { "other home(s)" }
                                                        " Isolated ${guestPeerEnvs.size} file(s) from $peerNames (no cross-deletes)."
                                                    } else ""

                                                    // Auto-discover guest snapshots dropped into guests/ in the same shared folder
                                                    var discoveredGuests = 0
                                                    provider.pullGuestEnvelopesReadOnly().onSuccess { guestEnvs ->
                                                        val grouped = guestEnvs.groupBy { env ->
                                                            env.ownerProfile?.effectiveHousehold?.takeIf { it.isNotBlank() }
                                                                ?: env.ownerProfile?.displayName?.takeIf { it.isNotBlank() }
                                                                ?: env.deviceInstallId.ifBlank { "Guest" }
                                                        }
                                                        val now = System.currentTimeMillis()
                                                        grouped.forEach { (guestLabel, envs) ->
                                                            val safeKey = guestLabel.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "guest" }
                                                            val locId = "guest_auto_$safeKey"
                                                            val existingLoc = SafFolderSyncProvider.loadGuestLocations(context).firstOrNull { it.id == locId }
                                                            val sigilId = envs.firstOrNull()?.ownerProfile?.houseSigilId ?: existingLoc?.houseSigilId ?: "home"
                                                            val count = envs.sumOf { it.recipes.size }
                                                            val loc = com.local.recipebook.data.storage.GuestLocation(
                                                                id = locId,
                                                                label = guestLabel.trim(),
                                                                treeUri = savedTreeUri.toString(),
                                                                lastSyncEpochMs = now,
                                                                recipeCount = count,
                                                                isVisibleOnHome = existingLoc?.isVisibleOnHome ?: true,
                                                                houseSigilId = sigilId
                                                            )
                                                            SafFolderSyncProvider.upsertGuestLocation(context, loc)
                                                            localStore.upsertSmartShelf(
                                                                com.local.recipebook.data.storage.SmartShelf(
                                                                    id = "shelf_${loc.id}",
                                                                    title = "[${loc.label}]",
                                                                    guestLocationId = loc.id,
                                                                    isReadOnlyGuest = true
                                                                )
                                                            )
                                                            discoveredGuests++
                                                        }
                                                    }
                                                    val guestNote = if (discoveredGuests > 0) " Found $discoveredGuests guest shelf(s) in guests/." else ""

                                                    statusMessage = when {
                                                        totalDeleted > 0 -> "Merged $totalRecipes update(s) & removed $totalDeleted deleted item(s).$isolatedNote$guestNote"
                                                        else -> "Merged $totalRecipes recipe update(s) from ${memberEnvs.size} house file(s).$isolatedNote$guestNote"
                                                    }
                                                }
                                            }
                                            .onFailure { err ->
                                                statusMessage = err.message ?: "Could not read folder."
                                            }
                                        isBusy = false
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.85.dp, tokens.border),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Text("Merge from folder", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            color = tokens.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    var showInviteDialog by remember { mutableStateOf(false) }
                    var inviteRole by remember { mutableStateOf("Member") }
                    var inviteLink by remember { mutableStateOf("") }

                    OutlinedButton(
                        onClick = { showInviteDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.85.dp, tokens.border),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (draftHousehold.isNotBlank()) "Invite to [${draftHousehold.trim()}]" else "Invite housemate or guest",
                            color = tokens.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (showInviteDialog) {
                        val homeName = draftHousehold.trim().ifBlank { "My Home" }
                        val inviteSnippet = buildString {
                            appendLine("Join [$homeName] on ouRecipes ($inviteRole)")
                            appendLine("Household: $homeName")
                            appendLine("Role: $inviteRole")
                            if (inviteLink.isNotBlank()) {
                                appendLine("Shared folder link: ${inviteLink.trim()}")
                            }
                            appendLine()
                            appendLine("How to connect:")
                            if (inviteRole == "Member") {
                                appendLine("1. Open the folder link and add it to your Drive/cloud app.")
                                appendLine("2. In ouRecipes → Settings → Storage, backup & profile, set Household to exactly \"$homeName\".")
                                appendLine("3. Tap Choose folder and pick that shared folder.")
                            } else {
                                appendLine("1. Open the folder link and add it to your Drive/cloud app.")
                                appendLine("2. In ouRecipes → Settings → Storage, backup & profile → Guest locations, tap Add guest folder.")
                                appendLine("3. Your kitchen stays separate—deletes never cross between Homes and Guests.")
                            }
                        }.trim()

                        AlertDialog(
                            onDismissRequest = { showInviteDialog = false },
                            containerColor = tokens.surface,
                            title = { Text("Invite to [$homeName]", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "Share your exact Household name and optional folder link so there are zero typos—no Google sign-in or accounts needed.",
                                        color = tokens.textSecondary,
                                        fontSize = 12.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Member", "Guest").forEach { role ->
                                            FilterChip(
                                                selected = inviteRole == role,
                                                onClick = { inviteRole = role },
                                                label = { Text(role, fontSize = 12.sp) }
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = inviteLink,
                                        onValueChange = { inviteLink = it },
                                        label = { Text("Shared folder link (optional)") },
                                        placeholder = { Text("Paste Drive / Dropbox / NAS link") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            },
                            confirmButton = {
                                WispyPrimaryButton(
                                    text = "Share invite",
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Join [$homeName] on ouRecipes")
                                            putExtra(Intent.EXTRA_TEXT, inviteSnippet)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share invite"))
                                        showInviteDialog = false
                                    }
                                )
                            },
                            dismissButton = {
                                TextButton(onClick = { showInviteDialog = false }) {
                                    Text("Cancel", color = tokens.textSecondary)
                                }
                            }
                        )
                    }

                    if (lastSyncEpoch > 0L) {
                        val formatted = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(lastSyncEpoch))
                        Text(
                            text = "Last backup: $formatted",
                            color = tokens.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                WispyHairlineDivider()

                // --- Guest Locations (Read-Only Shelves with Independent Resync) ---
                var showGuestShelvesOnHome by remember {
                    mutableStateOf(SafFolderSyncProvider.loadShowGuestShelvesOnHome(context))
                }
                var guestLocations by remember { mutableStateOf(SafFolderSyncProvider.loadGuestLocations(context)) }
                val guestFolderLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            context.contentResolver.takePersistableUriPermission(uri, flags)
                        }
                        val label = SafFolderSyncProvider.resolveFolderLabel(context, uri)
                        val newLoc = com.local.recipebook.data.storage.GuestLocation(
                            id = "guest_${System.currentTimeMillis()}",
                            label = label,
                            treeUri = uri.toString(),
                            isVisibleOnHome = true
                        )
                        guestLocations = SafFolderSyncProvider.upsertGuestLocation(context, newLoc)
                        // Auto-create linked read-only Guest Shelf at top of Home (index 0)
                        localStore.upsertSmartShelf(
                            com.local.recipebook.data.storage.SmartShelf(
                                id = "shelf_${newLoc.id}",
                                title = "[$label]",
                                guestLocationId = newLoc.id,
                                isReadOnlyGuest = true
                            )
                        )
                        statusMessage = "Added Guest shelf: [$label]"
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guest locations (read-only shelves)",
                            color = tokens.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Show guest shelves on Home",
                            color = tokens.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = showGuestShelvesOnHome,
                        onCheckedChange = { checked ->
                            showGuestShelvesOnHome = checked
                            SafFolderSyncProvider.saveShowGuestShelvesOnHome(context, checked)
                        }
                    )
                }
                OutlinedButton(
                    onClick = { guestFolderLauncher.launch(null) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.85.dp, tokens.border),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .tourTarget(TourTargetId.SETTINGS_GUEST_LOCATIONS)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add guest folder", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }

                guestLocations.forEach { loc ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.surface,
                        border = BorderStroke(0.75.dp, tokens.border.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OriginEmblemBadge(
                                    houseSigilId = loc.houseSigilId,
                                    size = 18.dp,
                                    alpha = if (loc.isVisibleOnHome) 0.7f else 0.35f
                                )
                                Column {
                                    Text(
                                        text = "[${loc.label}]",
                                        color = if (loc.isVisibleOnHome) tokens.textPrimary else tokens.textSecondary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = if (loc.lastSyncEpochMs > 0L) {
                                        val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(loc.lastSyncEpochMs))
                                        "${loc.recipeCount} recipes • Synced $fmt"
                                    } else {
                                        "Not synced yet"
                                    }
                                    Text(sub, color = tokens.textSecondary, fontSize = 10.5.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val updated = loc.copy(isVisibleOnHome = !loc.isVisibleOnHome)
                                        guestLocations = SafFolderSyncProvider.upsertGuestLocation(context, updated)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = if (loc.isVisibleOnHome) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                        contentDescription = if (loc.isVisibleOnHome) "Hide shelf on Home" else "Show shelf on Home",
                                        tint = if (loc.isVisibleOnHome) tokens.accent else tokens.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                TextButton(
                                    enabled = !isBusy,
                                    onClick = {
                                        isBusy = true
                                        statusMessage = "Resyncing [${loc.label}]..."
                                        scope.launch {
                                            val uri = android.net.Uri.parse(loc.treeUri)
                                            val provider = SafFolderSyncProvider(context, uri)
                                            provider.pullHostEnvelopesReadOnly()
                                                .onSuccess { envs ->
                                                    val count = envs.sumOf { it.recipes.size }
                                                    val updated = loc.copy(
                                                        lastSyncEpochMs = System.currentTimeMillis(),
                                                        recipeCount = count
                                                    )
                                                    guestLocations = SafFolderSyncProvider.upsertGuestLocation(context, updated)
                                                    statusMessage = "Resynced [${loc.label}]: $count recipe(s) visible."
                                                }
                                                .onFailure { err ->
                                                    statusMessage = err.message ?: "Could not resync [${loc.label}]."
                                                }
                                            isBusy = false
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Resync", color = tokens.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = {
                                        guestLocations = SafFolderSyncProvider.removeGuestLocation(context, loc.id)
                                        localStore.deleteSmartShelf("shelf_${loc.id}")
                                        statusMessage = "Removed Guest shelf [${loc.label}]."
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, "Remove guest location", tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                if (savedTreeUri == null) {
                    statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            color = tokens.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

            }
        }
    }
}
