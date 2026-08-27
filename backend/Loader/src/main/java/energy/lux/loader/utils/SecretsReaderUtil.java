package energy.lux.loader.utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class SecretsReaderUtil {

    private SecretsReaderUtil() {}

    // An unreadable file -> empty map, so the caller's fields stay null. A file that IS present but
    // misses a required key is a typo rather than an opt-out, so that fails here instead of surfacing later as an
    // auth error. Values are never logged, only the fact that they loaded.
    public static Map<String, String> readSecrets(Path file, String... requiredKeys) {
        Map<String, String> values = new HashMap<>();
        if (!Files.isReadable(file)) {
            System.out.println("[SecretsReaderUtil] no " + file + " -> no credentials loaded");
            return values;
        }
        try {
            for (String line : Files.readAllLines(file)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                int separator = trimmed.indexOf('=');
                if (separator < 0) continue;
                values.put(trimmed.substring(0, separator).trim(), unquote(trimmed.substring(separator + 1).trim()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("could not read " + file.toAbsolutePath(), e);
        }
        for (String key : requiredKeys) require(values, file, key);
        System.out.println("[SecretsReaderUtil] credentials loaded from " + file);
        return values;
    }

    private static void require(Map<String, String> values, Path file, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) throw new IllegalStateException(key + " missing or blank in " + file.toAbsolutePath());
    }

    // A value may be written bare or quoted; both spellings are common in .env files.
    private static String unquote(String value) {
        if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'")))) return value.substring(1, value.length() - 1);
        return value;
    }
}
