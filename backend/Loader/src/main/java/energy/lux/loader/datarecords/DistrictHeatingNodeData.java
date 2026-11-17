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
		double capacity_kw;
		@lombok.Builder.Default boolean show_on_map = true;
}
