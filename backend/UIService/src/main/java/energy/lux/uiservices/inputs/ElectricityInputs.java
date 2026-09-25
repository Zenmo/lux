package energy.lux.uiservices.inputs;

import energy.lux.uiservices.inputs.engineinterfaces.electricity.*;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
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
        List<GridConnection> all = em.f_getAllGridConnections();

        inputObjects.addAll(createGCProductionAndGridBatteryInputObjects());
        if (!getHouses(all).isEmpty()) {
            inputObjects.addAll(createHouseholdInputObjects(em));
        }
        if (!getCompanies(all).isEmpty()) {
            inputObjects.addAll(createCompanyInputObjects(em));
        }

        return inputObjects;
    }

    /// InputDef Constructors
    private List<InputDef> createGCProductionAndGridBatteryInputObjects() {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(createDefaultSolarFieldSlider());
        inputObjects.add(createDefaultWindParkSlider());
        inputObjects.add(createDefaultNeighbourhoodBatterySlider());
        inputObjects.add(createGCProductionCurtailmentCheckbox());
        return inputObjects;
    }

    public InputDef createDefaultSolarFieldSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_PV_HA, "Zon op land", "el_collective", 0, 50, 0.1, 0, "ha", InputType.SLIDER, (m, gcs) -> SolarFieldSlider.capacity_ha(
                        m,
                        getSliderSolarFarm(gcs)
                )
                + SolarFieldSlider.nonSliderSolarFields_ha(
                        m,
                        getSliderSolarFarm(gcs),
                        getEnergyProductionSites(gcs)
                ), (m, v, gcs) -> SolarFieldSlider.setSolarField_ha(
                m,
                Math.max(
                        0,
                        v - SolarFieldSlider.nonSliderSolarFields_ha(
                                m,
                                getSliderSolarFarm(gcs),
                                getEnergyProductionSites(gcs)
                        )
                ),
                List.of(getSliderSolarFarm(gcs))
        ), (m, gcs) -> SolarFieldSlider.range_MWh(m, getSliderSolarFarm(gcs), getEnergyProductionSites(gcs)));
    }

    public InputDef createDefaultWindParkSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_WIND_MW, "Wind op land", "el_collective", 0, 20, 0.1, 0, "MW", InputType.SLIDER, (m, gcs) -> WindFarmSlider.capacity_MW(getSliderWindFarm(gcs))
                + WindFarmSlider.nonSliderWindFarms_MW(
                        getSliderWindFarm(gcs),
                        getEnergyProductionSites(gcs)
                ), (m, v, gcs) -> WindFarmSlider.setWindTurbines_MW(
                m,
                Math.max(
                        0,
                        v - WindFarmSlider.nonSliderWindFarms_MW(
                                getSliderWindFarm(gcs),
                                getEnergyProductionSites(gcs)
                        )
                ),
                List.of(getSliderWindFarm(gcs))
        ), (m, gcs) -> WindFarmSlider.range_MWh(m, getSliderWindFarm(gcs), getEnergyProductionSites(gcs)));
    }

    public InputDef createDefaultNeighbourhoodBatterySlider() {
        return new InputDef(ElectricitySliderIds.GRID_BATTERIES_MWH, "Buurtbatterij capaciteit", "el_collective", 0, 1000, 0.1, 0, "MWh", InputType.SLIDER, (m, gcs) -> GridBatterySlider.capacity_MWh(getSliderBattery(gcs))
                + GridBatterySlider.nonSliderGridBatteries_MWh(
                        getSliderBattery(gcs),
                        getGridBatteries(gcs)
                ), (m, v, gcs) -> GridBatterySlider.setGridBatteries_kWh(
                m,
                Math.max(
                        0,
                        v - GridBatterySlider.nonSliderGridBatteries_MWh(
                                getSliderBattery(gcs),
                                getGridBatteries(gcs)
                        )
                ) * 1000.0,
                List.of(getSliderBattery(gcs))
        ), (m, gcs) -> GridBatterySlider.range_MWh(m, getSliderBattery(gcs), getGridBatteries(gcs)));
    }

    public InputDef createGCProductionCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.GRID_CURTAILMENT, "Curtailment opwek", "el_collective", 0, InputType.CHECKBOX, (m, gcs) -> CurtailmentCheckbox.curtailmentActive(getSliderSolarAndWindFarms(gcs)), (m, v, gcs) -> CurtailmentCheckbox.setCurtailment(m, v != 0, getSliderSolarAndWindFarms(gcs)));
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
                (m, gcs) -> HouseholdPVSlider.housePV_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> HouseholdPVSlider.setPVSystemHouses(
                        m,
                        v,
                        getActiveHouses(gcs),
                        m.orderedCollections.orderedPVHouses
                ),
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
                (m, gcs) -> HouseholdBatteriesSlider.houseBattery_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> HouseholdBatteriesSlider.setHouseholdBatteries(m, v, getActiveHouses(gcs)),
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
                (m, gcs) -> HouseholdCookingSlider.houseCooking_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> HouseholdCookingSlider.setElectricCooking(m, v, getActiveHouses(gcs), this.cookingRng),
                null
        );
    }

    public InputDef createHouseholdCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT, "Curtailment opwek", "el_households", 0, InputType.CHECKBOX, (m, gcs) -> CurtailmentCheckbox.curtailmentActive(getActiveHouses(gcs)), (m, v, gcs) -> CurtailmentCheckbox.setCurtailment(m, v != 0, getActiveHouses(gcs)));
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
                (m, gcs) -> ElectricityReductionIncreaseSlider.demandIncrease_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> ElectricityReductionIncreaseSlider.setElectricityDemandIncrease_pct(
                        m,
                        v,
                        getActiveHouses(gcs)
                ),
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
                (m, gcs) -> CompanyPVSlider.companyPV_pct(m, getActiveCompanies(gcs)),
                (m, v, gcs) -> CompanyPVSlider.setPVSystemCompanies(
                        m,
                        v,
                        getActiveCompanies(gcs),
                        m.orderedCollections.orderedPVCompanies
                ),
                null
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
                (m, gcs) -> ElectricityReductionIncreaseSlider.demandSavings_pct(getActiveCompanies(gcs)),
                (m, v, gcs) -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(
                        m,
                        v,
                        getActiveCompanies(gcs)
                ),
                null
        );
    }

    public InputDef createCompanyCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.COMPANY_CURTAILMENT, "Curtailment opwek", "el_companies", 0, InputType.CHECKBOX, (m, gcs) -> CurtailmentCheckbox.curtailmentActive(getActiveCompanies(gcs)), (m, v, gcs) -> CurtailmentCheckbox.setCurtailment(m, v != 0, getActiveCompanies(gcs)));
    }
}
