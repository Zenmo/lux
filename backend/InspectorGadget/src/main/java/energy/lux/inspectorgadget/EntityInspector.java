package energy.lux.inspectorgadget;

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
 * Inherited fields count. getDeclaredFields() only returns what a class declares
 * itself, so on GCNeighbourhoodData it would show 70 fields and silently drop the
 * 15 it gets from NeighbourhoodData -- neighbourhoodcode among them, the one field
 * that says which buurt you are looking at. The walk below climbs to Object, and
 * prints each class's own fields under its name so it stays obvious where a field
 * comes from.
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
        for (Class<?> type = obj.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            //Only say whose fields these are once there is more than one class in play.
            if (type != obj.getClass()) sb.append("  -- from ").append(type.getSimpleName()).append(" --\n");
            for (Field f : type.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) continue;
                sb.append("  ").append(f.getName()).append(" = ").append(valueOf(f, obj)).append("\n");
            }
        }
        return sb.toString();
    }

    private static String valueOf(Field f, Object obj) {
        try {
            f.setAccessible(true);
            Object v = f.get(obj);
            if (v instanceof Collection<?>) return "(" + ((Collection<?>) v).size() + " items)";
            if (v instanceof Map<?, ?>) return "(" + ((Map<?, ?>) v).size() + " entries)";
            return String.valueOf(v);
        } catch (Exception e) {
            return "<error reading field: " + e.getClass().getSimpleName() + ": " + e.getMessage() + ">";
        }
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
