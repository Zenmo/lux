package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.loader.datareader.AVGCDataReader;
import energy.lux.loader.datareader.DataReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The averages files give the iron powder burner its figures, and iron powder its price and its CO2.
 */
public class IronPowderAveragesTest {
    private static final double TOL = 1e-9;

    @Test
    void theAveragesHoldTheIronPowderBurner() {
        J_AVGC_data averages = averagesFor(2025);

        assertEquals(0.9, averages.avgEfficiencyIronPowderBurner_fr(), TOL);
        assertEquals(90.0, averages.avgOutputTemperatureIronPowderBurner_degC(), TOL);
        assertEquals(0.1333, averages.avgMinimumPowerIronPowderBurner_fr(), TOL);
        assertEquals(
                0.0,
                (double) averages
                    .map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh()
                    .get(OL_EnergyCarriers.IRON_POWDER),
                TOL
        );
    }

    @Test
    void ironPowderHasAPriceInEveryYearWithPrices() {
        for (int year : new int[] {2023, 2024, 2025}) {
            J_AVGC_data averages = averagesFor(year);

            assertEquals(
                    0.6,
                    averages.economicAVGC().getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.IRON_POWDER),
                    TOL
            );
        }
    }

    private static J_AVGC_data averagesFor(int year) {
        // The reader looks for the averages folder from the repo root, while tests run from the module folder.
        Path genericDir = Files.isDirectory(DataReader.GENERIC_DATA_DIR) ? DataReader.GENERIC_DATA_DIR : Path.of("data");
        AVGCDataReader reader = new AVGCDataReader() {
            @Override
            protected Map<String, String> readAVGCValues(String fileName) {
                // An absolute name makes the reader open exactly this file, whatever folder it starts from.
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
