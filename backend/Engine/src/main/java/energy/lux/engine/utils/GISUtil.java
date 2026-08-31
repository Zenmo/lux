package energy.lux.engine.utils;

import java.util.List;

import static com.anylogic.engine.Utilities.getDistanceGIS;

/**
 * GISUtil
 */	
public class GISUtil {
	
	public static double calculateManhattanDistance_m(double latitude1, double longitude1, double latitude2, double longitude2) {
		double latDist_m = getDistanceGIS(latitude1, longitude1, latitude2, longitude1); //Use anylogic getDistanceGIS function for point 1 
		double longDist_m = getDistanceGIS(latitude2, longitude1, latitude2, longitude2); //Use anylogic getDistanceGIS function
		double totalDist_m = latDist_m + longDist_m;
		return totalDist_m;
	}
	
	public static double[] calculateSquareCoordinates(double lat, double lon, double area_m2) {
		/**
		 * Computes a list of double[] coordinates representing a perfectly square polygon centered
		 * at (lat, lon) with a physical area of 'area_m2' in square meters, correcting for local latitude "deformation".
		 */
		
		double side_m = Math.sqrt(area_m2);
		double halfSide_m = side_m / 2.0;
		
		// Earth conversion factors (approximate for localized areas)
		double metersPerDegLat = 111320.0;
		double metersPerDegLon = 111320.0 * Math.cos(Math.toRadians(lat));
		
		double offsetLat = halfSide_m / metersPerDegLat;
		double offsetLon = halfSide_m / metersPerDegLon;
		
		return new double[]{
		    lat + offsetLat, lon - offsetLon, // Top-left
		    lat + offsetLat, lon + offsetLon, // Top-right
		    lat - offsetLat, lon + offsetLon, // Bottom-right
		    lat - offsetLat, lon - offsetLon  // Bottom-left
		};
	}
	
	public static double[] calculateTriangleCoordinates(double lat, double lon, double area_m2) {
		/**
		 * Computes a list of double[] coordinates representing a perfectly equilateral triangular polygon centered
		 * at (lat, lon) with a physical area of 'area_m2' in square meters, correcting for local latitude "deformation".
		 */
		
		double side_m = Math.sqrt(4.0 * area_m2 / Math.sqrt(3.0)); // An equilateral triangle's side in meters from its area in m²: Area = (sqrt(3) / 4) * s^2  =>  s = sqrt(4 * Area / sqrt(3))
		double halfSide_m = side_m / 2.0;
		double circumRadius_m = side_m / Math.sqrt(3.0); // Centroid to apex
		double inRadius_m = circumRadius_m / 2.0; // Centroid to base, always half the circumradius
		
		// Earth conversion factors (approximate for localized areas)
		double metersPerDegLat = 111320.0;
		double metersPerDegLon = 111320.0 * Math.cos(Math.toRadians(lat));
		
		double apexOffsetLat = circumRadius_m / metersPerDegLat;
		double baseOffsetLat = inRadius_m / metersPerDegLat;
		double baseOffsetLon = halfSide_m / metersPerDegLon;
		
		return new double[]{
		    lat + apexOffsetLat, lon, // Apex
		    lat - baseOffsetLat, lon + baseOffsetLon, // Bottom-right
		    lat - baseOffsetLat, lon - baseOffsetLon  // Bottom-left
		};
	}
	
	public static double[] calculateDiamondCoordinates(double lat, double lon, double area_m2) {
		/**
		 * Computes a list of double[] coordinates representing a perfectly diamond shaped polygon centered
		 * at (lat, lon) with a physical area of 'area_m2' in square meters, correcting for local latitude "deformation".
		 */
		
		double diagonal_m = Math.sqrt(2.0 * area_m2); // A diamond's diagonal in meters from its area in m²: Area = (d1 * d2) / 2, with d1 == d2 == d  =>  d = sqrt(2 * Area)
		double halfDiagonal_m = diagonal_m / 2.0;
		
		// Earth conversion factors (approximate for localized areas)
		double metersPerDegLat = 111320.0;
		double metersPerDegLon = 111320.0 * Math.cos(Math.toRadians(lat));
		
		double offsetLat = halfDiagonal_m / metersPerDegLat;
		double offsetLon = halfDiagonal_m / metersPerDegLon;
		
		return new double[]{
		    lat + offsetLat, lon, // Top
		    lat, lon + offsetLon, // Right
		    lat - offsetLat, lon, // Bottom
		    lat, lon - offsetLon  // Left
		};
	}

