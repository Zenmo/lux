# Colouring the buildings in 3D+

**Built and measured, 27 Jul.** Route B was chosen and carried out: the buildings colour in 3D+ exactly as they do in 2D and 3D. The proposal that led to it is kept below, because it is the record of why the other two routes were not taken.

## What is true now

Switch on a data layer and every roof in 3D+ takes its building's own colour. Measured in the running app, both areas, no errors in the browser:

| area · layer | buildings with a 3D roof | given a class by the layer | carrying **exactly** the colour the 2D map gives that same building |
| --- | --- | --- | --- |
| Woonwijk · energy label | 654 | 384 | **384** (0 different, 7 distinct colours) |
| Bedrijventerrein · grid load | 150 | 141 | **141** (0 different) |

Buildings the roof file has no shape for keep a shape instead of vanishing: a block at their stored height, or — when even the height is unknown — their flat outline. Measured: in both areas the buildings without a roof are **exactly** the ones without a height (4 of 658 and 12 of 162; all of them new-build, permit granted or construction started, because the national service reconstructs from a laser scan that does not exist yet). So all 16 show as a flat outline today, and none is given an invented height.

**How the building numbers came back.** The build step that makes the roof files downloads the buildings one by one, by BAG number, and used to throw those numbers away when writing. That step is removed: the small companion file next to each 3D model now lists, in write order, which building owns how many triangles. The 3D model itself did not change — same size, same 49 005 and 11 978 triangles. Checked before anything was wired up, by comparing each labelled stretch's own highest point with that building's stored height: median difference **0.03 m** (Woonwijk) and **0.17 m** (Bedrijventerrein), against **0.25 m** and **1.18 m** when the labels are deliberately shifted by one — so the labelling is real, not merely plausible.

**Cost of drawing it**: unchanged. The colour rides along as an extra number per corner point on the one mesh that was already there, so the whole neighbourhood is still one draw pass; recolouring rewrites a list of numbers and asks for a single frame.

**Not looked at by human eyes.** Screenshots of this map freeze in the machine's browser, so everything above is read out of the running app rather than seen. Worth a glance in [the app](http://localhost:5175) — switch to 3D+ and turn on a layer.

**Still true, and unchanged by this**: in 3D and 3D+ the colour is the only difference between the classes; the hatch patterns and outline thicknesses live only in 2D.

---

