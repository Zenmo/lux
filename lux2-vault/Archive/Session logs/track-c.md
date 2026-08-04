# Track C — the formatter that must astound Erik (issue #12)

*Session log. Deliverables: [[Readable Java template — Track C]] (C1), [[Format provenance — Track C]] (C2), [PR #34](https://github.com/Zenmo/lux2/pull/34) (C3 trial, merged), **the full run — §Full run below, 138 files, 14 min** (C4), and the `anylogic-compiler` spike.*

## Track C, closed — the whole set, both passes

| | trial (PR #34) | full run (3 batches) | **total** |
|---|---:|---:|---:|
| files formatted | 10 | 138 (incl. the 10, unchanged) | **138** |
| tab-indented lines removed | 1,198 | 5,924 | **7,122 → 0** |
| trailing-whitespace lines removed | 331 | 2,088 | **2,419 → 0** |
| lines over 100 columns | 229 → 17 | 1,343 → 80 | **1,572 → 97** |
| runs of 2+ blank lines | 25 → 0 | 158 → 0 | **183 → 0** |
| files mixing tabs *and* spaces | 5 | 104 | **109 → 0** |
| lines | 2,550 → 2,952 | 18,263 → 19,853 | **17,861 → 19,853 (+11%)** |
| `order_check` | 10/10 | 138/138 | **148/148 GREEN** |
| anchors | bit-exact | bit-exact ×3 batches | **bit-exact throughout** |

**Wall time of the full run: 14 minutes** (worktree 15:51 → batch 3 committed 16:05), against a **45–60 min** projection and the marathon plan's original **3–5 h**.

## Headline numbers

| | |
|---|---|
| Template | 12 sections, frozen floor F1–F6, 8 declared deviations from the canon, each argued |
| Provenance | all **265** backend `.java` files classified; AnyLogic-derived **211 files / 25,959 lines = 66%** of backend Java by line |
| Trial | **10 files**, 2,550 → 2,952 lines, **+471/−465** on the reordering commit |
| tab-indented lines | **1,198 → 0** |
| trailing-whitespace lines | **331 → 0** |
| lines over 100 columns | **229 → 17** (all string literals we refuse to split or comments we refuse to edit) |
| runs of 2+ blank lines | **25 → 0** |
| `order_check.py` | **10/10 GREEN** end-to-end; `--self-test` **10/10**; real-file red-check **3/3 RED** |
| `:merged:test` | **BUILD SUCCESSFUL 4m 31s, 12 tests, 0 failures** |
| anchors | BP `47786.55129723124` / `37983.879497671085` · WW `16923.768896245` / `4797.0246915259695` — bit-exact |
| PR | **#34 merged** (self-merge on green, per Q3) |
| compiler spike | **WORKED** — Erik's own tool converted `Zero_engine.alpx` to **215 `.java` files** |
| session AT | ~1 h 55 min (12:35 → 14:29), including one process restart |

## C1 — the template

`lux2-vault\Plans\Readable Java template - Track C.md`. Grounded in Google Java Style (18 numbered sections cited), *Effective Java* 3rd ed. (9 items by number), Fowler's *Refactoring* 2nd ed., the JLS (§7.5, §8.3.3, §8.9.1, §12.4.2, §12.5, §15.18.2), JEP 306 and Goldberg (1991).

The part that is not taste is **§1, the frozen floor**, stated as engineering:

- **F1 enum literal order** — `OL_GridNodeType` carries a deliberate mid-insert matching upstream (PR #23) and **neither demo database contains a row with a shifted literal**, so green anchors cannot see a reorder of it in either direction. 2,068 `OL_*` references in the backend; two `values()`-sized arrays.
- **F2 field-initializer order** — JLS §12.5 step 4 and §12.4.2 step 9. One declared relaxation, with its proof: hoisting statics above instance fields is semantics-preserving because the two are disjoint initialization phases.
- **F3 collection-creation order** — the codebase's own price tag: **reordering 8 chargers shifted production 4,835 → 3,539 MWh, 27% of the annual total.**
- **F4 serial FP summation** — IEEE 754 addition is not associative; JEP 306 makes it deterministic, hence measurable, hence bit-exact anchors.
- **F5 reflective member order** — measured: every AnyLogic-derived type carries `@JsonAutoDetect(getterVisibility = NONE)`, so JSON property order comes from **field** order (frozen), not method order; and the results path builds its JSON explicitly anyway. **That measurement is what licenses method reordering** — it is not assumed, and it is re-checked when the serialisation path changes.
- **F6** — the honest trade stated out loud: Erik asked for properties *and* methods; he gets methods, with a reason, and not properties, with a number.

Deliberate deviations from the canon, each argued rather than waved through: wildcard imports stay (byte-level traceability to the `_alp` export), the `f_`/`v_`/`p_`/`J_`/`OL_` prefixes stay (**the modelers' vocabulary** — 2,290 `J_`, 2,068 `OL_`, 2,008 `v_`, 1,817 `p_`, 1,640 `f_`; plus 5,179 `_kW` / 1,370 `_kWh` / 974 `_MWh` / 815 `_fr` unit suffixes, which are *better* than the guide on the axis that matters for a physics model), and comment text is never edited (Fowler calls comments a smell; here they are the only written record of why a coefficient is what it is).

## C2 — the provenance note

`lux2-vault\Plans\Format provenance - Track C.md`. Git blame alone would have been wrong: **255 of the 265 files arrived in one commit** (`ed7021e`, Erik importing the finished lux-refactor port). Provenance is therefore established against the AnyLogic exports on disk and the port's own codemod scripts.

| Bucket | Files | Lines | Formatter |
|---|---:|---:|---|
| A1 engine `_alp/Classes` → codemod | 138 | 17,643 | fair game |
| A3 loader `_alp/Classes` → codemod | 6 | 1,507 | fair game (3 held for Track F) |
| A2 engine `_alp/Agents` → `extract_agents.py` | 26 | 6,284 | deferred to pass 2 |
| A4 `.alpx` OptionLists → `OL_*` | 41 | 525 | excluded (F1) |
| B port scaffolding | 27 | 11,445 | excluded — Claude's code |
| C AnyLogic API stubs | 12 | 357 | excluded — Claude's code |
| D `zeroPackage` (modelers' library) | 6 | 994 | excluded — team-authored |
| E lux2-era tests | 9 | 593 | excluded — new-build |
| | **265** | **39,348** | |

Comment verifier re-run at the start of the session: **118 identical / 18 qualifier-rule / 2 different** (was 119/18/1 at Phase 0 — `J_EAFuelVehicle` moved out of "identical" because PR #22 ported upstream into it that afternoon; the verifier noticing within hours is the point of having it).

## C3 — the trial (PR #34, merged)

Erik's 2-commit workflow, verbatim:

- **commit 1** `google-java-format 1.28.0` only — an AST-preserving pretty-printer, so a reviewer can skip every line.
- **commit 2** `tools/reorder_members.py` (template §3 and nothing else) + a renormalising gjf pass — **the only commit with judgement in it**.

**Stage 1a, discovered on contact:** 5 of the 10 files (and **58 of the 138** in the full set) have a **non-contiguous import block** that google-java-format refuses to touch at all. The codemod prepends AnyLogic's auto-import prelude at the top; the exported class carries more imports further down — and the class javadoc is stranded *above* that second block, so **the class has no doc comment attached to it**. Hoisting the imports into one block is inert (JLS §7.5) and puts 58 stranded javadocs back on their class. That is a defect nobody had noticed, found by running a real formatter over the code.

**Two bugs in my own gate, found by red-checking on real files rather than only on the synthetic sample.** Both fixed before any reordering was committed, both now pinned by self-test cases:

1. The annotation skipper consumed any run of identifiers, so after `@JsonIgnoreType` it swallowed `public class ZeroTimeSeries implements Serializable`. The walker found no type and **every check passed vacuously**. A file that yields no type is now reported as a *failure*.
2. Loop call order was compared on **bare** method names, so swapping `ds_loadDurationCurveDaytime_kW.add(...)` with `ds_loadDurationCurveNighttime_kW.add(...)` inside a loop passed. Call names are now qualified with their receiver, and the per-method comparison is the **complete body token sequence**.

Neither would have been caught by the synthetic self-test. That is the argument for red-checking a gate against real code — and it is worth saying to Erik plainly: the first version of the safety net had a hole in it, the red-check found it, and the reordering only shipped afterwards.

**Tooling committed** (all reruns mechanically):

| File | What |
|---|---|
| `tools\order_check.py` | the static gate the anchors cannot be — enum sequences, field-initializer order (static/instance as separate sequences), complete body token sequence per method, qualified loop-call order, whole-file token multiset; `--self-test` = 10-case red-check |
| `tools\reorder_members.py` | template §3 only, four refusal conditions, member-multiset safety net |
| `tools\format_pipeline.py` | the pipeline, pinned: gjf 1.28.0 + sha256, 5 `--add-exports` (mandatory on JDK 16+), `--skip-reflowing-long-strings` |
| `tools\format-targets.txt` | **the scope, as a file** — the pipeline never globs, so the caveats are enforced by the tool, not by care |
| `tools\format-targets-fullrun.txt` | generated by `tools\list_targets.py`, not hand-typed |

## C4 — full-run plan line

**Measured per-file cost, trial (10 files, 2,540 lines in):**

| Step | Total | Per file |
|---|---:|---:|
| stage 1a import normalisation | <0.1 s | negligible |
| stage 1 google-java-format | 0.8 s | 0.08 s |
| stage 2 `reorder_members.py` | 0.6 s | 0.06 s |
| stage 2 gjf renormalisation | 1.4 s | 0.14 s |
| **tool time, end to end** | **2.8 s** | **0.28 s** |
| `order_check.py` (both stages) | ~4 s | 0.4 s |
| `:merged:test` gate | 1m 35s – 4m 31s | **per run, not per file** |

**Projection for the full run — 128 files / ~15,300 lines remaining** (138 in scope, 10 done):

| | |
|---|---|
| tool time | **~36 s** |
| order check | **~50 s** |
| gate runs | the dominant cost. **3 batched merges** (≈45 files each) × ~4 min = **~12 min**, plus CI |
| compile-fix headroom | the trial needed none; budget 30 min for refusals and any file the reorderer declines |
| **total AT, full run** | **~45–60 min**, not the 3–5 h the plan estimated |

The estimate in the marathon plan (3–5 h for the full run) was set before the pipeline existed. It is **5–7× too high**: the work is 36 seconds of tooling and three gate runs. The honest caveat: this holds for the A1/A3 bucket the trial sampled. The **26 Agent classes (A2, 6,284 lines)** are a separate pass with their own risk — no `_alp` Java twin to verify against, 5 use `java.lang.reflect`, and `EnergyModel`/`GridConnection` are where the collection-creation order that cost 1,296 MWh actually lives. They are **not** in `format-targets-fullrun.txt`.

**The full run is NOT started by this session** — it belongs to the overnight exclusive slot the orchestrator schedules. Everything it needs is committed: `python tools\format_pipeline.py --stage 1 @tools\format-targets-fullrun.txt`, then `--stage 2`, then the gate.

### One consequence to hand over, measured

Member reordering **breaks the comment verifier's provenance mode** on the formatted files, by design — that tool's invariant is token-*stream* identity, which reordering breaks. Measured after the trial:

```
identical           : 118 -> 108
really different    :   2 ->  12
```

The 10 extra "different" files are exactly the trial set. **Nothing is actually broken**: the ownership map already makes Track A and Track C sets disjoint, and A's *gate* mode (self-diff before/after an edit) is unaffected. But after the full run, ~138 files can no longer be diffed against `_alp` by that tool. Two mitigations, neither done: (a) source all comments before formatting a file — which the A-xor-C exclusivity already enforces; (b) teach `order_check.py` a `--provenance` mode, since it already compares per-method bodies keyed by name+arity and is therefore member-order-insensitive by construction. **Flagged for Monday, and for whoever runs the overnight slot.**

## The `anylogic-compiler` spike — WORKED, inside the hour

Independent 1-h-timeboxed background task. Result: **Erik's own tool converted `Zero_engine.alpx` into 215 `.java` files.**

| | |
|---|---|
| repo | `github.com/Zenmo/anylogic-compiler` (private), cloned 12:59 |
| jars | **891** copied from `C:\Program Files\AnyLogic 8.9 Professional\plugins` into a scratch dir — **none committed anywhere** |
| output | **215 `.java` files**, package `zero_engine`, at 13:07 — **~8 minutes from clone to output** |
| structure | `alpx-compiler` (Kotlin, Gradle, `com.zenmo.alpxcompiler.Main`) + `alp-example`; README status line "can convert an ALPX to .java files" is accurate |
| spot-check | `DoubleCompare.java` from Erik's compiler is **code token-identical** to lux2's `DoubleCompare.java` under the comment verifier's provenance mode |

Two observations worth putting in front of Erik on Monday:

1. **His tool and the port's codemod agree** on the file that was checked — different route, same Java. That is a real convergence result, not a courtesy.
2. **His tool emits explicit single-type imports** (94 import lines in `DoubleCompare.java`) where the codemod emits AnyLogic's wildcard prelude (7 lines). The template's §S4 keeps the wildcards for traceability against `_alp`; if the toolchain moves to `anylogic-compiler`, that deviation should be revisited — Google Java Style §3.3.1 forbids wildcards and Erik's own tool already does the right thing.

Nothing from the spike is committed. Artifacts live in the session scratchpad only.

## What Track C did not do

- The **full run** (128 files) — the orchestrator's overnight slot.
- The **26 Agent classes** — deferred to a second pass, with its own measurement, for the reasons above.
- The **3 loader files** in `energy\lux\loader\` — Track F's ground while the loader split is live.
- `zeroPackage\*` — the modelers' own hand-written Java. Neither caveat says include it; it should be the team's call.

---

## Full run — executed in the exclusive slot, 15:51 → 16:05

Launched on the orchestrator's GO once every other code session was done. Track F's [PR #39](https://github.com/Zenmo/lux2/pull/39) sits open for Ate and was not touched.

**Target list regenerated against current main** with `tools\list_targets.py`: **138 files / 18,263 lines**. `energy.lux.loader` is excluded by the tool's own `HELD_DIRS` rule, so the three loader-package files (`J_PBLUtil`, `J_RemainingTotals`, `J_RemainingTotalsManager`, 752 lines) never entered the list — **deferred until #39 merges**, because Track F has just split `HeadlessLoader` into 8 files on that branch and formatting loader files on main now would collide with Ate's pending merge. Also still out: the 26 Agent classes (A2), `J_AVGC_data`, `J_AssetsMetaData`, `J_EAFuelVehicle`, `zeroPackage`.

| Batch | Files | Reordered / skipped | Diff | `order_check` | Gate |
|---|---:|---:|---|---|---|
| 1 | 46 | 20 / 26 | +3,073 / −2,864 | 46/46 GREEN | BUILD SUCCESSFUL **3m 25s**, 24 tests |
| 2 | 46 (43 changed) | 25 / 21 | +4,555 / −4,104 | 46/46 GREEN | BUILD SUCCESSFUL **3m 35s**, 24 tests |
| 3 | 46 (39 changed) | 30 / 16 | +7,239 / −6,309 | 46/46 GREEN | BUILD SUCCESSFUL **3m 23s**, 24 tests |
| **total** | **138 (128 changed)** | **75 / 63** | **+14,867 / −13,277** | **138/138** | **3 × green, anchors bit-exact each time** |

Anchors, every run: BP `47786.55129723124` / `37983.879497671085` · WW `16923.768896245` / `4797.0246915259695`.

**Cost, measured against the C4 projection:**

| | projected | actual |
|---|---|---|
| tool time | ~36 s | **6.6 s** (gjf 2.8 s + reorder 0.6 s + renormalise 3.0 s + import normalisation) |
| order check | ~50 s | **~12 s** |
| gate runs | 3 × ~4 min = ~12 min | **3 × 3.5 min = 10m 23s** |
| total AT | 45–60 min | **14 min** |

The gate is 94% of the cost. The formatter itself is **0.05 s/file**.

### Three things measured on the way

1. **The pipeline has a fixed point.** 10 of the 138 files were already formatted by the trial; re-running both stages over them produced **zero diff**. Re-running the pipeline on main is a no-op, so it can sit in CI as a check rather than a migration.
2. **The stranded-javadoc defect was bigger than the trial suggested.** Import-block normalisation fired on the large majority of the set — the class javadoc was sitting above a *second* import block, unattached to its class, in file after file. `google-java-format` refuses those files outright ("Imports not contiguous"), which is presumably why nobody had ever run a formatter over this tree.
3. **63 of 138 files were skipped by the reorderer**, and the reasons are worth reading rather than hiding: most were **already in template order** (the AnyLogic export is not random — it emits fields-then-constructors-then-methods often enough), and a handful of **interfaces were refused** on the overload-group rule (template M3). That refusal is conservative rather than correct: the member-name extractor returns `?` for a `;`-terminated abstract method, so every abstract method in an interface looks like one overload group. It errs toward *not* touching the file, which is the right direction to be wrong in, and interfaces have almost nothing to gain from reordering. **Not patched mid-run**; a two-line fix for whoever picks it up.

### The provenance-mode consequence, now accepted rather than pending

Track A has finished sourcing **all** comments and is closed. The known consequence of reordering — that a formatted file stops matching its `_alp` original under `comment_verifier.py` **provenance** mode, because that tool's invariant is token-*stream* identity — is therefore **accepted, not a risk**. Nothing depends on it any more:

- Track A's **gate** mode (a file self-diffed before and after its own edit) is untouched and still the merge invariant for comment work.
- `order_check.py` already does the order-insensitive equivalent: it compares per-method bodies keyed by name+arity. Giving it a `--provenance` mode is the natural home for the `_alp` check if anyone wants it back — still not done, still the right fix.

State after the full run: `identical 108 → ~0` for the formatted set, by design. The AnyLogic export remains on disk unchanged and is the reference; what is lost is only the *ability of one particular tool* to diff against it.
