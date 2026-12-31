# `ouRecipes` Architecture Ledger (Source of Truth)

> ## AI SESSION BOOTSTRAP (Read First)
> Whenever this repository zip is shared with a short prompt (e.g., *"pick up where we left off"* or *"let's work on X following the directives"*), follow this loop automatically:
> 1. **Load context:** Read Section 2 (Cornerstone Registry), Section 3 (Hard Invariants + Design & Function Constitution), and Section 4 (Rollout Status / Next Step) before planning or editing.
> 2. **Verify in zip:** Confirm exact file paths, `package` declarations, and function signatures in the zip before writing code.
> 3. **Maintain contracts:** Preserve and update the `ARCH CONTRACT` header on every cornerstone file you create or modify.
> 4. **Update this ledger:** Check off completed items, add any new cornerstone modules/invariants, and note the next logical step in Section 4.
> 5. **Evolve directives via negotiation:** Treat this ledger as a living contract. When a design goal, workflow, or technical constraint shifts, discuss the proposed change openly with the user, confirm it, and update Section 3/4 accordingly. Never silently break or bypass a rule.
> 6. **Close the loop:** Every patch zip must deliver whole-file replacements plus updated `app/src/main/java/ARCHITECTURE_LEDGER.md`, `release_notes.md` (for `newRelease.ps1` / `version.json` / `CHANGELOG.md`), and `commit_message.txt` (for `debugCommit.ps1`).

---

## 1. Standard `ARCH CONTRACT` Header Template
Every cornerstone `.kt` file begins with this structured block:

```kotlin
/*
 * ARCH CONTRACT — <ComponentName>
 * Role: <1-sentence responsibility>
 * Owns: <exact state, logic, or UI owned>
 * Does NOT own: <boundaries / things it must not absorb or duplicate>
 * Depends on: <exact package.Class dependencies>
 * Invariant: <hard rule that must never be broken>
 */
```

---

## 2. Cornerstone Registry

