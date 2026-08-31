# What was measured

Nothing here is an estimate. Every row came out of `window.LAB_MEASURE()` or
`await window.LAB_REACH()` in the browser console of the port named — the same two functions the
lab ships in `lab/measure.js`, so you can re-run any of it.

```js
// in the console on any variant's port
JSON.stringify(window.LAB_MEASURE(), null, 1)
JSON.stringify(await window.LAB_REACH(), null, 1)
```

Measured 31 August 2026, Chromium, at 1440 × 900 unless a row says otherwise.

---

## Reachability — the point of the whole exercise

Every one of the AnyLogic screen's 43 controls, reachable in every variant. `LAB_REACH()` drives the
page to prove it: it opens every collapsed section and section tab, forces the engine's refusal
(contracted delivery to 0 kW, then compute) so the error screen and its OK button appear, and opens
the trip configurator for all three vehicle classes.

| variant | reached | error screen shown | missing |
|---|---|---|---|
| v1 Werkblad | **43 / 43** | yes | — |
| v2 Overlay | **43 / 43** | yes | — |
| v3 Lade | **43 / 43** | yes | — |
| v4 Vergelijker | **43 / 43** | yes | — |

**This check earned its keep.** Its first run reported 40/43 on every variant, and the three it
could not find were real: `gr_errorScreen` / `button_errorOK` had no affordance anywhere — no
variant ever showed the engine refusing anything — and `cb_selectGC` / `button_returnToMainUI` were
drawn as bespoke chrome without their source ids, which is how a control quietly stops being
traceable back to the model. The error screen was built, and the two affordances were tagged.

Its *second* run reported 30/43 and 31/43 for variants 2 and 3, and that was the checker's fault:
it iterated a snapshot of the openers twice and so closed the sections it had just opened. It now
re-queries after every click. Written down because the failure mode is the interesting part — a
completeness check that toggles is a completeness check that lies.

## Accessibility floor

| | v1 | v2 | v3 | v4 | floor |
|---|---|---|---|---|---|
| smallest HTML text | 12 px | 12 px | 12 px | 12 px | ≥ 12 |
| smallest chart text (real pixels) | 12 px | 12 px | 12 px | 12 px | ≥ 12 |
| smallest hit target | 24 px | 24 px | 24 px | 24 px | ≥ 24 |
| worst text contrast, light | 4.82:1 | 4.86:1 | 4.82:1 | 4.82:1 | ≥ 4.5 |
| worst text contrast, dark | 4.86:1 | 4.86:1 | 4.86:1 | 4.86:1 | ≥ 4.5 |
| AA failures | 0 | 0 | 0 | 0 | 0 |
| missing label keys | 0 | 0 | 0 | 0 | 0 |

**Checkbox and radio glyphs are 18 px, not 24.** Their hit target is the 28 px row, because the whole
row is a `<label>`. WCAG 2.2's Target Size (Minimum) accepts that under its spacing exception: the
rows are 28 px apart and nothing else sits inside that band. Reported separately by
`LAB_MEASURE()` (`nativeToggleGlyphPx` / `toggleRowPx`) so neither fact is hidden by the other.

### Four contrast failures were found and fixed

