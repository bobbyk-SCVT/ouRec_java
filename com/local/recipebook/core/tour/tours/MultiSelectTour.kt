package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val multiSelectTour = TourManifest(
    id = TourRegistry.MULTI_SELECT_TOUR_ID,
    version = 3,
    kind = TourKind.ONBOARDING,
    title = "Multi-Select & Bulk Editing",
    summary = "Select multiple recipes at once to move them into collections, update tags, favorite, rate, export, or delete in bulk.",
    category = "Organizing",
    difficulty = "Basic",
    keywords = listOf("multi select", "multi-select", "bulk", "batch", "edit", "delete", "favorite", "rate", "stars", "move", "organize", "collections", "tags", "meals", "long press", "export", "share"),
    steps = listOf(
        TourStep(
            id = "ms_intro",
            targetId = null,
            title = "Select multiple recipes at once",
            body = "From the home screen, press and hold any recipe card on a shelf (or in List view) to enter Multi-Select mode. While active, tap additional cards to add or remove them from your selection, then tap Next.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_bar",
            targetId = TourTargetId.BULK_BAR_CONTAINER,
            title = "Your Bulk Selection Bar",
            body = "Whenever you select one or more recipes or meals, this bar appears at the bottom so you can make changes in a batch instead of opening each card individually.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_organize",
            targetId = TourTargetId.BULK_BAR_ORGANIZE,
            title = "Organize collections, tags & meals",
            body = "Tags do the heavy lifting here: add a tag like #weeknight or #holiday and every matching smart shelf updates on its own. You can also assign selected items to Collections or multi-course Meals in one place.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_favorite",
            targetId = TourTargetId.BULK_BAR_FAVORITE,
            title = "Mark your go-to favorites",
            body = "Favoriting flags the dishes you truly love and cook on repeat—making it easy to filter any shelf or meal-planner suggestion down to your tried-and-true hits.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_share_guests",
            targetId = TourTargetId.BULK_BAR_SHARE_GUESTS,
            title = "Switch Home-only / Guests",
            body = "Recipes default to Guest-visible so friends see them right away. Tap this lock/globe icon to keep the selected batch Home-only (or open them back up to Guests) in one tap.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_rate",
            targetId = TourTargetId.BULK_BAR_RATE,
            title = "Bulk Rate (1–5 Stars)",
            body = "Ratings help you remember what was a keeper and what needed tweaking, and let you sort shelves by Top Rated. Tap here to apply a rating across your whole selection at once.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_export",
            targetId = TourTargetId.BULK_BAR_EXPORT,
            title = "Export selected",
            body = "Ready to share a few favorites with family or build a PDF cookbook? Tap here to jump right into Export—your personal notes stay private unless you opt to include them.",
            gesture = TourGesture.OBSERVE,
            dryRunToast = "Preview only: export bundle stayed local."
        ),
        TourStep(
            id = "ms_delete",
            targetId = TourTargetId.BULK_BAR_DELETE,
            title = "Delete selected items",
            body = "Great for cleaning up duplicates or old tests. Don't worry about mis-taps—ouRecipes always asks you to confirm before removing anything from your library.",
            gesture = TourGesture.OBSERVE,
            dryRunToast = "Preview only: nothing was deleted."
        ),
        TourStep(
            id = "ms_clear",
            targetId = TourTargetId.BULK_BAR_CLEAR,
            title = "Exit Multi-Select anytime",
            body = "Tap the X icon on the left (or press Android Back) to clear your selection and return to normal browsing without losing any edits you've already saved.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_done",
            targetId = null,
            title = "Bulk organizing mastered",
            body = "That's everything in Multi-Select mode. Pair it with Custom Shelves and Search Tokens to keep even large libraries effortless.",
            gesture = TourGesture.OBSERVE
        )
    )
)
