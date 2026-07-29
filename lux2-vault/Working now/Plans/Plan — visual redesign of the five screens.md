# Plan — visual redesign of the five screens

*Status: **waiting on Auke** (card **A-20**) · Written: 25 Jul 2026, late evening, by the Fable session on Auke's direct instruction ("read prompt 3 and make a plan") · Index: [[Plans]] · Commissioned by: [[Prompt 3 — plan the visual redesign]] · Board card it serves: **A-17***

**Nothing in this note is executed.** No code changed while writing it; every measurement below was read-only. Execution starts only after the two letters and the go at the top are typed.

---

## 1. Your two sittings — the whole of your involvement

This plan is structured so you are needed **exactly twice**. Everything else runs without a single question to you; anything a session would want to ask gets parked honestly and queued for sitting 2.

**Sitting 1 (now, ~20–30 min): read §2–§4, type three answers below.**

- **Answer F (fonts):**
- **Answer R (reference):**
- **Answer go (unit list §5, veto any unit by its letter):**

*Same sitting, zero extra lead time, if you feel like it: cards A-04 (four dossier letters) and A-19 (UI-text letters) are also sitting ready — they are separate decisions and stay separate cards.*

**Sitting 2 (after execution, ~30–45 min): the batched taste pass** — walk the five screens in the live app (NL + EN, light + dark), with a before/after screenshot gallery next to it. Reactions become fix tickets (the A-03 pattern); they block nothing. That closes A-17.

Your optional third block: **R3** below asks ~45 min of your hands on machine 2. It upgrades sitting 2 and blocks nothing; skip it and the plan still runs.

---

## 2. The measured starting position (all measured tonight on `317c645` unless another source is named)

