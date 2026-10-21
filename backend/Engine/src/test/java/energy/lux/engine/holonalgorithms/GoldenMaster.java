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
 * Values are written with Double.toString, which reads back to exactly the same double, so
 * {@link GoldenMasterComparison} can demand bit equality.
 * <p>
 * Setting the environment variable RECORD_GOLDEN_MASTER to true writes the outputs of this run instead of
 * comparing them. Gradle runs the tests from the module directory, which is what the path below is relative to.
 */
final class GoldenMaster {
    static final String triggerRecordEnvironmentVariable = "RECORD_GOLDEN_MASTER";
    private static final Path resourceDirectory = Path.of("src/test/resources/energy/lux/engine/holonalgorithms");
    private static final String classpathDirectory = "/energy/lux/engine/holonalgorithms/";

    private final String fileName;
    private final boolean writeRecording;
    private final Map<String, double[]> outputs = new LinkedHashMap<>();

    private GoldenMaster(String fileName, boolean writeRecording) {
        this.fileName = fileName;
        this.writeRecording = writeRecording;
    }

    static GoldenMaster open(String fileName) {
        return new GoldenMaster(fileName, "true".equalsIgnoreCase(System.getenv(triggerRecordEnvironmentVariable)));
    }

    void put(String name, double[] values) {
        if (outputs.containsKey(name)) {
            throw new IllegalArgumentException("Golden-master output recorded twice: " + name);
        }
        outputs.put(name, values.clone());
    }

    void assertUnchanged() {
        if (writeRecording) {
            write();
        } else {
            GoldenMasterComparison.assertUnchanged(fileName, read(), outputs);
        }
    }

    private Map<String, double[]> read() {
        try (InputStream stream = GoldenMaster.class.getResourceAsStream(classpathDirectory + fileName)) {
            if (stream == null) {
                fail(fileName + " is not recorded; run with " + triggerRecordEnvironmentVariable
                        + "=true to record it");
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
