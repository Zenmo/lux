# G4-② — clickable map, multi-GC picker, map overlays

Session log. Worktree `C:\dev\lux2\.claude\worktrees\agent-add9616fe9ccf2867`, branch `g4-2-map-interactions`.
Spec: `REMAKE_SPEC - Zero_Interface shell.md` §3 (OL_MapOverlayTypes), §7 (OL_UIMode), §8 (multi-GC click).
Frontend only — no backend file touched, so the gate is `npm run build` + svelte-check + a live browser check.

## Numbers

| | |
|---|---|
| Overlays implemented | **5 of 8** (DEFAULT, ELECTRICITY_CONSUMPTION, PV_PRODUCTION, GRID_NEIGHBOURS, CONGESTION) |
| Overlays blocked-honest | 3 (ENERGY_LABEL, PARKING_TYPE, CUSTOM) — shown, disabled, with the reason on screen |
| UI modes | 7 declared, **1 implemented** (DEFAULT); 6 registered with owner + note, no literal branching |
| Labels through the table | **43 new**, 83 rows total after rebasing on G3-U0 — zero hardcoded UI strings added |
| Build | exit 0, **7.1 s** vite + svelte-check **0 errors / 1 warning** (the known `ControlPanel.svelte:21`) |
| Multi-GC buildings in the data | businesspark 12–13 of 162 (max 21 addresses), woonwijk 10 of 658 (max 12) |

## What was built

