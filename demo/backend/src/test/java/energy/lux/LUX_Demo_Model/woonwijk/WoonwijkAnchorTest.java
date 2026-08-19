package energy.lux.LUX_Demo_Model.woonwijk;

import energy.lux.LUX_Demo_Model.AnchorCheck;
import energy.lux.parity.ParityHarness;

import energy.lux.engine.EnergyModel;
import energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder;
import energy.lux.LUX_Demo_Model.AnchorCheck;
import org.junit.jupiter.api.Test;

/**
 * THE MERGE GATE, WOONWIJK half (marathon plan 0.2 / "Merge and gate policy"): every backend merge must keep
 * {@code consumed = 16997.77119564456} and {@code produced = 4855.911491453971} MWh bit-identical and the
 * energy balance closed.
 *
 * <p><b>Where the anchors come from.</b> Only from {@link ParityHarness#buildAndRun} with scenario
 * {@code "Huidige situatie"} — the same code path as
 * {@code java -Xmx6g … energy.lux.parity.ParityHarness <db> - woonwijk <out> "Huidige situatie"}, which for
 * the residential project applies the {@code f_setSliderPresets_Demo_Woonwijk} presets (dakzon 20 % →
 * elektrisch koken 30 % → warmtepomp 20 %) before the run. Skipping those presets is what makes the
 * {@code runResidentialElectricity} task print 17052.48 / 2462.59 — a different measurement, not a regression.
 *
 * <p>One model per JVM — see {@link AnchorCheck} for the process-wide-RNG measurement behind that rule, and
 * {@link RngResetOrderIndependenceTest} for the per-load reset that made it a precaution rather than a must.
 * This test does NOT build the parity JSON document (the ~500 MB step that forces the CLI's 6 GB heap);
 * it reads the totals straight off the model.
 */
public class WoonwijkAnchorTest {

    @Test
    void anchorsAreBitIdenticalAndBalanceCloses() {
        long t0 = System.currentTimeMillis();
        EnergyModel em = ParityHarness.buildAndRun(ProjectSettingsBuilder.getProjectSettings(), true, AnchorCheck.SCENARIO, null);
        AnchorCheck.report("WOONWIJK", em, t0);

        AnchorCheck.assertAnchors("WOONWIJK", em, 16997.77119564456, 4855.911491453971);
        AnchorCheck.assertBalanceCloses("WOONWIJK", em);
    }
}
