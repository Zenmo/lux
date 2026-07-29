# Wave 2 — verification, round 2 (U3 and U10)

*Written 26 Jul 2026. Round 1 ([[VERIFY]]) left two of tonight's merged units unchecked and said so. This is those two. **Two more independent read-only checkers** were each given one unit and told to **refute** it. They ran their own tools against committed blobs (`git show <sha>:<path>`), never a working tree. Every number below is one a checker measured for himself.*

**Both units came back PARTIALLY CONFIRMED.** Every load-bearing number reproduced exactly. What did not survive is some of the prose *around* the numbers — and in one case that prose was describing a safety net that is weaker than advertised. Read §1 and §2 before anything else.

---

## 1. The one finding that is not cosmetic: a real code change can slip past `--provenance`

`order_check.py --provenance` is the new instrument U10 built. Its job is to say "these two files are the same code, even though the members were moved around". The U10 note describes four ways it deliberately looks away, and calls them *"four relaxations, all declared, none silent"*, summarised as: **"moving a whole member is invisible; anything inside a member is not."**

**That last sentence is false, and the checker demonstrated it on real files in the very set the tool certified.**

Only the **inside of a method** is compared in order, token by token. Everything else in the file — a constant's *value*, a field's declared type, a method's parameter list, its return type, `public`/`private` markers, the `extends` clause — is compared only as an unordered **bag of tokens for the whole file**. If two things swap places, the bag is unchanged, and the tool says IDENTICAL.

Four real mutations, each made to a real file that `--provenance` had just certified, each compared against itself so the mutation was the only variable:

| what was changed | `--provenance` says | the older flat tool says |
|---|---|---|
| `DoubleCompare.java`: the values of `FLOATINGPOINTPRECISION = 10` and `EPSILON = 1e-10` swapped | **IDENTICAL** | DIFFERENT |
| `J_LoadDurationCurves`: the two parameters of `calculateLoadDurationCurves` swapped round | **IDENTICAL** | — |
| two fields' `public` / `private` flipped | **IDENTICAL** | — |
| two fields' declared types swapped | **IDENTICAL** | — |

Breadth, measured across the 118 files the tool certified as identical: **40 of 118** admit an undetected swap of two constants' values, **55 of 118** admit an undetected swap of two parameters. Strict mode (the old default) also passes the `DoubleCompare` swap.

**Why this matters beyond a wording fix.** U10's §6 asks whether `--provenance` should be promoted to a **merge gate**. As a gate it would not catch a swapped physics constant sitting between two field declarations — which is exactly the class of mistake the frozen-floor rules exist to prevent. A second, smaller hole in the same shape: the `zero_engine.` qualifier's *placement* is never compared, only its **count**. The checker left the port's `extends J_Contract` bare (the exact asymmetry the relaxation exists to bucket) and added one stray `zero_engine.` somewhere else in the file; **all 18 of 18** files flipped from "qualifier only" to "identical". So the bucket is evadable and the identical-count inflatable.

**What this does *not* damage.** Tonight's headline number is still well-founded. The 118 files `--provenance` certified are not merely the *same count* as the 118 the older, stricter, position-sensitive tool certified before the reformat — they are the **same 118 filenames**, symmetric difference empty, and likewise the 18 and the 2. Every one of the 118 was certified by the stronger check before the formatting happened. The holes bear on the instrument's power **going forward**, not on tonight's verdict.

---

## 2. The other finding that is not cosmetic: the phantom-field bug did fire, twice, in already-merged work

U3 fixed a bug in `reorder_members.py` where a comment could be misread as a field. The note says that particular consequence **never actually happened**: *"Actor is F5-frozen, so it never ran"*, and *"seven other files were one target-list edit away"*.

**Measured: it fired twice, in commits that are already merged, and one of the two is still wrong today.**

1. **`DoubleCompare.java`, commit `32a576f`** (wave-1 Track C full run, batch 1/3). A commented-out `round()` helper sat at the bottom of the class. The old tool read it as a field and **hoisted it up between the constant `EPSILON` and the first method**. It is **still there at `a0235d0`, lines 15–18** — U3's own re-run neither detected nor restored it, and the note does not mention it.
2. **`J_ChargingManagementPriceScheduled.java`, commit `96386b9`.** A nested type called `ActiveSession` was read as a method and moved from **line 40 to line 83**, into the private-method region. U3's own re-run then moved it again, to **line 207**.

Both changes are comment-and-placement only — no instruction changed, nothing behavioural. And both are invisible to `order_check` and `comment_verifier` **by construction**, which is precisely the blind spot U3's own note identifies. The unit had the instrument to look at history and did not point it there.

**The second sentence is wrong too.** Of the seven files called "one target-list edit away", **six** (`A_SubTenant`, `GCEnergyConversion`, `GCEnergyProduction`, `GCGridBattery`, `GCPublicCharger`, `GCUtility`) were **already in `tools/format-targets-agents-stage2.txt`** and were run through the pre-fix tool during U2. They escaped damage because each file contains nothing but fields, so no reorder was triggered — not because they were out of reach. The outcome (no damage) is right; the reason given for it is not.

