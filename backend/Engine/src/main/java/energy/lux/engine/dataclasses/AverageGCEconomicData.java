package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * AverageGCEconomicData
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class AverageGCEconomicData {
    private static final double GAS_KWHPM3 = 9.77;
    private static final double[] ELECTRICITY_BRACKET_LIMITS_kWh = {2_900, 10_000, 50_000, 10_000_000};
    private static final double[] METHANE_BRACKET_LIMITS_kWh = {
            1_000 * GAS_KWHPM3, 170_000 * GAS_KWHPM3, 1_000_000 * GAS_KWHPM3, 10_000_000 * GAS_KWHPM3
    };
    // Energy costs
    private Map<OL_EnergyCarriers, Double> map_avgCostOfEnergyCarrier_eurpkWh;
    private Map<OL_EnergyCarriers, Double> map_energyTaxesECImport_eurpkWh;
    private Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>> map_bracketDependentEnergyTaxesECImport_eurpkWh;
    /**
     * Numbers are excluding VAT! Full subtraction of energy taxes are including VAT!
     *
     * <p>Definition: In the Netherlands each year every GridConnection that is considered a
     * 'Verblijfsobject' (All houses, most companies) get a fixed reduction in energy costs.
     */
    private double reductionInEnergyTaxes_eurpyr;
    private double VAT_energy_fr;
    // CAPEX & Maintenance
    private Map<OL_EnergyAssetType, Double> map_avgAssetBaseCAPEX_eur;
    private Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentCAPEX_eurpkW;
    private Map<OL_EnergyAssetType, Double> map_avgAssetStorageDependentCAPEX_eurpkWh;
    private Map<OL_EnergyAssetType, Double> map_avgAssetBaseMaintenance_eurpyr;
    private Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentMaintenance_eurpkWpyr;
    private Map<OL_EnergyAssetType, Double> map_avgAssetStorageDependentMaintenance_eurpkWhpyr;
    private Map<OL_EnergyAssetType, Double> map_avgAssetLifeTime_yr;
    private double VAT_CAPEXAndMaintenance_fr;
    // Connection costs
    private I_GridOperatorTariffs gridOperatorTariffs;
    private double VAT_connectionCosts_fr;

    /**
     * Default constructor
     */
    public AverageGCEconomicData() {
    }

    public void setEnergyTaxesEnergyCarrierImportMap_eurpkWh(Map<OL_EnergyCarriers, Double> map_energyTaxesECImport_eurpkWh) {
        this.map_energyTaxesECImport_eurpkWh = map_energyTaxesECImport_eurpkWh;
    }

    public void setBracketDependentEnergyTaxesEnergyCarrierImportMap_eurpkWh(
            Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>> map_bracketDependentEnergyTaxesECImport_eurpkWh
    ) {
        this.map_bracketDependentEnergyTaxesECImport_eurpkWh = map_bracketDependentEnergyTaxesECImport_eurpkWh;
    }

    public void setReductionInEnergyTaxes_eurpyr(double p_reductionInEnergyTaxes_eurpyr) {
        this.reductionInEnergyTaxes_eurpyr = p_reductionInEnergyTaxes_eurpyr;
    }

    public void setValueAddedTaxEnergy_fr(double VAT_energy_fr) {
        this.VAT_energy_fr = VAT_energy_fr;
    }

    public void setAverageAssetSizeDependentCAPEXMap_eurpkW(
            Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentCAPEX_eurpkW
    ) {
        this.map_avgAssetSizeDependentCAPEX_eurpkW = map_avgAssetSizeDependentCAPEX_eurpkW;
    }

    public void setAverageAssetStorageDependentCAPEXMap_eurpkWh(Map<OL_EnergyAssetType, Double> map_avgAssetStorageDependentCAPEX_eurpkWh) {
        this.map_avgAssetStorageDependentCAPEX_eurpkWh = map_avgAssetStorageDependentCAPEX_eurpkWh;
    }

    public void setAverageAssetBaseMaintenanceMap_eurpyr(Map<OL_EnergyAssetType, Double> map_avgAssetBaseMaintenance_eurpyr) {
        this.map_avgAssetBaseMaintenance_eurpyr = map_avgAssetBaseMaintenance_eurpyr;
    }

    public void setAverageAssetSizeDependentMaintenanceMap_eurpkWpyr(
            Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentMaintenance_eurpkWpyr
    ) {
        this.map_avgAssetSizeDependentMaintenance_eurpkWpyr = map_avgAssetSizeDependentMaintenance_eurpkWpyr;
    }

    public void setAverageAssetStorageDependentMaintenanceMap_eurpkWhpyr(Map<OL_EnergyAssetType, Double> map_avgAssetStorageDependentMaintenance_eurpkWhpyr) {
        this.map_avgAssetStorageDependentMaintenance_eurpkWhpyr = map_avgAssetStorageDependentMaintenance_eurpkWhpyr;
    }

    public void setAverageAssetLifeTimeMap_yr(Map<OL_EnergyAssetType, Double> map_avgAssetLifeTime_yr) {
        this.map_avgAssetLifeTime_yr = map_avgAssetLifeTime_yr;
    }

    public void setValueAddedTaxCAPEXAndMaintenance_fr(double VAT_CAPEXAndMaintenance_fr) {
        this.VAT_CAPEXAndMaintenance_fr = VAT_CAPEXAndMaintenance_fr;
    }

    public void setValueAddedTaxConnectionCosts_fr(double VAT_connectionCosts_fr) {
        this.VAT_connectionCosts_fr = VAT_connectionCosts_fr;
    }

    public double getEnergyTaxesEnergyCarrierImport_eurpkWh(OL_EnergyCarriers EC, double yearlyECImport_kWh) {
        // Excluding VAT!
        Map<OL_EnergyTaxesBracket, Double> bracketTaxes_eurpkWh = map_bracketDependentEnergyTaxesECImport_eurpkWh.get(EC);
        if (bracketTaxes_eurpkWh == null) {
            return map_energyTaxesECImport_eurpkWh.get(EC);
        }
        OL_EnergyTaxesBracket[] brackets = OL_EnergyTaxesBracket.values();
        if (yearlyECImport_kWh <= 0) {
            return bracketTaxes_eurpkWh.get(brackets[0]);
        }
        double[] bracketLimits_kWh = getEnergyTaxesBracketLimits_kWh(EC);
        double energyTaxes_eur = 0;
        double bracketStart_kWh = 0;
        for (int i = 0; i < brackets.length && bracketStart_kWh < yearlyECImport_kWh; i++) {
            double bracketEnd_kWh = i < bracketLimits_kWh.length ? bracketLimits_kWh[i] : Double.POSITIVE_INFINITY;
            energyTaxes_eur += bracketTaxes_eurpkWh.get(brackets[i]) * (Math.min(yearlyECImport_kWh, bracketEnd_kWh) - bracketStart_kWh);
            bracketStart_kWh = bracketEnd_kWh;
        }
        return energyTaxes_eur / yearlyECImport_kWh;
    }

    private double[] getEnergyTaxesBracketLimits_kWh(OL_EnergyCarriers EC) {
        if (EC == OL_EnergyCarriers.ELECTRICITY) {
            return ELECTRICITY_BRACKET_LIMITS_kWh;
        } else if (EC == OL_EnergyCarriers.METHANE) {
            return METHANE_BRACKET_LIMITS_kWh;
        }
        throw new RuntimeException("EC found that has bracketDependendEnergyTaxes data, but no bracket limits for it.");
    }

    public double getReductionInEnergyTaxes_eurpyr() {
        return reductionInEnergyTaxes_eurpyr;
    }

    public double getValueAddedTaxEnergy_fr() {
        return VAT_energy_fr;
    }

    public double getAverageAssetSizeDependentCAPEX_eurpkW(OL_EnergyAssetType assetType) {
        return map_avgAssetSizeDependentCAPEX_eurpkW.get(assetType);
    }

    public double getAverageAssetStorageDependentCAPEX_eurpkWh(OL_EnergyAssetType assetType) {
        return map_avgAssetStorageDependentCAPEX_eurpkWh.get(assetType);
    }

    public double getAverageAssetBaseMaintenance_eurpyr(OL_EnergyAssetType assetType) {
        return map_avgAssetBaseMaintenance_eurpyr.get(assetType);
    }

    public double getAverageAssetSizeDependentMaintenance_eurpkWpyr(OL_EnergyAssetType assetType) {
        return map_avgAssetSizeDependentMaintenance_eurpkWpyr.get(assetType);
    }

    public double getAverageAssetStorageDependentMaintenance_eurpkWhpyr(OL_EnergyAssetType assetType) {
        return map_avgAssetStorageDependentMaintenance_eurpkWhpyr.get(assetType);
    }

    public double getAverageAssetLifeTime_yr(OL_EnergyAssetType assetType) {
        return map_avgAssetLifeTime_yr.get(assetType);
    }

    public double getValueAddedTaxCAPEXAndMaintenance_fr() {
        return VAT_CAPEXAndMaintenance_fr;
    }

    public double getValueAddedTaxConnectionCosts_fr() {
        return VAT_connectionCosts_fr;
    }

    //// Setters
    // Energy costs
    public void setAverageCostOfEnergyCarrierMap_eurpkWh(Map<OL_EnergyCarriers, Double> map_avgCostOfEnergyCarrier_eurpkWh) {
        this.map_avgCostOfEnergyCarrier_eurpkWh = map_avgCostOfEnergyCarrier_eurpkWh;
    }

    // CAPEX & Maintenance
    public void setAverageAssetBaseCAPEXMap_eur(Map<OL_EnergyAssetType, Double> map_avgAssetBaseCAPEX_eur) {
        this.map_avgAssetBaseCAPEX_eur = map_avgAssetBaseCAPEX_eur;
    }

    // Connection costs
    public void setGridOperatorTariffs(I_GridOperatorTariffs gridOperatorTariffs) {
        this.gridOperatorTariffs = gridOperatorTariffs;
    }

    //// Getters
    // Energy costs
    public double getAverageCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers EC) {
        return map_avgCostOfEnergyCarrier_eurpkWh.get(EC);
    }

    // CAPEX & Maintenance
    public double getAverageAssetBaseCAPEX_eur(OL_EnergyAssetType assetType) {
        return map_avgAssetBaseCAPEX_eur.get(assetType);
    }

    // Grid operator tarrifs
    public I_GridOperatorTariffs getGridOperatorTariffs() {
        return gridOperatorTariffs;
    }
}
