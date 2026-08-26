# Variant 22, standing on its own

This folder is a runnable copy of **one** variant out of the `new-compact` design lab:
variant 22, "the picture, trimmed". Nothing else from the lab is here, and nothing here
is part of the app.

## Run it

Double-click `start.bat`, or:

```
node serve.mjs
```

It serves on <http://localhost:5184/?v=v22&solo=1>. A small static server is needed
rather than opening `index.html` off disk, because Chrome will not load `@font-face`
files over `file://` and the two house fonts would silently fall back — which would mean
judging the design in the wrong typeface.

## What you are looking at

The app's right-hand results column, drawn twenty-two design rounds deep. Six cells run
across the top — **Mode / Chart / View / Carrier / Period / Search**. Click one to open
its panel; hovering an option previews it, clicking commits it.

Four charts are reachable:

- **Profiles** — the real 2025 model run, three views (Live, Import/Export,
  Consumption/Production)
- **Totals** — horizontal stacked bar pairs on one scale; four carriers, and two views
  on electricity
- **Flows** — a Sankey of the whole year, four sources and two sinks
- **Grid** — a load duration curve over an axis of hours, against two connection limits

Financial and Sustainability are visible but **out of service** — dimmed, struck
through, inert. That is deliberate: no charts are drawn for them yet, and in a design
whose whole point is real data, quietly falling back to a stand-in would be a lie.

Three pointer modes sit at the top right of the chart where they apply: **read**, **zoom**
and **pan**. Double-click in zoom mode puts the whole year back.

## Where the design is written down

- the **file header** of `variants/v22.js` — seven numbered changes, each with its reason
- **`LAB_META['v22']`** at the foot of the same file — `drive` (how to work it), `why[]`
  (nine design arguments), `changed[]`, and `cost`
- `CONTRACT.md` — the rules every variant in the lab obeys

Read the `why[]` entries. They are the part worth keeping when an implementation forces a
compromise: if you cannot keep the mechanism, keep the reason.

## Honesty markers

Some numbers in the Totals and Flows charts are **filler** — the workbook behind this is
an electricity model, so gas, fuel and the heat breakdown are invented. Every invented
row carries a `*` and a note underneath naming which rows are stand-ins. Keep that habit.

## What is real and what is a stand-in

| | |
|---|---|
| real | `data/profile-2025.js` — 35 040 quarter hours of one 2025 model run, out of `Example_ModelData.xlsx`. Nothing smoothed, nothing resampled |
| real | the design tokens and fonts in `lux/`, copied from `frontend/src/lib/lux` on main |
| stand-in | the catalogue in `variants/chartset.js` — invented for the design study, **not** the app's registry |
| stand-in | the gas, fuel and heat numbers, marked with `*` |
| stand-in | `model.js`'s deterministic fake series, used by the charts that have no real data |

## Deep links

`?v=v22&solo=1` — the single column, filling the window
`&theme=dark` — the dark theme
`&nums=1` — the measurements panel (text floor, hit target, chart top, overflow…)
`&calc=0` — hide the calculate row

Note the measurements panel reports the column height as a **failure** whenever the
window is taller than 720 px. That is expected and deliberate: variant 21 introduced a
column as tall as the window, and that premise and the lab's own 720 px floor cannot both
hold. The other six floors stay green.
