package energy.lux.uiservices.scenarios.regionscenarioutil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** The ETM gives a sector's electricity including cooling; lux scales the base load without cooling and cooling separately. */
class ETMScenarioCoolingTest {

    @Test
    void baseLoadWithoutCoolingFollowsTheEtmTotalMinusCooling() {
        // Households, Drechtsteden 2050 (ETM): total in PJ, cooling in MJ, stored in MJ.
        double total = ETMScenarioData.toMJ("PJ");
        double cooling = ETMScenarioData.toMJ("MJ");
        ETMScenarioData etm = ETMScenarioData.builder().gqueryResults(Map.of(
                "households_total", new double[] {0.9591 * total, 1.0854 * total},
                "households_cooling", new double[] {21.457e6 * cooling, 118.459e6 * cooling})).build();

        assertEquals(5.52, etm.getGqueryRatio("households_cooling"), 0.01);
        assertEquals((1.0854e9 - 118.459e6) / (0.9591e9 - 21.457e6), etm.getGqueryRatioWithout("households_total", "households_cooling"), 1e-9);
    }

    @Test
    void missingGqueryGivesNaN() {
        ETMScenarioData etm = ETMScenarioData.builder().gqueryResults(Map.of("households_total", new double[] {1, 2})).build();
        assertTrue(Double.isNaN(etm.getGqueryRatioWithout("households_total", "households_cooling")));
    }
}
