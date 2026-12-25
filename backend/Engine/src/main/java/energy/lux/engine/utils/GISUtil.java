package energy.lux.engine.utils;

import java.util.List;

import static com.anylogic.engine.Utilities.getDistanceGIS;

/**
 * GISUtil
 */	
public class GISUtil {
	
	// Earth conversion factors (approximate for localized areas)
	private static final double METERS_PER_DEGREE_LATITUDE = 111320.0;
	
	// Size on the map of one wind turbine: a wind park drawn in the model, or a turbine whose data has no shape
	public static final double WIND_TURBINE_AREA_M2 = 1000;
	
	private static double metersPerDegreeLongitudeAt(double latitude) {
		return METERS_PER_DEGREE_LATITUDE * Math.cos(Math.toRadians(latitude));
	}
	
	public static double calculateManhattanDistance_m(double latitude1, double longitude1, double latitude2, double longitude2) {
		double latitudeDistance_m = getDistanceGIS(latitude1, longitude1, latitude2, longitude1); //Use anylogic getDistanceGIS function for point 1 
		double longitudeDistance_m = getDistanceGIS(latitude2, longitude1, latitude2, longitude2); //Use anylogic getDistanceGIS function
		double totalDistance_m = latitudeDistance_m + longitudeDistance_m;
		return totalDistance_m;
	}
	
	public static double[] calculateSquareCoordinates(double latitude, double longitude, double area_m2) {
		/**
		 * Computes a list of double[] coordinates representing a perfectly square polygon centered
		 * at (latitude, longitude) with a physical area of 'area_m2' in square meters, correcting for local latitude "deformation".
		 */
		
		double side_m = Math.sqrt(area_m2);
		double halfSide_m = side_m / 2.0;
		
		double metersPerDegreeLongitude = metersPerDegreeLongitudeAt(latitude);
		
		double offsetLatitude = halfSide_m / METERS_PER_DEGREE_LATITUDE;
		double offsetLongitude = halfSide_m / metersPerDegreeLongitude;
		
		return new double[]{
		    latitude + offsetLatitude, longitude - offsetLongitude, // Top-left
		    latitude + offsetLatitude, longitude + offsetLongitude, // Top-right
		    latitude - offsetLatitude, longitude + offsetLongitude, // Bottom-right
		    latitude - offsetLatitude, longitude - offsetLongitude  // Bottom-left
		};
	}
	
	public static double[] calculateTriangleCoordinates(double latitude, double longitude, double area_m2) {
		/**
		 * Computes a list of double[] coordinates representing a perfectly equilateral triangular polygon centered
		 * at (latitude, longitude) with a physical area of 'area_m2' in square meters, correcting for local latitude "deformation".
		 */
		
		double side_m = Math.sqrt(4.0 * area_m2 / Math.sqrt(3.0)); // An equilateral triangle's side in meters from its area in m²: Area = (sqrt(3) / 4) * s^2  =>  s = sqrt(4 * Area / sqrt(3))
		double halfSide_m = side_m / 2.0;
		double circumRadius_m = side_m / Math.sqrt(3.0); // Centroid to apex
		double inRadius_m = circumRadius_m / 2.0; // Centroid to base, always half the circumradius
		
		double metersPerDegreeLongitude = metersPerDegreeLongitudeAt(latitude);
		
		double apexOffsetLatitude = circumRadius_m / METERS_PER_DEGREE_LATITUDE;
		double baseOffsetLatitude = inRadius_m / METERS_PER_DEGREE_LATITUDE;
		double baseOffsetLongitude = halfSide_m / metersPerDegreeLongitude;
		
		return new double[]{
		    latitude + apexOffsetLatitude, longitude, // Apex
		    latitude - baseOffsetLatitude, longitude + baseOffsetLongitude, // Bottom-right
		    latitude - baseOffsetLatitude, longitude - baseOffsetLongitude  // Bottom-left
		};
	}
	
	public static double[] calculateDiamondCoordinates(double latitude, double longitude, double area_m2) {
		/**
		 * Computes a list of double[] coordinates representing a perfectly diamond shaped polygon centered
		 * at (latitude, longitude) with a physical area of 'area_m2' in square meters, correcting for local latitude "deformation".
		 */
		
		double diagonal_m = Math.sqrt(2.0 * area_m2); // A diamond's diagonal in meters from its area in m²: Area = (d1 * d2) / 2, with d1 == d2 == d  =>  d = sqrt(2 * Area)
		double halfDiagonal_m = diagonal_m / 2.0;
		
		double metersPerDegreeLongitude = metersPerDegreeLongitudeAt(latitude);
		
		double offsetLatitude = halfDiagonal_m / METERS_PER_DEGREE_LATITUDE;
		double offsetLongitude = halfDiagonal_m / metersPerDegreeLongitude;
		
		return new double[]{
		    latitude + offsetLatitude, longitude, // Top
		    latitude, longitude + offsetLongitude, // Right
		    latitude - offsetLatitude, longitude, // Bottom
		    latitude, longitude - offsetLongitude  // Left
		};
	}

