package energy.lux.engine.gis;

public class GISBuilding extends GISObject {
    public double roofSurfaceArea_m2;
    public double floorSurfaceArea_m2;
    // MULTIPOLYGON Z WKT — the 3D sibling of GISObject.gisRegionCoordinates
    public String gisRegionCoordinates3D;
    public java.util.ArrayList<RoofSurface> roofSurfaces = new java.util.ArrayList<>();
}
