package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.dataclasses.J_TimeParameters;
import org.junit.jupiter.api.Test;

class GridNodeLiveLoadTest {

    @Test
    void theLiveLoadKeepsTheLastWeek() {
        EnergyModel energyModel = new EnergyModel();
        energyModel.p_timeParameters = new J_TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49);
        GridNode gridNode = new GridNode();
        gridNode.energyModel = energyModel;
        gridNode.f_initializeGridnode();

        for (int step = 0; step < 1000; step++) {
            gridNode.data_liveLoad_kW.add(step * 0.25, step);
        }

        // A week of quarter hours; the oldest points make room for the newest.
        assertEquals(672, gridNode.data_liveLoad_kW.size());
        assertEquals(999 * 0.25, gridNode.data_liveLoad_kW.getX(671));
    }
}
