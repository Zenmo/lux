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
 * J_AVGC_Economic_data
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_AVGC_Economic_data {
    // Energy costs
    /**
     * data_Generic\Sources\EnergyCarrierPrices
     */
    private Map<OL_EnergyCarriers, Double> map_avgCostOfEnergyCarrier_eurpkWh;
    private Map<OL_EnergyCarriers, Double> map_energyTaxesECImport_eurpkWh;
    /**
     * Source:
     * https://www.belastingdienst.nl/wps/wcm/connect/bldcontentnl/belastingdienst/zakelijk/overige_belastingen/belastingen_op_milieugrondslag/energiebelasting/?utm_source=chatgpt.com
     */
    private Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>> map_bracketDependentEnergyTaxesECImport_eurpkWh;
    /**
     * Numbers are excluding VAT! Full subtraction of energy taxes are including VAT!
     *
     * <p>-https://www.engie.nl/klantenservice/overheidsheffingen/vermindering-energiebelasting
     * -https://www.rijksoverheid.nl/onderwerpen/energie-thuis/vraag-en-antwoord/opbouw-energierekening
     *
     * <p>Definition: In the Netherlands each year every GridConnection that is considered a
     * 'Verblijfsobject' (All houses, most companies) get a fixed reduction in energy costs.
     */
    private double reductionInEnergyTaxes_eurpyr;
    /**
     * https://www.rijksoverheid.nl/onderwerpen/belasting-betalen/vraag-en-antwoord/betaal-ik-btw-over-mijn-energiebelasting
     */
    private double VAT_energy_fr;
    // CAPEX & Maintenance
    /**
     * data_Generic\Sources\CAPEX_Maintenance_LifeTime/capex_references
     */
    private Map<OL_EnergyAssetType, Double> map_avgAssetBaseCAPEX_eur;
    /**
     * data_Generic\Sources\CAPEX_Maintenance_LifeTime/capex_references
     */
    private Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentCAPEX_eurpkW;
    /**
     * data_Generic\Sources\CAPEX_Maintenance_LifeTime/maintenance_references
     */
    private Map<OL_EnergyAssetType, Double> map_avgAssetBaseMaintenance_eurpyr;
    /**
     * data_Generic\Sources\CAPEX_Maintenance_LifeTime/maintenance_references
     */
    private Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentMaintenance_eurpkWpyr;
    /**
     * data_Generic\Sources\CAPEX_Maintenance_LifeTime/asset_lifetime_references
     */
    private Map<OL_EnergyAssetType, Double> map_avgAssetLifeTime_yr;
    /**
     * https://www.belastingdienst.nl/wps/wcm/connect/bldcontentnl/belastingdienst/zakelijk/btw/tarieven_en_vrijstellingen/tarieven_en_vrijstellingen
     */
    private double VAT_CAPEXAndMaintenance_fr;
    // Connection costs
    private I_GridOperatorTariffs gridOperatorTariffs;
    private double VAT_connectionCosts_fr;

    /**
     * Default constructor
     */
    public J_AVGC_Economic_data() {
    }

    public void setMap_energyTaxesECImport_eurpkWh(Map<OL_EnergyCarriers, Double> map_energyTaxesECImport_eurpkWh) {
        this.map_energyTaxesECImport_eurpkWh = map_energyTaxesECImport_eurpkWh;
    }

    public void setMap_bracketDependentEnergyTaxesECImport_eurpkWh(
            Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>> map_bracketDependentEnergyTaxesECImport_eurpkWh
    ) {
        this.map_bracketDependentEnergyTaxesECImport_eurpkWh = map_bracketDependentEnergyTaxesECImport_eurpkWh;
    }

    public void setReductionInEnergyTaxes_eurpyr(double p_reductionInEnergyTaxes_eurpyr) {
        this.reductionInEnergyTaxes_eurpyr = p_reductionInEnergyTaxes_eurpyr;
    }

    public void setVAT_energy_fr(double VAT_energy_fr) {
        this.VAT_energy_fr = VAT_energy_fr;
    }

    public void setMap_avgAssetSizeDependentCAPEX_eurpkW(
            Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentCAPEX_eurpkW
    ) {
        this.map_avgAssetSizeDependentCAPEX_eurpkW = map_avgAssetSizeDependentCAPEX_eurpkW;
    }

    public void setMap_avgAssetBaseMaintenance_eurpyr(Map<OL_EnergyAssetType, Double> map_avgAssetBaseMaintenance_eurpyr) {
        this.map_avgAssetBaseMaintenance_eurpyr = map_avgAssetBaseMaintenance_eurpyr;
    }

    public void setMap_avgAssetSizeDependentMaintenance_eurpkWpyr(
            Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentMaintenance_eurpkWpyr
    ) {
        this.map_avgAssetSizeDependentMaintenance_eurpkWpyr = map_avgAssetSizeDependentMaintenance_eurpkWpyr;
    }

    public void setMap_avgAssetLifeTime_yr(Map<OL_EnergyAssetType, Double> map_avgAssetLifeTime_yr) {
        this.map_avgAssetLifeTime_yr = map_avgAssetLifeTime_yr;
    }

    public void setVAT_CAPEXAndMaintenance_fr(double VAT_CAPEXAndMaintenance_fr) {
        this.VAT_CAPEXAndMaintenance_fr = VAT_CAPEXAndMaintenance_fr;
    }

    public void setVAT_connectionCosts_fr(double VAT_connectionCosts_fr) {
        this.VAT_connectionCosts_fr = VAT_connectionCosts_fr;
    }

    public double getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers EC, double yearlyECImport_kWh) {
        // Excluding VAT!
        double energyTaxes_eurpkWh = 0;
        if (map_bracketDependentEnergyTaxesECImport_eurpkWh.get(EC) != null) {
            if (EC == OL_EnergyCarriers.ELECTRICITY) {
                return map_bracketDependentEnergyTaxesECImport_eurpkWh
                    .get(EC)
                    .get(getEnergyTaxesBracket_Electricity(yearlyECImport_kWh));
            } else if (EC == OL_EnergyCarriers.METHANE) {
                return map_bracketDependentEnergyTaxesECImport_eurpkWh
                    .get(EC)
                    .get(getEnergyTaxesBracket_Methane(yearlyECImport_kWh));
            } else {
                throw new RuntimeException(
                        "EC found that has bracketDependendEnergyTaxes data, but no specific getter for it."
                );
            }
        } else {
            return map_energyTaxesECImport_eurpkWh.get(EC);
        }
    }

    public double getReductionInEnergyTaxes_eurpyr() {
        return reductionInEnergyTaxes_eurpyr;
    }

    public double getVAT_energy_fr() {
        return VAT_energy_fr;
    }

    public double getAvgAssetSizeDependentCAPEX_eurpkW(OL_EnergyAssetType assetType) {
        return map_avgAssetSizeDependentCAPEX_eurpkW.get(assetType);
    }

    public double getAvgAssetBaseMaintenance_eurpyr(OL_EnergyAssetType assetType) {
        return map_avgAssetBaseMaintenance_eurpyr.get(assetType);
    }

    public double getAvgAssetSizeDependentMaintenance_eurpkWpyr(OL_EnergyAssetType assetType) {
        return map_avgAssetSizeDependentMaintenance_eurpkWpyr.get(assetType);
    }

    public double getAvgAssetLifeTime_yr(OL_EnergyAssetType assetType) {
        return map_avgAssetLifeTime_yr.get(assetType);
    }

    public double getVAT_CAPEXAndMaintenance_fr() {
        return VAT_CAPEXAndMaintenance_fr;
    }

    public double getVAT_connectionCosts_fr() {
        return VAT_connectionCosts_fr;
    }

    public OL_EnergyTaxesBracket getEnergyTaxesBracket_Methane(double yearlyMethaneConsumption_kWh) {
        // Source:
        // https://www.greenchoice.nl/zakelijk/wet-overheid/overheidsheffingen/
        if (yearlyMethaneConsumption_kWh < 1_001) {
            return OL_EnergyTaxesBracket.BRACKET_1;
        } else if (yearlyMethaneConsumption_kWh < 170_001) {
            return OL_EnergyTaxesBracket.BRACKET_2;
        } else if (yearlyMethaneConsumption_kWh < 1_000_001) {
            return OL_EnergyTaxesBracket.BRACKET_3;
        } else if (yearlyMethaneConsumption_kWh < 10_000_001) {
            return OL_EnergyTaxesBracket.BRACKET_4;
        } else {
            return OL_EnergyTaxesBracket.BRACKET_5;
        }
    }

    //// Setters
    // Energy costs
    public void setMap_avgCostOfEnergyCarrier_eurpkWh(Map<OL_EnergyCarriers, Double> map_avgCostOfEnergyCarrier_eurpkWh) {
        this.map_avgCostOfEnergyCarrier_eurpkWh = map_avgCostOfEnergyCarrier_eurpkWh;
    }

    // CAPEX & Maintenance
    public void setMap_avgAssetBaseCAPEX_eur(Map<OL_EnergyAssetType, Double> map_avgAssetBaseCAPEX_eur) {
        this.map_avgAssetBaseCAPEX_eur = map_avgAssetBaseCAPEX_eur;
    }

    // Connection costs
    public void setGridOperatorTariffs(I_GridOperatorTariffs gridOperatorTariffs) {
        this.gridOperatorTariffs = gridOperatorTariffs;
    }

    //// Getters
    // Energy costs
    public double getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers EC) {
        return map_avgCostOfEnergyCarrier_eurpkWh.get(EC);
    }

    // CAPEX & Maintenance
    public double getAvgAssetBaseCAPEX_eur(OL_EnergyAssetType assetType) {
        return map_avgAssetBaseCAPEX_eur.get(assetType);
    }

    // Grid operator tarrifs
    public I_GridOperatorTariffs getGridOperatorTariffs() {
        return gridOperatorTariffs;
    }

    //// Support functions
    // Energy taxes bracket getters
    public OL_EnergyTaxesBracket getEnergyTaxesBracket_Electricity(double yearlyElectricityConsumption_kWh) {
        // Source:
        // https://www.greenchoice.nl/zakelijk/wet-overheid/overheidsheffingen/
        if (yearlyElectricityConsumption_kWh < 2901) {
            return OL_EnergyTaxesBracket.BRACKET_1;
        } else if (yearlyElectricityConsumption_kWh < 10_001) {
            return OL_EnergyTaxesBracket.BRACKET_2;
        } else if (yearlyElectricityConsumption_kWh < 50_001) {
            return OL_EnergyTaxesBracket.BRACKET_3;
        } else if (yearlyElectricityConsumption_kWh < 10_000_001) {
            return OL_EnergyTaxesBracket.BRACKET_4;
        } else {
            return OL_EnergyTaxesBracket.BRACKET_5;
        }
    }
}
