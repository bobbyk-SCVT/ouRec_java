# Sandbox Tour & Guided Tutorial — Architecture Spec

> **Purpose of this file:** Canonical source of truth for the `ouRecipes` Guided Tour / Onboarding / "What's New" engine. Read this before modifying `isSandboxTourActive`, `tempStore`, `LibrarySource`, `ActiveModal`, or tour step definitions.

---

## 1. Core Philosophy: "Behind the Glass"

* **Zero User Control Over the Real App:** During the tour, the entire live app UI is **disabled behind a darkened scrim/glass**. The user does **not** tap around freely or drive the app.
* **Scripted, Self-Driving Walkthrough:** The tutorial engine itself opens routes/modals, highlights controls via a spotlight cutout, displays dialogue/copy, and **simulates button presses** to demonstrate features.
* **User Controls Only the Tour Chrome:** The user can only interact with the tour card itself (e.g., **Next**, **Back**, **Exit Tour** / skip). All touches outside the tour card are intercepted and swallowed by the scrim.
* **Unified Engine:** The exact same dimmed backdrop + spotlight cutout + step card architecture powers both:
  1. **First-Run Onboarding** (full app tour).
  2. **"What's New" Feature Deltas** (short tours for newly added features after app updates).

---

## 2. State Isolation: `tempStore` Clone & Restore

* **Never Export-Clear-Reimport:** Do **not** clear, export, or mutate the user's real database during the tour. If the OS kills the app mid-tour, real user data on disk must remain 100% intact and uncorrupted.
* **Session-Boundary Store Swap:**
  * On `startTourSandbox()`: Snapshot/clone the user's current data and UI state into an ephemeral in-memory **`tempStore`**, and swap the active backing store at the session/ViewModel boundary.
  * On `exitTourSandbox()` (or completion, crash recovery, or Back exit): Drop `tempStore` completely and restore the original backing store and UI state.
* **No "Keep Sample Recipes" Prompt:** Teardown simply discards the clone and returns the user seamlessly to their exact pre-tour state. No undo replay, no partial persistence, no dirty lineage.

---

## 3. Hard Egress Wall & Dry-Run Previews

Inside `SANDBOX_TEMP` (`isSandboxTourActive == true`), **nothing leaves the sandbox**:

* **Blocked / Stubbed Side Effects:**
  * No disk writes or real database mutations.
  * No network fetches or webhooks.
  * No QR/file shares or OS share sheets.
  * No local calendar writes.
* **Dry-Run Feedback:** Any simulated action that would normally cause egress instead displays a **dry-run preview/toast** explaining what *would* happen in real usage (e.g., *"Preview only: would write to 'Meals' local calendar with notes off"*).
* **Zero Provenance Contamination:** Never touch or increment `installId`, `versionCount++`, or recipe JSON lineage fields.
* **Tour Progress Storage:** `lastCompletedTourVersion` and `dismissedFeatureTours` live **strictly in app preferences**, never inside recipe data or export bundles.

---

## 4. Declarative Step Model & Semantic Anchors

Steps are **declarative data**, not hardcoded screens or fragile pixel offsets.

### Required Step Fields
* `targetId` — Semantic anchor key (e.g., `TargetKey.EXPORT_PROFILE_PRESET`, `TargetKey.COURSE_PEEK_HEADER`).
* `requiredRouteOrModal` — The route or `ActiveModal` the engine should open before measuring/highlighting this step.
* `copy` — Title and concise coaching dialogue for the step card.
* `optionalAction` — Simulated press/animation the engine runs to demonstrate the control.
* `minAppVersion` — Enables filtering steps for "What's New" delta tours.

### Resilience Rules
* **No Hardcoded Pixel Offsets:** Always measure spotlight bounds dynamically from registered semantic `TargetKey` modifiers.
* **Graceful Skipping:** If a `targetId` is missing, retired, or not currently composed on screen, the engine skips that step gracefully without crashing or stalling.
* **Dynamic Re-measurement:** Re-measure anchors on configuration change, rotation, or layout shifts (e.g., `1/3`-band anchor re-measurement).

---

## 5. Swappable `LibrarySource` Seam

`tempStore` plugs into the same `SourceDescriptor` / `LibrarySource` abstraction planned for future storage backends:
* `LOCAL_DB` — Real on-device library.
* `SANDBOX_TEMP` — Ephemeral in-memory clone for tours (no egress).
* *(Future)* `CLOUD_FOLDER` / `LAN_HUB` — External/shared sources.

---

## 6. Modal & Overlay Ownership

* **Single Owner:** The spotlight scrim, cutout, and floating step card are routed through the app's **unified modal/overlay owner** (`ActiveModal` / `BrandedOverlayFrame` / `LocalOverlayChrome`)—never bolted on as a stray overlay.
* **Why:** Prevents z-index wars, broken Back handling, rotation glitches, and conflicts with dialogs or the `GlobalPulloutActionTab` side rail.
* **Active Sandbox Banner:** While `isSandboxTourActive` is `true`, show the top indicator banner (`Sandbox Tour Active • tempStore • no egress`) with an explicit **"Exit Tour"** action wired to `appState::exitTourSandbox`.

---

## 7. Anti-Patterns to Avoid (Check Before Coding)

* ❌ Allowing the user to freely tap app buttons during the tutorial.
* ❌ Writing tour state or flags into recipe JSON / lineage.
* ❌ Clearing, exporting, or re-importing the real DB to run the tour.
* ❌ Hardcoding screen coordinates for spotlight cutouts.
* ❌ Bypassing the egress wall for calendar, share, or network demos.