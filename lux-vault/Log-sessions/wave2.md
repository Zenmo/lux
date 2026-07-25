# Wave 2 — session log (AnyLogic cleanup, machine 2)

*Execution log for [[Plan - AnyLogic cleanup wave 2]]. Auke's go: 25 Jul evening, all six letters on their recommendation. Running on the **laptop**, so §10's machine-1-only units cannot run here. Every number names the sha it was measured on and the command that produced it.*

**Instruments available here, stated once.** `gh` is not logged in on this machine (card A-22), so there are **no PRs and no CI verdicts from here**. Each unit is instead gated with the exact commands CI runs — `:merged:compileJava`, `:merged:compileTestJava` (CI's `build` job) and `:merged:test` (CI's `anchors` job) — plus `tools\gate-commit.sh`, which compiles the tree *as committed* in a throwaway worktree. Where this log says green, it says which instrument produced it. **CI's own verdict on these commits is unread.**

**Baseline before anything changed**, `bd0f63a`: `backend\gradlew.bat :merged:test` → **BUILD SUCCESSFUL in 2m 58s**, exit 0, all anchors bit-exact (BUSINESSPARK consumed 47786.55129723124, produced 37983.879497671085 — the values CI pins).

---

## U0 — Census (measurement, no edits)

Instrument: **`tools\census_wave2.py`** (committed with this note; read-only, re-runnable). Buckets are derived from the tree plus the committed target list, **not** from the AnyLogic export — see the machine constraint below.

