package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val aiApiSetupTour = TourManifest(
    id = TourRegistry.AI_API_SETUP_TOUR_ID,
    version = 1,
    kind = TourKind.ONBOARDING,
    title = "Recipe Scanning & Privacy (API Key)",
    summary = "An honest, plain-English guide to why an optional AI key makes scanning work well, how your privacy is protected, and where to paste your key in.",
    category = "Import & Privacy",
    difficulty = "Basic",
    keywords = listOf("api", "api key", "key", "gemini", "google ai studio", "scan", "scanning", "ocr", "photo", "camera", "import", "add", "privacy", "local", "free tier", "paid", "bill", "paste", "cookbook"),
    steps = listOf(
        TourStep(
            id = "ai_open_rail",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Step 1: Open the side rail",
            body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "ai_tap_add",
            targetId = TourTargetId.RAIL_IMPORT_ICON,
            title = "Step 2: Where Add & Import lives",
            body = "Here is the plus (+) button on your side rail. Whenever you want to scan a recipe card, import a cookbook, or connect your AI key, this is where you start.",
            gesture = TourGesture.TAP
        ),
        TourStep(
            id = "ai_set_key_link",
            targetId = TourTargetId.IMPORT_SET_AI_KEY,
            title = "Step 3: Where to enter your AI key",
            body = "Right here in the top-right corner of Add to ouRecipes is Set AI Key. After this guide ends, this is the exact button you'll tap to paste your key in. Tap Next to read how scanning and privacy work.",
            gesture = TourGesture.TAP
        ),
        TourStep(
            id = "ai_why_needed",
            targetId = null,
            title = "An honest note about scanning",
            body = "Your phone has basic built-in text scanning, and it works okay on crisp, printed pages. On cursive handwriting, faded ink, stained recipe cards, or two-column cookbooks, however, it struggles badly. Connecting an optional AI Vision key is what turns photo scanning from a messy rough draft into something that reads family recipe cards cleanly.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ai_your_agreement",
            targetId = null,
            title = "Your key, your agreement",
            body = "An optional API key is a direct agreement between you and the AI provider you choose (such as Google Gemini). It is never billed through ouRecipes, never shared with us, and never routed through any server operated by ouRecipes. You're simply connecting your own copy of the app to an account you control.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ai_privacy_promise",
            targetId = null,
            title = "What happens to your family recipes?",
            body = "When you scan a photo with AI enabled, that image travels directly from your phone to your chosen provider—never to ouRecipes. The app does not keep a copy of the image, does not datamine your recipes, and never sells or brokers your information. The only thing stored is the finished recipe you review and approve, saved privately on your device.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ai_privacy_dial",
            targetId = null,
            title = "Privacy on your terms",
            body = "If you ever prefer that no images leave your phone—even to your own AI account—simply leave the API key blank. Manual entry, built-in text scanning, search, meal planning, and cooking mode all continue to work offline with no key required.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ai_how_to_get_key",
            targetId = TourTargetId.IMPORT_SET_AI_KEY,
            title = "How to grab your key (outside the app)",
            body = "Because this walkthrough can't spotlight your web browser, here are the 4 quick steps when you're ready:\n1. Open your browser and visit Google AI Studio (aistudio.google.com).\n2. Sign in with your own Google account.\n3. Tap 'Get API key' and create a new key.\n4. Tap 'Copy' so the key is on your clipboard.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ai_where_to_paste",
            targetId = TourTargetId.IMPORT_SET_AI_KEY,
            title = "Where to paste it back here",
            body = "Once the key is copied:\n1. Come back to ouRecipes.\n2. Pull open the side rail on the right edge.\n3. Tap the plus (+) Add button.\n4. Tap Set AI Key in the top-right corner and paste it in.\nIt stays stored privately on your device and is only used when you choose to scan a recipe with AI.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ai_google_controls",
            targetId = null,
            title = "What Google stores & how to control it",
            body = "Because your API key belongs to your own Google account, how your scans are handled depends on your Google AI Studio tier:\n• Free tier: Google may temporarily log prompts and use them to improve its models.\n• Paid billing tier: Prompts are not used to train Google's models.\n\nNote that API scans do not appear in a browsable history list you can click and delete later. Clearing the key in ouRecipes stops future scans immediately, and deleting it in Google AI Studio (aistudio.google.com) revokes access at the source.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "ai_done",
            targetId = TourTargetId.IMPORT_SET_AI_KEY,
            title = "You're in complete control",
            body = "Take your time—there's no rush and no requirement to add a key right away. Whenever you're ready, open the side rail, tap +, and hit Set AI Key.",
            gesture = TourGesture.OBSERVE
        )
    )
)
