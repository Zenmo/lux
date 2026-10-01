package energy.lux.uiservices.inputs;

import energy.lux.uiservices.engineinterfaces.electricity.*;
import energy.lux.uiservices.engineinterfaces.flex.RegionEMSRadioButton;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_Sectors;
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
    private static final long REGION_RNG_SEED = 20240701L;
    private LoaderRandom regionRng;

    public ElectricityInputs() {
    }

    public void initialize(EnergyModel em) {
        if (!em.Houses.isEmpty()) {
            this.cookingRng = new LoaderRandom.Seeded(COOKING_RNG_SEED);
        }
        if (!em.Neighborhoods.isEmpty()) {
            this.regionRng = new LoaderRandom.Seeded(REGION_RNG_SEED);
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
        if (!getNeighborhoods(all).isEmpty()) {
            inputObjects.addAll(createRegionInputObjects());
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
                (m, gcs) -> CompanyPVSlider.companiesPV_pct(m, getActiveCompanies(gcs)),
                (m, v, gcs) -> CompanyPVSlider.setCompaniesPV_pct(m, v, getActiveCompanies(gcs)),
                (m, gcs) -> CompanyPVSlider.companiesPVRange_pct(m, getActiveCompanies(gcs))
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

    //Region
    private List<InputDef> createRegionInputObjects() {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(createRegionElectricitySavingsSlider(ElectricitySliderIds.REGION_HOUSEHOLD_ELECTRICITY_SAVINGS_PCT, "Huishoudens", OL_Sectors.HOUSEHOLDS));
        inputObjects.add(createRegionElectricitySavingsSlider(ElectricitySliderIds.REGION_COMPANY_ELECTRICITY_SAVINGS_PCT, "Bedrijven en instanties", OL_Sectors.SERVICES));
        inputObjects.add(createRegionElectricitySavingsSlider(ElectricitySliderIds.REGION_INDUSTRY_ELECTRICITY_SAVINGS_PCT, "Industrie", OL_Sectors.INDUSTRY));
        inputObjects.add(createRegionElectricitySavingsSlider(ElectricitySliderIds.REGION_AGRICULTURE_ELECTRICITY_SAVINGS_PCT, "Agricultuur", OL_Sectors.AGRICULTURE));
        inputObjects.add(createRegionHouseholdRooftopPVSlider());
        inputObjects.add(createRegionCompanyRooftopPVSlider());
        inputObjects.add(createRegionSolarfarmSlider());
        inputObjects.add(createRegionWindfarmSlider(ElectricitySliderIds.REGION_WIND_SMALL_NB, "Klein (15m, 5kW)", 1000, RegionWindfarmSlider.SMALL_SCALE_WIND_POWER_KW));
        inputObjects.add(createRegionWindfarmSlider(ElectricitySliderIds.REGION_WIND_MEDIUM_NB, "Middel (45m, 500kW)", 200, RegionWindfarmSlider.MEDIUM_SCALE_WIND_POWER_KW));
        inputObjects.add(createRegionWindfarmSlider(ElectricitySliderIds.REGION_WIND_LARGE_NB, "Groot (90m, 3.6MW)", 100, RegionWindfarmSlider.LARGE_SCALE_WIND_POWER_KW));
        inputObjects.add(createRegionGridBatteriesSlider());
        inputObjects.add(createRegionCurtailmentCheckBox());
        inputObjects.add(createRegionEMSRadioButton());
        return inputObjects;
    }

    public InputDef createRegionCurtailmentCheckBox() {
        return new InputDef(ElectricitySliderIds.REGION_CURTAILMENT, "Curtailment opwek", "el_region_flex", 0, InputType.CHECKBOX, (m, gcs) -> RegionCurtailmentCheckBox.curtailmentActive(getActiveNeighborhoods(gcs)), (m, v, gcs) -> RegionCurtailmentCheckBox.setCurtailment(m, v != 0, getActiveNeighborhoods(gcs)));
    }

    public InputDef createRegionGridBatteriesSlider() {
        return new InputDef(ElectricitySliderIds.REGION_GRID_BATTERIES_MWH, "Buurtbatterijen", "el_region_flex", 0, 1000, 1, 0, "MWh", InputType.SLIDER, (m, gcs) -> RegionGridBatteriesSlider.gridBatteries_MWh(getActiveNeighborhoods(gcs)), (m, v, gcs) -> RegionGridBatteriesSlider.f_setNBHGridBatteries(m, v * 1000, getActiveNeighborhoods(gcs)), null);
    }

    public InputDef createRegionEMSRadioButton() {
        return new InputDef(ElectricitySliderIds.REGION_EMS, "Sturing", "el_region_flex", RegionEMSRadioButton.SIMPLE, InputType.ENUM, (m, gcs) -> RegionEMSRadioButton.emsOptionIndex(getActiveNeighborhoods(gcs)), (m, v, gcs) -> RegionEMSRadioButton.setEMSFromOptionIndex(m, v, getActiveNeighborhoods(gcs)), RegionEMSRadioButton.EMS_LABELS, List.of(RegionEMSRadioButton.VARYING), RegionEMSRadioButton.WHY_VARYING);
    }

    public InputDef createRegionHouseholdRooftopPVSlider() {
        return new InputDef(ElectricitySliderIds.REGION_HOUSEHOLD_ROOFTOP_PV_PCT, "Zon op dak huishoudens", "el_region_production", 0, 100, 1, 0, "%", InputType.SLIDER, (m, gcs) -> RegionRooftopPVSlider.householdRooftopPV_pct(getActiveNeighborhoods(gcs)), (m, v, gcs) -> RegionRooftopPVSlider.setHouseholdRooftopPV_pct(m, v, getActiveNeighborhoods(gcs)), null);
    }

    public InputDef createRegionCompanyRooftopPVSlider() {
        return new InputDef(ElectricitySliderIds.REGION_COMPANY_ROOFTOP_PV_PCT, "Zon op dak bedrijven", "el_region_production", 0, 100, 1, 0, "%", InputType.SLIDER, (m, gcs) -> RegionRooftopPVSlider.companyRooftopPV_pct(getActiveNeighborhoods(gcs)), (m, v, gcs) -> RegionRooftopPVSlider.setCompanyRooftopPV_pct(m, v, getActiveNeighborhoods(gcs)), null);
    }

    public InputDef createRegionElectricitySavingsSlider(String id, String label, OL_Sectors sector) {
        return new InputDef(id, label, "el_region_savings", 0, 50, 1, 0, "%", InputType.SLIDER, (m, gcs) -> RegionElectricitySavingsSlider.electricitySavings_pct(sector, getActiveNeighborhoods(gcs)), (m, v, gcs) -> RegionElectricitySavingsSlider.setElectricitySavings_pct(m, sector, v, getActiveNeighborhoods(gcs)), null);
    }

    public InputDef createRegionSolarfarmSlider() {
        return new InputDef(ElectricitySliderIds.REGION_SOLARFIELDS_HA, "Zon op land", "el_region_production", 0, 500, 1, 0, "ha", InputType.SLIDER, (m, gcs) -> RegionSolarfarmSlider.additionalSolarfields_ha(m, getActiveNeighborhoods(gcs)), (m, v, gcs) -> RegionSolarfarmSlider.setAdditionalSolarfields_ha(m, v, getActiveNeighborhoods(gcs), this.regionRng), null);
    }

    public InputDef createRegionWindfarmSlider(String id, String label, double max, double ratedPower_kW) {
        return new InputDef(id, label, "el_region_production", 0, max, 1, 0, "", InputType.SLIDER, (m, gcs) -> RegionWindfarmSlider.nbWindturbines(ratedPower_kW, getActiveNeighborhoods(gcs)), (m, v, gcs) -> RegionWindfarmSlider.setWindturbines(m, v, ratedPower_kW, getActiveNeighborhoods(gcs), this.regionRng), null);
    }
}
