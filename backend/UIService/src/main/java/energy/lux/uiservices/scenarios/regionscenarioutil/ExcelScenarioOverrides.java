package energy.lux.uiservices.scenarios.regionscenarioutil;

import static com.anylogic.engine.Utilities.traceln;

import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.uiservices.scenarios.regionscenarioutil.ExcelRegionScenarioReader.MunicipalityColumn;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;

/**
 * The Excel overrides of one ETM scenario sheet. apply puts them in the GCNBHScenarioSettings that
 * ETMScenarioSettingsBuilder made from ETM.
 *
 * <p>A municipality column applies to the neighbourhoods of that municipality. Where it says ETM, the Totaal column
 * applies, and where that says ETM too, the ETM value stays.
 *
 * <p>Fractions, percentages, factors and on/off settings apply to each neighbourhood as they are. A kW or kWh value is a
 * total, like ETM's own values: for the municipality, or for Totaal, for all neighbourhoods that fall back to it. It is
 * spread over those neighbourhoods the way ETMScenarioSettingsBuilder spreads ETM's totals: rooftop PV by roof
 * potential, solar and wind fields to the planned projects first and the rest by land area, household batteries by
 * households, and grid capacity and grid batteries by base load. Where that measure is zero for all of them, the total
 * is split equally, so a filled-in total is never lost.
 *
 * <p>For the solar field (solarOnLandPower_kW) and wind (windPower_kW) the total includes the farms that already exist,
 * like ETM's: 65000 for windPower_kW gives 65 MW of wind in total, and what is added is 65 MW minus the existing
 * turbines.
 *
 * <p>Two settings that ETMScenarioSettingsBuilder derives from others follow them, unless the sheet fills them in too:
 * the feed-in capacity is recalculated when the rooftop PV, solar field or wind changes, and the visual delivery
 * capacity follows the delivery capacity.
 *
 * <p>The grid battery storage (gridBatteryCapacity_kWh) brings its power along: storage divided by the hours of the
 * ETM's MV batteries, as ETM sizes those.
 *
 * <p>A heating mix that the sheet fills in only partly still adds up to 100%: the heating shares it leaves on ETM keep
 * ETM's own proportions, scaled to fill what the filled-in shares leave. So 0.5 for districtHeating_households_fr gives
 * half of the households district heating, and the other half ETM's mix of gas, heat pumps and hybrids.
 */
public final class ExcelScenarioOverrides {

    private static final ToDoubleFunction<GCNeighborhood> LAND_AREA_HA = nbh -> nbh.surfaceAreaLand_ha;

    public static final ExcelScenarioOverrides NONE = new ExcelScenarioOverrides(Map.of(), null, List.of());

    private final Map<String, MunicipalityColumn> byMunicipality;
    private final MunicipalityColumn total;
    private final Map<String, List<GCNeighborhood>> neighborhoodsByMunicipality = new LinkedHashMap<>();
    /** The kW and kWh totals spread over the neighbourhoods: row name, then neighbourhood id. */
    private final Map<String, Map<String, Double>> spreadByRowName = new HashMap<>();
    /** The share checks already done, so each is reported once per municipality instead of once per neighbourhood. */
    private final Set<String> checkedShares = ConcurrentHashMap.newKeySet();

