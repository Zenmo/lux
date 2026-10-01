package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.dto.ValuesRequest;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.loader.Loader;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * What one {@code POST /values} does: the order a batch lands in, and what a scenario in the same request
 * does to the connections the values are aimed at.
 *
 * <p><b>A BATCH of slider values is applied in the CATALOGUE's order, never the request's.</b>
 *
 * <p>That order is load-bearing wherever one input's effect counts over what another has just changed.
 * The pair this test uses is the clearest case: {@code HouseholdBatteriesSlider.setHouseholdBatteries}
 * aims at {@code housesWithPV * pct / 100}, so rooftop PV has to land FIRST or the batteries are spread
 * over the smaller set of houses that happened to have PV before the request.
 *
 * <p>It used to be free. {@code InputCatalog.applyValues(map)} walked its own list of definitions and
 * picked values out of the request, so the request could not impose an order. {@code applyValue} moves
 * one input at a time, which means the ordering is now something the CALLER holds — and the caller is
 * {@code SimulationSession.updateValues}, which walks {@code MainInterfaceInputs.getInputObjects()}. This
 * test is what says so out loud.
 *
 * <p>One model load for the class; it mutates the model, which is why it is its own class — the anchors
 * run in a separate JVM (`forkEvery = 1`).
 */
public class UpdateValuesTest {

    private static EnergyModel em;
    private static InputCatalog catalog;

    @BeforeAll
    static void loadWoonwijk() {
        em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(UserBuilder.getUser())
                .db(new DataReaderWoonwijk())
                .build()
                .loadAndBuild();
        catalog = InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(em);
    }

    @Test
    void rooftopPvLandsBeforeTheBatteriesThatCountIt() {
        SimulationSession session = new SimulationSession(em, catalog, "woonwijk", "Woonwijk");
        int housesWithPvBefore = housesWith(OL_AssetFlowCategories.pvProductionElectric_kW);
        assertTrue(housesWithPvBefore < activeHouses(),
                "precondition: not every house starts with PV, or the order could not show");

        // ONE request, both sliders at 100 %. The map is deliberately built batteries-first, so a caller
        // that applied values in the request's own order would get the wrong answer.
        Map<String, Double> values = new LinkedHashMap<>();
        values.put(ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT, 100.0);
        values.put(ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT, 100.0);
        session.updateValues(new ValuesRequest(null, values, null), false, null);

        assertEquals(activeHouses(), housesWith(OL_AssetFlowCategories.pvProductionElectric_kW),
                "every active house has PV after the batch");
        assertEquals(activeHouses(), housesWithBattery(),
                "and every one of them got a battery - which only happens if the PV landed first");
    }

    /**
     * A scenario in the same request replaces the model, and the values ride on top of what it set.
     *
     * <p>The scope is connection IDS, and for the whole model those were read off the instance the
     * scenario has just thrown away — so `updateValues` reads them again once the new one is in place.
     * Without that, a scenario that adds or removes a connection would leave the batch aimed at a set the
     * model no longer has.
     */
    @Test
    void valuesRideOnTopOfAScenarioInTheSameRequest() {
        SimulationSession session = new SimulationSession(em, catalog, "woonwijk", "Woonwijk");
        List<ScenarioMetaData> scenarios = catalog.getScenariosMetaDataKotlin();
        assertFalse(scenarios.isEmpty(), "the residential demo serves scenarios");
        String scenarioUUID = scenarios.get(0).getScenarioUUID().toString();

        session.updateValues(
                new ValuesRequest(scenarioUUID, Map.of(ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT, 100.0), null),
                true,
                null);

        EnergyModel after = session.em;
        assertNotSame(em, after, "a scenario press deserializes a new model");
        int active = 0;
        int withPv = 0;
        for (GCHouse house : after.Houses) {
            if (!house.f_isActive()) {
                continue;
            }
            active++;
            if (house.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW)) {
                withPv++;
            }
        }
        assertTrue(active > 0, "the new model carries houses");
        assertEquals(active, withPv, "and the value landed on the connections the NEW model holds");
    }

    private static int activeHouses() {
        int count = 0;
        for (GCHouse house : em.Houses) {
            if (house.f_isActive()) {
                count++;
            }
        }
        return count;
    }

    private static int housesWith(OL_AssetFlowCategories flow) {
        int count = 0;
        for (GCHouse house : em.Houses) {
            if (house.f_isActive() && house.v_liveAssetsMetaData.activeAssetFlows.contains(flow)) {
                count++;
            }
        }
        return count;
    }

    private static int housesWithBattery() {
        int count = 0;
        for (GCHouse house : em.Houses) {
            if (house.f_isActive() && house.p_batteryAsset != null) {
                count++;
            }
        }
        return count;
    }
}
