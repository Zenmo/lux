# Reference - AnyLogic screen atlas

*The single reference file the Svelte-in-AnyLogic-order swarm draws from. Built 26 Jul (Phase 0 of [[Plan - Svelte UI in the AnyLogic order]]). Source: 88 committed screenshots in `C:\dev\lux2\screenshots-anylogic\` (Auke's own capture of the original AnyLogic app, 26 Jul 15:16-16:48) plus his click list [[Screen prints Anylogic applicatie voor namaken in Svelte omgeving]].*

**What this file is.** One row per screenshot: which click produced it, what it shows, which of the six zones it belongs to, which Svelte component is its counterpart today, and whether that counterpart is missing (a gap). Then the **measured** palette (sampled from the PNG pixels, not guessed), then the gap list, then the non-AnyLogic reference captures.

**How the order was established (and what was off).**

- The 64 `chrome_*.png` are the app captures. Their file mtimes run 16:08:16 -> 16:47:45 and that order **is** the capture order: the last file, `ShareX_wpXNQwi6Wt.png`, is a ShareX contact sheet of exactly those 64 files in reverse, and reading it backwards reproduces the mtime order file-for-file.
- Auke's click list has **65 app entries + 1 composite**; there are **64 app files + 1 composite**. Ten filename anchors were checked against the mtime order:
  - `chrome_UEpn2RBwXJ` (entry 24) = capture 24 — **fits**
  - `chrome_uKhijmnJBX` (entry 31) = capture 31 — **fits**
  - `chrome_zu9gxlAwkp` (39) = 38 · `chrome_p2nu40RPj7` (48) = 47 · `chrome_jq5NvjJznv` (50) = 49 · `chrome_RV8FOxj9kL` (55) = 54 · `chrome_T5NZ95YIuS` (58) = 57 · `chrome_62VaJpwBKx` (63) = 62 — **all six sit exactly one place earlier**, consistently
  - `ShareX_wpXNQwi6Wt` (66) = last file — **fits**
  - `chrome_qj2sOwbncI` — Auke wrote it next to entry 6 ("klik waterstof of custom"), but the picture shows the **opening screen with Huidige situatie** (Paused, 08:15 hr 04 Jan, 3 days of data) = entry 1. Entry 6 (Waterstof selected, electrolyser series in the chart) is `chrome_gSLgWo6wNE`. **This one anchor is misplaced in the click list**; the realignment below follows the pictures and the other nine anchors.
- Two consequences, both verified by opening the pictures:
  1. **Entry 2 ("klik i huidige situatie") was captured out of order**, as capture **11** (`chrome_nJ9BPgvLTa`: the teal "Extra Informatie" popover, taken while E-hub was the active type). That is why entries 3-11 each sit one place earlier and the count is back in step from entry 12 on.
  2. **One capture is missing in the portal-Duurzaamheid stretch**: entries 32-38 have six files. Capture 36 (`chrome_4gYB2QDa60`) shows the CO2 panel **with the energiedrager dropdown open and Diesel & Benzine highlighted**, i.e. it serves entry 36 *and* entry 37; the plain Duurzaamheid landing state before the dropdown was opened has no file of its own. From entry 39 on the offset is a steady -1.
- **Verified vs inferred.** 26 of the 64 app captures were opened and read (all ten anchors, the whole opening chain 1-16, the whole portal-Financieel/Duurzaamheid stretch 32-37, and the three heatmap states). The other 38 rows are placed by the arithmetic above and described from Auke's click words plus the contact-sheet thumbnail; those rows carry **(inferred)** and their "visible" text must not be quoted as measured.

## Zones

Z1 left column of the main screen · Z2 right column of the main screen · Z3 map overlay · Z4 bedrijvenportaal · Z5 E-hub · Z6 top strip (clock/weather). Definitions in section 5 of the plan.

## The screenshots, in click order

`#` = entry in Auke's click list · `cap` = position in capture order · **V** = picture opened and read, **(inferred)** = placed by arithmetic, not opened.

