package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.heat.households.*;
import energy.lux.uiservices.engineinterfaces.heat.households.heatingtype.*;
import energy.lux.uiservices.engineinterfaces.heat.companies.*;
import energy.lux.uiservices.engineinterfaces.heat.companies.heatingtype.*;
import energy.lux.uiservices.engineinterfaces.heat.region.heatreduction.RegionAgricultureHeatReductionSlider;
import energy.lux.uiservices.engineinterfaces.heat.region.heatreduction.RegionCompanyHeatReductionSlider;
import energy.lux.uiservices.engineinterfaces.heat.region.heatreduction.RegionHouseholdHeatReductionSlider;
import energy.lux.uiservices.engineinterfaces.heat.region.heatreduction.RegionIndustryHeatReductionSlider;
import energy.lux.uiservices.engineinterfaces.heat.region.heatingtype.companies.*;
import energy.lux.uiservices.engineinterfaces.heat.region.heatingtype.households.*;
import energy.lux.uiservices.engineinterfaces.heat.region.heatingtype.industry.*;
import energy.lux.uiservices.engineinterfaces.heat.region.heatingtype.agriculture.*;

import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
import java.util.ArrayList;
import java.util.List;

public class HeatInputsFactory {
    private static final long AIRCO_RNG_SEED = 20240701L;

    public HeatInputs create(EnergyModel em) {
        // Created per call: the factory is reused across sessions, the RNG must not be.
        LoaderRandom aircoRng = em.houses.isEmpty() ? null : new LoaderRandom.Seeded(AIRCO_RNG_SEED);
        List<GridConnection> all = em.getAllGridConnections();

        List<InputDefDefault> inputObjects = new ArrayList<>();
        if (!getHouses(all).isEmpty()) {
            inputObjects.addAll(createHouseholdInputObjects(em, aircoRng));
        }
        if (!getCompanies(all).isEmpty()) {
            inputObjects.addAll(createCompanyInputObjects(em));
        }
        if (!getNeighborhoods(all).isEmpty()) {
            inputObjects.addAll(createRegionInputObjects());
        }
        return new HeatInputs(inputObjects);
    }

    protected List<InputDefDefault> createHouseholdInputObjects(EnergyModel em, LoaderRandom aircoRng) {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.addAll(createHouseholdHeatingTypeSliders());
        inputObjects.add(new HouseholdAircoSlider(aircoRng).getInputDefWithDescriptions());
        // PT only exists where the project actually parameterises photothermal panels. The effect sizes the heat
        // buffer as ... / p_avgPTPower_kWpm2 (HouseholdPTSlider.setPTSystemHouses), so at 0 it divides 0 by 0, writes
        // NaN capacities and poisons every total downstream. AnyLogic shows the slider regardless and would produce
        // the same NaN; showing it only where PT is real is a deliberate headless deviation.
        if (em.averageGCData.averagePTPower_kWpm2() > 0) {
            inputObjects.add(new HouseholdPTSlider().getInputDefWithDescriptions());
        }
        inputObjects.add(new InsulationSlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    protected List<InputDefDefault> createHouseholdHeatingTypeSliders() {
        List<InputDefDefault> sliders = new ArrayList<>();
        sliders.add(new HouseholdGasBurnerSlider().getInputDefWithDescriptions());
        sliders.add(new HouseholdHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new HouseholdHybridHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new HouseholdHTDistrictHeatingSlider().getInputDefWithDescriptions());
        sliders.add(new HouseholdLTDistrictHeatingSlider().getInputDefWithDescriptions());
        return sliders;
    }

    protected List<InputDefDefault> createCompanyInputObjects(EnergyModel em) {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.addAll(createCompanyHeatingTypeSliders(em));
        inputObjects.add(new CompanyHeatReductionSlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    protected List<InputDefDefault> createCompanyHeatingTypeSliders(EnergyModel em) {
        List<InputDefDefault> sliders = new ArrayList<>();
        sliders.add(new CompanyGasBurnerSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyHybridHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyDistrictHeatingSlider().getInputDefWithDescriptions());
        // Only show the custom heating type slider if there are custom heating types loaded in at start of model.
        if (hasHeatingType(getCompanies(em.getAllGridConnections()), OL_GridConnectionHeatingType.CUSTOM)) {
            sliders.add(new CompanyCustomHeatingSlider().getInputDefWithDescriptions());
        }
        return sliders;
    }

    private static boolean hasHeatingType(List<? extends GridConnection> gcs, OL_GridConnectionHeatingType type) {
        for (GridConnection gc : gcs) {
            if (gc.getCurrentHeatingType() == type) {
                return true;
            }
        }
        return false;
    }

    protected List<InputDefDefault> createRegionInputObjects() {
        List<InputDefDefault> sliders = new ArrayList<>();
        // heat reduction
        sliders.add(new RegionHouseholdHeatReductionSlider().getInputDefWithDescriptions());
        sliders.add(new RegionCompanyHeatReductionSlider().getInputDefWithDescriptions());
        sliders.add(new RegionIndustryHeatReductionSlider().getInputDefWithDescriptions());
        sliders.add(new RegionAgricultureHeatReductionSlider().getInputDefWithDescriptions());
        /// heating type
        // households
        sliders.add(new RegionHouseholdGasBurnerSlider().getInputDefWithDescriptions());
        sliders.add(new RegionHouseholdHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new RegionHouseholdHybridHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new RegionHouseholdLTDistrictHeatSlider().getInputDefWithDescriptions());
        sliders.add(new RegionHouseholdHTDistrictHeatSlider().getInputDefWithDescriptions());
        // companies
        sliders.add(new RegionCompanyGasBurnerSlider().getInputDefWithDescriptions());
        sliders.add(new RegionCompanyHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new RegionCompanyHybridHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new RegionCompanyLTDistrictHeatSlider().getInputDefWithDescriptions());
        sliders.add(new RegionCompanyHTDistrictHeatSlider().getInputDefWithDescriptions());
        // industry
        sliders.add(new RegionIndustryGasBurnerSlider().getInputDefWithDescriptions());
        sliders.add(new RegionIndustryHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new RegionIndustryHybridHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new RegionIndustryHTDistrictHeatSlider().getInputDefWithDescriptions());
        sliders.add(new RegionIndustryHydrogenSlider().getInputDefWithDescriptions());
        // agriculture
        sliders.add(new RegionAgricultureGasBurnerSlider().getInputDefWithDescriptions());
        sliders.add(new RegionAgricultureHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new RegionAgricultureHybridHeatPumpSlider().getInputDefWithDescriptions());
        sliders.add(new RegionAgricultureHTDistrictHeatSlider().getInputDefWithDescriptions());
        return sliders;
    }
}
