# Wave 2 — corrected wording for anything shown to the team

*Written 26 Jul 2026 ~00:45 by the orchestrating session, after the independent verification pass ([[VERIFY]], commit `4ffe4dc`) found that several **headline sentences claim more than their own notes support**. Nothing here is a corrected measurement — every underlying number reproduced. These are corrected **sentences**. Where a sentence below contradicts a PR title, a note headline, or anything said in chat overnight, **this note wins.**

**Why this note exists**: the numbers are going in front of Erik and Ate. A sound measurement described by a sentence that overstates it is worse than no sentence, because the first person to check it finds the gap — and then doubts the sound part too.*

---

## 1. Erik's compiler vs our port — the "136 of 138" sentence

**Do not say:** *"Erik's compiler and our port agree on 136 of the 138 files where both sides have a file."*

That is false as worded, and it was said in exactly that form in the PR #46 title and in chat. **202** emitted files have a lux2 twin, not 138. The 138 is a narrower group — the AnyLogic-export-twinned Java classes (151) minus 13 with no lux2 twin — and the phrasing silently drops the **26 agent classes** and **38 option lists**, both of which are 100 % different at file level (26/26 and 38/38, measured).

**Say instead:**

> Of the 151 Java classes that have an AnyLogic-export twin, **138 also exist in our port. On those 138, Erik's compiler and our port agree on 136** — 118 byte-for-byte on code tokens, 18 differing only by a qualifier rule. The 2 that differ are the 2 we had already recorded as different, for reasons we can show. Separately: his compiler agrees with the AnyLogic export itself on **151 of 151**. The 26 agent classes and the 38 option lists are measured **separately** and differ at file level by construction — the interesting comparison there is per method, not per file.

The decomposition is sound and U9's own §3 and §5 tables disclose it correctly with separate measurements per group. **This is a wrong sentence over good methodology, not a rigged number.**

## 2. The agent-method comparison — the "256 of 1,687" sentence

**Do not say:** *"the port carries 256 of the 1,687 methods AnyLogic generates."* There is no subset relation. **44 of our 256 methods have no counterpart in his output at all** (verified absent from his `EnergyModel.java`: the `add_pop_*` and `remove_pop_*` families and 6 `f_*` helpers). The overlap is **212**.

Also, **1,687 is an extractor artifact, not a method count**: raw detections are 1,692, and 5 are lost because the `(name, arity)` key collapses constructor overloads (`A_SubTenant/3`, `Actor/3`, `UI_GridNode/3`), while 3 anonymous `DataUpdater_xjal` class bodies in `GridNode` are counted as methods at all.

**Say instead:**

> His compiler emits roughly **1,690** agent methods; our port has **256**. **212 exist on both sides, and of those 212, 209 are token-identical** — the 3 exceptions are a qualified enum constant, a null guard we added, and one local promoted to a field, which `ParityHarness.java:285` already documents as deliberate. **44** of our 256 have no counterpart in his output.

The load-bearing **209 of 212** figure is unaffected and was separately checked for hidden exclusions: the lux2 side has **zero** key collisions and no colliding key is in the shared set, so nothing that differs is being quietly dropped.

## 3. The agent classes — "12 of 26 → 0 of 26"

True under the repo's standing metric (a line **starting** with a tab), which is the metric wave 1 used and the one every number in this project is quoted in. Under the wider reading — *any* tab anywhere in a line's leading whitespace — the bucket goes **12 → 8 files, 2,255 → 452 lines**. **All 452 are inside block comments; 0 are in code.**

**Say instead:** *"tab-indented code lines 2,255 → 0. 452 tab characters remain inside commented-out AnyLogic blocks, which the formatter deliberately never edits."* That is both true and stronger, because it states the limit instead of leaving it to be found.

## 4. The scaffolding marker — "33 files"

The marker sits on **39** java files: 33 pre-existing bucket-B classes **plus the 6 new `package-info.java`**. U7's own note says 39; the 33 was a restatement slip in the brief and in chat. **Say 39.**

## 5. The census — "longest line 159 columns"

Wrong. **159 is the longest string-literal line.** The longest over-long line in the formatted 138 is `J_ActorData.java:42` at **319 columns** — a commented-out AnyLogic block. Nothing depends on this number; it is corrected because it is wrong.

## 6. One methodological claim that is backwards

U0 §1b justifies its "all inside comments" result with *"measured with the same lexer `reorder_members.mask()` uses, so a `\t` inside a string literal would have been counted as code and none was."* That is the wrong way round: `mask()` blanks string and char literal bodies to spaces **exactly as it does comments**, so a tab inside a string would have been counted as **non**-code and silently lumped in with the comment tabs.

**The conclusion still holds** — the verifier re-measured with a three-region lexer that keeps code, strings and comments distinct, and found **code = 0, string = 0, comment = 112**. So the answer was right and the stated reason for trusting it was wrong. Worth recording precisely because that is the harder failure to notice.

---

## What is NOT corrected, because it survived every attempt to refute it

- **The four reference totals, digit for digit**, on current `main` at `bb00e4b`: BUSINESSPARK **47786.55129723124** / **37983.879497671085**, WOONWIJK **16923.768896245** / **4797.0246915259695**. 34 tests, 0 failures. Balance closes at −7.276e-11 and +1.455e-11 MWh against a 1e-9 sentinel — 13.7× and 68.7× headroom.
- That verdict was itself audited rather than taken on trust: the verifier read the assertions to confirm the gate had not been weakened (`assertEquals(double,double)` with **no delta**, comparing `doubleToLongBits`), and confirmed the run was a real execution rather than a cached green (`outputs.upToDateWhen{false}`, `cacheIf{false}`, XML reports written 28 s before reading, real per-class wall times).
- **26 of 26** agent files token-identical after reformatting; **0** of 64,772 tokens differ across the documentation pass; the reflective five unchanged in member order across the whole night ([[CHECK-frozen-floor]]).
- Every one of U0's dead-code counts, reproduced independently with the same tools named: **41** unused imports in 24 files, **9** duplicated imports, **4** unused private members — the verifier's scan surfaced the same 4 by name and line, and independently reproduced the 2 deliberate exclusions.

## The real gap: coverage, not error

**U3, U10, U1, U4, U6 and the frozen-floor check have had no independent verifier.** U3 in particular is the unit that changed a judgement tool used on 164 files. A second verification pass is the honest next step, and not having run one yet is a coverage hole, not a clean bill of health.