	public static double[] calculateCircleCoordinates(double lat, double lon, double area_m2) {
		/**
		 * Computes a list of double[] coordinates representing a perfectly circular polygon centered
		 * at (lat, lon) with a physical area of 'area_m2' in square meters, correcting for local latitude "deformation".
		 */
		
		double radius_m = Math.sqrt(area_m2 / Math.PI); // A circle's radius in meters from its area in m²: Area = pi * r^2  =>  r = sqrt(Area / pi)

		int numPoints = 48; // Number of points (vertices) to approximate the circle
		double[] polyCoords = new double[numPoints * 2];

		// Earth conversion factors (approximate for localized areas)
		double metersPerDegLat = 111320.0;
		double metersPerDegLon = 111320.0 * Math.cos(Math.toRadians(lat));

		for (int i = 0; i < numPoints; i++) {
		    double angle = 2.0 * Math.PI * i / numPoints;
		    double offsetLat = (radius_m * Math.sin(angle)) / metersPerDegLat;
		    double offsetLon = (radius_m * Math.cos(angle)) / metersPerDegLon;
		    
		    polyCoords[2 * i] = lat + offsetLat;
		    polyCoords[2 * i + 1] = lon + offsetLon;
		}

		return polyCoords;
	}
	

	/**
	 * Area of a closed polygon in square metres, from a flat {@code [lat, lon, lat, lon, ...]} array — the
	 * shape every {@code calculate*Coordinates} helper above returns and the shape
	 * {@code GISBuilder.f_createGISObjectTokens} parses a stored WKT string into.
	 *
	 * <p>This stands in for AnyLogic's {@code GISRegion.area()}, which the custom solar-park flow uses to turn a
	 * drawn shape into an installed capacity (issue #156). Headless lux2 has no {@code GISRegion}, so the
	 * measurement lives here instead.
	 *
	 * <p>Shoelace on a local equirectangular projection, using the SAME flat-earth conversion the helpers above
	 * use (111320 m per degree of latitude, times cos(lat) for longitude) so a square this class generates
	 * measures back to the area it was asked for. Latitude scaling is taken at the polygon's mean latitude,
	 * which is exact enough for a parcel and wrong only over spans far larger than anything drawable here.
	 * The ring need not be explicitly closed; the last vertex wraps to the first either way, and a repeated
	 * closing vertex contributes zero. Fewer than three vertices is not a polygon and measures 0.
	 */
	public static double polygonArea_m2(double[] latLonPairs) {
		if (latLonPairs == null || latLonPairs.length < 6) {
			return 0.0;
		}
		int n = latLonPairs.length / 2;

		double meanLat = 0.0;
		for (int i = 0; i < n; i++) {
			meanLat += latLonPairs[2 * i];
		}
		meanLat /= n;

		double metersPerDegLat = 111320.0;
		double metersPerDegLon = 111320.0 * Math.cos(Math.toRadians(meanLat));

		double twiceArea = 0.0;
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			double xi = latLonPairs[2 * i + 1] * metersPerDegLon;
			double yi = latLonPairs[2 * i] * metersPerDegLat;
			double xj = latLonPairs[2 * j + 1] * metersPerDegLon;
			double yj = latLonPairs[2 * j] * metersPerDegLat;
			twiceArea += (xi * yj) - (xj * yi);
		}
		return Math.abs(twiceArea) / 2.0;
	}
	public static boolean isPointInPolygon(double[] polyCoords, double lat, double lon) {
		/**
		 * Even-odd ray cast: does (lat, lon) lie inside the ring described by 'polyCoords'?
		 * Coordinates are the flat lat-first array [lat1, lon1, lat2, lon2, ...], so the cast runs on (x=lon, y=lat).
		 * This is the containment test the AnyLogic GIS layer performs client-side, which headless has no GISRegion for.
		 */
		
		if (polyCoords == null || polyCoords.length < 6) { return false; } // Fewer than 3 vertices cannot enclose anything
		
		boolean isInside = false;
		int numPoints = polyCoords.length / 2;
		for (int i = 0, j = numPoints - 1; i < numPoints; j = i++) {
		    double lat_i = polyCoords[2 * i], lon_i = polyCoords[2 * i + 1];
		    double lat_j = polyCoords[2 * j], lon_j = polyCoords[2 * j + 1];
		    if ((lat_i > lat) != (lat_j > lat) && lon < (lon_j - lon_i) * (lat - lat_i) / (lat_j - lat_i) + lon_i) {
		        isInside = !isInside;
		    }
		}
		return isInside;
	}
	
	public static double[] convertCoordinatePointsToLatLonArray(List<GISPoint> coordinateList) {
		/**
		 * Computes a list of double[] coordinates from a list of coordinate Points.
		 */
		int size = coordinateList.size();
		double[] polyCoords = new double[size * 2];
		for (int i = 0; i < size; i++) {
		    GISPoint p = coordinateList.get(i);
		    polyCoords[2 * i] = p.getX();
		    polyCoords[2 * i + 1] = p.getY();
		}
		return polyCoords;
	}
	
	public static boolean arePolygonEdgesSelfIntersecting(List<GISPoint> vertices) {
		/**
	     * Checks if a polygon represented by a list of Point vertices is self-intersecting.
	     * Returns true if any two non-adjacent edges intersect.
	     */
		
		int n = vertices.size();
		if (n < 4) {
		    return false; // A polygon with less than 4 vertices cannot self-intersect
		}
		for (int i = 0; i < n; i++) {
            GISPoint p1 = vertices.get(i);
            GISPoint q1 = vertices.get((i + 1) % n);
            for (int j = i + 2; j < n; j++) {
                // Skip adjacent edges (they naturally share a vertex)
                if (i == 0 && j == n - 1) {
                    continue;
                }
                GISPoint p2 = vertices.get(j);
                GISPoint q2 = vertices.get((j + 1) % n);
                if (areSegmentsIntersecting(p1.getX(), p1.getY(), q1.getX(), q1.getY(), p2.getX(), p2.getY(), q2.getX(), q2.getY())) {
                    return true; // Intersection detected
                }
            }
        }
        return false;
	
	}
	
    public static boolean areSegmentsIntersecting(double p1x, double p1y, double q1x, double q1y,
                                            double p2x, double p2y, double q2x, double q2y) {
    	/**
         * Checks if line segment p1q1 and p2q2 intersect.
         */
    	
        int o1 = getOrientation(p1x, p1y, q1x, q1y, p2x, p2y);
        int o2 = getOrientation(p1x, p1y, q1x, q1y, q2x, q2y);
        int o3 = getOrientation(p2x, p2y, q2x, q2y, p1x, p1y);
        int o4 = getOrientation(p2x, p2y, q2x, q2y, q1x, q1y);
        // General Case: Segments cross each other
        if (o1 != o2 && o3 != o4) return true;
        // Special Cases (Collinear segments overlapping)
        if (o1 == 0 && isPointOnSegment(p1x, p1y, p2x, p2y, q1x, q1y)) return true;
        if (o2 == 0 && isPointOnSegment(p1x, p1y, q2x, q2y, q1x, q1y)) return true;
        if (o3 == 0 && isPointOnSegment(p2x, p2y, p1x, p1y, q2x, q2y)) return true;
        if (o4 == 0 && isPointOnSegment(p2x, p2y, q1x, q1y, q2x, q2y)) return true;
        return false;
    }
    
    // Helper: Checks if point q lies on line segment pr
    private static boolean isPointOnSegment(double px, double py, double qx, double qy, double rx, double ry) {
        return qx <= Math.max(px, rx) && qx >= Math.min(px, rx) &&
               qy <= Math.max(py, ry) && qy >= Math.min(py, ry);
    }
    
    // Helper: Finds the orientation of ordered triplet (p, q, r).
    // Returns: 0 -> Collinear, 1 -> Clockwise, 2 -> Counterclockwise
    private static int getOrientation(double px, double py, double qx, double qy, double rx, double ry) {
        double val = (qy - py) * (rx - qx) - (qx - px) * (ry - qy);
        if (DoubleCompare.equalsZero(val)) return 0;
        return (val > 0) ? 1 : 2;
    }


    public static record GISPoint(double x, double y, double z){
        public double getX(){return x;}
        public double getY(){return y;}
        public double getZ(){return z;}
    }
}
