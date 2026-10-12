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
import java.util.HashMap;
import java.util.Map;

/**
 * RowReader backed by an Excel (.xlsx) file via Apache POI.
 * The first sheet is used; the first row is the header.
 * Sparse rows (cells absent in XML) are handled correctly via column index lookup.
 * A formula cell is read as the value it shows, see {@link ExcelCells}.
 */
class ExcelRowReader implements RowReader {

    private final XSSFWorkbook workbook;
    private final Sheet sheet;
    private final Map<String, Integer> headerIndex = new HashMap<>();
    private final int lastRowNum;
    private int currentRowNum = 0;
    private Row currentRow;

    ExcelRowReader(Path file) throws IOException {
        this(file, null);
    }

    ExcelRowReader(Path file, String sheetName) throws IOException {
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
                if (cell != null && cell.getCellType() != CellType.BLANK) {
                    headerIndex.put(cell.getStringCellValue().trim(), i);
                }
            }
        }
        lastRowNum = sheet.getLastRowNum();
    }

    @Override
    public boolean next() {
        while (++currentRowNum <= lastRowNum) {
            currentRow = sheet.getRow(currentRowNum);
            if (currentRow != null) {
                return true;
            }
        }
        return false;
    }

    private Cell cell(String column) {
        Integer idx = headerIndex.get(column);
        if (idx == null) {
            return null;
        }
        return currentRow.getCell(idx);  // returns null for absent cells (sparse rows)
    }

    @Override
    public String getString(String column) {
        Cell c = cell(column);
        if (c == null || ExcelCells.shownType(c) == CellType.BLANK) {
            return null;
        }
        switch (ExcelCells.shownType(c)) {
            case STRING:  return c.getStringCellValue();
            case NUMERIC: {
                double v = c.getNumericCellValue();
                // Return as integer string when the value is a whole number (avoids "50.0" for house numbers)
                return (v == Math.floor(v) && !Double.isInfinite(v))
                        ? String.valueOf((long) v)
                        : String.valueOf(v);
            }
            case BOOLEAN: return String.valueOf(c.getBooleanCellValue());
            default:      return null;
        }
    }

    @Override
    public Double getDoubleN(String column) {
        Cell c = cell(column);
        if (c == null || ExcelCells.shownType(c) == CellType.BLANK) {
            return null;
        }
        if (ExcelCells.shownType(c) == CellType.NUMERIC) {
            return c.getNumericCellValue();
        }
        if (ExcelCells.shownType(c) == CellType.STRING) {
            String s = c.getStringCellValue().trim();
            return s.isEmpty() ? null : Double.parseDouble(s);
        }
        return null;
    }

    @Override
    public double getDouble(String column) {
        Double v = getDoubleN(column);
        if (v == null) {
            throw new RuntimeException("Expected numeric value in column '" + column + "' but cell was blank");
        }
        return v;
    }

    @Override
    public Integer getIntN(String column) {
        Double v = getDoubleN(column);
        return v == null ? null : (int) Math.round(v);
    }

    @Override
    public int getInt(String column) {
        Integer v = getIntN(column);
        if (v == null) {
            throw new RuntimeException("Expected integer value in column '" + column + "' but cell was blank");
        }
        return v;
    }

    @Override
    public Boolean getBooleanN(String column) {
        Cell c = cell(column);
        if (c == null || ExcelCells.shownType(c) == CellType.BLANK) {
            return null;
        }
        switch (ExcelCells.shownType(c)) {
            case BOOLEAN: return c.getBooleanCellValue();
            case NUMERIC: return c.getNumericCellValue() != 0.0;
            case STRING: {
                String s = c.getStringCellValue().trim().toLowerCase();
                if (s.isEmpty()) {
                    return null;
                }
                if (s.equals("true")  || s.equals("1") || s.equals("yes")) {
                    return true;
                }
                if (s.equals("false") || s.equals("0") || s.equals("no")) {
                    return false;
                }
                throw new RuntimeException("Cannot parse boolean '" + s + "' in column '" + column + "'");
            }
            default: return null;
        }
    }

    @Override
    public boolean getBoolean(String column) {
        Boolean v = getBooleanN(column);
        if (v == null) {
            throw new RuntimeException("Expected boolean value in column '" + column + "' but cell was blank");
        }
        return v;
    }

    @Override
    public <E extends Enum<E>> E getEnum(Class<E> cls, String column) {
        String s = getString(column);
        return (s == null || s.isEmpty()) ? null : Enum.valueOf(cls, s);
    }

    @Override
    public void close() {
        try { workbook.close(); } catch (IOException ignored) {}
    }
}
