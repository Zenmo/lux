package energy.lux.uiservices.inputs;

import energy.lux.uiservices.inputs.engineinterfaces.electricity.*;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;

import static energy.lux.uiservices.inputs.GridConnectionGetters.*;
import java.util.ArrayList;
import java.util.List;

public class ElectricityInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    // Dedicated seeded RNG for the electric-cooking slider and airco slider
    private static final long COOKING_RNG_SEED = 20240701L;
    private LoaderRandom cookingRng;

    ElectricityInputs(EnergyModel em) {
        if (!em.Houses.isEmpty()) {
            this.cookingRng = new LoaderRandom.Seeded(COOKING_RNG_SEED);
        }
        this.inputObjects = createDefaultInputObjects(em);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();

        List<InputDef> GCProductionAndGridBatterySliders = createGCProductionAndGridBatteryInputObjects(em);
        inputObjects.addAll(GCProductionAndGridBatterySliders);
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

    /// InputDef Constructors
    private List<InputDef> createGCProductionAndGridBatteryInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        if (getSolarFarmSliderGC(em) != null) {
            InputDef solarSlider = createDefaultSolarFieldSlider();
            inputObjects.add(solarSlider);
        }
        if (getWindFarmSliderGC(em) != null) {
            InputDef windSlider = createDefaultWindParkSlider();
            inputObjects.add(windSlider);
        }
        if (getBatterySliderGC(em) != null) {
            InputDef batterySlider = createDefaultNeighbourhoodBatterySlider();
            inputObjects.add(batterySlider);
        }
        if (!getSolarAndWindFarmSliderGCs(em).isEmpty()) {
            InputDef GCProductionCurtailmentCheckbox = createGCProductionCurtailmentCheckbox();
            inputObjects.add(GCProductionCurtailmentCheckbox);
        }
        return inputObjects;
    }

    public InputDef createDefaultSolarFieldSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_PV_HA, "Zon op land", "el_collective", 0, 50, 0.1, 0, "ha", InputType.SLIDER, m -> SolarFieldSlider.capacity_ha(
                        m,
                        getSolarFarmSliderGC(m)
                )
                + SolarFieldSlider.nonSliderSolarFields_ha(m, MAIN_SOLAR_SLIDER_GC_ID), (m, v) -> SolarFieldSlider.setSolarField_ha(
                        m,
                        Math.max(0, v - SolarFieldSlider.nonSliderSolarFields_ha(m, MAIN_SOLAR_SLIDER_GC_ID)),
                        List.of(getSolarFarmSliderGC(m))
        ), m -> SolarFieldSlider.range_MWh(m, getSolarFarmSliderGC(m)));
    }

    public InputDef createDefaultWindParkSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_WIND_MW, "Wind op land", "el_collective", 0, 20, 0.1, 0, "MW", InputType.SLIDER, m -> WindFarmSlider.capacity_MW(
                        getWindFarmSliderGC(m)
                )
                + WindFarmSlider.nonSliderWindFarms_MW(m, MAIN_WIND_SLIDER_GC_ID), (m, v) -> WindFarmSlider.setWindTurbines_MW(
                        m,
                        Math.max(0, v - WindFarmSlider.nonSliderWindFarms_MW(m, MAIN_WIND_SLIDER_GC_ID)),
                        List.of(getWindFarmSliderGC(m))
        ), m -> WindFarmSlider.range_MWh(m, getWindFarmSliderGC(m)));
    }

    public InputDef createDefaultNeighbourhoodBatterySlider() {
        return new InputDef(ElectricitySliderIds.GRID_BATTERIES_MWH, "Buurtbatterij capaciteit", "el_collective", 0, 1000, 0.1, 0, "MWh", InputType.SLIDER, m -> GridBatterySlider.capacity_MWh(
                        getBatterySliderGC(m)
                )
                + GridBatterySlider.nonSliderGridBatteries_MWh(m, MAIN_BATTERY_SLIDER_GC_ID), (m, v) -> GridBatterySlider.setGridBatteries_kWh(
                        m,
                        Math.max(0, v - GridBatterySlider.nonSliderGridBatteries_MWh(m, MAIN_BATTERY_SLIDER_GC_ID)) * 1000.0,
                        List.of(getBatterySliderGC(m))
        ), m -> GridBatterySlider.range_MWh(m, getBatterySliderGC(m)));
    }

    public InputDef createGCProductionCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.GRID_CURTAILMENT, "Curtailment opwek", "el_collective", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(
                getSolarAndWindFarmSliderGCs(m)
        ), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, getSolarAndWindFarmSliderGCs(m)));
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        InputDef PVSlider = createHouseholdPVSlider();
        inputObjects.add(PVSlider);
        InputDef batterySlider = createHouseholdBatteriesSlider();
        inputObjects.add(batterySlider);
        InputDef cookingSlider = createHouseholdCookingSlider();
        inputObjects.add(cookingSlider);
        InputDef curtailmentCheckbox = createHouseholdCurtailmentCheckbox();
        inputObjects.add(curtailmentCheckbox);
        InputDef demandIncreaseSlider = createHouseholdDemandIncreaseSlider();
        inputObjects.add(demandIncreaseSlider);
        return inputObjects;
    }

    public InputDef createHouseholdPVSlider() {
        return new InputDef(
                ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT,
                "Huizen met PV",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HouseholdPVSlider.housePV_pct(getActiveHouses(m)),
                (m, v) -> HouseholdPVSlider.setPVSystemHouses(m, v, getActiveHouses(m), m.orderedCollections.orderedPVHouses),
                null
        );
    }

    public InputDef createHouseholdBatteriesSlider() {
        return new InputDef(
                ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT,
                "Welke een batterij hebben",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HouseholdBatteriesSlider.houseBattery_pct(getActiveHouses(m)),
                (m, v) -> HouseholdBatteriesSlider.setHouseholdBatteries(m, v, getActiveHouses(m)),
                null
        );
    }

    public InputDef createHouseholdCookingSlider() {
        return new InputDef(
                ElectricitySliderIds.HOUSEHOLD_ELECTRIC_COOKING_PCT,
                "Huizen met elektrisch koken",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HouseholdCookingSlider.houseCooking_pct(getActiveHouses(m)),
                (m, v) -> HouseholdCookingSlider.setElectricCooking(m, v, getActiveHouses(m), this.cookingRng),
                null
        );
    }

    public InputDef createHouseholdCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT, "Curtailment opwek", "el_households", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(
                getActiveHouses(m)
        ), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, getActiveHouses(m)));
    }

    public InputDef createHouseholdDemandIncreaseSlider() {
        return new InputDef(
                ElectricitySliderIds.HOUSEHOLD_DEMAND_INCREASE_PCT,
                "Groei elektriciteitsverbruik",
                "el_households",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> ElectricityReductionIncreaseSlider.demandIncrease_pct(getActiveHouses(m)),
                (m, v) -> ElectricityReductionIncreaseSlider.setElectricityDemandIncrease_pct(m, v, getActiveHouses(m)),
                null
        );
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        InputDef solarSlider = createCompanyPVSlider();
        inputObjects.add(solarSlider);
        InputDef demandReductionSlider = createCompanyDemandReductionSlider();
        inputObjects.add(demandReductionSlider);
        InputDef curtailmentCheckbox = createCompanyCurtailmentCheckbox();
        inputObjects.add(curtailmentCheckbox);
        return inputObjects;
    }

    public InputDef createCompanyPVSlider() {
        return new InputDef(
                ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT,
                "Bedrijven met PV op dak",
                "el_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> CompanyPVSlider.companiesPV_pct(m, getActiveCompanies(m)),
                (m, v) -> CompanyPVSlider.setCompaniesPV_pct(m, v, getActiveCompanies(m)),
                m -> CompanyPVSlider.companiesPVRange_pct(m, getActiveCompanies(m))
        );
    }

    public InputDef createCompanyDemandReductionSlider() {
        return new InputDef(
                ElectricitySliderIds.COMPANY_DEMAND_REDUCTION_PCT,
                "Besparing elektriciteitsverbruik",
                "el_companies",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> ElectricityReductionIncreaseSlider.demandSavings_pct(getActiveCompanies(m)),
                (m, v) -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(m, v, getActiveCompanies(m)),
                null
        );
    }

    public InputDef createCompanyCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.COMPANY_CURTAILMENT, "Curtailment opwek", "el_companies", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(
                getActiveCompanies(m)
        ), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, getActiveCompanies(m)));
    }
}
