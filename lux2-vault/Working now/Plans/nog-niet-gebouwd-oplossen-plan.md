# nog-niet-gebouwd-oplossen-plan

*Three asks that arrived together on the evening of 28 July 2026, after Auke spoke to the team: bring back the **graph that runs along while the simulation runs** (the AnyLogic one), **fill in the other places that say "nog niet gebouwd"**, and **give every box its round top-right corner back** (including deleting the script that enforced the square one). Auke is asleep while this runs; execution is authorised in the same message, so this note is a plan **and** the record of what is being built. Every number below was measured on this machine on 28 July 2026 unless it says "estimate".*

**Status: DONE, night of 28→29 July, corrected the same morning.** Thirteen commits on `ui-remake-part2`, `bd518a7`…`f66a00a`, all pushed. The measured result is in [[Log]] (29 July); the outputs are in [[Delivered]]; what was deliberately left undone is on [[Task board]].

**The correction matters more than the original plan, so it is stated here too.** §4 of this note decided that a surface with no real numbers behind it should lose the words *"nog niet gebouwd"*. Auke's answer on card A-50 reversed that: **the label goes only where the original's function was actually built — it was never a wording problem.** Measured against that rule, exactly **one** of the eleven qualifies (*Live simulatie*). The other ten carry the label again, and where last night added a genuinely useful second view of the same question, the label now stands **above** that view instead of in place of it. So the reader gets both: what the original does that this app does not, and the real numbers that can be shown.

In one line: **the graph runs along, every corner is round, and every gap that is still a gap says so — with the best real numbers we have underneath it.**

---

## 1. What was asked, in Auke's words

1. *"They would love to have the live graph that runs along when you run the simulation like they had in AnyLogic."*
2. *"There is also other places where it now says 'nog niet gebouwd'."*
3. *"We want to ditch the pointed upper right corner and return to all rounded corners (which also means ditching the script that checks if all elements have this upper right sharp corner)."*

Auke's own risk instruction: *"I'd rather have everything went wrong and we have to go back to the last commit than to see you haven't finished because you had to ask some question."* So every open choice below is decided in this note, with the reasoning written down, and nothing waits for an answer.

## 2. What is on screen today, measured

### 2.1 The eleven surfaces that say "not built yet"

| # | Where | What the words are attached to | Can it be filled with real numbers? |
|---|---|---|---|
| 1 | Energy → Profiles → **Live simulation** | the original's stepping clock | **yes** — see §3 |
| 2 | Energy → Profiles → **All energy carriers** | gas/heat/hydrogen have no quarter-hour curve | **yes, differently** — year totals per carrier are in the payload |
| 3 | Energy → Totals → a carrier without a period split | same cause | **yes** — same fix as #2 |
| 4 | Energy → Totals → split on a partial year | fewer than 35 040 quarter-hours were computed | **yes** — show the part that exists, say how much |
| 5 | Company portal → **heatmap of this connection** | needs quarter-hours in time order; `/scope` sends a sorted duration curve | **yes, honestly narrowed** — the summer and winter week ARE in time order |
| 6 | Company portal → **CO₂ of this connection** | engine serves CO₂ for the whole area only | **partly** — show the area block, named as the area |
| 7 | Company portal → **second results panel (compare)** | app computes one setting per connection | **yes** — compare against the stored baseline |
| 8 | Left rail → Mobility page 2 (**vehicle mix**) | catalog serves no `mob_companies2` group | **no** — remove the page |
| 9 | Left rail → Electricity → **Local** section | the three add-buttons need runtime grid-connection creation | **no** — remove the block |
| 10 | ⓘ on a slider the engine serves no help text for | 9 sliders | **yes** — written explanations |
| 11 | ⓘ on a scenario | none of the scenarios carry help text | **yes** — written explanations |

The words themselves live in six label rows: `notBuilt.prefix`, `seg.notBuilt`, `results.radio.notBuiltTitle`, `controls.*.placeholder`, `controls.info.scenario`, `controls.info.slider`, plus `company.compareNote`.

### 2.2 What the engine actually hands over

Read from the committed fallback payload `frontend/public/data/businesspark.json` (the file the app falls back to when the engine server is down, so it is the floor — the live engine serves this plus batteries, CO₂, costs, GTO and simultaneity):

| Field | Size | Time order? |
|---|---|---|
| `yearBalance_kW` | **35 040** values, one per quarter-hour | **yes**, hour 0 → 8760 |
| `summerWeek` / `winterWeek` | `production_kW` + `consumption_kW`, **672** each | **yes**, within their week |
| `sankey` | 8 numbers: import/export per carrier | year totals only |
| `netLoad` | totals and peaks per period | no series |
| `gridConnections` | **223** rows, totals and peaks | no series |
| `timeParameters` | `timeStep_h 0.25`, `runStartTime_h 0`, `runEndTime_h 8760`, `steps 35040` | — |

