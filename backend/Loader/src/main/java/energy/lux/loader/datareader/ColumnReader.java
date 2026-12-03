package energy.lux.loader.datareader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

/**
 * Column-oriented reader for time-series profile data.
 * Each column represents a complete time series; readColumn() returns all values for one column.
 * Format (Excel or CSV) is detected by file extension.
 *
 * <p>This is the column-wise counterpart to RowReader. Use it when the file is "tall"
 * (many rows, each a timestep) and you need one full series at a time — e.g. profiles data.
 */
public interface ColumnReader extends AutoCloseable {

    /** True if a column with this header exists in the file. */
    boolean hasColumn(String header);

    /** All column header names in file order. Used to enumerate dynamic columns (e.g. charger profiles). */
    List<String> columnNames();

    /** Read all numeric values for the named column, top-to-bottom, stopping at the first blank cell. */
    List<Double> readColumn(String header);

    /** Read a column whose values are strings rather than numbers (e.g. charger profile entries). */
    List<String> readStringColumn(String header);

    /**
     * readStringColumn(), but down to the last row instead of stopping at the first blank cell: a blank cell reads
     * as "". For sheets where a blank cell means something, such as a heading row. A CSV column already keeps its
     * blank cells, so only the Excel reader overrides this.
     */
    default List<String> readStringColumnWithBlanks(String header) {
        return readStringColumn(header);
    }

    /** readColumn() with an assertion that exactly 8760 values were read. */
    default List<Double> readHourlyYearColumn(String header) {
        List<Double> v = readColumn(header);
        if (v.size() != 8760) {
            throw new RuntimeException("Expected 8760 values for column '" + header + "', got " + v.size());
        }
        return v;
    }

    /** readColumn() with an assertion that exactly 35 040 values were read (quarter-hourly, 365 days). */
    default List<Double> readQuarterHourlyYearColumn(String header) {
        List<Double> v = readColumn(header);
        int expected = 365 * 24 * 4;
        if (v.size() != expected) {
            throw new RuntimeException("Expected " + expected + " values for column '" + header + "', got " + v.size());
        }
        return v;
    }

    @Override
    void close();

    // ---------------------------------------------------------------- factory

    /**
     * Opens an Excel ColumnReader for the named sheet.
     * If sheetName is null, the first sheet is used.
     */
    static ColumnReader openExcel(Path file, String sheetName) throws IOException {
        return new ExcelColumnReader(file, sheetName);
    }

    /** Opens a CSV ColumnReader (sheetName is not applicable for CSV). */
    static ColumnReader openCsv(Path file) throws IOException {
        return new CsvColumnReader(file);
    }

    /**
     * Opens the appropriate reader based on file extension (.xlsx or .csv).
     * For Excel files, sheetName selects the sheet (null = first sheet).
     */
    static ColumnReader open(Path file, String sheetName) throws IOException {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".xlsx")) {
            return openExcel(file, sheetName);
        }
        if (name.endsWith(".csv")) {
            return openCsv(file);
        }
        throw new IllegalArgumentException("Unsupported file format: " + file);
    }

    /**
     * Returns an empty reader when the file does not exist, otherwise delegates to open().
     * Used to make individual profile files optional.
     */
    static ColumnReader openIfPresent(Path file, String sheetName) throws IOException {
        return Files.exists(file) ? open(file, sheetName) : empty();
    }

    /** A reader that reports no columns and returns empty lists for all reads. */
    static ColumnReader empty() {
        return new ColumnReader() {
            public boolean hasColumn(String h)              { return false; }
            public List<String> columnNames()               { return Collections.emptyList(); }
            public List<Double> readColumn(String h)        { return Collections.emptyList(); }
            public List<String> readStringColumn(String h)  { return Collections.emptyList(); }
            public void close() {}
        };
    }
}
