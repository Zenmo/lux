package energy.lux.loader.datareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.anylogic.engine.Utilities;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_AVGC_Economic_data;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_EnergyTaxesBracket;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridConnectionInsulationLabel;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.engine.optionlists.OL_HouseholdCookingMethod;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.loader.dataclasses.gridoperatortariffs.*;
import energy.lux.loader.LoaderProjectSettings;

public class AVGCDataReader {

    protected final String AVGC_DATA_FILE_NAME = "AVGC_data";
    protected final String AVGC_ECONOMIC_DATA_FILE_NAME = "AVGC_Economic_data";

    private static final ObjectMapper JSON = new ObjectMapper();

    public AVGCDataReader() {}

    public J_AVGC_data buildAVGCData(LoaderProjectSettings project) {
        Map<String, String> avgc = readAVGCValues(AVGC_DATA_FILE_NAME);
        J_AVGC_data.J_AVGC_dataBuilder avgcData = J_AVGC_data.builder();
        avgcData.defaultPVOrientation(getEnum(avgc, OL_PVOrientation.class, "defaultPVOrientation"));
        avgcData.avgUtilityConnectionCapacity_kW(getDouble(avgc, "avgUtilityConnectionCapacity_kW"));
        avgcData.avgHouseConnectionCapacity_kW(getDouble(avgc, "avgHouseConnectionCapacity_kW"));
        avgcData.avgHouseElectricityConsumption_kWh_yr(project.avg_electricity_consumption_house_kWh_p_yr() != null ? project.avg_electricity_consumption_house_kWh_p_yr() : getDouble(avgc, "avgHouseElectricityConsumption_kWh_yr"));
        avgcData.maxAvgHouseElectricityConsumptionOffset_kWhpa(getDouble(avgc, "maxAvgHouseElectricityConsumptionOffset_kWhpa"));
        avgcData.avgNrOfCarsPerHouse(project.avg_number_of_cars_per_house() != null ? project.avg_number_of_cars_per_house() : getDouble(avgc, "avgNrOfCarsPerHouse"));
        avgcData.ratioEVHousePersonalCars(getDouble(avgc, "ratioEVHousePersonalCars"));
        avgcData.avgAnnualTravelDistanceSecondVSFirstCar_fr(0.6);
        avgcData.avgHousePVInstallationPower_kWp(getDouble(avgc, "avgHousePVInstallationPower_kWp"));
        avgcData.avgUtilityPVPower_kWp(getDouble(avgc, "avgUtilityPVPower_kWp"));
        avgcData.avgRatioRoofPotentialPV(getDouble(avgc, "avgRatioRoofPotentialPV"));
        avgcData.avgPVPower_kWpm2(getDouble(avgc, "avgPVPower_kWpm2"));
        avgcData.avgSolarFieldPower_kWppha(getDouble(avgc, "avgSolarFieldPower_kWppha"));
        avgcData.avgRatioBatteryCapacity_v_Power(getDouble(avgc, "avgRatioBatteryCapacity_v_Power"));
        avgcData.avgRoundTripEfficiencyBattery_fr(getDouble(avgc, "avgRoundTripEfficiencyBattery_fr"));
        avgcData.avgRoundTripEfficiencyFlowBattery_fr(getDouble(avgc, "avgRoundTripEfficiencyFlowBattery_fr"));
        avgcData.largestWindTurbine_land_MW(getDouble(avgc, "largestWindTurbine_land_MW"));
        avgcData.avgRatioHouseBatteryStorageCapacity_v_PVPower(getDouble(avgc, "avgRatioHouseBatteryStorageCapacity_v_PVPower"));
        avgcData.averageHouseholdBatteryStorageCapacity_kWh(getDouble(avgc, "averageHouseholdBatteryStorageCapacity_kWh"));
        avgcData.avgPTPanelSize_m2(getDouble(avgc, "avgPTPanelSize_m2"));
        avgcData.avgPTPower_kWpm2(getDouble(avgc, "avgPTPower_kWpm2"));
        avgcData.v1gProbability(getDouble(avgc, "v1gProbability"));
        avgcData.v2gProbability(getDouble(avgc, "v2gProbability"));
        avgcData.defaultNrOfSocketsPerCharger(getInt(avgc, "defaultNrOfSocketsPerCharger"));
        avgcData.defaultNrOfVehiclesPerChargerSocket(getInt(avgc, "defaultNrOfVehiclesPerChargerSocket"));
        avgcData.avgEVMaxChargePowerCar_kW(getDouble(avgc, "avgEVMaxChargePowerCar_kW"));
        avgcData.avgEVStorageCar_kWh(getDouble(avgc, "avgEVStorageCar_kWh"));
        avgcData.avgEVEnergyConsumptionCar_kWhpkm(getDouble(avgc, "avgEVEnergyConsumptionCar_kWhpkm"));
        avgcData.avgEVMaxChargePowerVan_kW(getDouble(avgc, "avgEVMaxChargePowerVan_kW"));
        avgcData.avgEVStorageVan_kWh(getDouble(avgc, "avgEVStorageVan_kWh"));
        avgcData.avgEVEnergyConsumptionVan_kWhpkm(getDouble(avgc, "avgEVEnergyConsumptionVan_kWhpkm"));
        avgcData.avgEVMaxChargePowerTruck_kW(getDouble(avgc, "avgEVMaxChargePowerTruck_kW"));
        avgcData.avgEVStorageTruck_kWh(getDouble(avgc, "avgEVStorageTruck_kWh"));
        avgcData.avgEVEnergyConsumptionTruck_kWhpkm(getDouble(avgc, "avgEVEnergyConsumptionTruck_kWhpkm"));
        avgcData.avgChargeEfficiencyEV_fr(getDouble(avgc, "avgChargeEfficiencyEV_fr"));
        avgcData.avgGasolineConsumptionCar_kWhpkm(getDouble(avgc, "avgGasolineConsumptionCar_kWhpkm"));
        avgcData.avgDieselConsumptionCar_kWhpkm(getDouble(avgc, "avgDieselConsumptionCar_kWhpkm"));
        avgcData.avgDieselConsumptionVan_kWhpkm(getDouble(avgc, "avgDieselConsumptionVan_kWhpkm"));
        avgcData.avgDieselConsumptionTruck_kWhpkm(getDouble(avgc, "avgDieselConsumptionTruck_kWhpkm"));
        avgcData.avgHydrogenConsumptionCar_kWhpkm(getDouble(avgc, "avgHydrogenConsumptionCar_kWhpkm"));
        avgcData.avgHydrogenConsumptionVan_kWhpkm(getDouble(avgc, "avgHydrogenConsumptionVan_kWhpkm"));
        avgcData.avgHydrogenConsumptionTruck_kWhpkm(getDouble(avgc, "avgHydrogenConsumptionTruck_kWhpkm"));
        avgcData.avgAnnualTravelDistancePrivateCar_km(getDouble(avgc, "avgAnnualTravelDistancePrivateCar_km"));
        avgcData.avgAnnualTravelDistanceVan_km(getDouble(avgc, "avgAnnualTravelDistanceVan_km"));
        avgcData.avgAnnualTravelDistanceTruck_km(getDouble(avgc, "avgAnnualTravelDistanceTruck_km"));
        avgcData.minAnnualTravelDistanceSurveyVehicle_km(getDouble(avgc, "minAnnualTravelDistanceSurveyVehicle_km"));
        avgcData.gas_kWhpm3(getDouble(avgc, "gas_kWhpm3"));
        avgcData.avgHouseHeatingMethod(getEnum(avgc, OL_GridConnectionHeatingType.class, "avgHouseHeatingMethod"));
        avgcData.avgCompanyHeatingMethod(getEnum(avgc, OL_GridConnectionHeatingType.class, "avgCompanyHeatingMethod"));
        avgcData.avgCompanyElectricityConsumption_kWhpm2(getDouble(avgc, "avgCompanyElectricityConsumption_kWhpm2"));
        avgcData.avgCompanyGasConsumption_m3pm2(getDouble(avgc, "avgCompanyGasConsumption_m3pm2"));
        avgcData.avgHouseCookingMethod(getEnum(avgc, OL_HouseholdCookingMethod.class, "avgHouseCookingMethod"));
        avgcData.avgHouseGasConsumption_m3_yr(project.avg_gas_consumption_house_m3_p_yr() != null ? project.avg_gas_consumption_house_m3_p_yr() : getDouble(avgc, "avgHouseGasConsumption_m3_yr"));
        avgcData.maxAvgHouseGasConsumptionOffset_m3pa(getDouble(avgc, "maxAvgHouseGasConsumptionOffset_m3pa"));
        avgcData.avgSpaceHeatingTotalGasConsumptionShare_fr(getDouble(avgc, "avgSpaceHeatingTotalGasConsumptionShare_fr"));
        avgcData.avgCookingTotalGasConsumptionShare_fr(getDouble(avgc, "avgCookingTotalGasConsumptionShare_fr"));
        avgcData.avgDHWTotalGasConsumptionShare_fr(getDouble(avgc, "avgDHWTotalGasConsumptionShare_fr"));
        avgcData.PBL_HeatingLossFactor_fr(getDouble(avgc, "PBL_HeatingLossFactor_fr"));
        avgcData.solarAbsorptionFloorSurfaceScalingFactor_fr(getDouble(avgc, "solarAbsorptionFloorSurfaceScalingFactor_fr"));
        avgcData.avgEfficiencyGasBurner_fr(getDouble(avgc, "avgEfficiencyGasBurner_fr"));
        avgcData.avgOutputTemperatureGasBurner_degC(getDouble(avgc, "avgOutputTemperatureGasBurner_degC"));
        avgcData.minGasBurnerOutputCapacity_kW(getDouble(avgc, "minGasBurnerOutputCapacity_kW"));
        avgcData.avgEfficiencyHydrogenBurner_fr(getDouble(avgc, "avgEfficiencyHydrogenBurner_fr"));
        avgcData.avgOutputTemperatureHydrogenBurner_degC(getDouble(avgc, "avgOutputTemperatureHydrogenBurner_degC"));
        avgcData.avgEfficiencyIronPowderBurner_fr(getDouble(avgc, "avgEfficiencyIronPowderBurner_fr"));
        avgcData.avgOutputTemperatureIronPowderBurner_degC(getDouble(avgc, "avgOutputTemperatureIronPowderBurner_degC"));
        avgcData.avgMinimumPowerIronPowderBurner_fr(getDouble(avgc, "avgMinimumPowerIronPowderBurner_fr"));
        avgcData.avgLowTempHeatGridHPCOP(getDouble(avgc, "avgLowTempHeatGridHPCOP"));
        avgcData.avgEfficiencyHeatpump_fr(getDouble(avgc, "avgEfficiencyHeatpump_fr"));
        avgcData.avgOutputTemperatureElectricHeatpump_degC(getDouble(avgc, "avgOutputTemperatureElectricHeatpump_degC"));
        avgcData.avgOutputTemperatureHybridHeatpump_degC(getDouble(avgc, "avgOutputTemperatureHybridHeatpump_degC"));
        avgcData.minHeatpumpElectricCapacity_kW(getDouble(avgc, "minHeatpumpElectricCapacity_kW"));
        avgcData.avgEfficiencyCHP_thermal_fr(getDouble(avgc, "avgEfficiencyCHP_thermal_fr"));
        avgcData.avgEfficiencyCHP_electric_fr(getDouble(avgc, "avgEfficiencyCHP_electric_fr"));
        avgcData.avgOutputTemperatureCHP_degC(getDouble(avgc, "avgOutputTemperatureCHP_degC"));
        avgcData.minDistrictHeatingDeliverySetOutputCapacity_kW(getDouble(avgc, "minDistrictHeatingDeliverySetOutputCapacity_kW"));
        avgcData.avgOutputTemperatureDistrictHeatingDeliverySet_degC(getDouble(avgc, "avgOutputTemperatureDistrictHeatingDeliverySet_degC"));
        avgcData.avgEfficiencyDistrictHeatingDeliverySet_fr(getDouble(avgc, "avgEfficiencyDistrictHeatingDeliverySet_fr"));
        avgcData.heatLossFactorDistribution_kW(getDouble(avgc, "heatLossFactorDistribution_kW"));
        avgcData.heatLossFactorTransport_kWpm(getDouble(avgc, "heatLossFactorTransport_kWpm"));
        avgcData.avgMinHeatBufferTemperature_degC(getDouble(avgc, "avgMinHeatBufferTemperature_degC"));
        avgcData.avgMaxHeatBufferTemperature_degC(getDouble(avgc, "avgMaxHeatBufferTemperature_degC"));
        avgcData.avgHeatBufferWaterVolumePerPTSurface_m3pm2(getDouble(avgc, "avgHeatBufferWaterVolumePerPTSurface_m3pm2"));
        avgcData.defaultATESTemperature_degC(getDouble(avgc, "defaultATESTemperature_degC"));
        avgcData.waterHeatCapacity_JpkgK(getDouble(avgc, "waterHeatCapacity_JpkgK"));
        avgcData.waterDensity_kgpm3(getDouble(avgc, "waterDensity_kgpm3"));
        avgcData.map_insulationLabel_lossfactorPerFloorSurface_WpKm2(getMap(avgc, "map_insulationLabel_lossfactorPerFloorSurface_WpKm2", new TypeReference<Map<OL_GridConnectionInsulationLabel, Double>>() {}));
        avgcData.map_insulationLabel_cooldownPeriod_hr(getMap(avgc, "map_insulationLabel_cooldownPeriod_hr", new TypeReference<Map<OL_GridConnectionInsulationLabel, Double>>() {}));
        avgcData.map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh(getMap(avgc, "map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh", new TypeReference<Map<OL_EnergyCarriers, Double>>() {}));
        avgcData.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh(getMap(avgc, "map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh", new TypeReference<Map<OL_EnergyCarriers, Double>>() {}));
        avgcData.economicAVGC(buildEconomicAVGC(project));
        return avgcData.build();
    }

