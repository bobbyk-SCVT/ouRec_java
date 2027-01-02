/*
 * ARCH CONTRACT — HouseholdCookingTour
 * Role: Dedicated Guided Tour for household cooking, brigade roles, live claims, alert routing, and shared meal planning.
 * Owns: Declarative TourManifest covering Step 32–33 household multi-cook features end to end.
 * Does NOT own: Tour rendering (GuidedTourOverlay) or session sync (LocalSessionServer / SafFolderSyncProvider).
 * Depends on: core.tour.TourManifest, core.tour.TourRegistry, core.tour.TourStep, core.modal.TourTargetId
 * Invariant: Runs safely inside TempSandboxLibrarySource (SANDBOX_NO_EGRESS); keep copy plain-English and jargon-free.
 */
package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val householdCookingTour = TourManifest(
    id = TourRegistry.HOUSEHOLD_COOKING_TOUR_ID,
    version = 1,
    kind = TourKind.ONBOARDING,
    title = "Household & Multi-Cook",
    summary = "Cook together with brigade roles, live task claims, shared kitchen timers, and effort-aware meal planning.",
    category = "Household",
    difficulty = "Basic",
    keywords = listOf("family", "household", "multi-cook", "brigade", "chef", "sous", "prep", "claim", "my lane", "timers", "alert routing", "mirror", "calendar", "oven"),
    steps = listOf(
        TourStep(
            id = "hh_intro",
            targetId = null,
            title = "Cook together without stepping on toes",
            body = "When your household shares a backup folder or Wi-Fi network, ouRecipes keeps everyone's steps, timers, and meal plan in sync—no accounts or cloud sign-in required.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "hh_profile_role",
            targetId = TourTargetId.SETTINGS_STORAGE_CARD,
            title = "Pick your role & Origin Emblem",
            body = "In Settings → Storage, backup & profile, set your Name, Household, stacked Origin Emblem sigils, and Preferred kitchen role (Chef, Sous, Prep, Baker, Grill, or Drinks).",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "hh_alert_routing",
            targetId = TourTargetId.RAIL_SOUND_ICON,
            title = "Alert routing & household timers",
            body = "Open Voice & Sound to choose where timers ring—This device, Lead device only, or All devices. Household timers from other phones stay dimmed and quiet until you follow or claim them.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "hh_effort_plan",
            targetId = TourTargetId.RAIL_CALENDAR_ICON,
            title = "Plan for 1 cook, 2 cooks, or All hands",
            body = "In the Meal Planner, expand any meal to pick 1 cook, 2 cooks, or All hands. Exporting a day to your phone calendar stays strictly one-way and updates the same event instead of making duplicates.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "hh_brigade_lanes",
            targetId = null,
            title = "Full Timeline, My Lane & Oven Alerts",
            body = "While cooking a meal, switch between Solo, 2 Cooks, and 3+ Cooks live. Use Full Timeline on the counter tablet or My Lane on a companion phone, and watch for oven temperature conflict warnings.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "hh_claims_handoff",
            targetId = null,
            title = "Claim tasks with \"I've got this\"",
            body = "Tap \"I've got this\" on any multi-cook step so housemates see who owns it live. When you mark a claimed step done, everyone sees a quiet \"Ready — Name\" handoff note.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "hh_done",
            targetId = null,
            title = "Your kitchen brigade is ready",
            body = "Solo cooks never see extra clutter—roles, claims, and lane filters only wake up when you cook together. Revisit this tour anytime from Settings → Guided Tours.",
            gesture = TourGesture.OBSERVE
        )
    )
)
