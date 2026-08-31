# Bedrijfsportaal — ontwerpstudie (issue #143)

Four designs for the LUX 2.0 company portal, each on its own port so you can put two side by side on
two monitors and argue about them.

## Run it

Double-click **`start.bat`**, or from this folder:

```bash
node serve.mjs
```

| | |
|---|---|
| <http://localhost:5190/> | **the hub** — all four, with a side-by-side comparison view |
| <http://localhost:5191/> | **1 · Werkblad** — the portal takes the window; settings as stacks, a chart board you compose |
| <http://localhost:5192/> | **2 · Overlay** — a window over the map, minimising to a dock; results as a 1/2/4 split |
| <http://localhost:5193/> | **3 · Lade** — a drawer beside the map in three widths; charts off a shelf into a feed |
| <http://localhost:5194/> | **4 · Vergelijker** — a matrix: columns are subjects, rows are charts |

Every port also takes `?v=v3` if you want one window to flip between designs, plus `?theme=dark`,
`?lang=en`, `?bare=1` (no lab strip, for screenshots) and `?notes=1` (design notes open).

A server is needed rather than opening the HTML off disk: Chrome will not load `@font-face` over
`file://`, and a design judged in a fallback typeface is judged wrong. Nothing else about it is
special — no build, no npm install, no network, no engine.

## What this is, and what it is not

It is a **skeleton**. Nothing here talks to a backend, which is what the issue asked for ("only make
a skeleton/scaffolding to show the UI/UX, so don't link it yet with the backend/API"). Every number
on every screen is invented and deterministic, generated in `lab/model.js` so the pictures have
believable shapes. The banner at the top of every page says so and never goes away.

What **is** real:

| | |
|---|---|
| real | the **43 controls** — ids, groups, ranges, labels, and which of them work in LUX 2.0 and which do not and why. Out of `backend/UIService/.../catalog/CompanyCatalog.java`, cross-checked against the 411 shape names in `zero_Interface-Loader/_alp/Agents/UI_company/Levels/Level.level.xml` |
| real | the **chart registry** and its three modes, out of `frontend/src/lib/results.ts` |
| real | the **colours and the fonts**: `lux/` is a copy of `frontend/src/lib/lux`, so every variant is drawn in the app's own tokens and the app's own typefaces |
| stand-in | every number, the company, its address, its fleet, and the 35 040 quarter hours |

## The files

```
hub.html          the comparison hub (port 5190)
variant.html      the page a variant port serves
serve.mjs         one node process, five listeners
extract.mjs       lift ONE variant out as a self-contained bundle — see below
start.bat         double-click to run

lab/
  i18n.js         the string table, NL and EN. No user-visible string lives anywhere else
  model.js        the company, the 43 controls, the chart catalogue, the generated year
  state.js        one store, shared by all four variants
  draw.js         every chart, hand-drawn into a measured SVG viewBox
  widgets.js      the shared atoms: sliders, the capacity table, the chart card, the trip grid
  shell.js        the lab strip, the boot, the repaint
  measure.js      window.LAB_MEASURE() and window.LAB_REACH() — what NUMBERS.md quotes
lab.css           the lab strip and the shared atoms
variants/
  index.mjs       the variant list: id, file, port, name, tagline
  v1-werkblad.*   v2-overlay.*   v3-lade.*   v4-vergelijker.*
lux/              tokens + the three house fonts, copied from frontend/src/lib/lux
```

## The documents

- **`INVENTORY.md`** — what the old AnyLogic Bedrijfsportaal could do, read out of the model source,
  and where each of those things lands here. This is the checklist behind "must contain at least all
  functionalities that existed in the old version".
- **`NUMBERS.md`** — what was measured: reachability, contrast, text size, hit targets, colour
  separation, overflow. Including the two contrast failures that were found and fixed, and one
  palette collision that is still live in the app.
- **`CONTRACT.md`** — the rules every variant obeys, and the (much larger) list of what is free.
- the **file header** of each `variants/*.js` — the design argument for that variant, and what it
  deliberately refuses to do.
- **`LAB_META`** at the foot of each variant file — `drive` (how to work it), `why[]` (the design
  arguments), `carries[]` (what it takes from the original). The lab strip's "Ontwerpnotities"
  button shows all three on screen.

Read the `why[]` entries. They are the part worth keeping when an implementation forces a
compromise: if you cannot keep the mechanism, keep the reason.

## Taking one variant to its own branch

The issue asks to be able to "easily replicate a single variant into a new branch". That is what
`extract.mjs` is for. It writes a folder holding the chosen design **and nothing else** — no other
variant, no hub, no comparison machinery — runnable on its own port, in the same shape as the
`new_ui_design/` bundle the previous round shipped:

```bash
node extract.mjs v3
```

Options: `--out <dir>` to choose where it lands (default `../bedrijfsportaal_<file>`),
`--branch <name>` to change the branch name it suggests, `--force` to overwrite.

It writes files and then prints the git commands. It never runs git itself: which branch this lands
on, and when, is your call.

## How the four differ, in one line each

|  | what it argues | how you get a second chart on screen | what it gives up |
|---|---|---|---|
| **1 Werkblad** | the portal deserves the whole window, as the original had | "Grafiek toevoegen" → a searchable list; cards reorder and widen | the map |
| **2 Overlay** | opening a company is a detour, not a destination | one click: 1, 2 or 4 panes | room — the panes are equal and smaller |
| **3 Lade** | most visits are a look, not a rebuild | a shelf of toggle chips; the feed has no maximum | side-by-side at the narrow width |
| **4 Vergelijker** | the screen exists to answer "what if", so comparison is the layout | add a row; every column draws it | room per cell, and per-cell windows |

All four carry all 43 controls, the capacity table with its NFATO row, the trip configurator, all
14 charts, and both languages. `NUMBERS.md` proves the first of those by driving the page.
