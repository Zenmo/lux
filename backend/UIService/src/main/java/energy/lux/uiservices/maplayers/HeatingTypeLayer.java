package energy.lux.uiservices.maplayers;

import energy.lux.dto.HeatingType;
import energy.lux.engine.energyassets.I_ProfileAsset;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_Sectors;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class HeatingTypeLayer {

    private static final double DOMINANT_SHARE_FR = 0.9;
    private static final List<OL_Sectors> NEIGHBOURHOOD_SECTORS = List.of(OL_Sectors.HOUSEHOLDS, OL_Sectors.SERVICES, OL_Sectors.INDUSTRY, OL_Sectors.AGRICULTURE);

    private HeatingTypeLayer() {
    }

    public static HeatingType of(GIS_Building building) {
        boolean hasNone = false;
        HeatingType heated = null;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (!gridConnection.v_isActive) {
                continue;
            }
            HeatingType type = of(gridConnection);
            if (type == null) {
                continue;
            }
            if (type == HeatingType.NONE) {
                hasNone = true;
                continue;
            }
            if (heated != null && heated != type) {
                return HeatingType.MIXED;
            }
            heated = type;
        }
        if (heated != null) {
            return heated;
        }
        return hasNone ? HeatingType.NONE : null;
    }

    public static HeatingType of(GridConnection gridConnection) {
        if (gridConnection.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood neighbourhood) {
            return dominantOf(neighbourhood);
        }
        return fromEngine(gridConnection.f_getCurrentHeatingType());
    }

    private static HeatingType dominantOf(J_HeatingManagementNeighborhood neighbourhood) {
        Map<OL_GridConnectionHeatingType, Double> heat_kWh = new EnumMap<>(OL_GridConnectionHeatingType.class);
        double total_kWh = 0.0;
        for (OL_Sectors sector : NEIGHBOURHOOD_SECTORS) {
            for (OL_GridConnectionHeatingType type : neighbourhood.getHeatAssetTypes(sector)) {
                I_ProfileAsset profile = neighbourhood.getHeatDemandProfile(sector, type);
                if (profile == null) {
                    continue;
                }
                double typeHeat_kWh = profile.getTotalConsumption_kWh();
                if (!Double.isFinite(typeHeat_kWh) || typeHeat_kWh <= 0.0) {
                    continue;
                }
                heat_kWh.merge(type, typeHeat_kWh, Double::sum);
                total_kWh += typeHeat_kWh;
            }
        }
        if (total_kWh <= 0.0) {
            return HeatingType.NONE;
        }
        for (Map.Entry<OL_GridConnectionHeatingType, Double> entry : heat_kWh.entrySet()) {
            if (entry.getValue() / total_kWh > DOMINANT_SHARE_FR) {
                return fromEngine(entry.getKey());
            }
        }
        return HeatingType.MIXED;
    }

    private static HeatingType fromEngine(OL_GridConnectionHeatingType type) {
        if (type == null || type == OL_GridConnectionHeatingType.UNKNOWN) {
            return null;
        }
        return HeatingType.valueOf(type.name());
    }
}
