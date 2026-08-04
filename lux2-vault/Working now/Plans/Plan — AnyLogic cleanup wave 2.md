# Plan — AnyLogic cleanup wave 2

*Status: **PLAN ONLY — nothing executed. Waiting on Auke's one reply (§1).** Written 25 Jul 2026 evening by Fable, commissioned by [[Prompt 2 — plan AnyLogic cleanup wave 2]]. Every number in this note was measured on `main@317c645` unless another sha is named. Per Prompt 2's single-file rule, this note is the session's only deliverable — the [[Plans]] index row and the board card are added by the executing session at go time.*

**Mission**: wave 1 (the formatter run, [PR #41](https://github.com/Zenmo/lux2/pull/41)) cleaned 138 files. Wave 2 is everything further that can be cleaned **safely** — measured first, gated always — so that Erik, who believes AI can't really clean up code, reviews it Monday and is amazed.

**Headline sizes** (details §5): **≈ 10–16 h AT** with all recommendations, of which the always-do core is ≈ 7–11 h. **Wall time ≈ one working day** (4–6 h with two parallel lanes) for everything unconditional; two stragglers ride external events (loader trio waits for Ate's [#39](https://github.com/Zenmo/lux2/pull/39); dead-code *removal* waits for Monday's team yes). **Auke's HT: one reply to §1, ~5 min** — there is no second interaction; the only later touchpoint (dead-code ratification) rides inside the Monday debrief that already exists on card A-05.

---

## 1. The one reply this plan needs from Auke

Six letters, each with a recommendation. **Reply "go" = all six recommendations.** Or override any letter ("go, but B1 and F2"). Everything else in this plan follows from this one reply — no unit asks a second question.

| Letter | Choice | Options | Recommended |
|---|---|---|---|
| **W-A** | The 26 agent classes | **A1** full two-commit treatment for 21 files; the 5 reflection-using files get commit 1 (formatting) only · **A2** formatting-only for all 26 · **A3** leave agents alone | **A1** |
| **W-B** | Javadoc | **B1** none anywhere (template Rule C strict) · **B2** class- and package-level javadoc on the port scaffolding (bucket B, Claude-authored) only, marked as port documentation; ported model code never gets AI javadoc · **B3** also on ported files | **B2** |
| **W-C** | Dead code | **C1** census + evidence list now, **removal only after the team says yes Monday** · **C2** remove now, gated · **C3** skip | **C1** |
| **W-D** | The 80 over-long lines left | **D1** classify all 80, wrap only what is token-preserving, publish the per-line reason list, accept the rest · **D2** also hand-wrap string literals (token changes, judgement commits) | **D1** |
| **W-E** | `order_check --provenance` mode | **E1** build it — restores the ability to diff formatted files against the AnyLogic export, which wave 1 knowingly gave up · **E2** skip | **E1** |
| **W-F** | Erik's compiler, convergence census | **F1** 1–2 h timebox: compare all 215 files his own tool emits against the `_alp` export and lux2 · **F2** skip (Monday note then reports only the existing 1-file spot check) | **F1** |

**Answer: GO — all six recommendations (A1 · B2 · C1 · D1 · E1 · F1).** Auke, 25 Jul 2026 22:45, in chat, in his own words: *"I am the boss here… I want you to finish everything… The PLAN only was for THE PROMPT. NOW WE GET THE NEXT STEP. Which is EXECUTE ONLY."* Together with the instruction to **use parallel agents**, to **check and store every finished part**, and to **set something up that restarts the run if it stalls**. This supersedes the withdrawal in revert `5abc65e` (which was a machine change — laptop to desktop — not a change of mind). Execution runs from [[Run plan — wave 2, unattended overnight]]; that note's §5 is the live state.

*Why the recommendations, in one line each:* A1 — the gates were built for exactly this, and the two scariest files stay untouched by reordering anyway (§4 U2); B2 — the template's own reasoning (an AI javadoc on a modeler's file is ambiguous evidence) applies only to ported code, not to code Claude wrote; C1 — a deletion is the one edit no diff can prove harmless to a reader, so the team ratifies the list first; D1 — the 80 survivors are almost all lines the template *refuses* to touch (strings we won't split, comments we won't edit); E1 — it is the "still the right fix" flagged in [[Readable Java template — Track C]] §11 and a direct trust deliverable for Erik; F1 — his tool already worked once, and "we exercised your own compiler across all 215 files" is a better Monday sentence than one spot check.

---

## 2. The measured starting position

**What wave 1 achieved** ([PR #41](https://github.com/Zenmo/lux2/pull/41), merge `c62baf6`, verified from outside its session): 138 files / 18,263 lines through the pipeline in three gated batches; tab-indented lines 5,924 → 0, trailing whitespace 2,088 → 0, mixed-indent files 104 → 0, double blank lines 158 → 0, over-long lines 1,343 → 80; `order_check` 210 compared / 210 passed; anchors bit-exact every batch; CI green on `main` after merge. The 10 trial files re-processed to **zero diff** — the pipeline has a fixed point (§4 U1 turns that into a CI check).

**What is still uncleaned, measured today on `317c645`:**

| Set | Files | Lines | Tab-indented lines | Lines > 100 chars (raw*) |
|---|---:|---:|---:|---:|
| 26 agent classes (A2 bucket) | 26 | 6,284 | 2,255 (in 12 of the 26) | 685 |
| 3 carve-outs (`J_AVGC_data`, `J_AssetsMetaData`, `J_EAFuelVehicle`) | 3 | 555 | 624 | 71 |
| 3 loader files held for Ate's #39 (`J_PBLUtil`, `J_RemainingTotals`, `J_RemainingTotalsManager`) | 3 | 752 | 259 | 146 |
| The formatted 138 (residue only) | 138 | 19,853 | 0 | **80** |

*\*raw = a tab counted as 1 column; the census (U0) re-measures at tab = 4 like the template did, so the agent numbers will read somewhat higher there. The 3,199 tab-indented lines across `energy.lux` sit in exactly 18 files — the 32 above plus `HeadlessLoader.java` (61 lines, bucket B — not formatter ground).*

**Two stale premises in Prompt 2, corrected against the evidence:**

1. **The held-back count is 6, not 15.** The brief said "15 deliberately-skipped files"; the LIVE board's 14:31 row said 3 + 3. The generated target list itself ([tools/format-targets-fullrun.txt](../../tools/format-targets-fullrun.txt), header lines 4–11) names them: 3 loader files held for Track F / PR #39, and 3 carve-outs with reasons (`J_AVGC_data` declared-different · `J_AssetsMetaData` claimed elsewhere · `J_EAFuelVehicle` changed by PR #22). No list anywhere supports "15" — the number closest to it is bucket-B loader-package files, which were never formatter targets. The board was right; the brief was wrong.
2. **The `anylogic-compiler` research already ran and worked.** Prompt 2 says it "was planned and never run"; the Track C session log (`Log-sessions\track-c.md`, §spike) records it done on 25 Jul 12:59–13:07: Erik's own tool converted `Zero_engine.alpx` into **215 `.java` files in ~8 minutes**, and the one file spot-checked (`DoubleCompare.java`) is **code-token-identical** to lux2's under the provenance verifier. What remains is the *census* (W-F), not the spike.

**Also checked today**: [PR #39](https://github.com/Zenmo/lux2/pull/39) is still **OPEN** (`gh pr view 39`, 25 Jul evening) — so the loader trio stays conditional (U5). And comment work is **not** re-claimed here: 95 descriptions + 74 URLs restored (PR #32), 135 of 135 plain classes comment-complete (PR #26); the 208 remaining comments sit on **unported** agent functions — that is porting work, not cleanup, and this plan does not touch it.

---

## 3. The frozen floor, restated as engineering

The full argument is [[Readable Java template — Track C]] §1; wave 2 inherits it unchanged. The four orders that are **part of the model's output, not its layout**:

- **F1 enum literal order** — `.ordinal()` is position (JLS §8.9.1); 2,068 `OL_*` references, two ordinal-keyed arrays; `OL_GridNodeType` carries a deliberate mid-insert the anchors cannot see. All 41 `OL_*` enums stay excluded, permanently.
- **F2 field-initializer order** — initializers run in textual order (JLS §12.5 step 4, §12.4.2 step 9). Only the proven static/instance partition is allowed; an initializer block freezes the whole field region.
- **F3 collection-creation order** — the codebase's own price tag: reordering 8 chargers once shifted production **4,835 → 3,539 MWh (−27%)**. Statement order is never touched by any tool in this plan; `google-java-format` is an AST-preserving pretty-printer and `order_check` compares every method's complete body token sequence to prove it per file.
- **F4 serial floating-point summation order** — IEEE 754 addition is not associative; the anchors are compared bit-exact precisely so a one-ULP change goes red.
- **F5 reflective member order** — the 5 agent files importing `java.lang.reflect` (`Actor`, `EnergyModel`, `GIS_Object`, `GridConnection`, `GridNode`) get **no member moves at all** under this plan, not even the static/instance partition (their field order feeds `getDeclaredFields`, which Jackson can follow).
- **F6** — the honest trade stands: methods move where a measurement licenses it; fields do not, and 4,835 → 3,539 MWh is the reason.

**Why the static check runs on every unit**: the anchors only see code that executes on the two demo datasets. `order_check.py` (550 lines, self-tested red and green) sees every enum sequence, field sequence, loop-call order and token multiset whether the path executes or not. Every wave-2 unit runs it pre/post; anchors and CI are the second and third instruments, never the only ones.

---

## 4. The units

Every unit ends the same way: gates green → `bash tools/gate-commit.sh` before any PR → PR → merge (self-merge on green per Q3, except where a teammate is named) → `bash tools/wait-for-ci.sh <pr>` before the word "done" — the A-18 rules apply to all of these, since every one starts after 25 Jul 17:45. Two-commit PRs are story-shaped, so they also run `bash tools/gate-chain.sh <tip>`. Every reported number names its sha.

### U0 — Census first (measurement, no edits) — always runs

Re-measure at tab = 4 what §2 measured raw; count javadoc-bearing vs bare public classes/methods per bucket (`tools\comment_census.py` + a read-only scan); list dead-code candidates **with the tool that found each**: unused imports (dry-run of the formatter's import fixer, diff counted), unused private members (reference scan; anything uncertain stays off the list), duplicated imports; classify each of the 80 over-long survivors (string / comment / annotation / other); confirm the 6 held-back names against `format-targets-fullrun.txt` and the [PR #41](https://github.com/Zenmo/lux2/pull/41) diff (132 changed files: 128 `.java` + the session log + 3 batch lists); confirm `J_AssetsMetaData`'s "claimed elsewhere" has expired (git history + open PRs). Output: one census section in the wave-2 log note, every number with its command.
**Gate**: none needed — read-only. **Done when**: every §2 number re-stated at tab = 4 with evidence. **AT ≈ 30–45 min** (parallel read-only helpers).

### U1 — The fixed-point CI check (the cleanup can never rot)

A fourth CI job next to `build` / `anchors` / `svelte-check` in [.github/workflows/ci.yml](../../.github/workflows/ci.yml): re-run the pipeline (`format_pipeline.py` stage 1 + stage 2) over the committed target lists and **require a clean git tree** — zero diff, or red. Feasible on a fresh runner: the gjf jar is not committed but downloaded on first use and verified against a pinned sha256 ([tools/format_pipeline.py:55-80](../../tools/format_pipeline.py)); the job needs temurin 25 (already the CI standard here) + python3 (present on ubuntu-latest). Measured tool cost is 6.6 s over 138 files, so job runtime is dominated by checkout + JDK setup (~2–3 min). The job is **path-filtered** to `backend/**`, `tools/**` and its own workflow file, so frontend PRs — plans 1 and 3's ground — never pay for it (§9).
**Standing rule this unit creates**: any PR that changes the pipeline tools or the target lists must contain the re-run output in the same PR, or this job goes red — that is the job working, not a nuisance; U3–U5 below are written to obey it.
**Gate**: red-proof (push a deliberate tab on a branch, watch the job fail, revert) + green on `main`. **Done when**: both colours shown, sha named. **AT ≈ 45–75 min** incl. two CI rounds.

### U2 — The 26 agent classes (W-A; the centrepiece)

26 files / 6,284 lines — the largest and ugliest files in the tree, deliberately deferred from wave 1 because they have no `_alp` Java twin to verify against. The safety story that replaces the missing twin is **self-difference**, and it already exists:

- **Commit 1 (mechanical)**: `google-java-format` only, all 26 files. Gate: `comment_verifier.py` **gate mode** per file (self-diff before/after, comments stripped, token-identical — the merge invariant of PR #18/#41; stage 1 changes no token, so it applies) + full anchors.
- **Commit 2 (judgement)**: `reorder_members.py` on **21 files only** — the 5 reflection-users are excluded from all member moves (F5, §3). Gate: `order_check.py` pre/post (enum sequences, field sequences, per-method complete body token sequence, token multiset) + full anchors.
- The two files that hold the collection-creation order that once cost **1,296 MWh** (`EnergyModel`, `GridConnection`) are both in the reflective 5 — so **the two scariest files get the gentlest treatment**: whitespace and wrapping only, statement order provably untouched (body token sequence compared per method), and their 413 + 547 tab-indented lines still go to zero.
- Encode the split in committed target lists (a stage-1-only list for the reflective 5), so U1's CI job enforces the same rule forever; `list_targets.py` grows the flag rather than hand-edits.
- Ships as **one PR, two commits**, Erik's own workflow — `gate-chain` proves both commits compile before it is opened.

**Done when**: `order_check` green on all treated files, anchors bit-exact, CI green on the pushed head, tab lines in agents 2,255 → 0. **AT ≈ 1–1.5 h** (tooling is seconds; anchors ~95 s–4.5 min per run; CI wait 3 m 11 s + 7 m 22 s measured).

### U3 — Fix the interface refusal, re-run the refused files

Wave 1 skipped a handful of interfaces on a false alarm: the member-name extractor returns `?` for `;`-terminated abstract methods ([tools/reorder_members.py:224](../../tools/reorder_members.py) and :307), so every abstract method looks like one overload group and the M3 refusal at :364 fires. It erred toward not touching the file — the right direction to be wrong in — but it is a known two-line fix. This unit: fix the extractor, add the case to the self-test, re-run the pipeline over the full target list, ship fix + re-run output in **one PR** (U1's standing rule).
**Gate**: self-test red/green, `order_check`, anchors, CI. **Done when**: refusal count for `;`-terminated methods is 0 and the fixed-point job is green. **AT ≈ 30–45 min.**

> **DONE — [PR #49](https://github.com/Zenmo/lux2/pull/49), merged `9934831`. The root cause named above is wrong; do not quote it.** The `?` from the name extractor is a symptom. The cause is the dead comment-skip at `reorder_members.py:170`, which probed the **masked** text for `//` — and `mask()` blanks every comment to spaces, so the branch could never be taken (measured on `I_ChargingRequest.java`: 0 comment markers in the masked body, 5 in the raw one). Every member preceded by a comment therefore read **package-private, non-static**: **546 of 3,389 members across 137 of 164 files**. Fixing `:224`/`:307` as this paragraph proposes would have removed the refusal *while sorting five public methods into the package-private bucket*. Evidence, the self-test red and green, and the 29-file re-run: [[U3]].

### U4 — The three carve-outs

`J_AVGC_data` (166 ln, declared-different — irrelevant to self-diff gates, and Track A is closed), `J_AssetsMetaData` (177 ln — census first confirms the "claimed elsewhere" has expired), `J_EAFuelVehicle` (212 ln — PR #22 merged; the "keep the `_alp` diff readable" reason is spent, and W-E restores that diffability anyway). Standard pipeline, target list extended in the same PR.
**Gate**: `order_check` + anchors + CI. **Done when**: their 624 tab lines → 0. **AT ≈ 20–30 min.**

### U5 — The loader trio — CONDITIONAL: only after Ate merges #39

`J_PBLUtil`, `J_RemainingTotals`, `J_RemainingTotalsManager` (752 lines, 259 tab lines): scheduled **after [PR #39](https://github.com/Zenmo/lux2/pull/39) merges, never before** — the hold exists so Ate's diff stays clean, and it stays until *he* merges (hands-off list, §7). The trigger is his merge, not a date; no one asks Auke again. Then: `list_targets.py` HELD_DIRS rule lifted for these three, standard pipeline, list + files in one PR.
**Gate**: `order_check` + anchors + CI. **AT ≈ 20–30 min** whenever the condition fires.

### U6 — The over-long tail (W-D)

The 80 survivors in the formatted set are expected to be almost entirely lines the template refuses to touch (trial evidence: strings we won't split, comments we won't edit). U0 classifies all 80; this unit wraps only what is token-preserving, and publishes the per-line reason list for the rest — "80 remaining, here is why, line by line" is a stronger Monday sentence than 80 → 60 by silent judgement edits. Under D2 (not recommended) string rewrites would be separate judgement commits gated by compile + anchors + explicit listing.
**Done when**: every one of the 80 carries a reason or a fix. **AT ≈ 20–30 min** (D1).

### U7 — Javadoc on the scaffolding (W-B, option B2)

Class- and package-level javadoc on bucket B (27 files / 11,445 lines — `HeadlessLoader`, `SliderCatalog`, `SliderEffects`, `RapidRunSerializer`, `CatalogServer`, …), **information-bearing only, never boilerplate**, each marked as port documentation so no one mistakes it for AnyLogic-era text. Ported model code gets **no** AI javadoc under any option except B3 — template Rule C's reasoning (an AI-written javadoc on a modeler's file is indistinguishable from a modeler's, and that ambiguity is worse than a missing comment) is respected, and Erik's caveat is about *reformatting* Claude's code, which this is not. This is the one unit that is judgement work end to end → its own PR, flagged for Erik's async read.
**Sequencing note (§9)**: if plan 1's execution chooses to serve its dummy data through these same catalog/server files, U7 runs *after* those units land, or skips the claimed files — comment-only diffs rebase trivially, but the ordering avoids even that.
**Gate**: compile + anchors (comments can't move numbers, but the gate is cheap) + CI. **AT ≈ 2–3 h.**

### U8 — Dead code: **DELETE, authorised by Auke 25 Jul 23:30** (W-C overridden from C1 to "do it")

> **Auke's word, verbatim: "do it".** Given after the hazard was measured rather than asserted (see the addendum below), and after he said plainly that *"everything we do not do has real and significant cost — being overly careful is probably very disappointing and does real harm."* The Monday-ratification gate is withdrawn; the team hears what was done, not what was proposed.
>
> **Then the scope collapsed, measured 25 Jul 23:28 on `c3aef53`.** `google-java-format` removes unused imports by default and the pipeline does **not** pass `--skip-removing-unused-imports`, so the formatter already deletes them. Cross-checked against the wave-1 target list:
> - unused imports **inside** the already-formatted 138 files: **0** — an independent confirmation of wave 1's fixed point;
> - unused imports **outside** it: **all 37**, in exactly 22 never-formatted files — **19 of them are agent classes (34 imports), 3 are the carve-outs (3 imports)**.
>
> **So the import half of U8 needs no work and no PR at all: U2 delivers 34 of the 37 and U4 delivers the other 3, for free, as a side effect of formatting.** What is left as real deletion work is the **31 unreferenced private members**, of which **0 sit in the five reflection files**. U8 therefore runs **after the formatter lane** (U2 → U3 → U4 → U6), because every file it would touch is being rewritten by one of them tonight; it is a queue position, not a permission gate.

> **Provenance correction, 25 Jul 23:10, on Auke's challenge.** The "team says yes" gate is **not a team requirement and never was**. It entered as an *example* of a lettered question in [[Prompt 2 — plan AnyLogic cleanup wave 2]] item 8, written by Fable; Fable then made it letter W-C and recommended C1; Auke's "go" took the recommendation. A grep of the whole vault for `team ratif|team says yes|team's yes|ratification|ratify` finds **no record of Erik or Ate ever asking to approve deletions** — every other hit concerns the *self-merge* deviation, which [[Monday debrief — input for Fable]] §6.1 itself frames as *Auke's* decision put up for ratification, not an AI's.
> **What the team did decide** ([[Strategy — LUX v2]] iron rules, 23 Jul): rule 1 covers *behaviour* (bug-compatible until Erik/Ate rule per case); rule 5 splits governance — "frontend/API/**tooling**: AI builds fast, gates catch errors. **Engine: review-gated**". Applied to U8's three candidate classes: **unused and duplicate imports are not covered at all** (inert per JLS 7.5, no behaviour, no ordering — the fast lane), and only **deleting a private member from an engine file** touches rule 5, where Ate is code owner.
> **The real hazard is physics, not governance**: the five `java.lang.reflect` files (`Actor`, `EnergyModel`, `GIS_Object`, `GridConnection`, `GridNode`) are walked by Jackson via `getDeclaredFields`, so a private field there can have zero call sites and still be load-bearing — and the anchors, which only see executed paths, would not catch it. Separately, `order_check`'s token-multiset check is red on any deletion by construction. Both are answered by one rule, not by a meeting: **no private-member deletion in those five files, imports only.**
>
> **Then the hazard was measured, 25 Jul 23:20 on `e6f6aa0`** (quick heuristic scan over `backend/merged/src/main/java/energy/lux`, 245 files — *an estimate, not U0's thorough census*): **37 unused single imports across 22 files, 0 duplicate imports, 0 wildcard imports**; **31 unused-looking private members across 27 files out of 1,015 declared**. **The number of those 31 that sit inside one of the five reflection files is 0.** So the whole of U8 is **68 lines** in ~50,000, and its one genuine failure mode — a reflectively-serialised field with no call sites silently vanishing from a chart — **has no instances in this tree**. That reduces the deletion job to: cross out 37 unused imports (the compiler proves each one instantly — delete a needed import and the build refuses in seconds) and 31 unreferenced private members outside the reflective five. Nothing here participates in the arithmetic, so no anchor can move; the worst credible failure is a number stopping being *shown*, which is visible on screen and one `git revert` away.

U0 produces the candidate list with per-item evidence (tool + count + call sites). The list goes into the Monday debrief; **removal is a separate PR only after the team says yes** — deletions are the one thing a diff cannot prove harmless to a reader, so the team's yes is the gate that matters. Known candidates going in: unused imports in the untreated files (the formatted 138 should have none by construction — U0 verifies via the fixed point), plus whatever the member scan finds. `zeroPackage`'s commented-out alternative implementations stay untouched (team-authored, bucket D — their call entirely).
**Gate (removal PR)**: compile + `order_check` token-multiset consciously expected-red on deletions and therefore replaced per file by an explicit per-deletion evidence line + anchors + CI + the team's written yes. **AT**: census slice inside U0; removal PR ≈ 1–2 h depending on list length.

### U9 — Compiler convergence census (W-F)

Timebox 1–2 h. Re-run Erik's `anylogic-compiler` (jars from the local AnyLogic 8.9 install, nothing committed — same as the spike), then batch-compare all **215** emitted files: (a) against the `_alp\Classes` export with `comment_verifier.py` provenance mode — both sides unformatted, so the comparison is fair; (b) against lux2 via the pre-format blobs at `c62baf6^`, since the formatted working tree no longer token-matches by design (or via W-E's order-insensitive mode if it lands first). Output: a convergence table — identical / qualifier-rule / different, with names.
**Monday sentence if it converges**: "your own compiler and our port agree on N of 215 files — different route, same Java." **If it doesn't**: "your compiler and the port disagree on these named files; here is the first divergence in each" — still a gift, arguably a bigger one. Also carried to Erik either way: his tool emits single-type imports where the template deliberately keeps AnyLogic's wildcard prelude (S4) — if the toolchain ever moves to his compiler, that deviation should be revisited.
**AT ≈ 1–2 h**, hard timebox.

### U10 — `order_check --provenance` mode (W-E)

The one thing wave 1 knowingly gave up: formatted files no longer token-stream-match their `_alp` originals (measured: identical 118 → 108 after the trial alone). `order_check.py` already compares per-method bodies keyed by name+arity — member-order-insensitive by construction — so giving it a `--provenance` mode restores "this formatted file still contains exactly the export's code" as a checkable claim. Self-tested red (inject a token into one method) and green (a reformatted-but-identical pair).
**Done when**: the mode reproduces ≥ the old 118-identical set on formatted files, count stated with sha. **AT ≈ 1–1.5 h.**

### U11 — The Monday package for Erik

Fable assembles the paste-ready before/after table: wave-1 numbers (from §2, already verified), wave-2 numbers (from the units above, each with its sha), the honest not-touched list — 41 enums (F1, permanent), `zeroPackage` (the team's call, stated in [[Format provenance — Track C]]), bucket B not *reformatted* (Erik's caveat, verbatim), the 208 comments that are unported functionality rather than missing comments, and the 80-line tail with reasons. Plus the U9 convergence table and the U8 dead-code list as its decision item. Lands as a section in the existing Monday debrief material — no new meeting, no new Auke touchpoint.
**AT ≈ 30–45 min.**

---

## 5. Sizes and schedule

| Unit | What | AT | Waits on |
|---|---|---|---|
| U0 | census | 30–45 min | go |
| U1 | fixed-point CI job | 45–75 min | go |
| U2 | 26 agent classes | 1–1.5 h | go (W-A) |
| U3 | interface-refusal fix + re-run | 30–45 min | go |
| U4 | 3 carve-outs | 20–30 min | U0 (the `J_AssetsMetaData` check) |
| U5 | loader trio | 20–30 min | **Ate merges #39** |
| U6 | over-long tail | 20–30 min | U0 (W-D) |
| U7 | scaffolding javadoc | 2–3 h | go (W-B) |
| U8 | dead code | census in U0 + 1–2 h removal | **team yes on Monday** (W-C) |
| U9 | compiler convergence census | 1–2 h | go (W-F) |
| U10 | provenance mode | 1–1.5 h | go (W-E) |
| U11 | Monday package | 30–45 min | the units above |
| **Total** | | **≈ 10–16 h AT** (core without W-B/W-C removal ≈ 7–11 h) | |

**Wall time** (lead time is a property of the waiting rhythm, not the work): with the standing ≤ 2-concurrent-anchor-run RAM rule, two lanes run side by side — an anchor lane (U2 → U3 → U4 → U6, ≈ 2.5–3.5 h) and a no-anchor lane (U0 → U1 → U9 → U10, ≈ 3.5–6 h), with U7 as a third, gate-free doc lane (2–3 h) — so **everything unconditional lands in ≈ 4–6 h of wall clock**: a go on Sunday morning means done Sunday afternoon, U11 Sunday evening, Erik reads Monday. U5 adds ~30 min whenever Ate merges; U8's removal PR adds 1–2 h on Tuesday if Monday says yes. **HT: Auke ≈ 5 min** (the §1 reply); Erik's async review Monday is his own pace; nothing here books a meeting.

*This plan itself: ≈ 1.5 h AT (reading the six required sources, 9 fresh measurements, writing), 25 Jul evening.*

---

## 6. Execution discipline (inherited, restated so the units can be audited against it)

- Builders work in isolated worktrees; never the shared checkout; surgical `git add` by filename; commit and merge promptly, never left hanging.
- Every unit: gates green on the branch → `gate-commit.sh` (proves the *committed* tree) → PR → `wait-for-ci.sh` on the pushed head before "done" — because PR #39 taught us a green desk proves nothing about the commit. Two-commit PRs additionally run `gate-chain.sh`.
- Nothing merges red; red on `main` = revert first, debate after.
- Every number names its sha; "12/12 green" without one is not a measurement.
- Fable conducts and writes the judgement pieces (U11, the U8 list's framing); Opus sessions build (U1–U7, U9, U10); helper agents are read-only and never run git.

## 7. Hands-off list (identical in all four prompts — respected here as follows)

- **[PR #42](https://github.com/Zenmo/lux2/pull/42) is Auke's own — hands off entirely.** No unit touches the frontend at all.
- **[PR #39](https://github.com/Zenmo/lux2/pull/39) and its loader files are Ate's to merge.** U5 is scheduled strictly *after* his merge, triggered by it, never before it — and nothing else in this plan enters `energy\lux\loader`'s A3 files or his announced data-records ground.
- Issues #4, #9, #10, #13 are Ate's ground; #1, #2, #3, #5, #7 are Erik's design ground — this plan builds nothing on any of them; U9's import-style observation reaches Erik as a note, not a change.
- **No engine number moves.** The frozen floor F1–F6 (§3) never moves; every unit is layout, tooling, documentation or measurement; bug-compatible behaviour stands until the team rules otherwise (behaviour changes only via a lettered A-04 dossier answer).

## 8. What could still go wrong, said out loud

- **The agents have no external twin** — their safety is self-difference (gate-mode verifier, `order_check`) plus anchors, not comparison to the export. That is the same invariant PR #41 merged 138 files on, but it is honest to say the agents lean on it harder.
- **Anchors are blind to unexecuted paths** — which is exactly why `order_check` runs on every unit and why the reflective 5 get no member moves at all.
- **`J_AssetsMetaData`'s "claimed elsewhere"** may still be live; U0 checks before U4 touches it — if the claim stands, the file stays out and the plan says so rather than colliding.
- **CI round trips dominate wall time** (compile 3 m 11 s, anchors 7 m 22 s measured); the schedule in §5 already prices them in; no unit is "done" before its pushed head is green.

## 9. Interference with plans 1 and 3 (added 25 Jul late evening, on Auke's question)

Checked against the actual scopes: [[Prompt 1 — plan the GUI proven complete (dummy data declared)]] (plan note not yet written), and [[Plan — visual redesign of the five screens]] (exists; its own §hands-off states "frontend-only plan; anything needing backend goes to Prompt 4's list").

**File overlap is zero by construction, except two named seams.** Wave 2 writes backend Java, `tools\`, `ci.yml` and vault notes — it touches **no frontend file at all**, so `labels.ts`, `ControlPanel.svelte`, every plan-3 unit, and Auke's own [PR #42](https://github.com/Zenmo/lux2/pull/42) are physically out of reach. Conversely, no plan-1/3 unit edits the 26 agent files U2 rewrites (plan 1 explicitly defers the 6 unported engine modules to Prompt 4). The two seams:

1. **`.github\workflows\ci.yml`** — U1 adds a job there; plan 3 measured the existing jobs but changes nothing in them; plan 1 has no stated CI change. Worst case: one trivial single-file merge.
2. **Bucket B catalog/server files** — only exists if plan 1 chooses to serve dummy data server-side *and* W-B = B2 puts javadoc in the same files. Mitigation is written into U7: it runs after plan-1's backend units, or skips claimed files. If W-B = B1 or the dummy data is frontend-committed, the seam vanishes.

**The real interference is shared budgets, and it is small:**

- **Anchor lanes** (standing rule: ≤ 2 concurrent anchor-gated runs): wave 2 occupies one lane ≈ 2.5–3.5 h. Plan 3 needs zero anchor runs; plan 1 needs them only for backend-touching units. On a shared execution day the worst case is queuing — **≈ 1–2 h extra lead time, no extra AT**.
- **CI minutes per PR**: the U1 job is path-filtered away from frontend PRs (see U1), so plans 1/3 pay nothing for it; their PRs already carry the ~6.5 min anchors job either way (plan 3's own measurement, run 30162706431).
- **Merge traffic on `main`**: disjoint files make rebases mechanical; the prompt-commit mandate exists for exactly this.

**One hazard deliberately handed to Prompt 4, not plans 1/3**: U2's large-diff rewrite of the agent files makes *future upstream `zero_engine` ports* into those files rebase across a formatting boundary — sequence such ports before U2 or check them across it with U10's provenance mode. That is master-list ground; neither plan 1 nor plan 3 ports engine modules.

**Monday is complementary, not competing**: wave 2 gives Erik backend diffs to read; plans 1/3 give the demo something to show. Whether dummy data may appear in the demo is plan 1's lettered question and is unaffected by anything here.

*Assessment (opinion, marked as such): executing wave 2 does not need to wait for plans 1 or 3, nor they for it — run wave 2's anchor lane beside their frontend lanes; the only ordering rules worth keeping are the two written into U1 and U7.*

## 10. Should this job run on the laptop? (corrected 25 Jul late evening)

*This replaces an earlier version of this section that used the weekend's 45-minute worker-loss incident as a laptop risk. That was wrong: the incident was a **process restart on the desktop** (marathon plan, Sat ~14:20) and had nothing to do with a laptop or with sleep. The misattribution was Fable's.*

**The simple picture.** The laptop is a second pair of hands, and it is about **30% slower than the desktop** (Auke, 25 Jul). So the job itself gets *slower* there — the anchor lane of ~2.5–3.5 h becomes ~3–4.5 h — but every hour it runs on the laptop is an hour the desktop is free for other work.

**So the whole answer hangs on one question: would the desktop otherwise be busy?**

- **Desktop busy** (plans 1/3 executing there, or Auke using it himself) → **yes, outsource**: the job costs ~1 h more on the clock, and buys ~2.5–3.5 h of freed desktop time.
- **Desktop idle** → **no**: outsourcing then only makes the job ~1 h slower, for nothing.

**Two units cannot move either way**: U9 needs the AnyLogic 8.9.6 install + licence that exists only on machine 1, and U10's `_alp` test files are only in machine 1's `lux-refactor` tree (the laptop got just the 3.2 MB fixture). Both are anchor-free and small (~2–3.5 h together), so they sit on the desktop without being in anyone's way.

**Practical, if outsourced**: laptop plugged in with sleep off while it works (a sleeping machine pauses its sessions — a general property, no incident behind it), one anchor-gated session at a time on its 16 GB ([[Machine 2 setup]] step 9), and the first anchor run there gets timed and written down — the 30% is the machine's overall speed, not a measured anchor number.
