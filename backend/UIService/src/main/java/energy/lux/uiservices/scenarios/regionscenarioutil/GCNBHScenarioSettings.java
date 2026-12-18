package energy.lux.uiservices.scenarios.regionscenarioutil;

import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_ChargingAttitude;

@lombok.Builder(toBuilder = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class GCNBHScenarioSettings {

    GCNeighborhood parentNBH;
    String scenario;
    boolean hasValuesSet;

    //Capacity
    double gridCapacityDelivery_kW;
    double gridCapacityFeedIn_kW;
    double gridCapacityDelivery_kW_visual;

    //Households
    double heatSavings_households_fr;
    @lombok.Builder.Default double heatDemandGrowth_households_fr = 1.0;
    double electricitySavings_households_fr; // Base load without cooling
    @lombok.Builder.Default double coolingDemandGrowth_households_fr = 1.0; // Cooling electricity relative to now
    double mobilitySavings_households_fr;
    double naturalGasBurner_households_fr;
    double electricHeatPump_households_fr;
    double hybridHeatPump_households_fr;
    double districtHeating_households_fr;
    double lowTempHeatgrid_households_fr;
    double electricCars_households_pct;
    double dieselCars_households_pct;
    double rooftopPV_households_kW;

    //Agriculture
    double heatSavings_agriculture_fr;
    double electricitySavings_agriculture_fr;
    double naturalGasBurner_agriculture_fr;
    double electricHeatPump_agriculture_fr;
    double hybridHeatPump_agriculture_fr;
    double districtHeating_agriculture_fr;

    //Industry
    double heatSavings_industry_fr;
    @lombok.Builder.Default double heatDemandGrowth_industry_fr = 1.0;
    double electricitySavings_industry_fr;
    double naturalGasBurner_industry_fr;
    double electricHeatPump_industry_fr;
    double hybridHeatPump_industry_fr;
    double districtHeating_industry_fr;
    double hydrogenConsumptionFractionOfHeatConsumption_industry_fr;

    //Services
    double heatSavings_services_fr;
    @lombok.Builder.Default double heatDemandGrowth_services_fr = 1.0;
    double electricitySavings_services_fr; // Base load without cooling
    @lombok.Builder.Default double coolingDemandGrowth_services_fr = 1.0; // Cooling electricity relative to now
    double electricitySavings_ict_fr;
    double naturalGasBurner_services_fr;
    double electricHeatPump_services_fr;
    double hybridHeatPump_services_fr;
    double districtHeating_services_fr;
    double lowTempHeatgrid_services_fr;

    //All companies
    double mobilitySavings_companies_fr;
    double electricVans_companies_pct;
    double dieselVans_companies_pct;
    double hydrogenVans_companies_pct;
    double electricTrucks_companies_pct;
    double dieselTrucks_companies_pct;
    double hydrogenTrucks_companies_pct;
    double rooftopPV_companies_kW;

    //Large scale production
    double solarOnLandPower_kW;
    double windPower_kW;

    //Flex
    boolean curtailment;
    @lombok.Builder.Default OL_ChargingAttitude chargingAttitude = OL_ChargingAttitude.SIMPLE;
    boolean V2GActive;
    double avgCarsAvailableForV2G_fr;
    double avgV2GBatteryCapacityAvailable_fr;
    double gridBatteryCapacity_kWh;
    double gridBatteryPower_kW;
    double gridBatteryRoundTripEfficiency_fr;
    double totalHouseholdBatteryCapacity_kWh;
    double batteryStoragePerHousehold_kWh; // One home battery
    double batteryPowerPerHousehold_kW; // One home battery
    double householdBatteryRoundTripEfficiency_fr; // Not applied yet: the home batteries are part of the neighbourhood battery
    @lombok.Builder.Default OL_BatteryOperationMode gridBatteryOperationMode = OL_BatteryOperationMode.PEAK_SHAVING;
    //Flow batteries: own asset with its own steering, not part of the neighbourhood battery. Not applied yet (no flow battery asset in the engine).
    double flowBatteryCapacity_kWh;
    double flowBatteryPower_kW;
    double flowBatteryRoundTripEfficiency_fr;
    OL_BatteryOperationMode flowBatteryOperationMode;
    boolean hasLocalBalanceEMS;
    @lombok.Builder.Default double hybridHeatPumpCOPThreshold = 2.74;
}
