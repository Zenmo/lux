# Run plan — wave 2, unattended overnight

*Status: **PREPARATION ONLY — nothing of wave 2 executed.** Written 25 Jul 2026 ~22:30 on Auke's ask ("tell me what possible hiccups there could be and how we could eliminate them so you can run everything in one go"). The plan being executed is [[Plan - AnyLogic cleanup wave 2]]; this note is the **runbook** for running it while Auke sleeps, and the run updates §5 of this note as it goes. Every number below was measured tonight on `94c2c1b`/`b3020a4` unless another sha is named.*

---

## 0. The honest headline

**"Everything in one go" is not achievable, and the reason is arithmetic, not risk.** The plan sizes itself at **≈ 10–16 h AT**, core ≈ 7–11 h. No credit window is that long. The run *will* be interrupted at least once.

So the goal is not "no interruption" — it is **"an interruption costs nothing"**. That is a design property, and it is achievable: every unit is already its own branch → gate → PR → merge, so a run that stops between units leaves `main` green and complete. What was missing is a place for a resumed session to look. §5 is that place.

The second honest thing: **of the 12 units, 2 cannot run tonight no matter what** (U5 waits on Ate's merge, U8's removal waits on Monday's team yes), and **1 has a real chance of stalling** (U9 — see H8).

---

## 1. Verified tonight — the ground is solid

| Check | Result |
|---|---|
| `gate-commit.sh` on `94c2c1b` | **GREEN in 4 s** — and it ran *while* the catalog server was up, so a throwaway-worktree build is not blocked by the running one |
| google-java-format jar | **downloaded and sha256-verified** into `tools\.cache\` (3,613,619 bytes) — it was **absent**; the run no longer depends on Maven Central at 03:00 |
| JDK / Python / Node / `gh` | temurin **25.0.3** · **3.13.5** · **v26.4.0** · logged in as `AukeHoekstra`, scopes incl. `repo`, `workflow` |
| `core.hooksPath` | `C:/dev/lux2/.githooks` — the leftover-warning hook is live |
| Machine | **31.7 GB RAM** (14.8 free), **16 cores**, **239 GB** free disk (repo is 1.28 GB, each gate worktree is a copy) |
| Sleep | standby-idle **0x00000000 on both AC and DC = never sleeps** |
| Pending reboot | **none** (both registry keys clear) |
| AnyLogic | **8.9 Professional installed** (`C:\Program Files\AnyLogic 8.9 Professional`; also 8.3 Univ, 8.7 Pro, 8.9 PLE) |
| `_alp` originals for U10 | present: `C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp` |
| Working tree | **clean** as of `b3020a4` — the 26 archived plan notes are committed and pushed (renames only, all R100) |

## 2. The hiccup register — ranked by "will it stop the run"

### H1 · No go word — **the run is forbidden without it** 🔴 *Auke only*
The go recorded on the laptop was **withdrawn** by revert `5abc65e`; [[Plan - AnyLogic cleanup wave 2]] now reads *"PLAN ONLY — waiting on Auke's one reply (§1)"*, and its §1 says no unit may start before that reply. Six letters W-A…W-F, each with a recommendation; **"go" = all six recommendations**.
**Eliminated by**: one word from Auke. Nothing else in this list matters until it exists.

### H2 · The credit window ends mid-run 🔴 *the main event*
7–11 h of core work against a rolling usage window. This *will* fire.
**Eliminated by** three things, all cheap:
1. **§5 is committed after every unit** — a resumed or fresh session reads §5, sees exactly which unit is `done` / `red` / `blocked` / `next`, and continues. No state lives in the conversation.
2. **Value order, not plan order** (§4): the units that make Erik's Monday land go first, so an early stop still leaves the headline intact.
3. **One unit = one PR = one merge.** A stop between units leaves `main` green; a stop *inside* a unit leaves an unmerged branch that §5 names, and the next session either finishes or deletes it.

### H3 · A permission prompt at 03:00 🔴
**There is no allowlist at all**: `.claude\settings.json` and `.claude\settings.local.json` are both **absent** in this repo. Any Bash/PowerShell shape the harness has not seen before can stop and wait — until morning.
**Eliminated by** either (a) a committed project allowlist covering exactly what wave 2 runs (`git`, `./gradlew`, `python tools/*.py`, `bash tools/*.sh`, `gh pr|issue|run`), or (b) starting the overnight session in a mode that does not prompt. (a) is auditable and survives; (b) is one click. **Auke's call — see the question in chat.**
*Not to be allowlisted*: `tools\sweep.sh`. Its kill step is deliberately gated and the sweep is Auke's morning job, not the run's.

### H4 · The running catalog server blocks the anchors 🟠
`./gradlew :merged:runCatalogServer` is live (PID 10880 + 4 java processes) and never finishes, so it holds the **main checkout's** Gradle project. A `:merged:test` *in the main checkout* would sit on that lock.
**Eliminated by**: every unit builds and runs anchors in **its own worktree** — which §6 of the plan already mandates and which was measured green tonight (gate-commit, 4 s, with the server up). Nothing has to be stopped. If a unit ever needs the main checkout, it stops the server first and says so.

### H5 · Push races with the board watcher 🟠
`tools\board.sh watch 300` is running (PID 32120) and pushes to `main` on every fact change — and the checkout permanently carries two dirty board notes, so **plain `git pull --rebase` fails**: *"cannot pull with rebase: You have unstaged changes"* — measured tonight, on the first push of this very note's prep commit.
**Eliminated by** a fixed push shape for every unit: `git pull --rebase --autostash` → `git push`, retry once. Never `git add -A`; always `git add` by filename. The watcher stays running — Auke wakes up to a live board, which is the point of it.

### H6 · A gate goes red with nobody to ask 🟠
**Standing rule for the night**: red gate → **do not commit**, delete the branch/worktree, write the failing number and the file into §5, move to the next unit. Never loosen a gate to get green; never merge red. A night that lands 4 of 8 units and names why the other 4 stopped is a good night.

### H7 · An ambiguity with nobody to ask 🟠
**Standing rule for the night**: **no questions overnight.** A unit that needs a judgement Auke has not already given is skipped, the question goes into §5, and in the morning it becomes one card on [[Auke's board]]. Skipping costs one unit; blocking costs the night.

### H8 · U9 stalls on Erik's private tool 🟠 *highest single stall risk*
`anylogic-compiler` is **not cloned anywhere on this machine** (nothing under `C:\dev`). The repo exists and is private; `gh repo view Zenmo/anylogic-compiler` succeeds, so the token can reach it. But the unit then wants: a clone, a Kotlin/Gradle build of someone else's project, and AnyLogic 8.9 jars from a licensed install — any one of which can open a dialog or ask for input.
**Eliminated by**: U9 runs **last**, with a **hard 90-minute timebox**, and *any* prompt, dialog or licence question is an immediate abort with the reason written to §5. Monday's note then reports the existing 1-file spot check, which the plan already accepts as the fallback (W-F option F2's outcome).

### H9 · The plan's own numbers are known-wrong in two places 🟡
Re-derived from the reverted laptop work (`5abc65e`'s message), and both must be honoured:
1. **`reorder_members.py` line 170** has a dead comment-skip branch — it tests the **masked** text, which can never contain `//`, so every member preceded by a comment reads as package-private and non-static. *That* is what causes the four M3 interface refusals — **not** the member-name extractor at `:224`/`:307` that U3 names. U3 fixes line 170.
2. **Plan §2's carve-out row is arithmetically impossible**: 3 files / 555 lines cannot hold 624 tab-indented lines. U0 re-measures rather than inheriting it.
**Eliminated by**: U0 re-derives every §2 number at tab = 4 before U4 or U6 use any of them.

### H10 · Colliding with the two hands-off PRs 🟡
[PR #42](https://github.com/Zenmo/lux2/pull/42) (Auke's) and [PR #39](https://github.com/Zenmo/lux2/pull/39) (Ate's) are both open, each with a standing worktree (`.claude\worktrees\a16-bilingual`, `.claude\worktrees\agent-a4690917e2a4aca7b`).
**Eliminated by construction**: wave 2 touches **no frontend file at all** and **no loader A3 file**; U5 does not run tonight; neither worktree is entered, advanced or removed.

### H11 · Windows Update reboots the machine 🟡
No reboot is pending right now, and the machine never sleeps. A forced update reboot would still kill the run mid-unit — but not the *work*, because of §5 and because unmerged branches survive a reboot.
**Eliminated by**: nothing Claude can do; **Auke can pause updates for 24 h** if he wants the belt as well as the braces. Cost of not doing it: one unit's branch to re-run.

### H12 · U7's seam with plan 1 — **already cleared** ✅
Plan §9 said U7 (javadoc on the bucket-B scaffolding) must run *after* plan 1's backend units or skip the files they claim. Those units **have landed**: `933ab2d`…`1706b4f` changed exactly `SliderCatalog`, `CatalogServer`, `RapidRunSerializer`, `CompanyCatalog`, `SliderDef`, `NeighbourhoodRegions`. The seam is spent; U7 runs freely.

## 3. Standing rules for the unattended run (all of them, in one place)

1. **Never block.** No question is asked overnight; skip and log (H7).
2. **Never commit red.** Red gate = branch deleted, number logged, next unit (H6).
3. **Never `git add -A`.** By filename, always.
4. **Every push**: `git pull --rebase --autostash` → `push`, one retry (H5).
5. **Every unit in its own worktree**, removed when the unit is done (H4).
6. **Every unit ends with** `bash tools/gate-commit.sh` before the PR and `bash tools/wait-for-ci.sh <pr>` before the word "done"; two-commit PRs also run `gate-chain.sh`. Measured CI cost: compile **3 m 11 s**, anchors **7 m 22 s** — priced in.
7. **Every number names its sha.**
8. **§5 of this note is updated and committed after every unit** — that is what makes the interruption free.
9. **Hands off** PR #42, PR #39, their worktrees, all frontend files, and `tools/sweep.sh`.
10. **The frozen floor F1–F6 does not move** ([[Plan - AnyLogic cleanup wave 2]] §3). No engine number changes tonight. If any anchor shifts by one digit, that is a red under rule 2 — not a discovery.

## 4. The order the units run in, and why

Value first, so that any stop leaves the best possible Monday. Blocked units are listed so their absence is explicit, not silent.

| # | Unit | Why here | AT |
|---|---|---|---|
| 1 | **U0 census** | everything downstream reads its numbers; also settles H9 | 30–45 min |
| 2 | **U2 the 26 agent classes** | *the* Monday centrepiece — the biggest, ugliest files, 2,255 tab lines → 0 | 1–1.5 h |
| 3 | **U3 interface-refusal fix** | small, and it makes U4/U6 cleaner | 30–45 min |
| 4 | **U4 the 3 carve-outs** | needs U0's `J_AssetsMetaData` check | 20–30 min |
| 5 | **U6 the over-long tail** | "80 remaining, here is why, line by line" | 20–30 min |
| 6 | **U1 fixed-point CI job** | protects everything above; two CI rounds, so not first | 45–75 min |
| 7 | **U10 `--provenance` mode** | restores the diffability wave 1 gave up; anchor-free | 1–1.5 h |
| 8 | **U7 scaffolding javadoc** | the least mechanical; seam cleared (H12); safe to drop | 2–3 h |
| 9 | **U9 compiler convergence** | last, hard 90-min timebox, abort on any prompt (H8) | ≤ 1.5 h |
| — | **U8 removal** | 🚫 **blocked** — census rides in U0; deletion needs Monday's team yes | — |
| — | **U5 loader trio** | 🚫 **blocked** — waits on *Ate* merging [#39](https://github.com/Zenmo/lux2/pull/39); he is asleep too | — |
| — | **U11 Monday package** | left for Fable, as the plan assigns it (§6) | — |

## 5. Runbook — live state (the run rewrites this table and commits it after every unit)

*Started 25 Jul 22:55 on `1b9c357`. **Five lanes run in parallel**, chosen so no two touch the same file. If a session finds this table, it continues from the first row that is not `done`.*

| Order | Unit | State | Branch | Measured result (with sha) |
|---|---|---|---|---|
| 1 | U0 census | ✅ `done` | pushed straight to `main` (read-only unit, no gate) | [[U0]] — measured on `0106662`. Agents 26 files / 6,330 ln / **2,255** tab lines; carve-outs 3 / **832** ln / **624** tab lines (plan's 555 was wrong, 624 was right); loader trio 3 / 752 / 259; formatted 138 → 0 tab lines and **80** over-long, **52 string + 28 comment, 0 wrappable**. The 91 tab lines in the cleaned set are **all inside comments — confirmed**. Dead code: 41 unused imports / 9 duplicated imports / 4 unused private members. `J_AssetsMetaData`'s claim **has expired** → U4 is free to take it. |
| 2 | U2 the 26 agent classes | ✅ `done` | [PR #48](https://github.com/Zenmo/lux2/pull/48), merged `2bdff20` | [[U2]] — **tab-indented lines in the agent bucket 2,255 → 0**, trailing whitespace 277 → 0, over-long lines 774 → 110 (103 comment + 7 one unsplittable string, **0 fixable code**). Two commits as planned: `f6d01be` mechanical, all 26, **`comment_verifier` gate mode 26 OK / 0 RED**; `0301306` judgement, 21 offered → 6 reordered / 15 already in order / 0 refusals, **`order_check` 21 of 21**. The reflective 5 (`Actor`, `EnergyModel`, `GIS_Object`, `GridConnection`, `GridNode`) got **no member move of any kind** — and the split is *derived* from the source by `list_targets.py --agents [--stage2]`, not typed, into two committed lists. Gates: gate-commit GREEN 4 s, gate-chain GREEN 3 of 3, local anchors 34 tests 0 failures **twice**, **CI green on the pushed head `457c8c6`** (anchors 7 m 36 s, compile 3 m 4 s). Two known imperfections shipped visible, not hidden: one member pair in `GCHouse.java` in the wrong bucket, and stage 2 not being at a fixed point on `DoubleCompare.java` — both are the same `reorder_members.py:170` defect that **U3** fixes. |
| 6 | U1 fixed-point CI job | ✅ `done` | [PR #52](https://github.com/Zenmo/lux2/pull/52) | [[U1]] — a fourth CI job, **`fixed-point`**, re-runs the pipeline over the committed target lists and demands a clean git tree. **4 of 4 (list, stage) combinations, nothing excluded: 164 distinct files** (fullrun stage 1 + stage 2 = 138, agents stage 1 = 26, agents stage 2 = 21). **Red-proof `53c617f`: one deliberate tab in `DoubleCompare.equalsZero` → job FAIL in 24 s — and every other job stayed green** (compile 3 m 8 s, anchors 6 m 49 s, svelte-check 21 s), so the rot was invisible to all three pre-existing gates, which is the hole this job fills. **Green `603d708`: 4 of 4 jobs pass, `fixed-point` 23 s** — the plan budgeted 2–3 min, so the estimate was 6× pessimistic. Path-filtered to `backend/**`, `tools/**` and its own file, per job (GitHub has no job-level `paths:`), no third-party action, fail-safe both ways; filter logic unit-tested **7 of 7** path sets. This unit independently found a **second** fixed-point failure U2 had not recorded — three F5-frozen agents one `google-java-format` pass short of converging, because gjf is not idempotent on wrapped trailing comments and stage-1-only files never get stage 2's second pass — derived the identical fix, then **dropped it as redundant when U3's `a0235d0` landed the same three files at the same sizes**. `55889fc` is the first commit at which all four combinations are clean. Gates: gate-commit GREEN 4 s, local anchors 34 tests 0 failures 4 m 14 s, `wait-for-ci.sh 52` green on the pushed head. |
| 7 | U10 `--provenance` mode | 🟢 `running` | `trackc/u10-provenance-mode` | — |
| 8 | U7 scaffolding javadoc | ✅ `done` | [PR #47](https://github.com/Zenmo/lux2/pull/47), merged `6c1b3e5` | Verified from outside the lane: #47 MERGED, `6c1b3e5` an ancestor of `main`, CI **green on the pushed head `40a2a88`**. **The plan's premise was wrong and the measurement caught it**: bucket B already had **684 lines of class javadoc on all 34 files**. What was actually missing was the other two halves — **0 `package-info.java` files existed anywhere in the repo**, and **0 of those 684 lines said who wrote them**, which is exactly the Rule C ambiguity B2 exists to prevent, already sitting unmarked in the tree. Delivered instead: the marker `PORT-DOC (bucket B)` on **33 of 34** files (each exactly once, **0 outside bucket B**), 2 stub javadocs expanded with measured facts, **6 new `package-info.java`**. Bucket B re-derived from `list_targets.py`'s own primitives: **34 files / 14,294 lines**, not the census's 27 / 11,445 — the 7-file delta is plan 1's backend work. Gates: `comment_verifier` gate mode **33 of 33 green**, local anchors **34 tests 0 failures**, all four reference totals bit-exact, balance closure 1.455e-11 against the 1e-9 sentinel. **Independently re-checked here**: the entire merged diff changes no existing code line — the only non-comment additions are the six mandatory `package …;` declarations of the six new doc files. 1 file skipped on purpose: `HeadlessLoader.java`, owned by [PR #39](https://github.com/Zenmo/lux2/pull/39). |
| 9 | U9 compiler convergence | ✅ `done` | [PR #46](https://github.com/Zenmo/lux2/pull/46), merged `5f2cd44` | **25 of the 90 timebox minutes used**, no prompt or dialog at any point. Verified from outside the lane: #46 is MERGED, `5f2cd44` is an ancestor of `main`, CI **green on the pushed head `10dcfe1`**, and the diff is 2 files — the log note and a new `tools/compiler_census.py`. **0 lux2 source files touched.** Erik's compiler vs our port: **136 of 138** classes agree (118 identical + 18 qualifier-rule; the 2 that differ are the 2 already declared different). Erik's compiler vs the AnyLogic export: **151 of 151**. Agent methods present on both sides: **209 of 212 body-token-identical**. Option lists **36 of 38**. Side finding for Erik: his `GenerateJava.kt` is pinned to AnyLogic 8.9.9 and does not build against this machine's 8.9.6 — 5 class names + 1 method remapped, patch left outside lux2, nothing pushed to his repo. |
| 3 | U3 interface-refusal fix | ✅ `done` | [PR #49](https://github.com/Zenmo/lux2/pull/49), merged `9934831` | [[U3]] — **H9's correction confirmed by measurement, and the plan's named root cause was wrong.** The dead branch at `reorder_members.py:170` probed the **masked** text for `//`, which `mask()` has already blanked to spaces: on `I_ChargingRequest.java`, **0** comment markers in the masked body vs **5** in the raw body. Effect over the 164 in-scope files on `415625b`: **546 of 3,389 members (16%) read with the wrong visibility/static, in 137 of 164 files**, plus 9 with the wrong kind. Fixing the extractor at `:224`/`:307` as the plan says would have removed the refusal *and sorted five public methods into the package-private bucket* — a silent wrong answer instead of a loud refusal. Three further consequences of the same line, each now a test case: a closing comment became a phantom instance field the sort could hoist into the field region (old tool, `Actor.java`, `kind=field`, verdict REORDERED); an initializer block behind a comment was not seen, so the **F2** field freeze silently did not fire; and a comment between two modifiers made the tool **never return**. **The tool had 0 self-tests** — it now has 5, **green here (5/5) and red on `415625b` (4 FAIL + 1 hang, exit 124 at 25 s)**. Re-run over all four committed stage/list pairs: **M3 refusals on the target lists 4 → 0** (tree-wide 6 → 2; the 2 that stay are the genuine `argsort` overload in `zeroPackage`), 29 files changed, `order_check` **164 compared / 164 passed** end-to-end, comment-chunk multiset **29/29 unchanged**, anchors **34 tests 0 failures 3 m 40 s**, balance closure −7.276e-11. **`GCHouse.java`'s wrong-bucket pair (U2 §6) is settled**, and the tree is a **pipeline fixed point for the first time — 0 of 164 files move on a second run** (before: stage 2 moved `DoubleCompare`, stage 1 moved 3 agents). Side finding for U1: those 3 stage-1 movers (`EnergyModel`, `GridConnection`, `GridNode`) are **`google-java-format` 1.28.0 not being idempotent**, isolated with the jar alone and no Python of the branch — converged here so the fixed-point job is not red through no fault of its own. Gates: gate-commit GREEN 4 s, gate-chain GREEN 2 of 2, **CI green on the pushed head `a0235d0`** (anchors 6 m 18 s, compile 3 m 2 s). |
| 4 | U4 the 3 carve-outs | ✅ `done` | [PR #55](https://github.com/Zenmo/lux2/pull/55), merged `e37085b` | [[U4]] — **tab-indented lines 624 → 0** across the three files (`J_AVGC_data` 404 → 0, `J_AssetsMetaData` 85 → 0, `J_EAFuelVehicle` 135 → 0); tabs anywhere in a **code** region 500 → 0, tabs anywhere at all 689 → 0, trailing whitespace 18 → 0, over-long 76 → **17** (16 comment + 1 string, **0 fixable code** — the tail U6 handed over). [[U0]] §1a's corrected size confirmed: **832 lines**, not 555; the brief's per-file code-region figures (127/116/154) reproduce under **none** of five definitions tried and are recorded as unreproduced rather than quietly replaced. **All three carve-out reasons re-verified as spent, not waived**: Track A closed; `J_AssetsMetaData`'s claim expired — **one commit ever (`ed7021e`), and no open PR touches it**, checked by *file list* on #39/#42/#50/#51/#52, not by title; PR #22 merged and #51 restores diffability. The list stays **derived**: `CARVE_OUTS` is empty, the reasons move to `RETIRED_CARVE_OUTS`, which the generated header prints — full-run list **138 → 141 files**. Two commits: `4d09f4e` mechanical (stage 1a hoisted 10 imports in `J_AssetsMetaData`; `comment_verifier` gate **3 OK / 0 RED**; **the other 138 files came back byte-identical**, an independent re-confirmation of U3's fixed point from another lane) and `027ec56` judgement, which **made no judgement — 0 of 141 reordered, 0 refusals**. The 6 changed lines in `J_AVGC_data` are U3's **`google-java-format` non-idempotence**, isolated with the jar alone on the committed blob (pass 1 differs, pass 2–4 identical) and converged as U3 converged it. **Comment text needed its own instrument** — `order_check` and `comment_verifier` compare tokens and a comment is not a token: all comment text in document order is **identical** on all three files once gjf's javadoc `<p>` tags are ignored (1 → 32 in `J_AVGC_data`; that insertion is **pre-existing** — wave 1 did 0 → 2 on the 138). Fixed point re-established over all four list/stage pairs, run twice, **167 distinct files**, re-measured against **U10's new `order_check.py`** after merging main. `order_check` **141/141** green four times; anchors **34 tests 0 failures 6 m 1 s**, closure −7.276e-11, every anchor digit for digit U3's. Gates: gate-commit GREEN 4 s, gate-chain GREEN 4 of 4, **CI green on the pushed head `f322234`** (anchors 6 m 56 s, compile 3 m 6 s). **Two questions parked** — see below. |
| 5 | U6 the over-long tail | ✅ `done` | [PR #54](https://github.com/Zenmo/lux2/pull/54), merged `095f5a5` | [[U6]] — **190 over-long lines in the 164 treated files, 0 wrapped, 190 with a published reason**; measured on `06af018`, unchanged on `4ffe4dc` (0 java files differ). Reproduces [[U0]]'s **80** and [[U2]]'s **110** exactly, from a tool written independently of both. Classification by what sits past column 100 (precedence *code > string > comment*, so nothing wrappable can hide behind "it is a string"): **code 50 · string 9 · comment 131**; of those, **66 impossible by arithmetic** (indent + widest unbreakable atom > 100) and **124 excluded by a named policy**. **0 of the 190 contain neither a string literal nor a comment** — not one is ordinary code. Two independent proofs the number cannot go lower: the committed tree is a **`google-java-format` fixed point** (re-run stage 1: 138/138 in 3.3 s, 26/26 in 1.8 s, `order_check` GREEN, **tree clean** both times) and gjf *is* the token-preserving wrapper; plus the atom arithmetic, which needs no trust in gjf. **Option D2 priced rather than guessed** (`--reflow-probe`, throwaway copy): 190 → 131, at the cost of **30 of 164 files with a changed token stream** — D1 keeps the no-token-change claim total. New tool `tools/overlong_census.py`: self-test **8 cases / 0 failures**, red-proved (`TABSTOP=1` → 1 failure, `LIMIT=120` → 4 failures, exit 1 both), labelling lexer **0 disagreements** with `reorder_members.mask()` over all 164 files. **No `.java` file edited**; the 3 carve-outs classified but untouched — **their tail is U4's to finish**. Gates: gate-commit GREEN 3 s, **CI green on the pushed head `e550c1a`** (anchors 6 m 56 s, compile 2 m 55 s). **One question parked** — see below. |
| 10 | U8 dead-code **deletion** | ⏳ `queued` | — | **authorised by Auke 23:30 ("do it")** — runs last in the formatter lane; see below |
| — | U5 loader trio | 🚫 `blocked` | — | *Ate* merges [#39](https://github.com/Zenmo/lux2/pull/39) first — not ours to trigger. **Scope grown by A-25 (Auke "A A", 25 Jul): once #39 is in, U5 also adds the `PORT-DOC` marker to `HeadlessLoader.java` (closing bucket B at 34 of 34) and the `energy/lux/loader` package doc.** |

**U8 is no longer blocked, and it shrank twice.** Auke withdrew the Monday-ratification gate after the hazard was measured instead of asserted. Then the scope collapsed: `google-java-format`'s import fixer is **on by default**, so the unused imports are deleted by the formatting units themselves, for free — and **0** unused imports exist inside the already-formatted 138, which independently re-confirms wave 1's fixed point.

> **That "for free" is no longer true as of `2bdff20` (U2), and U8 must not plan around it.** The import fixer's deletions and its re-sorting are both **token-stream changes**, and the gate the formatting units are proved with (`comment_verifier.py gate`) compares the token stream *whole*, imports included — so with the fixer on, U2's commit 1 could not pass its own gate. Measured on `Actor.java`: FAIL with the old flags, FAIL with removal disabled alone, **OK only with sorting disabled too**. `format_pipeline.py` therefore now carries `--skip-sorting-imports --skip-removing-unused-imports`, for the same reason `--skip-reflowing-long-strings` was already there. Proven a no-op on the merged 138 (re-run leaves the tree clean, 138/138 `order_check` green in 5.2 s), precisely because none of them has an unused import. **Consequence for U8: the 41 unused imports are still there and are still U8's to delete** — deliberately, per file, with evidence, which is what a dead-code unit is for. It is not a formatter side effect. Full argument and the probe table: [[U2]] §2.

> **Correction to the estimate given in chat at 23:20.** That was a two-minute heuristic (`tools/deadcode_scan.py`); U0's proper census on `0106662` supersedes it. **Unused imports 37 → 41** (in 24 files), **duplicated imports 0 → 9** (all in bucket B, which the heuristic missed entirely), and **unused private members 31 → 4**. The heuristic over-counted private members almost eightfold by treating "name appears once in the file" as "unused". So U8's real deletion work is **4 private members**, not 31 — the decision it informed only gets easier, but the number Auke was given was wrong and this is the corrected one.

Still true, and the part that mattered: **0** of the private-member candidates sit in the five reflection files. U8 is queued behind U2 → U3 → U4 → U6 purely because every file it touches is being rewritten by one of them tonight — a queue position, not a permission gate.

**A finding from U0 that U2 has to solve, and it is not cosmetic**: because the import fixer is on by default, stage 1 would delete 41 imports *and* re-sort the import block — both token changes. That makes the gate the plan chose for commit 1 (`comment_verifier` in gate mode, which demands token-identical) go **red**. Proven on `Actor.java`. The agent-classes lane has to either pass `--skip-removing-unused-imports` for the mechanical commit and declare the import deletions as their own change, or move the gate. It is mid-work on exactly this.

**Why these five and not all nine at once**: U3, U4 and U6 rewrite the same `.java` files and the same `format-targets*.txt` lists that U2 is rewriting right now, so they are queued behind it rather than run against it. The five that are live are file-disjoint by construction — agents / tooling / CI config / bucket-B javadoc / an external repo.

**Each unit stores its own proof** in `lux-vault\Log-sessions\wave2\<unit>.md` — one file per unit, so five lanes writing at once can never conflict.

**Questions parked for the morning — all answered by Auke ("A A", 25 Jul; card A-25 retired to Done):**
1. **From U7** — answered **A**: U7's delivered reading stands — the marker + package docs were the right work, the 34 existing class javadocs stay untouched. No rewrite, ever.
2. **From U7** — answered **A**: folded into U5 (see its row above) — once Ate merges #39, U5 marks `HeadlessLoader.java`, closing bucket B at 34 of 34.
3. **From U7** — same **A**: the `energy/lux/loader` package doc is U5's too.

**Still open — one, from U6 ([[U6]] §6):** some old comments in the model run past the edge of the screen. We can fold them onto a second line without touching any code — but that means an AI editing text a modeller wrote. **Should we fold those 116 long comment lines, so the count drops from 190 to 74?** **A — leave them** *(recommended)*: costs an occasional horizontal scroll, keeps every comment exactly as the modeller wrote it. **B — fold them**: costs 116 hand edits and the ability to tell modeller text from AI text; buys 190 → 74. It is technically safe either way — comments are not Java tokens, and U6 measured a sample fold passing `comment_verifier gate`, `order_check` 1/1 and the formatter's fixed point. **If you answer nothing: A happens.**

**Still open — two, from U4 ([[U4]] §8):**

1. The tidy-up tool has to be run **twice** on a handful of files before it stops changing its mind — a quirk of the tool itself, not of our code. Two nights in a row a session has spent a commit on it (U3 on three files, U4 on one). **Should the pipeline just run the tool twice every time, so the quirk never surfaces again?** **A — leave it as one pass** *(recommended)*: costs an occasional extra commit like tonight's, keeps the honest story "one formatter pass" that Erik will be told; and the shape it converges *to* is slightly uglier than after one pass, so hiding it also hides that. **B — run it twice**: costs a change to a shared tool plus a re-run of all 167 files in the same PR, buys never meeting this again. **If you answer nothing: A happens.**
2. **No decision needed, just a heads-up for the Monday package**: the tidy-up tool also rewrites the *paragraph breaks* inside long comments (it inserted 31 `<p>` markers in one file). No word is lost — U4 checked every character — and wave 1 already did the same thing on a smaller scale. But it is the formatter touching comment text, which the template elsewhere promises not to do, so Erik should hear it from us rather than find it.

## 6. The stall watchdog

A recurring job fires at **:13 and :43 every hour** and does four things: reads `git log` and the PR list, decides whether the run has stalled (no movement on `main` for 40 min, no lane reporting, nothing sitting in CI), **relaunches whatever died**, advances the queued units once U2 merges, and rewrites §5 above with the true state — committed, so it survives anything.

**Its honest limit**: the watchdog lives inside the running Claude session. If the whole session exits, the watchdog exits with it. What survives that is §5 itself: it is committed after every unit, so a fresh session in the morning reads the table and continues from the first row that is not `done`. That is the durable half; the watchdog is the convenient half.

## 7. What Auke supplied (all three, 25 Jul 22:45–22:55)

1. **The go word** — "go" on all six letters, recorded in [[Plan - AnyLogic cleanup wave 2]] §1 and committed as `1b9c357`.
2. **The permission allowlist** — he wrote `.claude\settings.json` himself in PowerShell and consented explicitly; **55 allow rules, 13 deny rules**, verified as valid JSON and committed as `cf7bb81`. Claude is blocked from writing that file, which is correct — an agent must not widen its own permissions — and the last two deny rules keep it that way.
3. Windows Update pause: not needed tonight — no reboot is pending and the machine never sleeps (both verified in §1).