*Below: the proposal as it stood before the work, kept for the reasoning. The choice was card **A-44** on [[Auke's board]].*

## What is true now

Turn on a data layer (the **Lagen** menu) and the buildings take a colour per building — in **2D** and in **3D**. In **3D+** they stay one flat teal, whatever layer is on.

That is not an oversight in the switching; it is the data. In 2D and 3D the map draws our own building outlines, and each outline carries the building's number, so the map can be told "building 03621… is class 3, paint it orange". The 3D+ roofs are a different thing entirely: one downloaded 3D file per area, and **inside that file all the buildings are welded into a single anonymous lump of triangles** — no names, no numbers, no separation. Measured on both files:

| area | buildings | triangles | what the file contains |
| --- | --- | --- | --- |
| Woonwijk | 654 | 49 005 | 1 shape, 1 part, corner positions only |
| Bedrijventerrein | 150 | 11 978 | 1 shape, 1 part, corner positions only |

So the roofs get **one** colour, handed over once when you switch to 3D+, and there is no way to say "this triangle belongs to that building" — the file does not know.

## Whose limitation is this? Ours.

The national 3D building service (3D BAG) hands out buildings **one at a time, by their building number**. That is exactly how our own build step uses it: it reads our list of building numbers, and then asks the service for each number separately — one request per building, 654 requests for the Woonwijk. Nothing about that service is coarse or anonymous.

The identity is lost in the last step, in **our own** program. While it works, that program holds each building's triangles as its own batch, and even does per-building work on them (it puts each building's floor at ground level separately). Then it pours all the batches into one list and writes what its own description calls a minimal 3D file: one buffer, one shape, one part. The building numbers are counted and thrown away.

There was a good reason: one shape means the whole neighbourhood is drawn in a single pass, which is why 3D+ costs almost nothing to display. Splitting it into 654 separate shapes would trade that away. But that trade is not necessary — see route B.

The program is on this machine: `C:\dev\lux-refactor\data\layers\bag\build\build_area_roofs.py`, in the predecessor repository, with both its input files still in place and all four of its dependencies installed (measured: Python 3.13.5, duckdb 1.5.4, pygltflib 1.16.5, mapbox_earcut 2.0.0, numpy 2.3.1).

**One limit that is real, and no route removes it**: the service does not have a 3D shape for every building. Measured — Woonwijk **654 of 658**, Bedrijventerrein **150 of 162**. Those 4 and 12 buildings have no roof in 3D+ at all today, and will not get one whatever we choose here.

## Can the lump be cut back into buildings?

Two routes were tried on the real files, offline, changing nothing.

**Cutting by geometry fails.** The obvious idea — "each building is a closed shape, so let the shapes fall apart by themselves" — breaks on terraced houses: they share their party walls corner for corner, so they are welded together. Measured: Woonwijk's 654 buildings fall into **162** lumps, and **106** of those lumps cover more than one building. Dead end, and it is worth having measured rather than assumed.

**Cutting by our own footprints works.** Take each triangle, look at where its middle sits on the ground, and ask which building outline it stands on. Measured over both areas:

- **every triangle gets a building** (0 left over), and **654 of 654** and **150 of 150** buildings end up with a piece of roof — no building silently stays grey;
- cost: **87 ms** for Woonwijk, **19 ms** for Bedrijventerrein, once per area, on this machine;
- **73.6 %** of triangles are unambiguous — their middle sits plainly inside one outline;
- the other **26.4 %** are the walls and the roof edges, and there the two data sets disagree: the downloaded roof model and our footprint map are **about a metre apart** (Woonwijk average 1.07 m, Bedrijventerrein 2.16 m, worst case 8.8 m). Those triangles get the nearest building, which is a judgement, not a fact.

**What that means on screen** (estimate, not yet seen — nothing is built): every building gets the right colour on its roof; where two houses touch, the colour seam on the facade can sit a hand's width off, on the neighbour's side. From the 3D+ camera you look mostly at roofs, so the wrong strip is thin and mostly hidden. It cannot put a whole building in the wrong colour.

## Three routes

**A — colour it in the app, with the data we already ship.** Do the cut above once, when 3D+ mounts, then give every triangle its colour. Recolouring afterwards is rewriting one list of colours: no reload, no new download, one frame. Nothing outside this repo has to change. Cost **AT ~2–4 h**; **HT ~10 min** (look and say yes or no). The seam imprecision above is the price.

**B — write the building numbers down where they were lost, then colour.** No guessing anywhere, and — this is the part that makes it cheap — **the 3D file itself does not have to change**. The builder already writes the triangles building by building, back to back, so a building occupies one unbroken stretch of the file. All that is missing is a note of where each stretch starts and ends. That note fits in the small companion file that already travels with each 3D model: 654 lines of "building number, number of triangles", a few kilobytes. The app then knows exactly which triangles are which, with no matching work at start-up and no colour landing on the wrong side of a wall.

What it takes: a handful of lines added to the builder in the predecessor repository, one re-run per area (which re-asks the 3D service for each building — its own note says about 2 minutes per area, not verified today), and the two rebuilt files replacing the ones we ship. Cost **AT ~1–2 h** for that half, on top of the same colouring work the app needs either way, so **~2–4 h** all in — the same order as route A, without the imprecision. Risks, honestly: it depends on the national service still answering (not checked today), and it replaces two data files in this repository (2.2 MB and 0.5 MB).

**C — leave 3D+ as it is.** One colour, and you read a data layer in 2D or 3D. Cost nothing; the 3D+ view keeps being the one place where the layers do not work.

Routes A and B are not rivals and neither is throwaway: the interface half is identical in both, and only the way the app learns which triangle belongs to which building differs. If the 3D service turns out to be unreachable, A still works.

## Two things worth knowing

**The light is already out of the way.** The sun work built in the rule that a data colour must stay readable: switch a layer on and the light goes flat white and the shadows go to zero, on every surface including the 3D+ roofs. That is why this is now a small job — the hard part, "a wandering sun makes a data colour lie", was already decided and built.

**Colour is the only cue in 3D, and would be the only cue in 3D+.** In 2D each class carries three signals: colour, a hatch pattern, and outline thickness. In 3D only the colour survives, and 3D+ would inherit that. This card does not change it, in either direction. A hatch on the roofs is possible (a stripe pattern per class) and would be its own small job — say the word and it becomes one.

## Recommendation

**Route B — put back what our own build step dropped.** It costs about the same as route A, and it is exact: no metre of slack, no colour on the wrong side of a wall, and nothing for the app to work out while you wait for 3D+ to appear. Route A stays available as the fallback if the national service cannot be reached on the day.

## How it was measured

Four read-only probes over `C:\dev\lux2\frontend\public\data\woonwijk.roofs.glb` and `businesspark.roofs.glb` plus the matching `*.buildings.geojson`: file structure, cutting by geometry, cutting by footprint, and the distance between the two data sets. They wrote nothing and are not part of the app; they live in this session's scratch folder. Every number above comes from one of them, measured 27 Jul on commit `53e4074`. The account of where the building numbers are lost is read from the builder itself, `C:\dev\lux-refactor\data\layers\bag\build\build_area_roofs.py`; it was not re-run, so the 2-minutes-per-area figure is its own claim, not a measurement of today.
