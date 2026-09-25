// THE STRING-EXTRACTION TABLE: every user-visible UI label lives here, one row per label, with
// both languages on it. The `t()`/`tf()` readers and the derived `LabelKey` type live in
// `labels.ts`; this file is plain ESM with JSDoc types so the `tools/i18n` scripts can read it by
// importing it — no TypeScript toolchain, no Svelte runes, no row parsing.
//
// Provenance of the Dutch: rows marked "remake" are VERBATIM from the UI-remake sources
// (`zero_results_UI@main_UI-remake`'s `Variables.xml`, `Level.level.xml` and `Functions.java`). Rows
// marked "lux2" have no remake counterpart and keep this frontend's own existing wording.
//
// Adding a label: add a row here, then read it with `t('<key>')`. Never inline a user-visible string
// in a component — an empty `en` is fine (it falls back to Dutch), a missing row is not.
//
// THE DUTCH COLUMN IS FROZEN for every row marked "remake": it is verbatim source text, and changing
// it would silently break the parity claim. Translations go in the `en` column only.

/**
 * One row of the UI-string table: Dutch (the shipping language) and English.
 * @typedef {{ readonly nl: string, readonly en: string }} LabelRow
 */

/** @satisfies {Record<string, LabelRow>} */
export const LABELS = {
    // --- Results header (remake: gr_resultsUIHeader) ---------------------------------------------------------
    /** remake — Levels TextCode: "Je bekijkt nu naar resultaten van: " + v_selectedObjectText */
    "results.header.viewing": {
        nl: "Je bekijkt nu naar resultaten van: ",
        en: "You are now viewing results for: ",
    },
    /** remake — the header's design-time text for the whole-area default */
    "results.scope.area": {
        nl: "het volledige gebied",
        en: "the whole area",
    },
    /** remake — f_setSelectedObjectText: BAG-ids ("verblijfsobject."/"pand.") are not shown raw */
    "results.scope.genericConnection": {
        nl: "een generieke aansluiting",
        en: "a generic grid connection",
    },
    /** remake — f_setSelectedObjectText: GRIDNODE scope */
    "results.scope.gridNodePrefix": {
        nl: "transformatorstation : ",
        en: "substation : ",
    },
    "results.header.modeGroup": {
        nl: "Resultaten: welke soort",
        en: "Results: which kind",
    },
    "results.header.chartGroup": {
        nl: "Resultaten: welke grafiek",
        en: "Results: which chart",
    },
    "results.header.recomputing": {
        nl: "herrekenen…",
        en: "recomputing…",
    },

    // --- Mode buttons (remake: map_resultsUIModeToName) ------------------------------------------------------
    /** remake */
    "results.mode.energy": {
        nl: "Energie",
        en: "Energy",
    },
    /** remake — NB: "Financieel", not "Kosten" */
    "results.mode.economic": {
        nl: "Financieel",
        en: "Financial",
    },
    /** remake */
    "results.mode.sustainability": {
        nl: "Duurzaamheid",
        en: "Sustainability",
    },

    // --- Chart-slot buttons (remake: map_chartTypeToName) ----------------------------------------------------
    /** remake — OL_ChartTypes.PROFILES */
    "results.chart.profielen": {
        nl: "Profielen",
        en: "Profiles",
    },
    /** remake — OL_ChartTypes.BAR_TOTALS */
    "results.chart.aansluitingen": {
        nl: "Totalen",
        en: "Totals",
    },
    /** remake — OL_ChartTypes.LOAD_DURATION_CURVES. Deliberately deviates from the remake's verbatim Dutch
     *  ("Netbelasting"): shortened to "Net" so the six sub-tab buttons fit one row. */
    "results.chart.netbelasting": {
        nl: "Net",
        en: "Grid",
    },
    /** remake — OL_ChartTypes.SANKEY. Deliberately deviates from the remake's verbatim Dutch
     *  ("Energie stromen"): shortened to "Stromen" for the same reason. */
    "results.chart.sankey": {
        nl: "Stromen",
        en: "Flows",
    },
    /** remake — OL_ChartTypes.BATTERY */
    "results.chart.batteries": {
        nl: "Opslag",
        en: "Storage",
    },
    /** remake — OL_ChartTypes.GTO */
    "results.chart.gto": {
        nl: "GTO",
        en: "GTO",
    },
    /** remake — OL_ChartTypes.ENERGY_COSTS */
    "results.chart.energyCosts": {
        nl: "Energie kosten",
        en: "Energy costs",
    },
    /** remake — OL_ChartTypes.CONNECTION_COSTS */
    "results.chart.connectionCosts": {
        nl: "Aansluiting",
        en: "Connection",
    },
    /** remake — OL_ChartTypes.CAPEX_AND_OPEX */
    "results.chart.capexOpex": {
        nl: "CAPEX",
        en: "CAPEX",
    },
    /** remake — OL_ChartTypes.TOTAL_COSTS */
    "results.chart.totalCosts": {
        nl: "Totaal",
        en: "Total",
    },
    /** remake — OL_ChartTypes.CO2 */
    "results.chart.co2": {
        nl: "CO2 Uitstoot",
        en: "CO2 emissions",
    },
    /** lux2 — ChartBalans has no OL_ChartTypes entry in the remake (folded into BAR_TOTALS there) */
    "results.chart.balans": {
        nl: "Balans",
        en: "Balance",
    },
    /** lux2 — the asset-flow breakdown this frontend added on top of ChartProfielen */
    "results.chart.apparaten": {
        nl: "Apparaten",
        en: "Devices",
    },
    /** lux2 — ChartGelijktijdigheid has no OL_ChartTypes entry */
    "results.chart.gelijktijdigheid": {
        nl: "Gelijktijdigheid",
        en: "Coincidence",
    },
    /** lux2 — KPISUMMARY is in no remake mode list; the tiles live in the always-on strip */
    "results.chart.kpiSummary": {
        nl: "Kengetallen",
        en: "Key figures",
    },

    // --- KPI strip (remake: the redesigned KPISummary tiles; wording kept from lux2) -------------------------
    "results.kpi.production": {
        nl: "Productie",
        en: "Production",
    },
    "results.kpi.consumption": {
        nl: "Verbruik",
        en: "Consumption",
    },
    "results.kpi.import": {
        nl: "Import",
        en: "Import",
    },
    "results.kpi.export": {
        nl: "Export",
        en: "Export",
    },
    "results.kpi.selfConsumption": {
        nl: "Zelfconsumptie",
        en: "Self-consumption",
    },
    "results.kpi.selfSufficiency": {
        nl: "Zelfvoorziening",
        en: "Self-sufficiency",
    },
    /** G3-U0: this tile is all-carrier (ChartKPISummary f_setKPIs r.42) while Productie/Verbruik above it are
     *  electricity-only — the scope difference is stated on the tile until the Verbruik dossier's A-D choice lands. */
    "results.kpi.selfSufficiencyContext": {
        nl: "over alle energiedragers",
        en: "across all energy carriers",
    },
    "results.kpi.balanceClosure": {
        nl: "Balanssluiting",
        en: "Balance closure",
    },
    "results.kpi.balanceClosureContext": {
        nl: "import + productie − (export + verbruik + Δopslag)",
        en: "import + production − (export + consumption + Δstorage)",
    },

    // --- Slider pages (remake: gr_pageIndicator / f_updatePageIndicator) -------------------------------------
    /** remake — f_updatePageIndicator: t_pageIndicator.setText("Pagina " + (i+1) + "/" + n) */
    "controls.page.prefix": {
        nl: "Pagina ",
        en: "Page ",
    },
    "controls.page.previous": {
        nl: "Vorige pagina",
        en: "Previous page",
    },
    "controls.page.next": {
        nl: "Volgende pagina",
        en: "Next page",
    },

    // --- Empty / blocked states ------------------------------------------------------------------------------
    "results.chart.sourcePrefix": {
        nl: "Bron: ",
        en: "Source: ",
    },
    "results.chart.noEngineData": {
        nl: "nog geen engine-data",
        en: "no engine data yet",
    },

    // --- Map overlays (remake: gr_mapOverlayButtons / map_mapOverlayTypeToName, OL_MapOverlayTypes) -----------
    // The eight button texts are verbatim from `Variables.xml`; the source embeds a literal "\n" in three of
    // them ("Elektr. \n consumptie", "Parkeer-\ntype", "Energie\nlabel") purely because AnyLogic text shapes do
    // not wrap — CSS does, so the break is dropped and the words are kept.
    "map.overlay.group": {
        nl: "Kaartlagen",
        en: "Map layers",
    },
    "map.layers.buildings": {
        nl: "Gebouwlagen",
        en: "Building layers",
    },
    /** remake — OL_MapOverlayTypes.DEFAULT */
    "map.overlay.default": {
        nl: "Standaard",
        en: "Default",
    },
    /** remake — OL_MapOverlayTypes.ELECTRICITY_CONSUMPTION ("Elektr. \n consumptie") */
    "map.overlay.electricityConsumption": {
        nl: "Elektr. consumptie",
        en: "Electr. consumption",
    },
    "map.overlay.electricityConsumption.note": {
        nl: "Jaarverbruik per pand uit de doorrekening (som van zijn aansluitingen).",
        en: "Annual consumption per building from the model run (the sum of its grid connections).",
    },
    /** remake — OL_MapOverlayTypes.PV_PRODUCTION */
    "map.overlay.pvProduction": {
        nl: "PV opwek",
        en: "PV generation",
    },
    "map.overlay.pvProduction.note": {
        nl: "Jaaropwek per pand. De API serveert geen opgesteld vermogen (kWp), dus de kWp-drempel van het origineel is omgerekend met 0,9 MWh per kWp per jaar.",
        en: "Annual generation per building. The API does not serve installed capacity (kWp), so the original kWp threshold is converted using 0.9 MWh per kWp per year.",
    },
    /** remake — OL_MapOverlayTypes.GRID_NEIGHBOURS */
    "map.overlay.gridNeighbours": {
        nl: "Netburen",
        en: "Grid neighbours",
    },
    "map.overlay.gridNeighbours.note": {
        nl: "Eén kleur + één nummer per MS-ring (netknoop van type SUBMV): het pand, zijn trafo en alles wat verder aan die ring hangt krijgen dezelfde kleur. Panden en transformatoren die onder geen enkele ring vallen zijn onbekend.",
        en: "One colour + one number per MV ring (a grid node of type SUBMV): the building, its transformer and everything else on that ring share one colour. Buildings and transformers that sit under no ring are unknown.",
    },
    /** remake — OL_MapOverlayTypes.CONGESTION */
    "map.overlay.congestion": {
        nl: "Congestie",
        en: "Congestion",
    },
    "map.overlay.congestion.note": {
        nl: "Belastingsgraad van de trafo achter het pand: piek gedeeld door capaciteit.",
        en: "Load factor of the transformer behind the building: peak divided by capacity.",
    },
    /** remake — OL_MapOverlayTypes.ENERGY_LABEL ("Energie\nlabel") */
    "map.overlay.energyLabel": {
        nl: "Energielabel",
        en: "Energy label",
    },
    "map.overlay.energyLabel.note": {
        nl: "De engine kent het label (p_energyLabel A–G), maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt.",
        en: "The engine knows the label (p_energyLabel A–G), but /results does not serve it. Disabled until the backend sends it along.",
    },
    /** remake — OL_MapOverlayTypes.PARKING_TYPE ("Parkeer-\ntype") */
    "map.overlay.parkingType": {
        nl: "Parkeertype",
        en: "Parking type",
    },
    "map.overlay.parkingType.note": {
        nl: "De loader kent eigen oprit per woning, maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt.",
        en: "The loader knows whether a home has its own driveway, but /results does not serve it. Disabled until the backend sends it along.",
    },
    /** remake — OL_MapOverlayTypes.CUSTOM; the placeholder text is verbatim, projects must override it */
    "map.overlay.custom": {
        nl: "OVERSCHRIJF DIT VELD",
        en: "OVERWRITE THIS FIELD",
    },
    "map.overlay.custom.note": {
        nl: "Lege haak voor projectspecifieke kleuring; dit project vult hem niet in.",
        en: "An empty hook for project-specific colouring; this project does not fill it in.",
    },
    /** remake — f_setMapOverlay error string for ELECTRICITY_CONSUMPTION / CONGESTION without a year run */
    "map.overlay.needsYearRun": {
        nl: "Dit overzicht wordt pas beschikbaar na het uitvoeren van een jaarsimulatie. In plaats daarvan is de standaard kaart geselecteerd.",
        en: "This overview only becomes available after running a year simulation. The default map has been selected instead.",
    },
    "map.overlay.unknown": {
        nl: "onbekend / geen waarde",
        en: "unknown / no value",
    },
    "map.overlay.loopPrefix": {
        nl: "Lus ",
        en: "Loop ",
    },
    "map.overlay.rankHint": {
        nl: "Nummer op het pand = klasse uit deze legenda (niet alleen kleur).",
        en: "The number on the building = the class from this legend (not colour alone).",
    },
    /** remake — rb_mapOverlayLegend_congestion header + its three options, verbatim */
    "map.overlay.congestion.direction": {
        nl: "Type belasting:",
        en: "Load type:",
    },
    "map.overlay.congestion.afname": {
        nl: "Afname",
        en: "Offtake",
    },
    "map.overlay.congestion.teruglevering": {
        nl: "Teruglevering",
        en: "Feed-in",
    },
    "map.overlay.congestion.beide": {
        nl: "Beide",
        en: "Both",
    },

    // --- Multi-GC building click (remake: f_selectBuilding / gr_multipleBuildingInfo, spec §8) ----------------
    /** remake — f_selectBuilding, >1 GC: "Pand met " + N + " adressen: " + b.p_id */
    "map.building.multiTitle": {
        nl: "Pand met {n} adressen: {id}",
        en: "Building with {n} addresses: {id}",
    },
    "map.building.pickerHint": {
        nl: "Kies een adres, of bekijk het pandtotaal.",
        en: "Pick an address, or view the building total.",
    },
    /** remake — index 0 is the building total: a temporary coop over ALL contained connections */
    "map.building.accumulated": {
        nl: "Alle adressen samen",
        en: "All addresses together",
    },
    /** remake — verbatim status text of index 0 (source spelling "addressen" kept) */
    "map.building.accumulatedStatus": {
        nl: "Je kijkt naar de som van alle {n} addressen in dit pand",
        en: "You are looking at the sum of all {n} addresses in this building",
    },
    /** remake — button_nextBuilding */
    "map.building.next": {
        nl: "Volgend adres",
        en: "Next address",
    },
    /** remake — button_previousBuilding */
    "map.building.previous": {
        nl: "Vorig adres",
        en: "Previous address",
    },
    /** remake — f_switchSelectedGCInBuilding status text, "has address" branch */
    "map.building.viewingConnection": {
        nl: "Je kijkt naar: de aansluiting van {address}",
        en: "You are looking at: the grid connection of {address}",
    },
    /** remake — f_switchSelectedGCInBuilding status text, fallback branch */
    "map.building.viewingNth": {
        nl: "Je kijkt naar het {k}e adres in het geselecteerde pand",
        en: "You are looking at address no. {k} in the selected building",
    },
    /** remake — f_selectBuilding address fallback */
    "map.building.unknownAddress": {
        nl: "Onbekend adres",
        en: "Unknown address",
    },
    "map.building.notInEngine": {
        nl: "geen engine-aansluiting",
        en: "no engine connection",
    },
    "map.building.close": {
        nl: "Sluiten",
        en: "Close",
    },
    "map.selection.clear": {
        nl: "Selectie wissen",
        en: "Clear selection",
    },

    // --- Building-total (coop) scope in the results panel -----------------------------------------------------
    /** the header sentence's object for a whole building, mirroring results.scope.gridNodePrefix */
    "results.scope.buildingPrefix": {
        nl: "pand : ",
        en: "building : ",
    },
    "scope.coop.members": {
        nl: "{n} aansluitingen samengeteld door de engine",
        en: "{n} grid connections aggregated by the engine",
    },

    // --- GC filter / group select (remake: gr_filterInterface, spec §6; OL_FilterOptionsGC) -------------------
    // The ten option names are VERBATIM from `Zero_Interface/Variables.xml` → `map_filterOptionUINames`;
    // the panel/button texts come from `Levels/Level.level.xml` and the `f_*` bodies that write them.
    /** remake — gr_filterInterface header */
    "filter.panel.title": {
        nl: "MAAK EEN SELECTIE VAN GEBOUWEN",
        en: "SELECT A SET OF BUILDINGS",
    },
    /** remake — sub-header above cb_filterOptions */
    "filter.panel.optionsHeader": {
        nl: "Filteropties",
        en: "Filter options",
    },
    /** remake — the header above t_activeFilters (the old build's TextCode read "Actieve filters:") */
    "filter.panel.activeHeader": {
        nl: "Active filters",
        en: "Active filters",
    },
    /** old build — txt_activeFilters TextCode, empty branch (kept: the remake header is static, this line is not) */
    "filter.panel.noneActive": {
        nl: "Geen Actieve Filters.",
        en: "No active filters.",
    },
    /** remake — cb_filterOptions placeholder at index 0; the combo snaps back to it after every pick */
    "filter.panel.placeholder": {
        nl: "-",
        en: "-",
    },
    "filter.panel.open": {
        nl: "Filters",
        en: "Filters",
    },
    "filter.panel.close": {
        nl: "Filterpaneel sluiten",
        en: "Close filter panel",
    },
    "filter.panel.matchCount": {
        nl: "{n} aansluitingen in de selectie",
        en: "{n} grid connections in the selection",
    },
    "filter.panel.census": {
        nl: "{n} aansluitingen",
        en: "{n} grid connections",
    },
    "filter.panel.blockedHeader": {
        nl: "Nog niet beschikbaar",
        en: "Not available yet",
    },
    "filter.panel.extraHeader": {
        nl: "Op gemeten waarden (lux2)",
        en: "By measured values (lux2)",
    },
    /** remake — button_clearFilters caption (sibling text7) */
    "filter.button.clearAll": {
        nl: "Verwijder alle filters",
        en: "Remove all filters",
    },
    /** remake — button_manualFilterSelection design-time label */
    "filter.button.manual": {
        nl: "Handmatige selectie",
        en: "Manual selection",
    },
    /** remake — button_manualFilterSelection runtime LabelCode while manual mode is on */
    "filter.button.manualDone": {
        nl: "Selectie voltooien",
        en: "Finish selection",
    },
    /** remake — button_removeManualSelection */
    "filter.button.clearManual": {
        nl: "Wis handmatige selectie",
        en: "Clear manual selection",
    },
    "filter.button.cancelLoop": {
        nl: "Annuleer lusselectie",
        en: "Cancel loop selection",
    },
    "filter.overlay.blockExplanation": {
        nl: "In filtermodus kun je geen scenario instelling aanpassen",
        en: "In filter mode you cannot change a scenario setting",
    },
    "filter.prompt.loop": {
        nl: "Selecteer een lus",
        en: "Select a loop",
    },
    /** remake — f_applyFilter forced-click prompt, SELECTED_NEIGHBORHOOD with no neighbourhood picked */
    "filter.prompt.neighbourhood": {
        nl: "Selecteer een buurt",
        en: "Select a neighbourhood",
    },
    /** remake — button_manualFilterSelection turns the forced-click message on with this text */
    "filter.prompt.manual": {
        nl: "(De)Selecteer gebouwen",
        en: "(De)select buildings",
    },
    /** remake — f_applyFilter error screen when a non-interactive filter returns zero */
    "filter.error.noResults": {
        nl: "Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd.",
        en: "The selected filter returns no results. The filter has been deactivated.",
    },
    /** remake — t_selectedGridLoop TextCode, three branches, verbatim */
    "filter.status.loopOne": {
        nl: "Geselecteerde lus: {id}",
        en: "Selected loop: {id}",
    },
    "filter.status.loopMany": {
        nl: "Meerdere lussen geselecteerd.",
        en: "Several loops selected.",
    },
    "filter.status.loopNone": {
        nl: "Geen lus geselecteerd.",
        en: "No loop selected.",
    },
    "filter.status.loopLocked": {
        nl: "De overige filteropties zijn uitgeschakeld tot je een netlus kiest.",
        en: "The other filter options stay disabled until you pick a grid loop.",
    },
    "filter.status.nbhOne": {
        nl: "Geselecteerde buurt: {id}",
        en: "Selected neighbourhood: {id}",
    },
    "filter.status.nbhMany": {
        nl: "Meerdere buurten geselecteerd.",
        en: "Several neighbourhoods selected.",
    },
    "filter.status.nbhNone": {
        nl: "Geen buurt geselecteerd.",
        en: "No neighbourhood selected.",
    },
    "filter.status.manualCount": {
        nl: "{sel} handmatig toegevoegd · {des} afgevinkt",
        en: "{sel} added by hand · {des} unticked",
    },

    // --- Filter option names (remake: map_filterOptionUINames, verbatim) --------------------------------------
    /** remake — OL_FilterOptionsGC.HOUSES */
    "filter.option.houses": {
        nl: "Woonhuizen",
        en: "Houses",
    },
    "filter.option.houses.note": {
        nl: "Het GC-type uit de engine (GCHouse) — sinds G3-U6 staat het in /results, dus dit is de test van het origineel zelf, geen benadering.",
        en: "The GC type from the engine (GCHouse) — since G3-U6 it is in /results, so this is the test of the original itself, not an approximation.",
    },
    /** remake — OL_FilterOptionsGC.COMPANIES */
    "filter.option.companies": {
        nl: "Bedrijfspanden",
        en: "Business premises",
    },
    "filter.option.companies.note": {
        nl: "Het GC-type uit de engine (GCUtility), rechtstreeks uit /results.",
        en: "The GC type from the engine (GCUtility), straight from /results.",
    },
    /** remake — OL_FilterOptionsGC.DETAILED */
    "filter.option.detailed": {
        nl: "Met bekende data",
        en: "With known data",
    },
    "filter.option.detailed.note": {
        nl: "De engine kent p_owner.p_detailedCompany, maar /results serveert geen eigenaar. Uitgeschakeld tot de backend het meestuurt.",
        en: "The engine knows p_owner.p_detailedCompany, but /results serves no owner. Disabled until the backend sends it along.",
    },
    /** remake — OL_FilterOptionsGC.NONDETAILED */
    "filter.option.nonDetailed": {
        nl: "Met geschatte data",
        en: "With estimated data",
    },
    "filter.option.nonDetailed.note": {
        nl: 'De keerzijde van "Met bekende data" — zelfde ontbrekende veld, zelfde blokkade.',
        en: 'The flip side of "With known data" — same missing field, same blocker.',
    },
    /** remake — OL_FilterOptionsGC.HAS_PV */
    "filter.option.hasPv": {
        nl: "Met zonnepanelen",
        en: "With solar panels",
    },
    "filter.option.hasPv.note": {
        nl: "AFGELEID: de engine test op een actieve PV-assetstroom; hier op jaaropwek > 0. De tweede helft van de test — de slider-zonneparken buiten de selectie houden — is wél exact: isSliderGC en het ontbreken van een GIS-object komen sinds G3-U6/U5 uit de engine.",
        en: "DERIVED: the engine tests for an active PV asset flow; here it tests annual generation > 0. The second half of the test — keeping the slider solar farms out of the selection — IS exact: isSliderGC and the absence of a GIS object have come from the engine since G3-U6/U5.",
    },
    /** remake — OL_FilterOptionsGC.HAS_TRANSPORT */
    "filter.option.hasTransport": {
        nl: "Met voertuigen",
        en: "With vehicles",
    },
    "filter.option.hasTransport.note": {
        nl: "De engine kent c_vehicleAssets per aansluiting, maar /results serveert geen assetlijst. Per aansluiting op te vragen via /scope — 225 losse calls, dus niet als bulkfilter.",
        en: "The engine knows c_vehicleAssets per grid connection, but /results serves no asset list. It can be requested per connection via /scope — 225 separate calls, so not as a bulk filter.",
    },
    /** remake — OL_FilterOptionsGC.HAS_EV */
    "filter.option.hasEv": {
        nl: "Met EV",
        en: "With EV",
    },
    "filter.option.hasEv.note": {
        nl: "Idem via c_electricVehicles. In het origineel bovendien onvolledig (ghost-EVs vallen erbuiten) — een bekende beperking, geen bug van deze port.",
        en: "The same via c_electricVehicles. In the original it is incomplete as well (ghost EVs fall outside it) — a known limitation, not a bug of this port.",
    },
    /** remake — OL_FilterOptionsGC.GRIDTOPOLOGY_SELECTEDLOOP */
    "filter.option.gridLoop": {
        nl: "In de aangewezen 'lus'",
        en: "In the designated 'loop'",
    },
    "filter.option.gridLoop.note": {
        nl: "Klik een pand op de kaart: de ouderketen tot het MS-station bepaalt de lus, en alle aansluitingen op die lus komen in de selectie.",
        en: "Click a building on the map: the parent chain up to the MV substation determines the loop, and every grid connection on that loop enters the selection.",
    },
    /** remake — OL_FilterOptionsGC.SELECTED_NEIGHBORHOOD */
    "filter.option.neighbourhood": {
        nl: "In de aangewezen 'buurt'",
        en: "In the designated 'neighbourhood'",
    },
    "filter.option.neighbourhood.note": {
        nl: "Vergt de REGION-GIS-objecten (buurten) van het model; /geo v2 serveert knopen, aansluitingen en gebouwen — geen regio's. Uitgeschakeld tot de backend ze meestuurt.",
        en: "Requires the REGION GIS objects (neighbourhoods) of the model; /geo v2 serves nodes, grid connections and buildings — no regions. Disabled until the backend sends them along.",
    },
    /** remake — OL_FilterOptionsGC.MANUAL_SELECTION */
    "filter.option.manual": {
        nl: "Handmatige selectie",
        en: "Manual selection",
    },
    "filter.option.manual.note": {
        nl: "Klik panden aan en uit op de kaart; werkt aftrekkend bovenop de andere filters.",
        en: "Click buildings on and off on the map; it works subtractively on top of the other filters.",
    },
    /** lux2 — no remake counterpart; expanded per GC-class the dataset contains (G3-U6 `/results.type`) */
    "filter.option.gcType": {
        nl: "Type aansluiting",
        en: "Connection type",
    },
    "filter.option.gcType.note": {
        nl: "lux2-eigen: de engine meldt per aansluiting zijn klasse. De remake-enum kent alleen woonhuis en bedrijfspand; deze regel opent de overige klassen die dit gebied echt bevat.",
        en: "lux2-own: the engine reports the class of every grid connection. The remake enum knows only house and business premises; this row opens up the other classes this area really contains.",
    },
    /** lux2 — no remake counterpart; driven by the scalars /results does serve per connection */
    "filter.option.consumptionAbove": {
        nl: "Verbruik boven…",
        en: "Consumption above…",
    },
    "filter.option.consumptionAbove.note": {
        nl: "lux2-eigen: jaarverbruik van de aansluiting boven de ingestelde drempel.",
        en: "lux2-own: annual consumption of the grid connection above the set threshold.",
    },
    "filter.option.peakAbove": {
        nl: "Piek afname boven…",
        en: "Peak offtake above…",
    },
    "filter.option.peakAbove.note": {
        nl: "lux2-eigen: piekafname van de aansluiting boven de ingestelde drempel.",
        en: "lux2-own: peak offtake of the grid connection above the set threshold.",
    },
    "filter.option.netExporter": {
        nl: "Netto teruglevering",
        en: "Net feed-in",
    },
    "filter.option.netExporter.note": {
        nl: "lux2-eigen: aansluitingen die over het jaar meer teruggeven dan afnemen.",
        en: "lux2-own: grid connections that feed back more over the year than they take off.",
    },

    // --- Grouped results (the ad-hoc coop f_applyFilter builds over a selection of >1 connections) ------------
    "results.scope.selectionPrefix": {
        nl: "selectie : ",
        en: "selection : ",
    },
    "filter.selection.header": {
        nl: "Selectie",
        en: "Selection",
    },
    "filter.selection.empty": {
        nl: "Nog geen aansluitingen geselecteerd.",
        en: "No grid connections selected yet.",
    },
    "filter.selection.more": {
        nl: "+{n} meer",
        en: "+{n} more",
    },
    "filter.selection.single": {
        nl: "Eén aansluiting — de groepsresultaten vragen er minstens twee.",
        en: "One grid connection — the group results need at least two.",
    },
    // --- G4-④ Bedrijfsscherm (remake: UI_company) -----------------------------------------------------------
    // The control LABELS are NOT here: they come from the server's /company catalogue, verbatim from the
    // AnyLogic Level XML (txt_GCCapacity "Contr. capaciteit (af.)" etc.). Only this screen's own chrome is.
    /** remake — the screen's title; "Bedrijf" is the UI_company subject */
    "company.title": {
        nl: "Bedrijfsaansluiting",
        en: "Business connection",
    },
    /** remake — text9 above cb_selectGC, verbatim */
    "company.selectConnection": {
        nl: "Geselecteerde Aansluiting:",
        en: "Selected connection:",
    },
    /** remake — button_returnToMainUI LabelText, verbatim */
    "company.back": {
        nl: "Terug naar hoofdscherm",
        en: "Back to main screen",
    },
    /** lux2 — the screen is only offered for company (GCUtility) connections */
    "company.notACompany": {
        nl: "Dit is geen bedrijfsaansluiting — het bedrijfsscherm geldt alleen voor bedrijven.",
        en: "This is not a business connection — the business screen applies to companies only.",
    },
    /** lux2 — the honest coverage sentence, shown on the screen itself and not only in the PR */
    /** lux2 — heading above the disabled controls */
    /** lux2 — the audit toggle that reveals the source function behind every control */
    /** lux2 — recompute is running after a company edit */
    /** remake — t_simulateYearToCalculateCostsSmall, verbatim */
    "company.simulateYear": {
        nl: "Simuleer jaar voor KPI's",
        en: "Simulate a year for KPIs",
    },
    /** lux2 — the connection's own numbers, after the engine recomputed */
    "company.resultsHeading": {
        nl: "Resultaten van deze aansluiting",
        en: "Results for this grid connection",
    },
    /** remake — text1/2/3 of gr_TableConnectionCapacity, verbatim */
    "company.capacity.physical": {
        nl: "Fysieke capaciteit",
        en: "Physical capacity",
    },
    "company.capacity.delivery": {
        nl: "Contract capaciteit afname",
        en: "Contracted capacity offtake",
    },
    "company.capacity.feedin": {
        nl: "Contract capaciteit teruglevering",
        en: "Contracted capacity feed-in",
    },
    /** lux2 — the connection is paused in this scenario */
    /** lux2 — the server refused the batch (e.g. a contract above the physical capacity) */
    "company.rejected": {
        nl: "De engine heeft deze waarde geweigerd",
        en: "The engine refused this value",
    },

    // --- Grouped results with a hub origin (the same 'coop' scope, a different heading) -----------------------

    // --- G4-⑤ Energy-hub configurator (remake: tabEHub gr_hubSliders + gr_nfatoSettings, UI_EnergyHub) --------
    // Rows marked "remake" are VERBATIM from `_alp/Agents/tabEHub/Levels/Level.level.xml` and
    // `Agents/UI_EnergyHub/…`.
    // NOTE: this screen's error strings are ENGLISH IN THE SOURCE — they are the texts of
    // `f_checkCapacitySharingContract`'s IllegalStateException and of `f_setErrorScreen`. They are shown exactly
    // as the engine speaks them, under a Dutch line that explains what happened. Both live in this table.
    /** remake — txt_EHub, verbatim uppercase */
    "ehub.panel.title": {
        nl: "ENERGY HUB",
        en: "ENERGY HUB",
    },
    "ehub.panel.open": {
        nl: "Energiehub",
        en: "Energy hub",
    },
    "ehub.panel.close": {
        nl: "Energiehub-paneel sluiten",
        en: "Close energy-hub panel",
    },
    /** remake — button_startEHub, main text + subtitle */
    "ehub.start.title": {
        nl: "Start een energiehub",
        en: "Start an energy hub",
    },
    "ehub.start.subtitle": {
        nl: "Groepeer bedrijven, verken GTO's en collectieve assets",
        en: "Group companies, explore GTOs and collective assets",
    },
    /** remake — gr_scenarioLoadingButton, main text + subtitle */
    "ehub.loadScenario.title": {
        nl: "Scenario laden",
        en: "Load scenario",
    },
    "ehub.loadScenario.subtitle": {
        nl: "Laad een opgeslagen scenario in",
        en: "Load a saved scenario",
    },
    /** remake — the source shows exactly this message when there are no saves; here that is the permanent reason */
    "ehub.loadScenario.note": {
        nl: "Er zijn nog geen scenario's opgeslagen. Opslaan en laden loopt in het origineel via AnyLogic-gebruikersbestanden (f_saveScenario / f_initializeUserSavedScenarios); die laag is niet geport, dus de knop kan niets laden.",
        en: "No scenarios have been saved yet. In the original, saving and loading runs through AnyLogic user files (f_saveScenario / f_initializeUserSavedScenarios); that layer has not been ported, so the button has nothing to load.",
    },
    /** remake — txt_capacitySharing + im_capacitySharing */
    "ehub.capacitySharing.header": {
        nl: "Capaciteitsdeling",
        en: "Capacity sharing",
    },
    /** remake — txt_shareCapacity in gr_ATObutton */
    "ehub.capacitySharing.subtitle": {
        nl: "Deel netcapaciteit tussen bedrijven",
        en: "Share grid capacity between companies",
    },
    /** remake — gr_energieHubButton */
    "ehub.addNfato": {
        nl: "Voeg non-firm ATO toe",
        en: "Add non-firm ATO",
    },
    /** remake — gr_removeCapacitySharingContracts */
    "ehub.removeAll": {
        nl: "Verwijder alles",
        en: "Remove everything",
    },

    // Selection mode (EHUBSELECTION) and the hub dashboard (EHUB)
    /** remake — f_setForcedClickScreenTitleText when starting a hub configuration */
    "ehub.title.selection": {
        nl: "ENERGIEHUB SAMENSTELLEN",
        en: "BUILD AN ENERGY HUB",
    },
    "ehub.selection.prompt": {
        nl: "Klik de gebouwen aan die in de energiehub komen.",
        en: "Click the buildings that will join the energy hub.",
    },
    "ehub.selection.manualHint": {
        nl: "Zet “Handmatige selectie” aan om gebouwen op de kaart aan te klikken.",
        en: "Switch on “Manual selection” to pick buildings on the map.",
    },
    "ehub.selection.count": {
        nl: "{n} aansluitingen in de hub",
        en: "{n} grid connections in the hub",
    },
    "ehub.selection.finalize": {
        nl: "Energiehub voltooien",
        en: "Finish the energy hub",
    },
    /** remake — f_cancelEnergyHubConfiguration */
    "ehub.selection.cancel": {
        nl: "Annuleer configuratie",
        en: "Cancel configuration",
    },
    "ehub.selection.needTwo": {
        nl: "Een energiehub vraagt minstens twee aansluitingen.",
        en: "An energy hub needs at least two grid connections.",
    },
    "ehub.selection.needCompany": {
        nl: "Een energiehub vraagt minstens één bedrijf.",
        en: "An energy hub needs at least one company.",
    },
    /** remake — txt_energyHubTitle (spatie toegevoegd t.o.v. de oude 'EnergyHub Configurator') */
    "ehub.dashboard.title": {
        nl: "Energy Hub Configurator",
        en: "Energy Hub Configurator",
    },
    "ehub.dashboard.members": {
        nl: "Deelnemers",
        en: "Participants",
    },
    /** remake — t_energyHubMemberOthers, "+ N anderen" */
    "ehub.dashboard.others": {
        nl: "+ {n} anderen",
        en: "+ {n} others",
    },
    /** remake — gr_button_reconfigureEhub */
    "ehub.dashboard.reconfigure": {
        nl: "Herconfigureer de energiehub",
        en: "Reconfigure the energy hub",
    },
    /** remake — gr_buttonExit */
    "ehub.dashboard.exit": {
        nl: "Terug naar Hoofdscherm",
        en: "Back to Main Screen",
    },
    "ehub.dashboard.collective": {
        nl: "De resultaten rechts zijn de COLLECTIEVE waarden van de engine over deze deelnemers, niet de som van de losse pieken.",
        en: "The results on the right are the COLLECTIVE values of the engine over these participants, not the sum of the individual peaks.",
    },
    /** remake — gr_saveAndLoadScenarios (save/load panel) */
    "ehub.dashboard.saveLoad": {
        nl: "Bewaar een scenario",
        en: "Save a scenario",
    },
    "ehub.dashboard.saveLoad.note": {
        nl: "Scenario’s opslaan en laden hangt aan AnyLogic-gebruikersbestanden; niet geport, dus uitgeschakeld.",
        en: "Saving and loading scenarios hangs off AnyLogic user files; not ported, so disabled.",
    },

    // gr_nfatoSettings — the capacity-sharing modal
    "ehub.nfato.title": {
        nl: "Capaciteitsdeling instellen",
        en: "Set up capacity sharing",
    },
    /** remake — t_capacitySharingRecievingGC, opening text */
    "ehub.nfato.pickReceiving": {
        nl: "Klik het bedrijf dat capaciteit gaat ontvangen",
        en: "Click the company that will receive capacity",
    },
    /** remake — the same sentence as f_resetCapacitySharingSettings writes it back (an inconsistency in the source) */
    "ehub.nfato.pickReceivingReset": {
        nl: "Klik op een gebouw dat capaciteit gaat ontvangen",
        en: "Click a building that will receive capacity",
    },
    /** remake — t_capacitySharingSendingGC, prompt na de eerste keuze */
    "ehub.nfato.pickSending": {
        nl: "Klik op een gebouw dat zijn capaciteit gaat afstaan",
        en: "Click a building that will give up its capacity",
    },
    /** remake — t_capacitySharingRecievingGC na de keuze: "… zal ontvangen" */
    "ehub.nfato.receivingChosen": {
        nl: "{id} zal ontvangen",
        en: "{id} will receive",
    },
    /** remake — t_capacitySharingSendingGC na de keuze: "… zal leveren" */
    "ehub.nfato.sendingChosen": {
        nl: "{id} zal leveren",
        en: "{id} will supply",
    },
    "ehub.nfato.receivingLabel": {
        nl: "Ontvangende aansluiting",
        en: "Receiving grid connection",
    },
    "ehub.nfato.sendingLabel": {
        nl: "Leverende aansluiting",
        en: "Supplying grid connection",
    },
    "ehub.nfato.pickOnMap": {
        nl: "Klik op de kaart, of kies hieronder",
        en: "Click on the map, or pick below",
    },
    "ehub.nfato.dropdownPlaceholder": {
        nl: "— kies een aansluiting —",
        en: "— pick a grid connection —",
    },
    /** remake — cb_capacitySharingWeekendDistinction LabelText (capital letter is new in the remake) */
    "ehub.nfato.weekendDistinction": {
        nl: "Verschil week & weekend",
        en: "Distinguish week & weekend",
    },
    /** remake — rb_capacitySharingDeliveryOrFeedin, header + the three option labels */
    "ehub.nfato.direction": {
        nl: "Richting",
        en: "Direction",
    },
    "ehub.nfato.direction.afname": {
        nl: "Afname",
        en: "Offtake",
    },
    "ehub.nfato.direction.teruglevering": {
        nl: "Teruglevering",
        en: "Feed-in",
    },
    "ehub.nfato.direction.beide": {
        nl: "Beide",
        en: "Both",
    },
    /** remake — sl_capacitySharingWeek(end)StartTime */
    "ehub.nfato.startTime": {
        nl: "Start tijd (uur)",
        en: "Start time (hour)",
    },
    /** remake — sl_capacitySharingWeek(end)EndTime */
    "ehub.nfato.endTime": {
        nl: "Eind tijd (uur)",
        en: "End time (hour)",
    },
    /** remake — sl_capacitySharingWeek(end)Capacity */
    "ehub.nfato.capacity": {
        nl: "Capaciteit (kW)",
        en: "Capacity (kW)",
    },
    /** remake — txt_capacitySharingWeek / txt_capacitySharingWeekend, the column headers */
    "ehub.nfato.columnWeek": {
        nl: "Week",
        en: "Week",
    },
    "ehub.nfato.columnWeekend": {
        nl: "Weekend",
        en: "Weekend",
    },
    /** remake — button_confirmCapacitySharingContract */
    "ehub.nfato.confirm": {
        nl: "Voltooi capaciteitsdeling contract",
        en: "Complete capacity-sharing contract",
    },
    /** remake — button_cancelCapacitySharging (the 'Sharging' typo is in the id, not the text) */
    "ehub.nfato.cancel": {
        nl: "Annuleer",
        en: "Cancel",
    },
    "ehub.nfato.window": {
        nl: "Van {start}:00 tot {end}:00 · {cap} kW",
        en: "From {start}:00 to {end}:00 · {cap} kW",
    },
    "ehub.nfato.nightWrap": {
        nl: "Starttijd na eindtijd betekent 's nachts delen — dat is precies wat de engine doet.",
        en: "A start time after the end time means sharing overnight — which is exactly what the engine does.",
    },

    // Contracts and the resulting flows
    "ehub.contracts.header": {
        nl: "Contractuele capaciteitsdeling",
        en: "Contractual capacity sharing",
    },
    "ehub.contracts.none": {
        nl: "Nog geen capaciteitsdeling.",
        en: "No capacity sharing yet.",
    },
    "ehub.contracts.row": {
        nl: "{sending} → {receiving}",
        en: "{sending} → {receiving}",
    },
    "ehub.contracts.mode": {
        nl: "Richting: {mode}",
        en: "Direction: {mode}",
    },
    "ehub.flows.header": {
        nl: "Gemeten capaciteit na het contract",
        en: "Measured capacity after the contract",
    },
    "ehub.flows.receiving": {
        nl: "Ontvangt",
        en: "Receives",
    },
    "ehub.flows.sending": {
        nl: "Levert",
        en: "Supplies",
    },
    "ehub.flows.own": {
        nl: "Eigen aansluitcapaciteit",
        en: "Own connection capacity",
    },
    "ehub.flows.now": {
        nl: "Nu contractueel",
        en: "Contracted now",
    },
    "ehub.flows.shared": {
        nl: "Waarvan gedeeld (dit uur)",
        en: "Of which shared (this hour)",
    },
    "ehub.flows.profile": {
        nl: "Gedeeld per uur (week)",
        en: "Shared per hour (week)",
    },
    "ehub.flows.peak": {
        nl: "Piek gedeeld",
        en: "Peak shared",
    },
    "ehub.flows.note": {
        nl: "De engine telt de gedeelde capaciteit bij getContractedDeliveryCapacity_kW op; het verschil hieronder is precies wat het contract verplaatst.",
        en: "The engine adds the shared capacity to getContractedDeliveryCapacity_kW; the difference below is exactly what the contract moves.",
    },
    "ehub.flows.viewCollective": {
        nl: "Bekijk de twee samen",
        en: "View the two together",
    },

    // Foutmeldingen — Nederlandse uitleg + de verbatim zin van de engine erachter
    /** the source throws IllegalStateException here; this line explains it, ehub.error.engine shows it verbatim */
    "ehub.error.needTwo": {
        nl: "Kies eerst twee verschillende aansluitingen: één die ontvangt en één die levert.",
        en: "First pick two different grid connections: one that receives and one that supplies.",
    },
    "ehub.error.sameGc": {
        nl: "Ontvangende en leverende aansluiting mogen niet dezelfde zijn.",
        en: "The receiving and the supplying grid connection must not be the same.",
    },
    "ehub.error.weekWindow": {
        nl: "Start- en eindtijd van de week zijn gelijk, dus er is geen venster om in te delen. In het origineel gebeurt er dan niets en staat de reden alleen in de console.",
        en: "The start and end time of the week are equal, so there is no window to share in. In the original nothing happens then and the reason appears only in the console.",
    },
    "ehub.error.weekendWindow": {
        nl: "Start- en eindtijd van het weekend zijn gelijk, dus er is geen weekendvenster.",
        en: "The start and end time of the weekend are equal, so there is no weekend window.",
    },
    "ehub.error.weekendHidden": {
        nl: 'De weekendtijden zijn aan elkaar gelijk. Het origineel controleert ze ook als de weekendkolom verborgen is — vink "Verschil week & weekend" aan om ze te corrigeren.',
        en: 'The weekend times are equal to each other. The original checks them even when the weekend column is hidden — tick "Distinguish week & weekend" to correct them.',
    },
    "ehub.error.capacity": {
        nl: "De leverende aansluiting heeft niet genoeg capaciteit voor dit contract.",
        en: "The supplying grid connection does not have enough capacity for this contract.",
    },
    /** header above the engine's literal sentence (which is English in the source) */
    "ehub.error.engine": {
        nl: "De engine zegt letterlijk:",
        en: "The engine says, literally:",
    },
    "ehub.error.dismiss": {
        nl: "Melding sluiten",
        en: "Close message",
    },
    "ehub.error.offline": {
        nl: "De engine-server draait niet, dus capaciteitsdeling kan niet rekenen.",
        en: "The engine server is not running, so capacity sharing cannot compute.",
    },
    "ehub.error.request": {
        nl: "De engine gaf een fout terug.",
        en: "The engine returned an error.",
    },

    // Coverage strip: what does and doesn't work, shown on the screen itself
    "ehub.coverage": {
        nl: "{live} van {total} bedieningen live · {blocked} uitgeschakeld met reden",
        en: "{live} of {total} controls live · {blocked} disabled with a reason",
    },
    "ehub.blocked.header": {
        nl: "Nog niet beschikbaar",
        en: "Not available yet",
    },

    // --- Chart honesty layer ------------------------------------------------------------------------------
    /** lux2 — the counter next to a mode button: how many of its charts have engine data */
    "results.mode.availableCount": {
        nl: "{n} van {total} met data",
        en: "{n} of {total} with data",
    },
    /** lux2 — heading of the overflow row: charts that do not fit the original's six header buttons */
    "results.overflow.title": {
        nl: "Past niet in de zes knoppen van het origineel",
        en: "Does not fit the six buttons of the original",
    },
    /** lux2 — why the overflow row exists, stated on screen instead of dropped into the console */
    "results.overflow.note": {
        nl: "Het origineel heeft precies zes grafiekknoppen per soort en laat alles daarboven vallen. Die zes staan hierboven; wat er niet in past staat hier, zodat geen enkele grafiek onbereikbaar is.",
        en: "The original has exactly six chart buttons per kind and drops everything beyond them. Those six are above; what does not fit is here, so no chart is unreachable.",
    },
    /** lux2 — the blocked-chart card's heading (the gr_chartBlocker analogue, now reachable) */
    "results.blocked.title": {
        nl: "Deze grafiek heeft nog geen data",
        en: "This chart has no data yet",
    },

    // --- Map overlays with backend support -----------------------------------------------------------------------
    "map.overlay.energyLabel.legend": {
        nl: "Energielabel",
        en: "Energy label",
    },
    "map.overlay.parkingType.legend": {
        nl: "Parkeertype",
        en: "Parking type",
    },
    "map.overlay.parkingType.own": {
        nl: "eigen oprit",
        en: "own driveway",
    },
    "map.overlay.parkingType.public": {
        nl: "openbaar parkeren",
        en: "public parking",
    },
    "map.overlay.parkingType.unknown": {
        nl: "geen woning / onbekend",
        en: "not a home / unknown",
    },
    "map.overlay.custom.legend": {
        nl: "Bouwjaar (voorbeeldvulling)",
        en: "Year built (example fill)",
    },
    /** lux2 — the DEMO-DATA badge text (decision A1). Text, never colour alone. */
    "badge.demoData": {
        nl: "DEMO DATA",
        en: "DEMO DATA",
    },
    /** lux2 — what the badge means, shown as its tooltip/aside */
    "badge.demoData.explain": {
        nl: "Deze weergave staat niet op echte engine-uitvoer maar op een gedeclareerde voorbeeldvulling. Waar de cijfers vandaan komen staat in de legenda.",
        en: "This view does not rest on real engine output but on a declared example fill. Where the numbers come from is stated in the legend.",
    },

    // --- Selection filters with backend support -----------------------------------------------------------------
    "filter.neighbourhood.pick": {
        nl: "Kies een buurt",
        en: "Pick a neighbourhood",
    },
    "filter.neighbourhood.membership": {
        nl: "Grens uit het projectbestand; toewijzing per coördinaat.",
        en: "Boundary from the project file; membership decided per coordinate.",
    },

    // --- Reasons that are now out of date --------------------------------------------------------------
    // The rows above (`.note`, without "2") describe fields the backend didn't serve yet. The `.note2`
    // rows below are what's actually shown today — the overlay/filter registries read the `note2` keys.
    // The old rows are stale duplicates, kept only until someone removes them.
    "map.overlay.energyLabel.note2": {
        nl: 'Energielabel per pand, uit p_energyLabel (A t/m G) — het veld dat de loader uit het projectbestand vult. Panden zonder label krijgen hun eigen klasse "onbekend", nooit die van een gelabeld pand.',
        en: 'Energy label per building, from p_energyLabel (A to G) — the field the loader fills from the project file. Buildings without a label get their own class "unknown", never that of a labelled building.',
    },
    "map.overlay.parkingType.note2": {
        nl: "Eén schaal, twee soorten object. Panden: uit private_parking in het Buildings-blad (p_eigenOprit) — alle woningen een oprit is privé, één woning zonder oprit maakt het pand openbaar parkeren, en een pand zonder woningen blijft onbekend. Parkeervlakken: hun eigen soort uit het ParkingSpaces-blad. Een woning met oprit krijgt dus dezelfde kleur als een privé parkeerplek, precies zoals in de bron.",
        en: "One scale, two kinds of object. Buildings: from private_parking in the Buildings sheet (p_eigenOprit) — all homes with a driveway is private, one home without makes the building public parking, and a building with no homes stays unknown. Parking polygons: their own type from the ParkingSpaces sheet. A home with a driveway therefore gets the same colour as a private parking space, exactly as in the source.",
    },
    "map.overlay.custom.note2": {
        nl: 'Lege haak voor projectspecifieke kleuring ("OVERSCHRIJF DIT VELD" in de bron). Hier gevuld met het bouwjaar uit de gebouwgegevens van dit project, als voorbeeld van wat een project erin kan zetten — daarom draagt hij het label DEMO DATA.',
        en: 'An empty hook for project-specific colouring ("OVERWRITE THIS FIELD" in the source). Filled here with the year built from this project\'s building data, as an example of what a project can put in it — which is why it carries the DEMO DATA label.',
    },
    "filter.option.detailed.note2": {
        nl: "Aansluitingen waarvan de eigenaar enquêtegegevens heeft ingevuld (p_owner.p_detailedCompany).",
        en: "Grid connections whose owner filled in survey data (p_owner.p_detailedCompany).",
    },
    "filter.option.nonDetailed.note2": {
        nl: "De keerzijde: alles waarvan de eigenaar géén enquêtegegevens heeft, of geen eigenaarsrecord.",
        en: "The flip side: everything whose owner has no survey data, or no owner record at all.",
    },
    "filter.option.hasTransport.note2": {
        nl: "Aansluitingen die minstens één voertuig bezitten (c_vehicleAssets), geteld door de engine zelf.",
        en: "Grid connections that own at least one vehicle (c_vehicleAssets), counted by the engine itself.",
    },
    "filter.option.hasEv.note2": {
        nl: "Aansluitingen met minstens één elektrisch voertuig (c_electricVehicles). Let op: de bron telt hier alleen echte EV-assets, dus een EV die in een kwartierprofiel is verwerkt telt niet mee — een bekende eigenschap van het origineel, bewust overgenomen.",
        en: "Grid connections with at least one electric vehicle (c_electricVehicles). Note: the source counts only real EV assets here, so an EV already worked into a quarter-hour profile does not count — a known property of the original, deliberately carried over.",
    },
    "filter.option.neighbourhood.note2": {
        nl: "De buurten uit het projectbestand zelf. Welke aansluiting in welke buurt valt, wordt op coördinaat bepaald: AnyLogic gebruikt daar zijn eigen GIS-laag voor, die er zonder AnyLogic niet is.",
        en: "The neighbourhoods from the project file itself. Which grid connection falls in which neighbourhood is decided on coordinates: AnyLogic uses its own GIS layer for that, which is not there without AnyLogic.",
    },

    // --- ⓘ info popovers, one row per chart per level — master was lib/chartInfo.ts ----------
    "info.kpiSummary.what": {
        nl: "De kerngetallen van de doorgerekende situatie: totale productie en verbruik, import en export over de gebiedsgrens, en twee dekkingsmaten.",
        en: "The key figures of the computed situation: total production and consumption, import and export across the area boundary, and two coverage measures.",
    },
    "info.kpiSummary.read": {
        nl: 'Zelfconsumptie = welk deel van de eigen opwek direct in het gebied wordt gebruikt. Zelfvoorziening = welk deel van het verbruik door eigen opwek wordt gedekt, over ALLE energiedragers (dezelfde maat als de AnyLogic-kaart Zelfvoorzienendheid); Productie en Verbruik hierboven zijn alleen elektriciteit, Import en Export alle dragers — zie het dossier "Verbruik definitie". Balanssluiting is een controle: import + productie − (export + verbruik + Δopslag) hoort ≈ 0 te zijn.',
        en: 'Self-consumption = which share of own generation is used directly inside the area. Self-sufficiency = which share of consumption is covered by own generation, across ALL energy carriers (the same measure as the AnyLogic card Zelfvoorzienendheid); Production and Consumption above are electricity only, Import and Export all carriers — see the dossier "Consumption definition". Balance closure is a check: import + production − (export + consumption + Δstorage) should be ≈ 0.',
    },
    "info.kpiSummary.source": {
        nl: "AnyLogic ChartKPISummary. Faithful: dezelfde getallen en dezelfde balansformule die de parity-harness tegen de golden master controleert (tolerantie 1e-6).",
        en: "AnyLogic ChartKPISummary. Faithful: the same numbers and the same balance formula that the parity harness checks against the golden master (tolerance 1e-6).",
    },
    "info.balans.what": {
        nl: "De netto-elektriciteitsstroom over de gebiedsgrens, per kwartier over het hele jaar (35.040 stappen).",
        en: "The net electricity flow across the area boundary, per quarter-hour over the whole year (35,040 steps).",
    },
    "info.balans.read": {
        nl: "Onder nul = teruglevering aan het net (overschot). Boven nul = afname van het net (tekort). De jaarintegraal van de kromme is gelijk aan export − import.",
        en: "Below zero = feed-in to the grid (surplus). Above zero = offtake from the grid (shortfall). The year integral of the curve equals export − import.",
    },
    "info.balans.source": {
        nl: "AnyLogic ChartBalans. Faithful: de ruwe kwartier-balansreeks uit de engine; in de grafiek per 3 uur gebucket op de grootste |waarde|, zodat de piekrichting behouden blijft.",
        en: "AnyLogic ChartBalans. Faithful: the raw quarter-hour balance series from the engine; in the chart bucketed per 3 hours on the largest |value|, so the peak direction is preserved.",
    },
    "info.profielen.what": {
        nl: "Productie versus verbruik over een representatieve zomer- en winterweek (672 kwartieren per week), desgewenst ingezoomd op één dag.",
        en: "Production versus consumption over a representative summer and winter week (672 quarter-hours per week), zoomed in on a single day if you want.",
    },
    "info.profielen.read": {
        nl: "Doorgetrokken lijn = productie, streeplijn = verbruik. Het zijn dezelfde week-slices die de AnyLogic-UI toont, zodat zomer- en winterpatroon vergelijkbaar zijn. Zet Resolutie op Dag om één van de 7 dagen te zien: dat is dezelfde reeks, 96 kwartieren in plaats van 672 — geen gemiddelde en geen herberekening. De dag wordt geteld vanaf het begin van de slice. De kalenderdatum staat er wel bij: de piekweek wordt in de jaarbalans opgezocht met dezelfde regel als de motor, dus de as noemt de echte datum — en bij verder inzoomen ook de weekdag en de klok.",
        en: "Solid line = production, dashed line = consumption. These are the same week slices the AnyLogic UI shows, so the summer and winter patterns are comparable. Set Resolution to Day to see one of the 7 days: that is the same series, 96 quarter-hours instead of 672 — no average and no recomputation. The day is counted from the start of the slice. The calendar date is on the axis: the peak week is located in the year balance by the same rule the engine uses, so the axis names the real date — and, zoomed in further, the weekday and the clock as well.",
    },
    "info.profielen.source": {
        nl: 'AnyLogic ChartProfielen. Faithful: de kwartier-reeksen komen rechtstreeks uit de engine; de dag-inzoom is zuivere herindexering van die reeks. Nog NIET gebouwd: "Alle energiedragers" — gemeten in de payload heeft alleen elektriciteit een tijdreeks, de andere dragers hebben alleen jaartotalen en maandwaarden, dus er is niets per kwartier om per drager te stapelen.',
        en: 'AnyLogic ChartProfielen. Faithful: the quarter-hour series come straight from the engine; the day zoom is pure re-indexing of that series. NOT built yet: "All energy carriers" — measured in the payload, only electricity has a time series, the other carriers have only year totals and monthly values, so there is nothing per quarter-hour to stack per carrier.',
    },
    "info.apparaten.what": {
        nl: "De elektriciteitsstromen uitgesplitst per apparaat: het jaartotaal (MWh) van elk actief elektrisch apparaat, gesplitst in verbruik en opwek/teruglevering.",
        en: "The electricity flows broken down per device: the year total (MWh) of every active electrical device, split into consumption and generation/feed-in.",
    },
    "info.apparaten.read": {
        nl: "Elke staaf is het jaartotaal van één apparaatstroom (bv. basisverbruik, opladen EVs, opwek zon/wind). Links de verbruikers, aparte kleur voor opwek/teruglevering. Alleen elektrische stromen — net als de elektriciteits-uitsplitsing van het origineel.",
        en: "Each bar is the year total of one device flow (e.g. base load, EV charging, solar/wind generation). Consumers on the left, a separate colour for generation/feed-in. Electrical flows only — just like the electricity breakdown of the original.",
    },
    "info.apparaten.source": {
        nl: "AnyLogic ChartProfielen (f_addElectricityFlows_Year). Faithful: de jaartotalen komen uit de per-apparaat-accumulatoren van de engine (am_assetFlowsAccumulators_kW); de labels en de verbruik/opwek-indeling zijn de UI_Results-constanten verbatim. Kleuren zijn het LUX-palet.",
        en: "AnyLogic ChartProfielen (f_addElectricityFlows_Year). Faithful: the year totals come from the engine's per-device accumulators (am_assetFlowsAccumulators_kW); the labels and the consumption/generation split are the UI_Results constants verbatim. Colours are the LUX palette.",
    },
    "info.aansluitingen.what": {
        nl: "Per grid-aansluiting (GridConnection): productie, verbruik, import en export over het jaar, met de piekvermogens.",
        en: "Per grid connection (GridConnection): production, consumption, import and export over the year, with the peak powers.",
    },
    "info.aansluitingen.read": {
        nl: "Klik een kolomkop om te sorteren; filter op naam of type; exporteer als CSV. Let op: import/export is hier de BRUTO-stroom per aansluiting — de som is groter dan het gebied-totaal, want dat is de genette grensstroom. Boven de tabel staan de import- en exportstaven van het gebied; die kunnen ook per periode worden gesplitst (zomer-/winterweek, dag/nacht, week/weekend). Die splitsing bestaat alleen voor elektriciteit — zie de bronregel. De tabel zelf splitst niet mee: die blijft over het hele jaar.",
        en: "Click a column header to sort; filter by name or type; export as CSV. Note: import/export here is the GROSS flow per connection — the sum is larger than the area total, because that is the netted boundary flow. Above the table are the area's import and export bars; those can also be split per period (summer/winter week, day/night, week/weekend). That split exists for electricity only — see the source line. The table itself does not split along: it stays over the whole year.",
    },
    "info.aansluitingen.source": {
        nl: "AnyLogic ChartBars. Faithful: de per-aansluiting KPI’s uit de engine, alleen over de actieve aansluitingen — net als de golden-master-dump (gepauzeerde GC’s tellen niet mee). De periode-splitsing is client-side uit de jaarreeks van de grensstroom gesneden; dat dat mag is gemeten en niet aangenomen: de positieve kwartieren tellen exact op tot het importgetal en de negatieve exact tot het exportgetal van de Jaar-weergave, en de periodegrenzen (dag = 06:15 t/m 18:00, weekend = zaterdag en zondag, piekweek = 168 uur rond het jaarextreem) zijn teruggemeten uit de duurkrommes die de engine zelf levert. Voor gas, diesel & benzine, warmte en waterstof bestaat geen tijdreeks, dus wordt daar geen splitsing getoond in plaats van een geschatte verdeling.",
        en: "AnyLogic ChartBars. Faithful: the per-connection KPIs from the engine, over the active connections only — just like the golden-master dump (paused GCs do not count). The period split is cut client-side out of the year series of the boundary flow; that this is allowed was measured, not assumed: the positive quarter-hours add up exactly to the import figure and the negative ones exactly to the export figure of the Year view, and the period boundaries (day = 06:15 to 18:00, weekend = Saturday and Sunday, peak week = 168 hours around the year extreme) were measured back off the load-duration curves the engine itself delivers. For gas, diesel & petrol, heat and hydrogen there is no time series, so no split is shown there instead of an estimated distribution.",
    },
    "info.netbelasting.what": {
        nl: "De belastingduurkromme van het gebied: alle kwartierwaarden gesorteerd van piekafname (links) naar piekteruglevering (rechts).",
        en: "The load-duration curve of the area: all quarter-hour values sorted from peak offtake (left) to peak feed-in (right).",
    },
    "info.netbelasting.read": {
        nl: "Kies de periode (jaar / seizoen / dag-nacht / week). De rode lijn is de gecontracteerde capaciteitsgrens (gestreept = geschat). Hoe vlakker de kromme, hoe gelijkmatiger de belasting over de tijd.",
        en: "Choose the period (year / season / day-night / week). The red line is the contracted capacity limit (dashed = estimated). The flatter the curve, the more even the load over time.",
    },
    "info.netbelasting.source": {
        nl: "AnyLogic ChartNetbelasting. Faithful: dezelfde ELECTRICITY-balansreeks als de jaarbalans, via de geporte J_LoadDurationCurves; ≤2000 punten met behoud van de eindpunten (de pieken).",
        en: "AnyLogic ChartNetbelasting. Faithful: the same ELECTRICITY balance series as the year balance, through the ported J_LoadDurationCurves; ≤2000 points keeping the end points (the peaks).",
    },
    "info.batteries.what": {
        nl: "De laadtoestand (SOC) van alle batterijen in het gebied samen: over het jaar en in de piekweken, met de totale capaciteit, het aantal laadcycli en een geschatte levensduur.",
        en: "The state of charge (SOC) of all batteries in the area together: over the year and in the peak weeks, with the total capacity, the number of charge cycles and an estimated lifetime.",
    },
    "info.batteries.read": {
        nl: "SOC = opgeslagen energie gedeeld door de totale batterijcapaciteit (0–100%). De week-weergaven tonen de week rond de hoogste invoedingspiek (zomer) resp. afnamepiek (winter), met het netto vermogen en de capaciteitsgrens van de aansluiting. Cycli = geladen energie ÷ capaciteit. Zonder batterijen in het scenario is deze kaart leeg — dat is correct.",
        en: "SOC = stored energy divided by the total battery capacity (0–100%). The week views show the week around the highest feed-in peak (summer) and the highest offtake peak (winter) respectively, with the net power and the capacity limit of the connection. Cycles = charged energy ÷ capacity. Without batteries in the scenario this card is empty — that is correct.",
    },
    "info.batteries.source": {
        nl: "AnyLogic ChartBatteries. Faithful: SOC-reeksen, piekweek-keuze, cycli en het datumlabel zijn exacte engine-waarden/-logica; de levensduur is de rainflow-berekening verbatim geport, inclusief de bewuste bug-compatibiliteit (deling door de rainflow-cyclustelling, niet door de jaarcycli). Kleuren zijn het LUX-palet.",
        en: "AnyLogic ChartBatteries. Faithful: SOC series, peak-week choice, cycles and the date label are exact engine values/logic; the lifetime is the rainflow calculation ported verbatim, including the deliberate bug compatibility (dividing by the rainflow cycle count, not by the year cycles). Colours are the LUX palette.",
    },
    "info.co2.what": {
        nl: "De CO₂-uitstoot die het gebied veroorzaakt door energie-import: per maand en per energiedrager, met het jaartotaal in ton.",
        en: "The CO₂ emissions the area causes through energy import: per month and per energy carrier, with the year total in tonnes.",
    },
    "info.co2.read": {
        nl: 'Kies een drager of "Totaal". Alleen import telt (teruglevering vermindert de uitstoot niet). Elektriciteit gebruikt per kwartier de emissiefactor van de Nederlandse stroommix in het gesimuleerde jaar; de andere dragers een vaste life-cycle-factor per kWh (bv. gas 0,244 kg/kWh). Vergelijk daarom alleen uitkomsten van hetzelfde jaar. Bij "Totaal" staan de dragers per maand op elkaar en kan de weergave gewisseld worden naar de verdeling over de dragers; klik op een drager in de legenda om hem te verbergen.',
        en: 'Choose a carrier or "Total". Only import counts (feed-in does not reduce the emissions). Electricity uses, per quarter hour, the emission factor of the Dutch power mix in the simulated year; the other carriers a fixed life-cycle factor per kWh (e.g. gas 0.244 kg/kWh). So only compare results of the same year. Under "Total" the carriers are stacked per month and the view can be switched to the distribution across the carriers; click a carrier in the legend to hide it.',
    },
    "info.co2.source": {
        nl: 'AnyLogic ChartCO2. Faithful: de maand-bucketing, de import-only-regel en de factoren (life-cycle-catalogus + kwartierprofiel van de stroommix uit NED) zijn verbatim geport; warmte telt alleen mee bij echte warmtenet-levering, behalve bij een transformator, die in zijn eigen drager meet. Niet geport: de vergelijkpijlen met de vorige run, want headless is er geen vorige run; en de "custom CO2"-toevoegingen (in de demo\\\'s altijd leeg). Kleuren zijn het LUX-palet, in dezelfde drager-toewijzing als de sankey.',
        en: 'AnyLogic ChartCO2. Faithful: the month bucketing, the import-only rule and the factors (life-cycle catalogue + quarter-hour profile of the power mix from NED) are ported verbatim; heat only counts on real district-heating delivery, except at a transformer, which meters in its own carrier. Not ported: the comparison arrows with the previous run, because headless there is no previous run; and the "custom CO2" additions (always empty in the demos). Colours are the LUX palette, in the same carrier assignment as the sankey.',
    },
    "info.energyCosts.what": {
        nl: "De energiekosten van het gebied per jaar en per maand: importkosten, exportopbrengst en het netto verschil, per energiedrager of als totaal.",
        en: "The energy costs of the area per year and per month: import costs, export revenue and the net difference, per energy carrier or as a total.",
    },
    "info.energyCosts.read": {
        nl: "Kies een drager of “Totaal”. Import kost geld (day-ahead-stroomprijs of catalogusprijs per drager, plús energiebelasting en btw); export levert de kale energieprijs op (zonder belasting en btw — zoals het origineel rekent). De lijn is het netto maandbedrag op de rechteras.",
        en: "Choose a carrier or “Total”. Import costs money (day-ahead power price or catalogue price per carrier, plus energy tax and VAT); export earns the bare energy price (without tax and VAT — the way the original computes it). The line is the net monthly amount on the right axis.",
    },
    "info.energyCosts.source": {
        nl: "AnyLogic ChartEnergyCosts. Faithful: de maandberekening is verbatim geport — energiebelasting één keer per drager uit de jaarimport (de staffel/bracket van de L4-catalogus), elektriciteit per kwartier tegen de day-ahead-prijs, btw alleen op import. De vaste belastingvermindering (€ 524,95/jaar) past het origineel nergens toe — hier dus ook niet. Kleuren zijn het LUX-palet.",
        en: "AnyLogic ChartEnergyCosts. Faithful: the monthly calculation is ported verbatim — energy tax once per carrier from the year import (the bracket of the L4 catalogue), electricity per quarter-hour at the day-ahead price, VAT on import only. The fixed tax rebate (€ 524.95/year) is applied nowhere by the original — so not here either. Colours are the LUX palette.",
    },
    "info.capexOpex.what": {
        nl: "De investerings- (CAPEX) en exploitatiekosten (OPEX) van de energie-assets in het gebied, per jaar en over de levensduur.",
        en: "The investment (CAPEX) and operating (OPEX) costs of the energy assets in the area, per year and over the lifetime.",
    },
    "info.capexOpex.read": {
        nl: "Kies een asset-type of “Totaal”. CAPEX per jaar = aanschafkosten gedeeld door de catalogus-levensduur; OPEX per jaar = onderhoud per kW plus per stuk. Bij “Totaal” rekent alles met een vaste levensduur van 20 jaar, zodat de totalen over dezelfde periode gaan — een bewuste keuze van het origineel.",
        en: "Choose an asset type or “Total”. CAPEX per year = purchase cost divided by the catalogue lifetime; OPEX per year = maintenance per kW plus per unit. Under “Total” everything computes with a fixed lifetime of 20 years, so the totals run over the same period — a deliberate choice of the original.",
    },
    "info.capexOpex.source": {
        nl: "AnyLogic ChartCAPEXAndOPEX. Faithful: de formules en de kostencatalogus (CAPEX/OPEX/levensduur per asset-type, L4.2 token-identiek aan de bron) zijn verbatim; btw wordt — net als in het origineel — niet toegepast. Geen grafiek in het origineel, alleen deze kengetallen.",
        en: "AnyLogic ChartCAPEXAndOPEX. Faithful: the formulas and the cost catalogue (CAPEX/OPEX/lifetime per asset type, L4.2 token-identical to the source) are verbatim; VAT is — just as in the original — not applied. No chart in the original, only these key figures.",
    },
    "info.connectionCosts.what": {
        nl: "De netbeheerkosten van één aansluiting per jaar: fysieke aansluiting, vast contract, transportkosten en maandpiek-kosten, volgens het ENEXIS-tariefblad 2025.",
        en: "The grid-operator costs of one connection per year: physical connection, fixed contract, transport costs and monthly-peak costs, according to the ENEXIS tariff sheet 2025.",
    },
    "info.connectionCosts.read": {
        nl: "Klik eerst een aansluiting op de kaart — deze grafiek bestaat (net als in het origineel) alleen op aansluiting-niveau. Transport rekent alleen over geleverde kWh (teruglevering is gratis transport); de piekkosten gaan over het maandmaximum van de afname. In de maandgrafiek zijn fysiek en contract het jaarbedrag gedeeld door 12.",
        en: "Click a connection on the map first — this chart exists (just as in the original) only at connection level. Transport is charged over delivered kWh only (feed-in is free transport); the peak costs cover the monthly maximum of the offtake. In the monthly chart, physical and contract are the year amount divided by 12.",
    },
    "info.connectionCosts.source": {
        nl: "AnyLogic ChartConnectionCosts. Faithful: de tariefmotor is de byte-identieke J_GridOperatorTariffsEnexis_2025 (L4.1); de maand-bucketing en componenten zijn verbatim. Woonwijk (LIANDER) heeft géén tariefblad — de grafiek wordt daar, exact als in het origineel, niet ondersteund. Kleuren zijn het LUX-palet.",
        en: "AnyLogic ChartConnectionCosts. Faithful: the tariff engine is the byte-identical J_GridOperatorTariffsEnexis_2025 (L4.1); the month bucketing and components are verbatim. The residential area (LIANDER) has no tariff sheet — the chart is, exactly as in the original, unsupported there. Colours are the LUX palette.",
    },
    "info.totalCosts.what": {
        nl: "Het totale kostenplaatje van één aansluiting per jaar: energiekosten + netaansluitingskosten + CAPEX & OPEX, met de verdeling als taartdiagram.",
        en: "The total cost picture of one connection per year: energy costs + grid-connection costs + CAPEX & OPEX, with the split as a pie chart.",
    },
    "info.totalCosts.read": {
        nl: "Klik eerst een aansluiting op de kaart. De drie posten zijn dezelfde berekeningen als de andere drie kosten-grafieken, maar dan voor die ene aansluiting; het taartdiagram toont hun aandeel in het totaal.",
        en: "Click a connection on the map first. The three items are the same calculations as the other three cost charts, but for that one connection; the pie chart shows their share of the total.",
    },
    "info.totalCosts.source": {
        nl: "AnyLogic ChartTotalCosts. Faithful: de sommatie (inclusief volgorde) is verbatim; vereist het ENEXIS-tariefblad, dus niet beschikbaar in de woonwijk (LIANDER) — zoals het origineel. Kleuren zijn het LUX-palet in plaats van mediumSeaGreen/deepPink/darkOrange.",
        en: "AnyLogic ChartTotalCosts. Faithful: the summation (including its order) is verbatim; it needs the ENEXIS tariff sheet, so it is not available in the residential area (LIANDER) — as in the original. Colours are the LUX palette instead of mediumSeaGreen/deepPink/darkOrange.",
    },
    "info.gto.what": {
        nl: "Hoeveel transportcapaciteit het gebied als ÉÉN groep nodig heeft (de groepstransportopgave, GTO), naast de som van de losse pieken, de gelijktijdige piek en de gecontracteerde capaciteit — voor afname en voor teruglevering.",
        en: "How much transport capacity the area needs as ONE group (the group transport task, GTO), next to the sum of the individual peaks, the coincident peak and the contracted capacity — for offtake and for feed-in.",
    },
    "info.gto.read": {
        nl: "De GTO is de opgave die uit de duurkromme van de groep volgt. Het verschil met “som losse pieken” is de winst door gelijktijdigheid: niet iedereen piekt op hetzelfde moment, dus de groep heeft minder aansluitvermogen nodig dan de leden bij elkaar opgeteld.",
        en: "The GTO is the requirement that follows from the load-duration curve of the group. The difference with “sum of individual peaks” is the gain from coincidence: not everyone peaks at the same moment, so the group needs less connection capacity than its members added up.",
    },
    "info.gto.source": {
        nl: "AnyLogic ChartGTO (f_setGTOBarChart_noOriginalRapidRun). Faithful: de negen getallen komen uit het /results.gto-blok van de engine, in de model-scope waarin het gebied één groep is. Er is op modelniveau geen baseline-run, dus de vergelijking met een “originele” run die het origineel dan toont, bestaat hier niet — precies het geval dat deze grafiek tekent.",
        en: "AnyLogic ChartGTO (f_setGTOBarChart_noOriginalRapidRun). Faithful: the nine numbers come from the engine's /results.gto block, in the model scope where the area is one group. There is no baseline run at model level, so the comparison with an “original” run that the original then shows does not exist here — exactly the case this chart draws.",
    },
    "info.gelijktijdigheid.what": {
        nl: "De elektriciteitsbalans over het jaar: opwek, import en export naast elkaar — hoeveel van de eigen opwek gelijktijdig in het gebied zelf terechtkomt en hoeveel het net op gaat.",
        en: "The electricity balance over the year: generation, import and export side by side — how much of the own generation lands inside the area at the same moment and how much goes onto the grid.",
    },
    "info.gelijktijdigheid.read": {
        nl: "Vergelijk de opwek-staaf met de export-staaf: wat niet geëxporteerd wordt, is in het gebied zelf gebruikt op het moment dat het werd opgewekt. Klantlevering staat getrouw op 0 — zie de bronregel hieronder.",
        en: "Compare the generation bar with the export bar: what is not exported was used inside the area at the moment it was generated. Customer delivery faithfully reads 0 — see the source line below.",
    },
    "info.gelijktijdigheid.source": {
        nl: "AnyLogic ChartGelijktijdigheid (f_setElectricityBalanceChartYear). Faithful: de vier jaartotalen en de batterij-vlag komen uit het /results.gelijktijdigheid-blok. De teller “klantlevering” vult de engine alleen in het live-stappad en nooit in de jaarloop (EnergyCoop.java:793); die 0 is bewaard brongedrag, geen ontbrekende meting.",
        en: "AnyLogic ChartGelijktijdigheid (f_setElectricityBalanceChartYear). Faithful: the four year totals and the battery flag come from the /results.gelijktijdigheid block. The counter “customer delivery” is only filled by the engine on the live step path and never in the year loop (EnergyCoop.java:793); that 0 is preserved source behaviour, not a missing measurement.",
    },
    "info.sankey.what": {
        nl: "De jaarlijkse energiestromen van bron naar verbruik per drager: zelfconsumptie, import per drager en export.",
        en: "The yearly energy flows from source to consumption per carrier: self-consumption, import per carrier and export.",
    },
    "info.sankey.read": {
        nl: "Elke band is dikte-evenredig aan de stroom in MWh. Alleen stromen boven 0,001 MWh worden getekend (dezelfde drempel als AnyLogic).",
        en: "Each band is proportional in thickness to the flow in MWh. Only flows above 0.001 MWh are drawn (the same threshold as AnyLogic).",
    },
    "info.sankey.source": {
        nl: "AnyLogic ChartSankey. Faithful: de stroom-waarden zijn exacte engine-getters met dezelfde drempel en dezelfde actieve-drager-guards. De kleuren zijn het LUX-palet (niet de oorspronkelijke AnyLogic-kleuren) — alleen de vorm/kleur is anders, de waarden zijn faithful.",
        en: "AnyLogic ChartSankey. Faithful: the flow values are exact engine getters with the same threshold and the same active-carrier guards. The colours are the LUX palette (not the original AnyLogic colours) — only the shape/colour differs, the values are faithful.",
    },
    "info.section.read": {
        nl: "Zo lees je het",
        en: "How to read it",
    },
    "info.section.source": {
        nl: "Herkomst & getrouwheid",
        en: "Origin & faithfulness",
    },
    "info.button.explain": {
        nl: "Uitleg: {title}",
        en: "Explanation: {title}",
    },
    "info.dialog.explain": {
        nl: "Uitleg {title}",
        en: "Explanation {title}",
    },
    "common.close": {
        nl: "Sluiten",
        en: "Close",
    },

    // --- Shared words — months, directions, units used by several screens --------------------
    "common.month.short.1": {
        nl: "Jan",
        en: "Jan",
    },
    "common.month.short.2": {
        nl: "Feb",
        en: "Feb",
    },
    "common.month.short.3": {
        nl: "Mrt",
        en: "Mar",
    },
    "common.month.short.4": {
        nl: "Apr",
        en: "Apr",
    },
    "common.month.short.5": {
        nl: "Mei",
        en: "May",
    },
    "common.month.short.6": {
        nl: "Jun",
        en: "Jun",
    },
    "common.month.short.7": {
        nl: "Jul",
        en: "Jul",
    },
    "common.month.short.8": {
        nl: "Aug",
        en: "Aug",
    },
    "common.month.short.9": {
        nl: "Sep",
        en: "Sep",
    },
    "common.month.short.10": {
        nl: "Okt",
        en: "Oct",
    },
    "common.month.short.11": {
        nl: "Nov",
        en: "Nov",
    },
    "common.month.short.12": {
        nl: "Dec",
        en: "Dec",
    },
    "common.month.full.1": {
        nl: "Januari",
        en: "January",
    },
    "common.month.full.2": {
        nl: "Februari",
        en: "February",
    },
    "common.month.full.3": {
        nl: "Maart",
        en: "March",
    },
    "common.month.full.4": {
        nl: "April",
        en: "April",
    },
    "common.month.full.5": {
        nl: "Mei",
        en: "May",
    },
    "common.month.full.6": {
        nl: "Juni",
        en: "June",
    },
    "common.month.full.7": {
        nl: "Juli",
        en: "July",
    },
    "common.month.full.8": {
        nl: "Augustus",
        en: "August",
    },
    "common.month.full.9": {
        nl: "September",
        en: "September",
    },
    "common.month.full.10": {
        nl: "Oktober",
        en: "October",
    },
    "common.month.full.11": {
        nl: "November",
        en: "November",
    },
    "common.month.full.12": {
        nl: "December",
        en: "December",
    },
    "common.total": {
        nl: "Totaal",
        en: "Total",
    },
    "common.year": {
        nl: "Jaar",
        en: "Year",
    },
    "common.week": {
        nl: "Week",
        en: "Week",
    },
    "common.day": {
        nl: "Dag",
        en: "Day",
    },
    "common.night": {
        nl: "Nacht",
        en: "Night",
    },
    "common.weekend": {
        nl: "Weekend",
        en: "Weekend",
    },
    "common.weekdays": {
        nl: "Weekdagen",
        en: "Weekdays",
    },
    // The 7 short weekday names, Monday first — the order `JAN1_DOW` in charts.ts counts in.
    "common.dow.short.1": {
        nl: "ma",
        en: "Mon",
    },
    "common.dow.short.2": {
        nl: "di",
        en: "Tue",
    },
    "common.dow.short.3": {
        nl: "wo",
        en: "Wed",
    },
    "common.dow.short.4": {
        nl: "do",
        en: "Thu",
    },
    "common.dow.short.5": {
        nl: "vr",
        en: "Fri",
    },
    "common.dow.short.6": {
        nl: "za",
        en: "Sat",
    },
    "common.dow.short.7": {
        nl: "zo",
        en: "Sun",
    },
    "common.summerWeek": {
        nl: "Zomerweek",
        en: "Summer week",
    },
    "common.winterWeek": {
        nl: "Winterweek",
        en: "Winter week",
    },
    "common.connection": {
        nl: "Aansluiting",
        en: "Grid connection",
    },
    "common.production": {
        nl: "Productie",
        en: "Production",
    },
    "common.consumption": {
        nl: "Verbruik",
        en: "Consumption",
    },
    "common.generation": {
        nl: "Opwek",
        en: "Generation",
    },
    "common.import": {
        nl: "Import",
        en: "Import",
    },
    "common.export": {
        nl: "Export",
        en: "Export",
    },
    "common.offtake": {
        nl: "afname",
        en: "offtake",
    },
    "common.feedin": {
        nl: "teruglevering",
        en: "feed-in",
    },
    "common.peakOfftake": {
        nl: "Piek afname",
        en: "Peak offtake",
    },
    "common.peakFeedin": {
        nl: "Piek teruglevering",
        en: "Peak feed-in",
    },
    "common.estimated": {
        nl: "geschat",
        en: "estimated",
    },
    "common.lifetime": {
        nl: "Levensduur",
        en: "Lifetime",
    },
    "common.view": {
        nl: "Weergave",
        en: "View",
    },
    "common.scale": {
        nl: "Schaal",
        en: "Scale",
    },
    "common.gridConnectionCosts": {
        nl: "Netaansluitingskosten",
        en: "Grid connection costs",
    },
    "common.totalCosts": {
        nl: "Totale kosten",
        en: "Total costs",
    },
    "common.yearOverview": {
        nl: "Jaar overzicht",
        en: "Year overview",
    },
    "common.electricityOnly": {
        nl: "Alleen elektriciteit",
        en: "Electricity only",
    },
    "common.allCarriers": {
        nl: "Alle energiedragers",
        en: "All energy carriers",
    },

    // --- Energy carriers — f_getECName (UI_Results/Functions.java r.289-306), Dutch verbatim ----------------------
    "carrier.electricity": {
        nl: "Elektriciteit",
        en: "Electricity",
    },
    "carrier.heat": {
        nl: "Warmte",
        en: "Heat",
    },
    "carrier.gas": {
        nl: "Gas",
        en: "Gas",
    },
    "carrier.fuel": {
        nl: "Diesel & Benzine",
        en: "Diesel & petrol",
    },
    "carrier.hydrogen": {
        nl: "Waterstof",
        en: "Hydrogen",
    },
    "carrier.ironPowder": {
        nl: "IJzerpoeder",
        en: "Iron powder",
    },

    // --- Asset names — f_getAssetName (UI_Results/Functions.java r.1024-1059), Dutch verbatim ---------------------
    "asset.storageElectric": {
        nl: "Batterij",
        en: "Battery",
    },
    "asset.photovoltaic": {
        nl: "PV",
        en: "PV",
    },
    "asset.heatPumpAir": {
        nl: "Warmtepomp",
        en: "Heat pump",
    },
    "asset.photothermal": {
        nl: "PT-Panelen",
        en: "Solar thermal panels",
    },
    "asset.windmill": {
        nl: "Windturbine",
        en: "Wind turbine",
    },
    "asset.electrolyser": {
        nl: "Electrolyser",
        en: "Electrolyser",
    },
    "asset.hydrogenStorage": {
        nl: "Waterstof tank",
        en: "Hydrogen tank",
    },
    "asset.fuelCell": {
        nl: "Fuelcell",
        en: "Fuel cell",
    },
    "asset.dieselGenerator": {
        nl: "Diesel generator",
        en: "Diesel generator",
    },
    "asset.methaneGenerator": {
        nl: "Gas generator",
        en: "Gas generator",
    },
    "asset.gasBurner": {
        nl: "Gasbrander",
        en: "Gas burner",
    },
    "asset.electricVehicle": {
        nl: "Elektrische autos",
        en: "Electric cars",
    },
    "asset.electricVan": {
        nl: "Elektrische busjes",
        en: "Electric vans",
    },
    "asset.electricTruck": {
        nl: "Elektrische trucks",
        en: "Electric trucks",
    },
    "asset.hydrogenTruck": {
        nl: "Waterstof trucks",
        en: "Hydrogen trucks",
    },

    // --- Asset-flow labels — lm_assetFlowLabels (UI_Results/AOC.UI_Results.xml r.27-43), Dutch verbatim -----------
    "flow.fixedConsumptionElectric": {
        nl: "Elektr. behoefte basis",
        en: "Electr. base demand",
    },
    "flow.batteriesCharging": {
        nl: "Opladen batterijen",
        en: "Battery charging",
    },
    "flow.batteriesDischarging": {
        nl: "Ontladen batterijen",
        en: "Battery discharging",
    },
    "flow.chpProductionElectric": {
        nl: "Elektr. opwek WKK",
        en: "Electr. generation CHP",
    },
    "flow.districtHeatDelivery": {
        nl: "Warmte uit warmtenet",
        en: "Heat from district heating",
    },
    "flow.electricHob": {
        nl: "Elektrisch koken",
        en: "Electric cooking",
    },
    "flow.electrolyserConsumption": {
        nl: "Elektr. behoefte elektrolysers",
        en: "Electr. demand electrolysers",
    },
    "flow.evCharging": {
        nl: "Opladen EVs",
        en: "EV charging",
    },
    "flow.heatPumpConsumption": {
        nl: "Elektr. behoefte warmte",
        en: "Electr. demand heating",
    },
    "flow.ptProductionHeat": {
        nl: "Warmte zonnecollectoren",
        en: "Heat from solar collectors",
    },
    "flow.pvProductionElectric": {
        nl: "Opwek zonne-energie",
        en: "Solar generation",
    },
    "flow.v2g": {
        nl: "Vehicle to Grid",
        en: "Vehicle to grid",
    },
    "flow.windProductionElectric": {
        nl: "Opwek wind",
        en: "Wind generation",
    },
    "flow.airConditioners": {
        nl: "Elektr. behoefte Airco's",
        en: "Electr. demand air conditioning",
    },
    "flow.dieselGeneratorElectric": {
        nl: "Elektr. opwek diesel gen.",
        en: "Electr. generation diesel gen.",
    },
    "flow.methaneGeneratorElectric": {
        nl: "Elektr. opwek gas gen.",
        en: "Electr. generation gas gen.",
    },
    "flow.hydrogenFuelCellElectric": {
        nl: "Elektr. opwek H2 fuelcell",
        en: "Electr. generation H2 fuel cell",
    },
    "flow.hydrogenForTransport": {
        nl: "Waterstof voor transport",
        en: "Hydrogen for transport",
    },
    "flow.petroleumForTransport": {
        nl: "Brandstof voor transport",
        en: "Fuel for transport",
    },

    // --- Chart internals — series names, axis names, capacity markers, tooltips (lib/charts.ts) -------------------
    "chart.cap.delivery": {
        nl: "cap afname {kW} kW",
        en: "offtake cap {kW} kW",
    },
    "chart.cap.deliveryEst": {
        nl: "geschat cap afname {kW} kW",
        en: "estimated offtake cap {kW} kW",
    },
    "chart.cap.feedin": {
        nl: "cap teruglev. {kW} kW",
        en: "feed-in cap {kW} kW",
    },
    "chart.cap.feedinEst": {
        nl: "geschat cap teruglev. {kW} kW",
        en: "estimated feed-in cap {kW} kW",
    },
    "chart.balans.tooltip": {
        nl: "dag {day}, {time}<br/>{kW} kW ({dir})",
        en: "day {day}, {time}<br/>{kW} kW ({dir})",
    },
    "chart.series.production": {
        nl: "productie",
        en: "production",
    },
    "chart.series.consumption": {
        nl: "verbruik",
        en: "consumption",
    },
    "chart.sankey.ownGeneration": {
        nl: "eigen opwek",
        en: "own generation",
    },
    "chart.sankey.consumption": {
        nl: "verbruik",
        en: "consumption",
    },
    "chart.sankey.importElectricity": {
        nl: "import stroom",
        en: "import electricity",
    },
    "chart.sankey.importGas": {
        nl: "import gas",
        en: "import gas",
    },
    "chart.sankey.importFuel": {
        nl: "import brandstof",
        en: "import fuel",
    },
    "chart.sankey.importHeatNet": {
        nl: "import warmtenet",
        en: "import district heat",
    },
    "chart.sankey.importHydrogen": {
        nl: "import waterstof",
        en: "import hydrogen",
    },
    "chart.sankey.exportElectricity": {
        nl: "export stroom",
        en: "export electricity",
    },
    "chart.sankey.exportHydrogen": {
        nl: "export waterstof",
        en: "export hydrogen",
    },
    "chart.ldc.panelTitle": {
        nl: "Belastingduurkromme",
        en: "Load duration curve",
    },
    "chart.ldc.summerWeek": {
        nl: "Week laagste afname",
        en: "Week of lowest offtake",
    },
    "chart.ldc.winterWeek": {
        nl: "Week hoogste afname",
        en: "Week of highest offtake",
    },
    "chart.ldc.year": {
        nl: "Belasting jaar",
        en: "Load over the year",
    },
    "chart.ldc.capDelivery": {
        nl: "afname {kW} kW",
        en: "offtake {kW} kW",
    },
    "chart.ldc.capDeliveryEst": {
        nl: "geschat afname {kW} kW",
        en: "estimated offtake {kW} kW",
    },
    "chart.ldc.capFeedin": {
        nl: "teruglev. {kW} kW",
        en: "feed-in {kW} kW",
    },
    "chart.ldc.capFeedinEst": {
        nl: "geschat teruglev. {kW} kW",
        en: "estimated feed-in {kW} kW",
    },
    "chart.ldc.axisDuration": {
        nl: "duur",
        en: "duration",
    },
    "chart.ldc.tooltipDuration": {
        nl: "{hours} onder deze belasting",
        en: "{hours} under this load",
    },
    "chart.ldc.hourSuffix": {
        nl: "u",
        en: "h",
    },
    "chart.batteries.soc": {
        nl: "Batterij SOC",
        en: "Battery SOC",
    },
    "chart.batteries.peakDelivery": {
        nl: "Piek leveringscapaciteit",
        en: "Peak delivery capacity",
    },
    "chart.batteries.peakDeliveryEst": {
        nl: "Geschatte piek leveringscapaciteit",
        en: "Estimated peak delivery capacity",
    },
    "chart.batteries.peakFeedin": {
        nl: "Piek terugleveringscapaciteit",
        en: "Peak feed-in capacity",
    },
    "chart.batteries.peakFeedinEst": {
        nl: "Geschatte piek terugleveringscapaciteit",
        en: "Estimated peak feed-in capacity",
    },
    "chart.batteries.netPower": {
        nl: "Netto vermogen",
        en: "Net power",
    },
    "chart.axis.netEur": {
        nl: "€ netto",
        en: "€ net",
    },
    "chart.series.netEnergyCosts": {
        nl: "Netto energiekosten",
        en: "Net energy costs",
    },
    "chart.connCosts.physical": {
        nl: "Fysieke aansluitings kosten",
        en: "Physical connection costs",
    },
    "chart.connCosts.fixedContract": {
        nl: "Vaste contract kosten",
        en: "Fixed contract costs",
    },
    "chart.connCosts.transport": {
        nl: "Transport kosten",
        en: "Transport costs",
    },
    "chart.connCosts.monthlyPeak": {
        nl: "Maandelijkse piek kosten",
        en: "Monthly peak costs",
    },
    "chart.pie.tooltip": {
        nl: "{name}: € {value} /jaar ({pct}%)",
        en: "{name}: € {value} /year ({pct}%)",
    },
    "chart.axis.mwhPerYear": {
        nl: "MWh/jaar",
        en: "MWh/year",
    },
    "chart.series.supply": {
        nl: "opwek/teruglevering",
        en: "generation/feed-in",
    },
    "chart.gto.group": {
        nl: "GTO (groep)",
        en: "GTO (group)",
    },
    "chart.gto.sumIndividual": {
        nl: "Som losse pieken",
        en: "Sum of individual peaks",
    },
    "chart.gto.coincidentPeak": {
        nl: "Gelijktijdige piek",
        en: "Coincident peak",
    },
    "chart.gto.contracted": {
        nl: "Gecontracteerd",
        en: "Contracted",
    },
    "chart.gelijk.customerDelivery": {
        nl: "Klantlevering",
        en: "Customer delivery",
    },

    // --- Period buckets on the Totalen bars (lib/charts.ts periodBuckets) -----------------------------------------
    "period.year.note": {
        nl: "het hele doorgerekende jaar",
        en: "the whole computed year",
    },
    "period.summerWeek.note": {
        nl: "de week rond de hoogste invoeding (zelfde week als Netbelasting > Per seizoen)",
        en: "the week around the highest feed-in (the same week as Grid load > Per season)",
    },
    "period.winterWeek.note": {
        nl: "de week rond de hoogste afname (zelfde week als Netbelasting > Per seizoen)",
        en: "the week around the highest offtake (the same week as Grid load > Per season)",
    },
    "period.day.note": {
        nl: "elke dag van 06:15 t/m 18:00",
        en: "every day from 06:15 to 18:00",
    },
    "period.night.note": {
        nl: "elke dag van 18:15 t/m 06:00",
        en: "every day from 18:15 to 06:00",
    },
    "period.weekdays.note": {
        nl: "maandag t/m vrijdag",
        en: "Monday to Friday",
    },
    "period.weekend.note": {
        nl: "zaterdag en zondag",
        en: "Saturday and Sunday",
    },
    "chart.totalCosts.energy": {
        nl: "Energiekosten",
        en: "Energy costs",
    },
    "results.co2.contextAll": {
        nl: "alle dragers, door import",
        en: "all carriers, through import",
    },
    "results.co2.contextCarrier": {
        nl: "{carrier}, door import",
        en: "{carrier}, through import",
    },

    // --- Results panel — radio chains, banners, captions, KPI cards --------------------------
    "results.balans.mode.year": {
        nl: "Jaar",
        en: "Year",
    },
    "results.balans.mode.month": {
        nl: "Maand",
        en: "Month",
    },
    "results.balans.periodGroup": {
        nl: "Balans-periode",
        en: "Balance period",
    },
    "results.prof.group.period": {
        nl: "Periode",
        en: "Period",
    },
    "results.prof.group.carrier": {
        nl: "Energiedrager",
        en: "Energy carrier",
    },
    "results.prof.group.resolution": {
        nl: "Resolutie",
        en: "Resolution",
    },
    "results.prof.group.whichDay": {
        nl: "Welke dag",
        en: "Which day",
    },
    "results.prof.period.live": {
        nl: "Live simulatie",
        en: "Live simulation",
    },
    "results.prof.period.live.gap": {
        nl: "De meelopende simulatieklok van het origineel; deze app rekent een heel jaar in één keer door.",
        en: "The running simulation clock of the original; this app computes a whole year in one go.",
    },
    "results.prof.period.highest": {
        nl: "Hoogste afname",
        en: "Highest offtake",
    },
    "results.prof.period.lowest": {
        nl: "Laagste afname",
        en: "Lowest offtake",
    },
    "results.prof.carrier.allGap": {
        nl: "Consumptie en productie per drager als gestapeld vlak (gas, diesel & benzine, warmte), zoals het origineel. Gemeten in de payload: alleen elektriciteit heeft een tijdreeks (35.040 kwartieren); de andere dragers hebben alleen jaartotalen en maandwaarden — er is niets per kwartier om te stapelen.",
        en: "Consumption and production per carrier as a stacked area (gas, diesel & petrol, heat), as in the original. Measured in the payload: only electricity has a time series (35,040 quarter-hours); the other carriers have only year totals and monthly values — there is nothing per quarter-hour to stack.",
    },
    "results.prof.carrier.net": {
        nl: "Netto balans",
        en: "Net balance",
    },
    "results.prof.day": {
        nl: "Dag {n}",
        en: "Day {n}",
    },
    "results.prof.hourOfYear": {
        nl: "uur {h} van het jaar",
        en: "hour {h} of the year",
    },
    "results.tot.period.summerWinter": {
        nl: "Zomer / Winter week",
        en: "Summer / Winter week",
    },
    "results.tot.period.dayNight": {
        nl: "Dag / Nacht",
        en: "Day / Night",
    },
    "results.tot.period.weekWeekend": {
        nl: "Week / Weekend",
        en: "Week / Weekend",
    },
    "results.tot.gap.carrier": {
        nl: 'Deze splitsing bestaat alleen voor elektriciteit. Gemeten in de payload: alleen elektriciteit heeft een tijdreeks (35.040 kwartieren, die exact optelt tot de import- en exportgetallen van de Jaar-weergave); gas, diesel & benzine, warmte en waterstof hebben alleen jaartotalen. Zonder tijdreeks is er geen eerlijke manier om hun jaartotaal over de periodes te verdelen. Kies "Elektriciteit" om de splitsing te zien.',
        en: 'This split exists for electricity only. Measured in the payload: only electricity has a time series (35,040 quarter-hours, which adds up exactly to the import and export figures of the Year view); gas, diesel & petrol, heat and hydrogen have only year totals. Without a time series there is no honest way to spread their year total over the periods. Pick "Electricity" to see the split.',
    },
    "results.tot.gap.partialYear": {
        nl: "Deze splitsing vraagt een volledig doorgerekend jaar met hele dagen (35.040 kwartieren). De huidige reeks heeft {n} kwartieren, en daarop zijn de dag/nacht- en weekend-grenzen niet teruggemeten — dus wordt er niets getoond.",
        en: "This split needs a fully computed year of whole days (35,040 quarter-hours). The current series has {n} quarter-hours, and the day/night and weekend boundaries were not measured back on it — so nothing is shown.",
    },
    "results.net.view.season": {
        nl: "Per seizoen",
        en: "Per season",
    },
    "results.net.view.dayNight": {
        nl: "Dag / nacht",
        en: "Day / night",
    },
    "results.net.view.weekWeekend": {
        nl: "Week / weekend",
        en: "Week / weekend",
    },
    "results.bat.mode.winterWeek": {
        nl: "Winterweek",
        en: "Winter week",
    },
    "results.bat.mode.summerWeek": {
        nl: "Zomerweek",
        en: "Summer week",
    },
    "results.radio.notBuiltTitle": {
        nl: "Nog niet gebouwd - {what}",
        en: "Not built yet - {what}",
    },
    "results.banner.simulating": {
        nl: "Jaar wordt gesimuleerd - {status}",
        en: "Year is being simulated - {status}",
    },
    "results.banner.clickToRun": {
        nl: "Klik hier om een jaar door te rekenen en meer resultaten te bekijken.",
        en: "Click here to compute a year and see more results.",
    },
    "results.banner.clickToRunNote": {
        nl: "Kies links een scenario; de engine rekent het jaar door en vult daarna alle tabbladen.",
        en: "Pick a scenario on the left; the engine computes the year and then fills every tab.",
    },
    "results.radioarea.empty": {
        nl: "Geen extra keuzes voor deze weergave.",
        en: "No extra choices for this view.",
    },
    "results.kpi.hide": {
        nl: "Kerngetallen verbergen",
        en: "Hide key figures",
    },
    "results.kpi.show": {
        nl: "Kerngetallen tonen",
        en: "Show key figures",
    },
    "results.export.tableCsv": {
        nl: "Download de (gefilterde) tabel als CSV",
        en: "Download the (filtered) table as CSV",
    },
    "results.export.quarterCsv": {
        nl: "Download de 35.040 kwartierwaarden als CSV",
        en: "Download the 35,040 quarter-hour values as CSV",
    },
    "results.export.monthCsv": {
        nl: "Download de maandtotalen als CSV",
        en: "Download the monthly totals as CSV",
    },

    // --- The Profielen Excel export (remake: ChartProfielen's gr_exportMenu) -------------------------------
    // Menu labels are verbatim from that group's Level.level.xml; column headers from f_getProfileTypeName
    // and f_getEnergyDataObjectExportMap.
    /** lux2 — the toolbar button */
    "export.tool": {
        nl: "Exporteer profielen naar Excel",
        en: "Export profiles to Excel",
    },
    /** remake — txt_configureExport, in sentence case to match the rest of this UI */
    "export.title": {
        nl: "Exporteren",
        en: "Export",
    },
    /** remake — txt_exportEC */
    "export.carriers": {
        nl: "Welke energiedragers wil je exporteren?",
        en: "Which energy carriers do you want to export?",
    },
    /** remake — txt_exportAC */
    "export.flows": {
        nl: "Welke elektrische asset profielen wil je exporteren?",
        en: "Which electrical asset profiles do you want to export?",
    },
    /** remake — txt_exportUnit */
    "export.unit": {
        nl: "Eenheid:",
        en: "Unit:",
    },
    /** remake — txt_exportButton */
    "export.download": {
        nl: "Download",
        en: "Download",
    },
    /** remake — txt_exportExcelIsCreated */
    "export.busy": {
        nl: "Excel export wordt gemaakt…",
        en: "Creating the Excel export…",
    },
    /** remake — checkbox_exportPerGCCoop */
    "export.perMember": {
        nl: "Exporteer apart voor elke aansluiting in de groep",
        en: "Export separately for every connection in the group",
    },
    "export.perMember.needsEngine": {
        nl: "Alleen met een draaiende engine: het jaarprofiel van elke aansluiting wordt bij het downloaden opgehaald.",
        en: "Only with a running engine: each connection’s year profile is fetched when you download.",
    },
    "export.busyMember": {
        nl: "Blad {done} van {total} wordt opgehaald…",
        en: "Fetching sheet {done} of {total}…",
    },
    "export.nothingPicked": {
        nl: "Kies minstens één profiel om te exporteren.",
        en: "Pick at least one profile to export.",
    },
    "export.failed": {
        nl: "Het exportbestand kon niet gemaakt worden.",
        en: "The export file could not be created.",
    },
    /** remake — the sheet's first column (f_createExport) */
    "export.column.date": {
        nl: "Datum",
        en: "Date",
    },
    /** remake — f_getProfileTypeName's "Netto " branch */
    "export.column.net": {
        nl: "Netto {label} profiel [{unit}]",
        en: "Net {label} profile [{unit}]",
    },
    /** remake — f_getProfileTypeName's "Dag gemiddeld " branch */
    "export.column.daily": {
        nl: "Dag gemiddeld {label} profiel [{unit}]",
        en: "Daily average {label} profile [{unit}]",
    },
    /** remake — f_getEnergyDataExportMap's object names */
    "export.sheet.area": {
        nl: "Totaal van gebied",
        en: "Area total",
    },
    "export.sheet.coop": {
        nl: "Totaal van groep aansluitingen",
        en: "Connection group total",
    },
    /** lux2 — the remake wrote "<ownerID>, <address>"; this payload has neither */
    "export.sheet.connection": {
        nl: "Aansluiting {id}",
        en: "Connection {id}",
    },
    /** remake — f_getGridNodeExportMap */
    "export.sheet.node": {
        nl: "Trafo {id}",
        en: "Transformer {id}",
    },
    "results.balans.perQuarter": {
        nl: "Per kwartier (35.040 stappen).",
        en: "Per quarter-hour (35,040 steps).",
    },
    "results.balans.perMonth": {
        nl: "Per maand (MWh):",
        en: "Per month (MWh):",
    },
    "results.key.belowZero": {
        nl: "Onder nul = teruglevering",
        en: "Below zero = feed-in",
    },
    "results.key.aboveZero": {
        nl: "boven nul = afname",
        en: "above zero = offtake",
    },
    "results.key.feedin": {
        nl: "teruglevering",
        en: "feed-in",
    },
    "results.key.offtake": {
        nl: "afname",
        en: "offtake",
    },
    "results.key.vs": {
        nl: "vs.",
        en: "vs.",
    },
    "results.prof.viewName": {
        nl: 'de weergave "{label}"',
        en: 'the view "{label}"',
    },
    "results.tot.splitName": {
        nl: 'de splitsing "{label}"',
        en: 'the split "{label}"',
    },
    "results.prof.summerDay": {
        nl: "Zomerweek, dag {n} — netto balans per kwartier",
        en: "Summer week, day {n} — net balance per quarter-hour",
    },
    "results.prof.winterDay": {
        nl: "Winterweek, dag {n} — netto balans per kwartier",
        en: "Winter week, day {n} — net balance per quarter-hour",
    },
    "results.prof.weekWinter": {
        nl: "winterweek (hoogste afname)",
        en: "winter week (highest offtake)",
    },
    "results.prof.weekSummerFeedin": {
        nl: "zomerweek (hoogste invoeding)",
        en: "summer week (highest feed-in)",
    },
    "results.prof.weekSummerLowest": {
        nl: "zomerweek (laagste afname)",
        en: "summer week (lowest offtake)",
    },
    "results.prof.netDayCaption": {
        nl: "Netto elektriciteitsbalans — {week}, dag {n}, per kwartier",
        en: "Net electricity balance — {week}, day {n}, per quarter-hour",
    },
    "results.prof.netYearCaption": {
        nl: "Netto elektriciteitsbalans over het jaar, per kwartier.",
        en: "Net electricity balance over the year, per quarter-hour.",
    },
    "results.prof.summerDayPC": {
        nl: "Zomerweek, dag {n} — productie (—) vs. verbruik (- -).",
        en: "Summer week, day {n} — production (—) vs. consumption (- -).",
    },
    "results.prof.winterDayPC": {
        nl: "Winterweek, dag {n} — productie (—) vs. verbruik (- -).",
        en: "Winter week, day {n} — production (—) vs. consumption (- -).",
    },
    "results.prof.dayName": {
        nl: "{week}, dag {n}",
        en: "{week}, day {n}",
    },
    "results.prof.consumptionCaption": {
        nl: "Consumptie — {what}, per kwartier (streeplijn).",
        en: "Consumption — {what}, per quarter-hour (dashed line).",
    },
    "results.prof.productionCaption": {
        nl: "Productie — {what}, per kwartier (doorgetrokken lijn).",
        en: "Production — {what}, per quarter-hour (solid line).",
    },
    "results.apparaten.emptyTitle": {
        nl: "Geen apparaat-uitsplitsing voor dit scenario.",
        en: "No device breakdown for this scenario.",
    },
    "results.apparaten.emptyNote": {
        nl: "Er zijn geen actieve elektrische apparaatstromen om uit te splitsen (of dit is een oudere engine-snapshot zonder apparaatgegevens).",
        en: "There are no active electrical device flows to break down (or this is an older engine snapshot without device data).",
    },
    "results.apparaten.caption1": {
        nl: "Jaartotaal per apparaat (MWh):",
        en: "Year total per device (MWh):",
    },
    "results.apparaten.caption2": {
        nl: "en",
        en: "and",
    },
    "results.apparaten.caption3": {
        nl: ", uitgesplitst uit de elektriciteitsstromen.",
        en: ", broken out of the electricity flows.",
    },
    "results.tot.legendEmpty": {
        nl: "geen {dir} voor deze drager",
        en: "no {dir} for this carrier",
    },
    "results.tot.hours": {
        nl: "{n} uur",
        en: "{n} hours",
    },
    "results.tot.shareNote": {
        nl: "Elektriciteit; de percentages zijn het aandeel van de jaarimport resp. -export.",
        en: "Electricity; the percentages are the share of the year import and year export respectively.",
    },
    "results.tot.checkPrefix": {
        nl: "Controle: de groepen samen dekken",
        en: "Check: the groups together cover",
    },
    "results.tot.checkImport": {
        nl: "{pct} % van de jaarimport",
        en: "{pct} % of the year import",
    },
    "results.tot.checkExport": {
        nl: "{pct} % van de jaarexport",
        en: "{pct} % of the year export",
    },
    "results.tot.checkAnd": {
        nl: "en",
        en: "and",
    },
    "results.tot.noExport": {
        nl: "Dit gebied exporteert dit jaar geen elektriciteit.",
        en: "This area exports no electricity this year.",
    },
    "results.tot.tableSameYear": {
        nl: "Per aansluiting, over hetzelfde jaar:",
        en: "Per grid connection, over the same year:",
    },
    "results.tot.tableWholeYear": {
        nl: "Per aansluiting, over het hele jaar (deze tabel splitst niet):",
        en: "Per grid connection, over the whole year (this table does not split):",
    },
    "results.gc.filterPlaceholder": {
        nl: "Filter op naam of type…",
        en: "Filter by name or type…",
    },
    "results.gc.filterLabel": {
        nl: "Filter aansluitingen",
        en: "Filter grid connections",
    },
    "results.gc.col.produced": {
        nl: "Geprod.",
        en: "Prod.",
    },
    "results.gc.col.type": {
        nl: "Type",
        en: "Type",
    },
    "results.gc.col.productionMWh": {
        nl: "Productie (MWh)",
        en: "Production (MWh)",
    },
    "results.gc.col.consumptionMWh": {
        nl: "Verbruik (MWh)",
        en: "Consumption (MWh)",
    },
    "results.gc.col.importMWh": {
        nl: "Import (MWh)",
        en: "Import (MWh)",
    },
    "results.gc.col.exportMWh": {
        nl: "Export (MWh)",
        en: "Export (MWh)",
    },
    "results.gc.col.peakFeedinKW": {
        nl: "Piek teruglevering (kW)",
        en: "Peak feed-in (kW)",
    },
    "results.gc.col.peakDeliveryKW": {
        nl: "Piek afname (kW)",
        en: "Peak offtake (kW)",
    },
    "results.gc.noRows": {
        nl: "Geen aansluitingen voor “{q}”.",
        en: "No grid connections for “{q}”.",
    },
    "results.sankey.caption1": {
        nl: "Jaarstromen (MWh):",
        en: "Year flows (MWh):",
    },
    "results.sankey.caption2": {
        nl: "→ verbruik (zelfconsumptie), import per drager → verbruik, en",
        en: "→ consumption (self-consumption), import per carrier → consumption, and",
    },
    "results.net.wholeArea": {
        nl: "het hele gebied",
        en: "the whole area",
    },
    "results.net.sortedCaption": {
        nl: "Gesorteerd van piekafname (links) naar piekteruglevering (rechts).",
        en: "Sorted from peak offtake (left) to peak feed-in (right).",
    },
    "results.net.maxOfftake": {
        nl: "Max. afname",
        en: "Max. offtake",
    },
    "results.net.maxDelivery": {
        nl: "Max levering",
        en: "Max delivery",
    },
    "results.bat.emptyTitle": {
        nl: "Geen batterijcapaciteit in dit scenario.",
        en: "No battery capacity in this scenario.",
    },
    "results.bat.emptyNote": {
        nl: "Kies een scenario met batterijen (bv. “2030: Oplossing” of “Buurtbatterij”) om laadtoestand, cycli en levensduur te zien.",
        en: "Pick a scenario with batteries (e.g. “2030: Solution” or “Neighbourhood battery”) to see state of charge, cycles and lifetime.",
    },
    "results.bat.capacity": {
        nl: "Batterijcapaciteit",
        en: "Battery capacity",
    },
    "results.bat.cycles": {
        nl: "Cycli",
        en: "Cycles",
    },
    "results.bat.overYear": {
        nl: "over het jaar",
        en: "over the year",
    },
    "results.bat.inSummerPeakWeek": {
        nl: "in de zomerpiekweek",
        en: "in the summer peak week",
    },
    "results.bat.inWinterPeakWeek": {
        nl: "in de winterpiekweek",
        en: "in the winter peak week",
    },
    "results.bat.lifetimeContext": {
        nl: "rainflow-schatting (li-ion)",
        en: "rainflow estimate (li-ion)",
    },
    "results.bat.socCaption": {
        nl: "Laadtoestand (SOC) van alle batterijen samen, over het jaar.",
        en: "State of charge (SOC) of all batteries together, over the year.",
    },
    "results.bat.fixedWeek": {
        nl: "Vaste representatieve week.",
        en: "Fixed representative week.",
    },
    "results.bat.periodGroup": {
        nl: "Periode batterijen",
        en: "Battery period",
    },
    "results.bat.weekLoadCaption": {
        nl: "Netto belasting net in dezelfde week, met de capaciteitsgrens (gestreept = geschat).",
        en: "Net grid load in the same week, with the capacity limit (dashed = estimated).",
    },
    "results.bat.yearLoadNote": {
        nl: "De netto jaarbelasting staat in de kaart “Netto elektriciteitsbalans (jaar)”.",
        en: "The net year load is on the card “Net electricity balance (year)”.",
    },
    "results.co2.emptyTitle": {
        nl: "Geen actieve energiedragers met import in dit scenario.",
        en: "No active energy carriers with import in this scenario.",
    },
    "results.co2.kpiLabel": {
        nl: "CO₂-uitstoot",
        en: "CO₂ emissions",
    },
    "results.co2.carrierGroup": {
        nl: "Energiedrager",
        en: "Energy carrier",
    },
    "results.co2.showPie": {
        nl: "Totaal verdeling",
        en: "Total distribution",
    },
    "results.co2.showMonthly": {
        nl: "Maandelijkse verdeling",
        en: "Monthly distribution",
    },
    "results.co2.noData": {
        nl: "Geen CO2-gegevens in deze payload (oudere engine-snapshot).",
        en: "No CO2 data in this payload (older engine snapshot).",
    },
    "results.costs.noCarrierData": {
        nl: "Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve dragers).",
        en: "No cost data in this payload (older engine snapshot or no active carriers).",
    },
    "results.costs.noAssetData": {
        nl: "Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve assets).",
        en: "No cost data in this payload (older engine snapshot or no active assets).",
    },
    "results.costs.importCosts": {
        nl: "Importkosten",
        en: "Import costs",
    },
    "results.costs.importContext": {
        nl: "incl. energiebelasting + btw",
        en: "incl. energy tax + VAT",
    },
    "results.costs.exportRevenue": {
        nl: "Exportopbrengst",
        en: "Export revenue",
    },
    "results.costs.exportContext": {
        nl: "excl. belasting/btw",
        en: "excl. tax/VAT",
    },
    "results.costs.netEnergy": {
        nl: "Netto energiekosten",
        en: "Net energy costs",
    },
    "results.costs.netContext": {
        nl: "import − export, per jaar",
        en: "import − export, per year",
    },
    "results.costs.carrierGroup": {
        nl: "Energiedrager kosten",
        en: "Energy carrier costs",
    },
    "results.costs.monthlyCaption": {
        nl: "Per maand: importkosten en exportopbrengst (staafjes, linkeras) en de netto energiekosten (lijn, rechteras).",
        en: "Per month: import costs and export revenue (bars, left axis) and the net energy costs (line, right axis).",
    },
    "results.capex.configure": {
        nl: "Klik hier om de CAPEX en OPEX berekening te configureren",
        en: "Click here to configure the CAPEX and OPEX calculation",
    },
    "results.capex.filterNote": {
        nl: "{on} van de {total} assets van deze doorrekening {verb} mee in het totaal; {off} {verb2} uitgevinkt in het configuratiescherm.",
        en: "{on} of the {total} assets of this run {verb} towards the total; {off} {verb2} unticked in the configuration dialog.",
    },
    "results.capex.verbCounts": {
        nl: "telt",
        en: "counts",
    },
    "results.capex.verbCountsPlural": {
        nl: "tellen",
        en: "count",
    },
    "results.capex.verbStands": {
        nl: "staat",
        en: "is",
    },
    "results.capex.verbStandsPlural": {
        nl: "staan",
        en: "are",
    },
    "results.capex.assetGroup": {
        nl: "Asset-type",
        en: "Asset type",
    },
    "results.capex.lifetime": {
        nl: "Geschatte levensduur",
        en: "Estimated lifetime",
    },
    "results.capex.lifetimeTotal": {
        nl: "vast 20 jaar voor het totaal",
        en: "fixed 20 years for the total",
    },
    "results.capex.lifetimeCatalogue": {
        nl: "catalogus per asset-type",
        en: "catalogue per asset type",
    },
    "results.capex.overLifetime": {
        nl: "{eur} over de levensduur",
        en: "{eur} over the lifetime",
    },
    "results.unit.year": {
        nl: "jaar",
        en: "years",
    },
    "results.unit.perYear": {
        nl: "/jaar",
        en: "/year",
    },
    "results.gto.empty": {
        nl: "Geen GTO-blok in deze payload (oudere engine-snapshot).",
        en: "No GTO block in this payload (older engine snapshot).",
    },
    "results.gto.delivery": {
        nl: "GTO afname",
        en: "GTO offtake",
    },
    "results.gto.deliveryContext": {
        nl: "groepsopgave uit de duurkromme",
        en: "group requirement from the load-duration curve",
    },
    "results.gto.members": {
        nl: "{n} aansluitingen",
        en: "{n} grid connections",
    },
    "results.gto.saving": {
        nl: "Winst door gelijktijdigheid",
        en: "Gain from coincidence",
    },
    "results.gto.savingContext": {
        nl: "{pct} % minder dan de som van de losse pieken",
        en: "{pct} % less than the sum of the individual peaks",
    },
    "results.gelijk.empty": {
        nl: "Geen gelijktijdigheid-blok in deze payload (oudere engine-snapshot).",
        en: "No coincidence block in this payload (older engine snapshot).",
    },
    "results.gelijk.note": {
        nl: "Klantlevering is hier getrouw 0: de engine vult die teller alleen in het live-stappad, nooit in de jaarloop (EnergyCoop.java:793). Dat is bewaard gedrag van de bron, geen ontbrekende meting.",
        en: "Customer delivery is faithfully 0 here: the engine only fills that counter on the live step path, never in the year loop (EnergyCoop.java:793). That is preserved source behaviour, not a missing measurement.",
    },
    "results.gelijk.battery": {
        nl: "Er is een batterij actief in dit scenario.",
        en: "A battery is active in this scenario.",
    },
    "results.conn.noTariffsTitle": {
        nl: "Geen nettarieven voor de netbeheerder van dit gebied.",
        en: "No grid tariffs for the grid operator of this area.",
    },
    "results.conn.noTariffsNote": {
        nl: "Het tariefblad bestaat alleen voor ENEXIS (bedrijventerrein); voor deze netbeheerder wordt de grafiek — net als in het origineel — niet ondersteund.",
        en: "The tariff sheet exists only for ENEXIS (business park); for this grid operator the chart is — just as in the original — not supported.",
    },
    "results.conn.needGcTitle": {
        nl: "Deze grafiek is alleen beschikbaar voor: één aansluiting.",
        en: "This chart is available only for: one grid connection.",
    },
    "results.conn.needGcNote": {
        nl: "Klik een pand/aansluiting op de kaart om de {what} ervan te zien.",
        en: "Click a building/connection on the map to see its {what}.",
    },
    "results.conn.whatTotal": {
        nl: "totale kosten",
        en: "total costs",
    },
    "results.conn.whatConnection": {
        nl: "aansluitkosten",
        en: "connection costs",
    },
    "results.conn.notAGc": {
        nl: "“{id}” is geen aansluiting met engine-resultaten (pand zonder eigen aansluiting). Kies een ander pand op de kaart.",
        en: "“{id}” is not a grid connection with engine results (a building without its own connection). Pick another building on the map.",
    },
    "results.conn.loading": {
        nl: "Kosten voor “{id}” laden…",
        en: "Loading costs for “{id}”…",
    },
    "results.conn.loadError": {
        nl: "Kon de aansluitingsdetails niet laden ({err}).",
        en: "Could not load the connection details ({err}).",
    },
    "results.conn.noResults": {
        nl: "Geen kostenresultaten voor “{id}” (inactieve aansluiting of geen elektriciteitsbalans).",
        en: "No cost results for “{id}” (inactive connection or no electricity balance).",
    },
    "results.conn.gcLabel": {
        nl: "Aansluiting:",
        en: "Grid connection:",
    },
    "results.conn.physical": {
        nl: "Fysieke aansluiting",
        en: "Physical connection",
    },
    "results.conn.fixedContract": {
        nl: "Vast contract",
        en: "Fixed contract",
    },
    "results.conn.transport": {
        nl: "Transport",
        en: "Transport",
    },
    "results.conn.monthlyPeaks": {
        nl: "Maandpieken",
        en: "Monthly peaks",
    },

    // --- Netbelasting heatmap — scale pills, provenance lines, legend bands ------------------
    "heat.scale.max": {
        nl: "Max waarde",
        en: "Max value",
    },
    "heat.scale.netcap": {
        nl: "Netcapaciteit",
        en: "Grid capacity",
    },
    "heat.scale.huis": {
        nl: "5 kW huis",
        en: "5 kW home",
    },
    "heat.prov.huis": {
        nl: "100 % = 5 kW, de aansluiting van één huis. Vaste waarde uit de bron (f_makeHeatmapTrafo r.588), geen meting.",
        en: "100 % = 5 kW, the connection of a single home. A fixed value from the source (f_makeHeatmapTrafo r.588), not a measurement.",
    },
    "heat.blocked.netcap": {
        nl: "De engine geeft voor deze selectie geen gecontracteerde afnamecapaciteit, en zonder die noemer is er geen schaal. Er wordt geen getal aangenomen om het raster te kunnen vullen.",
        en: "The engine gives no contracted offtake capacity for this selection, and without that denominator there is no scale. No number is assumed just to fill the grid.",
    },
    "heat.prov.netcapKnown": {
        nl: "100 % = {cap} gecontracteerde afnamecapaciteit, zoals de engine die voor deze selectie meldt.",
        en: "100 % = {cap} contracted offtake capacity, as the engine reports it for this selection.",
    },
    "heat.prov.netcapEstimated": {
        nl: "100 % = {cap} gecontracteerde afnamecapaciteit. De engine markeert dit getal als NIET gemeten (deliveryCapacityKnown = false): het is een aanname, en de vakjes erven die onzekerheid.",
        en: "100 % = {cap} contracted offtake capacity. The engine marks this number as NOT measured (deliveryCapacityKnown = false): it is an assumption, and the cells inherit that uncertainty.",
    },
    "heat.how.fromCurve": {
        nl: "de piekafname en piekteruglevering van de belastingduurkromme, precies de twee getallen waar het origineel deze schaal ook uit haalt",
        en: "the peak offtake and peak feed-in of the load-duration curve, exactly the two numbers the original takes this scale from as well",
    },
    "heat.how.fromGrid": {
        nl: "de grootste absolute waarde in het raster zelf (netLoad ontbreekt in deze payload)",
        en: "the largest absolute value in the grid itself (netLoad is missing from this payload)",
    },
    "heat.blocked.allZero": {
        nl: "De reeks is overal nul, dus er is geen grootste waarde om op te schalen.",
        en: "The series is zero everywhere, so there is no largest value to scale to.",
    },
    "heat.prov.max": {
        nl: "100 % = {ref}, {how}.",
        en: "100 % = {ref}, {how}.",
    },
    "heat.band.deliveryOver": {
        nl: "afname boven de schaal (verzadigd)",
        en: "offtake above the scale (saturated)",
    },
    "heat.band.deliveryJustUnder": {
        nl: "afname vlak onder de schaal",
        en: "offtake just under the scale",
    },
    "heat.band.deliveryOverHalf": {
        nl: "afname, ruim de helft",
        en: "offtake, well over half",
    },
    "heat.band.deliveryToHalf": {
        nl: "afname, tot de helft",
        en: "offtake, up to half",
    },
    "heat.band.feedinToHalf": {
        nl: "teruglevering, tot de helft",
        en: "feed-in, up to half",
    },
    "heat.band.feedinOverHalf": {
        nl: "teruglevering, ruim de helft",
        en: "feed-in, well over half",
    },
    "heat.band.feedinJustUnder": {
        nl: "teruglevering vlak onder de schaal",
        en: "feed-in just under the scale",
    },
    "heat.band.feedinOver": {
        nl: "teruglevering boven de schaal (verzadigd)",
        en: "feed-in above the scale (saturated)",
    },
    "heat.samples": {
        nl: "{used} van {expected} kwartieren",
        en: "{used} of {expected} quarter-hours",
    },
    "heat.tooltipWhen": {
        nl: "{month}, {from}–{to} uur",
        en: "{month}, {from}–{to} h",
    },
    "heat.viewing": {
        nl: "Je bekijkt nu resultaten van:",
        en: "You are now viewing results for:",
    },
    "heat.scaleGroup": {
        nl: "Schaal van de heatmap",
        en: "Heatmap scale",
    },
    "heat.blockedTitle": {
        nl: "Deze selectie heeft geen kwartierreeks over het jaar, en zonder die reeks is er geen raster te vullen.",
        en: "This selection has no quarter-hour series over the year, and without that series there is no grid to fill.",
    },
    "heat.blockedNote": {
        nl: "Het gebied als geheel heeft hem wel ({field}, 35.040 punten); per losse aansluiting levert de engine alleen belastingduurkrommes — en die zijn gesorteerd op grootte, dus de maand en het uur zijn er niet meer uit te halen.",
        en: "The area as a whole does have it ({field}, 35,040 points); per individual connection the engine delivers only load-duration curves — and those are sorted by size, so the month and the hour can no longer be recovered from them.",
    },
    "heat.numbersInCells": {
        nl: "Getallen in de vakjes",
        en: "Numbers in the cells",
    },
    "heat.tooNarrow": {
        nl: "te smal — houd de muis op een vakje",
        en: "too narrow — hover a cell",
    },
    "heat.whatCellsMean": {
        nl: "Wat de vakjes betekenen",
        en: "What the cells mean",
    },
    "heat.signNote": {
        nl: "Elk vakje draagt zijn teken: {plus} is afname van het net, {minus} is teruglevering aan het net.",
        en: "Every cell carries its sign: {plus} is offtake from the grid, {minus} is feed-in to the grid.",
    },
    "heat.colourNote": {
        nl: 'Hoe voller de kleur, hoe groter de waarde; wit is bijna niets. Zet "{toggle}" aan voor de waarde zelf, of houd de muis op een vakje voor het precieze getal.',
        en: 'The fuller the colour, the larger the value; white is next to nothing. Switch "{toggle}" on for the value itself, or hover a cell for the exact number.',
    },
    "heat.strongestFeedin": {
        nl: "Sterkste teruglevering:",
        en: "Strongest feed-in:",
    },
    "heat.strongestOfftake": {
        nl: "Sterkste afname:",
        en: "Strongest offtake:",
    },
    "heat.methodNote": {
        nl: "Een vakje is het {strongest} in dat maand-uur-vak, uit de netto jaarreeks van de engine ({field}; februari telt 28 dagen, net als in de bron). Het origineel neemt hier het sterkste {single} elektrische apparaatkwartier in plaats van de netto waarde; die reeksen per apparaat staan niet in {results}, alleen hun jaartotalen. Zelfde vakjes en zelfde regel, andere grootheid — en de schaalgrens hierboven komt uit dezelfde netto reeks als in het origineel.",
        en: "A cell is the {strongest} in that month-hour box, from the engine's net year series ({field}; February counts 28 days, just as in the source). The original takes the strongest {single} electrical device quarter-hour here instead of the net value; those per-device series are not in {results}, only their year totals. Same cells and same rule, a different quantity — and the scale limit above comes from the same net series as in the original.",
    },
    "heat.strongestQuarter": {
        nl: "sterkste kwartier",
        en: "strongest quarter-hour",
    },
    "heat.single": {
        nl: "losse",
        en: "individual",
    },
    "heat.tooltipValue": {
        nl: "{word}: <b>{kW} kW</b>",
        en: "{word}: <b>{kW} kW</b>",
    },

    // --- Chart registry — panel titles and one-line notes (master was lib/results.ts) ---------
    "results.chartTitle.kpiSummary": {
        nl: "Kengetallen",
        en: "Key figures",
    },
    "results.chartTitle.profielen": {
        nl: "Profielen (zomer- & winterweek)",
        en: "Profiles (summer & winter week)",
    },
    "results.chartTitle.aansluitingen": {
        nl: "Totalen per aansluiting",
        en: "Totals per grid connection",
    },
    "results.chartTitle.netbelasting": {
        nl: "Netbelasting",
        en: "Grid load",
    },
    "results.chartTitle.sankey": {
        nl: "Energiestromen (Sankey)",
        en: "Energy flows (Sankey)",
    },
    "results.chartTitle.batteries": {
        nl: "Batterijen",
        en: "Batteries",
    },
    "results.chartTitle.balans": {
        nl: "Netto elektriciteitsbalans (jaar)",
        en: "Net electricity balance (year)",
    },
    "results.chartTitle.apparaten": {
        nl: "Apparaten",
        en: "Devices",
    },
    "results.chartTitle.gto": {
        nl: "GTO — groepstransportopgave",
        en: "GTO — group transport requirement",
    },
    "results.chartTitle.gelijktijdigheid": {
        nl: "Gelijktijdigheid",
        en: "Coincidence",
    },
    "results.chartTitle.capexOpex": {
        nl: "CAPEX & OPEX",
        en: "CAPEX & OPEX",
    },
    "results.chartTitle.connectionCosts": {
        nl: "Aansluitkosten",
        en: "Connection costs",
    },
    "results.chartTitle.energyCosts": {
        nl: "Energiekosten",
        en: "Energy costs",
    },
    "results.chartTitle.totalCosts": {
        nl: "Totale kosten",
        en: "Total costs",
    },
    "results.chartTitle.co2": {
        nl: "CO₂-uitstoot",
        en: "CO₂ emissions",
    },
    "results.chartNote.kpiSummary": {
        nl: "Productie, verbruik, import/export, zelfconsumptie/-voorziening en de balanssluiting.",
        en: "Production, consumption, import/export, self-consumption/self-sufficiency and the balance closure.",
    },
    "results.chartNote.profielen": {
        nl: "Productie vs. verbruik over een representatieve zomer- en winterweek.",
        en: "Production vs. consumption over a representative summer and winter week.",
    },
    "results.chartNote.aansluitingen": {
        nl: "Per grid-aansluiting: productie, verbruik, import/export en pieken.",
        en: "Per grid connection: production, consumption, import/export and peaks.",
    },
    "results.chartNote.netbelasting": {
        nl: "Belastingduurkromme van het gebied (jaar/seizoen/dag-nacht/week) met de gecontracteerde capaciteitsgrens.",
        en: "Load-duration curve of the area (year/season/day-night/week) with the contracted capacity limit.",
    },
    "results.chartNote.sankey": {
        nl: "Sankey van bron naar verbruik per drager: zelfconsumptie, import per drager en export.",
        en: "Sankey from source to consumption per carrier: self-consumption, import per carrier and export.",
    },
    "results.chartNote.batteries": {
        nl: "Laadtoestand (SOC) over jaar en piekweken, met capaciteit, laadcycli en geschatte levensduur. Leeg zonder batterijen in het scenario.",
        en: "State of charge (SOC) over the year and the peak weeks, with capacity, charge cycles and estimated lifetime. Empty without batteries in the scenario.",
    },
    "results.chartNote.balans": {
        nl: "Per kwartier over het jaar: teruglevering (onder nul) vs. afname (boven nul).",
        en: "Per quarter-hour over the year: feed-in (below zero) vs. offtake (above zero).",
    },
    "results.chartNote.apparaten": {
        nl: "Per apparaat het jaartotaal (MWh): verbruik en opwek/teruglevering, uitgesplitst uit de elektriciteitsstromen.",
        en: "The year total per device (MWh): consumption and generation/feed-in, broken out of the electricity flows.",
    },
    "results.chartNote.gto": {
        nl: "Hoeveel transportcapaciteit het gebied als ÉÉN groep nodig heeft (GTO), naast de som van de losse pieken, de gelijktijdige piek en de gecontracteerde capaciteit — voor afname en teruglevering.",
        en: "How much transport capacity the area needs as ONE group (GTO), next to the sum of the individual peaks, the coincident peak and the contracted capacity — for offtake and feed-in.",
    },
    "results.chartNote.gelijktijdigheid": {
        nl: "Elektriciteitsbalans over het jaar: opwek, import en export naast elkaar — hoeveel van de opwek gelijktijdig in het gebied zelf terechtkomt en hoeveel het net op gaat.",
        en: "Electricity balance over the year: generation, import and export side by side — how much of the generation lands inside the area at the same moment and how much goes onto the grid.",
    },
    "results.chartNote.capexOpex": {
        nl: "Investerings- en exploitatiekosten per jaar en over de levensduur, per asset-type of als totaal.",
        en: "Investment and operating costs per year and over the lifetime, per asset type or as a total.",
    },
    "results.chartNote.connectionCosts": {
        nl: "Nettarieven per aansluiting (fysiek, contract, transport, maandpiek) — alleen per individuele aansluiting, en alleen met een netbeheerder-tariefblad (ENEXIS).",
        en: "Grid tariffs per connection (physical, contract, transport, monthly peak) — only per individual connection, and only with a grid-operator tariff sheet (ENEXIS).",
    },
    "results.chartNote.energyCosts": {
        nl: "Importkosten, exportopbrengst en netto energiekosten per maand en per drager (day-ahead-prijs, energiebelasting-staffel en btw).",
        en: "Import costs, export revenue and net energy costs per month and per carrier (day-ahead price, energy-tax brackets and VAT).",
    },
    "results.chartNote.totalCosts": {
        nl: "Som van energiekosten, aansluitkosten en CAPEX & OPEX per jaar — alleen per individuele aansluiting.",
        en: "Sum of energy costs, connection costs and CAPEX & OPEX per year — only per individual connection.",
    },
    "results.chartNote.co2": {
        nl: "CO₂ door energie-import: per maand en per drager (elektriciteit via het uurlijkse emissieprofiel, overige dragers via de life-cycle-factoren).",
        en: "CO₂ from energy import: per month and per carrier (electricity via the hourly emission profile, other carriers via the life-cycle factors).",
    },

    // --- The grid-node types, named ---------------------------------------------------------
    // All that is left of the per-scope detail panel's rows (issue #149): the results column now draws every
    // scope, a transformer included, so the only words that panel owned and still needed are the names of the
    // grid layers. The payload carries the CODE; `resultsUi.nodeTypeName` turns it into one of these, and the
    // scope band above the charts prints it in front of the node's id.
    "scope.nodeType.LVLV": {
        nl: "LS-knooppunt",
        en: "LV node",
    },
    "scope.nodeType.MVLV": {
        nl: "MS/LS-transformator",
        en: "MV/LV transformer",
    },
    "scope.nodeType.MVMV": {
        nl: "MS-verdeelstation",
        en: "MV distribution station",
    },
    "scope.nodeType.HVMV": {
        nl: "HS/MS-onderstation",
        en: "HV/MV substation",
    },
    "scope.nodeType.HVHV": {
        nl: "HS-koppelstation",
        en: "HV interconnection station",
    },
    "scope.nodeType.HT": {
        nl: "Warmtenet-knooppunt",
        en: "District-heating node",
    },
    "scope.nodeType.fallback": {
        nl: "Trafo/station",
        en: "Transformer/station",
    },

    // --- Company portal — rails, trip configurator, result panels ----------------------------
    "company.stack.heat": {
        nl: "Warmte",
        en: "Heat",
    },
    "company.stack.electricity": {
        nl: "Elektriciteit",
        en: "Electricity",
    },
    "company.stack.transport": {
        nl: "Transport",
        en: "Transport",
    },
    "company.stack.connection": {
        nl: "Aansluiting",
        en: "Connection",
    },
    "company.module.connection": {
        nl: "Geselecteerde aansluiting",
        en: "Selected connection",
    },

    // The chart board of the Bedrijfsportaal (issue #197). Every icon-only button on a card has two rows: the
    // short one for the tooltip, and an `…Aria` one that names the chart it acts on, because a screen reader
    // walking eight cards hears "Naar links" eight times otherwise.
    "board.add": {
        nl: "Grafiek toevoegen",
        en: "Add a chart",
    },
    "board.remove": {
        nl: "Grafiek verwijderen",
        en: "Remove chart",
    },
    "board.removeAria": {
        nl: "{title} van het bord halen",
        en: "Take {title} off the board",
    },
    "board.widen": {
        nl: "Verbreden",
        en: "Widen",
    },
    "board.widenAria": {
        nl: "{title} verbreden tot twee kolommen",
        en: "Widen {title} to two columns",
    },
    "board.narrow": {
        nl: "Minimaliseren",
        en: "Minimise",
    },
    "board.narrowAria": {
        nl: "{title} terug naar één kolom",
        en: "Put {title} back to one column",
    },
    "board.moveLeft": {
        nl: "Naar links",
        en: "Move left",
    },
    "board.moveLeftAria": {
        nl: "{title} naar links verplaatsen",
        en: "Move {title} left",
    },
    "board.moveRight": {
        nl: "Naar rechts",
        en: "Move right",
    },
    "board.moveRightAria": {
        nl: "{title} naar rechts verplaatsen",
        en: "Move {title} right",
    },
    "board.drag": {
        nl: "Versleep om te herschikken",
        en: "Drag to rearrange",
    },
    "board.dragAria": {
        nl: "{title} verslepen om te herschikken",
        en: "Drag {title} to rearrange",
    },
    "board.cardAria": {
        nl: "{title}, grafiek {i} van {n}",
        en: "{title}, chart {i} of {n}",
    },
    "board.addClose": {
        nl: "Sluiten",
        en: "Close",
    },
    "board.addConfirm": {
        nl: "Toevoegen",
        en: "Add",
    },
    "board.addHint": {
        nl: "Stel soort, grafiek, drager en periode in en druk op Toevoegen: dan komt de grafiek op het bord.",
        en: "Set kind, chart, carrier and period, then press Add: the chart lands on the board.",
    },
    "board.empty": {
        nl: "Nog geen grafieken op het bord. Voeg er een toe met “Grafiek toevoegen”.",
        en: "No charts on the board yet. Add one with “Add a chart”.",
    },
    "board.region": {
        nl: "Grafiekbord",
        en: "Chart board",
    },
    "company.vehicles.cars": {
        nl: "Auto's",
        en: "Cars",
    },
    "company.vehicles.vans": {
        nl: "Busjes",
        en: "Vans",
    },
    "company.vehicles.trucks": {
        nl: "Trucks",
        en: "Trucks",
    },
    "company.cap.known": {
        nl: "Bekend",
        en: "Known",
    },
    "company.cap.unknown": {
        nl: "Onbekend",
        en: "Unknown",
    },
    "company.cap.aria": {
        nl: "Aansluitings capaciteit",
        en: "Connection capacity",
    },
    "company.cap.colType": {
        nl: "Aansluitings capaciteit type",
        en: "Connection capacity type",
    },
    "company.cap.colStatus": {
        nl: "Status",
        en: "Status",
    },
    "company.cap.colValue": {
        nl: "Capaciteit",
        en: "Capacity",
    },
    "company.trip.applied": {
        nl: "{n} voertuigen kregen dit weekpatroon.",
        en: "{n} vehicles were given this week pattern.",
    },
    "company.trip.reset": {
        nl: "{n} voertuigen terug op hun oorspronkelijke rijtijden.",
        en: "{n} vehicles back on their original driving times.",
    },
    "company.loadErrorNote": {
        nl: "Alleen in live-modus beschikbaar; “404” betekent dat de engine dit id niet kent.",
        en: "Available in live mode only; “404” means the engine does not know this id.",
    },
    "company.selectScenario": {
        nl: "Selecteer een scenario",
        en: "Select a scenario",
    },
    "company.customScenarioNote": {
        nl: "Voor deze aansluiting is geen preset beschikbaar: het projectbestand heeft er geen scenario-record voor.",
        en: "No preset is available for this grid connection: the project file has no scenario record for it.",
    },
    "company.trip.noVehicles": {
        nl: "Deze aansluiting heeft geen voertuigen van dit type",
        en: "This grid connection has no vehicles of this type",
    },
    "company.trip.configure": {
        nl: "Configureer rijtijden ({n})",
        en: "Configure driving times ({n})",
    },
    "company.trip.heading": {
        nl: "Wanneer zijn deze voertuigen onderweg?",
        en: "When are these vehicles on the road?",
    },
    "company.trip.explain": {
        nl: "Klik de uren aan; de weekafstand wordt gelijk over de aangeklikte uren verdeeld (dat is de rekenregel van de bron zelf).",
        en: "Click the hours; the week distance is spread evenly over the clicked hours (that is the source's own rule).",
    },
    "company.trip.perDay": {
        nl: "Verschil per dag",
        en: "Differentiate per day",
    },
    "company.trip.weekKm": {
        nl: "Weekafstand (km)",
        en: "Week distance (km)",
    },
    "company.trip.confirm": {
        nl: "Voltooi",
        en: "Finish",
    },
    "company.trip.cancel": {
        nl: "Annuleren",
        en: "Cancel",
    },
    "company.trip.zeroKm": {
        nl: "De bron weigert een weekafstand van 0 km — vul er een in.",
        en: "The source refuses a week distance of 0 km — fill one in.",
    },
    "company.day.mon": {
        nl: "ma",
        en: "Mon",
    },
    "company.day.tue": {
        nl: "di",
        en: "Tue",
    },
    "company.day.wed": {
        nl: "wo",
        en: "Wed",
    },
    "company.day.thu": {
        nl: "do",
        en: "Thu",
    },
    "company.day.fri": {
        nl: "vr",
        en: "Fri",
    },
    "company.day.sat": {
        nl: "za",
        en: "Sat",
    },
    "company.day.sun": {
        nl: "zo",
        en: "Sun",
    },
    "company.off": {
        nl: "uit",
        en: "off",
    },

    // --- Map — legend groups, layer names and the click read-out -----------------------------
    "map.attr.pdokGrey": {
        nl: "© PDOK / Kadaster — BRT achtergrondkaart",
        en: "© PDOK / Kadaster — BRT background map",
    },
    "map.attr.pdokAerial": {
        nl: "© PDOK / Beeldmateriaal Nederland — luchtfoto 25 cm",
        en: "© PDOK / Beeldmateriaal Nederland — aerial photo 25 cm",
    },
    "map.vclass.unknown": {
        nl: "onbekend/LV",
        en: "unknown/LV",
    },
    "map.legend.selectionMany": {
        nl: "Selectie (gekozen panden)",
        en: "Selection (chosen buildings)",
    },
    "map.legend.selectionOne": {
        nl: "Selectie (gekozen pand)",
        en: "Selection (chosen building)",
    },
    "map.legend.selectionNote": {
        nl: "Het gekozen object kleurt zelf: pand, trafo of stip. Het pand houdt daarbij zijn dikke omtrek — vorm, niet alleen kleur.",
        en: "The chosen object is coloured in: building, transformer or dot. A building also keeps its thick outline — shape, not colour alone.",
    },
    "map.legend.selectionRing": {
        nl: "Aansluitingen van het gekozen pand",
        en: "Grid connections of the chosen building",
    },
    "map.legend.selectionRingNote": {
        nl: "Een ring per adres, boven de kleur. De dikke, grote ring is het adres dat het paneel rechts toont.",
        en: "One ring per address, on top of the colour. The thick, larger ring is the address shown in the panel on the right.",
    },
    "map.legend.buildingOverlay": {
        nl: "Gebouw - kleur komt van de kaartlaag hierboven",
        en: "Building - the colour comes from the map layer above",
    },
    "map.legend.detailedCompany": {
        nl: "Gedetailleerd bedrijf",
        en: "Detailed company",
    },
    "map.legend.genericCompany": {
        nl: "Generiek bedrijf",
        en: "Generic company",
    },
    "map.legend.house": {
        nl: "Woning",
        en: "House",
    },
    "map.legend.mixedBuilding": {
        nl: "Woning en bedrijf",
        en: "House and company",
    },
    "map.legend.otherBuilding": {
        nl: "Overig gebouw",
        en: "Other building",
    },
    "map.legend.gcNoBuilding": {
        nl: "Aansluiting zonder pand",
        en: "Grid connection without a building",
    },
    "map.legend.trafoByType": {
        nl: "Trafo",
        en: "Transformer",
    },
    "map.legend.buildingsTitle": {
        nl: "GEBOUWEN & AANSLUITINGEN",
        en: "BUILDINGS & GRID CONNECTIONS",
    },
    "map.legend.netTitle": {
        nl: "ELEKTRICITEITSNET",
        en: "ELECTRICITY GRID",
    },
    "map.legend.mv10": {
        nl: "MS 10 kV",
        en: "MV 10 kV",
    },
    "map.legend.mv2030": {
        nl: "MS 20–30 kV",
        en: "MV 20–30 kV",
    },
    "map.legend.hv50150": {
        nl: "HV 50–150 kV",
        en: "HV 50–150 kV",
    },
    "map.legend.ehv220380": {
        nl: "EHV 220–380 kV",
        en: "EHV 220–380 kV",
    },
    "map.legend.bridgeEstimated": {
        nl: "brug (geschat)",
        en: "bridge (estimated)",
    },
    "map.legend.hvStation": {
        nl: "HV-station",
        en: "HV station",
    },
    "map.legend.mainStation": {
        nl: "Hoofdstation",
        en: "Main station",
    },
    "map.legend.lvTrafo": {
        nl: "LS-trafo (Netstation)",
        en: "LV transformer (distribution substation)",
    },
    "map.legend.congestionTitle": {
        nl: "TRANSPORTSCHAARSTE",
        en: "TRANSPORT SCARCITY",
    },
    "map.legend.congestionFeedin": {
        nl: "(opwek / ODN)",
        en: "(generation / ODN)",
    },
    "map.legend.congestionOfftake": {
        nl: "(afname / LDN)",
        en: "(offtake / LDN)",
    },
    "map.legend.ample": {
        nl: "ruim",
        en: "ample",
    },
    "map.legend.limited": {
        nl: "beperkt",
        en: "limited",
    },
    "map.legend.full": {
        nl: "vol",
        en: "full",
    },
    "map.legend.queue": {
        nl: "wachtrij / congestie",
        en: "queue / congestion",
    },
    "map.legend.outagesTitle": {
        nl: "STORINGEN",
        en: "OUTAGES",
    },
    "map.legend.outagesNote": {
        nl: "(12 mnd, PC4)",
        en: "(12 months, PC4)",
    },
    "map.legend.outages14": {
        nl: "1–4",
        en: "1–4",
    },
    "map.legend.outages59": {
        nl: "5–9",
        en: "5–9",
    },
    "map.legend.outages10": {
        nl: "10 of meer",
        en: "10 or more",
    },
    "map.legend.feedersTitle": {
        nl: "VERZORGINGSGEBIEDEN",
        en: "SUPPLY AREAS",
    },
    "map.legend.feederArea": {
        nl: "gebied · optelsom van de gekoppelde panden",
        en: "area · the sum of the linked buildings",
    },
    "map.legend.feederEstimated": {
        nl: "hiërarchie geschat (attach-brug)",
        en: "hierarchy estimated (attach bridge)",
    },
    "map.legend.chargersTitle": {
        nl: "LAADPALEN",
        en: "CHARGING POINTS",
    },
    "map.legend.publicCharger": {
        nl: "Publieke laadpaal",
        en: "Public charging point",
    },
    "map.level.lvTrafo": {
        nl: "LS-trafo",
        en: "LV transformer",
    },
    "map.level.mvStation": {
        nl: "MS-station",
        en: "MV station",
    },
    "map.level.hvStation": {
        nl: "HV-station",
        en: "HV station",
    },
    "map.readout.charger": {
        nl: "Laadpaal",
        en: "Charging point",
    },
    "map.readout.chargePoints": {
        nl: " · {n} laadpunten",
        en: " · {n} charge points",
    },
    "map.readout.chargePoint": {
        nl: " · {n} laadpunt",
        en: " · {n} charge point",
    },
    "map.readout.chargerKw": {
        nl: "Tot {kw} kW per punt",
        en: "Up to {kw} kW per point",
    },
    "map.readout.chargerTotKw": {
        nl: " · {kw} kW opgesteld",
        en: " · {kw} kW installed",
    },
    "map.readout.congQueue": {
        nl: "wachtrij/vol (rood)",
        en: "queue/full (red)",
    },
    "map.readout.congFull": {
        nl: "vol (oranje)",
        en: "full (orange)",
    },
    "map.readout.congLimited": {
        nl: "beperkt (geel)",
        en: "limited (yellow)",
    },
    "map.readout.congAmple": {
        nl: "ruim (groen)",
        en: "ample (green)",
    },
    "map.readout.congUnknown": {
        nl: "onbekend",
        en: "unknown",
    },
    "map.readout.supplyArea": {
        nl: "Voedingsgebied · {rnb}",
        en: "Supply area · {rnb}",
    },
    "map.readout.offtakeLabel": {
        nl: "Afname (verbruik): {state}",
        en: "Offtake (consumption): {state}",
    },
    "map.readout.feedinLabel": {
        nl: "Opwek (teruglevering): {state}",
        en: "Generation (feed-in): {state}",
    },
    "map.readout.capMw": {
        nl: " · {used}/{cap} MW",
        en: " · {used}/{cap} MW",
    },
    "map.readout.queueMw": {
        nl: ", wachtrij {mw} MW",
        en: ", queue {mw} MW",
    },
    "map.readout.nbnlSource": {
        nl: "Bron: NBNL-capaciteitskaart (gemeten).",
        en: "Source: NBNL capacity map (measured).",
    },
    "map.readout.postcodeArea": {
        nl: "Postcodegebied {pc4}",
        en: "Postcode area {pc4}",
    },
    "map.readout.outageLine": {
        nl: "{n12} storingen in 12 mnd · {ntot} totaal (sinds 2012)",
        en: "{n12} outages in 12 months · {ntot} total (since 2012)",
    },
    "map.readout.outageLineOne": {
        nl: "{n12} storing in 12 mnd · {ntot} totaal (sinds 2012)",
        en: "{n12} outage in 12 months · {ntot} total (since 2012)",
    },
    "map.readout.outageSource": {
        nl: "Liander iStoringen (elektriciteit). Stedin-gebieden: geen data.",
        en: "Liander iStoringen (electricity). Stedin areas: no data.",
    },
    "map.readout.feederLv": {
        nl: "LS-trafo · verzorgingsgebied",
        en: "LV transformer · supply area",
    },
    "map.readout.feederMv": {
        nl: "MS-station · verzorgingsgebied",
        en: "MV station · supply area",
    },
    "map.readout.feederHv": {
        nl: "HV-station · verzorgingsgebied",
        en: "HV station · supply area",
    },
    "map.readout.feederBuildings": {
        nl: "{n} panden",
        en: "{n} buildings",
    },
    "map.readout.feederLvCount": {
        nl: " · {n} LS-trafo's",
        en: " · {n} LV transformers",
    },
    "map.readout.feederMvCount": {
        nl: " · {n} MS-gebieden",
        en: " · {n} MV areas",
    },
    "map.readout.hierarchyPrefix": {
        nl: "Hiërarchie naar boven: {state}",
        en: "Hierarchy upwards: {state}",
    },
    "map.readout.hierarchyCertain": {
        nl: "zeker (over echt netpad)",
        en: "certain (over a real grid path)",
    },
    "map.readout.hierarchyEstimated": {
        nl: "geschat (via attach-brug)",
        en: "estimated (via the attach bridge)",
    },
    "map.readout.noTennet": {
        nl: " · bereikt TenneT niet",
        en: " · does not reach TenneT",
    },
    "map.readout.feederShape": {
        nl: "Vorm = optelsom van de gekoppelde panden (flex-lab); hoger niveau = union van het lagere. Klik op de lege kaart om te wissen.",
        en: "The shape is the sum of the linked buildings (flex-lab); a higher level is the union of the lower one. Click the empty map to clear.",
    },
    "map.readout.trafoLoad": {
        nl: "Belasting {pct}% · piek {peak} kW / {kva} kVA",
        en: "Load {pct}% · peak {peak} kW / {kva} kVA",
    },
    "map.readout.estimated": {
        nl: "(geschat)",
        en: "(estimated)",
    },
    "map.readout.noTrafoData": {
        nl: "Geen belastingdata voor deze trafo.",
        en: "No load data for this transformer.",
    },
    "map.readout.clickToClear": {
        nl: "Klik op de lege kaart om te wissen.",
        en: "Click the empty map to clear.",
    },

    // --- App header, layers popover and the small map read-out -------------------------------
    "app.dataset.businesspark": {
        nl: "Bedrijventerrein",
        en: "Business park",
    },
    "app.dataset.residential": {
        nl: "Woonwijk",
        en: "Residential area",
    },
    "app.dataset.region": {
        nl: "Regio",
        en: "Region",
    },
    /** Deliberate deviation from the frozen Dutch: capitalised, to match the other headings. */
    "app.basemap.map": {
        nl: "Kaart",
        en: "Map",
    },
    /** Deliberate deviation from the frozen Dutch: shortened from "luchtfoto" to "Foto" (English follows
     *  as "Photo"), capitalised to match `app.basemap.map`. */
    "app.basemap.aerial": {
        nl: "Foto",
        en: "Photo",
    },
    "app.static.title": {
        nl: "Engine-server niet bereikbaar — statische momentopname; start spike/tools/run_server.ps1 voor interactieve sliders",
        en: "Engine server unreachable — a static snapshot; start spike/tools/run_server.ps1 for interactive sliders",
    },
    "app.static.badge": {
        nl: "Statisch",
        en: "Static",
    },
    "app.aria.dataset": {
        nl: "Kies dataset",
        en: "Choose dataset",
    },
    /** Deliberate deviation from the frozen Dutch: the 3D button is gone and 3D+ is now labelled 3D, so
     *  there are two choices, not three. */
    "app.aria.view": {
        nl: "Aanzicht: 2D of 3D",
        en: "View: 2D or 3D",
    },
    "app.aria.basemap": {
        nl: "Ondergrond",
        en: "Base map",
    },
    "app.layers.netLines": {
        nl: "Kabels & lijnen",
        en: "Cables & lines",
    },
    "app.layers.publicChargers": {
        nl: "Publieke laadpalen",
        en: "Public charging points",
    },
    "app.layers.outages": {
        nl: "Storingen (12 mnd, PC4)",
        en: "Outages (12 months, PC4)",
    },
    "app.layers.congestion": {
        nl: "Congestiekaart (voedingsgebieden)",
        en: "Congestion map (supply areas)",
    },
    /** `\u00AD` is a SOFT HYPHEN: the layer tile is 74px and this word is wider, and with no Dutch
     *  hyphenation dictionary for `hyphens: auto` the fallback chops it as "Congestiekaa"/"rt". It marks
     *  where the compound may split, shows as "Congestie-"/"kaart" only when it must, and is invisible
     *  otherwise. Nothing else reads this key. */
    "app.layers.congestionShort": {
        nl: "Congestie\u00ADkaart",
        en: "Congestion map",
    },
    "app.layers.congOfftake": {
        nl: "Afname (LDN)",
        en: "Offtake (LDN)",
    },
    "app.layers.congFeedin": {
        nl: "Opwek (ODN)",
        en: "Generation (ODN)",
    },
    "app.layers.feeders": {
        nl: "Verzorgingsgebieden (LV/MS/HV)",
        en: "Supply areas (LV/MV/HV)",
    },
    "app.layers.feedersNote": {
        nl: "Bottom-up uit de pand→trafo-koppeling (flex-lab). Hoger niveau = optelsom van het lagere. Klik een gebied voor de geneste keten.",
        en: "Bottom-up from the building→transformer link (flex-lab). A higher level is the sum of the lower one. Click an area for the nested chain.",
    },
    "app.layers.overlayHeading": {
        nl: "Kaartlaag (kleuring)",
        en: "Map layer (colouring)",
    },
    "app.readout.peakFeedinShort": {
        nl: "Piek teruglev.",
        en: "Peak feed-in",
    },

    // --- Energy hub — the on-device scenario slots and the pipes button ----------------------
    "ehub.slots.tabSave": {
        nl: "Bewaar een scenario",
        en: "Save a scenario",
    },
    "ehub.slots.tabLoad": {
        nl: "Laad een scenario in",
        en: "Load a scenario",
    },
    "ehub.slots.nameHint": {
        nl: "Geef je scenario een naam en klik rechts op het icoontje",
        en: "Give your scenario a name and click the icon on the right",
    },
    "ehub.slots.namePlaceholder": {
        nl: "bijvoorbeeld: veel wind, weinig zon",
        en: "for example: lots of wind, little sun",
    },
    "ehub.slots.overwrite": {
        nl: "Overschrijf",
        en: "Overwrite",
    },
    "ehub.slots.save": {
        nl: "Bewaar",
        en: "Save",
    },
    "ehub.slots.overwriteNote": {
        nl: "Er staat al een scenario met deze naam op dit apparaat; bewaren zet dat over.",
        en: "A scenario with this name is already on this device; saving overwrites it.",
    },
    "ehub.slots.pickHint": {
        nl: "Selecteer een scenario in de keuzelijst en klik op het icoontje",
        en: "Select a scenario from the list and click the icon",
    },
    "ehub.slots.none": {
        nl: "Geen Saves Beschikbaar",
        en: "No saves available",
    },
    "ehub.slots.load": {
        nl: "Laad",
        en: "Load",
    },
    "ehub.slots.meta": {
        nl: '{when} · {sliders} · bewaard toen het scenario "{scenario}" aanstond',
        en: '{when} · {sliders} · saved while the scenario "{scenario}" was on',
    },
    "ehub.slots.unknownScenario": {
        nl: "onbekend",
        en: "unknown",
    },
    "ehub.slots.confirmDelete": {
        nl: "Zeker? Klik nog één keer om te verwijderen",
        en: "Sure? Click once more to delete",
    },
    "ehub.slots.delete": {
        nl: "Verwijder van dit apparaat",
        en: "Delete from this device",
    },
    "ehub.slots.empty": {
        nl: "Er zijn nog geen scenario's opgeslagen.",
        en: "No scenarios have been saved yet.",
    },
    "ehub.slots.ok": {
        nl: "Gelukt:",
        en: "Done:",
    },
    "ehub.slots.failed": {
        nl: "Niet gelukt:",
        en: "Failed:",
    },
    "ehub.slots.disconnected": {
        nl: "De schuiven staan nog niet op het scherm, dus er is nu niets om te bewaren of in te laden.",
        en: "The sliders are not on the screen yet, so there is nothing to save or load right now.",
    },
    "ehub.slots.honesty": {
        nl: "Deze scenario's staan alleen in deze browser, op dit apparaat: ze gaan niet naar de rekenmachine, ze staan niet op een andere computer en ze zijn weg als je de browsergegevens wist. Een scenario bewaart de schuiven en de naam van het scenario dat aanstond — niet de leden van de hub, niet de contracten en niet de stand van de simulatie.",
        en: "These scenarios live only in this browser, on this device: they do not go to the engine, they are not on another computer, and they are gone once you clear the browser data. A scenario stores the sliders and the name of the scenario that was on — not the members of the hub, not the contracts and not the state of the simulation.",
    },
    "ehub.slots.original": {
        nl: 'In het origineel loopt dit via AnyLogic-gebruikersbestanden (f_saveScenario / f_initializeUserSavedScenarios) en haalt "laden" een heel bewaard model terug; die laag is niet geport. Wat hier staat is dus iets kleiners: het zet alleen de schuiven terug.',
        en: 'In the original this runs through AnyLogic user files (f_saveScenario / f_initializeUserSavedScenarios) and "load" brings back a whole saved model; that layer is not ported. What is here is therefore something smaller: it only puts the sliders back.',
    },
    "ehub.slots.slider": {
        nl: "{n} schuif",
        en: "{n} slider",
    },
    "ehub.slots.sliders": {
        nl: "{n} schuiven",
        en: "{n} sliders",
    },
    "ehub.slots.saved": {
        nl: 'Bewaard als "{name}" — {sliders}, {when}.',
        en: 'Saved as "{name}" — {sliders}, {when}.',
    },
    "ehub.slots.setCount": {
        nl: "{applied} van de {sliders} gezet",
        en: "{applied} of the {sliders} set",
    },
    "ehub.slots.skippedMissing": {
        nl: "{n} overgeslagen — niet meer aangeboden door de rekenmachine ({names})",
        en: "{n} skipped — no longer offered by the engine ({names})",
    },
    "ehub.slots.skippedRange": {
        nl: "{n} overgeslagen — de bewaarde waarde valt buiten het bereik van nu ({names})",
        en: "{n} skipped — the saved value falls outside today's range ({names})",
    },
    "ehub.slots.tailRecomputed": {
        nl: " De rekenmachine rekent het jaar opnieuw. Het scenariovakje hierboven volgt de rekenmachine, niet het slot.",
        en: " The engine recomputes the year. The scenario box above follows the engine, not the slot.",
    },
    "ehub.slots.tailNothing": {
        nl: " Er is niets naar de rekenmachine gestuurd, dus er is ook niets herrekend.",
        en: " Nothing was sent to the engine, so nothing was recomputed either.",
    },
    "ehub.slots.loaded": {
        nl: 'Geladen uit "{name}": {parts}.{tail}',
        en: 'Loaded from "{name}": {parts}.{tail}',
    },
    "ehub.slots.deleted": {
        nl: '"{name}" staat niet meer op dit apparaat.',
        en: '"{name}" is no longer on this device.',
    },
    "ehub.slots.noneOnDevice": {
        nl: "nog niets op dit apparaat",
        en: "nothing on this device yet",
    },
    "ehub.slots.countOnDevice": {
        nl: "{n} op dit apparaat",
        en: "{n} on this device",
    },
    "ehub.pipes": {
        nl: "Leidingen",
        en: "Pipes",
    },
    "ehub.pipesNote": {
        nl: "staat nu in het Lagen-menu linksonder",
        en: "now sits in the Layers menu at the bottom left",
    },
    "ehub.blockedExtra": {
        nl: "Wat de knop hier nu wél doet: de schuiven bewaren en terugzetten in deze browser, op dit apparaat.",
        en: "What the button here does do: save and restore the sliders in this browser, on this device.",
    },

    // --- CAPEX asset dialog — the 15 check-box captions, verbatim from the original dialog ------------------------
    "capex.asset.storageElectric": {
        nl: "Batterij",
        en: "Battery",
    },
    "capex.asset.photovoltaic": {
        nl: "Zonnepanelen",
        en: "Solar panels",
    },
    "capex.asset.heatPumpAir": {
        nl: "Warmtepompen",
        en: "Heat pumps",
    },
    "capex.asset.photothermal": {
        nl: "PT-panelen",
        en: "Solar thermal panels",
    },
    "capex.asset.windmill": {
        nl: "Windturbine",
        en: "Wind turbine",
    },
    "capex.asset.electrolyser": {
        nl: "Waterstof Electrolyser",
        en: "Hydrogen electrolyser",
    },
    "capex.asset.hydrogenStorage": {
        nl: "Waterstof tank",
        en: "Hydrogen tank",
    },
    "capex.asset.fuelCell": {
        nl: "Waterstof Fuelcell",
        en: "Hydrogen fuel cell",
    },
    "capex.asset.dieselGenerator": {
        nl: "Diesel generator",
        en: "Diesel generator",
    },
    "capex.asset.methaneGenerator": {
        nl: "Gas generator",
        en: "Gas generator",
    },
    "capex.asset.gasBurner": {
        nl: "Gasbranders",
        en: "Gas burners",
    },
    "capex.asset.electricVehicle": {
        nl: "Elektrische Auto's",
        en: "Electric cars",
    },
    "capex.asset.electricVan": {
        nl: "Elektrische busjes",
        en: "Electric vans",
    },
    "capex.asset.electricTruck": {
        nl: "Elektrische Trucks",
        en: "Electric trucks",
    },
    "capex.asset.hydrogenTruck": {
        nl: "Waterstof Trucks",
        en: "Hydrogen trucks",
    },
    "capex.reason.absent": {
        nl: "niet in deze doorrekening — de engine stuurt hier geen CAPEX/OPEX voor",
        en: "not in this run — the engine sends no CAPEX/OPEX for it",
    },
    "capex.reason.zero": {
        nl: "aantal 0 in deze doorrekening — er is niets om mee te rekenen",
        en: "count 0 in this run — there is nothing to compute with",
    },
    "capex.dialog.title": {
        nl: "Welke assets moeten meegenomen worden in de totaal berekening?",
        en: "Which assets should be included in the total calculation?",
    },
    "capex.dialog.hint": {
        nl: "(Selecteer welke assets wel moeten worden meegenomen)",
        en: "(Select which assets should be included)",
    },
    "capex.dialog.scope": {
        nl: "Geldt voor: {scope}",
        en: "Applies to: {scope}",
    },
    "capex.dialog.dead": {
        nl: "De {n} grijze regels zitten niet in deze doorrekening — daarvoor stuurt de engine geen CAPEX/OPEX, dus er valt niets aan of uit te vinken.",
        en: "The {n} grey rows are not in this run — the engine sends no CAPEX/OPEX for them, so there is nothing to tick or untick.",
    },
    "capex.dialog.noneTicked": {
        nl: "Met niets aangevinkt staan CAPEX en OPEX op € 0 — dat is de uitkomst van je keuze, geen meting.",
        en: "With nothing ticked, CAPEX and OPEX read € 0 — that is the outcome of your choice, not a measurement.",
    },
    "capex.dialog.foot": {
        nl: "{n} assets in de lijst van het origineel; een vinkje weglaten haalt het jaarbedrag van dat asset uit het CAPEX/OPEX-totaal, het rekent niets nieuw uit.",
        en: "{n} assets in the original's list; leaving a tick off removes that asset's yearly amount from the CAPEX/OPEX total, it computes nothing new.",
    },

    // --- Small components — chart export, tabs, KPI delta, theme, legend, sun clock ----------
    "chart.download.title": {
        nl: "Download deze grafiek als PNG-afbeelding",
        en: "Download this chart as a PNG image",
    },
    "chart.download.aria": {
        nl: "Download grafiek {label} als afbeelding",
        en: "Download chart {label} as an image",
    },
    "seg.notBuilt": {
        nl: "nog niet gebouwd",
        en: "not built yet",
    },
    "theme.toLight": {
        nl: "Schakel naar licht thema",
        en: "Switch to the light theme",
    },
    "theme.toDark": {
        nl: "Schakel naar donker thema",
        en: "Switch to the dark theme",
    },
    "mapLegend.hide": {
        nl: "Legenda verbergen",
        en: "Hide legend",
    },
    "mapLegend.show": {
        nl: "Legenda tonen",
        en: "Show legend",
    },
    "mapLegend.empty": {
        nl: "Niets om uit te leggen: er staat nog geen laag aan.",
        en: "Nothing to explain: no layer is switched on yet.",
    },
    "sun.high": {
        nl: "zon {deg}° hoog · {compass}",
        en: "sun {deg}° high · {compass}",
    },
    "sun.below": {
        nl: "zon {deg}° onder de horizon",
        en: "sun {deg}° below the horizon",
    },
    "sun.pause": {
        nl: "Pauzeer het jaar (loopt nu op {speed})",
        en: "Pause the year (currently running at {speed})",
    },
    "sun.play": {
        nl: "Speel het jaar af ({speed})",
        en: "Play the year ({speed})",
    },
    "sun.pauseAria": {
        nl: "Pauzeer",
        en: "Pause",
    },
    "sun.playAria": {
        nl: "Speel af",
        en: "Play",
    },
    "sun.slower": {
        nl: "Langzamer afspelen",
        en: "Play slower",
    },
    "sun.faster": {
        nl: "Sneller afspelen",
        en: "Play faster",
    },
    "sun.speed.title": {
        nl: "Afspeelsnelheid (gesimuleerde tijd per seconde)",
        en: "Playback speed (simulated time per second)",
    },
    "sun.speed.min": {
        nl: "{n} min/s",
        en: "{n} min/s",
    },
    "sun.speed.hour": {
        nl: "{n} uur/s",
        en: "{n} h/s",
    },
    "sun.speed.day": {
        nl: "{n} dag/s",
        en: "{n} day/s",
    },
    "sun.moment": {
        nl: "Gesimuleerd moment: dag {day} van 2025 · engine-stap {step} van {steps} (tijdstap {minutes} min, start 1 januari 2025)",
        en: "Simulated moment: day {day} of 2025 · engine step {step} of {steps} (time step {minutes} min, starting 1 January 2025)",
    },
    "sun.scrubAria": {
        nl: "Moment in het gesimuleerde jaar",
        en: "Moment in the simulated year",
    },
    "sun.neutralTitle": {
        nl: "Een kaartlaag kleurt de gebouwen naar datawaarde. Zon-kleur en nacht zijn daarom uit; de richting van het licht blijft de klok volgen.",
        en: "A map layer colours the buildings by data value. Sun colour and night are therefore off; the direction of the light keeps following the clock.",
    },
    "sun.neutral": {
        nl: "laag actief - licht neutraal",
        en: "layer active - light neutral",
    },
    "sun.phase.night": {
        nl: "nacht",
        en: "night",
    },
    "sun.phase.twilight": {
        nl: "schemer",
        en: "twilight",
    },
    "sun.phase.golden": {
        nl: "gouden uur",
        en: "golden hour",
    },
    "sun.phase.day": {
        nl: "dag",
        en: "day",
    },
    "heat.tooltipMultiple": {
        nl: "{x} x {label}{est}",
        en: "{x} x {label}{est}",
    },
    "heat.tooltipPercent": {
        nl: "{pct} % van {label}{est}",
        en: "{pct} % of {label}{est}",
    },
    "heat.estimatedSuffix": {
        nl: " (geschat)",
        en: " (estimated)",
    },
    "heat.strongestInCell": {
        nl: "sterkste kwartier in dit vak",
        en: "strongest quarter-hour in this cell",
    },
    "heat.axisHourOfDay": {
        nl: "uur van de dag",
        en: "hour of the day",
    },
    "map.overlay.bucket.noPv": {
        nl: "geen opwek",
        en: "no generation",
    },
    "map.overlay.bucket.before1945": {
        nl: "voor 1945",
        en: "before 1945",
    },
    "map.overlay.bucket.from2005": {
        nl: "vanaf 2005",
        en: "from 2005",
    },
    /** issue #129 — de vijf soorten parkeerplek (OL_ParkingSpaceType), als eigen klassen op de kaart.
      De bron kent de eerste drie bij naam ("Parkeerplek: publiek/privé/electrisch"); DISABLED en
      KISS_AND_RIDE bestonden daar wel als type maar kregen de kleur van privé. Hier hebben ze hun eigen. */
    "map.overlay.bucket.parking.public": {
        nl: "publiek",
        en: "public",
    },
    "map.overlay.bucket.parking.private": {
        nl: "privé",
        en: "private",
    },
    "map.overlay.bucket.parking.electric": {
        nl: "elektrisch",
        en: "electric",
    },
    "map.overlay.bucket.parking.disabled": {
        nl: "gehandicaptenplek",
        en: "disabled",
    },
    "map.overlay.bucket.parking.kissAndRide": {
        nl: "kiss & ride",
        en: "kiss & ride",
    },

    // --- Left rail (ControlPanel), onboarding splash and the scenario-slot messages -------------------------------
    "controls.type.electricity": {
        nl: "Elektriciteit",
        en: "Electricity",
    },
    "controls.type.heat": {
        nl: "Warmte",
        en: "Heat",
    },
    "controls.type.transport": {
        nl: "Transport",
        en: "Transport",
    },
    "controls.page.companiesVehicleMix": {
        nl: "Bedrijven — voertuigmix",
        en: "Companies — vehicle mix",
    },
    "controls.page.companiesVehicleMix.placeholder": {
        nl: "Nog niet gebouwd — hier komen de twee verhoudingsblokken van deze pagina",
        en: "Not built yet — the two ratio blocks of this page go here",
    },
    "controls.page.companiesVehicleMix.detail": {
        nl: 'In het origineel staan hier "Verhouding - VrachtWagens" (Elektrisch, Waterstof, Fossiele brandstof) en "Verhouding - Busjes" (Elektrisch, Fossiele brandstof): vijf schuiven van 0 tot 100%. De rekenmachine kent deze pagina wél — de groep mob_companies2 staat in haar lijst — maar geeft hem leeg terug: die vijf schuiven staan met opzet dicht, omdat de vervangingslus in de bron erop kan blijven hangen. Gaan ze open, dan vult deze pagina zichzelf en verdwijnt dit blok.',
        en: 'In the original this page carries "Ratio - Trucks" (Electric, Hydrogen, Fossil fuel) and "Ratio - Vans" (Electric, Fossil fuel): five sliders from 0 to 100%. The engine does know this page — the group mob_companies2 is in its list — but returns it empty: those five sliders are deliberately closed, because the replacement loop in the source can hang on them. Once they open, this page fills itself and this block disappears.',
    },
    "controls.section.regional": {
        nl: "Regionaal niveau",
        en: "Regional level",
    },
    "controls.section.local": {
        nl: "Lokaal niveau - Individuele assets toevoegen",
        en: "Local level - adding individual assets",
    },
    "controls.section.solar": {
        nl: "Zon",
        en: "Solar",
    },
    "controls.section.wind": {
        nl: "Wind",
        en: "Wind",
    },
    "controls.section.savings": {
        nl: "Besparing (in % t.o.v. huidige energievraag)",
        en: "Savings (in % of current energy demand)",
    },
    "controls.section.heatSupply": {
        nl: "Warmte-aanbod",
        en: "Heat supply",
    },
    "controls.section.personalCars": {
        nl: "Personenwagens",
        en: "Passenger cars",
    },
    "controls.section.companyVehicles": {
        nl: "Bedrijfswagens",
        en: "Company vehicles",
    },

    "customgc.add.solarpark": {
        nl: "Zonnepark",
        en: "Solar park",
    },
    "customgc.add.windpark": {
        nl: "Windpark",
        en: "Wind park",
    },
    "customgc.add.battery": {
        nl: "Buurtbatterij",
        en: "Grid battery",
    },
    "customgc.delete": {
        nl: "Verwijderen",
        en: "Remove",
    },
    "customgc.deleteAll": {
        nl: "Verwijder alles",
        en: "Remove all",
    },
    "customgc.add.aria": {
        nl: "Een energieasset op de kaart tekenen",
        en: "Draw an energy asset on the map",
    },
    "customgc.add.title": {
        nl: "ENERGIEASSETS TOEVOEGEN",
        en: "ADDING ENERGY ASSETS",
    },
    "customgc.remove.title": {
        nl: "ENERGIEASSETS VERWIJDEREN",
        en: "REMOVING ENERGY ASSETS",
    },
    "customgc.remove.prompt": {
        nl: "Kies een energieasset op de kaart",
        en: "Pick an energy asset on the map",
    },
    "customgc.pick.location": {
        nl: "Kies een locatie op de kaart",
        en: "Pick a location on the map",
    },
    "customgc.pick.transformer": {
        nl: "Kies een trafo op de kaart",
        en: "Pick a substation on the map",
    },
    "customgc.draw.needMore": {
        nl: "Teken je locatie op de kaart. Kies nog minimaal {n} hoekpunten.",
        en: "Draw your location on the map. Pick at least {n} more corners.",
    },
    "customgc.draw.needOne": {
        nl: "Teken je locatie op de kaart. Kies nog minimaal 1 hoekpunt.",
        en: "Draw your location on the map. Pick at least 1 more corner.",
    },
    "customgc.draw.ready": {
        nl: "Huidig aantal hoekpunten: {n}. Klik op 'Voltooien' om te bevestigen.",
        en: "Corners so far: {n}. Click 'Finish' to confirm.",
    },
    "customgc.draw.selfIntersecting": {
        nl: "De getekende lijnen mogen elkaar niet snijden! Begin opnieuw.",
        en: "The lines you drew may not cross! Start again.",
    },
    "customgc.finish": {
        nl: "Voltooien",
        en: "Finish",
    },
    "customgc.cancel": {
        nl: "Annuleren",
        en: "Cancel",
    },
    "customgc.page.SOLARFARM": {
        nl: "INSTELLINGEN - ZONNEPARK",
        en: "SETTINGS - SOLAR PARK",
    },
    "customgc.page.WINDFARM": {
        nl: "INSTELLINGEN - WINDPARK",
        en: "SETTINGS - WIND PARK",
    },
    "customgc.page.BATTERY": {
        nl: "INSTELLINGEN - BUURTBATTERIJ",
        en: "SETTINGS - GRID BATTERY",
    },
    "customgc.readout.name": {
        nl: "Naam",
        en: "Name",
    },
    "customgc.readout.area": {
        nl: "Totaal oppervlak",
        en: "Total area",
    },
    "customgc.readout.installed": {
        nl: "Geïnstalleerd vermogen",
        en: "Installed capacity",
    },
    "customgc.err.failed": {
        nl: "Dat lukte niet: {message}",
        en: "That did not work: {message}",
    },
    "customgc.busy": {
        nl: "Bezig…",
        en: "Working…",
    },
    "customgc.results.title": {
        nl: "Nog geen resultaten",
        en: "No results yet",
    },
    "customgc.results.body": {
        nl: "{name} staat op de kaart, maar is nog niet doorgerekend. Klik op '{action}' om de resultaten te berekenen.",
        en: "{name} is on the map, but has not been calculated yet. Click '{action}' to compute its results.",
    },
    "controls.info.scenario": {
        nl: 'Nog niet gebouwd — hier komt de uitleg bij het scenario "{name}".',
        en: 'Not built yet — the explanation for the scenario "{name}" goes here.',
    },
    "controls.info.slider": {
        nl: 'Nog niet gebouwd — hier komt de uitleg bij "{name}".',
        en: 'Not built yet — the explanation for "{name}" goes here.',
    },
    "controls.scenarioGroup": {
        nl: "Kies scenario",
        en: "Choose scenario",
    },
    "controls.custom": {
        nl: "Custom",
        en: "Custom",
    },
    "controls.typeAria": {
        nl: "Type",
        en: "Type",
    },
    "controls.ehub.show": {
        nl: "De energiehub tonen",
        en: "Show the energy hub",
    },
    "controls.ehub.notWired": {
        nl: "De energiehub is hier nog niet aangesloten",
        en: "The energy hub is not wired up here yet",
    },
    "controls.ehub.configured": {
        nl: "Er staat een energiehub open",
        en: "An energy hub is open",
    },
    "onboarding.aria": {
        nl: "Welkom bij LUX energy twin",
        en: "Welcome to LUX energy twin",
    },
    "onboarding.wholeYear": {
        nl: "heel jaar",
        en: "a whole year",
    },
    "onboarding.left": {
        nl: "Links",
        en: "On the left",
    },
    "onboarding.right": {
        nl: "Rechts",
        en: "On the right",
    },
    "onboarding.map": {
        nl: "kaart",
        en: "map",
    },
    "onboarding.cta": {
        nl: "Aan de slag",
        en: "Get started",
    },
    "slots.err.noStorage": {
        nl: "Deze browser wil niets opslaan (privémodus of vol). Er is niets bewaard.",
        en: "This browser will not store anything (private mode or full). Nothing was saved.",
    },
    "slots.err.noName": {
        nl: "Geef het scenario eerst een naam.",
        en: "Give the scenario a name first.",
    },
    "slots.err.notLoadedSave": {
        nl: "De schuiven zijn nog niet geladen, dus er is niets om te bewaren.",
        en: "The sliders have not loaded yet, so there is nothing to save.",
    },
    "slots.err.noSliders": {
        nl: "Er staan nog geen schuiven op het scherm, dus er is niets om te bewaren.",
        en: "There are no sliders on the screen yet, so there is nothing to save.",
    },
    "slots.err.full": {
        nl: "Er passen {max} scenario's op dit apparaat. Verwijder er eerst een.",
        en: "{max} scenarios fit on this device. Delete one first.",
    },
    "slots.err.notLoadedLoad": {
        nl: "De schuiven zijn nog niet geladen, dus er is niets om in te laden.",
        en: "The sliders have not loaded yet, so there is nothing to load.",
    },
    "slots.err.gone": {
        nl: "Dat scenario staat niet meer op dit apparaat.",
        en: "That scenario is no longer on this device.",
    },
    "onboarding.pitch.a": {
        nl: "Sleep aan zon, wind, batterijen en vraag — en zie een ",
        en: "Drag sun, wind, batteries and demand — and watch ",
    },
    "onboarding.pitch.b": {
        nl: " in seconden herrekenen. Volledig in de browser, zonder AnyLogic.",
        en: " recompute in seconds. Entirely in the browser, without AnyLogic.",
    },
    "onboarding.step1.b": {
        nl: " stel je het scenario in.",
        en: " is where you set the scenario.",
    },
    "onboarding.step2.b": {
        nl: " lezen de kengetallen en grafieken mee.",
        en: " the key figures and charts read along.",
    },
    "onboarding.step3.a": {
        nl: "De ",
        en: "The ",
    },
    "onboarding.step3.b": {
        nl: " toont de netinfrastructuur.",
        en: " shows the grid infrastructure.",
    },
    "capex.dialog.countA": {
        nl: "Meegerekend: ",
        en: "Counted: ",
    },
    "capex.dialog.countB": {
        nl: " van de ",
        en: " of the ",
    },
    "capex.dialog.countC": {
        nl: " assets die deze doorrekening heeft.",
        en: " assets this run has.",
    },
    "controls.customNote": {
        nl: "Een handmatige schuif zet het scenario op ",
        en: "Moving a slider by hand sets the scenario to ",
    },

    // --- The ⓘ texts the engine does not serve -----------------------------------------------------------------
    // Rows here back the sliders and scenarios the engine sends no help text for — the scenario rows get
    // NONE (the six `scenario1..6` slots the UI-remake added are empty in the source, per backend
    // InfoTexts.java). Those controls fall back to the "not built yet" placeholder; these are their real
    // texts. Which row belongs to which control is registered in frontend/src/lib/chartInfo.ts
    // (CONTROL_INFO), so the orphan checker doesn't flag them.
    // The engine keeps precedence: InfoPopover only reads these when the text handed in IS the placeholder.
    // Register what the thing IS and what choosing/moving it DOES — never how it's implemented. "Custom"
    // is deliberately absent: its ⓘ text lives with the manual-slider sentence instead.
    "controls.info.scenario.huidige": {
        nl: "Het huidige scenario bevat de energie dynamieken van dit moment. Dit omvat o.a. de huidige zonnepanelen, het aantal elektrische voertuigen per buurt, de energie consumptie profielen van bedrijven en de huidige gasconsumptie voor verwarming.",
        en: "The current scenario holds the energy dynamics of this moment. That covers, among other things, the solar panels installed today, the number of electric vehicles per neighbourhood, the energy consumption profiles of the companies and the gas consumption for heating as it is now.",
    },
    "controls.info.scenario.toekomstplannen": {
        nl: "Dit scenario voert bij elk bedrijf de plannen uit die het zelf heeft opgegeven: extra zonnepanelen op het dak, een batterij, een andere aansluitcapaciteit en een ander verwarmingssysteem. De gezamenlijke buurtbatterij en de waterstofinstallatie blijven hier uit staan; die horen bij de twee scenario's eronder.",
        en: "This scenario carries out, per company, the plans that company entered itself: extra solar panels on the roof, a battery, a different connection capacity and a different heating system. The shared neighbourhood battery and the hydrogen installation stay switched off here; they belong to the two scenarios below.",
    },
    "controls.info.scenario.buurtbatterij": {
        nl: "Hetzelfde als Toekomstplannen, en daar bovenop gaat de gezamenlijke buurtbatterij van het gebied aan. Die batterij laadt op als er stroom over is en levert weer terug als er tekort is, en vlakt zo het profiel van het hele gebied af.",
        en: "The same as Future plans, and on top of that the area's shared neighbourhood battery is switched on. That battery charges when there is power to spare and gives it back when there is a shortfall, flattening the profile of the whole area.",
    },
    "controls.info.scenario.waterstof": {
        nl: "Hetzelfde als Toekomstplannen, en daar bovenop gaat de waterstofinstallatie aan, die van stroom waterstof maakt. Bij bedrijven die nieuwe elektrische vrachtwagens in hun plannen hebben staan, gaat ongeveer de helft daarvan op waterstof rijden in plaats van op stroom.",
        en: "The same as Future plans, and on top of that the hydrogen installation is switched on, which turns electricity into hydrogen. At companies whose plans contain new electric trucks, about half of those run on hydrogen instead of on electricity.",
    },
    "controls.info.scenario.netcongestie2030": {
        nl: "Een beeld van de wijk in 2030 zonder opslag: de helft van de daken heeft zonnepanelen, 6 van de 10 woningen verwarmen met een warmtepomp, 4 van de 10 koken elektrisch, 3 van de 10 rijden elektrisch en alle openbare laadpalen staan aan. Thuisbatterijen zijn er niet en de buurtbatterijen staan uit.",
        en: "A picture of the neighbourhood in 2030 without storage: half of the roofs carry solar panels, 6 in 10 homes heat with a heat pump, 4 in 10 cook electrically, 3 in 10 drive electric and every public charging point is switched on. There are no home batteries and the neighbourhood batteries are off.",
    },
    "controls.info.scenario.oplossing2030": {
        nl: "Dezelfde wijk in 2030 als het scenario erboven, maar nu mét opslag: elk huis met zonnepanelen krijgt er een thuisbatterij bij en de drie buurtbatterijen staan aan. Zonnepanelen, warmtepompen, elektrisch koken en elektrisch rijden staan precies gelijk, zodat het verschil alleen de opslag is.",
        en: "The same neighbourhood in 2030 as the scenario above, but now with storage: every house with solar panels also gets a home battery, and the three neighbourhood batteries are switched on. Solar panels, heat pumps, electric cooking and electric driving are set exactly the same, so the only difference is the storage.",
    },
    "controls.info.slider.householdHtDistrictHeating": {
        nl: "Met deze schuif stel je in welk deel van de woningen verwarmt via een warmtenet op hoge temperatuur. Dat gaat zowel over het verwarmen van de ruimtes als over warm water: de woning krijgt er een afleverset voor, in plaats van een eigen ketel of warmtepomp.",
        en: "This slider sets what share of the homes is heated through a high-temperature heat network. That covers both space heating and hot water: the home gets a delivery set for it instead of its own boiler or heat pump.",
    },
    "controls.info.slider.householdLtDistrictHeating": {
        nl: "Deze regel laat zien welk deel van de woningen vandaag op een warmtenet op lage temperatuur zit. Hij is niet te verzetten: het oorspronkelijke model kan dit type niet bouwen, dus hem omhoog zetten zou de verwarming uit die woningen halen zonder er iets voor terug te zetten.",
        en: "This row shows what share of the homes is on a low-temperature heat network today. It cannot be moved: the original model cannot build this type, so raising it would take the heating out of those homes without putting anything back.",
    },
    "controls.info.slider.companyGasBurner": {
        nl: "Met deze schuif stel je in welk deel van de bedrijven verwarmt met een gasketel. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen.",
        en: "This slider sets what share of the companies heats with a gas boiler. That covers space heating, the demand for hot water and any heat used in business processes.",
    },
    "controls.info.slider.companyHybridHeatpump": {
        nl: "Met deze schuif stel je in welk deel van de bedrijven verwarmt met een hybride warmtepomp: een warmtepomp met een gasbrander ernaast. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen.",
        en: "This slider sets what share of the companies heats with a hybrid heat pump: a heat pump with a gas burner alongside it. That covers space heating, the demand for hot water and any heat used in business processes.",
    },
    "controls.info.slider.companyHeatPump": {
        nl: "Met deze schuif stel je in welk deel van de bedrijven verwarmt met een elektrische warmtepomp. Dat gaat over het verwarmen van de ruimtes, de vraag naar warm water en eventuele bedrijfsprocessen; die warmte komt dan uit stroom in plaats van uit gas.",
        en: "This slider sets what share of the companies heats with an electric heat pump. That covers space heating, the demand for hot water and any heat used in business processes; that heat then comes from electricity instead of from gas.",
    },
    "controls.info.slider.companyDistrictHeating": {
        nl: "Met deze schuif stel je in welk deel van de bedrijven verwarmt via een warmtenet op hoge temperatuur. Is er voor dat net geen warmtebron ingesteld, dan telt de geleverde warmte als import van buiten het gebied.",
        en: "This slider sets what share of the companies is heated through a high-temperature heat network. If no heat source is set for that network, the delivered heat counts as import from outside the area.",
    },
    "controls.info.slider.companyEboiler": {
        nl: "Deze regel hoort bij bedrijven die verwarmen met een elektrische boiler. Hij is niet te verzetten: ook in het oorspronkelijke model doet deze schuif niets, en hem hier werkend maken zou een rekenregel verzinnen die nergens bestaat.",
        en: "This row belongs to companies that heat with an electric boiler. It cannot be moved: in the original model this slider does nothing either, and making it work here would invent a calculation that exists nowhere.",
    },
    "controls.info.slider.companyCustomHeating": {
        nl: "Deze regel laat zien welk deel van de bedrijven verwarmt met een eigen, samengesteld systeem: meerdere warmtebronnen naast elkaar, of een andere ingewikkelde situatie. Zo'n systeem is niet door één ander systeem te vervangen, dus deze regel is wel af te lezen maar niet te verzetten.",
        en: "This row shows what share of the companies heats with its own, composite system: several heat sources side by side, or another complicated situation. Such a system cannot be swapped for one single other system, so this row can be read but not moved.",
    },
    "controls.info.slider.companySpreadCharging": {
        nl: "Zet je dit aan, dan laden de voertuigen van alle bedrijven in het gebied slim: ze laden zo hard als er nog ruimte is binnen de aansluiting, in plaats van meteen op vol vermogen. Zou de accu daardoor niet op tijd vol zijn, dan wordt aan het eind alsnog op vol vermogen geladen.",
        en: "Switch this on and the vehicles of every company in the area charge smartly: they charge as hard as there is still room within the connection, instead of going to full power straight away. If the battery would then not be full in time, it still charges at full power at the end.",
    },

    // --- Chart download names — the id in the PNG file name and the download aria-label ---------------------------
    "chart.name.monthBalance": {
        nl: "maandbalans",
        en: "month balance",
    },
    "chart.name.yearBalance": {
        nl: "jaarbalans",
        en: "year balance",
    },
    "common.on": {
        nl: "aan",
        en: "on",
    },
    "mapLegend.title": {
        nl: "LEGENDA",
        en: "LEGEND",
    },

    // --- Mode ids in download names — the raw state id that used to leak into the PNG name ------------------------
    "mode.jaar": {
        nl: "jaar",
        en: "year",
    },
    "mode.maand": {
        nl: "maand",
        en: "month",
    },
    "mode.zomer": {
        nl: "zomer",
        en: "summer",
    },
    "mode.winter": {
        nl: "winter",
        en: "winter",
    },
    "mode.seizoen": {
        nl: "seizoen",
        en: "season",
    },
    "mode.dagnacht": {
        nl: "dag-nacht",
        en: "day-night",
    },
    "mode.week": {
        nl: "week",
        en: "week",
    },
    "mode.weekweekend": {
        nl: "week-weekend",
        en: "week-weekend",
    },
    "mode.zomerwinter": {
        nl: "zomer-winter",
        en: "summer-winter",
    },
    "mode.hoogste": {
        nl: "hoogste afname",
        en: "highest offtake",
    },
    "mode.laagste": {
        nl: "laagste afname",
        en: "lowest offtake",
    },
    "mode.nacht": {
        nl: "nacht",
        en: "night",
    },
    "mode.dag": {
        nl: "dag",
        en: "day",
    },
    "mode.weekdagen": {
        nl: "weekdagen",
        en: "weekdays",
    },
    "mode.weekend": {
        nl: "weekend",
        en: "weekend",
    },

    // --- The redesigned results column. All rows lux2: no remake counterpart. ---
    "rc.dim.mode": {
        nl: "Soort",
        en: "Mode",
    },
    "rc.dim.chart": {
        nl: "Grafiek",
        en: "Chart",
    },
    "rc.dim.view": {
        nl: "Weergave",
        en: "View",
    },
    "rc.dim.carrier": {
        nl: "Drager",
        en: "Carrier",
    },
    "rc.dim.period": {
        nl: "Periode",
        en: "Period",
    },
    "rc.dim.search": {
        nl: "Zoeken",
        en: "Search",
    },
    "rc.panel.mode": {
        nl: "Kies soort",
        en: "Choose mode",
    },
    "rc.panel.chart": {
        nl: "Kies grafiek",
        en: "Choose chart",
    },
    "rc.panel.view": {
        nl: "Kies weergave",
        en: "Choose view",
    },
    "rc.panel.carrier": {
        nl: "Kies drager",
        en: "Choose carrier",
    },
    "rc.panel.period": {
        nl: "Kies periode",
        en: "Choose period",
    },
    "rc.page.group": {
        nl: "Pagina binnen Full Simulation",
        en: "Page within Full Simulation",
    },
    "rc.page.pick": {
        nl: "Toon {value}",
        en: "Show {value}",
    },
    "rc.view.live": {
        nl: "Live",
        en: "Live",
    },
    /** lux2 — the one Profielen reading view. Consumptie/Productie and Import/Export are its two PAGES;
      the two rows below now name those pages, in the strip inside the view and in the sentence. */
    "rc.view.imexp": {
        nl: "Import/Export",
        en: "Import/Export",
    },
    "rc.view.consprod": {
        nl: "Consumptie/Productie",
        en: "Consumption/Production",
    },
    "rc.view.selfcons": {
        nl: "Zelfconsumptie",
        en: "Self-consumption",
    },
    "rc.view.duurkromme": {
        nl: "Duurkromme",
        en: "Duration curve",
    },
    "rc.view.heatmap": {
        nl: "Heatmap",
        en: "Heatmap",
    },
    "rc.view.perQuarter": {
        nl: "Jaar (kwartier)",
        en: "Year (quarter-hour)",
    },
    "rc.view.perMonth": {
        nl: "Maandtotalen",
        en: "Monthly totals",
    },
    "rc.view.pie": {
        nl: "Verdeling",
        en: "Distribution",
    },
    "rc.period.peakWeekOfftake": {
        nl: "Piekweek afname",
        en: "Peak week offtake",
    },
    "rc.period.peakWeekFeedin": {
        nl: "Piekweek invoeding",
        en: "Peak week feed-in",
    },
    "rc.period.peakDayOfftake": {
        nl: "Piekdag afname",
        en: "Peak day offtake",
    },
    "rc.period.peakDayFeedin": {
        nl: "Piekdag invoeding",
        en: "Peak day feed-in",
    },
    "rc.period.summerDay": {
        nl: "Zomerdag",
        en: "Summer day",
    },
    "rc.period.winterDay": {
        nl: "Winterdag",
        en: "Winter day",
    },
    "rc.period.daytime": {
        nl: "Overdag",
        en: "Daytime",
    },
    "rc.period.night": {
        nl: "'s Nachts",
        en: "At night",
    },
    "rc.sent.showing": {
        nl: "Toont:",
        en: "Showing:",
    },
    "rc.sent.previewing": {
        nl: "Voorbeeld:",
        en: "Previewing:",
    },
    "rc.sent.change": {
        nl: "{dim} wijzigen — nu {value}",
        en: "Change {dim} — now {value}",
    },
    "rc.cell.change": {
        nl: "{dim}: {value} — wijzigen",
        en: "{dim}: {value} — change",
    },
    "rc.cell.locked": {
        nl: "{dim}: {value} — vast voor {chart}",
        en: "{dim}: {value} — fixed for {chart}",
    },
    "rc.cell.off": {
        nl: "{dim}: niet van toepassing op {chart}",
        en: "{dim}: does not apply to {chart}",
    },
    "rc.opt.notAvailable": {
        nl: "Niet beschikbaar",
        en: "Not available",
    },
    /* remake — the scope band above the column: WHAT these numbers describe, and the way into that
     connection's own portal. */
    "rc.scope.connection": {
        nl: "Aansluiting {id}",
        en: "Connection {id}",
    },
    "rc.scope.building": {
        nl: "Pandtotaal over {count} aansluitingen",
        en: "Building total over {count} connections",
    },
    "rc.scope.node": {
        nl: "{type} {id}",
        en: "{type} {id}",
    },
    "rc.scope.toPortal": {
        nl: "Ga naar het bedrijfsportaal",
        en: "Go to the company portal",
    },
    "rc.scope.notHere": {
        nl: "{label} — niet te beantwoorden voor deze selectie",
        en: "{label} — cannot be answered for this selection",
    },
    "rc.opt.noData": {
        nl: "{label} — nog geen engine-data",
        en: "{label} — no engine data yet",
    },
    "rc.mode.dead": {
        nl: "{label} — niet beschikbaar: nog geen grafieken met data",
        en: "{label} — not available: no charts with data yet",
    },
    "rc.search.title": {
        nl: "Alles doorzoeken",
        en: "Search everything",
    },
    "rc.search.placeholder": {
        nl: "Typ om te filteren…",
        en: "Type to filter…",
    },
    "rc.search.results": {
        nl: "Resultaten",
        en: "Results",
    },
    "rc.search.none": {
        nl: "Geen resultaten.",
        en: "No matches.",
    },
    "rc.search.typeChart": {
        nl: "Grafiek",
        en: "Chart",
    },
    "rc.search.typeKf": {
        nl: "Kengetal · {where}",
        en: "Key figure · {where}",
    },
    "rc.search.typePage": {
        nl: "Pagina · {where}",
        en: "Page · {where}",
    },
    "rc.search.typeSeries": {
        nl: "Grafiekreeks",
        en: "Chart series",
    },
    "rc.search.aria": {
        nl: "Zoek grafieken, kengetallen en grafiekreeksen",
        en: "Search charts, key figures and chart series",
    },
    "rc.search.tip": {
        nl: "Elke grafiek, plus kengetallen en reeksen — Ctrl+K",
        en: "Every chart, plus key figures and series — Ctrl+K",
    },
    "rc.calc.run": {
        nl: "Jaar simuleren",
        en: "Calculate year",
    },
    "rc.calc.aria": {
        nl: "Simuleer het jaar met de huidige invoer",
        en: "Calculate the year with the current inputs",
    },
    "rc.calc.rest": {
        nl: "Toont het laatst gesimuleerde resultaat",
        en: "Showing the last calculated result",
    },
    "rc.calc.stale": {
        nl: "{n} wijziging(en) nog niet gesimuleerd",
        en: "{n} change(s) not calculated yet",
    },
    "rc.calc.busy": {
        nl: "Bezig met simuleren…",
        en: "Calculating…",
    },
    "rc.calc.done": {
        nl: "Gesimuleerd ✓",
        en: "Calculated ✓",
    },

    // --- "This picture is outdated" (#213) -------------------------------------------------------------------
    // The Calculate button already says there is something to simulate, but it stands at the top of the screen
    // and is about the INPUT. These rows are about the other side: the charts on the right still draw the last
    // simulated year, and nothing on those charts said so. The wording follows `rc.calc.*` above: "simuleren",
    // not "doorrekenen".
    "rc.stale.badge": {
        nl: "Verouderd",
        en: "Outdated",
    },
    "rc.stale.title": {
        nl: "Verouderd resultaat",
        en: "Outdated result",
    },
    "rc.stale.why": {
        nl: "{n} wijziging(en) nog niet gesimuleerd — deze grafieken tonen het laatst gesimuleerde jaar.",
        en: "{n} change(s) not calculated yet — these charts show the last calculated year.",
    },
    "rc.stale.hint": {
        nl: "Wijs het beeld aan om het scherp te zien",
        en: "Point at the picture to see it sharp",
    },
    /** What a screen reader hears the moment the picture goes stale; the veil and the label are colour and shape only. */
    "rc.stale.status": {
        nl: "Let op: de getoonde resultaten zijn verouderd. Simuleer het jaar om ze bij te werken.",
        en: "Note: the results shown are outdated. Calculate the year to bring them up to date.",
    },
    "rc.opt.deadView": {
        nl: "{label} — niet beschikbaar",
        en: "{label} — not available",
    },
    "rc.tool.group": {
        nl: "Wat de muis in de grafiek doet",
        en: "What the pointer does on the chart",
    },
    "rc.tool.read": {
        nl: "Aflezen — waarden lezen door over de grafiek te bewegen",
        en: "Read — read values by hovering over the chart",
    },
    "rc.tool.zoom": {
        nl: "Zoomen — sleep naar rechts om in te zoomen, naar links om uit te zoomen; dubbelklik voor het hele bereik",
        en: "Zoom — drag right to zoom in, left to zoom out; double-click for the whole range",
    },
    "rc.tool.pan": {
        nl: "Verschuiven — sleep de grafiek door de tijd",
        en: "Pan — drag the chart through time",
    },
    "rc.tool.ylock": {
        nl: "Zelfde y-as — verbruik en productie op één schaal, zodat hun hoogtes te vergelijken zijn; uit schaalt elk paneel op zijn eigen piek",
        en: "Same y-axis — consumption and production on one scale, so their heights compare; off, each panel scales to its own peak",
    },
    "rc.tool.shadows": {
        nl: "Schaduwen op de kaart — te zien tijdens het afspelen op {speed} of langzamer",
        en: "Shadows on the map — shown while the year plays at {speed} or slower",
    },
    "rc.prof.noCarrierSeries": {
        nl: "Geen tijdreeks voor {carrier}",
        en: "No time series for {carrier}",
    },
    "rc.prof.noCarrierSeriesNote": {
        nl: "De engine levert alleen voor elektriciteit een reeks per kwartier. Gas, warmte, brandstof en waterstof hebben jaartotalen en maandbedragen, en niets per kwartier — er valt voor deze drager dus geen profiel te tekenen.",
        en: "The engine only serves a quarter-hourly series for electricity. Gas, heat, fuel and hydrogen have year totals and monthly amounts, and nothing per quarter hour — so there is no profile to draw for this carrier.",
    },
    "rc.prof.noYearSeries": {
        nl: "Geen jaarreeks voor consumptie en productie",
        en: "No year series for consumption and production",
    },
    "rc.prof.noYearSeriesNote": {
        nl: "Het jaarprofiel wordt per apparaat opgebouwd uit de asset-flow-reeksen van de motor, en deze doorrekening heeft er geen. Kies een piekweek of piekdag, of bekijk Import/Export voor het hele jaar.",
        en: "The year profile is built per device from the engine asset-flow series, and this run carries none. Pick a peak week or peak day, or use Import/Export for the whole year.",
    },
    /** The fold under the cards: the kengetallen that did not make the cards start out of sight. */
    "rc.kf.more": {
        nl: "Zie meer",
        en: "Show more",
    },
    "rc.kf.less": {
        nl: "Zie minder",
        en: "Show less",
    },
    "rc.kf.imported": {
        nl: "Geïmporteerd",
        en: "Imported",
    },
    "rc.kf.exported": {
        nl: "Geëxporteerd",
        en: "Exported",
    },
    "rc.tot.locallyGenerated": {
        nl: "Lokaal opgewekt",
        en: "Locally generated",
    },
    "rc.tot.externalSources": {
        nl: "Externe bronnen",
        en: "External sources",
    },
    "rc.tot.locallyUsed": {
        nl: "Lokaal gebruikt",
        en: "Locally used",
    },
    "rc.tot.returnedToGrid": {
        nl: "Teruggeleverd aan het net",
        en: "Returned to the grid",
    },
    "rc.tot.windowNote": {
        nl: "Gesommeerd over {what}: {hours} uur uit de kwartierreeks van de netto elektriciteitsbalans.",
        en: "Summed over {what}: {hours} hours out of the quarter-hour series of the net electricity balance.",
    },
    "rc.flows.note": {
        nl: "Altijd het hele jaar — Stromen heeft geen periode.",
        en: "Always the whole year — Flows has no period.",
    },
    "rc.grid.importLimit": {
        nl: "Afnamelimiet",
        en: "Offtake limit",
    },
    "rc.grid.exportLimit": {
        nl: "Terugleverlimiet",
        en: "Feed-in limit",
    },
    "rc.grid.importLimitUsed": {
        nl: "Afnamelimiet benut",
        en: "Offtake limit used",
    },
    "rc.grid.exportLimitUsed": {
        nl: "Terugleverlimiet benut",
        en: "Feed-in limit used",
    },
    "rc.grid.timeOverImport": {
        nl: "Tijd boven afnamelimiet",
        en: "Time over offtake limit",
    },
    "rc.grid.timeOverExport": {
        nl: "Tijd boven terugleverlimiet",
        en: "Time over feed-in limit",
    },
    "rc.grid.curvePeakOfftake": {
        nl: "{curve} — piek afname",
        en: "{curve} — peak offtake",
    },
    "rc.grid.curvePeakFeedin": {
        nl: "{curve} — piek invoeding",
        en: "{curve} — peak feed-in",
    },
    "rc.legend.mean": {
        nl: "gem. {kW} kW",
        en: "avg {kW} kW",
    },
    "rc.legend.hide": {
        nl: "Verbergen in de grafiek",
        en: "Hide in the chart",
    },
    // ── Per-connection profile split (multi-GC selection) ─────────────────────────────────────────────────
    "rc.prof.split.toggle": {
        nl: "Toon onderscheid tussen aansluitingen",
        en: "Show the connections separately",
    },
    "rc.prof.split.hint": {
        nl: "Stapelt dezelfde grafiek per aansluiting in plaats van als één totaal.",
        en: "Stacks the same chart per connection instead of as one total.",
    },

    "rc.prof.split.tooltipTotal": {
        nl: "totaal over {n} aansluitingen",
        en: "total over {n} connections",
    },
    "rc.prof.split.tooltipMore": {
        nl: "+ {n} kleinere aansluitingen",
        en: "+ {n} smaller connections",
    },
    "rc.prof.year.daily": {
        nl: "Dagwaarden — de motor bewaarde voor deze doorrekening geen kwartierprofiel (storeTotalAssetFlows staat uit), dus inzoomen levert geen fijner beeld op en is uitgeschakeld.",
        en: "Daily averages — the engine kept no quarter-hour profile for this run (storeTotalAssetFlows is off), so zooming in cannot reveal anything finer and is disabled.",
    },
    "rc.prof.year.full": {
        nl: "Kwartierwaarden over het hele jaar. Versleep de tijdbalk om in te zoomen; hoe smaller de selectie, hoe fijner de grafiek tekent.",
        en: "Quarter-hour values across the whole year. Drag the time bar to zoom in; the narrower the selection, the finer the chart draws.",
    },
    "rc.prof.split.repeatNote": {
        nl: "Meer dan tien aansluitingen: de kleuren herhalen zich. De legenda houdt ze uit elkaar met de naam en een arcering op de herhaalde vlakjes.",
        en: "More than ten connections: the colours repeat. The legend keeps them apart by name and by a hatch on the repeated swatches.",
    },
    "rc.legend.show": {
        nl: "Tonen in de grafiek",
        en: "Show in the chart",
    },
    "rc.export.tip": {
        nl: "Grafiek exporteren",
        en: "Export this chart",
    },
    "rc.short.consprod": {
        nl: "Cons/Prod",
        en: "Cons/Prod",
    },
    "rc.short.imexp": {
        nl: "Imp/Exp",
        en: "Imp/Exp",
    },
    "rc.short.peakWeekOfftake": {
        nl: "pw afname",
        en: "pk wk off",
    },
    "rc.short.peakWeekFeedin": {
        nl: "pw invoeding",
        en: "pk wk feed",
    },
    "rc.short.peakDayOfftake": {
        nl: "pd afname",
        en: "pk day off",
    },
    "rc.short.peakDayFeedin": {
        nl: "pd invoeding",
        en: "pk day feed",
    },
}
