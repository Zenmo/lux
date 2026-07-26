# Research - sun rise and set in 3D+ mode

*Written 26 Jul 2026, answering Auke's question: in 3D+ view, can the sun rise and set realistically while the simulation runs — "dat zou wel supergaaf zijn". This is an **investigation, not a plan**: nothing was built, nothing was changed, no file in the app was touched. Repo facts measured on `0987ed5`, with file and line for each. Anything not measured is marked as an estimate.*

## Short answer

Yes, and the cheap version is genuinely cheap — most of the machinery is already sitting there unused. The 3D+ view already has a sun; it is simply nailed to one direction, pointing at a spot where the sun never stands in the Netherlands. Making it move correctly is about ten lines of arithmetic plus a clock.

Two things are not cheap and one of them is not possible at all with the map library alone: **real shadows**, which the map library flatly does not have and will not get, and a **truly dark night**, which the map library also refuses (it has a brightness floor baked into it). Both *are* possible in 3D+ specifically, because 3D+ is drawn by a second engine we fully control. That is the finding that decides the shape of this: **3D+ is the only view where a sunset can be more than a tint.**

## 1. What 3D+ actually draws today

The three view buttons (2D / 3D / 3D+) sit in the top bar, `frontend\src\App.svelte` lines 33-37 and line 1023 — not in `MapOverlayStrip.svelte`; that component is the *map-layer* (kaartlaag) chooser, a different control.

What each button does, from `frontend\src\lib\components\MapView.svelte` lines 755-783:

- **2D** — flat footprints, camera pitch 0.
- **3D** — the footprints pushed up to their 3D-BAG height by the map library itself (a `fill-extrusion` layer, lines 671-676), camera tilted to 60°. Flat-topped blocks, no roof shapes.
- **3D+** — the **real roof shapes**, drawn by a second 3D engine (Three.js) inside the same map canvas (`frontend\src\lib\map\roofs.js`). When that succeeds the flat blocks stay in the stack at zero opacity, purely as a click target (line 777); when the roof file is missing, 3D+ falls back to the flat blocks so the map is never empty (lines 763-768).

So **3D+ is Three.js for the buildings, MapLibre for everything else.** Everything below hangs on that split.

Measured, from `frontend\public\data\*.roofs.meta.json`, the building files, and the model files' own headers:

| | woonwijk | bedrijventerrein |
|---|---|---|
| buildings with a height | 654 | 150 |
| triangles in the roof model | 49,005 | 11,978 |
| model file | 2.3 MB | 563 kB |
| real position (lon, lat) | 4.70521, 52.51436 | 4.63671, 51.76767 |

One number is worth holding on to: the whole neighbourhood is **a single merged mesh** — 1 mesh, 1 primitive, read out of the model file header. With the outline overlay (`roofs.js` line 52) that is **two draw calls per frame**, not 654. Performance is not where the risk lives.

## 2. The sun that is already there is not a real sun

`frontend\src\lib\map\roofs.js` lines 79-82:

```js
this.scene.add(new THREE.AmbientLight(0xffffff, 1.7))
const zon = new THREE.DirectionalLight(0xfff6ea, 1.3)
zon.position.set(-0.55, 0.67, 0.5)
```

