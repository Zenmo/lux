package energy.lux.loader.datareader;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

/**
 * What counts as an empty cell for the Excel readers.
 */
public class ExcelCellsTest {
    @Test
    void aGapInARowAndAnEmptiedCellAreBothBlank() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Row row = workbook.createSheet("solarfarms").createRow(1);
            Cell filled = row.createCell(0);
            filled.setCellValue(6);
            Cell emptied = row.createCell(1);
            emptied.setCellValue(6);
            emptied.setBlank();
            Cell gap = row.getCell(2);

            assertFalse(ExcelCells.isBlank(filled));
            assertTrue(ExcelCells.isBlank(emptied));
            assertTrue(ExcelCells.isBlank(gap));
        }
    }
}
