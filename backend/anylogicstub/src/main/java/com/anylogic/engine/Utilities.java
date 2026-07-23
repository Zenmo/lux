package com.anylogic.engine;

/**
 * anylogic-compat: the AnyLogic Utilities statics the engine calls (static-imported by codegen).
 * Numeric semantics are the ones DECOMPILED from AnyLogic 8.9.7 bytecode (MIGRATION_PLAN_FABLE §4) —
 * NOT approximations. roundToInt is half-toward-+infinity, NOT BigDecimal HALF_UP.
 */
public final class Utilities {
    private Utilities() {}

    /** AnyLogic TimeUnits constant, static-imported and passed to time(unit) (only in trace lines here). */
    public static final int HOUR = 3;

    /** AnyLogic: (int) Math.floor(x + 0.5). Differs from HALF_UP on negative halves; feeds array indexing. */
    public static int roundToInt(double x) { return (int) Math.floor(x + 0.5); }

    /** AnyLogic: Math.floor(x*10^n + 0.5) / 10^n. No BigDecimal. */
    public static double roundToDecimal(double x, int n) {
        double f = Math.pow(10, n);
        return Math.floor(x * f + 0.5) / f;
    }

    /** printf-style trace to stdout (AnyLogic routes to the model log). */
    public static void traceln(String fmt, Object... args) {
        System.out.println(args == null || args.length == 0 ? fmt : String.format(fmt, args));
    }
    public static void traceln(Object o) { System.out.println(o); }

    /**
     * Great-circle distance in metres between two lat/lon points, BIT-FAITHFUL to AnyLogic 8.9.6
     * {@code Utilities.getDistanceGIS} -> {@code com.anylogic.engine.gis.BasicGISUtils.e(DDDD)D}
     * (verified by javap on com.anylogic.engine.gis.jar 8.9.6): to radians, apply OpenMap's
     * geodetic->geocentric LATITUDE correction ({@link #geocentricLatitude}) to BOTH latitudes (longitude
     * is NOT corrected), build 3-D unit vectors, {@code atan2(|cross|, dot)}, scale by
     * {@code Length.METER.fromRadians(rad) = rad * (4.007501668557849E7 / 2pi)}. That radius is
     * {@code 6378137.000000001}, NOT the literal {@code 6378137.0} (which is 1-2 ulps off) — reader-verified
     * 8/8 bit-identity against the real AnyLogic classes. The unit-vector/cross/dot/atan2 core is the
     * pre-existing great-circle code (the cross-product sign convention differs from AnyLogic's but the
     * magnitude, and hence atan2, is bit-identical). Used by {@code GISUtil.calculateManhattanDistance_m}
     * (GridNode heat-transport loss); this is NOT the nearest-trafo metric (see {@link Agent#getNearestAgent},
     * which is planar Euclidean, not this great-circle).
     */
    public static double getDistanceGIS(double lat1, double lon1, double lat2, double lon2) {
        // WGS84 equatorial radius as AnyLogic derives it: Length.METER unitLength 4.007501668557849E7
        // (javap-verified ctor arg) / 2pi = 6378137.000000001 (the literal 6378137.0 is 1-2 ulps off).
        final double R = 4.007501668557849E7 / (2 * Math.PI);
        double a1 = geocentricLatitude(Math.toRadians(lat1)), o1 = Math.toRadians(lon1);
        double a2 = geocentricLatitude(Math.toRadians(lat2)), o2 = Math.toRadians(lon2);
        double x1 = Math.cos(a1) * Math.cos(o1), y1 = Math.cos(a1) * Math.sin(o1), z1 = Math.sin(a1);
        double x2 = Math.cos(a2) * Math.cos(o2), y2 = Math.cos(a2) * Math.sin(o2), z2 = Math.sin(a2);
        double dot = x1 * x2 + y1 * y2 + z1 * z2;
        double cx = y1 * z2 - z1 * y2, cy = z1 * x2 - x1 * z2, cz = x1 * y2 - y1 * x2;
        double cross = Math.sqrt(cx * cx + cy * cy + cz * cz);
        return R * Math.atan2(cross, dot);
    }

    /**
     * OpenMap {@code com.bbn.openmap.geo.Geo.geocentricLatitude}: geodetic->geocentric latitude, both in
     * radians. Verbatim from bytecode: {@code atan(tan(rad) * 0.9933056200098587)}, the constant being
     * WGS84 {@code (1-f)^2} with {@code f = 1/298.257223563}. Faithful to AnyLogic 8.9.6.
     */
    private static double geocentricLatitude(double geodeticRadianLat) {
        return Math.atan(Math.tan(geodeticRadianLat) * 0.9933056200098587);
    }
}