**The screens.** Five screens merged and verified live (PRs [#17](https://github.com/Zenmo/lux2/pull/17) · [#25](https://github.com/Zenmo/lux2/pull/25) · [#37](https://github.com/Zenmo/lux2/pull/37) · [#38](https://github.com/Zenmo/lux2/pull/38) · [#40](https://github.com/Zenmo/lux2/pull/40)), built function-first in one day. 24 Svelte components (`frontend\src\App.svelte` + 23 under `frontend\src\lib\components\`).

**A token layer already exists** — `frontend\src\lux\lux-tokens.css` + `lux-components.css` + `dataviz-tokens.css`: 4-px spacing scale, 12–48 px type scale, radii, light/dark themes, and its own rule at `lux-tokens.css:5`: *never hardcoded hex in UI code*. So the token unit below is **extend and enforce**, not invent.

**The rule is broken in 10 of 24 components.** Raw grep counts (they include a few SVG fills and comments — E0 refines to a per-line fix list):

- **104 hardcoded hex colours** in 10 files: MapView **53**, App **22**, Onboarding **15**, FilterPanel 4, EHubPanel 4, CustomButton 2, ChartPanel 1, CapacitySharingModal 1, MapOverlayStrip 1, GcPicker 1. Example: `Onboarding.svelte:91` hardcodes `#ffd23f` for the LUX wordmark instead of a token.
- **49 inline `style="` attributes** in 9 files: App **25**, ResultsPanel 6, MapView 5, MapOverlayStrip 4, Logo 3, Onboarding 3, Skeleton 1, InfoPopover 1, ChartPanel 1.
- MapView's 53 are the big caveat: most look like **map data-paint** (layer colours), which is data-viz, not chrome — they belong in `dataviz-tokens.css` with colour-blind pairing, not in a blind sweep. E0 classifies before anything moves.

**Fonts — the real state, which corrects two claims in Prompt 3:**

- The LUX brand fonts **do ship and do build in**: `frontend\src\lux\fonts\HolonBLOCK.otf` + `HOLONline.otf` exist, with hashed copies in `frontend\dist\assets\` — so the @font-face declarations resolve.
- **The body font never loads.** `--lux-font-body` names **Mulish** (`lux-tokens.css:30`) but there is no @font-face for it, no file in the repo, and no font link in `index.html` — so every line of body text silently renders the fallback (**Segoe UI** on Windows) today. This is the largest single "doesn't look right" cause found tonight, and it is invisible in the code review that merged the screens.
- **The remake's embedded fonts are already known** — no .alp reading needed: the restyle signature is **`HOLONline2` / `HolonBLOCK2` "embedded across all 18 agents"** ([[REMAKE_SPEC - UI_Results header + charts]] lines 48 and 429), with per-control records like HOLONline 14 CENTER `#696969` ([[REMAKE_SPEC - UI_EnergyHub + UI_company + UI_Tabs + tabArea]] §"tabArea"), HOLONline2 11 (scenario combobox), HOLONline2 14 (scenario radio group), and AnyLogic-default **Dialog 10/11 on native controls**. The `*2` variant files themselves are **not on this machine** (checked: no .otf besides the two LUX ones anywhere in lux2).

**The reference situation, corrected:** Prompt 3 points at `C:\dev\lux-refactor\zero_Interface-Loader-main\_alp\` — **that path does not exist**. A repo-wide `*.alp` glob over `C:\dev\lux-refactor` finds exactly **2** files, both *demo models* (Bedrijventerrein, Woonwijk), not the interface. The remake interface/results clones lived in a closed session's scratchpad (`scratchpad\il-remake\_alp\`, `scratchpad\ru-remake\_alp\` — [[REMAKE_SPEC - Zero_Interface shell]] header). **The five REMAKE_SPEC notes are the surviving extraction**, and they are control-complete for the load-bearing items: all 15 native controls by name, 8+1 overlay slots, 358 named shapes reconciled, slider widths (355–360 px), rect geometry (92.5×92.5), fonts and colours per control, the CustomButton 4-state styling model. **No screenshots of the remake exist anywhere** (`lux2-vault\assets\` is empty; A-01's capture step never ran).

**Guard rails that stand regardless of any letter:** colour never carries meaning alone (Auke is colourblind — every state pairs colour with shape/icon/label); the 238-row i18n table (`frontend\src\lib\i18n\labels.ts`) is extended only via its own workflow, and the **≥ 345 hardcoded strings are A-19's ground — this plan must not move them**; no engine number moves (frontend-only ground).

**Open PRs:** [#42](https://github.com/Zenmo/lux2/pull/42) is **Auke's own** (branch `a16/bilingual` — `labels.ts` + header/ControlPanel ground) and [#39](https://github.com/Zenmo/lux2/pull/39) is **Ate's**. Both hands-off; §6 says per unit how collisions are avoided. Also on record: three stale `agent-*` worktrees plus `a16-bilingual` sit under `.claude\worktrees\` — execution sessions take **fresh** worktrees and never glob into that directory (tonight's font search tripped over them; a build there would be worse).

**CI instruments available:** three independent jobs — svelte-check **27 s**, compile + fast tests **~3 m**, anchors **~6.5 m** (run 30162706431); `tools\gate-commit.sh` **3 s**; `tools\wait-for-ci.sh` for anything a teammate will read.

---

## 3. Letter F — the font decision (nothing ships a font without your letter)

|        | Option                                                                | What it means                                                                                                                                                                                                                                                                                                                                                                                     | Cost                                           | Risk                                                                 |
| ------ | --------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------- | -------------------------------------------------------------------- |
| **F1** | **Keep the LUX set, and actually load the body font** *(recommended)* | HOLONblock/HOLONline stay for display/headings (already shipped); **Mulish gets a real @font-face + committed .otf/.woff2** so body text stops falling back to Segoe UI. Mulish is a Google Fonts family under the **SIL Open Font License** — free to embed; the licence file rides along in the repo. The deviation from the remake's `*2` fonts stays declared, as PR #17 already declared it. | ~0.5 h AT inside E1                            | Verify the OFL licence text on download (2 min); no other risk found |
| **F2** | Hunt the remake's `HOLONline2` / `HolonBLOCK2`                        | Re-clone the remake repos (read-only) and extract the embedded `*2` .otf files; establish whether Zenmo may embed them in a web app (they are presumably HOLON's brand fonts — rights unverifiable from this machine tonight).                                                                                                                                                                    | 0.5–1 h AT + an unknown-length rights question | These are our (Zenmo's) fonts. Designed for us and bought by us.     |
| **F3** | Declare the system stack as intended                                  | Delete the Mulish reference; `Segoe UI/system-ui` becomes the *deliberate* body font.                                                                                                                                                                                                                                                                                                             | ~0.1 h AT                                      | Screens keep today's look; the styleguide's body font stays unused   |

*Recommendation and why: F1. The LUX styleguide (`C:\dev\lux-refactor\styleguide\`, mirrored in `C:\dev\flex-lab\styleguide\`) is the design authority the team owns; the remake's `*2` variants are unobtainable tonight and PR #17 already declared the deviation. F1 also fixes the one measurable font bug (body font never loads). F2 can still happen later as its own small unit if the rights answer arrives.*

## 4. Letter R — what "looks the same" is measured against

| | Option | What it means | Cost | What it buys |
|---|---|---|---|---|
| **R1** | Specs are the reference | The five REMAKE_SPEC notes (positions, sizes, fonts, colours, state models per control) are the measuring stick; where a spec is silent, taste decides and sitting 2 corrects. | 0 extra | A per-control checkable reference that already exists; no pixel-perfect claim where the spec is silent |
| **R2** | R1 **+ re-clone on demand** *(recommended)* | When a unit hits a spec gap that matters, it re-clones the remake repos read-only into a scratchpad and reads the Levels XML for that control (repos were reachable 3/3 on 25 Jul). | 0.5–1 h AT once, only if triggered; 0 HT | Closes spec gaps without waiting on anyone |
| **R3** | R1/R2 **+ your screenshots** | You spend ~45 min on machine 2: open the remake in AnyLogic (A-01 step 10, **abort after 30 min if the model won't open**), screenshot every screen/tab into `lux2-vault\assets\remake\`. | ~45 min HT, whenever you like | Side-by-side pictures for sitting 2; the only option that lets "looks the same" be judged visually against the real thing |

*Recommendation and why: **R2 now, R3 whenever it suits you** — R3 upgrades sitting 2 but blocks nothing, so it never sits on the critical path. Pure taste (no reference) was considered and rejected: the specs exist and are cheap to check against, so ignoring them would be a choice to know less.*

---

## 5. The units (execution — starts only on your go)

Every unit: own worktree, own PR, self-merged on green per the standing mandate. Per-unit gates in §7. AT figures are **estimates, unverified** — calibration in §8.

| | Unit | Files it owns | What changes | AT est. |
|---|---|---|---|---|
| **E0** | **Finish the audit** (read-only, produces `Plans\Audit - visual state of the five screens.md`) | none (writes 1 vault note) | Tonight's raw counts refined to a per-line fix list: every hex/inline-style/off-scale-px classified **chrome vs data-paint vs SVG-inherent**; spacing/heading inconsistencies between the five screens tabulated; contrast + focus-state gaps; colour-only meanings inventoried. The MapView-53 classification decides E3's real size. | 0.75–1.5 h |
| **E1** | **Fonts + tokens** (the structural unit — lands first, alone) | `lux-tokens.css`, `lux-components.css`, `dataviz-tokens.css`, `app.css`, `index.html`, font files | Letter F implemented (F1: Mulish @font-face + files + preload). Token gaps the audit found get tokens (only ones ≥2 components need). Data-paint palette for the map moves into `dataviz-tokens.css` with colour-blind pairing. **After E1, the shared CSS files are frozen — no later unit edits them.** | 1–2 h |
| **E2** | **Shell minus header** | `Onboarding.svelte`, `Panel.svelte`, `KpiCard.svelte`, `Skeleton.svelte`, `InfoPopover.svelte`, App.svelte **layout regions only** | 15 Onboarding hex + App layout inline styles → tokens; spacing/heading scale per spec; welcome dialog matches [[REMAKE_SPEC - Zero_Interface shell]]. **Does not touch App's header markup or `ControlPanel.svelte`** (that is E6, behind PR #42). | 1–1.5 h |
| **E3** | **Map screen** | `MapView.svelte`, `MapOverlayStrip.svelte`, `GcPicker.svelte` | Chrome hex → tokens; data-paint → the E1 dataviz palette; overlay buttons get the spec's CustomButton **4-state visual model** (styling only — any missing state *behaviour* is Prompt 1 ground, listed not built); overlay legend readable without colour. | 1.5–2 h |
| **E4** | **Panels** | `CompanyPanel`, `CapacitySharingModal`, `EHubPanel`, `ScopePanel`, `FilterPanel`, `Checkbox`, `Dropdown`, `Slider`, `SegmentedControl` | The 4+4+1+1 hex and per-panel font/spacing drift → tokens; control geometry to spec (slider widths 355–360 px, 92.5×92.5 tab rects, HOLONline 14 `#696969` labels — all from the spec notes); one consistent panel header pattern. | 1.5–2 h |
| **E5** | **Results + charts skin** | `ResultsPanel.svelte`, `ChartPanel.svelte`, `CustomButton.svelte`, chart *style* config in `charts.ts` | 6+1 inline styles + 2 hex → tokens; chart fonts/colours through dataviz tokens; series distinguishable without colour (markers/direct labels). **`charts.ts` strings are untouchable (A-19 ground) — style values only.** | 1–1.5 h |
| **E6** | **Header + ControlPanel** — **parked until PR #42 merges** | App.svelte header region, `ControlPanel.svelte`, `Logo.svelte`, `ThemeToggle.svelte` | Header layout/typography to spec, NL/EN switch styled in place, Logo's 3 inline styles → tokens. If #42 is still open when everything else is done, this unit **stays parked and the plan closes without it**, honestly noted. | 0.5–1 h |
| **E7** | **Cross-screen QA + gallery** | none (writes assets + 1 log entry) | Full walk: 5 screens × NL/EN × light/dark; 0 console errors; before/after screenshot gallery into `lux2-vault\assets\redesign\` (assets stay out of git per vault rule — the gallery lives on this machine, sitting 2 happens here or in the live app). | 0.5–0.75 h |
| **E8** | **Fix wave after sitting 2** | whatever the tickets name | Your taste-pass reactions, batched, same-day. | 1–2 h |

## 6. Sequencing and parallelism

```
go → E0 → E1 → ┬ E2 ┬ → E7 → sitting 2 → E8 → A-17 done
               ├ E3 ┤
               ├ E4 ┤
               └ E5 ┘        E6 joins whenever PR #42 merges (before or after E7)
```

- **E0 → E1 are sequential** (the audit's classification feeds the token set; the token set feeds everything).
- **E2–E5 run in parallel worktrees (2–3 sessions)** — they own disjoint component files, and the shared CSS is frozen after E1, so merges can't collide.
- **E6 is the only unit gated on someone else** (Auke's #42). It joins whenever that merges; nothing else waits for it.
- Sessions never ask Auke anything mid-run; a genuine blocker means the unit ships without the blocked part and the gap goes on the sitting-2 list.

## 7. How every unit is checked (instruments, not intentions)

1. `bash tools/gate-commit.sh` green before the PR (3 s), CI **3/3 green on the pushed head** before merge; `wait-for-ci.sh` for anything a teammate will read.
2. svelte-check **0 errors, warnings ≤ 1** (the CI baseline).
3. **0 new hardcoded visible strings**; `labels.ts` only via its workflow; the ≥ 345 backlog strings not moved (grep count may only go **down or stay equal**, never up).
4. **Hex/inline-style counters go down and are reported**: each unit's PR body states before → after counts for its files (e.g. "MapView 53 → n chrome-0 remaining").
5. **Spec spot-check per screen unit**: ≥ 10 control-level values (position/size/font/colour) checked against the REMAKE_SPEC note — each either matches or is logged as a named deviation with one line of why.
6. **Colour-blind pass named in the PR body**: which states pair colour with which shape/icon/label.
7. **Before/after screenshot pair in every PR body**; full gallery at E7.
8. App smoke after each merge: backend 8080 + frontend 5175, 0 console errors, both themes, both languages.

## 8. Sizes — AT / HT / lead time, kept apart

| Quantity | Estimate | Basis |
|---|---|---|
| **AT** (AI wall-clock build work) | **9–14 h** = E0–E7 ≈ 8–12 h + E8 ≈ 1–2 h | Calibration: the five screens were *built* function-first in one day (PRs #17–#40, 25 Jul); a restyle pass per screen is smaller than its build. **Unverified estimate** — re-forecast with measured actuals after E1 lands, in the LIVE board. |
| **HT** (your real work) | **~1–1.5 h in exactly 2 sittings**: sitting 1 ≈ 20–30 min, sitting 2 ≈ 30–45 min; + optional 45 min (R3 capture) | The two-sitting structure in §1 |
| **Lead time** | **One focused day of execution** after sitting 1: E0+E1 ≈ 2–3.5 h wall, E2–E5 parallel ≈ 2.5–4 h wall, E7 ≤ 1 h. The calendar span is set by when your two sittings land and by PR #42 (E6 only). Sitting 1 tonight → sitting 2 tomorrow evening is feasible; Monday-morning sitting 2 also works. | A property of the sitting rhythm, not of the work |

Capacity note for [[Prompt 4 — plan the seven-day master list]]: this plan claims roughly **one day of session capacity**; arbitration between the four priorities is that plan's ground, not this one's.

## 9. Risks

| Risk | How likely | What we do |
|---|---|---|
| PR #42 stays open a while | possible — it's Auke's own pace | Only E6 waits; plan closes without it and says so |
| MapView's 53 hex are mostly data-paint and the sweep would wreck the map | likely (that's why E0 exists) | Classification gates E3; data-paint moves only into the paired dataviz palette |
| The `*2` fonts turn out obtainable + licensed later | unknown | F1 doesn't foreclose it: a later 0.5 h unit swaps @font-face sources; letter F2 reopens as its own card |
| Spec silent on something that matters visually | certain somewhere | R2 clone-on-demand; still silent → taste + sitting-2 ticket, never a mid-run question to Auke |
| Parallel units collide in git | low — disjoint files, shared CSS frozen after E1 | Sequencing rule in §6; any collision = the later merge rebases (standing mandate) |
| Estimates wrong | real; they are unverified | §8 re-forecast after E1 with measured actuals; nothing is promised to a calendar date |

## 10. What this plan does NOT cover (Prompt 3 §7, respected)

- **New functionality** — Prompt 1's ground (e.g. overlay button *behaviour* gaps found by E3 get listed there, not built here).
- **i18n hardening** — card **A-19** entirely: the ≥ 345 hardcoded strings, generator/CI guard, key-display mode, server-sent vocabulary (`App.svelte:741`). This plan only guarantees it makes that backlog no bigger.
- **PR #42** (Auke's) and **PR #39** (Ate's) — untouched; issues #4/#9/#10/#13 (Ate) and #1/#2/#3/#5/#7 (Erik) — untouched; **no engine number moves** (frontend-only plan; anything needing backend goes to Prompt 4's list).

## 11. Decision

**Answered by Auke in chat, 26 Jul: "F2, R2+R3, Go go go."** Processed the same hour; card A-20 → Done.

- **F2** — the app ships the remake's own embedded fonts, `HolonBLOCK2` + `HOLONline2`. Rights settled by Auke on 25 Jul in §3: *"These are our (Zenmo's) fonts. Designed for us and bought by us."* Consequence: `Mulish` leaves the token set — the remake has no third font, so body text becomes `HOLONline2`, exactly like the remake. Whether the `*2` files differ in shape from the already-shipped `HolonBLOCK.otf` (16,960 B) / `HOLONline.otf` (35,956 B) is unverified until extraction reports (byte-compare + hash).
- **R2** — the REMAKE_SPEC notes are the reference; remake repos re-cloned read-only on demand for spec gaps.
- **R3** — Auke's screenshot pass is card **A-27** on [[Auke's board]] (~45 min on machine 2, upgrades sitting 2, blocks nothing).
- **go** — execution started 26 Jul: E0 (audit) + the F2 font extraction launched in parallel as background agents; E1 follows when both report. Nobody asks Auke anything until sitting 2.

**Execution state (26 Jul, early morning):** E0 done (`6549ba7`) · E1 merged (`ecef7fa`, PR #56) · E3 merged (`cb46a78`, PR #61 — on locally reproduced gates, CI billing-blocked; first post-billing `main` run is the retroactive referee) · E2 ([#59](https://github.com/Zenmo/lux2/pull/59)), E4 ([#60](https://github.com/Zenmo/lux2/pull/60)), E5 ([#58](https://github.com/Zenmo/lux2/pull/58)) **done, gated green locally, queued unmerged behind the GitHub billing outage (card A-30)**. Post-wall order: merge #58/#59/#60 → **new unit E3b** (`overlays.ts` rewire + App.svelte legend swatches — the legend↔map divergence E3's merge created, plus the 5th ramp copy with the deuteranopia-11.6 pair) → E7 QA + gallery → E6 whenever Auke's #42 merges → sitting 2 → E8. The units' sitting-2 lists live in their PR bodies; E7 collects them.

**F2 extraction result (26 Jul, measured):** the remake repos embed **no fonts at all** — 3 of 3 cloned read-only (`zero_Interface-Loader` `0bd8ce0d`, `zero_results_UI` `fa9bf68d`, `Demo_Bedrijventerrein` `82c901f0`), 349 files, 0 `.otf/.ttf/.woff`; the model references the families by name (~828 `HOLONline2` refs incl. casing variants, 68 `HolonBLOCK2`) and expects them installed on the machine. The real `*2` binaries were found in Zenmo's own house-style package, `C:\dev\flex-lab\docs\zenmo huisstijl\HOLON lettertypes\`: **`HolonBLOCK2CAPS.otf`** (23,904 B) and **`HOLONline2.otf`** (43,512 B). Verdict vs the shipped v1 pair: **different outlines** (SHA-256s differ; the shipped v1 files are byte-identical to that folder's v1 copies, proving the same lineage), **identical character coverage** (150/150 and 168/168 codepoints, same format and upem) — drop-in safe. `@font-face` must use the internal names `HolonBLOCK2CAPS` / `HOLONline2`. **One named deviation for E1**: the model writes `HolonBLOCK2` 68 times but no file of that name exists anywhere on this machine, and Zenmo's own 2026 template embeds exactly `HolonBLOCK2CAPS` + `HOLONline2` + `Muli` — so E1 ships `HolonBLOCK2CAPS` as the display font and declares this in its PR. Fonts + `PROVENANCE.txt` staged in the session scratchpad (`fonts-f2\`); clones kept for R2 spec-gap reads. E1 additionally waits on the frontend unlock (card A-28 on [[Auke's board]]).
