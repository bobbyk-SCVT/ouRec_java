package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val createCustomShelfTour = TourManifest(
    id = TourRegistry.CREATE_SHELF_TOUR_ID,
    version = 1,
    kind = TourKind.ONBOARDING,
    title = "Custom Shelves",
    summary = "Learn how to create a smart shelf with live rules, pins, and sorting.",
    category = "Organizing",
    difficulty = "Basic",
    keywords = listOf("shelf", "shelves", "smart shelf", "folder", "rules", "pin", "exclude", "sort", "favorites", "filter", "wall", "collection"),
    steps = listOf(
        TourStep(
            id = "shelf_welcome",
            targetId = null,
            title = "Let's build a shelf",
            body = "Instead of locking recipes into rigid folders, shelves act like live windows into your library. A single recipe can appear on as many shelves as it fits—without duplicating anything. Let's make one together.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "shelf_tap_add",
            targetId = TourTargetId.ADD_SHELF_BUTTON,
            title = "Start a new shelf",
            body = "Give this button a tap to open the shelf designer.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "shelf_enter_title",
            targetId = TourTargetId.SHELF_TITLE_INPUT,
            title = "Give it a name",
            body = "Let's call it Quick Weeknight so it's easy to spot when dinner rolls around.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "shelf_pinned",
            targetId = TourTargetId.SHELF_PINNED_SECTION,
            title = "Pin favorites directly",
            body = "Want specific collections, meals, or individual recipes to always stay on this shelf regardless of rules? Pin them right here.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "shelf_enter_rules",
            targetId = TourTargetId.SHELF_INCLUDE_INPUT,
            title = "Add a simple rule",
            body = "With #quick and \$chicken here, any recipe tagged quick or using chicken gathers itself automatically—now and for every recipe you add later.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "shelf_exclude",
            targetId = TourTargetId.SHELF_EXCLUDE_INPUT,
            title = "Hide what doesn't fit",
            body = "Filter items out with exclusions—like \$peanuts or %oven—so a shelf stays focused on what you can actually cook tonight.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "shelf_sort_favs",
            targetId = TourTargetId.SHELF_SORT_ORDER,
            title = "Sort & Favorites",
            body = "Pick how cards line up (Title, Top Rated, Fastest, or Newest) and toggle Favorites Only if you want just your proven hits.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "shelf_tap_save",
            targetId = TourTargetId.SHELF_SAVE_BUTTON,
            title = "Tuck it onto your wall",
            body = "Give Create Shelf a tap and your new shelf will settle right onto the bookshelf.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "shelf_celebrate",
            targetId = TourTargetId.NEW_SHELF_GEAR_BUTTON,
            title = "There it is!",
            body = "Quick Weeknight is live and filled with matching recipes. Tap this gear anytime to reopen the designer and tweak its rules.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "shelf_fade_out",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Anytime you want a refresher",
            body = "Open this side rail and tap the Settings gear, then expand Guided Tours whenever you'd like to replay this walkthrough.",
            gesture = TourGesture.OBSERVE
        )
    )
)
