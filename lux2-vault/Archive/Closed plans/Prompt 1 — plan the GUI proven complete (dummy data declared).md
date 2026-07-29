# Prompt 1 — plan the GUI proven complete (dummy data declared)

*Written 25 Jul evening by Fable on Auke's instruction. Paste this whole note into a fresh Opus session as its first message. It is one of four parallel plan-making prompts (Prompts 1–4 in `Plans\`), one per priority Auke set.*

---

## Mission — a PLAN, not the work

Auke's priority 1, in his own words: convince him the GUI works, **"including the stuff that you say cannot be built because some backend info is missing but that is apparently working in AnyLogic and should be working for us, taking well defined dummy data if need be. Yes I am sure."**

Your job is to produce the plan that, when executed later, delivers exactly that. You do not execute any of it.

## Permission boundary — read this twice

You have permission for **exactly one deliverable**: write `lux2-vault\Plans\Plan - GUI proven complete (dummy data declared).md` and commit **that single file** (`git add` it by name, numbers-first English commit message, push; if push is rejected: `git pull --rebase`, push again). Nothing else changes: no code edits, no other file writes or renames, no PRs, no merges, no branches, no worktrees, no installs, no servers left running (you may start backend/frontend read-only to look at screens, but stop them before you finish), no GitHub writes. Research is read-only; any helper agents you hire must be read-only and never run git. **A plan is not permission** — execution starts only after Auke has read the plan and explicitly said go. When your note is committed and pushed, say so in one sentence and stop.

## Read first (in this order)

1. `CLAUDE.md` → [[Workflow]] (auto-loads; the working agreement)
2. [[Fable session brief — conduct the rest of the weekend]] — roles, what is finished, the hands-off list
3. [[Marathon 25-26 July and week plan]] — the Track G section and "The new GUI — what it actually is (issue #14)"
4. [[Marathon progress board - the 25-26 July run]] — the "Explicitly *not* this weekend" table (measured sizes of every gap)
5. The five REMAKE_SPEC notes in `Plans\`
6. The frontend source: `frontend\src\` (App.svelte, `lib\components\`, `lib\charts.ts` or equivalent, `lib\i18n\labels.ts`)

## The measured starting position (verified, with sources)

- All five remake screens are merged and live: PRs #17, #25, #37, #38, #40. The app boots (engine ~10 s load, 223 GCs on the business park; frontend on :5175; **verified in a live browser 25 Jul evening: full shell renders, 0 console errors on load**).
- **Blocked-honest gaps, all declared on screen rather than faked** (sizes from the LIVE board and the five PR texts):
  - **3 of 16 chart types wired to nothing**: gespreksleidraad, gelijktijdigheid, gto.
  - **Financial variants of working charts blocked by 6 unported engine modules**: tariffs, taxes, CAPEX/OPEX, CO₂ factors, EnergyCoop.
  - **3 of 8 map overlays blocked** (energy label, own driveway, project hook — each button carries its measured reason as a tooltip today).
  - **5 of 10 filter values blocked** in the selection screen (definitions not in the AnyLogic export).
  - **30 of 43 company-screen controls disabled** with the measured reason shown next to them (13 wired).
  - 9 of 38 sliders missing from the catalog (named in the LIVE board).

## What the plan must contain

1. **Per blocked item, one row**: what it shows in AnyLogic · the exact data shape the frontend needs · the **well-defined dummy dataset** (deterministic, committed as data, each value documented with how it was chosen) · how it is wired · the swap path to real engine data when the module lands (the dummy must die by design, not by memory).
2. **The dummy-data honesty rule, designed in**: every dummy-fed element carries a visible **text badge** ("DEMO DATA" or Auke's preferred wording — offer him the choice as a lettered decision). **Never colour-only — Auke is colourblind**; shape/label always.
3. **The proof protocol** for "the GUI works": a scripted browser tour per screen against the live engine (what is clicked, what number/state proves it, screenshot per step for Auke), console-clean criterion, i18n rule (every new label through `labels.ts` — zero hardcoded strings added).
4. **Unit breakdown for execution**: each unit sized (AT), with done-when and gate (frontend: `npm run build` 0 errors + svelte-check + browser check; anything touching backend: the full anchor net). Order them demo-value-first.
5. **Decision points for Auke**, lettered (badge wording, which dummy items are worth it vs. porting the real module first, whether dummy data may appear in the Monday demo).
6. **What this plan does NOT cover**, stated: real ports of the 6 engine modules (that is the master-list's ground, Prompt 4), and anything on the hands-off list below.

## Hands-off list (identical in all four prompts — the plan must respect it and say so)

- **[PR #42](https://github.com/Zenmo/lux2/pull/42) is Auke's own — hands off entirely.** Not rebased, not merged, not "helpfully" fixed. Note: `labels.ts` is PR #42's ground — the plan must state how new labels land without colliding with it (likely: additive rows only, after #42 merges; make this explicit).
- **[PR #39](https://github.com/Zenmo/lux2/pull/39) and its loader files are Ate's to merge** — no unit may touch those files until he has.
- Issues #4, #9, #10, #13 are Ate's ground; #1, #2, #3, #5, #7 are Erik's design ground — proposals at most, never built.
- **No engine number moves** except via a lettered A-04 dossier answer from Auke. The frozen physics floor F1–F6 (enum order, initializer order, collection creation, summation loops) never moves.

## Style of the plan note

Numbers first; every claim carries its evidence (file:line, PR link, or measured value with the sha it was measured on); AT/HT split, never human-time equivalents; English; simple language, jargon in parentheses; sized units with done-when and gate.
