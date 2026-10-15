package energy.lux.uiservices.results;

import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;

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

    // ---- L5.3: de 4 kosten-charts (ChartEnergyCosts / ChartCAPEXAndOPEX / ChartConnectionCosts /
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
     * Model-scope kostenblok: energiekosten + CAPEX/OPEX (in het origineel op ENERGYMODEL-scope ondersteund;
     * alleen GRIDNODE is daar geblokkeerd, f_setChartEnergyCosts r.6-10 / f_setChartCAPEXAndOPEX r.5-9).
     * {@code tariffsAvailable} meldt of de netbeheerder-tariefmotor bestaat: BUSINESSPARK/ENEXIS wel; WOONWIJK/
     * LIANDER landt in het faithful catch-pad van de loader ("No gridOperatorTariffs sheet found ( LIANDER ) ...
     * -> Connection costs chart won't be supported.", Loader:897 = AVGC_data/Functions.java r.175) en
     * heeft dus GEEN aansluit-/totalekosten — de frontend spiegelt die niet-ondersteund-staat.
     */
    private Map<String, Object> modelCostsOf(EnergyModel em, J_RapidRunData r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tariffsAvailable", em.avgc_data.economicAVGC().getGridOperatorTariffs() != null);
        m.put("energy", energyCostsOf(em, r));
        m.put("capexOpex", capexOpexOf(em, r));
        return m;
    }

    /**
     * ChartEnergyCosts (f_setChartEnergyCostsValues r.272-385) — per actieve drager (r.287, met de
     * warmtenet-guard r.313) de maandelijkse importkosten en exportopbrengst. De per-drager-decompositie is
     * verliesvrij: het origineel sommeert de per-EC-maandreeksen voor een selectie (r.325-328), dus "Totaal" of
     * één drager is frontend-zijde exact dezelfde optelling. Jaartotalen per drager = LUXMath.sumArray
     * (r.333-335). De previous-run-vergelijking (r.338-374) bestaat headless niet (scenario-baseline in de UI).
     */
    private Map<String, Object> energyCostsOf(EnergyModel em, J_RapidRunData r) {
        List<Object> carriers = new ArrayList<>();
        for (OL_EnergyCarriers ec : EC_ORDER) {
            if (!r.activeEnergyCarriers.contains(ec)) continue; // r.287 (combobox-set r.428: activeEnergyCarriers)
            // r.313-315: HEAT telt alleen mee bij echte warmtenet-levering (districtHeatDelivery_kW).
            if (ec == OL_EnergyCarriers.HEAT
                    && !r.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue;
            ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(ec); // r.316-317
            if (acc == null) continue;
            double[] bal = acc.getTimeSeries_kW();
            double res_h = acc.getSignalResolution_h();
            double[] imp = f_calculateMonthlyEnergyImportCosts_eur(em, bal, res_h, ec);
            double[] exp = f_calculateMonthlyEnergyExportRevenue_eur(em, bal, res_h, ec);
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("carrier", ec.toString());
            c.put("monthlyImport_eur", imp);
            c.put("monthlyExport_eur", exp);
            putD(c, "totalImport_eur", LUXMath.sumArray(imp));
            putD(c, "totalExport_eur", LUXMath.sumArray(exp));
            carriers.add(c);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("carriers", carriers);
        return m;
    }

    /**
     * f_calculateMonthlyEnergyImportCosts_eur (ChartEnergyCosts/Functions.java r.160-208) VERBATIM:
     * de energiebelasting wordt ÉÉN keer per drager bepaald uit de POSITIEVE jaarimport (r.167,
     * sumArrayPos * signalResolution -> de staffel/bracket van L4.2), de dragerprijs is de catalogusprijs
     * behalve ELECTRICITY die per tijdstap de day-ahead-prijs leest (r.199-201, eur/MWh / 1000), en op import
     * komt (1 + BTW) x (prijs + belasting) (r.203). De maand-bucketing incl. jaar-wrap (r.174-191) is identiek
     * aan die van de CO2-grafiek. Dode regels van het origineel (r.163 timeStep_h, r.166 values_dayAhead...) zijn
     * weggelaten — geen gedragsverschil. reductionInEnergyTaxes_eurpyr wordt door de chart nergens toegepast.
     */
    public static double[] f_calculateMonthlyEnergyImportCosts_eur(EnergyModel em, double[] ECBalance_kW,
                                                                    double signalResolution_h, OL_EnergyCarriers EC) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();

        double energyCarrierCost_eur_p_kWh = em.avgc_data.economicAVGC().getAvgCostOfEnergyCarrier_eurpkWh(EC);
        double energyTaxes_eur_p_kwh = em.avgc_data.economicAVGC().getEnergyTaxesECImport_eurpkWh(
                EC, LUXMath.sumArrayPos(ECBalance_kW) * signalResolution_h);
        double VAT_fr = em.avgc_data.economicAVGC().getVAT_energy_fr();

        double[] monthlyECImportCosts_euro = new double[12];

        int hoursInYear = 8760;
        double modelStartTime_h = em.p_timeParameters.getRunStartTime_h();
        int currentMonth = 11;
        for (int i = 0; i < 11; i++) {
            if (startHourPerMonth[i + 1] >= modelStartTime_h) {
                currentMonth = i;
                break;
            }
        }

        for (int i = 0; i < ECBalance_kW.length; i++) {
            if (currentMonth == 11) {
                if ((i * signalResolution_h + modelStartTime_h) > hoursInYear) {
                    currentMonth = 0;
                }
            } else if (startHourPerMonth[currentMonth + 1] < (i * signalResolution_h + modelStartTime_h) % hoursInYear) {
                currentMonth += 1;
            }

            double currentECImport_kW = Math.max(0, ECBalance_kW[i]);
            if (currentECImport_kW == 0) {
                continue;
            }

            if (EC == OL_EnergyCarriers.ELECTRICITY) {
                energyCarrierCost_eur_p_kWh = em.pp_dayAheadElectricityPricing_eurpMWh
                        .getValue((i * signalResolution_h + modelStartTime_h) % hoursInYear) / 1000.0;
            }

            monthlyECImportCosts_euro[currentMonth] +=
                    (1 + VAT_fr) * ((energyCarrierCost_eur_p_kWh + energyTaxes_eur_p_kwh) * currentECImport_kW * signalResolution_h);
        }

        return monthlyECImportCosts_euro;
    }

    /**
     * f_calculateMonthlyEnergyExportRevenue_eur (r.210-254) VERBATIM: export (max(0, -balans)) x dragerprijs
     * (ELECTRICITY: day-ahead per tijdstap) — ZONDER belasting en ZONDER BTW (r.249), exact het origineel.
     */
    public static double[] f_calculateMonthlyEnergyExportRevenue_eur(EnergyModel em, double[] ECBalance_kW,
                                                                      double signalResolution_h, OL_EnergyCarriers EC) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();

        double energyCarrierCost_eur_p_kWh = em.avgc_data.economicAVGC().getAvgCostOfEnergyCarrier_eurpkWh(EC);

        double[] monthlyECExportRevenue_euro = new double[12];

        int hoursInYear = 8760;
        double modelStartTime_h = em.p_timeParameters.getRunStartTime_h();
        int currentMonth = 11;
        for (int i = 0; i < 11; i++) {
            if (startHourPerMonth[i + 1] >= modelStartTime_h) {
                currentMonth = i;
                break;
            }
        }
        for (int i = 0; i < ECBalance_kW.length; i++) {
            if (currentMonth == 11) {
                if ((i * signalResolution_h + modelStartTime_h) > hoursInYear) {
                    currentMonth = 0;
                }
            } else if (startHourPerMonth[currentMonth + 1] < (i * signalResolution_h + modelStartTime_h) % hoursInYear) {
                currentMonth += 1;
            }

            double currentECExport_kW = Math.max(0, -ECBalance_kW[i]);
            if (currentECExport_kW == 0) {
                continue;
            }

            if (EC == OL_EnergyCarriers.ELECTRICITY) {
                energyCarrierCost_eur_p_kWh = em.pp_dayAheadElectricityPricing_eurpMWh
                        .getValue((i * signalResolution_h + modelStartTime_h) % hoursInYear) / 1000.0;
            }

            monthlyECExportRevenue_euro[currentMonth] += energyCarrierCost_eur_p_kWh * currentECExport_kW * signalResolution_h;
        }

        return monthlyECExportRevenue_euro;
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
