# Plan - UI remainder after the transposition

## RESULT — executed overnight 26→27 July, **partially done** (7 of 8 wave-1 units built, wave 2 not written)

Auke answered **"Option A is go !!"** at 21:26 (card A-33). Ten code commits landed on `main` between 21:53 and 01:07, **44 frontend files, +8.304 / −2.295 lines**, every one gated (svelte-check 0 errors 0 warnings, `npm run build` green) before it was pushed. Referee run **30224646160** on `99f248b` — **GREEN, all 4 jobs** in 7 m 30 s (anchors bit-exact on both datasets, compile + fast tests, svelte-check, formatter fixed point). Full numbers: the top entry in [[Log]].

| unit | verdict | landed as |
|---|---|---|
| wave 0b — Auke's three corrections | **done** | `3019508` |
| R1 — period splits + Profielen resolutie Dag | **done** (4 of 5; Alle-energiedragers stays a written reason) | `73ab233` |
| R2 — CAPEX/OPEX asset window, both screens | **done** | `b219a11` |
| R3 — left column page 2 | **partly done, honestly**: Elektriciteit 2/2 turned out to be **real** (the catalog already served all four Regionaal controls); Transport 2/2 stays a placeholder because the engine serves nothing for it | `334e228` |
| R4 — netbelasting heatmap | **done for the area; NOT for the portal**, and that is a measurement: `/scope` serves `netLoad.*` as 2.000 points proved monotonically descending (a sorted duration curve — time order destroyed), so month/hour cannot be recovered per connection | `c0d0f3c` + `008d9ca` |
| R5 — scenario save/load slot | **done** (localStorage, said in words on screen) | `334e228` |
| R6 — dark theme pass | **done** — 30 measured dark twins, worst contrast was 1,05:1, every text token now AA | `17d145a` |
| R7 — small polish + the A-34 B sun demo | **done** | `dc5cc8d` |
| R8 — integrate + prove | **done** — 19 views clicked in both themes, 0 console errors | `7d44ff6` |
| wave 3 — the words (queued behind PR #42) | **done, ahead of schedule**: #42 merged the same night, so the batch ran — 818 strings moved, 1 Dutch frontend string left | `a2ab144` |
| **wave 2 — the engine-request note for Erik** | **done, 27 Jul ~02:00** — [[Engine requests — what the screens still need from the API]]. **Six** asks, not the five the plan expected: every claim re-verified against the code, which moved two gaps OFF the list (map building classes and the portal period radio are frontend work — `detailed`, `summerWeek` and `winterWeek` are already served) and added two the commit bodies had not separated (the per-carrier daily series; the full-year series per connection). Sharpest findings: CO2 per connection looks like one line (`co2Of` already takes the per-GC rapid-run data), and the non-electricity carriers do have a series — 365 daily points each, never serialised. Closing section ties A-05's fixed-internal-names proposal to its five exhibits plus the measured proof that a reworded Dutch scenario name fails **silently** on Woonwijk. | vault note, this commit |

**A-34 C — real cast shadows: RESULT, 27 Jul ~02:45. Working on a branch, deliberately not on `main`.** Branch **`sun/shadows-c`**, tip **`95ecb6d`**, two commits, both pushed; no PR. Buildings throw real shadows on the ground and the shadows swing with the year slider. Cost measured with the GPU inside the number: **0,2 ms a frame with shadows off, 0,3 ms on while you pan, 0,3–0,4 ms on a frame where the sun moves** — against 16,7 ms. Shadow coverage of the same view runs **44,5 % → 22,1 % → 39,5 %** from morning to noon to evening, which is the shadows lengthening and shortening. Shadow camera and resolution are derived from the loaded mesh (woonwijk **0,303 m per texel**, businesspark 0,457 m). Gates on the branch: svelte-check **179 / 0 / 0**, build **2,50 s**, `gate-commit.sh` **GREEN in 4 s on `95ecb6d`**. *Not finished*: a tall building shading its neighbour is not isolated by any measurement, the sun clock's words do not yet say "shadow" (the Dutch column is frozen and thawing it is Auke's call), and no human has yet looked at it on a screen — every image was read out of the WebGL buffer. Two real defects were found and fixed on the way (a squashed viewport on every sun-move frame, and a 64 MB shadow-map leak per area switch that killed a WebGL context). Full numbers: [[Log]], entry *Shadows (A-34 C) — branch status*.

