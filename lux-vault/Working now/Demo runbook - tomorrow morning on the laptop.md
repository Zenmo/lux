# Demo runbook — tomorrow morning, on the laptop

*Written 28 July 2026, 23:20–23:45, on machine 2 (the laptop). Everything below was measured on this machine, on branch `ui-remake-part2` at commit `8ce2b90`. The demo was actually running while this note was written.*

**Verdict: the demo works on this laptop.** Engine and UI both start, all nine result tabs open, both datasets load, sliders recompute against the live engine, and the browser console stayed at **0 errors** through the whole click-through.

> ### If the screen ever loses its panels: press F5.
>
> That is the whole emergency procedure. It is worth knowing *why*, because the message you will be staring at is wrong and its advice is useless — see §0.

---

## 0. The one real failure mode — and why the screen will lie to you about it

*Found by an audit of the recompute path, then verified line by line against `8ce2b90`. This is the only confirmed demo-killer in the whole sweep.*

**What happens.** A slider drag and a scenario click both end in `postValues`. If that one call fails — engine hiccup, engine window accidentally closed, anything — both handlers do a bare `catch (e) { error = e.message }` and nothing else (`App.svelte:1030-1038` for sliders, `1152-1163` for scenarios). Unlike the dataset load, which has a proper static-snapshot fallback (`933-951`), these two have **no fallback and no retry**.

**What you see.** `{#if error}` at `App.svelte:1477` is the *first* branch inside `<main>`, so the error panel does not appear above the screen — it **replaces** it. The whole left slider dock and the whole right results dock (KPIs, every chart, the connections table) unmount at once. The map, the header and the dataset switcher survive, because they sit outside `<main>`.

