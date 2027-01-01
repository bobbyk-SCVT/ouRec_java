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
- All cornerstone modules across `domain/ingest/`, `domain/devices/`, `ui/cooking/`, `ui/editor/`, `ui/library/`, and `ui/tour/` remain registered and carry `ARCH CONTRACT` headers.
- **`ui/AppNavigation.kt` (`GlobalPulloutActionTab`)** — Hoisted, always-on-top lower-right vertical pullout blade menu with click-away catch-scrim, active-timer indicator, and guided-tour anchors.
- **`ui/shared/SigilOmniField.kt`** — Compact single-line tag/sigil omni-input primitive with left sigil dropdown, prominent inline `+` button, and floating hint cloud.

---

## 3. Hard Invariants & Design Constitution (Never Break Without Negotiation)
- **3A (Architecture & Privacy):** Explicit formats bypass triage; immediate `filesDir` URI copy; Local-First & Private; opt-in Gemini Vision; Effortless I/O; Modular & Reuse-First; Zero System Barriers (`SmartShelf`); release notes on filesystem; directives inside `app/src/main/java/`; Living Directives.
- **3B (Design & Interaction):**
  - Cover-Flow Carousel geometry; Whisper at Rest → Wake on Touch (`textBoost` + calm Title Case);
  - Wispy Mutually Exclusive Overlays (`BrandedOverlayFrame`);
  - Unified Branding & Global Visual Feel (`BrandSkin.kt`, `ThemeTokens.kt`, `OverlayChromeConfig`);
  - Plain-Language Zero-Jargon UI;
  - **Single Modal Style (Fixed, Scrollable Dialog Only)**;
  - **Rule 3B.7 (`SigilOmniField`):** Single-line input with left sigil selector dropdown, prominent filled inline `+` button, removable applied chips, and floating live-suggestion hint cloud.
  - **Rule 3B.8 — Global Pullout Blade Menu (`GlobalPulloutActionTab`):**
    1. **Always-on-top availability:** Renders at the `AppNavigation` root `Box` so overlays (`KitchenDevicesSheet`, `CookingUtilityDrawer`, `MealPlanSheet`, `BrandSettingsSheet`, and future `BrandedOverlayFrame` sheets) never trap, cover, or disable it.
    2. **Single-chrome parity:** Uses `OverlayChromeConfig` / `LocalOverlayChrome` and `LocalThemeTokens` (`surface`, `accent`, `timerActive`)—never hardcoded colors or radii.
    3. **Clear visual hierarchy:** Two-tier grouping (secondary tools on top, `WispyHairlineDivider`, high-frequency primary actions on bottom) plus `timerActive` tint on collapsed handle & Timers icon when timers are active.
    4. **Cooperation contract for future features:** Any new global tool or mode registers via the rail's visibility/action contract (never invent a competing floating FAB or secondary edge tab). Any new overlay uses `BrandedOverlayFrame` with safe z-ordering so the rail remains reachable.
    5. **Tour compatibility:** Keep `TourTargetId.PULLOUT_ACTION_TAB` and `RAIL_*` anchors wired cleanly with `Modifier.tourTarget(...)` so `GuidedTourOverlay` offsets its dialogue card to the left (`cardEndPad = 76.dp`).
    6. **Auto-collapse discipline:** Tapping any action collapses the blade immediately (`onExpandedChange(false)`) before executing the callback.
- **3C (File I/O & Export/Import Pipeline Rules):**
  1. **Single Intake Boundary (`RecipeIntakePipeline`):** Every incoming file, archive, or clipboard payload passes through `sniffBytes` / `stripBom` before parsing. Explicit structured formats (`.zip`, `.json`, `.xml`, `brand.bookExtension`) bypass generic text-paste triage.
  2. **Legacy Normalization & ID Remapping:** `RecipeExporter.importBundleFromUri` always remaps recipe/meal IDs (preserving internal `MealSlot.recipeId` links via `idRemap`) and normalizes blank note `id`/`type`/`date` fields.
  3. **Privacy-First Egress Default:** Every export/share surface defaults to `includeNotes = false, redactPrivateNotes = true` (Shareable/Clean) unless explicitly overridden.
  4. **QR Safety Invariant:** `RecipeQrCodec` never emits `Word:` URI-like prefixes on line 1 and never embeds `recipe.notes`.
  5. **Filename Convention:** Exported files follow `<brand-slug>-<export-slug>-<YYYY-MM-DD>.<ext>` via `RecipeExporter.buildStandardFileName`.
