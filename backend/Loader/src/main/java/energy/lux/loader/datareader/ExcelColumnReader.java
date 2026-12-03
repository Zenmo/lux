package energy.lux.loader.datareader;

import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ColumnReader backed by an Excel (.xlsx) file via Apache POI.
 * Reads one column at a time by scanning all rows in the sheet.
 * A formula cell is read as the value it shows, see {@link ExcelCells}.
 * Adapted from ExcelProfileReader (energy.lux.esdl.core).
 */
class ExcelColumnReader implements ColumnReader {

    private final XSSFWorkbook workbook;
    private final Sheet sheet;
    private final Map<String, Integer> headerIndex = new LinkedHashMap<>();

    ExcelColumnReader(Path file, String sheetName) throws IOException {
        try {
            // READ access: with the default READ_WRITE, close() re-serialises the whole
            // workbook back over the source file, which changes its bytes without changing
            // any data and shows up as a spurious git diff.
            workbook = new XSSFWorkbook(OPCPackage.open(file.toFile(), PackageAccess.READ));
        } catch (org.apache.poi.openxml4j.exceptions.InvalidFormatException e) {
            throw new IOException("Invalid Excel format: " + file, e);
        }
        sheet = (sheetName != null) ? workbook.getSheet(sheetName) : workbook.getSheetAt(0);
        if (sheet == null) {
            throw new RuntimeException("Sheet '" + sheetName + "' not found in " + file);
        }

        Row headerRow = sheet.getRow(0);
        if (headerRow != null) {
            for (int i = 0; i < headerRow.getLastCellNum(); i++) {
                Cell cell = headerRow.getCell(i);
                if (!ExcelCells.isBlank(cell)) {
                    headerIndex.put(cell.getStringCellValue().trim(), i);
                }
            }
        }
    }

    @Override
    public boolean hasColumn(String header) {
        return headerIndex.containsKey(header);
    }

    @Override
    public List<String> columnNames() {
        return new ArrayList<>(headerIndex.keySet());
    }

    @Override
    public List<Double> readColumn(String header) {
        int colIdx = requireColumnIndex(header);
        List<Double> result = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) {
                break;
            }
            Cell cell = row.getCell(colIdx);
            if (ExcelCells.isBlank(cell)) {
                break;
            }
            if (ExcelCells.shownType(cell) != CellType.NUMERIC) {
                throw new RuntimeException("Non-numeric cell at row " + i
                        + ", column '" + header + "', sheet '" + sheet.getSheetName() + "'");
            }
            result.add(cell.getNumericCellValue());
        }
        return result;
    }

    @Override
    public List<String> readStringColumn(String header) {
        int colIdx = requireColumnIndex(header);
        List<String> result = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) {
                break;
            }
            Cell cell = row.getCell(colIdx);
            if (ExcelCells.isBlank(cell)) {
                break;
            }
            result.add(ExcelCells.shownText(cell).trim());
        }
        return result;
    }

    @Override
    public List<String> readStringColumnWithBlanks(String header) {
        int colIdx = requireColumnIndex(header);
        List<String> result = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            Cell cell = row == null ? null : row.getCell(colIdx);
            result.add(ExcelCells.isBlank(cell) ? "" : ExcelCells.shownText(cell).trim());
        }
        return result;
    }

    private int requireColumnIndex(String header) {
        Integer idx = headerIndex.get(header);
        if (idx == null) {
            throw new RuntimeException("Column '" + header + "' not found in sheet '"
                    + sheet.getSheetName() + "'");
        }
        return idx;
    }

    @Override
    public void close() {
        try { workbook.close(); } catch (IOException ignored) {}
    }
}
