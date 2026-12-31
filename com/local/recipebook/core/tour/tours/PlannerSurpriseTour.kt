package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val plannerSurpriseTour = TourManifest(
    id = TourRegistry.PLANNER_SURPRISE_TOUR_ID,
    version = 1,
    kind = TourKind.ONBOARDING,
    title = "Meal Planner: Surprise Me",
    summary = "Break out of dinner ruts with weighted random picks filtered by time, favorites, and ratings.",
    category = "Meal Planning",
    difficulty = "Basic",
    keywords = listOf("surprise", "random", "pick", "decide", "dinner", "mood", "rating", "favorites", "time", "quick", "ideas", "meal plan", "planner"),
    steps = listOf(
        TourStep(
            id = "ps_open_rail",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Step 1: Open the side rail",
            body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "ps_tap_calendar",
            targetId = TourTargetId.RAIL_CALENDAR_ICON,
            title = "Step 2: Open the Meal Planner",
            body = "Tap the Calendar icon to open the planner, then we'll switch over to Surprise Me.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "ps_tap_surprise_tab",
            targetId = TourTargetId.PLANNER_TAB_SURPRISE,
            title = "Step 3: Switch to Surprise Me",
            body = "Tap the Surprise Me tab right here to open the weighted meal roulette.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "ps_filters",
            targetId = TourTargetId.PLANNER_TAB_SURPRISE,
            title = "Dial in your mood",
            body = "Filter spins by max cooking time, favorites, or star ratings so a Tuesday-night spin stays realistic for a busy evening.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ps_add_day",
            targetId = TourTargetId.PLANNER_TAB_SURPRISE,
            title = "Drop it right onto a day",
            body = "Like what came up? Tap to assign it directly to any day on your 7-Day Plan—and its ingredients immediately join your Grocery List.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ps_done",
            targetId = null,
            title = "Dinner decided",
            body = "You can replay any Meal Planner walkthrough from Settings → Guided Tours.",
            gesture = TourGesture.OBSERVE
        )
    )
)
