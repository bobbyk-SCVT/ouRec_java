/*
 * FILE MAP
 * - TourGesture: supported tutorial interactions (TAP, LONG_PRESS, SWIPE_LEFT/RIGHT/UP/DOWN, DRAG, OBSERVE)
 * - TourStep: declarative step definition with requiredAction, repeatCount, optional dryRunToast, and minAppVersion
 * - TourManifest: versioned bundle of steps (ONBOARDING vs WHATS_NEW)
 * - TourBrandingConfig: scrim opacity, spotlight padding/glow, card opacity, gesture hint visibility
 * - TourRegistry: central catalog — append new feature tours here per release
 */
package com.local.recipebook.core.tour

import com.local.recipebook.core.modal.TourTargetId
import kotlinx.serialization.Serializable

@Serializable
enum class TourKind {
    ONBOARDING,
    WHATS_NEW
}

@Serializable
enum class TourGesture(val label: String, val glyph: String) {
    OBSERVE("Watch", ""),
    TAP("Tap", ""),
    LONG_PRESS("Hold", ""),
    SWIPE_LEFT("Swipe left", ""),
    SWIPE_RIGHT("Swipe right", ""),
    SWIPE_UP("Swipe up", ""),
    SWIPE_DOWN("Swipe down", ""),
    DRAG("Drag", "")
}

@Serializable
data class TourBrandingConfig(
    val scrimOpacity: Float = 0.36f,
    val spotlightPaddingDp: Float = 12f,
    val spotlightCornerRadiusDp: Float = 20f,
    val spotlightAccentGlow: Boolean = true,
    val showGestureHintBadge: Boolean = true,
    val cardWatermarkEnabled: Boolean = true
)

@Serializable
data class TourStep(
    val id: String,
    val targetId: TourTargetId? = null,
    val requiredRouteOrModal: String? = null,
    val title: String,
    val body: String,
    val gesture: TourGesture = TourGesture.OBSERVE,
    val requiredRepetitions: Int = 1,
    val allowSkip: Boolean = true,
    val autoAdvanceOnGesture: Boolean = true,
    val dryRunToast: String? = null,
    val minAppVersion: Int = 1,
    val linkedTourId: String? = null,
    val linkedTourLabel: String? = null
)

@Serializable
data class TourManifest(
    val id: String,
    val version: Int,
    val kind: TourKind,
    val title: String,
    val summary: String,
    val category: String = "",
    val difficulty: String = "Basic",
    val keywords: List<String> = emptyList(),
    val steps: List<TourStep>
) {
    /**
     * Multi-token search across title, summary, category, difficulty, curated keywords,
     * and every step's title/body. Every whitespace-separated word must match somewhere.
     */
    fun matchesSearch(rawQuery: String): Boolean {
        val tokens = rawQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        val haystack = buildString {
            append(title).append(' ')
            append(summary).append(' ')
            append(category).append(' ')
            append(difficulty).append(' ')
            keywords.forEach { append(it).append(' ') }
            steps.forEach {
                append(it.title).append(' ')
                append(it.body).append(' ')
            }
        }.lowercase()
        return tokens.all { token -> haystack.contains(token) }
    }
}

object TourRegistry {
    const val BACKUP_SYNC_TOUR_ID = "backup_and_sync"
    const val HOUSEHOLD_COOKING_TOUR_ID = "household_multi_cook"
    const val ONBOARDING_ID = "onboarding_core"
    const val CREATE_SHELF_TOUR_ID = "create_custom_shelf"
    const val SIDE_RAIL_TOUR_ID = "side_rail_overview"
    const val SEARCH_TOKENS_TOUR_ID = "search_and_tokens"
    const val PLANNER_PLAN_TOUR_ID = "planner_7day_plan"
    const val PLANNER_GROCERIES_TOUR_ID = "planner_groceries"
    const val PLANNER_SURPRISE_TOUR_ID = "planner_surprise_me"
    const val SOUND_BASIC_TOUR_ID = "sound_alerts_basic"
    const val SPEAKERS_ADVANCED_TOUR_ID = "speakers_advanced"
    const val MULTI_SELECT_TOUR_ID = "multi_select_bulk_actions"
    const val AI_API_SETUP_TOUR_ID = "ai_api_setup"
    const val RETURN_TO_TOURS_HINT = "Revisit any walkthrough anytime from Settings → Guided Tours."

    val createCustomShelfTour: TourManifest get() = com.local.recipebook.core.tour.tours.createCustomShelfTour
    val sideRailTour: TourManifest get() = com.local.recipebook.core.tour.tours.sideRailTour
    val backupSyncTour: TourManifest get() = com.local.recipebook.core.tour.tours.backupSyncTour
    val householdCookingTour: TourManifest get() = com.local.recipebook.core.tour.tours.householdCookingTour
    val onboardingCore: TourManifest get() = com.local.recipebook.core.tour.tours.onboardingCore
    val searchAndTokensTour: TourManifest get() = com.local.recipebook.core.tour.tours.searchAndTokensTour
    val plannerPlanTour: TourManifest get() = com.local.recipebook.core.tour.tours.plannerPlanTour
    val plannerGroceriesTour: TourManifest get() = com.local.recipebook.core.tour.tours.plannerGroceriesTour
    val plannerSurpriseTour: TourManifest get() = com.local.recipebook.core.tour.tours.plannerSurpriseTour
    val soundBasicTour: TourManifest get() = com.local.recipebook.core.tour.tours.soundBasicTour
    val speakersAdvancedTour: TourManifest get() = com.local.recipebook.core.tour.tours.speakersAdvancedTour
    val multiSelectTour: TourManifest get() = com.local.recipebook.core.tour.tours.multiSelectTour
    val aiApiSetupTour: TourManifest get() = com.local.recipebook.core.tour.tours.aiApiSetupTour

    val allManifests: List<TourManifest> = listOf(
        soundBasicTour,
        backupSyncTour,
        householdCookingTour,
        onboardingCore,
        createCustomShelfTour,
        sideRailTour,
        searchAndTokensTour,
        plannerPlanTour,
        plannerGroceriesTour,
        plannerSurpriseTour,
        speakersAdvancedTour,
        multiSelectTour,
        aiApiSetupTour
    )

    /**
     * Common mini-tour footer appended to every walkthrough so users always see
     * exactly where the Settings gear icon lives on the side rail to revisit Guided Tours.
     */
    val commonClosingSteps: List<TourStep> = listOf(
        TourStep(
            id = "tour_footer_settings",
            targetId = TourTargetId.RAIL_SETTINGS_ICON,
            title = "Find Guided Tours anytime",
            body = "Whenever you want a refresher, open the side rail and tap this Settings gear, then expand Guided Tours.",
            gesture = TourGesture.OBSERVE
        )
    )

    fun withCommonFooter(manifest: TourManifest): TourManifest {
        if (manifest.steps.any { it.id == "tour_footer_settings" }) return manifest
        return manifest.copy(steps = manifest.steps + commonClosingSteps)
    }

    fun findById(id: String): TourManifest? =
        allManifests.firstOrNull { it.id == id }?.let(::withCommonFooter)
}
