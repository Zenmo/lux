package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.inputs.engineinterfaces.heat.*;

import java.util.ArrayList;
import java.util.List;

public class HeatInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    /// Ordered Lists for Input Consistency. Mutated in place by the effects. TODO: Also some things are seeded instead now?
    // houses-without-HP first, then houses-with-HP.
    private List<GridConnection> orderedHeatingHouses;
    // houses-without-PT first, then houses-with-PT.
    private List<GCHouse> orderedPTHouses;
    // companies-without-HP first, then companies-with-HP
    private List<GridConnection> orderedHeatingCompanies;
    private static final long AIRCO_RNG_SEED = 20240701L;
    private LoaderRandom aircoRng;

    HeatInputs(EnergyModel em) {
        // Ordered Collections must be created before the Input Objects!
        createOrderedCollections(em);
        this.inputObjects = createDefaultInputObjects(em);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public void createOrderedCollections(EnergyModel em) {
        if (!em.Houses.isEmpty()) {
            this.orderedHeatingHouses = buildOrderedHeatingHouses(em);
            this.orderedPTHouses = buildOrderedPTHouses(em);
            this.aircoRng = new LoaderRandom.Seeded(AIRCO_RNG_SEED);
        }
        if (!em.UtilityConnections.isEmpty()) {
            this.orderedHeatingCompanies = buildOrderedHeatingCompanies(em);
        }
    }

    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        // Same gates as createOrderedCollections above, and for the same reason: a project without houses has
        // nothing for the household inputs to read or change, and their ordered collections were never built.
        if (!em.Houses.isEmpty()) {
            List<InputDef> householdInputs = createHouseholdInputObjects(em);
            inputObjects.addAll(householdInputs);
        }
        if (!em.UtilityConnections.isEmpty()) {
            List<InputDef> companyInputs = createCompanyInputObjects(em);
            inputObjects.addAll(companyInputs);
        }

        return inputObjects;
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GCHouse> houses = activeHouses(em);
        List<InputDef> heatingTypeSliders = createHouseholdHeatingTypeSliders(houses);
        inputObjects.addAll(heatingTypeSliders);
        InputDef aircoSlider = createHouseholdAircoSlider(houses);
        inputObjects.add(aircoSlider);
        // PT only exists where the project actually parameterises photothermal panels. The effect sizes the heat
        // buffer as ... / p_avgPTPower_kWpm2 (HouseholdPTSlider:85), so at 0 it divides 0 by 0, writes NaN
        // capacities and poisons every total downstream. AnyLogic shows the slider regardless and would produce
        // the same NaN; showing it only where PT is real is a deliberate headless deviation.
        if (em.avgc_data.p_avgPTPower_kWpm2 > 0) {
            InputDef PTSlider = createHouseholdPTSlider(houses);
            inputObjects.add(PTSlider);
        }
        InputDef insulationSlider = createHouseholdInsulationSlider(houses);
        inputObjects.add(insulationSlider);
        return inputObjects;
    }

    public List<InputDef> createHouseholdHeatingTypeSliders(List<GCHouse> houses) {
        List<InputDef> sliders = new ArrayList<>();
        InputDef gasBurnerSlider = createHouseholdGasBurnerSlider(houses);
        sliders.add(gasBurnerSlider);
        InputDef heatPumpSlider = createHouseholdHeatPumpSlider(houses);
        sliders.add(heatPumpSlider);
        InputDef hybridHeatPumpSlider = createHouseholdHybridHeatPumpSlider(houses);
        sliders.add(hybridHeatPumpSlider);
        // TODO: Check if these sliders work? Wasn't this a button before in AnyLogic?
//        InputDef LTDistrictHeatingSlider = createHouseholdLTDistrictHeatingSlider(houses);
//        sliders.add(LTDistrictHeatingSlider);
//        InputDef HTDistrictHeatingSlider = createHouseholdHTDistrictHeatingSlider(houses);
//        sliders.add(HTDistrictHeatingSlider);
        return sliders;
    }

    public InputDef createHouseholdGasBurnerSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_gas_burner_pct",
                "Woningen met gasketel",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(houses, OL_GridConnectionHeatingType.GAS_BURNER),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, houses, this.orderedHeatingHouses, OL_GridConnectionHeatingType.GAS_BURNER, v),
                m -> HeatingSystemsSliders.heatingTypeRange(houses, OL_GridConnectionHeatingType.GAS_BURNER)
        );
    }

    public InputDef createHouseholdHeatPumpSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_heat_pump_pct",
                "Woningen met warmtepomp (elektrisch)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(houses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, houses, this.orderedHeatingHouses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, v),
                m -> HeatingSystemsSliders.heatingTypeRange(houses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP)
        );
    }
    public InputDef createHouseholdHybridHeatPumpSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_hybrid_heatpump_pct",
                "Woningen met hybride warmtepomp",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(houses, OL_GridConnectionHeatingType.HYBRID_HEATPUMP),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, houses, this.orderedHeatingHouses, OL_GridConnectionHeatingType.HYBRID_HEATPUMP, v),
                m -> HeatingSystemsSliders.heatingTypeRange(houses, OL_GridConnectionHeatingType.HYBRID_HEATPUMP)
        );
    }
    public InputDef createHouseholdLTDistrictHeatingSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_lt_district_heating",
                "Woningen op warmtenet (LT)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(houses, OL_GridConnectionHeatingType.LT_DISTRICTHEAT),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, houses, this.orderedHeatingHouses, OL_GridConnectionHeatingType.LT_DISTRICTHEAT, v),
                m -> HeatingSystemsSliders.heatingTypeRange(houses, OL_GridConnectionHeatingType.LT_DISTRICTHEAT)
                //            "De bron kan dit type niet bouwen: f_addHeatAsset heeft geen case voor LT_DISTRICTHEAT "
                //            + "(wel voor HT-warmtenet). Deze slider verzetten zou de warmte-installatie van de "
                //            + "woningen verwijderen zonder er een terug te zetten, dus hij toont alleen het "
                //            + "huidige percentage."));
        );
    }
    public InputDef createHouseholdHTDistrictHeatingSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_ht_district_heating",
                "Woningen op warmtenet (HT)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(houses, OL_GridConnectionHeatingType.DISTRICTHEAT),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, houses, this.orderedHeatingHouses, OL_GridConnectionHeatingType.DISTRICTHEAT, v),
                m -> HeatingSystemsSliders.heatingTypeRange(houses, OL_GridConnectionHeatingType.DISTRICTHEAT)
        );
    }
    public InputDef createHouseholdAircoSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_airco_pct",
                "Woningen met airco",
                "wm_households",
                0,
                100,
                5,
                0,
                "%",
                InputType.SLIDER,
                m -> HouseholdAircoSlider.houseAirco_pct(houses),
                (m, v) -> HouseholdAircoSlider.setAircos(m, v, houses, this.aircoRng),
                null
        );
    }

    public InputDef createHouseholdPTSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_rooftop_pt_pct",
                "Woningen met zonnecollector (PT)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HouseholdPTSlider.housePT_pct(houses),
                (m, v) -> HouseholdPTSlider.setPTSystemHouses(m, v, houses, this.orderedPTHouses),
                null
        );
    }

    public InputDef createHouseholdInsulationSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_insulation_pct",
                "Woningen met extra isolatie",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> InsulationSlider.houseInsulation_pct(houses),
                (m, v) -> InsulationSlider.setHouseholdInsulation(m, v, houses),
                null
        );
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GridConnection> companies = activeCompanies(em);
        List<InputDef> heatingTypeSliders = createCompanyHeatingTypeSliders(companies);
        inputObjects.addAll(heatingTypeSliders);
        InputDef heatReductionSlider = createCompanyHeatReductionSlider(companies);
        inputObjects.add(heatReductionSlider);
        return inputObjects;
    }

    public List<InputDef> createCompanyHeatingTypeSliders(List<GridConnection> companies) {
        List<InputDef> sliders = new ArrayList<>();
        InputDef gasBurnerSlider = createCompanyGasBurnerSlider(companies);
        sliders.add(gasBurnerSlider);
        InputDef heatPumpSlider = createCompanyHeatPumpSlider(companies);
        sliders.add(heatPumpSlider);
        InputDef hybridHeatPumpSlider = createCompanyHybridHeatPumpSlider(companies);
        sliders.add(hybridHeatPumpSlider);
        InputDef districtHeatingSlider = createCompanyDistrictHeatingSlider(companies);
        sliders.add(districtHeatingSlider);
        return sliders;
    }

    public InputDef createCompanyGasBurnerSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_gas_burner_pct",
                "Bedrijven met gasketel",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(companies, OL_GridConnectionHeatingType.GAS_BURNER),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, companies, this.orderedHeatingCompanies, OL_GridConnectionHeatingType.GAS_BURNER, v),
                m -> HeatingSystemsSliders.heatingTypeRange(companies, OL_GridConnectionHeatingType.GAS_BURNER)
        );
    }
    public InputDef createCompanyHeatPumpSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_heat_pump_pct",
                "Bedrijven met warmtepomp (elektrisch)",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(companies, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, companies, this.orderedHeatingCompanies, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, v),
                m -> HeatingSystemsSliders.heatingTypeRange(companies, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP)
        );
    }
    public InputDef createCompanyHybridHeatPumpSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_hybrid_heatpump_pct",
                "Bedrijven met hybride warmtepomp",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(companies, OL_GridConnectionHeatingType.HYBRID_HEATPUMP),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, companies, this.orderedHeatingCompanies, OL_GridConnectionHeatingType.HYBRID_HEATPUMP, v),
                m -> HeatingSystemsSliders.heatingTypeRange(companies, OL_GridConnectionHeatingType.HYBRID_HEATPUMP)
        );
    }
    public InputDef createCompanyDistrictHeatingSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_district_heating_pct",
                "Bedrijven op warmtenet (HT)",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(companies, OL_GridConnectionHeatingType.DISTRICTHEAT),
                (m, v) -> HeatingSystemsSliders.setHeatingClamped(m, companies, this.orderedHeatingCompanies, OL_GridConnectionHeatingType.DISTRICTHEAT, v),
                m -> HeatingSystemsSliders.heatingTypeRange(companies, OL_GridConnectionHeatingType.DISTRICTHEAT)
        );
    }

    public InputDef createCompanyEBoilerSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_eboiler_pct",
                "Bedrijven met e-boiler",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                null,
                null,
                null,
                null,
                true,
                "Not yet implemented."
        );
    }

    public InputDef createCompanyCustomHeatingTypeSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_custom_heating_pct",
                "Bedrijven met overige warmte (Custom)",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatingSystemsSliders.heatingType_pct(companies, OL_GridConnectionHeatingType.CUSTOM),
                null, // Not sure what to do here yet. This slider is read-only
                m -> HeatingSystemsSliders.heatingTypeRange(companies, OL_GridConnectionHeatingType.CUSTOM)
        );
    }

    public InputDef createCompanyHeatReductionSlider(List<GridConnection> companies) {
        return new InputDef(
                "company_heat_demand_reduction_pct",
                "Besparing warmte (bedrijven)",
                "wm_companies",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HeatReductionIncreaseSlider.heatDemandReduction_pct(companies),
                (m, v) -> HeatReductionIncreaseSlider.setHeatDemandReduction_pct(m, v, companies),
                null
        );
    }

    /// Ordered Collection Builders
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

    private static List<GridConnection> buildOrderedHeatingCompanies(EnergyModel em) {
        List<GridConnection> ordered = new ArrayList<>();
        List<GCUtility> withHP = new ArrayList<>();
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) withHP.add(gc);
            else ordered.add(gc);
        }
        ordered.addAll(withHP);
        return ordered;
    }

    /// Helper Functions
    private static List<GCHouse> activeHouses(EnergyModel em) {
        List<GCHouse> houses = new ArrayList<>();
        for (GCHouse h : em.Houses) if (h.f_isActive()) houses.add(h);
        return houses;
    }

    private static List<GridConnection> activeCompanies(EnergyModel em) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : em.UtilityConnections) if (gc.v_isActive) out.add(gc);
        return out;
    }
}
