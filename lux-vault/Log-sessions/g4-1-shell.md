# G4-① main shell — session log

Screen ①: the remake's MAIN SHELL in the existing Svelte frontend (`frontend\src\`), built in an isolated
worktree against the existing 51-control catalog. Sources: [[REMAKE_DELTA - results]] §1 (UI_Results shell),
[[REMAKE_DELTA - interface]] §3 (tabArea page system), and the remake `_alp` sources for verbatim Dutch.

## 2026-07-25 — shell landed

**What was built (3 commits, frontend-only, `backend\` untouched):**

1. **`frontend\src\lib\i18n\labels.ts` — the string-extraction table.** 39 rows, `nl` filled / `en` empty,
   read through `t(key)`; 20 rows carry a verbatim-from-remake provenance marker
   (`map_resultsUIModeToName`, `map_chartTypeToName`, the header `TextCode`, `f_setSelectedObjectText`,
   `f_updatePageIndicator`), 4 are marked lux2-only. `translationCoverage()` returns the i18n-lint number
   (39 total / 0 translated today). Every visible string in the new/changed components comes from here.
2. **`frontend\src\lib\components\CustomButton.svelte`** — one generic component mirroring
   `Class.CustomButton.java`'s API surface (`selected` / `visible` / `enabled`, optional icon, rounded rect +
   label). LUX tokens only; the selected state carries **three non-color cues** (check mark, 2 px ring, bolder
   type) because meaning-by-color-alone is unusable for the lead developer.
3. **`frontend\src\lib\results.ts`** — the mode model, all data: `MODES` (Energie → Financieel →
   Duurzaamheid), `MAX_CHART_SLOTS = 6`, per-chart `mode` + remake `OL_ChartTypes` name, and
   `CHART_SELECTION` as the stand-in for `settings.resultsUISelectedChartTypes_*` (demo project's lists
   verbatim; the Energy list deliberately asks for 8 so the 6-slot rule is observable). `loadedCharts()` ports
   `f_initializeChartSelection_*` (wrong-mode/unknown dropped with the original's message, PROFILES forced
   first, tail trimmed past 6 with the original's trace, memoised so the trace fires once);
   `activeModes()` ports the add-order rule.
4. **`ResultsPanel.svelte`** — old category tab bar + scrolling stack of chart cards replaced by the remake
   header (sentence + 3 mode buttons + 6 chart slots) and ONE chart at a time in a large canvas
   (220–300 px → 380 px). KPI tiles stay, promoted to an always-on strip (the remake left KPISUMMARY in no
   mode list). `App.svelte`: results dock 440 → 560 px from 1600 px viewport width (additive media query).
5. **`ControlPanel.svelte`** — the tabArea page system: one page per catalog group, `gr_pageIndicator`
   equivalent ("Pagina i/n" verbatim, arrows, wrapping, hidden at ≤ 1 page). The remake's finer split
   (households1/2, companies1/2) is a tab-agent contract the catalog does not carry yet — flagged for G2/G3.

**Gate — `npm run build` exit 0, 7.5 s** (vite 1.55–1.69 s), 745 modules, svelte-check 0 errors,
1 known pre-existing warning (`ControlPanel.svelte:20`, not chased).

**Browser verification** (worktree dev server on :5188 — port 5175 was already held by another session's
server; live engine on :8080 via `:merged:runCatalogServer`, dataset bedrijventerrein, 223 GCs). Observed:

| Check | Evidence (DOM) |
|---|---|
| Header sentence | `h2` = `Je bekijkt nu naar resultaten van: het volledige gebied` |
| Sentence updates on scope | after selecting a connection on the map and returning: `Je bekijkt nu naar resultaten van: addressuid.0505010000086698` |
| 3 mode buttons | `Energie:true`, `Financieel:false`, `Duurzaamheid:false` (`#mode-tab-*`, aria-selected) |
| Mode switch re-labels slots | Financieel → 4 slots `CAPEX / Aansluiting / Energie kosten / Totaal`, slot 0 auto-selected, panel "CAPEX & OPEX"; Duurzaamheid → 1 slot `CO2 Uitstoot` |
| 6-slot rule | Energie shows exactly 6: `Profielen, Totalen, Netbelasting, Energie stromen, Opslag, Balans`; console: "More than 6 Energy charts have been selected … ChartType: apparaten has been removed." + same for GTO |
| Chart slot switches chart | clicking slot 5 → `Balans:true`, panel "Netto elektriciteitsbalans (jaar)" |
| Large canvas | chart canvas 380 px (was 200–232 px); results dock 560 px at 1680 px viewport |
| KPI tiles stay | 7 tiles: Productie, Verbruik, Import, Export, Zelfconsumptie, Zelfvoorziening, Balanssluiting |
| Slider pages | `Collectief (net)` / "Pagina 1/2" → `Bedrijven` / "Pagina 2/2" |

Honest notes: the Browser pane was not displayed, so **no screenshots** — evidence is DOM/console text.
Mode and chart-slot switches and the scope selection were driven with real pointer clicks; the page-arrow
check and the map click were driven at DOM/maplibre level after the pane's input channel stopped responding.

**Deviations, stated:**
- Mode 2 is labelled **"Financieel"**, not "Kosten" — verbatim from `map_resultsUIModeToName`.
- `loadedCharts()` **drops** a wrong-mode chart with the original's message where the Java **throws**; a throw
  would blank the screen.
- Fonts: the remake embeds HOLONline2/HolonBLOCK2. **Not copied** (rights unclear) — the shell uses the
  existing LUX fonts (HOLONline / HOLONblock) already in `frontend\src\lux\fonts\`.
- Mode icons are inline SVG (lightning / euro / leaf), not the remake's PNGs.

**Cross-check against [[REMAKE_SPEC - UI_Results header + charts]] §10** (the G2 spec landed on main while
this screen was being built; rebased onto it before merging):

| Criterion | Status |
|---|---|
| 1 — 1–3 mode buttons, order Energie → Financieel → Duurzaamheid, button iff list non-empty | met (`activeModes()`) |
| 2 — ≤6 chart buttons per mode, `map_chartTypeToName` labels, settings ADD-ORDER, Profielen first in Energie | met; **wrong-mode chart drops with the original's message instead of erroring at init** (a throw would blank the page) |
| 3 — init on Energie + Profielen, selected/disabled styling | selection + init met; styling uses LUX tokens (accent fill + check mark + ring) instead of the remake's white-fill/black-text literals, per this session's LUX-token + no-color-alone constraint |
| 4 — header sentence + ≤40-char object text | met |
| 5, 6 — Netbelasting/Profielen 12×24 heatmaps | not in this unit |
| 7 — `enablePublicVersion` / live-plots-only | not in this unit |
| 8 — KPI summary as tile dashboard without a mode home | met as the always-on KPI strip |

**Coverage vs the remake header (#14 style):** present = 3-mode header, 6-slot chart pool with per-mode
re-labelling, add-order rules, PROFILES-first, trim-to-6 with trace, header sentence + selected-object rules,
CustomButton states, large single-chart area, KPI tiles, page indicator. Absent = mode-button PNG icons,
`f_enableLivePlotsOnly` (needs the loader-side no-rapid-run path), `f_enableNonLivePlotRadioButtons`
(disabled-state wiring), the two 288-tile heatmaps (Netbelasting/Profielen — separate unit), GESPREKSLEIDRAAD/
GTO/Gelijktijdigheid data (engine), and the remake's per-tab page split (needs the G3 tab contract).
