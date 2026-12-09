package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import energy.lux.engine.dataclasses.J_AVGC_Economic_data;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_EnergyTaxesBracket;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.loader.datareader.AVGCDataReader;
import energy.lux.loader.datareader.DataReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The Belastingdienst gives the energy tax on gas per m3, the model takes gas in kWh (9.77 kWh per m3).
 */
public class GasEnergyTaxesTest {
    private static final double GAS_KWHPM3 = 9.77;
    private static final double AVG_HOUSE_GAS_M3 = 1169;

    @Test
    void aHouseOnGasPaysThePublishedTaxPerCubicMetre() {
        Map<Integer, Double> publishedTax_eurpm3 = Map.of(2023, 0.4898, 2024, 0.58301, 2025, 0.57816, 2026, 0.60066);
        double yearlyGas_kWh = AVG_HOUSE_GAS_M3 * GAS_KWHPM3;
        for (Map.Entry<Integer, Double> year : publishedTax_eurpm3.entrySet()) {
            J_AVGC_Economic_data costs = averagesFor(year.getKey()).economicAVGC();

            double tax_eur = costs.getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.METHANE, yearlyGas_kWh) * yearlyGas_kWh;

            double expectedTax_eur = year.getValue() * AVG_HOUSE_GAS_M3;
            assertEquals(expectedTax_eur, tax_eur, expectedTax_eur * 1e-4, "gas tax of an average house in " + year.getKey());
        }
    }

    @Test
    void theGasBracketsGoByCubicMetres() {
        J_AVGC_Economic_data costs = averagesFor(2025).economicAVGC();

        assertEquals(OL_EnergyTaxesBracket.BRACKET_1, costs.getEnergyTaxesBracket_Methane(1_000 * GAS_KWHPM3));
        assertEquals(OL_EnergyTaxesBracket.BRACKET_2, costs.getEnergyTaxesBracket_Methane(50_000 * GAS_KWHPM3));
        assertEquals(OL_EnergyTaxesBracket.BRACKET_2, costs.getEnergyTaxesBracket_Methane(170_000 * GAS_KWHPM3));
        assertEquals(OL_EnergyTaxesBracket.BRACKET_3, costs.getEnergyTaxesBracket_Methane(171_000 * GAS_KWHPM3));
        assertEquals(OL_EnergyTaxesBracket.BRACKET_4, costs.getEnergyTaxesBracket_Methane(1_001_000 * GAS_KWHPM3));
        assertEquals(OL_EnergyTaxesBracket.BRACKET_5, costs.getEnergyTaxesBracket_Methane(10_001_000 * GAS_KWHPM3));
    }

    @Test
    void theAveragesUseTheSameCubicMetreAsTheTaxes() {
        assertEquals(GAS_KWHPM3, averagesFor(2025).gas_kWhpm3(), 0.0);
    }

    private static J_AVGC_data averagesFor(int year) {
        Path genericDir = Files.isDirectory(DataReader.GENERIC_DATA_DIR) ? DataReader.GENERIC_DATA_DIR : Path.of("data");
        AVGCDataReader reader = new AVGCDataReader() {
            @Override
            protected Map<String, String> readAVGCValues(String fileName) {
                return super.readAVGCValues(genericDir.resolve(fileName).toAbsolutePath().toString());
            }
        };
        return reader.buildAVGCData(projectSettings(year));
    }

    private static LoaderProjectSettings projectSettings(int year) {
        LoaderProjectSettings.LoaderProjectSettingsBuilder builder =
                new LoaderProjectSettings.LoaderProjectSettingsBuilder() {
            @Override
            protected LoaderProjectSettings.LoaderProjectSettingsBuilder self() {
                return this;
            }

            @Override
            public LoaderProjectSettings build() {
                return new LoaderProjectSettings(this) {
                };
            }
        };
        builder.grid_operator(OL_GridOperator.ENEXIS);
        builder.has_congestion_pricing(false);
        builder.start_year(year);
        return builder.build();
    }
}
