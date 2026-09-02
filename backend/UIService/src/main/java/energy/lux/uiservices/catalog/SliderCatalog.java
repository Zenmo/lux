package energy.lux.uiservices.catalog;
import com.anylogic.engine.Pair;
import energy.lux.engine.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.ProjectSettings;
import energy.lux.uiservices.scenario.VehicleScenario;
import energy.lux.loader.temporary.LoaderRandom;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The getypeerde slider-CATALOGUS (docs/ui/ARCHITECTURE.md §2). It collects the {@link SliderDef}s for a
 * project, grouped into panels, and knows how to (a) serialize the catalog + current values for
 * {@code GET /catalog}, (b) apply a map of id->value, and (c) apply a named scenario's presets — WITHOUT

 * recomputing (the server batches one {@code f_runRapidSimulation} after applying).
 *
 * <p>STAGE 1 builds only the three main-interface {@code SLIDER_GC_CAPACITY} sliders (grootschalig zon /
 * wind / netbatterij). They bind to the synthetic slider grid-connections the loader already creates
 * ({@code "Main solarfarm/windfarm/battery slider"}, {@code p_isSliderGC=true}, capacity 0, initially paused).
 * Each slider directly controls its dedicated slider-GC's capacity — the {@code p_currentPVOnLand_ha} "fixed
 * background + adjustable" total-display refinement is a later stage (it only affects the slider's readout,
 * not the physics). The heating/mobility/percentage sliders are added in Stage 2.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class SliderCatalog {

    /** Loader slider-GC identities (Loader.initializeSpecificSliderGC / p_defaultMainSliderGCName_*). */
    public static final String MAIN_SOLAR_SLIDER   = "Main solarfarm slider";
    public static final String MAIN_WIND_SLIDER    = "Main windfarm slider";
    public static final String MAIN_BATTERY_SLIDER = "Main battery slider";

    /** Seed for the dedicated private-parking-EV slider RNG (distinct from the loader stream; not AnyLogic-equal). */
    private static final long SLIDER_RNG_SEED = 20240701L;

    /** Seed for the dedicated electric-cooking slider RNG (separate stream from the EV RNG; not AnyLogic-equal). */
    private static final long COOKING_RNG_SEED = 20240701L;

    /** Seed for the dedicated airco slider RNG (aggregate-faithful house selection + power draw; not AnyLogic-equal). */
    private static final long AIRCO_RNG_SEED = 20240701L;

    /**
     * The real tab → group layout, recovered from the tab-agents' presentation XML (Level.level.xml). Each catalog
     * slider carries its source group id ({@code gr_electricitySliders_*} / {@code gr_mobilitySliders_*}); this list
     * gives the display order + labels and which tab each group belongs to, so the frontend renders the SAME logical
     * grouping + tab coherence as AnyLogic instead of an ad-hoc flat list. Groups with no visible slider are skipped.
     */
    private record GroupDef(String id, String tab, String tabLabel, String groupLabel) {}

    private static final List<GroupDef> GROUP_ORDER = List.of(
            // Elektriciteit — volgorde = de ADD-ORDER van f_initializeElectricityPages
            // (tabElectricity/Code/Functions.java, ALCODESTART::1777985169528): households -> companies -> collective,
            // waarbij households/companies alleen worden toegevoegd als het project ze heeft (presence-gating doet dat
            // hier al) en collective ALTIJD als laatste pagina komt. Stond hier tot 25 jul omgekeerd (collective eerst),
            // wat afweek van zowel de remake als van de warmte- en mobiliteitstabs hieronder, die wel households-eerst
            // staan. PUUR VOLGORDE VAN WEERGAVE: GROUP_ORDER wordt alleen in toMap() gelezen (de JSON-volgorde van de
            // groepen per tab); applyValues/applyScenario lopen over de sliders-lijst in invoegvolgorde en raken deze
            // lijst niet aan, dus er verschuift geen enkele berekening.
            new GroupDef("el_households", "electricity", "Elektriciteit", "Huizen"),
            new GroupDef("el_companies",  "electricity", "Elektriciteit", "Bedrijven"),
            new GroupDef("el_collective", "electricity", "Elektriciteit", "Collectief"),
            // Warmte-tab (verschijnt gratis zodra een groep gevuld is; leeg -> gedropt door toMap presence-gating).
            new GroupDef("wm_households", "warmte",      "Warmte",        "Woningen"),
            new GroupDef("wm_companies",  "warmte",      "Warmte",        "Bedrijven"),
            // G3-U3b - Mobiliteit: de remake splitst beide mobiliteitspagina's in tweeen. Volgorde = de
            // ADD-ORDER van f_initializeMobilityPages (tabMobility/Code/Functions.java, ALCODESTART::1777644430745):
            //   households1 -> households2 -> companies1 -> companies2.
            // Groeplabels 1 en 2 zijn de VERBATIM sectieteksten uit Levels/Level.level.xml.
            // GERECONSTRUEERD: de twee bedrijfspagina's dragen in de bron ELK TWEE secties
            // ("Algemeen" + "Verhouding - Auto's" resp. "Verhouding - Vrachtwagens" + "Verhouding - Busjes"),
            // dus er bestaat geen enkelvoudig bronlabel; deze twee zijn in die stijl samengesteld.
            // AFWIJKING VAN DE BRON (Auke): de voertuigmix staat niet meer verdeeld zoals hierboven, maar over
            // DRIE bedrijfspagina's, omdat de bron-indeling de auto's bij de algemene knoppen zette en de
            // busjes bij de vrachtwagens. De indeling die de interface nu draait:
            //   companies1 = alleen de twee algemene bedieningen (slim laden + besparing transport)
            //   companies2 = "Bedrijven - voertuigmix": de 3 auto-schuiven, daaronder de 2 busjes-schuiven
            //   companies3 = "Bedrijven - voertuigmix": de 3 vrachtwagen-schuiven, alleen op die pagina
            // Die twee dragen met opzet DEZELFDE naam: toMap() telt hoeveel groepen op een tab dezelfde naam
            // hebben en hangt er "(i/n)" achter zodra het er meer dan een zijn. Vult een project maar een van
            // de twee, dan blijft de naam kaal.
            // De groep-ID's blijven de sleutel waarop elke schuif hieronder is aangehaakt; presence-gating per
            // voertuigklasse blijft gelden, dus een project zonder busjes houdt gewoon de auto's op pagina 1/2.
            new GroupDef("mob_households1", "mobility",   "Mobiliteit",    "Privé geparkeerde autos"),
            new GroupDef("mob_households2", "mobility",   "Mobiliteit",    "Publieke laadpalen"),
            new GroupDef("mob_companies1",  "mobility",   "Mobiliteit",    "Bedrijven - algemeen"),
            new GroupDef("mob_companies2",  "mobility",   "Mobiliteit",    "Bedrijven - voertuigmix"),
            new GroupDef("mob_companies3",  "mobility",   "Mobiliteit",    "Bedrijven - voertuigmix"));

    private final List<SliderDef> sliders;
    private final List<String> scenarios;
    private final String defaultScenario;
    /** True for Demo_Woonwijk: enables the scenario named-battery (B1/B2/B3) activation hook in {@link #applyScenario}. */
    private final ProjectSettings project;
    private final boolean residential;

    private SliderCatalog(List<SliderDef> sliders, List<String> scenarios, String defaultScenario, ProjectSettings project) {
        this.sliders = sliders;
        this.scenarios = scenarios;
        this.defaultScenario = defaultScenario;
        this.project = project;
        this.residential = project.residential();
    }

    /**
     * Build the catalog for a loaded model. {@code residential} selects the project's scenario list
     * (from the demos' f_getScenarioOptions overrides). Sliders whose bound slider-GC is absent are skipped
     * (should not happen: the loader creates all six slider GCs for both demos).
     *
     * <p>The MAIN interface's catalog — the whole model. See {@link #forScope} for the second population the
     * source has, the energy hub's.
     */
    public static SliderCatalog forProject(EnergyModel em, ProjectSettings project) {
        return forScope(em, project, SliderScope.wholeModel());
    }

    /**
     * Build the catalog for ONE POPULATION of grid connections — the port of {@code UI_Tabs} being handed a
     * different collection pointer (see {@link SliderScope} for the whole argument).
     *
     * <p>{@link #forProject} is this with {@link SliderScope#wholeModel()}; the energy-hub dashboard passes
     * {@link SliderScope#members} and gets the SAME sliders over its own members. Nothing here branches on
     * WHICH scope it was given: a household slider is added when the scope has houses, a company slider when
     * it has companies, and {@link #toMap} drops a group that received none. That is issue #155's
     * "only show the house sliders when there are houses in your ehub configuration", for free.
     */
    public static SliderCatalog forScope(EnergyModel em, ProjectSettings project, SliderScope scope) {
        boolean residential = project.residential();
        List<SliderDef> defs = new ArrayList<>();

        GCEnergyProduction solar = findProductionSlider(em, scope.solarSliderId());
        GCEnergyProduction wind = findProductionSlider(em, scope.windSliderId());
        GCGridBattery battery = findBatterySlider(em, scope.batterySliderId());

        // --- COLLECTIEF (remake tabElectricity, gr_electricitySliders_collective). De drie sliders tonen sinds de
        //     UI-remake het ABSOLUTE gebiedstotaal met de niet-verstelbare, al geïnstalleerde opwek/opslag als
        //     ONDERGRENS, en geven daarboven een vaste speelruimte (50 ha / 20 MW / 20 MWh). Verbatim uit
        //     tabElectricity/Code/Functions.java f_updateElectricitySliders_collective (r.642-720) plus de drie
        //     slider-ActionCodes uit Levels/Level.level.xml (r.2062 / r.2224 / r.2304):
        //         f_setPVOnLand(  sl.getValue() - p_initialPVOnLand_ha              - customPV_ha  , sliderPVFarmGCs)
        //         f_setWindTurbines(sl.getValue() - p_initialWindTurbines_MW        - customWind_MW, sliderWindFarmGCs)
        //         f_setGridBatteries((sl.getValue() - customBattery_MWh - p_initialTotalGridBatteryCapacity_MWh)*1000, ...)
        //     De oude AnyLogic-hack setRange(0,1000) is in de remake weg; de declaratieve XML min/max ook.
        //     UI-staart gestript en GEDECLAREERD: setValue(..., false)/setRange zijn shape-calls; hier komt het
        //     bereik uit SliderDef.RangeReader en de waarde uit de reader, zodat GET /catalog hetzelfde
        //     contract levert zonder shapes.
        //     DE CUSTOM-GC-TERMEN STAAN ER NIET, EN DAT IS GOED (issue #156, sinds het tekenen op de kaart is
        //     geport). De bron rekent de ondergrens uit als `p_initialPVOnLand_ha + totalCustomPVOnLand_kW/…`:
        //     f_getInitialPVOnLandAndWindturbineValues SLUIT de custom-GC's expliciet uit van de eerste term en
        //     f_updateElectricitySliders_collective telt ze als tweede term weer op. Dat kan hier niet
        //     uiteenlopen, want initialProductionCapacity_kW hieronder kent geen lijsten: het somt ELKE actieve
        //     productie-GC behalve de main-slider-GC, dus een zelfgetekend park zit er vanzelf in. Ondergrens,
        //     getoonde waarde en effect verschuiven daardoor alle drie met exact hetzelfde bedrag, precies zoals
        //     in de bron. Vastgelegd in CustomGcCollectiveSliderTest.
        //     CLAMP GEDECLAREERD: de effecten nemen max(0, absoluut - ondergrens). In AnyLogic kan de slider
        //     nooit onder zijn eigen min komen, dus de clamp is een gevolg van het bereik, geen nieuw gedrag —
        //     hij houdt de scenario-presets ("Huidige situatie" = verstelbaar deel op 0) exact zoals ze waren.
        if (solar != null) {
            defs.add(new SliderDef(
                    "large_scale_pv_ha", "Zon op land", "el_collective",
                    0, 1000, 0.1, 0, "ha", SliderKind.SLIDER_GC_CAPACITY, scope.solarSliderId(),
                    presetsHuidige(0),
                    m -> productionCapacity_kW(solar, OL_EnergyAssetType.PHOTOVOLTAIC) / m.avgc_data.p_avgSolarFieldPower_kWppha
                            + initialPVOnLand_ha(m, scope),
                    (m, v) -> SliderEffects.setPVOnLand(m, Math.max(0, v - initialPVOnLand_ha(m, scope)), List.of(solar)),
                    null, // options: geen ENUM
                    m -> { double min = initialPVOnLand_ha(m, scope); return new double[] {min, min + 50}; }));
        }
        if (wind != null) {
            defs.add(new SliderDef(
                    "large_scale_wind_mw", "Wind op land", "el_collective",
                    0, 1000, 0.1, 0, "MW", SliderKind.SLIDER_GC_CAPACITY, scope.windSliderId(),
                    presetsHuidige(0),
                    m -> productionCapacity_kW(wind, OL_EnergyAssetType.WINDMILL) / 1000.0 + initialWindTurbines_MW(m, scope),
                    (m, v) -> SliderEffects.setWindTurbines(m, Math.max(0, v - initialWindTurbines_MW(m, scope)), List.of(wind)),
                    null, // options: geen ENUM
                    m -> { double min = initialWindTurbines_MW(m, scope); return new double[] {min, min + 20}; }));
        }
        if (battery != null) {
            // RENAME + UNIT + SEMANTIEK (remake): sl_gridBatteries_kWh "Trafo batterij capaciteit" 0/1000/10 kWh,
            // die de GEMIDDELDE batterijgrootte toonde, is sl_gridBatteries_MWh "Buurtbatterij capaciteit" geworden
            // met het TOTAAL in MWh, step 0.1. Het effect rekent terug naar kWh (x1000) zoals de ActionCode.
            // Hoort bij J_SliderSettings_Residential.averageNeighbourhoodBatterySize_kWh -> _MWh (REMAKE_DELTA -
            // interface §8): die klasse bestaat niet in lux2, dus er is hier geen tweede /1000-plek te controleren.
            defs.add(new SliderDef(
                    "grid_batteries_mwh", "Buurtbatterij capaciteit", "el_collective",
                    0, 1000, 0.1, 0, "MWh", SliderKind.SLIDER_GC_CAPACITY, scope.batterySliderId(),
                    presetsHuidige(0),
                    m -> (battery.p_batteryAsset != null ? battery.p_batteryAsset.getStorageCapacity_kWh() / 1000.0 : 0.0)
                            + initialGridBatteryCapacity_MWh(m, scope),
                    (m, v) -> SliderEffects.setGridBatteries(m,
                            Math.max(0, v - initialGridBatteryCapacity_MWh(m, scope)) * 1000.0, List.of(battery)),
                    null, // options: geen ENUM
                    m -> { double min = initialGridBatteryCapacity_MWh(m, scope); return new double[] {min, min + 20}; }));
        }

        // --- Household asset-percentage sliders (ASSET_PERCENTAGE). Gated on houses IN THIS SCOPE: a hub
        //     without a single house serves none of them, which is issue #155's house-slider rule. ---
        if (!scope.allHouses(em).isEmpty()) {
            // Ordered PV list (f_initialPVSystemsOrder, houses part): houses-without-PV first, then houses-with-PV.
            // Mutated in place by the effects across POSTs. ONE list per MODEL, not per catalog — see
            // OrderedAssets for why (the source hangs these off zero_Interface, and a hub must pick from the
            // same order the main screen picks from). The effect intersects it with the scope's own houses.
            List<GCHouse> orderedPVHouses = orderedAssets(em).pvHouses;
            // Ordered heating list (f_initialHeatingSystemsOrder): houses-without-HP first, then houses-with-HP.
            // Read-only in setHeatingSystems (order-stable); shared per model like the PV order.
            List<GridConnection> orderedHeatingHouses = orderedAssets(em).heatingHouses;
            // Dedicated seeded RNG for the electric-cooking slider (aggregate-faithful, not AnyLogic-bit-equal).
            LoaderRandom cookingRng = new LoaderRandom.Seeded(COOKING_RNG_SEED);
            // Dedicated seeded RNG for the airco slider (aggregate-faithful house+power draws, not AnyLogic-bit-equal).
            LoaderRandom aircoRng = new LoaderRandom.Seeded(AIRCO_RNG_SEED);
            // Ordered PT list (f_initialPTSystemsOrder_households): houses-without-PT first, then houses-with-PT.
            // Mutated in place by the PT effect across POSTs; shared per model, like the PV order.
            List<GCHouse> orderedPTHouses = orderedAssets(em).ptHouses;

            // WOONWIJK scenario presets are GLOBAL household-slider percentages (LUX_Demo_Woonwijk.alp:1521-1535 init
            // + :1677-1723 per-scenario). NB (blueprint): the earlier Huidige-PV stub of 0 was WRONG for WW — Huidige
            // dakzon PV must be 20 (f_setSliderPresets_Demo_Woonwijk). These maps are keyed by the residential
            // scenario display names; non-WW projects have no houses so these sliders are never added for them.
            defs.add(new SliderDef(
                    "household_rooftop_pv_pct", "Huizen met PV", "el_households",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    presetsWW(20, 50, 50),
                    m -> housePvPct(scope.activeHouses(m)),
                    (m, v) -> SliderEffects.setPVSystemHouses(m, orderedPVHouses, scope.activeHouses(m), v)));

            defs.add(new SliderDef(
                    "household_batteries_pct", "Welke een batterij hebben", "el_households",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    presetsWW(0, 0, 100),
                    m -> houseBatteryPct(scope.activeHouses(m)),
                    (m, v) -> SliderEffects.setHouseholdBatteries(m, v, scope.activeHouses(m))));

            // Electric cooking (f_setElectricCooking). ASSET_PERCENTAGE; uses the dedicated cooking RNG (COUNT is
            // aggregate-faithful, WHICH houses flip is not AnyLogic-bit-equal — see SliderEffects.setElectricCooking).
            defs.add(new SliderDef(
                    "household_electric_cooking_pct", "Huizen met elektrisch koken", "el_households",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    presetsWW(30, 40, 40),
                    m -> houseCookingPct(scope.activeHouses(m)),
                    (m, v) -> SliderEffects.setElectricCooking(m, scope.activeHouses(m), v, cookingRng)));

            // --- Woning-warmtemix (Warmte-tab, groep wm_households). Elk % -> f_setHeatingSystems(type, pct),
            //     de VERBATIM-geporte fysica (SliderEffects.setHeatingSystems, nu HYBRID/GAS_CHP/DISTRICT via T2.1).
            //     De AnyLogic gang-linked Σ=100-herverdeling (f_setHeatingSliders, tabHeating:551) is PURE UI: het
            //     verschuift alleen de VERTOONDE posities van de andere sliders; de fysica is één setHeatingSystems-
            //     call voor het gewijzigde type. Onze data-gedreven readers herberekenen de vertoonde %'s na elke
            //     recompute, dus de mix blijft coherent zonder de UI-herverdeling te porten (fysica = faithful). ---

            // Electric heat pump (ELECTRIC_HEATPUMP target). Deterministic (order-stable, no RNG). WW-preset 20/60/60.
            defs.add(new SliderDef(
                    "household_heat_pump_pct", "Woningen met warmtepomp (elektrisch)", "wm_households",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    presetsWW(20, 60, 60),
                    m -> houseHeatingTypePct(scope.activeHouses(m), OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP),
                    (m, v) -> setHeatingClamped(m, scope.activeHouses(m), orderedHeatingHouses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, v),
                    null,
                    m -> heatingTypeRange(scope.activeHouses(m), OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP)));

            // Gas burner (GAS_BURNER target). Geen scenario-preset (de WW-scenario's sturen alleen de warmtepomp;
            // gas% volgt vanzelf uit de conversies). Deterministisch.
            defs.add(new SliderDef(
                    "household_gas_burner_pct", "Woningen met gasketel", "wm_households",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    new LinkedHashMap<>(),
                    m -> houseHeatingTypePct(scope.activeHouses(m), OL_GridConnectionHeatingType.GAS_BURNER),
                    (m, v) -> setHeatingClamped(m, scope.activeHouses(m), orderedHeatingHouses, OL_GridConnectionHeatingType.GAS_BURNER, v),
                    null,
                    m -> heatingTypeRange(scope.activeHouses(m), OL_GridConnectionHeatingType.GAS_BURNER)));

            // Hybrid heat pump (HYBRID_HEATPUMP target — warmtepomp + gasbrander). Geen scenario-preset. Deterministisch.
            defs.add(new SliderDef(
                    "household_hybrid_heatpump_pct", "Woningen met hybride warmtepomp", "wm_households",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    new LinkedHashMap<>(),
                    m -> houseHeatingTypePct(scope.activeHouses(m), OL_GridConnectionHeatingType.HYBRID_HEATPUMP),
                    (m, v) -> setHeatingClamped(m, scope.activeHouses(m), orderedHeatingHouses, OL_GridConnectionHeatingType.HYBRID_HEATPUMP, v),
                    null,
                    m -> heatingTypeRange(scope.activeHouses(m), OL_GridConnectionHeatingType.HYBRID_HEATPUMP)));

            // G5-E4 - Warmtenet (HT), DISTRICTHEAT. Zelfde vorm als de drie rijen hierboven: f_setHeatingSystems
            // kent DISTRICTHEAT (T2.1) en f_addHeatAsset bouwt er een warmte-afleverset voor, aangehaakt aan het
            // HEAT-knooppunt van het model (dat het aanmaakt als het nog niet bestaat). Geen scenario-preset:
            // geen enkel WW-scenario raakt het warmtenet.
            defs.add(new SliderDef(
                    "household_ht_district_heating", "Woningen op warmtenet (HT)", "wm_households",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    new LinkedHashMap<>(),
                    m -> houseHeatingTypePct(scope.activeHouses(m), OL_GridConnectionHeatingType.DISTRICTHEAT),
                    (m, v) -> setHeatingClamped(m, scope.activeHouses(m), orderedHeatingHouses, OL_GridConnectionHeatingType.DISTRICTHEAT, v),
                    null,
                    m -> heatingTypeRange(scope.activeHouses(m), OL_GridConnectionHeatingType.DISTRICTHEAT)));

            // G5-E4 - Warmtenet (LT), LT_DISTRICTHEAT: ZICHTBAAR, NIET BEDIENBAAR, met de waarheid van de bron.
            // f_setHeatingSystems telt LT_DISTRICTHEAT wel mee, maar f_addHeatAsset (tabHeating:1010-1096) heeft er
            // GEEN case voor - het origineel heeft er ook geen. Deze slider omhoog zetten zou dus per woning
            // f_removeAllHeatingAssets doen en er niets voor terugbouwen: warmtevraag zonder warmte-installatie.
            // Daarom staat de rij er wel (het percentage dat vandaag LT heeft is echt en wordt getoond), maar
            // bedienen kan niet. Dit is de bron zelf, geen ontbrekende port.
            defs.add(SliderDef.blocked(
                    "household_lt_district_heating", "Woningen op warmtenet (LT)", "wm_households",
                    0, 100, 1, "%", SliderKind.ASSET_PERCENTAGE,
                    m -> houseHeatingTypePct(scope.activeHouses(m), OL_GridConnectionHeatingType.LT_DISTRICTHEAT),
                    "De bron kan dit type niet bouwen: f_addHeatAsset heeft geen case voor LT_DISTRICTHEAT "
                            + "(wel voor HT-warmtenet). Deze slider verzetten zou de warmte-installatie van de "
                            + "woningen verwijderen zonder er een terug te zetten, dus hij toont alleen het "
                            + "huidige percentage."));

            // Isolatie (f_householdInsulation, tabHeating:434). Deterministisch (order-stabiel, GEEN RNG): pct van
            // NON-A-label-woningen krijgt extra schilisolatie (lossScalingFactor_fr 0.7). Noemer = niet-A-woningen.
            // Huidige-preset 0 (geen extra isolatie in de huidige situatie); 2030-presetwaarden nog niet uit
            // f_setSliderPresets_Demo_Woonwijk gelezen -> alleen Huidige gezet.
            defs.add(new SliderDef(
                    "household_insulation_pct", "Woningen met extra isolatie", "wm_households",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    presetsHuidige(0),
                    m -> houseInsulationPct(scope.activeHouses(m)),
                    (m, v) -> SliderEffects.setHouseholdInsulation(m, scope.activeHouses(m), v)));

            // Airco (f_setAircos, tabHeating:321). RNG: aggregaat-faithful (COUNT klopt), NIET AnyLogic-bit-identiek
            // (huiskeuze + vermogen uit de seeded aircoRng). Stap 5 (bron Level.level.xml). Geen scenario-preset
            // (geen WW-scenario raakt airco).
            defs.add(new SliderDef(
                    "household_airco_pct", "Woningen met airco", "wm_households",
                    0, 100, 5, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    new LinkedHashMap<>(),
                    m -> houseAircoPct(scope.activeHouses(m)),
                    (m, v) -> SliderEffects.setAircos(m, scope.activeHouses(m), v, aircoRng)));

            // Zonnecollector / photothermal PT (f_setPTSystemHouses, tabHeating:470). DETERMINISTISCH (bron-uniform
            // uitgecommentarieerd) -> order-stabiel, GEEN RNG. Voegt PT-productie + warmtebuffer toe, compenseert PV.
            // Geen scenario-preset (geen WW-scenario raakt PT).
            // PRESENCE-GATE (headless-robustness, GEMARKEERD): de warmtebuffer-capaciteit deelt door
            // p_avgPTPower_kWpm2; is die 0 (PT niet geparametriseerd voor deze demo, zoals Woonwijk) dan geeft
            // installedPTCapacity=panelSize*0=0 -> heatBufferStorageCapacity=0/0=NaN -> kapotte totalen. AnyLogic
            // toont de slider altijd (en zou daar ook NaN geven); wij tonen 'm alleen als PT écht bestaat.
            if (em.avgc_data.p_avgPTPower_kWpm2 > 0) {
                defs.add(new SliderDef(
                        "household_rooftop_pt_pct", "Woningen met zonnecollector (PT)", "wm_households",
                        0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                        new LinkedHashMap<>(),
                        m -> housePtPct(scope.activeHouses(m)),
                        (m, v) -> SliderEffects.setPTSystemHouses(m, orderedPTHouses, scope.activeHouses(m), v)));
            }

            // Curtailment PV houses (f_setCurtailment over active house GCs). CHECKBOX kind; value 0/1.
            defs.add(new SliderDef(
                    "household_curtailment", "Curtailment opwek", "el_households",
                    0, 1, 1, 0, "", SliderKind.CHECKBOX, null,
                    presetsHuidige(0),
                    m -> curtailmentActive(activeGridConnections(scope.allHouses(m))),
                    (m, v) -> SliderEffects.setCurtailment(m, v != 0, activeGridConnections(scope.allHouses(m)))));
        }

        // --- Demand sliders (PROFILE_SCALING). Gated on the relevant collection, per f_initializeElectricityPages. ---
        if (!scope.allHouses(em).isEmpty()) {
            // Household widget is "demand INCREASE" (positive = more demand): f_setDemandIncrease over all houses.
            defs.add(new SliderDef(
                    "household_demand_increase_pct", "Groei elektriciteitsverbruik", "el_households",
                    -50, 50, 1, 0, "%", SliderKind.PROFILE_SCALING, null,
                    presetsHuidige(0),
                    m -> -demandSavingsPct(scope.allHouses(m)),
                    (m, v) -> SliderEffects.setDemandIncrease(m, v, new ArrayList<GridConnection>(scope.allHouses(m)))));
        }
        if (!scope.allUtilities(em).isEmpty()) {
            // Bedrijfs-dakzon (f_setPVSystemCompanies). CAPACITEIT-gebaseerd: % van het totale dak-POTENTIEEL
            // gevuld met PV (niet count-gebaseerd zoals woningen). MRU-lijst orderedPVCompanies wordt in-place
            // gemuteerd over POSTs. GEEN preset: een harde Huidige=0 zou alle geladen bedrijfs-PV wissen, en de
            // BP-Future-PV-delta loopt per-bedrijf via CompanyScenario, niet via deze globale slider.
            List<GCUtility> orderedPVCompanies = orderedAssets(em).pvCompanies;
            defs.add(new SliderDef(
                    "company_rooftop_pv_pct", "Bedrijven met PV op dak", "el_companies",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    new LinkedHashMap<>(),
                    m -> companyPvPct(m, scope.activeUtilities(m)),
                    (m, v) -> SliderEffects.setPVSystemCompanies(m, orderedPVCompanies, scope.activeUtilities(m), v)));

            // Company widget is "demand REDUCTION" (positive = less demand): f_setDemandReduction over all companies.
            defs.add(new SliderDef(
                    "company_demand_reduction_pct", "Besparing elektriciteitsverbruik", "el_companies",
                    -50, 50, 1, 0, "%", SliderKind.PROFILE_SCALING, null,
                    presetsHuidige(0),
                    m -> demandSavingsPct(scope.allUtilities(m)),
                    (m, v) -> SliderEffects.setDemandReduction(m, v, new ArrayList<GridConnection>(scope.allUtilities(m)))));

            // Curtailment PV companies (f_setCurtailment over active utility GCs). CHECKBOX kind; value 0/1.
            defs.add(new SliderDef(
                    "company_curtailment", "Curtailment opwek", "el_companies",
                    0, 1, 1, 0, "", SliderKind.CHECKBOX, null,
                    presetsHuidige(0),
                    m -> curtailmentActive(activeGridConnections(scope.allUtilities(m))),
                    (m, v) -> SliderEffects.setCurtailment(m, v != 0, activeGridConnections(scope.allUtilities(m)))));

            // Bedrijfs-besparing WARMTE (tabHeating sl_companiesHeatDemandReduction / UI_company:635). Collection-wide
            // over alle bedrijven, zusterslider van company_demand_reduction_pct. Schaalt HEAT-verbruiksprofielen.
            defs.add(new SliderDef(
                    "company_heat_demand_reduction_pct", "Besparing warmte (bedrijven)", "wm_companies",
                    -50, 50, 1, 0, "%", SliderKind.PROFILE_SCALING, null,
                    presetsHuidige(0),
                    m -> heatSavingsPct(scope.allUtilities(m)),
                    (m, v) -> SliderEffects.setHeatDemandReduction(m, v, new ArrayList<GridConnection>(scope.allUtilities(m)))));

            // G5-E3 - de vier bedrijfs-warmtemix rijen. Zelfde fysica als de woningrijen: f_setHeatingSystems over
            // de ACTIEVE bedrijfsaansluitingen, met dezelfde order-stabiele lijst-conventie (geen RNG). De vier
            // types die f_addHeatAsset kan bouwen zijn er; HYDROGENBURNER en LT_DISTRICTHEAT niet (zie hieronder).
            List<GridConnection> orderedHeatingCompanies = orderedAssets(em).heatingCompanies;
            for (Object[] row : new Object[][] {
                    {"company_gas_burner_pct", "Bedrijven met gasketel", OL_GridConnectionHeatingType.GAS_BURNER},
                    {"company_hybrid_heatpump_pct", "Bedrijven met hybride warmtepomp", OL_GridConnectionHeatingType.HYBRID_HEATPUMP},
                    {"company_heat_pump_pct", "Bedrijven met warmtepomp (elektrisch)", OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP},
                    {"company_district_heating_pct", "Bedrijven op warmtenet (HT)", OL_GridConnectionHeatingType.DISTRICTHEAT}}) {
                final OL_GridConnectionHeatingType type = (OL_GridConnectionHeatingType) row[2];
                defs.add(new SliderDef(
                        (String) row[0], (String) row[1], "wm_companies",
                        0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                        new LinkedHashMap<>(),
                        m -> companyHeatingTypePct(scope.activeUtilities(m), type),
                        (m, v) -> setHeatingClamped(m, scope.activeUtilities(m), orderedHeatingCompanies, type, v),
                        null,
                        m -> heatingTypeRange(scope.activeUtilities(m), type)));
            }

            // G5-E3 - e-boiler: ZICHTBAAR, NIET BEDIENBAAR, met de waarheid van de bron. De ActionCode van deze
            // slider is in het origineel letterlijk traceln("Slider doet nog niets!!") - er zit geen effect achter,
            // ook niet in AnyLogic. Hem hier "werkend" maken zou nieuwe fysica verzinnen, niet porten.
            defs.add(SliderDef.blocked(
                    "company_eboiler_pct", "Bedrijven met e-boiler", "wm_companies",
                    0, 100, 1, "%", SliderKind.ASSET_PERCENTAGE,
                    m -> 0,
                    "In de bron doet deze slider zelf niets: zijn ActionCode is traceln(\"Slider doet nog "
                            + "niets!!\"). Hij wordt hier getoond zoals in het origineel, maar hem bedienbaar "
                            + "maken zou fysica verzinnen die nergens bestaat."));

            // G5-E3 - 'Custom' warmte: alleen-lezen. CUSTOM is in de bron een AFLEESBARE staat (een aansluiting die
            // een warmte-installatie heeft die niet in de vijf types past), geen type dat je kunt zetten:
            // f_addHeatAsset heeft er geen case voor. Het percentage is echt; de slider is dat niet.
            defs.add(SliderDef.blocked(
                    "company_custom_heating_pct", "Bedrijven met overige warmte (Custom)", "wm_companies",
                    0, 100, 1, "%", SliderKind.ASSET_PERCENTAGE,
                    m -> companyHeatingTypePct(scope.activeUtilities(m), OL_GridConnectionHeatingType.CUSTOM),
                    "\"Custom\" is in de bron een aflezing, geen instelling: het is de restcategorie voor een "
                            + "warmte-installatie die niet in de vijf types past. f_addHeatAsset kan hem niet "
                            + "bouwen, dus deze rij toont alleen hoeveel bedrijven er vandaag onder vallen."));

            // G5-E3 - cb_companiesSpreadChargingEVs (tabMobility Level.level.xml:1067-1075), VERBATIM: aan ->
            // MAX_POWER, uit -> SIMPLE, over ALLE bedrijfsaansluitingen in een keer. De per-aansluiting variant van
            // deze knop staat al live op het bedrijfsscherm (cb_smartChargingCompany); dit is de gebiedsbrede.
            // Reader verbatim uit tabMobility/Functions.java:1245-1251: aan zodra een bedrijf met EV's een andere
            // laadstrategie dan SIMPLE heeft.
            defs.add(new SliderDef(
                    "company_spread_charging", "Slim laden bedrijfs-EVs", "mob_companies1",
                    0, 1, 1, 0, "", SliderKind.CHECKBOX, null,
                    new LinkedHashMap<>(),
                    m -> companySmartChargingOn(scope.activeUtilities(m)) ? 1 : 0,
                    (m, v) -> SliderEffects.setChargingAttitude(m, new ArrayList<GridConnection>(scope.activeUtilities(m)),
                            v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE)));

            // Bedrijfs-besparing TRANSPORT (tabMobility / UI_company:1694). Collection-wide over alle bedrijven.
            // Schaalt de trip-tracker distanceScaling -> minder gereden km's. Enige pad dat transportvraag verlaagt.
            defs.add(new SliderDef(
                    "company_mobility_demand_reduction_pct", "Besparing transport", "mob_companies1",
                    -50, 50, 1, 0, "%", SliderKind.PROFILE_SCALING, null,
                    presetsHuidige(0),
                    m -> transportSavingsPct(scope.allUtilities(m)),
                    (m, v) -> SliderEffects.setMobilityDemandReduction(m, v, new ArrayList<GridConnection>(scope.allUtilities(m)))));

            // De gebiedsbrede VOERTUIGMIX van tabMobility. Acht schuiven, precies de acht die het origineel
            // heeft - auto's en vrachtwagens elk drie brandstoffen, busjes twee (de bron heeft geen
            // waterstof-busjesschuif). Ze stonden tot vandaag niet in deze lijst, waardoor mob_companies2
            // leeg bleef en door de presence-gating van toMap() helemaal uit /catalog viel; de frontend zette er
            // een "Nog niet gebouwd"-pagina neer omdat er niets te binden was.
            //
            // De VERDELING over de pagina's is die van GROUP_ORDER hierboven, niet die van de bron: auto's en
            // busjes samen op "voertuigmix (1/2)", vrachtwagens alleen op "voertuigmix (2/2)", en de algemene
            // pagina houdt alleen slim laden + besparing transport over. Dat raakt alleen WAAR een schuif staat;
            // welk getal hij zet verandert er niet van.
            //
            // GEEN NIEUWE FYSICA: het percentage wordt per aansluiting omgerekend naar een absoluut aantal en
            // door dezelfde bron-setter geduwd die het bedrijfsscherm al gebruikt (f_setElectric/Hydrogen/
            // PetroleumFuelVehicleSliders via VehicleScenario.applyCompanySlider), inclusief de [min, max] die
            // f_set*SliderPresets voor die aansluiting berekent. De reden dat deze acht tot nu toe dicht stonden
            // - de vervangings-while-loops van de bron konden blijven hangen - is met de VehicleLoopGuard van
            // G5-B4 afgedekt; datzelfde pad draait al live op het bedrijfsscherm.
            // Per klasse presence-gated: een project zonder vrachtwagens krijgt ook geen vrachtwagenschuiven.
            if (hasCompanyVehicles(scope.allUtilities(em), OL_VehicleType.CAR)) {
                defs.add(new SliderDef("company_cars_electric_pct", "Auto's - Elektrisch", "mob_companies2", 0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(), m -> companyVehicleMixPct(m, scope.activeUtilities(m), OL_VehicleType.CAR, OL_EnergyCarriers.ELECTRICITY), (m, v) -> SliderEffects.setCompanyVehicleMix(m, scope.activeUtilities(m), OL_VehicleType.CAR, OL_EnergyCarriers.ELECTRICITY, v)));
                defs.add(new SliderDef("company_cars_hydrogen_pct", "Auto's - Waterstof", "mob_companies2", 0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(), m -> companyVehicleMixPct(m, scope.activeUtilities(m), OL_VehicleType.CAR, OL_EnergyCarriers.HYDROGEN), (m, v) -> SliderEffects.setCompanyVehicleMix(m, scope.activeUtilities(m), OL_VehicleType.CAR, OL_EnergyCarriers.HYDROGEN, v)));
                defs.add(new SliderDef("company_cars_petroleum_pct", "Auto's - Fossiele brandstof", "mob_companies2", 0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(), m -> companyVehicleMixPct(m, scope.activeUtilities(m), OL_VehicleType.CAR, OL_EnergyCarriers.PETROLEUM_FUEL), (m, v) -> SliderEffects.setCompanyVehicleMix(m, scope.activeUtilities(m), OL_VehicleType.CAR, OL_EnergyCarriers.PETROLEUM_FUEL, v)));
            }
            if (hasCompanyVehicles(scope.allUtilities(em), OL_VehicleType.TRUCK)) {
                defs.add(new SliderDef("company_trucks_electric_pct", "Vrachtwagens - Elektrisch", "mob_companies3", 0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(), m -> companyVehicleMixPct(m, scope.activeUtilities(m), OL_VehicleType.TRUCK, OL_EnergyCarriers.ELECTRICITY), (m, v) -> SliderEffects.setCompanyVehicleMix(m, scope.activeUtilities(m), OL_VehicleType.TRUCK, OL_EnergyCarriers.ELECTRICITY, v)));
                defs.add(new SliderDef("company_trucks_hydrogen_pct", "Vrachtwagens - Waterstof", "mob_companies3", 0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(), m -> companyVehicleMixPct(m, scope.activeUtilities(m), OL_VehicleType.TRUCK, OL_EnergyCarriers.HYDROGEN), (m, v) -> SliderEffects.setCompanyVehicleMix(m, scope.activeUtilities(m), OL_VehicleType.TRUCK, OL_EnergyCarriers.HYDROGEN, v)));
                defs.add(new SliderDef("company_trucks_petroleum_pct", "Vrachtwagens - Fossiele brandstof", "mob_companies3", 0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(), m -> companyVehicleMixPct(m, scope.activeUtilities(m), OL_VehicleType.TRUCK, OL_EnergyCarriers.PETROLEUM_FUEL), (m, v) -> SliderEffects.setCompanyVehicleMix(m, scope.activeUtilities(m), OL_VehicleType.TRUCK, OL_EnergyCarriers.PETROLEUM_FUEL, v)));
            }
            if (hasCompanyVehicles(scope.allUtilities(em), OL_VehicleType.VAN)) {
                defs.add(new SliderDef("company_vans_electric_pct", "Busjes - Elektrisch", "mob_companies2", 0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(), m -> companyVehicleMixPct(m, scope.activeUtilities(m), OL_VehicleType.VAN, OL_EnergyCarriers.ELECTRICITY), (m, v) -> SliderEffects.setCompanyVehicleMix(m, scope.activeUtilities(m), OL_VehicleType.VAN, OL_EnergyCarriers.ELECTRICITY, v)));
                defs.add(new SliderDef("company_vans_petroleum_pct", "Busjes - Fossiele brandstof", "mob_companies2", 0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(), m -> companyVehicleMixPct(m, scope.activeUtilities(m), OL_VehicleType.VAN, OL_EnergyCarriers.PETROLEUM_FUEL), (m, v) -> SliderEffects.setCompanyVehicleMix(m, scope.activeUtilities(m), OL_VehicleType.VAN, OL_EnergyCarriers.PETROLEUM_FUEL, v)));
            }
        }

        // Curtailment large-scale PV + wind (f_setCurtailment over the production slider GCs). The collective
        // page — and thus this checkbox — is always shown (f_initializeElectricityPages). Reader mirrors the
        // "All slider production GCs" collection the source uses (f_getAllSliderGridConnections_production).
        List<GridConnection> productionSliderGCs = new ArrayList<>();
        if (solar != null) productionSliderGCs.add(solar);
        if (wind != null) productionSliderGCs.add(wind);
        if (!productionSliderGCs.isEmpty()) {
            defs.add(new SliderDef(
                    "grid_curtailment", "Curtailment opwek", "el_collective",
                    0, 1, 1, 0, "", SliderKind.CHECKBOX, null,
                    presetsHuidige(0),
                    m -> curtailmentActive(productionSliderGCs),
                    (m, v) -> SliderEffects.setCurtailment(m, v != 0, productionSliderGCs)));
        }

        // --- Household mobility: private-parked EV cars (f_setVehiclesPrivateParking). Gated on driveway houses
        //     that own cars. Note: this is the HOUSEHOLD effect (sl_householdPrivateEVs_pct), NOT f_setElectricCars
        //     (which is the companies effect). SINCE 2026-07-14 the ordering is the REAL
        //     zero_Interface.c_orderedVehiclesPrivateParking, built by loader.InterfaceStartup with the verbatim
        //     UI-startup shuffle — the earlier buildOrderedVehiclesPrivateParking stand-in is superseded. The EV
        //     sizing draws (randomTrue/uniform_discr in the effect) keep the dedicated seeded slider RNG:
        //     mechanism-faithful, not AnyLogic-bit-equal (declared LoaderRandom line). ---
        if (!scope.allHouses(em).isEmpty() && hasPrivateParkedCars(scope.allHouses(em))) {
            LoaderRandom sliderRng = new LoaderRandom.Seeded(SLIDER_RNG_SEED);

            defs.add(new SliderDef(
                    "household_private_ev_pct", "Aandeel Elektrisch", "mob_households1",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    // No "Huidige situatie" preset: the AnyLogic Current case does NOT touch this slider, so Huidige
                    // keeps the loader's randomized baseline EV share. The 2030 scenarios both set it to 30%.
                    presetsWWNoHuidige(30, 30),
                    m -> housePrivateEvPct(scope.allHouses(m)),
                    (m, v) -> SliderEffects.setVehiclesPrivateParking(m, m.c_orderedVehiclesPrivateParking, scope.activeHouses(m), v, sliderRng)));

            // Laadstrategie prive-oprit (ENUM, f_setChargingAttitude, tabMobility:1376). Dropdown over de vier
            // selecteerbare strategieën; 'Netbewust' -> BALANCE_LOCAL (privé). Geen scenario-preset (blijft baseline).
            defs.add(new SliderDef(
                    "household_private_charging_strategy", "Laad strategie", "mob_households1",
                    0, CHARGING_OPTIONS.size() - 1, 1, 0, "", SliderKind.ENUM, null,
                    new LinkedHashMap<>(),
                    m -> chargingStrategyIndexPrivate(scope.allHouses(m)),
                    (m, v) -> {
                        OL_ChargingAttitude a = attitudeForIndex((int) v, false);
                        if (a != null) SliderEffects.setChargingAttitude(m, new ArrayList<GridConnection>(scope.activeHouses(m)), a);
                    },
                    CHARGING_OPTIONS));

            // V2G-capability EV's + activatie privé-auto's (T1.4). Noemer V2G-EV% = aantal privé-EV's (niet hele vloot).
            defs.add(new SliderDef(
                    "household_evs_v2g_pct", "EVs die V2G ondersteunen", "mob_households1",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(),
                    m -> evV2GPct(scope.allHouses(m)),
                    (m, v) -> SliderEffects.setV2GEVCapabilities(m, scope.activeHouses(m), v)));
            defs.add(new SliderDef(
                    "household_v2g_private_active", "Activeer V2G", "mob_households1",
                    0, 1, 1, 0, "", SliderKind.CHECKBOX, null, new LinkedHashMap<>(),
                    m -> v2gPrivateActive(scope.allHouses(m)),
                    (m, v) -> SliderEffects.activateV2G(m, new ArrayList<GridConnection>(scope.activeHouses(m)), v != 0)));
        }

        // --- Household mobility: public chargers (f_setPublicChargingStations). WW scenarios set 0/100/100.
        //     FAITHFUL since 2026-07-14: loader.InterfaceStartup builds c_orderedPublicChargers +
        //     c_mappingOfVehiclesPerCharger at load (like Zero_Interface's UI startup), and
        //     SliderEffects.setPublicChargers is the verbatim MRU toggle + mapped-petrol-car remove/re-register.
        //     The 4 default EVs per charger already exist on ALL 20 chargers (also inactive), so activating a
        //     charger brings its load alive through the normal pause mechanism. ---
        if (!scope.allHouses(em).isEmpty() && !scope.chargers(em).isEmpty()) {
            List<GCPublicCharger> chargers = scope.chargers(em);
            defs.add(new SliderDef(
                    "household_public_chargers_pct", "Actieve laadpalen in gebied", "mob_households2",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
                    // No "Huidige situatie" preset: the AnyLogic Current case never touches the chargers slider, so
                    // Huidige keeps loader baseline (8/20 = 40% initially_active). The 2030 scenarios set 100%.
                    presetsWWNoHuidige(100, 100),
                    m -> publicChargerActivePct(chargers),
                    (m, v) -> SliderEffects.setPublicChargers(m, chargers, v)));

            // Laadstrategie openbare laadpunten (ENUM, f_setChargingAttitude over ALLE laadpunten). Zelfde opties,
            // maar 'Netbewust' -> BALANCE_GRID (publiek, i.t.t. privé BALANCE_LOCAL). Geen scenario-preset.
            defs.add(new SliderDef(
                    "household_public_charging_strategy", "Laad strategie", "mob_households2",
                    0, CHARGING_OPTIONS.size() - 1, 1, 0, "", SliderKind.ENUM, null,
                    new LinkedHashMap<>(),
                    m -> chargingStrategyIndexPublic(m, chargers),
                    (m, v) -> {
                        OL_ChargingAttitude a = attitudeForIndex((int) v, true);
                        if (a != null) SliderEffects.setChargingAttitude(m, new ArrayList<GridConnection>(chargers), a);
                    },
                    CHARGING_OPTIONS));

            // V2G/V1G-capability + activatie laadpalen (T1.4). %-effecten over de ACTIEVE laadpalen; de activeer-
            // checkbox over ALLE laadpalen (bron: f_getAll... i.p.v. f_getActive...). Geen scenario-preset.
            defs.add(new SliderDef(
                    "household_chargers_v1g_pct", "Laadpalen met V1G", "mob_households2",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(),
                    m -> chargerV1GPct(chargers),
                    (m, v) -> SliderEffects.setV1GChargerCapabilities(m, activeChargers(chargers), v)));
            defs.add(new SliderDef(
                    "household_chargers_v2g_pct", "Laadpalen met V2G", "mob_households2",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(),
                    m -> chargerV2GPct(chargers),
                    (m, v) -> SliderEffects.setV2GChargerCapabilities(m, activeChargers(chargers), v)));
            defs.add(new SliderDef(
                    "household_v2g_chargers_active", "Activeer V2G", "mob_households2",
                    0, 1, 1, 0, "", SliderKind.CHECKBOX, null, new LinkedHashMap<>(),
                    m -> v2gPublicActive(chargers),
                    (m, v) -> SliderEffects.activateV2G(m, new ArrayList<GridConnection>(chargers), v != 0)));
        }

        List<String> scenarios = residential
                ? List.of("Huidige situatie", "2030: Netcongestie", "2030: Oplossing", "Custom")
                : List.of("Huidige situatie", "Toekomstplannen", "Buurtbatterij", "Waterstof", "Custom");
        return new SliderCatalog(defs, scenarios, "Huidige situatie", project);
    }

    /**
     * The {@code GET /catalog} document: scenario list + the real tab→group→slider layout (recovered from the
     * presentation XML; see {@link #GROUP_ORDER}). Emits {@code tabs: [{id,label, groups:[{id,label, sliders:[...]}]}]}.
     */
    public Map<String, Object> toMap(EnergyModel em, String currentScenario) {
        LinkedHashMap<String, Object> root = new LinkedHashMap<>();
        root.put("scenario", currentScenario != null ? currentScenario : defaultScenario);
        root.put("scenarios", scenarios);

        // G3-U4: the project settings block + all J_InfoText help texts, served as DATA. Additive: two new
        // top-level keys, nothing existing moves. Both move to the middle layer when Erik's design lands
        // (Track K, standing G3 constraint).
        root.put("settings", settingsMap(em));
        root.put("infoTexts", InfoTexts.all());

        // Bucket the catalog's sliders by their real group id (preserving first-seen order within a group).
        LinkedHashMap<String, List<Object>> byGroup = new LinkedHashMap<>();
        for (SliderDef d : sliders) {
            Map<String, Object> sliderMap = d.toMap(em);
            // G3-U4: the info-icon wiring of the remake tab XMLs — the KEY only, so the text is not duplicated
            // per slider (the frontend looks it up in root.infoTexts).
            String infoKey = InfoTexts.infoKey(d.id(), residential);
            if (infoKey != null) sliderMap.put("infoKey", infoKey);
            byGroup.computeIfAbsent(d.group(), k -> new ArrayList<>()).add(sliderMap);
        }

        // Twee groepen op DEZELFDE tab met DEZELFDE naam zijn twee pagina's van een ding, en krijgen "(i/n)"
        // achter hun naam; is er maar een van, dan blijft de naam kaal. Alleen de groepen die daadwerkelijk
        // sliders kregen tellen mee, dus de teller volgt de presence-gating vanzelf. Geen ID staat hier
        // hardgecodeerd: het geldt voor elk paar dat ooit dezelfde naam deelt.
        Map<String, Map<String, Integer>> sameNameTotal = new LinkedHashMap<>();
        for (GroupDef g : GROUP_ORDER) {
            List<Object> gs = byGroup.get(g.id());
            if (gs != null && !gs.isEmpty()) sameNameTotal.computeIfAbsent(g.tab(), k -> new LinkedHashMap<>()).merge(g.groupLabel(), 1, Integer::sum);
        }
        Map<String, Map<String, Integer>> sameNameSeen = new LinkedHashMap<>();

        // Walk GROUP_ORDER, nesting each non-empty group under its tab (tabs appear in first-seen order).
        LinkedHashMap<String, LinkedHashMap<String, Object>> tabsById = new LinkedHashMap<>();
        for (GroupDef g : GROUP_ORDER) {
            List<Object> groupSliders = byGroup.get(g.id());
            if (groupSliders == null || groupSliders.isEmpty()) continue;
            LinkedHashMap<String, Object> tab = tabsById.computeIfAbsent(g.tab(), k -> {
                LinkedHashMap<String, Object> t = new LinkedHashMap<>();
                t.put("id", g.tab());
                t.put("label", g.tabLabel());
                t.put("groups", new ArrayList<Object>());
                return t;
            });
            int sameName = sameNameTotal.get(g.tab()).get(g.groupLabel());
            String groupLabel = g.groupLabel();
            if (sameName > 1) groupLabel = groupLabel + " (" + sameNameSeen.computeIfAbsent(g.tab(), k -> new LinkedHashMap<>()).merge(g.groupLabel(), 1, Integer::sum) + "/" + sameName + ")";
            LinkedHashMap<String, Object> group = new LinkedHashMap<>();
            group.put("id", g.id());
            group.put("label", groupLabel);
            group.put("sliders", groupSliders);
            @SuppressWarnings("unchecked")
            List<Object> groups = (List<Object>) tab.get("groups");
            groups.add(group);
        }
        root.put("tabs", new ArrayList<>(tabsById.values()));
        return root;
    }

    public Map<String, Double> currentValues(EnergyModel em) {
        // Alleen de STANDEN, zonder de rest van het catalogusdocument: de interface leest ze terug na elke
        // bewerking, en dan is de metadata (labels, bereiken, groepen) al bekend en zou opnieuw serialiseren
        // alleen maar bytes kosten. Zelfde val-terug op defaultValue als toMap voor een reader die geen eindig
        // getal oplevert, zodat beide paden hetzelfde getal noemen.
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (SliderDef d : sliders) {
            double v = d.reader().read(em);
            out.put(d.id(), Double.isFinite(v) ? v : d.defaultValue());
        }
        return out;
    }

    public Map<String, double[]> currentRanges(EnergyModel em) {
        // Alleen de schuiven waarvan het BEREIK uit de modelstaat komt. Dat bereik beweegt mee: zet je meer
        // bedrijven op warmtepomp, dan is er minder over om nog om te zetten en zakt de bovengrens van de
        // andere warmte-rijen. De interface leest ze terug na elke bewerking, zodat een knop nooit voorbij
        // kan waar de bron nog kan komen.
        LinkedHashMap<String, double[]> out = new LinkedHashMap<>();
        for (SliderDef d : sliders) if (d.range() != null) out.put(d.id(), d.range().read(em));
        return out;
    }

    /** Apply a map of {@code sliderId -> value}. Unknown ids are ignored. Does NOT recompute (server batches). */
    public void applyValues(EnergyModel em, Map<String, Double> values) {
        for (SliderDef d : sliders) {
            Double v = values.get(d.id());
            if (v != null) {
                d.effect().apply(em, v);
                em.f_updateActiveAssetsMetaData(); // faithful: f_resetSettings refreshes activeAssetFlows after every effect
            }
        }
    }

    /**
     * Apply the presets of a named scenario: every slider with a preset for {@code scenario} is set to it, in
     * catalog insertion order (which reproduces the AnyLogic f_setScenario order: dakzon PV &rarr; thuisbatterij
     * &rarr; e-koken &rarr; warmtepomp &rarr; prive-EV &rarr; openbare laders). For Woonwijk the scenario-specific
     * named-battery (buurtbatterij B1/B2/B3) activation is then applied — this is the {@code f_setScenario_*}
     * asset-activation hook, not a slider (LUX_Demo_Woonwijk.alp:1677-1723). Sliders without a preset for this
     * scenario keep their current value (e.g. Woonwijk Huidige leaves the private-EV slider at loader baseline).
     */
    public void applyScenario(EnergyModel em, String scenario) {
        for (SliderDef d : sliders) {
            Double preset = d.presets().get(scenario);
            if (preset != null) {
                d.effect().apply(em, preset);
                em.f_updateActiveAssetsMetaData(); // faithful: refresh activeAssetFlows after every effect
            }
        }
        applyScenarioAssetActivation(em, scenario);
    }

    /**
     * f_setScenario_*_Demo_Woonwijk named-asset activation (LUX_Demo_Woonwijk.alp:1680-1719): the buurtbatterijen
     * B1/B2/B3 are PAUSED for "Huidige situatie" and "2030: Netcongestie" and ACTIVE for "2030: Oplossing" — the
     * sole physics difference between Netcongestie and Oplossing besides the thuisbatterij slider. Verbatim: each
     * battery is toggled via {@link GridConnection#f_setActive} exactly as the .alp does. Residential-only; the
     * "Custom" scenario (and any non-WW project) leaves asset activation untouched.
     */
    private void applyScenarioAssetActivation(EnergyModel em, String scenario) {
        if (!residential) return;
        boolean active;
        switch (scenario) {
            case "Huidige situatie":
            case "2030: Netcongestie":
                active = false;
                break;
            case "2030: Oplossing":
                active = true;
                break;
            default:
                return; // Custom / unknown: no change
        }
        setNamedBatteryActive(em, "B1", active);
        setNamedBatteryActive(em, "B2", active);
        setNamedBatteryActive(em, "B3", active);
    }

    /** Toggle a named grid battery (by p_gridConnectionID) active/paused via the ported f_setActive. */
    private static void setNamedBatteryActive(EnergyModel em, String id, boolean active) {
        for (GCGridBattery bat : em.GridBatteries) {
            if (id.equals(bat.p_gridConnectionID)) {
                bat.f_setActive(active, em.p_timeParameters, em.p_timeVariables);
                return;
            }
        }
        // (Not found: the .alp would NPE here; WW always has B1/B2/B3, so this guard is a headless-safety no-op.)
    }

    public List<String> scenarios() {
        return scenarios;
    }

    // ------------------------------------------------------------------ helpers

    private static LinkedHashMap<String, Double> presetsHuidige(double v) {
        LinkedHashMap<String, Double> p = new LinkedHashMap<>();
        p.put("Huidige situatie", v);
        return p;
    }

    /** Woonwijk household-slider presets keyed by the three preset scenario display names (Custom sets nothing). */
    private static LinkedHashMap<String, Double> presetsWW(double huidige, double netcongestie, double oplossing) {
        LinkedHashMap<String, Double> p = new LinkedHashMap<>();
        p.put("Huidige situatie", huidige);
        p.put("2030: Netcongestie", netcongestie);
        p.put("2030: Oplossing", oplossing);
        return p;
    }

    /** As {@link #presetsWW} but with NO "Huidige situatie" preset (that scenario leaves the slider at baseline). */
    private static LinkedHashMap<String, Double> presetsWWNoHuidige(double netcongestie, double oplossing) {
        LinkedHashMap<String, Double> p = new LinkedHashMap<>();
        p.put("2030: Netcongestie", netcongestie);
        p.put("2030: Oplossing", oplossing);
        return p;
    }

    /**
     * THE FIVE ORDERED ASSET LISTS, ONE SET PER MODEL — {@code f_initialPVSystemsOrder},
     * {@code f_initialPTSystemsOrder_households} and {@code f_initialHeatingSystemsOrder}.
     *
     * <p><b>Why they are shared and not per-catalog.</b> In the source these lists hang off
     * {@code zero_Interface} (Zero_Interface:478/526/2895) — the SHELL, not {@code UI_Tabs}. There is exactly one
     * of each per model, and every tab instance, main screen or energy-hub dashboard, picks its next connection
     * out of the same MRU order. Since {@link #forScope} can now build a second catalog for a hub, giving each
     * catalog its own copy would have been a silent divergence: two orders over overlapping houses, each one
     * stale the moment the other moved a house to the front. So the lists live here, keyed by the model.
     *
     * <p>Sharing is SAFE across scopes because every effect filters the ordered list by the connection list it
     * is given ({@code SliderEffects.setPVSystemHouses} / {@code setPTSystemHouses} / {@code setPVSystemCompanies}
     * intersect it with {@code gcList}; {@code setHeatingSystems} only uses it as a priority order over buckets
     * it built from {@code gcList}). A hub therefore reads the model's order and touches only its own members.
     *
     * <p>Keyed weakly on the {@link EnergyModel} instance, so a scenario reload that swaps the model
     * ({@code CatalogServer.handleValues} step 1) drops the old lists with the old model instead of carrying an
     * order over connections that no longer exist.
     */
    private static final class OrderedAssets {
        final List<GCHouse> pvHouses;
        final List<GCHouse> ptHouses;
        final List<GridConnection> heatingHouses;
        final List<GCUtility> pvCompanies;
        final List<GridConnection> heatingCompanies;

        OrderedAssets(EnergyModel em) {
            List<GCHouse> houses = new ArrayList<>(em.Houses);
            List<GCUtility> companies = new ArrayList<>(em.UtilityConnections);
            this.pvHouses = buildOrderedPVHouses(houses);
            this.ptHouses = buildOrderedPTHouses(houses);
            this.heatingHouses = buildOrderedHeatingHouses(houses);
            this.pvCompanies = buildOrderedPVCompanies(companies);
            this.heatingCompanies = buildOrderedHeatingCompanies(companies);
        }
    }

    private static final Map<EnergyModel, OrderedAssets> ORDERED_ASSETS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static OrderedAssets orderedAssets(EnergyModel em) {
        return ORDERED_ASSETS.computeIfAbsent(em, OrderedAssets::new);
    }

    /** f_initialPVSystemsOrder (Zero_Interface:478), houses part: houses-without-PV first, then houses-with-PV. */
    private static List<GCHouse> buildOrderedPVHouses(List<GCHouse> population) {
        List<GCHouse> houses = new ArrayList<>(population);
        List<GCHouse> housesWithoutPV = houses.stream()
                .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW))
                .collect(Collectors.toList());
        List<GCHouse> housesWithPV = new ArrayList<>(houses);
        housesWithPV.removeAll(housesWithoutPV);
        List<GCHouse> ordered = new ArrayList<>(housesWithoutPV);
        ordered.addAll(housesWithPV);
        return ordered;
    }

    /** f_initialPTSystemsOrder_households (Zero_Interface:2895): houses-without-PT first, then houses-with-PT. */
    private static List<GCHouse> buildOrderedPTHouses(List<GCHouse> population) {
        List<GCHouse> houses = new ArrayList<>(population);
        List<GCHouse> housesWithoutPT = houses.stream()
                .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW))
                .collect(Collectors.toList());
        List<GCHouse> housesWithPT = new ArrayList<>(houses);
        housesWithPT.removeAll(housesWithoutPT);
        List<GCHouse> ordered = new ArrayList<>(housesWithoutPT);
        ordered.addAll(housesWithPT);
        return ordered;
    }

    /** Current airco percentage of houses (f_updateHeatingSliders_households:744-747): 100 * nbWithAirco / nbHouses. */
    private static double houseAircoPct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long withAirco = houses.stream().filter(x -> x.p_airco != null).count();
        return 100.0 * withAirco / nb;
    }

    /** Current photothermal (PT) percentage of houses (f_updateHeatingSliders_households:758-760): 100 * nbWithPT / nbHouses. */
    private static double housePtPct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long withPT = houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW)).count();
        return 100.0 * withPT / nb;
    }

    /** f_initialHeatingSystemsOrder (Zero_Interface:526): houses-without-heatpump first, then houses-with-heatpump. */
    private static List<GridConnection> buildOrderedHeatingHouses(List<GCHouse> population) {
        List<GCHouse> houses = new ArrayList<>(population);
        List<GCHouse> housesWithoutHP = houses.stream()
                .filter(gc -> gc.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP)
                .collect(Collectors.toList());
        List<GridConnection> ordered = new ArrayList<>(housesWithoutHP);
        List<GCHouse> housesWithHP = new ArrayList<>(houses);
        housesWithHP.removeAll(housesWithoutHP);
        ordered.addAll(housesWithHP);
        return ordered;
    }

    // (`activeHouses` / `activeUtilities` stonden hier als "headless stand-in voor
    //  uI_Tabs.f_getActiveSliderGridConnections_houses/_utilities — hoofdscherm = alles wat actief is". Dat was
    //  precies de aanname die de e-hub-schuiven in de weg zat: de bron HEEFT die pointer, hij wijst alleen niet
    //  altijd naar het hele model. Ze staan nu als SliderScope.activeHouses/activeUtilities in SliderScope.java,
    //  met twee implementaties — het hele model, en de leden van één hub.)

    /**
     * G5-E3 - the company twin of {@link #buildOrderedHeatingHouses}: companies WITHOUT an electric heat pump
     * first, then the ones with. Same order-stability rule, same no-RNG guarantee.
     */
    private static List<GridConnection> buildOrderedHeatingCompanies(List<GCUtility> population) {
        List<GridConnection> ordered = new ArrayList<>();
        List<GCUtility> withHP = new ArrayList<>();
        for (GCUtility gc : population) {
            if (gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) withHP.add(gc);
            else ordered.add(gc);
        }
        ordered.addAll(withHP);
        return ordered;
    }

    /** G5-E3 - {@link #houseHeatingTypePct} for companies: same denominator (active GCs with a heating system). */
    private static double companyHeatingTypePct(List<GCUtility> companies, OL_GridConnectionHeatingType type) {
        int totalHeating = 0, ofType = 0;
        for (GCUtility c : companies) {
            if (c.v_isActive && c.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalHeating++;
                if (c.f_getCurrentHeatingType() == type) ofType++;
            }
        }
        return totalHeating == 0 ? 0 : 100.0 * ofType / totalHeating;
    }

    /**
     * G5-E3 - the reader of {@code cb_companiesSpreadChargingEVs}, VERBATIM from tabMobility/Functions.java
     * :1245-1251: on as soon as ONE company that owns EVs charges with anything other than SIMPLE.
     */
    private static boolean companySmartChargingOn(List<GCUtility> companies) {
        for (GCUtility gc : companies) {
            if (!gc.c_electricVehicles.isEmpty() && gc.f_getCurrentChargingType() != OL_ChargingAttitude.SIMPLE) {
                return true;
            }
        }
        return false;
    }

    /** Active utility GCs (headless stand-in for uI_Tabs.f_getActiveSliderGridConnections_utilities). */
    static double[] heatingTypeRange(List<? extends GridConnection> gcList, OL_GridConnectionHeatingType type) {
        // Het BEREIK dat f_setHeatingSystems voor dit type kan halen, uit dezelfde tellingen die de bron zelf
        // maakt (SliderEffects.setHeatingSystems r.492-505). Twee dingen zitten wel in de NOEMER maar kunnen
        // nooit omgezet worden, en die maken 0..100 tot een leugen:
        //   - SPOOK-installaties (f_getHeatingTypeIsGhost) tellen mee als warmte-installatie maar staan in geen
        //     enkele pool, dus ze kunnen niet naar een ander type en niet weg van hun eigen type;
        //   - CUSTOM wordt geteld maar krijgt in de bron helemaal geen pool - f_addHeatAsset kan het niet bouwen.
        // Vraag je meer dan bereikbaar is, dan gooit de bron "No more GC left to change into raised slider type!"
        // en bij verlagen onder het spook-aantal loopt hij op een null. Dit bereik is precies de rand daarvoor.
        int total = 0, ownAll = 0, ownGhost = 0, othersConvertible = 0;
        for (GridConnection gc : gcList) {
            if (!gc.v_isActive || gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.NONE) continue;
            total++;
            OL_GridConnectionHeatingType heating = gc.f_getCurrentHeatingType();
            boolean ghost = gc.f_getHeatingTypeIsGhost();
            if (heating == type) { ownAll++; if (ghost) ownGhost++; }
            else if (!ghost && heating != OL_GridConnectionHeatingType.CUSTOM) othersConvertible++;
        }
        if (total == 0) return new double[] {0, 0};
        return new double[] {reachablePct(ownGhost, total, true), reachablePct(ownAll + othersConvertible, total, false)};
    }

    private static double reachablePct(int count, int total, boolean floorSide) {
        // De bron rekent het doel om met roundToInt(total * pct / 100), dus het grootste TOONBARE percentage is
        // het grootste hele getal waarvan dat doel nog binnen `count` valt (en omgekeerd voor de ondergrens).
        for (int pct = 0; pct <= 100; pct++) {
            int goal = (int) Math.floor(total * (floorSide ? pct : 100 - pct) / 100.0 + 0.5);
            if (floorSide ? goal >= count : goal <= count) return floorSide ? pct : 100 - pct;
        }
        return floorSide ? 0 : 100;
    }

    private static void setHeatingClamped(EnergyModel em, List<? extends GridConnection> gcList, List<GridConnection> ordered, OL_GridConnectionHeatingType type, double pct) {
        // De interface kent het bereik hierboven en laat de knop er niet voorbij, maar een verzoek kan ook uit
        // een oud tabblad of met de hand komen. Klemmen in DEZE laag houdt SliderEffects verbatim en zorgt dat
        // een onbereikbaar percentage het dichtstbijzijnde bereikbare doet in plaats van de server op te blazen.
        double[] range = heatingTypeRange(gcList, type);
        SliderEffects.setHeatingSystems(em, new ArrayList<GridConnection>(gcList), ordered, type, Math.min(range[1], Math.max(range[0], pct)));
    }

    private static double companyVehicleMixPct(EnergyModel em, List<GCUtility> companies, OL_VehicleType type, OL_EnergyCarriers fuel) {
        // Teller en noemer komen allebei uit companySliders, dus de aflezing gebruikt exact hetzelfde getal per
        // aansluiting als de schuif zelf zet - inclusief de kwartierwaarde-EV's die f_setSelectedGCSliders bij de
        // asset-telling optelt en die dus nergens als voertuig-asset bestaan.
        int inFuel = 0, inClass = 0;
        for (GCUtility gc : companies) {
            for (VehicleScenario.VehicleSlider r : VehicleScenario.companySliders(em, gc)) {
                if (r.type() != type) continue;
                inClass += r.value();
                if (r.fuel() == fuel) inFuel += r.value();
            }
        }
        return inClass > 0 ? 100.0 * inFuel / inClass : 0;
    }

    private static boolean hasCompanyVehicles(List<GCUtility> population, OL_VehicleType type) {
        for (GCUtility gc : population) for (I_Vehicle v : gc.c_vehicleAssets) if (v.getVehicleType() == type) return true;
        return false;
    }

    /**
     * Current company rooftop-PV percentage (f_updateElectricitySliders_companies, tabElectricity:516-519):
     * {@code 100 * installedPV_kWp / PVPotential_kWp} over active utility GCs (via the shared
     * {@link SliderEffects#getPVSystemPercentage}). Capacity/potential-based, matching the slider setter.
     */
    private static double companyPvPct(EnergyModel em, List<GCUtility> companies) {
        Pair<Double, Double> pair = SliderEffects.getPVSystemPercentage(em, new ArrayList<GridConnection>(companies));
        return pair.getSecond() > 0 ? 100.0 * pair.getFirst() / pair.getSecond() : 0;
    }

    /**
     * f_initialPVSystemsOrder companies part (Zero_Interface:489-499): companies-without-PV first, then
     * generic-with-PV, then detailed-with-PV ({@code p_owner.p_detailedCompany}). Three-tier order (more granular
     * than the two-tier house order). Mutated in place by the effect across POSTs.
     */
    private static List<GCUtility> buildOrderedPVCompanies(List<GCUtility> population) {
        List<GCUtility> companies = new ArrayList<>(population);
        List<GCUtility> without = companies.stream()
                .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW))
                .collect(Collectors.toList());
        List<GCUtility> withPV = companies.stream()
                .filter(gc -> gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW))
                .collect(Collectors.toList());
        List<GCUtility> detailed = withPV.stream()
                .filter(gc -> gc.p_owner != null && gc.p_owner.p_detailedCompany)
                .collect(Collectors.toList());
        List<GCUtility> generic = new ArrayList<>(withPV);
        generic.removeAll(detailed);
        List<GCUtility> ordered = new ArrayList<>(without);
        ordered.addAll(generic);
        ordered.addAll(detailed);
        return ordered;
    }

    /** True if any driveway ({@code p_eigenOprit}) house owns a vehicle — gates the private-parking EV slider. */
    private static boolean hasPrivateParkedCars(List<GCHouse> population) {
        for (GCHouse h : population) {
            if (h.p_eigenOprit && !h.c_vehicleAssets.isEmpty()) return true;
        }
        return false;
    }

    /**
     * Current private-parked-EV percentage (f_updateMobilitySliders_households, tabMobility:1389):
     * {@code 100 * nbEV / privateParkedCars.size()} over the {@code c_vehicleAssets} of ACTIVE driveway houses
     * ({@code p_eigenOprit}). EVs counted as {@code J_EAEV} instances; denominator is the whole private fleet.
     */
    private static double housePrivateEvPct(List<GCHouse> population) {
        List<I_Vehicle> privateParkedCars = new ArrayList<>();
        for (GCHouse h : population) {
            if (h.v_isActive && h.p_eigenOprit) privateParkedCars.addAll(h.c_vehicleAssets);
        }
        if (privateParkedCars.isEmpty()) return 0;
        long nbPrivateEVs = privateParkedCars.stream().filter(x -> x instanceof J_EAEV).count();
        return 100.0 * nbPrivateEVs / privateParkedCars.size();
    }

    /**
     * f_initializePrivateAndPublicParkingCarsOrder (Zero_Interface:2798), private-parking part: the headless
     * {@code c_orderedVehiclesPrivateParking} = every vehicle of a driveway ({@code p_eigenOprit}) house, then
     * shuffled with {@link #shuffleListWithFixedSeed}. Mutated in place by the effect across POSTs (persists for
     * the catalog's session). (The public-charger assignment branch is out of scope — that is the public-charging
     * slider, not this one.)
     */
    private static List<I_Vehicle> buildOrderedVehiclesPrivateParking(EnergyModel em, LoaderRandom rng) {
        List<I_Vehicle> ordered = new ArrayList<>();
        for (GCHouse house : em.Houses) {
            if (house.p_eigenOprit) {
                ordered.addAll(house.c_vehicleAssets);
            }
        }
        shuffleListWithFixedSeed(ordered, rng);
        return ordered;
    }

    /**
     * f_shuffleListWithFixedSeed (Zero_Interface:3759) — verbatim: a running-selection shuffle driven by
     * {@code randomTrue(1/(remaining slots))}. Here it draws from the dedicated seeded slider {@code rng} so the
     * order is deterministic per session (the source's "fixed seed" intent), though not AnyLogic-bit-equal.
     */
    private static void shuffleListWithFixedSeed(List<?> list, LoaderRandom rng) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = 0;
            for (int k = 0; k <= i; k++) {
                if (rng.randomTrue(1.0 / (i - k + 1))) {
                    j = k;
                    break;
                }
            }
            Collections.swap(list, i, j);
        }
    }

    /** De vier selecteerbare laadstrategie-labels (combobox-volgorde, MINUS de display-only 'Gevarieerd'). */
    private static final List<String> CHARGING_OPTIONS = List.of(
            "Niet slim laden", "Slim laden: Prijs gestuurd", "Slim laden: Prijs marktfeedback", "Slim laden: Netbewust");

    /**
     * Index in {@link #CHARGING_OPTIONS} -> {@link OL_ChargingAttitude}. 'Netbewust' (index 3) mapt op BALANCE_LOCAL
     * voor privé en BALANCE_GRID voor publiek (verbatim uit de twee ActionCode-switches). {@code null} = buiten
     * bereik / 'Gevarieerd' -> effect doet niets (bron zet dan terug naar 'Niet slim laden').
     */
    private static OL_ChargingAttitude attitudeForIndex(int idx, boolean isPublic) {
        switch (idx) {
            case 0: return OL_ChargingAttitude.SIMPLE;
            case 1: return OL_ChargingAttitude.PRICE;
            case 2: return OL_ChargingAttitude.PRICE_MARKET_FEEDBACK;
            case 3: return isPublic ? OL_ChargingAttitude.BALANCE_GRID : OL_ChargingAttitude.BALANCE_LOCAL;
            default: return null;
        }
    }

    /**
     * {@link OL_ChargingAttitude} -> index in {@link #CHARGING_OPTIONS}. Sentinel {@code CHARGING_OPTIONS.size()}
     * (=4) = 'Gevarieerd'/niet-selecteerbaar (gemengde vloot, of een attitude die deze dropdown niet aanbiedt —
     * bv. BALANCE_LOCAL bij de publieke dropdown). NB: de AnyLogic-reader mapt PRICE_MARKET_FEEDBACK niet (toont
     * ""); wij mappen 'm wél naar index 2 zodat de dropdown netjes round-trippt (cosmetisch, geen fysica-effect).
     */
    private static double chargingAttitudeToIndex(OL_ChargingAttitude att, boolean isPublic) {
        int sentinel = CHARGING_OPTIONS.size();
        if (att == null) return sentinel;
        switch (att) {
            case SIMPLE: return 0;
            case PRICE: return 1;
            case PRICE_MARKET_FEEDBACK: return 2;
            case BALANCE_LOCAL: return isPublic ? sentinel : 3;
            case BALANCE_GRID: return isPublic ? 3 : sentinel;
            default: return sentinel; // CUSTOM / NONE / overig
        }
    }

    /**
     * Huidige laadstrategie-index van de privé-oprit-woningen met EV's (f_updateMobilitySliders_households:1409):
     * de eerste EV-bezittende woning bepaalt de attitude; wijkt een andere EV-woning af -> CUSTOM (Gevarieerd).
     */
    private static double chargingStrategyIndexPrivate(List<GCHouse> population) {
        List<GCHouse> houses = new ArrayList<>();
        for (GCHouse h : population) if (h.v_isActive && h.p_eigenOprit) houses.add(h);
        OL_ChargingAttitude cur = null;
        for (GCHouse h : houses) if (!h.c_electricVehicles.isEmpty()) { cur = h.f_getCurrentChargingType(); break; }
        if (cur == null) cur = OL_ChargingAttitude.SIMPLE;
        for (GCHouse h : houses) {
            if (!h.c_electricVehicles.isEmpty()
                    && cur != OL_ChargingAttitude.CUSTOM && h.f_getCurrentChargingType() != cur) {
                cur = OL_ChargingAttitude.CUSTOM;
            }
        }
        return chargingAttitudeToIndex(cur, false);
    }

    /**
     * Huidige laadstrategie-index van de laadpunten (f_updateMobilitySliders_households:1485): de eerste ACTIEVE
     * laadpaal bepaalt de attitude; wijkt een andere af -> CUSTOM (Gevarieerd).
     */
    private static double chargingStrategyIndexPublic(EnergyModel em, List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = new ArrayList<>();
        for (GCPublicCharger c : chargers) if (c.v_isActive) active.add(c);
        OL_ChargingAttitude cur = active.isEmpty() ? OL_ChargingAttitude.SIMPLE : active.get(0).f_getCurrentChargingType();
        for (GCPublicCharger c : active) {
            if (cur != OL_ChargingAttitude.CUSTOM && c.f_getCurrentChargingType() != cur) {
                cur = OL_ChargingAttitude.CUSTOM;
            }
        }
        return chargingAttitudeToIndex(cur, true);
    }

    /** Active grid connections of a collection (headless stand-in for the f_getActiveSliderGridConnections_* variants). */
    private static List<GridConnection> activeGridConnections(List<? extends GridConnection> gcs) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : gcs) if (gc.v_isActive) out.add(gc);
        return out;
    }

    /**
     * Whether contract-capacity curtailment is active on the whole collection (f_updateElectricitySliders_*:
     * the checkbox is ticked only when EVERY GC has {@code I_CurtailManagement} active). Faithful quirk: an
     * empty collection reads as active (the loop never falsifies), exactly as the source vacuously does.
     */
    private static double curtailmentActive(List<? extends GridConnection> gcs) {
        for (GridConnection gc : gcs) {
            if (!gc.f_isAssetManagementActive(I_CurtailManagement.class)) return 0.0;
        }
        return 1.0;
    }

    /** Current rooftop-PV percentage of houses (f_updateElectricitySliders_households): 100 * nbWithPV / nbHouses. */
    private static double housePvPct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        int withPV = (int) houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).count();
        return 100.0 * withPV / nb;
    }

    /** Current electric-cooking percentage of houses (f_updateElectricitySliders_households): 100 * nbElectric / nbHouses. */
    private static double houseCookingPct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long electric = houses.stream().filter(h -> h.p_cookingMethod == OL_HouseholdCookingMethod.ELECTRIC).count();
        return 100.0 * electric / nb;
    }

    /**
     * Current percentage of active houses that HAVE a heating system whose current type == {@code type} (mirrors
     * f_updateHeatingSliders_households, tabHeating:726-728, and setHeatingSystems' own denominator: active GCs
     * whose current heating type != NONE): 100 * nbOfType / nbWithHeating.
     */
    private static double houseHeatingTypePct(List<GCHouse> houses, OL_GridConnectionHeatingType type) {
        int totalHeating = 0, ofType = 0;
        for (GCHouse h : houses) {
            if (h.v_isActive && h.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalHeating++;
                if (h.f_getCurrentHeatingType() == type) ofType++;
            }
        }
        return totalHeating == 0 ? 0 : 100.0 * ofType / totalHeating;
    }

    /**
     * Current extra-insulation percentage of NON-A-label houses (mirrors f_householdInsulation's denominator):
     * 100 * nbNonAWithLossScaling&lt;1 / nbNonA. A-label houses are excluded (already optimal), so the reader
     * round-trips the effect (which never touches A-label houses).
     */
    private static double houseInsulationPct(List<GCHouse> houses) {
        long nbNonA = houses.stream().filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A).count();
        if (nbNonA == 0) return 0;
        long improved = houses.stream().filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A
                && x.p_BuildingThermalAsset.getLossScalingFactor_fr() < 1).count();
        return 100.0 * improved / nbNonA;
    }

    /** Active public chargers (headless stand-in for uI_Tabs.f_getActiveSliderGridConnections_chargers). */
    private static List<GCPublicCharger> activeChargers(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> out = new ArrayList<>();
        for (GCPublicCharger c : chargers) if (c.v_isActive) out.add(c);
        return out;
    }

    /** Current V1G-capable percentage of ACTIVE chargers (f_updateMobilitySliders_households:1478). */
    private static double chargerV1GPct(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = activeChargers(chargers);
        if (active.isEmpty()) return 0;
        long n = active.stream().filter(c -> c.f_getChargePoint().getV1GCapable()).count();
        return 100.0 * n / active.size();
    }

    /** Current V2G-capable percentage of ACTIVE chargers (f_updateMobilitySliders_households:1479). */
    private static double chargerV2GPct(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = activeChargers(chargers);
        if (active.isEmpty()) return 0;
        long n = active.stream().filter(c -> c.f_getChargePoint().getV2GCapable()).count();
        return 100.0 * n / active.size();
    }

    /** Current V2G-capable percentage of the private-parked EVs (denominator = nbPrivateEVs, source l.1404). */
    private static double evV2GPct(List<GCHouse> population) {
        List<J_EAEV> evs = new ArrayList<>();
        for (GCHouse h : population) {
            if (h.v_isActive && h.p_eigenOprit) {
                for (I_Vehicle v : h.c_vehicleAssets) if (v instanceof J_EAEV ev) evs.add(ev);
            }
        }
        if (evs.isEmpty()) return 0;
        long n = evs.stream().filter(J_EAEV::getV2GCapable).count();
        return 100.0 * n / evs.size();
    }

    /** Private-cars V2G-active checkbox reader: 1 iff >=1 active driveway house has an EV and ALL such houses have V2G active. */
    private static double v2gPrivateActive(List<GCHouse> population) {
        boolean anyEv = false;
        for (GCHouse h : population) {
            if (h.v_isActive && h.p_eigenOprit) {
                boolean hasEv = false;
                for (I_Vehicle v : h.c_vehicleAssets) if (v instanceof J_EAEV) { hasEv = true; break; }
                if (hasEv) {
                    anyEv = true;
                    if (!h.f_getV2GActive()) return 0.0;
                }
            }
        }
        return anyEv ? 1.0 : 0.0;
    }

    /** Public-charger V2G-active checkbox reader: 1 iff active chargers exist and ALL have V2G active on their management. */
    private static double v2gPublicActive(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = activeChargers(chargers);
        if (active.isEmpty()) return 0;
        for (GCPublicCharger c : active) {
            if (c.f_getChargingManagement() == null || !c.f_getChargingManagement().getV2GActive()) return 0.0;
        }
        return 1.0;
    }

    /** Current active-charger percentage (f_updateMobilitySliders_households): 100 * nbActive / nbChargers. */
    private static double publicChargerActivePct(List<GCPublicCharger> chargers) {
        int nb = chargers.size();
        if (nb == 0) return 0;
        long active = chargers.stream().filter(c -> c.v_isActive).count();
        return 100.0 * active / nb;
    }

    /** Current home-battery percentage of PV-houses (f_updateElectricitySliders_households): 100 * nbBattery / nbWithPV. */
    private static double houseBatteryPct(List<GCHouse> houses) {
        int withPV = (int) houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).count();
        if (withPV == 0) return 0;
        int withBattery = (int) houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW) && x.p_batteryAsset != null).count();
        return 100.0 * withBattery / withPV;
    }

    /**
     * Current demand-savings percentage over the active GCs' {@code fixedConsumptionElectric_kW} profiles
     * (mirrors f_updateElectricitySliders_*): {@code sum((1-scaling)*base) / sum(base) * 100}. Positive =
     * reduction below baseline. The household slider negates this (its widget reads "increase").
     */
    private static double demandSavingsPct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) continue;
            for (J_EAProfile p : gc.c_profileAssets) {
                if (p.getAssetFlowCategory() == OL_AssetFlowCategories.fixedConsumptionElectric_kW) {
                    double base = p.getBaseConsumption_kWh();
                    totalBase_kWh += base;
                    totalSaved_kWh += (1 - p.getProfileScaling_fr()) * base;
                }
            }
        }
        return totalBase_kWh > 0 ? totalSaved_kWh / totalBase_kWh * 100 : 0;
    }

    /**
     * Current company HEAT-savings percentage (mirrors demandSavingsPct but over HEAT non-production profiles):
     * {@code sum((1-scaling)*base)/sum(base)*100} over active companies. Positive = besparing.
     */
    private static double heatSavingsPct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) continue;
            for (J_EAProfile p : gc.c_profileAssets) {
                if (p.getEnergyCarrier() == OL_EnergyCarriers.HEAT && !(p instanceof J_EAProduction)) {
                    double base = p.getBaseConsumption_kWh();
                    totalBase_kWh += base;
                    totalSaved_kWh += (1 - p.getProfileScaling_fr()) * base;
                }
            }
        }
        return totalBase_kWh > 0 ? totalSaved_kWh / totalBase_kWh * 100 : 0;
    }

    /**
     * Current company TRANSPORT-savings percentage: mean over active companies' trip-trackers of
     * {@code (1 - distanceScaling_fr)*100} (f_setSelectedGCSliders:1506-1509 reads tracker[0]; the collection-wide
     * slider sets them all equal, so the mean round-trips). 0 when no trip trackers.
     */
    private static double transportSavingsPct(List<? extends GridConnection> gcs) {
        double sum = 0;
        int n = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) continue;
            for (var tt : gc.c_tripTrackers) {
                sum += (1 - tt.getDistanceScaling_fr()) * 100;
                n++;
            }
        }
        return n > 0 ? sum / n : 0;
    }

    private static double productionCapacity_kW(GCEnergyProduction gc, OL_EnergyAssetType type) {
        double sum = 0;
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == type) {
                sum += ea.getCapacityElectric_kW();
            }
        }
        return sum;
    }

    private static GCEnergyProduction findProductionSlider(EnergyModel em, String id) {
        for (GCEnergyProduction gc : em.EnergyProductionSites) {
            if (id.equals(gc.p_gridConnectionID)) return gc;
        }
        return null;
    }

    private static GCGridBattery findBatterySlider(EnergyModel em, String id) {
        for (GCGridBattery gc : em.GridBatteries) {
            if (id.equals(gc.p_gridConnectionID)) return gc;
        }
        return null;
    }

    // ---- G3-U3: de "initiële" (niet-verstelbare) collectieve basis, remake tabElectricity ---------------------
    // Verbatim uit tabElectricity/Code/Functions.java:
    //   f_getInitialPVOnLandAndWindturbineValues (r.140-155) en f_getInitialGridBatterySize (r.575-583).
    // Beide zijn in de remake de RENAME van de oude f_getCurrent*-functies, met de semantiekverschuiving
    // current -> initial: ze tellen alleen wat NIET door de slider verstelbaar is.
    //
    // Bronbereik, gemeten: de remake voedt UI_Tabs met
    //   uI_Tabs.f_initializeUI_Tabs(energyModel.f_getGridConnectionsCollectionPointer(),
    //                               energyModel.f_getPausedGridConnectionsCollectionPointer(),
    //                               f_getMainInterfaceSliderEAGCs())      (Zero_Interface/Functions.java r.250)
    // dus f_getAllSliderGridConnections_production() = ALLE GCEnergyProduction van het model (actief; batterijen
    // ook de gepauzeerde pool) en c_electricityTabEASliderGCs = de drie main-slider-GC's. De uitsluiting in de
    // bron ("!c_electricityTabEASliderGCs.contains(...)") vertaalt daarom naar: alles behalve de main slider-GC.
    // De custom-GC-uitsluiting van de bron is hier BEWUST niet nagebouwd: die bestaat daar alleen om de
    // custom-GC's een regel later weer op te tellen, en dat saldo is precies wat deze lus al levert (#156,
    // zie de callsites hierboven).
    //
    // Deze drie horen in de middenlaag zodra Erik's ontwerp landt (Track K, staande G3-randvoorwaarde).

    /**
     * f_getInitialPVOnLandAndWindturbineValues, PV-helft: ha van alle actieve NIET-slider PV-productie-GC's
     * IN DEZE SCOPE.
     *
     * <p>De scope-toevoeging is de kern van de zaak voor de e-hub: dit getal is de ONDERGRENS van de schuif —
     * "wat er al staat en je niet kunt wegschuiven". Voor het hoofdscherm is dat alle opwek van het gebied,
     * voor een hub alleen de opwek van zijn eigen leden. Zou een hub de gebiedsondergrens erven, dan begon zijn
     * schuif bij een hoeveelheid zon die niet van hem is.
     */
    private static double initialPVOnLand_ha(EnergyModel em, SliderScope scope) {
        return initialProductionCapacity_kW(em, scope, OL_EnergyAssetType.PHOTOVOLTAIC, scope.solarSliderId())
                / em.avgc_data.p_avgSolarFieldPower_kWppha;
    }

    /** f_getInitialPVOnLandAndWindturbineValues, wind-helft: MW van alle actieve NIET-slider wind-productie-GC's. */
    private static double initialWindTurbines_MW(EnergyModel em, SliderScope scope) {
        return initialProductionCapacity_kW(em, scope, OL_EnergyAssetType.WINDMILL, scope.windSliderId()) / 1000.0;
    }

    /** De gedeelde lus van f_getInitialPVOnLandAndWindturbineValues (r.144-153), per asset-type. */
    private static double initialProductionCapacity_kW(EnergyModel em, SliderScope scope, OL_EnergyAssetType type, String sliderId) {
        double sum = 0;
        for (GCEnergyProduction gcProd : scope.production(em)) {
            if (sliderId.equals(gcProd.p_gridConnectionID) || !gcProd.v_isActive) continue;
            for (J_EAProduction ea : gcProd.c_productionAssets) {
                if (ea.getEAType() == type) {
                    sum += ea.getCapacityElectric_kW();
                }
            }
        }
        return sum;
    }

    /** f_getInitialGridBatterySize (r.575-583): TOTAAL MWh van alle actieve NIET-slider netbatterijen. */
    private static double initialGridBatteryCapacity_MWh(EnergyModel em, SliderScope scope) {
        double sum = 0;
        for (GCGridBattery gcBat : scope.gridBatteries(em)) {
            if (scope.batterySliderId().equals(gcBat.p_gridConnectionID) || !gcBat.v_isActive) continue;
            if (gcBat.p_batteryAsset != null) { // bron leest p_batteryAsset ongeguard; hier null-safe (geen bug-import)
                sum += gcBat.p_batteryAsset.getStorageCapacity_kWh() / 1000.0;
            }
        }
        return sum;
    }

    /**
     * The {@code settings} block of {@code GET /catalog}. Time values are read from the LIVE MODEL — a value
     * served here is one the engine actually ran with, not a default someone hopes matches. The rest comes from
     * the project's own settings.
     *
     * <p><b>Provenance.</b> Each field is tagged in {@code source}. {@code "model"} means read off the running
     * engine. {@code "project"} means read off {@link ProjectSettings} — but note that its UI fields carry
     * {@code @Builder.Default} values (the remake's f_setResultsUIPresets lists, marked TEMPORARY upstream), and
     * a lombok default is INDISTINGUISHABLE at runtime from a project that set the same value deliberately. So
     * {@code "project"} means "this is what the project object says", not "someone chose this".
     *
     * <p>The AnyLogic Settings fields NOT served stay unserved: reloadDatabase, createCurrentElectricityEA,
     * runHeadlessAtStartup, gridNodeProfileLoaderType are loader concerns the frontend cannot act on, and the
     * headless server has already made those choices. {@code showKPISummary} is deliberately ABSENT — the
     * KPI-summary feature is gone end-to-end (REMAKE_DELTA - interface, sections 8/11.6); do not reintroduce it.
     */
    private Map<String, Object> settingsMap(EnergyModel em) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("timeStep_h", em.p_timeParameters.getTimeStep_h());
        m.put("summerWeekNumber", em.p_timeParameters.getSummerWeekNumber());
        m.put("winterWeekNumber", em.p_timeParameters.getWinterWeekNumber());
        m.put("simDuration_h", em.p_timeParameters.getRunEndTime_h() - em.p_timeParameters.getRunStartTime_h());
        m.put("isPublicModel", project.is_public_model());
        m.put("resultsUISelectedChartTypes_Energy", project.results_ui_selected_chart_types_energy());
        m.put("resultsUISelectedChartTypes_Economic", project.results_ui_selected_chart_types_economic());
        m.put("resultsUISelectedChartTypes_Sustainability", project.results_ui_selected_chart_types_sustainability());
        m.put("activeMapOverlayTypes", project.active_map_overlay_types());
        LinkedHashMap<String, Object> source = new LinkedHashMap<>();
        source.put("timeStep_h", "model");
        source.put("summerWeekNumber", "model");
        source.put("winterWeekNumber", "model");
        source.put("simDuration_h", "model");
        source.put("isPublicModel", "project");
        source.put("resultsUISelectedChartTypes_Energy", "project");
        source.put("resultsUISelectedChartTypes_Economic", "project");
        source.put("resultsUISelectedChartTypes_Sustainability", "project");
        source.put("activeMapOverlayTypes", "project");
        m.put("source", source);
        return m;
    }
}
