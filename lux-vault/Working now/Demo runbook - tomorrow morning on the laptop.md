# Demo runbook — tomorrow morning, on the laptop

*Written 28 July 2026, 23:20–23:45, on machine 2 (the laptop). Everything below was measured on this machine, on branch `ui-remake-part2` at commit `8ce2b90`. The demo was actually running while this note was written.*

**Verdict: the demo works on this laptop.** Engine and UI both start, all nine result tabs open, both datasets load, sliders recompute against the live engine, and the browser console stayed at **0 errors** through the whole click-through. Two things will bite you if you don't know them; they are §3 and §4.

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
| Both servers answering | **~5 s** after the compile |
| `GET /catalog?dataset=businesspark` | 200, 24 651 bytes, **1.8 s** |

So from double-click to a working screen is well under a minute, even cold.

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

**Cheap insurance:** open the demo once on the venue wifi and pan/zoom over the area you will show, so the tiles land in the browser cache before anyone is watching.

---

## 5. Pre-warm before you present

Two warm-up costs, both one-off per engine start:

- **Switching to Woonwijk the first time: 6.8 s.** Afterwards: **8 ms**. The engine computes the dataset on demand.
- First `businesspark` catalog: 1.8 s. Afterwards instant.

**So: start the app, click Woonwijk, click back to Bedrijventerrein, and both are then instant for the rest of the session.** Do this before the audience is looking.

---

## 6. Known rough edges — don't click these

Two controls are labelled **"nog niet gebouwd"** in the UI itself and will show a not-built panel:

- **Live simulatie** (the running clock from AnyLogic — board card A-46 is about building it)
- **Alle energiedragers** (stacked consumption/production per carrier)

One honest zero, not a bug: on the **Gelijktijdigheid** tab, *Klantlevering* reads 0. The screen explains it itself — the engine only fills that counter in the live-step path, never in the year run (`EnergyCoop.java:793`). Preserved source behaviour.

---

## 7. If something goes wrong

| Symptom | Cause | Fix |
|---|---|---|
| A **warning badge** appears in the header | The engine is not reachable and you are looking at a frozen snapshot | Restart: `start-lux.bat -Stop`, then `start-lux.bat`. The screen tells you this on purpose (`App.svelte:1201-1206`) — it will not lie to you about stale numbers. |
| "port 8080 / 5175 already in use" | A previous run is still alive | `start-lux.bat -Stop` |
| Engine window shows compiler errors | Should not happen — it compiled clean tonight | Nothing was started; the errors name file and line |
| Map is a flat colour | No internet for the tiles | Expected, see §4. Carry on — the overlays are all local |

**Full restart from cold takes under a minute.** If anything looks strange mid-demo, stopping and restarting is cheap.

---

## 8. What was not tested

Stated plainly, so nothing here is over-claimed:

- **The network-off case was not actually exercised** — §4's degradation is read from the code, not measured with the wifi switched off.
- **No screenshots were taken.** The browser pane was not displayed in the app during the session, so screenshot capture timed out. All verification above is from the accessibility tree, the network log, the console log and direct HTTP calls — not from looking at pixels.
- **The full click-through covered the nine result tabs, both datasets, one slider and the sun toggle.** It did not cover the company screen, the e-hub configurator, the capacity-sharing wizard, filters or the layer menu.
- **No cold-boot rehearsal.** The laptop was not rebooted and the launcher re-run from a truly cold machine; the cold *compile* was measured (13 s), but not a post-reboot start.
