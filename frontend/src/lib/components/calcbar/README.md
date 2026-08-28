# The Calculate-year module

The one control that runs the engine. Issue #160 asked for three things, and this folder is all
three:

1. take it out of the results column,
2. put it top centre of the screen under the menu bar, as a module of its own,
3. offer **several designs** to compare, with a way to lift exactly one of them onto a branch that
   can be merged into main.

## What moved

It used to be the first row of the results column — `.rc-calc` in
[`../output/ResultsPanel.svelte`](../output/ResultsPanel.svelte), welded into that panel's slab.

**Behaviour did not change.** Four states (`rest` / `stale` / `busy` / `flash`), the same
`rc.calc.*` words for each, the same 1.6 s "done" flash after a run ends, the same `disabled` while
the engine is busy, and the same `data-testid="rc-calc"` on the button. The flash bookkeeping in
`CalculateBar.svelte` is the block that stood in `ResultsPanel`, moved across unedited. No labels
were added, changed or removed, so `tools/i18n/freeze-nl.mjs --check` and the key-parity check are
untouched by this work.

**Which screens it appears on did not change either.** `showCalcBar` in `App.svelte` spells out the
same set the button always had: the engine answers, the first read has landed, and the right rail is
showing the results column — not the trafo detail panel and not the company portal, neither of which
ever carried it. Widening it to every screen is a reasonable next step and a separate decision; it
is deliberately not taken here, because #160 asked to move the control, not to give it new places.

## The files

| file | what it is | survives a pick? |
| --- | --- | --- |
| `CalculateBar.svelte` | the module: the four states, the words, the dock that puts it under the header | yes |
| `types.ts` | the contract a face implements — the six props, and nothing about the lab | yes |
| `CalcBarBar.svelte` … `CalcBarQuiet.svelte` | the faces. One design each, self-contained | the one you pick |
| `variants.ts` | the lab's registry and its `?calcbar=` reading | no |
| `CalcBarLab.svelte` | the lab: switches faces, mounts the picker | no |
| `VariantPicker.svelte` | the strip you click to flip between designs | no |

A face gets `state`, `label`, `note`, `staged`, `busy`, `ariaLabel`, `onrun` and nothing else. It
decides how to *draw* the state, never what the state means or which words describe it — that is
resolved once, in `CalculateBar.svelte`, so all four say exactly the same thing.

## Comparing the designs

Start the app the normal way ([`start-lux.bat`](../../../../../start-lux.bat), or the two halves by
hand as in the [root README](../../../../../README.md)), then open **one URL per design**:

| | | |
| --- | --- | --- |
| <http://localhost:5175/?calcbar=v1> | **Bar** | the shipped slab, lifted out of the column: label left, state right |
| <http://localhost:5175/?calcbar=v2> | **Pill** | smallest footprint over the map; the state becomes a count, not a sentence |
| <http://localhost:5175/?calcbar=v3> | **Split** | action and state as two welded cells — the state is a peer, not a caption |
| <http://localhost:5175/?calcbar=v4> | **Quiet** | silent until it matters: plain at rest, loud only when edits are unrun |

The parameter also switches on a small dashed picker next to the module, so you can flip between all
four **on one page**, with the same dataset, the same scenario and the same staged edits under your
hands. Every flip rewrites the address bar, so whatever you are looking at is always a link you can
send to someone.

Without `?calcbar=` the app draws the default face (`v1`) and none of the lab is mounted. Anyone who
opens the branch and does not read this file sees a normal app.

Worth doing while comparing, because three of the four states only last a moment:

- **press it** and watch `busy` → `flash` → `rest` — a run takes some tens of seconds, so there is
  plenty of time to look at `busy`, and `flash` holds for 1.6 s;
- **hold a slider mid-drag** for `stale`, the state the four designs disagree about most. It is
  genuinely brief in this app and that is not this module's doing: `onSliderCommit` in `App.svelte`
  applies a released slider to the engine and unstages it again, and `onScenarioPick` runs the year
  outright. What keeps `stale` on screen is a drag in progress, or a slider moved while the engine
  is already busy (its commit returns early and the edit stays staged).

The engine has to be running: without it the app falls back to the static snapshot and there is no
button at all, exactly as before this change.

If you started the dev server by hand with `npm run dev` rather than through `start-lux.bat`, Vite
picks its own default port (5173) instead of 5175 — use whichever it printed.

## Shipping one design to main

```
node tools/calcbar-pick.mjs v2
```

Keeps `v2`, deletes the other three faces, the lab, the picker and the registry, and repoints the
module at what is left. What remains is three files with one design in them, no `?calcbar=`
parameter and no dead code — a normal module, ready to merge. `--dry-run` shows the plan first, and
`--list` names the ids.

It works by line tags, not by parsing: every line belonging to one face ends in `calcbar:<id>`, every
line belonging to the lab ends in `calcbar:lab`, and the line naming the shipped face ends in
`calcbar:default`. Untagged lines are never touched, and only `CalculateBar.svelte` carries tags at
all — so you can also do it by hand in about a minute if you would rather see every keystroke.

Afterwards: read the header of `CalculateBar.svelte` once (it still explains a choice that no longer
exists), run `npm run check --workspace demo/frontend`, and commit on a branch of its own.

## Adding a fifth design

1. copy the face you want to start from, e.g. `CalcBarPill.svelte` → `CalcBarStack.svelte`, and open
   it with a comment saying what it argues for and what it gives up — the four existing ones all do,
   and that paragraph is the part worth keeping when an implementation forces a compromise;
2. add one line to `VARIANTS` in `variants.ts`, tagged `/* calcbar:v5 */`;
3. add one import line and one `VIEWS` line to `CalcBarLab.svelte`, both tagged `/* calcbar:v5 */`.

One tagged line per face per file, tag at the end of the line. A line carrying two faces, or a face
spread over two lines, is the one thing that would break the pick script.
