# Corrections to the orchestrating session's own numbers

*Written 26 Jul 2026 ~01:10. Companion to [[Corrected wording for the wave-2 numbers]], which corrects the **units'** wording. This one corrects **mine** — the numbers the orchestrating session produced from quick ad-hoc scans and, in four cases, told Auke in chat before any instrument had checked them.*

**The pattern, stated plainly: every time this session measured something with a hand-written scan instead of one of the repo's own self-tested tools, it was wrong.** Four for four. The units' instruments caught all four. That is the project's own iron rule 4 — *judgement by instruments, not by code that looks right* — earning its keep against the session that wrote the rule down.

---

## C1 · "31 unused private helpers" → **4**

Said in chat at 23:20, from `tools/deadcode_scan.py`, a two-minute heuristic that treated *"this name appears only once in the file"* as *"unused"*. U0's proper census found **4**. An eightfold over-count. Round-1 verification independently reproduced the 4 by name and line, and also reproduced the 2 deliberate exclusions.

## C2 · "0 duplicated imports" → **9**

Same scan, same message. There are **9**, one each in `SliderEffects`, `HeadlessLoader`, `InterfaceStartup`, `LoaderData`, `ZeroDatabase`, `ParityHarness`, `RapidRunSerializer`, `CompanyScenario`, `VehicleScenario`. The scan missed them entirely because it deduplicated its own import set before counting.

## C3 · "the unused imports come free — U2 delivers 34, U4 delivers 3" → **none of them came free**

The reasoning was: `google-java-format`'s import fixer is on by default, therefore formatting deletes unused imports. The premise was right; the conclusion was not. **`tools/format_pipeline.py:81` passes `--skip-removing-unused-imports`** — added deliberately so stage 1 changes no token and the `comment_verifier` gate-mode check stays a valid proof. Measured on `main` after U4 merged: **37 unused imports still present**, 34 in 19 agent files and 3 in the carve-outs. U4's own note says the same thing from the other side: *"the 3 unused imports in these files are still there — U8's to delete."*

This one had a consequence: it was used to argue that U8 had shrunk to "a quarter of the job". **It had not.** U8 has all 37 imports, the 9 duplicates and the 4 members. The unit was briefed with the corrected scope.

## C4 · "four of the five reflection files changed their member order"

A grep for declarations anchored to line starts, hashed in order. It reported `EnergyModel`, `GIS_Object`, `GridConnection` and `GridNode` as changed — a false alarm about the **most dangerous files in the codebase**. Reformatting moves what begins a line, so a `^`-anchored pattern sees a different *set* of declarations, not a different *order*. `order_check` (self-tested 10/10 first) reported **5 compared, 5 passed, 0 failed**. Full write-up: [[CHECK-frozen-floor]].

## C5 · the per-file carve-out counts, 127 / 116 / 154

Handed to the U4 lane in its brief, from the same ad-hoc scan. U4 reported that they **do not reproduce under any of five definitions it tried**, while U0's 404 / 85 / 135 reproduce exactly. U4 did the right thing: used U0's pinned definition and recorded the brief's numbers as unreproduced rather than quietly swapping them.

---

## The headline percentage, and whether it survives

The "**96 % of the files, 91 % of the mess**" given in chat came from these same scans, so it needs re-deriving with the instruments before anyone repeats it. What is certain from merged, CI-green units:

- wave 1 **138** files + U2's **26** agents + U4's **3** carve-outs = **167** files through the pipeline
- the only AnyLogic-derived files still outside it are the **3 loader files** held for Ate's [#39](https://github.com/Zenmo/lux2/pull/39) — **not ours to take**
- so the file count is **167 of 170**, and the 3 that remain are blocked on a person

That much is safe to say. Any *line*-level percentage should be re-derived by a unit with a stated definition — the counts above move by a factor of three depending on whether "tab-indented" means *starts with a tab*, *has a tab anywhere in the leading whitespace*, or *has a tab in a code region*, and this session used all three interchangeably.

## Why this note exists rather than a quiet fix

Auke was given C1, C2 and C3 in chat as facts, and C5 shaped a unit's brief. Silently correcting the vault while the wrong numbers stand in a conversation he read before going to sleep would be the same failure this project built `gate-commit.sh` to prevent: **a green desk proving nothing about what was shipped.**