---

## 3. Everything else that did not come back clean

**U3 — one wrong number.** *"546 of 3,389 members (16%) read with the WRONG visibility, in 137 of 164 files."* The 546 wrong-visibility members live in **131** files. **137** is the union of those 131 with the 9 files carrying a wrong-*kind* member. One sentence, two different denominators. The 546, the 3,389 and the 9 are each exact.

**U3 — three mandated gates have no recorded result.** The §5 gate table sends `gate-commit.sh`, `gate-chain.sh` and `wait-for-ci.sh` to "see section 8"; section 8 is *"Questions parked for Auke"* and contains three questions and no gate results. Under this repo's own rules ("every number names its commit", "done means green on the pushed head") those three rows point at nothing. The substance is fine — GitHub independently shows **3 of 3 checks SUCCESS** on `a0235d0`, with the merge landing 22 seconds after the last check finished.

**U3 — the self-test claim reads as first-ever, and is not.** *"The tool had 0 self-tests before and now has 5"* is true of `415625b`. But commit **`2995ba8`** earlier the same evening (19:38) had already found the same line 170, written the same fix, and shipped **13** self-test checks; it was reverted in `5abc65e` for machine logistics ("Auke stopped the run to do it on the desktop instead"). The note says the fix was "re-derived here from scratch" and credits the run plan's hypothesis H9, but does not mention that a working implementation had existed in git history ~4.5 hours earlier.

**U10 — the enum guard is never exercised by any number in the note.** `--provenance` genuinely does enforce enum-literal order (see §5). But **not one file** in the headline 138-pair run contains an enum declaration at all, and the AnyLogic export directory contains **zero** `Class.OL_*.java` files. The only evidence inside the unit is a synthetic self-test case. The checker closed that gap himself (§5).

**U10 — one thing understated rather than overstated.** The note says `--provenance` scores "the same 118 / 18 / 1" as the pre-trial flat run. It is the same **set of filenames**, not merely the same counts. That is the stronger and more convincing statement, and it is what keeps tonight's 118 well-founded despite §1.

---

## 4. Verdict table

| unit | claim put to the checker | verdict | what the checker measured himself |
|---|---|---|---|
| **U3** | the misread comment: 546 members read with the wrong visibility | **partly confirmed** | 546 of 3,389 = 16.11%, exact — but in **131** files, not 137 |
| **U3** | the dead branch at `reorder_members.py:170` | **confirmed** | line 170 probes masked text for `//`; the masker had already blanked it. Provably unreachable |
| **U3** | **the counterfactual** — the plan's own fix would have given a *silent wrong answer* | **confirmed, and this is the strongest result of the night** | patching only the line the plan named removes the refusal on all 4 interfaces and sorts **exactly 5 truly-public methods** into the package-private bucket |
| **U3** | refusals 4 → 0 on the target lists; 6 → 2 tree-wide | **confirmed** | 4 → 0; 282 files scanned gives 7 → 2, and on the stated 257-file scope exactly **6 → 2** |
| **U3** | the 2 remaining refusals are correct | **confirmed** | both genuinely declare `argsort()` at public *and* private |
| **U3** | 0 self-tests before, 5 now; red proof = 4 FAIL + a hang | **confirmed** | pre-fix: **4 FAIL + case 5 never returns, killed at 25 s (exit 124)**. Post-fix: 5 cases, 0 failures. Exact, including all four failure messages |
| **U3** | the re-run moved 29 files (25 + 1 + 3) | **confirmed** | exactly 29 of 164, byte-for-byte the 29 Java files in the PR diff; splits 25 / 1 / 3 by list membership |
| **U3** | `order_check`: 164 compared / 164 passed | **confirmed** | 164 / 164 / 0 failed |
| **U3** | a second full run moves 0 of 164 — a fixed point at last | **partly confirmed** | reorder 0 of 159, formatter 0 of 164. He did **not** run stage-1a import normalisation, so "the whole pipeline" is one step short of proved |
| **U3** | the Google formatter 1.28.0 is itself not idempotent | **confirmed, more directly than the note** | pass 1 output = what U2 committed, byte-identical; pass 2 differs by **25 / 6 / 17** lines |
| **U3** | no comment was dropped | **confirmed** | comment multiset identical in **164 of 164** files, not just the 29 changed |
| **U3** | the phantom-field bug "never ran" | **REFUTED** | it ran twice, in merged work — see §2 |
| **U10** | 138 pairs / 118 identical / 18 qualifier / 0 really different | **confirmed** | reproduced exactly, exit 0 |
| **U10** | the same 118 / 18 / 1 the old flat tool scored before the reformat | **confirmed and strengthened** | same **set** of filenames, not just the same counts |
| **U10** | on the 10 reordered files: old tool 0 of 10, new tool 10 of 10 | **confirmed** | 0 of 10 vs 10 of 10 |
| **U10** | red proof: one injected token gives 117 / 1, exit 1, naming file+method+position | **confirmed** | built his own injected copy; named `J_LoadDurationCurves#calculateLoadDurationCurves/2`, position 1, both contexts printed |
| **U10** | self-test 20 of 20; strict mode unregressed 210 / 210 | **confirmed** | 20 / 20 exit 0; 210 compared / 210 passed on two separate starting shas |
| **U10** | against Erik's compiler output: 202 pairs, 64 really different = 26 agents + 38 option lists | **confirmed** | he enumerated all 64 himself: 38 with the `OL_` prefix, 26 agent classes |
| **U10** | "four relaxations, all declared, none silent" | **REFUTED** | there is a fifth, undeclared one — see §1 |
| **U10** | the qualifier relaxation makes the two tools' verdicts mean the same thing | **REFUTED** | 18 of 18 files flip to "identical" under a *relocated* qualifier — see §1 |

