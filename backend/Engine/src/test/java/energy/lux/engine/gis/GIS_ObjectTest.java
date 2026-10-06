package energy.lux.engine.gis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import org.junit.jupiter.api.Test;

/**
 * The PV installed on a building is the PV of the grid connections in it.
 */
public class GIS_ObjectTest {
    private static GridConnection connectionWithPV(EnergyModel energyModel, double installedPVPower_kW) {
        GridConnection gridConnection = energyModel.add_pop_gridConnections();
        gridConnection.v_isActive = true;
        gridConnection.v_liveAssetsMetaData.totalInstalledPVPower_kW = installedPVPower_kW;
        return gridConnection;
    }

    @Test
    void aBuildingAddsUpThePVOfItsConnections() {
        EnergyModel energyModel = new EnergyModel();
        GIS_Building building = energyModel.add_pop_GIS_Buildings();
        building.c_containedGridConnections.add(connectionWithPV(energyModel, 6.0));
        building.c_containedGridConnections.add(connectionWithPV(energyModel, 4.5));

        assertEquals(10.5, building.f_getInstalledPVPower_kW(), 1e-9);
    }

    @Test
    void aConnectionThatIsSwitchedOffDoesNotCount() {
        EnergyModel energyModel = new EnergyModel();
        GIS_Building building = energyModel.add_pop_GIS_Buildings();
        building.c_containedGridConnections.add(connectionWithPV(energyModel, 6.0));
        GridConnection switchedOff = connectionWithPV(energyModel, 30.0);
        switchedOff.v_isActive = false;
        building.c_containedGridConnections.add(switchedOff);

        assertEquals(6.0, building.f_getInstalledPVPower_kW(), 1e-9);
    }

    @Test
    void aBuildingWithoutPVReportsZero() {
        EnergyModel energyModel = new EnergyModel();
        GIS_Building building = energyModel.add_pop_GIS_Buildings();
        building.c_containedGridConnections.add(connectionWithPV(energyModel, 0.0));

        assertEquals(0.0, building.f_getInstalledPVPower_kW(), 1e-9);
        assertEquals(0.0, energyModel.add_pop_GIS_Buildings().f_getInstalledPVPower_kW(), 1e-9);
    }
}
