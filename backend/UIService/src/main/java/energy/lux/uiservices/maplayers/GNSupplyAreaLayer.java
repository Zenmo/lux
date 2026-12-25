package energy.lux.uiservices.maplayers;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.gis.GISObject;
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
            if (node.nodeType == type) {
                return node.gridNodeID;
            }
            node = parentOf(energyModel, node);
        }
        return null;
    }

    private static String nodeIdOf(EnergyModel energyModel, GridConnection gridConnection, OL_GridNodeType type) {
        if (gridConnection.parentNodeElectric == null) {
            return null;
        }
        return nodeIdOf(energyModel, gridConnection.parentNodeElectric, type);
    }

    public static String nodeIdOf(EnergyModel energyModel, GISObject building, OL_GridNodeType type) {
        for (GridConnection gridConnection : building.containedGridConnections) {
            if (!gridConnection.isActive) {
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
        String parentId = gridNode.parentNodeID;
        if (parentId == null) {
            return null;
        }
        for (GridNode candidate : energyModel.gridNodes) {
            if (parentId.equals(candidate.gridNodeID)) {
                return candidate;
            }
        }
        return null;
    }
}
