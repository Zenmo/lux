package energy.lux.uiservices.results;

import energy.lux.engine.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.optionlists.*;

/**
 * What is left of the old results output: the carrier order, the rounding of year series and the balance a
 * transformer keeps, which the results still use.
 */
public final class RapidRunSerializer {

    /**
     * The node's own rapid-run balance accumulator for its carrier: HEAT nodes meter into
     * acc_annualHeatBalance_kW, everything else (ELECTRICITY) into acc_annualElectricityBalance_kW
     * (GridNode.f_nodeMetering:297-302). Null before the first rapid run (lazy fields, set in f_resetStates).
     */
    public static ZeroAccumulator nodeBalanceAcc(GridNode gn) {
        if (gn.p_energyCarrier == OL_EnergyCarriers.HEAT) return gn.acc_annualHeatBalance_kW;
        return gn.acc_annualElectricityBalance_kW;
    }

    /**
     * A COPY of a kW series, rounded to 0.001 kW — used for the asset-flow year series only.
     *
     * <p><b>Copy, never in place.</b> {@link ZeroAccumulator#getTimeSeries_kW()} returns the accumulator's OWN
     * array when it has one (ZeroAccumulator:254). Rounding that array would round the ENGINE's live state,
     * and every later read off the same accumulator — the year integral, the KPIs, the week slices — would
     * quietly inherit it. This allocates.
     *
     * <p><b>Why round.</b> Measured on BUSINESSPARK: the five active categories are 175 200 samples, and at
     * full double precision that is 3.11 MB of a 3.30 MB payload — one the results column re-reads after
     * every slider move. Three decimals brings the block to 1.48 MB. 0.001 kW is one watt; in that same
     * measurement the smallest non-zero sample is 0.00067 kW and the 1st percentile is 3.4 kW, so nothing a
     * chart can draw survives at a finer scale than this. {@code integral_MWh} is read off the accumulator
     * and not off this array, so the year totals stay exact regardless.
     *
     * <p>Non-finite samples pass through untouched rather than becoming 0.0, which is what
     * {@code Math.round(NaN)} would give.
     */
    public static double[] roundedSeries(double[] s) {
        if (s == null) return null;
        double[] out = new double[s.length];
        for (int i = 0; i < s.length; i++) {
            out[i] = Double.isFinite(s[i]) ? Math.round(s[i] * 1000.0) / 1000.0 : s[i];
        }
        return out;
    }

    /** c_defaultOrderEC (UI_Results) — de vaste dragervolgorde van de EC-comboboxen. */
    public static final OL_EnergyCarriers[] EC_ORDER = {OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE,
            OL_EnergyCarriers.PETROLEUM_FUEL, OL_EnergyCarriers.HEAT,
            OL_EnergyCarriers.HYDROGEN, OL_EnergyCarriers.IRON_POWDER};
}
