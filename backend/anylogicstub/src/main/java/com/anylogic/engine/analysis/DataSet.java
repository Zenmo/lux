package com.anylogic.engine.analysis;

import com.fasterxml.jackson.annotation.JsonIgnoreType;

/**
 * anylogic-compat: minimal fixed-capacity X/Y sample series (AnyLogic's DataSet). A ring buffer once full,
 * matching AnyLogic semantics for the time-series/accumulator use here. MIGRATION_PLAN_FABLE §4:
 * "double[]-backed minimal class". Most uses are live-mode (unused in the headless rapid run).
 */
@JsonIgnoreType
public class DataSet {
    private final double[] xs, ys;
    private final int capacity;
    private int count = 0, start = 0;

    public DataSet(int capacity) {
        this.capacity = Math.max(1, capacity);
        this.xs = new double[this.capacity];
        this.ys = new double[this.capacity];
    }

    public void add(double x, double y) {
        int idx = (start + count) % capacity;
        if (count < capacity) { xs[idx] = x; ys[idx] = y; count++; }
        else { xs[start] = x; ys[start] = y; start = (start + 1) % capacity; }
    }
    public void add(double y) { add(count, y); }

    public double getX(int i) { return xs[(start + i) % capacity]; }
    public double getY(int i) { return ys[(start + i) % capacity]; }
    public int size() { return count; }
    public void reset() { count = 0; start = 0; }
    public void update() { /* AnyLogic recomputes cached stats; not needed here */ }
}
