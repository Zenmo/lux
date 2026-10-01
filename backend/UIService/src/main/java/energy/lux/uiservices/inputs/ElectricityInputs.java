package energy.lux.uiservices.inputs;

import energy.lux.uiservices.engineinterfaces.electricity.*;
import energy.lux.uiservices.engineinterfaces.flex.RegionEMSRadioButton;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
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

    ElectricityInputs(EnergyModel em) {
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

    private List<InputDef> createGCProductionAndGridBatteryInputObjects() {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(new SolarFieldSlider().getInputDefWithDescriptions());
        inputObjects.add(new WindFarmSlider().getInputDefWithDescriptions());
        inputObjects.add(new GridBatterySlider().getInputDefWithDescriptions());
        inputObjects.add(new CollectiveCurtailmentCheckbox().getInputDefWithDescriptions());
        return inputObjects;
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(new HouseholdPVSlider().getInputDefWithDescriptions());
        inputObjects.add(new HouseholdBatteriesSlider().getInputDefWithDescriptions());
        inputObjects.add(new HouseholdCookingSlider(this.cookingRng).getInputDefWithDescriptions());
        inputObjects.add(new HouseholdCurtailmentCheckbox().getInputDefWithDescriptions());
        inputObjects.add(new HouseholdElectricityIncreaseSlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(new CompanyPVSlider().getInputDefWithDescriptions());
        inputObjects.add(new CompanyElectricityReductionSlider().getInputDefWithDescriptions());
        inputObjects.add(new CompanyCurtailmentCheckbox().getInputDefWithDescriptions());
        return inputObjects;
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
