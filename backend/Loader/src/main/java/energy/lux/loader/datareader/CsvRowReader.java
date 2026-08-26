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
 */
class CsvRowReader implements RowReader {

    private final BufferedReader reader;
    private final Map<String, Integer> headerIndex = new HashMap<>();
    private String[] currentRow;

    CsvRowReader(Path file) throws IOException {
        reader = new BufferedReader(new FileReader(file.toFile(), StandardCharsets.UTF_8));
        String headerLine = reader.readLine();
        if (headerLine != null) {
            String[] headers = parseCsvLine(headerLine);
            for (int i = 0; i < headers.length; i++) {
                headerIndex.put(headers[i].trim(), i);
            }
        }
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

    @Override
    public Double getDoubleN(String column) {
        String s = rawValue(column);
        return s == null ? null : Double.parseDouble(s);
    }

    @Override
    public double getDouble(String column) {
        Double v = getDoubleN(column);
        if (v == null) throw new RuntimeException("Expected numeric value in column '" + column + "' but cell was blank");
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
        if (v == null) throw new RuntimeException("Expected integer value in column '" + column + "' but cell was blank");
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

    /** Parse one CSV line per RFC 4180: comma-separated, double-quoted fields allowed. */
    private static String[] parseCsvLine(String line) {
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
                } else if (ch == ',') {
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
