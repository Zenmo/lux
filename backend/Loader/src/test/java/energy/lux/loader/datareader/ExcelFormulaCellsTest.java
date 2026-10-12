package energy.lux.loader.datareader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Formula cells read like the plain values they show.
 *
 * <p>The files are built here rather than checked in, so each test states the exact cells it reads. A formula
 * gets its stored result the way Excel gives it one on save: by calculating it before the file is written.
 */
public class ExcelFormulaCellsTest {
    private static final double TOLERANCE = 1e-9;
    @TempDir
    Path directory;

    @Test
    void rowReaderHandsOutTheResultOfAFormula() throws IOException {
        Path file = directory.resolve("rows.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("solarfarms");
            header(sheet, "panel_count", "capacity_electric_kw", "gc_name", "initially_active");
            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue(6);
            calculatedFormula(row.createCell(1), "A2*0.25");
            calculatedFormula(row.createCell(2), "\"farm \"&A2");
            calculatedFormula(row.createCell(3), "A2>0");
            save(workbook, file);
        }

        try (RowReader reader = RowReader.open(file)) {
            assertTrue(reader.next());
            assertEquals(1.5, reader.getDouble("capacity_electric_kw"), TOLERANCE);
            assertEquals(1.5, reader.getDoubleN("capacity_electric_kw"), TOLERANCE);
            assertEquals(2, reader.getInt("capacity_electric_kw"));
            assertEquals("1.5", reader.getString("capacity_electric_kw"));
            assertEquals("farm 6", reader.getString("gc_name"));
            assertEquals(Boolean.TRUE, reader.getBooleanN("initially_active"));
            assertTrue(reader.getBoolean("initially_active"));
        }
    }

    @Test
    void aFormulaThatWasNeverCalculatedCountsAsBlank() throws IOException {
        Path file = directory.resolve("never-calculated.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("solarfarms");
            header(sheet, "panel_count", "capacity_electric_kw");
            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue(6);
            row.createCell(1).setCellFormula("A2*0.25");
            save(workbook, file);
        }

        try (RowReader reader = RowReader.open(file)) {
            assertTrue(reader.next());
            assertNull(reader.getDoubleN("capacity_electric_kw"));
            assertNull(reader.getString("capacity_electric_kw"));
            assertThrows(RuntimeException.class, () -> reader.getDouble("capacity_electric_kw"));
        }
    }

    @Test
    void columnReaderHandsOutTheResultsOfAFormulaColumn() throws IOException {
        Path file = directory.resolve("columns.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("profiles");
            header(sheet, "t_h", "demand_kw", "profile_name");
            for (int rowIndex = 1; rowIndex <= 3; rowIndex++) {
                String timeCell = "A" + (rowIndex + 1);
                Row row = sheet.createRow(rowIndex);
                row.createCell(0).setCellValue(rowIndex - 1);
                calculatedFormula(row.createCell(1), timeCell + "*2");
                calculatedFormula(row.createCell(2), "\"profile \"&" + timeCell);
            }
            save(workbook, file);
        }

        try (ColumnReader reader = ColumnReader.openExcel(file, "profiles")) {
            assertEquals(List.of(0.0, 2.0, 4.0), reader.readColumn("demand_kw"));
            assertEquals(List.of("profile 0", "profile 1", "profile 2"), reader.readStringColumn("profile_name"));
            // A number reads as the same text whether it was typed in or is the result of a formula.
            assertEquals(List.of("0.0", "1.0", "2.0"), reader.readStringColumn("t_h"));
            assertEquals(List.of("0.0", "2.0", "4.0"), reader.readStringColumn("demand_kw"));
        }
    }

    private static void header(Sheet sheet, String... names) {
        Row row = sheet.createRow(0);
        for (int i = 0; i < names.length; i++) {
            row.createCell(i).setCellValue(names[i]);
        }
    }

    /**
     * Writes a formula and calculates it, so the cell carries a stored result like a file saved by Excel.
     */
    private static void calculatedFormula(Cell cell, String formula) {
        cell.setCellFormula(formula);
        FormulaEvaluator evaluator = cell.getSheet().getWorkbook().getCreationHelper().createFormulaEvaluator();
        evaluator.evaluateFormulaCell(cell);
    }

    private static void save(XSSFWorkbook workbook, Path file) throws IOException {
        try (OutputStream out = Files.newOutputStream(file)) {
            workbook.write(out);
        }
    }
}
