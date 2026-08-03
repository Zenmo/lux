package energy.lux.Loader.DataRecords;

import energy.lux.Engine.*;
import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;
import java.util.List;

/** Class.GridNode_data.java. subscope/service_area_polygon/profile_data_kWh are declared but NOT loaded from db.script. */
public record GridNode_data(
        String gridnode_id, String fid, boolean status, OL_GridNodeType type, String description,
        double latitude, double longitude, String parent_node_id, boolean is_capacity_available,
        double capacity_kw, String subscope, String service_area_polygon, double[] profile_data_kWh) {}