---

## 5. The two load-bearing questions, answered plainly

### (a) Is the field freeze (F2) demonstrably intact in already-merged work?

**Yes.** This was the question worth asking, because the U3 bug meant the tool could fail to notice an initializer block and therefore fail to freeze a file's field region. The checker did the hard version of the check rather than taking the note's word:

- Across **all 144 file-versions** in the five merged reorder commits (`0bae3b2`, `32a576f`, `96386b9`, `fde23b5`, `0301306`), he compared before and after, with the *fixed* reader, on three things: the static-field sequence, the instance-field sequence, and the multiset of fields. **Zero violations.**
- Four apparent hits turned out to be artefacts of his own method (the formatter rewriting `final static` → `static final`, and his comment-stripper eating `https://` inside a javadoc). He found them, corrected for them, and got zero.
- **Zero** files in those commits carried an initializer block the old tool had missed. In the whole 282-file tree, only two files carry an initializer block at all (`InfoTexts`, `ZeroDatabase`), and **both tools see both**.

So the hole U3 fixed was real but **latent** — it never had a chance to do damage. The note's characterisation is accurate here. (The *other* consequence of the same bug was not latent — §2.)

### (b) Does `--provenance` still enforce F1 and F2?

**Yes, as those two rules are actually defined — and the checker proved it on real code rather than trusting the self-tests.**

- **F1, enum literal order.** He took each of the **40 real `OL_*.java` option-list files**, swapped the first two literals, and compared the file with itself. **40 caught, 0 missed.** But note §3: no file in the headline run contains an enum, so this guard is untouched by any number the unit reports.
- **F2, the order of initialized field declarations.** For every file in the certified 118 with two adjacent initialized fields, he swapped the two whole declarations. **40 tested, 40 caught, 0 missed.** The code path confirms it: that comparison has no relaxation branch at all.

**The caveat that must travel with this answer.** F2 protects the *order* of field declarations. It does **not** protect what is *inside* them. Swapping two constants' declarations is caught; swapping the two constants' **values** is not (§1). For a non-coder, the distinction is: the tool checks that the ingredients are listed in the same order, not that the quantities are the same. Anyone tempted by §6's proposal to make `--provenance` a merge gate should read §1 first.

---

## 6. Still not covered — and this list is now the main risk, not the findings above

- **Three of tonight's units still have no independent checker at all: [[U1]] (the fixed-point CI check, PR #52), [[U4]] (the three carve-outs) and [[U6]] (the over-long tail).** Their numbers stand on their own notes and on CI, nothing more. U6 states it edited no `.java` file, which makes it low-risk but not verified; U1 ships a CI check, which means an unverified checker is now guarding other work.
- **[[CHECK-frozen-floor]] is itself a check, and nobody re-checked it.** Unchanged since round 1.
- **Round 1's exclusions all still stand** — see [[VERIFY]] §3. In particular: nobody re-ran the tools that produced the work (that would write files, and every checker was read-only by design); token comparisons prove sameness of the files someone chose to look at, not that the right set of files was chosen; and three of four merge checks were read out of GitHub rather than re-run.
- **The pipeline fixed-point claim is one step short.** "A second run moves 0 of 164" was verified for the reorder step and the formatter step, not for stage-1a import normalisation.
- **Neither checker asked whether any of this was the *right thing to do*.** Both asked only "is this number true?".
- **`DoubleCompare.java` is wrong on `main` right now** (§2, lines 15–18 at `a0235d0`) — a commented-out helper sitting in the field region where a tool put it. Harmless to the model; nobody has been asked to decide whether to restore it. It is not fixed by this note, and this note changed nothing.

---

## 7. One line, if you read nothing else

Nothing broke: every load-bearing number in both units reproduced exactly, the field freeze is provably intact across all 144 merged file-versions, and U3's most valuable claim — that the *obvious* fix would have quietly produced a wrong answer — is confirmed exactly. Two things are worse than the notes say: **`--provenance` will not notice if two constants swap values**, so it is not yet safe as a merge gate; and the comment-misread bug **did** fire in already-merged work, twice, once still uncorrected. Both are placement-and-tooling issues, not model numbers. The bigger gap is still coverage — **U1, U4 and U6 have had no independent checker at all.**
