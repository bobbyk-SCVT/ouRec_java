package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val onboardingCore = TourManifest(
    id = TourRegistry.ONBOARDING_ID,
    version = 7,
    kind = TourKind.ONBOARDING,
    title = "Welcome to ouRecipes",
    summary = "An overview of smart shelves, multi-select bulk actions, the side rail, and private sharing.",
    category = "Getting Started",
    difficulty = "Basic",
    keywords = listOf("welcome", "intro", "overview", "onboarding", "start", "basics", "local", "privacy", "sharing", "export", "shelves", "rail", "layers", "multi select", "bulk", "voice"),
    steps = listOf(
        TourStep(
            id = "welcome_sandbox",
            targetId = null,
            title = "Welcome to your kitchen",
            body = "ouRecipes is a local-first recipe book built around your pace. Your recipes stay on your device, and you decide how much structure—from simple cards to full meal plans and macros—you want turned on. You can also say \"Next\", \"Back\", or \"Exit\" anytime if Hands-Free Mode is on.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_open",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Your floating side rail",
            body = "Tap the chevron tab here to open the rail. Inside, you'll find Layers, Settings, your Grocery Cart, and quick Import.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "rail_layers_peek",
            targetId = TourTargetId.RAIL_LAYERS_ICON,
            title = "Where Layers live",
            body = "This Layers icon is where you turn features like Nutrition, Meal Planning, Ratings, and Timers on or off anytime. We'll walk through how each layer transforms the app in a dedicated Layers tour—tap Next to close the rail and keep going.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "shelf_peek",
            targetId = null,
            title = "Smart shelves instead of folders",
            body = "Each row is a live shelf powered by simple rules—so matching recipes flow in automatically as your library grows. You can also pin favorites directly onto a shelf whenever you like. Go ahead and swipe left or right to peek through cards, or press and hold to select a few at once, then tap Next.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ob_bulk_bar",
            targetId = TourTargetId.BULK_BAR_CONTAINER,
            title = "Your Bulk Selection Bar",
            body = "Whenever you press and hold a card, this bar pops up so you don't have to edit recipes one by one. Think of it as your shortcut for tidying up after a big import or meal-prep weekend.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ob_bulk_organize",
            targetId = TourTargetId.BULK_BAR_ORGANIZE,
            title = "Organize with collections, tags & meals",
            body = "Go ahead and tap the label icon to try it out! Tags aren't just labels—they power your smart shelves and search (#tags, \$ingredients, %equipment, &collections, @meals). Add a tag like #weeknight or #glutenfree and matching shelves update automatically.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ob_bulk_favorite",
            targetId = TourTargetId.BULK_BAR_FAVORITE,
            title = "Mark your go-to favorites",
            body = "Tap the heart to toggle favorites! Favoriting is your way of telling ouRecipes, \"I make this often and love it.\" It lets you filter any shelf or meal-planner pick down to your tried-and-true dishes so your best recipes rise right to the top.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ob_bulk_share_guests",
            targetId = TourTargetId.BULK_BAR_SHARE_GUESTS,
            title = "Toggle Home-only / Guests",
            body = "Tap the lock/globe icon to switch selected items between Guest-visible and Home-only. Home-only recipes still back up safely to your household folder—they're just hidden from friends linked as Guests.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ob_bulk_rate",
            targetId = TourTargetId.BULK_BAR_RATE,
            title = "Rate selected (1–5 Stars)",
            body = "Tap the star to set a rating on this batch. Ratings help you remember how a dish actually turned out—great when you're comparing three chili recipes or sorting a shelf by Top Rated.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ob_bulk_export",
            targetId = TourTargetId.BULK_BAR_EXPORT,
            title = "Export selected",
            body = "Tap the share icon to open Export! You can send a quick QR code, build a printable cookbook PDF, or export a portable recipe bundle—and your private notes stay local unless you toggle them on.",
            gesture = TourGesture.OBSERVE,
            dryRunToast = "Preview only: export bundle stayed local."
        ),
        TourStep(
            id = "ob_bulk_delete",
            targetId = TourTargetId.BULK_BAR_DELETE,
            title = "Delete selected items",
            body = "Go ahead—tap the trash icon if you're brave! It removes duplicates or old experiments, and don't worry about accidental taps: ouRecipes will always ask you to confirm before anything is deleted.",
            gesture = TourGesture.OBSERVE,
            dryRunToast = "Preview only: nothing was deleted."
        ),
        TourStep(
            id = "ob_bulk_clear",
            targetId = TourTargetId.BULK_BAR_CLEAR,
            title = "Exit Multi-Select anytime",
            body = "Done tidying up? Tap the X (or press Android Back) to clear your selection and go right back to normal browsing—no changes are lost.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "export_wall",
            targetId = null,
            title = "Private, local-first sharing",
            body = "Whenever you share via QR code, printable PDF, or recipe bundle, your personal notes stay private unless you choose to include them, and your chosen brand skin comes along for the ride.",
            gesture = TourGesture.OBSERVE,
            dryRunToast = "Preview only: export bundle stayed local."
        )
    )
)
