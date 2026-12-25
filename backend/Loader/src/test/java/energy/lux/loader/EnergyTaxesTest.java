package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import energy.lux.engine.dataclasses.AverageGCEconomicData;
import energy.lux.engine.dataclasses.AverageGCData;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.loader.datareader.AVGCDataReader;
import energy.lux.loader.datareader.DataReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The energy tax on electricity and gas. Each rate counts only for the part of the yearly use that falls in its
 * bracket. The Belastingdienst gives the gas rates and brackets per m3, the model takes gas in kWh (9.77 kWh per m3).
 */
public class EnergyTaxesTest {
    private static final double GAS_KWHPM3 = 9.77;
    private static final double AVG_HOUSE_GAS_M3 = 1169;

    @Test
    void aHouseOnGasPaysThePublishedTaxPerCubicMetre() {
        Map<Integer, Double> publishedTax_eurpm3 = Map.of(2023, 0.4898, 2024, 0.58301, 2025, 0.57816, 2026, 0.60066);
        for (Map.Entry<Integer, Double> year : publishedTax_eurpm3.entrySet()) {
            AverageGCEconomicData costs = averagesFor(year.getKey()).economicAverageGC();

            double expectedTax_eur = year.getValue() * AVG_HOUSE_GAS_M3;
            assertEquals(expectedTax_eur, gasTax_eur(costs, AVG_HOUSE_GAS_M3), expectedTax_eur * 1e-4, "gas tax of an average house in " + year.getKey());
        }
    }

    @Test
    void eachGasRateOnlyCountsForTheGasWithinItsBracket() {
        AverageGCEconomicData costs = averagesFor(2025).economicAverageGC();

        double expectedAt200_000m3_eur = 170_000 * 0.57816 + 30_000 * 0.31573;
        assertEquals(expectedAt200_000m3_eur, gasTax_eur(costs, 200_000), expectedAt200_000m3_eur * 1e-4);

        double expectedAt2_000_000m3_eur = 170_000 * 0.57816 + 830_000 * 0.31573 + 1_000_000 * 0.20347;
        assertEquals(expectedAt2_000_000m3_eur, gasTax_eur(costs, 2_000_000), expectedAt2_000_000m3_eur * 1e-4);
    }

    @Test
    void eachElectricityRateOnlyCountsForTheElectricityWithinItsBracket() {
        AverageGCEconomicData costs = averagesFor(2025).economicAverageGC();
        double yearly_kWh = 25_000;

        double tax_eur = costs.getEnergyTaxesEnergyCarrierImport_eurpkWh(OL_EnergyCarriers.ELECTRICITY, yearly_kWh) * yearly_kWh;

        double expectedTax_eur = 10_000 * 0.10154 + 15_000 * 0.06937;
        assertEquals(expectedTax_eur, tax_eur, expectedTax_eur * 1e-9);
    }

    @Test
    void withoutUseTheRateIsThatOfTheFirstBracket() {
        AverageGCEconomicData costs = averagesFor(2025).economicAverageGC();

        assertEquals(0.10154, costs.getEnergyTaxesEnergyCarrierImport_eurpkWh(OL_EnergyCarriers.ELECTRICITY, 0), 0.0);
        assertEquals(0.59177, costs.getEnergyTaxesEnergyCarrierImport_eurpkWh(OL_EnergyCarriers.METHANE, 0) * 10, 1e-9);
    }

    @Test
    void theAveragesUseTheSameCubicMetreAsTheTaxes() {
        assertEquals(GAS_KWHPM3, averagesFor(2025).gas_kWhpm3(), 0.0);
    }

    private static double gasTax_eur(AverageGCEconomicData costs, double yearlyGas_m3) {
        double yearlyGas_kWh = yearlyGas_m3 * GAS_KWHPM3;
        return costs.getEnergyTaxesEnergyCarrierImport_eurpkWh(OL_EnergyCarriers.METHANE, yearlyGas_kWh) * yearlyGas_kWh;
    }

    private static AverageGCData averagesFor(int year) {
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
