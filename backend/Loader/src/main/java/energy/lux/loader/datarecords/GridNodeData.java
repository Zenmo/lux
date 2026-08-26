package energy.lux.loader.datarecords;

import energy.lux.engine.optionlists.OL_GridNodeProfileLoaderType;
import energy.lux.engine.optionlists.OL_GridNodeType;

/**
 * GridNodeData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class GridNodeData {
		String gridnode_id;
		String fid;
		boolean status;
		OL_GridNodeType type;
		String description;
		double latitude;
		double longitude;
		String parent_node_id;
		boolean is_capacity_available;
		double capacity_kw;
		String subscope;
		String service_area_polygon;

		//Profile information (if present)
		double[] profile_data_kWh;
		OL_GridNodeProfileLoaderType gridNodeProfileLoaderType;
		Double gridnode_profile_timestep_hr;
}
