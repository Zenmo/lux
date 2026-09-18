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
    /// Which connections these inputs address - the whole model, or one energy hub's members.
    private final SliderScope scope;
    // Dedicated seeded RNG for the electric-cooking slider and airco slider
    private static final long COOKING_RNG_SEED = 20240701L;
    private LoaderRandom cookingRng;

    ElectricityInputs(EnergyModel em, SliderScope scope) {
        this.scope = scope;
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
        // f_initializeElectricityPages' hasHouses / hasCompanies, asked of the SCOPE: a group whose
        // connections this set of sliders does not address is not served at all, rather than served as a row
        // of 0 % over an empty denominator. For the main screen that reads "this project has no houses"; for
        // an energy hub, "no house joined this hub".
        if (!this.scope.allHouses(em).isEmpty()) {
            List<InputDef> householdInputs = createHouseholdInputObjects(em);
            inputObjects.addAll(householdInputs);
        }
        if (!this.scope.allCompanies(em).isEmpty()) {
            List<InputDef> companyInputs = createCompanyInputObjects(em);
            inputObjects.addAll(companyInputs);
        }

        return inputObjects;
    }

    /// InputDef Constructors
    private List<InputDef> createGCProductionAndGridBatteryInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        if (this.scope.solarSliderGc(em) != null) {
            InputDef solarSlider = createDefaultSolarFieldSlider();
            inputObjects.add(solarSlider);
        }
        if (this.scope.windSliderGc(em) != null) {
            InputDef windSlider = createDefaultWindParkSlider();
            inputObjects.add(windSlider);
        }
        if (this.scope.batterySliderGc(em) != null) {
            InputDef batterySlider = createDefaultNeighbourhoodBatterySlider();
            inputObjects.add(batterySlider);
        }
        if (!this.scope.solarAndWindSliderGcs(em).isEmpty()) {
            InputDef GCProductionCurtailmentCheckbox = createGCProductionCurtailmentCheckbox();
            inputObjects.add(GCProductionCurtailmentCheckbox);
        }
        return inputObjects;
    }

    public InputDef createDefaultSolarFieldSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_PV_HA, "Zon op land", "el_collective", 0, 50, 0.1, 0, "ha", InputType.SLIDER, m -> SolarFieldSlider.capacity_ha(
                        m,
                        this.scope.solarSliderGc(m)
                )
                + SolarFieldSlider.nonSliderSolarFields_ha(
                        m,
                        this.scope.solarSliderGcId(),
                        this.scope.allEnergyProductionSites(m)
                ), (m, v) -> SolarFieldSlider.setSolarField_ha(
                m,
                Math.max(
                        0,
                        v - SolarFieldSlider.nonSliderSolarFields_ha(
                                m,
                                this.scope.solarSliderGcId(),
                                this.scope.allEnergyProductionSites(m)
                        )
                ),
                List.of(this.scope.solarSliderGc(m))
        ), m -> SolarFieldSlider.range_MWh(m, this.scope.solarSliderGc(m), this.scope.allEnergyProductionSites(m)));
    }

    public InputDef createDefaultWindParkSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_WIND_MW, "Wind op land", "el_collective", 0, 20, 0.1, 0, 
                "M"
                + "W", InputType.SLIDER, m -> WindFarmSlider.capacity_MW(this.scope.windSliderGc(m))
                + WindFarmSlider.nonSliderWindFarms_MW(
                        this.scope.windSliderGcId(),
                        this.scope.allEnergyProductionSites(m)
                ), (m, v) -> WindFarmSlider.setWindTurbines_MW(
                m,
                Math.max(
                        0,
                        v - WindFarmSlider.nonSliderWindFarms_MW(
                                this.scope.windSliderGcId(),
                                this.scope.allEnergyProductionSites(m)
                        )
                ),
                List.of(this.scope.windSliderGc(m))
        ), m -> WindFarmSlider.range_MWh(m, this.scope.windSliderGc(m), this.scope.allEnergyProductionSites(m)));
    }

    public InputDef createDefaultNeighbourhoodBatterySlider() {
        return new InputDef(ElectricitySliderIds.GRID_BATTERIES_MWH, "Buurtbatterij capaciteit", "el_collective", 0, 1000, 0.1, 0, 
                "M"
                + "Wh", InputType.SLIDER, m -> GridBatterySlider.capacity_MWh(this.scope.batterySliderGc(m))
                + GridBatterySlider.nonSliderGridBatteries_MWh(
                        this.scope.batterySliderGcId(),
                        this.scope.allGridBatteries(m)
                ), (m, v) -> GridBatterySlider.setGridBatteries_kWh(
                m,
                Math.max(
                        0,
                        v - GridBatterySlider.nonSliderGridBatteries_MWh(
                                this.scope.batterySliderGcId(),
                                this.scope.allGridBatteries(m)
                        )
                ) * 1000.0,
                List.of(this.scope.batterySliderGc(m))
        ), m -> GridBatterySlider.range_MWh(m, this.scope.batterySliderGc(m), this.scope.allGridBatteries(m)));
    }

    public InputDef createGCProductionCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.GRID_CURTAILMENT, "Curtailment opwek", "el_collective", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(this.scope.solarAndWindSliderGcs(
                m
        )), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, this.scope.solarAndWindSliderGcs(m)));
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
                m -> HouseholdPVSlider.housePV_pct(this.scope.activeHouses(m)),
                (m, v) -> HouseholdPVSlider.setPVSystemHouses(
                        m,
                        v,
                        this.scope.activeHouses(m),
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
                m -> HouseholdBatteriesSlider.houseBattery_pct(this.scope.activeHouses(m)),
                (m, v) -> HouseholdBatteriesSlider.setHouseholdBatteries(m, v, this.scope.activeHouses(m)),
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
                m -> HouseholdCookingSlider.houseCooking_pct(this.scope.activeHouses(m)),
                (m, v) -> HouseholdCookingSlider.setElectricCooking(m, v, this.scope.activeHouses(m), this.cookingRng),
                null
        );
    }

    public InputDef createHouseholdCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT, "Curtailment opwek", "el_households", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(this.scope.activeHouses(
                m
        )), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, this.scope.activeHouses(m)));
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
                m -> ElectricityReductionIncreaseSlider.demandIncrease_pct(this.scope.activeHouses(m)),
                (m, v) -> ElectricityReductionIncreaseSlider.setElectricityDemandIncrease_pct(
                        m,
                        v,
                        this.scope.activeHouses(m)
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
                m -> CompanyPVSlider.companyPV_pct(m, this.scope.activeCompanies(m)),
                (m, v) -> CompanyPVSlider.setPVSystemCompanies(
                        m,
                        v,
                        this.scope.activeCompanies(m),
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
                m -> ElectricityReductionIncreaseSlider.demandSavings_pct(this.scope.activeCompanies(m)),
                (m, v) -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m)
                ),
                null
        );
    }

    public InputDef createCompanyCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.COMPANY_CURTAILMENT, "Curtailment opwek", "el_companies", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(this.scope.activeCompanies(
                m
        )), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, this.scope.activeCompanies(m)));
    }
}
