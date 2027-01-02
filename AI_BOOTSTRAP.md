# AI_BOOTSTRAP — Read First

This file is the entry directive for any AI or code interpreter working in the `ouRecipes` repository.

## Required Operating Loop
1. **Read `ARCHITECTURE_LEDGER.md` and `DESIGN_GUIDE.md` first** (located alongside this file in `app/src/main/java/`) — load Section 2 (Cornerstone Registry), Section 3 (Hard Invariants + Design & Function Constitution), Section 4 (Rollout Status), and the visual/interaction rules in `DESIGN_GUIDE.md`.
2. **Verify against the actual source** — confirm exact file paths, `package` declarations, method signatures, and parameter names inside the *current* repo bundle before writing code or applying string-based edits.
3. **Preserve and update `ARCH CONTRACT` headers** — keep lines 1–12 accurate on every cornerstone `.kt` file you create or modify.
4. **Integrate, update `ARCHITECTURE_LEDGER.md` (Rule 3F) & check Guided Tours (Rule 3E)** — wire new features into the main app components (no orphaned files), register new cornerstones in Section 2, update `DESIGN_GUIDE.md` for new UI patterns, **update any affected `TourManifest` and bump its `version` in the same patch** (never defer tour copy to a follow-up), check off completed items in Section 4, and state the next step.
5. **Evolve directives via negotiation (Living Directives)** — these rules are NOT frozen in stone. When design goals, UX feel, or architecture evolve, discuss the tradeoff openly with the user, confirm the new rule together, and update `ARCHITECTURE_LEDGER.md` (and `AI_BOOTSTRAP.md` if the workflow changes). Never silently rewrite or bypass an invariant without negotiating it first.
6. **Ship ready-to-run patches** — always deliver a downloadable `.zip` patch archive with whole-file replacements plus updated `app/src/main/java/ARCHITECTURE_LEDGER.md`, `release_notes.md` (for `newRelease.ps1` / `version.json` / `CHANGELOG.md`), and `commit_message.txt` (for `debugCommit.ps1`) — never substitute inline snippets unless explicitly asked.
7. **User-facing `release_notes.md` standard** — because release notes appear directly inside the app's update dialog, write them in plain English for cooks (never include `.kt`/`.md` filenames, schema fields, `Rule 3D`, or `Step XX` prefixes). Use `### What's New` and `### Fixes & Polish`, lead each bullet with a **bold 2–4 word hook**, keep each bullet to 1 sentence, and cap at 3–5 bullets per release.

## Quick Trigger
If the user says *"pick up where we left off"* or *"let's work on X following the directives"*, start immediately at Step 1 above.
- **Workspace Layers (Rule 3B.12):** Every new optional feature must declare which `WorkspaceLayers` flag owns it (or justify being Always-On Core) so solo cooks can hide complexity cleanly.
