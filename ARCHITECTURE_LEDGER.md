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
(All cornerstone modules across `domain/ingest/`, `domain/devices/`, `ui/cooking/`, `ui/editor/`, `ui/library/`, and `ui/tour/` remain registered.)

---

## 3. Hard Invariants & Design Constitution (Never Break Without Negotiation)
- **3A:** Explicit formats bypass triage; immediate `filesDir` URI copy; Local-First & Private; opt-in Gemini Vision; Effortless I/O; Modular & Reuse-First; Zero System Barriers (`SmartShelf`); release notes on filesystem; directives inside `app/src/main/java/`; Living Directives.
- **3B:** Cover-Flow Carousel geometry; Whisper at Rest → Wake on Touch (`textBoost` + calm Title Case); Wispy Mutually Exclusive Overlays (`BrandedOverlayFrame`); Unified Branding & Global Visual Feel (`BrandSkin.kt`, `ThemeTokens.kt`, `OverlayChromeConfig`); Plain-Language Zero-Jargon UI; **Single Modal Style (Fixed, Scrollable Dialog Only)**.

---

## 4. Rollout Status
- [x] **Step 1 — Structure Engine:** `AI_BOOTSTRAP.md` and `ARCHITECTURE_LEDGER.md` placed inside `app/src/main/java/`, `newRelease.ps1` and `debugCommit.ps1` unified on `git subtree push`.
- [x] **Step 2 — Design Constitution & Registry Backfill:** Locked in the Design & Function Constitution and registered all cornerstone modules.
- [x] **Step 3 (Agenda Locked) — Single Modal Style Rule:** Added *Fixed, Scrollable Dialog Only* to Section 3B.
- [x] **Step 3A — Unified Branding, Plain-Language & Modal Fix (Batch 1):** Converted `FilterBottomSheet.kt` and `ShelfPinPickerDialog` to `BrandedOverlayFrame`; standardized `chrome.cornerRadiusDp`, calm Title Case headers, and plain-language copy across `FilterBottomSheet.kt`, `SharedIntakeSheet.kt`, and `ShelfConfigDialog.kt`.
- [x] **Step 3B — Legacy Drag-Up Sheet Conversions (Batch 2):** Converted `OrganizeModalSheet.kt` and `MealsSheet.kt` from `ModalBottomSheet` to fixed, scrollable `BrandedOverlayFrame` dialogs with `chrome.cornerRadiusDp`, `WispyPrimaryButton`, and plain-language/Title Case copy. Zero `ModalBottomSheet` usages remain across the audited library/shared sheets.
- [x] **Step 3C — Icon Deprecation Cleanup (Batch 3):** Updated `LibraryRecipeCard.kt` (`StickyNote2`) and `VoicePosterCard.kt` (`VolumeOff`, `VolumeUp`) to `Icons.AutoMirrored.Rounded.*`.
- [x] **Step 3D — `BrandSettingsSheet.kt` & `KitchenDevicesSheet.kt` Final Polish:** Wired `chrome.cornerRadiusDp` into `BrandSettingsSheet.kt` cards, applied calm Title Case and plain-language labels (`App icon`, `App name`, `Highlighted part`, `Rest of name`, `Colors & appearance`, `Color theme`, `Guided tours`, `Color code (optional)`), removed stray comment, and updated `KitchenDevicesSheet.kt` to `Icons.AutoMirrored.Rounded.VolumeUp`.
- [ ] **Step 4 — Next Initiative (Ready for Negotiation):** Backfill `ARCH CONTRACT` headers into cornerstone `.kt` files or pick the next feature/polish pass.
