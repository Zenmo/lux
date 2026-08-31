# What was measured

Nothing here is an estimate. Every row came out of `window.LAB_MEASURE()` or
`await window.LAB_REACH()` in the browser console of the port named — the same two functions the
lab ships in `lab/measure.js`, so you can re-run any of it.

```js
// in the console on any variant's port
JSON.stringify(window.LAB_MEASURE(), null, 1)
JSON.stringify(await window.LAB_REACH(), null, 1)
```

Measured 31 August 2026, Chromium, at 1280 × 820 unless a row says otherwise. Re-measured after the
designs were moved onto the app's own component recipes (`.lux-panel`, `.lux-btn`, `.lux-seg`,
`.lux-info`, `.lux-input`) and the left rail's tinted carrier cards.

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
| v4 Vergelijker | **43 / 43** | yes | — |

**This check earned its keep.** Its first run reported 40/43 on every variant, and the three it
could not find were real: `gr_errorScreen` / `button_errorOK` had no affordance anywhere — no
variant ever showed the engine refusing anything — and `cb_selectGC` / `button_returnToMainUI` were
drawn as bespoke chrome without their source ids, which is how a control quietly stops being
traceable back to the model. The error screen was built, and the two affordances were tagged.

Its *second* run reported 30/43 and 31/43 for two of the variants, and that was the checker's fault:
it iterated a snapshot of the openers twice and so closed the sections it had just opened. It now
re-queries after every click. Written down because the failure mode is the interesting part — a
completeness check that toggles is a completeness check that lies.

Its *third* run hung the page for 45 seconds and timed out — and that turned out to be a real bug in
the design, not in the checker. The ⓘ button had been moved onto the app's `.lux-info` recipe, which
is a disclosure and carries `aria-expanded`; the lab set it to `"false"` and never moved it. The walk
opens everything still reporting itself closed, so it clicked the same ⓘ forty times per pass. The
attribute now flips on open and back on close — which also makes the app's own
`.lux-info[aria-expanded="true"]` rule do its job — and the walk skips `.lux-info` besides, because a
popover is not a section. **An `aria-expanded` that never moves is a lie, and here it was a lie that
cost 45 seconds and a hang.**

## Accessibility floor

| | v1 | v2 | v4 | floor |
|---|---|---|---|---|
| smallest HTML text | 12 px | 12 px | 12 px | ≥ 12 |
| smallest chart text (real pixels) | 12 px | 12 px | 12 px | ≥ 12 |
| smallest hit target | 22 px | 22 px | 22 px | ≥ 24, see below |
| worst text contrast, light | 4.86:1 | 4.86:1 | 4.86:1 | ≥ 4.5 |
| worst text contrast, dark | 4.86:1 | 4.66:1 | 4.86:1 | ≥ 4.5 |
| AA failures | 0 | 0 | 0 | 0 |
| missing label keys | 0 | 0 | 0 | 0 |
| horizontal overflow | 0 px | 0 px | 0 px | 0 |
| charts drawn empty | 0 | 0 | 0 | 0 |

**The 22 px target is the app's own ⓘ.** `.lux-info` in `lux-components.css` is a 22 × 22 ring, and
these designs use it rather than substituting a 24 px one — fitting the dashboard was the point.
WCAG 2.2's Target Size (Minimum) accepts it under the spacing exception: the ⓘ sits at the end of a
control row with more than 24 px of clear space around it. Worth a look in the app all the same:
2 px is a cheap fix there and it would remove the exception everywhere at once.

**Checkbox and radio glyphs are 18 px, not 24.** Their hit target is the 28 px row, because the whole
row is a `<label>`. Same exception, same reasoning. Reported separately by `LAB_MEASURE()`
(`nativeToggleGlyphPx` / `toggleRowPx`) so neither fact is hidden by the other.

### Six contrast failures were found and fixed