- **3D (Data Compatibility & Zero-Loss Upgrades):**
  1. **Additive Schema Changes Only:** New fields on `Recipe`, `Meal`, `ScanQueueItem`, `SmartShelf`, or `OngoingGroceryItem` must always include safe Kotlin default values and tolerate missing/unknown JSON keys (`ignoreUnknownKeys = true`, `coerceInputValues = true`). Never rename or remove an existing serialized field without a fallback reader.
  2. **Forward-Safe Migrations:** Never wipe, reset, or drop `LocalRecipeStore` or `ScanQueueStore` on version bumps. Map/migrate legacy keys in place while preserving fallback reads.
  3. **Preserve Internal Links:** Keep `Recipe.id`, `MealSlot.recipeId`, collection names, tag formats, smart shelf rules, covers, and grocery check-states intact across updates.
  4. **Defensive Deserialization:** Isolate/quarantine any single malformed legacy entry (via `LegacyQuarantine`) rather than letting one bad record crash library loading.
- **3E (Guided Tours & Tutorial Parity):**
  1. **Update Affected Tours With UI Changes:** Any step that modifies a screen, rail icon, button label, or flow referenced by a `TourManifest` must update the corresponding `TourStep` copy/target ID and bump `manifest.version`.
  2. **New Feature = New Tour Evaluation:** When a major new user-facing workflow ships, add a `TourManifest` in `core/tour/tours/` and register it in `TourRegistry.allManifests`.
  3. **Verify `TourTargetId` Integrity:** Never rename or remove a `Modifier.tourTarget(...)` anchor without updating every tour referencing it.
  4. **Sandbox Safety:** All tours run against `TempSandboxLibrarySource` (`SANDBOX_NO_EGRESS`) so walkthroughs never mutate real user data.

---

