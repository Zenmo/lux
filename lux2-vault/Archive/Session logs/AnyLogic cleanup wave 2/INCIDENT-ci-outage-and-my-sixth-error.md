# Two things at the end of the night: GitHub stopped running CI, and my safety rule was incomplete

*26 Jul 2026 ~02:20. Both found by the U8 lane; both re-verified here from outside it.*

---

## 1 · CI has been down repo-wide since 22:59 UTC — this is GitHub, not us

**Measured independently at 23:17 UTC:**

- Every run since `5090680` at **22:59:17Z** is `failure`. Ten consecutive runs.
- On the U8 merge commit `c6d1321` (run `30179068591`), all four jobs report **`steps=0`, `runner_name=""`** — *anchors*, *compile*, *svelte-check* and *fixed-point* alike. **No runner was ever assigned; no step ever executed.**
- The failures include **markdown-only vault commits** (`b08fe8f`, `5090680`) that touch no code at all and cannot break a build, and `svelte-check`, which U8's change cannot reach.
- **Last green run: `10d5c81` at 22:50:59Z.**

That shape — zero steps, empty runner, seconds-long "failures", every job on every branch including doc-only commits — means the jobs were refused before they began. **Nothing in this repo's code can cause it.**

> **Correction to my first reading, same night.** I wrote this up as "runner starvation on GitHub's side", which implied nobody could do anything but wait. **A parallel session had already found the actual cause and it is fixable in five minutes**: GitHub's own message on the refused jobs reads *"The job was not started because recent account payments have failed or your spending limit needs to be increased."* It is a **Zenmo billing block**, not a GitHub outage — card **A-30** on [[Auke's board]] has the click path (github.com → org **Zenmo** → Settings → Billing & plans). I could not reproduce that message text through the API myself, so I am recording it as that session's measurement rather than mine; the failure *shape* I did measure is consistent with it. Only an organisation owner can fix it, and no Claude session may touch billing.

### What it costs us