Also not started, by design at the time: **the corner style** — the overnight reporter wrote "still waiting on Auke's letter", but that was stale: **Auke answered B in chat at ~23:55** (top-right square, rest rounded, the 5198 try-out). *Correction + continuation, 27 Jul ~01:15 (main session): the missing Erik note and the corner style are launching now, in parallel (vault vs code, disjoint); the shadows tail follows the corners.*

---

*Original plan below, unchanged. Status at the time: **waiting on Auke** (card **A-33** — one letter starts it, aimed at his "give it a go in ~half an hour", 26 Jul evening). Same machinery as this afternoon: **Fable coordinates, every working agent is Opus** — Fable's share is a few percent. Sources: the 17 option-B panels and 13 honest gaps in [[Demo - Svelte in the AnyLogic order]], the ~120-word translation backlog, and the dark theme.*

## Wave 0 — already running (Auke's taste pass, 26 Jul evening)

His seven corrections after first look, being fixed by one Opus agent right now: the six number cards hidden behind a plain toggle · the Balanssluiting card gone entirely · the grey "Je bekijkt nu…" subtitle lines gone · one **Lagen** control (top) · one **Legenda** control (top) · the "Anylogic-vrij" / "Live engine" badges gone · the whole top strip ("8760 uur doorgerekend" … logo block) gone. The strip's removal also closes gaps 16-17 and gap 3 (weather read-outs) as **won't-build**; the legend merge closes gap 12.

## Wave 0b — Auke's second taste pass (received ~22:00, queued behind the two running agents)

Three corrections from his next look, execution already granted, launching the moment the buttons-agent and the layers-agent land (same files):

1. **E-hub follows the original**: the e-hub content moves out of the floating panel into the context-card slot **under the E-hub type button** in the left column — exactly where the original puts it (atlas rows "ehub" / "start ehub"). The floating panel goes.
2. **The "Selecteer een gebouw of trafostation" pill** at the bottom of the map disappears entirely.
3. **"Bronnen" instead of PDOK + ⓘ**: the map's source line and its ⓘ toggle become one small **"bronnen"** control — folded by default, click to unfold to PDOK (and later other sources).

## Wave 1 — buildable now (the go of card A-33 starts this)

One Workflow, ~9 Opus agents, estimated **AT ~2–3 h wall-clock**. Every unit that depends on data opens with a **measured data check**; if the engine does not serve what the screen needs, the unit ends as a one-line engine request instead of a screen with invented numbers (house rule).

| unit | what | note |
|---|---|---|
| R1 | **Period splits + profiles**: Zomer/Winter week, Dag/Nacht, Week/Weekend under Totalen; Alle-energiedragers profile; Dag resolution (panels 3–7) | data check first: the 8760-hour series must be sliceable client-side |
| R2 | **CAPEX/OPEX window** with the 15 asset tick-boxes, used from both places (panels 8 + 12) | the choosing already works; only the window is missing |
| R3 | **Left column page 2**: Transport verhouding vrachtwagens/busjes; COLLECTIEF (Zonnepark / Windpark / Buurtbatterij) (panels 9 + 10) | data check: do these sliders exist in the catalog? |
| R4 | **Netbelasting heatmap** 12 months × 24 hours, three scalings, area + per connection (panels 1 + 11) | the one real build; ECharts has a native heatmap; data check first |
| R5 | **Energy-hub save/load slot** (panel 15) | client-side (localStorage) unless the engine already offers it |
| R6 | **Dark theme pass** (gap 13): the 45 measured colours get their dark counterparts | mechanical token work |
| R7 | **Small polish**: zoom glyphs in the original's dark teal (gap 10, ships two icon files); Live-simulatie panel text honest about what it can show (gap 11 UI side) | |
| R8 | **Integrate + prove**: build, svelte-check 0/0, screenshots, referee run, demo note updated | same closing shape as this afternoon |

