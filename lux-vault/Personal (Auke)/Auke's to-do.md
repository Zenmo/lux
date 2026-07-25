# Auke's to-do

*Personal planning — structures Auke's own work on this project with Claude. Not team process; anything team-relevant graduates to a GitHub issue. See [[About this vault]].*

## Now (marathon 25–26 July)

- [ ] **[[Auke's review checklist]]** — round 1 of 3: the 10 marathon decisions, each with context + recommendation. **This gates the whole marathon.** Also give the "team" section of [[Strategy - LUX v2]] a once-over — you know the humans, I only know the docs.
- [ ] Tell Erik and the team about `lux-vault\` (it's in the repo since 25 July; [[About this vault]] is written for them) — better they hear it from you than find it in a pull.
- [ ] **Monday**: parity sign-off conversation with Erik + Ate (the missing L9.2 signature; the marathon prepares the 4-deviation dossiers), plus the numbers-first weekend summary the plan produces.

## My assigned GitHub issues

- [ ] **[#14 — Creation of current new (AnyLogic) UI in JavaScript for LUX 2](https://github.com/Zenmo/lux2/issues/14)** (from Ate) — the big one: port the UI-remake (branches `main_UI-remake` of `zero_Interface-Loader` and `zero_results_UI`, demo branch `UI_remake` of `Demo_Bedrijventerrein`) to JS, matching look and functionality: chart selection menu, slider pages, GC filter/group select, energy-hub configurator, CompanyUI, clickable map (engine-provided GIS only), scenario buttons, LUX colors, large graph area. Ate asks in the comments whether Svelte stays — his own research says it fits.
- [ ] **[#12 — Run formatter over the Java code](https://github.com/Zenmo/lux2/issues/12)** (from Erik) — aggressive formatter over the AnyLogic-derived code, *not* Claude's code. Includes my own comment: **make Claude reinstate the original Zenmo comments it abridged.** Erik proposed a precise workflow: compile original AnyLogic agents → format → commit → re-apply Claude's necessary customizations → commit → 2-commit PR so the AI changes are exactly reviewable.
- [ ] **[#8 — Skeleton for API server and JavaScript client](https://github.com/Zenmo/lux2/issues/8)** (from Erik, no body) — presumably the clean successor of the vibe-coded `CatalogServer`; hangs together with #2.
- [ ] **[#2 — Design API](https://github.com/Zenmo/lux2/issues/2)** (with Erik) — API covering all use cases (pause/resume, GIS 2D+3D, scenarios, excel export, rapid run, hubs/groups, sliders on 3 levels, live streaming). Erik's comment: *his* task is to describe the implementation and hand it to me — so this one is **wait for Erik's description**, then react.

## Standing

- [ ] Keep answers flowing into [[Choices and questions]] — open: B (what is v2 for — sign off the strategy note when it lands), C (UI language), E (what carries over from lux-refactor — being answered by the docs study).

## Done

- [x] A answered (25 Jul): vault stays in the repo, team gets told, personal area clearly demarcated.
