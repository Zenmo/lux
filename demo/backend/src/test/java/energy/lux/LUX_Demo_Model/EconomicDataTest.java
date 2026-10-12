package energy.lux.LUX_Demo_Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import energy.lux.engine.dataclasses.J_AVGC_Economic_data;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.loader.datareader.AVGCDataReader;
import energy.lux.uiservices.ProjectSettings;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The economic numbers the loader reads from the economic data file.
 */
class EconomicDataTest {
    private static final double TOLERANCE = 1e-12;
    /**
     * The asset types the cost charts know.
     */
    private static final List<OL_EnergyAssetType> ASSET_TYPES = List.of(
            OL_EnergyAssetType.STORAGE_ELECTRIC,
            OL_EnergyAssetType.PHOTOVOLTAIC,
            OL_EnergyAssetType.HEAT_PUMP_AIR,
            OL_EnergyAssetType.PHOTOTHERMAL,
            OL_EnergyAssetType.WINDMILL,
            OL_EnergyAssetType.ELECTROLYSER,
            OL_EnergyAssetType.HYDROGEN_STORAGE,
            OL_EnergyAssetType.FUEL_CELL,
            OL_EnergyAssetType.DIESEL_GENERATOR,
            OL_EnergyAssetType.METHANE_GENERATOR,
            OL_EnergyAssetType.GAS_BURNER,
            OL_EnergyAssetType.ELECTRIC_VEHICLE,
            OL_EnergyAssetType.ELECTRIC_VAN,
            OL_EnergyAssetType.ELECTRIC_TRUCK,
            OL_EnergyAssetType.HYDROGEN_TRUCK
    );
    /**
     * One yearly amount inside each of the five tax brackets, for electricity and for gas.
     */
    private static final double[] ELECTRICITY_PER_BRACKET_kWh = {1_000, 5_000, 20_000, 100_000, 20_000_000};
    private static final double[] METHANE_PER_BRACKET_kWh = {500, 5_000, 500_000, 5_000_000, 20_000_000};

    private static J_AVGC_Economic_data economicData(OL_GridOperator gridOperator, int year) {
        ProjectSettings settings = ProjectSettings.builder().grid_operator(gridOperator).start_year(year).build();
        return new AVGCDataReader().buildAVGCData(settings).economicAVGC();
    }

    @Test
    void theNumbersOfTheProjectYearAreRead() {
        J_AVGC_Economic_data data = economicData(OL_GridOperator.ENEXIS, 2025);

        assertEquals(0.085, data.getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.ELECTRICITY), TOLERANCE);
        assertEquals(0.0407, data.getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.METHANE), TOLERANCE);
        assertEquals(0.04367, data.getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.PETROLEUM_FUEL, 1_000), TOLERANCE);
        assertEquals(0.06937, data.getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.ELECTRICITY, 20_000), TOLERANCE);
        assertEquals(0.31573, data.getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.METHANE, 500_000), TOLERANCE);
        assertEquals(524.95, data.getReductionInEnergyTaxes_eurpyr(), TOLERANCE);
        assertEquals(0.21, data.getVAT_energy_fr(), TOLERANCE);
        assertEquals(0.21, data.getVAT_CAPEXAndOPEX_fr(), TOLERANCE);
    }

    @Test
    void anotherYearHasItsOwnNumbers() {
        J_AVGC_Economic_data data = economicData(OL_GridOperator.STEDIN, 2023);

        assertEquals(0.097, data.getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.ELECTRICITY), TOLERANCE);
        assertEquals(0.10046, data.getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.ELECTRICITY, 20_000), TOLERANCE);
        assertEquals(493.27, data.getReductionInEnergyTaxes_eurpyr(), TOLERANCE);
    }

    @Test
    void theAssetNumbersAreRead() {
        J_AVGC_Economic_data data = economicData(OL_GridOperator.ENEXIS, 2025);

        assertEquals(640.0, data.getAvgAssetSizeDependentCAPEX_eurpkW(OL_EnergyAssetType.PHOTOVOLTAIC), TOLERANCE);
        assertEquals(10.0, data.getAvgAssetSizeDependentOPEX_eurpkWpyr(OL_EnergyAssetType.PHOTOVOLTAIC), TOLERANCE);
        assertEquals(30.0, data.getAvgAssetLifeTime_yr(OL_EnergyAssetType.PHOTOVOLTAIC), TOLERANCE);
        assertEquals(57_000.0, data.getAvgAssetBaseCAPEX_eur(OL_EnergyAssetType.ELECTRIC_VEHICLE), TOLERANCE);
        assertEquals(0.0, data.getAvgAssetBaseOPEX_eurpyr(OL_EnergyAssetType.PHOTOVOLTAIC), TOLERANCE);
    }

    @Test
    void everyAssetTypeOfTheCostChartsHasAllItsNumbers() {
        J_AVGC_Economic_data data = economicData(OL_GridOperator.ENEXIS, 2025);

        for (OL_EnergyAssetType assetType : ASSET_TYPES) {
            // Each read fails on an asset type that has no number.
            data.getAvgAssetBaseCAPEX_eur(assetType);
            data.getAvgAssetSizeDependentCAPEX_eurpkW(assetType);
            data.getAvgAssetBaseOPEX_eurpyr(assetType);
            data.getAvgAssetSizeDependentOPEX_eurpkWpyr(assetType);
            data.getAvgAssetLifeTime_yr(assetType);
        }
    }

    @Test
    void everyTaxBracketIsThereForEveryYear() {
        for (int year : new int[] {2023, 2024, 2025, 2026}) {
            J_AVGC_Economic_data data = economicData(OL_GridOperator.ENEXIS, year);
            for (double yearly_kWh : ELECTRICITY_PER_BRACKET_kWh) {
                data.getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.ELECTRICITY, yearly_kWh);
            }
            for (double yearly_kWh : METHANE_PER_BRACKET_kWh) {
                data.getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.METHANE, yearly_kWh);
            }
        }
    }

    @Test
    void theTariffSheetOfTheGridOperatorIsStillSet() {
        assertNotNull(economicData(OL_GridOperator.ENEXIS, 2025).getGridOperatorTariffs());
        assertNotNull(economicData(OL_GridOperator.LIANDER, 2025).getGridOperatorTariffs());
        assertNotNull(economicData(OL_GridOperator.STEDIN, 2023).getGridOperatorTariffs());
    }
}
