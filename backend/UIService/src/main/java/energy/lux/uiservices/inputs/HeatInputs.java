package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.heat.*;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
import java.util.ArrayList;
import java.util.List;

public class HeatInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    private static final long AIRCO_RNG_SEED = 20240701L;
    private LoaderRandom aircoRng;

    HeatInputs(EnergyModel em) {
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
        List<GridConnection> all = em.f_getAllGridConnections();
        if (!getHouses(all).isEmpty()) {
            inputObjects.addAll(createHouseholdInputObjects(em));
        }
        if (!getCompanies(all).isEmpty()) {
            inputObjects.addAll(createCompanyInputObjects(em));
        }

        return inputObjects;
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.addAll(createHouseholdHeatingTypeSliders());
        inputObjects.add(new HouseholdAircoSlider(this.aircoRng).getInputDefWithDescriptions());
        // PT only exists where the project actually parameterises photothermal panels. The effect sizes the heat
        // buffer as ... / p_avgPTPower_kWpm2 (HouseholdPTSlider.setPTSystemHouses), so at 0 it divides 0 by 0, writes
        // NaN capacities and poisons every total downstream. AnyLogic shows the slider regardless and would produce
        // the same NaN; showing it only where PT is real is a deliberate headless deviation.
        if (em.avgc_data.avgPTPower_kWpm2() > 0) {
            inputObjects.add(new HouseholdPTSlider().getInputDefWithDescriptions());
        }
        inputObjects.add(new InsulationSlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    public List<InputDef> createHouseholdHeatingTypeSliders() {
        List<InputDef> sliders = new ArrayList<>();
        sliders.add(new HouseholdGasBurnerSlider().getInputDefWithDescriptions());
        sliders.add(new HouseholdHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new HouseholdHybridHeatPumpSlider().getInputDefWithDescriptions());
        // TODO: Check if these sliders work? Wasn't this a button before in AnyLogic?
        //        sliders.add(new HouseholdLTDistrictHeatingSlider().getInputDefWithDescriptions());
        //        sliders.add(new HouseholdHTDistrictHeatingSlider().getInputDefWithDescriptions());
        return sliders;
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.addAll(createCompanyHeatingTypeSliders());
        inputObjects.add(new CompanyHeatReductionSlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    public List<InputDef> createCompanyHeatingTypeSliders() {
        List<InputDef> sliders = new ArrayList<>();
        sliders.add(new CompanyGasBurnerSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyHybridHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyDistrictHeatingSlider().getInputDefWithDescriptions());
        return sliders;
    }
}
