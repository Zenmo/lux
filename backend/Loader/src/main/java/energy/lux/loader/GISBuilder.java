package energy.lux.loader;

import java.util.ArrayList;
import java.util.List;

import com.anylogic.engine.Utilities;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gis.GISBuilding;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.gis.GISParcel;
import energy.lux.engine.gis.RoofSurface;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.NullUtil;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.CableData;
import energy.lux.loader.datarecords.NeighbourhoodData;
import energy.lux.loader.datarecords.ParcelData;
import energy.lux.loader.datarecords.RoofSurfaceData;

public class GISBuilder {

    public GISBuilder() {
    }

    public RemainingTotalsManager f_createGISRegions(List<NeighbourhoodData> c_neighbourhood_data, RemainingTotalsManager remainingTotalsManager, EnergyModel energyModel) {
        for (NeighbourhoodData NBH : c_neighbourhood_data) {
            GISObject gisObject = f_createGISObject(NBH.neighbourhoodcode(), NBH.latitude(), NBH.longitude(), NBH.polygon(), NBH.neighbourhoodtype(), energyModel);
            gisObject.annotation = NBH.neighbourhoodname();

	        //Energy totals
            remainingTotalsManager.addNBH(NBH);
        }
        return remainingTotalsManager;
    }

    public GISObject f_createGISObject(String name, double lat, double lon, String polygonString, OL_GISObjectType GISObjectType, EnergyModel energyModel){
        GISObject gisObject = energyModel.addGISObject();

        gisObject.id = name;
        gisObject.annotation = gisObject.id;
        gisObject.gisObjectType = GISObjectType;

        //position and coordinates
        gisObject.latitude = lat;
        gisObject.longitude = lon;
        gisObject.setLatLon(gisObject.latitude, gisObject.longitude);		

        //Store GISData
        gisObject.gisRegionCoordinates = polygonString;

        return gisObject;
    }

    public GISBuilding f_createGISBuilding(BuildingData buildingData, GridConnection parentGC, EnergyModel energyModel) {
        GISBuilding b = energyModel.addGISBuilding();
        b.energyModel = energyModel;
        b.onCreate();

        b.id = buildingData.building_id();
        b.gisObjectType = OL_GISObjectType.BUILDING;

        // Adres data
        b.annotation = buildingData.annotation();

        //Store polygon data
        b.gisRegionCoordinates = buildingData.polygon();
        b.gisRegionCoordinates3D = buildingData.polygon_3d();
        f_addRoofSurfaces(b, buildingData);

        // Lat/lon
        double[] bLatLon = f_buildingLatLon(buildingData.polygon(), buildingData.latitude(), buildingData.longitude());
        b.latitude = bLatLon[0];
        b.longitude = bLatLon[1];
        b.setLatLon(b.latitude, b.longitude);

        // Define roof surface area
        b.roofSurfaceArea_m2 = NullUtil.zeroIfNull(buildingData.polygon_area_m2());

        // Define floor surface area
        b.floorSurfaceArea_m2 = NullUtil.zeroIfNull(buildingData.address_floor_surface_m2());

        //Add to collections
        b.containedGridConnections.add(parentGC);
        parentGC.connectedGISObjects.add(b);

        return b;
    }


    private void f_addRoofSurfaces(GISBuilding building, BuildingData buildingData) {
        List<RoofSurfaceData> planes = buildingData.roof_surfaces();
        if (planes == null) return;
        for (RoofSurfaceData p : planes) {
            if (p.area_m2() == null || p.azimuth_deg() == null || p.tilt_deg() == null || p.height_m() == null) {
                continue;
            }
            RoofSurface surface = new RoofSurface();
            surface.area_m2 = p.area_m2();
            surface.azimuth_deg = p.azimuth_deg();
            surface.tilt_deg = p.tilt_deg();
            surface.height_m = p.height_m();
            building.roofSurfaces.add(surface);
        }
    }