	public static double[] calculateCircleCoordinates(double latitude, double longitude, double area_m2) {
		/**
		 * Computes a list of double[] coordinates representing a perfectly circular polygon centered
		 * at (latitude, longitude) with a physical area of 'area_m2' in square meters, correcting for local latitude "deformation".
		 */
		
		double radius_m = Math.sqrt(area_m2 / Math.PI); // A circle's radius in meters from its area in m²: Area = pi * r^2  =>  r = sqrt(Area / pi)

		int numberOfPoints = 48; // Number of points (vertices) to approximate the circle
		double[] polygonCoordinates = new double[numberOfPoints * 2];

		double metersPerDegreeLongitude = metersPerDegreeLongitudeAt(latitude);

		for (int i = 0; i < numberOfPoints; i++) {
		    double angle = 2.0 * Math.PI * i / numberOfPoints;
		    double offsetLatitude = (radius_m * Math.sin(angle)) / METERS_PER_DEGREE_LATITUDE;
		    double offsetLongitude = (radius_m * Math.cos(angle)) / metersPerDegreeLongitude;
		    
		    polygonCoordinates[2 * i] = latitude + offsetLatitude;
		    polygonCoordinates[2 * i + 1] = longitude + offsetLongitude;
		}

		return polygonCoordinates;
	}
	
	public static String toPolygonString(double[] latitudeLongitudePairs) {
		/**
		 * Writes a flat [lat1, lon1, lat2, lon2, ...] array as the polygon text a map shape is stored in, longitude first.
		 */
		
		StringBuilder polygon = new StringBuilder("POLYGON ((");
		for (int i = 0; i < latitudeLongitudePairs.length; i += 2) {
		    if (i > 0) polygon.append(',');
		    polygon.append(latitudeLongitudePairs[i + 1]).append(',').append(latitudeLongitudePairs[i]);
		}
		return polygon.append("))").toString();
	}

	public static double polygonArea_m2(double[] latitudeLongitudePairs) {
		if (latitudeLongitudePairs == null || latitudeLongitudePairs.length < 6) {
			return 0.0;
		}
		int n = latitudeLongitudePairs.length / 2;

		double meanLatitude = 0.0;
		for (int i = 0; i < n; i++) {
			meanLatitude += latitudeLongitudePairs[2 * i];
		}
		meanLatitude /= n;

		double metersPerDegreeLongitude = metersPerDegreeLongitudeAt(meanLatitude);

		double twiceArea = 0.0;
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			double xi = latitudeLongitudePairs[2 * i + 1] * metersPerDegreeLongitude;
			double yi = latitudeLongitudePairs[2 * i] * METERS_PER_DEGREE_LATITUDE;
			double xj = latitudeLongitudePairs[2 * j + 1] * metersPerDegreeLongitude;
			double yj = latitudeLongitudePairs[2 * j] * METERS_PER_DEGREE_LATITUDE;
			twiceArea += (xi * yj) - (xj * yi);
		}
		return Math.abs(twiceArea) / 2.0;
	}
	public static boolean isPointInPolygon(double[] polygonCoordinates, double latitude, double longitude) {
		/**
		 * Even-odd ray cast: does (latitude, longitude) lie inside the ring described by 'polygonCoordinates'?
		 * Coordinates are the flat latitude-first array [latitude1, longitude1, latitude2, longitude2, ...], so the cast runs on (x=longitude, y=latitude).
		 * This is the containment test the AnyLogic GIS layer performs client-side, which headless has no GISRegion for.
		 */
		
		if (polygonCoordinates == null || polygonCoordinates.length < 6) { return false; } // Fewer than 3 vertices cannot enclose anything
		
		boolean isInside = false;
		int numberOfPoints = polygonCoordinates.length / 2;
		for (int i = 0, j = numberOfPoints - 1; i < numberOfPoints; j = i++) {
		    double latitudeI = polygonCoordinates[2 * i], longitudeI = polygonCoordinates[2 * i + 1];
		    double latitudeJ = polygonCoordinates[2 * j], longitudeJ = polygonCoordinates[2 * j + 1];
		    if ((latitudeI > latitude) != (latitudeJ > latitude) && longitude < (longitudeJ - longitudeI) * (latitude - latitudeI) / (latitudeJ - latitudeI) + longitudeI) {
		        isInside = !isInside;
		    }
		}
		return isInside;
	}
	
	public static double[] convertCoordinatePointsToLatitudeLongitudeArray(List<GISPoint> coordinateList) {
		/**
		 * Computes a list of double[] coordinates from a list of coordinate Points.
		 */
		int size = coordinateList.size();
		double[] polygonCoordinates = new double[size * 2];
		for (int i = 0; i < size; i++) {
		    GISPoint p = coordinateList.get(i);
		    polygonCoordinates[2 * i] = p.getX();
		    polygonCoordinates[2 * i + 1] = p.getY();
		}
		return polygonCoordinates;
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
        double value = (qy - py) * (rx - qx) - (qx - px) * (ry - qy);
        if (DoubleCompare.equalsZero(value)) return 0;
        return (value > 0) ? 1 : 2;
    }

    public static record GISPoint(double x, double y, double z){
        public double getX(){return x;}
        public double getY(){return y;}
        public double getZ(){return z;}
    }
}