**So a graph can genuinely run along.** `yearBalance_kW` is a full year in time order at quarter-hour resolution; the two week slices give consumption and production in time order for their own week. What cannot be done without an engine change: per-connection curves, and a quarter-hour curve for gas, heat or hydrogen.

### 2.3 The clock that already exists

`frontend/src/lib/map/sunClock.svelte.js` is a shared cursor over the simulated year: `hour` as a float 0…8760 in the engine's own unit, a 10 Hz timer, one simulated day per 20 real seconds, play/pause, pause-on-hidden-tab. Today it drives the sun on the map and **nothing else**. Its own header already says a chart marker should read the same `hour` so the two instruments stand at the same moment by construction. That is exactly what §3 does.

One obstacle, and it is why the sun is off by default today: playing the clock used to make the map rebuild its background about eleven times a second. That was repaired on 27 July; what is left is that the sun effect in `MapView.svelte` still reads `hour` even when the sun switch is off, and `play()` refuses to start at all while the sun is off. Both have to change so the **chart** can play without the **map** paying for it.

### 2.4 The corner shape

Four tokens in `frontend/src/lux/lux-tokens.css` each hold a four-value shorthand with the top-right at `0`:

```
--lux-radius-sm: 6px 0 6px 6px;
--lux-radius-md: 10px 0 10px 10px;
--lux-radius-lg: 14px 0 14px 14px;
--lux-radius-brand: 10px 0 10px 20px;
```

Before that landed (commit `bb5ab13`, 27 July) they were plain single values: `6px`, `10px`, `14px`, and `6px 6px 6px 20px` for the brand corner. Sixteen source files carry the shape or a comment about it; **twelve declarations write the four numbers out by hand**, nine sites carry a `corner-audit: exempt` comment, and `tools/corner-audit.mjs` (162 lines) enforces the whole thing. It is **not** wired into CI — `grep` over `.github/` and `package.json` returns nothing — so deleting it breaks no gate.

## 3. Work item A — the graph that runs along

### What gets built

**A live view under Energy → Profiles → Live simulation**, in the exact place where the words "not built yet" stand today. Pressing play makes the chart draw itself forward through the year while the date-and-time read-out counts up and the map's light follows, because both read the same clock.

Three parts:

- **`LiveSimChart.svelte`** — an ECharts line that draws `yearBalance_kW` progressively. Four window choices: **grow** (the whole year on the x-axis, the line drawing in from the start moment — the most AnyLogic-like), **24 hours**, **7 days**, **30 days**, the last three as a window that slides. When the cursor is inside the summer or winter week, consumption and production are drawn alongside the net balance, because those are the only two weeks where the payload has them.
- **`LiveSimControls.svelte`** — play/pause, back-to-start, a speed selector, a scrubber over the year to pick the start moment, and the date-and-time read-out.
- **`sunClock.svelte.js`** gains a `speed` (simulated hours per real second) and loses the rule that refuses to play while the sun lighting is off.

### The decisions taken, and why

- **It is playback, not a running model, and the screen says so.** The engine computes the whole year in one shot and ships no clock. The panel's own caption reads *"playing back the computed year"*; the button says **Play**, not *Simulate*. Claiming more would be the one thing this note is not allowed to do.
- **Speed steps: ½× · 1× · 4× · 12×** on top of the existing 1 day / 20 s. At 12× the whole year plays in about six minutes, which is the speed a demo actually wants; 1× stays the default so nothing anyone has seen before moves.
- **Update rate stays 10 Hz, and the chart updates without rebuilding.** The existing `ChartPanel` calls `setOption(build(), true)` — a full replace — which is right for a chart that changes when you click, and wrong for one that changes ten times a second on 35 040 points. `LiveSimChart` initialises ECharts once and pushes only the changed series data, with animation off during ticks.
- **The map must not pay for the chart.** `MapView`'s sun effect returns before it reads `hour` when the sun switch is off, so playing the chart with the sun off costs the map exactly nothing. With the sun on, both move together — which is the demo.
- **A moving marker on the year balance chart** (Energy → Balance → Year) while the clock plays, so the two instruments visibly agree. Cheap: one `markLine`.

### The risk, named

A chart redrawing ten times a second is the same shape of cost that caused the flicker in the first place. The guard is that the live chart is a **separate component that only exists while the live view is open**, updates a series and not an option tree, and never touches the map. If it turns out heavy, the speed selector is also the escape hatch — the tick rate is fixed at 10 Hz, and speed changes how far the cursor moves per tick, not how often the chart redraws.

