package energy.lux.uiservices.maplayers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import org.junit.jupiter.api.Test;

/**
 * The map layers that colour by a figure of the year that was run: electricity use per building, and how
 * heavily the grid nodes were loaded.
 */
public class YearFigureLayersTest {

    private static final double ROUNDING = 1e-9;

    private static GridNode node(EnergyModel energyModel, double capacity_kW, double... steps_kW) {
        GridNode gridNode = energyModel.add_pop_gridNodes();
        gridNode.p_energyCarrier = OL_EnergyCarriers.ELECTRICITY;
        gridNode.p_capacity_kW = capacity_kW;
        gridNode.acc_annualElectricityBalance_kW = new ZeroAccumulator();
        for (double step_kW : steps_kW) {
            gridNode.acc_annualElectricityBalance_kW.addStep(step_kW);
        }
        return gridNode;
    }

    private static GridConnection connection(EnergyModel energyModel, GridNode parent, double consumed_MWh) {
        GridConnection gridConnection = energyModel.add_pop_gridConnections();
        gridConnection.v_isActive = true;
        gridConnection.p_parentNodeElectric = parent;
        gridConnection.v_rapidRunData = new J_RapidRunData(new J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2), false) {
            @Override
            public double getTotalElectricityConsumed_MWh() {
                return consumed_MWh;
            }
        };
        return gridConnection;
    }

    private static GIS_Building building(EnergyModel energyModel, GridConnection... connections) {
        GIS_Building building = energyModel.add_pop_GIS_Buildings();
        for (GridConnection gridConnection : connections) {
            building.c_containedGridConnections.add(gridConnection);
        }
        return building;
    }

    @Test
    void aGridNodesLoadIsItsHighestPowerAsAShareOfItsCapacity() {
        GridNode gridNode = node(new EnergyModel(), 1000.0, 800.0, -300.0, 450.0);

        assertEquals(0.8, CongestionLayer.offtakeLoadOf(gridNode), ROUNDING);
        assertEquals(0.3, CongestionLayer.feedinLoadOf(gridNode), ROUNDING);
    }

    @Test
    void aGridNodeWithoutCapacityHasNoLoad() {
        GridNode gridNode = node(new EnergyModel(), 0.0, 800.0);

        assertNull(CongestionLayer.offtakeLoadOf(gridNode));
        assertNull(CongestionLayer.feedinLoadOf(gridNode));
    }

    private static GridConnection loadedConnection(EnergyModel energyModel, double capacity_kW, double peakDelivery_kW, double peakFeedin_kW) {
        GridConnection gridConnection = energyModel.add_pop_gridConnections();
        gridConnection.v_isActive = true;
        gridConnection.v_rapidRunData = new J_RapidRunData(new J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2), false) {
            @Override
            public double getPeakDelivery_kW() {
                return peakDelivery_kW;
            }

            @Override
            public double getPeakFeedin_kW() {
                return peakFeedin_kW;
            }
        };
        gridConnection.v_rapidRunData.connectionMetaData = new J_ConnectionMetaData();
        gridConnection.v_rapidRunData.connectionMetaData.setCapacities_kW(capacity_kW, capacity_kW, capacity_kW);
        return gridConnection;
    }

    @Test
    void aBuildingTakesItsBusiestConnectionAgainstThatConnectionsOwnCapacity() {
        EnergyModel energyModel = new EnergyModel();
        GIS_Building building = building(
                energyModel,
                loadedConnection(energyModel, 1000.0, 200.0, 900.0),
                loadedConnection(energyModel, 500.0, 600.0, 100.0)
        );

        assertEquals(1.2, CongestionLayer.offtakeLoadOf(building), ROUNDING);
        assertEquals(0.9, CongestionLayer.feedinLoadOf(building), ROUNDING);
    }

    @Test
    void aBuildingAddsUpTheUseOfItsConnectionsThatAreSwitchedOn() {
        EnergyModel energyModel = new EnergyModel();
        GridNode gridNode = node(energyModel, 1000.0);
        GridConnection switchedOff = connection(energyModel, gridNode, 50.0);
        switchedOff.v_isActive = false;
        GIS_Building building = building(
                energyModel,
                connection(energyModel, gridNode, 3.5),
                connection(energyModel, gridNode, 1.25),
                switchedOff
        );

        assertEquals(4.75, ElectricityConsumptionLayer.consumedOf(building), ROUNDING);
    }

    @Test
    void aConnectionWithoutYearResultsAddsNothing() {
        EnergyModel energyModel = new EnergyModel();
        GridConnection withoutResults = connection(energyModel, null, 0.0);
        withoutResults.v_rapidRunData = null;
        GIS_Building building = building(energyModel, connection(energyModel, null, 2.0), withoutResults);

        assertEquals(2.0, ElectricityConsumptionLayer.consumedOf(building), ROUNDING);
    }
}
