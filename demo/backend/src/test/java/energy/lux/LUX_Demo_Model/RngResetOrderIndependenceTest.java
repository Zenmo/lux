package energy.lux.LUX_Demo_Model;

import energy.lux.parity.ParityHarness;
import energy.lux.LUX_Demo_Model.businesspark.SurveyProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anylogic.engine.Agent;
import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.ProjectSettings;
import org.junit.jupiter.api.Test;

/**
 * THE PROOF FOR THE PER-LOAD RNG RESET (2026-07-25). Every other test class in this gate builds exactly ONE
 * model, because {@code forkEvery = 1} hands each class a fresh JVM. This one deliberately does the opposite:
 * it builds THREE models in a SINGLE JVM, in the exact three positions phase-0 measured, and asserts all three
 * land on their anchors.
 *
 * <p><b>What it would print without the fix</b> (measured 2026-07-25, BUSINESSPARK {@code consumed_MWh}):
 * <table><caption>pre-fix drift</caption>
 *   <tr><th>position in the JVM</th><th>consumed_MWh</th><th>Δ vs anchor</th></tr>
 *   <tr><td>first model in a fresh JVM</td><td>47786.55129723124</td><td>0 — the anchor</td></tr>
 *   <tr><td>after one earlier BUSINESSPARK build</td><td>47665.876366483215</td><td>−120.675 MWh</td></tr>
 *   <tr><td>after one earlier WOONWIJK build</td><td>47954.4487810076</td><td>+167.897 MWh</td></tr>
 * </table>
 * A 0.35 % spread from execution order alone. Build 3 below is exactly the third row, so before
 * {@code Agent.resetRandomStream()} existed this test could not have been written green.
 *
 * <p><b>Red-proof, run 2026-07-25 and reverted.</b> With {@code Agent.RESET_RNG_PER_MODEL_LOAD = false} (and
 * the guard assertion below temporarily bypassed so the run reached build 2), build 1 still hit the BUSINESSPARK
 * anchor and build 2 — WOONWIJK, second in the JVM — came out at {@code consumed = 16909.606163049913} against
 * the anchor {@code 16923.768896245} (−14.163 MWh, −0.084 %) with <b>4430</b> energy assets instead of 4429.
 * That is the phase-0 number reproduced on demand: the switch, and only the switch, decides it.
 *
 * <p><b>Cost.</b> Three full loads + three full simulated years in one JVM, the most expensive class in the
 * gate. It holds no model reference across builds (each build lives inside a helper that returns four doubles),
 * so the heap only ever carries one model at a time.
 */
public class RngResetOrderIndependenceTest {

    private static final double BP_CONSUMED = 47946.131126725115, BP_PRODUCED = 37702.50027810964;
    private static final double WW_CONSUMED = 16906.79073450125,   WW_PRODUCED = 4855.911491453971;

    @Test
    void threeModelsInOneJvmAllHitTheirAnchors() {
        assertTrue(Agent.RESET_RNG_PER_MODEL_LOAD,
                "Agent.RESET_RNG_PER_MODEL_LOAD is false — the per-load RNG reset is rolled back, so model"
                        + " results depend on build order again. That is a deliberate switch, not a bug; this"
                        + " test is the thing it turns off. Flip it back to true, or remove this class with it.");

        double[] bpFirst = buildAndCheck("BUSINESSPARK #1 (first in this JVM)", energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder.getProjectSettings(), false, BP_CONSUMED, BP_PRODUCED);

        buildAndCheck("WOONWIJK #2 (second in this JVM)", energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder.getProjectSettings(), true, WW_CONSUMED, WW_PRODUCED);

        double[] bpAfterWoonwijk = buildAndCheck("BUSINESSPARK #3 (after a WOONWIJK build — the +167.897 MWh case)", energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder.getProjectSettings(), false, BP_CONSUMED, BP_PRODUCED);

        // The anchors above already pin both BP builds to the same number; assert the identity directly too, so
        // a future anchor change cannot quietly turn this into a test of two equal-but-wrong values.
        for (int i = 0; i < bpFirst.length; i++) {
            assertEquals(bpFirst[i], bpAfterWoonwijk[i],
                    "BUSINESSPARK total #" + i + " differs between the 1st and the 3rd model in this JVM"
                            + " — the engine RNG stream is order-dependent again");
        }
    }

    /**
     * Build + run one model, assert its anchors and its balance, and return its four headline totals. The model
     * itself stays local so it is collectable before the next build starts.
     */
    private static double[] buildAndCheck(String label, ProjectSettings config, boolean residential,
                                          double expectedConsumed, double expectedProduced) {
        SurveyProvider.assertFixture();
        long t0 = System.currentTimeMillis();
        EnergyModel em = ParityHarness.buildAndRun(config, residential, AnchorCheck.SCENARIO, null);
        AnchorCheck.report(label, em, t0);

        String project = label.split(" ")[0] + " [" + label + "]";
        AnchorCheck.assertAnchors(project, em, expectedConsumed, expectedProduced);
        AnchorCheck.assertBalanceCloses(project, em);

        return new double[]{em.v_totalEnergyConsumed_MWh, em.v_totalEnergyProduced_MWh,
                em.v_totalEnergyImport_MWh, em.v_totalEnergyExport_MWh};
    }
}
