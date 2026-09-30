package energy.lux.loader.datareader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

/**
 * Row-oriented reader for asset/topology tables (buildings, grid nodes, etc.).
 * Call next() to advance to the next data row; use typed getters to read cells by column header.
 * Format (Excel or CSV) is detected by file extension.
 *
 * <p>Column headers are matched exactly (case-sensitive), so Excel/CSV headers must use the same
 * lowercase snake_case as the Lombok field names in the data record classes.
 */
public interface RowReader extends AutoCloseable {

    /** Advance to the next data row. Returns false when all rows are exhausted. */
    boolean next();

    /** Returns the raw string value of the cell, or null if the cell is blank/absent. */
    String getString(String column);

    /** Returns a Double, or null if the cell is blank. */
    Double getDoubleN(String column);

    /** Returns a primitive double. Throws if the cell is blank. */
    double getDouble(String column);

    /** Returns an Integer (rounding numeric values), or null if the cell is blank. */
    Integer getIntN(String column);

    /** Returns a primitive int. Throws if the cell is blank. */
    int getInt(String column);

    /**
     * Returns a Boolean, or null if the cell is blank.
     * Accepts numeric 1/0 and strings "true"/"false"/"yes"/"no" (case-insensitive).
     */
    Boolean getBooleanN(String column);

    /** Returns a primitive boolean. Throws if the cell is blank. */
    boolean getBoolean(String column);

    /**
     * Parses the cell string as an enum constant via Enum.valueOf.
     * Returns null if the cell is blank. The string must match the enum constant name exactly.
     * For columns requiring special mapping (e.g. energy labels via PBLUtil), read with
     * getString() and apply the mapping in the caller instead.
     */
    <E extends Enum<E>> E getEnum(Class<E> cls, String column);

    @Override
    void close();

    // ---------------------------------------------------------------- factory

    /**
     * Opens a RowReader for the given file. Format is detected by extension (.xlsx or .csv).
     * For Excel files, the first sheet is used.
     */
    static RowReader open(Path file) throws IOException {
        return open(file, null);
    }

    static RowReader open(Path file, String sheetName) throws IOException {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".xlsx")) {
            return new ExcelRowReader(file, sheetName);
        }
        if (name.endsWith(".csv")) {
            return new CsvRowReader(file);
        }
        throw new IllegalArgumentException("Unsupported file format: " + file);
    }

    /**
     * Returns an empty reader (next() always returns false) when the file does not exist,
     * otherwise delegates to open(). Used to make individual data files optional.
     */
    static RowReader openIfPresent(Path file) throws IOException {
        return Files.exists(file) ? open(file) : empty();
    }

    /** A reader that immediately returns false from next() — used for absent optional files. */
    static RowReader empty() {
        return new RowReader() {
            public boolean next()                                      { return false; }
            public String  getString(String c)                         { return null;  }
            public Double  getDoubleN(String c)                        { return null;  }
            public double  getDouble(String c)                         { return 0;     }
            public Integer getIntN(String c)                           { return null;  }
            public int     getInt(String c)                            { return 0;     }
            public Boolean getBooleanN(String c)                       { return null;  }
            public boolean getBoolean(String c)                        { return false; }
            public <E extends Enum<E>> E getEnum(Class<E> t, String c) { return null;  }
            public void close() {}
        };
    }
}
