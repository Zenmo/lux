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
		@lombok.Builder.Default boolean show_on_map = true;

		//Profile information (if present)
		double[] profile_data_kWh;
		OL_GridNodeProfileLoaderType gridNodeProfileLoaderType;
		Double gridnode_profile_timestep_hr;

		//Region model only (capaciteitskaart: RNB voedingsgebieden + TenneT tussenstations), null for every other project
		String name;
		String operator;
		String province;
		Integer forecast_year;
		Double voltage_kv;
		Double capacity_feed_in_kw;
		Double required_capacity_delivery_kw;
		Double required_capacity_feed_in_kw;
		Integer unique_requests_delivery;
		Integer unique_requests_feed_in;
		Double queue_delivery_kw;
		Double queue_feed_in_kw;
		Double forecast_capacity_delivery_kw;
		Double forecast_capacity_feed_in_kw;
		Integer resolved_year_delivery;
		Integer resolved_year_feed_in;
		String congestion_area_delivery;
		String congestion_area_feed_in;
		Integer color_code_delivery;
		Integer color_code_feed_in;
}
