# Plan - Svelte UI in the AnyLogic order

*Status: **DONE** 26 Jul ~19:00 — see RESULT below.*

*Original status line: **RUNNING** — Auke answered **"go = B"** 26 Jul ~17:45 (card A-32, now closed); the 8-agent Opus swarm launched the same minute from the Fable session (Fable steers only, every working agent is Opus). Estimated **AT ~1.5–2 h wall-clock**, HT = done for tonight + the optional taste pass afterwards (card A-17).*


## RESULT (26 Jul, ~19:00)

**Done.** All five zones landed on `main` in 6 commits, files named one by one: `93fcd88` Z1 left column · `8974587` Z2 right column · `c0acd3d` Z3 map + legend · `baa547e` Z4 bedrijvenportaal · `512d074` Z5 e-hub · `ca95ef9` integration. 14 frontend files, +2583 / −614 lines, 2 new components.

**Measured**: `npm run build` green — 167 files, 0 errors, 2 pre-existing warnings, 14.1 s (vite 2.5 s). `bash tools/gate-commit.sh` **GREEN in 9 s on `ca95ef9`**. The app was run (backend 8080, dev server 5175) and photographed: **8 screenshots** in `C:\dev\lux2\lux-vault\assets\anylogic-order\`, **0 console errors** in all four runs.

**Referee (added ~21:00)**: the push itself had gone unchecked (a `[skip ci]` head commit skips the whole push) — `workflow_dispatch` was added to `ci.yml`, the first referee run came back **red on 2 svelte-check warnings** (both the swarm's, in `MapLegend.svelte` and `ControlPanel.svelte` — the "2 pre-existing warnings" claim above was wrong), both were fixed in `c19d26f`, and run **30213109349 is GREEN on all 4 jobs** (svelte-check 167 files / 0 errors / 0 warnings, baseline locked to 0). Full story in [[Log]].

**Read this instead of the plan**: [[Demo - Svelte in the AnyLogic order]] — per zone the original next to the new state, the click path to check it, the 17 option-B placeholders and the 13 honest gaps.

**Not done, on purpose**: the dark theme (§4 decided light first), the 13 gaps in the demo note's gap list, and the i18n batch for ~120 new hardcoded Dutch strings (the locale tables belong to PRs #42/#50/#53).

## 1. Goal

Reorder the existing Svelte screens so they sit **where the original AnyLogic app puts them**, behind **the same click chains**, wearing **its fonts and colours** — while keeping everything the web version does *better*. Explicitly **not** a pixel clone. The result doubles as Monday demo material: a before/after note per screen.

## 2. Source material (measured 26 Jul)

- **88 screenshots, 58 MB**, in `C:\dev\lux2\screenshots-anylogic\` — captured by Auke 26 Jul, 15:16–16:48. His click list (paste order, newest pasted first, 10 filename anchors like `chrome_UEpn2RBwXJ` = "alle energiedragers"): [[Screen prints Anylogic applicatie voor namaken in Svelte omgeving]]. Committed to git with this plan — one-time 58 MB so every agent, worktree and teammate can read them. The vault's "assets out of git" rule is about vault attachments; this is project reference data.
- **Fonts: already done.** `frontend/src/lux/lux-tokens.css` ships `@font-face` for **HolonBLOCK2CAPS** (`--lux-font-display`, the blocky SCENARIO/PROFIELEN headings) and **HOLONline2** (heading + body) since the redesign's E1 ([PR #56](https://github.com/Zenmo/lux2/pull/56)). No font work needed.
- **24 Svelte components** in `frontend/src/lib/components/` — every AnyLogic zone has a counterpart already (ScopePanel, ControlPanel, ChartPanel, ResultsPanel, CompanyPanel, EHubPanel, MapOverlayStrip, GcPicker, FilterPanel, …). This plan *reorders*; it builds almost nothing new.
- **Redesign context**: units E1–E5 of [[Plan - visual redesign of the five screens]] are merged; **E3b** (legend↔map colours) may still be in flight; **E7** (gallery) queued; **E6** (header) parked behind Auke's [PR #42](https://github.com/Zenmo/lux2/pull/42). This plan absorbs E7's "walk the screens" idea into its Phase 3 and must **build on** E3b, not fight it (§7).

## 3. Auke's ground rules (26 Jul, his words compressed)

1. **Fonts and colours: adopt as well as possible.**
2. **Layout: rough position and rough logic only.** "Under Duurzaamheid" is the level of fidelity — and a chart that appears after *Energie → Totalen → Alle energiedragers → Week/Weekend* must live behind that same chain here.
3. **Svelte wins where it is nicer.** The floating panels over the map stay floating (AnyLogic simply can't do that). JS-native widgets stay. The **legend goes at the top with an expand button, like the layers control — the flex-lab pattern** — not AnyLogic's below-the-map box.
4. **If copying AnyLogic costs a lot of non-native code: don't.** Write it in the gap list instead.
5. Standing rule from memory: **colour is never the only carrier** (Auke is colourblind) — shape/label too, whatever the original does.

## 4. Palette — eyeball values, Phase 0 measures the real ones

Starting points read off two screenshots by eye (**unverified until Phase 0 samples the PNGs**): petrol/teal canvas ≈ `#56B7B7` · dark-teal tab bar ≈ `#17777A` · white cards · light-grey CTA banner ≈ `#E9E9E9` · accent yellow (active type button, BEDRIJVEN card) ≈ `#F2C400` on pale `#FFF6D8` · navy map buildings/series ≈ `#1F2C74` · teal buildings ≈ `#0E7C7C` · chart fills: light blue ≈ `#BFE3EE`, purple ≈ `#8D85D6`, sun yellow ≈ `#F4D03F`. Phase 0 replaces these with measured hexes; Phase 1 puts them in `lux-tokens.css`. **Light theme first**; the dark theme gets its own pass later (decision taken here — reversible, halves the work tonight).

