package energy.lux.Loader;

import energy.lux.Engine.GIS_Object;

import energy.lux.Engine.OptionLists.OL_GISObjectType;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * G5-B1 — the CLIENT-SIDE half of {@code f_createGISRegions} (Functions.java:1), read-only.
 *
 * <p><b>Why this class exists.</b> {@code f_createGISRegions} does two things: it registers each neighbourhood's
 * energy totals with {@code p_remainingTotals} (engine bookkeeping) AND it creates one REGION/NEIGHBOURHOOD
 * {@code GIS_Object} per row, with the row's polygon, for the map and for the "geselecteerde buurt" filter. The
 * headless loader deliberately keeps ONLY the first half and strips the second as client-side
 * ({@link HeadlessLoader} "neighbourhoods (f_createGISRegions)"), so {@code em.pop_GIS_Objects} contains no
 * region at run time and the neighbourhood filter has nothing to test membership against.
 *
 * <p>The DATA, however, is right there: {@code NEIGHBOURHOODS} carries a name, a type, a centroid and a WKT
 * polygon per row. This class reads exactly those five columns, from the same HSQLDB file the loader opened, in
 * read-only mode, and hands them to the API layer — which is where the client-side half belongs. It changes no
 * loader behaviour, touches no engine state, and adds no column to any query the loader runs: it is a separate,
 * short-lived connection opened per {@code /geo} call.
 *
 * <p><b>Deliberately NOT done here:</b> creating {@code GIS_Object}s on the model. That would be the loader's
 * job, in {@code createGISRegions}, and that file is under review in another PR — so this stays outside it.
 * Polygons are parsed by the loader's own verbatim {@link HeadlessLoader#f_createGISObjectTokens}, so there is
 * still exactly one WKT parser and one coordinate convention in the codebase.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class NeighbourhoodRegions {

    private NeighbourhoodRegions() {}

    /**
     * One neighbourhood row, with its polygon already parsed into AnyLogic's flat lat-first array
     * ({@code [lat1, lon1, lat2, lon2, …]}). {@code points} is {@code null} when the row carries no polygon or
     * an unparseable one — reported honestly rather than dropped.
     */
    public record Region(String code, String name, String type, double lat, double lon, double[] points) {}

    /**
     * Read the {@code NEIGHBOURHOODS} table of the dataset at {@code dbBasePath}. Returns an EMPTY list when the
     * table is absent or unreadable: a project without neighbourhoods must leave the filter visibly blocked, not
     * take the endpoint down.
     */
    public static List<Region> read(String dbBasePath) {
        List<Region> out = new ArrayList<>();
        String url = "jdbc:hsqldb:file:" + dbBasePath.replace('\\', '/') + ";readonly=true;shutdown=false";
        try (Connection conn = DriverManager.getConnection(url, "SA", "");
             Statement s = conn.createStatement();
             ResultSet rs = s.executeQuery("SELECT * FROM NEIGHBOURHOODS")) {
            while (rs.next()) {
                String polygon = rs.getString("POLYGON");
                OL_GISObjectType type = typeOf(rs.getString("NEIGHBOURHOODTYPE"));
                double[] points = null;
                if (polygon != null && !polygon.isBlank()) {
                    try {
                        points = HeadlessLoader.f_createGISObjectTokens(polygon, type);
                    } catch (RuntimeException e) {
                        points = null; // malformed WKT: honest null for this one row
                    }
                }
                out.add(new Region(
                        rs.getString("NEIGHBOURHOODCODE"),
                        rs.getString("NEIGHBOURHOODNAME"),
                        type != null ? type.toString() : null,
                        rs.getDouble("LATITUDE"),
                        rs.getDouble("LONGITUDE"),
                        points));
            }
        } catch (SQLException e) {
            return List.of(); // no NEIGHBOURHOODS table in this project — the filter stays blocked-honest
        }
        return out;
    }

    private static OL_GISObjectType typeOf(String raw) {
        if (raw == null || raw.isBlank()) return OL_GISObjectType.NEIGHBOURHOOD;
        try {
            return OL_GISObjectType.valueOf(raw.trim());
        } catch (IllegalArgumentException e) {
            return OL_GISObjectType.NEIGHBOURHOOD;
        }
    }

    /**
     * Even-odd ray cast: does {@code (lat, lon)} lie inside the ring? This is the containment test AnyLogic's own
     * GIS layer performs when it fills {@code c_containedGridConnections}; stated as an implementation of that
     * test, not as a port of its code (the AnyLogic implementation is inside the GIS runtime, not in the model
     * source). Points are the loader's flat lat-first array, so the cast runs on (x=lon, y=lat).
     */
    public static boolean contains(double[] points, double lat, double lon) {
        if (points == null || points.length < 6) return false;
        boolean in = false;
        int n = points.length / 2;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double yi = points[2 * i], xi = points[2 * i + 1];
            double yj = points[2 * j], xj = points[2 * j + 1];
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) {
                in = !in;
            }
        }
        return in;
    }
}
