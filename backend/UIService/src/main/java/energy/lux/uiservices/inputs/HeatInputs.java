package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.inputs.engineinterfaces.heat.*;
import static energy.lux.uiservices.inputs.GridConnectionGetters.*;
import java.util.ArrayList;
import java.util.List;

public class HeatInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    /// Which connections these inputs address - the whole model, or one energy hub's members.
    private final SliderScope scope;
    private static final long AIRCO_RNG_SEED = 20240701L;
    private LoaderRandom aircoRng;

    HeatInputs(EnergyModel em, SliderScope scope) {
        this.scope = scope;
        if (!em.Houses.isEmpty()) {
            this.aircoRng = new LoaderRandom.Seeded(AIRCO_RNG_SEED);
        }
        this.inputObjects = createDefaultInputObjects(em);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        // The page gate, asked of the SCOPE: a group whose connections this set of sliders does not address
        // is not served at all. For the main screen that reads "this project has no houses"; for an energy
        // hub, "no house joined this hub" (f_initializeElectricityPages' hasHouses / hasCompanies).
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

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<InputDef> heatingTypeSliders = createHouseholdHeatingTypeSliders();
        inputObjects.addAll(heatingTypeSliders);
        InputDef aircoSlider = createHouseholdAircoSlider();
        inputObjects.add(aircoSlider);
        // PT only exists where the project actually parameterises photothermal panels. The effect sizes the heat
        // buffer as ... / p_avgPTPower_kWpm2 (HouseholdPTSlider:85), so at 0 it divides 0 by 0, writes NaN
        // capacities and poisons every total downstream. AnyLogic shows the slider regardless and would produce
        // the same NaN; showing it only where PT is real is a deliberate headless deviation.
        if (em.avgc_data.avgPTPower_kWpm2() > 0) {
            InputDef PTSlider = createHouseholdPTSlider();
            inputObjects.add(PTSlider);
        }
        InputDef insulationSlider = createHouseholdInsulationSlider();
        inputObjects.add(insulationSlider);
        return inputObjects;
    }

    public List<InputDef> createHouseholdHeatingTypeSliders() {
        List<InputDef> sliders = new ArrayList<>();
        InputDef gasBurnerSlider = createHouseholdGasBurnerSlider();
        sliders.add(gasBurnerSlider);
        InputDef heatPumpSlider = createHouseholdHeatPumpSlider();
        sliders.add(heatPumpSlider);
        InputDef hybridHeatPumpSlider = createHouseholdHybridHeatPumpSlider();
        sliders.add(hybridHeatPumpSlider);
        // TODO: Check if these sliders work? Wasn't this a button before in AnyLogic?
        //        InputDef LTDistrictHeatingSlider = createHouseholdLTDistrictHeatingSlider();
        //        sliders.add(LTDistrictHeatingSlider);
        //        InputDef HTDistrictHeatingSlider = createHouseholdHTDistrictHeatingSlider();
        //        sliders.add(HTDistrictHeatingSlider);
        return sliders;
    }

    public InputDef createHouseholdGasBurnerSlider() {
        return new InputDef("household_gas_burner_pct", "Woningen met gasketel", "wm_households", 0, 100, 1, 0, "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                this.scope.activeHouses(m),
                OL_GridConnectionHeatingType.GAS_BURNER
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeHouses(m),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.GAS_BURNER,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeHouses(m),
                OL_GridConnectionHeatingType.GAS_BURNER
        ));
    }

    public InputDef createHouseholdHeatPumpSlider() {
        return new InputDef("household_heat_pump_pct", "Woningen met warmtepomp (elektrisch)", "wm_households", 0, 100, 1, 0, 
                "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                        this.scope.activeHouses(m),
                        OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeHouses(m),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeHouses(m),
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        ));
    }

    public InputDef createHouseholdHybridHeatPumpSlider() {
        return new InputDef("household_hybrid_heatpump_pct", "Woningen met hybride warmtepomp", "wm_households", 0, 100, 1, 0, 
                "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                        this.scope.activeHouses(m),
                        OL_GridConnectionHeatingType.HYBRID_HEATPUMP
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeHouses(m),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeHouses(m),
                OL_GridConnectionHeatingType.HYBRID_HEATPUMP
        ));
    }

    public InputDef createHouseholdLTDistrictHeatingSlider() {
        return new InputDef("household_lt_district_heating", "Woningen op warmtenet (LT)", "wm_households", 0, 100, 1, 0, 
                "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                        this.scope.activeHouses(m),
                        OL_GridConnectionHeatingType.LT_DISTRICTHEAT
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeHouses(m),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.LT_DISTRICTHEAT,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeHouses(m),
                OL_GridConnectionHeatingType.LT_DISTRICTHEAT
        ));
    }

    public InputDef createHouseholdHTDistrictHeatingSlider() {
        return new InputDef("household_ht_district_heating", "Woningen op warmtenet (HT)", "wm_households", 0, 100, 1, 0, 
                "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                        this.scope.activeHouses(m),
                        OL_GridConnectionHeatingType.DISTRICTHEAT
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeHouses(m),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.DISTRICTHEAT,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeHouses(m),
                OL_GridConnectionHeatingType.DISTRICTHEAT
        ));
    }

    public InputDef createHouseholdAircoSlider() {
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
                m -> HouseholdAircoSlider.houseAirco_pct(this.scope.activeHouses(m)),
                (m, v) -> HouseholdAircoSlider.setAircos(m, v, this.scope.activeHouses(m), this.aircoRng),
                null
        );
    }

    public InputDef createHouseholdPTSlider() {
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
                m -> HouseholdPTSlider.housePT_pct(this.scope.activeHouses(m)),
                (m, v) -> HouseholdPTSlider.setPTSystemHouses(
                        m,
                        v,
                        this.scope.activeHouses(m),
                        m.orderedCollections.orderedPTHouses
                ),
                null
        );
    }

    public InputDef createHouseholdInsulationSlider() {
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
                m -> InsulationSlider.houseInsulation_pct(this.scope.activeHouses(m)),
                (m, v) -> InsulationSlider.setHouseholdInsulation(m, v, this.scope.activeHouses(m)),
                null
        );
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<InputDef> heatingTypeSliders = createCompanyHeatingTypeSliders();
        inputObjects.addAll(heatingTypeSliders);
        InputDef heatReductionSlider = createCompanyHeatReductionSlider();
        inputObjects.add(heatReductionSlider);
        return inputObjects;
    }

    public List<InputDef> createCompanyHeatingTypeSliders() {
        List<InputDef> sliders = new ArrayList<>();
        InputDef gasBurnerSlider = createCompanyGasBurnerSlider();
        sliders.add(gasBurnerSlider);
        InputDef heatPumpSlider = createCompanyHeatPumpSlider();
        sliders.add(heatPumpSlider);
        InputDef hybridHeatPumpSlider = createCompanyHybridHeatPumpSlider();
        sliders.add(hybridHeatPumpSlider);
        InputDef districtHeatingSlider = createCompanyDistrictHeatingSlider();
        sliders.add(districtHeatingSlider);
        return sliders;
    }

    public InputDef createCompanyGasBurnerSlider() {
        return new InputDef("company_gas_burner_pct", "Bedrijven met gasketel", "wm_companies", 0, 100, 1, 0, "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                this.scope.activeCompanies(m),
                OL_GridConnectionHeatingType.GAS_BURNER
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeCompanies(m),
                m.orderedCollections.orderedHeatingCompanies,
                OL_GridConnectionHeatingType.GAS_BURNER,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeCompanies(m),
                OL_GridConnectionHeatingType.GAS_BURNER
        ));
    }

    public InputDef createCompanyHeatPumpSlider() {
        return new InputDef("company_heat_pump_pct", "Bedrijven met warmtepomp (elektrisch)", "wm_companies", 0, 100, 1, 0, 
                "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                        this.scope.activeCompanies(m),
                        OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeCompanies(m),
                m.orderedCollections.orderedHeatingCompanies,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeCompanies(m),
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        ));
    }

    public InputDef createCompanyHybridHeatPumpSlider() {
        return new InputDef("company_hybrid_heatpump_pct", "Bedrijven met hybride warmtepomp", "wm_companies", 0, 100, 1, 0, 
                "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                        this.scope.activeCompanies(m),
                        OL_GridConnectionHeatingType.HYBRID_HEATPUMP
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeCompanies(m),
                m.orderedCollections.orderedHeatingCompanies,
                OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeCompanies(m),
                OL_GridConnectionHeatingType.HYBRID_HEATPUMP
        ));
    }

    public InputDef createCompanyDistrictHeatingSlider() {
        return new InputDef("company_district_heating_pct", "Bedrijven op warmtenet (HT)", "wm_companies", 0, 100, 1, 0, 
                "%", InputType.SLIDER, m -> HeatingSystemsSliders.heatingType_pct(
                        this.scope.activeCompanies(m),
                        OL_GridConnectionHeatingType.DISTRICTHEAT
        ), (m, v) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                this.scope.activeCompanies(m),
                m.orderedCollections.orderedHeatingCompanies,
                OL_GridConnectionHeatingType.DISTRICTHEAT,
                v
        ), m -> HeatingSystemsSliders.heatingTypeRange(
                this.scope.activeCompanies(m),
                OL_GridConnectionHeatingType.DISTRICTHEAT
        ));
    }

    public InputDef createCompanyEBoilerSlider() {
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

    public InputDef createCompanyCustomHeatingTypeSlider() {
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
                m -> HeatingSystemsSliders.heatingType_pct(
                        this.scope.activeCompanies(m),
                        OL_GridConnectionHeatingType.CUSTOM
                ),
                // Not sure what to do here yet. This slider is read-only
                null,
                m -> HeatingSystemsSliders.heatingTypeRange(
                        this.scope.activeCompanies(m),
                        OL_GridConnectionHeatingType.CUSTOM
                )
        );
    }

    public InputDef createCompanyHeatReductionSlider() {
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
                m -> HeatReductionIncreaseSlider.heatDemandReduction_pct(this.scope.activeCompanies(m)),
                (m, v) -> HeatReductionIncreaseSlider.setHeatDemandReduction_pct(m, v, this.scope.activeCompanies(m)),
                null
        );
    }
}