Not in wave 1, deliberately: the portal button on the map (gap 8 — the file belongs to an open pull request) and everything in wave 2.

## Wave 2 — engine work, not screen work (goes to Monday, not to agents)

Five gaps need the engine to serve something it does not serve today: **two scenarios side by side** (gap 4 / panel 14) · **CO2 per connection** (gap 5 / panel 13) · **per-connection radio rows** (gap 6) · **live clock + import/export per carrier per period** (gap 11) · **map building classes** gedetailleerd/standaard (gap 7). Building screens for these now would mean invented numbers. Plan: one Opus agent writes them up as a short engine-request note for Monday's debrief (they sit exactly in Erik's API territory, issue [#2](https://github.com/Zenmo/lux2/issues/2)).

## Wave 3 — the words (queued, blocked by Auke's own check)

The ~120 new hardcoded Dutch strings from the transposition + the ~345 older ones (card A-19 D) become **one** translation batch — mechanical Opus work — but the translation tables belong to the open pull requests [#42](https://github.com/Zenmo/lux2/pull/42) / [#50](https://github.com/Zenmo/lux2/pull/50) / [#53](https://github.com/Zenmo/lux2/pull/53). Wave 3 starts the day #42 (Auke's English check, card A-16) merges. Nothing to decide tonight.

## The overnight run (Auke's ask ~22:00: "everything we can build is built this night")

How the night is executed once the letter lands, modelled on [[Run plan — wave 2, unattended overnight]]:

- **Order**: current two agents land + referee green → **wave 0b** (one agent, the three corrections) → **wave 1** as one Workflow (~9 Opus agents; data-checks fan out in parallel, builds are partitioned so no two agents share a file, one integrator owns every shared mount point such as ResultsPanel; **the A-34 sun demo (B) is one of the units**) → the wave-2 note for Erik → closing referee run → **the corner style** (A-35 answered B in chat, 26 Jul night: all corners rounded except a truly square top-right, the 5198 try-out — lands via branch merge or method-reapply, small) → **the C-tail** (A-34 upgraded 26 Jul night: real cast shadows, signed off, strictly last — starts only when everything else is green; ~15–25 h, so it spills past the night: green parts land, the remainder parks on its own branch, never on main).
- **Gates per unit, none skippable**: the data check first (no engine data = the unit ends as an engine request, never an invented number) · svelte-check **0 errors 0 warnings** (CI baseline 0) · `npm run build` green · live click-through on 5175 with 0 console errors · commit per unit, files by name.
- **Unattended rules**: a unit that cannot get green is parked with a note, never force-fixed at 3 AM; the tree is never left dirty; notes-only commits carry `[skip ci]`, code commits do not; the referee (`gh workflow run ci.yml --ref main`) runs after the last code push; the dev server and engine are reused, never restarted.
- **Morning report**: numbers-first entry in [[Log]], the demo note updated per built panel, [[Delivered]] rows, the boards refreshed, and one plain-language summary at the top of [[Marathon progress board - the 25-26 July run]].
- **Fable/Opus split**: Fable only steers and reads results; every building agent is Opus.

## The question for Auke (card A-33)

**What runs tonight?**

- **A** — everything: wave 0b + all of wave 1 + the wave-2 note for Erik (**recommended**; ~4–6 h machine time through the night, nothing waits on you before morning)
- **B** — only wave 0b (your three corrections) — the rest waits
- **C** — nothing tonight

**Reply "go" = A. Reply nothing = only wave 0b runs** (those three were asked directly and are already granted); nothing else starts. Wave 3 (the words) needs no letter — it waits for [PR #42](https://github.com/Zenmo/lux2/pull/42) either way.
