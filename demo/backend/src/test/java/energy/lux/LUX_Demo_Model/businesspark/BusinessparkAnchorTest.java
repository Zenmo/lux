package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.LUX_Demo_Model.AnchorCheck;
import energy.lux.parity.ParityHarness;

import energy.lux.engine.EnergyModel;
import energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder;
import energy.lux.LUX_Demo_Model.AnchorCheck;
import org.junit.jupiter.api.Test;

/**
 * THE MERGE GATE, BUSINESSPARK half (marathon plan 0.2 / "Merge and gate policy"): every backend merge must
 * keep {@code consumed = 47786.55129723124} and {@code produced = 37983.879497671085} MWh bit-identical and
 * the energy balance closed.
 *
 * <p><b>Where the anchors come from.</b> Only from {@link ParityHarness#buildAndRun} with scenario
 * {@code "Huidige situatie"} — the same code path as
 * {@code java -Xmx6g … energy.lux.parity.ParityHarness <db> - businesspark <out> "Huidige situatie"}.
 * The Gradle {@code run*} tasks are NOT anchor sources: {@code runResidentialElectricity} applies no scenario
 * presets and legitimately prints 17052.48 / 2462.59 — a different measurement, not a regression.
 *
 * <p>Needs the survey fixture (13 surveys → 225 grid connections / 1491 energy assets). Without it the model
 * loads 223 connections and every anchor shifts; {@link SurveyProvider#assertFixture()} says so instead of letting
 * that look like a physics regression.
 *
 * <p>One model per JVM — see {@link AnchorCheck} for the process-wide-RNG measurement behind that rule, and
 * {@link RngResetOrderIndependenceTest} for the per-load reset that made it a precaution rather than a must.
 * This test does NOT build the parity JSON document (the ~500 MB step that forces the CLI's 6 GB heap);
 * it reads the totals straight off the model.
 */
public class BusinessparkAnchorTest {

    @Test
    void anchorsAreBitIdenticalAndBalanceCloses() {
        SurveyProvider.assertFixture();
        long t0 = System.currentTimeMillis();
        EnergyModel em = ParityHarness.buildAndRun(ProjectSettingsBuilder.getProjectSettings(), false, AnchorCheck.SCENARIO, null);
        AnchorCheck.report("BUSINESSPARK", em, t0);

        AnchorCheck.assertAnchors("BUSINESSPARK", em, 47786.55129723124, 37983.879497671085);
        AnchorCheck.assertBalanceCloses("BUSINESSPARK", em);
    }
}
