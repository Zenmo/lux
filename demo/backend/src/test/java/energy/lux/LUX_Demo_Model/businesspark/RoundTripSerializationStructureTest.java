package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.ConnectionMetaData;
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
        assertEquals(em.gridConnections.size(), back.gridConnections.size(), "gridConnections");
        assertEquals(em.gridNodes.size(), back.gridNodes.size(), "gridNodes");
        assertEquals(em.actors.size(), back.actors.size(), "actors");
        assertEquals(em.energyAssets.size(), back.energyAssets.size(), "energyAssets");
        assertEquals(em.regionName, back.regionName, "regionName");

        GridConnection gc = back.gridConnections.get(0);
        assertEquals(em.gridConnections.get(0).getClass(), gc.getClass(), "subtype preserved");
        assertSame(back, gc.energyModel, "back-reference must resolve to the same model instance");
        assertSame(gc, gc.owner.ownedGridConnections.stream().filter(o -> o == gc).findFirst().orElse(null), "owner cycle must resolve to the same instance");
        assertNotNull(back.averageGCData, "averageGCData");
        assertEquals(em.averageGCData.gas_kWhpm3(), back.averageGCData.gas_kWhpm3(), "averageGCData value");
    }

    @Test
    void theDeserialisedModelIsUsableAfterTheRebuildHook() {
        String json = SerializerUtil.serialize(em);
        EnergyModel back = new SerializedScenario("t", "t", "t", "t", json).applyScenario(em);
        assertNotNull(back);
        assertSame(em.defaultHeatingStrategies, back.defaultHeatingStrategies, "heating strategies carried over");
        assertTrue(back.isDeserialised, "rebuild hook must have run");
        assertNotNull(back.gridConnections.get(0).liveData, "liveData rebuilt");
        assertSame(em.truckTripsCsv, back.truckTripsCsv, "truck trips CSV carried over");
        assertSame(em.householdTripsCsv, back.householdTripsCsv, "household trips CSV carried over");
        assertSame(em.cookingPatternCsv, back.cookingPatternCsv, "cooking pattern CSV carried over");
    }

    @Test
    void gridOperatorTariffsSurviveTheRoundTrip() {
        EnergyModel back = new SerializedScenario("t", "t", "t", "t", SerializerUtil.serialize(em)).applyScenario(em);
        I_GridOperatorTariffs before = em.averageGCData.economicAverageGC().getGridOperatorTariffs();
        I_GridOperatorTariffs after = back.averageGCData.economicAverageGC().getGridOperatorTariffs();
        assertNotNull(before, "the demo project sets a grid operator, so the tariffs must be loaded");
        assertNotNull(after, "grid operator tariffs must survive deserialisation");
        assertEquals(before.getClass(), after.getClass(), "tariff implementation class preserved");

        ConnectionMetaData md = em.gridConnections.get(0).liveConnectionMetaData;
        assertEquals(before.getPhysicalCapacityCost_eurpyr(md), after.getPhysicalCapacityCost_eurpyr(md), "physicalCapacityCost");
        assertEquals(before.getContractCapacityFixedCost_eurpyr(md), after.getContractCapacityFixedCost_eurpyr(md), "contractCapacityFixedCost");
        assertEquals(before.getContractCapacityPrice_eurpkWpyr(md), after.getContractCapacityPrice_eurpkWpyr(md), "contractCapacityPrice");
        assertEquals(before.getTransportFixedCost_eurpyr(md), after.getTransportFixedCost_eurpyr(md), "transportFixedCost");
        assertEquals(before.getTransportPrice_eurpkWh(md), after.getTransportPrice_eurpkWh(md), "transportPrice");
        assertEquals(before.getMonthlyPeakPrice_eurpkWpmonth(md), after.getMonthlyPeakPrice_eurpkWpmonth(md), "monthlyPeakPrice");
    }
}
