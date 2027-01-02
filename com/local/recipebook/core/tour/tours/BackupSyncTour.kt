/*
 * ARCH CONTRACT — BackupSyncTour
 * Role: Early-order Guided Tour introducing Storage, Backup & Profile (SAF folder, Drive/Dropbox/local, household sharing).
 * Owns: Declarative TourManifest steps for backup safety and multi-device household sync.
 * Does NOT own: Tour rendering (GuidedTourOverlay) or actual SAF backup I/O (SafFolderSyncProvider).
 * Depends on: core.tour.TourManifest, core.tour.TourRegistry, core.tour.TourStep, core.modal.TourTargetId
 * Invariant: Placed second in TourRegistry.allManifests (right after soundBasicTour) so users protect their library early.
 */
package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val backupSyncTour = TourManifest(
    id = TourRegistry.BACKUP_SYNC_TOUR_ID,
    version = 8,
    kind = TourKind.ONBOARDING,
    title = "Backups & Household Sync",
    summary = "Protect your recipe book in Google Drive, Dropbox, or a folder on your phone—and share it with your household.",
    category = "Getting Started",
    difficulty = "Basic",
    keywords = listOf("backup", "sync", "drive", "google drive", "dropbox", "folder", "storage", "restore", "household", "share", "profile", "name", "home", "safe", "save"),
    steps = listOf(
        TourStep(
            id = "bk_intro",
            targetId = null,
            title = "Keep your recipes safe forever",
            body = "ouRecipes stores everything locally on your device first. Linking a backup folder lets you save automatic copies to Google Drive, Dropbox, Nextcloud, Syncthing, an SD card, or any folder on your phone.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "bk_open_rail",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Open the side rail",
            body = "Tap the chevron tab here to find Settings.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "bk_settings_icon",
            targetId = TourTargetId.RAIL_SETTINGS_ICON,
            title = "Open Settings",
            body = "Tap the Settings cog here to jump straight to Storage, backup & profile.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "bk_profile",
            targetId = TourTargetId.SETTINGS_STORAGE_CARD,
            title = "Optional kitchen profile",
            body = "Add your Name, an optional Household (like Smith Home), and pick your stacked Origin Emblem sigils so recipes show {Author}, [Home], and your quiet maker's mark—no account or password needed.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "bk_household",
            targetId = TourTargetId.SETTINGS_BACKUP_FOLDER_BTN,
            title = "Backup folder & Household sharing",
            body = "Link a folder here (Drive, Dropbox, Nextcloud, Syncthing, or local). Once linked, pick Local, Manual, or Auto, use Back up now / Merge from folder, and tap Invite to share your exact Household name. Active cooking sessions and the in-app meal plan also mirror safely across devices in the same Home—different homes stay isolated with zero cross-deletes.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "bk_guests",
            targetId = TourTargetId.SETTINGS_GUEST_LOCATIONS,
            title = "Guest locations (read-only shelves)",
            body = "Recipes default to Guest-visible so friends see them right away. When a guest drops their snapshot into your shared folder, tapping Merge from folder discovers them automatically as a read-only shelf—no extra folder linking needed. Flip Share with guests off in the editor (or via Multi-Select) to keep any recipe Home-only. Deletes never cross between Homes and Guests.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "bk_done",
            targetId = null,
            title = "Your library is protected",
            body = "Every backup also keeps rotating safety snapshots in a history/ subfolder so you can always recover from mistakes.",
            gesture = TourGesture.OBSERVE
        )
    )
)
