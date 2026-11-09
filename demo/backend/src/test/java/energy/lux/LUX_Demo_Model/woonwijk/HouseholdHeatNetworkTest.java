package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.LUX_Demo_Model.AnchorCheck;
import energy.lux.dto.ValuesRequest;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAConversion;
import energy.lux.engine.energyassets.J_EAConversionGasBurner;
import energy.lux.engine.energyassets.J_EAConversionHeatDeliverySet;
import energy.lux.engine.energyassets.J_EAConversionHeatPump;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.loader.Loader;
import energy.lux.service.SimulationSession;
import energy.lux.service.ValuesResult;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The two heat network boxes on the household heating page. Each one puts every home on a heat network at once:
 * HT gives every home a heat delivery set, LT gives every home a small heat pump on the network. Unticking puts
 * the homes back on a gas boiler, and so does moving one of the household heating sliders while they are on a
 * network.
 *
 * <p>Every test loads its own model, because each one changes the heating of every home.
 */
public class HouseholdHeatNetworkTest {

    private static final String HT_NETWORK = "household_ht_district_heating";
    private static final String LT_NETWORK = "household_lt_district_heating";
    private static final String GAS_BOILER = "household_gas_burner_pct";
    private static final String HEAT_PUMP = "household_heat_pump_pct";
    private static final String HYBRID_HEAT_PUMP = "household_hybrid_heatpump_pct";

    private EnergyModel em;
    private SimulationSession session;
    /** The active homes with a heating system, as the model was loaded: the homes the boxes act on. */
    private List<GCHouse> heatedHomes;

    @BeforeEach
    void loadWoonwijk() {
        em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(UserBuilder.getUser())
                .db(new DataReaderWoonwijk())
                .build()
                .loadAndBuild();
        InputCatalog catalog = InputCatalogFactory.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .build()
                .createInputCatalog(em);
        session = new SimulationSession(em, catalog, "woonwijk", "Woonwijk");
        heatedHomes = new ArrayList<>();
        for (GCHouse house : em.Houses) {
            if (house.f_isActive() && house.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                heatedHomes.add(house);
            }
        }
        assertFalse(heatedHomes.isEmpty(), "precondition: the residential demo has homes with heating");
    }

    @Test
    void theHtBoxPutsEveryHomeOnTheNetworkAndTakesThemOffAgain() {
        Map<String, Double> before = apply(Map.of());
        assertEquals(0, before.get(HT_NETWORK), "the box starts unticked");
        assertEquals(0, before.get(LT_NETWORK));

        Map<String, Double> on = apply(Map.of(HT_NETWORK, 1.0));
        assertEquals(1, on.get(HT_NETWORK), "the box reads ticked once every home is on the network");
        assertEquals(0, on.get(LT_NETWORK));
        assertEquals(0, on.get(GAS_BOILER), "no home keeps its own heating");
        assertEquals(0, on.get(HEAT_PUMP));
        assertEquals(0, on.get(HYBRID_HEAT_PUMP));
        for (GCHouse house : heatedHomes) {
            assertEquals(OL_GridConnectionHeatingType.DISTRICTHEAT, house.f_getCurrentHeatingType());
            assertInstanceOf(J_EAConversionHeatDeliverySet.class, onlyHeatingAsset(house));
            assertOnHeatNetwork(house);
        }

        // Ticking a box that is already ticked rebuilds nothing.
        J_EAConversion deliverySet = onlyHeatingAsset(heatedHomes.get(0));
        apply(Map.of(HT_NETWORK, 1.0));
        assertSame(deliverySet, onlyHeatingAsset(heatedHomes.get(0)));

        Map<String, Double> off = apply(Map.of(HT_NETWORK, 0.0));
        assertEquals(0, off.get(HT_NETWORK));
        assertEquals(100, off.get(GAS_BOILER), "unticking puts every home on a gas boiler");
        for (GCHouse house : heatedHomes) {
            assertEquals(OL_GridConnectionHeatingType.GAS_BURNER, house.f_getCurrentHeatingType());
            assertInstanceOf(J_EAConversionGasBurner.class, onlyHeatingAsset(house));
            assertOffHeatNetwork(house);
        }
    }

