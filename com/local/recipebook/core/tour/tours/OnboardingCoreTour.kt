package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val onboardingCore = TourManifest(
    id = TourRegistry.ONBOARDING_ID,
    version = 1,
    kind = TourKind.ONBOARDING,
    title = "Welcome to ouRecipes",
    summary = "An overview of smart shelves, workspace layers, the side rail, and private sharing.",
    category = "Getting Started",
    difficulty = "Basic",
    keywords = listOf("welcome", "intro", "overview", "onboarding", "start", "basics", "local", "privacy", "sharing", "export", "shelves", "rail"),
    steps = listOf(
        TourStep(
            id = "welcome_sandbox",
            targetId = null,
            title = "Welcome to your kitchen",
            body = "ouRecipes is a local-first recipe book built around your pace. Your recipes stay on your device, and you decide how much structure—from simple cards to full meal plans and macros—you want turned on.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_open",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Your floating side rail",
            body = "Tap the chevron tab here to open the rail. Inside, you'll find Layers (to toggle features like Nutrition, Meal Planning, and Timers on or off), Settings (themes, brand style, and Guided Tours), your Grocery Cart, and quick Import.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "shelf_peek",
            targetId = TourTargetId.COURSE_PEEK_HEADER,
            title = "Smart shelves instead of folders",
            body = "Each row is a live shelf powered by simple rules—so matching recipes flow in automatically as your library grows. You can also pin favorites directly onto a shelf whenever you like. Go ahead and swipe left or right to peek through cards, or press and hold to select a few at once.",
            gesture = TourGesture.SWIPE_LEFT,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "export_wall",
            targetId = TourTargetId.EXPORT_PROFILE_SHEET,
            title = "Private, local-first sharing",
            body = "When you export a recipe or cookbook PDF, your personal notes stay private unless you choose to include them, and your chosen brand skin comes along for the ride.",
            gesture = TourGesture.TAP,
            dryRunToast = "Preview only: export bundle stayed local."
        ),
        TourStep(
            id = "tour_done",
            targetId = null,
            title = "You're ready to cook",
            body = "Whenever you'd like to explore deeper—including the dedicated Side Rail and Custom Shelves walkthroughs—open the rail, tap Settings, and expand Guided Tours.",
            gesture = TourGesture.OBSERVE
        )
    )
)
