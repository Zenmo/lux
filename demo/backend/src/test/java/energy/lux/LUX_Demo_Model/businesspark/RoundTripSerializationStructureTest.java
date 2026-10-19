package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.uiservices.scenarios.SerializedScenario;
import energy.lux.uiservices.serialization.SerializerUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class RoundTripSerializationStructureTest {

    private static EnergyModel em;

    @BeforeAll
    static void loadBusinesspark() {
        SurveyProvider.assertFixture();
        em = Loader.builder().project(ProjectSettingsBuilder.getProjectSettings()).user(User.builder().build()).db(new DataReaderBusinesspark()).zormCompanyBuilder(new ZormCompanyBuilderBusinesspark()).build().loadAndBuild();
    }

    @Test
    void serializesAndDeserializesTheWholeModel() {
        String json = SerializerUtil.serialize(em);
        assertNotNull(json);
        assertTrue(json.length() > 1000, "serialized model looks empty: " + json.length() + " chars");
        System.out.println("serialized EnergyModel: " + json.length() + " chars");

        EnergyModel back = SerializerUtil.deserialize(json, EnergyModel.class);
        assertNotNull(back);
        assertEquals(em.c_gridConnections.size(), back.c_gridConnections.size(), "gridConnections");
        assertEquals(em.pop_gridNodes.size(), back.pop_gridNodes.size(), "gridNodes");
        assertEquals(em.c_actors.size(), back.c_actors.size(), "actors");
        assertEquals(em.c_energyAssets.size(), back.c_energyAssets.size(), "energyAssets");
        assertEquals(em.p_regionName, back.p_regionName, "regionName");

        GridConnection gc = back.c_gridConnections.get(0);
        assertEquals(em.c_gridConnections.get(0).getClass(), gc.getClass(), "subtype preserved");
        assertSame(back, gc.energyModel, "back-reference must resolve to the same model instance");
        assertSame(gc, gc.p_owner.c_ownedGridConnections.stream().filter(o -> o == gc).findFirst().orElse(null), "owner cycle must resolve to the same instance");
        assertNotNull(back.avgc_data, "avgc_data");
        assertEquals(em.avgc_data.gas_kWhpm3(), back.avgc_data.gas_kWhpm3(), "avgc_data value");
    }

    @Test
    void theDeserialisedModelIsUsableAfterTheRebuildHook() {
        String json = SerializerUtil.serialize(em);
        EnergyModel back = new SerializedScenario("t", "t", "t", "t", json).applyScenario(em);
        assertNotNull(back);
        assertSame(em.c_defaultHeatingStrategies, back.c_defaultHeatingStrategies, "heating strategies carried over");
        assertTrue(back.b_isDeserialised, "rebuild hook must have run");
        assertNotNull(back.c_gridConnections.get(0).v_liveData, "liveData rebuilt");
        assertSame(em.p_truckTripsCsv, back.p_truckTripsCsv, "truck trips CSV carried over");
        assertSame(em.p_householdTripsCsv, back.p_householdTripsCsv, "household trips CSV carried over");
        assertSame(em.p_cookingPatternCsv, back.p_cookingPatternCsv, "cooking pattern CSV carried over");
    }

    @Test
    void gridOperatorTariffsSurviveTheRoundTrip() {
        EnergyModel back = new SerializedScenario("t", "t", "t", "t", SerializerUtil.serialize(em)).applyScenario(em);
        I_GridOperatorTariffs before = em.avgc_data.economicAVGC().getGridOperatorTariffs();
        I_GridOperatorTariffs after = back.avgc_data.economicAVGC().getGridOperatorTariffs();
        assertNotNull(before, "the demo project sets a grid operator, so the tariffs must be loaded");
        assertNotNull(after, "grid operator tariffs must survive deserialisation");
        assertEquals(before.getClass(), after.getClass(), "tariff implementation class preserved");

        J_ConnectionMetaData md = em.c_gridConnections.get(0).v_liveConnectionMetaData;
        assertEquals(before.getPhysicalCapacityCost_eurpyr(md), after.getPhysicalCapacityCost_eurpyr(md), "physicalCapacityCost");
        assertEquals(before.getContractCapacityCost_eurpyr(md), after.getContractCapacityCost_eurpyr(md), "contractCapacityCost");
        assertEquals(before.getTransportCost_eur(md, 10000), after.getTransportCost_eur(md, 10000), "transportCost");
        assertEquals(before.getMonthlyPeakCost_eur(md, 50), after.getMonthlyPeakCost_eur(md, 50), "monthlyPeakCost");
    }

    @Test
    void applyScenarioResetsSimulationStatesAfterLiveTimesteps() {
        EnergyModel advanced = new SerializedScenario("t", "t", "t", "t", SerializerUtil.serialize(em)).applyScenario(em);
        J_RapidRunData modelRapidRunData = new J_RapidRunData(advanced.p_timeParameters, true);
        J_RapidRunData connectionRapidRunData = new J_RapidRunData(advanced.p_timeParameters, true);
        advanced.v_rapidRunData = modelRapidRunData;
        advanced.c_gridConnections.get(0).v_rapidRunData = connectionRapidRunData;

        for (int i = 0; i < 10; i++) {
            advanced.f_runTimestep();
        }
        assertEquals(10, advanced.v_timeStepsElapsed);
        assertTrue(advanced.pop_gridNodes.stream().anyMatch(n -> n.v_currentLoad_kW != 0));
        assertTrue(advanced.c_energyAssets.stream().anyMatch(a -> a.getEnergyUsed_kWh() != 0));

        String json = SerializerUtil.serialize(advanced);
        EnergyModel restored = new SerializedScenario("t", "t", "t", "t", json).applyScenario(advanced);

        assertEquals(0, restored.v_timeStepsElapsed);
        assertTrue(restored.pop_gridNodes.stream().allMatch(n -> n.v_currentLoad_kW == 0), "grid node loads reset");
        assertTrue(restored.c_energyAssets.stream().allMatch(a -> a.getEnergyUsed_kWh() == 0), "asset energyUsed reset");
        assertSame(modelRapidRunData, restored.v_rapidRunData, "model rapidRunData carried over");
        assertSame(connectionRapidRunData, restored.c_gridConnections.get(0).v_rapidRunData, "connection rapidRunData carried over");
    }
}
