package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CollectiveCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.GridBatterySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.SolarFieldSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.WindFarmSlider;
import energy.lux.uiservices.engineinterfaces.electricity.companies.CompanyCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.companies.CompanyElectricityReductionSlider;
import energy.lux.uiservices.engineinterfaces.electricity.companies.CompanyPVSlider;
import energy.lux.uiservices.engineinterfaces.electricity.households.*;
import energy.lux.uiservices.engineinterfaces.electricity.region.*;
import energy.lux.uiservices.engineinterfaces.flex.RegionEMSRadioButton;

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

    public ElectricityInputs(EnergyModel em) {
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
        inputObjects.add(new RegionHouseholdElectricityReductionSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyElectricityReductionSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionIndustryElectricityReduction().getInputDefWithDescriptions());
        inputObjects.add(new RegionAgricultureElectricityReduction().getInputDefWithDescriptions());
        inputObjects.add(new RegionHouseholdRooftopPVSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyRooftopPVSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionSolarfarmSlider(this.regionRng).getInputDefWithDescriptions());
        inputObjects.add(new RegionWindFarmSmallSlider(this.regionRng).getInputDefWithDescriptions());
        inputObjects.add(new RegionWindFarmMediumSlider(this.regionRng).getInputDefWithDescriptions());
        inputObjects.add(new RegionWindFarmLargeSlider(this.regionRng).getInputDefWithDescriptions());
        inputObjects.add(new RegionGridBatteriesSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCurtailmentCheckBox().getInputDefWithDescriptions());
        inputObjects.add(new RegionEMSRadioButton().getInputDefWithDescriptions());
        return inputObjects;
    }
}