1. **`lib/uimode.svelte.ts`** — `OL_UIMode` as a 7-row registry plus `registerMapClickHandler` /
   `dispatchMapClick`. That is `f_clickOnMap` as a handler lookup instead of a switch: DEFAULT ships,
   FILTER / EHUB / EHUBSELECTION / CAPACITY_SHARING_SELECTION / ADD_CUSTOMGC / REMOVE_CUSTOMGC each carry
   `implemented: false`, an owner and a note. EHUB is `handlesMapClick: false` — the source has no case for it
   by design. Nothing in the app branches on a mode literal (issue #5).
2. **Multi-GC building click** (`lib/components/GcPicker.svelte`) — clicking a footprint with one connection
   selects it directly (the results header sentence keeps reacting through the existing `highlightId` chain);
   more than one opens the picker. Index semantics are the source's: **index 0 = the building total**,
   index k = the k-th connection. Both the source's `Vorig adres` / `Volgend adres` cycle buttons and a list
   drive the same index — the cycle alone is unusable for the 21-address building this dataset contains.
   The building total is **not** a client-side sum: it goes through the engine's `POST /coop`, which builds a
   temporary EnergyCoop over the connections, reads it and removes it, so the peak that comes back is the
   collective peak. Verified: `/results` returns 225 connections before and after a `/coop` call — it leaks nothing.
3. **`lib/overlays.ts` + `MapOverlayStrip.svelte`** — the 8-slot strip with the `Lagen` collapse toggle, slot
   order from `f_initializeMapOverlayButtons` (settings list in its own order with DEFAULT force-inserted at 0,
   else the fallback list, `+ PARKING_TYPE` only for RESIDENTIAL). Thresholds are the source's own:
   10/50/150/500 MWh for non-residential consumption, 1500/2500/4000/6000 kWh for households, the
   60/80/100 % congestion steps, and the congestion direction radio `Afname` / `Teruglevering` / `Beide`.
4. **Selection on the map** — a 3 px accent outline on the clicked building, a ring per contained connection and
   a thicker ring on the active address.

## Colorblind rule

No overlay carries meaning by colour alone. Every class gets **four** cues: a viridis/Okabe-Ito colour, a
hatch pattern (solid / vertical / horizontal / diagonal / cross, drawn as 8×8 `ImageData` tiles), an outline
width that grows with the class, and a numbered legend row that spells the range out. The rank number in the
legend is the same number the hatch/width encode, so the legend can be read without seeing colour at all.

## Blocked-honest, with the reason measured

- **ENERGY_LABEL** — the engine HAS the field: `GridConnection.p_energyLabel`, enum
  `OL_GridConnectionEnergyLabel {A..G, NONE, UNKNOWN}`. `/results` does not serialize it. Backend gap, stated
  on the button.
- **PARKING_TYPE** — the loader knows `p_eigenOprit` per house; nothing exposes it. Same treatment. It still
  appears in slot 5 on woonwijk (RESIDENTIAL) and as a non-loaded extra on businesspark, so the add-order
  difference is visible on screen.
- **CUSTOM** — a project override hook by design; its source button text is literally `OVERSCHRIJF DIT VELD`.

Deliberate deviation from the original: the remake HIDES unloaded overlays. Showing all 8 with a reason makes
the gap auditable instead of invisible. Flip `served` in the registry when the data lands.

## G3-U5 seam

`/geo` v2 (engine polygons + GC-ids) had not merged, so the building↔connection join comes from the static
`data/<ds>.buildings.geojson`, marked `TODO(G3-U5)` in `App.svelte`. Measured gap on the businesspark session:
the geojson carries **219** conn_ids of which **208** are engine connections; the engine has **225**, and every
PV producer in the run (`1115`, `1120`, `1121`, `1126`, `1128`, `1133`, 5.3–106.9 MWh) sits on a numeric-id
connection with **no** BAG footprint. That is why `PV opwek` initially painted 162 identical buildings — a real
data gap, not a bug. Fixed by also painting the connection dots (`connRanks`), which is the honest rendering
until the engine serves polygons.

## Live verification (dev server :5183, engine :8080, DOM evidence only)

Predecessor's trap confirmed and avoided: WebGL screenshots freeze. Everything below was read with
`javascript_tool` from the DOM, `map.querySourceFeatures` and `map.getPaintProperty`.

| check | evidence |
|---|---|
| single-GC building click | pand `0505100000000062` → no picker; scope panel `Aansluiting / addressuid.0505010000089590`; `houses-sel` filter `["in",["get","pandid"],["literal",["0505100000000062"]]]`; 1 feature in `sel-gc` |
| multi-GC building click | pand `0505100000037794` → picker `Pand met 4 adressen: 0505100000037794`, status `Je kijkt naar de som van alle 3 addressen in dit pand`, 5 options, scope `Pand (alle aansluitingen)`; the 4th address is flagged `geen engine-aansluiting` and disabled (it is genuinely absent from both `/results` and `/geo`) |
| picking address k | option 2 → scope heading `addressuid.0505010000092894`; `Volgend adres` → index 3, heading `addressuid.0505010000092895` |
| multi-GC on woonwijk | pand `0450100000002744` → `Pand met 12 adressen`, 13 options, coop over **12** connections |
| DEFAULT | `fill-color "#007e84"`, hatch layer `none`, 0 ranked features |
| ELECTRICITY_CONSUMPTION | 153/162 buildings + 11 dots ranked; 5 hatch kinds present; histogram 29/73/32/18/1; legend `< 10 MWh … ≥ 500 MWh` |
| — on woonwijk | 658/658 buildings ranked; legend `< 1.500 kWh … ≥ 6.000 kWh` (the household thresholds) |
| PV_PRODUCTION | legend `geen opwek / < 90 MWh / ≥ 90 MWh`; the 6 producing connections land in classes 2–3 (`1121` = 106.9 MWh → class 3) |
| GRID_NEIGHBOURS | 14 loops, 38 grid nodes coloured, legend `Lus 1 · T31 (10)` … `Lus 14 · T14 (3)`; node paint switches to `["match",["get","ovl"],1,"#E69F00",…]` |
| CONGESTION | 38 nodes ranked; direction radio genuinely re-buckets — afname 115/29/18, teruglevering 161/1, beide 114/29/19 |
| blocked overlays | 3 buttons `disabled=true` with their reason rendered as text (`data-testid="map-overlay-blocked-note"`) |
| RESIDENTIAL add-order | woonwijk slots `0:DEFAULT 1:ELECTRICITY_CONSUMPTION 2:PV_PRODUCTION 3:GRID_NEIGHBOURS 4:CONGESTION 5:PARKING_TYPE 6:ENERGY_LABEL 7:CUSTOM` |

## Bug found and fixed during verification

`map.addImage(id, canvasElement)` throws `mismatched image size. expected: 0 but got: 256` in MapLibre 5 — it
wants `ImageData`, not a canvas. It failed silently inside the layer-creation path, so only `houses-fill` was
ever added. Caught because the layer census came back with one layer instead of eight.

## Not in this unit

- FILTER mode and the GC filter panel — G4-③.
- EHUB / EHUBSELECTION and the hub configurator — G4-⑤.
- ADD_CUSTOMGC / REMOVE_CUSTOMGC — the tabElectricity slice.
- The engine-polygon `/geo` v2 switch — G3-U5, seam marked in `App.svelte`.