## 4. Rollout Status
- [x] **Step 1 — Structure Engine:** `AI_BOOTSTRAP.md` and `ARCHITECTURE_LEDGER.md` placed inside `app/src/main/java/`, `newRelease.ps1` and `debugCommit.ps1` unified on `git subtree push`.
- [x] **Step 2 — Design Constitution & Registry Backfill:** Locked in the Design & Function Constitution and registered all cornerstone modules.
- [x] **Step 3 (A–D) — Single Modal Style, Branding & Warning Cleanup:** Standardized `BrandedOverlayFrame`, wired `chrome.cornerRadiusDp`, cleaned jargon/Title Case, cleared all icon deprecation warnings.
- [x] **Step 4 (A–B) — `ARCH CONTRACT` Backfill Complete:** All 22 cornerstone files across domain and UI carry `ARCH CONTRACT` headers.
- [x] **Step 5 (A–C) — `SigilOmniField` v2 Sitewide Sweep Complete:** Built Rule 3B.7 and migrated `OrganizeModalSheet`, `FilterBottomSheet`, `ShelfConfigDialog`, `ImportCookbookDialog`, `RecipeEditorSections`, and `BooksHeaderSection`.
- [x] **Step 6 (A–B) — I/O Pipeline Audit, Rules & Fixes:** Locked Section 3C rules, added `<recipeBook>` XML import to `RecipeExporter`, added `includeNotes`/`redactPrivateNotes` rendering to `CookbookPdfExporter`, and aligned PDF/QR filenames.
- [x] **Step 7 — Formalize & Audit `GlobalPulloutActionTab`:** Registered `GlobalPulloutActionTab` in Section 2, locked **Rule 3B.8** into `ARCHITECTURE_LEDGER.md`, added `ARCH CONTRACT` header to `AppNavigation.kt`, removed unused `railBorder`, and retired dead duplicate `PulloutActionTab` from `BooksScreen.kt`.
- [x] **Step 8 — Main Search `SigilOmniField` Integration:** Migrated `BooksHeaderSection.kt` include/exclude bars to `SigilOmniField` v2 wired with live library `searchCatalogItems` from `BooksScreen.kt` (meals, collections, tags, ingredients, equipment).
- [x] **Step 9 — Persistent Running List Export:** Updated `MealPlanGroceriesTab.kt` so `Copy` / `QR Code` / `Share` stays visible and exports the persistent Running List even when no meal ingredients are scheduled for the selected day(s).
- [x] **Step 10 — Unified Recipe Intake Pipeline:** Consolidated `Scan with Camera`, `Gallery Photos`, and `Import Whole Book (Queue)` into the single **Scan Page(s)** queue (`ImportCookbookDialog` → `BookScanQueueRunner` → `ScanReviewInboxDialog`), permanently fixing the single-photo staging stall. Merged `Smart Import` + `Paste Text` into one **Paste or Smart Import** button routed to `SharedIntakeSheet`.
- [x] **Step 11 — Smart Import Single-Photo Camera Snap & Multi-Image Share Fix:** Added `OcrRecipeImporter.extractTextFromUri`, added a compact Camera Snap button inside `SharedIntakeSheet` for instant offline OCR -> 4-bucket triage (Grocery, Recipes, Planning, Brain Data), and updated `AppNavigation.kt` so multi-image shares enqueue all pages into `BookScanQueueRunner` instead of dropping images after the first.
- [x] **Step 12A — Remote Storage Contracts, Attribution & Tour Parity Directive:** Locked **Section 3E (Guided Tours & Tutorial Parity)** into `ARCHITECTURE_LEDGER.md`, added `LocalUserProfile` to `IdentityModels.kt` / `PrefsInstallIdentityStore.kt`, added Rule 3D-safe attribution/merge fields (`createdBy`, `lastEditedBy`, `updatedAtEpochMs`) to `Recipe`/`Meal` and multi-cook slot fields (`assignedTo`, `stationRole`) to `MealSlot`, and created `RemoteStorageContracts.kt` (`RemoteStorageProvider`, `RemoteSnapshotEnvelope`, `WorkspaceStateSnapshot`).
- [x] **Step 12B — SAF Folder Sync & Tucked-Away Pro UI:** Implemented `SafFolderSyncProvider` (atomic temp-then-rename writes, rotating `history/` backups, per-device `sync/device-<installId>.json` household dropboxes) and added collapsible `StorageSyncSettingsCard` to `BrandSettingsSheet.kt` with Kitchen Profile attribution, `SyncPolicy` selector, Back Up / Merge actions, and tucked-away Advanced/Pro slot.
- [x] **Step 13 — Scrap Pro/Self-Hosted UI & Add Early Backup/Sync Guided Tour (Rule 3E):** Removed the unused `Advanced / Self-hosted (Pro)` placeholder from `StorageSyncSettingsCard.kt` (Android SAF folder / Google Drive is the permanent, simple backup & household sync model—no Pro server section). Added `BackupSyncTour.kt` positioned second in `TourRegistry.allManifests` (right after `soundBasicTour`) and bumped `SideRailTour` to v2 to mention `Storage, backup & profile`.
- [x] **Step 14 — Keystone Crop in Smart Import, Garbage OCR -> AI Bump & Timestamp-Aware Sync:** Routed `SharedIntakeSheet` Camera Snap through `KeystoneCropDialog` before OCR; added `OcrRecipeImporter.looksLikeGarbage(...)` with an opt-in **"Use AI"** Gemini Vision bump banner in `SharedIntakeSheet`; stamped `createdBy`, `lastEditedBy`, and `updatedAtEpochMs` in `RecipeBookAppState` on `saveRecipe`/`saveMeal`; and updated `StorageSyncSettingsCard` **Merge from folder** to skip stale remote edits using `updatedAtEpochMs`.
- [x] **Step 15A — Household Tombstone Deletes & `[Home]` / `{Author}` Filter Intent:** Locked `[Smith Home]` (Homes/Households) and `{Bobby}` (Authors/Editors) wrapping-symbol convention into the ledger (keeping `# $ % & @` prefix sigils unchanged so `/` and `.` never break parsing). Added persistent `deletedIds` tombstones in `SafFolderSyncProvider`, wired tombstone recording in `RecipeBookAppState.deleteRecipe` / `deleteMeal`, and updated `StorageSyncSettingsCard` to honor tombstones on merge with a clear Shared Home delete warning (`history/` stays recoverable).
- [x] **Step 15B — Guest (Read-Only) Shelves, `GuestLocation` Registry & `[Home]` / `{Author}` Search Integration:**
  1. **Dedicated Read-Only Guest Shelf (`SmartShelf` lock):** Each linked `GuestLocation` auto-creates and owns its own read-only shelf (e.g., `[Smith Home]`). Users cannot add, pin, drag, or save recipes directly onto a Guest shelf, and cannot edit or delete the host's originals.
  2. **One-Way Visibility & Fork-Only Boundary:** Full house members use `sync/device-<installId>.json` (edits & `deletedIds` tombstones propagate). Guests write only to `guests/device-<installId>.json`. Tombstones **never** cross between `sync/` and `guests/`. Any guest or host wanting to keep/edit the other's recipe uses **"Fork to my kitchen"** (`duplicateRecipe(...)` minting a fresh `baseId` while keeping `forkedFromBaseId` / `[Home]` / `{Author}` attribution).
  3. **Independent Per-Location Resync:** Under **Settings → Storage, backup & profile**, maintain a `GuestLocation` list where each spot stores its own SAF `treeUri`, label, and `lastSyncEpoch` with an independent **Resync** button.
  4. **Rich UI Component Parity:** Guest shelves reuse the standard Cover-Flow Carousel + `BrandedPosterCard` chrome (with a subtle read-only / guest badge, `LocalOverlayChrome`, and zero competing FABs), hide edit/delete actions on guest items in favor of **Fork to my kitchen**, and register a `GuidedTour` update per **Section 3E** when shipped.
  5. **Wrapper Filter Convention:** Preserve `# $ % & @` prefix sigils unchanged; add optional `[Smith Home]` (Homes/Households) and `{Bobby}` (Authors/Editors) wrapping-symbol parsing in `SigilOmniField`.
