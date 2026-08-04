# Prompt 3 — plan the visual redesign

*Written 25 Jul evening by Fable on Auke's instruction. Paste this whole note into a fresh Opus session as its first message. It is one of four parallel plan-making prompts (Prompts 1–4 in `Plans\`), one per priority Auke set.*

> **STATUS 25 Jul late evening: FULFILLED — do not paste this into a session.** Auke had the Fable session make the plan directly; it exists at [[Plan — visual redesign of the five screens]] with the measured baseline folded in. The letters and the go live on card **A-20**. Two of this prompt's stated facts were corrected by measurement: the `_alp\` reference path does not exist on this machine (the five REMAKE_SPEC notes are the surviving extraction, and they already name the remake fonts), and the LUX fonts do ship — the real gap is that the body font (Mulish) is declared but never loaded.

---

## Mission — a PLAN, not the work

Auke's priority 3, in his words: make the screens **watchable** — "in terms of where all the items are, which fonts are used, etc. which I'm pretty sure they are not yet." This is card **A-17** on [[Auke's board]]: the screens should not just have the same functionality as the AnyLogic remake (Bas & Kofi's design) but *look* right too. Your job is to plan that beauty pass, measurement first. You do not execute any of it.

## Permission boundary — read this twice

You have permission for **exactly one deliverable**: write `lux2-vault\Plans\Plan - visual redesign of the five screens.md` and commit **that single file** (`git add` it by name, numbers-first English commit message, push; if push is rejected: `git pull --rebase`, push again). Nothing else changes: no code edits, no other file writes or renames, no PRs, no merges, no branches, no worktrees, no installs, no servers left running (you may start backend/frontend read-only to look at the screens; stop them before you finish), no GitHub writes. Research is read-only; any helper agents you hire must be read-only and never run git. **A plan is not permission** — execution starts only after Auke has read the plan and explicitly said go. When your note is committed and pushed, say so in one sentence and stop.

## Read first (in this order)

1. `CLAUDE.md` → [[Workflow]] (auto-loads; the working agreement)
2. [[Fable session brief — conduct the rest of the weekend]] — roles, hands-off list
3. Card **A-17** on [[Auke's board]] — the two measured starting points (font rights; no reference screenshots)
4. The five REMAKE_SPEC notes in `Plans\` — the visual contracts ("Levels") per screen
5. `frontend\src\` — all components, `app.css` / global styles, `index.html` (what fonts actually load)
6. The two styleguides available on this machine for comparison: `C:\dev\lux-refactor\styleguide\` and `C:\dev\flex-lab\styleguide\` (+ `styleguide.html`)

## The measured starting position (with sources)

- The five screens are merged (PRs #17, #25, #37, #38, #40), built fast, function-first. **Verified in a live browser 25 Jul evening**: full shell renders (welcome dialog, map with 8 overlay buttons, dataset tabs, 5 scenario buttons, 3 slider tabs with paging, 9 chart-mode tabs, dark-theme toggle), 0 console errors on load.
- **Fonts**: screen 1 deliberately ships **LUX fonts instead of the remake's embedded fonts** — declared as a deviation in [PR #17](https://github.com/Zenmo/lux2/pull/17). "The same fonts" is a **licence decision before it is a design one** (A-17's own wording).
- **No reference screenshots of the AnyLogic remake exist** — A-01's capture step (step 10 of [[Machine 2 setup]]) never ran, so "looks the same" currently has no picture to be measured against. The remake sources are on disk read-only: `C:\dev\lux-refactor\zero_Interface-Loader-main\_alp\` (and the two sibling remake clones) — layout/positions/fonts can partly be **read from the `.alp` XML** (Levels: positions, sizes, fonts per control) even without screenshots.
- **The colour-blind rule is standing** (Auke is colourblind): colour never carries meaning alone — every state pairs colour with shape, icon or label; each screen's done-when includes a colour-blind pass ([[Task board]], accessibility item).

## What the plan must contain

1. **An audit first**: the plan's first unit measures the current state — fonts loaded vs. fonts the remake specifies (read from the `.alp` Levels XML), hardcoded px/colors/inline styles counted per component with file:line, spacing and heading inconsistencies between the five screens, contrast and focus-state gaps, colour-only meanings still present.
2. **The reference problem, solved or honestly parked**: how "looks the same" gets a measuring stick — (a) Auke captures remake screenshots (his hands, ~30 min, AnyLogic must open the model — the abort rule from A-01 applies), (b) reading the `.alp` Levels XML for positions/fonts/sizes as a partial substitute, (c) proceeding on taste with post-hoc fix tickets. Present as lettered options with what each buys.
3. **The font decision, lettered for Auke**: name the remake's embedded fonts (from the `.alp`), their licence status as far as readable from disk, and the options (obtain licence / closest free equivalent / keep LUX fonts as declared deviation). **No font ships without Auke's letter.**
4. **A design-token unit**: one place for spacing/type-scale/colors (CSS custom properties), so "consistent" is enforced by structure rather than discipline — screens stay registry-driven, no hardcoded markup (the standing G4 constraint).
5. **Per-screen redesign units** with done-when: matches spec Levels (or the chosen reference), 0 new hardcoded strings (i18n table), colour-blind pass, `npm run build` 0 errors + svelte-check, browser check with screenshots for Auke's taste pass (post-hoc, produces fix tickets, blocks nothing — the A-03 pattern).
6. **Sizes**: AT per unit; HT = Auke's taste passes and the two lettered decisions.
7. **What this plan does NOT cover**, stated: new functionality (Prompt 1's ground), i18n hardening (card A-19, Auke decides separately).

## Hands-off list (identical in all four prompts — the plan must respect it and say so)

- **[PR #42](https://github.com/Zenmo/lux2/pull/42) is Auke's own — hands off entirely.** It touches `ControlPanel.svelte` and `labels.ts` ground; the plan must state how redesign units avoid colliding with it (likely: header/ControlPanel units wait until #42 merges; make this explicit per unit).
- **[PR #39](https://github.com/Zenmo/lux2/pull/39) and its loader files are Ate's to merge** — no unit touches them.
- Issues #4, #9, #10, #13 are Ate's ground; #1, #2, #3, #5, #7 are Erik's design ground — proposals at most, never built.
- **No engine number moves.** This is frontend-only ground; anything that would need a backend change gets listed as input for Prompt 4's master list instead.

## Style of the plan note

Numbers first; every claim carries its evidence (file:line, PR link, or measured value with the sha it was measured on); AT/HT split, never human-time equivalents; English; simple language, jargon in parentheses; sized units with done-when and gate.
