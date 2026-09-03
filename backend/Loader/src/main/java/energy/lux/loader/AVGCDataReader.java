package energy.lux.loader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.anylogic.engine.Utilities;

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
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsEnexis_2025;
import energy.lux.loader.datareader.RowReader;
import energy.lux.loader.ProjectSettings;

public class AVGCDataReader {

    protected final String AVGC_DATA_FILE_NAME = "AVGC_data";

    public AVGCDataReader() {}

    public J_AVGC_data buildAVGCData(ProjectSettings project) {
        Map<String, String> avgc = readAVGCValues(project.dataPath());
        J_AVGC_data.J_AVGC_dataBuilder avgcData = J_AVGC_data.builder();
        avgcData.defaultPVOrientation(getEnum(avgc, OL_PVOrientation.class, "defaultPVOrientation"));
        avgcData.avgUtilityConnectionCapacity_kW(getDouble(avgc, "avgUtilityConnectionCapacity_kW"));
        avgcData.avgHouseConnectionCapacity_kW(getDouble(avgc, "avgHouseConnectionCapacity_kW"));
        avgcData.avgHouseElectricityConsumption_kWh_yr(getDouble(avgc, "avgHouseElectricityConsumption_kWh_yr"));
        avgcData.maxAvgHouseElectricityConsumptionOffset_kWhpa(getDouble(avgc, "maxAvgHouseElectricityConsumptionOffset_kWhpa"));
        avgcData.avgNrOfCarsPerHouse(getDouble(avgc, "avgNrOfCarsPerHouse"));
        avgcData.ratioEVHousePersonalCars(getDouble(avgc, "ratioEVHousePersonalCars"));
        avgcData.avgAnnualTravelDistanceSecondVSFirstCar_fr(0.6);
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
        avgcData.avgCOPHeatpump(getDouble(avgc, "avgCOPHeatpump"));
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
        avgcData.map_insulationLabel_lossfactorPerFloorSurface_WpKm2(Map.of(
                OL_GridConnectionInsulationLabel.A, 0.35,
                OL_GridConnectionInsulationLabel.B, 0.45,
                OL_GridConnectionInsulationLabel.C, 0.65,
                OL_GridConnectionInsulationLabel.D, 0.85,
                OL_GridConnectionInsulationLabel.E, 1.05,
                OL_GridConnectionInsulationLabel.F, 1.25,
                OL_GridConnectionInsulationLabel.G, 1.45
        ));
        avgcData.map_insulationLabel_cooldownPeriod_hr(Map.of(
                OL_GridConnectionInsulationLabel.A, 48.0,
                OL_GridConnectionInsulationLabel.B, 24.0,
                OL_GridConnectionInsulationLabel.C, 16.0,
                OL_GridConnectionInsulationLabel.D, 10.0,
                OL_GridConnectionInsulationLabel.E, 8.0,
                OL_GridConnectionInsulationLabel.F, 6.0,
                OL_GridConnectionInsulationLabel.G, 4.0
        ));
        avgcData.map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh(map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh);
        avgcData.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh(map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh);
        avgcData.economicAVGC(buildEconomicAvgc(project));
        return avgcData.build();
    }

    // ---------------------------------------------------------------- AVGC file reading

