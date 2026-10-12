package energy.lux.loader.datareader;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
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
     * <p>A formula without a stored result shows nothing and counts as blank. That happens when a program wrote
     * the file and Excel never calculated it. Without this check such a cell would read as zero.
     */
    static CellType shownType(Cell cell) {
        if (cell.getCellType() != CellType.FORMULA) {
            return cell.getCellType();
        }
        boolean hasStoredResult = ((XSSFCell) cell).getRawValue() != null;
        return hasStoredResult ? cell.getCachedFormulaResultType() : CellType.BLANK;
    }

    /**
     * The text a cell shows. A formula cell gives the text of its result, written the way a plain cell is.
     */
    static String shownText(Cell cell) {
        if (cell.getCellType() != CellType.FORMULA) {
            return cell.toString();
        }
        switch (shownType(cell)) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                return Double.toString(cell.getNumericCellValue());
            case BOOLEAN:
                return cell.getBooleanCellValue() ? "TRUE" : "FALSE";
            default:
                return "";
        }
    }
}
