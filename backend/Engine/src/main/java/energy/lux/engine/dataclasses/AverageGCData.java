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
@JsonDeserialize(builder = AverageGCData.AverageGCDataBuilder.class)
public class AverageGCData {

    @JsonPOJOBuilder(withPrefix = "")
    public static class AverageGCDataBuilder {}

    //Houses
    double averageHouseGasConsumption_m3_yr;
    double maximumAverageHouseGasConsumptionOffset_m3pa;
    double averageHouseElectricityConsumption_kWh_yr;
    double maximumAverageHouseElectricityConsumptionOffset_kWhpa;
    double averageHousePVInstallationPower_kWp;
    double averageHouseConnectionCapacity_kW;
    OL_GridConnectionHeatingType averageHouseHeatingMethod;
    OL_HouseholdCookingMethod averageHouseCookingMethod;
    double averageNumberOfCarsPerHouse;
    double ratioElectricVehicleHousePersonalCars;
    double ratioHouseInstalledPV;
    double averageRatioHouseBatteryStorageCapacityVersusPVPower;
    double averageHouseholdBatteryStorageCapacity_kWh;
    double averageSpaceHeatingTotalGasConsumptionShare_fr;
    double averageDomesticHotWaterTotalGasConsumptionShare_fr;
    double averageCookingTotalGasConsumptionShare_fr;

    //Companies
    OL_GridConnectionHeatingType averageUtilityHeatingMethod;
    double averageUtilityConnectionCapacity_kW;
    double averageUtilityPVPower_kWp;
    double ratioElectricTrucks;
    OL_GridConnectionHeatingType averageCompanyHeatingMethod;
    double averageCompanyElectricityConsumption_kWhpm2;
    double averageCompanyGasConsumption_m3pm2;
    double averageCompanyHeatConsumption_kWhpm2;

    //Heating assets
    double averageLowTemperatureHeatGridHeatpumpCoefficientOfPerformance;
    double averageEfficiencyHeatpump_fr;
    double averageOutputTemperatureElectricHeatpump_degC;
    double averageOutputTemperatureHybridHeatpump_degC;
    double minimumHeatpumpElectricCapacity_kW;
    double averageEfficiencyGasBurner_fr;
    double averageOutputTemperatureGasBurner_degC;
    double minimumGasBurnerOutputCapacity_kW;
    double averageEfficiencyHydrogenBurner_fr;
    double averageOutputTemperatureHydrogenBurner_degC;
    double minimumHydrogenBurnerOutputCapacity_kW;
    double averageEfficiencyIronPowderBurner_fr;
    double averageOutputTemperatureIronPowderBurner_degC;
    double averageMinimumPowerIronPowderBurner_fr;
    double averageEfficiencyDistrictHeatingDeliverySet_fr;
    double averageOutputTemperatureDistrictHeatingDeliverySet_degC;
    double minimumDistrictHeatingDeliverySetOutputCapacity_kW;
    double heatLossFactorDistribution_kW;
    double heatLossFactorTransport_kWpm;

    //Electricity assets
    double averagePVPower_kWpm2;
    double averageRatioRoofPotentialPV;
    double averageSolarFieldPower_kWppha;
    double largestWindTurbineLand_MW;
    OL_PVOrientation defaultPVOrientation;

    //Heat and storage assets
    double averageEfficiencyCHPThermal_fr;
    double averageEfficiencyCHPElectric_fr;
    double averageOutputTemperatureCHP_degC;
    double averagePTPower_kWpm2;
    double averagePTPanelSize_m2;
    double averageMaximumHeatBufferTemperature_degC;
    double averageMinimumHeatBufferTemperature_degC;
    double averageHeatBufferWaterVolumePerPTSurface_m3pm2;
    double averageHeatBufferWaterVolumePerHeatpumpPower_m3pkW;
    double defaultATESTemperature_degC;
    double averageRatioBatteryCapacityVersusPower;
    double averageRoundTripEfficiencyBattery_fr;
    double averageRoundTripEfficiencyFlowBattery_fr;

    //Thermal model parameters
    double pblHeatingLossFactor_fr;
    Map<OL_GridConnectionInsulationLabel, Double> insulationLabelLossfactorPerFloorSurfaceMap_WpKm2;
    double solarAbsorptionFloorSurfaceScalingFactor_fr;
    Map<OL_GridConnectionInsulationLabel, Double> insulationLabelCooldownPeriodMap_hr;
    double heatCapacitySizingConstant_JpK;
    double heatCapacitySizingSlope_JpKm2;
    double heatCapacitySizingFactor_fr;

    //Transport
    double averageElectricVehicleMaximumChargePowerCar_kW;
    double averageElectricVehicleMaximumChargePowerVan_kW;
    double averageElectricVehicleMaximumChargePowerTruck_kW;
    double averageElectricVehicleStorageCar_kWh;
    double averageElectricVehicleStorageVan_kWh;
    double averageElectricVehicleStorageTruck_kWh;
    double averageElectricVehicleEnergyConsumptionCar_kWhpkm;
    double averageElectricVehicleEnergyConsumptionVan_kWhpkm;
    double averageElectricVehicleEnergyConsumptionTruck_kWhpkm;
    double averageDieselConsumptionCar_kmpl;
    double averageGasolineConsumptionCar_kmpl;
    double averageDieselConsumptionCar_kWhpkm;
    double averageGasolineConsumptionCar_kWhpkm;
    double averageDieselConsumptionVan_kmpl;
    double averageDieselConsumptionVan_kWhpkm;
    double averageDieselConsumptionTruck_kmpl;
    double averageDieselConsumptionTruck_kWhpkm;
    double averageHydrogenConsumptionCar_kWhpkm;
    double averageHydrogenConsumptionVan_kWhpkm;
    double averageHydrogenConsumptionTruck_kWhpkm;
    int defaultNumberOfVehiclesPerChargerSocket;
    int defaultNumberOfSocketsPerCharger;
    double v1gProbability;
    double v2gProbability;
    double averageAnnualTravelDistancePrivateCar_km;
    double averageAnnualTravelDistanceCompanyCar_km;
    double averageAnnualTravelDistanceSecondVersusFirstCar_fr;
    double averageAnnualTravelDistanceVan_km;
    double averageAnnualTravelDistanceTruck_km;
    double minimumAnnualTravelDistanceSurveyVehicle_km;

    //Emissions
    Map<OL_EnergyCarriers, Double> averageDirectCO2EmissionOfEnergyCarrierMap_kgpkWh;
    Map<OL_EnergyCarriers, Double> averageLifeCycleCO2EmissionOfEnergyCarrierMap_kgpkWh;

    //Economics
    AverageGCEconomicData economicAverageGC;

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