    public void f_createGISParcels(List<ParcelData> c_parcel_data, EnergyModel energyModel){
        for (ParcelData dataParcel : c_parcel_data) {
		
            GISParcel parcel = energyModel.addGISParcel();
            
            parcel.id = dataParcel.parcel_id();
            parcel.gisObjectType = OL_GISObjectType.PARCEL;

            parcel.latitude = dataParcel.latitude();
            parcel.longitude = dataParcel.longitude();
            parcel.setLatLon(parcel.latitude, parcel.longitude);	

            //Storing the polygon data	
            parcel.gisRegionCoordinates = dataParcel.polygon();
        }
    }

    public void f_createRemainingBuildings(List<BuildingData> c_remainingBuilding_data, EnergyModel energyModel){
        for (BuildingData remainingBuilding_data : c_remainingBuilding_data) {
	
            GISBuilding building = energyModel.addGISBuilding();
            building.id = remainingBuilding_data.building_id();
            building.longitude = remainingBuilding_data.longitude();
            building.latitude = remainingBuilding_data.latitude();
            building.setLatLon(building.latitude, building.longitude);		
            building.gisObjectType = OL_GISObjectType.REMAINING_BUILDING;
            building.gisRegionCoordinates = remainingBuilding_data.polygon();
            building.gisRegionCoordinates3D = remainingBuilding_data.polygon_3d();
            f_addRoofSurfaces(building, remainingBuilding_data);
        }
    }