| Bucket | Files | Lines | Tab-indented | Trailing WS | >100 cols | Dup imports | Unused-import candidates |
|---|---:|---:|---:|---:|---:|---:|---:|
| agents | 28 | 6,342 | 2,255 | 277 | 774 | 0 | 34 |
| carve-outs | 3 | 832 | 687 | 64 | 76 | 0 | 3 |
| held (Ate's #39) | 3 | 752 | 398 | 0 | 168 | 0 | 0 |
| formatted (wave 1) | 138 | 19,853 | **91** | 0 | **80** | 0 | 0 |
| OL_* enums (frozen F1) | 41 | 525 | 0 | 0 | 29 | 0 | 0 |
| scaffold | 36 | 13,947 | 63 | 40 | 3,389 | 9 | 0 |

Over-long lines by kind (tab = 4 columns): **formatted = 52 string / 28 comment / 0 other** — *none of the 80 survivors is genuinely long code*, which is what W-D/D1 assumed. Agents = 45 string / 284 comment / 445 other.

**The reflective 5 are confirmed from the source itself** — `Actor`, `EnergyModel`, `GIS_Object`, `GridConnection`, `GridNode` import `java.lang.reflect`. That is a stronger criterion than a directory listing on another machine, and it is what F5 keys on.

### Three corrections to the plan's §2, each measured on `bd0f63a`

1. **The agent bucket is 28 files / 6,342 lines, not 26 / 6,284.** All 28 date from the initial commit `ed7021e`, so none was added since. The tab-indent figure the plan gives for this bucket — **2,255 in 12 files — reproduces exactly**, and so do the reflective 5, which is strong evidence it is the same set and only the count is off. *The 2-file gap cannot be closed on this machine*: the count of 26 comes from the `_alp/Agents` directory listing, and that export is on machine 1 only.
2. **The carve-out row is stale.** The plan says 3 files / 555 lines / 624 tab-indented — impossible on its face, since a 555-line set cannot hold 624 tab-indented lines. Measured: **832 lines** (J_AssetsMetaData 177, J_AVGC_data 443, J_EAFuelVehicle 212); the 624 tab figure is the current one. U4's real size is 832 lines / 687 tab lines / 76 over-long.
3. **The 138 formatted files still hold 91 tab-indented lines — and that is not a regression.** Zero lines *start* with a tab, so wave 1's "5,924 → 0" claim holds for code. All **91 are inside `/* */` block comments** (16 files, e.g. [J_AccumulatorMap.java:179](../../backend/merged/src/main/java/energy/lux/model/J_AccumulatorMap.java)) — commented-out code that google-java-format refuses to touch by design. Independently confirmed twice.

### How the census was checked

Six audit agents re-measured each claim with their own scanners, each followed by a second agent whose brief was to **refute** it. Confirmed: the 91-tab finding (including "0 of 91 is live code"), the 28-file agent bucket, the unused-import candidate counts, the carve-out correction. **Corrected by the audit**: the javadoc counts and the over-long *kind* split — the first version of `census_wave2.py` classified lines with `strip().startswith(...)` tests, which mis-handles a `//` inside a string and a `"` inside a comment. It now uses a real per-line scan (`split_line`). The bucket totals were confirmed exactly in every case.

**Still divergent, stated rather than hidden**: for the scaffold bucket this census counts **139 documented / 75 undocumented** public declarations; the auditor's lexer counted 124/59. The difference is what counts as a "declaration" (this tool counts any `public`/`protected` at brace depth ≤ 1, including fields). U7 should settle the definition before it uses either number as a target.

---

## U3 — The interface refusal — `2995ba8`

**The plan called this "a known two-line fix" to the member-name extractor. It was three defects, and the extractor was the smaller one.**

1. **Comments were hiding modifiers.** `mask()` blanks every comment to spaces, so the comment-skip test at `reorder_members.py:170` — which looked for `//` or `/*` in the **masked** text — could never fire. The modifier scan then began *inside* the blanked comment and matched no word, so **every member preceded by a comment was recorded as package-private and non-static**. That, not the name extractor, is what fired the 4 spurious M3 refusals: their commented `public` methods ranked 5, their uncommented ones ranked 3.
2. **`;`-terminated methods had no name.** `_field_names()` needs a `=`, `;` or `,`, so `double getLeaveTime_h()` yielded `"?"` — and a signature containing a comma yielded a **parameter** name (measured: `powerFraction_fr`, `forecastStartTime_h`). Every abstract method collapsed into one overload group called `?`.
3. **Trailing comments became a phantom field.** Comments after the last member fell to the `"field"` fallback at `:310`, and a comment-only field ranks *above* public methods — a reorder would have hoisted a comment blob to the top of the type. `order_check` strips comments, so **it would not have caught this**. Fixing defect 1 turns the case into an orphan refusal instead.

**Red and green from one suite**: `reorder_members.py` had no self-test; it has one now (`--self-test`, 13 checks). **8 of 13 fail** against the tool exactly as it stood at `bd0f63a` (the new suite grafted onto the old file so it cannot pass by accident); **13 of 13 pass** after the fix.

**Measured effect over the 138 formatted files (dry run — no `.java` file changed by this commit)**: reorder candidates **1 → 25** (1,355 lines would move), already-in-order 137 → 112, spurious M3 refusals **4 → 0**, remaining refusals 1 (`I_HeatingAsset`, trailing comment, safe). Gate: `tools\gate-commit.sh` **green on `1a479e6` in 5 s**.

**A claim withdrawn.** Earlier in this session `DoubleCompare.java` appeared to have drifted out of template order, which looked like evidence that wave 1's fixed point had rotted. It had not — the appearance was defect 1. With the fix it reads as already in order.

---

## Machine constraints found while executing (beyond the plan's §10)

§10 named two machine-1-only units (U9 needs the AnyLogic licence, U10 needs the `_alp` test data). A third turned up:

- **`tools\list_targets.py` refuses to run without the `_alp` export** ([list_targets.py:57](../../tools/list_targets.py)) — and that is the tool that both generates the target lists *and* defines which files count as agent classes. So the "regenerate the list" steps inside **U2 and U4 cannot be done on this machine**; the census derives the buckets from the committed target list instead and says so in its own docstring.
- **31.4 GB RAM here**, not the 16 GB §10 and [[Machine 2 setup]] step 9 assume — so the "one anchor-gated session at a time" rule is not binding on this machine. A full `:merged:test` peaks at 0.76 GB in use.

## Still to do

U2 (agents), U4 (carve-outs), U6 (over-long tail), U7 (javadoc), U8 (dead-code list) — all runnable here. **U5** waits on Ate merging [#39](https://github.com/Zenmo/lux2/pull/39). **U9 and U10** need machine 1. Applying the 25-file re-run that U3's fix unlocks is its own gated unit, not yet done.
