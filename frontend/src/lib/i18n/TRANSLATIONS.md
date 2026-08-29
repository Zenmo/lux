# UI strings — Dutch and English, all 1224 rows

Generated from `frontend/src/lib/i18n/labels.ts` (A-16 · make the interface bilingual).
It is the review sheet for the English column: the Dutch is frozen, so mark only the EN cells you
want changed and the change lands in `labels.ts` at the same key.

Reading the table:

- **`␣`** marks a leading or trailing SPACE that the string really has — those rows are glued to a
  value at runtime (`Page ␣` + `3/7`), so the space must survive translation.
- `{n}`, `{id}`, `{start}` … are placeholders the code fills in; they must appear in the English too.
- Units (kW, kWh, MWh, kWp), function names (`f_setMapOverlay`) and endpoints (`/results`) are not
  translated on purpose.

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
| 13 | `results.chart.netbelasting` | Net | Grid |
| 14 | `results.chart.sankey` | Stromen | Flows |
| 15 | `results.chart.batteries` | Opslag | Storage |
| 16 | `results.chart.gto` | GTO | GTO |
| 17 | `results.chart.energyCosts` | Energie kosten | Energy costs |
| 18 | `results.chart.connectionCosts` | Aansluiting | Connection |
| 19 | `results.chart.capexOpex` | CAPEX | CAPEX |
| 20 | `results.chart.totalCosts` | Totaal | Total |
| 21 | `results.chart.co2` | CO2 Uitstoot | CO2 emissions |
| 22 | `results.chart.balans` | Balans | Balance |
| 23 | `results.chart.apparaten` | Apparaten | Devices |
| 24 | `results.chart.gelijktijdigheid` | Gelijktijdigheid | Coincidence |
| 25 | `results.chart.kpiSummary` | Kengetallen | Key figures |
| | **KPI strip (remake: the redesigned KPISummary tiles; wording kept from lux2)** | | |
| 26 | `results.kpi.production` | Productie | Production |
| 27 | `results.kpi.consumption` | Verbruik | Consumption |
| 28 | `results.kpi.import` | Import | Import |
| 29 | `results.kpi.export` | Export | Export |
| 30 | `results.kpi.selfConsumption` | Zelfconsumptie | Self-consumption |
| 31 | `results.kpi.selfSufficiency` | Zelfvoorziening | Self-sufficiency |
| 32 | `results.kpi.selfSufficiencyContext` | over alle energiedragers | across all energy carriers |
| 33 | `results.kpi.balanceClosure` | Balanssluiting | Balance closure |
| 34 | `results.kpi.balanceClosureContext` | import + productie − (export + verbruik + Δopslag) | import + production − (export + consumption + Δstorage) |
| | **Slider pages (remake: gr_pageIndicator / f_updatePageIndicator)** | | |
| 35 | `controls.page.prefix` | Pagina␣ | Page␣ |
| 36 | `controls.page.previous` | Vorige pagina | Previous page |
| 37 | `controls.page.next` | Volgende pagina | Next page |
| | **Empty / blocked states** | | |
| 38 | `results.chart.sourcePrefix` | Bron:␣ | Source:␣ |
| 39 | `results.chart.noEngineData` | nog geen engine-data | no engine data yet |
| | **Map overlays (remake: gr_mapOverlayButtons / map_mapOverlayTypeToName, OL_MapOverlayTypes)** | | |
| 40 | `map.overlay.toggle` | Lagen | Layers |
| 41 | `map.overlay.group` | Kaartlagen | Map layers |
| 42 | `map.overlay.legendTitle` | LEGENDA | LEGEND |
| 43 | `map.overlay.default` | Standaard | Default |
| 44 | `map.overlay.default.note` | Alle panden in de LUX-accentkleur; geen waarde-codering. | All buildings in the LUX accent colour; no value coding. |
| 45 | `map.overlay.electricityConsumption` | Elektr. consumptie | Electr. consumption |
| 46 | `map.overlay.electricityConsumption.note` | Jaarverbruik per pand uit de doorrekening (som van zijn aansluitingen). | Annual consumption per building from the model run (the sum of its grid connections). |
| 47 | `map.overlay.pvProduction` | PV opwek | PV generation |
| 48 | `map.overlay.pvProduction.note` | Jaaropwek per pand. De API serveert geen opgesteld vermogen (kWp), dus de kWp-drempel van het origineel is omgerekend met 0,9 MWh per kWp per jaar. | Annual generation per building. The API does not serve installed capacity (kWp), so the original kWp threshold is converted using 0.9 MWh per kWp per year. |
| 49 | `map.overlay.gridNeighbours` | Netburen | Grid neighbours |
| 50 | `map.overlay.gridNeighbours.note` | Eén kleur + één nummer per MS-ring (netknoop van type SUBMV): het pand, zijn trafo en alles wat verder aan die ring hangt krijgen dezelfde kleur. Panden en transformatoren die onder geen enkele ring vallen zijn onbekend. | One colour + one number per MV ring (a grid node of type SUBMV): the building, its transformer and everything else on that ring share one colour. Buildings and transformers that sit under no ring are unknown. |
| 51 | `map.overlay.congestion` | Congestie | Congestion |
| 52 | `map.overlay.congestion.note` | Belastingsgraad van de trafo achter het pand: piek gedeeld door capaciteit. | Load factor of the transformer behind the building: peak divided by capacity. |
| 53 | `map.overlay.energyLabel` | Energielabel | Energy label |
| 54 | `map.overlay.energyLabel.note` | De engine kent het label (p_energyLabel A–G), maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt. | The engine knows the label (p_energyLabel A–G), but /results does not serve it. Disabled until the backend sends it along. |
| 55 | `map.overlay.parkingType` | Parkeertype | Parking type |
| 56 | `map.overlay.parkingType.note` | De loader kent eigen oprit per woning, maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt. | The loader knows whether a home has its own driveway, but /results does not serve it. Disabled until the backend sends it along. |
| 57 | `map.overlay.custom` | OVERSCHRIJF DIT VELD | OVERWRITE THIS FIELD |
| 58 | `map.overlay.custom.note` | Lege haak voor projectspecifieke kleuring; dit project vult hem niet in. | An empty hook for project-specific colouring; this project does not fill it in. |
| 59 | `map.overlay.needsYearRun` | Dit overzicht wordt pas beschikbaar na het uitvoeren van een jaarsimulatie. In plaats daarvan is de standaard kaart geselecteerd. | This overview only becomes available after running a year simulation. The default map has been selected instead. |
| 60 | `map.overlay.unknown` | onbekend / geen waarde | unknown / no value |
| 61 | `map.overlay.loopPrefix` | Lus␣ | Loop␣ |
| 62 | `map.overlay.rankHint` | Nummer op het pand = klasse uit deze legenda (niet alleen kleur). | The number on the building = the class from this legend (not colour alone). |
| 63 | `map.overlay.congestion.direction` | Type belasting: | Load type: |
| 64 | `map.overlay.congestion.afname` | Afname | Offtake |
| 65 | `map.overlay.congestion.teruglevering` | Teruglevering | Feed-in |
| 66 | `map.overlay.congestion.beide` | Beide | Both |
| | **Multi-GC building click (remake: f_selectBuilding / gr_multipleBuildingInfo, spec §8)** | | |
| 67 | `map.building.multiTitle` | Pand met {n} adressen: {id} | Building with {n} addresses: {id} |
| 68 | `map.building.pickerHint` | Kies een adres, of bekijk het pandtotaal. | Pick an address, or view the building total. |
| 69 | `map.building.accumulated` | Alle adressen samen | All addresses together |
| 70 | `map.building.accumulatedStatus` | Je kijkt naar de som van alle {n} addressen in dit pand | You are looking at the sum of all {n} addresses in this building |
| 71 | `map.building.next` | Volgend adres | Next address |
| 72 | `map.building.previous` | Vorig adres | Previous address |
| 73 | `map.building.viewingConnection` | Je kijkt naar: de aansluiting van {address} | You are looking at: the grid connection of {address} |
| 74 | `map.building.viewingNth` | Je kijkt naar het {k}e adres in het geselecteerde pand | You are looking at address no. {k} in the selected building |
| 75 | `map.building.unknownAddress` | Onbekend adres | Unknown address |
| 76 | `map.building.notInEngine` | geen engine-aansluiting | no engine connection |
| 77 | `map.building.close` | Sluiten | Close |
| 78 | `map.selection.clear` | Selectie wissen | Clear selection |
| | **GridNode click: what hangs directly under it (lux2, issue #151)** | | |
| 79 | `map.node.title` | {type}: {id} | {type}: {id} |
| 80 | `map.node.hint` | Direct aangesloten, één stap stroomafwaarts. Kies er een om zijn resultaten te zien. | Directly connected, one step downstream. Pick one to see its results. |
| 81 | `map.node.empty` | Er hangt niets onder deze trafo. | Nothing hangs under this node. |
| 82 | `map.node.self` | Deze trafo zelf | This node itself |
| 83 | `map.node.selfSub` | Resultaten van {id} | Results for {id} |
| 84 | `map.node.loops` | Netlussen (MS-ringen) | Grid loops (MV rings) |
| 85 | `map.node.loopsNote` | Een netlus staat op dezelfde plek als deze trafo en wordt niet op de kaart getekend — daarom staat hij hier apart. | A grid loop sits at this node’s own coordinates and is not drawn on the map — which is why it is listed separately here. |
| 86 | `map.node.nodes` | Trafo’s en stations | Transformers and stations |
| 87 | `map.node.conns` | Aansluitingen | Grid connections |
| 88 | `map.node.childCount` | {n} onderliggend | {n} downstream |
| 89 | `map.node.childCountNone` | einde van de keten | end of the chain |
| 90 | `map.node.load` | Belasting {pct} | Load {pct} |
| 91 | `map.node.loadUnknown` | geen belastingsgraad | no load ratio |
| 92 | `map.node.capacity` | {kW} kW | {kW} kW |
| 93 | `map.node.inactive` | inactief | inactive |
| 94 | `map.node.notInEngine` | niet in de engine | not in the engine |
| 95 | `map.node.up` | Naar bovenliggende trafo | To the upstream node |
| 96 | `map.node.search` | Zoek in deze lijst | Search this list |
| 97 | `map.node.noMatch` | Niets gevonden voor “{q}”. | Nothing found for “{q}”. |
| 98 | `map.node.more` | Toon alle {n} | Show all {n} |
| 99 | `map.node.less` | Toon minder | Show fewer |
| 100 | `map.node.variant` | Ontwerp | Design |
| 101 | `map.node.variantHint` | Vergelijk de ontwerpen — dit lint hoort bij de vergelijkbranch en verdwijnt met de gekozen variant. | Compare the designs — this strip belongs to the comparison branch and disappears with the chosen variant. |
| 102 | `map.node.variantUrl` | ?{param}={v} | ?{param}={v} |
| | **Building-total (coop) scope in the results panel** | | |
| 103 | `results.scope.buildingPrefix` | pand :␣ | building :␣ |
| 104 | `scope.coop.title` | Pand (alle aansluitingen) | Building (all grid connections) |
| 105 | `scope.coop.members` | {n} aansluitingen samengeteld door de engine | {n} grid connections aggregated by the engine |
| 106 | `scope.coop.peakNote` | De piek is de collectieve piek van de engine, niet de som van de losse pieken. | The peak is the collective peak of the engine, not the sum of the individual peaks. |
| | **GC filter / group select (remake: gr_filterInterface, spec §6; OL_FilterOptionsGC)** | | |
| 107 | `filter.panel.title` | MAAK EEN SELECTIE VAN GEBOUWEN | SELECT A SET OF BUILDINGS |
| 108 | `filter.panel.optionsHeader` | Filteropties | Filter options |
| 109 | `filter.panel.activeHeader` | Active filters | Active filters |
| 110 | `filter.panel.noneActive` | Geen Actieve Filters. | No active filters. |
| 111 | `filter.panel.placeholder` | - | - |
| 112 | `filter.panel.open` | Filters | Filters |
| 113 | `filter.panel.close` | Filterpaneel sluiten | Close filter panel |
| 114 | `filter.panel.matchCount` | {n} aansluitingen in de selectie | {n} grid connections in the selection |
| 115 | `filter.panel.census` | {n} aansluitingen | {n} grid connections |
| 116 | `filter.panel.blockedHeader` | Nog niet beschikbaar | Not available yet |
| 117 | `filter.panel.extraHeader` | Op gemeten waarden (lux2) | By measured values (lux2) |
| 118 | `filter.button.clearAll` | Verwijder alle filters | Remove all filters |
| 119 | `filter.button.manual` | Handmatige selectie | Manual selection |
| 120 | `filter.button.manualDone` | Selectie voltooien | Finish selection |
| 121 | `filter.button.clearManual` | Wis handmatige selectie | Clear manual selection |
| 122 | `filter.title.mode` | FILTERMODUS | FILTER MODE |
| 123 | `filter.overlay.blockExplanation` | In filtermodus kun je geen scenario instelling aanpassen | In filter mode you cannot change a scenario setting |
| 124 | `filter.prompt.loop` | Selecteer een lus | Select a loop |
| 125 | `filter.prompt.neighbourhood` | Selecteer een buurt | Select a neighbourhood |
| 126 | `filter.prompt.manual` | (De)Selecteer gebouwen | (De)select buildings |
| 127 | `filter.error.noResults` | Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd. | The selected filter returns no results. The filter has been deactivated. |
| 128 | `filter.status.loopOne` | Geselecteerde lus: {id} | Selected loop: {id} |
| 129 | `filter.status.loopMany` | Meerdere lussen geselecteerd. | Several loops selected. |
| 130 | `filter.status.loopNone` | Geen lus geselecteerd. | No loop selected. |
| 131 | `filter.status.nbhOne` | Geselecteerde buurt: {id} | Selected neighbourhood: {id} |
| 132 | `filter.status.nbhMany` | Meerdere buurten geselecteerd. | Several neighbourhoods selected. |
| 133 | `filter.status.nbhNone` | Geen buurt geselecteerd. | No neighbourhood selected. |
| 134 | `filter.status.manualCount` | {sel} handmatig toegevoegd · {des} afgevinkt | {sel} added by hand · {des} unticked |
| | **Filter option names (remake: map_filterOptionUINames, verbatim)** | | |
| 135 | `filter.option.houses` | Woonhuizen | Houses |
| 136 | `filter.option.houses.note` | Het GC-type uit de engine (GCHouse) — sinds G3-U6 staat het in /results, dus dit is de test van het origineel zelf, geen benadering. | The GC type from the engine (GCHouse) — since G3-U6 it is in /results, so this is the test of the original itself, not an approximation. |
| 137 | `filter.option.companies` | Bedrijfspanden | Business premises |
| 138 | `filter.option.companies.note` | Het GC-type uit de engine (GCUtility), rechtstreeks uit /results. | The GC type from the engine (GCUtility), straight from /results. |
| 139 | `filter.option.detailed` | Met bekende data | With known data |
| 140 | `filter.option.detailed.note` | De engine kent p_owner.p_detailedCompany, maar /results serveert geen eigenaar. Uitgeschakeld tot de backend het meestuurt. | The engine knows p_owner.p_detailedCompany, but /results serves no owner. Disabled until the backend sends it along. |
| 141 | `filter.option.nonDetailed` | Met geschatte data | With estimated data |
| 142 | `filter.option.nonDetailed.note` | De keerzijde van "Met bekende data" — zelfde ontbrekende veld, zelfde blokkade. | The flip side of "With known data" — same missing field, same blocker. |
| 143 | `filter.option.hasPv` | Met zonnepanelen | With solar panels |
| 144 | `filter.option.hasPv.note` | AFGELEID: de engine test op een actieve PV-assetstroom; hier op jaaropwek > 0. De tweede helft van de test — de slider-zonneparken buiten de selectie houden — is wél exact: isSliderGC en het ontbreken van een GIS-object komen sinds G3-U6/U5 uit de engine. | DERIVED: the engine tests for an active PV asset flow; here it tests annual generation > 0. The second half of the test — keeping the slider solar farms out of the selection — IS exact: isSliderGC and the absence of a GIS object have come from the engine since G3-U6/U5. |
| 145 | `filter.option.hasTransport` | Met voertuigen | With vehicles |
| 146 | `filter.option.hasTransport.note` | De engine kent c_vehicleAssets per aansluiting, maar /results serveert geen assetlijst. Per aansluiting op te vragen via /scope — 225 losse calls, dus niet als bulkfilter. | The engine knows c_vehicleAssets per grid connection, but /results serves no asset list. It can be requested per connection via /scope — 225 separate calls, so not as a bulk filter. |
| 147 | `filter.option.hasEv` | Met EV | With EV |
| 148 | `filter.option.hasEv.note` | Idem via c_electricVehicles. In het origineel bovendien onvolledig (ghost-EVs vallen erbuiten) — een bekende beperking, geen bug van deze port. | The same via c_electricVehicles. In the original it is incomplete as well (ghost EVs fall outside it) — a known limitation, not a bug of this port. |
| 149 | `filter.option.gridLoop` | In de aangewezen 'lus' | In the designated 'loop' |
| 150 | `filter.option.gridLoop.note` | Klik een pand op de kaart: de ouderketen tot het MS-station bepaalt de lus, en alle aansluitingen op die lus komen in de selectie. | Click a building on the map: the parent chain up to the MV substation determines the loop, and every grid connection on that loop enters the selection. |
| 151 | `filter.option.neighbourhood` | In de aangewezen 'buurt' | In the designated 'neighbourhood' |
| 152 | `filter.option.neighbourhood.note` | Vergt de REGION-GIS-objecten (buurten) van het model; /geo v2 serveert knopen, aansluitingen en gebouwen — geen regio's. Uitgeschakeld tot de backend ze meestuurt. | Requires the REGION GIS objects (neighbourhoods) of the model; /geo v2 serves nodes, grid connections and buildings — no regions. Disabled until the backend sends them along. |
| 153 | `filter.option.manual` | Handmatige selectie | Manual selection |
| 154 | `filter.option.manual.note` | Klik panden aan en uit op de kaart; werkt aftrekkend bovenop de andere filters. | Click buildings on and off on the map; it works subtractively on top of the other filters. |
| 155 | `filter.option.gcType` | Type aansluiting | Connection type |
| 156 | `filter.option.gcType.note` | lux2-eigen: de engine meldt per aansluiting zijn klasse. De remake-enum kent alleen woonhuis en bedrijfspand; deze regel opent de overige klassen die dit gebied echt bevat. | lux2-own: the engine reports the class of every grid connection. The remake enum knows only house and business premises; this row opens up the other classes this area really contains. |
| 157 | `filter.option.consumptionAbove` | Verbruik boven… | Consumption above… |
| 158 | `filter.option.consumptionAbove.note` | lux2-eigen: jaarverbruik van de aansluiting boven de ingestelde drempel. | lux2-own: annual consumption of the grid connection above the set threshold. |
| 159 | `filter.option.peakAbove` | Piek afname boven… | Peak offtake above… |
| 160 | `filter.option.peakAbove.note` | lux2-eigen: piekafname van de aansluiting boven de ingestelde drempel. | lux2-own: peak offtake of the grid connection above the set threshold. |
| 161 | `filter.option.netExporter` | Netto teruglevering | Net feed-in |
| 162 | `filter.option.netExporter.note` | lux2-eigen: aansluitingen die over het jaar meer teruggeven dan afnemen. | lux2-own: grid connections that feed back more over the year than they take off. |
| | **Grouped results (the ad-hoc coop f_applyFilter builds over a selection of >1 connections)** | | |
| 163 | `scope.selection.title` | Selectie (groep aansluitingen) | Selection (group of grid connections) |
| 164 | `results.scope.selectionPrefix` | selectie :␣ | selection :␣ |
| 165 | `filter.selection.header` | Selectie | Selection |
| 166 | `filter.selection.empty` | Nog geen aansluitingen geselecteerd. | No grid connections selected yet. |
| 167 | `filter.selection.more` | +{n} meer | +{n} more |
| 168 | `filter.selection.single` | Eén aansluiting — de groepsresultaten vragen er minstens twee. | One grid connection — the group results need at least two. |
| | **G4-④ Bedrijfsscherm (remake: UI_company)** | | |
| 169 | `company.title` | Bedrijfsaansluiting | Business connection |
| 170 | `company.selectConnection` | Geselecteerde Aansluiting: | Selected connection: |
| 171 | `company.back` | Terug naar hoofdscherm | Back to main screen |
| 172 | `company.notACompany` | Dit is geen bedrijfsaansluiting — het bedrijfsscherm geldt alleen voor bedrijven. | This is not a business connection — the business screen applies to companies only. |
| 173 | `company.coverage` | {live} van {total} knoppen van dit scherm werken; {blocked} staan uit met reden. | {live} of {total} controls on this screen work; {blocked} are switched off with a reason. |
| 174 | `company.blockedHeading` | Nog niet beschikbaar | Not available yet |
| 175 | `company.showSources` | Toon bronfuncties | Show source functions |
| 176 | `company.recomputing` | jaar wordt herrekend… | recomputing the year… |
| 177 | `company.simulateYear` | Simuleer jaar voor KPI's | Simulate a year for KPIs |
| 178 | `company.resultsHeading` | Resultaten van deze aansluiting | Results for this grid connection |
| 179 | `company.capacity.physical` | Fysieke capaciteit | Physical capacity |
| 180 | `company.capacity.delivery` | Contract capaciteit afname | Contracted capacity offtake |
| 181 | `company.capacity.feedin` | Contract capaciteit teruglevering | Contracted capacity feed-in |
| 182 | `company.inactive` | Deze aansluiting is niet actief in dit scenario — er zijn geen resultaten. | This grid connection is not active in this scenario — there are no results. |
| 183 | `company.rejected` | De engine heeft deze waarde geweigerd | The engine refused this value |
| | **Grouped results with a hub origin (the same 'coop' scope, a different heading)** | | |
| 184 | `scope.hub.title` | Energiehub (deelnemers) | Energy hub (participants) |
| 185 | `scope.contract.title` | Capaciteitsdeling (twee aansluitingen) | Capacity sharing (two grid connections) |
| | **G4-⑤ Energy-hub configurator (remake: tabEHub gr_hubSliders + gr_nfatoSettings, UI_EnergyHub)** | | |
| 186 | `ehub.panel.title` | ENERGY HUB | ENERGY HUB |
| 187 | `ehub.panel.open` | Energiehub | Energy hub |
| 188 | `ehub.panel.close` | Energiehub-paneel sluiten | Close energy-hub panel |
| 189 | `ehub.start.title` | Start een energiehub | Start an energy hub |
| 190 | `ehub.start.subtitle` | Groepeer bedrijven, verken GTO's en collectieve assets | Group companies, explore GTOs and collective assets |
| 191 | `ehub.loadScenario.title` | Scenario laden | Load scenario |
| 192 | `ehub.loadScenario.subtitle` | Laad een opgeslagen scenario in | Load a saved scenario |
| 193 | `ehub.loadScenario.note` | Er zijn nog geen scenario's opgeslagen. Opslaan en laden loopt in het origineel via AnyLogic-gebruikersbestanden (f_saveScenario / f_initializeUserSavedScenarios); die laag is niet geport, dus de knop kan niets laden. | No scenarios have been saved yet. In the original, saving and loading runs through AnyLogic user files (f_saveScenario / f_initializeUserSavedScenarios); that layer has not been ported, so the button has nothing to load. |
| 194 | `ehub.capacitySharing.header` | Capaciteitsdeling | Capacity sharing |
| 195 | `ehub.capacitySharing.subtitle` | Deel netcapaciteit tussen bedrijven | Share grid capacity between companies |
| 196 | `ehub.addNfato` | Voeg non-firm ATO toe | Add non-firm ATO |
| 197 | `ehub.removeAll` | Verwijder alles | Remove everything |
| | **Selectiemodus (EHUBSELECTION) en het hub-dashboard (EHUB)** | | |
| 198 | `ehub.title.selection` | ENERGIEHUB SAMENSTELLEN | BUILD AN ENERGY HUB |
| 199 | `ehub.selection.prompt` | Klik de gebouwen aan die in de energiehub komen. | Click the buildings that will join the energy hub. |
| 200 | `ehub.selection.count` | {n} aansluitingen in de hub | {n} grid connections in the hub |
| 201 | `ehub.selection.finalize` | Energiehub voltooien | Finish the energy hub |
| 202 | `ehub.selection.cancel` | Annuleer configuratie | Cancel configuration |
| 203 | `ehub.selection.needTwo` | Een energiehub vraagt minstens twee aansluitingen. | An energy hub needs at least two grid connections. |
| 204 | `ehub.dashboard.title` | Energy Hub Configurator | Energy Hub Configurator |
| 205 | `ehub.dashboard.members` | Deelnemers | Participants |
| 206 | `ehub.dashboard.others` | + {n} anderen | + {n} others |
| 207 | `ehub.dashboard.reconfigure` | Herconfigureer de energiehub | Reconfigure the energy hub |
| 208 | `ehub.dashboard.exit` | Terug naar Hoofdscherm | Back to Main Screen |
| 209 | `ehub.dashboard.collective` | De resultaten rechts zijn de COLLECTIEVE waarden van de engine over deze deelnemers, niet de som van de losse pieken. | The results on the right are the COLLECTIVE values of the engine over these participants, not the sum of the individual peaks. |
| 210 | `ehub.dashboard.saveLoad` | Bewaar een scenario | Save a scenario |
| 211 | `ehub.dashboard.saveLoad.note` | Scenario’s opslaan en laden hangt aan AnyLogic-gebruikersbestanden; niet geport, dus uitgeschakeld. | Saving and loading scenarios hangs off AnyLogic user files; not ported, so disabled. |
| | **gr_nfatoSettings — de capaciteitsdeling-modal** | | |
| 212 | `ehub.nfato.title` | Capaciteitsdeling instellen | Set up capacity sharing |
| 213 | `ehub.nfato.pickReceiving` | Klik het bedrijf dat capaciteit gaat ontvangen | Click the company that will receive capacity |
| 214 | `ehub.nfato.pickReceivingReset` | Klik op een gebouw dat capaciteit gaat ontvangen | Click a building that will receive capacity |
| 215 | `ehub.nfato.pickSending` | Klik op een gebouw dat zijn capaciteit gaat afstaan | Click a building that will give up its capacity |
| 216 | `ehub.nfato.receivingChosen` | {id} zal ontvangen | {id} will receive |
| 217 | `ehub.nfato.sendingChosen` | {id} zal leveren | {id} will supply |
| 218 | `ehub.nfato.receivingLabel` | Ontvangende aansluiting | Receiving grid connection |
| 219 | `ehub.nfato.sendingLabel` | Leverende aansluiting | Supplying grid connection |
| 220 | `ehub.nfato.pickOnMap` | Klik op de kaart, of kies hieronder | Click on the map, or pick below |
| 221 | `ehub.nfato.dropdownPlaceholder` | — kies een aansluiting — | — pick a grid connection — |
| 222 | `ehub.nfato.weekendDistinction` | Verschil week & weekend | Distinguish week & weekend |
| 223 | `ehub.nfato.direction` | Richting | Direction |
| 224 | `ehub.nfato.direction.afname` | Afname | Offtake |
| 225 | `ehub.nfato.direction.teruglevering` | Teruglevering | Feed-in |
| 226 | `ehub.nfato.direction.beide` | Beide | Both |
| 227 | `ehub.nfato.startTime` | Start tijd (uur) | Start time (hour) |
| 228 | `ehub.nfato.endTime` | Eind tijd (uur) | End time (hour) |
| 229 | `ehub.nfato.capacity` | Capaciteit (kW) | Capacity (kW) |
| 230 | `ehub.nfato.columnWeek` | Week | Week |
| 231 | `ehub.nfato.columnWeekend` | Weekend | Weekend |
| 232 | `ehub.nfato.confirm` | Voltooi capaciteitsdeling contract | Complete capacity-sharing contract |
| 233 | `ehub.nfato.cancel` | Annuleer | Cancel |
| 234 | `ehub.nfato.window` | Van {start}:00 tot {end}:00 · {cap} kW | From {start}:00 to {end}:00 · {cap} kW |
| 235 | `ehub.nfato.nightWrap` | Starttijd na eindtijd betekent 's nachts delen — dat is precies wat de engine doet. | A start time after the end time means sharing overnight — which is exactly what the engine does. |
| | **Contracten en de stromen die eruit komen** | | |
| 236 | `ehub.contracts.header` | Contractuele capaciteitsdeling | Contractual capacity sharing |
| 237 | `ehub.contracts.none` | Nog geen capaciteitsdeling. | No capacity sharing yet. |
| 238 | `ehub.contracts.row` | {sending} → {receiving} | {sending} → {receiving} |
| 239 | `ehub.contracts.mode` | Richting: {mode} | Direction: {mode} |
| 240 | `ehub.flows.header` | Gemeten capaciteit na het contract | Measured capacity after the contract |
| 241 | `ehub.flows.receiving` | Ontvangt | Receives |
| 242 | `ehub.flows.sending` | Levert | Supplies |
| 243 | `ehub.flows.own` | Eigen aansluitcapaciteit | Own connection capacity |
| 244 | `ehub.flows.now` | Nu contractueel | Contracted now |
| 245 | `ehub.flows.shared` | Waarvan gedeeld (dit uur) | Of which shared (this hour) |
| 246 | `ehub.flows.profile` | Gedeeld per uur (week) | Shared per hour (week) |
| 247 | `ehub.flows.peak` | Piek gedeeld | Peak shared |
| 248 | `ehub.flows.note` | De engine telt de gedeelde capaciteit bij getContractedDeliveryCapacity_kW op; het verschil hieronder is precies wat het contract verplaatst. | The engine adds the shared capacity to getContractedDeliveryCapacity_kW; the difference below is exactly what the contract moves. |
| 249 | `ehub.flows.viewCollective` | Bekijk de twee samen | View the two together |
| | **Foutmeldingen — Nederlandse uitleg + de verbatim zin van de engine erachter** | | |
| 250 | `ehub.error.needTwo` | Kies eerst twee verschillende aansluitingen: één die ontvangt en één die levert. | First pick two different grid connections: one that receives and one that supplies. |
| 251 | `ehub.error.sameGc` | Ontvangende en leverende aansluiting mogen niet dezelfde zijn. | The receiving and the supplying grid connection must not be the same. |
| 252 | `ehub.error.weekWindow` | Start- en eindtijd van de week zijn gelijk, dus er is geen venster om in te delen. In het origineel gebeurt er dan niets en staat de reden alleen in de console. | The start and end time of the week are equal, so there is no window to share in. In the original nothing happens then and the reason appears only in the console. |
| 253 | `ehub.error.weekendWindow` | Start- en eindtijd van het weekend zijn gelijk, dus er is geen weekendvenster. | The start and end time of the weekend are equal, so there is no weekend window. |
| 254 | `ehub.error.weekendHidden` | De weekendtijden zijn aan elkaar gelijk. Het origineel controleert ze ook als de weekendkolom verborgen is — vink "Verschil week & weekend" aan om ze te corrigeren. | The weekend times are equal to each other. The original checks them even when the weekend column is hidden — tick "Distinguish week & weekend" to correct them. |
| 255 | `ehub.error.capacity` | De leverende aansluiting heeft niet genoeg capaciteit voor dit contract. | The supplying grid connection does not have enough capacity for this contract. |
| 256 | `ehub.error.engine` | De engine zegt letterlijk: | The engine says, literally: |
| 257 | `ehub.error.dismiss` | Melding sluiten | Close message |
| 258 | `ehub.error.offline` | De engine-server draait niet, dus capaciteitsdeling kan niet rekenen. | The engine server is not running, so capacity sharing cannot compute. |
| 259 | `ehub.error.request` | De engine gaf een fout terug. | The engine returned an error. |
| | **Coverage-strook: wat wel en niet werkt, op het scherm zelf** | | |
| 260 | `ehub.coverage` | {live} van {total} bedieningen live · {blocked} uitgeschakeld met reden | {live} of {total} controls live · {blocked} disabled with a reason |
| 261 | `ehub.blocked.header` | Nog niet beschikbaar | Not available yet |
| | **Chart honesty layer (F1)** | | |
| 262 | `results.mode.availableCount` | {n} van {total} met data | {n} of {total} with data |
| 263 | `results.overflow.title` | Past niet in de zes knoppen van het origineel | Does not fit the six buttons of the original |
| 264 | `results.overflow.note` | Het origineel heeft precies zes grafiekknoppen per soort en laat alles daarboven vallen. Die zes staan hierboven; wat er niet in past staat hier, zodat geen enkele grafiek onbereikbaar is. | The original has exactly six chart buttons per kind and drops everything beyond them. Those six are above; what does not fit is here, so no chart is unreachable. |
| 265 | `results.blocked.title` | Deze grafiek heeft nog geen data | This chart has no data yet |
| | **Map overlays that went live (F2)** | | |
| 266 | `map.overlay.energyLabel.legend` | Energielabel | Energy label |
| 267 | `map.overlay.parkingType.legend` | Parkeertype | Parking type |
| 268 | `map.overlay.parkingType.own` | eigen oprit | own driveway |
| 269 | `map.overlay.parkingType.public` | openbaar parkeren | public parking |
| 270 | `map.overlay.parkingType.unknown` | geen woning / onbekend | not a home / unknown |
| 271 | `map.overlay.custom.legend` | Bouwjaar (voorbeeldvulling) | Year built (example fill) |
| 272 | `badge.demoData` | DEMO DATA | DEMO DATA |
| 273 | `badge.demoData.explain` | Deze weergave staat niet op echte engine-uitvoer maar op een gedeclareerde voorbeeldvulling. Waar de cijfers vandaan komen staat in de legenda. | This view does not rest on real engine output but on a declared example fill. Where the numbers come from is stated in the legend. |
| | **Selection filters that went live (F3)** | | |
| 274 | `filter.neighbourhood.pick` | Kies een buurt | Pick a neighbourhood |
| 275 | `filter.neighbourhood.membership` | Grens uit het projectbestand; toewijzing per coördinaat. | Boundary from the project file; membership decided per coordinate. |
| | **Reasons that stopped being true (B1 landed the fields)** | | |
| 276 | `map.overlay.energyLabel.note2` | Energielabel per pand, uit p_energyLabel (A t/m G) — het veld dat de loader uit het projectbestand vult. Panden zonder label krijgen hun eigen klasse "onbekend", nooit die van een gelabeld pand. | Energy label per building, from p_energyLabel (A to G) — the field the loader fills from the project file. Buildings without a label get their own class "unknown", never that of a labelled building. |
| 277 | `map.overlay.parkingType.note2` | Eigen oprit of openbaar parkeren, uit p_eigenOprit per woning — hetzelfde veld waar de laadslider voor privé-parkeren al op draait. Alles wat geen woning is, krijgt de derde, zichtbare klasse. | Own driveway or public parking, from p_eigenOprit per home — the same field the charging slider for private parking already runs on. Anything that is not a home gets the third, visible class. |
| 278 | `map.overlay.custom.note2` | Lege haak voor projectspecifieke kleuring ("OVERSCHRIJF DIT VELD" in de bron). Hier gevuld met het bouwjaar uit de gebouwgegevens van dit project, als voorbeeld van wat een project erin kan zetten — daarom draagt hij het label DEMO DATA. | An empty hook for project-specific colouring ("OVERWRITE THIS FIELD" in the source). Filled here with the year built from this project's building data, as an example of what a project can put in it — which is why it carries the DEMO DATA label. |
| 279 | `filter.option.detailed.note2` | Aansluitingen waarvan de eigenaar enquêtegegevens heeft ingevuld (p_owner.p_detailedCompany). | Grid connections whose owner filled in survey data (p_owner.p_detailedCompany). |
| 280 | `filter.option.nonDetailed.note2` | De keerzijde: alles waarvan de eigenaar géén enquêtegegevens heeft, of geen eigenaarsrecord. | The flip side: everything whose owner has no survey data, or no owner record at all. |
| 281 | `filter.option.hasTransport.note2` | Aansluitingen die minstens één voertuig bezitten (c_vehicleAssets), geteld door de engine zelf. | Grid connections that own at least one vehicle (c_vehicleAssets), counted by the engine itself. |
| 282 | `filter.option.hasEv.note2` | Aansluitingen met minstens één elektrisch voertuig (c_electricVehicles). Let op: de bron telt hier alleen echte EV-assets, dus een EV die in een kwartierprofiel is verwerkt telt niet mee — een bekende eigenschap van het origineel, bewust overgenomen. | Grid connections with at least one electric vehicle (c_electricVehicles). Note: the source counts only real EV assets here, so an EV already worked into a quarter-hour profile does not count — a known property of the original, deliberately carried over. |
| 283 | `filter.option.neighbourhood.note2` | De buurten uit het projectbestand zelf. Welke aansluiting in welke buurt valt, wordt op coördinaat bepaald: AnyLogic gebruikt daar zijn eigen GIS-laag voor, die er zonder AnyLogic niet is. | The neighbourhoods from the project file itself. Which grid connection falls in which neighbourhood is decided on coordinates: AnyLogic uses its own GIS layer for that, which is not there without AnyLogic. |
| | **ⓘ info popovers, one row per chart per level (A-16 sweep, 27 Jul) — master was lib/chartInfo.ts** | | |
| 284 | `info.kpiSummary.what` | De kerngetallen van de doorgerekende situatie: totale productie en verbruik, import en export over de gebiedsgrens, en twee dekkingsmaten. | The key figures of the computed situation: total production and consumption, import and export across the area boundary, and two coverage measures. |
| 285 | `info.kpiSummary.read` | Zelfconsumptie = welk deel van de eigen opwek direct in het gebied wordt gebruikt. Zelfvoorziening = welk deel van het verbruik door eigen opwek wordt gedekt, over ALLE energiedragers (dezelfde maat als de AnyLogic-kaart Zelfvoorzienendheid); Productie en Verbruik hierboven zijn alleen elektriciteit, Import en Export alle dragers — zie het dossier "Verbruik definitie". Balanssluiting is een controle: import + productie − (export + verbruik + Δopslag) hoort ≈ 0 te zijn. | Self-consumption = which share of own generation is used directly inside the area. Self-sufficiency = which share of consumption is covered by own generation, across ALL energy carriers (the same measure as the AnyLogic card Zelfvoorzienendheid); Production and Consumption above are electricity only, Import and Export all carriers — see the dossier "Consumption definition". Balance closure is a check: import + production − (export + consumption + Δstorage) should be ≈ 0. |
| 286 | `info.kpiSummary.source` | AnyLogic ChartKPISummary. Faithful: dezelfde getallen en dezelfde balansformule die de parity-harness tegen de golden master controleert (tolerantie 1e-6). | AnyLogic ChartKPISummary. Faithful: the same numbers and the same balance formula that the parity harness checks against the golden master (tolerance 1e-6). |
| 287 | `info.balans.what` | De netto-elektriciteitsstroom over de gebiedsgrens, per kwartier over het hele jaar (35.040 stappen). | The net electricity flow across the area boundary, per quarter-hour over the whole year (35,040 steps). |
| 288 | `info.balans.read` | Onder nul = teruglevering aan het net (overschot). Boven nul = afname van het net (tekort). De jaarintegraal van de kromme is gelijk aan export − import. | Below zero = feed-in to the grid (surplus). Above zero = offtake from the grid (shortfall). The year integral of the curve equals export − import. |
| 289 | `info.balans.source` | AnyLogic ChartBalans. Faithful: de ruwe kwartier-balansreeks uit de engine; in de grafiek per 3 uur gebucket op de grootste \|waarde\|, zodat de piekrichting behouden blijft. | AnyLogic ChartBalans. Faithful: the raw quarter-hour balance series from the engine; in the chart bucketed per 3 hours on the largest \|value\|, so the peak direction is preserved. |
| 290 | `info.profielen.what` | Productie versus verbruik over een representatieve zomer- en winterweek (672 kwartieren per week), desgewenst ingezoomd op één dag. | Production versus consumption over a representative summer and winter week (672 quarter-hours per week), zoomed in on a single day if you want. |
| 291 | `info.profielen.read` | Doorgetrokken lijn = productie, streeplijn = verbruik. Het zijn dezelfde week-slices die de AnyLogic-UI toont, zodat zomer- en winterpatroon vergelijkbaar zijn. Zet Resolutie op Dag om één van de 7 dagen te zien: dat is dezelfde reeks, 96 kwartieren in plaats van 672 — geen gemiddelde en geen herberekening. De dag wordt geteld vanaf het begin van de slice. De kalenderdatum staat er wel bij: de piekweek wordt in de jaarbalans opgezocht met dezelfde regel als de motor, dus de as noemt de echte datum — en bij verder inzoomen ook de weekdag en de klok. | Solid line = production, dashed line = consumption. These are the same week slices the AnyLogic UI shows, so the summer and winter patterns are comparable. Set Resolution to Day to see one of the 7 days: that is the same series, 96 quarter-hours instead of 672 — no average and no recomputation. The day is counted from the start of the slice. The calendar date is on the axis: the peak week is located in the year balance by the same rule the engine uses, so the axis names the real date — and, zoomed in further, the weekday and the clock as well. |
| 292 | `info.profielen.source` | AnyLogic ChartProfielen. Faithful: de kwartier-reeksen komen rechtstreeks uit de engine; de dag-inzoom is zuivere herindexering van die reeks. Nog NIET gebouwd: "Alle energiedragers" — gemeten in de payload heeft alleen elektriciteit een tijdreeks, de andere dragers hebben alleen jaartotalen en maandwaarden, dus er is niets per kwartier om per drager te stapelen. | AnyLogic ChartProfielen. Faithful: the quarter-hour series come straight from the engine; the day zoom is pure re-indexing of that series. NOT built yet: "All energy carriers" — measured in the payload, only electricity has a time series, the other carriers have only year totals and monthly values, so there is nothing per quarter-hour to stack per carrier. |
| 293 | `info.apparaten.what` | De elektriciteitsstromen uitgesplitst per apparaat: het jaartotaal (MWh) van elk actief elektrisch apparaat, gesplitst in verbruik en opwek/teruglevering. | The electricity flows broken down per device: the year total (MWh) of every active electrical device, split into consumption and generation/feed-in. |
| 294 | `info.apparaten.read` | Elke staaf is het jaartotaal van één apparaatstroom (bv. basisverbruik, opladen EVs, opwek zon/wind). Links de verbruikers, aparte kleur voor opwek/teruglevering. Alleen elektrische stromen — net als de elektriciteits-uitsplitsing van het origineel. | Each bar is the year total of one device flow (e.g. base load, EV charging, solar/wind generation). Consumers on the left, a separate colour for generation/feed-in. Electrical flows only — just like the electricity breakdown of the original. |
| 295 | `info.apparaten.source` | AnyLogic ChartProfielen (f_addElectricityFlows_Year). Faithful: de jaartotalen komen uit de per-apparaat-accumulatoren van de engine (am_assetFlowsAccumulators_kW); de labels en de verbruik/opwek-indeling zijn de UI_Results-constanten verbatim. Kleuren zijn het LUX-palet. | AnyLogic ChartProfielen (f_addElectricityFlows_Year). Faithful: the year totals come from the engine's per-device accumulators (am_assetFlowsAccumulators_kW); the labels and the consumption/generation split are the UI_Results constants verbatim. Colours are the LUX palette. |
| 296 | `info.aansluitingen.what` | Per grid-aansluiting (GridConnection): productie, verbruik, import en export over het jaar, met de piekvermogens. | Per grid connection (GridConnection): production, consumption, import and export over the year, with the peak powers. |
| 297 | `info.aansluitingen.read` | Klik een kolomkop om te sorteren; filter op naam of type; exporteer als CSV. Let op: import/export is hier de BRUTO-stroom per aansluiting — de som is groter dan het gebied-totaal, want dat is de genette grensstroom. Boven de tabel staan de import- en exportstaven van het gebied; die kunnen ook per periode worden gesplitst (zomer-/winterweek, dag/nacht, week/weekend). Die splitsing bestaat alleen voor elektriciteit — zie de bronregel. De tabel zelf splitst niet mee: die blijft over het hele jaar. | Click a column header to sort; filter by name or type; export as CSV. Note: import/export here is the GROSS flow per connection — the sum is larger than the area total, because that is the netted boundary flow. Above the table are the area's import and export bars; those can also be split per period (summer/winter week, day/night, week/weekend). That split exists for electricity only — see the source line. The table itself does not split along: it stays over the whole year. |
| 298 | `info.aansluitingen.source` | AnyLogic ChartBars. Faithful: de per-aansluiting KPI’s uit de engine, alleen over de actieve aansluitingen — net als de golden-master-dump (gepauzeerde GC’s tellen niet mee). De periode-splitsing is client-side uit de jaarreeks van de grensstroom gesneden; dat dat mag is gemeten en niet aangenomen: de positieve kwartieren tellen exact op tot het importgetal en de negatieve exact tot het exportgetal van de Jaar-weergave, en de periodegrenzen (dag = 06:15 t/m 18:00, weekend = zaterdag en zondag, piekweek = 168 uur rond het jaarextreem) zijn teruggemeten uit de duurkrommes die de engine zelf levert. Voor gas, diesel & benzine, warmte en waterstof bestaat geen tijdreeks, dus wordt daar geen splitsing getoond in plaats van een geschatte verdeling. | AnyLogic ChartBars. Faithful: the per-connection KPIs from the engine, over the active connections only — just like the golden-master dump (paused GCs do not count). The period split is cut client-side out of the year series of the boundary flow; that this is allowed was measured, not assumed: the positive quarter-hours add up exactly to the import figure and the negative ones exactly to the export figure of the Year view, and the period boundaries (day = 06:15 to 18:00, weekend = Saturday and Sunday, peak week = 168 hours around the year extreme) were measured back off the load-duration curves the engine itself delivers. For gas, diesel & petrol, heat and hydrogen there is no time series, so no split is shown there instead of an estimated distribution. |
| 299 | `info.netbelasting.what` | De belastingduurkromme van het gebied: alle kwartierwaarden gesorteerd van piekafname (links) naar piekteruglevering (rechts). | The load-duration curve of the area: all quarter-hour values sorted from peak offtake (left) to peak feed-in (right). |
| 300 | `info.netbelasting.read` | Kies de periode (jaar / seizoen / dag-nacht / week). De rode lijn is de gecontracteerde capaciteitsgrens (gestreept = geschat). Hoe vlakker de kromme, hoe gelijkmatiger de belasting over de tijd. | Choose the period (year / season / day-night / week). The red line is the contracted capacity limit (dashed = estimated). The flatter the curve, the more even the load over time. |
| 301 | `info.netbelasting.source` | AnyLogic ChartNetbelasting. Faithful: dezelfde ELECTRICITY-balansreeks als de jaarbalans, via de geporte J_LoadDurationCurves; ≤2000 punten met behoud van de eindpunten (de pieken). | AnyLogic ChartNetbelasting. Faithful: the same ELECTRICITY balance series as the year balance, through the ported J_LoadDurationCurves; ≤2000 points keeping the end points (the peaks). |
| 302 | `info.batteries.what` | De laadtoestand (SOC) van alle batterijen in het gebied samen: over het jaar en in de piekweken, met de totale capaciteit, het aantal laadcycli en een geschatte levensduur. | The state of charge (SOC) of all batteries in the area together: over the year and in the peak weeks, with the total capacity, the number of charge cycles and an estimated lifetime. |
| 303 | `info.batteries.read` | SOC = opgeslagen energie gedeeld door de totale batterijcapaciteit (0–100%). De week-weergaven tonen de week rond de hoogste invoedingspiek (zomer) resp. afnamepiek (winter), met het netto vermogen en de capaciteitsgrens van de aansluiting. Cycli = geladen energie ÷ capaciteit. Zonder batterijen in het scenario is deze kaart leeg — dat is correct. | SOC = stored energy divided by the total battery capacity (0–100%). The week views show the week around the highest feed-in peak (summer) and the highest offtake peak (winter) respectively, with the net power and the capacity limit of the connection. Cycles = charged energy ÷ capacity. Without batteries in the scenario this card is empty — that is correct. |
| 304 | `info.batteries.source` | AnyLogic ChartBatteries. Faithful: SOC-reeksen, piekweek-keuze, cycli en het datumlabel zijn exacte engine-waarden/-logica; de levensduur is de rainflow-berekening verbatim geport, inclusief de bewuste bug-compatibiliteit (deling door de rainflow-cyclustelling, niet door de jaarcycli). Kleuren zijn het LUX-palet. | AnyLogic ChartBatteries. Faithful: SOC series, peak-week choice, cycles and the date label are exact engine values/logic; the lifetime is the rainflow calculation ported verbatim, including the deliberate bug compatibility (dividing by the rainflow cycle count, not by the year cycles). Colours are the LUX palette. |
| 305 | `info.co2.what` | De CO₂-uitstoot die het gebied veroorzaakt door energie-import: per maand en per energiedrager, met het jaartotaal in ton. | The CO₂ emissions the area causes through energy import: per month and per energy carrier, with the year total in tonnes. |
| 306 | `info.co2.read` | Kies een drager of “Totaal”. Alleen import telt (teruglevering vermindert de uitstoot niet). Elektriciteit gebruikt het uurlijkse emissieprofiel van de stroommix; de andere dragers een vaste life-cycle-factor per kWh (bv. gas 0,244 kg/kWh). Bij “Totaal” kan de maandweergave gewisseld worden naar de verdeling over de dragers. | Choose a carrier or “Total”. Only import counts (feed-in does not reduce the emissions). Electricity uses the hourly emission profile of the power mix; the other carriers a fixed life-cycle factor per kWh (e.g. gas 0.244 kg/kWh). Under “Total” the monthly view can be switched to the distribution across the carriers. |
| 307 | `info.co2.source` | AnyLogic ChartCO2. Faithful: de maand-bucketing, de import-only-regel en de factoren (life-cycle-catalogus + uurprofiel) zijn verbatim geport; warmte telt alleen mee bij echte warmtenet-levering. Niet geport: de vergelijkpijlen met de vorige run (headless is er geen vorige run) en de “custom CO₂”-toevoegingen (in de demo’s altijd leeg). Kleuren zijn het LUX-palet, in dezelfde drager-toewijzing als de sankey. | AnyLogic ChartCO2. Faithful: the month bucketing, the import-only rule and the factors (life-cycle catalogue + hourly profile) are ported verbatim; heat only counts on real district-heating delivery. Not ported: the comparison arrows with the previous run (headless there is no previous run) and the “custom CO₂” additions (always empty in the demos). Colours are the LUX palette, in the same carrier assignment as the sankey. |
| 308 | `info.energyCosts.what` | De energiekosten van het gebied per jaar en per maand: importkosten, exportopbrengst en het netto verschil, per energiedrager of als totaal. | The energy costs of the area per year and per month: import costs, export revenue and the net difference, per energy carrier or as a total. |
| 309 | `info.energyCosts.read` | Kies een drager of “Totaal”. Import kost geld (day-ahead-stroomprijs of catalogusprijs per drager, plús energiebelasting en btw); export levert de kale energieprijs op (zonder belasting en btw — zoals het origineel rekent). De lijn is het netto maandbedrag op de rechteras. | Choose a carrier or “Total”. Import costs money (day-ahead power price or catalogue price per carrier, plus energy tax and VAT); export earns the bare energy price (without tax and VAT — the way the original computes it). The line is the net monthly amount on the right axis. |
| 310 | `info.energyCosts.source` | AnyLogic ChartEnergyCosts. Faithful: de maandberekening is verbatim geport — energiebelasting één keer per drager uit de jaarimport (de staffel/bracket van de L4-catalogus), elektriciteit per kwartier tegen de day-ahead-prijs, btw alleen op import. De vaste belastingvermindering (€ 524,95/jaar) past het origineel nergens toe — hier dus ook niet. Kleuren zijn het LUX-palet. | AnyLogic ChartEnergyCosts. Faithful: the monthly calculation is ported verbatim — energy tax once per carrier from the year import (the bracket of the L4 catalogue), electricity per quarter-hour at the day-ahead price, VAT on import only. The fixed tax rebate (€ 524.95/year) is applied nowhere by the original — so not here either. Colours are the LUX palette. |
| 311 | `info.capexOpex.what` | De investerings- (CAPEX) en exploitatiekosten (OPEX) van de energie-assets in het gebied, per jaar en over de levensduur. | The investment (CAPEX) and operating (OPEX) costs of the energy assets in the area, per year and over the lifetime. |
| 312 | `info.capexOpex.read` | Kies een asset-type of “Totaal”. CAPEX per jaar = aanschafkosten gedeeld door de catalogus-levensduur; OPEX per jaar = onderhoud per kW plus per stuk. Bij “Totaal” rekent alles met een vaste levensduur van 20 jaar, zodat de totalen over dezelfde periode gaan — een bewuste keuze van het origineel. | Choose an asset type or “Total”. CAPEX per year = purchase cost divided by the catalogue lifetime; OPEX per year = maintenance per kW plus per unit. Under “Total” everything computes with a fixed lifetime of 20 years, so the totals run over the same period — a deliberate choice of the original. |
| 313 | `info.capexOpex.source` | AnyLogic ChartCAPEXAndOPEX. Faithful: de formules en de kostencatalogus (CAPEX/OPEX/levensduur per asset-type, L4.2 token-identiek aan de bron) zijn verbatim; btw wordt — net als in het origineel — niet toegepast. Geen grafiek in het origineel, alleen deze kengetallen. | AnyLogic ChartCAPEXAndOPEX. Faithful: the formulas and the cost catalogue (CAPEX/OPEX/lifetime per asset type, L4.2 token-identical to the source) are verbatim; VAT is — just as in the original — not applied. No chart in the original, only these key figures. |
| 314 | `info.connectionCosts.what` | De netbeheerkosten van één aansluiting per jaar: fysieke aansluiting, vast contract, transportkosten en maandpiek-kosten, volgens het ENEXIS-tariefblad 2025. | The grid-operator costs of one connection per year: physical connection, fixed contract, transport costs and monthly-peak costs, according to the ENEXIS tariff sheet 2025. |
| 315 | `info.connectionCosts.read` | Klik eerst een aansluiting op de kaart — deze grafiek bestaat (net als in het origineel) alleen op aansluiting-niveau. Transport rekent alleen over geleverde kWh (teruglevering is gratis transport); de piekkosten gaan over het maandmaximum van de afname. In de maandgrafiek zijn fysiek en contract het jaarbedrag gedeeld door 12. | Click a connection on the map first — this chart exists (just as in the original) only at connection level. Transport is charged over delivered kWh only (feed-in is free transport); the peak costs cover the monthly maximum of the offtake. In the monthly chart, physical and contract are the year amount divided by 12. |
| 316 | `info.connectionCosts.source` | AnyLogic ChartConnectionCosts. Faithful: de tariefmotor is de byte-identieke J_GridOperatorTariffsEnexis_2025 (L4.1); de maand-bucketing en componenten zijn verbatim. Woonwijk (LIANDER) heeft géén tariefblad — de grafiek wordt daar, exact als in het origineel, niet ondersteund. Kleuren zijn het LUX-palet. | AnyLogic ChartConnectionCosts. Faithful: the tariff engine is the byte-identical J_GridOperatorTariffsEnexis_2025 (L4.1); the month bucketing and components are verbatim. The residential area (LIANDER) has no tariff sheet — the chart is, exactly as in the original, unsupported there. Colours are the LUX palette. |
| 317 | `info.totalCosts.what` | Het totale kostenplaatje van één aansluiting per jaar: energiekosten + netaansluitingskosten + CAPEX & OPEX, met de verdeling als taartdiagram. | The total cost picture of one connection per year: energy costs + grid-connection costs + CAPEX & OPEX, with the split as a pie chart. |
| 318 | `info.totalCosts.read` | Klik eerst een aansluiting op de kaart. De drie posten zijn dezelfde berekeningen als de andere drie kosten-grafieken, maar dan voor die ene aansluiting; het taartdiagram toont hun aandeel in het totaal. | Click a connection on the map first. The three items are the same calculations as the other three cost charts, but for that one connection; the pie chart shows their share of the total. |
| 319 | `info.totalCosts.source` | AnyLogic ChartTotalCosts. Faithful: de sommatie (inclusief volgorde) is verbatim; vereist het ENEXIS-tariefblad, dus niet beschikbaar in de woonwijk (LIANDER) — zoals het origineel. Kleuren zijn het LUX-palet in plaats van mediumSeaGreen/deepPink/darkOrange. | AnyLogic ChartTotalCosts. Faithful: the summation (including its order) is verbatim; it needs the ENEXIS tariff sheet, so it is not available in the residential area (LIANDER) — as in the original. Colours are the LUX palette instead of mediumSeaGreen/deepPink/darkOrange. |
| 320 | `info.gto.what` | Hoeveel transportcapaciteit het gebied als ÉÉN groep nodig heeft (de groepstransportopgave, GTO), naast de som van de losse pieken, de gelijktijdige piek en de gecontracteerde capaciteit — voor afname en voor teruglevering. | How much transport capacity the area needs as ONE group (the group transport task, GTO), next to the sum of the individual peaks, the coincident peak and the contracted capacity — for offtake and for feed-in. |
| 321 | `info.gto.read` | De GTO is de opgave die uit de duurkromme van de groep volgt. Het verschil met “som losse pieken” is de winst door gelijktijdigheid: niet iedereen piekt op hetzelfde moment, dus de groep heeft minder aansluitvermogen nodig dan de leden bij elkaar opgeteld. | The GTO is the requirement that follows from the load-duration curve of the group. The difference with “sum of individual peaks” is the gain from coincidence: not everyone peaks at the same moment, so the group needs less connection capacity than its members added up. |
| 322 | `info.gto.source` | AnyLogic ChartGTO (f_setGTOBarChart_noOriginalRapidRun). Faithful: de negen getallen komen uit het /results.gto-blok van de engine, in de model-scope waarin het gebied één groep is. Er is op modelniveau geen baseline-run, dus de vergelijking met een “originele” run die het origineel dan toont, bestaat hier niet — precies het geval dat deze grafiek tekent. | AnyLogic ChartGTO (f_setGTOBarChart_noOriginalRapidRun). Faithful: the nine numbers come from the engine's /results.gto block, in the model scope where the area is one group. There is no baseline run at model level, so the comparison with an “original” run that the original then shows does not exist here — exactly the case this chart draws. |
| 323 | `info.gelijktijdigheid.what` | De elektriciteitsbalans over het jaar: opwek, import en export naast elkaar — hoeveel van de eigen opwek gelijktijdig in het gebied zelf terechtkomt en hoeveel het net op gaat. | The electricity balance over the year: generation, import and export side by side — how much of the own generation lands inside the area at the same moment and how much goes onto the grid. |
| 324 | `info.gelijktijdigheid.read` | Vergelijk de opwek-staaf met de export-staaf: wat niet geëxporteerd wordt, is in het gebied zelf gebruikt op het moment dat het werd opgewekt. Klantlevering staat getrouw op 0 — zie de bronregel hieronder. | Compare the generation bar with the export bar: what is not exported was used inside the area at the moment it was generated. Customer delivery faithfully reads 0 — see the source line below. |
| 325 | `info.gelijktijdigheid.source` | AnyLogic ChartGelijktijdigheid (f_setElectricityBalanceChartYear). Faithful: de vier jaartotalen en de batterij-vlag komen uit het /results.gelijktijdigheid-blok. De teller “klantlevering” vult de engine alleen in het live-stappad en nooit in de jaarloop (EnergyCoop.java:793); die 0 is bewaard brongedrag, geen ontbrekende meting. | AnyLogic ChartGelijktijdigheid (f_setElectricityBalanceChartYear). Faithful: the four year totals and the battery flag come from the /results.gelijktijdigheid block. The counter “customer delivery” is only filled by the engine on the live step path and never in the year loop (EnergyCoop.java:793); that 0 is preserved source behaviour, not a missing measurement. |
| 326 | `info.sankey.what` | De jaarlijkse energiestromen van bron naar verbruik per drager: zelfconsumptie, import per drager en export. | The yearly energy flows from source to consumption per carrier: self-consumption, import per carrier and export. |
| 327 | `info.sankey.read` | Elke band is dikte-evenredig aan de stroom in MWh. Alleen stromen boven 0,001 MWh worden getekend (dezelfde drempel als AnyLogic). | Each band is proportional in thickness to the flow in MWh. Only flows above 0.001 MWh are drawn (the same threshold as AnyLogic). |
| 328 | `info.sankey.source` | AnyLogic ChartSankey. Faithful: de stroom-waarden zijn exacte engine-getters met dezelfde drempel en dezelfde actieve-drager-guards. De kleuren zijn het LUX-palet (niet de oorspronkelijke AnyLogic-kleuren) — alleen de vorm/kleur is anders, de waarden zijn faithful. | AnyLogic ChartSankey. Faithful: the flow values are exact engine getters with the same threshold and the same active-carrier guards. The colours are the LUX palette (not the original AnyLogic colours) — only the shape/colour differs, the values are faithful. |
| 329 | `info.section.read` | Zo lees je het | How to read it |
| 330 | `info.section.source` | Herkomst & getrouwheid | Origin & faithfulness |
| 331 | `info.button.explain` | Uitleg: {title} | Explanation: {title} |
| 332 | `info.dialog.explain` | Uitleg {title} | Explanation {title} |
| 333 | `common.close` | Sluiten | Close |
| | **Shared words (A-16 sweep, 27 Jul) — months, directions, units used by several screens** | | |
| 334 | `common.month.short.1` | Jan | Jan |
| 335 | `common.month.short.2` | Feb | Feb |
| 336 | `common.month.short.3` | Mrt | Mar |
| 337 | `common.month.short.4` | Apr | Apr |
| 338 | `common.month.short.5` | Mei | May |
| 339 | `common.month.short.6` | Jun | Jun |
| 340 | `common.month.short.7` | Jul | Jul |
| 341 | `common.month.short.8` | Aug | Aug |
| 342 | `common.month.short.9` | Sep | Sep |
| 343 | `common.month.short.10` | Okt | Oct |
| 344 | `common.month.short.11` | Nov | Nov |
| 345 | `common.month.short.12` | Dec | Dec |
| 346 | `common.month.full.1` | Januari | January |
| 347 | `common.month.full.2` | Februari | February |
| 348 | `common.month.full.3` | Maart | March |
| 349 | `common.month.full.4` | April | April |
| 350 | `common.month.full.5` | Mei | May |
| 351 | `common.month.full.6` | Juni | June |
| 352 | `common.month.full.7` | Juli | July |
| 353 | `common.month.full.8` | Augustus | August |
| 354 | `common.month.full.9` | September | September |
| 355 | `common.month.full.10` | Oktober | October |
| 356 | `common.month.full.11` | November | November |
| 357 | `common.month.full.12` | December | December |
| 358 | `common.total` | Totaal | Total |
| 359 | `common.year` | Jaar | Year |
| 360 | `common.week` | Week | Week |
| 361 | `common.day` | Dag | Day |
| 362 | `common.night` | Nacht | Night |
| 363 | `common.weekend` | Weekend | Weekend |
| 364 | `common.weekdays` | Weekdagen | Weekdays |
| | **The 7 short weekday names, Monday first — the order `JAN1_DOW` in charts.ts counts in.** | | |
| 365 | `common.dow.short.1` | ma | Mon |
| 366 | `common.dow.short.2` | di | Tue |
| 367 | `common.dow.short.3` | wo | Wed |
| 368 | `common.dow.short.4` | do | Thu |
| 369 | `common.dow.short.5` | vr | Fri |
| 370 | `common.dow.short.6` | za | Sat |
| 371 | `common.dow.short.7` | zo | Sun |
| 372 | `common.summerWeek` | Zomerweek | Summer week |
| 373 | `common.winterWeek` | Winterweek | Winter week |
| 374 | `common.period` | Periode | Period |
| 375 | `common.connection` | Aansluiting | Grid connection |
| 376 | `common.production` | Productie | Production |
| 377 | `common.consumption` | Verbruik | Consumption |
| 378 | `common.generation` | Opwek | Generation |
| 379 | `common.import` | Import | Import |
| 380 | `common.export` | Export | Export |
| 381 | `common.offtake` | afname | offtake |
| 382 | `common.feedin` | teruglevering | feed-in |
| 383 | `common.peakOfftake` | Piek afname | Peak offtake |
| 384 | `common.peakFeedin` | Piek teruglevering | Peak feed-in |
| 385 | `common.estimated` | geschat | estimated |
| 386 | `common.lifetime` | Levensduur | Lifetime |
| 387 | `common.view` | Weergave | View |
| 388 | `common.scale` | Schaal | Scale |
| 389 | `common.gridConnectionCosts` | Netaansluitingskosten | Grid connection costs |
| 390 | `common.totalCosts` | Totale kosten | Total costs |
| 391 | `common.yearOverview` | Jaar overzicht | Year overview |
| 392 | `common.electricityOnly` | Alleen elektriciteit | Electricity only |
| 393 | `common.allCarriers` | Alle energiedragers | All energy carriers |
| | **Energy carriers — f_getECName (UI_Results/Functions.java r.289-306), Dutch verbatim** | | |
| 394 | `carrier.electricity` | Elektriciteit | Electricity |
| 395 | `carrier.heat` | Warmte | Heat |
| 396 | `carrier.gas` | Gas | Gas |
| 397 | `carrier.fuel` | Diesel & Benzine | Diesel & petrol |
| 398 | `carrier.hydrogen` | Waterstof | Hydrogen |
| 399 | `carrier.ironPowder` | IJzerpoeder | Iron powder |
| | **Asset names — f_getAssetName (UI_Results/Functions.java r.1024-1059), Dutch verbatim** | | |
| 400 | `asset.storageElectric` | Batterij | Battery |
| 401 | `asset.photovoltaic` | PV | PV |
| 402 | `asset.heatPumpAir` | Warmtepomp | Heat pump |
| 403 | `asset.photothermal` | PT-Panelen | Solar thermal panels |
| 404 | `asset.windmill` | Windturbine | Wind turbine |
| 405 | `asset.electrolyser` | Electrolyser | Electrolyser |
| 406 | `asset.hydrogenStorage` | Waterstof tank | Hydrogen tank |
| 407 | `asset.fuelCell` | Fuelcell | Fuel cell |
| 408 | `asset.dieselGenerator` | Diesel generator | Diesel generator |
| 409 | `asset.methaneGenerator` | Gas generator | Gas generator |
| 410 | `asset.gasBurner` | Gasbrander | Gas burner |
| 411 | `asset.electricVehicle` | Elektrische autos | Electric cars |
| 412 | `asset.electricVan` | Elektrische busjes | Electric vans |
| 413 | `asset.electricTruck` | Elektrische trucks | Electric trucks |
| 414 | `asset.hydrogenTruck` | Waterstof trucks | Hydrogen trucks |
| | **Asset-flow labels — lm_assetFlowLabels (UI_Results/AOC.UI_Results.xml r.27-43), Dutch verbatim** | | |
| 415 | `flow.fixedConsumptionElectric` | Elektr. behoefte basis | Electr. base demand |
| 416 | `flow.batteriesCharging` | Opladen batterijen | Battery charging |
| 417 | `flow.batteriesDischarging` | Ontladen batterijen | Battery discharging |
| 418 | `flow.chpProductionElectric` | Elektr. opwek WKK | Electr. generation CHP |
| 419 | `flow.districtHeatDelivery` | Warmte uit warmtenet | Heat from district heating |
| 420 | `flow.electricHob` | Elektrisch koken | Electric cooking |
| 421 | `flow.electrolyserConsumption` | Elektr. behoefte elektrolysers | Electr. demand electrolysers |
| 422 | `flow.evCharging` | Opladen EVs | EV charging |
| 423 | `flow.heatPumpConsumption` | Elektr. behoefte warmte | Electr. demand heating |
| 424 | `flow.ptProductionHeat` | Warmte zonnecollectoren | Heat from solar collectors |
| 425 | `flow.pvProductionElectric` | Opwek zonne-energie | Solar generation |
| 426 | `flow.v2g` | Vehicle to Grid | Vehicle to grid |
| 427 | `flow.windProductionElectric` | Opwek wind | Wind generation |
| 428 | `flow.airConditioners` | Elektr. behoefte Airco's | Electr. demand air conditioning |
| 429 | `flow.dieselGeneratorElectric` | Elektr. opwek diesel gen. | Electr. generation diesel gen. |
| 430 | `flow.methaneGeneratorElectric` | Elektr. opwek gas gen. | Electr. generation gas gen. |
| 431 | `flow.hydrogenFuelCellElectric` | Elektr. opwek H2 fuelcell | Electr. generation H2 fuel cell |
| 432 | `flow.hydrogenForTransport` | Waterstof voor transport | Hydrogen for transport |
| 433 | `flow.petroleumForTransport` | Brandstof voor transport | Fuel for transport |
| | **Chart internals — series names, axis names, capacity markers, tooltips (lib/charts.ts)** | | |
| 434 | `chart.cap.delivery` | cap afname {kW} kW | offtake cap {kW} kW |
| 435 | `chart.cap.deliveryEst` | geschat cap afname {kW} kW | estimated offtake cap {kW} kW |
| 436 | `chart.cap.feedin` | cap teruglev. {kW} kW | feed-in cap {kW} kW |
| 437 | `chart.cap.feedinEst` | geschat cap teruglev. {kW} kW | estimated feed-in cap {kW} kW |
| 438 | `chart.balans.tooltip` | dag {day}, {time}<br/>{kW} kW ({dir}) | day {day}, {time}<br/>{kW} kW ({dir}) |
| 439 | `chart.series.production` | productie | production |
| 440 | `chart.series.consumption` | verbruik | consumption |
| 441 | `chart.sankey.ownGeneration` | eigen opwek | own generation |
| 442 | `chart.sankey.consumption` | verbruik | consumption |
| 443 | `chart.sankey.importElectricity` | import stroom | import electricity |
| 444 | `chart.sankey.importGas` | import gas | import gas |
| 445 | `chart.sankey.importFuel` | import brandstof | import fuel |
| 446 | `chart.sankey.importHeatNet` | import warmtenet | import district heat |
| 447 | `chart.sankey.importHydrogen` | import waterstof | import hydrogen |
| 448 | `chart.sankey.exportElectricity` | export stroom | export electricity |
| 449 | `chart.sankey.exportHydrogen` | export waterstof | export hydrogen |
| 450 | `chart.ldc.summerWeek` | Week laagste afname | Week of lowest offtake |
| 451 | `chart.ldc.winterWeek` | Week hoogste afname | Week of highest offtake |
| 452 | `chart.ldc.year` | Belasting jaar | Load over the year |
| 453 | `chart.ldc.capDelivery` | afname {kW} kW | offtake {kW} kW |
| 454 | `chart.ldc.capDeliveryEst` | geschat afname {kW} kW | estimated offtake {kW} kW |
| 455 | `chart.ldc.capFeedin` | teruglev. {kW} kW | feed-in {kW} kW |
| 456 | `chart.ldc.capFeedinEst` | geschat teruglev. {kW} kW | estimated feed-in {kW} kW |
| 457 | `chart.ldc.axisDuration` | duur | duration |
| 458 | `chart.ldc.tooltipDuration` | {hours} onder deze belasting | {hours} under this load |
| 459 | `chart.ldc.hourSuffix` | u | h |
| 460 | `chart.batteries.soc` | Batterij SOC | Battery SOC |
| 461 | `chart.batteries.peakDelivery` | Piek leveringscapaciteit | Peak delivery capacity |
| 462 | `chart.batteries.peakDeliveryEst` | Geschatte piek leveringscapaciteit | Estimated peak delivery capacity |
| 463 | `chart.batteries.peakFeedin` | Piek terugleveringscapaciteit | Peak feed-in capacity |
| 464 | `chart.batteries.peakFeedinEst` | Geschatte piek terugleveringscapaciteit | Estimated peak feed-in capacity |
| 465 | `chart.batteries.netPower` | Netto vermogen | Net power |
| 466 | `chart.axis.netEur` | € netto | € net |
| 467 | `chart.series.netEnergyCosts` | Netto energiekosten | Net energy costs |
| 468 | `chart.connCosts.physical` | Fysieke aansluitings kosten | Physical connection costs |
| 469 | `chart.connCosts.fixedContract` | Vaste contract kosten | Fixed contract costs |
| 470 | `chart.connCosts.transport` | Transport kosten | Transport costs |
| 471 | `chart.connCosts.monthlyPeak` | Maandelijkse piek kosten | Monthly peak costs |
| 472 | `chart.pie.tooltip` | {name}: € {value} /jaar ({pct}%) | {name}: € {value} /year ({pct}%) |
| 473 | `chart.axis.mwhPerYear` | MWh/jaar | MWh/year |
| 474 | `chart.series.supply` | opwek/teruglevering | generation/feed-in |
| 475 | `chart.gto.group` | GTO (groep) | GTO (group) |
| 476 | `chart.gto.sumIndividual` | Som losse pieken | Sum of individual peaks |
| 477 | `chart.gto.coincidentPeak` | Gelijktijdige piek | Coincident peak |
| 478 | `chart.gto.contracted` | Gecontracteerd | Contracted |
| 479 | `chart.gelijk.customerDelivery` | Klantlevering | Customer delivery |
| | **Period buckets on the Totalen bars (lib/charts.ts periodBuckets)** | | |
| 480 | `period.year.note` | het hele doorgerekende jaar | the whole computed year |
| 481 | `period.summerWeek.note` | de week rond de hoogste invoeding (zelfde week als Netbelasting > Per seizoen) | the week around the highest feed-in (the same week as Grid load > Per season) |
| 482 | `period.winterWeek.note` | de week rond de hoogste afname (zelfde week als Netbelasting > Per seizoen) | the week around the highest offtake (the same week as Grid load > Per season) |
| 483 | `period.day.note` | elke dag van 06:15 t/m 18:00 | every day from 06:15 to 18:00 |
| 484 | `period.night.note` | elke dag van 18:15 t/m 06:00 | every day from 18:15 to 06:00 |
| 485 | `period.weekdays.note` | maandag t/m vrijdag | Monday to Friday |
| 486 | `period.weekend.note` | zaterdag en zondag | Saturday and Sunday |
| 487 | `chart.totalCosts.energy` | Energiekosten | Energy costs |
| 488 | `results.co2.contextAll` | alle dragers, door import | all carriers, through import |
| 489 | `results.co2.contextCarrier` | {carrier}, door import | {carrier}, through import |
| | **Results panel — radio chains, banners, captions, KPI cards (A-16 sweep, 27 Jul)** | | |
| 490 | `results.balans.mode.year` | Jaar | Year |
| 491 | `results.balans.mode.month` | Maand | Month |
| 492 | `results.balans.periodGroup` | Balans-periode | Balance period |
| 493 | `results.prof.group.period` | Periode | Period |
| 494 | `results.prof.group.carrier` | Energiedrager | Energy carrier |
| 495 | `results.prof.group.resolution` | Resolutie | Resolution |
| 496 | `results.prof.group.whichDay` | Welke dag | Which day |
| 497 | `results.prof.period.live` | Live simulatie | Live simulation |
| 498 | `results.prof.period.live.gap` | De meelopende simulatieklok van het origineel; deze app rekent een heel jaar in één keer door. | The running simulation clock of the original; this app computes a whole year in one go. |
| 499 | `results.prof.period.highest` | Hoogste afname | Highest offtake |
| 500 | `results.prof.period.lowest` | Laagste afname | Lowest offtake |
| 501 | `results.prof.carrier.allGap` | Consumptie en productie per drager als gestapeld vlak (gas, diesel & benzine, warmte), zoals het origineel. Gemeten in de payload: alleen elektriciteit heeft een tijdreeks (35.040 kwartieren); de andere dragers hebben alleen jaartotalen en maandwaarden — er is niets per kwartier om te stapelen. | Consumption and production per carrier as a stacked area (gas, diesel & petrol, heat), as in the original. Measured in the payload: only electricity has a time series (35,040 quarter-hours); the other carriers have only year totals and monthly values — there is nothing per quarter-hour to stack. |
| 502 | `results.prof.carrier.net` | Netto balans | Net balance |
| 503 | `results.prof.day` | Dag {n} | Day {n} |
| 504 | `results.prof.hourOfYear` | uur {h} van het jaar | hour {h} of the year |
| 505 | `results.tot.period.summerWinter` | Zomer / Winter week | Summer / Winter week |
| 506 | `results.tot.period.dayNight` | Dag / Nacht | Day / Night |
| 507 | `results.tot.period.weekWeekend` | Week / Weekend | Week / Weekend |
| 508 | `results.tot.gap.carrier` | Deze splitsing bestaat alleen voor elektriciteit. Gemeten in de payload: alleen elektriciteit heeft een tijdreeks (35.040 kwartieren, die exact optelt tot de import- en exportgetallen van de Jaar-weergave); gas, diesel & benzine, warmte en waterstof hebben alleen jaartotalen. Zonder tijdreeks is er geen eerlijke manier om hun jaartotaal over de periodes te verdelen. Kies "Elektriciteit" om de splitsing te zien. | This split exists for electricity only. Measured in the payload: only electricity has a time series (35,040 quarter-hours, which adds up exactly to the import and export figures of the Year view); gas, diesel & petrol, heat and hydrogen have only year totals. Without a time series there is no honest way to spread their year total over the periods. Pick "Electricity" to see the split. |
| 509 | `results.tot.gap.partialYear` | Deze splitsing vraagt een volledig doorgerekend jaar met hele dagen (35.040 kwartieren). De huidige reeks heeft {n} kwartieren, en daarop zijn de dag/nacht- en weekend-grenzen niet teruggemeten — dus wordt er niets getoond. | This split needs a fully computed year of whole days (35,040 quarter-hours). The current series has {n} quarter-hours, and the day/night and weekend boundaries were not measured back on it — so nothing is shown. |
| 510 | `results.net.view.season` | Per seizoen | Per season |
| 511 | `results.net.view.dayNight` | Dag / nacht | Day / night |
| 512 | `results.net.view.weekWeekend` | Week / weekend | Week / weekend |
| 513 | `results.bat.mode.winterWeek` | Winterweek | Winter week |
| 514 | `results.bat.mode.summerWeek` | Zomerweek | Summer week |
| 515 | `results.radio.notBuiltTitle` | Nog niet gebouwd - {what} | Not built yet - {what} |
| 516 | `results.banner.simulating` | Jaar wordt gesimuleerd - {status} | Year is being simulated - {status} |
| 517 | `results.banner.clickToRun` | Klik hier om een jaar door te rekenen en meer resultaten te bekijken. | Click here to compute a year and see more results. |
| 518 | `results.banner.clickToRunNote` | Kies links een scenario; de engine rekent het jaar door en vult daarna alle tabbladen. | Pick a scenario on the left; the engine computes the year and then fills every tab. |
| 519 | `results.radioarea.empty` | Geen extra keuzes voor deze weergave. | No extra choices for this view. |
| 520 | `results.kpi.hide` | Kerngetallen verbergen | Hide key figures |
| 521 | `results.kpi.show` | Kerngetallen tonen | Show key figures |
| 522 | `results.export.tableCsv` | Download de (gefilterde) tabel als CSV | Download the (filtered) table as CSV |
| 523 | `results.export.quarterCsv` | Download de 35.040 kwartierwaarden als CSV | Download the 35,040 quarter-hour values as CSV |
| 524 | `results.export.monthCsv` | Download de maandtotalen als CSV | Download the monthly totals as CSV |
| 525 | `results.balans.perQuarter` | Per kwartier (35.040 stappen). | Per quarter-hour (35,040 steps). |
| 526 | `results.balans.perMonth` | Per maand (MWh): | Per month (MWh): |
| 527 | `results.key.belowZero` | Onder nul = teruglevering | Below zero = feed-in |
| 528 | `results.key.aboveZero` | boven nul = afname | above zero = offtake |
| 529 | `results.key.feedin` | teruglevering | feed-in |
| 530 | `results.key.offtake` | afname | offtake |
| 531 | `results.key.vs` | vs. | vs. |
| 532 | `results.prof.viewName` | de weergave "{label}" | the view "{label}" |
| 533 | `results.tot.splitName` | de splitsing "{label}" | the split "{label}" |
| 534 | `results.prof.summerDay` | Zomerweek, dag {n} — netto balans per kwartier | Summer week, day {n} — net balance per quarter-hour |
| 535 | `results.prof.winterDay` | Winterweek, dag {n} — netto balans per kwartier | Winter week, day {n} — net balance per quarter-hour |
| 536 | `results.prof.weekWinter` | winterweek (hoogste afname) | winter week (highest offtake) |
| 537 | `results.prof.weekSummerFeedin` | zomerweek (hoogste invoeding) | summer week (highest feed-in) |
| 538 | `results.prof.weekSummerLowest` | zomerweek (laagste afname) | summer week (lowest offtake) |
| 539 | `results.prof.netDayCaption` | Netto elektriciteitsbalans — {week}, dag {n}, per kwartier | Net electricity balance — {week}, day {n}, per quarter-hour |
| 540 | `results.prof.netYearCaption` | Netto elektriciteitsbalans over het jaar, per kwartier. | Net electricity balance over the year, per quarter-hour. |
| 541 | `results.prof.summerDayPC` | Zomerweek, dag {n} — productie (—) vs. verbruik (- -). | Summer week, day {n} — production (—) vs. consumption (- -). |
| 542 | `results.prof.winterDayPC` | Winterweek, dag {n} — productie (—) vs. verbruik (- -). | Winter week, day {n} — production (—) vs. consumption (- -). |
| 543 | `results.prof.summerWeekPC` | Zomerweek — productie (—) vs. verbruik (- -). | Summer week — production (—) vs. consumption (- -). |
| 544 | `results.prof.winterWeekPC` | Winterweek — productie (—) vs. verbruik (- -). | Winter week — production (—) vs. consumption (- -). |
| 545 | `results.prof.dayName` | {week}, dag {n} | {week}, day {n} |
| 546 | `results.prof.consumptionCaption` | Consumptie — {what}, per kwartier (streeplijn). | Consumption — {what}, per quarter-hour (dashed line). |
| 547 | `results.prof.productionCaption` | Productie — {what}, per kwartier (doorgetrokken lijn). | Production — {what}, per quarter-hour (solid line). |
| 548 | `results.apparaten.emptyTitle` | Geen apparaat-uitsplitsing voor dit scenario. | No device breakdown for this scenario. |
| 549 | `results.apparaten.emptyNote` | Er zijn geen actieve elektrische apparaatstromen om uit te splitsen (of dit is een oudere engine-snapshot zonder apparaatgegevens). | There are no active electrical device flows to break down (or this is an older engine snapshot without device data). |
| 550 | `results.apparaten.caption1` | Jaartotaal per apparaat (MWh): | Year total per device (MWh): |
| 551 | `results.apparaten.caption2` | en | and |
| 552 | `results.apparaten.caption3` | , uitgesplitst uit de elektriciteitsstromen. | , broken out of the electricity flows. |
| 553 | `results.tot.legendEmpty` | geen {dir} voor deze drager | no {dir} for this carrier |
| 554 | `results.tot.hours` | {n} uur | {n} hours |
| 555 | `results.tot.shareNote` | Elektriciteit; de percentages zijn het aandeel van de jaarimport resp. -export. | Electricity; the percentages are the share of the year import and year export respectively. |
| 556 | `results.tot.checkPrefix` | Controle: de groepen samen dekken | Check: the groups together cover |
| 557 | `results.tot.checkImport` | {pct} % van de jaarimport | {pct} % of the year import |
| 558 | `results.tot.checkExport` | {pct} % van de jaarexport | {pct} % of the year export |
| 559 | `results.tot.checkAnd` | en | and |
| 560 | `results.tot.noExport` | Dit gebied exporteert dit jaar geen elektriciteit. | This area exports no electricity this year. |
| 561 | `results.tot.tableSameYear` | Per aansluiting, over hetzelfde jaar: | Per grid connection, over the same year: |
| 562 | `results.tot.tableWholeYear` | Per aansluiting, over het hele jaar (deze tabel splitst niet): | Per grid connection, over the whole year (this table does not split): |
| 563 | `results.gc.filterPlaceholder` | Filter op naam of type… | Filter by name or type… |
| 564 | `results.gc.filterLabel` | Filter aansluitingen | Filter grid connections |
| 565 | `results.gc.col.produced` | Geprod. | Prod. |
| 566 | `results.gc.col.type` | Type | Type |
| 567 | `results.gc.col.productionMWh` | Productie (MWh) | Production (MWh) |
| 568 | `results.gc.col.consumptionMWh` | Verbruik (MWh) | Consumption (MWh) |
| 569 | `results.gc.col.importMWh` | Import (MWh) | Import (MWh) |
| 570 | `results.gc.col.exportMWh` | Export (MWh) | Export (MWh) |
| 571 | `results.gc.col.peakFeedinKW` | Piek teruglevering (kW) | Peak feed-in (kW) |
| 572 | `results.gc.col.peakDeliveryKW` | Piek afname (kW) | Peak offtake (kW) |
| 573 | `results.gc.noRows` | Geen aansluitingen voor “{q}”. | No grid connections for “{q}”. |
| 574 | `results.sankey.caption1` | Jaarstromen (MWh): | Year flows (MWh): |
| 575 | `results.sankey.caption2` | → verbruik (zelfconsumptie), import per drager → verbruik, en | → consumption (self-consumption), import per carrier → consumption, and |
| 576 | `results.net.wholeArea` | het hele gebied | the whole area |
| 577 | `results.net.sortedCaption` | Gesorteerd van piekafname (links) naar piekteruglevering (rechts). | Sorted from peak offtake (left) to peak feed-in (right). |
| 578 | `results.net.maxOfftake` | Max. afname | Max. offtake |
| 579 | `results.net.maxDelivery` | Max levering | Max delivery |
| 580 | `results.bat.emptyTitle` | Geen batterijcapaciteit in dit scenario. | No battery capacity in this scenario. |
| 581 | `results.bat.emptyNote` | Kies een scenario met batterijen (bv. “2030: Oplossing” of “Buurtbatterij”) om laadtoestand, cycli en levensduur te zien. | Pick a scenario with batteries (e.g. “2030: Solution” or “Neighbourhood battery”) to see state of charge, cycles and lifetime. |
| 582 | `results.bat.capacity` | Batterijcapaciteit | Battery capacity |
| 583 | `results.bat.cycles` | Cycli | Cycles |
| 584 | `results.bat.overYear` | over het jaar | over the year |
| 585 | `results.bat.inSummerPeakWeek` | in de zomerpiekweek | in the summer peak week |
| 586 | `results.bat.inWinterPeakWeek` | in de winterpiekweek | in the winter peak week |
| 587 | `results.bat.lifetimeContext` | rainflow-schatting (li-ion) | rainflow estimate (li-ion) |
| 588 | `results.bat.socCaption` | Laadtoestand (SOC) van alle batterijen samen, over het jaar. | State of charge (SOC) of all batteries together, over the year. |
| 589 | `results.bat.fixedWeek` | Vaste representatieve week. | Fixed representative week. |
| 590 | `results.bat.periodGroup` | Periode batterijen | Battery period |
| 591 | `results.bat.weekLoadCaption` | Netto belasting net in dezelfde week, met de capaciteitsgrens (gestreept = geschat). | Net grid load in the same week, with the capacity limit (dashed = estimated). |
| 592 | `results.bat.yearLoadNote` | De netto jaarbelasting staat in de kaart “Netto elektriciteitsbalans (jaar)”. | The net year load is on the card “Net electricity balance (year)”. |
| 593 | `results.co2.emptyTitle` | Geen actieve energiedragers met import in dit scenario. | No active energy carriers with import in this scenario. |
| 594 | `results.co2.kpiLabel` | CO₂-uitstoot | CO₂ emissions |
| 595 | `results.co2.carrierGroup` | Energiedrager | Energy carrier |
| 596 | `results.co2.showPie` | Totaal verdeling | Total distribution |
| 597 | `results.co2.showMonthly` | Maandelijkse verdeling | Monthly distribution |
| 598 | `results.co2.monthlyCaption` | CO₂-uitstoot per maand (ton), door energie-import{suffix}. | CO₂ emissions per month (tonnes), from energy import{suffix}. |
| 599 | `results.co2.allCarriersSuffix` | ␣van alle dragers | ␣of all carriers |
| 600 | `results.co2.pieCaption` | Verdeling van de jaaruitstoot over de dragers (ton). | Distribution of the year emissions across the carriers (tonnes). |
| 601 | `results.costs.noCarrierData` | Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve dragers). | No cost data in this payload (older engine snapshot or no active carriers). |
| 602 | `results.costs.noAssetData` | Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve assets). | No cost data in this payload (older engine snapshot or no active assets). |
| 603 | `results.costs.importCosts` | Importkosten | Import costs |
| 604 | `results.costs.importContext` | incl. energiebelasting + btw | incl. energy tax + VAT |
| 605 | `results.costs.exportRevenue` | Exportopbrengst | Export revenue |
| 606 | `results.costs.exportContext` | excl. belasting/btw | excl. tax/VAT |
| 607 | `results.costs.netEnergy` | Netto energiekosten | Net energy costs |
| 608 | `results.costs.netContext` | import − export, per jaar | import − export, per year |
| 609 | `results.costs.carrierGroup` | Energiedrager kosten | Energy carrier costs |
| 610 | `results.costs.monthlyCaption` | Per maand: importkosten en exportopbrengst (staafjes, linkeras) en de netto energiekosten (lijn, rechteras). | Per month: import costs and export revenue (bars, left axis) and the net energy costs (line, right axis). |
| 611 | `results.capex.configure` | Klik hier om de CAPEX en OPEX berekening te configureren | Click here to configure the CAPEX and OPEX calculation |
| 612 | `results.capex.filterNote` | {on} van de {total} assets van deze doorrekening {verb} mee in het totaal; {off} {verb2} uitgevinkt in het configuratiescherm. | {on} of the {total} assets of this run {verb} towards the total; {off} {verb2} unticked in the configuration dialog. |
| 613 | `results.capex.verbCounts` | telt | counts |
| 614 | `results.capex.verbCountsPlural` | tellen | count |
| 615 | `results.capex.verbStands` | staat | is |
| 616 | `results.capex.verbStandsPlural` | staan | are |
| 617 | `results.capex.assetGroup` | Asset-type | Asset type |
| 618 | `results.capex.lifetime` | Geschatte levensduur | Estimated lifetime |
| 619 | `results.capex.lifetimeTotal` | vast 20 jaar voor het totaal | fixed 20 years for the total |
| 620 | `results.capex.lifetimeCatalogue` | catalogus per asset-type | catalogue per asset type |
| 621 | `results.capex.overLifetime` | {eur} over de levensduur | {eur} over the lifetime |
| 622 | `results.unit.year` | jaar | years |
| 623 | `results.unit.perYear` | /jaar | /year |
| 624 | `results.gto.empty` | Geen GTO-blok in deze payload (oudere engine-snapshot). | No GTO block in this payload (older engine snapshot). |
| 625 | `results.gto.delivery` | GTO afname | GTO offtake |
| 626 | `results.gto.deliveryContext` | groepsopgave uit de duurkromme | group requirement from the load-duration curve |
| 627 | `results.gto.members` | {n} aansluitingen | {n} grid connections |
| 628 | `results.gto.saving` | Winst door gelijktijdigheid | Gain from coincidence |
| 629 | `results.gto.savingContext` | {pct} % minder dan de som van de losse pieken | {pct} % less than the sum of the individual peaks |
| 630 | `results.gelijk.empty` | Geen gelijktijdigheid-blok in deze payload (oudere engine-snapshot). | No coincidence block in this payload (older engine snapshot). |
| 631 | `results.gelijk.note` | Klantlevering is hier getrouw 0: de engine vult die teller alleen in het live-stappad, nooit in de jaarloop (EnergyCoop.java:793). Dat is bewaard gedrag van de bron, geen ontbrekende meting. | Customer delivery is faithfully 0 here: the engine only fills that counter on the live step path, never in the year loop (EnergyCoop.java:793). That is preserved source behaviour, not a missing measurement. |
| 632 | `results.gelijk.battery` | Er is een batterij actief in dit scenario. | A battery is active in this scenario. |
| 633 | `results.conn.noTariffsTitle` | Geen nettarieven voor de netbeheerder van dit gebied. | No grid tariffs for the grid operator of this area. |
| 634 | `results.conn.noTariffsNote` | Het tariefblad bestaat alleen voor ENEXIS (bedrijventerrein); voor deze netbeheerder wordt de grafiek — net als in het origineel — niet ondersteund. | The tariff sheet exists only for ENEXIS (business park); for this grid operator the chart is — just as in the original — not supported. |
| 635 | `results.conn.needGcTitle` | Deze grafiek is alleen beschikbaar voor: één aansluiting. | This chart is available only for: one grid connection. |
| 636 | `results.conn.needGcNote` | Klik een pand/aansluiting op de kaart om de {what} ervan te zien. | Click a building/connection on the map to see its {what}. |
| 637 | `results.conn.whatTotal` | totale kosten | total costs |
| 638 | `results.conn.whatConnection` | aansluitkosten | connection costs |
| 639 | `results.conn.notAGc` | “{id}” is geen aansluiting met engine-resultaten (pand zonder eigen aansluiting). Kies een ander pand op de kaart. | “{id}” is not a grid connection with engine results (a building without its own connection). Pick another building on the map. |
| 640 | `results.conn.loading` | Kosten voor “{id}” laden… | Loading costs for “{id}”… |
| 641 | `results.conn.loadError` | Kon de aansluitingsdetails niet laden ({err}). | Could not load the connection details ({err}). |
| 642 | `results.conn.noResults` | Geen kostenresultaten voor “{id}” (inactieve aansluiting of geen elektriciteitsbalans). | No cost results for “{id}” (inactive connection or no electricity balance). |
| 643 | `results.conn.gcLabel` | Aansluiting: | Grid connection: |
| 644 | `results.conn.physical` | Fysieke aansluiting | Physical connection |
| 645 | `results.conn.fixedContract` | Vast contract | Fixed contract |
| 646 | `results.conn.transport` | Transport | Transport |
| 647 | `results.conn.transportContext` | alleen over levering | over delivery only |
| 648 | `results.conn.monthlyPeaks` | Maandpieken | Monthly peaks |
| 649 | `results.conn.monthlyCaption` | Per maand, gestapeld: fysiek + contract (jaarbedrag/12), transport en maandpiek. | Per month, stacked: physical + contract (year amount/12), transport and monthly peak. |
| | **Netbelasting heatmap — scale pills, provenance lines, legend bands (A-16 sweep, 27 Jul)** | | |
| 650 | `heat.scale.max` | Max waarde | Max value |
| 651 | `heat.scale.netcap` | Netcapaciteit | Grid capacity |
| 652 | `heat.scale.huis` | 5 kW huis | 5 kW home |
| 653 | `heat.prov.huis` | 100 % = 5 kW, de aansluiting van één huis. Vaste waarde uit de bron (f_makeHeatmapTrafo r.588), geen meting. | 100 % = 5 kW, the connection of a single home. A fixed value from the source (f_makeHeatmapTrafo r.588), not a measurement. |
| 654 | `heat.blocked.netcap` | De engine geeft voor deze selectie geen gecontracteerde afnamecapaciteit, en zonder die noemer is er geen schaal. Er wordt geen getal aangenomen om het raster te kunnen vullen. | The engine gives no contracted offtake capacity for this selection, and without that denominator there is no scale. No number is assumed just to fill the grid. |
| 655 | `heat.prov.netcapKnown` | 100 % = {cap} gecontracteerde afnamecapaciteit, zoals de engine die voor deze selectie meldt. | 100 % = {cap} contracted offtake capacity, as the engine reports it for this selection. |
| 656 | `heat.prov.netcapEstimated` | 100 % = {cap} gecontracteerde afnamecapaciteit. De engine markeert dit getal als NIET gemeten (deliveryCapacityKnown = false): het is een aanname, en de vakjes erven die onzekerheid. | 100 % = {cap} contracted offtake capacity. The engine marks this number as NOT measured (deliveryCapacityKnown = false): it is an assumption, and the cells inherit that uncertainty. |
| 657 | `heat.how.fromCurve` | de piekafname en piekteruglevering van de belastingduurkromme, precies de twee getallen waar het origineel deze schaal ook uit haalt | the peak offtake and peak feed-in of the load-duration curve, exactly the two numbers the original takes this scale from as well |
| 658 | `heat.how.fromGrid` | de grootste absolute waarde in het raster zelf (netLoad ontbreekt in deze payload) | the largest absolute value in the grid itself (netLoad is missing from this payload) |
| 659 | `heat.blocked.allZero` | De reeks is overal nul, dus er is geen grootste waarde om op te schalen. | The series is zero everywhere, so there is no largest value to scale to. |
| 660 | `heat.prov.max` | 100 % = {ref}, {how}. | 100 % = {ref}, {how}. |
| 661 | `heat.band.deliveryOver` | afname boven de schaal (verzadigd) | offtake above the scale (saturated) |
| 662 | `heat.band.deliveryJustUnder` | afname vlak onder de schaal | offtake just under the scale |
| 663 | `heat.band.deliveryOverHalf` | afname, ruim de helft | offtake, well over half |
| 664 | `heat.band.deliveryToHalf` | afname, tot de helft | offtake, up to half |
| 665 | `heat.band.feedinToHalf` | teruglevering, tot de helft | feed-in, up to half |
| 666 | `heat.band.feedinOverHalf` | teruglevering, ruim de helft | feed-in, well over half |
| 667 | `heat.band.feedinJustUnder` | teruglevering vlak onder de schaal | feed-in just under the scale |
| 668 | `heat.band.feedinOver` | teruglevering boven de schaal (verzadigd) | feed-in above the scale (saturated) |
| 669 | `heat.samples` | {used} van {expected} kwartieren | {used} of {expected} quarter-hours |
| 670 | `heat.tooltipWhen` | {month}, {from}–{to} uur | {month}, {from}–{to} h |
| 671 | `heat.viewing` | Je bekijkt nu resultaten van: | You are now viewing results for: |
| 672 | `heat.scaleGroup` | Schaal van de heatmap | Heatmap scale |
| 673 | `heat.blockedTitle` | Deze selectie heeft geen kwartierreeks over het jaar, en zonder die reeks is er geen raster te vullen. | This selection has no quarter-hour series over the year, and without that series there is no grid to fill. |
| 674 | `heat.blockedNote` | Het gebied als geheel heeft hem wel ({field}, 35.040 punten); per losse aansluiting levert de engine alleen belastingduurkrommes — en die zijn gesorteerd op grootte, dus de maand en het uur zijn er niet meer uit te halen. | The area as a whole does have it ({field}, 35,040 points); per individual connection the engine delivers only load-duration curves — and those are sorted by size, so the month and the hour can no longer be recovered from them. |
| 675 | `heat.numbersInCells` | Getallen in de vakjes | Numbers in the cells |
| 676 | `heat.tooNarrow` | te smal — houd de muis op een vakje | too narrow — hover a cell |
| 677 | `heat.whatCellsMean` | Wat de vakjes betekenen | What the cells mean |
| 678 | `heat.signNote` | Elk vakje draagt zijn teken: {plus} is afname van het net, {minus} is teruglevering aan het net. | Every cell carries its sign: {plus} is offtake from the grid, {minus} is feed-in to the grid. |
| 679 | `heat.colourNote` | Hoe voller de kleur, hoe groter de waarde; wit is bijna niets. Zet "{toggle}" aan voor de waarde zelf, of houd de muis op een vakje voor het precieze getal. | The fuller the colour, the larger the value; white is next to nothing. Switch "{toggle}" on for the value itself, or hover a cell for the exact number. |
| 680 | `heat.strongestFeedin` | Sterkste teruglevering: | Strongest feed-in: |
| 681 | `heat.strongestOfftake` | Sterkste afname: | Strongest offtake: |
| 682 | `heat.methodNote` | Een vakje is het {strongest} in dat maand-uur-vak, uit de netto jaarreeks van de engine ({field}; februari telt 28 dagen, net als in de bron). Het origineel neemt hier het sterkste {single} elektrische apparaatkwartier in plaats van de netto waarde; die reeksen per apparaat staan niet in {results}, alleen hun jaartotalen. Zelfde vakjes en zelfde regel, andere grootheid — en de schaalgrens hierboven komt uit dezelfde netto reeks als in het origineel. | A cell is the {strongest} in that month-hour box, from the engine's net year series ({field}; February counts 28 days, just as in the source). The original takes the strongest {single} electrical device quarter-hour here instead of the net value; those per-device series are not in {results}, only their year totals. Same cells and same rule, a different quantity — and the scale limit above comes from the same net series as in the original. |
| 683 | `heat.strongestQuarter` | sterkste kwartier | strongest quarter-hour |
| 684 | `heat.single` | losse | individual |
| 685 | `heat.tooltipValue` | {word}: <b>{kW} kW</b> | {word}: <b>{kW} kW</b> |
| | **Chart registry — panel titles and one-line notes (master was lib/results.ts; A-16 sweep, 27 Jul)** | | |
| 686 | `results.chartTitle.kpiSummary` | Kengetallen | Key figures |
| 687 | `results.chartTitle.profielen` | Profielen (zomer- & winterweek) | Profiles (summer & winter week) |
| 688 | `results.chartTitle.aansluitingen` | Totalen per aansluiting | Totals per grid connection |
| 689 | `results.chartTitle.netbelasting` | Netbelasting | Grid load |
| 690 | `results.chartTitle.sankey` | Energiestromen (Sankey) | Energy flows (Sankey) |
| 691 | `results.chartTitle.batteries` | Batterijen | Batteries |
| 692 | `results.chartTitle.balans` | Netto elektriciteitsbalans (jaar) | Net electricity balance (year) |
| 693 | `results.chartTitle.apparaten` | Apparaten | Devices |
| 694 | `results.chartTitle.gto` | GTO — groepstransportopgave | GTO — group transport requirement |
| 695 | `results.chartTitle.gelijktijdigheid` | Gelijktijdigheid | Coincidence |
| 696 | `results.chartTitle.capexOpex` | CAPEX & OPEX | CAPEX & OPEX |
| 697 | `results.chartTitle.connectionCosts` | Aansluitkosten | Connection costs |
| 698 | `results.chartTitle.energyCosts` | Energiekosten | Energy costs |
| 699 | `results.chartTitle.totalCosts` | Totale kosten | Total costs |
| 700 | `results.chartTitle.co2` | CO₂-uitstoot | CO₂ emissions |
| 701 | `results.chartNote.kpiSummary` | Productie, verbruik, import/export, zelfconsumptie/-voorziening en de balanssluiting. | Production, consumption, import/export, self-consumption/self-sufficiency and the balance closure. |
| 702 | `results.chartNote.profielen` | Productie vs. verbruik over een representatieve zomer- en winterweek. | Production vs. consumption over a representative summer and winter week. |
| 703 | `results.chartNote.aansluitingen` | Per grid-aansluiting: productie, verbruik, import/export en pieken. | Per grid connection: production, consumption, import/export and peaks. |
| 704 | `results.chartNote.netbelasting` | Belastingduurkromme van het gebied (jaar/seizoen/dag-nacht/week) met de gecontracteerde capaciteitsgrens. | Load-duration curve of the area (year/season/day-night/week) with the contracted capacity limit. |
| 705 | `results.chartNote.sankey` | Sankey van bron naar verbruik per drager: zelfconsumptie, import per drager en export. | Sankey from source to consumption per carrier: self-consumption, import per carrier and export. |
| 706 | `results.chartNote.batteries` | Laadtoestand (SOC) over jaar en piekweken, met capaciteit, laadcycli en geschatte levensduur. Leeg zonder batterijen in het scenario. | State of charge (SOC) over the year and the peak weeks, with capacity, charge cycles and estimated lifetime. Empty without batteries in the scenario. |
| 707 | `results.chartNote.balans` | Per kwartier over het jaar: teruglevering (onder nul) vs. afname (boven nul). | Per quarter-hour over the year: feed-in (below zero) vs. offtake (above zero). |
| 708 | `results.chartNote.apparaten` | Per apparaat het jaartotaal (MWh): verbruik en opwek/teruglevering, uitgesplitst uit de elektriciteitsstromen. | The year total per device (MWh): consumption and generation/feed-in, broken out of the electricity flows. |
| 709 | `results.chartNote.gto` | Hoeveel transportcapaciteit het gebied als ÉÉN groep nodig heeft (GTO), naast de som van de losse pieken, de gelijktijdige piek en de gecontracteerde capaciteit — voor afname en teruglevering. | How much transport capacity the area needs as ONE group (GTO), next to the sum of the individual peaks, the coincident peak and the contracted capacity — for offtake and feed-in. |
| 710 | `results.chartNote.gelijktijdigheid` | Elektriciteitsbalans over het jaar: opwek, import en export naast elkaar — hoeveel van de opwek gelijktijdig in het gebied zelf terechtkomt en hoeveel het net op gaat. | Electricity balance over the year: generation, import and export side by side — how much of the generation lands inside the area at the same moment and how much goes onto the grid. |
| 711 | `results.chartNote.capexOpex` | Investerings- en exploitatiekosten per jaar en over de levensduur, per asset-type of als totaal. | Investment and operating costs per year and over the lifetime, per asset type or as a total. |
| 712 | `results.chartNote.connectionCosts` | Nettarieven per aansluiting (fysiek, contract, transport, maandpiek) — alleen per individuele aansluiting, en alleen met een netbeheerder-tariefblad (ENEXIS). | Grid tariffs per connection (physical, contract, transport, monthly peak) — only per individual connection, and only with a grid-operator tariff sheet (ENEXIS). |
| 713 | `results.chartNote.energyCosts` | Importkosten, exportopbrengst en netto energiekosten per maand en per drager (day-ahead-prijs, energiebelasting-staffel en btw). | Import costs, export revenue and net energy costs per month and per carrier (day-ahead price, energy-tax brackets and VAT). |
| 714 | `results.chartNote.totalCosts` | Som van energiekosten, aansluitkosten en CAPEX & OPEX per jaar — alleen per individuele aansluiting. | Sum of energy costs, connection costs and CAPEX & OPEX per year — only per individual connection. |
| 715 | `results.chartNote.co2` | CO₂ door energie-import: per maand en per drager (elektriciteit via het uurlijkse emissieprofiel, overige dragers via de life-cycle-factoren). | CO₂ from energy import: per month and per carrier (electricity via the hourly emission profile, other carriers via the life-cycle factors). |
| | **Scope panel — one grid connection, one building/selection, one substation (A-16 sweep, 27 Jul)** | | |
| 716 | `scope.net.season` | Seizoen | Season |
| 717 | `scope.net.dayNight` | Dag/nacht | Day/night |
| 718 | `scope.nodeType.LVLV` | LS-verdeelkast | LV distribution cabinet |
| 719 | `scope.nodeType.MVLV` | MS/LS-transformator | MV/LV transformer |
| 720 | `scope.nodeType.MVMV` | MS-verdeelstation | MV distribution station |
| 721 | `scope.nodeType.HVMV` | HS/MS-onderstation | HV/MV substation |
| 722 | `scope.nodeType.HVHV` | HS-koppelstation | HV interconnection station |
| 723 | `scope.nodeType.HT` | Warmtenet-knooppunt | District-heating node |
| 724 | `scope.nodeType.SUBMV` | Netlus (MS-ring) | Grid loop (MV ring) |
| 725 | `scope.nodeType.fallback` | Trafo/station | Transformer/station |
| 726 | `scope.period.summerWeek` | Zomerweek | Summer week |
| 727 | `scope.period.winterWeek` | Winterweek | Winter week |
| 728 | `scope.period.daytime` | Overdag | Daytime |
| 729 | `scope.period.nighttime` | 's Nachts | At night |
| 730 | `scope.period.weekday` | Weekdagen | Weekdays |
| 731 | `scope.period.weekend` | Weekend | Weekend |
| 732 | `scope.back` | Terug naar gebied | Back to the area |
| 733 | `scope.recomputing` | herrekenen… | recomputing… |
| 734 | `scope.behind` | Achter | Behind |
| 735 | `scope.showTrafoResults` | Toon de resultaten van deze trafo | Show the results of this transformer |
| 736 | `scope.feedsInto` | Voedt door naar | Feeds into |
| 737 | `scope.showParentResults` | Toon de resultaten van het bovenliggende station | Show the results of the parent station |
| 738 | `scope.showStationResults` | Toon de resultaten van dit station | Show the results of this station |
| 739 | `scope.loadError` | Kon de scope-resultaten niet laden ({err}). | Could not load the scope results ({err}). |
| 740 | `scope.loadErrorNote` | Alleen in live-modus beschikbaar; “404” betekent dat de engine dit id niet kent. | Available in live mode only; “404” means the engine does not know this id. |
| 741 | `scope.gcInactive` | Deze aansluiting is inactief in dit scenario — geen resultaten. | This grid connection is inactive in this scenario — no results. |
| 742 | `scope.kpi.selfConsumption` | Zelfverbruik | Self-consumption |
| 743 | `scope.kpi.selfConsumptionContext` | eigen opwek direct verbruikt | own generation used directly |
| 744 | `scope.kpi.curtailed` | Afgeregeld | Curtailed |
| 745 | `scope.kpi.curtailedContext` | opwek die niet weg kon | generation that could not get out |
| 746 | `scope.kpi.collective` | collectief | collective |
| 747 | `scope.ldc.gc` | Duurkromme van deze aansluiting, met de gecontracteerde capaciteit. | Load-duration curve of this grid connection, with the contracted capacity. |
| 748 | `scope.ldc.building` | Duurkromme van alle aansluitingen in dit pand samen. | Load-duration curve of all grid connections in this building together. |
| 749 | `scope.ldc.node` | Duurkromme van dit station; rode lijn = fysieke capaciteit (±{cap} kW). | Load-duration curve of this station; the red line is the physical capacity (±{cap} kW). |
| 750 | `scope.sankey.gc` | Jaarstromen van deze aansluiting (MWh): eigen opwek, import per drager, export. | Year flows of this grid connection (MWh): own generation, import per carrier, export. |
| 751 | `scope.sankey.building` | Jaarstromen van dit pand (MWh): eigen opwek, import per drager, export. | Year flows of this building (MWh): own generation, import per carrier, export. |
| 752 | `scope.node.capacity` | Capaciteit | Capacity |
| 753 | `scope.node.originalCapacity` | oorspronkelijk {kW} kW | originally {kW} kW |
| 754 | `scope.node.peakLoad` | Piek belasting | Peak load |
| 755 | `scope.node.loadFactor` | Belastingsgraad | Load factor |
| 756 | `scope.node.loadFactorContext` | grootste piek / capaciteit | largest peak / capacity |
| 757 | `scope.node.excessImport` | Boven capaciteit (afname) | Above capacity (offtake) |
| 758 | `scope.node.excessExport` | Boven capaciteit (teruglev.) | Above capacity (feed-in) |
| 759 | `scope.node.directCount` | {n} aansluitingen direct op dit station | {n} grid connections directly on this station |
| 760 | `scope.node.feedsCount` | ␣· voedt {n} onderliggende stations | ␣· feeds {n} downstream stations |
| 761 | `scope.node.noLoadData` | Nog geen belastingdata voor dit station (geen doorrekening geweest). | No load data for this station yet (no run has been computed). |
| 762 | `scope.node.periodsTitle` | Periodes (import / export) | Periods (import / export) |
| 763 | `scope.node.colExcessImport` | Boven cap. afname | Above cap. offtake |
| 764 | `scope.node.colExcessExport` | Boven cap. teruglev. | Above cap. feed-in |
| | **Company portal — rails, trip configurator, result panels (A-16 sweep, 27 Jul)** | | |
| 765 | `company.stack.heat` | Warmte | Heat |
| 766 | `company.stack.electricity` | Elektriciteit | Electricity |
| 767 | `company.stack.transport` | Transport | Transport |
| 768 | `company.vehicles.cars` | Auto's | Cars |
| 769 | `company.vehicles.vans` | Busjes | Vans |
| 770 | `company.vehicles.trucks` | Trucks | Trucks |
| 771 | `company.cap.known` | Bekend | Known |
| 772 | `company.cap.unknown` | Onbekend | Unknown |
| 773 | `company.cap.aria` | Aansluitings capaciteit | Connection capacity |
| 774 | `company.cap.colType` | Aansluitings capaciteit type | Connection capacity type |
| 775 | `company.cap.colStatus` | Status | Status |
| 776 | `company.cap.colValue` | Capaciteit | Capacity |
| 777 | `company.trip.applied` | {n} voertuigen kregen dit weekpatroon. | {n} vehicles were given this week pattern. |
| 778 | `company.trip.reset` | {n} voertuigen terug op hun oorspronkelijke rijtijden. | {n} vehicles back on their original driving times. |
| 779 | `company.loadErrorNote` | Alleen in live-modus beschikbaar; “404” betekent dat de engine dit id niet kent. | Available in live mode only; “404” means the engine does not know this id. |
| 780 | `company.selectScenario` | Selecteer een scenario | Select a scenario |
| 781 | `company.customScenarioNote` | Deze aansluiting staat op Custom omdat het projectbestand er geen scenario-record voor heeft. | This grid connection is set to Custom because the project file has no scenario record for it. |
| 782 | `company.singleConnection` | Deze eigenaar heeft één bedrijfsaansluiting in deze dataset. | This owner has one business connection in this dataset. |
| 783 | `company.active` | aansluiting is actief | grid connection is active |
| 784 | `company.paused` | aansluiting staat op pauze | grid connection is paused |
| 785 | `company.trip.noVehicles` | Deze aansluiting heeft geen voertuigen van dit type | This grid connection has no vehicles of this type |
| 786 | `company.trip.configure` | Configureer rijtijden ({n}) | Configure driving times ({n}) |
| 787 | `company.trip.heading` | Wanneer zijn deze voertuigen onderweg? | When are these vehicles on the road? |
| 788 | `company.trip.explain` | Klik de uren aan; de weekafstand wordt gelijk over de aangeklikte uren verdeeld (dat is de rekenregel van de bron zelf). | Click the hours; the week distance is spread evenly over the clicked hours (that is the source's own rule). |
| 789 | `company.trip.perDay` | Verschil per dag | Differentiate per day |
| 790 | `company.trip.weekKm` | Weekafstand (km) | Week distance (km) |
| 791 | `company.trip.confirm` | Voltooi | Finish |
| 792 | `company.trip.cancel` | Annuleren | Cancel |
| 793 | `company.trip.zeroKm` | De bron weigert een weekafstand van 0 km — vul er een in. | The source refuses a week distance of 0 km — fill one in. |
| 794 | `company.day.mon` | ma | Mon |
| 795 | `company.day.tue` | di | Tue |
| 796 | `company.day.wed` | wo | Wed |
| 797 | `company.day.thu` | do | Thu |
| 798 | `company.day.fri` | vr | Fri |
| 799 | `company.day.sat` | za | Sat |
| 800 | `company.day.sun` | zo | Sun |
| 801 | `company.restHeading` | Overige bedieningen van dit scherm | Other controls of this screen |
| 802 | `company.off` | uit | off |
| 803 | `company.res.profiles` | Profielen | Profiles |
| 804 | `company.res.totals` | Totalen | Totals |
| 805 | `company.res.gridLoad` | Netbelasting | Grid load |
| 806 | `company.res.flows` | Energie stromen | Energy flows |
| 807 | `company.res.financial` | Financieel | Financial |
| 808 | `company.res.energyCosts` | Energiekosten | Energy costs |
| 809 | `company.res.connectionCosts` | Netaansluitingskosten | Grid connection costs |
| 810 | `company.res.totalCosts` | Totale kosten | Total costs |
| 811 | `company.res.co2` | CO2 uitstoot | CO2 emissions |
| 812 | `company.viewHeatmap` | Bekijk heatmap | View heatmap |
| 813 | `company.heatmapName` | de heatmap (12 maanden × 24 uur) van deze aansluiting | the heatmap (12 months × 24 hours) of this grid connection |
| 814 | `company.heatmapNote` | Een heatmap heeft de kwartierwaarden in TIJDSVOLGORDE nodig; alleen dan is te zeggen in welke maand en op welk uur een waarde viel. Gemeten op /scope voor deze aansluiting: netLoad levert 2.000 punten die aantoonbaar aflopend gesorteerd zijn (een duurkromme — de tijdsvolgorde is eruit), plus een zomer- en een winterweek van 672 kwartieren, samen 2 van de 52 weken. Maand en uur zijn daar niet uit terug te halen. Voor het hele gebied bestaat de plaat wél: die staat onder Energie > Netbelasting > Heatmap. | A heatmap needs the quarter-hour values in TIME ORDER; only then can you say in which month and at which hour a value fell. Measured on /scope for this connection: netLoad delivers 2,000 points that are demonstrably sorted descending (a load-duration curve — the time order is gone), plus a summer and a winter week of 672 quarter-hours, together 2 of the 52 weeks. Month and hour cannot be recovered from that. For the whole area the plate does exist: it sits under Energy > Grid load > Heatmap. |
| 815 | `company.noFlows` | Deze aansluiting heeft in dit scenario geen noemenswaardige stromen om te tekenen. | In this scenario this grid connection has no flows worth drawing. |
| 816 | `company.noTariffs` | Deze dataset levert geen tarieven mee, dus de kostengrafieken van deze aansluiting blijven leeg. (De engine markeert dat zelf: {field}.) | This dataset ships no tariffs, so the cost charts of this connection stay empty. (The engine marks that itself: {field}.) |
| 817 | `company.selectedCarrier` | Geselecteerde energiedrager: | Selected energy carrier: |
| 818 | `company.selectedAsset` | Geselecteerde asset: | Selected asset: |
| 819 | `company.exportRevenues` | Exportopbrengsten | Export revenues |
| 820 | `company.netCosts` | Nettokosten | Net costs |
| 821 | `company.monthlyAfterYear` | De maandopbouw verschijnt na een volledig doorgerekend jaar. | The monthly build-up appears after a fully computed year. |
| 822 | `company.capexTotal` | CAPEX totaal | CAPEX total |
| 823 | `company.opexTotal` | OPEX totaal | OPEX total |
| 824 | `company.overLifetime` | over de levensduur | over the lifetime |
| 825 | `company.capexFilterNote` | {on} van de {total} assets van deze aansluiting {verb} mee; {off} {verb2} uitgevinkt in het configuratiescherm. | {on} of the {total} assets of this grid connection {verb}; {off} {verb2} unticked in the configuration dialog. |
| 826 | `company.capexScopeLabel` | aansluiting {id} | grid connection {id} |
| 827 | `company.co2Name` | de CO2-uitstoot van deze aansluiting | the CO2 emissions of this grid connection |
| 828 | `company.co2Note` | De engine serveert het CO2-blok vandaag alleen voor het hele gebied; per aansluiting zit het nog niet in {field}. | Today the engine serves the CO2 block for the whole area only; per grid connection it is not in {field} yet. |
| 829 | `company.compareName` | het tweede resultatenpaneel (twee scenario's naast elkaar vergelijken) | the second results panel (comparing two scenarios side by side) |
| 830 | `company.compareNote` | Het origineel toont hier dezelfde grafieken voor een tweede stand, zodat je twee scenario's naast elkaar leest. Deze app rekent per aansluiting één stand door; de vergelijking is nog niet gebouwd. | The original shows the same charts here for a second setting, so you read two scenarios side by side. This app computes one setting per grid connection; the comparison has not been built yet. |
| | **Map — legend groups, layer names and the click read-out (A-16 sweep, 27 Jul)** | | |
| 831 | `map.attr.pdokGrey` | © PDOK / Kadaster — BRT achtergrondkaart | © PDOK / Kadaster — BRT background map |
| 832 | `map.attr.pdokAerial` | © PDOK / Beeldmateriaal Nederland — luchtfoto 25 cm | © PDOK / Beeldmateriaal Nederland — aerial photo 25 cm |
| 833 | `map.vclass.unknown` | onbekend/LV | unknown/LV |
| 834 | `map.legend.selectionMany` | Selectie (gekozen panden) | Selection (chosen buildings) |
| 835 | `map.legend.selectionOne` | Selectie (gekozen pand) | Selection (chosen building) |
| 836 | `map.legend.selectionNote` | Het gekozen object kleurt zelf: pand, trafo of stip. Het pand houdt daarbij zijn dikke omtrek — vorm, niet alleen kleur. | The chosen object is coloured in: building, transformer or dot. A building also keeps its thick outline — shape, not colour alone. |
| 837 | `map.legend.selectionRing` | Aansluitingen van het gekozen pand | Grid connections of the chosen building |
| 838 | `map.legend.selectionRingNote` | Een ring per adres, boven de kleur. De dikke, grote ring is het adres dat het paneel rechts toont. | One ring per address, on top of the colour. The thick, larger ring is the address shown in the panel on the right. |
| 839 | `map.legend.buildingOverlay` | Gebouw (BAG-pand) — kleur komt van de kaartlaag hierboven | Building (BAG premises) — the colour comes from the map layer above |
| 840 | `map.legend.building` | Gebouw (BAG-pand) | Building (BAG premises) |
| 841 | `map.legend.gcNoBuilding` | Aansluiting zonder pand | Grid connection without a building |
| 842 | `map.legend.trafoByLoad` | Trafo (gekleurd naar belasting) | Transformer (coloured by load) |
| 843 | `map.legend.trafoByType` | Trafo (kleur = stationstype) | Transformer (colour = station type) |
| 844 | `map.legend.buildingsTitle` | GEBOUWEN & AANSLUITINGEN | BUILDINGS & GRID CONNECTIONS |
| 845 | `map.legend.buildingsNote` | (het origineel splitst hier ook nog gedetailleerd/standaard bedrijf — die klasse tekent deze kaart niet) | (the original also splits detailed/standard business here — this map does not draw that class) |
| 846 | `map.legend.netTitle` | ELEKTRICITEITSNET | ELECTRICITY GRID |
| 847 | `map.legend.netNote` | (spanning = kleur + dikte + streepjes) | (voltage = colour + thickness + dashes) |
| 848 | `map.legend.mv10` | MS 10 kV | MV 10 kV |
| 849 | `map.legend.mv2030` | MS 20–30 kV | MV 20–30 kV |
| 850 | `map.legend.hv50150` | HV 50–150 kV | HV 50–150 kV |
| 851 | `map.legend.ehv220380` | EHV 220–380 kV | EHV 220–380 kV |
| 852 | `map.legend.bridgeEstimated` | brug (geschat) | bridge (estimated) |
| 853 | `map.legend.hvStation` | HV-station | HV station |
| 854 | `map.legend.mainStation` | Hoofdstation | Main station |
| 855 | `map.legend.lvTrafo` | LS-trafo (Netstation) | LV transformer (distribution substation) |
| 856 | `map.legend.trafoLoadTitle` | TRAFO-BELASTING | TRANSFORMER LOAD |
| 857 | `map.legend.trafoLoadNote` | (piek / capaciteit · netkaart geschat, modelknopen berekend) | (peak / capacity · grid map estimated, model nodes computed) |
| 858 | `map.legend.load60` | onder 60 % — ruim | under 60 % — ample |
| 859 | `map.legend.load6080` | 60–80 % | 60–80 % |
| 860 | `map.legend.load80100` | 80–100 % — krap | 80–100 % — tight |
| 861 | `map.legend.load100` | boven 100 % — overbelast | above 100 % — overloaded |
| 862 | `map.legend.loadUnknown` | onbekend | unknown |
| 863 | `map.legend.congestionTitle` | TRANSPORTSCHAARSTE | TRANSPORT SCARCITY |
| 864 | `map.legend.congestionFeedin` | (opwek / ODN) | (generation / ODN) |
| 865 | `map.legend.congestionOfftake` | (afname / LDN) | (offtake / LDN) |
| 866 | `map.legend.ample` | ruim | ample |
| 867 | `map.legend.limited` | beperkt | limited |
| 868 | `map.legend.full` | vol | full |
| 869 | `map.legend.queue` | wachtrij / congestie | queue / congestion |
| 870 | `map.legend.outagesTitle` | STORINGEN | OUTAGES |
| 871 | `map.legend.outagesNote` | (12 mnd, PC4) | (12 months, PC4) |
| 872 | `map.legend.outages14` | 1–4 | 1–4 |
| 873 | `map.legend.outages59` | 5–9 | 5–9 |
| 874 | `map.legend.outages10` | 10 of meer | 10 or more |
| 875 | `map.legend.feedersTitle` | VERZORGINGSGEBIEDEN | SUPPLY AREAS |
| 876 | `map.legend.feederArea` | gebied · optelsom van de gekoppelde panden | area · the sum of the linked buildings |
| 877 | `map.legend.feederEstimated` | hiërarchie geschat (attach-brug) | hierarchy estimated (attach bridge) |
| 878 | `map.legend.chargersTitle` | LAADPALEN | CHARGING POINTS |
| 879 | `map.legend.publicCharger` | Publieke laadpaal | Public charging point |
| 880 | `map.level.lvTrafo` | LS-trafo | LV transformer |
| 881 | `map.level.mvStation` | MS-station | MV station |
| 882 | `map.level.hvStation` | HV-station | HV station |
| 883 | `map.sources` | bronnen | sources |
| 884 | `map.readout.charger` | Laadpaal | Charging point |
| 885 | `map.readout.chargePoints` | ␣· {n} laadpunten | ␣· {n} charge points |
| 886 | `map.readout.chargePoint` | ␣· {n} laadpunt | ␣· {n} charge point |
| 887 | `map.readout.chargerKw` | Tot {kw} kW per punt | Up to {kw} kW per point |
| 888 | `map.readout.chargerTotKw` | ␣· {kw} kW opgesteld | ␣· {kw} kW installed |
| 889 | `map.readout.congQueue` | wachtrij/vol (rood) | queue/full (red) |
| 890 | `map.readout.congFull` | vol (oranje) | full (orange) |
| 891 | `map.readout.congLimited` | beperkt (geel) | limited (yellow) |
| 892 | `map.readout.congAmple` | ruim (groen) | ample (green) |
| 893 | `map.readout.congUnknown` | onbekend | unknown |
| 894 | `map.readout.supplyArea` | Voedingsgebied · {rnb} | Supply area · {rnb} |
| 895 | `map.readout.offtakeLabel` | Afname (verbruik): {state} | Offtake (consumption): {state} |
| 896 | `map.readout.feedinLabel` | Opwek (teruglevering): {state} | Generation (feed-in): {state} |
| 897 | `map.readout.capMw` | ␣· {used}/{cap} MW | ␣· {used}/{cap} MW |
| 898 | `map.readout.queueMw` | , wachtrij {mw} MW | , queue {mw} MW |
| 899 | `map.readout.nbnlSource` | Bron: NBNL-capaciteitskaart (gemeten). | Source: NBNL capacity map (measured). |
| 900 | `map.readout.postcodeArea` | Postcodegebied {pc4} | Postcode area {pc4} |
| 901 | `map.readout.outageLine` | {n12} storingen in 12 mnd · {ntot} totaal (sinds 2012) | {n12} outages in 12 months · {ntot} total (since 2012) |
| 902 | `map.readout.outageLineOne` | {n12} storing in 12 mnd · {ntot} totaal (sinds 2012) | {n12} outage in 12 months · {ntot} total (since 2012) |
| 903 | `map.readout.outageSource` | Liander iStoringen (elektriciteit). Stedin-gebieden: geen data. | Liander iStoringen (electricity). Stedin areas: no data. |
| 904 | `map.readout.feederLv` | LS-trafo · verzorgingsgebied | LV transformer · supply area |
| 905 | `map.readout.feederMv` | MS-station · verzorgingsgebied | MV station · supply area |
| 906 | `map.readout.feederHv` | HV-station · verzorgingsgebied | HV station · supply area |
| 907 | `map.readout.feederBuildings` | {n} panden | {n} buildings |
| 908 | `map.readout.feederLvCount` | ␣· {n} LS-trafo's | ␣· {n} LV transformers |
| 909 | `map.readout.feederMvCount` | ␣· {n} MS-gebieden | ␣· {n} MV areas |
| 910 | `map.readout.hierarchyPrefix` | Hiërarchie naar boven: {state} | Hierarchy upwards: {state} |
| 911 | `map.readout.hierarchyCertain` | zeker (over echt netpad) | certain (over a real grid path) |
| 912 | `map.readout.hierarchyEstimated` | geschat (via attach-brug) | estimated (via the attach bridge) |
| 913 | `map.readout.noTennet` | ␣· bereikt TenneT niet | ␣· does not reach TenneT |
| 914 | `map.readout.feederShape` | Vorm = optelsom van de gekoppelde panden (flex-lab); hoger niveau = union van het lagere. Klik op de lege kaart om te wissen. | The shape is the sum of the linked buildings (flex-lab); a higher level is the union of the lower one. Click the empty map to clear. |
| 915 | `map.readout.trafoLoad` | Belasting {pct}% · piek {peak} kW / {kva} kVA | Load {pct}% · peak {peak} kW / {kva} kVA |
| 916 | `map.readout.estimated` | (geschat) | (estimated) |
| 917 | `map.readout.noTrafoData` | Geen belastingdata voor deze trafo. | No load data for this transformer. |
| 918 | `map.readout.clickToClear` | Klik op de lege kaart om te wissen. | Click the empty map to clear. |
| | **App header, layers popover and the small map read-out (A-16 sweep, 27 Jul)** | | |
| 919 | `app.dataset.businesspark` | Bedrijventerrein | Business park |
| 920 | `app.dataset.residential` | Woonwijk | Residential area |
| 921 | `app.basemap.map` | Kaart | Map |
| 922 | `app.basemap.aerial` | Foto | Photo |
| 923 | `app.static.title` | Engine-server niet bereikbaar — statische momentopname; start spike/tools/run_server.ps1 voor interactieve sliders | Engine server unreachable — a static snapshot; start spike/tools/run_server.ps1 for interactive sliders |
| 924 | `app.static.badge` | Statisch | Static |
| 925 | `app.aria.dataset` | Kies dataset | Choose dataset |
| 926 | `app.aria.view` | Aanzicht: 2D of 3D | View: 2D or 3D |
| 927 | `app.aria.basemap` | Ondergrond | Base map |
| 928 | `app.layers.title` | Kaartlagen kiezen | Choose map layers |
| 929 | `app.layers.electricityGrid` | Elektriciteitsnet | Electricity grid |
| 930 | `app.layers.netLines` | Kabels & lijnen | Cables & lines |
| 931 | `app.layers.trafoBottlenecks` | Trafo-knelpunten (belasting) | Transformer bottlenecks (load) |
| 932 | `app.layers.trafoNote` | Kleurt de modelknopen naar piek/capaciteit, berekend uit de doorrekening. Klik een trafo voor het belasting-detail. | Colours the model nodes by peak/capacity, computed from the run. Click a transformer for the load detail. |
| 933 | `app.layers.extra` | Extra lagen | Extra layers |
| 934 | `app.layers.publicChargers` | Publieke laadpalen | Public charging points |
| 935 | `app.layers.outages` | Storingen (12 mnd, PC4) | Outages (12 months, PC4) |
| 936 | `app.layers.congestion` | Transportschaarste (voedingsgebieden) | Transport scarcity (supply areas) |
| 937 | `app.layers.congOfftake` | afname (LDN) | offtake (LDN) |
| 938 | `app.layers.congFeedin` | opwek (ODN) | generation (ODN) |
| 939 | `app.layers.feeders` | Verzorgingsgebieden (LV/MS/HV) | Supply areas (LV/MV/HV) |
| 940 | `app.layers.feedersNote` | Bottom-up uit de pand→trafo-koppeling (flex-lab). Hoger niveau = optelsom van het lagere. Klik een gebied voor de geneste keten. | Bottom-up from the building→transformer link (flex-lab). A higher level is the sum of the lower one. Click an area for the nested chain. |
| 941 | `app.layers.overlayHeading` | Kaartlaag (kleuring) | Map layer (colouring) |
| 942 | `app.help.aria` | Uitleg tonen | Show explanation |
| 943 | `app.gcView.aria` | Aanzicht van deze aansluiting | View of this grid connection |
| 944 | `app.gcView.connection` | Aansluiting | Grid connection |
| 945 | `app.gcView.company` | Bedrijfsscherm | Company screen |
| 946 | `app.readout.peakFeedinShort` | Piek teruglev. | Peak feed-in |
| | **Energy hub — the on-device scenario slots and the pipes button (A-16 sweep, 27 Jul)** | | |
| 947 | `ehub.slots.tabSave` | Bewaar een scenario | Save a scenario |
| 948 | `ehub.slots.tabLoad` | Laad een scenario in | Load a scenario |
| 949 | `ehub.slots.nameHint` | Geef je scenario een naam en klik rechts op het icoontje | Give your scenario a name and click the icon on the right |
| 950 | `ehub.slots.namePlaceholder` | bijvoorbeeld: veel wind, weinig zon | for example: lots of wind, little sun |
| 951 | `ehub.slots.overwrite` | Overschrijf | Overwrite |
| 952 | `ehub.slots.save` | Bewaar | Save |
| 953 | `ehub.slots.overwriteNote` | Er staat al een scenario met deze naam op dit apparaat; bewaren zet dat over. | A scenario with this name is already on this device; saving overwrites it. |
| 954 | `ehub.slots.pickHint` | Selecteer een scenario in de keuzelijst en klik op het icoontje | Select a scenario from the list and click the icon |
| 955 | `ehub.slots.none` | Geen Saves Beschikbaar | No saves available |
| 956 | `ehub.slots.load` | Laad | Load |
| 957 | `ehub.slots.meta` | {when} · {sliders} · bewaard toen het scenario "{scenario}" aanstond | {when} · {sliders} · saved while the scenario "{scenario}" was on |
| 958 | `ehub.slots.unknownScenario` | onbekend | unknown |
| 959 | `ehub.slots.confirmDelete` | Zeker? Klik nog één keer om te verwijderen | Sure? Click once more to delete |
| 960 | `ehub.slots.delete` | Verwijder van dit apparaat | Delete from this device |
| 961 | `ehub.slots.empty` | Er zijn nog geen scenario's opgeslagen. | No scenarios have been saved yet. |
| 962 | `ehub.slots.ok` | Gelukt: | Done: |
| 963 | `ehub.slots.failed` | Niet gelukt: | Failed: |
| 964 | `ehub.slots.disconnected` | De schuiven staan nog niet op het scherm, dus er is nu niets om te bewaren of in te laden. | The sliders are not on the screen yet, so there is nothing to save or load right now. |
| 965 | `ehub.slots.honesty` | Deze scenario's staan alleen in deze browser, op dit apparaat: ze gaan niet naar de rekenmachine, ze staan niet op een andere computer en ze zijn weg als je de browsergegevens wist. Een scenario bewaart de schuiven en de naam van het scenario dat aanstond — niet de leden van de hub, niet de contracten en niet de stand van de simulatie. | These scenarios live only in this browser, on this device: they do not go to the engine, they are not on another computer, and they are gone once you clear the browser data. A scenario stores the sliders and the name of the scenario that was on — not the members of the hub, not the contracts and not the state of the simulation. |
| 966 | `ehub.slots.original` | In het origineel loopt dit via AnyLogic-gebruikersbestanden (f_saveScenario / f_initializeUserSavedScenarios) en haalt "laden" een heel bewaard model terug; die laag is niet geport. Wat hier staat is dus iets kleiners: het zet alleen de schuiven terug. | In the original this runs through AnyLogic user files (f_saveScenario / f_initializeUserSavedScenarios) and "load" brings back a whole saved model; that layer is not ported. What is here is therefore something smaller: it only puts the sliders back. |
| 967 | `ehub.slots.slider` | {n} schuif | {n} slider |
| 968 | `ehub.slots.sliders` | {n} schuiven | {n} sliders |
| 969 | `ehub.slots.saved` | Bewaard als "{name}" — {sliders}, {when}. | Saved as "{name}" — {sliders}, {when}. |
| 970 | `ehub.slots.setCount` | {applied} van de {sliders} gezet | {applied} of the {sliders} set |
| 971 | `ehub.slots.skippedMissing` | {n} overgeslagen — niet meer aangeboden door de rekenmachine ({names}) | {n} skipped — no longer offered by the engine ({names}) |
| 972 | `ehub.slots.skippedRange` | {n} overgeslagen — de bewaarde waarde valt buiten het bereik van nu ({names}) | {n} skipped — the saved value falls outside today's range ({names}) |
| 973 | `ehub.slots.tailRecomputed` | ␣De rekenmachine rekent het jaar opnieuw. Het scenariovakje hierboven volgt de rekenmachine, niet het slot. | ␣The engine recomputes the year. The scenario box above follows the engine, not the slot. |
| 974 | `ehub.slots.tailNothing` | ␣Er is niets naar de rekenmachine gestuurd, dus er is ook niets herrekend. | ␣Nothing was sent to the engine, so nothing was recomputed either. |
| 975 | `ehub.slots.loaded` | Geladen uit "{name}": {parts}.{tail} | Loaded from "{name}": {parts}.{tail} |
| 976 | `ehub.slots.deleted` | "{name}" staat niet meer op dit apparaat. | "{name}" is no longer on this device. |
| 977 | `ehub.slots.noneOnDevice` | nog niets op dit apparaat | nothing on this device yet |
| 978 | `ehub.slots.countOnDevice` | {n} op dit apparaat | {n} on this device |
| 979 | `ehub.pipes` | Leidingen | Pipes |
| 980 | `ehub.pipesNote` | staat nu in het Lagen-menu linksonder | now sits in the Layers menu at the bottom left |
| 981 | `ehub.blockedExtra` | Wat de knop hier nu wél doet: de schuiven bewaren en terugzetten in deze browser, op dit apparaat. | What the button here does do: save and restore the sliders in this browser, on this device. |
| | **CAPEX asset dialog — the 15 check-box captions, verbatim from the original dialog** | | |
| 982 | `capex.asset.storageElectric` | Batterij | Battery |
| 983 | `capex.asset.photovoltaic` | Zonnepanelen | Solar panels |
| 984 | `capex.asset.heatPumpAir` | Warmtepompen | Heat pumps |
| 985 | `capex.asset.photothermal` | PT-panelen | Solar thermal panels |
| 986 | `capex.asset.windmill` | Windturbine | Wind turbine |
| 987 | `capex.asset.electrolyser` | Waterstof Electrolyser | Hydrogen electrolyser |
| 988 | `capex.asset.hydrogenStorage` | Waterstof tank | Hydrogen tank |
| 989 | `capex.asset.fuelCell` | Waterstof Fuelcell | Hydrogen fuel cell |
| 990 | `capex.asset.dieselGenerator` | Diesel generator | Diesel generator |
| 991 | `capex.asset.methaneGenerator` | Gas generator | Gas generator |
| 992 | `capex.asset.gasBurner` | Gasbranders | Gas burners |
| 993 | `capex.asset.electricVehicle` | Elektrische Auto's | Electric cars |
| 994 | `capex.asset.electricVan` | Elektrische busjes | Electric vans |
| 995 | `capex.asset.electricTruck` | Elektrische Trucks | Electric trucks |
| 996 | `capex.asset.hydrogenTruck` | Waterstof Trucks | Hydrogen trucks |
| 997 | `capex.reason.absent` | niet in deze doorrekening — de engine stuurt hier geen CAPEX/OPEX voor | not in this run — the engine sends no CAPEX/OPEX for it |
| 998 | `capex.reason.zero` | aantal 0 in deze doorrekening — er is niets om mee te rekenen | count 0 in this run — there is nothing to compute with |
| 999 | `capex.dialog.title` | Welke assets moeten meegenomen worden in de totaal berekening? | Which assets should be included in the total calculation? |
| 1000 | `capex.dialog.hint` | (Selecteer welke assets wel moeten worden meegenomen) | (Select which assets should be included) |
| 1001 | `capex.dialog.scope` | Geldt voor: {scope} | Applies to: {scope} |
| 1002 | `capex.dialog.dead` | De {n} grijze regels zitten niet in deze doorrekening — daarvoor stuurt de engine geen CAPEX/OPEX, dus er valt niets aan of uit te vinken. | The {n} grey rows are not in this run — the engine sends no CAPEX/OPEX for them, so there is nothing to tick or untick. |
| 1003 | `capex.dialog.noneTicked` | Met niets aangevinkt staan CAPEX en OPEX op € 0 — dat is de uitkomst van je keuze, geen meting. | With nothing ticked, CAPEX and OPEX read € 0 — that is the outcome of your choice, not a measurement. |
| 1004 | `capex.dialog.foot` | {n} assets in de lijst van het origineel; een vinkje weglaten haalt het jaarbedrag van dat asset uit het CAPEX/OPEX-totaal, het rekent niets nieuw uit. | {n} assets in the original's list; leaving a tick off removes that asset's yearly amount from the CAPEX/OPEX total, it computes nothing new. |
| | **Small components — chart export, tabs, KPI delta, theme, legend, sun clock (A-16 sweep, 27 Jul)** | | |
| 1005 | `chart.download.title` | Download deze grafiek als PNG-afbeelding | Download this chart as a PNG image |
| 1006 | `chart.download.aria` | Download grafiek {label} als afbeelding | Download chart {label} as an image |
| 1007 | `company.tabs.modeAria` | Resultaten: Energie, Financieel of Duurzaamheid | Results: Energy, Financial or Sustainability |
| 1008 | `company.tabs.subAria` | Grafiekkeuze binnen deze weergave | Chart choice within this view |
| 1009 | `kpi.deltaTitle` | Verschil t.o.v. de Huidige situatie | Difference from the current situation |
| 1010 | `kpi.deltaSuffix` | ␣t.o.v. nu | ␣vs. now |
| 1011 | `notBuilt.prefix` | Nog niet gebouwd — hier komt {name} | Not built yet — {name} goes here |
| 1012 | `seg.notBuilt` | nog niet gebouwd | not built yet |
| 1013 | `theme.toLight` | Schakel naar licht thema | Switch to the light theme |
| 1014 | `theme.toDark` | Schakel naar donker thema | Switch to the dark theme |
| 1015 | `mapLegend.hide` | Legenda verbergen | Hide legend |
| 1016 | `mapLegend.show` | Legenda tonen | Show legend |
| 1017 | `mapLegend.empty` | Niets om uit te leggen: er staat nog geen laag aan. | Nothing to explain: no layer is switched on yet. |
| 1018 | `sun.high` | zon {deg}° hoog · {compass} | sun {deg}° high · {compass} |
| 1019 | `sun.below` | zon {deg}° onder de horizon | sun {deg}° below the horizon |
| 1020 | `sun.pause` | Pauzeer het jaar (loopt nu op {speed}) | Pause the year (currently running at {speed}) |
| 1021 | `sun.play` | Speel het jaar af ({speed} — {hours} gesimuleerde uur per seconde) | Play the year ({speed} — {hours} simulated hours per second) |
| 1022 | `sun.pauseAria` | Pauzeer | Pause |
| 1023 | `sun.playAria` | Speel af | Play |
| 1024 | `sun.moment` | Gesimuleerd moment: dag {day} van 2025 · engine-stap {step} van 35040 (kwartierstappen, jaar 2025, start 1 januari) | Simulated moment: day {day} of 2025 · engine step {step} of 35040 (quarter-hour steps, year 2025, starting 1 January) |
| 1025 | `sun.scrubAria` | Moment in het gesimuleerde jaar | Moment in the simulated year |
| 1026 | `sun.neutralTitle` | Een kaartlaag kleurt de gebouwen naar datawaarde. Zon-kleur en nacht zijn daarom uit; de richting van het licht blijft de klok volgen. | A map layer colours the buildings by data value. Sun colour and night are therefore off; the direction of the light keeps following the clock. |
| 1027 | `sun.neutral` | laag actief - licht neutraal | layer active - light neutral |
| 1028 | `sun.speedLabel` | 1 dag / 20 s | 1 day / 20 s |
| 1029 | `sun.phase.night` | nacht | night |
| 1030 | `sun.phase.twilight` | schemer | twilight |
| 1031 | `sun.phase.golden` | gouden uur | golden hour |
| 1032 | `sun.phase.day` | dag | day |
| 1033 | `heat.tooltipMultiple` | {x} x {label}{est} | {x} x {label}{est} |
| 1034 | `heat.tooltipPercent` | {pct} % van {label}{est} | {pct} % of {label}{est} |
| 1035 | `heat.estimatedSuffix` | ␣(geschat) | ␣(estimated) |
| 1036 | `heat.strongestInCell` | sterkste kwartier in dit vak | strongest quarter-hour in this cell |
| 1037 | `heat.axisHourOfDay` | uur van de dag | hour of the day |
| 1038 | `map.overlay.bucket.noPv` | geen opwek | no generation |
| 1039 | `map.overlay.bucket.ownDriveway` | eigen oprit | own driveway |
| 1040 | `map.overlay.bucket.publicParking` | openbaar parkeren | public parking |
| 1041 | `map.overlay.bucket.notAHome` | geen woning / onbekend | not a home / unknown |
| 1042 | `map.overlay.bucket.before1945` | voor 1945 | before 1945 |
| 1043 | `map.overlay.bucket.from2005` | vanaf 2005 | from 2005 |
| | **Left rail (ControlPanel), onboarding splash and the scenario-slot messages** | | |
| 1044 | `controls.type.electricity` | Elektriciteit | Electricity |
| 1045 | `controls.type.heat` | Warmte | Heat |
| 1046 | `controls.type.transport` | Transport | Transport |
| 1047 | `controls.page.companiesVehicleMix` | Bedrijven — voertuigmix | Companies — vehicle mix |
| 1048 | `controls.page.companiesVehicleMix.placeholder` | Nog niet gebouwd — hier komen de twee verhoudingsblokken van deze pagina | Not built yet — the two ratio blocks of this page go here |
| 1049 | `controls.page.companiesVehicleMix.detail` | In het origineel staan hier "Verhouding - VrachtWagens" (Elektrisch, Waterstof, Fossiele brandstof) en "Verhouding - Busjes" (Elektrisch, Fossiele brandstof): vijf schuiven van 0 tot 100%. De rekenmachine kent deze pagina wél — de groep mob_companies2 staat in haar lijst — maar geeft hem leeg terug: die vijf schuiven staan met opzet dicht, omdat de vervangingslus in de bron erop kan blijven hangen. Gaan ze open, dan vult deze pagina zichzelf en verdwijnt dit blok. | In the original this page carries "Ratio - Trucks" (Electric, Hydrogen, Fossil fuel) and "Ratio - Vans" (Electric, Fossil fuel): five sliders from 0 to 100%. The engine does know this page — the group mob_companies2 is in its list — but returns it empty: those five sliders are deliberately closed, because the replacement loop in the source can hang on them. Once they open, this page fills itself and this block disappears. |
| 1050 | `controls.section.regional` | Regionaal niveau | Regional level |
| 1051 | `controls.section.local` | Lokaal niveau - Individuele assets toevoegen | Local level - adding individual assets |
| 1052 | `controls.section.local.placeholder` | Nog niet gebouwd — hier komt het blok met de knoppen Zonnepark, Windpark en Buurtbatterij | Not built yet — the block with the Solar park, Wind park and Neighbourhood battery buttons goes here |
| 1053 | `controls.section.local.detail` | Die drie knoppen zetten in het origineel één park of één batterij los op de kaart; dat vraagt een netaansluiting tijdens de run (f_createGridConnectionDuringRuntime) en de GIS-polygonen, en die laag is niet geport. De vier schuiven hierboven zijn wél echt: die komen rechtstreeks uit de rekenmachine. | In the original those three buttons drop a single park or battery onto the map; that needs a grid connection during the run (f_createGridConnectionDuringRuntime) and the GIS polygons, and that layer is not ported. The four sliders above are real: they come straight from the engine. |
| 1054 | `controls.info.scenario` | Nog niet gebouwd — hier komt de uitleg bij het scenario "{name}". | Not built yet — the explanation for the scenario "{name}" goes here. |
| 1055 | `controls.info.slider` | Nog niet gebouwd — hier komt de uitleg bij "{name}". | Not built yet — the explanation for "{name}" goes here. |
| 1056 | `controls.scenarioGroup` | Kies scenario | Choose scenario |
| 1057 | `controls.custom` | Custom | Custom |
| 1058 | `controls.typeAria` | Type | Type |
| 1059 | `controls.ehub.show` | De energiehub tonen | Show the energy hub |
| 1060 | `controls.ehub.notWired` | De energiehub is hier nog niet aangesloten | The energy hub is not wired up here yet |
| 1061 | `onboarding.aria` | Welkom bij LUX energy twin | Welcome to LUX energy twin |
| 1062 | `onboarding.wholeYear` | heel jaar | a whole year |
| 1063 | `onboarding.left` | Links | On the left |
| 1064 | `onboarding.right` | Rechts | On the right |
| 1065 | `onboarding.map` | kaart | map |
| 1066 | `onboarding.cta` | Aan de slag | Get started |
| 1067 | `slots.err.noStorage` | Deze browser wil niets opslaan (privémodus of vol). Er is niets bewaard. | This browser will not store anything (private mode or full). Nothing was saved. |
| 1068 | `slots.err.noName` | Geef het scenario eerst een naam. | Give the scenario a name first. |
| 1069 | `slots.err.notLoadedSave` | De schuiven zijn nog niet geladen, dus er is niets om te bewaren. | The sliders have not loaded yet, so there is nothing to save. |
| 1070 | `slots.err.noSliders` | Er staan nog geen schuiven op het scherm, dus er is niets om te bewaren. | There are no sliders on the screen yet, so there is nothing to save. |
| 1071 | `slots.err.full` | Er passen {max} scenario's op dit apparaat. Verwijder er eerst een. | {max} scenarios fit on this device. Delete one first. |
| 1072 | `slots.err.notLoadedLoad` | De schuiven zijn nog niet geladen, dus er is niets om in te laden. | The sliders have not loaded yet, so there is nothing to load. |
| 1073 | `slots.err.gone` | Dat scenario staat niet meer op dit apparaat. | That scenario is no longer on this device. |
| 1074 | `onboarding.pitch.a` | Sleep aan zon, wind, batterijen en vraag — en zie een␣ | Drag sun, wind, batteries and demand — and watch␣ |
| 1075 | `onboarding.pitch.b` | ␣in seconden herrekenen. Volledig in de browser, zonder AnyLogic. | ␣recompute in seconds. Entirely in the browser, without AnyLogic. |
| 1076 | `onboarding.step1.b` | ␣stel je het scenario in. | ␣is where you set the scenario. |
| 1077 | `onboarding.step2.b` | ␣lezen de kengetallen en grafieken mee. | ␣the key figures and charts read along. |
| 1078 | `onboarding.step3.a` | De␣ | The␣ |
| 1079 | `onboarding.step3.b` | ␣toont de netinfrastructuur. | ␣shows the grid infrastructure. |
| 1080 | `onboarding.hint.a` | Later terugzien? Klik op␣ | Want to see this again? Click␣ |
| 1081 | `onboarding.hint.b` | ␣rechtsboven. | ␣at the top right. |
| 1082 | `capex.dialog.countA` | Meegerekend:␣ | Counted:␣ |
| 1083 | `capex.dialog.countB` | ␣van de␣ | ␣of the␣ |
| 1084 | `capex.dialog.countC` | ␣assets die deze doorrekening heeft. | ␣assets this run has. |
| 1085 | `controls.customNote.a` | Een handmatige schuif zet het scenario op␣ | Moving a slider by hand sets the scenario to␣ |
| 1086 | `controls.customNote.b` | ␣en herrekent het jaar. | ␣and recomputes the year. |
| | **The ⓘ texts the engine does not serve (Auke, 27 Jul: "voeg overal waar er een i is de tekst toe")** | | |
| 1087 | `controls.info.scenario.huidige` | Het huidige scenario bevat de energie dynamieken van dit moment. Dit omvat o.a. de huidige zonnepanelen, het aantal elektrische voertuigen per buurt, de energie consumptie profielen van bedrijven en de huidige gasconsumptie voor verwarming. | The current scenario holds the energy dynamics of this moment. That covers, among other things, the solar panels installed today, the number of electric vehicles per neighbourhood, the energy consumption profiles of the companies and the gas consumption for heating as it is now. |
| 1088 | `controls.info.scenario.toekomstplannen` | Dit scenario voert bij elk bedrijf de plannen uit die het zelf heeft opgegeven: extra zonnepanelen op het dak, een batterij, een andere aansluitcapaciteit en een ander verwarmingssysteem. De gezamenlijke buurtbatterij en de waterstofinstallatie blijven hier uit staan; die horen bij de twee scenario's eronder. | This scenario carries out, per company, the plans that company entered itself: extra solar panels on the roof, a battery, a different connection capacity and a different heating system. The shared neighbourhood battery and the hydrogen installation stay switched off here; they belong to the two scenarios below. |
| 1089 | `controls.info.scenario.buurtbatterij` | Hetzelfde als Toekomstplannen, en daar bovenop gaat de gezamenlijke buurtbatterij van het gebied aan. Die batterij laadt op als er stroom over is en levert weer terug als er tekort is, en vlakt zo het profiel van het hele gebied af. | The same as Future plans, and on top of that the area's shared neighbourhood battery is switched on. That battery charges when there is power to spare and gives it back when there is a shortfall, flattening the profile of the whole area. |
| 1090 | `controls.info.scenario.waterstof` | Hetzelfde als Toekomstplannen, en daar bovenop gaat de waterstofinstallatie aan, die van stroom waterstof maakt. Bij bedrijven die nieuwe elektrische vrachtwagens in hun plannen hebben staan, gaat ongeveer de helft daarvan op waterstof rijden in plaats van op stroom. | The same as Future plans, and on top of that the hydrogen installation is switched on, which turns electricity into hydrogen. At companies whose plans contain new electric trucks, about half of those run on hydrogen instead of on electricity. |
| 1091 | `controls.info.scenario.netcongestie2030` | Een beeld van de wijk in 2030 zonder opslag: de helft van de daken heeft zonnepanelen, 6 van de 10 woningen verwarmen met een warmtepomp, 4 van de 10 koken elektrisch, 3 van de 10 rijden elektrisch en alle openbare laadpalen staan aan. Thuisbatterijen zijn er niet en de buurtbatterijen staan uit. | A picture of the neighbourhood in 2030 without storage: half of the roofs carry solar panels, 6 in 10 homes heat with a heat pump, 4 in 10 cook electrically, 3 in 10 drive electric and every public charging point is switched on. There are no home batteries and the neighbourhood batteries are off. |
| 1092 | `controls.info.scenario.oplossing2030` | Dezelfde wijk in 2030 als het scenario erboven, maar nu mét opslag: elk huis met zonnepanelen krijgt er een thuisbatterij bij en de drie buurtbatterijen staan aan. Zonnepanelen, warmtepompen, elektrisch koken en elektrisch rijden staan precies gelijk, zodat het verschil alleen de opslag is. | The same neighbourhood in 2030 as the scenario above, but now with storage: every house with solar panels also gets a home battery, and the three neighbourhood batteries are switched on. Solar panels, heat pumps, electric cooking and electric driving are set exactly the same, so the only difference is the storage. |
| 1093 | `controls.info.slider.householdHtDistrictHeating` | Met deze schuif stel je in welk deel van de woningen verwarmt via een warmtenet op hoge temperatuur. Dat gaat zowel over het verwarmen van de ruimtes als over warm water: de woning krijgt er een afleverset voor, in plaats van een eigen ketel of warmtepomp. | This slider sets what share of the homes is heated through a high-temperature heat network. That covers both space heating and hot water: the home gets a delivery set for it instead of its own boiler or heat pump. |
| 1094 | `controls.info.slider.householdLtDistrictHeating` | Deze regel laat zien welk deel van de woningen vandaag op een warmtenet op lage temperatuur zit. Hij is niet te verzetten: het oorspronkelijke model kan dit type niet bouwen, dus hem omhoog zetten zou de verwarming uit die woningen halen zonder er iets voor terug te zetten. | This row shows what share of the homes is on a low-temperature heat network today. It cannot be moved: the original model cannot build this type, so raising it would take the heating out of those homes without putting anything back. |
| 1095 | `controls.info.slider.companyGasBurner` | Met deze schuif stel je in welk deel van de bedrijven verwarmt met een gasketel. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. | This slider sets what share of the companies heats with a gas boiler. That covers space heating, the demand for hot water and any heat used in business processes. |
| 1096 | `controls.info.slider.companyHybridHeatpump` | Met deze schuif stel je in welk deel van de bedrijven verwarmt met een hybride warmtepomp: een warmtepomp met een gasbrander ernaast. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen. | This slider sets what share of the companies heats with a hybrid heat pump: a heat pump with a gas burner alongside it. That covers space heating, the demand for hot water and any heat used in business processes. |
| 1097 | `controls.info.slider.companyHeatPump` | Met deze schuif stel je in welk deel van de bedrijven verwarmt met een elektrische warmtepomp. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen; die warmte komt dan uit stroom in plaats van uit gas. | This slider sets what share of the companies heats with an electric heat pump. That covers space heating, the demand for hot water and any heat used in business processes; that heat then comes from electricity instead of from gas. |
| 1098 | `controls.info.slider.companyDistrictHeating` | Met deze schuif stel je in welk deel van de bedrijven verwarmt via een warmtenet op hoge temperatuur. Is er voor dat net geen warmtebron ingesteld, dan telt de geleverde warmte als import van buiten het gebied. | This slider sets what share of the companies is heated through a high-temperature heat network. If no heat source is set for that network, the delivered heat counts as import from outside the area. |
| 1099 | `controls.info.slider.companyEboiler` | Deze regel hoort bij bedrijven die verwarmen met een elektrische boiler. Hij is niet te verzetten: ook in het oorspronkelijke model doet deze schuif niets, en hem hier werkend maken zou een rekenregel verzinnen die nergens bestaat. | This row belongs to companies that heat with an electric boiler. It cannot be moved: in the original model this slider does nothing either, and making it work here would invent a calculation that exists nowhere. |
| 1100 | `controls.info.slider.companyCustomHeating` | Deze regel laat zien welk deel van de bedrijven verwarmt met een eigen, samengesteld systeem: meerdere warmtebronnen naast elkaar, of een andere ingewikkelde situatie. Zo'n systeem is niet door één ander systeem te vervangen, dus deze regel is wel af te lezen maar niet te verzetten. | This row shows what share of the companies heats with its own, composite system: several heat sources side by side, or another complicated situation. Such a system cannot be swapped for one single other system, so this row can be read but not moved. |
| 1101 | `controls.info.slider.companySpreadCharging` | Zet je dit aan, dan laden de voertuigen van alle bedrijven in het gebied slim: ze laden zo hard als er nog ruimte is binnen de aansluiting, in plaats van meteen op vol vermogen. Zou de accu daardoor niet op tijd vol zijn, dan wordt aan het eind alsnog op vol vermogen geladen. | Switch this on and the vehicles of every company in the area charge smartly: they charge as hard as there is still room within the connection, instead of going to full power straight away. If the battery would then not be full in time, it still charges at full power at the end. |
| | **Chart download names — the id in the PNG file name and the download aria-label** | | |
| 1102 | `chart.name.monthBalance` | maandbalans | month balance |
| 1103 | `chart.name.yearBalance` | jaarbalans | year balance |
| 1104 | `chart.name.building` | pand | building |
| 1105 | `common.on` | aan | on |
| 1106 | `mapLegend.title` | LEGENDA | LEGEND |
| | **Mode ids in download names — the raw state id that used to leak into the PNG name** | | |
| 1107 | `mode.jaar` | jaar | year |
| 1108 | `mode.maand` | maand | month |
| 1109 | `mode.zomer` | zomer | summer |
| 1110 | `mode.winter` | winter | winter |
| 1111 | `mode.seizoen` | seizoen | season |
| 1112 | `mode.dagnacht` | dag-nacht | day-night |
| 1113 | `mode.week` | week | week |
| 1114 | `mode.weekweekend` | week-weekend | week-weekend |
| 1115 | `mode.zomerwinter` | zomer-winter | summer-winter |
| 1116 | `mode.hoogste` | hoogste afname | highest offtake |
| 1117 | `mode.laagste` | laagste afname | lowest offtake |
| 1118 | `mode.nacht` | nacht | night |
| 1119 | `mode.dag` | dag | day |
| 1120 | `mode.weekdagen` | weekdagen | weekdays |
| 1121 | `mode.weekend` | weekend | weekend |
| | **The redesigned results column (variant 22 port, 20 Aug 2026). All rows lux2: no remake counterpart.** | | |
| 1122 | `rc.dim.mode` | Soort | Mode |
| 1123 | `rc.dim.chart` | Grafiek | Chart |
| 1124 | `rc.dim.view` | Weergave | View |
| 1125 | `rc.dim.carrier` | Drager | Carrier |
| 1126 | `rc.dim.period` | Periode | Period |
| 1127 | `rc.dim.search` | Zoeken | Search |
| 1128 | `rc.panel.mode` | Kies soort | Choose mode |
| 1129 | `rc.panel.chart` | Kies grafiek | Choose chart |
| 1130 | `rc.panel.view` | Kies weergave | Choose view |
| 1131 | `rc.panel.carrier` | Kies drager | Choose carrier |
| 1132 | `rc.panel.period` | Kies periode | Choose period |
| 1133 | `rc.page.group` | Pagina binnen Full Simulation | Page within Full Simulation |
| 1134 | `rc.page.pick` | Toon {value} | Show {value} |
| 1135 | `rc.view.live` | Live | Live |
| 1136 | `rc.view.fullsim` | Jaarsimulatie | Full Simulation |
| 1137 | `rc.view.imexp` | Import/Export | Import/Export |
| 1138 | `rc.view.consprod` | Consumptie/Productie | Consumption/Production |
| 1139 | `rc.view.selfcons` | Zelfconsumptie | Self-consumption |
| 1140 | `rc.view.duurkromme` | Duurkromme | Duration curve |
| 1141 | `rc.view.heatmap` | Heatmap | Heatmap |
| 1142 | `rc.view.perQuarter` | Jaar (kwartier) | Year (quarter-hour) |
| 1143 | `rc.view.perMonth` | Maandtotalen | Monthly totals |
| 1144 | `rc.view.pie` | Verdeling | Distribution |
| 1145 | `rc.period.peakWeekOfftake` | Piekweek afname | Peak week offtake |
| 1146 | `rc.period.peakWeekFeedin` | Piekweek invoeding | Peak week feed-in |
| 1147 | `rc.period.peakDayOfftake` | Piekdag afname | Peak day offtake |
| 1148 | `rc.period.peakDayFeedin` | Piekdag invoeding | Peak day feed-in |
| 1149 | `rc.period.daytime` | Overdag | Daytime |
| 1150 | `rc.period.night` | 's Nachts | At night |
| 1151 | `rc.sent.showing` | Toont: | Showing: |
| 1152 | `rc.sent.previewing` | Voorbeeld: | Previewing: |
| 1153 | `rc.sent.change` | {dim} wijzigen — nu {value} | Change {dim} — now {value} |
| 1154 | `rc.cell.change` | {dim}: {value} — wijzigen | {dim}: {value} — change |
| 1155 | `rc.cell.locked` | {dim}: {value} — vast voor {chart} | {dim}: {value} — fixed for {chart} |
| 1156 | `rc.cell.off` | {dim}: niet van toepassing op {chart} | {dim}: does not apply to {chart} |
| 1157 | `rc.opt.notAvailable` | Niet beschikbaar | Not available |
| 1158 | `rc.scope.connection` | Aansluiting {id} | Connection {id} |
| 1159 | `rc.scope.building` | Pandtotaal over {count} aansluitingen | Building total over {count} connections |
| 1160 | `rc.scope.backToArea` | Terug naar het hele gebied | Back to the whole area |
| 1161 | `rc.scope.notHere` | {label} — niet te beantwoorden voor deze selectie | {label} — cannot be answered for this selection |
| 1162 | `rc.opt.noData` | {label} — nog geen engine-data | {label} — no engine data yet |
| 1163 | `rc.mode.dead` | {label} — niet beschikbaar: nog geen grafieken met data | {label} — not available: no charts with data yet |
| 1164 | `rc.search.title` | Alles doorzoeken | Search everything |
| 1165 | `rc.search.placeholder` | Typ om te filteren… | Type to filter… |
| 1166 | `rc.search.results` | Resultaten | Results |
| 1167 | `rc.search.none` | Geen resultaten. | No matches. |
| 1168 | `rc.search.typeChart` | Grafiek | Chart |
| 1169 | `rc.search.typeKf` | Kengetal · {where} | Key figure · {where} |
| 1170 | `rc.search.typePage` | Pagina · {where} | Page · {where} |
| 1171 | `rc.search.typeSeries` | Grafiekreeks | Chart series |
| 1172 | `rc.search.aria` | Zoek grafieken, kengetallen en grafiekreeksen | Search charts, key figures and chart series |
| 1173 | `rc.search.tip` | Elke grafiek, plus kengetallen en reeksen — Ctrl+K | Every chart, plus key figures and series — Ctrl+K |
| 1174 | `rc.calc.run` | Jaar simuleren | Calculate year |
| 1175 | `rc.calc.aria` | Simuleer het jaar met de huidige invoer | Calculate the year with the current inputs |
| 1176 | `rc.calc.rest` | Toont het laatst gesimuleerde resultaat | Showing the last calculated result |
| 1177 | `rc.calc.stale` | {n} wijziging(en) nog niet gesimuleerd | {n} change(s) not calculated yet |
| 1178 | `rc.calc.busy` | Bezig met simuleren… | Calculating… |
| 1179 | `rc.calc.done` | Gesimuleerd ✓ | Calculated ✓ |
| 1180 | `rc.opt.deadView` | {label} — niet beschikbaar | {label} — not available |
| 1181 | `rc.tool.group` | Wat de muis in de grafiek doet | What the pointer does on the chart |
| 1182 | `rc.tool.read` | Aflezen — waarden lezen door over de grafiek te bewegen | Read — read values by hovering over the chart |
| 1183 | `rc.tool.zoom` | Zoomen — sleep naar rechts om in te zoomen, naar links om uit te zoomen; dubbelklik voor het hele bereik | Zoom — drag right to zoom in, left to zoom out; double-click for the whole range |
| 1184 | `rc.tool.pan` | Verschuiven — sleep de grafiek door de tijd | Pan — drag the chart through time |
| 1185 | `rc.tool.ylock` | Zelfde y-as — verbruik en productie op één schaal, zodat hun hoogtes te vergelijken zijn; uit schaalt elk paneel op zijn eigen piek | Same y-axis — consumption and production on one scale, so their heights compare; off, each panel scales to its own peak |
| 1186 | `rc.prof.noCarrierSeries` | Geen tijdreeks voor {carrier} | No time series for {carrier} |
| 1187 | `rc.prof.noCarrierSeriesNote` | De engine levert alleen voor elektriciteit een reeks per kwartier. Gas, warmte, brandstof en waterstof hebben jaartotalen en maandbedragen, en niets per kwartier — er valt voor deze drager dus geen profiel te tekenen. | The engine only serves a quarter-hourly series for electricity. Gas, heat, fuel and hydrogen have year totals and monthly amounts, and nothing per quarter hour — so there is no profile to draw for this carrier. |
| 1188 | `rc.prof.noYearSeries` | Geen jaarreeks voor consumptie en productie | No year series for consumption and production |
| 1189 | `rc.prof.noYearSeriesNote` | Het jaarprofiel wordt per apparaat opgebouwd uit de asset-flow-reeksen van de motor, en deze doorrekening heeft er geen. Kies een piekweek of piekdag, of bekijk Import/Export voor het hele jaar. | The year profile is built per device from the engine asset-flow series, and this run carries none. Pick a peak week or peak day, or use Import/Export for the whole year. |
| 1190 | `rc.kf.title` | Kengetallen | Key figures |
| 1191 | `rc.kf.imported` | Geïmporteerd | Imported |
| 1192 | `rc.kf.exported` | Geëxporteerd | Exported |
| 1193 | `rc.tot.locallyGenerated` | Lokaal opgewekt | Locally generated |
| 1194 | `rc.tot.externalSources` | Externe bronnen | External sources |
| 1195 | `rc.tot.locallyUsed` | Lokaal gebruikt | Locally used |
| 1196 | `rc.tot.returnedToGrid` | Teruggeleverd aan het net | Returned to the grid |
| 1197 | `rc.tot.windowNote` | Gesommeerd over {what}: {hours} uur uit de kwartierreeks van de netto elektriciteitsbalans. | Summed over {what}: {hours} hours out of the quarter-hour series of the net electricity balance. |
| 1198 | `rc.flows.note` | Altijd het hele jaar — Stromen heeft geen periode. | Always the whole year — Flows has no period. |
| 1199 | `rc.grid.importLimit` | Afnamelimiet | Offtake limit |
| 1200 | `rc.grid.exportLimit` | Terugleverlimiet | Feed-in limit |
| 1201 | `rc.grid.importLimitUsed` | Afnamelimiet benut | Offtake limit used |
| 1202 | `rc.grid.exportLimitUsed` | Terugleverlimiet benut | Feed-in limit used |
| 1203 | `rc.grid.timeOverImport` | Tijd boven afnamelimiet | Time over offtake limit |
| 1204 | `rc.grid.timeOverExport` | Tijd boven terugleverlimiet | Time over feed-in limit |
| 1205 | `rc.grid.curvePeakOfftake` | {curve} — piek afname | {curve} — peak offtake |
| 1206 | `rc.grid.curvePeakFeedin` | {curve} — piek invoeding | {curve} — peak feed-in |
| 1207 | `rc.grid.limitNote` | De uren boven een limiet zijn geteld op de kwartierreeks van de netto elektriciteitsbalans, tegen de gecontracteerde capaciteit. | The hours over a limit are counted on the quarter-hour series of the net electricity balance, against the contracted capacity. |
| 1208 | `rc.legend.mean` | gem. {kW} kW | avg {kW} kW |
| 1209 | `rc.legend.hide` | Verbergen in de grafiek | Hide in the chart |
| | **── Per-connection profile split (multi-GC selection) ─────────────────────────────────────────────────** | | |
| 1210 | `rc.prof.split.toggle` | Toon onderscheid tussen aansluitingen | Show the connections separately |
| 1211 | `rc.prof.split.hint` | Stapelt dezelfde grafiek per aansluiting in plaats van als één totaal. | Stacks the same chart per connection instead of as one total. |
| 1212 | `rc.prof.split.tooltipTotal` | totaal over {n} aansluitingen | total over {n} connections |
| 1213 | `rc.prof.split.tooltipMore` | + {n} kleinere aansluitingen | + {n} smaller connections |
| 1214 | `rc.prof.year.daily` | Dagwaarden — de motor bewaarde voor deze doorrekening geen kwartierprofiel (storeTotalAssetFlows staat uit), dus inzoomen levert geen fijner beeld op en is uitgeschakeld. | Daily averages — the engine kept no quarter-hour profile for this run (storeTotalAssetFlows is off), so zooming in cannot reveal anything finer and is disabled. |
| 1215 | `rc.prof.year.full` | Kwartierwaarden over het hele jaar. Versleep de tijdbalk om in te zoomen; hoe smaller de selectie, hoe fijner de grafiek tekent. | Quarter-hour values across the whole year. Drag the time bar to zoom in; the narrower the selection, the finer the chart draws. |
| 1216 | `rc.prof.split.repeatNote` | Meer dan tien aansluitingen: de kleuren herhalen zich. De legenda houdt ze uit elkaar met de naam en een arcering op de herhaalde vlakjes. | More than ten connections: the colours repeat. The legend keeps them apart by name and by a hatch on the repeated swatches. |
| 1217 | `rc.legend.show` | Tonen in de grafiek | Show in the chart |
| 1218 | `rc.export.tip` | Grafiek exporteren | Export this chart |
| 1219 | `rc.short.consprod` | Cons/Prod | Cons/Prod |
| 1220 | `rc.short.imexp` | Imp/Exp | Imp/Exp |
| 1221 | `rc.short.peakWeekOfftake` | pw afname | pk wk off |
| 1222 | `rc.short.peakWeekFeedin` | pw invoeding | pk wk feed |
| 1223 | `rc.short.peakDayOfftake` | pd afname | pk day off |
| 1224 | `rc.short.peakDayFeedin` | pd invoeding | pk day feed |
