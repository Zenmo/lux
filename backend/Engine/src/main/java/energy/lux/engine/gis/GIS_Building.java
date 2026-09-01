package energy.lux.engine.gis;

public class GIS_Building extends GIS_Object {
    public double p_roofSurfaceArea_m2;
    public double p_floorSurfaceArea_m2;
    // MULTIPOLYGON Z WKT — the 3D sibling of GIS_Object.p_GISRegion_coords
    public String GISRegion_coords_3D;
    public java.util.ArrayList<RoofSurface> roofSurfaces = new java.util.ArrayList<>();
}
