package energy.lux.loader.datarecords;

import energy.lux.engine.optionlists.OL_PVOrientation;

/**
 * SolarfarmData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class SolarfarmData {
		//Set when this farm is an asset of a neighbourhood instead of a grid connection of its own; null for a project's own farms.
		String neighbourhoodcode;
		String gc_id;
		String gc_name;
		String owner_id;
		String streetname;
		Integer house_number;
		String house_letter;
		String house_addition;
		String postalcode;
		String city;
		String gridnode_id;
		boolean initially_active;
		OL_PVOrientation orientation;
		boolean isSliderGC;
		double capacity_electric_kw;
		double connection_capacity_kw;
		Double contracted_delivery_capacity_kw;
		Double contracted_feed_in_capacity_kw;
		double latitude;
		double longitude;
		String polygon;
}
