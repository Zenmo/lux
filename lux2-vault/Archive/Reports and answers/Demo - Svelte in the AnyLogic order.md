# Demo - Svelte in the AnyLogic order

*Monday demo material. Written 26 Jul, evening. This is the "before and after" of one evening's work: the web app now puts its screens **where the original AnyLogic app puts them**, behind **the same clicks**, in **its colours**. It is deliberately not a pixel-perfect copy - see "the rules we worked to" below.*

**In one sentence:** the app was rearranged, not rebuilt; everything that worked still works, and the places where the original has something we do not now say so out loud on screen instead of quietly missing.

- Plan: [[Plan - Svelte UI in the AnyLogic order]] · reference file: [[Reference - AnyLogic screen atlas]]
- New screenshots (my own, of the running app): `C:\dev\lux2\lux2-vault\assets\anylogic-order\` - eight PNGs, 1680 x 1050, taken 26 Jul ~18:53 against the live backend. They are outside git on purpose (the vault's rule for images); they sit in your Obsidian folder.
- Originals (Auke's own capture of the AnyLogic app, 26 Jul): `C:\dev\lux2\screenshots-anylogic\`

**How the pictures were taken (so nobody has to trust me on it).** Backend `:merged:runCatalogServer` on port 8080, dev server on 5175, a real Chrome driven through its debug port: click, wait, photograph. The click paths are written out per zone below, so you can walk them yourself. **Zero errors in the browser console** on every one of the four runs.

---

## The rules we worked to (Auke's, 26 Jul)

1. Fonts and colours: adopt the original's as well as possible.
2. Layout: **rough position and rough click order**, never a pixel clone.
3. **The web version wins where it is nicer.** Panels that float over the map stay floating. The legend goes at the **top with an expand button** (like the layers button), not in a box under the map the way AnyLogic has it.
4. If copying the original would cost a lot of unnatural code: **don't** - write it in the gap list instead.
5. Colour is never the only carrier of meaning: always a shape or a word next to it.

And Auke's answer to the open question (option **B**): a screen the original has and we do not gets an **empty panel in the right place in the click chain**, carrying the visible line *"Nog niet gebouwd — hier komt [naam]"*. Nothing is silently missing.

---

## Zone 1 - the left column

| the original | the new state |
|---|---|
| `C:\dev\lux2\screenshots-anylogic\chrome_qj2sOwbncI.png` (opening screen) · `...\chrome_5XzbSMjL9p.png` (Warmte) · `...\chrome_99yncCPgz7.png` (Transport page 2) | `C:\dev\lux2\lux2-vault\assets\anylogic-order\01-hoofdscherm.png` |

**What was reordered, in one line:** the three blocks now run top to bottom exactly as the original does - **SCENARIO** as a vertical list of radio buttons (each with its own ⓘ), then **TYPES** as four square buttons with the "Pagina 1/2" pager directly underneath, then the **slider card tinted in the active type's own colour** with the group name (BEDRIJVEN) in the blocky display letter.

Worth knowing: the fourth type button (**E-hub**) opens the floating energy-hub panel - the same panel the button in the header opens. In the original E-hub is a card inside the left column; here it stays a floating panel, per rule 3.

**Click path to check it:** open the app · the left column is the whole story · click Warmte, Transport, E-hub · click the ⓘ next to any scenario.

## Zone 2 - the right column

| the original | the new state |
|---|---|
| `C:\dev\lux2\screenshots-anylogic\chrome_qj2sOwbncI.png` (tab bar + pills) · `...\chrome_p2nu40RPj7.png` (Totalen, two radio rows) · `...\chrome_jq5NvjJznv.png` (Netbelasting with the two ring gauges) | `...\assets\anylogic-order\03a-energie-totalen-alle-energiedragers.png` and `...\03c-week-weekend.png` |

**What was reordered, in one line:** the **radio buttons moved out of the charts and up into the control card**, where the original keeps them, and the three main tabs became the original's solid teal band with the chosen tab cut out of it as a white card.

Reading order now: tab band (Energie / Financieel / Duurzaamheid) → the notice about simulating a year → the control card (chart pills, then the radio rows belonging to the pill you picked) → the big blocky chart title → the sentence "Je bekijkt nu naar resultaten van: …" → the numbers → the chart.

Two things that were only a styling job and are now done: the netbelasting peaks are drawn as the original's **two ring gauges** ("Max. afname" / "Max levering", same numbers as before), and the download button moved next to the Totalen radios and is called **Export**, where the original has it.

Two new readings were built from data the app already had - no extra work for the calculation engine: the summer/winter week now stacks **Consumptie above Productie** the way the original does, and Totalen draws the original's **import/export bars per energy carrier**. Each bar carries a hatch pattern as well as a colour, and the legend prints the name, the MWh and the percentage next to every swatch (rule 5).

**Click path to check it:** Energie → Totalen → Alle energiedragers → Week / Weekend. The last step lands on an option-B panel: *"Nog niet gebouwd — hier komt de splitsing 'Week / Weekend'"*, in exactly the spot where the original shows the real split.

## Zone 3 - the map and the legend

| the original | the new state |
|---|---|
| `C:\dev\lux2\screenshots-anylogic\chrome_qj2sOwbncI.png` (legend box under the map) · `...\chrome_AC6HUITPBQ.png` (building selected) · pattern to copy: `...\firefox_cQWn5NsLAv.png` (your flex-lab map) | `...\assets\anylogic-order\02-legenda-uitgeklapt.png` |

**What was reordered, in one line:** the legend left the box under the map and became a **collapsed pill at the top-left over the map, with an expand button** - your flex-lab pattern, rule 3 - and the map gained the original's `+ / −` zoom button (bottom-right) and its grey prompt *"Selecteer een gebouw of trafostation"* (bottom-centre, disappears the moment you select something).

Every legend row carries a **shape** (square, dot, ring, line, dashed line) as well as a colour, plus its name and its count: read off the running app, 162 buildings, 11 connections without a building, 38 transformers.

**Click path to check it:** click the LEGENDA pill top-left of the map.

## Zone 4 - the bedrijvenportaal (company portal)

| the original | the new state |
|---|---|
| `C:\dev\lux2\screenshots-anylogic\chrome_Elv7YV692v.png` (the portal) · `...\chrome_uKhijmnJBX.png` (Financieel) · `...\chrome_UEpn2RBwXJ.png` (Totalen + "Bekijk heatmap") | `...\assets\anylogic-order\04b-bedrijvenportaal.png` (and `04a-aansluiting-geselecteerd.png` for the step before) |

**What was reordered, in one line:** the portal stopped being a panel in the right-hand column and became **a screen**, on the original's petrol-green background: capacity table top-left, company name and address in the middle, "Terug naar hoofdscherm" on the right, the slider rail on the left in the original's order (scenario → connection → **Warmte** → **Elektriciteit** → **Transport** with cars / vans / trucks and "Configureer rijtijden"), and **two result panels next to each other**.

The second panel is honest about itself: it is greyed out and says *"Nog niet gebouwd — hier komt het tweede resultatenpaneel (twee scenario's naast elkaar vergelijken)"*. The original really does compute two versions side by side; we compute one.

**Click path to check it:** click a building on the map that belongs to a company (in the demo dataset, e.g. *Malachiet 300, 3316LD Dordrecht*) → the switch "Aansluiting / Bedrijfsscherm" appears in the right column → click **Bedrijfsscherm**.

## Zone 5 - the energy hub

| the original | the new state |
|---|---|
| `C:\dev\lux2\screenshots-anylogic\chrome_wmmQptXJqX.png` (the teal ENERGY HUB card) · `...\chrome_O9iu5k57BT.png` (selection banner over the map) · `...\chrome_chQK4LaEcr.png` (the pink refusal) | `...\assets\anylogic-order\05a-ehub-idle.png` and `...\05b-ehub-selectie.png` |

**What was reordered, in one line:** the resting card took the original's pale teal, its title, its gear icon and its solid teal "Start een energiehub" button; and while you are picking buildings the panel becomes the original's **banner across the top of the map** with **START ENERGIEHUB** on the right - the map stays free to click.

The refusal ("select at least two buildings") keeps the original's pink and its word *Bevestig*, but appears next to the button that refused instead of as a dimmed pop-up over the whole screen - rule 4: a centred pop-up with a click-blocker is a lot of unnatural code for a message that can simply stand where you are looking.

**Click path to check it:** the **Energiehub** button in the header (or the E-hub type button in the left column) → "Start een energiehub" → the banner appears over the map → "Energiehub voltooien" with nothing selected shows the pink refusal.

## Zone 6 - the top strip

The strip above the map exists and holds its place, with two option-B labels in it: *"Nog niet gebouwd — hier komt het weer: buitentemperatuur, zonneinstraling en windsnelheid"* and *"Nog niet gebouwd — hier komt het logoblok van Zenmo en TU/e"*. Visible in every screenshot. The clock, the weather charts and the logo block are real gaps (below).

---

## UPDATE, 27 July 01:07 — the overnight run built 7 of these 14 panels and closed 4 of the 13 gaps

*The two lists below are the state of 26 July evening and are left as written. What changed the same night (plan: [[Plan - UI remainder after the transposition]], numbers: [[Log]]):*

**Panels now REAL** — 1 heatmap (`c0d0f3c`+`008d9ca`) · 4 Profielen resolutie Dag and 5-7 the three period splits (`73ab233`) · 8 and 12 the CAPEX window, both screens (`b219a11`) · 10 Elektriciteit page 2, which turned out not to be a placeholder at all — the catalog already served all four Regionaal-niveau controls (`334e228`) · 15 the save/load slot (`334e228`). Panels **16-17** were already gone with the top strip.

**Panels that STAY, each with a measurement instead of an excuse** — 2 Live simulatie and 3 Alle energiedragers (the engine serves no such series) · 9 Transport page 2 (`mob_companies2` is declared but empty; the five vehicle sliders behind it are held back because the source's fleet-replacement while-loops can run forever) · 11 the portal heatmap (`/scope` serves `netLoad.*` as 2.000 points **proved monotonically descending** — a sorted duration curve, so month and hour cannot be recovered; that panel now prints those numbers and points at the area heatmap that does exist) · 13 CO2 per connection · 14 two scenarios side by side.

**Gaps CLOSED** — gap 1 (heatmap, built) · gap 2 (CAPEX window, built) · gap 10 (the zoom glyphs, shipped as icon files in `dc5cc8d`) · gap 13 (**dark theme**: 30 measured dark twins, worst contrast found was 1,05:1, every text token now AA — `17d145a`). Gaps 3 and 12 were already closed by the taste pass. Gaps 4-9 and 11 are unchanged and are engine work, not screen work.

**And the words**: the "*all of these sentences are hardcoded Dutch for now*" line below is **no longer true** — PR #42 merged that night and the batch ran: 818 strings moved into the word list, one Dutch frontend string left on the English screen (`a2ab144`, note [[Translations — all NL-EN pairs (best guess)]]).

---

## All the "Nog niet gebouwd" panels, and where they sit

Fourteen places. Each one is an empty panel **at the exact point in the click chain** where the original has the real thing - never a missing button.

| # | where you find it | what belongs there |
|---|---|---|
| 1 | Energie → Netbelasting → **Heatmap** (and its Max waarde / Netcapaciteit / 5 kW huis choices) | the 12-months × 24-hours grid |
| 2 | Energie → Profielen → **Live simulatie** | the live clock view |
| 3 | Energie → Profielen → **Alle energiedragers** | the all-carriers profile |
| 4 | Energie → Profielen → Resolutie **Dag** | the day resolution |
| 5-7 | Energie → Totalen → **Zomer / Winter week**, **Dag / Nacht**, **Week / Weekend** | the three period splits |
| 8 | Financieel → CAPEX → the configure banner | the window with the 15 assets to tick |
| 9 | Left column, **Transport page 2/2** | Verhouding vrachtwagens / busjes |
| 10 | Left column, **Elektriciteit page 2 (COLLECTIEF)** | the Zonnepark / Windpark / Buurtbatterij buttons |
| 11 | Portal → Netbelasting → **Bekijk heatmap** | the same heatmap, per connection |
| 12 | Portal → Financieel → CAPEX configure | the same 15-asset window |
| 13 | Portal → **Duurzaamheid** (whole tab) | CO2 for one connection |
| 14 | Portal, **second result panel** | comparing two scenarios side by side |
| 15 | Energy hub dashboard, save/load slot | saving and loading scenarios |
| 16-17 | Top strip | the weather read-outs · the Zenmo + TU/e logo block |

Every ⓘ without a text behind it says the same thing rather than opening empty.

*All of these sentences are hardcoded Dutch for now.* The translation tables belong to the three open pull requests around the header (#42 / #50 / #53), so nobody touched them tonight. Roughly 120 new Dutch words are listed per zone in the working notes and go into one translation batch afterwards.

---

## The honest gap list - what we chose NOT to build

Rule 4: if copying the original costs a lot of unnatural code, write it down instead of building it.

1. **The netbelasting heatmap** (12 months × 24 hours, three ways of scaling). Nothing like it exists anywhere in the app; it is a real build, not a re-arrangement.
2. **The CAPEX/OPEX asset window** with its 15 tick-boxes. The choosing of assets works; the window does not exist.
3. **The weather in the top strip** - outside temperature, sunshine, wind speed. No data for it in our engine today.
4. **Two scenarios side by side in the portal.** The original computes two versions; ours computes one. This is engine work, not screen work.
5. **CO2 per connection.** Verified in the code: the engine serves the CO2 block for the whole area only, never for one connection.
6. **The radio rows inside the portal's result panels** (Hoogste afname / Laagste afname / carrier split). The data for one connection does not carry those readings; the pills are there, the radios are written down here.
7. **"Gedetailleerd bedrijf" vs "standaard bedrijf" on the map**, with counts, and the greyed "overige gebouwen". Our map data has no such classes - putting them in the legend would make the legend claim something the map does not draw. Needs a data change.
8. **"Ga naar het Bedrijfsportaal" as a button on the map itself.** The route works (via the switch in the right column); the button on the map side needs a wire through a file another pull request owns.
9. **The grey "simulate a year" banner is a notice, not a button.** The original's banner starts a run; our engine has no separate "run the year" action to call, so the banner explains rather than clicks.
10. **The zoom button's colour.** The original's +/− is dark teal with white glyphs; the map library draws its own dark glyphs that cannot be recoloured without shipping replacement icon files. Shape and position are the original's; the fill is white.
11. **The live simulation clock**, and **import/export per carrier per period** (needs a new field from the engine).
12. **Two legends coexist**: the new one on the map, and the older "Legenda" button in the header. They show different things (map classes vs the colour ramps per layer) and were deliberately not merged, because a branch that is still open rewrites exactly those rows.
13. **Dark theme.** The whole measured palette was applied to the **light** theme first, as the plan decided. In dark mode the app still works and stays readable, but it does not look like the original. That is a separate pass.

---

## The colours that were applied

Sampled from the pixels of your own screenshots (not guessed), 45 of them, and put into the light theme. Full table with the source file per colour: [[Reference - AnyLogic screen atlas]]. The ones you will recognise on screen:

| what | colour | where you see it |
|---|---|---|
| active type button, yellow | `#FCC200` | Elektriciteit button |
| the BEDRIJVEN card, pale yellow | `#FDF8D6` | slider card, left column |
| Warmte pink / its card | `#F279A9` / `#FFE4E1` | the Warmte type |
| Transport blue / its card | `#B1CDFB` / `#EBEEF8` | the Transport type |
| tab bar teal | `#008080` | Energie / Financieel / Duurzaamheid |
| chosen tab and chosen pill | `#FFFFFF` | the white card cut out of the band |
| Export button teal | `#007E84` | note: *not* the same teal as the tab bar |
| grey notice banner | `#EFEFEF` | "Klik hier om een jaar door te rekenen…" |
| the ⓘ pop-up, teal | `#A8DCD6` | "Extra Informatie" |
| the refusal, pink | `#F7D9CF` | energy hub, "minstens twee panden" |
| portal background, petrol | `#5FBCBF` | the whole company screen |
| energy hub card, pale teal | `#BAE5E1` | the resting ENERGY HUB card |

Almost every one of these is an exact standard web colour - which is what AnyLogic's default palette does. Worth knowing before anyone "corrects" them.

**One honest note on colour.** The original leans on colour alone in several places (the map's building classes, the heatmap, the cost pie, every chart legend). Everywhere we rebuilt, the colour is now backed by a shape or a word: the chosen tab is a white *card* and bolder type, not just a hue; radio buttons are an empty ring versus a filled ring; the bars in Totalen carry a hatch pattern; every legend row has its name and its number next to the swatch.

---

## What was measured

- `npm run build`: **green**, 167 files, 0 errors, 2 warnings (both pre-existing, from before tonight). 14.1 s wall, of which 2.5 s is the bundler.
- `tools/gate-commit.sh` on the finished commit `ca95ef9`: **GREEN in 9 s** - this compiles what was actually committed, in a separate folder, not what happened to be open on the desk.
- Six commits, files named one by one: five zones plus the integration.
- Eight screenshots of the running app; **0 console errors** in all four browser runs.
- Two things broke during integration and were repaired before committing: the tab band was being squashed to 13.7 pixels around 18-pixel labels (every tab name cut in half), and the map's layers button painted straight over the company portal. Both visible in the first screenshot run, both fixed and re-photographed.
