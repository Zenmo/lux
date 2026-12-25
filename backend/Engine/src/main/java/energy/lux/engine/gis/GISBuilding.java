package energy.lux.engine.gis;

public class GISBuilding extends GISObject {
    public double p_roofSurfaceArea_m2;
    public double p_floorSurfaceArea_m2;
    // MULTIPOLYGON Z WKT — the 3D sibling of GISObject.p_GISRegion_coords
    public String GISRegion_coords_3D;
    public java.util.ArrayList<RoofSurface> roofSurfaces = new java.util.ArrayList<>();
}
