package energy.lux.uiservices.inputs;

import energy.lux.uiservices.engineinterfaces.electricity.*;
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
}
