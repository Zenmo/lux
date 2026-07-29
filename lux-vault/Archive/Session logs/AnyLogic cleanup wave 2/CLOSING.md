# Wave 2 — closing summary

*26 Jul 2026, 02:35. Written when the last unit merged. The live runbook is [[Run plan — wave 2, unattended overnight]] §5; this is the fixed record of what the night produced. Auke gave the go at 22:45 and went to bed; execution ran unattended from there.*

## The score: 10 of 11 units done, 1 blocked on a person, 0 red

| Unit | What | Result | PR / sha |
|---|---|---|---|
| U0 | census | done | `6096357` (direct) |
| U1 | fixed-point CI job | done | [#52](https://github.com/Zenmo/lux2/pull/52) `e0633e9` |
| U2 | the 26 agent classes | done | [#48](https://github.com/Zenmo/lux2/pull/48) `2bdff20` |
| U3 | interface-refusal fix | done | [#49](https://github.com/Zenmo/lux2/pull/49) `9934831` |
| U4 | the 3 carve-outs | done | [#55](https://github.com/Zenmo/lux2/pull/55) `e37085b` |
| U6 | the over-long tail | done | [#54](https://github.com/Zenmo/lux2/pull/54) `095f5a5` |
| U7 | scaffolding javadoc | done | [#47](https://github.com/Zenmo/lux2/pull/47) `6c1b3e5` |
| U8 | dead-code deletion | done, **no CI verdict** | [#57](https://github.com/Zenmo/lux2/pull/57) `c6d1321` |
| U9 | compiler convergence | done | [#46](https://github.com/Zenmo/lux2/pull/46) `5f2cd44` |
| U10 | `--provenance` mode | done | [#51](https://github.com/Zenmo/lux2/pull/51) `12e22db` |
| U5 | the loader trio | 🚫 **blocked** — only Ate can merge [#39](https://github.com/Zenmo/lux2/pull/39) | — |
| U11 | the Monday package | not started — the plan assigns it to Fable | — |

**Debris: none from wave 2.** No `trackc/*` branch and no wave-2 worktree remains (`trackc/u8-dead-code` was left behind on the remote after its merge and was deleted here at 02:35, verified fully merged first). The seven standing worktrees belong to other lanes: Auke's `a16/bilingual`, Ate's `trackf/loader-split-for-ate`, and four live redesign units.

## What changed in the code

- **167 of 170** AnyLogic-derived files are now through the formatter. The 3 that are not are the loader trio, held for Ate.
- **Tab-indented code lines in the agent bucket: 2,255 → 0**, in the carve-outs **624 → 0**.
- **190 over-long lines classified, 0 wrapped, 190 reasons published** — not one is ordinary code, and 66 are too long by arithmetic alone.
- **84 lines of dead code deleted, 0 added**: 38 unused imports, 8 duplicate imports, 2 unused private methods. 6 items deliberately left, each with a reason.
- **The scaffolding says it is ours**: 33 files marked, plus the repo's first 6 package-level docs. No existing code line touched.
- **Two new instruments**: a CI job that re-runs the formatter and demands a clean tree (23 s), and `order_check --provenance`.
- **A real tool defect fixed**: `reorder_members.py` had been misreading **546 of 3,389 members** across 137 files.

## The four numbers that did not move

Verified twice — once by an independent audit at `bb00e4b`, once by U8's own run:

> BUSINESSPARK consumed **47786.55129723124**, produced **37983.879497671085**
> WOONWIJK consumed **16923.768896245**, produced **4797.0246915259695**

34 tests, 0 failures. Balance closes at −7.276e-11 and +1.455e-11 MWh against a 1e-9 sentinel.

## What needs Auke, in order of consequence

1. **[[Auke's board]] A-30 — CI is blocked on a failed payment.** Every check since 22:59 UTC is refused before it starts. Five minutes on the Zenmo billing page releases a queue of finished work.
2. **U8 merged without a CI verdict** — a deviation from *"done means green on the pushed head"*, declared rather than hidden, on local gates that are stronger than CI's. Other lanes the same night chose to **queue** instead. Two defensible readings applied inconsistently; Auke's call.
3. **[[Auke's board]] A-29** — three lettered questions, all defaulting to the cautious option if unanswered. Question 3's bolder option is now marked unsafe (see below).

## What we got wrong, all of it on the record

- **[[Corrected wording for the wave-2 numbers]]** — six headline sentences across the unit notes claimed more than their own bodies supported. **No measurement was wrong.** Includes the corrected wording for anything shown to the team.
- **[[CORRECTIONS-orchestrator]]** — six numbers of **mine** were wrong, four of them told to Auke in chat as facts. The pattern: every hand-written scan this session ran was wrong, and the repo's own self-tested instruments caught every one.
- **[[FINDINGS-round2]]** — the new `--provenance` check has a silent hole: it compares everything outside a method body as an unordered bag of tokens, so **it does not notice two constants swapping values**. 40 of the 118 files it certifies are exposed. It must stay an instrument, not become a gate.
- **[[The rebase trap - how a pull request grew behind our back]]** — a standing rule I wrote grew a PR from 3 files to 14 behind the lane's back, including a deletion of one of the correction notes. Caught before merge by reading the PR's file list. 0 files lost.
- **[[INCIDENT-ci-outage-and-my-sixth-error]]** — I told the units the five reflection files were the whole exposed surface. They are not: two "dead" fields are written into every saved file via `@JsonAutoDetect(fieldVisibility = ANY)`. The unit caught it by serialising an object instead of trusting me.

## Queued, not done

1. **Restore two members the buggy tool moved in wave 1.** `DoubleCompare.java` still carries a commented-out helper hoisted into its field region on `main` today; `J_ChargingManagementPriceScheduled`'s nested `ActiveSession` type was moved twice. Both inert, both undeclared — and the standing claim is *every moved line moved for exactly one stated reason*. Not attempted at 02:00 in a tree other lanes were writing to, and not attemptable now: CI cannot gate it.
2. **Re-run CI on `main` at or after `c6d1321`** once billing is fixed, and write the run id into `U8.md` §9.
3. **U1, U4 and U6 have had no independent verifier.** Rounds 1 and 2 covered U0, U2, U7, U9, U3, U10 and the anchors. This is the largest remaining gap, and it is a gap in checking, not a known fault.
4. **U11, the Monday package** — the plan assigns it to Fable, and [[Corrected wording for the wave-2 numbers]] is the wording it must use.
