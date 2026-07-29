# Round 2 verification — the two findings that are not just wording

*26 Jul 2026 ~01:50. Companion to [[VERIFY-round2]] (commit `5090680`). Round 1 refuted no measurement and found only overstated sentences. **Round 2 found two things that are actually wrong**, and one of them changes an answer sitting on [[Auke's board]] right now. Both concern tooling and placement; **no model number is affected, and the field freeze F2 is provably intact across all 144 merged file-versions, 0 violations.***

---

## Finding 1 — the new provenance check has a hole, and it is the hole that matters

**`--provenance` will not notice if two constants swap values.**

The unit declared four relaxations and called them "all declared, none silent". There is a **fifth, and it is silent**: everything outside a method body is compared as an **unordered bag of tokens**. Only method *bodies* get an ordered comparison. So a field's initializer value, a field's declared type, a method's parameter list and return type, and access modifiers are all covered only by "the same words appear somewhere in this file".

Demonstrated by the verifier on files **inside the certified 118**:

- swapping `DoubleCompare`'s `FLOATINGPOINTPRECISION = 10` with `EPSILON = 1e-10` → reads **IDENTICAL**
- swapping the two parameters of `J_LoadDurationCurves#calculateLoadDurationCurves` → reads **IDENTICAL**

**The flat tool it replaces catches both.** 40 of the 118 certified files are exposed.

That is precisely the class of error the frozen floor F1/F2 language exists to prevent — a swapped physics constant between two field declarations. **So the open question in U10 §6, and question 3 on card A-29, now has only one safe answer: keep it as an instrument, do not promote it to a merge gate.** The card has been rewritten to say so rather than leaving the unsafe option on the table looking neutral.

Two smaller corrections to the same unit: the R3 two-pass framing does not hold as written (the first pass is not positionally strict outside method bodies, so the two tools' "identical" verdicts are **not** interchangeable), and **F1 is genuinely enforced but never exercised by any number in the note** — no file in the 138-pair run contains an enum declaration at all. The verifier closed that gap itself: 40 of 40 real `OL_*` files caught a planted literal swap.

One thing was **understated** rather than overstated, and it is the strongest fact in the unit: the mode reproduces not merely the same *counts* as the pre-format run but the **same set of filenames** — symmetric difference empty on all three buckets. Each of the 118 was certified pre-format by a strictly stronger positional check, which is what makes the 118 well-founded despite the hole above.

## Finding 2 — the comment bug did fire, in merged work, and one file still carries it

U3 reported the phantom-field defect as never having fired. **It fired twice, in already-merged wave-1 work:**

1. **`DoubleCompare.java`** — commit `32a576f` hoisted the trailing commented-out `round()` helper from the bottom of the class into the field region. **It is still there on `main` today**, between `EPSILON` and `equalsZero`. Verified by reading the file on `origin/main` at 01:45.
2. **`J_ChargingManagementPriceScheduled.java`** — commit `96386b9` sorted the nested `ActiveSession` **type** from line 40 to line 83, into the private-method region, because the old tool read a type as a method. U3's own re-run then moved it again, to line 207.

Both are placement-only. Both are **invisible to `order_check` and `comment_verifier` by construction** — which is exactly the blind spot U3 itself names, so the unit had the instrument and did not point it at history.

Nothing executes differently: one is a comment, the other a nested type whose position is inert (and it is not one of the five reflection files). But the project's standing claim is *every moved line moved for exactly one stated reason*, and these two moved for a bug. **Queued as a restoration unit** rather than fixed at 02:00 in a tree three other lanes are writing to.

The related danger framing was also wrong: *"seven other files were one target-list edit away"* is false for six of them — `A_SubTenant`, `GCEnergyConversion`, `GCEnergyProduction`, `GCGridBattery`, `GCPublicCharger` and `GCUtility` were **already in the stage-2 list and were processed by the buggy tool during U2**. They escaped because each contains nothing but fields, so no reorder was triggered — not because they were out of scope. Right outcome, wrong reason.

## A credit that was missed

U3's note says the tool "had 0 self-tests before and now has 5", which reads as first-ever instrumentation. It is true of the base commit, but **commit `2995ba8`, earlier the same evening on the laptop, had already diagnosed line 170, written the same fix and shipped 13 self-test checks.** It was reverted in `5abc65e` purely for machine logistics — and that revert's own message explicitly said the finding was *"worth re-deriving on the desktop rather than lost"*. It was re-derived, correctly and independently. The credit belongs to both.

## What survived, and what is still unchecked

Every load-bearing number in both units reproduced exactly — including U3's best claim, which the verifier adjudicated against the raw Java independently of either tool version: **the raw source agrees with the fixed tool 546 of 546 times and with the old tool 0 of 546**. And the counterfactual that makes the unit valuable is **confirmed exactly**: patching only what the plan named removes the refusal *and* sorts five genuinely-public methods into the package-private bucket — a silent wrong answer in place of a loud refusal.

**Still unchecked by anyone: U1, U4 and U6.** Three merged units with no independent verifier. That remains the honest gap, and it is bigger than either finding above.
