# `ouRecipes` Architecture Ledger (Source of Truth)

> ## AI SESSION BOOTSTRAP (Read First)
> Whenever this repository zip is shared with a short prompt (e.g., *"pick up where we left off"* or *"let's work on X following the directives"*), follow this loop automatically:
> 1. **Load context:** Read Section 2 (Cornerstone Registry), Section 3 (Hard Invariants), and Section 4 (Rollout Status / Next Step) before planning or editing.
> 2. **Verify in zip:** Confirm exact file paths, `package` declarations, and function signatures in the zip before writing code.
> 3. **Maintain contracts:** Preserve and update the `ARCH CONTRACT` header on every cornerstone file you create or modify.
> 4. **Update this ledger:** Check off completed items, add any new cornerstone modules/invariants, and note the next logical step in Section 4.
> 5. **Close the loop:** Every patch zip must deliver whole-file replacements plus updated `app/src/main/java/ARCHITECTURE_LEDGER.md`, `release_notes.md` (for `newRelease.ps1` / `version.json` / `CHANGELOG.md`), and `commit_message.txt` (for `debugCommit.ps1`).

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
| `core/intake/SharedIntakeModels.kt` | `com.local.recipebook.core.intake` | Data models (`IntakeBucket`, `SharedIntakePayload`, `IntakeClassification`, `ParsedGroceryCandidate`) | Keep zero Android UI dependencies. |
| `core/intake/SharedIntakeClassifier.kt` | `com.local.recipebook.core.intake` | Fast, offline, zero-AI heuristic routing into 4 buckets + grocery candidate extraction | Uses `com.local.recipebook.domain.grocery.GroceryAisleClassifier` (NOT `data.schema`). |
| `core/intake/IntakeUriCopier.kt` | `com.local.recipebook.core.intake` | Copies temporary `content://` URIs into internal `filesDir` immediately at intake | Never store raw external `content://` URIs for queued scans or cover photos. |
| `ui/shared/SharedIntakeSheet.kt` | `com.local.recipebook.ui.shared` | 4-bucket wispy triage sheet (`Grocery`, `Recipes`, `Planning`, `Brain Data`) | Uses `BrandedOverlayFrame`; delegates all writes to callbacks in `AppNavigation.kt`. |
| `AppIntentRouter.kt` | `com.local.recipebook` | Parses `ACTION_SEND`, `ACTION_SEND_MULTIPLE`, `ACTION_PROCESS_TEXT`, `ACTION_VIEW` | Explicit `.ourecipes`/JSON/voice grocery commands bypass triage. |
| `MainActivity.kt` | `com.local.recipebook` | Entry activity, `onNewIntent` warm-start handling, routes ambiguous intents to `appState.pendingSharedIntake` | Must not wipe active editor state on incoming share. |
| `RecipeBookAppState.kt` | `com.local.recipebook` | Central state owner (`recipes`, `meals`, `weeklyMealPlan`, `ongoingGroceryItems`, `pendingSharedIntake`) | Source of truth for mutations; sandbox tour swaps `activeSource` to `TempSandboxLibrarySource`. |
| `ui/AppNavigation.kt` | `com.local.recipebook.ui` | Top-level router, `overlayReturnStack`, `GlobalPulloutActionTab`, hosts `SharedIntakeSheet` | Keeps all wispy overlays mutually exclusive. |
| `domain/grocery/GroceryAisleClassifier.kt` | `com.local.recipebook.domain.grocery` | Aisle classification & sorting (`GroceryAisle.displayName`) | File lives in `data/schema/` on disk, package is `domain.grocery`. |

---

## 3. Hard Invariants (Never Break)
1. **Explicit formats bypass triage:** `.ourecipes` bundles, valid JSON recipe packs, and voice grocery commands go straight to their existing handlers.
2. **Copy `content://` URIs immediately:** Always run `IntakeUriCopier.copyToInternalCache(...)` before saving a shared image path or queuing it.
3. **Heavy AI is opt-in:** Initial classification is 100% local regex/heuristics. Gemini Vision runs only after user confirmation.
4. **One mutually exclusive overlay:** All wispy overlays respect `overlayReturnStack` and `BackHandler` (Predictive Back safe on API 36+).
5. **Release notes live on the filesystem:** Every sectional patch zip updates `release_notes.md` (consumed by `newRelease.ps1`) and `commit_message.txt` (consumed by `debugCommit.ps1`).
6. **Directives live inside `app/src/main/java/`:** Keep `AI_BOOTSTRAP.md` and `ARCHITECTURE_LEDGER.md` inside `app/src/main/java/` so `git subtree push --prefix=app/src/main/java java-public main` always mirrors them to GitHub.

---

## 4. Rollout Status
- [x] **Step 1 — Structure Engine:** `AI_BOOTSTRAP.md` and `ARCHITECTURE_LEDGER.md` placed inside `app/src/main/java/`, `newRelease.ps1` and `debugCommit.ps1` unified on `git subtree push`.
- [ ] **Step 2 — Fresh-Scan Backfill:** Inspect remaining modules (`domain/ingest/`, `domain/devices/`, `ui/library/`, `ui/cooking/`, `ui/editor/`, `ui/tour/`) and add `ARCH CONTRACT` headers + register them in Section 2.
