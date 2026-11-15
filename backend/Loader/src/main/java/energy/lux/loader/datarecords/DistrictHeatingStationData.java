package energy.lux.loader.datarecords;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;

/**
 * DistrictHeatingStationData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class DistrictHeatingStationData {
		String gc_id;
		String gc_name;
		String owner_id;
		String gridnode_id;
		String heatnode_id;
		OL_GridConnectionHeatingType heating_type;
		boolean initially_active;
		Double capacity_electricity_kw;
		Double connection_capacity_electricity_kw;
		Double contracted_delivery_capacity_electricity_kw;
		Double contracted_feed_in_capacity_electricity_kw;
		Double capacity_heat_kw;
		Double connection_capacity_heat_kw;
		Double contracted_delivery_capacity_heat_kw;
		Double contracted_feed_in_capacity_heat_kw;
		Double storage_power_kw;
		Double storage_capacity_kwh;
		double latitude;
		double longitude;
		String polygon;
}
