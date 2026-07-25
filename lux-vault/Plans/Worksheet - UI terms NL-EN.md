# Worksheet - UI terms NL-EN

*The editing sheet for every user-visible text in the lux2 interface: type over a cell, and a Claude session carries it into production. The note itself changes nothing — deliberately.*

**Generated from** `frontend/src/lib/i18n/labels.ts` on branch `a16/bilingual`, commit `53a4278` ([PR #42](https://github.com/Zenmo/lux2/pull/42)) — **238 rows**. It is regenerated with a fresh stamp after every ingest; if the stamp above is old, ask a session to refresh the sheet before editing.

**The table at the bottom is machine-generated** by `tools/i18n/generate-i18n-docs.mjs` (everything above the table is prose it never touches). Type over its cells freely — that is what the sheet is for — but the rows, their order and their section headers come from the code table, and the next regeneration restores them. Since A-19-B the loop is checked by machine, not by care: see *How a change becomes production* below.

## How to use it

1. **Type over any cell you want changed.** No marking needed — the ingest step diffs your sheet against the stamped original, so only cells you touched move. (English edits land directly; Dutch edits are guarded — see the freeze rule below.)
2. Anything that is not a plain cell edit (a consistency wish — "use *offtake* everywhere", a doubt, a question) goes under **Notes to the ingest session** at the bottom.
3. Tell a session: **"ingest the term sheet"**.

## How a change becomes production

The master is the code table `frontend/src/lib/i18n/labels.ts` — this sheet is its editing surface, and `frontend/src/lib/i18n/TRANSLATIONS.md` is its in-repo mirror for the team. An Obsidian edit reaches the running app only through this workflow, performed by a session on "ingest the term sheet":

1. **Read the sheet and check every edit**: `node tools/i18n/import-worksheet.mjs` — a dry run that lists which English cells you changed and refuses the whole import if any row fails a check (placeholders, `␣` edge spaces, line breaks, ellipsis, double spaces, invisible non-breaking spaces, edited Dutch). All-or-nothing on purpose: a half-applied sheet is worse than none.
2. **Apply** it with the same command plus `--write`.
3. **Build and look**: `npm run check` + `npm run build` green, then the switched UI inspected on the affected screens.
4. **Regenerate** the mirrors: `node tools/i18n/generate-i18n-docs.mjs` rewrites `TRANSLATIONS.md` and the table below from the code table, so the three copies cannot drift. Give the stamp above a fresh commit by hand.
5. **Commit** as its own unit (numbers first: *n* rows changed, checks green).

Nothing here is on trust any more: CI regenerates the mirrors on every push and goes red on the smallest drift, checks the Dutch column against a list of fingerprints (`tools/i18n/nl-freeze.json`), and checks that every text the code asks for exists and every row in the table is actually used somewhere.

**The freeze rule — Dutch edits are never applied silently.** In sections marked *remake*, the Dutch is verbatim AnyLogic source text; changing it would silently break the parity claim. A Dutch edit there becomes a question-card on [[Auke's board]], not a change — and now it is the importer that refuses it, not a session's memory. Dutch in sections marked *lux2* (wording this frontend invented) may be changed, but it takes a deliberate second step (`node tools/i18n/freeze-nl.mjs --write`) in its own commit.

## Reading the table

- **`␣`** marks a leading or trailing SPACE the string really has — those rows are glued to a value at runtime (`Pagina ␣` + `3/7`), so the space must survive any edit.
- `{n}`, `{id}`, `{start}` … are placeholders the code fills in; they must stay present in both columns.
- Units (kW, kWh, MWh, kWp), engine function names (`f_setMapOverlay`) and endpoints (`/results`) stay untranslated on purpose.
- **12 rows have English = Dutch on purpose** (already-English words, acronyms, punctuation) — the list with reasons is in [PR #42](https://github.com/Zenmo/lux2/pull/42).

## Which button is this row?

Three instruments, weakest to strongest:

- **The key names the screen and the widget**: `ehub.nfato.cancel` is the Cancel button on the energy-hub capacity-sharing modal; `results.chart.balans` is the Balans chart button in the results header. The **section headers** group the rows per screen, in the order you meet them in the app.
- **The same text on two widgets is two rows, never one**: *Nog niet beschikbaar* appears three times (`filter.panel.blockedHeader`, `company.blockedHeading`, `ehub.blocked.header`) — so you can give the filter panel a different English than the company screen, and editing one never touches the others.
- **Proposed, not built: a key-display mode** — a third position on the header's language switch that renders every key on the live UI instead of its text, so you can point at a button and read its row. Whether to build it is part of the approach decision in [[Research - UI text management (NL-EN)]].

## Notes to the ingest session

*(free text — anything that is not a plain cell edit)*

—

---
| # | Key | Nederlands | English |
| --: | --- | --- | --- |
| | **Results header (remake: gr_resultsUIHeader)** | | |
| 1 | `results.header.viewing` | Je bekijkt nu naar resultaten van:␣ | You are now viewing results for:␣ |
| 2 | `results.scope.area` | het volledige gebied | the whole area |
| 3 | `results.scope.genericConnection` | een generieke aansluiting | a generic grid connection |
| 4 | `results.scope.gridNodePrefix` | transformatorstation :␣ | substation :␣ |
| 5 | `results.header.modeGroup` | Resultaten: welke soort | Results: which kind |
| 6 | `results.header.chartGroup` | Resultaten: welke grafiek | Results: which chart |
| 7 | `results.header.recomputing` | herrekenen… | recomputing… |
| | **Mode buttons (remake: map_resultsUIModeToName)** | | |
| 8 | `results.mode.energy` | Energie | Energy |
| 9 | `results.mode.economic` | Financieel | Financial |
| 10 | `results.mode.sustainability` | Duurzaamheid | Sustainability |
| | **Chart-slot buttons (remake: map_chartTypeToName)** | | |
| 11 | `results.chart.profielen` | Profielen | Profiles |
| 12 | `results.chart.aansluitingen` | Totalen | Totals |
| 13 | `results.chart.netbelasting` | Netbelasting | Grid load |
| 14 | `results.chart.sankey` | Energie stromen | Energy flows |
| 15 | `results.chart.batteries` | Opslag | Storage |
| 16 | `results.chart.gto` | GTO | GTO |
| 17 | `results.chart.gespreksleidraad` | Leidraad | Guide |
| 18 | `results.chart.energyCosts` | Energie kosten | Energy costs |
| 19 | `results.chart.connectionCosts` | Aansluiting | Connection |
| 20 | `results.chart.capexOpex` | CAPEX | CAPEX |
| 21 | `results.chart.totalCosts` | Totaal | Total |
| 22 | `results.chart.co2` | CO2 Uitstoot | CO2 emissions |
| 23 | `results.chart.balans` | Balans | Balance |
| 24 | `results.chart.apparaten` | Apparaten | Devices |
| 25 | `results.chart.gelijktijdigheid` | Gelijktijdigheid | Coincidence |
| 26 | `results.chart.kpiSummary` | Kengetallen | Key figures |
| | **KPI strip (remake: the redesigned KPISummary tiles; wording kept from lux2)** | | |
| 27 | `results.kpi.production` | Productie | Production |
| 28 | `results.kpi.consumption` | Verbruik | Consumption |
| 29 | `results.kpi.import` | Import | Import |
| 30 | `results.kpi.export` | Export | Export |
| 31 | `results.kpi.selfConsumption` | Zelfconsumptie | Self-consumption |
| 32 | `results.kpi.selfSufficiency` | Zelfvoorziening | Self-sufficiency |
| 33 | `results.kpi.selfSufficiencyContext` | over alle energiedragers | across all energy carriers |
| 34 | `results.kpi.balanceClosure` | Balanssluiting | Balance closure |
| 35 | `results.kpi.balanceClosureContext` | import + productie − (export + verbruik + Δopslag) | import + production − (export + consumption + Δstorage) |
| | **Slider pages (remake: gr_pageIndicator / f_updatePageIndicator)** | | |
| 36 | `controls.page.prefix` | Pagina␣ | Page␣ |
| 37 | `controls.page.previous` | Vorige pagina | Previous page |
| 38 | `controls.page.next` | Volgende pagina | Next page |
| | **Empty / blocked states** | | |
| 39 | `results.chart.sourcePrefix` | Bron:␣ | Source:␣ |
| 40 | `results.chart.noEngineData` | nog geen engine-data | no engine data yet |
| | **Map overlays (remake: gr_mapOverlayButtons / map_mapOverlayTypeToName, OL_MapOverlayTypes)** | | |
| 41 | `map.overlay.toggle` | Lagen | Layers |
| 42 | `map.overlay.group` | Kaartlagen | Map layers |
| 43 | `map.overlay.legendTitle` | LEGENDA | LEGEND |
| 44 | `map.overlay.default` | Standaard | Default |
| 45 | `map.overlay.default.note` | Alle panden in de LUX-accentkleur; geen waarde-codering. | All buildings in the LUX accent colour; no value coding. |
| 46 | `map.overlay.electricityConsumption` | Elektr. consumptie | Electr. consumption |
| 47 | `map.overlay.electricityConsumption.note` | Jaarverbruik per pand uit de doorrekening (som van zijn aansluitingen). | Annual consumption per building from the model run (the sum of its grid connections). |
| 48 | `map.overlay.pvProduction` | PV opwek | PV generation |
| 49 | `map.overlay.pvProduction.note` | Jaaropwek per pand. De API serveert geen opgesteld vermogen (kWp), dus de kWp-drempel van het origineel is omgerekend met 0,9 MWh per kWp per jaar. | Annual generation per building. The API does not serve installed capacity (kWp), so the original kWp threshold is converted using 0.9 MWh per kWp per year. |
| 50 | `map.overlay.gridNeighbours` | Netburen | Grid neighbours |
| 51 | `map.overlay.gridNeighbours.note` | Eén kleur + één nummer per netlus (ouderketen tot het MS-station). | One colour + one number per grid loop (parent chain up to the MV substation). |
| 52 | `map.overlay.congestion` | Congestie | Congestion |
| 53 | `map.overlay.congestion.note` | Belastingsgraad van de trafo achter het pand: piek gedeeld door capaciteit. | Load factor of the transformer behind the building: peak divided by capacity. |
| 54 | `map.overlay.energyLabel` | Energielabel | Energy label |
| 55 | `map.overlay.energyLabel.note` | De engine kent het label (p_energyLabel A–G), maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt. | The engine knows the label (p_energyLabel A–G), but /results does not serve it. Disabled until the backend sends it along. |
| 56 | `map.overlay.parkingType` | Parkeertype | Parking type |
| 57 | `map.overlay.parkingType.note` | De loader kent eigen oprit per woning, maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt. | The loader knows whether a home has its own driveway, but /results does not serve it. Disabled until the backend sends it along. |
| 58 | `map.overlay.custom` | OVERSCHRIJF DIT VELD | OVERWRITE THIS FIELD |
| 59 | `map.overlay.custom.note` | Lege haak voor projectspecifieke kleuring; dit project vult hem niet in. | An empty hook for project-specific colouring; this project does not fill it in. |
| 60 | `map.overlay.needsYearRun` | Dit overzicht wordt pas beschikbaar na het uitvoeren van een jaarsimulatie. In plaats daarvan is de standaard kaart geselecteerd. | This overview only becomes available after running a year simulation. The default map has been selected instead. |
| 61 | `map.overlay.unknown` | onbekend / geen waarde | unknown / no value |
| 62 | `map.overlay.loopPrefix` | Lus␣ | Loop␣ |
| 63 | `map.overlay.rankHint` | Nummer op het pand = klasse uit deze legenda (niet alleen kleur). | The number on the building = the class from this legend (not colour alone). |
| 64 | `map.overlay.congestion.direction` | Type belasting: | Load type: |
| 65 | `map.overlay.congestion.afname` | Afname | Offtake |
| 66 | `map.overlay.congestion.teruglevering` | Teruglevering | Feed-in |
| 67 | `map.overlay.congestion.beide` | Beide | Both |
| | **Multi-GC building click (remake: f_selectBuilding / gr_multipleBuildingInfo, spec §8)** | | |
| 68 | `map.building.multiTitle` | Pand met {n} adressen: {id} | Building with {n} addresses: {id} |
| 69 | `map.building.pickerHint` | Kies een adres, of bekijk het pandtotaal. | Pick an address, or view the building total. |
| 70 | `map.building.accumulated` | Alle adressen samen | All addresses together |
| 71 | `map.building.accumulatedStatus` | Je kijkt naar de som van alle {n} addressen in dit pand | You are looking at the sum of all {n} addresses in this building |
| 72 | `map.building.next` | Volgend adres | Next address |
| 73 | `map.building.previous` | Vorig adres | Previous address |
| 74 | `map.building.viewingConnection` | Je kijkt naar: de aansluiting van {address} | You are looking at: the grid connection of {address} |
| 75 | `map.building.viewingNth` | Je kijkt naar het {k}e adres in het geselecteerde pand | You are looking at address no. {k} in the selected building |
| 76 | `map.building.unknownAddress` | Onbekend adres | Unknown address |
| 77 | `map.building.notInEngine` | geen engine-aansluiting | no engine connection |
| 78 | `map.building.close` | Sluiten | Close |
| 79 | `map.selection.clear` | Selectie wissen | Clear selection |
| | **Building-total (coop) scope in the results panel** | | |
| 80 | `results.scope.buildingPrefix` | pand :␣ | building :␣ |
| 81 | `scope.coop.title` | Pand (alle aansluitingen) | Building (all grid connections) |
| 82 | `scope.coop.members` | {n} aansluitingen samengeteld door de engine | {n} grid connections aggregated by the engine |
| 83 | `scope.coop.peakNote` | De piek is de collectieve piek van de engine, niet de som van de losse pieken. | The peak is the collective peak of the engine, not the sum of the individual peaks. |
| | **GC filter / group select (remake: gr_filterInterface, spec §6; OL_FilterOptionsGC)** | | |
| 84 | `filter.panel.title` | MAAK EEN SELECTIE VAN GEBOUWEN | SELECT A SET OF BUILDINGS |
| 85 | `filter.panel.optionsHeader` | Filteropties | Filter options |
| 86 | `filter.panel.activeHeader` | Active filters | Active filters |
| 87 | `filter.panel.noneActive` | Geen Actieve Filters. | No active filters. |
| 88 | `filter.panel.placeholder` | - | - |
| 89 | `filter.panel.open` | Filters | Filters |
| 90 | `filter.panel.close` | Filterpaneel sluiten | Close filter panel |
| 91 | `filter.panel.matchCount` | {n} aansluitingen in de selectie | {n} grid connections in the selection |
| 92 | `filter.panel.census` | {n} aansluitingen | {n} grid connections |
| 93 | `filter.panel.blockedHeader` | Nog niet beschikbaar | Not available yet |
| 94 | `filter.panel.extraHeader` | Op gemeten waarden (lux2) | By measured values (lux2) |
| 95 | `filter.button.clearAll` | Verwijder alle filters | Remove all filters |
| 96 | `filter.button.manual` | Handmatige selectie | Manual selection |
| 97 | `filter.button.manualDone` | Selectie voltooien | Finish selection |
| 98 | `filter.button.clearManual` | Wis handmatige selectie | Clear manual selection |
| 99 | `filter.title.mode` | FILTERMODUS | FILTER MODE |
| 100 | `filter.overlay.blockExplanation` | In filtermodus kun je geen scenario instelling aanpassen | In filter mode you cannot change a scenario setting |
| 101 | `filter.prompt.loop` | Selecteer een lus | Select a loop |
| 102 | `filter.prompt.neighbourhood` | Selecteer een buurt | Select a neighbourhood |
| 103 | `filter.prompt.manual` | (De)Selecteer gebouwen | (De)select buildings |
| 104 | `filter.error.noResults` | Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd. | The selected filter returns no results. The filter has been deactivated. |
| 105 | `filter.status.loopOne` | Geselecteerde lus: {id} | Selected loop: {id} |
| 106 | `filter.status.loopMany` | Meerdere lussen geselecteerd. | Several loops selected. |
| 107 | `filter.status.loopNone` | Geen lus geselecteerd. | No loop selected. |
| 108 | `filter.status.nbhOne` | Geselecteerde buurt: {id} | Selected neighbourhood: {id} |
| 109 | `filter.status.nbhMany` | Meerdere buurten geselecteerd. | Several neighbourhoods selected. |
| 110 | `filter.status.nbhNone` | Geen buurt geselecteerd. | No neighbourhood selected. |
| 111 | `filter.status.manualCount` | {sel} handmatig toegevoegd · {des} afgevinkt | {sel} added by hand · {des} unticked |
| | **Filter option names (remake: map_filterOptionUINames, verbatim)** | | |
| 112 | `filter.option.houses` | Woonhuizen | Houses |
| 113 | `filter.option.houses.note` | Het GC-type uit de engine (GCHouse) — sinds G3-U6 staat het in /results, dus dit is de test van het origineel zelf, geen benadering. | The GC type from the engine (GCHouse) — since G3-U6 it is in /results, so this is the test of the original itself, not an approximation. |
| 114 | `filter.option.companies` | Bedrijfspanden | Business premises |
| 115 | `filter.option.companies.note` | Het GC-type uit de engine (GCUtility), rechtstreeks uit /results. | The GC type from the engine (GCUtility), straight from /results. |
| 116 | `filter.option.detailed` | Met bekende data | With known data |
| 117 | `filter.option.detailed.note` | De engine kent p_owner.p_detailedCompany, maar /results serveert geen eigenaar. Uitgeschakeld tot de backend het meestuurt. | The engine knows p_owner.p_detailedCompany, but /results serves no owner. Disabled until the backend sends it along. |
| 118 | `filter.option.nonDetailed` | Met geschatte data | With estimated data |
| 119 | `filter.option.nonDetailed.note` | De keerzijde van "Met bekende data" — zelfde ontbrekende veld, zelfde blokkade. | The flip side of "With known data" — same missing field, same blocker. |
| 120 | `filter.option.hasPv` | Met zonnepanelen | With solar panels |
| 121 | `filter.option.hasPv.note` | AFGELEID: de engine test op een actieve PV-assetstroom; hier op jaaropwek > 0. De tweede helft van de test — de slider-zonneparken buiten de selectie houden — is wél exact: isSliderGC en het ontbreken van een GIS-object komen sinds G3-U6/U5 uit de engine. | DERIVED: the engine tests for an active PV asset flow; here it tests annual generation > 0. The second half of the test — keeping the slider solar farms out of the selection — IS exact: isSliderGC and the absence of a GIS object have come from the engine since G3-U6/U5. |
| 122 | `filter.option.hasTransport` | Met voertuigen | With vehicles |
| 123 | `filter.option.hasTransport.note` | De engine kent c_vehicleAssets per aansluiting, maar /results serveert geen assetlijst. Per aansluiting op te vragen via /scope — 225 losse calls, dus niet als bulkfilter. | The engine knows c_vehicleAssets per grid connection, but /results serves no asset list. It can be requested per connection via /scope — 225 separate calls, so not as a bulk filter. |
| 124 | `filter.option.hasEv` | Met EV | With EV |
| 125 | `filter.option.hasEv.note` | Idem via c_electricVehicles. In het origineel bovendien onvolledig (ghost-EVs vallen erbuiten) — een bekende beperking, geen bug van deze port. | The same via c_electricVehicles. In the original it is incomplete as well (ghost EVs fall outside it) — a known limitation, not a bug of this port. |
| 126 | `filter.option.gridLoop` | In de aangewezen 'lus' | In the designated 'loop' |
| 127 | `filter.option.gridLoop.note` | Klik een pand op de kaart: de ouderketen tot het MS-station bepaalt de lus, en alle aansluitingen op die lus komen in de selectie. | Click a building on the map: the parent chain up to the MV substation determines the loop, and every grid connection on that loop enters the selection. |
| 128 | `filter.option.neighbourhood` | In de aangewezen 'buurt' | In the designated 'neighbourhood' |
| 129 | `filter.option.neighbourhood.note` | Vergt de REGION-GIS-objecten (buurten) van het model; /geo v2 serveert knopen, aansluitingen en gebouwen — geen regio's. Uitgeschakeld tot de backend ze meestuurt. | Requires the REGION GIS objects (neighbourhoods) of the model; /geo v2 serves nodes, grid connections and buildings — no regions. Disabled until the backend sends them along. |
| 130 | `filter.option.manual` | Handmatige selectie | Manual selection |
| 131 | `filter.option.manual.note` | Klik panden aan en uit op de kaart; werkt aftrekkend bovenop de andere filters. | Click buildings on and off on the map; it works subtractively on top of the other filters. |
| 132 | `filter.option.gcType` | Type aansluiting | Connection type |
| 133 | `filter.option.gcType.note` | lux2-eigen: de engine meldt per aansluiting zijn klasse. De remake-enum kent alleen woonhuis en bedrijfspand; deze regel opent de overige klassen die dit gebied echt bevat. | lux2-own: the engine reports the class of every grid connection. The remake enum knows only house and business premises; this row opens up the other classes this area really contains. |
| 134 | `filter.option.consumptionAbove` | Verbruik boven… | Consumption above… |
| 135 | `filter.option.consumptionAbove.note` | lux2-eigen: jaarverbruik van de aansluiting boven de ingestelde drempel. | lux2-own: annual consumption of the grid connection above the set threshold. |
| 136 | `filter.option.peakAbove` | Piek afname boven… | Peak offtake above… |
| 137 | `filter.option.peakAbove.note` | lux2-eigen: piekafname van de aansluiting boven de ingestelde drempel. | lux2-own: peak offtake of the grid connection above the set threshold. |
| 138 | `filter.option.netExporter` | Netto teruglevering | Net feed-in |
| 139 | `filter.option.netExporter.note` | lux2-eigen: aansluitingen die over het jaar meer teruggeven dan afnemen. | lux2-own: grid connections that feed back more over the year than they take off. |
| | **Grouped results (the ad-hoc coop f_applyFilter builds over a selection of >1 connections)** | | |
| 140 | `scope.selection.title` | Selectie (groep aansluitingen) | Selection (group of grid connections) |
| 141 | `results.scope.selectionPrefix` | selectie :␣ | selection :␣ |
| 142 | `filter.selection.header` | Selectie | Selection |
| 143 | `filter.selection.empty` | Nog geen aansluitingen geselecteerd. | No grid connections selected yet. |
| 144 | `filter.selection.more` | +{n} meer | +{n} more |
| 145 | `filter.selection.single` | Eén aansluiting — de groepsresultaten vragen er minstens twee. | One grid connection — the group results need at least two. |
| | **G4-④ Bedrijfsscherm (remake: UI_company)** | | |
| 146 | `company.title` | Bedrijfsaansluiting | Business connection |
| 147 | `company.selectConnection` | Geselecteerde Aansluiting: | Selected connection: |
| 148 | `company.back` | Terug naar hoofdscherm | Back to main screen |
| 149 | `company.notACompany` | Dit is geen bedrijfsaansluiting — het bedrijfsscherm geldt alleen voor bedrijven. | This is not a business connection — the business screen applies to companies only. |
| 150 | `company.coverage` | {live} van {total} knoppen van dit scherm werken; {blocked} staan uit met reden. | {live} of {total} controls on this screen work; {blocked} are switched off with a reason. |
| 151 | `company.blockedHeading` | Nog niet beschikbaar | Not available yet |
| 152 | `company.showSources` | Toon bronfuncties | Show source functions |
| 153 | `company.recomputing` | jaar wordt herrekend… | recomputing the year… |
| 154 | `company.simulateYear` | Simuleer jaar voor KPI's | Simulate a year for KPIs |
| 155 | `company.resultsHeading` | Resultaten van deze aansluiting | Results for this grid connection |
| 156 | `company.capacity.physical` | Fysieke capaciteit | Physical capacity |
| 157 | `company.capacity.delivery` | Contract capaciteit afname | Contracted capacity offtake |
| 158 | `company.capacity.feedin` | Contract capaciteit teruglevering | Contracted capacity feed-in |
| 159 | `company.inactive` | Deze aansluiting is niet actief in dit scenario — er zijn geen resultaten. | This grid connection is not active in this scenario — there are no results. |
| 160 | `company.rejected` | De engine heeft deze waarde geweigerd | The engine refused this value |
| | **Grouped results with a hub origin (the same 'coop' scope, a different heading)** | | |
| 161 | `scope.hub.title` | Energiehub (deelnemers) | Energy hub (participants) |
| 162 | `scope.contract.title` | Capaciteitsdeling (twee aansluitingen) | Capacity sharing (two grid connections) |
| | **G4-⑤ Energy-hub configurator (remake: tabEHub gr_hubSliders + gr_nfatoSettings, UI_EnergyHub)** | | |
| 163 | `ehub.panel.title` | ENERGY HUB | ENERGY HUB |
| 164 | `ehub.panel.open` | Energiehub | Energy hub |
| 165 | `ehub.panel.close` | Energiehub-paneel sluiten | Close energy-hub panel |
| 166 | `ehub.start.title` | Start een energiehub | Start an energy hub |
| 167 | `ehub.start.subtitle` | Groepeer bedrijven, verken GTO's en collectieve assets | Group companies, explore GTOs and collective assets |
| 168 | `ehub.loadScenario.title` | Scenario laden | Load scenario |
| 169 | `ehub.loadScenario.subtitle` | Laad een opgeslagen scenario in | Load a saved scenario |
| 170 | `ehub.loadScenario.note` | Er zijn nog geen scenario's opgeslagen. Opslaan en laden loopt in het origineel via AnyLogic-gebruikersbestanden (f_saveScenario / f_initializeUserSavedScenarios); die laag is niet geport, dus de knop kan niets laden. | No scenarios have been saved yet. In the original, saving and loading runs through AnyLogic user files (f_saveScenario / f_initializeUserSavedScenarios); that layer has not been ported, so the button has nothing to load. |
| 171 | `ehub.capacitySharing.header` | Capaciteitsdeling | Capacity sharing |
| 172 | `ehub.capacitySharing.subtitle` | Deel netcapaciteit tussen bedrijven | Share grid capacity between companies |
| 173 | `ehub.addNfato` | Voeg non-firm ATO toe | Add non-firm ATO |
| 174 | `ehub.removeAll` | Verwijder alles | Remove everything |
| | **Selectiemodus (EHUBSELECTION) en het hub-dashboard (EHUB)** | | |
| 175 | `ehub.title.selection` | ENERGIEHUB SAMENSTELLEN | BUILD AN ENERGY HUB |
| 176 | `ehub.selection.prompt` | Klik de gebouwen aan die in de energiehub komen. | Click the buildings that will join the energy hub. |
| 177 | `ehub.selection.count` | {n} aansluitingen in de hub | {n} grid connections in the hub |
| 178 | `ehub.selection.finalize` | Energiehub voltooien | Finish the energy hub |
| 179 | `ehub.selection.cancel` | Annuleer configuratie | Cancel configuration |
| 180 | `ehub.selection.needTwo` | Een energiehub vraagt minstens twee aansluitingen. | An energy hub needs at least two grid connections. |
| 181 | `ehub.dashboard.title` | Energy Hub Configurator | Energy Hub Configurator |
| 182 | `ehub.dashboard.members` | Deelnemers | Participants |
| 183 | `ehub.dashboard.others` | + {n} anderen | + {n} others |
| 184 | `ehub.dashboard.reconfigure` | Herconfigureer de energiehub | Reconfigure the energy hub |
| 185 | `ehub.dashboard.exit` | Terug naar Hoofdscherm | Back to Main Screen |
| 186 | `ehub.dashboard.collective` | De resultaten rechts zijn de COLLECTIEVE waarden van de engine over deze deelnemers, niet de som van de losse pieken. | The results on the right are the COLLECTIVE values of the engine over these participants, not the sum of the individual peaks. |
| 187 | `ehub.dashboard.saveLoad` | Bewaar een scenario | Save a scenario |
| 188 | `ehub.dashboard.saveLoad.note` | Scenario’s opslaan en laden hangt aan AnyLogic-gebruikersbestanden; niet geport, dus uitgeschakeld. | Saving and loading scenarios hangs off AnyLogic user files; not ported, so disabled. |
| | **gr_nfatoSettings — de capaciteitsdeling-modal** | | |
| 189 | `ehub.nfato.title` | Capaciteitsdeling instellen | Set up capacity sharing |
| 190 | `ehub.nfato.pickReceiving` | Klik het bedrijf dat capaciteit gaat ontvangen | Click the company that will receive capacity |
| 191 | `ehub.nfato.pickReceivingReset` | Klik op een gebouw dat capaciteit gaat ontvangen | Click a building that will receive capacity |
| 192 | `ehub.nfato.pickSending` | Klik op een gebouw dat zijn capaciteit gaat afstaan | Click a building that will give up its capacity |
| 193 | `ehub.nfato.receivingChosen` | {id} zal ontvangen | {id} will receive |
| 194 | `ehub.nfato.sendingChosen` | {id} zal leveren | {id} will supply |
| 195 | `ehub.nfato.receivingLabel` | Ontvangende aansluiting | Receiving grid connection |
| 196 | `ehub.nfato.sendingLabel` | Leverende aansluiting | Supplying grid connection |
| 197 | `ehub.nfato.pickOnMap` | Klik op de kaart, of kies hieronder | Click on the map, or pick below |
| 198 | `ehub.nfato.dropdownPlaceholder` | — kies een aansluiting — | — pick a grid connection — |
| 199 | `ehub.nfato.weekendDistinction` | Verschil week & weekend | Distinguish week & weekend |
| 200 | `ehub.nfato.direction` | Richting | Direction |
| 201 | `ehub.nfato.direction.afname` | Afname | Offtake |
| 202 | `ehub.nfato.direction.teruglevering` | Teruglevering | Feed-in |
| 203 | `ehub.nfato.direction.beide` | Beide | Both |
| 204 | `ehub.nfato.startTime` | Start tijd (uur) | Start time (hour) |
| 205 | `ehub.nfato.endTime` | Eind tijd (uur) | End time (hour) |
| 206 | `ehub.nfato.capacity` | Capaciteit (kW) | Capacity (kW) |
| 207 | `ehub.nfato.columnWeek` | Week | Week |
| 208 | `ehub.nfato.columnWeekend` | Weekend | Weekend |
| 209 | `ehub.nfato.confirm` | Voltooi capaciteitsdeling contract | Complete capacity-sharing contract |
| 210 | `ehub.nfato.cancel` | Annuleer | Cancel |
| 211 | `ehub.nfato.window` | Van {start}:00 tot {end}:00 · {cap} kW | From {start}:00 to {end}:00 · {cap} kW |
| 212 | `ehub.nfato.nightWrap` | Starttijd na eindtijd betekent 's nachts delen — dat is precies wat de engine doet. | A start time after the end time means sharing overnight — which is exactly what the engine does. |
| | **Contracten en de stromen die eruit komen** | | |
| 213 | `ehub.contracts.header` | Contractuele capaciteitsdeling | Contractual capacity sharing |
| 214 | `ehub.contracts.none` | Nog geen capaciteitsdeling. | No capacity sharing yet. |
| 215 | `ehub.contracts.row` | {sending} → {receiving} | {sending} → {receiving} |
| 216 | `ehub.contracts.mode` | Richting: {mode} | Direction: {mode} |
| 217 | `ehub.flows.header` | Gemeten capaciteit na het contract | Measured capacity after the contract |
| 218 | `ehub.flows.receiving` | Ontvangt | Receives |
| 219 | `ehub.flows.sending` | Levert | Supplies |
| 220 | `ehub.flows.own` | Eigen aansluitcapaciteit | Own connection capacity |
| 221 | `ehub.flows.now` | Nu contractueel | Contracted now |
| 222 | `ehub.flows.shared` | Waarvan gedeeld (dit uur) | Of which shared (this hour) |
| 223 | `ehub.flows.profile` | Gedeeld per uur (week) | Shared per hour (week) |
| 224 | `ehub.flows.peak` | Piek gedeeld | Peak shared |
| 225 | `ehub.flows.note` | De engine telt de gedeelde capaciteit bij getContractedDeliveryCapacity_kW op; het verschil hieronder is precies wat het contract verplaatst. | The engine adds the shared capacity to getContractedDeliveryCapacity_kW; the difference below is exactly what the contract moves. |
| 226 | `ehub.flows.viewCollective` | Bekijk de twee samen | View the two together |
| | **Foutmeldingen — Nederlandse uitleg + de verbatim zin van de engine erachter** | | |
| 227 | `ehub.error.needTwo` | Kies eerst twee verschillende aansluitingen: één die ontvangt en één die levert. | First pick two different grid connections: one that receives and one that supplies. |
| 228 | `ehub.error.sameGc` | Ontvangende en leverende aansluiting mogen niet dezelfde zijn. | The receiving and the supplying grid connection must not be the same. |
| 229 | `ehub.error.weekWindow` | Start- en eindtijd van de week zijn gelijk, dus er is geen venster om in te delen. In het origineel gebeurt er dan niets en staat de reden alleen in de console. | The start and end time of the week are equal, so there is no window to share in. In the original nothing happens then and the reason appears only in the console. |
| 230 | `ehub.error.weekendWindow` | Start- en eindtijd van het weekend zijn gelijk, dus er is geen weekendvenster. | The start and end time of the weekend are equal, so there is no weekend window. |
| 231 | `ehub.error.weekendHidden` | De weekendtijden zijn aan elkaar gelijk. Het origineel controleert ze ook als de weekendkolom verborgen is — vink "Verschil week & weekend" aan om ze te corrigeren. | The weekend times are equal to each other. The original checks them even when the weekend column is hidden — tick "Distinguish week & weekend" to correct them. |
| 232 | `ehub.error.capacity` | De leverende aansluiting heeft niet genoeg capaciteit voor dit contract. | The supplying grid connection does not have enough capacity for this contract. |
| 233 | `ehub.error.engine` | De engine zegt letterlijk: | The engine says, literally: |
| 234 | `ehub.error.dismiss` | Melding sluiten | Close message |
| 235 | `ehub.error.offline` | De engine-server draait niet, dus capaciteitsdeling kan niet rekenen. | The engine server is not running, so capacity sharing cannot compute. |
| 236 | `ehub.error.request` | De engine gaf een fout terug. | The engine returned an error. |
| | **Coverage-strook: wat wel en niet werkt, op het scherm zelf** | | |
| 237 | `ehub.coverage` | {live} van {total} bedieningen live · {blocked} uitgeschakeld met reden | {live} of {total} controls live · {blocked} disabled with a reason |
| 238 | `ehub.blocked.header` | Nog niet beschikbaar | Not available yet |
| | **Chart honesty layer (F1)** | | |
| 239 | `results.mode.availableCount` | {n} van {total} met data | {n} of {total} with data |
| 240 | `results.overflow.title` | Past niet in de zes knoppen van het origineel | Does not fit the six buttons of the original |
| 241 | `results.overflow.note` | Het origineel heeft precies zes grafiekknoppen per soort en laat alles daarboven vallen. Die zes staan hierboven; wat er niet in past staat hier, zodat geen enkele grafiek onbereikbaar is. | The original has exactly six chart buttons per kind and drops everything beyond them. Those six are above; what does not fit is here, so no chart is unreachable. |
| 242 | `results.blocked.title` | Deze grafiek heeft nog geen data | This chart has no data yet |
| 243 | `results.chart.gespreksleidraadBedrijven` | Leidraad bedrijven | Guide companies |
| | **Map overlays that went live (F2)** | | |
| 244 | `map.overlay.energyLabel.legend` | Energielabel | Energy label |
| 245 | `map.overlay.parkingType.legend` | Parkeertype | Parking type |
| 246 | `map.overlay.parkingType.own` | eigen oprit | own driveway |
| 247 | `map.overlay.parkingType.public` | openbaar parkeren | public parking |
| 248 | `map.overlay.parkingType.unknown` | geen woning / onbekend | not a home / unknown |
| 249 | `map.overlay.custom.legend` | Bouwjaar (voorbeeldvulling) | Year built (example fill) |
| 250 | `badge.demoData` | DEMO DATA | DEMO DATA |
| 251 | `badge.demoData.explain` | Deze weergave staat niet op echte engine-uitvoer maar op een gedeclareerde voorbeeldvulling. Waar de cijfers vandaan komen staat in de legenda. | This view does not rest on real engine output but on a declared example fill. Where the numbers come from is stated in the legend. |
| | **Selection filters that went live (F3)** | | |
| 252 | `filter.neighbourhood.pick` | Kies een buurt | Pick a neighbourhood |
| 253 | `filter.neighbourhood.membership` | Grens uit het projectbestand; toewijzing per coördinaat. | Boundary from the project file; membership decided per coordinate. |
| | **Reasons that stopped being true (B1 landed the fields)** | | |
| 254 | `map.overlay.energyLabel.note2` | Energielabel per pand, uit p_energyLabel (A t/m G) — het veld dat de loader uit het projectbestand vult. Panden zonder label krijgen hun eigen klasse "onbekend", nooit die van een gelabeld pand. | Energy label per building, from p_energyLabel (A to G) — the field the loader fills from the project file. Buildings without a label get their own class "unknown", never that of a labelled building. |
| 255 | `map.overlay.parkingType.note2` | Eigen oprit of openbaar parkeren, uit p_eigenOprit per woning — hetzelfde veld waar de laadslider voor privé-parkeren al op draait. Alles wat geen woning is, krijgt de derde, zichtbare klasse. | Own driveway or public parking, from p_eigenOprit per home — the same field the charging slider for private parking already runs on. Anything that is not a home gets the third, visible class. |
| 256 | `map.overlay.custom.note2` | Lege haak voor projectspecifieke kleuring ("OVERSCHRIJF DIT VELD" in de bron). Hier gevuld met het bouwjaar uit de gebouwgegevens van dit project, als voorbeeld van wat een project erin kan zetten — daarom draagt hij het label DEMO DATA. | An empty hook for project-specific colouring ("OVERWRITE THIS FIELD" in the source). Filled here with the year built from this project's building data, as an example of what a project can put in it — which is why it carries the DEMO DATA label. |
| 257 | `filter.option.detailed.note2` | Aansluitingen waarvan de eigenaar enquêtegegevens heeft ingevuld (p_owner.p_detailedCompany). | Grid connections whose owner filled in survey data (p_owner.p_detailedCompany). |
| 258 | `filter.option.nonDetailed.note2` | De keerzijde: alles waarvan de eigenaar géén enquêtegegevens heeft, of geen eigenaarsrecord. | The flip side: everything whose owner has no survey data, or no owner record at all. |
| 259 | `filter.option.hasTransport.note2` | Aansluitingen die minstens één voertuig bezitten (c_vehicleAssets), geteld door de engine zelf. | Grid connections that own at least one vehicle (c_vehicleAssets), counted by the engine itself. |
| 260 | `filter.option.hasEv.note2` | Aansluitingen met minstens één elektrisch voertuig (c_electricVehicles). Let op: de bron telt hier alleen echte EV-assets, dus een EV die in een kwartierprofiel is verwerkt telt niet mee — een bekende eigenschap van het origineel, bewust overgenomen. | Grid connections with at least one electric vehicle (c_electricVehicles). Note: the source counts only real EV assets here, so an EV already worked into a quarter-hour profile does not count — a known property of the original, deliberately carried over. |
| 261 | `filter.option.neighbourhood.note2` | De buurten uit het projectbestand zelf. Welke aansluiting in welke buurt valt, wordt op coördinaat bepaald: AnyLogic gebruikt daar zijn eigen GIS-laag voor, die er zonder AnyLogic niet is. | The neighbourhoods from the project file itself. Which grid connection falls in which neighbourhood is decided on coordinates: AnyLogic uses its own GIS layer for that, which is not there without AnyLogic. |
