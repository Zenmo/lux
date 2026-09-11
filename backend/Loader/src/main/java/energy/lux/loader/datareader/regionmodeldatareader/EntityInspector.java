package energy.lux.loader.datareader.regionmodeldatareader;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Map;

/**
 * Quick "does this data look right" dump of a single object's fields — for
 * eyeballing the first loaded GCNeighbourhoodData/GridNodeData/WindfarmData/
 * SolarfarmData right after a load.
 *
 * Uses reflection instead of hand-written per-class dumps: covers every field
 * automatically (including private ones with no public getter), so it never
 * needs updating when a class gains/loses a field — unlike a hardcoded field
 * list, which goes stale the moment a record gains a column.
 *
 * List/Map fields (e.g. GCNeighbourhoodData.windfarms/solarfarms) print a
 * size instead of their contents — both to avoid a huge dump and because this
 * never recurses into a field's own fields, so no cycle is possible.
 *
 * A FieldProvenance value prints its unknown field names directly instead of
 * the default Object.toString() hash — the quickest way to see, for one record,
 * which values are real and which are placeholder defaults from a missing/blank
 * source cell.
 */
public final class EntityInspector {

    private EntityInspector() {}

    /**
     * One line per declared field: "  fieldName = value".
     *
     * A field's own toString() (invoked via String.valueOf(v) below) is
     * someone else's code, not this class's — a broken one must not take down
     * model startup just because a diagnostic helper touched it. Every per-field exception, not just
     * IllegalAccessException, is caught and reported as a value rather than
     * propagated.
     */
    public static String describe(Object obj) {
        if (obj == null) return "null";
        StringBuilder sb = new StringBuilder(obj.getClass().getSimpleName()).append(":\n");
        for (Field f : obj.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            String value;
            try {
                Object v = f.get(obj);
                if (v instanceof FieldProvenance) {
                    Collection<String> unknown = ((FieldProvenance) v).getUnknownFields();
                    value = unknown.isEmpty() ? "(no unknown fields)" : unknown.size() + " unknown field(s): " + unknown;
                } else if (v instanceof Collection<?>) {
                    value = "(" + ((Collection<?>) v).size() + " items)";
                } else if (v instanceof Map<?, ?>) {
                    value = "(" + ((Map<?, ?>) v).size() + " entries)";
                } else {
                    value = String.valueOf(v);
                }
            } catch (Exception e) {
                value = "<error reading field: " + e.getClass().getSimpleName() + ": " + e.getMessage() + ">";
            }
            sb.append("  ").append(f.getName()).append(" = ").append(value).append("\n");
        }
        return sb.toString();
    }

    /**
     * Describes the first value in a Map, in whatever order that map iterates
     * (insertion order for a LinkedHashMap — i.e. the first row of the CSV that
     * actually got loaded), or "(empty)" if the map has nothing in it (itself
     * worth knowing).
     */
    public static String describeFirst(Map<?, ?> entities) {
        if (entities == null || entities.isEmpty()) return "(empty)";
        return describe(entities.values().iterator().next());
    }
}
