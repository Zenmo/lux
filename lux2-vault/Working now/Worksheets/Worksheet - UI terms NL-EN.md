# Worksheet - UI terms NL-EN

**The one sheet.** Every user-visible text in the lux2 interface: **1113 rows**, generated from `frontend/src/lib/i18n/labels.ts` by `tools/i18n/generate-i18n-docs.mjs`.
Type over an English cell — the rows, their order and their section headers come from the code table and are restored on the next regeneration; this prose above the table is never touched.
How an edit reaches the running app, and what the marks in the cells mean: [[How to change a word in the interface]].

**The `Screen` column** says where a row appears in the app — *Results panel*, *Map*, *Left rail (sliders)*, *ⓘ info popovers*, 28 names in all. It arrived here on 3 August 2026 with A-48: it used to live on a second, six-column sheet that the import tool could not read, so finding a row and editing it were two different notes. That sheet is retired; this is the only one now. The column is data, not a rule — a key's screen cannot be derived from the code table, because two rows in the same section can sit on different screens — so it is kept per key in `tools/i18n/screens.json`. A row added later with no entry there shows **—** and the generator says how many there are; filling it in is one line of JSON.

---
| # | Key | Screen | Nederlands | English |
| --: | --- | --- | --- | --- |
| | **Results header (remake: gr_resultsUIHeader)** | | | |
| 1 | `results.header.viewing` | not on screen today | Je bekijkt nu naar resultaten van:␣ | You are now viewing results for:␣ |
| 2 | `results.scope.area` | not on screen today | het volledige gebied | the whole area |
| 3 | `results.scope.genericConnection` | not on screen today | een generieke aansluiting | a generic grid connection |
| 4 | `results.scope.gridNodePrefix` | not on screen today | transformatorstation :␣ | substation :␣ |
| 5 | `results.header.modeGroup` | Results panel | Resultaten: welke soort | Results: which kind |
| 6 | `results.header.chartGroup` | Results panel | Resultaten: welke grafiek | Results: which chart |
| 7 | `results.header.recomputing` | Results panel | herrekenen… | recomputing… |
| | **Mode buttons (remake: map_resultsUIModeToName)** | | | |
| 8 | `results.mode.energy` | Chart registry | Energie | Energy |
| 9 | `results.mode.economic` | Chart registry | Financieel | Financial |
| 10 | `results.mode.sustainability` | Chart registry | Duurzaamheid | Sustainability |
| | **Chart-slot buttons (remake: map_chartTypeToName)** | | | |
| 11 | `results.chart.profielen` | Company portal | Profielen | Profiles |
| 12 | `results.chart.aansluitingen` | Company portal | Totalen | Totals |
| 13 | `results.chart.netbelasting` | Company portal | Net | Grid |
| 14 | `results.chart.sankey` | Company portal | Stromen | Flows |
| 15 | `results.chart.batteries` | Chart registry | Opslag | Storage |
| 16 | `results.chart.gto` | Chart registry | GTO | GTO |
| 17 | `results.chart.energyCosts` | Company portal | Energie kosten | Energy costs |
| 18 | `results.chart.connectionCosts` | Company portal | Aansluiting | Connection |
| 19 | `results.chart.capexOpex` | Company portal | CAPEX | CAPEX |
| 20 | `results.chart.totalCosts` | Company portal | Totaal | Total |
| 21 | `results.chart.co2` | Company portal | CO2 Uitstoot | CO2 emissions |
| 22 | `results.chart.balans` | lang.svelte.ts | Balans | Balance |
| 23 | `results.chart.apparaten` | Chart registry | Apparaten | Devices |
| 24 | `results.chart.gelijktijdigheid` | Chart registry | Gelijktijdigheid | Coincidence |
| 25 | `results.chart.kpiSummary` | Chart registry | Kengetallen | Key figures |
| | **KPI strip (remake: the redesigned KPISummary tiles; wording kept from lux2)** | | | |
| 26 | `results.kpi.production` | Results panel | Productie | Production |
| 27 | `results.kpi.consumption` | Results panel | Verbruik | Consumption |
| 28 | `results.kpi.import` | Results panel | Import | Import |
| 29 | `results.kpi.export` | Results panel | Export | Export |
| 30 | `results.kpi.selfConsumption` | Results panel | Zelfconsumptie | Self-consumption |
| 31 | `results.kpi.selfSufficiency` | Results panel | Zelfvoorziening | Self-sufficiency |
| 32 | `results.kpi.selfSufficiencyContext` | Results panel | over alle energiedragers | across all energy carriers |
| 33 | `results.kpi.balanceClosure` | not on screen today | Balanssluiting | Balance closure |
| 34 | `results.kpi.balanceClosureContext` | not on screen today | import + productie − (export + verbruik + Δopslag) | import + production − (export + consumption + Δstorage) |
| | **Slider pages (remake: gr_pageIndicator / f_updatePageIndicator)** | | | |
| 35 | `controls.page.prefix` | Left rail (sliders) | Pagina␣ | Page␣ |
| 36 | `controls.page.previous` | Left rail (sliders) | Vorige pagina | Previous page |
| 37 | `controls.page.next` | Left rail (sliders) | Volgende pagina | Next page |
| | **Empty / blocked states** | | | |
| 38 | `results.chart.sourcePrefix` | Results panel | Bron:␣ | Source:␣ |
| 39 | `results.chart.noEngineData` | Results panel | nog geen engine-data | no engine data yet |
| | **Map overlays (remake: gr_mapOverlayButtons / map_mapOverlayTypeToName, OL_MapOverlayTypes)** | | | |
| 40 | `map.overlay.toggle` | App header / layers | Lagen | Layers |
| 41 | `map.overlay.group` | Map layers | Kaartlagen | Map layers |
| 42 | `map.overlay.legendTitle` | Map layers | LEGENDA | LEGEND |
| 43 | `map.overlay.default` | Map layers | Standaard | Default |
| 44 | `map.overlay.default.note` | Map layers | Alle panden in de LUX-accentkleur; geen waarde-codering. | All buildings in the LUX accent colour; no value coding. |
| 45 | `map.overlay.electricityConsumption` | Map layers | Elektr. consumptie | Electr. consumption |
| 46 | `map.overlay.electricityConsumption.note` | Map layers | Jaarverbruik per pand uit de doorrekening (som van zijn aansluitingen). | Annual consumption per building from the model run (the sum of its grid connections). |
| 47 | `map.overlay.pvProduction` | Map layers | PV opwek | PV generation |
| 48 | `map.overlay.pvProduction.note` | Map layers | Jaaropwek per pand. De API serveert geen opgesteld vermogen (kWp), dus de kWp-drempel van het origineel is omgerekend met 0,9 MWh per kWp per jaar. | Annual generation per building. The API does not serve installed capacity (kWp), so the original kWp threshold is converted using 0.9 MWh per kWp per year. |
| 49 | `map.overlay.gridNeighbours` | Map layers | Netburen | Grid neighbours |
| 50 | `map.overlay.gridNeighbours.note` | Map layers | Eén kleur + één nummer per netlus (ouderketen tot het MS-station). | One colour + one number per grid loop (parent chain up to the MV substation). |
| 51 | `map.overlay.congestion` | Map layers | Congestie | Congestion |
| 52 | `map.overlay.congestion.note` | Map layers | Belastingsgraad van de trafo achter het pand: piek gedeeld door capaciteit. | Load factor of the transformer behind the building: peak divided by capacity. |
| 53 | `map.overlay.energyLabel` | Map layers | Energielabel | Energy label |
| 54 | `map.overlay.energyLabel.note` | not on screen today | De engine kent het label (p_energyLabel A–G), maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt. | The engine knows the label (p_energyLabel A–G), but /results does not serve it. Disabled until the backend sends it along. |
| 55 | `map.overlay.parkingType` | Map layers | Parkeertype | Parking type |
| 56 | `map.overlay.parkingType.note` | not on screen today | De loader kent eigen oprit per woning, maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt. | The loader knows whether a home has its own driveway, but /results does not serve it. Disabled until the backend sends it along. |
| 57 | `map.overlay.custom` | Map layers | OVERSCHRIJF DIT VELD | OVERWRITE THIS FIELD |
| 58 | `map.overlay.custom.note` | not on screen today | Lege haak voor projectspecifieke kleuring; dit project vult hem niet in. | An empty hook for project-specific colouring; this project does not fill it in. |
| 59 | `map.overlay.needsYearRun` | App header / layers | Dit overzicht wordt pas beschikbaar na het uitvoeren van een jaarsimulatie. In plaats daarvan is de standaard kaart geselecteerd. | This overview only becomes available after running a year simulation. The default map has been selected instead. |
| 60 | `map.overlay.unknown` | Map layers | onbekend / geen waarde | unknown / no value |
| 61 | `map.overlay.loopPrefix` | Map layers | Lus␣ | Loop␣ |
| 62 | `map.overlay.rankHint` | Map layers | Nummer op het pand = klasse uit deze legenda (niet alleen kleur). | The number on the building = the class from this legend (not colour alone). |
| 63 | `map.overlay.congestion.direction` | Map layers | Type belasting: | Load type: |
| 64 | `map.overlay.congestion.afname` | Map layers | Afname | Import |
| 65 | `map.overlay.congestion.teruglevering` | Map layers | Teruglevering | Feed-in |
| 66 | `map.overlay.congestion.beide` | Map layers | Beide | Both |
| | **Multi-GC building click (remake: f_selectBuilding / gr_multipleBuildingInfo, spec §8)** | | | |
| 67 | `map.building.multiTitle` | Building picker | Pand met {n} adressen: {id} | Building with {n} addresses: {id} |
| 68 | `map.building.pickerHint` | Building picker | Kies een adres, of bekijk het pandtotaal. | Pick an address, or view the building total. |
| 69 | `map.building.accumulated` | Building picker | Alle adressen samen | All addresses together |
| 70 | `map.building.accumulatedStatus` | Building picker | Je kijkt naar de som van alle {n} addressen in dit pand | You are looking at the sum of all {n} addresses in this building |
| 71 | `map.building.next` | Building picker | Volgend adres | Next address |
| 72 | `map.building.previous` | Building picker | Vorig adres | Previous address |
| 73 | `map.building.viewingConnection` | not on screen today | Je kijkt naar: de aansluiting van {address} | You are looking at: the grid connection of {address} |
| 74 | `map.building.viewingNth` | Building picker | Je kijkt naar het {k}e adres in het geselecteerde pand | You are looking at address no. {k} in the selected building |
| 75 | `map.building.unknownAddress` | not on screen today | Onbekend adres | Unknown address |
| 76 | `map.building.notInEngine` | Building picker | geen engine-aansluiting | no engine connection |
| 77 | `map.building.close` | App header / layers | Sluiten | Close |
| 78 | `map.selection.clear` | not on screen today | Selectie wissen | Clear selection |
| | **Building-total (coop) scope in the results panel** | | | |
| 79 | `results.scope.buildingPrefix` | not on screen today | pand :␣ | building :␣ |
| 80 | `scope.coop.title` | Scope panel (map click) | Pand (alle aansluitingen) | Building (all grid connections) |
| 81 | `scope.coop.members` | Building picker | {n} aansluitingen samengeteld door de engine | {n} grid connections aggregated by the engine |
| 82 | `scope.coop.peakNote` | Scope panel (map click) | De piek is de collectieve piek van de engine, niet de som van de losse pieken. | The peak is the collective peak of the engine, not the sum of the individual peaks. |
| | **GC filter / group select (remake: gr_filterInterface, spec §6; OL_FilterOptionsGC)** | | | |
| 83 | `filter.panel.title` | App header / layers | MAAK EEN SELECTIE VAN GEBOUWEN | SELECT A SET OF BUILDINGS |
| 84 | `filter.panel.optionsHeader` | Filter panel | Filteropties | Filter options |
| 85 | `filter.panel.activeHeader` | Filter panel | Active filters | Active filters |
| 86 | `filter.panel.noneActive` | Filter panel | Geen Actieve Filters. | No active filters. |
| 87 | `filter.panel.placeholder` | Filter panel | - | - |
| 88 | `filter.panel.open` | App header / layers | Filters | Filters |
| 89 | `filter.panel.close` | Filter panel | Filterpaneel sluiten | Close filter panel |
| 90 | `filter.panel.matchCount` | Filter panel | {n} aansluitingen in de selectie | {n} grid connections in the selection |
| 91 | `filter.panel.census` | Filter panel | {n} aansluitingen | {n} grid connections |
| 92 | `filter.panel.blockedHeader` | Filter panel | Nog niet beschikbaar | Not available yet |
| 93 | `filter.panel.extraHeader` | Filter panel | Op gemeten waarden (lux2) | By measured values (lux2) |
| 94 | `filter.button.clearAll` | Filter panel | Verwijder alle filters | Remove all filters |
| 95 | `filter.button.manual` | Filter panel | Handmatige selectie | Manual selection |
| 96 | `filter.button.manualDone` | Filter panel | Selectie voltooien | Finish selection |
| 97 | `filter.button.clearManual` | Filter panel | Wis handmatige selectie | Clear manual selection |
| 98 | `filter.title.mode` | App header / layers | FILTERMODUS | FILTER MODE |
| 99 | `filter.overlay.blockExplanation` | App header / layers | In filtermodus kun je geen scenario instelling aanpassen | In filter mode you cannot change a scenario setting |
| 100 | `filter.prompt.loop` | Filter panel | Selecteer een lus | Select a loop |
| 101 | `filter.prompt.neighbourhood` | Filter panel | Selecteer een buurt | Select a neighbourhood |
| 102 | `filter.prompt.manual` | Filter panel | (De)Selecteer gebouwen | (De)select buildings |
| 103 | `filter.error.noResults` | App header / layers | Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd. | The selected filter returns no results. The filter has been deactivated. |
| 104 | `filter.status.loopOne` | Filter panel | Geselecteerde lus: {id} | Selected loop: {id} |
| 105 | `filter.status.loopMany` | Filter panel | Meerdere lussen geselecteerd. | Several loops selected. |
| 106 | `filter.status.loopNone` | Filter panel | Geen lus geselecteerd. | No loop selected. |
| 107 | `filter.status.nbhOne` | not on screen today | Geselecteerde buurt: {id} | Selected neighbourhood: {id} |
| 108 | `filter.status.nbhMany` | not on screen today | Meerdere buurten geselecteerd. | Several neighbourhoods selected. |
| 109 | `filter.status.nbhNone` | not on screen today | Geen buurt geselecteerd. | No neighbourhood selected. |
| 110 | `filter.status.manualCount` | Filter panel | {sel} handmatig toegevoegd · {des} afgevinkt | {sel} added by hand · {des} unticked |
| | **Filter option names (remake: map_filterOptionUINames, verbatim)** | | | |
| 111 | `filter.option.houses` | Filter panel | Woonhuizen | Houses |
| 112 | `filter.option.houses.note` | Filter panel | Het GC-type uit de engine (GCHouse) — sinds G3-U6 staat het in /results, dus dit is de test van het origineel zelf, geen benadering. | The GC type from the engine (GCHouse) — since G3-U6 it is in /results, so this is the test of the original itself, not an approximation. |
| 113 | `filter.option.companies` | Filter panel | Bedrijfspanden | Business premises |
| 114 | `filter.option.companies.note` | Filter panel | Het GC-type uit de engine (GCUtility), rechtstreeks uit /results. | The GC type from the engine (GCUtility), straight from /results. |
| 115 | `filter.option.detailed` | Filter panel | Met bekende data | With known data |
| 116 | `filter.option.detailed.note` | not on screen today | De engine kent p_owner.p_detailedCompany, maar /results serveert geen eigenaar. Uitgeschakeld tot de backend het meestuurt. | The engine knows p_owner.p_detailedCompany, but /results serves no owner. Disabled until the backend sends it along. |
| 117 | `filter.option.nonDetailed` | Filter panel | Met geschatte data | With estimated data |
| 118 | `filter.option.nonDetailed.note` | not on screen today | De keerzijde van "Met bekende data" — zelfde ontbrekende veld, zelfde blokkade. | The flip side of "With known data" — same missing field, same blocker. |
| 119 | `filter.option.hasPv` | Filter panel | Met zonnepanelen | With solar panels |
| 120 | `filter.option.hasPv.note` | Filter panel | AFGELEID: de engine test op een actieve PV-assetstroom; hier op jaaropwek > 0. De tweede helft van de test — de slider-zonneparken buiten de selectie houden — is wél exact: isSliderGC en het ontbreken van een GIS-object komen sinds G3-U6/U5 uit de engine. | DERIVED: the engine tests for an active PV asset flow; here it tests annual generation > 0. The second half of the test — keeping the slider solar farms out of the selection — IS exact: isSliderGC and the absence of a GIS object have come from the engine since G3-U6/U5. |
| 121 | `filter.option.hasTransport` | Filter panel | Met voertuigen | With vehicles |
| 122 | `filter.option.hasTransport.note` | not on screen today | De engine kent c_vehicleAssets per aansluiting, maar /results serveert geen assetlijst. Per aansluiting op te vragen via /scope — 225 losse calls, dus niet als bulkfilter. | The engine knows c_vehicleAssets per grid connection, but /results serves no asset list. It can be requested per connection via /scope — 225 separate calls, so not as a bulk filter. |
| 123 | `filter.option.hasEv` | Filter panel | Met EV | With EV |
| 124 | `filter.option.hasEv.note` | not on screen today | Idem via c_electricVehicles. In het origineel bovendien onvolledig (ghost-EVs vallen erbuiten) — een bekende beperking, geen bug van deze port. | The same via c_electricVehicles. In the original it is incomplete as well (ghost EVs fall outside it) — a known limitation, not a bug of this port. |
| 125 | `filter.option.gridLoop` | Filter panel | In de aangewezen 'lus' | In the designated 'loop' |
| 126 | `filter.option.gridLoop.note` | Filter panel | Klik een pand op de kaart: de ouderketen tot het MS-station bepaalt de lus, en alle aansluitingen op die lus komen in de selectie. | Click a building on the map: the parent chain up to the MV substation determines the loop, and every grid connection on that loop enters the selection. |
| 127 | `filter.option.neighbourhood` | Filter panel | In de aangewezen 'buurt' | In the designated 'neighbourhood' |
| 128 | `filter.option.neighbourhood.note` | not on screen today | Vergt de REGION-GIS-objecten (buurten) van het model; /geo v2 serveert knopen, aansluitingen en gebouwen — geen regio's. Uitgeschakeld tot de backend ze meestuurt. | Requires the REGION GIS objects (neighbourhoods) of the model; /geo v2 serves nodes, grid connections and buildings — no regions. Disabled until the backend sends them along. |
| 129 | `filter.option.manual` | Filter panel | Handmatige selectie | Manual selection |
| 130 | `filter.option.manual.note` | Filter panel | Klik panden aan en uit op de kaart; werkt aftrekkend bovenop de andere filters. | Click buildings on and off on the map; it works subtractively on top of the other filters. |
| 131 | `filter.option.gcType` | Filter panel | Type aansluiting | Connection type |
| 132 | `filter.option.gcType.note` | Filter panel | lux2-eigen: de engine meldt per aansluiting zijn klasse. De remake-enum kent alleen woonhuis en bedrijfspand; deze regel opent de overige klassen die dit gebied echt bevat. | lux2-own: the engine reports the class of every grid connection. The remake enum knows only house and business premises; this row opens up the other classes this area really contains. |
| 133 | `filter.option.consumptionAbove` | Filter panel | Verbruik boven… | Consumption above… |
| 134 | `filter.option.consumptionAbove.note` | Filter panel | lux2-eigen: jaarverbruik van de aansluiting boven de ingestelde drempel. | lux2-own: annual consumption of the grid connection above the set threshold. |
| 135 | `filter.option.peakAbove` | Filter panel | Piek afname boven… | Peak import above… |
| 136 | `filter.option.peakAbove.note` | Filter panel | lux2-eigen: piekafname van de aansluiting boven de ingestelde drempel. | lux2-own: peak import of the grid connection above the set threshold. |
| 137 | `filter.option.netExporter` | Filter panel | Netto teruglevering | Net feed-in |
| 138 | `filter.option.netExporter.note` | Filter panel | lux2-eigen: aansluitingen die over het jaar meer teruggeven dan afnemen. | lux2-own: grid connections that feed back more over the year than they take off. |
| | **Grouped results (the ad-hoc coop f_applyFilter builds over a selection of >1 connections)** | | | |
| 139 | `scope.selection.title` | Scope panel (map click) | Selectie (groep aansluitingen) | Selection (group of grid connections) |
| 140 | `results.scope.selectionPrefix` | not on screen today | selectie :␣ | selection :␣ |
| 141 | `filter.selection.header` | Filter panel | Selectie | Selection |
| 142 | `filter.selection.empty` | Filter panel | Nog geen aansluitingen geselecteerd. | No grid connections selected yet. |
| 143 | `filter.selection.more` | Filter panel | +{n} meer | +{n} more |
| 144 | `filter.selection.single` | Filter panel | Eén aansluiting — de groepsresultaten vragen er minstens twee. | One grid connection — the group results need at least two. |
| | **G4-④ Bedrijfsscherm (remake: UI_company)** | | | |
| 145 | `company.title` | Company portal | Bedrijfsaansluiting | Business connection |
| 146 | `company.selectConnection` | Company portal | Geselecteerde Aansluiting: | Selected connection: |
| 147 | `company.back` | Company portal | Terug naar hoofdscherm | Back to main screen |
| 148 | `company.notACompany` | Company portal | Dit is geen bedrijfsaansluiting — het bedrijfsscherm geldt alleen voor bedrijven. | This is not a business connection — the business screen applies to companies only. |
| 149 | `company.coverage` | Company portal | {live} van {total} knoppen van dit scherm werken; {blocked} staan uit met reden. | {live} of {total} controls on this screen work; {blocked} are switched off with a reason. |
| 150 | `company.blockedHeading` | Company portal | Nog niet beschikbaar | Not available yet |
| 151 | `company.showSources` | Company portal | Toon bronfuncties | Show source functions |
| 152 | `company.recomputing` | Company portal | jaar wordt herrekend… | recomputing the year… |
| 153 | `company.simulateYear` | not on screen today | Simuleer jaar voor KPI's | Simulate a year for KPIs |
| 154 | `company.resultsHeading` | not on screen today | Resultaten van deze aansluiting | Results for this grid connection |
| 155 | `company.capacity.physical` | Company portal | Fysieke capaciteit | Physical capacity |
| 156 | `company.capacity.delivery` | Company portal | Contract capaciteit afname | Contracted capacity import |
| 157 | `company.capacity.feedin` | Company portal | Contract capaciteit teruglevering | Contracted capacity feed-in |
| 158 | `company.inactive` | Company portal | Deze aansluiting is niet actief in dit scenario — er zijn geen resultaten. | This grid connection is not active in this scenario — there are no results. |
| 159 | `company.rejected` | Company portal | De engine heeft deze waarde geweigerd | The engine refused this value |
| | **Grouped results with a hub origin (the same 'coop' scope, a different heading)** | | | |
| 160 | `scope.hub.title` | Scope panel (map click) | Energiehub (deelnemers) | Energy hub (participants) |
| 161 | `scope.contract.title` | Scope panel (map click) | Capaciteitsdeling (twee aansluitingen) | Capacity sharing (two grid connections) |
| | **G4-⑤ Energy-hub configurator (remake: tabEHub gr_hubSliders + gr_nfatoSettings, UI_EnergyHub)** | | | |
| 162 | `ehub.panel.title` | App header / layers | ENERGY HUB | ENERGY HUB |
| 163 | `ehub.panel.open` | not on screen today | Energiehub | Energy hub |
| 164 | `ehub.panel.close` | not on screen today | Energiehub-paneel sluiten | Close energy-hub panel |
| 165 | `ehub.start.title` | Energy hub card | Start een energiehub | Start an energy hub |
| 166 | `ehub.start.subtitle` | Energy hub card | Groepeer bedrijven, verken GTO's en collectieve assets | Group companies, explore GTOs and collective assets |
| 167 | `ehub.loadScenario.title` | Energy hub card | Scenario laden | Load scenario |
| 168 | `ehub.loadScenario.subtitle` | Energy hub card | Laad een opgeslagen scenario in | Load a saved scenario |
| 169 | `ehub.loadScenario.note` | Energy hub card | Er zijn nog geen scenario's opgeslagen. Opslaan en laden loopt in het origineel via AnyLogic-gebruikersbestanden (f_saveScenario / f_initializeUserSavedScenarios); die laag is niet geport, dus de knop kan niets laden. | No scenarios have been saved yet. In the original, saving and loading runs through AnyLogic user files (f_saveScenario / f_initializeUserSavedScenarios); that layer has not been ported, so the button has nothing to load. |
| 170 | `ehub.capacitySharing.header` | Energy hub card | Capaciteitsdeling | Capacity sharing |
| 171 | `ehub.capacitySharing.subtitle` | Energy hub card | Deel netcapaciteit tussen bedrijven | Share grid capacity between companies |
| 172 | `ehub.addNfato` | Energy hub card | Voeg non-firm ATO toe | Add non-firm ATO |
| 173 | `ehub.removeAll` | Energy hub card | Verwijder alles | Remove everything |
| | **Selectiemodus (EHUBSELECTION) en het hub-dashboard (EHUB)** | | | |
| 174 | `ehub.title.selection` | Energy hub card | ENERGIEHUB SAMENSTELLEN | BUILD AN ENERGY HUB |
| 175 | `ehub.selection.prompt` | Energy hub card | Klik de gebouwen aan die in de energiehub komen. | Click the buildings that will join the energy hub. |
| 176 | `ehub.selection.count` | Energy hub card | {n} aansluitingen in de hub | {n} grid connections in the hub |
| 177 | `ehub.selection.finalize` | Energy hub card | Energiehub voltooien | Finish the energy hub |
| 178 | `ehub.selection.cancel` | Energy hub card | Annuleer configuratie | Cancel configuration |
| 179 | `ehub.selection.needTwo` | App header / layers | Een energiehub vraagt minstens twee aansluitingen. | An energy hub needs at least two grid connections. |
| 180 | `ehub.dashboard.title` | App header / layers | Energy Hub Configurator | Energy Hub Configurator |
| 181 | `ehub.dashboard.members` | Energy hub card | Deelnemers | Participants |
| 182 | `ehub.dashboard.others` | Energy hub card | + {n} anderen | + {n} others |
| 183 | `ehub.dashboard.reconfigure` | Energy hub card | Herconfigureer de energiehub | Reconfigure the energy hub |
| 184 | `ehub.dashboard.exit` | Energy hub card | Terug naar Hoofdscherm | Back to Main Screen |
| 185 | `ehub.dashboard.collective` | Energy hub card | De resultaten rechts zijn de COLLECTIEVE waarden van de engine over deze deelnemers, niet de som van de losse pieken. | The results on the right are the COLLECTIVE values of the engine over these participants, not the sum of the individual peaks. |
| 186 | `ehub.dashboard.saveLoad` | Energy hub card | Bewaar een scenario | Save a scenario |
| 187 | `ehub.dashboard.saveLoad.note` | not on screen today | Scenario’s opslaan en laden hangt aan AnyLogic-gebruikersbestanden; niet geport, dus uitgeschakeld. | Saving and loading scenarios hangs off AnyLogic user files; not ported, so disabled. |
| | **gr_nfatoSettings — de capaciteitsdeling-modal** | | | |
| 188 | `ehub.nfato.title` | Capacity sharing | Capaciteitsdeling instellen | Set up capacity sharing |
| 189 | `ehub.nfato.pickReceiving` | Capacity sharing | Klik het bedrijf dat capaciteit gaat ontvangen | Click the company that will receive capacity |
| 190 | `ehub.nfato.pickReceivingReset` | not on screen today | Klik op een gebouw dat capaciteit gaat ontvangen | Click a building that will receive capacity |
| 191 | `ehub.nfato.pickSending` | Capacity sharing | Klik op een gebouw dat zijn capaciteit gaat afstaan | Click a building that will give up its capacity |
| 192 | `ehub.nfato.receivingChosen` | Capacity sharing | {id} zal ontvangen | {id} will receive |
| 193 | `ehub.nfato.sendingChosen` | Capacity sharing | {id} zal leveren | {id} will supply |
| 194 | `ehub.nfato.receivingLabel` | Capacity sharing | Ontvangende aansluiting | Receiving grid connection |
| 195 | `ehub.nfato.sendingLabel` | Capacity sharing | Leverende aansluiting | Supplying grid connection |
| 196 | `ehub.nfato.pickOnMap` | Capacity sharing | Klik op de kaart, of kies hieronder | Click on the map, or pick below |
| 197 | `ehub.nfato.dropdownPlaceholder` | Capacity sharing | — kies een aansluiting — | — pick a grid connection — |
| 198 | `ehub.nfato.weekendDistinction` | Capacity sharing | Verschil week & weekend | Distinguish week & weekend |
| 199 | `ehub.nfato.direction` | Capacity sharing | Richting | Direction |
| 200 | `ehub.nfato.direction.afname` | Capacity sharing | Afname | Import |
| 201 | `ehub.nfato.direction.teruglevering` | Capacity sharing | Teruglevering | Feed-in |
| 202 | `ehub.nfato.direction.beide` | Capacity sharing | Beide | Both |
| 203 | `ehub.nfato.startTime` | Energy hub card | Start tijd (uur) | Start time (hour) |
| 204 | `ehub.nfato.endTime` | Energy hub card | Eind tijd (uur) | End time (hour) |
| 205 | `ehub.nfato.capacity` | Energy hub card | Capaciteit (kW) | Capacity (kW) |
| 206 | `ehub.nfato.columnWeek` | Capacity sharing | Week | Week |
| 207 | `ehub.nfato.columnWeekend` | Capacity sharing | Weekend | Weekend |
| 208 | `ehub.nfato.confirm` | Capacity sharing | Voltooi capaciteitsdeling contract | Complete capacity-sharing contract |
| 209 | `ehub.nfato.cancel` | Capacity sharing | Annuleer | Cancel |
| 210 | `ehub.nfato.window` | Capacity sharing | Van {start}:00 tot {end}:00 · {cap} kW | From {start}:00 to {end}:00 · {cap} kW |
| 211 | `ehub.nfato.nightWrap` | Capacity sharing | Starttijd na eindtijd betekent 's nachts delen — dat is precies wat de engine doet. | A start time after the end time means sharing overnight — which is exactly what the engine does. |
| | **Contracten en de stromen die eruit komen** | | | |
| 212 | `ehub.contracts.header` | Energy hub card | Contractuele capaciteitsdeling | Contractual capacity sharing |
| 213 | `ehub.contracts.none` | Energy hub card | Nog geen capaciteitsdeling. | No capacity sharing yet. |
| 214 | `ehub.contracts.row` | Energy hub card | {sending} → {receiving} | {sending} → {receiving} |
| 215 | `ehub.contracts.mode` | Energy hub card | Richting: {mode} | Direction: {mode} |
| 216 | `ehub.flows.header` | not on screen today | Gemeten capaciteit na het contract | Measured capacity after the contract |
| 217 | `ehub.flows.receiving` | Energy hub card | Ontvangt | Receives |
| 218 | `ehub.flows.sending` | Energy hub card | Levert | Supplies |
| 219 | `ehub.flows.own` | Energy hub card | Eigen aansluitcapaciteit | Own connection capacity |
| 220 | `ehub.flows.now` | Energy hub card | Nu contractueel | Contracted now |
| 221 | `ehub.flows.shared` | Energy hub card | Waarvan gedeeld (dit uur) | Of which shared (this hour) |
| 222 | `ehub.flows.profile` | not on screen today | Gedeeld per uur (week) | Shared per hour (week) |
| 223 | `ehub.flows.peak` | Energy hub card | Piek gedeeld | Peak shared |
| 224 | `ehub.flows.note` | Energy hub card | De engine telt de gedeelde capaciteit bij getContractedDeliveryCapacity_kW op; het verschil hieronder is precies wat het contract verplaatst. | The engine adds the shared capacity to getContractedDeliveryCapacity_kW; the difference below is exactly what the contract moves. |
| 225 | `ehub.flows.viewCollective` | Energy hub card | Bekijk de twee samen | View the two together |
| | **Foutmeldingen — Nederlandse uitleg + de verbatim zin van de engine erachter** | | | |
| 226 | `ehub.error.needTwo` | App header / layers | Kies eerst twee verschillende aansluitingen: één die ontvangt en één die levert. | First pick two different grid connections: one that receives and one that supplies. |
| 227 | `ehub.error.sameGc` | Energy hub card | Ontvangende en leverende aansluiting mogen niet dezelfde zijn. | The receiving and the supplying grid connection must not be the same. |
| 228 | `ehub.error.weekWindow` | Energy hub card | Start- en eindtijd van de week zijn gelijk, dus er is geen venster om in te delen. In het origineel gebeurt er dan niets en staat de reden alleen in de console. | The start and end time of the week are equal, so there is no window to share in. In the original nothing happens then and the reason appears only in the console. |
| 229 | `ehub.error.weekendWindow` | Energy hub card | Start- en eindtijd van het weekend zijn gelijk, dus er is geen weekendvenster. | The start and end time of the weekend are equal, so there is no weekend window. |
| 230 | `ehub.error.weekendHidden` | Energy hub card | De weekendtijden zijn aan elkaar gelijk. Het origineel controleert ze ook als de weekendkolom verborgen is — vink "Verschil week & weekend" aan om ze te corrigeren. | The weekend times are equal to each other. The original checks them even when the weekend column is hidden — tick "Distinguish week & weekend" to correct them. |
| 231 | `ehub.error.capacity` | App header / layers | De leverende aansluiting heeft niet genoeg capaciteit voor dit contract. | The supplying grid connection does not have enough capacity for this contract. |
| 232 | `ehub.error.engine` | Energy hub card | De engine zegt letterlijk: | The engine says, literally: |
| 233 | `ehub.error.dismiss` | Energy hub card | Melding sluiten | Close message |
| 234 | `ehub.error.offline` | App header / layers | De engine-server draait niet, dus capaciteitsdeling kan niet rekenen. | The engine server is not running, so capacity sharing cannot compute. |
| 235 | `ehub.error.request` | App header / layers | De engine gaf een fout terug. | The engine returned an error. |
| | **Coverage-strook: wat wel en niet werkt, op het scherm zelf** | | | |
| 236 | `ehub.coverage` | Energy hub card | {live} van {total} bedieningen live · {blocked} uitgeschakeld met reden | {live} of {total} controls live · {blocked} disabled with a reason |
| 237 | `ehub.blocked.header` | Energy hub card | Nog niet beschikbaar | Not available yet |
| | **Chart honesty layer (F1)** | | | |
| 238 | `results.mode.availableCount` | not on screen today | {n} van {total} met data | {n} of {total} with data |
| 239 | `results.blocked.title` | Results panel | Deze grafiek heeft nog geen data | This chart has no data yet |
| | **Map overlays that went live (F2)** | | | |
| 240 | `map.overlay.energyLabel.legend` | not on screen today | Energielabel | Energy label |
| 241 | `map.overlay.parkingType.legend` | not on screen today | Parkeertype | Parking type |
| 242 | `map.overlay.parkingType.own` | not on screen today | eigen oprit | own driveway |
| 243 | `map.overlay.parkingType.public` | not on screen today | openbaar parkeren | public parking |
| 244 | `map.overlay.parkingType.unknown` | not on screen today | geen woning / onbekend | not a home / unknown |
| 245 | `map.overlay.custom.legend` | not on screen today | Bouwjaar (voorbeeldvulling) | Year built (example fill) |
| 246 | `badge.demoData` | Demo badge | DEMO DATA | DEMO DATA |
| 247 | `badge.demoData.explain` | Demo badge | Deze weergave staat niet op echte engine-uitvoer maar op een gedeclareerde voorbeeldvulling. Waar de cijfers vandaan komen staat in de legenda. | This view does not rest on real engine output but on a declared example fill. Where the numbers come from is stated in the legend. |
| | **Selection filters that went live (F3)** | | | |
| 248 | `filter.neighbourhood.pick` | Filter panel | Kies een buurt | Pick a neighbourhood |
| 249 | `filter.neighbourhood.membership` | Filter panel | Grens uit het projectbestand; toewijzing per coördinaat. | Boundary from the project file; membership decided per coordinate. |
| | **Reasons that stopped being true (B1 landed the fields)** | | | |
| 250 | `map.overlay.energyLabel.note2` | Map layers | Energielabel per pand, uit p_energyLabel (A t/m G) — het veld dat de loader uit het projectbestand vult. Panden zonder label krijgen hun eigen klasse "onbekend", nooit die van een gelabeld pand. | Energy label per building, from p_energyLabel (A to G) — the field the loader fills from the project file. Buildings without a label get their own class "unknown", never that of a labelled building. |
| 251 | `map.overlay.parkingType.note2` | Map layers | Eigen oprit of openbaar parkeren, uit p_eigenOprit per woning — hetzelfde veld waar de laadslider voor privé-parkeren al op draait. Alles wat geen woning is, krijgt de derde, zichtbare klasse. | Own driveway or public parking, from p_eigenOprit per home — the same field the charging slider for private parking already runs on. Anything that is not a home gets the third, visible class. |
| 252 | `map.overlay.custom.note2` | Map layers | Lege haak voor projectspecifieke kleuring ("OVERSCHRIJF DIT VELD" in de bron). Hier gevuld met het bouwjaar uit de gebouwgegevens van dit project, als voorbeeld van wat een project erin kan zetten — daarom draagt hij het label DEMO DATA. | An empty hook for project-specific colouring ("OVERWRITE THIS FIELD" in the source). Filled here with the year built from this project's building data, as an example of what a project can put in it — which is why it carries the DEMO DATA label. |
| 253 | `filter.option.detailed.note2` | Filter panel | Aansluitingen waarvan de eigenaar enquêtegegevens heeft ingevuld (p_owner.p_detailedCompany). | Grid connections whose owner filled in survey data (p_owner.p_detailedCompany). |
| 254 | `filter.option.nonDetailed.note2` | Filter panel | De keerzijde: alles waarvan de eigenaar géén enquêtegegevens heeft, of geen eigenaarsrecord. | The flip side: everything whose owner has no survey data, or no owner record at all. |
| 255 | `filter.option.hasTransport.note2` | Filter panel | Aansluitingen die minstens één voertuig bezitten (c_vehicleAssets), geteld door de engine zelf. | Grid connections that own at least one vehicle (c_vehicleAssets), counted by the engine itself. |
| 256 | `filter.option.hasEv.note2` | Filter panel | Aansluitingen met minstens één elektrisch voertuig (c_electricVehicles). Let op: de bron telt hier alleen echte EV-assets, dus een EV die in een kwartierprofiel is verwerkt telt niet mee — een bekende eigenschap van het origineel, bewust overgenomen. | Grid connections with at least one electric vehicle (c_electricVehicles). Note: the source counts only real EV assets here, so an EV already worked into a quarter-hour profile does not count — a known property of the original, deliberately carried over. |
| 257 | `filter.option.neighbourhood.note2` | Filter panel | De buurten uit het projectbestand zelf. Welke aansluiting in welke buurt valt, wordt op coördinaat bepaald: AnyLogic gebruikt daar zijn eigen GIS-laag voor, die er zonder AnyLogic niet is. | The neighbourhoods from the project file itself. Which grid connection falls in which neighbourhood is decided on coordinates: AnyLogic uses its own GIS layer for that, which is not there without AnyLogic. |
| | **ⓘ info popovers, one row per chart per level (A-16 sweep, 27 Jul) — master was lib/chartInfo.ts** | | | |
| 258 | `info.kpiSummary.what` | ⓘ info popovers | De kerngetallen van de doorgerekende situatie: totale productie en verbruik, import en export over de gebiedsgrens, en twee dekkingsmaten. | The key figures of the computed situation: total production and consumption, import and export across the area boundary, and two coverage measures. |
| 259 | `info.kpiSummary.read` | ⓘ info popovers | Zelfconsumptie = welk deel van de eigen opwek direct in het gebied wordt gebruikt. Zelfvoorziening = welk deel van het verbruik door eigen opwek wordt gedekt, over ALLE energiedragers (dezelfde maat als de AnyLogic-kaart Zelfvoorzienendheid); Productie en Verbruik hierboven zijn alleen elektriciteit, Import en Export alle dragers — zie het dossier "Verbruik definitie". Balanssluiting is een controle: import + productie − (export + verbruik + Δopslag) hoort ≈ 0 te zijn. | Self-consumption = which share of own generation is used directly inside the area. Self-sufficiency = which share of consumption is covered by own generation, across ALL energy carriers (the same measure as the AnyLogic card Zelfvoorzienendheid); Production and Consumption above are electricity only, Import and Export all carriers — see the dossier "Consumption definition". Balance closure is a check: import + production − (export + consumption + Δstorage) should be ≈ 0. |
| 260 | `info.kpiSummary.source` | ⓘ info popovers | AnyLogic ChartKPISummary. Faithful: dezelfde getallen en dezelfde balansformule die de parity-harness tegen de golden master controleert (tolerantie 1e-6). | AnyLogic ChartKPISummary. Faithful: the same numbers and the same balance formula that the parity harness checks against the golden master (tolerance 1e-6). |
| 261 | `info.balans.what` | ⓘ info popovers | De netto-elektriciteitsstroom over de gebiedsgrens, per kwartier over het hele jaar (35.040 stappen). | The net electricity flow across the area boundary, per quarter-hour over the whole year (35,040 steps). |
| 262 | `info.balans.read` | ⓘ info popovers | Onder nul = teruglevering aan het net (overschot). Boven nul = afname van het net (tekort). De jaarintegraal van de kromme is gelijk aan export − import. | Below zero = feed-in to the grid (surplus). Above zero = import from the grid (shortfall). The year integral of the curve equals export − import. |
| 263 | `info.balans.source` | ⓘ info popovers | AnyLogic ChartBalans. Faithful: de ruwe kwartier-balansreeks uit de engine; in de grafiek per 3 uur gebucket op de grootste \|waarde\|, zodat de piekrichting behouden blijft. | AnyLogic ChartBalans. Faithful: the raw quarter-hour balance series from the engine; in the chart bucketed per 3 hours on the largest \|value\|, so the peak direction is preserved. |
| 264 | `info.profielen.what` | ⓘ info popovers | Productie versus verbruik over een representatieve zomer- en winterweek (672 kwartieren per week), desgewenst ingezoomd op één dag. | Production versus consumption over a representative summer and winter week (672 quarter-hours per week), zoomed in on a single day if you want. |
| 265 | `info.profielen.read` | ⓘ info popovers | Doorgetrokken lijn = productie, streeplijn = verbruik. Het zijn dezelfde week-slices die de AnyLogic-UI toont, zodat zomer- en winterpatroon vergelijkbaar zijn. Zet Resolutie op Dag om één van de 7 dagen te zien: dat is dezelfde reeks, 96 kwartieren in plaats van 672 — geen gemiddelde en geen herberekening. De dag wordt geteld vanaf het begin van de slice; de payload noemt de kalenderdatum van die week niet, dus staat er "Dag 1..7" en geen weekdagnaam. | Solid line = production, dashed line = consumption. These are the same week slices the AnyLogic UI shows, so the summer and winter patterns are comparable. Set Resolution to Day to see one of the 7 days: that is the same series, 96 quarter-hours instead of 672 — no average and no recomputation. The day is counted from the start of the slice; the payload does not name the calendar date of that week, so it says "Day 1..7" and not a weekday name. |
| 266 | `info.profielen.source` | ⓘ info popovers | AnyLogic ChartProfielen. Faithful: de kwartier-reeksen komen rechtstreeks uit de engine; de dag-inzoom is zuivere herindexering van die reeks. "Live simulatie" speelt diezelfde reeks af op een klok: een cursor over een jaar dat al doorgerekend is, geen meelopend model. "Alle energiedragers" toont de jaartotalen per drager — gemeten in de payload heeft alleen elektriciteit een tijdreeks, de andere dragers hebben alleen jaartotalen en maandwaarden, dus er valt niets per kwartier te stapelen en staat er een totaal in plaats van een verzonnen verdeling. | AnyLogic ChartProfielen. Faithful: the quarter-hour series come straight from the engine; the day zoom is pure re-indexing of that series. "Live simulation" plays that same series back on a clock: a cursor over a year that has already been computed, not a model running alongside. "All energy carriers" shows the year totals per carrier — measured in the payload, only electricity has a time series, the other carriers have only year totals and monthly values, so there is nothing per quarter-hour to stack and a total is shown instead of an invented split. |
| 267 | `info.apparaten.what` | ⓘ info popovers | De elektriciteitsstromen uitgesplitst per apparaat: het jaartotaal (MWh) van elk actief elektrisch apparaat, gesplitst in verbruik en opwek/teruglevering. | The electricity flows broken down per device: the year total (MWh) of every active electrical device, split into consumption and generation/feed-in. |
| 268 | `info.apparaten.read` | ⓘ info popovers | Elke staaf is het jaartotaal van één apparaatstroom (bv. basisverbruik, opladen EVs, opwek zon/wind). Links de verbruikers, aparte kleur voor opwek/teruglevering. Alleen elektrische stromen — net als de elektriciteits-uitsplitsing van het origineel. | Each bar is the year total of one device flow (e.g. base load, EV charging, solar/wind generation). Consumers on the left, a separate colour for generation/feed-in. Electrical flows only — just like the electricity breakdown of the original. |
| 269 | `info.apparaten.source` | ⓘ info popovers | AnyLogic ChartProfielen (f_addElectricityFlows_Year). Faithful: de jaartotalen komen uit de per-apparaat-accumulatoren van de engine (am_assetFlowsAccumulators_kW); de labels en de verbruik/opwek-indeling zijn de UI_Results-constanten verbatim. Kleuren zijn het LUX-palet. | AnyLogic ChartProfielen (f_addElectricityFlows_Year). Faithful: the year totals come from the engine's per-device accumulators (am_assetFlowsAccumulators_kW); the labels and the consumption/generation split are the UI_Results constants verbatim. Colours are the LUX palette. |
| 270 | `info.aansluitingen.what` | ⓘ info popovers | Per grid-aansluiting (GridConnection): productie, verbruik, import en export over het jaar, met de piekvermogens. | Per grid connection (GridConnection): production, consumption, import and export over the year, with the peak powers. |
| 271 | `info.aansluitingen.read` | ⓘ info popovers | Klik een kolomkop om te sorteren; filter op naam of type; exporteer als CSV. Let op: import/export is hier de BRUTO-stroom per aansluiting — de som is groter dan het gebied-totaal, want dat is de genette grensstroom. Boven de tabel staan de import- en exportstaven van het gebied; die kunnen ook per periode worden gesplitst (zomer-/winterweek, dag/nacht, week/weekend). Die splitsing bestaat alleen voor elektriciteit — zie de bronregel. De tabel zelf splitst niet mee: die blijft over het hele jaar. | Click a column header to sort; filter by name or type; export as CSV. Note: import/export here is the GROSS flow per connection — the sum is larger than the area total, because that is the netted boundary flow. Above the table are the area's import and export bars; those can also be split per period (summer/winter week, day/night, week/weekend). That split exists for electricity only — see the source line. The table itself does not split along: it stays over the whole year. |
| 272 | `info.aansluitingen.source` | ⓘ info popovers | AnyLogic ChartBars. Faithful: de per-aansluiting KPI’s uit de engine, alleen over de actieve aansluitingen — net als de golden-master-dump (gepauzeerde GC’s tellen niet mee). De periode-splitsing is client-side uit de jaarreeks van de grensstroom gesneden; dat dat mag is gemeten en niet aangenomen: de positieve kwartieren tellen exact op tot het importgetal en de negatieve exact tot het exportgetal van de Jaar-weergave, en de periodegrenzen (dag = 06:15 t/m 18:00, weekend = zaterdag en zondag, piekweek = 168 uur rond het jaarextreem) zijn teruggemeten uit de duurkrommes die de engine zelf levert. Voor gas, diesel & benzine, warmte en waterstof bestaat geen tijdreeks; daar toont het paneel het jaartotaal van de gekozen drager in plaats van een geschatte verdeling. | AnyLogic ChartBars. Faithful: the per-connection KPIs from the engine, over the active connections only — just like the golden-master dump (paused GCs do not count). The period split is cut client-side out of the year series of the boundary flow; that this is allowed was measured, not assumed: the positive quarter-hours add up exactly to the import figure and the negative ones exactly to the export figure of the Year view, and the period boundaries (day = 06:15 to 18:00, weekend = Saturday and Sunday, peak week = 168 hours around the year extreme) were measured back off the load-duration curves the engine itself delivers. For gas, diesel & petrol, heat and hydrogen there is no time series; there the panel shows the year total of the chosen carrier instead of an estimated distribution. |
| 273 | `info.netbelasting.what` | ⓘ info popovers | De belastingduurkromme van het gebied: alle kwartierwaarden gesorteerd van piekafname (links) naar piekteruglevering (rechts). | The load-duration curve of the area: all quarter-hour values sorted from peak import (left) to peak feed-in (right). |
| 274 | `info.netbelasting.read` | ⓘ info popovers | Kies de periode (jaar / seizoen / dag-nacht / week). De rode lijn is de gecontracteerde capaciteitsgrens (gestreept = geschat). Hoe vlakker de kromme, hoe gelijkmatiger de belasting over de tijd. | Choose the period (year / season / day-night / week). The red line is the contracted capacity limit (dashed = estimated). The flatter the curve, the more even the load over time. |
| 275 | `info.netbelasting.source` | ⓘ info popovers | AnyLogic ChartNetbelasting. Faithful: dezelfde ELECTRICITY-balansreeks als de jaarbalans, via de geporte J_LoadDurationCurves; ≤2000 punten met behoud van de eindpunten (de pieken). | AnyLogic ChartNetbelasting. Faithful: the same ELECTRICITY balance series as the year balance, through the ported J_LoadDurationCurves; ≤2000 points keeping the end points (the peaks). |
| 276 | `info.batteries.what` | ⓘ info popovers | De laadtoestand (SOC) van alle batterijen in het gebied samen: over het jaar en in de piekweken, met de totale capaciteit, het aantal laadcycli en een geschatte levensduur. | The state of charge (SOC) of all batteries in the area together: over the year and in the peak weeks, with the total capacity, the number of charge cycles and an estimated lifetime. |
| 277 | `info.batteries.read` | ⓘ info popovers | SOC = opgeslagen energie gedeeld door de totale batterijcapaciteit (0–100%). De week-weergaven tonen de week rond de hoogste invoedingspiek (zomer) resp. afnamepiek (winter), met het netto vermogen en de capaciteitsgrens van de aansluiting. Cycli = geladen energie ÷ capaciteit. Zonder batterijen in het scenario is deze kaart leeg — dat is correct. | SOC = stored energy divided by the total battery capacity (0–100%). The week views show the week around the highest feed-in peak (summer) and the highest import peak (winter) respectively, with the net power and the capacity limit of the connection. Cycles = charged energy ÷ capacity. Without batteries in the scenario this card is empty — that is correct. |
| 278 | `info.batteries.source` | ⓘ info popovers | AnyLogic ChartBatteries. Faithful: SOC-reeksen, piekweek-keuze, cycli en het datumlabel zijn exacte engine-waarden/-logica; de levensduur is de rainflow-berekening verbatim geport, inclusief de bewuste bug-compatibiliteit (deling door de rainflow-cyclustelling, niet door de jaarcycli). Kleuren zijn het LUX-palet. | AnyLogic ChartBatteries. Faithful: SOC series, peak-week choice, cycles and the date label are exact engine values/logic; the lifetime is the rainflow calculation ported verbatim, including the deliberate bug compatibility (dividing by the rainflow cycle count, not by the year cycles). Colours are the LUX palette. |
| 279 | `info.co2.what` | ⓘ info popovers | De CO₂-uitstoot die het gebied veroorzaakt door energie-import: per maand en per energiedrager, met het jaartotaal in ton. | The CO₂ emissions the area causes through energy import: per month and per energy carrier, with the year total in tonnes. |
| 280 | `info.co2.read` | ⓘ info popovers | Kies een drager of “Totaal”. Alleen import telt (teruglevering vermindert de uitstoot niet). Elektriciteit gebruikt het uurlijkse emissieprofiel van de stroommix; de andere dragers een vaste life-cycle-factor per kWh (bv. gas 0,244 kg/kWh). Bij “Totaal” kan de maandweergave gewisseld worden naar de verdeling over de dragers. | Choose a carrier or “Total”. Only import counts (feed-in does not reduce the emissions). Electricity uses the hourly emission profile of the power mix; the other carriers a fixed life-cycle factor per kWh (e.g. gas 0.244 kg/kWh). Under “Total” the monthly view can be switched to the distribution across the carriers. |
| 281 | `info.co2.source` | ⓘ info popovers | AnyLogic ChartCO2. Faithful: de maand-bucketing, de import-only-regel en de factoren (life-cycle-catalogus + uurprofiel) zijn verbatim geport; warmte telt alleen mee bij echte warmtenet-levering. Niet geport: de vergelijkpijlen met de vorige run (headless is er geen vorige run) en de “custom CO₂”-toevoegingen (in de demo’s altijd leeg). Kleuren zijn het LUX-palet, in dezelfde drager-toewijzing als de sankey. | AnyLogic ChartCO2. Faithful: the month bucketing, the import-only rule and the factors (life-cycle catalogue + hourly profile) are ported verbatim; heat only counts on real district-heating delivery. Not ported: the comparison arrows with the previous run (headless there is no previous run) and the “custom CO₂” additions (always empty in the demos). Colours are the LUX palette, in the same carrier assignment as the sankey. |
| 282 | `info.energyCosts.what` | ⓘ info popovers | De energiekosten van het gebied per jaar en per maand: importkosten, exportopbrengst en het netto verschil, per energiedrager of als totaal. | The energy costs of the area per year and per month: import costs, export revenue and the net difference, per energy carrier or as a total. |
| 283 | `info.energyCosts.read` | ⓘ info popovers | Kies een drager of “Totaal”. Import kost geld (day-ahead-stroomprijs of catalogusprijs per drager, plús energiebelasting en btw); export levert de kale energieprijs op (zonder belasting en btw — zoals het origineel rekent). De lijn is het netto maandbedrag op de rechteras. | Choose a carrier or “Total”. Import costs money (day-ahead power price or catalogue price per carrier, plus energy tax and VAT); export earns the bare energy price (without tax and VAT — the way the original computes it). The line is the net monthly amount on the right axis. |
| 284 | `info.energyCosts.source` | ⓘ info popovers | AnyLogic ChartEnergyCosts. Faithful: de maandberekening is verbatim geport — energiebelasting één keer per drager uit de jaarimport (de staffel/bracket van de L4-catalogus), elektriciteit per kwartier tegen de day-ahead-prijs, btw alleen op import. De vaste belastingvermindering (€ 524,95/jaar) past het origineel nergens toe — hier dus ook niet. Kleuren zijn het LUX-palet. | AnyLogic ChartEnergyCosts. Faithful: the monthly calculation is ported verbatim — energy tax once per carrier from the year import (the bracket of the L4 catalogue), electricity per quarter-hour at the day-ahead price, VAT on import only. The fixed tax rebate (€ 524.95/year) is applied nowhere by the original — so not here either. Colours are the LUX palette. |
| 285 | `info.capexOpex.what` | ⓘ info popovers | De investerings- (CAPEX) en exploitatiekosten (OPEX) van de energie-assets in het gebied, per jaar en over de levensduur. | The investment (CAPEX) and operating (OPEX) costs of the energy assets in the area, per year and over the lifetime. |
| 286 | `info.capexOpex.read` | ⓘ info popovers | Kies een asset-type of “Totaal”. CAPEX per jaar = aanschafkosten gedeeld door de catalogus-levensduur; OPEX per jaar = onderhoud per kW plus per stuk. Bij “Totaal” rekent alles met een vaste levensduur van 20 jaar, zodat de totalen over dezelfde periode gaan — een bewuste keuze van het origineel. | Choose an asset type or “Total”. CAPEX per year = purchase cost divided by the catalogue lifetime; OPEX per year = maintenance per kW plus per unit. Under “Total” everything computes with a fixed lifetime of 20 years, so the totals run over the same period — a deliberate choice of the original. |
| 287 | `info.capexOpex.source` | ⓘ info popovers | AnyLogic ChartCAPEXAndOPEX. Faithful: de formules en de kostencatalogus (CAPEX/OPEX/levensduur per asset-type, L4.2 token-identiek aan de bron) zijn verbatim; btw wordt — net als in het origineel — niet toegepast. Geen grafiek in het origineel, alleen deze kengetallen. | AnyLogic ChartCAPEXAndOPEX. Faithful: the formulas and the cost catalogue (CAPEX/OPEX/lifetime per asset type, L4.2 token-identical to the source) are verbatim; VAT is — just as in the original — not applied. No chart in the original, only these key figures. |
| 288 | `info.connectionCosts.what` | ⓘ info popovers | De netbeheerkosten van één aansluiting per jaar: fysieke aansluiting, vast contract, transportkosten en maandpiek-kosten, volgens het ENEXIS-tariefblad 2025. | The grid-operator costs of one connection per year: physical connection, fixed contract, transport costs and monthly-peak costs, according to the ENEXIS tariff sheet 2025. |
| 289 | `info.connectionCosts.read` | ⓘ info popovers | Klik eerst een aansluiting op de kaart — deze grafiek bestaat (net als in het origineel) alleen op aansluiting-niveau. Transport rekent alleen over geleverde kWh (teruglevering is gratis transport); de piekkosten gaan over het maandmaximum van de afname. In de maandgrafiek zijn fysiek en contract het jaarbedrag gedeeld door 12. | Click a connection on the map first — this chart exists (just as in the original) only at connection level. Transport is charged over delivered kWh only (feed-in is free transport); the peak costs cover the monthly maximum of the import. In the monthly chart, physical and contract are the year amount divided by 12. |
| 290 | `info.connectionCosts.source` | ⓘ info popovers | AnyLogic ChartConnectionCosts. Faithful: de tariefmotor is de byte-identieke J_GridOperatorTariffsEnexis_2025 (L4.1); de maand-bucketing en componenten zijn verbatim. Woonwijk (LIANDER) heeft géén tariefblad — de grafiek wordt daar, exact als in het origineel, niet ondersteund. Kleuren zijn het LUX-palet. | AnyLogic ChartConnectionCosts. Faithful: the tariff engine is the byte-identical J_GridOperatorTariffsEnexis_2025 (L4.1); the month bucketing and components are verbatim. The residential area (LIANDER) has no tariff sheet — the chart is, exactly as in the original, unsupported there. Colours are the LUX palette. |
| 291 | `info.totalCosts.what` | ⓘ info popovers | Het totale kostenplaatje van één aansluiting per jaar: energiekosten + netaansluitingskosten + CAPEX & OPEX, met de verdeling als taartdiagram. | The total cost picture of one connection per year: energy costs + grid-connection costs + CAPEX & OPEX, with the split as a pie chart. |
| 292 | `info.totalCosts.read` | ⓘ info popovers | Klik eerst een aansluiting op de kaart. De drie posten zijn dezelfde berekeningen als de andere drie kosten-grafieken, maar dan voor die ene aansluiting; het taartdiagram toont hun aandeel in het totaal. | Click a connection on the map first. The three items are the same calculations as the other three cost charts, but for that one connection; the pie chart shows their share of the total. |
| 293 | `info.totalCosts.source` | ⓘ info popovers | AnyLogic ChartTotalCosts. Faithful: de sommatie (inclusief volgorde) is verbatim; vereist het ENEXIS-tariefblad, dus niet beschikbaar in de woonwijk (LIANDER) — zoals het origineel. Kleuren zijn het LUX-palet in plaats van mediumSeaGreen/deepPink/darkOrange. | AnyLogic ChartTotalCosts. Faithful: the summation (including its order) is verbatim; it needs the ENEXIS tariff sheet, so it is not available in the residential area (LIANDER) — as in the original. Colours are the LUX palette instead of mediumSeaGreen/deepPink/darkOrange. |
| 294 | `info.gto.what` | ⓘ info popovers | Hoeveel transportcapaciteit het gebied als ÉÉN groep nodig heeft (de groepstransportopgave, GTO), naast de som van de losse pieken, de gelijktijdige piek en de gecontracteerde capaciteit — voor afname en voor teruglevering. | How much transport capacity the area needs as ONE group (the group transport task, GTO), next to the sum of the individual peaks, the coincident peak and the contracted capacity — for import and for feed-in. |
| 295 | `info.gto.read` | ⓘ info popovers | De GTO is de opgave die uit de duurkromme van de groep volgt. Het verschil met “som losse pieken” is de winst door gelijktijdigheid: niet iedereen piekt op hetzelfde moment, dus de groep heeft minder aansluitvermogen nodig dan de leden bij elkaar opgeteld. | The GTO is the requirement that follows from the load-duration curve of the group. The difference with “sum of individual peaks” is the gain from coincidence: not everyone peaks at the same moment, so the group needs less connection capacity than its members added up. |
| 296 | `info.gto.source` | ⓘ info popovers | AnyLogic ChartGTO (f_setGTOBarChart_noOriginalRapidRun). Faithful: de negen getallen komen uit het /results.gto-blok van de engine, in de model-scope waarin het gebied één groep is. Er is op modelniveau geen baseline-run, dus de vergelijking met een “originele” run die het origineel dan toont, bestaat hier niet — precies het geval dat deze grafiek tekent. | AnyLogic ChartGTO (f_setGTOBarChart_noOriginalRapidRun). Faithful: the nine numbers come from the engine's /results.gto block, in the model scope where the area is one group. There is no baseline run at model level, so the comparison with an “original” run that the original then shows does not exist here — exactly the case this chart draws. |
| 297 | `info.gelijktijdigheid.what` | ⓘ info popovers | De elektriciteitsbalans over het jaar: opwek, import en export naast elkaar — hoeveel van de eigen opwek gelijktijdig in het gebied zelf terechtkomt en hoeveel het net op gaat. | The electricity balance over the year: generation, import and export side by side — how much of the own generation lands inside the area at the same moment and how much goes onto the grid. |
| 298 | `info.gelijktijdigheid.read` | ⓘ info popovers | Vergelijk de opwek-staaf met de export-staaf: wat niet geëxporteerd wordt, is in het gebied zelf gebruikt op het moment dat het werd opgewekt. Klantlevering staat getrouw op 0 — zie de bronregel hieronder. | Compare the generation bar with the export bar: what is not exported was used inside the area at the moment it was generated. Customer delivery faithfully reads 0 — see the source line below. |
| 299 | `info.gelijktijdigheid.source` | ⓘ info popovers | AnyLogic ChartGelijktijdigheid (f_setElectricityBalanceChartYear). Faithful: de vier jaartotalen en de batterij-vlag komen uit het /results.gelijktijdigheid-blok. De teller “klantlevering” vult de engine alleen in het live-stappad en nooit in de jaarloop (EnergyCoop.java:793); die 0 is bewaard brongedrag, geen ontbrekende meting. | AnyLogic ChartGelijktijdigheid (f_setElectricityBalanceChartYear). Faithful: the four year totals and the battery flag come from the /results.gelijktijdigheid block. The counter “customer delivery” is only filled by the engine on the live step path and never in the year loop (EnergyCoop.java:793); that 0 is preserved source behaviour, not a missing measurement. |
| 300 | `info.sankey.what` | ⓘ info popovers | De jaarlijkse energiestromen van bron naar verbruik per drager: zelfconsumptie, import per drager en export. | The yearly energy flows from source to consumption per carrier: self-consumption, import per carrier and export. |
| 301 | `info.sankey.read` | ⓘ info popovers | Elke band is dikte-evenredig aan de stroom in MWh. Alleen stromen boven 0,001 MWh worden getekend (dezelfde drempel als AnyLogic). | Each band is proportional in thickness to the flow in MWh. Only flows above 0.001 MWh are drawn (the same threshold as AnyLogic). |
| 302 | `info.sankey.source` | ⓘ info popovers | AnyLogic ChartSankey. Faithful: de stroom-waarden zijn exacte engine-getters met dezelfde drempel en dezelfde actieve-drager-guards. De kleuren zijn het LUX-palet (niet de oorspronkelijke AnyLogic-kleuren) — alleen de vorm/kleur is anders, de waarden zijn faithful. | AnyLogic ChartSankey. Faithful: the flow values are exact engine getters with the same threshold and the same active-carrier guards. The colours are the LUX palette (not the original AnyLogic colours) — only the shape/colour differs, the values are faithful. |
| 303 | `info.section.read` | ⓘ info popovers | Zo lees je het | How to read it |
| 304 | `info.section.source` | ⓘ info popovers | Herkomst & getrouwheid | Origin & faithfulness |
| 305 | `info.button.explain` | ⓘ info popovers | Uitleg: {title} | Explanation: {title} |
| 306 | `info.dialog.explain` | ⓘ info popovers | Uitleg {title} | Explanation {title} |
| 307 | `common.close` | App header / layers | Sluiten | Close |
| | **Shared words (A-16 sweep, 27 Jul) — months, directions, units used by several screens** | | | |
| 308 | `common.month.short.1` | Chart internals | Jan | Jan |
| 309 | `common.month.short.2` | Chart internals | Feb | Feb |
| 310 | `common.month.short.3` | Chart internals | Mrt | Mar |
| 311 | `common.month.short.4` | Chart internals | Apr | Apr |
| 312 | `common.month.short.5` | Chart internals | Mei | May |
| 313 | `common.month.short.6` | Chart internals | Jun | Jun |
| 314 | `common.month.short.7` | Chart internals | Jul | Jul |
| 315 | `common.month.short.8` | Chart internals | Aug | Aug |
| 316 | `common.month.short.9` | Chart internals | Sep | Sep |
| 317 | `common.month.short.10` | Chart internals | Okt | Oct |
| 318 | `common.month.short.11` | Chart internals | Nov | Nov |
| 319 | `common.month.short.12` | Chart internals | Dec | Dec |
| 320 | `common.month.full.1` | Chart internals | Januari | January |
| 321 | `common.month.full.2` | Chart internals | Februari | February |
| 322 | `common.month.full.3` | Chart internals | Maart | March |
| 323 | `common.month.full.4` | Chart internals | April | April |
| 324 | `common.month.full.5` | Chart internals | Mei | May |
| 325 | `common.month.full.6` | Chart internals | Juni | June |
| 326 | `common.month.full.7` | Chart internals | Juli | July |
| 327 | `common.month.full.8` | Chart internals | Augustus | August |
| 328 | `common.month.full.9` | Chart internals | September | September |
| 329 | `common.month.full.10` | Chart internals | Oktober | October |
| 330 | `common.month.full.11` | Chart internals | November | November |
| 331 | `common.month.full.12` | Chart internals | December | December |
| 332 | `common.total` | Company portal | Totaal | Total |
| 333 | `common.year` | Chart internals | Jaar | Year |
| 334 | `common.week` | Company portal | Week | Week |
| 335 | `common.day` | Chart internals | Dag | Day |
| 336 | `common.night` | Chart internals | Nacht | Night |
| 337 | `common.weekend` | Chart internals | Weekend | Weekend |
| 338 | `common.weekdays` | Chart internals | Weekdagen | Weekdays |
| 339 | `common.summerWeek` | Chart internals | Zomerweek | Summer week |
| 340 | `common.winterWeek` | Chart internals | Winterweek | Winter week |
| 341 | `common.period` | Company portal | Periode | Period |
| 342 | `common.connection` | App header / layers | Aansluiting | Grid connection |
| 343 | `common.production` | App header / layers | Productie | Production |
| 344 | `common.consumption` | App header / layers | Verbruik | Consumption |
| 345 | `common.generation` | Chart internals | Opwek | Generation |
| 346 | `common.import` | App header / layers | Import | Import |
| 347 | `common.export` | App header / layers | Export | Export |
| 348 | `common.offtake` | Chart internals | afname | import |
| 349 | `common.feedin` | Chart internals | teruglevering | feed-in |
| 350 | `common.peakOfftake` | App header / layers | Piek afname | Peak import |
| 351 | `common.peakFeedin` | Company portal | Piek teruglevering | Peak feed-in |
| 352 | `common.estimated` | Grid-load heatmap | geschat | estimated |
| 353 | `common.lifetime` | Company portal | Levensduur | Lifetime |
| 354 | `common.view` | Results panel | Weergave | View |
| 355 | `common.scale` | Results panel | Schaal | Scale |
| 356 | `common.gridConnectionCosts` | Chart internals | Netaansluitingskosten | Grid connection costs |
| 357 | `common.totalCosts` | Company portal | Totale kosten | Total costs |
| 358 | `common.yearOverview` | Results panel | Jaar overzicht | Year overview |
| 359 | `common.electricityOnly` | Results panel | Alleen elektriciteit | Electricity only |
| 360 | `common.allCarriers` | Results panel | Alle energiedragers | All energy carriers |
| | **Energy carriers — f_getECName (UI_Results/Functions.java r.289-306), Dutch verbatim** | | | |
| 361 | `carrier.electricity` | Chart internals | Elektriciteit | Electricity |
| 362 | `carrier.heat` | Chart internals | Warmte | Heat |
| 363 | `carrier.gas` | Chart internals | Gas | Gas |
| 364 | `carrier.fuel` | Chart internals | Diesel & Benzine | Diesel & petrol |
| 365 | `carrier.hydrogen` | Chart internals | Waterstof | Hydrogen |
| 366 | `carrier.ironPowder` | Chart internals | IJzerpoeder | Iron powder |
| | **Asset names — f_getAssetName (UI_Results/Functions.java r.1024-1059), Dutch verbatim** | | | |
| 367 | `asset.storageElectric` | Chart internals | Batterij | Battery |
| 368 | `asset.photovoltaic` | Chart internals | PV | PV |
| 369 | `asset.heatPumpAir` | Chart internals | Warmtepomp | Heat pump |
| 370 | `asset.photothermal` | Chart internals | PT-Panelen | Solar thermal panels |
| 371 | `asset.windmill` | Chart internals | Windturbine | Wind turbine |
| 372 | `asset.electrolyser` | Chart internals | Electrolyser | Electrolyser |
| 373 | `asset.hydrogenStorage` | Chart internals | Waterstof tank | Hydrogen tank |
| 374 | `asset.fuelCell` | Chart internals | Fuelcell | Fuel cell |
| 375 | `asset.dieselGenerator` | Chart internals | Diesel generator | Diesel generator |
| 376 | `asset.methaneGenerator` | Chart internals | Gas generator | Gas generator |
| 377 | `asset.gasBurner` | Chart internals | Gasbrander | Gas burner |
| 378 | `asset.electricVehicle` | Chart internals | Elektrische autos | Electric cars |
| 379 | `asset.electricVan` | Chart internals | Elektrische busjes | Electric vans |
| 380 | `asset.electricTruck` | Chart internals | Elektrische trucks | Electric trucks |
| 381 | `asset.hydrogenTruck` | Chart internals | Waterstof trucks | Hydrogen trucks |
| | **Asset-flow labels — lm_assetFlowLabels (UI_Results/AOC.UI_Results.xml r.27-43), Dutch verbatim** | | | |
| 382 | `flow.fixedConsumptionElectric` | Chart internals | Elektr. behoefte basis | Electr. base demand |
| 383 | `flow.batteriesCharging` | Chart internals | Opladen batterijen | Battery charging |
| 384 | `flow.batteriesDischarging` | Chart internals | Ontladen batterijen | Battery discharging |
| 385 | `flow.chpProductionElectric` | Chart internals | Elektr. opwek WKK | Electr. generation CHP |
| 386 | `flow.districtHeatDelivery` | Chart internals | Warmte uit warmtenet | Heat from district heating |
| 387 | `flow.electricHob` | Chart internals | Elektrisch koken | Electric cooking |
| 388 | `flow.electrolyserConsumption` | Chart internals | Elektr. behoefte elektrolysers | Electr. demand electrolysers |
| 389 | `flow.evCharging` | Chart internals | Opladen EVs | EV charging |
| 390 | `flow.heatPumpConsumption` | Chart internals | Elektr. behoefte warmte | Electr. demand heating |
| 391 | `flow.ptProductionHeat` | Chart internals | Warmte zonnecollectoren | Heat from solar collectors |
| 392 | `flow.pvProductionElectric` | Chart internals | Opwek zonne-energie | Solar generation |
| 393 | `flow.v2g` | Chart internals | Vehicle to Grid | Vehicle to grid |
| 394 | `flow.windProductionElectric` | Chart internals | Opwek wind | Wind generation |
| 395 | `flow.airConditioners` | Chart internals | Elektr. behoefte Airco's | Electr. demand air conditioning |
| 396 | `flow.dieselGeneratorElectric` | Chart internals | Elektr. opwek diesel gen. | Electr. generation diesel gen. |
| 397 | `flow.methaneGeneratorElectric` | Chart internals | Elektr. opwek gas gen. | Electr. generation gas gen. |
| 398 | `flow.hydrogenFuelCellElectric` | Chart internals | Elektr. opwek H2 fuelcell | Electr. generation H2 fuel cell |
| 399 | `flow.hydrogenForTransport` | Chart internals | Waterstof voor transport | Hydrogen for transport |
| 400 | `flow.petroleumForTransport` | Chart internals | Brandstof voor transport | Fuel for transport |
| | **Chart internals — series names, axis names, capacity markers, tooltips (lib/charts.ts)** | | | |
| 401 | `chart.cap.delivery` | Chart internals | cap afname {kW} kW | import cap {kW} kW |
| 402 | `chart.cap.deliveryEst` | Chart internals | geschat cap afname {kW} kW | estimated import cap {kW} kW |
| 403 | `chart.cap.feedin` | Chart internals | cap teruglev. {kW} kW | feed-in cap {kW} kW |
| 404 | `chart.cap.feedinEst` | Chart internals | geschat cap teruglev. {kW} kW | estimated feed-in cap {kW} kW |
| 405 | `chart.balans.tooltip` | Chart internals | dag {day}, {time}<br/>{kW} kW ({dir}) | day {day}, {time}<br/>{kW} kW ({dir}) |
| 406 | `chart.series.production` | Chart internals | productie | production |
| 407 | `chart.series.consumption` | Chart internals | verbruik | consumption |
| 408 | `chart.sankey.ownGeneration` | Results panel | eigen opwek | own generation |
| 409 | `chart.sankey.consumption` | Chart internals | verbruik | consumption |
| 410 | `chart.sankey.importElectricity` | Chart internals | import stroom | import electricity |
| 411 | `chart.sankey.importGas` | Chart internals | import gas | import gas |
| 412 | `chart.sankey.importFuel` | Chart internals | import brandstof | import fuel |
| 413 | `chart.sankey.importHeatNet` | Chart internals | import warmtenet | import district heat |
| 414 | `chart.sankey.importHydrogen` | Chart internals | import waterstof | import hydrogen |
| 415 | `chart.sankey.exportElectricity` | Chart internals | export stroom | export electricity |
| 416 | `chart.sankey.exportHydrogen` | Chart internals | export waterstof | export hydrogen |
| 417 | `chart.ldc.summerWeek` | Chart internals | week laagste afname | week of lowest import |
| 418 | `chart.ldc.winterWeek` | Chart internals | week hoogste afname | week of highest import |
| 419 | `chart.ldc.year` | Chart internals | belasting jaar | load over the year |
| 420 | `chart.ldc.capDelivery` | Chart internals | afname {kW} kW | import {kW} kW |
| 421 | `chart.ldc.capDeliveryEst` | Chart internals | geschat afname {kW} kW | estimated import {kW} kW |
| 422 | `chart.ldc.capFeedin` | Chart internals | teruglev. {kW} kW | feed-in {kW} kW |
| 423 | `chart.ldc.capFeedinEst` | Chart internals | geschat teruglev. {kW} kW | estimated feed-in {kW} kW |
| 424 | `chart.ldc.axisDuration` | Chart internals | duur | duration |
| 425 | `chart.ldc.tooltipDuration` | Chart internals | {hours} onder deze belasting | {hours} under this load |
| 426 | `chart.ldc.hourSuffix` | Chart internals | u | h |
| 427 | `chart.batteries.soc` | Chart internals | Batterij SOC | Battery SOC |
| 428 | `chart.batteries.peakDelivery` | Chart internals | Piek leveringscapaciteit | Peak delivery capacity |
| 429 | `chart.batteries.peakDeliveryEst` | Chart internals | Geschatte piek leveringscapaciteit | Estimated peak delivery capacity |
| 430 | `chart.batteries.peakFeedin` | Chart internals | Piek terugleveringscapaciteit | Peak feed-in capacity |
| 431 | `chart.batteries.peakFeedinEst` | Chart internals | Geschatte piek terugleveringscapaciteit | Estimated peak feed-in capacity |
| 432 | `chart.batteries.netPower` | Chart internals | Netto vermogen | Net power |
| 433 | `chart.axis.netEur` | Chart internals | € netto | € net |
| 434 | `chart.series.netEnergyCosts` | Chart internals | Netto energiekosten | Net energy costs |
| 435 | `chart.connCosts.physical` | Chart internals | Fysieke aansluitings kosten | Physical connection costs |
| 436 | `chart.connCosts.fixedContract` | Chart internals | Vaste contract kosten | Fixed contract costs |
| 437 | `chart.connCosts.transport` | Chart internals | Transport kosten | Transport costs |
| 438 | `chart.connCosts.monthlyPeak` | Chart internals | Maandelijkse piek kosten | Monthly peak costs |
| 439 | `chart.pie.tooltip` | Chart internals | {name}: € {value} /jaar ({pct}%) | {name}: € {value} /year ({pct}%) |
| 440 | `chart.axis.mwhPerYear` | Chart internals | MWh/jaar | MWh/year |
| 441 | `chart.series.supply` | Chart internals | opwek/teruglevering | generation/feed-in |
| 442 | `chart.gto.group` | Chart internals | GTO (groep) | GTO (group) |
| 443 | `chart.gto.sumIndividual` | Chart internals | Som losse pieken | Sum of individual peaks |
| 444 | `chart.gto.coincidentPeak` | Chart internals | Gelijktijdige piek | Coincident peak |
| 445 | `chart.gto.contracted` | Chart internals | Gecontracteerd | Contracted |
| 446 | `chart.gelijk.customerDelivery` | Chart internals | Klantlevering | Customer delivery |
| | **Period buckets on the Totalen bars (lib/charts.ts periodBuckets)** | | | |
| 447 | `period.year.note` | Chart internals | het hele doorgerekende jaar | the whole computed year |
| 448 | `period.summerWeek.note` | Chart internals | de week rond de hoogste invoeding (zelfde week als Netbelasting > Per seizoen) | the week around the highest feed-in (the same week as Grid load > Per season) |
| 449 | `period.winterWeek.note` | Chart internals | de week rond de hoogste afname (zelfde week als Netbelasting > Per seizoen) | the week around the highest import (the same week as Grid load > Per season) |
| 450 | `period.day.note` | Chart internals | elke dag van 06:15 t/m 18:00 | every day from 06:15 to 18:00 |
| 451 | `period.night.note` | Chart internals | elke dag van 18:15 t/m 06:00 | every day from 18:15 to 06:00 |
| 452 | `period.weekdays.note` | Chart internals | maandag t/m vrijdag | Monday to Friday |
| 453 | `period.weekend.note` | Chart internals | zaterdag en zondag | Saturday and Sunday |
| 454 | `chart.totalCosts.energy` | Chart internals | Energiekosten | Energy costs |
| 455 | `results.co2.contextAll` | Results panel | alle dragers, door import | all carriers, through import |
| 456 | `results.co2.contextCarrier` | Results panel | {carrier}, door import | {carrier}, through import |
| | **Results panel — radio chains, banners, captions, KPI cards (A-16 sweep, 27 Jul)** | | | |
| 457 | `results.balans.mode.year` | Results panel | Jaar | Year |
| 458 | `results.balans.mode.month` | Results panel | Maand | Month |
| 459 | `results.balans.periodGroup` | Results panel | Balans-periode | Balance period |
| 460 | `results.prof.group.period` | Results panel | Periode | Period |
| 461 | `results.prof.group.carrier` | Results panel | Energiedrager | Energy carrier |
| 462 | `results.prof.group.resolution` | Results panel | Resolutie | Resolution |
| 463 | `results.prof.group.whichDay` | Results panel | Welke dag | Which day |
| 464 | `results.prof.period.live` | Results panel | Live simulatie | Live simulation |
| 465 | `results.prof.period.highest` | Results panel | Hoogste afname | Highest import |
| 466 | `results.prof.period.lowest` | Results panel | Laagste afname | Lowest import |
| 467 | `results.prof.carrier.net` | Results panel | Netto balans | Net balance |
| 468 | `results.prof.day` | Results panel | Dag {n} | Day {n} |
| 469 | `results.prof.hourOfYear` | Results panel | uur {h} van het jaar | hour {h} of the year |
| 470 | `results.tot.period.summerWinter` | Results panel | Zomer / Winter week | Summer / Winter week |
| 471 | `results.tot.period.dayNight` | Results panel | Dag / Nacht | Day / Night |
| 472 | `results.tot.period.weekWeekend` | Results panel | Week / Weekend | Week / Weekend |
| 473 | `results.net.view.season` | Results panel | Per seizoen | Per season |
| 474 | `results.net.view.dayNight` | Results panel | Dag / nacht | Day / night |
| 475 | `results.net.view.weekWeekend` | Results panel | Week / weekend | Week / weekend |
| 476 | `results.bat.mode.winterWeek` | Results panel | Winterweek | Winter week |
| 477 | `results.bat.mode.summerWeek` | Results panel | Zomerweek | Summer week |
| 478 | `results.banner.simulating` | Results panel | Jaar wordt gesimuleerd - {status} | Year is being simulated - {status} |
| 479 | `results.banner.clickToRun` | Results panel | Klik hier om een jaar door te rekenen en meer resultaten te bekijken. | Click here to compute a year and see more results. |
| 480 | `results.banner.clickToRunNote` | Results panel | Kies links een scenario en zet de schuiven; er rekent niets vanzelf — deze knop start de berekening. | Pick a scenario on the left and set the sliders; nothing runs by itself — this button starts the run. |
| 481 | `results.stale.body` | Results panel | {n} instelling(en) veranderd sinds de laatste berekening. Wat je hieronder ziet hoort nog bij de vorige. | {n} setting(s) changed since the last run. What you see below still belongs to the previous one. |
| 482 | `results.stale.tag` | Results panel | verouderd | out of date |
| 483 | `results.stale.changed` | Left rail (sliders) | gewijzigd | changed |
| 484 | `results.stale.discard` | Results panel | Zet alles terug | Put everything back |
| 485 | `results.stale.runTitle` | Results panel | Reken het jaar opnieuw door met de instellingen die nu links staan | Compute the year again with the settings now on the left |
| 486 | `results.stale.runFirstTitle` | Results panel | Reken het jaar door met de instellingen die nu links staan | Compute the year with the settings now on the left |
| 487 | `results.stale.run` | Results panel | Reken het jaar door | Compute the year |
| 488 | `results.stale.runFailed` | Results panel | De berekening is mislukt. Je instellingen staan er nog | The run failed. Your settings are still there |
| 489 | `results.stale.dismissError` | Results panel | Melding sluiten | Dismiss |
| 490 | `results.stale.announceRunning` | Results panel | Het jaar wordt doorgerekend — dit duurt ongeveer 11 seconden. | Computing the year — this takes about 11 seconds. |
| 491 | `results.stale.announceDone` | Results panel | De berekening is klaar. De resultaten hieronder horen weer bij de instellingen. | The run has finished. The results below match the settings again. |
| 492 | `results.stale.mapNote` | Map | de kaart kleurt de vorige berekening | the map is coloured by the previous run |
| 493 | `results.stale.liveNote` | Results panel | Deze animatie loopt door, maar speelt de vorige berekening af: het is een cursor over een al doorgerekend jaar, geen simulatie die meerekent. | This animation keeps running, but plays back the previous run: it is a cursor over an already-computed year, not a simulation that recalculates. |
| 494 | `results.notHonoured.title` | Results panel | De rekenmachine kon niet alles overnemen | The engine could not use everything you set |
| 495 | `results.notHonoured.row` | Results panel | {label}: je vroeg {asked}, de berekening gebruikte {got}. | {label}: you asked for {asked}, the run used {got}. |
| 496 | `results.notHonoured.note` | Results panel | De uitkomsten hieronder zijn met die waarden gerekend. | The results below were computed with those values. |
| 497 | `results.notHonoured.announce` | Results panel | De berekening is klaar. {n} instelling(en) zijn met een andere waarde gerekend dan je had gezet. | The run has finished. {n} setting(s) were computed with a different value than you set. |
| 498 | `results.refresh.title` | Results panel | De berekening is gelukt, maar het scherm kon zichzelf niet bijwerken | The run went through, but the screen could not refresh itself |
| 499 | `results.refresh.body` | Results panel | Je instellingen zijn doorgerekend en staan nu in de rekenmachine. Wat de bediening links laat zien, klopt misschien niet meer. Laad het scherm opnieuw om alles weer gelijk te trekken. | Your settings were computed and are now in the engine. What the controls on the left show may no longer match. Reload the screen to bring them back together. |
| 500 | `results.refresh.reload` | Results panel | Laad het scherm opnieuw | Reload the screen |
| 501 | `results.refresh.announce` | Results panel | De berekening is gelukt, maar het scherm kon zichzelf niet bijwerken. Laad het scherm opnieuw. | The run went through, but the screen could not refresh itself. Reload the screen. |
| 502 | `results.radioarea.empty` | Results panel | Geen extra keuzes voor deze weergave. | No extra choices for this view. |
| 503 | `results.kpi.hide` | Results panel | Kerngetallen verbergen | Hide key figures |
| 504 | `results.kpi.show` | Results panel | Kerngetallen tonen | Show key figures |
| 505 | `results.export.tableCsv` | Results panel | Download de (gefilterde) tabel als CSV | Download the (filtered) table as CSV |
| 506 | `results.export.quarterCsv` | Results panel | Download de 35.040 kwartierwaarden als CSV | Download the 35,040 quarter-hour values as CSV |
| 507 | `results.export.monthCsv` | Results panel | Download de maandtotalen als CSV | Download the monthly totals as CSV |
| 508 | `results.balans.perQuarter` | Results panel | Per kwartier (35.040 stappen). | Per quarter-hour (35,040 steps). |
| 509 | `results.balans.perMonth` | Results panel | Per maand (MWh): | Per month (MWh): |
| 510 | `results.key.belowZero` | Results panel | Onder nul = teruglevering | Below zero = feed-in |
| 511 | `results.key.aboveZero` | Results panel | boven nul = afname | above zero = import |
| 512 | `results.key.feedin` | Results panel | teruglevering | feed-in |
| 513 | `results.key.offtake` | Results panel | afname | import |
| 514 | `results.key.vs` | Results panel | vs. | vs. |
| 515 | `results.prof.summerDay` | Results panel | Zomerweek, dag {n} — netto balans per kwartier | Summer week, day {n} — net balance per quarter-hour |
| 516 | `results.prof.winterDay` | Results panel | Winterweek, dag {n} — netto balans per kwartier | Winter week, day {n} — net balance per quarter-hour |
| 517 | `results.prof.weekWinter` | Results panel | winterweek (hoogste afname) | winter week (highest import) |
| 518 | `results.prof.weekSummerFeedin` | Results panel | zomerweek (hoogste invoeding) | summer week (highest feed-in) |
| 519 | `results.prof.weekSummerLowest` | Results panel | zomerweek (laagste afname) | summer week (lowest import) |
| 520 | `results.prof.netDayCaption` | Results panel | Netto elektriciteitsbalans — {week}, dag {n}, per kwartier | Net electricity balance — {week}, day {n}, per quarter-hour |
| 521 | `results.prof.netYearCaption` | Results panel | Netto elektriciteitsbalans over het jaar, per kwartier. | Net electricity balance over the year, per quarter-hour. |
| 522 | `results.prof.summerDayPC` | Results panel | Zomerweek, dag {n} — productie (—) vs. verbruik (- -). | Summer week, day {n} — production (—) vs. consumption (- -). |
| 523 | `results.prof.winterDayPC` | Results panel | Winterweek, dag {n} — productie (—) vs. verbruik (- -). | Winter week, day {n} — production (—) vs. consumption (- -). |
| 524 | `results.prof.summerWeekPC` | Company portal | Zomerweek — productie (—) vs. verbruik (- -). | Summer week — production (—) vs. consumption (- -). |
| 525 | `results.prof.winterWeekPC` | Company portal | Winterweek — productie (—) vs. verbruik (- -). | Winter week — production (—) vs. consumption (- -). |
| 526 | `results.prof.dayName` | Results panel | {week}, dag {n} | {week}, day {n} |
| 527 | `results.prof.consumptionCaption` | Results panel | Consumptie — {what}, per kwartier (streeplijn). | Consumption — {what}, per quarter-hour (dashed line). |
| 528 | `results.prof.productionCaption` | Results panel | Productie — {what}, per kwartier (doorgetrokken lijn). | Production — {what}, per quarter-hour (solid line). |
| 529 | `results.apparaten.emptyTitle` | Results panel | Geen apparaat-uitsplitsing voor dit scenario. | No device breakdown for this scenario. |
| 530 | `results.apparaten.emptyNote` | Results panel | Er zijn geen actieve elektrische apparaatstromen om uit te splitsen (of dit is een oudere engine-snapshot zonder apparaatgegevens). | There are no active electrical device flows to break down (or this is an older engine snapshot without device data). |
| 531 | `results.apparaten.caption1` | Results panel | Jaartotaal per apparaat (MWh): | Year total per device (MWh): |
| 532 | `results.apparaten.caption2` | Results panel | en | and |
| 533 | `results.apparaten.caption3` | Results panel | , uitgesplitst uit de elektriciteitsstromen. | , broken out of the electricity flows. |
| 534 | `results.tot.legendEmpty` | Results panel | geen {dir} voor deze drager | no {dir} for this carrier |
| 535 | `results.tot.hours` | Results panel | {n} uur | {n} hours |
| 536 | `results.tot.shareNote` | Results panel | Elektriciteit; de percentages zijn het aandeel van de jaarimport resp. -export. | Electricity; the percentages are the share of the year import and year export respectively. |
| 537 | `results.tot.checkPrefix` | Results panel | Controle: de groepen samen dekken | Check: the groups together cover |
| 538 | `results.tot.checkImport` | Results panel | {pct} % van de jaarimport | {pct} % of the year import |
| 539 | `results.tot.checkExport` | Results panel | {pct} % van de jaarexport | {pct} % of the year export |
| 540 | `results.tot.checkAnd` | Results panel | en | and |
| 541 | `results.tot.noExport` | Results panel | Dit gebied exporteert dit jaar geen elektriciteit. | This area exports no electricity this year. |
| 542 | `results.tot.tableSameYear` | Results panel | Per aansluiting, over hetzelfde jaar: | Per grid connection, over the same year: |
| 543 | `results.tot.tableWholeYear` | Results panel | Per aansluiting, over het hele jaar (deze tabel splitst niet): | Per grid connection, over the whole year (this table does not split): |
| 544 | `results.gc.filterPlaceholder` | Results panel | Filter op naam of type… | Filter by name or type… |
| 545 | `results.gc.filterLabel` | Results panel | Filter aansluitingen | Filter grid connections |
| 546 | `results.gc.col.produced` | Results panel | Geprod. | Prod. |
| 547 | `results.gc.col.type` | Results panel | Type | Type |
| 548 | `results.gc.col.productionMWh` | Results panel | Productie (MWh) | Production (MWh) |
| 549 | `results.gc.col.consumptionMWh` | Results panel | Verbruik (MWh) | Consumption (MWh) |
| 550 | `results.gc.col.importMWh` | Results panel | Import (MWh) | Import (MWh) |
| 551 | `results.gc.col.exportMWh` | Results panel | Export (MWh) | Export (MWh) |
| 552 | `results.gc.col.peakFeedinKW` | Results panel | Piek teruglevering (kW) | Peak feed-in (kW) |
| 553 | `results.gc.col.peakDeliveryKW` | Results panel | Piek afname (kW) | Peak import (kW) |
| 554 | `results.gc.noRows` | Results panel | Geen aansluitingen voor “{q}”. | No grid connections for “{q}”. |
| 555 | `results.sankey.caption1` | Results panel | Jaarstromen (MWh): | Year flows (MWh): |
| 556 | `results.sankey.caption2` | Results panel | → verbruik (zelfconsumptie), import per drager → verbruik, en | → consumption (self-consumption), import per carrier → consumption, and |
| 557 | `results.net.wholeArea` | Results panel | het hele gebied | the whole area |
| 558 | `results.net.sortedCaption` | Results panel | Gesorteerd van piekafname (links) naar piekteruglevering (rechts). | Sorted from peak import (left) to peak feed-in (right). |
| 559 | `results.net.maxOfftake` | Results panel | Max. afname | Max. import |
| 560 | `results.net.maxDelivery` | Results panel | Max levering | Max delivery |
| 561 | `results.bat.emptyTitle` | Results panel | Geen batterijcapaciteit in dit scenario. | No battery capacity in this scenario. |
| 562 | `results.bat.emptyNote` | Results panel | Kies een scenario met batterijen (bv. “2030: Oplossing” of “Buurtbatterij”) om laadtoestand, cycli en levensduur te zien. | Pick a scenario with batteries (e.g. “2030: Solution” or “Neighbourhood battery”) to see state of charge, cycles and lifetime. |
| 563 | `results.bat.capacity` | Results panel | Batterijcapaciteit | Battery capacity |
| 564 | `results.bat.cycles` | Results panel | Cycli | Cycles |
| 565 | `results.bat.overYear` | Results panel | over het jaar | over the year |
| 566 | `results.bat.inSummerPeakWeek` | Results panel | in de zomerpiekweek | in the summer peak week |
| 567 | `results.bat.inWinterPeakWeek` | Results panel | in de winterpiekweek | in the winter peak week |
| 568 | `results.bat.lifetimeContext` | Results panel | rainflow-schatting (li-ion) | rainflow estimate (li-ion) |
| 569 | `results.bat.socCaption` | Results panel | Laadtoestand (SOC) van alle batterijen samen, over het jaar. | State of charge (SOC) of all batteries together, over the year. |
| 570 | `results.bat.fixedWeek` | Results panel | Vaste representatieve week. | Fixed representative week. |
| 571 | `results.bat.periodGroup` | Results panel | Periode batterijen | Battery period |
| 572 | `results.bat.weekLoadCaption` | Results panel | Netto belasting net in dezelfde week, met de capaciteitsgrens (gestreept = geschat). | Net grid load in the same week, with the capacity limit (dashed = estimated). |
| 573 | `results.bat.yearLoadNote` | Results panel | De netto jaarbelasting staat in de kaart “Netto elektriciteitsbalans (jaar)”. | The net year load is on the card “Net electricity balance (year)”. |
| 574 | `results.co2.emptyTitle` | Results panel | Geen actieve energiedragers met import in dit scenario. | No active energy carriers with import in this scenario. |
| 575 | `results.co2.kpiLabel` | Results panel | CO₂-uitstoot | CO₂ emissions |
| 576 | `results.co2.carrierGroup` | Results panel | Energiedrager | Energy carrier |
| 577 | `results.co2.showPie` | Results panel | Totaal verdeling | Total distribution |
| 578 | `results.co2.showMonthly` | Results panel | Maandelijkse verdeling | Monthly distribution |
| 579 | `results.co2.monthlyCaption` | Results panel | CO₂-uitstoot per maand (ton), door energie-import{suffix}. | CO₂ emissions per month (tonnes), from energy import{suffix}. |
| 580 | `results.co2.allCarriersSuffix` | Results panel | ␣van alle dragers | ␣of all carriers |
| 581 | `results.co2.pieCaption` | Results panel | Verdeling van de jaaruitstoot over de dragers (ton). | Distribution of the year emissions across the carriers (tonnes). |
| 582 | `results.costs.noCarrierData` | Results panel | Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve dragers). | No cost data in this payload (older engine snapshot or no active carriers). |
| 583 | `results.costs.noAssetData` | Results panel | Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve assets). | No cost data in this payload (older engine snapshot or no active assets). |
| 584 | `results.costs.importCosts` | Company portal | Importkosten | Import costs |
| 585 | `results.costs.importContext` | Results panel | incl. energiebelasting + btw | incl. energy tax + VAT |
| 586 | `results.costs.exportRevenue` | Results panel | Exportopbrengst | Export revenue |
| 587 | `results.costs.exportContext` | Results panel | excl. belasting/btw | excl. tax/VAT |
| 588 | `results.costs.netEnergy` | Results panel | Netto energiekosten | Net energy costs |
| 589 | `results.costs.netContext` | Results panel | import − export, per jaar | import − export, per year |
| 590 | `results.costs.carrierGroup` | Results panel | Energiedrager kosten | Energy carrier costs |
| 591 | `results.costs.monthlyCaption` | Results panel | Per maand: importkosten en exportopbrengst (staafjes, linkeras) en de netto energiekosten (lijn, rechteras). | Per month: import costs and export revenue (bars, left axis) and the net energy costs (line, right axis). |
| 592 | `results.capex.configure` | Company portal | Klik hier om de CAPEX en OPEX berekening te configureren | Click here to configure the CAPEX and OPEX calculation |
| 593 | `results.capex.filterNote` | Results panel | {on} van de {total} assets van deze doorrekening {verb} mee in het totaal; {off} {verb2} uitgevinkt in het configuratiescherm. | {on} of the {total} assets of this run {verb} towards the total; {off} {verb2} unticked in the configuration dialog. |
| 594 | `results.capex.verbCounts` | Company portal | telt | counts |
| 595 | `results.capex.verbCountsPlural` | Company portal | tellen | count |
| 596 | `results.capex.verbStands` | Company portal | staat | is |
| 597 | `results.capex.verbStandsPlural` | Company portal | staan | are |
| 598 | `results.capex.assetGroup` | Results panel | Asset-type | Asset type |
| 599 | `results.capex.lifetime` | Results panel | Geschatte levensduur | Estimated lifetime |
| 600 | `results.capex.lifetimeTotal` | Results panel | vast 20 jaar voor het totaal | fixed 20 years for the total |
| 601 | `results.capex.lifetimeCatalogue` | Results panel | catalogus per asset-type | catalogue per asset type |
| 602 | `results.capex.overLifetime` | Results panel | {eur} over de levensduur | {eur} over the lifetime |
| 603 | `results.unit.year` | Company portal | jaar | years |
| 604 | `results.unit.perYear` | Company portal | /jaar | /year |
| 605 | `results.gto.empty` | Results panel | Geen GTO-blok in deze payload (oudere engine-snapshot). | No GTO block in this payload (older engine snapshot). |
| 606 | `results.gto.delivery` | Results panel | GTO afname | GTO import |
| 607 | `results.gto.deliveryContext` | Results panel | groepsopgave uit de duurkromme | group requirement from the load-duration curve |
| 608 | `results.gto.members` | Results panel | {n} aansluitingen | {n} grid connections |
| 609 | `results.gto.saving` | Results panel | Winst door gelijktijdigheid | Gain from coincidence |
| 610 | `results.gto.savingContext` | Results panel | {pct} % minder dan de som van de losse pieken | {pct} % less than the sum of the individual peaks |
| 611 | `results.gelijk.empty` | Results panel | Geen gelijktijdigheid-blok in deze payload (oudere engine-snapshot). | No coincidence block in this payload (older engine snapshot). |
| 612 | `results.gelijk.note` | Results panel | Klantlevering is hier getrouw 0: de engine vult die teller alleen in het live-stappad, nooit in de jaarloop (EnergyCoop.java:793). Dat is bewaard gedrag van de bron, geen ontbrekende meting. | Customer delivery is faithfully 0 here: the engine only fills that counter on the live step path, never in the year loop (EnergyCoop.java:793). That is preserved source behaviour, not a missing measurement. |
| 613 | `results.gelijk.battery` | Results panel | Er is een batterij actief in dit scenario. | A battery is active in this scenario. |
| 614 | `results.conn.noTariffsTitle` | Results panel | Geen nettarieven voor de netbeheerder van dit gebied. | No grid tariffs for the grid operator of this area. |
| 615 | `results.conn.noTariffsNote` | Results panel | Het tariefblad bestaat alleen voor ENEXIS (bedrijventerrein); voor deze netbeheerder wordt de grafiek — net als in het origineel — niet ondersteund. | The tariff sheet exists only for ENEXIS (business park); for this grid operator the chart is — just as in the original — not supported. |
| 616 | `results.conn.needGcTitle` | Results panel | Deze grafiek is alleen beschikbaar voor: één aansluiting. | This chart is available only for: one grid connection. |
| 617 | `results.conn.needGcNote` | Results panel | Klik een pand/aansluiting op de kaart om de {what} ervan te zien. | Click a building/connection on the map to see its {what}. |
| 618 | `results.conn.whatTotal` | Results panel | totale kosten | total costs |
| 619 | `results.conn.whatConnection` | Results panel | aansluitkosten | connection costs |
| 620 | `results.conn.notAGc` | Results panel | “{id}” is geen aansluiting met engine-resultaten (pand zonder eigen aansluiting). Kies een ander pand op de kaart. | “{id}” is not a grid connection with engine results (a building without its own connection). Pick another building on the map. |
| 621 | `results.conn.loading` | Results panel | Kosten voor “{id}” laden… | Loading costs for “{id}”… |
| 622 | `results.conn.loadError` | Results panel | Kon de aansluitingsdetails niet laden ({err}). | Could not load the connection details ({err}). |
| 623 | `results.conn.noResults` | Results panel | Geen kostenresultaten voor “{id}” (inactieve aansluiting of geen elektriciteitsbalans). | No cost results for “{id}” (inactive connection or no electricity balance). |
| 624 | `results.conn.gcLabel` | Results panel | Aansluiting: | Grid connection: |
| 625 | `results.conn.physical` | Company portal | Fysieke aansluiting | Physical connection |
| 626 | `results.conn.fixedContract` | Company portal | Vast contract | Fixed contract |
| 627 | `results.conn.transport` | Company portal | Transport | Transport |
| 628 | `results.conn.transportContext` | Company portal | alleen over levering | over delivery only |
| 629 | `results.conn.monthlyPeaks` | Company portal | Maandpieken | Monthly peaks |
| 630 | `results.conn.monthlyCaption` | Company portal | Per maand, gestapeld: fysiek + contract (jaarbedrag/12), transport en maandpiek. | Per month, stacked: physical + contract (year amount/12), transport and monthly peak. |
| | **Netbelasting heatmap — scale pills, provenance lines, legend bands (A-16 sweep, 27 Jul)** | | | |
| 631 | `heat.scale.max` | Grid-load heatmap | Max waarde | Max value |
| 632 | `heat.scale.netcap` | Grid-load heatmap | Netcapaciteit | Grid capacity |
| 633 | `heat.scale.huis` | Grid-load heatmap | 5 kW huis | 5 kW home |
| 634 | `heat.prov.huis` | Grid-load heatmap | 100 % = 5 kW, de aansluiting van één huis. Vaste waarde uit de bron (f_makeHeatmapTrafo r.588), geen meting. | 100 % = 5 kW, the connection of a single home. A fixed value from the source (f_makeHeatmapTrafo r.588), not a measurement. |
| 635 | `heat.blocked.netcap` | Grid-load heatmap | De engine geeft voor deze selectie geen gecontracteerde afnamecapaciteit, en zonder die noemer is er geen schaal. Er wordt geen getal aangenomen om het raster te kunnen vullen. | The engine gives no contracted import capacity for this selection, and without that denominator there is no scale. No number is assumed just to fill the grid. |
| 636 | `heat.prov.netcapKnown` | Grid-load heatmap | 100 % = {cap} gecontracteerde afnamecapaciteit, zoals de engine die voor deze selectie meldt. | 100 % = {cap} contracted import capacity, as the engine reports it for this selection. |
| 637 | `heat.prov.netcapEstimated` | Grid-load heatmap | 100 % = {cap} gecontracteerde afnamecapaciteit. De engine markeert dit getal als NIET gemeten (deliveryCapacityKnown = false): het is een aanname, en de vakjes erven die onzekerheid. | 100 % = {cap} contracted import capacity. The engine marks this number as NOT measured (deliveryCapacityKnown = false): it is an assumption, and the cells inherit that uncertainty. |
| 638 | `heat.how.fromCurve` | Grid-load heatmap | de piekafname en piekteruglevering van de belastingduurkromme, precies de twee getallen waar het origineel deze schaal ook uit haalt | the peak import and peak feed-in of the load-duration curve, exactly the two numbers the original takes this scale from as well |
| 639 | `heat.how.fromGrid` | Grid-load heatmap | de grootste absolute waarde in het raster zelf (netLoad ontbreekt in deze payload) | the largest absolute value in the grid itself (netLoad is missing from this payload) |
| 640 | `heat.blocked.allZero` | Grid-load heatmap | De reeks is overal nul, dus er is geen grootste waarde om op te schalen. | The series is zero everywhere, so there is no largest value to scale to. |
| 641 | `heat.prov.max` | Grid-load heatmap | 100 % = {ref}, {how}. | 100 % = {ref}, {how}. |
| 642 | `heat.band.deliveryOver` | Grid-load heatmap | afname boven de schaal (verzadigd) | import above the scale (saturated) |
| 643 | `heat.band.deliveryJustUnder` | Grid-load heatmap | afname vlak onder de schaal | import just under the scale |
| 644 | `heat.band.deliveryOverHalf` | Grid-load heatmap | afname, ruim de helft | import, well over half |
| 645 | `heat.band.deliveryToHalf` | Grid-load heatmap | afname, tot de helft | import, up to half |
| 646 | `heat.band.feedinToHalf` | Grid-load heatmap | teruglevering, tot de helft | feed-in, up to half |
| 647 | `heat.band.feedinOverHalf` | Grid-load heatmap | teruglevering, ruim de helft | feed-in, well over half |
| 648 | `heat.band.feedinJustUnder` | Grid-load heatmap | teruglevering vlak onder de schaal | feed-in just under the scale |
| 649 | `heat.band.feedinOver` | Grid-load heatmap | teruglevering boven de schaal (verzadigd) | feed-in above the scale (saturated) |
| 650 | `heat.samples` | Grid-load heatmap | {used} van {expected} kwartieren | {used} of {expected} quarter-hours |
| 651 | `heat.tooltipWhen` | Grid-load heatmap | {month}, {from}–{to} uur | {month}, {from}–{to} h |
| 652 | `heat.viewing` | Grid-load heatmap | Je bekijkt nu resultaten van: | You are now viewing results for: |
| 653 | `heat.scaleGroup` | Grid-load heatmap | Schaal van de heatmap | Heatmap scale |
| 654 | `heat.blockedTitle` | Grid-load heatmap | Deze selectie heeft geen kwartierreeks over het jaar, en zonder die reeks is er geen raster te vullen. | This selection has no quarter-hour series over the year, and without that series there is no grid to fill. |
| 655 | `heat.blockedNote` | Grid-load heatmap | Het gebied als geheel heeft hem wel ({field}, 35.040 punten); per losse aansluiting levert de engine alleen belastingduurkrommes — en die zijn gesorteerd op grootte, dus de maand en het uur zijn er niet meer uit te halen. | The area as a whole does have it ({field}, 35,040 points); per individual connection the engine delivers only load-duration curves — and those are sorted by size, so the month and the hour can no longer be recovered from them. |
| 656 | `heat.numbersInCells` | Grid-load heatmap | Getallen in de vakjes | Numbers in the cells |
| 657 | `heat.tooNarrow` | Grid-load heatmap | te smal — houd de muis op een vakje | too narrow — hover a cell |
| 658 | `heat.whatCellsMean` | Grid-load heatmap | Wat de vakjes betekenen | What the cells mean |
| 659 | `heat.signNote` | Grid-load heatmap | Elk vakje draagt zijn teken: {plus} is afname van het net, {minus} is teruglevering aan het net. | Every cell carries its sign: {plus} is import from the grid, {minus} is feed-in to the grid. |
| 660 | `heat.colourNote` | Grid-load heatmap | Hoe voller de kleur, hoe groter de waarde; wit is bijna niets. Zet "{toggle}" aan voor de waarde zelf, of houd de muis op een vakje voor het precieze getal. | The fuller the colour, the larger the value; white is next to nothing. Switch "{toggle}" on for the value itself, or hover a cell for the exact number. |
| 661 | `heat.strongestFeedin` | Grid-load heatmap | Sterkste teruglevering: | Strongest feed-in: |
| 662 | `heat.strongestOfftake` | Grid-load heatmap | Sterkste afname: | Strongest import: |
| 663 | `heat.methodNote` | Grid-load heatmap | Een vakje is het {strongest} in dat maand-uur-vak, uit de netto jaarreeks van de engine ({field}; februari telt 28 dagen, net als in de bron). Het origineel neemt hier het sterkste {single} elektrische apparaatkwartier in plaats van de netto waarde; die reeksen per apparaat staan niet in {results}, alleen hun jaartotalen. Zelfde vakjes en zelfde regel, andere grootheid — en de schaalgrens hierboven komt uit dezelfde netto reeks als in het origineel. | A cell is the {strongest} in that month-hour box, from the engine's net year series ({field}; February counts 28 days, just as in the source). The original takes the strongest {single} electrical device quarter-hour here instead of the net value; those per-device series are not in {results}, only their year totals. Same cells and same rule, a different quantity — and the scale limit above comes from the same net series as in the original. |
| 664 | `heat.strongestQuarter` | Grid-load heatmap | sterkste kwartier | strongest quarter-hour |
| 665 | `heat.single` | Grid-load heatmap | losse | individual |
| 666 | `heat.tooltipValue` | Grid-load heatmap | {word}: <b>{kW} kW</b> | {word}: <b>{kW} kW</b> |
| | **Chart registry — panel titles and one-line notes (master was lib/results.ts; A-16 sweep, 27 Jul)** | | | |
| 667 | `results.chartTitle.kpiSummary` | Scope panel (map click) | Kengetallen | Key figures |
| 668 | `results.chartTitle.profielen` | Scope panel (map click) | Profielen (zomer- & winterweek) | Profiles (summer & winter week) |
| 669 | `results.chartTitle.aansluitingen` | Chart registry | Totalen per aansluiting | Totals per grid connection |
| 670 | `results.chartTitle.netbelasting` | Company portal | Netbelasting | Grid load |
| 671 | `results.chartTitle.sankey` | Company portal | Energiestromen (Sankey) | Energy flows (Sankey) |
| 672 | `results.chartTitle.batteries` | Chart registry | Batterijen | Batteries |
| 673 | `results.chartTitle.balans` | Chart registry | Netto elektriciteitsbalans (jaar) | Net electricity balance (year) |
| 674 | `results.chartTitle.apparaten` | Results panel | Apparaten | Devices |
| 675 | `results.chartTitle.gto` | Chart registry | GTO — groepstransportopgave | GTO — group transport requirement |
| 676 | `results.chartTitle.gelijktijdigheid` | Results panel | Gelijktijdigheid | Coincidence |
| 677 | `results.chartTitle.capexOpex` | Chart registry | CAPEX & OPEX | CAPEX & OPEX |
| 678 | `results.chartTitle.connectionCosts` | Company portal | Aansluitkosten | Connection costs |
| 679 | `results.chartTitle.energyCosts` | Company portal | Energiekosten | Energy costs |
| 680 | `results.chartTitle.totalCosts` | Chart registry | Totale kosten | Total costs |
| 681 | `results.chartTitle.co2` | Results panel | CO₂-uitstoot | CO₂ emissions |
| 682 | `results.chartNote.kpiSummary` | Chart registry | Productie, verbruik, import/export, zelfconsumptie/-voorziening en de balanssluiting. | Production, consumption, import/export, self-consumption/self-sufficiency and the balance closure. |
| 683 | `results.chartNote.profielen` | Chart registry | Productie vs. verbruik over een representatieve zomer- en winterweek. | Production vs. consumption over a representative summer and winter week. |
| 684 | `results.chartNote.aansluitingen` | Chart registry | Per grid-aansluiting: productie, verbruik, import/export en pieken. | Per grid connection: production, consumption, import/export and peaks. |
| 685 | `results.chartNote.netbelasting` | Chart registry | Belastingduurkromme van het gebied (jaar/seizoen/dag-nacht/week) met de gecontracteerde capaciteitsgrens. | Load-duration curve of the area (year/season/day-night/week) with the contracted capacity limit. |
| 686 | `results.chartNote.sankey` | Chart registry | Sankey van bron naar verbruik per drager: zelfconsumptie, import per drager en export. | Sankey from source to consumption per carrier: self-consumption, import per carrier and export. |
| 687 | `results.chartNote.batteries` | Chart registry | Laadtoestand (SOC) over jaar en piekweken, met capaciteit, laadcycli en geschatte levensduur. Leeg zonder batterijen in het scenario. | State of charge (SOC) over the year and the peak weeks, with capacity, charge cycles and estimated lifetime. Empty without batteries in the scenario. |
| 688 | `results.chartNote.balans` | Chart registry | Per kwartier over het jaar: teruglevering (onder nul) vs. afname (boven nul). | Per quarter-hour over the year: feed-in (below zero) vs. import (above zero). |
| 689 | `results.chartNote.apparaten` | Chart registry | Per apparaat het jaartotaal (MWh): verbruik en opwek/teruglevering, uitgesplitst uit de elektriciteitsstromen. | The year total per device (MWh): consumption and generation/feed-in, broken out of the electricity flows. |
| 690 | `results.chartNote.gto` | Chart registry | Hoeveel transportcapaciteit het gebied als ÉÉN groep nodig heeft (GTO), naast de som van de losse pieken, de gelijktijdige piek en de gecontracteerde capaciteit — voor afname en teruglevering. | How much transport capacity the area needs as ONE group (GTO), next to the sum of the individual peaks, the coincident peak and the contracted capacity — for import and feed-in. |
| 691 | `results.chartNote.gelijktijdigheid` | Chart registry | Elektriciteitsbalans over het jaar: opwek, import en export naast elkaar — hoeveel van de opwek gelijktijdig in het gebied zelf terechtkomt en hoeveel het net op gaat. | Electricity balance over the year: generation, import and export side by side — how much of the generation lands inside the area at the same moment and how much goes onto the grid. |
| 692 | `results.chartNote.capexOpex` | Chart registry | Investerings- en exploitatiekosten per jaar en over de levensduur, per asset-type of als totaal. | Investment and operating costs per year and over the lifetime, per asset type or as a total. |
| 693 | `results.chartNote.connectionCosts` | Chart registry | Nettarieven per aansluiting (fysiek, contract, transport, maandpiek) — alleen per individuele aansluiting, en alleen met een netbeheerder-tariefblad (ENEXIS). | Grid tariffs per connection (physical, contract, transport, monthly peak) — only per individual connection, and only with a grid-operator tariff sheet (ENEXIS). |
| 694 | `results.chartNote.energyCosts` | Chart registry | Importkosten, exportopbrengst en netto energiekosten per maand en per drager (day-ahead-prijs, energiebelasting-staffel en btw). | Import costs, export revenue and net energy costs per month and per carrier (day-ahead price, energy-tax brackets and VAT). |
| 695 | `results.chartNote.totalCosts` | Chart registry | Som van energiekosten, aansluitkosten en CAPEX & OPEX per jaar — alleen per individuele aansluiting. | Sum of energy costs, connection costs and CAPEX & OPEX per year — only per individual connection. |
| 696 | `results.chartNote.co2` | Chart registry | CO₂ door energie-import: per maand en per drager (elektriciteit via het uurlijkse emissieprofiel, overige dragers via de life-cycle-factoren). | CO₂ from energy import: per month and per carrier (electricity via the hourly emission profile, other carriers via the life-cycle factors). |
| | **Scope panel — one grid connection, one building/selection, one substation (A-16 sweep, 27 Jul)** | | | |
| 697 | `scope.net.season` | Company portal | Seizoen | Season |
| 698 | `scope.net.dayNight` | Company portal | Dag/nacht | Day/night |
| 699 | `scope.nodeType.LVLV` | Scope panel (map click) | LS-knooppunt | LV node |
| 700 | `scope.nodeType.MVLV` | Scope panel (map click) | MS/LS-transformator | MV/LV transformer |
| 701 | `scope.nodeType.MVMV` | Scope panel (map click) | MS-verdeelstation | MV distribution station |
| 702 | `scope.nodeType.HVMV` | Scope panel (map click) | HS/MS-onderstation | HV/MV substation |
| 703 | `scope.nodeType.HVHV` | Scope panel (map click) | HS-koppelstation | HV interconnection station |
| 704 | `scope.nodeType.HT` | Scope panel (map click) | Warmtenet-knooppunt | District-heating node |
| 705 | `scope.nodeType.fallback` | Scope panel (map click) | Trafo/station | Transformer/station |
| 706 | `scope.period.summerWeek` | Scope panel (map click) | Zomerweek | Summer week |
| 707 | `scope.period.winterWeek` | Scope panel (map click) | Winterweek | Winter week |
| 708 | `scope.period.daytime` | Scope panel (map click) | Overdag | Daytime |
| 709 | `scope.period.nighttime` | Scope panel (map click) | 's Nachts | At night |
| 710 | `scope.period.weekday` | Scope panel (map click) | Weekdagen | Weekdays |
| 711 | `scope.period.weekend` | Scope panel (map click) | Weekend | Weekend |
| 712 | `scope.back` | Scope panel (map click) | Terug naar gebied | Back to the area |
| 713 | `scope.recomputing` | Scope panel (map click) | herrekenen… | recomputing… |
| 714 | `scope.behind` | Scope panel (map click) | Achter | Behind |
| 715 | `scope.showTrafoResults` | Scope panel (map click) | Toon de resultaten van deze trafo | Show the results of this transformer |
| 716 | `scope.feedsInto` | Scope panel (map click) | Voedt door naar | Feeds into |
| 717 | `scope.showParentResults` | Scope panel (map click) | Toon de resultaten van het bovenliggende station | Show the results of the parent station |
| 718 | `scope.showStationResults` | Scope panel (map click) | Toon de resultaten van dit station | Show the results of this station |
| 719 | `scope.loadError` | Scope panel (map click) | Kon de scope-resultaten niet laden ({err}). | Could not load the scope results ({err}). |
| 720 | `scope.loadErrorNote` | Scope panel (map click) | Alleen in live-modus beschikbaar; “404” betekent dat de engine dit id niet kent. | Available in live mode only; “404” means the engine does not know this id. |
| 721 | `scope.gcInactive` | Scope panel (map click) | Deze aansluiting is inactief in dit scenario — geen resultaten. | This grid connection is inactive in this scenario — no results. |
| 722 | `scope.kpi.selfConsumption` | Company portal | Zelfverbruik | Self-consumption |
| 723 | `scope.kpi.selfConsumptionContext` | Company portal | eigen opwek direct verbruikt | own generation used directly |
| 724 | `scope.kpi.curtailed` | Company portal | Afgeregeld | Curtailed |
| 725 | `scope.kpi.curtailedContext` | Company portal | opwek die niet weg kon | generation that could not get out |
| 726 | `scope.kpi.collective` | Scope panel (map click) | collectief | collective |
| 727 | `scope.ldc.gc` | Company portal | Duurkromme van deze aansluiting, met de gecontracteerde capaciteit. | Load-duration curve of this grid connection, with the contracted capacity. |
| 728 | `scope.ldc.building` | Scope panel (map click) | Duurkromme van alle aansluitingen in dit pand samen. | Load-duration curve of all grid connections in this building together. |
| 729 | `scope.ldc.node` | Scope panel (map click) | Duurkromme van dit station; rode lijn = fysieke capaciteit (±{cap} kW). | Load-duration curve of this station; the red line is the physical capacity (±{cap} kW). |
| 730 | `scope.sankey.gc` | Company portal | Jaarstromen van deze aansluiting (MWh): eigen opwek, import per drager, export. | Year flows of this grid connection (MWh): own generation, import per carrier, export. |
| 731 | `scope.sankey.building` | Scope panel (map click) | Jaarstromen van dit pand (MWh): eigen opwek, import per drager, export. | Year flows of this building (MWh): own generation, import per carrier, export. |
| 732 | `scope.node.capacity` | Scope panel (map click) | Capaciteit | Capacity |
| 733 | `scope.node.originalCapacity` | Scope panel (map click) | oorspronkelijk {kW} kW | originally {kW} kW |
| 734 | `scope.node.peakLoad` | Scope panel (map click) | Piek belasting | Peak load |
| 735 | `scope.node.loadFactor` | Scope panel (map click) | Belastingsgraad | Load factor |
| 736 | `scope.node.loadFactorContext` | Scope panel (map click) | grootste piek / capaciteit | largest peak / capacity |
| 737 | `scope.node.excessImport` | Scope panel (map click) | Boven capaciteit (afname) | Above capacity (import) |
| 738 | `scope.node.excessExport` | Scope panel (map click) | Boven capaciteit (teruglev.) | Above capacity (feed-in) |
| 739 | `scope.node.directCount` | Scope panel (map click) | {n} aansluitingen direct op dit station | {n} grid connections directly on this station |
| 740 | `scope.node.feedsCount` | Scope panel (map click) | ␣· voedt {n} onderliggende stations | ␣· feeds {n} downstream stations |
| 741 | `scope.node.noLoadData` | Scope panel (map click) | Nog geen belastingdata voor dit station (geen doorrekening geweest). | No load data for this station yet (no run has been computed). |
| 742 | `scope.node.periodsTitle` | Scope panel (map click) | Periodes (import / export) | Periods (import / export) |
| 743 | `scope.node.colExcessImport` | Scope panel (map click) | Boven cap. afname | Above cap. import |
| 744 | `scope.node.colExcessExport` | Scope panel (map click) | Boven cap. teruglev. | Above cap. feed-in |
| | **Company portal — rails, trip configurator, result panels (A-16 sweep, 27 Jul)** | | | |
| 745 | `company.stack.heat` | Company portal | Warmte | Heat |
| 746 | `company.stack.electricity` | Company portal | Elektriciteit | Electricity |
| 747 | `company.stack.transport` | Company portal | Transport | Transport |
| 748 | `company.vehicles.cars` | Company portal | Auto's | Cars |
| 749 | `company.vehicles.vans` | Company portal | Busjes | Vans |
| 750 | `company.vehicles.trucks` | Company portal | Trucks | Trucks |
| 751 | `company.cap.known` | Company portal | Bekend | Known |
| 752 | `company.cap.unknown` | Company portal | Onbekend | Unknown |
| 753 | `company.cap.aria` | Company portal | Aansluitings capaciteit | Connection capacity |
| 754 | `company.cap.colType` | Company portal | Aansluitings capaciteit type | Connection capacity type |
| 755 | `company.cap.colStatus` | Company portal | Status | Status |
| 756 | `company.cap.colValue` | Company portal | Capaciteit | Capacity |
| 757 | `company.trip.applied` | Company portal | {n} voertuigen kregen dit weekpatroon. | {n} vehicles were given this week pattern. |
| 758 | `company.trip.reset` | Company portal | {n} voertuigen terug op hun oorspronkelijke rijtijden. | {n} vehicles back on their original driving times. |
| 759 | `company.trip.queued` | Company portal | Weekpatroon klaargezet — het telt mee zodra je het jaar laat rekenen. | Week pattern queued — it counts as soon as you compute the year. |
| 760 | `company.trip.resetQueued` | Company portal | Terugzetten klaargezet — het telt mee zodra je het jaar laat rekenen. | Reset queued — it counts as soon as you compute the year. |
| 761 | `company.stale.title` | Company portal | Deze getallen zijn nog niet herrekend | These numbers have not been recomputed yet |
| 762 | `company.stale.body` | Company portal | {n} instelling(en) veranderd sinds de laatste berekening. Wat je hieronder ziet hoort nog bij de vorige. Druk op de knop om het jaar opnieuw te laten rekenen. | {n} setting(s) changed since the last run. What you see below still belongs to the previous one. Press the button to compute the year again. |
| 763 | `company.stale.tag` | Company portal | verouderd | out of date |
| 764 | `company.stale.changed` | Company portal | gewijzigd | changed |
| 765 | `company.stale.discard` | Company portal | Zet alles terug | Put everything back |
| 766 | `company.stale.run` | Company portal | Simuleer jaar voor KPI’s | Simulate year for KPIs |
| 767 | `company.stale.running` | Company portal | Het jaar wordt gerekend — dit duurt ongeveer 11 seconden. | Computing the year — this takes about 11 seconds. |
| 768 | `company.loadErrorNote` | Company portal | Alleen in live-modus beschikbaar; “404” betekent dat de engine dit id niet kent. | Available in live mode only; “404” means the engine does not know this id. |
| 769 | `company.selectScenario` | Company portal | Selecteer een scenario | Select a scenario |
| 770 | `company.customScenarioNote` | Company portal | Deze aansluiting staat op Custom omdat het projectbestand er geen scenario-record voor heeft. | This grid connection is set to Custom because the project file has no scenario record for it. |
| 771 | `company.singleConnection` | Company portal | Deze eigenaar heeft één bedrijfsaansluiting in deze dataset. | This owner has one business connection in this dataset. |
| 772 | `company.active` | Company portal | aansluiting is actief | grid connection is active |
| 773 | `company.paused` | Company portal | aansluiting staat op pauze | grid connection is paused |
| 774 | `company.trip.noVehicles` | Company portal | Deze aansluiting heeft geen voertuigen van dit type | This grid connection has no vehicles of this type |
| 775 | `company.trip.configure` | Company portal | Configureer rijtijden ({n}) | Configure driving times ({n}) |
| 776 | `company.trip.heading` | Company portal | Wanneer zijn deze voertuigen onderweg? | When are these vehicles on the road? |
| 777 | `company.trip.explain` | Company portal | Klik de uren aan; de weekafstand wordt gelijk over de aangeklikte uren verdeeld (dat is de rekenregel van de bron zelf). | Click the hours; the week distance is spread evenly over the clicked hours (that is the source's own rule). |
| 778 | `company.trip.perDay` | Company portal | Verschil per dag | Differentiate per day |
| 779 | `company.trip.weekKm` | Company portal | Weekafstand (km) | Week distance (km) |
| 780 | `company.trip.confirm` | Company portal | Voltooi | Finish |
| 781 | `company.trip.cancel` | Company portal | Annuleren | Cancel |
| 782 | `company.trip.zeroKm` | Company portal | De bron weigert een weekafstand van 0 km — vul er een in. | The source refuses a week distance of 0 km — fill one in. |
| 783 | `company.day.mon` | Company portal | ma | Mon |
| 784 | `company.day.tue` | Company portal | di | Tue |
| 785 | `company.day.wed` | Company portal | wo | Wed |
| 786 | `company.day.thu` | Company portal | do | Thu |
| 787 | `company.day.fri` | Company portal | vr | Fri |
| 788 | `company.day.sat` | Company portal | za | Sat |
| 789 | `company.day.sun` | Company portal | zo | Sun |
| 790 | `company.restHeading` | Company portal | Overige bedieningen van dit scherm | Other controls of this screen |
| 791 | `company.off` | Toggle control | uit | off |
| 792 | `company.res.profiles` | Company portal | Profielen | Profiles |
| 793 | `company.res.totals` | Company portal | Totalen | Totals |
| 794 | `company.res.gridLoad` | Company portal | Netbelasting | Grid load |
| 795 | `company.res.flows` | Company portal | Energie stromen | Energy flows |
| 796 | `company.res.financial` | Company portal | Financieel | Financial |
| 797 | `company.res.energyCosts` | Company portal | Energiekosten | Energy costs |
| 798 | `company.res.connectionCosts` | Company portal | Netaansluitingskosten | Grid connection costs |
| 799 | `company.res.totalCosts` | Company portal | Totale kosten | Total costs |
| 800 | `company.viewHeatmap` | Company portal | Bekijk heatmap | View heatmap |
| 801 | `company.noFlows` | Company portal | Deze aansluiting heeft in dit scenario geen noemenswaardige stromen om te tekenen. | In this scenario this grid connection has no flows worth drawing. |
| 802 | `company.noTariffs` | Company portal | Deze dataset levert geen tarieven mee, dus de kostengrafieken van deze aansluiting blijven leeg. (De engine markeert dat zelf: {field}.) | This dataset ships no tariffs, so the cost charts of this connection stay empty. (The engine marks that itself: {field}.) |
| 803 | `company.selectedCarrier` | Company portal | Geselecteerde energiedrager: | Selected energy carrier: |
| 804 | `company.selectedAsset` | Company portal | Geselecteerde asset: | Selected asset: |
| 805 | `company.exportRevenues` | Company portal | Exportopbrengsten | Export revenues |
| 806 | `company.netCosts` | Company portal | Nettokosten | Net costs |
| 807 | `company.monthlyAfterYear` | Company portal | De maandopbouw verschijnt na een volledig doorgerekend jaar. | The monthly build-up appears after a fully computed year. |
| 808 | `company.capexTotal` | Company portal | CAPEX totaal | CAPEX total |
| 809 | `company.opexTotal` | Company portal | OPEX totaal | OPEX total |
| 810 | `company.overLifetime` | Company portal | over de levensduur | over the lifetime |
| 811 | `company.capexFilterNote` | Company portal | {on} van de {total} assets van deze aansluiting {verb} mee; {off} {verb2} uitgevinkt in het configuratiescherm. | {on} of the {total} assets of this grid connection {verb}; {off} {verb2} unticked in the configuration dialog. |
| 812 | `company.capexScopeLabel` | Company portal | aansluiting {id} | grid connection {id} |
| | **Map — legend groups, layer names and the click read-out (A-16 sweep, 27 Jul)** | | | |
| 813 | `map.attr.pdokGrey` | Map | © PDOK / Kadaster — BRT achtergrondkaart | © PDOK / Kadaster — BRT background map |
| 814 | `map.attr.pdokAerial` | Map | © PDOK / Beeldmateriaal Nederland — luchtfoto 25 cm | © PDOK / Beeldmateriaal Nederland — aerial photo 25 cm |
| 815 | `map.vclass.unknown` | Map | onbekend/LV | unknown/LV |
| 816 | `map.legend.selectionMany` | Map | Selectie (gekozen panden) | Selection (chosen buildings) |
| 817 | `map.legend.selectionOne` | Map | Selectie (gekozen pand) | Selection (chosen building) |
| 818 | `map.legend.selectionNote` | Map | De kaart tekent een dikke omtrek om het pand — vorm, niet alleen kleur. | The map draws a thick outline around the building — shape, not colour alone. |
| 819 | `map.legend.buildingOverlay` | Map | Gebouw (BAG-pand) — kleur komt van de kaartlaag hierboven | Building (BAG premises) — the colour comes from the map layer above |
| 820 | `map.legend.building` | Map | Gebouw (BAG-pand) | Building (BAG premises) |
| 821 | `map.legend.gcNoBuilding` | Map | Aansluiting zonder pand | Grid connection without a building |
| 822 | `map.legend.trafoByLoad` | Map | Trafo (gekleurd naar belasting) | Transformer (coloured by load) |
| 823 | `map.legend.trafoByType` | Map | Trafo (kleur = stationstype) | Transformer (colour = station type) |
| 824 | `map.legend.buildingsTitle` | Map | GEBOUWEN & AANSLUITINGEN | BUILDINGS & GRID CONNECTIONS |
| 825 | `map.legend.buildingsNote` | Map | (het origineel splitst hier ook nog gedetailleerd/standaard bedrijf — die klasse tekent deze kaart niet) | (the original also splits detailed/standard business here — this map does not draw that class) |
| 826 | `map.legend.netTitle` | Map | ELEKTRICITEITSNET | ELECTRICITY GRID |
| 827 | `map.legend.netNote` | Map | (spanning = kleur + dikte + streepjes) | (voltage = colour + thickness + dashes) |
| 828 | `map.legend.mv10` | Map | MS 10 kV | MV 10 kV |
| 829 | `map.legend.mv2030` | Map | MS 20–30 kV | MV 20–30 kV |
| 830 | `map.legend.hv50150` | Map | HV 50–150 kV | HV 50–150 kV |
| 831 | `map.legend.ehv220380` | Map | EHV 220–380 kV | EHV 220–380 kV |
| 832 | `map.legend.bridgeEstimated` | Map | brug (geschat) | bridge (estimated) |
| 833 | `map.legend.hvStation` | Map | HV-station | HV station |
| 834 | `map.legend.mainStation` | Map | Hoofdstation | Main station |
| 835 | `map.legend.lvTrafo` | Map | LS-trafo (Netstation) | LV transformer (distribution substation) |
| 836 | `map.legend.trafoLoadTitle` | Map | TRAFO-BELASTING | TRANSFORMER LOAD |
| 837 | `map.legend.trafoLoadNote` | Map | (piek / capaciteit · netkaart geschat, modelknopen berekend) | (peak / capacity · grid map estimated, model nodes computed) |
| 838 | `map.legend.load60` | Map | onder 60 % — ruim | under 60 % — ample |
| 839 | `map.legend.load6080` | Map | 60–80 % | 60–80 % |
| 840 | `map.legend.load80100` | Map | 80–100 % — krap | 80–100 % — tight |
| 841 | `map.legend.load100` | Map | boven 100 % — overbelast | above 100 % — overloaded |
| 842 | `map.legend.loadUnknown` | Map | onbekend | unknown |
| 843 | `map.legend.congestionTitle` | Map | TRANSPORTSCHAARSTE | TRANSPORT SCARCITY |
| 844 | `map.legend.congestionFeedin` | Map | (opwek / ODN) | (generation / ODN) |
| 845 | `map.legend.congestionOfftake` | Map | (afname / LDN) | (import / LDN) |
| 846 | `map.legend.ample` | Map | ruim | ample |
| 847 | `map.legend.limited` | Map | beperkt | limited |
| 848 | `map.legend.full` | Map | vol | full |
| 849 | `map.legend.queue` | Map | wachtrij / congestie | queue / congestion |
| 850 | `map.legend.outagesTitle` | Map | STORINGEN | OUTAGES |
| 851 | `map.legend.outagesNote` | Map | (12 mnd, PC4) | (12 months, PC4) |
| 852 | `map.legend.outages14` | Map | 1–4 | 1–4 |
| 853 | `map.legend.outages59` | Map | 5–9 | 5–9 |
| 854 | `map.legend.outages10` | Map | 10 of meer | 10 or more |
| 855 | `map.legend.feedersTitle` | Map | VERZORGINGSGEBIEDEN | SUPPLY AREAS |
| 856 | `map.legend.feederArea` | Map | gebied · optelsom van de gekoppelde panden | area · the sum of the linked buildings |
| 857 | `map.legend.feederEstimated` | Map | hiërarchie geschat (attach-brug) | hierarchy estimated (attach bridge) |
| 858 | `map.legend.chargersTitle` | Map | LAADPALEN | CHARGING POINTS |
| 859 | `map.legend.publicCharger` | Map | Publieke laadpaal | Public charging point |
| 860 | `map.level.lvTrafo` | App header / layers | LS-trafo | LV transformer |
| 861 | `map.level.mvStation` | App header / layers | MS-station | MV station |
| 862 | `map.level.hvStation` | App header / layers | HV-station | HV station |
| 863 | `map.sources` | Map | bronnen | sources |
| 864 | `map.readout.charger` | Map | Laadpaal | Charging point |
| 865 | `map.readout.chargePoints` | Map | ␣· {n} laadpunten | ␣· {n} charge points |
| 866 | `map.readout.chargePoint` | Map | ␣· {n} laadpunt | ␣· {n} charge point |
| 867 | `map.readout.chargerKw` | Map | Tot {kw} kW per punt | Up to {kw} kW per point |
| 868 | `map.readout.chargerTotKw` | Map | ␣· {kw} kW opgesteld | ␣· {kw} kW installed |
| 869 | `map.readout.congQueue` | Map | wachtrij/vol (rood) | queue/full (red) |
| 870 | `map.readout.congFull` | Map | vol (oranje) | full (orange) |
| 871 | `map.readout.congLimited` | Map | beperkt (geel) | limited (yellow) |
| 872 | `map.readout.congAmple` | Map | ruim (groen) | ample (green) |
| 873 | `map.readout.congUnknown` | Map | onbekend | unknown |
| 874 | `map.readout.supplyArea` | Map | Voedingsgebied · {rnb} | Supply area · {rnb} |
| 875 | `map.readout.offtakeLabel` | Map | Afname (verbruik): {state} | Import (consumption): {state} |
| 876 | `map.readout.feedinLabel` | Map | Opwek (teruglevering): {state} | Generation (feed-in): {state} |
| 877 | `map.readout.capMw` | Map | ␣· {used}/{cap} MW | ␣· {used}/{cap} MW |
| 878 | `map.readout.queueMw` | Map | , wachtrij {mw} MW | , queue {mw} MW |
| 879 | `map.readout.nbnlSource` | Map | Bron: NBNL-capaciteitskaart (gemeten). | Source: NBNL capacity map (measured). |
| 880 | `map.readout.postcodeArea` | Map | Postcodegebied {pc4} | Postcode area {pc4} |
| 881 | `map.readout.outageLine` | Map | {n12} storingen in 12 mnd · {ntot} totaal (sinds 2012) | {n12} outages in 12 months · {ntot} total (since 2012) |
| 882 | `map.readout.outageLineOne` | Map | {n12} storing in 12 mnd · {ntot} totaal (sinds 2012) | {n12} outage in 12 months · {ntot} total (since 2012) |
| 883 | `map.readout.outageSource` | Map | Liander iStoringen (elektriciteit). Stedin-gebieden: geen data. | Liander iStoringen (electricity). Stedin areas: no data. |
| 884 | `map.readout.feederLv` | Map | LS-trafo · verzorgingsgebied | LV transformer · supply area |
| 885 | `map.readout.feederMv` | Map | MS-station · verzorgingsgebied | MV station · supply area |
| 886 | `map.readout.feederHv` | Map | HV-station · verzorgingsgebied | HV station · supply area |
| 887 | `map.readout.feederBuildings` | Map | {n} panden | {n} buildings |
| 888 | `map.readout.feederLvCount` | Map | ␣· {n} LS-trafo's | ␣· {n} LV transformers |
| 889 | `map.readout.feederMvCount` | Map | ␣· {n} MS-gebieden | ␣· {n} MV areas |
| 890 | `map.readout.hierarchyPrefix` | Map | Hiërarchie naar boven: {state} | Hierarchy upwards: {state} |
| 891 | `map.readout.hierarchyCertain` | Map | zeker (over echt netpad) | certain (over a real grid path) |
| 892 | `map.readout.hierarchyEstimated` | Map | geschat (via attach-brug) | estimated (via the attach bridge) |
| 893 | `map.readout.noTennet` | Map | ␣· bereikt TenneT niet | ␣· does not reach TenneT |
| 894 | `map.readout.feederShape` | Map | Vorm = optelsom van de gekoppelde panden (flex-lab); hoger niveau = union van het lagere. Klik op de lege kaart om te wissen. | The shape is the sum of the linked buildings (flex-lab); a higher level is the union of the lower one. Click the empty map to clear. |
| 895 | `map.readout.trafoLoad` | Map | Belasting {pct}% · piek {peak} kW / {kva} kVA | Load {pct}% · peak {peak} kW / {kva} kVA |
| 896 | `map.readout.estimated` | Map | (geschat) | (estimated) |
| 897 | `map.readout.noTrafoData` | Map | Geen belastingdata voor deze trafo. | No load data for this transformer. |
| 898 | `map.readout.clickToClear` | Map | Klik op de lege kaart om te wissen. | Click the empty map to clear. |
| | **App header, layers popover and the small map read-out (A-16 sweep, 27 Jul)** | | | |
| 899 | `app.dataset.businesspark` | App header / layers | Bedrijventerrein | Business park |
| 900 | `app.dataset.residential` | App header / layers | Woonwijk | Residential area |
| 901 | `app.basemap.map` | App header / layers | kaart | map |
| 902 | `app.basemap.aerial` | App header / layers | foto | photo |
| 903 | `app.static.title` | App header / layers | Engine-server niet bereikbaar — statische momentopname; start spike/tools/run_server.ps1 voor interactieve sliders | Engine server unreachable — a static snapshot; start spike/tools/run_server.ps1 for interactive sliders |
| 904 | `app.static.badge` | App header / layers | Statisch | Static |
| 905 | `app.aria.dataset` | App header / layers | Kies dataset | Choose dataset |
| 906 | `app.aria.view` | App header / layers | Aanzicht: 2D, 3D of 3D+ | View: 2D, 3D or 3D+ |
| 907 | `app.aria.basemap` | App header / layers | Ondergrond | Base map |
| 908 | `app.layers.title` | App header / layers | Kaartlagen kiezen | Choose map layers |
| 909 | `app.layers.electricityGrid` | App header / layers | Elektriciteitsnet | Electricity grid |
| 910 | `app.layers.netLines` | App header / layers | Net-lijnen & stations | Grid lines & stations |
| 911 | `app.layers.trafoBottlenecks` | App header / layers | Trafo-knelpunten (belasting) | Transformer bottlenecks (load) |
| 912 | `app.layers.trafoNote` | App header / layers | Kleurt de trafo's naar piek/capaciteit — netkaart-laag geschat, modelknopen berekend uit de doorrekening. Klik een trafo voor het belasting-detail. | Colours the transformers by peak/capacity — the grid-map layer is estimated, model nodes are computed from the run. Click a transformer for the load detail. |
| 913 | `app.layers.extra` | App header / layers | Extra lagen | Extra layers |
| 914 | `app.layers.publicChargers` | App header / layers | Publieke laadpalen | Public charging points |
| 915 | `app.layers.outages` | App header / layers | Storingen (12 mnd, PC4) | Outages (12 months, PC4) |
| 916 | `app.layers.congestion` | App header / layers | Transportschaarste (voedingsgebieden) | Transport scarcity (supply areas) |
| 917 | `app.layers.congOfftake` | App header / layers | afname (LDN) | import (LDN) |
| 918 | `app.layers.congFeedin` | App header / layers | opwek (ODN) | generation (ODN) |
| 919 | `app.layers.feeders` | App header / layers | Verzorgingsgebieden (LV/MS/HV) | Supply areas (LV/MV/HV) |
| 920 | `app.layers.feedersNote` | App header / layers | Bottom-up uit de pand→trafo-koppeling (flex-lab). Hoger niveau = optelsom van het lagere. Klik een gebied voor de geneste keten. | Bottom-up from the building→transformer link (flex-lab). A higher level is the sum of the lower one. Click an area for the nested chain. |
| 921 | `app.layers.overlayHeading` | App header / layers | Kaartlaag (kleuring) | Map layer (colouring) |
| 922 | `app.help.aria` | App header / layers | Uitleg tonen | Show explanation |
| 923 | `app.gcView.aria` | App header / layers | Aanzicht van deze aansluiting | View of this grid connection |
| 924 | `app.gcView.connection` | App header / layers | Aansluiting | Grid connection |
| 925 | `app.gcView.company` | App header / layers | Bedrijfsscherm | Company screen |
| 926 | `app.readout.peakFeedinShort` | App header / layers | Piek teruglev. | Peak feed-in |
| | **Energy hub — the on-device scenario slots and the pipes button (A-16 sweep, 27 Jul)** | | | |
| 927 | `ehub.slots.tabSave` | Energy hub card | Bewaar een scenario | Save a scenario |
| 928 | `ehub.slots.tabLoad` | Energy hub card | Laad een scenario in | Load a scenario |
| 929 | `ehub.slots.nameHint` | Energy hub card | Geef je scenario een naam en klik rechts op het icoontje | Give your scenario a name and click the icon on the right |
| 930 | `ehub.slots.namePlaceholder` | Energy hub card | bijvoorbeeld: veel wind, weinig zon | for example: lots of wind, little sun |
| 931 | `ehub.slots.overwrite` | Energy hub card | Overschrijf | Overwrite |
| 932 | `ehub.slots.save` | Energy hub card | Bewaar | Save |
| 933 | `ehub.slots.overwriteNote` | Energy hub card | Er staat al een scenario met deze naam op dit apparaat; bewaren zet dat over. | A scenario with this name is already on this device; saving overwrites it. |
| 934 | `ehub.slots.pickHint` | Energy hub card | Selecteer een scenario in de keuzelijst en klik op het icoontje | Select a scenario from the list and click the icon |
| 935 | `ehub.slots.none` | Energy hub card | Geen Saves Beschikbaar | No saves available |
| 936 | `ehub.slots.load` | Energy hub card | Laad | Load |
| 937 | `ehub.slots.meta` | Energy hub card | {when} · {sliders} · bewaard toen het scenario "{scenario}" aanstond | {when} · {sliders} · saved while the scenario "{scenario}" was on |
| 938 | `ehub.slots.unknownScenario` | Energy hub card | onbekend | unknown |
| 939 | `ehub.slots.confirmDelete` | Energy hub card | Zeker? Klik nog één keer om te verwijderen | Sure? Click once more to delete |
| 940 | `ehub.slots.delete` | Energy hub card | Verwijder van dit apparaat | Delete from this device |
| 941 | `ehub.slots.empty` | Energy hub card | Er zijn nog geen scenario's opgeslagen. | No scenarios have been saved yet. |
| 942 | `ehub.slots.ok` | Energy hub card | Gelukt: | Done: |
| 943 | `ehub.slots.failed` | Energy hub card | Niet gelukt: | Failed: |
| 944 | `ehub.slots.disconnected` | Energy hub card | De schuiven staan nog niet op het scherm, dus er is nu niets om te bewaren of in te laden. | The sliders are not on the screen yet, so there is nothing to save or load right now. |
| 945 | `ehub.slots.honesty` | Energy hub card | Deze scenario's staan alleen in deze browser, op dit apparaat: ze gaan niet naar de rekenmachine, ze staan niet op een andere computer en ze zijn weg als je de browsergegevens wist. Een scenario bewaart de schuiven en de naam van het scenario dat aanstond — niet de leden van de hub, niet de contracten en niet de stand van de simulatie. | These scenarios live only in this browser, on this device: they do not go to the engine, they are not on another computer, and they are gone once you clear the browser data. A scenario stores the sliders and the name of the scenario that was on — not the members of the hub, not the contracts and not the state of the simulation. |
| 946 | `ehub.slots.original` | Energy hub card | In het origineel loopt dit via AnyLogic-gebruikersbestanden (f_saveScenario / f_initializeUserSavedScenarios) en haalt "laden" een heel bewaard model terug; die laag is niet geport. Wat hier staat is dus iets kleiners: het zet alleen de schuiven terug. | In the original this runs through AnyLogic user files (f_saveScenario / f_initializeUserSavedScenarios) and "load" brings back a whole saved model; that layer is not ported. What is here is therefore something smaller: it only puts the sliders back. |
| 947 | `ehub.slots.slider` | Energy hub card | {n} schuif | {n} slider |
| 948 | `ehub.slots.sliders` | Energy hub card | {n} schuiven | {n} sliders |
| 949 | `ehub.slots.saved` | Energy hub card | Bewaard als "{name}" — {sliders}, {when}. | Saved as "{name}" — {sliders}, {when}. |
| 950 | `ehub.slots.setCount` | Energy hub card | {applied} van de {sliders} gezet | {applied} of the {sliders} set |
| 951 | `ehub.slots.skippedMissing` | Energy hub card | {n} overgeslagen — niet meer aangeboden door de rekenmachine ({names}) | {n} skipped — no longer offered by the engine ({names}) |
| 952 | `ehub.slots.skippedRange` | Energy hub card | {n} overgeslagen — de bewaarde waarde valt buiten het bereik van nu ({names}) | {n} skipped — the saved value falls outside today's range ({names}) |
| 953 | `ehub.slots.tailRecomputed` | Energy hub card | ␣De rekenmachine rekent het jaar opnieuw. Het scenariovakje hierboven volgt de rekenmachine, niet het slot. | ␣The engine recomputes the year. The scenario box above follows the engine, not the slot. |
| 954 | `ehub.slots.tailNothing` | Energy hub card | ␣Er is niets naar de rekenmachine gestuurd, dus er is ook niets herrekend. | ␣Nothing was sent to the engine, so nothing was recomputed either. |
| 955 | `ehub.slots.loaded` | Energy hub card | Geladen uit "{name}": {parts}.{tail} | Loaded from "{name}": {parts}.{tail} |
| 956 | `ehub.slots.deleted` | Energy hub card | "{name}" staat niet meer op dit apparaat. | "{name}" is no longer on this device. |
| 957 | `ehub.slots.noneOnDevice` | Energy hub card | nog niets op dit apparaat | nothing on this device yet |
| 958 | `ehub.slots.countOnDevice` | Energy hub card | {n} op dit apparaat | {n} on this device |
| 959 | `ehub.pipes` | Energy hub card | Leidingen | Pipes |
| 960 | `ehub.pipesNote` | Energy hub card | staat nu in het Lagen-menu linksonder | now sits in the Layers menu at the bottom left |
| 961 | `ehub.blockedExtra` | Energy hub card | Wat de knop hier nu wél doet: de schuiven bewaren en terugzetten in deze browser, op dit apparaat. | What the button here does do: save and restore the sliders in this browser, on this device. |
| | **CAPEX asset dialog — the 15 check-box captions, verbatim from the original dialog** | | | |
| 962 | `capex.asset.storageElectric` | CAPEX asset dialog | Batterij | Battery |
| 963 | `capex.asset.photovoltaic` | CAPEX asset dialog | Zonnepanelen | Solar panels |
| 964 | `capex.asset.heatPumpAir` | CAPEX asset dialog | Warmtepompen | Heat pumps |
| 965 | `capex.asset.photothermal` | CAPEX asset dialog | PT-panelen | Solar thermal panels |
| 966 | `capex.asset.windmill` | CAPEX asset dialog | Windturbine | Wind turbine |
| 967 | `capex.asset.electrolyser` | CAPEX asset dialog | Waterstof Electrolyser | Hydrogen electrolyser |
| 968 | `capex.asset.hydrogenStorage` | CAPEX asset dialog | Waterstof tank | Hydrogen tank |
| 969 | `capex.asset.fuelCell` | CAPEX asset dialog | Waterstof Fuelcell | Hydrogen fuel cell |
| 970 | `capex.asset.dieselGenerator` | CAPEX asset dialog | Diesel generator | Diesel generator |
| 971 | `capex.asset.methaneGenerator` | CAPEX asset dialog | Gas generator | Gas generator |
| 972 | `capex.asset.gasBurner` | CAPEX asset dialog | Gasbranders | Gas burners |
| 973 | `capex.asset.electricVehicle` | CAPEX asset dialog | Elektrische Auto's | Electric cars |
| 974 | `capex.asset.electricVan` | CAPEX asset dialog | Elektrische busjes | Electric vans |
| 975 | `capex.asset.electricTruck` | CAPEX asset dialog | Elektrische Trucks | Electric trucks |
| 976 | `capex.asset.hydrogenTruck` | CAPEX asset dialog | Waterstof Trucks | Hydrogen trucks |
| 977 | `capex.reason.absent` | CAPEX asset dialog | niet in deze doorrekening — de engine stuurt hier geen CAPEX/OPEX voor | not in this run — the engine sends no CAPEX/OPEX for it |
| 978 | `capex.reason.zero` | CAPEX asset dialog | aantal 0 in deze doorrekening — er is niets om mee te rekenen | count 0 in this run — there is nothing to compute with |
| 979 | `capex.dialog.title` | CAPEX asset dialog | Welke assets moeten meegenomen worden in de totaal berekening? | Which assets should be included in the total calculation? |
| 980 | `capex.dialog.hint` | CAPEX asset dialog | (Selecteer welke assets wel moeten worden meegenomen) | (Select which assets should be included) |
| 981 | `capex.dialog.scope` | CAPEX asset dialog | Geldt voor: {scope} | Applies to: {scope} |
| 982 | `capex.dialog.dead` | CAPEX asset dialog | De {n} grijze regels zitten niet in deze doorrekening — daarvoor stuurt de engine geen CAPEX/OPEX, dus er valt niets aan of uit te vinken. | The {n} grey rows are not in this run — the engine sends no CAPEX/OPEX for them, so there is nothing to tick or untick. |
| 983 | `capex.dialog.noneTicked` | CAPEX asset dialog | Met niets aangevinkt staan CAPEX en OPEX op € 0 — dat is de uitkomst van je keuze, geen meting. | With nothing ticked, CAPEX and OPEX read € 0 — that is the outcome of your choice, not a measurement. |
| 984 | `capex.dialog.foot` | CAPEX asset dialog | {n} assets in de lijst van het origineel; een vinkje weglaten haalt het jaarbedrag van dat asset uit het CAPEX/OPEX-totaal, het rekent niets nieuw uit. | {n} assets in the original's list; leaving a tick off removes that asset's yearly amount from the CAPEX/OPEX total, it computes nothing new. |
| | **Small components — chart export, tabs, KPI delta, theme, legend, sun clock (A-16 sweep, 27 Jul)** | | | |
| 985 | `chart.download.title` | Chart frame | Download deze grafiek als PNG-afbeelding | Download this chart as a PNG image |
| 986 | `chart.download.aria` | Chart frame | Download grafiek {label} als afbeelding | Download chart {label} as an image |
| 987 | `company.tabs.modeAria` | Company portal | Resultaten: Energie, Financieel of Duurzaamheid | Results: Energy, Financial or Sustainability |
| 988 | `company.tabs.subAria` | Company portal | Grafiekkeuze binnen deze weergave | Chart choice within this view |
| 989 | `kpi.deltaTitle` | KPI card | Verschil t.o.v. de Huidige situatie | Difference from the current situation |
| 990 | `kpi.deltaSuffix` | KPI card | ␣t.o.v. nu | ␣vs. now |
| 991 | `theme.toLight` | App header / layers | Schakel naar licht thema | Switch to the light theme |
| 992 | `theme.toDark` | App header / layers | Schakel naar donker thema | Switch to the dark theme |
| 993 | `mapLegend.hide` | Map legend | Legenda verbergen | Hide legend |
| 994 | `mapLegend.show` | Map legend | Legenda tonen | Show legend |
| 995 | `mapLegend.empty` | Map legend | Niets om uit te leggen: er staat nog geen laag aan. | Nothing to explain: no layer is switched on yet. |
| 996 | `sun.high` | Sun clock (map) | zon {deg}° hoog · {compass} | sun {deg}° high · {compass} |
| 997 | `sun.below` | Sun clock (map) | zon {deg}° onder de horizon | sun {deg}° below the horizon |
| 998 | `sun.pause` | Sun clock (map) | Pauzeer het jaar (loopt nu op {speed}) | Pause the year (currently running at {speed}) |
| 999 | `sun.play` | Sun clock (map) | Speel het jaar af ({speed} — {hours} gesimuleerde uur per seconde) | Play the year ({speed} — {hours} simulated hours per second) |
| 1000 | `sun.pauseAria` | Sun clock (map) | Pauzeer | Pause |
| 1001 | `sun.playAria` | Sun clock (map) | Speel af | Play |
| 1002 | `sun.moment` | Sun clock (map) | Gesimuleerd moment: dag {day} van 2025 · engine-stap {step} van 35040 (kwartierstappen, jaar 2025, start 1 januari) | Simulated moment: day {day} of 2025 · engine step {step} of 35040 (quarter-hour steps, year 2025, starting 1 January) |
| 1003 | `sun.scrubAria` | Sun clock (map) | Moment in het gesimuleerde jaar | Moment in the simulated year |
| 1004 | `sun.neutralTitle` | Sun clock (map) | Een kaartlaag kleurt de gebouwen naar datawaarde. Zon-kleur en nacht zijn daarom uit; de richting van het licht blijft de klok volgen. | A map layer colours the buildings by data value. Sun colour and night are therefore off; the direction of the light keeps following the clock. |
| 1005 | `sun.neutral` | Sun clock (map) | laag actief - licht neutraal | layer active - light neutral |
| 1006 | `sun.speedLabel` | Sun clock (map) | 1 dag / 20 s | 1 day / 20 s |
| 1007 | `sun.phase.night` | Sun clock (map) | nacht | night |
| 1008 | `sun.phase.twilight` | Sun clock (map) | schemer | twilight |
| 1009 | `sun.phase.golden` | Sun clock (map) | gouden uur | golden hour |
| 1010 | `sun.phase.day` | Sun clock (map) | dag | day |
| 1011 | `heat.tooltipMultiple` | Grid-load heatmap | {x} x {label}{est} | {x} x {label}{est} |
| 1012 | `heat.tooltipPercent` | Grid-load heatmap | {pct} % van {label}{est} | {pct} % of {label}{est} |
| 1013 | `heat.estimatedSuffix` | Grid-load heatmap | ␣(geschat) | ␣(estimated) |
| 1014 | `heat.strongestInCell` | Grid-load heatmap | sterkste kwartier in dit vak | strongest quarter-hour in this cell |
| 1015 | `heat.axisHourOfDay` | Grid-load heatmap | uur van de dag | hour of the day |
| 1016 | `map.overlay.bucket.noPv` | Map layers | geen opwek | no generation |
| 1017 | `map.overlay.bucket.ownDriveway` | Map layers | eigen oprit | own driveway |
| 1018 | `map.overlay.bucket.publicParking` | Map layers | openbaar parkeren | public parking |
| 1019 | `map.overlay.bucket.notAHome` | Map layers | geen woning / onbekend | not a home / unknown |
| 1020 | `map.overlay.bucket.before1945` | Map layers | voor 1945 | before 1945 |
| 1021 | `map.overlay.bucket.from2005` | Map layers | vanaf 2005 | from 2005 |
| | **Left rail (ControlPanel), onboarding splash and the scenario-slot messages** | | | |
| 1022 | `controls.type.electricity` | Left rail (sliders) | Elektriciteit | Electricity |
| 1023 | `controls.type.heat` | Left rail (sliders) | Warmte | Heat |
| 1024 | `controls.type.transport` | Left rail (sliders) | Transport | Transport |
| 1025 | `controls.section.regional` | Left rail (sliders) | Regionaal niveau | Regional level |
| 1026 | `results.prof.carrier.allGap` | Results panel | Consumptie en productie per drager als gestapeld vlak (gas, diesel & benzine, warmte), zoals het origineel. Gemeten in de payload: alleen elektriciteit heeft een tijdreeks (35.040 kwartieren); de andere dragers hebben alleen jaartotalen en maandwaarden — er is niets per kwartier om te stapelen. | Consumption and production per carrier as a stacked area (gas, diesel & petrol, heat), as in the original. Measured in the payload: only electricity has a time series (35,040 quarter-hours); the other carriers have only year totals and monthly values — there is nothing per quarter-hour to stack. |
| 1027 | `results.tot.gap.carrier` | Results panel | Deze splitsing bestaat alleen voor elektriciteit. Gemeten in de payload: alleen elektriciteit heeft een tijdreeks (35.040 kwartieren, die exact optelt tot de import- en exportgetallen van de Jaar-weergave); gas, diesel & benzine, warmte en waterstof hebben alleen jaartotalen. Zonder tijdreeks is er geen eerlijke manier om hun jaartotaal over de periodes te verdelen. Kies "Elektriciteit" om de splitsing te zien. | This split exists for electricity only. Measured in the payload: only electricity has a time series (35,040 quarter-hours, which adds up exactly to the import and export figures of the Year view); gas, diesel & petrol, heat and hydrogen have only year totals. Without a time series there is no honest way to spread their year total over the periods. Pick "Electricity" to see the split. |
| 1028 | `results.tot.gap.partialYear` | Results panel | Deze splitsing vraagt een volledig doorgerekend jaar met hele dagen (35.040 kwartieren). De huidige reeks heeft {n} kwartieren, en daarop zijn de dag/nacht- en weekend-grenzen niet teruggemeten — dus wordt er niets getoond. | This split needs a fully computed year of whole days (35,040 quarter-hours). The current series has {n} quarter-hours, and the day/night and weekend boundaries were not measured back on it — so nothing is shown. |
| 1029 | `results.radio.notBuiltTitle` | Results panel | Nog niet gebouwd - {what} | Not built yet - {what} |
| 1030 | `results.prof.viewName` | Results panel | de weergave "{label}" | the view "{label}" |
| 1031 | `results.tot.splitName` | Results panel | de splitsing "{label}" | the split "{label}" |
| 1032 | `company.heatmapName` | Company portal | de heatmap (12 maanden × 24 uur) van deze aansluiting | the heatmap (12 months × 24 hours) of this grid connection |
| 1033 | `company.heatmapNote` | Company portal | Een heatmap heeft de kwartierwaarden in TIJDSVOLGORDE nodig; alleen dan is te zeggen in welke maand en op welk uur een waarde viel. Gemeten op /scope voor deze aansluiting: netLoad levert 2.000 punten die aantoonbaar aflopend gesorteerd zijn (een duurkromme — de tijdsvolgorde is eruit), plus een zomer- en een winterweek van 672 kwartieren, samen 2 van de 52 weken. Maand en uur zijn daar niet uit terug te halen. Voor het hele gebied bestaat de plaat wél: die staat onder Energie > Netbelasting > Heatmap. | A heatmap needs the quarter-hour values in TIME ORDER; only then can you say in which month and at which hour a value fell. Measured on /scope for this connection: netLoad delivers 2,000 points that are demonstrably sorted descending (a load-duration curve — the time order is gone), plus a summer and a winter week of 672 quarter-hours, together 2 of the 52 weeks. Month and hour cannot be recovered from that. For the whole area the plate does exist: it sits under Energy > Grid load > Heatmap. |
| 1034 | `company.co2Name` | Company portal | de CO2-uitstoot van deze aansluiting | the CO2 emissions of this grid connection |
| 1035 | `company.co2Note` | Company portal | De engine serveert het CO2-blok vandaag alleen voor het hele gebied; per aansluiting zit het nog niet in {field}. | Today the engine serves the CO2 block for the whole area only; per grid connection it is not in {field} yet. |
| 1036 | `company.compareName` | Company portal | het tweede resultatenpaneel (twee scenario's naast elkaar vergelijken) | the second results panel (comparing two scenarios side by side) |
| 1037 | `company.compareNote` | Company portal | Het origineel toont hier dezelfde grafieken voor een tweede stand, zodat je twee scenario's naast elkaar leest. Deze app rekent per aansluiting één stand door; de vergelijking is nog niet gebouwd. | The original shows the same charts here for a second setting, so you read two scenarios side by side. This app computes one setting per grid connection; the comparison has not been built yet. |
| 1038 | `notBuilt.prefix` | Not-built panel | Nog niet gebouwd — hier komt {name} | Not built yet — {name} goes here |
| 1039 | `seg.notBuilt` | Choice lists | nog niet gebouwd | not built yet |
| 1040 | `controls.page.companiesVehicleMix` | Left rail (sliders) | Bedrijven — voertuigmix | Companies — vehicle mix |
| 1041 | `controls.page.companiesVehicleMix.placeholder` | Left rail (sliders) | Nog niet gebouwd — hier komen de twee verhoudingsblokken van deze pagina | Not built yet — the two ratio blocks of this page go here |
| 1042 | `controls.page.companiesVehicleMix.detail` | Left rail (sliders) | In het origineel staan hier "Verhouding - VrachtWagens" (Elektrisch, Waterstof, Fossiele brandstof) en "Verhouding - Busjes" (Elektrisch, Fossiele brandstof): vijf schuiven van 0 tot 100%. De rekenmachine kent deze pagina wél — de groep mob_companies2 staat in haar lijst — maar geeft hem leeg terug: die vijf schuiven staan met opzet dicht, omdat de vervangingslus in de bron erop kan blijven hangen. Gaan ze open, dan vult deze pagina zichzelf en verdwijnt dit blok. | In the original this page carries "Ratio - Trucks" (Electric, Hydrogen, Fossil fuel) and "Ratio - Vans" (Electric, Fossil fuel): five sliders from 0 to 100%. The engine does know this page — the group mob_companies2 is in its list — but returns it empty: those five sliders are deliberately closed, because the replacement loop in the source can hang on them. Once they open, this page fills itself and this block disappears. |
| 1043 | `controls.section.local` | Left rail (sliders) | Lokaal niveau - Individuele assets toevoegen | Local level - adding individual assets |
| 1044 | `controls.section.local.placeholder` | Left rail (sliders) | Nog niet gebouwd — hier komt het blok met de knoppen Zonnepark, Windpark en Buurtbatterij | Not built yet — the block with the Solar park, Wind park and Neighbourhood battery buttons goes here |
| 1045 | `controls.section.local.detail` | Left rail (sliders) | Die drie knoppen zetten in het origineel één park of één batterij los op de kaart; dat vraagt een netaansluiting tijdens de run (f_createGridConnectionDuringRuntime) en de GIS-polygonen, en die laag is niet geport. De vier schuiven hierboven zijn wél echt: die komen rechtstreeks uit de rekenmachine. | In the original those three buttons drop a single park or battery onto the map; that needs a grid connection during the run (f_createGridConnectionDuringRuntime) and the GIS polygons, and that layer is not ported. The four sliders above are real: they come straight from the engine. |
| 1046 | `controls.info.scenario` | Left rail (sliders) | Het scenario "{name}" zet in één klik een reeks schuiven op een vaste stand. Wat die standen zijn, leest u af aan de schuiven zelf zodra u het scenario kiest. | The scenario "{name}" sets a whole run of sliders to a fixed position in one click. Which positions those are, you read off the sliders themselves the moment you pick the scenario. |
| 1047 | `controls.info.slider` | Left rail (sliders) | De schuif "{name}" verandert een aanname van de doorrekening; het bereik dat u kunt kiezen komt uit de rekenmachine zelf. | The slider "{name}" changes one assumption of the calculation; the range you can choose comes from the engine itself. |
| 1048 | `controls.scenarioGroup` | Left rail (sliders) | Kies scenario | Choose scenario |
| 1049 | `controls.custom` | Left rail (sliders) | Custom | Custom |
| 1050 | `controls.typeAria` | Left rail (sliders) | Type | Type |
| 1051 | `controls.ehub.show` | Left rail (sliders) | De energiehub tonen | Show the energy hub |
| 1052 | `controls.ehub.notWired` | Left rail (sliders) | De energiehub is hier nog niet aangesloten | The energy hub is not wired up here yet |
| 1053 | `onboarding.aria` | Welcome splash | Welkom bij LUX energy twin | Welcome to LUX energy twin |
| 1054 | `onboarding.wholeYear` | Welcome splash | heel jaar | a whole year |
| 1055 | `onboarding.left` | Welcome splash | Links | On the left |
| 1056 | `onboarding.right` | Welcome splash | Rechts | On the right |
| 1057 | `onboarding.map` | Welcome splash | kaart | map |
| 1058 | `onboarding.cta` | Welcome splash | Aan de slag | Get started |
| 1059 | `slots.err.noStorage` | Scenario slots | Deze browser wil niets opslaan (privémodus of vol). Er is niets bewaard. | This browser will not store anything (private mode or full). Nothing was saved. |
| 1060 | `slots.err.noName` | Scenario slots | Geef het scenario eerst een naam. | Give the scenario a name first. |
| 1061 | `slots.err.notLoadedSave` | Scenario slots | De schuiven zijn nog niet geladen, dus er is niets om te bewaren. | The sliders have not loaded yet, so there is nothing to save. |
| 1062 | `slots.err.noSliders` | Scenario slots | Er staan nog geen schuiven op het scherm, dus er is niets om te bewaren. | There are no sliders on the screen yet, so there is nothing to save. |
| 1063 | `slots.err.full` | Scenario slots | Er passen {max} scenario's op dit apparaat. Verwijder er eerst een. | {max} scenarios fit on this device. Delete one first. |
| 1064 | `slots.err.notLoadedLoad` | Scenario slots | De schuiven zijn nog niet geladen, dus er is niets om in te laden. | The sliders have not loaded yet, so there is nothing to load. |
| 1065 | `slots.err.gone` | Scenario slots | Dat scenario staat niet meer op dit apparaat. | That scenario is no longer on this device. |
| 1066 | `onboarding.pitch.a` | Welcome splash | Sleep aan zon, wind, batterijen en vraag — en zie een␣ | Drag sun, wind, batteries and demand — and watch␣ |
| 1067 | `onboarding.pitch.b` | Welcome splash | ␣in seconden herrekenen. Volledig in de browser, zonder AnyLogic. | ␣recompute in seconds. Entirely in the browser, without AnyLogic. |
| 1068 | `onboarding.step1.b` | Welcome splash | ␣stel je het scenario in. | ␣is where you set the scenario. |
| 1069 | `onboarding.step2.b` | Welcome splash | ␣lezen de kengetallen en grafieken mee. | ␣the key figures and charts read along. |
| 1070 | `onboarding.step3.a` | Welcome splash | De␣ | The␣ |
| 1071 | `onboarding.step3.b` | Welcome splash | ␣toont de netinfrastructuur. | ␣shows the grid infrastructure. |
| 1072 | `onboarding.hint.a` | Welcome splash | Later terugzien? Klik op␣ | Want to see this again? Click␣ |
| 1073 | `onboarding.hint.b` | Welcome splash | ␣rechtsboven. | ␣at the top right. |
| 1074 | `capex.dialog.countA` | CAPEX asset dialog | Meegerekend:␣ | Counted:␣ |
| 1075 | `capex.dialog.countB` | CAPEX asset dialog | ␣van de␣ | ␣of the␣ |
| 1076 | `capex.dialog.countC` | CAPEX asset dialog | ␣assets die deze doorrekening heeft. | ␣assets this run has. |
| 1077 | `controls.customNote.a` | Left rail (sliders) | Een handmatige schuif zet het scenario op␣ | Moving a slider by hand sets the scenario to␣ |
| 1078 | `controls.customNote.b` | Left rail (sliders) | ␣en herrekent het jaar. | ␣and recomputes the year. |
| | **The ⓘ texts the engine does not serve (Auke, 27 Jul: "voeg overal waar er een i is de tekst toe")** | | | |
| 1079 | `controls.info.scenario.huidige` | ⓘ info popovers | Het huidige scenario bevat de energie dynamieken van dit moment. Dit omvat o.a. de huidige zonnepanelen, het aantal elektrische voertuigen per buurt, de energie consumptie profielen van bedrijven en de huidige gasconsumptie voor verwarming. | The current scenario holds the energy dynamics of this moment. That covers, among other things, the solar panels installed today, the number of electric vehicles per neighbourhood, the energy consumption profiles of the companies and the gas consumption for heating as it is now. |
| 1080 | `controls.info.scenario.toekomstplannen` | ⓘ info popovers | Dit scenario voert bij elk bedrijf de plannen uit die het zelf heeft opgegeven: extra zonnepanelen op het dak, een batterij, een andere aansluitcapaciteit en een ander verwarmingssysteem. De gezamenlijke buurtbatterij en de waterstofinstallatie blijven hier uit staan; die horen bij de twee scenario's eronder. | This scenario carries out, per company, the plans that company entered itself: extra solar panels on the roof, a battery, a different connection capacity and a different heating system. The shared neighbourhood battery and the hydrogen installation stay switched off here; they belong to the two scenarios below. |
| 1081 | `controls.info.scenario.buurtbatterij` | ⓘ info popovers | Hetzelfde als Toekomstplannen, en daar bovenop gaat de gezamenlijke buurtbatterij van het gebied aan. Die batterij laadt op als er stroom over is en levert weer terug als er tekort is, en vlakt zo het profiel van het hele gebied af. | The same as Future plans, and on top of that the area's shared neighbourhood battery is switched on. That battery charges when there is power to spare and gives it back when there is a shortfall, flattening the profile of the whole area. |
| 1082 | `controls.info.scenario.waterstof` | ⓘ info popovers | Hetzelfde als Toekomstplannen, en daar bovenop gaat de waterstofinstallatie aan, die van stroom waterstof maakt. Bij bedrijven die nieuwe elektrische vrachtwagens in hun plannen hebben staan, gaat ongeveer de helft daarvan op waterstof rijden in plaats van op stroom. | The same as Future plans, and on top of that the hydrogen installation is switched on, which turns electricity into hydrogen. At companies whose plans contain new electric trucks, about half of those run on hydrogen instead of on electricity. |
| 1083 | `controls.info.scenario.netcongestie2030` | ⓘ info popovers | Een beeld van de wijk in 2030 zonder opslag: de helft van de daken heeft zonnepanelen, 6 van de 10 woningen verwarmen met een warmtepomp, 4 van de 10 koken elektrisch, 3 van de 10 rijden elektrisch en alle openbare laadpalen staan aan. Thuisbatterijen zijn er niet en de buurtbatterijen staan uit. | A picture of the neighbourhood in 2030 without storage: half of the roofs carry solar panels, 6 in 10 homes heat with a heat pump, 4 in 10 cook electrically, 3 in 10 drive electric and every public charging point is switched on. There are no home batteries and the neighbourhood batteries are off. |
| 1084 | `controls.info.scenario.oplossing2030` | ⓘ info popovers | Dezelfde wijk in 2030 als het scenario erboven, maar nu mét opslag: elk huis met zonnepanelen krijgt er een thuisbatterij bij en de drie buurtbatterijen staan aan. Zonnepanelen, warmtepompen, elektrisch koken en elektrisch rijden staan precies gelijk, zodat het verschil alleen de opslag is. | The same neighbourhood in 2030 as the scenario above, but now with storage: every house with solar panels also gets a home battery, and the three neighbourhood batteries are switched on. Solar panels, heat pumps, electric cooking and electric driving are set exactly the same, so the only difference is the storage. |
| 1085 | `controls.info.slider.householdHtDistrictHeating` | ⓘ info popovers | Met deze schuif stel je in welk deel van de woningen verwarmt via een warmtenet op hoge temperatuur. Dat gaat zowel over het verwarmen van de ruimtes als over warm water: de woning krijgt er een afleverset voor, in plaats van een eigen ketel of warmtepomp. | This slider sets what share of the homes is heated through a high-temperature heat network. That covers both space heating and hot water: the home gets a delivery set for it instead of its own boiler or heat pump. |
| 1086 | `controls.info.slider.householdLtDistrictHeating` | ⓘ info popovers | Deze regel laat zien welk deel van de woningen vandaag op een warmtenet op lage temperatuur zit. Hij is niet te verzetten: het oorspronkelijke model kan dit type niet bouwen, dus hem omhoog zetten zou de verwarming uit die woningen halen zonder er iets voor terug te zetten. | This row shows what share of the homes is on a low-temperature heat network today. It cannot be moved: the original model cannot build this type, so raising it would take the heating out of those homes without putting anything back. |
| 1087 | `controls.info.slider.companyGasBurner` | ⓘ info popovers | Met deze schuif stel je in welk deel van de bedrijven verwarmt met een gasketel. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. | This slider sets what share of the companies heats with a gas boiler. That covers space heating, the demand for hot water and any heat used in business processes. |
| 1088 | `controls.info.slider.companyHybridHeatpump` | ⓘ info popovers | Met deze schuif stel je in welk deel van de bedrijven verwarmt met een hybride warmtepomp: een warmtepomp met een gasbrander ernaast. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. | This slider sets what share of the companies heats with a hybrid heat pump: a heat pump with a gas burner alongside it. That covers space heating, the demand for hot water and any heat used in business processes. |
| 1089 | `controls.info.slider.companyHeatPump` | ⓘ info popovers | Met deze schuif stel je in welk deel van de bedrijven verwarmt met een elektrische warmtepomp. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen; die warmte komt dan uit stroom in plaats van uit gas. | This slider sets what share of the companies heats with an electric heat pump. That covers space heating, the demand for hot water and any heat used in business processes; that heat then comes from electricity instead of from gas. |
| 1090 | `controls.info.slider.companyDistrictHeating` | ⓘ info popovers | Met deze schuif stel je in welk deel van de bedrijven verwarmt via een warmtenet op hoge temperatuur. Is er voor dat net geen warmtebron ingesteld, dan telt de geleverde warmte als import van buiten het gebied. | This slider sets what share of the companies is heated through a high-temperature heat network. If no heat source is set for that network, the delivered heat counts as import from outside the area. |
| 1091 | `controls.info.slider.companyEboiler` | ⓘ info popovers | Deze regel hoort bij bedrijven die verwarmen met een elektrische boiler. Hij is niet te verzetten: ook in het oorspronkelijke model doet deze schuif niets, en hem hier werkend maken zou een rekenregel verzinnen die nergens bestaat. | This row belongs to companies that heat with an electric boiler. It cannot be moved: in the original model this slider does nothing either, and making it work here would invent a calculation that exists nowhere. |
| 1092 | `controls.info.slider.companyCustomHeating` | ⓘ info popovers | Deze regel laat zien welk deel van de bedrijven verwarmt met een eigen, samengesteld systeem: meerdere warmtebronnen naast elkaar, of een andere ingewikkelde situatie. Zo'n systeem is niet door één ander systeem te vervangen, dus deze regel is wel af te lezen maar niet te verzetten. | This row shows what share of the companies heats with its own, composite system: several heat sources side by side, or another complicated situation. Such a system cannot be swapped for one single other system, so this row can be read but not moved. |
| 1093 | `controls.info.slider.companySpreadCharging` | ⓘ info popovers | Zet je dit aan, dan laden de voertuigen van alle bedrijven in het gebied slim: ze laden zo hard als er nog ruimte is binnen de aansluiting, in plaats van meteen op vol vermogen. Zou de accu daardoor niet op tijd vol zijn, dan wordt aan het eind alsnog op vol vermogen geladen. | Switch this on and the vehicles of every company in the area charge smartly: they charge as hard as there is still room within the connection, instead of going to full power straight away. If the battery would then not be full in time, it still charges at full power at the end. |
| | **Chart download names — the id in the PNG file name and the download aria-label** | | | |
| 1094 | `chart.name.monthBalance` | Results panel | maandbalans | month balance |
| 1095 | `chart.name.yearBalance` | Results panel | jaarbalans | year balance |
| 1096 | `chart.name.building` | Scope panel (map click) | pand | building |
| 1097 | `common.on` | Toggle control | aan | on |
| 1098 | `mapLegend.title` | Map legend | LEGENDA | LEGEND |
| | **Mode ids in download names — the raw state id that used to leak into the PNG name** | | | |
| 1099 | `mode.jaar` | Chart internals | jaar | year |
| 1100 | `mode.maand` | Chart internals | maand | month |
| 1101 | `mode.zomer` | Chart internals | zomer | summer |
| 1102 | `mode.winter` | Chart internals | winter | winter |
| 1103 | `mode.seizoen` | Chart internals | seizoen | season |
| 1104 | `mode.dagnacht` | Chart internals | dag-nacht | day-night |
| 1105 | `mode.week` | Chart internals | week | week |
| 1106 | `mode.weekweekend` | Chart internals | week-weekend | week-weekend |
| 1107 | `mode.zomerwinter` | Chart internals | zomer-winter | summer-winter |
| 1108 | `mode.hoogste` | Chart internals | hoogste afname | highest import |
| 1109 | `mode.laagste` | Chart internals | laagste afname | lowest import |
| 1110 | `mode.nacht` | Chart internals | nacht | night |
| 1111 | `mode.dag` | Chart internals | dag | day |
| 1112 | `mode.weekdagen` | Chart internals | weekdagen | weekdays |
| 1113 | `mode.weekend` | Chart internals | weekend | weekend |