    public ExcelScenarioOverrides(Map<String, MunicipalityColumn> byMunicipality, MunicipalityColumn total, Collection<GCNeighborhood> neighborhoods) {
        this.byMunicipality = new HashMap<>(byMunicipality);
        this.total = total;
        for (GCNeighborhood nbh : neighborhoods) {
            neighborhoodsByMunicipality.computeIfAbsent(nbh.p_municipalityCode, code -> new ArrayList<>()).add(nbh);
        }
        for (String municipalityCode : byMunicipality.keySet()) {
            if (!neighborhoodsByMunicipality.containsKey(municipalityCode)) {
                traceln("Warning - Excel scenario column " + municipalityCode + " matches no neighborhood in this model");
            }
        }

        spreadByShare("gridCapacityDelivery_kW", ExcelScenarioOverrides::baseLoad_kW);
        spreadByShare("gridCapacityFeedIn_kW", ExcelScenarioOverrides::baseLoad_kW);
        spreadByShare("gridCapacityDelivery_kW_visual", ExcelScenarioOverrides::baseLoad_kW);
        spreadByShare("rooftopPV_households_kW", nbh -> nbh.rooftopPVPotentialHouseholds_kW);
        spreadByShare("rooftopPV_companies_kW", nbh -> nbh.rooftopPVPotentialCompanies_kW);
        spreadToPlannedThenByLand("solarOnLandPower_kW", ETMScenarioSettingsBuilder::existingSolarField_kW, ETMScenarioSettingsBuilder::plannedSolarField_kW);
        spreadToPlannedThenByLand("windPower_kW", ETMScenarioSettingsBuilder::existingWind_kW, ETMScenarioSettingsBuilder::plannedWind_kW);
        spreadByShare("gridBatteryCapacity_kWh", ExcelScenarioOverrides::baseLoad_kW);
        spreadByShare("totalHouseholdBatteryCapacity_kWh", nbh -> nbh.p_nbHouseholds);
    }

