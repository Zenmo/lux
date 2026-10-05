package energy.lux.loader.datareader;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ColumnReader backed by a CSV file.
 * All columns are read eagerly in a single pass on construction, then served from memory.
 * Profile CSVs are all-numeric so no quoted-field handling is needed here (unlike CsvRowReader).
 */
class CsvColumnReader implements ColumnReader {

    private final List<String> headers = new ArrayList<>();
    private final Map<String, List<Double>> doubleColumns = new LinkedHashMap<>();
    private final Map<String, List<String>> stringColumns = new LinkedHashMap<>();

    CsvColumnReader(Path file) throws IOException {
        try (BufferedReader reader = new BufferedReader(new FileReader(file.toFile(), StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                return;
            }

            for (String h : headerLine.split(",")) {
                String header = h.trim();
                headers.add(header);
                doubleColumns.put(header, new ArrayList<>());
                stringColumns.put(header, new ArrayList<>());
            }

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(",", headers.size());
                for (int i = 0; i < headers.size(); i++) {
                    String val = (i < parts.length) ? parts[i].trim() : "";
                    String h = headers.get(i);
                    stringColumns.get(h).add(val);
                    try {
                        doubleColumns.get(h).add(Double.parseDouble(val));
                    } catch (NumberFormatException e) {
                        doubleColumns.get(h).add(Double.NaN);
                    }
                }
            }
        }
    }

    @Override
    public boolean hasColumn(String header) {
        return headers.contains(header);
    }

    @Override
    public List<String> columnNames() {
        return Collections.unmodifiableList(headers);
    }

    @Override
    public List<Double> readColumn(String header) {
        List<Double> col = doubleColumns.get(header);
        if (col == null) {
            throw new RuntimeException("Column '" + header + "' not found");
        }
        return col;
    }

    @Override
    public List<String> readStringColumn(String header) {
        List<String> col = stringColumns.get(header);
        if (col == null) {
            throw new RuntimeException("Column '" + header + "' not found");
        }
        return col;
    }

    @Override
    public void close() {} // nothing to close — data is in-memory
}
