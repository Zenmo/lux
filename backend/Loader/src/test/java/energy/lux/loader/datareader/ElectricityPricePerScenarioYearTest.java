package energy.lux.loader.datareader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** A db_profiles sheet is one weather year; its price columns are keyed by scenario year. */
class ElectricityPricePerScenarioYearTest {

    private static final List<Double> YEAR = Collections.nCopies(35040, 1.0);

    private static ColumnReader sheet(String... columns) {
        return new ColumnReader() {
            public boolean hasColumn(String h)              { return List.of(columns).contains(h); }
            public List<String> columnNames()               { return List.of(columns); }
            public List<Double> readColumn(String h)        { return YEAR; }
            public List<String> readStringColumn(String h)  { return List.of(); }
            public void close() {}
        };
    }

    @Test
    void scenarioYearComesFromTheColumnName() {
        Map<Integer, List<Double>> prices = DataReader.readElectricityPricePerScenarioYear(
                sheet("t_h", "day_ahead_price_nbnl_km_2025_eur_p_mwh", "day_ahead_price_nbnl_km_2050_eur_p_mwh"), "profiles_2012", 2012);
        assertEquals(List.of(2025, 2050), List.copyOf(prices.keySet()));
    }

    @Test
    void measuredPriceIsTheSheetsOwnYear() {
        Map<Integer, List<Double>> prices = DataReader.readElectricityPricePerScenarioYear(sheet("t_h", "day_ahead_price_eur_p_mwh"), "profiles_2023", 2023);
        assertEquals(List.of(2023), List.copyOf(prices.keySet()));
    }

    @Test
    void twoPricesForOneYearOrNoYearAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> DataReader.readElectricityPricePerScenarioYear(
                sheet("day_ahead_price_eur_p_mwh", "day_ahead_price_nbnl_km_2023_eur_p_mwh"), "profiles_2023", 2023));
        assertThrows(IllegalArgumentException.class, () -> DataReader.readElectricityPricePerScenarioYear(
                sheet("day_ahead_price_nbnl_km_eur_p_mwh"), "profiles_2012", 2012));
    }
}
