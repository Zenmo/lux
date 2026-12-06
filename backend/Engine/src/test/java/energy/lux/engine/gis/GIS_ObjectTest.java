package energy.lux.engine.gis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridNodeProfileLoaderType;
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

    /**
     * A connection whose panels are known from the project data only: the model has placed none on it.
     */
    private static GridConnection connectionWithPVInTheData(
            EnergyModel energyModel,
            double initialPV_kW,
            OL_GridNodeProfileLoaderType profileOfItsGridNode
    ) {
        GridConnection gridConnection = connectionWithPV(energyModel, 0.0);
        gridConnection.v_scenarioMetaData.initialPV_kW = initialPV_kW;
        GridNode gridNode = energyModel.add_pop_gridNodes();
        gridNode.p_profileType = profileOfItsGridNode;
        gridConnection.p_parentNodeElectric = gridNode;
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

    @Test
    void panelsInsideAMeasuredLoadCount() {
        // The measured load of the grid node already holds their production, so the model places no PV.
        EnergyModel energyModel = new EnergyModel();
        GIS_Building building = energyModel.add_pop_GIS_Buildings();
        building.c_containedGridConnections.add(
                connectionWithPVInTheData(energyModel, 4.0, OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC)
        );
        building.c_containedGridConnections.add(
                connectionWithPVInTheData(energyModel, 2.5, OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_ON_VIRTUAL_GC)
        );

        assertEquals(6.5, building.f_getInstalledPVPower_kW(), 1e-9);
    }

    @Test
    void panelsFromTheDataDoNotCountWithoutAMeasuredLoad() {
        // Here the model places the panels itself. With none placed, they have been taken away.
        EnergyModel energyModel = new EnergyModel();
        GIS_Building building = energyModel.add_pop_GIS_Buildings();
        building.c_containedGridConnections.add(
                connectionWithPVInTheData(energyModel, 4.0, OL_GridNodeProfileLoaderType.NO_PROFILE)
        );
        building.c_containedGridConnections.add(
                connectionWithPVInTheData(energyModel, 4.0, OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_DISTRIBUTED_OVER_GCS)
        );
        GridConnection withoutGridNode = connectionWithPV(energyModel, 0.0);
        withoutGridNode.v_scenarioMetaData.initialPV_kW = 4.0;
        building.c_containedGridConnections.add(withoutGridNode);

        assertEquals(0.0, building.f_getInstalledPVPower_kW(), 1e-9);
    }

    @Test
    void placedPVGoesBeforeThePanelsInTheData() {
        EnergyModel energyModel = new EnergyModel();
        GIS_Building building = energyModel.add_pop_GIS_Buildings();
        GridConnection gridConnection =
                connectionWithPVInTheData(energyModel, 4.0, OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC);
        gridConnection.v_liveAssetsMetaData.totalInstalledPVPower_kW = 3.0;
        building.c_containedGridConnections.add(gridConnection);

        assertEquals(3.0, building.f_getInstalledPVPower_kW(), 1e-9);
    }
}
