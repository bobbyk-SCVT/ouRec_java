package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val searchAndTokensTour = TourManifest(
    id = TourRegistry.SEARCH_TOKENS_TOUR_ID,
    version = 2,
    kind = TourKind.ONBOARDING,
    title = "Search & Rule Tokens",
    summary = "Learn the prefix shortcuts (#, $, %, &, @) that power both search and smart shelves.",
    steps = listOf(
        TourStep(
            id = "tok_intro",
            targetId = null,
            title = "One language everywhere",
            body = "Typing matches everything by default (All). Tap the left dropdown to lock a single type for one entry—picking a hint, committing, or clearing automatically resets it back to All.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "tok_open_search",
            targetId = TourTargetId.SEARCH_ICON_BUTTON,
            title = "Open the search bar",
            body = "Tap the magnifying glass right here to open live library search.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "tok_hash",
            targetId = TourTargetId.SEARCH_INPUT_FIELD,
            title = "# Tags",
            body = "Start with # to filter by tag—like #quick or #weeknight. Try typing #quick right in the bar to watch matching recipes appear live.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "tok_dollar",
            targetId = TourTargetId.SEARCH_INPUT_FIELD,
            title = "$ Ingredients",
            body = "Use $ to search by what's in your fridge or pantry—like \$chicken. Combine it with a tag (#quick, \$chicken) to narrow results fast.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "tok_percent",
            targetId = TourTargetId.SEARCH_INPUT_FIELD,
            title = "% Equipment",
            body = "Use % for cookware or appliances—like %skillet or %oven. It's especially handy in a shelf's Hide (Exclude) field on hot days.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "tok_amp_at",
            targetId = TourTargetId.SEARCH_INPUT_FIELD,
            title = "& Collections & @ Meals",
            body = "Use & to pull in an entire collection or cookbook, and @ to match recipes grouped inside a multi-course meal.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "tok_done",
            targetId = null,
            title = "You're fluent in tokens",
            body = "Every shortcut you just tried works the same way inside Custom Shelves. Revisit this guide anytime from Settings → Guided Tours.",
            gesture = TourGesture.OBSERVE
        )
    )
)