    public void f_createGISCables(List<CableData> c_cable_data, EnergyModel energyModel){
        //Create cables
        for (CableData dataCable : c_cable_data) {
            GISObject gisObject = energyModel.addGISObject();

            gisObject.id = dataCable.fid();
            gisObject.annotation = dataCable.label();
            gisObject.gisObjectType = dataCable.type();

            //position and coordinates
            gisObject.latitude = dataCable.latitude();
            gisObject.longitude = dataCable.longitude();
            gisObject.setLatLon(gisObject.latitude, gisObject.longitude);		

            //Store GISData
            gisObject.gisRegionCoordinates = dataCable.line();
        }
    }


    
    public void f_connectGCToExistingBuilding(GridConnection connectingGC, GISBuilding existingBuilding, BuildingData connectingBuildingData) {
        //Get the total roof surface of the building
        double buildingRoofSurface = existingBuilding.roofSurfaceArea_m2;

        //Building roof surface removal from all earlier connected GC (so excluding the new one!)
        int currentAmountOfConnectedGCWithBuilding = existingBuilding.containedGridConnections.size();
        for (GridConnection earlierConnectedGC : existingBuilding.containedGridConnections) {
            earlierConnectedGC.roofSurfaceArea_m2 -= buildingRoofSurface / currentAmountOfConnectedGCWithBuilding;

            if (earlierConnectedGC.roofSurfaceArea_m2 < 0) {
                throw new RuntimeException("Negative roofsurface for GC: " + earlierConnectedGC.gridConnectionID + " after removal of earlier distributed building roofsurface. This should never be possible!");
            }
        }

        //Connect new GC to the building now
        existingBuilding.containedGridConnections.add(connectingGC);
        connectingGC.connectedGISObjects.add(existingBuilding);

        //Adding the newly distributed roof surfaces to the gc (now including the new one!)
        int newAmountOfConnectedGCWithBuilding = currentAmountOfConnectedGCWithBuilding + 1;
        for (GridConnection connectedGC : existingBuilding.containedGridConnections) {
            connectedGC.roofSurfaceArea_m2 += buildingRoofSurface / newAmountOfConnectedGCWithBuilding;
        }

        //Also add the new connecting building data address floor surface
        existingBuilding.floorSurfaceArea_m2 += connectingBuildingData.address_floor_surface_m2();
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
    protected double[] f_buildingLatLon(String polygon, Double rowLat, Double rowLon) {
        if (polygon != null && !polygon.isBlank()) {
            double[] pts = f_createGISObjectTokens(polygon, OL_GISObjectType.BUILDING);
            return new double[]{ pts[0], pts[1] };
        }
        return new double[]{ NullUtil.zeroIfNull(rowLat), NullUtil.zeroIfNull(rowLon) };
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
    // parse the stored gisRegionCoordinates with the SAME verbatim parser the loader uses - one parser, one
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

    /**
     * The 3D sibling of f_createGISObjectTokens: parses a MULTIPOLYGON Z or
     * POLYGON Z into ONE LIST OF RINGS PER SURFACE, each ring a flat double[] of
     * [lat1, lon1, z1, lat2, lon2, z2, ...]. The first ring of a surface is its outline; any
     * further rings are holes in it.
     *
     * WKT IS LON-FIRST, THE REST OF THIS CODEBASE IS LAT-FIRST. Every point is reordered from
     * {lon lat z} to {lat, lon, z} here, exactly as the 2D function reorders its pairs — the
     * difference is that the swap happens within TRIPLES, not pairs. Reusing the pair loop on 3D input
     * yields mirrored geometry at nonsense heights.
     */
    public static List<List<double[]>> f_createGISObject3DTokens(String RegionCoords) {
        if (RegionCoords == null || RegionCoords.isBlank()) {
            return new ArrayList<>();
        }
        String wkt = RegionCoords.trim();
        String upper = wkt.toUpperCase();

        // Coordinates sit one level deeper in a MULTIPOLYGON than in a POLYGON:
        //   MULTIPOLYGON Z ( ( ( pts ) ) )   -> depth 3
        //   POLYGON Z      ( ( pts ) )       -> depth 2
        final int coordDepth;
        if (upper.startsWith("MULTIPOLYGON")) {
            coordDepth = 3;
        } else if (upper.startsWith("POLYGON")) {
            coordDepth = 2;
        } else {
            throw new RuntimeException("Not a POLYGON or MULTIPOLYGON: " + head(wkt));
        }
        int open = wkt.indexOf('(');
        if (open < 0) {
            throw new RuntimeException("No coordinate list in: " + head(wkt));
        }

        List<List<double[]>> surfaces = new ArrayList<>();
        List<double[]> current = null;
        StringBuilder ring = new StringBuilder();
        int depth = 0;

        for (int i = open; i < wkt.length(); i++) {
            char ch = wkt.charAt(i);
            if (ch == '(') {
                depth++;
                if (depth == coordDepth - 1) current = new ArrayList<>();  // a new surface starts
                if (depth == coordDepth) ring.setLength(0);                // a new ring starts
            } else if (ch == ')') {
                if (depth == coordDepth) {
                    double[] pts = parseRing(ring.toString(), wkt);
                    // A ring needs 3 points to bound anything. A hole that does not is simply absent;
                    // an OUTLINE that does not means the whole surface is dropped, below.
                    if (pts.length >= 9 && current != null) current.add(pts);
                } else if (depth == coordDepth - 1 && current != null) {
                    // Surface closed. Keep it only if its outline survived — a hole without an outline
                    // has nothing to be a hole in.
                    if (!current.isEmpty()) surfaces.add(current);
                    current = null;
                }
                depth--;
                if (depth == 0) break;
            } else if (depth == coordDepth) {
                ring.append(ch);
            }
        }
        return surfaces;
    }

    /** One ring's inner text ({@code "lon lat z, lon lat z, ..."}) to a flat lat-first triple array. */
    private static double[] parseRing(String ringText, String whole) {
        String[] points = ringText.split(",");
        double[] out = new double[points.length * 3];
        int n = 0;
        for (String point : points) {
            String[] parts = point.trim().split("\\s+");
            if (parts.length < 3) {
                throw new RuntimeException(
                        "Expected a 3D coordinate 'lon lat z' but found '" + point.trim() + "' in " + head(whole));
            }
            out[n++] = Double.parseDouble(parts[1]);   // lat
            out[n++] = Double.parseDouble(parts[0]);   // lon
            out[n++] = Double.parseDouble(parts[2]);   // z
        }
        return out;
    }

    /** First 60 characters of a WKT string, for error messages that would otherwise be megabytes long. */
    private static String head(String s) {
        return s.length() <= 60 ? s : s.substring(0, 60) + "...";
    }
}