That direction, converted (the model's axes are east / north / up, `roofs.js` lines 4-6), is a sun at **elevation 30°, azimuth 320.6°** — high in the **north-west**. At 52.5° north the sun never stands there: in high summer it only reaches roughly azimuth 310° at the exact moment it sets, at elevation 0. So today's light is a styling choice, not a position. Replacing it with a real one is a swap of those two lines plus a formula.

The roof material (`roofs.js` line 44, a "Lambert" material) is a lit material — it already responds to light direction, and it is also one of the materials that can *receive* shadows if shadows are ever switched on. No geometry has to change.

## 3. What the map library can and cannot do

MapLibre GL **5.24.0** installed; checked against the package's own type definitions **and its shader source**, which ships with the package.

**It has a sun, and the angles are exactly the ones a real sun has.** `map.setLight({...})` exists (`node_modules\maplibre-gl\dist\maplibre-gl.d.ts` line 12938). Its `position` is `[distance, azimuth, polar]`; with `anchor: "map"`, **azimuth 0° is due north, running clockwise**, and **polar is 90° minus the sun's height** (conversion at `node_modules\maplibre-gl\src\util\util.ts` lines 663-681). `anchor: "map"` was verified in the shader program itself (`src\webgl\program\fill_extrusion_program.ts` lines 84-88): it leaves the light unrotated by the map's bearing, i.e. **fixed to the world**, which is what a sun must be. Real solar azimuth and elevation drop straight in.

**But the shading it does is one line, and it has a floor.** The entire lighting model is `clamp(dot(normal, lightpos), 0, 1)` at `src\shaders\glsl\fill_extrusion.vertex.glsl` line 69, computed **per corner, not per pixel**, so faces are flat. Two consequences that matter for a sunset:

- **Ambient light is hardcoded at 0.03 and cannot be changed** (same file, line 64). The 3D blocks can never go properly dark.
- **Shaded faces get tinted with the light's opposite colour** (lines 96-98). A warm orange sun therefore pushes shadowed faces *blue* rather than black. Pleasant for dusk, but it means "night" in plain 3D will always look like blue twilight.

**Its sky is a two-colour gradient that does not know where the sun is.** `map.setSky({...})` exists (line 12956) with `sky-color`, `horizon-color`, `sky-horizon-blend`, `atmosphere-blend` and three fog fields (the fog ones need 3D terrain, which we do not use). In MapLibre this is a root style *property*, not a layer — a divergence from Mapbox worth knowing. The shader (`src\shaders\glsl\sky.fragment.glsl`) is a plain vertical fade between two colours: **no sun disc, no scattering, no sun-position input.** Whatever dawn colours appear, we compute and push in ourselves. Which is fine — that is also the cheapest way to get them.

**It has no shadows, and this is settled, not a gap waiting to close.** No shadow map, no light-depth pass, nothing, anywhere in the 5.24.0 source. Upstream issue [#6060](https://github.com/maplibre/maplibre-gl-js/issues/6060) ("add shadow for hills and possibly buildings based on sun direction", opened June 2025) was **closed without a native implementation**; discussion [#6196](https://github.com/maplibre/maplibre-gl-js/discussions/6196) concludes the only route is a custom layer, and a maintainer calls that approach "a rather fragile way to add building shadows". **MapLibre 6.0.0, released 22 July 2026, also ships no shadows.** There is also no time-of-day or lighting-preset concept (the thing Mapbox's paid v3 has).

**It can dim the ground, though.** The basemap is a raster tile layer (`MapView.svelte` lines 158-165), and raster layers accept `raster-brightness-max`, `raster-brightness-min`, `raster-saturation`, `raster-hue-rotate` and `raster-contrast`. So the *ground* goes dark and cool at night with two paint settings — no new drawing at all.

**One trap, and it is a real one.** In 5.24.0 the map library moves a light between two positions **in straight-line coordinates, not along an arc**. Ask it to glide the sun from morning to afternoon and it cuts a chord through the earth, dropping in height on the way. MapLibre 6.0.0 fixes exactly this and lists it as a breaking change. The way around it on our version is simply not to use its gliding at all: compute the angle ourselves and set it each tick. That is why the sun needs its own repaint loop rather than being handed off to the library — see the risks.

**No sun library is installed.** No `suncalc` or equivalent in `node_modules`. Two routes: `suncalc` (BSD-2, no dependencies, ~50 kB, and it also gives sunrise / sunset / golden-hour *times*, which are useful for keyframing), or the NOAA solar-position formula inlined in **40-60 lines** for position only. Both areas already carry their real coordinates (table in §1). *If suncalc is used, its angle convention needs a five-minute check first — its documented convention has changed between versions, and getting it wrong mirrors the sun east-west.*

## 4. Where the clock would come from — and the catch

**The catch, stated plainly: there is no simulation running.** The engine computes the entire year in one shot and hands back the whole result at once. Measured against the running engine: `GET /results?dataset=woonwijk` answers in **257 ms with a 1.1 MB payload** containing `yearBalance_kW` as **35,040 numbers** — one per quarter of an hour for a full year. The time contract it ships is `timeParameters = {timeStep_h: 0.25, runStartTime_h: 0, runEndTime_h: 8760, steps: 35040}`. There is no progress feed, no clock and no timestamp anywhere in it.

The **calendar** lives only in the engine's Java and is not sent to the browser: `backend\merged\src\main\java\energy\lux\loader\ProjectConfig.java` lines 56-63 fix the year at **2025** for both areas, and `EnergyModel.java` line 1133 starts the run on 1 January. So step 0 = **1 January 2025, 00:00**, and step *i* = *i* × 15 minutes after that. Sending the year to the browser is a one-field addition; until then the front end can simply assume 2025.

So "while the simulation runs" becomes **"while the year plays back"** — a cursor the user drags or presses play on. No such cursor exists today: I searched the whole front end for playback state (`requestAnimationFrame`, `setInterval`, "playing", "animate", "scrub") and found none.

The shape it would take is the one already used for the light/dark theme — a five-line shared state module, `frontend\src\lib\theme.svelte.js` lines 1-3 being the pattern:

```js
export const clockState = $state({ step: 0 })   // 0 … 35039
```

One module, written by the play button or the scrubber, read by exactly two places: the map's sun, and the charts' marker. Deriving the sun is then: step → hours since 1 Jan 2025 → date and local time → azimuth and elevation → set both lights.

There is a second, free source of a time cursor worth naming: the charts already turn their x-position into a day and hour for their tooltip (`frontend\src\lib\charts.ts` lines 246-251 build "dag 143, 14:00"). Hooking chart hover to the same clock would mean **the sun on the map stands where it stood at the moment you are pointing at in the graph**. That is about 15 lines added to `frontend\src\lib\components\ChartPanel.svelte`, which today wires no chart events at all (lines 17-47). *Estimate.*

## 5. Cheap realism versus expensive realism

**Cheap — and it looks like a lot:**

1. Sun **direction** swinging east → south → west across the day, riding higher in June than in December. Two lines in `roofs.js`, driven by the formula.
2. Sun **colour** warm-orange at dawn and dusk, near-white at noon; ambient light falling away at night. One colour ramp. *In 3D+ this works properly, because we own the ambient light (`roofs.js` line 79). In plain 3D it is capped by the library's hardcoded floor — see §3.*
3. **Sky band** above the horizon running blue → orange → deep blue, via `setSky`.
4. **Ground** dimming and cooling after sunset, via the raster paint settings.
5. Plain **3D getting the same sun direction for free**, via `setLight` — with the flat, never-dark caveat above.

**Expensive:**

6. **Real cast shadows** — buildings throwing shadows onto the ground and onto each other, stretching and swinging through the day. This is the thing that actually reads as "the sun is moving". Possible **in 3D+ only**, and it needs two things that do not exist yet: shadow rendering switched on in the Three.js renderer, and **an invisible ground plane added to the Three scene to catch the shadows** — because the ground today is a map tile, not 3D geometry, and a shadow has nothing to land on.
7. **Atmospheric scattering** (a physically computed sky). Not worth it; the two-colour sky ramp buys most of the look for a fraction of the effort. *Opinion.*

**The honest realism limit:** under the aerial-photo background, the photograph was taken around midday and has midday shadows baked into it. A convincing 21:00 sunset over noon shadows is a compromise no amount of code removes. The plain map backgrounds (PDOK grey, dark, light) do not have this problem.

## 6. Opinion (marked as opinion)

The **sun direction tied to the results clock** is the one with real value, and it is not a gimmick: press play on a summer day and the buildings light up from the east *while the solar feed-in curve climbs on the graph beside it*. That makes a physical argument the numbers alone do not — the map stops being a picture and becomes the same instrument as the chart. It is also the cheap half.

**Shadows** are the part people actually gasp at, and they are also where the effort and the risk sit. My reading: worth doing eventually, not worth doing first — and if they are ever done, they are a reason for 3D+ to exist rather than a decoration on it.

**Atmospheric scattering** is not worth it at any point I can see.

## (a) What a demo would show

A small clock control under the map: date, time, a play button, a speed. Press play with 3D+ on and one summer day runs in about twenty seconds — the lit faces of the roofs swing from east to west, the light goes warm at dawn, hard and white at noon, orange at dusk; the band above the horizon runs blue → orange → deep blue; the ground darkens after sunset. The chart's marker walks in step, so the moment on the map is the moment in the graph. **No shadows in the demo.**

## (b) Cost — AT estimates (unmeasured; no code was written)

| | AT (AI build time) | HT (your time) |
|---|---|---|
| **Demo version** — sun direction + colour + sky + ground dimming + a clock control, both areas, both themes, no shadows | **4-6 h** | ~20 min to look and say yes/no |
| **Polished version** — the above plus real cast shadows in 3D+, a hand-tuned dawn/dusk ramp, a night look, a rule for how the sun coexists with the data colours, and repaint/battery guards | **+10-18 h** on top (≈15-25 h total) | ~1 h across two review rounds |

Lead time is a separate matter and depends only on when it is picked up, not on the work.

## (c) Risks

1. **The sun can break the instrument — the biggest one.** When a map layer (kaartlaag) is on, the buildings are coloured *by data value* (`MapView.svelte` line 286). A sun that dims and tints those same buildings makes the data colour unreliable to read, and colour here is already carrying less than it appears to. Mitigation: let the sun move the shading only when no data layer is active, or keep it off the data-coloured surfaces entirely. This needs a decision, not just code.
2. **A known flicker may come back.** `roofs.js` lines 98-100 deliberately does *not* ask for continuous repainting, and names what that avoided: a subtle flicker under the semi-transparent panels, plus battery drain. A moving sun needs repaints — and because of the straight-line trap in §3 we cannot hand the gliding to the library and go quiet; we have to drive it. *Estimate: ten updates per second is plenty for a sun and far lighter than the sixty-per-second loop that caused the problem — but the flicker is a documented prior symptom, not a hypothetical. Pausing when the tab is hidden and when the clock is paused is part of the job, not an extra.*
3. **Shadows are where two 3D engines could collide.** Three.js draws inside MapLibre's own graphics context (`roofs.js` lines 84-86 and 96). Shadow rendering adds an extra drawing pass, and shared-graphics-state problems are exactly where that kind of setup breaks. *Estimate: the single most likely thing to eat a day.*
4. **Plain 3D can never look like night.** The library's hardcoded ambient floor and its opposite-colour tinting (§3) mean the flat blocks stay visible and blue-ish however low the sun goes. Only 3D+ can be genuinely dark. Two views will therefore behave differently — arguably fine, since that is what the "+" is for, but it should be a deliberate answer rather than a surprise.
5. **Frame rate is not a risk.** Measured: one merged mesh, 49,005 triangles at most, two draw calls. A shadow pass roughly doubles that and stays trivial for any machine that runs the app today. *The triangle counts are measured; the frame-rate conclusion is an estimate — nothing was profiled.*
6. **A tempting shortcut that is not free.** MapLibre 6.0.0 (July 2026) fixes the straight-line sun trap. Upgrading a major version of the map library is its own piece of work with its own risk, and is not part of any estimate above.

## (d) The question

The sun in the 3D+ view stands still today, in a spot where the sun never actually is. Making it move with the simulated clock is a small job; making it throw real shadows is a much bigger one.

**Do you want the moving sun built, and if so how far?**

- **A — Not now.** Costs nothing. The 3D+ view stays as it is.
- **B — The demo version (recommended).** Sun direction, colour, sky and ground dimming, tied to a play/scrub clock the charts share. **AT 4-6 h, no shadows.** You look at it, then decide about C.
- **C — Straight to the polished version, shadows included.** **AT 15-25 h**, and the shadow work carries the real risk of overrun.
- **D — Sun only, no clock control** — the sun follows wherever you hover on a chart. **AT ~3 h.** The cheapest way to find out whether the effect is worth anything at all.

**If you answer nothing, nothing happens** — this note stays a note and the 3D+ view is untouched.

*Related: [[Repo map]] (line 56 lists the roof layer), [[Start here]].*
