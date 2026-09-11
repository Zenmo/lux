package energy.lux.loader.datareader.regionmodeldatareader;

import java.util.HashSet;
import java.util.Set;

/**
 * Tracks which fields on ONE parsed record were never actually populated from
 * source data — a missing column, or a blank/"n.a." cell for this specific row —
 * as opposed to fields holding a real value, including a real, legitimate 0/"".
 * A field that ends up 0 because it was unset is otherwise indistinguishable from
 * a field that is genuinely 0; this class is what makes that distinction visible.
 *
 * The loader's data records are immutable Lombok values with primitive fields and
 * no room for a provenance field, so each row parser keeps one instance per parsed
 * record alongside the record itself, keyed by its identifier — see
 * NeighborhoodRowParser.getProvenanceByBuurtcode(),
 * TransformerRowParser.getProvenanceByGridnodeId(),
 * WindTurbineRowParser/SolarPowerPlantRowParser.getProvenanceByGcId().
 *
 * markUnknown(...) is called from the parser wherever a cell was missing/blank;
 * warnIfUnknown(...) is for the consumer that is about to use the value.
 */
public final class FieldProvenance {

    private final Set<String> unknownFields = new HashSet<>();
    // Warn once per (instance, field), not on every single read — a hot loop
    // reading the same neighbourhood's field every simulation step shouldn't
    // flood the console.
    private final Set<String> alreadyWarned = new HashSet<>();

    public void markUnknown(String fieldName) {
        unknownFields.add(fieldName);
    }

    public boolean isKnown(String fieldName) {
        return !unknownFields.contains(fieldName);
    }

    /** Logs a one-time warning if fieldName was marked unknown; a no-op otherwise (including on every later call for the same field). */
    public void warnIfUnknown(String fieldName, String ownerClassName) {
        if (unknownFields.contains(fieldName) && alreadyWarned.add(fieldName)) {
            System.err.println("WARNING: " + ownerClassName + "." + fieldName
                + " was never set from source data (missing column, or a blank/\"n.a.\" cell for this row) "
                + "— the value just read is a placeholder default (0/false/\"\"), not a real one.");
        }
    }

    /** Every field name marked unknown on this instance so far. */
    public Set<String> getUnknownFields() {
        return unknownFields;
    }
}
