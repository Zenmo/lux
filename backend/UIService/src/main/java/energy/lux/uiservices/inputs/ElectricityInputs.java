package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.catalog.SliderEffects;

import java.util.ArrayList;
import java.util.List;

public class ElectricityInputs {
    /// Names of Slider GridConnections
    private static final String MAIN_SOLAR_SLIDER_GC_ID   = "Main solarfarm slider";
    private static final String MAIN_WIND_SLIDER_GC_ID    = "Main windfarm slider";
    private static final String MAIN_BATTERY_SLIDER_GC_ID = "Main battery slider";

    /// Ordered Lists for Input Consistency. Mutated in place by the effects. TODO: Also some things are seeded instead now?
    // houses-without-PV first, then houses-with-PV.
    private List<GCHouse> orderedPVHouses;
    // houses-without-HP first, then houses-with-HP.
    private List<GridConnection> orderedHeatingHouses;
    // houses-without-PT first, then houses-with-PT.
    private List<GCHouse> orderedPTHouses;
    // Dedicated seeded RNG for the electric-cooking slider and airco slider
    private static final long COOKING_RNG_SEED = 20240701L;
    private static final long AIRCO_RNG_SEED = 20240701L;
    private LoaderRandom cookingRng;
    private LoaderRandom aircoRng;

    ElectricityInputs(EnergyModel em) {
        // Ordered Collections must be created before the Input Objects!
        createOrderedCollections(em);
        createDefaultInputObjects(em);
    }

    public void createOrderedCollections(EnergyModel em) {
        if (!em.Houses.isEmpty()) {
            List<GCHouse> orderedPVHouses = buildOrderedPVHouses(em);
            List<GridConnection> orderedHeatingHouses = buildOrderedHeatingHouses(em);
            List<GCHouse> orderedPTHouses = buildOrderedPTHouses(em);
            LoaderRandom cookingRng = new LoaderRandom.Seeded(COOKING_RNG_SEED);
            LoaderRandom aircoRng = new LoaderRandom.Seeded(AIRCO_RNG_SEED);
        }
    }
    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();

        List<InputDef> GCProductionAndGridBatterySliders = createGCProductionAndGridBatterySliders();
        inputObjects.addAll(GCProductionAndGridBatterySliders);
        List<InputDef> GCProductionAndGridBatterySliders = createHouseholdInputObjects();
        inputObjects.addAll(GCProductionAndGridBatterySliders);
        List<InputDef> GCProductionAndGridBatterySliders = createCompanySliders();
        inputObjects.addAll(GCProductionAndGridBatterySliders);

