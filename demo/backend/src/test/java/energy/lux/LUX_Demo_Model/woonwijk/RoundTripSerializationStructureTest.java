package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.loader.Loader;
import energy.lux.uiservices.scenarios.SerializedScenario;
import energy.lux.uiservices.serialization.SerializerUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class RoundTripSerializationStructureTest {

    private static EnergyModel em;

    @BeforeAll
    static void loadWoonwijk() {
        em = Loader.builder().project(ProjectSettingsBuilder.getProjectSettings()).user(UserBuilder.getUser()).db(new DataReaderWoonwijk()).build().loadAndBuild();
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

        assertEquals(em.Houses.size(), back.Houses.size(), "Houses");
        assertEquals(em.Neighborhoods.size(), back.Neighborhoods.size(), "Neighborhoods");
        assertEquals(em.PublicChargers.size(), back.PublicChargers.size(), "PublicChargers");
        assertEquals(em.c_EVs.size(), back.c_EVs.size(), "EVs");
        assertTrue(em.Houses.size() > 0, "woonwijk must have houses, otherwise this test proves nothing");

        GCHouse house = back.Houses.get(0);
        assertEquals(em.Houses.get(0).getClass(), house.getClass(), "house subtype preserved");
        assertSame(back, house.energyModel, "back-reference must resolve to the same model instance");
        assertSame(house, back.c_gridConnections.stream().filter(g -> g == house).findFirst().orElse(null), "the same house instance must be shared with c_gridConnections");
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
        assertNotNull(back.Houses.get(0).v_liveData, "liveData rebuilt on a house");
        assertNotNull(back.pop_gridNodes.get(0).data_totalLoad_kW, "grid node chart datasets rebuilt");
        assertEquals(em.c_forecasts.size(), back.c_forecasts.size(), "forecasts must not accumulate across deserialisation");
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
        assertEquals(before.getContractCapacityFixedCost_eurpyr(md), after.getContractCapacityFixedCost_eurpyr(md), "contractCapacityFixedCost");
        assertEquals(before.getContractCapacityPrice_eurpkWpyr(md), after.getContractCapacityPrice_eurpkWpyr(md), "contractCapacityPrice");
        assertEquals(before.getTransportFixedCost_eurpyr(md), after.getTransportFixedCost_eurpyr(md), "transportFixedCost");
        assertEquals(before.getTransportPrice_eurpkWh(md), after.getTransportPrice_eurpkWh(md), "transportPrice");
        assertEquals(before.getMonthlyPeakPrice_eurpkWpmonth(md), after.getMonthlyPeakPrice_eurpkWpmonth(md), "monthlyPeakPrice");
    }
}