| # | cap | file (full path) | clicked (Auke's words) | visible | zone | Svelte counterpart | gap? |
|---|-----|------------------|------------------------|---------|------|--------------------|------|
| 1 | 1 | `C:\dev\lux2\screenshots-anylogic\chrome_qj2sOwbncI.png` | open beginscherm met huidige situatie | **V** Full app: SCENARIO radios + TYPES buttons + yellow BEDRIJVEN card, map, LEGENDA box under the map, right rail Energie/Profielen with Consumptie + Productie | Z1+Z2+Z3+Z6 | `App.svelte` layout, ControlPanel, MapView, ResultsPanel | no |
| 2 | 11 | `C:\dev\lux2\screenshots-anylogic\chrome_nJ9BPgvLTa.png` | klik i huidige situatie (alle andere i'tjes kan je vast zelf vinden) | **V** Teal "Extra Informatie" popover next to the scenario radio, close X top-right (captured out of order, 11th) | Z1 | `InfoPopover.svelte` | no |
| 3 | 2 | `C:\dev\lux2\screenshots-anylogic\chrome_T9twJNl3Yg.png` | klik toekomstplannen | **V** Toekomstplannen selected; right rail replaced by the grey CTA banner "Klik hier om een jaar door te rekenen en meer resultaten te bekijken"; tab bar greyed | Z1+Z2 | ControlPanel (scenario), ResultsPanel busy/empty state | partial (CTA banner) |
| 4 | 3 | `C:\dev\lux2\screenshots-anylogic\chrome_9AzJeeH98p.png` | klik simuleer jaar | **V** Same, banner replaced by "Jaar wordt gesimuleerd" + spinner; controls greyed | Z2 | `Skeleton.svelte` + `busy` prop | partial |
| 5 | 4 | `C:\dev\lux2\screenshots-anylogic\chrome_faNnLEum0V.png` | klik buurtbatterij | **V** Buurtbatterij scenario; charts gain Opladen/Ontladen batterijen series; one map building turns dark green | Z1+Z2 | ControlPanel, ResultsPanel | no |
| 6 | 5 | `C:\dev\lux2\screenshots-anylogic\chrome_gSLgWo6wNE.png` | klik waterstof of custom | **V** Waterstof scenario; extra series "Elektr. behoefte elektrolysers"; a light-blue block appears on the map | Z1+Z2 | ControlPanel, ResultsPanel | no |
| 7 | 6 | `C:\dev\lux2\screenshots-anylogic\chrome_BSqTJprJKl.png` | klik beginscherm en elektriciteit pagina 2 | **V** Pagina 2/2 of Elektriciteit: yellow COLLECTIEF card (Zon op land 11.8 ha, Wind op land 9.2 MW, Buurtbatterij capaciteit, Curtailment) + "Lokaal niveau" add-buttons Zonnepark / Windpark / Buurtbatterij | Z1 | ControlPanel (`gr_pageIndicator` pager is ported) | no |
| 8 | 7 | `C:\dev\lux2\screenshots-anylogic\chrome_5XzbSMjL9p.png` | warmte | **V** Warmte type active (pink); pale-pink BEDRIJVEN card: Besparing warmte, HR ketel aardgas 99%, hybride/elektrische warmtepomp, warmtenet, Custom systeem | Z1 | ControlPanel | no |
| 9 | 8 | `C:\dev\lux2\screenshots-anylogic\chrome_O3VnQiOMv0.png` | transport | **V** Transport active (light blue); lavender card: Algemeen (Besparing transport, Slim laden) + Verhouding Auto's (Elektrisch 6% / Fossiele brandstof 94%) | Z1 | ControlPanel | no |
| 10 | 9 | `C:\dev\lux2\screenshots-anylogic\chrome_99yncCPgz7.png` | transport pagina 2 | **V** Pagina 2/2: Verhouding VrachtWagens and Verhouding Busjes (Elektrisch / Waterstof / Fossiele brandstof) | Z1 | ControlPanel | no |
| 11 | 10 | `C:\dev\lux2\screenshots-anylogic\chrome_wmmQptXJqX.png` | ehub | **V** E-hub type active; teal ENERGY HUB card: "Start een energiehub", "Scenario laden", Capaciteitsdeling + "Voeg non-firm ATO toe" | Z5 | `EHubPanel.svelte`, `CapacitySharingModal.svelte` | no |
| 12 | 12 | `C:\dev\lux2\screenshots-anylogic\chrome_O9iu5k57BT.png` | start ehub | **V** EHUB SELECTIE takes over the map: header "Selecteer minimaal twee panden", START ENERGIEHUB + Annuleren, and a teal filter block under the map (Actieve filters / Filteropties / Handmatige selectie / Verwijder alle filters) | Z5+Z3 | EHubPanel + `FilterPanel.svelte` | no |
| 13 | 13 | `C:\dev\lux2\screenshots-anylogic\chrome_chQK4LaEcr.png` | klik start energiehub op ehub selectie (na starten ehub) | **V** Pink modal "Selecteer minimaal twee panden/bedrijven om een energiehub verkenning te starten" + Bevestig; everything behind it dimmed | Z5 | EHubPanel validation path | uncertain |
| 14 | 14 | `C:\dev\lux2\screenshots-anylogic\chrome_rmfkl4MNb9.png` | klik op het leidingen icoontje (cirkel met drie circels er in rechtboven) | **V** Same screen with the pipe/cable network drawn over the map (magenta + teal lines) | Z3 | MapView `showNet` / `feeders`, MapOverlayStrip toggle | no |
| 15 | 15 | `C:\dev\lux2\screenshots-anylogic\chrome_AC6HUITPBQ.png` | selecteer gebouw (op hoofdscherm) | **V** One building yellow; the strip beside the legend reads "Demo bedrijf E, Heliotroopring 300, 3316KG Dordrecht" with a "Ga naar het Bedrijfsportaal" button; right rail scoped to that company | Z3+Z2 | MapView selection, `GcPicker.svelte`, ScopePanel | no |
| 16 | 16 | `C:\dev\lux2\screenshots-anylogic\chrome_Elv7YV692v.png` | ga naar bedrijvenportaal (na selecteren gebouw) | **V** The portal: petrol page, left rail (scenario radios, Geselecteerde Aansluiting, WARMTE/ELEKTRICITEIT/TRANSPORT slider stacks + Configureer rijtijden), top Aansluitings-capaciteit table (750/250/250 kW, Status Bekend), company header card, clock, "Terug naar hoofdscherm", and **two result panels side by side**, each with its own Energie/Financieel/Duurzaamheid tab set | Z4 | `CompanyPanel.svelte` | partial (side-by-side compare) |
| 17 | 17 | `C:\dev\lux2\screenshots-anylogic\chrome_qRmRDNTYcW.png` | Toekomstplannen | (inferred) portal with the Toekomstplannen scenario picked | Z4 | CompanyPanel | no |
| 18 | 18 | `C:\dev\lux2\screenshots-anylogic\chrome_YV156onuPt.png` | Simuleer jaar | (inferred) portal, simulate-year triggered | Z4 | CompanyPanel (`company.simulateYear`) | no |
| 19 | 19 | `C:\dev\lux2\screenshots-anylogic\chrome_hRCHKQ8tsK.png` | Jaar gesimuleerd | (inferred) portal after the year ran, results filled | Z4 | CompanyPanel | no |
| 20 | 20 | `C:\dev\lux2\screenshots-anylogic\chrome_eCk52gdV1f.png` | financieel | (inferred) portal, Financieel tab of the left result panel | Z4 | CompanyPanel | no |
| 21 | 21 | `C:\dev\lux2\screenshots-anylogic\chrome_4AL7LyQy5M.png` | energie - hoogste afname | (inferred) portal, Energie / Profielen, radio Hoogste afname | Z4+Z2 | CompanyPanel + ResultsPanel week-slices | no |
| 22 | 22 | `C:\dev\lux2\screenshots-anylogic\chrome_7wimviRGYE.png` | laagste afname | (inferred) same with Laagste afname | Z4+Z2 | idem | no |
| 23 | 23 | `C:\dev\lux2\screenshots-anylogic\chrome_ND1cW1tz0r.png` | jaar overzicht | (inferred) same with Jaar Overzicht | Z4+Z2 | idem | no |
| 24 | 24 | `C:\dev\lux2\screenshots-anylogic\chrome_UEpn2RBwXJ.png` | alle energiedragers | **V (anchor)** Portal, Energie/Totalen, Jaar Overzicht + Alle energiedragers: Consumptie as a stacked area with Gas (tan) and Diesel & Benzine (grey), Productie all yellow, and a "Bekijk heatmap" button bottom-right | Z4+Z2 | CompanyPanel + ResultsPanel | heatmap: yes |
| 25 | 25 | `C:\dev\lux2\screenshots-anylogic\chrome_c6D5HCLmIl.png` | totalen | (inferred) portal, Totalen sub-pill | Z4+Z2 | ResultsPanel totals | no |
| 26 | 26 | `C:\dev\lux2\screenshots-anylogic\chrome_CzLGfE0BKo.png` | totalen - warmte | (inferred) Totalen with the Warmte carrier radio | Z4+Z2 | idem | no |
| 27 | 27 | `C:\dev\lux2\screenshots-anylogic\chrome_Ir5Dlcf5nx.png` | totalen - alle energiedragers | (inferred) Totalen, all carriers | Z4+Z2 | idem | no |
| 28 | 28 | `C:\dev\lux2\screenshots-anylogic\chrome_hu724PFrlt.png` | zomer / winter week | (inferred) Totalen split into summer/winter week | Z4+Z2 | ResultsPanel week modes | no |
| 29 | 29 | `C:\dev\lux2\screenshots-anylogic\chrome_DuXDTgA4g3.png` | dag / nacht | (inferred) Totalen split day/night | Z4+Z2 | idem | no |
| 30 | 30 | `C:\dev\lux2\screenshots-anylogic\chrome_dVBijvYqDj.png` | week / weekend | (inferred) Totalen split week/weekend | Z4+Z2 | idem | no |
| 31 | 31 | `C:\dev\lux2\screenshots-anylogic\chrome_uKhijmnJBX.png` | financieel again | **V (anchor)** Portal Financieel / Energie kosten: Geselecteerde energiedrager = Elektriciteit, Import/Export/Netto per year, and a monthly bar chart (green import, yellow export, black net line) | Z4 | CompanyPanel cost block | no |
| 32 | 32 | `C:\dev\lux2\screenshots-anylogic\chrome_kRbd9VTLY4.png` | aansluiting | **V** NETAANSLUITINGSKOSTEN: fysiek / vast contract / transport / maandelijkse piek + total, and a stacked monthly bar chart (purple, red, orange, green) | Z4 | CompanyPanel, `KpiCard` | no |
| 33 | 33 | `C:\dev\lux2\screenshots-anylogic\chrome_qRjOJvekvp.png` | capex | **V** CAPEX & OPEX: configure button, "Geselecteerde asset: Totaal", 20.0 jaar, CAPEX/OPEX total and per year | Z4 | CompanyPanel + `charts.ts` CAPEX/OPEX | no |
| 34 | 34 | `C:\dev\lux2\screenshots-anylogic\chrome_GbaQkUBXQh.png` | capex berekeningen configureren | **V** Modal "Welke assets moeten meegenomen worden in de totaal berekening?" - 15 checkboxes in two columns (Batterij, Zonnepanelen, Warmtepompen, PT-panelen, Windturbine, Waterstof electrolyser/tank/fuelcell / Diesel- en gasgenerator, Gasbranders, Elektrische auto's/busjes/trucks, Waterstof trucks) | Z4 | asset selection exists in code, **the modal does not** | yes |
| 35 | 35 | `C:\dev\lux2\screenshots-anylogic\chrome_c5nBTZwRFH.png` | totaal | **V** TOTALE KOSTEN: energie + netaansluiting + CAPEX&OPEX -> total, plus a "Totaal verdeling" pie with percentages in the legend | Z4 | CompanyPanel totals | no |
| 36 | 36 | `C:\dev\lux2\screenshots-anylogic\chrome_4gYB2QDa60.png` | duurzaamheid | **V** Duurzaamheid tab, CO2 UITSTOOT, energiedrager dropdown **open** (Elektriciteit / Gas / Diesel & Benzine / Totaal), 514.45 TON vs previous 511.83, monthly CO2 bars (light green) | Z4 | ResultsPanel ChartCO2 | no |
| 37 | 36 | *(same file as row 36 - no separate capture)* | diesel en benzine | **V** Diesel & Benzine is the highlighted item in that open dropdown | Z4 | idem | no |
| 38 | 37 | `C:\dev\lux2\screenshots-anylogic\chrome_4WupFgWGA4.png` | configureer rijden (links) | **V** The rijtijden configurator opens bottom-left: "Wanneer zijn je Auto's onderweg?", weekly km, "Verschil per dag", a 7 x 24 hour grid with yellow blocks, Voltooi / reset values / Annuleren | Z4 | CompanyPanel G5-B5 rijtijden configurator | no |
| 39 | 38 | `C:\dev\lux2\screenshots-anylogic\chrome_zu9gxlAwkp.png` | **nu de rechterkant van het hoofdscherm** | **V (anchor)** Back on the main screen (Custom scenario, E-hub type, building still selected, pipes still drawn); right rail Energie / Profielen | Z2 | ResultsPanel | no |
| 40 | 39 | `C:\dev\lux2\screenshots-anylogic\chrome_zpAJVqsPzc.png` | energie - hoogste afname | (inferred) main screen, Profielen, Hoogste afname | Z2 | ResultsPanel | no |
| 41 | 40 | `C:\dev\lux2\screenshots-anylogic\chrome_1aG67cFJPv.png` | laagste afname | (inferred) idem, Laagste afname | Z2 | ResultsPanel | no |
| 42 | 41 | `C:\dev\lux2\screenshots-anylogic\chrome_AVKttScUn8.png` | jaaroverzicht | (inferred) idem, Jaar Overzicht | Z2 | ResultsPanel | no |
| 43 | 42 | `C:\dev\lux2\screenshots-anylogic\chrome_bZ3uqNJ6LR.png` | jaaroverzicht - alle energiedragers | (inferred) Jaar Overzicht + Alle energiedragers | Z2 | ResultsPanel | no |
| 44 | 43 | `C:\dev\lux2\screenshots-anylogic\chrome_JpklevlVCq.png` | energie - totalen | (inferred) Totalen sub-pill on the main screen | Z2 | ResultsPanel | no |
| 45 | 44 | `C:\dev\lux2\screenshots-anylogic\chrome_b9ntwup8N8.png` | warmte | (inferred) Totalen, Warmte carrier | Z2 | ResultsPanel | no |
| 46 | 45 | `C:\dev\lux2\screenshots-anylogic\chrome_TicG0bQnFG.png` | alle energiedragers | (inferred) Totalen, all carriers | Z2 | ResultsPanel | no |
| 47 | 46 | `C:\dev\lux2\screenshots-anylogic\chrome_v86L7csRas.png` | Zomer / Winter week | (inferred) Totalen, summer/winter week split | Z2 | ResultsPanel | no |
| 48 | 47 | `C:\dev\lux2\screenshots-anylogic\chrome_p2nu40RPj7.png` | Dag / Nacht | **V (anchor)** TOTALEN with two radio rows (Elektriciteit / Warmte / Alle energiedragers · Jaar overzicht / Zomer-Winter week / Dag-Nacht / Week-Weekend); Import 35.1 GWh and Export 24.2 GWh as horizontal stacked bars for Dag, again for Nacht, legend with MWh and % per carrier | Z2 | ResultsPanel totals | no |
| 49 | 48 | `C:\dev\lux2\screenshots-anylogic\chrome_TTpQ91SSZ2.png` | Week / Weekend | (inferred) same, week/weekend split | Z2 | ResultsPanel | no |
| 50 | 49 | `C:\dev\lux2\screenshots-anylogic\chrome_jq5NvjJznv.png` | Energie netbelasting | **V (anchor)** Netbelasting sub-pill, radios Jaar overzicht / Per seizoen / Heatmap; Belastingduurkromme (teal curve, two dark-red capacity lines) + ring gauges "Max. afname 3.89 MW" (orange) and "Max levering 16.2 MW" (green) | Z2 | ResultsPanel netbelasting (`charts.ts` ChartNetbelasting) | partial (ring gauges) |
| 51 | 50 | `C:\dev\lux2\screenshots-anylogic\chrome_sen0PmCfSK.png` | Per seizoen | (inferred) Netbelasting per season | Z2 | ResultsPanel NET_MODES `seizoen` | no |
| 52 | 51 | `C:\dev\lux2\screenshots-anylogic\chrome_7bw5vvwDC5.png` | Heatmap | **V** Netbelasting / Heatmap: a 12 month x 24 hour grid in green shades, with three pills above it - Max waarde (active) / Netcapaciteit / 5 kW huis | Z2 | **none** | yes |
| 53 | 52 | `C:\dev\lux2\screenshots-anylogic\chrome_qmJXWmlNVE.png` | Heatmap - netcapaciteit | (inferred) same grid normalised to grid capacity (thumbnail: blue cells) | Z2 | **none** | yes |
| 54 | 53 | `C:\dev\lux2\screenshots-anylogic\chrome_VgpVcDE14k.png` | Heatmap - 5 kW huis | **V** Same grid normalised to "5 kW huis"; every cell dark navy | Z2 | **none** | yes |
| 55 | 54 | `C:\dev\lux2\screenshots-anylogic\chrome_RV8FOxj9kL.png` | Energiestromen | **V (anchor)** ENERGIESTROMEN Sankey: eigen opwek (yellow-green), import stroom (red), import gas (dark yellow), import brandstof (grey) -> verbruik and export stroom | Z2 | ResultsPanel `sankey` (`charts.ts` sankeyOption) | no |
| 56 | 55 | `C:\dev\lux2\screenshots-anylogic\chrome_KRxIl0nhyG.png` | Financieel (capex) | (inferred) main screen Financieel tab, CAPEX pill | Z2 | ResultsPanel CAPEX/OPEX | no |
| 57 | 56 | `C:\dev\lux2\screenshots-anylogic\chrome_pHMS3mxx3B.png` | Aansluiting (na aanklikken 1 aansluiting) | (inferred) Aansluiting pill scoped to one connection | Z2 | ResultsPanel | no |
| 58 | 57 | `C:\dev\lux2\screenshots-anylogic\chrome_T5NZ95YIuS.png` | Financieel - Capex - Klik hier om de CAPEX en OPEX berekening te configureren | **V (anchor)** The same 15-checkbox asset modal, this time over the main screen's CAPEX & OPEX panel | Z2 | modal missing (see row 34) | yes |
| 59 | 58 | `C:\dev\lux2\screenshots-anylogic\chrome_oVwsp1mCHu.png` | Financieel - aansluiting - zonder aanklikken 1 aansluiting | (inferred) Aansluiting for the whole area (nothing selected) | Z2 | ResultsPanel | no |
| 60 | 59 | `C:\dev\lux2\screenshots-anylogic\chrome_tI0saxGpcU.png` | Energie kosten | (inferred) Energie kosten pill on the main screen | Z2 | ResultsPanel | no |
| 61 | 60 | `C:\dev\lux2\screenshots-anylogic\chrome_06F8eN4RtT.png` | Energie kosten - diesel en benzine | (inferred) same with the Diesel & Benzine carrier | Z2 | ResultsPanel | no |
| 62 | 61 | `C:\dev\lux2\screenshots-anylogic\chrome_RRAII6WLLR.png` | Totaal (zonder aansluiting te selecteren) | (inferred) Totaal pill, area-wide | Z2 | ResultsPanel | no |
| 63 | 62 | `C:\dev\lux2\screenshots-anylogic\chrome_62VaJpwBKx.png` | Totaal (na selecteren aansluiting) | **V (anchor)** TOTALE KOSTEN scoped to one connection ("Je bekijkt nu naar resultaten van: addressuid.0505010000099409", legend strip shows Heliotroopring 880) + pie 97/3/1 % | Z2+Z3 | ResultsPanel + selection scope | no |
| 64 | 63 | `C:\dev\lux2\screenshots-anylogic\chrome_yiqyNAm2du.png` | Duurzaamheid | (inferred) main screen Duurzaamheid tab, CO2 uitstoot | Z2 | ResultsPanel ChartCO2 | no |
| 65 | 64 | `C:\dev\lux2\screenshots-anylogic\chrome_tT5AX5khrw.png` | Duurzaamheid - diesel en benzine | (inferred) CO2 for Diesel & Benzine | Z2 | ResultsPanel ChartCO2 | no |
| 66 | - | `C:\dev\lux2\screenshots-anylogic\ShareX_wpXNQwi6Wt.png` | Alle plaatjes in omgekeerde volgorde | **V** ShareX contact sheet: all 64 chrome files as thumbnails, newest first. Used here as the independent check on the capture order | - | - | no |

### The AnyLogic IDE captures (not app screens)

| cap time | file (full path) | visible | use |
|---|---|---|---|
| 15:16:35 | `C:\dev\lux2\screenshots-anylogic\AnyLogic_WxB05ujWuL.png` | **V** AnyLogic Personal Learning Edition 8.9.9 IDE: Projects tree (results_UI, Zero_engine, Zero_Loader, Zero_Interface all `[cloud]`, plus Raw_Material_Availability), Properties for `results_UI` (model time units: hours), Log with 2 errors "Some agents are not in space" | Documents the capture session (card A-27), not a UI to rebuild |
| 15:19:16 | `C:\dev\lux2\screenshots-anylogic\AnyLogic_t89UGkG98F.png` | **V** Same window three minutes later, visually identical | idem |

## Measured palette

Sampled from the PNG pixels with System.Drawing (modal colour of a 7x7 box; the two scan scripts are in the session scratchpad). These replace the eyeball values in section 4 of the plan. Nearly every value is an exact X11/CSS named colour, which is what AnyLogic's default palette does - worth knowing before "correcting" anything.

| name | hex | sampled from |
|---|---|---|
| page background (main screen) | `#FFFFFF` | chrome_T9twJNl3Yg, left rail |
| card / panel white | `#FFFFFF` | chrome_T9twJNl3Yg legend card; chrome_UEpn2RBwXJ portal panel |
| accent yellow - active TYPE button | `#FCC200` | chrome_T9twJNl3Yg, Elektriciteit button fill (84 % of the button) |
| accent yellow pale - BEDRIJVEN card | `#FDF8D6` | chrome_T9twJNl3Yg, card background |
| warmte pink - active button | `#F279A9` | chrome_5XzbSMjL9p (87 %) |
| warmte card pale pink | `#FFE4E1` | chrome_5XzbSMjL9p (= mistyrose) |
| transport blue - active button | `#B1CDFB` | chrome_O3VnQiOMv0 (85 %) |
| transport card pale lavender | `#EBEEF8` | chrome_O3VnQiOMv0 |
| ehub card pale teal | `#BAE5E1` | chrome_wmmQptXJqX |
| ehub / primary button teal | `#008080` | chrome_wmmQptXJqX, "Start een energiehub" |
| E-hub TYPE button when active | `#A2B6B6` | chrome_wmmQptXJqX (89 %) - grey-teal, **uncertain**: may be a disabled state, not the accent |
| tab bar teal (Energie/Financieel/Duurzaamheid) | `#008080` | chrome_qj2sOwbncI (75-100 %) |
| active tab fill | `#FFFFFF` | chrome_qj2sOwbncI (80 %) |
| sub-pill teal (inactive) | `#008080` | chrome_qj2sOwbncI, "Totalen" |
| sub-pill active fill | `#FFFFFF` | chrome_qj2sOwbncI, "Profielen" |
| Export / Bekijk-heatmap button teal | `#007E84` | chrome_qj2sOwbncI Export (78 %) - note: **not** the same teal as the tab bar |
| CTA banner grey ("Klik hier om een jaar...") | `#EFEFEF` | chrome_T9twJNl3Yg (90 % of the banner) |
| info popover teal | `#A8DCD6` | chrome_nJ9BPgvLTa |
| warning dialog pink | `#F7D9CF` | chrome_chQK4LaEcr |
| portal page background (petrol) | `#5FBCBF` | chrome_UEpn2RBwXJ, gap between the panels |
| map: gedetailleerd bedrijf (navy) | `#000080` | chrome_T9twJNl3Yg - legend dot **and** building fill both exactly navy |
| map: standaard bedrijf (teal) | `#008080` | chrome_T9twJNl3Yg - legend dot and building fill |
| map: selectie (yellow) | `#FFFF00` | chrome_T9twJNl3Yg legend dot |
| map: overige gebouwen (grey) | `#DCDCDC` | chrome_T9twJNl3Yg legend dot (gainsboro) |
| map: marker triangle green | `#008000` | chrome_T9twJNl3Yg |
| map: water | `#00FFFF` | chrome_T9twJNl3Yg lake |
| chart: Elektr. behoefte basis | `#ADD8E6` | legend dot, both main screen and portal (lightblue) |
| chart: Opladen EVs | `#7F7FE6` | chrome_T9twJNl3Yg legend dot (area fill renders `#A5A5ED`) |
| chart: Opwek zonne-energie | `#FFD700` | legend dot (gold) |
| chart: Opwek wind | `#87CEFA` | chrome_T9twJNl3Yg legend dot (lightskyblue) |
| chart: Opladen batterijen | `#D8BFD8` | chrome_faNnLEum0V legend dot (thistle) |
| chart: Ontladen batterijen | `#9ACD32` | chrome_faNnLEum0V legend dot (yellowgreen) |
| chart: Elektr. behoefte elektrolysers | `#1E90FF` | chrome_gSLgWo6wNE legend dot (dodgerblue) |
| chart: Gas | `#D4BA9D` dot / `#E1CFBA` fill | chrome_UEpn2RBwXJ |
| chart: Diesel & Benzine | `#848484` dot / `#A9A9A9` fill | chrome_UEpn2RBwXJ |
| totals bar: Elektriciteit / Gas / Diesel | `#FFFF00` / `#C0C0C0` / `#404040` | chrome_p2nu40RPj7 import bar |
| netaansluitingskosten bars | `#800080` fysiek · `#FF0000` vast contract · `#FFA500` transport · `#008000` piek | chrome_kRbd9VTLY4 legend |
| kosten pie | `#FF1493` netaansluiting · `#FF8C00` CAPEX&OPEX · `#3CB371` energiekosten | chrome_c5nBTZwRFH legend |
| CO2 monthly bars | `#90EE90` | chrome_4gYB2QDa60 (lightgreen) |
| netbelasting curve / capacity lines | `#008080` / `#A52A2A` | chrome_jq5NvjJznv legend dots |
| ring gauge Max. afname / Max levering | `#F4A460` / `#32CD32` | chrome_jq5NvjJznv (sandybrown / limegreen) |
| heatmap green scale (light -> dark) | `#5BFF5B` -> `#00D32B` | chrome_7bw5vvwDC5 |
| heatmap navy (5 kW huis normalisation) | `#00007F` | chrome_VgpVcDE14k |
| sankey: opwek / import stroom / import gas / import brandstof | `#9ACD32` / `#FF0000` / `#C89600` / `#808080` | chrome_RV8FOxj9kL |
| rijtijden grid filled hour | `#FCC200` | chrome_4WupFgWGA4 |

**Colourblind note (standing rule).** The original leans on colour alone in several places: the three map building classes, the heatmap, the cost pie, and every chart legend. Everything the swarm rebuilds keeps the label next to the dot (the original does put a text label next to each legend dot - copy that) and adds a shape or pattern where the original had only a hue: heatmap cells get a value or a hatch, the pie gets its percentages on the slices, the two ring gauges get their labels (they already do: "Max. afname" / "Max levering").

## Gap list - originals with no real Svelte counterpart

These are the option-B candidates: an empty tab or panel **in the right place in the click chain**, with the visible Dutch label `Nog niet gebouwd — hier komt [naam]` (hardcoded for now; add to the i18n batch later).

1. **Netbelasting -> Heatmap**, three states (Max waarde / Netcapaciteit / 5 kW huis) - a 12 month x 24 hour grid. `grep -i heatmap frontend/src` returns **nothing**: there is no heatmap anywhere in the app. *Confirmed gap.* Sits as a third radio next to Jaar overzicht / Per seizoen, and is also reachable from the portal's "Bekijk heatmap" button (row 24). Label: `Nog niet gebouwd — hier komt de heatmap`.
2. **CAPEX & OPEX configuratie-modal** - the "Welke assets moeten meegenomen worden in de totaal berekening?" dialog with 15 checkboxes (rows 34 and 58). The asset *selection* is ported (`charts.ts` f_setChartCAPEXAndOPEXValues, "Totaal" fallback), the **modal** is not. *Confirmed gap* (no match for "Welke assets"). Place it behind the same "Klik hier om ... te configureren" button.
3. **Z6 top strip** - clock + date, buitentemperatuur and zonneinstraling mini-charts, windsnelheid. `grep` for temperatuur / zonneinstraling / windsnelheid / clock finds **nothing**. *Confirmed gap.* Careful: the top strip lives in `App.svelte` next to the header, and **the header itself is off limits** (PR #42 owns it).
4. **Portal side-by-side compare** - the original portal shows **two** full result panels next to each other, each with its own Energie/Financieel/Duurzaamheid tab set (row 16). The app has one `CompanyPanel` and a scenario baseline for KPI deltas, not two panels. *Gap, moderately confident* (no `compare` / `sideBySide` construct found).
5. **Ring gauges "Max. afname" / "Max levering"** on the netbelasting panel (row 50). The duurkromme itself is ported; the two circular gauges are not. *Gap, unverified* - if a KpiCard already carries these numbers, this is a styling job, not a build.
6. **The grey "Simuleer jaar" CTA banner and the "Jaar wordt gesimuleerd" state** (rows 3-4). The app has `busy` + `Skeleton`; the original replaces the whole right rail with one clickable banner. *Partial, unverified* - Z2's agent decides whether this is worth copying (ground rule 4: if it costs a lot of non-native code, write it down instead of building it).
7. **Ehub validation modal** "Selecteer minimaal twee panden/bedrijven" (row 13). *Unverified* whether EHubPanel already refuses with a message.

Not gaps, checked in code so nobody rebuilds them: the Sankey (`charts.ts` sankeyOption, `results.ts` chart id `sankey`, label "Energie stromen"), the belastingduurkromme with jaar/seizoen/dag-nacht/week modes, the CO2 chart with its carrier dropdown, the `Pagina i/n` pager in `ControlPanel.svelte`, the rijtijden configurator in `CompanyPanel.svelte` (G5-B5), the aansluitcapaciteit table (`gr_TableConnectionCapacity`), "Terug naar hoofdscherm", the ehub filter panel, and the ⓘ popovers (`InfoPopover.svelte`).

## The firefox captures - not the AnyLogic app

21 files, all `firefox_*`, none of them part of the click list and none of them AnyLogic. Two clusters:

**A. flex-lab, 5-7 Jul (19 files).** Auke's other app, served at `localhost:8099`. Three of them are the pattern ground rule 3 points at:

| file (full path) | what it is |
|---|---|
| `C:\dev\lux2\screenshots-anylogic\firefox_USnS7e2wpg.png` | **V** flex-lab home: "energie-agenten van onderop -> gecertificeerde emulators -> SPACEs -> BLOCKs". Card layout, "De piramide" (BLOCK / Transformator / SPACE / AGENTEN), KPI tiles, ⓘ on every heading |
| `C:\dev\lux2\screenshots-anylogic\firefox_ypckYaV3Ws.png` | **V** flex-lab "Wijk voor wijk nabouwen - de databronnen": dark-blue hero, six stat tiles, status pills with a word in them (`binnen`, `in kaart`, `onderweg`, `pilot`, `aanvraag`) - label-carries-meaning, not colour |
| `C:\dev\lux2\screenshots-anylogic\firefox_cQWn5NsLAv.png` | **V** flex-lab "NL netdata - geïntegreerde kaart" (MapLibre): **this is the legend pattern Auke wants** - a `☰ lagen` button top-right over the map, a side panel with an ONDERGROND segmented control (donker/licht/PDOK/luchtfoto), a list of entries that each carry a colour dot **plus** a name **plus** 3D / 3D+ / ⓘ buttons, and a LAGEN section of toggles with ⓘ. Z3's agent should copy this shape, not AnyLogic's box under the map |
| `C:\dev\lux2\screenshots-anylogic\firefox_t9EzQWHK0T.png`, `...\firefox_kz7DZBDz0e.png` | **V** 3D building renders (extruded BAG buildings, pink on near-black) - the flex-lab 3D-buurten viewer |
| `firefox_xC1ev6jheQ.png`, `firefox_NvR1ECd9V4.png`, `firefox_SZ4L08Ufw9.jpg`, `firefox_ZGWcpQW3cA.png`, `firefox_suUrvN803b.png`, `firefox_F5XPY8J1Rb.jpg`, `firefox_xqG8jcnJHm.jpg`, `firefox_4rdL8gxMX4.jpg`, `firefox_sUsTqmtqTn.jpg`, `firefox_EN5pgrAxlx.jpg`, `firefox_oDSdtYawDI.jpg`, `firefox_s8SI8iLNGK.png`, `firefox_KmmFo7tigH.png`, `firefox_vOu8HDd3YY.png` (all in `C:\dev\lux2\screenshots-anylogic\`) | Same session, 11:17-14:21 on 5 Jul and 07:34 on 7 Jul. **Classified by cluster, not opened individually** - same tool, same window, same size bands as the five above. Treat as flex-lab reference material, verify before quoting any of them |

**B. GitHub issue #14, 26 Jul 15:19 (2 files).** `C:\dev\lux2\screenshots-anylogic\firefox_2ERj5ebyoh.png` and `...\firefox_ybYvrqbkjV.png` - **V** both show `github.com/Zenmo/lux2/issues/14`, "Creation of current new (anylogic) UI in java script for LUX 2", with the AnyLogic main screen pasted in the body and Ate's requirement list under it: chart selection menu instead of a long scroll list, main-interface sliders with a selection menu + pages, filter/group select on GridConnections shown in resultsUI, energy-hub configurator scoped to a group of GCs. **That issue is the written brief for this whole exercise** - worth reading before rebuilding a zone.

## Caveats

- The 38 rows marked (inferred) were not opened. Their zone and counterpart columns follow from the click words and the neighbours; nobody should quote their "visible" text as measured.
- Row 37 shares a file with row 36: the plain Duurzaamheid landing state was never captured.
- The `chrome_qj2sOwbncI` anchor in the click list is misplaced (it is entry 1, not entry 6). The click-list note itself was left untouched.
- Gap items 4-7 are marked unverified: they were checked by grep, not by reading the components end to end. The zone agent confirms in code before writing a "Nog niet gebouwd" panel.
- Palette values are single-screenshot samples of a light-theme AnyLogic window. The dark theme has no measured equivalent (plan section 4: light first).
