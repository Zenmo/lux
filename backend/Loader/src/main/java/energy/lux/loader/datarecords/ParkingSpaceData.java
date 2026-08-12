package energy.lux.loader.datarecords;

import energy.lux.engine.optionlists.OL_ParkingSpaceType;

/**
 * ParkingSpaceData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class ParkingSpaceData {
	//Database column name
	String parking_id;
	String street;
	OL_ParkingSpaceType type;
	String additional_info;

	Double pv_potential_kwp;

	String gridnode_id;

	Double latitude;
	Double longitude;
	String polygon;
}
