package energy.lux.engine.dataclasses;

import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridConnectionInsulationLabel;
import energy.lux.engine.optionlists.OL_HouseholdCookingMethod;
import energy.lux.engine.optionlists.OL_PVOrientation;
import java.util.Map;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonPOJOBuilder;

@lombok.Builder(toBuilder = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
@JsonDeserialize(builder = J_AVGC_data.J_AVGC_dataBuilder.class)
public class J_AVGC_data {

    @JsonPOJOBuilder(withPrefix = "")
    public static class J_AVGC_dataBuilder {}

    //Houses
    double avgHouseGasConsumption_m3_yr;
    double maxAvgHouseGasConsumptionOffset_m3pa;
    double avgHouseElectricityConsumption_kWh_yr;
    double maxAvgHouseElectricityConsumptionOffset_kWhpa;
    double avgHousePVInstallationPower_kWp;
    double avgHouseConnectionCapacity_kW;
    OL_GridConnectionHeatingType avgHouseHeatingMethod;
    OL_HouseholdCookingMethod avgHouseCookingMethod;
    double avgNrOfCarsPerHouse;
    double ratioEVHousePersonalCars;
    double ratioHouseInstalledPV;
    double avgRatioHouseBatteryStorageCapacity_v_PVPower;
    double averageHouseholdBatteryStorageCapacity_kWh;
    double avgSpaceHeatingTotalGasConsumptionShare_fr;
    double avgDHWTotalGasConsumptionShare_fr;
    double avgCookingTotalGasConsumptionShare_fr;

    //Companies
    OL_GridConnectionHeatingType avgUtilityHeatingMethod;
    double avgUtilityConnectionCapacity_kW;
    double avgUtilityPVPower_kWp;
    double ratioElectricTrucks;
    OL_GridConnectionHeatingType avgCompanyHeatingMethod;
    double avgCompanyElectricityConsumption_kWhpm2;
    double avgCompanyGasConsumption_m3pm2;
    double avgCompanyHeatConsumption_kWhpm2;

    //Heating assets
    double avgLowTempHeatGridHPCOP;
    double avgEfficiencyHeatpump_fr;
    double avgOutputTemperatureElectricHeatpump_degC;
    double avgOutputTemperatureHybridHeatpump_degC;
    double minHeatpumpElectricCapacity_kW;
    double avgEfficiencyGasBurner_fr;
    double avgOutputTemperatureGasBurner_degC;
    double minGasBurnerOutputCapacity_kW;
    double avgEfficiencyHydrogenBurner_fr;
    double avgOutputTemperatureHydrogenBurner_degC;
    double minHydrogenBurnerOutputCapacity_kW;
    double avgEfficiencyIronPowderBurner_fr;
    double avgOutputTemperatureIronPowderBurner_degC;
    // The lowest power an iron powder burner can burn at, as a share of its full power. The burner itself
    // doesn't keep to it; it is there for a management that does.
    double avgMinimumPowerIronPowderBurner_fr;
    double avgEfficiencyDistrictHeatingDeliverySet_fr;
    double avgOutputTemperatureDistrictHeatingDeliverySet_degC;
    double minDistrictHeatingDeliverySetOutputCapacity_kW;
    double heatLossFactorDistribution_kW;
    double heatLossFactorTransport_kWpm;

    //Electricity assets
    double avgPVPower_kWpm2;
    double avgRatioRoofPotentialPV;
    double avgSolarFieldPower_kWppha;
    double largestWindTurbine_land_MW;
    OL_PVOrientation defaultPVOrientation;

    //Heat and storage assets
    double avgEfficiencyCHP_thermal_fr;
    double avgEfficiencyCHP_electric_fr;
    double avgOutputTemperatureCHP_degC;
    double avgPTPower_kWpm2;
    double avgPTPanelSize_m2;
    double avgMaxHeatBufferTemperature_degC;
    double avgMinHeatBufferTemperature_degC;
    double avgHeatBufferWaterVolumePerPTSurface_m3pm2;
    double avgHeatBufferWaterVolumePerHPPower_m3pkW;
    double avgRatioBatteryCapacity_v_Power;

    //Thermal model parameters
    double PBL_HeatingLossFactor_fr;
    Map<OL_GridConnectionInsulationLabel, Double> map_insulationLabel_lossfactorPerFloorSurface_WpKm2;
    double solarAbsorptionFloorSurfaceScalingFactor_fr;
    Map<OL_GridConnectionInsulationLabel, Double> map_insulationLabel_cooldownPeriod_hr;
    double heatCapacitySizingConstant_JpK;
    double heatCapacitySizingSlope_JpKm2;
    double heatCapacitySizingFactor_fr;

    //Transport
    double avgEVMaxChargePowerCar_kW;
    double avgEVMaxChargePowerVan_kW;
    double avgEVMaxChargePowerTruck_kW;
    double avgEVStorageCar_kWh;
    double avgEVStorageVan_kWh;
    double avgEVStorageTruck_kWh;
    double avgEVEnergyConsumptionCar_kWhpkm;
    double avgEVEnergyConsumptionVan_kWhpkm;
    double avgEVEnergyConsumptionTruck_kWhpkm;
    double avgDieselConsumptionCar_kmpl;
    double avgGasolineConsumptionCar_kmpl;
    double avgDieselConsumptionCar_kWhpkm;
    double avgGasolineConsumptionCar_kWhpkm;
    double avgDieselConsumptionVan_kmpl;
    double avgDieselConsumptionVan_kWhpkm;
    double avgDieselConsumptionTruck_kmpl;
    double avgDieselConsumptionTruck_kWhpkm;
    double avgHydrogenConsumptionCar_kWhpkm;
    double avgHydrogenConsumptionVan_kWhpkm;
    double avgHydrogenConsumptionTruck_kWhpkm;
    int defaultNrOfVehiclesPerChargerSocket;
    int defaultNrOfSocketsPerCharger;
    double v1gProbability;
    double v2gProbability;
    double avgAnnualTravelDistancePrivateCar_km;
    double avgAnnualTravelDistanceCompanyCar_km;
    double avgAnnualTravelDistanceSecondVSFirstCar_fr;
    double avgAnnualTravelDistanceVan_km;
    double avgAnnualTravelDistanceTruck_km;
    double minAnnualTravelDistanceSurveyVehicle_km;

    //Emissions
    Map<OL_EnergyCarriers, Double> map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh;
    Map<OL_EnergyCarriers, Double> map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh;

    //Economics
    J_AVGC_Economic_data economicAVGC;

    //Constants
    double gas_kWhpm3;
    double diesel_kWhpl;
    double gasoline_kWhpl;
    double waterHeatCapacity_JpkgK;
    double waterDensity_kgpm3;
    double hydrogenEnergyDensity_kWh_Nm3;
    double hydrogenSpecificEnergy_kWh_kg;
    double hydrogenDensity_kg_Nm3;
    double oxygenDensity_kg_Nm3;
    double oxygenProduction_kgO2pkgH2;

}
