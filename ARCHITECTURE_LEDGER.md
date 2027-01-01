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
- **`ui/shared/SigilOmniField.kt`** — Compact single-line tag/sigil omni-input primitive with left sigil dropdown, prominent inline `+` button, and floating hint cloud.

---

## 3. Hard Invariants & Design Constitution (Never Break Without Negotiation)
- **3A:** Explicit formats bypass triage; immediate `filesDir` URI copy; Local-First & Private; opt-in Gemini Vision; Effortless I/O; Modular & Reuse-First; Zero System Barriers (`SmartShelf`); release notes on filesystem; directives inside `app/src/main/java/`; Living Directives.
- **3B:**
  - Cover-Flow Carousel geometry; Whisper at Rest → Wake on Touch (`textBoost` + calm Title Case);
  - Wispy Mutually Exclusive Overlays (`BrandedOverlayFrame`);
  - Unified Branding & Global Visual Feel (`BrandSkin.kt`, `ThemeTokens.kt`, `OverlayChromeConfig`);
  - Plain-Language Zero-Jargon UI;
  - **Single Modal Style (Fixed, Scrollable Dialog Only)**;
  - **Rule 3B.7 — Unified Tag & Sigil Input (`SigilOmniField`):** Single-line input with left sigil selector dropdown (`# Tag`, `& Collection`, `@ Meal`, `+ Shelf`, `$ Ingredient`, `% Equipment`), prominent filled inline `+` button, removable applied chips, and floating live-suggestion hint cloud.

---

## 4. Rollout Status
- [x] **Step 1 — Structure Engine:** `AI_BOOTSTRAP.md` and `ARCHITECTURE_LEDGER.md` placed inside `app/src/main/java/`, `newRelease.ps1` and `debugCommit.ps1` unified on `git subtree push`.
- [x] **Step 2 — Design Constitution & Registry Backfill:** Locked in the Design & Function Constitution and registered all cornerstone modules.
- [x] **Step 3 (A–D) — Single Modal Style, Branding & Warning Cleanup:** Standardized `BrandedOverlayFrame`, wired `chrome.cornerRadiusDp`, cleaned jargon/Title Case, cleared all icon deprecation warnings.
- [x] **Step 4 (A–B) — `ARCH CONTRACT` Backfill Complete:** All 22 cornerstone files across domain and UI carry `ARCH CONTRACT` headers.
- [x] **Step 5A — Directive & Shared Component (`SigilOmniField.kt`):** Locked **Rule 3B.7** into `ARCHITECTURE_LEDGER.md` and built `ui/shared/SigilOmniField.kt`.
- [x] **Step 5B & 5B.2 — Primary Callers & Compact v2:** Migrated `OrganizeModalSheet.kt`, `FilterBottomSheet.kt`, and `ShelfConfigDialog.kt` to compact single-line `SigilOmniField` v2 with floating hint cloud.
- [x] **Step 5C — Sitewide Sweep Complete:** Migrated `ImportCookbookDialog.kt` Apply-to-all input to `SigilOmniField`, converted `OrganizationSection` in `RecipeEditorSections.kt` from `ModalBottomSheet` to `BrandedOverlayFrame`, and wired `chrome.cornerRadiusDp` + calm copy in `BooksHeaderSection.kt`.
- [ ] **Step 6 — Next Initiative (Open):** Ready for your next feature or refinement!
