package energy.lux.uiservices.scenarios.regionscenarioutil;

import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.loader.datareader.ColumnReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Reads the overrides of an ETM scenario from an Excel file, by convention RegionScenarios_{project}.xlsx in the
 * project's data folder.
 *
 * <p>Each sheet is one scenario (ScenarioA, ...). Column A holds the row names: municipality_name and
 * municipality_code first, then one row per setting of GCNBHScenarioSettings, named after its field. Every other
 * column is one municipality, plus a Totaal column whose name and code are both Totaal.
 *
 * <p>A cell holds the value of that setting for that municipality, or ETM to keep the value ETM gives. Like ETM's
 * values, a municipality value is for the municipality as a whole: ExcelScenarioOverrides spreads kW and kWh values
 * over its neighbourhoods.
 *
 * <p>A row with a name in column A and every other cell blank is a heading (Houses, Flex, ...) and is skipped, as is
 * a row that is blank throughout. So the settings can be grouped and put in any order: they are found by name.
 *
 * <p>Read with the Loader's ColumnReader, so a formula cell is read as the value it shows. Every cell of a setting row
 * must be filled in, with a value or with ETM: a blank cell is an error, not a default.
 */
public class ExcelRegionScenarioReader {

    public static final String TOTAL_CODE = "Totaal";

    private static final String MUNICIPALITY_NAME = "municipality_name";
    private static final String MUNICIPALITY_CODE = "municipality_code";
    private static final String ETM = "ETM";

    /** The overrides of one scenario sheet, for the given neighbourhoods. */
    public ExcelScenarioOverrides read(Path file, String scenarioSheetName, Collection<GCNeighborhood> neighborhoods) throws IOException {
        Map<String, MunicipalityColumn> byMunicipality = new LinkedHashMap<>();
        MunicipalityColumn total = null;
        for (MunicipalityColumn column : readColumns(file, scenarioSheetName)) {
            if (column.municipalityCode.equals(TOTAL_CODE)) {
                total = column;
            } else {
                byMunicipality.put(column.municipalityCode, column);
            }
        }
        return new ExcelScenarioOverrides(byMunicipality, total, neighborhoods);
    }

    /** Every municipality column of one scenario sheet (Totaal included), as raw cell text keyed by row name. */
    protected List<MunicipalityColumn> readColumns(Path file, String scenarioSheetName) throws IOException {
        if (!Files.exists(file)) {
            throw new IOException("Region scenario file not found: " + file);
        }
        String where = "sheet '" + scenarioSheetName + "' of " + file;

        try (ColumnReader r = ColumnReader.openExcel(file, scenarioSheetName)) {
            if (!r.hasColumn(MUNICIPALITY_NAME)) {
                throw new RuntimeException("Cell A1 of " + where + " must be '" + MUNICIPALITY_NAME + "'");
            }
            List<String> rowNames = r.readStringColumnWithBlanks(MUNICIPALITY_NAME);
            if (rowNames.isEmpty() || !rowNames.get(0).equals(MUNICIPALITY_CODE)) {
                throw new RuntimeException("Cell A2 of " + where + " must be '" + MUNICIPALITY_CODE + "'");
            }

            Map<String, List<String>> valuesByMunicipality = new LinkedHashMap<>();
            for (String municipalityName : r.columnNames()) {
                if (!municipalityName.equals(MUNICIPALITY_NAME)) {
                    valuesByMunicipality.put(municipalityName, r.readStringColumnWithBlanks(municipalityName));
                }
            }
            List<Integer> settingRows = settingRows(rowNames, valuesByMunicipality, where);

            Map<String, MunicipalityColumn> byCode = new LinkedHashMap<>();
            for (List<String> values : valuesByMunicipality.values()) {
                String municipalityCode = values.get(0);
                Map<String, String> valueByRowName = new HashMap<>();
                for (int i : settingRows) {
                    valueByRowName.put(rowNames.get(i), values.get(i));
                }
                if (byCode.put(municipalityCode, new MunicipalityColumn(municipalityCode, where, valueByRowName, null)) != null) {
                    throw new RuntimeException("More than one column with " + MUNICIPALITY_CODE + " '" + municipalityCode + "' in " + where);
                }
            }
            return List.copyOf(byCode.values());
        }
    }