        return inputObjects;
    }

    /// InputDef Constructors
    private List<InputDef> createGCProductionAndGridBatterySliders(EnergyModel em) {
        List<InputDef> sliders = new ArrayList<>();
        GCEnergyProduction solar = (GCEnergyProduction)findGCById(em, MAIN_SOLAR_SLIDER_GC_ID);
        GCEnergyProduction wind = (GCEnergyProduction)findGCById(em, MAIN_WIND_SLIDER_GC_ID);
        GCGridBattery battery = (GCGridBattery)findGCById(em, MAIN_BATTERY_SLIDER_GC_ID);
        InputDef solarSlider = createDefaultSolarFieldSlider(solar);
        InputDef windSlider = createDefaultWindParkSlider(wind);
        InputDef batterySlider = createDefaultNeighbourhoodBatterySlider(battery);
        sliders.add(solarSlider);
        sliders.add(windSlider);
        sliders.add(batterySlider);
        return sliders;
    }

    public InputDef createDefaultSolarFieldSlider(GCEnergyProduction solar) {
        return new InputDef(
                "large_scale_pv_ha",
                "Zon op land",
                "el_collective",
                0,
                50,
                0.1,
                0,
                "ha",
                InputType.SLIDER,
                m -> productionCapacity_kW(solar, OL_EnergyAssetType.PHOTOVOLTAIC) / m.avgc_data.p_avgSolarFieldPower_kWppha + nonSliderPVOnLand_ha(m, solar.p_gridConnectionID),
                (m, v) -> setPVOnLand(m, Math.max(0, v - nonSliderPVOnLand_ha(m, solar.p_gridConnectionID)), List.of(solar)),
                null,
                m -> {double min = nonSliderPVOnLand_ha(m, solar.p_gridConnectionID); return new double[] {min, min + 50};},
                false,
                null
        );
    }

    public InputDef createDefaultWindParkSlider(GCEnergyProduction wind) {
        return new InputDef(
                "large_scale_wind_mw",
                "Wind op land",
                "el_collective",
                0,
                20,
                0.1,
                0,
                "MW",
                InputType.SLIDER,
                m -> productionCapacity_kW(wind, OL_EnergyAssetType.WINDMILL) / 1000.0 + nonSliderWind_MW(m, wind.p_gridConnectionID),
                (m, v) -> SliderEffects.setWindTurbines(m, Math.max(0, v - nonSliderWind_MW(m, wind.p_gridConnectionID)), List.of(wind)),
                null,
                m -> {double min = nonSliderWind_MW(m, wind.p_gridConnectionID); return new double[] {min, min + 20};},
                false,
                null
        );
    }

    public InputDef createDefaultNeighbourhoodBatterySlider(GCGridBattery battery) {
        return new InputDef(
                "grid_batteries_mwh",
                "Buurtbatterij capaciteit",
                "el_collective",
                0,
                1000,
                0.1,
                0,
                "MWh",
                InputType.SLIDER,
                m -> (battery.p_batteryAsset != null ? battery.p_batteryAsset.getStorageCapacity_kWh() / 1000.0 : 0.0) + nonSliderBatteries_MWh(m, battery.p_gridConnectionID),
                (m, v) -> SliderEffects.setGridBatteries(m,Math.max(0, v - nonSliderBatteries_MWh(m, battery.p_gridConnectionID)) * 1000.0, List.of(battery)),
                null,
                m -> { double min = nonSliderBatteries_MWh(m, battery.p_gridConnectionID); return new double[] {min, min + 20}; },
                false,
                null
        );
}

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GCHouse> houses = activeHouses(em);
        InputDef PVSlider = createHouseholdPVSlider(houses);
        inputObjects.add(PVSlider);
        InputDef batterySlider = createHouseholdBatteriesSlider(houses);
        inputObjects.add(batterySlider);
        InputDef cookingSlider = createHouseholdCookingSlider(houses);
        inputObjects.add(cookingSlider);
        InputDef curtailmentCheckbox = createHouseholdCurtailmentCheckbox(houses);
        inputObjects.add(curtailmentCheckbox);
        InputDef demandIncreaseSlider = createHouseholdDemandIncreaseSlider(houses);
        inputObjects.add(demandIncreaseSlider);
        return inputObjects;
    }

    public InputDef createHouseholdPVSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_rooftop_pv_pct",
                "Huizen met PV",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> housePvPct(houses),
                (m, v) -> SliderEffects.setPVSystemHouses(m, v, houses),
                null
        );
    }

    public InputDef createHouseholdBatteriesSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_batteries_pct",
                "Welke een batterij hebben",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> houseBatteryPct(houses),
                (m, v) -> SliderEffects.setHouseholdBatteries(m, v, houses),
                null
        );
    }

    public InputDef createHouseholdCookingSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_electric_cooking_pct",
                "Huizen met elektrisch koken",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> houseCookingPct(houses),
                (m, v) -> SliderEffects.setElectricCooking(m, v, houses),
                null
        );
    }

    public InputDef createHouseholdCurtailmentCheckbox(List<GCHouse> houses) {
        return new InputDef(
                "household_curtailment",
                "Curtailment opwek",
                "el_households",
                0,
                InputType.CHECKBOX,
                m -> curtailmentActive(houses),
                (m, v) -> SliderEffects.setCurtailment(m, v != 0, houses)
        );
    }

    public InputDef createHouseholdDemandIncreaseSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_demand_increase_pct",
                "Groei elektriciteitsverbruik",
                "el_households",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> -demandSavingsPct(houses),
                (m, v) -> SliderEffects.setDemandIncrease(m, v, new ArrayList<>(m.Houses)),
                null
        );
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GridConnection> companies = activeCompanies(em);
        InputDef solarSlider = createCompanyPVSlider(companies);
        inputObjects.add(solarSlider);
        InputDef demandReductionSlider = createCompanyDemandReductionSlider(companies);
        inputObjects.add(demandReductionSlider);
        InputDef curtailmentCheckbox = createCompanyCurtailmentCheckbox(companies);
        inputObjects.add(curtailmentCheckbox);
        return sliders;
    }

    public InputDef createCompanyPVSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_rooftop_pv_pct",
                "Bedrijven met PV op dak",
                "el_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> companyPvPct(companies),
                (m, v) -> SliderEffects.setPVSystemCompanies(m, orderedPVCompanies, activeUtilities(m), v),
                null
        );
    }

    public InputDef createCompanyDemandReductionSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_demand_reduction_pct",
                "Besparing elektriciteitsverbruik",
                "el_households",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> demandSavingsPct(companies),
                (m, v) -> SliderEffects.setDemandReduction(m, v, new ArrayList<>(m.UtilityConnections)),
                null
        );
    }

    public InputDef createCompanyCurtailmentCheckbox(List<GridConnection> companies) {
        return new InputDef(
                "company_curtailment",
                "Curtailment opwek",
                "el_companies",
                0,
                InputType.CHECKBOX,
                m -> curtailmentActive(companies),
                (m, v) -> SliderEffects.setCurtailment(m, v != 0, companies)
        );
    }

    /// Methods for Ordered Collections
    private static List<GCHouse> buildOrderedPVHouses(EnergyModel em) {
        List<GCHouse> houses = new ArrayList<>(em.Houses);
        List<GCHouse> housesWithoutPV = houses.stream()
                .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW))
                .toList();
        List<GCHouse> housesWithPV = new ArrayList<>(houses);
        housesWithPV.removeAll(housesWithoutPV);
        List<GCHouse> ordered = new ArrayList<>(housesWithoutPV);
        ordered.addAll(housesWithPV);
        return ordered;
    }

    private static List<GCHouse> buildOrderedPTHouses(EnergyModel em) {
        List<GCHouse> houses = new ArrayList<>(em.Houses);
        List<GCHouse> housesWithoutPT = houses.stream()
                .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW))
                .toList();
        List<GCHouse> housesWithPT = new ArrayList<>(houses);
        housesWithPT.removeAll(housesWithoutPT);
        List<GCHouse> ordered = new ArrayList<>(housesWithoutPT);
        ordered.addAll(housesWithPT);
        return ordered;
    }

    private static List<GridConnection> buildOrderedHeatingHouses(EnergyModel em) {
        List<GCHouse> houses = new ArrayList<>(em.Houses);
        List<GCHouse> housesWithoutHP = houses.stream()
                .filter(gc -> gc.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP)
                .toList();
        List<GridConnection> ordered = new ArrayList<>(housesWithoutHP);
        List<GCHouse> housesWithHP = new ArrayList<>(houses);
        housesWithHP.removeAll(housesWithoutHP);
        ordered.addAll(housesWithHP);
        return ordered;
    }

    private static List<GCUtility> buildOrderedPVCompanies(EnergyModel em) {
        List<GCUtility> companies = new ArrayList<>(em.UtilityConnections);
        List<GCUtility> without = companies.stream()
                .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW))
                .toList();
        List<GCUtility> withPV = companies.stream()
                .filter(gc -> gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW))
                .toList();
        List<GCUtility> detailed = withPV.stream()
                .filter(gc -> gc.p_owner != null && gc.p_owner.p_detailedCompany)
                .toList();
        List<GCUtility> generic = new ArrayList<>(withPV);
        generic.removeAll(detailed);
        List<GCUtility> ordered = new ArrayList<>(without);
        ordered.addAll(generic);
        ordered.addAll(detailed);
        return ordered;
    }

    /// HELPER METHODS
    private static GridConnection findGCById(EnergyModel em, String id) {
        for (GridConnection gc : em.c_pausedGridConnections) {
            if (id.equals(gc.p_gridConnectionID)) return gc;
        }
        for (GridConnection gc : em.c_gridConnections) {
            if (id.equals(gc.p_gridConnectionID)) return gc;
        }
        return null;
    }

    private static List<GCHouse> activeHouses(EnergyModel em) {
        List<GCHouse> houses = new ArrayList<>();
        for (GCHouse h : em.Houses) if (h.f_isActive()) houses.add(h);
        return houses;
    }

    private static List<GridConnection> activeUtilities(EnergyModel em) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : em.UtilityConnections) if (gc.v_isActive) out.add(gc);
        return out;
    }

    private static double nonSliderPVOnLand_ha(EnergyModel em, String mainSliderGCId) {
        double total_ha = 0;
        for (GCEnergyProduction gc : em.EnergyProductionSites) {
            if (!(mainSliderGCId.equals(gc.p_gridConnectionID)) && gc.f_isActive()) {
                double installed_kW = productionCapacity_kW(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
                total_ha += installed_kW / em.avgc_data.p_avgSolarFieldPower_kWppha;
            }
        }
        return total_ha;
    }
    private static double nonSliderWind_MW(EnergyModel em, String mainSliderGCId) {
        double total_MW = 0;
        for (GCEnergyProduction gc : em.EnergyProductionSites) {
            if (!(mainSliderGCId.equals(gc.p_gridConnectionID)) && gc.f_isActive()) {
                double installed_kW = productionCapacity_kW(gc, OL_EnergyAssetType.WINDMILL);
                total_MW += installed_kW / 1000.0;
            }
        }
        return total_MW;
    }
    private static double nonSliderBatteries_MWh(EnergyModel em, String mainSliderGCId) {
        double total_MWh = 0;
        for (GCGridBattery gc : em.GridBatteries) {
            if (!(mainSliderGCId.equals(gc.p_gridConnectionID)) && gc.f_isActive()) {
                if (gc.p_batteryAsset != null) {
                    double installed_kWh = gc.p_batteryAsset.getStorageCapacity_kWh();
                    total_MWh += installed_kWh / 1000.0;
                }
            }
        }
        return total_MWh;
    }
}
