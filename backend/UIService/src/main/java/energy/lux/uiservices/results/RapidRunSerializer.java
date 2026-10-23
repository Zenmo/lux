package energy.lux.uiservices.results;

import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.optionlists.*;

import java.util.*;

/**
 * What is left of the old results output: the cost math and the carrier and asset order of the cost charts.
 * The cost blocks below no longer have a caller; they go when the cost charts get their own classes.
 */
public final class RapidRunSerializer {

    // ---- L5.3: de kosten-chart ChartCAPEXAndOPEX — kostenberekening SERVER-side (relocatie-principe), leesbaar uit de al gevulde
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

    /** JSON has no NaN/Infinity — emit non-finite doubles as null. */
    private static void putD(Map<String, Object> m, String key, double v) {
        m.put(key, Double.isFinite(v) ? v : null);
    }
}
