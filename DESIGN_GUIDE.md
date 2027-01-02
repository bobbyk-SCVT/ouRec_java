# `ouRecipes` Design Guide (Living Reference)

This guide defines the visual feel, layout geometry, and interaction rules for `ouRecipes`. Every new screen, overlay, card, and control should match these patterns.

---

## 1. Core Aesthetic: "Whisper at Rest → Wake on Touch"
- **Calm at rest:** Low-contrast chrome, hairline borders, quiet Title Case labels, zero loud pills or visual clutter.
- **Responsive on touch:** Focused/active items gently lift (`textBoost`), accent borders brighten, and controls respond immediately with soft spring motion.
- **Plain-language UI:** No developer jargon in user-facing labels or helper text.
- **Single-chrome parity:** Always read colors, radii, and alphas from `LocalThemeTokens.current` and `LocalOverlayChrome.current` (`OverlayChromeConfig`). Never hardcode colors or corner radii.

---

## 2. Overlays, Dialogs & Legibility (Rules 3B.5, 3B.9, 3B.10)
- **Single modal shell:** Every overlay uses `BrandedOverlayFrame`—never invent a competing full-screen sheet or unstyled popup.
- **4-edge click-away + swipe-down handle:** Cap overlay height at `0.88f` with clickable outer veil margins (`14.dp` horizontal / `12.dp` vertical) and the quiet top swipe-down handle (`> 110f` threshold) so users are never trapped.
- **Feathered edges, solid inner divs (Rule 3B.10):** Keep the wispy feathered outer edges on `BrandedOverlayFrame`, but give inner bordered content surfaces (`WispyItemSurface`, `GuidedTourOverlay` cards) a noticeably higher center fill alpha (`0.55f–0.96f`) so stacked layers stay crisp and readable.
- **Sitewide click-away unfocus (Rule 3B.9):** Tapping outside any active text input clears focus, hides the keyboard, and drops the highlight border consistently across the app.

---

## 3. Navigation & Global Tools (Rule 3B.8)
- **One global rail:** `GlobalPulloutActionTab` lives at the `AppNavigation` root `Box` so overlays never trap or cover it. When collapsed, it keeps a calm `+` (Add/Import) button right above the chevron handle with a one-time first-run accent dot until opened. Never add a competing floating FAB or secondary edge tab.
- **Two-tier hierarchy:** Secondary tools on top, `WispyHairlineDivider`, high-frequency primary actions on the bottom.
- **Active timers indicator:** Tint the collapsed handle and Timers icon with `tokens.timerActive` whenever a timer is running.
- **Auto-collapse:** Tapping any rail action collapses the rail immediately before executing the callback.

---

## 4. Inputs & Search (Rule 3B.7)
- **Standard omni-input:** Use `SigilOmniField` for tag, ingredient, equipment, collection, and meal filtering/entry.
  - Strictly **1 line** when idle with zero vertical layout jump from suggestions.
  - Left sigil lock dropdown with plain-English labels (`All types` by default so typing matches everything; picking `#` Tag, `$` Ingredient, `%` Equipment, `&` Collection, `@` Meal, or `[Home]` / `{Author}` locks that sigil for a single entry and auto-resets on selection, commit, or clear).
  - Prominent inline `+` button, removable applied chips, and a floating live-suggestion hint cloud.

---

## 5. Shelves, Cards & Origin Marks (Rule 3B.11)
- **Cover-Flow carousel:** Standard home shelf geometry using `BrandedPosterCard`.
- **Guest shelves:** Placed at the top of the stream (right below `+ Add Custom Shelf`), reordered with the exact same up/down paddles as custom shelves.
- **Stacked origin emblem:** Render `OriginEmblemBadge` (user sigil layered over household sigil from `OriginSigilCatalog`) as a tiny, low-opacity maker's mark—never a heavy background pill.
- **Active-fork stacking:** Collapse recipe forks sharing the same lineage root (`forkedFromBaseId ?: baseId ?: id`) to **one active card** in shelves and search. Keep back-burnered versions 1 tap away inside the opened recipe.
- **Home-only indicator:** Keep the quiet top-left lock mark strictly for `shareWithGuests == false` items.

---

## 6. Guided Tours Parity (Section 3E)
- Any UI change touching a spotlighted screen, button label, or rail icon must update its `TourManifest` and bump `manifest.version` in the same patch.
- All tours run against `TempSandboxLibrarySource` (`SANDBOX_NO_EGRESS`).

---

## 7. Workspace Layers (Rule 3B.12)
- Optional subsystems (`Nutrition`, `Meal Planner`, `Utility Drawer`, `Timers & Connected Kitchen`, `Ratings`, `Household Sync & Guest Shelves`, `Multi-Cook & Brigade Roles`) must disappear cleanly when toggled off in **Layers** without deleting user data.
- Always-On Core (never hidden): Recipes, Search, Shelves, Editor, Basic Cooking Mode, `+` Add/Import, and Settings.