    /** The ETM settings of one neighbourhood, with every value the sheet fills in for it put in their place. */
    public GCNBHScenarioSettings apply(GCNeighborhood nbh, GCNBHScenarioSettings etmSettings, ETMScenarioData etm) {
        MunicipalityColumn municipality = byMunicipality.get(nbh.p_municipalityCode);
        MunicipalityColumn c = municipality == null ? total : municipality.withFallback(total);
        if (c == null) {
            return etmSettings;
        }

        //Capacity
        Double gridCapacityDelivery_kW = spreadValue("gridCapacityDelivery_kW", nbh);
        Double gridCapacityFeedIn_kW = spreadValue("gridCapacityFeedIn_kW", nbh);
        Double gridCapacityDelivery_kW_visual = spreadValue("gridCapacityDelivery_kW_visual", nbh);

        //Households
        Double heatSavings_households_fr = c.getDoubleN("heatSavings_households_fr");
        Double heatDemandGrowth_households_fr = c.getDoubleN("heatDemandGrowth_households_fr");
        Double electricitySavings_households_fr = c.getDoubleN("electricitySavings_households_fr");
        Double mobilitySavings_households_fr = c.getDoubleN("mobilitySavings_households_fr");
        Double naturalGasBurner_households_fr = c.getDoubleN("naturalGasBurner_households_fr");
        Double electricHeatPump_households_fr = c.getDoubleN("electricHeatPump_households_fr");
        Double hybridHeatPump_households_fr = c.getDoubleN("hybridHeatPump_households_fr");
        Double districtHeating_households_fr = c.getDoubleN("districtHeating_households_fr");
        Double lowTempHeatgrid_households_fr = c.getDoubleN("lowTempHeatgrid_households_fr");
        Double electricCars_households_pct = c.getDoubleN("electricCars_households_pct");
        Double dieselCars_households_pct = c.getDoubleN("dieselCars_households_pct");
        Double rooftopPV_households_kW = spreadValue("rooftopPV_households_kW", nbh);

        //Agriculture
        Double heatSavings_agriculture_fr = c.getDoubleN("heatSavings_agriculture_fr");
        Double electricitySavings_agriculture_fr = c.getDoubleN("electricitySavings_agriculture_fr");
        Double naturalGasBurner_agriculture_fr = c.getDoubleN("naturalGasBurner_agriculture_fr");
        Double electricHeatPump_agriculture_fr = c.getDoubleN("electricHeatPump_agriculture_fr");
        Double hybridHeatPump_agriculture_fr = c.getDoubleN("hybridHeatPump_agriculture_fr");
        Double districtHeating_agriculture_fr = c.getDoubleN("districtHeating_agriculture_fr");

        //Industry
        Double heatSavings_industry_fr = c.getDoubleN("heatSavings_industry_fr");
        Double heatDemandGrowth_industry_fr = c.getDoubleN("heatDemandGrowth_industry_fr");
        Double electricitySavings_industry_fr = c.getDoubleN("electricitySavings_industry_fr");
        Double naturalGasBurner_industry_fr = c.getDoubleN("naturalGasBurner_industry_fr");
        Double electricHeatPump_industry_fr = c.getDoubleN("electricHeatPump_industry_fr");
        Double hybridHeatPump_industry_fr = c.getDoubleN("hybridHeatPump_industry_fr");
        Double districtHeating_industry_fr = c.getDoubleN("districtHeating_industry_fr");
        Double hydrogenConsumptionFractionOfHeatConsumption_industry_fr = c.getDoubleN("hydrogenConsumptionFractionOfHeatConsumption_industry_fr");

        //Services
        Double heatSavings_services_fr = c.getDoubleN("heatSavings_services_fr");
        Double heatDemandGrowth_services_fr = c.getDoubleN("heatDemandGrowth_services_fr");
        Double electricitySavings_services_fr = c.getDoubleN("electricitySavings_services_fr");
        Double electricitySavings_ict_fr = c.getDoubleN("electricitySavings_ict_fr");
        Double naturalGasBurner_services_fr = c.getDoubleN("naturalGasBurner_services_fr");
        Double electricHeatPump_services_fr = c.getDoubleN("electricHeatPump_services_fr");
        Double hybridHeatPump_services_fr = c.getDoubleN("hybridHeatPump_services_fr");
        Double districtHeating_services_fr = c.getDoubleN("districtHeating_services_fr");
        Double lowTempHeatgrid_services_fr = c.getDoubleN("lowTempHeatgrid_services_fr");

        //All companies
        Double mobilitySavings_companies_fr = c.getDoubleN("mobilitySavings_companies_fr");
        Double electricVans_companies_pct = c.getDoubleN("electricVans_companies_pct");
        Double dieselVans_companies_pct = c.getDoubleN("dieselVans_companies_pct");
        Double hydrogenVans_companies_pct = c.getDoubleN("hydrogenVans_companies_pct");
        Double electricTrucks_companies_pct = c.getDoubleN("electricTrucks_companies_pct");
        Double dieselTrucks_companies_pct = c.getDoubleN("dieselTrucks_companies_pct");
        Double hydrogenTrucks_companies_pct = c.getDoubleN("hydrogenTrucks_companies_pct");
        Double rooftopPV_companies_kW = spreadValue("rooftopPV_companies_kW", nbh);

        //Large scale production
        Double solarOnLandPower_kW = spreadValue("solarOnLandPower_kW", nbh);
        Double windPower_kW = spreadValue("windPower_kW", nbh);

        //Flex
        Boolean curtailment = c.getBooleanN("curtailment");
        OL_ChargingAttitude chargingAttitude = c.getEnum(OL_ChargingAttitude.class, "chargingAttitude");
        Boolean V2GActive = c.getBooleanN("V2GActive");
        Double avgCarsAvailableForV2G_fr = c.getDoubleN("avgCarsAvailableForV2G_fr");
        Double avgV2GBatteryCapacityAvailable_fr = c.getDoubleN("avgV2GBatteryCapacityAvailable_fr");
        Double gridBatteryCapacity_kWh = spreadValue("gridBatteryCapacity_kWh", nbh);
        Double totalHouseholdBatteryCapacity_kWh = spreadValue("totalHouseholdBatteryCapacity_kWh", nbh);
        OL_BatteryOperationMode gridBatteryOperationMode = c.getEnum(OL_BatteryOperationMode.class, "gridBatteryOperationMode");
        Boolean hasLocalBalanceEMS = c.getBooleanN("hasLocalBalanceEMS");
        Double hybridHeatPumpCOPThreshold = c.getDoubleN("hybridHeatPumpCOPThreshold");

        //Heating shares the sheet leaves on ETM fill the rest of their mix, in ETM's own proportions
        if (anyFilledIn(naturalGasBurner_households_fr, electricHeatPump_households_fr, hybridHeatPump_households_fr, districtHeating_households_fr, lowTempHeatgrid_households_fr)) {
            double scale = restScale(new Double[] {naturalGasBurner_households_fr, electricHeatPump_households_fr, hybridHeatPump_households_fr, districtHeating_households_fr, lowTempHeatgrid_households_fr},
                    etmSettings.naturalGasBurner_households_fr(), etmSettings.electricHeatPump_households_fr(), etmSettings.hybridHeatPump_households_fr(), etmSettings.districtHeating_households_fr(), etmSettings.lowTempHeatgrid_households_fr());
            naturalGasBurner_households_fr = restOf(naturalGasBurner_households_fr, etmSettings.naturalGasBurner_households_fr(), scale);
            electricHeatPump_households_fr = restOf(electricHeatPump_households_fr, etmSettings.electricHeatPump_households_fr(), scale);
            hybridHeatPump_households_fr = restOf(hybridHeatPump_households_fr, etmSettings.hybridHeatPump_households_fr(), scale);
            districtHeating_households_fr = restOf(districtHeating_households_fr, etmSettings.districtHeating_households_fr(), scale);
            lowTempHeatgrid_households_fr = restOf(lowTempHeatgrid_households_fr, etmSettings.lowTempHeatgrid_households_fr(), scale);
        }
        if (anyFilledIn(naturalGasBurner_agriculture_fr, electricHeatPump_agriculture_fr, hybridHeatPump_agriculture_fr, districtHeating_agriculture_fr)) {
            double scale = restScale(new Double[] {naturalGasBurner_agriculture_fr, electricHeatPump_agriculture_fr, hybridHeatPump_agriculture_fr, districtHeating_agriculture_fr},
                    etmSettings.naturalGasBurner_agriculture_fr(), etmSettings.electricHeatPump_agriculture_fr(), etmSettings.hybridHeatPump_agriculture_fr(), etmSettings.districtHeating_agriculture_fr());
            naturalGasBurner_agriculture_fr = restOf(naturalGasBurner_agriculture_fr, etmSettings.naturalGasBurner_agriculture_fr(), scale);
            electricHeatPump_agriculture_fr = restOf(electricHeatPump_agriculture_fr, etmSettings.electricHeatPump_agriculture_fr(), scale);
            hybridHeatPump_agriculture_fr = restOf(hybridHeatPump_agriculture_fr, etmSettings.hybridHeatPump_agriculture_fr(), scale);
            districtHeating_agriculture_fr = restOf(districtHeating_agriculture_fr, etmSettings.districtHeating_agriculture_fr(), scale);
        }
        if (anyFilledIn(naturalGasBurner_industry_fr, electricHeatPump_industry_fr, hybridHeatPump_industry_fr, districtHeating_industry_fr, hydrogenConsumptionFractionOfHeatConsumption_industry_fr)) {
            double scale = restScale(new Double[] {naturalGasBurner_industry_fr, electricHeatPump_industry_fr, hybridHeatPump_industry_fr, districtHeating_industry_fr, hydrogenConsumptionFractionOfHeatConsumption_industry_fr},
                    etmSettings.naturalGasBurner_industry_fr(), etmSettings.electricHeatPump_industry_fr(), etmSettings.hybridHeatPump_industry_fr(), etmSettings.districtHeating_industry_fr(), etmSettings.hydrogenConsumptionFractionOfHeatConsumption_industry_fr());
            naturalGasBurner_industry_fr = restOf(naturalGasBurner_industry_fr, etmSettings.naturalGasBurner_industry_fr(), scale);
            electricHeatPump_industry_fr = restOf(electricHeatPump_industry_fr, etmSettings.electricHeatPump_industry_fr(), scale);
            hybridHeatPump_industry_fr = restOf(hybridHeatPump_industry_fr, etmSettings.hybridHeatPump_industry_fr(), scale);
            districtHeating_industry_fr = restOf(districtHeating_industry_fr, etmSettings.districtHeating_industry_fr(), scale);
            hydrogenConsumptionFractionOfHeatConsumption_industry_fr = restOf(hydrogenConsumptionFractionOfHeatConsumption_industry_fr, etmSettings.hydrogenConsumptionFractionOfHeatConsumption_industry_fr(), scale);
        }
        if (anyFilledIn(naturalGasBurner_services_fr, electricHeatPump_services_fr, hybridHeatPump_services_fr, districtHeating_services_fr, lowTempHeatgrid_services_fr)) {
            double scale = restScale(new Double[] {naturalGasBurner_services_fr, electricHeatPump_services_fr, hybridHeatPump_services_fr, districtHeating_services_fr, lowTempHeatgrid_services_fr},
                    etmSettings.naturalGasBurner_services_fr(), etmSettings.electricHeatPump_services_fr(), etmSettings.hybridHeatPump_services_fr(), etmSettings.districtHeating_services_fr(), etmSettings.lowTempHeatgrid_services_fr());
            naturalGasBurner_services_fr = restOf(naturalGasBurner_services_fr, etmSettings.naturalGasBurner_services_fr(), scale);
            electricHeatPump_services_fr = restOf(electricHeatPump_services_fr, etmSettings.electricHeatPump_services_fr(), scale);
            hybridHeatPump_services_fr = restOf(hybridHeatPump_services_fr, etmSettings.hybridHeatPump_services_fr(), scale);
            districtHeating_services_fr = restOf(districtHeating_services_fr, etmSettings.districtHeating_services_fr(), scale);
            lowTempHeatgrid_services_fr = restOf(lowTempHeatgrid_services_fr, etmSettings.lowTempHeatgrid_services_fr(), scale);
        }

        //Settings ETMScenarioSettingsBuilder derives from others follow them, unless the sheet fills them in too
        if (gridCapacityDelivery_kW_visual == null) {
            gridCapacityDelivery_kW_visual = gridCapacityDelivery_kW;
        }
        Double gridBatteryPower_kW = gridBatteryCapacity_kWh == null ? null : gridBatteryCapacity_kWh / etm.getMVBatteryVolume_h();
        if (gridCapacityFeedIn_kW == null && anyFilledIn(rooftopPV_households_kW, rooftopPV_companies_kW, solarOnLandPower_kW, windPower_kW)) {
            double baseLoad_kW = ETMScenarioSettingsBuilder.baseLoad_kW(nbh, ETMScenarioSettingsBuilder.dwellingFactor(nbh, etm));
            gridCapacityFeedIn_kW = ETMScenarioSettingsBuilder.gridCapacityFeedIn_kW(nbh, baseLoad_kW,
                    valueOr(rooftopPV_households_kW, etmSettings.rooftopPV_households_kW()),
                    valueOr(rooftopPV_companies_kW, etmSettings.rooftopPV_companies_kW()),
                    valueOr(solarOnLandPower_kW, etmSettings.solarOnLandPower_kW()),
                    valueOr(windPower_kW, etmSettings.windPower_kW()));
        }

        var b = etmSettings.toBuilder();
        set(gridCapacityDelivery_kW, b::gridCapacityDelivery_kW);
        set(gridCapacityFeedIn_kW, b::gridCapacityFeedIn_kW);
        set(gridCapacityDelivery_kW_visual, b::gridCapacityDelivery_kW_visual);
        set(heatSavings_households_fr, b::heatSavings_households_fr);
        set(heatDemandGrowth_households_fr, b::heatDemandGrowth_households_fr);
        set(electricitySavings_households_fr, b::electricitySavings_households_fr);
        set(mobilitySavings_households_fr, b::mobilitySavings_households_fr);
        set(naturalGasBurner_households_fr, b::naturalGasBurner_households_fr);
        set(electricHeatPump_households_fr, b::electricHeatPump_households_fr);
        set(hybridHeatPump_households_fr, b::hybridHeatPump_households_fr);
        set(districtHeating_households_fr, b::districtHeating_households_fr);
        set(lowTempHeatgrid_households_fr, b::lowTempHeatgrid_households_fr);
        set(electricCars_households_pct, b::electricCars_households_pct);
        set(dieselCars_households_pct, b::dieselCars_households_pct);
        set(rooftopPV_households_kW, b::rooftopPV_households_kW);
        set(heatSavings_agriculture_fr, b::heatSavings_agriculture_fr);
        set(electricitySavings_agriculture_fr, b::electricitySavings_agriculture_fr);
        set(naturalGasBurner_agriculture_fr, b::naturalGasBurner_agriculture_fr);
        set(electricHeatPump_agriculture_fr, b::electricHeatPump_agriculture_fr);
        set(hybridHeatPump_agriculture_fr, b::hybridHeatPump_agriculture_fr);
        set(districtHeating_agriculture_fr, b::districtHeating_agriculture_fr);
        set(heatSavings_industry_fr, b::heatSavings_industry_fr);
        set(heatDemandGrowth_industry_fr, b::heatDemandGrowth_industry_fr);
        set(electricitySavings_industry_fr, b::electricitySavings_industry_fr);
        set(naturalGasBurner_industry_fr, b::naturalGasBurner_industry_fr);
        set(electricHeatPump_industry_fr, b::electricHeatPump_industry_fr);
        set(hybridHeatPump_industry_fr, b::hybridHeatPump_industry_fr);
        set(districtHeating_industry_fr, b::districtHeating_industry_fr);
        set(hydrogenConsumptionFractionOfHeatConsumption_industry_fr, b::hydrogenConsumptionFractionOfHeatConsumption_industry_fr);
        set(heatSavings_services_fr, b::heatSavings_services_fr);
        set(heatDemandGrowth_services_fr, b::heatDemandGrowth_services_fr);
        set(electricitySavings_services_fr, b::electricitySavings_services_fr);
        set(electricitySavings_ict_fr, b::electricitySavings_ict_fr);
        set(naturalGasBurner_services_fr, b::naturalGasBurner_services_fr);
        set(electricHeatPump_services_fr, b::electricHeatPump_services_fr);
        set(hybridHeatPump_services_fr, b::hybridHeatPump_services_fr);
        set(districtHeating_services_fr, b::districtHeating_services_fr);
        set(lowTempHeatgrid_services_fr, b::lowTempHeatgrid_services_fr);
        set(mobilitySavings_companies_fr, b::mobilitySavings_companies_fr);
        set(electricVans_companies_pct, b::electricVans_companies_pct);
        set(dieselVans_companies_pct, b::dieselVans_companies_pct);
        set(hydrogenVans_companies_pct, b::hydrogenVans_companies_pct);
        set(electricTrucks_companies_pct, b::electricTrucks_companies_pct);
        set(dieselTrucks_companies_pct, b::dieselTrucks_companies_pct);
        set(hydrogenTrucks_companies_pct, b::hydrogenTrucks_companies_pct);
        set(rooftopPV_companies_kW, b::rooftopPV_companies_kW);
        set(solarOnLandPower_kW, b::solarOnLandPower_kW);
        set(windPower_kW, b::windPower_kW);
        set(curtailment, b::curtailment);
        set(chargingAttitude, b::chargingAttitude);
        set(V2GActive, b::V2GActive);
        set(avgCarsAvailableForV2G_fr, b::avgCarsAvailableForV2G_fr);
        set(avgV2GBatteryCapacityAvailable_fr, b::avgV2GBatteryCapacityAvailable_fr);
        set(gridBatteryCapacity_kWh, b::gridBatteryCapacity_kWh);
        set(gridBatteryPower_kW, b::gridBatteryPower_kW);
        set(totalHouseholdBatteryCapacity_kWh, b::totalHouseholdBatteryCapacity_kWh);
        set(gridBatteryOperationMode, b::gridBatteryOperationMode);
        set(hasLocalBalanceEMS, b::hasLocalBalanceEMS);
        set(hybridHeatPumpCOPThreshold, b::hybridHeatPumpCOPThreshold);
        GCNBHScenarioSettings s = b.build();

        //The shares the sheet changes must still add up to 100%, like the builder checks ETM's
        String where = " of " + nbh.p_municipalityCode + " with Excel overrides";
        String once = nbh.p_municipalityCode + "/" + etm.scenarioId() + "/";
        if (anyFilledIn(naturalGasBurner_households_fr, electricHeatPump_households_fr, hybridHeatPump_households_fr, districtHeating_households_fr, lowTempHeatgrid_households_fr) && checkedShares.add(once + "households")) {
            ETMScenarioSettingsBuilder.checkFractionsSumTo100("heating methods for households" + where, s.naturalGasBurner_households_fr(), s.hybridHeatPump_households_fr(), s.electricHeatPump_households_fr(), s.districtHeating_households_fr(), s.lowTempHeatgrid_households_fr());
        }
        if (anyFilledIn(naturalGasBurner_agriculture_fr, electricHeatPump_agriculture_fr, hybridHeatPump_agriculture_fr, districtHeating_agriculture_fr) && checkedShares.add(once + "agriculture")) {
            ETMScenarioSettingsBuilder.checkFractionsSumTo100("heating methods for agriculture" + where, s.naturalGasBurner_agriculture_fr(), s.hybridHeatPump_agriculture_fr(), s.electricHeatPump_agriculture_fr(), s.districtHeating_agriculture_fr());
        }
        if (anyFilledIn(naturalGasBurner_industry_fr, electricHeatPump_industry_fr, hybridHeatPump_industry_fr, districtHeating_industry_fr, hydrogenConsumptionFractionOfHeatConsumption_industry_fr) && checkedShares.add(once + "industry")) {
            ETMScenarioSettingsBuilder.checkFractionsSumTo100("heating methods for industry" + where, s.naturalGasBurner_industry_fr(), s.hybridHeatPump_industry_fr(), s.electricHeatPump_industry_fr(), s.districtHeating_industry_fr(), s.hydrogenConsumptionFractionOfHeatConsumption_industry_fr());
        }
        if (anyFilledIn(naturalGasBurner_services_fr, electricHeatPump_services_fr, hybridHeatPump_services_fr, districtHeating_services_fr, lowTempHeatgrid_services_fr) && checkedShares.add(once + "services")) {
            ETMScenarioSettingsBuilder.checkFractionsSumTo100("heating methods for services" + where, s.naturalGasBurner_services_fr(), s.hybridHeatPump_services_fr(), s.electricHeatPump_services_fr(), s.districtHeating_services_fr(), s.lowTempHeatgrid_services_fr());
        }
        if (anyFilledIn(electricCars_households_pct, dieselCars_households_pct) && checkedShares.add(once + "cars")) {
            ETMScenarioSettingsBuilder.checkPercentagesSumTo100("passenger cars fuel source" + where, s.electricCars_households_pct(), s.dieselCars_households_pct(), etm.transport_car_using_hydrogen_share());
        }
        if (anyFilledIn(electricVans_companies_pct, hydrogenVans_companies_pct, dieselVans_companies_pct) && checkedShares.add(once + "vans")) {
            ETMScenarioSettingsBuilder.checkPercentagesSumTo100("vans for companies" + where, s.electricVans_companies_pct(), s.hydrogenVans_companies_pct(), s.dieselVans_companies_pct());
        }
        if (anyFilledIn(electricTrucks_companies_pct, hydrogenTrucks_companies_pct, dieselTrucks_companies_pct) && checkedShares.add(once + "trucks")) {
            ETMScenarioSettingsBuilder.checkPercentagesSumTo100("trucks for companies" + where, s.electricTrucks_companies_pct(), s.hydrogenTrucks_companies_pct(), s.dieselTrucks_companies_pct());
        }
        return s;
    }