| Module / File | Package | Role / Owns | Must NOT Duplicate / Notes |
| :--- | :--- | :--- | :--- |
| `AppIntentRouter.kt` | `com.local.recipebook` | Parses `ACTION_SEND`, `ACTION_SEND_MULTIPLE`, `ACTION_PROCESS_TEXT`, `ACTION_VIEW` | Explicit `.ourecipes`/JSON/voice grocery commands bypass triage. |
| `MainActivity.kt` | `com.local.recipebook` | Entry activity, `onNewIntent` warm-start handling, routes ambiguous intents to `appState.pendingSharedIntake` | Must not wipe active editor state on incoming share. |
| `RecipeBookAppState.kt` | `com.local.recipebook` | Central state owner (`recipes`, `meals`, `weeklyMealPlan`, `ongoingGroceryItems`, `pendingSharedIntake`) | Source of truth for mutations; sandbox tour swaps `activeSource` to `TempSandboxLibrarySource`. |
| `core/intake/SharedIntakeModels.kt` | `com.local.recipebook.core.intake` | Data models (`IntakeBucket`, `SharedIntakePayload`, `IntakeClassification`, `ParsedGroceryCandidate`) | Zero Android UI dependencies. |
| `core/intake/SharedIntakeClassifier.kt` | `com.local.recipebook.core.intake` | Fast, offline, zero-AI heuristic routing into 4 buckets + grocery candidate extraction | Uses `com.local.recipebook.domain.grocery.GroceryAisleClassifier` (NOT `data.schema`). |
| `core/intake/IntakeUriCopier.kt` | `com.local.recipebook.core.intake` | Copies temporary `content://` URIs into internal `filesDir` immediately at intake | Never store raw external `content://` URIs for queued scans or cover photos. |
| `domain/grocery/GroceryAisleClassifier.kt` | `com.local.recipebook.domain.grocery` | Aisle classification & sorting (`GroceryAisle.displayName`) | File lives in `data/schema/` on disk, package is `domain.grocery`. |
| `domain/ingest/BookScanQueueRunner.kt` | `com.local.recipebook.domain.ingest` | Processes queued multi-page book scans sequentially | Must use locally copied `filesDir` paths only. |
| `domain/ingest/DocumentBookImporter.kt` | `com.local.recipebook.domain.ingest` | Imports multi-page documents/PDFs into staging | Routes through `RecipeIntakePipeline` / staging dialogs. |
| `domain/ingest/GeminiVisionImporter.kt` | `com.local.recipebook.domain.ingest` | Opt-in Gemini Vision extraction for scans/photos | Runs ONLY after explicit user confirmation; never silently. |
| `domain/ingest/IngredientLineParser.kt` | `com.local.recipebook.domain.ingest` | Pure-text parsing of quantity, unit, name, prep notes | Reuse everywhere; never duplicate regexes in UI. |
| `domain/ingest/OcrRecipeImporter.kt` | `com.local.recipebook.domain.ingest` | Offline on-device OCR extraction | Prefer local extraction before offering Gemini Vision. |
| `domain/ingest/RecipeIntakePipeline.kt` | `com.local.recipebook.domain.ingest` | Coordinates parsing/staging into `Recipe` models | Single intake pipeline for text/OCR/web sources. |
| `domain/ingest/RecipeTextParser.kt` | `com.local.recipebook.domain.ingest` | Parses raw pasted/shared text into structured recipes | Local-first; zero network dependency. |
| `domain/ingest/WebRecipeImporter.kt` | `com.local.recipebook.domain.ingest` | Fetches and extracts JSON-LD/HTML recipes from URLs | Sanitizes output before passing to editor/store. |
| `domain/devices/CastOptionsProvider.kt` | `com.local.recipebook.domain.devices` | Google Cast options configuration | Stateless provider wired from manifest. |
| `domain/devices/KitchenDeviceHub.kt` | `com.local.recipebook.domain.devices` | Unified kitchen timer, speaker, Cast & smart device hub | Single owner of active timers (`ActiveKitchenTimer`). |
| `domain/devices/LocalChimeServer.kt` | `com.local.recipebook.domain.devices` | Local HTTP server serving chime audio to Cast devices | LAN-only, local assets only. |
| `domain/devices/TimerAlarmReceiver.kt` | `com.local.recipebook.domain.devices` | Broadcast receiver for exact background timer alarms | Delegates UI/state updates cleanly back to hub. |
| `ui/AppNavigation.kt` | `com.local.recipebook.ui` | Top-level router, `overlayReturnStack`, `GlobalPulloutActionTab`, hosts `SharedIntakeSheet` | Keeps all wispy overlays mutually exclusive. |
| `ui/shared/SharedIntakeSheet.kt` | `com.local.recipebook.ui.shared` | 4-bucket wispy triage dialog (`Grocery`, `Recipes`, `Planning`, `Brain Data`) | Uses `BrandedOverlayFrame`; delegates all writes to callbacks in `AppNavigation.kt`. |
| `ui/cooking/CookingScreen.kt` | `com.local.recipebook.ui.cooking` | Single-recipe active cooking mode | Uses `BomHeader`, `StepCards`, `CookingUtilityDrawer`. |
| `ui/cooking/MealCookingScreen.kt` | `com.local.recipebook.ui.cooking` | Multi-course orchestrated meal cooking timeline | Uses `MealTimelineBuilder` and `KitchenDeviceHub`. |
| `ui/cooking/CookingUtilityDrawer.kt` | `com.local.recipebook.ui.cooking` | Slide-out kitchen tools drawer (timers, conversions, subs, notes) | Reuses `domain/math` and `domain/subs` engines. |
| `ui/editor/RecipeEditorScreen.kt` | `com.local.recipebook.ui.editor` | Full in-app recipe editor | Delegates sections to `RecipeEditorSections` and `RecipePhotoSection`. |
| `ui/editor/MealEditorScreen.kt` | `com.local.recipebook.ui.editor` | Multi-course meal composer & timeline editor | Writes through `RecipeBookAppState`. |
| `ui/library/BooksScreen.kt` | `com.local.recipebook.ui.library` | Library host screen (shelf/list toggle, filter bar, modal host) | Delegates rendering to `BooksShelfView` / `BooksListView`. |
| `ui/library/BooksShelfView.kt` | `com.local.recipebook.ui.library` | Unified `SmartShelf` cover-flow carousels (`ITEMS` & `COLLECTIONS`) | Implements Whisper→Wake `textBoost`, boosted fling, edge fades. |
| `ui/library/ShelfConfigDialog.kt` | `com.local.recipebook.ui.library` | Create/edit/delete `SmartShelf` with `ShelfDisplayMode` toggle | Uses `LocalThemeTokens.current`; plain-language labels. |
| `ui/tour/GuidedTourOverlay.kt` | `com.local.recipebook.ui.tour` | Interactive guided walkthrough overlay | Runs isolated in sandbox (`TempSandboxLibrarySource`). |
| `ui/tour/TourAnchorRegistry.kt` | `com.local.recipebook.ui.tour` | Tracks live screen bounds for tour spotlight anchors | Zero persistent storage; cleared when tour exits. |

---

## 3. Hard Invariants & Design Constitution (Never Break Without Negotiation)