    @Test
    void theLtBoxGivesEveryHomeAHeatPumpOnTheNetwork() {
        Map<String, Double> on = apply(Map.of(LT_NETWORK, 1.0));
        assertEquals(1, on.get(LT_NETWORK));
        assertEquals(0, on.get(HT_NETWORK));
        for (GCHouse house : heatedHomes) {
            assertEquals(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, house.f_getCurrentHeatingType());
            J_EAConversionHeatPump heatPump = assertInstanceOf(J_EAConversionHeatPump.class, onlyHeatingAsset(house));
            assertEquals(OL_AmbientTempType.HEAT_GRID, heatPump.getAmbientTempType(), "it takes its heat from the network");
            assertOnHeatNetwork(house);
        }

        // Ticking the other box moves the homes straight across, so only one box is ever ticked.
        Map<String, Double> ht = apply(Map.of(HT_NETWORK, 1.0));
        assertEquals(1, ht.get(HT_NETWORK));
        assertEquals(0, ht.get(LT_NETWORK));
        for (GCHouse house : heatedHomes) {
            assertEquals(OL_GridConnectionHeatingType.DISTRICTHEAT, house.f_getCurrentHeatingType());
        }
    }

    @Test
    void aHeatingSliderTakesTheHomesOffTheNetworkFirst() {
        apply(Map.of(HT_NETWORK, 1.0));
        Map<String, Double> gas = apply(Map.of(GAS_BOILER, 40.0));
        assertEquals(0, gas.get(HT_NETWORK));
        assertEquals(40, gas.get(GAS_BOILER), 1, "the slider lands where it was put, to the nearest whole home");
        assertEquals(100, gas.get(GAS_BOILER) + gas.get(HYBRID_HEAT_PUMP), 1e-9, "and the rest is shown on a slider");
        heatedHomes.forEach(HouseholdHeatNetworkTest::assertOffHeatNetwork);

        apply(Map.of(LT_NETWORK, 1.0));
        Map<String, Double> heatPump = apply(Map.of(HEAT_PUMP, 30.0));
        assertEquals(0, heatPump.get(LT_NETWORK));
        assertEquals(30, heatPump.get(HEAT_PUMP), 1);
        heatedHomes.forEach(HouseholdHeatNetworkTest::assertOffHeatNetwork);
    }

    /**
     * Changes made while an earlier one is still being applied are sent together, and the server applies them in
     * its own fixed order: the sliders before the boxes. So the untick of the box lands AFTER the slider has already
     * taken the homes off the network, and it must not put them all on a gas boiler again.
     */
    @Test
    void anUntickSentTogetherWithASliderDoesNotUndoTheSlider() {
        apply(Map.of(HT_NETWORK, 1.0));
        Map<String, Double> values = new LinkedHashMap<>();
        values.put(HT_NETWORK, 0.0);
        values.put(GAS_BOILER, 40.0);
        Map<String, Double> after = apply(values);
        assertEquals(0, after.get(HT_NETWORK));
        assertEquals(40, after.get(GAS_BOILER), 1);
    }

    /**
     * A full year with every home on the network: it runs, the energy balance still closes, and the heat the homes
     * take from the network shows up as import, because the network has no heat source of its own.
     */
    @Test
    void aYearRunsWithEveryHomeOnEitherNetwork() {
        apply(Map.of(HT_NETWORK, 1.0));
        runYear();
        AnchorCheck.assertBalanceCloses("WOONWIJK on the HT network", em);
        assertTrue(em.v_rapidRunData.getTotalImport_MWh(OL_EnergyCarriers.HEAT) > 0, "the homes import heat");

        apply(Map.of(LT_NETWORK, 1.0));
        runYear();
        AnchorCheck.assertBalanceCloses("WOONWIJK on the LT network", em);
        assertTrue(em.v_rapidRunData.getTotalImport_MWh(OL_EnergyCarriers.HEAT) > 0, "the homes import heat");
    }

    /** Applies the values the way the interface does, and answers every control's value afterwards. */
    private Map<String, Double> apply(Map<String, Double> values) {
        ValuesResult result = session.updateValues(new ValuesRequest(null, values, null), false, null);
        return ((ValuesResult.Applied) result).getResponse().getValues();
    }

    private void runYear() {
        assertInstanceOf(
                ValuesResult.Recomputed.class,
                session.updateValues(new ValuesRequest(null, Map.of(), null), true, null)
        );
        assertTrue(Double.isFinite(em.v_totalEnergyConsumed_MWh), "the year produced numbers");
    }

    private static J_EAConversion onlyHeatingAsset(GCHouse house) {
        assertEquals(1, house.c_heatingAssets.size(), "one heating system per home");
        return house.c_heatingAssets.get(0);
    }

    private static void assertOnHeatNetwork(GCHouse house) {
        assertNotNull(house.p_parentNodeHeat, "linked to a heat network");
        assertEquals(OL_EnergyCarriers.HEAT, house.p_parentNodeHeat.p_energyCarrier);
        assertEquals(house.p_parentNodeHeat.p_gridNodeID, house.p_parentNodeHeatID);
    }

    private static void assertOffHeatNetwork(GCHouse house) {
        assertNull(house.p_parentNodeHeat, "no longer linked to a heat network");
        assertNull(house.p_parentNodeHeatID);
    }
}
