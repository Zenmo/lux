package energy.lux.uiservices.maplayers;

import energy.lux.dto.HeatGridIds;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.I_ProfileAsset;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.engine.optionlists.OL_Sectors;
import energy.lux.loader.SliderGCBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class HeatGridLayer {

    private static final List<OL_GridConnectionHeatingType> DISTRICT_HEAT_TYPES = List.of(OL_GridConnectionHeatingType.DISTRICTHEAT, OL_GridConnectionHeatingType.LT_DISTRICTHEAT);
    private static final List<OL_Sectors> NEIGHBOURHOOD_SECTORS = List.of(OL_Sectors.HOUSEHOLDS, OL_Sectors.SERVICES, OL_Sectors.INDUSTRY, OL_Sectors.AGRICULTURE);

    private HeatGridLayer() {
    }

    public static HeatGridIds idsOf(EnergyModel energyModel, GridNode gridNode) {
        if (gridNode.p_energyCarrier != OL_EnergyCarriers.HEAT) {
            return null;
        }
        if (SliderGCBuilder.SLIDER_HEAT_GRID_ID.equals(gridNode.p_gridNodeID)
                && gridNode.c_connectedGridConnections.stream().noneMatch(gc -> gc.v_isActive)) {
            return null;
        }
        return idsFrom(energyModel, gridNode);
    }

    private static HeatGridIds idsOf(EnergyModel energyModel, GridConnection gridConnection) {
        if (gridConnection.p_parentNodeHeat == null || !takesDistrictHeat(gridConnection)) {
            return null;
        }
        return idsFrom(energyModel, gridConnection.p_parentNodeHeat);
    }

    public static HeatGridIds idsOf(EnergyModel energyModel, GIS_Object building) {
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (!gridConnection.v_isActive) {
                continue;
            }
            HeatGridIds ids = idsOf(energyModel, gridConnection);
            if (ids != null) {
                return ids;
            }
        }
        return null;
    }

    private static boolean takesDistrictHeat(GridConnection gridConnection) {
        if (gridConnection.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood neighbourhood) {
            for (OL_Sectors sector : NEIGHBOURHOOD_SECTORS) {
                for (OL_GridConnectionHeatingType type : neighbourhood.getHeatAssetTypes(sector)) {
                    if (!DISTRICT_HEAT_TYPES.contains(type)) {
                        continue;
                    }
                    I_ProfileAsset profile = neighbourhood.getHeatDemandProfile(sector, type);
                    if (profile != null && profile.getTotalConsumption_kWh() > 0.0) {
                        return true;
                    }
                }
            }
            return false;
        }
        OL_GridConnectionHeatingType heatingType = gridConnection.f_getCurrentHeatingType();
        return DISTRICT_HEAT_TYPES.contains(heatingType) || heatingType == OL_GridConnectionHeatingType.CUSTOM;
    }

    private static HeatGridIds idsFrom(EnergyModel energyModel, GridNode gridNode) {
        return new HeatGridIds(nodeIdOf(energyModel, gridNode, OL_HeatNodeType.ROOT), nodeIdOf(energyModel, gridNode, OL_HeatNodeType.TRANSPORT), nodeIdOf(energyModel, gridNode, OL_HeatNodeType.DISTRIBUTION));
    }

    private static String nodeIdOf(EnergyModel energyModel, GridNode gridNode, OL_HeatNodeType type) {
        Set<GridNode> seen = new HashSet<>();
        GridNode node = gridNode;
        while (node != null && seen.add(node)) {
            if (node.p_heatNodeType == type) {
                return node.p_gridNodeID;
            }
            node = parentOf(energyModel, node);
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
