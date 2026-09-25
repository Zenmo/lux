package energy.lux.loader.datareader;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * RowReader backed by a CSV file.
 * Handles RFC-4180 double-quoted fields, which is necessary for columns like
 * 'polygon' that contain embedded commas (e.g. "Polygon ((4.70 52.51, ...))").
 * Empty (or whitespace-only) cells map to null.
 *
 * The separator is taken from the header line: ';' when that line contains more
 * semicolons than commas outside quotes, ',' otherwise. Comma files -- every project
 * file this loader has read so far -- are unaffected; the region-model exports, which
 * are semicolon-separated because their own fields contain commas, now read too.
 */
class CsvRowReader implements RowReader {

    private static final String NOT_AVAILABLE = "n.a.";
    private static final double MISSING_SENTINEL = -99999.0;

    private final BufferedReader reader;
    private final Map<String, Integer> headerIndex = new HashMap<>();
    private final char separator;
    private String[] currentRow;

    CsvRowReader(Path file) throws IOException {
        reader = new BufferedReader(new FileReader(file.toFile(), StandardCharsets.UTF_8));
        String headerLine = reader.readLine();
        separator = detectSeparator(headerLine);
        if (headerLine != null) {
            String[] headers = parseCsvLine(headerLine);
            for (int i = 0; i < headers.length; i++) {
                headerIndex.put(headers[i].trim(), i);
            }
        }
    }

    /** ';' when the header has more semicolons than commas outside quotes, ',' otherwise. */
    private static char detectSeparator(String headerLine) {
        if (headerLine == null) return ',';
        int semicolons = 0, commas = 0;
        boolean inQuotes = false;
        for (int i = 0; i < headerLine.length(); i++) {
            char ch = headerLine.charAt(i);
            if (ch == '"') inQuotes = !inQuotes;
            else if (inQuotes) continue;
            else if (ch == ';') semicolons++;
            else if (ch == ',') commas++;
        }
        return semicolons > commas ? ';' : ',';
    }

    @Override
    public boolean next() {
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    currentRow = parseCsvLine(line);
                    return true;
                }
            }
            return false;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private String rawValue(String column) {
        Integer idx = headerIndex.get(column);
        if (idx == null || currentRow == null || idx >= currentRow.length) return null;
        String v = currentRow[idx].trim();
        return v.isEmpty() ? null : v;
    }

    @Override
    public String getString(String column) {
        return rawValue(column);
    }

    /**
     * "n.a." is how the region-model exports write a numeric they have no value for -- verified in
     * kerncijfers_buurten_2024 (aantal_publieke_laadpalen, every row) and transformers.csv. It is read as
     * null here, on the numeric path only: getString still hands back the literal cell.
     *
     * -99999 is the same thing in the other spelling, and by far the more common one: 731940 cells across
     * 70 columns of kerncijfers_buurten_2024 carry it. Only that exact value is treated as missing, never
     * "any negative": windturbines_{jaar}.csv's x is a real RD coordinate that is negative for 173 offshore
     * turbines, and kerncijfers_gemeenten's *_afwijking_pct is a signed deviation, so clamping every
     * negative would silently corrupt both.
     */
    @Override
    public Double getDoubleN(String column) {
        String s = rawValue(column);
        if (s == null || s.equalsIgnoreCase(NOT_AVAILABLE)) return null;
        double value = Double.parseDouble(decimalNormalised(s));
        return value == MISSING_SENTINEL ? null : value;
    }

    /**
     * Turns a Dutch-formatted number into one Double.parseDouble accepts, for ';'-separated files only.
     * The two travel together: a file cannot use the comma as both decimal separator and field
     * separator, so a ';' file is the NL convention ("1234,5" and "1.234,5") and a ',' file is not —
     * there a comma inside a value can only be a thousands separator, and is left alone.
     */
    private String decimalNormalised(String s) {
        if (separator != ';' || s.indexOf(',') < 0) return s;
        // "1.234,5": '.' groups thousands, ',' is the decimal point. "1234,5": ',' is the decimal point.
        return s.indexOf('.') < 0 ? s.replace(',', '.') : s.replace(".", "").replace(',', '.');
    }

    @Override
    public double getDouble(String column) {
        Double v = getDoubleN(column);
        if (v == null) throw new RuntimeException("Expected numeric value in column '" + column + "' but cell was blank or n.a.");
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
        if (v == null) throw new RuntimeException("Expected integer value in column '" + column + "' but cell was blank or n.a.");
        return v;
    }

    @Override
    public Boolean getBooleanN(String column) {
        String s = rawValue(column);
        if (s == null) return null;
        switch (s.toLowerCase()) {
            case "true":  case "1": case "yes": return true;
            case "false": case "0": case "no":  return false;
        }
        throw new RuntimeException("Cannot parse boolean '" + s + "' in column '" + column + "'");
    }

    @Override
    public boolean getBoolean(String column) {
        Boolean v = getBooleanN(column);
        if (v == null) throw new RuntimeException("Expected boolean value in column '" + column + "' but cell was blank");
        return v;
    }

    @Override
    public <E extends Enum<E>> E getEnum(Class<E> cls, String column) {
        String s = rawValue(column);
        return (s == null || s.isEmpty()) ? null : Enum.valueOf(cls, s);
    }

    @Override
    public void close() {
        try { reader.close(); } catch (IOException ignored) {}
    }

    /** Parse one CSV line per RFC 4180: separator-delimited, double-quoted fields allowed. */
    private String[] parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    // Two consecutive quotes inside a quoted field = escaped literal quote
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        sb.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    sb.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == separator) {
                    fields.add(sb.toString());
                    sb.setLength(0);
                } else {
                    sb.append(ch);
                }
            }
        }
        fields.add(sb.toString());
        return fields.toArray(new String[0]);
    }
}
