# Plan - the simulation clock and the run button

*Three asks arrived together in one message on 27 July 2026. One of them was a defect and is repaired; the other two are new behaviour and are a **proposal only** — nothing in §3 or §4 is built, no file for them has been touched. Every number below was measured on the running app and the running engine today; anything estimated says so.*

**Status: §2 done · §3 and §4 waiting on Auke** (cards A-45, A-46, A-47 on [[Auke's board]]).

## 1. What was asked

1. **The whole screen flickers** when the sun is switched on and the clock runs. Sometimes it is suddenly fine; clicking **foto** makes it wrong again.
2. **Bring back a thing AnyLogic had**: start the simulation on a chosen day, set a speed, and then watch the charts — and now also the area, the sun's shadows, and later the overloading of cables — move in "real time". It could move out of the top bar and into the left column under **SCENARIO**, so sliders can be dragged there and you see what that does to the profiles as you drag. It gives a feel for how the model works.
3. **The year should stop recalculating by itself.** You often want to set several sliders before letting it compute. So the moment you drag something, the grey banner **"Click here to compute a year"** should appear with a play symbol in front of it, and computing starts when you click it. *(Worth keeping: the charts animate when this happens, and customers like that.)*

## 2. The flicker — cause found, fixed, measured

**The map's background was being deleted and rebuilt about eleven times a second.** The whole screen *is* that background, so ten times a second it disappeared and came back. That is the flicker.

Two effects in the map component quietly took the playback clock as an input without saying so: the one that swaps the background, and the one that switches between 2D, 3D and 3D+. Both end by re-applying the sun, and re-applying the sun reads the clock — so every tick of the clock re-ran the whole background swap and the whole view switch.

**Why it looked random.** Both are asleep until you press their button. On the very first run the map does not exist yet, so the body is skipped and the clock is never read. The dependency is picked up the first time the effect runs *with a map already there* — that is, the first press of **kaart**, **PDOK**, **foto**, **2D**, **3D** or **3D+**. Reloading the page puts it back to sleep. Hence: fine for a while, then you click *foto* and it is wrong again.

Measured on the running app with the sun on and the clock playing, after pressing a background button and after 3D → 2D:

| per second of playback | before | after |
|---|---|---|
| background layer removed and re-added | **11** | **0** |
| layer-visibility writes (per 5 ticks) | **25** | **0** |
| camera animations started (per 5 ticks) | **5** | **0** |

The single-tick proof: **one** tick of the clock produced **exactly one** removal and one rebuild of the background; five ticks produced five. Standing still produced none.

Gate: svelte-check **183 files, 0 errors, 0 warnings**; `npm run build` green in **2.59 s**; **0 console errors** in the running app. Commit `bebfc2f`.

### The one thing left over — a choice, not a bug (card A-45)

Even with that repaired, there is a second, much milder cost. While the light is genuinely changing — dawn, dusk, night — the app writes three brightness/colour settings onto the background map about nine times a second, and each write keeps the map redrawing at **about 55 pictures per second** until the next one. Measured: **56 redraws per second** during dusk with those writes, **0** with them suppressed. Standing still is 0 either way, and full daylight is 0 as well, because then the numbers do not move.

That is the same continuous redrawing the code elsewhere deliberately avoids, with the reason written down: it costs battery and gives a faint shimmer under the semi-transparent panels. It is not the gross flicker above; whether it is visible at all has not been checked by human eyes.

Three ways out, all small:

- **Dim the ground with a coloured pane laid over the map instead of by re-tinting the map itself.** The pane is an ordinary screen element, so darkening it costs the map nothing at all — no redrawing, no tiles rebuilt. It also darkens the plain 3D blocks, which the map library itself refuses to do. *This is the recommendation.* Side effect to be aware of: it darkens everything on the map, including the coloured buildings — but when a data layer is on, the app already holds the light neutral, so nothing that carries a number gets tinted.
- **Leave the ground bright.** Then night is only visible on the 3D+ roofs and the sky, and the map keeps its daylight colours around the clock.
- **Leave it exactly as it is** and accept ~55 redraws a second through dawn and dusk.

## 3. Real time — the running clock in the left column (card A-46)

### What exists already

The clock is built: a cursor through the simulated year 2025, a play/pause button, a date-and-time read-out, and the sun that follows it. It sits in the top bar. It already drives the light on the map, the sky, the ground and — since this morning — real cast shadows in 3D+.

What it does **not** do: appear anywhere in the charts, and it cannot be pointed at a moment. When the panel moved into the top bar, the year slider went with it, so today you can only play from wherever you happen to be. There is no speed control and no way to say "start on 21 June".

### What the ask adds

- **A start moment.** Pick a day (and an hour) to begin at.
- **A speed.** Today one simulated day takes twenty real seconds, fixed.
- **Charts that follow.** A marker that walks across the profile charts in step with the map, so the moment on the map is the moment in the graph.
- **A home in the left column, under SCENARIO**, next to the sliders — so dragging a slider and watching the effect is one movement, not two screens.

### What the engine can actually feed (measured today)

The engine computes the whole year in one go and hands it over in one payload — **1.04 MB**, `steps: 35040`, one value per quarter of an hour, `timeStep_h: 0.25`, from hour 0 to hour 8760. There is no stepping simulation behind it, no progress feed and no clock. So this is **playing back a year that has already been computed**, not watching one being computed. For a viewer that is the same experience; it matters for what is possible.

What is in the payload, and therefore what the marker can honestly walk across:

| Series | Points | Covers |
|---|---|---|
| Net balance | **35 040** | every quarter-hour of the year |
| Summer week — production and consumption | **672** each | one week, quarter-hourly |
| Winter week — production and consumption | **672** each | one week, quarter-hourly |
| Load-duration curves | 2 000 | **sorted, no time axis** — a marker is meaningless here |

**What is not there.** The 38 grid nodes and 227 connections carry **totals and peaks only** — no time series at all. So "watch the cables overload as the day goes" cannot be built from what the engine serves today; it needs the engine to send a load profile per node. That request is already written down for Erik in [[Engine requests — what the screens still need from the API]]. The same holds for gas, heat and fuel: they exist inside the engine at 365 daily points and are never sent.

So the honest scope of "real time" today: **the map (light, sky, ground, shadows) plus the net-balance chart across the whole year, plus the two week charts inside their own week.** Everything else would show a marker standing still or nothing at all.

## 4. Stop recalculating by itself (card A-47)

### What happens today

Let go of a slider, wait 220 milliseconds, and the app sends the change to the engine, which recomputes the entire year.

**Measured today, three runs on the business park**: **15.6 s · 10.9 s · 11.1 s** per recompute, 1.04 MB back each time. Set three sliders one after another and that is three full runs — roughly half a minute, of which two thirds is thrown away.

### What is asked

Dragging a slider marks the results as out of date and shows the grey banner with a play symbol in front of it: **"Click here to compute a year and see more results."** Clicking it computes, once, with everything you have set.

**The banner already exists**, with that exact sentence and a round arrow mark, in the results screen. Today it appears only when less than a full year has been computed, and it is a label, not a button. What has to change: it also appears when settings have been changed and not yet run; it becomes clickable; and the automatic send is removed.

**Three things need deciding along with it, because they are not obvious:**

- **What do the screens show while you are setting things up?** The numbers on screen belong to the previous run. Either they stay as they are with the banner saying they are out of date, or the sliders you touched are marked so you can see which numbers are stale. Doing nothing at all would leave the screen quietly lying.
- **Do the scenario buttons behave the same way?** Picking *Toekomstplannen* or *Buurtbatterij* is one click that changes many sliders at once. It could still run immediately (it is a single deliberate choice) or wait for the button like everything else.
- **The company screen and the energy-hub screen** also cause recomputes today. Same rule for them, or not? — **the company screen is answered and built** (27 July): nothing on it recomputes by itself, its *Simuleer jaar voor KPI's* button applies every queued setting in one run, and while settings are waiting the results carry a band, the word *verouderd* and a dimming. The energy-hub screen is untouched.

### The tension with §3, and how it resolves

The two asks pull against each other: §3 wants to see the effect of dragging a slider in real time; §4 wants nothing to be recomputed until you say so. They fit together once the two clocks are told apart:

- **Running the year** is the expensive thing — 11 to 16 seconds. That is what the play button in the banner triggers, and it happens only when you ask.
- **Playing back** is free: it is a cursor over results that already exist. That keeps running all the time.

So: drag as many sliders as you like, press ▶ once, watch the charts redraw (the animation Auke wants kept), and the playback cursor then walks over the new results. "Real time while dragging" becomes "real time immediately after one run" — which is the only version the engine can actually support, since a recompute cannot be faster than 11 seconds.

## 5. Cost and risk

*AT = machine build time, HT = Auke's time. Estimates; nothing in §3 or §4 has been built.*

| | AT | HT |
|---|---|---|
| §2 leftover — the ground pane instead of re-tinting the map | 1–2 h | 5 min to look |
| §4 — manual run button, banner made clickable, stale marking | 3–5 h | 15 min to look and say yes |
| §3 basic — start moment, speed, the control moved under SCENARIO | 4–6 h | 20 min |
| §3 with charts — a marker walking the net-balance chart and the two week charts | +4–7 h | 20 min |
| §3 with cables — needs an engine change first | not costable yet | — |

**Risks, named:**

1. **Moving the clock into the left column takes the map's own control away.** The clock currently sits next to the sun switch in the top bar. In the left column it is further from the map it drives. Worth a look before it is built rather than after.
2. **A marker walking 35 040 points** is cheap on its own, but the chart library redraws on every change; at ten steps a second on a big chart that has to be checked, not assumed.
3. **The manual run button changes a habit.** Anyone used to the app today will drag a slider and see nothing happen. The banner has to be impossible to miss — the reason the play symbol matters.
4. **"Real time" will be read as "the model is running now".** It is playback of a finished year. The wording on screen should not claim more than that.

## 6. The questions

Three, one per card on [[Auke's board]]: **A-45** (the ground going dark), **A-46** (the real-time control, and how far), **A-47** (the manual run button). Each is written as a question with lettered options there.

---

*Related: [[Research - sun rise and set in 3D-plus mode]] (what the sun could and could not do, and why), [[Engine requests — what the screens still need from the API]] (the per-node time series this needs), [[Analysis - where the results menu deviates from AnyLogic]] (the "Live simulatie" button that is deliberately marked as not built).*
