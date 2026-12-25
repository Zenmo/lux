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
    private Map<OL_EnergyCarriers, Double> averageCostOfEnergyCarrierMap_eurpkWh;
    private Map<OL_EnergyCarriers, Double> energyTaxesEnergyCarrierImportMap_eurpkWh;
    private Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>> bracketDependentEnergyTaxesEnergyCarrierImportMap_eurpkWh;
    /**
     * Numbers are excluding VAT! Full subtraction of energy taxes are including VAT!
     *
     * <p>Definition: In the Netherlands each year every GridConnection that is considered a
     * 'Verblijfsobject' (All houses, most companies) get a fixed reduction in energy costs.
     */
    private double reductionInEnergyTaxes_eurpyr;
    private double valueAddedTaxEnergy_fr;
    // CAPEX & Maintenance
    private Map<OL_EnergyAssetType, Double> averageAssetBaseCAPEXMap_eur;
    private Map<OL_EnergyAssetType, Double> averageAssetSizeDependentCAPEXMap_eurpkW;
    private Map<OL_EnergyAssetType, Double> averageAssetStorageDependentCAPEXMap_eurpkWh;
    private Map<OL_EnergyAssetType, Double> averageAssetBaseMaintenanceMap_eurpyr;
    private Map<OL_EnergyAssetType, Double> averageAssetSizeDependentMaintenanceMap_eurpkWpyr;
    private Map<OL_EnergyAssetType, Double> averageAssetStorageDependentMaintenanceMap_eurpkWhpyr;
    private Map<OL_EnergyAssetType, Double> averageAssetLifeTimeMap_yr;
    private double valueAddedTaxCAPEXAndMaintenance_fr;
    // Connection costs
    private I_GridOperatorTariffs gridOperatorTariffs;
    private double valueAddedTaxConnectionCosts_fr;

    /**
     * Default constructor
     */
    public AverageGCEconomicData() {
    }

    public void setEnergyTaxesEnergyCarrierImportMap_eurpkWh(Map<OL_EnergyCarriers, Double> energyTaxesEnergyCarrierImportMap_eurpkWh) {
        this.energyTaxesEnergyCarrierImportMap_eurpkWh = energyTaxesEnergyCarrierImportMap_eurpkWh;
    }

    public void setBracketDependentEnergyTaxesEnergyCarrierImportMap_eurpkWh(
            Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>> bracketDependentEnergyTaxesEnergyCarrierImportMap_eurpkWh
    ) {
        this.bracketDependentEnergyTaxesEnergyCarrierImportMap_eurpkWh = bracketDependentEnergyTaxesEnergyCarrierImportMap_eurpkWh;
    }

    public void setReductionInEnergyTaxes_eurpyr(double reductionInEnergyTaxes_eurpyr) {
        this.reductionInEnergyTaxes_eurpyr = reductionInEnergyTaxes_eurpyr;
    }

    public void setValueAddedTaxEnergy_fr(double valueAddedTaxEnergy_fr) {
        this.valueAddedTaxEnergy_fr = valueAddedTaxEnergy_fr;
    }

    public void setAverageAssetSizeDependentCAPEXMap_eurpkW(
            Map<OL_EnergyAssetType, Double> averageAssetSizeDependentCAPEXMap_eurpkW
    ) {
        this.averageAssetSizeDependentCAPEXMap_eurpkW = averageAssetSizeDependentCAPEXMap_eurpkW;
    }

    public void setAverageAssetStorageDependentCAPEXMap_eurpkWh(Map<OL_EnergyAssetType, Double> averageAssetStorageDependentCAPEXMap_eurpkWh) {
        this.averageAssetStorageDependentCAPEXMap_eurpkWh = averageAssetStorageDependentCAPEXMap_eurpkWh;
    }

    public void setAverageAssetBaseMaintenanceMap_eurpyr(Map<OL_EnergyAssetType, Double> averageAssetBaseMaintenanceMap_eurpyr) {
        this.averageAssetBaseMaintenanceMap_eurpyr = averageAssetBaseMaintenanceMap_eurpyr;
    }

    public void setAverageAssetSizeDependentMaintenanceMap_eurpkWpyr(
            Map<OL_EnergyAssetType, Double> averageAssetSizeDependentMaintenanceMap_eurpkWpyr
    ) {
        this.averageAssetSizeDependentMaintenanceMap_eurpkWpyr = averageAssetSizeDependentMaintenanceMap_eurpkWpyr;
    }

    public void setAverageAssetStorageDependentMaintenanceMap_eurpkWhpyr(Map<OL_EnergyAssetType, Double> averageAssetStorageDependentMaintenanceMap_eurpkWhpyr) {
        this.averageAssetStorageDependentMaintenanceMap_eurpkWhpyr = averageAssetStorageDependentMaintenanceMap_eurpkWhpyr;
    }

    public void setAverageAssetLifeTimeMap_yr(Map<OL_EnergyAssetType, Double> averageAssetLifeTimeMap_yr) {
        this.averageAssetLifeTimeMap_yr = averageAssetLifeTimeMap_yr;
    }

    public void setValueAddedTaxCAPEXAndMaintenance_fr(double valueAddedTaxCAPEXAndMaintenance_fr) {
        this.valueAddedTaxCAPEXAndMaintenance_fr = valueAddedTaxCAPEXAndMaintenance_fr;
    }

    public void setValueAddedTaxConnectionCosts_fr(double valueAddedTaxConnectionCosts_fr) {
        this.valueAddedTaxConnectionCosts_fr = valueAddedTaxConnectionCosts_fr;
    }

    public double getEnergyTaxesEnergyCarrierImport_eurpkWh(OL_EnergyCarriers energyCarrier, double yearlyEnergyCarrierImport_kWh) {
        // Excluding VAT!
        Map<OL_EnergyTaxesBracket, Double> bracketTaxes_eurpkWh = bracketDependentEnergyTaxesEnergyCarrierImportMap_eurpkWh.get(energyCarrier);
        if (bracketTaxes_eurpkWh == null) {
            return energyTaxesEnergyCarrierImportMap_eurpkWh.get(energyCarrier);
        }
        OL_EnergyTaxesBracket[] brackets = OL_EnergyTaxesBracket.values();
        if (yearlyEnergyCarrierImport_kWh <= 0) {
            return bracketTaxes_eurpkWh.get(brackets[0]);
        }
        double[] bracketLimits_kWh = getEnergyTaxesBracketLimits_kWh(energyCarrier);
        double energyTaxes_eur = 0;
        double bracketStart_kWh = 0;
        for (int i = 0; i < brackets.length && bracketStart_kWh < yearlyEnergyCarrierImport_kWh; i++) {
            double bracketEnd_kWh = i < bracketLimits_kWh.length ? bracketLimits_kWh[i] : Double.POSITIVE_INFINITY;
            energyTaxes_eur += bracketTaxes_eurpkWh.get(brackets[i]) * (Math.min(yearlyEnergyCarrierImport_kWh, bracketEnd_kWh) - bracketStart_kWh);
            bracketStart_kWh = bracketEnd_kWh;
        }
        return energyTaxes_eur / yearlyEnergyCarrierImport_kWh;
    }

    private double[] getEnergyTaxesBracketLimits_kWh(OL_EnergyCarriers energyCarrier) {
        if (energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            return ELECTRICITY_BRACKET_LIMITS_kWh;
        } else if (energyCarrier == OL_EnergyCarriers.METHANE) {
            return METHANE_BRACKET_LIMITS_kWh;
        }
        throw new RuntimeException("EC found that has bracketDependendEnergyTaxes data, but no bracket limits for it.");
    }

    public double getReductionInEnergyTaxes_eurpyr() {
        return reductionInEnergyTaxes_eurpyr;
    }

    public double getValueAddedTaxEnergy_fr() {
        return valueAddedTaxEnergy_fr;
    }

    public double getAverageAssetSizeDependentCAPEX_eurpkW(OL_EnergyAssetType assetType) {
        return averageAssetSizeDependentCAPEXMap_eurpkW.get(assetType);
    }

    public double getAverageAssetStorageDependentCAPEX_eurpkWh(OL_EnergyAssetType assetType) {
        return averageAssetStorageDependentCAPEXMap_eurpkWh.get(assetType);
    }

    public double getAverageAssetBaseMaintenance_eurpyr(OL_EnergyAssetType assetType) {
        return averageAssetBaseMaintenanceMap_eurpyr.get(assetType);
    }

    public double getAverageAssetSizeDependentMaintenance_eurpkWpyr(OL_EnergyAssetType assetType) {
        return averageAssetSizeDependentMaintenanceMap_eurpkWpyr.get(assetType);
    }

    public double getAverageAssetStorageDependentMaintenance_eurpkWhpyr(OL_EnergyAssetType assetType) {
        return averageAssetStorageDependentMaintenanceMap_eurpkWhpyr.get(assetType);
    }

    public double getAverageAssetLifeTime_yr(OL_EnergyAssetType assetType) {
        return averageAssetLifeTimeMap_yr.get(assetType);
    }

    public double getValueAddedTaxCAPEXAndMaintenance_fr() {
        return valueAddedTaxCAPEXAndMaintenance_fr;
    }

    public double getValueAddedTaxConnectionCosts_fr() {
        return valueAddedTaxConnectionCosts_fr;
    }

    //// Setters
    // Energy costs
    public void setAverageCostOfEnergyCarrierMap_eurpkWh(Map<OL_EnergyCarriers, Double> averageCostOfEnergyCarrierMap_eurpkWh) {
        this.averageCostOfEnergyCarrierMap_eurpkWh = averageCostOfEnergyCarrierMap_eurpkWh;
    }

    // CAPEX & Maintenance
    public void setAverageAssetBaseCAPEXMap_eur(Map<OL_EnergyAssetType, Double> averageAssetBaseCAPEXMap_eur) {
        this.averageAssetBaseCAPEXMap_eur = averageAssetBaseCAPEXMap_eur;
    }

    // Connection costs
    public void setGridOperatorTariffs(I_GridOperatorTariffs gridOperatorTariffs) {
        this.gridOperatorTariffs = gridOperatorTariffs;
    }

    //// Getters
    // Energy costs
    public double getAverageCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers energyCarrier) {
        return averageCostOfEnergyCarrierMap_eurpkWh.get(energyCarrier);
    }

    // CAPEX & Maintenance
    public double getAverageAssetBaseCAPEX_eur(OL_EnergyAssetType assetType) {
        return averageAssetBaseCAPEXMap_eur.get(assetType);
    }

    // Grid operator tarrifs
    public I_GridOperatorTariffs getGridOperatorTariffs() {
        return gridOperatorTariffs;
    }
}
