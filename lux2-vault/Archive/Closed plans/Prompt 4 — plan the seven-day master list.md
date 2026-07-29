# Prompt 4 — plan the seven-day master list

*Written 25 Jul evening by Fable on Auke's instruction. Paste this whole note into a fresh Opus session as its first message. It is one of four parallel plan-making prompts (Prompts 1–4 in `Plans\`), one per priority Auke set.*

---

## Mission — a PLAN, not the work

Auke's priority 4, in his words: a list of **ALL the things you could imagine in your wildest dreams being improved in the code in the coming seven days** of full-time work — explained simply, exhaustively, so **he** can set the priority and the team sees how far we can get. Your job is to produce that master list as a plan note. You do not execute any of it.

## Permission boundary — read this twice

You have permission for **exactly one deliverable**: write `lux2-vault\Plans\Plan - the seven-day master list.md` and commit **that single file** (`git add` it by name, numbers-first English commit message, push; if push is rejected: `git pull --rebase`, push again). Nothing else changes: no code edits, no other file writes or renames, no PRs, no merges, no branches, no worktrees, no installs, no GitHub writes (read-only `gh` commands are fine). Research is read-only; any helper agents you hire must be read-only and never run git. **A plan is not permission** — execution starts only after Auke has read the list, struck and reordered it, and explicitly said go. When your note is committed and pushed, say so in one sentence and stop.

## Sources to mine (all on this machine — be exhaustive; read-only helper agents in parallel are encouraged)

1. `CLAUDE.md` → [[Workflow]] (auto-loads; the working agreement)
2. [[Fable session brief — conduct the rest of the weekend]] — §3 (the conduct list) and §5 (what must not be claimed — every "must not be claimed" is a gap, and gaps are list items)
3. [[Marathon progress board - the 25-26 July run]] — the **"Explicitly *not* this weekend"** table, already measured: 162 of 213 controls unported · 9 of 38 sliders missing · ~37 loader functions across 7 subsystems · 6 engine modules blocking financial charts (tariffs, taxes, CAPEX/OPEX, CO₂ factors, EnergyCoop) · 3 of 16 chart types unwired · 208 comments on unported agents + 13 unported twins · 3 future scenarios without goldens · sessions/login/deployment = nothing · Excel path = 0 lines · ~50 scenario names hardcoded across 17 files · #8 API skeleton waiting on Erik's #2
4. [[Task board]] — the To do section (root `npm run build` broken on Windows; the −96 % bundle saving not reaching the browser; accessibility standing rule)
5. [[Research - UI text management (NL-EN)]] — ≥345 hardcoded strings, server-sent Dutch, the missing generator; note its decisions live on card **A-19** (Auke's, pending — list the work conditional on his letters)
6. [[Port completeness register]] — a 16-line stub that was supposed to be the honest everything-list; your note supersedes it or feeds it, say which
7. [[Kotlin middleware — Track K research]] + [[Monday debrief — input for Fable]] — the split recommendation, the honest §8/§9 claims
8. The four Dossier notes in `Plans\` — each lettered choice is a conditional list item ("if Auke picks C: build the thread-local stream…")
9. All 14 GitHub issues: `gh issue list --repo Zenmo/lux2 --state all` then `gh issue view <n>` each — cross-reference against what PRs #15–#45 already delivered
10. The predecessor's docs: `C:\dev\lux-refactor\` — root `*.md` (README, HANDOFF_LESSONS, the `*_PROMPT.md` files) and everything under `docs\` (~56 documents; skim all, read gap/plan/handoff docs deeply)
11. The sibling project's ideas: `C:\dev\flex-lab\` — CLAUDE.md, README, `docs\`, `todo\`, `styleguide\` (patterns and tooling worth porting)
12. The code itself: TODO/FIXME/deprecated markers in `backend\` and `frontend\src`; `Repo map.md` for orientation

## What the plan must contain

1. **One list, categorized**, roughly: GUI completeness · GUI visual · engine-port gaps · code cleanup · i18n · infrastructure/CI/deployment · docs & process · team-owned (proposal-only). Within each category, **demo-value first**.
2. **Every item one row**: title · what it is in plain language (explain it like to a smart non-coder — Auke's explicit ask) · evidence (file:line, note, issue, or measured number) · size (AT; HT where his hands are needed) · dependencies · **off-limits marker where it applies** (see below), or "conditional on A-04/A-19 letter X".
3. **Nothing silently missing**: close with a coverage statement — which sources you mined, item counts per source, and what you deliberately excluded (e.g. already merged this weekend: 5 screens, formatter wave 1, RNG reset, commit gates, CI ×3, 238-row label table).
4. **A totals table**: items and AT range per category, so "how far can we get in 7 days" is a computation Auke can do by striking rows — with the honest caveat that day-1's measured plan-vs-actual factor was 5–8× optimistic-side and 2 h 20 of data is not a law.
5. **Overlap note**: Prompts 1–3 plan the GUI-dummy-data, cleanup-wave-2 and visual-redesign ground in detail — your list includes those areas as single summary rows pointing at their plans, not duplicated detail.
6. **No prioritization by you beyond the within-category ordering** — the striking and ranking is Auke's, on his board, after reading.

## Hands-off list (identical in all four prompts — the list must carry these markers and never soften them)

- **[PR #42](https://github.com/Zenmo/lux2/pull/42) is Auke's own — hands off entirely.**
- **[PR #39](https://github.com/Zenmo/lux2/pull/39) and its loader files are Ate's to merge.**
- Issues #4, #9, #10, #13 are Ate's ground; #1, #2, #3, #5, #7 are Erik's design ground — such items appear on the list **as proposal-notes only**, marked `[OFF-LIMITS: owner]`, never as build units. The hands-off test is author OR assignee OR declared intent, not assignee alone.
- **No engine number moves** except via a lettered A-04 dossier answer from Auke; the frozen physics floor F1–F6 never moves; upstream `zero_engine` issues are outward-facing and need Auke's explicit go.

## Style of the plan note

Numbers first; every claim carries its evidence (file:line, PR link, issue, or measured value with the sha it was measured on); AT/HT split, never human-time equivalents; English; simple language, jargon in parentheses. Mark anything unverified as unverified.
