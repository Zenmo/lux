package energy.lux.loader.datareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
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
    protected final String AVGC_ECONOMIC_DATA_FILE_NAME = "AVGC_economic_data";

    /**
     * One row of the economic data file: a number, with the year, carrier, tax bracket and asset type it
     * belongs to. A column that does not apply to the number is empty.
     */
    protected record EconomicValue(
            String name,
            Integer year,
            OL_EnergyCarriers energyCarrier,
            OL_EnergyTaxesBracket taxBracket,
            OL_EnergyAssetType assetType,
            double value
    ) {}

    private static final ObjectMapper JSON = new ObjectMapper();

    public AVGCDataReader() {}

    public J_AVGC_data buildAVGCData(LoaderProjectSettings project) {
        Map<String, String> avgc = readAVGCValues();
        J_AVGC_data.J_AVGC_dataBuilder avgcData = J_AVGC_data.builder();
        avgcData.defaultPVOrientation(getEnum(avgc, OL_PVOrientation.class, "defaultPVOrientation"));
        avgcData.avgUtilityConnectionCapacity_kW(getDouble(avgc, "avgUtilityConnectionCapacity_kW"));
        avgcData.avgHouseConnectionCapacity_kW(getDouble(avgc, "avgHouseConnectionCapacity_kW"));
        avgcData.avgHouseElectricityConsumption_kWh_yr(getDouble(avgc, "avgHouseElectricityConsumption_kWh_yr"));
        avgcData.maxAvgHouseElectricityConsumptionOffset_kWhpa(getDouble(avgc, "maxAvgHouseElectricityConsumptionOffset_kWhpa"));
        avgcData.avgNrOfCarsPerHouse(getDouble(avgc, "avgNrOfCarsPerHouse"));
        avgcData.ratioEVHousePersonalCars(getDouble(avgc, "ratioEVHousePersonalCars"));
        avgcData.avgAnnualTravelDistanceSecondVSFirstCar_fr(0.6);
        avgcData.avgHousePVInstallationPower_kWp(getDouble(avgc, "avgHousePVInstallationPower_kWp"));
        avgcData.avgUtilityPVPower_kWp(getDouble(avgc, "avgUtilityPVPower_kWp"));
        avgcData.avgRatioRoofPotentialPV(getDouble(avgc, "avgRatioRoofPotentialPV"));
        avgcData.avgPVPower_kWpm2(getDouble(avgc, "avgPVPower_kWpm2"));
        avgcData.avgSolarFieldPower_kWppha(getDouble(avgc, "avgSolarFieldPower_kWppha"));
        avgcData.avgRatioBatteryCapacity_v_Power(getDouble(avgc, "avgRatioBatteryCapacity_v_Power"));
        avgcData.largestWindTurbine_land_MW(getDouble(avgc, "largestWindTurbine_land_MW"));
        avgcData.avgRatioHouseBatteryStorageCapacity_v_PVPower(getDouble(avgc, "avgRatioHouseBatteryStorageCapacity_v_PVPower"));
        avgcData.avgPTPanelSize_m2(getDouble(avgc, "avgPTPanelSize_m2"));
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
        avgcData.avgGasolineConsumptionCar_kWhpkm(getDouble(avgc, "avgGasolineConsumptionCar_kWhpkm"));
        avgcData.avgDieselConsumptionVan_kWhpkm(getDouble(avgc, "avgDieselConsumptionVan_kWhpkm"));
        avgcData.avgDieselConsumptionTruck_kWhpkm(getDouble(avgc, "avgDieselConsumptionTruck_kWhpkm"));
        avgcData.avgHydrogenConsumptionCar_kWhpkm(getDouble(avgc, "avgHydrogenConsumptionCar_kWhpkm"));
        avgcData.avgHydrogenConsumptionVan_kWhpkm(getDouble(avgc, "avgHydrogenConsumptionVan_kWhpkm"));
        avgcData.avgHydrogenConsumptionTruck_kWhpkm(getDouble(avgc, "avgHydrogenConsumptionTruck_kWhpkm"));
        avgcData.avgAnnualTravelDistanceVan_km(getDouble(avgc, "avgAnnualTravelDistanceVan_km"));
        avgcData.minAnnualTravelDistanceSurveyVehicle_km(getDouble(avgc, "minAnnualTravelDistanceSurveyVehicle_km"));
        avgcData.gas_kWhpm3(getDouble(avgc, "gas_kWhpm3"));
        avgcData.avgHouseHeatingMethod(getEnum(avgc, OL_GridConnectionHeatingType.class, "avgHouseHeatingMethod"));
        avgcData.avgCompanyHeatingMethod(getEnum(avgc, OL_GridConnectionHeatingType.class, "avgCompanyHeatingMethod"));
        avgcData.avgCompanyElectricityConsumption_kWhpm2(getDouble(avgc, "avgCompanyElectricityConsumption_kWhpm2"));
        avgcData.avgCompanyGasConsumption_m3pm2(getDouble(avgc, "avgCompanyGasConsumption_m3pm2"));
        avgcData.avgHouseCookingMethod(getEnum(avgc, OL_HouseholdCookingMethod.class, "avgHouseCookingMethod"));
        avgcData.avgHouseGasConsumption_m3_yr(getDouble(avgc, "avgHouseGasConsumption_m3_yr"));
        avgcData.maxAvgHouseGasConsumptionOffset_m3pa(getDouble(avgc, "maxAvgHouseGasConsumptionOffset_m3pa"));
        avgcData.avgSpaceHeatingTotalGasConsumptionShare_fr(getDouble(avgc, "avgSpaceHeatingTotalGasConsumptionShare_fr"));
        avgcData.avgCookingTotalGasConsumptionShare_fr(getDouble(avgc, "avgCookingTotalGasConsumptionShare_fr"));
        avgcData.avgDHWTotalGasConsumptionShare_fr(getDouble(avgc, "avgDHWTotalGasConsumptionShare_fr"));
        avgcData.PBL_HeatingLossFactor_fr(getDouble(avgc, "PBL_HeatingLossFactor_fr"));
        avgcData.solarAbsorptionFloorSurfaceScalingFactor_fr(getDouble(avgc, "solarAbsorptionFloorSurfaceScalingFactor_fr"));
        avgcData.avgEfficiencyGasBurner_fr(getDouble(avgc, "avgEfficiencyGasBurner_fr"));
        avgcData.avgOutputTemperatureGasBurner_degC(getDouble(avgc, "avgOutputTemperatureGasBurner_degC"));
        avgcData.minGasBurnerOutputCapacity_kW(getDouble(avgc, "minGasBurnerOutputCapacity_kW"));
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
        avgcData.map_insulationLabel_lossfactorPerFloorSurface_WpKm2(getMap(avgc, "map_insulationLabel_lossfactorPerFloorSurface_WpKm2", new TypeReference<Map<OL_GridConnectionInsulationLabel, Double>>() {}));
        avgcData.map_insulationLabel_cooldownPeriod_hr(getMap(avgc, "map_insulationLabel_cooldownPeriod_hr", new TypeReference<Map<OL_GridConnectionInsulationLabel, Double>>() {}));
        avgcData.map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh(getMap(avgc, "map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh", new TypeReference<Map<OL_EnergyCarriers, Double>>() {}));
        avgcData.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh(getMap(avgc, "map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh", new TypeReference<Map<OL_EnergyCarriers, Double>>() {}));
        avgcData.economicAVGC(buildEconomicAVGC(project));
        return avgcData.build();
    }

    protected J_AVGC_Economic_data buildEconomicAVGC(LoaderProjectSettings project) {
        OL_GridOperator gridOperator = project.grid_operator();
        int year = project.start_year();
        List<EconomicValue> economicValues = readEconomicValues();

        J_AVGC_Economic_data economicAVGC = new J_AVGC_Economic_data();

        economicAVGC.setMap_avgCostOfEnergyCarrier_eurpkWh(getCarrierValues(economicValues, "map_avgCostOfEnergyCarrier_eurpkWh", year));
        economicAVGC.setMap_energyTaxesECImport_eurpkWh(getCarrierValues(economicValues, "map_energyTaxesECImport_eurpkWh", year));
        economicAVGC.setMap_bracketDependentEnergyTaxesECImport_eurpkWh(getBracketValues(economicValues, "map_bracketDependentEnergyTaxesECImport_eurpkWh", year));
        economicAVGC.setReductionInEnergyTaxes_eurpyr(getYearValue(economicValues, "reductionInEnergyTaxes_eurpyr", year));
        economicAVGC.setVAT_energy_fr(getSingleValue(economicValues, "VAT_energy_fr"));

        economicAVGC.setMap_avgAssetBaseCAPEX_eur(getAssetValues(economicValues, "map_avgAssetBaseCAPEX_eur"));
        economicAVGC.setMap_avgAssetSizeDependentCAPEX_eurpkW(getAssetValues(economicValues, "map_avgAssetSizeDependentCAPEX_eurpkW"));
        economicAVGC.setMap_avgAssetBaseOPEX_eurpyr(getAssetValues(economicValues, "map_avgAssetBaseOPEX_eurpyr"));
        economicAVGC.setMap_avgAssetSizeDependentOPEX_eurpkWpyr(getAssetValues(economicValues, "map_avgAssetSizeDependentOPEX_eurpkWpyr"));
        economicAVGC.setMap_avgAssetLifeTime_yr(getAssetValues(economicValues, "map_avgAssetLifeTime_yr"));
        economicAVGC.setVAT_CAPEXAndOPEX_fr(getSingleValue(economicValues, "VAT_CAPEXAndOPEX_fr"));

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

    ////Economic AVGC file reading

    protected List<EconomicValue> readEconomicValues() {
        Path file = DataReader.GENERIC_DATA_DIR.resolve(AVGC_ECONOMIC_DATA_FILE_NAME + ".xlsx");
        List<EconomicValue> values = new ArrayList<>();
        try (RowReader r = RowReader.openIfPresent(file)) {
            while (r.next()) {
                String name = r.getString("name");
                Double value = r.getDoubleN("value");
                if (name != null && value != null) {
                    values.add(new EconomicValue(
                            name,
                            r.getIntN("year"),
                            r.getEnum(OL_EnergyCarriers.class, "energy_carrier"),
                            r.getEnum(OL_EnergyTaxesBracket.class, "tax_bracket"),
                            r.getEnum(OL_EnergyAssetType.class, "asset_type"),
                            value
                    ));
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed reading economic AVGC data from " + file, e);
        }
        return values;
    }

    // A parameter that has numbers, but none for this year, gives null.
    protected Map<OL_EnergyCarriers, Double> getCarrierValues(List<EconomicValue> values, String name, int year) {
        Map<OL_EnergyCarriers, Double> carrierValues = null;
        for (EconomicValue value : getValues(values, name)) {
            if (value.year() != null && value.year() == year) {
                if (carrierValues == null) {
                    carrierValues = new LinkedHashMap<>();
                }
                carrierValues.put(value.energyCarrier(), value.value());
            }
        }
        return carrierValues;
    }

    protected Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>> getBracketValues(List<EconomicValue> values, String name, int year) {
        Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>> bracketValues = null;
        for (EconomicValue value : getValues(values, name)) {
            if (value.year() != null && value.year() == year) {
                if (bracketValues == null) {
                    bracketValues = new LinkedHashMap<>();
                }
                bracketValues.computeIfAbsent(value.energyCarrier(), carrier -> new LinkedHashMap<>()).put(value.taxBracket(), value.value());
            }
        }
        return bracketValues;
    }

    protected Double getYearValue(List<EconomicValue> values, String name, int year) {
        for (EconomicValue value : getValues(values, name)) {
            if (value.year() != null && value.year() == year) {
                return value.value();
            }
        }
        return null;
    }

    protected Map<OL_EnergyAssetType, Double> getAssetValues(List<EconomicValue> values, String name) {
        Map<OL_EnergyAssetType, Double> assetValues = new LinkedHashMap<>();
        for (EconomicValue value : getValues(values, name)) {
            assetValues.put(value.assetType(), value.value());
        }
        return assetValues;
    }

    protected double getSingleValue(List<EconomicValue> values, String name) {
        return getValues(values, name).get(0).value();
    }

    protected List<EconomicValue> getValues(List<EconomicValue> values, String name) {
        List<EconomicValue> valuesOfName = new ArrayList<>();
        for (EconomicValue value : values) {
            if (value.name().equals(name)) {
                valuesOfName.add(value);
            }
        }
        if (valuesOfName.isEmpty()) {
            throw new RuntimeException("Missing AVGC parameter '" + name + "' in " + AVGC_ECONOMIC_DATA_FILE_NAME);
        }
        return valuesOfName;
    }

    ////AVGC file reading

    protected Map<String, String> readAVGCValues() {
        Path file = DataReader.GENERIC_DATA_DIR.resolve(AVGC_DATA_FILE_NAME + ".xlsx");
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
            throw new RuntimeException("Missing AVGC parameter '" + name + "' in AVGC_data");
        }
        return Double.parseDouble(s);
    }

    protected int getInt(Map<String, String> values, String name) {
        return (int) Math.round(getDouble(values, name));
    }

    protected <E extends Enum<E>> E getEnum(Map<String, String> values, Class<E> cls, String name) {
        String s = values.get(name);
        if (s == null) {
            throw new RuntimeException("Missing AVGC parameter '" + name + "' in AVGC_data");
        }
        return Enum.valueOf(cls, s);
    }

    protected <T> T getMap(Map<String, String> values, String name, TypeReference<T> type) {
        String s = values.get(name);
        if (s == null) {
            throw new RuntimeException("Missing AVGC parameter '" + name + "' in AVGC_data");
        }
        try { return JSON.readValue(s, type); } catch (JacksonException e) { throw new RuntimeException("Failed parsing JSON map '" + name + "' in AVGC_data", e); }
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
