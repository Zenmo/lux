package com.anylogic.engine;

/** anylogic-compat: GIS region placeholder. Field type + no-op presentation styling (map is client-side). */
public class GISRegion {
    public GISRegion() {}
    /** Headless has no polygon geometry (map is client-side), so no region ever contains a point.
     *  Faithful for the demand loader: NBH point-in-polygon routing degrades to the backup bucket. */
    public boolean contains(double latitude, double longitude) { return false; }
    public void setVisible(boolean v) {}
    public void setFillColor(java.awt.Color c) {}
    public void setLineColor(java.awt.Color c) {}
    public void setLineWidth(double w) {}
    public void setLineStyle(LineStyle s) {}
}
