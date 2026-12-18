package energy.lux.uiservices.charts;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.energyassets.I_ProfileAsset;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAConsumption;
import energy.lux.engine.energyassets.J_EAEV;
import energy.lux.engine.energyassets.J_EAFuelVehicle;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import energy.lux.engine.managementclasses.energymanagements.J_EnergyManagementNBHLocalBalanceExternal;
import energy.lux.engine.managementclasses.energymanagements.J_EnergyManagementNBHLocalBalanceInternal;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_Sectors;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionCompanyRooftopPVSlider;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionGridBatteriesSlider;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionHouseholdBatteriesSlider;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionHouseholdRooftopPVSlider;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class RegionScenarioExport {
    private static final String SHEET_NAME = "Scenario export";
    private static final String FONT_NAME = "Satoshi Regular";
    private static final int ETM_KEY_COLUMN_WIDTH = 59 * 256;
    private static final int LABEL_COLUMN_WIDTH = 35 * 256;
    private static final String HOUSEHOLD_ELECTRICITY_DEMAND = "default_house_electricity_demand_fr";
    private static final String SERVICES_ELECTRICITY_DEMAND = "default_office_electricity_demand_fr";
    // Cooling share of the household and services base load (own asset with the cooling profile)
    private static final String HOUSEHOLD_COOLING_ELECTRICITY_DEMAND = "default_house_cooling_electricity_demand_fr";
    private static final String SERVICES_COOLING_ELECTRICITY_DEMAND = "default_office_cooling_electricity_demand_fr";
    private static final String INDUSTRY_ELECTRICITY_DEMAND = "default_industry_other_electricity_demand_fr";
    private static final String AGRICULTURE_ELECTRICITY_DEMAND = "default_agriculture_electricity_demand_fr";
    private static final String ICT_ELECTRICITY_DEMAND = "default_ict_electricity_demand_fr";
    // Grid losses per net electricity import, as in the ETM
    private static final double ELECTRICITY_GRID_LOSS_FR = 0.1123;

    private final XSSFWorkbook scenarioExportFile = new XSSFWorkbook();
    private int currentExportExcelColumnNumber = RegionScenarioExportData.getFirstScenarioColumn();

    public RegionScenarioExport() {
        Sheet sheet = scenarioExportFile.createSheet(SHEET_NAME);
        sheet.setColumnWidth(0, ETM_KEY_COLUMN_WIDTH);
        sheet.setColumnWidth(2, LABEL_COLUMN_WIDTH);
        f_writeRowLabels();
    }

    public byte[] f_createExport(String scenarioName, EnergyModel energyModel, J_RapidRunData data, List<GridConnection> gcList) {
        if (!f_checkIfScenarioNameIsFilledIn(scenarioName)) {
            throw new IllegalArgumentException("Cannot save a scenario without a name!");
        }
        f_writeScenarioToExcel(scenarioName, energyModel, data, gcList);
        byte[] exportFile = f_writeFile();
        currentExportExcelColumnNumber++;
        return exportFile;
    }

    public void f_clearScenarioExport() {
        int firstColumn = RegionScenarioExportData.getFirstScenarioColumn();
        int lastColumn = firstColumn + RegionScenarioExportData.getMaxNrOfScenarioExportsInOneFile();
        int firstRow = RegionScenarioExportData.getStartingRowOffset() + 1;
        int lastRow = RegionScenarioExportData.getLastScenarioExportRow() + 1;
        for (int column = firstColumn; column <= lastColumn; column++) {
            for (int row = firstRow; row <= lastRow; row++) {
                f_setCellValue("", RegionScenarioExportData.getSheetNumber(), row, column);
            }
        }
        currentExportExcelColumnNumber = firstColumn;
    }

    private void f_writeRowLabels() {
        CellStyle labelStyle = f_createLabelStyle(false);
        CellStyle headingStyle = f_createLabelStyle(true);
        int sheetNumber = RegionScenarioExportData.getSheetNumber();
        int startingRowOffset = RegionScenarioExportData.getStartingRowOffset();
        for (Map.Entry<Integer, RegionScenarioExportData.ExportRowLabel> rowLabel : RegionScenarioExportData.getExportRowLabelMap().entrySet()) {
            RegionScenarioExportData.ExportRowLabel label = rowLabel.getValue();
            String[] columns = {label.etmKey(), label.luxName(), label.label(), label.unit()};
            for (int column = 0; column < columns.length; column++) {
                if (columns[column] != null) {
                    Cell cell = f_setCellValue(columns[column], sheetNumber, rowLabel.getKey() + startingRowOffset, column + 1);
                    cell.setCellStyle(label.heading() ? headingStyle : labelStyle);
                }
            }
        }
    }

    private CellStyle f_createLabelStyle(boolean bold) {
        Font font = scenarioExportFile.createFont();
        font.setFontName(FONT_NAME);
        font.setBold(bold);
        CellStyle style = scenarioExportFile.createCellStyle();
        style.setFont(font);
        return style;
    }

    private boolean f_checkIfScenarioNameIsFilledIn(String scenarioName) {
        return scenarioName != null && !scenarioName.isBlank();
    }

    private void f_writeScenarioToExcel(String scenarioName, EnergyModel energyModel, J_RapidRunData data, List<GridConnection> gcList) {
        RegionScenarioExportData scenarioExport = f_createScenarioExportClass(scenarioName, energyModel, data, gcList);
        int sheetNumber = RegionScenarioExportData.getSheetNumber();
        int startingRowOffset = RegionScenarioExportData.getStartingRowOffset();

        for (Integer scenarioNameRow : RegionScenarioExportData.getScenarioNameRows()) {
            f_setCellValue(scenarioName, sheetNumber, scenarioNameRow + startingRowOffset, currentExportExcelColumnNumber);
        }

        Map<String, String> exportValuesMap = scenarioExport.getExportValuesMap();
        Map<String, Integer> exportRowNumberMap = RegionScenarioExportData.getExportRowNumberMap();
        for (String exportVariable : exportValuesMap.keySet()) {
            f_setCellValue(exportValuesMap.get(exportVariable), sheetNumber, exportRowNumberMap.get(exportVariable) + startingRowOffset, currentExportExcelColumnNumber);
        }
    }

    private Cell f_setCellValue(String value, int sheetNumber, int rowNumber, int columnNumber) {
        Sheet sheet = scenarioExportFile.getSheetAt(sheetNumber - 1);
        Row row = sheet.getRow(rowNumber - 1);
        if (row == null) {
            row = sheet.createRow(rowNumber - 1);
        }
        Cell cell = row.getCell(columnNumber - 1);
        if (cell == null) {
            cell = row.createCell(columnNumber - 1);
        }
        cell.setCellValue(value);
        return cell;
    }

    private byte[] f_writeFile() {
        try (ByteArrayOutputStream exportFile = new ByteArrayOutputStream()) {
            scenarioExportFile.write(exportFile);
            return exportFile.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed writing scenario export", e);
        }
    }

    private static RegionScenarioExportData f_createScenarioExportClass(String scenarioName, EnergyModel energyModel, J_RapidRunData data, List<GridConnection> gcList) {
        RegionScenarioExportData scenarioExport = new RegionScenarioExportData(scenarioName);
        f_fillExportWithEngineOutcomeValues(scenarioExport, data, gcList);
        f_fillExportWithScenarioSettingValues(scenarioExport, energyModel, gcList);
        return scenarioExport;
    }

    private static void f_fillExportWithEngineOutcomeValues(RegionScenarioExportData scenarioExport, J_RapidRunData data, List<GridConnection> gcList) {
        f_fillExportWithSectorSubdividedValues(scenarioExport, data, gcList);

        //Losses
        double electricityStorageLosses_MWh = f_assetLosses_MWh(gcList, OL_EnergyAssetType.STORAGE_ELECTRIC) + f_v2gLosses_MWh(gcList);
        double heatNetworkLosses_MWh = f_assetLosses_MWh(gcList, OL_EnergyAssetType.HEAT_DELIVERY_SET);
        scenarioExport.electricity_storage_losses_TJ = f_convertMWhToTJ(electricityStorageLosses_MWh);
        scenarioExport.electricity_curtailment_TJ = f_convertMWhToTJ(data.getTotalEnergyCurtailed_MWh());
        scenarioExport.heat_network_losses_TJ = f_convertMWhToTJ(heatNetworkLosses_MWh);
        scenarioExport.gas_boiler_losses_TJ = f_convertMWhToTJ(f_assetLosses_MWh(gcList, OL_EnergyAssetType.GAS_BURNER));
        scenarioExport.hydrogen_boiler_losses_TJ = f_convertMWhToTJ(f_assetLosses_MWh(gcList, OL_EnergyAssetType.HYDROGEN_BURNER));

        //Total EC demand. As in the ETM, the losses of batteries and heat networks are not final demand; those of boilers are.
        scenarioExport.final_demand_of_electricity_PJ = f_convertMWhToPJ(data.getTotalConsumption_MWh(OL_EnergyCarriers.ELECTRICITY) - electricityStorageLosses_MWh);
        scenarioExport.final_demand_of_heat_from_heat_network_PJ = f_convertMWhToPJ(data.getAccumulatedAssetFlow_MWh(OL_AssetFlowCategories.districtHeatDelivery_kW) - heatNetworkLosses_MWh);
        scenarioExport.final_demand_of_hydrogen_PJ = f_convertMWhToPJ(data.getTotalConsumption_MWh(OL_EnergyCarriers.HYDROGEN));
        scenarioExport.final_demand_of_natural_gas_PJ = f_convertMWhToPJ(data.getTotalConsumption_MWh(OL_EnergyCarriers.METHANE));
        scenarioExport.final_demand_of_oil_and_derivatives_PJ = f_convertMWhToPJ(data.getTotalConsumption_MWh(OL_EnergyCarriers.PETROLEUM_FUEL));
        scenarioExport.final_demand_of_ambient_energy_PJ = f_convertMWhToPJ(data.getTotalPrimaryEnergyProductionHeatpumps_MWh());

        f_fillExportWithProductionValuesAndAssets(scenarioExport, data, gcList);

        //Total EC import and export
        scenarioExport.natural_gas_net_imports_TJ = f_convertMWhToTJ(data.getTotalImport_MWh(OL_EnergyCarriers.METHANE) - data.getTotalExport_MWh(OL_EnergyCarriers.METHANE));
        scenarioExport.electricity_net_imports_TJ = f_convertMWhToTJ(data.getTotalImport_MWh(OL_EnergyCarriers.ELECTRICITY) - data.getTotalExport_MWh(OL_EnergyCarriers.ELECTRICITY));
        //The model has no grid losses: estimated here from the yearly net import, and in no other value
        scenarioExport.electricity_grid_losses_TJ = ELECTRICITY_GRID_LOSS_FR * Math.max(0, scenarioExport.electricity_net_imports_TJ);
        scenarioExport.hydrogen_net_imports_TJ = f_convertMWhToTJ(data.getTotalImport_MWh(OL_EnergyCarriers.HYDROGEN) - data.getTotalExport_MWh(OL_EnergyCarriers.HYDROGEN));
        scenarioExport.natural_gas_net_imports_2_TJ = f_convertMWhToTJ(data.getTotalImport_MWh(OL_EnergyCarriers.METHANE) - data.getTotalExport_MWh(OL_EnergyCarriers.METHANE));
        scenarioExport.oil_products_net_imports_TJ = f_convertMWhToTJ(data.getTotalImport_MWh(OL_EnergyCarriers.PETROLEUM_FUEL) - data.getTotalExport_MWh(OL_EnergyCarriers.PETROLEUM_FUEL));
        scenarioExport.electricity_imports_TJ = f_convertMWhToTJ(data.getTotalImport_MWh(OL_EnergyCarriers.ELECTRICITY));
        scenarioExport.electricity_exports_TJ = f_convertMWhToTJ(data.getTotalExport_MWh(OL_EnergyCarriers.ELECTRICITY));
        scenarioExport.hydrogen_imports_TJ = f_convertMWhToTJ(data.getTotalImport_MWh(OL_EnergyCarriers.HYDROGEN));
        scenarioExport.hydrogen_exports_TJ = f_convertMWhToTJ(data.getTotalExport_MWh(OL_EnergyCarriers.HYDROGEN));

        f_fillExportWithPeakValues(scenarioExport, data);
    }

    private static double f_assetLosses_MWh(List<GridConnection> gcList, OL_EnergyAssetType assetType) {
        return gcList.stream().mapToDouble(GC -> GC.v_rapidRunData.getAssetLosses_MWh(assetType)).sum();
    }

    private static double f_v2gLosses_MWh(List<GridConnection> gcList) {
        return gcList.stream().mapToDouble(GC -> GC.v_rapidRunData.getV2GLosses_MWh()).sum();
    }

    private static void f_fillExportWithScenarioSettingValues(RegionScenarioExportData scenarioExport, EnergyModel energyModel, List<GridConnection> gcList) {
        f_fillExportWithAssetCapacityValues(scenarioExport, energyModel, gcList);
        f_fillExportWithSliderShareSettings(scenarioExport, energyModel, gcList);
    }

    private static void f_fillExportWithSectorSubdividedValues(RegionScenarioExportData scenarioExport, J_RapidRunData data, List<GridConnection> gcList) {
        f_fillExportWithHouseholdSubdividedValues(scenarioExport, gcList);

        double totalEnergyConsumptionForHeating_Agriculture_kWh = 0;
        double totalElectricityConsumption_Agriculture_kWh = 0;
        double totalEnergyConsumptionForHeating_Industry_kWh = 0;
        double totalElectricityConsumption_Industry_kWh = 0;
        double totalEnergyConsumptionForHeating_Services_kWh = 0;
        double totalElectricityConsumption_Services_kWh = 0;
        double totalElectricityConsumption_ICT_kWh = 0;
        double totalElectricityForCooling_Services_kWh = 0;

        for (GridConnection GC : gcList) {
            totalElectricityConsumption_Agriculture_kWh += f_totalConsumption_kWh(GC, AGRICULTURE_ELECTRICITY_DEMAND);
            totalElectricityConsumption_Industry_kWh += f_totalConsumption_kWh(GC, INDUSTRY_ELECTRICITY_DEMAND);
            totalElectricityConsumption_Services_kWh += f_totalConsumption_kWh(GC, SERVICES_ELECTRICITY_DEMAND) + f_totalConsumption_kWh(GC, SERVICES_COOLING_ELECTRICITY_DEMAND);
            totalElectricityForCooling_Services_kWh += f_totalConsumption_kWh(GC, SERVICES_COOLING_ELECTRICITY_DEMAND);
            totalElectricityConsumption_ICT_kWh += f_totalConsumption_kWh(GC, ICT_ELECTRICITY_DEMAND);

            if (GC.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
                totalEnergyConsumptionForHeating_Agriculture_kWh += heatingManagement.getTotalAgricultreEnergyForHeating_kWh();
                totalEnergyConsumptionForHeating_Industry_kWh += heatingManagement.getTotalIndustryEnergyForHeating_kWh();
                totalEnergyConsumptionForHeating_Services_kWh += heatingManagement.getTotalServicesEnergyForHeating_kWh();
            }
        }

        scenarioExport.final_demand_from_agriculture_PJ = f_convertKWhToPJ(totalEnergyConsumptionForHeating_Agriculture_kWh + totalElectricityConsumption_Agriculture_kWh);
        scenarioExport.final_demand_from_industry_PJ = f_convertKWhToPJ(totalEnergyConsumptionForHeating_Industry_kWh + totalElectricityConsumption_Industry_kWh);
        scenarioExport.final_demand_from_buildings_PJ = f_convertKWhToPJ(totalEnergyConsumptionForHeating_Services_kWh + totalElectricityConsumption_Services_kWh + totalElectricityConsumption_ICT_kWh);
        scenarioExport.final_demand_of_electricity_ict_TJ = f_convertKWhToTJ(totalElectricityConsumption_ICT_kWh);
        scenarioExport.electricity_used_for_cooling_in_buildings_TJ = f_convertKWhToTJ(totalElectricityForCooling_Services_kWh);

        f_fillExportWithTransportValues(scenarioExport, data, gcList);
    }

    private static void f_fillExportWithHouseholdSubdividedValues(RegionScenarioExportData scenarioExport, List<GridConnection> gcList) {
        double totalElecBaseloadConsumptionHouseholds_kWh = 0;
        double totalElectricityForCooling_Households_kWh = 0;
        double householdHeatpumpConsumption_kWh = 0;
        double householdMethaneConsumption_kWh = 0;
        double totalHeatDeliveryFromHeatGridForHouses_kWh = 0;

        for (GridConnection GC : gcList) {
            totalElecBaseloadConsumptionHouseholds_kWh += f_totalConsumption_kWh(GC, HOUSEHOLD_ELECTRICITY_DEMAND) + f_totalConsumption_kWh(GC, HOUSEHOLD_COOLING_ELECTRICITY_DEMAND);
            totalElectricityForCooling_Households_kWh += f_totalConsumption_kWh(GC, HOUSEHOLD_COOLING_ELECTRICITY_DEMAND);
            if (GC.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
                householdHeatpumpConsumption_kWh += heatingManagement.getTotalHouseholdElectricityForHeatingConsumption_kWh();
                householdMethaneConsumption_kWh += heatingManagement.getTotalHouseholdMethaneForHeatingConsumption_kWh();
                totalHeatDeliveryFromHeatGridForHouses_kWh += heatingManagement.getTotalHouseholdDistrictHeatDelivery_kWh();
            }
        }

        scenarioExport.final_demand_of_electricity_in_households_TJ = f_convertKWhToTJ(totalElecBaseloadConsumptionHouseholds_kWh + householdHeatpumpConsumption_kWh);
        scenarioExport.electricity_used_for_cooling_in_households_TJ = f_convertKWhToTJ(totalElectricityForCooling_Households_kWh);
        scenarioExport.final_demand_of_natural_gas_in_households_TJ = f_convertKWhToTJ(householdMethaneConsumption_kWh);
        scenarioExport.final_demand_of_heat_from_heat_network_in_households_TJ = f_convertKWhToTJ(totalHeatDeliveryFromHeatGridForHouses_kWh);
        scenarioExport.final_demand_from_households_PJ = f_convertKWhToPJ(totalElecBaseloadConsumptionHouseholds_kWh + householdHeatpumpConsumption_kWh + householdMethaneConsumption_kWh + totalHeatDeliveryFromHeatGridForHouses_kWh);
    }

    private static void f_fillExportWithTransportValues(RegionScenarioExportData scenarioExport, J_RapidRunData data, List<GridConnection> gcList) {
        scenarioExport.final_demand_of_electricity_in_transport_TJ = f_convertMWhToTJ(data.getAccumulatedAssetFlow_MWh(OL_AssetFlowCategories.evChargingPower_kW) - data.getAccumulatedAssetFlow_MWh(OL_AssetFlowCategories.V2GPower_kW) - f_v2gLosses_MWh(gcList));
        scenarioExport.final_demand_of_oil_and_derivatives_in_transport_TJ = f_convertMWhToTJ(data.getAccumulatedAssetFlow_MWh(OL_AssetFlowCategories.petroleumFuelForTransport_kW));
        scenarioExport.final_demand_of_hydrogen_in_transport_TJ = f_convertMWhToTJ(data.getAccumulatedAssetFlow_MWh(OL_AssetFlowCategories.hydrogenForTransport_kW));
        scenarioExport.final_demand_from_transport_PJ = (scenarioExport.final_demand_of_electricity_in_transport_TJ + scenarioExport.final_demand_of_oil_and_derivatives_in_transport_TJ + scenarioExport.final_demand_of_hydrogen_in_transport_TJ) / 1000.0;
    }

    private static void f_fillExportWithProductionValuesAndAssets(RegionScenarioExportData scenarioExport, J_RapidRunData data, List<GridConnection> gcList) {
        scenarioExport.electricity_produced_from_solar_TJ = f_convertMWhToTJ(data.getAccumulatedAssetFlow_MWh(OL_AssetFlowCategories.pvProductionElectric_kW));
        scenarioExport.electricity_produced_from_wind_TJ = f_convertMWhToTJ(data.getAccumulatedAssetFlow_MWh(OL_AssetFlowCategories.windProductionElectric_kW));

        double totalHouseholdPV_kW = 0;
        double totalCompanyPV_kW = 0;
        double totalLargeScalePV_kW = 0;
        for (GridConnection GC : gcList) {
            for (J_EAProduction productionAsset : GC.c_productionAssets) {
                if (productionAsset.getName().equals(RegionHouseholdRooftopPVSlider.HOUSEHOLD_PV_NAME)) {
                    totalHouseholdPV_kW += productionAsset.getCapacityElectric_kW();
                } else if (productionAsset.getName().equals(RegionCompanyRooftopPVSlider.COMPANY_PV_NAME)) {
                    totalCompanyPV_kW += productionAsset.getCapacityElectric_kW();
                } else if (productionAsset.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                    totalLargeScalePV_kW += productionAsset.getCapacityElectric_kW();
                }
            }
        }

        double totalPVInstalled_kW = totalHouseholdPV_kW + totalCompanyPV_kW + totalLargeScalePV_kW;
        if (Math.abs(data.assetsMetaData.totalInstalledPVPower_kW - totalPVInstalled_kW) > 0.001) {
            traceln("WARNING, NOT ALL PV HAS BEEN FOUND, MIGHT BE WRONG SUBDIVISION!! ( " + data.assetsMetaData.totalInstalledPVPower_kW + " != " + totalPVInstalled_kW + " )");
        }

        double householdPVProductionFraction_fr = totalPVInstalled_kW > 0 ? totalHouseholdPV_kW / totalPVInstalled_kW : 0;
        double companyPVProductionFraction_fr = totalPVInstalled_kW > 0 ? totalCompanyPV_kW / totalPVInstalled_kW : 0;
        double largeScalePVProductionFraction_fr = totalPVInstalled_kW > 0 ? totalLargeScalePV_kW / totalPVInstalled_kW : 0;

        scenarioExport.land_use_solar_wind_solar_pv_households_electricity_output_TJ = householdPVProductionFraction_fr * scenarioExport.electricity_produced_from_solar_TJ;
        scenarioExport.land_use_solar_wind_solar_pv_buildings_electricity_output_TJ = companyPVProductionFraction_fr * scenarioExport.electricity_produced_from_solar_TJ;
        scenarioExport.land_use_solar_wind_solar_pv_plants_onshore_electricity_output_TJ = largeScalePVProductionFraction_fr * scenarioExport.electricity_produced_from_solar_TJ;
        scenarioExport.land_use_solar_wind_wind_inland_large_electricity_output_TJ = scenarioExport.electricity_produced_from_wind_TJ;

        scenarioExport.pv_rooftop_households_kWp = totalHouseholdPV_kW;
        scenarioExport.pv_rooftop_large_scale_kWp = totalCompanyPV_kW;
        scenarioExport.wind_on_land_kW = data.assetsMetaData.totalInstalledWindPower_kW;
    }

    private static void f_fillExportWithPeakValues(RegionScenarioExportData scenarioExport, J_RapidRunData data) {
        scenarioExport.electricity_grid_capacity_import_kW = data.getPeakDelivery_kW();
        scenarioExport.electricity_grid_capacity_export_kW = data.getPeakFeedin_kW();
        scenarioExport.heat_grid_capacity_kW = data.activeEnergyCarriers.contains(OL_EnergyCarriers.HEAT) ? data.getHighestBalance_kW(OL_EnergyCarriers.HEAT) : 0.0;
    }

    private static void f_fillExportWithAssetCapacityValues(RegionScenarioExportData scenarioExport, EnergyModel energyModel, List<GridConnection> gcList) {
        double totalHomeBatteryPower_kW = 0;
        double totalHomeBatteryCapacity_kWh = 0;
        double totalGridBatteryPower_kW = 0;
        double totalGridBatteryCapacity_kWh = 0;

        for (GridConnection GC : gcList) {
            if (GC instanceof GCNeighborhood NBH && NBH.p_batteryAsset != null && NBH.p_batteryAsset.getStorageCapacity_kWh() > 0) {
                double storageCapacity_kWh = NBH.p_batteryAsset.getStorageCapacity_kWh();
                double gridBatteryCapacity_kWh = RegionGridBatteriesSlider.gridBatteryCapacity_kWh(NBH);
                double homeBatteryCapacity_kWh = storageCapacity_kWh - gridBatteryCapacity_kWh;
                double homeBatteryPower_kW = RegionHouseholdBatteriesSlider.householdBatteryPower_kW(NBH);
                double batteryPower_kW = NBH.p_batteryAsset.getChargeCapacity_kW();

                totalGridBatteryCapacity_kWh += gridBatteryCapacity_kWh;
                totalGridBatteryPower_kW += Math.max(0.0, batteryPower_kW - homeBatteryPower_kW);
                totalHomeBatteryCapacity_kWh += homeBatteryCapacity_kWh;
                totalHomeBatteryPower_kW += homeBatteryPower_kW;
            }
        }

        scenarioExport.home_battery_power_kW = totalHomeBatteryPower_kW;
        scenarioExport.home_battery_capacity_kWh = totalHomeBatteryCapacity_kWh;
        scenarioExport.grid_battery_power_kW = totalGridBatteryPower_kW;
        scenarioExport.grid_battery_capacity_kWh = totalGridBatteryCapacity_kWh;
    }

    private static void f_fillExportWithSliderShareSettings(RegionScenarioExportData scenarioExport, EnergyModel energyModel, List<GridConnection> gcList) {
        f_fillExportWithSavingsAndThresholds(scenarioExport, energyModel, gcList);
        f_fillExportWithHeatingShares(scenarioExport, gcList);
        f_fillExportWithVehicleShares(scenarioExport, energyModel);
        f_fillExportWithFlexSettings(scenarioExport, gcList);
    }

    private static void f_fillExportWithSavingsAndThresholds(RegionScenarioExportData scenarioExport, EnergyModel energyModel, List<GridConnection> gcList) {
        double totalBaseHeat_households_kWh = 0;
        double totalSavedHeat_households_kWh = 0;
        double totalBaseHeat_services_kWh = 0;
        double totalSavedHeat_services_kWh = 0;
        double totalBaseHeat_industry_kWh = 0;
        double totalSavedHeat_industry_kWh = 0;
        double totalBaseElec_households_kWh = 0;
        double totalSavedElec_households_kWh = 0;
        double totalBaseElec_services_kWh = 0;
        double totalSavedElec_services_kWh = 0;
        double totalHybridCOPThreshold_weighted = 0;
        double totalDistanceScaling_households_fr = 0;
        int nbGCsWithCars = 0;

        for (GridConnection GC : gcList) {
            if (GC instanceof GCNeighborhood NBH && NBH.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
                I_ProfileAsset heatBase_households = heatingManagement.getHeatDemandProfile(OL_Sectors.HOUSEHOLDS, OL_GridConnectionHeatingType.GAS_BURNER);
                if (heatBase_households != null) {
                    double base_kWh = heatBase_households.getBaseConsumption_kWh();
                    totalBaseHeat_households_kWh += base_kWh;
                    totalSavedHeat_households_kWh += base_kWh * heatingManagement.getHeatSavings_fr(OL_Sectors.HOUSEHOLDS);
                    totalHybridCOPThreshold_weighted += base_kWh * heatingManagement.getHybridHeatpumpCOPThreshold();
                }

                I_ProfileAsset heatBase_services = heatingManagement.getHeatDemandProfile(OL_Sectors.SERVICES, OL_GridConnectionHeatingType.GAS_BURNER);
                if (heatBase_services != null) {
                    double base_kWh = heatBase_services.getBaseConsumption_kWh();
                    totalBaseHeat_services_kWh += base_kWh;
                    totalSavedHeat_services_kWh += base_kWh * heatingManagement.getHeatSavings_fr(OL_Sectors.SERVICES);
                }

                I_ProfileAsset heatBase_industry = heatingManagement.getHeatDemandProfile(OL_Sectors.INDUSTRY, OL_GridConnectionHeatingType.GAS_BURNER);
                if (heatBase_industry != null) {
                    double base_kWh = heatBase_industry.getBaseConsumption_kWh();
                    totalBaseHeat_industry_kWh += base_kWh;
                    totalSavedHeat_industry_kWh += base_kWh * heatingManagement.getHeatSavings_fr(OL_Sectors.INDUSTRY);
                }
            }

            J_EAConsumption elecHouseholds = f_findConsumptionAsset(GC, HOUSEHOLD_ELECTRICITY_DEMAND);
            if (elecHouseholds != null) {
                double base_kWh = elecHouseholds.getBaseConsumption_kWh();
                totalBaseElec_households_kWh += base_kWh;
                totalSavedElec_households_kWh += base_kWh * (1 - elecHouseholds.getProfileScaling_fr());
            }

            J_EAConsumption elecServices = f_findConsumptionAsset(GC, SERVICES_ELECTRICITY_DEMAND);
            if (elecServices != null) {
                double base_kWh = elecServices.getBaseConsumption_kWh();
                totalBaseElec_services_kWh += base_kWh;
                totalSavedElec_services_kWh += base_kWh * (1 - elecServices.getProfileScaling_fr());
            }

            I_Vehicle car = findFirst(GC.c_vehicleAssets, vehicle -> vehicle.getVehicleType() == OL_VehicleType.CAR);
            if (car != null) {
                totalDistanceScaling_households_fr += car.getTripTracker().getDistanceScaling_fr();
                nbGCsWithCars++;
            }
        }

        scenarioExport.heat_savings_households = totalBaseHeat_households_kWh > 0 ? totalSavedHeat_households_kWh / totalBaseHeat_households_kWh : 0;
        scenarioExport.heat_savings_utility = totalBaseHeat_services_kWh > 0 ? totalSavedHeat_services_kWh / totalBaseHeat_services_kWh : 0;
        scenarioExport.heat_savings_industry = totalBaseHeat_industry_kWh > 0 ? totalSavedHeat_industry_kWh / totalBaseHeat_industry_kWh : 0;
        scenarioExport.electricity_savings_households = totalBaseElec_households_kWh > 0 ? totalSavedElec_households_kWh / totalBaseElec_households_kWh : 0;
        scenarioExport.electricity_savings_utility = totalBaseElec_services_kWh > 0 ? totalSavedElec_services_kWh / totalBaseElec_services_kWh : 0;
        scenarioExport.mobility_kilometers_savings_households = nbGCsWithCars > 0 ? 1 - (totalDistanceScaling_households_fr / nbGCsWithCars) : 0;

        double hybridCOP = totalBaseHeat_households_kWh > 0 ? totalHybridCOPThreshold_weighted / totalBaseHeat_households_kWh : 3.5;
        double heatpumpOutput_degC = energyModel.avgc_data.avgOutputTemperatureElectricHeatpump_degC();
        double discriminant = 0.19 * 0.19 - 4 * 0.00126 * (8.74 - hybridCOP);
        scenarioExport.hybrid_heat_pump_cop_threshold = hybridCOP;
        scenarioExport.hybrid_heat_pump_gas_below_degC = discriminant >= 0 ? Double.valueOf(heatpumpOutput_degC - (0.19 - Math.sqrt(discriminant)) / (2 * 0.00126)) : null;
        scenarioExport.heat_pump_output_temperature_degC = heatpumpOutput_degC;
    }

    private static void f_fillExportWithHeatingShares(RegionScenarioExportData scenarioExport, List<GridConnection> gcList) {
        int totalHouses = 0;
        int totalServices = 0;
        int totalIndustries = 0;
        int totalAgricultures = 0;
        double totalIndustry_HydrogenUsedForHeating = 0;
        Map<OL_GridConnectionHeatingType, Double> households = new EnumMap<>(OL_GridConnectionHeatingType.class);
        Map<OL_GridConnectionHeatingType, Double> services = new EnumMap<>(OL_GridConnectionHeatingType.class);
        Map<OL_GridConnectionHeatingType, Double> industry = new EnumMap<>(OL_GridConnectionHeatingType.class);
        Map<OL_GridConnectionHeatingType, Double> agriculture = new EnumMap<>(OL_GridConnectionHeatingType.class);

        for (GridConnection GC : gcList) {
            if (GC instanceof GCNeighborhood NBH && NBH.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
                for (OL_GridConnectionHeatingType heatingType : List.of(OL_GridConnectionHeatingType.GAS_BURNER, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, OL_GridConnectionHeatingType.HYBRID_HEATPUMP, OL_GridConnectionHeatingType.DISTRICTHEAT, OL_GridConnectionHeatingType.LT_DISTRICTHEAT)) {
                    households.merge(heatingType, heatingManagement.getHeatingMethodShare_fr(OL_Sectors.HOUSEHOLDS, heatingType) * NBH.p_nbHouseholds, Double::sum);
                    services.merge(heatingType, heatingManagement.getHeatingMethodShare_fr(OL_Sectors.SERVICES, heatingType) * NBH.p_nbServices, Double::sum);
                    if (heatingType != OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
                        industry.merge(heatingType, heatingManagement.getHeatingMethodShare_fr(OL_Sectors.INDUSTRY, heatingType) * NBH.p_nbIndustry, Double::sum);
                        agriculture.merge(heatingType, heatingManagement.getHeatingMethodShare_fr(OL_Sectors.AGRICULTURE, heatingType) * NBH.p_nbAgriculture, Double::sum);
                    }
                }
                totalIndustry_HydrogenUsedForHeating += heatingManagement.getHeatingMethodShare_fr(OL_Sectors.INDUSTRY, OL_GridConnectionHeatingType.HYDROGENBURNER) * NBH.p_nbIndustry;
                totalHouses += NBH.p_nbHouseholds;
                totalServices += NBH.p_nbServices;
                totalIndustries += NBH.p_nbIndustry;
                totalAgricultures += NBH.p_nbAgriculture;
            }
        }

        scenarioExport.heat_supply_households_share_gas_boilers = f_share(households.get(OL_GridConnectionHeatingType.GAS_BURNER), totalHouses);
        scenarioExport.heat_supply_households_share_all_electric_heat_pump = f_share(households.get(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP), totalHouses);
        scenarioExport.heat_supply_households_share_hybrid_heat_pump = f_share(households.get(OL_GridConnectionHeatingType.HYBRID_HEATPUMP), totalHouses);
        scenarioExport.heat_supply_households_share_district_heating = f_share(households.get(OL_GridConnectionHeatingType.DISTRICTHEAT), totalHouses);
        scenarioExport.heat_supply_households_share_low_temp_district_heating = f_share(households.get(OL_GridConnectionHeatingType.LT_DISTRICTHEAT), totalHouses);
        scenarioExport.heat_supply_utility_share_gas_boilers = f_share(services.get(OL_GridConnectionHeatingType.GAS_BURNER), totalServices);
        scenarioExport.heat_supply_utility_share_all_electric_heat_pump = f_share(services.get(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP), totalServices);
        scenarioExport.heat_supply_utility_share_hybrid_heat_pump = f_share(services.get(OL_GridConnectionHeatingType.HYBRID_HEATPUMP), totalServices);
        scenarioExport.heat_supply_utility_share_district_heating = f_share(services.get(OL_GridConnectionHeatingType.DISTRICTHEAT), totalServices);
        scenarioExport.heat_supply_utility_share_low_temp_district_heating = f_share(services.get(OL_GridConnectionHeatingType.LT_DISTRICTHEAT), totalServices);
        scenarioExport.heat_supply_agriculture_share_gas_boilers = f_share(agriculture.get(OL_GridConnectionHeatingType.GAS_BURNER), totalAgricultures);
        scenarioExport.heat_supply_agriculture_share_all_electric_heat_pump = f_share(agriculture.get(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP), totalAgricultures);
        scenarioExport.heat_supply_agriculture_share_hybrid_heat_pump = f_share(agriculture.get(OL_GridConnectionHeatingType.HYBRID_HEATPUMP), totalAgricultures);
        scenarioExport.heat_supply_agriculture_share_district_heating = f_share(agriculture.get(OL_GridConnectionHeatingType.DISTRICTHEAT), totalAgricultures);
        scenarioExport.heat_supply_industry_share_gas_boilers = f_share(industry.get(OL_GridConnectionHeatingType.GAS_BURNER), totalIndustries);
        scenarioExport.heat_supply_industry_share_all_electric_heat_pump = f_share(industry.get(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP), totalIndustries);
        scenarioExport.heat_supply_industry_share_hybrid_heat_pump = f_share(industry.get(OL_GridConnectionHeatingType.HYBRID_HEATPUMP), totalIndustries);
        scenarioExport.heat_supply_industry_share_district_heating = f_share(industry.get(OL_GridConnectionHeatingType.DISTRICTHEAT), totalIndustries);
        scenarioExport.heat_supply_industry_share_hydrogen_boilers = f_share(totalIndustry_HydrogenUsedForHeating, totalIndustries);
    }

    private static void f_fillExportWithVehicleShares(RegionScenarioExportData scenarioExport, EnergyModel energyModel) {
        double nbDieselCars = 0;
        double nbDieselVans = 0;
        double nbDieselTrucks = 0;
        double nbElectricCars = 0;
        double nbElectricVans = 0;
        double nbElectricTrucks = 0;
        double nbHydrogenVans = 0;
        double nbHydrogenTrucks = 0;

        for (J_EA vehicle : energyModel.f_getEnergyAssets()) {
            if (vehicle instanceof J_EAFuelVehicle fuelVehicle) {
                if (fuelVehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE) {
                    nbDieselCars += fuelVehicle.getVehicleScaling_fr();
                } else if (fuelVehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VAN) {
                    nbDieselVans += fuelVehicle.getVehicleScaling_fr();
                } else if (fuelVehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK) {
                    nbDieselTrucks += fuelVehicle.getVehicleScaling_fr();
                } else if (fuelVehicle.getEAType() == OL_EnergyAssetType.HYDROGEN_VAN) {
                    nbHydrogenVans += fuelVehicle.getVehicleScaling_fr();
                } else if (fuelVehicle.getEAType() == OL_EnergyAssetType.HYDROGEN_TRUCK) {
                    nbHydrogenTrucks += fuelVehicle.getVehicleScaling_fr();
                }
            } else if (vehicle instanceof J_EAEV EV) {
                if (EV.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE) {
                    nbElectricCars += EV.getVehicleScaling_fr();
                } else if (EV.getEAType() == OL_EnergyAssetType.ELECTRIC_VAN) {
                    nbElectricVans += EV.getVehicleScaling_fr();
                } else if (EV.getEAType() == OL_EnergyAssetType.ELECTRIC_TRUCK) {
                    nbElectricTrucks += EV.getVehicleScaling_fr();
                }
            }
        }

        double totalNbOfCars = nbDieselCars + nbElectricCars;
        double totalNbOfVans = nbDieselVans + nbElectricVans + nbHydrogenVans;
        double totalNbOfTrucks = nbDieselTrucks + nbElectricTrucks + nbHydrogenTrucks;

        scenarioExport.cars_share_electric = f_share(nbElectricCars, totalNbOfCars);
        scenarioExport.cars_share_fossil_fuels = f_share(nbDieselCars, totalNbOfCars);
        scenarioExport.vans_share_electric = f_share(nbElectricVans, totalNbOfVans);
        scenarioExport.vans_share_fossil_fuels = f_share(nbDieselVans, totalNbOfVans);
        scenarioExport.vans_share_hydrogen = f_share(nbHydrogenVans, totalNbOfVans);
        scenarioExport.trucks_share_electric = f_share(nbElectricTrucks, totalNbOfTrucks);
        scenarioExport.trucks_share_fossil_fuels = f_share(nbDieselTrucks, totalNbOfTrucks);
        scenarioExport.trucks_share_hydrogen = f_share(nbHydrogenTrucks, totalNbOfTrucks);
    }

    private static void f_fillExportWithFlexSettings(RegionScenarioExportData scenarioExport, List<GridConnection> gcList) {
        Map<OL_ChargingAttitude, Integer> chargeModeCount = new EnumMap<>(OL_ChargingAttitude.class);
        boolean peakShavingEMSActive = false;

        for (GridConnection GC : gcList) {
            OL_ChargingAttitude chargingAttitude = GC.f_getCurrentChargingType();
            if (chargingAttitude != null) {
                chargeModeCount.merge(chargingAttitude, 1, Integer::sum);
            }
            if (GC.f_getEnergyManagement() instanceof J_EnergyManagementNBHLocalBalanceExternal || GC.f_getEnergyManagement() instanceof J_EnergyManagementNBHLocalBalanceInternal) {
                peakShavingEMSActive = true;
            }
        }

        scenarioExport.charging_strategy_electric_vehicles = chargeModeCount.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(OL_ChargingAttitude.SIMPLE);
        scenarioExport.Charging_strategy_grid_batteries = peakShavingEMSActive ? OL_BatteryOperationMode.LOCAL_BALANCING : OL_BatteryOperationMode.PRICE;
    }

    private static J_EAConsumption f_findConsumptionAsset(GridConnection GC, String assetName) {
        return findFirst(GC.c_consumptionAssets, EA -> EA.getAssetName().equals(assetName));
    }

    private static double f_totalConsumption_kWh(GridConnection GC, String assetName) {
        J_EAConsumption consumptionAsset = f_findConsumptionAsset(GC, assetName);
        return consumptionAsset != null ? consumptionAsset.getTotalConsumption_kWh() : 0.0;
    }

    private static Double f_share(Double part, double total) {
        if (total <= 0 || part == null) {
            return null;
        }
        return part / total;
    }

    private static double f_convertKWhToTJ(double kWh) {
        return kWh * 3.6e-6;
    }

    private static double f_convertKWhToPJ(double kWh) {
        return f_convertKWhToTJ(kWh) / 1000.0;
    }

    private static double f_convertMWhToTJ(double MWh) {
        return f_convertKWhToTJ(MWh * 1000);
    }

    private static double f_convertMWhToPJ(double MWh) {
        return f_convertKWhToPJ(MWh * 1000);
    }
}
