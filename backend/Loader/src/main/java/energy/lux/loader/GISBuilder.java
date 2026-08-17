package energy.lux.loader;

import java.util.List;
import com.anylogic.engine.Utilities;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.NeighbourhoodData;

public final class GISBuilder {

    public GISBuilder() {
    }

    public RemainingTotalsManager f_createGISRegions(List<NeighbourhoodData> c_neighbourhood_data, RemainingTotalsManager remainingTotalsManager) {
        for (NeighbourhoodData NBH : c_neighbourhood_data) {
            remainingTotalsManager.addNBH(NBH);
        }
        return remainingTotalsManager;
    }

    public GIS_Object f_createGISObject(String name, double lat, double lon, String polygonString, OL_GISObjectType GISObjectType, EnergyModel energyModel){
        GIS_Object gisObject = energyModel.add_pop_GIS_Objects();

        gisObject.p_id = name;
        gisObject.p_annotation = gisObject.p_id;
        gisObject.p_GISObjectType = GISObjectType;

        //position and coordinates
        gisObject.p_latitude = lat;
        gisObject.p_longitude = lon;
        gisObject.setLatLon(gisObject.p_latitude, gisObject.p_longitude);		

        //Store GISData
        gisObject.p_GISRegion_coords = polygonString;

        return gisObject;
    }

    public GIS_Building f_createGISBuilding(BuildingData buildingData, GridConnection parentGC, EnergyModel energyModel) {
        GIS_Building b = energyModel.add_pop_GIS_Buildings();
        b.energyModel = energyModel;
        b.onCreate();

        b.p_id = buildingData.building_id();
        b.p_GISObjectType = OL_GISObjectType.BUILDING;

        // Adres data
        b.p_annotation = buildingData.annotation();

        // G3-U5: keep the WKT the row carries. GIS_Object DECLARES p_GISRegion_coords (the AnyLogic source fills
        // it for every GIS object); the headless port parsed the polygon for its first vertex and then dropped it,
        // so the map had no engine-provided geometry. Storing the string is pure metadata - nothing in the engine
        // reads this field - and it is what lets /geo serve real building outlines instead of static-file-era data
        // (issue #14: the map uses ONLY engine-provided GIS).
        b.p_GISRegion_coords = buildingData.polygon();

        // Source (f_createGISBuilding:901-908): building lat/lon = first polygon vertex.
        double[] bLatLon = f_buildingLatLon(buildingData.polygon(), buildingData.latitude(), buildingData.longitude());
        b.p_latitude = bLatLon[0];
        b.p_longitude = bLatLon[1];
        b.setLatLon(b.p_latitude, b.p_longitude);

        // Define roof surface area (source :915; gisRegion.area()-fallback is a documented headless stub: 0.0)
        b.p_roofSurfaceArea_m2 = buildingData.polygon_area_m2() != null ? buildingData.polygon_area_m2() : 0.0;

        // Define floor surface area (source :918, null -> 0)
        b.p_floorSurfaceArea_m2 = buildingData.address_floor_surface_m2() != null ? buildingData.address_floor_surface_m2() : 0;

        //Add to collections
        b.c_containedGridConnections.add(parentGC);
        parentGC.c_connectedGISObjects.add(b);

        return b;
    }

    /**
     * f_connectGCToExistingBuilding (Functions.java:2759-2787) — VERBATIM port. The roof-surface redistribution
     * is load-bearing: every GC on a shared building ends at roof/n, and the house-PV backfill turns that share
     * into PVPotential_kW. (The earlier "feeds only unused PV" strip was wrong for houses: it gave each house in
     * a multi-address pand the FULL pand roof — measured +735.084945 MWh production on Woonwijk-Huidige.)
     * BUG-COMPAT KEPT (source :2770): the negative-roof guard constructs a RuntimeException WITHOUT throwing it —
     * a validation no-op, ported as-is.
     */
    public void f_connectGCToExistingBuilding(GridConnection connectingGC, GIS_Building existingBuilding, BuildingData connectingBuildingData) {
        //Get the total roof surface of the building
        double buildingRoofSurface = existingBuilding.p_roofSurfaceArea_m2;

        //Building roof surface removal from all earlier connected GC (so excluding the new one!)
        int currentAmountOfConnectedGCWithBuilding = existingBuilding.c_containedGridConnections.size();
        for (GridConnection earlierConnectedGC : existingBuilding.c_containedGridConnections) {
            earlierConnectedGC.p_roofSurfaceArea_m2 -= buildingRoofSurface / currentAmountOfConnectedGCWithBuilding;

            if (earlierConnectedGC.p_roofSurfaceArea_m2 < 0) {
                throw new RuntimeException("Negative roofsurface for GC: " + earlierConnectedGC.p_gridConnectionID + " after removal of earlier distributed building roofsurface. This should never be possible!");
            }
        }

        //Connect new GC to the building now
        existingBuilding.c_containedGridConnections.add(connectingGC);
        connectingGC.c_connectedGISObjects.add(existingBuilding);

        //Adding the newly distributed roof surfaces to the gc (now including the new one!)
        int newAmountOfConnectedGCWithBuilding = currentAmountOfConnectedGCWithBuilding + 1;
        for (GridConnection connectedGC : existingBuilding.c_containedGridConnections) {
            connectedGC.p_roofSurfaceArea_m2 += buildingRoofSurface / newAmountOfConnectedGCWithBuilding;
        }

        //Also add the new connecting building data address floor surface
        existingBuilding.p_floorSurfaceArea_m2 += connectingBuildingData.address_floor_surface_m2();
    }

