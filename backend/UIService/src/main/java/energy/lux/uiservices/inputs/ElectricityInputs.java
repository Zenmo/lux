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

    /** f_initializeElectricityPages' hasHouses / hasCompanies, as conditions the scope answers. */
    static final InputDef.Presence HAS_HOUSES = (m, s) -> !s.allHouses(m).isEmpty();
    static final InputDef.Presence HAS_COMPANIES = (m, s) -> !s.allCompanies(m).isEmpty();

    /** The same condition on every input of a page, since a page is served or not as a whole. */
    static List<InputDef> withPresence(List<InputDef> inputObjects, InputDef.Presence presence) {
        List<InputDef> out = new ArrayList<>(inputObjects.size());
        for (InputDef d : inputObjects) {
            out.add(d.withPresence(presence));
        }
        return out;
    }

    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();

        inputObjects.addAll(createGCProductionAndGridBatteryInputObjects(em));
        // f_initializeElectricityPages' hasHouses / hasCompanies. The gate is a PRESENCE on every input of
        // the page rather than an `if` around its construction: the same catalog answers for the whole area
        // and for an energy hub, so "are there houses" has to be asked of the scope the caller brings, not
        // of the model this happened to be built from.
        inputObjects.addAll(withPresence(createHouseholdInputObjects(em), HAS_HOUSES));
        inputObjects.addAll(withPresence(createCompanyInputObjects(em), HAS_COMPANIES));

        return inputObjects;
    }

    /// InputDef Constructors
    private List<InputDef> createGCProductionAndGridBatteryInputObjects(EnergyModel em) {
        // Each collective slider exists only where the dataset carries the synthetic connection it drives —
        // and WHICH connection that is depends on the scope, since a hub drives its own (SliderScope).
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(createDefaultSolarFieldSlider()
                .withPresence((m, s) -> s.solarSliderGc(m) != null));
        inputObjects.add(createDefaultWindParkSlider()
                .withPresence((m, s) -> s.windSliderGc(m) != null));
        inputObjects.add(createDefaultNeighbourhoodBatterySlider()
                .withPresence((m, s) -> s.batterySliderGc(m) != null));
        inputObjects.add(createGCProductionCurtailmentCheckbox()
                .withPresence((m, s) -> !s.solarAndWindSliderGcs(m).isEmpty()));
        return inputObjects;
    }

    public InputDef createDefaultSolarFieldSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_PV_HA, "Zon op land", "el_collective", 0, 50, 0.1, 0, "ha", InputType.SLIDER, (m, s) -> SolarFieldSlider.capacity_ha(
                        m,
                        s.solarSliderGc(m)
                )
                + SolarFieldSlider.nonSliderSolarFields_ha(
                        m,
                        s.solarSliderGcId(),
                        s.allEnergyProductionSites(m)
                ), (m, v, s) -> SolarFieldSlider.setSolarField_ha(
                m,
                Math.max(
                        0,
                        v - SolarFieldSlider.nonSliderSolarFields_ha(
                                m,
                                s.solarSliderGcId(),
                                s.allEnergyProductionSites(m)
                        )
                ),
                List.of(s.solarSliderGc(m))
        ), (m, s) -> SolarFieldSlider.range_MWh(m, s.solarSliderGc(m), s.allEnergyProductionSites(m)));
    }

    public InputDef createDefaultWindParkSlider() {
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_WIND_MW, "Wind op land", "el_collective", 0, 20, 0.1, 0, 
                "M"
                + "W", InputType.SLIDER, (m, s) -> WindFarmSlider.capacity_MW(s.windSliderGc(m))
                + WindFarmSlider.nonSliderWindFarms_MW(
                        s.windSliderGcId(),
                        s.allEnergyProductionSites(m)
                ), (m, v, s) -> WindFarmSlider.setWindTurbines_MW(
                m,
                Math.max(
                        0,
                        v - WindFarmSlider.nonSliderWindFarms_MW(
                                s.windSliderGcId(),
                                s.allEnergyProductionSites(m)
                        )
                ),
                List.of(s.windSliderGc(m))
        ), (m, s) -> WindFarmSlider.range_MWh(m, s.windSliderGc(m), s.allEnergyProductionSites(m)));
    }

    public InputDef createDefaultNeighbourhoodBatterySlider() {
        return new InputDef(ElectricitySliderIds.GRID_BATTERIES_MWH, "Buurtbatterij capaciteit", "el_collective", 0, 1000, 0.1, 0, 
                "M"
                + "Wh", InputType.SLIDER, (m, s) -> GridBatterySlider.capacity_MWh(s.batterySliderGc(m))
                + GridBatterySlider.nonSliderGridBatteries_MWh(
                        s.batterySliderGcId(),
                        s.allGridBatteries(m)
                ), (m, v, s) -> GridBatterySlider.setGridBatteries_kWh(
                m,
                Math.max(
                        0,
                        v - GridBatterySlider.nonSliderGridBatteries_MWh(
                                s.batterySliderGcId(),
                                s.allGridBatteries(m)
                        )
                ) * 1000.0,
                List.of(s.batterySliderGc(m))
        ), (m, s) -> GridBatterySlider.range_MWh(m, s.batterySliderGc(m), s.allGridBatteries(m)));
    }

    public InputDef createGCProductionCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.GRID_CURTAILMENT, "Curtailment opwek", "el_collective", 0, InputType.CHECKBOX, (m, s) -> CurtailmentCheckbox.curtailmentActive(s.solarAndWindSliderGcs(
                m
        )), (m, v, s) -> CurtailmentCheckbox.setCurtailment(m, v != 0, s.solarAndWindSliderGcs(m)));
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
                (m, s) -> HouseholdPVSlider.housePV_pct(s.activeHouses(m)),
                (m, v, s) -> HouseholdPVSlider.setPVSystemHouses(
                        m,
                        v,
                        s.activeHouses(m),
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
                (m, s) -> HouseholdBatteriesSlider.houseBattery_pct(s.activeHouses(m)),
                (m, v, s) -> HouseholdBatteriesSlider.setHouseholdBatteries(m, v, s.activeHouses(m)),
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
                (m, s) -> HouseholdCookingSlider.houseCooking_pct(s.activeHouses(m)),
                (m, v, s) -> HouseholdCookingSlider.setElectricCooking(m, v, s.activeHouses(m), this.cookingRng),
                null
        );
    }

    public InputDef createHouseholdCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT, "Curtailment opwek", "el_households", 0, InputType.CHECKBOX, (m, s) -> CurtailmentCheckbox.curtailmentActive(s.activeHouses(
                m
        )), (m, v, s) -> CurtailmentCheckbox.setCurtailment(m, v != 0, s.activeHouses(m)));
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
                (m, s) -> ElectricityReductionIncreaseSlider.demandIncrease_pct(s.activeHouses(m)),
                (m, v, s) -> ElectricityReductionIncreaseSlider.setElectricityDemandIncrease_pct(
                        m,
                        v,
                        s.activeHouses(m)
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
                (m, s) -> CompanyPVSlider.companyPV_pct(m, s.activeCompanies(m)),
                (m, v, s) -> CompanyPVSlider.setPVSystemCompanies(
                        m,
                        v,
                        s.activeCompanies(m),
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
                (m, s) -> ElectricityReductionIncreaseSlider.demandSavings_pct(s.activeCompanies(m)),
                (m, v, s) -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(
                        m,
                        v,
                        s.activeCompanies(m)
                ),
                null
        );
    }

    public InputDef createCompanyCurtailmentCheckbox() {
        return new InputDef(ElectricitySliderIds.COMPANY_CURTAILMENT, "Curtailment opwek", "el_companies", 0, InputType.CHECKBOX, (m, s) -> CurtailmentCheckbox.curtailmentActive(s.activeCompanies(
                m
        )), (m, v, s) -> CurtailmentCheckbox.setCurtailment(m, v != 0, s.activeCompanies(m)));
    }
}
