package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CollectiveCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcRemoveAllButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcRemoveButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.GridBatterySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.SolarFieldSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.WindFarmSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.CustomBatteryAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings.CustomBatteryOperationModeDropdown;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings.CustomBatteryPowerSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings.CustomBatteryStorageSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmFeedinCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmOrientationDropdown;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.CustomWindfarmAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings.CustomWindfarmCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings.CustomWindfarmCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings.CustomWindfarmFeedinCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.companies.CompanyCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.companies.CompanyElectricityReductionSlider;
import energy.lux.uiservices.engineinterfaces.electricity.companies.CompanyPVSlider;
import energy.lux.uiservices.engineinterfaces.electricity.households.*;
import energy.lux.uiservices.engineinterfaces.electricity.region.*;
import energy.lux.uiservices.engineinterfaces.flex.RegionEMSRadioButton;

import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
import java.util.ArrayList;
import java.util.List;

public class ElectricityInputsFactory {
    private static final long COOKING_RNG_SEED = 20240701L;
    private static final long REGION_RNG_SEED = 20240701L;

    public ElectricityInputs create(EnergyModel em) {
        // Created per call: the factory is reused across sessions, the RNGs must not be.
        LoaderRandom cookingRng = em.Houses.isEmpty() ? null : new LoaderRandom.Seeded(COOKING_RNG_SEED);
        LoaderRandom regionRng = em.Neighborhoods.isEmpty() ? null : new LoaderRandom.Seeded(REGION_RNG_SEED);
        List<GridConnection> all = em.f_getAllGridConnections();

        List<InputDefDefault> inputObjects = new ArrayList<>(createCollectiveInputObjects());
        if (!getHouses(all).isEmpty()) {
            inputObjects.addAll(createHouseholdInputObjects(cookingRng));
        }
        if (!getCompanies(all).isEmpty()) {
            inputObjects.addAll(createCompanyInputObjects());
        }
        if (!getNeighborhoods(all).isEmpty()) {
            inputObjects.addAll(createRegionInputObjects(regionRng));
        }
        return new ElectricityInputs(inputObjects, createCustomGcInputObjects());
    }

    protected List<InputDefDefault> createCollectiveInputObjects() {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new SolarFieldSlider().getInputDefWithDescriptions());
        inputObjects.add(new WindFarmSlider().getInputDefWithDescriptions());
        inputObjects.add(new GridBatterySlider().getInputDefWithDescriptions());
        inputObjects.add(new CollectiveCurtailmentCheckbox().getInputDefWithDescriptions());
        return inputObjects;
    }

    /// The buttons and settings of the solar parks, wind parks and batteries a user draws on the map
    protected CustomGcInputs createCustomGcInputObjects() {
        return new CustomGcInputs(
                createCustomSolarfarmAddButton(),
                createCustomWindfarmAddButton(),
                createCustomBatteryAddButton(),
                createCustomGcRemoveButton(),
                createCustomGcRemoveAllButton(),
                createCustomSolarfarmInputObjects(),
                createCustomWindfarmInputObjects(),
                createCustomBatteryInputObjects()
        );
    }

    protected InputDefDrawOnMap createCustomSolarfarmAddButton() {
        return new CustomSolarfarmAddButton().getInputDefDrawOnMapWithDescriptions();
    }

    protected InputDefDrawOnMap createCustomWindfarmAddButton() {
        return new CustomWindfarmAddButton().getInputDefDrawOnMapWithDescriptions();
    }

    protected InputDefDrawOnMap createCustomBatteryAddButton() {
        return new CustomBatteryAddButton().getInputDefDrawOnMapWithDescriptions();
    }

    protected InputDefDefault createCustomGcRemoveButton() {
        return new CustomGcRemoveButton().getInputDefWithDescriptions();
    }

    protected InputDefDefault createCustomGcRemoveAllButton() {
        return new CustomGcRemoveAllButton().getInputDefWithDescriptions();
    }

    protected List<InputDefDefault> createCustomSolarfarmInputObjects() {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new CustomSolarfarmCapacitySlider().getInputDefWithDescriptions());
        inputObjects.add(new CustomSolarfarmOrientationDropdown().getInputDefWithDescriptions());
        inputObjects.add(new CustomSolarfarmCurtailmentCheckbox().getInputDefWithDescriptions());
        inputObjects.add(new CustomSolarfarmFeedinCapacitySlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    protected List<InputDefDefault> createCustomWindfarmInputObjects() {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new CustomWindfarmCapacitySlider().getInputDefWithDescriptions());
        inputObjects.add(new CustomWindfarmCurtailmentCheckbox().getInputDefWithDescriptions());
        inputObjects.add(new CustomWindfarmFeedinCapacitySlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    protected List<InputDefDefault> createCustomBatteryInputObjects() {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new CustomBatteryStorageSlider().getInputDefWithDescriptions());
        inputObjects.add(new CustomBatteryPowerSlider().getInputDefWithDescriptions());
        inputObjects.add(new CustomBatteryOperationModeDropdown().getInputDefWithDescriptions());
        return inputObjects;
    }

    protected List<InputDefDefault> createHouseholdInputObjects(LoaderRandom cookingRng) {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new HouseholdPVSlider().getInputDefWithDescriptions());
        inputObjects.add(new HouseholdBatteriesSlider().getInputDefWithDescriptions());
        inputObjects.add(new HouseholdCookingSlider(cookingRng).getInputDefWithDescriptions());
        inputObjects.add(new HouseholdCurtailmentCheckbox().getInputDefWithDescriptions());
        inputObjects.add(new HouseholdElectricityIncreaseSlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    protected List<InputDefDefault> createCompanyInputObjects() {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new CompanyPVSlider().getInputDefWithDescriptions());
        inputObjects.add(new CompanyElectricityReductionSlider().getInputDefWithDescriptions());
        inputObjects.add(new CompanyCurtailmentCheckbox().getInputDefWithDescriptions());
        return inputObjects;
    }

    protected List<InputDefDefault> createRegionInputObjects(LoaderRandom regionRng) {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new RegionHouseholdElectricityReductionSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyElectricityReductionSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionIndustryElectricityReduction().getInputDefWithDescriptions());
        inputObjects.add(new RegionAgricultureElectricityReduction().getInputDefWithDescriptions());
        inputObjects.add(new RegionHouseholdRooftopPVSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyRooftopPVSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionSolarfarmSlider(regionRng).getInputDefWithDescriptions());
        inputObjects.add(new RegionWindFarmSmallSlider(regionRng).getInputDefWithDescriptions());
        inputObjects.add(new RegionWindFarmMediumSlider(regionRng).getInputDefWithDescriptions());
        inputObjects.add(new RegionWindFarmLargeSlider(regionRng).getInputDefWithDescriptions());
        inputObjects.add(new RegionGridBatteriesSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionHouseholdBatteriesSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCurtailmentCheckBox().getInputDefWithDescriptions());
        inputObjects.add(new RegionEMSRadioButton().getInputDefWithDescriptions());
        return inputObjects;
    }
}
