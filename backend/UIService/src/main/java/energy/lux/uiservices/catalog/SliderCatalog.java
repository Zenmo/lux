package energy.lux.uiservices.catalog;
import com.anylogic.engine.Pair;
import energy.lux.engine.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.ProjectSettings;
import energy.lux.uiservices.scenario.VehicleScenario;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.inputs.SliderKind;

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
     */
    public static SliderCatalog forProject(EnergyModel em, ProjectSettings project) {
        boolean residential = project.residential();
        List<SliderDef> defs = new ArrayList<>();


        // --- Household mobility: private-parked EV cars (f_setVehiclesPrivateParking). Gated on driveway houses
        //     that own cars. Note: this is the HOUSEHOLD effect (sl_householdPrivateEVs_pct), NOT f_setElectricCars
        //     (which is the companies effect). SINCE 2026-07-14 the ordering is the REAL
        //     zero_Interface.c_orderedVehiclesPrivateParking, built by loader.InterfaceStartup with the verbatim
        //     UI-startup shuffle — the earlier buildOrderedVehiclesPrivateParking stand-in is superseded. The EV
        //     sizing draws (randomTrue/uniform_discr in the effect) keep the dedicated seeded slider RNG:
        //     mechanism-faithful, not AnyLogic-bit-equal (declared LoaderRandom line). ---
        if (!em.Houses.isEmpty() && hasPrivateParkedCars(em)) {
            LoaderRandom sliderRng = new LoaderRandom.Seeded(SLIDER_RNG_SEED);

            // V2G-capability EV's + activatie privé-auto's (T1.4). Noemer V2G-EV% = aantal privé-EV's (niet hele vloot).
            defs.add(new SliderDef(
                    "household_evs_v2g_pct", "EVs die V2G ondersteunen", "mob_households1",
                    0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null, new LinkedHashMap<>(),
                    m -> evV2GPct(m),
                    (m, v) -> SliderEffects.setV2GEVCapabilities(m, activeHouses(m), v)));
            defs.add(new SliderDef(
                    "household_v2g_private_active", "Activeer V2G", "mob_households1",
                    0, 1, 1, 0, "", SliderKind.CHECKBOX, null, new LinkedHashMap<>(),
                    m -> v2gPrivateActive(m),
                    (m, v) -> SliderEffects.activateV2G(m, new ArrayList<GridConnection>(activeHouses(m)), v != 0)));
        }

        // --- Household mobility: public chargers (f_setPublicChargingStations). WW scenarios set 0/100/100.
        //     FAITHFUL since 2026-07-14: loader.InterfaceStartup builds c_orderedPublicChargers +
        //     c_mappingOfVehiclesPerCharger at load (like Zero_Interface's UI startup), and
        //     SliderEffects.setPublicChargers is the verbatim MRU toggle + mapped-petrol-car remove/re-register.
        //     The 4 default EVs per charger already exist on ALL 20 chargers (also inactive), so activating a
        //     charger brings its load alive through the normal pause mechanism. ---
        if (!em.Houses.isEmpty() && !em.PublicChargers.isEmpty()) {
            List<GCPublicCharger> chargers = new ArrayList<>(em.PublicChargers);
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


    /** Current airco percentage of houses (f_updateHeatingSliders_households:744-747): 100 * nbWithAirco / nbHouses. */
    private static double houseAircoPct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long withAirco = houses.stream().filter(x -> x.p_airco != null).count();
        return 100.0 * withAirco / nb;
    }

    /** Current photothermal (PT) percentage of houses (f_updateHeatingSliders_households:758-760): 100 * nbWithPT / nbHouses. */



    /** Active houses (headless stand-in for uI_Tabs.f_getActiveSliderGridConnections_houses — main interface = all active). */
    private static List<GCHouse> activeHouses(EnergyModel em) {
        List<GCHouse> out = new ArrayList<>();
        for (GCHouse h : em.Houses) if (h.v_isActive) out.add(h);
        return out;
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


    /**
     * Current company rooftop-PV percentage (f_updateElectricitySliders_companies, tabElectricity:516-519):
     * {@code 100 * installedPV_kWp / PVPotential_kWp} over active utility GCs (via the shared
     * {@link SliderEffects#getPVSystemPercentage}). Capacity/potential-based, matching the slider setter.
     */
    private static double companyPvPct(EnergyModel em, List<GCUtility> companies) {
        Pair<Double, Double> pair = SliderEffects.getPVSystemPercentage(em, new ArrayList<GridConnection>(companies));
        return pair.getSecond() > 0 ? 100.0 * pair.getFirst() / pair.getSecond() : 0;
    }


    /** True if any driveway ({@code p_eigenOprit}) house owns a vehicle — gates the private-parking EV slider. */
    private static boolean hasPrivateParkedCars(EnergyModel em) {
        for (GCHouse h : em.Houses) {
            if (h.p_eigenOprit && !h.c_vehicleAssets.isEmpty()) return true;
        }
        return false;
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
    private static double evV2GPct(EnergyModel em) {
        List<J_EAEV> evs = new ArrayList<>();
        for (GCHouse h : em.Houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                for (I_Vehicle v : h.c_vehicleAssets) if (v instanceof J_EAEV ev) evs.add(ev);
            }
        }
        if (evs.isEmpty()) return 0;
        long n = evs.stream().filter(J_EAEV::getV2GCapable).count();
        return 100.0 * n / evs.size();
    }

    /** Private-cars V2G-active checkbox reader: 1 iff >=1 active driveway house has an EV and ALL such houses have V2G active. */
    private static double v2gPrivateActive(EnergyModel em) {
        boolean anyEv = false;
        for (GCHouse h : em.Houses) {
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
