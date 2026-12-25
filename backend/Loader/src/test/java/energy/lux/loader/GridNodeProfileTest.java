package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridNodeProfileLoaderType;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.datarecords.GridNodeData;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A grid node that comes with a measured profile.
 *
 * <p>The profile is carried by a grid connection of its own under the node. What is under test is that this
 * connection is part of the model: a connection the model does not know is never simulated, so the measured
 * load would be missing from every result.
 */
public class GridNodeProfileTest {
    private static final int QUARTER_HOURS_IN_A_YEAR = 365 * 24 * 4;
    private static final String NODE_ID = "T1";

    private static EnergyModel modelWithOneNode() {
        EnergyModel em = new EnergyModel();
        em.timeParameters = new TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        em.timeVariables = new TimeVariables();
        GridNode node = em.addGridNode();
        node.energyModel = em;
        node.onCreate();
        node.gridNodeID = NODE_ID;
        node.capacity_kW = 630;
        node.latitude = 53.2;
        node.longitude = 6.5;
        return em;
    }

    /**
     * A net load in kWh per quarter hour: delivery around the clock, feed-in for one quarter hour a day.
     */
    private static GridNodeData nodeDataWithNetLoad() {
        double[] netLoad_kWh = new double[QUARTER_HOURS_IN_A_YEAR];
        for (int i = 0; i < netLoad_kWh.length; i++) {
            netLoad_kWh[i] = i % 96 == 50 ? -2.0 : 5.0;
        }
        return GridNodeData
            .builder()
            .gridnode_id(NODE_ID)
            .profile_data_kWh(netLoad_kWh)
            .gridNodeProfileLoaderType(OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC)
            .gridnode_profile_timestep_hr(0.25)
            .build();
    }

    @Test
    void theConnectionThatCarriesTheProfileIsPartOfTheModel() {
        EnergyModel em = modelWithOneNode();
        GridNode node = em.gridNodes.get(0);

        new GridNodeBuilder().f_addGridNodeProfile(
                node,
                nodeDataWithNetLoad(),
                new EnergyAssetCreator(),
                new DataReader(),
                em
        );

        List<GridConnection> underTheNode =
                em.gridConnections
            .stream()
            .filter(gc -> NODE_ID.equals(gc.parentNodeElectricID))
            .toList();
        assertEquals(1, underTheNode.size());
        GridConnection profileConnection = underTheNode.get(0);
        assertSame(em, profileConnection.energyModel);
        // Delivery becomes a fixed consumption profile, feed-in becomes PV production.
        assertEquals(2, profileConnection.energyAssets.size());
        assertEquals(1, profileConnection.productionAssets.size());
        assertTrue(em.energyAssets.containsAll(profileConnection.energyAssets));
        assertEquals(OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC, node.profileType);
    }
}