    /** The indexes of the rows that hold a setting, skipping headings and blank rows. A partly blank row is an error. */
    private static List<Integer> settingRows(List<String> rowNames, Map<String, List<String>> valuesByMunicipality, String where) {
        List<Integer> settingRows = new ArrayList<>();
        for (int i = 0; i < rowNames.size(); i++) {
            int row = i;
            List<String> blankIn = valuesByMunicipality.entrySet().stream()
                    .filter(e -> e.getValue().get(row).isEmpty()).map(Map.Entry::getKey).toList();
            if (blankIn.size() == valuesByMunicipality.size()) {
                continue; // a heading, or a blank row
            }
            if (!blankIn.isEmpty()) {
                throw new RuntimeException("Blank cell for '" + rowNames.get(i) + "' of " + blankIn.get(0) + " in " + where
                        + ". Fill in a value or " + ETM + ".");
            }
            settingRows.add(i);
        }
        return settingRows;
    }

    /**
     * Typed getters over one municipality column, like RowReader's. A cell that says ETM reads as the fallback column's
     * value (Totaal), or as null without one. A row that is not in the sheet is an error, so a renamed or missing
     * setting is caught instead of read as null.
     */
    protected static final class MunicipalityColumn {
        private final String municipalityCode;
        private final String where;
        private final Map<String, String> valueByRowName;
        private final MunicipalityColumn fallback;

        private MunicipalityColumn(String municipalityCode, String where, Map<String, String> valueByRowName, MunicipalityColumn fallback) {
            this.municipalityCode = municipalityCode;
            this.where = where;
            this.valueByRowName = valueByRowName;
            this.fallback = fallback;
        }

        public String municipalityCode() {
            return municipalityCode;
        }

        /** This column, reading the fallback column's value where it says ETM. */
        MunicipalityColumn withFallback(MunicipalityColumn fallback) {
            return new MunicipalityColumn(municipalityCode, where, valueByRowName, fallback);
        }

        Double getDoubleN(String rowName) {
            return get(rowName, "a number", MunicipalityColumn::parseDouble);
        }

        /** Accepts true/false, yes/no and numbers (0 is false), like RowReader.getBooleanN. */
        Boolean getBooleanN(String rowName) {
            return get(rowName, "true or false", MunicipalityColumn::parseBoolean);
        }

        /** The text must match the enum constant name exactly, like RowReader.getEnum. */
        <E extends Enum<E>> E getEnum(Class<E> cls, String rowName) {
            return get(rowName, "one of " + Arrays.toString(cls.getEnumConstants()), s -> parseEnum(cls, s));
        }

        /** The cell parsed; where it says ETM, the fallback column's value, or null without one. */
        private <T> T get(String rowName, String expected, Function<String, T> parse) {
            String raw = valueByRowName.get(rowName);
            if (raw == null) {
                throw new RuntimeException("No row '" + rowName + "' with values in " + where);
            }
            if (raw.equalsIgnoreCase(ETM)) {
                return fallback == null ? null : fallback.get(rowName, expected, parse);
            }
            T value = parse.apply(raw);
            if (value == null) {
                throw new RuntimeException("'" + rowName + "' of " + municipalityCode + " in " + where + " is '" + raw
                        + "', expected " + expected + " or " + ETM);
            }
            return value;
        }

        private static Double parseDouble(String s) {
            try {
                return Double.parseDouble(s);
            } catch (NumberFormatException e) {
                return null;
            }
        }

        private static Boolean parseBoolean(String s) {
            String lower = s.toLowerCase();
            if (lower.equals("true") || lower.equals("yes")) {
                return true;
            }
            if (lower.equals("false") || lower.equals("no")) {
                return false;
            }
            Double number = parseDouble(s);
            return number == null ? null : number != 0.0;
        }

        private static <E extends Enum<E>> E parseEnum(Class<E> cls, String s) {
            try {
                return Enum.valueOf(cls, s);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
