package energy.lux.uiservices.scenarios.regionscenarioutil;

import energy.lux.engine.gridconnections.GCNeighborhood;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExcelRegionScenarioReaderTest {

    @TempDir
    Path dir;

    @Test
    void skipsHeadingsAndBlankRows() throws IOException {
        Path file = write(new String[][]{
                {"municipality_name", "Ede", "Totaal"},
                {"municipality_code", "GM0228", "Totaal"},
                {"Houses", null, null},
                {"heatSavings_households_fr", "ETM", "0.2"},
                {null, null, null},
                {"Flex", null, null},
                {"gridBatteryCapacity_kWh", "500", "ETM"},
        });

        Map<String, ExcelRegionScenarioReader.MunicipalityColumn> byCode = read(file);

        ExcelRegionScenarioReader.MunicipalityColumn ede = byCode.get("GM0228").withFallback(byCode.get("Totaal"));
        assertEquals(0.2, ede.getDoubleN("heatSavings_households_fr"));
        assertEquals(500.0, ede.getDoubleN("gridBatteryCapacity_kWh"));
        assertNull(byCode.get("Totaal").getDoubleN("gridBatteryCapacity_kWh"));
        RuntimeException e = assertThrows(RuntimeException.class, () -> ede.getDoubleN("Houses"));
        assertTrue(e.getMessage().contains("No row 'Houses' with values"), e.getMessage());
    }

    @Test
    void partlyBlankRowIsAnError() throws IOException {
        Path file = write(new String[][]{
                {"municipality_name", "Ede", "Totaal"},
                {"municipality_code", "GM0228", "Totaal"},
                {"Houses", null, null},
                {"heatSavings_households_fr", null, "0.2"},
        });

        RuntimeException e = assertThrows(RuntimeException.class, () -> read(file));
        assertTrue(e.getMessage().contains("Blank cell for 'heatSavings_households_fr' of Ede"), e.getMessage());
    }

    /** The rows ExcelScenarioOverrides reads, besides gridBatteryCapacity_kWh; the sheet must have each of them. */
    private static final String[] OTHER_OVERRIDE_ROWS = {
            "V2GActive", "avgCarsAvailableForV2G_fr", "avgV2GBatteryCapacityAvailable_fr", "chargingAttitude", "curtailment",
            "dieselCars_households_pct", "dieselTrucks_companies_pct", "dieselVans_companies_pct", "districtHeating_agriculture_fr",
            "districtHeating_households_fr", "districtHeating_industry_fr", "districtHeating_services_fr", "electricCars_households_pct",
            "electricHeatPump_agriculture_fr", "electricHeatPump_households_fr", "electricHeatPump_industry_fr",
            "electricHeatPump_services_fr", "electricTrucks_companies_pct", "electricVans_companies_pct",
            "electricitySavings_agriculture_fr", "electricitySavings_households_fr", "electricitySavings_ict_fr",
            "electricitySavings_industry_fr", "electricitySavings_services_fr", "gridBatteryOperationMode", "gridCapacityDelivery_kW",
            "gridCapacityDelivery_kW_visual", "gridCapacityFeedIn_kW", "hasLocalBalanceEMS", "heatDemandGrowth_households_fr",
            "heatDemandGrowth_industry_fr", "heatDemandGrowth_services_fr", "heatSavings_agriculture_fr", "heatSavings_households_fr",
            "heatSavings_industry_fr", "heatSavings_services_fr", "hybridHeatPumpCOPThreshold", "hybridHeatPump_agriculture_fr",
            "hybridHeatPump_households_fr", "hybridHeatPump_industry_fr", "hybridHeatPump_services_fr",
            "hydrogenConsumptionFractionOfHeatConsumption_industry_fr", "hydrogenTrucks_companies_pct", "hydrogenVans_companies_pct",
            "lowTempHeatgrid_households_fr", "lowTempHeatgrid_services_fr", "mobilitySavings_companies_fr",
            "mobilitySavings_households_fr", "naturalGasBurner_agriculture_fr", "naturalGasBurner_households_fr",
            "naturalGasBurner_industry_fr", "naturalGasBurner_services_fr", "rooftopPV_companies_kW", "rooftopPV_households_kW",
            "solarOnLandPower_kW", "totalHouseholdBatteryCapacity_kWh", "windPower_kW"
    };

    @Test
    void excelGridBatteryStorageGetsPowerAtTheEtmHours() throws IOException {
        List<String[]> cells = new ArrayList<>(List.of(
                new String[]{"municipality_name", "Ede", "Totaal"},
                new String[]{"municipality_code", "GM0228", "Totaal"},
                new String[]{"gridBatteryCapacity_kWh", "8000", "ETM"}));
        for (String row : OTHER_OVERRIDE_ROWS) {
            cells.add(new String[]{row, "ETM", "ETM"});
        }
        Path file = write(cells.toArray(String[][]::new));
        GCNeighborhood nbh = new GCNeighborhood();
        nbh.p_gridConnectionID = "nbh";
        nbh.p_municipalityCode = "GM0228";
        nbh.p_nbHouseholds = 100;
        ETMScenarioData etm = ETMScenarioData.builder()
                .capacity_of_energy_flexibility_mv_batteries_electricity_MW(0)
                .volume_of_energy_flexibility_mv_batteries_electricity_h(4)
                .build();
        Map<String, ExcelRegionScenarioReader.MunicipalityColumn> byCode = read(file);
        ExcelScenarioOverrides overrides = new ExcelScenarioOverrides(Map.of("GM0228", byCode.get("GM0228")), byCode.get("Totaal"), List.of(nbh));

        GCNBHScenarioSettings settings = overrides.apply(nbh, GCNBHScenarioSettings.builder().build(), etm);

        assertEquals(8000.0, settings.gridBatteryCapacity_kWh(), 1e-9);
        assertEquals(2000.0, settings.gridBatteryPower_kW(), 1e-9);
    }

    private Map<String, ExcelRegionScenarioReader.MunicipalityColumn> read(Path file) throws IOException {
        List<ExcelRegionScenarioReader.MunicipalityColumn> columns = new ExcelRegionScenarioReader().readColumns(file, "Scenario");
        return columns.stream().collect(Collectors.toMap(ExcelRegionScenarioReader.MunicipalityColumn::municipalityCode, Function.identity()));
    }

    /** A workbook with one sheet, Scenario; null leaves the cell out. */
    private Path write(String[][] cells) throws IOException {
        Path file = dir.resolve("RegionScenarios_Test.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook(); OutputStream out = Files.newOutputStream(file)) {
            Sheet sheet = workbook.createSheet("Scenario");
            for (int r = 0; r < cells.length; r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < cells[r].length; c++) {
                    if (cells[r][c] != null) {
                        row.createCell(c).setCellValue(cells[r][c]);
                    }
                }
            }
            workbook.write(out);
        }
        return file;
    }
}