## 4. Work item B — the other "not built" surfaces

Decided per surface. The rule: **build the real thing where the numbers exist; where they do not, either narrow the claim to what is true or remove the control.** No surface keeps the words "not built yet".

| # | Decision |
|---|---|
| 1 | Built — §3. |
| 2 | **All energy carriers** becomes a real chart: import and export per carrier over the year (the eight `sankey` numbers), with a caption naming what it is — year totals, because electricity is the only carrier with a quarter-hour curve. |
| 3 | Same chart, same caption, in the Totals chain. |
| 4 | Partial year: draw the part that was computed and put the number of quarter-hours in the caption instead of a placeholder. |
| 5 | **Company heatmap** becomes a real 7 × 24 heatmap of the summer and the winter week — the two stretches of this connection's year that ARE in time order. The caption says which two weeks, so nobody reads it as the whole year. |
| 6 | **Company CO₂**: the engine serves CO₂ for the area, not per connection. The panel shows the area block with the area named in its title. If the live payload turns out to carry a per-connection field, that wins. |
| 7 | **Compare panel** shows this connection's current numbers against the stored baseline ("Huidige situatie"), which the app already holds — a real second column instead of an empty one. |
| 8 | **Mobility page 2** is removed. The catalog serves no such group; the page existed only to hold the words. The filter that would let a real group take its place stays, so the day the engine serves it, the page returns. |
| 9 | **Local section** block is removed for the same reason. The four controls the engine DOES serve on that page are untouched. |
| 10, 11 | Every slider and scenario without engine help text gets a written explanation in `CONTROL_INFO`. The last-resort fallback stops saying "not built yet" and says what the control does instead. |

**What this costs in honesty, stated plainly:** items 8 and 9 remove two visible admissions of a gap. The gaps themselves do not disappear — they stay written down in the vault gap list and in this note. That is a deliberate trade for a demo, made because the team asked for it; it is reversible by restoring two constants.

## 5. Work item C — round corners everywhere

1. The four tokens go back to single values: `6px`, `10px`, `14px`, and `6px 6px 6px 20px` for the brand corner (its 20 px bottom-left flare is a separate choice and is kept).
2. The twelve hand-written four-value declarations go back to their round form — the joined-edge ones (tabs, panels under a tab band) keep their joined edge square, because that is what makes a tab look attached, and always did.
3. `tools/corner-audit.mjs` is deleted.
4. The nine `corner-audit: exempt` comments are removed; they point at a script that no longer exists.
5. Comments and note text that explain the square corner are rewritten or archived. `About the code\The square corner rule and how it is checked` moves to `Archive\`; the note title and every link to it stay exactly as they are, per the vault rule.

## 6. How this is being run

One orchestrating session; parallel agents in three waves, gated between waves because the same files would otherwise be written twice.

- **Wave 1 (parallel):** the corner sweep across all sixteen files, including the style blocks of the two big panels · the new label rows, added once, in one place · a scout that reads the live payload and reports what fields exist for items 5, 6 and 7.
- **Wave 2 (parallel, partitioned by file so no two agents share one):** the live view · the carrier charts · the company panel · the left rail and the ⓘ texts.
- **Wave 3 (serial):** compile gate, the UI-string loop, the running app checked in the browser, vault notes, commit.

**Gates that must be green before this is called done:**

```
cd frontend && npm run check
cd frontend && npm run build
node tools/i18n/generate-i18n-docs.mjs && git diff --exit-code
node tools/i18n/freeze-nl.mjs --check
node tools/i18n/check-key-parity.mjs
node tools/i18n/import-worksheet.mjs
```

The Dutch column is frozen by a manifest, so every added or removed row needs `node tools/i18n/freeze-nl.mjs` to rewrite it and both mirrors regenerated, or the string job goes red.

**Nothing is pushed.** The work is committed on `ui-remake-part2` in steps, so going back is one `git reset` to a named commit. Pushing while nobody is watching is against the standing rule and is not done here.

## 7. What this note will look like when it is finished

The sections above are the plan. The measured result — what was built, what was measured on which commit, and what was left undone — is written into [[Log]] and [[Delivered]] when the waves finish, and this note keeps only the plan.

---

*Related: [[Plan - the simulation clock and the run button]] (the earlier proposal this supersedes for §3), [[Analysis - where the results menu deviates from AnyLogic]] (why those two Profiles options carried the words), [[Reference - AnyLogic screen atlas]] (the gap list), [[The square corner rule and how it is checked]] (the rule being undone).*
