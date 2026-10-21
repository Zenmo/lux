package energy.lux.engine.holonalgorithms;

import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Compares the outputs of a golden-master test with its recording, bit for bit. A refactor that is meant to change
 * nothing has to change nothing, not almost nothing.
 */
final class GoldenMasterComparison {
    /**
     * Fails once, listing every output that changed.
     */
    static void assertUnchanged(String fileName, Map<String, double[]> recorded, Map<String, double[]> outputs) {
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
            return name + ": not recorded; run with " + GoldenMaster.triggerRecordEnvironmentVariable
                    + "=true to record it";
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
}