    private static <T> void set(T value, Consumer<T> setter) {
        if (value != null) {
            setter.accept(value);
        }
    }

    private static boolean anyFilledIn(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return true;
            }
        }
        return false;
    }

    private static double valueOr(Double value, double etmValue) {
        return value != null ? value : etmValue;
    }

    /**
     * The factor for the shares of a heating mix that the sheet leaves on ETM (null), so that together with the shares it
     * fills in the mix adds up to 100% again. 1 when the shares left on ETM are all zero: then nothing can fill the rest,
     * and the share check reports it.
     */
    private static double restScale(Double[] filledIn, double... etmShares) {
        double filledIn_fr = 0;
        double etmRest_fr = 0;
        for (int i = 0; i < filledIn.length; i++) {
            if (filledIn[i] != null) {
                filledIn_fr += filledIn[i];
            } else {
                etmRest_fr += etmShares[i];
            }
        }
        return etmRest_fr > 0 ? Math.max(0, 1 - filledIn_fr) / etmRest_fr : 1;
    }

    /** The share the sheet fills in, or else ETM's share scaled by restScale. */
    private static Double restOf(Double filledIn, double etmShare, double scale) {
        return filledIn != null ? filledIn : etmShare * scale;
    }

    private Double spreadValue(String rowName, GCNeighborhood nbh) {
        return spreadByRowName.get(rowName).get(nbh.p_gridConnectionID);
    }

    private void spreadByShare(String rowName, ToDoubleFunction<GCNeighborhood> measure) {
        spread(rowName, (group, total_kW) -> {
            double measureTotal = sum(group, measure);
            Map<String, Double> values = new HashMap<>();
            for (GCNeighborhood nbh : group) {
                values.put(nbh.p_gridConnectionID, total_kW * share(nbh, group, measure, measureTotal));
            }
            return values;
        });
    }

    /**
     * Like ETMScenarioSettingsBuilder's solar and wind fields: the sheet's value is the total, the existing farms
     * included. What that adds to the existing farms goes to the planned projects first, what is left by land area.
     */
    private void spreadToPlannedThenByLand(String rowName, ToDoubleFunction<GCNeighborhood> existing, ToDoubleFunction<GCNeighborhood> planned) {
        spread(rowName, (group, total_kW) -> {
            double existing_kW = sum(group, existing);
            double extra_kW = total_kW - existing_kW;
            if (extra_kW < 0) {
                traceln("Warning - Excel scenario total " + rowName + " of " + total_kW + " kW is below the " + existing_kW
                        + " kW that already exists in its neighbourhoods: those stay, and nothing is added");
            }
            double planned_kW = sum(group, planned);
            double land_ha = sum(group, LAND_AREA_HA);
            Map<String, Double> values = new HashMap<>();
            for (GCNeighborhood nbh : group) {
                double value_kW;
                if (extra_kW <= 0) {
                    value_kW = 0;
                } else if (extra_kW <= planned_kW) {
                    value_kW = planned.applyAsDouble(nbh) * extra_kW / planned_kW;
                } else {
                    value_kW = planned.applyAsDouble(nbh) + share(nbh, group, LAND_AREA_HA, land_ha) * (extra_kW - planned_kW);
                }
                values.put(nbh.p_gridConnectionID, value_kW);
            }
            return values;
        });
    }

    private interface Distribution {
        Map<String, Double> over(List<GCNeighborhood> group, double total);
    }

    /**
     * Spreads a total per neighbourhood id: each municipality's value over its own neighbourhoods, then the Totaal value
     * over the neighbourhoods of all municipalities that say ETM. Neighbourhoods without a value are absent.
     */
    private void spread(String rowName, Distribution distribution) {
        Map<String, Double> values = new HashMap<>();
        List<GCNeighborhood> fallingBackToTotal = new ArrayList<>();
        for (Map.Entry<String, List<GCNeighborhood>> municipality : neighborhoodsByMunicipality.entrySet()) {
            MunicipalityColumn column = byMunicipality.get(municipality.getKey());
            Double municipalityTotal = column == null ? null : column.getDoubleN(rowName);
            if (municipalityTotal != null) {
                values.putAll(distribution.over(municipality.getValue(), municipalityTotal));
            } else {
                fallingBackToTotal.addAll(municipality.getValue());
            }
        }
        Double regionTotal = total == null ? null : total.getDoubleN(rowName);
        if (regionTotal != null && !fallingBackToTotal.isEmpty()) {
            values.putAll(distribution.over(fallingBackToTotal, regionTotal));
        }
        spreadByRowName.put(rowName, values);
    }

    /** The neighbourhood's part of measureTotal, the measure summed over the group; equal parts when that is zero. */
    private static double share(GCNeighborhood nbh, List<GCNeighborhood> group, ToDoubleFunction<GCNeighborhood> measure, double measureTotal) {
        return measureTotal > 0 ? measure.applyAsDouble(nbh) / measureTotal : 1.0 / group.size();
    }

    private static double sum(List<GCNeighborhood> group, ToDoubleFunction<GCNeighborhood> measure) {
        double total = 0;
        for (GCNeighborhood nbh : group) {
            total += measure.applyAsDouble(nbh);
        }
        return total;
    }

    /** The base load ETMScenarioSettingsBuilder sizes grid capacity on, without the dwelling growth. */
    private static double baseLoad_kW(GCNeighborhood nbh) {
        return ETMScenarioSettingsBuilder.baseLoad_kW(nbh, 1);
    }
}
