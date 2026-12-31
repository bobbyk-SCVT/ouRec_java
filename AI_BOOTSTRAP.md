# AI_BOOTSTRAP — Read First

This file is the entry directive for any AI or code interpreter working in the `ouRecipes` repository.

## Required Operating Loop
1. **Read `ARCHITECTURE_LEDGER.md` first** (located alongside this file in `app/src/main/java/`) — load Section 2 (Cornerstone Registry), Section 3 (Hard Invariants), and Section 4 (Rollout Status).
2. **Verify against the actual source** — confirm exact file paths, `package` declarations, and function signatures before writing or patching code.
3. **Preserve and update `ARCH CONTRACT` headers** — keep lines 1–12 accurate on every cornerstone `.kt` file you create or modify.
4. **Update `app/src/main/java/ARCHITECTURE_LEDGER.md`** — check off completed items, record any new cornerstone modules or invariants, and state the next step.
5. **Ship ready-to-run patches** — include whole-file replacements plus updated `app/src/main/java/ARCHITECTURE_LEDGER.md`, `release_notes.md` (for `newRelease.ps1` / `version.json` / `CHANGELOG.md`), and `commit_message.txt` (for `debugCommit.ps1`).

## Quick Trigger
If the user says *"pick up where we left off"* or *"let's work on X following the directives"*, start immediately at Step 1 above.
