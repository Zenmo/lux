package energy.lux.uiservices.inputs;

import energy.lux.uiservices.inputs.engineinterfaces.electricity.*;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import java.util.ArrayList;
import java.util.List;

public class ElectricityInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    /// Which connections these inputs address — the whole model, or one energy hub's members.
    private final SliderScope scope;
    /// Ordered Lists for Input Consistency. Mutated in place by the effects. TODO: Also some things are seeded instead now?
    // houses-without-PV first, then houses-with-PV.
    private List<GCHouse> orderedPVHouses;
    private List<GCUtility> orderedPVCompanies;
    // Dedicated seeded RNG for the electric-cooking slider and airco slider
    private static final long COOKING_RNG_SEED = 20240701L;
    private LoaderRandom cookingRng;

    ElectricityInputs(EnergyModel em, SliderScope scope) {
        this.scope = scope;
        // Ordered Collections must be created before the Input Objects!
        createOrderedCollections(em);
        this.inputObjects = createDefaultInputObjects(em);
    }

    /**
     * A second set of inputs over a narrower {@code scope}, SHARING {@code orderingSource}'s ordered
     * collections and seeded streams.
     *
     * <p>Sharing is the point, not an optimisation. In the source the ordered collections live once, on
     * {@code zero_Interface} ({@code c_orderedPVSystemsHouses} and friends), and every effect intersects them
     * with the tab's own connection list:
     * {@code c_orderedPVSystemsHouses.stream().filter(gcList::contains)}. So the hub's tabs and the main
     * screen's tabs take houses in the same order — they only disagree about which houses they may take. A
     * second, independent ordering would silently change which house gets the next PV system depending on
     * which screen asked.
     */
    ElectricityInputs(EnergyModel em, SliderScope scope, ElectricityInputs orderingSource) {
        this.scope = scope;
        this.orderedPVHouses = orderingSource.orderedPVHouses;
        this.orderedPVCompanies = orderingSource.orderedPVCompanies;
        this.cookingRng = orderingSource.cookingRng;
        this.inputObjects = createDefaultInputObjects(em);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    /**
     * The orderings are MODEL-WIDE, never scope-wide — see the sharing constructor above for why. They are
     * gated on the model's own populations for that reason.
     */
    public void createOrderedCollections(EnergyModel em) {
        if (!em.Houses.isEmpty()) {
            this.orderedPVHouses = buildOrderedPVHouses(em);
            this.cookingRng = new LoaderRandom.Seeded(COOKING_RNG_SEED);
        }
        if (!em.UtilityConnections.isEmpty()) {
            this.orderedPVCompanies = buildOrderedPVCompanies(em);
        }
    }

    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();

        List<InputDef> GCProductionAndGridBatterySliders = createGCProductionAndGridBatteryInputObjects(em);
        inputObjects.addAll(GCProductionAndGridBatterySliders);
        // f_initializeElectricityPages' hasHouses / hasCompanies: a page whose connections are not in scope is
        // not served at all, rather than served as a row of 0 % over an empty denominator. For the main screen
        // that is "this project has no houses"; for an energy hub it is "no house joined this hub".
        if (!this.scope.houses().isEmpty()) {
            List<InputDef> householdInputs = createHouseholdInputObjects(em);
            inputObjects.addAll(householdInputs);
        }
        if (!this.scope.utilityConnections().isEmpty()) {
            List<InputDef> companyInputs = createCompanyInputObjects(em);
            inputObjects.addAll(companyInputs);
        }

        return inputObjects;
    }

    /// InputDef Constructors
    private List<InputDef> createGCProductionAndGridBatteryInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        GCEnergyProduction solar = (GCEnergyProduction) this.scope.solarSliderConnection();
        GCEnergyProduction wind = (GCEnergyProduction) this.scope.windSliderConnection();
        GCGridBattery battery = (GCGridBattery) this.scope.batterySliderConnection();
        if (solar != null) {
            InputDef solarSlider = createDefaultSolarFieldSlider(solar);
            inputObjects.add(solarSlider);
        }
        if (wind != null) {
            InputDef windSlider = createDefaultWindParkSlider(wind);
            inputObjects.add(windSlider);
        }
        if (battery != null) {
            InputDef batterySlider = createDefaultNeighbourhoodBatterySlider(battery);
            inputObjects.add(batterySlider);
        }
        List<GCEnergyProduction> productionSliderGCs = new ArrayList<>();
        if (solar != null) {
            productionSliderGCs.add(solar);
        }
        if (wind != null) {
            productionSliderGCs.add(wind);
        }
        if (!productionSliderGCs.isEmpty()) {
            InputDef GCProductionCurtailmentCheckbox = createGCProductionCurtailmentCheckbox(productionSliderGCs);
            inputObjects.add(GCProductionCurtailmentCheckbox);
        }
        return inputObjects;
    }

    public InputDef createDefaultSolarFieldSlider(GCEnergyProduction solar) {
        List<GCEnergyProduction> productionSites = this.scope.productionSites();
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_PV_HA, "Zon op land", "el_collective", 0, 50, 0.1, 0, "ha", InputType.SLIDER, m -> SolarFieldSlider.capacity_ha(
                        m,
                        solar
                )
                + SolarFieldSlider.nonSliderSolarFields_ha(m, solar.p_gridConnectionID, productionSites), (m, v) -> SolarFieldSlider.setSolarField_ha(
                        m,
                        Math.max(
                                0,
                                v - SolarFieldSlider.nonSliderSolarFields_ha(
                                        m,
                                        solar.p_gridConnectionID,
                                        productionSites
                                )
                        ),
                        List.of(solar)
        ), m -> SolarFieldSlider.range_MWh(m, solar, productionSites));
    }

    public InputDef createDefaultWindParkSlider(GCEnergyProduction wind) {
        List<GCEnergyProduction> productionSites = this.scope.productionSites();
        return new InputDef(ElectricitySliderIds.LARGE_SCALE_WIND_MW, "Wind op land", "el_collective", 0, 20, 0.1, 0, 
                "M"
                + "W", InputType.SLIDER, m -> WindFarmSlider.capacity_MW(wind)
                + WindFarmSlider.nonSliderWindFarms_MW(wind.p_gridConnectionID, productionSites), (m, v) -> WindFarmSlider.setWindTurbines_MW(
                        m,
                        Math.max(0, v - WindFarmSlider.nonSliderWindFarms_MW(wind.p_gridConnectionID, productionSites)),
                        List.of(wind)
        ), m -> WindFarmSlider.range_MWh(m, wind, productionSites));
    }

    public InputDef createDefaultNeighbourhoodBatterySlider(GCGridBattery battery) {
        List<GCGridBattery> gridBatteries = this.scope.gridBatteries();
        return new InputDef(ElectricitySliderIds.GRID_BATTERIES_MWH, "Buurtbatterij capaciteit", "el_collective", 0, 1000, 0.1, 0, 
                "M"
                + "Wh", InputType.SLIDER, m -> GridBatterySlider.capacity_MWh(battery)
                + GridBatterySlider.nonSliderGridBatteries_MWh(battery.p_gridConnectionID, gridBatteries), (m, v) -> GridBatterySlider.setGridBatteries_kWh(
                        m,
                        Math.max(
                                0,
                                v - GridBatterySlider.nonSliderGridBatteries_MWh(
                                        battery.p_gridConnectionID,
                                        gridBatteries
                                )
                        ) * 1000.0,
                        List.of(battery)
        ), m -> GridBatterySlider.range_MWh(m, battery, gridBatteries));
    }

    public InputDef createGCProductionCurtailmentCheckbox(List<GCEnergyProduction> productionSites) {
        return new InputDef(ElectricitySliderIds.GRID_CURTAILMENT, "Curtailment opwek", "el_collective", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(
                productionSites
        ), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, productionSites));
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GCHouse> houses = this.scope.activeHouses();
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
                ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT,
                "Huizen met PV",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HouseholdPVSlider.housePV_pct(houses),
                (m, v) -> HouseholdPVSlider.setPVSystemHouses(m, v, houses, this.orderedPVHouses),
                null
        );
    }

    public InputDef createHouseholdBatteriesSlider(List<GCHouse> houses) {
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
                m -> HouseholdBatteriesSlider.houseBattery_pct(houses),
                (m, v) -> HouseholdBatteriesSlider.setHouseholdBatteries(m, v, houses),
                null
        );
    }

    public InputDef createHouseholdCookingSlider(List<GCHouse> houses) {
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
                m -> HouseholdCookingSlider.houseCooking_pct(houses),
                (m, v) -> HouseholdCookingSlider.setElectricCooking(m, v, houses, this.cookingRng),
                null
        );
    }

    public InputDef createHouseholdCurtailmentCheckbox(List<GCHouse> houses) {
        return new InputDef(ElectricitySliderIds.HOUSEHOLD_CURTAILMENT, "Curtailment opwek", "el_households", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(
                houses
        ), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, houses));
    }

    public InputDef createHouseholdDemandIncreaseSlider(List<GCHouse> houses) {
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
                m -> ElectricityReductionIncreaseSlider.demandIncrease_pct(houses),
                (m, v) -> ElectricityReductionIncreaseSlider.setElectricityDemandIncrease_pct(m, v, houses),
                null
        );
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GridConnection> companies = this.scope.activeCompanies();
        InputDef solarSlider = createCompanyPVSlider(companies);
        inputObjects.add(solarSlider);
        InputDef demandReductionSlider = createCompanyDemandReductionSlider(companies);
        inputObjects.add(demandReductionSlider);
        InputDef curtailmentCheckbox = createCompanyCurtailmentCheckbox(companies);
        inputObjects.add(curtailmentCheckbox);
        return inputObjects;
    }

    public InputDef createCompanyPVSlider(List<GridConnection> companies) {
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
                m -> CompanyPVSlider.companyPV_pct(m, companies),
                (m, v) -> CompanyPVSlider.setPVSystemCompanies(m, v, companies, this.orderedPVCompanies),
                null
        );
    }

    public InputDef createCompanyDemandReductionSlider(List<GridConnection> companies) {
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
                m -> ElectricityReductionIncreaseSlider.demandSavings_pct(companies),
                (m, v) -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(m, v, companies),
                null
        );
    }

    public InputDef createCompanyCurtailmentCheckbox(List<GridConnection> companies) {
        return new InputDef(ElectricitySliderIds.COMPANY_CURTAILMENT, "Curtailment opwek", "el_companies", 0, InputType.CHECKBOX, m -> CurtailmentCheckbox.curtailmentActive(
                companies
        ), (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, companies));
    }

    /// Methods for Ordered Collections
    private static List<GCHouse> buildOrderedPVHouses(EnergyModel em) {
        List<GCHouse> houses = new ArrayList<>(em.Houses);
        List<GCHouse> housesWithoutPV = houses
            .stream()
            .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ))
            .toList();
        List<GCHouse> housesWithPV = new ArrayList<>(houses);
        housesWithPV.removeAll(housesWithoutPV);
        List<GCHouse> ordered = new ArrayList<>(housesWithoutPV);
        ordered.addAll(housesWithPV);
        return ordered;
    }

    private static List<GCUtility> buildOrderedPVCompanies(EnergyModel em) {
        List<GCUtility> companies = new ArrayList<>(em.UtilityConnections);
        List<GCUtility> without = companies
            .stream()
            .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ))
            .toList();
        List<GCUtility> withPV = companies
            .stream()
            .filter(gc -> gc.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ))
            .toList();
        List<GCUtility> detailed =
                withPV
            .stream()
            .filter(gc -> gc.p_owner != null && gc.p_owner.p_detailedCompany)
            .toList();
        List<GCUtility> generic = new ArrayList<>(withPV);
        generic.removeAll(detailed);
        List<GCUtility> ordered = new ArrayList<>(without);
        ordered.addAll(generic);
        ordered.addAll(detailed);
        return ordered;
    }
}
