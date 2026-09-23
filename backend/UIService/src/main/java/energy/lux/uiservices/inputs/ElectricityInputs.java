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
        // WHICH inputs a project serves is settled here, once, against the loaded model — narrowing the
        // connections to an energy hub later changes what they read, never how many of them there are.
        List<GridConnection> all = GridConnectionScopes.wholeModelConnections(em);

        inputObjects.addAll(createGCProductionAndGridBatteryInputObjects(all));
        // f_initializeElectricityPages' hasHouses / hasCompanies: a project without houses has nothing for
        // the household inputs to read or change, and their ordered collections were never built.
        if (!houses(all).isEmpty()) {
            inputObjects.addAll(createHouseholdInputObjects(em));
        }
        if (!companies(all).isEmpty()) {
            inputObjects.addAll(createCompanyInputObjects(em));
        }

        return inputObjects;
    }

    /// InputDef Constructors
    private List<InputDef> createGCProductionAndGridBatteryInputObjects(List<GridConnection> all) {
        // Each collective slider exists only where the DATASET carries the synthetic connection it drives —
        // the loader only makes them for some projects (energy.lux.loader.SliderGCBuilder). Which connection
        // a given screen then drives is a read-time question the filters answer over the connections handed
        // in, and one they may answer with nothing: see asList below.
        List<InputDef> inputObjects = new ArrayList<>();
        if (sliderSolarFarm(all) != null) {
            inputObjects.add(createDefaultSolarFieldSlider());
        }
        if (sliderWindFarm(all) != null) {
            inputObjects.add(createDefaultWindParkSlider());
        }
        if (sliderBattery(all) != null) {
            inputObjects.add(createDefaultNeighbourhoodBatterySlider());
        }
        if (!sliderSolarAndWindFarms(all).isEmpty()) {
            inputObjects.add(createGCProductionCurtailmentCheckbox());
        }
        return inputObjects;
    }

    /**
     * The collective connection as a list for the effect to walk — EMPTY when the connections handed in
     * carry none.
     *
     * <p>A dataset can have the main screen's {@code Main *} connections without the hub's
     * {@code EnergyHub *} ones, so a slider the project serves may still find nothing to drive once the
     * connections narrow to a hub. It then reads 0 and writes nothing, rather than the row disappearing.
     */
    private static <T extends GridConnection> List<T> asList(T gridConnection) {
        return gridConnection == null ? List.of() : List.of(gridConnection);
    }

    public InputDef createDefaultSolarFieldSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_PV_HA, "Zon op land", "el_collective", 0, 50, 0.1, 0, "ha", InputType.SLIDER, (m, gcs) -> SolarFieldSlider.capacity_ha(
                        m,
                        sliderSolarFarm(gcs)
                )
                + SolarFieldSlider.nonSliderSolarFields_ha(
                        m,
                        sliderSolarFarm(gcs),
                        energyProductionSites(gcs)
                ), (m, v, gcs) -> SolarFieldSlider.setSolarField_ha(
                m,
                Math.max(
                        0,
                        v - SolarFieldSlider.nonSliderSolarFields_ha(
                                m,
                                sliderSolarFarm(gcs),
                                energyProductionSites(gcs)
                        )
                ),
                asList(sliderSolarFarm(gcs))
        ), (m, gcs) -> SolarFieldSlider.range_MWh(m, sliderSolarFarm(gcs), energyProductionSites(gcs)));
    }

    public InputDef createDefaultWindParkSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_WIND_MW, "Wind op land", "el_collective", 0, 20, 0.1, 0, "MW", InputType.SLIDER, (m, gcs) -> WindFarmSlider.capacity_MW(sliderWindFarm(gcs))
                + WindFarmSlider.nonSliderWindFarms_MW(
                        sliderWindFarm(gcs),
                        energyProductionSites(gcs)
                ), (m, v, gcs) -> WindFarmSlider.setWindTurbines_MW(
                m,
                Math.max(
                        0,
                        v - WindFarmSlider.nonSliderWindFarms_MW(
                                sliderWindFarm(gcs),
                                energyProductionSites(gcs)
                        )
                ),
                asList(sliderWindFarm(gcs))
        ), (m, gcs) -> WindFarmSlider.range_MWh(m, sliderWindFarm(gcs), energyProductionSites(gcs)));
    }

    public InputDef createDefaultNeighbourhoodBatterySlider() {
        return new InputDef(ElectricitySliderIds.GRID_BATTERIES_MWH, "Buurtbatterij capaciteit", "el_collective", 0, 1000, 0.1, 0, "MWh", InputType.SLIDER, (m, gcs) -> GridBatterySlider.capacity_MWh(sliderBattery(gcs))
                + GridBatterySlider.nonSliderGridBatteries_MWh(
                        sliderBattery(gcs),
                        gridBatteries(gcs)
                ), (m, v, gcs) -> GridBatterySlider.setGridBatteries_kWh(
                m,
                Math.max(
                        0,
                        v - GridBatterySlider.nonSliderGridBatteries_MWh(
                                sliderBattery(gcs),
                                gridBatteries(gcs)
                        )
                ) * 1000.0,
                asList(sliderBattery(gcs))
        ), (m, gcs) -> GridBatterySlider.range_MWh(m, sliderBattery(gcs), gridBatteries(gcs)));
    }

    public InputDef createGCProductionCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.GRID_CURTAILMENT, "Curtailment opwek", "el_collective", 0, InputType.CHECKBOX, (m, gcs) -> CurtailmentCheckbox.curtailmentActive(sliderSolarAndWindFarms(gcs)), (m, v, gcs) -> CurtailmentCheckbox.setCurtailment(m, v != 0, sliderSolarAndWindFarms(gcs)));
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
                (m, gcs) -> HouseholdPVSlider.housePV_pct(activeHouses(gcs)),
                (m, v, gcs) -> HouseholdPVSlider.setPVSystemHouses(
                        m,
                        v,
                        activeHouses(gcs),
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
                (m, gcs) -> HouseholdBatteriesSlider.houseBattery_pct(activeHouses(gcs)),
                (m, v, gcs) -> HouseholdBatteriesSlider.setHouseholdBatteries(m, v, activeHouses(gcs)),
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
                (m, gcs) -> HouseholdCookingSlider.houseCooking_pct(activeHouses(gcs)),
                (m, v, gcs) -> HouseholdCookingSlider.setElectricCooking(m, v, activeHouses(gcs), this.cookingRng),
                null
        );
    }

    public InputDef createHouseholdCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT, "Curtailment opwek", "el_households", 0, InputType.CHECKBOX, (m, gcs) -> CurtailmentCheckbox.curtailmentActive(activeHouses(gcs)), (m, v, gcs) -> CurtailmentCheckbox.setCurtailment(m, v != 0, activeHouses(gcs)));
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
                (m, gcs) -> ElectricityReductionIncreaseSlider.demandIncrease_pct(activeHouses(gcs)),
                (m, v, gcs) -> ElectricityReductionIncreaseSlider.setElectricityDemandIncrease_pct(
                        m,
                        v,
                        activeHouses(gcs)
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
                (m, gcs) -> CompanyPVSlider.companyPV_pct(m, activeCompanies(gcs)),
                (m, v, gcs) -> CompanyPVSlider.setPVSystemCompanies(
                        m,
                        v,
                        activeCompanies(gcs),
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
                (m, gcs) -> ElectricityReductionIncreaseSlider.demandSavings_pct(activeCompanies(gcs)),
                (m, v, gcs) -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(
                        m,
                        v,
                        activeCompanies(gcs)
                ),
                null
        );
    }

    public InputDef createCompanyCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.COMPANY_CURTAILMENT, "Curtailment opwek", "el_companies", 0, InputType.CHECKBOX, (m, gcs) -> CurtailmentCheckbox.curtailmentActive(activeCompanies(gcs)), (m, v, gcs) -> CurtailmentCheckbox.setCurtailment(m, v != 0, activeCompanies(gcs)));
    }
}