The standing rule is *"done means green on the pushed head"* ([[Workflow]], after PR #39). **For U8 that rule could not be satisfied**, and the lane was right not to claim it. U8 merged on its local gates instead, which are in fact stronger than CI's: compile green, **anchors 34 tests / 0 failures with all four reference totals bit-exact**, the formatter fixed point run twice with the second pass byte-identical, `gate-commit` green on two shas, `gate-chain` 2 of 2.

**So "CI green" is NOT claimed for U8.** It is an open item, and the fix is mechanical: once the billing block is cleared, re-run CI on `main` at or after `c6d1321` and write the run id into `U8.md` §9. Any session picking this up in the morning should do that first.

**Stated plainly, because it is a deviation and not a detail: U8 merged without a CI verdict.** The standing rule is that a unit may not be called done before its pushed head is green. U8's lane declared the gap rather than hiding it, and its local gates are genuinely stronger than CI's — but it still merged, and other sessions running at the same time made the opposite choice and **queued their pull requests instead** (see card A-30). Both readings are defensible; they should not have been made differently by different lanes on the same night. Auke's call in the morning, on the record either way.

Everything merged **before** 22:50 has a real CI verdict on its pushed head, verified at the time: U0, U2 (`457c8c6`), U3 (`a0235d0`), U4 (`f322234`), U6 (`e550c1a`), U7 (`40a2a88`), U9 (`10dcfe1`), U10 (`2512517`), U1 (`e0633e9`).

---

### Where the 2,000 minutes actually went — measured 26 Jul from GitHub's records

Every run's jobs were read back through `gh api repos/Zenmo/lux2/actions/runs/<id>/jobs` and billed the way GitHub bills them (per job, wall-clock rounded **up** to the whole minute). The repo's entire CI history is 25–26 July, so this is the whole month:

| what triggered it | runs | billable minutes | share |
|---|---:|---:|---:|
| push to `main`, **notes/vault only** | 119 | **1,067** | 52% |
| push to `main`, touches code | 56 | 482 | 23% |
| pull-request runs | 64 | 522 | 25% |
| **total** | **239** | **2,071** (572 jobs) | |

Mean **8.7 billable minutes per run**, because `ci.yml` has four jobs and every one of them starts on every push, on every branch, whatever changed. The earlier estimate on card A-30 ("218 rounds × 14 min ≈ 3,000") was high on both factors.

**The single biggest item is not push frequency, it is that a markdown note compiles Java.** The 54 heartbeat commits were *not* the leak — they all carry `[skip ci]` and started nothing. The leak is every other vault commit: Log entries, Delivered rows, board cards, plan notes, session write-ups.

Two repairs, both in `.github/workflows/ci.yml`, neither changing what is actually checked:

1. **`paths-ignore` for `lux2-vault/**` and `Personal (Auke)/**`** on the `push` trigger. Would have saved **1,067 minutes** on this day's traffic — on its own enough to have kept us inside the free allowance.
2. **`concurrency: cancel-in-progress`** per branch, so a new push kills the older run still grinding on the same branch. Saving not separately measured; it is the standard fix for the PR column above.

Both are queued as card **A-31** on [[Auke's board]] and deliberately **not** applied yet: `ci.yml` is shared machinery Erik and Ate also depend on.

---

## 2 · My safety rule was incomplete, and it nearly deleted two live fields

This is the sixth error of mine tonight (the first five are in [[CORRECTIONS-orchestrator]]), and it is the one with real consequences.

**What I told the unit, and told Auke:** the exposed reflective surface is the five files importing `java.lang.reflect` — `Actor`, `EnergyModel`, `GIS_Object`, `GridConnection`, `GridNode`. Measured: **0** of the deletion candidates sat there. I wrote, in the brief and in chat, that the rule therefore *"costs you nothing"*.

**That was wrong. The five files are not the whole reflective surface.** Two of the four candidates — `J_ChargePoint.nbSockets` and `J_EAStorageGas.lossFactor_r` — have **zero references anywhere in the repo** and are nonetheless **written into every saved file**, because their classes carry (or inherit from `J_EA`) the annotation `@JsonAutoDetect(fieldVisibility = Visibility.ANY)`. That annotation exposes *every* field, private or not, with no `java.lang.reflect` import in sight.

**Deleting them would have silently changed the saved shape of every charge point and every gas store — and the anchors would not have noticed**, because the anchors compare computed totals, not file format.

**The unit did not take my word for it.** It serialised one instance of each class in a throwaway probe and looked at the output; both names were there. That is the difference between reasoning about a rule and measuring it, and it is the third time tonight an instrument beat my analysis.

**The corrected rule**, now in the record: *no private **field** leaves any class carrying `@JsonAutoDetect(fieldVisibility = ANY)`, directly or by inheritance* — which is a strictly larger set than the five `java.lang.reflect` files, and the one that actually matters for the saved-file format.

### Also corrected: my import count

I briefed U8 with **37** unused imports. **U0's 41 is right** and reproduces exactly on `202c8c2` with `gjf --fix-imports-only --skip-sorting-imports` over all 257 files: 35 in agents, 3 in carve-outs, 3 in `zeroPackage`, **0** in the formatted 138, **0** in the held loader trio. My 37 undercounted the agents by one and missed the `zeroPackage` pair entirely. **41 found, 38 deleted, 3 left** (the `zeroPackage` three are team-authored, bucket D — deliberately not ours).

---

## What U8 actually delivered

**48 items, 84 lines, 32 files, 0 lines added.** 38 unused imports, 8 duplicate imports, and **2** unused private methods — not the 4 the census listed, because 2 of those 4 turned out to be live JSON fields as above.

**6 items left undeleted, each with a stated reason**: 3 `zeroPackage` imports (team-authored), 1 duplicate in `HeadlessLoader.java` (PR #39's file), and the 2 live fields.

`order_check` reported **30 green / 2 red** across the 32 changed files, and the 2 red are exactly the two method deletions — the tool being right, not a failure. A useful refinement of the plan's premise came out of it: `order_check` is red on **member** deletions only. All 30 import-only files came back **green**, including the five reflection files, because imports sit outside the type body.

## One question parked for Auke

Two model settings are written into every saved file and read by no code we have (`nbSockets`, `lossFactor_r`, both always 0). **A — leave them, with a one-line "kept because it is saved" comment so the next cleanup doesn't re-raise them** *(recommended)* · **B — put it to Erik and Ate as a saved-file-format question.** No answer = A.