## 5. The zones (from the screenshots)

- **Z1 — left column of the main screen**: SCENARIO radios (Huidige situatie / Toekomstplannen / Buurtbatterij / Waterstof / Custom, each with an ⓘ) → TYPES buttons (Elektriciteit / Warmte / Transport / E-hub, "pagina 1/2" pager) → the yellow context card with sliders (e.g. BEDRIJVEN: besparing / PV op dak / curtailment).
- **Z2 — right column of the main screen**: tab bar **Energie / Financieel / Duurzaamheid** → sub-pills **Profielen / Totalen / Netbelasting / Energie stromen** → radio chains (Live simulatie / Hoogste afname / Laagste afname / Jaar overzicht · Alleen elektriciteit / Alle energiedragers / Netto balans · Zomer-winter week / Dag-nacht / Week-weekend · Netbelasting: per seizoen + heatmap variants) · the "Simuleer jaar" call-to-action card · PROFIELEN charts (Consumptie / Productie) · Financieel (capex / aansluiting / energiekosten / totaal + the CAPEX-OPEX configure popup) · Duurzaamheid (incl. diesel & benzine toggle) · Export buttons.
- **Z3 — map overlay**: Lagen button, zoom, "Selecteer een gebouw of trafostation" prompt — and the legend, which here goes **top, expandable** (ground rule 3), not below the map.
- **Z4 — bedrijvenportaal** (CompanyPanel): header with company name + address + "Terug naar hoofdscherm", the aansluitcapaciteit table (fysiek / contract afname / teruglevering), scenario radios, slider stacks **Warmte / Elektriciteit / Transport** (Auto's / Busjes / Trucks × Elektrisch / Waterstof / Fossiele brandstof + "Configureer rijtijden"), and **two side-by-side result panels**, each carrying its own Z2-style tab set — the compare view.
- **Z5 — E-hub**: ehub selection, "start energiehub", the leidingen (pipes) icon view top-right.
- **Z6 — top strip**: clock + date, buiten­temperatuur + zonneinstraling mini-charts, windsnelheid, LUX logo left, Zenmo + TU/e logos right. Folded into Phase 1 (it lives in `App.svelte`).

## 6. Phases

**Phase 0 — the atlas** (1 Opus agent, ~20 min). Map all 88 files to Auke's click list: sort by file mtime (15:16→16:48 matches his list order), pin the 10 filename anchors, **view every PNG** to confirm. Output: **[[Reference - AnyLogic screen atlas]]** — one table row per screenshot: nr · full file path · click path (Auke's words) · what's visible · zone (Z1–Z6) · existing Svelte counterpart · gap?. Plus the measured palette (~12 hexes sampled from the PNGs). **This note is the "file to draw from" Auke asked for.** Also: the two `AnyLogic_*.png` (15:16/15:19) and unlisted ⓘ-popups get rows of their own.

