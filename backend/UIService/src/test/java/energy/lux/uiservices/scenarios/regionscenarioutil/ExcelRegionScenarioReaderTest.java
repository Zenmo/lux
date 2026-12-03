package energy.lux.uiservices.scenarios.regionscenarioutil;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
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