- [x] **Step 15C — Guided Tour Audit & `BackupSyncTour` Live UI Navigation:** Audited `GuidedTourOverlay.kt`, `TourAnchorRegistry.kt`, `ModalOwnerContracts.kt`, and `AppNavigation.kt`. Added `TourTargetId.SETTINGS_STORAGE_CARD`, `SETTINGS_BACKUP_FOLDER_BTN`, and `SETTINGS_GUEST_LOCATIONS`; wired `startOnStorageExpanded` through `BrandSettingsSheet` → `StorageSyncSettingsCard`; bumped `BackupSyncTour` to v3 with live spotlight targets; and added `bk_*` navigation handlers in `AppNavigation.kt` so the tour actually opens the rail, opens Settings, and expands the Storage & Guest UI.
- [x] **Step 16 — Household Profile Consistency Audit (`@handle` → `Household`):** Replaced leftover `@handle` / `@kitchen` UI copy with plain-text **Household** (`Smith Home`), added Rule 3D-safe `household` field to `LocalUserProfile` and `PrefsInstallIdentityStore` (preserving legacy `profile_handle` fallback reads), and bumped `BackupSyncTour` to **v5** so the tour copy matches `[Home]` and `{Author}` while keeping `@` strictly reserved for Meals.
- [x] **Step 17A & 17B — `effectiveHousehold` Match Gate & Zero-OAuth Invite Sheet:** Partitioned `Merge from folder` in `StorageSyncSettingsCard.kt` so only matching `effectiveHousehold` devices merge edits and propagate `deletedIds` tombstones; different homes sharing the same Drive folder are automatically isolated with zero cross-deletes. Added **Invite to [Home]** dialog (Member vs. Guest role, optional folder link, exact household spelling via Android share sheet—no Google OAuth required). Updated `BackupSyncTour.kt` copy to match.
- [x] **Step 17C — `StorageSyncSettingsCard` UI Polish:** Escaped quotes inside `inviteSnippet`, replaced the competing **Change folder** primary button with a slim folder-status row (`Change` / `Unlink`), balanced `Local | Manual | Auto` chips evenly, slimmed **Back up now** / **Merge from folder** to `38.dp`, gave **Invite to `[Home]`** and **+ Add guest folder** crisp outlined pills with icons, tightened helper copy, and moved `statusMessage` directly beneath the action buttons.
- [x] **Step 18 — `BackupSyncTour` (v5) Final Audit & Parity Sync:** Verified every step of `BackupSyncTour.kt` against the polished Step 17C `StorageSyncSettingsCard.kt` UI and `AppNavigation.kt`. Restored `TourGesture.TAP` on `bk_settings_icon`, aligned `bk_household` and `bk_guests` copy with the live button labels (**Back up now / Merge from folder**, **Invite**, **Add guest folder**), and bumped `version = 5`.
- [x] **Step 19 — Home / Guest Visibility Toggle (`shareWithGuests`):** Added Rule 3D-safe `shareWithGuests: Boolean = false` to `Recipe` (`RecipeModels.kt`) and `Meal` (`MealModels.kt`). Updated `SafFolderSyncProvider.pullHostEnvelopesReadOnly()` to filter out non-guest items and clear `deletedIds` so every recipe stays backed up in `[Home]` while only opted-in items appear on read-only Guest shelves.
- [x] **Step 20 — Recipe & Meal Editor Home / Guest Visibility Toggle:** Wired a compact **Share with guests** switch into both `RecipeEditorScreen.kt` and `MealEditorScreen.kt` (defaulting to **Home only**, backed up and hidden from Guests; persisted via `shareWithGuests`).
- [x] **Step 21 — Deep Nesting Audit & `OrganizationSection` Dialog Fix:** Audited all 122 `.kt` files for `BrandedOverlayFrame` / `verticalScroll` inside `LazyColumn` items. Confirmed the infinite-height crash was isolated to `OrganizationSection` in `RecipeEditorSections.kt`. Wrapped its `BrandedOverlayFrame` inside a full-window `Dialog(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)`.
- [x] **Step 22 — Guest-Visible Default, Editor Switch Fix, Home-Only Poster Badge & Tour Parity:** Flipped `shareWithGuests` default to `true` across `RecipeModels.kt`, `MealModels.kt`, `RecipeEditorScreen.kt`, and `MealEditorScreen.kt`. Rendered the missing **Share with guests** `Switch` card at the top of `RecipeEditorScreen.kt`. Added a quiet top-left **Home** lock badge on `BrandedPosterCard.kt` (shown only when `shareWithGuests == false`). Bumped `BackupSyncTour` to **v6** and `MultiSelectTour` to **v4**.
- [x] **Step 22C — `BooksShelfView` Home-Only Badge Wiring & Ledger Rectification:** Passed `isHomeOnly = !recipe.shareWithGuests` to all 3 `BrandedPosterCard(...)` calls inside `BooksShelfView.kt` (filtered search results, loose shelf recipes, and expanded collection recipes). Reconciled `ARCHITECTURE_LEDGER.md` to reflect Steps 21, 22, 22B, and 22C.
- [x] **Step 23 — Bulk Home / Guest Toggle & Full Tour Audit:** Added `TourTargetId.BULK_BAR_SHARE_GUESTS` (`ModalOwnerContracts.kt`), added the Lock/Globe toggle icon to `BulkSelectionBar` (`BulkActionSheets.kt`), wired `onBulkSetShareWithGuests` through `BooksScreen.kt`, and audited all 12 Guided Tours—bumping `MultiSelectTour` to **v5** and `OnboardingCoreTour` to **v7** with dedicated spotlight steps for the new bulk toggle.
- [x] **Step 24 — Bulk Home / Guest Persistence & Sitewide Click-Away Unfocus:** Added `bulkSetShareWithGuests(...)` to `RecipeBookAppState.kt` (persisting via `activeSource` with `updatedAtEpochMs` timestamps) and wired it into `AppNavigation.kt`. Added a root-level **Rule 3B.9** `pointerInput(Unit) { detectTapGestures { clearFocus(); hide() } }` handler on `AppNavigation`'s root `Box` so tapping outside *any* text input anywhere in the app drops focus and removes its highlight border.
- [ ] **Step 25 — Next Initiative (Open):** Render locked read-only Guest Shelves with **Fork to my kitchen**.
