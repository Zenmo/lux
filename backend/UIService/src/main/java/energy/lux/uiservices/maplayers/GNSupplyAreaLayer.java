package energy.lux.uiservices.maplayers;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridNodeType;
import java.util.HashSet;
import java.util.Set;

public final class GNSupplyAreaLayer {

    private GNSupplyAreaLayer() {
    }

    public static String nodeIdOf(EnergyModel energyModel, GridNode gridNode, OL_GridNodeType type) {
        Set<GridNode> seen = new HashSet<>();
        GridNode node = gridNode;
        while (node != null && seen.add(node)) {
            if (node.p_nodeType == type) {
                return node.p_gridNodeID;
            }
            node = parentOf(energyModel, node);
        }
        return null;
    }

    public static String nodeIdOf(EnergyModel energyModel, GridConnection gridConnection, OL_GridNodeType type) {
        if (gridConnection.p_parentNodeElectric == null) {
            return null;
        }
        return nodeIdOf(energyModel, gridConnection.p_parentNodeElectric, type);
    }

    public static String nodeIdOf(EnergyModel energyModel, GIS_Building building, OL_GridNodeType type) {
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (!gridConnection.v_isActive) {
                continue;
            }
            String nodeId = nodeIdOf(energyModel, gridConnection, type);
            if (nodeId != null) {
                return nodeId;
            }
        }
        return null;
    }

    private static GridNode parentOf(EnergyModel energyModel, GridNode gridNode) {
        String parentId = gridNode.p_parentNodeID;
        if (parentId == null) {
            return null;
        }
        for (GridNode candidate : energyModel.pop_gridNodes) {
            if (parentId.equals(candidate.p_gridNodeID)) {
                return candidate;
            }
        }
        return null;
    }
}
