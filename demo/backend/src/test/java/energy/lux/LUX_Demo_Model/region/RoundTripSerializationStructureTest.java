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
        assertEquals(em.c_gridConnections.size(), back.c_gridConnections.size(), "gridConnections");
        assertEquals(em.pop_gridNodes.size(), back.pop_gridNodes.size(), "gridNodes");
        assertEquals(em.c_actors.size(), back.c_actors.size(), "actors");
        assertEquals(em.c_energyAssets.size(), back.c_energyAssets.size(), "energyAssets");
        assertEquals(em.Neighborhoods.size(), back.Neighborhoods.size(), "Neighborhoods");
        assertTrue(em.Neighborhoods.size() > 0, "the region must have neighbourhoods, otherwise this test proves nothing");

        GCNeighborhood neighborhood = back.Neighborhoods.get(0);
        assertSame(back, neighborhood.energyModel, "back-reference must resolve to the same model instance");
        assertEquals(em.Neighborhoods.get(0).p_uid, neighborhood.p_uid, "p_uid restored");
        assertEquals(em.Neighborhoods.get(0).p_parentNodeHeatID, neighborhood.p_parentNodeHeatID, "heat grid parent restored");
    }

    @Test
    void theDeserialisedModelIsUsableAfterTheRebuildHook() {
        EnergyModel back = new SerializedScenario("t", "t", "t", "t", SerializerUtil.serialize(em)).applyScenario(em);
        assertNotNull(back);
        assertSame(em.c_defaultHeatingStrategies, back.c_defaultHeatingStrategies, "heating strategies carried over");
        assertTrue(back.b_isDeserialised, "rebuild hook must have run");
        assertNotNull(back.Neighborhoods.get(0).v_liveData, "liveData rebuilt on a neighbourhood");
        assertNotNull(back.pop_gridNodes.get(0).data_totalLoad_kW, "grid node chart datasets rebuilt");
        assertEquals(em.c_forecasts.size(), back.c_forecasts.size(), "forecasts must not accumulate across deserialisation");
    }
}
