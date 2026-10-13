package energy.lux.loader.datareader;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.xssf.usermodel.XSSFCell;

/**
 * What an Excel cell shows, as opposed to what it stores.
 *
 * <p>A formula cell stores its formula and, next to it, the result Excel calculated when the file was last
 * saved. Input files are filled in by hand, and a column is regularly a formula over another column (installed
 * power as a panel count times a factor, for example). The readers therefore treat a formula cell as the plain
 * value it displays. The formula is never recalculated here: the stored result is what the author saw in Excel.
 */
final class ExcelCells {
    private ExcelCells() {
    }

    /**
     * The type of the value a cell shows.
     *
     * <p>A formula without a stored result stops the read. Excel stores a result with every formula, so this only
     * happens when a program wrote the file and Excel never calculated it. Such a cell would otherwise read as
     * zero. An empty text is a result like any other: Excel stores it as a text without content.
     */
    static CellType shownType(Cell cell) {
        if (cell.getCellType() != CellType.FORMULA) {
            return cell.getCellType();
        }
        CellType resultType = cell.getCachedFormulaResultType();
        String storedResult = ((XSSFCell) cell).getRawValue();
        boolean isText = resultType == CellType.STRING;
        boolean hasStoredResult = storedResult != null && (isText || !storedResult.isEmpty());
        if (!hasStoredResult) {
            throw new RuntimeException(
                    "The formula in "
                    + describe(cell)
                    + " has no stored result. Open the file in Excel and save it again, so every formula is calculated."
            );
        }
        return resultType;
    }

    /**
     * Whether a cell shows nothing: either there is no cell at that place, or the cell is empty.
     *
     * <p>A row only holds the cells that were ever filled in, so a reader gets no cell at all for a gap in a row.
     */
    static boolean isBlank(Cell cell) {
        return cell == null || shownType(cell) == CellType.BLANK;
    }

    /**
     * The text a cell shows. A formula cell gives the text of its result, written the way a plain cell is.
     *
     * <p>A formula that results in a date stops the read. A date is stored as a number, and writing it out the
     * way a plain date cell is written is not supported here.
     */
    static String shownText(Cell cell) {
        if (cell.getCellType() != CellType.FORMULA) {
            return cell.toString();
        }
        return switch (shownType(cell)) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    throw new RuntimeException(
                            "The formula in " + describe(cell) + " results in a date, which cannot be read as text."
                    );
                }
                yield Double.toString(cell.getNumericCellValue());
            }
            case BOOLEAN -> cell.getBooleanCellValue() ? "TRUE" : "FALSE";
            default -> "";
        };
    }

    /**
     * Where a cell is, for an error message.
     */
    private static String describe(Cell cell) {
        return "cell " + cell.getAddress().formatAsString() + " of sheet '" + cell.getSheet().getSheetName() + "'";
    }
}
