# UI key screenshots — which button is which row

*The achievable version of Auke's "picture of the screen" ([[Research - UI text management (NL-EN)]] §4, option C of his "BCDE"). Delivered 26 Jul 2026, measured on `3dc797f` ([PR #53](https://github.com/Zenmo/lux2/pull/53)).*

**What these are.** The app has a third position on the language switch — **NL · EN · KEY** — that makes every text from the word list show its own row name instead of the words. These 35 pictures are the whole app in that mode: read the name on a button, find the same name in [[Worksheet - UI terms NL-EN]], and you know exactly which text you are editing. No tagging, no guesswork — the picture annotates itself.

**Bonus, visible in every shot**: text that stays *Dutch* in these pictures is text that is **not** in the word list yet (the ≥ 345 hardcoded strings; unit A-19 D moves them in). Example in `08-bp-results-energy-balans.png`: `results.kpi.import` shows as a key, while "Curtailment opwek" and "Netto elektriciteitsbalans (jaar)" stay Dutch — still hardcoded.

**Where**: `C:\dev\lux2\lux2-vault\assets\ui-keys\` — 35 PNGs, 1680×1050, 25.1 MB total. Assets stay out of git on purpose, so they exist on machine 1 only; re-taking them elsewhere is one ask away (below).

## The 35 pictures

| Files | What they show |
|---|---|
| `01-onboarding` | Onboarding overlay |
| `02-main-map` | Main map screen (Bedrijventerrein) |
| `03`–`08` `bp-results-energy-*` | Results, energy mode: profielen, aansluitingen, netbelasting, sankey, batteries, balans |
| `09`–`12` `bp-results-economic-*` | Results, economic mode: capexOpex, connectionCosts, energyCosts, totalCosts |
| `13 bp-results-sustainability-co2` | Results, sustainability mode |
| `14`–`17` `controls-*` | Slider panels: electricity p1/p2, warmte p1, mobility p1 |
| `18`–`21` | Filter panel, energy-hub panel, Lagen popover, Legenda popover |
| `22`–`23` | 3D map view, map with a selected object |
| `24 ww-main` + `25`–`35` | The same tour for the Woonwijk dataset |

**Honestly missing, with the measured reason**: 5 chart rows (`results.chart.apparaten`, `.gto`, `.gespreksleidraad`, `.gelijktijdigheid`, `.kpiSummary`) appear in no picture — not a capture failure: `results.ts` caps the panel at `MAX_CHART_SLOTS = 6` and drops the tail on this branch, so those buttons never render. Expected to become capturable once [PR #42](https://github.com/Zenmo/lux2/pull/42) merges.

## Redoing the pass (per UI revision, ~1 h)

Screens change, pictures age. Say to any session: *"redo the key screenshots"*. The pass runs **headless** (Playwright driving the installed Chrome) — it does **not** need the browser pane visible, which was the thing that made in-session screenshots fail twice on 25–26 Jul. The capture script pattern: dev server on a free port, switch to KEY, shoot every screen/tab of both datasets, close the onboarding overlay first (it intercepts clicks — it silently ate 4 shots on the first run).
