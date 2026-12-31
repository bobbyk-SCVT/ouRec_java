package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val plannerPlanTour = TourManifest(
    id = TourRegistry.PLANNER_PLAN_TOUR_ID,
    version = 1,
    kind = TourKind.ONBOARDING,
    title = "Meal Planner: 7-Day Plan",
    summary = "Schedule dinners, adjust servings inline, check daily macros, and export days to your calendar.",
    category = "Meal Planning",
    difficulty = "Basic",
    keywords = listOf("meal plan", "planner", "7 day", "week", "schedule", "dinner", "servings", "scale", "macros", "nutrition", "calendar", "export", "notes", "peek"),
    steps = listOf(
        TourStep(
            id = "pp_open_rail",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Step 1: Open the side rail",
            body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "pp_tap_calendar",
            targetId = TourTargetId.RAIL_CALENDAR_ICON,
            title = "Step 2: Tap the Calendar icon",
            body = "Tap the Calendar icon right here to open your 7-Day Meal Planner.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "pp_date_strip",
            targetId = TourTargetId.PLANNER_DATE_STRIP,
            title = "Switch weeks anytime",
            body = "Use the calendar strip at the top to jump between this week and future weeks. It stays visible across all three tabs so you never lose your place.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "pp_tab",
            targetId = TourTargetId.PLANNER_TAB_PLAN,
            title = "The 7-Day Plan tab",
            body = "Each day shows its scheduled meals and recipes, plus a Day Nutrition Strip summarizing calories and macros when the Nutrition layer is enabled.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "pp_servings",
            targetId = TourTargetId.PLANNER_TAB_PLAN,
            title = "Adjust servings inline",
            body = "Inside any course row, tap the servings pill (like 6 srv) to flip it into an inline [- 6 +] stepper. Scaling here automatically updates that day's ingredient amounts in Groceries.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "pp_peek_notes",
            targetId = TourTargetId.PLANNER_TAB_PLAN,
            title = "Quick-peek & notes",
            body = "Tap a recipe title to peek at its procedure right inside the planner, use the open icon to launch full cooking mode, or read always-visible notes without leaving the schedule.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "pp_calendar_export",
            targetId = TourTargetId.PLANNER_TAB_PLAN,
            title = "Send a day to your calendar",
            body = "Each day includes a calendar export icon to add your ready-time and meal details straight to your device calendar—respecting your privacy toggles.",
            gesture = TourGesture.OBSERVE,
            dryRunToast = "Preview only: no calendar event was written."
        ),
        TourStep(
            id = "pp_done",
            targetId = null,
            title = "Plan at your pace",
            body = "Up next, try the Groceries or Surprise Me walkthroughs in Settings → Guided Tours whenever you're ready.",
            gesture = TourGesture.OBSERVE
        )
    )
)
