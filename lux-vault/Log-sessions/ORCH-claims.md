# Session claims (deconfliction between orchestrator sessions)

- 13:0x — STRATEGIST session (the one that launched P0/K1/G0/G1/G2/G3/G4-1/G4-2) LAUNCHES **Track A** (comment reinstatement, Classes set MINUS: OL_*.java, J_EAFuelVehicle, J_AssetsMetaData, J_AVGC_data, and minus C-trial set) and **Track C** (template + provenance notes now; trial on its named 10-file set after A's first merged batch; full run overnight, exclusive slot).
- LIVE board + merge watching + heartbeat = the OTHER orchestrator session (unchanged).
- Track F (loader split, open PR for Ate) = NOT yet launched by anyone; strategist launches it tonight after C-trial unless claimed here first.

## Track C — the C-trial 10-file set (CLAIMED, 25 Jul)

Track C claims exactly these ten files in `backend\merged\src\main\java\energy\lux\model\` for its trial. **Track A must exclude all ten** (Track C's commit 1 reformats them mechanically; the AnyLogic comments are already present verbatim in these files, so there is nothing for A to restore here — running A on them would be double work and a guaranteed conflict).

| # | File | lines | why it is in the set |
|---|---|---|---|
| 1 | `J_HeatingManagementHeatpumpOffPeak.java` | 401 | worst mixed indentation in the clean set (197 tab-indented lines vs 169 space-indented), 66 trailing-whitespace lines, 71 lines over 100 cols — the showcase |
| 2 | `J_EAEV.java` | 330 | EV charging; 249 tab lines |
| 3 | `J_ElectrolyserManagementPowerSurplus.java` | 286 | 55 tab / 206 space — the opposite mix |
| 4 | `J_HeatingManagementPIcontrol.java` | 281 | control loop with serial FP accumulation |
| 5 | `J_BatteryManagementPeakShavingForecast.java` | 244 | forecast loop — exercises the loop call-order check |
| 6 | `J_LoadDurationCurves.java` | 220 | sorting + array loops |
| 7 | `ZeroTimeSeries.java` | 214 | the serial FP-summation type itself; 158 tab lines |
| 8 | `J_ChargePoint.java` | 214 | collection-creation order |
| 9 | `J_TimeParameters.java` | 189 | 140 tab lines, heavy field block |
| 10 | `J_EAStorage.java` | 171 | battery physics, round-trip efficiency |

Total **2,550 lines**. All ten are in the **118-clean** provenance bucket (code token-identical to `_alp\Classes\Class.<name>.java` under the comment-verifier's provenance mode, re-measured today — 118 identical / 18 qualifier-rule / 2 different, the two being `J_AVGC_data` (declared) and `J_EAFuelVehicle` (changed by PR #22 this afternoon)).

Not claimed and deliberately avoided: `OL_*.java` (frozen enum literal order), `J_AVGC_data`, `J_AssetsMetaData`, `J_EAFuelVehicle`, everything in `energy.lux.loader` / `energy.lux.catalog` (Track F / G3 ground), and the 26 Agent classes.
- 13:4x — STRATEGIST launches **Track A phase 2**: EnergyCoop + GCNeighborhood + ConnectionOwner comments (102 of 118) + the AVGC Variables.xml unit (74 URLs + 95 descriptions, issue #11). EnergyModel (12) + GridConnection (4) DEFERRED to a G3-quiet window tonight — G3 owns those files now.
- 14:2x — STRATEGIST launches **G4-③** (GC filter/groups, seam-aware re U6) and **issue #6** (start-lux.bat, Monday demo vehicle). Screen ④ CompanyUI + ⑤ hub configurator queue behind G3's remaining units; Track F + A-phase-2-remainder (EnergyModel/GridConnection comments) + C full run = tonight's quiet-window slots.
- 15:0x — G3 COMPLETE (8/8 units, PRs 19/22/23/24/27/28/29/30 + 31). STRATEGIST launches **G4-④ CompanyUI** (new CompanyPanel files only, respects G4-③'s files) and **Track A phase 3** (EnergyModel + GridConnection comments, 16 — the G3-quiet window). Still reserved for tonight: Track F (after A-2 finishes — AVGC/HeadlessLoader overlap), C full run (exclusive), G4-⑤ hub configurator (Sunday or tonight if ④ lands early).

## Two operational notes from the board session (25 Jul, 13:56)

- **Someone is doing code work in the SHARED checkout** (`C:\dev\lux2`), not in a worktree: `anylogicstub/…/Agent.java`, `merged/build.gradle.kts`, `HeadlessLoader.java`, both anchor tests, `AnchorCheck.java` + a new `RngResetOrderIndependenceTest.java` (the static-`Random` finding), files touched 13:52–13:53. That is the one thing the merge policy forbids (plan v4 §Checkout discipline: code agents in isolated worktrees only). Consequence already felt: every `git pull --rebase` from the shared checkout aborts on the dirty tree, so board/vault commits cannot be pushed while that work sits there. Whoever owns it: move it to a worktree or land it quickly; nothing of theirs was touched from here.
- **A `git push` can exit 0 without landing anything** (measured here: `git push -q origin main` returned success, remote stayed at `747bb30`; an explicit `git push origin HEAD:refs/heads/main` then reported `747bb30..bd15026`). So: after pushing, verify with `git ls-remote origin refs/heads/main` — do not trust the exit code alone. This is exactly the kind of silent no-op that makes a session think its work is safe when it is not.
- **Root cause of both, found 13:58**: the RNG session **switched the shared checkout onto its own branch** (`phase0/rng-reset-per-load`). So `git push origin main` from here pushed the *stale local `main` ref* (747bb30) — "Everything up-to-date", exit 0, nothing landed — while the actual commits sat on their branch. Explicit `git push origin HEAD:refs/heads/main` lands them correctly. Resolution taken from this session: **their checkout and branch left untouched** (switching it back mid-work would break their session worse than the mess it fixes); the two vault commits are pushed to `main` from HEAD, so they are already in `main` before their PR exists and will not show up in their diff. Standing rule this proves the value of: **a code session must never switch the shared checkout's branch** — use a worktree.
- 14:2x — STRATEGIST back after a Claude Code process restart that killed its 6 background workers (the "quiet cluster" the LIVE board flagged). All 6 RESUMED from transcript with worktrees intact: Track C (trial-10), Track A-2 (avgc-sources), G4-3 (gc-filter), issue-6 (one-command-start), G4-4 (CompanyUI), A-3 (EnergyModel/GridConnection comments). Each told to rebase on current main (RNG-restart fix, 12 tests) first.
- **14:32, board session — do not push vault commits from the shared checkout while code merges are landing.** Sequence measured: two PRs (#32, #34) merged while a board commit was being written, so the shared checkout's `main` was behind and the push was rejected; a rebase was impossible because the tree held other sessions' uncommitted edits. Resolution used, which touched no one: **cherry-pick the commit in a throwaway `git worktree` at `origin/main` and push from there** (`git worktree add --detach <tmp> origin/main` → `cherry-pick` → `push HEAD:refs/heads/main` → `worktree remove`). Then `git reset --mixed origin/main` in the shared checkout — which leaves the *working tree stale*: 18 files from the two merges showed up as "modified"/"deleted", i.e. as a revert of merged work. Restored with `git checkout origin/main -- <those 18 paths>` (vault notes excluded, as they held live edits). **Trap for the next session: in the shared checkout, a `git add -A` in that window would have reverted Track C's and A2's merged work.** Verified after restore: only the two live vault edits remain, board file byte-identical to `origin/main`.
