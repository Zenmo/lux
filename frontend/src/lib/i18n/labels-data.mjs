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
    "results.chart.scenarioExport": {
        nl: "Scenario export",
        en: "Scenario export",
    },
    /** remake — OL_ChartTypes.ENERGY_COSTS */
    "results.chart.energyCosts": {
        nl: "Energiekosten",
        en: "Energy costs",
    },
    /** remake — OL_ChartTypes.CONNECTION_COSTS */
    "results.chart.connectionCosts": {
        nl: "Netaansluiting",
        en: "Grid connection",
    },
    /** remake — OL_ChartTypes.CAPEX_AND_OPEX */
    "results.chart.capexMaintenance": {
        nl: "CAPEX & Onderhoud",
        en: "CAPEX & Maintenance",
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
    /** lux2 — KPISUMMARY is in no remake mode list; the tiles live in the always-on strip */
    "results.chart.kpiSummary": {
        nl: "Kengetallen",
        en: "Key figures",
    },
    "results.chart.gto": {
        nl: "GTO",
        en: "GTO",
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
    "map.zoom.in": {
        nl: "Inzoomen",
        en: "Zoom in",
    },
    "map.zoom.out": {
        nl: "Uitzoomen",
        en: "Zoom out",
    },
    /** The tab on the map that opens both sets of layers. */
    "map.layers.title": {
        nl: "Kaartlagen",
        en: "Map layers",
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
    /** remake — OL_MapOverlayTypes.PV_PRODUCTION */
    "map.overlay.pvProduction": {
        nl: "PV opwek",
        en: "PV generation",
    },
    "map.overlay.selfConsumption": {
        nl: "Zelfconsumptie",
        en: "Self-consumption",
    },
    "map.overlay.gridImpact": {
        nl: "Netimpact",
        en: "Grid impact",
    },
    "map.overlay.gridImpact.direction": {
        nl: "Richting",
        en: "Direction",
    },
    "map.overlay.gridImpact.delivery": {
        nl: "Afname",
        en: "Offtake",
    },
    "map.overlay.gridImpact.feedin": {
        nl: "Teruglevering",
        en: "Feed-in",
    },
    "map.overlay.heatGrid": {
        nl: "Warmtenet",
        en: "Heat grid",
    },
    "map.overlay.heatGrid.level": {
        nl: "Niveau",
        en: "Level",
    },
    "map.overlay.heatGrid.root": {
        nl: "Totaal",
        en: "Total",
    },
    "map.overlay.heatGrid.transport": {
        nl: "Transport",
        en: "Transport",
    },
    "map.overlay.heatGrid.distribution": {
        nl: "Distributie",
        en: "Distribution",
    },
    "map.overlay.heatGrid.none": {
        nl: "geen warmtenet",
        en: "no heat grid",
    },
    "map.overlay.heatGrid.row.root": {
        nl: "Warmtenet",
        en: "Heat grid",
    },
    "map.overlay.heatGrid.row.transport": {
        nl: "Transportnet",
        en: "Transport network",
    },
    "map.overlay.heatGrid.row.distribution": {
        nl: "Distributienet",
        en: "Distribution network",
    },
    "map.overlay.heatGrid.many.root": {
        nl: "warmtenetten",
        en: "heat grids",
    },
    "map.overlay.heatGrid.many.transport": {
        nl: "transportnetten",
        en: "transport networks",
    },
    "map.overlay.heatGrid.many.distribution": {
        nl: "distributienetten",
        en: "distribution networks",
    },
    "map.overlay.heatStrategy": {
        nl: "Warmtestrategie",
        en: "Heat strategy",
    },
    "map.overlay.heatingType": {
        nl: "Warmte voorziening",
        en: "Heating type",
    },
    /** remake — OL_MapOverlayTypes.GRID_NEIGHBOURS */
    "map.overlay.gridNeighbours": {
        nl: "Netburen",
        en: "Grid neighbours",
    },
    "map.overlay.supplyAreas": {
        nl: "Voedingsgebieden",
        en: "Supply areas",
    },
    "map.overlay.supplyAreas.level": {
        nl: "Type netstation:",
        en: "Grid node type:",
    },
    /** remake — OL_MapOverlayTypes.CONGESTION */
    "map.overlay.congestion": {
        nl: "Congestie",
        en: "Congestion",
    },
    /** remake — OL_MapOverlayTypes.ENERGY_LABEL ("Energie\nlabel") */
    "map.overlay.energyLabel": {
        nl: "Energielabel",
        en: "Energy label",
    },
    /** remake — OL_MapOverlayTypes.PARKING_TYPE ("Parkeer-\ntype") */
    "map.overlay.parkingType": {
        nl: "Parkeertype",
        en: "Parking type",
    },
    /** remake — OL_MapOverlayTypes.CUSTOM; the placeholder text is verbatim, projects must override it */
    "map.overlay.custom": {
        nl: "OVERSCHRIJF DIT VELD",
        en: "OVERWRITE THIS FIELD",
    },
    /** remake — f_setMapOverlay error string for ELECTRICITY_CONSUMPTION / CONGESTION without a year run */
    "map.overlay.needsYearRun": {
        nl: "Dit overzicht wordt pas beschikbaar na het uitvoeren van een jaarsimulatie. In plaats daarvan is de standaard kaart geselecteerd.",
        en: "This overview only becomes available after running a year simulation. The default map has been selected instead.",
    },
    "map.overlay.unknown": {
        nl: "onbekend",
        en: "unknown",
    },
    /** remake — rb_mapOverlayLegend_congestion header + its three options, verbatim */
    "map.overlay.congestion.direction": {
        nl: "Type belasting:",
        en: "Load type:",
    },
    "map.overlay.congestion.afname": {
        nl: "Afname",
        en: "Delivery",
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
    /** What a screen reader calls the pop-up; it is not shown on screen. */
    "map.building.pickerHint": {
        nl: "Kies een adres, of bekijk het pandtotaal.",
        en: "Pick an address, or view the building total.",
    },
    /** remake — index 0 is the building total: a temporary coop over ALL contained connections */
    "map.building.accumulated": {
        nl: "Alle adressen samen",
        en: "All addresses together",
    },
    /** lux2 — the line at the top of the pop-up; picking for an energy hub has its own */
    "map.building.heading": {
        nl: "Aansluitingen binnen dit gebouw",
        en: "Connections in this building",
    },
    /** remake — f_switchSelectedGCInBuilding status text, "has address" branch */
    "map.building.viewingConnection": {
        nl: "Je kijkt naar: de aansluiting van {address}",
        en: "You are looking at: the grid connection of {address}",
    },
    /** remake — f_selectBuilding address fallback */
    "map.building.unknownAddress": {
        nl: "Onbekend adres",
        en: "Unknown address",
    },
    "map.building.close": {
        nl: "Sluiten",
        en: "Close",
    },
    "map.station.heading": {
        nl: "MS-lussen onder station {id}",
        en: "MV loops under station {id}",
    },
    "map.station.whole": {
        nl: "Hele station",
        en: "Whole station",
    },
    "map.station.pickerHint": {
        nl: "Kies een MS-lus, of bekijk het hele station.",
        en: "Pick an MV loop, or view the whole station.",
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
        nl: "Actieve filters",
        en: "Active filters",
    },
    /** old build — txt_activeFilters TextCode, empty branch (kept: the remake header is static, this line is not) */
    "filter.panel.noneActive": {
        nl: "Geen actieve filters.",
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
    /** lux2 — the tag on an active filter whose values the app works out itself */
    "filter.tag.derived": {
        nl: "afgeleid",
        en: "derived",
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
    /** lux2 — the two buttons of the pop-up that picks connections of one building for the manual selection */
    "filter.manual.confirm": {
        nl: "Bevestig",
        en: "Confirm",
    },
    "filter.manual.cancel": {
        nl: "Annuleer",
        en: "Cancel",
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
        nl: "Aansluitingen van woonhuizen.",
        en: "Grid connections of houses.",
    },
    /** remake — OL_FilterOptionsGC.COMPANIES */
    "filter.option.companies": {
        nl: "Bedrijfspanden",
        en: "Companies",
    },
    "filter.option.companies.note": {
        nl: "Aansluitingen van bedrijfspanden.",
        en: "Grid connections of companies.",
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
        nl: "EXACT: geïnstalleerd PV-vermogen > 0, per aansluiting uit /assets. De GIS-check houdt de slider-zonneparken buiten de selectie.",
        en: "EXACT: installed PV capacity > 0, per connection from /assets. The GIS check keeps the slider solar farms out of the selection.",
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
        nl: "Aansluitingen van dit type.",
        en: "Grid connections of this type.",
    },
    /** lux2 — what the filter calls each kind of connection; houses and companies use their option names */
    "filter.type.energyProduction": {
        nl: "Opweklocaties",
        en: "Generation sites",
    },
    "filter.type.gridBattery": {
        nl: "Batterijen",
        en: "Batteries",
    },
    "filter.type.publicCharger": {
        nl: "Publieke laadpalen",
        en: "Public charging points",
    },
    "filter.type.neighbourhood": {
        nl: "Buurten",
        en: "Neighbourhoods",
    },
    "filter.type.districtHeating": {
        nl: "Warmtenetten",
        en: "District heating",
    },
    "filter.type.energyConversion": {
        nl: "Energieconversie",
        en: "Energy conversion",
    },
    "filter.type.other": {
        nl: "Overige aansluitingen",
        en: "Other connections",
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
    /** lux2 — the standing hub's signpost on the map (EHubActiveBanner), the counterpart of the
        selection title above: the same band stays up while the hub is ACTIVE and says so passively */
    "ehub.title.active": {
        nl: "ENERGIEHUB",
        en: "ENERGY HUB",
    },
    /** lux2 — the rail's note while a hub stands: the ONE slider set addresses the hub's members
        instead of every connection in the dataset, on every type tab, and the rail says so */
    "ehub.rail.scope": {
        nl: "Deze schuifbalken hebben alleen effect op de {n} aansluitingen van de energiehub.",
        en: "These sliders only affect the {n} grid connections of the energy hub.",
    },
    "ehub.selection.prompt": {
        nl: "Klik de gebouwen aan die in de energiehub komen.",
        en: "Click the buildings that will join the energy hub.",
    },
    "ehub.selection.count": {
        nl: "{n} aansluitingen in de hub",
        en: "{n} grid connections in the hub",
    },
    /** lux2 — the line at the top of the pop-up that picks connections of one building for the hub */
    "ehub.selection.pickHeading": {
        nl: "Kies de aansluitingen binnen dit gebouw die je wilt toevoegen",
        en: "Pick the connections in this building that you want to add",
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
    "ehub.error.offline": {
        nl: "Geen verbinding met de Engine; capaciteitsdeling kan niet rekenen.",
        en: "No connection to the Engine; capacity sharing cannot compute.",
    },
    "ehub.error.request": {
        nl: "De engine gaf een fout terug.",
        en: "The engine returned an error.",
    },
    // A refusal of the engine that the screen writes in the chosen language. The English is the engine's own
    // sentence; the Dutch is its translation. {sender} is the owner of the connection that would give capacity.
    /** lux2 — only delivery is shared and the sender has too little of it */
    "ehub.refusal.capacitySharingDelivery": {
        nl: "Ongeldige instellingen voor capaciteitsdeling: {sender} heeft geen afnamecapaciteit van {kW} kW beschikbaar.",
        en: "Invalid Capacity Sharing settings, {sender} does not have a delivery capacity of {kW} kW available",
    },
    /** lux2 — delivery and feed-in are shared and the sender has too little delivery capacity */
    "ehub.refusal.nonFirmAtoDelivery": {
        nl: "Ongeldige instellingen voor non-firm ATO: {sender} heeft geen afnamecapaciteit van {kW} kW beschikbaar.",
        en: "Invalid Non-Firm ATO Settings, {sender} does not have a delivery capacity of {kW} kW available",
    },
    /** lux2 — the sender has too little feed-in capacity */
    "ehub.refusal.nonFirmAtoFeedin": {
        nl: "Ongeldige instellingen voor non-firm ATO: {sender} heeft geen terugleveringscapaciteit van {kW} kW beschikbaar.",
        en: "Invalid Non-Firm ATO Settings, {sender} does not have a feed in capacity of {kW} kW available",
    },
    /** lux2 — no two different connections were picked */
    "ehub.refusal.pickTwo": {
        nl: "Ongeldige instellingen voor capaciteitsdeling: kies twee verschillende aansluitingen.",
        en: "Invalid Capacity sharing contract settings, Please select two (different) gridconnections.",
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
    // rows below are what's actually shown today — the filter registry reads the `note2` keys.
    // The old rows are stale duplicates, kept only until someone removes them.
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
    "info.profielen.consprod.jaar.what": {
        nl: "Elektriciteitsverbruik en -productie over het jaar, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production over the year, stacked by asset category.",
    },
    "info.profielen.consprod.jaar.purpose": {
        nl: "Gebruik deze grafiek om seizoenspatronen in verbruik en productie te zien. Voor de piekweken of de netto netbelasting gebruik je beter de weergaven Piekweek of Import/Export.",
        en: "Use this chart to spot seasonal patterns in consumption and production. For the peak weeks or the net grid load, use the Peak week or Import/Export views instead.",
    },
    "info.profielen.consprod.jaar.read": {
        nl: "Verbruik (boven) en productie (onder) staan in aparte stapels, met één kleur per assetcategorie. De x-as beslaat het modeljaar. De y-as toont het gemiddelde vermogen in kW. De grafiek start op daggemiddelden; met de klokknop schakel je over naar kwartierwaarden. Klik op een legenda-item om die categorie uit de stapel te halen. Sleep over een gebied om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Consumption (top) and production (bottom) are shown as separate stacks, with one colour per asset category. The x-axis spans the model year. The y-axis shows average power in kW. The chart starts on daily averages; use the clock button to switch to 15-minute values. Click a legend entry to remove that category from the stack. Drag over an area to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.heat.what": {
        nl: "Het warmtegebruik van de huidige selectie in de gekozen periode, opgestapeld naar ruimteverwarming en warm water.",
        en: "The heat use of the current selection in the chosen period, stacked into space heating and hot water.",
    },
    "info.profielen.heat.purpose": {
        nl: "Gebruik deze grafiek om te zien wanneer de selectie warmte gebruikt en waarvoor. Waar die warmte vandaan komt, zie je bij Totalen, Warmte. Productie blijft leeg: de bronnen van warmte, zoals gasketels en warmtepompen, worden niet in de tijd bijgehouden.",
        en: "Use this chart to see when the selection uses heat and what for. Where that heat comes from is shown under Totals, Heat. Production stays empty: the sources of heat, such as gas boilers and heat pumps, are not tracked over time.",
    },
    "info.profielen.heat.read": {
        nl: "Het gebruik (boven) staat in een stapel met één kleur per soort gebruik; de productie (onder) blijft leeg. Over het jaar start de grafiek op daggemiddelden; met de klokknop schakel je over naar kwartierwaarden. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die band uit de stapel te halen. Sleep over een gebied om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Use (top) is shown as a stack with one colour per kind of use; production (bottom) stays empty. Over the year the chart starts on daily averages; use the clock button to switch to 15-minute values. The y-axis shows average power in kW. Click a legend entry to remove that band from the stack. Drag over an area to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.all.what": {
        nl: "De import en export van alle energiedragers van de huidige selectie in de gekozen periode, opgestapeld per energiedrager.",
        en: "The import and export of every energy carrier of the current selection in the chosen period, stacked by energy carrier.",
    },
    "info.profielen.all.purpose": {
        nl: "Gebruik deze grafiek om te zien wanneer de selectie elektriciteit, gas, diesel, waterstof of warmte van buiten haalt en wanneer ze die teruglevert. Energie die binnen de selectie wordt omgezet, zoals gas of elektriciteit in warmte, telt maar één keer mee: als de energiedrager waarmee ze binnenkomt. Voor hoeveel energie de selectie in totaal gebruikt en zelf opwekt kies je Consumptie/Productie. Voor de totalen per energiedrager gebruik je Totalen, Alle energiedragers.",
        en: "Use this chart to see when the selection takes electricity, gas, diesel, hydrogen or heat from outside and when it sends them back. Energy converted inside the selection, such as gas or electricity into heat, counts only once: as the carrier it comes in as. For how much energy the selection uses in total and generates itself, choose Consumption/Production. For the totals per energy carrier, use Totals, All energy carriers.",
    },
    "info.profielen.all.read": {
        nl: "Import (boven) en export (onder) staan in aparte stapels, met één kleur per energiedrager. Alleen wat de grens van de selectie passeert staat erin. Over het jaar toont de grafiek daggemiddelden. In een week of op een dag toont hij elektriciteit per kwartier en de andere energiedragers als daggemiddelde. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die band uit de stapel te halen. Sleep over een gebied om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Import (top) and export (bottom) are shown as separate stacks, with one colour per energy carrier. Only what crosses the boundary of the selection is shown. Over the year the chart shows daily averages. In a week or on a day it shows electricity per 15 minutes and the other energy carriers as daily averages. The y-axis shows average power in kW. Click a legend entry to remove that band from the stack. Drag over an area to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.all.consprod.what": {
        nl: "Hoeveel energie de huidige selectie in de gekozen periode in totaal verbruikt en zelf opwekt, over alle energiedragers samen.",
        en: "How much energy the current selection uses up in total and generates itself in the chosen period, across all energy carriers together.",
    },
    "info.profielen.all.consprod.purpose": {
        nl: "Gebruik deze grafiek om te zien hoeveel energie de selectie verbruikt en zelf opwekt, en wanneer. Energie die alleen wordt omgezet telt niet dubbel: de stroom van een warmtepomp en het gas van een ketel komen terug als warmte, en alleen die warmte en de verliezen tellen als verbruik. Wat een warmtepomp aan warmte levert bovenop de stroom die hij gebruikt, telt als primaire productie. Voor wat de selectie per energiedrager van buiten haalt en teruglevert kies je Import/Export. Voor elektriciteit per assetcategorie kies je de energiedrager Elektriciteit.",
        en: "Use this chart to see how much energy the selection uses up and generates itself, and when. Energy that is only converted does not count twice: the electricity of a heat pump and the gas of a boiler come back as heat, and only that heat and the losses count as consumption. The heat a heat pump delivers on top of the electricity it uses counts as primary production. For what the selection takes from outside and sends back per energy carrier, choose Import/Export. For electricity per asset category, choose the energy carrier Electricity.",
    },
    "info.profielen.all.consprod.read": {
        nl: "Het finale energieverbruik (boven) en de primaire energieproductie (onder) staan elk als één band. Over het jaar en in de piekweken en piekdagen toont de grafiek daggemiddelden. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die band te verbergen. Sleep over een gebied om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Final energy consumption (top) and primary energy production (bottom) are each shown as one band. Over the year and in the peak weeks and peak days the chart shows daily averages. The y-axis shows average power in kW. Click a legend entry to hide that band. Drag over an area to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.aansluitingen.selfcons.jaar.what": {
        nl: "De totale elektriciteitsconsumptie en -productie van de huidige selectie in de gekozen periode, opgedeeld in wat lokaal blijft en wat met het net wordt uitgewisseld.",
        en: "The total electricity consumption and production of the current selection in the chosen period, split into the part that stays local and the part exchanged with the grid.",
    },
    "info.aansluitingen.selfcons.jaar.purpose": {
        nl: "Gebruik deze grafiek om te zien hoeveel elektriciteit de selectie in totaal gebruikt en produceert, en hoeveel daarvan met het net wordt uitgewisseld: hoeveel van het verbruik uit lokale opwek komt, en hoeveel van de opwek lokaal wordt gebruikt. Voor waar het verbruik vandaan komt per assetcategorie gebruik je Apparaten. Voor wanneer import en export plaatsvinden gebruik je Import/Export bij Profielen.",
        en: "Use this chart to see how much electricity the selection uses and produces in total, and how much of it is exchanged with the grid: how much of the consumption comes from local generation, and how much of the generation is used locally. For where the consumption comes from per asset category, use Devices. For when import and export happen, use Import/Export under Profiles.",
    },
    "info.aansluitingen.selfcons.jaar.read": {
        nl: "De bovenste balk is het verbruik: het deel dat lokaal is opgewekt en het deel uit externe bronnen. De onderste balk is de productie: het deel dat lokaal wordt gebruikt en het deel dat aan het net wordt teruggeleverd. Beide balken hebben dezelfde schaal, dus je kunt hun lengtes vergelijken. Rechts van elke balk staat het totaal in MWh of GWh. Bij elk deel staat de hoeveelheid en het aandeel van de balk. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The top bar is consumption: the part generated locally and the part from external sources. The bottom bar is production: the part used locally and the part returned to the grid. Both bars use the same scale, so you can compare their lengths. The total of each bar is shown at its right in MWh or GWh. Each part shows its amount and its share of the bar. The export button saves the image or the raw data.",
    },
    "info.aansluitingen.apparaten.jaar.what": {
        nl: "De totalen van elektriciteitsverbruik en -productie per assetcategorie in de gekozen periode.",
        en: "The totals of electricity consumption and production per asset category in the chosen period.",
    },
    "info.aansluitingen.apparaten.jaar.purpose": {
        nl: "Gebruik deze grafiek om te zien waar het elektriciteitsverbruik vandaan komt en welke assets produceren. Voor het aandeel van het verbruik dat lokaal is opgewekt gebruik je Zelfconsumptie. Voor hoe de categorieën zich over de tijd ontwikkelen gebruik je Profielen, Consumptie/Productie.",
        en: "Use this chart to see where the electricity consumption comes from and which assets produce. For the share of consumption that is generated locally, use Self-consumption. For how the categories develop over time, use Profiles, Consumption/Production.",
    },
    "info.aansluitingen.apparaten.jaar.read": {
        nl: "De bovenste balk is het verbruik en de onderste balk is de productie. Elk deel is één assetcategorie, dezelfde categorieën als in de grafiek Profielen. Beide balken hebben dezelfde schaal, dus je kunt hun lengtes vergelijken. Rechts van elke balk staat het totaal in MWh of GWh. Bij elk deel staat de hoeveelheid en het aandeel van de balk. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The top bar is consumption and the bottom bar is production. Each part is one asset category, the same categories as in the Profiles chart. Both bars use the same scale, so you can compare their lengths. The total of each bar is shown at its right in MWh or GWh. Each part shows its amount and its share of the bar. The export button saves the image or the raw data.",
    },
    "info.aansluitingen.heat.what": {
        nl: "De totale warmtevraag van de huidige selectie in de gekozen periode, en waardoor die wordt gedekt.",
        en: "The total heat demand of the current selection in the chosen period, and what supplies it.",
    },
    "info.aansluitingen.heat.purpose": {
        nl: "Gebruik deze grafiek om te zien hoeveel warmte de selectie in totaal nodig heeft, waarvoor die warmte wordt gebruikt en waar ze vandaan komt.",
        en: "Use this chart to see how much heat the selection needs in total, what the heat is used for, and where it comes from.",
    },
    "info.aansluitingen.heat.read": {
        nl: "De bovenste balk is de warmtevraag, opgedeeld in bijvoorbeeld ruimteverwarming, warm tapwater en verliezen zoals die van gasbranders. De onderste balk zijn de bronnen die de vraag dekken, bijvoorbeeld gas, elektriciteit voor warmtepompen en warmte uit de omgeving. Rechts van elke balk staat het totaal in MWh of GWh. Bij elk deel staat de hoeveelheid en het aandeel van de balk. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The top bar is the heat demand, split into for example space heating, hot water and losses such as those of gas burners. The bottom bar is the sources that fulfil the demand, for example gas, electricity for heat pumps and heat from the surroundings. The total of each bar is shown at its right in MWh or GWh. Each part shows its amount and its share of the bar. The export button saves the image or the raw data.",
    },
    "info.aansluitingen.all.what": {
        nl: "De totale import en export van de huidige selectie in de gekozen periode, per energiedrager.",
        en: "The total import and export of the current selection in the chosen period, per energy carrier.",
    },
    "info.aansluitingen.all.purpose": {
        nl: "Gebruik deze grafiek om de totalen te zien van wat de selectie importeert en exporteert, over alle energiedragers zoals elektriciteit, gas, diesel en waterstof.",
        en: "Use this chart to see the totals of what the selection imports and exports, across all energy carriers such as electricity, gas, diesel and hydrogen.",
    },
    "info.aansluitingen.all.read": {
        nl: "De bovenste balk is de import en de onderste balk is de export, opgedeeld per energiedrager, zoals elektriciteit, gas, diesel en waterstof. Rechts van elke balk staat het totaal in MWh of GWh. Bij elk deel staat de hoeveelheid en het aandeel van de balk. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The top bar is import and the bottom bar is export, split per energy carrier, such as electricity, gas, diesel and hydrogen. The total of each bar is shown at its right in MWh or GWh. Each part shows its amount and its share of the bar. The export button saves the image or the raw data.",
    },
    "info.profielen.imexp.jaar.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net over het jaar: import boven nul, export onder nul.",
        en: "The net electricity exchange between the current selection and the grid over the year: import above zero, export below zero.",
    },
    "info.profielen.imexp.jaar.purpose": {
        nl: "Gebruik deze grafiek om te zien wanneer de huidige selectie elektriciteit van het net haalt en wanneer ze terugleveren, en hoe groot de netto netbelasting wordt. Voor de hoogste pieken gebruik je de weergaven Piekweek of Piekdag. Voor de oorzaak van de netbelasting, dus welke assets verbruiken en produceren, gebruik je Consumptie/Productie.",
        en: "Use this chart to see when the current selection takes electricity from the grid and when it feeds electricity back, and how large the net grid load gets. For the highest peaks, use the Peak week or Peak day views. For what causes the net grid load, meaning which assets consume and produce, use Consumption/Production.",
    },
    "info.profielen.imexp.jaar.read": {
        nl: "De grafiek toont de netto balans: import min export. Boven nul haalt de huidige selectie elektriciteit van het net, onder nul levert ze terug. Elektriciteit die binnen de selectie zelf wordt opgewekt en gebruikt, staat er niet in: alleen wat de grens van de selectie passeert. De x-as beslaat het modeljaar. De y-as toont het gemiddelde vermogen in kW. De grafiek start op daggemiddelden; met de klokknop schakel je over naar kwartierwaarden. Een gecontracteerde aansluitcapaciteit staat als rode horizontale lijn in de grafiek, gestippeld als de waarde een schatting is. De lijn is alleen te zien als hij binnen het bereik van de y-as valt. Klik op een legenda-item om die reeks te verbergen. Sleep over een stuk van de grafiek, of gebruik de balk eronder, om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows the net balance: import minus export. Above zero the current selection takes electricity from the grid, below zero it feeds electricity back. Electricity generated and used inside the selection does not appear, only what crosses the boundary of the selection. The x-axis spans the model year. The y-axis shows average power in kW. The chart starts on daily averages; use the clock button to switch to 15-minute values. A contracted connection capacity is drawn as a red horizontal line, dashed when the value is an estimate. The line is only visible if it falls within the range of the y-axis. Click a legend entry to hide that series. Drag over a section of the chart, or use the bar below it, to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.imexp.pwOfftake.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net in de week met de hoogste netto afname van het jaar, in kwartierwaarden.",
        en: "The net electricity exchange between the current selection and the grid in the week with the highest net offtake of the year, in 15-minute values.",
    },
    "info.profielen.imexp.pwOfftake.purpose": {
        nl: "Gebruik deze grafiek om te zien hoe de netbelasting zich ontwikkelt in de week van de hoogste netto afname: hoe lang de piek duurt en hoe hij zich verhoudt tot de aansluitcapaciteit. Voor het hele jaar gebruik je de Jaarweergave. Voor welke assets de piek veroorzaken gebruik je Consumptie/Productie van dezelfde piekweek.",
        en: "Use this chart to see how the net grid load develops in the week of highest net offtake: how long the peak lasts and how it compares to the connection capacity. For the whole year, use the Year view. For which assets cause the peak, use Consumption/Production for the same peak week.",
    },
    "info.profielen.imexp.pwFeedin.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net in de week met de hoogste netto invoeding van het jaar, in kwartierwaarden.",
        en: "The net electricity exchange between the current selection and the grid in the week with the highest net feed-in of the year, in 15-minute values.",
    },
    "info.profielen.imexp.pwFeedin.purpose": {
        nl: "Gebruik deze grafiek om te zien hoe de netbelasting zich ontwikkelt in de week van de hoogste netto invoeding: hoe lang de piek duurt en hoe hij zich verhoudt tot de aansluitcapaciteit. Voor het hele jaar gebruik je de Jaarweergave. Voor welke assets de piek veroorzaken gebruik je Consumptie/Productie van dezelfde piekweek.",
        en: "Use this chart to see how the net grid load develops in the week of highest net feed-in: how long the peak lasts and how it compares to the connection capacity. For the whole year, use the Year view. For which assets cause the peak, use Consumption/Production for the same peak week.",
    },
    "info.profielen.imexp.pw.read": {
        nl: "De grafiek toont de netto balans in kwartierwaarden: import min export. Boven nul haalt de huidige selectie elektriciteit van het net, onder nul levert ze terug. Elektriciteit die binnen de selectie zelf wordt opgewekt en gebruikt, staat er niet in: alleen wat de grens van de selectie passeert. De x-as beslaat de 7 dagen rond het piekmoment. De y-as toont het gemiddelde vermogen in kW. Een gecontracteerde aansluitcapaciteit staat als rode horizontale lijn in de grafiek, gestippeld als de waarde een schatting is. De lijn is alleen te zien als hij binnen het bereik van de y-as valt. Klik op een legenda-item om die reeks te verbergen. Sleep over een stuk van de grafiek om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows the net balance in 15-minute values: import minus export. Above zero the current selection takes electricity from the grid, below zero it feeds electricity back. Electricity generated and used inside the selection does not appear, only what crosses the boundary of the selection. The x-axis spans the 7 days around the peak moment. The y-axis shows average power in kW. A contracted connection capacity is drawn as a red horizontal line, dashed when the value is an estimate. The line is only visible if it falls within the range of the y-axis. Click a legend entry to hide that series. Drag over a section of the chart to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.imexp.pdOfftake.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net op de dag met de hoogste netto afname van het jaar, in kwartierwaarden.",
        en: "The net electricity exchange between the current selection and the grid on the day with the highest net offtake of the year, in 15-minute values.",
    },
    "info.profielen.imexp.pdOfftake.purpose": {
        nl: "Gebruik deze grafiek om de netbelasting op de dag van de hoogste netto afname van dichtbij te bekijken. Voor het hele jaar gebruik je de Jaarweergave. Voor welke assets de piek veroorzaken gebruik je Consumptie/Productie van dezelfde piekdag.",
        en: "Use this chart to take a closer look at the net grid load on the day of highest net offtake. For the whole year, use the Year view. For which assets cause the peak, use Consumption/Production for the same peak day.",
    },
    "info.profielen.imexp.pdFeedin.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net op de dag met de hoogste netto invoeding van het jaar, in kwartierwaarden.",
        en: "The net electricity exchange between the current selection and the grid on the day with the highest net feed-in of the year, in 15-minute values.",
    },
    "info.profielen.imexp.pdFeedin.purpose": {
        nl: "Gebruik deze grafiek om de netbelasting op de dag van de hoogste netto invoeding van dichtbij te bekijken. Voor het hele jaar gebruik je de Jaarweergave. Voor welke assets de piek veroorzaken gebruik je Consumptie/Productie van dezelfde piekdag.",
        en: "Use this chart to take a closer look at the net grid load on the day of highest net feed-in. For the whole year, use the Year view. For which assets cause the peak, use Consumption/Production for the same peak day.",
    },
    "info.profielen.imexp.pd.read": {
        nl: "De grafiek toont de netto balans in kwartierwaarden: import min export. Boven nul haalt de huidige selectie elektriciteit van het net, onder nul levert ze terug. Elektriciteit die binnen de selectie zelf wordt opgewekt en gebruikt, staat er niet in: alleen wat de grens van de selectie passeert. De x-as beslaat de 24 uur van de piekdag. De y-as toont het gemiddelde vermogen in kW. Een gecontracteerde aansluitcapaciteit staat als rode horizontale lijn in de grafiek, gestippeld als de waarde een schatting is. De lijn is alleen te zien als hij binnen het bereik van de y-as valt. Klik op een legenda-item om die reeks te verbergen. Sleep over een stuk van de grafiek om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows the net balance in 15-minute values: import minus export. Above zero the current selection takes electricity from the grid, below zero it feeds electricity back. Electricity generated and used inside the selection does not appear, only what crosses the boundary of the selection. The x-axis spans the 24 hours of the peak day. The y-axis shows average power in kW. A contracted connection capacity is drawn as a red horizontal line, dashed when the value is an estimate. The line is only visible if it falls within the range of the y-axis. Click a legend entry to hide that series. Drag over a section of the chart to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.imexp.wZomer.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net in een typische zomerweek, in kwartierwaarden.",
        en: "The net electricity exchange between the current selection and the grid in a typical summer week, in 15-minute values.",
    },
    "info.profielen.imexp.wZomer.purpose": {
        nl: "Gebruik deze grafiek om de netbelasting in een typische zomerweek van dichtbij te bekijken. Het is steeds dezelfde week, zodat je scenario's consistent kunt vergelijken. Voor het hele jaar gebruik je de Jaarweergave. Voor welke assets de netbelasting veroorzaken gebruik je Consumptie/Productie van dezelfde week.",
        en: "Use this chart to take a closer look at the net grid load in a typical summer week. It is always the same week, so you can compare scenarios consistently. For the whole year, use the Year view. For which assets cause the net grid load, use Consumption/Production for the same week.",
    },
    "info.profielen.imexp.wWinter.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net in een typische winterweek, in kwartierwaarden.",
        en: "The net electricity exchange between the current selection and the grid in a typical winter week, in 15-minute values.",
    },
    "info.profielen.imexp.wWinter.purpose": {
        nl: "Gebruik deze grafiek om de netbelasting in een typische winterweek van dichtbij te bekijken. Het is steeds dezelfde week, zodat je scenario's consistent kunt vergelijken. Voor het hele jaar gebruik je de Jaarweergave. Voor welke assets de netbelasting veroorzaken gebruik je Consumptie/Productie van dezelfde week.",
        en: "Use this chart to take a closer look at the net grid load in a typical winter week. It is always the same week, so you can compare scenarios consistently. For the whole year, use the Year view. For which assets cause the net grid load, use Consumption/Production for the same week.",
    },
    "info.profielen.imexp.w.read": {
        nl: "De grafiek toont de netto balans in kwartierwaarden: import min export. Boven nul haalt de huidige selectie elektriciteit van het net, onder nul levert ze terug. Elektriciteit die binnen de selectie zelf wordt opgewekt en gebruikt, staat er niet in: alleen wat de grens van de selectie passeert. De x-as beslaat de 7 dagen van de week. De y-as toont het gemiddelde vermogen in kW. Een gecontracteerde aansluitcapaciteit staat als rode horizontale lijn in de grafiek, gestippeld als de waarde een schatting is. De lijn is alleen te zien als hij binnen het bereik van de y-as valt. Klik op een legenda-item om die reeks te verbergen. Sleep over een stuk van de grafiek om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows the net balance in 15-minute values: import minus export. Above zero the current selection takes electricity from the grid, below zero it feeds electricity back. Electricity generated and used inside the selection does not appear, only what crosses the boundary of the selection. The x-axis spans the 7 days of the week. The y-axis shows average power in kW. A contracted connection capacity is drawn as a red horizontal line, dashed when the value is an estimate. The line is only visible if it falls within the range of the y-axis. Click a legend entry to hide that series. Drag over a section of the chart to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.imexp.dZomer.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net op een typische zomerdag, in kwartierwaarden.",
        en: "The net electricity exchange between the current selection and the grid on a typical summer day, in 15-minute values.",
    },
    "info.profielen.imexp.dZomer.purpose": {
        nl: "Gebruik deze grafiek om de netbelasting op een typische zomerdag van dichtbij te bekijken. Het is steeds dezelfde week, zodat je scenario's consistent kunt vergelijken. Voor het hele jaar gebruik je de Jaarweergave. Voor welke assets de netbelasting veroorzaken gebruik je Consumptie/Productie van dezelfde dag.",
        en: "Use this chart to take a closer look at the net grid load on a typical summer day. It always comes from the same week, so you can compare scenarios consistently. For the whole year, use the Year view. For which assets cause the net grid load, use Consumption/Production for the same day.",
    },
    "info.profielen.imexp.dWinter.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net op een typische winterdag, in kwartierwaarden.",
        en: "The net electricity exchange between the current selection and the grid on a typical winter day, in 15-minute values.",
    },
    "info.profielen.imexp.dWinter.purpose": {
        nl: "Gebruik deze grafiek om de netbelasting op een typische winterdag van dichtbij te bekijken. Het is steeds dezelfde week, zodat je scenario's consistent kunt vergelijken. Voor het hele jaar gebruik je de Jaarweergave. Voor welke assets de netbelasting veroorzaken gebruik je Consumptie/Productie van dezelfde dag.",
        en: "Use this chart to take a closer look at the net grid load on a typical winter day. It always comes from the same week, so you can compare scenarios consistently. For the whole year, use the Year view. For which assets cause the net grid load, use Consumption/Production for the same day.",
    },
    "info.profielen.imexp.d.read": {
        nl: "De grafiek toont de netto balans in kwartierwaarden: import min export. Boven nul haalt de huidige selectie elektriciteit van het net, onder nul levert ze terug. Elektriciteit die binnen de selectie zelf wordt opgewekt en gebruikt, staat er niet in: alleen wat de grens van de selectie passeert. De x-as beslaat de 24 uur van de dag. De y-as toont het gemiddelde vermogen in kW. Een gecontracteerde aansluitcapaciteit staat als rode horizontale lijn in de grafiek, gestippeld als de waarde een schatting is. De lijn is alleen te zien als hij binnen het bereik van de y-as valt. Klik op een legenda-item om die reeks te verbergen. Sleep over een stuk van de grafiek om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows the net balance in 15-minute values: import minus export. Above zero the current selection takes electricity from the grid, below zero it feeds electricity back. Electricity generated and used inside the selection does not appear, only what crosses the boundary of the selection. The x-axis spans the 24 hours of the day. The y-axis shows average power in kW. A contracted connection capacity is drawn as a red horizontal line, dashed when the value is an estimate. The line is only visible if it falls within the range of the y-axis. Click a legend entry to hide that series. Drag over a section of the chart to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.consprod.live.what": {
        nl: "Elektriciteitsverbruik en -productie van de huidige selectie, opgestapeld per assetcategorie, direct bijgewerkt terwijl je de instellingen aanpast.",
        en: "Electricity consumption and production of the current selection, stacked by asset category, updating directly as you change the settings.",
    },
    "info.profielen.consprod.live.purpose": {
        nl: "Gebruik deze grafiek voor direct resultaat terwijl je met de instellingen links speelt. Voeg bijvoorbeeld zonnepanelen toe en zie meteen de productie verschijnen, zonder eerst een jaarsimulatie af te wachten. Voor het effect over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart for immediate feedback while you play with the settings on the left. For example, add solar panels and see the production appear right away, without waiting for a full-year simulation first. For the effect over the whole year, use the Year view.",
    },
    "info.profielen.consprod.live.read": {
        nl: "Verbruik (boven) en productie (onder) staan in aparte stapels, met één kleur per assetcategorie. De x-as loopt over de laatste week of de laatste dag tot nu. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die categorie uit de stapel te halen.",
        en: "Consumption (top) and production (bottom) are shown as separate stacks, with one colour per asset category. The x-axis covers the last week or the last day up to now. The y-axis shows average power in kW. Click a legend entry to remove that category from the stack.",
    },
    "info.profielen.consprod.live.heat.what": {
        nl: "Het warmtegebruik van de huidige selectie voor ruimteverwarming en warm water, en de opgewekte zonnewarmte, direct bijgewerkt terwijl je de instellingen aanpast.",
        en: "Heat use of the current selection for space heating and hot water, and the solar heat it produces, updating directly as you change the settings.",
    },
    "info.profielen.consprod.live.heat.purpose": {
        nl: "Gebruik deze grafiek om direct te zien wanneer de selectie warmte vraagt, bijvoorbeeld na het aanpassen van de isolatie, zonder eerst een jaarsimulatie af te wachten. Voor het effect over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to see right away when the selection needs heat, for example after changing the insulation, without waiting for a full-year simulation first. For the effect over the whole year, use the Year view.",
    },
    "info.profielen.consprod.live.heat.read": {
        nl: "Gebruik (boven) en zonnewarmte (onder) staan in aparte stapels, met één kleur per gebruik. Warmte uit een warmtenet staat hier niet apart: die levert dezelfde warmte die verwarming en warm water gebruiken. Je vindt hem bij Alle energiedragers. De x-as loopt over de laatste week of de laatste dag tot nu. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die reeks uit de stapel te halen.",
        en: "Use (top) and solar heat (bottom) are shown as separate stacks, with one colour per use. Heat from a heat network is not shown separately here: it delivers the same heat that heating and hot water use. You find it under All energy carriers. The x-axis covers the last week or the last day up to now. The y-axis shows average power in kW. Click a legend entry to remove that series from the stack.",
    },
    "info.profielen.consprod.live.all.what": {
        nl: "Hoeveel energie de huidige selectie in totaal verbruikt en zelf opwekt, over alle energiedragers samen, direct bijgewerkt terwijl je de instellingen aanpast.",
        en: "How much energy the current selection uses up in total and generates itself, across all energy carriers together, updating directly as you change the settings.",
    },
    "info.profielen.consprod.live.all.purpose": {
        nl: "Gebruik deze grafiek om direct te zien hoeveel energie de selectie in totaal gebruikt en zelf opwekt, bijvoorbeeld na het vervangen van een gasketel door een warmtepomp: het verbruik daalt met de verliezen van de ketel en de warmtepomp wekt omgevingswarmte op. Voor het effect over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to see right away how much energy the selection uses in total and generates itself, for example after replacing a gas boiler with a heat pump: the consumption drops by the boiler's losses and the heat pump draws in ambient heat. For the effect over the whole year, use the Year view.",
    },
    "info.profielen.consprod.live.all.read": {
        nl: "Het finale energieverbruik (boven) en de primaire energieproductie (onder) staan elk als één band. Energie die binnen de selectie wordt omgezet telt maar één keer mee. De x-as loopt over de laatste week of de laatste dag tot nu. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die reeks te verbergen.",
        en: "Final energy consumption (top) and primary energy production (bottom) are each shown as one band. Energy converted inside the selection counts only once. The x-axis covers the last week or the last day up to now. The y-axis shows average power in kW. Click a legend entry to hide that series.",
    },
    "info.profielen.imexp.live.all.what": {
        nl: "De import en export van alle energiedragers van de huidige selectie, per energiedrager, direct bijgewerkt terwijl je de instellingen aanpast.",
        en: "The import and export of every energy carrier of the current selection, per carrier, updating directly as you change the settings.",
    },
    "info.profielen.imexp.live.all.purpose": {
        nl: "Gebruik deze grafiek om direct te zien wat de selectie van buiten haalt en teruglevert, bijvoorbeeld na het vervangen van een gasketel door een warmtepomp: de gasimport verdwijnt en de elektriciteitsimport groeit. Voor het effect over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to see right away what the selection takes from outside and sends back, for example after replacing a gas boiler with a heat pump: the gas import disappears and the electricity import grows. For the effect over the whole year, use the Year view.",
    },
    "info.profielen.imexp.live.all.read": {
        nl: "Import (boven) en export (onder) staan in aparte stapels, met één kleur per energiedrager. Energie die binnen de selectie wordt omgezet, zoals gas in warmte door een ketel, telt maar één keer mee: als de energiedrager waarmee ze binnenkomt. De x-as loopt over de laatste week of de laatste dag tot nu. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die reeks uit de stapel te halen.",
        en: "Import (top) and export (bottom) are shown as separate stacks, with one colour per energy carrier. Energy converted inside the selection, such as gas into heat by a boiler, counts only once: as the carrier it comes in as. The x-axis covers the last week or the last day up to now. The y-axis shows average power in kW. Click a legend entry to remove that series from the stack.",
    },
    "info.profielen.imexp.live.what": {
        nl: "De netto uitwisseling van elektriciteit tussen de huidige selectie en het net, direct bijgewerkt terwijl je de instellingen aanpast.",
        en: "The net electricity exchange between the current selection and the grid, updating directly as you change the settings.",
    },
    "info.profielen.imexp.live.purpose": {
        nl: "Gebruik deze grafiek voor direct resultaat terwijl je met de instellingen links speelt. Voeg bijvoorbeeld zonnepanelen toe en zie meteen hoe de netbelasting verandert, zonder eerst een jaarsimulatie af te wachten. Voor het effect over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart for immediate feedback while you play with the settings on the left. For example, add solar panels and see right away how the net grid load changes, without waiting for a full-year simulation first. For the effect over the whole year, use the Year view.",
    },
    "info.profielen.imexp.live.read": {
        nl: "De grafiek toont de netto balans: import min export. Boven nul haalt de huidige selectie elektriciteit van het net, onder nul levert ze terug. Elektriciteit die binnen de selectie zelf wordt opgewekt en gebruikt, staat er niet in: alleen wat de grens van de selectie passeert. De x-as loopt over de laatste week of de laatste dag tot nu. De y-as toont het gemiddelde vermogen in kW. Een gecontracteerde aansluitcapaciteit staat als rode horizontale lijn in de grafiek, gestippeld als de waarde een schatting is. De lijn is alleen te zien als hij binnen het bereik van de y-as valt. Klik op een legenda-item om die reeks te verbergen.",
        en: "The chart shows the net balance: import minus export. Above zero the current selection takes electricity from the grid, below zero it feeds electricity back. Electricity generated and used inside the selection does not appear, only what crosses the boundary of the selection. The x-axis covers the last week or the last day up to now. The y-axis shows average power in kW. A contracted connection capacity is drawn as a red horizontal line, dashed when the value is an estimate. The line is only visible if it falls within the range of the y-axis. Click a legend entry to hide that series.",
    },
    "info.profielen.consprod.pwOfftake.what": {
        nl: "Elektriciteitsverbruik en -productie in de week met de hoogste netto afname van het net, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production in the week with the highest net grid offtake, stacked by asset category.",
    },
    "info.profielen.consprod.pwOfftake.purpose": {
        nl: "Gebruik deze grafiek om te zien welke assetcategorieën actief zijn in de week van de hoogste netto afname. Voor de netto netbelasting zelf gebruik je de weergave Import/Export van dezelfde piekweek. Voor seizoenspatronen over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to see which asset categories are active in the week of highest net grid offtake. For the net grid load itself, use the Import/Export view of the same peak week. For seasonal patterns over the whole year, use the Year view.",
    },
    "info.profielen.consprod.pwFeedin.what": {
        nl: "Elektriciteitsverbruik en -productie in de week met de hoogste netto invoeding op het net, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production in the week with the highest net grid feed-in, stacked by asset category.",
    },
    "info.profielen.consprod.pwFeedin.purpose": {
        nl: "Gebruik deze grafiek om te zien welke assetcategorieën actief zijn in de week van de hoogste netto invoeding. Voor de netto netbelasting zelf gebruik je de weergave Import/Export van dezelfde piekweek. Voor seizoenspatronen over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to see which asset categories are active in the week of highest net grid feed-in. For the net grid load itself, use the Import/Export view of the same peak week. For seasonal patterns over the whole year, use the Year view.",
    },
    "info.profielen.consprod.pw.read": {
        nl: "Verbruik (boven) en productie (onder) staan in aparte stapels, met één kleur per assetcategorie. De x-as beslaat de 7 dagen rond het piekmoment, in kwartierwaarden. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die categorie uit de stapel te halen. Sleep over een gebied om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Consumption (top) and production (bottom) are shown as separate stacks, with one colour per asset category. The x-axis spans the 7 days around the peak moment, in 15-minute values. The y-axis shows average power in kW. Click a legend entry to remove that category from the stack. Drag over an area to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.consprod.pdOfftake.what": {
        nl: "Elektriciteitsverbruik en -productie op de dag met de hoogste netto afname van het net, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production on the day with the highest net grid offtake, stacked by asset category.",
    },
    "info.profielen.consprod.pdOfftake.purpose": {
        nl: "Gebruik deze grafiek om te zien welke assetcategorieën actief zijn op de dag van de hoogste netto afname. Voor de netto netbelasting zelf gebruik je de weergave Import/Export van dezelfde piekdag. Voor seizoenspatronen over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to see which asset categories are active on the day of highest net grid offtake. For the net grid load itself, use the Import/Export view of the same peak day. For seasonal patterns over the whole year, use the Year view.",
    },
    "info.profielen.consprod.pdFeedin.what": {
        nl: "Elektriciteitsverbruik en -productie op de dag met de hoogste netto invoeding op het net, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production on the day with the highest net grid feed-in, stacked by asset category.",
    },
    "info.profielen.consprod.pdFeedin.purpose": {
        nl: "Gebruik deze grafiek om te zien welke assetcategorieën actief zijn op de dag van de hoogste netto invoeding. Voor de netto netbelasting zelf gebruik je de weergave Import/Export van dezelfde piekdag. Voor seizoenspatronen over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to see which asset categories are active on the day of highest net grid feed-in. For the net grid load itself, use the Import/Export view of the same peak day. For seasonal patterns over the whole year, use the Year view.",
    },
    "info.profielen.consprod.pd.read": {
        nl: "Verbruik (boven) en productie (onder) staan in aparte stapels, met één kleur per assetcategorie. De x-as beslaat de 24 uur van de piekdag, in kwartierwaarden. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die categorie uit de stapel te halen. Sleep over een gebied om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Consumption (top) and production (bottom) are shown as separate stacks, with one colour per asset category. The x-axis spans the 24 hours of the peak day, in 15-minute values. The y-axis shows average power in kW. Click a legend entry to remove that category from the stack. Drag over an area to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.consprod.wZomer.what": {
        nl: "Elektriciteitsverbruik en -productie in een typische zomerweek, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production in a typical summer week, stacked by asset category.",
    },
    "info.profielen.consprod.wZomer.purpose": {
        nl: "Gebruik deze grafiek om het typische zomerpatroon van dichtbij te bekijken. Het is steeds dezelfde week, zodat je scenario's consistent kunt vergelijken. Voor de netto netbelasting gebruik je de weergave Import/Export van dezelfde week. Voor seizoenspatronen over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to take a closer look at the typical summer pattern. It is always the same week, so you can compare scenarios consistently. For the net grid load, use the Import/Export view of the same week. For seasonal patterns over the whole year, use the Year view.",
    },
    "info.profielen.consprod.wWinter.what": {
        nl: "Elektriciteitsverbruik en -productie in een typische winterweek, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production in a typical winter week, stacked by asset category.",
    },
    "info.profielen.consprod.wWinter.purpose": {
        nl: "Gebruik deze grafiek om het typische winterpatroon van dichtbij te bekijken. Het is steeds dezelfde week, zodat je scenario's consistent kunt vergelijken. Voor de netto netbelasting gebruik je de weergave Import/Export van dezelfde week. Voor seizoenspatronen over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to take a closer look at the typical winter pattern. It is always the same week, so you can compare scenarios consistently. For the net grid load, use the Import/Export view of the same week. For seasonal patterns over the whole year, use the Year view.",
    },
    "info.profielen.consprod.w.read": {
        nl: "Verbruik (boven) en productie (onder) staan in aparte stapels, met één kleur per assetcategorie. De x-as beslaat de 7 dagen van de week, in kwartierwaarden. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die categorie uit de stapel te halen. Sleep over een gebied om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Consumption (top) and production (bottom) are shown as separate stacks, with one colour per asset category. The x-axis spans the 7 days of the week, in 15-minute values. The y-axis shows average power in kW. Click a legend entry to remove that category from the stack. Drag over an area to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.consprod.d.read": {
        nl: "Verbruik (boven) en productie (onder) staan in aparte stapels, met één kleur per assetcategorie. De x-as beslaat de 24 uur van de dag, in kwartierwaarden. De y-as toont het gemiddelde vermogen in kW. Klik op een legenda-item om die categorie uit de stapel te halen. Sleep over een gebied om op de x-as in te zoomen en dubbelklik om weer uit te zoomen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Consumption (top) and production (bottom) are shown as separate stacks, with one colour per asset category. The x-axis spans the 24 hours of the day, in 15-minute values. The y-axis shows average power in kW. Click a legend entry to remove that category from the stack. Drag over an area to zoom the x-axis, and double-click to zoom back out. The export button saves the image or the raw data.",
    },
    "info.profielen.consprod.dZomer.what": {
        nl: "Elektriciteitsverbruik en -productie op een typische zomerdag, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production on a typical summer day, stacked by asset category.",
    },
    "info.profielen.consprod.dZomer.purpose": {
        nl: "Gebruik deze grafiek om een typische zomerdag van dichtbij te bekijken. Het is steeds dezelfde week, zodat je scenario's consistent kunt vergelijken. Voor de netto netbelasting gebruik je de weergave Import/Export van dezelfde dag. Voor seizoenspatronen over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to take a closer look at a typical summer day. It always comes from the same week, so you can compare scenarios consistently. For the net grid load, use the Import/Export view of the same day. For seasonal patterns over the whole year, use the Year view.",
    },
    "info.profielen.consprod.dWinter.what": {
        nl: "Elektriciteitsverbruik en -productie op een typische winterdag, opgestapeld per assetcategorie.",
        en: "Electricity consumption and production on a typical winter day, stacked by asset category.",
    },
    "info.profielen.consprod.dWinter.purpose": {
        nl: "Gebruik deze grafiek om een typische winterdag van dichtbij te bekijken. Het is steeds dezelfde week, zodat je scenario's consistent kunt vergelijken. Voor de netto netbelasting gebruik je de weergave Import/Export van dezelfde dag. Voor seizoenspatronen over het hele jaar gebruik je de Jaarweergave.",
        en: "Use this chart to take a closer look at a typical winter day. It always comes from the same week, so you can compare scenarios consistently. For the net grid load, use the Import/Export view of the same day. For seasonal patterns over the whole year, use the Year view.",
    },
    "info.aansluitingen.what": {
        nl: "Energietotalen van de huidige selectie, weergegeven als balken.",
        en: "Energy totals of the current selection, shown as bars.",
    },
    "info.aansluitingen.read": {
        nl: "Elke balk is opgedeeld in delen. Bij elk deel staat de hoeveelheid en het aandeel van de balk. Rechts van de balk staat het totaal in MWh of GWh. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Each bar is split into parts. Each part shows its amount and its share of the bar. The total of the bar is shown at its right in MWh or GWh. The export button saves the image or the raw data.",
    },
    "info.netbelasting.duurkromme.jaar.what": {
        nl: "De belastingduurkromme van de huidige selectie: alle kwartierwaarden van het jaar, gesorteerd van hoogste afname naar hoogste teruglevering.",
        en: "The load duration curve of the current selection: all 15-minute values of the year, sorted from highest offtake to highest feed-in.",
    },
    "info.netbelasting.duurkromme.jaar.purpose": {
        nl: "Gebruik deze grafiek om de benutting van de netcapaciteit te zien: hoe vaak de belasting dicht bij de piek blijft, hoe lang ze boven de aansluitcapaciteit uitkomt en of afname of teruglevering de beperkende factor is. Voor wanneer de pieken optreden gebruik je Profielen, Import/Export of Balans.",
        en: "Use this chart to see the grid capacity utilization: how often the load stays near its peak, how long it is above the connection capacity, and whether offtake or feed-in is the bottleneck. For when the peaks happen, use Profiles, Import/Export or Balance.",
    },
    "info.netbelasting.duurkromme.jaar.read": {
        nl: "De x-as is de duur in uren (0 tot 8.760) en de y-as is het vermogen in kW. Afname staat boven nul en teruglevering eronder. De curve begint links met de hoogste afname en eindigt rechts met de hoogste teruglevering; een vlakkere curve betekent een gelijkmatigere belasting. De rode horizontale lijnen zijn de gecontracteerde capaciteit voor afname en teruglevering, gestippeld als de waarde een schatting is. De tegels boven de grafiek tonen de piekafname en de piekteruglevering van het jaar. Onder Zie meer staat hoeveel van elke capaciteitsgrens wordt benut en hoeveel uur de belasting erboven komt. Klik op een legenda-item om een curve te verbergen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The x-axis is duration in hours (0 to 8,760) and the y-axis is power in kW. Offtake is above zero and feed-in below. The curve starts on the left with the highest offtake and ends on the right with the highest feed-in; a flatter curve means a more even load. The red horizontal lines are the contracted capacity for offtake and feed-in, dashed when the value is an estimate. The tiles above the chart show the peak offtake and peak feed-in of the year. 'See more' adds how much of each capacity limit is used and for how many hours the load is above it. Click a legend entry to hide a curve. The export button saves the image or the raw data.",
    },
    "info.netbelasting.duurkromme.seizoen.what": {
        nl: "De belastingduurkrommes van de huidige selectie voor de week rond de hoogste afname en de week rond de hoogste teruglevering van het jaar, elk gesorteerd van hoogste afname naar hoogste teruglevering.",
        en: "The load duration curves of the current selection for the week around the highest offtake and the week around the highest feed-in of the year, each sorted from highest offtake to highest feed-in.",
    },
    "info.netbelasting.duurkromme.seizoen.purpose": {
        nl: "Gebruik deze grafiek om de benutting van de netcapaciteit te zien in de weken die het net het zwaarst belasten: hoe vaak de belasting dicht bij de piek blijft, hoe lang ze boven de aansluitcapaciteit uitkomt en of afname of teruglevering de beperkende factor is. Voor het hele jaar gebruik je de jaarweergave.",
        en: "Use this chart to see the grid capacity utilization in the weeks that put the most strain on the grid: how often the load stays near its peak, how long it is above the connection capacity, and whether offtake or feed-in is the bottleneck. For the whole year, use the year view.",
    },
    "info.netbelasting.duurkromme.seizoen.read": {
        nl: "De grafiek toont twee curves: één voor de week rond de hoogste afname en één voor de week rond de hoogste teruglevering. De x-as is de duur in uren en de y-as is het vermogen in kW. Afname staat boven nul en teruglevering eronder. Elke curve begint links met de hoogste afname en eindigt rechts met de hoogste teruglevering. De rode horizontale lijnen zijn de gecontracteerde capaciteit voor afname en teruglevering, gestippeld als de waarde een schatting is. De tegels boven de grafiek tonen de piekafname en de piekteruglevering van het hele jaar. Onder Zie meer staan de piekafname en piekteruglevering van elke curve, hoeveel van elke capaciteitsgrens wordt benut en hoeveel uur de belasting erboven komt. Klik op een legenda-item om een curve te verbergen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows two curves: one for the week around the highest offtake and one for the week around the highest feed-in. The x-axis is duration in hours and the y-axis is power in kW. Offtake is above zero and feed-in below. Each curve starts on the left with the highest offtake and ends on the right with the highest feed-in. The red horizontal lines are the contracted capacity for offtake and feed-in, dashed when the value is an estimate. The tiles above the chart show the peak offtake and peak feed-in of the whole year. 'See more' adds the peak offtake and peak feed-in of each curve, how much of each capacity limit is used and for how many hours the load is above it. Click a legend entry to hide a curve. The export button saves the image or the raw data.",
    },
    "info.netbelasting.duurkromme.seizoenTypisch.what": {
        nl: "De belastingduurkrommes van de huidige selectie voor een typische zomerweek en een typische winterweek, elk gesorteerd van hoogste afname naar hoogste teruglevering.",
        en: "The load duration curves of the current selection for a typical summer week and a typical winter week, each sorted from highest offtake to highest feed-in.",
    },
    "info.netbelasting.duurkromme.seizoenTypisch.purpose": {
        nl: "Gebruik deze grafiek om de benutting van de netcapaciteit in een typische zomer- en winterweek te vergelijken. Het zijn steeds dezelfde weken, zodat je scenario's consistent kunt vergelijken. Voor de weken met de hoogste pieken gebruik je de weergave met de piekweken. Voor het hele jaar gebruik je de jaarweergave.",
        en: "Use this chart to compare the grid capacity utilization in a typical summer week and a typical winter week. They are always the same weeks, so you can compare scenarios consistently. For the weeks with the highest peaks, use the peak week view. For the whole year, use the year view.",
    },
    "info.netbelasting.duurkromme.seizoenTypisch.read": {
        nl: "De grafiek toont twee curves: één voor een typische zomerweek en één voor een typische winterweek. De x-as is de duur in uren en de y-as is het vermogen in kW. Afname staat boven nul en teruglevering eronder. Elke curve begint links met de hoogste afname en eindigt rechts met de hoogste teruglevering. De rode horizontale lijnen zijn de gecontracteerde capaciteit voor afname en teruglevering, gestippeld als de waarde een schatting is. De tegels boven de grafiek tonen de piekafname en de piekteruglevering van het hele jaar. Onder Zie meer staan de piekafname en piekteruglevering van elke curve, hoeveel van elke capaciteitsgrens wordt benut en hoeveel uur de belasting erboven komt. Klik op een legenda-item om een curve te verbergen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows two curves: one for a typical summer week and one for a typical winter week. The x-axis is duration in hours and the y-axis is power in kW. Offtake is above zero and feed-in below. Each curve starts on the left with the highest offtake and ends on the right with the highest feed-in. The red horizontal lines are the contracted capacity for offtake and feed-in, dashed when the value is an estimate. The tiles above the chart show the peak offtake and peak feed-in of the whole year. 'See more' adds the peak offtake and peak feed-in of each curve, how much of each capacity limit is used and for how many hours the load is above it. Click a legend entry to hide a curve. The export button saves the image or the raw data.",
    },
    "info.netbelasting.duurkromme.dagnacht.what": {
        nl: "De belastingduurkrommes van de huidige selectie voor de dag (06:00 tot 18:00) en de nacht (18:00 tot 06:00), elk gesorteerd van hoogste afname naar hoogste teruglevering.",
        en: "The load duration curves of the current selection for the day (06:00 to 18:00) and the night (18:00 to 06:00), each sorted from highest offtake to highest feed-in.",
    },
    "info.netbelasting.duurkromme.dagnacht.purpose": {
        nl: "Gebruik deze grafiek om te zien hoe de belasting overdag verschilt van die 's nachts: bijvoorbeeld of de piekafname of piekteruglevering overdag of 's nachts optreedt en hoe lang elk boven de aansluitcapaciteit uitkomt. Voor wanneer de pieken optreden gebruik je Profielen, Import/Export of Balans.",
        en: "Use this chart to see how the load during the day differs from the load at night: for example whether the peak offtake or peak feed-in happens during the day or at night, and how long each is above the connection capacity. For when the peaks happen, use Profiles, Import/Export or Balance.",
    },
    "info.netbelasting.duurkromme.dagnacht.read": {
        nl: "De grafiek toont twee curves: één voor de uren overdag (06:00 tot 18:00) en één voor de uren 's nachts. De x-as is de duur in uren en de y-as is het vermogen in kW. Afname staat boven nul en teruglevering eronder. Elke curve begint links met de hoogste afname en eindigt rechts met de hoogste teruglevering. De rode horizontale lijnen zijn de gecontracteerde capaciteit voor afname en teruglevering, gestippeld als de waarde een schatting is. De tegels boven de grafiek tonen de piekafname en de piekteruglevering van het hele jaar. Onder Zie meer staan de piekafname en piekteruglevering van elke curve, hoeveel van elke capaciteitsgrens wordt benut en hoeveel uur de belasting erboven komt. Klik op een legenda-item om een curve te verbergen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows two curves: one for the daytime hours (06:00 to 18:00) and one for the night-time hours. The x-axis is duration in hours and the y-axis is power in kW. Offtake is above zero and feed-in below. Each curve starts on the left with the highest offtake and ends on the right with the highest feed-in. The red horizontal lines are the contracted capacity for offtake and feed-in, dashed when the value is an estimate. The tiles above the chart show the peak offtake and peak feed-in of the whole year. 'See more' adds the peak offtake and peak feed-in of each curve, how much of each capacity limit is used and for how many hours the load is above it. Click a legend entry to hide a curve. The export button saves the image or the raw data.",
    },
    "info.netbelasting.duurkromme.weekweekend.what": {
        nl: "De belastingduurkrommes van de huidige selectie voor de doordeweekse dagen en voor het weekend, elk gesorteerd van hoogste afname naar hoogste teruglevering.",
        en: "The load duration curves of the current selection for weekdays and for the weekend, each sorted from highest offtake to highest feed-in.",
    },
    "info.netbelasting.duurkromme.weekweekend.purpose": {
        nl: "Gebruik deze grafiek om te zien hoe de belasting doordeweeks verschilt van die in het weekend: bijvoorbeeld of de piekafname of piekteruglevering doordeweeks of in het weekend optreedt en hoe lang elk boven de aansluitcapaciteit uitkomt. Voor wanneer de pieken optreden gebruik je Profielen, Import/Export of Balans.",
        en: "Use this chart to see how the load on weekdays differs from the load in the weekend: for example whether the peak offtake or peak feed-in happens on weekdays or in the weekend, and how long each is above the connection capacity. For when the peaks happen, use Profiles, Import/Export or Balance.",
    },
    "info.netbelasting.duurkromme.weekweekend.read": {
        nl: "De grafiek toont twee curves: één voor de doordeweekse dagen en één voor het weekend (zaterdag en zondag). De x-as is de duur in uren en de y-as is het vermogen in kW. Afname staat boven nul en teruglevering eronder. Elke curve begint links met de hoogste afname en eindigt rechts met de hoogste teruglevering. De rode horizontale lijnen zijn de gecontracteerde capaciteit voor afname en teruglevering, gestippeld als de waarde een schatting is. De tegels boven de grafiek tonen de piekafname en de piekteruglevering van het hele jaar. Onder Zie meer staan de piekafname en piekteruglevering van elke curve, hoeveel van elke capaciteitsgrens wordt benut en hoeveel uur de belasting erboven komt. Klik op een legenda-item om een curve te verbergen. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The chart shows two curves: one for weekdays and one for the weekend (Saturday and Sunday). The x-axis is duration in hours and the y-axis is power in kW. Offtake is above zero and feed-in below. Each curve starts on the left with the highest offtake and ends on the right with the highest feed-in. The red horizontal lines are the contracted capacity for offtake and feed-in, dashed when the value is an estimate. The tiles above the chart show the peak offtake and peak feed-in of the whole year. 'See more' adds the peak offtake and peak feed-in of each curve, how much of each capacity limit is used and for how many hours the load is above it. Click a legend entry to hide a curve. The export button saves the image or the raw data.",
    },
    "info.netbelasting.heatmap.what": {
        nl: "Een kalender van de netto netbelasting: per maand en per uur van de dag de hoogste kwartierwaarde.",
        en: "A calendar of the net grid load: for each month and each hour of the day, the highest 15-minute value.",
    },
    "info.netbelasting.heatmap.purpose": {
        nl: "Gebruik deze grafiek om te zien in welke maanden en op welk moment van de dag het net het meest wordt belast of er het meest wordt teruggeleverd, in één overzicht. Voor het exacte verloop over de tijd gebruik je Profielen, Import/Export.",
        en: "Use this chart to see in which months and at what time of day the grid is loaded or fed back the most, in one picture. For the exact shape of the load over time, use Profiles, Import/Export.",
    },
    "info.netbelasting.heatmap.read": {
        nl: "Elk vakje is één uur van de dag in één maand. De kleur toont het hoogste kwartier in dat uur: blauw is afname van het net, geel is teruglevering. Hoe voller de kleur, hoe dichter de waarde bij 100 % komt. Een kleur die bijna wegvalt in de achtergrond betekent weinig. Rood betekent dat de waarde boven de limiet uitkomt. Met de knoppen boven de grafiek kies je waar de kleur mee vergeleken wordt; onder elke naam staat wat 100 % is. Hoogste piek is de hoogste afname of teruglevering van het jaar. Bij Netlimieten wordt afname vergeleken met de afnamelimiet en teruglevering met de terugleverlimiet; als een limiet niet bekend is, gebruikt het model een schatting. Huisaansluiting is de aansluiting van één huis en verschijnt alleen als je één huis hebt gekozen. De balk onder de grafiek laat zien welke kleur bij welke waarde hoort. Ga met de muis over een vakje om de precieze waarde te zien.",
        en: "Each cell is one hour of the day in one month. Its colour shows the highest quarter hour in that hour: blue is offtake from the grid, yellow is feed-in. The fuller the colour, the closer the value comes to 100 %. A colour that almost fades into the background means little. Red means the value goes above the limit. The buttons above the chart choose what the colour is compared with; under each name is what 100 % is. Highest peak is the highest offtake or feed-in of the year. With Grid limits, offtake is compared with the offtake limit and feed-in with the feed-in limit; when a limit is not known, the model uses an estimate. Home connection is the connection of one home and only appears when you have chosen one home. The bar under the chart shows which colour goes with which value. Hover a cell to see the exact value.",
    },
    "info.sankey.what": {
        nl: "De jaarlijkse energiestromen van de huidige selectie, van bron naar gebruik, over alle energiedragers.",
        en: "The yearly energy flows of the current selection, from source to use, across all energy carriers.",
    },
    "info.sankey.purpose": {
        nl: "Gebruik deze grafiek om te zien waar de energie vandaan komt (eigen opwek, geïmporteerde elektriciteit, gas en brandstof) en waar ze naartoe gaat (verbruik en export), en hoe groot de stromen zich tot elkaar verhouden. Het belangrijkste gebruik is zien hoeveel van de eigen opwek lokaal wordt gebruikt en hoeveel wordt geëxporteerd, en het energiegebruik per energiedrager vergelijken, bijvoorbeeld tussen een niet-geëlektrificeerd en een geëlektrificeerd scenario. Voor alleen de elektriciteitsverdeling gebruik je Totalen; voor wanneer de stromen optreden gebruik je Profielen.",
        en: "Use this chart to see where the energy comes from (own generation, imported electricity, gas and fuel) and where it goes (consumption and export), and how large the flows are relative to each other. Its main uses are to see how much of the own generation is used locally and how much is exported, and to compare the energy use per carrier, for example between a non-electrified and an electrified scenario. For the electricity split only, use Totals; for when the flows happen, use Profiles.",
    },
    "info.sankey.read": {
        nl: "Elke band is een energiestroom en de dikte is evenredig met de hoeveelheid in MWh. De bronnen staan links (eigen opwek, import van elektriciteit, gas en brandstof) en het gebruik rechts (verbruik en export van elektriciteit). De eigen opwek splitst zich in het deel dat binnen de selectie wordt gebruikt en het deel dat wordt geëxporteerd. De legenda onder de grafiek toont elke stroom met het jaartotaal. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "Each band is a flow of energy, and its thickness is proportional to the amount in MWh. Sources are on the left (own generation, import of electricity, gas and fuel) and uses on the right (consumption and export of electricity). The own generation splits into the part used inside the selection and the part that is exported. The legend below the chart lists every flow with its yearly total. The export button saves the image or the raw data.",
    },
    "info.energyCosts.what": {
        nl: "De jaarlijkse energiekosten van de huidige selectie: importkosten, exportopbrengst en het nettoresultaat, per maand.",
        en: "The yearly energy costs of the current selection: import costs, export revenue and the net result, per month.",
    },
    "info.energyCosts.purpose": {
        nl: "Gebruik deze grafiek om te zien wat de selectie betaalt voor de energie die ze importeert en verdient aan wat ze exporteert, welke maanden de kosten bepalen en hoe dat per energiedrager verschilt. Voor de kosten van de netaansluiting zelf gebruik je Aansluiting; voor alle kosten van één aansluiting samen gebruik je Totaal.",
        en: "Use this chart to see what the selection pays for the energy it imports and earns from what it exports, which months drive the costs, and how that differs per carrier. For the costs of the grid connection itself, use Connection; for all costs of one connection together, use Total.",
    },
    "info.energyCosts.read": {
        nl: "De drie tegels tonen de jaarlijkse importkosten, exportopbrengst en netto energiekosten. Waar het model een huidige situatie bijhoudt, staat die eronder met het verschil. De grafiek toont hetzelfde per maand: staven voor importkosten en exportopbrengst (linkeras) en een lijn voor het netto maandresultaat (rechteras); onder nul is een netto opbrengst. Kies boven de grafiek een energiedrager, of Totaal, en of de bedragen zonder of met btw zijn. Import wordt berekend met de marktprijs of catalogusprijs plus energiebelasting; export levert de energieprijs op zonder belasting en btw.",
        en: "The three tiles show the yearly import costs, export revenue and net energy costs. Where the model keeps a current situation, it stands below them with the difference. The chart shows the same per month: bars for import costs and export revenue (left axis) and a line for the net monthly result (right axis); below zero is a net revenue. Choose a carrier above the chart, or Total, and whether the amounts are without or with VAT. Import is priced with the market price or catalogue price plus energy tax; export earns the energy price without tax and VAT.",
    },
    "info.capexMaintenance.what": {
        nl: "Wat de energie-assets van de huidige selectie kosten: de investering (CAPEX) en de jaarlijkse kosten voor onderhoud.",
        en: "What the energy assets of the current selection cost: the investment (CAPEX) and the yearly maintenance costs.",
    },
    "info.capexMaintenance.purpose": {
        nl: "Gebruik deze grafiek om te zien wat de assets in het scenario kosten om aan te schaffen en te onderhouden. Voor de energiekosten gebruik je Energie kosten; voor alle kosten van één aansluiting samen gebruik je Totaal.",
        en: "Use this chart to see what the assets in the scenario cost to buy and to maintain. For the energy costs, use Energy costs; for all costs of one connection together, use Total.",
    },
    "info.capexMaintenance.read": {
        nl: "De tegels tonen de investering en het jaarlijkse onderhoud. Voor één asset-type staan onder Zie meer de levensduur en de kosten per jaar met de investering verdeeld over de levensduur; voor Totaal staan daar alleen de kosten per jaar. Kies een asset-type, of Totaal voor de aangevinkte assets samen. Welke assets meetellen stel je in via het configuratiescherm. Kies boven de grafiek of de bedragen zonder of met btw zijn. Waar het model een huidige situatie bijhoudt, staat die eronder met het verschil. Voor één asset-type toont de grafiek per jaar de kosten als staven en opgeteld als lijn: de investering in jaar 0, daarna het onderhoud, over zijn levensduur. Voor Totaal tonen twee cirkels het aandeel van elk aangevinkt asset-type in de investering en in het jaarlijkse onderhoud. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The tiles show the investment and the yearly maintenance. For one asset type, 'See more' adds the lifetime and the costs per year with the investment spread over the lifetime; for Total, it shows only the costs per year. Choose an asset type, or Total for the ticked assets together. Which assets count is set in the configuration dialog. Choose above the chart whether the amounts are without or with VAT. Where the model keeps a current situation, it stands below with the difference. For one asset type the chart shows the costs per year as bars and added up as a line: the investment in year 0, the maintenance after it, over its lifetime. For Total, two pies show the share of each ticked asset type in the investment and in the yearly maintenance. The export button saves the image or the raw data.",
    },
    "info.capex.investment.formula": {
        nl: "Investering = aantal assets van dit type × vaste prijs per asset + totaal gecombineerd vermogen in kW × prijs per kW.",
        en: "Investment = number of assets of this type × fixed price per asset + total combined capacity in kW × price per kW.",
    },
    "info.capex.maintenance.formula": {
        nl: "Onderhoud per jaar = aantal assets van dit type × vaste onderhoudsprijs per asset + totaal gecombineerd vermogen in kW × onderhoudsprijs per kW.",
        en: "Maintenance per year = number of assets of this type × fixed maintenance price per asset + total combined capacity in kW × maintenance price per kW.",
    },
    "info.capex.sum": {
        nl: "{count} × {perAsset} + {capacity} kW × {perKW} = {amount}",
        en: "{count} × {perAsset} + {capacity} kW × {perKW} = {amount}",
    },
    "info.capex.investment.formulaStorage": {
        nl: "Investering = aantal assets van dit type × vaste prijs per asset + totaal gecombineerd vermogen in kW × prijs per kW + totale opslagcapaciteit in kWh × prijs per kWh.",
        en: "Investment = number of assets of this type × fixed price per asset + total combined capacity in kW × price per kW + total storage capacity in kWh × price per kWh.",
    },
    "info.capex.maintenance.formulaStorage": {
        nl: "Onderhoud per jaar = aantal assets van dit type × vaste onderhoudsprijs per asset + totaal gecombineerd vermogen in kW × onderhoudsprijs per kW + totale opslagcapaciteit in kWh × onderhoudsprijs per kWh.",
        en: "Maintenance per year = number of assets of this type × fixed maintenance price per asset + total combined capacity in kW × maintenance price per kW + total storage capacity in kWh × maintenance price per kWh.",
    },
    "info.capex.sumStorage": {
        nl: "{count} × {perAsset} + {capacity} kW × {perKW} + {storage} kWh × {perKWh} = {amount}",
        en: "{count} × {perAsset} + {capacity} kW × {perKW} + {storage} kWh × {perKWh} = {amount}",
    },
    "info.capex.step.total": {
        nl: "Samen: {amount}",
        en: "Together: {amount}",
    },
    "info.capex.costsPerYear.one": {
        nl: "De investering verdeeld over de levensduur, plus het onderhoud per jaar: {investment} / {lifetime} jaar + {maintenance} = {amount} per jaar.",
        en: "The investment spread over the lifetime, plus the maintenance per year: {investment} / {lifetime} years + {maintenance} = {amount} per year.",
    },
    "info.capex.investment.total": {
        nl: "De investering van elk van de {n} geselecteerde asset-types, opgeteld: {amount}.",
        en: "The investment of each of the {n} selected asset types, added up: {amount}.",
    },
    "info.capex.maintenance.total": {
        nl: "Het jaarlijkse onderhoud van elk van de {n} geselecteerde asset-types, opgeteld: {amount} per jaar.",
        en: "The yearly maintenance of each of the {n} selected asset types, added up: {amount} per year.",
    },
    "info.capex.costsPerYear.total": {
        nl: "Per asset-type de investering verdeeld over de eigen levensduur plus het onderhoud per jaar, opgeteld over de {n} geselecteerde asset-types: {amount} per jaar.",
        en: "Per asset type the investment spread over its own lifetime plus the maintenance per year, added up over the {n} selected asset types: {amount} per year.",
    },
    "info.capex.payback": {
        nl: "De extra investering gedeeld door de besparing per jaar: {investment} / {saving} = {years} jaar.",
        en: "The added investment divided by the saving per year: {investment} / {saving} = {years} years.",
    },
    "info.capex.notEarnedBack": {
        nl: "Er is geen terugverdientijd: de besparing per jaar ({saving}) is niet positief, dus de investering wordt nooit terugverdiend.",
        en: "There is no payback time: the saving per year ({saving}) is not positive, so the investment is never earned back.",
    },
    "info.capex.returnPerYear": {
        nl: "De besparing per jaar gedeeld door de extra investering: {saving} / {investment}.",
        en: "The saving per year divided by the added investment: {saving} / {investment}.",
    },
    "info.capex.returnOverLifetime": {
        nl: "De besparing over {lifetime} jaar min de extra investering, gedeeld door de extra investering.",
        en: "The saving over {lifetime} years minus the added investment, divided by the added investment.",
    },
    "info.capex.addedInvestment": {
        nl: "Wat het scenario meer investeert dan de huidige situatie, opgeteld over alle assets. Een asset waar het scenario minder van heeft, levert geen geld op.",
        en: "What the scenario invests more than the current situation, added up over all assets. An asset the scenario has less of gives no money back.",
    },
    "info.capex.savingPerYear": {
        nl: "Wat het scenario per jaar minder kost dan de huidige situatie: energiekosten zonder btw, aansluitkosten en het onderhoud van alle assets.",
        en: "What the scenario costs less per year than the current situation: energy costs without VAT, connection costs and the maintenance of all assets.",
    },
    "info.connectionCosts.what": {
        nl: "De jaarlijkse netbeheerderskosten van één aansluiting, of van een energiehub met een groepscontract: fysieke aansluiting, vast contract, transport en maandpieken.",
        en: "The yearly grid operator costs of one connection, or of an energy hub with a group contract: physical connection, fixed contract, transport and monthly peaks.",
    },
    "info.connectionCosts.purpose": {
        nl: "Gebruik deze grafiek om te zien wat de netaansluiting per jaar kost en welk deel het grootst is, bijvoorbeeld of pieken of vaste kosten de overhand hebben. Voor de energiekosten gebruik je Energie kosten; voor alle kosten van deze aansluiting samen gebruik je Totaal.",
        en: "Use this chart to see what the grid connection costs per year and which part is the largest, for example whether peaks or fixed costs dominate. For the energy costs, use Energy costs; for all costs of this connection together, use Total.",
    },
    "info.connectionCosts.read": {
        nl: "De tegels tonen de jaarlijkse kosten voor transport, maandpieken en het totaal; onder Zie meer staan ook de fysieke aansluiting en het vaste contract. Het i-icoon bij een kostendeel laat zien uit welke hoeveelheden en prijzen het bedrag volgt. Waar het model een huidige situatie bijhoudt, staat die eronder met het verschil. Bij een energiehub zijn het de kosten met een groepscontract; de tegel Zonder groepscontract toont dezelfde situatie met elke deelnemer apart afgerekend. De grafiek toont de kosten per maand, gestapeld per soort. De fysieke aansluiting en het vaste contract zijn het jaarbedrag gedeeld door 12. De tarieven zijn die van de netbeheerder. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The tiles show the yearly costs for transport, monthly peaks and the total; 'See more' adds the physical connection and the fixed contract. The info icon of a cost part shows which amounts and prices the amount follows from. Where the model keeps a current situation, it stands below with the difference. For an energy hub these are the costs with a group contract; the tile Without group contract shows the same situation with every member charged on its own. The chart shows the costs per month, stacked by type. The physical connection and the fixed contract are the year amount divided by 12. The tariffs are those of the grid operator. The export button saves the image or the raw data.",
    },
    "info.connCosts.physical": {
        nl: "Vast bedrag per jaar voor het in stand houden van de aansluiting. Het hangt af van de grootte van de aansluiting ({kW} kW): {amount}.",
        en: "Fixed amount per year for keeping the connection in place. It depends on the size of the connection ({kW} kW): {amount}.",
    },
    "info.connCosts.large.contract": {
        nl: "Vast bedrag van {fixed} per jaar, plus het gecontracteerde vermogen maal de prijs per kW per jaar: {kW} kW × {price} = {part}. Samen {amount}.",
        en: "Fixed amount of {fixed} per year, plus the contracted capacity times the price per kW per year: {kW} kW × {price} = {part}. Together {amount}.",
    },
    "info.connCosts.large.transport": {
        nl: "De elektriciteit die van het net is afgenomen maal de prijs per kWh: {kWh} kWh × {price} = {amount}. Voor teruglevering betaal je geen transportkosten.",
        en: "The electricity taken from the grid times the price per kWh: {kWh} kWh × {price} = {amount}. Feeding in costs no transport.",
    },
    "info.connCosts.large.peaks": {
        nl: "De hoogste afname van elke maand, bij elkaar opgeteld, maal de prijs per kW per maand: {kW} kW × {price} = {amount}.",
        en: "The highest offtake of each month, added up, times the price per kW per month: {kW} kW × {price} = {amount}.",
    },
    "info.connCosts.small.contract": {
        nl: "Een kleinverbruikaansluiting betaalt een vast bedrag per jaar: {amount}. Het gecontracteerde vermogen telt niet mee.",
        en: "A small connection pays a fixed amount per year: {amount}. The contracted capacity does not count.",
    },
    "info.connCosts.small.transport": {
        nl: "Een kleinverbruikaansluiting betaalt een vast bedrag per jaar dat afhangt van de grootte van de aansluiting, niet van wat er wordt afgenomen: {amount}.",
        en: "A small connection pays a fixed amount per year that depends on the size of the connection, not on what is taken from the grid: {amount}.",
    },
    "info.connCosts.small.peaks": {
        nl: "Een kleinverbruikaansluiting betaalt niet voor maandpieken.",
        en: "A small connection does not pay for monthly peaks.",
    },
    "info.connCosts.group.physical": {
        nl: "Elke deelnemer blijft het vaste bedrag voor zijn eigen aansluiting betalen. Voor de {members} deelnemers samen: {amount}.",
        en: "Every member keeps paying the fixed amount for its own connection. For the {members} members together: {amount}.",
    },
    "info.connCosts.group.contract": {
        nl: "De vaste bedragen van de {members} deelnemers samen, elk volgens de eigen tariefcategorie: {fixed} per jaar. Plus het vermogen van het groepscontract maal de prijs per kW per jaar: {kW} kW × {price} = {part}. Samen {amount}. Kleinverbruikaansluitingen kunnen niet meedoen aan een groepscontract en tellen hier niet mee.",
        en: "The fixed amounts of the {members} members together, each at its own tariff category: {fixed} per year. Plus the capacity of the group contract times the price per kW per year: {kW} kW × {price} = {part}. Together {amount}. Small connections cannot take part in a group contract and are not counted here.",
    },
    "info.connCosts.group.transport": {
        nl: "De elektriciteit die elke deelnemer zelf van het net afneemt, bij elkaar opgeteld, maal de prijs per kWh: {kWh} kWh × {price} = {amount}. Wat deelnemers onderling uitwisselen telt hier dus gewoon mee.",
        en: "The electricity every member takes from the grid itself, added up, times the price per kWh: {kWh} kWh × {price} = {amount}. What members exchange among themselves still counts here.",
    },
    "info.connCosts.group.peaks": {
        nl: "De hoogste gezamenlijke afname van elke maand, bij elkaar opgeteld, maal de prijs per kW per maand: {kW} kW × {price} = {amount}. De maandelijkse toeslag voor deelnemers op een lager netvlak is niet meegerekend.",
        en: "The highest joint offtake of each month, added up, times the price per kW per month: {kW} kW × {price} = {amount}. The monthly extra for members on a lower grid level is left out.",
    },
    "info.connCosts.group.without": {
        nl: "De kosten in dezelfde situatie wanneer elke aansluiting apart wordt afgerekend, dus zonder GTO. Dit is ook het totaal van de standaardweergave.",
        en: "The costs in the same situation when every connection is charged on its own, so without a GTO. This is also the total of the default view.",
    },
    "info.connCosts.group.steps.intro": {
        nl: "De netaansluitingskosten van de {members} grootverbruikers worden, als zij een GTO aangaan, als volgt berekend:",
        en: "The grid connection costs of the {members} large consumers, when they enter into a GTO, are calculated as follows:",
    },
    "info.connCosts.group.steps.tariff": {
        nl: "Tarieven: die van de deelnemer met het hoogste gecontracteerde vermogen.",
        en: "Tariffs: those of the member with the highest contracted capacity.",
    },
    "info.connCosts.group.steps.physical": {
        nl: "Aansluiting: elke deelnemer betaalt zijn eigen aansluitvergoeding. Samen {amount}.",
        en: "Connection: every member pays its own connection fee. Together {amount}.",
    },
    "info.connCosts.group.steps.capacity": {
        nl: "Groepsvermogen: afname en teruglevering van alle deelnemers worden per kwartier opgeteld. Het vermogen dat in 35 kwartieren per jaar (8,75 uur) wordt overschreden is het groepsvermogen: {kW} kW.",
        en: "Group capacity: the offtake and feed-in of all members are added up per quarter-hour. The capacity exceeded in 35 quarter-hours a year (8.75 hours) is the group capacity: {kW} kW.",
    },
    "info.connCosts.group.steps.contract": {
        nl: "Vast contract: de vaste bedragen van de deelnemers, elk in de eigen tariefcategorie ({fixed}), plus {kW} kW × {price} per kW per jaar = {part}. Samen {amount}.",
        en: "Fixed contract: the fixed amounts of the members, each at its own tariff category ({fixed}), plus {kW} kW × {price} per kW per year = {part}. Together {amount}.",
    },
    "info.connCosts.group.steps.transport": {
        nl: "Transport: wat elke deelnemer zelf van het net afneemt, opgeteld: {kWh} kWh × {price} per kWh = {amount}.",
        en: "Transport: what every member takes from the grid itself, added up: {kWh} kWh × {price} per kWh = {amount}.",
    },
    "info.connCosts.group.steps.peaks": {
        nl: "Maandpieken: de hoogste gezamenlijke afname van elke maand, opgeteld: {kW} kW × {price} per kW per maand = {amount}.",
        en: "Monthly peaks: the highest joint offtake of each month, added up: {kW} kW × {price} per kW per month = {amount}.",
    },
    "info.connCosts.group.steps.total": {
        nl: "GTO-kosten: de vier delen samen, {amount}.",
        en: "GTO costs: the four parts together, {amount}.",
    },
    "info.connCosts.group.steps.small": {
        nl: "Daarbovenop komen de {n} kleinverbruikaansluitingen. Die kunnen niet meedoen aan een GTO en worden apart afgerekend: {amount}. Totaal met GTO: {total}.",
        en: "On top of that come the {n} small connections. They cannot take part in a GTO and are charged on their own: {amount}. Total with GTO: {total}.",
    },
    "info.connCosts.cumulative": {
        nl: "Elke aansluiting apart afgerekend, opgeteld over de {members} aansluitingen: {amount}.",
        en: "Every connection charged on its own, added up over the {members} connections: {amount}.",
    },
    "info.connCosts.group.small": {
        nl: "Kleinverbruikaansluitingen kunnen niet meedoen aan een groepstransportovereenkomst (GTO). Ze betalen hun eigen aansluitkosten, via hun leverancier. Dit bedrag komt bovenop de GTO-kosten en telt mee in het totaal met GTO.",
        en: "Small connections cannot take part in a group transport agreement (GTO). They pay their own connection costs, through their supplier. This amount comes on top of the GTO costs and counts in the total with GTO.",
    },
    "info.totalCosts.what": {
        nl: "De totale jaarlijkse kosten van één aansluiting: energiekosten, netaansluitingskosten en CAPEX & Onderhoud.",
        en: "The total yearly costs of one connection: energy costs, grid connection costs and CAPEX & Maintenance.",
    },
    "info.totalCosts.purpose": {
        nl: "Gebruik deze grafiek om te zien wat één aansluiting in totaal kost, hoe de kosten zijn verdeeld en wanneer een extra investering is terugverdiend. Voor de details per onderdeel gebruik je Energie kosten, Aansluiting en CAPEX.",
        en: "Use this chart to see what one connection costs in total, how the costs are divided and when an added investment is earned back. For the details per part, use Energy costs, Connection and CAPEX.",
    },
    "info.totalCosts.read": {
        nl: "De tegels tonen de jaarlijkse energiekosten, netaansluitingskosten, CAPEX & Onderhoud en de totale kosten. De cirkel toont het aandeel van elk onderdeel in het totaal. De drie onderdelen zijn dezelfde berekeningen als in de andere kostengrafieken, voor deze ene aansluiting. Waar het model een huidige situatie bijhoudt, tonen de tegels ook de besparing, de terugverdientijd en het rendement van wat het scenario extra investeert, over alle assets en 20 jaar. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The tiles show the yearly energy costs, grid connection costs, CAPEX & Maintenance and the total. The donut shows the share of each part in the total. The three parts are the same calculations as in the other cost charts, for this one connection. Where the model keeps a current situation, the tiles also show the saving, the payback time and the return of what the scenario invests more, over all assets and 20 years. The export button saves the image or the raw data.",
    },
    "info.co2.maand.what": {
        nl: "De CO₂-uitstoot door de energie die de huidige selectie importeert, per maand en per energiedrager.",
        en: "The CO₂ emissions caused by the energy the current selection imports, per month and per energy carrier.",
    },
    "info.co2.maand.purpose": {
        nl: "Gebruik deze grafiek om te zien hoe groot de uitstoot is, in welke maanden hij het hoogst is en welke energiedragers hem veroorzaken. Alleen geïmporteerde energie telt mee; export compenseert niets. Voor wat er wordt geïmporteerd gebruik je Stromen of Totalen.",
        en: "Use this chart to see how large the emissions are, in which months they are highest and which carriers cause them. Only imported energy counts; export does not offset anything. For what is imported, use Flows or Totals.",
    },
    "info.co2.maand.read": {
        nl: "De tegel toont de totale uitstoot van het jaar in ton. De grafiek toont de uitstoot per maand in ton, gestapeld per energiedrager. Kies één energiedrager, of Totaal. De uitstoot van elektriciteit volgt het emissieprofiel per uur; de andere energiedragers gebruiken een vaste factor per eenheid energie (levenscyclusfactoren). Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The tile shows the total emissions of the year in tons. The chart shows the emissions per month in tons, stacked per carrier. Choose one carrier, or Total. The emissions of electricity follow the emission profile per hour; the other carriers use a fixed factor per unit of energy (life-cycle factors). The export button saves the image or the raw data.",
    },
    "info.co2.verdeling.what": {
        nl: "Het aandeel van elke energiedrager in de jaarlijkse CO₂-uitstoot van de huidige selectie.",
        en: "The share of each energy carrier in the yearly CO₂ emissions of the current selection.",
    },
    "info.co2.verdeling.purpose": {
        nl: "Gebruik deze grafiek om te zien welke energiedrager verantwoordelijk is voor het grootste deel van de uitstoot, bijvoorbeeld om te bepalen waar je het eerst naar kijkt. Alleen geïmporteerde energie telt mee; export compenseert niets.",
        en: "Use this chart to see which carrier is responsible for most of the emissions, for example to decide where to look first. Only imported energy counts; export does not offset anything.",
    },
    "info.co2.verdeling.read": {
        nl: "De cirkel toont de jaarlijkse uitstoot verdeeld per energiedrager. De legenda geeft per energiedrager de hoeveelheid in ton en het aandeel. De tegel erboven toont het totaal. Met de exportknop sla je de afbeelding of de ruwe data op.",
        en: "The donut shows the yearly emissions split per carrier. The legend gives the amount in tons and the share per carrier. The tile above shows the total. The export button saves the image or the raw data.",
    },
    "info.section.purpose": {
        nl: "Wanneer gebruik je het",
        en: "When to use it",
    },
    "info.gto.what": {
        nl: "Wat een gezamenlijk transportcontract van een groep aansluitingen nodig heeft, naast wat de leden afzonderlijk nodig hebben en hebben gecontracteerd.",
        en: "What a joint transport contract of a group of connections needs, next to what the members need and have contracted on their own.",
    },
    "info.gto.read": {
        nl: "Vier waarden in kW, voor afname of voor teruglevering. GTO: het vermogen dat de groep samen maar 35 kwartieren per jaar overschrijdt. Piek individueel: de hoogste pieken van de leden bij elkaar opgeteld. Piek collectief: de hoogste piek van de groep samen. Cumulatieve GTV: de gecontracteerde capaciteit van de leden bij elkaar opgeteld. Per waarde staat de huidige situatie naast het scenario.",
        en: "Four values in kW, for offtake or for feed-in. GTO: the power the group together exceeds in only 35 quarter-hours per year. Individual peak: the highest peaks of the members added up. Collective peak: the highest peak of the group together. Cumulative GTV: the contracted capacity of the members added up. For each value the current situation stands next to the scenario.",
    },
    "info.section.read": {
        nl: "Zo lees je het",
        en: "How to read it",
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
    "common.ok": {
        nl: "OK",
        en: "OK",
    },
    /** lux2 — the hover text of a button that can't be used right now: its name, and no reason. */
    "common.unavailable": {
        nl: "{name} (niet beschikbaar)",
        en: "{name} (not available)",
    },

    // --- The pop-up for a warning or an error -------------------------------------------------------------------
    /** remake — the button that closes the error screen */
    "message.confirm": {
        nl: "Bevestig",
        en: "OK",
    },
    /** lux2 — what a screen reader calls the pop-up; it is not shown on screen */
    "message.label": {
        nl: "Melding",
        en: "Message",
    },
    /** remake — the model loaded without the buildings the building service (BAG) would have given */
    "load.warning.bagOffline": {
        nl: "BAG API is offline, het is mogelijk dat bepaalde panden niet zijn ingeladen!",
        en: "BAG API is offline, some buildings may not have been loaded!",
    },
    /** lux2 — the first time homes are put on a heat network in a model that has no heat source */
    "heat.network.noHeatSource": {
        nl: "LET OP: er zijn nu adressen aangesloten op een warmtenet. Maar er is geen warmtebron aanwezig in het model. Daarom zal de benodigde warmte voor het warmtenet in de resultaten te zien zijn als warmte import.",
        en: "NOTE: addresses are now connected to a heat network. But there is no heat source in the model. Therefore the heat needed for the heat network will show up in the results as heat import.",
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

    // --- The energy of every carrier together (EnergyTotal), lux2 ---------------------------------------------------
    "energy.finalConsumption": {
        nl: "Finaal energieverbruik",
        en: "Final energy consumption",
    },
    "energy.primaryProduction": {
        nl: "Primaire energieproductie",
        en: "Primary energy production",
    },
    // Their definitions in the ⓘ of the every-carrier Consumptie/Productie stack (chartInfo.ts, ENERGY_TOTAL_TERMS).
    "info.term.finalConsumption": {
        nl: "Energie die echt wordt opgemaakt en niet meer terug te halen is. Bijvoorbeeld de elektrische basislast voor lampen en apparaten, de warmte voor verwarming en warm water, het rijden van een auto, en de verliezen bij het laden van een batterij of in een gasketel.",
        en: "Energy that is actually used up and cannot be recovered. For example the electric base load for lights and appliances, the heat for space heating and hot water, driving a car, and the losses when charging a battery or in a gas boiler.",
    },
    "info.term.primaryProduction": {
        nl: "Opwek die niet voortkomt uit het omzetten van een andere energiedrager. Bijvoorbeeld stroom uit zonnepanelen en windmolens, en warmte uit de omgeving die een warmtepomp benut.",
        en: "Generation that does not come from converting another energy carrier. For example electricity from solar panels and wind turbines, and heat from the surroundings that a heat pump makes use of.",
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
    "asset.districtHeating": {
        nl: "Warmtestation",
        en: "District heating station",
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
    "asset.storageHeat": {
        nl: "Warmtebuffer",
        en: "Heat buffer",
    },
    "asset.storageHeatATES": {
        nl: "WKO",
        en: "ATES",
    },
    "asset.hydrogenVehicle": {
        nl: "Waterstof autos",
        en: "Hydrogen cars",
    },
    "asset.hydrogenVan": {
        nl: "Waterstof busjes",
        en: "Hydrogen vans",
    },
    "asset.petroleumFuelVehicle": {
        nl: "Brandstof auto's",
        en: "Fuel cars",
    },
    "asset.petroleumFuelVan": {
        nl: "Brandstof busjes",
        en: "Fuel vans",
    },
    "asset.petroleumFuelTruck": {
        nl: "Brandstof trucks",
        en: "Fuel trucks",
    },
    "asset.storageGas": {
        nl: "Gasopslag",
        en: "Gas storage",
    },
    "asset.hydrogenBurner": {
        nl: "Waterstofbrander",
        en: "Hydrogen burner",
    },
    "asset.ironPowderBurner": {
        nl: "IJzerpoederbrander",
        en: "Iron powder burner",
    },
    "asset.heatDeliverySet": {
        nl: "Warmte-afleverset",
        en: "Heat delivery set",
    },
    "asset.heatPumpGround": {
        nl: "Bodemwarmtepomp",
        en: "Ground source heat pump",
    },
    "asset.heatPumpWater": {
        nl: "Water-water warmtepomp",
        en: "Water source heat pump",
    },
    "asset.methaneChp": {
        nl: "Gas WKK",
        en: "Gas CHP",
    },
    "asset.airConditioner": {
        nl: "Airco",
        en: "Air conditioner",
    },

    // --- Asset-flow labels — lm_assetFlowLabels (UI_Results/AOC.UI_Results.xml r.27-43), Dutch verbatim -----------
    "flow.fixedConsumptionElectric": {
        nl: "Elektr. basislast",
        en: "Electr. base load",
    },
    "flow.baseloadHouseholds": {
        nl: "Elektr. basislast huishoudens",
        en: "Electr. base load households",
    },
    "flow.baseloadIndustry": {
        nl: "Elektr. basislast industrie",
        en: "Electr. base load industry",
    },
    "flow.baseloadAgriculture": {
        nl: "Elektr. basislast landbouw",
        en: "Electr. base load agriculture",
    },
    "flow.baseloadUtility": {
        nl: "Elektr. basislast utiliteit",
        en: "Electr. base load services",
    },
    "flow.baseloadICT": {
        nl: "Elektr. basislast ICT",
        en: "Electr. base load ICT",
    },
    "flow.coolingHouseholds": {
        nl: "Elektr. koeling huishoudens",
        en: "Electr. cooling households",
    },
    "flow.coolingUtility": {
        nl: "Elektr. koeling utiliteit",
        en: "Electr. cooling services",
    },
    "flow.batteriesCharging": {
        nl: "Opladen batterijen",
        en: "Battery charging",
    },
    "flow.heatIntoATES": {
        nl: "Warmte naar WKO",
        en: "Heat into ATES",
    },
    "flow.heatOutOfATES": {
        nl: "Warmte uit WKO",
        en: "Heat from ATES",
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
    "flow.spaceHeating": {
        nl: "Ruimteverwarming",
        en: "Space heating",
    },
    "flow.hotWater": {
        nl: "Warm water",
        en: "Hot water",
    },
    "flow.electricHeater": {
        nl: "Elektrische kachel",
        en: "Electric heater",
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
        nl: "{when}<br/>{kW} kW ({dir})",
        en: "{when}<br/>{kW} kW ({dir})",
    },
    "chart.dailyAverage": {
        nl: "daggemiddelde",
        en: "daily average",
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
    "chart.sankey.importIronPowder": {
        nl: "import ijzerpoeder",
        en: "import iron powder",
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
        nl: "Duur",
        en: "Duration",
    },
    "chart.ldc.tooltipDuration": {
        nl: "{hours} onder deze belasting",
        en: "{hours} under this load",
    },
    "chart.ldc.hourSuffix": {
        nl: "u",
        en: "h",
    },
    "chart.series.netEnergyCosts": {
        nl: "Netto energiekosten",
        en: "Net energy costs",
    },
    "chart.capex.costsAddedUp": {
        nl: "Kosten opgeteld",
        en: "Costs added up",
    },
    "chart.totalWaterfall.capex": {
        nl: "CAPEX",
        en: "CAPEX",
    },
    "chart.totalWaterfall.net": {
        nl: "Netto totaal",
        en: "Net total",
    },
    "chart.totalWaterfall.netYear": {
        nl: "Netto dit jaar",
        en: "Net this year",
    },
    "chart.totalWaterfall.netPeriod": {
        nl: "Netto in deze periode",
        en: "Net in this period",
    },
    "chart.totalWaterfall.replacement": {
        nl: "waarvan vervanging {asset}",
        en: "of which replacement {asset}",
    },
    "chart.capex.totalOverLifetime": {
        nl: "Totaal over de levensduur",
        en: "Total over the lifetime",
    },
    "chart.capex.investmentTooltip": {
        nl: "{name}: € {value} ({pct}%)",
        en: "{name}: € {value} ({pct}%)",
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

    // --- Period buckets on the Totalen bars (lib/charts.ts periodBuckets) -----------------------------------------
    "chart.totalCosts.energy": {
        nl: "Energiekosten",
        en: "Energy costs",
    },
    "chart.totalCosts.run.ORIGINAL": {
        nl: "Huidige situatie",
        en: "Current situation",
    },
    "chart.totalCosts.run.CURRENT": {
        nl: "Simulatie",
        en: "Simulation",
    },
    "chart.totalCosts.run.CURRENT_WITH_GTO": {
        nl: "Simulatie met GTO",
        en: "Simulation with GTO",
    },
    "chart.totalCosts.paybackMark": {
        nl: "Terugverdiend na {years} jaar",
        en: "Earned back after {years} years",
    },
    "chart.gto.peakIndividual": {
        nl: "Piek individueel",
        en: "Individual peak",
    },
    "chart.gto.peakCollective": {
        nl: "Piek collectief",
        en: "Collective peak",
    },
    "chart.gto.cumulativeGtv": {
        nl: "Cumulatieve GTV",
        en: "Cumulative GTV",
    },
    "chart.gto.currentSituation": {
        nl: "Huidige situatie",
        en: "Current situation",
    },
    "chart.gto.scenario": {
        nl: "Scenario",
        en: "Scenario",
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
    "results.radio.notBuiltTitle": {
        nl: "Nog niet gebouwd - {what}",
        en: "Not built yet - {what}",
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
    "results.export.monthCsv": {
        nl: "Download de maandtotalen als CSV",
        en: "Download the monthly totals as CSV",
    },

    // --- The Profielen Excel export (remake: ChartProfielen's gr_exportMenu) -------------------------------
    // Menu labels are verbatim from that group's Level.level.xml; column headers from f_getProfileTypeName
    // and f_getEnergyDataObjectExportMap.
    "export.menu": {
        nl: "Exporteren",
        en: "Export",
    },
    "export.asData": {
        nl: "Exporteer als data",
        en: "Export as data",
    },
    "export.asPhoto": {
        nl: "Exporteer als foto",
        en: "Export as photo",
    },
    "export.col.from": {
        nl: "Van",
        en: "From",
    },
    "export.col.to": {
        nl: "Naar",
        en: "To",
    },
    "export.col.value": {
        nl: "Waarde",
        en: "Value",
    },
    "export.col.name": {
        nl: "Naam",
        en: "Name",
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
        nl: "Er zijn geen actieve elektrische apparaatstromen om uit te splitsen.",
        en: "There are no active electrical device flows to break down.",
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
        nl: "Geen CO2-gegevens in deze payload.",
        en: "No CO2 data in this payload.",
    },
    "results.costs.noCarrierData": {
        nl: "Geen kosten-data in deze payload (geen actieve dragers).",
        en: "No cost data in this payload (no active carriers).",
    },
    "results.costs.noAssetData": {
        nl: "Geen kosten-data in deze payload (geen actieve assets).",
        en: "No cost data in this payload (no active assets).",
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
    "results.capex.configure": {
        nl: "Klik hier om de CAPEX- en onderhoudsberekening te configureren",
        en: "Click here to configure the CAPEX and maintenance calculation",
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
    "results.capex.investment": {
        nl: "Initiële investering",
        en: "Initial investment",
    },
    "results.capex.maintenancePerYear": {
        nl: "Onderhoud",
        en: "Maintenance",
    },
    "results.capex.payback": {
        nl: "Terugverdientijd",
        en: "Payback time",
    },
    "results.capex.returnPerYear": {
        nl: "Rendement per jaar",
        en: "Return per year",
    },
    "results.capex.returnOverLifetime": {
        nl: "Rendement over de levensduur",
        en: "Return over the lifetime",
    },
    "results.capex.addedInvestment": {
        nl: "Extra investering",
        en: "Added investment",
    },
    "results.capex.savingPerYear": {
        nl: "Besparing",
        en: "Saving",
    },
    "results.capex.costsPerYear": {
        nl: "CAPEX & Onderhoud",
        en: "CAPEX & Maintenance",
    },
    "results.capex.costsOverLifetime": {
        nl: "CAPEX & Onderhoud over de levensduur",
        en: "CAPEX & Maintenance over the lifetime",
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
    "results.conn.noTariffsTitle": {
        nl: "Geen nettarieven voor de netbeheerder van dit gebied.",
        en: "No grid tariffs for the grid operator of this area.",
    },
    "results.conn.noTariffsNote": {
        nl: "Voor deze netbeheerder en dit jaar is er geen tariefblad, dus deze grafiek kan niet worden getoond.",
        en: "There is no tariff sheet for this grid operator and year, so this chart cannot be shown.",
    },
    "results.conn.needGcOrHubTitle": {
        nl: "Deze grafiek is alleen beschikbaar voor: één aansluiting of een energiehub.",
        en: "This chart is available only for: one grid connection or an energy hub.",
    },
    "results.conn.noGroupContractTitle": {
        nl: "Geen groepscontract voor deze energiehub.",
        en: "No group contract for this energy hub.",
    },
    "results.conn.noGroupContractNote": {
        nl: "Een groepscontract is er alleen voor grootverbruikers. Deze energiehub heeft geen grootverbruikaansluiting.",
        en: "A group contract is for large connections only. This energy hub has no large connection.",
    },
    "results.conn.noGroupContractTitle": {
        nl: "Geen groepscontract voor deze energiehub.",
        en: "No group contract for this energy hub.",
    },
    "results.conn.noGroupContractNote": {
        nl: "Een groepscontract is er alleen voor grootverbruikers. Deze energiehub heeft geen grootverbruikaansluiting.",
        en: "A group contract is for large connections only. This energy hub has no large connection.",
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
    "results.gto.needGroupTitle": {
        nl: "Deze grafiek is alleen beschikbaar voor: een groep van aansluitingen.",
        en: "This chart is available only for: a group of grid connections.",
    },
    "results.gto.noCurrentSituation": {
        nl: "Let op: voor deze selectie is geen huidige situatie bekend, omdat er bedrijven in zitten waarvan geen data is ontvangen. De grafiek toont alleen het scenario.",
        en: "Note: no current situation is known for this selection, because it holds companies we received no data from. The chart shows the scenario only.",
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
    "results.conn.unknown": {
        nl: "Onbekend",
        en: "Unknown",
    },
    "results.conn.withoutGroupContract": {
        nl: "Totaal zonder GTO",
        en: "Total without GTO",
    },
    "results.conn.withGto": {
        nl: "Totaal met GTO",
        en: "Total with GTO",
    },
    "results.conn.calculation": {
        nl: "Berekening aansluitkosten",
        en: "Connection cost calculation",
    },
    "results.conn.calculation.gto": {
        nl: "GTO",
        en: "GTO",
    },
    "results.totalWaterfall.totalAfter": {
        nl: "Totaal na {years} jaar",
        en: "Total after {years} years",
    },
    "results.totalWaterfall.horizon": {
        nl: "Horizon",
        en: "Horizon",
    },
    "results.totalWaterfall.interval": {
        nl: "Interval",
        en: "Interval",
    },
    "results.totalWaterfall.years": {
        nl: "{years} jaar",
        en: "{years} years",
    },
    "results.totalWaterfall.resetTitle": {
        nl: "Terug naar de langste levensduur ({years} jaar)",
        en: "Back to the longest lifetime ({years} years)",
    },
    "results.totalWaterfall.reset": {
        nl: "Terugzetten",
        en: "Reset",
    },
    "results.totalWaterfall.perYear": {
        nl: "Totale kosten per jaar",
        en: "Total costs per year",
    },
    "results.conn.calculation.waterfall": {
        nl: "Waterval",
        en: "Waterfall",
    },
    "results.conn.calculation.default": {
        nl: "Standaard",
        en: "Default",
    },
    "results.conn.gtoTotal": {
        nl: "GTO-kosten",
        en: "GTO costs",
    },
    "results.conn.smallConnections": {
        nl: "Kleinverbruikaansluitingen ({n}), apart afgerekend",
        en: "Small connections ({n}), charged on their own",
    },
    "results.conn.monthlyPeaks": {
        nl: "Maandpieken",
        en: "Monthly peaks",
    },

    // --- Netbelasting heatmap — scale pills, provenance lines, legend bands ------------------
    "heat.scale.max": {
        nl: "Hoogste piek",
        en: "Highest peak",
    },
    "heat.scale.netcap": {
        nl: "Netlimieten",
        en: "Grid limits",
    },
    "heat.scale.huis": {
        nl: "Huisaansluiting",
        en: "Home connection",
    },
    "heat.blocked.allZero": {
        nl: "De reeks is overal nul, dus er is geen grootste waarde om op te schalen.",
        en: "The series is zero everywhere, so there is no largest value to scale to.",
    },
    "heat.blockedTitle": {
        nl: "Deze selectie heeft geen kwartierreeks over het jaar, en zonder die reeks is er geen raster te vullen.",
        en: "This selection has no quarter-hour series over the year, and without that series there is no grid to fill.",
    },
    "heat.panelTitle": {
        nl: "Piekbelasting per maand en uur van de dag",
        en: "Peak load per month and hour of the day",
    },
    "heat.scaleInText.max": {
        nl: "de hoogste piek",
        en: "the highest peak",
    },
    "heat.scaleLeadIn": {
        nl: "Kleur ten opzichte van",
        en: "Colour relative to",
    },
    "heat.scaleInText.offtakeLimit": {
        nl: "de afnamelimiet",
        en: "the offtake limit",
    },
    "heat.scaleInText.feedinLimit": {
        nl: "de terugleverlimiet",
        en: "the feed-in limit",
    },
    "heat.scaleInText.huis": {
        nl: "de huisaansluiting",
        en: "the home connection",
    },
    "heat.overScale": {
        nl: "Boven de limiet",
        en: "Above the limit",
    },
    "heat.tooltipValue": {
        nl: "{word}: {kW} kW",
        en: "{word}: {kW} kW",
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
    "results.chartTitle.scenarioExport": {
        nl: "Scenario export",
        en: "Scenario export",
    },
    "results.chartTitle.capexMaintenance": {
        nl: "CAPEX & Onderhoud",
        en: "CAPEX & Maintenance",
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
    "results.chartTitle.gto": {
        nl: "Groepscontract capaciteit",
        en: "Group contract capacity",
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
    "results.chartNote.scenarioExport": {
        nl: "Schrijft de uitkomsten van het huidige scenario naar het Excel-exportbestand.",
        en: "Writes the outcomes of the current scenario to the Excel export file.",
    },
    "scenarioExport.clear": {
        nl: "Clear ExportSheet",
        en: "Clear ExportSheet",
    },
    "scenarioExport.nameLabel": {
        nl: "Wat is de naam van het scenario?",
        en: "What is the name of the scenario?",
    },
    "scenarioExport.export": {
        nl: "Exporteer",
        en: "Export",
    },
    "scenarioExport.exportFailed": {
        nl: "Exporteren is mislukt.",
        en: "The export failed.",
    },
    "scenarioExport.clearFailed": {
        nl: "Leegmaken is mislukt.",
        en: "Clearing the export failed.",
    },
    "results.chartNote.capexMaintenance": {
        nl: "Investerings- en onderhoudskosten per jaar en over de levensduur, per asset-type of als totaal.",
        en: "Investment and maintenance costs per year and over the lifetime, per asset type or as a total.",
    },
    "results.chartNote.connectionCosts": {
        nl: "Nettarieven per aansluiting (fysiek, contract, transport, maandpiek) — alleen per individuele aansluiting, en alleen met een tariefblad van de netbeheerder.",
        en: "Grid tariffs per connection (physical, contract, transport, monthly peak) — only per individual connection, and only with a tariff sheet of the grid operator.",
    },
    "results.chartNote.energyCosts": {
        nl: "Importkosten, exportopbrengst en netto energiekosten per maand en per drager (day-ahead-prijs, energiebelasting-staffel en btw).",
        en: "Import costs, export revenue and net energy costs per month and per carrier (day-ahead price, energy-tax brackets and VAT).",
    },
    "results.chartNote.totalCosts": {
        nl: "Som van energiekosten, aansluitkosten en CAPEX & Onderhoud per jaar. De aansluitkosten zijn alleen bekend per individuele aansluiting; elders tellen ze als 0.",
        en: "Sum of energy costs, connection costs and CAPEX & Maintenance per year. Connection costs are only known per individual connection; elsewhere they count as 0.",
    },
    "results.chartNote.co2": {
        nl: "CO₂ door energie-import: per maand en per drager (elektriciteit via het uurlijkse emissieprofiel, overige dragers via de life-cycle-factoren).",
        en: "CO₂ from energy import: per month and per carrier (electricity via the hourly emission profile, other carriers via the life-cycle factors).",
    },
    "results.chartNote.gto": {
        nl: "Wat een gezamenlijk transportcontract van een groep aansluitingen nodig heeft, naast wat de leden afzonderlijk nodig hebben.",
        en: "What a joint transport contract of a group of connections needs, next to what the members need on their own.",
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
    "scope.nodeType.SUBMV": {
        nl: "MS-lus",
        en: "MV loop",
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
    "scope.nodeType.DISTRIBUTION": {
        nl: "Warmtedistributieknooppunt",
        en: "Heat distribution node",
    },
    "scope.nodeType.TRANSPORT": {
        nl: "Warmtetransportknooppunt",
        en: "Heat transport node",
    },
    "scope.nodeType.ROOT": {
        nl: "Warmtenet-hoofdknooppunt",
        en: "District heating root node",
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
        nl: "Verslepen",
        en: "Drag",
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
        nl: "“404” betekent dat de engine dit id niet kent.",
        en: "“404” means the engine does not know this id.",
    },
    "company.selectScenario": {
        nl: "Selecteer een scenario",
        en: "Select a scenario",
    },
    "company.customScenarioNote": {
        nl: "Voor deze aansluiting is geen preset beschikbaar: het projectbestand heeft er geen scenario-record voor.",
        en: "No preset is available for this grid connection: the project file has no scenario record for it.",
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
    "map.attr.pdokAerial": {
        nl: "© PDOK / Beeldmateriaal Nederland — luchtfoto 25 cm",
        en: "© PDOK / Beeldmateriaal Nederland — aerial photo 25 cm",
    },
    "map.legend.selectionMany": {
        nl: "Selectie (gekozen panden)",
        en: "Selection (chosen buildings)",
    },
    "map.legend.selectionOne": {
        nl: "Selectie (gekozen pand)",
        en: "Selection (chosen building)",
    },
    /** lux2 — the legend's row for a STANDING energy hub's members: the same row as the selection
        rows above, with the hub's own word and the hub teal the map paints them in */
    "map.legend.hubMembers": {
        nl: "Energiehub",
        en: "Energy hub",
    },
    "map.legend.selectionRing": {
        nl: "Aansluitingen van het gekozen pand",
        en: "Grid connections of the chosen building",
    },
    "map.legend.selectionRingNote": {
        nl: "Een ring per adres, boven de kleur. De dikke, grote ring is het adres dat het paneel rechts toont.",
        en: "One ring per address, on top of the colour. The thick, larger ring is the address shown in the panel on the right.",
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
    "map.legend.neighbourhood": {
        nl: "Buurt",
        en: "Neighbourhood",
    },
    /** lux2 — the legend's row for a building or asset whose data is hidden from the user, as some are in a
        public version: the map draws it see-through with a dashed outline, and a click on it selects the whole area */
    "map.legend.hiddenData": {
        nl: "Afgeschermd, niet apart te selecteren",
        en: "Hidden, cannot be selected on its own",
    },
    "map.legend.gcNoBuilding": {
        nl: "Aansluiting zonder pand",
        en: "Grid connection without a building",
    },
    /** The grid nodes, a row per type, from low to high voltage. */
    "map.legend.lvlvStation": {
        nl: "LS-LS station",
        en: "LV-LV station",
    },
    "map.legend.mvlvStation": {
        nl: "MS-LS station",
        en: "MV-LV station",
    },
    "map.legend.mvmvStation": {
        nl: "MS-MS station",
        en: "MV-MV station",
    },
    "map.legend.hvmvStation": {
        nl: "HS-MS station",
        en: "HV-MV station",
    },
    "map.legend.hvhvStation": {
        nl: "HS-HS station",
        en: "HV-HV station",
    },
    "map.legend.distributionHeatStation": {
        nl: "Warmtedistributie station",
        en: "Heat distribution station",
    },
    "map.legend.transportHeatStation": {
        nl: "Warmtetransport station",
        en: "Heat transport station",
    },
    "map.legend.heatStation": {
        nl: "Warmtebron station",
        en: "Heat source station",
    },
    "map.legend.buildingsTitle": {
        nl: "Gebouwen & Aansluitingen",
        en: "Buildings & Grid Connections",
    },
    "map.legend.stationsTitle": {
        nl: "Stations",
        en: "Stations",
    },
    /** The legend heading of the active building layer. The layer's own name follows it. */
    "map.legend.overlayTitle": {
        nl: "Kaartlaag",
        en: "Map layer",
    },
    "map.legend.mvCable": {
        nl: "MS-kabel",
        en: "MV cable",
    },
    "map.legend.lvCable": {
        nl: "LS-kabel",
        en: "LV cable",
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
        nl: "Capaciteitskaart",
        en: "Capacity map",
    },
    "map.legend.capacityNote": {
        nl: "({source}, {direction})",
        en: "({source}, {direction})",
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
        nl: "Storingen",
        en: "Outages",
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
        nl: "Verzorgingsgebieden",
        en: "Supply areas",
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
        nl: "Laadpalen",
        en: "Charging points",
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
    "map.readout.capKicker": {
        nl: "Voedingsgebied",
        en: "Supply area",
    },
    "map.readout.capAvailable": {
        nl: "Aanwezige transportcapaciteit",
        en: "Available transport capacity",
    },
    "map.readout.capRequired": {
        nl: "Benodigde transportcapaciteit",
        en: "Required transport capacity",
    },
    "map.readout.capRequests": {
        nl: "Unieke verzoeken in een wachtrij",
        en: "Unique requests in a queue",
    },
    "map.readout.capQueue": {
        nl: "Wachtrij in vermogen",
        en: "Queue in capacity",
    },
    "map.readout.capTennet": {
        nl: "Capaciteit TenneT",
        en: "TenneT capacity",
    },
    "map.readout.capResolved": {
        nl: "Verwacht moment dat netuitbreidingen gereed zijn",
        en: "Expected completion of grid reinforcements",
    },
    "map.readout.capTennetKicker": {
        nl: "TenneT-congestiegebied",
        en: "TenneT congestion area",
    },
    "map.readout.nbnlSource": {
        nl: "Bron: Capaciteitskaart Netbeheer Nederland",
        en: "Source: Capaciteitskaart Netbeheer Nederland",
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
    "app.error.engine": {
        nl: "Geen verbinding met de Engine.",
        en: "No connection to the Engine.",
    },
    /** remake — next to the logo when the model is a public version */
    "app.publicVersion.warning": {
        nl: "Dit is een publieke versie met beperkte functionaliteiten",
        en: "This is a public version with limited features",
    },
    /** remake — the explanation behind the ⓘ next to that warning */
    "app.publicVersion.info": {
        nl: "In de publieke variant zijn een aantal functionaliteiten uitgezet en zijn bepaalde bedrijven en hun data afgeschermd.",
        en: "In the public version some features are switched off, and certain companies and their data are hidden.",
    },
    /** lux2 — the title of that explanation, and the warning itself where the full sentence does not fit */
    "app.publicVersion.title": {
        nl: "Publieke versie",
        en: "Public version",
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
    "app.exitFullscreen": {
        nl: "Volledig scherm uit",
        en: "Exit full screen",
    },
    "app.endSession": {
        nl: "Stoppen",
        en: "Stop",
    },
    "app.endSessionHint": {
        nl: "Model stoppen",
        en: "Stop the model",
    },
    /** lux2 — the button on the bar that downloads the model with the results of its year as an ESDL file */
    "app.esdlExport": {
        nl: "ESDL",
        en: "ESDL",
    },
    "app.esdlExport.hint": {
        nl: "Download het model en de resultaten van het gesimuleerde jaar als ESDL-bestand",
        en: "Download the model and the results of the calculated year as an ESDL file",
    },
    /** lux2 — the pop-up when the settings changed since the year was last simulated; nothing is downloaded */
    "app.esdlExport.outOfDate": {
        nl: "De instellingen zijn veranderd sinds het jaar voor het laatst is gesimuleerd. Klik eerst op 'Jaar simuleren' en exporteer daarna opnieuw.",
        en: "The settings have changed since the year was last calculated. First click 'Calculate year', then export again.",
    },
    "app.esdlExport.failed": {
        nl: "Het ESDL-bestand kon niet worden gemaakt: {error}",
        en: "The ESDL file could not be made: {error}",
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
        nl: "Capaciteitskaart (voedingsgebieden)",
        en: "Capacity map (supply areas)",
    },
    /** `\u00AD` is a SOFT HYPHEN: the layer tile is 74px and this word is wider, and with no Dutch
     *  hyphenation dictionary for `hyphens: auto` the fallback chops it as "Congestiekaa"/"rt". It marks
     *  where the compound may split, shows as "Congestie-"/"kaart" only when it must, and is invisible
     *  otherwise. Nothing else reads this key. */
    "app.layers.congestionShort": {
        nl: "Capaciteits\u00ADkaart",
        en: "Capacity map",
    },
    "app.layers.congOfftake": {
        nl: "Levering",
        en: "Delivery",
    },
    "app.layers.congFeedin": {
        nl: "Teruglevering",
        en: "Feed-in",
    },
    "app.layers.capDirection": {
        nl: "Richting",
        en: "Direction",
    },
    "app.layers.capSource": {
        nl: "Netbeheerder",
        en: "Grid operator",
    },
    "app.layers.capSourceTotal": {
        nl: "Totaal",
        en: "Total",
    },
    "app.layers.capSourceTennet": {
        nl: "TenneT",
        en: "TenneT",
    },
    "app.layers.capSourceDso": {
        nl: "DSO",
        en: "DSO",
    },
    "app.layers.feeders": {
        nl: "Verzorgingsgebieden (LV/MS/HV)",
        en: "Supply areas (LV/MV/HV)",
    },
    "app.layers.feedersNote": {
        nl: "Bottom-up uit de pand→trafo-koppeling (flex-lab). Hoger niveau = optelsom van het lagere. Klik een gebied voor de geneste keten.",
        en: "Bottom-up from the building→transformer link (flex-lab). A higher level is the sum of the lower one. Click an area for the nested chain.",
    },
    "app.readout.peakFeedinShort": {
        nl: "Piek teruglev.",
        en: "Peak feed-in",
    },

    // --- Energy hub — the pipes button ----------------------
    "ehub.pipes": {
        nl: "Leidingen",
        en: "Pipes",
    },
    "ehub.pipesNote": {
        nl: "staat nu in het Lagen-menu rechtsonder",
        en: "now sits in the Layers menu at the bottom right",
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
    "capex.asset.storageHeat": {
        nl: "Warmtebuffer",
        en: "Heat buffer",
    },
    "capex.asset.storageHeatATES": {
        nl: "WKO",
        en: "ATES",
    },
    "capex.asset.hydrogenVehicle": {
        nl: "Waterstof Auto's",
        en: "Hydrogen cars",
    },
    "capex.asset.hydrogenVan": {
        nl: "Waterstof busjes",
        en: "Hydrogen vans",
    },
    "capex.asset.petroleumFuelVehicle": {
        nl: "Brandstof auto's",
        en: "Fuel cars",
    },
    "capex.asset.petroleumFuelVan": {
        nl: "Brandstof busjes",
        en: "Fuel vans",
    },
    "capex.asset.petroleumFuelTruck": {
        nl: "Brandstof trucks",
        en: "Fuel trucks",
    },
    "capex.asset.storageGas": {
        nl: "Gasopslag",
        en: "Gas storage",
    },
    "capex.asset.hydrogenBurner": {
        nl: "Waterstofbranders",
        en: "Hydrogen burners",
    },
    "capex.asset.ironPowderBurner": {
        nl: "IJzerpoederbranders",
        en: "Iron powder burners",
    },
    "capex.asset.heatDeliverySet": {
        nl: "Warmte-afleversets",
        en: "Heat delivery sets",
    },
    "capex.asset.heatPumpGround": {
        nl: "Bodemwarmtepompen",
        en: "Ground source heat pumps",
    },
    "capex.asset.heatPumpWater": {
        nl: "Water-water warmtepompen",
        en: "Water source heat pumps",
    },
    "capex.asset.methaneChp": {
        nl: "Gas WKK's",
        en: "Gas CHPs",
    },
    "capex.asset.airConditioner": {
        nl: "Airco's",
        en: "Air conditioners",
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

    // --- Small components — chart export, tabs, KPI delta, theme, legend, live clock ----------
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
    /** lux2 — the theme button's name, shown on hover */
    "theme.title": {
        nl: "Thema",
        en: "Theme",
    },
    /** lux2 — the language button's name, shown on hover; in both languages, so either reader finds it */
    "lang.switch": {
        nl: "Taal / Language",
        en: "Taal / Language",
    },
    "mapLegend.empty": {
        nl: "Niets om uit te leggen: er staat nog geen laag aan.",
        en: "Nothing to explain: no layer is switched on yet.",
    },
    "live.pauseAria": {
        nl: "Pauzeer",
        en: "Pause",
    },
    "live.playAria": {
        nl: "Speel af",
        en: "Play",
    },
    "live.slower": {
        nl: "Langzamer afspelen",
        en: "Play slower",
    },
    "live.faster": {
        nl: "Sneller afspelen",
        en: "Play faster",
    },
    "live.speed.title": {
        nl: "Afspeelsnelheid (gesimuleerde tijd per seconde)",
        en: "Playback speed (simulated time per second)",
    },
    "live.speed.name": {
        nl: "Afspeelsnelheid",
        en: "Playback speed",
    },
    "live.speed.min": {
        nl: "{n} min/s",
        en: "{n} min/s",
    },
    "live.speed.hour": {
        nl: "{n} uur/s",
        en: "{n} h/s",
    },
    "live.speed.day": {
        nl: "{n} dag/s",
        en: "{n} day/s",
    },
    "live.moment": {
        nl: "Gesimuleerd moment",
        en: "Simulated moment",
    },
    "live.scrubAria": {
        nl: "Moment in het gesimuleerde jaar",
        en: "Moment in the simulated year",
    },
    "heat.tooltipMultiple": {
        nl: "{x} x {scale}",
        en: "{x} x {scale}",
    },
    "heat.tooltipPercent": {
        nl: "{pct} % van {scale}",
        en: "{pct} % of {scale}",
    },
    "heat.axisHourOfDay": {
        nl: "uur van de dag",
        en: "hour of the day",
    },
    "map.overlay.bucket.noPv": {
        nl: "geen PV",
        en: "no PV",
    },
    "map.overlay.bucket.noGeneration": {
        nl: "geen opwek",
        en: "no generation",
    },
    "map.overlay.bucket.heatStrategy.gasGrid": {
        nl: "gasnet",
        en: "gas grid",
    },
    "map.overlay.bucket.heatStrategy.allElectric2040": {
        nl: "all-electric 2040",
        en: "all-electric 2040",
    },
    "map.overlay.bucket.heatStrategy.allElectric2050": {
        nl: "all-electric 2050",
        en: "all-electric 2050",
    },
    "map.overlay.bucket.heatStrategy.dhShortTerm": {
        nl: "warmtenet korte termijn",
        en: "district heating, short term",
    },
    "map.overlay.bucket.heatStrategy.dhLongTerm": {
        nl: "warmtenet lange termijn",
        en: "district heating, long term",
    },
    "map.overlay.bucket.heatStrategy.savings": {
        nl: "besparingsbuurt",
        en: "savings neighbourhood",
    },
    "map.overlay.bucket.heatStrategy.newConstruction": {
        nl: "nieuwbouw",
        en: "new construction",
    },
    "map.overlay.bucket.heatStrategy.businessPark": {
        nl: "bedrijventerrein",
        en: "business park",
    },
    "map.overlay.bucket.heatStrategy.excluded": {
        nl: "onbekend",
        en: "unknown",
    },
    "map.overlay.bucket.noChange": {
        nl: "geen verandering",
        en: "no change",
    },
    "map.overlay.bucket.lower": {
        nl: "lager",
        en: "lower",
    },
    "map.overlay.bucket.higher": {
        nl: "hoger",
        en: "higher",
    },
    "map.overlay.bucket.heating.gasBurner": {
        nl: "gasketel",
        en: "gas boiler",
    },
    "map.overlay.bucket.heating.gasChp": {
        nl: "WKK op gas",
        en: "gas CHP",
    },
    "map.overlay.bucket.heating.hybridHeatpump": {
        nl: "hybride warmtepomp",
        en: "hybrid heat pump",
    },
    "map.overlay.bucket.heating.electricHeatpump": {
        nl: "elektrische warmtepomp",
        en: "electric heat pump",
    },
    "map.overlay.bucket.heating.districtHeat": {
        nl: "warmtenet",
        en: "district heating",
    },
    "map.overlay.bucket.heating.ltDistrictHeat": {
        nl: "lage-temperatuur warmtenet",
        en: "low-temperature district heating",
    },
    "map.overlay.bucket.heating.hydrogenBurner": {
        nl: "waterstofketel",
        en: "hydrogen boiler",
    },
    "map.overlay.bucket.heating.ironPowderBurner": {
        nl: "ijzerpoederbrander",
        en: "iron powder burner",
    },
    "map.overlay.bucket.heating.ates": {
        nl: "WKO",
        en: "ATES",
    },
    "map.overlay.bucket.heating.custom": {
        nl: "custom systeem",
        en: "custom",
    },
    "map.overlay.bucket.heating.none": {
        nl: "geen verwarming",
        en: "no heating",
    },
    "map.overlay.bucket.heating.mixed": {
        nl: "gemengd",
        en: "mixed",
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

    // --- Left rail (ControlPanel) and onboarding splash -------------------------------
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
    "controls.section.local": {
        nl: "Individuele assets toevoegen",
        en: "Adding individual assets",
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
        nl: "Batterij",
        en: "Battery",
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
    "customgc.pick.transformer.SOLARFARM": {
        nl: "Selecteer een trafostation waar je het zonnepark op wilt aansluiten",
        en: "Select the substation you want to connect the solar park to",
    },
    "customgc.pick.transformer.WINDFARM": {
        nl: "Selecteer een trafostation waar je de windmolen op wilt aansluiten",
        en: "Select the substation you want to connect the wind turbine to",
    },
    "customgc.pick.transformer.BATTERY": {
        nl: "Selecteer een trafostation waar je de batterij op wilt aansluiten",
        en: "Select the substation you want to connect the battery to",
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
        nl: "INSTELLINGEN - BATTERIJ",
        en: "SETTINGS - BATTERY",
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
    "controls.saveScenario.busy": {
        nl: "Opslaan…",
        en: "Saving…",
    },
    "controls.saveScenario.nameLabel": {
        nl: "Naam van het scenario",
        en: "Scenario name",
    },
    "controls.saveScenario.confirm": {
        nl: "Opslaan",
        en: "Save",
    },
    "controls.saveScenario.cancel": {
        nl: "Annuleren",
        en: "Cancel",
    },
    "controls.saveScenario.exists": {
        nl: 'Er bestaat al een opgeslagen scenario met de naam "{name}". Weet je zeker dat je het wilt overschrijven?',
        en: 'A saved scenario named "{name}" already exists. Are you sure you want to overwrite it?',
    },
    "controls.saveScenario.overwrite": {
        nl: "Overschrijven",
        en: "Overwrite",
    },
    "controls.pickScenario.failed": {
        nl: "Het scenario kon niet worden geladen.",
        en: "The scenario could not be loaded.",
    },
    "controls.saveScenario.failed": {
        nl: "Het scenario kon niet worden opgeslagen.",
        en: "The scenario could not be saved.",
    },
    "controls.saveScenario.noUser": {
        nl: "Het scenario kon niet worden opgeslagen: er is geen gebruiker ingelogd.",
        en: "The scenario could not be saved: no user is logged in.",
    },
    "controls.typeAria": {
        nl: "Type",
        en: "Type",
    },
    "controls.ehub.configured": {
        nl: "Er staat een energiehub open",
        en: "An energy hub is open",
    },
    "controls.ehub.active": {
        nl: "De energiehub staat aan",
        en: "The energy hub is on",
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
    "controls.customNote": {
        nl: "Een handmatige schuif zet het scenario op ",
        en: "Moving a slider by hand sets the scenario to ",
    },

    // --- Chart download names — the id in the PNG file name and the download aria-label ---------------------------
    "common.on": {
        nl: "aan",
        en: "on",
    },
    "mapLegend.title": {
        nl: "Legenda",
        en: "Legend",
    },

    // --- The ⓘ next to each group in the map legend: what the layer shows, and how to read it -----------------
    // lux2 — `what` is one sentence about what the layer shows; `read` explains the colours, the numbers and
    // any choice the layer has. The building layers read these through lib/overlays.ts, the map layers through
    // lib/mapLayers.ts, and the two base groups straight from MapView.
    "mapLegend.info.buildings.what": {
        nl: "Alles in het gebied met een aansluiting op het net: panden, buurten en installaties zonder pand, zoals een zonnepark of een batterij.",
        en: "Everything in the area with a connection to the grid: buildings, neighbourhoods and installations without a building, such as a solar park or a battery.",
    },
    "mapLegend.info.buildings.read": {
        nl: "Met de gebouwlaag Standaard krijgt elk pand de kleur van zijn soort, zoals woning of bedrijf. Kies je een andere gebouwlaag, dan krijgen de panden de kleuren van die laag. Een gekozen pand of energiehub heeft een eigen kleur. Het getal is hoeveel er op de kaart staan.",
        en: "With the Default building layer, each building takes the colour of its kind, such as home or company. When you choose another building layer, the buildings take that layer's colours. A chosen building or energy hub has a colour of its own. The number is how many there are on the map.",
    },
    "mapLegend.info.stations.what": {
        nl: "De stations van het elektriciteitsnet en, als het project er een heeft, van het warmtenet.",
        en: "The stations of the electricity grid and, if the project has one, of the heat grid.",
    },
    "mapLegend.info.stations.read": {
        nl: "Elke soort station heeft een eigen vorm en kleur. Een driehoek is een klein station en een ruit een groot; hoe groter de vorm, hoe hoger de spanning. LS staat voor laagspanning, MS voor middenspanning en HS voor hoogspanning. Warmtestations zijn rondjes. Het getal is hoeveel er op de kaart staan.",
        en: "Each kind of station has its own shape and colour. A triangle is a small station and a diamond a large one; the bigger the shape, the higher the voltage. LV stands for low voltage, MV for medium voltage and HV for high voltage. Heat stations are dots. The number is how many there are on the map.",
    },
    "mapLegend.info.net.what": {
        nl: "De kabels van het elektriciteitsnet in het gebied.",
        en: "The cables of the electricity grid in the area.",
    },
    "mapLegend.info.net.read": {
        nl: "Elke soort kabel heeft een eigen kleur: laagspanning (LS) of middenspanning (MS). Zet de kaartlaag Kabels & lijnen uit om de kabels te verbergen.",
        en: "Each kind of cable has its own colour: low voltage (LV) or medium voltage (MV). Switch off the Cables & lines map layer to hide the cables.",
    },
    "mapLegend.info.capacity.what": {
        nl: "Hoeveel ruimte er nog op het elektriciteitsnet is voor nieuwe of grotere aansluitingen, volgens de landelijke capaciteitskaart van de netbeheerders.",
        en: "How much room there is left on the electricity grid for new or larger connections, according to the grid operators' national capacity map.",
    },
    "mapLegend.info.capacity.read": {
        nl: "Elk gebied krijgt een kleur: ruim, beperkt, vol of wachtrij / congestie. Boven de knop van deze kaartlaag kies je de netbeheerder (TenneT, DSO voor de regionale netbeheerder, of Totaal voor beide samen) en de richting (levering of teruglevering).",
        en: "Each area takes a colour: ample, limited, full or queue / congestion. Above this map layer's button you choose the grid operator (TenneT, DSO for the regional grid operator, or Total for both together) and the direction (delivery or feed-in).",
    },
    "mapLegend.info.electricityConsumption.what": {
        nl: "Hoeveel elektriciteit elk pand in een jaar verbruikt, volgens de laatste jaarsimulatie.",
        en: "How much electricity each building uses in a year, according to the latest year simulation.",
    },
    "mapLegend.info.electricityConsumption.read": {
        nl: "Elke kleur is een klasse in MWh per jaar, van minder dan 3 tot 500 of meer. Een pand met meerdere aansluitingen telt ze bij elkaar op. Grijs is onbekend. Het getal is hoeveel er op de kaart in die klasse vallen. Deze laag werkt pas na een jaarsimulatie.",
        en: "Each colour is a class in MWh per year, from less than 3 to 500 or more. A building with several connections adds them up. Grey is unknown. The number is how many on the map fall in that class. This layer only works after a year simulation.",
    },
    "mapLegend.info.pvProduction.what": {
        nl: "Hoeveel zonnepanelen elk pand heeft, als vermogen in kWp, zoals het nu in het model staat.",
        en: "How many solar panels each building has, as capacity in kWp, as the model holds it now.",
    },
    "mapLegend.info.pvProduction.read": {
        nl: "Elke kleur is een klasse, van geen zonnepanelen tot 500 kWp of meer. Een pand met meerdere aansluitingen telt ze bij elkaar op. Het getal is hoeveel er op de kaart in die klasse vallen.",
        en: "Each colour is a class, from no solar panels to 500 kWp or more. A building with several connections adds them up. The number is how many on the map fall in that class.",
    },
    "mapLegend.info.selfConsumption.what": {
        nl: "Welk deel van zijn eigen opgewekte stroom elk pand zelf gebruikt, over het gesimuleerde jaar.",
        en: "What share of its own generated electricity each building uses itself, over the simulated year.",
    },
    "mapLegend.info.selfConsumption.read": {
        nl: "Elke kleur is een klasse in procenten: hoe hoger, hoe meer het pand zelf gebruikt in plaats van terug te leveren aan het net. Panden zonder eigen opwek hebben een eigen klasse. Deze laag werkt pas na een jaarsimulatie.",
        en: "Each colour is a class in percent: the higher, the more the building uses itself instead of feeding it back into the grid. Buildings without their own generation have a class of their own. This layer only works after a year simulation.",
    },
    "mapLegend.info.gridImpact.what": {
        nl: "Hoeveel de hoogste afname of teruglevering van elk pand of elke buurt veranderd is sinds de eerste jaarsimulatie.",
        en: "How much the highest offtake or feed-in of each building or neighbourhood has changed since the first year simulation.",
    },
    "mapLegend.info.gridImpact.read": {
        nl: "Boven de knop van deze laag kies je afname of teruglevering. Elke kleur is een klasse: lager, geen verandering of hoger, in procenten. Alleen aansluitingen waarvan de eerste simulatie bewaard is krijgen een kleur. Deze laag werkt pas na een jaarsimulatie.",
        en: "Above this layer's button you choose offtake or feed-in. Each colour is a class: lower, no change or higher, in percent. Only connections whose first simulation was kept get a colour. This layer only works after a year simulation.",
    },
    "mapLegend.info.heatGrid.what": {
        nl: "Welke panden en buurten aan hetzelfde warmtenet hangen.",
        en: "Which buildings and neighbourhoods are connected to the same heat grid.",
    },
    "mapLegend.info.heatGrid.read": {
        nl: "Elk warmtenet heeft een eigen kleur. Heeft het warmtenet meerdere niveaus, dan kies je boven de knop van deze laag het hele warmtenet, het transportnet of het distributienet. Alleen wat warmte uit een warmtenet krijgt, kleurt mee; de rest is grijs.",
        en: "Each heat grid has its own colour. When the heat grid has several levels, you choose the whole heat grid, the transport network or the distribution network above this layer's button. Only what gets heat from a heat grid is coloured; the rest is grey.",
    },
    "mapLegend.info.heatStrategy.what": {
        nl: "Welke warmtestrategie elke buurt heeft, uit de plannen die bij het project horen.",
        en: "Which heat strategy each neighbourhood has, from the plans that come with the project.",
    },
    "mapLegend.info.heatStrategy.read": {
        nl: "Elke kleur is een strategie, zoals blijven op het gasnet, een warmtenet op korte of lange termijn, of all-electric. Elk pand krijgt de kleur van de strategie van zijn buurt.",
        en: "Each colour is a strategy, such as staying on the gas grid, a heat grid in the short or long term, or all-electric. Each building takes the colour of its neighbourhood's strategy.",
    },
    "mapLegend.info.heatingType.what": {
        nl: "Hoe elk pand of elke buurt verwarmd wordt, zoals het nu in het model staat.",
        en: "How each building or neighbourhood is heated, as the model holds it now.",
    },
    "mapLegend.info.heatingType.read": {
        nl: "Elke kleur is een soort verwarming, zoals een gasketel, een warmtepomp of een warmtenet. Een buurt krijgt de kleur van een soort die meer dan 90% van haar warmte levert; anders is ze gemengd.",
        en: "Each colour is a kind of heating, such as a gas boiler, a heat pump or district heating. A neighbourhood takes the colour of a kind that delivers more than 90% of its heat; otherwise it is mixed.",
    },
    "mapLegend.info.gridNeighbours.what": {
        nl: "Welke panden aan dezelfde lus van het middenspanningsnet (MS) hangen.",
        en: "Which buildings are connected to the same loop of the medium-voltage (MV) grid.",
    },
    "mapLegend.info.gridNeighbours.read": {
        nl: "Elke MS-lus heeft een eigen kleur en nummer. Het pand, de trafo erachter en alles wat verder aan die lus hangt, krijgen dezelfde kleur. Wat onder geen enkele lus valt, is onbekend.",
        en: "Each MV loop has its own colour and number. The building, the transformer behind it and everything else on that loop share one colour. Whatever is under no loop is unknown.",
    },
    "mapLegend.info.supplyAreas.what": {
        nl: "Onder welk station van het elektriciteitsnet elk pand valt.",
        en: "Which station of the electricity grid each building falls under.",
    },
    "mapLegend.info.supplyAreas.read": {
        nl: "Boven de knop van deze laag kies je de soort station, zoals MS-LS. Elk station van die soort heeft een eigen kleur, en alles wat eronder valt krijgt die kleur. Het getal is hoeveel er onder dat station vallen.",
        en: "Above this layer's button you choose the kind of station, such as MV-LV. Each station of that kind has its own colour, and everything under it takes that colour. The number is how many fall under that station.",
    },
    "mapLegend.info.congestion.what": {
        nl: "Hoe zwaar de trafo achter elk pand belast wordt: zijn hoogste belasting gedeeld door wat hij aankan.",
        en: "How heavily the transformer behind each building is loaded: its highest load divided by what it can handle.",
    },
    "mapLegend.info.congestion.read": {
        nl: "Elke kleur is een klasse in procenten: onder 60%, 60 tot 80%, 80 tot 100%, en 100% of meer (overbelast). Boven de knop van deze laag kies je afname, teruglevering of beide. De trafo's krijgen zelf ook die kleur. Deze laag werkt pas na een jaarsimulatie.",
        en: "Each colour is a class in percent: below 60%, 60 to 80%, 80 to 100%, and 100% or more (overloaded). Above this layer's button you choose delivery, feed-in or both. The transformers take that colour too. This layer only works after a year simulation.",
    },
    "mapLegend.info.energyLabel.what": {
        nl: "Het energielabel van elk pand, van A (zuinig) tot G (onzuinig).",
        en: "The energy label of each building, from A (efficient) to G (inefficient).",
    },
    "mapLegend.info.energyLabel.read": {
        nl: "Elke kleur is een label. Heeft een pand meerdere adressen, dan telt het slechtste label. Een pand zonder label is onbekend en hoort nooit bij een label.",
        en: "Each colour is a label. When a building has several addresses, the worst label counts. A building without a label is unknown and never joins a label.",
    },
    "mapLegend.info.parkingType.what": {
        nl: "Wat voor parkeren er is, bij panden en op parkeervlakken.",
        en: "What kind of parking there is, at buildings and on parking areas.",
    },
    "mapLegend.info.parkingType.read": {
        nl: "Elke kleur is een soort parkeren: publiek, privé, elektrisch, gehandicaptenplek of kiss & ride. Een pand waarvan alle woningen een eigen oprit hebben is privé; heeft één woning geen oprit, dan is het publiek. Een pand zonder woningen is onbekend.",
        en: "Each colour is a kind of parking: public, private, electric, disabled or kiss & ride. A building whose homes all have their own driveway is private; if one home has none, it is public. A building without homes is unknown.",
    },
    "mapLegend.info.custom.what": {
        nl: "Een voorbeeld van een eigen kaartlaag: elk pand krijgt de kleur van zijn bouwjaar.",
        en: "An example of a project's own layer: each building takes the colour of the year it was built.",
    },
    "mapLegend.info.custom.read": {
        nl: "Elke kleur is een bouwperiode, van voor 1945 tot vanaf 2005. Een project kan deze laag vervangen door een eigen kleuring met een eigen naam.",
        en: "Each colour is a building period, from before 1945 to from 2005. A project can replace this layer with its own colouring and its own name.",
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
    "rc.view.apparaten": {
        nl: "Apparaten",
        en: "Devices",
    },
    "rc.view.duurkromme": {
        nl: "Duurkromme",
        en: "Duration curve",
    },
    "rc.view.heatmap": {
        nl: "Heatmap",
        en: "Heatmap",
    },
    "rc.view.perMonth": {
        nl: "Maandtotalen",
        en: "Monthly totals",
    },
    "rc.view.overview": {
        nl: "Overzicht",
        en: "Overview",
    },
    "rc.view.pie": {
        nl: "Verdeling",
        en: "Distribution",
    },
    "rc.vat": {
        nl: "Btw",
        en: "VAT",
    },
    "rc.view.exclVat": {
        nl: "Excl. btw",
        en: "Excl. VAT",
    },
    "rc.view.inclVat": {
        nl: "Incl. btw",
        en: "Incl. VAT",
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
    "rc.period.peaks": {
        nl: "Pieken",
        en: "Peaks",
    },
    "rc.period.seasons": {
        nl: "Seizoenen",
        en: "Seasons",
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
    /* remake — the scope band above the column: WHAT these numbers describe, and the way into that
     connection's own portal. */
    "rc.scope.connection": {
        nl: "Aansluiting {name}",
        en: "Connection {name}",
    },
    "rc.scope.connection.large": {
        nl: "Grootverbruikaansluiting {name}",
        en: "Large-scale connection {name}",
    },
    "rc.scope.connection.small": {
        nl: "Kleinverbruikaansluiting {name}",
        en: "Small-scale connection {name}",
    },
    "rc.scope.building": {
        nl: "Pandtotaal over {count} aansluitingen",
        en: "Building total over {count} connections",
    },
    "rc.scope.selection": {
        nl: "Een selectie van {count} aansluitingen",
        en: "A selection of {count} connections",
    },
    /** The results band while it shows the energy hub's own total. */
    "rc.scope.ehub": {
        nl: "Totaal van energiehub",
        en: "Energy hub total",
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
        nl: "{label} — niet in deze selectie",
        en: "{label} — not in this selection",
    },
    "rc.mode.dead": {
        nl: "{label} — niet beschikbaar: nog geen grafieken met data",
        en: "{label} — not available: no charts with data yet",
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
    "rc.calc.loadingScenario": {
        nl: "Bezig met inladen scenario…",
        en: "Loading scenario…",
    },
    "rc.calc.saved": {
        nl: "Opgeslagen ✓",
        en: "Saved ✓",
    },
    "rc.calc.notSaved": {
        nl: "Niet opgeslagen ✕",
        en: "Not saved ✕",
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
    /** What a screen reader hears the moment the picture goes stale; the veil and the label are colour and shape only. */
    "rc.stale.status": {
        nl: "Let op: de getoonde resultaten zijn verouderd. Simuleer het jaar om ze bij te werken.",
        en: "Note: the results shown are outdated. Calculate the year to bring them up to date.",
    },
    "rc.opt.deadView": {
        nl: "{label} — niet beschikbaar",
        en: "{label} — not available",
    },
    "rc.timeBar": {
        nl: "Tijdbalk",
        en: "Time bar",
    },
    "rc.scopeDead.nodeTitle": {
        nl: "Deze grafiek is niet beschikbaar voor een netstation.",
        en: "This chart is not available for a grid station.",
    },
    "rc.scopeDead.nodeNote": {
        nl: "Een netstation meet alleen de netto stroom erdoorheen. Kies een aansluiting of het hele gebied.",
        en: "A grid station only measures the net flow through it. Choose a connection or the whole area.",
    },
    "rc.tool.ylock": {
        nl: "Zelfde y-as — verbruik en productie op één schaal, zodat hun hoogtes te vergelijken zijn; uit schaalt elk paneel op zijn eigen piek",
        en: "Same y-axis — consumption and production on one scale, so their heights compare; off, each panel scales to its own peak",
    },
    "rc.tool.ylock.name": {
        nl: "Zelfde y-as",
        en: "Same y-axis",
    },
    "rc.tool.quarterHours": {
        nl: "Kwartierwaarden",
        en: "Quarter-hour values",
    },
    "rc.prof.dailyAverages": {
        nl: "daggemiddelden",
        en: "daily averages",
    },
    "rc.prof.noCarrierSeries": {
        nl: "Geen tijdreeks voor {carrier}",
        en: "No time series for {carrier}",
    },
    "rc.prof.live.idle": {
        nl: "De live simulatie staat nog stil. Start hem met de klok bovenaan.",
        en: "The live simulation has not started yet. Start it with the clock at the top.",
    },
    "rc.prof.noYearSeries": {
        nl: "Geen consumptie en productie voor deze keuze",
        en: "No consumption and production for this choice",
    },
    "rc.prof.noYearSeriesNote": {
        nl: "Voor deze energiedrager en periode heeft de doorrekening geen reeksen. Kies een andere energiedrager of periode, of bekijk Import/Export.",
        en: "For this energy carrier and period the run has no series. Pick another energy carrier or period, or use Import/Export.",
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
    "rc.kf.current": {
        nl: "Huidig",
        en: "Current",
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
    "rc.tot.heatUse": {
        nl: "Gebruik",
        en: "Use",
    },
    "rc.tot.heatSource": {
        nl: "Bron",
        en: "Source",
    },
    "rc.tot.fuelLoss": {
        nl: "{carrier} verliezen",
        en: "{carrier} losses",
    },
    "rc.tot.districtHeatLoss": {
        nl: "Warmtenet verliezen",
        en: "District heating losses",
    },
    "rc.tot.heatPumpElectricity": {
        nl: "Stroom voor warmtepomp",
        en: "Electricity for heat pump",
    },
    "rc.tot.ambientHeat": {
        nl: "Warmte uit omgeving",
        en: "Heat from surroundings",
    },
    "rc.tot.electricHeaterElectricity": {
        nl: "Stroom voor elektrische kachel",
        en: "Electricity for electric heater",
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