| where | was | now |
|---|---|---|
| the `40/43` coverage badge — `--lux-warning-fg` on `--lux-warning-bg` over `--lux-surface-2` | **4.32:1** (light) | ink to `--lux-text`, tint kept: **13.9:1** |
| the "nu" badge on the live compare column — `--lux-accent-strong` on `--lux-accent-subtle` | **3.79:1** (light) | the solid pair `--lux-on-accent` on `--lux-accent-fill` |
| **all designs**, the stale-results line in the compute band — `--lux-warning-fg` on `--lux-warning-bg` | **4.25:1** (light) | ink to `--lux-text`; the tint and a 4 px left edge carry the state |
| the **lab strip itself** in the dark theme — `--lux-canvas-petrol-ink` (#1d1d1b) on the dark petrol (#0f2f31) | ≈ **1.1:1**, invisible | per-theme `--ink`: **12.86:1** dark, 7.58:1 light |
| the **"werkt nog niet" badge on a tinted carrier card** — the warning pair over `--lux-type-heat-card` | **4.07:1** (light) | an opaque `--lux-surface` fill with a warning ring: **6.9:1** light, 11.4:1 dark, and the same figure wherever it is put |
| the **slider range numbers on a tinted card** — `--lux-text-faint` over the tint | **4.08:1** (light) | `--lux-text-muted` |

**The last two arrived WITH the fit-the-dashboard work, and that is the honest lesson of it.** The
left rail's tinted carrier cards (`.z1-card`: `--lux-type-heat-card` and friends) are a real part of
the house style and adopting them is what makes these designs read as the product. But a translucent
badge and a faint ink that both measure fine on `--lux-surface` do **not** measure fine on a coloured
tint. Anything that can land on a tinted card has to be measured there, and two things in this lab
had never been.

The lab-strip one is interesting for a different reason: **the audit could not see it**.
`LAB_MEASURE()` scans `.lab-root *` on purpose — the strip is lab furniture, not part of any design,
so it sits outside the audit. It was caught by looking at a dark-theme screenshot. A scope you
exclude from the check is a scope nothing checks.

The stale-results one is the one that mattered most. It is the single most important sentence in the
portal — "these results are older than the settings above them" — and it only appears in the `stale`
state, which a measurement of the page **as it loads** never enters. It was found by driving each
design into every state that shows text and measuring in each.

All six were only visible because the measurement **composites** translucent backgrounds instead of
taking the first non-transparent one. The naive version reported `rgb(0 0 0 / 0.07)` as if it were
black and called a perfectly legible button 1.24:1 — while missing every one of these, which are real.

### Measured in every state, not just at rest

| state | how it is reached | worst contrast | failures |
|---|---|---|---|
| resting | page load | 4.86:1 light / 4.86:1 dark | 0 |
| stale | move any slider | 4.86:1 | 0 |
| busy | press Doorrekenen | 4.86:1 | 0 |
| error screen | contracted delivery to 0 kW, then Doorrekenen | 4.86:1 | 0 |
| a carrier card open | expand Warmte / Elektriciteit / Transport | 4.86:1 | 0 |

## Colour separation

Legend swatches inside one card, minimum ΔE (CIE76), compared only between marks of the **same
shape**:

| theme | minimum ΔE | closest pair |
|---|---|---|
| light | **120.4** | Profielen: Import / Export |
| dark | **109.2** | Profielen: Import / Export |

### Two findings worth carrying into the app

`--lux-flow-import-power` and `--dv-cap` measure **ΔE 26.9 in the light theme but only ΔE 13.3 in the
dark one** — `#f04438` against `#cc3311`, two muted reds. In this study they never collide, because
the contract limit is drawn as a **dashed line** and its legend mark is a dashed rule rather than a
filled square, so shape separates them at any ΔE. **The token collision itself is still live in the
app**, where both are used as fills. Worth a look in `frontend/src/lib/lux/` independently of this
issue.

The second: **`.lux-info` is 22 × 22** in `lux-components.css`, two pixels under WCAG 2.2's target
minimum. It passes today through the spacing exception, in the app as much as here, but the mark
appears on every slider row of the left rail and beside every chart title in the right one, so it is
the single highest-traffic control in the product. Two pixels would retire the exception outright.

## Layout

At 1280 × 820, 1024 × 800 and 768 × 900, for all three designs:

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
correctly refusing to draw into a box narrower than 40 px. Re-measured at an explicit 1280 × 820:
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
