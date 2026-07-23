package com.anylogic.engine;

/** anylogic-compat: AnyLogic's array reductions (sum/max/min over primitive arrays). */
public final class UtilitiesArray {
    private UtilitiesArray() {}

    public static double sum(double[] a) { double s = 0; for (double v : a) s += v; return s; }
    public static int    sum(int[] a)    { int s = 0; for (int v : a) s += v; return s; }
    public static double max(double[] a) { double m = Double.NEGATIVE_INFINITY; for (double v : a) if (v > m) m = v; return m; }
    public static double min(double[] a) { double m = Double.POSITIVE_INFINITY; for (double v : a) if (v < m) m = v; return m; }
    public static int    max(int[] a)    { int m = Integer.MIN_VALUE; for (int v : a) if (v > m) m = v; return m; }
    public static int    min(int[] a)    { int m = Integer.MAX_VALUE; for (int v : a) if (v < m) m = v; return m; }
}
