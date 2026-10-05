package energy.lux.engine;
import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import org.junit.jupiter.api.Test;
/**
 * The live-clock reset behind {@code PUT /live/restart} (plan 04, slice 1): after live ticks,
 * {@link EnergyModel#f_resetLiveSimulation()} must land the model back at Jan 1st 00:00 with
 * every scope's live datasets cleared, ready for a fresh live week.
 *
 * <p>A bare {@link EnergyModel} with the loader-set fields wired by hand (the
 * {@link MicroModelTest} pattern): no grid connections, so the ticks run the full timestep
 * path against empty populations and log zero-valued live samples. The model's own live
 * dataset map is created by hand too — on a loaded model that is
 * {@code f_initializeLiveDataSets}'s job, which is loader-wired and package-private here.
 */
public class LiveSimulationResetTest {
    private static final double TIME_STEP_h = 0.25;

    /**
     * The minimum a bare model needs before f_runTimestep can run it: a clock, a price
     * profile, and the model-scope live dataset map (on a loaded model those are the
     * loader's job, and f_initializeLiveDataSets is package-private here).
     */
    static EnergyModel liveTickingModel() {
        EnergyModel em = new EnergyModel();
        em.p_timeParameters = new J_TimeParameters(TIME_STEP_h, 2026, 0.0, 8760.0, 27, 3);
        em.p_timeVariables = new J_TimeVariables();
        em.pp_dayAheadElectricityPricing_eurpMWh =
                new J_ProfilePointer("epex", new double[(int) (8760 / TIME_STEP_h)], TIME_STEP_h, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        em.v_liveData.dsm_liveDemand_kW.createEmptyDataSets(
                em.v_liveData.activeConsumptionEnergyCarriers, 672);
        em.v_liveData.dsm_liveSupply_kW.createEmptyDataSets(
                em.v_liveData.activeProductionEnergyCarriers, 672);
        em.v_liveData.dsm_liveAssetFlows_kW.createEmptyDataSets(
                em.v_liveAssetsMetaData.activeAssetFlows, 672);
        return em;
    }

    @Test
    void resetLandsTheModelBackAtTheRunStart() {
        EnergyModel em = liveTickingModel();

        for (int i = 0; i < 3; i++) {
            em.f_runTimestep();
        }
        assertEquals(3, em.v_timeStepsElapsed, "three live ticks elapsed");
        // The time variables reflect the LAST executed step, so three ticks in, t_h is the
        // timestamp of the third sample — the one /live/state reports as the current time.
        assertEquals(2 * TIME_STEP_h, em.p_timeVariables.getT_h(), 1e-9);
        assertEquals(3, em.v_liveData.data_totalDemand_kW.size(), "the live tick logged a live sample");

        em.f_resetLiveSimulation();

        assertEquals(0, em.v_timeStepsElapsed, "the live clock is back at the run start");
        assertEquals(0.0, em.p_timeVariables.getT_h(), 1e-9, "Jan 1st 00:00 again");
        assertEquals(0, em.v_liveData.data_totalDemand_kW.size(), "the live window is cleared");
        assertEquals(0, em.v_liveData.dsm_liveDemand_kW.get(OL_EnergyCarriers.ELECTRICITY).size());
    }

    @Test
    void theFirstTickAfterAResetLogsTheRunStartAgain() {
        EnergyModel em = liveTickingModel();

        em.f_runTimestep();
        em.f_resetLiveSimulation();
        em.f_runTimestep();

        // The reset sample is gone with the window, so the first tick of the new round logs
        // Jan 1st 00:00 — not 00:15, and no duplicate of a leftover sample either.
        assertEquals(1, em.v_liveData.data_totalDemand_kW.size());
        assertEquals(0.0, em.v_liveData.data_totalDemand_kW.getX(0), 1e-9);
        assertEquals(0.0, em.p_timeVariables.getT_h(), 1e-9);
    }
}