**Why the message is misleading.** The text is hardcoded Dutch and blames the wrong thing: *"Kon dataset `businesspark` niet laden"* — but the dataset loaded fine, it was the recompute that failed. It then tells you to run `powershell spike/tools/run_server.ps1`. **That script does not exist in this repository** (`spike\` contains only `fixtures\`; the real launcher is `start-lux.ps1`). Do not go looking for it mid-demo.

**There is no dismiss button, and it does not clear itself.** `error` is cleared in exactly one place (`App.svelte:839`, inside `loadDataset`), which runs only when the dataset genuinely *changes*. Re-clicking the area you are already on does nothing — Svelte 5 sees the same string and does not re-run the effect.

**So there are exactly two ways out:**

1. **Press F5.** Fastest, and the engine is already warm, so it comes straight back.
2. **Click the *other* area** (Bedrijventerrein ↔ Woonwijk). That genuinely re-runs the load and clears the error.

**A correction to something stated earlier in this note's first draft:** the warning badge of §7 covers the *dataset-load* path only. On this recompute path the `live` flag is never set back to false (`App.svelte` has exactly two writes to it, `:908` and `:943`, and neither is on this path), so **no badge appears** — you get the misleading error panel instead. There is no heartbeat and no automatic reset.

**How likely is it?** It needs the engine to actually fail, and tonight it did not fail once across a full click-through, both datasets and four recomputes. But it is the one thing that turns a hiccup into a dead screen, so: F5.

---

## 1. The one command

```
C:\dev\lux2\start-lux.bat
```

Double-click it, or run it from a terminal. It checks prerequisites, compiles the engine, starts both servers in their own windows, waits until both really answer, and opens the browser. **Keep the window open** — closing it stops both servers.

To stop everything: `start-lux.bat -Stop`.

### What it does, measured tonight

| Step | Measured |
|---|---|
| Prerequisite checks | **9 of 9 passed** |
| Engine compile, cold | **13 s** (`BUILD SUCCESSFUL`, warnings only) |
| Engine compile, warm | **2.1 s** |
| `GET /catalog?dataset=businesspark`, engine already warm | 200, 24 651 bytes, **1.8 s** |

**Rehearsed from cold** — both servers stopped, the Gradle daemon stopped, then one `start-lux.bat`:

> `9 of 9 checks passed` · `engine compiled in 5.9 s` · **`both servers answer after 25.4 s`** · `LUX is running.`

**So budget half a minute from double-click to a working screen.** Most of that is not the compile: the engine's port answers after ~2 s, but it then has to load the dataset, and the first `/catalog` call took **15.5 s**. The launcher knows this and deliberately waits for `/catalog`, not just for the port — which is why its "ready" is honest and a plain port check would have lied by 23 seconds.

### The machine is ready

| Thing | State |
|---|---|
| Branch | `ui-remake-part2` @ `8ce2b90`, checked out, working tree clean |
| Java | OpenJDK **25.0.3** at `C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot` |
| Node / npm | **v24.18.0** / **11.16.0** |
| Frontend packages | **91 packages, 0 vulnerabilities**, already installed — nothing downloads at demo time |
| Engine fixture | `spike\fixtures\survey_fixture_businesspark.json` present, **3 318 939 bytes** (it is gitignored, so this was the thing most likely to be missing — it is not) |
| Ports 8080 / 5175 | free |
| WebGL | **WebGL 2.0**, Intel Arc Graphics via D3D11 — the map and the sun lighting run fine here |

---

## 2. What the screen shows

Two areas, switched by the two icons top-left: **Bedrijventerrein** (`businesspark`) and **Woonwijk** (`woonwijk`). Each has its own scenarios and its own sliders.

- Bedrijventerrein scenarios: Huidige situatie · Toekomstplannen · Buurtbatterij · Waterstof · Custom
- Woonwijk scenarios: Huidige situatie · 2030: Netcongestie · 2030: Oplossing · Custom

Result tabs, all nine opened cleanly with 0 console errors: **Profielen · Totalen · Net · Stromen · Opslag · Balans · Apparaten · GTO · Gelijktijdigheid**.

A welcome dialog (*"Welkom bij LUX energy twin"*) opens on load. Close it before you start talking.

---

## 3. A slider takes 13 to 17 seconds — plan your narration around it

**Measured tonight, three consecutive runs on `businesspark`: 17.0 s, 13.6 s, 13.3 s** for one `POST /values` (a full-year recompute returning ~1 MB). This matches the 11–16 s already recorded on board card **A-47**.

The screen does *not* freeze silently: a thin indeterminate progress bar runs across the very top (`App.svelte:1467-1471`) and `aria-busy` goes on. But a 2-pixel bar is easy to miss from a metre away.

**What to do:** move a slider, then say out loud what the engine is doing while it runs. Do not move three sliders in a row — that is three separate 13-second runs, two of them wasted.

**Safer alternative:** the *scenario* buttons are one click and one run each. If you want the demo to feel fast, drive it with scenario buttons rather than sliders.

---

## 4. The map background comes off the internet

This is the only part of the demo that needs a network. The basemap tiles are fetched live (`frontend/src/lib/components/MapView.svelte:65-68`):

| Basemap | Source |
|---|---|
| dark / light | `basemaps.cartocdn.com` |
| grijs | `service.pdok.nl` (BRT achtergrondkaart) |
| luchtfoto | `service.pdok.nl` (ortho25 aerial) |

**Everything else is local**: the UI, the engine, all GeoJSON overlays (`/data/*.geojson`), all three fonts, echarts, maplibre. Verified against the actual network log — no other external request was made.

**If the wifi is bad tomorrow**, the map does *not* hang: `MapView.svelte:170-173` deliberately builds an inline style with a flat background colour so the map's `load` event fires independently of the network. You would get the buildings, cables, chargers and congestion overlays drawn on a flat coloured background instead of on a street map or aerial photo. Degraded, not broken. *(This is read from the code, not tested with the network off.)*

**Which basemap you are left on matters, because it is remembered.** The UI offers three buttons — `kaart`, `grijs`, `luchtfoto` (`App.svelte:56`) — and `kaart` resolves to the dark or light CARTO layer from the theme. On the **dark** default, missing tiles are nearly invisible: the flat colour behind them is `#0a0d12`, almost the same as the imagery. On **luchtfoto** they are glaring: a flat beige `#c2c6b6` field. So if you leave the app on aerial photo tonight and the wifi is bad tomorrow, the demo *starts* on the ugly case without you touching anything. **Leave it on `kaart`.**

Also worth knowing: MapLibre uses the ordinary browser HTTP cache and there is no service worker, so a network drop *mid-demo* leaves already-loaded tiles on screen and only blanks newly panned or zoomed area. The flat-colour case is at its worst on a cold start, not on a drop.

All four tile sources were reachable from this laptop tonight: CARTO dark **200 in 0.45 s**, CARTO light **200 in 0.06 s**, PDOK grijs **200 in 0.48 s**, PDOK luchtfoto **200 in 0.46 s**.

**Cheap insurance:** open the demo once on the venue wifi and pan/zoom over the area you will show, so the tiles land in the browser cache before anyone is watching.

---

## 5. Pre-warm before you present

Two warm-up costs, both one-off per engine start:

- **Switching to Woonwijk the first time: 6.8 s.** Afterwards: **8 ms**. The engine computes the dataset on demand.
- First `businesspark` catalog: 1.8 s. Afterwards instant.

**So: start the app, click Woonwijk, click back to Bedrijventerrein, and both are then instant for the rest of the session.** Do this before the audience is looking.

### The app remembers where you left it — and it remembers *per browser*

Measured on the running app: `localStorage` holds `lux-dataset`, `lux-theme`, `lux-lang` and `lux-basemap`, and the URL hash carries the full set of slider values. After a restart the app reopened on **Woonwijk**, because that is where the previous session had left it.

Two consequences:

1. **Open the demo tonight in the browser you will actually present from**, do the warm-up of §5, and leave it on **Bedrijventerrein / Huidige situatie** with basemap **`kaart`**. That is the state it will greet you with tomorrow.
   This matters more than it sounds: `localStorage['lux-dataset']` takes **priority** over the businesspark default (`App.svelte:73-81`). If the browser was last left on Woonwijk, tomorrow's very first paint is a cold 6.8-second Woonwijk load — while the launcher has already declared itself ready, because it only ever probes businesspark (`start-lux.ps1:393`, `RunCatalogServer.java:19-20`). Ready and on-screen are not the same thing.
2. The warm-up above and this state are *not* shared between browsers. Warming it up in one browser does nothing for another.

*(A stale value cannot break it: an unrecognised basemap is ignored on read (`App.svelte:85`) and falls back to dark on use (`MapView.svelte:70`) — both checked.)*

---

## 5a. Do not click the `#` button — it makes the app look completely broken

Three identical 29-pixel squares sit together at the right of the header: **language**, **`#`**, and **sun/moon (theme)**. The middle one is a developer aid. Pressing it puts the interface into **KEY mode**, where every label on every screen is replaced by its internal row name — `results.chart.balans`, `map.overlay.needsYearRun`, `app.dataset.businesspark`. To an audience it reads as a total failure.

Verified in source: `lib/i18n/lang.svelte.ts:17` declares `type Lang = 'nl' | 'en' | 'key'` and `:26` persists it under `lux-lang`, **so it survives a reload** like everything else in §5.

- **Check tonight:** `localStorage['lux-lang']` must read `nl` or `en`. Measured tonight on this laptop: **`nl`** — correct.
- **If it happens live:** click `#` once. It returns to the language it came from (`LanguageSwitch.svelte:42` keeps the previous value in its own `lux-lang-prev` row).

## 5b. Drag a slider in one sweep — do not creep

`App.svelte:1024` debounces slider input by **220 ms**, and `ControlPanel.svelte:394` passes `disabled={busy}` into the control while the recompute runs (`Slider.svelte:51,90`: opacity 0.5, `cursor: not-allowed`).

So if you drag slowly and **pause for more than a fifth of a second with the mouse still down**, the recompute fires on the value you paused at, the slider greys out and the thumb stops following your cursor for the next 13–17 seconds. The engine then runs the paused value, not the one you meant to release on.

**Drag in one continuous movement and let go.** Or use the scenario buttons, as §3 already recommends.

## 5c. Two Financieel charts need a building selected first

On **Financieel**, the *Aansluiting* and *Totaal* views show a dashed empty box with an explanatory sentence unless a connection is selected on the map. On **Woonwijk** those two are empty whatever you do.

**Demo Financieel on Bedrijventerrein, and click a building on the map first.**

## 5d. Switching area rebuilds the map from scratch

The area switch tears the MapLibre map down and builds a new one, which re-fetches its tiles. Two consequences: the map goes blank for the duration of the load, and any running sun playback stops. This is another reason the §5 warm-up belongs before the audience arrives — and a reason not to switch areas while the sun animation is running.

## 6. Known rough edges — don't click these

Two controls are labelled **"nog niet gebouwd"** in the UI itself and will show a not-built panel:

- **Live simulatie** (the running clock from AnyLogic — board card A-46 is about building it)
- **Alle energiedragers** (stacked consumption/production per carrier)

One honest zero, not a bug: on the **Gelijktijdigheid** tab, *Klantlevering* reads 0. The screen explains it itself — the engine only fills that counter in the live-step path, never in the year run (`EnergyCoop.java:793`). Preserved source behaviour.

---

## 7. If something goes wrong

| Symptom | Cause | Fix |
|---|---|---|
| **The sliders and all the charts vanish**, one panel of text left over the map | A recompute failed — see §0 | **F5.** Or click the other area. Ignore what the panel says; it names the wrong cause and a script that does not exist. |
| A **warning badge** appears in the header | The engine was unreachable *when the area loaded*, so you are looking at a frozen snapshot | Restart: `start-lux.bat -Stop`, then `start-lux.bat`. This badge is deliberate (`App.svelte:1201-1206`) — it will not lie to you about stale numbers. Note it does **not** appear for the §0 case. |
| **"2 of 9 checks failed - nothing was started"**, two red lines about ports 8080 / 5175 | Last night's servers are still running | `start-lux.bat -Stop`, then start again. The red lines print this fix themselves. **Or just open http://localhost:5175/ — if those ports are busy, the demo is already running.** |
| Engine window shows compiler errors | Should not happen — it compiled clean tonight | Nothing was started; the errors name file and line |
| Map is a flat colour | No internet for the tiles | Expected, see §4. Carry on — the overlays are all local |

**Full restart from cold takes under a minute.** If anything looks strange mid-demo, stopping and restarting is cheap.

---

## 8. What was not tested

Stated plainly, so nothing here is over-claimed:

- **The network-off case was not actually exercised** — §4's degradation is read from the code, not measured with the wifi switched off.
- **No screenshots were taken.** The browser pane was not displayed in the app during the session, so screenshot capture timed out. All verification above is from the accessibility tree, the network log, the console log and direct HTTP calls — not from looking at pixels.
- **The full click-through covered the nine result tabs, both datasets, one slider and the sun toggle.** It did not cover the company screen, the e-hub configurator, the capacity-sharing wizard, filters or the layer menu.
- **No reboot.** A stop-everything-and-restart rehearsal *was* done (§1, 25.4 s, with the Gradle daemon killed first), but the laptop itself was not rebooted, so OS-level caches were still warm.
