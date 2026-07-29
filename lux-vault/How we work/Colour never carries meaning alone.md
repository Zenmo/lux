# Colour never carries meaning alone

Auke, this project's main reader, is colourblind. A green dot meaning "running" and a red dot meaning "failed" are the same dot to him. So in everything this project produces — the interface, the notes, the boards — **colour is never the only carrier of a meaning**. Something readable with no colour vision carries it too.

This is a standing requirement, not a preference. It applies to screens being built and to notes being written, and every screen's done-when includes a colour-blind pass, next to the check on interface words.

## The rule

Whenever colour encodes a class, a rank or a state, pair it with at least one cue that survives without colour.

The map layers are the worked example and set the bar: each class carries **its colour, a hatch pattern, an outline width that grows with the class, and a numbered legend row that spells the range out in words**. The rank number in the legend is the same number the hatch and the outline width encode, so the legend can be read start to finish with no colour vision at all. Proven on the running app in [[Proof — GUI tour, 25 July]].

The general form, per kind of element:

| Element | The cue it must carry besides colour |
|---|---|
| Status | shape — circle / diamond / triangle / square |
| Selected state | the accent **plus** a check mark **plus** a ring |
| Chart series | a marker, a dash pattern, a hatch, or a direct label |
| Map class | hatch pattern **and** outline width **and** a numbered legend row naming the range |
| Legend row | its own shape, with the name and the number printed next to the swatch |

## What already meets it — copy these rather than re-invent them

- `CustomButton.svelte` — selected state is accent fill **plus** a check-mark glyph **plus** a 2 px inset ring **plus** weight 600→800. Three non-colour cues; the file says so in its own comment.
- `DemoBadge.svelte` — dashed outline plus a warning triangle plus the literal word; colour is decoration only.
- `overlays.ts` — each overlay bucket carries a line width and a numeric rank, and the map's overlay strip renders rank number + swatch + width bar + range label on every row.
- `MapView.svelte` voltage classes — voltage rides on colour **and** line width **and** dash pattern. Measured: the two pairs that collapse for a deuteranope in that ramp (50 kV/110 kV at distance 27.2, 50 kV/380 kV at 37.8) are both rescued by the differing widths and dash arrays.
- The status pill in `App.svelte` — icon plus word plus colour.
- The "on" states in `FilterPanel`, `EHubPanel`, `CapacitySharingModal`, `MapOverlayStrip` and `GcPicker` — accent fill paired with weight 700/800 and a border change.
- Line charts in `charts.ts` — solid versus dashed, per the file's own header comment.
- The bars in Totalen and the summer/winter week stacks — each bar carries a hatch pattern as well as a colour, and the legend prints the name, the MWh and the percentage beside every swatch.
- The map legend — every row carries a shape (square, dot, ring, line, dashed line) as well as a colour, plus its name and its count.
- Tabs and radio buttons — the chosen tab is a white card with bolder type, not just a hue; radio buttons are an empty ring versus a filled ring.

## Where the five screens still break it

Eleven places where removing the colour removes the meaning, measured in [[Audit — visual state of the five screens]] §7. Not every row has been re-checked since that measurement.

| # | Where | What colour alone is saying | What is missing |
|---:|---|---|---|
| 1 | Transformer load on the map (`MapView.svelte`, 5 classes on the station circles) | roomy / 60–80 % / tight / overloaded / unknown | Radius is fixed per station type, so load changes only the fill. The 60–80 % and 80–100 % classes collapse for a deuteranope (sRGB distance 13.2, luminance difference 0.059; protanopia 21.4). Needs a ring-thickness step or a fill pattern per class. |
| 2 | Congestion choropleth (`MapView.svelte`, 4 classes) | roomy / limited / full / queue | The same two hues collapse the same way. Needs hatching or a per-class outline weight — `overlays.ts` already proves the pattern. |
| 3 | Outage choropleth (`MapView.svelte`, 3 classes) | 1–4 / 5–9 / 10+ outages | Survives colour-vision deficiency (closest pair 79.1) but has no second cue at all. A count label or a density hatch would make it readable at a glance. |
| 4 | Station types (`MapView.svelte`, 7 types) | which type of station this is | Two pairs are indistinguishable: Transportverdeelstation vs Distributieverdeelstation (deuteranopia distance 28.6, identical radius 4.0) and Netstation vs Klantstation (34.1). Klantstation and Klantstation met medegebruik share both colour and radius, so they are identical to every viewer. The major types need distinct marker shapes. |
| 5 | Feeder levels (`MapView.svelte`, `App.svelte`) | low / medium / high voltage service areas | Low and medium collapse for a deuteranope (distance 35.9). Mitigated because only one level renders at a time and the legend names it — but the legend swatch itself is colour-only. |
| 6 | The "good" flag on a KPI card (`KpiCard.svelte`) | this number is good | The value turns green and nothing else changes. 5 call sites in `ResultsPanel` and `ScopePanel`. Needs a glyph or a worded suffix. |
| 7 | Focus on the connections search box (`ResultsPanel.svelte`) | this field has keyboard focus | Border colour only. Restore the outline. |
| 8 | Focus on the sortable table headers (`ResultsPanel.svelte`) | this header has keyboard focus | Label text colour only. Restore the outline. |
| 9 | Bar, stacked-bar, pie and Sankey series (`charts.ts`) | which band or slice is which series | The distinction lives in the legend swatch colour only. Needs direct labels or per-series hatching. |
| 10 | Legend swatches in `App.svelte` (load / congestion / outage) | which class this row is | The rows do have text labels, so the legend itself reads — but every swatch is a 9×9 px dot of a single colour, so the legend cannot teach the map. Fixing rows 1–3 fixes these too. |
| 11 | The company trip grid (`CompanyPanel.svelte`) | this hour is selected | Accent fill versus transparent on a 12×12 px cell. Filled-versus-empty is itself a lightness cue and the pressed state is announced correctly to screen readers, so this is borderline — unverified at 12 px on screen. |

**One more, outside that list**: in 3D and in 3D+ the colour is the only difference between the map's building classes. The hatch patterns and outline widths live only in the flat 2D map. A hatch on the roofs is possible as a stripe pattern per class and would be its own small job — see [[Proposal - colouring the buildings in 3D+]].

## The same rule in notes

A note may not lean on colour either: a coloured dot, a red/green cell or a highlighted row has to say in words what it means. Status in this vault is carried by shape — circle, diamond, triangle, square — for the same reason.