    protected J_AVGC_Economic_data buildEconomicAVGC(LoaderProjectSettings project) {
        Map<String, String> avgc = readAVGCValues(AVGC_ECONOMIC_DATA_FILE_NAME);
        OL_GridOperator gridOperator = project.grid_operator();
        int year = project.start_year();

        J_AVGC_Economic_data economicAVGC = new J_AVGC_Economic_data();

        economicAVGC.setMap_avgCostOfEnergyCarrier_eurpkWh(getMap(avgc, "map_avgCostOfEnergyCarrier_eurpkWh", new TypeReference<Map<Integer, Map<OL_EnergyCarriers, Double>>>() {}).get(year));
        economicAVGC.setMap_energyTaxesECImport_eurpkWh(getMap(avgc, "map_energyTaxesECImport_eurpkWh", new TypeReference<Map<Integer, Map<OL_EnergyCarriers, Double>>>() {}).get(year));
        economicAVGC.setMap_bracketDependentEnergyTaxesECImport_eurpkWh(getMap(avgc, "map_bracketDependentEnergyTaxesECImport_eurpkWh", new TypeReference<Map<Integer, Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>>>>() {}).get(year));
        economicAVGC.setReductionInEnergyTaxes_eurpyr(getMap(avgc, "reductionInEnergyTaxes_eurpyr", new TypeReference<Map<Integer, Double>>() {}).get(year));
        economicAVGC.setVAT_energy_fr(getDouble(avgc, "VAT_energy_fr"));

        economicAVGC.setMap_avgAssetBaseCAPEX_eur(getMap(avgc, "map_avgAssetBaseCAPEX_eur", new TypeReference<Map<OL_EnergyAssetType, Double>>() {}));
        economicAVGC.setMap_avgAssetSizeDependentCAPEX_eurpkW(getMap(avgc, "map_avgAssetSizeDependentCAPEX_eurpkW", new TypeReference<Map<OL_EnergyAssetType, Double>>() {}));
        economicAVGC.setMap_avgAssetStorageDependentCAPEX_eurpkWh(getMap(avgc, "map_avgAssetStorageDependentCAPEX_eurpkWh", new TypeReference<Map<OL_EnergyAssetType, Double>>() {}));
        economicAVGC.setMap_avgAssetBaseMaintenance_eurpyr(getMap(avgc, "map_avgAssetBaseMaintenance_eurpyr", new TypeReference<Map<OL_EnergyAssetType, Double>>() {}));
        economicAVGC.setMap_avgAssetSizeDependentMaintenance_eurpkWpyr(getMap(avgc, "map_avgAssetSizeDependentMaintenance_eurpkWpyr", new TypeReference<Map<OL_EnergyAssetType, Double>>() {}));
        economicAVGC.setMap_avgAssetStorageDependentMaintenance_eurpkWhpyr(getMap(avgc, "map_avgAssetStorageDependentMaintenance_eurpkWhpyr", new TypeReference<Map<OL_EnergyAssetType, Double>>() {}));
        economicAVGC.setMap_avgAssetLifeTime_yr(getMap(avgc, "map_avgAssetLifeTime_yr", new TypeReference<Map<OL_EnergyAssetType, Double>>() {}));
        economicAVGC.setVAT_CAPEXAndMaintenance_fr(getDouble(avgc, "VAT_CAPEXAndMaintenance_fr"));
        economicAVGC.setVAT_connectionCosts_fr(getDouble(avgc, "VAT_connectionCosts_fr"));

        if(gridOperator != null){
            try {
                economicAVGC.setGridOperatorTariffs(map_gridOperatorTarrifs.get(gridOperator).get(year).getDeclaredConstructor().newInstance());
            }
            catch (Exception e) {
                Utilities.traceln("No gridOperatorTariffs sheet found for this GridOperator ( " + gridOperator + " ) and/or simulation year ( " + year + " ) -> Connection costs chart won't be supported.");
            }
        }
        else{
            Utilities.traceln("No GridOperator found -> Connection costs chart won't be supported.");
        }
        return economicAVGC;
    }