### 3A. Core Architectural & Privacy Invariants
1. **Explicit formats bypass triage:** `.ourecipes` bundles, valid JSON recipe packs, and voice grocery commands go straight to their existing handlers.
2. **Copy `content://` URIs immediately:** Always run `IntakeUriCopier.copyToInternalCache(...)` before saving a shared image path or queuing it.
3. **Local-First & Private to the User:** All user data (`recipes_library.json`, `meals_library.json`, `brand_skin.json`, copied media in `filesDir`) stays locally on the device. Zero silent cloud sync, zero forced accounts.
4. **Heavy AI is opt-in:** Initial classification/OCR is 100% local. Gemini Vision runs only after explicit user confirmation.
5. **Effortless In & Out (Low-Friction I/O):** Anything worth saving must be easy to get **into** the app (share sheet, URL, camera/OCR, `.ourecipes`/JSON) and easy to get **out** (share, export PDF/QR/JSON) via self-contained in-app workflows.
6. **Modular & Reuse-First:** Extend and reuse existing staples (`BrandedOverlayFrame`, `BrandedPosterCard`, `MealPosterCard`, `CategoryPosterCard`, `SmartShelf`, `LibraryFilterEngine`) instead of building one-off duplicates.
7. **Zero System Barriers:** Everything on the home screen is a user-owned, configurable `SmartShelf` (`ShelfDisplayMode.ITEMS` or `COLLECTIONS`) with uniform reorder/configure/delete controls and backward-compatible JSON defaults.
8. **Release notes live on the filesystem:** Every sectional patch zip updates `release_notes.md` (consumed by `newRelease.ps1`) and `commit_message.txt` (consumed by `debugCommit.ps1`).
9. **Directives live inside `app/src/main/java/`:** Keep `AI_BOOTSTRAP.md` and `ARCHITECTURE_LEDGER.md` inside `app/src/main/java/` so `git subtree push --prefix=app/src/main/java java-public main` always mirrors them to GitHub.
10. **Living Directives (Negotiate Before Changing):** These rules evolve with the app. When a goal or constraint changes, discuss and confirm the update with the user, then record it here—never silently drift from the ledger.

### 3B. UI & Design Intent Staples
1. **Cover-Flow Carousel (Signature Display Rack):**
   - Open/transparent shelf container with soft vertical fade (`verticalShelfFade`) and horizontal edge fades (`horizontalEdgeFade`).
   - Posters sit stacked and **crowned at the center** (`1.08f` focus scale, flat, highest `zIndex`), **keystoning/tilting inward** (`rotationY`) as they fan toward the periphery, arcing downward and receding behind the center card.
   - Boosted fling physics (1:1 for slow drags, up to `2.2x` throw on fast flicks).
2. **Whisper at Rest → Wake on Touch:**
   - Poster cards dim text at rest so cover art leads (`0.36f / 0.10f` titles, `0.22f / 0.08f` meta, `0.18f` details, `0.22f / 0.10f` badges) and smoothly boost while scrolling/dragging (`120ms` wake, `450ms` settle) via `textBoost`.
   - Shelf headers and low-priority CTAs use Title Case, `FontWeight.Medium`, muted secondary counts without parentheses (e.g., `Everything 5`), and editorial hairlines (`Add custom shelf`).
3. **Wispy, Mutually Exclusive Overlays:** All wispy overlays use `BrandedOverlayFrame`, respect `overlayReturnStack` and `BackHandler` (Predictive Back safe on API 36+), and keep only **one** active focus/overlay elevated at a time.
4. **Unified Branding & Global Visual Feel:** Brand identity, colors, and surface feel (corner radii, card alpha, scrims, border weights, backdrop/emblem styles) flow from `BrandSkin.kt`, `ThemeTokens.kt`, and `CoverArtConfig` (configured in `BrandSettingsSheet.kt`)—never hardcoded per screen.
5. **Plain-Language, Zero-Jargon UI (Accessibility First):** All labels, buttons, empty states, and prompts use everyday, conversational wording anyone can understand. Remove hurdles with clearer wording and sensible defaults.
6. **Single Modal Style (Fixed, Scrollable Dialog Only):** All popups, sheets, and configuration panels use the standard fixed, scrollable dialog (`BrandedOverlayFrame` / `Dialog`). Do NOT introduce drag-up bottom sheets (`ModalBottomSheet`); convert legacy drag-up sheet files incrementally to fixed scrollable dialogs when touched.

---

## 4. Rollout Status
- [x] **Step 1 — Structure Engine:** `AI_BOOTSTRAP.md` and `ARCHITECTURE_LEDGER.md` placed inside `app/src/main/java/`, `newRelease.ps1` and `debugCommit.ps1` unified on `git subtree push`.
- [x] **Step 2 — Design Constitution & Registry Backfill:** Locked in the Design & Function Constitution, Living Directives rule, Unified Branding & Global Visual Feel, and Plain-Language Accessibility; registered all cornerstone modules across `domain/ingest/`, `domain/devices/`, `ui/cooking/`, `ui/editor/`, `ui/library/`, and `ui/tour/`.
- [x] **Step 3 (Agenda Locked) — Single Modal Style Rule:** Added *Fixed, Scrollable Dialog Only* (retiring drag-up bottom sheets) to Section 3B of `ARCHITECTURE_LEDGER.md`.
- [ ] **Step 3A — Unified Branding, Plain-Language & Modal Audit:** Inspect `BrandSkin.kt`, `ThemeTokens.kt`, `AppTheme.kt`, `BrandSettingsSheet.kt`, `BrandedOverlayFrame.kt`, `FilterBottomSheet.kt`, `SharedIntakeSheet.kt`, and `ShelfConfigDialog.kt` (first batch on resync).
- [ ] **Step 3B — Backfill `ARCH CONTRACT` Headers:** Comment-only header pass across `domain/ingest/`, `domain/devices/`, `ui/cooking/`, `ui/editor/`, `ui/library/`, and `ui/tour/`.