| where | was | now |
|---|---|---|
| v3, the `40/43` coverage badge — `--lux-warning-fg` on `--lux-warning-bg` over `--lux-surface-2` | **4.32:1** (light) | ink changed to `--lux-text`, tint kept: **13.9:1** |
| v4, the "nu" badge on the live column — `--lux-accent-strong` on `--lux-accent-subtle` | **3.79:1** (light) | swapped to the solid pair `--lux-on-accent` on `--lux-accent-fill` |
| **all four**, the stale-results line in the compute bar — same `--lux-warning-fg` on `--lux-warning-bg` pair | **4.25:1** (light) | ink to `--lux-text`; the tint and a 4 px left edge carry the state |
| the **lab strip itself** in the dark theme — `--lux-canvas-petrol-ink` (#1d1d1b) on the dark petrol (#0f2f31) | ≈ **1.1:1**, i.e. invisible | per-theme `--ink`: **12.86:1** dark, 7.58:1 light; the strip's buttons 9.46:1 |

The fourth is the interesting failure, because **the audit could not see it**. `LAB_MEASURE()` scans
`.lab-root *` on purpose — the strip is the lab's own furniture and not part of any design, so it
sits outside the audit. It was caught by looking at a dark-theme screenshot. The lesson is the
usual one: a scope you exclude from the check is a scope nothing checks.

The trap itself is worth knowing about beyond this folder. `--lux-canvas-petrol` **flips** between
themes — #5fbcbf light, #0f2f31 dark — while its companion `--lux-canvas-petrol-ink` (#1d1d1b) does
not. `lux-tokens.css` says so in as many words ("`--lux-canvas-petrol-ink` is deliberately NOT
flipped and is NOT the ink for this dark petrol"), and any surface using that pair has to declare a
per-theme ink. All three variant headers here do; the strip did not.

The third one is the one that mattered. It is the single most important sentence in the portal —
"these results are older than the settings above them" — and it only appears in the `stale` state,
which a measurement of the page **as it loads** never enters. It was found by driving each variant
into every state that shows text (resting → stale → busy → the error screen) and measuring in each.
The `.w-card__stale` line on every chart card and the busy state of the bar had the same defect and
took the same fix.

All three were only visible because the measurement **composites** translucent backgrounds instead
of taking the first non-transparent one. The naive version reported `rgb(0 0 0 / 0.07)` as if it
were black and called a perfectly legible button 1.24:1 — while missing all three of these, which
are real.

### Measured in every state, not just at rest

| state | how it is reached | worst contrast | failures |
|---|---|---|---|
| resting | page load | 4.82:1 light / 4.86:1 dark | 0 |
| stale | move any slider | 4.82:1 / 4.86:1 | 0 |
| busy | press Doorrekenen | 4.82:1 | 0 |
| error screen | contracted delivery to 0 kW, then Doorrekenen | 4.86:1 | 0 |
| settings expanded (v3) | open "Instellingen" | 4.82:1 | 0 |

## Colour separation

Legend swatches inside one card, minimum ΔE (CIE76), compared only between marks of the **same
shape**:

| theme | minimum ΔE | closest pair |
|---|---|---|
| light | **120.4** | Profielen: Import / Export |
| dark | **109.2** | Profielen: Import / Export |

### A finding worth carrying into the app

`--lux-flow-import-power` and `--dv-cap` measure **ΔE 26.9 in the light theme but only ΔE 13.3 in the
dark one** — `#f04438` against `#cc3311`, two muted reds. In this study they never collide, because
the contract limit is drawn as a **dashed line** and its legend mark is a dashed rule rather than a
filled square, so shape separates them at any ΔE. **The token collision itself is still live in the
app**, where both are used as fills. Worth a look in `frontend/src/lib/lux/` independently of this
issue.

## Layout

At 1440 × 900, 1024 × 800 and 768 × 900, for all four variants:

- horizontal document overflow: **0 px** at every size
- charts drawn: every card has an SVG (`emptyCharts: 0`) — nothing renders as a blank box while it
  waits for a width
- text and chart text stay at 12 px at 768 px wide; the charts get narrower, not smaller-lettered

## The one defect the drawing layer had

The first cut drew every chart into a fixed 400-wide viewBox and let CSS scale it to the card. That
scales the text too: a 7 px tick label in a 400-wide box lands at **4.5 real pixels** inside a 250 px
card — less than half this lab's own floor. The card now measures itself first and the viewBox is
drawn at the real pixel width, so one viewBox unit is one CSS pixel and 12 px means 12 px at every
card width and every column count. `lab/draw.js`'s header carries the reasoning; `ChartPanel.svelte`
in the app has the same problem in a different shape and already polls with `setTimeout` for its
initial size.

## One reading that was NOT a defect

An early pass reported 435 px of horizontal overflow and two charts drawn as empty boxes on every
variant. Both were the measurement's own fault: the browser pane was collapsed, so `innerWidth` was
**0** and `document.documentElement.clientWidth` with it. The empty charts were `paintFigures()`
correctly refusing to draw into a box narrower than 40 px. Re-measured at an explicit 1440 × 900:
overflow 0, no empty charts. Recorded because "a number came out of a tool" is not the same as "a
number means something".

## What was NOT measured

- **Real hardware resize.** `resize_window` in this environment does not deliver a `resize` event to
  the page; it was dispatched by hand (`window.dispatchEvent(new Event('resize'))`). The layout
  numbers above are from the emulated viewport, and the hardware path is unverified.
- **Screen readers.** Roles, labels and roving tabindex are in place and the DOM was read back, but
  no assistive technology was run against these pages.
- **Anything about the engine.** No number on any screen came from a model run; see the honesty
  note in `INVENTORY.md` and the banner at the top of every page.
