/*
 * ARCH CONTRACT — ActiveSessionMirror
 * Role: Additive, Rule 3D-safe snapshot of an active cooking session for Household session handoff & live peer mirroring.
 * Owns: Serializable ActiveSessionMirror and SessionSyncMode (SOLO | SYNCED | LIVE_PEER) contracts.
 * Does NOT own: Network/SAF transport (SafFolderSyncProvider) or UI rendering (CookingScreen).
 * Depends on: kotlinx.serialization.Serializable
 * Invariant: Household-only (never written to guests/); never serialize keyboard focus, dropdowns, transient scroll deltas, or raw audio.
 */
package com.local.recipebook.data.schema

import kotlinx.serialization.Serializable

@Serializable
enum class SessionSyncMode {
    SOLO,
    SYNCED,
    LIVE_PEER
}

@Serializable
enum class SessionAlertRole(val label: String) {
    THIS_DEVICE("This device"),
    LEAD_ONLY("Lead device only"),
    ALL_DEVICES("All devices")
}

@Serializable
data class MirroredTimerSnapshot(
    val key: String,
    val label: String = "",
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val isRunning: Boolean = false,
    val isFinished: Boolean = false,
    val endTimeMillis: Long? = null,
    val ownerName: String = ""
)

@Serializable
data class ActiveSessionMirror(
    val deviceInstallId: String = "",
    val deviceLabel: String = "",
    val household: String = "",
    val authorName: String = "",
    val activeRecipeId: String? = null,
    val activeRecipeTitle: String = "",
    val isMeal: Boolean = false,
    val currentStepNumber: Int = 1,
    val completedStepIds: Set<String> = emptySet(),
    val claimedSteps: Map<String, String> = emptyMap(),
    val checkedBomIds: Set<String> = emptySet(),
    val targetServings: Int? = null,
    val unitSystem: String = "ORIGINAL",
    val activeTimers: List<MirroredTimerSnapshot> = emptyList(),
    val updatedAtEpochMs: Long = 0L
)
