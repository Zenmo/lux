package energy.lux.LUX_Demo_Model.region;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.loader.Loader;
import energy.lux.uiservices.scenarios.SerializedScenario;
import energy.lux.uiservices.serialization.SerializerUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class RoundTripSerializationStructureTest {

    private static EnergyModel em;

    @BeforeAll
    static void loadRegion() {
        em = Loader.builder().project(ProjectSettingsBuilder.getProjectSettings()).user(UserBuilder.getUser()).db(new DataReaderRegion()).build().loadAndBuild();
    }

    @Test
    void serializesAndDeserializesTheWholeModel() {
        String json = SerializerUtil.serialize(em);
        assertNotNull(json);
        assertTrue(json.length() > 1000, "serialized model looks empty: " + json.length() + " chars");

        EnergyModel back = SerializerUtil.deserialize(json, EnergyModel.class);
        assertNotNull(back);
        assertEquals(em.gridConnections.size(), back.gridConnections.size(), "gridConnections");
        assertEquals(em.gridNodes.size(), back.gridNodes.size(), "gridNodes");
        assertEquals(em.actors.size(), back.actors.size(), "actors");
        assertEquals(em.energyAssets.size(), back.energyAssets.size(), "energyAssets");
        assertEquals(em.neighborhoods.size(), back.neighborhoods.size(), "Neighborhoods");
        assertTrue(em.neighborhoods.size() > 0, "the region must have neighbourhoods, otherwise this test proves nothing");

        GCNeighborhood neighborhood = back.neighborhoods.get(0);
        assertSame(back, neighborhood.energyModel, "back-reference must resolve to the same model instance");
        assertEquals(em.neighborhoods.get(0).uid, neighborhood.uid, "uid restored");
        assertEquals(em.neighborhoods.get(0).parentNodeHeatID, neighborhood.parentNodeHeatID, "heat grid parent restored");
    }

    @Test
    void theDeserialisedModelIsUsableAfterTheRebuildHook() {
        EnergyModel back = new SerializedScenario("t", "t", "t", "t", SerializerUtil.serialize(em)).applyScenario(em);
        assertNotNull(back);
        assertSame(em.defaultHeatingStrategies, back.defaultHeatingStrategies, "heating strategies carried over");
        assertTrue(back.isDeserialised, "rebuild hook must have run");
        assertNotNull(back.neighborhoods.get(0).liveData, "liveData rebuilt on a neighbourhood");
        assertNotNull(back.gridNodes.get(0).totalLoad_kW, "grid node chart datasets rebuilt");
        assertEquals(em.forecasts.size(), back.forecasts.size(), "forecasts must not accumulate across deserialisation");
    }
}