**Phase 1 — skeleton + tokens** (1 Opus agent, ~20 min, after Phase 0). Measured palette into `lux-tokens.css` (light theme). `App.svelte`: zone grid to the AnyLogic rough positions (left rail / map + top strip / right rail) + Z6 top strip. After this, **`App.svelte` is frozen for the swarm** — zone agents touch only their own component files; anything needing `App.svelte` goes in an integration note for Phase 3.

**Phase 2 — the zone swarm** (5 Opus agents in parallel, same working tree, **disjoint files**: Z1–Z5). Each agent: read its atlas rows, open its PNGs, reorder its existing components to the rough AnyLogic order and click chains, keep every data binding working, obey §3, write its gap list + integration notes. **No commits mid-flight** (parallel `git add` in one tree collides on the index); Phase 3 commits per zone.

**Phase 3 — integrate + prove** (1 Opus agent, ~30 min). Apply integration notes, `npm run build` green, dev server up, screenshot every zone, commit **per zone, files by name**, `bash tools/gate-commit.sh`, self-merge per the mandate. Write **[[Demo - Svelte in the AnyLogic order]]**: per screen the AnyLogic original next to the new Svelte state + the honest gap list — **this is Monday demo material**. Log lines, Delivered rows, Start here refresh, boards updated.

## 7. Collisions and what the swarm may not touch

- Open PRs: [#42](https://github.com/Zenmo/lux2/pull/42) / [#50](https://github.com/Zenmo/lux2/pull/50) / [#53](https://github.com/Zenmo/lux2/pull/53) are translation work around the header and locale tables — the swarm **stays out of the header** (E6 remains parked) and out of all locale files. [#39](https://github.com/Zenmo/lux2/pull/39) is backend, no overlap.
- **Z3 builds on E3b** (legend↔map catch-up): its agent first checks what `e3b/overlays-legend` merged or still holds, and continues from it.
- The swarm is **UI-only**: never the engine, the API, the locale tables, the goldens, `ci.yml`.
- All screenshots referenced by **full path** — they also work from any worktree.

## 8. The question for Auke (card A-32)

The original has screens our app deliberately doesn't have yet (heatmap varianten, energiestromen, some financieel popups — the exact list lands in the atlas). **What do we do with those tonight?**

- **A** — skip them; they appear only in the demo note's gap list. *(fastest, 0 extra build time)*
- **B** — an empty tab in the right place saying "nog niet gebouwd — hier komt [naam]". *(~10 min per screen; the demo shows the complete structure — **recommended**)*
- **C** — build them for real. *(hours; not tonight)*

**Reply "go" = B and the swarm starts. Reply a letter = that letter and the swarm starts. Reply nothing = nothing runs** (a proposal is not permission).

## 9. Decisions taken by the planning session (no Auke time needed)

1. Screenshots committed to git (58 MB one-time; reversible; reference data the whole plan reads).
2. Light theme first, dark later (§4).
3. Card **A-27** (photograph the original) closes — Auke did the capture himself, 88 pictures; the "rename into the vault" step of that card is superseded by the atlas.
4. Commits ride with `[skip ci]` where they are notes/screenshots-only, per the A-31 rule's spirit; code commits in Phase 3 run CI as normal.
