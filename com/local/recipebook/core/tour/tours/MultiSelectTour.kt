package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val multiSelectTour = TourManifest(
    id = TourRegistry.MULTI_SELECT_TOUR_ID,
    version = 1,
    kind = TourKind.ONBOARDING,
    title = "Multi-Select & Bulk Editing",
    summary = "Select multiple recipes at once to move them into collections, update tags, add to meals, favorite, rate, or delete in bulk.",
    category = "Organizing",
    difficulty = "Basic",
    keywords = listOf("multi select", "multi-select", "bulk", "batch", "edit", "delete", "favorite", "rate", "stars", "move", "organize", "collections", "tags", "meals", "long press"),
    steps = listOf(
        TourStep(
            id = "ms_intro",
            targetId = TourTargetId.COURSE_PEEK_HEADER,
            title = "Select multiple recipes at once",
            body = "From the home screen, press and hold any recipe card on a shelf (or in List view) to enter Multi-Select mode. While active, tap additional cards to add or remove them from your selection.",
            gesture = TourGesture.LONG_PRESS,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "ms_bar",
            targetId = TourTargetId.BULK_BAR_CONTAINER,
            title = "Your Bulk Selection Bar",
            body = "As soon as one or more recipes or meals are selected, this floating bar appears at the bottom showing your selected count and every bulk action you can run.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_organize",
            targetId = TourTargetId.BULK_BAR_ORGANIZE,
            title = "Organize collections, tags & meals",
            body = "Tap the label icon to add or remove the selected items from Collections (cookbooks), #tags, or multi-course Meals—all in one place. Because smart shelves update automatically from rules, changing tags here refreshes matching shelves immediately.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_favorite",
            targetId = TourTargetId.BULK_BAR_FAVORITE,
            title = "Bulk Favorite",
            body = "Tap the heart icon to mark or unmark all selected items as favorites in a single tap. (Shown whenever the Ratings & Favorites layer is enabled.)",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_rate",
            targetId = TourTargetId.BULK_BAR_RATE,
            title = "Bulk Rate (1–5 Stars)",
            body = "Tap the star icon to apply the same star rating across every selected recipe at once—handy after a dinner party or meal-prep weekend.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ms_delete",
            targetId = TourTargetId.BULK_BAR_DELETE,
            title = "Delete selected items",
            body = "Tap the trash icon to remove selected items from your library. ouRecipes will always ask you to confirm before deleting anything.",
            gesture = TourGesture.OBSERVE,
            dryRunToast = "Preview only: nothing was deleted."
        ),
        TourStep(
            id = "ms_clear",
            targetId = TourTargetId.BULK_BAR_CLEAR,
            title = "Exit Multi-Select anytime",
            body = "Tap the X icon on the left of the bar (or press Android Back) to clear your selection and return to normal browsing.",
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