    protected Map<String, String> readAVGCValues(Path dataPath) {
        Path file = dataPath.getParent().resolve("data_Generic").resolve(AVGC_DATA_FILE_NAME + ".xlsx");
        Map<String, String> values = new HashMap<>();
        try (RowReader r = RowReader.openIfPresent(file)) {
            while (r.next()) {
                String name = r.getString("name");
                if (name != null) values.put(name, r.getString("value"));
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed reading AVGC data from " + file, e);
        }
        return values;
    }

    protected double getDouble(Map<String, String> values, String name) {
        String s = values.get(name);
        if (s == null) throw new RuntimeException("Missing AVGC parameter '" + name + "' in AVGC_data");
        return Double.parseDouble(s);
    }

    protected int getInt(Map<String, String> values, String name) {
        return (int) Math.round(getDouble(values, name));
    }

    protected <E extends Enum<E>> E getEnum(Map<String, String> values, Class<E> cls, String name) {
        String s = values.get(name);
        if (s == null) throw new RuntimeException("Missing AVGC parameter '" + name + "' in AVGC_data");
        return Enum.valueOf(cls, s);
    }

    private static final Map<OL_GridOperator, Map<Integer, Class<? extends I_GridOperatorTariffs>>> map_gridOperatorTarrifs = Map.of(
      	OL_GridOperator.ENEXIS, Map.of(
	       2025, GridOperatorTariffsEnexis_2025.class,
	       2024, GridOperatorTariffsEnexis_2025.class,
	       2023, GridOperatorTariffsEnexis_2025.class
		)
	);


    private static final Map<Integer, Map<OL_EnergyCarriers, Double>> map_avgCostOfEnergyCarrier_eurpkWh = Map.of(
		2025, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.0850,
		       OL_EnergyCarriers.HEAT, 0.1576,
		       OL_EnergyCarriers.METHANE, 0.0407,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.1864,
		       OL_EnergyCarriers.HYDROGEN, 0.066
		),
		2024, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.078,
		       OL_EnergyCarriers.HEAT, 0.1681,
		       OL_EnergyCarriers.METHANE, 0.0346,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.189,
		       OL_EnergyCarriers.HYDROGEN, 0.06
		),
		2023, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.097,
		       OL_EnergyCarriers.HEAT, 0.1706,
		       OL_EnergyCarriers.METHANE, 0.0396,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.1843,
		       OL_EnergyCarriers.HYDROGEN, 0.075
		)
);

    private static final Map<Integer, Map<OL_EnergyCarriers, Double>> map_energyTaxesECImport_eurpkWh = Map.of(
      	2025, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04367,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		),
		2024, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04255,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		),
		2023, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04255,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		)
	);

    private static final Map<Integer, Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>>> map_bracketDependentEnergyTaxesECImport_eurpkWh = Map.of(
2026, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.09161,
        OL_EnergyTaxesBracket.BRACKET_2, 0.09161,
        OL_EnergyTaxesBracket.BRACKET_3, 0.06671,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03735,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00379
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.60066,
        OL_EnergyTaxesBracket.BRACKET_2, 0.60066,
        OL_EnergyTaxesBracket.BRACKET_3, 0.33085,
        OL_EnergyTaxesBracket.BRACKET_4, 0.21396,
        OL_EnergyTaxesBracket.BRACKET_5, 0.05313
    )
),
2025, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.10154,
        OL_EnergyTaxesBracket.BRACKET_2, 0.10154,
        OL_EnergyTaxesBracket.BRACKET_3, 0.06937,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03868,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00321
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.57816,
        OL_EnergyTaxesBracket.BRACKET_2, 0.57816,
        OL_EnergyTaxesBracket.BRACKET_3, 0.31573,
        OL_EnergyTaxesBracket.BRACKET_4, 0.20347,
        OL_EnergyTaxesBracket.BRACKET_5, 0.05385
    )
),
2024, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.10880,
        OL_EnergyTaxesBracket.BRACKET_2, 0.10880,
        OL_EnergyTaxesBracket.BRACKET_3, 0.09037,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03943,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00254
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.58301,
        OL_EnergyTaxesBracket.BRACKET_2, 0.58301,
        OL_EnergyTaxesBracket.BRACKET_3, 0.22378,
        OL_EnergyTaxesBracket.BRACKET_4, 0.12855,
        OL_EnergyTaxesBracket.BRACKET_5, 0.04886
    )
),
2023, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.12599,
        OL_EnergyTaxesBracket.BRACKET_2, 0.12599,
        OL_EnergyTaxesBracket.BRACKET_3, 0.10046,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03942,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00115
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.48980,
        OL_EnergyTaxesBracket.BRACKET_2, 0.48980,
        OL_EnergyTaxesBracket.BRACKET_3, 0.09621,
        OL_EnergyTaxesBracket.BRACKET_4, 0.05109,
        OL_EnergyTaxesBracket.BRACKET_5, 0.03919
    )
)
);

    private static final Map<Integer, Double> p_reductionInEnergyTaxes_eurpyr = Map.of(
   2026, 519.80,
   2025, 524.95,
   2024, 521.81,
   2023, 493.27
);

    private static final double VAT_energy_fr = 0.21;

    private static final Map<OL_EnergyAssetType, Double> map_avgAssetBaseCAPEX_eur = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 0.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 0.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 0.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 57_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 55_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 300_000.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 350_000.0)
);

    private static final Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentCAPEX_eurpkW = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 180.0/2.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 640.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 1800.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 600.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 1200.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 1300.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 15.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 800.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 500.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 8.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 9.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 0.0)
);

    private static final Map<OL_EnergyAssetType, Double> map_avgAssetBaseOPEX_eurpyr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 0.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 0.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 0.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 57_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 55_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 300_000.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 350_000.0)
);

    private static final Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentOPEX_eurpkWpyr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 8.0/2.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 10.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 30.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 15.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 25.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 35.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.15),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 24.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 15.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 30.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 3.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 0.0)
);

    private static final Map<OL_EnergyAssetType, Double> map_avgAssetLifeTime_yr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 15.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 30.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 20.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 25.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 25.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 20.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 20.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 20.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 25.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 25.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 30.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 15.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 12.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 12.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 12.0)
);

    private static final double VAT_CAPEXAndOPEX_fr = 0.21;

    private static final Map<OL_EnergyCarriers, Double> map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh = Map.of(
       OL_EnergyCarriers.ELECTRICITY, 0.0,
       OL_EnergyCarriers.HEAT, 0.0,
       OL_EnergyCarriers.METHANE, 0.202,
       OL_EnergyCarriers.PETROLEUM_FUEL, 0.264,
       OL_EnergyCarriers.HYDROGEN, 0.0,
       OL_EnergyCarriers.IRON_POWDER, 0.0
);

    private static final Map<OL_EnergyCarriers, Double> map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh = Map.of(
       OL_EnergyCarriers.ELECTRICITY, 0.349,
       OL_EnergyCarriers.HEAT, 0.095,
       OL_EnergyCarriers.METHANE, 0.244,
       OL_EnergyCarriers.PETROLEUM_FUEL, 0.312,
       OL_EnergyCarriers.HYDROGEN, 0.300
);

    protected J_AVGC_Economic_data buildEconomicAvgc(ProjectSettings project) {
        OL_GridOperator gridOperator = project.grid_operator();
        int year = project.start_year();

        J_AVGC_Economic_data economicAVGC = new J_AVGC_Economic_data();

        economicAVGC.setMap_avgCostOfEnergyCarrier_eurpkWh(map_avgCostOfEnergyCarrier_eurpkWh.get(year));
        economicAVGC.setMap_energyTaxesECImport_eurpkWh(map_energyTaxesECImport_eurpkWh.get(year));
        economicAVGC.setMap_bracketDependentEnergyTaxesECImport_eurpkWh(map_bracketDependentEnergyTaxesECImport_eurpkWh.get(year));
        economicAVGC.setReductionInEnergyTaxes_eurpyr(p_reductionInEnergyTaxes_eurpyr.get(year));
        economicAVGC.setVAT_energy_fr(VAT_energy_fr);

        economicAVGC.setMap_avgAssetBaseCAPEX_eur(map_avgAssetBaseCAPEX_eur);
        economicAVGC.setMap_avgAssetSizeDependentCAPEX_eurpkW(map_avgAssetSizeDependentCAPEX_eurpkW);
        economicAVGC.setMap_avgAssetBaseOPEX_eurpyr(map_avgAssetBaseOPEX_eurpyr);
        economicAVGC.setMap_avgAssetSizeDependentOPEX_eurpkWpyr(map_avgAssetSizeDependentOPEX_eurpkWpyr);
        economicAVGC.setMap_avgAssetLifeTime_yr(map_avgAssetLifeTime_yr);
        economicAVGC.setVAT_CAPEXAndOPEX_fr(VAT_CAPEXAndOPEX_fr);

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

}
