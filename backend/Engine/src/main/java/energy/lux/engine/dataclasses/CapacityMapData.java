package energy.lux.engine.dataclasses;

/**
 * What the national capacity map (capaciteitskaart: RNB feeding areas + TenneT stations) says about one grid node.
 * Only the region model has it; every other project leaves GridNode.p_capacityMapData null.
 *
 * Capacities are in kW, null where the grid operator published none. A TenneT station carries the numbers of its
 * whole congestion area (congestionAreaDelivery / congestionAreaFeedIn), not of the station alone. The colour codes
 * are the map's own: -1 no information, 0 transparent, 1 yellow, 2 orange, 3 red.
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class CapacityMapData {
	String name;
	String operator;
	String province;
	Double voltage_kV;
	//The year the capacities are from: the project's forecast year, or the latest year before it the area published
	Integer forecastYear;
	Double capacityDelivery_kW;
	Double capacityFeedIn_kW;
	Double requiredCapacityDelivery_kW;
	Double requiredCapacityFeedIn_kW;
	Double queueDelivery_kW;
	Double queueFeedIn_kW;
	Integer resolvedYearDelivery;
	Integer resolvedYearFeedIn;
	String congestionAreaDelivery;
	String congestionAreaFeedIn;
	Integer colorCodeDelivery;
	Integer colorCodeFeedIn;
}
