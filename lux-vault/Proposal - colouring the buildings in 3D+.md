# Proposal — colouring the buildings in 3D+

*A proposal, not work done. Nothing in the app changed; the choice is card **A-44** on [[Auke's board]].*

## What is true now

Turn on a data layer (the **Lagen** menu) and the buildings take a colour per building — in **2D** and in **3D**. In **3D+** they stay one flat teal, whatever layer is on.

That is not an oversight in the switching; it is the data. In 2D and 3D the map draws our own building outlines, and each outline carries the building's number, so the map can be told "building 03621… is class 3, paint it orange". The 3D+ roofs are a different thing entirely: one downloaded 3D file per area, and **inside that file all the buildings are welded into a single anonymous lump of triangles** — no names, no numbers, no separation. Measured on both files:

| area | buildings | triangles | what the file contains |
| --- | --- | --- | --- |
| Woonwijk | 654 | 49 005 | 1 shape, 1 part, corner positions only |
| Bedrijventerrein | 150 | 11 978 | 1 shape, 1 part, corner positions only |

So the roofs get **one** colour, handed over once when you switch to 3D+, and there is no way to say "this triangle belongs to that building" — the file does not know.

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

**B — put the building number in the 3D file first, then colour.** The clean version: the file itself says which triangle belongs to which building, so there is no guessing at all, and the app code ends up identical to route A. The catch is that the program that builds those 3D files **is not in this repository** — only its output is — so it has to be found or rewritten, the download from the national 3D building service repeated, and a shared data file replaced. Cost **unknown until the builder is found** (unverified), and it touches data the team shares.

**C — leave 3D+ as it is.** One colour, and you read a data layer in 2D or 3D. Cost nothing; the 3D+ view keeps being the one place where the layers do not work.

Routes A and B are not rivals: A can be swapped for B later without touching the interface, because both end with the same thing — a colour per triangle.

## Two things worth knowing

**The light is already out of the way.** The sun work built in the rule that a data colour must stay readable: switch a layer on and the light goes flat white and the shadows go to zero, on every surface including the 3D+ roofs. That is why this is now a small job — the hard part, "a wandering sun makes a data colour lie", was already decided and built.

**Colour is the only cue in 3D, and would be the only cue in 3D+.** In 2D each class carries three signals: colour, a hatch pattern, and outline thickness. In 3D only the colour survives, and 3D+ would inherit that. This card does not change it, in either direction. A hatch on the roofs is possible (a stripe pattern per class) and would be its own small job — say the word and it becomes one.

## Recommendation

**Route A.** It is contained in the front end, needs no new data and no download, and every building ends up in its right colour; the honest defect is a thin, mostly-hidden seam at party walls. If the data pipeline is opened for another reason anyway, replace it with route B then, at no cost to the interface.

## How it was measured

Four read-only probes over `C:\dev\lux2\frontend\public\data\woonwijk.roofs.glb` and `businesspark.roofs.glb` plus the matching `*.buildings.geojson`: file structure, cutting by geometry, cutting by footprint, and the distance between the two data sets. They wrote nothing and are not part of the app; they live in this session's scratch folder. Every number above comes from one of them, measured 27 Jul on commit `53e4074`.
