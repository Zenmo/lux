package energy.lux.loader.datarecords;

/**
 * RoofSurfaceData
 */
@lombok.Builder(toBuilder = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class RoofSurfaceData {
	String building_id;
	Integer plane_index;
	Double area_m2;
	Double azimuth_deg;
	Double tilt_deg;
	Double height_m;
}
