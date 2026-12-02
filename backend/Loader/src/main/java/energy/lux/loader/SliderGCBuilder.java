package energy.lux.loader;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.loader.datarecords.BatteryData;
import energy.lux.loader.datarecords.DistrictHeatingNodeData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;
import energy.lux.loader.datareader.DataReader;

import java.util.Set;

public class SliderGCBuilder {
    public static final String SLIDER_HEAT_GRID_ID = "Slider Heatgrid";

    private static final String SLIDER_MAIN_SOLAR = "Main solarfarm slider";
    private static final String SLIDER_MAIN_WIND = "Main windfarm slider";
    private static final String SLIDER_MAIN_BATTERY = "Main battery slider";
    private static final String SLIDER_EHUB_SOLAR = "EnergyHub solarfarm slider";
    private static final String SLIDER_EHUB_WIND = "EnergyHub windfarm slider";
    private static final String SLIDER_EHUB_BATTERY = "EnergyHub battery slider";

    private static final Set<String> SLIDER_GC_IDS = Set.of(
            SLIDER_MAIN_SOLAR, SLIDER_MAIN_WIND, SLIDER_MAIN_BATTERY,
            SLIDER_EHUB_SOLAR, SLIDER_EHUB_WIND, SLIDER_EHUB_BATTERY);

    public SliderGCBuilder(){
    }

    /** Whether a connection id is the name of one of the slider connections made here. */
    public static boolean isSliderGC(String gcId) {
        return gcId != null && SLIDER_GC_IDS.contains(gcId);
    }

    public void initializeSpecificSliderGC(DataReader db) {
        SolarfarmData sliderSolarfarm_data = findFirst(db.c_solarfarm_data, sf -> isSliderGC(sf.gc_id()));
        WindfarmData sliderWindfarm_data = findFirst(db.c_windfarm_data, wf -> isSliderGC(wf.gc_id()));
        BatteryData sliderBattery_data = findFirst(db.c_battery_data, bat -> isSliderGC(bat.gc_id()));
        DistrictHeatingNodeData sliderHeatGrid_data =
                findFirst(db.c_districtHeatingNode_data, node -> SLIDER_HEAT_GRID_ID.equals(node.gridnode_id()));

        GridNodeData topGridNode = findFirst(db.c_gridNode_data, node -> node.parent_node_id() == null || node.parent_node_id().isEmpty());
        if (topGridNode == null) {
            throw new RuntimeException("Unable to find a top GridNode without a parent to create slider assets.");
        }
        String topGridNodeID = topGridNode.gridnode_id();

        // e-hub dashboard slider GCs
        if (db.c_companyBuilding_data.size() > 1) {
            addSliderSolarfarm(SLIDER_EHUB_SOLAR, topGridNodeID, db);
            addSliderWindfarm(SLIDER_EHUB_WIND, topGridNodeID, db);
            addSliderBattery(SLIDER_EHUB_BATTERY, topGridNodeID, db);
        }
        // main slider GCs (only if none was present yet — the captured nulls above)
        if (sliderSolarfarm_data == null) addSliderSolarfarm(SLIDER_MAIN_SOLAR, topGridNodeID, db);
        if (sliderWindfarm_data == null) addSliderWindfarm(SLIDER_MAIN_WIND, topGridNodeID, db);
        if (sliderBattery_data == null) addSliderBattery(SLIDER_MAIN_BATTERY, topGridNodeID, db);
        if (sliderHeatGrid_data == null) addSliderHeatGrid(db);
    }

    protected void addSliderSolarfarm(String sliderGCID, String gridNodeID, DataReader db) {
        db.c_solarfarm_data.add(0, SolarfarmData.builder()
                .gc_id(sliderGCID)
                .gc_name("Slider solarfarm")
                .owner_id("Slider solarfarm owner")
                // address fields (streetname..city) and polygon stay null, as in the source
                .gridnode_id(gridNodeID)
                .initially_active(false)
                .orientation(OL_PVOrientation.SOUTH)
                .capacity_electric_kw(0.0)
                .connection_capacity_kw(0.0)
                .contracted_delivery_capacity_kw(0.0)
                .contracted_feed_in_capacity_kw(0.0)
                .latitude(0)
                .longitude(0)
                .build());
    }

    protected void addSliderWindfarm(String sliderGCID, String gridNodeID, DataReader db) {
        db.c_windfarm_data.add(0, WindfarmData.builder()
                .gc_id(sliderGCID)
                .gc_name("Slider windfarm")
                .owner_id("Slider windfarm owner")
                // address fields (streetname..city) and polygon stay null, as in the source
                .gridnode_id(gridNodeID)
                .initially_active(false)
                .capacity_electric_kw(0.0)
                .connection_capacity_kw(0.0)
                .contracted_delivery_capacity_kw(0.0)
                .contracted_feed_in_capacity_kw(0.0)
                .latitude(0)
                .longitude(0)
                .build());
    }

    protected void addSliderBattery(String sliderGCID, String gridNodeID, DataReader db) {
        db.c_battery_data.add(0, BatteryData.builder()
                .gc_id(sliderGCID)
                .gc_name("Slider battery")
                .owner_id("Slider battery owner")
                // address fields (streetname..city) and polygon stay null, as in the source
                .gridnode_id(gridNodeID)
                .initially_active(false)
                .storage_capacity_kwh(0.0)
                .capacity_electric_kw(0.0)
                .connection_capacity_kw(0.0)
                .contracted_delivery_capacity_kw(0.0)
                .contracted_feed_in_capacity_kw(0.0)
                .operation_mode(OL_BatteryOperationMode.PEAK_SHAVING_PARENT_NODE)
                .latitude(0)
                .longitude(0)
                .build());
    }

    protected void addSliderHeatGrid(DataReader db) {
        db.c_districtHeatingNode_data.add(DistrictHeatingNodeData.builder()
                .gridnode_id(SLIDER_HEAT_GRID_ID)
                .status(true)
                .type(OL_HeatNodeType.ROOT)
                .description("Custom toegevoegde Warmtenet")
                .latitude(0.0)
                .longitude(0.0)
                .parent_node_id(null)
                .capacity_kw(1_000_000.0)
                .show_on_map(false)
                .build());
    }
}