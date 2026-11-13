package energy.lux.loader.datarecords;

import energy.lux.engine.optionlists.OL_HeatNodeType;

/**
 * DistrictHeatingNodeData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class DistrictHeatingNodeData {
		String gridnode_id;
		String fid;
		boolean status;
		OL_HeatNodeType type;
		String description;
		double latitude;
		double longitude;
		String parent_node_id;
		boolean is_capacity_available;
		double capacity_kw;
		String subscope;
		String service_area_polygon;
}
