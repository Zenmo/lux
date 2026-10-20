package energy.lux.engine.holonalgorithms;

import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The recorded outputs of one golden-master test: one array per line, its name, a tab, then its values.
 * <p>
 * Values are written with Double.toString, which reads back to exactly the same double, so the comparison
 * demands bit equality. A refactor that is meant to change nothing has to change nothing, not almost nothing.
 * <p>
 * Setting the environment variable RECORD_GOLDEN_MASTER to true writes the outputs of this run instead of
 * comparing them. Gradle runs the tests from the module directory, which is what the path below is relative to.
 */
final class GoldenMaster {
    private static final String recordVariable = "RECORD_GOLDEN_MASTER";
    private static final Path resourceDirectory = Path.of("src/test/resources/energy/lux/engine/holonalgorithms");
    private static final String classpathDirectory = "/energy/lux/engine/holonalgorithms/";

    private final String fileName;
    private final boolean recording;
    private final Map<String, double[]> outputs = new LinkedHashMap<>();

    private GoldenMaster(String fileName, boolean recording) {
        this.fileName = fileName;
        this.recording = recording;
    }

    static GoldenMaster open(String fileName) {
        return new GoldenMaster(fileName, "true".equalsIgnoreCase(System.getenv(recordVariable)));
    }

    void put(String name, double[] values) {
        if (outputs.containsKey(name)) {
            throw new IllegalArgumentException("Golden-master output recorded twice: " + name);
        }
        outputs.put(name, values.clone());
    }

    /**
     * Compares every output with its recording and fails once, listing every output that changed.
     */
    void assertUnchanged() {
        if (recording) {
            write();
            return;
        }
        Map<String, double[]> recorded = read();
        List<String> differences = new ArrayList<>();
        for (Map.Entry<String, double[]> output : outputs.entrySet()) {
            String difference = describeDifference(output.getKey(), recorded.get(output.getKey()), output.getValue());
            if (difference != null) {
                differences.add(difference);
            }
        }
        for (String name : recorded.keySet()) {
            if (!outputs.containsKey(name)) {
                differences.add(name + ": recorded, but no longer produced");
            }
        }
        if (!differences.isEmpty()) {
            fail(differences.size() + " golden-master outputs in " + fileName + " changed:\n"
                    + String.join("\n", differences));
        }
    }

    private static String describeDifference(String name, double[] recorded, double[] actual) {
        if (recorded == null) {
            return name + ": not recorded; run with " + recordVariable + "=true to record it";
        }
        if (recorded.length != actual.length) {
            return name + ": " + recorded.length + " values recorded, " + actual.length + " now";
        }
        if (Arrays.equals(recorded, actual)) {
            return null;
        }
        int firstDifference = findFirstDifference(recorded, actual);
        int differenceCount = countDifferences(recorded, actual);
        return String.format(
                "%s: %d of %d values differ, first at index %d: recorded %s, now %s",
                name,
                differenceCount,
                actual.length,
                firstDifference,
                recorded[firstDifference],
                actual[firstDifference]
        );
    }

    private static int findFirstDifference(double[] recorded, double[] actual) {
        for (int i = 0; i < actual.length; i++) {
            if (Double.compare(recorded[i], actual[i]) != 0) {
                return i;
            }
        }
        throw new IllegalStateException("Arrays differ but no index does");
    }

    private static int countDifferences(double[] recorded, double[] actual) {
        int count = 0;
        for (int i = 0; i < actual.length; i++) {
            if (Double.compare(recorded[i], actual[i]) != 0) {
                count++;
            }
        }
        return count;
    }

    private Map<String, double[]> read() {
        try (InputStream stream = GoldenMaster.class.getResourceAsStream(classpathDirectory + fileName)) {
            if (stream == null) {
                fail(fileName + " is not recorded; run with " + recordVariable + "=true to record it");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            Map<String, double[]> recorded = new LinkedHashMap<>();
            for (String line : reader.lines().toList()) {
                if (!line.isBlank() && !line.startsWith("#")) {
                    putLine(recorded, line);
                }
            }
            return recorded;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void putLine(Map<String, double[]> recorded, String line) {
        String[] nameAndValues = line.split("\t", 2);
        if (nameAndValues.length != 2) {
            throw new IllegalStateException("Golden-master line without a tab: " + line);
        }
        double[] values = Arrays.stream(nameAndValues[1].trim().split(" "))
                .mapToDouble(Double::parseDouble)
                .toArray();
        recorded.put(nameAndValues[0], values);
    }

    private void write() {
        List<String> lines = new ArrayList<>();
        lines.add("# Recorded by " + GoldenMaster.class.getSimpleName() + "; see HolonAlgorithmsGoldenMasterTest.");
        for (Map.Entry<String, double[]> output : outputs.entrySet()) {
            lines.add(output.getKey() + "\t" + formatValues(output.getValue()));
        }
        try {
            Files.createDirectories(resourceDirectory);
            Files.write(resourceDirectory.resolve(fileName), lines, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static String formatValues(double[] values) {
        return Arrays.stream(values).mapToObj(Double::toString).collect(Collectors.joining(" "));
    }
}
