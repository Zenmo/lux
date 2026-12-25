package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import energy.lux.engine.dataclasses.AverageGCEconomicData;
import energy.lux.engine.dataclasses.AverageGCData;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.loader.datareader.AVGCDataReader;
import energy.lux.loader.datareader.DataReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The averages files give the iron powder burner its figures and costs, and iron powder its price and its CO2.
 */
public class IronPowderAveragesTest {
    private static final double TOL = 1e-9;

    @Test
    void theAveragesHoldTheIronPowderBurner() {
        AverageGCData averages = averagesFor(2025);

        assertEquals(0.95, averages.averageEfficiencyIronPowderBurner_fr(), TOL);
        assertEquals(90.0, averages.averageOutputTemperatureIronPowderBurner_degC(), TOL);
        // 200 kW of a 1500 kW burner, kept for managements that hold a burner at its lowest power.
        assertEquals(200.0 / 1500.0, averages.averageMinimumPowerIronPowderBurner_fr(), TOL);
    }

    @Test
    void ironPowderCountsItsCO2FromWellToWheel() {
        AverageGCData averages = averagesFor(2025);

        // Making the iron fuel with grey hydrogen, plus the gas pilot flame of the boiler.
        assertEquals(
                0.29,
                (double) averages.averageLifeCycleCO2EmissionOfEnergyCarrierMap_kgpkWh().get(OL_EnergyCarriers.IRON_POWDER),
                TOL
        );
        // Only the gas pilot flame burns at the boiler itself.
        assertEquals(
                0.01,
                (double) averages.averageDirectCO2EmissionOfEnergyCarrierMap_kgpkWh().get(OL_EnergyCarriers.IRON_POWDER),
                TOL
        );
    }

    @Test
    void ironPowderHasAPriceInEveryYearWithPrices() {
        for (int year : new int[] {2023, 2024, 2025}) {
            AverageGCData averages = averagesFor(year);

            assertEquals(
                    0.069,
                    averages.economicAverageGC().getAverageCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.IRON_POWDER),
                    TOL
            );
        }
    }

    @Test
    void theIronPowderBurnerHasCosts() {
        AverageGCEconomicData costs = averagesFor(2025).economicAverageGC();
        OL_EnergyAssetType burner = OL_EnergyAssetType.IRON_POWDER_BURNER;

        // Per kW of iron powder going in: 500 EUR per kW of heat at 95% efficiency, and 2.5% of that each year.
        assertEquals(475.0, costs.getAverageAssetSizeDependentCAPEX_eurpkW(burner), TOL);
        assertEquals(11.875, costs.getAverageAssetSizeDependentMaintenance_eurpkWpyr(burner), TOL);
        assertEquals(20.0, costs.getAverageAssetLifeTime_yr(burner), TOL);
        assertEquals(0.0, costs.getAverageAssetBaseCAPEX_eur(burner), TOL);
        assertEquals(0.0, costs.getAverageAssetBaseMaintenance_eurpyr(burner), TOL);
        assertEquals(0.0, costs.getAverageAssetStorageDependentCAPEX_eurpkWh(burner), TOL);
        assertEquals(0.0, costs.getAverageAssetStorageDependentMaintenance_eurpkWhpyr(burner), TOL);
    }

    private static AverageGCData averagesFor(int year) {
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
