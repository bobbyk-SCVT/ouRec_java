package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val plannerGroceriesTour = TourManifest(
    id = TourRegistry.PLANNER_GROCERIES_TOUR_ID,
    version = 1,
    kind = TourKind.ONBOARDING,
    title = "Meal Planner: Groceries & Running List",
    summary = "Filter shopping lists by day, mix in persistent Running List items, and share via Copy, QR, or Share.",
    category = "Meal Planning",
    difficulty = "Basic",
    keywords = listOf("groceries", "grocery", "shopping", "list", "cart", "running list", "store", "aisle", "copy", "qr", "qr code", "share", "days", "filter"),
    steps = listOf(
        TourStep(
            id = "pg_open_rail",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Step 1: Open the side rail",
            body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "pg_tap_cart",
            targetId = TourTargetId.RAIL_CART_ICON,
            title = "Step 2: Tap the Cart icon",
            body = "Tap the Shopping Cart icon to jump straight to your aisle-grouped Groceries & Running List.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "pg_tab",
            targetId = TourTargetId.PLANNER_TAB_GROCERIES,
            title = "The Groceries tab",
            body = "The count next to Groceries updates live as you add, remove, or scale meals on your plan.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "pg_scope",
            targetId = TourTargetId.PLANNER_TAB_GROCERIES,
            title = "Filter by specific days",
            body = "At the top of Groceries, tap day chips to shop for just tonight and tomorrow—or leave them unselected to see the full 7-day range.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "pg_running_list",
            targetId = TourTargetId.PLANNER_TAB_GROCERIES,
            title = "Your persistent Running List",
            body = "Need milk, coffee, or paper towels that aren't tied to a recipe? Add them to your Running List. Toggle it on to fold those items straight into your aisle checklist. (The side-rail Cart icon jumps straight here.)",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "pg_share",
            targetId = TourTargetId.PLANNER_TAB_GROCERIES,
            title = "Copy, QR Code, or Share",
            body = "Check items off as you shop, or use the action row to Copy plain text, generate a scannable QR code for a partner's phone, or Share via any app.",
            gesture = TourGesture.OBSERVE,
            dryRunToast = "Preview only: grocery list stayed local."
        ),
        TourStep(
            id = "pg_done",
            targetId = null,
            title = "Ready for the store",
            body = "Revisit this walkthrough anytime from Settings → Guided Tours.",
            gesture = TourGesture.OBSERVE
        )
    )
)
