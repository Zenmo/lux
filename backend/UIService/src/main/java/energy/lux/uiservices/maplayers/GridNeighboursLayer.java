package energy.lux.uiservices.maplayers;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridNodeType;
import java.util.HashSet;
import java.util.Set;

/**
 * The grid neighbours map layer: which grid loop something hangs under. A grid loop is a medium-voltage ring
 * in the grid, and everything under the same ring gets the same colour.
 */
public final class GridNeighboursLayer {

    private GridNeighboursLayer() {
    }

    /**
     * The ring of a grid node: the node itself when it is a ring, otherwise the first ring above it. Empty
     * when there is none above it.
     */
    public static String loopIdOf(EnergyModel energyModel, GridNode gridNode) {
        Set<GridNode> seen = new HashSet<>();
        GridNode node = gridNode;
        while (node != null && seen.add(node)) {
            if (node.p_nodeType == OL_GridNodeType.SUBMV) {
                return node.p_gridNodeID;
            }
            node = parentOf(energyModel, node);
        }
        return null;
    }

    /**
     * The ring of a connection: the ring of the grid node it hangs from.
     */
    public static String loopIdOf(EnergyModel energyModel, GridConnection gridConnection) {
        return gridConnection.p_parentNodeElectric == null
                ? null
                : loopIdOf(energyModel, gridConnection.p_parentNodeElectric);
    }

    /**
     * The ring of a building: that of the first connection in it, switched on, that hangs under a ring.
     */
    public static String loopIdOf(EnergyModel energyModel, GIS_Building building) {
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (!gridConnection.v_isActive) {
                continue;
            }
            String loopId = loopIdOf(energyModel, gridConnection);
            if (loopId != null) {
                return loopId;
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