    ////AVGC file reading

    protected Map<String, String> readAVGCValues(String fileName) {
        Path file = DataReader.GENERIC_DATA_DIR.resolve(fileName + ".xlsx");
        Map<String, String> values = new HashMap<>();
        try (RowReader r = RowReader.openIfPresent(file)) {
            while (r.next()) {
                String name = r.getString("name");
                if (name != null) {
                    values.put(name, r.getString("value"));
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed reading AVGC data from " + file, e);
        }
        return values;
    }

    protected double getDouble(Map<String, String> values, String name) {
        String s = values.get(name);
        if (s == null) {
            throw new RuntimeException("Missing AVGC parameter '" + name + "' in AVGC_data or AVGC_Economic_data");
        }
        return Double.parseDouble(s);
    }

    protected int getInt(Map<String, String> values, String name) {
        return (int) Math.round(getDouble(values, name));
    }

    protected <E extends Enum<E>> E getEnum(Map<String, String> values, Class<E> cls, String name) {
        String s = values.get(name);
        if (s == null) {
            throw new RuntimeException("Missing AVGC parameter '" + name + "' in AVGC_data or AVGC_Economic_data");
        }
        return Enum.valueOf(cls, s);
    }

    protected <T> T getMap(Map<String, String> values, String name, TypeReference<T> type) {
        String s = values.get(name);
        if (s == null) {
            throw new RuntimeException("Missing AVGC parameter '" + name + "' in AVGC_data or AVGC_Economic_data");
        }
        try { return JSON.readValue(s, type); } catch (JacksonException e) { throw new RuntimeException("Failed parsing JSON map '" + name + "' in AVGC_data or AVGC_Economic_data", e); }
    }

    private static final Map<OL_GridOperator, Map<Integer, Class<? extends I_GridOperatorTariffs>>> map_gridOperatorTarrifs = Map.of(
        OL_GridOperator.ENEXIS, Map.of(
            2026, GridOperatorTariffsEnexis_2026.class,
            2025, GridOperatorTariffsEnexis_2025.class,
            2024, GridOperatorTariffsEnexis_2024.class,
            2023, GridOperatorTariffsEnexis_2023.class
        ),
        OL_GridOperator.LIANDER, Map.of(
            2026, GridOperatorTariffsLiander_2026.class,
            2025, GridOperatorTariffsLiander_2025.class,
            2024, GridOperatorTariffsLiander_2024.class,
            2023, GridOperatorTariffsLiander_2023.class
        ),
        OL_GridOperator.STEDIN, Map.of(
            2026, GridOperatorTariffsStedin_2026.class,
            2025, GridOperatorTariffsStedin_2025.class,
            2024, GridOperatorTariffsStedin_2024.class,
            2023, GridOperatorTariffsStedin_2023.class
        )
    );

}
