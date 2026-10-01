package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_Sectors;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.heat.*;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
        if (!getNeighborhoods(all).isEmpty()) {
            inputObjects.addAll(createRegionInputObjects());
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

    public InputDef createHouseholdGasBurnerSlider() {
        return new InputDef("household_gas_burner_pct", "Woningen met gasketel", "wm_households", 0, 100, 1, 0, "%", InputType.SLIDER, (m, gcs) -> HeatingSystemsSliders.heatingType_pct(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.GAS_BURNER
        ), (m, v, gcs) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                getActiveHouses(gcs),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.GAS_BURNER,
                v
        ), (m, gcs) -> HeatingSystemsSliders.heatingTypeRange(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.GAS_BURNER
        ));
    }

    public InputDef createHouseholdHeatPumpSlider() {
        return new InputDef("household_heat_pump_pct", "Woningen met warmtepomp (elektrisch)", "wm_households", 0, 100, 1, 0,
                "%", InputType.SLIDER, (m, gcs) -> HeatingSystemsSliders.heatingType_pct(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        ), (m, v, gcs) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                getActiveHouses(gcs),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                v
        ), (m, gcs) -> HeatingSystemsSliders.heatingTypeRange(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        ));
    }

    public InputDef createHouseholdHybridHeatPumpSlider() {
        return new InputDef("household_hybrid_heatpump_pct", "Woningen met hybride warmtepomp", "wm_households", 0, 100, 1, 0,
                "%", InputType.SLIDER, (m, gcs) -> HeatingSystemsSliders.heatingType_pct(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.HYBRID_HEATPUMP
        ), (m, v, gcs) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                getActiveHouses(gcs),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                v
        ), (m, gcs) -> HeatingSystemsSliders.heatingTypeRange(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.HYBRID_HEATPUMP
        ));
    }

    public InputDef createHouseholdLTDistrictHeatingSlider() {
        return new InputDef("household_lt_district_heating", "Woningen op warmtenet (LT)", "wm_households", 0, 100, 1, 0,
                "%", InputType.SLIDER, (m, gcs) -> HeatingSystemsSliders.heatingType_pct(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.LT_DISTRICTHEAT
        ), (m, v, gcs) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                getActiveHouses(gcs),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.LT_DISTRICTHEAT,
                v
        ), (m, gcs) -> HeatingSystemsSliders.heatingTypeRange(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.LT_DISTRICTHEAT
        ));
    }

    public InputDef createHouseholdHTDistrictHeatingSlider() {
        return new InputDef("household_ht_district_heating", "Woningen op warmtenet (HT)", "wm_households", 0, 100, 1, 0,
                "%", InputType.SLIDER, (m, gcs) -> HeatingSystemsSliders.heatingType_pct(
                getActiveHouses(gcs),
                OL_GridConnectionHeatingType.DISTRICTHEAT
        ), (m, v, gcs) -> HeatingSystemsSliders.setHeatingClamped(
                m,
                getActiveHouses(gcs),
                m.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.DISTRICTHEAT,
                v
        ), (m, gcs) -> HeatingSystemsSliders.heatingTypeRange(
                getActiveHouses(gcs),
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
                (m, gcs) -> HouseholdAircoSlider.houseAirco_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> HouseholdAircoSlider.setAircos(m, v, getActiveHouses(gcs), this.aircoRng),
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
                (m, gcs) -> HouseholdPTSlider.housePT_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> HouseholdPTSlider.setPTSystemHouses(
                        m,
                        v,
                        getActiveHouses(gcs),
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
                (m, gcs) -> InsulationSlider.houseInsulation_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> InsulationSlider.setHouseholdInsulation(m, v, getActiveHouses(gcs)),
                null
        );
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

    //Region
    private List<InputDef> createRegionInputObjects() {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.addAll(createRegionSectorInputObjects(
                HeatSliderIds.REGION_HOUSEHOLD_HEAT_SAVINGS_PCT,
                "wm_region_households",
                OL_Sectors.HOUSEHOLDS
        ));
        inputObjects.addAll(createRegionSectorInputObjects(
                HeatSliderIds.REGION_COMPANY_HEAT_SAVINGS_PCT,
                "wm_region_companies",
                OL_Sectors.SERVICES
        ));
        inputObjects.addAll(createRegionSectorInputObjects(
                HeatSliderIds.REGION_INDUSTRY_HEAT_SAVINGS_PCT,
                "wm_region_industry",
                OL_Sectors.INDUSTRY
        ));
        inputObjects.addAll(createRegionSectorInputObjects(
                HeatSliderIds.REGION_AGRICULTURE_HEAT_SAVINGS_PCT,
                "wm_region_agriculture",
                OL_Sectors.AGRICULTURE
        ));
        return inputObjects;
    }

    private List<InputDef> createRegionSectorInputObjects(String heatSavingsId, String group, OL_Sectors sector) {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(createRegionHeatSavingsSlider(heatSavingsId, group, sector));
        if (sector == OL_Sectors.INDUSTRY) {
            inputObjects.add(createRegionIndustryHydrogenSlider(group));
        }
        for (OL_GridConnectionHeatingType heatingType : RegionHeatingTypeSlider.heatingTypes(sector)) {
            inputObjects.add(createRegionHeatingTypeSlider(
                    regionHeatingTypeId(sector, heatingType),
                    group,
                    sector,
                    heatingType
            ));
        }
        return inputObjects;
    }

    public InputDef createRegionHeatSavingsSlider(String id, String group, OL_Sectors sector) {
        return new InputDef(
                id,
                "Warmtevraag",
                group,
                0,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionHeatSavingsSlider.heatSavings_pct(sector, getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionHeatSavingsSlider.setHeatSavings_pct(
                        m,
                        sector,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    public InputDef createRegionIndustryHydrogenSlider(String group) {
        return new InputDef(
                HeatSliderIds.REGION_INDUSTRY_HYDROGEN_PCT,
                "Aardgas vervangen door H2",
                group,
                0,
                90,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionIndustryHydrogenSlider.hydrogenReplacement_pct(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionIndustryHydrogenSlider.setHydrogenReplacement_pct(
                        m,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    public InputDef createRegionHeatingTypeSlider(
            String id,
            String group,
            OL_Sectors sector,
            OL_GridConnectionHeatingType heatingType
    ) {
        return new InputDef(
                id,
                regionHeatingTypeLabel(heatingType),
                group,
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionHeatingTypeSlider.heatingType_pct(
                        sector,
                        heatingType,
                        getActiveNeighborhoods(gcs)
                ),
                (m, v, gcs) -> RegionHeatingTypeSlider.setHeatingType_pct(
                        m,
                        sector,
                        heatingType,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    private static String regionHeatingTypeId(OL_Sectors sector, OL_GridConnectionHeatingType heatingType) {
        Map<OL_GridConnectionHeatingType, String> ids = switch (sector) {
            case HOUSEHOLDS -> Map.of(
                    OL_GridConnectionHeatingType.GAS_BURNER,
                    HeatSliderIds.REGION_HOUSEHOLD_GAS_BURNER_PCT,
                    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                    HeatSliderIds.REGION_HOUSEHOLD_HEAT_PUMP_PCT,
                    OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                    HeatSliderIds.REGION_HOUSEHOLD_HYBRID_HEATPUMP_PCT,
                    OL_GridConnectionHeatingType.DISTRICTHEAT,
                    HeatSliderIds.REGION_HOUSEHOLD_DISTRICT_HEATING_PCT,
                    OL_GridConnectionHeatingType.LT_DISTRICTHEAT,
                    HeatSliderIds.REGION_HOUSEHOLD_LT_DISTRICT_HEATING_PCT
            );
            case SERVICES -> Map.of(
                    OL_GridConnectionHeatingType.GAS_BURNER,
                    HeatSliderIds.REGION_COMPANY_GAS_BURNER_PCT,
                    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                    HeatSliderIds.REGION_COMPANY_HEAT_PUMP_PCT,
                    OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                    HeatSliderIds.REGION_COMPANY_HYBRID_HEATPUMP_PCT,
                    OL_GridConnectionHeatingType.DISTRICTHEAT,
                    HeatSliderIds.REGION_COMPANY_DISTRICT_HEATING_PCT,
                    OL_GridConnectionHeatingType.LT_DISTRICTHEAT,
                    HeatSliderIds.REGION_COMPANY_LT_DISTRICT_HEATING_PCT
            );
            case INDUSTRY -> Map.of(
                    OL_GridConnectionHeatingType.GAS_BURNER,
                    HeatSliderIds.REGION_INDUSTRY_GAS_BURNER_PCT,
                    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                    HeatSliderIds.REGION_INDUSTRY_HEAT_PUMP_PCT,
                    OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                    HeatSliderIds.REGION_INDUSTRY_HYBRID_HEATPUMP_PCT,
                    OL_GridConnectionHeatingType.DISTRICTHEAT,
                    HeatSliderIds.REGION_INDUSTRY_DISTRICT_HEATING_PCT
            );
            case AGRICULTURE -> Map.of(
                    OL_GridConnectionHeatingType.GAS_BURNER,
                    HeatSliderIds.REGION_AGRICULTURE_GAS_BURNER_PCT,
                    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                    HeatSliderIds.REGION_AGRICULTURE_HEAT_PUMP_PCT,
                    OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                    HeatSliderIds.REGION_AGRICULTURE_HYBRID_HEATPUMP_PCT,
                    OL_GridConnectionHeatingType.DISTRICTHEAT,
                    HeatSliderIds.REGION_AGRICULTURE_DISTRICT_HEATING_PCT
            );
            default -> throw new IllegalArgumentException("No region heating sliders for sector: " + sector);
        };
        String id = ids.get(heatingType);
        if (id == null) {
            throw new IllegalArgumentException("No region heating slider for heating type: " + heatingType);
        }
        return id;
    }

    private static String regionHeatingTypeLabel(OL_GridConnectionHeatingType heatingType) {
        return switch (heatingType) {
            case GAS_BURNER -> "HR ketel aardgas";
            case ELECTRIC_HEATPUMP -> "Elek. warmtepomp";
            case HYBRID_HEATPUMP -> "Hybride warmtepomp";
            case DISTRICTHEAT -> "Warmtenet";
            case LT_DISTRICTHEAT -> "L.T. bronnet warmtepomp";
            default -> throw new IllegalArgumentException("No region heating slider for heating type: " + heatingType);
        };
    }
}
