package energy.lux.uiservices.maplayers;

import energy.lux.dto.EnergyLabel;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridConnectionEnergyLabel;

/**
 * The energy label map layer: the worst energy label in a building.
 */
public final class EnergyLabelLayer {

    private EnergyLabelLayer() {
    }

    /**
     * The worst label among the connections in the building that are switched on, so a building with one G
     * does not show as A. A connection without a known label is left out. Empty when none has one.
     */
    public static EnergyLabel worstOf(GIS_Building building) {
        EnergyLabel worst = null;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (!gridConnection.v_isActive) {
                continue;
            }
            EnergyLabel label = labelOf(gridConnection.p_energyLabel);
            if (label != null && (worst == null || label.ordinal() > worst.ordinal())) {
                worst = label;
            }
        }
        return worst;
    }

    private static EnergyLabel labelOf(OL_GridConnectionEnergyLabel label) {
        if (label == null) {
            return null;
        }
        return switch (label) {
            case A -> EnergyLabel.A;
            case B -> EnergyLabel.B;
            case C -> EnergyLabel.C;
            case D -> EnergyLabel.D;
            case E -> EnergyLabel.E;
            case F -> EnergyLabel.F;
            case G -> EnergyLabel.G;
            case NONE, UNKNOWN -> null;
        };
    }
}
