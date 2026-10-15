package energy.lux.uiservices.results;

import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.optionlists.*;

import java.util.*;

/**
 * What is left of the old results output: the cost math, the carrier and asset order, the rounding of year
 * series and the balance a transformer keeps, which the results still use. The cost blocks below no longer
 * have a caller; they go when the cost charts get their own classes.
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

    // ---- L5.3: de kosten-charts (ChartCAPEXAndOPEX / ChartConnectionCosts /
    // ChartTotalCosts) — kostenberekening SERVER-side (relocatie-principe), leesbaar uit de al gevulde
    // L4-tariefmotor + econ-catalogus (em.avgc_data.economicAVGC()). ------------------------------------------------

    /** c_defaultOrderEC (UI_Results) — de vaste dragervolgorde van de EC-comboboxen. */
    public static final OL_EnergyCarriers[] EC_ORDER = {OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE,
            OL_EnergyCarriers.PETROLEUM_FUEL, OL_EnergyCarriers.HEAT,
            OL_EnergyCarriers.HYDROGEN, OL_EnergyCarriers.IRON_POWDER};

    /**
     * c_defaultOrderAssets == c_includeAssetSelection (ChartCAPEXAndOPEX/Variables.xml: identieke 15-lijsten,
     * alle checkboxen standaard aangevinkt) — dus de doorsnede uit f_setChartCAPEXAndOPEXValues r.146-147 is
     * gewoon deze lijst ∩ activeAssets.
     */
    public static final OL_EnergyAssetType[] ASSET_ORDER = {
            OL_EnergyAssetType.STORAGE_ELECTRIC, OL_EnergyAssetType.PHOTOVOLTAIC, OL_EnergyAssetType.HEAT_PUMP_AIR,
            OL_EnergyAssetType.PHOTOTHERMAL, OL_EnergyAssetType.WINDMILL, OL_EnergyAssetType.ELECTROLYSER,
            OL_EnergyAssetType.HYDROGEN_STORAGE, OL_EnergyAssetType.FUEL_CELL, OL_EnergyAssetType.DIESEL_GENERATOR,
            OL_EnergyAssetType.METHANE_GENERATOR, OL_EnergyAssetType.GAS_BURNER, OL_EnergyAssetType.ELECTRIC_VEHICLE,
            OL_EnergyAssetType.ELECTRIC_VAN, OL_EnergyAssetType.ELECTRIC_TRUCK, OL_EnergyAssetType.HYDROGEN_TRUCK};

    /**
     * Model-scope kostenblok: CAPEX/OPEX (in het origineel op ENERGYMODEL-scope ondersteund;
     * alleen GRIDNODE is daar geblokkeerd, f_setChartCAPEXAndOPEX r.5-9).
     * {@code tariffsAvailable} meldt of de netbeheerder-tariefmotor bestaat: BUSINESSPARK/ENEXIS wel; WOONWIJK/
     * LIANDER landt in het faithful catch-pad van de loader ("No gridOperatorTariffs sheet found ( LIANDER ) ...
     * -> Connection costs chart won't be supported.", Loader:897 = AVGC_data/Functions.java r.175) en
     * heeft dus GEEN aansluit-/totalekosten — de frontend spiegelt die niet-ondersteund-staat.
     */
    private Map<String, Object> modelCostsOf(EnergyModel em, J_RapidRunData r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tariffsAvailable", em.avgc_data.economicAVGC().getGridOperatorTariffs() != null);
        m.put("capexOpex", capexOpexOf(em, r));
        return m;
    }

    /**
     * ChartCAPEXAndOPEX (f_setChartCAPEXAndOPEXValues r.127-202) — per actief asset-type (∩
     * c_includeAssetSelection = de volledige ASSET_ORDER-lijst) de catalogus-levensduur en de jaarlijkse
     * CAPEX/OPEX: CAPEX/jr = (capaciteit x eur/kW + aantal x basisbedrag) / levensduur; OPEX/jr = capaciteit x
     * eur/kW/jr + aantal x basisbedrag/jr (r.166-170, alleen bij aantal > 0). VAT_CAPEXAndOPEX_fr wordt door de
     * chart nergens toegepast — hier dus ook niet. "Totaal" (levensduur vast 20 jaar, r.192-197) en de
     * lifetime-totalen (x levensduur, f_setYearlyKPIs r.209-212) zijn presentatie -> frontend.
     */
    private Map<String, Object> capexOpexOf(EnergyModel em, J_RapidRunData r) {
        List<Object> assets = new ArrayList<>();
        for (OL_EnergyAssetType assetType : ASSET_ORDER) {
            if (!r.assetsMetaData.getActiveAssets().contains(assetType)) continue;
            double numberOfAssets = r.assetsMetaData.getNumberOfActiveAssets(assetType);
            double assetCapacity_kW = r.assetsMetaData.getActiveAssetCapacity_kW(assetType);
            double assetExpectedLifeTime_yr = em.avgc_data.economicAVGC().getAvgAssetLifeTime_yr(assetType);
            double CAPEX_eurpyr = 0;
            double OPEX_eurpyr = 0;
            if (numberOfAssets > 0) { // r.166-170
                CAPEX_eurpyr = (assetCapacity_kW * em.avgc_data.economicAVGC().getAvgAssetSizeDependentCAPEX_eurpkW(assetType)
                        + numberOfAssets * em.avgc_data.economicAVGC().getAvgAssetBaseCAPEX_eur(assetType)) / assetExpectedLifeTime_yr;
                OPEX_eurpyr = assetCapacity_kW * em.avgc_data.economicAVGC().getAvgAssetSizeDependentOPEX_eurpkWpyr(assetType)
                        + numberOfAssets * em.avgc_data.economicAVGC().getAvgAssetBaseOPEX_eurpyr(assetType);
            }
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("asset", assetType.toString());
            putD(a, "count", numberOfAssets);
            putD(a, "capacity_kW", assetCapacity_kW);
            putD(a, "lifetime_yr", assetExpectedLifeTime_yr);
            putD(a, "capex_eurpyr", CAPEX_eurpyr);
            putD(a, "opex_eurpyr", OPEX_eurpyr);
            assets.add(a);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("assets", assets);
        return m;
    }

    /**
     * f_calculateMonthlyElectricityDelivery_kWh (ChartConnectionCosts r.129-147) VERBATIM: maandbuckets op
     * i*timeStep_h ZONDER modelstart-offset of jaar-wrap (bewust anders dan de energie/CO2-bucketing — het
     * origineel gebruikt hier een simpelere klok); som van max(0, balans) x timeStep.
     */
    public static double[] f_calculateMonthlyElectricityDelivery_kWh(EnergyModel em, double[] netLoad_kW) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();
        double timeStep_h = em.p_timeParameters.getTimeStep_h();

        double[] monthlyElectricityDelivery_kWh = new double[12];
        int currentMonth = 0;
        for (int i = 0; i < netLoad_kW.length; i++) {
            if (currentMonth != 11 && startHourPerMonth[currentMonth + 1] < i * timeStep_h) {
                currentMonth += 1;
            }
            monthlyElectricityDelivery_kWh[currentMonth] += Math.max(0, netLoad_kW[i]) * timeStep_h;
        }
        return monthlyElectricityDelivery_kWh;
    }

    /** f_calculateMonthlyPeakElectricityDelivery_kW (r.71-89) VERBATIM: maandmaximum van de leverings-balans. */
    public static double[] f_calculateMonthlyPeakElectricityDelivery_kW(EnergyModel em, double[] netLoad_kW) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();
        double timeStep_h = em.p_timeParameters.getTimeStep_h();

        double[] monthlyPeakElectricityDelivery_kW = new double[12];
        int currentMonth = 0;
        for (int i = 0; i < netLoad_kW.length; i++) {
            if (currentMonth != 11 && startHourPerMonth[currentMonth + 1] < i * timeStep_h) {
                currentMonth += 1;
            }
            monthlyPeakElectricityDelivery_kW[currentMonth] = Math.max(monthlyPeakElectricityDelivery_kW[currentMonth], netLoad_kW[i]);
        }
        return monthlyPeakElectricityDelivery_kW;
    }

    /** JSON has no NaN/Infinity — emit non-finite doubles as null. */
    private static void putD(Map<String, Object> m, String key, double v) {
        m.put(key, Double.isFinite(v) ? v : null);
    }
}