    /**
     * Building lat/lon per source f_createGISBuilding:901-908: the FIRST polygon vertex, i.e.
     * {@code gisRegion.getPoints()[0]} (lat) and {@code [1]} (lon), which {@link #f_createGISObjectTokens}
     * reproduces exactly (AnyLogic {@code GISRegion.getPoints()} just returns the stored token array unchanged
     * — javap verified: the 2-arg constructor stores the input {@code double[]} and {@code getPoints()} returns
     * it directly, no copy or transform). This is the SURVEY company's nearest-trafo
     * coordinate (its GC copies the first building's lat/lon, Functions.java:1141-1142). Fallback to the row's
     * own lat/lon only when the polygon is absent (AnyLogic would NPE there; every BUSINESSPARK company building
     * has a polygon, so the fallback is inert on faithful data — it degrades gracefully instead of crashing).
     */
    private double[] f_buildingLatLon(String polygon, Double rowLat, Double rowLon) {
        if (polygon != null && !polygon.isBlank()) {
            double[] pts = f_createGISObjectTokens(polygon, OL_GISObjectType.BUILDING);
            return new double[]{ pts[0], pts[1] };
        }
        return new double[]{ rowLat != null ? rowLat : 0.0, rowLon != null ? rowLon : 0.0 };
    }

    /**
     * f_createGISObjectTokens (Functions.java:152) — VERBATIM port. Parses a WKT polygon/line string into a flat
     * {@code double[]} of {@code [lat1, lon1, lat2, lon2, ...]}: the reorder loop (i%2==0 -> tokens[i+1]) swaps
     * WKT's "lon lat" pair order into AnyLogic's lat-first {@code getPoints()} convention. This IS the exact value
     * {@code gisRegion.getPoints()} returns; only the first vertex is consumed here ({@link #f_buildingLatLon}).
     * Faithful incl. the multi-ring "take first ring" ({@code split("\\)")[0]}) and ANTI_LAYER branches; a
     * malformed odd-token string throws exactly as AnyLogic does (bug-compatible).
     */
    // G3-U5: widened from private to public static (pure function, no instance state) so the /geo endpoint can
    // parse the stored p_GISRegion_coords with the SAME verbatim parser the loader uses - one parser, one
    // convention, no second implementation to drift.
    public static double[] f_createGISObjectTokens(String RegionCoords, OL_GISObjectType GISObjectType) {
        if (RegionCoords.startsWith("MultiPolygon")) {
            RegionCoords = RegionCoords.replace("MultiPolygon (((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace(")))", "");
        } else if (RegionCoords.startsWith("MULTIPOLYGON")) {
            RegionCoords = RegionCoords.replace("MULTIPOLYGON (((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace(")))", "");
        } else if (RegionCoords.startsWith("Poly")) {
            RegionCoords = RegionCoords.replace("Polygon ((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace("))", "");
        } else if (RegionCoords.startsWith("POLYGON")) {
            RegionCoords = RegionCoords.replace("POLYGON ((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace("))", "");
        } else if (RegionCoords.startsWith("MultiLineString")) {
            RegionCoords = RegionCoords.replace("MultiLineString ((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace("))", "");
        } else if (RegionCoords.startsWith("LineString")) {
            RegionCoords = RegionCoords.replace("LineString (", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace(")", "");
        } else {
            Utilities.traceln("GIS coordinaten in de excel data die niet starten met Multi of Poly");
        }

        if (RegionCoords.contains(")(") || RegionCoords.contains(") (") || RegionCoords.contains(")  (")) {
            if (GISObjectType == OL_GISObjectType.ANTI_LAYER) {
                RegionCoords = RegionCoords.replace(")(", " "); // Combine all polies into one!
                RegionCoords = RegionCoords.replace(") (", " "); // Combine all polies into one!
            } else {
                RegionCoords = RegionCoords.split("\\)")[0];
            }
        }

        RegionCoords = RegionCoords.replace("  ", " ");
        String delims = " ";
        String[] tokens;
        tokens = RegionCoords.split(delims);

        int nbCoords = tokens.length;
        double[] GISCoords = new double[nbCoords];

        for (int i = 0; i < nbCoords; i++) {
            if (i % 2 == 0) { // latitudes
                GISCoords[i] = Double.parseDouble(tokens[i + 1]);
            } else { // longitudes
                GISCoords[i] = Double.parseDouble(tokens[i - 1]);
            }
        }
        return GISCoords;
    }
}
